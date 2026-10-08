# 📚 學習筆記：Bucket4j Rate Limiting — Token Bucket 限流機制

> **學習日期：** 2026-06-28
> **涵蓋主題：** P2-07 — Rate Limiting 概念、Token Bucket 演算法、Bucket4j 整合、Servlet Filter 實作、Spring Security Filter Chain 註冊
> **學習者程度：** Intermediate

---

## 目錄
1. [為什麼需要 Rate Limiting](#1-為什麼需要-rate-limiting)
2. [Token Bucket 演算法](#2-token-bucket-演算法)
3. [限流的攔截位置：Servlet Filter](#3-限流的攔截位置servlet-filter)
4. [Bucket 的儲存策略：ConcurrentHashMap vs Redis](#4-bucket-的儲存策略concurrenthashmap-vs-redis)
5. [RateLimitFilter 實作](#5-ratelimitfilter-實作)
6. [SecurityConfig 整合與 Filter Chain 排序](#6-securityconfig-整合與-filter-chain-排序)
7. [HTTP 標準：429 與 Retry-After](#7-http-標準429-與-retry-after)
8. [主題關聯圖](#8-主題關聯圖)
9. [建議的下一步](#9-建議的下一步)

---

## 1. 為什麼需要 Rate Limiting

---

**核心概念**
Rate Limiting 是在應用層防止單一用戶/IP 對 API 發送過多請求，保護後端資源（資料庫連線池、CPU）不被濫用。

**運作原理**
- 每次 `POST /api/urls` 都會寫入資料庫——這是昂貴操作
- 資料庫連線池有限（HikariCP 通常幾十條），大量請求會耗盡連線，連正常用戶也無法使用
- Rate Limiting 在請求到達 Service/DB 之前就擋下超量請求

**常見的濫用情境**
- 有人寫 script 一分鐘打 1000 次 API
- 前端 bug 導致按鈕連點，瞬間送出重複請求
- 惡意大量產生短網址散布垃圾連結

**Rate Limiting vs DDoS 防護的差異**

| 威脅 | 規模 | 防禦位置 |
|------|------|----------|
| DDoS（分散式阻斷攻擊） | 數萬台機器同時打 | 網路邊緣（CDN / WAF / Nginx） |
| API 濫用 | 單一用戶/IP 發太多請求 | **應用層（Bucket4j）** |

**一句話記憶法**
> DDoS 是門口被千人堵住，Rate Limiting 是櫃台每人限取號一次——層級不同，各司其職。

---

## 2. Token Bucket 演算法

---

**核心概念**
Token Bucket 是一種限流演算法：一個桶以固定速率持續補充 token，每次請求消耗一個 token，桶空則拒絕請求。

**運作原理**
- 🪣 **Bucket（桶）** = 容器，有固定的最大容量（例如 10 個 token）
- 🪙 **Token** = 通行證，持續穩定地補充進桶裡（例如每 6 秒補 1 個）
- 每次請求進來 → 從桶裡拿走 1 個 token
- 桶空了 → 請求被拒絕（429 Too Many Requests）
- 桶滿了 → 新產生的 token 溢出，不會超過上限

```
時間軸：
t=0s   桶: [🪙🪙🪙🪙🪙] 5/5  → 請求來了 → 消耗1個 → [🪙🪙🪙🪙] 4/5 ✅
t=1s   桶: [🪙🪙🪙🪙] 4/5   → 沒請求
t=6s   桶: [🪙🪙🪙🪙🪙] 5/5  → 補了1個，但已滿，不超過5
t=7s   桶: [🪙🪙🪙🪙🪙] 5/5  → 連來5個請求 → [空] 0/5 ✅✅✅✅✅
t=8s   桶: [空] 0/5           → 請求來了 → ❌ 429!
t=13s  桶: [🪙] 1/5           → 補了1個 → 又能接受請求了
```

**本專案的參數設定**
- **Capacity（桶容量）** = 10 → 瞬間最多連發 10 次
- **Refill Rate** = 每 6 秒補 1 個 → 每分鐘 10 個 token
- 清空後每 6 秒才能再發 1 次

**vs Fixed Window Counter 的差異**

Fixed Window 是「時間區間結束後整批刷新 token」，存在**邊界突發問題（boundary burst）**：

```
Fixed Window: |----1分鐘----|----1分鐘----|
              最後1秒打10次   第1秒又打10次  → 2秒內打了20次！
```

Token Bucket 的 token 是「穩定滴入」而非「整批刷新」，所以不存在這個漏洞。

**設計權衡**

| 優點 | 缺點 |
|------|------|
| 無邊界突發問題 | 比簡單計數器稍複雜 |
| 允許合理的突發流量（桶裡有存量） | 每個 IP 需要維護一個 Bucket 物件 |
| 業界標準，Bucket4j 等成熟函式庫支援 | 需要考慮 Bucket 的儲存位置（記憶體 vs Redis） |

**常見誤解**
- ❌ 誤解：Token Bucket 是「每個時間區間給固定配額，到點刷新」
- ✅ 正解：Token 是持續穩定補充的，不存在「刷新」的時間點

**一句話記憶法**
> Token Bucket 像水龍頭滴水到杯子——穩定滴入、滿了溢出、用完等滴。

---

## 3. 限流的攔截位置：Servlet Filter

---

**核心概念**
Rate Limiting 應該在 Filter Chain 層攔截，在請求到達 Controller/Service/DB 之前就擋下超量請求。

**運作原理**
Spring Security 的請求處理流程：

```
HTTP Request
    ↓
[Filter Chain]
    ├── RateLimitFilter        ← 最先擋，成本最低
    ├── JwtAuthenticationFilter
    ├── UsernamePasswordAuthenticationFilter
    ↓
[Controller]
    ↓
[Service]
    ↓
[Repository → DB]              ← 最昂貴
```

如果放在 Service 層才檢查，請求已經通過了認證、反序列化等步驟——浪費了資源。

**路徑過濾的設計決策**

只對 `POST /api/urls` 限流，不限 `GET /{shortCode}`（redirect）：
- `POST /api/urls` → 寫入 DB，昂貴操作 → **需要限流**
- `GET /{shortCode}` → 大部分走 Redis cache，設計目標 10,000 req/s → **不能限流**

透過覆寫 `shouldNotFilter` 實現路徑過濾，語意為「什麼時候不要過濾」：

```java
// 📍 Where: infrastructure/security/RateLimitFilter.java
// 🎯 Why: 只限流 POST /api/urls，其餘請求跳過
// ⚠️ What to notice: shouldNotFilter 回傳 true = 跳過此 filter

@Override
protected boolean shouldNotFilter(HttpServletRequest request) {
    return !(request.getMethod().equals("POST")
            && request.getRequestURL().toString().contains("/api/urls"));
}
```

**常見誤解**
- ❌ 誤解：`shouldNotFilter` 回傳 `true` 代表「要過濾」
- ✅ 正解：回傳 `true` 代表「不要過濾（跳過）」——注意方法名稱中的 **Not**

**一句話記憶法**
> 限流要在門口擋，不要等客人坐下點完餐才說「今天客滿」。

---

## 4. Bucket 的儲存策略：ConcurrentHashMap vs Redis

---

**核心概念**
每個 IP 需要一個獨立的 Bucket，需要一個 key-value 資料結構來存放。選擇儲存位置會影響多實例部署的正確性。

**運作原理**

| | ConcurrentHashMap | Redis |
|--|-------------------|-------|
| 儲存位置 | JVM 記憶體 | 外部共享儲存 |
| 多實例共享 | ❌ 每個實例各自計數 | ✅ 所有實例共用 |
| 額外依賴 | 無 | 需要 Redis 連線 |
| 延遲 | 極快（記憶體存取） | 多一次網路來回 |

**多實例部署的問題**

```
                    ┌─ Instance A: Bucket(IP-X) = 0 tokens → 被擋 ❌
Load Balancer ──────┤
                    └─ Instance B: Bucket(IP-X) = 10 tokens → 放行 ✅ ← 限流失效！
```

如果目標是 stateless server（如 JWT 認證的設計理念），rate limit 狀態綁在單一實例的記憶體裡，與 stateless 設計矛盾。

**目前的決策**
- 現階段使用 `ConcurrentHashMap`，專注於學習 Filter 架構與 Token Bucket 邏輯
- **TODO：生產環境多實例部署時，需替換為 Redis 儲存（`bucket4j-redis` 模組）**
- Token Bucket 的演算法不會因為儲存位置改變而不同——換 Redis 只是改 Bucket 的建立方式

**為什麼選 ConcurrentHashMap 而非 HashMap**
- 多個請求同時到達 → 多執行緒併發存取 → 需要 thread-safe 的資料結構
- `ConcurrentHashMap` 天生支援併發，不需要手動加鎖
- 使用 `computeIfAbsent` 確保「查找 + 建立」是原子操作，避免 race condition

```java
// ❌ 非原子操作：兩個線程可能同時進入 else，建立兩個 bucket
if (cache.containsKey(ip)) {
    bucket = cache.get(ip);
} else {
    cache.put(ip, buildNewBucket());
}

// ✅ 原子操作：只在 key 不存在時才執行 lambda
Bucket bucket = cache.computeIfAbsent(ip, k -> buildNewBucket());
```

**一句話記憶法**
> ConcurrentHashMap 是單店的計數器，Redis 是連鎖店共用的會員系統——規模決定選擇。

---

## 5. RateLimitFilter 實作

---

**核心概念**
繼承 `OncePerRequestFilter`，每次 `POST /api/urls` 請求進來時，依 IP 取得對應的 Bucket，嘗試消耗 1 個 token，決定放行或拒絕。

**Bucket4j 的三個核心類別**

| 類別 | 角色 | 類比 |
|------|------|------|
| `Bandwidth` | 定義規則：容量多少、多快補充 | 收費站的規格書 |
| `Bucket` | 一個實際的桶，可以消耗 token | 一個收費站 |
| `ConsumptionProbe` | 嘗試消耗的結果：成功或失敗、剩餘等待時間 | 收費站的回覆 |

**完整實作**

```java
// 📍 Where: infrastructure/security/RateLimitFilter.java
// 🎯 Why: 限制每 IP 每分鐘對 POST /api/urls 的請求次數
// ⚠️ What to notice: computeIfAbsent 保證原子性、ConsumptionProbe 提供等待時間

@Component
public class RateLimitFilter extends OncePerRequestFilter {

    @Value("${rate-limit.capacity:10}")
    private Long capacity;

    @Value("${rate-limit.refill-token:1}")
    private Long refillToken;

    @Value("${rate-limit.refill-rate:6000}")
    private Long refillRate;

    // TODO: replace by Redis for multi-instance deployment
    private final ConcurrentHashMap<String, Bucket> cache = new ConcurrentHashMap<>();

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain)
            throws ServletException, IOException {

        String clientIp = request.getRemoteHost();

        ConsumptionProbe cp = cache.computeIfAbsent(clientIp, ip -> buildNewBucket())
                .tryConsumeAndReturnRemaining(1);

        if (cp.isConsumed()) {
            filterChain.doFilter(request, response);
        } else {
            long secondsToWait = cp.getNanosToWaitForRefill() / 1_000_000_000;
            response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
            response.setHeader("Retry-After", String.valueOf(secondsToWait));
            response.getWriter().write("Too many requests. Please try again later.");
        }
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !(request.getMethod().equals("POST")
                && request.getRequestURL().toString().contains("/api/urls"));
    }

    private Bucket buildNewBucket() {
        return Bucket.builder()
                .addLimit(limit -> limit.capacity(capacity)
                        .refillGreedy(refillToken, Duration.ofMillis(refillRate)))
                .build();
    }
}
```

**`@Value` 與 Spring Bean 管理的關鍵**
- `@Value` 是 Spring 的 field injection，只有 Spring 管理的 bean 才會被注入
- 用 `@Component` 標記類別 → Spring 建立並管理實例 → `@Value` 才能運作
- 如果用 `new RateLimitFilter()` 手動建立 → Spring 不介入 → `@Value` 欄位為 `null` → NPE

**設計權衡**

| 優點 | 缺點 |
|------|------|
| 在 Filter 層攔截，成本最低 | 只保護應用層，不防 DDoS |
| `@Value` 讓參數可從設定檔調整 | ConcurrentHashMap 在多實例下不共享 |
| `OncePerRequestFilter` 保證每請求只執行一次 | bucket 物件隨 IP 數量成長，需注意記憶體 |

**一句話記憶法**
> `computeIfAbsent` 是「沒有才建、有就直接用」——一行搞定查找與建立。

---

## 6. SecurityConfig 整合與 Filter Chain 排序

---

**核心概念**
自訂 Filter 需要透過 `SecurityConfig` 的 `addFilterBefore` 註冊到 Spring Security Filter Chain，且只能相對於**內建 Filter** 排序。

**運作原理**

```java
// 📍 Where: infrastructure/security/SecurityConfig.java
// 🎯 Why: 註冊 RateLimitFilter 在 JWT 之前，先限流再認證
// ⚠️ What to notice: 兩個 Filter 都以 UsernamePasswordAuthenticationFilter 為錨點

.addFilterBefore(rateLimitFilter, UsernamePasswordAuthenticationFilter.class)
.addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class)
```

結果的 Filter Chain 順序（先註冊的排在更前面）：

```
RateLimitFilter → JwtAuthenticationFilter → UsernamePasswordAuthenticationFilter
```

**為什麼不能用自訂 Filter 當錨點**

```java
// ❌ 報錯：JwtAuthenticationFilter does not have a registered order
.addFilterBefore(rateLimitFilter, JwtAuthenticationFilter.class)
```

`addFilterBefore(A, B.class)` 要求 B 是 Spring Security **已知且有註冊順序**的 Filter。自訂 Filter 沒有註冊順序，所以不能當錨點。

**注入方式的差異**

| Filter | 注入方式 | 原因 |
|--------|---------|------|
| `RateLimitFilter` | `@Component` + 建構式注入 | 使用 `@Value`，需要 Spring 管理 |
| `JwtAuthenticationFilter` | `new` + 傳入依賴 | 所有依賴透過建構式參數，不需要 Spring 注入 |

**一句話記憶法**
> `addFilterBefore` 的錨點只認 Spring Security 的原住民——自訂 Filter 只能「排在原住民旁邊」，不能互相參照。

---

## 7. HTTP 標準：429 與 Retry-After

---

**核心概念**
當請求被限流時，回傳 HTTP 429 Too Many Requests 狀態碼，並附上標準 `Retry-After` header 告知客戶端等待時間。

**運作原理**
- `429 Too Many Requests` — RFC 6585 定義的標準狀態碼
- `Retry-After` — RFC 7231 定義的標準 header，值為秒數或 HTTP 日期
- 所有 HTTP client、瀏覽器、CDN 都認得這兩個標準

```
HTTP/1.1 429 Too Many Requests
Retry-After: 6
Content-Type: text/plain

Too many requests. Please try again later.
```

**常見誤解**
- ❌ 誤解：應該用自訂 header 如 `Retry-After-Seconds` 或 `X-Rate-Limit-Reset`
- ✅ 正解：`Retry-After` 就是標準名稱，值按照規範就是秒數，不需要自訂

**注意：Nanos 轉換**
`ConsumptionProbe.getNanosToWaitForRefill()` 回傳奈秒，需要除以 `1_000_000_000` 轉為秒。

**一句話記憶法**
> `Retry-After` 是 HTTP 的標準「請稍候」牌——別自己發明牌子，大家才看得懂。

---

## 8. 主題關聯圖

```
P1-08 REST Controller (POST /api/urls)
  │
  │  ← 這個端點需要被保護
  ▼
P2-07 Rate Limiting (本堂課)
  │
  ├── Token Bucket 演算法
  │     ├── capacity = 10
  │     └── refill = 每6秒1個
  │
  ├── RateLimitFilter (OncePerRequestFilter)
  │     ├── shouldNotFilter → 只攔截 POST /api/urls
  │     ├── ConcurrentHashMap<IP, Bucket>
  │     │     └── TODO: 替換為 Redis (多實例部署)
  │     └── ConsumptionProbe → 429 + Retry-After
  │
  └── SecurityConfig 整合
        ├── addFilterBefore(UsernamePasswordAuthenticationFilter)
        └── Filter Chain 順序：
              RateLimitFilter → JwtAuthenticationFilter(P2-04) → ...

                                        ┌─────────────────┐
  P2-06 Redis Cache (讀取快取) ─────────▶│  未來整合方向：   │
  P2-04 JWT Auth (認證) ───────────────▶│  Redis 儲存 Bucket │
                                        └─────────────────┘
```

---

## 9. 建議的下一步

1. **實作（下一個 P-task）：** P2-08 — 實作 URL 過期檢查（在 redirect 流程中加入 `expires_at` 時間判斷）
2. **延伸閱讀：**
   - Bucket4j 官方文件：了解 `Refill.greedy` vs `Refill.intervally` 的差異
   - RFC 6585（429 狀態碼）與 RFC 7231（`Retry-After` header）
   - Token Bucket vs Leaky Bucket vs Sliding Window 三種限流演算法比較
3. **思考：** 如果你的 URL Shortener 同時有「免費用戶」和「付費用戶」，rate limit 的設計應該怎麼改？每個用戶等級的 capacity 和 refill rate 該如何管理？

---

*此筆記由 Backend Tutor（Socratic Teaching Session）生成。*
