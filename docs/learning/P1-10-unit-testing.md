# 📚 學習筆記：單元測試設計

> **學習日期：** 2026-06-27
> **涵蓋主題：** P1-10 Base62Encoder 單元測試、UrlService 單元測試、Mock 設計、Output vs Interaction Testing
> **學習者程度：** Intermediate

---

## 目錄

1. [為什麼需要 Mock](#1-為什麼需要-mock)
2. [Mock 基礎：when().thenReturn()](#2-mock-基礎whenthenreturn)
3. [為什麼測 Controller 需要不同工具](#3-為什麼測-controller-需要不同工具)
4. [mock() vs @MockitoBean](#4-mock-vs-mockitobean)
5. [Output vs Interaction Testing](#5-output-vs-interaction-testing)
6. [主題關聯圖](#6-主題關聯圖)
7. [建議的下一步](#7-建議的下一步)

---

## 1. 為什麼需要 Mock

---

**核心概念**
單元測試只測「這一個單元」，所有外部依賴換成可控的假物件。

**運作原理**
- `Base62Encoder.encode()` 是靜態方法，無依賴，直接 `input → output` 測試
- `UrlService` 依賴 `UrlRepository`（interface）——不能 `new`，也不應該連真實 DB
- 解法：製造一個「假的 `UrlRepository`」，實作 interface 但不碰 DB

**實際應用**
```java
// 📍 Where: UrlServiceTest.java
// 🎯 Why: UrlRepository 是 interface，單元測試不能也不應依賴真實 DB
// ⚠️ What to notice: mock() 回傳一個假物件，預設什麼都不做

UrlRepository mockRepo = mock(UrlRepository.class);
UrlService service = new UrlService(mockRepo);
```

**設計權衡**

| 優點 | 缺點 |
|------|------|
| 測試速度快，不需啟動 DB | 不驗真實 SQL 行為 |
| 可控制每次呼叫的回傳值 | Mock 設定錯誤會讓測試失去意義 |
| 測試只關注被測單元的邏輯 | 過度 mock 可能掩蓋整合問題 |

**常見誤解**
- ❌ 誤解：interface 不能 `new`，所以沒辦法測
- ✅ 正解：用 `mock()` 製造假實作，繞過 interface 限制

**一句話記憶法**
> 單元測試是「用替身演員換掉所有配角，只考核主角的表演」。

---

## 2. Mock 基礎：when().thenReturn()

---

**核心概念**
`when(...).thenReturn(...)` 告訴 mock「當被這樣呼叫時，回傳這個值」——讓測試完全控制外部依賴的行為。

**運作原理**
- Mock 物件預設所有方法回傳 `null` / 空值
- `when(mock.method(arg)).thenReturn(value)` 設定指定呼叫的回傳值
- 鏈式 `.thenReturn(v1).thenReturn(v2)` 讓同一個方法第 1 次回傳 `v1`、第 2 次回傳 `v2`

**實際應用**
```java
// 📍 Where: UrlServiceTest.java
// 🎯 Why: generateShortUrl 呼叫 save 兩次，需分別控制兩次回傳
// ⚠️ What to notice: 第一次 save 回傳有 id 的，第二次回傳有 shortCode 的

when(mockRepo.save(any(Url.class)))
    .thenReturn(savedWithId)    // 第一次呼叫：DB 產生 auto-increment id
    .thenReturn(savedWithCode); // 第二次呼叫：把 shortCode 存回去
```

**`generateShortUrl` 的兩次 save 流程**
```
① save(url)           → DB 產生 auto-increment id（第一次 save）
② encode(url.getId()) → 用 id 算出 shortCode
③ url.setShortCode(shortCode)
④ save(url)           → 把 shortCode 存回去（第二次 save）
```

**常見誤解**
- ❌ 誤解：`when(mock.findByShortCode("b"))` 設好後，呼叫 `findByShortCode("xx")` 也會生效
- ✅ 正解：stub 只對完全匹配的參數生效；未設定的呼叫回傳預設值（不應依賴此行為）

**一句話記憶法**
> `when(...).thenReturn(...)` 就是「預先寫好劇本，告訴替身演員這句台詞要這樣回應」。

---

## 3. 為什麼測 Controller 需要不同工具

---

**核心概念**
Controller 的職責是 HTTP 翻譯（狀態碼、Header、路由），這些行為只有在 Spring MVC 框架運行時才存在，純 Java `new` 感知不到。

**運作原理**
- `new UrlController(urlService).createShortUrl(request)` 只能呼叫 Java 方法，無法驗 HTTP 狀態碼
- `@WebMvcTest` 只啟動 Spring 的 Web 層（不啟動 DB、不啟動完整 context）
- `MockMvc` 讓你真的送 HTTP 請求進去、驗 HTTP 回應出來

**實際應用**
```java
// 📍 Where: UrlControllerTest.java
// 🎯 Why: 驗 HTTP 狀態碼和 response body，只有 MockMvc 能做到
// ⚠️ What to notice: perform() 送請求，andExpect() 驗 HTTP 層行為

mockMvc.perform(post("/api/urls")
               .contentType(MediaType.APPLICATION_JSON)
               .content("{\"originalUrl\": \"https://example.com\"}"))
       .andExpect(status().isCreated())
       .andExpect(jsonPath("$.shortCode").value("b"));
```

**設計權衡**

| 優點 | 缺點 |
|------|------|
| 能驗真實的 HTTP 狀態碼與 Header | 比純 Java 測試啟動稍慢 |
| 驗 Bean Validation（`@Valid`）是否正確觸發 | 需要 Spring context，不是純單元測試 |

**一句話記憶法**
> 測 Controller 就是在測「翻譯品質」——必須用 HTTP 語言說話，MockMvc 就是那個翻譯機。

---

## 4. mock() vs @MockitoBean

---

**核心概念**
兩者都產生假物件，但注入方式不同：`mock()` 手動傳入 constructor，`@MockitoBean` 讓 Spring 自動注入。

**對照表**

| | `mock()` | `@MockitoBean` |
|---|---|---|
| 用在 | 純 Java 測試 | Spring context 測試 |
| 怎麼注入 | 手動傳入 constructor | Spring 自動注入 |
| 搭配 | `new UrlService(mockRepo)` | `@WebMvcTest` |
| 場景 | `UrlServiceTest` | `UrlControllerTest` |

**實際應用**
```java
// UrlServiceTest — 純 Java，手動注入
UrlRepository mockRepo = mock(UrlRepository.class);
UrlService service = new UrlService(mockRepo);

// UrlControllerTest — Spring 管理，自動注入
@WebMvcTest(UrlController.class)
class UrlControllerTest {
    @Autowired MockMvc mockMvc;
    @MockitoBean UrlService urlService; // Spring 把這個假物件注入 Controller
}
```

**一句話記憶法**
> `mock()` 是自己請替身；`@MockitoBean` 是請 Spring 統一安排替身上場。

---

## 5. Output vs Interaction Testing

---

**核心概念**
測試有兩個維度：驗「回傳了什麼」（output）和驗「呼叫了誰幾次」（interaction）。

**運作原理**
- Output testing：`assertThat(result)...` — 黑箱，只看結果
- Interaction testing：`verify(mock, times(N)).method(...)` — 白箱，看內部行為
- 兩者可以在同一個測試中並用

**實際應用**
```java
// 📍 Where: UrlServiceTest.java
// 🎯 Why: 確認 save 被呼叫兩次是業務邏輯的一部分，不只是驗回傳值
// ⚠️ What to notice: verify 放在 act 之後

CreateUrlResponse response = service.generateShortUrl(request);

assertThat(response.getShortCode()).isEqualTo("b");      // output testing
verify(mockRepo, times(2)).save(any(Url.class));         // interaction testing
```

**設計權衡**

| 優點 | 缺點 |
|------|------|
| 能驗副作用（save 幾次、有沒有呼叫） | 過度使用讓測試跟實作耦合太緊 |
| 捕捉「忘記呼叫」的 bug | 重構實作時測試容易破 |

**常見誤解**
- ❌ 誤解：只驗回傳值就夠了
- ✅ 正解：當「呼叫次數」本身是業務邏輯（如兩次 save）時，interaction testing 是必要的

**一句話記憶法**
> Output testing 問「拿到什麼」，interaction testing 問「做了什麼」——好的測試通常兩者兼顧。

---

## 6. 主題關聯圖

```
P1-06 Base62Encoder          P1-07 UrlService
     │                              │
     ▼                              ▼
Base62EncoderTest            UrlServiceTest
  純 input/output 測試          mock(UrlRepository)
  static method，無依賴          when().thenReturn()
  邊界：0, 負數, MAX_LONG         verify(times(2))
                                   findByShortCode: found / empty

                         P1-08/09 UrlController
                                   │
                                   ▼
                         UrlControllerTest
                           @WebMvcTest + MockMvc
                           @MockitoBean UrlService
                           驗 HTTP 狀態碼 / Header / JSON body

測試種類對照：
  純計算（無依賴）  → 直接 assert input/output
  有依賴的 Service  → mock() + when/thenReturn + verify
  HTTP Controller   → @WebMvcTest + MockMvc + @MockitoBean
```

---

## 7. 建議的下一步

1. **實作（P1-11）：** 用 Postman 手動測試完整的 create + redirect 流程，確認 302 Location header 正確、`shortCode` 能成功導向原始 URL
2. **閱讀：** [JUnit 5 User Guide — Parameterized Tests](https://junit.org/junit5/docs/current/user-guide/#writing-tests-parameterized-tests)（用參數化測試精簡 Base62EncoderTest 的邊界案例）
3. **思考（P2-10）：** 現在的測試全是單元測試，不碰真實 DB。如果改用 Testcontainers 起一個真實 PostgreSQL 跑 `UrlRepository`，什麼 bug 會被抓到、什麼 bug 仍然抓不到？

---

*此筆記由 Backend Tutor（Socratic Teaching Session）生成。*
