package com.urlshortener.backend.infrastructure.security;

import com.urlshortener.backend.application.config.AccountLimitProperties;
import com.urlshortener.backend.application.config.AnonymousLinkProperties;
import com.urlshortener.backend.application.config.RefreshTokenProperties;
import java.time.Duration;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.actuate.endpoint.web.WebServerNamespace;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.security.autoconfigure.actuate.web.servlet.EndpointRequest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

@Configuration
@EnableConfigurationProperties({
    RateLimitProperties.class,
    JwtProperties.class,
    RefreshTokenProperties.class,
    AnonymousLinkProperties.class,
    AccountLimitProperties.class,
    CorsProperties.class
})
public class SecurityConfig {

    private static final String CSRF_HEADER = "X-CSRF-Protection";

    private final JwtAuthenticationFilter jwtAuthenticationFilter;
    private final RateLimitFilter rateLimitFilter;
    private final AccountRateLimitFilter accountRateLimitFilter;
    private final ProblemDetailResponseWriter problemWriter;
    private final CorsProperties corsProperties;

    @Value("${app.short-code.pattern}")
    private String shortCodePattern;

    // 預設 false：yaml 少了這行時 fail closed（springdoc 自己的預設是開，兩者刻意不同）
    @Value("${springdoc.api-docs.enabled:false}")
    private boolean apiDocsEnabled;

    // 預設 false：yaml 少了這行時 fail closed
    @Value("${app.anonymous-links.enabled:false}")
    private boolean anonymousLinksEnabled;

    public SecurityConfig(
            JwtTokenProvider jwtTokenProvider,
            RateLimitProperties rateLimitProperties,
            ProblemDetailResponseWriter problemWriter,
            CorsProperties corsProperties) {
        this.problemWriter = problemWriter;
        this.corsProperties = corsProperties;
        this.jwtAuthenticationFilter = new JwtAuthenticationFilter(jwtTokenProvider);
        this.rateLimitFilter = new RateLimitFilter(rateLimitProperties, problemWriter);
        this.accountRateLimitFilter = new AccountRateLimitFilter(rateLimitProperties, problemWriter);
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(12);
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http.cors(cors -> cors.configurationSource(corsConfigurationSource()))
                .csrf(AbstractHttpConfigurer::disable)
                .authorizeHttpRequests(auth -> {
                    if (apiDocsEnabled) {
                        auth.requestMatchers(HttpMethod.GET, "/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html")
                                .permitAll();
                    }
                    auth.requestMatchers(EndpointRequest.toAnyEndpoint()).permitAll();
                    auth.requestMatchers(EndpointRequest.toAdditionalPaths(WebServerNamespace.SERVER, "health"))
                            .permitAll();
                    auth.requestMatchers(HttpMethod.GET, "/{shortCode:" + shortCodePattern + "}")
                            .permitAll();
                    // 讀或寫 refresh cookie 的端點都要列在這裡（CSRF：表單送不出自訂 header）
                    // 必須在下一行 permitAll 之前，否則永遠比對不到
                    auth.requestMatchers(HttpMethod.POST, "/api/auth/login", "/api/auth/refresh", "/api/auth/logout")
                            .access((authentication, context) -> new AuthorizationDecision(
                                    context.getRequest().getHeader(CSRF_HEADER) != null));
                    auth.requestMatchers(HttpMethod.POST, "/api/auth/**").permitAll();
                    auth.requestMatchers(HttpMethod.POST, "/api/urls").access((authentication, context) -> {
                        Authentication a = authentication.get();
                        boolean loggedIn = !(a instanceof AnonymousAuthenticationToken) && a.isAuthenticated();
                        boolean anonymousAllowed = anonymousLinksEnabled
                                && context.getRequest().getHeader(HttpHeaders.AUTHORIZATION) == null;
                        return new AuthorizationDecision(loggedIn || anonymousAllowed);
                    });
                    auth.anyRequest().authenticated();
                })
                .exceptionHandling(
                        ex -> ex.authenticationEntryPoint((req, rsp, e) -> problemWriter.unauthorized(req, rsp))
                                .accessDeniedHandler((req, rsp, e) -> problemWriter.forbidden(req, rsp)))
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .addFilterBefore(rateLimitFilter, UsernamePasswordAuthenticationFilter.class)
                .addFilterAfter(jwtAuthenticationFilter, RateLimitFilter.class)
                .addFilterAfter(accountRateLimitFilter, JwtAuthenticationFilter.class);
        return http.build();
    }

    // 不是 @Bean：http.cors(withDefaults()) 只用名字找 bean，改了方法名不會報錯、CORS 卻靜靜失效
    private CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration config = new CorsConfiguration();
        // 只放確切來源（CorsProperties 在啟動時檢查）；allowCredentials 為 true，不能改用 * 或 allowedOriginPatterns
        config.setAllowedOrigins(corsProperties.allowedOrigins());
        config.setAllowedMethods(List.of("GET", "POST", "DELETE"));
        config.setAllowedHeaders(List.of(HttpHeaders.AUTHORIZATION, HttpHeaders.CONTENT_TYPE, CSRF_HEADER));
        // 沒列在這裡的回應 header，前端 headers.get() 只會拿到 null
        config.setExposedHeaders(List.of("X-Request-ID", HttpHeaders.RETRY_AFTER));
        config.setAllowCredentials(true); // P5-02 的 refresh token cookie
        config.setMaxAge(Duration.ofHours(2)); // Chromium 的上限；更長也只用 2 小時
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/api/**", config);
        return source;
    }
}
