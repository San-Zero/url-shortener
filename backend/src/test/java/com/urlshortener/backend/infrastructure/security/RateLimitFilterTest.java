package com.urlshortener.backend.infrastructure.security;

import static org.assertj.core.api.AssertionsForClassTypes.assertThat;

import jakarta.servlet.ServletException;
import java.io.IOException;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.http.MediaType;
import org.springframework.http.converter.json.Jackson2ObjectMapperBuilder;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

public class RateLimitFilterTest {

    private static final int LOGIN_CAPACITY = 5;

    private static final String TEST_IP = "1.1.1.1";

    private static final String OTHER_IP = "2.2.2.2";

    private final RateLimitFilter filter = new RateLimitFilter(
            new RateLimitProperties(
                    new RateLimitProperties.Login(LOGIN_CAPACITY, 1, Duration.ofMinutes(1)),
                    new RateLimitProperties.Register(30, 1, Duration.ofMinutes(10)),
                    new RateLimitProperties.GenerateShortCode(10, 1, Duration.ofSeconds(6))),
            new ProblemDetailResponseWriter(Jackson2ObjectMapperBuilder.json().build()));

    @Test
    void onlyConfiguredPostEndpointsAreRateLimited() {
        // 應該被限流
        assertThat(filter.shouldNotFilter(req("POST", "/api/auth/login"))).isFalse();
        assertThat(filter.shouldNotFilter(req("POST", "/api/auth/register"))).isFalse();
        assertThat(filter.shouldNotFilter(req("POST", "/api/urls"))).isFalse();

        // 不該被限流 —— 這幾條就是坑 2 的迴歸測試
        assertThat(filter.shouldNotFilter(req("GET", "/api/urls"))).isTrue(); // 不同 method
        assertThat(filter.shouldNotFilter(req("POST", "/api/urls/bulk"))).isTrue(); // 子資源
        assertThat(filter.shouldNotFilter(req("POST", "/api/urls-export"))).isTrue(); // 前綴撞名
        assertThat(filter.shouldNotFilter(req("GET", "/api/auth/login"))).isTrue();
    }

    @Test
    void login_shouldReturn429_whenCapacityExhausted() throws ServletException, IOException {
        for (int i = 0; i < LOGIN_CAPACITY; i++) {
            MockFilterChain loginChain = send("/api/auth/login", TEST_IP, new MockHttpServletResponse());
            assertThat(loginChain.getRequest()).isNotNull();
        }

        MockHttpServletResponse loginResponse = new MockHttpServletResponse();
        MockFilterChain loginChain = send("/api/auth/login", TEST_IP, loginResponse);
        assertThat(loginResponse.getStatus()).isEqualTo(429);
        assertThat(loginChain.getRequest()).isNull(); // 代表沒有往下傳給 controller
        assertThat(loginResponse.getHeader("Retry-After")).isNotNull();
        assertThat(Long.parseLong(loginResponse.getHeader("Retry-After"))).isPositive();
        assertThat(loginResponse.getContentType()).isEqualTo(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
    }

    @Test
    void createUrl_shouldPass_whenLoginBucketExhausted() throws ServletException, IOException {
        for (int i = 0; i < LOGIN_CAPACITY; i++) {
            send("/api/auth/login", TEST_IP, new MockHttpServletResponse());
        }

        MockHttpServletResponse loginResponse = new MockHttpServletResponse();
        send("/api/auth/login", TEST_IP, loginResponse);
        assertThat(loginResponse.getStatus()).isEqualTo(429);

        MockFilterChain generateUrlChain = send("/api/urls", TEST_IP, new MockHttpServletResponse());
        assertThat(generateUrlChain.getRequest()).isNotNull();
    }

    @Test
    void rateLimit_shouldBePerIp() throws ServletException, IOException {
        for (int i = 0; i < LOGIN_CAPACITY; i++) {
            send("/api/auth/login", TEST_IP, new MockHttpServletResponse());
        }

        MockHttpServletResponse loginResponse = new MockHttpServletResponse();
        send("/api/auth/login", TEST_IP, loginResponse);
        assertThat(loginResponse.getStatus()).isEqualTo(429);

        // 另一個 IP 應該還能通過
        MockFilterChain otherIpChain = send("/api/auth/login", OTHER_IP, new MockHttpServletResponse());
        assertThat(otherIpChain.getRequest()).isNotNull();
    }

    @ParameterizedTest(name = "{0} ns → {1} s")
    @CsvSource(textBlock = """
          0,          1
          1,          1
          1000000000, 1
          1000000001, 2
          """)
    void toRetryAfterSeconds_shouldRoundUpWithMinimumOfOne(long nanos, long expectedSeconds) {
        assertThat(RateLimitFilter.toRetryAfterSeconds(nanos)).isEqualTo(expectedSeconds);
    }

    @Test
    void toRetryAfterSeconds_shouldNotOverflow_whenWaitIsLongMaxValue() {
        assertThat(RateLimitFilter.toRetryAfterSeconds(Long.MAX_VALUE)).isEqualTo(9_223_372_037L);
    }

    private static MockHttpServletRequest req(String method, String uri) {
        return new MockHttpServletRequest(method, uri);
    }

    private MockFilterChain send(String uri, String ip, MockHttpServletResponse response)
            throws ServletException, IOException {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", uri);
        request.setRemoteAddr(ip);
        MockFilterChain chain = new MockFilterChain();
        filter.doFilter(request, response, chain);
        return chain;
    }
}
