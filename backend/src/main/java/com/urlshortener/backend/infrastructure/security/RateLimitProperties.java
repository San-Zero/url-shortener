package com.urlshortener.backend.infrastructure.security;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import java.time.Duration;
import org.hibernate.validator.constraints.time.DurationMin;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "rate-limit")
public record RateLimitProperties(
        @Valid @DefaultValue Login login,
        @Valid @DefaultValue Register register,
        @Valid @DefaultValue GenerateShortCode generateShortCode) {

    public interface Limit {

        long capacity();

        long refillToken();

        Duration refillPeriod();
    }

    public record Login(
            @Positive @DefaultValue("5") long capacity,
            @Positive @DefaultValue("1") long refillToken,
            @DurationMin(millis = 1) @DefaultValue("1m") Duration refillPeriod)
            implements Limit {}

    public record Register(
            @Positive @DefaultValue("30") long capacity,
            @Positive @DefaultValue("1") long refillToken,
            @DurationMin(millis = 1) @DefaultValue("10m") Duration refillPeriod)
            implements Limit {}

    public record GenerateShortCode(
            @Positive @DefaultValue("10") long capacity,
            @Positive @DefaultValue("1") long refillToken,
            @DurationMin(millis = 1) @DefaultValue("6s") Duration refillPeriod)
            implements Limit {}
}
