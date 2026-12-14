# 📚 學習筆記：把 refresh token 搬進 cookie

> **學習日期：** 2026-12-13 – 2026-12-14（§7 為 2026-12-15 追問補充）
> **涵蓋主題：** P5-02：Set-Cookie 在哪一層組、cookie 的名字與前綴、`Max-Age`、自訂 header 擋 CSRF（名字、放哪、哪些端點）、沒帶 cookie 時的回應、`ResponseCookie`／`@CookieValue`、OpenAPI 描述 header 與 cookie、smoke 腳本改用 cookie 檔；補充：瀏覽器、網頁、cookie、JavaScript 的分工，三種攻擊各從哪裡插手，CSRF 的三道關卡在程式裡的位置
> **學習者程度：** Intermediate（cookie 的瀏覽器端規則是第一次接觸）
> **狀態：** ✅ 完成（commits `15246b1`、`e047a21`、`d94996e`、`07387ba`、`5d148b7`、`0ad889c`、`1e9bc56`）

---

## 目錄
1. [Step 1：七個決策](#1-step-1七個決策)
2. [Step 2：`TokenPair` 帶出登入剩下的時間](#2-step-2tokenpair-帶出登入剩下的時間)
3. [Step 3：用 `ResponseCookie` 送出 cookie](#3-step-3用-responsecookie-送出-cookie)
4. [Step 4：讀 cookie、header 規則與整合測試](#4-step-4讀-cookieheader-規則與整合測試)
5. [Step 5：OpenAPI 文件跟上新行為](#5-step-5openapi-文件跟上新行為)
6. [Step 6：smoke 腳本、README 與驗收](#6-step-6smoke-腳本readme-與驗收)
7. [補充：瀏覽器、網頁、cookie、JavaScript 怎麼一起工作](#7-補充瀏覽器網頁cookiejavascript-怎麼一起工作)
8. [主題關聯圖](#8-主題關聯圖)
9. [建議的下一步](#9-建議的下一步)

---

## 名詞表

| 名詞 | 全名／中文 | 白話定義 | 出現在 |
|------|-----------|---------|--------|
| Set-Cookie | — | 伺服器叫瀏覽器存一個 cookie 的回應 header | §1 |
| Domain 屬性 | — | 寫了就送給這個網域和它所有子網域；不寫＝只送回寫它的主機 | §1 |
| host-only cookie | — | 沒有 `Domain` 屬性的 cookie，只送回寫它的那台主機 | §1 |
| cookie tossing | 丟 cookie | 兄弟子網域替上層網域寫一個同名 cookie，讓伺服器讀到攻擊者的值 | §1 |
| cookie 名稱前綴 | `__Secure-`／`__Host-` | 名字用這些字開頭時，瀏覽器先檢查屬性，不合格就丟掉 | §1 |
| Max-Age | — | cookie 在瀏覽器裡留幾秒；不設＝session cookie（關瀏覽器才刪） | §1 |
| session cookie | 工作階段 cookie | 沒有 `Max-Age`／`Expires` 的 cookie；瀏覽器的「還原分頁」會把它一起還原 | §1 |
| CSRF | Cross-Site Request Forgery，跨站請求偽造 | 別的網站讓使用者的瀏覽器送出請求，順便帶上瀏覽器自動附的憑證（cookie） | §1 |
| login CSRF | — | 讓使用者的瀏覽器用**攻擊者的帳密**登入，之後的操作都記在攻擊者帳號 | §1 |
| 預檢 | preflight | 瀏覽器在送出「非簡單」的跨來源請求前，先用 `OPTIONS` 問伺服器這個來源可不可以送；見 `P5-01-cors-allow-list.md` | §1 |
| HttpOnly | — | cookie 屬性：JavaScript（`document.cookie`）讀不到它，只有瀏覽器在送請求時附上 | §1 |
| Secure | — | cookie 屬性：只在 https 連線送出（curl 把 `127.0.0.1`／`localhost` 的 http 也當成安全） | §1 |
| SameSite | — | cookie 屬性：從別的 site 發出的請求帶不帶這個 cookie；`Strict`＝都不帶。site 是可註冊網域（`sanzero.me`），所以子網域之間不算跨 site | §1 |
| XSS | Cross-Site Scripting，跨站腳本 | 攻擊者的 JavaScript 在我們的頁面裡執行，讀得到頁面讀得到的一切 | §1 |
| `Duration` | java.time | 一段時間長度（不是時間點）；`Duration.between(a, b)` 是兩個時間點的差 | §2 |
| `ResponseCookie` | spring-web | 組出一行 `Set-Cookie` 的 builder；預設一個屬性都不帶 | §3 |
| `@CookieValue` | Spring MVC | 把請求裡某個 cookie 的值綁到 controller 參數；`required = false` 時沒帶就是 `null` | §4 |
| `AuthorizationDecision` | Spring Security | `.access(…)` 規則回傳的結果：`true` 放行、`false` 拒絕（未登入 401、已登入 403） | §4 |
| cookie jar | curl 的 cookie 檔 | `-c 檔` 把回應的 Set-Cookie 存進檔案，`-b 檔` 把檔裡的 cookie 送出；`-b "名=值"` 直接送那個值 | §6 |
| OpenAPI | — | 描述 API 的規格檔（JSON）；springdoc 從 controller 產生它，見 `P3-06-openapi-docs-and-contract.md` | §5 |
| `@Parameter` | swagger-annotations | 在文件裡描述一個請求參數；放在方法上＝新增一個參數，放在參數上＝描述那個參數 | §5 |
| `@Header` | swagger-annotations | 寫在 `@ApiResponse(headers = …)` 裡，描述回應會帶的 header | §5 |
| JsonPath filter | `[?(…)]` | 從陣列裡挑出符合條件的元素，結果永遠是陣列；見 `P3.6-01-password-length-units.md` | §5 |
| `fetch` | — | 網頁的 JavaScript 請瀏覽器送 HTTP 請求的函式 | §7 |
| cookie store | — | 瀏覽器存 cookie 的地方；所有分頁共用，有 `Max-Age` 的關掉重開還在 | §7 |
| `Origin` header | — | 瀏覽器在跨網址請求上自動加的 header，寫明請求從哪個網址發出；網頁的 JavaScript 改不掉 | §7 |
| `CorsFilter` | Spring Web | 執行 CORS 規則的 filter：回答預檢，也拒絕 `Origin` 不在允許清單上的實際請求（403） | §7 |
| localStorage | — | 瀏覽器給網頁的永久儲存區，同一個網站的 JavaScript 都讀得到 | §7 |
| CSP | Content Security Policy，內容安全政策 | 伺服器告訴瀏覽器「這個網頁只准執行哪些來源的 JavaScript」（P5-06） | §7 |

---

## 1. Step 1：七個決策

---

**核心概念**
refresh token 離開 JSON body、改放 `HttpOnly` cookie 後，瀏覽器會**自動**帶上它——這帶來兩個新威脅：別的子網域**寫**一個假 cookie（tossing），和別的網站讓瀏覽器**送出**真 cookie（CSRF）。前者靠 `__Host-` 前綴擋，後者靠自訂 header 擋。

**運作原理**
- **兩個同名 cookie 時伺服器讀哪個**：瀏覽器把 Path 較長的排前面；Spring 的 `@CookieValue` 拿第一個名字相符的（`WebUtils.getCookie`）。所以被攻破的 `blog.sanzero.me` 寫 `refresh_token=X; Domain=sanzero.me; Path=/api/auth/refresh`，伺服器就讀到 X。`SameSite=Strict` 不擋：`url-app` 和 `url` 同屬 `sanzero.me`，是同一個 site。
- **`__Secure-` vs `__Host-`**：`__Secure-` 只要求 `Secure`＋從 https 寫入——blog 也是 https，照樣過。`__Host-` 再加上「不准 `Domain`、`Path` 必須是 `/`」→ blog 寫的不是被丟掉，就是只送回 blog；一台主機同名只有一個 cookie。
- **CSRF**：改完後 refresh／logout 沒有 JSON body，沒東西逼出預檢；blog 的自動表單就能讓瀏覽器帶著 cookie 送出（`__Host-` 管「誰能寫」，不管「誰能讓瀏覽器送」）。blog 讀不到回應，但副作用（換新撞上前端 → 重放 → 整個登入撤銷；logout → 直接登出）已經發生。自訂 header：表單送不出，`fetch` 帶了就先預檢 → 被 allow-list 擋。
- **更正（2026-12-15 實測）**：上一點「副作用已經發生」在我們的程式不成立。瀏覽器會把請求送出去，但跨來源的 POST 一定帶 `Origin` header，Spring 的 `CorsFilter` 連實際請求也檢查它：blog 不在名單 → `403 Invalid CORS request`，請求到不了 controller。所以擋 blog 的有兩道：`CorsFilter` 看 `Origin`（隱性：靠瀏覽器附 `Origin`、靠 Spring 剛好會拒絕，沒有測試釘住），和自訂 header（明確，有測試）。理由和下一點 login 的 415 一樣。
- **`HttpOnly` 在我們的架構是多一層**（2026-12-15 補）：前端在 `url-app.sanzero.me`，cookie 屬於 `url.sanzero.me`，前端的 JS 本來就看不到別台主機的 cookie。`HttpOnly` 防的是 `url.sanzero.me` 自己哪天出現會跑 JS 的頁面（例如正式站打開 Swagger UI，目前只在 dev 開）。
- **login 現在就沒被 CSRF**：login 只收 JSON——表單的三種 Content-Type 都是 415，`application/json` 的 `fetch` 先預檢 → 403、真正的請求沒送出。但這是隱性防線，所以改成明確檢查 header。

**實際應用（改完後的契約）**
```
POST /api/auth/login    X-CSRF-Protection: 1   → 200 {"accessToken":"…"}
  Set-Cookie: __Host-refresh_token=<token>; Path=/; Max-Age=<登入剩餘秒數>;
              Secure; HttpOnly; SameSite=Strict
POST /api/auth/refresh  X-CSRF-Protection: 1 + Cookie  → 200，同上
POST /api/auth/logout   X-CSRF-Protection: 1 + Cookie  → 204，Set-Cookie: …; Max-Age=0
沒帶 header                → 401（帶了有效 Bearer 則 403）
有 header、沒有 cookie      → refresh 401 invalid-refresh-token；logout 204
```

**設計權衡**

| 決策 | 選了 | 接受的代價 |
|---|---|---|
| 哪一層組 cookie | `AuthController` | — （service 不知道 HTTP；filter 改寫 body 會靜默失效） |
| 名字＋Path | `__Host-refresh_token`、`Path=/` | 每個帶 cookie 的請求都送出它（只有 refresh／logout 讀；日後有人 log `$http_cookie` 就全中） |
| `Max-Age` | 登入剩餘時間 | `TokenPair` 多一個欄位 |
| header 名字 | `X-CSRF-Protection: 1`，只查存在 | 沒有現成工具認得，靠註解與 README |
| 檢查放哪 | `SecurityConfig` 的 `.access(…)`，在 `permitAll` 前 | 401 的 detail 講 access token；帶 Bearer 時 403；順序靠測試釘住；OpenAPI 手動補 |
| 哪些端點 | 列舉 login、refresh、logout | 新增碰 cookie 的端點要記得加（寫進 `CLAUDE.md`） |
| 沒帶 cookie | refresh 401、logout 204 | controller 要擋 null |

**常見誤解**
- ❌ 誤解：`SameSite=Strict` 會擋住其他子網域。
- ✅ 正解：SameSite 看的是「site」（可註冊網域 `sanzero.me`），所有 `*.sanzero.me` 都是同一個 site。
- ❌ 誤解：`__Secure-` 就夠了。
- ✅ 正解：它只擋 http 頁面寫入；同樣是 https 的兄弟子網域要靠 `__Host-`（不准 `Domain`）。
- ❌ 誤解：改成 filter，未來新增端點就會自動受保護。
- ✅ 正解：不管規則還是 filter 都要一份路徑清單；未來好不好加取決於清單是列舉還是前綴。

**一句話記憶法**
> `__Host-` 管誰能**寫**這個 cookie，自訂 header 管誰能讓瀏覽器**送**它。

---

## 2. Step 2：`TokenPair` 帶出登入剩下的時間

---

**核心概念**
cookie 的 `Max-Age` 是「還剩幾秒」（相對時間）；這個減法放在本來就有注入 `Clock` 的 service，controller 只轉交。

**運作原理**
- `ResponseCookie` 只有 `maxAge(Duration)`／`maxAge(long)`，沒有設定到期時間點的方法（spring-web 7.0.11）。
- 若 `TokenPair` 帶 `ZonedDateTime`，controller 要自己算 `expiresAt − 現在`：「現在」不能用 `ZonedDateTime.now()`（繞過注入的 `Clock`，測試控制不了時間），只能多注入 `Clock`——同一個請求還會有兩個「現在」。
- 帶 `Duration`：`issueTokenPair` 手上已有 `now`（來自 `Clock`）和 `expiresAt`，`Duration.between(now, expiresAt)` 一行；`AuthServiceTest` 的固定 `Clock` 讓期望值可以精確斷言。

**實際應用**
```java
// 📍 Where: application/dto/TokenPair.java、application/service/AuthService.java
// 🎯 Why: cookie 的 Max-Age 要等於這次登入剩下的時間（換新沿用同一個 expiresAt）
// ⚠️ What to notice: 名字照 OAuth 的 expires_in，不用 maxAge——application 層不知道 cookie
public record TokenPair(String accessToken, String refreshToken, Duration refreshTokenExpiresIn) { … }

return new TokenPair(accessToken, raw, Duration.between(now, expiresAt));
```
測試：login → `Duration.ofDays(7)`；refresh（固定 clock `2026-10-04T23:30Z`、`originalExpiry` `2026-10-08T00:00Z`）→ `Duration.ofDays(3).plusMinutes(30)`。紅燈實驗：減法換成固定的 `refreshTokenProperties.expiration()` → 只有 refresh 那個紅，`expected: 72H30M but was: 168H`（AssertJ 印 `Duration` 時拿掉 `PT`）。

**設計權衡**

| 型別 | 減法在哪 | 代價 |
|---|---|---|
| `ZonedDateTime` | controller | 多注入 `Clock`、controller 測試要控制時間、兩個「現在」 |
| **`Duration`（選）** | service | — |
| `long` | service | 看不出單位 |

**常見誤解**
- ❌ 誤解：時區不同（`clock` 是 `Asia/Taipei`、期限寫成 `Z`）會讓相差的時間算錯。
- ✅ 正解：`Duration` 算的是兩個時間點的差，跟用哪個時區表示無關。

**一句話記憶法**
> 減法放在有 `Clock` 的那一層。

---

## 3. Step 3：用 `ResponseCookie` 送出 cookie

---

**核心概念**
login／refresh 回 `ResponseEntity`：header 放 Set-Cookie、body 只剩 access token；cookie 的屬性集中在一個 private 方法，logout 清 cookie 時共用（Path 不一致就清不掉）。

**運作原理**
- `ResponseCookie.from(name, value)…build()` 組出一行 Set-Cookie，`toString()` 就是那一行。**預設一個屬性都不帶**；`__Host-` cookie 少了 `Secure` 或 `Path=/`，瀏覽器直接丟掉，login 照樣 200。
- `TokenResponse` 刪掉欄位 → Lombok 的建構子與 getter 跟著變 → Jackson 依 getter 輸出，JSON 只剩 `accessToken`。
- 測試要逐一斷言每個屬性：少斷言哪個，漏設那個時就沒人發現。

**實際應用**
```java
// 📍 Where: interfaces/rest/AuthController.java
// ⚠️ What to notice: 屬性只寫在這一處；註解寫在最可能被「好心改壞」的地方
// __Host- 前綴：瀏覽器只收 Secure、Path=/、沒有 Domain 的 cookie；改了其中一項，cookie 會被直接丟掉，不會報錯
private ResponseCookie refreshTokenCookie(String refreshToken, Duration maxAge) {
    return ResponseCookie.from(REFRESH_TOKEN_COOKIE, refreshToken)
            .httpOnly(true).secure(true).sameSite("Strict").path("/").maxAge(maxAge).build();
}

return ResponseEntity.ok()
        .header(HttpHeaders.SET_COOKIE, refreshTokenCookie(...).toString())
        .body(new TokenResponse(tokens.accessToken()));
```
```java
// 📍 Where: AuthControllerTest——名字直接寫字串：cookie 名是契約，改名要讓測試紅
.andExpect(jsonPath("$.refreshToken").doesNotExist())        // isEmpty() 在 key 不存在時會失敗
.andExpect(cookie().value("__Host-refresh_token", "refresh-raw"))
.andExpect(cookie().httpOnly(…, true)) / secure / sameSite("Strict") / path("/")
.andExpect(cookie().domain(…, (String) null))                // 兩個多載，null 要轉型
.andExpect(cookie().maxAge(…, 60))                           // stub 的 Duration.ofMinutes(1)
```
文件：`MockMvcResultMatchers` 是所有入口（`cookie()`、`header()`、`jsonPath()`）；`CookieResultMatchers`、`JsonPathResultMatchers` 的 Javadoc 列出每個方法。

**常見誤解**
- ❌ 誤解：`jsonPath("$.x").isEmpty()` 可以斷言「沒有這個欄位」。
- ✅ 正解：`isEmpty` 要求 key 存在且值為空；「不存在」是 `doesNotExist()`。
- ❌ 誤解：測試斷言 `Set-Cookie` 存在就夠了。
- ✅ 正解：`ResponseCookie` 預設不帶任何屬性，漏一個瀏覽器就丟掉——每個屬性都要斷言。

**一句話記憶法**
> `ResponseCookie` 什麼都不預設；你沒寫、測試沒斷言的屬性，就是不存在。

---

## 4. Step 4：讀 cookie、header 規則與整合測試

---

**核心概念**
refresh／logout 用 `@CookieValue(required = false)` 讀 cookie，自己決定「沒帶」的回應；CSRF header 的檢查是 `SecurityConfig` 裡一條排在 `permitAll` 前的授權規則，由一個「帶有效值、只缺 header」的測試釘住。

**運作原理**
- `@CookieValue(required = false)`：沒帶 → `null`、空值 → `""`、兩個同名 → 第一個；`required = true` 缺了 → `MissingRequestCookieException` 400。只有 `null` 會在 `sha256Hex` 變成 500，`""` 只是白查一次 DB——兩個都擋（`isBlank`，連 `" "` 也擋；`isEmpty` 只擋 `""`）。
- logout 永遠回 204＋清除用的 Set-Cookie（值 `""`、`Max-Age=0`，屬性與設定時相同：`__Host-` 的規則對刪除也成立，少了 `Secure` 瀏覽器就不理）。
- 授權規則 `.access((authentication, context) -> new AuthorizationDecision(context.getRequest().getHeader(CSRF_HEADER) != null))`：先符合的規則生效，放在 `POST /api/auth/**` 的 `permitAll` 之後就永遠比對不到。
- 測試要能分辨「規則擋的」和「本來就會失敗」：refresh 沒帶 cookie 本來就 401 → 新測試帶有效的 cookie 與帳密，沒有規則時三個端點會是 200／200／204。

**實際應用**
```java
// 📍 Where: interfaces/rest/AuthController.java
public ResponseEntity<Void> logout(@CookieValue(name = REFRESH_TOKEN_COOKIE, required = false) String refreshToken) {
    if (refreshToken != null && !refreshToken.isBlank()) authService.logout(refreshToken);
    return ResponseEntity.noContent()
            .header(HttpHeaders.SET_COOKIE, refreshTokenCookie("", Duration.ZERO).toString())   // 不是 REFRESH_TOKEN_COOKIE！
            .build();
}
```
```java
// 📍 Where: integration/RefreshTokenIntegrationTest.java——從回應拿 cookie、在請求帶 cookie
private static String refreshCookieOf(MvcResult result) {
    return result.getResponse().getCookie(REFRESH_COOKIE).getValue();
}
mockMvc.perform(post("/api/auth/refresh").header("X-CSRF-Protection", "1").cookie(new Cookie(REFRESH_COOKIE, token)));
```
紅燈實驗（scratchpad 先跑過、學習者照做）：拿掉 refresh 的 null 檢查 → `Status expected:<401> but was:<500>`；規則移到 `permitAll` 後 → 新測試 3 紅；`allowedHeaders` 少了 header → `CorsIntegrationTest` 1 紅。

**常見誤解**
- ❌ 誤解：`.header(名字, cookie.toString())` 的名字寫 cookie 名就會設 cookie。
- ✅ 正解：瀏覽器只認 `Set-Cookie` 這個 header；名字錯了，cookie 不會被設也不會被清，而且不報錯（`cookie().maxAge(…, 0)` 的斷言抓得到：MockMvc 只解析 Set-Cookie）。
- ❌ 誤解：「沒帶 header → 401」的測試，不帶任何東西送就好。
- ✅ 正解：refresh 沒 cookie 本來就 401；要帶齊其他所有東西、只缺 header，401 才證明是規則擋的。

**一句話記憶法**
> 要證明某條規則在擋，就讓請求只差那一樣東西。

---

## 5. Step 5：OpenAPI 文件跟上新行為

---

**核心概念**
springdoc 只看得到 controller 方法的參數和回傳型別；`SecurityConfig` 的 header 規則、`ResponseEntity.header(…)` 執行期加的 `Set-Cookie`，都要用 annotation 自己寫進文件，再用測試釘住文件長什麼樣。

**運作原理**
- annotation 放在哪裡，就是在描述誰：`@Parameter` 放在方法上＝新增一個參數（要寫 `name`）；放在 `@RequestBody` 參數上＝描述那個 body——`in = HEADER` 會把 body 變成一個叫 `request` 的 header，文件的 `requestBody` 消失。
- OpenAPI 的 `required: true`＝少了就是格式錯誤。refresh 沒帶 cookie 是「沒登入」（401）、logout 沒帶是正常（204），所以 cookie 參數 `required: false` 是對的。
- `@Parameter(example = "1")` 的字串會先被當 JSON 解析 → 數字 `1`；寫在 `@Schema(type = "string", example = "1")` 才保持字串。`@Header` 一定要有 `schema`（OpenAPI 3.1 規格）。
- 明寫 200 的 `@ApiResponse` 時，springdoc 保留從回傳型別推出的 body；`description` 不寫會自動填 `OK`／`No Content`。所以 `@ResponseStatus` 不再需要，留著的註解反而會誤導。

**實際應用**
```java
// 📍 Where: interfaces/rest/AuthController.java（refresh；login、logout 同樣的 @Parameter）
@ApiResponse(
        responseCode = "200",
        headers = @Header(name = HttpHeaders.SET_COOKIE, schema = @Schema(type = "string"), description = "…"))
@Parameter(
        name = CSRF_HEADER,                                   // AuthController 自己的常數；SecurityConfig 另有一份
        in = ParameterIn.HEADER,
        schema = @Schema(type = "string", example = "1"),     // example 放這裡才是字串
        required = true,
        description = "不限制值，只檢查這個 header 是否存在")
@PostMapping("/refresh")
```
```java
// 📍 Where: integration/ApiDocsIntegrationTest.java
// ⚠️ 路徑從 $.paths['…'].post 開始；少了開頭，doesNotExist() 會從文件最上層找、永遠通過
String header = "$.paths['%s'].post.parameters[?(@.name == 'X-CSRF-Protection')]";
mockMvc.perform(get("/v3/api-docs"))
        .andExpect(jsonPath(header + ".in", path).value("header"))   // filter 回陣列；一個元素時 .value() 會拆開比
        .andExpect(jsonPath(header + ".schema.example", path).value("1"));
```
紅燈實驗：把 login 暫時加進「不該有 body」的測試 → 失敗訊息講 `requestBody`（證明那行真的在檢查）；`example` 移回 `@Parameter` → 剛好 1 紅。

**設計權衡**

| 優點 | 缺點 |
|------|------|
| 文件和行為一致，前端照文件就知道要帶 header、會收到 cookie | header 名有兩份（`SecurityConfig`、`AuthController`），靠測試發現不一致 |
| 文件的形狀有測試釘住，annotation 寫錯會紅 | annotation 很長；description 寫錯（例如寫死天數）測試抓不到 |

**常見誤解**
- ❌ 誤解：cookie 參數標 `required: false` 是錯的，因為 refresh 需要它。
- ✅ 正解：`required` 是「少了算不算格式錯誤」；少了 cookie 是 401／204，不是 400。
- ❌ 誤解：測試是綠的，所以斷言有在檢查。
- ✅ 正解：`doesNotExist()` 指向一個永遠不存在的路徑也會綠；把一個「應該存在」的案例放進去，看它會不會紅、紅的訊息對不對。

**一句話記憶法**
> 文件只寫得出程式碼願意說的；規則藏在 filter 裡，就得自己說，再用測試看著它。

---

## 6. Step 6：smoke 腳本、README 與驗收

---

**核心概念**
`scripts/smoke.sh` 是經過 nginx 跑的主流程，改成用 curl 的 cookie 檔帶 refresh token；它只負責 `./gradlew check` 看不到的部分（nginx、compose、環境變數），controller 層的細節交給單元測試。

**運作原理**
- `-c "$jar"` 存下回應的 Set-Cookie，`-b "$jar"` 送出檔裡的 cookie。logout 回 `Max-Age=0` → curl 把它從檔裡刪掉。
- `-c` 只覆寫回應裡**有**的 cookie：refresh 若弄丟 Set-Cookie，檔裡還是 login 那張（已用過）→ logout 用 hash 找到它、照樣撤銷整個 family → 10 步全 `ok`。這個漏洞由 `AuthControllerTest` 的 cookie 斷言補上，smoke 不重複。
- 第 10 步（登出後 refresh → 401）要**明送**剛登出的那張 token：cookie 檔已經空了，沒帶 cookie 本來就是 401，證明不了伺服器撤銷了它。導師另外確認過：沒登出時，同樣明送的 refresh 是 200。
- `REFRESH` 取不到值就直接 FAIL：不然第 10 步會送出空值、矇到一個 401。

**實際應用**
```bash
# 📍 Where: scripts/smoke.sh
CSRF='X-CSRF-Protection: 1'
COOKIE=__Host-refresh_token
expect 200 "login" -X POST "$BASE/api/auth/login" -c "$jar" -H "$CSRF" -H 'Content-Type: application/json' -d …
expect 200 "refresh" -X POST "$BASE/api/auth/refresh" -b "$jar" -c "$jar" -H "$CSRF"
# cookie 檔以 tab 分欄：第 6 欄名字、第 7 欄值
REFRESH=$(awk -v name="$COOKIE" '$6 == name { print $7 }' "$jar")
[ -n "$REFRESH" ] || { echo "FAIL refresh: no $COOKIE cookie in the response" >&2; exit 1; }
…
expect 204 "logout" -X POST "$BASE/api/auth/logout" -b "$jar" -c "$jar" -H "$CSRF"
expect 401 "refresh after logout" -X POST "$BASE/api/auth/refresh" -b "$COOKIE=$REFRESH" -H "$CSRF"
```
README 兩份同步：功能清單、smoke 步驟表、API 表、Errors（沒帶 header → 401，帶有效 access token → 403）、CORS 允許的 header、Refresh tokens 段新增 **The cookie**／**CSRF** 兩條、刪掉兩條過時的限制。另外補上 P5-01 漏掉的中文版 CORS 段（獨立 commit）。`CLAUDE.md` 新增「Refresh cookie (P5-02)」一條，寫明「新增讀寫這個 cookie 的端點要加進 `SecurityConfig` 的清單」。

驗收時的邊界題：登入只剩 0.4 秒時 refresh 成功 → `ResponseCookie.maxAge(Duration)` 只取整數秒 → `Max-Age=0`，瀏覽器馬上刪掉。沒問題：token 0.4 秒後本來就過期，結果一樣是下一次 refresh 401、重新登入。

**設計權衡**

| 優點 | 缺點 |
|------|------|
| smoke 經過 nginx，抓得到 header 被丟、compose 沒接好這類 `check` 看不到的錯 | 抓不到「refresh 忘了發新 cookie」——靠單元測試 |
| 明送 token 讓第 10 步真的在測「伺服器撤銷」 | 腳本要知道 curl cookie 檔的欄位格式 |

**常見誤解**
- ❌ 誤解：refresh 沒回 Set-Cookie 時，`[ -n "$REFRESH" ]` 會 FAIL。
- ✅ 正解：`-c` 不會清掉回應沒提到的 cookie；檔裡留著 login 那張，取得到值，後面每一步也剛好都對。
- ❌ 誤解：smoke 應該把每個 cookie 屬性再驗一次。
- ✅ 正解：smoke 只放 `check` 看不到的；屬性已由 `AuthControllerTest` 釘住，重複驗只多一個紅燈、不多抓任何錯。

**一句話記憶法**
> 端對端測試只測接線；邏輯留給單元測試。

---

## 7. 補充：瀏覽器、網頁、cookie、JavaScript 怎麼一起工作

> 2026-12-15 追問時補的全貌。§1–§6 講「我們改了什麼」，這一節講「這些東西在瀏覽器裡怎麼互動」。

---

**核心概念**
JavaScript 不直接上網：它請瀏覽器送請求，帶哪些 cookie、回應能不能給 JavaScript 看，都由瀏覽器決定。refresh token 從頭到尾只在瀏覽器和伺服器之間來回。

**運作原理**

| 角色 | 是什麼 | 東西存在哪 |
|---|---|---|
| 瀏覽器 | 守門員：送請求、管 cookie、執行 CORS 規則 | cookie store：所有分頁共用，有 `Max-Age` 的關掉重開還在 |
| 網頁 | 從 `url-app.sanzero.me` 下載的 HTML 和 JavaScript（P5-03 起） | 開在一個分頁裡 |
| JavaScript | 網頁裡的程式，用 `fetch` 請瀏覽器送 HTTP 請求 | 變數在記憶體，重新整理就清空 |
| cookie | 伺服器用 `Set-Cookie` 叫瀏覽器存的 `名字=值` | cookie store，記在**寫它的伺服器**名下 |

```
+------------------ Browser ------------------+
|  Tab: https://url-app.sanzero.me            |
|  +-------------------------------+          |
|  | Page: HTML + JavaScript       |          |
|  |   accessToken = "eyJ..."      |          |
|  +---------------+---------------+          |
|                  | fetch()                  |
|  +---------------v---------------+  +------+|
|  | Network layer                 |<-|Cookie||
|  | (CORS + cookie rules)         |->|store ||
|  +---------------+---------------+  +------+|
+------------------|--------------------------+
                   | HTTPS
                   v
        url.sanzero.me (nginx -> Spring app)
```

比方：JavaScript 是員工，瀏覽器是收發室。員工把信交給收發室（`fetch`）；收發室看信寄到哪家公司，就從保險櫃拿那家公司發的通行證夾進去（cookie），員工看不到這一步。回信夾了新通行證（`Set-Cookie`），收發室直接收進保險櫃，只把信的內容交給員工。

一次完整的使用（每一列是同一個步驟的兩半，不是兩種做法）：

| 步驟 | JavaScript 做什麼 | 瀏覽器做什麼 |
|---|---|---|
| 1 打開網頁 | 開始執行，記憶體是空的 | 下載 HTML 和 JS |
| 2 登入 | `fetch` login，帶 `X-CSRF-Protection` | 跨網址＋自訂 header → 先預檢；准了才送 POST |
| 2 收到回應 | body 裡的 access token 存進變數 | `Set-Cookie` 存進 cookie store（記在 `url.sanzero.me` 名下）；這一行 header 永遠不給 JS 看 |
| 3 建短網址 | 自己把 access token 放進 `Authorization` header | 照送 |
| 4 重新整理 | 變數清空 → 打 refresh | cookie store 不受影響；請求送往 `url.sanzero.me`，自動附上 cookie |
| 5 登出 | 丟掉變數 | 收到 `Max-Age=0`，刪掉 cookie |

第 4 步的時序圖：

```
JavaScript               Browser                      url.sanzero.me
    |                       |                               |
    |-- fetch(refresh) ---->|                               |
    |                       | look up cookie store:         |
    |                       | any cookie for url.sanzero.me?|
    |                       |-- POST + Cookie: __Host-... ->|
    |                       |<-- 200, body + Set-Cookie ----|
    |                       | save new cookie to store      |
    |<-- body only ---------|                               |
    | accessToken = ...     |                               |
```

`__Host-` 不用背規則，從名字推：

> 伺服器只看得到 cookie 的名字，所以讓名字本身保證它是誰寫的。`__Host-`＝只屬於這台 **Host**（`__Secure-` 只保證 **Secure**，不管 Host）。

```
只屬於這台主機   → 不能帶 Domain（帶了就會分給其他子網域）
只走安全連線     → 要 Secure，而且從 https 寫入
這台主機只有一個 → Path 必須是 /（不同 Path 會讓同名的 cookie 並存）
```

Domain 寫哪個網域，就送到那個網域加上它底下全部；帶了只會變寬，不會變窄：

| 誰寫的 | 寫法 | 會送到哪 |
|---|---|---|
| `url.sanzero.me` | 沒帶 Domain | 只有 `url.sanzero.me` |
| `url.sanzero.me` | `Domain=url.sanzero.me` | 它，加上 `x.url.sanzero.me` 這類子網域 |
| `blog.sanzero.me` | `Domain=sanzero.me` | `sanzero.me` 和所有子網域：`url`、`blog`、`url-app`…… |
| `blog.sanzero.me` | `Domain=url.sanzero.me` | 瀏覽器不收：只能寫自己或上層，不能寫兄弟 |

**實際應用：三種攻擊各從圖上哪裡插手**

| 攻擊 | 攻擊者的程式在哪 | 碰圖上哪一塊 | 擋法 |
|---|---|---|---|
| XSS | 我們的網頁裡 | Page：讀變數、叫瀏覽器 `fetch` | cookie 做法只限制損失；P5-06 的 CSP 讓它跑不起來 |
| cookie tossing | 兄弟子網域的伺服器 | Cookie store：寫假的進去 | `__Host-` |
| CSRF | 別的網頁（兄弟子網域或其他網站） | Network layer：叫瀏覽器送，cookie 自動附上 | `SameSite`、`Origin` 允許清單、自訂 header |

XSS：混進來的程式和我們的 JavaScript 能做的事一樣。

```
XSS code (inside our page)   Browser                   Servers
    |                           |                          |
 1  | read variable accessToken |                          |
    |-- fetch(attacker, token)->|-- send token ----------->| attacker.example
    |                           |                          |
 2  |-- fetch(refresh) -------->|-- POST + Cookie -------->| url.sanzero.me
    |<-- body: new accessToken -|<-- body + Set-Cookie ----|
    |                           |                          |
 3  | refresh token itself?     |                          |
    |   never handed to JS      |                          |
```

「擋不住做壞事、只限制損失」要和另一種做法對照才看得出來：

```
            tab open                  tab closed (user leaves)
         |<--------------------->|-------------------------------->
cookie   | steal access token    | stolen access token expires
         | call API as you       | within 15 min -> attack over
         |                       |
local-   | steal access token    | attacker refreshes from his own
Storage  | + refresh token       | machine, up to 7 days
         | call API as you       |
```

（localStorage 那條：你回來 refresh 時送出攻擊者已用過的 token → 重放偵測撤銷整個登入。但前提是你先回來。）

cookie tossing：攻擊者不碰我們的網頁，從別的網站把手伸進共用的 cookie store；寫入時你的分頁不必開著，假 cookie 會一直等著。

```
blog.sanzero.me        Browser                 our JS    url.sanzero.me
(hacked server)        (cookie store)
    |                      |                      |             |
 1  |-- Set-Cookie: ------>| store XXX for        |             |
    |   refresh_token=XXX  | all *.sanzero.me     |             |
    |   Domain=sanzero.me  |                      |             |
    |   Path=/api/auth/refresh                    |             |
    |                      |                      |             |
 2  |                      |<-- fetch(refresh) ---|             |
    |                      |-- Cookie: refresh_token=XXX; ----->|
    |                      |           refresh_token=AAA        |
    |                      |                      |  reads XXX  |
```

加了 `__Host-`：第 1 步帶 `Domain` → 瀏覽器丟掉，第 2 步只送真的那一個。

CSRF：一路上有三道關卡。

```
blog page (hacked)   Browser                         url.sanzero.me
    |                   |                                   |
    |-- form POST ----->| (a) SameSite: blog is same site   |
    |   /logout         |     -> attach cookie anyway       |
    |                   |-- POST /api/auth/logout --------->|
    |                   |   Origin: https://blog.sanzero.me | (b) CorsFilter:
    |                   |   Cookie: __Host-refresh_token=...|  origin not in list
    |                   |<-- 403 Invalid CORS request ------|  -> stop
    |                   |                                   | (c) header rule
    |                   |                                   |  (never reached)
```

- (a) 瀏覽器的 `SameSite=Strict`：其他網站（`evil.com`）的請求連 cookie 都不附；兄弟子網域是同一個 site，照樣附。
- (b) 伺服器的 `CorsFilter`：`Origin` 不在允許清單 → 403，到不了 controller。隱性：靠瀏覽器附 `Origin`、靠 Spring 剛好會拒絕實際請求，沒有測試釘住。
- (c) 伺服器的 `X-CSRF-Protection` 規則：沒帶 → 401；帶了 → 瀏覽器先預檢 → 清單外的網址被拒，真正的 POST 不會送出。明確、有測試——理由和 login 的 415 一樣（§1）。

三道關卡在程式裡的位置（行號見附錄）：

| 關卡 | 位置 | 任務 |
|---|---|---|
| (a) | `AuthController` 的 `refreshTokenCookie`：`.sameSite("Strict")` | P5-02 |
| (b) | 允許清單，路徑見下圖 | P5-01 |
| (c) | `SecurityConfig` 的 `.access(…)` 規則，在 `POST /api/auth/**` 的 `permitAll` 之前 | P5-02 |

```
docker-compose.prod.yaml      APP_CORS_ALLOWED_ORIGINS="https://url-app.sanzero.me"
.env.example                  APP_CORS_ALLOWED_ORIGINS=http://localhost:5173
        |
        v
application.yaml              app.cors.allowed-origins (default: [])
        |
        v
CorsProperties                checked at startup: exact origins only
        |
        v
SecurityConfig                corsConfigurationSource(): setAllowedOrigins(...),
                              registered for /api/**; http.cors(...) adds CorsFilter
        |
        v
CorsFilter                    every /api/** request: Origin in list?
                              no -> 403 Invalid CORS request
```

同一份清單做兩件事：讓 `url-app` 的 JS 讀得到回應（P5-01 講的用途），也拒絕清單外網址送來的請求（CSRF 的 (b)）。`SecurityConfig` 裡的 `.csrf(AbstractHttpConfigurer::disable)` 關掉的是 Spring Security 內建的秘密 token 做法，不是關掉防護。

**設計權衡**

| 擋法 | 擋得住 | 擋不住 |
|---|---|---|
| `SameSite=Strict` | 其他網站的 CSRF | 兄弟子網域（同一個 site） |
| `__Host-` | 兄弟子網域寫假 cookie | 讓瀏覽器送出真 cookie（CSRF） |
| `CorsFilter` 看 `Origin` | 清單外網址送來的請求 | 沒附 `Origin` 的請求；換掉 CORS 實作就可能消失 |
| `X-CSRF-Protection` | 表單、不帶 header 的 `fetch`、清單外網址的預檢 | XSS：它就在允許的網頁裡，能自己加 header |
| refresh token 放 cookie | XSS 帶走 7 天的登入 | 分頁開著時 XSS 用你的身分呼叫 API |

**常見誤解**
- ❌ 誤解：CORS 只擋讀回應，所以伺服器一定會執行跨網址送來的請求。
- ✅ 正解：瀏覽器確實會送出；但伺服器可以看 `Origin` 拒絕，Spring 的 `CorsFilter` 就會（403）。
- ❌ 誤解：`SecurityConfig` 寫著 `.csrf(...disable)`，所以沒有 CSRF 防護。
- ✅ 正解：關掉的是 Spring Security 內建的秘密 token 做法；防護是允許清單和自訂 header。
- ❌ 誤解：`HttpOnly` 能擋 XSS。
- ✅ 正解：只限制損失：分頁開著時 XSS 照樣用你的身分呼叫 API，只是帶不走 refresh token。在我們的架構，前端在 `url-app`、cookie 屬於 `url`，JS 本來就看不到它，`HttpOnly` 是多一層。
- ❌ 誤解：`Domain=url.sanzero.me` 等於只送給自己。
- ✅ 正解：帶了 Domain 只會變寬：`api.url.sanzero.me` 這類子網域也收得到；只送自己要不帶 Domain。

**一句話記憶法**
> JavaScript 下指令，瀏覽器去送；`__Host-` 管誰能寫 cookie，`Origin` 和自訂 header 管誰能讓瀏覽器送。

---

## 8. 主題關聯圖

```
              login ──Set-Cookie──► browser cookie store (HttpOnly, __Host-)
                │                         │ sent by the browser itself
   body: accessToken only                 ▼
   (JS memory, 15 min)          refresh / logout  ◄── needs X-CSRF-Protection
                                          │            (SecurityConfig rule,
                                          ▼             before permitAll)
                              AuthService (B-01: rotation, reuse detection,
                                          family revoke, P4.7-02 lock)

   P5-01 CORS allow-list ──► CorsFilter refuses other origins (403), and
                             the only origin that passes the header's preflight
   P5-02 (this note)     ──► P5-04: fetch(credentials: 'include') + header,
                             refresh on page load, one refresh at a time
```

```mermaid
flowchart LR
    P501[P5-01 CORS allow-list] --> P502[P5-02 refresh cookie + CSRF header]
    B01[B-01 refresh tokens] --> P502
    P502 --> P504[P5-04 API client: credentials include, header, refresh on load]
    P502 --> P506[P5-06 CSP and security headers]
```

---

## 9. 建議的下一步

1. **實作（下一個 P-task）：** P5-03 前端骨架（`frontend/`：框架與建置工具、CI job、Dependabot `npm`）——導師寫、你審。真正用到這張 cookie 的是 P5-04：`fetch` 要 `credentials: 'include'`、每次 refresh／logout 帶 `X-CSRF-Protection`、頁面載入先 refresh。
2. **閱讀：** OWASP Cross-Site Request Forgery Prevention Cheat Sheet〈Employing Custom Request Headers for AJAX/API〉；MDN〈Set-Cookie〉的 Cookie prefixes 一節。
3. **思考：** 前端同時開兩個分頁，兩邊都在頁面載入時呼叫 refresh——同一張 cookie 送出兩次，第二次會被當成重複使用、整個登入撤銷。P5-04 要怎麼讓「同一時間只有一個 refresh」？（提示：Web Locks API。）

---

## 附錄：查證紀錄

- **版本：** Spring Boot 4.1、spring-web 7.0.11、springdoc 3.1.1、curl 8.24.0。
- **導師查證：**
  - `@CookieValue(required = false)`：沒帶 → `null`、空值 → `""`、兩個同名取第一個；必填時缺少 → `MissingRequestCookieException` 400（scratchpad 實測）。
  - curl 8.24 對 `http://127.0.0.1`、`http://localhost` 也接受並送回 `__Host-`／`Secure` cookie（scratchpad 實測），所以 smoke 走 http 不受影響。
  - `ResponseCookie.from("a","b").path("/").maxAge(Duration.ofMillis(400))` → `a=b; Path=/; Max-Age=0; Expires=Thu, 01 Jan 1970 00:00:00 GMT`（單檔 Java 實跑）。
  - smoke 新版先在另取名的 compose project（port 8089、獨立 volume 與 image 名）跑 10/10；經過 nginx：沒帶 header 的 login → 401，Set-Cookie 屬性完整（`Path=/; Max-Age=604800; Expires=…; Secure; HttpOnly; SameSite=Strict`），沒登出時明送 token 的 refresh → 200。
  - 跨來源的實際請求（2026-12-15，scratchpad 複本的整合測試，名單只有 `url-app`）：`POST /api/auth/logout`＋cookie——blog 不帶 header → 403 `Invalid CORS request`、blog 帶 header → 403、`Origin: null` → 403、沒有 `Origin`＋header → 204、`url-app`＋header → 204、沒有 `Origin` 也沒 header → 401；blog 用表單 Content-Type 打 refresh → 403。原因：`DefaultCorsProcessor.handleInternal` 對不允許的來源 `rejectRequest`，`CorsFilter` 在 `!isValid` 時不往下呼叫 chain。
  - §7 的位置（2026-12-15）：`SecurityConfig.java` 75（`http.cors`）、76（`.csrf(…disable)`）、89–91（header 規則）、115（`setAllowedOrigins`）、123（`/api/**`）；`AuthController.java` 186（`.sameSite`）；`application.yaml` 125；`docker-compose.prod.yaml` 15；`.env.example` 19。
- **學習者實測：** 本機 `docker compose up -d --build --wait` 後 `scripts/smoke.sh` 10/10；各 Step 的紅燈實驗（見 §2–§5）。導師重跑 `./gradlew check`：374 綠。

---

*此筆記由 Backend Tutor（Socratic Teaching Session）生成。*
