package com.urlshortener.backend.infrastructure.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.core.env.PropertySource;
import org.springframework.core.io.ClassPathResource;

public class ApplicationYamlTest {
    @Test
    void registration_shouldBeClosedByDefault() throws IOException {
        List<PropertySource<?>> sources =
                new YamlPropertySourceLoader().load("application", new ClassPathResource("application.yaml"));

        Object enabled = sources.getFirst().getProperty("app.registration.enabled");

        // String.valueOf：false 和 "false" 對 Spring 來說一樣都是關；key 被刪掉 → "null" → 紅
        assertThat(String.valueOf(enabled)).isEqualTo("false");
    }

    @Test
    void registerRateLimit_shouldAllow5ThenOneEvery4Hours() throws IOException {
        List<PropertySource<?>> sources =
                new YamlPropertySourceLoader().load("application", new ClassPathResource("application.yaml"));

        Object capacity = sources.getFirst().getProperty("rate-limit.register.capacity");
        Object refillToken = sources.getFirst().getProperty("rate-limit.register.refill-token");
        Object refillPeriod = sources.getFirst().getProperty("rate-limit.register.refill-period");

        assertThat(String.valueOf(capacity)).isEqualTo("5");
        assertThat(String.valueOf(refillToken)).isEqualTo("1");
        assertThat(String.valueOf(refillPeriod)).isEqualTo("4h");
    }

    @Test
    void statsRateLimit_shouldAllow30ThenOneEvery6Seconds() throws IOException {
        List<PropertySource<?>> sources =
                new YamlPropertySourceLoader().load("application", new ClassPathResource("application.yaml"));

        Object capacity = sources.getFirst().getProperty("rate-limit.stats.capacity");
        Object refillToken = sources.getFirst().getProperty("rate-limit.stats.refill-token");
        Object refillPeriod = sources.getFirst().getProperty("rate-limit.stats.refill-period");

        assertThat(String.valueOf(capacity)).isEqualTo("30");
        assertThat(String.valueOf(refillToken)).isEqualTo("1");
        assertThat(String.valueOf(refillPeriod)).isEqualTo("6s");
    }

    @Test
    void manageLinksRateLimit_shouldAllow60ThenOneEverySecond() throws IOException {
        List<PropertySource<?>> sources =
                new YamlPropertySourceLoader().load("application", new ClassPathResource("application.yaml"));

        Object capacity = sources.getFirst().getProperty("rate-limit.manage-links.capacity");
        Object refillToken = sources.getFirst().getProperty("rate-limit.manage-links.refill-token");
        Object refillPeriod = sources.getFirst().getProperty("rate-limit.manage-links.refill-period");

        assertThat(String.valueOf(capacity)).isEqualTo("60");
        assertThat(String.valueOf(refillToken)).isEqualTo("1");
        assertThat(String.valueOf(refillPeriod)).isEqualTo("1s");
    }

    @Test
    void accountLimits_shouldBe10LinksAnd50NewAccounts() throws Exception {
        List<PropertySource<?>> sources =
                new YamlPropertySourceLoader().load("application", new ClassPathResource("application.yaml"));

        Object linksPerDay = sources.getFirst().getProperty("app.account-limits.links-per-day");
        Object newAccountsPerDay = sources.getFirst().getProperty("app.account-limits.new-accounts-per-day");

        assertThat(String.valueOf(linksPerDay)).isEqualTo("10");
        assertThat(String.valueOf(newAccountsPerDay)).isEqualTo("50");
    }

    @Test
    void anonymousLinks_shouldBeClosedByDefault() throws IOException {
        List<PropertySource<?>> sources =
                new YamlPropertySourceLoader().load("application", new ClassPathResource("application.yaml"));

        Object enabled = sources.getFirst().getProperty("app.anonymous-links.enabled");

        assertThat(String.valueOf(enabled)).isEqualTo("false");
    }

    @Test
    void cors_shouldAllowNoOriginByDefault() throws IOException {
        List<PropertySource<?>> sources =
                new YamlPropertySourceLoader().load("application", new ClassPathResource("application.yaml"));

        Object origins = sources.getFirst().getProperty("app.cors.allowed-origins");

        assertThat(String.valueOf(origins)).isEmpty();
    }
}
