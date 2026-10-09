package com.urlshortener.backend.infrastructure.logging;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.UUID;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.lang.NonNull;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
@Order(Ordered.HIGHEST_PRECEDENCE) // RequestIdFilter 必須在其他 filter 之前執行，才能確保 MDC 中的 requestId 在整個 filter chain 中都可用
public class RequestIdFilter extends OncePerRequestFilter {

    private static final String MDC_KEY = "requestId";
    private static final String HEADER = "X-Request-ID";

    @Override
    protected void doFilterInternal(
            @NonNull HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        String requestId = UUID.randomUUID().toString();
        MDC.put(MDC_KEY, requestId);
        response.setHeader(HEADER, requestId); // 必須在 chain 之前：response commit 之後，Tomcat 會靜默丟掉 header

        try {
            filterChain.doFilter(request, response);
        } finally {
            MDC.clear(); // 連內層放的 userId 一起清；前提是本 filter 在最外層（見 @Order），改順序時要改成 remove
        }
    }
}
