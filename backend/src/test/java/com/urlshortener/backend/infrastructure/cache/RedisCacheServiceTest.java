package com.urlshortener.backend.infrastructure.cache;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.urlshortener.backend.domain.model.RedirectTarget;
import com.urlshortener.backend.domain.model.Url;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.http.converter.json.Jackson2ObjectMapperBuilder;

@ExtendWith(MockitoExtension.class)
public class RedisCacheServiceTest {

    static final String V2_JSON = "{\"id\":42,\"originalUrl\":\"https://example.com\"}";

    @Mock
    StringRedisTemplate redisTemplate;

    @Mock
    ValueOperations<String, String> ops;

    @Mock
    Clock steppingClock;

    RedisCacheService redisCacheService;

    @BeforeEach
    void setUp() {
        ObjectMapper objectMapper = Jackson2ObjectMapperBuilder.json().build();
        Clock clock = Clock.fixed(Instant.parse("2026-01-01T11:59:59.400Z"), ZoneOffset.UTC);
        redisCacheService =
                new RedisCacheService(redisTemplate, objectMapper, clock, new CacheProperties(Duration.ofHours(12)));
    }

    @Test
    void set_shouldWriteV2JsonFormat() {
        when(redisTemplate.opsForValue()).thenReturn(ops);

        Url url = Url.builder().id(42L).originalUrl("https://example.com").build();
        redisCacheService.set("abc", url);

        ArgumentCaptor<String> captor = ArgumentCaptor.forClass(String.class);
        verify(ops).set(eq("url:v2:abc"), captor.capture(), any(Duration.class));

        assertThat(captor.getValue()).isEqualTo(V2_JSON);
    }

    @Test
    void set_shouldNotCache_whenLessThanOneSecondRemains() {
        Url url = Url.builder()
                .id(42L)
                .originalUrl("https://example.com")
                .expiresAt(ZonedDateTime.parse("2026-01-01T12:00:00.000Z"))
                .build();

        redisCacheService.set("abc", url);

        verifyNoInteractions(redisTemplate);
    }

    @Test
    void set_shouldCacheForOneSecond_whenExactlyOneSecondRemains() {
        when(redisTemplate.opsForValue()).thenReturn(ops);

        Url url = Url.builder()
                .id(42L)
                .originalUrl("https://example.com")
                .expiresAt(ZonedDateTime.parse("2026-01-01T12:00:00.400Z"))
                .build();

        redisCacheService.set("abc", url);

        verify(ops).set(eq("url:v2:abc"), any(), eq(Duration.ofSeconds(1)));
    }

    @Test
    void set_shouldNotCache_whenExpiryFallsBetweenClockReads() {
        when(steppingClock.instant())
                .thenReturn(Instant.parse("2026-01-01T11:59:59.999999Z"), Instant.parse("2026-01-01T12:00:00.000001Z"));
        when(steppingClock.getZone()).thenReturn(ZoneOffset.UTC);
        RedisCacheService service = new RedisCacheService(
                redisTemplate,
                Jackson2ObjectMapperBuilder.json().build(),
                steppingClock,
                new CacheProperties(Duration.ofHours(12)));
        Url url = Url.builder()
                .id(42L)
                .originalUrl("https://example.com")
                .expiresAt(ZonedDateTime.parse("2026-01-01T12:00:00.000Z"))
                .build();

        service.set("abc", url);

        verifyNoInteractions(redisTemplate);
    }

    @Test
    void get_shouldReadExistingV2Json() {
        when(redisTemplate.opsForValue()).thenReturn(ops);
        when(ops.get("url:v2:abc")).thenReturn(V2_JSON);

        Optional<RedirectTarget> result = redisCacheService.get("abc");

        assertThat(result).isPresent();
        assertThat(result.get().id()).isEqualTo(42L);
        assertThat(result.get().originalUrl()).isEqualTo("https://example.com");
    }
}
