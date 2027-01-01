package com.urlshortener.backend.integration;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.security.crypto.password.PasswordEncoder;

public class PasswordEncoderStrengthIntegrationTest extends IntegrationTestBase {

    // 指定名稱才拿得到 SecurityConfig 的正式 bean；不指定會拿到 IntegrationTestBase 的 @Primary（強度 4）
    @Autowired
    @Qualifier("passwordEncoder")
    private PasswordEncoder productionEncoder;

    @Test
    void production_encoder_uses_bcrypt_strength_12() {
        // BCrypt 雜湊的格式是 $2a$<強度>$...
        assertThat(productionEncoder.encode("any-password")).startsWith("$2a$12$");
    }
}
