package com.urlshortener.backend.infrastructure.security;

import java.time.Duration;
import org.hibernate.validator.constraints.time.DurationMax;
import org.hibernate.validator.constraints.time.DurationMin;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "jwt")
public record JwtProperties(
        // 下限也擋住沒寫單位的數字（會被當成毫秒）：15、3600、86400 都低於 5 分鐘
        // 上限＝被偷的 access token 最多能用多久，也是登出或鎖帳號後它還能用多久（access token 不查 DB，無法作廢）；
        // 要更長的登入時間請靠 refresh token 換新，不要放寬這裡
        @DurationMin(minutes = 5) @DurationMax(hours = 1) @DefaultValue("15m")
        Duration expiration) {}
