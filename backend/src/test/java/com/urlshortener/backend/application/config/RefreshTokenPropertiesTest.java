package com.urlshortener.backend.application.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

public class RefreshTokenPropertiesTest {

    @EnableConfigurationProperties(RefreshTokenProperties.class)
    static class Config {}

    private final ApplicationContextRunner runner = new ApplicationContextRunner().withUserConfiguration(Config.class);

    @ParameterizedTest
    @ValueSource(strings = {"7", "59m", "3599s"})
    void expiration_shouldFailStartup_whenBelowOneHour(String expiration) {
        runner.withPropertyValues("refresh-token.expiration=" + expiration).run(context -> {
            assertThat(context).hasFailed();
            assertThat(context).getFailure().rootCause().hasMessageContaining("refresh-token.expiration");
        });
    }

    @ParameterizedTest
    @ValueSource(strings = {"721h", "31d"})
    void expiration_shouldFailStartup_whenAbove30Days(String expiration) {
        runner.withPropertyValues("refresh-token.expiration=" + expiration).run(context -> {
            assertThat(context).hasFailed();
            assertThat(context).getFailure().rootCause().hasMessageContaining("refresh-token.expiration");
        });
    }

    @ParameterizedTest
    @CsvSource({"1h, 1", "7d, 168", "30d, 720"})
    void expiration_shouldBind_whenWithinRange(String expiration, long expectedHours) {
        runner.withPropertyValues("refresh-token.expiration=" + expiration).run(context -> {
            assertThat(context).hasNotFailed();
            assertThat(context.getBean(RefreshTokenProperties.class).expiration())
                    .isEqualTo(Duration.ofHours(expectedHours));
        });
    }

    @Test
    void expiration_shouldDefaultTo7Days_whenNotSet() {
        runner.run(context -> {
            assertThat(context).hasNotFailed();
            assertThat(context.getBean(RefreshTokenProperties.class).expiration())
                    .isEqualTo(Duration.ofDays(7));
        });
    }
}
