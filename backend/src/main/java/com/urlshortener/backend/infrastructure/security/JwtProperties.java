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
        // 上限＝被偷的 token 最多能用多久（B-01 之前沒有作廢機制）；要更長的登入時間請用 refresh token，不要放寬這裡
        @DurationMin(minutes = 5) @DurationMax(hours = 1) @DefaultValue("15m")
        Duration expiration) {}
