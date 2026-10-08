# 📚 學習筆記：將 URL 建立關聯到登入使用者

> **學習日期：** 2026-06-28
> **涵蓋主題：** P2-05 — 從 SecurityContext 取得當前使用者、Service 層跨 Repository 協作、Principal 介面、單元測試更新
> **學習者程度：** Intermediate

---

## 目錄
1. [為什麼需要關聯 user_id](#1-為什麼需要關聯-userid)
2. [SecurityContext 的資料流](#2-securitycontext-的資料流)
3. [Principal 介面：取得當前使用者](#3-principal-介面取得當前使用者)
4. [Service 層改動：跨 Repository 協作](#4-service-層改動跨-repository-協作)
5. [Controller 層改動：注入 Principal](#5-controller-層改動注入-principal)
6. [單元測試更新策略](#6-單元測試更新策略)
7. [設計決策總結](#7-設計決策總結)
8. [主題關聯圖](#8-主題關聯圖)
9. [建議的下一步](#9-建議的下一步)

---

## 1. 為什麼需要關聯 user_id

---

**核心概念**
在 P2-05 之前，`POST /api/urls` 建立短網址時，`userId` 永遠是 `null`。雖然 JWT 認證已經擋住了未登入的請求，但系統不知道**誰**建立了這個短網址。

**業務價值**
- **管理：** 使用者能在 dashboard 看到「我建的所有短網址」（未來 P3 功能）
- **權限：** 只有建立者能刪除或修改自己的短網址
- **分析：** 可以統計每個使用者建了多少連結

**改動前後對比**
```
改動前：Request → Controller → UrlService → save(Url{userId=null})
改動後：Request → Controller(取出email) → UrlService(查出userId) → save(Url{userId=99})
```

---

## 2. SecurityContext 的資料流

---

**核心概念**
P2-04 實作的 `JwtAuthenticationFilter` 已經把 email 存進 `SecurityContextHolder`。P2-05 只是把這個資訊「取出來用」。

**完整資料流**
```
1. 使用者登入 → 拿到 JWT token（payload 裡有 email）

2. 使用者發 POST /api/urls，帶 Authorization: Bearer <token>

3. JwtAuthenticationFilter:
   token → validateToken() → getEmailFromToken() → "user@example.com"
   → new UsernamePasswordAuthenticationToken("user@example.com", null, [])
   → SecurityContextHolder.getContext().setAuthentication(authToken)

4. UrlController:
   → Principal principal（Spring 自動從 SecurityContext 注入）
   → principal.getName() → "user@example.com"

5. UrlService:
   → userRepository.findByEmail("user@example.com") → User{id=99}
   → Url.builder().userId(99L).build()
```

**一句話記憶法**
> "Filter 存進去，Controller 取出來，Service 拿去用。"

---

## 3. Principal 介面：取得當前使用者

---

**核心概念**
`java.security.Principal` 是 Java 標準介面，代表「當前操作的主體」。Spring Security 會自動將 `SecurityContext` 中的認證資訊包裝成 `Principal` 注入到 Controller 方法參數。

**為什麼用 `Principal` 而不是直接呼叫 `SecurityContextHolder`？**

| 方式 | 程式碼 | 優缺點 |
|------|--------|--------|
| `Principal`（我們選的） | `principal.getName()` | 乾淨、可測試、不綁定 Spring Security |
| `SecurityContextHolder` | `SecurityContextHolder.getContext().getAuthentication().getName()` | 冗長、靜態呼叫難以 mock |
| `@AuthenticationPrincipal` | `@AuthenticationPrincipal String email` | 需要自訂 `UserDetails`，目前架構不需要 |

**實際應用**
```java
// 📍 Where: interfaces/rest/UrlController.java
// 🎯 Why: 從 SecurityContext 取得當前登入者的 email
// ⚠️ What to notice: getName() 回傳的是 Filter 中設定的第一個參數（email）

@PostMapping
public ResponseEntity<CreateUrlResponse> createShortUrl(
        @Valid @RequestBody CreateUrlRequest request,
        Principal principal) {          // Spring 自動注入

    String email = principal.getName(); // 取出 email
    CreateUrlResponse response = urlService.generateShortUrl(request, email);
    return ResponseEntity.status(HttpStatus.CREATED).body(response);
}
```

**`getName()` 為什麼回傳 email？**
回顧 `JwtAuthenticationFilter` 第 43 行：
```java
new UsernamePasswordAuthenticationToken(email, null, Collections.emptyList());
//                                      ^^^^^ 第一個參數 = principal
```
`UsernamePasswordAuthenticationToken` 的第一個參數就是 `principal`，所以 `getName()` 回傳的就是我們傳入的 email。

---

## 4. Service 層改動：跨 Repository 協作

---

**核心概念**
`UrlService` 現在需要和兩個 Repository 協作：`UrlRepository`（儲存 URL）和 `UserRepository`（用 email 查 userId）。

**實際應用**
```java
// 📍 Where: application/service/UrlService.java
// 🎯 Why: 業務邏輯「用 email 找到 user，取出 userId」屬於 Service 層職責
// ⚠️ What to notice: 建構子注入兩個 repository，Spring 自動 wire

private final UrlRepository urlRepository;
private final UserRepository userRepository;

public UrlService(UrlRepository urlRepository, UserRepository userRepository) {
    this.urlRepository = urlRepository;
    this.userRepository = userRepository;
}

@Transactional
public CreateUrlResponse generateShortUrl(CreateUrlRequest request, String email) {
    Long userId = userRepository.findByEmail(email)
            .map(User::getId)
            .orElse(null);

    Url url = Url.builder()
            .originalUrl(request.getOriginalUrl())
            .customAlias(alias)
            .userId(userId)    // 關鍵：寫入 userId
            .createdAt(ZonedDateTime.now())
            .build();
    // ...
}
```

**為什麼在 Service 查 user，不在 Controller 查？**

| 方式 | 說明 |
|------|------|
| Controller 查 user，傳 userId 給 Service | Controller 承擔了業務邏輯（「email → userId」的對應關係），違反職責分離 |
| **Service 查 user（我們選的）** | Controller 只負責取出 email 傳遞，業務邏輯留在 Service |

**`orElse(null)` 的防禦性設計**
理論上走到 `generateShortUrl` 時，JWT 已經驗證通過，email 一定存在於資料庫。但加上 `orElse(null)` 是防禦性寫法，避免因為資料不一致（例如使用者刪除帳號但 token 還沒過期）而拋出未處理的例外。

---

## 5. Controller 層改動：注入 Principal

---

**核心概念**
Controller 的改動非常小——只加了一個參數和一行取值。這正好體現了好的分層設計：每一層只做自己的事。

**改動對比**
```java
// 改動前：
public ResponseEntity<CreateUrlResponse> createShortUrl(
        @Valid @RequestBody CreateUrlRequest request) {
    CreateUrlResponse response = urlService.generateShortUrl(request);

// 改動後：
public ResponseEntity<CreateUrlResponse> createShortUrl(
        @Valid @RequestBody CreateUrlRequest request,
        Principal principal) {
    String email = principal.getName();
    CreateUrlResponse response = urlService.generateShortUrl(request, email);
```

Controller 不知道也不關心 email 後續怎麼用——它只是個「搬運工」，把 SecurityContext 裡的資訊傳給 Service。

---

## 6. 單元測試更新策略

---

**核心概念**
`UrlService` 的建構子和 `generateShortUrl` 簽名都改了，所有測試必須同步更新。但 unit test 的精神不變：**每一層只測自己的邏輯，用 mock 取代依賴。**

**改動要點**
```java
// 📍 Where: test/.../service/UrlServiceTest.java
// 🎯 Why: 反映 UrlService 新的依賴和方法簽名

// 1. 多 mock 一個 UserRepository
UrlRepository mockRepo = mock(UrlRepository.class);
UserRepository mockUserRepo = mock(UserRepository.class);
UrlService service = new UrlService(mockRepo, mockUserRepo);

// 2. mock findByEmail 回傳假 user
User fakeUser = User.builder().id(99L).email("test@test.com").build();
when(mockUserRepo.findByEmail("test@test.com")).thenReturn(Optional.of(fakeUser));

// 3. 呼叫時傳入 email
CreateUrlResponse response = service.generateShortUrl(request, "test@test.com");
```

**為什麼 email 直接用字串就好？**
在 unit test 裡，不需要真的 JWT 或 SecurityContext。`UrlService` 只知道「給我一個 email 字串」，它不關心 email 從哪來。這就是分層的好處：每層可以獨立測試。

**進階驗證（可選）**
用 `ArgumentCaptor` 捕捉傳給 `urlRepository.save()` 的 `Url` 物件，驗證 `userId` 確實被帶入：
```java
ArgumentCaptor<Url> captor = ArgumentCaptor.forClass(Url.class);
verify(mockRepo, times(2)).save(captor.capture());
Url firstSave = captor.getAllValues().get(0);
assertThat(firstSave.getUserId()).isEqualTo(99L);
```

---

## 7. 設計決策總結

---

| 決策 | 選擇 | 理由 |
|------|------|------|
| Controller 如何取得使用者 | `Principal` 參數注入 | 比 `SecurityContextHolder` 靜態呼叫更乾淨、可測試 |
| 在哪一層查 user | Service 層 | 「email → userId」是業務邏輯，不屬於 Controller |
| email 找不到 user 怎麼辦 | `orElse(null)` | 防禦性寫法，避免 token 過期前帳號被刪的邊界情況 |
| Service 傳入 email 還是 userId | email | Controller 不應該承擔查詢職責，傳原始資訊讓 Service 處理 |
| 測試裡的 email 怎麼給 | 直接傳字串 + mock UserRepository | Unit test 不依賴 SecurityContext，每層獨立測試 |

---

## 8. 主題關聯圖

```
P2-01 UserService               P2-04 JwtAuthenticationFilter
  │ (register/login)               │ (驗 token → 存 email 到 SecurityContext)
  │                                 │
  ▼                                 ▼
P2-05 Link URL to User ─────────────────────────────────
  │
  │  Controller 層：
  │    Principal principal → getName() → email
  │
  │  Service 層：
  │    userRepository.findByEmail(email) → userId
  │    Url.builder().userId(userId).build()
  │
  │  Test 層：
  │    mock(UserRepository) + 直接傳 email 字串
  │
  ▼
P2-06 Redis Cache（下一步）
  │ (redirect 時先查 cache)
```

---

## 9. 建議的下一步

1. **實作（下一個 P-task）：** P2-06 — 實作 Redis 快取（write-on-read caching），在 redirect 時先查 Redis，miss 再查 DB
2. **思考：** 目前 `orElse(null)` 讓 userId 可以是 null。如果業務規則改為「只有登入者能建短網址」，你會怎麼改這段邏輯？（提示：SecurityConfig 已經擋了，但 Service 層要不要再驗一次？）
3. **進階：** 試著用 `ArgumentCaptor` 補上 userId 的驗證測試，確認 `userId = 99L` 真的被寫進 Url 物件

---

*此筆記由 Backend Tutor（Socratic Teaching Session）生成。*
