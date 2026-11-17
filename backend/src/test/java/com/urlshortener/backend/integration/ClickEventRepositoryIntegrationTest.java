package com.urlshortener.backend.integration;

import static org.assertj.core.api.Assertions.assertThat;

import com.urlshortener.backend.application.dto.CreateUrlRequest;
import com.urlshortener.backend.application.dto.RegisterRequest;
import com.urlshortener.backend.application.service.UrlService;
import com.urlshortener.backend.application.service.UserService;
import com.urlshortener.backend.domain.port.ClickEventRepository;
import com.urlshortener.backend.infrastructure.persistence.SpringDataUrlRepository;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

/**
 * P3-02 每日統計 SQL 的整合測試：用真的 PostgreSQL（Testcontainers）驗 native query 本身。
 *
 * <p>AnalyticsServiceTest 把 ClickEventRepository 整個 mock 掉，所以 SQL 那一層 —— {@code AT TIME ZONE 'UTC'}、加引號的 alias、
 * Instant 參數 —— 在那邊一次都沒被執行過。P3-02 課中遇到的 bug 有一半在這一層，而且都只有連到真的 PostgreSQL 才看得到：
 *
 * <ul>
 *   <li>參數用 LocalDate → PostgreSQL 把它轉成「session 時區的午夜」→ 本機（台北）多出一列 9/27
 *   <li>少了 AT TIME ZONE 'UTC' → 依連線的 session 時區切天
 *   <li>alias 沒加引號 → PostgreSQL 轉小寫 → projection 對不上、安靜地回 null
 * </ul>
 *
 * <p>測的是 port（實際是 JpaClickEventRepositoryAdapter）而不是 Spring Data interface：一次涵蓋 SQL、projection、轉成 Map 三段。
 *
 * <p>{@code @Transactional} 有兩個作用：① 測試結束自動 rollback，資料不殘留；② JdbcTemplate、SET LOCAL、JPA 的查詢共用同一條連線
 * —— SET LOCAL 才會對查詢生效。import 必須是 Spring 的 {@code org.springframework.transaction.annotation.Transactional}。
 * ⚠️ 不要把 {@code @Transactional} 搬到 IntegrationTestBase：ClickRecordingIntegrationTest 的點擊是 @Async 背景執行緒用另一條連線寫入的，
 * 看不到測試交易裡還沒 commit 的資料。
 *
 * <p>紅燈實驗（已做過，兩個都紅）：
 *
 * <ul>
 *   <li>SQL 拿掉 AT TIME ZONE 'UTC' → 在台北 session 下切成 {10/5=2, 10/6=1}
 *   <li>Spring Data 參數改回 LocalDate（adapter 傳 LocalDate.ofInstant(from, UTC)）→ 邊界變台北午夜 → 9/27 那筆被算進來
 * </ul>
 */
@Transactional
public class ClickEventRepositoryIntegrationTest extends IntegrationTestBase {

    @Autowired
    ClickEventRepository clickEventRepository;

    @Autowired
    UrlService urlService;

    @Autowired
    UserService userService;

    @Autowired
    SpringDataUrlRepository urlRepository;

    @Autowired
    JdbcTemplate jdbcTemplate;

    @Test
    void countByUrlIdGroupByDate_shouldBucketByUtcDate_andExcludeClicksBeforeFrom() {
        // ── Arrange ──────────────────────────────
        // ⚠️ 靈魂：強制 session 時區為非 UTC，讓測試結果不取決於「跑在哪台機器」。
        //    session 時區預設來自 JVM（PgJDBC 連線時送 TimeZone.getDefault()）：本機 WSL 是 Asia/Taipei，CI（GitHub Actions）是 UTC。
        //    時區 bug 只在 session 不是 UTC 時才現形 → 少了這行，測試在本機會紅、在 CI 永遠綠，
        //    而 CI 才是合併進 main 的必要檢查（導師在 scratch 副本以 -Duser.timezone=UTC 實測：拿掉 AT TIME ZONE 'UTC' 仍是綠燈）。
        // 用 SET LOCAL 不用 SET：SET 在 rollback 後仍留在這條連線上，連線回到 Hikari pool，下一個拿到它的測試就在台北時區下跑
        //    → 結果取決於測試執行順序。SET LOCAL 只到交易結束為止。
        // SET LOCAL 在交易外執行時，PostgreSQL 只發 WARNING、設定完全不生效 —— 所以 class 上的 @Transactional 不能少、也不能 import 錯
        jdbcTemplate.execute("SET LOCAL TIME ZONE 'Asia/Taipei'");

        // 建 URL 照 ClickRecordingIntegrationTest 的做法：直接呼叫 service（click_events.url_id 有 FK，必須真的有一筆 URL）
        String email = "count-by-url-id@example.com";
        userService.register(new RegisterRequest(email, "password123"));

        String shortCode = urlService
                .generateShortUrl(new CreateUrlRequest("https://example.com", null, null), email)
                .getShortCode();

        Long urlId = urlRepository.findByShortCode(shortCode).orElseThrow().getId();

        // 點擊直接 INSERT、自己指定 clicked_at：不經過 @Async，不用等；時間由測試控制，結果固定。
        // 時間字面值都帶 Z（UTC）→ 存進去的時間點不受上面的 session 時區影響。只插 url_id 與 clicked_at，其他欄位與這個測試無關。
        //
        // ① 守「from 的邊界在 UTC 午夜」：9/27 20:00Z = 台北 9/28 04:00。
        //    只有落在 [9/27 16:00Z, 9/28 00:00Z) 這 8 小時內的點擊，分得出「UTC 午夜」與「台北午夜（9/27 16:00Z）」兩種邊界；
        //    更早的資料（例如 9/20）兩種邊界都會排除，測不到任何東西
        jdbcTemplate.update(
                "INSERT INTO click_events (url_id, clicked_at) VALUES (?, ?::timestamptz)",
                urlId,
                "2026-09-27T20:00:00Z");
        // ② ③ ④ 守「以 UTC 切天」：都落在 UTC 16:00–24:00 → 換成台北時間是隔天。
        //    10/4 22:10Z、22:20Z = 台北 10/5 早上；10/5 22:20Z = 台北 10/6 早上
        jdbcTemplate.update(
                "INSERT INTO click_events (url_id, clicked_at) VALUES (?, ?::timestamptz)",
                urlId,
                "2026-10-04T22:10:00Z");
        jdbcTemplate.update(
                "INSERT INTO click_events (url_id, clicked_at) VALUES (?, ?::timestamptz)",
                urlId,
                "2026-10-04T22:20:00Z");
        jdbcTemplate.update(
                "INSERT INTO click_events (url_id, clicked_at) VALUES (?, ?::timestamptz)",
                urlId,
                "2026-10-05T22:20:00Z");

        // ── Act ──────────────────────────────────
        // from 傳 Instant（明確的時間點），PostgreSQL 不會再用 session 時區重新解讀它
        Map<LocalDate, Long> result =
                clickEventRepository.countByUrlIdGroupByDate(urlId, Instant.parse("2026-09-28T00:00:00Z"));

        // ── Assert ───────────────────────────────
        // Exactly：保證 9/27 不在結果裡（只用 contains 的話，多一列照樣綠）。
        // InAnyOrder：Map 本來就沒有順序；排序與補零是 AnalyticsService 的事。
        // 若 alias 大小寫對不上，projection 會回 null → 這裡也會紅
        assertThat(result)
                .containsExactlyInAnyOrderEntriesOf(Map.of(
                        LocalDate.parse("2026-10-04"), 2L,
                        LocalDate.parse("2026-10-05"), 1L));

        // 總數是「全部歷史」：包含 from 之前的 9/27 那筆 → 4，不是每日加總的 3
        assertThat(clickEventRepository.countByUrlId(urlId)).isEqualTo(4L);
    }
}
