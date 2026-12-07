package com.urlshortener.backend.application.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

public class AnonymousLinkPropertiesTest {

    @EnableConfigurationProperties(AnonymousLinkProperties.class)
    static class Config {}

    private final ApplicationContextRunner runner = new ApplicationContextRunner().withUserConfiguration(Config.class);

    @ParameterizedTest
    @ValueSource(strings = {"24", "59m", "3599s"})
    void ttl_shouldFailStartup_whenBelowOneHour(String ttl) {
        runner.withPropertyValues("app.anonymous-links.ttl=" + ttl).run(context -> {
            assertThat(context).hasFailed();
            assertThat(context).getFailure().rootCause().hasMessageContaining("app.anonymous-links.ttl");
        });
    }

    @ParameterizedTest
    @ValueSource(strings = {"25h", "1441m", "2d"})
    void ttl_shouldFailStartup_whenAbove24Hours(String ttl) {
        runner.withPropertyValues("app.anonymous-links.ttl=" + ttl).run(context -> {
            assertThat(context).hasFailed();
            assertThat(context).getFailure().rootCause().hasMessageContaining("app.anonymous-links.ttl");
        });
    }

    @ParameterizedTest
    @CsvSource({"1h, 1", "12h, 12", "24h, 24"})
    void ttl_shouldBind_whenWithinRange(String ttl, long expected) {
        runner.withPropertyValues("app.anonymous-links.ttl=" + ttl).run(context -> {
            assertThat(context).hasNotFailed();
            assertThat(context.getBean(AnonymousLinkProperties.class).ttl()).isEqualTo(Duration.ofHours(expected));
        });
    }

    @Test
    void ttl_shouldDefaultTo24Hours_whenNotSet() {
        runner.run(context -> {
            assertThat(context).hasNotFailed();
            assertThat(context.getBean(AnonymousLinkProperties.class).ttl()).isEqualTo(Duration.ofHours(24));
        });
    }
}
