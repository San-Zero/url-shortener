package com.urlshortener.backend.application.config;

import jakarta.validation.constraints.Positive;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "app.account-limits")
public record AccountLimitProperties(
        @Positive @DefaultValue("10") int linksPerDay,
        @Positive @DefaultValue("50") int newAccountsPerDay) {}
