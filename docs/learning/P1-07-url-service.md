# P1-07 學習筆記：UrlService

## 核心問題

> `UrlService` 如何協調 `UrlRepository` 和 `Base62Encoder`，從一個長網址產生短代碼？

---

## 依賴注入（Dependency Injection）

### 為什麼不直接 `new` 實作類別？

```java
// ❌ 緊耦合：UrlService 綁死了 JPA 實作
public class UrlService {
    private UrlRepository repo = new JpaUrlRepositoryAdapter(); // 測試時無法替換！
}

// ✅ 依賴注入：依賴介面，由外部傳入
public class UrlService {
    private final UrlRepository repo;

    public UrlService(UrlRepository repo) {
        this.repo = repo; // 測試時可傳入 Mock
    }
}
```

| | 直接 `new` | 依賴注入 |
|--|--|--|
| 測試 | ❌ 需要真實 DB | ✅ 可注入 Mock |
| 換 DB | ❌ 要改 UrlService | ✅ 換實作類別即可 |
| 符合 SOLID | ❌ 違反 OCP、DIP | ✅ 符合 OCP、DIP |

> **一句話記憶法：** 廚師（`UrlService`）不自己買冰箱——廚房插槽（介面）讓任何品牌的冰箱插進來就能用。

---

## DTO 設計原則

### 為什麼不直接傳 `Url` domain model？

`Url.java` 包含所有內部欄位（`id`, `shortCode`, `createdAt`, `isActive`...），呼叫方根本不應該知道這些。

```
外部世界                  UrlService                    Domain
─────────                ──────────                    ──────
CreateUrlRequest  ──→    業務邏輯          ──→         Url (domain model)
(只帶輸入欄位)            (組裝、存DB)      ←──         (包含所有內部欄位)
                                │
CreateUrlResponse ←──           │ (只取需要的欄位)
(只暴露輸出欄位)
```

**`CreateUrlRequest.java`**（呼叫方輸入）
```java
@Getter
@NoArgsConstructor
@AllArgsConstructor
public class CreateUrlRequest {
    private String originalUrl;
    private String customAlias; // nullable
}
```

**`CreateUrlResponse.java`**（回傳給呼叫方）
```java
@Getter
@Builder
public class CreateUrlResponse {
    private String shortCode;
    private String originalUrl;
    private String customAlias;
}
```

---

## `generateShortUrl` 的核心流程

### 為什麼需要存兩次？

`Base62Encoder.encode(id)` 必須知道 `id`，而 `id` 是 DB auto-increment 分配的——只有第一次 `save()` 之後才知道。

```
步驟 1  建立 Url（shortCode 為 null）
           ↓
步驟 2  第一次 save() → DB 分配 id=1
           ↓
步驟 3  Base62Encoder.encode(1L) = "b"
           ↓
步驟 4  建立新 Url（帶 id=1 + shortCode="b"）← 必須帶 id！否則 JPA 會 INSERT 新記錄
           ↓
步驟 5  第二次 save() → UPDATE 那筆記錄
           ↓
步驟 6  組裝 CreateUrlResponse 回傳
```

### 實作成果

```java
// 📍 Where: application/service/UrlService.java
// 🎯 Why: 協調 Repository 和 Encoder，產生 shortCode 並持久化

public CreateUrlResponse generateShortUrl(CreateUrlRequest request) {
    Url url = Url.builder()
            .originalUrl(request.getOriginalUrl())
            .customAlias(request.getCustomAlias())
            .build();

    Url savedUrl = urlRepository.save(url);                        // 取得 id
    String shortCode = Base62Encoder.encode(savedUrl.getId());     // encode

    Url finalUrl = Url.builder()
            .id(savedUrl.getId())    // ← 關鍵：告訴 JPA 這是 UPDATE
            .shortCode(shortCode)
            .originalUrl(request.getOriginalUrl())
            .customAlias(request.getCustomAlias())
            .build();

    Url result = urlRepository.save(finalUrl);

    return CreateUrlResponse.builder()
            .shortCode(result.getShortCode())
            .originalUrl(result.getOriginalUrl())
            .customAlias(result.getCustomAlias())
            .build();
}
```

---

## 常見 Bug 對照表

| Bug | 症狀 | 根本原因 |
|-----|------|----------|
| `encode(originalUrl)` | 編譯錯誤（型別不符）| `encode()` 接收 `Long`，不是 `String` |
| `encode(savedUrl.getShortCode())` | `NullPointerException` | 第一次 save 後 shortCode 仍是 null |
| `finalUrl` 沒有帶 `id` | DB 多了一筆沒有 shortCode 的孤兒記錄 | JPA 看不到 id 就執行 INSERT |

---

## 測試設計

### Mock 策略

```java
// ✅ mock 介面，而不是實作類別
UrlRepository mockRepo = mock(UrlRepository.class);
//                            ^^^^^^^^^^^^^ 介面！

// UrlService 依賴的是 UrlRepository，不是 JpaUrlRepositoryAdapter
UrlService service = new UrlService(mockRepo);
```

### Output-based 測試（驗證回傳值）

```java
@Test
void generateShortUrl_shouldReturnShortCode() {
    // 兩次 save 回傳不同物件
    when(mockRepo.save(any(Url.class)))
            .thenReturn(savedWithId)    // 第一次：有 id=1
            .thenReturn(savedWithCode); // 第二次：有 shortCode="b"

    CreateUrlResponse response = service.generateShortUrl(request);

    assertThat(response.getShortCode()).isEqualTo("b");
    assertThat(response.getOriginalUrl()).isEqualTo("https://example.com");
}
```

### Interaction-based 測試（驗證傳給 Repository 的參數）

```java
@Test
void generateShortUrl_secondSave_shouldCarryShortCodeAndId() {
    service.generateShortUrl(request);

    ArgumentCaptor<Url> captor = ArgumentCaptor.forClass(Url.class);
    verify(mockRepo, times(2)).save(captor.capture());

    Url firstSave  = captor.getAllValues().get(0);
    Url secondSave = captor.getAllValues().get(1);

    // 第一次：shortCode 應該是 null
    assertThat(firstSave.getShortCode()).isNull();

    // 第二次：必須帶 id 和正確的 shortCode
    assertThat(secondSave.getId()).isEqualTo(1L);
    assertThat(secondSave.getShortCode()).isEqualTo("b");
}
```

### 兩種測試的差異

| 測試類型 | 驗證的是 | 可以抓到的 Bug |
|----------|----------|----------------|
| Output-based | Service 最終回傳值 | 完全沒有呼叫 save 的情況 |
| Interaction-based（ArgumentCaptor） | Service 傳給 Repository 的參數 | 忘記帶 id、用錯 shortCode ✅ |

> **一句話記憶法：** Output 測試驗證「說了什麼結果」，ArgumentCaptor 測試驗證「做了什麼動作」。

---

## 設計權衡

| 優點 | 缺點 |
|------|------|
| 依賴介面，可替換 DB 實作 | 兩次 DB 往返，效能略差 |
| DTO 保護 domain model 不被外部綁定 | 多了 Request/Response 類別要維護 |
| Mock 測試，不需啟動 Spring 或 DB | 物件重建（Builder）較繁瑣 |

---

## 下一步：P1-08 REST Controller

- `UrlController` 接收 HTTP 請求，呼叫 `UrlService`
- 關鍵問題：Controller 如何把 HTTP 狀態碼（201, 404）和業務邏輯分開？
