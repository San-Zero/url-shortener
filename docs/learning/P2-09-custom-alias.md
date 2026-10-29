# 📚 學習筆記：自訂 Alias 支援（唯一性、競態與命名空間）

> **學習日期：** 2026-06-30
> **涵蓋主題：** P2-09 自訂 alias、唯一性約束、TOCTOU 競態、DB UNIQUE、Transaction Poisoning、命名空間設計、409 Conflict、@WebMvcTest 與 Spring Security
> **學習者程度：** Intermediate

---

## 目錄
1. [Alias 的兩個角色與命名空間問題](#1-alias-的兩個角色與命名空間問題)
2. [唯一性檢查該放哪一層](#2-唯一性檢查該放哪一層)
3. [為什麼應用層的鎖擋不住競態](#3-為什麼應用層的鎖擋不住競態)
4. [兩層防禦：pre-check + DB 安全網](#4-兩層防禦pre-check--db-安全網)
5. [Transaction Poisoning：交易中止狀態](#5-transaction-poisoning交易中止狀態)
6. [命名空間設計取捨：合併欄位 vs 物理分欄](#6-命名空間設計取捨合併欄位-vs-物理分欄)
7. [Exception 翻譯的精準度](#7-exception-翻譯的精準度)
8. [@WebMvcTest 切片測試與 Spring Security](#8-webmvctest-切片測試與-spring-security)
9. [主題關聯圖](#9-主題關聯圖)
10. [建議的下一步](#10-建議的下一步)

---

## 1. Alias 的兩個角色與命名空間問題

---

**核心概念**
自訂 alias 不只是「存著好看」的欄位——它必須變成一個**可被解析（resolve）的入口**，能像 short code 一樣把使用者導向原始 URL。

**運作原理**
- 使用者送出 `customAlias = "my-promo"`，期望 `GET /api/urls/my-promo` 也能跳轉
- redirect 端點 `GET /api/urls/{shortCode}` 拿到的只是一個字串，它**長得跟自動碼一模一樣**
- 系統必須能判斷「這個字串要當 short_code 還是 custom_alias 去查」
- 衍生問題（namespace collision）：萬一 Base62 自動算出的碼，剛好等於別人手選的 alias，`/promo` 該跳去哪？

**實際應用**
```java
// 📍 Where: UrlController.redirectToOriginalUrl()
// 🎯 Why: redirect 端點不在乎傳進來的是 alias 還是自動碼，只負責「字串 → URL」
// ⚠️ What to notice: 解析邏輯全在 Service，Controller 一行都不用為 alias 改

@GetMapping("/{shortCode}")
public ResponseEntity<Void> redirectToOriginalUrl(@PathVariable String shortCode) {
    Url url = urlService.findByShortCode(shortCode)
            .orElseThrow(() -> new UrlNotFoundException("Short code not found: " + shortCode));
    return ResponseEntity.status(HttpStatus.FOUND)
            .location(URI.create(url.getOriginalUrl())).build();
}
```

**設計權衡**

| 優點 | 缺點 |
|------|------|
| 使用者可用有意義的字串記憶連結 | 自訂字串會跟自動碼搶同一個命名空間 |
| redirect 端點不需區分種類 | 必須額外設計「如何消除歧義」 |

**常見誤解**
- ❌ 誤解：alias 跟 short_code 是完全獨立的兩件事，互不影響
- ✅ 正解：兩者都是「使用者會打在網址上的字串」，本質上共用同一個命名空間，必須一起考慮唯一性

**一句話記憶法**
> "Alias 是使用者自選的門牌號，但它跟系統發的門牌號掛在同一條街上。"

---

## 2. 唯一性檢查該放哪一層

---

**核心概念**
「alias 不能重複」是一條**業務規則**，業務規則屬於 Service 層。

**運作原理**
- Controller 只管 HTTP（解析請求、回傳狀態碼）
- Repository 只管資料存取（save / find）
- 「這個 alias 能不能用」是業務判斷 → 放 Service
- 檢查手段：在 port（`UrlRepository`）加 `existsByCustomAlias`，仿照既有的 `existsByShortCode`

**實際應用**
```java
// 📍 Where: domain/port/UrlRepository.java（六角架構的 port）
// 🎯 Why: 把「能力」宣告在介面上，application 層只認 port，不認 JPA
// ⚠️ What to notice: Spring Data 會依方法名自動生成 SQL，不必手寫

boolean existsByCustomAlias(String customAlias);
Optional<Url> findByCustomAlias(String customAlias);   // 給 redirect 解析用
```

**設計權衡**

| 放置位置 | 適合嗎 | 原因 |
|----------|--------|------|
| Controller | ❌ | 業務規則漏到 HTTP 層，無法重用 |
| Service | ✅ | 業務規則的正確歸屬 |
| Repository | ❌ | 只該負責存取，不該做業務判斷 |

**常見誤解**
- ❌ 誤解：在 Controller 用 if 擋一下比較快
- ✅ 正解：業務規則放 Service，Controller 換成 gRPC / CLI 也不用重寫規則

**一句話記憶法**
> "Controller 管門面，Repository 管倉庫，業務規則永遠住在 Service。"

---

## 3. 為什麼應用層的鎖擋不住競態

---

**核心概念**
`synchronized` 只鎖單一 JVM，在水平擴展的多實例環境下無法保證跨實例的唯一性——唯一性要交給所有實例共用的權威：資料庫。

**運作原理**
- 「先檢查 exists、再 save」之間有空窗，這叫 **TOCTOU**（Time-Of-Check to Time-Of-Use）
- 正式環境會有多個 app 實例並排在 load balancer 後面
- 請求 A 打到實例 1、請求 B 打到實例 2，各自的 Java 鎖管不到對方
- DB 的 `UNIQUE` 約束由 unique index 支撐，「檢查 + 寫入」在 DB 引擎內是**原子**的，且只對單一索引項目做極短暫鎖定——它天生就被所有實例共用

**實際應用**
```sql
-- 📍 Where: V1__create_tables.sql
-- 🎯 Why: 唯一性的「終極防線」由 DB 強制執行，跨實例也擋得住
-- ⚠️ What to notice: 這條約束早就存在，只是程式碼之前沒利用它

custom_alias VARCHAR(50) UNIQUE,
```

**設計權衡**

| 方案 | 能跨實例嗎 | 成本 |
|------|-----------|------|
| `synchronized` / `ReentrantLock` | ❌ 只在單 JVM | 低，但無效 |
| 分散式鎖（Redis Redlock） | ✅ | 額外延遲 + 新故障點，過度工程 |
| Queue 序列化所有寫入 | ✅ | 吞吐量崩潰 |
| **DB UNIQUE 約束** | ✅ | 索引維護成本，最划算 |

**常見誤解**
- ❌ 誤解：在 Service 加鎖就能避免重複
- ✅ 正解：應用層的鎖只在單一進程有效；唯一性必須交給所有實例共用的權威（DB）

**一句話記憶法**
> "你家的門鎖鎖不了鄰居的門——唯一性要交給戶政事務所這個中央登記中心。"

---

## 4. 兩層防禦：pre-check + DB 安全網

---

**核心概念**
應用層 pre-check 負責「常見情況的友善錯誤」，DB UNIQUE 約束負責「真正競態的正確性」，兩者分工而非備援。

**運作原理**
- **第一層 pre-check**：save 前先查，處理 ~99% 的「alias 早就被用過」——給乾淨的錯誤訊息、不汙染交易
- **第二層 DB 約束 + catch**：處理那 1% 的競態（check 通過、save 前被搶先），DB 丟 `DataIntegrityViolationException`，翻譯成業務例外
- pre-check **不是為了省效能**（happy path 反而多一次 SELECT），是為了**錯誤品質**：能精準說「是 alias 撞了」，而不必去翻 DB 例外猜是哪條約束

**實際應用**
```java
// 📍 Where: UrlService.generateShortUrl()
// 🎯 Why: 兩層防禦——pre-check 顧常見情況，try-catch 當競態安全網
// ⚠️ What to notice: pre-check 放在 try 之前；同時擋 alias-vs-alias 與 alias-vs-自動碼（防劫持）

if (alias != null && (urlRepository.existsByCustomAlias(alias) || urlRepository.existsByShortCode(alias))) {
    throw new DuplicateAliasException("Alias " + alias + " is already taken");
}

Url result;
try {
    Url savedUrl = urlRepository.save(url);
    String shortCode = Base62Encoder.encode(savedUrl.getId());
    Url finalUrl = Url.builder()
            .id(savedUrl.getId()).shortCode(shortCode)
            .originalUrl(request.getOriginalUrl()).customAlias(alias)
            .userId(userId)                       // ← 第二次 save 別漏掉 userId
            .createdAt(savedUrl.getCreatedAt()).expiresAt(savedUrl.getExpiresAt())
            .build();
    result = urlRepository.save(finalUrl);
} catch (DataIntegrityViolationException e) {
    // 競態安全網（見第 7 節的精準度討論）
    if (alias != null) {
        throw new DuplicateAliasException("Alias " + alias + " is already taken");
    }
    throw e;
}
```

**設計權衡**

| 做法 | 優點 | 缺點 |
|------|------|------|
| 只靠 pre-check | 快、訊息友善 | 擋不住競態 / 多實例失效 |
| 只靠 DB UNIQUE | 100% 正確 | 原始例外醜、洩漏 DB 細節 |
| **兩層一起** | 常見友善 + 競態正確 | 多寫一點程式碼 |

**常見誤解**
- ❌ 誤解：留著 pre-check 是為了省效能（少一次失敗寫入）
- ✅ 正解：happy path 下 pre-check 反而多一次 SELECT；它真正的價值是**錯誤品質與控制流**——用例外處理「正常的撞名」是反模式

**一句話記憶法**
> "pre-check 處理正常的撞名，try-catch 只當真正競態的安全網。"

---

## 5. Transaction Poisoning：交易中止狀態

---

**核心概念**
在 PostgreSQL 中，交易裡只要有一條指令出錯，整個交易就進入「中止（aborted）」狀態，之後在同一交易內的任何指令都會被拒絕，直到 ROLLBACK。

**運作原理**
- 交易的本質是「全有或全無」（all-or-nothing）
- 中途某條 INSERT 撞 UNIQUE → 交易被標記為壞掉
- 再下指令會回 `current transaction is aborted, commands ignored until end of transaction block`
- 影響到 catch 的紀律：catch 裡**可以**翻譯例外並重新拋出（RuntimeException 逃出 `@Transactional` → Spring 自動 rollback 整筆，正好就是全有全無）；但**不能**在 catch 裡「繼續做 DB 的事」（例如改用自動碼再存一次）——交易已壞，會直接爆掉

**實際應用**
```java
// 📍 Where: UrlService 的 catch 區塊
// 🎯 Why: catch 只「翻譯 + 重拋」，讓 Spring rollback 整個交易
// ⚠️ What to notice: 想做 fallback（撞了改用別的碼）必須開「新的交易」，不能在這裡硬幹

} catch (DataIntegrityViolationException e) {
    if (alias != null) {
        throw new DuplicateAliasException("Alias " + alias + " is already taken"); // 安全
    }
    throw e;
    // ❌ 不可以在這裡再呼叫 urlRepository.save(...)：交易已 aborted
}
```

**設計權衡**

| 在 catch 裡做的事 | 安全嗎 | 說明 |
|-------------------|--------|------|
| 翻譯例外並重拋 | ✅ | 觸發整筆 rollback，符合 all-or-nothing |
| 記 log、組錯誤訊息 | ✅ | 不碰 DB |
| 再次查詢 / 寫入 DB | ❌ | 交易已中止，指令會被拒 |

**常見誤解**
- ❌ 誤解：catch 住例外後，交易就「恢復正常」可以繼續用
- ✅ 正解：PostgreSQL 的交易一旦出錯就整筆中止，catch 只能收尾（翻譯/log）然後讓它 rollback

**一句話記憶法**
> "交易出錯就像填壞的正式表單——只能整張作廢重來，不能在壞掉的表上接著寫。"

---

## 6. 命名空間設計取捨：合併欄位 vs 物理分欄

---

**核心概念**
要讓「自動碼」與「自訂 alias」不互踩，有兩條主路：合併成單一命名空間，或物理分成兩個欄位——各有取捨，本專案選「分欄 + resolution 優先順序 + 寫入時跨欄唯一性檢查」。

**運作原理**
- **合併（alias 直接當 short_code）**：redirect 解析簡單，但自動碼 `Base62(id)` 可能撞到早被搶走的 alias，害**無辜使用者**建立普通短網址時失敗
- **物理分欄（本專案，schema 既有）**：`short_code` 與 `custom_alias` 各自 UNIQUE，自動碼 `"d"` 與 alias `"d"` 住不同欄、不打架——但 redirect `/d` 會**歧義**（兩欄都可能有 `"d"`）
- **消歧義 = 兩根支柱**：
  - 寫入時**跨欄唯一性檢查**：~~建立 alias 時同時檢查 `existsByCustomAlias || existsByShortCode`，讓同一字串不可能同時存在於兩欄~~
    > ⚠️ **更正（2026-10-16，P3.5-01）：上面這句宣稱是錯的。** 那個檢查只在**建立 alias** 時執行，只看得到當下已存在的資料；
    > 但 `short_code` 欄在之後**每一次建立短網址**時都會被寫入，而那條路徑（產碼迴圈）當時只查 `RESERVED`、不查 alias。
    > 序列走到 `Base62(386) = "go"` 時，陌生人的新 URL 就拿到 short_code `go`，搭配下面「先查 short_code」的優先順序，
    > 既有的 alias `go` 會**靜默地**轉去陌生人的網址（review `docs/code-review-2026-10-16.md` §F1）。
    > **教訓：檢查只保護它所在的那條寫入路徑。** 驗證不變式要問「有哪些寫入路徑會讓它變假」，不是「我在哪裡檢查過它」。
    > 修法（P3.5-01）：產碼迴圈也跳過已是 alias 的 code（`UrlService.isTaken`）——兩條路徑都查另一欄；
    > 精確的不變式是「同一字串不可指向兩個**不同**的 URL」，「同時建 alias 與產生同值 code」的 race 為明文接受的取捨。
  - redirect 的**優先順序**（查詢規則）：先查 `short_code`、再 fallback 查 `custom_alias`

**實際應用**
```java
// 📍 Where: UrlService.findAndCache()
// 🎯 Why: 支柱二——先 short_code 後 alias（hot path 優先）
// ⚠️ What to notice: cache 用傳進來的原始字串當 key，完全不必區分種類

private Optional<Url> findAndCache(String shortCode) {
    Optional<Url> storedUrlOptional = urlRepository.findByShortCode(shortCode)
            .or(() -> urlRepository.findByCustomAlias(shortCode));   // ← fallback 查 alias
    storedUrlOptional.ifPresent(url -> {
        if (url.isExpired()) {
            throw new UrlExpiredException("This url has expired.");
        }
        cacheService.set(shortCode, url.getOriginalUrl(), url.getExpiresAt());
    });
    return storedUrlOptional;
}
```

**設計權衡**

| 方案 | 命名自由 | redirect 邏輯 | 代價 |
|------|----------|---------------|------|
| 合併單欄 | 中 | 超簡單（永遠查 short_code） | 自動碼撞 alias，傷無辜使用者 |
| 分欄 + 強制字元（如 `-`/`_`） | ❌ 受限 | 看字元就分流 | 使用者命名不自由 |
| **分欄 + 優先順序 + 跨欄檢查** | ✅ 完全自由 | fallback 查兩欄 | 程式碼較多、跨欄競態僅應用層把關；**兩條寫入路徑都要查另一欄**（P2-09 時只做了 alias 那側，P3.5-01 補上） |

**常見誤解**
- ❌ 誤解：把 alias 跟自動碼塞進同一欄，衝突就「消失」了
- ✅ 正解：衝突沒消失，只是從「兩欄之間」搬到「同一欄裡：自動碼 vs alias」，而且搬到會傷無辜使用者的位置

**一句話記憶法**
> "分欄解決了打架，但留下歧義；跨欄唯一性檢查才是真正消歧義的那一刀。"

---

## 7. Exception 翻譯的精準度

---

**核心概念**
catch 把底層例外翻譯成業務例外時，要**依賴自己掌控的應用狀態**來判斷原因，不要依賴下游系統（DB）的錯誤格式。

**運作原理**
- 原始寫法把**任何** `DataIntegrityViolationException` 都翻成「alias 重複」
- 但若使用者**沒給 alias**（`alias == null`）卻因別的原因撞約束，會回出 `"Alias null is already taken"`——一件使用者根本沒做的事
- 修法用 `alias != null` 當守衛：有 alias 才翻譯成 409，否則原樣重拋
- 為何不去 parse DB 的 constraint 名稱？那是 PostgreSQL 的**實作細節**，換 DB / 改命名就失效（leaky abstraction）；而 `alias` 是你自己的變數，永遠穩定

**實際應用**
```java
// 📍 Where: UrlService catch 區塊
// 🎯 Why: 用「自己掌控的 alias 變數」判斷，而非 DB 錯誤字串
// ⚠️ What to notice: alias == null 時原樣重拋，交給通用 handler（500）

} catch (DataIntegrityViolationException e) {
    if (alias != null) {
        throw new DuplicateAliasException("Alias " + alias + " is already taken");
    }
    throw e;
}
```

**設計權衡**

| 判斷依據 | 穩定性 | 說明 |
|----------|--------|------|
| `alias != null`（應用狀態） | ✅ 高 | 不依賴 DB，跨 DB 廠商都對 |
| parse constraint 名稱（DB 字串） | ❌ 脆弱 | 換 DB / 改命名 / 升版就失效 |

**常見誤解**
- ❌ 誤解：catch 到 DataIntegrityViolationException 就一定是 alias 重複
- ✅ 正解：那個例外可能來自任何約束；要用自己掌控的狀態判斷原因，並對「非預期」的情況原樣重拋

**一句話記憶法**
> "依賴你自己手上的變數，別依賴下游系統的脾氣。"

---

## 8. @WebMvcTest 切片測試與 Spring Security

---

**核心概念**
`@WebMvcTest` 是只載入 web 層的「切片測試」，它會套用 Spring Boot 的**預設 security**，但**不會**載入你自訂的 `SecurityConfig`，導致請求被擋下（GET → 401、POST → 403/CSRF）。

**運作原理**
- 自訂的 `SecurityConfig` 是 `@Configuration`，不在 `@WebMvcTest` 的切片範圍 → 那些 `permitAll()` 規則在測試裡沒生效
- 退回預設策略：所有請求要認證（GET 沒帶身分 → 401）、POST 預設要 CSRF token（沒帶 → 403）
- controller 切片測試的**職責**是測 controller 邏輯（狀態碼、JSON、validation），不是測 security → 最乾淨的修法是把 security filter 從切片拿掉
- 連帶陷阱：拿掉 filter 後，`Principal` 參數會是 null，`principal.getName()` 會 NPE（500）→ 需手動塞 Principal

**實際應用**
```java
// 📍 Where: UrlControllerTest
// 🎯 Why: 關掉 security filter，讓切片只測 controller 本身
// ⚠️ What to notice: POST happy path 要手動提供 Principal，否則 principal.getName() NPE

@WebMvcTest(UrlController.class)
@AutoConfigureMockMvc(addFilters = false)        // ← 移除 security filter chain
public class UrlControllerTest {
    // ...
    mockMvc.perform(post("/api/urls")
            .principal(() -> "test@example.com")  // ← Principal 是 functional interface，lambda 即可
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"originalUrl\": \"https://example.com\"}"))
            .andExpect(status().isCreated());
}
```

**設計權衡**

| 修法 | 優點 | 缺點 |
|------|------|------|
| `@AutoConfigureMockMvc(addFilters = false)` | 聚焦 controller 邏輯、無需額外依賴 | 不驗證真實 security 行為 |
| `spring-security-test` + `@WithMockUser` + `.with(csrf())` | 貼近真實認證流程 | 多一個依賴、設定較繁 |

**常見誤解**
- ❌ 誤解：測試失敗一定是 assertion 寫錯
- ✅ 正解：先看「實際狀態碼是什麼」——401/403 是 Spring Security 的指紋，問題在測試環境而非 controller

**一句話記憶法**
> "切片測試只載入半套——它有預設 security，卻沒有你的 SecurityConfig。"

---

## 9. 主題關聯圖

```
              ┌────────────────────────────┐
              │      CreateUrlRequest       │
              │  customAlias (@Size max=50) │ ← 輸入驗證
              └─────────────┬──────────────┘
                            │
                            ▼
        ┌───────────────────────────────────────────┐
        │              UrlService                    │
        │  generateShortUrl()                        │
        │                                            │
        │  ① pre-check（支柱一・治本）               │
        │     existsByCustomAlias || existsByShortCode│
        │       → DuplicateAliasException             │
        │                                            │
        │  ② try { save × 2 }                        │
        │     catch DataIntegrityViolationException   │
        │       if (alias != null) → 409  else throw │ ← 競態安全網 + 精準度
        └───────────────┬───────────────────────────┘
                        │                       ▲
                        ▼                       │ 全有或全無
        ┌───────────────────────────┐   ┌──────┴───────────────┐
        │   urls (PostgreSQL)        │   │  @Transactional       │
        │   short_code  UNIQUE       │   │  出錯 → 整筆 rollback  │
        │   custom_alias UNIQUE      │   │  (transaction aborted) │
        └───────────────┬───────────┘   └───────────────────────┘
                        │
       Redirect 解析（支柱二・優先順序）
                        │
        ┌───────────────▼───────────────────────────┐
        │  findAndCache(code)                        │
        │   findByShortCode(code)                    │ ← 先查自動碼
        │     .or(findByCustomAlias(code))           │ ← 再 fallback 查 alias
        │   cache.set(code, url, expiresAt)          │
        └───────────────┬───────────────────────────┘
                        │
                        ▼
        ┌───────────────────────────────┐
        │     GlobalExceptionHandler     │
        │  DuplicateAliasException → 409 │ ← "與現有資源衝突"
        └───────────────────────────────┘

  測試面：@WebMvcTest 套預設 security（401/403）→ addFilters=false + 手動 Principal

  P1-08 (REST Controller) ←先備← P2-09 (自訂 alias) →後續→ P2-10 (Testcontainers 整合測試)
```

---

## 10. 建議的下一步

1. **實作（下一個 P-task）：** P2-10 用 Testcontainers 寫整合測試——這次的「跨欄唯一性 / 競態安全網 / alias redirect」正好需要**真的 PostgreSQL + Redis** 才驗得徹底（單元測試的 mock 驗不到 DB UNIQUE 與 transaction 行為）。
2. **閱讀：** [RFC 9110 §15.5.10 — 409 Conflict](https://www.rfc-editor.org/rfc/rfc9110#name-409-conflict) 與 [RFC 3986 — Unreserved Characters](https://www.rfc-editor.org/rfc/rfc3986#section-2.3)。
3. **思考：** 本筆記第 6 節提到「跨欄唯一性只在應用層把關，DB 接不住跨欄競態」。如果要讓它在 DB 層也原子化，你會怎麼設計（提示：一張所有碼共用的單欄 UNIQUE「登記表」）？這個強化值得嗎？

---

*此筆記由 Backend Tutor（Socratic Teaching Session）生成。*
