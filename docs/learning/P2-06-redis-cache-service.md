# 📚 學習筆記：Redis 快取服務 — Write-on-Read 快取機制

> **學習日期：** 2026-06-28
> **涵蓋主題：** P2-06 — Write-on-Read 快取策略、RedisCacheService 實作、UrlService 整合、Redis 基本操作與注意事項
> **學習者程度：** Intermediate

---

## 目錄
1. [為什麼需要快取](#1-為什麼需要快取)
2. [快取策略：Write-on-Read vs Write-Ahead](#2-快取策略write-on-read-vs-write-ahead)
3. [RedisCacheService 實作](#3-rediscacheservice-實作)
4. [UrlService 整合：完整 Write-on-Read 流程](#4-urlservice-整合完整-write-on-read-流程)
5. [Redis Key 設計：Prefix Namespace](#5-redis-key-設計prefix-namespace)
6. [TTL 設計考量](#6-ttl-設計考量)
7. [Redis 操作與生產環境注意事項](#7-redis-操作與生產環境注意事項)
8. [主題關聯圖](#8-主題關聯圖)
9. [建議的下一步](#9-建議的下一步)

---

## 1. 為什麼需要快取

---

**核心概念**
當 redirect 請求量大（例如 10,000 req/s），每次都查 PostgreSQL 會耗盡資料庫連線池（HikariCP `maximum-pool-size: 10`），導致請求排隊甚至超時。快取用記憶體的速度擋住重複查詢，保護後面的資料庫。

**運作原理**
- Redis 將資料存在記憶體中，讀取速度比磁碟型資料庫快數個數量級
- 短網址的流量符合 **80/20 法則**：少數熱門連結佔了大部分流量，非常適合快取
- 類比：Cache 是你桌上的便利貼，DB 是抽屜裡的文件。常用的資訊抄在便利貼上，不用每次都開抽屜

**設計權衡**

| 優點 | 缺點 |
|------|------|
| 大幅降低 DB 負載 | 多一層基礎設施需要維護（Redis） |
| Redirect 延遲從毫秒級降到微秒級 | 快取與 DB 之間可能短暫不一致 |
| 水平擴展容易（Redis Cluster） | 記憶體成本高於磁碟儲存 |

**一句話記憶法**
> Cache 是你桌上的便利貼，DB 是抽屜裡的文件 —— 常用的資訊貼在螢幕旁邊，不用每次都走去翻抽屜。

---

## 2. 快取策略：Write-on-Read vs Write-Ahead

---

**核心概念**
快取的「寫入時機」決定了記憶體效率和資料一致性的平衡。

**運作原理**

| 策略 | 寫入時機 | 適用場景 |
|------|---------|---------|
| **Write-Ahead** | 資料建立時同時寫入快取 | 每筆資料都會被頻繁存取 |
| **Write-on-Read（Lazy Loading）** | 第一次被讀取時才寫入快取 | 只有部分資料是熱門資料 |

**為什麼選 Write-on-Read**
- 不是每個短網址都會被大量存取
- Write-Ahead 會把 10 萬筆短網址全塞進 Redis，但可能只有 1% 有流量
- Write-on-Read 讓實際流量決定什麼值得快取，記憶體利用率更高

**設計權衡**

| 優點 | 缺點 |
|------|------|
| 只快取熱門資料，記憶體效率高 | 第一次請求一定是 Cache MISS（冷啟動） |
| 實作簡單，不需額外同步機制 | 每筆 MISS 比不快取還慢（多查一次 Redis） |

**一句話記憶法**
> Write-on-Read 讓市場（實際流量）幫你決定什麼值得快取，而不是你自己猜。

---

## 3. RedisCacheService 實作

---

**核心概念**
封裝 Redis 操作的 Service，放在 `infrastructure/cache/` 層，與 `infrastructure/persistence/` 平行，都屬於外部基礎設施的實作。

**實際應用**
```java
// 📍 Where: infrastructure/cache/RedisCacheService.java
// 🎯 Why: 封裝 Redis 的讀寫操作，對外提供簡單的 get/set 介面
// ⚠️ What to notice: key prefix、TTL 可配置、回傳 Optional

@Service
public class RedisCacheService {
    private static final String URL_CACHE_PREFIX = "url:";

    @Value("${cache.ttl-hours:24}")
    private Long expiration;
    private final StringRedisTemplate stringRedisTemplate;

    public void set(String shortCode, String originalUrl) {
        stringRedisTemplate.opsForValue()
            .set(URL_CACHE_PREFIX + shortCode, originalUrl, Duration.ofHours(expiration));
    }

    public Optional<String> get(String shortCode) {
        String value = stringRedisTemplate.opsForValue()
            .get(URL_CACHE_PREFIX + shortCode);
        return Optional.ofNullable(value);
    }
}
```

**關鍵設計決策**
- **`Optional<String>` 回傳**：明確表達「值可能不存在」，避免 NullPointerException
- **`StringRedisTemplate`**：Spring Boot 自動配置，只要 `application.yaml` 設好 `spring.data.redis.host/port` 就能注入
- **`@Value` 預設值語法**：`${cache.ttl-hours:24}` — 冒號在 `${}` 裡面才是預設值，放外面會變成字串拼接

**常見誤解**
- ❌ 誤解：`@Value("${cache.ttl-hours}:24")` 冒號放外面也能設預設值
- ✅ 正解：預設值語法是 `${key:defaultValue}`，冒號必須在 `${}` 內部

---

## 4. UrlService 整合：完整 Write-on-Read 流程

---

**核心概念**
在 `UrlService.findByShortCode` 中加入快取邏輯，實現「先查快取、再查資料庫、查到回寫」的完整流程。

**運作原理**
```
GET /api/urls/{shortCode}
  │
  ├── 1. cacheService.get(shortCode)
  │     ├── HIT  → 包裝成 Url 物件 → 回傳 302 ✅
  │     └── MISS ↓
  │
  ├── 2. urlRepository.findByShortCode(shortCode)
  │     ├── Found  → cacheService.set() 回寫 Redis → 回傳 302 ✅
  │     └── Not Found → 回傳 404 ❌
```

**實際應用**
```java
// 📍 Where: application/service/UrlService.java
// 🎯 Why: 在 DB 查詢前攔截，用快取加速 redirect
// ⚠️ What to notice: Redis 只查一次（結果存變數）、MISS 時回寫

public Optional<Url> findByShortCode(String shortCode) {
    // 1. 先查 Redis
    Optional<String> cachedUrlOptional = cacheService.get(shortCode);
    if (cachedUrlOptional.isPresent()) {
        Url cachedUrl = Url.builder()
                .shortCode(shortCode)
                .originalUrl(cachedUrlOptional.get())
                .build();
        return Optional.of(cachedUrl);
    }

    // 2. Cache MISS → 查 DB
    Optional<Url> storedUrlOptional = urlRepository.findByShortCode(shortCode);

    // 3. DB 找到 → 回寫 Redis
    if (storedUrlOptional.isPresent()) {
        cacheService.set(shortCode, storedUrlOptional.get().getOriginalUrl());
    }

    return storedUrlOptional;
}
```

**常見誤解**
- ❌ 誤解：Cache MISS 後查 DB 就好，不需要回寫 Redis
- ✅ 正解：不回寫的話快取永遠是空的，等於沒有快取。回寫是 Write-on-Read 的關鍵步驟

- ❌ 誤解：可以呼叫兩次 `cacheService.get()` 來判斷和取值
- ✅ 正解：每次呼叫都是一次 Redis 網路往返，應該只查一次並把結果存進變數

---

## 5. Redis Key 設計：Prefix Namespace

---

**核心概念**
用 key prefix 區分不同類型的快取資料，避免不同資料的 key 碰撞。

**運作原理**
```
沒有 prefix（危險）：
  "abc123" → "https://google.com"    (shortCode)
  "abc123" → "user@email.com"        (userId，互相覆蓋！)

有 prefix（安全）：
  "url:abc123"  → "https://google.com"
  "user:abc123" → "user@email.com"
```

**設計決策：通用型 vs 專用型方法簽名**

| 做法 | 方法簽名 | prefix 在哪裡 | 風險 |
|------|---------|--------------|------|
| 通用型 | `set(key, value)` | 呼叫端加 | 忘了加 prefix 就會 key 碰撞 |
| 專用型 | `set(shortCode, originalUrl)` | Service 內部加 | 新增快取類型需要加新方法 |

目前選擇專用型 —— 專案規模小、只快取一種資料，等有需要再重構。這是 YAGNI 原則（You Aren't Gonna Need It）。

**一句話記憶法**
> Key prefix 就像信箱上的門牌號碼 —— 沒有門牌，鄰居的信就會塞進你的信箱。

---

## 6. TTL 設計考量

---

**核心概念**
TTL（Time To Live）決定快取資料多久後自動過期。設定長短取決於資料的變動頻率。

**運作原理**

| TTL | 優點 | 缺點 |
|-----|------|------|
| 短（5 分鐘） | 資料很快與 DB 同步 | Cache HIT 率低，DB 壓力大 |
| 長（24 小時） | Cache HIT 率高，DB 壓力小 | 資料改了要等很久才更新 |

**為什麼選長 TTL**
- `shortCode → originalUrl` 的對應關係幾乎不變（寫入一次就固定）
- 長 TTL 能最大化 HIT 率，同時讓 Redis 自動清理不再有人存取的冷資料

**最佳實踐：TTL 可配置化**
```yaml
# application.yaml — 自訂 namespace，不混入 spring.data.redis
cache:
  ttl-hours: 12
```
- 把 TTL 放在 `application.yaml` 而非寫死在程式碼中
- 使用自訂 namespace（`cache.ttl-hours`），不混入 Spring 官方的 `spring.data.redis` 設定
- `@Value("${cache.ttl-hours:24}")` 提供預設值，即使 yaml 沒設定也不會報錯

---

## 7. Redis 操作與生產環境注意事項

---

**核心概念**
Redis 是單執行緒的，所有指令依序執行。選錯指令可能阻塞整個服務。

**常用指令**

| 指令 | 用途 | 生產環境安全性 |
|------|------|--------------|
| `KEYS url:*` | 列出符合 pattern 的 key | ❌ 危險 — 會阻塞 |
| `SCAN 0 MATCH url:*` | 分批列出 key | ✅ 安全 |
| `GET url:abc123` | 查單一 key 的值 | ✅ 安全 |
| `TTL url:abc123` | 查剩餘存活秒數 | ✅ 安全 |
| `DBSIZE` | 查 key 總數 | ✅ 安全 |

**為什麼 `KEYS` 危險**
- Redis 單執行緒 → `KEYS *` 執行時，所有其他 `GET`/`SET` 請求全部排隊等待
- 如果有百萬筆 key，一個 `KEYS *` 可能阻塞數秒，等於服務全面停擺

**常見誤解**
- ❌ 誤解：`FT.SEARCH` 可以直接用來搜尋 Redis 資料
- ✅ 正解：`FT.SEARCH` 需要 RediSearch 模組和預建索引，標準 `redis:7-alpine` 不包含此模組。簡單 key-value 查詢用 `KEYS`（開發）或 `SCAN`（生產）

---

## 8. 主題關聯圖

```
P2-04 JwtTokenProvider          P2-05 Link URL to User
  │ (認證機制)                     │ (userId 關聯)
  └──────────┬─────────────────────┘
             │
             ▼
    ┌─────────────────────────────────────────┐
    │         P2-06 RedisCacheService          │
    │                                          │
    │  ┌──────────────┐    ┌───────────────┐   │
    │  │ RedisCache   │    │  UrlService   │   │
    │  │ Service      │◄───│ .findByShort  │   │
    │  │              │    │  Code()       │   │
    │  │ • set()      │    │              │   │
    │  │ • get()      │    │ Write-on-Read │   │
    │  └──────┬───────┘    └───────┬───────┘   │
    │         │                    │            │
    │    ┌────▼────┐         ┌────▼────┐       │
    │    │  Redis  │         │ Postgres│       │
    │    │ (快取)  │         │ (持久化)│       │
    │    └─────────┘         └─────────┘       │
    └─────────────────────────────────────────┘
             │
             ▼
    P2-07 Rate Limiting (Bucket4j)
    P2-08 URL Expiration Check
```

---

## 9. 建議的下一步

1. **實作（下一個 P-task）：** P2-07 — 整合 Bucket4j 對 `POST /api/urls` 做 Rate Limiting，防止 API 被濫用
2. **閱讀：** Spring Data Redis 官方文件中的 `RedisTemplate` 操作與序列化策略
3. **思考：** 如果使用者更新了某個短網址的 `originalUrl`，快取中的舊值要怎麼處理？你會選擇「等 TTL 過期自然更新」還是「主動刪除快取（Cache Invalidation）」？各有什麼取捨？

---

*此筆記由 Backend Tutor（Socratic Teaching Session）生成。*
