package com.urlshortener.backend.infrastructure.security;

import static org.assertj.core.api.AssertionsForClassTypes.assertThat;
import static org.assertj.core.api.AssertionsForClassTypes.assertThatThrownBy;

import io.github.bucket4j.BucketConfiguration;
import io.github.bucket4j.TimeMeter;
import io.github.bucket4j.caffeine.CaffeineProxyManager;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.Cookie;
import java.io.IOException;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.converter.json.ProblemDetailJacksonMixin;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import tools.jackson.databind.json.JsonMapper;

public class RateLimitFilterTest {

    private static final int LOGIN_CAPACITY = 5;
    private static final int REGISTER_CAPACITY = 5;
    private static final int REFRESH_CAPACITY = 20;
    private static final int LOGOUT_CAPACITY = 10;
    private static final int ANONYMOUS_CREATE_CAPACITY = 3;
    private static final int GENERATE_SHORT_CODE_CAPACITY = 10;
    private static final int REDIRECT_CAPACITY = 60;
    private static final int CLICK_RECORDING_CAPACITY = 1000;

    private static final String TEST_IP = "1.1.1.1";

    private static final String OTHER_IP = "2.2.2.2";

    private static final String IPV6 = "2001:db8:aaaa:bbbb::1";

    // 和 IPV6 只差在後 64 位元，而且全都不同：key 的前綴比 /64 細（例如 /72）時，下面共用額度的測試會紅
    private static final String IPV6_SAME_64 = "2001:db8:aaaa:bbbb:ffff:ffff:ffff:ffff";

    private static final BucketConfiguration LOGIN = BucketConfiguration.builder()
            .addLimit(l -> l.capacity(5).refillGreedy(1, Duration.ofMinutes(1)))
            .build();

    private final RateLimitFilter filter = new RateLimitFilter(
            new RateLimitProperties(
                    new RateLimitProperties.Login(LOGIN_CAPACITY, 1, Duration.ofMinutes(1)),
                    new RateLimitProperties.Register(REGISTER_CAPACITY, 1, Duration.ofHours(4)),
                    new RateLimitProperties.Refresh(REFRESH_CAPACITY, 5, Duration.ofMinutes(1)),
                    new RateLimitProperties.Logout(LOGOUT_CAPACITY, 1, Duration.ofMinutes(1)),
                    new RateLimitProperties.AnonymousCreate(ANONYMOUS_CREATE_CAPACITY, 1, Duration.ofHours(1)),
                    new RateLimitProperties.GenerateShortCode(GENERATE_SHORT_CODE_CAPACITY, 1, Duration.ofSeconds(6)),
                    new RateLimitProperties.Redirect(REDIRECT_CAPACITY, 1, Duration.ofSeconds(1)),
                    new RateLimitProperties.ClickRecording(CLICK_RECORDING_CAPACITY, 20, Duration.ofSeconds(1)),
                    new RateLimitProperties.AnonymousQuota(20, 100, Duration.ofHours(24)),
                    new RateLimitProperties.Stats(30, 1, Duration.ofSeconds(6)),
                    new RateLimitProperties.ManageLinks(60, 1, Duration.ofSeconds(1))),
            new ProblemDetailResponseWriter(JsonMapper.builder()
                    .addMixIn(ProblemDetail.class, ProblemDetailJacksonMixin.class)
                    .build()));

    @Test
    void onlyConfiguredEndpointsAreRateLimited() {
        // 應該被限流
        assertThat(filter.shouldNotFilter(req("POST", "/api/auth/login"))).isFalse();
        assertThat(filter.shouldNotFilter(req("POST", "/api/auth/register"))).isFalse();
        assertThat(filter.shouldNotFilter(req("POST", "/api/urls"))).isFalse();
        assertThat(filter.shouldNotFilter(req("GET", "/abc123"))).isFalse();
        assertThat(filter.shouldNotFilter(req("POST", "/api/auth/logout"))).isFalse();

        MockHttpServletRequest refreshWithCookie = req("POST", "/api/auth/refresh");
        refreshWithCookie.setCookies(new Cookie(RefreshTokenCookie.NAME, "any"));
        assertThat(filter.shouldNotFilter(refreshWithCookie)).isFalse();

        // 不該被限流 —— 這幾條就是坑 2 的迴歸測試
        assertThat(filter.shouldNotFilter(req("GET", "/api/urls"))).isTrue(); // 不同 method
        assertThat(filter.shouldNotFilter(req("POST", "/api/urls/bulk"))).isTrue(); // 子資源
        assertThat(filter.shouldNotFilter(req("POST", "/api/urls-export"))).isTrue(); // 前綴撞名
        assertThat(filter.shouldNotFilter(req("GET", "/api/auth/login"))).isTrue();
        assertThat(filter.shouldNotFilter(req("POST", "/api/auth/refresh"))).isTrue(); // 沒帶 refresh cookie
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
    void register_shouldReturn429_whenCapacityExhausted() throws ServletException, IOException {
        for (int i = 0; i < REGISTER_CAPACITY; i++) {
            MockFilterChain chain = send("/api/auth/register", TEST_IP, new MockHttpServletResponse());
            assertThat(chain.getRequest()).isNotNull();
        }

        MockHttpServletResponse registerResponse = new MockHttpServletResponse();
        MockFilterChain registerChain = send("/api/auth/register", TEST_IP, registerResponse);
        assertThat(registerResponse.getStatus()).isEqualTo(429);
        assertThat(registerChain.getRequest()).isNull();
        assertThat(Long.parseLong(registerResponse.getHeader("Retry-After"))).isBetween(14390L, 14400L);
    }

    @Test
    void refresh_shouldReturn429_whenCapacityExhausted() throws ServletException, IOException {
        for (int i = 0; i < REFRESH_CAPACITY; i++) {
            MockFilterChain refreshChain =
                    sendWithRefreshCookie("/api/auth/refresh", TEST_IP, "any", new MockHttpServletResponse());
            assertThat(refreshChain.getRequest()).isNotNull();
        }

        MockHttpServletResponse refreshResponse = new MockHttpServletResponse();
        MockFilterChain refreshChain = sendWithRefreshCookie("/api/auth/refresh", TEST_IP, "any", refreshResponse);
        assertThat(refreshResponse.getStatus()).isEqualTo(429);
        assertThat(refreshChain.getRequest()).isNull(); // 代表沒有往下傳給 controller
    }

    @Test
    void refresh_shouldNotSpendTokens_whenNoRefreshCookie() throws ServletException, IOException {
        // 比容量多 1 次：沒帶 cookie 的請求如果被限流，第 21 次就會被擋
        for (int i = 0; i < REFRESH_CAPACITY + 1; i++) {
            MockFilterChain chain = send("/api/auth/refresh", TEST_IP, new MockHttpServletResponse());
            assertThat(chain.getRequest()).isNotNull();
        }

        // 沒帶 cookie 的請求如果有扣令牌（只是沒擋），桶已經空了，這一次會被擋
        MockFilterChain withCookie =
                sendWithRefreshCookie("/api/auth/refresh", TEST_IP, "any", new MockHttpServletResponse());
        assertThat(withCookie.getRequest()).isNotNull();
    }

    @Test
    void refresh_shouldSpendTokens_whenRefreshCookieIsBlank() throws ServletException, IOException {
        for (int i = 0; i < REFRESH_CAPACITY; i++) {
            MockFilterChain chain =
                    sendWithRefreshCookie("/api/auth/refresh", TEST_IP, "", new MockHttpServletResponse());
            assertThat(chain.getRequest()).isNotNull();
        }

        MockHttpServletResponse withCookieResponse = new MockHttpServletResponse();
        MockFilterChain withCookieChain = sendWithRefreshCookie("/api/auth/refresh", TEST_IP, "", withCookieResponse);
        assertThat(withCookieResponse.getStatus()).isEqualTo(429);
        assertThat(withCookieChain.getRequest()).isNull();
    }

    @Test
    void redirect_shouldReturn429_whenCapacityExhausted() throws ServletException, IOException {
        for (int i = 0; i < REDIRECT_CAPACITY; i++) {
            MockFilterChain redirectChain = send("/abc123", TEST_IP, "GET", new MockHttpServletResponse());
            assertThat(redirectChain.getRequest()).isNotNull();
        }

        MockHttpServletResponse redirectResponse = new MockHttpServletResponse();
        MockFilterChain redirectChain = send("/abc123", TEST_IP, "GET", redirectResponse);
        assertThat(redirectResponse.getStatus()).isEqualTo(429);
        assertThat(redirectChain.getRequest()).isNull(); // 代表沒有往下傳給 controller
        assertThat(redirectResponse.getHeader("Retry-After")).isNotNull();
        assertThat(Long.parseLong(redirectResponse.getHeader("Retry-After"))).isPositive();
        assertThat(redirectResponse.getContentType()).isEqualTo(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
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
    void createUrl_shouldPass_whenAnonymousBucketExhausted() throws ServletException, IOException {
        for (int i = 0; i < ANONYMOUS_CREATE_CAPACITY; i++) {
            send("/api/urls", TEST_IP, new MockHttpServletResponse());
        }

        MockHttpServletResponse anonymousCreateResponse = new MockHttpServletResponse();
        send("/api/urls", TEST_IP, anonymousCreateResponse);
        assertThat(anonymousCreateResponse.getStatus()).isEqualTo(429);

        MockFilterChain authorizedChain = sendWithAuthorization("/api/urls", TEST_IP, new MockHttpServletResponse());
        assertThat(authorizedChain.getRequest()).isNotNull();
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

    @Test
    void rateLimit_shouldShareBucket_withinSameIpv6Slash64() throws ServletException, IOException {
        for (int i = 0; i < LOGIN_CAPACITY; i++) {
            send("/api/auth/login", IPV6, new MockHttpServletResponse());
        }

        MockHttpServletResponse same64Response = new MockHttpServletResponse();
        send("/api/auth/login", IPV6_SAME_64, same64Response);
        assertThat(same64Response.getStatus()).isEqualTo(429);
    }

    @Test
    void rateLimit_shouldNotShareBucket_withinDifferentIpv6Slash64() throws ServletException, IOException {
        // bb00 與 bb01 在同一個 /56、不同的 /64：key 的前綴比 /64 粗（例如 /56）時會紅
        for (int i = 0; i < LOGIN_CAPACITY; i++) {
            send("/api/auth/login", "2001:db8:aaaa:bb00::1", new MockHttpServletResponse());
        }

        MockFilterChain different64Chain =
                send("/api/auth/login", "2001:db8:aaaa:bb01::1", new MockHttpServletResponse());
        assertThat(different64Chain.getRequest()).isNotNull();
    }

    @Test
    void rateLimit_shouldShareBucket_whenOneIsIpv4Mapped() throws ServletException, IOException {
        for (int i = 0; i < LOGIN_CAPACITY; i++) {
            send("/api/auth/login", "203.0.113.7", new MockHttpServletResponse());
        }

        MockHttpServletResponse mappedResponse = new MockHttpServletResponse();
        send("/api/auth/login", "::ffff:203.0.113.7", mappedResponse);
        assertThat(mappedResponse.getStatus()).isEqualTo(429);
    }

    @Test
    void rateLimit_shouldFailClosed_whenRemoteAddrIsNotIpLiteral() throws ServletException, IOException {
        assertThatThrownBy(() -> send("/api/auth/login", "evil.example.com", new MockHttpServletResponse()))
                .isInstanceOf(IllegalStateException.class);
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

    @Test
    void inMemoryBuckets_shouldDropBucket_afterUsedTokensRefill() {
        AtomicLong now = new AtomicLong(Duration.ofDays(20_000).toNanos());
        CaffeineProxyManager<String> buckets = RateLimitFilter.inMemoryBuckets(now::get, fakeClock(now));

        buckets.builder().build("login:203.0.113.7", () -> LOGIN).tryConsumeAndReturnRemaining(1);

        now.addAndGet(Duration.ofSeconds(69).toNanos()); // refill 1 token (60 s) + keep (10 s) − 1 s
        assertThat(trackedBuckets(buckets)).isEqualTo(1);

        now.addAndGet(Duration.ofSeconds(2).toNanos());
        assertThat(trackedBuckets(buckets)).isZero();
    }

    @Test
    void inMemoryBuckets_shouldCapBucketCount() {
        AtomicLong now = new AtomicLong(Duration.ofDays(20_000).toNanos());
        CaffeineProxyManager<String> buckets = RateLimitFilter.inMemoryBuckets(now::get, fakeClock(now));

        for (int i = 0; i < 100_010; i++) {
            buckets.builder().build("login:" + i, () -> LOGIN).tryConsumeAndReturnRemaining(1);
        }

        assertThat(trackedBuckets(buckets)).isEqualTo(100_000);
    }

    @Test
    void anonymousCreate_shouldReturn429_whenCapacityExhausted() throws ServletException, IOException {
        for (int i = 0; i < ANONYMOUS_CREATE_CAPACITY; i++) {
            MockFilterChain anonymousCreateChain = send("/api/urls", TEST_IP, new MockHttpServletResponse());
            assertThat(anonymousCreateChain.getRequest()).isNotNull();
        }

        MockHttpServletResponse anonymousCreateResponse = new MockHttpServletResponse();
        MockFilterChain anonymousCreateChain = send("/api/urls", TEST_IP, anonymousCreateResponse);
        assertThat(anonymousCreateResponse.getStatus()).isEqualTo(429);
        assertThat(anonymousCreateChain.getRequest()).isNull(); // 代表沒有往下傳給 controller
    }

    @Test
    void anonymousCreate_shouldPass_whenAuthorizedBucketExhausted() throws ServletException, IOException {
        for (int i = 0; i < GENERATE_SHORT_CODE_CAPACITY; i++) {
            MockFilterChain authorizedChain =
                    sendWithAuthorization("/api/urls", TEST_IP, new MockHttpServletResponse());
            assertThat(authorizedChain.getRequest()).isNotNull();
        }

        MockHttpServletResponse authorizedResponse = new MockHttpServletResponse();
        MockFilterChain authorizedChain = sendWithAuthorization("/api/urls", TEST_IP, authorizedResponse);
        assertThat(authorizedResponse.getStatus()).isEqualTo(429);
        assertThat(authorizedChain.getRequest()).isNull(); // 代表沒有往下傳給 controller

        MockFilterChain anonymousCreateChain = send("/api/urls", TEST_IP, new MockHttpServletResponse());
        assertThat(anonymousCreateChain.getRequest()).isNotNull();
    }

    private static MockHttpServletRequest req(String method, String uri) {
        return new MockHttpServletRequest(method, uri);
    }

    private MockFilterChain send(String uri, String ip, MockHttpServletResponse response)
            throws ServletException, IOException {
        return send(uri, ip, "POST", response);
    }

    private MockFilterChain send(String uri, String ip, String method, MockHttpServletResponse response)
            throws ServletException, IOException {
        MockHttpServletRequest request = new MockHttpServletRequest(method, uri);
        request.setRemoteAddr(ip);
        MockFilterChain chain = new MockFilterChain();
        filter.doFilter(request, response, chain);
        return chain;
    }

    private MockFilterChain sendWithAuthorization(String uri, String ip, MockHttpServletResponse response)
            throws ServletException, IOException {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", uri);
        request.setRemoteAddr(ip);
        request.addHeader("Authorization", "Bearer any"); // filter 不驗 token，有 header 就好
        MockFilterChain chain = new MockFilterChain();
        filter.doFilter(request, response, chain);
        return chain;
    }

    private MockFilterChain sendWithRefreshCookie(String uri, String ip, String value, MockHttpServletResponse response)
            throws ServletException, IOException {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", uri);
        request.setRemoteAddr(ip);
        request.setCookies(new Cookie(RefreshTokenCookie.NAME, value));
        MockFilterChain chain = new MockFilterChain();
        filter.doFilter(request, response, chain);
        return chain;
    }

    private static TimeMeter fakeClock(AtomicLong now) {
        return new TimeMeter() {
            @Override
            public long currentTimeNanos() {
                return now.get();
            }

            @Override
            public boolean isWallClockBased() {
                return true; // clientClock 只收牆上時鐘，否則 IllegalArgumentException
            }
        };
    }

    private static long trackedBuckets(CaffeineProxyManager<String> buckets) {
        buckets.getCache().cleanUp(); // Caffeine 的過期是惰性的，cleanUp 才會真的移除
        return buckets.getCache().estimatedSize();
    }
}
