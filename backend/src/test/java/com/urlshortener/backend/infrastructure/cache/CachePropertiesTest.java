package com.urlshortener.backend.infrastructure.cache;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

public class CachePropertiesTest {

    @EnableConfigurationProperties(CacheProperties.class)
    static class Config {}

    private final ApplicationContextRunner runner = new ApplicationContextRunner().withUserConfiguration(Config.class);

    @ParameterizedTest
    @ValueSource(strings = {"0s", "999ms", "-1s"})
    void ttl_shouldFailStartup_whenBelowOneSecond(String ttl) {
        runner.withPropertyValues("cache.ttl=" + ttl).run(context -> {
            assertThat(context).hasFailed();
            assertThat(context).getFailure().rootCause().hasMessageContaining("cache.ttl");
        });
    }

    @Test
    void ttl_shouldBind_whenExactlyOneSecond() {
        runner.withPropertyValues("cache.ttl=1s").run(context -> {
            assertThat(context).hasNotFailed();
            assertThat(context.getBean(CacheProperties.class).ttl()).isEqualTo(Duration.ofSeconds(1));
        });
    }

    @Test
    void ttl_shouldDefaultTo12Hours_whenNotSet() {
        runner.run(context -> {
            assertThat(context).hasNotFailed();
            assertThat(context.getBean(CacheProperties.class).ttl()).isEqualTo(Duration.ofHours(12));
        });
    }
}
