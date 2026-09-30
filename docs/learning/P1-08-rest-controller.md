# 📚 學習筆記：REST Controller 設計

> **學習日期：** 2026-04-05
> **涵蓋主題：** P1-08 `POST /api/urls`、P1-09 `GET /{shortCode}` Redirect、GlobalExceptionHandler
> **學習者程度：** Intermediate

---

## 目錄

1. [Controller 的職責定義](#1-controller-的職責定義)
2. [POST /api/urls — 建立短網址](#2-post-apiurls--建立短網址)
3. [HTTP Redirect — 301 vs 302](#3-http-redirect--301-vs-302)
4. [GET /{shortCode} — Redirect 實作](#4-getshortcode--redirect-實作)
5. [GlobalExceptionHandler — 統一錯誤翻譯](#5-globalexceptionhandler--統一錯誤翻譯)
6. [主題關聯圖](#6-主題關聯圖)
7. [建議的下一步](#7-建議的下一步)

---

## 1. Controller 的職責定義

---

**核心概念**
Controller 是 **HTTP 世界和 Java 世界之間的翻譯員**——負責把 HTTP 請求翻譯成 Java 物件交給 Service，再把 Service 的結果翻譯回 HTTP 回應（含狀態碼和 Header）。

**運作原理**
- Controller 接收 HTTP 請求（JSON body、path variable、query param）
- 校驗輸入（`@Valid`），再委派給 Service 執行業務邏輯
- 把 Service 回傳的 Java 物件包裝成 `ResponseEntity`，附上正確的 HTTP 狀態碼

**設計關鍵**
> `UrlService` 完全不認識 `ResponseEntity`、`HttpStatus`、`@RequestBody`。
> `UrlController` 完全不包含業務判斷邏輯。
> 兩者各說各的語言，互不污染。

**類比：飯店前台**
> 前台（Controller）確認護照（Validation）、叫管家處理訂房（Service）、給客人房卡（ResponseEntity）。
> 管家不知道客人是打電話來的還是走進來的；前台不懂訂房的業務細節。

**設計權衡**

| 優點 | 缺點 |
|------|------|
| Service 可被 CLI、排程任務直接呼叫 | 多了一層翻譯的複雜度 |
| Controller 測試只需驗證 HTTP 行為 | 需要嚴格維持層次紀律 |
| 換 UI 框架不影響業務邏輯 | 初學者容易打破分層 |

**Package 命名**
`interfaces/rest/` 的 `interfaces` 不是 Java `interface` 關鍵字，而是六角架構的 **Primary Adapter**——後端對外溝通的窗口（HTTP、CLI、排程任務都是不同的 interface 實作）。

---

## 2. POST /api/urls — 建立短網址

---

**核心概念**
成功建立資源時，HTTP 標準回傳 `201 Created`，而非 `200 OK`。Controller 只寫 Happy Path，例外交給 GlobalExceptionHandler。

**實作成果**

```java
// 📍 Where: interfaces/rest/UrlController.java
// 🎯 Why: 把 HTTP POST 翻譯成 Service 呼叫，回傳 201
// ⚠️ What to notice: 無 try-catch，無業務判斷，只有翻譯

@PostMapping
public ResponseEntity<CreateUrlResponse> createShortUrl(
        @Valid @RequestBody CreateUrlRequest request) {

    CreateUrlResponse response = urlService.generateShortUrl(request);
    return ResponseEntity.status(HttpStatus.CREATED).body(response);
}
```

**`CreateUrlRequest` 的 Validation 設計**

```java
// 📍 Where: application/dto/CreateUrlRequest.java
public class CreateUrlRequest {

    @NotBlank(message = "originalUrl must not be blank")
    @URL(message = "originalUrl must be a valid URL")
    private String originalUrl;

    @Size(max = 50, message = "customAlias must not exceed 50 characters")
    private String customAlias;  // nullable，不加 @NotBlank
}
```

> `@Size(max = 50)` 與 DB Schema `VARCHAR(50)` 保持一致，避免兩層限制不同步。

**`@Valid` 的觸發順序**

```
① Jackson 解析 JSON → Java 物件
      ├── JSON 格式錯誤 → HttpMessageNotReadableException（400）
      ▼
② @Valid 校驗欄位約束
      ├── 欄位違反約束 → MethodArgumentNotValidException（400）
      ▼
③ Controller 方法執行
```

**常見誤解**
- ❌ 誤解：`@Valid` 能攔截壞掉的 JSON 格式
- ✅ 正解：壞 JSON 在 Jackson 解析階段就已失敗，`@Valid` 只校驗已成功解析的物件

---

## 3. HTTP Redirect — 301 vs 302

---

**核心概念**
HTTP Redirect 是伺服器告訴瀏覽器「你要的東西不在這裡，去 `Location` header 指定的地址找」。瀏覽器收到後**自動**發起第二次請求，共兩次 HTTP 往返。

**301 vs 302 對照**

| | `301 Moved Permanently` | `302 Found` |
|---|---|---|
| 瀏覽器快取 | ✅ 快取轉址，下次直接去 | ❌ 每次都來問伺服器 |
| SEO PageRank 傳遞 | ✅ 傳遞 | ❌ 不傳遞 |
| 可以撤回？ | ❌ 瀏覽器快取，難以撤回 | ✅ 隨時可改 |
| 適合短網址？ | ⚠️ 危險 | ✅ 推薦 |

**為什麼短網址用 302？**

```
用戶把 short.ly/abc 從 google.com 改成 github.com

→ 若用 301：
  瀏覽器已快取 abc = google.com
  不再來問伺服器 → 永遠導去 google.com ❌

→ 若用 302：
  每次都來問伺服器 → 立即反映最新目的地 ✅
```

**一句話記憶法**
> 301 是「搬家通知」（記到腦子裡，不用再問）；302 是「臨時借場地」（每次還是要確認）。

---

## 4. GET /{shortCode} — Redirect 實作

---

**核心概念**
從 path variable 取得 shortCode → 查 Service → 存在則回傳 `302 + Location header`，不存在則拋 `UrlNotFoundException`。

**實作成果**

```java
// 📍 Where: interfaces/rest/UrlController.java
// 🎯 Why: 查詢 shortCode 並重新導向至原始 URL
// ⚠️ What to notice: Location header 才是 redirect 的關鍵，body 為空

@GetMapping("/{shortCode}")
public ResponseEntity<Void> redirectToOriginalUrl(@PathVariable String shortCode) {
    Url url = urlService.findByShortCode(shortCode)
            .orElseThrow(() -> new UrlNotFoundException("Short code not found: " + shortCode));

    return ResponseEntity
            .status(HttpStatus.FOUND)                    // 302
            .location(URI.create(url.getOriginalUrl()))  // Location header
            .build();                                    // 空 body
}
```

**設計細節**

| 細節 | 為什麼這樣寫 |
|---|---|
| `ResponseEntity<Void>` | Body 是空的，比 `<?>` 更精確表達意圖 |
| `.location(URI.create(...))` | 設定 `Location` response header |
| `.orElseThrow(...)` | `Optional` 慣用法，找不到立即拋例外 |
| `UrlNotFoundException` 在 domain 層 | 業務例外不知道 HTTP，只描述業務問題 |

---

## 5. GlobalExceptionHandler — 統一錯誤翻譯

---

**核心概念**
`@RestControllerAdvice` 集中管理「例外 → HTTP 狀態碼」的翻譯，讓所有 Controller 只寫 Happy Path，不需要重複 try-catch。

**架構職責分工**

```
domain/exception/          ← 宣告「業務上發生了什麼問題」
     │ DuplicateAliasException
     │ UrlNotFoundException
     ▼
interfaces/rest/
     GlobalExceptionHandler ← 翻譯「這個問題在 HTTP 裡叫什麼」
     ErrorResponse          ← 統一的錯誤回應結構
```

**ErrorResponse 結構**

```json
{
  "status": 400,
  "error": "VALIDATION_ERROR",
  "message": "Request validation failed",
  "fields": {
    "originalUrl": "originalUrl must be a valid URL"
  }
}
```

**完整實作**

```java
// 📍 Where: interfaces/rest/GlobalExceptionHandler.java
@RestControllerAdvice
public class GlobalExceptionHandler {

    // @Valid 校驗失敗 → 400
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponse> handleValidationError(MethodArgumentNotValidException ex) {
        Map<String, String> fields = extractFieldErrors(ex);
        ErrorResponse body = ErrorResponse.builder()
                .status(HttpStatus.BAD_REQUEST.value())
                .error("VALIDATION_ERROR")
                .message("Request validation failed")
                .fields(fields)
                .build();
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(body);
    }

    // 壞掉的 JSON 格式 → 400
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ErrorResponse> handleMalformedJson(HttpMessageNotReadableException ex) {
        ErrorResponse body = ErrorResponse.builder()
                .status(HttpStatus.BAD_REQUEST.value())
                .error("MALFORMED_JSON")
                .message("Request body is not valid JSON")
                .build();
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(body);
    }

    // Custom alias 重複 → 409
    @ExceptionHandler(DuplicateAliasException.class)
    public ResponseEntity<ErrorResponse> handleDuplicateAlias(DuplicateAliasException ex) {
        ErrorResponse body = ErrorResponse.builder()
                .status(HttpStatus.CONFLICT.value())
                .error("DUPLICATE_ALIAS")
                .message(ex.getMessage())
                .build();
        return ResponseEntity.status(HttpStatus.CONFLICT).body(body);
    }

    // Short code 不存在 → 404
    @ExceptionHandler(UrlNotFoundException.class)
    public ResponseEntity<ErrorResponse> handleUrlNotFound(UrlNotFoundException ex) {
        ErrorResponse body = ErrorResponse.builder()
                .status(HttpStatus.NOT_FOUND.value())
                .error("URL_NOT_FOUND")
                .message(ex.getMessage())
                .build();
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(body);
    }

    private Map<String, String> extractFieldErrors(MethodArgumentNotValidException ex) {
        return ex.getBindingResult().getFieldErrors().stream()
                .collect(Collectors.toMap(
                        fe -> fe.getField(),
                        fe -> fe.getDefaultMessage()
                ));
    }
}
```

**為什麼不在 Controller 裡 try-catch？**

| | Controller try-catch | GlobalExceptionHandler |
|---|---|---|
| 單一 endpoint | ✅ 可行 | ✅ 可行 |
| 多個 endpoint | ❌ 重複 N 次 | ✅ 集中一處 |
| Controller 可讀性 | ❌ 夾雜錯誤處理 | ✅ 只有 Happy Path |
| 新增例外 | ❌ 每個 Controller 都要改 | ✅ 只加一個 handler |

**一句話記憶法**
> Controller 只寫「成功的時候做什麼」，例外翻譯交給 `GlobalExceptionHandler`——就像飯店前台只負責 check-in，投訴有專門的客訴部門。

---

## 6. 主題關聯圖

```
HTTP Request
     │
     ▼
UrlController          ← interfaces/rest/（HTTP 世界）
  │  @Valid 校驗              │
  │  委派 Service             │ 失敗路徑
  ▼                          ▼
UrlService             GlobalExceptionHandler
  │  業務邏輯                  │ 例外 → HTTP 狀態碼
  │  拋出業務例外              │
  ▼                          ▼
domain/exception/      ErrorResponse
  DuplicateAliasException     統一的錯誤 JSON 結構
  UrlNotFoundException
```

- **Controller** 只處理翻譯，不含業務邏輯
- **Service** 只處理業務，不知道 HTTP
- **GlobalExceptionHandler** 是兩個世界之間的錯誤翻譯員
- **domain/exception** 用業務語言描述錯誤，讓 Service 維持乾淨

---

## 7. 建議的下一步

1. **實作（P1-10）：** 為 `Base62Encoder` 和 `UrlService` 補上單元測試，驗證 Happy Path 和 Edge Cases
2. **實作（P1-11）：** 用 Postman 手動測試完整的 create + redirect 流程，確認 302 Location header 正確
3. **思考（P2-06）：** Redirect 的熱路徑每次都查 DB——如果有 Redis Cache，這個 Controller 的流程需要怎麼改？`findByShortCode` 的查詢順序會是？

---

*此筆記由 Socratic Teaching Session 自動生成。*
