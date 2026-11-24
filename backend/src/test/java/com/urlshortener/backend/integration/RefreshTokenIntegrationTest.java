package com.urlshortener.backend.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.urlshortener.backend.application.service.AuthService;
import com.urlshortener.backend.domain.exception.InvalidRefreshTokenException;
import com.urlshortener.backend.infrastructure.persistence.SpringDataUserRepository;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@AutoConfigureMockMvc
public class RefreshTokenIntegrationTest extends IntegrationTestBase {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    SpringDataUserRepository userRepo;

    @Autowired
    JdbcTemplate jdbcTemplate;

    @Autowired
    AuthService authService;

    private static final String EMAIL = "test@example.com";
    private static final String PASSWORD = "password"; // RegisterRequest 要求至少 8 字元、至多 72 UTF-8 bytes

    @BeforeEach
    void setUp() throws Exception {
        // 容器是 singleton、跨測試共用 → 每個測試前主動清空，否則 UNIQUE 約束會誤傷
        userRepo.deleteAll();

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + EMAIL + "\",\"password\":\"" + PASSWORD + "\"}"))
                .andExpect(status().isCreated());
    }

    @Test
    void login_shouldStoreOnlyTheHashOfTheRefreshToken() throws Exception {
        // 先登入取得 refresh token
        String loginResponse = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + EMAIL + "\",\"password\":\"" + PASSWORD + "\"}"))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();

        String refreshToken = JsonPath.read(loginResponse, "$.refreshToken");

        String sql = "SELECT count(*) FROM refresh_tokens WHERE token_hash = ?";
        assertThat(jdbcTemplate.queryForObject(sql, Integer.class, sha256Hex(refreshToken)))
                .isEqualTo(1); // hash stored
        assertThat(jdbcTemplate.queryForObject(sql, Integer.class, refreshToken))
                .isZero(); // raw token not stored
    }

    @Test
    void logout_shouldEndTheWholeLogin_evenWhenAnOlderTokenIsPresented() throws Exception {
        String oldRefresh = loginAndGetRefreshToken();
        String body = refresh(oldRefresh)
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        String currentRefresh = JsonPath.read(body, "$.refreshToken");

        logout(currentRefresh).andExpect(status().isNoContent()); // an already-used token of the same login

        expectInvalidRefreshToken(refresh(currentRefresh));
    }

    @Test
    void logout_shouldNotAffectOtherLogins() throws Exception {
        String phone = loginAndGetRefreshToken();
        String laptop = loginAndGetRefreshToken();

        logout(phone).andExpect(status().isNoContent());

        expectInvalidRefreshToken(refresh(phone));
        refresh(laptop).andExpect(status().isOk());
    }

    @Test
    void logout_shouldReturn204_whenTokenIsUnknownOrAlreadyLoggedOut() throws Exception {
        logout("never-issued-token").andExpect(status().isNoContent());

        String refreshToken = loginAndGetRefreshToken();
        logout(refreshToken).andExpect(status().isNoContent());
        logout(refreshToken).andExpect(status().isNoContent());
    }

    @Test
    void refresh_shouldIssueWorkingAccessToken_andRotateWithinTheSameFamily() throws Exception {
        String oldRefresh = loginAndGetRefreshToken();
        String body = refresh(oldRefresh)
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        String newAccess = JsonPath.read(body, "$.accessToken");
        String newRefresh = JsonPath.read(body, "$.refreshToken");
        assertThat(newRefresh).isNotEqualTo(oldRefresh);

        // 新的 access token 真的能用：拿它去建一個短網址
        mockMvc.perform(post("/api/urls")
                        .header("Authorization", "Bearer " + newAccess)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"originalUrl\":\"https://example.com\"}"))
                .andExpect(status().isCreated());

        String sql = "SELECT family_id, expires_at, used_at FROM refresh_tokens WHERE token_hash = ?";
        Map<String, Object> oldRow = jdbcTemplate.queryForMap(sql, sha256Hex(oldRefresh));
        Map<String, Object> newRow = jdbcTemplate.queryForMap(sql, sha256Hex(newRefresh));

        assertThat(oldRow.get("used_at")).isNotNull();
        assertThat(newRow.get("used_at")).isNull();
        assertThat(newRow.get("family_id")).isEqualTo(oldRow.get("family_id"));
        assertThat(newRow.get("expires_at")).isEqualTo(oldRow.get("expires_at"));
    }

    @Test
    void refresh_shouldReturn401_whenOldTokenIsReused() throws Exception {
        String oldRefresh = loginAndGetRefreshToken();
        refresh(oldRefresh).andExpect(status().isOk());

        expectInvalidRefreshToken(refresh(oldRefresh));
    }

    @Test
    void refresh_shouldReturn401_whenTokenIsExpired() throws Exception {
        String oldRefresh = loginAndGetRefreshToken();

        jdbcTemplate.update(
                "UPDATE refresh_tokens SET expires_at = NOW() - INTERVAL '1 hour' WHERE token_hash = ?",
                sha256Hex(oldRefresh));

        expectInvalidRefreshToken(refresh(oldRefresh));
    }

    @Test
    void refresh_shouldReturn401_whenTokenWasNeverIssued() throws Exception {
        expectInvalidRefreshToken(refresh("never-issued-token"));
    }

    @Test
    void refresh_shouldLetExactlyOneOfConcurrentRequestsSucceed() throws Exception {
        String refreshToken = loginAndGetRefreshToken();

        int threads = 8;
        CountDownLatch startGate = new CountDownLatch(1);
        List<Future<Boolean>> results = new ArrayList<>();

        try (ExecutorService pool = Executors.newFixedThreadPool(threads)) {
            for (int i = 0; i < threads; i++) {
                results.add(pool.submit(() -> {
                    startGate.await(); // 全部先在這裡等
                    try {
                        authService.refresh(refreshToken);
                        return true;
                    } catch (InvalidRefreshTokenException e) {
                        return false;
                    }
                }));
            }
            startGate.countDown(); // 同時放行
        } // close() 會等所有工作做完

        int successes = 0;
        for (Future<Boolean> result : results) {
            if (result.get()) {
                successes++;
            }
        }
        assertThat(successes).isEqualTo(1);

        Integer familySize = jdbcTemplate.queryForObject(
                "SELECT count(*) FROM refresh_tokens"
                        + " WHERE family_id = (SELECT family_id FROM refresh_tokens WHERE token_hash = ?)",
                Integer.class,
                sha256Hex(refreshToken));
        assertThat(familySize).isEqualTo(2); // 原本那張 + 唯一成功換到的那張
    }

    @Test
    void refresh_shouldRevokeTheWholeFamily_whenUsedTokenIsReplayed() throws Exception {
        String oldRefresh = loginAndGetRefreshToken();
        String body = refresh(oldRefresh)
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        String newRefresh = JsonPath.read(body, "$.refreshToken");

        expectInvalidRefreshToken(refresh(oldRefresh)); // 已換過的 token 再用一次
        expectInvalidRefreshToken(refresh(newRefresh)); // 同一個 family 裡的新 token 也跟著失效

        Integer stillActive = jdbcTemplate.queryForObject(
                "SELECT count(*) FROM refresh_tokens"
                        + " WHERE family_id = (SELECT family_id FROM refresh_tokens WHERE token_hash = ?)"
                        + " AND revoked_at IS NULL",
                Integer.class,
                sha256Hex(oldRefresh));

        assertThat(stillActive).isZero();
    }

    private String loginAndGetRefreshToken() throws Exception {
        String body = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + EMAIL + "\",\"password\":\"" + PASSWORD + "\"}"))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();

        return JsonPath.read(body, "$.refreshToken");
    }

    private ResultActions logout(String refreshToken) throws Exception {
        return mockMvc.perform(post("/api/auth/logout")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"refreshToken\":\"" + refreshToken + "\"}"));
    }

    private ResultActions refresh(String refreshToken) throws Exception {
        return mockMvc.perform(post("/api/auth/refresh")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"refreshToken\":\"" + refreshToken + "\"}"));
    }

    private static void expectInvalidRefreshToken(ResultActions result) throws Exception {
        result.andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.type").value("/problems/invalid-refresh-token"));
    }

    private static String sha256Hex(String raw) throws NoSuchAlgorithmException {
        return HexFormat.of()
                .formatHex(MessageDigest.getInstance("SHA-256").digest(raw.getBytes(StandardCharsets.UTF_8)));
    }
}
