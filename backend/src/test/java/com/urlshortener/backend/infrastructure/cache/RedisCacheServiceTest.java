package com.urlshortener.backend.infrastructure.cache;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.urlshortener.backend.domain.model.Url;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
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

    RedisCacheService redisCacheService;

    @BeforeEach
    void setUp() {
        ObjectMapper objectMapper = Jackson2ObjectMapperBuilder.json().build();
        Clock clock = Clock.fixed(Instant.parse("2026-01-01T11:59:59.400Z"), ZoneOffset.UTC);
        redisCacheService = new RedisCacheService(redisTemplate, objectMapper, clock, 12L);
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
    void get_shouldReadExistingV2Json() {
        when(redisTemplate.opsForValue()).thenReturn(ops);
        when(ops.get("url:v2:abc")).thenReturn(V2_JSON);

        Optional<Url> result = redisCacheService.get("abc");

        assertThat(result).isPresent();
        assertThat(result.get().getId()).isEqualTo(42L);
        assertThat(result.get().getOriginalUrl()).isEqualTo("https://example.com");
    }
}
