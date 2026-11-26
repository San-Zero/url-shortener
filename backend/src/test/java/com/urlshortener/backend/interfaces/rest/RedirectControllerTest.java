package com.urlshortener.backend.interfaces.rest;

import static org.assertj.core.api.Assertions.assertThat;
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
import com.urlshortener.backend.domain.exception.UrlDeactivatedException;
import com.urlshortener.backend.domain.exception.UrlExpiredException;
import com.urlshortener.backend.domain.model.RedirectTarget;
import com.urlshortener.backend.infrastructure.security.ProblemDetailResponseWriter;
import java.time.ZonedDateTime;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@Import(ProblemDetailResponseWriter.class)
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
        RedirectTarget redirectTarget = new RedirectTarget(42L, "https://example.com");
        when(urlService.resolveForRedirect("b")).thenReturn(Optional.of(redirectTarget));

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
        verify(clickService).record(eq(42L), any(ZonedDateTime.class), eq("203.0.113.0"), eq("Mozilla/5.0 test"));
    }

    // ─────────────────────────────────────────
    // GET /{shortCode} — 找不到 → 404
    // ─────────────────────────────────────────
    @Test
    void redirectToOriginalUrl_shouldReturn404_whenShortCodeNotFound() throws Exception {
        // ── Arrange ──────────────────────────────
        when(urlService.resolveForRedirect("xyz")).thenReturn(Optional.empty());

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
        when(urlService.resolveForRedirect("expired")).thenThrow(new UrlExpiredException("Url expired: expired"));

        // ── Act ──────────────────────────────────
        mockMvc.perform(get("/expired"))
                .andExpect(status().isGone())
                .andExpect(jsonPath("$.type").value("/problems/url-expired"));

        // ── Assert ───────────────────────────────
        verifyNoInteractions(clickService);
    }

    @Test
    void redirectToOriginalUrl_shouldReturn410_whenUrlInactive() throws Exception {
        // ── Arrange ──────────────────────────────
        when(urlService.resolveForRedirect("off"))
                .thenThrow(new UrlDeactivatedException("This url has been deactivated."));

        // ── Act ──────────────────────────────────
        mockMvc.perform(get("/off"))
                .andExpect(status().isGone())
                .andExpect(jsonPath("$.type").value("/problems/url-deactivated"))
                .andExpect(jsonPath("$.title").value("URL Deactivated"));

        // ── Assert ───────────────────────────────
        verifyNoInteractions(clickService);
    }

    // ─────────────────────────────────────────
    // GET /{shortCode} — 沒有UserAgent header → 一樣回傳 302 + Location
    // ─────────────────────────────────────────
    @Test
    void redirectToOriginalUrl_shouldStillReturn302_whenUserAgentHeaderIsMissing() throws Exception {
        // ── Arrange ──────────────────────────────
        RedirectTarget redirectTarget = new RedirectTarget(44L, "https://no-agent.com");
        when(urlService.resolveForRedirect("no-agent")).thenReturn(Optional.of(redirectTarget));

        // ── Act ──────────────────────────────────
        mockMvc.perform(get("/no-agent").with(req -> {
                    req.setRemoteAddr("203.0.113.7");
                    return req;
                }))
                .andExpect(status().isFound())
                .andExpect(header().string("Location", "https://no-agent.com"));

        // ── Assert ───────────────────────────────
        verify(clickService).record(eq(44L), any(ZonedDateTime.class), eq("203.0.113.0"), isNull());
    }

    @Test
    void redirectToOriginalUrl_shouldNotRecordClick_whenStoredUrlIsNotValidUri() throws Exception {
        // ── Arrange ──────────────────────────────
        RedirectTarget redirectTarget = new RedirectTarget(42L, "http://a b");
        when(urlService.resolveForRedirect("bad")).thenReturn(Optional.of(redirectTarget));

        // ── Act ──────────────────────────────────
        mockMvc.perform(get("/bad")).andExpect(status().isInternalServerError());

        verifyNoInteractions(clickService);
    }

    @ParameterizedTest(name = "{0} → {1}")
    @CsvSource(textBlock = """
          203.0.113.7,             203.0.113.0
          2001:db8:1:ffff:1:2:3:4, 2001:db8:1::
          2001:db8:ffff::,         2001:db8:ffff::
          ::ffff:203.0.113.7,      203.0.113.0
          """)
    void maskIp_shouldKeepOnlyThePrefix(String remoteAddr, String expected) {
        assertThat(RedirectController.maskIp(remoteAddr)).isEqualTo(expected);
    }

    @Test
    void maskIp_shouldReturnNull_whenRemoteAddrIsNotIpLiteral() {
        assertThat(RedirectController.maskIp("not-an-ip")).isNull();
    }

    @Test
    void truncateUserAgent_shouldTruncateUserAgent_whenLengthExceedsMax() {
        String userAgent = "a".repeat(512) + "b"; // 第 513 個字不一樣
        String truncated = RedirectController.truncateUserAgent(userAgent);
        assertThat(truncated).isEqualTo("a".repeat(512));
    }

    @Test
    void truncateUserAgent_shouldReturnSameUserAgent_whenLengthIsWithinLimit() {
        String userAgent = "a".repeat(512);
        String truncated = RedirectController.truncateUserAgent(userAgent);
        assertThat(truncated).isEqualTo(userAgent);
    }

    @Test
    void truncateUserAgent_shouldReturnNull_whenUserAgentIsNull() {
        String truncated = RedirectController.truncateUserAgent(null);
        assertThat(truncated).isNull();
    }
}
