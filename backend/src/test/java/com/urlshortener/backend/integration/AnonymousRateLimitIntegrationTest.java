package com.urlshortener.backend.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.urlshortener.backend.infrastructure.persistence.SpringDataUrlRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

@AutoConfigureMockMvc
@TestPropertySource(
        properties = {
            "app.anonymous-links.enabled=true",
            "rate-limit.anonymous-create.capacity=" + AnonymousRateLimitIntegrationTest.ANONYMOUS_CAPACITY
        })
public class AnonymousRateLimitIntegrationTest extends IntegrationTestBase {

    @SuppressWarnings("SpringJavaInjectionPointsAutowiringInspection")
    @Autowired
    MockMvc mockMvc;

    @Autowired
    SpringDataUrlRepository urlRepo;

    static final int ANONYMOUS_CAPACITY = 2;

    @BeforeEach
    void setUp() {
        urlRepo.deleteAll();
    }

    @Test
    void create_shouldReturn429_whenAnonymousCapacityExhausted() throws Exception {
        for (int i = 0; i < ANONYMOUS_CAPACITY; i++) {
            mockMvc.perform(post("/api/urls")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"originalUrl\":\"https://example.com/a\"}"))
                    .andExpect(status().isCreated());
        }

        mockMvc.perform(post("/api/urls")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"originalUrl\":\"https://example.com/a\"}"))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists("Retry-After"));
    }

    @Test
    void create_shouldReturn401EveryTime_whenAuthorizationHeaderGarbage() throws Exception {
        for (int i = 0; i < ANONYMOUS_CAPACITY + 1; i++) {
            mockMvc.perform(post("/api/urls")
                            .header("Authorization", "Bearer garbage")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"originalUrl\":\"https://example.com/a\"}"))
                    .andExpect(status().isUnauthorized());
        }

        assertThat(urlRepo.count()).isZero();
    }
}
