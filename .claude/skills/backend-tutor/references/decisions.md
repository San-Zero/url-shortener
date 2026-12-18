# 架構決策

> `PROJECT-NOTES.md` 的一部分。不要整份讀：在 repo 根目錄跑 `bash .claude/skills/backend-tutor/find-notes.sh '<任務編號或類別名>'`，只讀相關條目。
> 維護規則：一個決策一個頂層 bullet；過時就地更新、錯誤就刪除。

## 架構決策（已定案——教學時可以討論 trade-off，但不要推翻）

- **ID 生成：** 先 `SELECT nextval('urls_id_seq')` 拿 ID → Base62 encode → 單次 INSERT。
  無碰撞、跨實例 race-free、code 最短。完整的替代方案比較在 `README.md`（面試等級素材，值得反覆引用）
- **六角架構：** `domain`（model + port，零 Spring 依賴）→ `application`（service + dto）→
  `infrastructure`（JPA adapter、Redis、security）→ `interfaces`（REST controller）
- **快取：** write-on-read（cache-aside），key 為 `url:v2:{code}`（P3-01 起；`{code}` 是使用者傳入的 short code 或 alias），
  value 為 JSON `{"id","originalUrl"}`，TTL = min(URL 剩餘壽命, `cache.ttl` 預設 12h)。決策細節見下方「§F8 決策」。
  P3.6-03 起 `cache.ttl` 由 `CacheProperties`（`Duration`、`@DurationMin(seconds = 1)`）在啟動時驗證——下限是 1 **秒**因為有期限分支用 `toSeconds()`；
  有期限分支的 `if (ttl < 1)` 仍要留（守的是執行期的剩餘壽命，不是設定值）
- **JWT 設定分兩處讀（P4.5-06，2026-11-16，學習者拍板選 A；`659894e`）：** `jwt.expiration` 搬進 `JwtProperties`（`Duration`、啟動時驗證）；**`jwt.secret` 留在 `@Value`**——`@Value` 經 `PropertySourcesPlaceholderConfigurer`（`ignoreUnresolvablePlaceholders = false`）找不到 `JWT_SECRET` 就丟例外，`@ConfigurationProperties` 的 `Binder` 寫死 `true`、保留字面值（Boot 3.5.16／Spring 6.2.19 bytecode 確認）。
  學習者理由：「能接受 jwt 設定分兩處讀取；secret 這類從環境變數讀的值比較特別」，並要求在程式碼加註解說明。被否決：B（兩個都搬＋`@NotBlank`／`@Size(min = 32)`／擋 `${` 的 `@Pattern`——把框架給的防線換成自己寫的 regex）、C（都留 `@Value`＋`@PostConstruct` 手動 `if`）。
  `@Value` 只擋「沒設」；空字串、太短由 jjwt `hmacShaKeyFor` 的 ≥ 32 bytes 擋。前提：yaml 的 `${JWT_SECRET}` 永遠不加預設值（P3.5-02）
  **下限 `@DurationMin(minutes = 5)`（學習者拍板，理由「照 Keycloak 預設」）：** 擋 `0`／負數／無單位的 `15`／`900`／`3600`／`86400`（後兩者是「以為單位是秒」）。Keycloak 的 5 分鐘是 access token 預設值、AWS Cognito 的 5 分鐘是允許範圍的下限。代價（導師補）：不能設短於 5 分鐘；單元測試直接 `new` record 不經綁定驗證，不受影響。
  **上限 `@DurationMax(hours = 1)`（學習者拍板，理由「最多只能被盜用 1 小時」）：** B-01 之前沒有登出／作廢，上限＝偷來的 token 最大可用時間；擋 `15h`／`1d`／`150m`。代價：B-01 之前登入最多維持 1 小時。**B-01 只能收緊、不能放寬**（長時間登入改由 refresh token 負責）。被否決：不設上限、`hours = 24`（`15h` 擋不住）。
  **注入方式 B（學習者拍板）：** `JwtTokenProvider(@Value("${jwt.secret}") String secret, JwtProperties jwtProperties)`，在建構子算 `secretKey`、欄位 `final`、拿掉 `@PostConstruct init()`；
  理由「和其他 Properties 統一（`RedisCacheService`、`RateLimitFilter` 都從建構子拿）」。被否決：A（`@Autowired` 欄位，測試繼續靠 `ReflectionTestUtils` 的字串欄位名）、C（混兩種注入）。
  `@EnableConfigurationProperties` 加在 `SecurityConfig`（與 `RateLimitProperties` 並列）；建構子上方的兩行註解說明 secret 為什麼不搬（學習者要求）。
  record 上的 `@DurationMin`／`@DurationMax` 只在綁定時檢查：單元測試直接 `new JwtProperties(...)` 不受限，規則本身由 `JwtPropertiesTest`（`ApplicationContextRunner`）守。
- **Redirect 用 302 not 301：** 保留未來統計每次點擊的可能（301 會被瀏覽器快取、跳過 server）
- **Alias 與 shortCode 共用查詢命名空間：** 建立時查兩欄（`existsByCustomAlias || existsByShortCode`），
  redirect 先查 `short_code` 再查 `custom_alias`
- **命名空間不變式（P3.5-01，2026-10-16 定案，學習者選 A；commit `918921a`）：** 精確的寫法是「同一字串不可指向兩個**不同**的 URL」。
  跨欄**沒有** DB constraint → **兩條寫入路徑都查另一欄**：建 alias 時查 `short_code`；產碼迴圈 `while (isTaken(code))`，
  `isTaken = RESERVED.contains(code) || existsByCustomAlias(code)`。同一列自己撞自己（alias = 自己的 short_code）擋不到也無害。
  **明文接受的剩餘 race：**「建立 alias V」與「序列剛好產生 V」同時進行 → READ COMMITTED 下兩邊都看不到對方 → 兩筆都 commit，
  alias 擁有者受害（`short_code` 先查）。接受理由：需要時間（~5 ms 視窗）與值同時巧合、無法刻意觸發（攻擊者不知道受害者未送出的 alias）、
  受害者第一次點就發現。**升級成登記表（方案 B：`codes(code PRIMARY KEY)`，兩路徑同交易寫入，注意 transaction poisoning → `ON CONFLICT DO NOTHING`）
  的觸發條件：出現第三條寫入路徑（例如可修改 alias；P4-04 已定案：停用的 code 永不釋放，不構成觸發），或偵測查詢找到碰撞。**
  偵測查詢：`SELECT ... FROM urls a JOIN urls s ON s.short_code = a.custom_alias WHERE a.id <> s.id`（dev DB 2026-10-16：0 筆）。
  未選 C（alias 須含非 Base62 字元＋`CHECK`）：犧牲命名自由且對既有 alias 是 breaking change。「改成先查 alias」不是修法（受害者換人）。
  守門測試：`GeneratedCodeAliasCollisionIntegrationTest`（真序列：偷看 `n = nextId()`、alias = `Base62(n+2)`；**不可用 `setval` 往回撥**——
  序列不 rollback＋共用容器 → 其他 class 撞 PK、依執行順序 flaky）＋`UrlServiceTest.generateShortUrl_shouldTakeNextId_whenEncodedCodeIsExistingAlias`
  （stub 只能寫 `"go"`；`anyString()` → 迴圈永不停）
- **Security filter 的註冊方式（2026-08-23 定案）：** 現況 `RateLimitFilter` 與 `JwtAuthenticationFilter`
  都是 `new` 出來的、不是 bean——這是最簡單的防雙重註冊做法，但**代價是拿不到 Spring lifecycle callback**
  （`@PostConstruct` / `@PreDestroy` / `DisposableBean` 全部不會觸發）。
  **切換觸發條件：做 B-02（Redis-backed bucket）時改成 bean 化**——屆時會注入 `ProxyManager` / Lettuce
  connection，那是有生命週期、需要關閉的資源。做法是官方文件那一段（Spring Boot how-to
  "Disable Registration of a Servlet or Filter"）：`@Bean` 產生 filter **＋** 另一個
  `FilterRegistrationBean` 設 `setEnabled(false)`。
  ⚠️ **兩者是互補不是二選一。** 網路文章常見的錯誤說法是「`@Bean` 宣告具體型別就不會被自動註冊，
  只有 `@Component` 才會」——**假的**。`ServletContextInitializerBeans.addAdaptableBeans` 呼叫
  `getOrderedBeansOfType(beanFactory, Filter.class, ...)` → `beanFactory.getBeanNamesForType(type,...)`，
  **純粹按型別挑，跟用哪個 annotation 產生無關**。只要它是 `Filter` 型別的 bean 就會被掛到 `/*`。
  **切換前應先做的事：把 bucket 管理抽成 `RateLimiter` port**（介面在 application/domain，
  `InMemory*` / `Redis*` 實作在 infrastructure，同 `UrlRepository` 模式）。這樣 filter 永遠只有一個依賴，
  「constructor 汙染」的問題根本不會發生，B-02 也變成換一個 bean 而已。
- **認證端點限流與時序列舉（P3.5-03，2026-10-18 課中定案，學習者拍板；2026-10-22 實作完成，筆記 `P3.5-03-auth-rate-limiting.md`）：**
  ① **一個 `RateLimitFilter` 帶 `List<Policy>`**（`login`、`register`、`generate-short-code` 三條，`findFirst` ＝ 優先序），
  **bucket key ＝ `policy.name() + ":" + clientIp`**（決策 1 = B：各自獨立、key = IP）。不用三個 filter（非 bean 的 `OncePerRequestFilter`
  共用 class-name attribute，matcher 重疊時後者靜默跳過）；不用 `HashMap`（查找是逐一 match，hash 用不到、失去順序）；
  不把找到的 `Policy` 存欄位（singleton 被所有執行緒共用）。key 少了規則名 → 額度共用，而且**第一個請求決定 bucket 的設定**。
  ② 額度（`RateLimitProperties`，`rate-limit.*`）：**login capacity 5、每分鐘補 1**（≈ 1445 次/天/IP、≈ 0.0045 核心）；
  **register capacity 30、每 10 分鐘補 1**（30 人教室不用等；攻擊者第一天 174 個帳號；爆量 ≈ 8 核心秒）；`POST /api/urls` 10、每 6 秒補 1。
  capacity 管爆量、refill 管長期。`@DefaultValue` **必須等於 YAML 的決策值**（第一版不一致 → 刪掉 YAML 一行就靜默放寬 10 倍）。
  ③ **時序列舉：防（決策 4 = B）。** `UserService` 建構時 `passwordEncoder.encode("dummy")` 一次存 `final` 欄位；`login` 兩條路徑共用
  **同一個** `matches`（`orElse(dummyPasswordHash)`）；`optionalUser.isEmpty() ||` 是承重的（dummy 明文公開 → 少了它是 500 vs 401 的列舉 oracle）。
  學習者的理由（優於導師原本推薦的「不防」）：register 的 409 仍洩漏，但 login 額度約為 register 的 8 倍（1445 vs 174 次/天）→ login 是較快的列舉通道。
  **caveats：** B 不消除列舉（409 仍在）；**B 依賴限流先上**——沒有限流，查無此人路徑就是不需帳號的 CPU 放大器（commit 順序：限流 → dummy hash）。
  守門：`UserServiceTest.login_unknownEmail_throws_andStillRunsBcrypt`（時間差本身不測）。
  ④ **明文接受：** 分散式攻擊（多 IP 打一個帳號；email key ＝ 帳號鎖定 DoS → CAPTCHA／MFA／WAF 的範疇）、弱密碼（每天 1445 次足夠試完常見清單 → 密碼政策）、
  登入成功也扣 token、NAT 鄰居共用額度、多 instance 額度 × N（B-02）。**降低 BCrypt cost 不是解法**（攻擊者提高頻率吃回來，離線破解變快）
- **唯一性競態處理模式：** 先 exists 檢查（friendly error）+ DB unique constraint 兜底
  （捕 `DataIntegrityViolationException` 轉 `DuplicateAliasException`；P3.5-04 起 `UserService.register` 同樣轉 `DuplicateEmailException`）——這是本專案的標準做法。
  **前提：** INSERT 一定要在 try 裡送出（adapter 用 `saveAndFlush`），而且「現實上會撞的約束只剩那一個」（DTO 驗證對齊 schema）
- **註冊唯一性與 email 大小寫（P3.5-04，2026-10-23 課中定案，學習者拍板；2026-10-24 實作完成，commits `8acbbdc`、`c90551e`、`7ef284a`，
  筆記 `P3.5-04-registration-uniqueness-and-email-case.md`）：**
  ① `register` 包 `save` → catch `DataIntegrityViolationException` → `DuplicateEmailException`（409）。**`DataIntegrityViolationException` 是家族不是「重複」**：
  Spring 6.2.16 `HibernateJpaDialect:292-297` 把 Hibernate 的 `ConstraintViolationException`（UNIQUE/FK/NOT NULL/CHECK）**和 `DataException`**（如 `22001` 字串過長）
  都翻成它。`@Email`（HV 8.0.3：local ≤ 64、domain ≤ 255 → 最長 320）對不上 `VARCHAR(255)` → 256–320 字元的 email 會被無條件 catch 誤標成 409「已被使用」
  → **`RegisterRequest.email` 加 `@Size(max = 255)`**，之後 INSERT 的現實失敗只剩 email 唯一性，無條件翻譯才押得起（同 `UrlService` 的 `alias != null` 分支推理：只翻譯能解釋的例外；
  該分支本身也是押寶——有 alias 時 FK／short_code 違反也會被標成 409，精確化＝看 constraint name，P4-03 課中拆成 **B-10**）。
  ② **flush 時機（選 A）：** `UserEntity` 是 `IDENTITY` → 交易中 `persist` 立刻 INSERT（Hibernate 6.6.42 `AbstractSaveEventListener:132-135`），所以 `save` 在 try 裡就會丟；
  `UrlEntity` 手動給 id → Spring Data `isNew` 為 false → `merge` → INSERT 延到 commit（`register`／`generateShortUrl` return 之後，try 已結束）→ 所以要 `saveAndFlush`。
  學習者選 **`JpaUserRepositoryAdapter.save` 改 `saveAndFlush` ＋ 註解**（不再依賴 id 策略；兩個 adapter 的 `save` 同契約：約束違反在呼叫當下丟出），不加整合測試。
  ⚠️ 在 `IDENTITY` 下 `saveAndFlush` 與 `save` 行為完全相同 → 看起來多餘、易被「順手清掉」→ 註解是承重的。單元測試（mock port 丟例外）**測不到** flush 時機。
  ③ **大小寫（選 B）：** service 正規化（`toLowerCase(Locale.ROOT)`——土耳其 locale 的 `I` → `ı`）＋ 新 migration 的 `lower(email)` unique index 兜底。
  正規化放 **`UserService`**（不放 DTO：B-07 OAuth 的 email 不經過 `RegisterRequest`；不做 `Email` value object：改動面太大）。
  不用 `CHECK (email = lower(email))`：忘了正規化的路徑會撞 CHECK → 被 ① 的 catch 誤標 409。不用 `findByEmailIgnoreCase`：Spring Data JPA 3.5.9 `JpaQueryCreator:362`
  產生 `upper(...)`，用不到 `lower(email)` 的 expression index。Gmail 的 `.`／`+tag` 不折疊（單一供應商規則）。
  migration 必須先把既有資料轉小寫（否則 service 改小寫查詢後，既有混合大小寫帳號登不進去），轉之前先跑
  `SELECT lower(email), count(*) FROM users GROUP BY 1 HAVING count(*) > 1`（有重複 → UPDATE 撞 UNIQUE）。這個 migration 佔掉 `V3` → P3.5-05 順延 `V4`
  ④ **實作（`V3__case_insensitive_email.sql`）：** `UPDATE ... WHERE email <> lower(email)` 先轉、再 `CREATE UNIQUE INDEX uq_users_email_lower ON users (lower(email))`；
  保留 `users_email_key`（derived query 的 `email = ?` 只用得到它）。守門：`UserEmailUniquenessIntegrationTest`（繞過 service 直接存兩種大小寫，**斷言訊息含約束名**——
  只斷言例外型別會被 NOT NULL 等家族成員騙綠）。**沒有測試釘住：** adapter 的 `saveAndFlush`、`@Size(max = 255)`、`Locale.ROOT`（學習者跳過可選測試）。
  dev DB 2026-10-24：大小寫重複 0、混合大小寫 0，V3 待下次 `bootRun` 套用
- **`click_events` 複合索引（P3.5-05，2026-10-25 課中定案，學習者拍板；同日實作完成，commit `02b31b1`，筆記 `P3.5-05-composite-index-and-explain.md`）：**
  `V4` 建 `idx_click_events_url_id_clicked_at (url_id, clicked_at)`（等值欄在前、範圍欄在後）。守門：`MigrationIntegrationTest.clickEvents_shouldHaveIndexOnUrlIdThenClickedAt`
  （`pg_indexes.indexdef` `endsWith("USING btree (url_id, clicked_at)")`——`indexdef` 是 `pg_get_indexdef` 重新產生的正規化 SQL，不是 migration 原文；
  用 `anySatisfy`：`allSatisfy` 對空 list 空真通過，表名打錯會永遠綠；不在測試跑 EXPLAIN：空表上 planner 選 Seq Scan）。
  ① **刪掉舊的 `idx_click_events_url_id`（選 A）**：leftmost prefix 接手 `countByUrlId` 與 FK `ON DELETE CASCADE`（內部即 `DELETE ... WHERE url_id = ?`）；
  同一個 migration **先建後刪**；migration 註解寫明「CASCADE 靠這個索引的前綴」（危險改動＝日後改成 rollup 時把「統計專用」索引清掉）。
  代價實測（拋棄式 PG 16，199 萬列）：舊索引 12 MB（PG 13+ B-tree 去重）→ 複合索引 60 MB；heap 99 MB。
  ② **普通 `CREATE INDEX`＋`DROP INDEX`、不用 `CONCURRENTLY`（選 A）**：Flyway 在 Tomcat 收請求前執行＋單一 instance → 擋寫入時沒有人在寫；保留交易的全有全無。
  Flyway 11.7.2 查證：`PostgreSQLParser:37,114` 自動把 `CREATE/DROP INDEX CONCURRENTLY` 標成非交易；同檔混用交易／非交易 statement → `ParserSqlScript:88-91`
  丟 `Detected both transactional and non-transactional statements`（除非 `spring.flyway.mixed`）；全用 CONCURRENTLY → 整檔無交易、失敗留下 `INVALID` 索引要手動清。
  **改用 `CONCURRENTLY` 的觸發條件：migration 執行時有舊 instance 仍在服務（rolling／blue-green deploy），或表大到建索引要數分鐘。**
  實測 plan（同一份資料：熱門 URL 100 萬＋99 個 URL 各 1 萬）：before 熱門 → `Parallel Seq Scan`（12,750 buffers、44 ms），冷門 → `Index Scan` ＋ `Filter`（Rows Removed 9,807、6,319 buffers）；
  after 兩者皆 `Index Only Scan`、`Heap Fetches: 0`（熱門 81 buffers／4.5 ms，冷門 5 buffers／0.08 ms）。讀 plan 地雷：`Parallel` 節點的 rows 是**每個 worker** 的數字，要乘 `loops`
- **點擊統計（P3-02，2026-10-07 定案，學習者拍板）：**
  ① **以 UTC 切天**（選項 A；B 業務時區、C 請求帶 `?tz=` 的代價見筆記 §3）——SQL 明寫 `AT TIME ZONE 'UTC'`、
  邊界以 `Instant` 傳入、`AnalyticsService` 用注入的 `Clock`（`ClockConfig` → `Clock.systemUTC()`）並以
  `LocalDate.ofInstant(clock.instant(), UTC)` 取今天。升級成 C 只要加選填 `?tz=`（預設 UTC，不破壞相容）。
  ② 總數 = 全部歷史（衍生查詢 `countByUrlId`）；每日 = 近 7 天含今天，**DB 聚合、Java 補零**。
  ③ 兩條查詢包在 `@Transactional(readOnly = true, isolation = REPEATABLE_READ)`——防「總數 < 每日加總」的自相矛盾。
  ④ stats 用 `UrlService.findByCodeIncludingExpired`（不走 cache、不擋過期）；cache 版本缺 `userId` 且會擋過期。
  ⑤ **只有擁有者能看**：`Url.isOwnedBy`（`userId != null && userId.equals(this.userId)`，預設拒絕）；
  請求者找不到與不是擁有者都丟 `UrlAccessDeniedException`（同一句訊息）→ 403；code 不存在 → 404。
  選 403 而非 404 的前提：公開的 redirect 本來就洩漏 code 是否存在——做 B-06 ＋私人連結時要重新評估
- **統計 API 契約（P3-03，2026-10-08 定案，學習者拍板）：** `GET /api/urls/{code}/stats` → 200
  `{"allTimeClicks", "daily": {"timezone", "buckets": [{"date", "clicks"}]}}`。獨立 `AnalyticsController`（與 `UrlController` 共用前綴）；
  `{code}` **不加** regex（加了會讓不符合的 code 經 `NoResourceFoundException` → catch-all 變 500）。
  `timezone` 放 `daily` 裡（只影響每日資料；選項 B 巢狀，不攤平、不放每筆）；`buckets` 呼應「bucketed in UTC」，別把 7 寫進名字。
  `clicks` 用 `long`。DTO 維持 Lombok class（學習者沒改 record）。
  **時區兩個來源（選 B）：** `AnalyticsService.TIMEZONE = ZoneId.of("UTC")`（**不是 `ZoneOffset.UTC`——Jackson 輸出 `"Z"`**，2.19.4 實測）
  ＋ SQL `AT TIME ZONE 'UTC'`，靠測試（`AnalyticsServiceTest` timezone 斷言、`ClickEventRepositoryIntegrationTest`）與兩處互指註解守住；
  擋不住「刻意改一邊連測試一起改」。做 `?tz=` 時升級成 A（時區當 SQL 參數）。
  best-effort 延遲／UTC 切天 → P3-06 Swagger 文件。`SecurityRoutingIntegrationTest` 三個角色：前綴 401（守未來端點）、
  stats 401（4a，不證明端點存在）、stats 200（4b，唯一證明 JWT principal name ＝ service 要的 email）
- **結構化日誌（P3-04，2026-10-08 課中定案，學習者拍板；2026-10-09 實作完成，筆記 `P3-04-structured-logging-and-mdc.md`）：**
  ① 用 **Boot 3.4+ 內建** `logging.structured.format.console: logstash`（零依賴；3.5.11 `LoggingSystemProperty:93,99` 查證），
  不用 `logstash-logback-encoder`（roadmap 寫「Logback」是 3.4 之前的寫法）。logstash formatter 會把 MDC 與 SLF4J 2
  `addKeyValue` 攤平成頂層欄位（`LogstashStructuredLogFormatter:51,70-71`）。
  ② **預設 JSON、`dev` profile 退回純文字**（選項 C：忘了啟用 profile 時壞在本機、立即可見；反之壞在正式環境、事故時才發現）。
  關閉要寫 `console: ""`——判斷是 `StringUtils.hasLength`（`DefaultLogbackConfiguration:167-168`）。
  `org.hibernate.SQL` / `org.hibernate.orm.jdbc.bind` 一併搬進 `application-dev.yaml`（PII TODO 的觸發條件「拆 profile」已成立）。
  ③ `requestId` 放**最外層 servlet filter**（security chain `-100` 之前）——401/429 在 security chain 內就回應，interceptor/controller 拿不到；
  `userId` 最早只能在 `JwtAuthenticationFilter` 之後 put。兩個 key 誕生時間不同，別混成一個位置（學習者首答「驗證與限流之後」）。
  ④ **`requestId` 一律自己產生（選項 A），不吃 client 的 `X-Request-Id`**；回應 header 帶回 `X-Request-Id`。
  ~~升級觸發：P4 加 Nginx 時改成信任 proxy 傳來的值~~ → **P4-06 重新決定（2026-11-07，學習者選 C）：app 照舊自己產生，nginx 用 `$upstream_http_x_request_id` 記進 access log**（id 往外流、不用信任外來 header）；「nginx 產生、app 採用」登記為 **B-12**（觸發：第二個服務）
  ⑤ MDC 底層是 Logback 1.5.32 `LogbackMDCAdapter:47` 的普通 `ThreadLocal`（非 Inheritable）；清理必須在 `finally`
  ⑥ **MDC 生命週期由最外層 `RequestIdFilter` 的 `finally { MDC.clear(); }` 統一負責**（選項 B：結構兜底、不靠每個 put 的人記得 remove）；
  內層只 put。`clear()` 依賴「我在最外層」→ 註解寫在 `clear()` 那行；`JwtAuthenticationFilter` 的 put 旁也註明「不需要 remove」
  （兩段都是擋「好心修正」的註解）。較小範圍（service 內）的 put 仍用 `MDC.putCloseable`
  ⑦ **`userId` = JWT 新增的 `userId` claim**（常數 `USER_ID_CLAIM`；`generateToken(String email, long userId)`；
  b2：登入時 `UserService.login` 已有 `User`；不在 filter 查 DB、不記 email 這種 PII）。
  舊 token 無此 claim → jjwt 0.12.6 `DefaultClaims.get(name, Long.class)` 回 `null`（`:113-115`；Integer→Long 自動轉 `:131-134`，
  強制轉型 `(Long)` 會 `ClassCastException`）→ **不放 `userId`、認證照常**（可觀測性 fail open；對比 `isOwnedBy` fail closed）。
  put 在 `setAuthentication` 之後。學習者首答「離峰升級＋強制全部重新登入」——已糾正
  ⑧ `@Async` 傳遞 MDC：`TaskDecorator` bean（Boot 3.5.11 `TaskExecutorConfigurations:96,137` 自動套用唯一的 bean；
  `decorate()` 在**呼叫端執行緒**執行，spring-context 6.2.16 `ThreadPoolTaskExecutor:288-295`）。rejection handler 的 WARN 本來就在 request 執行緒 → 已帶 `requestId`
  ⑨ **測試地雷：** Tomcat 10.1.52 `Response.setHeader` 在 committed 後**靜默忽略**（`Response.java:1214-1216`）；
  spring-test 6.2.16 `MockHttpServletResponse.setHeader`（`:688-695`）**不檢查 committed** → 「header 設在 finally」的 bug MockMvc 永遠綠，
  只有 `RANDOM_PORT` 真 Tomcat 測得到（專案在 P3-04 前沒有任何 `RANDOM_PORT` 測試）。
  ⚠️ **更正導師預測（2026-10-09，scratch 副本實測）：沒有 body 的回應在 chain 內不會 commit。** spring-web 6.2.16
  `ServletServerHttpResponse.flush()`（`:102-107`）只 `writeHeaders()`，**寫過 body 才 `flushBuffer()`**——
  `HttpEntityMethodProcessor:265` 的 "headers are flushed" 指寫進 servlet response 物件、不是送上網路。
  所以 302（`ResponseEntity<Void>`）與 401（entry point 只 setStatus）把 `setHeader` 放 finally **照樣送得出去**，
  只有**帶 body** 的回應（例：`GET /doesNotExist123` → `GlobalExceptionHandler` 的 404 JSON）會讓 header 消失（實測 `header=null`）。
  → `RequestIdHeaderIntegrationTest` 必須有一個帶 body 的案例才守得住「setHeader 在 chain 之前」
  ⑩ **`dev` 純文字格式預設看不到 MDC**：Boot 預設 console pattern 只留了 `${LOG_CORRELATION_PATTERN:-}` 插槽
  （`DefaultLogbackConfiguration:65`）→ `application-dev.yaml` 設 `logging.pattern.correlation: "[%X{requestId:-}] [%X{userId:-}] "`
  （`LoggingSystemProperty:114`）。預設 pattern 結尾是 `%m%n`，**不印 SLF4J key-value**
  ⑪ **欄位化的 log：** `RedisCacheService` 的 unreadable WARN 用 `log.atWarn()...addKeyValue("cacheKey", key)`，**key 同時留在 message**
  （因為 ⑩：dev 看不到 key-value）。欄位名（`requestId`、`userId`、`cacheKey`，camelCase）是對 log 平台的契約，
  由 `StructuredLoggingIntegrationTest`（`OutputCaptureExtension`＋`readTree`）釘住；它的 annotation 與 `RequestIdHeaderIntegrationTest`
  相同以重用 Spring context。`cacheKey`／`requestId` 是高基數值，在 Loki 不能當 label
  ⑫ **`@Async` 的兩層測試：** `AsyncConfigTest`（U，邏輯：submit 時快照、同一條執行緒的下一個任務看到空 MDC）＋
  `AsyncExecutorConfigIntegrationTest.appTaskExecutor_shouldPropagateCallerMdcToWorkerThread`（接線：多一個 `TaskDecorator` bean 就靜默失效）
- 🔴 **Mockito 地雷（P3-04 查證，mockito-core 5.17.0）：未 stub 的方法若回傳「包裝型別」（`Long`/`Integer`/`Boolean`），回 `0L`/`0`/`false`，不是 `null`**
  （`ReturnsEmptyValues:107-108` → `Primitives:81`）。要測 null 分支時**必須明確 stub `thenReturn(null)`**，
  否則 mock 回 `0L`、null 分支根本沒被執行、測試照綠。與 `Optional` 回 `empty()`、物件回 `null` 是三種不同預設。
  P3-04 的 `JwtAuthenticationFilterTest` 改用**真的 `JwtTokenProvider`**＋真的舊格式 token（學習者自己的選擇，比導師建議的 mock 好）避開了它；
  便宜、確定、無 I/O 的協作者不需要 mock
- 🔴 **Mockito 地雷（P3.5-03）：`@InjectMocks` 在 `openMocks` 時就呼叫 constructor——早於測試方法裡的任何 `when`。**
  constructor 裡呼叫了依賴（例：`UserService` 建構時 `passwordEncoder.encode(...)`）→ 拿到的是未 stub 的預設值（`null`）。
  要測那個值的測試必須**先 stub、再自己 `new`**。這種錯在 mock 上常常照樣綠（mock 對 `null` 參數一樣回預設值），換成真物件才出事
  （P3.5-07 起 `UserServiceTest` 改在 `setUp` 手動 `new`——時間點一樣早於 `when`，地雷仍在）
- 🔴 **Mockito 地雷（P3.5-07 查證，mockito-core／mockito-junit-jupiter 5.17.0，原始碼＋scratch 實測）：**
  ① **strict 來自 session，不是 `@Mock`**：`MockitoExtension.beforeEach` 早於 `@BeforeEach`、`startMocking()` 註冊 `UniversalTestListener` →
  session 期間 `mock(...)` 建的 mock 也是 strict；`MockitoAnnotations.openMocks` **不開 session → 不是 strict**（實測：錯 stub 照綠）。
  選 `@Mock` 的理由是忘了 extension 時欄位 `null` → NPE（大聲），`mock()` 則默默退回 lenient
  ② `PotentialStubbingProblem` 只在「找不到相符 stub，且有**同名、還沒用過**、寫在**別的原始檔**的 stub」時於呼叫當下丟出
  （`DefaultStubbingLookupListener.potentialArgMismatches`）→ 先命中 `"go"` 再問 `"gp"` 不會誤報；
  `UnnecessaryStubbingException` 在 `afterEach`（`finishMocking`）才丟，`setUp` 裡的 stub 也算——`RedisCacheService.set` 的過期分支只呼叫 `delete`、不碰 `opsForValue()`
  ③ strict 抓「寫錯／沒用到」的 stub，抓不到「忘了寫」的 stub——包裝型別回 `0L` 的地雷在 strict 下仍在
  ④ `@InjectMocks` 的 constructor injection 對找不到 mock 的參數**塞 `null`、不報錯**（`ConstructorInjection.SimpleArgumentResolver`）→ 真 `Clock`／`ObjectMapper` 給不了
  ⑤ controller 的 `@MockitoBean` 不是 strict：spring-test 6.2.16 沒有設定 `@MockitoBean` strictness 的 annotation（jar 內容已查）
- **Docker image（P4-01，2026-10-29 – 10-30，commit `54c4ef8`，筆記 `P4-01-dockerfile-multi-stage.md`）：** `backend/Dockerfile`＋`backend/.dockerignore`（`build`、`.gradle`）。
  ① **build context＝`backend/`**（`.env` 在根目錄、物理上進不了 image；容器裡沒有 `../.git` → `installGitHooks` SKIPPED，實測）。
  ② build stage `eclipse-temurin:21-jdk`：建置檔先 `COPY`、`src` 後 `COPY`；**只跑 `bootJar`**（`build` 會跑整合測試，`RUN` 裡沒有 Docker daemon → 失敗；測試是 CI 的責任）；
  Gradle 快取用 **BuildKit cache mount** `--mount=type=cache,target=/root/.gradle`（**不要**改回 `./gradlew dependencies` 預熱：它只下載 POM，`--offline` 實測 `bootJar` 失敗）。
  ③ `extract --layers --launcher` → runtime 4 行 `COPY --from`（`dependencies` 74.9 MB → `spring-boot-loader` → `snapshot-dependencies` → `application` 541 kB）；
  `ENTRYPOINT ["java", "org.springframework.boot.loader.launch.JarLauncher"]`（Boot 3.2+ 套件；exec form → `java` 是 PID 1 → `docker stop` exit 143＋優雅關閉）。
  ④ **`build/libs/*.jar`（學習者選 A）**：只能配 `bootJar`（`assemble`／`build` 多產生 `-plain.jar` → `no main manifest attribute`，build 時大聲失敗）；註解在 `bootJar` 那一行。
  ⑤ runtime `eclipse-temurin:21-jre`（**學習者決定不換 alpine**：base 只下載一次、平常部署只傳 541 kB；套件裡沒有 `.so`；重評：頻繁冷啟動或磁碟吃緊）。
  ⑥ 自建系統使用者 `app`（base 內建的 `ubuntu` uid 1000 在 `sudo`／`adm` 群組）；**`COPY` 不加 `--chown`**——程式檔屬於 root、`app` 只能讀（實測 `Permission denied`）；
  加 `--chown=app:app` 是倒退。⑦ `ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75"`（預設 25% → `-m 1g` 只有 256 MB；JVM 自己讀、不需要 shell）。
  大小：599 MB／182 MB（壓縮）vs 單階段 1.71 GB／589 MB。**image 裡有 `/usr/bin/curl`**（P4-02 healthcheck 可用）
- **Compose（P4-02，2026-10-30 – 10-31，commit `d567f62`，筆記 `P4-02-compose-health-checks-and-env.md`）：**
  ① **主機名（學習者選 A）：** `application.yaml` 用 `${DB_HOST:localhost}`、`${REDIS_HOST:localhost}`；compose 寫死 `DB_HOST: postgres`、`REDIS_HOST: redis`，
  **不放 `.env`**（`bootRun` 的 `set -a; source ../.env` 會 export `DB_HOST=postgres` → `UnknownHostException`）。不選整條 `SPRING_DATASOURCE_URL`（URL 兩份；yaml 日後加參數，容器裡安靜失效）。
  🔴 **Redis 主機設錯不會啟動失敗：** spring-data-redis 3.5.9 `LettuceConnectionFactory:130,951`（`eagerInitialization` 預設 `false`，Boot 3.5.11 沒打開）→ 啟動成功、
  `/readyz` UP（healthy）、redirect 500、8081 整體 `DOWN`（6g 實測）。**拿掉預設值也沒用**：Boot binder `PropertySourcesPlaceholdersResolver:51-53` 的 ignoreUnresolvable＝`true`
  → host 是字面 `${REDIS_HOST}`；只有 `@Value` 會 `Could not resolve placeholder`。→ 驗收必須真的打 redirect；根本解是 B-08
  ② **env：** `DB_*`、`JWT_SECRET` 用 `${VAR:?訊息}`——冒號是承重的（`.env.example` 的 `JWT_SECRET=` 是「設了但是空的」，`?` 會放行 `""`）。compose（v5.6.0）**整檔替換後才選服務**
  （scratch `up --dry-run` 實測）→ `docker compose up -d postgres redis` 也要求這些值。沒設的 `${VAR}` → `""`＋`level=warning … Defaulting to a blank string.`。
  `CACHE_TTL` 不傳（空字串會安靜退回 12h）。`docker compose config` 不加 `-q` 會印出密碼與金鑰
  ③ `depends_on` postgres／redis 用 `condition: service_healthy`；healthcheck `["CMD", "curl", "-fsS", "http://localhost:8080/readyz"]`——**沒有 `-f`，503 也是 exit 0**
  （scratch：0 vs 22）；interval 10s／timeout 3s／retries 3／start_period 30s。實測：Spring 4.6 s；冷啟動 `up -d --wait` 13.6 s；postgres、redis 都在 8.2 s healthy
  （`start_period` 內改用 `start_interval`，預設 5 s → postgres 的 `interval: 30s` 沒有拖慢啟動）
  ④ `stop_grace_period: 40s`（`StopTimeout` 40 已驗；閒置 stop 0.6 s、exit 143；graceful log 兩組＝8080、8081 兩個 Tomcat）；`deploy.resources.limits.memory: 1g` → `MaxHeapSize` 805306368；
  `restart: unless-stopped`（導師提議；設定錯誤時會 restart loop）
  ⑤ postgres／redis／app 的 `ports:` 都綁 `127.0.0.1`（修改前 Redis 在區網 IP `192.168.50.40` 回 `+PONG`，修改後 `Connection refused`）；8081 不發布（主機 `000`／exit 28）
  ⑥ `image:`＋`build:` 同時寫：image 已存在 → compose 不會自己 build；改程式碼或 `application.yaml` 要 `--build`，只改 compose 設定 `up -d` 會自動 Recreate
- **錯誤格式（P4-03，2026-10-31 課中定案，學習者拍板；2026-11-02 全部完成，筆記 `P4-03-problem-details-error-contract.md`）：** 全部錯誤改 RFC 9457（取代 7807）Problem Details，`application/problem+json`，用 Spring `ProblemDetail`。
  ① **代碼放 `type`（決策 1 = A，Zalando 規則 176 做法）**：相對 URI、完整路徑、不可解析，`/problems/<kebab-case>`（例 `/problems/duplicate-alias`）； **不加 `code` 擴充欄位**（兩個來源）。
  沒有額外語意的錯誤（Spring 框架例外 404／405／415、500）維持 `about:blank`——RFC §4.2.1：about:blank ＝「除了狀態碼沒有額外語意」，此時 `title` SHOULD ＝ 狀態碼片語。
  未選 B（`about:blank`＋`code`）：409 下有 `DUPLICATE_ALIAS`／`DUPLICATE_EMAIL` 兩種＝額外語意，與 about:blank 定義矛盾。RFC §3.1.1：consumers MUST 以 `type` 為主識別碼；相對 URI 要含完整路徑。
  ② **驗證錯誤 ＝ 擴充欄位 `errors: [{"field", "detail"}]`（決策 2 = B）**：取代 `fields` map。理由：物件陣列可 additive 擴充（日後每條加 `code` 不 breaking），`field` 直接用 `FieldError.getField()` 零轉換。
  未選 C（RFC §3 範例的 `pointer: "#/age"`——RFC 明說是 fictional、未標準化）：DTO 是平的、轉換無收益。排序仍要決定性（P3.6-04：HV 順序隨機）。
  ③ **接受 breaking change（決策 3）**：`frontend/` 仍空，同 P3.6-04 理由；commit 用 `!`＋`BREAKING CHANGE:`。之後任何錯誤契約變更只能 additive 或版本化。
  **進度：Step 1 完成（2026-11-01，commit `9453f9b`）**：`extends ResponseEntityExceptionHandler`、override `handleMethodArgumentNotValid`／`handleHttpMessageNotReadable`（暫時保留舊格式）、
  catch-all 加 `log.error`、`FrameworkExceptionIntegrationTest`（415／404 斷言 `application/problem+json`，擋「刪 catch-all」的假綠）；全套 142 綠。過渡期兩種格式並存（框架例外新、domain 例外舊）。
  **hook 的 `headers` 參數要傳下去**：415 帶 `Accept`（`HttpMediaTypeNotSupportedException.getHeaders()` spring-web `:128-138`），自己組 `ResponseEntity` 忽略它就會掉 header；
  目前兩個 override 忽略它不掉東西——`MethodArgumentNotValidException` 回 `HttpHeaders.EMPTY`、`HttpMessageNotReadable` 收到 `new HttpHeaders()`（`ResponseEntityExceptionHandler:186,195`）。
  ④ **自訂 type 的 `title` ＝ 每個 type 一個固定短語（決策 4 = A，2026-11-01）**，例 `/problems/duplicate-alias` → `"Duplicate Alias"`；RFC §3.1.3：title 描述「種類」、不隨每次變，具體內容放 `detail`。
  未選「不設」：`ProblemDetail.getTitle()` 沒設時回狀態碼片語（spring-web 6.2.16 `ProblemDetail:137-145`）→ 兩個 409 type 同 title、零資訊。
  ⑤ **`HttpMessageNotReadableException` → `/problems/unreadable-body`，title `"Unreadable Request Body"`（決策 5 = B，2026-11-01）**：取代 `MALFORMED_JSON`。
  未選沿用 `malformed-json`：名字只描述三種情況之一；趁這次 breaking 一起改名，之後改名＝再 break 一次。未選 about:blank：會和其他框架 400 混在一起。
  ⑥ **`errors` 排序 ＝ 先 `field` 再 `detail`（null 排最後）（決策 6 = A，2026-11-01）**：同欄位相鄰、全序可寫死 `errors[0]`；`getField()` 不會是 null
  （spring-context 6.2.16 `FieldError:73` `Assert.notNull`）。代價：改訊息文字可能改順序。未選 DTO 宣告順序：`getDeclaredFields()` 規格不保證順序。
  ⑦ **filter 層 401（entry point）／429（`RateLimitFilter`）＝ `about:blank`（決策 7 = A，2026-11-01）**：title 自動是狀態片語、`detail` 固定文字；`WWW-Authenticate`／`Retry-After` 照留，
  body 不加 `retryAfter`（單一來源）。與 login 的 `/problems/invalid-credentials` 仍可區分。規則總結： **舊 `error` code 一對一轉成自訂 type**（`MALFORMED_JSON` 改名 ⑤），
  **從沒有 code 的（框架例外、500、filter 401／429）→ `about:blank`**。決策全數定案。
  **`ErrorResponse` 從「搬家」變「刪除」**：全部改 `ProblemDetail` 後沒人用它；filter 用 spring-web 的 `ProblemDetail`，`infrastructure.security` 不再依賴 `interfaces.rest`。
  刪之前要先改 4 個 controller 的 `@Schema(implementation = ErrorResponse.class)`（共 10 處）→ OpenAPI 更新從 Step 4 提前到 Step 2。
  ⑧ **OpenAPI 錯誤 schema ＝ 文件專用 record（決策 8 = A，2026-11-02）**：`@Schema(implementation = ProblemDetail.class)` 產生 `properties: object`、沒有頂層 `errors`——
  springdoc 用反射讀 getter，看不到 Spring ObjectMapper 上的 `ProblemDetailJacksonMixin`（`@JsonAnyGetter` 攤平）→ 10 處文件都與實際回應不符（scratchpad 實測 springdoc 2.8.17）。
  改用 package-private `ProblemSchema`（`@Schema(name = "Problem")`，5 個標準欄位）／`ValidationProblemSchema`（`"ValidationProblem"`，多 `errors`，內嵌 record `FieldViolation`）：
  3 個 400 用後者、其餘 7 個用前者；`@Content` 要加 `mediaType = APPLICATION_PROBLEM_JSON_VALUE`（沒寫 → `*/*`）。`ApiDocsIntegrationTest` 釘「`ProblemDetail` schema 不存在」＋`errors` 形狀
  （實測：改回 `ProblemDetail.class` 會紅）。未選 `OpenApiCustomizer`：Schema API 難讀、只有 400 有 `errors` 要分開處理；未選只寫 description：breaking change 帶著錯的文件出去。
  代價：文件的 `ValidationProblemSchema.FieldViolation` 與 `GlobalExceptionHandler` 的 `FieldViolation` 是兩份——wire 側 `ValidationErrorIntegrationTest` 釘、doc 側 ApiDocs 測試釘。
  **Step 2 完成（2026-11-02，commit `8c4ca5b`，149 綠）。**
  ⑨ **filter 層（Step 3）＝ 共用 writer 直接寫（決策 9 = A，2026-11-02）**：一個注入 Spring `ObjectMapper` bean 的 writer（例 `ProblemDetailResponseWriter`），
  entry point／403 handler／`RateLimitFilter` 都呼叫它；自己設 `instance`、Content-Type，先設 status／header 再寫 body。
  未選 B（entry point 呼叫 `HandlerExceptionResolver.resolveException(req, rsp, null, ex)` 交給 `GlobalExceptionHandler`）：security 依賴 MVC 內部 bean、
  在 `DispatcherServlet` 外以 handler＝null 呼叫是冷門路徑、429 的自訂例外會讓 `interfaces.rest` import `infrastructure.security`（反向依賴）；決策 7 已讓三者都是固定內容，集中的好處小。
  **filter 層 403 現況（2026-11-02 scratchpad 實測：暫加 `hasRole("ADMIN")` 規則、帶有效 JWT、RANDOM_PORT、Security TRACE log）**：結果**看 HTTP method**——
  `GET` → **403＋Boot 預設錯誤 JSON** `{"timestamp","status","error","path"}`（`BasicErrorController`）；`POST` → **401＋`WWW-Authenticate: Bearer`、空 body**（真正的 403 被說成「token 無效」）。
  機制：`AccessDeniedHandlerImpl:61` `sendError(403)` → error dispatch **沿用原 method**；error dispatch 上 `JwtAuthenticationFilter` 不跑（`OncePerRequestFilter` 預設 skip error dispatch）
  → log 顯示 `Null authentication` → 匿名。`GET /error` 符合轉址規則 `GET /{shortCode:[a-zA-Z0-9_-]+}` → permitAll（`error` 因此在 `UrlService.RESERVED`）→ 放行；
  `POST /error` 沒有 permitAll → 匿名被擋 → entry point 401（＝ Step 1 第一題同一條路）。`AuthorizationFilter` 預設 `filterErrorDispatch = true`（spring-security-web 6.5.8 `:63`）。
  ＝ 不設 `AccessDeniedHandler`，第一條角色規則就會帶進第三種格式（GET）或把 403 謊報成 401（POST）。
  ⑩ **現在就設 `AccessDeniedHandler`（決策 10 = A，2026-11-02）**：呼叫同一個 writer、直接寫回應（不 `sendError` → 不走 error dispatch）；`about:blank` 403＋固定 detail。
  未選「等第一條角色規則再加」：靠人記得、忘了時無聲出錯（上述兩種壞結果）。實作形狀：writer 一個類別三個方法 `unauthorized`／`forbidden`／`tooManyRequests(…, retryAfterSeconds)`，
  header 在方法內、寫 body 前設好（順序規則集中一處）；SecurityConfig 的兩個 lambda 只做接線。scratchpad 已驗證可編譯、body 無 `properties`、`instance` ＝ `getRequestURI()`
  （與 `HttpEntityMethodProcessor:213` 同算法）。
  **Step 3 完成（2026-11-02，commit `33ef471`，152 綠；compose curl 驗過 401／429）。** 課中錯誤：`SecurityConfig` 先寫成 `new ProblemDetailResponseWriter(Jackson2ObjectMapperBuilder.json().build())`
  → 兩個 writer、filter 用的沒有 Boot 設定（實測 `Instant`：Boot bean `"2026-11-02T07:00:00Z"`、裸 builder `1793602800.000000000`——Boot 關了 `WRITE_DATES_AS_TIMESTAMPS`）→ 改建構子注入。
  unit test 用裸 builder 可以（只驗 mixin），production 接線一定用 bean。
  ⑪ **「留給 P4-03」的兩件事（決策 11 = B，2026-11-02）**：`DuplicateEmailException`／`DuplicateAliasException` 加 `(message, cause)` 建構子、`UserService:54`／`UrlService:101` 傳 `e`——在 P4-03 做；
  constraint name 精確翻譯 → **B-10**（V1 constraint 沒命名要新 migration；讀 name 要 Hibernate 型別 → 屬 persistence adapter，不進 `application/`）。
  scratchpad 已驗：`assertThrows` 回傳值 `.getCause()` `isSameAs`、`assertThatThrownBy(...).cause().isSameAs(...)` 都可用（UrlServiceTest 原本沒有 alias race 路徑的測試）。
  **為什麼一定是 `(message, cause)`、不能只傳 cause**：`RuntimeException(Throwable)` 把 message 設成 `cause.toString()`（jshell 實測：
  `java.lang.IllegalStateException: duplicate key value violates unique constraint "users_email_key"`）→ handler 拿 `getMessage()` 當 `detail` → 洩漏例外類別與 constraint 名（同決策 ⑤ 與 500 固定文字的原則）。
  `isSameAs` 不用 `hasCauseInstanceOf`：後者對「程式自己另外 new 一個同型別例外」也會過。
  **Step 4 完成（2026-11-02，154 綠；學習者 commit `539508f`，之後 revert＋`reset` 弄丟、導師用 `git merge --ff-only 539508f` 從 reflog 找回；註解修正另一個 commit）**：cause（上述）＋測試註解（`ActuatorIntegrationTest`、`AnalyticsControllerTest` 移除「500」說法）＋
  `ActuatorIntegrationTest.actuator_shouldNotBeServedOnMainPort_evenWithToken`（主 port 帶有效 token `/actuator/health` → 404 about:blank；
  scratchpad mutation：註解掉 `management.server.port` **和** `toAnyEndpoint()` 規則 → 舊的 401 測試仍綠、新測試紅 `expected 404 but was 200`）＋CLAUDE.md「Error contract」。
  `@ExceptionHandler` 可直接回 `ProblemDetail`：`HttpEntityMethodProcessor:142`（supports）、`:203`（用它的 status 建 `ResponseEntity`）。
  hook 裡 `ProblemDetail` 的 status 和傳給 `handleExceptionInternal` 的都用參數 `status`（單一來源）：兩者不一致時 `HttpEntityMethodProcessor:216-221` 只寫 WARN，HTTP 碼與 body `status` 矛盾。
  **500 的 `detail` ＝ 固定文字，不做 profile 開關（2026-11-01）**：學習者原本覺得「dev profile 才帶 `ex.getMessage()`」也行；不採用——profile 設錯＝fail open
  （同 `SecurityConfig` api-docs 的 fail-closed 先例）、dev 的 log 已有完整 stack、只在 dev 跑的分支沒有測試；client 回報靠 `X-Request-ID` 對 log。
  （目前三個自訂 constraint 都是 `ElementType.FIELD`；日後加 class-level constraint 時，
  `getFieldErrors()` 拿不到它的 `ObjectError` → 400 但 `errors` 是空的，要一併處理。）
  `HttpMessageNotReadableException` 不只 JSON 語法錯：沒 body（`RequestResponseBodyMethodProcessor:178`）、型別不符（任何 `JsonProcessingException`，`AbstractJackson2HttpMessageConverter:407-408`，
  例 `"expiresAt":"abc"`）都是它 → 現行 detail「not valid JSON」對後兩者不準；兩者的 `getMessage()` 含方法簽章／Jackson 原訊息 → **絕不能當 detail**。
  **課中查證（spring-webmvc／spring-web 6.2.16、Boot 3.5.11 sources）：** resolver 順序 `WebMvcConfigurationSupport:1085-1091`（ExceptionHandler → ResponseStatus → Default）；
  `DefaultHandlerExceptionResolver` 用 `sendError` → error dispatch `/error` → 匿名 401 空 body（所以「刪掉 catch-all」不是修法）；`ResponseEntityExceptionHandler` 的 `@ExceptionHandler` 列 19 個例外（`:118-137`）、
  `handleException` 是 `final`（`:141`）、hook `handleMethodArgumentNotValid` `:347`、`handleHttpMessageNotReadable` `:525`；子類別再對同一型別宣告 `@ExceptionHandler` → **啟動失敗**
  `Ambiguous @ExceptionHandler method mapped for`（`ExceptionHandlerMethodResolver:142-146`，在 `ExceptionHandlerExceptionResolver.afterPropertiesSet` `:285-320` 建表）；
  不同型別都符合 → `ExceptionDepthComparator` 挑繼承距離最近的（`:234` 起；`NoResourceFoundException extends ServletException`）→ catch-all `Exception` 不會搶走框架例外；
  `handleExceptionInternal`（`:641-663`）body 為 null 時用 `ErrorResponse.updateAndGetBody`；`HttpEntityMethodProcessor:211-214` 只對 **controller／advice 的回傳值** 自動補 `instance` ＝ 請求路徑
  → filter 層要自己設；`ProblemDetailJacksonMixin`（`@JsonAnyGetter` 攤平 `properties`）由 `Jackson2ObjectMapperBuilder:767` 註冊 → filter 要用 Spring 的 `ObjectMapper` bean
  （**2026-11-02 scratchpad 實測**：`new ObjectMapper()` → 多出 `"properties":null`，有擴充欄位時巢狀成 `"properties":{"errors":[…]}`；
  `Jackson2ObjectMapperBuilder.json().build()` → 沒有 `properties`、`errors` 在頂層）；`spring.mvc.problemdetails.enabled` 的 `ProblemDetailsExceptionHandler` 是 `@ConditionalOnMissingBean(ResponseEntityExceptionHandler.class)`
  （`WebMvcAutoConfiguration:673-682`）→ 自己 extends 後不需要開這個 property
- **URL soft delete（P4-04，2026-11-04 – 11-06 完成，筆記 `P4-04-soft-delete-and-cache-eviction.md`）：** 4 步：① `resolveForRedirect`＋`RedirectTarget`（重構）② cache port＋ArchUnit（重構）
  ③ redirect 檢查 `is_active`＋決定回應碼 ④ 擁有者停用端點＋逐出 cache。開課時發現：**redirect 兩條路徑都不看 `is_active`**（DB 路徑只查過期，`Url.isAvailable()` 無人呼叫）。
  ① 決策：`RedirectTarget(Long id, String originalUrl)` 放 **`domain/model`**（前提：cache port 照 `UrlRepository` 慣例放 `domain/port`——Step 2 若改放 application 要重評；
  學習者首答 `application/dto`，「型別放在所有使用者裡最內層」的三步法＋`UrlStatsResponse` 對照後答對）；**`RedisCacheService.get` 直接回傳 `RedirectTarget`**（學習者選 B：在半空 `Url` 誕生處消滅它）；
  `set(code, Url)` 不變（要 `expiresAt` 算 TTL）；`CachedUrl` 保留不併入 `RedirectTarget`（§F8：不序列化 domain 型別）；參數改名 `code`。
  **Step 1 完成（2026-11-04，commit `04804a5`）。**
  ② **Step 2（2026-11-05，156 綠＋`check`）：** port `domain/port/UrlCache`（`get(code)` → `Optional<RedirectTarget>`、`set(code, Url)`；get／set 型別不對稱是刻意的——set 要 `expiresAt`）；
  `evict` 留到 Step 4 連同測試加。ArchUnit 選 B：`application_does_not_depend_on_infrastructure`（先加、實測紅 4 處：constructor 參數／欄位／`get`／`set` 呼叫）＋
  `domain_does_not_depend_on_outer_layers`（`resideInAnyPackage`，一開始就綠）。未選 `layeredArchitecture()`：今天會紅在 **`AuthController`（interfaces）→ `JwtTokenProvider`（infrastructure）**
  ——候選問題，未登記。ArchUnit 讀 bytecode：**沒用到的 import 不算依賴**（mutation 要真的用到型別）。
  預測題「第二個 `UrlCache` 實作＋`@Component`」學習者答「Spring 隨便挑一個」→ 實際是啟動失敗（`NoUniqueBeanDefinitionException`）——又一個「編譯過、啟動才失敗」（同 P4-03 ambiguous handler）
  （commits `ea5cd85`、`bb74e72`）
  ③ **Step 3（2026-11-05，159 綠＋`check`）：** 軟刪除理由（學習者兩題預測都對）：硬刪除 → `click_events` `ON DELETE CASCADE` 清掉統計；
  釋放 alias → 舊傳單轉去陌生人（同 P3.5-01 的傷害）。**定案：停用的 code 永不釋放**（列還在 → UNIQUE 照擋）→ 不構成 P3.5-01「改登記表」的觸發條件。
  代價：每條讀取路徑都要過濾 `is_active`。回應 **410 ＋ 新 type `/problems/url-deactivated`、title `"URL Deactivated"`**（學習者選 C，additive）；
  不選 404：alias 建立的 409 已洩漏存在，藏不住；不選沿用 `url-expired`：type 說謊（client 可能提示延長期限）。
  `findAndCache` 順序：**停用 → 過期 → `set`**（停用優先：延長期限救不回停用的連結；`set` 在最後：寫進 cache 後命中路徑不檢查）。學習者自行把 `ifPresent`＋`map` 合成一個 `map`（等價）。
  測試：`UrlServiceTest` T1（`never().set` 才是承重斷言——mutation 把 `set` 移前時 `assertThatThrownBy` 照綠）、T2（停用＋過期 → Deactivated）、
  `RedirectControllerTest` T3（`$.type`＋`$.title`）；三個 mutation 都看過紅。整合測試留到 Step 4。停用的 410 不記點擊（同過期）（commits `7b9d74a`、`4db8b29`）
  ④ **Step 4 決策（2026-11-05，學習者拍板）：** 端點 **`DELETE /api/urls/{code}` → 204**（選 A，對照 Google AIP-164 軟刪除用標準 Delete；未選 PATCH `{"active":false}`＝提前承諾復原、
  未選 `POST …/deactivate`＝URL 帶動詞）。`UrlService.deactivate(code, email)`：`findByCodeIncludingExpired`（過期也能停用；`resolveForRedirect` 給不了 `isOwnedBy`＝Step 1 的型別擋下）
  → 擁有者檢查（找不到請求者／非擁有者同為 403，同 stats；**擁有者檢查在停用狀態檢查之前**，否則可探測）→ `Url.deactivate()`＋`save`。
  **重複停用 → 204（選 A，Azure 派）**：學習者先問「冪等是不是就要 A」→ 更正：冪等＝伺服器狀態（RFC 9110 §9.2.2；Zalando #149「不要求相同狀態碼」）。
  業界對照（2026-11-05 讀原文）：Azure「DELETE 不存在也回 204、不要 404」；Google AIP-135／164「預設 404，`allow_missing=true` 才成功」；Zalando #148「失敗 404，traceably deleted 410」。
  未選 410（D，合理）：第一個 client 重試不用特別處理較實用。
  **evict：** port 加 `evict(Url)`（選 B：key 組法只有 adapter 知道）；**清 shortCode＋alias 兩個 key**（key＝請求時的 code，預測題答對）。
  **evict 在 commit 之後 → `deactivate` 不加 `@Transactional`**（`saveAndFlush` 自帶交易、return 前 commit）；預測題答對「commit 前 evict → 讀到 true（MVCC 讀不被寫擋）→ 寫回 cache」。
  **剩餘競態明文接受（選 A）：** redirect `SELECT`（commit 前）→ `COMMIT` → `evict` → redirect `set` → 舊值最多 12h；擁有者再停用一次可修（所以**重複停用也照樣 evict**）。
  升級觸發：停用被用於緊急下架（檢舉釣魚）→ 延遲二次刪除。未選縮短 TTL（全體命中率換罕見情況）
  **Step 4 實作（commit `88183c6`，164 綠＋`check`）：** `Url.deactivate()`；`RedisCacheService.evict` 一次 `DEL` 兩個 key；`UrlController` `@ResponseStatus(NO_CONTENT)`＋`@DeleteMapping`。
  測試：`UrlDeactivationIntegrationTest`（`userService.register`＋`generateShortUrl`＋`jwtTokenProvider.generateToken` 建資料——避開三個限流端點；
  兩個 key 的前提斷言 → 用 alias 停用 → 兩個 code 都 410；mutation：拿掉 short code 那行 → `expected:<410> but was:<302>`）、
  `UrlServiceTest` U1（captor：**抓的是參照，看不到「先 save 再 deactivate」的順序錯誤**→ 由 I1 守）／U2（已停用：`never().save`＋仍 `evict`）／U3（非擁有者：`verifyNoInteractions(mockUrlCache)`）、
  `UrlControllerTest` C1（`principal(...)`）。mutation 全看過紅。課中錯誤：測試名與斷言不符兩次（T2 `shouldThrowExpired`、C1 `shouldReturn403`）→ 名字也要驗收；
  學習者問「U1～U3 是不是放整合測試」→ 測試計畫表要寫清楚**檔案**欄。`Url.isAvailable()` 仍無人呼叫（未動）
  **插曲（2026-11-07，P4-05 開課前，學習者要求深入第 ⑦ 點）：** MVCC、列鎖、隔離等級、異常家族（dirty read／read skew／lost update／write skew 對到 P3-02、P3.5-01）。
  做法 2 程式碼：`TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() { afterCommit() {...} })`——介面方法全是 `default` → 不能寫 lambda（spring-tx 6.2.16 javap）。
  **兩種做法怕的危險改動相反（P4-04 課中只比了「多一個 API」）：** 做法 1 被**加上** `@Transactional` → 靜默（只在競態時留舊值，測試測不到）；
  做法 2 被**刪掉** → `registerSynchronization` 當場 `IllegalStateException`（`TransactionSynchronizationManager:276-277`；`save` 已自行 commit → 每次 500、cache 沒清、I1 立刻紅）→ 大聲失敗。
  維持做法 1＋承重註解。`afterCommit` 丟例外會傳回呼叫端（Javadoc；DB 已 commit → 500），兩種做法一樣，屬 B-08。
  學習者答錯兩題（都是少知道一個事實）：沒交易時登記 → 答「靜默不執行」；lost update 交錯 → 答「被列鎖擋住報錯」（列鎖只在交易期間、只讓寫入排隊不報錯）。
  **候選設計債：** 日後加「修改 URL」寫入路徑時，`save` 整列寫回會 lost update（edit 悄悄取消停用）→ 屆時用 `@Version` 樂觀鎖或只更新變動欄位的 `UPDATE`
- **註冊開關（B-17，2026-11-07 – 11-08，學習者拍板；commit `04e191c`、PR #12）：** `app.registration.enabled` **預設 false**（學習者先選「預設開：註冊是正常功能」，
  看了「忘了設定時壞在哪、誰會發現」的對照表＋GitLab 13.6 改預設後改選 B，理由之一「和 api-docs 開關統一」）。yaml 寫 `false` ＋ `UserService` 建構子 `@Value("${app.registration.enabled:false}")`。
  關閉 → 403 `/problems/registration-closed`（不沿用 `access-denied`：client 會以為換帳號有用）。檢查在 `UserService.register` **第一行**（放 `existsByEmail` 後面 → 關閉時 409 vs 403 列舉；
  放 service 不放 controller：B-07 OAuth 建帳號也要經過）。測試：`UserServiceTest`（`verifyNoInteractions(userRepository)`；不可加 `verifyNoInteractions(passwordEncoder)`——建構子已 `encode("dummy")`）、
  `AuthControllerTest`（新，`@WebMvcTest`＋`@MockitoBean JwtTokenProvider`）、`ApplicationYamlTest`（新，`YamlPropertySourceLoader` 讀 main yaml，`String.valueOf(v)` 斷言 `"false"`；
  實測 Boot 3.5.11：`false` → `Boolean`、`"false"` → `String`、缺 key → `null`）、`IntegrationTestBase` 打開（6 個類別經 API 註冊）→ 共用 context 看不到預設值。
  **「另開 context 設 false」釘不住預設值**（測試自己設值）。本機：`.env.example`＋`docker-compose.yaml` `${APP_REGISTRATION_ENABLED:-false}`；正式站：`docker-compose.prod.yaml` 寫死 `"false"`（學習者選 X＋Y 兩個都要）。
  Spring 把 `APP_REGISTRATION_ENABLED` 自動對應到屬性（relaxed binding），yaml 不用 `${}`。部署順序不影響安全（新 image 無變數 → 預設關；舊 image 不讀變數）。
  **學習者措辭：線上版是「暫時」不開放，不是「不開放」**（文件照此寫）。重新開放的條件未定；匿名建立 → **B-19**（前提 B-11＋管理員下架＋無主連結政策）。
  **B-19 改範圍（2026-11-09，phase review 後，學習者拍板）：** 學習者目標是「面試官不用登入就能試」，認為「登入才能建立很不像一般短網址服務」；導師提 A 邀請碼／B 限時限量匿名／C 只展示（建議 A），
  **學習者選 B，明知會被當跳板仍接受**（理由：之後可調過期時間與限流）。定案方向：匿名連結強制短期過期（預設 24h、可調）＋獨立的 per-/64 建立限流＋全站每日上限；
  前置改為 **P4.5-01、P4.5-03**（02 建議）；B-11 與管理員下架 API 由前置改為**升級觸發**。導師堅持的兩點：fail-closed 開關（同 B-17）、匿名不可設 alias。
  學習者從 B-17 起三次提出匿名建立（見 B-17 進度紀錄）——這是穩定的偏好，不要再用「先等 B-11」擋回去；教學時著重讓 B 的每個控制項都有測試與可調參數
- **點擊資料與 redirect 防濫用（P4.5-02，2026-11-10 課中定案，學習者拍板；commit `221b765`（導師依學習者要求代為 commit），筆記 `P4.5-02-click-data-and-redirect-abuse.md`）：**
  ① **存什麼（選 B：UA 截斷、IP 遮蔽）。** 判準「只存可能用途需要的最粗形式」：UA → 未來扣掉機器人點擊（Slackbot、Discordbot 等預覽爬蟲）；IP → 只夠查國家；
  查灌水用 nginx access log（10 MB × 3 輪替，自動過期）。業界查證：Shlink 預設遮蔽 IP（文件：關掉就「不再符合 GDPR」）、Plausible 不存原始 IP／UA、YOURLS `user_agent varchar(255)`。
  未來可升級 D（只存衍生值：瀏覽器／OS／國家，在點擊當下算；`country` 欄位已存在、一直是 NULL）——**精度只能丟、丟了撿不回**，所以先 B。
  ② **截斷：** `RedirectController.truncateUserAgent`，在 request thread、`record` 之前（截在 `@Async` 本體 ＝ 8 KB 已排過 queue；`VARCHAR(512)` ＝ PostgreSQL 報錯、點擊消失）。
  上限 512，**char ＝ byte**：Tomcat 10.1.52 把 header 每個 byte 解成一個 char（ISO-8859-1；scratch 實測 `中文` → `length()` 6、U+00E4…）→ 不會切斷 surrogate pair；
  heap 1 B/char（Compact Strings）、DB UTF-8 最壞 2 B/char → **每列最壞 ≈ 1 KB**，滿 queue ≈ 50 MB（yaml 註解已改）。測試用字面值 512／513，不用常數（釘住決定）。
  ③ **遮蔽：** `RedirectController.maskIp`：Guava `forString` → IPv4 從 byte 3、IPv6 從 byte 6 歸零 → `toAddrString`（不加後綴）；IPv4-mapped 先成 IPv4。粒度照 GA 舊版 IP 遮蔽（IPv4 末 8 位元、IPv6 末 80 位元）。
  **/64 不能拿來遮蔽**：≈ 一個人——限流要「剛好一個人」，遮蔽要「一群人」。**解析失敗 → `null`**（不擋 redirect、不存原始值；與 `clientKey` 的 fail closed 相反：那邊保護伺服器，這邊保護訪客隱私）。
  兩個 package-private static 放 controller（選 A）；**升級觸發：出現第二個記錄點擊的入口 → 抽成 domain 型別 `ClickSource.of(ip, ua)`**。不與 `clientKey` 共用（前綴、失敗語意都不同）。
  ④ **防濫用（選 A＋全站記錄上限）：** (a) `RateLimitFilter` 第四條 policy `redirect`＝`GET /{shortCode}`（任何單段 GET，含 `/favicon.ico`；`HEAD`、`/`、`/abc/` 不符——Security 6.5.8 scratch 實測），
  60／每秒補 1；加了它之後 redirect 才會跑 `clientKey`（之前被 `shouldNotFilter` 跳過）。(b) 全站一個 `Bucket` bean（`infrastructure/config/ClickRecordingConfig`，`rate-limit.click-recording` 1000／每秒 20），
  `ClickService.record` 第一行 `tryConsume` 失敗 → `AtomicLong` 計數、第 1 次與每 1000 次 WARN、`return`（**每筆都 log ＝ 把灌水從 DB 搬到 log 檔**）。application 只依賴 Bucket4j 的 `Bucket`，設定由 infrastructure 讀。
  業界依據：Stripe〈Scaling your API with rate limiters〉fleet usage load shedder（替 critical 保留容量）、Google SRE 第 21 章 criticality → redirect ＝ CRITICAL、點擊記錄 ＝ SHEDDABLE，
  **全站上限只卸可以丟的工作**（全站 429 ＝ 攻擊者花光額度就讓所有人打不開）。放 Y（背景執行緒、INSERT 前）不放 X（進 queue 前）：決定留在 application、controller 不動、
  測試不必 mock `Bucket`（Mockito `tryConsume` 預設 `false` → 3 個既有 `verify(clickService).record` 全紅）。丟棄路徑 2 CPU 實測：submit ≈ 0.4 µs、丟棄 ≈ 250 萬筆/s。
  Y 的代價：DB 卡住時 4 條背景執行緒全卡在 INSERT，queue 以 redirect 速度積（X 只以 ≤ 20/s 積）——只在「攻擊＋DB 卡住」同時發生，記憶體上限不變，攻擊時真人點擊在 X 也記不到。
  **接受：** 分散式攻擊（/56 ＝ 256 個 /64 → 只靠 (a) 約 16 h 寫滿；(b) 拉成 ≥ 9 天，`vm-health` 80% 告警後有幾天可處理）；全站額度被攻擊者花光時真人點擊不記；
  共用 IP（公司、學校、CGNAT）被 redirect 429（額度寬鬆）；**舊資料不回溯**（學習者選 B：正式站點擊多為自己測試；舊 IP 也還在備份裡，full backup 7 份、vault 14 天）。
  **升級觸發：** 磁碟告警真的響 → 加點擊記錄開關（像 B-17）；有真人回報 redirect 429 → 改成「照轉址、只是不記」；`async.tasks.rejected` 增加 → 全站上限移到 X；
  長期的磁碟上限要靠資料保留期限（GA4：原始事件只留 2／14 個月）→ **B-23**（2026-11-11 登記）
- **`originalUrl` 長度上限（P4.5-03，2026-11-11 – 11-12 課中定案，學習者拍板；commit `f50a431`（學習者自己 commit），筆記 `P4.5-03-original-url-length-limit.md`）：**
  上限 **2,048**，量的是 **`new URI(value).toASCIIString().length()`**（`Location` 實際送出的形式；中文 1 字＝9 個字元），不是 `value.length()`。學習者選 2,048 而非 RFC 9110 建議的 8,000：不用調 nginx `proxy_buffer_size` 與 Tomcat 回應 header 上限，沒有要同步的數字（理由原話：「需要修改的部分比較少，代價可以承受」）。
  放在新的 constraint **`@MaxUrlLength(int value)`**＋`MaxUrlLengthValidator`（`application/dto/validation/`，形狀同 `@MinCodePoints`），不併進 `@SafeUrl`（學習者：「讓 `@SafeUrl` 只做它該做的事」；併進去訊息會和原因對不上）。`null` 與 `URISyntaxException` 都回 `true`（分別歸 `@NotBlank`、`@SafeUrl`）→ 一個原因一條訊息，釘在 `CreateUrlRequestValidationTest`（`containsExactly`）。
  超過 → 400 `/problems/validation-error`，`detail` ＝ `originalUrl must not exceed 2048 characters after percent-encoding`（`UrlControllerTest`）。測試邊界：ASCII 2,048／2,049；中文 225 字（2,045）通過、226 字（2,054，`length()` 246）拒絕。
  **失敗的轉址也記點擊**：學習者選 C——`RedirectController` 把 `URI.create(originalUrl)` 移到 `clickService.record` 前（資料庫裡不合法的 URI 先 500、不記點擊）；不做 `HandlerInterceptor.afterCompletion`（只擋得住 Tomcat 自己的失敗，nginx 的 502 app 看不到）。其餘情況（nginx 504、斷線、目的地掛掉）接受。
  **既有資料不處理**：正式站 2026-11-11 查 `max(length)`／`max(octet_length)` ＝ 1 條、19／19。本機 compose 前後對照：`cjk-500` 201→502 變成 400；最長合法網址 302、整個回應 header 2,401 bytes。
  **升級觸發：** 有真實使用者的網址被 2,048 擋下 → 改成 8,000，必須同時調 nginx `proxy_buffer_size` 與 Tomcat 回應 header 上限，並把三個數字的關係寫進測試或 smoke script。
- **`expiresAt` 上限（P4.6-02，2026-11-27 – 11-29 課中定案，學習者拍板；筆記 `P4.6-02-expires-at-upper-bound.md`）：**
  上限 **從現在起 1 年、包含上限**（`expiresAt ≤ now + 1 年`），理由「跟業界」（Bitly 5 分鐘～1 年）＋學習者的理由句「保護下游值域，不是連結壽命」——導師補：**為什麼要有上限＝下游值域；上限是多少＝產品**。
  **不填＝永不過期，維持不變**（學習者先想選「不填預設 1 年」→ 導師問「那怎麼建永久連結」→「沒有辦法」→ 改選；預設 1 年等於取消永久連結，效果同「改必填」但不報錯）。被比較：`9999-12-31` 絕對上限、照 PostgreSQL 294276 年（JS `Date` 只到 275760 年，回應帶回 `expiresAt` 前端會壞）、`neverExpires` 欄位。
  **日曆年、在 UTC 算**：`clock.instant().atZone(ZoneOffset.UTC).plusYears(years)`，不是 365 天（日曆年天數永遠 ≥ 365，2/29 → 隔年 2/28）；**不能用時鐘自己的時區**——Bean Validation 預設 `ClockProvider` 是 `Clock.systemDefaultZone()`（JVM 預設時區，這台 `Asia/Taipei`），和 `ClockConfig` 的 UTC bean 無關；`Instant` 不能 `plus(YEARS)`。
  放在 **`@MaxYearsFromNow(int value)`**＋`MaxYearsFromNowValidator`（`application/dto/validation/`，形狀同 `@MaxUrlLength`），「現在」來自 `context.getClockProvider()`（和 `@Future` 同一個時鐘）。被否決：`UrlService`＋注入 `Clock`（要自己做 `errors[]`、驗證散兩處、上下限各看一個時鐘）。代價：直接呼叫 service 的路徑擋不到。
  超過 → 400 `/problems/validation-error`，`detail` ＝ `expiresAt must be at most 1 year(s) from now`。測試：`CreateUrlRequestValidationTest` 3 個（`validatorAt(Clock)` 用 `Validation.byDefaultProvider().configure().clockProvider(...)`；剛好 1 年／多 1 秒／台北時鐘＋`2029-02-28T12:00Z`，每個只對應一個原因，改壞實驗證實）＋`ExpiresAtUpperBoundIntegrationTest` 2 個（`+300000`，沒帶／帶 alias：修前 500／409）。
  **409 那一半（`UrlService` 只看 `alias != null` 就翻成 `DuplicateAliasException`）仍是 B-10**，這次只拿掉一種觸發它的輸入。
  **機制**：筆記 §6「輸入欄位 × 下游上限」對照表——新增請求欄位時照填一列（驗證／下游／長度與單位／值域）；驗證可以比下游嚴格（`@Size` 數 UTF-16 code unit ≥ `VARCHAR` 數的字元），不能比下游寬鬆。phase-review checklist 已有「欄位值域」一項。
- **依賴更新與供應鏈釘選（P4.5-04，2026-11-12 課中定案，學習者拍板；commits `5f5ef23`（Boot 3.5.16）、`b1c4dea`（dependabot.yml）、`e3fd230`（actions 釘 SHA＋cooldown），筆記 `P4.5-04-spring-boot-patch-and-dependabot.md`）：**
  **patch 交給 Dependabot，major 是專案**：Boot 3.5.16（3.5 OSS 最後一版；Boot 4.1 ＝ B-21）。`dependabot.yml` 四段（`docker` `/docker/postgres`、`gradle` `/backend`、`docker` `/backend`、`github-actions` `/`）都 `target-branch: dev`、`chore(deps)`；
  gradle 一組 minor＋patch，忽略 `org.springframework.boot`、`org.springdoc*` 的 major；docker 忽略 `postgres`、`eclipse-temurin` 的 major（Dependabot 不認得 LTS）；actions 全部一組。
  **冷卻期全部 `cooldown: default-days: 7`（學習者選 C：擋惡意新版 > 修補晚到）。** 沒設時 GitHub 預設 3 天；security updates 不受影響；github-actions／docker 只支援 `default-days`。
  代價：最壞約兩週（7 天＋等到週一）；現在只延後自己寫死版本的依賴（3.5 不再有 patch），B-21 之後會延後 Boot patch → 大漏洞時手動改版本。
  **Actions 全部釘 commit SHA＋`# vX.Y.Z` 註解（學習者選 A）**：tag 可被改指向（tj-actions/changed-files 2025-03），`image` job 有 `packages: write` → 換掉的 action 可推假 image 蓋掉 `sha-xxxx`；
  冷卻期只對釘 SHA 的 action 有用（`@v7` 浮動，新版不經 PR）。釘「大版本 tag 當下指向的 commit」（setup-java `v6` ＝ v6.1.0，不是最新 v6.2.0）。SHA 擋不住「惡意新版」——那由冷卻期擋；GitHub 不審核 action。
  **VM 釘 tag＋digest（學習者選 C：「能看得出 commit 的來源很重要，兩個變數一起改可以接受」）**：`image: …:sha-x@sha256:…`，PostgreSQL 同。
  ⚠️ **寫法已被 P4.6-03 Step 5 取代（2026-12-01）：** 釘選的內容不變，但不再是 `.env` 的 `${IMAGE_TAG}`／`${IMAGE_DIGEST}` 變數，也不再寫 `deploy-history.log`——兩個 image 整行寫在 `docker-compose.versions.yaml`（部署＝改它的 PR，git 歷史就是部署紀錄），見下方「Step 5 決策 1」。下面兩段提到的變數與 log 檔是當時的做法。
  Docker 只用 digest 拉、忽略 tag（compose v5.6／Docker 29.8 實測：不存在的 tag＋正確 digest 照樣拉得到；錯的 digest 直接失敗 → fail closed）。理由：GHCR tag 可被重新推送——Re-run 同一個 commit 的 `image` job（base tag 已搬、`metadata-action` 的 created label）就會換掉 `sha-xxxx`，rollback 時拉到沒測過的 image。
  digest 來源：`image` job 最後一步把 `IMAGE_TAG`／`IMAGE_DIGEST` 寫進 `$GITHUB_STEP_SUMMARY`（*Deploy values*；`env:` 傳值，不把 `${{ }}` 寫進 `run:`）；**不要事後用 tag 查 digest**。每次部署驗收後在 VM 寫 `deploy-history.log` 一行（四個變數），rollback 讀它（Actions 紀錄預設只留 90 天）。
  **Dockerfile base image 維持只寫 tag（學習者選 A）**：dependabot-core PR #15103（2026-05）的實驗開關 `docker_digest_only_update_suppression` 開啟時會壓掉「tag 不變、只有 digest 變」的 PR，`21-jre` 正好是這種（`Tag#comparable?` 為真）→ 釘 digest 可能讓 JRE 默默凍住。
  代價：base 修補只在 `image` job build 時進來，Dependabot 的 docker `/backend` 段實際上不開 PR（註解寫在 `Dockerfile` 與 `dependabot.yml`）。補 base 修補：Re-run `main` 最新一次的 `image` job → 部署新 digest（VM 釘 digest 讓這件事安全）。
  **升級觸發：** 確認那個實驗開關沒開（看得到別人 repo 的 digest-only PR）或 Dependabot 改成可設定 → 重新考慮 base image 釘 digest；B-15（自動部署）的 job 把 tag＋digest 整行寫進 `docker-compose.versions.yaml`，不寫 tag 了事。
- **文件指令的執行機制（P4.5-05，2026-11-15 課中定案，學習者拍板；`smoke` job commit `7943b2d`、ruleset 同日加上 required；README 改寫在 Step 5）：** README 的 main flow 只留一份——可執行的版本是 `scripts/smoke.sh`（commit `c421ae7`），README 改成指向它＋步驟表（2026-11-13 決策，Step 5 實作）。
  腳本：`expect <狀態碼> <名稱> <curl 參數…>` 逐步比對 201/200/201/302/200/204/410，不符就印 body、exit 1；每次用 `RUN="$(date +%s)-$RANDOM"`，email `smoke-$RUN@example.com`、alias `smoke-$RUN`（`RESERVED` 是整串比對；軟刪除不釋放 alias → 固定值第二次 409）。
  **誰跑它：CI 新增 job `smoke`，每個 PR 和 push 到 `main` 都跑，加進 `main` ruleset 的 required checks（學習者選 A：「腳本代表網站的基本功能，我必須要知道這些功能有沒有被改壞」）。**
  代價（學習者沒寫，導師補）：每次多一段 runner 時間（private repo，吃每月免費額度）；CI 本身出問題時 PR 卡住、要先暫停 ruleset；job 名 `smoke` 和 `test` 一樣成為契約。
  被否決：不設 required（紅了照樣合併＝靠人注意）、只在合併後跑（壞掉時已在 `main`）、合併前在筆電手動跑（靠人記得——B-18、`docs` 兩次失敗的機制）。
  **正式站不跑完整流程**：`docker-compose.prod.yaml` 寫死註冊關閉 → 第 1 步 403；就算開著也會每次部署在正式 DB 留帳號＋永不釋放的 alias，打開註冊又是 B-17 要擋的事。正式站維持 `docs/deploy.md` 的唯讀檢查（readyz、`/hello` 302、register 403）。
  **`deploy.md`（學習者選 A，2026-11-15）：3 行唯讀檢查維持手動，第 1 步改成「`test`、`smoke` 都過 `image` 才 build」，並註明這 3 行只檢查 CI 看不到的部分（Cloudflare、origin 憑證、prod override、VM）。** 代價（導師補）：正式站的檢查仍是手動文字，靠「每次部署都有人執行」保護；**升級觸發：B-15 自動部署 → 做成腳本、變成 pipeline 的 step。**
- **「token 有效、帳號不在」（P4.6-01，2026-11-17／18 課中定案，學習者拍板；實作 commit `60bf75a`、測試 `133f271`、runbook `c7e6b0e`）：**
  ① **回 401，和 token 過期完全一樣**（選 A：`about:blank`、同一句 detail、`WWW-Authenticate: Bearer`；三個端點一致）。學習者先答對「403 `access-denied` 不是實話——伺服器已經不知道他是誰；app 不會清 token、帶去重新登入」。
  理由（學習者沒寫，導師補）：RFC 6750 §3.1 `invalid_token` 涵蓋「revoked」→ 401（403 留給 `insufficient_scope`）；client 本來就有「401 → 重新登入」。代價：client 分不出過期與帳號不在（重新登入失敗才知道）；日後有「停權但帳號還在」時可能另設回應。
  被否決：403 `access-denied`（說謊、app 不重新登入）、403＋新 type（403 的語意是「認得你」，對不上；較適合停權）。
  ② **檢查放 service（選 A）**：三處 `findByEmail` 收成一個共用方法，查不到丟新例外 → `GlobalExceptionHandler` 轉 401。**不在 `JwtAuthenticationFilter` 查 DB → B-01 教案的前提「驗證維持 stateless」不變**；B-01 的 `/refresh` 會是第四個查使用者的地方，沿用同一規則（401）。
  學習者先答對「新端點：service 要靠人記得呼叫、filter 自動擋」，並追問 A／B 與 B-01 會不會衝突 → 導師：程式上都不衝突；A 與 B-01 互補（P4.6-01 擋還活著的 access token、B-01 擋換新）；B 每個請求都查 DB → 自然走向 server-side session，B-01「短效期＋可作廢的 refresh token」的理由變弱、教案要重排。
  理由（學習者沒寫，導師補）：今天每個需要登入的端點本來就要查使用者（擁有者檢查），A 已涵蓋全部；改動小、錯誤格式由現成 handler 處理、B-01 前提不動。
  代價：新端點要靠人記得呼叫；401 有兩個產生點（entry point、handler），header 與 detail 要自己對齊。**升級觸發（改放 filter）：出現「不查使用者、但帳號刪除後不該能用」的端點，或加「停權」功能。**
  兩種做法都讓今天三個端點在刪帳號後**立刻**拒絕——差別只在未來的端點（審查報告「filter 才能立刻生效」的說法不精確）。
  ③ **實作細節（Step 3a–3c，學習者拍板）：** 共用方法放 **`UserService`**（選 A；學習者理由：和使用者有關的功能放一起。導師補：放 `UrlService` 會讓 B-01 的 `/refresh` 依賴無關的類別；放 port 的 `default` 方法會把政策塞進 port，而且 Mockito 的 mock 連 `default` 方法也換掉）。
  **先查帳號、再查 code**（學習者推出：先查 code 時帳號不在＋code 不存在 → 404，和過期 token 的 401 不一樣）→ `deactivate`、`getUrlStats` 要把查帳號移到第一行，`generateShortUrl` 原本就是。
  例外名 **`AuthenticatedUserNotFoundException`**（`domain/exception`；被否決：`UserNotFoundException` 太泛用、日後想拿來表示 404 會撞；`InvalidTokenException` 讓內層知道 token）。註解兩處各寫一件事：例外類別（只在這個情境丟）、handler（為什麼是 401＋`about:blank`）。
  **handler 直接呼叫 `ProblemDetailResponseWriter.unauthorized(request, response)`**（`@ExceptionHandler` 回 `void`＋`HttpServletResponse` 參數；學習者理由：格式統一由 writer 定）→ 401 的 body 與 header 只剩一個出處，②的代價「401 有兩個產生點」因此消失。接受的代價：`GlobalExceptionHandler` 注入 infrastructure 的 writer（interfaces → infrastructure，ArchUnit 沒禁，有 `AuthController → JwtTokenProvider` 先例）、這個 handler 長得和其他的不一樣、`GlobalExceptionHandlerTest` 的 `new GlobalExceptionHandler()` 要傳 writer；**4 個 `@WebMvcTest` 要加 `@Import(ProblemDetailResponseWriter.class)`**（slice 不載入一般 `@Component` → handler 建不起來、整個 context 失敗。導師在 3c 漏列，3e-3 前在 scratchpad 實驗發現；學習者在完整資訊下維持 C，沒寫理由 → 導師補：忘了加會**大聲失敗**（context 起不來、訊息指出缺哪個 bean），A 的兩份格式會**安靜分歧**）。
  **`GlobalExceptionHandler.problem()` 不搬進 writer**（學習者問「要不要移」→ 反問，答 B：兩邊產生的是不同的錯誤，沒有一個回應同時出現在兩邊）：writer 給 filter 層直接寫 servlet response，只有 `about:blank` 的 401／403／429；`problem()` 組 MVC handler 回傳的 `/problems/<slug>`。合併的判準是「同一個回應有兩個出處」，不是「長得像」。**升級觸發：filter 層要回有 `type` 的 problem（例如 429 改成 `/problems/rate-limited`）**——那時 `/problems/` 前綴與 title 會寫在兩處，才抽出共用。
  ④ **非擁有者整合測試的斷言（Step 4，學習者拍板）：選 C——DELETE 被拒後先斷言 DB 仍啟用（`findByCodeIncludingExpired(code)` → `isActive()` 為 true），再匿名 `GET /{code}` → 302**；學習者要求測試裡寫說明。理由（學習者沒寫，導師補）：只斷言 403 抓不到「先寫、再檢查」（`deactivate` 沒有 `@Transactional`，例外不 rollback）；只靠 `GET` 會被預熱的 cache 藏住（cache 值沒有停用狀態、改壞版本又跳過 `evict`）→ 看資料源頭不受 cache 影響，`GET` 另外證明使用者看到的行為。被否決：A 只靠「DELETE 前不打 GET」（依賴 cache 為空，日後建立時寫 cache 就無聲失效）、B 只查 DB（沒證明驗收要的 302）。stats 唯讀，只需 `GET` → 302。
  ⑤ **「停用帳號」runbook（Step 5，學習者拍板）：** 5a **先停用連結、再處理帳號**（學習者答對：先 `DELETE` 的話 `ON DELETE SET NULL` 把 `user_id` 清掉，找不到他的連結）。5b 學習者選 C（帳號加「停權」狀態，業界做法：Django `is_active`、Spring `UserDetails.isEnabled()`）→ 導師指出 C 要改程式、自帶 4 個決策（停權回 401/403、登入回什麼、service 或 filter、migration）且不在驗收標準內 → **學習者選 Y：C 另登記為 Backlog（B-25），這次 runbook 用 B 當過渡**（保留帳號列、把 `password_hash` 換成沒人知道的值擋登入、token 過期後再停用一次連結）。B 優於 A 的理由（導師補）：B、C 都保留帳號列，C 完成時 runbook 只換一步；A 刪列與 C 方向相反、還要處理並發。接受的代價：token 剩餘效期（≤ 15 分鐘）內還能建連結。
- **Refresh token 的形式與存放（B-01 Step 1，2026-11-19，學習者拍板；進行中，尚未實作）：**
  **D1 亂數（opaque），不用 JWT**（選 A；理由沒寫 → 導師補）：要能作廢就得查名冊 → token 不需要帶資訊。JWT 版在這個專案還有具體風險：`JwtAuthenticationFilter` 只驗簽章＋`exp`，用同一把 key 簽、帶 email 的 refresh JWT 會被當成 7 天的 access token（得另加「種類」claim 並在 filter 檢查）。
  業界（2026-11-19 查官方文件）：Entra ID、Cognito 的 refresh token 加密、client 讀不到；Auth0 不透明（社群版主說法）；Keycloak 是 JWT，但換新時仍查 server session。「不透明」不等於「亂數」——大廠是加密內容，我們沒有加密需求。
  **D2 名冊放 PostgreSQL**（選 A；學習者先說「兩個都可以」→ 導師改成「各自要多做什麼」對照表後選定）。理由：Redis 要開持久化、進 B-16 備份、改寫 B-08 的軟依賴計畫；PostgreSQL 停機時 app 本來就不能用 → 不多新的故障點；負載約「1,000 在線使用者 ≈ 1 次/秒」。
  代價：沒有 row TTL，過期列要排程清（`@Scheduled`／`pg_cron`／systemd timer），**Step 6 的 D11 決定現在做或併入 B-03／B-23**。業界：Keycloak 26 預設把 session 存 DB（重啟、升級不登出）、Ory Hydra 只支援 SQL、Django SimpleJWT 存 DB＋`flushexpiredtokens`、Spring Authorization Server 有 JDBC 與 Redis 兩份官方範例——用 Redis 的系統把它當資料庫維運。
  **D5 存 SHA-256 hash，不存原文**（學習者理由「避免洩露」→ 精確化：外洩照樣會發生，存 hash 讓外洩的值不能拿去 `/refresh`）。原文會出現在：DB、每日備份（R2＋vault）、dev profile 的 `org.hibernate.orm.jdbc.bind: TRACE` log。
  不用 BCrypt：鹽存在 hash 字串裡、每次不同 → 無法 `WHERE token_hash = ?`（登入能用是因為先用 email 定位一列）；「慢」只保護猜得到的輸入，256 bit 亂數猜不到。形狀：32 bytes → Base64url 43 字元；SHA-256 hex 64 字元。
  **Step 2（2026-11-19，V5 `refresh_tokens`）：** 欄位 `token_hash VARCHAR(64) NOT NULL`（具名 `uq_refresh_tokens_token_hash`）、`user_id BIGINT NOT NULL`、`family_id UUID NOT NULL`（每次登入產生、換新時抄到新列 → Step 5 一句 `WHERE family_id = ?` 作廢整串）、`expires_at TIMESTAMPTZ NOT NULL`、`used_at`／`revoked_at TIMESTAMPTZ`（`NULL`＝還沒；學習者原本寫 `is_expire`／`is_used`／`is_active` BOOLEAN → `is_expire` 沒有人會在第 7 天改它；另兩個改時間欄位是導師建議，因為 Step 5 的寬容窗口需要「何時」）。
  **FK `ON DELETE CASCADE`（學習者選 B，理由「沒有主人的券別人也用不到」）**，和 `urls` 的 `SET NULL` 相反：連結沒主人訪客還在用，券沒主人換不出任何東西。帳號刪除 → 券消失 → `/refresh` 401，和 P4.6-01 一致。約束一律命名（`uq_`、`fk_`、`idx_`）。
  **索引：`idx_refresh_tokens_family_id`、`idx_refresh_tokens_user_id` 分開建**（後者也給 CASCADE 和 runbook 用；複合 `(family_id, user_id)` 服務不了 `WHERE user_id = ?`，最左前綴）；**`expires_at` 不建索引（學習者拍板：「真的有效能問題的時候再加」）**——清理是背景工作、表小、每次換新多一個索引要維護。升級觸發：清理變慢或 `EXPLAIN` 在大表上 Seq Scan，用新 migration 補。
  **分層規則：原文只出現在 service 和回應裡；port 以下只看得到 hash**（學習者選 B：hash 放 adapter 會把安全規則藏起來，換 adapter 會忘、mock port 的 service 測試看不到）→ port 方法簽名用 `tokenHash` 命名。entity `RefreshTokenEntity`（`Long userId`，不用 `@ManyToOne`；時間 `ZonedDateTime`；`UUID familyId`）。model／port／adapter 留到 Step 3 用到時才寫。
  **Step 3 D10（2026-11-19）：選 B——`AuthService`（application）組裝一對 token，access token 的簽發藏在 domain port `AccessTokenIssuer` 後面（`JwtTokenProvider` 實作它）**；學習者理由：「只讓 controller 負責 HTTP 的轉換」。代價（學習者沒寫，導師補）：多三個型別（port、`TokenPair`、`AuthService`），`JwtTokenProvider` 改成實作 domain 的介面。附帶收掉 `AuthController → JwtTokenProvider`（interfaces → infrastructure）那條沒有規則管的依賴。
  （教案原本的理由「消耗＋發新要在同一交易，controller 做不到」不成立：只要 refresh 的 DB 工作在 service 裡，A 也有正確的交易邊界——開課時沒用這個理由。）
  **Step 3 D6 期限設定（2026-11-19）：`refresh-token.expiration: 7d`，record 放 application 層（`application/config/RefreshTokenProperties`，`@ConfigurationProperties("refresh-token")`；不放 `jwt.` 底下——它不是 JWT；`AuthService` 在 application，ArchitectureTest 不准它讀 infrastructure 的 `JwtProperties`），在 `SecurityConfig` 的 `@EnableConfigurationProperties` 註冊。**
  **上下限 `@DurationMin(hours = 1)`、`@DurationMax(days = 30)`（學習者拍板；先說「不知道取捨」→ 導師補前提「上下限不是實際期限，只擋設錯」＋遙控器類比 → 填空答對「實際仍 7 天；要 90 天得改原始碼」）。** 下限＝access 的上限（refresh 比 access 短沒意義），也擋無單位的 `7`（7 ms）；上限 30 天＝Cognito 預設（可設 60 分鐘–10 年）。理由（導師補）：延長登入時間會改變安全程度，應經 code review，不是改一行 `.env`——和 P4.5-06 `@DurationMax(hours = 1)` 同一理由。被比較：90 天（Entra ID 預設）。「固定 7 天 vs 每次換新順延」留到 Step 4。
  **Step 4（2026-11-21）：** ① 輪替（學習者選 B：不輪替時被偷的券和正主並用 7 天、看不出異狀）。② 消耗舊券用**一句帶條件的 `UPDATE … SET used_at = now() WHERE token_hash = ? AND used_at IS NULL AND expires_at > now()`，看影響列數**（不是先 `SELECT` 再 `UPDATE`；E4／E4′；預設 READ COMMITTED 下排隊的 `UPDATE` 會用最新版本重新檢查 `WHERE`，不報錯）。③ `/refresh` 從名冊列的 `user_id` 認人，不讀過期的 access token（E5）、不收 client 給的 email。
  **D8 錯誤回應：選 A——不存在／過期／已作廢一律 401、同一個 `type`**（學習者拍板；理由：分開的話，拿到一批券的人可以先排除不存在／作廢的、再挑出其他的——導師精確化：過期或作廢的券換不到東西，洩漏的是「這張曾經是真的」→ 確認外洩來源（log、備份）是真的、值得繼續挖）。另一個判準（導師補）：三種情況 client 的動作都一樣（重新登入）。業界：OAuth 2.0 RFC 6749 §5.2 對無效／過期／作廢的 refresh token 一律 `invalid_grant`。代價：除錯要看 log。
  **D6 期限：選 B——固定，換新時新券抄舊券的 `expires_at`**（學習者拍板；理由「每週都要重新登入目前可以接受」）。導師補：實作最簡單（抄一欄、不改表），`refresh-token.expiration` 的意義維持「登入最久多久」，和 `RefreshTokenProperties` 的註解、`@DurationMax(days = 30)` 一致。被比較：A 每次順延（可無限續命，設定上限失去意義）、C idle＋absolute（Auth0 Idle／Maximum lifetime、Keycloak SSO Session Idle／Max；要多一個設定與「登入開始時間」）。**升級觸發：使用者抱怨每週要重新登入 → C。**
  **Step 4b（2026-11-22）：** 「消耗舊券＋寫新券」同一個交易（預測題答對：分開時新券寫入失敗 → 舊券已用掉 → 重試 401；Step 5 之後還會被當成重複使用、整組作廢）。
  **查不到使用者：選 A——`UserService.findById` 回 `Optional<User>`，`AuthService` 丟 `InvalidRefreshTokenException`**（學習者拍板；理由「refresh 失敗對外保持一種風格」，並要求**程式碼註解這種稀有狀況**）。這條路幾乎碰不到（FK `ON DELETE CASCADE`：刪帳號 → 券跟著刪 → `markUsed` 先回 0）。被比較：B `getUserById` 丟 `AuthenticatedUserNotFoundException`（沿用 P4.6-01 規則，但 `/refresh` 會出現第二種 type `about:blank`，違反 D8）。代價：`UserService` 兩種風格並存（`getAuthenticatedUser` 自己丟、`findById` 交給呼叫端）。
  **4c-1 回應 DTO：選 C——`LoginResponse` 改名 `TokenResponse`，login 與 refresh 共用**（學習者拍板，理由沒寫 → 導師補：兩個端點 JSON 相同，B 的兩個相同類別會漸漸不一致；業界 RFC 6749 §6：換新成功回 §5.1 同一種 access token response）。JSON key 不變（非 breaking）；OpenAPI schema 名稱改變（沒有測試釘）。歷史文件（學習筆記、code review）不改；**roadmap B-09 的任務文字提到 `LoginResponse`（兩次）→ 問學習者要不要改成 `TokenResponse`**（B-09 轉 record 時 `toString` 要遮的除了 `accessToken` 還有 `refreshToken`）。
  **Step 5 D3：選 B——用過的券又出現 → 401＋作廢整個 family**（學習者拍板，理由「跟著業界做法走」；導師補決定性的那一列：情況②「小偷先換走、正主拿舊券來」時，A 讓小偷的券繼續輪替到期滿，B 讓攻擊停止；分不出是哪種情況時，選「最壞結果可以接受」的那個）。RFC 9700 §4.14.2 原文："The authorization server cannot determine which party submitted the invalid refresh token, but it will revoke the active refresh token. This stops the attack at the cost of forcing the legitimate client to obtain a fresh authorization grant."
  **Step 5 D4：選 A——嚴格，用過的券再出現一律算重複使用（不設寬容窗口）**（學習者拍板；理由「等真的有使用者反映再修」）。學習者先問「網路重送常見嗎、業界怎麼看」→ 導師查證：沒有公開數據；Okta 文件與 Aaron Parecki（IETF OAuth WG，2021-11-02）說是常見抱怨（行動網路）；Neil Madden 與 Parecki 都認為寬容窗口不安全（攻擊者看得到正主何時換新）；RFC 9700 §4.14 沒有寬容窗口；Okta 預設 30 秒（0–60）、Auth0 預設關閉且只放行上一代。代價：同一個 client 同時換新或回應遺失 → 被登出（4d 的 8 條執行緒：贏家的新券也會被另外 7 條觸發的作廢帶走）。根本解在 client 端（同時只換一次、永遠存最新的券）。另：我們只存 hash，寬容時不能重送同一張，只能再發一張（family 分叉）。**升級觸發：使用者反映被誤登出 → 寬容窗口，不超過 60 秒（Madden 草稿）。**
  **Step 5 E6 解法：選 ①——`@Transactional(noRollbackFor = InvalidRefreshTokenException.class)`**（學習者拍板，「現在先選①」；導師推薦）。學習者先要求「仔細說代價」、再問「例外從別處丟是什麼意思」。代價：(1) 對這個方法裡所有丟出這種例外的地方都生效（找不到使用者時 `markUsed` 會被 commit——無害；將來在發新券後才丟 → 孤兒券＋被迫重新登入）；(2) **E6″（2026-11-22 副本實測）**：例外若先經過另一個 `@Transactional` bean 的代理 → 交易被標成 rollback-only → `UnexpectedRollbackException`、500、作廢消失；(3) 從 `throw` 那一行看不出會 commit。顧法：註解（為什麼、只能在 `refresh` 裡直接丟、不可在發新券後丟）＋5d 測試查 DB 且新券也要 401。被比較：② 交易外才丟（最乾淨，多一個 bean＋結果型別；self-invocation）、③ `REQUIRES_NEW`（一個請求佔兩條連線，池 10 條，攻擊時最容易卡）。**升級觸發：例外需要從別處丟或丟出點變多 → ②。**
  **Step 6 D7 登出範圍：選 B——作廢送來那張 token 所屬的 family（這一次登入）**（學習者拍板，理由與問題 2 沒答 → 導師補）：正常登出送的是最新那張，同 family 其他列都已用過、本來就換不出東西 → A（只作廢這張）和 B 結果相同；不同出在送來的是舊的（client bug 存錯、或別人手上的舊副本）：A 只作廢一張早就沒用的 → 最新那張照樣能換，「登出了」卻還在登入；B 不管拿到這次登入的哪一張都真的登出。被比較：C 全部裝置（手機登出連筆電一起登出，出乎意料）→「全部登出」記成之後的功能（改密碼、帳號外洩時需要；目前沒有改密碼；封鎖帳號的 runbook 用 SQL 作廢該使用者全部 token，6d 處理）。
  **Step 6a 登出的回應：選 A——不存在／已登出／過期的 token 一律 204，和正常登出相同**（學習者拍板，理由「對使用者來說只要真的有登出就好，這三種狀況 token 都無法再被使用」）。導師補：和 P4-04「重複 DELETE 也回 204」同一個道理（冪等：目標狀態已達成）；業界 RFC 7009 §2.2：無效的 token 不回錯誤，"since the client cannot handle such an error in a reasonable way"（我們是 204 而不是 200，因為沒有 body）。附帶：`/logout` 不看 access token，持有 refresh token 本身就是憑證（`/api/auth/**` 已 permitAll）；空白 body 仍是 400（請求格式錯，不是 token 的狀態）。
  **Step 6a request DTO：選 C——新增 `LogoutRequest`（`@NotBlank String refreshToken`＋遮蔽的 `toString`），不和 `RefreshRequest` 共用**（學習者拍板；理由＝學習者自己提出的顧慮：共用的名字會帶來誤解）。導師原本推薦 B（改名 `RefreshTokenRequest` 共用，同 4c-1 理由）→ 收回：名字有歧義（「要求換新 token」）、破壞 request DTO 依動作命名的慣例（`LoginRequest`、`RegisterRequest`、`CreateUrlRequest`）；OAuth 也是兩種請求（RFC 6749 §6 `refresh_token`／RFC 7009 §2.1 `token`）。代價：遮蔽的 `toString` 兩份 → `AuthRequestTest` 兩支測試各守一份（順便補上 `RefreshRequest` 原本沒被測試釘住的缺口）。JSON 欄位維持 `refreshToken`（client 用同一個值）。
  **Step 6b D9 限流：加，`refresh`、`logout` 各一條 policy（精確 `PathPatternRequestMatcher`，和現有四條一致）。** 學習者答「要防的是 DB 負擔（32 bytes 亂數猜不到）→ 比 login 寬鬆」**正確**。**refresh：capacity 20、每 1 分鐘回補 5**（學習者定；導師換算：`refillGreedy` 平均每 12 秒 1 個、每 IP 每小時 300 次 ≈ 同一個 IP 後面 75 個登入（每個每 15 分鐘換新一次）；20 讓多個 client 同時醒來時不被擋）。**logout：capacity 10、每 1 分鐘回補 1**（學習者沒給 → 導師提議：一次登入只登出一次，比 refresh 少；待學習者確認）。限制：按 IP 的限流擋不住分散在很多 IP 的請求。
  **Step 6c D11 過期資料清理：選「現在做」（不併入 B-03）**（學習者拍板，理由沒寫 → 導師補：清理是擁有這張表的代價〔D2 已記〕；B-03 之後沿用排程設定）。**清理條件只看 `expires_at`**（學習者縮小題答對：清掉「用過但還沒過期」的列 → 情況②查不到 → 不作廢 → 小偷的新券一路換到期滿；「已作廢」對偵測安全但丟證據；「已過期」安全，因 D6 同 family 同 `expires_at`）。**保留期 7 天**（學習者選；理由沒寫 → 導師補：懷疑帳號被盜時還查得到這次登入換新幾次、有沒有被作廢）。**頻率：每天一次 `@Scheduled(cron = "0 0 4 * * *", zone = "UTC")`**（學習者理由：一個人持續使用 7 天約 200 KB、前期使用者少；**升級觸發：系統有壓力 → 每小時**。導師補：`fixedDelay` 啟動就跑，整合測試期間會在任意時間刪資料）。保留期與 cron 寫成常數，不進設定檔。單一 app instance 才不會重複執行；多 instance（B-02）時要處理（例如 ShedLock）。
- **P4.6-03 還原演練（2026-11-29 起）：**
  **分工：選 B——`docs/deploy.md`／`deploy.zh-TW.md` 導師寫、學習者逐段審**（學習者拍板）；演練本身（開 arm64 VM、照文件還原、計時）由學習者做，導師不連 VM。
  **Step 1 還原後的跨層狀態**：資料庫回到還原點，停在「現在」的有兩類——資料庫外的狀態和資料庫衝突（已分享出去的短碼 → 推序列，runbook 原有；VM 還在時 Redis 的 cache → `FLUSHDB`）、資料庫裡的決定被撤銷（停用 → Step 3；登出／reuse 撤銷的 refresh token family 復活）。整台 VM 不見時 Redis 是空的，不用處理。
  **refresh token：選 A——還原後撤銷全部**（`UPDATE refresh_tokens SET revoked_at = now() WHERE revoked_at IS NULL`；學習者拍板）。理由：換 `JWT_SECRET` 只讓 access token 失效，refresh 驗的是 `refresh_tokens` 的 SHA-256，不經過 `JWT_SECRET` → 大綱第 1 步「a new `JWT_SECRET` logs everyone out」自 B-01 起不成立（Step 5 改文件）；重新登入可回復，被偷的 token 復活不可回復。被否決：不處理（復活最長 7 天）、只撤最後一小時的 family（那段紀錄正是遺失的資料）。
  **順序**：推序列、撤銷 token、`FLUSHDB` 都在 app 開始接流量**之前**；`FLUSHDB` 放到 app 啟動之後 → 中間那段 redirect 從 cache 讀到已不存在的資料列（學習者答對）。現在 Redis 只放 `url:v2:*`（rate limit 在 Caffeine）→ `FLUSHDB` 只清 cache；B-02 之後也會清掉 bucket（可接受，重新計算）。
  **Step 2 演練機的隔離**：演練機和正式站沒有直接連線，會出事的是共用的外部服務——R2 備份 repo（同 stanza、同 system id，pgBackRest 分不出來：新 timeline 的 WAL 污染之後的 latest 還原；演練機的 full backup 佔 `retention-full=7` 的名額，`expire` 刪掉正式站的舊備份）和 Healthchecks.io（ping 網址只認網址：演練機替正式站報平安／送假 `/fail`）。原則：**演練機不持有任何能寫進正式站外部服務的東西，token 和 ping 網址都算**；唯一例外是唯讀 restore token。
  **選 B——臨時 bucket＋臨時 check，第 5 步完整跑**（學習者拍板）：兩個臨時 bucket（備份、vault；vault 不上鎖）＋一把只寫這兩個 bucket 的 token（填進 `BACKUP_R2_*` 和 `VAULT_R2_*`）＋兩個臨時 Healthchecks.io check；演練完全部刪。判準：備份恢復運作之前不算恢復，RTO 量到第 5 步。代價：臨時 bucket 要 `stanza-create`（真的出事時不用）；timeline 2 對既有 repo `check`／備份已在 B-16 本機演練驗過。被否決：A 不 archive（第 5 步沒演練）、C 只靠唯讀 token（只剩第二道防線，ping 網址問題還在）。
  **bucket 名稱寫死**：`docker-compose.prod.yaml`（`PGBACKREST_REPO1_S3_BUCKET`）和 `ops/backup/daily-backup.sh`（`copy repo:url-shortener-backup/repo "vault:url-shortener-vault/$snap"`；腳本的環境來自 systemd `EnvironmentFile=/etc/url-shortener/healthchecks.env`）。**選 A——改成讀環境變數、預設正式站的名字**（學習者拍板，理由沒寫 → 導師補：timer → 腳本 → ping 正是會靜默壞掉的路徑，要演練到；預設值讓正式站行為不變）。代價：改 `ops/` 後正式 VM 要同步一次。被否決：B 手動跑備份（timer 路徑沒演練）、C 另開 Cloudflare 帳號建同名 bucket。
  **實作（導師寫、學習者審，學習者授權只限這次）**：`BACKUP_BUCKET`／`VAULT_BUCKET`，預設正式站的名字，正式 VM 不設。compose 的 `PGBACKREST_REPO1_S3_BUCKET: ${BACKUP_BUCKET:-url-shortener-backup}`；`vault-copy` 加 rclone alias remote `source`（`repo:${BACKUP_BUCKET:-…}/repo`）、`target`（`vault:${VAULT_BUCKET:-…}`），腳本改成 `copy source: "target:$snap"`。理由：腳本的環境來自 systemd `healthchecks.env`、compose 的來自 `.env`——讓腳本讀變數就是兩個來源，演練機可能只改一邊；alias 讓 bucket 名稱只由 `.env` 決定一次。代價：預設值在 compose 出現兩次；讀腳本要對照 compose。驗證：假 `.env` 跑 `docker compose config`（預設／覆寫兩種）、rclone 1.75.2 臨時容器實跑 alias 經環境變數設定的 `copy`。
  **Step 3 下架紀錄：選 A——密碼管理器裡的一則筆記**（學習者拍板，「現在先」：log 集中化日後可另開任務，尚未登記）。每次下架或停權後補一行（UTC 時間、code 或 email、原因、哪段 runbook）；還原後**整份重做**——兩段 runbook 都是 idempotent，不必判斷哪幾筆在還原點之後（還原點因未封存的 WAL 本來就說不準）。範圍只有管理員的動作：owner 自己的 `DELETE` 和那一小時新建的連結同屬 RPO 內可接受的遺失；管理員的下架是保護第三方的決定，復活會造成傷害。為什麼不是 B（理由學習者沒寫 → 導師補）：email 和釣魚 code 永久留在 git 歷史，repo 改 public 就外洩。被否決：C log shipping（`psql` 的動作不經過 app，要蓋到得開 `log_statement = 'mod'`，把全站寫入連 email 送出去；只補得到 RPO 內本來可接受的 owner 刪除）、D 不記錄（等再次檢舉前釣魚連結一直轉址）。查證：`UrlService.deactivate` 沒有 log；nginx `with_ids` 記得到 `DELETE` 但 log 只在 VM（json-file 3×10 MB）。
  **寫入順序：先寫一行（意圖）→ 跑 runbook → 補「done」**（學習者提議合併，導師確認）。先寫是關鍵：寫了沒做完 → 整份重做時補完；做完沒寫 → 那筆遺失。「done」只給當下的人看，不改變還原後的動作（學習者答對：整份重做是冪等的）；而且還原點之後標 done 的那幾筆正是被還原撤銷的，用 done 篩選反而會漏掉它們。
  **Step 4 smoke：選 A——演練專用 override**（學習者拍板）：只存在演練機上的 compose 檔（`APP_REGISTRATION_ENABLED: "true"`，加進 `COMPOSE_FILE`），在 VM 上對 `http://127.0.0.1` 跑 `scripts/smoke.sh`（prod override 只加 443、沒拿掉 `127.0.0.1:80`）。真的出事時不跑 smoke（會寫入帳號和連結、註冊關閉），改用唯讀檢查：已知短碼 302、已停用 410、`/readyz` 200。演練機不接 Elastic IP、不動 DNS，所以打開註冊外面碰不到。為什麼不是 B（理由學習者沒寫 → 導師補）：要改 CI 必跑的 `smoke.sh`，並多一步手產 BCrypt hash 的 SQL，只為了演練。被否決：C 不跑 smoke（偏離完成條件，寫入路徑沒驗證）。
  **順序調整（學習者同意）**：4a 導師先把新步驟寫進 `docs/deploy.md`〈Restore production〉（只有英文，標 not rehearsed）→ 4b 學習者照文件演練並計時 → 5 修差異、同步 `deploy.zh-TW.md`、兩段下架 runbook 加「先寫一行」。理由：任務要的是照 `deploy.md` 演練，另寫清單就測不到文件。
  **4a 寫法（導師定，待學習者審）**：真的還原與演練共用 10 步，差異標 **Rehearsal**；recovery 一律在 `pg-recover` 容器用唯讀 restore token（理由見 traps）；`docker compose create postgres` 建 volume（帶 compose label；先 `docker volume create` 只會警告 `not created by Docker Compose`，本機實測）；`\password` 設密碼（不進 history）；修資料（推序列、撤 token、重放下架紀錄的 SQL）→ `FLUSHDB` → 才 `up` 全部；重放時略過 `redis-cli DEL`／`curl`、停權的第 3 步（新 `JWT_SECRET` 已讓 access token 全失效）；RTO 量到第 10 步（備份恢復）結束。
  **GHCR pull token：選 B——存進密碼管理器**（學習者拍板，理由沒寫；導師推薦的是 A「不存、出事時重開」，判準是密碼管理器只放重新產生不了或沒它讀不到備份的東西）。原本沒存（學習者確認，其餘清單項目都在）。現有 PAT 看不到值 → 要新開一把、正式 VM 重新 `docker login`、刪舊的、存新的；到期時 VM 和密碼管理器要一起更新。真的還原後要換掉（舊 VM 也持有它）；演練機直接用（只能讀 image）。
  **Step 4b 前：下架紀錄筆記是空的 → 選 B——演練前至少 1 小時，在正式站用學習者自己的帳號建一個測試連結，照〈Take down a link〉下架並寫進筆記**（學習者拍板，導師推薦）。理由：筆記空著，第 6 步重放和第 9 步 410 檢查會照文件跑過去但沒驗證；B 用 5 分鐘讓「runbook → 紀錄 → 還原後 410」走一遍。代價：正式站多一筆停用的連結（code 不釋出）；還原後重放是 no-op（停用已封存進備份），測不到「復活後被修好」——那段由 Step 4a 的推論承擔。被否決：A 不處理（第 6、9 步要等真的出事才第一次跑）、C 演練前幾分鐘才下架賭沒封存（結果看運氣，同一份文件兩次結果不同）。GHCR token 已換（2026-11-30，classic PAT `read:packages`，到期 2027-02-28，`docker compose pull` 驗證後刪舊的）。
  **測試帳號：選 B——`psql` 找回學習者忘記的舊帳號、用 SQL 換密碼 hash**（學習者原本提議暫時打開正式站註冊；導師列 A 開註冊／B 找回＋換 hash／C SQL 新增，推薦 B，學習者拍板）。判準：不為了建一個帳號改正式站設定（兩次重建、開放期間任何人可註冊、忘了改回就 fail open）。hash 在筆電用 `docker run --rm -it httpd:2.4-alpine htpasswd -nBC 12 ""` 產生（互動輸入，不進 history；輸出開頭的 `:` 要去掉）。導師查證（scratchpad，2026-11-30）：Apache 2.4.71 產生的 `$2y$12$…`，spring-security-crypto 6.5.11 `BCryptPasswordEncoder(12).matches` 對的 true、錯的 false。
  **Step 4b 演練中的三個決策（2026-11-30）：** ①**版本：選 A——用正式站真正在跑的 tag**（從正式 VM 的 `deploy-history.log`；學習者拍板，理由「驗正式站真正在跑的版本」，導師補「還原和升版混在一起，出錯分不出是哪邊」；業界做法：還原時版本不動，升版另做）。被否決 B：照 `main` 最新 tag 還原（Flyway 會在還原的資料上跑新遷移）。②**PostgreSQL image：選 B——驗證底層相同就保留已還原的 volume**（學習者拍板，理由「規則的目的是防 glibc 不同，驗證相同就夠」）。驗法：`docker image inspect -f '{{range .RootFS.Layers}}{{println .}}{{end}}'` 兩邊 diff（輸出結尾會多一個空行，`wc -l` 多 1）＋`postgres --version`、`ldd --version`；結果 14 層底層 digest 相同，只有我們的 `RUN apt-get install pgbackrest` 層不同（建置時間不同）。被否決 A：清空臨時 bucket 重做第 4、5 步。③**smoke：選 B——版本對應的副本**（`sed` 從現行 `smoke.sh` 刪 refresh、logout，改用 login 的 `accessToken`，7 個 expect；`10f322b` 沒有 `smoke.sh`，login 回 `accessToken`＋空 `refreshToken`）；學習者理由「要驗正式站真正在跑的版本」，導師補 C（只做唯讀）不合完成條件。
  **Step 5 決策 1：部署版本記在 git——選 B（GitOps）**（學習者拍板，理由沒寫 → 導師補：A 密碼管理器筆記、C 每日把 `deploy-history.log` 複製到 R2 都是「事後另記一筆」，會和實際分岔，演練正是這樣出事；B 讓正式站只能從 git 的檔案取得版本）。**實作：compose override `docker-compose.versions.yaml`**（只寫 `app`、`postgres` 兩個 `image: …:tag@digest`），加進 VM `.env` 的 `COMPOSE_FILE`；`docker-compose.prod.yaml` 拿掉 `${IMAGE_TAG}@${IMAGE_DIGEST}`／`${POSTGRES_IMAGE_*}`，VM `.env` 不再放 4 個 `*_IMAGE_*`；部署＝改檔 → commit → `scp` → `up`，回滾＝還原到上一個 commit 的內容（學習者同意）。被否決的實作：另一個 env 檔＋`.env` 裡的 `COMPOSE_ENV_FILES`（**不生效**，Compose v5.6.0 scratchpad 實測：`.env` 裡的 `COMPOSE_ENV_FILES` 不被讀）；`--env-file` 兩次或 export `COMPOSE_ENV_FILES`（可用，但登入 shell、systemd 兩個腳本每個進入點都要設，漏一個就讀不到）。實測：`COMPOSE_FILE=base:prod:versions` 寫在 `.env`，第三個檔的 `image:` 蓋過、`build: !reset null` 照常。
  **Step 5 決策 2：選 A——在 Step 5 裡把正式站升到 `main`，不重做還原演練**（學習者拍板，理由沒寫 → 導師補：B 多一小時只多驗一行已在〈Disable an account〉11-26 演練過同型的 SQL；C 讓正式站繼續落後兩週、新部署流程沒機會實跑）。升級分兩次部署：先用同版本切到 versions 檔（只換機制），再換成 `main` 的版本。
  **Step 5：CI Summary 改印整行 `    image: …:sha-x@sha256:…`（選 A，導師寫、學習者審）**——兩個 workflow 的 *Deploy values*；理由：演練裡三個錯誤都出在手動處理值，拼接多一步就多一次出錯。
  **Step 5：部署 commit 的流程——選 A：部署 PR**（學習者拍板，理由沒寫 → 導師補：還原需要的是正式站當時的完整狀態（版本＋compose／nginx／ops 檔），只有 `main` 能保證；B 讓 `dev` 上未部署的改動混進還原，C 被 ruleset 擋（`main` 只能 PR、merge commit、`test`＋`smoke` 必過））。流程：feature 合併 → `image` 建好 X → `dev` 只多一個改 versions 檔的 commit（`git log origin/main..dev` 只能有它，否則 `main` 的程式碼會領先正式站）→ PR → 合併 → 從 `main` scp → `up`。代價：每次部署多一個 PR＋一輪 CI，合併後 `image` 多建一個用不到的 image。`deploy-history.log` 不再寫（versions 檔的 git 歷史取代）；回滾先改 VM 上的 versions 檔恢復服務，再開 PR 讓 `main` 跟上（短暫 `main` ≠ 正式站，可接受）。
- **第三方 image 的版本放哪（P4.7-01 Step 2，2026-12-02，學習者拍板，兩題理由都沒寫 → 導師補）：** 規則一句話：**`smoke` 測得到的釘在 base `docker-compose.yaml`，只在正式站跑的放 `docker-compose.versions.yaml`。**
  ① nginx、redis → **A：base `docker-compose.yaml`**（本機、CI、正式站同一行；Dependabot PR 改的那一行就是 `smoke` 跑的那一行）。被否決：B 只放 `versions.yaml`（base 仍浮動、`smoke` 看不到 PR 的改動）、C 兩邊都寫（同一值寫兩次，遲早只改到一處）。代價：更新 nginx／redis 要 `scp` 的是 `docker-compose.yaml`，不只 `versions.yaml`。
  ② rclone（`vault-copy`，只在 `prod.yaml`、`smoke` 不跑）→ **B：移到 `versions.yaml`**，`prod.yaml` 的服務定義不再寫 `image`（同 `app` 的寫法）。被否決：A 原地釘在 `prod.yaml`（版本分散到三個檔，且沒有規則推得出它該在那裡）。學習者抓到導師的選項表只寫了 A 的檔案數——B 也是分散的（兩個檔），推薦理由是「規則只有一條」，不是「不分散」。
  已查證：Dependabot `docker-compose` 的檔名規則 `(docker-)?compose(-\w+)?(?>\.[\w-]+)?\.ya?ml`（dependabot-core `docker/lib/dependabot/docker_compose/file_fetcher.rb`）三個根目錄 compose 檔都符合；它的 `YAML.safe_load` 能讀含 `!reset` 的 `prod.yaml`（拋棄式 `ruby:3.4-alpine` 實測，已刪）。
  ③ **tag 精度：B——寫到 patch 版號、Alpine 不寫小版號（`nginx:1.30.8-alpine@sha256:…`）**（P4.7-01 Step 3a，學習者拍板，理由「A 的 tag 永遠不變，開關打開就會凍住」）。被否決：A `1.30-alpine@…`（所有修補都是 digest-only，`docker_digest_only_update_suppression` 開著時永遠不開 PR）、C `1.30.8-alpine3.24@…`（Dependabot 只在相同後綴之間換，Alpine 小版號永遠要手動改）。代價：開關開著時，只有 Alpine 重建的修補要等到下一個 nginx／redis patch 版才一起到（2026-11 nginx 出了兩個 patch）。
  已查證（dependabot-core `docker/lib/dependabot/docker/tag.rb` `comparable_to?` 要求 suffix 相同；`update_checker.rb` `remove_precision_changes`／`digest_only_update_suppressed?` 只擋 comparable tag 的 digest-only）；Docker Hub：官方 image 的完整版號 tag 也會被重建（`redis:7.4.12-alpine` 2026-11-12 從 Alpine 3.21 換成 3.22）。
  ④ **Dependabot `docker-compose` 段（P4.7-01 Step 3c）：** `directory: /`、同其他段的 `cooldown: 7`／週一／`chore`，**不設 `groups`**（一個 image 一個 PR）。ignore：`san-zero/*`（自己 build 的 app、postgres 歸部署 PR；GHCR 私有，匿名 token 401；dependency name 不含 registry，見 `shared_file_parser.rb` `build_dependency`）、redis major（沿用「major 是專案」；8 的資料檔 7 讀不了）、**nginx minor＋major：選 A 留在 stable 1.30.x**（學習者拍板，理由沒寫 → 導師補：對外解 TLS 的 proxy，每個 PR 改動越小越敢部署；B 跟 mainline 等於推翻 P4-06 選 stable 的做法，換來的只是不用每年手動換一次）。代價：1.32 stable（約 2027-04）要手動換，寫進 `deploy.md` Expiry dates。業界：nginx 官方推薦 mainline，Debian／Ubuntu 等選 stable。
- **撤銷整個 family 前先鎖住「現在有效的那張」（P4.7-02 Step 3，2026-12-02，學習者拍板選方案 2；理由「方案 1 會漏掉新的 token」；尚未實作）：**
  `revokeFamily` 之前先 `SELECT … WHERE family_id = ? AND used_at IS NULL AND revoked_at IS NULL FOR UPDATE`（或 `FOR NO KEY UPDATE`，實測兩者都會等 `markUsed` 的列鎖）；**logout 和 reuse 偵測兩個入口都要做**。原理：進行中的換新一定鎖著這個 family 現在有效的那張（`markUsed` 正在改它），所以這條 SELECT 一定撞上它的鎖、被迫等到它 commit，之後的 `revokeFamily` 是新語句、新快照，看得到換新插入的列。
  被否決：方案 1「鎖交上來的那張」（審查與任務原文的建議）——交舊 token 時不撞鎖、不等，logout 和 reuse 偵測都漏（實測），B-01 D7「交這次登入的哪一張都要真的登出」在並發下不成立。方案 3「每個 family 一把專用鎖」（advisory lock 或新表一個 family 一列，換新也先拿）——沒有縫，但換新每次多 2 條語句、PostgreSQL 專用函式或 V6 migration、全專案拿鎖順序要一致否則死結（學習者沒寫不選 3 的理由 → 導師補：判準是不動換新這條最常跑的路徑，方案 2 剩下的縫要 client 在毫秒內完成一趟 HTTP 來回）。SERIALIZABLE（要寫重試）與「撤銷兩次」（只縮小視窗）不列入。
  剩下的縫（接受）：鎖完到 `revokeFamily` 開始之間，剛 commit 的換新把新 token 回給 client、client 又來換新（實測要在兩條語句間人為 `pg_sleep` 才重現）。**升級觸發：要做「登出所有裝置」這類更大範圍的撤銷 → 方案 3 這種「一組資料一把鎖」（例如鎖 `users` 那一列；登入新增 family 時也要拿）。**
  **port 方法回傳 `void`（Step 5，2026-12-03，學習者拍板「用 void 就可以了」）**：Spring Data 方法照框架回傳 `List`，adapter 丟掉結果。理由：鎖到幾列在並發時說明不了任何事（換新進行中 → 等完 0 列；已登出 → 不等也 0 列），回傳 `List` 會讓「空清單就跳過撤銷」寫得出來並編譯通過，`void` 讓它寫不出來。學習者先選 `List`、再答「我不知道」→ 導師直接給推論＋逐步表；學習者追問「兩種都可能鎖不到東西？」→ 三種情況表後拍板。
  實測（副本）：拿掉 `logout` 的 `@Transactional` → Hibernate 對帶鎖查詢丟 `TransactionRequiredException`（500，3 個既有 logout 測試紅），不會靜默失效；靜默的錯是鎖放在撤銷之後、鎖交上來那張、空清單就 return，三種都被 Step 4 的測試抓到。
- **reuse 偵測的 log（P4.7-03，2026-12-03，學習者拍板；筆記 `P4.7-03-reuse-detection-log.md`）：**
  ① **位置：`refresh` 裡 `.ifPresent(token -> …)` 的 block、`revokeFamily` 之後**——程式唯一確定「這是重放」且拿得到 `token` 的地方。被否決：`markUsed == 0` 之後（三種失敗都會記）、`revokeFamily` 裡（`logout` 也呼叫它 → 每次正常登出都多一行「疑似被偷」）、`GlobalExceptionHandler`（三種失敗共用一個不帶參數的 `InvalidRefreshTokenException`，B-01 對外只有一種 401，不為 log 拆例外）。
  ② **欄位：`familyId`、`familyUserId`**；`requestId` 由 MDC 自動帶；**不記** token 原文、`tokenHash`（和 DB 存的值相同 → log＋DB 一起外洩時是憑證索引，且不比 `familyId` 多回答任何問題）、email（PII，有 id 就夠，學習者的理由）。等級 WARN。
  ③ **過期、未知不記**：觸發次數由匿名者決定（換 IP 就繞過 refresh 的 rate limit）→ 灌爆 log、淹沒訊號，且沒有 `familyId` 可記；分布等 **B-20** 的 counter。
  ④ **欄位名的契約由 `RefreshTokenIntegrationTest` 釘住**（選項 1；`StructuredLoggingIntegrationTest` 不動，它只管「JSON、`requestId` 頂層」這種整體機制）。學習者沒寫理由，記錄的是導師判準：重放測試本來就要解析那一行，情境只寫一次。
  ⑤ **key 叫 `familyUserId`，不叫 `userId`**（Step 6 導師在 scratch stack 發現：請求帶有效 access token 時 `JwtAuthenticationFilter` 已把**呼叫者**的 `userId` 放進 MDC，同名 `addKeyValue` → 整行消失，見 traps）。選項 1；被否決：不記 userId（驗收標準要、營運者每次多查 DB）、`MDC.remove`（丟掉「誰發的請求」；違反 P3-04 ⑥「inner code 只 put」）。兩個值不同＝有人登入自己的帳號重放別人的 token。由 `refresh_shouldLogOneWarning_whenReplayCarriesAnAccessToken` 釘住（修之前實測紅：`Expected size: 1 but was: 0`）。
  ⑥ 測試：重放 → 恰好 1 行＋欄位對 DB＋整段輸出不含兩張 token 的原文與雜湊；第一次換新、過期、未知 → `isEmpty()`。改壞實驗（log 多放一份到 `markUsed == 0` 之後）→ 過期、未知、重放 3 紅，第一次換新綠（不進 `if`）。
- **撤銷只改還有效的 token：`revokeFamily` 的 UPDATE 加 `used_at IS NULL`（P4.7-05 Step 3，2026-12-04，學習者拍板選 1；2026-12-06 實作）：**
  成因（導師在拋棄式 PostgreSQL 16.15 實測）：READ COMMITTED 下，等過別人鎖的 UPDATE 會**先鎖住最新版本、再重新檢查 WHERE**，檢查失敗回 `UPDATE 0` 但鎖留到交易結束；只有在自己快照裡符合 WHERE 的列才會去鎖。同一張 R 並發重放時：排隊的請求（W commit 前開始 `markUsed`）回 0、握著 R → `lockValidTokens` 要 N；晚到的請求（W commit 後才開始）不鎖 R → `lockValidTokens` 握 N → `revokeFamily` 的 UPDATE 要 R → 環。P4.7-02 之前只有那條 UPDATE，依序先碰 R、手上沒鎖就排隊，不成環。
  為什麼選 1 就不會死結：撤銷只去等「在自己快照裡還有效」的列；用過的列不會變回有效 → `markUsed` 留下的那種鎖（在用過的列上）擋不到任何撤銷。實測（真程式碼副本，16 條執行緒、`@RepeatedTest(400)`、`taskset -c 0,1`）：現在 22/400 deadlock、選項 1 **0/400**；SQL 層 S6 證實 P4.7-02 的 race（交舊 token 登出、同時換新）仍補上。
  被否決：「整個 family（含用過的）`ORDER BY id` 先鎖」——教科書的一致順序，但漏算 `markUsed` 留下的隱形鎖：family 有更舊的已用 token A 時，排隊的請求順序 R→A→N、晚到的 A→R→N，仍死結（實測）；只有 R、N 兩列時不死結 → 既有並發測試會變綠、看起來像修好。選項 2「每個 family 一把總鎖」（advisory lock 或 session 表，換新也先拿）——結構上不可能死結、補 P4.7-02 的縫、`revoked_at` 意思不變，但正常換新每次多 1–2 條語句、要 PostgreSQL 原生 SQL 或 migration、每條新路徑都要記得先拿（忘了不報錯）→ 登記成 **B-26**（升級觸發同 P4.7-02：登出所有裝置這類更大範圍的撤銷）。選項 3「deadlock 時重試」——死結照樣發生（每次白等 `deadlock_timeout` 1 秒）、重試必須在交易外面、不符合任務的「修正順序」；業界當第二道防線，等 B-20 觀測到未知死結再考慮。
  學習者沒寫理由，先問了四個問題（`revoked_at` 留空會不會被誤會成還能用、`revoked_at` 還有沒有必要、換新會不會改 `revoked_at`、一般後端選哪個）後拍板，並要求「記錄清楚欄位意義」。導師判準：不動最常跑的正常換新（同 P4.7-02），一行拿掉成因。
  **代價與欄位意義（學習者要求記錄）：** 用過的 token 被撤銷後 `revoked_at` 仍是 NULL。三個欄位各管一件事，**單看任何一個都判斷不出「能不能用」**：
  - `used_at`：只有換新（`markUsed`）寫入＝「已經換過新的」。讀它的：換新條件（擋第二次換新）、reuse 偵測（`used_at` 有值＝重放）。
  - `revoked_at`：登出、reuse 偵測（P4.7-05 起只寫還有效的那張）、營運者 SQL（`docs/deploy.md` 停權、還原；仍是全部還沒撤銷的列）寫入＝「還沒換過，但被強制作廢」。換新**從不**寫它。不能拿掉：還有效的那張要靠它作廢——改填 `used_at` 會讓登出後 App 的重試被當成重放（撤銷＋竊取 WARN），刪列會丟紀錄、改壞 runbook。
  - `expires_at`：登入時決定，換新時原樣複製（一次登入最多 7 天）。讀它的：換新條件、每日清理（刪 `expires_at` 超過 7 天的列）。
  - 能用 ⇔ `used_at IS NULL AND revoked_at IS NULL AND expires_at > now()`（`markUsed` 的 WHERE）。數「還能用的 token」一律用這三個條件，**不要用 `revoked_at IS NULL`**：P4.7-05 之前就不成立（沒登出的 family 裡用過的 token `revoked_at` 也是 NULL），之後更不成立。`refresh_shouldRevokeTheWholeFamily_andLogOneWarning_whenUsedTokenIsReplayed` 的斷言已改成三個條件（`stillUsable`；舊的 `revoked_at IS NULL` 在選項 1 下 `expected: 0 but was: 1`）。釘住修正的是 `refresh_shouldReturn401ToEveryReplay_whenOneWaitsForTheWinnerAndOneArrivesAfterItCommits`（拿掉 `usedAt IS NULL` 就每次紅在 `late`）。V5 的 `-- NULL = not revoked` 註解不能改（migration 只能新增），說明寫在 `revokeFamily` 的 query 上。
- **Boot 4 遷移的目標與部署時機（B-21，2026-12-04 課中定案，學習者拍板）：**
  ① **部署時機：先不部署 P4.7-02／03，B-21 完成後一起部署**（選 B；被否決：A 先部署，讓回退目標含 race 修正）。學習者理由：正式站沒開放註冊、沒有其他使用者，回退後 race 重新出現也沒有受害者。接受的代價：正式站停在 `sha-6e6df29` 直到 B-21 部署；Boot 4 上線時一次跳過「P4.7-02/03＋#26 依賴升級＋Boot 4」。**重新考慮的條件：B-21 完成前打開註冊，或先做 B-19。** 結果：2026-12-04 同日部署 `sha-9dcb0a1`（含 P4.7-02/03）。
  ② **目標版本 4.1.x（當時 4.1.3，OSS 到 2027-07-31）**（選 A；被否決：4.2.0 立即部署——發布兩週、沒有 patch；4.2.0 開發、等 4.2.1 部署——部署日期由 Spring 發版決定）。學習者理由：8 個月後再升 4.2 是可接受的代價。springdoc 用 3.1.x–3.2.x（官方相容表：4.1.x → 3.1.x–3.2.x）。
  ③ **順序：先升 Boot、再升 Gradle 9**（任務原文寫反了）：Boot 3.5.16 只支援 Gradle 7.6.4+／8.4+，Boot 4.x 支援 8.14+ 與 9.x，現在是 8.14.8。（2026-12-04 查 docs.spring.io 兩個版本的 system-requirements。）
  ⑤ **springdoc 3.1.1，不用 3.2.1**（Step 2，學習者拍板，理由：「Jackson 是升版不是降版」）：scratchpad 副本 `dependencyInsight` 實測——3.2.1 的 swagger-core 3.0.0 要求 Jackson 3.2.3，被 Boot 4.1.3 的 BOM **降**到 3.1.8（用到 3.2 才有的方法時執行期 `NoSuchMethodError`，編譯看不到）；3.1.1 的 swagger-core-jakarta 2.2.55 要求 3.1.1 → 升到 3.1.8。判準：優先選依賴不會被 BOM 降版的組合。**更正（同日 Step 3）：** 導師當時只查了 Jackson 3。完整比較 runtime classpath 的降版：3.1.1 只有 Jackson 2（2.22 → 2.21，swagger-core-jakarta 自己用）；3.2.1 還有 **Boot 自己的模組 4.2.0 → 4.1.3**、Jackson 3、commons-lang3 → 3.1.1 仍是較好的選擇。副作用：swagger-core-jakarta 把 Jackson 2 帶上 compile classpath → 用 Jackson 2 的程式碼照樣編譯得過，啟動時才因為沒有 Jackson 2 的 `ObjectMapper` bean 失敗（`spring-boot-jackson2` 不在 classpath）。代價：B-21 合回 `dev` 後 Dependabot 會提議 3.2.x → Step 4 在 `dependabot.yml` 加 springdoc minor 的 ignore，升 Boot 4.2 時拿掉。
  ⑥ **Spring 7 的 `ProblemDetail.type` 預設 `null` → 自己補回 `about:blank`**（Step 3，學習者拍板選 1，沒寫理由；導師判準：任務驗收「被測試釘住的公開契約都要維持綠燈」，遷移只做遷移，契約要不要改另外決定）。三個出口：`ProblemDetailResponseWriter.write`、`handleUnexpected`（500）、覆寫 `ResponseEntityExceptionHandler.createResponseEntity`（框架例外，`type == null` 才補）。被否決：接受省略（RFC 9457 §3.1.1 不存在＝`about:blank`，但 README:199、8+ 個測試、可能的 client 字串比對都會變）。代價：Spring 從 advice 以外的地方產生的 `ProblemDetail` 補不到。導師副本實測：加上它與 5 個 `@AutoConfigureTestRestTemplate` 後 `check` 全綠（275/0）。改成省略的話登記成 Backlog。
  ⑦ **Dependabot：Boot 與 springdoc 的 minor 也 ignore，直到升 4.2**（Step 4，學習者拍板選 1，沒寫理由；導師判準：延續 ②）。gradle ecosystem 的 group 把所有 minor＋patch 合成一個 PR → 合回 `dev` 後第一個星期一就會帶來 Boot 4.2.0＋springdoc 3.2.1，推翻 ②；只 ignore springdoc minor（原計畫）不夠。4.1.x patch 照收。期限 2027-07-31 寫進 `docs/deploy.md`／`deploy.zh-TW.md`〈Expiry dates〉：拿掉兩行 `semver-minor`、Boot 與 springdoc 同一個 PR 升。被否決：不 ignore（下週就收到 4.2.0）、每次在 PR 留言 ignore（group PR 關掉會連其他 patch 一起丟、每週手動）。`gradle-wrapper`、foojay 的 major ignore 照任務原文拿掉（Gradle 10 會單獨開 PR，不相容時 CI 紅燈＝大聲）；Boot、springdoc 的 major ignore 保留。Gradle 9.9.3、foojay 1.0.0；`tasks.registering` 改 `tasks.register<Exec>`（Gradle 9.6 棄用、10 移除）。
  ⑧ **Java 棄用警告在 B-21 裡一起清**（Step 5a，學習者拍板選 A，沒寫理由；導師判準：同一類工作、脈絡還在）。`-Xlint:deprecation` 全部只有三處：`RequestIdFilter` 的 `org.springframework.lang.NonNull`（刪掉，Spring 7 用 JSpecify）、`IntegrationTestBase` 的 `org.testcontainers.containers.PostgreSQLContainer<?>` → `org.testcontainers.postgresql.PostgreSQLContainer`（不再泛型）、`ProblemDetailResponseWriterTest` 的 Jackson 3 `asText()` → `asString()`（4 行）。被否決：登記 Backlog。
  ⑨ **`main` 的 CI 因 P4.7-02 的偶發 deadlock 紅燈 → rerun、照常部署 B-21，deadlock 登記成 P4.7-05（xhigh）**（Step 5c，學習者拍板選 1，沒寫理由；導師判準：B-21 已驗證、deadlock 是 `main` 上既有的問題；P4.7-02 修的 race 讓登出後 token 仍有效，deadlock 最壞是一個 500、撤銷照樣完成）。被否決：先修再部署（正式站繼續缺 P4.7-02 的修正，多等一堂 xhigh 課）。這也撤回了 ①「B-21 完成後一起部署」裡隱含的「部署內容已全部驗證」：部署內容多了一個已知的 deadlock。
  ④ **在 `feat/boot-4` branch 上做，部署時才合回 `dev`**（選 1；被否決：直接在 `dev` 上做——遷移期間 Dependabot 開向 `dev` 的修補會被 Boot 4 卡住）。學習者先問「遷移需要這麼久？」→ 導師數範圍後估 3–6 堂課、一到兩週，學習者仍選 1，沒寫理由。接受的代價：要定期把 `dev` 合進來；開 draft PR 到 `dev` 讓 CI 每次 push 跑 `test`＋`smoke`。
- **匿名建立短網址（B-19，2026-12-06 – 12-10 課中定案，學習者拍板；commits `c13004e`、`99863eb`、`f1485e2`、`1fd38aa`、`06b13a1`、`f3e1361`、`4657305`＋Step 7 的文件 commit；筆記 `B-19-anonymous-links.md`）：** 理由欄標「導師補」的，是學習者只選了選項。
  ① **D1 匿名＝沒帶 `Authorization` header**（被否決：「沒有有效身分」——過期或無效的 token 會悄悄變成匿名，正當的登入使用者拿到一條無主連結而不自知）。帶了任何 header 但不是有效 token → 401（RFC 6750 §3.1）。**同一個定義寫在兩處，要一起改**：`SecurityConfig` 的 `access(…)` 規則（`loggedIn || (enabled && header == null)`；`loggedIn` 要排除 `AnonymousAuthenticationToken`，它的 `isAuthenticated()` 是 `true`）與 `RateLimitFilter` 的 `anonymous-create` policy（`createUrl` 且沒有 header）；垃圾 header → 401、絕不是 201，由 `AnonymousRateLimitIntegrationTest` 釘住。
  ② **D2 開關關時匿名 POST → 401**（和 B-19 之前一模一樣，登入後再送會成功）。**D3 開關在授權規則檢查，不在 service**（導師補：只有一條建立路徑、401 是現成的）；代價：service 不知道開關，`email == null` 就當匿名 → 「關 → 401、沒寫入」由 `SecurityRoutingIntegrationTest` 釘住。開關 `app.anonymous-links.enabled`：yaml `false`＋`@Value(…:false)`＋`ApplicationYamlTest`，fail closed 同 B-17。
  ③ **service 規則（Step 3）**：期限＝`min(請求的 expiresAt, now + ttl)`，沒送就是 `now + ttl`，`now` 來自注入的 `Clock`（`createdAt` 也改用它）；回應的 `expiresAt` 是存進 DB 的值。**D5 ttl 上下限 `@DurationMin(hours = 1) @DurationMax(hours = 24)`，預設 24h**（導師補：設定只能把期限調短，要放寬得改程式、走 review）；`AnonymousLinkProperties` 放 `application/config/`。**D4 匿名帶 alias → 401＋`WWW-Authenticate: Bearer`＋`/problems/login-required`（title `Login Required`）**（導師補：登入就能解決＝D2 的規則；被否決 403／400／忽略 alias）。type 名的判準（學習者）：client 要做的只有登入一件事，以後別的匿名限制可以共用。alias 檢查排在「alias 是否已存在」之前（不把人引錯方向；alias 本來就公開，不是 B-17 那種列舉問題）。
  ④ **D8 每個來源的匿名額度 `rate-limit.anonymous-create`：5、每小時補 1（一天最多 29）**；policy 排在 `generate-short-code` 前面（`findFirst`，排後面永遠用不到也不報錯）。`IntegrationTestBase` 第七、八組 capacity 調到 50（開關關著的共用 context 也會扣）。
  ⑤ **全站額度（Step 5）**：**D6 記憶體**（學習者：可以接受代價；升級觸發＝第二台機器，B-02）；**寫法 2：port `domain/port/AnonymousLinkQuota`（`boolean tryAcquire()`）＋adapter `InMemoryAnonymousLinkQuota` 自己持有 `Bucket`，不是 bean**（學習者理由：fail open 的邏輯不該跑進 `UrlService`；也避開第二個 `Bucket` bean 的 T5）。扣的位置在 alias 檢查之後、`nextId()` 之前（學習者兩個理由都寫對：前面會白扣、後面每次打 DB；`save` 失敗不退額度，接受）。**D7 用完 → 429 `/problems/anonymous-quota-exhausted`（title `Anonymous Quota Exhausted`），不給 `Retry-After`**（導師補：秒數不是承諾；給了要讓 service 知道演算法或讓 port 變複雜）。被拒絕時 WARN 只記第 1 次和每 1000 次（`AtomicLong`，同 `ClickService`）。**全站 C＝20、R＝100／24h → 任何 24 小時 ≤ 120**（學習者理由：作品集 demo 夠用、可疑連結少；被一個人用光是預期的失效方式，登入者不受影響）。設定 `rate-limit.anonymous-quota`（學習者：流量控制參數放一起）。constructor 收整包 `RateLimitProperties`（寫法 A）由學習者維持，改成只收 `AnonymousQuota` 的寫法 B 留給 B-02 改 adapter 時再評估。
  ⑥ **D12 被檢舉時靠 log 找建立者**：`save` 之後寫一行 INFO `Anonymous link created`＋`shortCode`（`requestId` 由 MDC 帶）→ nginx `rid=` → IP（導師補：只靠時間同一秒分不出；存 /64 進 DB 和 P4.5-02 不一致）。log 量的上限來自全站額度，所以這行必須在 `save` 之後。代價：**重建容器會丟掉 log**（演練發現）→ 只能追到上次部署，〈Turn off anonymous links〉第一步先存檔。
  ⑦ **D10 正式站的開關寫死在 `docker-compose.prod.yaml`**（同 B-17；導師補理由）；緊急關閉＝先改 VM 的檔＋`up -d`，當天補 PR。**D9 不加「匿名」欄位**（`user_id IS NULL` 也代表擁有者被刪；升級觸發：做刪帳號，或改用 DB 計數）。**D13 專用網域記成升級觸發（網域第一次被標記）**，寫進 README 的已知限制。OpenAPI 用 `OperationCustomizer` 產生 `security: [{}, {"bearerAuth": []}]`＋description（導師補：工具照 `security` 做事）。
  ⑧ **部署（Step 7，2026-12-10）**：**正式站先不打開**（選 B，release toggle：程式碼先上線、開關關著，前端做好再打開；導師補：價值要等前端，現在打開只累積風險）。**`smoke.sh` 不加匿名步驟**（選 A；導師補：它測正式站開著的主要流程，接線壞掉是 fail closed）——升級觸發＝打開正式站的那個 PR，同時加「201＋302」、`ci.yml` 的 `.env` 與還原演練的 override 各加一行。**部署第 5 步加一行匿名 POST 預期 401**（選 B；同 register 那行的原則：驗證實際狀態），回 201 → 先關、再查原因、再下架 `deploy-check` 那條；打開之後這行要換成不寫入資料的檢查。打開那天的 PR 還要改 README ×2 的「closed on the live site」、`docs/deploy*.md`〈Known gaps〉。**既有的兩個 401（`invalid-credentials`、`invalid-refresh-token`）沒帶 `WWW-Authenticate` → 登記 B-27**（選 A，不在 B-19 處理）。
- **我的短網址列表＋分頁（B-04，2026-12-11 – 12-12 課中定案，學習者拍板；commits `50dc75e`、`3498dd3`、`2a12c88`、`8455f0a`、`2c68160`、`7d7dbcd`、`4991c63`；筆記 `B-04-list-and-pagination.md`）：** 理由欄標「導師補」的，是學習者只選了選項。
  ① **D1 offset 分頁**（導師補：個人列表、規模小、前端要頁碼；升級觸發：單一使用者的深頁變慢，或前端改無限捲動 → keyset）。**排序用白名單（學習者推翻導師的「固定新的在前」）**，白名單先只放 `created`（學習者自己提出）：`sort=created`（預設，對應 `ORDER BY id`——`created_at` 可能相同，`id` 唯一）、`direction=asc|desc`（預設 `desc`）。加值不是 breaking change。
  ② **D4 預設 20、上限 100；超過範圍拒絕（400），不夾住**（導師補：夾住把 client 的錯藏起來）。`@Min(0) page`、`@Min(1) @Max(100) size`。
  ③ **port 收 `PageQuery(page, size, SortField, SortDirection)`、回 `PageResult<T>(items, total)`，都在 `domain/model`**；Spring 的 `Pageable`／`Page` 只在 adapter（`ArchitectureTest.domain_has_no_spring` 守）。adapter 用沒有 `default` 的 `switch` 把 enum 對到 `"id"`／`Sort.Direction`。`findAllByUserId` 刪掉。**D2 回 `total`**（導師補：前端要頁碼；升級觸發：`count(*)` 變慢 → `Slice`／`hasNext`）。
  ④ **回應 `{items, page, size, total, totalPages}`**（扁平），每筆 `shortCode, originalUrl, customAlias, createdAt, expiresAt, active`（不放 `id`、`userId`）；停用、過期都列出；超過最後一頁 200＋空 `items`；**D8 不附點擊數**（N+1）。帳號不存在 → 401（同 `deactivate` 的 `getAuthenticatedUser`）。
  ⑤ **參數錯誤一律 `/problems/validation-error`＋`errors`**：覆寫 `handleHandlerMethodValidationException`（兩層攤平、依 field 再 detail 排序）與 `handleTypeMismatch`（`detail` 固定 `"has the wrong type"`，不拼輸入值）。**4-4 enum 不分大小寫用 Converter**（`interfaces/rest/SortParamConfig`，`toUpperCase(Locale.ROOT)`；導師補：允許的值只寫在 enum 一處；不選 `String`＋`@Pattern`）。**OpenAPI 的 enum 值保留大寫**（A；導師補：同一個「只寫一處」判準），說明寫「不分大小寫」。
  ⑥ **V6 `idx_urls_user_id_id (user_id, id)`**：列表兩個方向、`count(*)`、外鍵 `ON DELETE SET NULL` 共用；普通 `CREATE INDEX`（表小；升級觸發：大到建 index 要好幾秒 → `CONCURRENTLY`，要處理 Flyway 的交易）。學習者自己跑過前後兩輪 `EXPLAIN`。
  ⑦ **`smoke.sh` 不加列表**（B；導師補：smoke 只放 `check` 看不到的；升級觸發：前端「我的連結」頁上線）。README 兩份由導師寫（分工 B）、學習者審。

- **前端放在哪個網址（前端前置 問題 1，2026-12-12 課中定案，學習者拍板；任務編號待問題 4 登記）：** 前端放在獨立子網域 **`url-app.sanzero.me`**；短連結與 API 留在 `url.sanzero.me`（已發出的短連結是公開承諾，不能搬）。
  - 否決「同網域＋前綴 `/app/...`」與「同網域＋保留字」：nginx 不連資料庫，只能靠路徑字串分辨頁面與短碼；「先問 app、404 才給頁面」擋不住先註冊的 alias（302 原樣轉回 → 釣魚）。保留字還要擋**產生的**短碼：Base62 序號遲早拼出單字（`login` = id 165,899,861，`stats` = 270,503,476；以 `a` 開頭的永遠不會產生，`a` 是 0、前導 0 不寫——B-06 若改成固定長度補位，這條就不成立）。
  - 否決「前端 `url.sanzero.me`、後端 `url.be.sanzero.me`」：舊短連結要嘛斷、要嘛前端轉單段路徑 → 撞名回來。否決 `url.app.sanzero.me`：第二層子網域不在 Cloudflare 免費 Universal SSL（只涵蓋 `sanzero.me` 與 `*.sanzero.me`），要付費 ACM。選 `url-app`：免費且看得出是哪個專案（學習者理由）。
  - 代價（接受）：跨來源 → 要 CORS。`SecurityConfig` 現況下預檢 `OPTIONS` 落到 `anyRequest().authenticated()` → 401，真正的請求不會送出；所以預檢要在驗證之前回答，來源用 allow-list（只有 `https://url-app.sanzero.me`＋本機開發來源），`exposedHeaders` 至少 `X-Request-ID`、`Retry-After`。`RateLimitFilter` 的規則都綁方法，`OPTIONS` 不被限流。VM 的 Origin CA 憑證只發給 `url.sanzero.me`：前端若也放這台 nginx，要再發一張（免費）。前端放 VM 還是 Cloudflare Pages 留到拆任務時決定。
- **token 存放（前端前置 問題 2，2026-12-12 課中定案，學習者拍板「localStorage 太危險，BFF 太重」）：** access token 只放前端的 JavaScript 變數（記憶體）；refresh token 改用 `HttpOnly; Secure; SameSite=Strict` 的 cookie（原定 `Path=/api/auth`；P5-02 改成 `__Host-` 前綴＋`Path=/`，見「refresh cookie 的名字與 Path」）。重新整理頁面時前端先呼叫 refresh 拿新的 access token。
  - 成立條件（實作時守住）：login 與 refresh 的回應 body **不再帶 `refreshToken`**——留著的話 XSS 從回應就讀得到，HttpOnly 白做；這是 JSON 契約的 breaking change，`scripts/smoke.sh` 改用 curl 的 cookie 檔，README／OpenAPI 一起改。refresh 與 logout 從 cookie 讀 token，並要求一個自訂 header（沒帶 → 401）：HTML 表單送不出自訂 header，`fetch` 帶了就會觸發預檢，而 CORS allow-list 只有 `https://url-app.sanzero.me`——這一道擋同 site 子網域（`blog.sanzero.me` 之類）的 CSRF，`SameSite=Strict` 只擋跨 site。CORS 要允許帶 cookie（allow-credentials＋精確來源，不能 `*`）。Spring Security 的 CSRF token 維持關閉，改用自訂 header 防禦。
  - 解決與沒解決（學習者追問「2 有確實解決嗎」時列的表）：✅ XSS 帶走 refresh token 離線用 7 天；❌ XSS 讀走記憶體裡的 access token（15 分鐘，只有 BFF 能消掉）；❌ XSS 在分頁開著時借瀏覽器動手——三個選項都擋不住，靠輸出跳脫、套件管理、CSP（前端與 nginx 的任務）；多分頁同時換新是問題 3。
  - 否決：body＋localStorage（XSS 帶走一次 7 天的登入，關分頁也沒用；OWASP 不建議）；BFF（多一個伺服器元件與 session 儲存，比 2 多得到的只有「15 分鐘 access token 不會被帶走」）。
  - 實作時再定的五項 → P5-02 全部定案（`Max-Age`＝登入剩餘時間、logout `Max-Age=0`、`X-CSRF-Protection`、`__Host-refresh_token`＋`Path=/`），見下方 P5-02 各條。
- **多分頁同時換新（前端前置 問題 3，2026-12-12 課中定案，學習者拍板選「前端排隊」，要求記下原因與代價；理由為導師提出的判準，學習者同意）：** 前端用 **Web Locks API** 包住每一次 refresh（所有分頁共用同名的鎖，一次一個；拿到鎖才送，回應的 `Set-Cookie` 處理完才放），後端 **不加寬限期**，B-01「用過的 token 再出現 → 撤銷整個 family」維持原樣。
  - 為什麼要做：問題 2 之後 access token 在記憶體、每個分頁各一份，每開一個分頁就要 refresh 一次；cookie 共用 → 兩個分頁同時拿同一顆 → 後到的被當重放 → 撤銷會連剛發給前一個分頁的新 token 一起撤（它還有效）→ 兩個分頁都登出。
  - 原因：誤登出的根源是客戶端同時發送，就在客戶端修；後端的安全不變式（重放即撤銷、沒有寬限期）不為前端問題放寬；寬限期還會讓 N 秒內小偷的重放偵測不到，並且要重驗 P4.7-02、P4.7-05 的鎖與交易時序、改釘住 B-01 的測試。
  - 代價（接受）：伺服器已換新、回應卻在路上遺失（斷網、請求途中關分頁）→ 瀏覽器還拿著用過的 token → 下次換新被登出。少見；升級條件沿用 B-01：使用者回報被誤登出 → 再考慮後端寬限期（業界：Auth0 Reuse Interval 預設 0 秒、Okta grace period 預設 30 秒）。另一個代價是前端每次 refresh 都多一層鎖，漏包一處不會報錯（見 `traps.md`）。
  - 否決：後端寬限期（上述代價）；兩個都做（寬限期的代價全收）。
- **前端分工與任務（前端前置 問題 4，2026-12-12 課中定案；2026-12-17 P5-04 Step 5 學習者改成 B）：** **現行：`frontend/` 的程式碼全部由導師寫（含 P5-04 的 `src/api` 和它的 Vitest 測試），學習者逐段審；設計決策（P5-04 問題 3～5 等）仍由學習者拍板。** `backend/src` 照舊由學習者寫（鐵律）；`frontend/` 以外的檔案（CI、nginx、runbook、`smoke.sh`）照 Quality Contract 1 在各任務開課時再問。改的原因：學習者很少寫 TypeScript／JavaScript——介紹卡（型別、Vitest、`vi.resetModules`）和預測題都答對，但看完 `client.ts` 的規格與一份平行範例後說「前端這裡都給你寫」。原本的定案（選 C）：學習者寫交界層（API client、access token 放記憶體、refresh＋Web Locks、依 problem `type` 分流、`Retry-After`），理由是三個決定（cookie、自訂 header、Web Locks）全落在交界層，最值得親手寫；當時否決 A 全部自己寫（時間花在框架與樣式）、B 全由導師寫（交界層沒親手做過——現在接受的代價）。任務登記為 `analysis.md` 的 **Phase 5 — Frontend**（P5-01～P5-07，放在 Backlog 之前），Backlog 的 Suggested order 改指向它。
- **CORS 由誰回答預檢（P5-01 問題 1，2026-12-12 課中定案，學習者拍板選 1；只選了選項，理由為導師提出的判準）：** 用 Spring Security 的 `http.cors(...)`＋`CorsConfigurationSource` bean：`CorsFilter` 排在 security chain 前段（`HeaderWriterFilter` 之後，早於 `RateLimitFilter`、JWT filter、`AuthorizationFilter`），自己回答預檢、不往下傳。理由：預檢不帶憑證，必須在驗證之前回答；filter 層的 401（P5-04 靠它觸發 refresh）和 429（`Retry-After`）也要帶 CORS header，前端才讀得到；allow-list 要在 `./gradlew check` 裡測得到。
  - 實測（scratchpad 副本，MockMvc）：現況預檢 → 401、沒有任何 `Access-Control-*`；只在 `UrlController` 加 `@CrossOrigin` → 仍是 401（請求到不了 `DispatcherServlet`）。
  - 否決：2 `OPTIONS /**` `permitAll`＋MVC `@CrossOrigin`（MVC 的 CORS 在 filter 之後才跑 → filter 層的 401／429 沒有 CORS header，前端只看到網路錯誤；所有路徑的 `OPTIONS` 免驗證）；3 nginx `map $http_origin`（`check` 測不到、`bootRun` 沒有 CORS、漏 `always` 則 4xx 沒有 header）。
- **CORS 的 header 內容（P5-01 問題 2，2026-12-12 課中定案；選擇題全對但沒寫理由，理由導師補；`Max-Age` 學習者拍板選 3）：** `allowedOrigins` 只寫確切來源，**不用 `allowedOriginPatterns`**（`https://*.sanzero.me` 會讓被攻破的同 site 子網域通過預檢、帶 cookie 讀到 refresh 回應裡的 access token，P5-02「自訂 header 逼出預檢」的防線也跟著失效；Spring 對 `*`＋credentials 丟的例外訊息正是建議改用 patterns——別照做）。`allowCredentials(true)`：login（跨來源的 `Set-Cookie` 只在帶 credentials 模式＋`Allow-Credentials: true` 時才被存）、refresh、logout 都要；`Authorization` 不算 credentials，靠 `allowedHeaders`。`allowedMethods` = `GET, POST, DELETE`（只放用得到的：新增方法時逼人回來看 CORS）。`allowedHeaders` = `Authorization, Content-Type`（`application/json` 不在預設允許的 Content-Type 內；P5-02 的自訂 header 在那個任務加）。`exposedHeaders` = `X-Request-ID, Retry-After`（沒開放時 `headers.get` 靜默回 `null`，DevTools 卻看得到）。`Max-Age` = 7200 秒（Chromium 的上限；不設＝規格預設 5 秒、幾乎每個請求多一個到雪梨的來回；86400 在 Chromium 被截成 2 小時、Firefox 用滿 24 小時，行為不一致）。代價：方法／header 清單的變更最多 2 小時才到每個瀏覽器；移除來源不受影響（真正請求的回應已沒有 `Allow-Origin`）。
  - 對照（2026-12-12 實測 `api.github.com` 的預檢）：`allow-headers` 明列、`expose-headers` 含 `Retry-After` 與 `X-GitHub-Request-Id`、`max-age: 86400`、`allow-origin: *`（只用 token、不用 cookie）。
  - Spring 事實（spring-web 7.0.11 原始碼）：`maxAge` 為 null 時不送 header；`*`＋`allowCredentials` 在第一個跨來源請求才丟 `IllegalArgumentException`（`checkOrigin`），不是啟動時；來源不在名單 → `DefaultCorsProcessor.rejectRequest` 回 403 純文字 `Invalid CORS request`（預檢和真正的請求都是）。Boot 4.1.3 沒有給 MVC 用的全域 CORS 屬性（只有 `management.endpoints.web.cors.*`）。Security 7.1 只要有 `UrlBasedCorsConfigurationSource` bean 就自動套 `http.cors()`（`HttpSecurityConfiguration.applyCorsIfAvailable`）。
- **CORS allow-list 的來源與預設值（P5-01 問題 3，2026-12-12 課中定案，學習者拍板選 1；理由為導師提出的判準）：** 自訂屬性 `app.cors.allowed-origins`（Boot 沒有給 MVC 的全域 CORS 屬性）。`application.yaml` 預設**空清單**（沒有任何跨來源）；正式站在 `docker-compose.prod.yaml` 寫死 `https://url-app.sanzero.me`；本機由 `.env.example` 開 `http://localhost:5173`（Vite 開發伺服器預設；P5-03 換工具就改），`docker-compose.yaml` 以 `${APP_CORS_ALLOWED_ORIGINS:-}` 傳入——與 B-17／B-19 同一套。判準：設定寫錯要壞得大聲（前端全失效），不要壞得安靜（多開放一個來源）。
  - 否決：2 預設放正式站來源（值藏在 image 裡、改要重 build、違反「正式站的值寫在 `docker-compose.prod.yaml`」慣例）；3 兩個都放（正式站接受 `http://localhost:5173` → 使用者電腦上任何在 5173 開頁面的程式，例如惡意套件啟動的開發伺服器，都能帶 cookie 讀 API）。
- **來源不在名單時的 403（P5-01 問題 4，2026-12-12 課中定案，學習者拍板選 1；理由為導師的判準）：** 沿用 Spring 預設——`CorsFilter` 對來源／方法／header 不在名單的預檢**和真正的請求**都回 403、純文字 `Invalid CORS request`（沒有 `Content-Type`），是錯誤契約（全部 problem+json）唯一的例外，要寫進錯誤契約的說明，免得有人「修」它。理由：沒有 `Allow-Origin` 的回應瀏覽器不交給 JavaScript（只見 `TypeError: Failed to fetch`），讀得到 body 的只有自己偽造 `Origin` 的非瀏覽器客戶端。
  - 實測（scratchpad，MockMvc）：`CorsFilter` 先寫 header、後面的 filter 不清 → filter 層的 401、429（含 `Retry-After`）和 advice 的 400 都帶 `Allow-Origin`＋`Expose-Headers`＋`Allow-Credentials`；連續 60 次預檢仍 200（不被限流）；設定只註冊 `/api/**` 時 `GET /{code}` 不經 CORS 處理。
  - 否決：2 自訂 `CorsProcessor` 回 problem+json——`http.cors()` 不能換處理器，要自己 `new CorsFilter`；兩個不報錯的重複註冊坑（`CorsFilter` 做成 bean → Boot 另外註冊在 `/*`；來源 bean 型別是 `UrlBasedCorsConfigurationSource` → Security 7.1 自動再加一個 `CorsFilter`）；`rejectRequest` 只拿得到 response，`instance` 要另想辦法。
- **allow-list 怎麼交給 `http.cors`（P5-01 Step 2，2026-12-13 課中定案，學習者拍板選 2，「判準和導師一樣」）：** `SecurityConfig` 的 **private 方法**（不是 `@Bean`）組 `CorsConfiguration`（值見「CORS 的 header 內容」），`UrlBasedCorsConfigurationSource` 只註冊 `/api/**`，用 `http.cors(cors -> cors.configurationSource(corsConfigurationSource()))` 明確傳入。判準：設定的來源寫在呼叫它的地方，不靠名字的約定。否決 1 `@Bean corsConfigurationSource`＋`withDefaults()`（官方範例；方法名就是設定的一部分，改名後預檢 200 但沒有任何 CORS header，見 `traps.md`；型別是 `UrlBasedCorsConfigurationSource` 還會觸發 7.1 的自動套用）。`/api/**` 而不是 `/**`：最小權限（點連結的 GET 導航不帶 `Origin`，兩者對轉址都無影響；`/**` 只會讓別站 `fetch` 短網址從 302 變 403）。
- **Set-Cookie 在哪一層組（P5-02 問題 1，2026-12-13 課中定案，學習者拍板選 B；理由導師補）：** `AuthController`（interfaces 層）組 cookie，`AuthService` 照舊回 `TokenPair`，body 只放 access token。否決 A `AuthService` 回 cookie 字串（Set-Cookie 是「token 怎麼經 HTTP 送」的細節；換送法——B-07 OAuth、要 body 的客戶端——不該動 service；ArchUnit 不擋，靠分層判準）；否決 C filter 把 body 的 `refreshToken` 搬進 cookie（要緩衝並改寫每個回應的 JSON；欄位改名時 filter 靜靜不搬，token 留在 body——正是要防的靜默失敗）。
- **refresh cookie 的名字與 Path（P5-02 問題 2，2026-12-13 課中定案，學習者拍板選 3；理由為導師提出的判準）：** 名字 `__Host-refresh_token`、`Path=/`（推翻前置課的 `Path=/api/auth`——當時已註明前綴實作時再定）。伺服器只讀這個名字。
  - 擋的攻擊（cookie tossing）：被攻破的兄弟子網域（`blog.sanzero.me`，也是 https）回 `Set-Cookie: refresh_token=X; Domain=sanzero.me; Path=/api/auth/refresh`，X 是攻擊者自己帳號的 token。瀏覽器把 Path 較長的同名 cookie 排在前面（curl 8.24 實測同樣排序），Spring `@CookieValue` 取第一個名字相符的（`WebUtils.getCookie`，spring-web 7.0.11 原始碼）→ 第一次 refresh 進攻擊者帳號（使用者 15 分鐘內建立的短網址記在攻擊者名下），之後每次 refresh 都先送已用過的 X → 401，重新登入也一樣，X 留著就撐不過 15 分鐘。`SameSite=Strict` 不擋（`url-app` → `url` 同 site）。
  - `__Host-`：瀏覽器只接受帶 `Secure`、從 https 寫入、**沒有 `Domain`**、**`Path=/`** 的 → 兄弟子網域寫不進 url 的 `__Host-` cookie，一台主機同名只有一個（沒有 Path 排序可利用）。
  - 代價（接受）：url.sanzero.me 每個帶 cookie 的請求都送出它（例如在前端點自己的短網址）。只有 refresh／logout 讀它，其他端點只看 `Authorization` → 送到別處換不到權限；收的只有自己的 nginx 與 app（`default.conf` 的 `log_format` 沒有 cookie，2026-12-13 查過）；轉址不會帶給目標網站。剩下的風險：日後有人在 nginx log 加 `$http_cookie` 或寫印全部 header 的除錯 filter → 每個請求都洩漏（`Path=/api/auth` 時只有兩個端點）。logout 清 cookie 也要 `Path=/`（cookie 的身分＝名字＋主機＋Path）。
  - 否決：1 `refresh_token`＋`Path=/api/auth`（兄弟子網域與被竄改的 http 頁面都能塞）；2 `__Secure-refresh_token`（只擋 http 頁面寫入，兄弟子網域同樣是 https，照樣塞得進）。
  - 業界：OWASP Session Management Cheat Sheet〈Cookie Name Prefixes〉：`__Host-`「Recommended for session IDs」、`__Secure-`「Use only when subdomain sharing is required」；GitHub 的 `__Host-user_session_same_site`（2026-12-13 讀過兩頁）。curl 8.24 對 `http://127.0.0.1`、`http://localhost` 也接受並送回 `__Host-`／`__Secure-`／`Secure` cookie（視為安全來源；scratchpad 實測）→ `smoke.sh` 走 http 不受影響。
- **refresh cookie 的 `Max-Age`（P5-02 問題 2，2026-12-13 課中定案，學習者拍板選 3；理由為導師提出的判準）：** 每次 Set-Cookie 都寫**這次登入剩下的時間**（family 的 `expiresAt − now`；換新沿用同一個 `expiresAt`，所以 cookie 和登入同時消失）。`TokenPair` 多一個欄位帶它出來（`issueTokenPair` 手上本來就有 `expiresAt` 和 `now`），controller 交給 `ResponseCookie.maxAge(Duration)`（spring-web 7.0.11 寫出 `Max-Age` 和換算出的 `Expires`）。
  - 否決 1 不設（session cookie）：OWASP〈Expire and Max-Age Attributes〉「do not rely on browser closure to end an authenticated session」「Browsers with session restore can retain session cookies after they close」，MDN 同樣警告；沒開還原的人每次重開都要登入，和 README「7 天內不用密碼」不一致。否決 2 固定 7 天：第 6 天換新 → cookie 留到第 13 天、token 第 7 天就死，第 7～13 天一直送死 token（結果仍是 401 → 登入頁，但 cookie 寫的期限不是真的，讀程式的人會誤會成「每次換新延長 7 天」）。
- **自訂 header 的名字（P5-02 問題 3，2026-12-13 課中定案，學習者拍板選 3、用導師舉的名字；理由為導師提出的判準）：** `X-CSRF-Protection: 1`，伺服器**只檢查存在**（OWASP CSRF Cheat Sheet〈Employing Custom Request Headers for AJAX/API〉：「any arbitrary key-value pair」「checks for the existence of this header」；任何不在 CORS 安全清單的 header 名都會觸發預檢，值無關）。名字只用 `-`：nginx 預設 `underscores_in_headers off`，名字有底線的 request header 被當成無效而丟掉。
  - 為什麼需要（P5-02 之後）：refresh／logout 不再有 JSON body → 沒東西逼出預檢；被攻破的 `blog.sanzero.me` 用自動送出的表單（或 no-cors `fetch`）就能讓瀏覽器帶著 `__Host-refresh_token` 送出（同 site，`SameSite=Strict` 不擋；`__Host-` 只管誰能**寫**，不管誰能讓瀏覽器**送**）。blog 讀不到回應（不在 CORS 名單），得到的是副作用：refresh → 和前端的換新撞上就是重放 → 整個登入撤銷；logout → 直接登出。
  - **更正（2026-12-15 scratchpad 實測；導師在課中講錯）：** 上一條的「副作用已經發生」在現在的程式不成立。瀏覽器確實會送出（CORS 只擋 JS 讀回應），但現代瀏覽器的跨來源 POST 都帶 `Origin`（Fetch 標準；值可能是 `null`），而 Spring 的 `CorsFilter` 對**實際請求**也檢查它：不在名單 → 純文字 `403 Invalid CORS request`，chain 停在那裡（`DefaultCorsProcessor.handleInternal` → `rejectRequest`；`CorsFilter` 在 `!isValid` 時 return）。實測（`IntegrationTestBase` 的名單只有 `url-app`）`POST /api/auth/logout`＋cookie：blog 不帶 header → 403、blog 帶 header → 403、`Origin: null` → 403、沒有 `Origin`＋header → 204、`url-app`＋header → 204、沒有 `Origin` 也沒 header → 401；blog 用表單 Content-Type 打 refresh → 403。所以現況擋 blog 的有兩道：① `CorsFilter` 看 `Origin`——隱性：靠瀏覽器附 `Origin`，也靠 Spring 的 CORS 實作會拒絕實際請求（Express 的 `cors` 中介軟體這類只是不加 header、照樣執行 handler），而且沒有測試釘住；② 自訂 header——明確、有測試。決策不變，理由和 login 的 415 相同：隱性防線改成明確檢查。`SameSite=Strict` 只擋不同 site（`evil.com` 連 cookie 都不附）。
  - 否決 1 `X-CSRF-Token`（OWASP 列的框架慣用名，但在 Rails／Spring 裝的是隨機秘密 token，常數值會被當成壞掉；Spring Security 自己的 CSRF header 也叫 `X-CSRF-TOKEN`，日後打開 `.csrf()` 會撞名）；否決 2 `X-Requested-With: XMLHttpRequest`（框架拿它判斷 AJAX，已有別的意思；我們用 `fetch`；OWASP 沒列）。業界對照：Apollo Server 的 CSRF 防護要求非空的 `Apollo-Require-Preflight`（或 `X-Apollo-Operation-Name`）header，同一個做法。
- **自訂 header 的檢查放哪（P5-02 問題 3，2026-12-13 課中定案，學習者拍板選 A；理由為導師提出的判準）：** `SecurityConfig` 在 `POST /api/auth/**` 的 `permitAll` **之前**加一條規則：`POST /api/auth/login`、`/api/auth/refresh`、`/api/auth/logout` 用 `.access(…)` 檢查 `X-CSRF-Protection` 存在（和 B-19 匿名建立同一種寫法）。判準：業界把 CSRF 檢查放在 filter chain（Spring Security 的 `CsrfFilter`）；改動最少。scratchpad 實測（MockMvc）：沒帶 → 401、帶有效 Bearer → 403、帶了（空值也算）→ 放行；`/api/auth/refresh/`（結尾斜線）→ 404。
  - 代價（接受）：① 沒帶 Bearer → 401 about:blank，`detail` 是 entry point 現成的「Missing, invalid, or expired access token.」＋`WWW-Authenticate: Bearer`（與實際原因不符，只影響除錯；README 寫清楚）；帶了有效 Bearer → 403（`ExceptionTranslationFilter`：匿名才走 entry point）。② 規則被移到 `permitAll` 後面就永遠比對不到、不報錯 → 整合測試釘住「沒帶 header → 401」。③ OpenAPI 看不到這個 header → 手動 `@Parameter(in = HEADER, required = true)`。
  - 否決 B controller `@RequestHeader(required = false)`＋新例外（檢查散在兩個方法，新增讀 cookie 的端點要記得再寫）；否決 C 專用 filter（class、註冊、測試最多）。
- **哪些端點要檢查 `X-CSRF-Protection`（P5-02 問題 3，2026-12-13 課中定案，學習者拍板選 2，**自己寫了理由**：「register 不碰 cookie 不該被管到，之後新增 endpoint 要記得加到列舉裡」）：** 列舉 `login`、`refresh`、`logout`——判準是「讀瀏覽器自動附上的憑證（refresh cookie）或把它寫進瀏覽器的端點」；Bearer 端點、register、匿名建立、轉址都不需要（瀏覽器不會自動附 `Authorization`；register／匿名建立沒有可冒用的憑證）。
  - login 為什麼也要：login CSRF＝讓使用者用攻擊者的帳密登入，後果和 cookie tossing 一樣（進攻擊者帳號）。現況已被「只收 JSON」擋住（scratchpad 實測 `text/plain`、form、沒有 Content-Type → 415；`application/json` 的 `fetch` 先預檢 → 403），但那是隱性防線（P4-03 的 `FrameworkExceptionIntegrationTest.login_shouldReturn415_whenContentTypeIsTextPlain` 是為錯誤契約寫的，不是為 CSRF），改成明確檢查。Spring Security 文件同樣要求 login 防 CSRF。
  - 代價（接受）：新增會讀／寫 refresh cookie 的端點時要記得加進清單，漏加不報錯 → 完成時寫進 `CLAUDE.md`。規則順序（必須在 `permitAll` 前）由「三個端點沒帶 header → 401」的整合測試釘住。測試改動（scratchpad 實測，login 加進規則後完整套件 362 紅 39）：5 個檔 7 處 login 呼叫（`RefreshTokenIntegrationTest` 3、`AnonymousLink`、`SecurityRouting`、`PasswordNormalization`、`FrameworkException` 各 1——最後這個是 415 測試，header 檢查會先回 401，要補 header）。
  - 否決 1（只列 refresh／logout，login 靠 415 測試；隱性防線）；否決 3 前綴 `POST /api/auth/**` 取代 `permitAll`（預設開啟、也消掉順序陷阱，但 register 不碰 cookie 也被管到；路線圖上沒有新的 POST `/api/auth` 端點——B-07 callback 是 GET，要靠 OAuth `state`；實測紅 45、約 18 處 9 個檔）。不能寫成「帶 cookie 的請求都要 header」：`Path=/` 讓轉址也帶著 cookie。
- **cookie 沒帶時（P5-02 問題 3，2026-12-13 課中定案，學習者拍板選 R1＋L1；理由導師補）：** header 有帶、cookie 沒有（或空字串）時：refresh → 401 `/problems/invalid-refresh-token`（controller 用 `@CookieValue(required = false)`，null／空白就丟 `InvalidRefreshTokenException`——在交易之外丟，不受 `noRollbackFor` 的限制）；logout → 204，照樣送出清除 cookie 的 Set-Cookie。兩者都要在進 `AuthService` 前擋掉 null（`sha256Hex(null)` → NPE → 500）。理由：延續「refresh 失敗只有一種 401」「logout 總是 204（RFC 7009）」；前端頁面載入時沒登入過 → refresh 401 → 顯示登入頁。否決 R2 必填 `@CookieValue` → `MissingRequestCookieException` → 400（「沒登入」被說成格式錯誤、前端多一種狀態碼）；否決 L2 400（登出不該失敗）。

- **OpenAPI 怎麼描述 cookie 與 CSRF header（P5-02 Step 5，2026-12-14；header 名的來源學習者拍板選 B，理由導師補）：** 三個端點各在**方法上**加 `@Parameter(name = CSRF_HEADER, in = HEADER, required = true, schema = @Schema(type = "string", example = "1"))`（springdoc 看不到 `SecurityConfig` 的規則）；login／refresh 的 200、logout 的 204 用 `@ApiResponse(headers = @Header(name = HttpHeaders.SET_COOKIE, schema = @Schema(type = "string"), description = …))`——明寫 200 時 springdoc 保留從回傳型別推出的 `TokenResponse`，`description` 省略時自動填 `OK`／`No Content`。refresh／logout 不列 400（沒有 body），logout 列 401（沒帶 header）。cookie 參數維持 springdoc 自動產生的 `in: cookie, required: false`（沒帶 cookie 不是格式錯誤，見上一條）。三個方法上的 `@ResponseStatus` 拿掉了（200／204 已明寫；執行期狀態碼由 `ResponseEntity` 決定；scratchpad 實測文件不變）。
  - header 名：`AuthController` 自己的 `private static final String CSRF_HEADER`，和 `SecurityConfig` 的同名常數各一份（B）。兩邊分開也抓得到：安全規則的測試送字串 `"X-CSRF-Protection"`，`ApiDocsIntegrationTest` 也斷言同一個字串。否決 A（三個 annotation 各寫字串，4 處）；否決 C（`SecurityConfig.CSRF_HEADER` 改 public 讓 controller 引用：單一來源，但 controller 要依賴安全設定類別——ArchUnit 不擋，只是不必要）。
  - 守門：`ApiDocsIntegrationTest` 的 `refreshCookieEndpoints_shouldDocumentRequiredCsrfHeader`、`refreshCookieEndpoints_shouldDocumentSetCookie`、`login_shouldStillDocumentJsonBody`、`cookieOnlyEndpoints_shouldDocumentNoBodyAnd401InsteadOf400`（scratchpad 把三種錯放回去 → 紅 4）。
- **smoke 腳本與 README 怎麼跟上 cookie（P5-02 Step 6，2026-12-14；分工 B：導師寫、學習者審「OK」）：** `scripts/smoke.sh` 用 curl cookie 檔（`-c`／`-b` 同一個 `$jar`），login／refresh／logout 都帶 `X-CSRF-Protection: 1`；refresh 後用 `awk '$6 == name { print $7 }'` 從 cookie 檔取出 token，取不到就 FAIL；最後一步 `-b "$COOKIE=$REFRESH"` **明送**剛登出的 token（cookie 檔已空，沒帶 cookie 本來就 401）。狀態碼序列不變（201/200/200/201/302/200/204/410/204/401）。
  - **smoke 不驗 cookie 屬性，也抓不到「refresh 忘了發新 cookie」**（學習者選 A，理由沒寫 → 導師補：smoke 只放 `check` 看不到的——nginx、compose、環境變數；屬性與 refresh 的 Set-Cookie 由 `AuthControllerTest` 釘住）。否決：比對 refresh 前後的 cookie 值、逐一斷言屬性（重複，不多抓任何錯）。
  - **中文 README 補 P5-01 漏掉的 CORS 段**（學習者選 A：導師翻譯、同一個 PR 的獨立 `docs:` commit `07387ba`；被否決 B 記成待辦——中文 CSRF 條目已經依賴那一段）。- **前端框架與建置工具（P5-03 問題 1，2026-12-15 課中定案，學習者拍板選 1）：** React 19＋Vite 8＋TypeScript（`create-vite` 的 `react-ts` 範本；TypeScript 7 預設 `strict`）。學習者的理由：業界案例最多、前端由 AI agent 實作時參考也多。否決：2 Vue 3（職缺較少）、3 Svelte 5（職缺與資料少）、4 不用框架（路由、畫面更新手寫；跳脫要每次自己選 `textContent`／`innerHTML` → 要審的程式碼與 XSS 入口都變多——理由導師補）；SSR 框架（Next.js）不列：要多跑一個 Node 伺服器，P5-06 放靜態檔。Vite 開發伺服器預設 port 5173（vite 8.4.4 原始碼 `DEFAULT_DEV_PORT`），與 `.env.example` 的 CORS 來源一致。
- **套件管理與版本釘選（P5-03 問題 2，2026-12-15 課中定案，學習者拍板選 3 pnpm、大版本選 1；理由導師補）：** pnpm 12，`package.json` 的 `packageManager: "pnpm@12.28.0"`（本機的 pnpm 11 讀到它會自動切換成 12.28.0，實測）；Node 由 `frontend/.node-version`（`26`，現在的 LTS）給 `actions/setup-node` 的 `node-version-file`。小版本挑「發布滿 7 天的最新版」（12.29.0 是 12-10 發布，在 7 天 `cooldown` 內）。
  - 實測（2026-12-15 scratchpad，`postinstall` 會寫檔的假套件）：npm 11.21.3（Node 26.15.0 LTS 內建＝CI 預設）**會執行**；npm 12.2.3（學習者全域升級）擋下、只警告、exit 0；pnpm 11.25.0／12.28.0 擋下，`--frozen-lockfile` 安裝在決定 `allowBuilds` 之前失敗。React＋Vite 範本的 28 個套件沒有任何 install 腳本。pnpm 12 內建 `minimumReleaseAge` 1440 分鐘（非 strict；明寫就變 strict，CHANGELOG）。
  - Dependabot 支援 pnpm 11／12 與 npm 12（版本與安全更新；github/docs `supported-package-managers.md`，changelog 2026-10-20）——導師課中先說「未驗證」，查證後更正。
  - 否決：1 npm＋`.npmrc` `ignore-scripts=true`（導師原推薦；需要腳本的套件到 build／執行才壞）；2 npm 12 靠預設阻擋（安全靠每個人都用 npm 12，CI 的 npm 11 照跑腳本）。pnpm 11 否決：新專案一開始就落後一個大版本。
- **前端目錄結構（P5-03 問題 3，2026-12-15 課中定案，學習者拍板選 2，明知導師推薦 1：「這個專案選 1 比較適合，但很想選 2」）：** 依功能分：`src/api/`（P5-04 學習者寫的共用核心：token、refresh、Web Locks、錯誤分流；純 TypeScript＋瀏覽器內建 `fetch`／`navigator.locks`，骨架不裝 HTTP 套件，axios／openapi-typescript 留給 P5-04 決定）＋`src/features/<auth|links|stats>/`（頁面與各自的薄 `api.ts`，P5-05 導師寫）。方向只能 features → api：`src/api/**` 不 import `react`／`react-dom`、不 import `features`，寫成 `.oxlintrc.json` 的 `overrides`＋`no-restricted-imports`（學習者選「是」，理由導師補：約定不會報錯，規則會；頁面由導師或 AI agent 寫）。實測 oxlint 1.98：四種違規（`react`、`react-dom/client`、`../features/links/api`、`../features`）都報、exit 1；features 用 api 不報。否決 1 依類型分（導師推薦：五個頁面規模最直接）。
- **前端 CI job（P5-03 問題 4，2026-12-15；分工 B：導師寫、學習者審；required 學習者拍板選 1，理由導師補）：** `ci.yml` 的 `frontend` job，和 `test`、`smoke` 平行，**不加 `paths` 篩選**（required check 每次都要跑，否則只改後端的 PR 永遠 `Expected — Waiting`）。步驟：checkout → `pnpm/action-setup`（v6.1.1，annotated tag → 取 commit `73e4699…`；`package_json_file: frontend/package.json` 讀 `packageManager`）→ `actions/setup-node`（v7.2.0；`node-version-file: frontend/.node-version`、`cache: pnpm`——要排在 pnpm 之後）→ `pnpm install --frozen-lockfile` → `pnpm lint` → `pnpm build`（含 `tsc -b`）。`defaults.run.working-directory: frontend`、`timeout-minutes: 10`。**`image` 的 `needs` 不加它**（image 是後端的；前端另外部署，P5-06）。**加進 `main` ruleset 的 required checks**（等 job 在 PR 上跑過一次、GitHub 認得這個名字再加）。否決 2 不加（紅叉照樣能合併，`main` 會有建置不起來的前端）。
- **Dependabot `npm` ecosystem（P5-03 問題 5，2026-12-15；分工 B；學習者拍板選 1，理由導師補）：** `directory: /frontend`，其餘照其他 ecosystem（`dev`、週一 04:00、`cooldown: default-days: 7`、`chore` 前綴）。minor＋patch 一組（`npm-minor-and-patch`），大版本各自一個 PR、不忽略（前端大版本比 Boot 小，CI 的型別檢查擋得住大部分；代價：沒有測試，畫面壞掉擋不住）。**固定忽略 `@types/node` major**：型別大版本跟著 Node，runtime 是 `.node-version` 的 26（與 `eclipse-temurin` 同理：Dependabot 不認得 LTS）。否決 2 大版本全忽略、3 不分組。
  - Dependabot **不升**：pnpm 本身（dependabot-core 的 npm parser 不把 `packageManager` 當依賴——手動升）；Node（`.node-version` 寫 `26`；**更正（PR #42 log）：`setup-node` 預設先用 runner 預裝的 26.x——跑出來是 26.13.1，本機 26.15.0；不加 `check-latest: true` 就要等 runner image 更新才拿到新 patch**；學習者拍板選 1 維持現狀：晚到幾天沒有實際影響，等於免費的 cooldown，與 Dockerfile base image 只寫 tag 同一取捨；否決 2 `check-latest`（每次查詢下載、剛發布的 patch 沒有 cooldown）；大版本手動）。兩個新 `uses:` 由既有的 `github-actions` ecosystem 升。
  - pnpm 的 `minimumReleaseAge` 維持內建 1 天、不明寫 7 天：明寫會變 strict，和 Dependabot 更新 lockfile 的互動沒有驗證過（導師沒列成選項）。
- **前端的 access token 與頁面載入（P5-04 問題 1，2026-12-16 課中定案）：** access token 放在 `src/api/` 某個檔案最上層、不 export 的 `let`（像 Java 的 `private static` 欄位），只透過 export 的函式讀寫；不放 React state——`src/api` 不能 import `react`（P5-03 的 oxlint 規則；學習者先選 state，用「lint 會不會過」的小題答對）。代價：token 改變時畫面不知道 → 由 `src/api` 主動通知畫面（Step 3 定）。頁面載入先 refresh：200 → 已登入；401 `/problems/invalid-refresh-token` → 登入頁（正常狀態，不重試：cookie 沒變，重試只會再 401 並消耗限流 20／+5 per min）；429、5xx、網路斷線 → 「暫時無法連線」，**不當成登出**（學習者理由：選登入頁使用者會誤解；導師補：部署重啟約 20 秒內打開的人都會被踢去重新登入）；少了 `X-CSRF-Protection` 的 401 是 `about:blank`，是程式漏寫 header，當錯誤處理。SPA 內換頁不 refresh（module 變數還在），只有整頁載入（F5、輸入網址、新分頁、一般 `<a href>`）才要——P5-05 的頁內連結要用前端路由。
- **每個 API 請求帶什麼（P5-04 問題 2，2026-12-16 課中定案）：** **每個請求都用 `credentials: 'include'`（學習者拍板選 2，明知導師推薦 1「只有 login／refresh／logout」）**。判準：請求要瀏覽器帶 cookie，或回應會設定／清除 cookie → 必須 `include`（login 只讀 body 但回 `Set-Cookie`，漏了 → 200 成功、cookie 被靜默丟掉、F5 才發現登出；headless Chromium 實測）。學習者的理由「外洩次數多反而容易被發現」經追問確認不成立（外洩不報錯，次數不會變成警訊）後，學習者仍選 2：「選 2 感覺沒有壞處」。接受的代價：refresh token 跟著每個 API 請求送出；日後有人把 cookie 寫進 log（nginx `$http_cookie`、印全部 header 的除錯 filter）時外洩次數多於選項 1，且不會報錯——P5-02 的「Path=/ 剩餘風險」在前端沒有補回。換到：client 只有一種送法。其餘：`Authorization` 只在有 access token 時送，沒有就整個 header 不送（`Bearer null` 是無效 token → 401，B-19「匿名＝沒有 header」）；login／refresh／logout 帶 `X-CSRF-Protection`；有 JSON body 才帶 `Content-Type: application/json`。
- **前端 API 網址與環境檔（P5-04 問題 6 前半，2026-12-16 課中定案）：** `import.meta.env.VITE_API_BASE_URL`，由 Vite 依模式讀 **commit 進 repo 的 `frontend/.env.development`（`http://localhost`）與 `frontend/.env.production`（`https://url.sanzero.me`）**；個人覆寫用 `.env.development.local`（`*.local` 已忽略）。學習者先選「和後端一樣：`.env` 不進 git＋範本」（理由：專案只有一種設定方式），問了業界做法後改選 Vite 的模式檔。判準：業界照「是不是秘密、什麼時候讀」分，不照前後端分——`VITE_*` 在 build 時寫進每個訪客下載的 JS（scratchpad 實測：值原樣出現在 `dist`；沒有 `VITE_` 前綴的 `JWT_SECRET` 是 `undefined`、不進檔案），所以只能放公開值；後端的 `.env` 藏起來是因為有秘密。否決：2a `frontend/.env`＋範本（多一份要複製的檔、CI 要傳值）；2b 根目錄 `.env`＋`envDir: '..'`（前端讀的檔裡有 `JWT_SECRET`，只剩 `VITE_` 前綴一道防線；Turborepo 等 monorepo 文件建議各 app 各自放 `.env`）。根目錄的 `.env` **不搬**：它是 compose 的檔（compose 讀專案目錄的 `.env`，VM 的 `COMPOSE_FILE` 也在裡面；CI smoke、runbook、`bootRun` 都指向它）。本機的值必須是 `http://localhost` 不是 `127.0.0.1`（見 `traps.md`）。
- **缺值時在 build 失敗（P5-04 問題 6 前半，2026-12-16 課中定案，學習者拍板選 1，理由「讓 CI 先擋下來」；不選 2 的理由導師補）：** `vite.config.ts` 檢查 `VITE_API_BASE_URL`：沒有值就 throw → `pnpm dev`／`pnpm build` 一開始就失敗、CI 的 `frontend` job 變紅；順便檢查格式（只能是 origin，沒有結尾 `/`——否則拼出 `//api/...`；同 P5-01 `CorsProperties` 在啟動時檢查）。實測：沒有這個檢查時，缺值的 `vite build` exit 0、JS 裡是字串 `undefined`。否決：2 只在 `src/api` 執行時 throw（CI 永遠綠、壞掉的 build 可以被部署，第一個看到的是使用者）；3 兩處都做（同一條規則兩個地方）。
- **前端的驗證方式（P5-04 問題 6 後半，2026-12-16 課中定案，學習者拍板選 2，只選了選項，理由導師補）：** **Vitest** 測 `src/api` 的邏輯（假的 `fetch` 回 401／200：只重試一次、同分頁多個 401 只 refresh 一次、兩次 refresh 排隊、`type` 分流），每個 Step 再到 Chrome 接本機 compose 手動驗一次 cookie／CORS／CSRF header（假 `fetch` 看不到）。Node 26 內建 `navigator.locks`（與瀏覽器同一個 API，導師實跑過）→ 測試執行的是真的鎖，兩個並行呼叫模擬兩個分頁。測試也由學習者寫。Vitest 5.1.2（2026-11-25 發布，過 7 天冷卻；peer 支援 Vite 8；不需要 jsdom）。否決：1 只手動（沒有回歸測試，「剛好同時」的情境測不到）；3 Playwright 端對端（CI 要下載瀏覽器、起整個 stack，同時 refresh 仍難精準觸發；需要時再登記 Backlog）。
- **測試之間重設 `client.ts` 的 module 狀態（P5-04 Step 5，2026-12-17 課中定案，學習者拍板選 1，只選了選項，理由導師補）：** `client.test.ts` 在 `beforeEach` 呼叫 `vi.resetModules()`，再 `client = await import('./client')`（`let client: typeof import('./client')`）；被測的 module 不在檔頭靜態 import（`import type` 可以）——靜態那份不會被重設，兩份並存會互相看不到 token。判準：Vitest 的隔離以檔案為單位，同一檔的測試共用 module 最上層的 `let`（scratchpad 實測：第二個測試拿到前一個留下的 `'Bearer abc'`，單獨跑卻是綠——順序相依）；選 1 時之後新增的最上層變數（進行中的 refresh、通知畫面的 listener）自動重設，不靠人記得；這也是 Vitest 文件寫明的用途。否決：2 export `resetForTests()`（每加一個變數都要記得補，漏了不報錯、只會順序相依；正式程式碼多一個任何 feature 都能呼叫的清除登入狀態的函式）；3 `afterEach` 呼叫 `logout()`（測試依賴另一個函式的正確性，也清不掉進行中的 refresh）。`vi.resetModules` 不還原 `vi.stubGlobal`，那是 `afterEach` 的 `vi.unstubAllGlobals()`。
- **哪些 401 觸發 refresh＋重試（P5-04 問題 3a，2026-12-17 課中定案，學習者拍板選 2，只選了選項，理由導師補）：** 只有「這個請求帶了 access token、而且回 401」才 refresh 再重試；login、refresh、logout 一律不重試——`client.ts` 拆成會重試的 `apiFetch` 和給 auth 三個用的內部版本（不會重試）。判準：這個後端裡，帶 token 卻收到 401 只有一個原因（token 無效或過期）；沒帶 token 的 401（沒登入、`login-required`）refresh 也救不了。否決：1 任何 401 都 refresh（refresh 自己的 401 會再 refresh → 無限遞迴，不報錯、只會打到 refresh 限流 20／+5 per min；密碼錯也白白 refresh 一次）；3 讀 `WWW-Authenticate`（後端只送 `Bearer`、沒有 `error="invalid_token"`，而且 CORS 只開放 `X-Request-ID`、`Retry-After`，前端讀到的是 `null`——要改後端，資訊也不比 2 多）。
- **重試幾次、同分頁多個 401（P5-04 問題 3b、3c，2026-12-17 課中定案；3b 預測題答對，3c 學習者拍板選 1＋補強，只選了選項，理由導師補）：** 每個請求最多 refresh 一次、重試一次，重試的結果原樣交給呼叫者（剛發的 token 還 401＝不是過期問題，再 refresh 也一樣；也不因一次說不出原因的 401 就登出——登出的訊號是 refresh 回 `invalid-refresh-token`）。同一分頁的 refresh 做 single-flight：module 最上層 `let refreshing: Promise<SessionState> | null`，第一個 401 開始 refresh 並存起 Promise，同時來的 401 `await` 同一個，`finally` 清回 `null`（忘了清 → 之後永遠拿到舊結果、不再 refresh，要有測試釘住）。補強：每個請求記下送出時帶的 token，收到 401 時若現在的 token 已不是它 → 別人已經 refresh 過，直接用新 token 重試、不再 refresh（處理「慢的請求在 refresh 結束後才收到 401」）。不合併的後果（3c 預測題答對）：兩個 refresh 帶同一個 cookie，第二個被當成重複使用 → 整個家族撤銷（含第一個剛拿到的新 token）→ 最晚下一次 refresh 被登出，而且前端不報錯。問題 4 的鎖加在這個 refresh 裡面。否決：2 不合併、全交給問題 4 的鎖排隊（不會被撤銷，但每個 401 各 refresh 一次，refresh 限流 20／+5 per min，一頁同時發太多請求就 429；鎖的目的是跨分頁，不是合併）。業界：axios 社群的 `isRefreshing`＋佇列、`axios-auth-refresh`。
- **refresh 沒成功時、怎麼通知畫面（P5-04 問題 3d，2026-12-17 課中定案；預測題答對，通知方式學習者拍板選 1，只選了選項，理由導師補）：** 因 401 觸發的 refresh：`loggedOut` → `accessToken = null`、通知畫面；`unavailable` → **保留過期的 token**、不通知（清掉的話，伺服器恢復後的請求不帶 token → 401 → 3a 不 refresh → 一直 401 到 F5；保留則下一個請求自己觸發 refresh 恢復）；呼叫者拿到什麼由問題 5e 定：`unavailable` → `{ kind: 'network' }`，`loggedOut` → `{ kind: 'loggedOut' }`（見〈錯誤分流：失敗交給頁面的形狀〉）。通知：`client.ts` export `subscribe(listener)`（回傳取消登記的函式）和 `getSessionState()`——React 的 `useSyncExternalStore(subscribe, getSnapshot)` 直接吃這個形狀，`src/api` 不用 import `react`；狀態在 restore、login、refresh 得到 `loggedOut` 時改變並通知。否決：2 每個頁面自己看 401 跳登入頁（漏寫就停在錯誤畫面；頁面分不出登入結束還是暫時無法連線）；3 `window` 的 `CustomEvent`（事件名是字串、打錯沒有型別錯誤；全域誰都能發——微前端才需要）。
- **跨分頁的 refresh 鎖（P5-04 問題 4，2026-12-17 課中定案；預測題第一次答 A「帶開始時的 R1」，縮成「R1 能存在哪」答對；三題決策學習者拍板，都只選了選項，理由導師照句型補）：** `refresh()` 把網路呼叫（`callRefreshEndpoint`：送出 → 讀完回應）包在 `navigator.locks.request('url-shortener:refresh', { signal: AbortSignal.timeout(15_000) }, …)` 裡；`refreshOnce` 的 single-flight 不變（同分頁先合併，再和其他分頁排隊）。鎖在 callback 的 Promise 結束時才放——瀏覽器在 `fetch` resolve 前就存下 `Set-Cookie`，所以下一個分頁拿到鎖時罐子已經是新 cookie；送出就放鎖 → 下一個分頁帶舊 cookie → 撤銷整個登入。**4a 選 1：拿到鎖照樣 refresh**（`HttpOnly` cookie 程式碼讀不到，`fetch` 送出時瀏覽器才拿罐子裡的值，前一個分頁換過就是沒用過的新 cookie）。接受：每個分頁各打一次 refresh，一次還原 20 個以上的分頁會有幾個 429 → `'unavailable'`（不登出）。否決 2 BroadcastChannel 共享 access token（多一套機制、要分辨訊息新舊，只省請求；業界的「鎖＋拿到鎖後再查共用快取」需要共用快取，我們的 token 只在各分頁記憶體）。**4b 選 2：等鎖最多 15 秒，已送出的請求永不取消**（預測題答對：`fetch` 加 10 秒逾時、伺服器 12 秒才換完 → 回應不被處理、罐子留著用過的 R1 → 下一次 refresh 撤銷整個登入；後端可能超過 10 秒：Hikari `connection-timeout` 20 秒）。`signal` 只交給 `locks.request`（拿到鎖之後觸發無效），絕不交給 `fetch`。接受：持鎖的分頁 15 秒後才成功時，等待的分頁先顯示 `'unavailable'`，下一個請求才恢復。否決 1 不設上限（nginx 預設 `proxy_read_timeout` 60 秒、每個排隊的分頁拿到鎖後自己再送 → 第 k 個分頁最多等 k × 60 秒）。**4c 選 1：沒有 `navigator.locks` 不退回**：`TypeError` 落進 `catch` → `'unavailable'`。判準：Vite 8.4 預設 build 目標 chrome111／firefox114／safari16.4（讀 `node_modules/vite` 確認）都比 Web Locks（Chrome 69、Firefox 96、Safari 15.4）新；只有非 secure context 會缺，那裡 CORS 本來就擋掉 API。否決 2 退回不加鎖（在那些環境默默換回撤銷登入的漏洞）。測試（`client.test.ts`〈refresh across tabs〉）：`openTab()` 用 `vi.resetModules()` 產生第二份 module 當第二個分頁；`rotatingRefreshServer` 模擬共用 cookie 罐＋重複使用偵測，**送出時讀罐子、`await settle()` 後才換**——少了延遲，拿掉鎖也綠（scratchpad 實測）；等鎖上限用 `AbortController` 頂替 `AbortSignal.timeout`，並斷言 refresh 的 `init.signal` 是 `undefined`（假 `fetch` 不理 `signal`，只有這行抓得到「訊號也取消請求」）。
- **錯誤分流：失敗交給頁面的形狀（P5-04 問題 5，2026-12-17 課中定案；兩題預測題第一次答錯、縮小後答對，兩題答對；三題決策學習者拍板，都只選了選項，理由導師照句型補）：** **5a 選 2（不採導師推薦的 1「丟 `ApiError`」）：回傳結果物件** `ApiResult<T> = { ok: true, data } | { ok: false, error }`，`login` 也改成回傳、不再丟例外。理由（導師補）：失敗是每個請求的正常結果；沒檢查 `ok` 就讀 `data` 在編譯時就被 TypeScript 擋下，忘了 `catch` 只會在執行時變成 unhandled rejection。接受：每個呼叫點多一個 `if`；之後若引入要求丟例外的套件（TanStack Query）要再轉一次。否決 3 每個 `features/*/api.ts` 自己讀 `Response`（解析和 `X-Request-ID` 各寫一份）。業界：axios、ky 丟例外；openapi-fetch、Go、Rust 回傳結果。**5b 選 B：`error` 是 discriminated union**——`{ kind: 'network' }`（沒有可用的回應）或 `{ kind: 'http', status, type, title, detail, requestId, retryAfterSeconds, fieldErrors }`。事實（預測題第一次答「拿到 502＋HTML」，縮成「沒有 `Access-Control-Allow-Origin` 的回應」答對）：nginx／Cloudflare 自己回的 502、504、52x 沒有 CORS header，跨 origin 時瀏覽器整個藏起來，`fetch` 直接 reject——頁面只會看到兩種形狀。`network` 的語意是「結果不知道」（預測題第一次答「reject＝沒送到」，看時間線後答對）：app 可能已經 commit、回程才斷，所以 `src/api` 對 reject 不自動重送，建立頁面要提示「到列表確認」。否決 A 一個形狀＋`status: 0`（漏判 0 顯示「錯誤 0」，編譯器抓不到）、C 網路失敗仍丟例外（等於把 5a 退回一半）。**5c 選 2：429 不自動重送**，`retryAfterSeconds`（只認秒數；沒有 header 就 `null`，例如 `anonymous-quota-exhausted`）交給頁面倒數、停用按鈕。事實（預測題答對）：429 在 `RateLimitFilter` 就回，請求什麼都沒做，`POST` 重送也安全——問題只在誰等、畫面長怎樣。否決 1 自動等（login 最多 60 秒轉圈、可能被別的分頁用掉額度再 429）、3 秒數短才自動（為罕見情況多一條路徑）。業界：ky 只對可安全重送的方法自動重試 429，`POST` 不重試。**5d 沒有選擇題**：`requestId` 讀 `X-Request-ID`，型別 `string | null`（預測題答對：漏列在 `Access-Control-Expose-Headers` 的 header，Network 分頁看得到、頁面 `headers.get` 得 `null`；後端由 `CorsIntegrationTest` 釘住）。**5e 選 3：refresh 沒成功時照結果分**——`unavailable` → `{ kind: 'network' }`（使用者還在登入中，稍後再試），`loggedOut`（含「別的請求已經結束登入」）→ 新的 `{ kind: 'loggedOut' }`，頁面不顯示錯誤，換頁交給 `subscribe`。否決 1 原樣回 401（伺服器暫時掛掉時顯示「未授權」，也分不出 `login-required` 那種 401）、2 都當 `network`（`loggedOut` 時訊息錯）。
- **前端的 logout（P5-04 Step 9 驗收時發現沒做，2026-12-17 課中補上；學習者拍板補在 P5-04（選 1）；三題決策學習者拍板，預測題答對）：** **失敗時：選 1，伺服器回 204 才登出本機**——失敗（`network`、429、5xx、等鎖逾時）就維持登入、回傳 `error`。學習者補充：**畫面要寫明「是網站的問題，不是你的操作錯誤，你目前仍是登入狀態，請稍後再登出一次」**（P5-05 的頁面做）。判準（學習者先問清楚才選）：登入存在兩處——access token 在記憶體（JS 清得掉）、refresh token 在 `HttpOnly` cookie（JS 清不掉，只有伺服器的 `Set-Cookie` `Max-Age=0` 能清，且只有伺服器能撤銷）；只清本機 → 看起來登出、下次載入 `restoreSession` 就登入回來（公用電腦上變成下一個人的帳號）。否決 2 本機一律登出（使用者**以為**登出了）、3 一律登出＋警告（登入頁上「再登出一次」按不到）。業界：OWASP Session Management Cheat Sheet 要求登出時伺服器端失效；token 放 `localStorage` 的 SPA 常採 2，因為 JS 刪得掉——我們刪不掉。**和 refresh 撞上：選 2，logout 進 Step 7 的同一把鎖**（選項原本還寫「開始前先等本分頁進行中的 refresh 套用完」，實作時拿掉：Node 實測下一個持鎖者的 callback 會比前一個 refresh 套用結果的程式碼先跑，但 logout 要等網路回應才清狀態，refresh 的套用只隔幾個 microtask，一定先完成——多寫的等待沒有測試能釘住，是死碼）（預測題答對：同分頁的 refresh 回應晚於 logout 的 204 → 套用 A2、狀態回到 `'loggedIn'`，A2 撤銷不了、有效 15 分鐘）。在鎖裡：refresh 只會排在 logout 前（logout 最後清）或後（cookie 已清 → `invalid-refresh-token` → `loggedOut`）。接受：另一個分頁的 refresh 卡住時 logout 最多等 15 秒，逾時回 `network`、維持登入。否決 1 不處理（少見但登出無效且不報錯）、3 登出計數（看不到 logout 請求在路上時才開始的 refresh）。業界：supabase-js 把 refresh 與登出放在同一把 `navigator.locks`。**其他分頁：選 2，BroadcastChannel 通知**——logout 成功後在 `url-shortener:session` 送 `'loggedOut'`，其他分頁收到就清 token、改狀態；只送這一句，收到幾次、多晚收到結果都一樣（和 4a 否決的「共享 token」不同，沒有新舊問題）。接受：被凍結的背景分頁可能收不到 → 退回「token 過期 → refresh 失敗 → `loggedOut`」。否決 1 不通知（公用電腦上別的分頁最多 15 分鐘還能操作上一個人的帳號）。業界：supabase-js 用 BroadcastChannel 傳登出事件。後端「access token 登出後最多再活 15 分鐘」不變：這只處理畫面。
- **P5-05 的範圍（問題 0，2026-12-18 課中定案，學習者拍板）：** **0a 選 1（同導師推薦，只選了選項）：匿名建立的表單在 P5-05 一起做，不加前端開關。** 沒登入時首頁就是建立表單（沒有 alias 欄位、期限最多 24 小時、旁邊有登入連結）；登入後多 alias、一年期限、列表。理由（導師補）：B-19 的目標「面試官不用登入就能試」要靠頁面，P5-07 的描述只列後端、CI、文件；同一個表單少兩個欄位；不多出第二個開關。接受：P5-06 上線到 P5-07 打開之間，正式站沒登入送出 → 401 `about:blank`（開關關著，`SecurityRoutingIntegrationTest` 釘住）→ 頁面顯示「目前要登入才能建立」。否決 2 前端開關 `VITE_ANONYMOUS_LINKS`（前後端兩個開關要一起翻，翻錯一個不報錯）、3 留給 P5-07（P5-07 範圍變大、首頁和建立頁改兩次）。業界：開關只留一個、前端向後端查詢（要新端點，沒有列成選項）。**0b 選 2（不採導師推薦的 1「不做、登入頁寫暫不開放、本機用 `curl` 建帳號」；沒寫理由）：做註冊頁。** 理由（導師補）：本機的完整流程不用開終端機；重新開放註冊時頁面已經在。接受：正式站送出永遠是 403 `/problems/registration-closed` → 頁面顯示「暫時不開放註冊」（B-17 學習者的措辭：「暫時」）；面試官看得到一個用不了的註冊入口；多一頁要審。否決 3 前端開關（同 0a 的 2）。
- **前端路由（P5-05 問題 1，2026-12-18 課中定案，學習者拍板選 1，同導師推薦，只選了選項）：** **React Router 8.5.4，宣告式模式**（`BrowserRouter`＋`Routes`／`Route`＋`Link`、`useSearchParams`；導師讀過 8.5.4 的型別檔，這些都還在；peer 要求 `react >= 19.2.7`）。8.5.5（2026-12-16 發布）在 7 天冷卻期內，不用。理由（導師補）：學習者 P5-03 的判準（業界案例最多、AI 實作參考多）。路徑式網址要 fallback 回 `index.html`：Vite 開發伺服器已內建，正式站在 P5-06。否決：2 TanStack Router（參數有型別檢查，但概念多、參考少）、3 自己寫 `pushState`（Ctrl＋點擊、路徑參數、查詢字串都要自己審）、4 不用網址（F5 回首頁、上一頁離站、統計頁不能加書籤）。
- **誰換頁、登入後去哪（P5-05 問題 2，2026-12-18 課中定案）：** **頁面不自己換頁，守門元件（route guard）依登入狀態換**（預測題先答「都可以」→ 縮成「別的分頁登出時誰把 `/links` 換掉」答對 B）：App 用 `useSyncExternalStore(subscribe, getSessionState)` 讀狀態；`'loading'` 整頁載入畫面（不閃登入頁）、`'unavailable'` 整頁「連不上伺服器」＋重試；`/` 建立頁（匿名或完整表單）、`/login`／`/register` 只給 `loggedOut`、`/links`／`/links/:code/stats` 只給 `loggedIn`、`*` 找不到。判準：別的分頁登出、refresh 得 `loggedOut` 這些不是頁面觸發的變化只有守門元件看得到，所以它一定要有；登入成功也交給它 → 一條規則。登入頁只在 `!result.ok` 時顯示錯誤——漏寫最多是沒訊息（P5-04 `traps.md` 的對策）。**2a 選 2（同導師推薦，只選了選項）：登入後回到原本要去的頁面**，守門元件轉到 `/login` 時用 `<Navigate state={{ from }}>` 記在 `history.state`（F5 還在、不在網址上），登入後轉回 `from`，沒有就 `/links`。接受：新分頁開啟或複製網址時記錄不見 → `/links`。否決 1 一律 `/links`（書籤進來要再找一次）、3 `?next=`（open redirect：要驗證只能是 `/` 開頭、不是 `//`，漏了不報錯；GitHub `return_to`、Django `next` 都要驗證）。理由（導師補）：回原頁而沒有 open redirect 風險（`state` 不從網址讀）。
- **頁面怎麼驗證（P5-05 問題 3，2026-12-18 課中定案，學習者拍板選 2，同導師推薦，只選了選項）：** **元件測試＋手動**：Vitest＋React Testing Library 16.3.3（＋`@testing-library/dom` 10.4.2、`user-event` 14.6.15）＋jsdom 31.1.0（31.2、31.3 在 7 天冷卻期內），測試檔開頭 `// @vitest-environment jsdom`，`src/api` 的測試照舊跑 Node。測頁面自己的邏輯（守門元件與 `from`、各 `kind` 的錯誤訊息、429 倒數、登出失敗文字、跳脫），`src/api` 用假的；真的 cookie、CORS 到 Chrome 手動。scratchpad 實測：四個套件沒有 install 腳本（frozen install 不用 `allowBuilds`）；守門＋跳脫兩個測試 0.6 秒，原本 49 個照綠，`build`、`lint` 照過。理由（導師補）：這次的決定出錯不報錯、只顯示錯的畫面；延續 P5-04 的做法。測試由導師寫、學習者審。接受：4 個開發依賴、每頁一份測試要審、jsdom 看不到排版。否決 1 只手動（沒有回歸測試）、3 Playwright E2E（P5-04 已否決：CI 要瀏覽器＋整個 stack＋前端伺服器）。
- **登入、註冊、登出頁（P5-05 問題 4，2026-12-18 課中定案，學習者拍板）：** **4a 選 1（同導師推薦，只選了選項）：註冊完自動登入**——201 後頁面用同一組 email／密碼呼叫 `login()`，成功後由守門元件換頁（`from` 照常有效）。前提（預測題答對）：register 只回 `{id, email}`，不發 cookie 和 token。login 失敗（`network`、429）→ 表單換成「帳號已建立，請登入」＋連結（重送只會 409）。register 本身 `network` → 「無法確定帳號是否已建立，先試著登入」（預測題答對：請求可能已到後端）。否決 2 轉去登入頁（再打一次密碼、頁面自己換頁）、3 後端註冊時發 token（register 會變成設定 refresh cookie 的端點，要進 CSRF 清單；超出範圍）。**4b 選 3（同導師推薦；先問「業界做法對應哪個選項」）：錯誤文字混合**——依 `type` 用頁面自己的句子（`KNOWN_TYPES`）；`validation-error` 的欄位錯誤在欄位旁顯示後端的 `detail`（後端只給 `{field, detail}`、沒有錯誤代碼，前端寫不出精準的句子）；其他顯示通用句＋`requestId`。實作在 `src/features/shared/formFailure.ts`。理由：`detail` 不是契約（`duplicate-email` 的 detail 會把使用者輸入的 email 放回去、`registration-closed` 的沒有「暫時」），`type` 才是。導師更正：GitHub 的欄位錯誤帶 `code`（對應 1），Stripe 依 `code` 分流、只有卡片錯誤的 `message` 可直接顯示（對應 3）——兩者是導師憑記憶說的，沒在課中查官方文件。否決 1（欄位訊息只能籠統）、2（畫面跟著後端措辭改）。**4c 選 3（不採導師推薦的 1「只檢查有沒有填」；理由「前端要先檢查一遍」）：前端複製後端規則，但只能一樣或更寬鬆，絕不能更嚴格**（預測題答對：更嚴格 → 請求送不出去、後端沒有 log、沒人發現）。規則（`src/features/auth/validation.ts`）：註冊密碼 NFKC 後 ≥ 8 個 code point、≤ 72 UTF-8 bytes（和後端一樣）；email 只檢查「有 `@` 且不在頭尾」（寬鬆：Hibernate Validator 9.1.6 實測接受 `café@x.com`、`"a b"@x.com`，jsdom 的 `type="email"` 拒絕兩者 → 輸入框用 `type="text"`＋`inputMode="email"`）；註冊 email ≤ 255（`@Size`，Java 和 JS 都數 UTF-16）；**登入 email 不檢查長度、登入密碼只檢查非空**（`LoginRequest` 只有 `@NotBlank @Email`——表格原本寫「同註冊」，實作時導師發現會比後端嚴格而拿掉，審查時告知）。不用 `minLength`：它數 UTF-16 單位，`ﬁﬁﬁﬁ` 會被擋（後端 NFKC 後算 8 個字）。429 倒數用截止時刻重算（背景分頁計時器會延後），測試釘不住這個差別。登出失敗訊息只在 `state === 'loggedIn'` 時顯示（別的分頁登出後就不成立）。**之後的調整（學習者要求，2026-12-18）：所有頁面做完後，錯誤訊息改成右上角的 toast**（`P5-05` 最後一個 Step 一起做；注意 toast 會自動消失，欄位錯誤仍要留在欄位旁）。
