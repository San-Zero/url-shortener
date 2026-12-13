package com.urlshortener.backend.integration;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.MockMvc;

@AutoConfigureMockMvc
public class CorsIntegrationTest extends IntegrationTestBase {

    private static final String FRONTEND = "https://url-app.sanzero.me";

    @SuppressWarnings("SpringJavaInjectionPointsAutowiringInspection")
    @Autowired
    MockMvc mockMvc;

    // 斷言 header，不只看狀態碼：設定沒接上時預檢也可能回 200，只是沒有任何 Access-Control-* header
    @Test
    void preflight_shouldPass_whenOriginIsAllowed() throws Exception {
        mockMvc.perform(options("/api/urls")
                        .header(HttpHeaders.ORIGIN, FRONTEND)
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST")
                        .header(
                                HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS,
                                "authorization, content-type, x-csrf-protection"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, FRONTEND))
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_METHODS, "GET,POST,DELETE"))
                .andExpect(header().string(
                                HttpHeaders.ACCESS_CONTROL_ALLOW_HEADERS,
                                "authorization, content-type, x-csrf-protection"))
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_CREDENTIALS, "true"))
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_MAX_AGE, "7200"));
    }

    // 同 site 的其他子網域、協定不同、只比對開頭會被騙的網域、無關的網站
    @ParameterizedTest
    @ValueSource(
            strings = {
                "https://blog.sanzero.me",
                "http://url-app.sanzero.me",
                "https://url-app.sanzero.me.evil.com",
                "https://evil.example"
            })
    void preflight_shouldBeRefused_whenOriginIsNotAllowed(String origin) throws Exception {
        mockMvc.perform(options("/api/urls")
                        .header(HttpHeaders.ORIGIN, origin)
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST"))
                .andExpect(status().isForbidden())
                .andExpect(header().doesNotExist(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN));
    }

    // 前端收到 401 才會去 refresh、讀 Retry-After 才知道要等多久：錯誤回應也要帶 CORS header
    @Test
    void errorResponse_shouldBeReadable_whenOriginIsAllowed() throws Exception {
        mockMvc.perform(get("/api/urls").header(HttpHeaders.ORIGIN, FRONTEND))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, FRONTEND))
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_EXPOSE_HEADERS, containsString("X-Request-ID")))
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_EXPOSE_HEADERS, containsString("Retry-After")));
    }

    // 60 次超過整合測試裡 login 的 capacity（50）：預檢一旦會被限流，第 51 次就不是 200
    @Test
    void preflight_shouldNotBeRateLimited() throws Exception {
        for (int i = 0; i < 60; i++) {
            mockMvc.perform(options("/api/auth/login")
                            .header(HttpHeaders.ORIGIN, FRONTEND)
                            .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST"))
                    .andExpect(status().isOk());
        }
    }
}
