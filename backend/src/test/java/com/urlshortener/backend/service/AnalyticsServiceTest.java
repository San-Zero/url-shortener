package com.urlshortener.backend.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.urlshortener.backend.application.dto.UrlStatsResponse;
import com.urlshortener.backend.application.dto.UrlStatsResponse.Bucket;
import com.urlshortener.backend.application.service.AnalyticsService;
import com.urlshortener.backend.application.service.UrlService;
import com.urlshortener.backend.application.service.UserService;
import com.urlshortener.backend.domain.exception.AuthenticatedUserNotFoundException;
import com.urlshortener.backend.domain.exception.UrlAccessDeniedException;
import com.urlshortener.backend.domain.exception.UrlNotFoundException;
import com.urlshortener.backend.domain.model.Url;
import com.urlshortener.backend.domain.model.User;
import com.urlshortener.backend.domain.port.ClickEventRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.Map;
import java.util.Optional;
import org.assertj.core.groups.Tuple;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * P3-02 AnalyticsService 的單元測試。分兩組：
 *
 * <ul>
 *   <li><b>統計規則</b>（第 1 個測試）：近 7 天以 UTC 切天、補零、總數是全部歷史
 *   <li><b>存取規則</b>（其餘測試）：只有擁有者看得到；資訊不足一律拒絕（預設拒絕 / fail closed）
 * </ul>
 *
 * <p>被測流程：① code → 完整的 Url（不走 cache、不擋過期）→ ② email → 請求者 → ③ url.isOwnedBy(請求者 id) → ④ 查統計。
 * ①找不到 = 404；②找不到或③不成立 = 403，而且一律在 ④ 之前結束。
 *
 * <p>拒絕的測試比放行的測試重要：存取控制的漏洞幾乎都是「該拒絕的沒拒絕」（OWASP Top 10 2021 A01 Broken Access Control）。
 * isOwnedBy 各種 null 組合（含最危險的 null/null）在 UrlTest 測，這裡只測 service 把它接對了。
 */
@ExtendWith(MockitoExtension.class)
public class AnalyticsServiceTest {

    private static final String CODE = "abc";
    private static final String OWNER_EMAIL = "owner@example.com";
    // URL_ID（1）與 OWNER_ID（10）刻意不同：若 service 誤把 requester.getId() 傳給統計查詢，
    // 統計的 stub（綁在 URL_ID 上）就對不上 → 測試紅。兩個值相同的話，這種 bug 抓不到。
    private static final long URL_ID = 1L;
    private static final long OWNER_ID = 10L;
    private static final long OTHER_ID = 20L; // 「別人」：連結屬於他，但來查的是 OWNER

    // 共用骨架：只放「建立物件」，stub 留在各測試裡（同 UrlServiceTest 的規則）
    @Mock
    ClickEventRepository mockClickEventRepository;

    Clock clock;

    @Mock
    UrlService mockUrlService;

    @Mock
    UserService mockUserService;

    AnalyticsService analyticsService;

    @BeforeEach
    void setUp() {
        // ⚠️ 時間點刻意選在「台北 10/5 07:30 = UTC 10/4 23:30」：同一個瞬間，兩個時區的日期不同。
        //    只有台北 00:00–08:00 這段時間看得出時區 bug —— 白天寫測試、白天跑 CI 都會是綠的，所以要用 Clock 固定下來。
        // ⚠️ clock 故意帶 Asia/Taipei（不是 UTC）：service 只能拿 clock 的「時間點」，時區必須自己明寫 UTC。
        //    若 service 誤寫成 LocalDate.now(clock)，今天會變成台北的 10/5 → 測試紅。守的是「以 UTC 切天」這條規則。
        clock = Clock.fixed(Instant.parse("2026-10-04T23:30:00Z"), ZoneId.of("Asia/Taipei"));
        analyticsService = new AnalyticsService(mockClickEventRepository, clock, mockUrlService, mockUserService);
    }

    /**
     * 驗 getUrlStats 的三件事：① 交給 port 的 from 是「UTC 今天往前 6 天的 00:00Z」② 回傳剛好 7 天、依日期排序、沒點擊的日子補 0 ③ totalClicks 原樣來自
     * countByUrlId。
     *
     * <p>這也是唯一的「擁有者正常放行」測試：存取規則的拒絕測試都以它為對照（只差在 Arrange 的某一項）。
     *
     * <p>紅燈實驗（已做過）：
     *
     * <ul>
     *   <li>service 改成 LocalDate.now(clock) → 日期整段變 9/29–10/5，而且全部是 0（from 錯 → stub 對不上 → 空 Map）
     *   <li>datesUntil(today.plusDays(1)) 改成 datesUntil(today) → 只剩 6 筆，少了 10/4
     * </ul>
     */
    @Test
    void getUrlStats_shouldReturnTotalAndSevenUtcDays_withZeroFill() {
        // ── Arrange ──────────────────────────────
        // UTC 今天 = 10/4 → 近 7 天 = 9/28 … 10/4 → from = 9/28 的 UTC 午夜
        Instant expectedFrom = Instant.parse("2026-09-28T00:00:00Z");

        // 連結屬於 OWNER、來查的也是 OWNER → 通過存取檢查，才走得到統計
        when(mockUrlService.findByCodeIncludingExpired(CODE)).thenReturn(Optional.of(urlOwnedBy(OWNER_ID)));

        when(mockUserService.getAuthenticatedUser(OWNER_EMAIL)).thenReturn(owner());

        // 42 刻意和每日加總（3 + 5 = 8）不同：總數是「全部歷史」，不是近 7 天的加總。
        //   若有人改成把 dailyClicks 加起來當 total，這裡會紅
        when(mockClickEventRepository.countByUrlId(URL_ID)).thenReturn(42L);
        // ⚠️ 靈魂：stub 用「確切值」，不用 any() —— stub 本身就是 from 的驗證，不需要 ArgumentCaptor。
        //    from 算錯 → 這行 stub 對不上 → Mockito 對未 stub 的 Map 方法回傳空 Map → 7 天全部補成 0 → 下面 3L / 5L 的斷言紅。
        //    所以 stub 的值必須「非零」：若只斷言「有 7 筆」，from 錯了照樣全 0、照樣綠（假綠）。
        // 只給兩天、中間留空 → 補零邏輯才會被測到（7 天都有資料的話，getOrDefault 改成 get 也照樣綠）
        when(mockClickEventRepository.countByUrlIdGroupByDate(URL_ID, expectedFrom))
                .thenReturn(Map.of(LocalDate.parse("2026-09-28"), 3L, LocalDate.parse("2026-10-02"), 5L));

        // ── Act ──────────────────────────────────
        UrlStatsResponse result = analyticsService.getUrlStats(CODE, OWNER_EMAIL);

        // ── Assert ───────────────────────────────
        assertThat(result.getAllTimeClicks()).isEqualTo(42L);
        // 釘住對外標籤是 "UTC"：若常數換成 ZoneOffset.UTC，getId() 是 "Z"，編譯照過、只有這行會紅
        assertThat(result.getDaily().getTimezone()).isEqualTo("UTC");
        // extracting + tuple：Bucket 只有 @Getter、沒有 equals → 不能直接 containsExactly(new Bucket(...))。
        // containsExactly 一次鎖住三件事：筆數（7）、順序（依日期）、每天的數字（含補上的 0）
        assertThat(result.getDaily().getBuckets())
                .extracting(Bucket::getDate, Bucket::getClicks)
                .containsExactly(
                        Tuple.tuple(LocalDate.parse("2026-09-28"), 3L),
                        Tuple.tuple(LocalDate.parse("2026-09-29"), 0L),
                        Tuple.tuple(LocalDate.parse("2026-09-30"), 0L),
                        Tuple.tuple(LocalDate.parse("2026-10-01"), 0L),
                        Tuple.tuple(LocalDate.parse("2026-10-02"), 5L),
                        Tuple.tuple(LocalDate.parse("2026-10-03"), 0L),
                        Tuple.tuple(LocalDate.parse("2026-10-04"), 0L));
    }

    /**
     * 驗「A 的連結，B 來查」→ 403，而且一筆點擊資料都沒查。
     *
     * <p>若刪掉 service 的擁有權檢查（③ 的 if）→ 這個測試紅。
     */
    @Test
    void getUrlStats_shouldDenyAndQueryNothing_whenRequesterIsNotOwner() {
        // ── Arrange ──────────────────────────────
        // 跟第 1 個測試只差一項：連結的擁有者是 OTHER，不是來查的 OWNER
        when(mockUrlService.findByCodeIncludingExpired(CODE)).thenReturn(Optional.of(urlOwnedBy(OTHER_ID)));
        when(mockUserService.getAuthenticatedUser(OWNER_EMAIL)).thenReturn(owner());

        // ── Act + Assert ─────────────────────────
        // 只斷言例外型別，不斷言訊息文字：訊息改措辭不是行為改變，綁死文字會讓測試 over-specified
        assertThatThrownBy(() -> analyticsService.getUrlStats(CODE, OWNER_EMAIL))
                .isInstanceOf(UrlAccessDeniedException.class);
        // ⚠️ 靈魂：權限檢查必須在「做事」之前。
        //    只斷言例外不夠 —— 若把檢查搬到統計查詢之後，例外照樣丟出，但被拒絕的請求已經消耗了兩條查詢。
        //    這行是唯一抓得到「檢查順序錯了」的斷言
        verifyNoInteractions(mockClickEventRepository);
    }

    /**
     * 驗「連結沒有擁有者（userId = null）」→ 403。預設拒絕：null 不代表「大家都能看」，而是「沒有人能證明它是自己的」。
     *
     * <p>為什麼這很重要：V1 migration 的 urls.user_id 是 ON DELETE SET NULL —— 使用者刪帳號時，他所有連結的 user_id 都會變 null。
     * 若 null 被當成「公開」，刪帳號會讓他全部連結的統計瞬間公開。
     */
    @Test
    void getUrlStats_shouldDenyAndQueryNothing_whenUrlHasNoOwner() {
        // ── Arrange ──────────────────────────────
        when(mockUrlService.findByCodeIncludingExpired(CODE)).thenReturn(Optional.of(urlOwnedBy(null)));
        when(mockUserService.getAuthenticatedUser(OWNER_EMAIL)).thenReturn(owner());

        // ── Act + Assert ─────────────────────────
        assertThatThrownBy(() -> analyticsService.getUrlStats(CODE, OWNER_EMAIL))
                .isInstanceOf(UrlAccessDeniedException.class);
        verifyNoInteractions(mockClickEventRepository);
    }

    /**
     * 驗「token 有效、帳號已不在」→ AuthenticatedUserNotFoundException（handler 轉成 401），而且在查 code 之前就丟出。
     *
     * <p>先查帳號，回應就和 code 存不存在無關：拿著這顆 token 的人只會知道「自己的帳號不在了」。
     */
    @Test
    void getUrlStats_shouldThrowBeforeLookingUpCode_whenAuthenticatedUserIsGone() {
        // ── Arrange ──────────────────────────────
        when(mockUserService.getAuthenticatedUser(OWNER_EMAIL))
                .thenThrow(new AuthenticatedUserNotFoundException("Authenticated user no longer exists."));

        // ── Act + Assert ─────────────────────────
        assertThatThrownBy(() -> analyticsService.getUrlStats(CODE, OWNER_EMAIL))
                .isInstanceOf(AuthenticatedUserNotFoundException.class);
        verifyNoInteractions(mockUrlService, mockClickEventRepository); // 先查帳號：連 code 都還沒查
    }

    /**
     * 驗「code 不存在」→ 404（UrlNotFoundException），與 403 分開。
     *
     * <p>回 404 不會多洩漏什麼：公開的 GET /{code} redirect 本來就會告訴任何人這個 code 存不存在（302 / 404 / 410）。
     */
    @Test
    void getUrlStats_shouldThrowNotFound_whenCodeDoesNotExist() {
        // ── Arrange ──────────────────────────────
        when(mockUserService.getAuthenticatedUser(OWNER_EMAIL)).thenReturn(owner());
        when(mockUrlService.findByCodeIncludingExpired(CODE)).thenReturn(Optional.empty());

        // ── Act + Assert ─────────────────────────
        assertThatThrownBy(() -> analyticsService.getUrlStats(CODE, OWNER_EMAIL))
                .isInstanceOf(UrlNotFoundException.class);
        verifyNoInteractions(mockClickEventRepository);
    }

    /**
     * 驗「擁有者查已過期的連結」→ 照樣拿得到統計。過期是 redirect 的規則（不再轉址，回 410），不是統計的規則：
     * 活動結束、連結過期之後，正是擁有者最需要看成效的時候。
     *
     * <p>這是唯一守住這條規則的測試：若 service 加上 {@code if (url.isExpired()) throw ...} → 只有這個測試紅，其他測試全綠
     * （其他測試的連結都沒有 expiresAt）。
     */
    @Test
    void getUrlStats_shouldReturnStats_whenOwnerQueriesExpiredUrl() {
        // ── Arrange ──────────────────────────────
        // 跟第 1 個測試只差一項：連結已過期。用固定的過去時間
        Url expiredUrl = Url.builder()
                .id(URL_ID)
                .userId(OWNER_ID)
                .shortCode(CODE)
                .originalUrl("https://example.com")
                .expiresAt(ZonedDateTime.parse("2026-01-01T00:00:00Z"))
                .build();

        when(mockUrlService.findByCodeIncludingExpired(CODE)).thenReturn(Optional.of(expiredUrl));
        when(mockUserService.getAuthenticatedUser(OWNER_EMAIL)).thenReturn(owner());

        when(mockClickEventRepository.countByUrlId(URL_ID)).thenReturn(42L);
        // 每日統計刻意不 stub：沒 stub 的 Map 方法回空 Map → 補成 7 個 0，不影響這個測試。
        // 統計算得對不對是第 1 個測試的事；這裡只證明「有拿到統計、沒被擋下」

        // ── Act ──────────────────────────────────
        UrlStatsResponse result = analyticsService.getUrlStats(CODE, OWNER_EMAIL);

        // ── Assert ───────────────────────────────
        assertThat(result.getAllTimeClicks()).isEqualTo(42L);
    }

    // 只建物件、不 stub：stub 留在各測試的 Arrange 裡，讀測試的人才看得到每個情境的完整前提
    private Url urlOwnedBy(Long userId) {
        return Url.builder()
                .id(URL_ID)
                .userId(userId)
                .shortCode(CODE)
                .originalUrl("https://example.com")
                .build();
    }

    private User owner() {
        return User.builder().id(OWNER_ID).email(OWNER_EMAIL).build();
    }
}
