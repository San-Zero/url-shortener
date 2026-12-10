package com.urlshortener.backend.infrastructure.security;

import com.urlshortener.backend.application.config.AnonymousLinkProperties;
import com.urlshortener.backend.application.config.RefreshTokenProperties;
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

@Configuration
@EnableConfigurationProperties({
    RateLimitProperties.class,
    JwtProperties.class,
    RefreshTokenProperties.class,
    AnonymousLinkProperties.class
})
public class SecurityConfig {

    private final JwtAuthenticationFilter jwtAuthenticationFilter;
    private final RateLimitFilter rateLimitFilter;
    private final ProblemDetailResponseWriter problemWriter;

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
            ProblemDetailResponseWriter problemWriter) {
        this.problemWriter = problemWriter;
        this.jwtAuthenticationFilter = new JwtAuthenticationFilter(jwtTokenProvider);
        this.rateLimitFilter = new RateLimitFilter(rateLimitProperties, problemWriter);
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(12);
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http.csrf(AbstractHttpConfigurer::disable)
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
                .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }
}
