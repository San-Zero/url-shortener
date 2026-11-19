package com.urlshortener.backend.application.config;

import java.time.Duration;
import org.hibernate.validator.constraints.time.DurationMax;
import org.hibernate.validator.constraints.time.DurationMin;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "refresh-token")
public record RefreshTokenProperties(
        // 下限＝access token 的上限（比它短就沒意義），也擋沒寫單位的數字（會被當成毫秒）：7、3600 都低於 1 小時
        // 上限：登入能維持多久是安全決策，要超過 30 天請改這裡並經過 code review，不要只改 .env
        @DurationMin(hours = 1) @DurationMax(days = 30) @DefaultValue("7d")
        Duration expiration) {}
