package com.urlshortener.backend.infrastructure.security;

import com.github.benmanes.caffeine.cache.Ticker;
import io.github.bucket4j.BucketConfiguration;
import io.github.bucket4j.ConsumptionProbe;
import io.github.bucket4j.TimeMeter;
import io.github.bucket4j.distributed.proxy.ProxyManager;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import org.springframework.http.HttpMethod;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.web.filter.OncePerRequestFilter;

public class AccountRateLimitFilter extends OncePerRequestFilter {

    private record Policy(String name, RequestMatcher matcher, BucketConfiguration configuration) {}

    private final List<Policy> policies;

    private final ProxyManager<String> buckets;

    private final ProblemDetailResponseWriter problemWriter;

    public AccountRateLimitFilter(RateLimitProperties rateLimitProperties, ProblemDetailResponseWriter problemWriter) {
        // 不限定 GET：@GetMapping 也處理 HEAD，只比對 GET 時改送 HEAD 就沒有上限
        PathPatternRequestMatcher links =
                PathPatternRequestMatcher.withDefaults().matcher("/api/urls");

        PathPatternRequestMatcher deleteLink =
                PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.DELETE, "/api/urls/*");

        this.policies = List.of(
                new Policy(
                        "stats",
                        PathPatternRequestMatcher.withDefaults().matcher("/api/urls/*/stats"),
                        RateLimitFilter.toConfiguration(rateLimitProperties.stats())),
                new Policy(
                        "manageLinks",
                        request -> (links.matches(request) && !HttpMethod.POST.matches(request.getMethod()))
                                || deleteLink.matches(request),
                        RateLimitFilter.toConfiguration(rateLimitProperties.manageLinks())));

        this.buckets = RateLimitFilter.inMemoryBuckets(Ticker.systemTicker(), TimeMeter.SYSTEM_MILLISECONDS);
        this.problemWriter = problemWriter;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {

        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();

        if (authentication == null) {
            filterChain.doFilter(request, response);
            return;
        }

        Policy policy = policies.stream()
                .filter(p -> p.matcher().matches(request))
                .findFirst()
                .orElseThrow(
                        () -> new IllegalStateException("No matching policy for request: " + request.getRequestURI()));

        ConsumptionProbe cp = buckets.builder()
                .build(policy.name() + ":" + authentication.getName(), policy::configuration)
                .tryConsumeAndReturnRemaining(1);

        if (cp.isConsumed()) {
            filterChain.doFilter(request, response);
        } else {
            problemWriter.tooManyRequests(
                    request, response, RateLimitFilter.toRetryAfterSeconds(cp.getNanosToWaitForRefill()));
        }
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return policies.stream().noneMatch(p -> p.matcher().matches(request));
    }
}
