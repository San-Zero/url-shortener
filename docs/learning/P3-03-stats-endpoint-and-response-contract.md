# 📚 學習筆記：統計 API：controller 的職責、狀態碼與 JSON 契約

> **學習日期：** 2026-10-08
> **涵蓋主題：** P3-03（`AnalyticsController`：`GET /api/urls/{code}/stats`）、認證的「讀取」與「判斷」、controller 的擺放與依賴、
> path variable 限制、狀態碼語意（302 vs 200）、`ResponseEntity` 的使用時機、回應建模（JSON 是契約、命名、欄位層級）、
> 時區值的單一來源、slice test 測接線、整合測試的分工
> **學習者程度：** Intermediate（REST controller、`@WebMvcTest` 寫過；「API 契約怎麼演進」「狀態碼對客戶端的影響」是新角度）
>
> **驗證環境：** Java 21 / Spring Boot 3.5.11 / Spring Framework 6.2.16 / Spring Security 6.5.8 / Jackson 2.19.4。
> `ZoneOffset.UTC`、`ZoneId.of("UTC")`、`LocalDate` 的 JSON 輸出由導師在 scratch 以專案 Gradle cache 裡的 Jackson jar 實測；
> `./gradlew check` 由導師在本機執行。
>
> **成果：** commits `a79ec25`、`4bcc923`；`./gradlew check` 通過：67 個測試全綠（P3-02 結束時 62）、`spotlessCheck`、
> JaCoCo 行覆蓋率 84.0%（門檻 80%）

---

## 目錄

1. [門口的分工：認證是「讀取」，不是「判斷」](#1-門口的分工認證是讀取不是判斷)
2. [controller 放哪裡：URL 結構 ≠ class 結構](#2-controller-放哪裡url-結構--class-結構)
3. [path variable 的限制要有理由才加](#3-path-variable-的限制要有理由才加)
4. [狀態碼是寫給客戶端的指令](#4-狀態碼是寫給客戶端的指令)
5. [回應建模：JSON 是一份契約](#5-回應建模json-是一份契約)
6. [時區值的單一來源](#6-時區值的單一來源)
7. [測試分層：slice test 測「接線」](#7-測試分層slice-test-測接線)
8. [實作與驗收](#8-實作與驗收)
9. [主題關聯圖](#9-主題關聯圖)
10. [建議的下一步](#10-建議的下一步)

---

## 1. 門口的分工：認證是「讀取」，不是「判斷」

---

**核心概念**

請求走到 controller 時，「你是誰」已經由 filter 判斷完了。controller 只負責把身份**讀出來**交給 service，「這是不是你的」由 service 判斷。

**運作原理**

- `JwtAuthenticationFilter` 驗證 token 的簽章和到期時間，通過就把 email 放進 `SecurityContext`（`new UsernamePasswordAuthenticationToken(email, null, ...)`）。
- `anyRequest().authenticated()`：沒有身份的請求直接回 401，**根本到不了** DispatcherServlet。
- controller 用 `principal.getName()` 讀出 email，再呼叫 `getUrlStats(code, email)`。整個方法沒有 `if` 也沒有 `try`。
- ⚠️ **filter 完全不查 DB**。它只證明「這張 token 是我們簽的，而且還沒過期」，證明不了「這個帳號現在還存在」。帳號刪除後，token 在到期前仍然有效。這個情況由 service 的 `userRepository.findByEmail(...).orElseThrow(UrlAccessDeniedException)` 處理，結果是 403。
- **domain 例外不知道 HTTP。** `UrlAccessDeniedException` 本身沒有「403」這個資訊，是 `GlobalExceptionHandler` 把它翻譯成 403。
- 完整路徑（驗收 Q1）：

```
使用者 B 帶有效 token 打 GET /api/urls/{A 的 code}/stats
 → JwtAuthenticationFilter：token 有效 → principal = B 的 email
 → authorizeHttpRequests：已認證 → 放行
 → DispatcherServlet → AnalyticsController：讀出 email，呼叫 service
 → AnalyticsService（readOnly、REPEATABLE_READ 交易）
     ① findByCodeIncludingExpired → 找到 A 的連結
     ② findByEmail(B 的 email)    → 找到 B
     ③ url.isOwnedBy(B.id)         → false → throw UrlAccessDeniedException
 → GlobalExceptionHandler → 403 {"error": "ACCESS_DENIED"}
```

**實際應用**

```java
// 📍 interfaces/rest/AnalyticsController.java
// 🎯 Why: 把 HTTP（路徑、身份）翻譯成一次方法呼叫，再把結果翻譯回 HTTP
// ⚠️ What to notice: 沒有任何判斷。身份由 filter 保證存在；授權與錯誤轉換各有負責的地方
@GetMapping("/{code}/stats")
public ResponseEntity<UrlStatsResponse> getUrlStats(@PathVariable String code, Principal principal) {
    String email = principal.getName();                                   // 讀取，不判斷
    UrlStatsResponse response = analyticsService.getUrlStats(code, email); // 授權在 service
    return ResponseEntity.status(HttpStatus.OK).body(response);           // 例外交給 GlobalExceptionHandler
}
```

**設計權衡**

| 優點 | 缺點 |
|------|------|
| controller 沒有分支，也就沒有能寫錯的判斷 | 授權規則不在入口一眼可見，要進 service 才看得到 |
| 不論從哪個入口進來，都會經過 service 的授權 | 每次請求多一次 user 查詢 |

**常見誤解**

- ❌ 誤解：controller 負責「判斷傳入請求的是不是我們的使用者」。
- ✅ 正解：controller 只**讀取**。token 是否有效由 filter 判斷；帳號是否還存在、連結是不是你的，由 service 判斷。
- ❌ 誤解：「拋出 `UrlAccessDeniedException`（403）」，也就是例外本身就是 403。
- ✅ 正解：例外屬於 domain，與 HTTP 無關；403 是 `GlobalExceptionHandler` 的翻譯結果。

**一句話記憶法**

> 門口驗票，櫃台查名單，controller 只負責把票上的名字唸出來。

---

## 2. controller 放哪裡：URL 結構 ≠ class 結構

---

**核心概念**

URL 結構描述的是**資源**，給呼叫 API 的人看；class 結構描述的是**職責與依賴**，給維護程式碼的人看。兩者不必一一對應。

**運作原理**

- Spring MVC 以**方法**為單位註冊路由。class 上的 `@RequestMapping("/api/urls")` 只是替每個方法加前綴，所以 `UrlController` 和 `AnalyticsController` 共用前綴完全沒問題。只有**同一個 HTTP method 加上同一個路徑**被註冊兩次時，才會在啟動時失敗（ambiguous mapping）。
- **建構子的依賴，就是這個 class 會因為哪些理由被修改。** 把 stats 塞進 `UrlController`，它的建構子就多了 `AnalyticsService`。之後 `UrlControllerTest` 的**每一個**測試都得宣告一個用不到的 `@MockitoBean`。忘了宣告的話 context 起不來，整個 class 全紅，連 `createShortUrl_shouldReturn201...` 都會紅。
- **mock 只需要一層。** `@MockitoBean` 由 Mockito 用 bytecode 產生子類別實例，**不會呼叫建構子**，所以 `AnalyticsService` 自己的依賴（repository、`Clock`、`UserRepository`）根本不需要存在。`@WebMvcTest` 也不掃描 `@Service`。

**實際應用**

```java
// 📍 test/.../interfaces/rest/AnalyticsControllerTest.java
// ⚠️ What to notice: controller 的建構子要什麼，就 mock 什麼，只往下一層
@WebMvcTest(AnalyticsController.class)
@AutoConfigureMockMvc(addFilters = false)
public class AnalyticsControllerTest {
    @Autowired MockMvc mockMvc;
    @MockitoBean AnalyticsService analyticsService;   // 不用管它的 repository、Clock
```

**設計權衡**

| 放進 `UrlController` | 獨立的 `AnalyticsController`（採用） |
|---|---|
| 讀者看到 `/api/urls/...` 會直覺去 `UrlController` 找 | 每個 controller 的依賴少，測試互不干擾 |
| 前綴只寫一次，改成 `/api/v1/urls` 時只改一處 | 前綴寫兩次，改版時要改兩處 |
| 檔案少 | 與 service 一一對應：`UrlService` ↔ `UrlController`、`AnalyticsService` ↔ `AnalyticsController` |

**常見誤解**

- ❌ 誤解：放在一起的話，`UrlControllerTest` 要多 mock `ClickEventRepository`、`Clock`、`UserRepository`、`AnalyticsService`。
- ✅ 正解：只需要多一個 `AnalyticsService`，因為替身演員不需要本人的經紀人。真正的代價是「每個無關的測試都被迫認識它」。

**一句話記憶法**

> 路徑是給呼叫者看的地圖，class 是給維護者看的分工表。

---

## 3. path variable 的限制要有理由才加

---

**核心概念**

`RedirectController` 在 `{shortCode}` 上加 regex，是為了不讓根路徑吃掉 `/actuator`、`/swagger-ui.html`。stats 的 `{code}` 前後被 `/api/urls/` 和 `/stats` 夾住，沒有這個風險，所以**不該照抄**。

**運作原理**

以帶有效 token 的 `GET /api/urls/a.b/stats` 為例（`.` 不在 `[a-zA-Z0-9_-]+` 裡）：

| | 發生什麼 | 回應 |
|---|---|---|
| **不加限制（採用）** | 進 controller → service 查不到 → `UrlNotFoundException` | **404** ✅ |
| **照抄限制** | 沒有任何 handler 符合 → 掉到靜態資源 handler → `NoResourceFoundException` → 被 `Exception.class` catch-all 接走 | **500** ❌ |

第二列就是 P2.5-03 驗收時學習者自己發現的 bug（`POST /api/urls/` 回 500），P4-03 才會修。

**實際應用**

```java
// 📍 RedirectController：根路徑 → 必須限制，否則吃掉其他路由
@GetMapping("/{shortCode:" + "${app.short-code.pattern}" + "}")

// 📍 AnalyticsController：已被固定字串夾住 → 不加
@GetMapping("/{code}/stats")
```

**設計權衡**

| 加限制 | 不加 |
|---|---|
| 明顯是垃圾的 code 不必查 DB | 任何字串都會查 DB（端點需要認證，濫用空間有限） |
| 在這個專案目前會讓不符合的 code 回 500 | 不符合的 code 走正常的 404 |

**常見誤解**

- ❌ 誤解：redirect 有限制，所以所有用到 code 的路徑都要有同樣的限制，才「一致」。
- ✅ 正解：限制是為了解決某個具體問題。stats 沒有那個問題，加上去只會多一條失敗路徑。

**一句話記憶法**

> 沒有理由的限制，只是多一條失敗路徑。

---

## 4. 狀態碼是寫給客戶端的指令

---

**核心概念**

狀態碼告訴客戶端**接下來該做什麼**，不是描述伺服器**做了什麼**。「我找到資料了」是伺服器的視角；從客戶端的角度看，那叫「成功，資料在 body 裡」，也就是 200。

**運作原理**

- 第一個數字就是指令的類別：

  | 類別 | 對客戶端的意思 |
  |---|---|
  | 2xx | 成功，**body 就是你要的東西** |
  | 3xx | **還沒結束**，你得再做一件事（通常是照 `Location` 去別處） |
  | 4xx | 你的請求有問題，自己修 |
  | 5xx | 伺服器的問題，晚點再試 |

- 草稿寫成 `ResponseEntity.status(HttpStatus.FOUND)`，也就是 **302**。瀏覽器的 `fetch` 收到 302 會去找 `Location`；找不到時，依 Fetch 規範會**原樣回傳**這個 response，於是 `res.status = 302`、`res.ok = false`（`ok` 只認 200–299）。前端的 `if (!res.ok) throw ...` 會把一份正確的資料當成錯誤。
- curl 或 Postman 會顯示 302 加上完整的 JSON，**看起來很正常**，這種 bug 因此能活很久。
- ⚠️ **名字會騙人**：302 在 HTTP/1.0（RFC 1945）叫 **"Moved Temporarily"**，HTTP/1.1 才改名為 "Found"。要看數字和它的語意，不要只看英文名稱。
- **`ResponseEntity` 的使用時機**：`@RestController` = `@Controller` + `@ResponseBody`。直接回傳物件或回傳 `ResponseEntity`，產生的 HTTP 回應可以完全一樣：

  | 需求 | 寫法 | 專案中的例子 |
  |---|---|---|
  | 要設 **header**，或狀態碼在**執行時才決定** | 必須用 `ResponseEntity` | `RedirectController`：302 ＋ `Location` |
  | 狀態碼固定、不是 200、不用設 header | `ResponseEntity` 或 `@ResponseStatus` | `UrlController`：201 |
  | 200，沒有特殊需求 | 直接回傳物件即可 | stats（學習者選擇用 `ResponseEntity`，與其他 controller 一致） |

**實際應用**

```java
// ❌ 草稿：302 沒有 Location，等於要客戶端「去別處拿」，卻沒說去哪裡
return ResponseEntity.status(HttpStatus.FOUND).body(response);

// ✅ 200：資料就在 body 裡
return ResponseEntity.status(HttpStatus.OK).body(response);   // 或 ResponseEntity.ok(response)
```

**設計權衡**

| 直接回傳物件 | 回傳 `ResponseEntity` |
|---|---|
| 最簡潔，等於告訴讀者「這裡沒有特別的事」 | 和其他 controller 風格一致；之後要加 header 不必改簽章 |

**常見誤解**

- ❌ 誤解：`FOUND` 就是「找到資料了」。
- ✅ 正解：302 是「資源暫時在別處，請照 `Location` 去拿」，屬於 3xx 的「還沒結束」。
- ❌ 誤解：測試寫 `status().isFound()` 而且綠燈，就代表程式是對的。
- ✅ 正解：測試證明的是「程式碼和斷言一致」。斷言要照**規格**寫，不能照程式碼抄，否則 bug 會被測試釘死。

**一句話記憶法**

> 200 說「拿去用」，302 說「去別處拿」。把資料放在 302 的 body 裡，等於把包裹交到對方手上，又叫他去別的地方領。

---

## 5. 回應建模：JSON 是一份契約

---

**核心概念**

回應的欄位名與結構是**對外的承諾**。加欄位便宜，改名昂貴，所以名字必須在第一次上線前定好。

**運作原理**

- **前端只看 JSON 會產生的誤解**（舊格式 `{"totalClicks": 42, "dailyClicks": [...]}`）：
  1. 7 天加起來是 17，總數卻是 42 → 以為後端算錯（實際上一個是全部歷史，一個只是最近 7 天）
  2. `"2026-10-08"` 是誰的 10/8？看不出時區（實際是 UTC，台北 08:00 前的點擊算在前一天）
  3. 點了一下、重新整理卻沒變 → 以為壞了（點擊是非同步寫入，best-effort，可能延遲或被丟棄）
- **三個傳達管道，代價不同**：

  | 疑問 | 管道 | 理由 |
  |---|---|---|
  | 總數與每日加總對不上 | **命名，現在就定** | 加欄位是 non-breaking（P3-01），**改名是 breaking**：客戶端讀到 `undefined`，而且不會有任何錯誤訊息。上線前改名免費，上線後要走版本遷移 |
  | 時區 | **欄位** | 前端畫圖表標籤時需要它；依 P3-02 的升級路徑（`?tz=`），它將來會**因請求而不同**。會變的事實屬於資料 |
  | best-effort 延遲 | **文件**（P3-06 Swagger） | 這是整個系統的行為特性，每個回應都一樣。做成永遠為 true 的欄位，資訊量是零 |

- ⚠️ **Java 名字就是 JSON 欄位名**（Jackson 經由 getter 產生）。在 IntelliJ 對 DTO 欄位按 Rename，**API 契約就無聲地改了**，編譯照過、service 測試照綠。controller 測試裡的 `jsonPath("$.allTimeClicks")` 是契約的守門員。
- **一個值放在它「會變動」的那一層。** 時區會隨**請求**而變，不會隨**天**而變：
  - 放進每一筆 bucket：**結構在說謊**，暗示每天可能用不同時區，而嚴謹的前端會為此寫處理邏輯；而且同一個值重複 7 次（視窗變 30 天就重複 30 次）。7 天其實是同一條 SQL、同一個 `AT TIME ZONE` 算出來的。
  - 放在最外層：看起來好像也影響 `allTimeClicks`，但不管用哪個時區切天，總數都是 42。
  - 放在 `daily` 裡（採用）：**作用範圍由結構表達**。
- **命名：把存取路徑唸出來。** `stats.daily.days[0]` 在相鄰兩層各說一次「天」。外層描述「這一組是什麼」，內層描述「元素的角色」。選 `buckets` 的理由：專案本來就這樣稱呼（`CLAUDE.md`：*"days bucketed in UTC"*），Elasticsearch 的 `date_histogram` 回傳的也叫 `buckets`；將來加 `hourly` 可以沿用同樣的形狀，前端的圖表元件可以共用。**不要取成 `last7Days`**：視窗長度一旦寫進名字，哪天支援 `?days=30`，名字就會說謊。
- **`long` 而不是 `Long`**：補零之後這個值不可能是 null，用基本型別就是在型別上寫明「永遠有值」。用 `Long` 則是告訴前端「可能是 null」。

**實際應用**

```json
{
  "allTimeClicks": 42,
  "daily": {
    "timezone": "UTC",
    "buckets": [
      { "date": "2026-10-02", "clicks": 0 },
      { "date": "2026-10-03", "clicks": 5 }
    ]
  }
}
```

```java
// 📍 application/dto/UrlStatsResponse.java（Lombok class；學習者選擇不改成 record）
// 🎯 Why: 對外 JSON 契約。欄位名 = JSON key，改名就是改 API
@Getter @AllArgsConstructor
public class UrlStatsResponse {
    private long allTimeClicks;      // 全部歷史，與時區無關 → 放最外層
    private Daily daily;

    @Getter @AllArgsConstructor
    public static class Daily {
        private String timezone;     // 只影響每日資料 → 跟 buckets 放同一層
        private List<Bucket> buckets;
    }

    @Getter @AllArgsConstructor
    public static class Bucket {
        private LocalDate date;      // Boot 預設輸出 "2026-10-02"
        private long clicks;         // 補零後不可能 null
    }
}
```

**設計權衡**

| A 攤平（`timezone` 在最外層） | B 包成一組（採用） |
|---|---|
| 前端少寫一層 `.daily` | 多一層巢狀、多一個 nested class |
| 讀者可能以為時區也影響 `allTimeClicks` | 作用範圍由結構表達，不需要文件說明 |
| 加「每小時分布」時，時區放哪？名字開始互相打架 | 再加一組 `"hourly": {"timezone", "buckets"}`，各自獨立 |

**常見誤解**

- ❌ 誤解：`timezone` 放進每一筆 bucket，「表示那一天是用哪個時區計算的」。
- ✅ 正解：整個序列只有一個時區。放進每一筆，等於用結構暗示一件不可能發生的事。
- ❌ 誤解：名字之後再改就好。
- ✅ 正解：上線後改名是 breaking change，而且客戶端是安靜地壞掉。

**一句話記憶法**

> 加欄位是追加條款，改名是撕毀合約。

---

## 6. 時區值的單一來源

---

**核心概念**

同一個事實寫在兩個地方，只有兩條路：合併成**一個來源**，或者用**測試把兩邊都釘住**。

**運作原理**

- **`"Z"` 陷阱**（導師以專案的 Jackson 2.19.4 實測）：

  ```
  ZoneOffset.UTC        → JSON "Z"     ← P3-02 的 service 原本用的就是它
  ZoneId.of("UTC")      → JSON "UTC"
  LocalDate 2026-10-02  → JSON "2026-10-02"（Boot 預設關閉 WRITE_DATES_AS_TIMESTAMPS）
  ```

  `ZoneOffset` 是 `ZoneId` 的子類別，所以換錯了編譯照樣會過。
- **Java 端**：`TIMEZONE = ZoneId.of("UTC")` 同時用來算日期（`LocalDate.ofInstant`、`atStartOfDay`）和填標籤（`.getId()`），不會出現「用 A 算、卻標示成 B」。
- **SQL 端**的 `AT TIME ZONE 'UTC'` 是第二個來源。兩種做法：

  | | A：時區當 SQL 參數（`AT TIME ZONE :zone`） | B：兩個來源 ＋ 各自用測試釘住（採用） |
  |---|---|---|
  | 保護 | 結構上不可能不一致 | 擋得住「**不小心**改到一邊」；擋不住「**刻意**改一邊、連那邊的測試一起改、卻忘了另一邊」 |
  | 代價 | 要改 port 簽章：domain port、adapter、Spring Data、整合測試 | 加兩段互相指向的註解 |
  | 時機 | **做 `?tz=` 時升級**：那時本來就非改不可。⚠️ 值來自使用者輸入時，P3-02 的正負號陷阱（`'+08:00'` 被當成 UTC−8）會變成真的風險 → 只收 region ID | P3-03 現在 |

- B 的兩根釘子：`ClickEventRepositoryIntegrationTest` 強制 session 時區為 `Asia/Taipei`，再斷言結果按 UTC 切天（釘住 SQL）；`AnalyticsServiceTest` 斷言 `timezone` 為 `"UTC"`，加上既有的日期斷言（釘住 Java）。

**實際應用**

```java
// 📍 application/service/AnalyticsService.java
// ⚠️ 必須與 SpringDataClickEventRepository 的 SQL「AT TIME ZONE 'UTC'」一致（兩處註解互相指向）
private static final ZoneId TIMEZONE = ZoneId.of("UTC");   // 不用 ZoneOffset.UTC：getId() 是 "Z"

LocalDate today = LocalDate.ofInstant(clock.instant(), TIMEZONE);
Instant from = firstDay.atStartOfDay(TIMEZONE).toInstant();
return new UrlStatsResponse(total, new Daily(TIMEZONE.getId(), buckets));
```

```java
// 📍 test/.../service/AnalyticsServiceTest.java：常數換成 ZoneOffset.UTC 時，只有這一行會紅
assertThat(result.getDaily().getTimezone()).isEqualTo("UTC");
```

**設計權衡**

見上方 A／B 表。原則：**防止不一致的手段可以是結構，也可以是測試。** 結構比較強，代價也比較高；當需求本來就會逼你改結構時，再升級。

**常見誤解**

- ❌ 誤解：寫一個測試確認結果是 UTC，就等於把來源變成一個。
- ✅ 正解：測試是**守住兩個來源一致**，不是把它們合而為一。兩者都在防止不一致，但保護範圍不同（見 B 的「擋不住」）。

**一句話記憶法**

> 沒有任何東西在守的規則，只是註解。能守住它的，可以是結構，也可以是測試。

---

## 7. 測試分層：slice test 測「接線」

---

**核心概念**

controller 沒有自己的邏輯，所以它的測試保護的是它和周邊零件的**接線**：路由、參數、JSON 契約、例外轉換。

**運作原理**

| `AnalyticsControllerTest` 保護什麼 | 會壞的情境 | 誰會紅 |
|---|---|---|
| **路由**：`GET /api/urls/{code}/stats` 接得到 | 路徑打錯、HTTP method 寫錯 | 全部 |
| **參數**：code 與 email 原樣、不交換地交給 service | 參數順序寫反 | 200（確切值 stub → mock 回 null → body 空 → `jsonPath` 紅） |
| **JSON 契約**：欄位名、巢狀、日期格式 | Rename `allTimeClicks`；自己 `new ObjectMapper()` 讓日期變成 `[2026,10,2]` | 200 |
| **例外轉換**：handler 把例外轉成 403／404 | handler 被刪、import 選錯類別 | 403、404 |

| **不**在這層測 | 交給誰 |
|---|---|
| 擁有權、UTC 切天、補零 | `AnalyticsServiceTest` |
| 401 | 整合測試（這裡 `addFilters = false` 把 security 關掉了） |
| 「沒有 principal 時回 500」 | 不測：正式環境由 security chain 保證 principal 存在，為不可能的狀態寫測試沒有意義 |

- **確切值 stub 取代 `verify`**：controller 傳錯參數時，mock 回 null，200 那個測試的 `jsonPath` 全紅，所以不需要另外 `verify` 參數。
- **只放 2 個 bucket**：「一定是 7 天」是 service 的規則，controller 只負責原樣轉成 JSON。
- **測試名描述這個測試自己設定的條件。** 403 測試只設定了「service 丟出 `UrlAccessDeniedException`」，所以名字是 `..._whenAccessDenied`，不是 `..._whenUserIsNotOwnerOrRequesterEmailDoesNotExist`；兩種原因由 `AnalyticsServiceTest` 分別測過。
- **整合測試的三個角色**（`SecurityRoutingIntegrationTest`）：

  | 測試 | 證明什麼 | **沒有**證明什麼 |
  |---|---|---|
  | `getApiUrls_shouldReturn401_whenNoJwt`（`/api/urls/anything`） | 整個 `/api/urls/**` 前綴預設受保護，**包括還沒寫出來的端點**（P4 的 `GET /api/urls`、B-04 分頁） | 任何特定端點存在 |
  | `getUrlStats_shouldReturn401_whenNoJwt`（4a） | security 規則涵蓋 stats 這條路徑；有人替它加一條 permitAll 時 → principal 為 null → NPE → 500 → 紅 | **端點存在**：SecurityFilterChain 跑在 DispatcherServlet 之前，路徑打成 `/{code}/stat` 這裡照樣綠 |
  | `getUrlStats_shouldReturn200WithStats`（4b） | 整條路接得起來；**唯一**能證明「JWT filter 放進的 principal name，就是 service 拿去查 user 的 email」 | — |

  假設 JWT 的 subject 被改成 user id，單元測試和 slice test 全綠（principal 是捏造的、repository 是 mock 的），只有 4b 會變成 403。
- ⚠️ **限流**：同一個 Spring context 共用一個 `RateLimitFilter`；MockMvc 的 IP 固定是 `127.0.0.1`，容量 10。整合測試裡打 `POST /api/urls` 的次數要節制，否則會隨機出現 429。

**實際應用**

```java
// 📍 test/.../interfaces/rest/AnalyticsControllerTest.java
when(analyticsService.getUrlStats("b", "owner@example.com"))     // 確切值，不用 any()
        .thenReturn(new UrlStatsResponse(42L, new Daily("UTC", List.of(
                new Bucket(LocalDate.parse("2026-10-02"), 0L),
                new Bucket(LocalDate.parse("2026-10-03"), 5L)))));

mockMvc.perform(get("/api/urls/b/stats").principal(() -> "owner@example.com"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.allTimeClicks").value(42))                   // 釘住欄位名
        .andExpect(jsonPath("$.daily.timezone").value("UTC"))               // 釘住層級
        .andExpect(jsonPath("$.daily.buckets[0].date").value("2026-10-02")); // 釘住「字串」格式
```

**設計權衡**

| slice test（`@WebMvcTest`） | 整合測試（`@SpringBootTest` ＋ Testcontainers） |
|---|---|
| 快、失敗時好定位 | 慢，但驗證真正的接縫（JWT → principal → service → DB） |
| principal、service 都是捏造的 | 共用狀態（DB、限流桶），測試要自己清理、要節制 |

**常見誤解**

- ❌ 誤解：已經有 4a，打 `/api/urls/anything` 的舊測試可以刪了。
- ✅ 正解：舊測試守整個前綴，包括未來的端點；4a 守 stats 這一條。兩者互補。
- ❌ 誤解：slice test 全綠，就代表端點能用。
- ✅ 正解：slice test 的 principal 是捏造的。「真正的 principal name 是不是 service 要的 email」只有 4b 會證明。

**一句話記憶法**

> 單元測試證明零件是對的，slice test 證明零件接上了，整合測試證明整台機器會動。

---

## 8. 實作與驗收

| commit | 內容 |
|---|---|
| `a79ec25` refactor(analytics) | `UrlStatsResponse` 重塑（`allTimeClicks`、`daily.timezone`、`daily.buckets`、`long clicks`）；`AnalyticsService` 的 `TIMEZONE = ZoneId.of("UTC")`；`AnalyticsServiceTest` 更新並新增 timezone 斷言；`AnalyticsService` 與 `SpringDataClickEventRepository` 兩處互相指向的註解 |
| `4bcc923` feat(analytics) | `AnalyticsController`；`AnalyticsControllerTest`（200／403／404）；`SecurityRoutingIntegrationTest` 新增 4a（401）、4b（200 全路徑），並刪掉舊 Javadoc 裡過時的那句 |

- `./gradlew check` 通過：67 個測試全綠、`spotlessCheck`、JaCoCo 行覆蓋率 84.0%（分支 68.1%）。`AnalyticsController` 沒有任何一行漏測。
- 兩個 commit 各自可以編譯：第一個改既有的契約，第二個新增端點。
- 註解：學習者要求導師在 `AnalyticsService`、`SpringDataClickEventRepository`、`AnalyticsServiceTest`、`AnalyticsControllerTest`、`SecurityRoutingIntegrationTest` 加註解（只加註解，以 `spotlessCheck` 和測試驗證）。
- 建議的紅燈實驗（`ZoneOffset.UTC` → `"Z"`、DTO 改名、參數傳反、路徑打錯）：**學習者未回報是否執行**。

**課中答錯並已修正的點（quiz-me 素材）**

- 暖身 Q1（時區，**P3-02 最弱的一塊，再次出錯**）：答「顯示的日期會差一天」。實際是視窗起點差 **8 小時**；漏了機制：`LocalDate` 會被換成 **session 時區**的午夜，而 session 時區由 client（PgJDBC → JVM 預設時區）決定。
- 暖身 Q2：「controller 負責判斷請求者是不是我們的使用者」。controller 只讀取；filter 不查 DB。
- 主題 1：以為放進 `UrlController` 要多 mock 四個 bean（mock 不呼叫建構子，只需一個）；「放在一起」的理由沒有回答。
- controller 草稿：`HttpStatus.FOUND`（302）回傳資料；沒用到的 import，其中有 `infrastructure.persistence.ClickEventEntity`（interfaces 層出現 JPA entity）。
- 回應建模：`timezone` 放進每一筆 bucket（層級錯誤）。
- 實作：`Long` → `long` 第一次沒改；測試註解的類別名只改了一半（`new Daily(...)`）；403 測試名描述的是上游原因。
- 「如何讓來源只剩一個」：不確定怎麼做，改寫了一個測試（見 §6 常見誤解）。
- 4a 證明什麼（路徑打錯仍綠）沒有作答，由導師寫的註解揭曉；舊 401 測試的 Javadoc 只刪掉過時的句子，沒有補上「它守什麼」（驗收 ② 口頭答對）。
- git／IDE：**`AM` 第 N 次**：IntelliJ 在建立檔案的當下自動 `git add`，所以 index 裡的 `AnalyticsController` 是空殼，`AanlyticsControllerTest`（檔名錯字）也是空殼；直接 commit 會 commit 一個空的 class。IntelliJ 把 Javadoc 段落合併成一行，造成兩次雜訊 diff（spotless 不格式化 Javadoc）。
- 收尾驗收：① 只講了「改了什麼」，沒講巢狀層級、`ZoneId` 常數、拆 commit 的「為什麼」；Q1 完整路徑漏了 filter 與 `GlobalExceptionHandler`，並說成「`UrlAccessDeniedException`(403)」；Q2 漏了「為什麼不一樣」（過期是 redirect 的規則，不是統計的規則：活動結束後正是擁有者最需要看成效的時候）。補充：過期之後的日子都會是 0，因為 410 的請求在記錄點擊之前就丟出例外（`RedirectControllerTest` 的 `verifyNoInteractions(clickService)` 釘住這點）。
- 導師查證（4a 的註解）：替 stats 加 permitAll 後，沒帶 token 的請求身上是 `AnonymousAuthenticationToken`；
  `SecurityContextHolderAwareRequestWrapper.getUserPrincipal()` 只在 `trustResolver.isAuthenticated(auth)` 時回傳它
  （spring-security-web 6.5.8，`:94-97, 126-132`），匿名時回 **null** → `principal.getName()` NPE → catch-all 500。

**亮點**

- 對 `.daily.days` 主動說「總覺得有點奇怪」，抓到了命名問題。
- 正確推出 stats 不需要 path variable 的 regex（P2.5-01 的知識有留住）。
- 正確判斷 `ResponseEntity` 與直接回傳「沒有差別」，以及它存在的理由。
- 主動補上 timezone 斷言，正好能抓到 `"Z"` 陷阱。
- commit 拆分正確（3 個檔案，沒混進 docs）；checkbox 由學習者自己勾選。

---

## 9. 主題關聯圖

```
  P2.5-01 路由／security 邊界 ──► /api/urls/** 預設 authenticated
            │                               │
            ▼                               ▼
  §3 regex 只給根路徑            §7 前綴 401 測試守「未來的端點」
                                            │
  P3-02 AnalyticsService ──────────────────┐│
  （授權、UTC 切天、補零）                   ││
            │                               ▼▼
            │          §1 filter 驗票 → controller 讀名字 → service 授權 → handler 翻譯
            │                               │
            ▼                               ▼
  §6 TIMEZONE = ZoneId.of("UTC")    §2 AnalyticsController（一個依賴）
     SQL 'UTC'（測試＋註解守住）          │
            │                               ▼
            └────────► §5 JSON 契約 ◄── §4 200，不是 302
                       allTimeClicks ／ daily{timezone, buckets[]}
                                            │
                                            ▼
                       §7 slice test 釘契約；4a／4b／前綴測試各守一層
                                            │
        ┌───────────────────────┬───────────┴──────────────┬─────────────────────┐
        ▼                       ▼                          ▼                     ▼
  P3-04 MDC userId        P3-06 Swagger              `?tz=`（P3-02 選項 C）   P4 dashboard
  （principal 在 filter   （best-effort、UTC 寫進    （§6 升級成 A：          （前綴測試已先守好；
   之後才可用）             文件：§5 第三管道）        時區當 SQL 參數）        重用 isOwnedBy）
```

---

## 10. 建議的下一步

### 1. 收尾

1. 文件 commit：本筆記、`PROJECT-NOTES.md`、`CLAUDE.md`、`docs/url-shortener-analysis.md`（P3-03 已勾），例如
   `docs(learning): add P3-03 note, record stats API contract decisions`。
2. push `dev`；`dev → main` 的 PR 照慣例用 **merge commit**。
3. IntelliJ：考慮關掉 **Settings → Editor → Code Style → Java → JavaDoc →「Enable JavaDoc formatting」**，避免再出現 Javadoc 合併的雜訊 diff；也留意「新增檔案自動加入 Git」會把空殼放進 index。

### 2. 實作（下一個 P-task）

**P3-04**：結構化 JSON 日誌（Logback ＋ MDC：`requestId`、`userId`）。開工前想好：
- `userId` 要從哪裡來？這堂課的 §1：身份要等 `JwtAuthenticationFilter` 跑完才存在。放 MDC 的 filter 要排在它**之前**還是**之後**？
- `userId` 要放 email 還是數字 id？（PII：PROJECT-NOTES 已經記過 `org.hibernate.orm.jdbc.bind: TRACE` 會印出 email）
- `@Async` 的 `ClickService.record` 在另一條執行緒，MDC 是 ThreadLocal，會跟著過去嗎？

### 3. 待決定（未登記為任務）

| 項目 | 說明 |
|---|---|
| 過期連結的點擊嘗試 | 目前 410 不記錄點擊。擁有者可能想知道「過期後還有多少人點」，以決定要不要延長 |
| `?tz=` | 升級時把 SQL 的時區改成參數（§6 的 A）；只收 region ID |
| 沿用 P3-02 的待辦 | `MockitoExtension`（strict stubs）、`findByShortCode` → `resolveForRedirect` ＋ `RedirectTarget`、其餘 `now()` 改用 `Clock`、`generateShortUrl` 的 `orElse(null)` |

### 4. 閱讀

- RFC 9110 *HTTP Semantics* §15（Status Codes），特別是 200 與 302 的定義；對照 RFC 1945 的 "302 Moved Temporarily"
- WHATWG Fetch Standard：*HTTP-redirect fetch*（沒有 `Location` 時為什麼原樣回傳）、`Response.ok`
- Zalando RESTful API Guidelines：*Compatibility*（哪些改動算 breaking，以及為什麼加欄位相對安全）
- Spring Boot Reference：*Testing → Auto-configured Spring MVC Tests*（`@WebMvcTest` 載入哪些 bean）

### 5. 思考

> 這堂課說「加欄位是 non-breaking」。但如果前端用的是**嚴格**的 schema 驗證（例如 TypeScript 產生的型別加上
> runtime 驗證，遇到未知欄位就拒收），加欄位還安全嗎？P3-01 的 cache 為什麼可以放心加欄位？
> 這兩個情境的差別，跟「誰控制讀取端」有什麼關係？

---

*此筆記由 Backend Tutor（Socratic Teaching Session）生成。*
