# 📚 學習筆記：把 refresh token 搬進 cookie

> **學習日期：** 2026-12-13 – 2026-12-14
> **涵蓋主題：** P5-02：Set-Cookie 在哪一層組、cookie 的名字與前綴、`Max-Age`、自訂 header 擋 CSRF（名字、放哪、哪些端點）、沒帶 cookie 時的回應、`ResponseCookie`／`@CookieValue`、OpenAPI 描述 header 與 cookie、smoke 腳本改用 cookie 檔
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
7. [主題關聯圖](#7-主題關聯圖)
8. [建議的下一步](#8-建議的下一步)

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

---

## 1. Step 1：七個決策

---

**核心概念**
refresh token 離開 JSON body、改放 `HttpOnly` cookie 後，瀏覽器會**自動**帶上它——這帶來兩個新威脅：別的子網域**寫**一個假 cookie（tossing），和別的網站讓瀏覽器**送出**真 cookie（CSRF）。前者靠 `__Host-` 前綴擋，後者靠自訂 header 擋。

**運作原理**
- **兩個同名 cookie 時伺服器讀哪個**：瀏覽器把 Path 較長的排前面；Spring 的 `@CookieValue` 拿第一個名字相符的（`WebUtils.getCookie`）。所以被攻破的 `blog.sanzero.me` 寫 `refresh_token=X; Domain=sanzero.me; Path=/api/auth/refresh`，伺服器就讀到 X。`SameSite=Strict` 不擋：`url-app` 和 `url` 同屬 `sanzero.me`，是同一個 site。
- **`__Secure-` vs `__Host-`**：`__Secure-` 只要求 `Secure`＋從 https 寫入——blog 也是 https，照樣過。`__Host-` 再加上「不准 `Domain`、`Path` 必須是 `/`」→ blog 寫的不是被丟掉，就是只送回 blog；一台主機同名只有一個 cookie。
- **CSRF**：改完後 refresh／logout 沒有 JSON body，沒東西逼出預檢；blog 的自動表單就能讓瀏覽器帶著 cookie 送出（`__Host-` 管「誰能寫」，不管「誰能讓瀏覽器送」）。blog 讀不到回應，但副作用（換新撞上前端 → 重放 → 整個登入撤銷；logout → 直接登出）已經發生。自訂 header：表單送不出，`fetch` 帶了就先預檢 → 被 allow-list 擋。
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

## 7. 主題關聯圖

```
              login ──Set-Cookie──► browser cookie store (HttpOnly, __Host-)
                │                         │ sent by the browser itself
   body: accessToken only                 ▼
   (JS memory, 15 min)          refresh / logout  ◄── needs X-CSRF-Protection
                                          │            (SecurityConfig rule,
                                          ▼             before permitAll)
                              AuthService (B-01: rotation, reuse detection,
                                          family revoke, P4.7-02 lock)

   P5-01 CORS allow-list ──► the only origin that passes the header's preflight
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

## 8. 建議的下一步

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
- **學習者實測：** 本機 `docker compose up -d --build --wait` 後 `scripts/smoke.sh` 10/10；各 Step 的紅燈實驗（見 §2–§5）。導師重跑 `./gradlew check`：374 綠。

---

*此筆記由 Backend Tutor（Socratic Teaching Session）生成。*
