package com.urlshortener.backend.infrastructure.cache;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.urlshortener.backend.domain.model.RedirectTarget;
import com.urlshortener.backend.domain.model.Url;
import com.urlshortener.backend.domain.port.UrlCache;
import java.time.Clock;
import java.time.Duration;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.Optional;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

@Service
@Slf4j
public class RedisCacheService implements UrlCache {

    // CachedUrl 的格式有 breaking change 時，一起把這裡的版本號 +1
    private static final String URL_CACHE_PREFIX = "url:v2:";

    private final StringRedisTemplate stringRedisTemplate;
    private final ObjectMapper objectMapper;
    private final Clock clock;
    private final CacheProperties cacheProperties;

    public RedisCacheService(
            StringRedisTemplate stringRedisTemplate,
            ObjectMapper objectMapper,
            Clock clock,
            CacheProperties cacheProperties) {
        this.stringRedisTemplate = stringRedisTemplate;
        this.objectMapper = objectMapper;
        this.clock = clock;
        this.cacheProperties = cacheProperties;
    }

    @Override
    public void set(String shortCode, Url url) {
        // 只讀一次時間：讀兩次時，中間跨過 expiresAt 會算出 -1，Spring 把 -1 當「永不過期」
        ZonedDateTime now = ZonedDateTime.now(clock);

        if (url.getExpiresAt() == null) {
            // If the expiration time is not set, use the default expiration time
            stringRedisTemplate.opsForValue().set(URL_CACHE_PREFIX + shortCode, toJson(url), cacheProperties.ttl());
        } else if (url.getExpiresAt().isBefore(now)) {
            // If the expiration time is in the past, do not cache the URL
            stringRedisTemplate.delete(URL_CACHE_PREFIX + shortCode);
        } else {
            // Calculate the remaining time until expiration and set the cache with the minimum of the remaining time
            // and the default expiration time
            long defaultSeconds = cacheProperties.ttl().toSeconds();
            long remainingSeconds = Duration.between(now, url.getExpiresAt()).toSeconds();
            long ttl = Math.min(remainingSeconds, defaultSeconds);

            if (ttl < 1) {
                // Duration.toSeconds() 捨去 → 0，Redis 拒絕 EX 0。
                // 不湊成最少 1 秒：URL 過期後 cache 還在，會回 302 而不是 410
                return;
            }

            stringRedisTemplate.opsForValue().set(URL_CACHE_PREFIX + shortCode, toJson(url), Duration.ofSeconds(ttl));
        }
    }

    @Override
    public Optional<RedirectTarget> get(String shortCode) {
        String key = URL_CACHE_PREFIX + shortCode;
        String value = stringRedisTemplate.opsForValue().get(key);

        if (value == null) {
            return Optional.empty();
        }

        CachedUrl cachedUrl;
        try {
            cachedUrl = objectMapper.readValue(value, CachedUrl.class);
        } catch (JsonProcessingException e) {
            log.atWarn()
                    .setMessage("Unreadable cache value for key {}, falling back to DB")
                    .addArgument(key)
                    .addKeyValue("cacheKey", key)
                    .setCause(e)
                    .log();
            return Optional.empty();
        }
        return Optional.of(new RedirectTarget(cachedUrl.id(), cachedUrl.originalUrl()));
    }

    @Override
    public void evict(Url url) {
        // key 是請求時打的 code → 同一條 URL 可能存在 short code 和 alias 兩個 key 底下，兩個都要清
        ArrayList<String> keys = new ArrayList<>();
        keys.add(URL_CACHE_PREFIX + url.getShortCode());

        if (url.getCustomAlias() != null) {
            keys.add(URL_CACHE_PREFIX + url.getCustomAlias());
        }

        stringRedisTemplate.delete(keys); // 一次 DEL；key 不存在不會報錯
    }

    private String toJson(Url url) {
        try {
            return objectMapper.writeValueAsString(new CachedUrl(url.getId(), url.getOriginalUrl()));
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Cannot serialize CachedUrl", e);
        }
    }

    private record CachedUrl(Long id, String originalUrl) {}
}
