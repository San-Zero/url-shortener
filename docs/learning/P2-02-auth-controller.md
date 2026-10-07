# 📚 學習筆記：AuthController 認證端點設計

> **學習日期：** 2026-06-27
> **涵蓋主題：** P2-02 — AuthController、認證端點設計、請求/回應 DTO、例外處理
> **學習者程度：** Intermediate

---

## 目錄
1. [AuthController vs UrlController — 職責差別](#1-authcontroller-vs-urlcontroller--職責差別)
2. [Response DTO 設計 — 只暴露前端需要的欄位](#2-response-dto-設計--只暴露前端需要的欄位)
3. [Access Token vs Refresh Token](#3-access-token-vs-refresh-token)
4. [HTTP 狀態碼語意 — 201 vs 200](#4-http-狀態碼語意--201-vs-200)
5. [GET vs POST — 認證端點的安全選擇](#5-get-vs-post--認證端點的安全選擇)
6. [@Valid — Bean Validation 的觸發開關](#6valid--bean-validation-的觸發開關)
7. [自訂 Exception — 讓 GlobalExceptionHandler 精確回應](#7-自訂-exception--讓-globalexceptionhandler-精確回應)
8. [主題關聯圖](#8-主題關聯圖)
9. [建議的下一步](#9-建議的下一步)

---

## 1. AuthController vs UrlController — 職責差別

---

**核心概念**
`UrlController` 操作「資源」（短網址），`AuthController` 操作「身份」（token）。

**運作原理**
- `UrlController` → 接受 URL，回傳短網址資料
- `AuthController` → 接受憑證，回傳「通行證」（access token + refresh token）
- HTTP 是無狀態協定，每個請求對伺服器都是陌生人——token 是用戶證明身份的唯一方式

**實際應用**
```java
// 📍 interfaces/rest/AuthController.java
// 🎯 Why: 身份識別入口，職責是發放與驗證通行證
@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final UserService userService;
}
```

**設計權衡**

| 優點 | 缺點 |
|------|------|
| 職責單一，auth 邏輯集中管理 | 後續需搭配 Spring Security 設定 public/protected 路由 |

**一句話記憶法**
> `UrlController` 管資源，`AuthController` 管身份——兩者都是 Controller，但回傳的東西完全不同。

---

## 2. Response DTO 設計 — 只暴露前端需要的欄位

---

**核心概念**
永遠不把 domain model 直接回傳給前端——用 Response DTO 控制哪些欄位能出去。

**運作原理**
- `User` domain model 有 `id`、`email`、`passwordHash`、`createdAt`
- `passwordHash` 絕對不能出現在 response：即使是雜湊值，攻擊者也可以拿去跑**離線暴力破解（offline brute force attack）**
- Controller 是 domain → DTO 轉換的責任層（不是 Service，Service 不知道前端需要什麼）

**實際應用**
```java
// 📍 application/dto/RegisterResponse.java
// 🎯 Why: 只帶 id 和 email，前端能確認「我是誰」，passwordHash 永不外洩
@Getter
@AllArgsConstructor
public class RegisterResponse {
    private Long id;
    private String email;
}

// 📍 interfaces/rest/AuthController.java
// ⚠️ What to notice: 轉換邏輯在 Controller，不在 Service
User user = userService.register(request);
return ResponseEntity.status(HttpStatus.CREATED)
        .body(new RegisterResponse(user.getId(), user.getEmail()));
```

**設計權衡**

| 優點 | 缺點 |
|------|------|
| 安全：敏感欄位（passwordHash）永不外洩 | 每個端點都需要手動做 domain → DTO 轉換 |
| 靈活：前端欄位需求改變不影響 domain model | DTO 數量隨端點增加 |

**常見誤解**
- ❌ 誤解：passwordHash 已經是雜湊過的，暴露出去沒關係
- ✅ 正解：雜湊值可被攻擊者拿去跑離線字典攻擊，必須永遠隱藏

**一句話記憶法**
> Controller 是翻譯官——把 domain 物件翻譯成前端語言，但絕不把內部秘密帶出去。

---

## 3. Access Token vs Refresh Token

---

**核心概念**
兩種 token 各司其職：一個用來通行，一個用來換新通行證。

**運作原理**

用演唱會場地比喻：
- **Access Token** = 當天入場手環（有效期 15 分鐘）
  - 每次打 API 都要出示
  - 壽命短——萬一被偷，損失有限
- **Refresh Token** = 購票收據（有效期 7 天）
  - 本身不能入場，只能拿去換一條新手環
  - 讓用戶不需要每 15 分鐘重新登入

完整流程：
```
登入成功 → 拿到 access token（15分鐘）+ refresh token（7天）
每次 API 請求 → 帶 access token
access token 過期 → 用 refresh token 換新的 access token（不需重新登入）
```

**實際應用**
```java
// 📍 application/dto/LoginResponse.java
// 🎯 Why: login 回傳兩個 token，前端才能完整運作
@Getter
@AllArgsConstructor
public class LoginResponse {
    private String accessToken;
    private String refreshToken;
}
```

**設計權衡**

| 優點 | 缺點 |
|------|------|
| access token 短效，竊取風險低 | 需要實作 token 刷新機制（P2-04） |
| refresh token 讓用戶體驗流暢，不頻繁重新登入 | refresh token 洩漏風險更大（存活時間長） |

**一句話記憶法**
> Access token 是手環（短效、用來入場），refresh token 是收據（長效、用來換新手環）。

---

## 4. HTTP 狀態碼語意 — 201 vs 200

---

**核心概念**
`register` 在 DB 建立新資源，語意上是 `201 Created`，不是 `200 OK`。

**運作原理**
- `200 OK` → 請求成功，但沒有建立新資源
- `201 Created` → 成功建立了新資源（對應 DB INSERT）
- `login` 不建立資源，只驗證憑證並回傳 token → `200 OK`

**實際應用**
```java
// 📍 interfaces/rest/AuthController.java
// ⚠️ What to notice: register 用 CREATED，login 用 ok()
return ResponseEntity.status(HttpStatus.CREATED).body(registerResponse);  // register
return ResponseEntity.ok(loginResponse);                                   // login
```

**一句話記憶法**
> 有在 DB 建新東西 → 201；只是處理請求回傳結果 → 200。

---

## 5. GET vs POST — 認證端點的安全選擇

---

**核心概念**
帶有憑證（密碼）的請求必須用 `POST`，絕對不能用 `GET`。

**運作原理**
- `GET` 的參數放在 URL 裡（query string）
- URL 會被記錄在：server log、browser history、proxy log、CDN log
- 密碼出現在上述任何一處 → 安全漏洞

**常見誤解**
- ❌ 誤解：`login` 用 `@GetMapping` 也可以，反正有 `@RequestBody`
- ✅ 正解：HTTP 規範中 GET 請求不應帶 body（部分 proxy/gateway 會丟棄），且語意錯誤；密碼必須走 POST body

**一句話記憶法**
> 密碼不能走 URL——GET 的資料是公開透明的，POST body 才是密封的信封。

---

## 6. @Valid — Bean Validation 的觸發開關

---

**核心概念**
DTO 上的 `@NotBlank`、`@Email`、`@Size` 不會自動生效，必須在 Controller 的參數加上 `@Valid` 才會觸發。

**運作原理**
- 少了 `@Valid`：用戶可以送空密碼、格式錯誤的 email，系統不會擋
- 加了 `@Valid`：Spring 在進入 method 前先驗證，驗證失敗自動回傳 `400 Bad Request`

**實際應用**
```java
// 📍 interfaces/rest/AuthController.java
// ⚠️ What to notice: @Valid 放在 @RequestBody 後面，缺一不可
public ResponseEntity<RegisterResponse> register(@RequestBody @Valid RegisterRequest request)
public ResponseEntity<LoginResponse> login(@RequestBody @Valid LoginRequest request)
```

**一句話記憶法**
> `@Valid` 是驗證的開關——沒有它，DTO 上的所有規則都是裝飾品。

---

## 7. 自訂 Exception — 讓 GlobalExceptionHandler 精確回應

---

**核心概念**
不同業務語意的錯誤要用不同的 exception class，否則 `GlobalExceptionHandler` 無法區分該回傳哪個 HTTP 狀態碼。

**運作原理**

問題：`UserService` 原本兩種情境都拋 `IllegalArgumentException`：
- email 重複（register）→ 應該是 `409 Conflict`
- 帳密錯誤（login）→ 應該是 `401 Unauthorized`

若 `GlobalExceptionHandler` 處理 `IllegalArgumentException` → 永遠只能回傳一種狀態碼，兩種情境無法區分。

解法：建立語意明確的自訂 exception，`GlobalExceptionHandler` 各自處理：

**實際應用**
```java
// 📍 domain/exception/DuplicateEmailException.java
// 📍 domain/exception/InvalidCredentialsException.java

// 📍 application/service/UserService.java
throw new DuplicateEmailException("Email already in use: " + email);    // register
throw new InvalidCredentialsException("Invalid email or password");      // login

// 📍 interfaces/rest/GlobalExceptionHandler.java
@ExceptionHandler(DuplicateEmailException.class)
→ ResponseEntity with 409 CONFLICT

@ExceptionHandler(InvalidCredentialsException.class)
→ ResponseEntity with 401 UNAUTHORIZED
```

**設計權衡**

| 優點 | 缺點 |
|------|------|
| GlobalExceptionHandler 能精確對應 HTTP 狀態碼 | 每種業務錯誤需要一個 exception class |
| 遵循專案既有模式（DuplicateAliasException、UrlNotFoundException） | — |

**常見誤解**
- ❌ 誤解：用一個泛型 `IllegalArgumentException` handler，統一回傳某個狀態碼
- ✅ 正解：業務語意不同就需要不同 exception，讓錯誤碼語意精確

**一句話記憶法**
> 泛型 exception 是工具箱，自訂 exception 是貼了標籤的工具——標籤讓 handler 知道該怎麼處理。

---

## 8. 主題關聯圖

```
P2-01 UserService
  ├── register(RegisterRequest) → User
  │     └── 拋 DuplicateEmailException ──→ GlobalExceptionHandler → 409
  └── login(LoginRequest) → User
        └── 拋 InvalidCredentialsException → GlobalExceptionHandler → 401

P2-02 AuthController  ← 本堂課
  ├── POST /api/auth/register
  │     ├── @Valid → Bean Validation → 400 (自動)
  │     ├── userService.register() → User
  │     └── User → RegisterResponse(id, email) → 201
  └── POST /api/auth/login
        ├── @Valid → Bean Validation → 400 (自動)
        ├── userService.login() → 驗證憑證
        └── LoginResponse("", "") → 200  ← TODO: P2-04 補 JWT

P2-03 Spring Security → 設定哪些路由需要 token 才能存取
P2-04 JwtTokenProvider → 實作 access token / refresh token 簽發
```

---

## 9. 建議的下一步

1. **實作（下一個 P-task）：** `P2-03` — 設定 Spring Security Filter Chain，區分 public 路由（`/api/auth/**`）與 protected 路由（`/api/urls/**`）
2. **閱讀：** [Spring Security Architecture](https://spring.io/guides/topicals/spring-security-architecture)
3. **思考：** 現在 `POST /api/auth/login` 成功後回傳空 token——如果前端拿這個空 token 去打 `POST /api/urls`，Spring Security 設好之後會發生什麼事？

---

*此筆記由 Backend Tutor（Socratic Teaching Session）生成。*
