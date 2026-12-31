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
        @Valid @DefaultValue Refresh refresh,
        @Valid @DefaultValue Logout logout,
        @Valid @DefaultValue AnonymousCreate anonymousCreate,
        @Valid @DefaultValue GenerateShortCode generateShortCode,
        @Valid @DefaultValue Redirect redirect,
        @Valid @DefaultValue ClickRecording clickRecording,
        @Valid @DefaultValue AnonymousQuota anonymousQuota,
        @Valid @DefaultValue Stats stats,
        @Valid @DefaultValue ManageLinks manageLinks) {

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
            @Positive @DefaultValue("5") long capacity,
            @Positive @DefaultValue("1") long refillToken,
            @DurationMin(millis = 1) @DefaultValue("4h") Duration refillPeriod)
            implements Limit {}

    public record Refresh(
            @Positive @DefaultValue("20") long capacity,
            @Positive @DefaultValue("5") long refillToken,
            @DurationMin(millis = 1) @DefaultValue("1m") Duration refillPeriod)
            implements Limit {}

    public record Logout(
            @Positive @DefaultValue("10") long capacity,
            @Positive @DefaultValue("1") long refillToken,
            @DurationMin(millis = 1) @DefaultValue("1m") Duration refillPeriod)
            implements Limit {}

    public record AnonymousCreate(
            @Positive @DefaultValue("5") long capacity,
            @Positive @DefaultValue("1") long refillToken,
            @DurationMin(millis = 1) @DefaultValue("1h") Duration refillPeriod)
            implements Limit {}

    public record GenerateShortCode(
            @Positive @DefaultValue("10") long capacity,
            @Positive @DefaultValue("1") long refillToken,
            @DurationMin(millis = 1) @DefaultValue("6s") Duration refillPeriod)
            implements Limit {}

    public record Redirect(
            @Positive @DefaultValue("60") long capacity,
            @Positive @DefaultValue("1") long refillToken,
            @DurationMin(millis = 1) @DefaultValue("1s") Duration refillPeriod)
            implements Limit {}

    public record ClickRecording(
            @Positive @DefaultValue("1000") long capacity,
            @Positive @DefaultValue("20") long refillToken,
            @DurationMin(millis = 1) @DefaultValue("1s") Duration refillPeriod)
            implements Limit {}

    public record AnonymousQuota(
            @Positive @DefaultValue("20") long capacity,
            @Positive @DefaultValue("100") long refillToken,
            @DurationMin(millis = 1) @DefaultValue("24h") Duration refillPeriod)
            implements Limit {}

    public record Stats(
            @Positive @DefaultValue("30") long capacity,
            @Positive @DefaultValue("1") long refillToken,
            @DurationMin(millis = 1) @DefaultValue("6s") Duration refillPeriod)
            implements Limit {}

    public record ManageLinks(
            @Positive @DefaultValue("60") long capacity,
            @Positive @DefaultValue("1") long refillToken,
            @DurationMin(millis = 1) @DefaultValue("1s") Duration refillPeriod)
            implements Limit {}
}
