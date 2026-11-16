package com.urlshortener.backend.infrastructure.security;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

public class JwtPropertiesTest {

    @EnableConfigurationProperties(JwtProperties.class)
    static class Config {}

    private final ApplicationContextRunner runner = new ApplicationContextRunner().withUserConfiguration(Config.class);

    @ParameterizedTest
    @ValueSource(strings = {"0", "-5m", "15", "299s"})
    void expiration_shouldFailStartup_whenBelowFiveMinutes(String expiration) {
        runner.withPropertyValues("jwt.expiration=" + expiration).run(context -> {
            assertThat(context).hasFailed();
            assertThat(context).getFailure().rootCause().hasMessageContaining("jwt.expiration");
        });
    }

    @ParameterizedTest
    @ValueSource(strings = {"3601s", "15h"})
    void expiration_shouldFailStartup_whenAboveOneHour(String expiration) {
        runner.withPropertyValues("jwt.expiration=" + expiration).run(context -> {
            assertThat(context).hasFailed();
            assertThat(context).getFailure().rootCause().hasMessageContaining("jwt.expiration");
        });
    }

    @ParameterizedTest
    @CsvSource({"5m, 5", "15m, 15", "900000, 15", "1h, 60"})
    void expiration_shouldBind_whenWithinRange(String expiration, long expectedMinutes) {
        runner.withPropertyValues("jwt.expiration=" + expiration).run(context -> {
            assertThat(context).hasNotFailed();
            assertThat(context.getBean(JwtProperties.class).expiration())
                    .isEqualTo(Duration.ofMinutes(expectedMinutes));
        });
    }

    @Test
    void expiration_shouldDefaultTo15Minutes_whenNotSet() {
        runner.run(context -> {
            assertThat(context).hasNotFailed();
            assertThat(context.getBean(JwtProperties.class).expiration()).isEqualTo(Duration.ofMinutes(15));
        });
    }
}
