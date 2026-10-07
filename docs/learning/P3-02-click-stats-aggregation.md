# 📚 學習筆記：點擊統計聚合——在哪裡算、以誰的時區切天、誰可以看

> **學習日期：** 2026-10-05 – 2026-10-07
> **涵蓋主題：** P3-02（`AnalyticsService` 聚合每個 URL 的點擊統計）、需求決定查詢形狀、DB 聚合 vs 撈回 Java、
> session 時區與「一天」的定義、`Clock` 注入、Spring Data projection、讀取一致性（REPEATABLE READ）、
> 熱路徑查詢不能共用、認證 vs 授權、預設拒絕、測試設計（確切值 stub、檢查順序、整合測試強制時區）、紅燈實驗
> **學習者程度：** Intermediate（`COUNT` / `GROUP BY` 會寫；時區、projection、交易隔離等級是新領域）
>
> **驗證環境：** Java 21 / Spring Boot 3.5.11 / Spring Framework 6.2.16 / Spring Data JPA 3.5.9 / Hibernate 6.6.42 /
> PgJDBC 42.7.10 / PostgreSQL 16 / JUnit Jupiter（Boot BOM）/ Mockito（Boot BOM）。框架行為讀自 Gradle cache 的 sources jar；
> PostgreSQL 行為在 scratch 容器（`postgres:16`）實測；Spring Data 型別轉換、`SET LOCAL`、strict stubs 在 scratch 專案副本實測
> （學習者工作目錄未動）；紅燈結果來自學習者實際執行。
>
> **成果：** commits `9187639`、`b5c09d8`、`2dc6b1a`、`d724082`（各自可編譯，已在臨時 worktree 驗證）；
> `./gradlew test` 62 個測試全綠（P3-01 結束時 48）、`spotlessCheck` 通過

---

## 目錄

1. [需求決定查詢：要統計什麼](#1-需求決定查詢要統計什麼)
2. [在哪裡聚合：資料在哪裡就在哪裡算](#2-在哪裡聚合資料在哪裡就在哪裡算)
3. [「一天」是誰的一天：session 時區](#3-一天是誰的一天session-時區)
4. [Java 端的時間：Clock 注入與 Instant 邊界](#4-java-端的時間clock-注入與-instant-邊界)
5. [Port 與 projection：查詢的模具留在 infrastructure](#5-port-與-projection查詢的模具留在-infrastructure)
6. [讀取一致性：兩條查詢、一張快照](#6-讀取一致性兩條查詢一張快照)
7. [熱路徑的查詢不能拿來共用](#7-熱路徑的查詢不能拿來共用)
8. [權限：認證、授權與預設拒絕](#8-權限認證授權與預設拒絕)
9. [測試設計：這次學到的幾個技巧](#9-測試設計這次學到的幾個技巧)
10. [實作與驗收](#10-實作與驗收)
11. [主題關聯圖](#11-主題關聯圖)
12. [建議的下一步](#12-建議的下一步)

---

## 1. 需求決定查詢：要統計什麼

---

**核心概念**

先問「看報表的人想知道什麼」，查詢的形狀才定得下來；而且**沒有收集的資料，讀取端再怎麼寫都聚合不出來**。

**運作原理**

- 學習者提出的三項需求與結果：

  | 需求 | 結果 |
  |---|---|
  | 總點擊數 | ✅ 做，全部歷史 |
  | 依時段分布（早上／中午／晚上） | 改成 **近 7 天每日點擊數**（同樣是對時間 `GROUP BY`，都會撞到時區）；時段分布留作延伸 |
  | 國家分布 | ❌ 不做：`ClickService.record` 寫死 `.country(null)`，`GROUP BY country` 只會得到一組 `NULL`。IP → 國家要 GeoIP（F8 範圍） |

- 有存 `ip_address`，理論上可以事後批次回填 `country`，但 IP 會被重新分配（事後查的不一定是當時的國家），而且長期保存原始 IP 是個資（GDPR）——做 F8 時要面對。
- **統計是 best-effort 的下限，而且有延遲**（P3-01 §7 的三個遺失出口：queue 滿被拒、重啟／crash、背景寫入失敗）。數字只會比真實少，剛點的那一下可能還在 queue 裡。

**實際應用**

```sql
-- 總點擊數（雙引號在 PostgreSQL 是識別字，"1" = 名叫 1 的欄位 → ERROR）
SELECT COUNT(*) FROM click_events WHERE url_id = 1;

-- 每日點擊數（少了 WHERE 就是「所有連結加總」；少了 ORDER BY，輸出順序沒有保證）
SELECT (clicked_at AT TIME ZONE 'UTC')::date AS click_date, COUNT(*)
FROM click_events
WHERE url_id = 1
GROUP BY click_date
ORDER BY click_date;
```

**設計權衡**

| 優點 | 缺點 |
|---|---|
| 範圍小、規則清楚（總數＋近 7 天） | 時段、國家、裝置分布都還沒有 |
| 不假裝有資料（country 不做） | 統計是下限＋延遲，API 文件要說明（P3-03） |

**常見誤解**

- ❌ 誤解：`"1"` 是字串。
- ✅ 正解：PostgreSQL 的**雙引號是識別字、單引號才是字串**；`BIGINT` 欄位直接寫數字，程式裡用綁定參數。

**一句話記憶法**

> 讀取端只能聚合寫入端收集過的東西；統計是下限，不是帳本。

---

## 2. 在哪裡聚合：資料在哪裡就在哪裡算

---

**核心概念**

**聚合交給 DB**（只搬答案），**補零放 Java**（好測、規則集中）。判斷標準不是「讓誰少做事」，而是**少搬資料**。

**運作原理**

- `findAllByUrlId(id).size()` vs `COUNT(*)`，熱門連結 500 萬筆：

  | | 撈回 Java | `COUNT(*)` |
  |---|---|---|
  | 網路傳輸 | 500 萬列 | 1 個數字 |
  | JVM | PgJDBC 預設把**整個結果集**收進記憶體（fetch size 0），Hibernate 再建 500 萬個 entity＋dirty-check 快照 → ≈ 5 GB | 1 個 `Long` |
  | 後果 | GC 瘋狂運轉 → **同一個 JVM 上的 redirect 一起變慢** | — |

- **`COUNT(*)` 不是 O(1)**：PostgreSQL 的 MVCC 讓它不能只記一個總數，仍要走過 `idx_click_events_url_id` 的所有 entry。B 省的是搬運與建物件。真的太慢時才預先聚合（計數器／rollup 表）。
- **補零**：`GROUP BY` 只回傳有資料的日子。補零前後資料量幾乎不變（2 筆 → 7 筆），所以放哪邊看「簡單、好測」：Java 版用 `Clock.fixed` 就能單元測試；7 天的範圍本來就由 service 算，放 SQL（`generate_series` + `LEFT JOIN`）規則會分散兩處。有其他系統直接查這段 SQL（BI）時才值得放 SQL。

**實際應用**

```java
// 📍 application/service/AnalyticsService.java
// 🎯 補零：datesUntil 的終點不包含 → today.plusDays(1)
List<DailyClicks> daily = firstDay.datesUntil(today.plusDays(1))
        .map(date -> new DailyClicks(date, counts.getOrDefault(date, 0L)))
        .toList();
```

**設計權衡**

| 優點 | 缺點 |
|---|---|
| 聚合在 DB：不搬原料、不拖垮熱路徑 | `COUNT(*)` 仍是掃描，量極大時要預先聚合 |
| 補零在 Java：純邏輯、單元測試即可 | 有外部系統直接讀 SQL 時，它們要自己補零 |

**常見誤解**

- ❌ 誤解：補零放 Java 是為了「盡量不佔 DB 資源」。
- ✅ 正解：那跟「聚合交給 DB」矛盾。原則是**少搬資料**；補零不改變資料量，所以看哪邊簡單好測。

**一句話記憶法**

> 資料在哪裡，就在哪裡算；只把答案搬出來，不要搬原料。

---

## 3. 「一天」是誰的一天：session 時區

---

**核心概念**

`TIMESTAMPTZ` 存的是絕對時間點；**把時間點切成「哪一天」需要一個時區**。SQL 沒寫時區時，PostgreSQL 用的是**連線 session 的時區**，而那是 **client 決定的**。

**運作原理**

- 決定權在連進來的一方：dev DB server 預設 `Etc/UTC`（`SHOW timezone` 實查），但 **PgJDBC 連線時會把 client JVM 的預設時區送過去**當 session TimeZone
  （postgresql 42.7.10 `ConnectionFactoryImpl.java:410, 463-464`：`TimeZone.getDefault().getID()`）。
- 同一筆資料（台北 10/5 07:30 = UTC 10/4 23:30）在各環境：

  | 誰連進來 | session 時區 | `::date` 結果 |
  |---|---|---|
  | IntelliJ console、`bootRun`（WSL `/etc/localtime` = Asia/Taipei） | Asia/Taipei | 10/5 |
  | CI（GitHub Actions `ubuntu-latest`）、多數雲端 VM | UTC | 10/4 |

- `date_trunc('day', ts)` 回傳 `timestamptz`、`ts::date` 回傳 `date`，**兩者都依 session 時區**（PG 16 實測）。
- **「儲存」和「切天」是兩件事**：儲存已經是統一標準（內部 UTC）；要決定的是切法。
- 三個選項（學習者選 **A**）：

  | | 「一天」的定義 | 代價 |
  |---|---|---|
  | **A UTC** | 固定 UTC | 台北的一天是 08:00–08:00；聚合成 UTC 日之後前端**無法**再換算回當地日 |
  | B 業務時區 | 固定 `Asia/Taipei`（設定檔，要寫 zone ID 不寫 offset） | 改設定 = 改寫所有歷史圖表的數字；其他時區的人更不直觀 |
  | C 請求帶 `?tz=` | 看報表的人自己決定 | 輸入驗證；cache key 要含 tz；**無法預先聚合**（`+05:30`、`+05:45` 連按小時都不行）；正負號陷阱（下） |

- **C 的正負號陷阱**（PG 16 實測）：`AT TIME ZONE '+08:00'` 被當成 **POSIX 格式，正負號相反** → 等於 UTC−8；Java `ZoneId.of("+08:00")` 卻是 UTC+8。驗證會過、SQL 照跑、結果差 16 小時。
- **A → C 的升級路徑不破壞相容**：加一個選填的 `?tz=`、預設 `UTC`（P3-01：加有安全預設值的欄位不是 breaking change）。

**實際應用**

```sql
-- 📍 infrastructure/persistence/SpringDataClickEventRepository.java（native query）
-- ⚠️ 選了 A 仍要明寫 UTC：不能因為 server 是 UTC 就省略，client 會把 session 改成 Asia/Taipei
SELECT (ce.clicked_at AT TIME ZONE 'UTC')::date AS "clickDate", COUNT(*) AS "clickCount"
FROM click_events AS ce
WHERE ce.url_id = :urlId AND ce.clicked_at >= :from
GROUP BY "clickDate"
ORDER BY "clickDate"
```

**設計權衡**

| 優點（A） | 缺點（A） |
|---|---|
| 規則透明、結果固定、可預先聚合 | 對誰都「不太對」；當地日無法事後換算 |
| 升級成 C 不破壞相容 | API 文件必須寫明「以 UTC 切天」 |

**常見誤解**

- ❌ 誤解：「抓系統的時區」＝ DB server 的時區。
- ✅ 正解：是 **session** 的時區，由 **client**（PgJDBC → JVM 預設時區）在連線時決定。
- ❌ 誤解：選 A 是「用同一個標準記錄時區」。
- ✅ 正解：記錄早就統一了；A 決定的是**切天的方式**。

**一句話記憶法**

> 沒寫時區的日期運算，答案取決於誰來問。

---

## 4. Java 端的時間：Clock 注入與 Instant 邊界

---

**核心概念**

「近 7 天」的邊界由 service 用**注入的 `Clock`** 算出來，並以 **`Instant`**（明確的時間點）交給 port；任何 `now()` 都要明寫時區。

**運作原理**

- 三種寫法（JVM = Asia/Taipei，台北 10/5 07:30，正確答案 `2026-09-28T00:00Z`）：

  | 寫法 | 結果 | 問題 |
  |---|---|---|
  | `LocalDate.now().minusDays(6).atStartOfDay()` | `2026-09-29T00:00`（**沒有時區，不是時間點**） | JVM 時區；綁進 SQL 時用 session 時區解讀 → 09-28T16:00Z |
  | `LocalDate.now(UTC).minusDays(6).atStartOfDay(UTC)` | `2026-09-28T00:00Z` ✅ | — |
  | `ZonedDateTime.now().minusDays(6).truncatedTo(DAYS)` | `09-29T00:00+08:00` = 09-28T16:00Z | JVM 時區 |

  **這個 bug 一天只出現 8 小時**（台北 00:00–08:00）。學習者白天實測三個印出來都是 9/29 —— 白天寫測試、白天跑 CI 都綠。
- **`Clock` 注入**：`ClockConfig` 宣告 `Clock.systemUTC()` bean；`java.time.Clock` 是 JDK 類別，application 層依賴它不違反六角架構。只留一個 constructor（P3-01 多加 constructor → `No default constructor found`）。
- **規則寫在 service，不藏在 clock 設定裡**：用 `LocalDate.ofInstant(clock.instant(), ZoneOffset.UTC)`，不用 `LocalDate.now(clock)`（後者時區取自 clock）。
- **`LocalDate` 當 SQL 參數的 bug**（scratch 實測）：`clicked_at >= :from` 比較 `timestamptz` 與 `date`，PostgreSQL 把 `date` 轉成 **session 時區的午夜** → 本機邊界變 09-27T16:00Z、多出一列 9/27；CI 正常。改傳 `Instant`。
- 範圍差一：`minusDays(7)` + 今天 = 8 天；含今天的 7 天是 `minusDays(6)`。
- 「近 7 天」是業務規則 → 放 service；adapter 只轉接（原本寫在 adapter 的 `LocalDate.now().minusDays(7)` 一行就有三個問題：JVM 時區、8 天、放錯層）。

**實際應用**

```java
// 📍 application/service/AnalyticsService.java
LocalDate today = LocalDate.ofInstant(clock.instant(), ZoneOffset.UTC);  // 只取時間點，時區由 service 明寫
LocalDate firstDay = today.minusDays(WINDOW_DAYS - 1);                   // 含今天共 7 天
Instant from = firstDay.atStartOfDay(ZoneOffset.UTC).toInstant();        // 交給 port 的是時間點
```

**設計權衡**

| 優點 | 缺點 |
|---|---|
| 測試可固定「台北 07:30」這種陷阱時刻 | 多一個 bean、多一個 constructor 參數 |
| 規則集中在 service | 專案其他 `ZonedDateTime.now()`（`UrlService`、`RedirectController`）尚未改用 Clock |

**常見誤解**

- ❌ 誤解：三個寫法印出來都是 9/29，所以都對。
- ✅ 正解：印出的**日期**相同，但結尾（無時區／`Z`／`+08:00`）代表不同的時間點；而且日期差異只在 00:00–08:00 出現。

**一句話記憶法**

> 不帶時區的 `now()` 是一顆定時炸彈，而且只在半夜爆。

---

## 5. Port 與 projection：查詢的模具留在 infrastructure

---

**核心概念**

Projection 是「只取需要的欄位、用你定義的形狀接住結果」；它屬於做查詢的那一層。**Port 只用 domain／JDK 型別**（`long`、`Map<LocalDate, Long>`）。

**運作原理**

- Spring Data 的兩種 projection：interface-based（執行期 proxy，**依 alias 名稱**對到 getter；JPQL、native 都可）、class-based DTO（JPQL constructor expression；Spring Data JPA 3.5.9 會自動改寫 JPQL，`DtoProjectionTransformerDelegate`）。本專案的每日查詢要用 `AT TIME ZONE`、`::date` → native → interface projection。
- **alias 大小寫會讓值悄悄變 `null`**（讀 source 追出來）：沒加引號的 alias 被 PostgreSQL 轉小寫 → native interface projection 用 `Tuple` 接結果（`NativeJpaQuery.java:98-99`）→ Hibernate `TupleMetadata` 用普通 `HashMap` 查、區分大小寫（`:48-56`）→ `TupleImpl.get` 找不到拋 `IllegalArgumentException`（`:64-70`）→ Spring Data `TupleBackedMap.get` **吞掉例外回 `null`**。解法：加引號 `AS "clickDate"`，或用單一小寫字。
- 型別：`(... )::date` 原始型別是 **`java.sql.Date`**；projection getter 直接宣告 **`LocalDate`** 時 Spring Data 會轉換，Asia/Taipei 與 UTC 的 JVM 下日期都正確（scratch 實測）。
- `::date` 不會被誤認成參數：Spring Data（`QueryUtils.java:103` `COLON_NO_DOUBLE_COLON`）與 Hibernate（`ParameterParser.java:160-169`）都把 `::` 當轉型。
- **衍生查詢的參數必須都出現在方法名**：`long countByUrlId(Long urlId, Instant from)` → 啟動失敗
  `At least 2 parameter(s) provided but only 1 parameter(s) present in query`，整個 ApplicationContext 起不來（scratch 實測）。要時間條件得寫 `countByUrlIdAndClickedAtGreaterThanEqual`。
- 總數用衍生查詢 `long countByUrlId(Long urlId)` 即可，不用 `@Query`；回傳 `long` 不用 `Long`（count 不可能是 null）。
- Projection interface 一個 Spring import 都沒有 → 放進 domain 時 ArchUnit 抓不到；但它的正確性依賴 Spring Data 與 SQL alias —— **耦合在語意上，import 看不出來**。

**實際應用**

```java
// 📍 infrastructure/persistence/DailyClickCountRow.java —— 只活在 infrastructure
public interface DailyClickCountRow {
    LocalDate getClickDate();   // ↔ AS "clickDate"（加引號才保留大小寫）
    long getClickCount();       // ↔ AS "clickCount"
}

// 📍 domain/port/ClickEventRepository.java —— 對外只有 domain／JDK 型別
long countByUrlId(Long urlId);
Map<LocalDate, Long> countByUrlIdGroupByDate(Long urlId, Instant from);
```

**設計權衡**

| 優點 | 缺點 |
|---|---|
| 只搬需要的欄位，不建 entity | 正確性依賴 alias ＋ proxy 機制，錯了常常只回 `null` |
| port 不被 Spring Data 綁住 | adapter 要多一段轉換（rows → `Map`） |

**常見誤解**

- ❌ 誤解：查詢寫在哪個 Spring Data repository 都一樣（native query 不檢查 entity）。
- ✅ 正解：`click_events` 的查詢放 `SpringDataUrlRepository`，click adapter 就得依賴 URL 的 repository —— 歸屬錯了。

**一句話記憶法**

> Projection 是給查詢用的模具，屬於做查詢的那一層，不能拿去當業務的語言。

---

## 6. 讀取一致性：兩條查詢、一張快照

---

**核心概念**

總數和每日統計是兩條 SQL；背景執行緒隨時在寫入點擊。用 **`REPEATABLE READ`** 讓兩條 SQL 看同一張快照，**回應裡的數字才不會自相矛盾**。

**運作原理**

- PostgreSQL 預設 READ COMMITTED：每條 SQL 各看執行當下已 commit 的資料。兩條 SQL 之間多寫進一筆 → 「總數 10、近 7 天加總 11」—— **全部歷史比其中 7 天還少**。
- 兩種「不精準」性質不同：**延遲／少算**（重新整理就有了，可接受）vs **自相矛盾**（使用者不再信任整個統計功能，不可接受）。
- REPEATABLE READ：交易內第一條 SQL 拍快照，之後都看同一張。
- 只寫 `readOnly = true` 不夠：隔離等級仍是 READ COMMITTED；`readOnly` 只讓 Hibernate 不 flush、不留 dirty-check 快照。
- 代價：唯讀交易在 PostgreSQL REPEATABLE READ 下不會遇到序列化失敗（那只發生在並行更新同一筆資料時），只多持有快照幾毫秒。

**實際應用**

```java
// 📍 application/service/AnalyticsService.java（方法上方有 8 行註解說明用意）
@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
public UrlStatsResponse getUrlStats(String code, String requesterEmail) { ... }
```

**設計權衡**

| 優點 | 缺點 |
|---|---|
| 一行 annotation 消除矛盾 | 交易期間持有快照（毫秒級） |
| 兩個數字一起「慢一點點」，延遲本來就可接受 | 隔離等級的語意因 DB 而異，換 DB 要重新確認 |

**常見誤解**

- ❌ 誤解：「使用者可能看到舊資料，統計不用特別精準」所以不用處理。
- ✅ 正解：舊資料可以；**同一個回應裡數字互相矛盾**不行。

**一句話記憶法**

> 統計可以不準，但不能自相矛盾。

---

## 7. 熱路徑的查詢不能拿來共用

---

**核心概念**

`UrlService.findByShortCode` 是為 redirect 熱路徑**裁剪過**的查詢；stats 要另一條讀取路徑：`findByCodeIncludingExpired`（直接查 DB、不擋過期），而且「先查 short_code 再查 alias」的規則**只寫一次**。

**運作原理**

- 用 `findByShortCode` 查 stats 的問題：
  1. cache 命中時回傳的 `Url` 只有 `id`、`originalUrl`（`RedisCacheService.get:70-73`）→ **`userId` 是 null** → 擁有權判斷取決於「最近有沒有人點過這條連結」，同一個請求時好時壞。
  2. 過期連結丟 `UrlExpiredException` → 410。但**過期是 redirect 的規則，不是統計的規則**：活動結束後正是擁有者最需要看成效的時候。
- 兩條讀取路徑的需求：

  | | redirect | stats |
  |---|---|---|
  | 欄位 | id、originalUrl | id、**userId** |
  | 頻率 | 每秒上萬 | 偶爾 |
  | 過期 | 擋（410） | 照樣看 |
  | cache | 必須 | 不需要 |

- `findAndCache` 改成呼叫新方法 → 規則只有一份；`UrlServiceTest` 既有測試全部照過 = 重構沒改行為。
- 沒選 `UrlRepository` 的 `default` 方法：Mockito mock interface 時 **`default` 方法也被 mock 掉**（不執行真正的實作），既有的 stub 會失效。
- 拜 P3-01「查詢不帶副作用」之賜，查 stats 不會被算成一次點擊。

**實際應用**

```java
// 📍 application/service/UrlService.java
public Optional<Url> findByCodeIncludingExpired(String code) {   // 不走 cache、不檢查過期
    return urlRepository.findByShortCode(code).or(() -> urlRepository.findByCustomAlias(code));
}

private Optional<Url> findAndCache(String code) {
    Optional<Url> storedUrlOptional = findByCodeIncludingExpired(code);   // 規則只有一份
    ...
}
```

**設計權衡**

| 優點 | 缺點 |
|---|---|
| stats 拿到完整 `Url`、過期也看得到 | `UrlService` 有兩個很像的方法，名字要寫清楚差別（否則有人拿去做 redirect → 繞過 cache 打 DB） |
| 查詢規則單一來源 | `AnalyticsService` 依賴 `UrlService`（service → service） |

**常見誤解**

- ❌ 誤解：cache 命中時「會把 urlId 和 originalUrl 寫入快取」（把 miss 的寫入跟 hit 的讀出混在一起）。
- ✅ 正解：問題在**命中時讀出來的物件只有兩個欄位**。

**一句話記憶法**

> 熱路徑的查詢是為速度裁剪過的；拿它做別的事，你會拿到被裁掉的那一半。

---

## 8. 權限：認證、授權與預設拒絕

---

**核心概念**

**認證**（你是誰）留在 filter／controller；**以資源擁有權判斷的授權**（這是不是你的）放 service。權限的預設值永遠是**拒絕**。

**運作原理**

- 放 service 的理由：要查 DB 才知道 `url.userId`（業務規則）；每個入口都繞不過（預設安全）；專案既有模式（`UrlController` 只取 `principal.getName()`，`UrlService` 決定 `userId`）。`SecurityConfig` 的 `/api/urls/**` authenticated 只是粗粒度。
- **403 在這個系統可以接受**：「回 404 防列舉」的前提是存在與否本身是秘密；但公開的 `GET /{code}` 已經告訴任何人 code 存不存在（302／404／410）。若哪天做 B-06（不可列舉）＋私人連結，要重新考慮。
- **預設拒絕（fail closed）**：只有「確定是你的」才放行。`urls.user_id` 是 `ON DELETE SET NULL` → 若「null = 大家都能看」，**刪帳號會讓他所有連結的統計公開**。
- 比較式三種寫法：

  | 寫法 | `url.userId = null` 時 |
  |---|---|
  | `url.getUserId().equals(requesterId)` | NPE → 500 |
  | `Objects.equals(url.getUserId(), requesterId)` | requester 也 null 時 `null == null` → **放行** ❌ |
  | `requesterId != null && requesterId.equals(url.getUserId())` | 拒絕 ✅ |

- **縱深防禦**：(null, null) 要成真，需要兩個看似無害的改動同時發生 —— `isOwnedBy` 改成 `Objects.equals`、service ② 改成照抄 `generateShortUrl` 的 `.map(User::getId).orElse(null)`。每一層都要自己正確。
- ② ③ 用**同一個例外、同一句訊息**，對方分不出「帳號不存在」與「不是你的」；訊息不帶細節。
- 自訂 `UrlAccessDeniedException`（domain）→ `GlobalExceptionHandler` 對應 403。不用 Spring Security 的 `AccessDeniedException`：catch-all 會先接走壓成 500，domain 也不該依賴 Spring Security；**也不要取同名**（IDE 自動 import 選錯 → 500，編譯照過）。
- OWASP Top 10（2021）A01 Broken Access Control：漏洞幾乎都是「該拒絕的沒拒絕」→ **拒絕的測試比放行的測試重要**。

**實際應用**

```java
// 📍 domain/model/Url.java —— 擁有權規則只寫一次
public boolean isOwnedBy(Long userId) {
    return userId != null && userId.equals(this.userId);   // 任一邊 null → false
}

// 📍 application/service/AnalyticsService.java
Url url = urlService.findByCodeIncludingExpired(code)
        .orElseThrow(() -> new UrlNotFoundException("Short code not found: " + code));            // 404
User requester = userRepository.findByEmail(requesterEmail)
        .orElseThrow(() -> new UrlAccessDeniedException("You do not have permission to view stats for this URL")); // 403
if (!url.isOwnedBy(requester.getId())) {
    throw new UrlAccessDeniedException("You do not have permission to view stats for this URL");                // 403
}
// …之後才查統計
```

**設計權衡**

| 優點 | 缺點 |
|---|---|
| 規則在 service ＋ domain，每個入口都受保護 | 每次多一次 user 查詢 |
| 403 對合法使用者比 404 清楚 | code 存在與否的秘密性改變時要重新評估 |

**常見誤解**

- ❌ 誤解：擁有權檢查放 controller，因為「身份驗證相關資訊應該在 controller 處理」。
- ✅ 正解：controller 只做**認證**（取出 email）；「這是不是你的」是**授權**，要查資料，放 service。
- ❌ 誤解：沒有擁有者的連結「大家都可以看」。
- ✅ 正解：預設拒絕 —— 沒人能證明它是自己的，所以誰都不能看。

**一句話記憶法**

> 認證問「你是誰」，留在門口；授權問「這是不是你的」，放在業務層。權限檢查的每一層都假設別人會出錯。

---

## 9. 測試設計：這次學到的幾個技巧

---

**核心概念**

測試守的是**行為**；每個測試要清楚自己守哪一步，並且**親眼看過它紅**。

**運作原理**

- **stub 用確切值，stub 本身就是驗證**：`when(repo.countByUrlIdGroupByDate(URL_ID, expectedFrom))`。`from` 算錯 → stub 對不上 → Mockito 對未 stub 的 `Map` 回空 → 補成 7 個 0 → 非零的斷言紅。所以 stub 值必須**非零**、而且只給部分日子（否則補零邏輯沒被測到）。不需要 captor。
- **故意讓值不同**：`URL_ID`（1）≠ `OWNER_ID`（10）；總數 42 ≠ 每日加總 8；`shortCode` ≠ `alias`。值相同時分不出 bug。
- **`Clock.fixed` 帶 Asia/Taipei 時區**：service 若誤寫 `LocalDate.now(clock)` 就會紅。
- **`verifyNoInteractions(clickEventRepository)` 守檢查順序**：只斷言例外抓不到「權限檢查搬到查詢之後」。
- **不斷言錯誤訊息文字**（over-specified）；`extracting` + `tuple` 因為 DTO 沒有 `equals`。
- **紅燈實驗先預測再對照**：學習者發現「搬 ③ 到查詢之後」時 #4 **沒有紅** —— 導師的預測錯了：#4 的拒絕發生在 ②，不受影響。預測失敗正好畫出「每個測試守哪一步」的地圖。另一個實驗：② 改成 `.orElse(null)` 而 `isOwnedBy` 正確時 #4 **照樣綠** —— 行為沒變，測試就不該紅（測行為不測寫法）。
- **domain 規則在 domain 測**：`UrlTest` 用 `@ParameterizedTest` + `@CsvSource(textBlock)` 列出五種 null 組合；textBlock 裡 `#` 開頭是註解、空白欄位 = `null`（只對包裝型別）。改成 `Objects.equals` 時**只有 (null, null) 紅**。
- **SQL 要打真的 PostgreSQL，而且要強制 session 時區**：`ClickEventRepositoryIntegrationTest` 第一行 `SET LOCAL TIME ZONE 'Asia/Taipei'`。scratch 實測（JVM = UTC，模擬 CI）：

  | SQL | session | 結果 |
  |---|---|---|
  | 正確 | 強制 Asia/Taipei | ✅ `{10/4=2, 10/5=1}` |
  | 拿掉 `AT TIME ZONE 'UTC'` | 強制 Asia/Taipei | 🔴 `{10/4=1, 10/5=2}` 抓到 |
  | 拿掉 `AT TIME ZONE 'UTC'` | 不設（UTC） | 🟢 **綠 —— bug 被藏起來** |

  不強制的話，測試在本機紅、在 CI（合併的必要檢查）永遠綠。`SET LOCAL` 而非 `SET`：`SET` 在 rollback 後仍留在 pooled 連線上，污染下一個測試。`SET LOCAL` 在交易外只發 WARNING、**不生效** → 測試 class 的 `@Transactional` 不能少。
- 邊界資料要落在**兩種解讀會分歧**的區間：`9/27 20:00Z`（台北 9/28 04:00）只有在 [9/27 16:00Z, 9/28 00:00Z) 才分得出 UTC 午夜與台北午夜。
- **Mockito strict stubs**：stub 了 service 不會問的參數（查 `"my-blog"` 卻 stub `findByShortCode("b")`）只因預設值剛好是 empty 而綠 —— 學習者第二次犯。`@ExtendWith(MockitoExtension.class)` 的預設 STRICT_STUBS 會立刻 `PotentialStubbingProblem`（scratch 實測）。已記入 PROJECT-NOTES 待辦。

**實際應用**

```java
// 📍 service/AnalyticsServiceTest.java —— 拒絕測試的骨架
when(urlService.findByCodeIncludingExpired(CODE)).thenReturn(Optional.of(urlOwnedBy(OTHER_ID)));
when(userRepository.findByEmail(OWNER_EMAIL)).thenReturn(Optional.of(owner()));

assertThatThrownBy(() -> analyticsService.getUrlStats(CODE, OWNER_EMAIL))
        .isInstanceOf(UrlAccessDeniedException.class);
verifyNoInteractions(clickEventRepository);   // ⚠️ 靈魂：被拒絕的請求不消耗任何查詢
```

**設計權衡**

| 優點 | 缺點 |
|---|---|
| 三層分工：domain（null 組合）／service（流程、mock）／整合（SQL） | 整合測試多一個 Spring context 啟動 |
| 每個測試都紅過，知道自己守什麼 | 註解很長 —— 但它們記錄的是「為什麼」，程式碼看不出來 |

**常見誤解**

- ❌ 誤解：測試只驗 `from`（captor）就夠了。
- ✅ 正解：回傳值、補零、總數都要斷言；用確切值 stub 可以一次涵蓋。
- ❌ 誤解：整合測試在本機紅過，就代表它守得住。
- ✅ 正解：要在**CI 的環境**也能紅；結果不能取決於跑在哪台機器。

**一句話記憶法**

> stub 寫的是 service 會問的問題；沒紅過的測試不算數；在 CI 紅不起來的測試等於不存在。

---

## 10. 實作與驗收

| commit | 內容 |
|---|---|
| `9187639` feat(click) | port 加 `countByUrlId`／`countByUrlIdGroupByDate`、native query ＋ `DailyClickCountRow`、adapter、`ClickEventRepositoryIntegrationTest` |
| `b5c09d8` refactor(url) | `UrlService.findByCodeIncludingExpired`、`findAndCache` 改呼叫它、`UrlServiceTest` 兩個新測試 |
| `2dc6b1a` feat(url) | `Url.isOwnedBy`、`UrlTest` |
| `d724082` feat(analytics) | `AnalyticsService`、`UrlStatsResponse`、`ClockConfig`、`UrlAccessDeniedException` ＋ handler（403）、`AnalyticsServiceTest`（6 個） |

- 62 個測試全綠、`spotlessCheck` 通過；四個 commit 在臨時 worktree 各自編譯通過。
- 紅燈實驗（學習者執行）：`LocalDate.now(clock)`、`datesUntil(today)`、刪 ③、搬 ③（#4 未紅，見 §9）、加過期檢查（只有 #6 紅）、`Objects.equals`（只有 (null, null) 紅）、② 改例外與 ②③ 一起搬（#4 紅）、SQL 拿掉 `AT TIME ZONE`、參數改回 `LocalDate`。
- 尚未有呼叫端：`getUrlStats` 的 controller 是 P3-03。

**課中答錯並已修正的點（quiz-me 素材）**

- 暖身：best-effort 三個遺失出口答「忘記了」（P3-01 §7 已補表）；Q1 把「誰呼叫 record」答成「獨立成 service」。
- SQL：`url_id = "1"`（雙引號是識別字）；每日查詢少 `WHERE`、少 `ORDER BY`。
- 時區：「抓系統的時區」；選 A 的理由把「儲存」與「切天」混為一談、漏答代價；`minusDays(7)` = 8 天；adapter 裡 `LocalDate.now()`。
- 補零放 Java 的理由答「不佔 DB 資源」（與主題 2 矛盾）。
- 實作：查詢放進 `SpringDataUrlRepository`；`from` 加到總數方法上（衍生查詢啟動失敗）；`from` 參數用 `LocalDate`；`ClockConfig` 少 `@Configuration`、`AnalyticsService` 少 `@Service`。
- 測試：Mockito matcher 混用（**P3-01 重複**）；只驗 `from` 不驗回傳、stub 給滿 7 天；`shortCode`／alias 同值；註解寫「未過期」實為過期；**stub 了錯的參數 `"b"`（P3-01 重複）**；`Optional.ofNullable` 用在不可能 null 的值（**P3-01 重複**）；#6 名稱與內容相反；整合測試的 10/1 資料在範圍內、缺邊界資料。
- 權限：檢查放 controller（認證／授權混淆）；沒有擁有者「大家都可以看」（fail open）；② 用 `UserNotFoundException` → 404 ＋ 抄錯的 `"INVALID_CREDENTIALS"`；③ 訊息抄成 "not found"；例外與 Spring Security 同名。
- import 選錯：`jakarta.transaction.Transactional`（Awaitility shaded、Tomcat handler 之後**第三次**）。
- git：多次 `AM`（index 裡是舊版本，`ClockConfig` 的 index 一度是 `public class Clock {}`）。
- 收尾驗收：REPEATABLE READ 只答機制未答後果；「時區三陷阱」那段跳過（導師以複習卡補上，見 §3、§4）→ **建議列入 weak-spots**。

**亮點**

- 自己寫 `TimezoneTest` 實際跑三種寫法，而不是用猜的。
- 主動要求「先做測試確認 `getClickDate` 的型別」再寫 mapping。
- 紅燈實驗全部實際執行，並**發現導師的預測錯誤**（搬 ③ 時 #4 不紅）。
- 選 403 並在討論後理解它在本系統成立的前提；決定加 REPEATABLE READ。

**導師更正**

- 「搬 ③ 到查詢之後 → #2、#3、#4 紅」的預測錯誤：#4 守的是 ②，正確結果是只有 #2、#3 紅。
- 403／404 的提示一度偏向 404；在本系統 code 的存在本來就公開，403 是合理選擇。

---

## 11. 主題關聯圖

```
               P3-01 點擊寫入（@Async、best-effort → 統計是下限＋延遲）
                                      │
                                      ▼
   需求（§1）：總數＋近 7 天 ──► 聚合在 DB、補零在 Java（§2）
                                      │
          ┌───────────────────────────┼─────────────────────────────┐
          ▼                           ▼                             ▼
   「一天」= UTC（§3）          port 只出 JDK 型別（§5）        一致性（§6）
   AT TIME ZONE 'UTC'           projection 留 infra            REPEATABLE READ
   Clock＋Instant 邊界（§4）    alias 加引號                   總數 ≥ 每日加總
          │                           │                             │
          └───────────────┬───────────┴─────────────────────────────┘
                          ▼
           AnalyticsService.getUrlStats(code, email)
           ① findByCodeIncludingExpired（§7：不走 cache、不擋過期）
           ② 請求者 orElseThrow ─┐
           ③ url.isOwnedBy ──────┴─ 預設拒絕、同一個 403（§8）
           ④ 統計查詢 → 補零 → UrlStatsResponse
                          │
                          ▼
       測試三層（§9）：UrlTest（null 組合）／AnalyticsServiceTest（流程）／
                      ClickEventRepositoryIntegrationTest（真 SQL、SET LOCAL）
                          │
     ┌────────────────────┼───────────────────┬────────────────────────┐
     ▼                    ▼                   ▼                        ▼
 P3-03 stats API     P4-03 錯誤格式       B-06 不可列舉 code      P4 dashboard／P4-04
 （principal →       （403 handler 併入    （存在變秘密時          （重用 isOwnedBy）
  getUrlStats；       RFC 7807）            重新評估 403/404）
  回應寫明 UTC、
  統計是下限）
```

---

## 12. 建議的下一步

### 1. 收尾

1. 在 `docs/url-shortener-analysis.md` 勾選 **P3-02**（由你自己勾）。
2. 文件 commit：本筆記＋P3-01 筆記 §7 補表＋`PROJECT-NOTES.md`＋`CLAUDE.md`（新增 P3-02 決策一行），例如
   `docs(learning): add P3-02 note, record click stats decisions`。
3. push `dev`；`dev → main` 的 PR 照慣例用 **merge commit**。

### 2. 實作（下一個 P-task）

**P3-03** — `AnalyticsController`：`GET /api/urls/{code}/stats`。開工前想好：
- controller 只做認證：`principal.getName()` 交給 `getUrlStats(code, email)`
- 回應建模：欄位命名、要不要附 `"timezone": "UTC"`、要不要說明「統計是下限、有延遲」
- `UrlAccessDeniedException` → 403、`UrlNotFoundException` → 404 已由 handler 處理；controller 層測試要驗這兩個狀態碼
- `SecurityConfig` 的 `/api/urls/**` 已 authenticated（P2.5-01），確認 stats 路徑真的落在保護範圍內

### 3. 待決定（未登記為任務）

| 項目 | 說明 |
|---|---|
| 單元測試改用 `MockitoExtension` | strict stubs 自動抓「stub 錯參數」（已記入 PROJECT-NOTES） |
| `findByShortCode` → `resolveForRedirect` ＋ `RedirectTarget` | 名字看不出「cache 命中時物件不完整、會擋過期」；先依用途改名，再用專用 record 讓誤用編譯不過（已記入 PROJECT-NOTES） |
| 其他 `now()` 改用 `Clock` | `UrlService`（`createdAt`）、`RedirectController`（`clickedAt`）、`Url.isExpired()` 仍用系統時鐘 |
| `generateShortUrl` 的 `orElse(null)` | 已認證卻找不到使用者時建立無擁有者的連結 —— 這些連結的統計將永遠沒人能看 |
| 時段分布、`?tz=` | 延伸需求；`?tz=` 只收 region ID（offset 正負號陷阱） |

### 4. 閱讀

- PostgreSQL Docs：*Date/Time Types → Time Zones*（session `TimeZone`、POSIX 格式的正負號）、*AT TIME ZONE*、*Transaction Isolation*
- Spring Data JPA Reference：*Projections*（interface-based、DTO、native query 限制）
- OWASP Top 10 2021：*A01 Broken Access Control*
- Mockito Javadoc：`Strictness`、`MockitoExtension`

### 5. 思考

> 統計量變大後，標準做法是每天把前一天的點擊預先聚合進 `url_daily_stats` 表。
> 那張表要用哪個時區切天？選了 A（UTC）讓這件事變簡單了多少？如果當初選 C（請求帶 `?tz=`），這條路還走得通嗎？
> 預先聚合之後，「今天」那一格要從哪裡來 —— rollup 表還是原始事件？兩者之間的一致性要怎麼保證？

---

*此筆記由 Backend Tutor（Socratic Teaching Session）生成。*
