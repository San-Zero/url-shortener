package com.urlshortener.backend.infrastructure.security;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

public class CorsPropertiesTest {

    @EnableConfigurationProperties(CorsProperties.class)
    static class Config {}

    private final ApplicationContextRunner runner = new ApplicationContextRunner().withUserConfiguration(Config.class);

    @ParameterizedTest
    @ValueSource(strings = {"*", "https://*.sanzero.me", "url-app.sanzero.me", "https://url-app.sanzero.me/"})
    void allowedOrigins_shouldFailStartup_whenNotAnExactOrigin(String origin) {
        runner.withPropertyValues("app.cors.allowed-origins=" + origin).run(context -> {
            assertThat(context).hasFailed();
            assertThat(context).getFailure().rootCause().hasMessageContaining("allowedOrigins");
        });
    }

    @Test
    void allowedOrigins_shouldBind_whenExactOrigins() {
        runner.withPropertyValues("app.cors.allowed-origins=" + "https://url-app.sanzero.me, http://localhost:5173")
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context.getBean(CorsProperties.class).allowedOrigins())
                            .containsExactly("https://url-app.sanzero.me", "http://localhost:5173");
                });
    }

    @Test
    void allowedOrigins_shouldBeEmpty_whenNotSet() {
        runner.run(context -> {
            assertThat(context).hasNotFailed();
            assertThat(context.getBean(CorsProperties.class).allowedOrigins()).isEmpty();
        });
    }

    @Test
    void allowedOrigins_shouldBeEmpty_whenSetToEmptyString() {
        runner.withPropertyValues("app.cors.allowed-origins=").run(context -> {
            assertThat(context).hasNotFailed();
            assertThat(context.getBean(CorsProperties.class).allowedOrigins()).isEmpty();
        });
    }
}
