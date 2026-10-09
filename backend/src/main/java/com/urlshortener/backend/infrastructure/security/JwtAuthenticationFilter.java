package com.urlshortener.backend.infrastructure.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Collections;
import org.slf4j.MDC;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

public class JwtAuthenticationFilter extends OncePerRequestFilter {
    private final JwtTokenProvider jwtTokenProvider;

    public JwtAuthenticationFilter(JwtTokenProvider jwtTokenProvider) {
        this.jwtTokenProvider = jwtTokenProvider;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        String authHeader = request.getHeader("Authorization");
        if (authHeader != null && authHeader.startsWith("Bearer ")) {
            String jwtToken = authHeader.substring(7);

            boolean result = jwtTokenProvider.validateToken(jwtToken);

            if (result) {
                String email = jwtTokenProvider.getEmailFromToken(jwtToken);

                UsernamePasswordAuthenticationToken authToken =
                        new UsernamePasswordAuthenticationToken(email, null, Collections.emptyList());

                SecurityContextHolder.getContext().setAuthentication(authToken);

                // 升級前簽發的 token 沒有 userId claim（最多 15 分鐘）：只是 log 少一個欄位，照常放行（observability fail open）
                // 不需要 remove：最外層的 RequestIdFilter 會在 finally 執行 MDC.clear()
                Long userId = jwtTokenProvider.getUserIdFromToken(jwtToken);
                if (userId != null) {
                    MDC.put("userId", userId.toString());
                }
            }
        }

        filterChain.doFilter(request, response);
    }
}
