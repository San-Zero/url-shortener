# 📚 學習筆記：讓前端跨來源呼叫 API（CORS）

> **學習日期：** 2026-12-12 – 2026-12-13
> **涵蓋主題：** P5-01：誰回答預檢、回應的 CORS header、allow-list 的來源與啟動時檢查、拒絕時的 403、在 `SecurityConfig` 接線、整合測試與經 nginx 的驗證
> **學習者程度：** Intermediate（瀏覽器端的行為是第一次接觸）
> **commit：** `e3fc83a` feat(security)、`e624ac1` chore(compose)、`a5f2bc7` docs

---

## 目錄
1. [預檢要在哪裡被回答](#1-預檢要在哪裡被回答)
2. [回應要帶哪些 header](#2-回應要帶哪些-header)
3. [allow-list 從哪裡來（Step 1）](#3-allow-list-從哪裡來step-1)
4. [來源不在名單時的 403](#4-來源不在名單時的-403)
5. [在 `SecurityConfig` 接上 CORS（Step 2）](#5-在-securityconfig-接上-corsstep-2)
6. [測試與實際驗證（Step 3–5）](#6-測試與實際驗證step-35)
7. [主題關聯圖](#7-主題關聯圖)
8. [建議的下一步](#8-建議的下一步)

---

## 名詞表

| 名詞 | 全名／中文 | 白話定義 | 出現在 |
|------|-----------|---------|--------|
| CORS | Cross-Origin Resource Sharing，跨來源資源共用 | 後端用回應 header 告訴瀏覽器「哪些來源的網頁可以讀我的回應」；檢查的是瀏覽器 | §1 |
| preflight | 預檢請求 | 真正的請求之前，瀏覽器先送 `OPTIONS` 問「可以用這個方法、帶這些 header 過來嗎」；不帶 `Authorization`、不帶 cookie | §1 |
| filter chain | 過濾器鏈 | 請求到 controller 之前依序經過的 filter；每個都能放行，或直接回應、讓請求停在這裡 | §1 |
| `DispatcherServlet` | — | Spring MVC 的總入口；通過全部 filter 之後才到它，它再分派給 controller | §1 |
| `CorsFilter` | — | Spring 的 filter：預檢由它直接回答（不往下傳）；來源、方法或 header 不在名單 → 403 | §1 |
| `CorsConfigurationSource` | — | 告訴 `CorsFilter`「哪些路徑套哪份 CORS 設定」的 bean | §1 |
| credentials（CORS） | 憑證 | 瀏覽器自動帶的東西：cookie、TLS 用戶端憑證、瀏覽器管理的 HTTP 驗證；JS 自己放的 `Authorization` **不算** | §2 |
| `allowedOriginPatterns` | — | 允許萬用字元的來源寫法；比對成功時把請求的 `Origin` 原樣寫回，所以能配 credentials——也因此危險 | §2 |
| 容器元素約束 | container element constraint | 寫在泛型參數上的驗證，例如 `List<@Pattern(...) String>`：檢查清單裡的每一個元素 | §3 |
| `UrlBasedCorsConfigurationSource` | — | 把路徑樣式（如 `/api/**`）對應到一份 `CorsConfiguration` | §5 |
| regression test | 回歸測試 | 現在就是綠的、專門防止已經正確的行為在以後的修改中被弄壞的測試 | §6 |
| fail closed | 失敗時關閉 | 設定缺漏時預設成最保守的狀態（這裡：沒有任何跨來源） | §3 |

---

## 1. 預檢要在哪裡被回答

**核心概念**
預檢不帶憑證，所以必須在驗證之前回答；在 Spring Security 裡，就是讓 `CorsFilter` 排在 security chain 前段。

**運作原理**
- 現況（scratchpad 實測）：`OPTIONS /api/urls` → `AuthorizationFilter` 判定匿名 → 401，沒有任何 `Access-Control-*`，瀏覽器不送真正的請求。
- 只加 `@CrossOrigin` 沒用（實測仍 401）：它由 `DispatcherServlet` 處理，請求在 filter chain 就被擋了。
- `CorsFilter` 在 `HeaderWriterFilter` 之後、`RateLimitFilter`／JWT／授權之前；它先把 header 寫進回應，後面的 filter 產生 401、429 時不會清掉——所以前端讀得到這些錯誤。

**實際應用**

```
OPTIONS /api/urls   (no Authorization, no cookie)
   │
RequestIdFilter          sets X-Request-ID
   │ ── Spring Security filter chain ──
CorsFilter               (after P5-01) answers the preflight here, stops
RateLimitFilter          policies match POST/GET only -> pass
JwtAuthenticationFilter  no Authorization header -> nothing set
AuthorizationFilter      (today) anyRequest().authenticated() -> 401
   ▼ (never reached by a preflight)
DispatcherServlet ──► UrlController   <- @CrossOrigin would live here
```

**設計權衡**

| 做法 | 代價 |
|------|------|
| **1 `http.cors(...)`＋`CorsConfigurationSource`（選這個）** | 多一個 bean，和 `SecurityConfig` 綁在一起 |
| 2 `OPTIONS /**` `permitAll`＋MVC `@CrossOrigin` | MVC 的 CORS 在 filter 之後 → filter 層的 401／429 沒有 CORS header，前端只看到網路錯誤 |
| 3 nginx 回答 | `./gradlew check` 測不到；`bootRun` 沒有 CORS；漏了 `always` 則 4xx 沒有 header |

**常見誤解**
- ❌ 誤解：在 controller 加 `@CrossOrigin` 就好。
- ✅ 正解：預檢根本到不了 controller；CORS 要在驗證之前處理。

**一句話記憶法**
> 預檢沒帶證件，所以要在門口（filter）回答，不能等到櫃台（controller）。

---

## 2. 回應要帶哪些 header

**核心概念**
只開放前端真的會用到的：確切的來源、用得到的方法和 header、前端要讀的回應 header。

**運作原理**
- `Allow-Credentials: true` 時 `Allow-Origin` 不能是 `*`；Spring 遇到這種組合在**第一個跨來源請求**才丟例外，錯誤訊息還建議改用 `allowedOriginPatterns`——別照做。
- `https://*.sanzero.me`：被攻破的 `blog.sanzero.me` 預檢會通過、cookie 會帶上、回應讀得到（新的 access token）；P5-02「自訂 header 逼出預檢」的防線也跟著失效。所以只寫確切來源，並用測試釘住「別的子網域被拒絕」。
- login 也要 credentials：跨來源回應的 `Set-Cookie` 只在帶 credentials 模式＋`Allow-Credentials: true` 時才會被存。
- 沒有 expose 的 header：`response.headers.get(...)` 靜默回 `null`，但 DevTools 看得到。

**實際應用**

```
allowedOrigins   = (app.cors.allowed-origins, §3)
allowedMethods   = GET, POST, DELETE
allowedHeaders   = Authorization, Content-Type      (+ P5-02's custom header later)
exposedHeaders   = X-Request-ID, Retry-After
allowCredentials = true
maxAge           = 7200
```

對照 GitHub API 的預檢（2026-12-12 實測）：`allow-headers` 明列、`expose-headers` 含 `Retry-After` 與 request id、`max-age: 86400`、`allow-origin: *`（只用 token、不用 cookie，所以能用 `*`）。

**設計權衡（`Max-Age`）**

| 值 | 代價 |
|----|------|
| 不設（規格預設 5 秒） | 幾乎每個請求多一個到雪梨的來回 |
| **7200（選這個，Chromium 上限）** | 方法／header 清單的變更最多 2 小時才到每個瀏覽器 |
| 86400 | Chromium 截成 2 小時、Firefox 用 24 小時，行為不一致 |

移除來源不受快取影響：真正請求的回應已經沒有 `Allow-Origin`。

**常見誤解**
- ❌ 誤解：`Authorization` header 是 credentials，所以每支 API 都要 `Allow-Credentials`。
- ✅ 正解：credentials 是瀏覽器自動帶的東西；`Authorization` 是普通的自訂 header，靠 `Allow-Headers`。
- ❌ 誤解：方法清單放寬一點沒差。
- ✅ 正解：清單只放用得到的，新增方法時才會被逼著回來看 CORS。

**一句話記憶法**
> 帶 cookie 的 CORS 只認名字，不認萬用字元。

---

## 3. allow-list 從哪裡來（Step 1）

**核心概念**
`app.cors.allowed-origins` 預設空清單；正式站寫死在 `docker-compose.prod.yaml`，本機由 `.env` 打開——和註冊開關（B-17）同一套；值寫錯就讓 app 起不來。

**運作原理**
- Boot 4.1.3 沒有給 MVC 用的全域 CORS 屬性（只有 actuator 的 `management.endpoints.web.cors.*`），所以自訂 `CorsProperties`。
- `@Pattern` 寫在 `<>` 裡面 → 檢查每個元素；`@DefaultValue` 不帶參數 → 沒設定時是空清單。
- 實測：`*`、`https://*.sanzero.me`、沒有協定、結尾有 `/` 都讓啟動失敗；環境變數是空字串 → 空清單；`a, b` 拆成兩個。
- 為什麼要在啟動時擋：這三種錯值交給 Spring 都不會報錯，只會讓前端全部失效（或在第一個請求才丟例外）。

**實際應用**

```java
// 📍 Where: infrastructure/security/CorsProperties.java
// 🎯 Why: allow-list 依環境切換，錯值在啟動時就擋下
// ⚠️ What to notice: @Pattern 在 <> 裡面，檢查的是每個元素
@Validated
@ConfigurationProperties(prefix = "app.cors")
public record CorsProperties(
        @DefaultValue List<@Pattern(regexp = "https?://[a-z0-9.-]+(:[0-9]{1,5})?") String> allowedOrigins) {}
```

```yaml
app:
  cors:
    allowed-origins: []   # read as "" -> binds to an empty list; ApplicationYamlTest pins it
```

**設計權衡**

| 預設值 | 代價 |
|--------|------|
| **空清單（選這個）** | 正式站忘了設定 → 前端全部失效（大聲） |
| 正式站的來源 | 值藏在 image 裡、改要重 build |
| 正式站＋本機 | 正式站接受 `http://localhost:5173`：使用者電腦上任何在 5173 開頁面的程式都能帶 cookie 讀 API |

**常見誤解**
- ❌ 誤解：yaml 寫錯一層，app 會啟動失敗。
- ✅ 正解：Boot 靜靜忽略沒人讀的 key（`app.allowed-origins`），`@DefaultValue` 又剛好給空清單——只有測試抓得到。
- ❌ 誤解：`hasFailed()` 通過就代表測試對了。
- ✅ 正解：context 可能為了別的原因失敗；第二行 `rootCause().hasMessageContaining("allowedOrigins")` 確認失敗的原因。

**一句話記憶法**
> 設定寫錯要壞得大聲：起不來，好過多開放一個來源。

---

## 4. 來源不在名單時的 403

**核心概念**
被拒絕的請求拿到 Spring 預設的 403 純文字 `Invalid CORS request`——錯誤契約唯一的例外，因為只有偽造 `Origin` 的非瀏覽器客戶端讀得到它。

**運作原理**
- 沒有 `Allow-Origin` 的跨來源回應，瀏覽器收得到但不交給 JavaScript（只見 `TypeError: Failed to fetch`）。

| 誰送的 | 為什麼帶這個 Origin | 讀得到 body 嗎 |
|---|---|---|
| 你的前端（`url-app`） | 在名單上 → 不會拿到這個 403 | — |
| 被攻破的 `blog.sanzero.me` | 瀏覽器自動填 | ❌ 瀏覽器藏起來 |
| 攻擊者的 curl | 自己加 | ✅ |

**設計權衡**

| 做法 | 代價 |
|------|------|
| **沿用預設（選這個）** | 錯誤契約多一個例外（要寫進文件） |
| 自訂 `CorsProcessor` 回 problem+json | 要自己 `new CorsFilter`；兩個不報錯的重複註冊坑；`rejectRequest` 拿不到 request |

**一句話記憶法**
> 複雜度花在有人讀得到的地方。

---

## 5. 在 `SecurityConfig` 接上 CORS（Step 2）

**核心概念**
CORS 設定寫成 `SecurityConfig` 的 private 方法，用 `http.cors(cors -> cors.configurationSource(...))` 明確傳入，只註冊 `/api/**`。

**運作原理**
- `http.cors(Customizer.withDefaults())` 只用**名字**找 bean（`corsConfigurationSource`）；名字不對會退回 Spring MVC 的空設定 → 預檢回 **200 但沒有任何 CORS header**（scratchpad 實測）。只看狀態碼的測試會綠。
- Spring Security 7.1 看到 `UrlBasedCorsConfigurationSource` 型別的 bean 會自動 `http.cors()`；不做成 bean 就沒有這個隱形行為。
- 只註冊 `/api/**`：點連結的 GET 導航不帶 `Origin`，`/**` 也不會弄壞轉址；選 `/api/**` 是最小權限，`/readyz`、Swagger 不受影響。

**實際應用**

```java
// 📍 Where: infrastructure/security/SecurityConfig.java
// 🎯 Why: 預檢要在驗證之前被 CorsFilter 回答
// ⚠️ What to notice: 不是 @Bean，設定直接傳給 http.cors
http.cors(cors -> cors.configurationSource(corsConfigurationSource()))
        .csrf(AbstractHttpConfigurer::disable)
        ...

private CorsConfigurationSource corsConfigurationSource() {
    CorsConfiguration config = new CorsConfiguration();
    config.setAllowedOrigins(corsProperties.allowedOrigins());
    config.setAllowedMethods(List.of("GET", "POST", "DELETE"));
    config.setAllowedHeaders(List.of(HttpHeaders.AUTHORIZATION, HttpHeaders.CONTENT_TYPE));
    config.setExposedHeaders(List.of("X-Request-ID", HttpHeaders.RETRY_AFTER));
    config.setAllowCredentials(true);
    config.setMaxAge(Duration.ofHours(2));
    UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
    source.registerCorsConfiguration("/api/**", config);
    return source;
}
```

**設計權衡**

| 寫法 | 代價 |
|------|------|
| `@Bean corsConfigurationSource`＋`withDefaults()`（官方範例） | 方法名就是設定的一部分，改名靜靜失效 |
| **private 方法＋`configurationSource(...)`（選這個）** | 其他元件拿不到這份設定（目前沒人需要） |

**常見誤解**
- ❌ 誤解：預檢回 200 就代表 CORS 設好了。
- ✅ 正解：瀏覽器看的是 `Access-Control-*` header；測試要斷言 header，不能只看狀態碼。

**一句話記憶法**
> 設定的來源寫在呼叫它的地方，不靠名字的約定。

---

## 6. 測試與實際驗證（Step 3–5）

**核心概念**
測試證明四件事——允許的來源拿到正確的 header、其他來源被拒、錯誤回應讀得到、預檢不被限流——再經本機 nginx 實送一次，確認 compose 和 nginx 這兩層也通。

**運作原理**
- 被拒的 4 個來源各防一種改壞的方式：同 site 子網域（萬用字元）、`http`（協定不同就是不同來源）、`url-app.sanzero.me.evil.com`（改成 `startsWith` 比對）、無關網站。它們現在就是綠的——這是回歸測試。
- 紅燈實驗（學習者跑的）：改成 `allowedOriginPatterns("https://*.sanzero.me")` → `blog.sanzero.me` 的預檢 200、`Allow-Origin: https://blog.sanzero.me`＋`Allow-Credentials: true`——§2 講的攻擊，被一個測試擋下。
- 把接線改成「名字錯的 `@Bean`＋`withDefaults()`」（導師在 scratchpad 跑的）：7 個紅 6 個——只看狀態碼的限流測試仍綠，所以其他測試都斷言 header 或 403。
- 刪掉 `docker-compose.prod.yaml` 那一行：空清單是合法設定 → app 正常啟動、前端全部失敗；CI 抓不到（不讀 prod compose），打開頁面就知道。

**實際應用**

```bash
# 經 nginx 的預檢（本機 stack，.env 有 APP_CORS_ALLOWED_ORIGINS=http://localhost:5173）
curl -s --max-time 5 -o /dev/null -D - -X OPTIONS http://localhost/api/urls \
  -H 'Origin: http://localhost:5173' -H 'Access-Control-Request-Method: POST' \
  -H 'Access-Control-Request-Headers: authorization, content-type' | grep -i '^HTTP\|^access-control'
# HTTP/1.1 200 + Allow-Origin / Methods / Headers / Expose-Headers / Credentials / Max-Age: 7200

curl -s --max-time 5 -w '\n%{http_code}\n' -X OPTIONS http://localhost/api/urls \
  -H 'Origin: https://blog.sanzero.me' -H 'Access-Control-Request-Method: POST'
# Invalid CORS request
# 403
```

**常見誤解**
- ❌ 誤解：設定少了一行，app 會啟動失敗。
- ✅ 正解：啟動時只擋格式錯的值；沒有值＝空清單＝合法，靠「前端一開就壞」被發現。

**一句話記憶法**
> 測試要斷言瀏覽器看的東西：header，不只是狀態碼。

---

## 7. 主題關聯圖

```
P4-06 nginx / Cloudflare ──► P5 prerequisites: frontend on url-app.sanzero.me
                                   │  cross-origin -> needs CORS
                                   ▼
                     P5-01 CORS (this note)
     CorsFilter before RateLimitFilter / JWT / AuthorizationFilter
     exact origins from app.cors.allowed-origins (empty by default)
                                   │
          ┌────────────────────────┼─────────────────────────┐
          ▼                        ▼                         ▼
 P5-02 refresh cookie      P5-04 frontend client      P5-06 deploy url-app
 allowCredentials=true     reads 401 / Retry-After    origin pinned in
 + custom header added     through exposedHeaders     docker-compose.prod.yaml
   to allowedHeaders
```

---

## 8. 建議的下一步

1. **實作（下一個 P-task）：** P5-02——refresh token 改放 `HttpOnly` cookie；自訂 header 的名字定了之後加進 `allowedHeaders`，並在 `CorsIntegrationTest` 的預檢裡帶上它。
2. **閱讀：** MDN〈Cross-Origin Resource Sharing (CORS)〉的 “Requests with credentials” 與 “Preflighted requests”；PortSwigger〈CORS vulnerabilities〉（origin reflection、信任所有子網域）。
3. **思考：** 如果以後要支援第二個前端（例如管理後台 `admin.sanzero.me`），它需要的方法和 header 和現在不同，你會把兩個來源放進同一份 `CorsConfiguration`，還是依路徑各註冊一份？各自的代價是什麼？

---

## 附錄：查證紀錄

- **版本：** Spring Boot 4.1.3、Spring Security 7.1.3、spring-web 7.0.11。
- **導師查證（讀原始碼）：** `CorsFilter.doFilterInternal`（預檢處理完就 `return`）；`DefaultCorsProcessor.processRequest`／`rejectRequest`（403 純文字 `Invalid CORS request`；`maxAge` 為 null 不送 header）；`CorsConfiguration.checkOrigin`／`validateAllowCredentials`（`*`＋credentials 在請求時才丟例外）、`addAllowedOrigin`（去掉結尾 `/`）；`CorsConfigurer.getCorsConfigurationSource`（只用名字 `corsConfigurationSource` 找 bean，否則退回 MVC）；`HttpSecurityConfiguration.applyCorsIfAvailable`（有 `UrlBasedCorsConfigurationSource` bean 就自動 `http.cors()`）；`FilterOrderRegistration`（`CorsFilter` 在 `HeaderWriterFilter` 之後、`UsernamePasswordAuthenticationFilter` 之前）。Boot 4.1.3 的設定 metadata 只有 `management.endpoints.web.cors.*`。
- **導師實驗（scratchpad 副本，MockMvc）：** 現況預檢 401；加 `@CrossOrigin` 仍 401；13 種請求的結果（§4 的表）；名字錯的 bean → 預檢 200 沒有 header、`CorsIntegrationTest` 6 紅；`CorsProperties` 的綁定（空字串、逗號後空白、`*`、萬用字元、結尾 `/`）；yaml `[]` 讀成空字串；`api.github.com` 的預檢回應。
- **學習者實測：** `CorsPropertiesTest` 拿掉 `@Pattern` 的紅燈實驗；`allowedOriginPatterns` 紅燈實驗（貼了 MockMvc 輸出）；經本機 nginx 的兩個 curl；`scripts/smoke.sh` 10 行 ok；`./gradlew check`（362 個測試）。

---

*此筆記由 Backend Tutor（Socratic Teaching Session）生成。*
