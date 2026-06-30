package com.urlshortener.backend.interfaces.rest;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.urlshortener.backend.application.dto.CreateUrlResponse;
import com.urlshortener.backend.application.service.UrlService;
import com.urlshortener.backend.domain.exception.UrlNotFoundException;
import com.urlshortener.backend.domain.model.Url;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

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
        when(urlService.generateShortUrl(any(), anyString())).thenReturn(CreateUrlResponse.builder()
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
        mockMvc.perform(post("/api/urls").contentType(MediaType.APPLICATION_JSON)
                                .content("{\"originalUrl\": \"not-a-url\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.fields.originalUrl").exists());
    }

    // ─────────────────────────────────────────
    // GET /{shortCode} — 找得到 → 302 + Location
    // ─────────────────────────────────────────
    @Test
    void redirectToOriginalUrl_shouldReturn302WithLocationHeader() throws Exception {
        Url url = Url.builder().id(1L).shortCode("b").originalUrl("https://example.com").build();

        when(urlService.findByShortCode("b")).thenReturn(Optional.of(url));

        mockMvc.perform(get("/api/urls/b"))
                .andExpect(status().isFound())
                .andExpect(header().string("Location", "https://example.com"));
    }

    // ─────────────────────────────────────────
    // GET /{shortCode} — 找不到 → 404
    // ─────────────────────────────────────────
    @Test
    void redirectToOriginalUrl_shouldReturn404_whenShortCodeNotFound() throws Exception {
        when(urlService.findByShortCode("xyz")).thenThrow(new UrlNotFoundException("Short code not found: xyz"));

        mockMvc.perform(get("/api/urls/xyz"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("URL_NOT_FOUND"));
    }
}