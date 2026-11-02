package com.urlshortener.backend.interfaces.rest;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.urlshortener.backend.application.service.ClickService;
import com.urlshortener.backend.application.service.UrlService;
import com.urlshortener.backend.domain.exception.UrlExpiredException;
import com.urlshortener.backend.domain.model.Url;
import java.time.ZonedDateTime;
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

    @MockitoBean
    ClickService clickService;

    // ─────────────────────────────────────────
    // GET /{shortCode} — 找得到 → 302 + Location
    // ─────────────────────────────────────────
    @Test
    void redirectToOriginalUrl_shouldReturn302AndRecordClick() throws Exception {
        // ── Arrange ──────────────────────────────
        Url url = Url.builder()
                .id(42L)
                .shortCode("b")
                .originalUrl("https://example.com")
                .build();
        when(urlService.findByShortCode("b")).thenReturn(Optional.of(url));

        // ── Act ──────────────────────────────────
        mockMvc.perform(get("/b")
                        .with(req -> {
                            req.setRemoteAddr("203.0.113.7");
                            return req;
                        })
                        .header("User-Agent", "Mozilla/5.0 test"))
                .andExpect(status().isFound())
                .andExpect(header().string("Location", "https://example.com"));

        // ── Assert ───────────────────────────────
        verify(clickService).record(eq(42L), any(ZonedDateTime.class), eq("203.0.113.7"), eq("Mozilla/5.0 test"));
    }

    // ─────────────────────────────────────────
    // GET /{shortCode} — 找不到 → 404
    // ─────────────────────────────────────────
    @Test
    void redirectToOriginalUrl_shouldReturn404_whenShortCodeNotFound() throws Exception {
        // ── Arrange ──────────────────────────────
        when(urlService.findByShortCode("xyz")).thenReturn(Optional.empty());

        // ── Act ──────────────────────────────────
        mockMvc.perform(get("/xyz"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.type").value("/problems/url-not-found"));

        // ── Assert ───────────────────────────────
        verifyNoInteractions(clickService);
    }

    // ─────────────────────────────────────────
    // GET /{shortCode} — 已過期 → 410
    // ─────────────────────────────────────────
    @Test
    void redirectToOriginalUrl_shouldReturn410_whenUrlExpired() throws Exception {
        // ── Arrange ──────────────────────────────
        when(urlService.findByShortCode("expired")).thenThrow(new UrlExpiredException("Url expired: expired"));

        // ── Act ──────────────────────────────────
        mockMvc.perform(get("/expired"))
                .andExpect(status().isGone())
                .andExpect(jsonPath("$.type").value("/problems/url-expired"));

        // ── Assert ───────────────────────────────
        verifyNoInteractions(clickService);
    }

    // ─────────────────────────────────────────
    // GET /{shortCode} — 沒有UserAgent header → 一樣回傳 302 + Location
    // ─────────────────────────────────────────
    @Test
    void redirectToOriginalUrl_shouldStillReturn302_whenUserAgentHeaderIsMissing() throws Exception {
        // ── Arrange ──────────────────────────────
        Url url = Url.builder()
                .id(44L)
                .shortCode("no-agent")
                .originalUrl("https://no-agent.com")
                .build();
        when(urlService.findByShortCode("no-agent")).thenReturn(Optional.of(url));

        // ── Act ──────────────────────────────────
        mockMvc.perform(get("/no-agent").with(req -> {
                    req.setRemoteAddr("203.0.113.7");
                    return req;
                }))
                .andExpect(status().isFound())
                .andExpect(header().string("Location", "https://no-agent.com"));

        // ── Assert ───────────────────────────────
        verify(clickService).record(eq(44L), any(ZonedDateTime.class), eq("203.0.113.7"), isNull());
    }
}
