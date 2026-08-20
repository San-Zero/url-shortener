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
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
public class RateLimitFilter extends OncePerRequestFilter {

    @Value("${rate-limit.capacity:10}")
    private Long capacity;

    @Value("${rate-limit.refill-token:1}")
    private Long refillToken;

    @Value("${rate-limit.refill-rate:6000}")
    private Long refillRate;

    // TODO: replace by Redis
    private final ConcurrentHashMap<String, Bucket> cache = new ConcurrentHashMap<>();

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        String clientIp = request.getRemoteHost();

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
        return !(request.getMethod().equals("POST")
                && request.getRequestURL().toString().contains("/api/urls")); // only filter POST requests to /api/urls
    }

    private Bucket buildNewBucket() {
        return Bucket.builder()
                .addLimit(limit -> limit.capacity(capacity).refillGreedy(refillToken, Duration.ofMillis(refillRate)))
                .build();
    }
}
