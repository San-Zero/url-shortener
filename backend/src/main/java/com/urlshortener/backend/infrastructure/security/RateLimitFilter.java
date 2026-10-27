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
import org.springframework.http.HttpStatus;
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

    public RateLimitFilter(RateLimitProperties rateLimitProperties) {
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
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        // TODO(P4-02): 前面架了 Nginx/ALB 之後，getRemoteAddr() 會變成 proxy 的 IP，
        //   所有使用者將共用同一個 bucket。屆時設定 server.forward-headers-strategy=native
        //   （Tomcat RemoteIpValve 有 internalProxies 信任清單）並確認 proxy 有送 X-Forwarded-For。
        //   在那之前不要開啟 —— 沒有可信 proxy 時信任 XFF = 任何人都能偽造 IP 繞過限流，
        //   並讓下面這個 map 無限成長。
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
            long retryAfterSeconds = toRetryAfterSeconds(cp.getNanosToWaitForRefill());

            response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
            response.setHeader("Retry-After", String.valueOf(retryAfterSeconds));
            response.getWriter().write("Too many requests. Please try again later.");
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
