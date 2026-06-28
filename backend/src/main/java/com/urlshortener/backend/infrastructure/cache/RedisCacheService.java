package com.urlshortener.backend.infrastructure.cache;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.Optional;

@Service
public class RedisCacheService {
    private static final String URL_CACHE_PREFIX = "url:";

    @Value("${cache.ttl-hours:24}")
    private Long expiration;
    private final StringRedisTemplate stringRedisTemplate;

    public RedisCacheService(StringRedisTemplate stringRedisTemplate) {
        this.stringRedisTemplate = stringRedisTemplate;
    }

    public void set(String shortCode, String originalUrl) {
        stringRedisTemplate.opsForValue().set(URL_CACHE_PREFIX + shortCode, originalUrl, Duration.ofHours(expiration));
    }

    public Optional<String> get(String shortCode) {
        String value = stringRedisTemplate.opsForValue().get(URL_CACHE_PREFIX + shortCode);
        return Optional.ofNullable(value);
    }
}