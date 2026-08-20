package com.urlshortener.backend.infrastructure.cache;

import java.time.Duration;
import java.time.ZonedDateTime;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

@Service
public class RedisCacheService {

    private static final String URL_CACHE_PREFIX = "url:";

    @Value("${cache.ttl-hours:24}")
    private Long defaultExpiration;

    private final StringRedisTemplate stringRedisTemplate;

    public RedisCacheService(StringRedisTemplate stringRedisTemplate) {
        this.stringRedisTemplate = stringRedisTemplate;
    }

    public void set(String shortCode, String originalUrl) {
        stringRedisTemplate
                .opsForValue()
                .set(URL_CACHE_PREFIX + shortCode, originalUrl, Duration.ofHours(defaultExpiration));
    }

    public void set(String shortCode, String originalUrl, ZonedDateTime expiresAt) {
        if (expiresAt == null) {
            // If the expiration time is not set, use the default expiration time
            set(shortCode, originalUrl);
        } else if (expiresAt.isBefore(ZonedDateTime.now())) {
            // If the expiration time is in the past, do not cache the URL
            stringRedisTemplate.delete(URL_CACHE_PREFIX + shortCode);
        } else {
            // Calculate the remaining time until expiration and set the cache with the minimum of the remaining time
            // and the default expiration time
            long defaultSeconds = Duration.ofHours(defaultExpiration).toSeconds();
            long remainingSeconds =
                    Duration.between(ZonedDateTime.now(), expiresAt).toSeconds();
            long ttl = Math.min(remainingSeconds, defaultSeconds);
            stringRedisTemplate.opsForValue().set(URL_CACHE_PREFIX + shortCode, originalUrl, Duration.ofSeconds(ttl));
        }
    }

    public Optional<String> get(String shortCode) {
        String value = stringRedisTemplate.opsForValue().get(URL_CACHE_PREFIX + shortCode);
        return Optional.ofNullable(value);
    }
}
