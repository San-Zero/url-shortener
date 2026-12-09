package com.urlshortener.backend.interfaces.rest;

import static org.hamcrest.Matchers.hasItem;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.urlshortener.backend.application.dto.CreateUrlResponse;
import com.urlshortener.backend.application.service.UrlService;
import com.urlshortener.backend.domain.exception.AnonymousQuotaExhaustedException;
import com.urlshortener.backend.infrastructure.security.ProblemDetailResponseWriter;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@Import(ProblemDetailResponseWriter.class)
@WebMvcTest(UrlController.class)
@AutoConfigureMockMvc(addFilters = false)
public class UrlControllerTest {

    @Autowired
    MockMvc mockMvc;

    @MockitoBean
    UrlService urlService;

    // ─────────────────────────────────────────
    // POST /api/urls — Happy Path
    // ─────────────────────────────────────────
    @Test
    void createShortUrl_shouldReturn201WithShortCode() throws Exception {
        when(urlService.generateShortUrl(any(), anyString()))
                .thenReturn(CreateUrlResponse.builder()
                        .shortCode("b")
                        .originalUrl("https://example.com")
                        .build());

        mockMvc.perform(post("/api/urls")
                        .principal(() -> "test@example.com")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"originalUrl\": \"https://example.com\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.shortCode").value("b"))
                .andExpect(jsonPath("$.originalUrl").value("https://example.com"));
    }

    // ─────────────────────────────────────────
    // POST /api/urls — 無效 URL → 400
    // ─────────────────────────────────────────
    @Test
    void createShortUrl_shouldReturn400_whenUrlIsInvalid() throws Exception {
        mockMvc.perform(post("/api/urls")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"originalUrl\": \"not-a-url\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.type").value("/problems/validation-error"))
                .andExpect(jsonPath("$.errors[*].field", hasItem("originalUrl")));
    }

    @Test
    void createShortUrl_shouldReturn400_whenUrlExceedsMaxLength() throws Exception {
        String url = "https://example.com/" + "a".repeat(2029); // 20 + 2029 = 2049

        mockMvc.perform(post("/api/urls")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"originalUrl\": \"" + url + "\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.type").value("/problems/validation-error"))
                .andExpect(jsonPath("$.errors[*].field").value("originalUrl"))
                .andExpect(jsonPath("$.errors[*].detail")
                        .value("originalUrl must not exceed 2048 characters after percent-encoding"));
    }

    @Test
    void createShortUrl_shouldReturn429WithoutRetryAfter_whenAnonymousQuotaIsExhausted() throws Exception {
        when(urlService.generateShortUrl(any(), isNull()))
                .thenThrow(
                        new AnonymousQuotaExhaustedException("Anonymous link creation has reached its limit for now."));

        mockMvc.perform(post("/api/urls")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"originalUrl\": \"https://example.com\"}"))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.type").value("/problems/anonymous-quota-exhausted"))
                .andExpect(jsonPath("$.title").value("Anonymous Quota Exhausted"))
                .andExpect(header().doesNotExist(HttpHeaders.RETRY_AFTER));
    }

    @Test
    void deactivate_shouldReturn204AndPassCodeAndEmail() throws Exception {
        mockMvc.perform(delete("/api/urls/b").principal(() -> "owner@example.com"))
                .andExpect(status().isNoContent());
        verify(urlService).deactivate("b", "owner@example.com");
    }
}
