package com.urlshortener.backend.application.dto;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

public class AuthRequestTest {

    private static final String MIXED = "cafe\u0301１２３４"; // e＋組合重音符、全形數字
    private static final String NFKC = "caf\u00e91234"; // 只有 NFKC 會得到這個

    @Test
    void loginRequest_toString_shouldNotExposeCredentials() {
        String email = "a@example.com";
        String password = "hunter2-secret";

        String text = new LoginRequest(email, password).toString();

        assertThat(text).doesNotContain(password).doesNotContain(email);
    }

    @Test
    void registerRequest_toString_shouldNotExposeCredentials() {
        String email = "a@example.com";
        String password = "hunter2-secret";

        String text = new RegisterRequest(email, password).toString();

        assertThat(text).doesNotContain(password).doesNotContain(email);
    }

    @Test
    void refreshRequest_toString_shouldNotExposeCredentials() {
        String refreshToken = "hunter2-secret";
        String text = new RefreshRequest(refreshToken).toString();

        assertThat(text).doesNotContain(refreshToken);
    }

    @Test
    void logoutRequest_toString_shouldNotExposeCredentials() {
        String refreshToken = "hunter2-secret";
        String text = new LogoutRequest(refreshToken).toString();

        assertThat(text).doesNotContain(refreshToken);
    }

    @Test
    void loginRequest_shouldNormalizePasswordWithNfkc() {
        assertThat(MIXED).isNotEqualTo(NFKC); // 前提：看起來很像，但是不同的字串

        assertThat(new LoginRequest("a@example.com", MIXED).password()).isEqualTo(NFKC);
    }

    @Test
    void registerRequest_shouldNormalizePasswordWithNfkc() {
        assertThat(MIXED).isNotEqualTo(NFKC); // 前提：看起來很像，但是不同的字串

        assertThat(new RegisterRequest("a@example.com", MIXED).password()).isEqualTo(NFKC);
    }
}
