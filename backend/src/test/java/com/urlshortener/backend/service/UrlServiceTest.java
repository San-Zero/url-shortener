package com.urlshortener.backend.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.AssertionsForClassTypes.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.urlshortener.backend.application.dto.CreateUrlRequest;
import com.urlshortener.backend.application.dto.CreateUrlResponse;
import com.urlshortener.backend.application.service.UrlService;
import com.urlshortener.backend.domain.exception.InvalidAliasException;
import com.urlshortener.backend.domain.model.Url;
import com.urlshortener.backend.domain.model.User;
import com.urlshortener.backend.domain.port.UrlRepository;
import com.urlshortener.backend.domain.port.UserRepository;
import com.urlshortener.backend.infrastructure.cache.RedisCacheService;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;

public class UrlServiceTest {

    // 共用骨架：只放「建立物件」，不要把 when(...) 搬進來
    // —— 共用 stub 會讓不同測試共享你看不見的前提
    UrlRepository mockRepo;
    UserRepository mockUserRepository;
    RedisCacheService mockRedisCacheService;
    UrlService service;

    @BeforeEach
    void setUp() {
        // 每個測試前都重新建立 → 測試之間不共享狀態
        mockRepo = mock(UrlRepository.class);
        mockUserRepository = mock(UserRepository.class);
        mockRedisCacheService = mock(RedisCacheService.class);
        service = new UrlService(mockRepo, mockUserRepository, mockRedisCacheService);
    }

    /**
     * 驗「service 交給 repository 的 Url 物件內容正確」（輸入側）。
     * 注意：這裡不斷言 response —— 那是另一個行為，見下一個測試。
     */
    @Test
    void generateShortUrl_shouldBuildUrlWithEncodedCodeAndOwner() {
        // ── Arrange ──────────────────────────────
        CreateUrlRequest request = new CreateUrlRequest("https://example.com", null, null);
        User fakeUser = User.builder().id(99L).email("test@test.com").build();

        // stub：讓 id 生成可預測 → encode(1) = "b"
        when(mockRepo.nextId()).thenReturn(1L);
        // stub：讓 email → userId 的查詢有結果
        when(mockUserRepository.findByEmail("test@test.com")).thenReturn(Optional.of(fakeUser));
        // stub：save() 必須回傳非 null，否則 service 取 result.getShortCode() 會 NPE
        //       這是「道具」，不是斷言對象
        when(mockRepo.save(any(Url.class)))
                .thenReturn(Url.builder().id(1L).shortCode("b").build());

        // ── Act ──────────────────────────────────
        service.generateShortUrl(request, "test@test.com");

        // ── Assert ───────────────────────────────
        // captor 攔截「service 親手建出來、往外送的那個物件」
        // → 這是被測程式的產出，不是我們餵進去的值
        ArgumentCaptor<Url> captor = ArgumentCaptor.forClass(Url.class);
        verify(mockRepo).save(captor.capture()); // verify(mock) 等同 times(1)，不用兩者都寫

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

        // ⚠️ 故意用「絕不可能由 service 算出來」的值
        //    如果 service 改成回傳本地的 url 而不是 save() 的結果，這個測試就會紅
        Url saved = Url.builder()
                .id(1L)
                .shortCode("SHORT_CODE_FROM_DB")
                .originalUrl("https://from-db.example.com")
                .customAlias("CUSTOM_ALIAS_FROM_DB")
                .build();

        when(mockRepo.nextId()).thenReturn(1L);
        when(mockUserRepository.findByEmail("test@test.com"))
                .thenReturn(Optional.of(
                        User.builder().id(99L).email("test@test.com").build()));
        when(mockRepo.save(any(Url.class))).thenReturn(saved);

        // ── Act ──────────────────────────────────
        CreateUrlResponse response = service.generateShortUrl(request, "test@test.com");

        // ── Assert ───────────────────────────────
        assertThat(response.getShortCode()).isEqualTo("SHORT_CODE_FROM_DB");
        assertThat(response.getOriginalUrl()).isEqualTo("https://from-db.example.com");
        assertThat(response.getCustomAlias()).isEqualTo("CUSTOM_ALIAS_FROM_DB");
    }

    /**
     * 驗保留字規則。標準答案寫死在測試裡，不去問被測物要清單
     * —— 否則 RESERVED 被清空時測試會「零 assertion 通過」。
     */
    @ParameterizedTest
    @ValueSource(strings = {"error", "actuator", "admin"})
    void generateShortUrl_shouldThrowInvalidAliasException_whenAliasReserved(String reserved) {
        // Arrange + Act + Assert 三合一：assertThatThrownBy 的 lambda 就是 Act
        CreateUrlRequest request = new CreateUrlRequest("https://example.com", reserved, null);

        assertThatThrownBy(() -> service.generateShortUrl(request, "test@test.com"))
                .isInstanceOf(InvalidAliasException.class);
        // 註：這裡不需要 stub save()，因為例外在 save() 之前就丟出來了
    }

    /**
     * 驗「產生的 shortCode 撞到保留字時會重新取 id」。
     * 這個測試的靈魂是 verify(times(2)) —— 它是唯一能殺死「刪掉 while」突變體的斷言。
     */
    @Test
    void generateShortUrl_shouldTakeNextId_whenEncodedCodeIsReserved() {
        // ── Arrange ──────────────────────────────
        CreateUrlRequest request = new CreateUrlRequest("https://example.com", null, null);

        // thenReturn(a, b) = 第一次回 a、第二次回 b（之後一直回 b）
        // encode(63223153) = "error"（保留字）→ 觸發 while
        // encode(63223154) = "erros"（安全）
        when(mockRepo.nextId()).thenReturn(63223153L, 63223154L);
        when(mockRepo.save(any(Url.class))).thenReturn(new Url()); // 道具，不是斷言對象

        // ── Act ──────────────────────────────────
        service.generateShortUrl(request, "test@test.com");

        // ── Assert ───────────────────────────────
        ArgumentCaptor<Url> captor = ArgumentCaptor.forClass(Url.class);
        verify(mockRepo).save(captor.capture());
        assertThat(captor.getValue().getShortCode()).isEqualTo("erros"); // 用的是第二個 id

        verify(mockRepo, times(2)).nextId(); // ⚠️ 靈魂：證明它真的重新取了一次
    }
}
