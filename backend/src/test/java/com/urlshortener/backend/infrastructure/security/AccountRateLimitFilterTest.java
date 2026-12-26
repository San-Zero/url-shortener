package com.urlshortener.backend.infrastructure.security;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.servlet.ServletException;
import java.io.IOException;
import java.time.Duration;
import java.util.Collections;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.ProblemDetail;
import org.springframework.http.converter.json.ProblemDetailJacksonMixin;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import tools.jackson.databind.json.JsonMapper;

public class AccountRateLimitFilterTest {

    // 兩個容量刻意不同：規則用錯設定時，次數就對不上
    private static final int STATS_CAPACITY = 3;
    private static final int MANAGE_LINKS_CAPACITY = 4;

    private static final String ALICE = "alice@example.com";
    private static final String BOB = "bob@example.com";

    private static final String TEST_IP = "1.1.1.1";
    private static final String OTHER_IP = "2.2.2.2";

    private static final String STATS = "/api/urls/abc123/stats";
    private static final String LINKS = "/api/urls";
    private static final String LINK = "/api/urls/abc123";

    // 這個 filter 只讀 stats 和 manageLinks，其他設定給 null
    private final AccountRateLimitFilter filter = new AccountRateLimitFilter(
            new RateLimitProperties(
                    null,
                    null,
                    null,
                    null,
                    null,
                    null,
                    null,
                    null,
                    null,
                    new RateLimitProperties.Stats(STATS_CAPACITY, 1, Duration.ofSeconds(6)),
                    new RateLimitProperties.ManageLinks(MANAGE_LINKS_CAPACITY, 1, Duration.ofSeconds(1))),
            new ProblemDetailResponseWriter(JsonMapper.builder()
                    .addMixIn(ProblemDetail.class, ProblemDetailJacksonMixin.class)
                    .build()));

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void stats_shouldReturn429_whenCapacityExhausted() throws ServletException, IOException {
        for (int i = 0; i < STATS_CAPACITY; i++) {
            assertPassed(send(ALICE, "GET", STATS, TEST_IP));
        }

        Result result = send(ALICE, "GET", STATS, TEST_IP);

        assertLimited(result);
        // 每 6 秒補 1 次；讀成 manageLinks 的設定時會是 1
        assertThat(Long.parseLong(result.response().getHeader("Retry-After"))).isBetween(5L, 6L);
    }

    // Spring MVC 的 @GetMapping 也處理 HEAD，照樣查資料庫：規則只比對 GET 時，改送 HEAD 就沒有上限
    @Test
    void stats_shouldCountHeadRequests() throws ServletException, IOException {
        for (int i = 0; i < STATS_CAPACITY; i++) {
            assertPassed(send(ALICE, "HEAD", STATS, TEST_IP));
        }

        assertLimited(send(ALICE, "GET", STATS, TEST_IP));
    }

    @Test
    void rateLimit_shouldBePerAccount() throws ServletException, IOException {
        exhaustStats(ALICE);

        assertLimited(send(ALICE, "GET", STATS, TEST_IP));
        assertPassed(send(BOB, "GET", STATS, TEST_IP));
    }

    @Test
    void rateLimit_shouldShareBucket_whenIpChanges() throws ServletException, IOException {
        exhaustStats(ALICE);

        assertLimited(send(ALICE, "GET", STATS, OTHER_IP));
    }

    @Test
    void manageLinks_shouldShareOneBucket() throws ServletException, IOException {
        for (int i = 0; i < MANAGE_LINKS_CAPACITY / 2; i++) {
            assertPassed(send(ALICE, "GET", LINKS, TEST_IP));
            assertPassed(send(ALICE, "DELETE", LINK, TEST_IP));
        }

        assertLimited(send(ALICE, "GET", LINKS, TEST_IP));
        assertLimited(send(ALICE, "HEAD", LINKS, TEST_IP));
        assertLimited(send(ALICE, "DELETE", LINK, TEST_IP));
        // 統計有自己的額度，不受影響
        assertPassed(send(ALICE, "GET", STATS, TEST_IP));
    }

    // 建立連結由 RateLimitFilter 限流，在這裡再扣一次會用掉列表和停用的額度
    @Test
    void createUrl_shouldNotBeLimited() throws ServletException, IOException {
        for (int i = 0; i < MANAGE_LINKS_CAPACITY + 1; i++) {
            assertPassed(send(ALICE, "POST", LINKS, TEST_IP));
        }

        assertPassed(send(ALICE, "GET", LINKS, TEST_IP));
    }

    // 沒登入時沒有帳號可以當 key：直接放行，由後面的授權規則回 401
    @Test
    void anonymous_shouldPassThrough() throws ServletException, IOException {
        for (int i = 0; i < STATS_CAPACITY + 1; i++) {
            assertPassed(send(null, "GET", STATS, TEST_IP));
        }
    }

    private record Result(MockHttpServletResponse response, MockFilterChain chain) {}

    private void exhaustStats(String email) throws ServletException, IOException {
        for (int i = 0; i < STATS_CAPACITY; i++) {
            assertPassed(send(email, "GET", STATS, TEST_IP));
        }
    }

    // email 是 null 代表沒登入
    private Result send(String email, String method, String uri, String ip) throws ServletException, IOException {
        SecurityContextHolder.clearContext();
        if (email != null) {
            // 和 JwtAuthenticationFilter 驗過 token 之後做的事一樣
            SecurityContextHolder.getContext()
                    .setAuthentication(new UsernamePasswordAuthenticationToken(email, null, Collections.emptyList()));
        }

        MockHttpServletRequest request = new MockHttpServletRequest(method, uri);
        request.setRemoteAddr(ip);
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();
        filter.doFilter(request, response, chain);
        return new Result(response, chain);
    }

    private static void assertPassed(Result result) {
        assertThat(result.chain().getRequest()).isNotNull(); // 有往下傳
    }

    private static void assertLimited(Result result) {
        assertThat(result.response().getStatus()).isEqualTo(429);
        assertThat(result.chain().getRequest()).isNull(); // 沒有往下傳給 controller
    }
}
