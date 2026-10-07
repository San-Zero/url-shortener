# 📚 學習筆記：JWT Token 簽發與驗證

> **學習日期：** 2026-06-28
> **涵蓋主題：** P2-04 — JwtTokenProvider 實作、JWT 結構、Stateless Auth、JwtAuthenticationFilter、SecurityConfig 整合
> **學習者程度：** Intermediate

---

## 目錄
1. [Stateless Authentication 原理](#1-stateless-authentication-原理)
2. [JWT 三段結構](#2-jwt-三段結構)
3. [Signature 的本質：完整性而非保密性](#3-signature-的本質完整性而非保密性)
4. [JwtTokenProvider 實作](#4-jwttokenprovider-實作)
5. [JwtAuthenticationFilter 實作](#5-jwtauthenticationfilter-實作)
6. [SecurityConfig 整合](#6-securityconfig-整合)
7. [AuthController 串接](#7-authcontroller-串接)
8. [主題關聯圖](#8-主題關聯圖)
9. [建議的下一步](#9-建議的下一步)

---

## 1. Stateless Authentication 原理

---

**核心概念**
伺服器不儲存 session，而是簽發一個帶有數位簽章的 token 給客戶端。客戶端每次請求帶回 token，伺服器當場驗證真偽。

**運作原理**
- 類比：演唱會門票的兩種驗票方式
  - **Stateful（session）：** 主辦方手上留名單，每張票都去查名單 → 伺服器要儲存狀態
  - **Stateless（JWT）：** 門票有防偽浮水印，驗票員檢查浮水印即可 → 伺服器只需保管密鑰
- 伺服器用一把 **Secret Key** 對 token 內容算出簽章，驗證時用同一把 key 重算比對
- Token 存在客戶端（瀏覽器的 `localStorage`、`sessionStorage` 或 `HttpOnly Cookie`）

**設計權衡**

| 優點 | 缺點 |
|------|------|
| 伺服器不需儲存狀態，易於水平擴展 | 簽發後無法主動撤回 |
| 每個請求自帶認證資訊，無需查 DB | Token 過期前被盜用無法阻止 |
| 跨服務驗證簡單（共用密鑰即可） | 需要妥善保管 Secret Key |

**常見誤解**
- ❌ 誤解：Stateless 代表伺服器什麼都不需要存
- ✅ 正解：伺服器不存 session，但仍需保管 Secret Key 來驗證簽章

**一句話記憶法**
> "JWT 是演唱會手環——發出後無法撤回，但一看就知道是不是真的。"

---

## 2. JWT 三段結構

---

**核心概念**
JWT 由三段組成，用 `.` 分隔：`Header.Payload.Signature`。

**運作原理**
- **Header：** 告訴接收方「用什麼演算法簽的」
  ```json
  { "alg": "HS256", "typ": "JWT" }
  ```
- **Payload：** token 的實際內容（Claims）
  ```json
  { "sub": "user@email.com", "iat": 1719480000, "exp": 1719481800 }
  ```
  - `sub`（subject）→ 誰的 token
  - `iat`（issued at）→ 簽發時間
  - `exp`（expiration）→ 過期時間
- **Signature：** 用密鑰對前兩段算出的防偽簽章
  ```
  HMACSHA256(base64(header) + "." + base64(payload), secretKey)
  ```

**一句話記憶法**
> "Header 說方法，Payload 說內容，Signature 蓋印章。"

---

## 3. Signature 的本質：完整性而非保密性

---

**核心概念**
Payload 是 Base64 編碼（不是加密），任何人都能解碼讀取。Signature 保護的是**完整性（Integrity）**，不是保密性。

**運作原理**
- 類比：門票上的名字和座位號碼人人看得到，防偽浮水印不是為了隱藏資訊，而是防止竄改
- 如果有人修改了 Payload 的任何內容，重算出的 Signature 就會對不上 → 偽造失敗
- 因此**絕對不能把密碼、信用卡號等敏感資料放在 Payload 裡**

**常見誤解**
- ❌ 誤解：JWT 的 Payload 是加密的，別人看不到
- ✅ 正解：Payload 只是 Base64 編碼，任何人都能解碼讀取。放進去的應該是「知道了也沒關係，但改了就有問題」的資料

---

## 4. JwtTokenProvider 實作

---

**核心概念**
`JwtTokenProvider` 是 JWT 的核心工具類，提供三個方法：簽發、驗證、解析 token。

**實際應用**
```java
// 📍 Where: infrastructure/security/JwtTokenProvider.java
// 🎯 Why: 封裝 JWT 操作，讓其他類別不需直接接觸 JJWT library
// ⚠️ What to notice: @PostConstruct 確保 @Value 注入後才初始化 SecretKey

@Component
public class JwtTokenProvider {
    @Value("${jwt.secret}")
    private String secret;

    @Value("${jwt.expiration}")
    private Long expiration;

    private SecretKey secretKey;

    @PostConstruct
    public void init() {
        this.secretKey = Keys.hmacShaKeyFor(secret.getBytes());
    }

    public String generateToken(String email) { ... }
    public boolean validateToken(String token) { ... }
    public String getEmailFromToken(String token) { ... }
}
```

**關鍵設計決策**

| 決策 | 理由 |
|------|------|
| 放在 `infrastructure/security/` 而非 `domain/util/` | 依賴外部 library（JJWT），屬於技術實作，不是純業務邏輯 |
| 用 `@PostConstruct` 初始化 SecretKey | `@Value` 在物件建立後才注入，constructor 階段 secret 還是 null |
| `validateToken` 用 try-catch 回傳 boolean | 職責是回答 yes/no，不需讓例外往外傳 |
| Secret 和 Expiration 放在 `application.yaml` | 避免 hardcode，Secret 用 `${JWT_SECRET}` 讀環境變數保護機密 |

**JJWT 依賴的分層**
```kotlin
// build.gradle.kts
implementation("io.jsonwebtoken:jjwt-api:0.12.6")     // 編譯時期：只依賴介面
runtimeOnly("io.jsonwebtoken:jjwt-impl:0.12.6")       // 執行時期：具體實作
runtimeOnly("io.jsonwebtoken:jjwt-jackson:0.12.6")    // 執行時期：JSON 處理
```
API 與實作分離，符合六角架構「依賴介面不依賴實作」的原則。

---

## 5. JwtAuthenticationFilter 實作

---

**核心概念**
繼承 `OncePerRequestFilter`，在每個請求到達 Controller 之前攔截，解析 JWT 並設定 Spring Security 的認證資訊。

**運作原理**
```
Request 進來
  │
  ├── 有 Authorization: Bearer xxx header？
  │     ├── 否 → 直接放行（doFilter），讓後續 Filter 決定
  │     └── 是 → 取出 token
  │             ├── validateToken 失敗 → 不設 SecurityContext，放行
  │             └── validateToken 成功 → 設定 SecurityContext，放行
  │
  ▼
  下一個 Filter / Controller
```

**實際應用**
```java
// 📍 Where: infrastructure/security/JwtAuthenticationFilter.java
// 🎯 Why: 把 JWT 驗證結果轉換成 Spring Security 能理解的 Authentication 物件
// ⚠️ What to notice: 沒有 token 時直接放行，不是報錯——公開端點不需要 token

if (result) {
    String email = jwtTokenProvider.getEmailFromToken(jwtToken);
    UsernamePasswordAuthenticationToken authToken =
        new UsernamePasswordAuthenticationToken(email, null, Collections.emptyList());
    SecurityContextHolder.getContext().setAuthentication(authToken);
}
filterChain.doFilter(request, response);  // 永遠要呼叫，否則請求會停住
```

**常見誤解**
- ❌ 誤解：沒有 token 的請求應該直接拒絕
- ✅ 正解：Filter 只負責「有 token 就驗」，拒不拒絕是後面 `authorizeHttpRequests` 規則的事

---

## 6. SecurityConfig 整合

---

**核心概念**
用 `addFilterBefore` 把 `JwtAuthenticationFilter` 插入 Filter Chain，放在 `UsernamePasswordAuthenticationFilter` 之前。

**實際應用**
```java
// 📍 Where: infrastructure/security/SecurityConfig.java
// 🎯 Why: JWT Filter 要在傳統帳密驗證之前跑，先解析 token 設好 SecurityContext

.addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);
```

---

## 7. AuthController 串接

---

**核心概念**
登入成功後，Controller 負責呼叫 `JwtTokenProvider.generateToken()` 產生 token 並回傳給客戶端。

**實際應用**
```java
// 📍 Where: interfaces/rest/AuthController.java
// 🎯 Why: Controller 負責組裝回應，token 產生是回應的一部分
// ⚠️ What to notice: token 產生放在 Controller 而非 Service，因為 UserService 的職責是驗證帳密

String token = jwtTokenProvider.generateToken(user.getEmail());
return ResponseEntity.ok(new LoginResponse(token, ""));
```

**設計決策：為什麼不放在 UserService 裡？**
- `UserService.login()` 的職責是「驗證帳密，回傳 User」
- JWT 是回應組裝的一部分，由 Controller 處理更符合職責分離
- 這樣 `UserService` 不需要知道 JWT 的存在

---

## 8. 主題關聯圖

```
P2-01 UserService          P2-03 SecurityConfig
  │ (驗證帳密)                │ (Filter Chain 設定)
  │                           │
  ▼                           ▼
P2-04 JWT Token 完整流程：
                                                    
  登入流程（簽發）                  請求流程（驗證）
  ─────────────                    ─────────────
  AuthController                   JwtAuthenticationFilter
       │                                │
       ├─ 呼叫 UserService.login()      ├─ 取出 Authorization header
       │    → 驗證帳密                   ├─ 呼叫 validateToken()
       ├─ 呼叫 generateToken()          ├─ 呼叫 getEmailFromToken()
       └─ 回傳 LoginResponse(token)     └─ 設定 SecurityContext
                                              │
                                              ▼
                                        P2-05 Controller
                                        (知道是誰在操作)
```

---

## 9. 建議的下一步

1. **實作（下一個 P-task）：** P2-05 — URL 建立關聯到登入者（`user_id`），利用 `SecurityContext` 取得當前使用者
2. **閱讀：** JJWT 官方文件了解更多 Claims 設定（自訂 claims、audience、issuer）
3. **思考：** 如果使用者改了密碼，所有已簽發的 token 應該失效——但 stateless 機制下伺服器不存 token，你要怎麼做到這件事？

---

*此筆記由 Backend Tutor（Socratic Teaching Session）生成。*
