# 📚 學習筆記：非同步點擊紀錄——cache 格式演進、@Async 與 thread pool

> **學習日期：** 2026-10-01 – 2026-10-05
> **涵蓋主題：** P3-01（每次 redirect 以 `@Async` 記錄 `ClickEvent`）、review §F8（cache 命中時拿不到 `url_id`）、
> cache value 的格式與版本、封裝、`@Async` 的 proxy 機制、thread pool 的兩個上限、best-effort 失敗語意、
> 跨執行緒傳資料、Mockito／AssertJ／Awaitility 測試技巧、驗規則不驗數值、紅燈實驗
> **學習者程度：** Intermediate（`ExecutorService` 用過；thread pool 參數聽過但說不清楚；Spring proxy 完全沒碰過）
>
> **驗證環境：** Java 21 / Spring Boot 3.5.11 / Spring Framework 6.2.16 / Hibernate 6.6.42 / Jackson 2.19.4 /
> Gradle 8.14.4 / Testcontainers 1.21.4 / Awaitility 4.2.2。框架行為讀自 Gradle cache 裡的 sources jar，
> Java／Jackson 行為在 scratch 程式實測，紅燈結果來自學習者實際跑出的失敗訊息與 test report。
>
> **成果：** commits `af3b5b7`、`82551f9`、`ad285c1`、`4dba8ff`、`0fbdfc0`、`bb467be`、`45554a8`、`e7eab10`；
> `./gradlew test` 48 個測試全綠、`spotlessCheck` 通過；`bootRun` 手動驗證成功（見 §12）

---

## 目錄

1. [§F8：命中路徑只能碰 Redis](#1-f8命中路徑只能碰-redis)
2. [cache value 的格式：位置 vs 名稱](#2-cache-value-的格式位置-vs-名稱)
3. [schema 會演進：key 版本與 breaking change](#3-schema-會演進key-版本與-breaking-change)
4. [封裝：CachedUrl 與兩種失敗的處理方式](#4-封裝cachedurl-與兩種失敗的處理方式)
5. [@Async 是一個替身（proxy）](#5-async-是一個替身proxy)
6. [thread pool：兩個上限必須同時存在](#6-thread-pool兩個上限必須同時存在)
7. [失敗語意：best-effort，丟資料要記帳](#7-失敗語意best-effort丟資料要記帳)
8. [跨執行緒交棒：交出去的是紙條，不是信封](#8-跨執行緒交棒交出去的是紙條不是信封)
9. [實作設計：誰觸發、放哪一層](#9-實作設計誰觸發放哪一層)
10. [Mockito 與 AssertJ：這次踩過的坑](#10-mockito-與-assertj這次踩過的坑)
11. [測試非同步與設定：Awaitility、驗規則、紅燈實驗](#11-測試非同步與設定awaitility驗規則紅燈實驗)
12. [實作與驗收](#12-實作與驗收)
13. [主題關聯圖](#13-主題關聯圖)
14. [建議的下一步](#14-建議的下一步)

---

## 1. §F8：命中路徑只能碰 Redis

---

**核心概念**

寫一筆 `click_events` 一定要有 `url_id`，但 §F8 之前 cache 只存 `originalUrl`，cache 命中時根本拿不到 `id`。

**運作原理**

- 最直覺的修法是「命中後再去 DB 查 id」，但這會同時丟掉 cache 的兩個好處：
  1. **延遲**：命中路徑變成 Redis＋DB 兩次 round-trip，比沒有 cache 還慢
  2. **擋住 DB 讀取量**：每秒 10,000 次 redirect 全部又打回 PostgreSQL
- 第二種做法是「讓背景執行緒自己拿 code 去查 id」。這只救回延遲——**`@Async` 只是把成本搬到沒人在等的地方，不會讓它消失**。DB 一樣要扛每秒 10,000 次 SELECT，而且背景工作和前台搶的是同一個連線池。
- 所以選擇把 `id` 放進 cache value（方案 A）。順帶的好處：P4-04 的 `isActive` 也能放進去。

**實際應用**

```java
// 📍 Where: application/service/UrlService.java（§F8 之前）
// ⚠️ What to notice: cache 存的是純字串，命中時只能拼出兩個欄位，id 是 null
return cacheService.get(shortCode)
        .map(originalUrl -> Url.builder().shortCode(shortCode).originalUrl(originalUrl).build())
        .or(() -> findAndCache(shortCode));
```

**設計權衡**

| | A：cache value 裡存 `id` | B：背景執行緒自己查 DB |
|---|---|---|
| redirect 延遲 | ✅ 只碰 Redis | ✅ 只碰 Redis |
| DB 讀取量 | ✅ 命中時 0 次 | ❌ 每次點擊 1 次 SELECT |
| 改動成本 | ❌ 要改格式、處理舊資料 | ✅ cache 不動 |
| 對 P4-04 | `isActive` 可以一起放 | 沒幫助，終究要改 cache |

**常見誤解**

- ❌ 誤解：丟到背景執行緒，成本就消失了。
- ✅ 正解：只是換成「沒人在等」的地方付，DB 照樣要扛，量大時還會反過來拖慢前台。

**一句話記憶法**

> 命中路徑碰到 DB，就等於沒有 cache；非同步只是把帳單寄到別的地址。

---

## 2. cache value 的格式：位置 vs 名稱

---

**核心概念**

cache value 一旦有兩個以上的欄位，就需要一個格式。分隔符號格式靠**位置**，JSON 靠**名稱**。

**運作原理**

- 分隔符號格式（`42|https://...`）的三個陷阱，課中逐一實測（Java 21）：
  - `split(":")` 會在**每一個**冒號切一刀：`"42:https://example.com/search?q=a:b".split(":")` → `[42, https, //example.com/search?q=a, b]`
  - `split` 的參數是 **regex**：`"42|https://...".split("|", 2)` → `[4, 2|https://...]`（`|` 在 regex 是「或」）。要寫 `"\\|"` 或 `Pattern.quote("|")`
  - 解法是 `id` 放前面、`split("\\|", 2)`：`id` 只有數字，永遠不含分隔符，網址裡有幾個 `|` 都切得對
- 「靠 validator 擋掉分隔符」不可靠：P2.5-04 之前的 `@URL` 底層是 `new java.net.URL(value)`，實測**接受** `https://example.com/a|b`；
  現在的 `new URI(value)` 才會拒絕。舊資料、手動 SQL、將來的批次匯入都不會經過 DTO validator。
- 而且規則放錯層：分隔符是 cache 的內部格式，不該寫進 `application/dto` 的 input validator。
- 位置格式的**每一次**改動都是 breaking change：舊 value `42|https://example.com/a|b` 用新格式 `split("\\|", 3)` 讀 →
  `isActive = "https://example.com/a"`（`Boolean.parseBoolean` 不丟例外，回 `false`）、`originalUrl = "b"`；
  網址沒有 `|` 的舊 value 則只切出 2 段 → `ArrayIndexOutOfBoundsException` → 500。一次改動、兩種壞法。

**實際應用**

```
位置格式：42|https://example.com/a|b             ← 第幾段是什麼，只存在程式碼裡
名稱格式：{"id":42,"originalUrl":"https://..."}  ← 每個值自己帶著名字
```

**設計權衡**

| | 分隔符號 | JSON |
|---|---|---|
| 大小與速度 | ✅ 較小、較快（差幾微秒，相對網路 round-trip 可忽略） | 稍大 |
| 加欄位 | ❌ 每次都 breaking | ✅ 新增欄位可相容 |
| `redis-cli` 除錯 | 要自己記每段是什麼 | 一看就懂 |
| 跳脫字元 | 自己處理（`limit`、regex） | Jackson 處理 |

**常見誤解**

- ❌ 誤解：`split(":")` 只會切第一個冒號。
- ✅ 正解：每個都切；要限制段數用第二個參數 `limit`。
- ❌ 誤解：在 `SafeUrlValidator` 擋掉分隔符就安全了。
- ✅ 正解：格式要能自己處理任何內容，不能靠別人保證「某些字元不會出現」。

**一句話記憶法**

> 序列化格式要自己扛得住任何內容；位置格式每改必壞。

---

## 3. schema 會演進：key 版本與 breaking change

---

**核心概念**

cache value 是有 schema 的資料。新舊格式不相容時，用 **key 的版本號**把兩代資料隔開：`url:{code}` → `url:v2:{code}`。

**運作原理**

- 部署 P3-01 的那一刻，Redis 裡全是舊的純字串，新程式用 JSON 解析一定失敗。三種隔離方式：

  | 做法 | 評估 |
  |---|---|
  | 版本號放在 value | 舊純字串沒有版本欄位，讀取時還是要判斷「解析失敗就當 v1」 |
  | **版本號放在 key** | 新程式只讀寫 `url:v2:*`，完全看不到舊資料；舊 key 由 TTL（12 小時）自動清掉；只改一個常數 |
  | 另一個 Redis DB／instance | 效果相同但成本高；Redis Cluster 只支援 DB 0 |

- **代價是 cold cache**：部署後每個不同的 code 會多查一次 DB，之後由 cache 回應。DB 負載短暫升到接近整體流量後快速下降。
  同一毫秒大量請求同一個熱門 code 時，會出現 **cache stampede**（第一個還沒寫回，其他全部 miss）。
- 系統本來就必須撐得過冷 cache——Redis 重啟、被清空、記憶體淘汰都會造成同樣的狀況。改 key 只是讓你**選擇**何時遇到它（離峰部署）。
- **只有 breaking change 才升版本：**

  | 改動 | 例子 | 升版本？ |
  |---|---|---|
  | 新增欄位，且有對所有舊資料都成立的預設值 | P4-04 加 `isActive`（缺欄位 → `true`，因為 P4-04 前沒有任何停用管道） | ❌ |
  | 換格式、換型別、改語意、刪必要欄位 | P3-01 純字串 → JSON；把 `originalUrl` 改名 | ✅ |

- **版本號怎麼訂：**
  - 寫在**程式碼**裡，和 `CachedUrl` 放在同一個檔案、同一個 commit 一起改（版本號跟著它描述的東西走）。不要放進 `application.yaml`。
  - 單一遞增整數 v2 → v3 → v4。不需要 semver：相容的改動根本不升版本，只剩「major」。
  - 永遠不重複使用舊號碼。
  - `v2` 和 Flyway 的 `V2__drop_duplicate_short_code_index.sql` **毫無關係**，只是巧合。
  - 額外好處：**回滾安全**。v3 出事回滾到 v2 程式，它只讀 `url:v2:*`，完全不碰 v3 寫的資料。

**實際應用**

```java
// 📍 Where: infrastructure/cache/RedisCacheService.java
// CachedUrl 的格式有 breaking change 時，一起把這裡的版本號 +1
private static final String URL_CACHE_PREFIX = "url:v2:";
```

`bootRun` 手動驗證時，`redis-cli --scan --pattern 'url:*'` 可以同時看到舊的 `url:xxx` 與新的 `url:v2:xxx`——兩代資料並存，舊的等 TTL 自然消失。
（不要用 `KEYS *`：它會擋住整台 Redis，P2-06。）

**設計權衡**

| 優點 | 缺點 |
|---|---|
| 新舊資料完全隔離；回滾安全；多實例 rolling deploy 時新舊版各管各的 | 部署後一次 cold cache；舊 key 在 TTL 內佔用額外記憶體 |

**常見誤解**

- ❌ 誤解：舊 value 會被 TTL 清掉，所以不需要版本機制。
- ✅ 正解：TTL 決定問題**持續多久**，不決定問題**會不會發生**。那 12 小時內新程式照樣讀到舊 value。
- ❌ 誤解：P4-04 加 `isActive` 就要升 v3。
- ✅ 正解：JSON 新增有安全預設值的欄位不是 breaking change。版本號留給 breaking change。

**一句話記憶法**

> 位置格式每次改都會壞，名稱格式只有改語意才會壞；版本號留給 breaking change，跟著 schema 一起寫在程式碼裡。

---

## 4. 封裝：CachedUrl 與兩種失敗的處理方式

---

**核心概念**

JSON 是 `RedisCacheService` 的內部細節：寫入、讀取兩個方向都在它裡面完成，對外只出現 domain 的 `Url`。

**運作原理**

- **不直接序列化 domain `Url`**，而是用 `private record CachedUrl(Long id, String originalUrl)`：
  - cache 不需要 `userId`、`createdAt` 等全部欄位
  - domain 把 `originalUrl` 改名為 `targetUrl` 時，IDE 重構會改好所有引用、測試全過，但 Redis 裡的舊 value 會安靜地讀成 `null`
    （實測：寬鬆的 ObjectMapper 讀到不認識的欄位不丟例外 → `targetUrl=null` → `URI.create(null)` NPE → 500）。
    integration test 每次用新開的 Redis，裡面沒有舊資料，**測試抓不到**。
  - 有了 `CachedUrl`，domain 改名會讓 `new CachedUrl(url.getId(), url.getTargetUrl())` 這行編譯失敗，JSON key 依然是 `originalUrl`
    ——把「沒人會發現」變成「編譯就不會過」。
- **`UrlService` 不需要知道 JSON**（設計 Y）：改成 Redis Hash 時只改 `RedisCacheService` 一個檔案；`UrlServiceTest` 的 mock 回傳 `Url` 而不是手寫 JSON。
  `toString()` 不適合（它是給除錯用的，沒有格式保證）；`Url.toCache()` 也不適合（domain 會知道 cache、依賴 Jackson）。
- **`ObjectMapper` 用注入的**：Spring Boot 的版本關掉了 `FAIL_ON_UNKNOWN_PROPERTIES`；自己 `new ObjectMapper()` 預設是開的，向前相容會失效。
- **兩種失敗，兩種處理：**

  | | `get` 讀不懂 | `set` 序列化失敗 |
  |---|---|---|
  | 資料來源 | Redis 裡的內容，**程式外部**也寫得進去 | 自己剛組好的 `CachedUrl(Long, String)` |
  | 何時發生 | 有人寫了壞資料，和程式對錯無關 | **只有程式寫錯**時，而且**每次都會** |
  | 處理 | 回 `Optional.empty()` 當 miss、退回 DB、印 WARN（含 key） | 包成 `IllegalStateException` 往上丟 → 測試／CI 第一次跑就紅 |

- **cache miss 用 `if` 處理，不靠例外**：`readValue(null)` 丟的是 `IllegalArgumentException`（Jackson 2.19.4 實測：`argument "content" is null`），
  **不是** `JsonProcessingException`。miss 是每天上萬次的正常路徑，不是例外狀況；
  用 `catch (IllegalArgumentException)` 接會蓋掉真正的程式錯誤，而且每次建例外物件都要收集 stack trace。
- **WARN 逐筆印沒問題**：壞掉的 key 被 `findAndCache` 覆蓋後就修好了，每個壞 key 大約只印一次。
  例外：如果是程式本身寫入和讀取的格式對不上，就會每次都印——那時 log 暴增本身就是警報。
- **寫入 key 必須和讀取 key 來自同一個地方**：一定是使用者傳進來的 code，不能從 value 挑一個屬性當 key（見 §12 的 bug ②）。

**實際應用**

```java
// 📍 Where: infrastructure/cache/RedisCacheService.java
// ⚠️ What to notice: 兩個方向都在這裡；對外只有 Url；miss 用 if，壞資料降級，程式錯誤大聲失敗
public Optional<Url> get(String shortCode) {
    String key = URL_CACHE_PREFIX + shortCode;
    String value = stringRedisTemplate.opsForValue().get(key);
    if (value == null) {
        return Optional.empty();                                   // 正常的 miss
    }
    CachedUrl cachedUrl;
    try {
        cachedUrl = objectMapper.readValue(value, CachedUrl.class);
    } catch (JsonProcessingException e) {
        log.warn("Unreadable cache value for key {}, falling back to DB", key, e);
        return Optional.empty();                                   // 外部資料壞了 → 降級
    }
    return Optional.of(Url.builder().id(cachedUrl.id()).originalUrl(cachedUrl.originalUrl()).build());
}

private String toJson(Url url) {
    try {
        return objectMapper.writeValueAsString(new CachedUrl(url.getId(), url.getOriginalUrl()));
    } catch (JsonProcessingException e) {
        throw new IllegalStateException("Cannot serialize CachedUrl", e);   // 程式寫錯 → 大聲失敗
    }
}
```

**設計權衡**

| 優點 | 缺點 |
|---|---|
| 格式改動只動一個檔案；domain 重構不會悄悄破壞 cache | 多一個 record 和一段轉換程式碼 |

**常見誤解**

- ❌ 誤解：`UrlService` 用 JSON 套件把資料讀出來就好。
- ✅ 正解：那等於讓 application 層知道 cache 的格式；倉庫怎麼打包是倉庫的事，你拿到的應該是貨。
- ❌ 誤解：`set` 不會失敗，所以 `catch` 裡空著就好。
- ✅ 正解：吞掉它的話，萬一真的發生，cache 永遠寫不進去、每個 redirect 都打 DB，而且沒人知道。
- ❌ 誤解：`Optional.ofNullable` 比較安全，到處用。
- ✅ 正解：值不可能是 `null` 時用 `Optional.of`——`ofNullable` 會誤導讀者，`of` 在意外出現 `null` 時立刻失敗。

**一句話記憶法**

> 外部來的資料出錯 → 降級；程式本身寫錯 → 大聲失敗。能預期的情況用 `if`，意外才交給例外。

---

## 5. @Async 是一個替身（proxy）

---

**核心概念**

Spring 注入給你的不一定是原本的物件，而是一個型別相同的**替身**。`@Async` 的 `executor.submit(...)` 就是替身在呼叫端的執行緒上替你做的。

**運作原理**

- 類比：你撥老闆的電話，接起來的是秘書。秘書看到「不急」，回你「收到」、把事情放進待辦籃交給助理，你立刻掛電話。
- 啟動時 Spring 建好真正的 `ClickService`，看到 `@Async` 且有 `@EnableAsync`，就產生一個執行期動態子類別（替身），把**替身**注入給別人。
  `UrlService` 上的 `@Transactional` 也是同一套機制。
- 替身只攔截**從外部經過它**的呼叫。以下全部會讓 `@Async` **安靜地失效、變回同步**，不會報錯：
  - **self-invocation**：同一個 class 裡 `this.record(e)`，`this` 是真正的物件
  - `private` 或 `final` 方法：子類別覆寫不了
  - 忘了加 `@EnableAsync`：根本不會產生替身
- 驗證是否真的非同步：看 log 前綴的執行緒名稱（P2.5-02）。request 執行緒是 `nio-8080-exec-N`（Boot 預設格式最多顯示 15 字元），
  executor 的執行緒是 `task-N`。

**實際應用**

```
UrlService/Controller ──record(e)──▶ [ClickService 替身] ──submit──▶ executor
                     ◀──立刻 return──                                  │（另一條執行緒）
                                                                       ▼
                                                     [真正的 ClickService].record(e)
```

```java
// 替身概念上長這樣（實際在執行期產生，看不到原始碼）
class ClickService$$SpringCGLIB extends ClickService {
    @Override
    public void record(...) {
        executor.execute(() -> target.record(...));   // 不等結果，直接 return
    }
}
```

**設計權衡**

| 優點 | 缺點 |
|---|---|
| 呼叫端不用改，非同步細節不散落在業務程式碼 | 行為被藏起來：看 `clickService.record(...)` 這一行看不出它是非同步；失效時不會報錯 |

**常見誤解**

- ❌ 誤解：加了 `@Async` 就一定是非同步。
- ✅ 正解：必須是 `public`、從另一個 bean 呼叫、而且有 `@EnableAsync`。不符合時安靜地變回同步。

**一句話記憶法**

> `@Async` 是秘書；不經過秘書的電話，老闆就自己接。

---

## 6. thread pool：兩個上限必須同時存在

---

**核心概念**

`ThreadPoolExecutor` 處理新任務的順序是：**先開到 core → 再排隊 → queue 滿了才開到 max → 都滿了才拒絕**。

**運作原理**

```
新任務進來
  ├─ ① 執行緒數 < core？      → 開新執行緒
  ├─ ② queue 還放得下？        → 排隊
  ├─ ③ 執行緒數 < max？        → 開新執行緒（只有 queue 滿了才會走到這步）
  └─ ④ 都不行                  → 交給 rejection handler
```

- **Boot 3.5.11 的預設值**（`TaskExecutionProperties.java:116-140`）：core 8、max `Integer.MAX_VALUE`、queue `Integer.MAX_VALUE`、前綴 `task-`。
  queue 永遠不會滿 → ③ 永遠不會發生 → 實質是「**8 條執行緒＋無上限 queue**」。
- **無上限 queue 的試算**（DB 變慢到每筆 INSERT 50 ms）：8 條 × 20 筆/秒 = 160 筆/秒；每秒進來 10,000 → queue 每秒多 9,840 筆；
  一小時約 3,500 萬筆 × 0.5 KB ≈ 17 GB → OOM。崩潰前 GC 先瘋狂停頓、p99 爆掉；崩潰時 queue 裡的點擊也全部消失。
  **非關鍵功能拖垮了關鍵路徑。**
- **queue 有上限、max 卻沒有上限**：queue 滿了走到 ③，每來一個任務開一條執行緒 → 搶光 Hikari 的 10 條連線（搶不到的最多等 30 秒）→
  撞上作業系統的執行緒上限（`OutOfMemoryError: unable to create native thread`），而且**永遠走不到 ④**，丟棄計數一直是 0。
- 結論：**max = core（固定執行緒）＋ 有上限的 queue**。
- **queue 容量怎麼訂**——一個下限、兩個上限：

  | 依據 | 問題 | 方向 |
  |---|---|---|
  | 容忍的卡頓長度 | DB 卡幾秒內一筆都不能丟？ | 下限：5 秒 × 10,000/秒 = 50,000 筆 |
  | 記憶體預算 | 最多佔 heap 幾 %？（JVM 預設最大 heap = 實體記憶體 1/4） | 上限：50,000 × 0.5 KB ≈ 25 MB，128 MB heap 下約 20% |
  | 重啟遺失量 | `await-termination` 預設 `false` | 上限：queue 越大，重啟丟越多 |

  queue 吸收的是**卡頓**（幾秒）；**故障**（5 分鐘 ≈ 300 萬筆 ≈ 1.5 GB）就讓它滿出來、交給 rejection handler。
- **core 的另一個意義：佔用幾條 DB 連線。** `hikari.maximum-pool-size: 10`，預設 8 條執行緒 DB 一慢就各佔一條，只剩 2 條給 redirect。
  core 4 → 永遠留 6 條給關鍵路徑。
- 延伸（未處理）：以 10,000 次/秒來算，即使 DB 健康（每筆 2–5 ms），少量執行緒逐筆 INSERT 也跟不上，需要**批次 INSERT**——留給 B-05 壓測驗證。

**實際應用**

```yaml
# 📍 Where: application.yaml（必須在 spring: 底下，P2.5-02 的 logging: 就是放錯層級才失效）
spring:
  task:
    execution:
      pool:
        core-size: 4 # 點擊寫入最多佔 Hikari 10 條連線中的 4 條
        max-size: 4 # 等於 core-size : queue 滿了就直接交給 rejection handler，不另開執行緒
        queue-capacity: 50000 # 約可吸收 5 秒卡頓 / 約 25 MB；重啟時最多遺失 5 萬筆
```

**設計權衡**

| 優點 | 缺點 |
|---|---|
| 記憶體與連線都有上限；故障時 redirect 不受影響 | 尖峰超過容量就丟資料；容量需要依負載重新評估 |

**常見誤解**

- ❌ 誤解：pool 會先開到 max 才排隊。
- ✅ 正解：先排隊，queue 滿了才開到 max。
- ❌ 誤解：設了 queue 上限就安全了。
- ✅ 正解：max 沒設上限時，queue 一滿執行緒就無限增生。

**一句話記憶法**

> queue 沒上限吃光記憶體，max 沒上限吃光執行緒；兩個上限一起設，滿了才會輪到你的 handler。

---

## 7. 失敗語意：best-effort，丟資料要記帳

---

**核心概念**

點擊紀錄是 **best-effort（盡力而為）**：一筆點擊最多記一次，也可能沒記到；統計是近似值。這是一個**刻意的產品決定**——redirect 能用比統計準確重要。

**運作原理**

- 四種 rejection policy：

  | Policy | queue 滿時 | 適合點擊紀錄嗎 |
  |---|---|---|
  | `AbortPolicy`（預設） | 丟 `TaskRejectedException` | ❌ |
  | `CallerRunsPolicy` | request 執行緒自己同步 INSERT | ❌ 拖慢 redirect |
  | `DiscardPolicy` | 安靜地丟掉 | ✅ 但「安靜」要補救 |
  | `DiscardOldestPolicy` | 丟最舊的再放新的 | 丟的數量一樣，較複雜 |

- **`AbortPolicy` 為什麼會讓 redirect 回 500**：預設 handler 是 `AbortPolicy`（spring-context 6.2.16 `ExecutorConfigurationSupport.java:86`），
  而 `void` 的 `@Async` 方法是在**呼叫端執行緒**上 `executor.submit(task)`（spring-aop 6.2.16 `AsyncExecutionAspectSupport.java:297`）
  → 例外丟在 request 執行緒 → `GlobalExceptionHandler` catch-all → 500。
- **丟資料可以，但不能安靜地丟**：
  - 「一段時間沒有新事件就警報」抓不到——DB 只是變慢時每秒仍寫入 160 筆，警報不會響；半夜低流量又會誤報。那是在看**間接症狀**。
  - 在丟資料的那一刻直接計數。不要逐筆印 log：出事時每秒近萬行，log 本身變成第二場災難（還會搶鎖，P2.5-02）。
  - 計數器用 `AtomicLong`：rejection handler 跑在**多條 request 執行緒**上，`count++` 是「讀 → 加 → 寫」三步，會漏算；`incrementAndGet()` 用 CAS 一次完成。
- **點擊已發生、DB 卻沒有那一筆的三個出口**（P3-02 暖身題，學習者答「忘記了」後補進本節）：

  | 出口 | 發生時機 | 有沒有留下紀錄 | 出處 |
  |---|---|---|---|
  | ① queue 滿 → 被拒 | 背景寫入跟不上（DB 變慢），queue 塞滿 5 萬筆 | `rejectedCount` 計數＋取樣 WARN | `AsyncConfig` 的 rejection handler |
  | ② 重啟／crash | queue 裡還沒寫進 DB 的點擊直接消失 | 無 | `spring.task.execution.shutdown.await-termination` 預設 `false`（Boot 3.5.11）。就算改成 `true` 也只救得了正常關機，`kill -9`、OOM 照樣丟 |
  | ③ 背景寫入失敗 | `save()` 在背景執行緒丟例外（DB 斷線、constraint 違反） | 每筆一行 ERROR，不重試 | `void` 的 `@Async` 例外不會傳回呼叫端，由 `SimpleAsyncUncaughtExceptionHandler` 印 log 就結束（spring-aop 6.2.16 `SimpleAsyncUncaughtExceptionHandler.java:39`）。DB 掛掉時每筆都印一次 → 留給 P3-05 一起處理 |

- **對讀取端（P3-02 統計）的影響**：
  - 點擊數是**下限**，不是精確值：三個出口都只會讓數字變少，不會變多。
  - 有**延遲**（最終一致）：剛點的那一下可能還在 queue 裡，立刻查 stats 不一定看得到。整合測試不能「點完馬上斷言」，要用 Awaitility 等。
- 需要「一筆都不能少」（例如計費）時，要改用持久化的 queue（Kafka、Redis Stream）或 outbox pattern——超出本專案範圍。

**實際應用**

```java
// 📍 Where: infrastructure/config/AsyncConfig.java
@Configuration
@EnableAsync          // 獨立設定類別：放在 main class 會被 @WebMvcTest 等 slice test 一起載入
@Slf4j
public class AsyncConfig {
    private final AtomicLong rejectedCount = new AtomicLong(0);

    @Bean   // Boot 3.5.11 的 ThreadPoolTaskExecutorCustomizer：保留 Boot 建的 executor，只改需要改的
    public ThreadPoolTaskExecutorCustomizer threadPoolTaskExecutorCustomizer() {
        return executor -> executor.setRejectedExecutionHandler((runnable, exec) -> {
            // TODO(P3-05): replace by Micrometer Counter
            long n = rejectedCount.incrementAndGet();
            if (n == 1 || n % 1000 == 0) {
                log.warn("Rejected execution count: {}", n);   // 取樣，不逐筆
            }
        });
    }
}
```

**設計權衡**

| 優點 | 缺點 |
|---|---|
| DB 出問題時 redirect 照常；記憶體與連線受控 | 統計是近似值；重啟會掉 queue 裡的點擊；背景例外只有 log |

**常見誤解**

- ❌ 誤解：用「寫入量下降」的警報就能發現丟資料。
- ✅ 正解：在丟資料的地方直接計數；觀察原因，不要從症狀反推。

**一句話記憶法**

> 待辦籃要有上限；裝不下的可以丟，但每丟一件都要記帳。

---

## 8. 跨執行緒交棒：交出去的是紙條，不是信封

---

**核心概念**

所有屬於「這次請求」的資料，都要在 **request 執行緒上**取成單純的不可變值，再交給背景執行緒。

**運作原理**

- **`HttpServletRequest` 不能傳給背景執行緒**：Tomcat 會回收重用 request 物件。背景讀取的時間點決定結果：回收前 → 正確；
  回收後 → `null` 或 `IllegalStateException`；被下一個請求重用 → **讀到別人的 IP 和 UA，而且不會有任何錯誤**。本機低流量幾乎都落在第一種，測試全過。
- 綁在 `ThreadLocal` 上的東西換了執行緒都會消失：`SecurityContext`、P3-04 的 MDC、transaction。
  （背景執行緒的單筆 INSERT 沒問題：Spring Data 的 `save` 自己帶 `@Transactional`。）
- **點擊時間也一樣**：在 `@Async` 的 `record()` 裡 `now()`，拿到的已經是**排完隊**的時間；DB 卡住時可能晚好幾分鐘，「每分鐘點擊數」整個偏掉。
  （這是導師原本 checklist 的錯誤，課中更正。）因為時間在 request 執行緒就取好了，排隊多久都不會讓時間戳失準——排隊的代價只剩記憶體與重啟遺失。
- **DB 的 `DEFAULT now()` 救不了**：Hibernate 的 INSERT 會列出所有對應的欄位，`clicked_at` 為 `null` 時會**明確送出 NULL**；
  `DEFAULT` 只在欄位**沒出現在 INSERT 裡**時才生效 → `null value in column "clicked_at" violates not-null constraint`。
- **`@Column(nullable = ...)` 在本專案只是文件**：`ddl-auto: validate` 不驗 nullability（P2.5-05），而且 classpath 上有 Bean Validation 時，
  Hibernate 會關掉自己的 runtime null 檢查（6.6.42 `TypeSafeActivator.java:114-118`）。課中 nullable 曾被整組寫反、測試照樣全綠——
  唯一的防線是 code review，所以要和 `V1` 對齊。
- `ZonedDateTime.now()` 用的是 JVM 所在機器的時區（課中看到 `+08:00[Asia/Taipei]`；CI runner 是 UTC）。寫進 `TIMESTAMPTZ` 都是同一個時間點，
  但 P3-02 的「每日統計」要決定用哪個時區切日。

**實際應用**

```java
// 📍 Where: interfaces/rest/RedirectController.java
// ⚠️ What to notice: 時間、IP、UA 都在 request 執行緒取好；只有查到 URL 才記錄
public ResponseEntity<Void> redirectToOriginal(@PathVariable String shortCode, HttpServletRequest request) {
    ZonedDateTime clickedAt = ZonedDateTime.now();
    Url url = urlService.findByShortCode(shortCode)
            .orElseThrow(() -> new UrlNotFoundException("Short code not found: " + shortCode));
    clickService.record(url.getId(), clickedAt, request.getRemoteAddr(), request.getHeader("User-Agent"));
    return ResponseEntity.status(HttpStatus.FOUND).location(URI.create(url.getOriginalUrl())).build();
}
```

- `request.getHeader("User-Agent")` 沒帶時回 `null`，不會出錯。改用 `@RequestHeader("User-Agent")` 則**必須** `required = false`，
  否則缺 header 的請求會丟例外、被 catch-all 轉成 500。
- IP 用 `getRemoteAddr()`，和 `RateLimitFilter` 一致，proxy 問題留給 P4-02。手動驗證時 `curl localhost` 可能走 IPv6，存進去的是
  `0:0:0:0:0:0:0:1`（`VARCHAR(45)` 就是為了容納最長的 IPv6 位址）。

**設計權衡**

| 優點 | 缺點 |
|---|---|
| 背景執行緒不依賴任何會被回收或換執行緒就消失的物件 | 呼叫端要多寫幾行取值；`record` 參數變多（IP、UA 都是 `String`，順序寫反編譯器不會發現） |

**常見誤解**

- ❌ 誤解：讓 DB 的 `DEFAULT now()` 補點擊時間就好。
- ✅ 正解：Hibernate 會明確送 NULL；而且就算生效，記到的也是 INSERT 時間，不是點擊時間。

**一句話記憶法**

> 交給背景的是寫好的紙條，不是整個信封；時間也是紙條上的一個欄位。

---

## 9. 實作設計：誰觸發、放哪一層

---

**核心概念**

查詢不應該帶有副作用；記錄點擊由 controller 在查詢成功後觸發。

**運作原理**

- 選 A（`RedirectController` 觸發）而不是 B（塞進 `UrlService.findByShortCode`）：選 B 的話，P3-03 的 stats 端點也要用 code 查 URL，
  **每看一次統計就多記一筆點擊**。
- A 的代價：規則在 `interfaces` 層；將來有第二個會 redirect 的入口（例如 F9 QR code）時要記得呼叫。屆時可改成 `UrlService` 裡專門給 redirect 的方法。
- 分層（和 `UrlRepository` 同一個模式）：

  | 元件 | 層 |
  |---|---|
  | `ClickEvent` | `domain/model` |
  | `ClickEventRepository`（`void save(ClickEvent)`） | `domain/port` |
  | `ClickEventEntity`、`SpringDataClickEventRepository`、`JpaClickEventRepositoryAdapter` | `infrastructure/persistence` |
  | `ClickService`（`@Async record(urlId, clickedAt, ip, ua)`） | `application/service` |
  | `AsyncConfig`（`@EnableAsync`＋customizer） | `infrastructure/config`——它決定「怎麼執行」，不是「業務要做什麼」 |

- port 收 `ClickEvent` 而不是 `urlId`：port 講 domain 的語言；adapter 只負責存，不做決定。回傳 `void`——沒人需要結果。
- **`@Id` 不能照抄 `UrlEntity`**：`urls.id` 是 `UrlService` 先用 `nextval` 拿到的，所以沒有 generator；
  `click_events.id` 是 `BIGSERIAL`，需要 `@GeneratedValue(strategy = GenerationType.IDENTITY)`。
- `url_id` 直接對應 `Long`，不用 `@ManyToOne`（手上只有 id，`@ManyToOne` 反而要先載入整個 entity）。
- adapter 用 `save` 不用 `saveAndFlush`：`UrlRepository` 用 `saveAndFlush` 是為了在 `try` 裡觸發 unique 衝突，點擊紀錄沒有這個需求。
- `RedisCacheService` 改成 constructor 注入 TTL（`@Value` 移到參數、`private final long`、拿掉預設值）：
  - 兩個 constructor 都沒標 `@Autowired` 時，Spring 會找無參數 constructor → `No default constructor found`，所有 integration test 失敗（課中實際發生）
  - 只留一個 constructor：Spring 和測試走同一條路徑，不需要「測試專用」constructor
  - 拿掉預設值後，YAML 少了 `cache.ttl-hours` 會**直接啟動失敗**（`@Value` 解析不了 placeholder 會丟例外；`@ConfigurationProperties` 則會安靜保留字面值，見 P2.5-06）

**一句話記憶法**

> 查詢不帶副作用；誰決定「怎麼執行」，誰就住 infrastructure。

---

## 10. Mockito 與 AssertJ：這次踩過的坑

---

**核心概念**

mock 是只照劇本演出的臨時演員：有劇本（stub）就照劇本回答，沒劇本就回傳最不會出事的空值。

**運作原理**

- **Mockito 預設值**（固定、可預期，不是「不確定」）：

  | 回傳型別 | 預設值 |
  |---|---|
  | `Optional` | `Optional.empty()` |
  | 集合 | 空集合 |
  | 數字與包裝型別、`boolean` | `0`、`0L`、`false` |
  | 其他物件 | `null`（P1-10 寫過：`save()` 不 stub 會回 `null` → NPE） |

- **stub 的參數 = service 實際收到的值**：`findByShortCode(x)` 的名稱代表「查哪一欄」（`WHERE short_code = x`），參數是「要找的值」。
  使用者打 `/my-blog` 時，service 只有 `"my-blog"`，兩欄都用它問一次；`"b"` 是查到之後才知道的。
  stub 了 `findByShortCode("b")` → 永遠不會被用到，測試照綠只是因為預設值剛好也是 empty。和 cache key bug 是同一個誤解。
- **matcher 全有或全無**：`any(...)` 實際回傳 `null` 並把規則登記到 Mockito 內部的清單；參數 2 個、規則 1 條時對不上 → `InvalidUseOfMatchersException`。
  固定值要包成 `eq(...)`。
- **captor 用在「確實發生過」的呼叫上**，再取出參數斷言；預期 0 次呼叫時用 `never()` 或 `verifyNoInteractions(mock)`（後者連將來新增的方法都涵蓋）。
- **over-specified**：`verify(cache).set("my-blog", stored)` 多綁了「必須是同一個物件」（`Url` 沒覆寫 `equals`）；哪天寫入前先複製一份，行為正確測試卻紅。
- **兩個值要刻意不同**：shortCode `"b"` vs alias `"my-blog"`、IP `"203.0.113.7"`（RFC 5737 文件用 IP；MockMvc 預設 `127.0.0.1`）vs UA `"Mozilla/5.0 test"`
  ——相同的話分不出用的是哪一個。
- **測試要守在 bug 會發生的地方**：「故意把參數傳反、再斷言存反」的 `ClickServiceTest` 保護不到任何東西；參數順序會錯的是**呼叫端**，
  所以守在 `RedirectControllerTest`。
- **不要用 Java 的 `assert`**：JVM 預設關閉（Gradle 8.14.4 的 `Test` task 剛好預設開 `-ea`），失敗訊息沒有 expected/actual，值為 `null` 時丟 NPE。
  用 AssertJ：`assertThat(x).isEqualTo(y)`、`assertThat(optional).isPresent()`、`isNull()`。
- **IDE 自動 import 要看 package**：`RejectedExecutionHandler` 有 JDK／Tomcat／Netty 三個同名型別；Awaitility 有 Testcontainers 內部的 `shaded` 版本。
  import 錯的 `isNotInstanceOf` 會**永遠成立**。package 名裡有 `shaded`、`internal`、`impl` 的都別用。

**實際應用**

```java
// 📍 Where: RedirectControllerTest.java
// 🎯 Why: 守住呼叫端——IP、UA、urlId 有沒有正確從 request 傳進 record()
mockMvc.perform(get("/b").header("User-Agent", "Mozilla/5.0 test")
                .with(req -> { req.setRemoteAddr("203.0.113.7"); return req; }))
        .andExpect(status().isFound());
verify(clickService).record(eq(42L), any(ZonedDateTime.class), eq("203.0.113.7"), eq("Mozilla/5.0 test"));
```

紅燈實驗（controller 對調 IP 與 UA）的失敗訊息：

```
Argument(s) are different! Wanted:
    record(42L, <any ZonedDateTime>, "203.0.113.7", "Mozilla/5.0 test")
Actual invocations have different arguments at positions [2, 3]:      ← 從 0 開始數：第 3、4 個參數
    record(42L, 2026-10-04T03:25:04...+08:00[Asia/Taipei], "Mozilla/5.0 test", "203.0.113.7")
-> at ...RedirectController.redirectToOriginal(RedirectController.java:37)
```

**常見誤解**

- ❌ 誤解：沒 stub 的 `Optional` 方法回傳「有值但不確定是不是空的」。
- ✅ 正解：固定回 `Optional.empty()`。
- ❌ 誤解：`findByShortCode` 的參數一定是 short code。
- ✅ 正解：名稱指的是查哪一欄；參數是使用者傳進來的值（可能是 alias）。`UrlService` 的參數名 `shortCode` 本身有誤導性（TODO：改名為 `code`）。

**一句話記憶法**

> stub 寫的是 service 會問的問題；一個從沒看過它失敗的測試，你不知道它在守什麼。

---

## 11. 測試非同步與設定：Awaitility、驗規則、紅燈實驗

---

**核心概念**

非同步結果用「輪詢＋逾時」等待；設定用「規則」驗證而不是寫死數值；每個新測試都要親眼看過它紅一次。

**運作原理**

- **非同步的 race**：302 回來時 INSERT 可能還在排隊，下一行直接查 → 時有時無。
  - `Thread.sleep` ❌ 每次白等，CI 慢一點照樣失敗
  - 換成 `SyncTaskExecutor` △ 測不到非同步本身（忘了 `@EnableAsync`、傳 `HttpServletRequest` 都照樣過）
  - **Awaitility** ✅ 一通過就結束，超過 `atMost` 才失敗（`spring-boot-starter-test` 3.5.11 已帶 4.2.2）。代價：失敗時要等滿 `atMost`。
  - 有 mock 的 `RedirectControllerTest` 不需要 Awaitility：`ClickService` 是 mock，`@Async` 根本不作用。
- **端到端測試要證明它真的走過那條路**：兩次 GET 之間斷言 `hasKey("url:v2:" + code)`。少了這行，cache 寫入壞掉（每次都 miss）時 DB 回來的 `Url` 一樣有 id，
  一樣記 2 筆 → 綠燈，卻完全沒驗到 cache hit。
- **Arrange 走最短路徑**：直接呼叫 `UrlService.generateShortUrl`，不走註冊→登入→POST——失敗時好判斷原因，也避開所有測試共享的限流計數器。
  用 `JdbcTemplate` 直接查 `click_events`：不為測試改 production code，驗證的是資料真的進了 DB；用 `url_id` 篩選，因為容器是共用的。
- **驗規則不驗數值**（學習者自己提出「寫死數值以後調 YAML 就會紅」）：

  | 規則 | 斷言 |
  |---|---|
  | 點擊寫入最多用少於一半的 DB 連線（政策） | `core < hikari.maximumPoolSize / 2`（`DataSource.unwrap(HikariDataSource.class)` 取得） |
  | 固定執行緒 | `max == core` |
  | queue 有上限且在記憶體預算內 | `isBetween(1, 100000)`——100,000 是預算（約 50 MB），不是調整值；`isNotEqualTo(MAX_VALUE)` 太弱（`MAX_VALUE - 1` 和 `0` 都會過） |
  | customizer 有套用 | handler `isNotInstanceOf(java.util.concurrent.ThreadPoolExecutor.AbortPolicy.class)` |

  YAML 寫錯層級、打錯字、customizer 被刪時 Boot 都不會報錯，只會退回預設值——這個測試把「設定有生效」變成保證。
- **snapshot 測試把 cache 格式釘死**（`RedisCacheServiceTest`）：
  - 測試 1：`set` 寫出的字串 == 寫死的 v2 JSON → 格式一變就紅
  - 測試 2：`get` 讀寫死的**舊** v2 JSON → 讀不懂就紅（這才是 breaking change 真正造成的故障）
  - P4-04 加 `isActive`：測試 1 紅、測試 2 綠 → 不是 breaking change。⚠️ 更新時**只改測試 1 的預期值**，測試 2 的輸入要保持舊格式
    （它代表 Redis 裡已存在的資料）；現在兩者共用 `V2_JSON` 常數，建議之後拆成兩個名字。
- **紅燈實驗紀錄**：

  | 實驗 | 結果 |
  |---|---|
  | `findAndCache` 改回 `cacheService.set(url.getShortCode(), url)` | alias 測試：`Argument(s) are different!`（Wanted `"my-blog"`，實際 `"b"`） |
  | controller 對調 IP 與 UA | 302 與「沒帶 UA」兩個測試都紅，`positions [2, 3]` |
  | `RedisCacheService.get` 的 id 改成 `null`（回到 §F8 前） | 兩次 GET 都 302；背景 `null value in column "url_id" ... violates not-null constraint`＋`Unexpected exception occurred invoking async method`；Awaitility 等滿 5 秒後 `expected: 2L but was: 1L` |

  第三個實驗就是 §F8 在正式環境的樣子：沒有請求失敗，只有背景 ERROR；cache 命中率 95% 時，統計只剩約 5% 的真實點擊。

**實際應用**

```java
// 📍 Where: integration/ClickRecordingIntegrationTest.java
mockMvc.perform(get("/" + shortCode)).andExpect(status().isFound());   // miss → 查 DB → 寫 cache
assertThat(redisTemplate.hasKey("url:v2:" + shortCode)).isTrue();      // ⚠️ 證明下一次是 cache hit
mockMvc.perform(get("/" + shortCode)).andExpect(status().isFound());   // hit
await().atMost(Duration.ofSeconds(5))
        .untilAsserted(() -> assertThat(countClicks(urlId)).isEqualTo(2));
```

**常見誤解**

- ❌ 誤解：測試寫死設定值是好事，因為改了會提醒。
- ✅ 正解：數字只是套用規則的結果；驗規則，數字就只需要寫在 YAML（附理由）裡。
- ❌ 誤解：`isNotInstanceOf(RejectedExecutionHandler.class)` 能證明 customizer 有套用。
- ✅ 正解：所有 handler 都實作這個 interface（JDK 版會永遠紅；import 到 Tomcat 版會永遠綠）。要比對具體的 `AbortPolicy`。

**一句話記憶法**

> 等非同步用輪詢不用睡；驗關係不驗數字；沒紅過的測試不算數。

---

## 12. 實作與驗收

| Step | 內容 | commit |
|---|---|---|
| 1 | cache 升級：`url:v2:`、`CachedUrl`、JSON、`UrlServiceTest` 補 cache-hit 與 alias-miss 測試 | `af3b5b7` |
| 2 | `ClickEventRepository` port＋JPA adapter／entity | `82551f9` |
| 3 | `ClickService`（`@Async`）＋`ClickServiceTest` | `ad285c1` |
| 4 | `AsyncConfig`＋YAML（4 / 4 / 50000）＋`AsyncExecutorConfigIntegrationTest`（驗規則） | `4dba8ff` |
| 5 | `RedirectController` 接上 `ClickService`＋`RedirectControllerTest`（302／404／410／缺 UA） | `0fbdfc0` |
| 6 | `ClickRecordingIntegrationTest`（miss＋hit 端到端） | `bb467be` |
| — | `RedisCacheService` 改 constructor 注入 TTL、拿掉預設值 | `45554a8` |
| — | `RedisCacheServiceTest`（v2 格式 snapshot） | `e7eab10` |
| 7 | `bootRun` 手動驗證：302、INSERT 在 `task-N`、Redis 裡的 v2 JSON、`click_events` 資料 | 學習者確認成功 |

**驗收中抓到的 bug（全部在 commit 前修好）：**

1. `readValue(null)` 丟 `IllegalArgumentException` → 每次 cache miss 都 500（4 個 redirect integration test 失敗）。重構時拿掉了原本的 `Optional.ofNullable(value)`
2. `set(url)` 用 `url.getShortCode()` 當 key → 寫 `url:v2:b`、讀 `url:v2:my-blog`，alias 永遠不命中。**所有測試都是綠的**
3. 前綴少冒號 `"url:v2"` → `url:v2abc`，和舊命名空間 `url:` + `v2abc` 重疊
4. 讀取用 `Url.class` 而不是 `CachedUrl`——能讀（Jackson 會直接寫入有 getter 的 private 欄位），但決定 3 的脫鉤失效
5. `ClickEventEntity` 的 nullable 整組寫反——測試全綠
6. 兩個 constructor → `No default constructor found`，所有 integration test 失敗

**驗收標準（review §F8）：**
- [x] cache 命中時回傳的 `Url` 帶 `id`（`UrlServiceTest` cache-hit 測試＋`ClickRecordingIntegrationTest`）
- [x] cache 命中與未命中都能記錄點擊（端到端測試，紅燈實驗已驗）
- [x] 舊格式資料不會讓新程式出錯（key 版本隔離；讀不懂時降級）
- [ ] P4-04：`isActive` 放進 cache＋停用時的 cache invalidation（留給 P4-04）

---

## 13. 主題關聯圖

```
                         review §F8（cache hit 拿不到 url_id）
                                       │
               ┌───────────────────────┴───────────────────────┐
               ▼                                               ▼
      cache value 升級（§1–4）                         點擊紀錄（§5–9）
      位置 vs 名稱 → JSON                              @Async = proxy（替身）
      key 版本 url:v2:                                 thread pool 兩個上限
      CachedUrl 封裝                                    best-effort＋記帳
      降級 vs fail fast                                 request 執行緒取值
               │                                               │
               └───────────────┬───────────────────────────────┘
                               ▼
                 RedirectController：查 → 記錄 → 302
                               │
                               ▼
              測試（§10–11）：Mockito 劇本／matcher／captor
              Awaitility／驗規則不驗數值／snapshot／紅燈實驗
                               │
     ┌─────────────────┬───────┴─────────┬──────────────────┬──────────────────┐
     ▼                 ▼                 ▼                  ▼                  ▼
  P3-02 聚合統計    P3-03 stats API    P3-04 MDC          P3-05 metrics       P4-04 soft delete
  （idx_click_      （查詢不帶副作用    （ThreadLocal 不會  （丟棄計數、背景     （CachedUrl 加
   events_url_id、   → 不算點擊）        跟著 @Async 走）    例外改 Micrometer） isActive、
   時區切日、                                                                   cache invalidation）
   統計是近似值）
                                                            B-05 壓測：批次 INSERT？queue 容量？
```

---

## 14. 建議的下一步

### 1. 收尾

1. 在 `docs/url-shortener-analysis.md` 勾選 **P3-01**（由你自己勾）。
2. 文件 commit：本筆記＋`CLAUDE.md`（cache key 與 click recording 兩條）＋`PROJECT-NOTES.md`，例如
   `docs(learning): add P3-01 note, record async click decisions`。
3. `dev → main` 的 PR：照慣例用 **merge commit**。

### 2. 實作（下一個 P-task）

**P3-02** — `AnalyticsService` 聚合每個 URL 的點擊統計。開工前想好：
- 聚合查詢靠 `idx_click_events_url_id`（PostgreSQL 不會自動替外鍵建 index，P2.5-05）
- 「每日點擊數」用哪個時區切日（`ZonedDateTime.now()` 在本機是 `+08:00`、CI 是 UTC）
- 統計是 best-effort 的近似值——API 回應或文件要不要說明？

### 3. 待決定（未登記為任務）

| 項目 | 說明 |
|---|---|
| `UrlService` 參數改名為 `code` | `findByShortCode` / `findAndCache` 的 `shortCode` 參數裝的其實可能是 alias（`UrlServiceTest` 已留 TODO） |
| cache port | `UrlService` 直接依賴 `infrastructure.cache.RedisCacheService`，是 application → infrastructure 的反向依賴 |
| 具名 rejection handler | 把 lambda 改成 `CountingDiscardPolicy`：測試可以精確斷言型別，計數與取樣 log 也能單獨測 |
| 拆 `V2_JSON` 常數 | 寫入預期值與「Redis 裡的舊資料」分開命名，P4-04 時才不會一起改掉 |
| 背景例外的 log 量 | DB 掛掉時每筆點擊都印 ERROR＋stack trace，和 P3-05 的計數一起處理 |

### 4. 閱讀

- Spring Framework Reference：*Task Execution and Scheduling* → `@Async`、*Proxying Mechanisms*（self-invocation）
- Spring Boot Reference：*Task Execution and Scheduling*（`spring.task.execution.*`、`ThreadPoolTaskExecutorCustomizer`）；
  *Testing → User Configuration and Slicing*（`@Enable*` 不要放 main class）
- JDK `ThreadPoolExecutor` Javadoc：*Queuing* 與 *Rejected tasks* 兩節（①②③④ 的官方說法）
- Awaitility Usage：`atMost`、`untilAsserted`、`during`

### 5. 思考

> 照「cache 只是副本，壞了就回去找正本」的原則：如果 **Redis 整台掛掉**（`get` 丟 `RedisConnectionFailureException`），redirect 應該退回 DB 嗎？
> 每秒 10,000 次請求全部打到只有 10 條連線的 DB 會怎樣？這和 §6「非關鍵功能不能拖垮關鍵路徑」是同一個問題，還是相反的問題？

---

*此筆記由 Backend Tutor（Socratic Teaching Session）生成。*
