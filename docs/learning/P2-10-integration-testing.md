# 📚 學習筆記：Testcontainers 整合測試（含一場真實 bug 破案）

> **學習日期：** 2026-07-05
> **涵蓋主題：** P2-10 整合測試 vs 單元測試、Testcontainers、@ServiceConnection、動態 port、分層測試、singleton 容器、測試隔離、id 生成策略、整合測試抓真 bug
> **學習者程度：** Intermediate → Advanced

---

## 目錄
1. [整合測試 vs 單元測試：mock 的天花板](#1-整合測試-vs-單元測試mock-的天花板)
2. [Testcontainers：用過即丟的真實環境](#2-testcontainers用過即丟的真實環境)
3. [動態 port 的接線](#3-動態-port-的接線)
4. [從 migration 開始：地基與可重用 base class](#4-從-migration-開始地基與可重用-base-class)
5. [分層測試策略：repo-level vs service-level](#5-分層測試策略repo-level-vs-service-level)
6. [Singleton 容器與生命週期坑](#6-singleton-容器與生命週期坑)
7. [測試隔離：共用狀態要主動重置](#7-測試隔離共用狀態要主動重置)
8. [整合測試的回報：抓出被誤導訊息藏住的真 bug](#8-整合測試的回報抓出被誤導訊息藏住的真-bug)
9. [id 生成策略的取捨](#9-id-生成策略的取捨)
10. [主題關聯圖](#10-主題關聯圖)
11. [建議的下一步](#11-建議的下一步)

---

## 1. 整合測試 vs 單元測試：mock 的天花板

---

**核心概念**
單元測試驗證「你的程式碼邏輯」；整合測試驗證「元件之間的接縫」。mock 的回傳值是你**假設**的，DB 約束、transaction、真實 SQL 都不會執行。

**運作原理**
- 類比：單元測試像分別檢查引擎、變速箱各自能不能轉；但你用 mock 把它們接起來時，那個「接點」是你假裝的。整合測試把它們真的接上、灌真的油，看**接縫處會不會漏**。
- 在 P2-09，`UrlServiceTest` 把 `UrlRepository` 整個 mock 掉——`when(existsByCustomAlias(...)).thenReturn(false)` 是在假裝 DB 的回答。

**實際應用**
以下這些 bug，mock「無論怎麼寫都抓不到」，只有整合測試抓得到：

| 潛在 bug | 為什麼 mock 抓不到 |
|----------|---------------------|
| Spring Data 方法名拼錯 → 生成錯的 SQL | mock 直接回設定值，沒跑 SQL |
| `custom_alias UNIQUE` 沒真的建成功 | mock 沒有約束 |
| `@Transactional` 出錯後真的 rollback 嗎 | mock 沒有交易 |
| `short_code` NOT NULL 是否被違反 | mock 的 `save()` 不檢查 NOT NULL |
| Redis 真的存得進讀得出嗎 | cache 也被 mock 掉了 |

**設計權衡**

| 優點 | 缺點 |
|------|------|
| 抓到真實接縫的錯 | 慢又重（起容器、連線、真 SQL） |
| 對真 DB/Redis 驗證行為 | 不該拿來取代單元測試 |

**常見誤解**
- ❌ 誤解：測試綠了功能就一定對
- ✅ 正解：mock 全綠只證明「在你假設的世界裡邏輯對」；接縫的錯要整合測試才看得到。用 test pyramid：大量快單元 + 少量關鍵整合

**一句話記憶法**
> "Mock 測你的程式碼，整合測試測『接縫』——因為 mock 的回答是你自己編的。"

---

## 2. Testcontainers：用過即丟的真實環境

---

**核心概念**
Testcontainers 讓你在測試程式碼裡用 Java 啟動**真正的 Docker 容器**（真 PostgreSQL、真 Redis），測試結束自動銷毀。

**運作原理**
- 「真 DB 從哪來」的三選一：(A) 每人本機自裝（環境不可重現）、(B) 共用測試 DB（互相污染）、**(C) 測試當下臨時開、跑完即丟**。Testcontainers = C 的自動化版。
- 類比：Docker 容器像「便當盒（環境打包帶走）」；Testcontainers 幫你**每次現點一個全新便當、吃完即丟**。
- Flyway migration 在這個全新 DB 上真的跑一遍、建出**真的 UNIQUE 約束**。

**設計權衡**

| 優點 | 缺點 |
|------|------|
| 環境可重現（拋棄式、版本固定） | **跑測試的機器必須有 Docker 在運行** |
| 測試隔離（每次全新） | 比單元測試慢、首次要拉 image |

**常見誤解**
- ❌ 誤解：用 H2 記憶體 DB 假裝 PostgreSQL 就好
- ✅ 正解：H2 的方言/約束行為跟 PostgreSQL 不同，接縫測試要用**真的**那顆 DB

**一句話記憶法**
> "Testcontainers 是自動化的『用過即丟實驗室』——每條測試拿到的都是乾淨新便當。"

---

## 3. 動態 port 的接線

---

**核心概念**
容器每次啟動用**隨機 port**（避免衝突）。Spring 要靠「執行期問容器物件要位址」把連線接上。

**運作原理**
- 容器在測試裡是一個 **Java 物件**，執行期知道自己的真實位址：`container.getJdbcUrl()`、`container.getMappedPort(6379)`。
- 你的測試 JVM 跑在**主機**上、不在 Docker 網路裡，所以只能透過「映射出來的隨機 host port」連進去——光有容器名稱沒用。
- 兩種接法：`@DynamicPropertySource`（明確覆蓋 property）或 `@ServiceConnection`（Spring Boot 3.1+ 自動抓）。

**實際應用**
```java
// 做法 A：@DynamicPropertySource（看得見機關）
@DynamicPropertySource
static void props(DynamicPropertyRegistry registry) {
    registry.add("spring.datasource.url", postgres::getJdbcUrl);
    registry.add("spring.data.redis.host", redis::getHost);
    registry.add("spring.data.redis.port", () -> redis.getMappedPort(6379));
}

// 做法 B：@ServiceConnection（3.5.11 支援，掃描 static 欄位自動接）
@ServiceConnection
static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16");
```

**設計權衡**

| 做法 | 優點 | 缺點 |
|------|------|------|
| `@DynamicPropertySource` | 透明、任何容器都能用 | 每個 property 手接 |
| `@ServiceConnection` | 極簡 | 較「魔法」、需 3.1+ |

**常見誤解**
- ❌ 誤解：把 container 命名一下就能連上
- ✅ 正解：主機端只能靠隨機映射 port 連入；要在執行期跟 container 物件要真實位址再餵給 Spring

**一句話記憶法**
> "Container 是個 Java 物件——別猜它的 port，執行期問它。"

---

## 4. 從 migration 開始：地基與可重用 base class

---

**核心概念**
第一條整合測試幾乎「免費」：用 `@SpringBootTest` 對真 DB 開機時，Flyway 會自動跑一遍 migration，壞了 context 就起不來。

**運作原理**
- `contextLoads()` 空測試 = migration smoke test：migration 有語法/順序/約束錯，context 載入失敗 → 測試紅。
- 這條 base class 還是「之後每條整合測試都繼承的地基」，容器 + 連線都住這裡。

**實際應用**
```java
class MigrationIntegrationTest extends IntegrationTestBase {
    @Test
    void contextLoads() { }   // Flyway 壞了這裡就紅，什麼都不用寫
}
```

**設計權衡**

| 優點 | 缺點 |
|------|------|
| 幾乎零成本驗證 migration | 只證明 schema「被建立」，不證明約束「會作動」（見 §5） |

**常見誤解**
- ❌ 誤解：整合測試要放進被測 class 的 package（鏡像單元測試）
- ✅ 正解：整合測試跨多層、不屬於單一 class，放獨立的 `integration/` package 更誠實、也好整組篩選

**一句話記憶法**
> "把 app 對真 DB 開機，就是在免費驗證你的 migration。"

---

## 5. 分層測試策略：repo-level vs service-level

---

**核心概念**
你「從哪一層進去」，決定了你「真正測到的是什麼」。同一個「重複 alias」情境，從不同層進入會撞到不同的守門員、拋不同的例外。

**運作原理**
```
從 Service 進 generateShortUrl("promo") 兩次
   第 2 次 → pre-check 先攔 → DuplicateAliasException（DB 約束根本沒出手）

從 Repository 進 save(同 alias) 兩次
   → 繞過 pre-check → 直接撞 DB → DataIntegrityViolationException
```

**實際應用**
```java
// repo-level：逼真正的 DB UNIQUE 出手
repo.saveAndFlush(UrlEntity.builder().id(1L).shortCode("b").customAlias("promo")...build());
assertThrows(DataIntegrityViolationException.class, () ->
    repo.saveAndFlush(UrlEntity.builder().id(2L).shortCode("c").customAlias("promo")...build()));

// service-level：逼 pre-check + exception mapping + 真實接線
urlService.generateShortUrl(reqWithAlias("promo"), "u@test.com");
assertThrows(DuplicateAliasException.class, () ->
    urlService.generateShortUrl(reqWithAlias("promo"), "u@test.com"));
```
> ⚠️ repo-level 要用 `saveAndFlush`（不是 `save`）：JPA write-behind 會把 INSERT 延到 commit，例外就跑到 `assertThrows` 外面。`saveAndFlush` 強制立刻寫。

**設計權衡**

| 進入層 | 測到什麼 | 沒測到什麼 |
|--------|----------|-----------|
| Repository | 真正的 DB 約束會作動 | 業務邏輯 / mapping |
| Service | pre-check + 409 mapping + 接線 | DB 約束（被 pre-check 短路） |

**常見誤解**
- ❌ 誤解：測「重複 alias」隨便從哪一層測都一樣
- ✅ 正解：從 Service 進去測不到 DB 約束（pre-check 先攔）；要驗 DB 約束必須從 Repository 進去

**一句話記憶法**
> "你從哪一層敲門，決定了哪個守門員會出來應門。"

---

## 6. Singleton 容器與生命週期坑

---

**核心概念**
把 `@Container`（static）放在**共用 base class**，Testcontainers 會「每個測試類別跑完就 stop 容器」，於是後面的類別連到已死的容器 → `ConnectException`。

**運作原理**
```
測試類別 A 跑完 → @AfterAll → 共用的 static 容器被 stop
測試類別 C 開始 → 容器已死 + context 被快取沿用舊連線 → java.net.ConnectException 💥
```

**實際應用**
```java
// Singleton 模式：啟動一次、永不 stop，Ryuk 在 JVM 結束時清掉
@SpringBootTest
abstract class IntegrationTestBase {

    @ServiceConnection
    static final PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16");
    @ServiceConnection
    static final GenericContainer<?> redis = new GenericContainer<>("redis:7").withExposedPorts(6379);

    static { postgres.start(); redis.start(); }   // ← 移除 @Testcontainers / @Container
}
```

**設計權衡**

| 做法 | 優點 | 缺點 |
|------|------|------|
| `@Container` 生命週期 | 單一類別很直覺 | **多類別共用會互相 stop** |
| Singleton（start 一次不 stop） | 跨所有類別穩定共用 | 共用 = 需另解隔離（見 §7） |

**常見誤解**
- ❌ 誤解：`initializationError` 一定是測試寫錯
- ✅ 正解：`ContainerFetchException` / `ConnectException` 是「容器沒起來/已死」的環境問題，不是測試邏輯

**一句話記憶法**
> "共用容器要嘛沒人管它生命週期（singleton），要嘛第一個跑完的類別會把大家的容器關掉。"

---

## 7. 測試隔離：共用狀態要主動重置

---

**核心概念**
Singleton 容器解決了「生命週期」，卻**重新引入「共用可變狀態」**——多個測試類別共用同一個 DB，會互相污染。

**運作原理**
- 這正是當初選 DB 方案時、不選「共用測試 DB(B)」的顧慮：**怕互相影響測試資料**。singleton 把它變成現實。
- 真實案例：`AliasUniquenessIntegrationTest` commit 了一筆 `"promo"` 沒清，`CreateUrlIntegrationTest` 跑時第一次 create `"promo"` 就被 pre-check 當成重複。

**實際應用**
```java
// 在 base class 每條測試前清乾淨 → 順序無關、互不污染
@Autowired
protected SpringDataUrlRepository urlRepository;

@BeforeEach
void cleanDatabase() { urlRepository.deleteAll(); }
```

**設計權衡**

| 隔離做法 | 優點 | 缺點 |
|----------|------|------|
| `@BeforeEach deleteAll()` | 明確、順序無關 | 要記得涵蓋有寫入的表 |
| `@Transactional`（測試 rollback） | 一行、慣用 | 靠「不 commit」，會遮蓋只在 commit 才發生的行為 |

**常見誤解**
- ❌ 誤解：容器是拋棄式的，所以測試天生隔離
- ✅ 正解：容器是「整個 test run」共用的；同一 run 內的測試仍會互相污染，狀態要**主動重置**

**一句話記憶法**
> "共用同一個 DB，就要在每條測試前把桌子擦乾淨。"

---

## 8. 整合測試的回報：抓出被誤導訊息藏住的真 bug

---

**核心概念**
整合測試當場抓出一個 mock **百分之百藏得住**、而且**錯誤訊息還會騙人**的真 bug。

**運作原理（完整破案）**
```
① 測試連的是 testcontainers 全新空 DB（jdbc:...:45555/test），dev DB 也查過沒有 "promo"
② 第一次 create "promo" → pre-check 通過（DB 是空的）
③ save(url) → short_code = null（第一次 save 沒設短碼）→ Postgres 擋下
     SQLState 23502: null value in column "short_code" violates not-null constraint
④ generateShortUrl 的 catch：if (alias != null) → 丟 DuplicateAliasException("Alias promo is already taken")
⑤ 測試看到「Alias promo is already taken」——但 "promo" 從沒重複過！訊息是假的。
```

**實際應用**
兩件 P2-09 教過的事同時上演：
1. **NOT NULL bug 被真 DB 逮到**——mock 的 `save()` 不檢查 NOT NULL，永遠藏得住。
2. **P2-09 §7 的「exception 誤標」殘留邊界活了過來**——`alias != null` 這個守衛太粗，把一個 **NOT NULL 違規**誤譯成「alias 重複」。

> 💡 沒有整合測試的話，你上線後看到「Alias 重複」會拚命查 alias 邏輯，但真凶是 short_code。**誤導訊息 + mock 盲點**疊在一起，幾乎無法用單元測試發現。

**設計權衡**

| | 好處 | 代價 |
|---|------|------|
| 讓整合測試跑真 create 流程 | 抓出被藏住的真 bug | 要先搭好容器/隔離基礎 |

**常見誤解**
- ❌ 誤解：錯誤訊息說什麼，bug 就在那裡
- ✅ 正解：錯誤訊息可能被上層 catch 誤標；要往下追 root cause（SQLState / 真正的例外鏈）

**一句話記憶法**
> "整合測試不只抓 bug，還會拆穿『騙人的錯誤訊息』。"

---

## 9. id 生成策略的取捨

---

**核心概念**
`short_code = Base62(id)`。`id` 從哪來，牽動「碼長度、DB round-trip、跨實例唯一性、可枚舉性」四個軸。修 NOT NULL 的根因，就是換一個「insert 前就知道 id」的策略。

**運作原理**
- **IDENTITY 的雞生蛋**：id 要 insert 後才生得出來，但 `short_code = Base62(id)` 又要在 insert 前備好 → 只能先存 null（就是那個 bug）。
- **B：DB sequence**（本專案選用）——先 `SELECT nextval('urls_id_seq')` 取號 → 算碼 → **一次** insert 帶齊。`nextval` 原子、race-free（跟 P2-09「唯一性交給 DB 這個共用權威」同一心法），代價只是「號碼可能跳號」（rollback 不回收）。

**實際應用**
```java
// UrlService：先取號、算碼、建一次、存一次（別忘了 .id(id)！）
long id = urlRepository.nextId();
Url url = Url.builder()
        .id(id)                              // ← 少了這行 → IdentifierGenerationException
        .shortCode(Base62Encoder.encode(id))
        .originalUrl(...).customAlias(alias).userId(userId)...
        .build();
Url result = urlRepository.save(url);        // adapter 內用 saveAndFlush
```
搭配：`UrlEntity` 移除 `@GeneratedValue`（改手動指定 id）、`SpringDataUrlRepository` 加 `@Query("SELECT nextval('urls_id_seq')") long nextId();`。

**設計權衡（四個候選方案）**

| 方案 | 碼長度 | DB round-trip | 唯一性 | 可枚舉 |
|------|--------|---------------|--------|--------|
| **Sequence + Base62（B）** | ✅ 1~7（最優下限） | 1 次 | ✅ 原子保證 | ❌ 連續可枚舉 |
| Snowflake(64bit) | ❌ ~11 固定 | ✅ 0（in-process） | ⚠️ 靠 worker id 分配 | ⚠️ 部分可推測 |
| UUID(128bit) | ❌ ~22 | ✅ 0 | ✅ | ✅ |
| Hash + 碰撞重試 | ❌ ~2 倍長（生日悖論） | ❌ 1~N 次 | ⚠️ 機率性 | ✅ |

- **資訊理論下限**：表示 N 個碼至少要 `log₆₂(N)` 字元。Sequential 命中下限；hash 為避碰撞要 ~N² 空間 → 約 2 倍長。
- 想要「不可枚舉」又不想付 hash 代價 → sequence + 一層**可逆雙射**（Feistel / 乘互質數取模）打散，短、唯一、零額外查詢。

**常見誤解**
- ❌ 誤解：Snowflake/UUID「比較高級」，換上去就對
- ✅ 正解：URL shortener 要「短」，去中心化 id 產生大數字 → 長碼；而 sequence 的 round-trip 在低頻的「建立」操作上根本不是瓶頸（10k/s NFR 是讀取）

**一句話記憶法**
> "URL shortener 要短碼，短碼要小 id，小 id 來自中心化的 sequence——去中心化買的是長碼。"

---

## 10. 主題關聯圖

```
                     ┌─────────────────────────────┐
                     │      IntegrationTestBase      │
                     │  @SpringBootTest              │
                     │  singleton 容器 + @ServiceConn │ ← §3 §6
                     │  @BeforeEach deleteAll()      │ ← §7 隔離
                     └───────────────┬───────────────┘
              ┌──────────────────────┼───────────────────────┐
              ▼                      ▼                        ▼
   MigrationIntegrationTest   AliasUniquenessIT         CreateUrlIT
   contextLoads()（§4）        repo-level（§5）          service-level（§5）
   Flyway 真的套用            逼 DB UNIQUE 出手         逼 pre-check + mapping
                                    │                        │
                                    │                        ▼
                                    │            💥 抓到真 bug（§8）
                                    │            short_code NOT NULL
                                    │            被誤標成「alias 重複」
                                    │                        │
                                    ▼                        ▼
                              真 PostgreSQL          修根因 → id 生成策略（§9）
                              （Testcontainers §2）   sequence nextId → 單次 save

   單元測試（mock，快） ──┐
                          ├─→ test pyramid（§1）：大量快單元 + 少量關鍵整合
   整合測試（真容器，慢）─┘

   P1-10 (單元測試) ←先備← P2-10 (整合測試) →後續→ P3-01 (ClickEvent @Async)
```

---

## 11. 建議的下一步

1. **收尾 P2-09 的延伸功課：** §8 揭露的「exception 誤標」——`catch` 的 `alias != null` 守衛擋不住 short_code 之類的其他約束。可考慮讓 catch 更精準（或縮小 try 範圍）。
2. **實作（下一個 P-task）：** P3-01 每次 redirect 用 `@Async` 記錄 `ClickEvent`——不阻塞熱路徑。
3. **閱讀：** [Testcontainers Singleton Pattern](https://java.testcontainers.org/test_framework_integration/manual_lifecycle_control/#singleton-containers)、[Spring Boot @ServiceConnection](https://docs.spring.io/spring-boot/reference/testing/testcontainers.html)。
4. **思考：** 你的整合測試現在共用一個 singleton DB + `deleteAll` 隔離。如果測試要**平行**跑，`deleteAll` 這種隔離還成立嗎？該怎麼改（提示：每測試獨立 schema / 交易 rollback / 唯一資料）？

---

*此筆記由 Backend Tutor（Socratic Teaching Session）生成。*
