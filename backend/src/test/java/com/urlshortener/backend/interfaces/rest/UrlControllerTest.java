package com.urlshortener.backend.interfaces.rest;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.nullValue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.urlshortener.backend.application.dto.CreateUrlResponse;
import com.urlshortener.backend.application.dto.UrlListResponse;
import com.urlshortener.backend.application.dto.UrlSummary;
import com.urlshortener.backend.application.service.UrlService;
import com.urlshortener.backend.domain.exception.AnonymousQuotaExhaustedException;
import com.urlshortener.backend.domain.exception.DailyLinkLimitReachedException;
import com.urlshortener.backend.domain.model.PageQuery;
import com.urlshortener.backend.domain.model.SortDirection;
import com.urlshortener.backend.domain.model.SortField;
import com.urlshortener.backend.infrastructure.security.ProblemDetailResponseWriter;
import java.time.Duration;
import java.time.ZonedDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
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
    void createShortUrl_shouldReturn429WithRetryAfter_whenDailyLinkLimitIsReached() throws Exception {
        when(urlService.generateShortUrl(any(), eq("test@example.com")))
                .thenThrow(new DailyLinkLimitReachedException(
                        "Daily link creation limit has been reached for now.", Duration.ofMillis(1500)));

        mockMvc.perform(post("/api/urls")
                        .principal(() -> "test@example.com")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"originalUrl\": \"https://example.com\"}"))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.type").value("/problems/daily-link-limit-reached"))
                .andExpect(jsonPath("$.title").value("Daily Link Limit Reached"))
                .andExpect(header().string(HttpHeaders.RETRY_AFTER, "2"));
    }

    @Test
    void listUrls_shouldReturnOwnKeysOnly() throws Exception {
        UrlSummary summary = new UrlSummary(
                "b", "https://example.com", null, ZonedDateTime.parse("2026-12-11T00:00:00Z"), null, true);
        when(urlService.listUrls("test@example.com", new PageQuery(0, 20, SortField.CREATED, SortDirection.DESC)))
                .thenReturn(new UrlListResponse(List.of(summary), 0, 20, 21, 2));

        mockMvc.perform(get("/api/urls").principal(() -> "test@example.com"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].shortCode").value("b"))
                .andExpect(jsonPath("$.items[0].originalUrl").value("https://example.com"))
                .andExpect(jsonPath("$.items[0].customAlias").value(nullValue()))
                .andExpect(jsonPath("$.items[0].createdAt").value("2026-12-11T00:00:00Z"))
                .andExpect(jsonPath("$.items[0].expiresAt").value(nullValue()))
                .andExpect(jsonPath("$.items[0].active").value(true))
                .andExpect(jsonPath("$.items[0].length()").value(6)) // 多一個 key（例如 id）就紅
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(20))
                .andExpect(jsonPath("$.total").value(21))
                .andExpect(jsonPath("$.totalPages").value(2))
                .andExpect(jsonPath("$.length()").value(5));
    }

    @ParameterizedTest
    @ValueSource(strings = {"asc", "ASC", "Asc"})
    void listUrls_shouldAcceptDirectionInAnyCase(String direction) throws Exception {
        mockMvc.perform(get("/api/urls")
                        .param("sort", "created")
                        .param("direction", direction)
                        .principal(() -> "test@example.com"))
                .andExpect(status().isOk());
        verify(urlService).listUrls("test@example.com", new PageQuery(0, 20, SortField.CREATED, SortDirection.ASC));
    }

    @ParameterizedTest
    @CsvSource({"page, 0", "size, 1", "size, 100"})
    void listUrls_shouldReturn200_whenParamIsOnTheBoundary(String param, String value) throws Exception {
        mockMvc.perform(get("/api/urls").param(param, value).principal(() -> "test@example.com"))
                .andExpect(status().isOk());
    }

    @ParameterizedTest
    @CsvSource({"page, -1", "size, 0", "size, 101"})
    void listUrls_shouldReturn400_whenParamIsOutOfRange(String param, String value) throws Exception {
        mockMvc.perform(get("/api/urls").param(param, value).principal(() -> "test@example.com"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.type").value("/problems/validation-error"))
                .andExpect(jsonPath("$.errors.length()").value(1))
                .andExpect(jsonPath("$.errors[0].field").value(param));
    }

    @Test
    void listUrls_shouldReturnEveryViolation_whenPageAndSizeAreBothOutOfRange() throws Exception {
        mockMvc.perform(get("/api/urls")
                        .param("size", "1000")
                        .param("page", "-1")
                        .principal(() -> "test@example.com"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.length()").value(2))
                .andExpect(jsonPath("$.errors[0].field").value("page"))
                .andExpect(jsonPath("$.errors[0].detail").value("must be greater than or equal to 0"))
                .andExpect(jsonPath("$.errors[1].field").value("size"))
                .andExpect(jsonPath("$.errors[1].detail").value("must be less than or equal to 100"));
    }

    @ParameterizedTest
    @CsvSource({"page, abc", "size, 1.5", "sort, originalUrl", "direction, nope"})
    void listUrls_shouldReturn400WithoutEchoingTheValue_whenParamHasTheWrongType(String param, String value)
            throws Exception {
        mockMvc.perform(get("/api/urls").param(param, value).principal(() -> "test@example.com"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.type").value("/problems/validation-error"))
                .andExpect(jsonPath("$.detail").value("Request validation failed"))
                .andExpect(jsonPath("$.errors.length()").value(1))
                .andExpect(jsonPath("$.errors[0].field").value(param))
                .andExpect(jsonPath("$.errors[0].detail").value("has the wrong type"));
    }

    @Test
    void deactivate_shouldReturn204AndPassCodeAndEmail() throws Exception {
        mockMvc.perform(delete("/api/urls/b").principal(() -> "owner@example.com"))
                .andExpect(status().isNoContent());
        verify(urlService).deactivate("b", "owner@example.com");
    }
}
