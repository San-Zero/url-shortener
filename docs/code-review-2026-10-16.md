# 🔍 Code Review 報告 — Phase 3 完成後全面審查

> **日期：** 2026-10-16
> **Reviewer：** Claude（Opus 5.5）— `phase-review` skill
> **範圍：** 自 2026-07-08 以來的 71 個 commit——Phase 2.5 七個修復（當時沒跑 review，本次一併驗收）＋ Phase 3 全部（P3-01～P3-06）；
> `backend/src` 全部、設定檔、DB migration、測試、CI、repo 衛生
> **對應任務：** `docs/url-shortener-analysis.md` → **Phase 3.5 Hardening Sprint**（P3.5-01 ~ P3.5-08）

---

## 這份報告怎麼用

- **學習者：** 每個 finding 就是一個 session 大小的維修任務。帶著「為什麼重要」去修，不要只抄修法方向。
- **導師（backend-tutor skill）：** 教 P3.5-XX 之前先讀對應章節。用「教學切入問題」開場，讓學習者自己推導出問題所在；「修法方向」只給方向，**程式碼由學習者自己寫**。
- **驗收標準 = 完成的定義。** 全部達成才算做完，才到 `analysis.md` 勾 checkbox。
- 驗證方式：每個 finding 的位置都回到原始碼讀過。F1 的 Base62 數值以 jshell 實算、F3 的 BCrypt 成本以 jshell 實測、
  F8 的 Redis 行為以拋棄式 `redis:7-alpine` 容器實測（皆在 scratch 環境，未動 `backend/src`）。

---

## 總評

Phase 3 是本專案第一次碰非同步、可觀測性與對外契約，雷最密的一區——而大部分雷都被事先排掉了。以下是應該保留、**不要被「修掉」**的優點：

- **Phase 2.5 七個修復全部修對**（逐條驗收見文末表格）。特別是 P2.5-03：filter 改 `new` 建立之外，還用 ArchUnit 把「不准 `@Component`」釘成規則——修好一個 bug 並讓它不能再回來，這是正確的收尾方式
- **`@Async` 五連環全數處理**：`ClickService` 由別的 bean 呼叫（不會自我呼叫失效）；executor core = max = 4、queue 50000，有上限且 rejection 走 drop-and-count；`FunctionCounter` 公開丟棄數；`TaskDecorator` 在**呼叫端執行緒**拍 MDC 快照、worker 端 `finally` 清空；「重啟會丟 queue 內點擊」是明文決策
- **`RequestIdFilter`**：最外層、`setHeader` 在 chain **之前**、`MDC.clear()` 在 `finally` 且註解寫明前提；`RequestIdHeaderIntegrationTest` 用 `RANDOM_PORT` 真 Tomcat 並包含「帶 body 的回應」案例——MockMvc 永遠測不出的那個坑被守住了
- **`AnalyticsService`**：`REPEATABLE_READ` 防「總數 < 每日加總」、邊界以 `Instant` 傳入、注入 `Clock`、時區雙來源互指註解＋雙邊測試；擁有權 `isOwnedBy` fail closed
- **Cache v2**：private `CachedUrl` record（domain 改名不會變成 cache breaking change）、讀不懂當 miss、版本號只留給 breaking change
- **`SecurityConfig`**：actuator 用 `EndpointRequest` 而非寫死路徑、management port 分離、api-docs 放行讀**同一個開關且預設 fail closed**
- **`SafeUrlValidator`**：用 parser 不用 regex、白名單、null-safe、一個 validator 只管一件事
- **測試文化**：紅燈實驗幾乎每步都做、接縫測試（`SecurityRoutingIntegrationTest` 4b、`AsyncExecutorConfigIntegrationTest`）有寫明「它守什麼、為什麼別刪」

以下 findings 按嚴重度排序。**F1 是 P2-09 起就存在、而且筆記宣稱已經解決的正確性漏洞，最優先；F2 必須在 P4-02 把 app 放進 compose 之前修。**

---

## 🔴 F1. 自動產生的 short code 會「搶走」既有的 alias（→ P3.5-01）

**位置：** `backend/src/main/java/com/urlshortener/backend/application/service/UrlService.java:68-74`（產碼迴圈只查 `RESERVED`）、
`:64`（跨欄檢查只在建立 alias 時做）、`:109`（查詢先 `short_code` 後 `custom_alias`）；
`backend/src/main/resources/db/migration/V1__create_tables.sql:19,21`（兩個 UNIQUE 各管各的欄）

**問題：** 「`short_code` 與 `custom_alias` 共用一個命名空間」只在**一個方向**上被檢查。建立 alias 時會擋「alias = 既有 short_code」；
但產生 short code 時**不檢查**「新 code = 既有 alias」。序列遲早會走到那個值：

1. 使用者 A 在序列還小時建立 alias `go`——通過 `:64`（當時沒有任何 short_code 是 `go`）
2. 序列走到 386：`Base62(386) = "go"`（6×62＋14，jshell 實算確認）→ 陌生人 B 建立一個普通短網址，拿到 short_code `go`。
   `short_code` 欄沒有重複，INSERT 成功，沒有任何錯誤
3. `GET /go`：cache 裡 A 的條目過期（≤ 12h）後，`findByCodeIncludingExpired` 先查 `short_code` → 命中 **B** →
   A 公開分享出去的連結**靜默地**轉到 B 的目的地；之後的點擊記在 B 名下；A 查 `GET /api/urls/go/stats` → 查到 B → **403**

只含 Base62 字元、且不以 `a` 開頭（Base62 的首位不會是 `a`）的 alias 全在射程內：`test` 落在第 4,544,743 個，越短越快。
這也不只是意外——序列可預測（B-06 的課題），攻擊者可以邊建立短網址、邊從回應的 short code 反推目前序列值，在目標值前後搶下那個 code。
限流（10 次／分鐘／IP）只拖慢、不阻止；對短 alias 很實際。

**為什麼重要：** 這是 P2.5-05 筆記那句「你宣稱的規則，如果沒有 constraint 執行它，它就只是註解」最強的實例——
而且 `docs/learning/P2-09-custom-alias.md` §6 寫的是「讓同一字串不可能同時存在於兩欄」，**這個宣稱是錯的**：
當時只推演了寫入 alias 的那一側。驗證一個不變式時要問「**有哪些寫入路徑會讓它變假**」，而不是「我在哪裡檢查過它」。
第二層：resolution 優先序（先 `short_code`）把「歧義」變成「靜默的錯誤答案」——沒有例外、沒有 log、測試全綠。

**教學切入問題：** 「`short_code` 與 `custom_alias` 不可以出現相同字串——列出所有會寫入這兩欄的程式路徑。每條路徑在寫入前，都檢查了**另一欄**嗎？」
（追問：`Base62(386)` 是什麼？）

**修法方向：**
- 先寫紅燈測試重現：讓某個 alias 先佔住「序列接下來會產生的值」（想想怎麼讓序列可預測——偷看 `nextId()` 再算 Base62，或用 `setval` 把序列推到目標前一格）
- 最小修法：產碼迴圈除了 `RESERVED`，也要跳過「已經是某人 alias」的碼。想清楚它**剩下的 race**（一個請求建 alias、另一個同時產生同值的 code）、以及每次建立短網址多一次查詢的代價
- 治本選項（P2-09 筆記思考題 3 的答案，值得完整比較一次）：所有碼共用的單欄 UNIQUE「登記表」（DB 原子保證）；
  或讓兩個命名空間在結構上不可能相交（例如 alias 必須含 Base62 以外的字元——代價是命名自由，P2-09 §6 表格第二列）
- 修完要查**既有資料**有沒有已經撞上的（`urls` 自我 join：`custom_alias = short_code`）
- 回頭改正 P2-09 筆記 §6 的那句宣稱——筆記是給未來的自己看的，錯的宣稱比沒寫更危險

**驗收標準：**
- [ ] 紅燈測試：先佔 alias、再讓產碼走到同值 → 修前紅、修後綠（新產生的 code 不等於任何既有 alias）
- [ ] 選定方案寫進 PROJECT-NOTES 架構決策區，含剩餘 race 的明文取捨
- [ ] P2-09 筆記 §6 已更正
- [ ] 能說出：為什麼「建立 alias 時查兩欄」不等於「兩欄不可能相同」

---

## 🔴 F2. JWT 簽章金鑰的 fallback 是 commit 在 repo 裡的字串（→ P3.5-02）

**位置：** `backend/src/main/resources/application.yaml:51`；
`backend/src/main/java/com/urlshortener/backend/infrastructure/security/JwtTokenProvider.java:17-18,27`；
`.env.example`（沒有 `JWT_SECRET` 這一項）

**問題：** `${JWT_SECRET:my-super-secret-key-for-dev-only-1234}`——沒設環境變數就用這個公開字串簽 token。
字串 37 bytes，超過 jjwt `Keys.hmacShaKeyFor` 的 32 bytes 下限，所以**安靜地**啟動。而 `.env.example` 根本沒列 `JWT_SECRET`——
照範本 `cp .env.example .env` 的人一定會走到 fallback。Phase 4 接下來要做的事（P4-02 app 進 compose、P4-06 上雲）正是最容易漏設環境變數的時刻。
**失效情境：** 部署時沒設 `JWT_SECRET` → 任何看過 repo（或其 git 歷史）的人自己簽一顆 `sub=受害者 email` 的 token →
`GET /api/urls/{受害者的 code}/stats` 回 200、以受害者身分 `POST /api/urls`。服務本身完全沒有異狀可察覺。

PROJECT-NOTES 從 2026-08-20 就記下這個問題但沒有登記任務；Phase 4 開工讓它從「備忘」變成「下一步就會踩」。

**為什麼重要：** fail fast vs fail silent（P2.5-02、P2.5-06 的同一條主線，這次後果是認證被繞過）。
P3-04（JSON log 預設開）與 P3-06（springdoc 預設關）你兩次都選了「忘記設定時壞在安全的那一邊」——這一行是唯一反過來的。
另外：秘密進過 commit 就當外流（pgAdmin 密碼那次你自己定的原則）——這個字串永遠不能出現在任何真實環境。

**教學切入問題：** 「P4-06 那天你忘了設 `JWT_SECRET`。服務會怎樣？你會在什麼時候發現？攻擊者需要知道什麼才能讀到你的統計？」

**修法方向：**
- 主設定檔不給 fallback：`@Value` 解析不到 placeholder 會讓啟動失敗——這正是要的
  （對照 PROJECT-NOTES 🔴 地雷：若日後改成 `@ConfigurationProperties`，未解析的 placeholder 會保留字面值、不報錯，屆時務必加邊界檢查）
- dev 的值放 `.env`，並補進 `.env.example`（值留空，或註明產生方式如 `openssl rand -base64 32`）
- 測試需要自己的來源：`backend/src/test/resources` 目前不存在；CI 不讀 `.env`。整合測試有多種 `@SpringBootTest` 變體（部分子類別自己宣告 `@SpringBootTest`）——
  選一個對**所有** test context 都生效的位置（需自行驗證：子類別自己的 `@SpringBootTest(properties = …)` 會不會蓋掉父類別的）
- 順手：`secret.getBytes()` 用平台預設編碼，改成明確指定 UTF-8

**驗收標準：**
- [ ] 不設 `JWT_SECRET` 跑 `bootRun` → 啟動失敗，錯誤訊息指出缺的是哪個 placeholder
- [ ] `./gradlew test` 在 CI（沒有 `.env`）照樣綠
- [ ] repo 內沒有可用的簽章金鑰（測試用的明顯假值除外）；`.env.example` 有 `JWT_SECRET`
- [ ] 能說出：為什麼「有 fallback 的 secret」比「沒有 secret 就啟動失敗」更危險

---

## 🟠 F3. 登入／註冊沒有限流：線上暴力破解＋BCrypt CPU 放大（→ P3.5-03）

**位置：** `backend/src/main/java/com/urlshortener/backend/infrastructure/security/RateLimitFilter.java:31-32`（只限 `POST /api/urls`）、
`SecurityConfig.java:40`（BCrypt strength 12）、`SecurityConfig.java:56`（`POST /api/auth/**` 公開）、
`backend/src/main/java/com/urlshortener/backend/application/service/UserService.java:41-47`

**問題（三件事）：**

1. `POST /api/auth/login` 不限次數 → 對任一 email 線上猜密碼，沒有任何速率上限或延遲
2. email 存在時每次登入做一次 BCrypt-12 比對：本機實測約 **267 ms CPU／次**（jshell，spring-security-crypto 6.5.8）。
   攻擊者自己註冊一個帳號、再用錯誤密碼每秒打 50 次 → 50 × 0.267 ≈ **13 顆 CPU 核心滿載** → redirect 熱路徑一起變慢（p99 < 50 ms 的 NFR）。
   `register` 同理（每次一個 BCrypt ＋一筆 DB 寫入）
3. 附帶：email 不存在時 `:43` 立刻丟例外（不跑 BCrypt），存在時要 ~267 ms → 量回應時間就能分辨帳號是否存在。
   但 `register` 的 409 本來就洩漏同一件事——要不要防列舉是產品決策，不是必修，寫下決定即可

**為什麼重要：** 每個公開端點都要問「單次請求的成本 × 不限次數 = ?」。BCrypt 故意慢是為了防**離線**破解（P2-01 筆記）；
在**線上**它反過來變成攻擊者的放大器。這也是 checklist「限流範圍重估」的實例——P2-07 只想到「建立短網址」這個資源，沒想到「驗證密碼」這個運算。

**教學切入問題：** 「BCrypt strength 12 驗一次密碼要多久？一個人用筆電每秒送 50 個錯誤密碼到 `/api/auth/login`，你的 server 會怎樣？redirect 呢？」

**修法方向：**
- 把登入、註冊納入限流，但**不要和建立短網址共用同一個 bucket**——現在的 map 以 IP 為 key，直接把路徑加進 `RATE_LIMITED`，
  登入失敗就會吃掉建立短網址的額度。想清楚每種端點的額度、以及 key 該是什麼（IP？IP＋email？）
- 帳號鎖定是另一個選項，但想想它的反面：攻擊者可以故意鎖住受害者（DoS）
- 時序列舉若決定要防：Spring Security 的 `DaoAuthenticationProvider` 有現成思路（使用者不存在時仍對一個假 hash 跑一次比對）——自己讀原始碼看它怎麼做
- 多實例正確性仍屬 B-02；這裡只求單機有上限

**驗收標準：**
- [ ] 同一 IP 連續 N 次登入後回 429（有測試）；登入的額度與 `POST /api/urls` 互不影響（有測試）
- [ ] 時序列舉：防或不防，決策寫進 PROJECT-NOTES
- [ ] 能說出：為什麼 BCrypt 的「慢」在離線與線上情境的意義相反

---

## 🟠 F4. 註冊的唯一性競態回 500——違反專案自己的標準做法（→ P3.5-04）

**位置：** `backend/src/main/java/com/urlshortener/backend/application/service/UserService.java:25-38`；
對照組 `UrlService.java:86-94`

**問題：** CLAUDE.md 與 PROJECT-NOTES 都把「friendly pre-check ＋ DB UNIQUE 兜底（catch `DataIntegrityViolationException`）」定為本專案標準。
`UrlService` 有做，`UserService.register` 只有前半段。**失效情境：** 使用者連點兩次「註冊」→ 兩個請求都通過 `existsByEmail`（`:27`）→
一個 201，另一個 INSERT 撞上 `users.email` 的 UNIQUE → `DataIntegrityViolationException` → catch-all → **500 `INTERNAL_ERROR`**
（而且 catch-all 不 log，正式環境沒有任何痕跡——P4-03 的已知問題）。正確答案是 409 `DUPLICATE_EMAIL`。

延伸（同一課一起討論）：`users.email` 的 UNIQUE 區分大小寫 → `Alice@x.com` 與 `alice@x.com` 可以註冊成兩個帳號；用另一種大小寫登入 → 401。

**為什麼重要：** 「標準做法」只有在每個適用的地方都照做才算標準——P2-09 建立了這個模式，但沒有回頭套到更早寫的 `UserService`。
check-then-act（TOCTOU）在任何有唯一性的地方都存在，不是 alias 專屬。

**教學切入問題：** 「`UserService.register` 和 `UrlService.generateShortUrl` 都是『先查再寫』。兩個請求同時用同一個 email 註冊，各自會走到哪一行？client 各收到什麼？」

**修法方向：** 仿照 `UrlService` 的模式。注意 `UserEntity` 是 `IDENTITY`——想想 INSERT 在哪個時間點真的送出
（為什麼 `JpaUrlRepositoryAdapter` 要用 `saveAndFlush`，這裡卻可能不需要？）。
大小寫：在哪一層正規化（DTO？service？）vs DB 用 `lower(email)` 的 unique index 強制——兩者的取捨，以及既有資料怎麼處理（新 migration，不改 V1）。

**驗收標準：**
- [ ] 測試：repository 在 save 時丟 `DataIntegrityViolationException` → service 丟 `DuplicateEmailException`（→ 409）
- [ ] 大小寫：做或不做，決策寫進 PROJECT-NOTES
- [ ] 能說出：既然 DB 才是真正的防線，`existsByEmail` 這個檢查留著的價值是什麼

---

## 🟠 F5. `click_events` 只有 `url_id` 索引，統計查詢沒有 EXPLAIN 證據（→ P3.5-05）

**位置：** `backend/src/main/resources/db/migration/V1__create_tables.sql:41`；
`backend/src/main/java/com/urlshortener/backend/infrastructure/persistence/SpringDataClickEventRepository.java:15-22`（7 天查詢）、`:10`（`countByUrlId`）；
`AnalyticsService.java:58,82-83`

**問題：** 7 天查詢的條件是 `url_id = ? AND clicked_at >= ?`，但索引只有 `(url_id)`。最好的情況下，PostgreSQL 也只能用索引找出
**這個 URL 的全部歷史點擊**、再逐筆回表過濾時間——成本跟「這個 URL 總共被點過幾次」成正比，而不是「最近 7 天有幾次」。
**失效情境：** 一個爆紅連結累積 500 萬次點擊 → 每次看統計都讀 500 萬筆 row，且兩條查詢包在同一個 REPEATABLE READ 交易、佔住 Hikari 10 條連線中的 1 條；
幾個人同時重新整理統計頁 → 連線池被吃光 → **redirect 的 cache miss 開始排隊**（`connection-timeout` 20 秒）。
目前資料量小，一切看起來正常——這正是 checklist 要求「貼 EXPLAIN 證據」的原因。

（`countByUrlId` 的全歷史總數本質上就是 O(該 URL 點擊數)；換成計數表／rollup 是更大的設計題，記為設計債，不在本任務。）

**為什麼重要：** 複合索引的欄位順序（等值條件在前、範圍條件在後）、leftmost prefix、index-only scan——對應技能清單的 EXPLAIN／索引調校。
P2.5-05 學的是「多餘的索引」，這次是「缺的索引」。

**教學切入問題：** 「用 `generate_series` 對同一個 `url_id` 灌 100 萬筆分散在一年內的點擊，再 `EXPLAIN (ANALYZE, BUFFERS)` 那條 7 天查詢。plan 裡讀了幾筆 row？你預期是幾筆？」

**修法方向：**
- 先量再改：在 dev DB（或 Testcontainers）灌資料，記下 before 的 plan
- 新 migration（`V3`，不改 V1）建 `(url_id, clicked_at)` 複合索引；想想舊的 `(url_id)` 還需不需要
  （FK 的 `ON DELETE CASCADE` 靠什麼？leftmost prefix 能不能接手？——延續 PROJECT-NOTES「PostgreSQL 不會自動為 FK 建 index」那條）
- 延伸（查證後再用）：正式環境對大表建索引會擋寫入 → `CREATE INDEX CONCURRENTLY`；它不能在交易內執行，Flyway 11.x 怎麼處理要自己查文件

**驗收標準：**
- [ ] `V3` migration 存在；有測試查 `pg_indexes` 釘住新索引存在（`MigrationIntegrationTest` 目前是空方法，只證明 context 起得來）
- [ ] 學習筆記附同一份資料的 before／after `EXPLAIN (ANALYZE, BUFFERS)` 輸出
- [ ] 能說出：為什麼是 `(url_id, clicked_at)` 而不是 `(clicked_at, url_id)`

---

## 🟡 F6. CI 只跑 `test`，覆蓋率門檻與 spotless 在 CI 不生效（→ P3.5-06）

**位置：** `.github/workflows/ci.yml:20-22`；`backend/build.gradle.kts:91-104`

**問題：** 80% 行覆蓋率門檻（`jacocoTestCoverageVerification`）與 `spotlessCheck` 都掛在 `check`，CI 跑的卻是 `./gradlew test`。
**失效情境：** PR 新增一個沒有測試的 class、覆蓋率掉到 75%，或 IDE 繞過 pre-commit hook 就 commit 了沒格式化的檔案 → CI 綠燈 →
ruleset 允許合併 → `main` 違反專案自己宣稱的 Definition of Done（`analysis.md` §10「Unit test coverage > 80%」）。
PROJECT-NOTES 早已記下這個缺口，但沒有任務追蹤。

**為什麼重要：** 只在「每個人都記得在本機跑 `check`」時生效的門檻 = 自律，不是保證。把自律變成保證正是 CI 存在的理由（P2.5-07）。

**教學切入問題：** 「`./gradlew test` 和 `./gradlew check` 差在哪幾個 task？用 `--dry-run` 看。CI 現在擋得住什麼、擋不住什麼？」

**修法方向：** CI 改跑 `check`。注意 ruleset 的 required check 名稱是 **job 名 `test`**（`ci.yml:9`）——改 step 的指令不影響它，改 job 名會讓 ruleset 永遠等不到 check。
JaCoCo 報告上傳成 artifact 是選配。

**驗收標準：**
- [ ] 一個故意不合格式的 commit 在 PR 上讓 CI 變紅（紅燈實驗，做完記得還原）
- [ ] CI 時間增加多少有記錄
- [ ] 能說出：為什麼 pre-commit hook 不能取代 CI 的檢查

---

## 🟡 F7. 單元測試沒有 strict stubs：stub 錯參數照樣綠（→ P3.5-07）

**位置：** `backend/src/test/java/com/urlshortener/backend/service/UrlServiceTest.java`、`AnalyticsServiceTest.java`、`ClickServiceTest.java`、
`backend/src/test/java/com/urlshortener/backend/infrastructure/cache/RedisCacheServiceTest.java`——全部在 `setUp` 手動 `mock(...)`，整個專案沒有任何 `MockitoExtension`

**問題：** 手動 `mock()` 不啟用 strict stubs。**失效情境（已實際發生兩次：P3-01 Step 1、P3-02 alias fallback 測試）：**
stub 了 service 根本不會問的參數（查 `"my-blog"` 卻 stub `findByShortCode("b")`）→ 那個 stub 從未被使用 →
`Optional` 預設回 `empty()` 剛好讓斷言成立 → 測試綠，但根本沒測到想測的分支。`UrlServiceTest` 裡那段長註解就是在解釋這個坑——靠註解和人眼守，已證明不夠。

**為什麼重要：** 測試的價值在於「錯的時候會紅」。工具能強制的規則就不要靠紀律（同 ArchUnit、同 F6）。

**教學切入問題：** 「把 `UrlServiceTest` 某個 alias 測試的 stub 參數故意改錯——現在會紅嗎？換成 `MockitoExtension` 再試一次，錯誤訊息是什麼？」

**修法方向：** 改用 `@ExtendWith(MockitoExtension.class)` ＋ `@Mock`（service 可以繼續手動建構，或用 `@InjectMocks`——兩者取捨自己判斷）。
切換時舊測試裡藏的無效 stub 會一起浮出來（`UnnecessaryStubbingException`）——那正是目的；逐一判斷是刪掉還是改對，不要用 `lenient()` 一筆帶過。
PROJECT-NOTES 的 🔴 Mockito 地雷（未 stub 的包裝型別回 `0L` 而非 `null`）在 strict 模式下**仍然存在**，別以為一起解決了。

**驗收標準：**
- [ ] 所有 Mockito 單元測試在 strict stubs 下執行
- [ ] 紅燈實驗：stub 錯參數 → `PotentialStubbingProblem`
- [ ] 浮出來的既有無效 stub 有逐一處理（commit message 或筆記列出）

---

## 🟡 F8. URL 在最後一秒內 cache miss → Redis 拒絕 `EX 0` → 500（→ P3.5-08）

**位置：** `backend/src/main/java/com/urlshortener/backend/infrastructure/cache/RedisCacheService.java:40-51`

**問題：** `remainingSeconds = Duration.between(now, expiresAt).toSeconds()` 會**無條件捨去**。URL 剩不到 1 秒時（`:40` 判斷「還沒過期」成立），
`ttl = 0` → `Duration.ofSeconds(0)` → spring-data-redis 3.5.9 送出 `SET key value EX 0`
（`ValueOperations:102-106` → `LettuceConverters.toSetArgs:571` → lettuce 6.6.0 `SetArgs:389-390`）→
Redis 回 `ERR invalid expire time in 'set' command`（拋棄式 `redis:7-alpine` 容器實測）→ 例外經 catch-all → redirect 回 **500**，而不是 302。
另外 `:40` 與 `:48` 各呼叫一次 `now()`：~~兩次之間剛好過期 → 負數 TTL，同樣出錯。~~

> **更正（2026-10-26，P3.5-08 備課實測）：** 兩次之間剛好過期**不會出錯，而是更糟**。`Duration.toSeconds()` 對負值往下取整（−1 µs、−0.3 s 都 → `-1`），
> 而 spring-data-redis 3.5.9 的 `Expiration.isPersistent()` 就是 `expirationTime == -1`（`Expiration:203-205`）→ `LettuceConverters.toSetArgs:557` 不加 `EX`
> → 送出沒有 TTL 的 `SET key value`（實測 `getExpire = -1`）→ cache 命中路徑不檢查過期 → **已過期連結永遠 302**，沒有任何例外（B-08 的 catch 也看不到）。
> 細節與其他值的實測表見 `docs/learning/P3.5-08-sub-second-ttl-and-clock.md` §3。P3.5-08 已修（`e2433f6`：只讀一次時鐘＋剩不到 1 秒不寫 cache）。

影響窗口小（每個有期限的連結一生中 1 秒、且要剛好 cache miss），所以是 🟡；但它是「邊界算術」的乾淨教材，而且 **B-08 做完後它會被 `catch DataAccessException` 蓋掉，而不是被修好**。

**為什麼重要：** 捨去在邊界上的行為；「同一段判斷裡取兩次現在時間」的 TOCTOU；外部系統對參數的合法範圍 ≠ Java 型別允許的範圍。

**教學切入問題：** 「一個連結在 12:00:00.000 過期。11:59:59.400 來了一個 cache miss 的請求——逐行走 `set()`，`ttl` 是多少？Redis 收到什麼指令？」

**修法方向：** 只取一次現在時間；剩餘壽命不足 1 秒時怎麼辦要自己決定（不快取？向上取整？改用毫秒精度？——各自的語意差別：cache 會不會比 URL 活得久）。
測試要能控制時間——`RedisCacheService` 目前直接呼叫 `ZonedDateTime.now()`，想想 P3-02 的 `Clock` 注入能不能套用。

**驗收標準：**
- [ ] 測試重現：剩餘壽命 < 1 秒的 URL 呼叫 `set` 不丟例外（修前紅）
- [ ] 能說出：為什麼這個 bug 在 B-08 之後會「消失」卻沒有被修好

---

## 🧭 F9. 設計債：redirect 專用查詢回傳「半空」的 `Url`，且 service 直接依賴 `RedisCacheService`（在 P4-04 內解決，不是 P3.5 任務）

**位置：** `backend/src/main/java/com/urlshortener/backend/application/service/UrlService.java:104-106`（`findByShortCode`）、`:13,26`（直接依賴 `infrastructure.cache.RedisCacheService`）；
`RedisCacheService.java:75-78`（cache 命中只填 `id`、`originalUrl`）；`backend/src/main/java/com/urlshortener/backend/domain/model/Url.java:23-24`（`isActive` 預設 `true`）

**問題：** cache 命中時 `findByShortCode` 回傳的 `Url` 只有 `id`、`originalUrl`：`userId` 是 `null`，`isActive` 因 `@Builder.Default` 永遠是 `true`。
今天只有 redirect 用它所以沒事，但 P4-04 會同時碰到兩個坑：

- 寫「停用連結」端點時順手用 `findByShortCode(code)` 查 URL → `isOwnedBy` 在 cache 命中時看到 `userId == null` →
  **只有 cache 裡剛好有值時**回 403（隨 cache 狀態忽好忽壞，最難重現的那種 bug）
- 停用後 cache 命中路徑的 `isActive` 永遠是 `true` → 停用無效直到 TTL（2026-07-08 §F8 預告的 cache invalidation 債到期）

另外，`UrlService`（application）直接 import infrastructure 的 `RedisCacheService`——六角邊界上唯一的反向依賴，
也因此 ArchUnit 無法加上「application 不得依賴 infrastructure」這條規則。

**設計決策（P4-04 開工時第一件事）：** PROJECT-NOTES 已有兩步計畫（改名 `resolveForRedirect`＋專用 `record RedirectTarget`——名字是慣例、型別是強制）。
再加上 cache port（介面在 application/domain，`RedisCacheService` 實作它），讓 B-08 的降級與 P4-04 的主動逐出都落在 adapter 內；
ArchUnit 補上 application → infrastructure 的禁止規則。開場問題：「停用端點要確認請求者是擁有者——你會用 `UrlService` 的哪個方法查 URL？為什麼？」

---

## 其他觀察（未列為 finding；有空順手，或在對應任務內處理）

- `JwtAuthenticationFilter.java:28,31,40`：同一顆 token 每個請求解析＋驗簽 3 次；理論上 token 在第 1、2 次之間過期會從 filter 丟出 `ExpiredJwtException`（窗口微秒級）。B-01 重寫 token 處理時改成「解析一次、回傳 claims」
- `SecurityConfig.java:56`：`POST /api/auth/**` 整個前綴公開——B-01 若加 `POST /api/auth/change-password` 這類需要身分的端點會**碰巧公開**（2026-07-08 §F1 的同型問題，前綴版）。做 B-01 時改成逐條列出
- `MigrationIntegrationTest.java:8` 是空方法：只證明 context 起得來（Flyway 跑完＋`ddl-auto: validate` 通過），沒有釘住 P2.5-05 的「`short_code` 只剩一個索引」。F5 可順手補
- `IntegrationTestBase.java:10` 的 `@Testcontainers` 仍是 no-op（PROJECT-NOTES 已記）
- stats 擁有權：非擁有者 → 403 有單元與 slice 測試，但沒有整合測試（checklist 要求）。`SecurityRoutingIntegrationTest` 加一個「第二個使用者的 token」案例即可——注意它會多消耗共用的限流額度
- `UrlService.java:53`：token 有效但 user 已不存在 → `orElse(null)` 建出沒有擁有者的 URL（沒人看得到統計）。目前沒有刪帳號功能，記著即可
- `click_events` 無限期保存原始 IP 與 User-Agent（個資保存期限）——B-03 清理 job 時一起決定
- 根目錄 `HELP.md` 是 Spring Initializr 範本、仍被 git 追蹤（`.gitignore` 只忽略 `backend/HELP.md`）
- open redirect 立場：P2.5-04 筆記談了 homograph 釣魚，但沒有一句「對惡意目的地：不擋／黑名單／中繼警告頁」的明文決策——P4-05 寫 README 時補一句（「超出範圍」也算）
- `analysis.md` §7 寫「CORS: Configured explicitly」但專案沒有任何 CORS 設定——P4-05 文件對齊時一起改（開頭的 Status 行已隨本次同步更新）

---

## ✅ Phase 2.5 修復驗收（當時未跑 review，本次補做）

| 任務 | 結論 | 證據 |
|---|---|---|
| P2.5-01 redirect 搬根路徑 | ✅ | `RedirectController` `/{shortCode:${app.short-code.pattern}}`；`RESERVED` 含 `actuator`/`swagger-ui`/`v3`/`livez`/`readyz`；`/favicon.ico` 含 `.` 不會被吃掉；`/api/urls/**` 無 JWT → 401 有整合測試。⚠️ 但 alias↔自動碼的雙向檢查漏了一側 → **F1** |
| P2.5-02 logging | ✅ | `logging:` 在頂層、`show-sql: false`、SQL／bind logger 已移到 `application-dev.yaml` |
| P2.5-03 RateLimitFilter | ✅ | `getRemoteAddr()`、`PathPatternRequestMatcher` 精確比對、`new` 建立＋ArchUnit 守；XFF 前瞻 TODO 在 `:43-47`。範圍重估 → **F3** |
| P2.5-04 scheme 白名單 | ✅ | `SafeUrlValidator`＋DTO 測試；DTO 外第二道防線未做（PROJECT-NOTES 技術債已記）；open redirect 立場見「其他觀察」 |
| P2.5-05 V2 migration | ✅ | V1 自 initial commit 零改動（`git log --follow`）；V2 存在。真 DB 的 `\di` 未在本次驗證、也沒有測試釘住（見其他觀察） |
| P2.5-06 衛生 | ✅ | `* text=auto eol=lf`、`*.stackdump` ignore、compose 讀 `${VAR}`、`.env` ignore＋`.env.example`。⚠️ `.env.example` 缺 `JWT_SECRET` → **F2** |
| P2.5-07 CI | ✅ | push `main`＋PR、Gradle cache、無吞錯；required check＋ruleset。⚠️ 只跑 `test` → **F6** |

---

## 📋 與「essential backend skills」清單的對照

| 技能領域 | 狀態 |
|---|---|
| 語言與框架 | ✅ `@Async`＋`TaskDecorator`、filter 順序與 commit 時機、交易隔離等級，都有實作也有測試 |
| 資料庫 | ✅ migration 紀律、時區陷阱、REPEATABLE READ；⏳ **EXPLAIN／複合索引 → F5** |
| API 設計 | ✅ 統計 API 契約以 `jsonPath` 釘住、OpenAPI＋契約分工；⏳ RFC 7807（P4-03） |
| 系統設計 | ✅ 有界 queue＋drop-and-count、cache 版本化；⚠️ **命名空間不變式只守一側 → F1** |
| 資安 | ✅ 擁有權 fail closed、scheme 白名單、actuator 收斂、docs 預設關；❌ **秘密管理 → F2**、**認證端點濫用面 → F3** |
| DevOps | ✅ CI＋ruleset＋JaCoCo；⏳ **CI 品質門檻 → F6**；Docker 在 P4-01/02 |
| Observability | ✅ JSON log＋MDC（含 `@Async`）、probes、自訂 metric；⏳ catch-all 不 log（P4-03）、Redis 軟依賴（B-08） |
| 測試 | ✅ 金字塔＋`RANDOM_PORT` 真 server＋紅燈實驗文化；⏳ **strict stubs → F7** |
| CS 基礎 | ✅ 併發、TOCTOU、時區；⚠️ **邊界算術 → F8** |

---

## 🗄️ Backlog 同步（已寫入 analysis.md 與 PROJECT-NOTES）

- **新增 Phase 3.5 Hardening Sprint**（排在 Phase 4 之前）：P3.5-01（§F1）～ P3.5-08（§F8）。
  建議順序：**P3.5-01 → P3.5-02**（P4-02 之前必修）→ 其餘可與 Phase 4 穿插；P3.5-06（CI 改跑 `check`）最小，適合當暖身
- **§F9 掛到 P4-04**（P4-04 任務描述已附註），不另開任務
- PROJECT-NOTES：原本「未登記為任務」的三條（JWT fallback、MockitoExtension、CI 只跑 `test`）已改指向 P3.5-02／07／06；
  `findByShortCode` 改名 TODO 改指向 P4-04 §F9；alias 命名空間那條改寫為 §F1（原本的「低機率 race」評估低估了問題）
- 既有 Backlog（B-01～B-08）不變；B-08 註記與 §F8 的關係（降級會蓋掉、不是修好）

---

*此報告由 Claude（Opus 5.5）以 `phase-review` skill 產出，格式沿用 `docs/code-review-2026-07-08.md`：位置／問題／為什麼重要／教學切入問題／修法方向／驗收標準。*
