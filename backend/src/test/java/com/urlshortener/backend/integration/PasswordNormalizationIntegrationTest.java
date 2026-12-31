package com.urlshortener.backend.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@AutoConfigureMockMvc
public class PasswordNormalizationIntegrationTest extends IntegrationTestBase {

    @SuppressWarnings("SpringJavaInjectionPointsAutowiringInspection")
    @Autowired
    MockMvc mockMvc;

    @Test
    void login_shouldSucceed_whenPasswordTypedInDifferentUnicodeForms() throws Exception {
        String nfc = "caf\u00e9-long-password"; // é 是一個 code point
        String nfd = "cafe\u0301-long-password"; // e＋組合重音符
        assertThat(nfd).isNotEqualTo(nfc); // 前提：修之前 BCrypt 會收到不同的 bytes

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                                 {"email":"normalization@example.com","password":"%s"}
                                                 """.formatted(nfc)))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/auth/login")
                        .header("X-CSRF-Protection", "1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                                 {"email":"normalization@example.com","password":"%s"}
                                                 """.formatted(nfd)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isString());
    }
}
