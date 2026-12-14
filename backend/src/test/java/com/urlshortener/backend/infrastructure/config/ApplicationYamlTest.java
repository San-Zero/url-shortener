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
