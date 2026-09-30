package com.urlshortener.backend.infrastructure.security;

import io.github.bucket4j.Bucket;
import io.github.bucket4j.ConsumptionProbe;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.Duration;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.web.filter.OncePerRequestFilter;

// 刻意不加 @Component：Filter 型別的 bean 會被 Spring Boot 自動註冊到 servlet container（url pattern /*），
// 形成第二個進入點。本 filter 只由 SecurityConfig 以 new 建立，僅存在於 security filter chain 中。
public class RateLimitFilter extends OncePerRequestFilter {

    private final long capacity;

    private final long refillToken;

    private final long refillRate;

    // TODO: replace by Redis
    private final ConcurrentHashMap<String, Bucket> cache = new ConcurrentHashMap<>();

    private static final RequestMatcher RATE_LIMITED =
            PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.POST, "/api/urls");

    public RateLimitFilter(RateLimitProperties rateLimitProperties) {
        this.capacity = rateLimitProperties.capacity();
        this.refillToken = rateLimitProperties.refillToken();
        this.refillRate = rateLimitProperties.refillRate();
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

        ConsumptionProbe cp =
                cache.computeIfAbsent(clientIp, ip -> buildNewBucket()).tryConsumeAndReturnRemaining(1);

        if (cp.isConsumed()) {
            filterChain.doFilter(request, response);
        } else {
            long secondsToWaitForRefill = cp.getNanosToWaitForRefill() / 1000_000_000;
            response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
            response.setHeader("Retry-After", String.valueOf(secondsToWaitForRefill));
            response.getWriter().write("Too many requests. Please try again later.");
        }
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) throws ServletException {
        return !RATE_LIMITED.matches(request); // only filter POST requests to /api/urls
    }

    private Bucket buildNewBucket() {
        return Bucket.builder()
                .addLimit(limit -> limit.capacity(capacity).refillGreedy(refillToken, Duration.ofMillis(refillRate)))
                .build();
    }
}
