package com.urlshortener.backend.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.urlshortener.backend.application.dto.CreateUrlRequest;
import com.urlshortener.backend.application.dto.RegisterRequest;
import com.urlshortener.backend.application.service.UrlService;
import com.urlshortener.backend.application.service.UserService;
import com.urlshortener.backend.infrastructure.persistence.SpringDataUrlRepository;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/**
 * P3-01 的驗收測試：用真的 PostgreSQL、真的 Redis、真的 @Async，驗證「redirect → 背景記錄點擊」從頭到尾接得起來。
 *
 * <p>守的是 §F8（docs/code-review-2026-07-08.md）：§F8 之前 cache 只存 originalUrl，cache 命中時拼出來的 Url 沒有 id → 點擊記不進去。
 * 前面的測試都是一段一段分開驗（UrlServiceTest、ClickServiceTest、RedirectControllerTest 都用 mock），
 * 只有這個測試能證明它們接起來之後真的能運作。
 *
 * <p>紅燈實驗（已做過）：把 RedisCacheService.get 組 Url 時的 id 改成 null（回到 §F8 以前）→
 *
 * <ul>
 *   <li>兩次 GET 照樣回 302、Redis key 也在 —— redirect 本身完全不受影響
 *   <li>背景 INSERT 被 DB 擋下：null value in column "url_id" ... violates not-null constraint，
 *       只由 SimpleAsyncUncaughtExceptionHandler 印一行 ERROR（Unexpected exception occurred invoking async method）
 *   <li>Awaitility 等滿 5 秒後失敗：expected: 2L but was: 1L（只有 cache miss 那一筆）
 * </ul>
 *
 * <p>正式環境的樣子：沒有任何請求失敗，只有背景 log 的 ERROR；cache 命中率 95% 時，統計只會顯示約 5% 的真實點擊。 這種 bug 只有這種端到端測試抓得到。
 *
 * <p>和 SecurityRoutingIntegrationTest 用同一組註解（IntegrationTestBase + @AutoConfigureMockMvc）→ Spring 重用同一個 context，不必重新啟動。
 */
@AutoConfigureMockMvc
public class ClickRecordingIntegrationTest extends IntegrationTestBase {

    @Autowired
    MockMvc mockMvc;

    // Arrange 用：直接呼叫 service 建立短網址（理由見 Arrange 區段）
    @Autowired
    UrlService urlService;

    @Autowired
    UserService userService;

    // generateShortUrl 的回應沒有 id → 用 short code 回查 DB 取得 url_id
    @Autowired
    SpringDataUrlRepository urlRepo;

    // 確認第 1 次 GET 之後 cache 真的寫進 Redis（證明第 2 次走的是 cache hit）
    @Autowired
    StringRedisTemplate redisTemplate;

    // 直接查 click_events table：不為了測試在 production 的 repository 加 countByUrlId，
    // 而且驗證的是「資料真的進了 DB」，不依賴 JPA 對應寫得對不對
    @Autowired
    JdbcTemplate jdbcTemplate;

    @Test
    void redirect_shouldRecordClickWithUrlId_onBothCacheMissAndCacheHit() throws Exception {
        // ── Arrange ──────────────────────────────
        // 用最短路徑建資料：直接呼叫 UrlService，不走「註冊 → 登入 → POST /api/urls」。
        //   ① 失敗歸因：這個測試要驗的是 redirect → 記錄點擊；建資料還要經過註冊、登入的話，
        //      那幾段壞掉時這裡也會紅，誤導你去查錯地方
        //   ② 避開限流：POST /api/urls 有 rate limit（容量 10），而計數器在共用的 context 裡、所有測試共享
        // email 對不到任何使用者 → userId 為 null（urls.user_id 允許 null），不影響這個測試
        String email = "redirect-should-record@example.com";
        userService.register(new RegisterRequest(email, "password123"));

        String shortCode = urlService
                .generateShortUrl(new CreateUrlRequest("https://example.com", null, null), email)
                .getShortCode();

        Long urlId = urlRepo.findByShortCode(shortCode).orElseThrow().getId();

        // ── Act ──────────────────────────────────
        // 第 1 次：cache miss → 查 DB → 寫入 cache → 記錄點擊（DB 回來的 Url 本來就有 id）
        mockMvc.perform(get("/" + shortCode)).andExpect(status().isFound());

        // ⚠️ 靈魂：證明第 2 次 GET 走的是 cache hit 路徑（§F8 修的就是這條路徑）。
        //    少了這行，萬一 cache 寫入壞掉（每次都 miss、每次都查 DB），DB 回來的 Url 一樣有 id、一樣記 2 筆
        //    → 測試照樣綠燈，卻完全沒驗到 cache hit。key 格式要和 RedisCacheService 的 URL_CACHE_PREFIX 一致
        assertThat(redisTemplate.hasKey("url:v2:" + shortCode)).isTrue();

        // 第 2 次：cache hit → id 來自 Redis 裡的 CachedUrl → 記錄點擊
        mockMvc.perform(get("/" + shortCode)).andExpect(status().isFound());

        // ── Assert ───────────────────────────────
        // 點擊是在背景執行緒寫入的：302 回來時 INSERT 可能還在 queue 裡排隊 → 下一行直接查會時有時無（race condition）。
        // Awaitility 每隔一小段時間重查一次，一通過就結束（通常幾十毫秒）；超過 atMost 才失敗。
        //   不用 Thread.sleep：每次都白等，CI 慢一點照樣失敗。
        //   atMost 不要設太長：失敗時要等滿這段時間才會結束（紅燈實驗就是等了 5 秒）。
        // import 必須是 org.awaitility.Awaitility —— 不是 org.testcontainers.shaded.org.awaitility
        //   （那是 Testcontainers 內部複製的版本，升級時可能消失；package 有 shaded / internal 的都別用）
        await().atMost(Duration.ofSeconds(5))
                .untilAsserted(() -> assertThat(countClicks(urlId)).isEqualTo(2));
    }

    @Test
    void redirect_shouldTruncateUserAgent_whenUserAgentExceedsLimit() throws Exception {
        // ── Arrange ──────────────────────────────
        String email = "redirect-should-truncate@example.com";
        userService.register(new RegisterRequest(email, "password123"));

        String shortCode = urlService
                .generateShortUrl(new CreateUrlRequest("https://example.com", null, null), email)
                .getShortCode();

        Long urlId = urlRepo.findByShortCode(shortCode).orElseThrow().getId();
        String userAgent = "a".repeat(512) + "b".repeat(7488); // 共 8000，審查實測的長度

        // ── Act ──────────────────────────────────
        mockMvc.perform(get("/" + shortCode).header("User-Agent", userAgent)).andExpect(status().isFound());

        // ── Assert ───────────────────────────────
        await().atMost(Duration.ofSeconds(5))
                .untilAsserted(() -> assertThat(jdbcTemplate.queryForList(
                                "SELECT user_agent FROM click_events WHERE url_id = ?", String.class, urlId))
                        .containsExactly("a".repeat(512)));
    }

    // 用 url_id 篩選，不數整張表：容器是所有測試共用的，其他測試的 redirect 也會寫入 click_events
    private long countClicks(Long urlId) {
        return jdbcTemplate.queryForObject("SELECT COUNT(*) FROM click_events WHERE url_id = ?", Long.class, urlId);
    }
}
