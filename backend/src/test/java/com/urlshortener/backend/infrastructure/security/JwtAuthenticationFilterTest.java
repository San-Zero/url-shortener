package com.urlshortener.backend.infrastructure.security;

import static org.assertj.core.api.Assertions.assertThat;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import jakarta.servlet.ServletException;
import java.io.IOException;
import java.util.Date;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.ReflectionTestUtils;

/**
 * 驗 JwtAuthenticationFilter 把 token 裡的 userId 放進 MDC（P3-04 Step 3）。
 *
 * <p>用真的 JwtTokenProvider，不 mock：舊 token 的行為取決於 jjwt 對缺少的 claim 回傳 null；
 * 而 Mockito 沒 stub 的 Long 方法回傳 0L（不是 null），mock 掉反而會把舊 token 測成 userId = 0。
 */
public class JwtAuthenticationFilterTest {

    private static final String SECRET = "test-secret-key-that-is-at-least-32-bytes!";
    private static final long EXPIRATION = 900_000L; // 15 minutes

    private final JwtTokenProvider jwtTokenProvider = new JwtTokenProvider();
    private final JwtAuthenticationFilter jwtAuthenticationFilter = new JwtAuthenticationFilter(jwtTokenProvider);

    @BeforeEach
    public void setUp() {
        ReflectionTestUtils.setField(jwtTokenProvider, "secret", SECRET);
        ReflectionTestUtils.setField(jwtTokenProvider, "expiration", EXPIRATION);
        jwtTokenProvider.init();
    }

    @AfterEach
    void clear() {
        // 清除 MDC，避免影響其他測試
        MDC.clear();
        // 也是 ThreadLocal，不清掉的話，下一個測試一開始就是「已登入」
        SecurityContextHolder.clearContext();
    }

    /** 正常情況：新 token 通過驗證後，chain 裡同時拿得到 authentication 與 MDC 的 userId。 */
    @Test
    void tokenWithUserId_shouldAuthenticate_andSetUserIdInMdc() throws ServletException, IOException {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("Authorization", "Bearer " + jwtTokenProvider.generateToken("abc@example.com", 42L));
        AtomicReference<String> userIdSeen = new AtomicReference<>();
        AtomicReference<Authentication> authSeen = new AtomicReference<>();

        jwtAuthenticationFilter.doFilter(request, new MockHttpServletResponse(), (req, res) -> {
            userIdSeen.set(MDC.get("userId"));
            authSeen.set(SecurityContextHolder.getContext().getAuthentication());
        });

        assertThat(authSeen.get()).isNotNull();
        assertThat(authSeen.get().getName()).isEqualTo("abc@example.com");
        assertThat(userIdSeen.get()).isEqualTo("42");
    }

    /**
     * 升級前簽發、沒有 userId claim 的舊 token 仍要照常登入，只是 MDC 沒有 userId（observability fail open）。
     * 少了 null 檢查會 NPE：部署後最多 15 分鐘所有舊 token 的使用者都失敗，接著 token 過期、bug 自己消失、事後重現不了——只有刻意造出舊 token 的測試抓得到。
     */
    @Test
    void legacyTokenWithoutUserId_shouldStillAuthenticate_withoutUserIdInMdc() throws ServletException, IOException {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("Authorization", "Bearer " + legacyToken("abc@example.com"));
        AtomicReference<String> userIdSeen = new AtomicReference<>();
        AtomicReference<Authentication> authSeen = new AtomicReference<>();

        jwtAuthenticationFilter.doFilter(request, new MockHttpServletResponse(), (req, res) -> {
            userIdSeen.set(MDC.get("userId"));
            authSeen.set(SecurityContextHolder.getContext().getAuthentication());
        });

        assertThat(authSeen.get()).isNotNull();
        assertThat(authSeen.get().getName()).isEqualTo("abc@example.com");
        assertThat(userIdSeen.get()).isNull();
    }

    /** 沒帶 token：不設 authentication、不放 userId，要不要回 401 交給後面的 security 規則決定。 */
    @Test
    void noToken_shouldNotAuthenticate() throws ServletException, IOException {
        MockHttpServletRequest request = new MockHttpServletRequest();
        AtomicReference<String> userIdSeen = new AtomicReference<>();
        AtomicReference<Authentication> authSeen = new AtomicReference<>();

        jwtAuthenticationFilter.doFilter(request, new MockHttpServletResponse(), (req, res) -> {
            userIdSeen.set(MDC.get("userId"));
            authSeen.set(SecurityContextHolder.getContext().getAuthentication());
        });

        assertThat(userIdSeen.get()).isNull();
        assertThat(authSeen.get()).isNull();
    }

    // 模擬 P3-04 部署前的簽發方式：沒有 userId claim，但用同一把 key 簽，所以驗簽會過
    private static String legacyToken(String email) {
        return Jwts.builder()
                .subject(email)
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + EXPIRATION))
                .signWith(Keys.hmacShaKeyFor(SECRET.getBytes()))
                .compact();
    }
}
