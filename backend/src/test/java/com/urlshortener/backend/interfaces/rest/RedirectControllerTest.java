package com.urlshortener.backend.interfaces.rest;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.urlshortener.backend.application.service.UrlService;
import com.urlshortener.backend.domain.exception.UrlNotFoundException;
import com.urlshortener.backend.domain.model.Url;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(RedirectController.class)
@AutoConfigureMockMvc(addFilters = false)
public class RedirectControllerTest {

    @Autowired
    MockMvc mockMvc;

    @MockitoBean
    UrlService urlService;

    // ─────────────────────────────────────────
    // GET /{shortCode} — 找得到 → 302 + Location
    // ─────────────────────────────────────────
    @Test
    void redirectToOriginalUrl_shouldReturn302WithLocationHeader() throws Exception {
        Url url = Url.builder()
                .id(1L)
                .shortCode("b")
                .originalUrl("https://example.com")
                .build();

        when(urlService.findByShortCode("b")).thenReturn(Optional.of(url));

        mockMvc.perform(get("/b"))
                .andExpect(status().isFound())
                .andExpect(header().string("Location", "https://example.com"));
    }

    // ─────────────────────────────────────────
    // GET /{shortCode} — 找不到 → 404
    // ─────────────────────────────────────────
    @Test
    void redirectToOriginalUrl_shouldReturn404_whenShortCodeNotFound() throws Exception {
        when(urlService.findByShortCode("xyz")).thenThrow(new UrlNotFoundException("Short code not found: xyz"));

        mockMvc.perform(get("/xyz"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("URL_NOT_FOUND"));
    }
}
