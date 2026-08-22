package com.urlshortener.backend.infrastructure.security;

import jakarta.validation.constraints.Positive;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "rate-limit")
public record RateLimitProperties(
        @Positive @DefaultValue("10") long capacity,
        @Positive @DefaultValue("1") long refillToken,
        @Positive @DefaultValue("6000") long refillRate) {}
