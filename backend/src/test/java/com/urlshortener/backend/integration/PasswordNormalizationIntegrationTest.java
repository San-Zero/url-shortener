package com.urlshortener.backend.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@AutoConfigureMockMvc
public class PasswordNormalizationIntegrationTest extends IntegrationTestBase {

    @Autowired
    MockMvc mockMvc;

    @Test
    void login_shouldSucceed_whenPasswordTypedInDifferentUnicodeForms() throws Exception {
        String nfc = "caf\u00e9-password"; // é 是一個 code point
        String nfd = "cafe\u0301-password"; // e＋組合重音符
        assertThat(nfd).isNotEqualTo(nfc); // 前提：修之前 BCrypt 會收到不同的 bytes

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                                 {"email":"normalization@example.com","password":"%s"}
                                                 """.formatted(nfc)))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                                 {"email":"normalization@example.com","password":"%s"}
                                                 """.formatted(nfd)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isString());
    }
}
