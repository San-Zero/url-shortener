package com.urlshortener.backend.infrastructure.security;

import jakarta.validation.constraints.Pattern;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "app.cors")
public record CorsProperties(
        // 只收確切的來源（協定＋主機＋可選的 port）：allowedOrigins 照字面比對，* 或 *.sanzero.me 不會報錯、只會讓前端全部失效。
        // 要開放更多來源就逐一列出；不要改用 allowedOriginPatterns：同 site 的子網域會因此能帶 cookie 讀 API
        @DefaultValue List<@Pattern(regexp = "https?://[a-z0-9.-]+(:[0-9]{1,5})?") String> allowedOrigins) {}
