# 📂 PROJECT-NOTES — url-shortener 專案專有知識庫

> 給導師（任何模型）的專案脈絡。**每次開課前第一個讀的檔案。**
> 維護規則：資訊過時就地更新、錯誤就刪除——不要只往下追加。發現新決策或地雷時補進來。

## 學習者輪廓

- 目標：成為後端工程師。專案源起與技能清單見 `docs/Claude-Essential backend developer skills.md`
- 程度：Intermediate（Phase 1–2 已完成且每個任務都有筆記；能討論 trade-off，適合往 Advanced 引導）
- 語言：繁體中文溝通；code、class 名、技術詞彙用英文
- 工作習慣：在 `dev` branch 開發、conventional commits（`feat(scope):` / `fix:` / `docs:` / `test:`）、
  學習節奏是「上課 → 自己實作 → 勾 checkbox」
- 回憶暖身資料源：`docs/learning/weak-spots.md` 存在時，暖身題優先從其「待複習」清單抽
  （該檔由 quiz-me skill 維護）
- **鐵律：學習者自己寫 code。** 導師絕不編輯 `backend/src/**`（見 SKILL.md Teaching Quality Contract）

## 架構決策（已定案——教學時可以討論 trade-off，但不要推翻）

- **ID 生成：** 先 `SELECT nextval('urls_id_seq')` 拿 ID → Base62 encode → 單次 INSERT。
  無碰撞、跨實例 race-free、code 最短。完整的替代方案比較在 `README.md`（面試等級素材，值得反覆引用）
- **六角架構：** `domain`（model + port，零 Spring 依賴）→ `application`（service + dto）→
  `infrastructure`（JPA adapter、Redis、security）→ `interfaces`（REST controller）
- **快取：** write-on-read（cache-aside），key 為 `url:{code}`，TTL = min(URL 剩餘壽命, 預設 12h)
- **Redirect 用 302 not 301：** 保留未來統計每次點擊的可能（301 會被瀏覽器快取、跳過 server）
- **Alias 與 shortCode 共用查詢命名空間：** 建立時查兩欄（`existsByCustomAlias || existsByShortCode`），
  redirect 先查 `short_code` 再查 `custom_alias`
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
- **唯一性競態處理模式：** 先 exists 檢查（friendly error）+ DB unique constraint 兜底
  （捕 `DataIntegrityViolationException` 轉 `DuplicateAliasException`）——這是本專案的標準做法

## 已知地雷與設計債（教案素材；細節、教學切入問題、驗收標準見 `docs/code-review-2026-07-08.md`）

- `GET /api/urls/**` permitAll 與 P3 stats / P4 dashboard 相撞；redirect 該搬根路徑 → **P2.5-01（§F1）**
- ~~`application.yaml` 的 `logging:` 巢狀在 `spring:` 底下 → 整段靜默失效~~ → **P2.5-02 已修（2026-08-20）**。
  課中發現這是**兩層**靜默失效疊在一起：命名空間錯了之外，`org.hibernate.type.descriptor.sql.BasicBinder`
  是 **Hibernate 5** 的 logger 名，Boot 3.x（Hibernate 6）已改名為 **`org.hibernate.orm.jdbc.bind`**
  （結果取值則是 `org.hibernate.orm.jdbc.extract`）。修好外層後內層仍是死的，而且不會有任何徵兆。
  **驗證設定生效的手法（可重複使用）：看輸出的「形狀」——沒有時間戳前綴的行不是 logger 印的**
- **`org.hibernate.orm.jdbc.bind: TRACE` 會印出查詢參數實際值（含 email 等 PII）**，目前留在主
  `application.yaml` 並以 `# TODO:` 標記；**P4-02 拆 profile 時必須移出主設定檔**
- `RateLimitFilter`：`getRemoteHost()`、子字串路徑比對、`@Component` Filter 雙重註冊 → **P2.5-03（§F3）**。
  **2026-08-21 課中查證（Boot 3.5.11 / Security 6.5.8 / Tomcat 10.1.52 sources）：**
  ① **review §F3 有一處需修正**——`getRemoteHost()` 在 Boot 內嵌 Tomcat **不會**觸發反向 DNS
  （`Connector.enableLookups` 預設 `false`），現況與 `getRemoteAddr()` 回傳完全相同。改它的理由是
  **契約明確性**（Servlet 規格允許容器回傳 hostname），不是效能。
  ② **雙重註冊現在沒出事是三重僥倖**：security chain order `-100`（`SecurityProperties.DEFAULT_FILTER_ORDER`）
  < `@Component` 自動註冊的 `Ordered.LOWEST_PRECEDENCE` → security chain 那份先跑；`OncePerRequestFilter`
  的便利貼 attribute 名取自 **bean name**（`GenericFilterBean implements BeanNameAware`），同一 instance 故同名；
  `shouldNotFilterAsync/ErrorDispatch()` 預設皆 `true`。**任何一項被改動都會靜默改變行為**
  （例如加 `@Order(-200)`，或把 chain 那份改成 `new` 導致 attribute 改用 class name → 真的跑兩次）。
  **更正（2026-10-01）：** 跑兩次**不會**讓額度腰斬——兩個 instance 各有自己的 `cache` map，看到同一批流量，額度數字不變、
  完全無症狀；要到 **B-02 共用 Redis bucket** 時才會腰斬。啟動時的 `Mapping filters: ...` 是 DEBUG 等級
  （`ServletContextInitializerBeans:242-254`），預設看不到 → 這個不變式只能靠 ArchUnit（P2.5-07）守
  ③ 坑 2 是**誤攔不是繞過**：`POST /api/urls/` 與 `POST /API/URLS` 都會 404（Boot 3 關閉 trailing-slash 比對、
  路徑比對 case-sensitive）。對外別講成安全漏洞。真正會炸的時機是**第一次加 `/api/urls` 底下的 POST 子資源**
  （最可能是 P4-04 若做成 `POST /api/urls/{id}/deactivate`）。
  ④ **決策：現在不要開 `server.forward-headers-strategy`。** 沒有 proxy 卻信任 `X-Forwarded-For`
  = 任何人可偽造 IP 繞過限流，並讓 in-memory map 無限成長（OOM）。等 **P4-02/P4-06** 真有 Nginx 再開，
  且選 `native`（Tomcat `RemoteIpValve` 有 `internalProxies` 信任清單；Spring `ForwardedHeaderFilter` **沒有**）。
- ⚠️ **`AntPathRequestMatcher` 在 Spring Security 6.5.8 已 `@Deprecated(forRemoval = true)`**——
  要寫路徑比對請用 `org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher`
  （`withDefaults()` 會自動處理 context path）。教學給 snippet 前先確認 API 現況。
- ~~`@URL` 擋不住 `file:`/`ftp:`；`@Future` 只在 controller 邊界生效~~ → **P2.5-04 已修（2026-08-24）**，
  改用自訂 `@SafeUrl` + `SafeUrlValidator`（`application/dto/validation/`）。課中查證（HV 8.0.3 sources + Java 21 實測）：
  ① **`@URL` 的全部邏輯只有 `new java.net.URL(value)` 一行**——它問的是「JDK 有沒有 handler」不是「安不安全」。
  `file:` `ftp:` `jar:` `mailto:` 全部通過；`javascript:`/`data:` 被擋純屬副作用（沒註冊 handler），**不是設計**。
  `@URL(protocol=...)` 只能鎖單一 protocol，無法表達「http **或** https」。
  ② **`@Pattern("^https?://.*")` 兩頭漏**：`HTTP://example.com` 誤擋（regex 大小寫敏感，但 RFC 3986 的 scheme 是
  case-insensitive）、`http://`（空 host）誤放（`.*` 匹配空字串）。有 parser 可用就別用 regex 猜。
  ③ **`java.net.URI` 比 `URL` 寬鬆**：`javascript:alert(1)` 它照解析成功，所以**必須自己比對白名單**；
  `URI.getScheme()` **不會**轉小寫（`URL` 會），且 `getScheme()`/`getHost()` 都可能是 `null`。
  ④ **`Set.of(...).contains(null)` 會拋 NPE**（`HashSet` 不會）——validator 裡沒防 null scheme 會讓 400 變 500。
  ⑤ **非 ASCII 網域（`https://例子.com`）會被擋**：`URI.getHost()` 回 `null`。**這是刻意的取捨**——短網址服務藏起網址列，
  支援 IDN 等於替 homograph 釣魚消滅最後一道視覺線索。若將來要支援：`IDN.toASCII()` 只吃**主機名**，
  丟整個 authority 進去，有 userinfo 就會產生垃圾（`user:pw@例子.com` → `xn--user:pw@-sx2m358g.com`）。
- **決策（2026-08-24，學習者拍板）：`LoginResponse.refreshToken` 的假空字串先不動。**
  導師建議拿掉（API 契約誠實；新增欄位對 JSON API 向後相容，B-01 再加回來成本很低），學習者選擇保留。
  → review §F4 驗收標準「`LoginResponse` 不再回假欄位」**未達成**，這是已知且刻意的，別當成漏做
- **P2.5-04 留下的技術債（未登記為任務）：** ① 只有 DTO 層 validation test，**沒有 controller 層的 400 測試**
  （沒證明 `@Valid` 真的接上了）；② **`Url` 的 domain invariant 仍未加**——`@Builder` + `@AllArgsConstructor`
  + `@NoArgsConstructor` 是三條無檢查的建構管道，`@Future` 依然只在 controller 邊界生效。
  查證過：`Url` 是 domain model、JPA 用的是 `UrlEntity`，所以 `@NoArgsConstructor` **不是** JPA 需要的，
  但 `UrlServiceTest:140` 有一處 `new Url()` 當測試道具
- ~~`short_code` 的 UNIQUE constraint 已隱含 index，`idx_urls_short_code` 是重複索引~~ →
  **P2.5-05 已修（2026-09-30，commit `065c340`，`V2__drop_duplicate_short_code_index.sql`）**。
  ⚠️ `idx_click_events_url_id` **不是**重複索引——PostgreSQL 不會自動為 FOREIGN KEY 建 index（MySQL InnoDB 會），
  P3-02 的依 `url_id` 聚合與 `ON DELETE CASCADE` 都靠它
- **Flyway 地雷（P2.5-05 課中以 11.7.2 sources 查證，細節見筆記 §5–§8）：**
  ① 決定是否執行**只看版本號**，checksum 只做驗證；② DB 有紀錄但本地無檔的 migration，版本 > 本地最新 → `FUTURE`
  （`BaseAppliedMigration:225-234`），預設 `ignoreMigrationPatterns = *:future`（`FlywayModel:70`）→ **無聲忽略**；
  版本 < 本地最新 → `MISSING` → 啟動失敗；③ **`repair` 改帳不改 schema**——對內容不同的同版本號用 repair，
  DB 會宣稱跑過其實沒跑的 SQL；④ **空的 migration 檔也會被記成已套用**（原始碼無擋空檔邏輯）；
  ⑤ checksum 逐行 `readLine()` 算（`ChecksumCalculator:69-76`），**行尾字元與 BOM 不計入** → P2.5-06 renormalize 安全；
  ⑥ Hibernate `ddl-auto: validate` **不驗 nullability**，抓不到那類 drift。
  **歷史事件：** 學習者 dev DB 曾有一筆從未進 git 的幽靈 `V2__allow_nullable_short_code.sql`（2026-04-05 套用，
  讓 `short_code` 變 nullable），因 ② 無聲存在 5 個月；2026-09-30 以 `DROP SCHEMA public CASCADE` 重建 dev DB 清除
- ⚠️ **新發現（P2.5-05 課中，尚未登記為任務）：「`short_code` 與 `custom_alias` 共用命名空間」沒有任何 DB constraint 在守。**
  兩個 unique constraint 各管各的欄位；跨欄碰撞（申請的 alias 等於別人的 short_code）只靠 `UrlService:62` 的
  `exists` 先查後寫，有 race。機率低（alias 須剛好等於序列同時產出的 code），但它是「沒有 constraint 執行的規則
  只是註解」的活教材。待學習者決定是否登記 Backlog
- **cache hit 回傳只有兩個欄位的殘缺 `Url` 物件**（`UrlService.findByShortCode`）→
  P3-01 開工的第一個設計決策：cache value 是否升級為 JSON（要含 id、isActive）；
  P4-04 soft delete 還會需要 cache invalidation → **§F8**
- ⚠️ **新發現（2026-08-20，P2.5-02 課中，尚未登記為任務）：**
  `jwt.secret: ${JWT_SECRET:my-super-secret-key-for-dev-only-1234}` 的 fallback 是**已 commit 進 repo 的字串**。
  正式環境若忘記設 `JWT_SECRET`，服務會**安靜地**用這個公開的密鑰啟動 → 任何看得到 repo 的人都能偽造 token。
  這是本堂「靜默失效」模式的同類，但後果嚴重得多。**建議做法：正式環境不給 fallback，讓它啟動失敗**
  （fail fast 勝過 fail silent）。待學習者決定是否登記為 P-task 或 Backlog。
  ⚠️ **P2.5-06 補充：「不給 fallback」不保證 fail fast。** 見下一條
- 🔴 **`@ConfigurationProperties` 遇到解析不了的 placeholder 會保留字面值、不報錯**（2026-09-30 P2.5-06 課中查證）：
  spring-boot 3.5.11 `PropertySourcesPlaceholdersResolver.java:51-53` 以 `ignoreUnresolvablePlaceholders = true` 建 helper；
  `@Value` 則會丟 `Could not resolve placeholder`。實例：datasource 沒設 `DB_USER` → PostgreSQL 收到帳號 `"${DB_USER}"`。
  **fail fast 靠的是下游剛好拒絕**：若 JWT secret 改成 `@ConfigurationProperties`，目前只有 jjwt 0.12.6
  `Keys.hmacShaKeyFor` 的 ≥256 bits 檢查（`Keys.java:59-80`）擋著——`${JWT_SECRET}` 13 bytes 會被擋，
  但 `${APP_SECURITY_JWT_SIGNING_SECRET}` 34 bytes 會通過 → 用 repo 裡的字串當簽章金鑰。
  `JwtTokenProvider` 目前用 `@Value`，**重構成 properties class 時務必加邊界檢查**
- **`postgres` image 的 `POSTGRES_USER`/`POSTGRES_PASSWORD` 只在資料目錄為空時使用一次**
  （entrypoint `docker-entrypoint.sh:258-259,351,380`，看到 `PG_VERSION` 就 "Skipping initialization"）。
  只改 `.env` 再重建 container，新密碼被無聲忽略。要換：`ALTER USER` 或 `docker compose down -v`（刪資料）。
  目前 `.env` 的值與 volume 裡的相同（`postgres`），所以沒事
- **決策（2026-09-30，學習者拍板）：pgAdmin 密碼 `qqq123` 留在 git 歷史，不改寫。** 理由：只用於本機 pgAdmin、
  學習者確認沒有重複使用、repo private；改寫會讓 46 個 commit hash 全變、兩個遠端分支 force push。
  原則：密碼進過 commit 就當外流，**輪替才是讓它失效的方法**；改寫歷史只留給無法輪替的內容（個資）
- 過期 row 永遠留在 DB（備忘：`@Scheduled` 清理 job = Backlog B-03）
- `LoginResponse.refreshToken` 目前回空字串（假欄位）；refresh token 流程 = Backlog B-01
- 🔴 **`GlobalExceptionHandler` 的 `@ExceptionHandler(Exception.class)` catch-all 把 Spring MVC 框架例外全部壓成 500**
  （2026-08-22 P2.5-03 驗收時**由學習者自己發現**：`POST /api/urls/` 回 500 而非 404）。
  `NoResourceFoundException` 自己 `implements ErrorResponse` 且 `getStatusCode()` 回 **404**
  （spring-webmvc 6.2.16 `NoResourceFoundException.java:36,72-73`），但被 catch-all 接走後變 500。
  同樣受害的還有 `ResponseEntityExceptionHandler` 覆蓋的另外 19 個框架例外，例如
  `HttpRequestMethodNotSupportedException`(405)、`HttpMediaTypeNotSupportedException`(415)、
  `MissingServletRequestParameterException`(400)。**後果：4xx 偽裝成 5xx → 上線後告警為使用者打錯網址而狂響，
  客戶端也無從判斷該怎麼修。**
  **修法方向（併入 P4-03）：** ① 讓 handler `extends ResponseEntityExceptionHandler`（它一次涵蓋那 20 個例外）——
  但要注意現有的 `MethodArgumentNotValidException` / `HttpMessageNotReadableException` handler 與 base class 重疊，
  必須改成 override 對應的 `handleXxx` 方法，否則同一例外對到兩個 handler 會在啟動時報 ambiguous；
  ② 或在 catch-all 內先判斷 `if (ex instanceof ErrorResponse er)` 並改用 `er.getStatusCode()`。
  ⚠️ **不能寫 `@ExceptionHandler(ErrorResponse.class)`**——`ErrorResponse` 是普通 interface，不是 `Throwable`，編譯不過。
- **決策（2026-10-01，學習者拍板）：CI 觸發條件選 B——`push` 只限 `main` ＋ `pull_request`（不過濾）。**
  學習者的實際流程是**單人、直接 commit 到 `dev`、不開 feature branch**，導師因此建議 A（`push` 不過濾），學習者仍選 B。
  後果：沒開 PR 時 push `dev` **完全沒有 CI**（PR #1 開出時已實證）。緩解做法：工作期間讓 `dev → main` 的 draft PR 開著，
  每次 push `dev` 經 `synchronize` 被測到。若學習者日後常在沒開 PR 時 push，再提一次改回 A 或 push 加 `dev`
- **規則：`dev → main` 一律用「Create a merge commit」（已由 ruleset 強制，只允許 Merge）。** squash 與 GitHub 的 rebase merge 都會產生新 SHA →
  `dev` 與 `main` 歷史分岔，下一次 PR 舊 commit 全部重列並衝突。學習者曾描述「PR + squash 合回 dev 或 main」的流程，已說明差別
- **`IntegrationTestBase` 的 `@Testcontainers` 是 no-op**（2026-10-01 P2.5-07 課中發現，未登記為任務）：
  它只管理 `@Container` 欄位，而這裡沒有任何 `@Container`（容器由 static block 手動 `start()`）。
  真正起作用的是容器欄位＋`@ServiceConnection`。拿掉行為不變；留著會誤導讀者（學習者就以為它是必要元件）
- **Filter 層與 controller 層是兩套獨立的錯誤處理系統**：`@RestControllerAdvice` 接不到 filter 內產生的回應。
  未認證的回應由 `AuthenticationEntryPoint` 決定，Spring 的預設是 `Http403ForbiddenEntryPoint`（→ 403）；
  純 JWT 專案沒有 `httpBasic()`/`formLogin()` 去覆蓋它，所以 P2.5-01 前「沒帶 token」回的是 403 而非 401。
  已於 P2.5-01 覆寫為 401 + `WWW-Authenticate: Bearer`；錯誤 JSON 格式的統一延到 **P4-03** 一起做（避免做兩次）

## 環境注意（WSL2）

- **Repo 已於 2026-08-17 透過 `git clone` 搬到 ext4：`~/Projects/url-shortener`**（原本在 `/mnt/d` DrvFs）。
  搬家理由是 Windows 檔案系統上的 IntelliJ 連不到 Claude Code，不是為了效能或換行
- **換行（P2.5-06 已修，2026-09-30）：** `.gitattributes` 第一行 `* text=auto eol=lf`，例外 `backend/gradlew`（LF）、
  `*.bat`（CRLF）、`*.jar binary`。原本的 `/gradlew` 規則**從來沒套用到** `backend/gradlew`（`/` 錨定根目錄）。
  學習者的 IDE（`.idea` 未設 line separator = System-Dependent，最可能是 Windows 端）**仍會寫出 CRLF、也會吃掉檔案結尾換行**——
  現在 index 不受影響，但看到大量假 diff 時仍先用 `git diff --ignore-cr-at-eol` 判斷。改完 `.gitattributes` 用 `git check-attr` 驗證
- `.git-blame-ignore-revs` 已啟用（本機 `blame.ignoreRevsFile` 已設），renormalize commit `5e2ee25` 在內
- Docker Compose（`docker-compose.yaml`）服務：`postgres:16`（5432）、`redis:7-alpine`（6379）；
  `pgadmin` 區塊目前被註解停用（已改讀 `${PGADMIN_*}`）。app 本身尚未進 compose（P4-02）
- **憑證來自 repo 根目錄的 `.env`（gitignored，範本 `.env.example`）。** compose 自動讀；`application.yaml` 的
  datasource **沒有 fallback**（學習者決定），所以 `bootRun` 前要載入環境變數：
  `set -a; source ../.env; set +a`（在 `backend/`）或 IntelliJ Run Configuration。沒設時錯誤是
  `password authentication failed for user "${DB_USER}"`（見上方地雷）
- 測試：`./gradlew test`（整合測試用 Testcontainers singleton pattern + `@ServiceConnection`，需要本機 Docker，**不需要 `.env`**）。
  這句話在 2026-10-01 刪掉 `BackendApplicationTests`（`abfad28`）之後才真正成立——它是純 `@SpringBootTest`，
  靠本機 compose 的 5432 ＋ 已載入的 `DB_*` 才會過，CI 第一次跑就抓到
- **CI（P2.5-07，2026-10-01）：** `.github/workflows/ci.yml`，`ubuntu-latest` + `actions/checkout@v7` +
  `actions/setup-java@v6`（`temurin` / `21` / `cache: gradle`）→ `./gradlew test`（`working-directory: backend`），約 2.5 分鐘。
  runner 設 `CI=true` → `installGitHooks` 顯示 SKIPPED（log 已證實）。PR 事件 checkout 的是 `refs/pull/N/merge`
  （run 列表的 `headSha` 會誤導）。CI **不含** `spotlessCheck`（要改跑 `check` 才有）。
  **`main` 有 ruleset `protect main branch`（id `24262736`，2026-10-01 學習者建立）**：只能經 PR（approvals 0）、
  allowed merge methods 只有 **Merge**、required check `test`、禁 force push 與刪除、bypass list 空、**不**要求 linear history。
  驗證方式：`gh api repos/San-Zero/url-shortener/rules/branches/main`（建立 ≠ 生效，要查套用到分支的規則）。
  ⚠️ 導師曾推測「GitHub Free 的 private repo 不能設 required checks」——實測可以，該推測是錯的。
  後果：`main` 不能直接 push；CI 因外部因素壞掉時要先暫停 ruleset 才能合併
- **ArchUnit：** `archunit-junit5:1.5.1`（聚合包；只加 `archunit` 核心會缺 `@AnalyzeClasses`/`@ArchTest`，
  只有 api 沒 engine 會 0 測試綠燈）。engine 以 JUnit Platform 1.14.4 編譯，Boot 3.5.11 BOM 釘在 1.12.2，實測可跑。
  規則在 `backend/src/test/.../architecture/ArchitectureTest.java`：security filter 不得 `beMetaAnnotatedWith(Component)`、
  domain 不依賴 `org.springframework..`

## 進度快照（2026-10-01；真實來源永遠是 `analysis.md` 的 checkbox）

- Phase 1、Phase 2：全部完成，`docs/learning/` 有 15 篇筆記（P1-09 併入 P1-08）
- **P2.5-01 已完成**（2026-08-12，筆記 `P2.5-01-routing-and-security-boundaries.md`；
  §8.1 於 2026-08-20 補上 `AuthenticationEntryPoint` 插槽模型深入解析）
- **P2.5-02 已完成**（2026-08-20，筆記 `P2.5-02-configuration-namespace-and-logging.md`）
- **P2.5-03 已完成**（授課 2026-08-21，實作驗收並 commit 於 2026-08-22，commit `444dedb`；
  筆記 `P2.5-03-filter-registration-and-rate-limiting.md` 含修法 checklist §7 與驗收清單）
- **P2.5-04 已完成**（2026-08-24，筆記 `P2.5-04-input-validation-boundaries.md`；
  `./gradlew test` 全綠。checkbox 由學習者自行勾選）
- **P2.5-05 已完成**（授課 2026-08 下旬開始，中斷約 5 週，2026-09-30 完成；commit `065c340`；
  筆記 `P2.5-05-unique-index-and-append-only-migrations.md`；`./gradlew test` 38/38。checkbox 由學習者自行勾選）。
  課中學習者答錯並已修正的點（可作 quiz-me 素材）：「刪重複索引會變慢」、「沒有 checksum 的話 Flyway 會重跑改過的 V1」、
  「V2 覆蓋 V1」；Flyway 內部機制對學習者是新領域
- **P2.5-06 已完成**（2026-09-30，commits `5e2ee25`、`8fc09f3`（這兩個由 Claude 應學習者要求代為 commit）、
  `178c0ef`、`9630a12`；筆記 `P2.5-06-repo-hygiene-line-endings-and-config.md`。checkbox 由學習者自行勾選）。
  課中學習者答錯並已修正的點（quiz-me 素材）：「`git add` 預設會檢查行尾」、「renormalize 會讓 migration checksum 失敗」
  （P2.5-05 教過的內容沒留住）、「renormalize 後工作區就是 LF」、「Spring 會讀 `.env`」、
  「重建 container 就會套用新密碼」；兩度回答「我不知道」後以拆小題 / 選擇題帶出（git status 比對邏輯、JWT 字面值）
- **P2.5-07 已完成**（2026-09-30 – 10-01，commits `9427eac`、`2cf4b3f`（由 Claude 應學習者要求代為 commit）、`abfad28`；
  PR #1 `dev → main`（draft，同步 PR，50 commits）CI 綠燈；筆記 `P2.5-07-ci-github-actions-and-archunit.md`。
  checkbox 由學習者自行勾選；README badge（選配）未做）。學習者課前**完全沒碰過 CI**。
  課中答錯並已修正的點（quiz-me 素材）：忘了 CRLF shebang → `bad interpreter`（P2.5-06 §4 教過）、「CI 環境＝正式環境」、
  漏掉 checkout 步驟、以為要另裝 Gradle 與依賴、`onlyIf` 理由講反（「CI 沒被設定」）、
  「PR 開著時 push dev 只跑一次且測不同 code」（實為兩次、同 code）、「PR 的 CI 測的是 dev 最新 commit」（實為 merge commit）、
  以為 `@Testcontainers` 是必要元件、ArchUnit 依賴加成核心 `archunit`、紅燈實驗用 `@Component`（分不出 meta 與否）、
  `because()` 重述規則、「spotless hook 在 commit 之後執行」。
  亮點：主動質疑「`contextLoads()` 到底在測什麼、有沒有必要」；正確判斷重複註冊「今天沒有任何東西會發現」
- **Phase 2.5 全部完成（待學習者勾 P2.5-07）→ 建議先跑 `phase-review`，再進 P3-01**（開工第一個決策是 §F8 cache value 升級）
- 2026-07-12：學習者宣告選修主題 **OAuth 2.0 社群登入** → 登記為 **B-07**（教學地圖見
  `ROADMAP.md` Backlog 段）。概念課可在 Phase 2.5 期間穿插（不動 code）；實作屬
  post-Phase-4 選修，前緣仍是 P2.5-01

## 交接紀錄

- **2026-07-08** — Claude Fable 5 完成 Phase 2 後全面 review（`docs/code-review-2026-07-08.md`），
  新增 Phase 2.5 與 Backlog、建立本檔案與 Teaching Quality Contract；此後導師模型改為 Opus 4.8。
  同日移除 `.agents/skills/` 重複副本，`.claude/skills/backend-tutor/` 為唯一正本。
  同日建立 `CLAUDE.md` 與 `.claude/settings.json` 護欄（backend/src 的 Edit/Write 一律 ask），
  並留下工具鏈計畫 `docs/claude-code-tooling-plan.md`——`phase-review`（Phase 2.5 結束時建）與
  `quiz-me`（Phase 3 前建）兩個 skill 的規格在裡面，時間到了照規格建。
- **2026-07-10** — Fable 5 離場前 leave-behind：**提前建置 `phase-review` 與 `quiz-me`**
  （照工具鏈計畫 §2.1／§2.3 規格；phase-review 附 `references/phase-checklists.md`，
  把各 phase 的審查獵點固化成清單，工具鏈計畫狀態已同步更新）。自此所有角色
  （導師／reviewer／出題者）皆由較低階模型執行——品質依靠檔案裡的契約與 checklist，
  不依靠模型記憶。學習者職涯總圖在 vault：`30_Resources/Backend/roadmap-backend-engineer.md`
  （本專案＝其 Stage 0，出貨定義＝P2.5→P3→P4＋B-01、B-05）。