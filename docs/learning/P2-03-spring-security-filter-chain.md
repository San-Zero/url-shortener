# 📚 學習筆記：Spring Security — Filter Chain & Route Authorization

> **學習日期：** 2026-06-27
> **涵蓋主題：** P2-03 — Spring Security 設定（public vs protected routes、Filter Chain、Stateless Session）
> **學習者程度：** Intermediate

---

## 目錄
1. [Filter Chain 是什麼](#1-filter-chain-是什麼)
2. [Public vs Protected Route 設定](#2-public-vs-protected-route-設定)
3. [Stateless Session（JWT 搭配）](#3-stateless-sessionjwt-搭配)
4. [為什麼 JWT API 可以關掉 CSRF](#4-為什麼-jwt-api-可以關掉-csrf)
5. [主題關聯圖](#5-主題關聯圖)
6. [建議的下一步](#6-建議的下一步)

---

## 1. Filter Chain 是什麼

---

**核心概念**
Spring Security 在每個 HTTP request 抵達 Controller 之前，讓它先通過一條過濾器鏈（Filter Chain），由多個 Filter 依序檢查認證與授權。

**運作原理**
- Filter Chain 介入點在 `DispatcherServlet`（Spring MVC 入口）之前
- 類比：進大樓要先過門口警衛，才能搭電梯到各樓層（Controller）
- 警衛在**業務邏輯執行之前**攔截，才有安全意義

```
[HTTP Request]
      ↓
[Filter A] ← 驗證 JWT（誰是你）
      ↓
[Filter B] ← 確認路徑權限（你能去哪）
      ↓
[DispatcherServlet]
      ↓
[Controller] ← 業務邏輯在這裡才執行
```

**設計權衡**

| 優點 | 缺點 |
|---|---|
| 存取控制與業務邏輯完全分離 | Filter 順序錯誤難以察覺 |
| 統一在一處管理所有路徑規則 | 複雜規則會讓 config 越來越長 |

**常見誤解**
- ❌ 誤解：Spring Security 是在 Controller 裡做權限檢查的
- ✅ 正解：Filter Chain 在 `DispatcherServlet` 之前介入，Controller 根本不會被執行到

**一句話記憶法**
> Filter Chain 是大樓門口的警衛——通過才能搭電梯，不通過連大樓都進不去

---

## 2. Public vs Protected Route 設定

---

**核心概念**
`SecurityFilterChain` 的 `authorizeHttpRequests` 區塊定義哪些路徑放行、哪些需要登入，規則由上到下依序匹配，第一條命中的規則生效。

**運作原理**
- `requestMatchers(HttpMethod, String...)` — 同時指定 HTTP method 和路徑 pattern
- `permitAll()` — 無條件放行，不需認證
- `authenticated()` — 必須已認證（帶有效 token）
- `anyRequest().authenticated()` — 放最後作為 catch-all，未被前面規則匹配的全部擋下

本專案的 endpoint 分類：

| Endpoint | 理由 | 規則 |
|---|---|---|
| `GET /api/urls/**` | Redirect 是核心功能，不能擋在登入牆後 | `permitAll()` |
| `POST /api/auth/**` | 還沒有帳號的人才要 register，必須能進來 | `permitAll()` |
| `POST /api/urls` | 建立短網址屬於使用者資源，需要身份識別 | `authenticated()` |

**實際應用**
```java
// 📍 Where: infrastructure/security/SecurityConfig.java
// 🎯 Why: 集中管理所有路徑的存取規則，與業務邏輯分離
// ⚠️ What to notice: 不指定 HttpMethod 時，所有 method 都被放行——務必明確傳入

.authorizeHttpRequests(auth -> auth
    .requestMatchers(HttpMethod.GET, "/api/urls/**").permitAll()   // redirect：public
    .requestMatchers(HttpMethod.POST, "/api/auth/**").permitAll()  // register/login：public
    .anyRequest().authenticated()                                  // 其他全部需登入
)
```

**設計權衡**

| 優點 | 缺點 |
|---|---|
| 規則清晰，一眼看出哪些路徑開放 | 規則順序寫錯會造成安全漏洞 |
| 指定 HttpMethod 讓規則更精確 | 路徑 pattern 需與 Controller mapping 完全一致 |

**常見誤解**
- ❌ 誤解：`requestMatchers("/api/urls/**").permitAll()` 只會放行 GET
- ✅ 正解：不指定 method 時，`GET`、`POST`、`DELETE` 等全部被放行，`POST /api/urls`（建立短網址）也會跟著開放

**一句話記憶法**
> `anyRequest().authenticated()` 是保險絲——沒有明確放行的，全部擋下

---

## 3. Stateless Session（JWT 搭配）

---

**核心概念**
Spring Security 預設為每個已認證的連線建立 `HttpSession`（Stateful），但 JWT 認證不需要 server 記住狀態，應明確設為 `STATELESS`。

**運作原理**

Stateful（Session）vs Stateless（JWT）類比：

```
Session（名單制）：
  User 登入 → Server A 在記憶體建立 session
  下次 request → Load Balancer 導到 Server B
  Server B 沒有 session → 使用者被登出 ❌

JWT（手環制）：
  User 登入 → Server 簽發 JWT，client 自己保管
  下次 request → JWT 隨 Authorization header 傳來
  任何 Server 都能驗證 → 水平擴展無痛 ✅
```

**實際應用**
```java
// 📍 Where: infrastructure/security/SecurityConfig.java
// 🎯 Why: 告訴 Spring Security 不要建立 HttpSession，每個 request 自帶 JWT
// ⚠️ What to notice: 少了這行，Spring 仍會建立 session，浪費記憶體且與 JWT 語意衝突

.sessionManagement(session -> session
    .sessionCreationPolicy(SessionCreationPolicy.STATELESS)
)
```

**設計權衡**

| 優點 | 缺點 |
|---|---|
| 無 session 狀態，天然支援水平擴展 | Token 一旦簽發無法撤銷（到期前有效） |
| 不需 Sticky Session 或 Redis Session | Client 需自行管理 token 儲存與更新 |

**常見誤解**
- ❌ 誤解：用了 JWT 就自動 stateless，不需要額外設定
- ✅ 正解：Spring Security 預設仍會建立 session，必須明確設定 `STATELESS` 才能關掉

**一句話記憶法**
> JWT 是手環，server 是場地——場地不查名單，看手環就放人

---

## 4. 為什麼 JWT API 可以關掉 CSRF

---

**核心概念**
CSRF 攻擊依賴瀏覽器**自動帶上 cookie**，但 JWT 存在 `Authorization` header 裡，瀏覽器不會自動帶，所以 CSRF 攻擊面消失。

**運作原理**
```
CSRF 攻擊流程（Session/Cookie 情境）：
  惡意網站 → 觸發 browser 對 your-bank.com 發 request
  Browser 自動帶上 session cookie → Server 以為是你 ❌

JWT 情境：
  惡意網站 → 觸發 browser 對 your-api.com 發 request
  Browser 沒有 JWT（不在 cookie 裡）→ Server 拒絕 ✅
```

**實際應用**
```java
// 📍 Where: infrastructure/security/SecurityConfig.java
// 🎯 Why: REST API 用 JWT，不依賴 cookie，CSRF 無法發動
// ⚠️ What to notice: 若改用 cookie 存 token，就必須重新開啟 CSRF 保護

.csrf(AbstractHttpConfigurer::disable)
```

**常見誤解**
- ❌ 誤解：關掉 CSRF 是不安全的
- ✅ 正解：CSRF 保護是為了防止 cookie 被濫用；純 JWT + Authorization header 的 API 不需要它

**一句話記憶法**
> CSRF 攻擊靠的是 cookie 自動跟著跑；JWT 放在 header，惡意網站拿不到

---

## 5. 主題關聯圖

```
P2-01 UserService（BCrypt 密碼）
P2-02 AuthController（register/login 端點）
        ↓
P2-03 SecurityConfig ← 本堂課
  ├── Filter Chain（攔截點在 DispatcherServlet 之前）
  ├── authorizeHttpRequests（public vs protected routes）
  ├── SessionCreationPolicy.STATELESS（不建立 session）
  └── csrf.disable()（JWT 不需要）
        ↓
P2-04 JwtTokenProvider（簽發與驗證 token）
P2-05 SecurityContext（從 token 取出 user 關聯到資源）
```

---

## 6. 建議的下一步

1. **實作（下一個 P-task）：** P2-04 — 實作 `JwtTokenProvider`，完成 JWT 簽發（登入時）與驗證（每次 request 時），並將驗證 Filter 掛進 Filter Chain
2. **閱讀：** Spring Security 官方文件 — [Servlet Authentication Architecture](https://docs.spring.io/spring-security/reference/servlet/authentication/architecture.html)
3. **思考：** JWT 的 access token 一旦簽發就無法撤銷，如果使用者要「登出」，你會怎麼設計？

---

*此筆記由 Backend Tutor（Socratic Teaching Session）生成。*
