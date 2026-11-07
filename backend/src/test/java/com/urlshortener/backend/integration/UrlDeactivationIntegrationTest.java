package com.urlshortener.backend.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.urlshortener.backend.application.dto.CreateUrlRequest;
import com.urlshortener.backend.application.dto.CreateUrlResponse;
import com.urlshortener.backend.application.dto.RegisterRequest;
import com.urlshortener.backend.application.service.UrlService;
import com.urlshortener.backend.application.service.UserService;
import com.urlshortener.backend.domain.model.User;
import com.urlshortener.backend.infrastructure.security.JwtTokenProvider;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.test.web.servlet.MockMvc;

@AutoConfigureMockMvc
public class UrlDeactivationIntegrationTest extends IntegrationTestBase {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    UrlService urlService;

    @Autowired
    StringRedisTemplate redisTemplate;

    @Autowired
    JwtTokenProvider jwtTokenProvider;

    @Autowired
    private UserService userService;

    @Test
    void deactivate_shouldTurnBothCodesInto410_evenWhenBothAreCached() throws Exception {
        // ── Arrange ──────────────────────────────
        // 不走 /api/auth/register、/login、POST /api/urls：三個都有限流，而且所有測試共用額度
        String email = "deactivate-owner@example.com";
        User owner = userService.register(new RegisterRequest(email, "password123"));
        CreateUrlResponse created =
                urlService.generateShortUrl(new CreateUrlRequest("https://example.com", "deact-promo", null), email);

        String shortCode = created.getShortCode();
        String token = jwtTokenProvider.generateToken(email, owner.getId());

        // 兩個 key 都寫進 cache
        mockMvc.perform(get("/" + shortCode)).andExpect(status().isFound());
        mockMvc.perform(get("/deact-promo")).andExpect(status().isFound());

        // 前提斷言：沒有這兩行，測試可能根本沒走到 cache 命中的路徑
        assertThat(redisTemplate.hasKey("url:v2:" + shortCode)).isTrue();
        assertThat(redisTemplate.hasKey("url:v2:deact-promo")).isTrue();

        // ── Act ──────────────────────────────────
        mockMvc.perform(delete("/api/urls/deact-promo").header("Authorization", "Bearer " + token))
                .andExpect(status().isNoContent());

        // ── Assert ───────────────────────────────
        // 用 alias 停用的 → short code 那個 key 也要清掉
        mockMvc.perform(get("/" + shortCode))
                .andExpect(status().isGone())
                .andExpect(jsonPath("$.type").value("/problems/url-deactivated"));
        mockMvc.perform(get("/deact-promo")).andExpect(status().isGone());
    }
}
