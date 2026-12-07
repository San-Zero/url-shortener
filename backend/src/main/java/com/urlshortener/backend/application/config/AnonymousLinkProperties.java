package com.urlshortener.backend.application.config;

import java.time.Duration;
import org.hibernate.validator.constraints.time.DurationMax;
import org.hibernate.validator.constraints.time.DurationMin;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "app.anonymous-links")
public record AnonymousLinkProperties(
        // 匿名連結的最長存活時間：沒送 expiresAt 時用它，送得比它晚時也改成它
        // 下限：擋沒寫單位的數字（會被當成毫秒）：24、3600 都低於 1 小時
        // 上限：設定只能把期限縮短；要超過 24 小時請改這裡並經過 code review，不要只改 .env
        @DurationMin(hours = 1) @DurationMax(hours = 24) @DefaultValue("24h")
        Duration ttl) {}
