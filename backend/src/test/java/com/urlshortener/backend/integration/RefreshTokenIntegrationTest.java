package com.urlshortener.backend.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jayway.jsonpath.JsonPath;
import com.urlshortener.backend.application.dto.TokenPair;
import com.urlshortener.backend.application.service.AuthService;
import com.urlshortener.backend.domain.exception.InvalidRefreshTokenException;
import com.urlshortener.backend.infrastructure.persistence.SpringDataUserRepository;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

@ExtendWith(OutputCaptureExtension.class)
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

    @Autowired
    PlatformTransactionManager txManager;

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
    void refresh_shouldIssueWorkingAccessToken_andRotateWithinTheSameFamily_withoutReuseWarning(CapturedOutput output)
            throws Exception {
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

        assertThat(reuseWarnings(output)).isEmpty();
    }

    @Test
    void refresh_shouldReturn401_whenOldTokenIsReused() throws Exception {
        String oldRefresh = loginAndGetRefreshToken();
        refresh(oldRefresh).andExpect(status().isOk());

        expectInvalidRefreshToken(refresh(oldRefresh));
    }

    @Test
    void refresh_shouldReturn401_withoutReuseWarning_whenTokenIsExpired(CapturedOutput output) throws Exception {
        String oldRefresh = loginAndGetRefreshToken();

        jdbcTemplate.update(
                "UPDATE refresh_tokens SET expires_at = NOW() - INTERVAL '1 hour' WHERE token_hash = ?",
                sha256Hex(oldRefresh));

        expectInvalidRefreshToken(refresh(oldRefresh));

        assertThat(reuseWarnings(output)).isEmpty();
    }

    @Test
    void refresh_shouldReturn401_withoutReuseWarning_whenTokenWasNeverIssued(CapturedOutput output) throws Exception {
        expectInvalidRefreshToken(refresh("never-issued-token"));

        assertThat(reuseWarnings(output)).isEmpty();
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
    void refresh_shouldRevokeTheWholeFamily_andLogOneWarning_whenUsedTokenIsReplayed(CapturedOutput output)
            throws Exception {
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

        List<String> warnings = reuseWarnings(output);
        assertThat(warnings).hasSize(1); // 第二次用 newRefresh：已撤銷但沒換過 → 不記

        JsonNode warn = new ObjectMapper().readTree(warnings.getFirst());
        Map<String, Object> row = jdbcTemplate.queryForMap(
                "SELECT family_id, user_id FROM refresh_tokens WHERE token_hash = ?", sha256Hex(oldRefresh));
        assertThat(warn.path("level").asText()).isEqualTo("WARN");
        assertThat(warn.path("familyId").asText())
                .isEqualTo(row.get("family_id").toString());
        assertThat(warn.path("familyUserId").asLong()).isEqualTo(((Number) row.get("user_id")).longValue());

        // 整段輸出都檢查，不只這一行：之後有人在別處多記一行 token 也會被抓到
        assertThat(output.getOut())
                .doesNotContain(oldRefresh, sha256Hex(oldRefresh), newRefresh, sha256Hex(newRefresh));
    }

    @Test
    void refresh_shouldLogOneWarning_whenReplayCarriesAnAccessToken(CapturedOutput output) throws Exception {
        String body = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + EMAIL + "\",\"password\":\"" + PASSWORD + "\"}"))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();

        String access = JsonPath.read(body, "$.accessToken");
        String oldRefresh = JsonPath.read(body, "$.refreshToken");
        refresh(oldRefresh).andExpect(status().isOk());
        // 帶 access token → JwtAuthenticationFilter 會把 userId 放進 MDC
        expectInvalidRefreshToken(mockMvc.perform(post("/api/auth/refresh")
                .header("Authorization", "Bearer " + access)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"refreshToken\":\"" + oldRefresh + "\"}")));

        List<String> warnings = reuseWarnings(output);
        assertThat(warnings).hasSize(1);
        JsonNode warn = new ObjectMapper().readTree(warnings.getFirst());
        // 這裡發請求的人就是 token 的擁有者，所以兩個值相同；被偷的情境下兩者會不同
        assertThat(warn.path("familyUserId").asLong())
                .isEqualTo(warn.path("userId").asLong());
    }

    @Test
    void logout_shouldRevokeTheTokenIssuedByAConcurrentRefresh_whenTheSameTokenIsPresented() throws Exception {
        String presented = loginAndGetRefreshToken();
        String issuedByConcurrentRefresh = refreshWhileHeldOpen(presented, () -> authService.logout(presented));

        expectInvalidRefreshToken(refresh(issuedByConcurrentRefresh));
    }

    @Test
    void logout_shouldRevokeTheTokenIssuedByAConcurrentRefresh_whenAnOlderTokenIsPresented() throws Exception {
        String older = loginAndGetRefreshToken();
        String current = JsonPath.read(
                refresh(older)
                        .andExpect(status().isOk())
                        .andReturn()
                        .getResponse()
                        .getContentAsString(),
                "$.refreshToken");

        String issuedByConcurrentRefresh =
                refreshWhileHeldOpen(current, () -> authService.logout(older)); // T1 換新 current，T2 拿舊的 older 登出

        expectInvalidRefreshToken(refresh(issuedByConcurrentRefresh));
    }

    @Test
    void refresh_shouldRevokeTheTokenIssuedByAConcurrentRefresh_whenAnOlderTokenIsReplayed() throws Exception {
        String older = loginAndGetRefreshToken();
        String current = JsonPath.read(
                refresh(older)
                        .andExpect(status().isOk())
                        .andReturn()
                        .getResponse()
                        .getContentAsString(),
                "$.refreshToken");

        String issuedByConcurrentRefresh = refreshWhileHeldOpen(
                current,
                () -> { // T2 重放舊的 older
                    try {
                        authService.refresh(older);
                    } catch (InvalidRefreshTokenException expected) {
                        // older replayed token always gets 401; what matters is the family revocation
                    }
                });

        expectInvalidRefreshToken(refresh(issuedByConcurrentRefresh));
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

    // 讓 refresh(token) 停在「新 token 已插入、還沒 commit」，這段期間執行 competitor，
    // 確認它卡在 refresh_tokens 的列鎖上才放行 commit；回傳 refresh 換出的新 token。
    // 不用隨機執行緒：競爭只發生在這幾毫秒內，隨機撞幾乎撞不到，修之前也會綠。
    private String refreshWhileHeldOpen(String token, Runnable competitor) throws Exception {
        TransactionTemplate tx = new TransactionTemplate(txManager);
        CountDownLatch inserted = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);

        try (ExecutorService pool = Executors.newFixedThreadPool(2)) {
            // refresh 的 @Transactional（REQUIRED）加入這個交易：舊 token 的列鎖和新 token 都留到 lambda 回傳才 commit
            Future<TokenPair> t1 = pool.submit(() -> tx.execute(status -> {
                TokenPair pair = authService.refresh(token);

                inserted.countDown();
                try {
                    // 有逾時：測試寫錯沒放行時最多卡 10 秒，不會讓整個測試套件掛住
                    release.await(10, TimeUnit.SECONDS);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    throw new IllegalStateException(e);
                }
                return pair;
            }));

            assertThat(inserted.await(5, TimeUnit.SECONDS)).isTrue();
            Future<?> t2 = pool.submit(competitor);
            // 太早放行 → competitor 的撤銷在 commit 之後才開始、看得到新 token → 修之前也會綠。
            // 只有 PostgreSQL 知道它是否已卡在鎖上；限定 refresh_tokens，別的連線等不相干的鎖時才不會提早放行。
            await().atMost(Duration.ofSeconds(5))
                    .until(() -> jdbcTemplate.queryForObject(
                                    "SELECT COUNT(*) FROM pg_stat_activity WHERE wait_event_type = 'Lock'"
                                            + " AND query ILIKE '%refresh_token%' AND datname = CURRENT_DATABASE()",
                                    Integer.class)
                            > 0);

            release.countDown();
            String issued = t1.get(5, TimeUnit.SECONDS).refreshToken();
            t2.get(5, TimeUnit.SECONDS);

            return issued;
        }
    }

    private static void expectInvalidRefreshToken(ResultActions result) throws Exception {
        result.andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.type").value("/problems/invalid-refresh-token"));
    }

    private static String sha256Hex(String raw) throws NoSuchAlgorithmException {
        return HexFormat.of()
                .formatHex(MessageDigest.getInstance("SHA-256").digest(raw.getBytes(StandardCharsets.UTF_8)));
    }

    private static List<String> reuseWarnings(CapturedOutput output) {
        return output.getOut()
                .lines()
                .filter(line -> line.contains("Refresh token reuse detected"))
                .toList();
    }
}
