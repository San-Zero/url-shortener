# 📚 學習筆記：全域錯誤處理——RFC 9457 Problem Details 與 filter 層

> **學習日期：** 2026-10-31 – 11-02
> **涵蓋主題：** P4-03、例外 resolver 鏈與 `ResponseEntityExceptionHandler`、RFC 9457 的 `type`／`title`／`detail`／`instance`、`about:blank` 的意思、
> 擴充欄位 `errors`、`detail` 不洩漏內部訊息（含 `cause`）、OpenAPI 文件與實際回應的分歧、filter 層（entry point／`AccessDeniedHandler`／`RateLimitFilter`）、
> error dispatch、用 mutation 驗證測試
> **學習者程度：** Intermediate（P3.6-04 做過多錯誤的驗證契約；P3-06 做過 springdoc；P2.5-01 做過 401 entry point）
>
> **驗證環境：** Spring Boot 3.5.11、spring-web／webmvc 6.2.16、spring-security-web 6.5.8、springdoc 2.8.17。
> 導師查證：resolver 順序與 `ExceptionHandlerMethodResolver` 的 ambiguous 檢查（原始碼）、`HttpEntityMethodProcessor` 自動補 `instance`（原始碼）、
> `ProblemDetailJacksonMixin` 由誰註冊（原始碼＋scratchpad 序列化實測）、springdoc 對 `ProblemDetail.class` 產生的 schema（scratchpad）、
> 403 走 error dispatch 的實際結果（scratchpad 暫加角色規則）、`RuntimeException(cause)` 的 message（jshell）、actuator 新測試的 mutation（scratchpad）。
> 學習者實測：每個 Step 的全套測試、Step 3 用 compose curl 驗 401／429。
>
> **成果：** `9453f9b` `fix(api): stop flattening framework exceptions to 500`、
> `8c4ca5b` `feat(api)!: return RFC 9457 problem details from the exception handler`、
> `33ef471` `feat(security)!: return problem details from the filter layer`、
> `539508f` `fix(api): keep the cause on duplicate exceptions`（含 actuator 新測試）＋測試註解修正（154 綠）

---

## 目錄
0. [整條線（先看這張）](#0-整條線先看這張)
1. [為什麼 404 會變成 500：resolver 鏈](#1-為什麼-404-會變成-500resolver-鏈)
2. [RFC 9457 的契約：`type` 是代碼](#2-rfc-9457-的契約type-是代碼)
3. [`detail` 只放我們自己寫的字](#3-detail-只放我們自己寫的字)
4. [OpenAPI：文件和實際回應是兩件事](#4-openapi文件和實際回應是兩件事)
5. [filter 層：`@RestControllerAdvice` 管不到的地方](#5-filter-層restcontrolleradvice-管不到的地方)
6. [403 與 error dispatch](#6-403-與-error-dispatch)
7. [測試怎麼守住契約](#7-測試怎麼守住契約)
8. [決策總表](#8-決策總表)
9. [主題關聯圖](#9-主題關聯圖)
10. [建議的下一步](#10-建議的下一步)

---

## 0. 整條線（先看這張）

| # | 現況 | 後果 | 解法 | Step |
|---|---|---|---|---|
| 1 | catch-all `@ExceptionHandler(Exception.class)` 接走框架例外 | 404／405／415 全變 500；500 也不寫 log | `extends ResponseEntityExceptionHandler`＋catch-all `log.error` | 1 `9453f9b` |
| 2 | 自創格式 `{status, error, message, fields}` | 每個 API 一套格式，client 要個別學 | RFC 9457 `ProblemDetail`，代碼放 `type` | 2 `8c4ca5b` |
| 3 | 錯誤訊息直接用 `ex.getMessage()` | 框架／Jackson 的內部訊息送給 client | `detail` 一律自己寫；500、`unreadable-body` 固定文字 | 2 |
| 4 | OpenAPI 寫 `ErrorResponse` | 文件與實際回應不符 | 文件專用 record `ProblemSchema`／`ValidationProblemSchema` | 2 |
| 5 | filter 層 401 空 body、429 純文字 | 同一個 API 三種錯誤格式 | 共用 `ProblemDetailResponseWriter` | 3 `33ef471` |
| 6 | 沒有 `AccessDeniedHandler` | 第一條角色規則一加，GET 回 Boot 預設 JSON、POST 謊報成 401 | 現在就設，呼叫同一個 writer | 3 |
| 7 | `Duplicate*Exception` 沒帶 cause | log 看不到真正的 DB 錯誤 | `(message, cause)` 建構子 | 4 |

目標格式（409 與驗證 400）：

```json
{
  "type": "/problems/duplicate-alias",
  "title": "Duplicate Alias",
  "status": 409,
  "detail": "Alias my-alias is already taken",
  "instance": "/api/urls"
}
```

```json
{
  "type": "/problems/validation-error",
  "title": "Validation Error",
  "status": 400,
  "detail": "Request validation failed",
  "instance": "/api/auth/register",
  "errors": [
    { "field": "email", "detail": "must not be blank" },
    { "field": "password", "detail": "must not be blank" }
  ]
}
```

Content-Type 是 `application/problem+json`。

---

## 1. 為什麼 404 會變成 500：resolver 鏈

---

**核心概念**
例外從 controller 丟出來之後，Spring 依序問三個 resolver「你處理得了嗎？」，第一個說可以的就決定回應。我們的 catch-all 排在最前面，而且什麼都接。

**運作原理**
- 順序（`WebMvcConfigurationSupport:1085-1091`）：`ExceptionHandlerExceptionResolver`（我們的 `@ExceptionHandler`）→ `ResponseStatusExceptionResolver` → `DefaultHandlerExceptionResolver`。
- 修之前，`GlobalExceptionHandler` 對 `NoResourceFoundException` 唯一符合的 handler 就是 `Exception.class` → 500。
- 修之後，`ResponseEntityExceptionHandler` 用 `@ExceptionHandler` 列了 19 個框架例外（`:118-137`）。同時有多個 handler 符合時，`ExceptionDepthComparator` 挑**繼承距離最近**的：
  `NoResourceFoundException` 對自己是距離 0，對 `Exception` 遠得多 → catch-all 不會再搶走它。
- 「直接刪掉 catch-all」不是修法：`DefaultHandlerExceptionResolver` 用 `sendError` → 走 error dispatch 到 `/error` → 這時已經是匿名使用者 → 多半變成 401 空 body。
- 子類別如果對**同一個型別**再寫一次 `@ExceptionHandler`（例如 `MethodArgumentNotValidException`）→ **啟動失敗** `Ambiguous @ExceptionHandler method mapped for`
  （`ExceptionHandlerMethodResolver:142-146`，在 resolver 初始化時建表）。不是編譯錯誤、也不是「隨機挑一個」。要改的話 override 對應的 hook。

**實際應用**
```java
// 📍 Where: interfaces/rest/GlobalExceptionHandler.java
// 🎯 Why: 框架例外交給 base class（它知道正確的狀態碼），我們只 override 需要自訂內容的兩個
// ⚠️ What to notice: hook 的 headers 參數要傳下去——415 的 Accept header 就在裡面

@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(
            MethodArgumentNotValidException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        ProblemDetail problem = problem(status, "validation-error", "Validation Error", "Request validation failed");
        problem.setProperty("errors", extractFieldErrors(ex));
        return handleExceptionInternal(ex, problem, headers, status, request);
    }

    @ExceptionHandler(Exception.class)
    public ProblemDetail handleUnexpected(Exception ex) {
        log.error("Unexpected error", ex);   // 500 ＝ 我們的 bug，要有 stack，要能告警
        return ProblemDetail.forStatusAndDetail(HttpStatus.INTERNAL_SERVER_ERROR, "An unexpected error occurred.");
    }
}
```

**設計權衡**

| 優點 | 缺點 |
|------|------|
| 一次涵蓋 19 個框架例外，狀態碼由框架決定 | 要知道哪些型別 base class 已經處理（重複宣告會啟動失敗） |
| 框架例外自動是 `ProblemDetail` 格式 | hook 的參數（`headers`、`status`）要記得用，不然會掉資訊 |

**常見誤解**
- ❌ 誤解：同一個例外對到兩個 handler，Spring 會隨機挑一個。
- ✅ 正解：**同一型別**宣告兩次 → 啟動失敗；**不同型別**都符合 → 挑繼承距離最近的。
- ❌ 誤解：500 用 WARN 就好。
- ✅ 正解：500 代表我們的程式有 bug，要 ERROR（會觸發告警）；4xx 是 client 的問題，不該讓 on-call 半夜起床。

**一句話記憶法**
> catch-all 是最後一道網，不是第一道；讓知道狀態碼的人先接。

---

## 2. RFC 9457 的契約：`type` 是代碼

---

**核心概念**
Problem Details 是一個標準的錯誤 JSON 形狀。client 用 `type` 判斷是哪一種錯誤，就像以前用 `error: "DUPLICATE_ALIAS"`。

**運作原理**
- 五個標準欄位：`type`（種類的識別碼）、`title`（種類的短描述，固定）、`status`、`detail`（這一次的具體說明）、`instance`（這一次發生在哪個路徑）。
- RFC §3.1.1：consumers MUST 以 `type` 為主要識別碼。所以代碼放在 `type`，不另加 `code` 欄位（兩個來源會不一致）。
- `about:blank` ＝「除了狀態碼沒有額外語意」（§4.2.1）。框架例外、500、filter 層 401／403／429 都是這種，`title` 自動是狀態片語（例如 `"Not Found"`）。
  409 有 `duplicate-alias` 和 `duplicate-email` 兩種＝有額外語意 → 不能用 `about:blank`。
- `type` 用相對 URI `/problems/<kebab-case>`，不需要能打開（Zalando 規則 176 的做法）。
- 規則總結：**舊 `error` 代碼一對一變成自訂 `type`**（`MALFORMED_JSON` 改名 `unreadable-body`），**原本沒有代碼的 → `about:blank`**。
- 驗證錯誤用擴充欄位 `errors: [{"field","detail"}]`。物件陣列可以 additive 擴充（日後加 `code` 不 breaking）；排序先 `field` 再 `detail`（null 最後），因為 Hibernate Validator 的順序每次不同。

**實際應用**
```java
// 📍 Where: GlobalExceptionHandler 的 private helper
// 🎯 Why: 每個自訂 type 的三件事（slug、固定 title、detail）集中在一個地方組

private static ProblemDetail problem(HttpStatusCode status, String slug, String title, String detail) {
    ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
    problem.setType(URI.create("/problems/" + slug));
    problem.setTitle(title);   // 不設的話 getTitle() 回狀態片語 → 兩種 409 同一個 title，零資訊
    return problem;
}
```

`instance` 不用自己設：`@ExceptionHandler` 回傳 `ProblemDetail` 時，`HttpEntityMethodProcessor:211-214` 自動補上請求路徑。

**設計權衡**

| 優點 | 缺點 |
|------|------|
| 標準格式，client／工具都認得 | 一次 breaking change（`frontend/` 還是空的，所以現在換最便宜） |
| `type` 單一來源，`errors` 可以 additive 擴充 | 改 `type` 名稱＝breaking；之後只能新增或版本化 |

**常見誤解**
- ❌ 誤解：`type` 一定要是能打開的網址。
- ✅ 正解：它是識別碼；相對 URI、不可解析也符合 RFC。
- ❌ 誤解：`title` 寫這一次發生了什麼。
- ✅ 正解：`title` 描述**種類**、每次都一樣；這一次的內容放 `detail`。

**一句話記憶法**
> `type` 給程式看、`title` 給人看種類、`detail` 給人看這一次。

---

## 3. `detail` 只放我們自己寫的字

---

**核心概念**
送給 client 的文字必須是我們自己寫的。框架、Jackson、資料庫的例外訊息裡有類別名稱、方法簽章、constraint 名稱——那是給 log 看的。

**運作原理**
- `HttpMessageNotReadableException` 不只代表「JSON 語法錯」：沒有 body、型別不符（`"expiresAt":"abc"`）也是它。它的 `getMessage()` 含方法簽章和 Jackson 原訊息 → 絕不能當 `detail`。
  所以改名 `unreadable-body`，`detail` 固定為 `"Request body is missing or cannot be parsed."`。
- 500 的 `detail` 固定文字，不做「dev profile 才帶 `ex.getMessage()`」：profile 設錯＝fail open；dev 的 log 已經有完整 stack；client 回報靠 `X-Request-ID` 對 log。
- **cause 那題（Step 4）：** 例外帶 cause 是為了 log 和 stack trace。但建構子要選對：

```
new DuplicateEmailException(e)                         // super(cause)
  → getMessage() = cause.toString()
  = "...DataIntegrityViolationException: duplicate key value violates unique constraint "users_email_key""
  → handler 把它當 detail → 洩漏類別名稱與 constraint 名

new DuplicateEmailException("Email already in use: " + email, e)   // super(message, cause)
  → getMessage() = 我們的字；cause 只出現在 log
```

（jshell 實測。`RuntimeException(Throwable)` 的 Javadoc 寫明 message 是 `cause.toString()`。）

**實際應用**
```java
// 📍 Where: domain/exception/DuplicateEmailException.java（DuplicateAliasException 同樣）
// 🎯 Why: message 給 client、cause 給 log——兩件事分開
// ⚠️ What to notice: 1-arg 建構子要留：pre-check 那條路徑沒有底層例外；Throwable 是 java.lang，domain 仍然沒有 Spring import

public DuplicateEmailException(String message, Throwable cause) {
    super(message, cause);
}

// 📍 Where: application/service/UserService.register
} catch (DataIntegrityViolationException e) {
    throw new DuplicateEmailException("Email already in use: " + email, e);
}
```

**設計權衡**

| 優點 | 缺點 |
|------|------|
| client 看不到內部結構；log 有完整原因 | 固定的 `detail` 對 client 的除錯幫助較少（靠 `X-Request-ID` 補） |

**常見誤解**
- ❌ 誤解：只傳 cause 的話，message 會是 null 或我們原本的字。
- ✅ 正解：message 是 `cause.toString()`——例外類別＋原訊息。
- ❌ 誤解：catch 了就算處理好了。
- ✅ 正解：沒帶 cause 的翻譯會把真正的原因丟掉；`alias != null` 分支甚至可能把 FK 違反說成「alias 已被使用」→ 精確翻譯是 **B-10**。

**一句話記憶法**
> message 給外人，cause 給自己人。

---

## 4. OpenAPI：文件和實際回應是兩件事

---

**核心概念**
springdoc 用反射讀 class 的 getter 來產生文件，看不到 Jackson 在執行時怎麼序列化。兩邊不一樣時，文件就會說謊。

**運作原理**
- Spring 的 `ObjectMapper` 上有 `ProblemDetailJacksonMixin`（`@JsonAnyGetter`）：`properties` map 裡的東西（例如 `errors`）會被**攤平**到頂層。
- springdoc 看 `ProblemDetail.class` 只看到 `getProperties()` → 文件寫 `properties: object`、沒有頂層 `errors`（scratchpad 實測）。
- 所以文件用兩個**只給文件用的 record**：`ProblemSchema`（`@Schema(name = "Problem")`，五個標準欄位）、`ValidationProblemSchema`（`"ValidationProblem"`，多 `errors`，內嵌 `FieldViolation`）。
  3 個 400 用後者，其餘 7 個用前者。
- `@Content` 沒寫 `mediaType` → 文件寫 `*/*`；要寫 `MediaType.APPLICATION_PROBLEM_JSON_VALUE`。
- P3-06 的地雷仍在：`@ApiResponse` 不寫 `content`，springdoc 會拿方法的回傳型別補上。

**實際應用**
```java
// 📍 Where: interfaces/rest/UrlController.java
@ApiResponse(
        responseCode = "409",
        description = "自訂別名已存在",
        content = @Content(
                mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                schema = @Schema(implementation = ProblemSchema.class)))
```

**設計權衡**

| 優點 | 缺點 |
|------|------|
| 文件與實際 JSON 一致，讀得懂 | `FieldViolation` 有兩份（handler 一份、文件一份）→ 兩邊各有測試釘住 |
| 不用寫難讀的 `OpenApiCustomizer` | 新增錯誤欄位時要記得改文件 record |

**常見誤解**
- ❌ 誤解：`@Schema(implementation = ProblemDetail.class)` 最準，因為就是同一個 class。
- ✅ 正解：同一個 class，不同的序列化規則；文件要描述的是 **wire 上的 JSON**。

**一句話記憶法**
> 文件描述的是線上傳的 JSON，不是 Java class。

---

## 5. filter 層：`@RestControllerAdvice` 管不到的地方

---

**核心概念**
`@RestControllerAdvice` 只處理 `DispatcherServlet` 裡（controller 執行時）的例外。Security filter 在它前面，自己寫回應。所以要另外讓 filter 也寫出同樣的格式。

**運作原理**
- 三個寫回應的地方：`AuthenticationEntryPoint`（401）、`AccessDeniedHandler`（403）、`RateLimitFilter`（429）。
- 做法：一個 `@Component` writer，三個方法，header 在方法內、寫 body **之前**設好（body 一開始寫，response 就 commit，之後的 header 會被丟掉）。
- writer 一定要注入 Boot 的 `ObjectMapper` bean：
  - `new ObjectMapper()` → 多出 `"properties":null`，擴充欄位會巢狀成 `"properties":{"errors":[…]}`（沒有 mixin）。
  - `Jackson2ObjectMapperBuilder.json().build()` → 有 mixin，但沒有 Boot 的設定：`Instant` 會序列化成 `1793602800.000000000`，Boot 的 bean 是 `"2026-11-02T07:00:00Z"`（實測）。
  - unit test 用裸 builder 可以（只驗 mixin）；production 接線一定用 bean。
- `instance` 要自己設：自動補 `instance` 只發生在 controller／advice 的回傳值上。
- 為什麼不讓 entry point 呼叫 `HandlerExceptionResolver` 交給 `GlobalExceptionHandler`：security 依賴 MVC 內部 bean、在 `DispatcherServlet` 外以 handler＝null 呼叫是冷門路徑、
  429 的自訂例外會讓 `interfaces.rest` import `infrastructure.security`（反向依賴）。三種回應內容都固定，集中的好處很小。
- 原本計畫「把 `ErrorResponse` 搬出 `interfaces.rest`」變成「刪掉它」：filter 用 spring-web 的 `ProblemDetail`，依賴方向自然正確。

**實際應用**
```java
// 📍 Where: infrastructure/security/ProblemDetailResponseWriter.java
// 🎯 Why: 三個 filter 出口共用一個格式、一個寫法

public void tooManyRequests(HttpServletRequest request, HttpServletResponse response, long retryAfterSeconds)
        throws IOException {
    response.setHeader(HttpHeaders.RETRY_AFTER, String.valueOf(retryAfterSeconds));   // body 之前
    write(request, response, HttpStatus.TOO_MANY_REQUESTS, "Too many requests. Please try again later.");
}

private void write(HttpServletRequest request, HttpServletResponse response, HttpStatus status, String detail)
        throws IOException {
    ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
    problem.setInstance(URI.create(request.getRequestURI()));   // 與 HttpEntityMethodProcessor 同算法
    response.setStatus(status.value());
    response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
    objectMapper.writeValue(response.getOutputStream(), problem);
}

// 📍 Where: SecurityConfig——lambda 只做接線
.exceptionHandling(ex -> ex
        .authenticationEntryPoint((req, rsp, e) -> problemWriter.unauthorized(req, rsp))
        .accessDeniedHandler((req, rsp, e) -> problemWriter.forbidden(req, rsp)))
```

**設計權衡**

| 優點 | 缺點 |
|------|------|
| 依賴方向乾淨（security 不依賴 MVC） | 格式在兩個地方產生（advice 與 writer），靠測試確保一致 |
| header 順序規則集中在一處 | `instance` 要自己算 |

**常見誤解**
- ❌ 誤解：`@RestControllerAdvice` 是「全域」的，所以 401 也歸它管。
- ✅ 正解：「全域」只是所有 controller；filter 在 controller 之前就回應了。
- ❌ 誤解：只要能序列化 `ProblemDetail`，哪個 `ObjectMapper` 都一樣。
- ✅ 正解：mixin 和 Boot 的設定都在 bean 上；自己 new 的就是另一套規則。

**一句話記憶法**
> advice 管 controller，filter 自己寫；兩邊共用的是格式，不是程式碼路徑。

---

## 6. 403 與 error dispatch

---

**核心概念**
沒有設定 `AccessDeniedHandler` 時，Spring Security 用 `sendError(403)`。這會讓容器重新跑一次請求到 `/error`，而那一次的結果取決於 HTTP method。

**運作原理**（scratchpad 實測：暫加 `hasRole("ADMIN")` 規則、帶有效 JWT）
- `AccessDeniedHandlerImpl:61` → `sendError(403)` → error dispatch 到 `/error`，**沿用原本的 method**。
- error dispatch 上 `JwtAuthenticationFilter` 不跑（`OncePerRequestFilter` 預設跳過 error dispatch）→ 這次請求是匿名的。
- `AuthorizationFilter` 預設 `filterErrorDispatch = true`（spring-security-web 6.5.8 `:63`）→ `/error` 也要過授權規則：
  - `GET /error` 符合轉址規則 `GET /{shortCode:[a-zA-Z0-9_-]+}` → permitAll → **403＋Boot 預設 JSON** `{"timestamp","status","error","path"}`（`error` 因此在 `UrlService.RESERVED`）。
  - `POST /error` 沒有 permitAll → 匿名被擋 → entry point → **401 空 body**（真正的 403 被說成 token 無效）。
- 結論：現在雖然沒有角色規則，第一條角色規則一加就會出錯，而且沒有人會發現 → 現在就設 `AccessDeniedHandler`，直接寫回應、不走 `sendError`。

**常見誤解**
- ❌ 誤解：403 沒處理的話就是 403 加上 Boot 的錯誤頁。
- ✅ 正解：看 method。GET 是 403（但格式不同），POST 會變 401。

**一句話記憶法**
> `sendError` ＝ 再跑一次請求，而第二次的你是匿名的。

---

## 7. 測試怎麼守住契約

---

**核心概念**
好的測試要能在「該紅的時候紅」。寫完測試後，故意把程式改壞（mutation），確認它真的會紅。

**運作原理**
- `FrameworkExceptionIntegrationTest`：415（text/plain 打 login）、404（`POST /api/auth/login/` 尾斜線）都斷言 `application/problem+json`——
  只斷狀態碼的話，「刪掉 catch-all、不 extends」會因為 `sendError` 也給對狀態碼而假綠。
- `GlobalExceptionHandlerTest`：`errors` 排序（含 null 最後）、`detail` 不含 `"secret internals"`。
- `ProblemDetailResponseWriterTest`：欄位**恰好**是 `type/title/status/detail/instance`（`containsExactlyInAnyOrder`）→ 抓到 `"properties":null`。
- `ApiDocsIntegrationTest`：`ProblemDetail` schema 不存在、`ValidationProblem.errors.items` 指向 `FieldViolation`、`/api/urls` POST 400 指向 `ValidationProblem`（改回 `ProblemDetail.class` 會紅，實測）。
- `UserServiceTest`／`UrlServiceTest`：`cause` 用 `isSameAs(dbError)`——`hasCauseInstanceOf` 對「程式自己另外 new 一個同型別例外」也會過。
  `UrlServiceTest` 原本沒有 alias race 路徑（pre-check 通過、INSERT 才撞到）的測試，這次補上。
- `ActuatorIntegrationTest.actuator_shouldNotBeServedOnMainPort_evenWithToken`：主 port 帶有效 token 打 `/actuator/health` → 404 about:blank。
  mutation：註解掉 `management.server.port` **和** `toAnyEndpoint()` 規則 → actuator 回到主 port 但需要認證 → 舊的「不帶 token → 401」測試**仍綠**，新測試紅（`expected 404 but was 200`）。
  401 只證明「不公開」；404 才證明「根本不在這裡」。只註解掉 `management.server.port` 的話，兩條都會紅（都拿到 200）。
- 白名單仍用 `containsOnlyKeys`：打一個沒暴露的 endpoint（現在是 404）只證明「那一個」，證明不了「沒有其他多出來的」。

**實際應用**
```java
// 📍 Where: UrlServiceTest
// ⚠️ What to notice: exists* 沒 stub → Mockito 預設 false → pre-check 通過，INSERT 時才被搶走

DataIntegrityViolationException dbError = new DataIntegrityViolationException(
        "duplicate key value violates unique constraint \"urls_custom_alias_key\"");
when(mockRepo.nextId()).thenReturn(1L);
when(mockRepo.save(any(Url.class))).thenThrow(dbError);

assertThatThrownBy(() -> service.generateShortUrl(request, "test@test.com"))
        .isInstanceOf(DuplicateAliasException.class)
        .cause()
        .isSameAs(dbError);
```

**常見誤解**
- ❌ 誤解：測試綠了就代表有守住。
- ✅ 正解：要知道「哪一種改壞會讓它紅」。兩個測試守的可能是不同的改壞方式（401 vs 404）。

**一句話記憶法**
> 沒看過它紅的測試，不知道它在守什麼。

---

## 8. 決策總表

| # | 決策 | 選擇 | 沒選的與理由 |
|---|---|---|---|
| 1 | 代碼放哪 | `type: /problems/<kebab>` | `about:blank`＋`code`：兩種 409＝有額外語意，與 about:blank 定義矛盾 |
| 2 | 驗證錯誤形狀 | `errors: [{"field","detail"}]` | JSON Pointer：RFC 範例是 fictional，DTO 是平的 |
| 3 | breaking change | 接受（`!`＋`BREAKING CHANGE:`） | `frontend/` 還是空的；之後只能 additive |
| 4 | `title` | 每個 type 一個固定短語 | 不設：兩種 409 同 title |
| 5 | 讀不懂的 body | `/problems/unreadable-body` | 沿用 `malformed-json`：只描述三種情況之一 |
| 6 | `errors` 排序 | `field` → `detail`（null 最後） | DTO 宣告順序：`getDeclaredFields()` 不保證順序 |
| 7 | filter 401／429 | `about:blank`＋固定 detail，header 照留 | body 加 `retryAfter`：與 header 兩個來源 |
| 8 | OpenAPI 錯誤 schema | 文件專用 record | `ProblemDetail.class`：文件錯；`OpenApiCustomizer`：難讀 |
| 9 | filter 層寫法 | 共用 writer 直接寫 | 交給 `HandlerExceptionResolver`：反向依賴、冷門路徑 |
| 10 | `AccessDeniedHandler` | 現在就設 | 等第一條角色規則：靠人記得，忘了無聲出錯 |
| 11 | 「留給 P4-03」的兩件事 | cause 現在做；constraint name → B-10 | constraint name 需要新 migration＋Hibernate 型別，屬 persistence adapter |

課中答錯、值得複習：ambiguous handler（答「隨機」，正解啟動失敗）、500 的 log 等級（答 WARN，正解 ERROR）、`sendError` 少算 error dispatch、
403 那題（答 401，正解 GET → 403＋Boot 預設 JSON）、`super(cause)` 的 message（答「我們的字」，正解 `cause.toString()`）、writer 用裸 builder 而非 bean。

---

## 9. 主題關聯圖

```
                    ┌──────────── Security filter chain ────────────┐
request ──► RequestIdFilter ──► RateLimitFilter ──► JWT filter ──► AuthorizationFilter ──► DispatcherServlet ──► controller
                                   │ 429                                  │ 401 / 403                               │ throw
                                   ▼                                      ▼                                         ▼
                          ProblemDetailResponseWriter  ◄─ entry point / AccessDeniedHandler        GlobalExceptionHandler
                          (Boot ObjectMapper bean,                                                 extends ResponseEntityExceptionHandler
                           自己設 instance、header 先寫)                                             ├─ 框架例外 → about:blank
                                   │                                                               ├─ domain 例外 → /problems/<kebab>
                                   └──────────────► application/problem+json ◄─────────────────────┤  (detail = 我們的字，cause 只進 log)
                                                     type / title / status / detail / instance       └─ Exception → 500 about:blank + log.error
                                                                                                    
  文件側：springdoc ──► ProblemSchema / ValidationProblemSchema（描述 wire JSON，不是 Java class）

  前：P2.5-01（401 entry point）、P3.6-04（errors 排序）、P3-06（springdoc 地雷）、P3-05（actuator 白名單）
  後：B-10（constraint name 翻譯）、P4-04（soft delete；§F9 設計債）
```

---

## 10. 建議的下一步

1. **實作（下一個 P-task）：** **P4-04** URL soft delete——先還 review 2026-10-16 §F9 的設計債：`findByShortCode` 在 cache hit 時回傳半空的 `Url`
   → 改名 `resolveForRedirect`＋專用 `RedirectTarget` record、加 cache port（`UrlService` 不再 import `RedisCacheService`）、ArchUnit 規則；停用時清 cache。
   停用的 URL 回什麼？想想它需不需要一個新的 `type`（還是沿用 `/problems/url-not-found`）——那是錯誤契約的 additive 變更。
2. **閱讀：** RFC 9457 §3（成員定義）、§4.2.1（`about:blank`）；Zalando RESTful API Guidelines 規則 176（Problem JSON）。
3. **思考：** B-10 要把 `DataIntegrityViolationException` 依 constraint name 翻譯。如果翻譯放在 persistence adapter，`UrlService` 的 catch 還需要嗎？
   adapter 該丟哪一種例外，才不會讓 `application/` 依賴 Hibernate？

---

*此筆記由 Backend Tutor（Socratic Teaching Session）生成。*
