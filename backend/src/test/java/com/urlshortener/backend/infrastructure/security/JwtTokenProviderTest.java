package com.urlshortener.backend.infrastructure.security;

import static org.assertj.core.api.Assertions.assertThat;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.util.Date;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

/**
 * 驗 JwtTokenProvider 的 userId claim（P3-04 Step 3）：登入時把 userId 寫進 token，之後每個 request 不必為了 log 查 DB。
 */
public class JwtTokenProviderTest {

    private static final String SECRET = "test-secret-key-that-is-at-least-32-bytes!";
    private static final long EXPIRATION = 900_000L; // 15 minutes

    private final JwtTokenProvider jwtTokenProvider = new JwtTokenProvider();

    @BeforeEach
    public void setUp() {
        ReflectionTestUtils.setField(jwtTokenProvider, "secret", SECRET);
        ReflectionTestUtils.setField(jwtTokenProvider, "expiration", EXPIRATION);
        jwtTokenProvider.init();
    }

    /**
     * 新簽發的 token 同時帶 email（subject）與 userId。
     * JSON 裡的小數字會被解析成 Integer，get(name, Long.class) 負責轉成 Long；直接 (Long) 強制轉型會 ClassCastException。
     */
    @Test
    void generateToken_shouldEmbedEmailAndUserId() {
        String token = jwtTokenProvider.generateToken("abc@example.com", 42L);

        assertThat(jwtTokenProvider.getEmailFromToken(token)).isEqualTo("abc@example.com");
        assertThat(jwtTokenProvider.getUserIdFromToken(token)).isEqualTo(42L);
    }

    /**
     * 升級前簽發的舊 token：驗簽與 email 照常可用，userId 回傳 null 而不是丟例外——JwtAuthenticationFilter 靠這個 null 決定 fail open。
     */
    @Test
    void getUserIdFromToken_shouldReturnNull_forTokenIssuedBeforeUserIdClaim() {
        String token = legacyToken("abc@example.com");

        assertThat(jwtTokenProvider.validateToken(token)).isTrue();
        assertThat(jwtTokenProvider.getEmailFromToken(token)).isEqualTo("abc@example.com");
        assertThat(jwtTokenProvider.getUserIdFromToken(token)).isNull();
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
