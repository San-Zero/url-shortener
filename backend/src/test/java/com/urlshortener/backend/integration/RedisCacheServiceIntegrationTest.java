package com.urlshortener.backend.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.urlshortener.backend.domain.model.Url;
import com.urlshortener.backend.infrastructure.cache.CacheProperties;
import com.urlshortener.backend.infrastructure.cache.RedisCacheService;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;

public class RedisCacheServiceIntegrationTest extends IntegrationTestBase {

    @Autowired
    StringRedisTemplate redisTemplate;

    @Autowired
    ObjectMapper objectMapper;

    Clock clock = Clock.fixed(Instant.parse("2026-01-01T11:59:59.400Z"), ZoneOffset.UTC);

    @Test
    void set_shouldNotThrow_whenLessThanOneSecondRemains() {
        RedisCacheService service =
                new RedisCacheService(redisTemplate, objectMapper, clock, new CacheProperties(Duration.ofHours(12)));
        String code = "ttl-" + UUID.randomUUID();
        Url url = Url.builder()
                .id(42L)
                .originalUrl("https://example.com")
                .expiresAt(ZonedDateTime.parse("2026-01-01T12:00:00.000Z"))
                .build();

        assertThatCode(() -> service.set(code, url)).doesNotThrowAnyException();
        assertThat(redisTemplate.hasKey("url:v2:" + code)).isFalse();
    }

    @Test
    void set_shouldCache_whenExactlyOneSecondRemains() {
        RedisCacheService service =
                new RedisCacheService(redisTemplate, objectMapper, clock, new CacheProperties(Duration.ofHours(12)));
        String code = "ttl-" + UUID.randomUUID();
        Url url = Url.builder()
                .id(42L)
                .originalUrl("https://example.com")
                .expiresAt(ZonedDateTime.parse("2026-01-01T12:00:00.400Z"))
                .build();

        service.set(code, url);

        assertThat(redisTemplate.getExpire("url:v2:" + code, TimeUnit.MILLISECONDS))
                .isBetween(1L, 1000L);
    }
}
