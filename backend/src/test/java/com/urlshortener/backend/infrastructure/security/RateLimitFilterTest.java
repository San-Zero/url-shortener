package com.urlshortener.backend.infrastructure.security;

import static org.assertj.core.api.AssertionsForClassTypes.assertThat;

import jakarta.servlet.ServletException;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

public class RateLimitFilterTest {

    private final RateLimitFilter filter = new RateLimitFilter(new RateLimitProperties(10L, 1L, 6000L));

    private static MockHttpServletRequest req(String method, String uri) {
        return new MockHttpServletRequest(method, uri);
    }

    @Test
    void onlyExactPostToApiUrlsIsRateLimited() throws ServletException {
        // 應該被限流
        assertThat(filter.shouldNotFilter(req("POST", "/api/urls"))).isFalse();

        // 不該被限流 —— 這幾條就是坑 2 的迴歸測試
        assertThat(filter.shouldNotFilter(req("GET", "/api/urls"))).isTrue(); // 不同 method
        assertThat(filter.shouldNotFilter(req("POST", "/api/urls/bulk"))).isTrue(); // 子資源
        assertThat(filter.shouldNotFilter(req("POST", "/api/urls-export"))).isTrue(); // 前綴撞名
        assertThat(filter.shouldNotFilter(req("POST", "/api/auth/login"))).isTrue(); // 無關路徑
    }
}
