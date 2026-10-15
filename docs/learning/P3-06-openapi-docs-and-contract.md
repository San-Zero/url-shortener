# 📚 學習筆記：SpringDoc OpenAPI：文件從程式碼長出來，但只看得到程式碼願意說的部分

> **學習日期：** 2026-10-13 – 2026-10-16
> **涵蓋主題：** P3-06（SpringDoc OpenAPI → Swagger UI）、code-first 文件的生成方式與盲點、程式碼／測試／文件的契約分工、
> API 文件的暴露決策（給誰看、單一開關、fail closed）、巧合擋下、OpenAPI security 的「全域＋排除」、
> `@ResponseStatus` 當成唯一來源、`@ApiResponse` 的兩個靜默陷阱、302 的文件寫法與瀏覽器限制、只釘「壞了不會有人叫」的測試
> **學習者程度：** Intermediate（用過 Python FastAPI 自動產生的 Swagger UI；沒在 Spring 寫過 OpenAPI／Swagger）。
>
> **驗證環境：** Java 21 / Spring Boot 3.5.11 / Spring Security 6.5.8 / spring-test 6.2.16 / springdoc-openapi 2.8.17 /
> swagger-annotations 2.2.47 / swagger-ui 5.32.2。文中的原始碼行號都由導師下載 sources jar 查證（springdoc 的 `GenericResponseService`、
> `SecurityService`、`OpenAPIService`；spring-test 的 `JsonPathExpectationsHelper`）。
>
> **成果：** commits `f7fde21`、`334493a`、`fe49daf`、`6593454`、`57b664f`；`./gradlew check` 通過：97 個測試全綠（P3-05 結束時 89）、
> `spotlessCheck`、JaCoCo 行覆蓋率 87.0%（分支 70.5%）

---

## 目錄
1. [code-first：springdoc 從程式碼看得到什麼](#1-code-firstspringdoc-從程式碼看得到什麼)
2. [給誰看：預設關、dev 開、單一開關](#2-給誰看預設關dev-開單一開關)
3. [鎖頭：全域規則＋公開例外](#3-鎖頭全域規則公開例外)
4. [逐個 endpoint 宣告回應：單一來源與會說謊的手寫文件](#4-逐個-endpoint-宣告回應單一來源與會說謊的手寫文件)
5. [302 與 Try it out：瀏覽器看不到轉址](#5-302-與-try-it-out瀏覽器看不到轉址)
6. [測試：只釘「壞了不會有人叫」的承諾](#6-測試只釘壞了不會有人叫的承諾)
7. [實作與驗收](#7-實作與驗收)
8. [主題關聯圖](#8-主題關聯圖)
9. [建議的下一步](#9-建議的下一步)

---

## 1. code-first：springdoc 從程式碼看得到什麼

---

**核心概念**
springdoc 在啟動後用**反射**掃過每個 controller 方法，把 annotation 和型別翻成 OpenAPI JSON（`/v3/api-docs`），
Swagger UI 再把那份 JSON 畫成網頁。它只讀**宣告**，不執行、也不看方法本體。
這和 FastAPI 一樣是 code-first：FastAPI 讀 decorator 與 type hint，springdoc 讀 annotation 與 Java 型別。

**運作原理**

| 看得到（宣告） | 看不到（執行時才知道） |
|---|---|
| `@PostMapping` 的 method、path | 方法本體裡的 `ResponseEntity.status(CREATED)` → 文件寫 **200**（①） |
| `@RequestBody` 的型別 → request schema | service 裡丟的 `RuntimeException` 子類別（不用寫 `throws`） |
| 回傳型別 → response schema | 沒有 `@ResponseStatus` 的 `@ExceptionHandler` → **一個錯誤都不列**（②） |
| `@ResponseStatus` → 成功的 status code | Security filter 回的 401（根本不經過 controller） |
| `@NotBlank`、`@Email`、`@Size`、`@Pattern` → schema 限制 | 自訂的 `@SafeUrl`（springdoc 不認得） |

- ①② 是導師先讀 `GenericResponseService` 預測、學習者在 Step 2 用 `jq` 實測：`POST /api/urls` 的 `responses` keys 只有 `["200"]`。
- ② 的細節（`:669-679`）：handler 沒有 `@ResponseStatus` 時 `evaluateResponseStatus(..., isGeneric=true)` 回 `null`，所以不列。
  **加了反而更糟**：`RuntimeException`／catch-all `Exception` 的 handler 會被當成 global，**掛到每一個 endpoint**（`:861-865`）。
  只有 checked exception 加上 `throws` 才能縮小範圍（`:847-853`）。本專案的例外全是 unchecked → 錯誤回應只能逐個 endpoint 手寫（§4）。
- 學習者正確答出：400／409 在 `GlobalExceptionHandler` 產生、401 在 security filter；自訂例外都繼承 `RuntimeException`，springdoc 看不到。

**契約分工：誰是真實來源？**

| 角色 | 是什麼 | 會不會漂移 |
|---|---|---|
| 程式碼 | **現在**的行為 | ── |
| 測試（`jsonPath`、`status()`） | **承諾**：改壞了會紅 | 不會（守住契約的是它） |
| 文件 | **說明**：給別人讀 | 生成的部分不漂移，但守不住契約；手寫的 `@ApiResponse` 會漂移 |

- 學習者首答「程式碼才是真實來源」——只對一半。DTO 欄位改名時，程式碼和生成的文件會**一起錯**，兩者都不會叫；
  只有 P3-03 的 `jsonPath` 測試會紅。程式碼是「現在」，測試才是「承諾」。
- 這也是 design-first（先寫 OpenAPI 規格、再生成程式碼）存在的理由：讓規格成為承諾。本專案選 code-first，承諾交給測試。

**設計權衡**

| 優點 | 缺點 |
|---|---|
| 零維護：加 endpoint、改 DTO，文件自動跟上 | 只看得到宣告；錯誤回應、status、語意都要手寫補上 |
| 文件和程式碼的「形狀」永遠一致 | 一致不等於正確：程式碼寫錯，文件跟著錯 |

**常見誤解**
- ❌ 誤解：文件是從程式碼產生的，所以文件一定反映實際行為。
- ✅ 正解：它反映的是**宣告**。方法本體決定的 status、service 丟的例外、filter 回的 401，文件全都看不到。

**一句話記憶法**
> springdoc 看的是你的履歷，不是你的工作表現——履歷上沒寫的，它一律不知道。

---

## 2. 給誰看：預設關、dev 開、單一開關

---

**核心概念**
API 文件等於一張完整的攻擊面地圖。和 P3-05 的 actuator 一樣，先問「給誰看」，再決定放哪裡、預設開不開。

**運作原理**

| 選項 | 內容 | 結論 |
|---|---|---|
| A | 所有環境都在 8080 公開 | 正式環境外洩地圖 |
| B | 跟 actuator 一樣放 8081 | Try it out 會跨來源 |
| B1 | B ＋ CORS 設定 | 多一套 CORS 設定要維護 |
| **C** | **預設關、`dev` profile 開、掛 8080** | ✅ 學習者拍板 |

- 學習者先選 B（「跟 actuator 一樣只給內部的人看」），學到 CORS 後在 B1 與 C 之間猶豫，最後選 C。
  理由（原話）：**「忘了開 dev 只是本機看不到文件，不會在正式環境外洩」**——P3-04「預設安全」原則的直接套用。
- 為什麼 B 會跨來源：springdoc 在 management port 上時，把 `servers` 設成主程式的 port（2.8.17 `AbstractOpenApiResource:1446-1458`）
  → 頁面在 8081、API 在 8080 → 跨來源。本專案沒有 CORS 設定，Spring Security 只在有 `UrlBasedCorsConfigurationSource` bean 時
  才自動套 CORS（6.5.8 `HttpSecurityConfiguration:136-140`）→ preflight 被 401 擋下。
- **升級觸發：** 出現學習者以外的 API 使用者（別人寫前端），或 P4-06 部署後要給面試官看 → 重評 B1／A。

**單一開關，兩個讀者**
- `springdoc.api-docs.enabled: false` 一個開關就關掉整個 springdoc（含 Swagger UI）。
- `SecurityConfig` 讀**同一個開關**決定要不要放行：開關是唯一的真實來源，不會出現「springdoc 關了、放行規則還開著」。
- `@Value` 的預設值刻意寫 `false`：yaml 少了那一行時 **fail closed**。springdoc 自己的預設是開（`matchIfMissing = true`），兩者刻意不同。

**巧合擋下（P3-05 §4 巧合放行的反面）**
- 還沒加放行規則時，學習者預測四個 docs URL 都 401，並自己指出「#1 有點不符合 pattern」：
  `/swagger-ui.html` 是單段路徑，但 `.` 不在 short code 的字元集 `[a-zA-Z0-9_-]` 裡，所以沒被 redirect 規則放過。
  它是被「字元集剛好不含 `.`」擋下的，不是被設計擋下的 → 要寫明確的規則，不能依賴巧合。

**實際應用**
```java
// 📍 Where: infrastructure/security/SecurityConfig.java（commit 334493a）
// 🎯 Why: 只在 springdoc 開著時放行 docs 路徑，而且只放 GET
// ⚠️ What to notice: 預設 false＝fail closed；沒有 HttpMethod.GET 的話，POST /v3/api-docs → 405 → catch-all → 500

// 預設 false：yaml 少了這行時 fail closed（springdoc 自己的預設是開，兩者刻意不同）
@Value("${springdoc.api-docs.enabled:false}")
private boolean apiDocsEnabled;

.authorizeHttpRequests(auth -> {
    if (apiDocsEnabled) {
        auth.requestMatchers(HttpMethod.GET, "/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html")
                .permitAll();
    }
    // ...actuator、redirect、/api/auth/** 的規則
    auth.anyRequest().authenticated();
})
```

- 學習者答對「永遠放行 vs 條件放行」：(a) 永遠放行 → 正式環境匿名打 `/v3/api-docs` → springdoc 關著、沒有 handler
  → `NoResourceFoundException` → catch-all → **500**；(b) 條件放行 → **401**。之後用 token 實測預設 profile：500，與預測一致。
- 學習者第一版漏了 `HttpMethod.GET`，review 後補上。
- 依賴選 `springdoc-openapi-starter-webmvc-ui`（＝ `webmvc-api` ＋ Swagger UI webjar）。版本線：2.8.x 對 Boot 3，3.x 是 Boot 4。

**設計權衡**

| 優點 | 缺點 |
|---|---|
| 正式環境預設不公開，忘了設定的後果是「看不到」而不是「外洩」 | 正式環境沒有文件；給別人用時要重評 |
| 同源，Try it out 不需要 CORS | 文件和 API 在同一個 port，靠 profile 而不是網路隔離 |

**常見誤解**
- ❌ 誤解：跟 actuator 一樣放 8081 最安全。
- ✅ 正解：「給誰看」的答案不同。actuator 給維運和平台；docs 給開發者在瀏覽器裡 Try it out，跨 port 就跨來源。

**一句話記憶法**
> 預設關、少一行也關：忘記的代價應該是「看不到」，不是「被看到」。

---

## 3. 鎖頭：全域規則＋公開例外

---

**核心概念**
OpenAPI 的 `security` 和 `SecurityConfig` 是同一種結構：**一條全域規則，加上少數公開的例外**。
規則寫在最上層，例外寫在各個 operation 上。

**運作原理**

| | `SecurityConfig` | OpenAPI 文件 |
|---|---|---|
| 規則 | `anyRequest().authenticated()` | 最上層 `security: [{"bearerAuth": []}]`（`addSecurityItem`） |
| 例外 | 一條條 `permitAll()` | 公開 operation 上的 `security: []`（空的 `@SecurityRequirements`） |

- 學習者首答「逐個加入」（每個受保護的 endpoint 各自標鎖頭）——已糾正：`SecurityConfig` 逐條列的是**公開的例外**，
  預設在 `anyRequest()`。文件要用同樣的結構，新加的 endpoint 才會預設上鎖（fail closed）。
- 空的 `@SecurityRequirements` 標在**方法上**，不標在 class 上：`AuthController` 日後若加受保護的 endpoint，不會被誤標成公開。
- 不另外宣告 401：本專案的 401 沒有 body（entry point 只設 status＋`WWW-Authenticate`），鎖頭本身就代表 401。

**`[]` 和 `null` 不一樣**

| `jq` 結果 | 意思 |
|---|---|
| `login` 的 `security` 是 `[]` | **明確宣告不需要認證**，覆蓋全域規則 |
| `/api/urls` 的 `security` 是 `null` | 沒有自己的欄位，**沿用**最上層的全域規則 |

這個差別在測試時很重要：斷言寫成「空的或 null」的話，下面那個單數 annotation 的 bug 照樣綠燈（§6）。

**🔴 地雷（學習者實際踩到）：單數 `@SecurityRequirement` 編譯得過、靜默無效**
- 學習者第一版用了單數、不帶參數的 `@SecurityRequirement`，結果 Swagger UI 上**所有** endpoint 都有鎖頭。
- 機制：單數的 `name()` 預設是 `""`（swagger-annotations 2.2.47 `:35`）。springdoc 找到它後，因為 name 是空白就 `continue`
  （`SecurityService:206-207`）；但陣列長度是 1 不是 0，所以不會走 `setSecurity(emptyList)`（`OpenAPIService:381-383`）
  → 全域鎖頭照套。要用**複數** `@SecurityRequirements`（`value() default {}`）。

**實際應用**
```java
// 📍 Where: infrastructure/config/OpenApiConfig.java（commit fe49daf）
// 🎯 Why: 定義 bearer scheme，並把它設成全域規則
// ⚠️ What to notice: import 是 io.swagger.v3.oas.models.*（model），controller 上用的是 ...oas.annotations.*（annotation）
@Bean
public OpenAPI openAPI() {
    return new OpenAPI()
            .info(new Info().title("URL Shortener API").version("v1"))
            .components(new Components()
                    .addSecuritySchemes(BEARER_AUTH, new SecurityScheme()
                            .type(SecurityScheme.Type.HTTP).scheme("bearer").bearerFormat("JWT")))
            .addSecurityItem(new SecurityRequirement().addList(BEARER_AUTH));
}

// 📍 Where: interfaces/rest/AuthController.java、RedirectController.java
@SecurityRequirements // 空的 = 排除全域的 bearer 要求（這個 endpoint 公開）
@PostMapping("/login")
```

**設計權衡**

| 優點 | 缺點 |
|---|---|
| 新 endpoint 預設上鎖，和 `SecurityConfig` 同構 | 文件的公開清單和 `SecurityConfig` 的公開清單是兩份，要手動同步 |
| 公開的 endpoint 一眼可見（只有三個有標） | 標錯（單數）不會報錯，只能靠測試抓 |

**常見誤解**
- ❌ 誤解：受保護的 endpoint 逐個加鎖頭。
- ✅ 正解：全域上鎖，公開的才標例外——和 `anyRequest().authenticated()` 一樣，忘了標的後果是「多一把鎖」而不是「少一把」。

**一句話記憶法**
> 文件的鎖頭和 `SecurityConfig` 照同一張藍圖蓋：規則在外層，例外逐條列。

---

## 4. 逐個 endpoint 宣告回應：單一來源與會說謊的手寫文件

---

**核心概念**
錯誤回應只能手寫（§1 ②），而手寫的文件可能和實際行為不一致，編譯器和測試都抓不到。
能交給 annotation 的就交給 annotation，讓它同時是執行期和文件的唯一來源；只有真的看不到的，才用 `@ApiResponse` 補。

**運作原理**

**4a：讓 `@ResponseStatus` 成為唯一來源**
- `ResponseEntity.status(CREATED).body(x)` → `@ResponseStatus(HttpStatus.CREATED)` ＋ 直接回傳 DTO。
  執行期的 201 和文件的 201 現在來自同一行；被刪掉時 `UrlControllerTest`、`SecurityRoutingIntegrationTest` 會紅。
- 同時有 `@ResponseStatus` 和 `ResponseEntity.status(...)` 時，執行期以 `ResponseEntity` 為準 → 兩個來源，遲早不一致。

**③ 寫了 `@ApiResponse`，成功回應就消失**
- 導師先讀 `GenericResponseService:464-480` 預測，學習者實驗確認：`login` 只加了 401 的 `@ApiResponse`，文件上**只剩 401**。
- 機制：只要有明確的 `@ApiResponse`，springdoc 就進入「你自己寫」的分支，只在方法有 `@ResponseStatus` 時才把成功碼補回去（`:474`）。
- 修法：`login`、stats 也加 `@ResponseStatus(HttpStatus.OK)`。執行期它是多餘的（200 本來就是預設），所以加註解說明，免得被當成多餘的刪掉。

**🔴 地雷（學習者實際踩到）：`@ApiResponse` 不寫 `content`，springdoc 拿方法回傳型別補上**
- 401 的 Example Value 變成 `{accessToken, refreshToken}`（`LoginResponse`）——文件在說「密碼錯也會拿到 token」。
- 機制：`content == null` 時 `buildContent(...)` 用方法的回傳型別（`:604-607`）。這個預設值是為成功回應設計的，卻套到了每一個錯誤回應上。
- 修法：錯誤回應一律寫 `content = @Content(schema = @Schema(implementation = ErrorResponse.class))`。
  `ErrorResponse` 和 controller 同 package，不需要 import；IDE 若跳出 `org.springframework.web.ErrorResponse`（Spring 同名 interface）不要選。
  `Content`／`Schema` 選 `io.swagger.v3.oas.annotations.media.*`，不要選 `...models.media.*`（和 §3 是同一類陷阱）。
- 學習者這題說「不知道要怎麼處理」→ 導師直接給答案。

**最終的回應表**（要追 `GlobalExceptionHandler` 和各 service 的 `throw new` 才填得出來）

| endpoint | 成功 | 業務錯誤（`@ApiResponse`，body 是 `ErrorResponse`） |
|---|---|---|
| `POST /api/urls` | 201 | 400（`VALIDATION_ERROR`／`INVALID_ALIAS`／`MALFORMED_JSON`）、409 `DUPLICATE_ALIAS` |
| `POST /api/auth/register` | 201 | 400、409 `DUPLICATE_EMAIL` |
| `POST /api/auth/login` | 200 | 400、401 `INVALID_CREDENTIALS` |
| `GET /{shortCode}` | 302 ＋ `Location` | 404 `URL_NOT_FOUND`、410 `URL_EXPIRED` |
| `GET /api/urls/{code}/stats` | 200 | 403 `ACCESS_DENIED`、404 |

- 規律：**參數有 `@Valid @RequestBody` 的 endpoint 一定可能回 400**（學習者第一次填表時 register、login 都漏了）。
- 410 藏在 `UrlService.findAndCache`：cache miss 時才檢查 `isExpired()`（學習者漏了）。
- 受保護 endpoint 被 filter 擋下的 401 不寫（鎖頭代表它）；500 不寫（catch-all，待 P4-03）。
- stats 的 `@Operation` description 寫明 JSON 本身看不出的語意：點擊是 best-effort 非同步寫入；每日 bucket 以 UTC 切、含今天在內的最近 7 天。

**`login` 的 401 和 filter 的 401：同一個數字，兩份契約**（學習者跳過，導師直接給答案）

| | `login` 的 401 | filter 的 401 |
|---|---|---|
| 產生者 | `GlobalExceptionHandler`（`InvalidCredentialsException`） | Security entry point |
| body | `ErrorResponse` | 沒有，只有 `WWW-Authenticate: Bearer` |
| 意思 | 帳號或密碼錯 | 沒帶 token 或 token 無效 |
| client 該做的事 | 顯示「密碼錯誤」 | 換 token 或導去登入頁 |
| 文件 | `login` 沒有鎖頭 → 必須寫 `@ApiResponse` | 鎖頭代表它 |

前端常見 bug：interceptor 寫「收到 401 就導去登入頁」，使用者在登入頁輸錯密碼，畫面被重新導向，錯誤訊息消失。

**實際應用**
```java
// 📍 Where: interfaces/rest/AuthController.java（commit 6593454）
// 🎯 Why: 成功碼交給 @ResponseStatus，錯誤碼與 body 型別手寫
// ⚠️ What to notice: 少了 @ResponseStatus，200 會從文件消失；少了 content，401 的範例會變成 LoginResponse
@ResponseStatus(HttpStatus.OK) // 執行期本來就是 200；有 @ApiResponse 時不寫，springdoc 會把 200 從文件拿掉
@ApiResponse(
        responseCode = "400",
        description = "無效的請求，缺少必要欄位或格式錯誤",
        content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
@ApiResponse(
        responseCode = "401",
        description = "帳號或密碼錯誤",
        content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
@SecurityRequirements // 空的 = 排除全域的 bearer 要求（這個 endpoint 公開）
@PostMapping("/login")
public LoginResponse login(@Valid @RequestBody LoginRequest request) { ... }
```

**手寫文件會說謊——本課的實例**
- `register` 的「帳號已存在」第一版寫成 **400**（實為 409 `DUPLICATE_EMAIL`）。
- `POST /api/urls` 的 400 描述只寫「無效的自訂別名」（實際有三種來源）；提醒兩次未改，最後由導師應學習者要求補上。
- stats 漏了 403；由導師應學習者要求補上。
- 三個都能編譯、所有測試綠燈。這就是 §1「文件＝說明，不是承諾」。

**設計權衡**

| 優點 | 缺點 |
|---|---|
| 成功碼只有一個來源，執行期測試順便守住文件 | `@ResponseStatus(OK)` 看起來多餘，要靠註解保護 |
| 錯誤回應有正確的 body 型別與 `error` 代碼說明 | 每個 endpoint 重複 `content = ...`；手寫的部分會漂移 |

**常見誤解**
- ❌ 誤解：加一個 `@ApiResponse` 只會「多一個」回應。
- ✅ 正解：它會把 springdoc 切到「你自己寫」的模式——成功碼不見（除非有 `@ResponseStatus`），body 被自動填成成功的型別（除非寫 `content`）。

**一句話記憶法**
> 寫了第一個 `@ApiResponse`，springdoc 就把筆交給你：沒寫的成功碼不幫你補，沒寫的 body 亂幫你補。

---

## 5. 302 與 Try it out：瀏覽器看不到轉址

---

**核心概念**
302 回應唯一重要的東西是 `Location` header。`@ResponseStatus` 只能說出數字，說不出 header，所以 302 要用明確的 `@ApiResponse` 描述。

**運作原理**
- redirect 回傳 `ResponseEntity<Void>`：執行期的 302 來自 `ResponseEntity.status(FOUND)`。再加 `@ResponseStatus(FOUND)` 對執行期毫無作用，
  只是第二個來源——哪天方法本體改成 301，annotation 還寫著 302。所以拿掉，改寫 `@ApiResponse(responseCode = "302", headers = @Header(...))`。
- 302 不寫 `content` 也正確：springdoc 的 `isVoid`（`:687-694`）會拆開 `ResponseEntity<Void>`，看到 `Void` 就不補 body。
  和 §4 的陷阱是同一個「自動補」機制，這次結果剛好是對的。
- 對照 `login`、`register`：它們直接回傳 DTO，`@ResponseStatus` **是**執行期唯一的來源，所以保留。

**Try it out → `Failed to fetch`**
- 學習者對存在的 short code 按 Execute，得到 `Failed to fetch`，code 欄顯示 `Undocumented`。
- 機制：Swagger UI 用 `fetch()`，預設 `redirect: "follow"` → 瀏覽器自動去請求 `Location` 指向的外站
  → 外站沒有給 `localhost:8080` 的 `Access-Control-Allow-Origin` → CORS 擋下 → `fetch` 丟 `TypeError`。
  Swagger UI 列出的三個「Possible Reasons」是寫死的通用清單，不是診斷。
- JS **永遠看不到 302 本身**：就算改用 `redirect: "manual"`，拿到的也只是 `opaqueredirect`（status 0、沒有 header），規範刻意不讓 JS 讀轉址資訊。
- 伺服器端其實成功了：回了 302，`ClickService.record` 也被呼叫（點擊有記錄）。DevTools 的 Network 看得到 302，JS 看不到。
- 這個限制寫進 `@Operation` 的 description，讀文件的人也會踩到；驗證請用 `curl -i`（不加 `-L`）。

**實際應用**
```java
// 📍 Where: interfaces/rest/RedirectController.java（commit 6593454）
// 🎯 Why: 302 的價值在 Location，只有 @ApiResponse 描述得出 header
// ⚠️ What to notice: 沒有 @ResponseStatus（ResponseEntity 才是執行期來源）；302 不寫 content（Void → 不補 body）
@ApiResponse(
        responseCode = "302",
        description = "轉址到原始網址",
        headers = @Header(name = "Location", description = "原始網址", schema = @Schema(type = "string", format = "uri")))
@ApiResponse(responseCode = "410", description = "短網址已過期",
        content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
@ApiResponse(responseCode = "404", description = "短網址不存在",
        content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
@Operation(summary = "短網址轉址",
        description = "瀏覽器會自動跟隨 302，Swagger UI 的 Try it out 因此顯示 Failed to fetch；請用 `curl -i` 驗證。")
@SecurityRequirements // 空的 = 排除全域的 bearer 要求（這個 endpoint 公開）
@GetMapping("/{shortCode:" + "${app.short-code.pattern}" + "}")
public ResponseEntity<Void> redirectToOriginal(...) { ... }
```

**設計權衡**

| 優點 | 缺點 |
|---|---|
| 文件說清楚 302 的唯一重點（`Location`） | 302 在文件和執行期各寫一次，手寫的那份會漂移（`RedirectControllerTest` 守執行期） |
| 把瀏覽器限制寫進文件，省下讀者的除錯時間 | Try it out 對這個 endpoint 永遠無效 |

**常見誤解**
- ❌ 誤解：`Failed to fetch` 代表伺服器出錯了。
- ✅ 正解：伺服器已經回了 302；失敗的是瀏覽器跟隨轉址後的跨來源請求。

**一句話記憶法**
> 302 是寫給瀏覽器的便條，瀏覽器讀完就照做，不會先拿給 JS 看。

---

## 6. 測試：只釘「壞了不會有人叫」的承諾

---

**核心概念**
文件不是承諾（§1），但文件裡有幾件事一旦壞掉，編譯器、執行期測試、使用者都不會發現。測試只釘那幾件事，
不把所有 annotation 再抄一遍。

**運作原理**

| # | 承諾 | 壞掉的方式 | 放在哪 |
|---|---|---|---|
| A | 預設 property 下匿名 `GET /v3/api-docs` → 401；開關打開 → 200 | 有人拿掉 `if (apiDocsEnabled)` 或改了 yaml | 預設：`SecurityRoutingIntegrationTest`；開啟：`ApiDocsIntegrationTest` |
| B | `register`、`login`、`/{shortCode}` 的 `security` 恰好是 `[]` | 單數 `@SecurityRequirement`：編譯得過、靜默無效 | `ApiDocsIntegrationTest` |
| 規則 | 最上層有 `bearerAuth`；`/api/urls` 沒有自己的 `security` | 刪掉 `addSecurityItem` → 鎖頭全消失，B 照樣綠 | `ApiDocsIntegrationTest` |
| C | `login`、stats 的 `responses` 有 `200` | 刪掉 `@ResponseStatus(OK)` → 執行期還是 200，測試全綠，文件少了 200 | `ApiDocsIntegrationTest` |

- **開開關用 `@TestPropertySource`，不用 `@ActiveProfiles("dev")`**（學習者答對，導師補理由）：dev profile 還會帶進純文字 console log、
  洩漏 PII 的 Hibernate bind logger、correlation pattern。測試要釘的是「這一個開關 → 這些行為」。代價：property 不同 → 多一個 Spring context。
- MockMvc 就夠：`/v3/api-docs` 在主 context 的 `DispatcherServlet` 上（對照 P3-05 的 8081 必須 `RANDOM_PORT`）。
- **201 不測**：`createShortUrl`、`register` 的 `@ResponseStatus(CREATED)` 是執行期唯一的來源，被刪掉時執行期測試就紅。
  學習者原本舉的例子（「傳的是 201、文件寫 200」）在 4a 之後已經不可能發生；真正會靜默分歧的是 C。
- **不斷言完整的 key 集合**（例如 `["200","400","401"]`）：那只是把 annotation 再抄一遍（change-detector），每次合理修改文件都會紅，卻沒防住任何靜默的失敗。

**jsonPath 的細節**
- key 含有 `/`、`{`、`}` → 用中括號：`$.paths['/api/auth/login'].post.security`。
- `jsonPath(expression, args...)` 會用 `String.format` 填參數，配 `@CsvSource` 傳 path 和 method（`register`／`login` 是 `post`、redirect 是 `get`，只用 `@ValueSource` 不夠）。
- `responses['200']` 一定要加引號：`responses[200]` 會被當成陣列索引。
- B 要 `isArray()` ＋ `isEmpty()` 兩個都寫：

| 實際值 | `isArray()` | `isEmpty()` |
|---|---|---|
| `[]`（正確） | ✅ | ✅ |
| 欄位不存在（單數 annotation） | ❌ | ❌ |
| `[{"bearerAuth":[]}]` | ✅ | ❌ |
| `{}`、`""` | ❌ | ✅ |

  欄位不存在時會失敗，因為 spring-test 6.2.16 的 `evaluateJsonPath` 找不到路徑就直接丟 `AssertionError`，不會當成「空的」。
- 規則測試的 `$.security[0].bearerAuth` 值是 `[]`，但它是確定路徑，`exists()` 只檢查非 null（`assertExistsAndReturn`）；
  `doesNotExist()` 遇到找不到的路徑直接通過。

**實際應用**
```java
// 📍 Where: backend/src/test/java/.../integration/ApiDocsIntegrationTest.java（commit 57b664f）
// 🎯 Why: 釘住 B、規則、C 三個「壞了不會有人叫」的承諾
// ⚠️ What to notice: 不帶 token 打 /v3/api-docs，本身就在驗「開啟時匿名可讀」
@AutoConfigureMockMvc
@TestPropertySource(properties = {"springdoc.api-docs.enabled=true"})
public class ApiDocsIntegrationTest extends IntegrationTestBase {

    @Test
    void protectedEndpoint_shouldInheritGlobalBearerAuth() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                // 規則還在：全域要求 bearerAuth
                .andExpect(jsonPath("$.security[0].bearerAuth").exists())
                // 受保護的 endpoint 沒有自己蓋掉規則（全域＋排除：只有公開的才標）
                .andExpect(jsonPath("$.paths['/api/urls'].post.security").doesNotExist());
    }

    @ParameterizedTest
    @CsvSource({"/api/auth/register, post", "/api/auth/login, post", "/{shortCode}, get"})
    void publicEndpoint_shouldOptOutOfBearerAuth(String path, String method) throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(jsonPath("$.paths['%s'].%s.security", path, method).isArray())
                .andExpect(jsonPath("$.paths['%s'].%s.security", path, method).isEmpty());
    }

    @ParameterizedTest
    @CsvSource({"/api/auth/login, post", "/api/urls/{code}/stats, get"})
    void endpointWithApiResponse_shouldStillDocument200(String path, String method) throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(jsonPath("$.paths['%s'].%s.responses['200']", path, method).exists());
    }
}
```

**紅燈實驗（學習者全部做過）**

| 測試 | 暫時的破壞 | 結果 |
|---|---|---|
| — | 註解掉 `.addSecurityItem()`，**規則測試還沒寫** | **沒有任何測試紅**——證明只測例外時，規則本身沒人守 |
| A（預設） | 拿掉 `SecurityConfig` 的 `if` | 紅，實際回 **500**（放行 → 沒有 handler → `NoResourceFoundException` → catch-all） |
| B | `login` 換回單數 `@SecurityRequirement` | 只有 login 那組紅 |
| 規則 | 註解掉 `.addSecurityItem()` | 規則測試紅，B 的三組照樣綠 |
| C | 刪掉 `login` 的 `@ResponseStatus(OK)` | C 的 login 那組紅 |

- A 紅成 500 而不是 404，是 P4-03 的 catch-all 缺陷。P4-03 修好之後會變 404——仍然 ≠ 401，測試照樣抓得到 `if` 遺失。
- 收尾時兩個實驗的痕跡留在工作區（`SecurityConfig` 的 `if` 仍被註解、`AuthController` 多了單數 import），commit 前發現並還原。

**設計權衡**

| 優點 | 缺點 |
|---|---|
| 每個斷言都對應一個真實、靜默的失敗方式，而且都看它紅過 | 文件的其他部分（描述文字、錯誤碼清單）仍然沒人守 |
| 開關用 property 覆寫，測的就是那一個開關 | 多一個 Spring context，測試變慢一點 |

**常見誤解**
- ❌ 誤解：測試要確保文件和實際行為全部一致。
- ✅ 正解：做不到也不划算（那是 contract testing 的工作）。挑出「壞了沒人會叫」的點釘住；能用單一來源消掉的分歧（201），就不用測。

**一句話記憶法**
> 測例外也要測規則：只守 `permitAll` 不守 `anyRequest`，等於只檢查後門有沒有鎖，沒檢查前門還在不在。

---

## 7. 實作與驗收

| commit | 內容 |
|---|---|
| `f7fde21` feat(docs) | `springdoc-openapi-starter-webmvc-ui:2.8.17`；`application.yaml` 預設關、`application-dev.yaml` 開 |
| `334493a` feat(security) | `SecurityConfig` 讀同一個開關，只在開啟時放行 docs 路徑的 GET（fail closed 預設） |
| `fe49daf` feat(docs) | `OpenApiConfig`（bearer scheme＋全域規則）；三個公開 endpoint 標空的 `@SecurityRequirements` |
| `6593454` feat(docs) | 四個 controller：`@ResponseStatus` 取代 `ResponseEntity.status(...)`、錯誤回應＋`ErrorResponse` schema、302＋`Location`、`@Operation` 說明 |
| `57b664f` test(docs) | `ApiDocsIntegrationTest`（7 個案例）；`SecurityRoutingIntegrationTest` 加預設 401 |

- `./gradlew check` 通過：97 個測試全綠、`spotlessCheck`、JaCoCo 行 87.0%（分支 70.5%）。
- 手動驗證：Swagger UI 載入時 Network 沒有 401；`.paths` 不含 `/livez`／`/readyz`（`springdoc.show-actuator` 預設 `false`）；
  redirect 路徑的 regex 被剝掉，顯示成 `/{shortCode}`；Try it out 打 redirect → `Failed to fetch`（§5）。
- 導師應學習者要求（「檢查並補上缺失」）直接修改了 controller：stats 補 403、`UrlController` 的 400 描述、`login`／stats 的 `@ResponseStatus(OK)` 註解、
  刪 stats 多餘的 import、補一個空格。其餘程式碼都由學習者撰寫。

**課中答錯並已修正的點（quiz-me 素材）**

- 主題 1：「程式碼才是真實來源」（只對一半，漏了「改名時程式碼與文件一起錯」）。
- 主題 2：先選 B（8081），學到 CORS 後才改選 C；Step 2 漏了 `HttpMethod.GET`。
- 主題 3：首答「逐個加入」；用了單數 `@SecurityRequirement`（自己從截圖發現所有 endpoint 都有鎖頭）。
- Step 4：
  - 填表漏了 register 的 400、login 的 400、redirect 的 410。
  - 跳過「login 的 401 和 filter 的 401 差在哪」→ 導師直接給答案。
  - 不知道 401 的 Example Value 怎麼修 → 導師直接給答案。
  - register 的 409 寫成 400；`UrlController` 的 400 描述提醒兩次未改；stats 漏 403。
- Step 5：
  - 「值得釘住的承諾」答得太籠統，舉的例子（201）在 4a 之後已被執行期測試守住。
  - **整合測試沒繼承 `IntegrationTestBase`——第三次**（P3-04、P3-05 也是）。
  - IDE 自動補錯 import：`org.hibernate.annotations.Source`。
  - 紅燈實驗做完沒還原（`SecurityConfig` 的 `if`、`AuthController` 的單數 import），commit 前被 review 抓到。
- 重複犯的錯：**`AM`／IDE 自動 stage 空殼**（`OpenApiConfig`、`ApiDocsIntegrationTest`）。
- 預測題沒有寫下預測就直接回報結果（③、Try it out）。

**答對**

- 錯誤回應的來源（`GlobalExceptionHandler`／filter）與 springdoc 為什麼看不到（unchecked、不用寫 `throws`）。
- 文件寫 200、要加 `@ResponseStatus(CREATED)`。
- 永遠放行 vs 條件放行：(a) 500、(b) 401，並用 token 實測。
- `webmvc-ui` 與 `webmvc-api` 的差別。
- `@TestPropertySource` 而不是 `@ActiveProfiles("dev")`。

**導師的錯誤與修正**

- Step 3 原本計畫用 `OpenApiCustomizer` 集中宣告 401／500，後來撤回：本專案的 401 沒有 body，鎖頭已經代表它；錯誤格式要等 P4-03。
- PROJECT-NOTES 裡的行號一度寫錯（`SecurityService:208-209` → 實為 `206-207`），已更正。

**亮點**

- 選 C 的理由自己講得出來，而且正確套用了 P3-04「預設安全」原則。
- 自己指出 `/swagger-ui.html` 「不符合 pattern」——看出了巧合擋下。
- 從 Swagger UI 截圖自己發現「所有 endpoint 都有鎖頭」，引出單數 annotation 的地雷。
- 預測四個 docs URL 都 401，並主動帶 token 分別測 dev（200）與預設（500）。
- 規則測試還沒寫時先做紅燈實驗，如實回報「沒有測試報錯」——正好證明了規則沒人守。
- 紅燈實驗全做。

---

## 8. 主題關聯圖

```
                    程式碼（現在的行為）
                          │  反射：只讀宣告
                          ▼
   springdoc ──► /v3/api-docs（文件＝說明）──► Swagger UI（dev profile、8080、同源）
      │                   ▲                              │
      │                   │ 手寫補上看不到的部分            └─ Try it out 打 302 → fetch 跟隨 → CORS（§5）
      │        ┌──────────┴───────────┐
      │   @ResponseStatus         @ApiResponse
      │   （成功碼：執行期＋文件    （錯誤碼、302＋Location：
      │    的唯一來源）             會漂移、會說謊）
      │        │                      │ 陷阱：成功碼消失（③）、body 被補成成功型別
      │        ▼                      ▼
      │   執行期測試守住          ApiDocsIntegrationTest 只守靜默失敗（B、規則、C）
      │                                       │
      ▼                                       ▼
 springdoc.api-docs.enabled ──同一個開關──► SecurityConfig（fail closed、只放 GET）
 （預設 false、dev 開）                       │
      ▲                                       ├─ 全域＋排除：anyRequest ↔ 最上層 security
      │                                       │              permitAll ↔ 空的 @SecurityRequirements
 P3-04「預設安全」                             │
 P3-05「給誰看」、巧合放行 ──► 本課：巧合擋下（/swagger-ui.html 的 `.`）
                                              │
 P3-03 jsonPath＝承諾 ◄──── 契約分工 ────► P4-03：catch-all 把 NoResourceFoundException 壓成 500
                                              （A 的紅燈是 500；ErrorResponse 搬家會動到 @Schema 的引用）
```

---

## 9. 建議的下一步

### 1. 收尾

1. 文件 commit：本筆記、`PROJECT-NOTES.md`；`analysis.md` 的 P3-06 已由學習者自己勾選。
2. **Phase 3 全部完成。** 建議在進 Phase 4 前跑一次 `phase-review`（Phase 2.5 結束時沒跑）。
3. 依慣例 push `dev`、開 `dev → main` 的 PR，CI 通過後用 merge commit 合併。

### 2. 實作（下一個 P-task）

**P4-01**：Dockerfile（multi-stage、JRE 21 slim）。開工前想好：
- 正式環境的 image 裡，`application-dev.yaml` 會不會被打包進去？profile 由誰、在哪裡決定？（本課的開關就靠「正式環境不開 dev」）
- devtools 是 `developmentOnly`，不會進 `bootJar`。P3-05 學到「dev 有一行 WARN、正式環境完全沒有」——container 裡是哪一種？

### 3. 待決定（未登記為任務）

| 項目 | 說明 |
|---|---|
| P4-03 之後 | A 的紅燈會從 500 變 404；`ErrorResponse` 搬出 `interfaces.rest` 後，controller 的 `@Schema(implementation = ErrorResponse.class)` 要補 import；統一錯誤格式後可重新考慮集中宣告 401 |
| DTO 的 `@Schema` | `application/dto` 加 swagger annotation 會讓 application 層依賴文件函式庫（六角架構的邊界問題）；`@SafeUrl` 在文件上看不出來。本課未處理 |
| 升級成 B1／A | 出現學習者以外的 API 使用者，或 P4-06 部署後要展示 |
| 錯誤描述的一致性 | `AuthController` 的 400 描述沒列 `error` 代碼，和 `UrlController` 的寫法不一致 |

### 4. 閱讀

- springdoc-openapi 官方文件：*Getting Started*、*Properties*（`springdoc.api-docs.enabled`、`show-actuator`）
- OpenAPI Specification 3.1：*Security Requirement Object*（空陣列與省略的差別）、*Response Object*（`headers`）
- MDN：*Fetch API → Response.type*（`opaqueredirect`）、*CORS*
- Martin Fowler：*Consumer-Driven Contracts*（測試成為契約的另一種做法）

### 5. 思考

> 本課的測試只守了三件「壞了沒人會叫」的事，文件的其他部分（錯誤碼清單、描述）仍可能漂移。
> 如果有一天真的有人照這份文件寫前端，你會選哪一種方式讓文件變成承諾：
> (a) 在整合測試裡，把真實回應拿去對 `/v3/api-docs` 的 schema 驗證；(b) 改成 design-first，先寫 `openapi.yaml` 再生成介面；
> (c) 讓前端團隊寫 consumer-driven contract？各自的成本落在誰身上？

---

*此筆記由 Backend Tutor（Socratic Teaching Session）生成。*
