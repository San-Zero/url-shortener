# 📚 學習筆記：匿名建立短網址（限時、限量）

> **學習日期：** 2026-12-06 – 2026-12-10
> **涵蓋主題：** B-19 — 匿名建立的價值與風險、誰算匿名、開關關閉時的回應、開關的位置、匿名連結的期限與 alias 規則、匿名專用的限流、全站匿名上限、設定與文件（開關、追查建立者、OpenAPI、runbook）、本機驗收與部署決定（release toggle、smoke 與部署檢查的範圍）
> **學習者程度：** Intermediate

---

## 目錄
0. [Step 0：這個功能為誰而做](#step-0這個功能為誰而做)
1. [Step 1：誰算「匿名」、開關放哪](#step-1誰算匿名開關放哪)
2. [Step 2：讓匿名請求走得到 service](#step-2讓匿名請求走得到-service)
3. [Step 3：匿名連結的規則（service 層）](#step-3匿名連結的規則service-層)
4. [Step 4：匿名專用的限流（filter 層）](#step-4匿名專用的限流filter-層)
5. [Step 5：全站匿名上限](#step-5全站匿名上限)
6. [Step 6：設定與文件](#step-6設定與文件)
7. [Step 7：本機驗收與部署決定](#step-7本機驗收與部署決定)
8. [主題關聯圖](#主題關聯圖)
9. [建議的下一步](#建議的下一步)
10. [附錄：查證紀錄](#附錄查證紀錄)

---

## 名詞表

| 名詞 | 全名／中文 | 白話定義 | 出現在 |
|---|---|---|---|
| 匿名建立 | anonymous link creation | 沒有帳號、沒登入的人也能建立短網址 | Step 0 |
| Safe Browsing | Google Safe Browsing | Google 維護的危險網址黑名單；Chrome、Firefox 打開名單上的網址會整頁顯示紅色警告 | Step 0 |
| /64 | IPv6 前綴 | IPv6 位址的前 64 bits，通常是一個家庭或一台主機分到的整段位址；限流以它為一個來源（見 `P4.5-01-ipv6-rate-limit-key-and-bucket-expiry.md`） | Step 0 |
| `Authorization` header | — | 請求裡用來出示身分的 header，本專案的格式是 `Bearer <access token>` | Step 1 |
| RFC 6750 | OAuth 2.0 Bearer Token Usage | 規定 Bearer token 怎麼送、怎麼回錯誤的規範；token 無效時回 401 `invalid_token` | Step 1 |
| RFC 9110 | HTTP Semantics | 定義 HTTP 方法與狀態碼語意的規範 | Step 1 |
| 401 Unauthorized | — | 「你沒有提供有效的身分」：client 該去登入或換 token 再送 | Step 1 |
| 403 Forbidden | — | 「看懂了，但拒絕」：換身分也沒用，不要重送 | Step 1 |
| fail closed | 失效時關閉 | 設定漏掉時，功能落在「關」的那一邊（同 B-17 註冊開關） | Step 1 |
| 授權 | authorization | 決定「這個請求可不可以通過」 | Step 2 |
| `AuthorizationManager` | — | Spring Security 判斷「這個請求能不能過」的函式；`permitAll()`、`authenticated()` 是內建的，`access(…)` 自己寫一個 | Step 2 |
| SecurityContext | — | Spring Security 存放「這個請求是誰」的地方 | Step 2 |
| `AnonymousAuthenticationToken` | 匿名身分 | SecurityContext 空的時候，Spring 自動放進去的身分物件（名字 `anonymousUser`）；`isAuthenticated()` 是 `true` | Step 2 |
| `Supplier` | — | 「要用的時候才去拿值」的函式，呼叫 `.get()` 才拿到 | Step 2 |
| JSpecify | — | 標示「這個值可能是 `null`」的一套 annotation；Spring 7 用它，IDE 會據此警告 | Step 2 |
| 信任邊界 | trust boundary | 你能控制的程式碼到此為止的那條線；線外送進來的東西（含自己的前端）都不能相信，規則要在後端再檢查一次 | Step 3 |
| problem type | RFC 9457 的 `type` 欄位 | 錯誤 JSON 裡給 client 分辨錯誤種類的欄位（例 `/problems/login-required`）；是公開契約，取名後不能改（見 `P4-03-problem-details-error-contract.md`） | Step 3 |
| `WWW-Authenticate` | — | 回 401 時告訴 client「要用哪種方式認證」的 header；RFC 9110 規定 401 必須帶 | Step 3 |
| `Clock` | `java.time.Clock` | 「現在幾點」的來源；注入它，測試就能用 `Clock.fixed` 固定時間（見 `P3.5-08-sub-second-ttl-and-clock.md`） | Step 3 |
| `@MethodSource` | JUnit 參數來源 | 由一個 `static` 方法回傳每組測試參數；能放 `Duration` 這類物件、能引用常數 | Step 3 |
| ISO-8601 Duration | — | `Duration` 的文字格式：`PT2H` 是 2 小時、`P30D` 是 30 天 | Step 3 |
| `ApplicationContextRunner` | Spring Boot 測試工具 | 只載入指定的幾個設定類別跑一次綁定與驗證，不用啟動整個應用程式（見 `P3.6-03-cache-ttl-startup-validation.md`） | Step 3 |
| policy | 限流策略 | `RateLimitFilter` 裡的一條規則：比對哪些請求、容量多少、多久補一個；請求依清單順序用第一條符合的 | Step 4 |
| token bucket | 令牌桶 | 限流演算法：桶子一開始是滿的，每個請求拿走一個，每隔一段時間補回一個；一天最多＝容量＋一天補回的數量（見 `P2-07-rate-limiting.md`） | Step 4 |
| 全站上限 | site-wide quota | 所有匿名請求共用的一個計數器，分不出來源；封的是總量 | Step 5 |
| port／adapter | 六角架構的介面與實作 | port 是 domain 定義的介面（`AnonymousLinkQuota`），adapter 是 infrastructure 的實作（`InMemoryAnonymousLinkQuota`）；換儲存只換 adapter | Step 5 |
| fail open | 失效時放行 | 依賴（例如 Redis）故障時讓請求通過；和 fail closed 相反 | Step 5 |
| `AtomicLong` | — | 多個執行緒同時加 1 也不會漏算的計數器；`++count` 會漏 | Step 5 |
| `Retry-After` | — | 告訴 client 幾秒後再試的 header；給不出能兌現的秒數就不給 | Step 5 |
| Mockito 預設回傳值 | — | 沒 stub 的方法：`boolean` → `false`、數字 → 0、物件 → `null`、`Optional` → empty | Step 5 |
| value object | 值物件 | 只裝資料、用值判斷相等的物件，record 就是；測試直接 `new`，不 mock | Step 5 |
| bean | Spring bean | Spring 建立、管理、可以注入給別人的物件；只有 bean 能被注入 | Step 5 |
| singleton scope | — | bean 的預設範圍：同一個 ApplicationContext 裡只建一次，每次注入都是同一個實例 | Step 5 |
| relaxed binding | 寬鬆綁定 | Spring 把環境變數對到設定 key 的規則：`APP_ANONYMOUS_LINKS_ENABLED` 對到 `app.anonymous-links.enabled` | Step 6 |
| MDC | Mapped Diagnostic Context | 每個請求自己的一組 log 欄位（`requestId`、`userId`），同一個請求寫的每一行 log 都會自動帶上（見 `P3-04-structured-logging-and-mdc.md`） | Step 6 |
| `OutputCaptureExtension` | Spring Boot 測試工具 | 把測試期間印到 console 的東西收集起來（`CapturedOutput`），用來斷言寫了哪些 log | Step 6 |
| OpenAPI `security` | — | 文件裡「這個操作要怎麼認證」的欄位；列表中滿足任一項就行，空物件 `{}` 代表「不認證也可以」 | Step 6 |
| `OperationCustomizer` | springdoc 擴充點 | 產生每個操作的文件時呼叫一次的函式，可以直接改產生出來的 `Operation`；只影響文件，不影響真正的認證規則 | Step 6 |
| 升級觸發 | upgrade trigger | 事先寫好「發生什麼事就換做法」，現在先用簡單的版本（例：網域第一次被標記 → 換專用網域） | Step 6 |
| 重啟／重建 | restart／recreate | 重啟是同一個容器停了再跑，log 還在；重建是刪掉舊容器、建一個新的（設定或 image 變了之後的 `up`），log 跟著舊容器消失 | Step 6 |
| 502 Bad Gateway | — | nginx 回的錯誤：「我後面的服務（upstream）沒有正常回應」；app 根本沒收到請求，所以 app 的 log 裡沒有它 | Step 7 |
| upstream | 上游 | nginx 把請求轉送過去的服務，本專案是 app 的 8080 | Step 7 |
| 名稱解析 | name resolution（DNS） | 把名稱（`app`）換成 IP（`172.18.0.5`）；nginx 只在啟動時做一次 | Step 7 |
| release toggle | 發布開關 | 程式碼先上線、功能先關著，準備好再打開；應該是短命的開關 | Step 7 |
| kill switch | 緊急關閉開關 | 功能平常開著，出事時一次關掉；會一直留著 | Step 7 |
| smoke test | 冒煙測試 | 在真的 stack 上跑一遍主要流程，確認沒有明顯壞掉；本專案是 `scripts/smoke.sh`（見 `P4.5-05-executable-docs-smoke-script.md`） | Step 7 |

---

## Step 0：這個功能為誰而做

**核心概念**
匿名建立的價值和風險從同一扇門進來：這個功能就是做給陌生人用的，沒辦法只放好人進來。

**運作原理**
- 面試官：註冊是關的（B-17），今天只能點 `/hello`；匿名建立讓他一行 `curl` 就拿到自己的短網址。
- 發詐騙簡訊的人：需要一個沒被標記過的網域藏釣魚網址；匿名建立對他免費。被 Safe Browsing 標記時，常常是整個網域一起受害。
- 三種風險，只有一種是匿名才**新增**的：

  | | 今天登入的人做得到嗎？ | 結論 |
  |---|---|---|
  | 指向釣魚網站 | 做得到（系統不檢查目的地，那是 B-11） | 原本就有 |
  | 不留任何身分（email） | 做不到 | **匿名才新增** |
  | 永遠不會過期 | 做得到（`expiresAt` 不填） | 原本就有；匿名要用期限關掉 |

- 沒有身分 → 「鎖帳號、撤銷 refresh token」這招失效 → 只能限制**數量**和**時間**。

**實際應用：控制項對照表**

| 控制項 | 擋故事二的哪一段 | 哪一步 |
|---|---|---|
| 誰算「匿名」 | 不讓別的請求混進匿名的規則 | 1、2 |
| 開關（預設關） | 出事時整個功能一次關掉 | 2、6 |
| 強制期限（預設 24h） | 每條連結最多活多久 | 3 |
| 不能設 alias | 不能永久佔走好記的名字（alias 永不釋放，P4-04） | 3 |
| 每個來源的建立限流 | 一個來源一天能建幾條 | 4 |
| 全站每日上限 | 所有匿名來源加起來一天能建幾條 | 5 |

**設計權衡**

| 優點 | 缺點 |
|---|---|
| 不用帳號就能試用（作品集的展示價值） | 陌生人可以寫入；控制項限制的是量和時間，擋不住惡意本身（2026-11-09 已知情接受） |

**常見誤解**
- ❌ 誤解：匿名建立帶來「釣魚連結」這個新風險。
- ✅ 正解：釣魚連結登入的人今天就做得到；新增的是「沒有身分可以追究」。

**一句話記憶法**
> 匿名不是多了壞人能做的事，而是少了一個能鎖的帳號。

---

## Step 1：誰算「匿名」、開關放哪

**核心概念**
帶了 `Authorization` header 就是在聲明身分；聲明失敗是 401，不是匿名。

**運作原理**
- **D1 誰算匿名 → 沒帶 `Authorization` header。** 另一個定義「沒有有效身分」會讓過期 token 悄悄變成匿名：

  | 時間 | 發生什麼 | 沒帶 header 才算匿名 | 沒有有效身分就算匿名 |
  |---|---|---|---|
  | 第 0 分 | 小明登入，拿到 15 分鐘的 token | — | — |
  | 第 16 分 | 帶著過期 token 建立連結，要 30 天 | 401 → 前端用 refresh token 換新的（B-01）→ 重送 → 201，30 天，屬於小明 | 201，但期限縮成 24h、沒有擁有者 |
  | 隔天 | 小明要看統計 | 看得到 | 403，而且連結已過期 |

  付代價的是正當的登入使用者，而且他收不到任何錯誤訊息。RFC 6750 §3.1：token 過期、格式錯或無效 → 401 `invalid_token`。
- **D2 開關關時回什麼 → 401。** 判準是「他去登入後再送一次，會不會成功」：會 → 401；不會（B-17 註冊關閉）→ 403。附帶的好處：401 就是今天的行為，開關關時現有 client 感覺不到任何改變。
- **D3 開關在哪裡檢查 → 授權規則（`SecurityConfig`）。** 放在 service 第一行時，請求要先通過 `@Valid` 才到 service：

  | 開關關、沒登入、body 不合法 | 今天 | 授權規則 | service 第一行 |
  |---|---|---|---|
  | 結果 | 401 | 401 | 400 |

  只有授權規則做得到「關時和今天一模一樣」。B-17 放 service 是因為 OAuth（B-07）會是第二條建帳號的路；建立連結今天只有 `POST /api/urls` → `generateShortUrl` 一條路。

  兩個位置的差別其實是**檢查的順序**：一個請求依序經過限流 → 授權規則 → `@Valid` → service。開關放在 service，它就排在 body 驗證之後：

  | 步驟（開關關、沒登入、`ftp://x`） | 授權規則 | service 第一行 |
  |---|---|---|
  | 授權規則 | 401，結束 | 必須放行，service 才檢查得到 |
  | `@Valid` | 走不到 | 400「網址格式錯誤」，結束 |
  | service 檢查開關 | 走不到 | body 合法才走得到 → 401 |

  放 service 換到的：開關邏輯能用單元測試驗、以後第二條建立路徑自動受保護。付出的：開關關時回應會隨 body 改變（400 或 401）。只有一條路 → 換到的用不到，付出的是真的。

**實際應用**
Step 2 才寫程式。這一步定下的規則：
- 授權規則：開關開**而且**沒帶 header → 放行；有效 token → 放行；其他 → 401。
- service 不知道有開關 → 「開關關 → 401、DB 沒有新列」要靠整合測試釘住。

**設計權衡**

| 決策 | 接受的代價 |
|---|---|
| D1 沒帶 header 才算匿名 | 帶了壞 token 的人要先處理 401，不能「順便」匿名建立 |
| D2 關閉回 401 | 沒有專屬的 problem type 告訴 client「這個功能關了」（和今天一樣） |
| D3 檢查放授權規則 | service 不知道開關；以後多一條建立連結的路，要自己記得加規則 |

**常見誤解**
- ❌ 誤解：「沒有有效身分就當匿名」比較寬容、比較好用。
- ✅ 正解：寬容的代價由正當使用者默默承擔：過期 token 的請求變成沒有擁有者的 24h 連結，他不會收到任何錯誤。
- ❌ 誤解：兩個位置都做得出開關，所以放哪都可以。
- ✅ 正解：放 service 時，請求要先通過 body 驗證，開關關時會回 400 而不是今天的 401。

**一句話記憶法**
> 帶了證件卻是假的，要叫他去補證件（401），不能當成沒帶證件的路人放行。

---

## Step 2：讓匿名請求走得到 service

**核心概念**
匿名請求要走到 service，要過三關：授權規則、controller 的 `principal`、service 的查帳號。只改前面幾關，後面那關會用不同的方式擋下來（401 → 500 → 401）。

**運作原理**
- **授權規則**：沒登入的請求不是 `null` 身分，而是 `AnonymousAuthenticationToken`，它的 `isAuthenticated()` 是 `true`（「被 Spring 確認過、可以信任」，不是「登入了」）。只寫 `isAuthenticated()` 等於 `permitAll()`。

  | 步驟（沒帶 header） | 做什麼 | 結果 |
  |---|---|---|
  | `JwtAuthenticationFilter` | 沒有 token → 不設身分 | SecurityContext 空的 |
  | `AnonymousAuthenticationFilter` | 放進 `AnonymousAuthenticationToken` | 有身分，是匿名 |
  | 規則 `isAuthenticated()` | — | `true` → 放行 |

- **controller**：授權規則讀 SecurityContext，看得到匿名身分；controller 的 `Principal` 參數對匿名身分是 `null` → `principal.getName()` 丟 NPE → catch-all 500。
- **service**：`getAuthenticatedUser(null)` 查不到帳號 → `AuthenticatedUserNotFoundException` → 和 token 過期一字不差的 401（P4.6-01）。開關開著，client 卻以為自己沒登入。
- 「沒有使用者」傳 `null`：不用空字串（多一種「沒有」的寫法）、不用匿名專用 email（真的帳號 → 所有匿名連結都屬於它；假的 → 一樣查不到）。`null` 和 Spring 的 `principal`、DB 的 `user_id NULL`、`isOwnedBy(null) == false` 一致。

**實際應用**

```java
// 📍 Where: infrastructure/security/SecurityConfig.java
// 🎯 Why: POST /api/urls 需要「已登入，或（開關開而且沒帶 header）」，內建規則組不出來
// ⚠️ What to notice: 匿名身分的 isAuthenticated() 是 true，要另外排除

    // 預設 false：yaml 少了這行時 fail closed
    @Value("${app.anonymous-links.enabled:false}")
    private boolean anonymousLinksEnabled;

    auth.requestMatchers(HttpMethod.POST, "/api/auth/**").permitAll();
    auth.requestMatchers(HttpMethod.POST, "/api/urls").access((authentication, context) -> {
        Authentication a = authentication.get();
        boolean loggedIn = !(a instanceof AnonymousAuthenticationToken) && a.isAuthenticated();
        boolean anonymousAllowed = anonymousLinksEnabled
                && context.getRequest().getHeader(HttpHeaders.AUTHORIZATION) == null;
        return new AuthorizationDecision(loggedIn || anonymousAllowed);
    });
    auth.anyRequest().authenticated(); // 由上往下找第一條符合的規則 → 這條一定在最後

// 📍 Where: interfaces/rest/UrlController.java
    String email = principal == null ? null : principal.getName();
```

帶了壞 token：`JwtAuthenticationFilter` 不設身分 → 匿名身分 → `loggedIn` false；有 header → `anonymousAllowed` false → 401。

**測試**（先寫、看它紅；紅的**原因**也要對）

| 類別 | 案例 | 2b 之前 | 只加規則 | 加了 controller |
|---|---|---|---|---|
| `AnonymousLinkIntegrationTest`（開關開） | 沒帶 header → 201 | 紅 401 | 紅 500 | 紅 401（Step 3 才綠） |
| 同上 | `Bearer abc`／`Bearer `／`Basic abc` → 401（`@ValueSource`） | 綠 | 綠 | 綠 |
| 同上 | 有效 token → 201；匿名 DELETE、stats → 401 | 綠 | 綠 | 綠 |
| `SecurityRoutingIntegrationTest`（共用 context，開關關） | 沒帶 header → 401＋`WWW-Authenticate: Bearer`＋`urlRepo.count() == 0` | 綠 | 綠 | 綠 |

- `Basic abc` 走的是 `JwtAuthenticationFilter:24` 跳過 `if` 的那條路；只測 Bearer 的話，有人把匿名寫成「沒有 Bearer token」也抓不到。
- 前置步驟（先建立連結）要加 `.andExpect(status().isCreated())`：這次就抓到 `post("/api/urls/")`（結尾斜線 → 404，Spring 6 起不再忽略）——沒有斷言時連結根本沒建立，測試照樣綠。
- 一個方法放多個案例：第一個失敗就看不到第二個，報告也分不出哪個壞了 → 用 `@ParameterizedTest`。
- 測試名稱要和打的路徑一致（stats 是 `/api/urls/{code}/stats`）。

**設計權衡**

| 優點 | 缺點 |
|---|---|
| 規則集中在 `SecurityConfig`，開關關時請求在讀 body 前就被擋 | 匿名的定義要在限流（Step 4）再寫一次，兩處要一致 |
| `access(…)` 能表達任意條件 | 要自己記得排除匿名身分；內建規則不會犯這個錯 |

**常見誤解**
- ❌ 誤解：`isAuthenticated()` 是 `true` 代表使用者登入了。
- ✅ 正解：代表這個身分物件被 Spring 信任；匿名身分也是 `true`。
- ❌ 誤解：controller 的 `Principal` 會是 `anonymousUser`。
- ✅ 正解：是 `null`；SecurityContext 裡的匿名身分不會變成 `Principal`。
- ❌ 誤解：測試的前置步驟不用斷言，反正後面會檢查。
- ✅ 正解：前置步驟失敗時，後面的斷言可能為了錯的原因通過。

**一句話記憶法**
> 「被 Spring 信任」不等於「登入了」；匿名身分在 SecurityContext 裡，不在 `Principal` 裡。

---

## Step 3：匿名連結的規則（service 層）

---

**核心概念**
匿名連結和登入者的連結走同一個 `generateShortUrl`；差別只有三件事：不查帳號（`userId` 是 `null`）、期限有上限、不能設 alias。

**運作原理**
- **誰是匿名（service 的版本）**：`email == null`，在呼叫 `getAuthenticatedUser` **之前**判斷。email 有值卻查不到人，照舊是 P4.6-01 的 401。
- **期限**：存的是「送來的值」和「now + ttl」比較早的那個；沒送就用 now + ttl。只給匿名用——登入者送什麼存什麼，沒送就永不過期。

  | 匿名送來的 `expiresAt` | 存進去的 |
  |---|---|
  | 沒送 | now + ttl |
  | now + 1h | now + 1h |
  | now + 30 天 | now + ttl |
  | 剛好等於 now + ttl | 不變 |

- **`now` 只取一次**：`ZonedDateTime.now(clock)`，`createdAt` 和上限共用同一個時間點；注入 `Clock`，測試才能固定時間。
- **alias**：匿名帶 alias → `LoginRequiredException` → 401 ＋ `WWW-Authenticate: Bearer` ＋ `/problems/login-required`（D4）。檢查排在正規化之後、`RESERVED` 和「alias 是否已存在」之前。
- **設定**：`AnonymousLinkProperties`（`application/config/`，前綴 `app.anonymous-links`），`ttl` 介於 1h–24h，預設 24h（D5）。放 `infrastructure` 的話 `UrlService` 一 import 就違反 ArchUnit 的 `application_does_not_depend_on_infrastructure`。

```
POST /api/urls（已通過 Step 2 的授權規則）
   │
@Valid（alias 格式、expiresAt 是未來且不超過一年）     ── 400 validation-error
   │
email == null ? 匿名 : getAuthenticatedUser(email)     ── 帳號不在：401 about:blank
   │
alias 正規化（空白 → null）
   │
匿名且 alias != null                                    ── 401 login-required
   │
RESERVED／alias 已存在                                  ── 400／409
   │
now = ZonedDateTime.now(clock)；匿名的期限取 min(送來的, now + ttl)
   │
nextId → save → 201（回應的 expiresAt 是存進去的值）
```

**實際應用**

```java
// 📍 Where: application/service/UrlService.java
// 🎯 Why: 匿名連結一定有期限，而且不超過 ttl
// ⚠️ What to notice: 名字裡有 anonymous——只給匿名用；呼叫處要先判斷 isAnonymous
private ZonedDateTime anonymousExpiresAt(ZonedDateTime now, ZonedDateTime requested) {
    ZonedDateTime latestAllowed = now.plus(anonymousLinkProperties.ttl());
    if (requested == null || requested.isAfter(latestAllowed)) {
        return latestAllowed;
    } else {
        return requested;
    }
}
// 呼叫處：.expiresAt(isAnonymous ? anonymousExpiresAt(now, request.getExpiresAt()) : request.getExpiresAt())
```

```java
// 📍 Where: interfaces/rest/GlobalExceptionHandler.java
// 🎯 Why: 401 必須帶 WWW-Authenticate；problem(...) 只產生 body，header 由 ResponseEntity 加
@ExceptionHandler(LoginRequiredException.class)
public ResponseEntity<ProblemDetail> handleLoginRequired(LoginRequiredException ex) {
    return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
            .header(HttpHeaders.WWW_AUTHENTICATE, "Bearer")
            .body(problem(HttpStatus.UNAUTHORIZED, "login-required", "Login Required", ex.getMessage()));
}
```

**決策（學習者拍板）**

| 決策 | 選擇 | 理由 | 接受的代價 |
|---|---|---|---|
| D4 匿名帶 alias | 401 ＋ `WWW-Authenticate: Bearer` ＋ `/problems/login-required` | 登入後重送就會成功（D2 的判準）；400 會讓 client 去改 alias 格式，403 說「換身分也沒用」不是事實，忽略 alias 會讓 client 以為拿到了 | 多一個公開的 type，取名後不能改 |
| type 名稱 | `login-required`（不是 `anonymous-alias-not-allowed`） | client 要做的事只有登入一件 → 同一個 type；以後別的匿名限制可共用 | 名字較籠統，細節靠 `detail` |
| D5 `ttl` 上限 | `@DurationMin(hours = 1) @DurationMax(hours = 24)`，預設 24h | 設定只能把期限縮短；要放寬得改程式碼、走 review | 想放寬到一週要開 PR |
| alias 檢查的位置 | 正規化之後、「alias 是否已存在」之前 | 省一次查詢；回應直接指向真正的問題（沒登入），不會先被 409 引去換 alias | — |

**測試**

| 類別 | 案例 | 寫完時 | 實作後 |
|---|---|---|---|
| `UrlServiceTest` | 匿名沒送 `expiresAt` → now + TTL、`userId` null、不查帳號 | 紅（NPE） | 綠 |
| 同上 | 匿名送 now+1h／now+30d／now+TTL（`@MethodSource`） | 紅 ×3 | 綠 |
| 同上 | 匿名帶 alias → `LoginRequiredException`、`verifyNoInteractions(mockUrlRepo)` | 紅 | 綠 |
| 同上 | 登入者送 now+30d → 照存 | 綠（守既有行為） | 綠 |
| `AnonymousLinkIntegrationTest` | 匿名 201 的 `expiresAt` 不是空的 | 綠 | 綠 |
| 同上 | 匿名帶 alias → 401 ＋ header ＋ type ＋ title、資料庫沒有新的列 | 紅（500） | 綠 |
| 同上 | 登入者停用／看統計匿名連結 → 403（`isOwnedBy` fail closed） | 綠 | 綠 |
| `AnonymousLinkPropertiesTest` | `24`、`59m`、`3599s`／`25h`、`1441m`、`2d` 啟動失敗；`1h`、`12h`、`24h` 綁定正確；沒設定是 24h | 綠（record 已有範圍） | 綠 |

- **單元測試的 `TTL` 用 2h，不用預設的 24h**：service 寫死 24 小時的話，用 24h 的測試照樣綠，抓不到「沒讀設定」。
- **`new AnonymousLinkProperties(Duration.ofHours(25))` 不會丟例外**：`@DurationMax` 只在 Spring 綁定時檢查；所以範圍要另外用 `ApplicationContextRunner` 測。
- **邊界值要貼著邊界**：`1441m` 是「上限多一分鐘」；`25h`、`2d` 超過太多，抓不到差一分鐘的錯。
- **比對時間用 `toInstant()`**：比的是時間點，不受時區影響。
- **`@MethodSource` 的方法是 `static`**：JUnit 在 `setUp` 之前就呼叫它，拿不到 `clock`，所以參數放「距離 now 多久」，時間在測試裡才算。

**設計權衡**

| 優點 | 缺點 |
|---|---|
| 匿名規則全在 service 一處，單元測試就能涵蓋真值表 | service 不知道開關（D3），開關的行為只能靠整合測試守 |
| 上限寫在程式碼裡，放寬要經過 review | 運維想臨時放寬也得改程式碼 |
| 前端隱藏 alias 欄位只是體驗；後端照樣檢查 | 同一條規則前後端各寫一次 |

**常見誤解**
- ❌ 誤解：前端不顯示 alias 欄位，後端就不用檢查。
- ✅ 正解：前端在信任邊界外，`curl` 和腳本都能繞過；後端才是規則。
- ❌ 誤解：檢查要排在「alias 是否已存在」之前，是為了防止列舉 alias。
- ✅ 正解：alias 存不存在本來就公開（`GET /{alias}` 回 302 或 404）；理由是省查詢、回應指向真正的問題。B-17 的 email 才是秘密。
- ❌ 誤解：測試用和預設值一樣的設定比較「真實」。
- ✅ 正解：一樣的值分不出「讀了設定」和「剛好寫死成同一個數字」。
- ❌ 誤解：期限上限的方法寫對了，呼叫處就不會錯。
- ✅ 正解：第一版把它套給所有人，登入者的 30 天變成 2 小時；名字裡沒有 `anonymous`，套錯也讀不出來。

**一句話記憶法**
> 匿名的連結：不查人、不給名字、一定會過期；而上限只有寫在程式碼裡的那一個。

---

## Step 4：匿名專用的限流（filter 層）

---

**核心概念**
匿名的 `POST /api/urls` 用自己的 policy（每個來源 5 個、每小時補 1 個），和登入者的 `generate-short-code`（10 個、每 6 秒補 1 個）分開算。

**運作原理**
- **filter 怎麼知道是匿名**：`RateLimitFilter` 排在 JWT filter 前面（P3.5-03：亂打的請求也要先扣額度），這時還沒人看過 token。所以用 D1 的同一句話：沒帶 `Authorization` header 就是匿名。
- **兩道防線、同一個定義**：限流和授權都用「有沒有 header」判斷。帶垃圾 header 的請求會拿到寬的額度，但授權規則讓它 401，建不出連結。

  ```
  POST /api/urls + Authorization: Bearer garbage
  RateLimitFilter          has header -> generate-short-code（寬），扣 1 個
  JwtAuthenticationFilter  token 無效 -> 不設身分
  authorization rule       loggedIn? no / anonymousAllowed? no（有 header）-> 401
  ```

  只改其中一邊（例如授權改成「沒有有效 token 就算匿名」），攻擊者就同時拿到寬的額度和匿名連結。
- **順序**：policy 用 `findFirst` 選第一條符合的。`anonymous-create` 必須排在 `generate-short-code` 前面；排在後面永遠選不到，不會啟動失敗，也沒有任何錯誤訊息。
- **選 policy 不看開關**：開關關時，沒帶 header 的請求一樣先扣匿名額度，再被授權規則 401。所以 `IntegrationTestBase` 要把 `anonymous-create` 的容量也調到 50，不然共用 context 裡「沒帶 header → 401」的測試多了就會變成 429。

**實際應用**

```java
// 📍 Where: infrastructure/security/RateLimitFilter.java（建構子）
// 🎯 Why: 匿名用自己的額度
// ⚠️ What to notice: matcher 只建一次，兩條 policy 共用；匿名的排前面
RequestMatcher createUrl = PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.POST, "/api/urls");
...
new Policy(
        "anonymous-create",
        request -> createUrl.matches(request) && request.getHeader(HttpHeaders.AUTHORIZATION) == null,
        toConfiguration(rateLimitProperties.anonymousCreate())),
new Policy("generate-short-code", createUrl, toConfiguration(rateLimitProperties.generateShortCode())),
```

**決策（學習者拍板）**

| 決策 | 選擇 | 理由 | 接受的代價 |
|---|---|---|---|
| filter 怎麼分辨匿名 | A：看有沒有 `Authorization` header | 和 D1 同一個定義；不驗簽章、不碰資料庫 | 帶垃圾 header 的請求用寬的額度（但建不出連結） |
| D8 每個來源的匿名額度 | 容量 5、每小時補 1 個（一天最多 29 條） | 試用的人可以連續建 5 條；總量交給 Step 5 的全站上限 | 共用對外 IP 的人（公司、部分行動網路）共用一份額度 |

不選的：把 JWT filter 搬到限流前面（亂打的 token 不扣額度就能消耗驗簽章的 CPU）；在 service 扣（被擋前已讀完 body、跑完驗證，限流變成兩套）；容量 10＋每 10 分鐘 1 個（一天 154 條，單一來源的限制幾乎不起作用）。

**測試**

| 類別 | 案例 | 寫完時 | 實作後 |
|---|---|---|---|
| `RateLimitFilterTest`（匿名容量 3） | 沒帶 header 送 3 次通過，第 4 次 429 | 紅（200） | 綠 |
| 同上 | 匿名用完後，帶 header 的請求照樣通過 | 紅 | 綠 |
| 同上 | 帶 header 的用完（10 次）後，匿名照樣通過 | 紅 | 綠 |
| `AnonymousRateLimitIntegrationTest`（開關開、匿名容量 2） | 匿名 201、201、第 3 次 429＋`Retry-After` | 紅（201） | 綠 |
| 同上 | `Bearer garbage` 送 3 次，每次 401，資料庫沒有新的列 | 綠 | 綠 |

- **測試的匿名容量（3）要和 `generate-short-code`（10）不同**：一樣的話，policy 排錯時「第 11 次被擋」照樣發生，分不出來。
- **容量 2 的測試要另開一個類別**：同一類別的測試共用 context 和 bucket，誰先跑誰拿到 429。
- **容量只寫在一個地方**：`"rate-limit.anonymous-create.capacity=" + AnonymousRateLimitIntegrationTest.ANONYMOUS_CAPACITY`。annotation 在 class 大括號外面，要加類別名稱，常數也不能是 `private`。

**設計權衡**

| 優點 | 缺點 |
|---|---|
| 被擋的請求只讀一個 header，幾乎不花成本 | 「匿名」的定義寫在兩個地方，要靠註解和測試保持一致 |
| 匿名和登入者的額度互不影響 | 共用對外 IP 的人共用一份匿名額度 |

**常見誤解**
- ❌ 誤解：帶垃圾 header 能騙到寬的額度，所以 A 有漏洞。
- ✅ 正解：騙得到額度，但授權規則用同一個定義，建不出連結；漏洞只在兩邊定義不一致時出現。
- ❌ 誤解：policy 排錯位置會啟動失敗或報錯。
- ✅ 正解：`findFirst` 只拿第一條，後面的被安靜地忽略；只有測試抓得到。

**一句話記憶法**
> 限流和授權問的是同一個問題：「有沒有帶 header？」答案不同，縫就出現了。

---

## Step 5：全站匿名上限

---

**核心概念**
每個來源的限流封不住總量：100 個來源一天就能建 2900 條。全站上限是所有匿名請求共用的一個 bucket（20 個、每 24 小時補 100 個）；被用光是預期的失效方式：匿名建立暫停，登入者不受影響。

**運作原理**
- **為什麼每個來源的限流不夠**：一個來源一天最多 5＋24＝29 條，100 個來源就是 2900 條。全站計數器分不出誰是誰，所以封得住總量，代價是一個人就能把它用光。
- **token bucket 保證什麼**：容量 C、每 24 小時均勻補 R → 任何 24 小時內最多 C＋R 條，長期平均每天 R 條。「每日上限 N」用 C＝R＝N 時，第一天最多 2N。

  | 演算法 | 任何 24 小時最多 | 備註 |
  |---|---|---|
  | token bucket（均勻補） | C＋R | Bucket4j 的 `refillGreedy`；本專案用這個 |
  | token bucket（一次補滿） | C＋R | 補的瞬間可以一口氣用掉 |
  | 固定視窗 | 2N | 跨過午夜的前後各用 N |
  | 滑動視窗紀錄 | N（精確） | 要記每個請求的時間；Bucket4j 沒有，要自己寫 |

- **一個請求經過的地方**（全站額度已用完）：

  ```
  POST /api/urls（沒帶 Authorization）
  RateLimitFilter          anonymous-create：這個來源的額度用完 → 429 about:blank ＋ Retry-After
                           還有 → 扣 1 個（被全站額度拒絕時也不退）
  JwtAuthenticationFilter  沒有 header → 不設身分
  authorization rule       開關開且沒 header → 放行；關 → 401
  UrlController            @Valid 不合法 → 400（不扣全站額度）；principal null → email null
  UrlService               帶 alias → 401 login-required（不扣）
                           anonymousLinkQuota.tryAcquire() == false → 計數、WARN、丟例外
                           nextId()、save 都沒執行
  GlobalExceptionHandler   429 /problems/anonymous-quota-exhausted，沒有 Retry-After
  ```

  登入者：`RateLimitFilter` 用 `generate-short-code` 的 bucket；`isAnonymous && …` 在 `&&` 前短路，`tryAcquire()` 不會被呼叫。
- **扣在哪裡**：alias 檢查之後、`nextId()` 之前。更早扣，注定被拒絕的請求會白扣額度；更晚扣，額度用完時每個被拒絕的請求還是會打 DB、燒序列號。`save` 失敗不退額度（接受）。
- **為什麼要 port**：Bucket4j 的 Redis 版（`BucketProxy`）也是 `Bucket`，只換儲存的話 `UrlService` 直接拿 `Bucket` 也不用改。差別在 Redis 故障時要 fail open 還是 fail closed：沒有 port，這段邏輯會寫進 `UrlService`；有 port，它留在 adapter 裡。
- **執行緒安全**：`++count` 是「讀、加、寫」三步，兩個執行緒交錯時會少算一次 → 用 `AtomicLong`。自己寫 `if (remaining > 0) remaining--` 是先檢查再動作，兩個執行緒可能同時通過檢查，多發出一個額度 → 用 Bucket4j，它的本機 bucket 是執行緒安全的。
- **log**：每次拒絕都寫 WARN 的話，log 量由攻擊者決定 → 只在第 1 次和每第 1000 次寫（和 `ClickService` 同一個模式）。目前沒有任何東西讀 WARN（UptimeRobot、Healthchecks.io 不看 log），讀者是事後調查的人；告警要等 B-20。
- **多台機器**：bucket 在每台機器自己的記憶體裡。兩台 app → 全站上限和每個來源的限流都翻倍（240 條）。這就是 D6 的升級觸發，到 B-02 時換成 Redis adapter。

**實際應用**

```java
// 📍 Where: domain/port/AnonymousLinkQuota.java
// 🎯 Why: UrlService 只知道「能不能建」，不知道額度存在哪裡、故障時怎麼辦
public interface AnonymousLinkQuota {
    boolean tryAcquire();
}

// 📍 Where: infrastructure/quota/InMemoryAnonymousLinkQuota.java
// ⚠️ What to notice: Bucket 是 private 欄位，不是 bean；第二個 Bucket bean 會踩到地雷 T5
@Component
public class InMemoryAnonymousLinkQuota implements AnonymousLinkQuota {
    private final Bucket bucket;

    public InMemoryAnonymousLinkQuota(RateLimitProperties rateLimitProperties) {
        RateLimitProperties.AnonymousQuota limit = rateLimitProperties.anonymousQuota();
        this.bucket = Bucket.builder()
                .addLimit(l -> l.capacity(limit.capacity()).refillGreedy(limit.refillToken(), limit.refillPeriod()))
                .build();
    }

    @Override
    public boolean tryAcquire() {
        return bucket.tryConsume(1);
    }
}
```

```java
// 📍 Where: application/service/UrlService.java（generateShortUrl，alias 檢查之後）
// 🎯 Why: 用完的時候拒絕匿名，不碰 DB
// ⚠️ What to notice: isAnonymous 在 && 前面 → 登入者不會呼叫 tryAcquire()
if (isAnonymous && !anonymousLinkQuota.tryAcquire()) {
    long n = anonymousQuotaRefusedCount.incrementAndGet();
    if (n == 1 || n % 1000 == 0) {
        log.warn("Anonymous link quota exhausted, refused since startup: {}", n);
    }
    throw new AnonymousQuotaExhaustedException(
            "Anonymous link creation has reached its limit for now. Please try again later.");
}
long id = urlRepository.nextId();
```

**決策（學習者拍板）**

| 決策 | 選擇 | 理由 | 接受的代價 |
|---|---|---|---|
| D6 全站計數存哪 | 記憶體 | 一台機器夠用，不用新的依賴 | 重啟歸零；第二台機器時上限翻倍（升級觸發：B-02） |
| 怎麼接進 `UrlService` | `domain/port` 的 port ＋ `infrastructure` 的 adapter | fail open／closed 的邏輯不會跑進 `UrlService` | 多一個介面和一個類別 |
| 扣的位置 | alias 檢查之後、`nextId()` 之前 | 注定被拒絕的請求不扣；額度用完時不打 DB | `save` 失敗不退額度 |
| D7 用完回什麼 | 429 ＋ `/problems/anonymous-quota-exhausted`（title `Anonymous Quota Exhausted`） | 這是政策上限，不是過載；503 會被監控當成站掛了 | 多一個公開的 type |
| `Retry-After` | 不給 | port 只回 `boolean`，算不出能兌現的秒數；給錯的秒數比不給更糟 | client 不知道多久後再試 |
| D8 全站數字 | C＝20、R＝100／24h（任何 24 小時 ≤ 120 條） | 作品集 demo，夠面試官用；可疑連結越少越好 | 5 個來源就能用光；真的發生再處理，也是面試的談資 |
| 設定放哪 | `rate-limit.anonymous-quota`（`RateLimitProperties`） | 流量控制的參數放在一起，和 `click-recording` 同一種 | — |
| adapter 收什麼 | 整包 `RateLimitProperties`（A） | 測試守住四種寫錯法；改動最少 | 測試要 `new` 九組設定，加新設定時要跟著改 |

不選的：DB 計數（每個請求多一次寫入，被攻擊時壓力全到 DB）；`UrlService` 直接拿 `Bucket`（Redis 故障處理會寫進 service）；adapter 改收 `AnonymousQuota`＋config `@Bean`（B：讀錯設定改由參數型別擋，測試只要一行；留到 B-02 改寫 adapter 時再評估）。

**測試**

| 類別 | 案例 | 寫完時 | 實作後 |
|---|---|---|---|
| `UrlServiceTest` | 額度用完 → `AnonymousQuotaExhaustedException`、`verifyNoInteractions(mockUrlRepo)` | 紅 | 綠 |
| 同上 | 匿名帶 alias → `LoginRequiredException`、不碰額度 | 綠（守順序） | 綠 |
| 同上 | 登入者 → `verifyNoInteractions(quota)` | 綠（守短路） | 綠 |
| 同上 | 既有的匿名成功測試（4 個） | 綠 | 紅：mock 的 `tryAcquire()` 預設 `false` → 補 `thenReturn(true)` 後綠 |
| `UrlControllerTest` | 429、type、title、`header().doesNotExist(RETRY_AFTER)` | 紅（500） | 綠 |
| `InMemoryAnonymousLinkQuotaTest` | 容量 2 → `true`、`true`、`false` | 綠 | 綠；adapter 改成讀 `anonymousCreate()` → 紅在最後一行 |

- **紅燈的原因也要對**：controller 測試第一次紅在 404，是路徑打成 `/api/`；改回 `/api/urls` 才紅在預期的 500。
- **`@WebMvcTest` 關掉 filter 時沒有 principal**：傳進 service 的 email 是 `null` → stub 要用 `isNull()`。
- **adapter 測試能抓到的四種寫錯法**：

  | adapter 寫錯的地方 | 例子 | 哪一行斷言紅 |
  |---|---|---|
  | 讀錯設定 | `var limit = rateLimitProperties.anonymousCreate();` | 第 3 行（容量變 5） |
  | 欄位對調 | `capacity(limit.refillToken())` | 第 2 行（容量變 1） |
  | true／false 意思反了 | `return !bucket.tryConsume(1);` | 第 1 行 |
  | 每次呼叫都建新 bucket | 在 `tryAcquire()` 裡 `Bucket.builder()…build()` | 第 3 行（永遠放行） |

  測試值要刻意錯開：`AnonymousCreate` 容量 5 ≠ `AnonymousQuota` 容量 2、capacity 2 ≠ refillToken 1，不然寫錯了也看不出來。因為 `limit` 宣告了型別，直接換方法名會編譯失敗；讀錯設定只會在 `var`、抽出收 `Limit` 的共用方法、或整行複製時發生。
- **不 mock record**：`RateLimitProperties` 是 value object，直接 `new`（和 `RateLimitFilterTest` 一樣）。mock 它的話，讀錯設定時紅的是 Mockito 回 `null` 造成的 NPE，不是斷言。
- **守不到的**：補充速度（adapter 用系統時間，沒有地方換成可控的時鐘）、併發（Bucket4j 負責）、有沒有注入進 `UrlService`（少了 `@Component`，整合測試的 context 起不來）。

**設計權衡**

| 優點 | 缺點 |
|---|---|
| 總量有上限，可疑連結的數量有天花板 | 一個人就能把全站額度用光，匿名功能暫停 |
| 登入者完全不受影響（不扣、不查） | 被全站額度拒絕的請求，來源自己的額度照扣 |
| 換 Redis 只換 adapter | 記憶體版重啟歸零、多台機器時上限翻倍 |

**常見誤解**
- ❌ 誤解：每個來源都限流了，總量自然有上限。
- ✅ 正解：來源數量沒有上限；100 個來源就是 100 倍。
- ❌ 誤解：「每日上限 N」代表任何一天最多 N 條。
- ✅ 正解：token bucket 是任何 24 小時最多 C＋R；C＝R＝N 時第一天可達 2N。
- ❌ 誤解：全站額度用完是 503。
- ✅ 正解：這是政策上限，回 429；5xx 留給真的過載，否則監控會以為站掛了。
- ❌ 誤解：記錄每次拒絕比較完整。
- ✅ 正解：log 量會由攻擊者決定；第 1 次加每第 1000 次就夠調查用。
- ❌ 誤解：用 Mockito mock record 比較省事，所以比較好。
- ✅ 正解：record 是值物件，`new` 一個真的才能讓斷言說出後果；省的只是打字。

**一句話記憶法**
> 每個來源的限流管「一個人能拿多少」，全站上限管「大家加起來能拿多少」；後者分不出誰，所以被用光是預期中的事。

---

## Step 6：設定與文件

---

**核心概念**
匿名建立的開關、數字、追查方式都要寫在看得到的地方：預設值在 `application.yaml`（關）、正式站的值在 git（`docker-compose.prod.yaml`）、追查和緊急關閉的步驟在 runbook。寫進 runbook 的指令都要實跑過——這次實跑就抓到一個沒想到的代價：重建容器會丟掉它的 log。

**運作原理**
- **開關的四層**（和 B-17 的註冊開關同一個模式）：

  | 層 | 值 | 誰讀 |
  |---|---|---|
  | `application.yaml` | `false`（被 `ApplicationYamlTest` 釘住） | app 自己的預設：什麼都沒設時是關 |
  | `.env.example` | `true` | 本機：`cp .env.example .env` 之後就是開 |
  | `docker-compose.yaml` | `${APP_ANONYMOUS_LINKS_ENABLED:-false}` | 本機和 CI：`.env` 沒寫就是關（CI 的 smoke 自己產生 `.env`，所以維持關） |
  | `docker-compose.prod.yaml` | `"false"`，寫死 | 正式站：不管 VM 的 `.env` 寫什麼；要打開就開 PR |

- **被檢舉時怎麼找到建立者**（D12）：

  ```
  檢舉 /abc
  → app log：Anonymous link created，shortCode=abc → 這一行的 requestId（MDC 自動帶上）
  → nginx log：rid=<requestId> 那一行 → 開頭的欄位就是 client IP
  ```

  每建一條就寫一行 INFO，log 量為什麼不會由攻擊者決定：這行寫在全站 bucket 和 `save` 之後，被拒絕的請求走不到這裡 → 任何 24 小時最多 120 行。只靠每個來源的 bucket 封不住，因為來源數量沒有上限。
- **log 留多久**：

  | 發生的事 | 容器 | log |
  |---|---|---|
  | 重啟（`docker restart`、VM 重開機） | 同一個 | 留著（最多 10 MB × 3 個檔） |
  | 重建（部署、改開關、改 nginx 設定之後的 `up`） | 刪掉、建新的 | 跟著舊容器消失 |

  所以能追溯的範圍只到上一次部署。緊急關閉匿名建立本身也會重建 app，所以第一步是先把建立紀錄存成檔案。
- **緊急關閉的順序**：存檔 → `sed` 改 prod 那行 → `up -d --wait`（只重建 app）→ curl 確認 401 → 當天 PR 讓 `main` 跟上。最後一步不能省：VM 上的 compose 檔都從 `main` 複製，下次從 `main` 複製或做還原時，`main` 的 `"true"` 會悄悄把它打開。
- **OpenAPI 的「登入可有可無」**：`security` 是一個列表，滿足任一項就行。`[{}, {"bearerAuth": []}]` 的意思是「不認證也可以，帶 Bearer token 也可以」。annotation 寫不出空物件，所以用 `OperationCustomizer` 直接改產生出來的文件。它只影響 `/v3/api-docs`，真正的規則還是 `SecurityConfig` 的授權規則。

**實際應用**

```java
// 📍 Where: application/service/UrlService.java（save 成功之後、return 之前）
// 🎯 Why: 被檢舉時用 shortCode 找到 requestId，再對到 nginx log 的 IP
// ⚠️ What to notice: 只記匿名（登入者的連結有 user_id）；key 不能和 MDC 的 requestId、userId 重複
if (isAnonymous) {
    log.atInfo()
            .setMessage("Anonymous link created")
            .addKeyValue("shortCode", result.getShortCode())
            .log();
}
```

```java
// 📍 Where: infrastructure/config/OpenApiConfig.java
// ⚠️ What to notice: 用方法名比對，改名會悄悄失效 → ApiDocsIntegrationTest 釘住；沒改的 operation 也要原樣回傳
@Bean
public OperationCustomizer optionalBearerAuthForCreateShortUrl() {
    return (operation, handlerMethod) -> {
        if (handlerMethod.getMethod().getName().equals("createShortUrl")) {
            operation.setSecurity(
                    List.of(new SecurityRequirement(), new SecurityRequirement().addList(BEARER_AUTH)));
        }
        return operation;
    };
}
```

**決策（學習者拍板）**

| 決策 | 選擇 | 理由 | 接受的代價 |
|---|---|---|---|
| D12 怎麼找出建立者 | 建立時寫一行 INFO log | 同一秒內有多個建立時，光靠時間對不出來；不把可指認的資料永久存進 DB（和 P4.5-02 一致） | 只能追到上一次重建容器為止 |
| D10 正式站的開關值 | 寫死在 `docker-compose.prod.yaml` | 看 `main` 就知道線上狀態，git 歷史就是紀錄；和註冊開關一致 | 打開要走 PR；緊急關閉後要當天補 PR |
| OpenAPI | `OperationCustomizer`＋description | OpenAPI 是給機器讀的契約，`security` 寫錯，工具會照錯的版本做事 | 多一個 bean，用方法名比對（測試釘住） |
| D13 專用網域 | 記成升級觸發（網域第一次被標記） | 24 小時過期、一天 120 條、可以馬上關，被標記的機率和範圍都小 | 真的被標記時，傷害已經發生；換網域後舊連結要另外處理 |

不選的：只靠時間比對（A）、在 `urls` 存建立者的 /64（C）；開關值放 VM 的 `.env`（看 repo 不知道線上狀態）；OpenAPI 只寫 description（規格仍說必須登入）；現在就買網域。

**測試**

| 類別 | 案例 | 寫完時 | 實作後 |
|---|---|---|---|
| `ApplicationYamlTest` | `app.anonymous-links.enabled` 是 `"false"` | 紅（`"null"`） | 綠 |
| `AnonymousLinkIntegrationTest` | 匿名建立 → 剛好一行 `Anonymous link created`，INFO，`shortCode` 等於回應的、`requestId` 等於 `X-Request-ID` | 紅（0 行） | 綠 |
| 同上 | 登入者建立 → 沒有這一行 | 綠 | 綠 |
| `ApiDocsIntegrationTest` | `POST /api/urls` 的 `security` 有兩項：`{}` 和 `bearerAuth`；有 401、429 | 紅 | 綠 |
| 同上 | 「受保護的 endpoint 沿用全域規則」的例子換成 `GET /api/urls/{code}/stats` | — | 綠 |
| 同上 | `@CsvSource` 加 `/api/urls, post, 201`：多加 `@ApiResponse` 後 201 還在 | 綠 | 綠 |

- **改既有測試的例子不是為了過關**：`POST /api/urls` 的契約真的變了，它已經不是「必須登入」的例子。
- **預設關有兩道守護**：`IntegrationTestBase` 沒有打開匿名開關（T8），所以共用 context 的 `SecurityRoutingIntegrationTest` 也驗到「關 → 401」；`ApplicationYamlTest` 則不啟動 Spring，直接釘住 yaml 裡寫的值。
- **check 要用 Gradle 跑**：IntelliJ 的測試執行器不跑 spotless 和 JaCoCo，結果也不會寫進 `build/`。

**設計權衡**

| 優點 | 缺點 |
|---|---|
| 看 repo 就知道正式站的開關狀態 | 打開、關閉都要記得補 PR |
| 追查只靠 log，不在 DB 留下可指認的資料 | 部署一次就追不到之前建的連結（除非事先存檔） |
| OpenAPI 的規格和實際行為一致 | 開關關著時，文件仍說「可有可無」 |

**常見誤解**
- ❌ 誤解：容器重啟 log 就會消失。
- ✅ 正解：重啟保留 log；重建（部署、改設定後的 `up`）才會丟掉。
- ❌ 誤解：緊急關閉時在 VM 改好就結束了。
- ✅ 正解：`main` 還是 `"true"`；下次從 `main` 複製 compose 檔或還原，就會被悄悄打開。
- ❌ 誤解：每建一條就寫一行 log，攻擊者可以把 log 灌爆。
- ✅ 正解：這行在全站 bucket 和 `save` 之後，任何 24 小時最多 120 行。
- ❌ 誤解：annotation 表達不了的 OpenAPI 寫法，就只能寫在說明文字裡。
- ✅ 正解：`OperationCustomizer` 可以直接改產生出來的文件；代價是要用測試釘住比對條件。

**一句話記憶法**
> 預設關在 yaml、正式值在 git、追查靠 log——而 log 活不過容器重建，所以要關開關之前先存檔。

---

## Step 7：本機驗收與部署決定

---

**核心概念**
整合測試看不到 compose 的接線和 nginx，所以最後要在真的 stack（nginx → app）上親眼看一次開、關兩種狀態。然後決定上線的方式：程式碼先部署、開關先關著，等前端做好再打開——這叫 release toggle。

**運作原理**
- **本機驗收（7a–7c）**：

  | 步驟 | 做什麼 | 預期 | 實際 |
  |---|---|---|---|
  | 7a | `.env` 加 `APP_ANONYMOUS_LINKS_ENABLED=true`，`up -d --build --wait` | 容器裡 `printenv` 是 `true` | `true` |
  | 7b-1 | 沒帶 header 的 `POST /api/urls` | 201，`expiresAt` 約 24 小時後 | 201，`cT`，`2026-12-11T14:09:06.033348296Z` |
  | 7b-2 | `GET /cT` | 302 | `302 https://example.com/b19` |
  | 7b-3 | 帶 `Authorization: Bearer nope` | 401 | 401 |
  | 7b-4 | `docker compose logs app \| grep 'Anonymous link created'` | 一行，`shortCode` 相同，有 `requestId` | 一行 |
  | 7c | 拿掉 `.env` 那行，`up -d --wait`，再送沒帶 header 的 POST | `printenv` 是 `false`；401 和 B-19 之前一模一樣；DB 沒有新列 | 全部符合 |

  7c 拿掉那一行而不是改成 `false`：這樣測到的是「忘了設定」時的預設值（fail closed），也就是 compose 的 `:-false`。
- **插曲：重建之後 nginx 回 502**：

  ```
                    before (8h ago)        after up --build
  nginx (8h old) ─► 172.18.0.3 = app       172.18.0.3 = postgres  ← no :8080
                                           172.18.0.5 = app (new)
  ```

  nginx 只在啟動時把 `proxy_pass http://app:8080` 的 `app` 解析成 IP 一次。這次 `--build` 連 postgres 的 image 也重建了，兩個容器同時被重建，postgres 拿走了 app 原本的 IP。證據在 nginx 的 error log：`connect() failed (111: Connection refused) … upstream: "http://172.18.0.3:8080/api/urls"`。修法：`docker compose up -d --force-recreate nginx`。請求停在 nginx，app 沒看到，所以沒扣額度、也沒寫進 DB。
- **`expiresAt` 的格式**：匿名連結的期限由 service 用 UTC 的 `Clock` 算出來，所以字尾是 `Z`；回應帶到奈秒（`.033348296`），PostgreSQL 的 `timestamptz` 只存到微秒（`.033348`）。差 296 奈秒，不影響任何判斷。
- **一個匿名請求經過的順序**：

  ```
  request ─► RateLimitFilter ─► JwtAuthenticationFilter ─► authorization ─► controller
             (1) spend token     no header: skip            (2) toggle       (3) @Valid
                                                                               │
                                (4) alias check → (5) site-wide quota → (6) save + log
  ```

  限流排在授權前面，所以**開關關著時，沒帶 header 的 POST 照樣會扣 per-IP 的匿名額度**：7d 在本機跑部署檢查時，開關是關的、回 401，額度還是從 3 變成 2。這也是 `IntegrationTestBase` 要把匿名的 capacity 調到 50 的原因。

**實際應用：部署第 5 步新增的檢查**

```bash
# 📍 Where: docs/deploy.md〈Deploy a new version〉第 5 步（deploy.zh-TW.md 同一段）
# 🎯 Why: 確認正式站「實際上」是關的，不只是檔案上寫著關（和 register 那行同一個原則）
# ⚠️ What to notice: 網址固定用 deploy-check，回 201 時可以在 DB 認出這條連結
curl -s -o /dev/null -w '%{http_code}\n' -X POST https://url.sanzero.me/api/urls \
  -H 'Content-Type: application/json' -d '{"originalUrl":"https://example.com/deploy-check"}'   # 401
```

回 `201` 的處理順序：先照〈Turn off anonymous links〉第 1 步關掉（它會在重建 app 前先把建立紀錄存檔）→ 查 VM 為什麼和 `main` 不一樣 → 用匿名連結的查詢找到這條（`original_url` 是 `.../deploy-check`）並下架。

**決策（學習者拍板）**

| 決策 | 選擇 | 理由 | 接受的代價 |
|---|---|---|---|
| 正式站什麼時候打開 | B：先部署、開關關著，前端做好再打開（release toggle） | 面試官多半透過前端使用；現在打開只讓風險先累積，價值要等前端 | 這段時間沒人能用；打開時要再開一個 PR |
| `smoke.sh` 加不加匿名步驟 | A：不加；打開正式站的那個 PR 再加「201＋302」 | `smoke.sh` 測正式站實際開著的主要流程；行為已由整合測試釘住，接線今天親眼驗過；接線壞掉的方向是打不開（fail closed） | compose 接線壞了，要等打開那天才會被抓到 |
| 部署第 5 步加不加匿名檢查 | B：加一行，預期 401 | 和 register 那行同一個原則：驗證實際狀態；成本一行 | 正式站打開後這行要換掉 |
| 兩個沒帶 `WWW-Authenticate` 的 401（登入失敗、refresh 失敗） | 登記成 B-27，不在 B-19 處理 | 和匿名無關；要先決定加 header 還是改 400（OAuth 2.0 的做法），後者是破壞性變更 | 問題留著，但有任務追蹤 |

理由欄的前三列由導師補上（學習者只選了選項）。

**打開正式站那天的 PR 要改什麼**（release toggle 轉成 kill switch）：

- `docker-compose.prod.yaml`：`APP_ANONYMOUS_LINKS_ENABLED: "true"`
- `scripts/smoke.sh` 加匿名建立 201＋轉址 302；`ci.yml` 寫出的 `.env` 和還原演練的 override 各加一行 `APP_ANONYMOUS_LINKS_ENABLED`
- 部署第 5 步那行 401 換成不會寫入資料的檢查
- README ×2 寫著「closed on the live site」的地方、`docs/deploy*.md`〈Known gaps〉的「both off in production」；README 的 **Live** 那行可以改成「不用帳號也能試」

**設計權衡**

| 優點 | 缺點 |
|---|---|
| 程式碼和「打開」分開上線：部署出問題時不會同時多了陌生人的流量 | 打開那天要記得改好幾個地方（上面的清單） |
| 部署檢查驗證的是正式站的實際狀態 | 每次部署多一行；正式站打開後要換成別的檢查 |
| `smoke.sh` 只測真的開著的流程，筆電上連跑不會撞到匿名額度 | 開著的路徑在 CI 的真 stack 上沒人跑 |

**常見誤解**
- ❌ 誤解：開關關著，匿名請求就什麼都不消耗。
- ✅ 正解：限流在授權前面，被 401 擋下的請求照樣扣了 per-IP 的匿名額度。
- ❌ 誤解：nginx 回 502 就是 app 掛了。
- ✅ 正解：先看 nginx error log 裡的 upstream IP。這次 app 是 healthy 的，是 nginx 還指著舊 IP。
- ❌ 誤解：`smoke.sh` 應該把每個功能都跑一遍。
- ✅ 正解：它跑的是正式站實際開著的主要流程；開關後面的功能由整合測試負責，打開那天再加進來。

**一句話記憶法**
> 程式碼先上線，開關晚點開；開的那天，smoke、部署檢查、README 一起改。

---

## 主題關聯圖

```
              B-17 registration toggle (same fail-closed pattern)
                         │
 P4.5-01 /64 key ──► Step 4 per-client limit ──┐
 P4.5-02 site budget ──► Step 5 site quota ────┤
 P3.5-08 Clock ──► Step 3 forced expiry ───────┼──► B-19 anonymous links
 P4-04 alias never released ──► Step 3 no alias┤      │
 P4-03 problem types ──► login-required, ──────┘      │
                         anonymous-quota-exhausted    │
                                                      ▼
   next: B-04 pagination ──► frontend ──► turn on in production (release day PR)
         B-03 purge (expired anonymous rows pile up)
         B-02 Redis (quota and limits shared across instances)
         B-11 screening (upgrade trigger: first abuse report)
         B-27 401 without WWW-Authenticate (found here)
```

---

## 建議的下一步

1. **部署：** 把 B-19 合進 `main` → `image` job → 部署 PR（照 `docs/deploy.md`〈Deploy a new version〉，第 5 步會跑到新的那行 401）。
2. **實作（下一個任務）：** B-04 Dashboard pagination（前端「我的連結」頁要用）；順序見 `docs/url-shortener-analysis.md` Backlog 的 Suggested order。
3. **閱讀：** Pete Hodgson〈Feature Toggles (aka Feature Flags)〉（martinfowler.com）——release toggle、ops toggle 的分類與「開關要有壽命」；RFC 9110 §15.5.2（401 與 `WWW-Authenticate`）；RFC 6749 §5.2（B-27 會用到的 `invalid_grant`）。
4. **思考：** 正式站打開之後，部署第 5 步不能再期待 401，也不能每次建一條連結。有沒有一個請求，開關開著和關著時的回應不同，而且兩種情況都不寫入資料？（提示：看 Step 3 的規則在請求路徑上的位置。）

---

## 附錄：查證紀錄

- **版本：** Spring Boot 4.1.3、Spring Security 7.1.3、Bucket4j 8.23.0、springdoc 3.1.1、nginx 1.30.8、PostgreSQL 16。
- **導師查證：**
  - Security 7.1.3 的 `AuthorizationManager`：抽象方法是 `authorize(Supplier<? extends @Nullable Authentication>, T)`、回傳 `AuthorizationResult`（`check` 已移除），`AuthorizationDecision` 實作它，所以 lambda 寫法照舊（scratchpad 副本＋`javap`）。
  - 開課前在 scratchpad 副本重跑：只加授權規則 → 500（`principal` 是 `null`）；再讓 controller 傳 `null` → 401＋`WWW-Authenticate: Bearer`（`getAuthenticatedUser` 查不到）；`isAuthenticated()` 對匿名是 `true`。
  - Bucket4j 8.23.0：`BucketProxy extends Bucket`（`javap`），所以換成 Redis 版的 bucket 時 adapter 的型別不用變。
  - `@TestPropertySource` 引用常數要寫 `類別名.常數`、不能是 `private`（`javac` 實測）。
  - relaxed binding：`APP_ANONYMOUS_LINKS_ENABLED` 和 `APP_ANONYMOUSLINKS_ENABLED` 都綁得到 `app.anonymous-links.enabled`。
  - springdoc：`OperationCustomizer` 可以產生 `security: [{}, {"bearerAuth": []}]`（scratchpad 實測）。
  - 拋棄式 compose 專案 `b19-6f`：`up` 重建 app 之後 `Anonymous link created` 剩 0 行（nginx 的 log 還在）；`docker restart` 會保留 log。
  - 7b 之後查本機 DB：`cT` 的 `user_id` 是 NULL、`expires_at − created_at = 1 day`、時間精度到微秒。
  - 7b 的 502：nginx error log 的 upstream 是 `172.18.0.3`，當時那個 IP 是 `postgres_db`，app 在 `172.18.0.5`；postgres 的 image 在同一次 `--build` 重建了。
  - 業界對照（Step 5，web-fetch 讀官方文件）：AWS API Gateway 帳號層級上限 → 429；Anthropic 組織額度 429、全體過載 529；GitHub 403／429＋`retry-after`／`x-ratelimit-reset`。
- **學習者實測：** 每個 Step 的紅綠燈檢查點；Step 7 的 7a–7c（輸出見 Step 7 的表）；`./gradlew check` 318 個測試全綠。

---

*此筆記由 Backend Tutor（Socratic Teaching Session）生成。*
