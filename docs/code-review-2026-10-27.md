# 🔍 Code Review 報告 — Phase 3.5 Hardening Sprint 完成後審查

> **日期：** 2026-10-27
> **Reviewer：** Claude（Opus 5.5）— `phase-review` skill
> **範圍：** 自 2026-10-16 review（`575c217`）以來的 21 個 commit，其中 13 個動到程式碼——Phase 3.5 八個修復（P3.5-01～P3.5-08）；
> `backend/src` 的變更與其周邊（`SecurityConfig`、`GlobalExceptionHandler`、DTO）、設定檔、DB migration（V3、V4）、測試、CI、`.env.example`、repo 衛生
> **對應任務：** `docs/url-shortener-analysis.md` → **Phase 3.6 Follow-ups**（P3.6-01 ~ P3.6-03）

---

## 這份報告怎麼用

- **學習者：** 每個 finding 就是一個 session 大小的維修任務。帶著「為什麼重要」去修，不要只抄修法方向。
- **導師（backend-tutor skill）：** 教 P3.6-XX 之前先讀對應章節。用「教學切入問題」開場，讓學習者自己推導出問題所在；「修法方向」只給方向，**程式碼由學習者自己寫**。
- **驗收標準 = 完成的定義。** 全部達成才算做完，才到 `analysis.md` 勾 checkbox。
- 驗證方式：每個 finding 的位置都回到原始碼讀過，並在 scratch 副本實測（未動 `backend/src`）：
  F1 以 Testcontainers 整合測試打 `POST /api/auth/register`、並對照 spring-security-crypto 6.5.8 原始碼；
  F2 以 Bucket4j 實測 `getNanosToWaitForRefill`；F3 的 `EX 0` 行為沿用 P3.5-08 備課時對真 Redis 的實測。

---

## 總評

Phase 3.5 是「修上一次 review 的洞」，而這八個修復**全部修對了**（逐條驗收見文末表格）。這次的 findings 都是 🟠／🟡，而且三個都和 Phase 3.5 剛教過的主題同一家族——不是新的雷區，是同一個觀念還沒推廣到隔壁的程式碼。以下是應該保留、**不要被「修掉」**的優點：

- **每個修復都有紅燈測試，而且測在對的層**：P3.5-01 用**真序列**（偷看 `nextId()`，不用 `setval` 往回撥）；P3.5-04 的整合測試**斷言約束名**（只斷言例外型別會被 NOT NULL 騙綠）；P3.5-05 用 `anySatisfy`（`allSatisfy` 對空 list 空真通過）；P3.5-08 用 stepping clock 守「只讀一次」、再用真 Redis 證明「不丟例外」
- **承重註解寫在會被「好心修改」的那一行**，而且只寫為什麼：`UserService` 的 `optionalUser.isEmpty() ||`（少了它是 500 vs 401 的列舉 oracle）、建構時算一次的 dummy hash、`JpaUserRepositoryAdapter` 的 `saveAndFlush`（在 `IDENTITY` 下看起來多餘）、V4 註明「CASCADE 靠這個索引的前綴」、`RedisCacheService` 的 `now` 區域變數與 `if (ttl < 1)` 的兩句理由
- **決策都寫明了「接受的風險」與「升級條件」**：命名空間的剩餘 race 與升級成登記表的觸發點、V4 不用 `CONCURRENTLY` 的前提（單一 instance、Flyway 先於 Tomcat）、時序防護的 caveats（409 仍洩漏、依賴限流先上）
- **設定一律 fail fast**：`JWT_SECRET` 無 fallback（`.env.example` 刻意留空）、`RateLimitProperties` 的 `@DurationMin(millis = 1)`＋`@Valid @DefaultValue`、`@DefaultValue` 與 YAML 值一致（本次逐一核對：5/1/1m、30/1/10m、10/1/6s）
- **CI 真的會擋**：required check `test` 跑的是 `check`（覆蓋率＋spotless），job 名沒改；Mockito 慣例全面落實（本次 grep：`openMocks`／`@InjectMocks`／`mock(` 零處；所有用 `@Mock` 的 class 都有 `MockitoExtension`）
- **commit 紀律**：refactor 與 fix 分開（`0dde24a` → `e2433f6`）、紅燈測試與修法同一個 commit、每個 commit 可編譯

另外記一筆：**2026-10-16 review 的 §F8 本身有一處錯誤**（「負數 TTL，同樣出錯」——實為 `-1` → 永久 key），是 P3.5-08 備課實測時發現、已就地更正。review 的 findings 是**假說**，教之前要驗證；這份報告也一樣。

以下 findings 按嚴重度排序。**F1 是公開端點上的 500，最優先；F3 建議在 P4-02 把設定改由環境注入之前做完。**

---

## 🟠 F1. 註冊密碼超過 72 bytes → 500：`@Size` 數的是字元，BCrypt 數的是 bytes（→ P3.6-01）

**位置：** `backend/src/main/java/com/urlshortener/backend/application/dto/RegisterRequest.java:21`（`@Size(min = 8, max = 72)`）、
`backend/src/main/java/com/urlshortener/backend/application/service/UserService.java:44`（`passwordEncoder.encode(...)`）、
`backend/src/main/java/com/urlshortener/backend/interfaces/rest/GlobalExceptionHandler.java:126-127`（catch-all）；
spring-security-crypto 6.5.8 `BCrypt.java:590`（`getBytes(StandardCharsets.UTF_8)`）、`:615-616`（`password cannot be more than 72 bytes`）

**問題：** `@Size(max = 72)` 量的是 Java `String.length()`——UTF-16 字元數；BCrypt 的上限是 **72 個 UTF-8 bytes**。中文字一個 3 bytes、emoji 4 bytes，
所以 `@Size` 放行、`encode` 才丟 `IllegalArgumentException`——沒有任何 handler 認得它，經 catch-all 變 **500**。scratch 實測（`POST /api/auth/register`）：

| 密碼 | 字元 | UTF-8 bytes | 狀態碼 |
|---|---|---|---|
| `"a" × 72` | 72 | 72 | 201 |
| `"密" × 24` | 24 | 72 | 201 |
| `"密" × 25` | 25 | 75 | **500** |
| `"密" × 72` | 72 | 216 | **500** |

一個用 25 字中文密語註冊的使用者（以本專案的使用者群，不算罕見）拿到的是「伺服器錯誤」，而且**這個 500 沒有任何 log**（catch-all 不 log，P4-03 待修）——
4xx 偽裝成 5xx，告警會響、卻查不到原因。`login` 不受影響：`matches` 走 `for_check` 路徑，`:615` 的檢查只對新密碼生效。
自 P2-01（`c4fc483`）起就存在。

**為什麼重要：** 「長度」有單位——字元（UTF-16 code unit）、code point、byte。驗證必須用**和下游限制相同的單位**量。
這和 P3.5-04 是同一家族：當時 `@Email`（最長 320）對不上 `VARCHAR(255)`；那一次單位剛好一致（PostgreSQL 的 `VARCHAR(n)` 數字元），這一次不一致。
另一層：BCrypt 傳統上會**靜默截斷**到 72 bytes（超過的部分不影響比對）；Spring Security 現在選擇在 `encode` 時大聲拒絕——
上游把「安靜錯」改成「大聲錯」了，我們這一層卻把大聲的錯誤翻成了沒有線索的 500。

**教學切入問題：** 「`@Size(max = 72)` 的 72 是什麼單位？BCrypt 的 72 又是什麼單位？用 25 個中文字當密碼註冊，逐行走一次 `register`，最後回什麼狀態碼？」

**修法方向：**
- 讓 400 在**驗證層**就發生，訊息要說明上限：`@Size` 做不到以 byte 計，考慮自訂 Bean Validation constraint（例如以 UTF-8 bytes 計長度的 validator，同 P2.5-04 `@SafeUrl` 的模式）
- 想清楚 `min = 8` 要不要也改成 bytes——它是**政策**不是技術限制，用字元計可能才是對的；兩個數字不必同單位，但要是刻意的
- 不建議：catch `IllegalArgumentException` 翻成 400（太泛，會吞掉其他程式錯誤）；pre-hash（SHA-256 → BCrypt）可以移除上限，但改變 hash 格式、要處理既有帳號，超出本任務
- 測試放在能證明「`@Valid` 真的接上」的層（controller 或整合測試），並包含邊界的兩側

**驗收標準：**
- [ ] 紅燈測試：25 個中文字（75 bytes）的密碼註冊 → 修前 500、修後 400，錯誤訊息說明上限
- [ ] 邊界另一側：剛好 72 bytes（24 個中文字）仍 201
- [ ] 能說出：為什麼 `@Size(max = 72)` 和 BCrypt 的 72 不是同一個 72，以及「單位不一致」和 P3.5-04 的 `@Email`／`VARCHAR` 有什麼異同

---

## 🟡 F2. `Retry-After` 往下取整：最後一秒送 `0`，其他時候少報 1 秒（→ P3.6-02）

**位置：** `backend/src/main/java/com/urlshortener/backend/infrastructure/security/RateLimitFilter.java:68`（`/ 1000_000_000` 整數除法）、`:70`；
`backend/src/test/java/com/urlshortener/backend/infrastructure/security/RateLimitFilterTest.java:51-52`（只斷言 `isPositive`）

**問題：** 秒數由奈秒整數除法換算，**往下取整**。scratch 實測（Bucket4j，capacity 1、每 2 秒補 1）：耗盡後 1.4 秒再請求 → `getNanosToWaitForRefill` = 592,000,000 → **`Retry-After: 0`**。

- 剩不到 1 秒時送 `0`：遵守 header 的 client 立刻重試 → 仍差 0.59 秒 → 又 429 → 在最後這一秒內打轉
- 其他時候少報 1 秒：login 耗盡後實際要等 59.4 秒、header 寫 59 → client 剛好等 59 秒重試，**保證**再拿一次 429

每個多出來的請求只花一次 bucket 檢查（429 在 BCrypt 之前），不是資安問題；但 header 的契約錯了——`Retry-After` 是「**至少**要等多久」。
既有測試在耗盡**當下**斷言（≈ 59 → 正數 → 綠），看不到邊界；P3.5-04 課中已發現、一直未登記成任務。

**為什麼重要：** 和 P3.5-08 是同一個運算（時間的整數除法）、**相反的正確答案**。TTL 是「cache 最多活多久」→ 往下取整是安全的一側（cache 不會比 URL 活得久）；
`Retry-After` 是「至少等多久」→ 往上取整才是安全的一側。取整方向不是算術問題，是**語意**問題：先問「錯的話，寧可錯在哪一邊」。

**教學切入問題：** 「P3.5-08 的 TTL 我們選往下取整，理由是 cache 不能比 URL 活得久。`Retry-After` 的意思是『最少要等多久』——往哪個方向取整才是安全的一側？還剩 0.59 秒時，現在的程式送出什麼？」

**修法方向：**
- 往上取整（Java 18+ 有 `Math.ceilDiv`），並確保未被放行時結果 ≥ 1
- 讓換算可以單獨測：抽成一個小方法、直接餵奈秒數測邊界——比控制 Bucket4j 的時間來源簡單（要控制時間的話，先查 Bucket4j 的自訂時間來源 API，同 P3.5-08 注入 `Clock` 的思路）
- 順便確認 header 以外的 body 文案與 P4-03 的錯誤格式計畫不衝突（本任務不必改格式）

**驗收標準：**
- [ ] 換算的邊界測試：剩 1 ns → 1、剛好 1 s → 1、1 s ＋ 1 ns → 2（修前至少一條紅）
- [ ] 429 回應的 `Retry-After` 永遠 ≥ 1
- [ ] 能說出：為什麼 P3.5-08 往下取整是對的，這裡卻要往上取整

---

## 🟡 F3. `cache.ttl-hours` 沒有驗證：設成 `0` → 所有「沒有期限」的連結在 cache miss 時 500（→ P3.6-03）

**位置：** `backend/src/main/java/com/urlshortener/backend/infrastructure/cache/RedisCacheService.java:31`（`@Value("${cache.ttl-hours}") long`）、
`:46`（無期限分支 `Duration.ofHours(defaultExpiration)`，沒有 guard）、`:57`（P3.5-08 的 `if (ttl < 1)` 只在有期限的分支）；`backend/src/main/resources/application.yaml:55`

**問題：** 設定值沒有任何下限檢查，`0` 或負數都能啟動成功。設成 `0`（例如有人想「關掉 cache」，或環境變數覆寫打錯）之後：

- **無期限的連結**（多數）：`Duration.ofHours(0)` ＝ `Duration.ZERO` → `SET ... EX 0` → `RedisSystemException` → 每次 cache miss 的 redirect 都 **500**（P3.5-08 備課實測：`PT0S` → 例外）
- **有期限的連結**：`min(remaining, 0)` ＝ 0 → P3.5-08 的 guard → 永遠不寫 cache（安靜地變成沒有 cache）
- 負數：`EX -3600` → 同樣 500

錯誤在**第一個 redirect** 才出現，不是啟動時。P4-02 會把設定改由環境注入——那是第一個不經 code review 就能改這個值的地方。

**為什麼重要：** P3.5-08 在**一個使用點**加了 guard；但值本身沒驗證，另一個使用點照樣送出 `EX 0`。每多一個使用點就要多一個 guard，漏一個就是一條 500。
在**邊界驗證一次**（啟動時）比在每個使用點防守可靠——這也是本專案一再選擇的原則：P3.5-02 `JWT_SECRET` 沒設就不能啟動、P3.5-03 `@DurationMin(millis = 1)`。

**教學切入問題：** 「P3.5-08 的 `if (ttl < 1)` 保護了 `set()` 的哪一個分支？把 `cache.ttl-hours` 改成 `0` 啟動，一個沒有期限的連結第一次 redirect 會怎樣？什麼時候才會有人發現？」

**修法方向：**
- 改成 `@ConfigurationProperties`（同 `RateLimitProperties` 的模式）：型別用 `Duration`（`cache.ttl: 12h`，順便讓單位寫在值上）、`@DurationMin(seconds = 1)`、頂層 `@Validated`、`@DefaultValue` 與 YAML 一致——P3.5-03 踩過的坑全部適用
- 改 key 名是設定檔的 breaking change：目前沒有部署，成本最低的時機就是現在
- 若「關掉 cache」是真實需求，用明確的開關，不要讓 `0` 帶特殊意義（`-1` 在 spring-data-redis 代表永久——特殊值就是這樣出事的，見 P3.5-08）
- 留意 PROJECT-NOTES 的地雷：`@ConfigurationProperties` 遇到解析不了的 placeholder 會保留字面值——`Duration` 型別轉不過去會 fail fast，但要實際確認一次

**驗收標準：**
- [ ] cache TTL 設成 0 或負數 → 啟動失敗，錯誤訊息點名該屬性（修前：啟動成功）
- [ ] `@DefaultValue` 與 YAML 的值一致，既有測試全綠
- [ ] 能說出：為什麼「在每個使用點加 guard」不如「在邊界驗證一次」

---

## 其他觀察（未列為 finding；有空順手，或在對應任務內處理）

- **`RateLimitFilter` 的 map 永不清除**（`:27`）：key ＝ 規則名 × IP，P3.5-03 起每個 IP 最多 3 個 bucket。PROJECT-NOTES 只在「信任 XFF」的情境提過無限成長；
  但 **IPv6** 下一個 client 就能擁有整個 /64，不靠 XFF 也能製造無限多個 key。部署方式（P4-06）決定是否可達。已補進 **B-02** 的描述：換成 Redis bucket 時要有過期策略
- `RateLimitProperties` 的 `@DefaultValue` ＝ YAML 值目前一致（本次核對），但**沒有測試釘住**；P3.5-03 第一版就不一致過。可以用一個 properties binding 測試（不載 YAML）比對預設值
- **不要為了補檔尾換行去改 `V4__...sql`**：它已套用，append-only；Flyway checksum 逐行計算，缺結尾換行不影響任何東西
- redirect（`GET /{shortCode}`，公開、不限流）：不存在的 code 每次查 DB 兩次（`short_code`、`custom_alias`）且沒有 negative caching——掃描式請求全部落到 DB。目前每次都是 unique index 查詢、成本低；B-05 load test 時量一次再決定
- 從 2026-10-16 延續、仍未做：stats 非擁有者 → 403 的**整合測試**（目前只有 `AnalyticsControllerTest:94` 的 slice test）；根目錄 `HELP.md` 仍被追蹤；`IntegrationTestBase` 的 `@Testcontainers` 仍是 no-op
- 整合測試的共用限流額度（`IntegrationTestBase` capacity 50）：目前只有 `SecurityRoutingIntegrationTest` 會打 login／register，用量約 9／50，餘裕充足

---

## ✅ Phase 3.5 修復驗收

| 任務 | 結論 | 證據 |
|---|---|---|
| P3.5-01 自動碼不搶 alias | ✅ | `UrlService.java:68-84` `while (isTaken(shortCode))`，`isTaken` ＝ `RESERVED` ∪ `existsByCustomAlias`；`GeneratedCodeAliasCollisionIntegrationTest` 用真序列；P2-09 §6 已更正；剩餘 race 與升級觸發寫在註解與 PROJECT-NOTES |
| P3.5-02 `JWT_SECRET` 無 fallback | ✅ | `application.yaml:51` `${JWT_SECRET}`；`.env.example` 有 `JWT_SECRET=`（刻意留空）；測試值在 `IntegrationTestBase` 的 `@TestPropertySource`；`getBytes(UTF_8)`；PR #7 的 CI 綠燈證明 CI 不需要 `.env`。P4-02 仍要接住「沒設 vs 空字串」 |
| P3.5-03 登入／註冊限流 | ✅ | 三條 `Policy`、key ＝ `name:ip`、`findFirst` 優先序；dummy hash 由同一個 encoder 於建構時產生、兩條路徑共用一個 `matches`；`RateLimitFilterTest` 4 個測試含「login 耗盡不影響 `POST /api/urls`」與「per IP」。⚠️ `Retry-After` 取整方向 → **F2** |
| P3.5-04 註冊唯一性與大小寫 | ✅ | `register` catch → 409；`saveAndFlush`＋承重註解；`@Size(max = 255)`；`Locale.ROOT` 正規化；V3 先轉小寫再建 `lower(email)` unique index；整合測試斷言約束名；JWT subject 用 DB 回來的 `user.getEmail()`（已小寫，`AuthController:63`）。⚠️ 同一家族的密碼單位問題 → **F1**（P2-01 起就存在） |
| P3.5-05 複合索引 | ✅ | V4 先建 `(url_id, clicked_at)` 再刪舊索引，註解寫明 CASCADE 靠前綴；`MigrationIntegrationTest` 以 `anySatisfy` 釘住；before/after `EXPLAIN` 在學習筆記 |
| P3.5-06 CI 跑 `check` | ✅ | `ci.yml` step `Run checks: ./gradlew check`，job 名 `test` 未改；紅燈實驗 PR #8 → `spotlessJavaCheck FAILED`、`BLOCKED` |
| P3.5-07 strict stubs | ✅ | 測試目錄 `openMocks`／`@InjectMocks`／`mock(` 零處；所有 `@Mock` class 都有 `MockitoExtension`；P3.5-08 新增的 stepping clock 測試也照慣例用 `@Mock` 欄位 |
| P3.5-08 sub-second TTL | ✅ | `RedisCacheService.java:40` 只讀一次、`:57-61` guard＋兩句承重註解；3 個單元測試＋2 個打真 Redis 的整合測試；review §F8 錯誤已更正。⚠️ 設定值本身沒驗證，另一個分支仍可送 `EX 0` → **F3** |

`./gradlew check`：112/112、spotless、JaCoCo 門檻通過（2026-10-27，`7f5dff3`）。

---

## 📋 與「essential backend skills」清單的對照

| 技能領域 | 狀態 |
|---|---|
| 語言與框架 | ✅ `@ConfigurationProperties` 巢狀 record＋驗證、Hibernate flush 時機、spring-data-redis 的特殊值；⚠️ **字元 vs bytes → F1** |
| 資料庫 | ✅ expression index（`lower(email)`）、複合索引與 leftmost prefix、`EXPLAIN (ANALYZE, BUFFERS)`、交易中 flush 的時機 |
| API 設計 | ✅ 409 vs 500 的分界；⚠️ **`Retry-After` 契約 → F2**；⏳ RFC 7807（P4-03） |
| 系統設計 | ✅ 命名空間不變式兩條寫入路徑都守、剩餘 race 明文接受；cache 不比本體活得久 |
| 資安 | ✅ 秘密無 fallback、認證端點限流、時序列舉防護（含 caveats）；⏳ 限流 map 在 IPv6 下的成長（B-02） |
| DevOps | ✅ CI 跑 `check`、required check 名稱與 ruleset 一致；⏳ Docker（P4-01/02）；⚠️ **設定值 fail fast → F3** |
| Observability | ⏳ catch-all 不 log（P4-03）——F1 的 500 因此沒有線索 |
| 測試 | ✅ 真序列、約束名斷言、stepping clock、真 Redis 整合測試、strict stubs 全面落實 |
| CS 基礎 | ✅ TOCTOU（只讀一次時鐘）、`Duration` 負數取整；⚠️ **取整方向要看語意 → F2** |

---

## 🗄️ Backlog 同步（已寫入 analysis.md 與 PROJECT-NOTES）

- **新增 Phase 3.6 Follow-ups**（排在 Phase 4 之前、可與 Phase 4 穿插）：P3.6-01（§F1）、P3.6-02（§F2）、P3.6-03（§F3）。
  建議順序：**P3.6-01**（公開端點的 500）→ **P3.6-03**（P4-02 之前）→ P3.6-02（任何時候）
- **B-02** 描述補上：Redis bucket 要有過期策略（IPv6 下 in-memory map 可被製造無限多個 key）
- PROJECT-NOTES：P3.5-04 ⑥「`Retry-After` 捨去」與 P3.5-08「`cache.ttl-hours: 0`」兩個候選任務改指向 P3.6-02／P3.6-03；新增 F1 地雷；記下本次 review

---

*此報告由 Claude（Opus 5.5）以 `phase-review` skill 產出，格式沿用 `docs/code-review-2026-07-08.md`：位置／問題／為什麼重要／教學切入問題／修法方向／驗收標準。*
