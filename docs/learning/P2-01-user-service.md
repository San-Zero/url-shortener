# 📚 學習筆記：UserService — 用戶註冊與登入

> **學習日期：** 2026-06-27
> **涵蓋主題：** P2-01 `UserService`、Spring DI `@Bean`、BCrypt 密碼雜湊、Mockito 測試細節
> **學習者程度：** Intermediate

---

## 目錄

1. [UserService 的職責定義](#1-userservice-的職責定義)
2. [Spring DI 與 @Bean — PasswordEncoder 找不到的原因](#2-spring-di-與-bean--passwordencoder-找不到的原因)
3. [BCrypt 密碼雜湊](#3-bcrypt-密碼雜湊)
4. [UserRepository Port 介面](#4-userrepository-port-介面)
5. [SecurityConfig 的常見陷阱](#5-securityconfig-的常見陷阱)
6. [Mockito 測試細節](#6-mockito-測試細節)
7. [主題關聯圖](#7-主題關聯圖)
8. [建議的下一步](#8-建議的下一步)

---

## 1. UserService 的職責定義

---

**核心概念**
`UserService` 負責兩件事：`register`（驗證 email 唯一性、雜湊密碼、存入 DB）和 `login`（查找用戶、驗證密碼）。JWT 回傳是 P2-04 的工作，不在這裡。

**運作原理**
- `register`：先查 email 是否重複 → 雜湊密碼 → 建立 domain 物件 → 存入 DB
- `login`：查找 email → 比對密碼 → 回傳 `User`（Controller 之後包成 JWT）

**實作成果**

```java
// 📍 Where: application/service/UserService.java
// 🎯 Why: 封裝用戶管理的業務邏輯，與 HTTP 和 DB 實作無關
// ⚠️ What to notice: register 和 login 故意用同一個錯誤訊息——安全設計，防止攻擊者探測哪些 email 已存在

@Service
public class UserService {

    @Transactional
    public User register(RegisterRequest request) {
        if (userRepository.existsByEmail(request.getEmail())) {
            throw new IllegalArgumentException("Email already in use: " + request.getEmail());
        }
        User user = User.builder()
                .email(request.getEmail())
                .passwordHash(passwordEncoder.encode(request.getPassword()))
                .createdAt(ZonedDateTime.now())
                .build();
        return userRepository.save(user);
    }

    public User login(LoginRequest request) {
        User user = userRepository.findByEmail(request.getEmail())
                .orElseThrow(() -> new IllegalArgumentException("Invalid email or password"));

        if (!passwordEncoder.matches(request.getPassword(), user.getPasswordHash())) {
            throw new IllegalArgumentException("Invalid email or password");
        }
        return user;
    }
}
```

**設計權衡**

| 優點 | 缺點 |
|------|------|
| login/register 錯誤訊息一致，防止 email 枚舉攻擊 | 開發時 debug 較不直覺 |
| Service 不知道 JWT，職責單一 | 需要另外的 P2-04 包裝 token |

**常見誤解**
- ❌ 誤解：`register` 和 `login` 應該拋不同的例外訊息方便 debug
- ✅ 正解：相同訊息是刻意的安全設計，攻擊者無法透過錯誤訊息判斷 email 是否存在

---

## 2. Spring DI 與 @Bean — PasswordEncoder 找不到的原因

---

**核心概念**
Spring 在啟動時掃描整個 ApplicationContext，找到所有已知的 bean，然後自動注入到需要的地方。如果 `PasswordEncoder` 這個型別在容器裡找不到，就拋出 `No beans of 'PasswordEncoder' type found`。

**運作原理**
Spring 有兩種方式知道一個物件要被管理為 bean：
1. `@Component` / `@Service` / `@Repository` — 類別層級標記，Spring 自動 new 它
2. `@Bean` 方法 — 在 `@Configuration` 類別裡，開發者手動提供建構邏輯

`PasswordEncoder` 是一個 interface，Spring 不知道要 new 哪個實作、用什麼參數。所以**必須用 `@Bean` 明確宣告**。

**實作成果**

```java
// 📍 Where: infrastructure/security/SecurityConfig.java
// 🎯 Why: 讓 Spring 知道要用 BCryptPasswordEncoder(12) 作為 PasswordEncoder 的實作
// ⚠️ What to notice: 沒有 @Bean → Spring 找不到 bean → 啟動失敗

@Configuration
public class SecurityConfig {

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(12);
    }

    @Bean  // ← 這個 @Bean 不能漏！
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http.csrf(AbstractHttpConfigurer::disable)
                .authorizeHttpRequests(auth -> auth.anyRequest().permitAll());
        return http.build();
    }
}
```

**常見陷阱**
- ❌ 誤解：方法寫在 `@Configuration` 類別裡就夠了
- ✅ 正解：還需要 `@Bean`，Spring 才會呼叫這個方法並把回傳值放進容器

**一句話記憶法**
> `@Bean` 是你對 Spring 說：「這個物件由我來 new，你幫我管理它」。

---

## 3. BCrypt 密碼雜湊

---

**核心概念**
密碼不能以明文存入 DB。BCrypt 是一個單向雜湊函數，每次加鹽（salt）產生不同的雜湊值，無法反推原始密碼。

**運作原理**
- `encode(rawPassword)` → 產生一個含 salt 的雜湊字串（每次不同）
- `matches(rawPassword, encodedPassword)` → 從雜湊字串萃取 salt，重新雜湊後比對
- `BCryptPasswordEncoder(12)` 的 `12` 是 cost factor，數字越大越慢、越安全

**為什麼每次 encode 結果不同，但 matches 仍然正確？**
```
encode("password123") → "$2a$12$abc...xyz"
                              ↑
                         salt 已藏在雜湊字串裡

matches("password123", "$2a$12$abc...xyz")
  → 從字串萃取 salt "abc..."
  → 用同一個 salt 再雜湊 "password123"
  → 比對結果 ✅
```

**設計權衡**

| 優點 | 缺點 |
|------|------|
| 彩虹表攻擊無效（每個密碼都有獨立 salt） | 驗證比 MD5 慢（刻意的，防暴力破解） |
| cost factor 可調，隨硬體升級調整 | cost=12 每次約 200–400ms |

**常見誤解**
- ❌ 誤解：`encode` 兩次得到相同結果才能 `matches`
- ✅ 正解：`encode` 每次結果不同，`matches` 靠萃取 salt 重新計算

---

## 4. UserRepository Port 介面

---

**核心概念**
仿照 `UrlRepository` 的六角架構模式，在 `domain/port/` 定義介面，讓 `UserService` 只依賴抽象，不知道底層是 PostgreSQL、in-memory 還是別的。

**三層結構**

```
domain/port/UserRepository.java          ← Port（介面）
infrastructure/persistence/
  ├── UserEntity.java                    ← JPA Entity（DB 映射）
  ├── SpringDataUserRepository.java      ← Spring Data JPA
  └── JpaUserRepositoryAdapter.java      ← Port 實作（Adapter）
```

**Port 介面設計**

```java
// 📍 Where: domain/port/UserRepository.java
// 🎯 Why: UserService 透過這個介面操作用戶，不知道 JPA 的存在
public interface UserRepository {
    User save(User user);
    Optional<User> findByEmail(String email);
    boolean existsByEmail(String email);
}
```

**Adapter 的職責**：在 `domain.User`（純 Java 物件）和 `UserEntity`（JPA Entity）之間互轉，讓 domain 層保持乾淨。

**一句話記憶法**
> Port 是電源插座規格，Adapter 是插頭。Service 只認插座，不管插進來的是哪個牌子的電。

---

## 5. SecurityConfig 的常見陷阱

---

**核心概念**
加入 `spring-boot-starter-security` 後，Spring Security 預設擋住所有請求。P2-01 先用 `permitAll()` 放行全部，P2-03 再做精細設定。

**`@Bean` 缺失是最常見的錯誤**

```java
// ❌ 沒有 @Bean → Spring 不套用這個設定 → 所有 API 被擋住
public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception { ... }

// ✅ 有 @Bean → Spring 把它加進 Security Filter Chain
@Bean
public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception { ... }
```

**設計權衡**

| P2-01 的暫時設定 | P2-03 的精細設定 |
|-----------------|----------------|
| `anyRequest().permitAll()` | `/auth/**` 公開，`/api/urls` 需認證 |
| 快速讓現有 API 繼續運作 | 實際安全保護 |

---

## 6. Mockito 測試細節

---

**核心概念**
`anyString()` 只匹配非 null 的 String。當 DTO 欄位為 null 時，用 `anyString()` 設定的 stub 不會觸發，mock 物件回傳預設值（String 為 null、boolean 為 false）。

**三個常見錯誤**

### 錯誤 1：DTO 欄位為 null，stub 沒觸發

```java
// ❌ new RegisterRequest() → email = null，anyString() 不匹配 null
RegisterRequest req = new RegisterRequest();
when(passwordEncoder.encode(anyString())).thenReturn("hashed_pw");
// → encode(null) stub 不觸發 → 回傳 null → assertion 失敗

// ✅ 給 DTO 實際的值
RegisterRequest req = new RegisterRequest("test@test.com", "password123");
when(passwordEncoder.encode(anyString())).thenReturn("hashed_pw");
// → encode("password123") 觸發 → 回傳 "hashed_pw" ✅
```

### 錯誤 2：mock 了錯誤的方法

```java
// ❌ login() 呼叫 findByEmail，不是 existsByEmail
when(userRepository.existsByEmail("test@test.com")).thenReturn(false);

// ✅ mock 正確的方法
when(userRepository.findByEmail("test@test.com")).thenReturn(Optional.of(stored));
```

### 錯誤 3：測試通過但原因錯誤

上面的錯誤 2 中，測試可能還是 pass——因為 `findByEmail` 沒被 mock，回傳 `Optional.empty()`，service 拋出「找不到 email」的例外。測試期望拋例外，剛好通過，但測的是錯的情境。

**正確的 `login_wrongPassword_throws`**

```java
// 📍 Where: test/.../service/UserServiceTest.java
// ⚠️ What to notice: 必須 mock findByEmail 才能讓流程走到密碼比對那一步

@Test
void login_wrongPassword_throws() {
    User stored = User.builder().id(1L).email("test@test.com")
            .passwordHash("hashed_pw").createdAt(ZonedDateTime.now()).build();

    LoginRequest req = new LoginRequest("test@test.com", "wrong_password");

    when(userRepository.findByEmail("test@test.com")).thenReturn(Optional.of(stored));
    when(passwordEncoder.matches("wrong_password", "hashed_pw")).thenReturn(false);

    assertThrows(IllegalArgumentException.class, () -> userService.login(req));
}
```

**設計權衡**

| `anyString()` | `any()` |
|---------------|---------|
| 只匹配非 null String | 匹配任何值（含 null） |
| 更精確，能抓到不該傳 null 的 bug | 更寬鬆，適合不在乎值的情境 |

**一句話記憶法**
> 「給 DTO 真實的值，mock 正確的方法，測試才在測你真正想測的行為。」

---

## 7. 主題關聯圖

```
[RegisterRequest / LoginRequest]   ← application/dto/（輸入邊界）
           │  @AllArgsConstructor 讓測試可以設值
           ▼
[UserService]                      ← application/service/（業務邏輯）
  │  register(): existsByEmail → encode → save
  │  login(): findByEmail → matches → return User
  │
  ├──► [PasswordEncoder]           ← SecurityConfig @Bean 提供
  │         BCryptPasswordEncoder(12)
  │
  └──► [UserRepository port]       ← domain/port/（抽象）
              │
              ▼
       [JpaUserRepositoryAdapter]  ← infrastructure/persistence/（實作）
              │  User ↔ UserEntity 互轉
              ▼
       [SpringDataUserRepository]  ← JPA magic
              │
              ▼
       [PostgreSQL users table]    ← 已存在於 V1__create_tables.sql ✅

P2-01 ──► P2-02 (AuthController)
      └──► P2-04 (JwtTokenProvider：login 的回傳改成 token)
```

---

## 8. 建議的下一步

1. **實作（P2-02）：** 建立 `AuthController`，對外暴露 `POST /auth/register` 和 `POST /auth/login` endpoint
2. **實作（P2-03）：** 精細化 `SecurityConfig`，區分公開路由（`/auth/**`、`GET /{shortCode}`）和需認證路由（`POST /api/urls`）
3. **思考（P2-04）：** `login()` 目前回傳 `User` 物件。加入 JWT 後，`AuthController` 應該怎麼把 `User` 包裝成 token 回傳給前端？

---

*此筆記由 Backend Tutor（Socratic Teaching Session）生成。*
