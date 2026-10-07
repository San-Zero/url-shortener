# 📚 學習筆記：URL 過期檢查（Redirect 流程中的時間判斷）

> **學習日期：** 2026-06-29
> **涵蓋主題：** P2-08 URL 過期檢查、Cache TTL 對齊、HTTP 410 語意、Bean Validation @Future
> **學習者程度：** Intermediate

---

## 目錄
1. [Cache Hit 不等於資料有效](#1-cache-hit-不等於資料有效)
2. [Redis TTL 對齊策略](#2-redis-ttl-對齊策略)
3. [Redirect 流程中的過期檢查](#3-redirect-流程中的過期檢查)
4. [Exception 設計：具體 vs 通用](#4-exception-設計具體-vs-通用)
5. [HTTP 410 Gone vs 404 Not Found](#5-http-410-gone-vs-404-not-found)
6. [輸入驗證：@Future](#6-輸入驗證future)
7. [主題關聯圖](#7-主題關聯圖)
8. [建議的下一步](#8-建議的下一步)

---

## 1. Cache Hit 不等於資料有效

---

**核心概念**
快取命中只代表「這筆資料在快取裡」，不代表「這筆資料在業務上仍然有效」。

**運作原理**
- Redis 裡只存了 `shortCode → originalUrl`（純字串），沒有 `expiresAt` 資訊
- 如果 cache TTL 跟 URL 的過期時間沒有對齊，cache 可能在 URL 過期後繼續提供「髒資料」
- 類比：桌上的便利貼寫著「會議室 A 在 3 樓」，但會議室上週已經搬到 5 樓了——便利貼（cache）給的資訊是舊的

**實際應用**
```java
// 📍 Where: UrlService.findByShortCode()
// 🎯 Why: cache hit 時直接 redirect，但如果 cache 裡有過期 URL 的資料就會出問題
// ⚠️ What to notice: cache 回傳的只有 originalUrl 字串，無法判斷過期

public Optional<Url> findByShortCode(String shortCode) {
    return cacheService.get(shortCode)          // 只拿到 originalUrl 字串
            .map(originalUrl -> Url.builder()
                    .shortCode(shortCode)
                    .originalUrl(originalUrl)
                    .build())
            .or(() -> findAndCache(shortCode));  // cache miss 才查 DB
}
```

**設計權衡**

| 優點 | 缺點 |
|------|------|
| 純字串存取效能最高 | 無法在 cache hit 時做業務判斷 |
| 結構簡單不需序列化 | 需要靠 TTL 對齊來保證資料有效性 |

**常見誤解**
- ❌ 誤解：cache hit 就代表資料一定是最新且有效的
- ✅ 正解：cache hit 只代表資料存在於快取中，有效性取決於 TTL 是否正確對齊業務語意

**一句話記憶法**
> "Cache hit 是「找到了」，不是「還能用」——TTL 對齊才是資料有效性的保證。"

---

## 2. Redis TTL 對齊策略

---

**核心概念**
讓 Redis 的 key 過期時間與 URL 的 `expiresAt` 對齊，使 cache 自動在 URL 過期時淘汰資料。

**運作原理**
- 寫入 cache 時，TTL = `min(URL 剩餘時間, 預設 TTL)`
- URL 3 小時後過期，預設 TTL 24 小時 → TTL 設 3 小時（避免 21 小時的髒資料）
- URL 30 小時後過期，預設 TTL 24 小時 → TTL 設 24 小時（正常淘汰）
- URL 永不過期（`expiresAt` 為 null）→ TTL 設預設 24 小時
- URL 已過期 → 不寫入 cache

**實際應用**
```java
// 📍 Where: RedisCacheService.set(String, String, ZonedDateTime)
// 🎯 Why: 讓 cache TTL 與 URL 過期時間對齊，避免服務過期資料
// ⚠️ What to notice: 用秒為單位避免截斷（toHours() 會把 45 分鐘截成 0）

public void set(String shortCode, String originalUrl, ZonedDateTime expiresAt) {
    if (expiresAt == null) {
        set(shortCode, originalUrl);    // 永不過期 → 用預設 TTL
        return;
    }

    long remainingSeconds = Duration.between(ZonedDateTime.now(), expiresAt).toSeconds();
    if (remainingSeconds <= 0) {
        stringRedisTemplate.delete(URL_CACHE_PREFIX + shortCode);  // 已過期 → 不 cache
        return;
    }

    long defaultSeconds = Duration.ofHours(defaultExpiration).toSeconds();
    long ttl = Math.min(remainingSeconds, defaultSeconds);
    stringRedisTemplate.opsForValue()
            .set(URL_CACHE_PREFIX + shortCode, originalUrl, Duration.ofSeconds(ttl));
}
```

**設計權衡**

| 優點 | 缺點 |
|------|------|
| 不需改變 cache 資料結構（仍然存純字串） | 如果 URL 的過期時間被延長，cache 不會知道 |
| 過期 URL 自動從 cache 消失 | 需要在每次 cache 寫入時計算 TTL |
| cache hit = URL 有效，邏輯簡潔 | 時間精度依賴 `ZonedDateTime.now()` 的一致性 |

**常見誤解**
- ❌ 誤解：用 `toHours()` 計算 TTL 就夠了
- ✅ 正解：`toHours()` 會截斷不足一小時的部分（45 分鐘 → 0 小時），必須用 `toSeconds()` 避免精度損失

**一句話記憶法**
> "TTL 對齊就是讓便利貼跟真實資料同時過期——貼完就忘，不用回頭檢查。"

---

## 3. Redirect 流程中的過期檢查

---

**核心概念**
在 cache miss → 查 DB 的路徑上，加入過期檢查，擋住已過期的 URL 不被 redirect。

**運作原理**
```
GET /{shortCode}
  │
  ├── Redis cache hit  → URL 一定還沒過期（TTL 已對齊）→ redirect ✅
  │
  └── Redis cache miss → 查 DB
                           ├── 找到，且未過期 → 寫入 cache（TTL 對齊）→ redirect ✅
                           ├── 找到，但已過期 → 拋出 UrlExpiredException ❌
                           └── 找不到 → 回傳 404 ❌
```

**實際應用**
```java
// 📍 Where: UrlService.findAndCache()
// 🎯 Why: cache miss 時查 DB，必須在 cache 之前檢查過期狀態
// ⚠️ What to notice: 過期檢查在 cache 寫入之前，確保不會 cache 過期資料

private Optional<Url> findAndCache(String shortCode) {
    Optional<Url> storedUrlOptional = urlRepository.findByShortCode(shortCode);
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

| 優點 | 缺點 |
|------|------|
| 過期 URL 絕不會被 redirect | DB 查到的資料可能是過期的，需要額外判斷 |
| 過期 URL 不會被寫入 cache | 過期檢查依賴 domain model 的 `isExpired()` |

**常見誤解**
- ❌ 誤解：cache 層和 service 層的過期檢查是重複的
- ✅ 正解：cache 層判斷「要不要存」（資源策略），service 層判斷「要不要導向使用者」（業務規則），職責不同

**一句話記憶法**
> "Cache 管存放，Service 管放行——兩道關卡各司其職。"

---

## 4. Exception 設計：具體 vs 通用

---

**核心概念**
Exception 的粒度決定了前端能區分多少種錯誤情境，選擇具體的 exception 讓 API 語意更清晰。

**運作原理**
- `Url` domain model 有 `isExpired()`（過期）和 `isAvailable()`（isActive + 未過期）
- 通用的 `UrlNotAvailableException` 涵蓋所有情況，但前端無法區分原因
- 具體的 `UrlExpiredException` 讓前端知道 **為什麼** 不可用

**實際應用**
```java
// 📍 Where: domain/exception/UrlExpiredException.java
// 🎯 Why: 具體的 exception 讓 GlobalExceptionHandler 能回傳精確的 HTTP status 和 error code
// ⚠️ What to notice: P4-04 軟刪除時再加 UrlDeactivatedException，不需要現在過度設計

public class UrlExpiredException extends RuntimeException {
    public UrlExpiredException(String message) {
        super(message);
    }
}
```

**設計權衡**

| 方案 | 優點 | 缺點 |
|------|------|------|
| 通用 `UrlNotAvailableException` | 一個 exception 涵蓋所有情況 | 前端無法區分原因 |
| 具體 `UrlExpiredException` | 語意清晰，可對應不同 HTTP status | 隨情境增加，exception class 也增加 |

**常見誤解**
- ❌ 誤解：先做通用的 exception，以後再拆分
- ✅ 正解：從具體開始，需要時再抽象——避免過早泛化遮蓋了有用的語意

**一句話記憶法**
> "Exception 越具體，前端越能告訴使用者發生了什麼事。"

---

## 5. HTTP 410 Gone vs 404 Not Found

---

**核心概念**
410 Gone 表示資源**曾經存在但已不可用**，404 表示資源**可能從未存在**。

**運作原理**
- 404 Not Found：伺服器不知道這個資源是什麼，可能從來沒有存在過
- 410 Gone：資源曾經有效，但現在永久不可用了
- 對前端來說：404 → 顯示「找不到頁面」；410 → 顯示「這個連結已經失效」

**實際應用**
```java
// 📍 Where: GlobalExceptionHandler
// 🎯 Why: 讓前端能區分「不存在」和「已過期」，提供不同的使用者體驗
// ⚠️ What to notice: 410 的語意是「曾經有效，現在不可用」

@ExceptionHandler(UrlExpiredException.class)
public ResponseEntity<ErrorResponse> handleUrlExpired(UrlExpiredException ex) {
    ErrorResponse body = ErrorResponse.builder()
            .status(HttpStatus.GONE.value())     // 410
            .error("URL_EXPIRED")
            .message(ex.getMessage())
            .build();
    return ResponseEntity.status(HttpStatus.GONE).body(body);
}
```

**設計權衡**

| 情境 | 適合的 status code | 語意 |
|------|-------------------|------|
| shortCode 根本不存在 | 404 Not Found | 從來沒建立過 |
| shortCode 存在但已過期 | 410 Gone | 曾經有效，現在失效 |

**常見誤解**
- ❌ 誤解：404 可以用在所有「拿不到資源」的情境
- ✅ 正解：410 提供更精確的語意，讓客戶端知道資源是「消失了」而不是「沒找到」

**一句話記憶法**
> "404 是「沒聽過這個人」，410 是「他以前在這裡，但已經離開了」。"

---

## 6. 輸入驗證：@Future

---

**核心概念**
在系統邊界用 Bean Validation 擋住不合理的輸入，確保 `expiresAt` 必須是未來的時間。

**運作原理**
- `@Future` 是 JSR 380 Bean Validation 提供的 annotation
- 會在 Controller 的 `@Valid` 觸發時自動檢查
- 如果時間不是未來 → 回傳 400 Bad Request，請求不會進入 Service 層

**實際應用**
```java
// 📍 Where: CreateUrlRequest (DTO)
// 🎯 Why: 在系統邊界擋住不合理的過期時間
// ⚠️ What to notice: @Future 搭配 @DateTimeFormat 確保格式和值都正確

@DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
@Future(message = "expiresAt must be a future date and time")
private ZonedDateTime expiresAt;
```

**設計權衡**

| 優點 | 缺點 |
|------|------|
| 宣告式驗證，一行搞定 | 只能驗證「是否為未來」，無法驗證更複雜的規則 |
| 在 Controller 層就擋住，不浪費後續計算 | 「未來」的判斷依賴伺服器時鐘 |

**常見誤解**
- ❌ 誤解：在 Service 層手動 `if (expiresAt.isBefore(now))` 就好
- ✅ 正解：輸入驗證是系統邊界的職責，用 Bean Validation 在進入業務邏輯前就擋住

**一句話記憶法**
> "在大門就檢查身分證，不要讓人進了辦公室才發現他不該進來。"

---

## 7. 主題關聯圖

```
                    ┌─────────────────────┐
                    │  CreateUrlRequest   │
                    │  @Future expiresAt  │ ← 輸入驗證（系統邊界）
                    └─────────┬───────────┘
                              │
                              ▼
                    ┌─────────────────────┐
                    │     UrlService      │
                    │ generateShortUrl()  │ ← 傳入 expiresAt 到 domain model
                    └─────────┬───────────┘
                              │
                 ┌────────────┴────────────┐
                 ▼                         ▼
        ┌────────────────┐       ┌─────────────────┐
        │   Url (Domain) │       │   UrlRepository  │
        │  isExpired()   │       │  save(url)       │
        │  isAvailable() │       └─────────────────┘
        └────────┬───────┘
                 │
    ┌────────────┴─────────────────────────────┐
    │         Redirect Flow (GET /{shortCode}) │
    ├──────────────────────────────────────────┤
    │                                          │
    │  Cache HIT ──→ redirect（TTL 保證有效）    │
    │                                          │
    │  Cache MISS ──→ DB 查詢                   │
    │      ├── 未過期 → cache.set(TTL對齊) → ✅  │
    │      ├── 已過期 → UrlExpiredException → ❌ │
    │      └── 不存在 → 404                  ❌ │
    └──────────────────────────────────────────┘
                 │
                 ▼
    ┌──────────────────────────────┐
    │     RedisCacheService        │
    │  set(shortCode, url,         │
    │      expiresAt)              │ ← TTL = min(剩餘時間, 預設TTL)
    │                              │   用 toSeconds() 避免截斷
    └──────────────────────────────┘
                 │
                 ▼
    ┌──────────────────────────────┐
    │    GlobalExceptionHandler    │
    │  UrlExpiredException → 410   │ ← "曾經有效，現在失效"
    │  UrlNotFoundException → 404  │ ← "從未存在"
    └──────────────────────────────┘

    P2-06 (Redis Cache)  ←──先備──  P2-08 (URL 過期)  ──後續──→  P4-04 (軟刪除)
```

---

## 8. 建議的下一步

1. **實作（下一個 P-task）：** P2-09 自訂 alias 支援——處理唯一性約束與 409 Conflict
2. **閱讀：** [HTTP Status Codes — MDN](https://developer.mozilla.org/en-US/docs/Web/HTTP/Status) 了解 4xx 家族的完整語意
3. **思考：** 如果使用者想要「延長」一個已過期 URL 的有效期限，你的系統需要改哪些地方？Cache 裡的舊資料會不會造成問題？

---

*此筆記由 Backend Tutor（Socratic Teaching Session）生成。*
