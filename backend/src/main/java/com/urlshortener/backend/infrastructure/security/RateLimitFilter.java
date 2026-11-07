package com.urlshortener.backend.infrastructure.security;

import io.github.bucket4j.Bucket;
import io.github.bucket4j.ConsumptionProbe;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.http.HttpMethod;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.web.filter.OncePerRequestFilter;

// 刻意不加 @Component：Filter 型別的 bean 會被 Spring Boot 自動註冊到 servlet container（url pattern /*），
// 形成第二個進入點。本 filter 只由 SecurityConfig 以 new 建立，僅存在於 security filter chain 中。
public class RateLimitFilter extends OncePerRequestFilter {

    private record Policy(String name, RequestMatcher matcher, RateLimitProperties.Limit limit) {}

    private final List<Policy> policies;

    // TODO: replace by Redis
    private final ConcurrentHashMap<String, Bucket> cache = new ConcurrentHashMap<>();

    private final ProblemDetailResponseWriter problemWriter;

    public RateLimitFilter(RateLimitProperties rateLimitProperties, ProblemDetailResponseWriter problemWriter) {
        this.policies = List.of(
                new Policy(
                        "login",
                        PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.POST, "/api/auth/login"),
                        rateLimitProperties.login()),
                new Policy(
                        "register",
                        PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.POST, "/api/auth/register"),
                        rateLimitProperties.register()),
                new Policy(
                        "generate-short-code",
                        PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.POST, "/api/urls"),
                        rateLimitProperties.generateShortCode()));

        this.problemWriter = problemWriter;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        // 在 nginx 後面時，Tomcat（forward-headers-strategy: native）已把 getRemoteAddr() 換成真實 client IP，
        //   只信任私有網段傳來的 X-Forwarded-For。不要在這裡自己讀 XFF：任何人都能偽造它來繞過限流，並讓下面的 map 無限成長
        String clientIp = request.getRemoteAddr();

        Policy policy = policies.stream()
                .filter(p -> p.matcher().matches(request))
                .findFirst()
                .orElseThrow(
                        () -> new IllegalStateException("No matching policy for request: " + request.getRequestURI()));

        ConsumptionProbe cp = cache.computeIfAbsent(
                        policy.name() + ":" + clientIp, key -> buildNewBucket(policy.limit()))
                .tryConsumeAndReturnRemaining(1);

        if (cp.isConsumed()) {
            filterChain.doFilter(request, response);
        } else {
            problemWriter.tooManyRequests(request, response, toRetryAfterSeconds(cp.getNanosToWaitForRefill()));
        }
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return policies.stream().noneMatch(p -> p.matcher().matches(request));
    }

    private Bucket buildNewBucket(RateLimitProperties.Limit limit) {
        return Bucket.builder()
                .addLimit(l -> l.capacity(limit.capacity()).refillGreedy(limit.refillToken(), limit.refillPeriod()))
                .build();
    }

    // Retry-After 是「至少等多久」→ 往上取整（與 RedisCacheService 的 TTL 相反）；
    // Bucket4j 被拒絕時也可能回 0 ns，所以下限 1，避免送出 Retry-After: 0
    static long toRetryAfterSeconds(long nanos) {
        return Math.max(1, Math.ceilDiv(nanos, 1_000_000_000));
    }
}
