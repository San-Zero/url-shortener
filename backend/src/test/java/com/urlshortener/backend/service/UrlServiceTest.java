package com.urlshortener.backend.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.AssertionsForClassTypes.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.urlshortener.backend.application.config.AccountLimitProperties;
import com.urlshortener.backend.application.config.AnonymousLinkProperties;
import com.urlshortener.backend.application.dto.CreateUrlRequest;
import com.urlshortener.backend.application.dto.CreateUrlResponse;
import com.urlshortener.backend.application.dto.UrlListResponse;
import com.urlshortener.backend.application.service.UrlService;
import com.urlshortener.backend.application.service.UserService;
import com.urlshortener.backend.domain.exception.AnonymousQuotaExhaustedException;
import com.urlshortener.backend.domain.exception.AuthenticatedUserNotFoundException;
import com.urlshortener.backend.domain.exception.DailyLinkLimitReachedException;
import com.urlshortener.backend.domain.exception.DuplicateAliasException;
import com.urlshortener.backend.domain.exception.InvalidAliasException;
import com.urlshortener.backend.domain.exception.LoginRequiredException;
import com.urlshortener.backend.domain.exception.UrlAccessDeniedException;
import com.urlshortener.backend.domain.exception.UrlDeactivatedException;
import com.urlshortener.backend.domain.model.PageQuery;
import com.urlshortener.backend.domain.model.PageResult;
import com.urlshortener.backend.domain.model.RedirectTarget;
import com.urlshortener.backend.domain.model.SortDirection;
import com.urlshortener.backend.domain.model.SortField;
import com.urlshortener.backend.domain.model.Url;
import com.urlshortener.backend.domain.model.User;
import com.urlshortener.backend.domain.port.AnonymousLinkQuota;
import com.urlshortener.backend.domain.port.UrlCache;
import com.urlshortener.backend.domain.port.UrlRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

@ExtendWith(MockitoExtension.class)
public class UrlServiceTest {

    // 共用骨架：只放「建立物件」，不要把 when(...) 搬進來
    // —— 共用 stub 會讓不同測試共享你看不見的前提
    @Mock
    UrlRepository mockUrlRepo;

    @Mock
    UserService mockUserService;

    @Mock
    UrlCache mockUrlCache;

    @Mock
    AnonymousLinkQuota mockAnonymousLinkQuota;

    Clock clock;

    UrlService service;

    ZonedDateTime now;

    private static final Duration TTL = Duration.ofHours(2);

    static Stream<Arguments> anonymousExpiresAtCases() {
        return Stream.of(
                Arguments.of(Duration.ofHours(1), Duration.ofHours(1)), // 比上限短：照存
                Arguments.of(Duration.ofDays(30), TTL), // 比上限長：改成上限
                Arguments.of(TTL, TTL) // 剛好等於上限：不變
                );
    }

    @BeforeEach
    void setUp() {
        // 每個測試前都重新建立 → 測試之間不共享狀態
        clock = Clock.fixed(Instant.parse("2026-12-07T00:00:00Z"), ZoneOffset.UTC);
        now = ZonedDateTime.now(clock);
        service = new UrlService(
                mockUrlRepo,
                mockUserService,
                mockUrlCache,
                clock,
                new AnonymousLinkProperties(TTL),
                mockAnonymousLinkQuota,
                new AccountLimitProperties(3, 50));
    }

    /**
     * 驗「service 交給 repository 的 Url 物件內容正確」（輸入側）。
     * 注意：這裡不斷言 response —— 那是另一個行為，見下一個測試。
     */
    @Test
    void generateShortUrl_shouldBuildUrlWithEncodedCodeAndOwner() {
        // ── Arrange ──────────────────────────────
        CreateUrlRequest request = new CreateUrlRequest("https://example.com", null, null);
        User user = User.builder().id(99L).email("test@test.com").build();

        // stub：讓 id 生成可預測 → encode(1) = "b"
        when(mockUrlRepo.nextId()).thenReturn(1L);
        // stub：讓 email → userId 的查詢有結果
        when(mockUserService.getAuthenticatedUser("test@test.com")).thenReturn(user);
        // stub：save() 必須回傳非 null，否則 service 取 result.getShortCode() 會 NPE
        //       這是「道具」，不是斷言對象
        when(mockUrlRepo.save(any(Url.class)))
                .thenReturn(Url.builder().id(1L).shortCode("b").build());

        // ── Act ──────────────────────────────────
        service.generateShortUrl(request, "test@test.com");

        // ── Assert ───────────────────────────────
        // captor 攔截「service 親手建出來、往外送的那個物件」
        // → 這是被測程式的產出，不是我們餵進去的值
        ArgumentCaptor<Url> captor = ArgumentCaptor.forClass(Url.class);
        verify(mockUrlRepo).save(captor.capture()); // verify(mock) 等同 times(1)，不用兩者都寫

        Url built = captor.getValue();
        assertThat(built.getShortCode()).isEqualTo("b"); // Base62 編碼結果
        assertThat(built.getUserId()).isEqualTo(99L); // P2-05：URL 歸屬到登入者
        assertThat(built.getOriginalUrl()).isEqualTo("https://example.com");
    }

    /**
     * 驗「回應的值來自 save() 的回傳」（輸出側 / provenance）。
     * 關鍵：stub 值刻意跟 service 算出來的不同，否則分辨不出兩者。
     */
    @Test
    void generateShortUrl_shouldReturnResponseFromSavedUrl() {
        // ── Arrange ──────────────────────────────
        CreateUrlRequest request = new CreateUrlRequest("https://example.com", null, null);

        User user = User.builder().id(99L).email("test@test.com").build();

        // ⚠️ 故意用「絕不可能由 service 算出來」的值
        //    如果 service 改成回傳本地的 url 而不是 save() 的結果，這個測試就會紅
        Url saved = Url.builder()
                .id(1L)
                .shortCode("SHORT_CODE_FROM_DB")
                .originalUrl("https://from-db.example.com")
                .customAlias("CUSTOM_ALIAS_FROM_DB")
                .build();

        when(mockUrlRepo.nextId()).thenReturn(1L);
        when(mockUserService.getAuthenticatedUser("test@test.com")).thenReturn(user);
        when(mockUrlRepo.save(any(Url.class))).thenReturn(saved);

        // ── Act ──────────────────────────────────
        CreateUrlResponse response = service.generateShortUrl(request, "test@test.com");

        // ── Assert ───────────────────────────────
        assertThat(response.getShortCode()).isEqualTo("SHORT_CODE_FROM_DB");
        assertThat(response.getOriginalUrl()).isEqualTo("https://from-db.example.com");
        assertThat(response.getCustomAlias()).isEqualTo("CUSTOM_ALIAS_FROM_DB");
    }

    @Test
    void generateShortUrl_shouldCreate_whenNthNewestIsExactly24HoursOld() {
        // ── Arrange ──────────────────────────────
        CreateUrlRequest request = new CreateUrlRequest("https://example.com", null, null);
        User user = User.builder().id(99L).email("test@test.com").build();

        // stub：讓 id 生成可預測 → encode(1) = "b"
        when(mockUrlRepo.nextId()).thenReturn(1L);
        // stub：讓 email → userId 的查詢有結果
        when(mockUserService.getAuthenticatedUser("test@test.com")).thenReturn(user);
        // stub：save() 必須回傳非 null，否則 service 取 result.getShortCode() 會 NPE
        //       這是「道具」，不是斷言對象
        when(mockUrlRepo.save(any(Url.class)))
                .thenReturn(Url.builder().id(1L).shortCode("b").build());
        when(mockUrlRepo.findCreatedAtOfNthNewest(99L, 3)).thenReturn(Optional.of(now.minusHours(24)));

        // ── Act ──────────────────────────────────
        service.generateShortUrl(request, "test@test.com");

        // ── Assert ───────────────────────────────
        ArgumentCaptor<Url> captor = ArgumentCaptor.forClass(Url.class);
        verify(mockUrlRepo).save(captor.capture());
    }

    /**
     * 驗保留字規則。標準答案寫死在測試裡，不去問被測物要清單
     * —— 否則 RESERVED 被清空時測試會「零 assertion 通過」。
     */
    @ParameterizedTest
    @ValueSource(strings = {"error", "actuator", "admin", "livez", "readyz"})
    void generateShortUrl_shouldThrowInvalidAliasException_whenAliasReserved(String reserved) {
        // Arrange + Act + Assert 三合一：assertThatThrownBy 的 lambda 就是 Act
        CreateUrlRequest request = new CreateUrlRequest("https://example.com", reserved, null);
        User user = User.builder().id(99L).email("test@test.com").build();

        when(mockUserService.getAuthenticatedUser("test@test.com")).thenReturn(user);

        assertThatThrownBy(() -> service.generateShortUrl(request, "test@test.com"))
                .isInstanceOf(InvalidAliasException.class);
        // 註：這裡不需要 stub save()，因為例外在 save() 之前就丟出來了
    }

    @Test
    void generateShortUrl_shouldThrowDuplicateAliasWithCause_whenUniqueViolationOnSave() {
        CreateUrlRequest request = new CreateUrlRequest("https://example.com", "my-alias", null);
        User user = User.builder().id(99L).email("test@test.com").build();

        DataIntegrityViolationException dbError = new DataIntegrityViolationException(
                "duplicate key value violates unique constraint \"urls_custom_alias_key\"");

        when(mockUserService.getAuthenticatedUser("test@test.com")).thenReturn(user);
        when(mockUrlRepo.nextId()).thenReturn(1L);
        // pre-check 通過（exists* 沒 stub，預設回 false），INSERT 時才被別人搶走
        when(mockUrlRepo.save(any(Url.class))).thenThrow(dbError);

        assertThatThrownBy(() -> service.generateShortUrl(request, "test@test.com"))
                .isInstanceOf(DuplicateAliasException.class)
                .cause()
                .isSameAs(dbError);
    }

    /**
     * 驗「產生的 shortCode 撞到保留字時會重新取 id」。
     * 這個測試的靈魂是 verify(times(2)) —— 它是唯一能殺死「刪掉 while」突變體的斷言。
     */
    @Test
    void generateShortUrl_shouldTakeNextId_whenEncodedCodeIsReserved() {
        // ── Arrange ──────────────────────────────
        CreateUrlRequest request = new CreateUrlRequest("https://example.com", null, null);
        User user = User.builder().id(99L).email("test@test.com").build();

        when(mockUserService.getAuthenticatedUser("test@test.com")).thenReturn(user);

        // thenReturn(a, b) = 第一次回 a、第二次回 b（之後一直回 b）
        // encode(63223153) = "error"（保留字）→ 觸發 while
        // encode(63223154) = "erros"（安全）
        when(mockUrlRepo.nextId()).thenReturn(63223153L, 63223154L);
        when(mockUrlRepo.save(any(Url.class))).thenReturn(new Url()); // 道具，不是斷言對象

        // ── Act ──────────────────────────────────
        service.generateShortUrl(request, "test@test.com");

        // ── Assert ───────────────────────────────
        ArgumentCaptor<Url> captor = ArgumentCaptor.forClass(Url.class);
        verify(mockUrlRepo).save(captor.capture());
        assertThat(captor.getValue().getShortCode()).isEqualTo("erros"); // 用的是第二個 id

        verify(mockUrlRepo, times(2)).nextId(); // ⚠️ 靈魂：證明它真的重新取了一次
    }

    /**
     * 驗「產生的 shortCode 撞到既有 alias 時會重新取 id」（P3.5-01）。
     * 與 generateShortUrl_shouldTakeNextId_whenEncodedCodeIsReserved 成對：那個守 RESERVED 分支，這個守existsByCustomAlias 分支。
     */
    @Test
    void generateShortUrl_shouldTakeNextId_whenEncodedCodeIsExistingAlias() {
        // ── Arrange ──────────────────────────────
        CreateUrlRequest request = new CreateUrlRequest("https://example.com", null, null);
        User user = User.builder().id(99L).email("test@test.com").build();

        when(mockUserService.getAuthenticatedUser("test@test.com")).thenReturn(user);

        // encode(386) = "go"（已是別人的 alias）→ 觸發 while
        // encode(387) = "gp"（沒 stub → 預設 false → 可用）
        when(mockUrlRepo.nextId()).thenReturn(386L, 387L);
        when(mockUrlRepo.existsByCustomAlias("go")).thenReturn(true);
        when(mockUrlRepo.save(any(Url.class))).thenReturn(new Url());

        // ── Act ──────────────────────────────────
        service.generateShortUrl(request, "test@test.com");

        // ── Assert ───────────────────────────────
        ArgumentCaptor<Url> captor = ArgumentCaptor.forClass(Url.class);
        verify(mockUrlRepo).save(captor.capture());
        assertThat(captor.getValue().getShortCode()).isEqualTo("gp");

        verify(mockUrlRepo, times(2)).nextId();
    }

    @Test
    void generateShortUrl_shouldThrowAndTouchNothing_whenAuthenticatedUserIsGone() {
        when(mockUserService.getAuthenticatedUser("ghost@example.com"))
                .thenThrow(new AuthenticatedUserNotFoundException("Authenticated user no longer exists."));
        assertThatThrownBy(() -> service.generateShortUrl(
                        new CreateUrlRequest("https://example.com", null, null), "ghost@example.com"))
                .isInstanceOf(AuthenticatedUserNotFoundException.class);
        verifyNoInteractions(mockUrlRepo); // 沒取序號、沒寫入（序號一旦取走就退不回去）
    }

    @Test
    void generateShortUrl_shouldExpireAtNowPlusTtl_whenAnonymousSendsNoExpiresAt() {
        CreateUrlRequest request = new CreateUrlRequest("https://example.com", null, null);
        when(mockUrlRepo.nextId()).thenReturn(1L);
        when(mockUrlRepo.save(any(Url.class))).thenReturn(new Url());
        when(mockAnonymousLinkQuota.tryAcquire()).thenReturn(true);

        service.generateShortUrl(request, null); // email 是 null：匿名

        ArgumentCaptor<Url> captor = ArgumentCaptor.forClass(Url.class);
        verify(mockUrlRepo).save(captor.capture());
        Url built = captor.getValue();

        assertThat(built.getExpiresAt().toInstant())
                .isEqualTo(ZonedDateTime.now(clock).plus(TTL).toInstant());
        assertThat(built.getUserId()).isNull();
        verifyNoInteractions(mockUserService);
    }

    @ParameterizedTest(name = "sent now+{0} -> stored now+{1}")
    @MethodSource("anonymousExpiresAtCases")
    void generateShortUrl_shouldCapExpiresAtToNowPlusTtl_whenAnonymousSendsExpiresAt(Duration sent, Duration expected) {
        ZonedDateTime now = ZonedDateTime.now(clock);
        CreateUrlRequest request = new CreateUrlRequest("https://example.com", null, now.plus(sent));
        when(mockUrlRepo.nextId()).thenReturn(1L);
        when(mockUrlRepo.save(any(Url.class))).thenReturn(new Url());
        when(mockAnonymousLinkQuota.tryAcquire()).thenReturn(true);

        service.generateShortUrl(request, null);

        ArgumentCaptor<Url> captor = ArgumentCaptor.forClass(Url.class);
        verify(mockUrlRepo).save(captor.capture());
        assertThat(captor.getValue().getExpiresAt().toInstant())
                .isEqualTo(now.plus(expected).toInstant());
    }

    @Test
    void generateShortUrl_shouldThrowAndTouchNoRepository_whenAnonymousQuotaIsExhausted() {
        when(mockAnonymousLinkQuota.tryAcquire()).thenReturn(false);

        assertThatThrownBy(
                        () -> service.generateShortUrl(new CreateUrlRequest("https://example.com", null, null), null))
                .isInstanceOf(AnonymousQuotaExhaustedException.class);
        verifyNoInteractions(mockUrlRepo); // 被拒絕的請求不取序號、不寫入
    }

    @Test
    void generateShortUrl_shouldNotSpendAnonymousQuota_whenAnonymousSendsAlias() {
        assertThatThrownBy(() ->
                        service.generateShortUrl(new CreateUrlRequest("https://example.com", "my-alias", null), null))
                .isInstanceOf(LoginRequiredException.class);
        verifyNoInteractions(mockAnonymousLinkQuota); // 注定被拒絕的請求不扣全站額度
    }

    @Test
    void generateShortUrl_shouldNotTouchAnonymousQuota_whenLoggedIn() {
        User user = User.builder().id(99L).email("test@test.com").build();
        when(mockUserService.getAuthenticatedUser("test@test.com")).thenReturn(user);
        when(mockUrlRepo.nextId()).thenReturn(1L);
        when(mockUrlRepo.save(any(Url.class)))
                .thenReturn(Url.builder().id(1L).shortCode("b").build());

        service.generateShortUrl(new CreateUrlRequest("https://example.com", null, null), "test@test.com");

        verifyNoInteractions(mockAnonymousLinkQuota);
    }

    @Test
    void generateShortUrl_shouldThrowLoginRequired_whenAnonymousSendsAlias() {
        assertThatThrownBy(() ->
                        service.generateShortUrl(new CreateUrlRequest("https://example.com", "my-alias", null), null))
                .isInstanceOf(LoginRequiredException.class);
        verifyNoInteractions(mockUrlRepo); // 連 alias 是否已存在都沒查：匿名的檢查排在查詢之前
    }

    @Test
    void generateShortUrl_shouldThrowWithRetryAfter_whenDailyLimitIsReached() {
        CreateUrlRequest request = new CreateUrlRequest("https://example.com", null, null);
        User user = User.builder().id(99L).email("test@test.com").build();

        when(mockUserService.getAuthenticatedUser("test@test.com")).thenReturn(user);
        when(mockUrlRepo.findCreatedAtOfNthNewest(99L, 3)).thenReturn(Optional.of(now.minusHours(23)));

        assertThatThrownBy(() -> service.generateShortUrl(request, "test@test.com"))
                .isInstanceOf(DailyLinkLimitReachedException.class)
                .satisfies(ex -> {
                    assertThat(ex).hasFieldOrPropertyWithValue("retryAfter", Duration.ofHours(1));
                });
        verify(mockUrlRepo, never()).nextId();
        verify(mockUrlRepo, never()).save(any());
    }

    @Test
    void generateShortUrl_shouldKeepExpiresAt_whenLoggedInUserSendsBeyondTtl() {
        ZonedDateTime now = ZonedDateTime.now(clock);
        CreateUrlRequest request = new CreateUrlRequest("https://example.com", null, now.plusDays(30));
        User user = User.builder().id(99L).email("test@test.com").build();

        when(mockUrlRepo.nextId()).thenReturn(1L);
        when(mockUserService.getAuthenticatedUser("test@test.com")).thenReturn(user);
        when(mockUrlRepo.save(any(Url.class)))
                .thenReturn(Url.builder().id(1L).shortCode("b").build());

        service.generateShortUrl(request, "test@test.com");

        ArgumentCaptor<Url> captor = ArgumentCaptor.forClass(Url.class);
        verify(mockUrlRepo).save(captor.capture());

        Url built = captor.getValue();
        assertThat(built.getExpiresAt().toInstant()).isEqualTo(now.plusDays(30).toInstant());
    }

    /**
     * 驗 §F8：cache 命中時回傳的 Url 帶有 id（P3-01 記錄 ClickEvent 需要 url_id），而且完全不碰 DB。
     * 只斷言回傳值不夠：「先查 DB、查不到再看 cache」的寫法也會綠燈 ——
     * 未 stub 的 repository 方法預設回 Optional.empty()，最後一樣落到 cache、回傳一樣的結果。
     */
    @Test
    void resolveForRedirect_shouldReturnCachedUrlWithoutQueryingDb_whenCacheHit() {
        // ── Arrange ──────────────────────────────
        RedirectTarget cachedTarget = new RedirectTarget(1L, "https://example.com");
        // 值不可能是 null → 用 Optional.of；ofNullable 會讓讀者以為這裡可能是 null
        when(mockUrlCache.get("abc")).thenReturn(Optional.of(cachedTarget));

        // ── Act ──────────────────────────────────
        Optional<RedirectTarget> result = service.resolveForRedirect("abc");

        // ── Assert ───────────────────────────────
        // assertThat(optional).isPresent() 失敗時會說「Optional 是空的」；
        // 寫成 assertThat(result.isPresent()).isTrue() 只會說 expected true but was false
        assertThat(result).isPresent();
        assertThat(result.get().id()).isEqualTo(cachedTarget.id()); // §F8 之前，cache 命中拼出來的 Url 沒有 id
        assertThat(result.get().originalUrl()).isEqualTo(cachedTarget.originalUrl());

        // ⚠️ 靈魂：命中路徑只能碰 Redis。
        //    比逐一寫 verify(mockUrlRepo, never()).findByXxx(any()) 更強 —— repository 將來新增的方法也涵蓋。
        //    預期「0 次呼叫」時不需要 ArgumentCaptor：沒有呼叫，就沒有參數可以攔截
        verifyNoInteractions(mockUrlRepo);
    }

    /**
     * 驗「用 alias 查到時，cache 以使用者傳入的 alias 當 key 寫入」。
     * 守的是 P3-01 Step 1 驗收時抓到的 bug：曾用 url.getShortCode() 當 key →
     * 寫入 url:v2:b、讀取 url:v2:my-blog → alias 永遠不命中，每次都打 DB，而且當時所有測試都是綠的。
     * 紅燈實驗：把 findAndCache 的 key 改回 url.getShortCode() → Argument(s) are different!（Wanted "my-blog"，實際 "b"）
     */
    @Test
    void resolveForRedirect_shouldCacheUnderRequestAlias_whenFoundByAlias() {
        // ── Arrange ──────────────────────────────
        // shortCode "b" 與 alias "my-blog" 刻意不同 —— 兩者相同的話，分不出 key 用的是哪一個
        Url stored = Url.builder()
                .id(42L)
                .shortCode("b")
                .customAlias("my-blog")
                .originalUrl("https://example.com")
                .build();

        // Mockito 預設值：沒 stub 的方法，回傳 Optional → Optional.empty()、數字 → 0、一般物件 → null。
        // 下面兩行即使刪掉結果也一樣（預設就是 empty），寫出來是為了讓「cache miss、short code 查不到」的情境一眼可見
        when(mockUrlCache.get("my-blog")).thenReturn(Optional.empty()); // cache miss

        // ⚠️ 為什麼是 findByShortCode("my-blog") 而不是 findByShortCode("b")？
        //
        //    方法名稱的 ShortCode 指的是「查哪一欄」，參數是「要找的值」：
        //      findByShortCode(x)   = SELECT * FROM urls WHERE short_code   = x
        //      findByCustomAlias(x) = SELECT * FROM urls WHERE custom_alias = x
        //
        //    使用者打 GET /my-blog 時，service 手上只有 "my-blog"，它不知道這是 short code 還是 alias，
        //    所以 UrlService.findAndCache 拿同一個字串把兩欄都問一次：
        //      ① short_code   欄有 "my-blog" 嗎？ → 沒有 → Optional.empty()
        //      ② custom_alias 欄有 "my-blog" 嗎？ → 有   → stored
        //    "b" 是查到 stored「之後」才知道的資訊，service 從來不會拿它去查。
        //    （比喻：紙條寫著「小明」，先問「有人本名叫小明嗎？」→ 沒有；再問「有人綽號叫小明嗎？」→ 王大明。
        //      你從沒問過「有人本名叫王大明嗎？」—— 找到他之前，你根本不知道這個名字。）
        //
        //    stub = 替 service「會問的問題」預先寫好答案，參數必須一字不差。
        //    stub 了 service 從沒問過的參數（例如 "b"），那行 stub 永遠不會生效 ——
        //    測試照樣綠，只是因為預設值剛好也是 empty。跟上面那個 cache key bug 是同一個誤解：
        //    查詢用的永遠是「使用者傳進來的值」，不是「DB 裡存的值」。
        when(mockUrlRepo.findByShortCode("my-blog")).thenReturn(Optional.empty()); // short code 查不到
        when(mockUrlRepo.findByCustomAlias("my-blog")).thenReturn(Optional.of(stored)); // alias 查得到

        // ── Act ──────────────────────────────────
        service.resolveForRedirect("my-blog");

        // ── Assert ───────────────────────────────
        // Mockito 規則：只要有一個參數用了 matcher（captor.capture() 也是 matcher），其他參數也必須全是 matcher
        //   → 固定值 "my-blog" 要包成 eq("my-blog")；直接寫 "my-blog" 會丟 InvalidUseOfMatchersException。
        // 這裡用 captor 而不是 any(Url.class)：這次呼叫「確實發生過」，可以把參數攔下來再斷言 id。
        // 也不寫成 set("my-blog", stored)：那會多綁「必須是同一個物件」（Url 沒覆寫 equals），
        //   哪天寫入 cache 前先複製一份 Url，行為正確測試卻會紅 → over-specified
        ArgumentCaptor<Url> captor = ArgumentCaptor.forClass(Url.class);
        verify(mockUrlCache).set(eq("my-blog"), captor.capture()); // ⚠️ 靈魂：eq("my-blog")
        assertThat(captor.getValue().getId()).isEqualTo(stored.getId());
        assertThat(captor.getValue().getOriginalUrl()).isEqualTo(stored.getOriginalUrl());
    }

    @Test
    void resolveForRedirect_shouldThrowDeactivatedAndNotCache_whenUrlIsInactive() {
        // ── Arrange ──────────────────────────────
        Url inactive = Url.builder()
                .id(1L)
                .shortCode("b")
                .originalUrl("https://example.com")
                .isActive(false)
                .build();

        when(mockUrlRepo.findByShortCode("b")).thenReturn(Optional.of(inactive));

        // ── Act + Assert ─────────────────────────
        assertThatThrownBy(() -> service.resolveForRedirect("b")).isInstanceOf(UrlDeactivatedException.class);
        verify(mockUrlCache, never()).set(any(), any());
    }

    @Test
    void resolveForRedirect_shouldThrowDeactivated_whenUrlIsInactiveAndExpired() {
        // ── Arrange ──────────────────────────────
        Url inactiveAndExpired = Url.builder()
                .id(1L)
                .shortCode("b")
                .originalUrl("https://example.com")
                .isActive(false)
                .expiresAt(ZonedDateTime.now().minusDays(1))
                .build();

        when(mockUrlRepo.findByShortCode("b")).thenReturn(Optional.of(inactiveAndExpired));

        // ── Act + Assert ─────────────────────────
        assertThatThrownBy(() -> service.resolveForRedirect("b")).isInstanceOf(UrlDeactivatedException.class);
    }

    @Test
    void findByCodeIncludingExpired_shouldReturnUrl_whenUrlIsExpired() {
        // ── Arrange ──────────────────────────────
        Url expired = Url.builder()
                .id(1L)
                .userId(10L)
                .shortCode("b")
                .customAlias("abc")
                .originalUrl("https://example.com")
                .expiresAt(ZonedDateTime.now().minusDays(1)) // 過期
                .build();

        when(mockUrlRepo.findByShortCode("b")).thenReturn(Optional.of(expired));

        // ── Act ──────────────────────────────────
        Optional<Url> result = service.findByCodeIncludingExpired("b");

        // ── Assert ───────────────────────────────
        assertThat(result).containsSame(expired);
        verifyNoInteractions(mockUrlCache); // cache 不應該被碰到
    }

    @Test
    void findByCodeIncludingExpired_shouldFallBackToAlias_whenShortCodeNotFound() {
        // ── Arrange ──────────────────────────────
        Url stored = Url.builder()
                .id(1L)
                .userId(10L)
                .shortCode("b")
                .customAlias("my-blog")
                .originalUrl("https://example.com")
                .build();

        when(mockUrlRepo.findByShortCode("my-blog")).thenReturn(Optional.empty());
        when(mockUrlRepo.findByCustomAlias("my-blog")).thenReturn(Optional.of(stored));

        // ── Act ──────────────────────────────────
        Optional<Url> result = service.findByCodeIncludingExpired("my-blog");

        // ── Assert ───────────────────────────────
        assertThat(result).containsSame(stored);
        verifyNoInteractions(mockUrlCache); // cache 不應該被碰到
    }

    @ParameterizedTest
    @CsvSource({"0, 0", "1, 1", "20, 1", "21, 2", "40, 2"})
    void listUrls_shouldRoundTotalPagesUp(long total, int expectedPages) {
        PageQuery query = new PageQuery(0, 20, SortField.CREATED, SortDirection.DESC);
        when(mockUserService.getAuthenticatedUser("owner@test.com"))
                .thenReturn(User.builder().id(7L).build());
        when(mockUrlRepo.findByUserId(7L, query)).thenReturn(new PageResult<>(List.of(), total));

        UrlListResponse response = service.listUrls("owner@test.com", query);

        assertThat(response.totalPages()).isEqualTo(expectedPages);
        assertThat(response.total()).isEqualTo(total);
    }

    @Test
    void listUrls_shouldMapEveryField() {
        PageQuery query = new PageQuery(0, 20, SortField.CREATED, SortDirection.DESC);
        ZonedDateTime createdAt = ZonedDateTime.parse("2026-12-01T00:00:00Z");
        ZonedDateTime expiresAt = ZonedDateTime.parse("2026-12-31T00:00:00Z");
        Url url = Url.builder()
                .id(1L)
                .shortCode("b")
                .originalUrl("https://example.com")
                .customAlias("my-alias")
                .userId(7L)
                .createdAt(createdAt)
                .expiresAt(expiresAt)
                .isActive(false) // 和預設值 true 相反：漏對應這個欄位就會紅
                .build();
        when(mockUserService.getAuthenticatedUser("owner@test.com"))
                .thenReturn(User.builder().id(7L).build());
        when(mockUrlRepo.findByUserId(7L, query)).thenReturn(new PageResult<>(List.of(url), 1));

        UrlListResponse response = service.listUrls("owner@test.com", query);

        assertThat(response.items()).singleElement().satisfies(item -> {
            assertThat(item.shortCode()).isEqualTo("b");
            assertThat(item.originalUrl()).isEqualTo("https://example.com");
            assertThat(item.customAlias()).isEqualTo("my-alias");
            assertThat(item.createdAt()).isEqualTo(createdAt);
            assertThat(item.expiresAt()).isEqualTo(expiresAt);
            assertThat(item.active()).isFalse();
        });
        assertThat(response.page()).isZero();
        assertThat(response.size()).isEqualTo(20);
    }

    @Test
    void deactivate_shouldThrowBeforeLookingUpCode_whenAuthenticatedUserIsGone() {
        when(mockUserService.getAuthenticatedUser("ghost@example.com"))
                .thenThrow(new AuthenticatedUserNotFoundException("Authenticated user no longer exists."));
        assertThatThrownBy(() -> service.deactivate("b", "ghost@example.com"))
                .isInstanceOf(AuthenticatedUserNotFoundException.class);
        verifyNoInteractions(mockUrlRepo, mockUrlCache); // 先查帳號：沒查 code、沒動 cache
    }

    @Test
    void deactivate_shouldSaveInactiveUrlAndEvict_whenOwnerDeactivatesActiveUrl() {
        // ── Arrange ──────────────────────────────
        User owner = User.builder().id(10L).email("owner@example.com").build();
        Url active = Url.builder()
                .id(1L)
                .userId(10L)
                .shortCode("b")
                .originalUrl("https://example.com")
                .build();

        when(mockUrlRepo.findByShortCode("b")).thenReturn(Optional.of(active));
        when(mockUserService.getAuthenticatedUser("owner@example.com")).thenReturn(owner);

        // ── Act ──────────────────────────────────
        service.deactivate("b", "owner@example.com");

        // ── Assert ───────────────────────────────
        ArgumentCaptor<Url> captor = ArgumentCaptor.forClass(Url.class);
        verify(mockUrlRepo).save(captor.capture());
        assertThat(captor.getValue().isActive()).isFalse();
        verify(mockUrlCache).evict(active);
    }

    @Test
    void deactivate_shouldEvictWithoutSaving_whenAlreadyInactive() {
        // ── Arrange ──────────────────────────────
        User owner = User.builder().id(10L).email("owner@example.com").build();
        Url inactive = Url.builder()
                .id(1L)
                .userId(10L)
                .shortCode("b")
                .originalUrl("https://example.com")
                .isActive(false)
                .build();

        when(mockUrlRepo.findByShortCode("b")).thenReturn(Optional.of(inactive));
        when(mockUserService.getAuthenticatedUser("owner@example.com")).thenReturn(owner);

        // ── Act ──────────────────────────────────
        service.deactivate("b", "owner@example.com");

        // ── Assert ───────────────────────────────
        verify(mockUrlRepo, never()).save(any());
        verify(mockUrlCache).evict(inactive);
    }

    @Test
    void deactivate_shouldThrowException_whenUserIsNotOwner() {
        // ── Arrange ──────────────────────────────
        User other = User.builder().id(99L).email("other@example.com").build();
        Url active = Url.builder()
                .id(1L)
                .userId(10L)
                .shortCode("b")
                .originalUrl("https://example.com")
                .build();

        when(mockUrlRepo.findByShortCode("b")).thenReturn(Optional.of(active));
        when(mockUserService.getAuthenticatedUser("other@example.com")).thenReturn(other);

        // ── Act + Assert ──────────────────────────────────
        assertThatThrownBy(() -> service.deactivate("b", "other@example.com"))
                .isInstanceOf(UrlAccessDeniedException.class);
        verify(mockUrlRepo, never()).save(any());
        verifyNoInteractions(mockUrlCache);
    }
}
