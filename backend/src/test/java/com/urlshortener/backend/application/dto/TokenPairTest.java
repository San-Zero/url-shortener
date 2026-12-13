package com.urlshortener.backend.application.dto;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import org.junit.jupiter.api.Test;

public class TokenPairTest {

    @Test
    void tokenPair_toString_shouldNotExposeTokens() {
        TokenPair tokenPair = new TokenPair("access_token", "refresh_token", Duration.ofMinutes(1));
        String result = tokenPair.toString();

        assertThat(result).doesNotContain("access_token").doesNotContain("refresh_token");
    }
}
