package com.urlshortener.backend.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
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
import com.urlshortener.backend.domain.port.RefreshTokenRepository;
import com.urlshortener.backend.infrastructure.persistence.SpringDataUserRepository;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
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
    RefreshTokenRepository refreshTokenRepository;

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

        // 「還能用」要三個條件同時成立：oldRefresh 已用過，撤銷後 revoked_at 仍是 NULL
        Integer stillUsable = jdbcTemplate.queryForObject(
                "SELECT count(*) FROM refresh_tokens"
                        + " WHERE family_id = (SELECT family_id FROM refresh_tokens WHERE token_hash = ?)"
                        + " AND used_at IS NULL AND revoked_at IS NULL AND expires_at > now()",
                Integer.class,
                sha256Hex(oldRefresh));

        assertThat(stillUsable).isZero();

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

    // 同一張 token 被三個請求重放，依固定順序走完，確認不會 deadlock：
    //   1. winner 換新成功、插入新 token，在 commit 前停住（握著 replayed 那一列的鎖）。
    //   2. queued 的 markUsed 開始，排隊等 winner 的鎖。
    //   3. winner commit。queued 的 markUsed 醒來重新檢查 WHERE，回 0，但已經鎖住 replayed 那一列，直到交易結束。
    //   4. late 開始。replayed 在它的快照裡已經用過，markUsed 不鎖任何列、直接回 0；
    //      接著 reuse 偵測：lockValidTokens 鎖住新 token，再撤銷 family。
    //   5. queued 進入 reuse 偵測，lockValidTokens 要鎖新 token。
    // 撤銷的 UPDATE 如果也去改已用過的 replayed 那一列，late 會等 queued、queued 等 late → deadlock，
    // PostgreSQL 中止其中一個交易（CannotAcquireLockException，API 回 500）。
    // 讓很多執行緒隨機同時呼叫 refresh 幾乎撞不到這個順序（400 次約 2 次），所以用 latch 一步步放行。
    @Test
    void refresh_shouldReturn401ToEveryReplay_whenOneWaitsForTheWinnerAndOneArrivesAfterItCommits() throws Exception {
        String replayed = loginAndGetRefreshToken();
        String replayedHash = sha256Hex(replayed); // 在 lambda 外算：sha256Hex 會丟 checked exception
        TransactionTemplate tx = new TransactionTemplate(txManager);
        // 每個 latch 都是一條執行緒 countDown、另一條 await：
        CountDownLatch winnerInserted = new CountDownLatch(1); // winner → 測試：新 token 已插入、還沒 commit
        CountDownLatch releaseWinner = new CountDownLatch(1); // 測試 → winner：可以 commit 了
        CountDownLatch queuedHoldLock = new CountDownLatch(1); // queued → 測試：markUsed 已回 0、握著鎖
        CountDownLatch releaseQueued = new CountDownLatch(1); // 測試 → queued：可以進 reuse 偵測了

        try (ExecutorService pool = Executors.newFixedThreadPool(3)) {
            // winner：外層交易讓 refresh 的鎖和新 token 留到 lambda 回傳才 commit（同 refreshWhileHeldOpen）
            Future<TokenPair> winner = pool.submit(() -> tx.execute(status -> {
                TokenPair pair = authService.refresh(replayed);
                winnerInserted.countDown();
                waitFor(releaseWinner);
                return pair;
            }));
            assertThat(winnerInserted.await(5, TimeUnit.SECONDS)).isTrue();

            // queued：先單獨呼叫 markUsed，停住，再在同一個交易裡呼叫 refresh
            // （refresh 的 @Transactional 是 REQUIRED，會加入這個交易）。
            // 兩者要在同一個交易裡：中間 commit 一次，replayed 那一列的鎖就放掉了，順序重現不了。
            // refresh 裡的 markUsed 會再跑一次：鎖本來就在自己手上，不會等，照樣回 0。
            Future<?> queued = pool.submit(() -> tx.executeWithoutResult(status -> {
                // 等 winner commit 後回 0，但仍握著 replayed 那一列的鎖
                refreshTokenRepository.markUsed(replayedHash, ZonedDateTime.now());
                queuedHoldLock.countDown();
                waitFor(releaseQueued);
                authService.refresh(replayed);
            }));

            // 確認 queued 已經在等 winner 的鎖才放行 winner；
            // 太早放行，queued 的 markUsed 會在 winner commit 後才開始、不鎖任何列，順序就重現不了
            await().atMost(Duration.ofSeconds(5)).until(this::isWaitingForRefreshTokenLock);
            releaseWinner.countDown();
            winner.get(5, TimeUnit.SECONDS);

            waitFor(queuedHoldLock);

            // late：在 winner commit 後才開始，markUsed 不鎖任何列；
            // reuse 偵測先鎖住新 token，撤銷時若去改 replayed 那一列，就會等 queued 的鎖
            Future<?> late = pool.submit(() -> authService.refresh(replayed));
            // late 卡在鎖上（撤銷會改到用過的列時）或已經結束（撤銷只改還有效的列時），才放行 queued；
            // 只等「卡在鎖上」的話，不會卡住的那種實作會在這裡逾時
            await().atMost(Duration.ofSeconds(5)).until(() -> late.isDone() || isWaitingForRefreshTokenLock());

            releaseQueued.countDown();

            // 兩個重放都只該得到 401。Future.get 把執行緒裡的例外包成 ExecutionException，所以檢查 cause；
            // deadlock 被中止的那個（先等滿 deadlock_timeout 的，通常是 late）會是 CannotAcquireLockException
            assertThatThrownBy(() -> queued.get(10, TimeUnit.SECONDS))
                    .isInstanceOf(ExecutionException.class)
                    .hasCauseInstanceOf(InvalidRefreshTokenException.class);
            assertThatThrownBy(() -> late.get(10, TimeUnit.SECONDS))
                    .isInstanceOf(ExecutionException.class)
                    .hasCauseInstanceOf(InvalidRefreshTokenException.class);
        }

        // reuse 偵測仍要作廢整個 family。「還能用」要三個條件同時成立：
        // 用過的 token 撤銷後 revoked_at 可能仍是 NULL，只看 revoked_at IS NULL 會數錯
        Integer stillUsable = jdbcTemplate.queryForObject(
                "SELECT count(*) FROM refresh_tokens"
                        + " WHERE family_id = (SELECT family_id FROM refresh_tokens WHERE token_hash = ?)"
                        + " AND used_at IS NULL AND revoked_at IS NULL AND expires_at > now()",
                Integer.class,
                replayedHash);
        assertThat(stillUsable).isZero();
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
            await().atMost(Duration.ofSeconds(5)).until(this::isWaitingForRefreshTokenLock);

            release.countDown();
            String issued = t1.get(5, TimeUnit.SECONDS).refreshToken();
            t2.get(5, TimeUnit.SECONDS);

            return issued;
        }
    }

    // 在 lambda 裡等 latch：InterruptedException 是 checked exception，lambda 不能直接丟。
    // 有逾時：測試寫錯、沒人 countDown 時最多卡 10 秒就失敗，不會讓整個測試套件掛住。
    private static void waitFor(CountDownLatch latch) {
        try {
            if (!latch.await(10, TimeUnit.SECONDS)) {
                throw new IllegalStateException("latch was never released");
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }

    // 是否有連線卡在 refresh_tokens 的列鎖上。只有 PostgreSQL 知道；
    // 呼叫前的 countDown 只能證明「快要呼叫」，不能證明已經在等鎖。
    private boolean isWaitingForRefreshTokenLock() {
        return jdbcTemplate.queryForObject(
                        "SELECT COUNT(*) FROM pg_stat_activity WHERE wait_event_type = 'Lock'"
                                + " AND query ILIKE '%refresh_token%' AND datname = CURRENT_DATABASE()",
                        Integer.class)
                > 0;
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
