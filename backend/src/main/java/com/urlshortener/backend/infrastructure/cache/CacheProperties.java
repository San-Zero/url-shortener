package com.urlshortener.backend.infrastructure.cache;

import java.time.Duration;
import org.hibernate.validator.constraints.time.DurationMin;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "cache")
public record CacheProperties(
        // 不是 millis = 1：set() 有期限的分支用 toSeconds() 捨去，不到 1 秒會安靜地不寫 cache
        @DurationMin(seconds = 1) @DefaultValue("12h") Duration ttl) {}
