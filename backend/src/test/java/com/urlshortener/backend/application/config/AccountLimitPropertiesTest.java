package com.urlshortener.backend.application.config;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

public class AccountLimitPropertiesTest {

    @EnableConfigurationProperties(AccountLimitProperties.class)
    static class Config {}

    private final ApplicationContextRunner runner = new ApplicationContextRunner().withUserConfiguration(Config.class);

    @ParameterizedTest
    @ValueSource(strings = {"0", "-1"})
    void linksPerDay_shouldFailStartup_whenNotPositive(int linksPerDay) {
        runner.withPropertyValues("app.account-limits.links-per-day=" + linksPerDay)
                .run(context -> {
                    assertThat(context).hasFailed();
                    assertThat(context)
                            .getFailure()
                            .rootCause()
                            .hasMessageContaining("app.account-limits.links-per-day");
                });
    }

    @ParameterizedTest
    @ValueSource(strings = {"1"})
    void linksPerDay_shouldBind_whenPositive(int linksPerDay) {
        runner.withPropertyValues("app.account-limits.links-per-day=" + linksPerDay)
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context.getBean(AccountLimitProperties.class).linksPerDay())
                            .isEqualTo(linksPerDay);
                });
    }

    @Test
    void linksPerDay_shouldDefaultTo10_whenNotSet() {
        runner.run(context -> {
            assertThat(context).hasNotFailed();
            assertThat(context.getBean(AccountLimitProperties.class).linksPerDay())
                    .isEqualTo(10);
        });
    }
}
