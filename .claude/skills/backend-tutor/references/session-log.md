# 上課紀錄（進度快照）

> `PROJECT-NOTES.md` 的一部分。不要整份讀：在 repo 根目錄跑 `bash .claude/skills/backend-tutor/find-notes.sh '<任務編號或類別名>'`，只讀相關條目。
> 維護規則：一個任務一個頂層 bullet，新條目加在檔尾。這份只增不減，所以開課時不讀它。

## 進度快照（2026-11-09；真實來源永遠是 `analysis.md` 的 checkbox）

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
- **Phase 2.5 全部完成**（P2.5-07 已勾）。當時 `phase-review` 未跑（學習者直接進 P3-01）；七個修復已在 2026-10-16 的 review 補驗收，全部 ✅
- **P3-01 已完成**（授課 2026-10-01 – 10-05；commits `af3b5b7`、`82551f9`、`ad285c1`、`4dba8ff`、`0fbdfc0`、`bb467be`、
  `45554a8`、`e7eab10`；筆記 `P3-01-async-click-recording.md`；`./gradlew test` 48/48、`spotlessCheck` 通過；
  `bootRun` 手動驗證由學習者確認成功。**checkbox 由學習者自行勾選。** 文件已於 `69aed54` commit）。
  Step 5–6 與收尾驗收中的錯誤（quiz-me 素材）：Awaitility import 到 `org.testcontainers.shaded...`；
  `isNotInstanceOf` import 到 Tomcat 的 `RejectedExecutionHandler`（永遠綠）、比對 interface 而非 `AbortPolicy`；
  為測試另加一個 constructor → Spring `No default constructor found`、所有 integration test 紅；
  預測「P4-04 加 `isActive` 後 snapshot 測試 1、2 都紅」（實為測試 2 綠——這正是「不是 breaking change」的證明）；
  nullable 那題兩度跳過，導師直接給答案。算術單位錯三次（9,640、2.5 MB）→ 可列入 weak-spots。
  亮點：自己質疑「測試寫死設定值，日後調 YAML 就會紅」→ 帶出「驗規則不驗數值」；紅燈實驗都有實際做並貼出失敗訊息
  Step 1 驗收中抓到的 bug（quiz-me 素材）：`readValue(null)` 丟 `IllegalArgumentException` 不是 `JsonProcessingException`
  → 每次 cache miss 都 500（重構時拿掉了原本的 `Optional.ofNullable(value)`）；`set(url)` 用 `url.getShortCode()` 當 key
  → alias 永遠不命中（寫入 key 與讀取 key 來源不同，測試全綠也抓不到）；前綴少冒號 `url:v2`；讀取用 `Url.class` 而非 `CachedUrl`；
  `Optional.ofNullable` 用在不可能為 null 的值；`never()` 驗證裡放 `ArgumentCaptor`；不知道 Mockito matcher 全有或全無規則（`eq`）；
  stub 了錯的參數（`findByShortCode("b")`，實際呼叫是 `"my-blog"`）卻因預設值而綠燈；
  **以為 Mockito 對未 stub 的 `Optional` 方法回傳「不確定是否為空」**（實為固定 `Optional.empty()`，課中講過一次仍答錯）。
  紅燈實驗已做（改回 `url.getShortCode()` → `Argument(s) are different!`）
  ⚠️ **更正導師 checklist：`clickedAt` 不能在 `@Async` 的 `record()` 裡 `now()`**（那已是排隊後的時間）→ 由 controller 在
  request 執行緒取得、當參數傳入（`record(urlId, clickedAt, ip, ua)`）。DB 的 `DEFAULT now()` 也無效：Hibernate INSERT 會列出
  該欄並送 NULL，DEFAULT 只在欄位被省略時生效。`@Column(nullable)` 在本專案是純文件：validate 不驗、且有 Bean Validation 時
  Hibernate 關閉 runtime null 檢查（6.6.42 `TypeSafeActivator.java:114-118`）——學習者曾把 nullable 整組寫反、測試照綠。
  **Step 4 決策：** `queue-capacity: 50000`（~5 秒卡頓、~25 MB；128 MB heap 下約 20%、重啟最多丟 5 萬筆）、`core-size: 4`
  （Hikari `maximum-pool-size: 10`，點擊寫入最多佔 4 條）。**`max-size` 必須同時設成 4**：queue 有上限後，queue 滿會走到
  「開新執行緒」那步，預設 max = `Integer.MAX_VALUE` → 執行緒無限增生、rejection handler 永遠不會觸發。
  Step 3 驗收中的錯誤（quiz-me 素材）：測試用 Java `assert`（依賴 `-ea`；Gradle 8.14.4 `Test` 預設開，失敗訊息無 expected/actual）；
  寫了「故意傳反參數、斷言存反」的測試（保護不到呼叫端；呼叫端順序要在 Step 5 controller test 驗）；算術 50,000×0.5 KB 寫成 2.5 MB
  課中答錯並已修正的點（quiz-me 素材）：**PR 的 CI checkout 的是 dev 最新 commit（P2.5-07 已錯過一次，重複錯）**、
  `split(":")` 只切第一個冒號、「舊 value 會被 TTL 清掉所以不需要版本機制」、「加欄位就要升 v3」、
  「用『一段時間沒新事件』的警報偵測丟資料」（間接症狀，DB 變慢時仍有 160/s 寫入，不會響）、
  「`UrlService` 自己解析 cache 的 JSON」（封裝）；算術 10,000−160 寫成 9,640。
  三度「不了解問題」後以時間軸／選擇題／填表帶出（背景執行緒自行查 id、proxy 從 constructor injection 切入、cold cache）。
  亮點：自己推出 Tomcat 會回收重用 request 物件；選 A（controller 觸發）理由是關注點分離
- **P3-02 已完成實作**（授課 2026-10-05 – 10-07；commits `9187639`、`b5c09d8`、`2dc6b1a`、`d724082`，四個各自可編譯；
  筆記 `P3-02-click-stats-aggregation.md`；`./gradlew test` 62/62、`spotlessCheck` 通過。**checkbox 由學習者自行勾選；**
  文件已於 `4f45b23`、`8d6fc55` commit）。`getUrlStats` 尚無呼叫端（controller = P3-03）。
  學習者四度要求導師「在測試加上註解」（`AnalyticsServiceTest`、`ClickEventRepositoryIntegrationTest`、`UrlTest`）與 service 交易註解。
  **重複犯的錯（建議進 weak-spots）：** Mockito matcher 混用、stub 錯參數（`"b"`）、`Optional.ofNullable` 用在非 null 值——三項都是 P3-01 錯過的；
  IDE import 選錯第三次（`jakarta.transaction.Transactional`）；多次 `AM`（index 舊版本）。
  收尾驗收時「時區三陷阱」那段跳過、REPEATABLE READ 只答機制 → 時區是本課最弱的一塊。其餘錯誤清單見筆記 §10。
  亮點：自寫 `TimezoneTest` 實測、主動要求先測 projection 型別、紅燈實驗全做並抓到導師預測錯誤（搬 ③ 時 #4 不紅）
- **P3-03 已完成**（授課 2026-10-08，單日完成；commits `a79ec25`（refactor：DTO 重塑＋時區常數）、`4bcc923`（feat：controller＋測試）；
  筆記 `P3-03-stats-endpoint-and-response-contract.md`；`./gradlew check` 通過：67/67、JaCoCo 行 84.0%。**checkbox 由學習者自行勾選。**
  文件已於 `e2acfae` commit）。學習者兩度要求導師加註解（時區互指註解、新測試）。
  **重複犯的錯（建議進 weak-spots）：** 時區機制（暖身答「差一天」，實為 8 小時；漏 session 時區由 client 決定——P3-02 最弱處再錯）；
  `AM`／IDE 自動 stage 空殼（第 N 次）。新錯：302 當成「找到資料」、mock 需要被 mock 者的依賴、`timezone` 放每筆、
  例外說成「本身是 403」、驗收只講 what 不講 why。多個蘇格拉底問題被跳過（「放一起的理由」、4a 證明什麼、改寫舊 Javadoc）→
  導師直接給答案。亮點：主動質疑 `.daily.days` 命名、正確推出 stats 不需 regex、主動補 timezone 斷言、commit 拆分乾淨
- **P3-04 已完成**（授課 2026-10-08 – 10-09；commits `b31fdb8`、`e514adf`、`b4a23b5`、`9bd2f5b`、`30fce2d`、`da4ee86`，
  **由導師應學習者要求代為 commit**，在臨時 worktree 逐一確認可編譯；筆記 `P3-04-structured-logging-and-mdc.md`；
  `./gradlew check` 通過：81/81、JaCoCo 行 85.7%。**checkbox 由學習者自行勾選。** 文件（筆記＋本檔＋`analysis.md`）由導師 commit）。
  學習者有 ELK／Loki 與碩論（Netty、MDC 加 `requestId`）經驗，本主題以 Advanced 深度授課。
  手動驗證（dev `bootRun`、`curl -i`、`task-N` 帶同一個 id）學習者已完成（2026-10-09 回報）；Step 4／5 的三個紅燈實驗
  （快照搬內層、拿掉 `@Bean`、`console: ""`）也已完成（同日回報，未附輸出）。
  PR #4（`dev → main`）由導師應學習者要求 push 並建立。
  **重複犯的錯（建議進 weak-spots）：** **shaded import 第二次**（`org.testcontainers.shaded...jackson`；P3-01 是 Awaitility）——測試照綠，更難發現；
  `AM`／IDE 自動 stage 空殼（7 個檔案）；**P3-01 查過的「rejection handler 在呼叫端執行緒」答錯**（以為 WARN 沒有 MDC）；
  整合測試沒繼承 `IntegrationTestBase`（`${DB_USER}`）。
  新錯：`requestId` 放「驗證與限流之後」、舊 token 處理答「強制全部重新登入」、測試方式 M,M,U,T,T（正解 U,T,U,U,O）、
  路徑 `/api/url/` 少 `s` 但測試照綠、對真物件 `when()`、清空測試在任務裡觀察、漏 `MDC.put`（紅的原因錯）、try/catch 吞例外、
  YAML `correlation:` 沒給值。跳過「自癒 bug」與清理所有權兩題 → 導師直接給答案。
  **導師錯誤（已更正並寫進筆記 §9）：** 預測 setHeader 放 finally 時 302 會紅（實為只有帶 body 的回應會 commit）。
  亮點：自己提出 cache key 開欄位、選 (c) 理由正確、預見 ArchUnit 衝突、**自己選用真的 `JwtTokenProvider` 測 filter**（優於導師建議）、
  如實回報「沒有測試報錯」因而抓到導師預測錯誤
- **P3-05 實作完成**（授課 2026-10-09 – 10-13；學習者自己 commit：`1b0cced`（Step 1–3 合一，避免停在巧合放行的狀態）、
  `043cc48`、`e32bee7`；筆記 `P3-05-actuator-health-and-metrics.md`；`./gradlew check` 通過：89/89、JaCoCo 行 86.7%。
  **checkbox 由學習者自行勾選。** 文件（筆記＋本檔＋`ROADMAP.md`＋`analysis.md` 的 B-08）與 `dev → main` PR 由導師應學習者要求 commit、push 並建立）。
  手動驗證 6a–6d 全做，6d（250 個 redirect 卡在 paused Redis）：8081 liveness 0.0047 秒、8080 `/livez` 32.8 秒，
  時間戳對上「洪水開始後 60 秒」→ health 會說謊的實證（P4-02 healthcheck 打 8080 的依據）。
  **重複犯的錯（建議進 weak-spots）：** **整合測試沒繼承 `IntegrationTestBase`——第二次**（P3-04 也是）；MockMvc 那題跳過兩次 → 導師直接給答案。
  新錯：「Prometheus 用長效 JWT」、discovery 連結誤認為 `show-details` 效果、`/health` 少 `/actuator`、`heath-path` 錯字（後兩者被測試抓到）。
  答對：**rejection handler 的 WARN 有 `requestId`**（P3-04 弱點已補上）、tag 基數、`FunctionCounter` 選 B 的理由。
  **導師錯誤（寫進筆記 §8）：** Redis stop 會卡 60 秒（實為 0.36 秒快速失敗）、500「完全沒有 log」（dev 有 devtools 的 WARN）、
  未暴露 endpoint 回 404（實為 500）、漏 `ssl` component、8081 `/foo` 心中預測 401（實為 500）。
  亮點：自己看出 `/actuator` 被巧合放行、選 B 證明新規則、紅燈實驗與選做實驗全做。
  收尾思考題（K8s liveness 打 8080 `/livez`、6d 情境）：學習者答「會重啟、重啟沒用（問題在 Redis）」正確；導師補充「更糟」：
  queue 點擊丟失、所有 pod 同時重啟、重啟迴圈；根本解是 B-08 短 timeout＋降級，probe 設定（liveness 保守）是第二道防線。
  留給 B-08 的開場問題：timeout 太短的代價（Redis 偶爾 0.6 秒 vs timeout 0.5 秒）
- **P3-06 已完成**（授課 2026-10-13 – 10-16；學習者自己 commit：`f7fde21`、`334493a`、`fe49daf`、`6593454`、`57b664f`；
  筆記 `P3-06-openapi-docs-and-contract.md`；`./gradlew check` 通過：97/97、JaCoCo 行 87.0%（分支 70.5%）。
  **checkbox 由學習者自行勾選。** → **Phase 3 全部完成**。
  導師應學習者要求（「檢查並補上缺失」）直接改了 controller：stats 補 403、`UrlController` 400 描述、`@ResponseStatus(OK)` 註解。
  **重複犯的錯（建議進 weak-spots）：** **整合測試沒繼承 `IntegrationTestBase`——第三次**（P3-04、P3-05、P3-06）；
  `AM`／IDE 自動 stage 空殼（`OpenApiConfig`、`ApiDocsIntegrationTest`）；IDE 補錯 import（`org.hibernate.annotations.Source`）。
  新錯：單數 `@SecurityRequirement`、漏 `HttpMethod.GET`、「逐個加入」、「程式碼才是真實來源」、register 409 寫成 400、
  漏 `@Valid` 帶來的 400 與 redirect 的 410、**紅燈實驗做完沒還原**（`SecurityConfig` 的 `if`、單數 import；commit 前 review 抓到）。
  跳過「login 401 vs filter 401」、「401 範例怎麼修」→ 導師直接給答案。預測題常不寫預測、直接回報結果。
  亮點：選 C 理由正確（預設安全）、自己看出 `/swagger-ui.html` 巧合擋下、從截圖發現全部有鎖頭、
  規則測試未寫前先做紅燈並如實回報「沒有測試報錯」。
- **2026-10-16 phase review（Phase 2.5＋3）：** `docs/code-review-2026-10-16.md`，9 個 findings（🔴×2、🟠×3、🟡×3、🧭×1）
  → 新增 **Phase 3.5 Hardening Sprint（P3.5-01～08）**，前緣改為 **P3.5-01**（alias 被自動碼搶走）；P3.5-01／02 必須在 P4-02 之前完成，
  其餘可與 Phase 4 穿插。§F9 掛在 P4-04 開工第一件事
- **P3.5-01 已完成實作**（授課 2026-10-16，單日完成；學習者自己 commit `918921a`（紅燈 integration test＋修法＋unit test 同一個 commit）；
  筆記 `P3.5-01-generated-code-alias-collision.md`；`./gradlew check` 通過：99/99、JaCoCo 行 87.0%（分支 72.0%）；dev DB 偵測查詢 0 筆；
  P2-09 §6 已由導師更正。**checkbox 由學習者自行勾選。**）導師應學習者要求在產碼迴圈上方加註解（只加註解，formatter 預覽確認）。
  未回報：unit test 的紅燈實驗。
  **重複犯的錯（建議進 weak-spots）：** **預測題持續跳過**（P3-06 起的模式，本課兩次）；回答「我不知道」→ 導師直接給答案（攻擊者分析、Fermi 估算）；
  驗收題「為什麼查兩欄 ≠ 不可能相同」一開始看不懂題意——**問「舊做法為什麼不夠」時要給填空骨架**，學習者容易改答「新做法做了什麼」。
  新錯：紅燈測試選 unit test、第一版紅燈紅在 `DuplicateAliasException`（B 傳了 `alias`）、「第一位不會是 A」（大小寫）、「兩個都不通過」（實為 `||`）、
  SQL 逗號 join 只 SELECT 一邊、Javadoc「上一個測試」放在檔尾（已改）。暖身（P3-06）兩題都只答一半。
  亮點：READ COMMITTED 時間軸、`n+2`、`setval` 往回撥的風險、自推「同列自撞無害」、自己抽 `isTaken`、紅燈預測正確
- **P3.5-02 已完成實作**（授課 2026-10-16 – 10-18；學習者自己 commit `0de73d7`（4 個檔案同一個 commit，沒混入導師檔案）；
  筆記 `P3.5-02-jwt-secret-fail-fast.md`；導師以 `env -u JWT_SECRET ./gradlew check` 重跑：99/99、spotless、JaCoCo 門檻通過；
  學習者回報驗收 ②③④ 通過但**未貼輸出**；GitHub Actions 實跑待 push。**checkbox 由學習者自行勾選。**）
  導師應學習者要求：替 `.env.example` 加註解（學習者之後自行刪短成兩行）、**收尾驗收兩題由導師代答並寫進筆記 §7**。
  **重複犯的錯（建議進 weak-spots）：** **跳題／要求直接給答案的比例持續上升**（本課：暖身 1、`@ConfigurationProperties` 半題、測試 secret 三選項、UTF-8 第 2 題、收尾兩題）；
  **答了另一個問題**（問「哪個最危險」答「該選哪個」——P3.5-01 同型）；忘了 P3-04 自己的 fail open 決策（以為偽造 token 需要 `userId`）；
  P2.5-06 的字面值陷阱沒留住。→ 下一課的驗收題建議**一次只問一題、給填空骨架**，並在學習者要求代答前先給選擇題版本
  亮點：三類測試紅綠預測全對；「服務在跑＝secret 一定是部署的」；「原本的 secret 會被打包進 jar」（可達性）；主動延伸問金鑰長度與速度
- **P3.5-03 已完成實作**（授課 2026-10-18 – 10-22；學習者自己 commit：`694e8b8`（限流，6 個檔案）→ `063918d`（dummy hash，2 個檔案），
  commit message 由導師應要求提供；筆記 `P3.5-03-auth-rate-limiting.md`；`./gradlew test` 103/103，學習者回報 `./gradlew check` 通過（JaCoCo 行 88.0%、分支 73.2%）。
  **checkbox 由學習者自行勾選。**）導師應學習者要求只加註解：`IntegrationTestBase`、`SecurityRoutingIntegrationTest:135-136`、`UserService`、`UserServiceTest`（spotless 預覽 clean）。
  review §F3 三條驗收全部 ✅（決策見架構決策區「認證端點限流與時序列舉」）。
  **重複犯的錯（建議進 weak-spots）：** **算術單位錯**（login CPU 答 0.3 核心，實為 0.0045——P3-01 起第 N 次）；**跳題持續**（`OncePerRequestFilter` 回憶題、
  「`Policy` 為什麼不存欄位」、commit 順序題）；properties 設定**兩輪 review 才改齊**（外層缺 `@ConfigurationProperties`、預設值與 YAML 不一致兩次、
  `@DurationMin` 無下限、缺 `@Valid @DefaultValue`）；改程式時引入退步（`findAny().get()`）。
  新錯：IP 與 IP＋email 對撒網攻擊的效果寫反、「被堵塞」（應為 CPU 飽和）、register 額度提議「capacity 低、refill 快」（角色顛倒）、
  測試裡寫了編譯不過的斷言。兩題選擇題答對但標「不確定」（同一個 encoder、guard 的 500）。
  亮點：**決策 4 的量化論證（1445 vs 174 次/天）推翻導師的「不防」建議**；自己質疑 `List` vs `HashMap`；問整合測試的修法會不會波及單元測試；
  跑全套才發現 4 個紅並追問；紅燈預測正確；兩次 BCrypt ≈ 540 ms 推理正確；**單一 `matches` 呼叫的寫法優於導師 snippet**；新測試一次寫對。
  導師失誤：一則 review 誤用英文回覆（學習者要求改回繁中）
- **P3.5-04 已完成實作**（授課 2026-10-22 – 10-24；學習者自己 commit：`8acbbdc`（`@Size`）→ `c90551e`（catch＋`saveAndFlush`）→ `7ef284a`（大小寫＋V3＋整合測試，amend 一次），
  commit message 由導師應要求提供；筆記 `P3.5-04-registration-uniqueness-and-email-case.md`；`./gradlew test` 107/107、`spotlessCheck` 通過（導師重跑）。
  **checkbox 由學習者自行勾選。**）導師應學習者要求加註解，學習者反映太多後砍到 8 行（偏好已記在「學習者輪廓」）。review §F4 三條驗收全部 ✅。
  **重複犯的錯（建議進 weak-spots）：** **答了另一個問題——第三次**（SEQUENCE 題答動機不答後果；P3.5-01、02 同型）；**驗收題講 what 不講 why**（P3-03 同型）；
  **`AM`／IDE 自動 stage 空殼，這次是 migration**（空 V3 → Flyway 記成已套用；commit 前導師抓到）；IDE 選錯 `jakarta.transaction.Transactional`（P3-02 同一個）；flush 時機「不知道」。
  新錯：catch 後「丟原本的例外」、把 `alias != null` 的押寶說成證明、選 A 的理由是「不准改 SEQUENCE」（修法 ≠ 禁令）、正規化先選 DTO（HTTP 入口 ≠ 後端入口）、`1l`。
  跳過（可選）：`RegisterRequestValidationTest`、`Locale.ROOT` 釘選測試、`(message, cause)` 建構子。
  亮點：自己推出 300 字元 email 被誤標 409 的後果；`alias == null` → 500 的理由自己講對；決策前先問業界做法、先釐清選項要防什麼；
  主動指出註解太多；commit 順序與範圍都照「每個 commit 可部署」；三個紅燈都看過
- **P3.5-06 已完成實作**（2026-10-26；學習者自己 commit `da537d7`（`ci.yml` 改跑 `check`、step 改名 `Run checks`、job 名不動），commit message 由導師提供；
  `dev` 推上 GitHub 並開 **draft PR #7 `dev → main`**（P3.5-01–05 首次在 CI 上跑，綠燈——P3.5-02 的「實跑待 push」結案；Phase 3.5 做完再轉 ready 合併）。
  **checkbox 由學習者自行勾選。**）review §F6 三條驗收：① 紅燈實驗 PR #8（`--no-verify` 破壞 `Base62Encoder` 縮排）→ `:spotlessJavaCheck FAILED`、
  `mergeStateStatus: BLOCKED`，PR 已關、branch 已刪；② +4s（見上方環境注意「CI」）；③ 學習者講出「`--no-verify` 跳過」與「hook 只跑 `spotlessApply`、不跑測試／覆蓋率」。
  筆記 `P3.5-06-ci-quality-gates.md`。未做（可選）：覆蓋率門檻的紅燈實驗。**決策 A（學習者拍板）：不做 fail fast（`spotlessCheck check`）、不加 `--continue`**——
  hook 已擋掉絕大多數格式錯誤；兩種順序在「第一個失敗就停」下都只看得到一個問題，想一次看全部要的是 `--continue`。
  答錯並已修正的點（quiz-me 素材）：**FK 方向又弄混（P3.5-05 剛教過）**——刪 URL 時 CASCADE 的查找答成「靠 `urls_pkey`」（應為 `click_events` 上的 `(url_id)` 前綴）；
  **答了另一個問題——第四次**（暖身 Q1 講過程不講後果）；以為「不准合併」還沒有（ruleset 早已 required `test`）而提議另開 job（非 required → 紅了也能合併）；
  預測「格式錯誤一開始就跳錯、test 不會跑」（格式 ≠ 編譯錯誤）；以為覆蓋率門檻最貴；「hook 沒有檢查格式」（apply 是修正、check 是驗證）；驗收第 3 題先只答一半。
  亮點：**自己跑 `--profile`，用數據回答「會多多少時間」**；實驗步驟一次做對、清理完整。
  導師失誤：第一次 cache miss 只用「7 天清除」解釋，漏了 scope（PR #8 才發現並更正）；「如果結果是 163→158 你要怎麼記錄」這種假設題學習者看不懂——改問具體的
- **P3.5-07 已完成實作**（授課 2026-10-26，單日完成；學習者自己 commit `27adb0d`（5 個測試檔），commit message 由導師提供；
  `:137` Javadoc 由導師應要求改寫（單次授權）；`./gradlew check` 107/107（導師重跑）。**checkbox 由學習者自行勾選。**）
  筆記 `P3.5-07-mockito-strict-stubs.md`。review §F7 三條驗收全部 ✅（紅燈實驗學習者親手做；浮出 0 個無效 stub）。
  **review §F7 的位置清單漏了 `UserServiceTest`**（`@Mock`＋`openMocks`，看似 strict 實則不是）。決策：一律手動 `new`；`opsForValue()` stub 搬出 `setUp`（選項 a）。
  未做（可選）：`UrlServiceTest:231-251` 的 20 行「為什麼是 my-blog 不是 b」註解可縮短（工具已會擋）。
  答錯並已修正的點（quiz-me 素材）：**答了另一個問題——第五次**（預測題只答「為什麼不生效」不答「回傳什麼、紅或綠」；暖身 Q2 答流程不答「故意弄壞」）；
  「Mockito 分辨不出參數寫錯」；A／B（`mock()` vs `@Mock`）不知道差別（直接給答案）；「`UserServiceTest` 是 strict」（`openMocks` ≠ session）；
  `@InjectMocks` 給「空的 Clock」（實為 `null`）；檢查說成「測試」；兩次沒預測就跑。
  亮點：**`Optional.empty()` 這次答得精確（P3-02 錯過）**；驗收兩題（編譯錯誤、`@Mock` 為 null）一次答對；正確預測 `setUp` stub 的 `UnnecessaryStubbingException`
- **P3.5-08 已完成實作**（授課 2026-10-26 – 10-27；學習者自己 commit：`0dde24a`（refactor：注入 `Clock`）→ `e2433f6`（fix＋3 個單元測試，amend 一次改註解）→
  `a951fb7`（整合測試），commit message 由導師提供；筆記 `P3.5-08-sub-second-ttl-and-clock.md`；`./gradlew check` 112/112（導師重跑）。
  **checkbox 由學習者自行勾選——勾完 Phase 3.5 全部完成**，建議跑 `phase-review`、draft PR #7 轉 ready。）review §F8 兩條驗收 ✅；review 本身的錯誤（`-1` → 永久 key）已就地更正。
  **重複犯的錯（建議進 weak-spots）：** **`AM`／IDE 自動 stage 空殼——又一次**（整合測試 index 是空 class，commit 前導師抓到）；**講 what 不講 why**（確認題漏「因為是 mock」、註解第一版只唸 `if`）；
  **`Duration` 負數往下取整**（選 0）；「永久 302 比 500 好」（大聲 vs 安靜——P3.5-07 剛教過同原則）；「Step 1 後 bug 2 消失」（`systemUTC` 會走）；
  `isBefore` 為 false 的邊界寫反（`<` 而非 `≥`）；mock 題四格全錯（混淆情境＋不知道 `EX` 是什麼）。
  亮點：**預測題全部先寫再跑、全對**（Step 2 的 NPE、Step 4 的 `Caused by`）——P3-06 起的跳過模式本課沒出現；自己選 A 且理由正確；**主動質疑註解措辭**（「不進位」讀者看不懂）。
  **導師失誤：** `EX 0` 一路使用卻沒先定義（學習者問「`EX 0` 是什麼？」）→ 外部系統的指令／參數第一次出現時就給定義＋可自己跑的實例（`redis-cli`）
- **2026-10-27 phase review（Phase 3.5）：** `docs/code-review-2026-10-27.md`，3 個 findings（🟠×1、🟡×2）＋其他觀察；**Phase 3.5 八個修復全部 ✅**（逐條驗收表在報告文末）。
  → 新增 **Phase 3.6 Follow-ups（P3.6-01～03）**，前緣改為 **P3.6-01**（密碼 bytes vs 字元）；建議順序 P3.6-01 → P3.6-03（P4-02 前）→ P3.6-02。
  三個 findings 都是 Phase 3.5 剛教過的家族（長度單位、取整方向、設定 fail fast）——開場可用「P3.5-0X 的哪個觀念能套到這裡？」連結。
  review 本身也記錄了 10-16 §F8 的錯誤：review findings 是假說，教之前要驗證
- **P3.6-01 已完成**（2026-10-27，`27c4ca6`，筆記 `P3.6-01-password-length-units.md`）。
- **P3.6-02 已完成實作**（2026-10-27 一堂課完成；學習者跳過建議順序先做 02、要求跳過暖身；學習者自己 commit `2762573`，message 由導師提供；
  筆記 `P3.6-02-retry-after-rounding.md`；`./gradlew test spotlessCheck` 119/119（導師重跑）；修前紅由導師在 scratch 副本改回 `/` 驗證：4 條紅）。
  **checkbox 未包含在 `2762573`——由學習者自行勾選。** review §F2 三條驗收 ✅。
  答錯點（建議進 weak-spots）：`long` 除法答 0.59；**單向保證當雙向**（追問兩次）；`ceilDiv` 回 0 的條件；「兩種紅」答原因不答差別。
  亮點：取整方向一次選對且從「誰付代價」論證；預測紅燈全對；主動加註解（採用導師稿）。
  **導師失誤：** Bucket4j 0 ns 的解釋一次塞太多（→ 教法提醒 P3.6-02 ①）；課中把 `:564` 說成 `:565`（筆記已更正）
- **P4-01 已完成實作**（授課 2026-10-29 – 10-30 一堂課；學習者自己 commit `54c4ef8`，message 由導師提供；筆記 `P4-01-dockerfile-multi-stage.md`；
  Step 1–6 檢查點全部由學習者跑：`docker build --check` 無警告、只有 `application` 層重建、改回來全部 `CACHED`、`/livez` UP、non-root、heap 768 MB、8081 不對外、`docker stop` exit 143。
  **checkbox 由學習者自行勾選**（10-30 工作區已勾、未 commit）。決策、地雷、教法提醒見上方各段。前緣 → **P4-02**
- **P4-02 已完成實作**（授課 2026-10-30 – 10-31 一堂課；學習者要求跳過暖身；學習者自己 commit `d567f62`，message 由導師提供；筆記 `P4-02-compose-health-checks-and-env.md`；
  Step 6a–6g 檢查點全部由學習者跑）。CLAUDE.md 的 Commands 已更新（`up -d postgres redis` 需要完整 `.env`、`up -d --build --wait`、Compose 段落）。
  **checkbox 由學習者自行勾選。** 決策、地雷、教法提醒見上方各段。前緣 → **P4-03**
- **P4-03 已完成實作**（授課 2026-10-31 – 11-02；學習者自己 commit，message 由導師提供：Step 1 `9453f9b`、Step 2 `8c4ca5b`、Step 3 `33ef471`、Step 4 `539508f`（cause＋actuator 測試）＋註解修正；
  筆記 `P4-03-problem-details-error-contract.md`；全套 154 綠；Step 3 以 compose curl 驗過 401／429）。課中新增 **B-10**（constraint name 翻譯）、B-09 拿掉 `ErrorResponse`；
  CLAUDE.md 的架構段與「Error contract」設計決策已更新。**checkbox 由學習者自行勾選。** 決策 ①–⑪ 見架構決策「錯誤格式」。前緣 → **P4-04**（先還 §F9 的設計債）
- **P4-04 已完成**（授課 2026-11-04 – 11-06；學習者自己 commit，message 由導師提供：`04804a5`、`ea5cd85`、`7b9d74a`、`88183c6`＋各 step 的 docs(tutor)；
  筆記 `P4-04-soft-delete-and-cache-eviction.md`；全套 164 綠＋`check`）。學習者自己勾 checkbox。CLAUDE.md 架構段（port、ArchUnit 規則、最內層原則）、
  redirect／cache 決策、新增「Soft delete」決策已更新。決策見架構決策「URL soft delete」。前緣 → **P4-05**（README；review 10-16 其他觀察：open redirect 立場、CORS 描述）
- **P4-05 已完成**（2026-11-07；筆記 `P4-05-readme-and-technical-writing.md`；學習者授權導師直接 commit；**checkbox 由學習者自行勾選**；前緣 → **P4-06**）：學習者拍板 ① 優先讀者＝面試官（倒金字塔：讀得最少的人決定開頭）② API 段落＝端點表＋怎麼開 Swagger（Swagger 預設關、只有 `dev` profile 開，
  GitHub 上看不到）；**不 commit OpenAPI 規格檔**（副本會過時；需要時用測試比對產生的與 commit 的）——候選 Backlog，觸發：有人需要細節卻無法自己跑後端（例：P4-06 部署後對外）。
  1a 學習者抓到 Features 的 Analytics 誇大、經提示抓到「Custom Short Codes」用詞錯（short code ≠ alias）。**之後學習者要求「README 交給導師寫、自己確認」**（docs，非 `backend/src`）→
  導師依骨架寫完整 README（第一屏一段話＋技術棧＋架構圖＋設計決策表、Quick start curl 流程、Local development、API 表＋錯誤 type 表、Design notes、Scope and known limitations），
  並改 `analysis.md` §7 CORS 行（「Not configured」）。**open redirect 立場（學習者選 B）：README 寫「out of scope」＋下一步是建立時查威脅情資服務；登記 B-11**
  （三層：自建清單＝幾乎擋不住；建立時查外部服務＝B-11，最難的是 fail open/closed 政策；轉址時查＝本地同步資料庫，學習者判斷太複雜 → 只寫成 B-11 的升級觸發）。
  **Step 5 Quick start 實跑（2026-11-07，學習者要求導師代跑）：** `up -d --build --wait` 1 分 27 秒 Healthy；`alice@example.com` 在 dev DB 已存在（不同密碼）→ 409／401 連鎖；
  換專屬 email／alias 重跑第 3～9 步全部符合（302、`allTimeClicks` 1、204、410 `url-deactivated`）。副作用：dev DB 多了 user 37、URL `cq`（已停用）；app 容器仍在跑（佔 8080）。
  修正 README：`cp .env.example .env` 加註「first time only: overwrites」（導師跑時刻意跳過，否則會蓋掉學習者的 `.env`）。
  學習者 LGTM 後要求中文版 → `README.zh-TW.md`（導師翻譯；兩檔頂端互相連結；「以英文版為準」的註記學習者要求拿掉）。結構逐項對齊（標題 26、表格列 31、程式碼區塊 14，指令只差 TOKEN 佔位字）。
  **之後改 README 任一份都要同步另一份**（同「單一來源」的代價：翻譯是副本）。學習者選擇跳過 2 分鐘讀者測試。
  `analysis.md` §7 其餘過時描述也對齊現況（學習者選 A）：refresh token（stub，B-01）、限流（三條規則、in-memory、B-02）、驗證 annotation（無 `@URL`）、URL 過濾（allowlist＋B-11）
- **P4-06 進行中**（開課 2026-11-07，跳過暖身）：學習者雲端經驗「很久以前開過 VM」→ **當新手教，會一點 Linux**。網域在 **Cloudflare**（橘色雲＝第二層 proxy → Step 2 開頭先決定開不開，影響信任清單）。
  路線：1 compose 加 proxy → 2 app 認真 IP（`forward-headers-strategy: native`＋`X-Request-Id` 信任，P2.5-03／P3-04 的觸發條件）→ 3 開 VM／防火牆／SSH 金鑰 → 4 裝 Docker、送程式 → 5 `.env`、網域、HTTPS → 6 外網驗收。Step 1–2 在本機、不花錢。
  **決策：proxy ＝ Nginx（學習者選，理由：普及；導師原推薦 Caddy）**→ 代價：Step 5 要 certbot＋續約後 reload、`proxy_set_header` 手寫。
  **Step 1 完成（2026-11-07，未 commit）**：`nginx/default.conf`（只有 `proxy_pass http://app:8080`，刻意不加 header）、compose `nginx:1.30-alpine` 綁 `127.0.0.1:80`、`depends_on app service_healthy`；
  app 的 `ports:` 刪掉（導師建議 B：`exec` 仍可直連；留著＝主機經 docker-proxy 來源是閘道 `172.18.0.1`（dev DB 11-06 實測）→ 落在 Tomcat 內部 IP 範圍 → Step 2 後可偽造 XFF）。
  學習者卡過：healthcheck 的 `CMD` 在哪執行（答主機；listen vs publish 沒分清）→ 推論＋追蹤表後懂了。
  **導師失誤（再犯 P4-01）：** 預測 `127.0.0.1:8080` 會 `Connection refused`，這台實際 `curl: (28)` 逾時 → **這台機器連沒人聽的 localhost port 是逾時，檢查點預期要寫「逾時或拒絕」。**
  Step 2 實測：經 nginx 的 redirect 記到 `172.18.0.5`（nginx 容器 IP）→ 限流 key 全世界共用。學習者選 C（只信直接連進來的自己的 proxy＝Tomcat `internalProxies`）。
  **決策：Cloudflare 橘色雲（學習者選；導師推薦灰色雲，理由一層 proxy 就學得到信任模型；學習者未給理由）。** 鏈＝user → Cloudflare → nginx → app。
  後續要做：nginx `realip`（`set_real_ip_from` Cloudflare 範圍＋`real_ip_header CF-Connecting-IP`）、app 只信 nginx；防火牆 80/443 只收 Cloudflare IP；SSL/TLS 模式必須 Full (strict)（Flexible＝Cloudflare→VM 明文）；
  origin 憑證三選一（certbot HTTP-01／certbot DNS-01 `certbot-dns-cloudflare`／Cloudflare Origin CA）待 Step 5 決定。**Step 3／5 要提 Cloudflare Tunnel（`cloudflared`，不開任何入站 port）當替代方案**——它會拿掉 certbot 與防火牆白名單的學習量，讓學習者自己權衡。
  決策：Cloudflare 範圍清單放 **nginx**（B；學習者先答「都可以」，用「Cloudflare 新增範圍那天」的流程 X／Y 情境後答對）——Tomcat 的 `internal-proxies` 是 regex（Boot 3.5.11 `ServerProperties.Remoteip:1069`，含 `172.16/12`、`100.64/10`），yaml 在 image 裡。
  **2a 完成（2026-11-07，未 commit）**：`server.forward-headers-strategy: native`（學習者自己寫註解）＋`ForwardedHeadersIntegrationTest`（RANDOM_PORT、XFF `203.0.113.7`、`queryForList`＋`containsExactly` 在 `untilAsserted` 裡）；紅燈實驗做過；全套 165 綠＋spotless。
  草稿錯誤：`untilAsserted` 裡沒斷言（只 `queryForObject`）、表名 `click_event`、沒斷言 302。**又一次**紅燈實驗後 yaml 沒改回（磁碟上仍是 `#`）→ 檢查點要求 `git diff`。
  ⚠️ **Step 5 要提：** nginx 送 `X-Forwarded-Proto: https` → valve 讓 `request.isSecure()` 為 true → Spring Security 預設 HSTS（`max-age=31536000 ; includeSubDomains`，只在 secure 請求寫）開始出現 → 學習者 Cloudflare 網域的其他子網域若只有 HTTP 會被瀏覽器強制 HTTPS（先查證 Security 6.5.8 預設值）。
  **2b／2c 完成（2026-11-07，未 commit）**：nginx `proxy_set_header X-Forwarded-For $remote_addr`（**覆蓋**，學習者選；附加在本機可偽造——實測 `1.2.3.4` 被採用，覆蓋後 `172.18.0.1`）；
  `nginx/cloudflare-realip.conf`（22 行 `set_real_ip_from`＋`real_ip_header CF-Connecting-IP`，掛在 `/etc/nginx/`、不放 `conf.d/`）＋`default.conf` 的 `server` 內 `include`。
  **正向檢查（暫時信任 `172.16.0.0/12`）抓到學習者漏寫 `real_ip_header`**——預設是 `X-Real-IP`，`nginx -t` 照過、偽造檢查照「過」→ 上 VM 會靜默失效。這個「暫時改 → 驗 → 改回 → `grep -c`」模式值得沿用。
  指令地雷：zsh 貼上時在網址後的 `;` 前自動加 `\`（P4-02 同症狀）→ 指令裡網址後不要緊接 `;`（改多行 `for`）。新檔未追蹤時 `git diff` 看不到 → 用 `grep -c`。學習者會跳過「重跑檢查 2」這類收尾步驟（導師代跑：`172.18.0.1` ✓）。
  🔴 **單檔 bind mount 地雷（導師踩到，2026-11-07）：** 這台是 **Docker Desktop（WSL 整合）**，單檔掛載經 `/run/desktop/mnt/host/wsl/docker-desktop-bind-mounts/...` 代理；
  檔案被「寫新檔再改名」（導師 Edit 工具）取代後，`docker compose restart nginx` 直接失敗（`error mounting ... no such file or directory`，容器停住、站掛掉）→ `docker compose up -d --force-recreate nginx` 修復。
  學習者用 IntelliJ 改同一檔案時 `restart` 沒出事。→ **之後改 nginx 設定的檢查點一律用 `up -d --force-recreate nginx`**（不用 `restart`／`reload`）。
  學習者要求導師替兩個 nginx 檔加註解（只此一次）；問「清單是不是每次自動產生」→ 不是：產生一次、commit，Cloudflare 改範圍時重跑（指令寫在檔頭）。
  **2d 決策：requestId 選 C（app 產生、nginx `log_format with_ids` 記 `$upstream_http_x_request_id`＋`$http_cf_ray`）；學習者對 B 有興趣 → 登記 B-12。** 實測 `rid=` 與回應 header 同一個 UUID。
  **Step 1–2 commit（2026-11-07，學習者授權導師改 `RateLimitFilter` 的 TODO 註解並代為 commit）：** `e1c2fb0` feat(deploy)＋一個 docs commit（README 兩份、CLAUDE.md、analysis.md B-12、本檔）。
  下一步 → **Step 3**（選雲端業者、機器大小、開 VM、防火牆、SSH 金鑰）：要提 Cloudflare Tunnel 當替代、防火牆 80/443 只收 Cloudflare（第二份清單，和 `cloudflare-realip.conf` 一起改）、記憶體（app 1g＋PG＋Redis vs 1 GB 免費機型）。
  **Step 3 決策（2026-11-07）：** 3a＝**P（開 port、防火牆只收 Cloudflare）**，導師推薦；T（Tunnel）的觸發＝零入站或機器沒有公開 IP。學習者問「能不能全放 Cloudflare」→ 登記 **B-13**（Containers GA 2026-04、DB/Redis 只能用合作夥伴）。
  3b＝**AWS `t4g.small`（ARM、2 GB）台北 `ap-east-2`**（導師推薦；B＝GCP e2-small x86 最單純）。3c 實測（幾乎無流量）：app 383 MB／PG 61／nginx 17／Redis 7 ≈ 470 MB＋OS／Docker ≈ 300 MB → 1 GB 太緊、2 GB 原設定可跑。
  學習者有 **Raspberry Pi 4B 4 GB**（ARM、家用網路 → 走 T；當 P4-06 後的延伸）。市佔（Synergy 2026 Q3）AWS 26／Azure 19／Google 16。
  ⚠️ Step 4 要處理：**arm64 image**（筆電是 x86）→ VM 上 build、或 buildx 跨平台＋registry。台北區域要 opt-in。AWS Organizations 會把 Free plan 升成 Paid（不可逆）→ 日常帳號用 IAM user＋MFA。
  **導師失誤（3d-1）：** 照舊版主控台教「IAM user＋console 密碼」——2026 的 IAM「new experience」**不能建立有主控台登入的 IAM user**（AWS IAM docs `id_users.html`、`id_users_create.html`）；
  學習者截圖：Security credentials 分頁沒有 Console sign-in／MFA 段落、左側只有 Roles／Policies／IAM users／Root access management。人用帳號 AWS 推 Identity Center，
  但 organization instance 需要 AWS Organizations → **Free plan 自動升 Paid，且 Free Tier 額度立即失效**（AWS Billing `free-tier-plans.html`）。→ **雲端主控台的步驟先查證現況再教，不憑記憶。**
  **學習者的帳號是「AWS (new)」新版體驗（2026-09 推出；AWS Account Management `sign-in-new.html`、`project-regions.html`、`activate-advanced-features.html`）：**
  帳號＝project（`Assembly Required`）、**沒有 root user**（Builder ID＝Google/GitHub/Apple/Amazon 登入擁有 project）、IAM user 只能程式存取；
  **Region 依聯絡地址國家自動指定且不可改（只有 us-east-2／eu-north-1／ap-southeast-2；台灣 → 雪梨 `ap-southeast-2`）**、不能用 opt-in 區域（台北）；EC2／EBS／VPC 在 Free Tier 清單內。
  要台北 → 先升 Paid 再「activate advanced features」：**不可逆**、花費上限被移除、額度是否保留文件沒寫。AWS 自己的 assistant 也這樣回答（學習者轉貼）。
  Paid plan 在新版可設每月花費上限（$20 起，到上限暫停 project）。→ 3b 的「台北價格」作廢，改查雪梨。MFA 要開在 Builder ID（AWS Settings）。
  **Step 3 完成（2026-11-07）：** VM `i-0d491974fed9c3c9f`（`url-shortener`）、雪梨、`t4g.small`、Ubuntu 24.04.5（`aarch64`、1.8 Gi、19G）、20 GiB gp3、Credit Standard、IMDSv2 required、無 IAM role；
  公開 IP `52.64.177.204` 為**自動指派**（stop/start 會換；reboot 不會）→ Step 5 決定 Elastic IP。SSH 金鑰：WSL `~/.ssh/url-shortener-aws`（學習者曾用 Bitwarden 產生、後來改回本機檔案，「當作沒有 Bitwarden」）。
  Security group：22 ← `1.173.174.104/32`；443 ← prefix list `pl-051a9337dff8b52a4`（`cloudflare-ipv4`，15 筆、max 20，CloudShell `create-managed-prefix-list` 建）。80 未開（看 Step 5 憑證方式）。
  學習者答對「防火牆限 Cloudflare 的主要理由＝不讓人繞過 Cloudflare（DDoS 等）」——realip 管正確性、防火牆管入口，縱深防禦。
  ⚠️ 導師曾未經詢問掃學習者的家目錄（`/mnt/c/Users/*/.ssh`）→ 被拒絕。**專案以外的檔案先問再看。**
  **Step 4 決策：image 由 GitHub Actions 在 ARM runner build、推 GHCR，VM pull。** repo `San-Zero/url-shortener` 是 **PRIVATE** → arm runner 吃每月免費分鐘數；GHCR package 預設 private → VM 要 classic PAT（`read:packages`，GitHub 文件：GHCR 只支援 classic）。
  現有 `.github/workflows/ci.yml`（push main／PR、`./gradlew check`）。
  **Step 4 完成（2026-11-07）：** VM 裝 Docker（官方 apt repo，deb822 `docker.sources`；學習者用 vim 貼上導致 `$(...)` 沒展開 → 改成字面值 `noble`／`arm64`）、Compose v5.7.0、`ubuntu` 加 docker 群組。
  `ci.yml` 加 `image` job（`needs: test`、只在 push main、`ubuntu-24.04-arm`、login@v4／setup-buildx@v4／metadata@v6／build-push@v7、tag `type=sha`＋`latest`、`cache type=gha`）→ PR #10（dev→main，含 P4-04～P4-06）學習者 merge → `sha-3bb7b93`。
  VM 用 classic PAT（`read:packages`，學習者選半年到期，2027-05 左右）`docker login ghcr.io`。`docker-compose.prod.yaml`（override：`build: !reset null`、`image: …:${IMAGE_TAG:?}`、postgres／redis `ports: !reset []`；導師在 scratch 實測 `!reset` 與 `.env` 的 `COMPOSE_FILE`）。
  VM `~/url-shortener/`（scp 四個檔案）＋VM 上新產生的 `.env`（`umask 077`、`COMPOSE_FILE`、`IMAGE_TAG=sha-3bb7b93`、新的 DB 密碼與 JWT_SECRET）。冒煙測試：使用者 id 1（`smoke@example.com`）、短碼 `b`／alias `hello` → 302；記憶體四容器 ≈ 390 MB、available 969 Mi。
  **Step 5：** Elastic IP **`15.134.22.31`**（舊 `52.64.177.204` 作廢）。網址 **`url.sanzero.me`**（學習者網域 `sanzero.me`，選子網域：HSTS `includeSubDomains` 只影響 `*.url.sanzero.me`；導師暫定 `s.` 後學習者改 `url.`）。
  **origin 憑證＝Cloudflare Origin CA（學習者選 A）**；Let's Encrypt HTTP-01／DNS-01 登記 **B-14**（觸發：origin 要被瀏覽器直接信任）。
  **Step 5–6 完成（2026-11-07）：** Origin CA（ECC、只含 `url.sanzero.me`、到 2041）放 VM `nginx/certs/`（700／600，`.gitignore`）；nginx 插槽 `include /etc/nginx/server.d/*.conf` ＋ `nginx/tls.conf`（prod override 掛載、publish 443）；
  Cloudflare：A `url` → `15.134.22.31` proxied、zone 改 Full (strict)（13 筆都是 DNS only 的 MX／TXT email 紀錄，不受影響）、Always Use HTTPS。**上線 https://url.sanzero.me。**
  **意外發現（導師預測錯）：** nginx 沒寫 `X-Forwarded-Proto`，HSTS 卻已出現——Cloudflare 的 XFP 被 nginx 預設轉傳、valve 相信 → 加 `proxy_set_header X-Forwarded-Proto $scheme`（本機偽造測試：改前有 HSTS、改後沒有）。學習者答對 B。
  外網驗收全過：點擊 IP＝`1.173.174.104`、限流 401×5→429 且 VM 同時 200、偽造 `CF-Connecting-IP` → **Cloudflare 邊緣 403 `error code: 1000`**、偽造 XFF 被覆蓋、只有 22 對外（限 admin IP）、重開機 1 分鐘恢復。`cf_ray` 結尾 `SJC`（台灣→聖荷西 PoP→雪梨）。
  log 輪替（`x-logging` 錨點、json-file 10m×3）已部署。commits：`1101c2a`（ci image）、`84c74a3`（prod override）、`510b21e`（HTTPS＋XFP）、`d6d2d66`（log）。
  文件（導師寫，學習者授權）：`docs/deploy.md`（mermaid 拓樸、部署／退版／同步設定檔／Cloudflare 兩份清單／到期日／known gaps）、README 兩份（線上網址、Deployment 段 mermaid、設計決策多一列、限制多「維運」）、CLAUDE.md「Deployment (P4-06)」、
  analysis.md **B-15**（自動部署）／**B-16**（備份＋監控）／**B-17**（smoke 帳號密碼在對話紀錄、公開註冊會讓網域被黑名單）、筆記 §12–§25。**checkbox 由學習者自行勾；之後建議 phase review（Phase 4 全部完成）。**
  學習者要求 `docs/deploy.zh-TW.md`（導師翻譯；兩檔頂端互連，標題 13／表格列 18／程式碼區塊 16 對齊；README.zh-TW 的連結改指中文版、錨點 `#目前的缺口`）→ **之後改 deploy 任一份都要同步另一份**（同 README）。
  zsh 貼上 `\;` 第三次 → 建議 oh-my-zsh `DISABLE_MAGIC_FUNCTIONS="true"`（學習者自行決定）。導師多次「通過的理由可能是錯的」提醒有效（realip 正向檢查、HSTS 改前改後）。
  本機只能測「偽造被忽略」（本機來源 `172.18.0.1` 不在 Cloudflare 範圍），信任 Cloudflare 的正向路徑要到 Step 6 在 VM 上驗。
  待教地雷：Nginx 啟動時解析 `proxy_pass` 主機名一次 → app 容器重建換 IP 後 502（候選解：compose `depends_on.restart: true`，需實測）；`/readyz`、`/livez` 經 8080 對外可見；README Quick start 的 `localhost:8080` 要改（兩份 README 同步）。
- **B-17 已完成**（2026-11-07 – 11-08，跳過暖身；學習者已自行勾 checkbox；筆記 `B-17-production-hygiene-and-registration-toggle.md`；下一步建議 Phase 4 phase review → B-16）：
  **Step 1（VM 上手動，不改程式）：** 盤點（只有 smoke、`b`/`hello`，nginx log 除了學習者和 VM 自己沒有陌生 IP）→ 學習者註冊真帳號 id 2（`read -rs PW`，密碼不進歷史檔／對話）→
  交易內 `UPDATE urls SET user_id = 2 WHERE custom_alias = 'hello' AND user_id = 1`（id 寫死不用子查詢：email 打錯 → `NULL` → 孤兒列）→ 確認 0 列後 `DELETE` smoke（`ON DELETE SET NULL`）→ 外網 302＋stats 200。
  改擁有者不用清快取（`CachedUrl` 只有 id、originalUrl；通則：改到快取裡的欄位才要清，`original_url`／`is_active` 要清兩個 key）。
  **Step 2–3：** 見架構決策「註冊開關」。學習者兩次提「匿名建立、登入才能指定 alias」→ 用「釣魚不需要 alias」＋「風險＝機率×損失，匿名功能的前提就是陌生人會來」拉回 → B-19。
  學習者質疑「被發現機率低，需要現在想嗎」→ 合理，用 nginx log 實證；結論：repo 轉 public 前關掉。
  部署：PR #12（導師應學習者要求開 PR；學習者 merge）→ `sha-413557d`；VM `printenv` false、`/hello` 302、註冊 403 `registration-closed`。
  **學習者這堂：** 理由欄跳過 3 次（預設值、403 type、選 A 的「為什麼不是 B」）→ 導師直接補推論；要求導師加註解（3 處，只此一次）；要求導師開 PR；
  `.env.example` 提前改且值寫成 `false`（照總表應為 `true`，3e-4 改正）；IntelliJ 新檔 `AM` 又出現（3e-5 重新 add）。
  文件（學習者選 A：導師寫、學習者確認）：README 兩份（GET 指令、暫時關閉註冊、403 type）、deploy 兩份（驗收、註冊開關說明、**下架一條連結**——本機演練：只 UPDATE 仍 302、DEL 兩個 key 後 410）、
  CLAUDE.md、analysis.md（B-07 提醒、**B-18** HEAD、**B-19** 匿名建立）。本機 dev DB 副作用：`b17-local@example.com`（密碼 `password123`）、URL `cr`／`b17-takedown`（已停用）。
- **B-16 進行中**（2026-11-08 開課，跳過暖身；步驟：1 備份什麼＋RPO → 2 方式與存放位置 → 3 還原演練 → 4 外部 uptime 檢查 → 5 磁碟／備份告警 → 6 deploy 兩份＋筆記）。
  **Step 1 決策（學習者拍板）：** 只備份 PostgreSQL（Redis 快取＝衍生資料；`.env`、origin 憑證是可重新產生的密鑰，備份＝多一份外洩點；學習者初答 ABEF）。
  **以「註冊開放」設計**（學習者：「這是基本功能」；導師原本建議照現況定 RPO＋寫升級觸發）。RPO＝**1 小時**，做法＝**完整備份＋WAL 封存（`archive_timeout` 3600）＝ PITR**，
  理由「想學時間點還原」（不選每小時 dump：只能回到備份點）。已教的 B 代價：多零件（官方 image 沒上傳工具、改 `archive_mode` 要重啟）、
  封存失敗 → `pg_wal` 堆積 → 磁碟滿 → PostgreSQL PANIC（5 分鐘 timeout 每天最多 4.6 GB、1 小時 384 MB）、低流量不切檔所以必須設 `archive_timeout`、還原較複雜。
  已提：每次部署前手動備份（補錯誤 migration）。
  **Step 2 決策：** 存放＝**Cloudflare R2**（故障範圍：同帳號 S3 躲不過 Free plan 到期／帳號被盜；學習者初答漏 C）＋**bucket lock**（VM 上的 token 把故障範圍接回去；
  學習者初答「多出來的傷害＝讀走」→ 正解刪除，Code Spaces 2014 案例）。retention ≥ lock（學習者答對、沒寫理由）。工具＝**pgBackRest**（導師推薦，學習者採納；
  `postgres:16` image 的 PGDG 來源實測可裝 2.60.0）。**未查證：** pgBackRest 和 R2 lock 是否相容——它每次改寫 `backup.info`／`archive.info`（＋`.copy`），
  只能鎖寫一次的 prefix（WAL `archive/<stanza>/16-1/`、備份目錄），要在測試 bucket 實驗；R2 是否需要綁付款方式也待查。
  pgBackRest 必須裝進 PostgreSQL 容器（`archive_command` 由 PostgreSQL 在自己容器裡執行；學習者初答「另開容器，掛了不影響 postgres」——兩個前提都錯，綁在一起的是回傳值）。
  自訂 image：**CI 建 arm64 → GHCR**（學習者：「只需要建一次」→ 引導出 tag 會移動）。實測同一個 `postgres:16`：筆電 16.9／Debian 12（2025-06 抓的）、
  VM **16.15／Debian 13 trixie**。**最終：`FROM postgres:16.15-trixie`（不加 digest）、`pgbackrest` 不寫死版本**——學習者 2-1 build 通過後推翻原本的 C：
  「不需要常常重新 build postgres 的 image」（導師曾推薦 C＋apt 版本寫死；接受：trixie＋16.15 已固定作業系統大版本與小版本，collation 風險在 Debian 大版本）。
  以下為原本 C 的討論紀錄：`FROM` 選 **`postgres:16.15-trixie@sha256:<index digest>`**（學習者選 C；理由導師補）＋ Dependabot 開 PR（同 tag 只換 digest 時會不會開 PR，
  各方說法不一，要實際看到 PR 才算驗證）→ CI 只在 Dockerfile 改時重建（path filter）。B＋排程重建會讓 `sha-<commit>` 不再對應固定內容（學習者答對）。
  已查證：`postgres:16.15-trixie` index digest `sha256:f9a7b9eb…`（2026-11-05 建）；**陷阱：各平台 manifest 有自己的 digest（amd64 `43f9275d…`），抄錯會鎖死單一架構**；
  trixie-pgdg arm64 有 `pgbackrest 2.60.0-1.pgdg13+1`（也留著 2.59.3）。**Step 3 還原演練要用同架構（arm64）同 image**：實體備份跨架構／跨 glibc（collation）不保證可用，筆電是 amd64。
  **插曲（2026-11-08）：`nginx/` → `docker/nginx/`**（學習者選 C「把 nginx 也搬進去」，導師推薦 A＝`postgres/` 與 `nginx/` 並列；自訂 PostgreSQL image 因此放 `docker/postgres/`）。
  commit `55bfb8c`（導師寫文件、學習者確認並 commit）；VM 已切換（`docker inspect` 4 個掛載都是 `docker/nginx/`、外網 302）。**VM 上的檔案來自 dev，尚未進 main。**
  課中地雷：① `git mv nginx docker/nginx` 時 `docker/nginx/` 已存在 → 搬進去變 `docker/nginx/nginx/`（`mv` 語意）；
  ② `.gitignore` 的 `nginx/certs/` 中間有斜線＝從根目錄錨定 → 搬家後擋不到 `docker/nginx/certs/`（`git check-ignore` 實測 exit 1）→ 已改；
  ③ compose 短語法 bind mount 的來源不存在時會**自動建立空資料夾** → VM 上必須先 `mv` 再送新 compose；
  ④ **學習者把 VM 步驟跑在筆電上**（提示字元 `let02-desktop`），外網 302 照樣通過（舊容器掛著被搬走的同一個檔案）→「通過的理由是錯的」；
  VM 步驟的檢查點要能證明「在 VM 上、真的重建了」：`docker inspect … {{.Mounts}}` 列出來源路徑。
  **2-2 已查證：** pgBackRest 拒絕 root（`-u postgres`）；密鑰類選項不准放命令列（`[031] … could expose secrets in the process list`）→ 環境變數；
  預設 host style 會把 bucket 拼進主機名稱（`b.e.invalid`）→ R2 用 `URI_STYLE=path`。**地雷 ⑤：官方 `postgres` image 沒有 `ca-certificates`**
  （`/etc/ssl/certs` 只有 snakeoil；pgbackrest 的 Depends／Recommends 也沒有它）→ `repo-ls` 報 `[095] unable to get local issuer certificate`；
  Dockerfile 加 `ca-certificates` 後 TLS 通過（假 token 實測換成認證錯誤 exit 39）。**2-2 通過**（學習者 `repo-ls` exit 0；只證明「能列」，寫入權限到 stanza-create 才驗）。
  **2-3 實測（本機 posix repo）：** 未加密建好的 stanza 之後再開 `aes-256-cbc` → `CryptoError: cipher header invalid`，加密與否只能在建 repo 時決定；
  **加密決策：B（client-side `aes-256-cbc`，passphrase 存密碼管理器）**——學習者先問「真的有需要到 B？」，導師答「不是必要」＋情境表
  （VM 被入侵時 B 無效，passphrase 也在 VM；B 擋的是 token 單獨外洩／Cloudflare 帳號被盜／Cloudflare 端）→ 學習者選 B。測試與正式 bucket 各用一個 passphrase。
  **2-3 實驗設計：** 拋棄式容器 `pgbr-lab`（`--rm`、不開 port、`-c archive_mode=on -c 'archive_command=pgbackrest archive-push %p'`），compose 留到 2-6；
  導師以本機 posix＋加密 repo 預跑整套流程全數 exit 0（`backup` 會 WARN 沒設 `repo1-retention-full` → 2-5）。console 預設 log level＝warn，成功時沒有輸出。
  **地雷 ⑥（2-3 實際發生）：學習者在 `backup` 沉默時按 Ctrl+C**——`docker exec`（沒 `-t`）不把 Ctrl+C 轉給容器內程序，backup 照跑
  （導師看到 `pgbackrest backup` 程序仍在、info 61%→72%），而終端機印出 `exit=0`（是 docker client 的，不是 pgBackRest 的）。
  慢的原因：空叢集 975 個檔、`repo1-bundle` 預設 n、`process-max` 預設 1 → 一檔一次 PUT 依序上傳約 2–3 分鐘（本機 posix 3 秒）、每次完整備份約千次 Class A → 2-5 參數。
  **可教素材：** 容器 log 有 `archiving write-ahead log file "…01" failed too many times, will try again later`（stanza-create 之前 archive-push 失敗、PostgreSQL 重試，之後補上）。
  **2-3 通過**（full backup `20261108-130657F`，2.9 MB 花 8 分 27 秒）。「正式 token 設 TTL 到期會怎樣」：學習者初答只到「寫不進 R2」，
  提示後答出 pg_wal 堆積 → 磁碟滿 → PostgreSQL 掛。`pg_stat_archiver`（failed_count／last_failed_wal）在 lab 看得到 3 次失敗 → Step 5 監控素材。
  **決策：設 `archive-push-queue-max`**（學習者選 B：「不能讓服務中斷」；數值在 2-5 定。超過上限就回報成功並丟掉 WAL，PITR 斷點、要新完整備份；
  官方 help：「Better to lose the backup than have PostgreSQL go down」）。導師補：B 保住的是服務不是備份——token 失效時完整備份也會因 archive-check 等不到 WAL 而失敗。
  **2-4 素材：** repo 版面（R2 上前面多 `repo/`）：`archive/main/16-1/<WAL>.gz`、`archive/main/archive.info(.copy)`、`backup/main/<label>/backup.manifest(.copy)＋pg_data/`、
  `backup/main/backup.history/2026/<label>.manifest.gz`、`backup/main/backup.info(.copy)`。label 以數字開頭 → prefix `repo/backup/main/2` 只罩備份集，不罩 `backup.info`。
  **導師實測（本機 posix，trace log 數寫入次數；一次 full backup＋expire）：** `archive.info(.copy)` 各 1 次（內容沒變也重寫）、`backup.info(.copy)` 各 2 次、
  **`<label>/backup.manifest.copy` 同一次備份內寫 3 次**、`backup.manifest`／`backup.history/…manifest.gz`／WAL 各 1 次；expire 刪舊備份集與舊 WAL。
  學習者答「`archive.info(.copy)` 會被改寫」→ 對，漏 `backup.info` 與 `manifest.copy`。
  **R2 官方（bucket-locks 頁，2026-10-28 版）：** 擋刪除＋**覆寫**（409 `ObjectLockedByBucketPolicy`；DeleteObjects 回 200、錯誤寫在 body 每個 key）；
  **既有物件也受保護**；只能用 prefix、沒有萬用字元；重疊取最長；可設 Indefinite；規則可被有「編輯 bucket 設定」權限的 token 刪除；上限 1,000 條；鎖規則存在時 bucket 不能清空。
  學習者對「鎖 `repo/backup/main/2` 明天備份會怎樣」先答「不知道」→ 導師拆成三步時間軸 → 答出「覆寫被擋 409，備份失敗」。
  計時起點（上傳時間 vs 規則建立）官方沒寫。**R2 實驗證實（2026-11-08 13:52–14:00 UTC）：** 測試 bucket 規則 `test-backup-sets`（prefix `repo/backup/main/2`、1 天）→
  975 檔上傳完後 `PUT …/20261108-135250F/backup.manifest.copy` → `409 ObjectLockedByBucketPolicy` → `backup` exit 39。**同一個 bucket 用 prefix 鎖不住 pgBackRest 的備份集**，
  失敗的備份集（975 個物件）留在 R2 被鎖 1 天。dashboard 的鎖規則對話框**預設 Indefinite＋空 scope＝整個 bucket 永久鎖**（導師提醒學習者改）。
  pgBackRest 的 log 會自動把密鑰遮成 `<redacted>`。
  **lock 重新設計（學習者一路推出來）：** 學習者兩度說「看不懂結論」「repo 和 vault 從哪來」→ 導師改用目錄樹＋帳本比喻（完整備份＝影本、WAL＝修改紀錄）。
  結論：**`repo/` 不鎖（pgBackRest 工作區）＋ vault 每天把 repo 複製到新的 `<日期>/` 前綴（append-only，lock 不擋新建）並上鎖**；複製可在 VM 上跑（lock 不看 token）。
  弱點 1：刪規則需要 bucket 設定權限 → VM token 只給 Object 權限、Cloudflare 帳號開 2FA。弱點 2（學習者答出）：停掉複製、等鎖到期 → 防線＝N 天內發現 →
  **dead man's switch 告警必須在 VM 外**（Step 5）。學習者先答 N＝3 天或一週 → 導師以「週末＋沒看信、一趟出國」反駁 → **lock N＝14 天**（學習者選）。
  實測：近乎空的 WAL 16 MB 壓縮後約 16 KB → vault 儲存成本幾乎 0（Step 1 的 5.4 GB 是 VM 上未壓縮的 pg_wal）。
  **vault 位置：B 另開 bucket**（學習者選；整桶上鎖不用填 prefix）。測試：`url-shortener-vault-test`、規則 `vault-all`（scope 空、1 天）；`test-backup-sets` 已刪。
  vault token＝Object R&W 只限 vault bucket；讀 repo 沿用 pgBackRest token（rclone 兩個 remote → 不走 server-side copy，資料經過機器）。
  工具 **rclone `rclone/rclone:1.75.2`**（2026-10-09；1.76.0 才兩天），env 設定 `RCLONE_CONFIG_<REMOTE>_*`、`NO_CHECK_BUCKET=true`、endpoint 要 `https://`（pgBackRest 不要）。
  快照目錄用 `date -u +%Y%m%dT%H%M%SZ`（只到日期 → 一天兩次會覆寫 → 409）。**2-4 驗證全通過：** `copy` 1949 物件／7.8 MiB 約 6.5 分、兩邊 `size` 相同；
  vault token `deletefile backup.info` → 409 ×3、exit 1；`pgbackrest verify --verbose` 讀 vault 快照 → status ok、7 WAL、`130657F` 966 檔 valid，
  `135250F`（lock 實驗失敗的那次）`in-progress`＋WARN「not in backup.info」，**exit 仍 0**。docker 多個 `--env-file` 後者覆蓋前者、`-e` 蓋全部（實測）。
  學習者沒回答「哪個備份集被標註、為什麼」→ 導師直接解說。正式還原要用唯讀 token（存密碼管理器，不放 VM）。
  **2-5 參數：** `repo1-retention-full=7`（每天完整備份；學習者「比 lock 短就可以了吧？先學會備份、展示用」→ 導師糾正：repo 不上鎖後 retention 與 lock 無關；
  補充專業做法：發現時間／法規與隱私／GFS／`repo1-retention-archive`）。VM 實測（2026-11-08）：磁碟 19 GB 剩 15 GB、DB 7.9 MB、pg_wal 17 MB。
  **`archive-push-queue-max=4GiB`**（約 10 天閒置 WAL；學習者原想 384 MB×14＝5.376 GB 對齊 lock → 兩個期限保護的東西不同，不必對齊）。`4GB`／`4GiB` 都能解析，用 GiB 免歧義。
  **`repo1-bundle=y`＋`process-max=2`**（t4g.small 2 vCPU）：第一次帶參數時 pgBackRest **續做** lock 實驗留下的 `135250F`（WARN resumable … invalid files will be removed，
  沿用舊 label），花 247 秒（多半在刪 975 個未打包檔；若 lock 還在，之後每次備份都會失敗）；新備份集 4 個物件（2 bundle＋2 manifest）vs 舊的 979。
  第二次乾淨的完整備份 **17.6 秒**（原 8 分 27 秒）。
  **lifecycle：vault 15 天；repo bucket 不設**（學習者答「repo 不留 vault 就不能備份」→ 導師導向「一個地方只能有一個負責刪除的人」：
  expire 只在備份成功後跑、會更新 backup.info；lifecycle 照天數盲刪 → 備份停 10 天時連最新完整備份與 `archive.info` 都被刪，backup.info 還記著）。
  **排程：每天台灣 04:00＝UTC 20:00**（VM 時鐘 UTC），備份後接著複製到 vault。**2-5 結束。**
  **2-6 現況：** repo PRIVATE、GHCR package 預設 private，VM 已用 classic PAT（`read:packages`）登入 → 新 package 也拉得到。沒有 `.github/dependabot.yml`。
  **2-6 CI：** 學習者答「workflow 層級 `paths` 只會多建 postgres image」→ 相反：整個 ci.yml 都不跑（main 沒測試、沒 app image；PR 照跑所以更難發現）→ 獨立
  `.github/workflows/postgres-image.yml`（paths＝`docker/postgres/**`＋workflow 自己、`workflow_dispatch`、拿掉 cache 免得手動重建沿用舊 apt 層）。
  學習者第一版**漏了 paths**（actionlint `rhysd/actionlint:1.7.12` 照樣 exit 0 → 語法檢查抓不到意圖）、不懂為何列 workflow 自己 → 導師解說。
  **Dependabot：** `ignore` postgres `version-update:semver-major`（大版本資料目錄不相容）。學習者第一版把它寫成 key → `check-jsonschema==0.33.0 --builtin-schema vendor.dependabot` 抓到。
  **PR #13 合併**（commits `bb4199b` image＋workflow、`2f26fdd` dependabot，連同 55bfb8c、B-17 文件；`--fill` 讓標題變成 `dev` → 導師建議 `gh pr edit`）。
  `Postgres image` 產出 **`ghcr.io/san-zero/url-shortener-postgres:sha-6432984`**（tag 是 merge commit 的 sha），VM 上 pull＋驗證：aarch64、pgBackRest 2.60.0、
  PG 16.15、ca-certificates installed；base 層都 Already exists（VM 的 `postgres:16` 就是 16.15-trixie）。學習者一度以為 PR 上的 CI 跑完就該有 Postgres image（只在 push main）。
  **compose：** 封存設定只放 `docker-compose.prod.yaml`（學習者答「筆電沒辦法備份」→ 導師補完連鎖：重試、log 洗版、pg_wal 吃磁碟、筆電沒有 queue-max）。
  base compose 改 `build: ./docker/postgres`＋`image: url-shortener-postgres:dev`（未 commit）。**地雷 ⑧（實際發生）：筆電 volume 是 `postgres:16`＝16.9／glibc 2.36 建的 →
  換 trixie（2.41）出現 `collation version mismatch`**；學習者猜「資料版本不一樣」→ 導師解說 collation／索引順序／UNIQUE 失效；
  三個 DB 都 `REINDEX DATABASE`＋`ALTER DATABASE … REFRESH COLLATION VERSION`（導師先在拋棄式 volume 演練）。VM 實測 `datcollversion` 全是 2.41 → 無此問題。
  **prod compose（未 commit）：** `docker-compose.prod.yaml` postgres 加 `build: !reset null`、`image: …-postgres:${POSTGRES_IMAGE_TAG:?}`、`command` 列表、17 個 `PGBACKREST_*`
  （.env 名稱：`R2_ENDPOINT`、`BACKUP_R2_ACCESS_KEY_ID`、`BACKUP_R2_SECRET_ACCESS_KEY`、`BACKUP_CIPHER_PASS`；學習者要求「更有辨識度」→ 導師建議 `用途_服務_欄位` 前綴）。
  **地雷 ⑨：** 學習者第一版把 `archive_command=pgbackrest` 和 `archive-push %p` 拆成兩組 `-c` → 實測 `FATAL: -c archive-push %p requires a value`；
  且**單獨的 `pgbackrest` exit 0** → 若能啟動會「假封存」。學習者問 `CIPHER_PASS` 是什麼（沒連到 2-3 的 passphrase）。`APP_IMAGE_TAG` 改名先記著不做。
  **正式 R2：** `url-shortener-backup`（無 lock／lifecycle）、`url-shortener-vault`（lock 14 天、lifecycle 15 天）、兩把 token 無 TTL、prod passphrase、2FA（學習者回報「都完成了」）。
  **VM 切換（2026-11-08 17:15–17:22 UTC）：** 保險 dump `~/pre-b16-20261108T171533Z.dump`（11.7 KB、4 張表；`exec -T`）→ `.env` 先改再 scp（compose 展開整個檔案）→
  `config` 17 個 → `compose run --rm --no-deps -u postgres postgres pgbackrest repo-ls` exit 0 → `up -d --wait postgres` → archive_mode on／1h →
  stanza-create／check／backup 全 0，**第一份正式備份 `20261108-172155F`（29.8 MB→3.9 MB、14.4 秒）**，外部 readyz UP、302。
  compose 變更 commit `fb83e71`（學習者）。保險 dump 改為「Step 3 還原演練成功後再刪」（沒還原過的備份不算數）。
  **排程：B systemd timer**（學習者選，沒說理由；cron 錯過不補、輸出寄本機郵件會消失、可能重疊）。設計：rclone 做成 prod compose 的 `vault-copy` 服務
  （`profiles: ["backup"]`、endpoint `https://${R2_ENDPOINT}` 共用一個來源）→ 導師實測：profile 服務不在 `config --services`、`up` 不會啟動，但 `run` 可以直接執行。
  **vault-copy 服務**：12 個 `RCLONE_CONFIG_*` 由導師代寫（學習者兩度要求：「environment 需要更清楚」→ 表格；「這 12 個變數你幫我加上」）。
  VM 實測：`config --services` 不含 vault-copy；**地雷 ⑩：** 學習者貼上時 `copy` 指令被斷成兩行（沒有 `\`）→ rclone 只收到 1 個參數印 usage、
  第二行被 bash 當指令 → `copy exit=127` 是第二行的 → vault size 0；重跑（`\` 續行）→ **第一份正式 vault 快照 `20261108T173528Z`：14 物件／7319696 B，與 repo 相同**（約 7 秒）。
  compose 5.6.0 的 `exec` 在非 TTY 會自動偵測（筆電實測不加 `-T` 也 exit 0），腳本仍明確寫 `-T`。
  **`ops/backup/daily-backup.sh`（學習者寫）：** 第一版 **shebang 與 `set -euo pipefail` 同一行**（實測 `env: 'bash set -euo pipefail': No such file` exit 127；ShellCheck SC2096）、
  把 timer 的 `Persistent=true` 寫進腳本（SC2034）、最後留著 `; echo "copy exit=$?"`（`-e` 失效時腳本永遠 exit 0）→ 修正後 ShellCheck `koalaman/shellcheck:v0.11.0` exit 0。
  內容：cd 到 repo 根、`pg_isready` 等最多 5 分鐘、backup、`vault-copy copy`、`echo "vault snapshot: $snap"`、Step 5 報到註解。
  VM 手動執行 → vault `20261108T175023Z`；**地雷 ⑥ 重演：** 學習者先跑一次又按 Ctrl+C → 容器裡的 backup 照跑完、腳本已死沒複製 → 3 筆備份／2 份副本（導師追數字才問出來）。
  **systemd units 由導師代寫**（學習者要求）：`.service`（oneshot、`User=ubuntu`、`Requires/After=docker.service`、`TimeoutStartSec=1h`）、
  `.timer`（`OnCalendar=*-*-* 20:00:00 UTC`、`Persistent=true`）。筆電 `systemd-analyze verify` 因沒有 docker.service／VM 路徑而失敗（預期），要在 VM 上驗。
  VM：verify exit 0、`enable --now` timer、手動 `systemctl start` service → `status=0/SUCCESS`、27 秒、vault `20261108T175749Z`（service 顯示 `static`＝沒有 [Install]，正常）。
  commit `bab5c92`（compose vault-copy＋ops/backup 4 檔，100755）。**Step 2 完成（2026-11-08）。** 第一次 timer 觸發＝2026-11-08 20:00 UTC，Step 5 前要手動看 `list-timers` LAST＋journal。
  **VM 上的檔案現在比 main 新**（fb83e71、bab5c92 還在 dev）；deploy.md 的 scp 清單要加 `ops/`（Step 6）。
  **Step 3 開始：地點＝A（VM 上拋棄式容器＋獨立 volume；學習者「採用你的建議」）**，B（臨時 arm64 EC2）排成每半年／一年的完整災難演練。
  規則：演練只用密碼管理器的東西（**唯讀 token**，範圍 backup＋vault、不設 TTL）＋passphrase，不讀 VM `.env`。
  **演練設計（導師規劃）：** prod `pg_create_restore_point('b16-drill-1')` → curl `/hello` ×3（點擊 +3）→ `pg_switch_wal()` → 拋棄式容器
  （env 檔放 `/dev/shm`、新 volume、**不帶 archive 設定**，否則提升後會把新 timeline 的 WAL 推進正式 repo）`pgbackrest restore --type=name --target=b16-drill-1 --target-action=promote`
  → 比對 click 數＝還原點前的值；比對 `urls_id_seq`（序列陷阱）。DB／role 名稱都是 `urlshortener`。成功後刪保險 dump。
  **唯讀 restore token 已建（學習者回報完成）。標記（2026-11-08 18:10:47 UTC）：** `/hello` 點擊 **N＝9 → 12**；還原點 `b16-drill-1` 在 `0/A0001B0`；
  `pg_switch_wal` → `…0A` 於 18:11:09 封存、failed_count 0。導師本機 posix 預演整套 restore（新 volume、`--type=name --target-action=promote`）：
  count 9、`selected new timeline ID: 2`、`postgresql.auto.conf` 被寫入 `restore_command = 'pgbackrest archive-get %f "%p"'`（靠容器 env）、沒帶 archive 設定。
  （導師預演踩到：zsh 不會 word-split 未加引號的 `$E`、`sh -c '…$$…'` 的 `$$` 變 PID → 改寫 bash 腳本。）
  **VM 演練（2026-11-08 18:20–18:30 UTC）：** `/dev/shm/b16-drill.env`（只用密碼管理器的值）→ `pgbackrest info` 看到 4 筆（密碼管理器的 token／passphrase 正確）→
  第一次 restore 又被斷行（少了 `--log-level-console`，靜默成功）、第二次被 `[040] … contains files` 擋（`volume create` 同名不報錯）→ 刪 volume 每個參數一行重來 →
  1289 檔 5.8 秒 → 啟動：重播 `…09`、`…0A`、`recovery stopping at restore point "b16-drill-1"`、timeline 2 → **點擊數 9 ✅**。
  學習者答「演練容器不能帶 archive_command」＝「避免洩露 secret」→ 錯；導師用 git 分支比喻 timeline：會把 timeline 2 推進正式 repo、之後還原預設跟 latest timeline 走。
  序列：學習者答「會和已建立的短網址衝突」→ 補正：資料庫不會報錯（舊列已不在），是**已分享的連結被悄悄換掉**；任何災難還原（含還原到最新，RPO 1h）都要先 `setval` 往前推；
  在演練容器練 `setval(+10000)`（prod `last_value`＝1，只有 hello）。A（整庫回滾）vs B（旁邊還原、複製回被刪的列）：學習者答 A＝短網址被替換（對但不完整）、
  B＝序列大增（錯：B 不動正式序列）。邏輯錯誤選 B、實體災難選 A（還原到最新＋推序列）。
  清理完成（容器、volume、`/dev/shm` env、保險 dump 都刪除）。**Step 3 完成（2026-11-08）。** prod 留有 3 次演練點擊與還原點，無害。
  **Step 4 素材：** UptimeRobot 官方 blog：HTTP monitor 預設 **HEAD**、選 method 是 Pro 功能、keyword monitor 用 GET、401 有特殊處理（2025-11 版，未見 2026 確認）。
  實測（2026-11-09）：`HEAD /readyz` 200、`GET /readyz` 200、`HEAD /hello` 401（B-18）。真實轉址檢查每次都會記一筆 click（每 5 分鐘＝每天 288 筆）。
  healthchecks.io 免費 20 個 check（第三方來源；官方 FAQ 只確認多帳號規避限制＝濫用）→ Step 5 死人開關候選。
  學習者先要「這類工具的關鍵字」→ 導師給 black/white-box、synthetic／RUM、pull／push（heartbeat、dead man's switch）、liveness／readiness、
  SLI/SLO/SLA、error budget、MTTD/MTTR、alert fatigue、工具清單。問 Grafana → 導師：它是看板＋告警層（LGTM），建議不在 B-16 做。
  **學習者決定：Prometheus＋Grafana 登記成新 Backlog（Step 6 收尾時寫進 analysis.md，編號接 B-19 之後，與 B-05 搭配）；Step 4 選 A（UptimeRobot 監控 `/readyz`）**。
  UptimeRobot monitor `url-shortener readyz` Up；測試 monitor（不存在的子網域）約 5 分鐘收到 email（第一次檢查就失敗＝最快情況；真實最慢 5–10 分）。**Step 4 完成。**
  A 的盲點：Redis、origin 憑證到期（外面只看得到 Cloudflare 的）。
  **Step 5：** 學習者答「token 過期 → 封存失敗 → pg_wal 堆積 → 磁碟快滿」→ 只能選一點時選 ①，並答出「③ 不會響，WAL 被丟掉」（queue-max 4GiB < 剩 15 GB）。
  告警清單：① `pg_stat_archiver` 的 `last_failed_time > last_archived_time`（不能用封存新鮮度：閒置時本來就不切檔）② 每日備份 heartbeat ③ 磁碟 > 80%。
  Healthchecks.io：`daily-backup`（cron `0 20 * * *` UTC、grace 2h）、`vm-health`（period 30m、grace 15m），ping URL 存密碼管理器（學習者回報完成）。
  設計：ping URL 放 `/etc/url-shortener/healthchecks.env`（root 600、unit 用 `EnvironmentFile=`，systemd 以 root 讀）；腳本 `/start`＋`trap … ERR` 打 `/fail`＋結尾成功 ping
  （導師實測：`set -e` 下 ERR trap 會在失敗時觸發、`false && break` 不觸發、`: "${HC…:?}"` 在 trap 之前失敗就靠逾時告警）。
  導師補：`/start` 要 `|| true`（監控服務掛掉不能擋住備份；成功 ping 失敗＝誤報，代價小）。
  **地雷 ⑪（實際發生）：** env 檔變數名寫成 `HC-DAILY-BACKUP-URL`、`HC_VM-HEALTH-URL`（連字號不是合法變數名）→ systemd
  `Ignoring invalid environment assignment '<整行含 URL>'` **把 ping URL 寫進 journal**，學習者又整段貼進對話 → 兩個 ping URL 視為外洩 → 刪掉重建 check 換 UUID。
  pager 截斷（行尾 `>`）→ 用 `journalctl --no-pager -o cat`；env 檔只看名稱用 `sed -E 's/=.*/=…/' | cat -A`。
  重建 check、改名後 **`daily-backup` 綠燈（學習者回報「成功了」）**。下一步 5b：`ops/health/vm-health.sh`＋`url-shortener-health.{service,timer}`（`OnCalendar=*:0/30`），
  SQL `coalesce(last_failed_time > coalesce(last_archived_time, '-infinity'), false)`（導師本機驗證三種情況）、`df --output=pcent /`、問題用 `/fail` POST body 帶出；
  測試失敗路徑用 `systemd-run --wait --uid=ubuntu -p EnvironmentFile=… -E DISK_ALERT_PERCENT=1`。
  學習者把腳本建在 **`ops/backup/vm-health.sh`**（不是 ops/health/）並要求導師寫內容 → 導師寫腳本＋`url-shortener-health.{service,timer}`（同目錄）；
  ShellCheck 0、筆電用假 curl 乾跑：正常 → ping、門檻 1% → `/fail` body `disk / is 6% full (limit 1%)`。
  VM 安裝、`systemd-run` 觸發告警、恢復（學習者回報「完成」）。**Step 5 完成（2026-11-09）。**
  **Step 6 待辦：** commit ops 變更 → deploy.md 兩語（備份／還原 runbook、scp 清單加 ops、.env 新變數、Healthchecks／UptimeRobot、到期表、手動備份＝`systemctl start`、
  還原後推序列、演練容器不帶 archive）→ CLAUDE.md 部署段 → 學習筆記 `docs/learning/B-16-…md` → ROADMAP B-16 列 → analysis.md 新 Backlog（Prometheus＋Grafana）→ PR 到 main。
  commit `04ae3bc`（Healthchecks.io）。**第一次 timer 自動備份成功：2026-11-08 20:00:16 UTC、vault `20261108T200016Z`。**
  **Step 6 進行中：** deploy.md／deploy.zh-TW.md 已寫（Backups、Restore〔臨時容器＝已演練；正式環境＝大綱未演練〕、Update the PostgreSQL image、
  Monitoring and alerts、.env 新變數、ops 檔案樹、unit 重新載入、到期表、Known gaps 換成新缺口並引用 **B-20**＝Prometheus＋Grafana），待學習者確認。
  學習筆記檔名定為 `docs/learning/B-16-backups-and-monitoring.md`（deploy 兩份已連結）。
  學習者確認 deploy 兩份（「可以，產生筆記」）→ 導師寫：學習筆記（§0–15＋附錄、11 個地雷、8 條導師失誤）、analysis.md **B-20**（Prometheus＋Grafana）、
  tutor ROADMAP 加 B-16 列（放在 B-08 後；B-17 列一直沒補）、CLAUDE.md 加「Backups and monitoring (B-16)」一段。B-16 checkbox 留給學習者勾。待：學習者 commit → PR 到 main。
  學習者自己勾了 B-16、commit `a056ab7`／`08d1c71`／`959ffbb`（導師一度說 PROJECT-NOTES 不用 commit → 錯，歷史上都跟筆記一起 commit，已更正）。
  **PR #14**（dev → main，導師依學習者要求開）。**B-16 完成（2026-11-09）。** merge 後 CI 會建新的 app image（內容不變，VM 不必重新部署）；postgres-image 不會跑。
  **地雷 ⑦：** 學習者加的 `time: 04:00` 沒加引號 → schema 驗證過（YAML 1.2），但 **Ruby Psych（YAML 1.1）實測解析成整數 14400**（六十進位）→ 要加引號。
  **待教地雷（2-6 接 compose）：** compose 的 `POSTGRES_USER=${DB_USER}` → 資料庫裡沒有 `postgres` 這個 role → `stanza-create` 報
  `role "postgres" does not exist` → `[056] unable to find primary cluster`（實測）；要設 `PGBACKREST_PG1_USER`。`--env-file` 的密鑰在 `docker inspect` 看得到。
  **`pgbackrest info` 在 stanza `status: error` 時 exit 仍是 0** → Step 5 心跳要解析 `--output=json` 的 status，不能看 exit code。
  **待教地雷（Step 3）：** 還原後 `urls_id_seq` 回到舊值 → 遺失時段發出去的短碼會被重新發給別人（P3.5-01「code 永不重用」被還原打破）→ 還原後要把序列往前推一段；遺失的 alias 無法保護。
- **2026-11-09 phase review（Phase 4＋3.6＋B-16＋B-17）：** `docs/code-review-2026-11-09.md`，6 個 findings（🟠×5、🟡×1）＋其他觀察；**Phase 3.6 六個修復與 Phase 4 程式部分全部 ✅**，P4-05 ⚠️（README → F5）；`./gradlew check` 168/168（`959ffbb`）。
  → 新增 **Phase 4.5 Hardening Sprint（P4.5-01～06）**＋**B-21**（Boot 4.1 遷移）＋**B-22**（origin 只信自己的 zone），前緣改為 **P4.5-01**（IPv6 /64 限流 key）。
  建議順序 P4.5-01 → 02 → 04（patch 升級，下次部署前）→ 03 → 05 → 06。共同主題：**本機碰不到、上線才成立**——開場可問「這段程式在 127.0.0.1 和公開網路上，攻擊者能控制的東西差在哪？」
  F1–F3 皆在本機 compose stack 實測（審查用的帳號／連結／點擊／cache key 已刪，`click_events` 回到 31 筆）；未對正式站送請求。`phase-checklists.md` 補三條「每次都查」。
- **P4.5-01 已完成**（2026-11-09 – 11-10 一堂課；學習者自己 commit `e04bc98`，message 由導師提供；學習者已自行勾 checkbox；`./gradlew check` 175/175；
  筆記 `P4.5-01-ipv6-rate-limit-key-and-bucket-expiry.md`；**正式站尚未部署**——建議與 P4.5-04 一起；前緣 → **P4.5-02**）。
  課中觀察：「我不知道」1 次（`assignableTo`）、答錯 3 次（/64 位址數、`fill` 8→7、凍結時鐘的理由）→ 每次「推論＋追蹤表」一次就懂；
  主動要求「業界常用做法」→ 查證表有效；兩次要求「再講一次」（IPv4-mapped 的位元、測試逐行）→ 拆成「規則 → 套用」與逐行表有效；
  四次要求導師加註解（測試邊界位址、`clientKey()`、ArchUnit 規則、收尾四處）；commit 選一個。
  **導師環境地雷：** session 重啟後 scratchpad 被清空 → `cd` 失敗、`X.java` 寫進 `backend/`（已刪、未進 commit）→ 實驗指令一律 `set -e`＋絕對路徑。
  步驟：1 粒度問題 → 2 key 決定 → 3 解析不觸發 DNS → 4 紅燈測試＋實作 → 5 map 上限／過期 → 6 diff＋筆記）。
  Step 1：學習者把「/64」讀成「64 個位址」（斜線後＝固定位元數 → 位元表一次就懂）；「移到授權之後」答對不能解（login／register 本來就 `permitAll`）。
  **Step 2 決定（學習者選 A，2026-11-10）：IPv6 key ＝ /64；IPv4 ＝ /32 不變；IPv4-mapped 先轉回 IPv4（直接套 /64 → `::/64`，全世界共用一個 bucket）。**
  學習者主動要求「業界常用做法」→ 查證表：Mastodon `ip.mask(64)`、MediaWiki `subnet`（v4 /24、v6 /64）原始碼已讀；express-rate-limit 預設 /56（原始碼＋文件）；
  Cloudflare 舊版文章 /64、新版文件沒寫；AWS WAF /64 只有 Reddit 轉貼的客戶通知；adam-p 2022：快速修＝/64，最佳實踐＝/64＋/56＋/48 多層。
  **接受：** 手上有 /56 的攻擊者 → 256 個 bucket → 長期 ≈ 4.3 次 BCrypt/s ≈ 1.1 vCPU（> t4g.small 基準 0.4）＝P3.5-03 已接受的分散式攻擊類。
  **升級觸發：** log 出現同一 /56 下多個 /64 被 429 → 加 /56 層（選項 C），或 Cloudflare 規則（先做 B-22）。
  **Step 3（選 A）：** 解析用 Guava `InetAddresses.forString`（`33.8.0-jre`；Boot BOM 不管 Guava）。jshell＋假 hosts 檔（`-Djdk.net.hosts.file`）實測：`getByName` 對 `dead.beef`、`999.1.1.1` 會查名稱；
  Spring Security `IpAddressMatcher` 的守門 regex 也放過 `999.1.1.1`；JDK 把 IPv4-mapped 轉成 `Inet4Address`（Guava 同）。Java 22+ 的 `InetAddress.ofLiteral` 是不加依賴的替代（toolchain 21）。
  **Step 4：** 解析失敗 → `IllegalStateException`（學習者選 A：fail closed、跟 `orElseThrow` 一致）。學習者把範本的 `getHostAddress()` 打成 **`getHostName()` → 反向 DNS**
  （實測 `1.1.1.1` → `one.one.one.one`；測試全綠抓不到）→ 學習者選 B：`ArchitectureTest.no_name_service_lookups`（`callMethodWhere(target(owner(assignableTo(InetAddress.class))).and(target(nameMatching(...))))`；
  `assignableTo` 必要——呼叫記錄宣告型別，`Inet4Address.getHostName()` 只比對 `InetAddress` 會漏；學習者答「我不知道」→ 推論＋追蹤表一次懂）。突變驗證過（改回 `getHostName` → 紅）。
  學習者答錯「`fill` 的 8 改 7 哪個測試紅」（答 A，正解 B：遮太粗 → 「應該分開」的測試紅）→ 位元組追蹤表。導師依要求加了測試與 `clientKey()` 的註解（只加註解）。
  **Step 5（選 C：Bucket4j `ProxyManager`＋Caffeine，`maximumSize` 10 萬）：** 實測每筆 ≈ 420 B（`ConcurrentHashMap<String, Bucket>`）vs ≈ 274 B（`CaffeineProxyManager`）。
  `bucket4j_jdk17-caffeine` 的 POM 把 Caffeine 標 `provided`（編譯用 2.9.3）→ 要自己加 `com.github.ben-manes.caffeine:caffeine`（不寫版本，Boot BOM 3.2.3；實測相容）。
  `build(K, BucketConfiguration)` 在 8.14 是 deprecated → 用 `build(K, Supplier)`。
  🔴 **地雷（scratch 實測）：`basedOnTimeForRefillingBucketUpToMax` 的 TTL 由「存著的狀態」算，`calculateFullRefillingTime(now)` 不計入經過的時間** →
  不消耗 token 的讀取（`getProxyConfiguration`、`getCache().getIfPresent`、`asMap().get`）會觸發 `expireAfterRead`／`Update`，把 TTL 重設成「從空補滿」→ 測過期時**不能用它們檢查**，
  要 `getCache().cleanUp()`＋`estimatedSize()`。正式路徑每次都 `tryConsume`（狀態被刷新）所以 TTL 正確。測過期需要假時鐘**兩個都換**：Caffeine `ticker` ＋ Bucket4j `clientClock`（只換 ticker → 讀取時用真時間重算）。
  **B-02 的 Redis 故障策略（學習者 2026-11-10 預先決定）：退回 Caffeine 單機限流**（不選 fail open：BCrypt 放大器回來；不選 fail closed：Redis 一掛登入就全掛）→ Caffeine 依賴長期保留；
  代價：多 instance 時額度 × N、切換條件要設計（B-02 再談）。已補進 analysis.md 的 B-02（2026-11-10 課後）。
- **P4.5-02 已完成**（2026-11-10 – 11-11 一堂課；筆記 `P4.5-02-click-data-and-redirect-abuse.md`；commit `221b765`（學習者選「合成一個」並要求導師直接 commit——只授權這一次）；checkbox 待學習者自己勾；`./gradlew check` 186/186；決策見架構決策區「點擊資料與 redirect 防濫用」；**正式站尚未部署**——同 P4.5-01，建議與 P4.5-04 一起）。
  步驟：1 算帳 → 2 存什麼 → 3 截斷（位置／單位／長度／遮蔽粒度／放哪）→ 4 紅燈＋實作（4a helper 單元測試、4b 實作、4c 接線＋整合測試）→ 5 防濫用（5a redirect policy、5b 全站記錄上限）→ 6 收尾。
  課中觀察：選項題幾乎全對；**算術單位錯再犯**（15 GB ÷ 8 KB 答 1,900 萬，差 10 倍）→ 口訣「GB ÷ KB ＝ 百萬」＋追蹤表後，後兩題（每秒 100 → 5 小時、每列 1 KB → 2 天）都對。
  決策題兩次回「都可以，有建議嗎」→ 給判準＋推薦即接受。**主動質疑三次，都問到點上**：「A 擋不住很多不同的人吧」（→ 分散式攻擊、全站上限）、「進 queue 前丟呢」、
  「Y 不會有效能問題？」（→ 量測，連帶抓到導師 DB 卡住的推論錯誤）。理由欄仍常省略（截斷長度、解析失敗）→ 導師下一則補推論。不補回「別改用 `clientKey` 的 /64」那半句註解（自己判斷）。
  **環境與工具造成的錯（新）：** IntelliJ 自動 import `org.apache.commons.lang3.StringUtils.substring`（springdoc → swagger-core 間接帶進來，`build.gradle` 沒宣告）——
  第一次提醒沒改到，第二次用 `grep -rn "commons.lang3" backend/src` 檢查點才清掉；yaml 新區塊整段抄隔壁的 `generate-short-code`（10／6s，不是決定的 60／1s），
  測試抓不到（`RateLimitFilterTest` 自己 new properties）→ **改設定的步驟附「讀檔確認數字」檢查點**；5a 跳過紅燈直接做到綠 → 補反向檢查（註解掉 policy → 2 紅）。
  **導師失誤四次，都在下一則更正：** 見學習者輪廓「導師失誤」P4.5-02 條。
- 2026-07-12：學習者宣告選修主題 **OAuth 2.0 社群登入** → 登記為 **B-07**（教學地圖見
  `ROADMAP.md` Backlog 段）。概念課可在 Phase 2.5 期間穿插（不動 code）；實作屬
  post-Phase-4 選修，前緣仍是 P2.5-01
- **P4.5-03 已完成**（2026-11-11 – 11-12 一堂課；跳過暖身，開場回顧 P4.5-03，中途應要求再回顧 P4.5-02；筆記 `P4.5-03-original-url-length-limit.md`；commit `f50a431`（學習者自己 commit，message 由導師提供）；學習者已自行勾 checkbox（`analysis.md` 與筆記尚未 commit）；`./gradlew check` 193/193；決策見架構決策區「`originalUrl` 長度上限」；**正式站尚未部署**——同 P4.5-01／02，建議與 P4.5-04 一起）。學習者沒照建議順序（04 → 03），先做 03，兩者互不依賴。
  步驟：1 看懂問題（兩道上限、單位）→ 2 上限 2,048 → 3 新 constraint → 4 測試與實作（4a 紅燈、4b constraint、4c 邊界、4d HTTP 層）→ 5 驗收（5a compose 前後對照、5b 正式站既有資料、5c 失敗的轉址也記點擊）。
  課中觀察：**單位題連錯兩次**——第一題選 A（用 `length()` 520 比 4 KB）、填表寫 500 × 3（把 UTF-8 bytes 當成編碼後字元）→ 一行推論＋「中」的三步追蹤表後，下一題（2,000 個中文字 → 18,000）和邊界 n（225／226）都對。**`contains` vs `containsExactly` 預測錯**（選「測試會紅」）→ 讓他實際把 catch 改成 `return false` 跑一次（綠）就懂。決策題這次**每題都有寫理由**（進步）。結尾的填空題：兩道上限與「量編碼後長度」答得出，**「因為…」和家族規則（下游的單位）留白** → 導師補上；quiz-me 可以再考。
  **主動提問兩次，都問到點上**：「我想看看 B 裡那個我沒用過的 API」（→ `HandlerInterceptor` 介紹卡，連帶抓到導師的錯）、「沒有其他情況會讓 Tomcat 或 nginx 丟例外了嗎？」（→ 六種失敗的表、選項 C）。
  **環境與工具造成的錯：** 4a 前綴照抄既有測試的 `http://www.example.com/`（23 字元，snippet 寫的是 20 字元的那個）→ 前提斷言 `hasSize`；三項的修改清單漏了第 3 項（`isNotEmpty` → `containsExactly`，下一步自己補上）；兩個新檔 `AM`；`MaxUrlLength.java` 的 `payload` 被 IDE 寫成完整名稱。**回報只寫「檢查，測試都如預期」、不貼輸出（5 次）**——其中一次 `check` 其實紅在 `spotlessCheck`（導師重跑才發現）。
  課中插入的工作：學習者要求導師 commit 教學以外的變更（`2a1247a` tutor skill 重整、`b211994` docs）——只授權那一次。導師在本機 compose 留下測試資料：帳號 `tutor-check@example.com`＋6 條連結（含永遠 502 的 `cjk-500`）；事先告知了學習者。
  **導師失誤兩次，都在下一則更正：** 見學習者輪廓「導師失誤」P4.5-03 條。
- **P4.5-04 已完成**（2026-11-12 一堂課，跳過暖身；筆記 `P4.5-04-spring-boot-patch-and-dependabot.md`；commits `5f5ef23`、`b1c4dea`、`e3fd230`、`d2c2042`、`c3e0f8d`（全部學習者自己 commit，message 由導師提供）＋Dependabot #16 `1bf0bee`、#17 `f9d7989`；**正式站已部署 `sha-10f322b@sha256:8ab4c43e…`（P4.5-01～04 一起上線）**；決策見架構決策區「依賴更新與供應鏈釘選」；checkbox 待學習者自己勾；前緣 → **P4.5-05**）。
  步驟：1 看懂問題（OSS 支援期、patch vs major）→ 2 升到 3.5.16（2a 這次換掉哪些零件、2b 改版本＋`check`、2c 確認實際解析的版本、2d compose 冒煙）→
  3 Dependabot：gradle／docker（`/backend`）／github-actions＋`groups`＋忽略 Spring Boot major → 4 兩個決策（Actions 釘 SHA？VM 用 tag 還是 digest？）寫進 PROJECT-NOTES →
  5 部署（連同還沒上線的 P4.5-01～03）＋看第一批 Dependabot PR 的 CI → 6 筆記補齊。
  **Step 6：** 收尾填空兩格都填了（「無法繼續獲得官方的安全更新」「patch 不會影響到現有功能，major 會」）——方向對，缺「承諾」與「混在一起 → 什麼都不升」→ 導師補進筆記 §1。筆記補齊（目錄、名詞表、關聯圖、下一步、附錄）。**待辦：** 下一次 `dev` → `main` 後 `gradle-wrapper`／foojay 的 ignore 才生效；2026-11-16 週一第一次排程。 commits：`5f5ef23`（3.5.16）、`b1c4dea`（dependabot.yml 四段）；**還沒開 dev → main 的 PR**（Step 4 可能改 `ci.yml`／`Dockerfile`，一起進 Step 5）。
  **Step 4a 決策（學習者，2026-11-12）：兩個 workflow 的 action 全部釘 SHA（選 A）＋`# vX.Y.Z` 註解；`dependabot.yml` 四段 `cooldown: default-days: 7`（選 C，在乎擋惡意新版 > 修補晚到）。**釘「大版本 tag 現在指向的 commit」（setup-java `v6` → v6.1.0，不是最新 v6.2.0——一次只換一件事）。學習者自己加 cooldown、自己用 `git ls-remote` 核對 6 個 SHA；兩個 workflow 應學習者要求由導師用 sed 改（只授權那一次）。
  4a 觀察：B（推假 image）對但沒理由；**問「藏了惡意程式碼，SHA 還會一樣嗎？」——好問題**；「新版 v7.1.0 擋得住嗎」選 C（以為 GitHub 會審核 action）→ 少一個事實 → 推論＋追蹤表；防線題「A 和 C 都可以，想不到 B 的問題」→ 補「CI 只檢查功能、不檢查多做壞事」；冷卻期題只回「擋惡意的新版本」沒選項 → 導師對應到 C；`@v7` 冷卻期題答 B 對；決策只回「A」→ 導師補填空。第一次檢查點貼出來兩個 workflow 沒改（未存檔或未改）。
  4a 導師查證：GitHub 文件 Dependabot options reference：**沒設定時 version updates 預設 cooldown 3 天**、security updates 不受影響、github-actions／docker 只支援 `default-days`（不支援 semver 分級）；`git ls-remote` 2026-11-12：checkout `v7`=v7.0.1、setup-java `v6`=v6.1.0（v6.2.0 已出但大版本 tag 沒搬）、login v4.8.0、buildx v4.4.1、metadata v6.2.0、build-push v7.4.0，6 個都是 lightweight tag。
  **Step 4b 決策（學習者，2026-11-12）：VM 選 C（`:${IMAGE_TAG}@${IMAGE_DIGEST}`，PostgreSQL 同；理由與代價這次自己寫齊）；Dockerfile 選 A（維持 tag，沒寫理由 → 導師補）。** 改動：Dockerfile／dependabot.yml 註解（學習者）、兩個 workflow 的 *Deploy values* step（學習者，照範本；第一次問「postgres-image.yml 要加什麼」→ 給完整結尾）、prod compose（學習者，沒加建議的註解行）、文件 6 檔（學習者選 A：導師寫、學習者審——`deploy.md`／`zh-TW`、README 兩份、CLAUDE.md；`implicit-state-machines.md` 是快照不改）。決策寫進 `decisions.md`「依賴更新與供應鏈釘選」，`traps.md` F4 標修＋兩條新地雷。
  4b 觀察：複選題（哪些情況會換掉 `sha-abc1234`）只選 B，但填空寫出了 A 的原因（看錯檔：寫 `postgres:16.15-trixie`）→ 指出「你的填空就是 A 的理由」＋追蹤表；fail-closed 題選 C 對沒理由；部署紀錄寫在驗收後選 B 對。
  4b 導師查證：compose v5.6／Docker 29.8 `hello-world:no-such-tag@<digest>` pull／run 成功、錯 digest 失敗（測完刪 image）；`config --images` 改前後對照；`deploy-history.log` 指令在假 `.env` 上實跑；dependabot-core PR #15103（merged 2026-05-22）`docker_digest_only_update_suppression`：tag＋digest 且 tag 不變時壓掉 digest PR；issue #15081 有協作者反對（tag re-push 是 CVE 修補的管道）；`Tag#comparable?` ＝ `NAME_WITH_VERSION`，`21-jre` 符合。
  **Step 5（2026-11-12）：** 4b commit `d2c2042`（學習者）；PR #15 `test` 綠（釘 SHA 的 checkout／setup-java 首次實跑）→ 合併 13:36Z → `main` 的 `CI`（`image` 綠，`docker/*` SHA 首次實跑）與 `Postgres image` 都跑。**正式站部署 `sha-10f322b@sha256:8ab4c43e…`**（P4.5-01～04 上線；VM 上 jar 3.5.16／10.1.55；readyz UP、/hello 302、register 403）。部署前：`.env` 加入當時在跑的 `IMAGE_DIGEST=f28dbc1f…`（`sha-413557d`）、`POSTGRES_IMAGE_DIGEST=0c11a7c7…`（`sha-6432984`，未換）、`deploy-history.log` 第 1 行 13:38:14Z、scp compose、`config --images` 驗證、Up 時間沒歸零；備份 13:52:55Z success；`up` 重建了 app 與 postgres（導師本機實測：image 字串改了 compose 就 Recreate）。第 2 行 13:55:25Z。新的 postgres image `sha-10f322b@sha256:37572078…`（Dockerfile 沒改、digest 不同——base tag 移動）只用來驗證 Summary，沒部署。
  Step 5 觀察：回報又漏檢查點——部署後先寫了紀錄、沒貼驗收輸出 → 導師要求補跑，全部符合；「Dockerfile 沒改為何 digest 不同」選 B 對、沒寫「為什麼不是 C」→ 導師補（digest 驗證內容，registry 不能改 bytes）。Dependabot 在 `dependabot.yml` 進 `main` 的同一分鐘（13:36:41Z）就跑了四段，13:38 開了 4 個 PR；docker 兩段沒開（`/backend` 如預期）。setup-java v6.2.0 發布 2026-11-04T22:12Z → 7.6 天，與 7 天冷卻期一致。
  **Step 5e（第一批 Dependabot PR）：** #16 setup-java 6.2.0（只在 `test` job → PR 的 CI 已完整驗證，學習者選 A 對、沒理由）squash 合併 `1bf0bee`；#17 gradle 群組 7 項（springdoc 2.10.0 仍是 Boot 3.5 線、jjwt 0.13.0 只改一個建構子為 public、Bucket4j 8.22、spotless 8.11）——第一次 CI「workflow file issue」0 job，rerun 綠（GitHub 一時錯誤）；學習者選 B「先確認 jjwt」→ `gh pr checkout 17`＋compose＋導師的 scratchpad `smoke-jwt.sh`（註冊、登入、建立、302、stats、改簽章 → 401、錯密碼 ×6 → 401×4＋429）全符合 → squash `f9d7989`。導師驗證腳本時發現：限流 bucket 在 app 記憶體，5 分鐘內重跑全 429（已寫進腳本註解）；腳本在本機 DB 留下 `smoke-…@example.com` 帳號與 `cD`／`cE`／`cF`。#18 Gradle 9.8.2、#19 foojay 1.0.0 CI 綠但都是 major、沒被 ignore 擋 → **學習者對「#18 不能只看 CI 綠，因為…」答「我不知道」→ 拆小成「Spring 團隊會怎麼回 issue」選 B 對**（Boot 3.5.16 文件：Gradle 7.6.4+／8.4+；foojay 1.0 需 Java 17＋Gradle 7.6，我們符合）；問「不合併會一直有 PR 嗎」（好問題 → 關 PR 只跳過該版，要 `ignore`）；**決定 C：兩個都留給 B-21**（沒寫理由 → 導師補）。commit `c3e0f8d`（學習者）加兩條 ignore；**建議的註解行兩次都沒加**（compose 那行、這行）——理由在 commit message 與 analysis.md B-21。導師補 analysis.md B-21 一句。兩條 ignore 要等下一次 `dev` → `main` 才生效。
  **導師失誤（4a，下一則更正）：** 說「Tomcat 修補只能靠 version updates、冷卻期越長越晚到」——3.5 線已無新 patch、Boot 4 major 被忽略 → 現在 gradle 冷卻期只延後自己寫死版本的依賴；B-21 之後才會延後 Boot patch。
  Step 3 決策（學習者）：3a PR 開到 `dev`（`target-branch: dev`，四段都加，含既有 postgres）；3b gradle 用 `groups` 合 minor＋patch，忽略 `org.springframework.boot` 與 `org.springdoc*` 的 major；3c docker `/backend` 忽略 `eclipse-temurin` major（只寫 tag 時這段不會開任何 PR，要 digest 才有事做 → Step 4）；actions 全部一組；**actions PR 的 CI 跑不到 `docker/*`（`image` job 只在 push main）→ 選 A：接受、合併後在 main 驗證，大版本先讀 release notes**；commit-message `chore`＋`include: scope`。
  Step 3 觀察：base image 重新下載的原因選 B 對但沒理由；3a 選 B 沒理由；**3b 答「我不知道不選 C 的理由，反正本來就會在 local 確認再開 PR」→ 少一個事實：PR 是 Dependabot 自己開的** → 流程對照圖＋C 的追蹤表後懂；填空「合併回 pr」→ 應為合併到 dev；**3c 預測 `21-jdk` 會提議什麼選 A（同 tag 新 image）→ 錯，少一個事實：PR＝改檔案，只寫 tag 時沒東西可改** → 追蹤表後下一題（加 ignore 後 → C）答對。學習者 IDE 又寫出 CRLF（index 正常，blob 已驗證 LF＋結尾換行）。
  導師查證：Docker Hub `21-jdk`／`21-jre` 2026-11-12 02:19Z 更新（學習者 16:55 的 build 拿到當天的 image）；`-jdk` 後綴 tag 有 21/22/24/25/26/27；dependabot-core `docker/tag.rb`（版本＋後綴，後綴相同才比較）、`update_checker.rb`（支援 tag 不變只更新 digest；有實驗旗標 `docker_digest_only_update_suppression` 可能壓掉——第一批 PR 實際看）、`gradle/file_parser.rb`（plugins 區塊依賴以 plugin id 命名）；GitHub 文件：`dependabot.yml` 只從預設 branch 讀、security updates 一律開到預設 branch、Gradle 的 security updates 要 dependency submission API、cooldown 預設 3 天、SHA 釘選時同行註解會一起更新。repo 預設 workflow 權限 `read`、沒有 repo secrets → CI 唯一的寫入權是 `image` job 的 `packages: write`。`uvx check-jsonschema` 被 auto mode 擋（外部程式碼），改用 IntelliJ schema＋導師讀檔。
  Step 2（16:51–16:57）：`build.gradle.kts` 3.5.16 → `check` 193/193（學習者只回「check通過」，導師讀 test-results 確認；預測題沒回）；`dependencyInsight` 預測 A 對（Tomcat 10.1.55、jjwt 0.12.6——自己寫死版本的依賴不跟 Boot 走）；compose 前後 jar：3.5.11／10.1.52／2.19.4 → 3.5.16／10.1.55／2.21.4；冒煙腳本（scratchpad `smoke.sh`：readyz、register、create、302、stats、DELETE 204、410）全部符合。學習者這次貼了完整輸出。
  導師查證：scratch 副本 `check` 193/193；Boot 4.0 遷移指南「Before You Start」第一條是 Upgrade to the Latest 3.5.x；springdoc 3.0.0 的 parent 是 Boot 4.0.0；Maven Central：jjwt 0.12.7／0.13.0、Bucket4j 8.22.0、springdoc 2.8.17 已是 2.8 最新、Guava／ArchUnit 已最新。
  **build log 的現象（Step 3／4 教材）：** `eclipse-temurin:21-jdk`／`21-jre` 整層重新下載——兩週前 pull 的本機 image 是 `21-jdk` `sha256:5d90b26c…`／`21-jre` `sha256:f3795601…`，這次 build 解析到 `21-jdk@sha256:0a3f3298…`／`21-jre@sha256:18bb4a91…`（tag 已移動）。
  插曲：學習者問「要不要直接升 4.1」→ 要，但是 B-21；先 3.5.16（止血、官方要求從最新 3.5.x 出發、一次只換一件事）；4.1 OSS 也只到 2027-07-31 → 例行小步升級比一次跳躍重要。
  Step 1：三題選擇題全對（D：Dependabot 只看 postgres；B：只有 patch 能自動化；B：沒有免費 3.5.17 → 蓋掉個別版本或升 4.x）；第二題理由留白（「憑直覺選的」）→ 導師補推論。
  導師查證（Maven Central BOM，3.5.11 → 3.5.16）：Tomcat 10.1.52 → 10.1.55、Framework 6.2.16 → 6.2.19、Security 6.5.8 → 6.5.11、Hibernate 6.6.42 → 6.6.53、
  **Jackson 2.19.4 → 2.21.4（minor 跳版；3.5.13 release notes 的 Attention Required：Jackson 團隊停止支援 2.19／2.20）**、Netty 4.1.131 → 4.1.135、pgjdbc 42.7.10 → 42.7.11、
  Logback 1.5.32 → 1.5.34、Lombok 1.18.42 → 1.18.46、Caffeine 3.2.3 → 3.2.4；Lettuce 6.6.0、Flyway 11.7.2、Testcontainers 1.21.4 不變。
  Boot 本身和專案有關的修補：`EndpointRequest`（#49648、#49885、#50095；`SecurityConfig:55-56` 有用）。3.5.16 本身只升了 Spring AMQP／Data／Integration。
- **P4.5-05 已完成**（2026-11-12 – 11-15，跳過暖身；筆記 `P4.5-05-executable-docs-smoke-script.md`；commits `c421ae7`、`7943b2d`＋Step 5 的文件 commit（學習者）；PR #20 學習者合併（merge commit `66d0364`，2026-11-15 15:10Z）；`main` CI run 43728408591：`smoke` 15:13:00、`test` 15:13:56 → `image` 15:14:02 才開始（`needs: [test, smoke]` 首次在 `main` 生效），全綠、未部署；checkbox 學習者已勾（`06af7ca`）；前緣 → **P4.5-06**。開課時學習者問「能不能全部交給導師」→ 導師給分工選項（任務沒有 `backend/src` 檔案）→ 學習者選「照正常教學流程」＝學習者自己寫；筆記草稿 `P4.5-05-executable-docs-smoke-script.md`）。
  步驟（Step 2 開頭重排：原表「2 換 alias → 3 腳本先用 `docs` 跑紅」自相矛盾，導師更正）：1 根因（為什麼兩次沒抓到）→ 2 `scripts/smoke.sh` 照抄 README 現況 → 跑紅 → 3 換 alias（README 兩份＋腳本）→ 跑綠 → 4 決策：誰在什麼時候跑它 → 實作 → PROJECT-NOTES → 5 README／`deploy.md` 引用腳本＋筆記。
  **Step 1 完成：** 時間線（`docs` 進 `RESERVED` 2026-08-12 `90976ae`；README 寫下 2026-11-07 `7917731`）→ 「怎麼通過檢查」選 B（沒人跑過）對、沒寫理由 → 導師補推論。
  「怎樣讓 README 壞掉時變紅」**選 C（code review 多看一眼）→ 少一個事實：README 已被看過三次（`7917731`、`bda0f90` 逐行改 main flow、`49ee957`）**→ 追蹤表＋直接給答案 B；「為什麼不是 D（MockMvc 測試）」導師補（程式碼是對的、測試碰不到 README 文字）。
  驗收填空（共同根因／為什麼修機制）**答「我不知道」→ 拆成兩題選擇題，兩題都選 B 對。**
  **Step 3 備忘：** 新 alias 的條件（不在 `RESERVED`、可預見的未來不會被加——`RESERVED` 的成員都是路徑名稱）；提醒 Step 3 的重跑問題（alias／email 唯一 → 409、登入限流 5 分鐘內 429）。
  **Step 2 進行中：** `set -e` 題選 B 對（curl 4xx 也 exit 0）、`-f` 題選 B 對（410 是正確結果、302 vs 200 分不出）、`shift 2` 預測題選 B 對；骨架（`expect` 函式＋register）第一次跑 409（本機 DB 已有 `alice@example.com`，學習者貼了完整輸出、沒寫預測）。
  **學習者說看不懂 `shift 2`、`"$@"`、`BASE` 那行** → 位置參數＋兩張追蹤表；「刪掉 `shift 2` 會怎樣」選 C（bash 報錯）→ 少一個事實：bash 不解讀 curl 的參數 → 導師在 scratchpad 實跑（`201`／`register` 被當主機，13 秒）→ 懂。
  可重跑題選 B（時間戳）對、沒理由 → 導師補（C：軟刪除不釋放 alias，失敗只往後挪一步；A：清掉本機資料、正式站不可能）。「腳本用 `smoke-<ts>` 後抓得到 README 的錯值嗎」**選 A（會）→ 錯，和 Step 1 的 D 同一個坑**（腳本不讀 README）→ 追蹤表。
  **決策（學習者，2026-11-13）：README 只留一份——main flow 改成指向 `scripts/smoke.sh`＋步驟表（端點、預期狀態碼），指令只在腳本裡（選 A，導師推薦；沒寫理由 → 導師補：兩份必分岔；B 靠人對照＝失敗兩次的機制；C 抽 README 區塊、中英兩份維護成本高）。** → Step 3 只改腳本的 alias；README 兩份在 Step 5 改。
  **Step 2 完成（2026-11-13）：** register＋login 連跑兩次綠（學習者貼完整輸出）；**導師範本缺陷：`RUN=$(date +%s)` 同一秒連跑兩次撞名 → 409（導師在 scratchpad 實跑抓到，學習者兩次隔 20 分鐘沒遇到）→ 改 `RUN="$(date +%s)-$RANDOM"`**；
  第 2～4 步加上 `ALIAS=docs` → **紅燈驗收達成**：`FAIL create: expected 201, got 400`（invalid-alias）`exit=1`（學習者沒寫預測）。導師 scratchpad：`smoke-<RUN>` 全流程 201/200/201/302/200/204/410 連跑兩次綠。
  `scripts/smoke.sh` 是 `AM`（IntelliJ 建檔時 add 了空殼）→ commit 前要重新 `git add`。
  **Step 3 完成（2026-11-15，接續 session、不做暖身）：** 四選一（`docs`／`smoke.$RUN`／`smoke-$RUN`／`smoke`）**選 D，理由「隨機值有機會和保留字衝突」→ 少一個事實：`Set.contains` 是整串比對、`smoke-` 開頭固定 → 推論＋追蹤表**；
  拆小成「D 第二次跑回什麼」選 C（409）對；B 的理由沒寫 → 導師補（`.` 不在 `@Pattern`）。腳本改 `ALIAS="smoke-$RUN"`＋註解（學習者照範本加了註解）；
  兩次連跑全綠 201/200/201/302/200/204/410 `exit=0`（貼了完整輸出，沒貼 grep 檢查點 → 導師自己 grep 確認）。每次跑在本機 DB 留一個 `smoke-…` 帳號＋一條停用連結（已接受）。
  commit `c421ae7`（學習者；`AM` 空殼重新 add，`100755`）。
  **Step 4 完成（2026-11-15）：** 「照 B 在正式站跑，第 1 步回什麼」**選 A（201）→ 少一個事實：prod 寫死註冊關閉 → 403**；學習者自己追問「VM 跑腳本 DB 不就有測試資料？」（好問題 → 第二個理由）。
  「完整流程在哪跑」選 B（CI 臨時 compose）、理由「有可能會忘記跑腳本」對。**決策選 A（PR＋push main、required）**，理由自己寫、代價沒寫 → 導師補；寫進 `decisions.md`。
  「runner 沒 `.env` 會怎樣」選 B 對；「`.env` 少 `APP_REGISTRATION_ENABLED`」選 A（403）對；`if: failure()`（新工具，介紹卡）全綠時選 B（不跑）對。
  學習者照範本寫 job（commit `7943b2d`）；**說「繼續」但 commit／push／PR 都還沒做 → 導師查到後問 A／B，學習者要求「重新說明步驟」→ 拆成 ①～④ 附預期**，之後順利。PR #20 綠：`smoke` 2m20s（build 1m55s）、`test` 2m26s。
  ruleset 第一次檢查只有 `test`（還沒存），第二次 `test`＋`smoke` 都 15368。紅燈實驗：預測「只有 smoke 紅」選 B 對、理由沒寫 → 導師補（MockMvc 不經 nginx）；分支名打成 `somke-red-demo` → PR 建立失敗 `Head ref must be a branch` → 沿用錯名；
  PR #21：`test` 綠、`smoke` 紅 413、`BLOCKED`；`rid=-` 題選 B 對。清理：PR #21 關閉＋分支刪除（導師確認）、本機 nginx `--force-recreate`、smoke 綠。
  導師查證：runner image Ubuntu 26.04（20261101.186）有 jq 1.8.1、curl 8.18、Docker Compose 5.1.3、OpenSSL 3.5.5；`.env` 區塊在 scratchpad 跑 `compose config` 通過；臨時 nginx 容器實測 `client_max_body_size 10;` → POST 81 bytes 413、GET 200、`nginx -t` 通過（容器已刪）。
  導師檢查點缺陷：job 名 grep 的 regex 也抓到 `on:` 底下的 `push:`。學習者沒採用的建議：`image` 的 `needs` 註解仍寫「測試沒過就不 build」。
  **Step 5（2026-11-15）：** 「步驟表會不會重蹈覆轍」**選 A（會）→ 拆小成「改了狀態碼，新做法下會怎樣」選 B 對**（required → 腳本必須同 PR 改；表格只是描述過時）。**README 兩份由導師改**（學習者「README 交給你改」，學習者審 OK）。`deploy.md`「唯讀不唯讀」題選 B 對 → 導師補 C 錯在哪（B-18 的 `curl -sI` 也是唯讀）；**決策選 A（3 行維持手動＋註明只查 CI 看不到的部分；代價沒寫 → 導師補；升級觸發 B-15）**，兩份由導師改、學習者審。CLAUDE.md 選 A（Commands 加 smoke、新 bullet、Deployment「after `test` and `smoke`」），導師改、學習者審。
  **驗收第 4 條：填空答「我忘記了」→ 選擇題 B、B、A（空格 2、3 錯：「修機制比較快」「code review 多看一眼」）→ 卡第二次 → 直接給答案＋對照表 → 學習者自己濃縮：「文件裡的指令可能會忘記跑，這次改成讓 CI 自動執行」（少了 required，導師補）。** 記進 PROJECT-NOTES 內容弱點。
  導師：筆記補齊、traps F5 搬已修、2048 那條改成「列為延伸」。合併 PR #20 會把 #17（jjwt 0.13 等）帶進 `main` → `image` build 新 image；正式站仍是 `sha-10f322b`，部署不屬於這個任務。
- **2026-11-15 全專案跨層審查（Phase 4.5 進行中，學習者要求提前做）：** `docs/code-review-2026-11-15.md`，5 個 findings（🟠×2、🟡×1、🧭×2）＋其他觀察；鎖定快取與交易、IP 信任鏈、JWT、備份還原。
  `./gradlew check` 193/193（`ddee329`）。`/security-review`（`main...dev`＋暫存的 `scripts/smoke.sh`）無發現。新任務：**Phase 4.6**（P4.6-01 無主連結、P4.6-02 `expiresAt` 上限、P4.6-03 正式環境還原演練）、**B-24**（forwarded header）、B-05 補 miss 路徑。
  實測：本機 compose（F1、F3；資料已清，`urls_id_seq` 157 → 160）、隔離的臨時容器（pgBackRest mini 還原演練、nginx 上游 IP）；沒有對正式站送請求。
  這次重新算過 P4-04 接受的 evict 競態：需要「key 當下不在 cache」，熱門連結的命中路徑不寫 cache → 維持接受。前緣不變：**P4.5-05**（進行中）→ P4.5-06 → P4.6-01。
- **2026-11-15 tutor 系統檢修（學習者要求；範圍 `SKILL.md`、`traps.md`、`PROJECT-NOTES.md`、`CLAUDE.md`）：** 把靠推測的做法寫成規則、刪掉過時內容。
  `SKILL.md`（只動專案段落；〈回覆格式〉以後以 vault 為準、沒動）：Quality Contract 第 1 條分四類檔案＋commit 規則、第 2 條加六個斷言前檢查、第 3 條暖身改成「先確認開課、再用一行提供、可跳過」、第 4 條驗收四步；
  新增〈檢查點與實驗〉〈通用流程在本專案的調整〉。`traps.md` 分成「仍然有效／已修／拆檔前的決策與查證」三節（條目原文照搬），刪 5 條、改寫 2 條；phase-review 改成只逐條讀第一節。
  `PROJECT-NOTES.md`、`CLAUDE.md` 更新過時的事實（程度、CI runner、ArchUnit 五條規則、`@SpringBootTest` 子類別數），`CLAUDE.md` 補上限流、點擊資料、輸入上限三段決策。
  **待學習者確認的三個判斷：** 暖身的新做法；交付物不在 `backend/src` 時開課先問分工；沒被要求不碰正式站。
- **P4.5-06 已完成**（2026-11-16 – 11-17，跳過暖身；筆記 `P4.5-06-jwt-expiration-duration.md`；沒有教案，步驟由導師排；commits `659894e`（程式碼）、`d98b0b6`（筆記＋checkbox，學習者已勾）；前緣 → **P4.6-01**；未部署）。
  步驟：1 現況（怎麼壞）→ 2 決策（放哪裡、`JWT_SECRET` 怎麼處理、上下限）→ 3 實作（測試紅 → 綠、yaml `15m`）→ 4 驗證 `env -u JWT_SECRET` 仍啟動失敗＋筆記。交付物全在 `backend/src` → 學習者寫，不問分工。
  **Step 1 完成：** `JWT_EXPIRATION=30` 情境選 B（啟動成功、登入 200、下一個請求 401）對，**填空沒寫 → 導師補**；P3.6-03 可套用的做法選 A、B 對，「為什麼不是 C」自己答對（要等到登入才出錯）；
  「只改 `Duration`、`15` 轉成什麼」選 B（15 ms）對。
  導師查證：`DurationStyle` 實跑（見筆記附錄）；**審查 §F6 的情境「VM `.env` 加 `JWT_EXPIRATION=15`」單獨不會生效**——compose 只傳 `environment:` 列出的變數；生效路徑是 `bootRun` 或有人改 compose。
  **Step 2 完成（2026-11-16）：** 「secret 搬進 record、沒設時拿到什麼」選 D（字面值）對；「之後 app 會怎樣」選 B（jjwt `WeakKeyException`）對 → 導師補「運氣：變數名 ≥ 32 bytes 就會通過」。學習者要求看 B 的改動 → 導師給 A／B 對照表；**學習者兩次表示不懂 `@Value` 為什麼一定擋**（第二次問「它擋的 secret 和 expiration 是一樣的嗎？」）→ 一行推論＋逐步追蹤表（兩層佔位符），確認題選 A 對 → 懂。**決策①選 A（只搬 expiration），理由與代價自己寫**，並提議在程式碼加註解；下限 `minutes = 5`（理由「照 Keycloak 預設」，代價沒寫 → 導師補）；上限 `hours = 1`（理由「最多只能被盜用 1 小時」）。三項寫進 `decisions.md`。
  插曲：學習者要求檢查 P4.6 與 P4.5-06＋B-01 的衝突，考慮 P4.5 做完先做 B-01 → 導師分析：P4.5-06 是 B-01 的範本（教案 D6）、不衝突；P4.6-01（帳號不在的有效 token，若在 filter 查 DB 會打破 B-01「stateless」前提）建議在 B-01 前；P4.6-03（還原後作廢的 refresh token 會復活）建議在 B-01 後；P4.6-02 無關。建議順序 P4.5-06 → P4.6-01 → B-01 → P4.6-02 → P4.6-03，**交接時再請學習者定案**。
  **Step 3 完成（2026-11-17，未 commit）：** 3-1 分類 10 個邊界值：9 個對、**漏放 `15`**（屬失敗組）→ 導師直接補。3-2 `JwtPropertiesTest`（11 個：太短 4、太長 2、範圍內 `@CsvSource` 4 含舊值 `900000`、預設 1）＋空殼 record → 7 紅。
  3-3 加 `@DurationMin(minutes = 5) @DurationMax(hours = 1) @DefaultValue("15m")` 後**仍 2 紅**：導師出的 `4m59s`、`1h1s` 不是合法簡寫（導師失誤，見 PROJECT-NOTES）→ 改 `299s`、`3601s` → 全綠。
  3-4 注入方式選 **B**（理由「和其他 Properties 統一」，見 decisions）；兩個單元測試改成 `new JwtTokenProvider(SECRET, new JwtProperties(EXPIRATION))`、拿掉 `ReflectionTestUtils`；yaml `15m`；`check` 綠（導師重跑）。
  **建構子上方說明 secret 的註解第一次沒加**（自己在 Step 2 要求的）→ 提醒一次後補上。邊界題「直接 `new JwtProperties(Duration.ofMillis(15))`」選 B（正常建立）對，理由「只有在 Spring 啟動時才檢查」→ 導師精確化成「綁定 `@Validated` 的 properties bean 時」。
  **Step 4 完成（2026-11-17）：** 預測「`env -u JWT_SECRET` bootRun」選 A（`Could not resolve placeholder`）對，實測輸出 `Could not resolve placeholder 'JWT_SECRET' in value "${JWT_SECRET}" <-- "${jwt.secret}"`（postgres／redis 先起來，否則 Flyway 先失敗）。
  驗收第三條填空：①「正式環境的人看不到；沒寫單位也有 `@DurationMin` 擋」→ 導師精確化成「寫 `.env` 的人」；②「`@Value` 會擋下來；**`@Value`** 會把字面值當 secret」→ 第二個主詞寫錯（應為 `@ConfigurationProperties`），導師當筆誤直接修正、沒再追問——**quiz-me 候選題**（兩者對未解析佔位符的反應）。
  commit 前 `git add backend/src` 把 `AM` 空殼換成完整內容；兩個 commit 都由學習者做。**交接（2026-11-17）：順序學習者選 A＝P4.6-01 → B-01 → P4.6-02 → P4.6-03**（沒寫理由 → 導師補：P4.6-03 的還原演練要涵蓋 B-01 帶來的「作廢的 refresh token 復活」；接受的代價是 P4.6-02／03 晚一個任務，B-19 開放前仍須完成 P4.6-03）。`analysis.md` 的 Suggested order 那行沒改（要改的話由學習者決定）。
  候選（未提）：P3.5-02 的 fail fast 沒有自動測試——若寫，`ApplicationContextRunner` 要加 `PropertyPlaceholderAutoConfiguration`，否則 context 的預設 resolver 是寬鬆的，`${jwt.secret}` 會照抄（未實測，教之前先驗證）。
- **P4.6-01**（完成 2026-11-18；2026-11-17 開課，跳過暖身；沒有教案，步驟由導師排；筆記草稿 `P4.6-01-valid-token-missing-account.md`）。
  步驟：1 現況 → 2 決策（401／403、在 service 還是 filter 查）→ 3 紅燈測試＋修＋改用假 email 的整合測試 → 4 真 security chain 的擁有者整合測試 → 5 `docs/deploy.md`「停用帳號」runbook（中英）＋本機演練。
  **分工：Step 5 選 A（學習者寫、導師審）**；Step 3、4 在 `backend/src` → 學習者寫。開課時更正審查報告：用 `nobody@example.com` 建資料的是 **5 個檔、6 處**（多 `ClickEventRepositoryIntegrationTest`、`ClickRecordingIntegrationTest`），不是 3 個。
  **Step 1 完成：** filter 確認了什麼選 A、B 對＋填空「只用到 token 本身，沒碰資料庫」對；三個 API 查不到人 → 201／403／403 對；刪帳號後舊連結選 C（留著照常轉址、`user_id NULL`）對＋「沒有人能停用，只能 SQL」對。全部一次答對。下一步：Step 2 決策。
  **Step 2 完成（2026-11-17）：** 「403 `access-denied` 是實話嗎」選 B 對＋填空「清掉 token、帶他去重新登入」對；決策① **選 A（401，同過期）**；新端點情境選 B 對；學習者追問「B-01 已預定，A／B 會不會衝突」（好問題）→ 導師答 A 互補、B 動搖 B-01 前提；決策② **選 A（service）**。**兩個決策的理由與代價都沒寫 → 導師補**（見 decisions）。下一步：Step 3（先定共用方法放哪、例外名、帳號檢查和 code 查詢的先後，再紅燈測試）。
  **Step 3a–3c 完成（2026-11-17）：** 3a 放 `UserService`（選 A，理由「和使用者有關的放一起」）；3b 兩格狀態碼都填對（A→404、B→401）→ 先查帳號；3c 例外名選 C `AuthenticatedUserNotFoundException`，學習者**主動提出要加說明註解**；401 對齊選 C（handler 呼叫 `problemWriter`），理由「格式統一由 problemWriter 定」。「我不選 ___」的填空三次都改寫成「為什麼選它」→ 否決理由由導師補。下一步：3d 紅燈整合測試。
  **Step 3d–3e-3 進度（2026-11-17）：** 3d 紅燈測試（`MissingAccountIntegrationTest`，3 個）初稿用**沒註冊的 email** 建前置連結——修前紅燈原因看起來對，修後會卡在前置步驟（學習者問「前置步驟需要修改嗎」→ 導師直接給答案＋追蹤表）。3e-1：`getAuthenticatedUser`，學習者先加了 `normalizeEmail` 後自己拿掉；兩次要求導師代寫註解（例外類別 Javadoc、方法的 `//` 與 Javadoc）。3e-2：預測題「mock 沒 stub 時 `getAuthenticatedUser` 回什麼」**答錯選 C（丟例外）**——以為 mock 會跑真的 `orElseThrow`；學習者說看不懂題目 → 插曲重講 mock／stub 定義＋追蹤表＋對照表（哪個測試的 `UserService` 是真的）→ 追問 `thenThrow` 答對。學習者自行把 mock 欄位改名（`mockRepo` → `mockUrlRepo` 等，diff 變大；第 245 行註解漏改，已補）。舊 Javadoc「同一個例外不讓分辨」→ 選 B 對（只有 token 持有者看得到，且先查帳號與 code 無關）。新增 3 個「帳號不在 → 先丟、什麼都沒碰」單元測試，mutation（搬動 `deactivate` 順序）確認會紅。
  3e-3：介紹卡（`@ExceptionHandler` 回 `void`＋`HttpServletResponse`）後，「Spring 怎麼知道已處理」**答錯選 C（`setStatus`）**→ 直接給答案（參數解析時就記下）；接著「忘了呼叫 writer 會怎樣」答對 B（200 空 body）。**導師失誤：3c 列 C 的代價漏了「4 個 `@WebMvcTest` 起不來」**——3e-3 前在 scratchpad 實作才發現（`NoSuchBeanDefinitionException`；加 `@Import(ProblemDetailResponseWriter.class)` 後全綠，`MissingAccountIntegrationTest` 也轉綠）→ 揭露後請學習者重選，維持 C（沒寫理由，導師補）。
  **3e-3 完成：** 72 個測試綠、spotless 過。學習者問「`@WebMvcTest` 為什麼要 `@Import`」→ 直接答（slice 不載入一般 `@Component`；不用 `@MockitoBean`，因為假的 writer 什麼都不寫 → 200 空 body）；問「`problem()` 要不要搬進 writer」→ 反問，**答 B 對**（沒有重複，不搬）。下一步 3f：6 處 `nobody@example.com`（導師實跑：5 個檔 13 個測試、6 個紅，都是前置步驟丟 `AuthenticatedUserNotFoundException`）。
  **3f 進度：** 預測「直接呼叫 service 會看到什麼」答對 C（401 只在 handler 翻譯）。學習者改完 6 處，email 各不相同、寫法一致；完整套件 211 個、2 紅 → **導師失誤：清單只 grep `nobody@example.com`**，漏了 `CreateUrlIntegrationTest`、`GeneratedCodeAliasCollisionIntegrationTest`（學習者貼 stack trace 發現）。學習者補完 2 個檔 → `check` 綠（211 個）。講解題「`register` 插在 `nextId()` 和 `n + 2` 之後，算式還準嗎」答「我不知道」→ 補 sequence／`BIGSERIAL` 的事實＋填空 → 答對 A（各表各自的 sequence）。
  **Step 3 完成（2026-11-17）。** 筆記附加 §3。下一步：Step 4（真 security chain 的擁有者整合測試：別人的 token DELETE → 403、之後 GET /{code} 仍 302；stats 同理）。
  **Step 4 進度：** 「只斷言 403 會漏哪種錯」**答錯選 C（401）**→ 改成追蹤表（先寫再檢查的改壞版本）→ 填對「綠燈、410」。「DELETE 前先 GET 預熱 cache，改壞版本最後回什麼」**答錯選 A（410）**→ 補「cache 值沒有停用狀態」＋追蹤表 → 填對「key 還在、302」。斷言寫法選 C（DB＋GET），學習者要求測試寫說明。學習者說「不知道要做什麼」→ 用 `MissingAccountIntegrationTest` 對照（只差送請求的人：ghost → 真的別人；401 → 403＋兩個狀態檢查）重講，先只寫測試 1。學習者問「這測試是不是防別人改壞 deactivate」→ 對＋改動對照表；「重新打開 CSRF、只斷言 403，測試會？」**答錯選 A（紅）**→ 追蹤表 → 填對三個綠 → 補 `type` 斷言。初稿漏 `@AutoConfigureMockMvc`、helper 名稱打錯、stats 多查 DB（已刪）。學習者回報 `check` 過（213）；故意改壞那步學習者沒回報結果 → 導師在 scratchpad 副本實跑：紅在 DB 斷言。說明註解由導師代寫（學習者要求）。
  **Step 4 完成（2026-11-18）。** 筆記附加 §4。下一步：Step 5（`docs/deploy.md`「停用帳號」runbook 中英兩版，學習者寫、導師審；本機 compose 演練：對方的連結全部 410）。
  **Step 5 分工改為 B（2026-11-18，學習者：「步驟也給你寫」）：導師寫 runbook（中英），學習者審；決策（先後、要不要 DELETE、race）仍由學習者選。**
  5a 答對 B（先刪帳號 → `SET NULL` 找不到連結）。5b 學習者選 C → 問「業界是 B 嗎」→ 導師分兩層（原則：保留不刪＝B、C；機制：停權狀態＝C）→ 學習者選 Y（C 登記 B-25、runbook 用 B 過渡）。追問「C 比 B-01 優先嗎」→ 預測題「B-01 後照 B 封鎖能用多久」答對 B（7 天，refresh token）→ 順序選 A：**B-01 先、B-25 由觸發條件決定（正式站重開註冊或 B-07 之前）**；學習者授權導師改 `analysis.md`：新增 B-25、B-01 補「封鎖要作廢 refresh token＋更新 runbook」。Suggested order 那行沒改。學習者問「為什麼 15 分鐘後要再停用一次」→ 時間線表直接答。5c 答對 B（先改密碼＝圍堵，再停用連結，改密碼滿 15 分鐘再掃一次；用 B 就不需交易加鎖）。`password_hash` 的值選 A（`'!disabled 日期 原因'`，兼稽核紀錄）。導師寫 runbook 中英版（*Disable an account*／*停用帳號*，插在 *Take down a link* 之後；Known gaps 同步），在臨時 compose project（`p46drill`，已刪）實跑：**發現 `WHERE user_id = USER_ID` 佔位字沒換會變成恆真、停用所有人的連結** → 改用加引號的 email＋`LIKE '!disabled%'` 互鎖（記入 traps.md）。下一步：學習者審 runbook → 5e 本機 compose 演練。學習者審 runbook：OK。**5e 本機演練全部符合預期**（2026-11-18）：register 201、3 個 302 → 鎖帳號 RETURNING 1 列（id 57）、登入 401、BCrypt WARN 1 行 → 第一次停用 3 keys／DEL 3／410×3 → 空窗：舊 token 建 C3 → 302 → 第二次停用 4 keys／DEL 1 → 410×4。演練時 `原因` 佔位字沒換（演練無妨）。結果寫入 runbook 兩版。下一步：驗收最後一條（能說出 JWT 驗了什麼／撤銷為何難／三個呼叫點為何同方向）→ 筆記收尾 → commit。
  **驗收最後一條：** 「filter 驗了什麼」答「email 和過期時間、沒驗 DB 狀態」→ 更正：驗的是簽章＋`exp`，email 是讀出來的（簽發當下的快照）；「撤銷為何難」答「不知道」→ 改選項題 → 答對 B；「三個呼叫點為何同方向」答「避免有的查 DB、有的沒查」→ 更正：三個都查了，差在查不到時放行／拒絕，安全程度由最寬鬆的呼叫點決定。筆記補齊（§5、名詞、關聯圖、下一步、附錄），拿掉「進行中」。
  **Commit（學習者要求導師代為 commit，2026-11-18）：** `60bf75a` fix(auth)、`133f271` test(url)、`c7e6b0e` docs(deploy)；之後筆記＋`analysis.md`（B-25、B-01 補句、P4.6-01 勾選由學習者做）與 `docs(tutor)` 兩個 commit。正式站未部署。下一個任務：**B-01**（要更新〈停用帳號〉runbook：作廢 refresh token）。
- **B-01 進行中**（2026-11-19 開課，跳過暖身；有教案 `lesson-plans/B-01.md`，§0 核對後補了 0a；照 2026-11-17 學習者定的順序 P4.6-01 → B-01 → P4.6-02，所以 frontier 顯示 P4.6-02 不是問題）。
  **Step 1 完成（只討論，2026-11-19）：** 故事一「access 改 7 天的代價」選 C 對；兩張票填空三格全對；「refresh 用 JWT 還要查名冊嗎」選 B 對 → 學習者問「業界常見嗎」→ 導師查四家官方文件 → D1 選 A，理由沒寫（導師補）。
  D2 預測「名冊放 Redis、Redis 被清空」**答錯選 A（從 PG 重建）**——沒注意到假設裡 PG 根本沒有那份資料 → 一行推論＋對照表；填空沒填，直接下結論「不該放 Redis」。決策時兩次問業界、說「都可以、不知道怎麼選」→ 改成「這個專案各自要多做什麼」對照表＋判準 → 選 A；追問 PG 能不能自動刪（答：三種排程）。
  D5「原文出現在伺服器哪裡」答 ABC：**C（Redis）錯、漏 D（dev 的 bind TRACE log）**；「`WHERE token_hash = ?` 哪種 hash 做得到」**答 C（都可以）錯** → 追蹤表；追問「BCrypt 加鹽，密碼怎麼比對得到」（好問題）→ 鹽存在字串裡、先用 email 定位；問「refresh token 存的是什麼樣的資料」→ 實際產生一組 token＋hash 展示；D5 選 hash。
  觀察：決策題沒有判準時會停在「都可以」→「這個專案各自要多做什麼」的對照表有效（記到 PROJECT-NOTES 的候選）。
  下一步：Step 2（名冊的表：學習者先列欄位；約束命名；`user_id` 外鍵 CASCADE vs `urls` 的 SET NULL；分層題；讓 runbook「作廢某人全部券」的 SQL 好寫）。
  **Step 2 完成（2026-11-19，未 commit）：** 六格欄位表填了 5 格：`refresh_token_hash VARCHAR(255)`、`user_id … ON DELETE SET NULL`、`is_expire`／`is_used`／`is_active` BOOLEAN，第 6 格（同一次登入）「不知道」→ 直接給 `family_id`＋追蹤表；**`is_expire BOOLEAN` 錯（沒人會在第 7 天改它，存時間點再比）**。CASCADE vs SET NULL 選 B 對、理由自己寫。索引四選：答 BCD——A 正確地排除，D 是取捨 → 學習者拍板「有效能問題再加」。分層題（hash 放 adapter 的問題）選 B 對。
  2a 紅燈測試初稿斷言**一個複合索引 `(family_id, user_id)`**（與兩個獨立索引的設計不符）→ 預測題「複合索引服務哪些查詢」**答錯選 A（兩個都能）**——P3.5-05 學過最左前綴，沒記住 → 電話簿類比＋對照表。改成兩個 `anySatisfy` 後直接做了 2b（沒再看一次紅燈；第一次的 `[]` 紅燈仍有效）。測試名稱與斷言不一致 → 建議改名，學習者改成 `refreshTokens_shouldHaveSeparateIndexesOnFamilyIdAndUserId`。2c entity 一次寫對。導師重跑 `check`：exit 0、214 個測試全綠。
  index 狀態：V5、`RefreshTokenEntity` 是 `AM`（index 裡是空殼）→ commit 前要 `git add`。下一步：Step 3（D10 簽發放哪、`SecureRandom` 介紹卡、D6 期限設定照 `JwtProperties`、`Clock`；createdAt 要由 Java 設——Hibernate 的 INSERT 一定帶這欄，DB 的 DEFAULT 不會生效）。
  **quiz-me 候選：** 複合索引的最左前綴（P3.5-05 → B-01 再錯一次）。
  **Step 3 進行中（2026-11-20）：** 3d-3 卡關（學習者主動說），三處：`times` 沒 import（編譯錯）、**少 `@ExtendWith(MockitoExtension.class)`**（mock 全是 null，NPE 會出在 `when(...)` 那行，紅燈原因錯）、T2 **套套邏輯**（`verify(...).save(saved)` 驗的是 captor 自己抓的物件）。修好後紅燈原因正確（T1 NPE 在 `tokenPair.accessToken()`、T2 `Wanted but not invoked`）。
  **shaded import 第四、五次：** T4 的 `InvalidCredentialsException` 也被 import 成 `com.github.dockerjava.zerodep.shaded.org.apache.hc.client5...`（checked exception）→ `thenThrow` 在 stub 那行丟 `MockitoException: Checked exception is invalid`，紅燈原因錯；這次會讓測試出錯，不只是風格問題。第四次： `sha256Hex` 被 IDE 自動 import 成 `com.github.dockerjava.zerodep.shaded...DigestUtils`（Testcontainers 間接帶進來）——測試能編譯、能跑，不會自己暴露（前三次：P3-01 Awaitility、`org.testcontainers.shaded...jackson`、`commons.lang3`）。Step 3 收尾時問要不要用 ArchUnit 禁止 `..shaded..` package（自動化取代每次提醒）。
  3d-3 T3 卡在「登入會呼叫兩次 login?」（以為一次登入呼叫兩次）→ 兩台裝置圖＋「`familyId` 寫成欄位」預測題答 C 對（全站登出）。T4 原名 `shouldReturnNothing_whenPasswordIsWrong`、少 `verifyNoInteractions` → 改名 `shouldIssueNoTokens_whenCredentialsAreInvalid`。
  3d-4 `login` 一次寫對（`now` 取一次、`familyId` 區域變數、import 全是 `java.*`）；導師跑 `check`：exit 0、228 個。**少了 `@Service`**（第二次「沒人注入，少 annotation 測試抓不到」——Step 2 的 adapter 少 `@Repository`）。反向檢查（`familyId` 改欄位 → 只有 T3 紅）回報「如預期」，未附訊息。
  3e 先寫兩個測試看紅燈（controller 500、integration 1≠0）。②初稿：`setUp` 只刪 refresh tokens（會撞 `SecurityRoutingIntegrationTest` 留下的同一個 email → 409）、名稱寫成 Step 4 的行為、沒斷言 → 改刪 users（CASCADE）、改名、用 `JdbcTemplate` 查（不經 entity 對應）。學習者問「`./gradlew test` 看得到訊息嗎」→ HTML 報告／`-i | grep -A3 FAILED`／`testLogging`（沒選）。
  **Step 3 完成（2026-11-21）：** controller 改呼叫 `AuthService`、拿掉 `@MockitoBean JwtTokenProvider` 仍綠；導師重跑 `check`：exit 0、230 個。commits：`c9e5960`（AuthService）；3e 的 commit 待學習者做。筆記 §3 已附加。
  **任務收尾要做：** CLAUDE.md 架構段那句「`AuthController` → `JwtTokenProvider` is an interfaces → infrastructure edge no rule covers yet」已過時（剩下的 interfaces → infrastructure 依賴是 `GlobalExceptionHandler` → `ProblemDetailResponseWriter`）——學習者同意才改。
  下一步：**Step 4 換新**（輪替定義；兩條執行緒同時換同一張的預測題 E4／E4′——`UPDATE … WHERE used_at IS NULL` 看影響列數；消耗舊券＋寫新券同一個交易；過期 access token 讀不出身分 E5；D8 單一 401 type；D6 順延 vs 固定）。
  shaded 插曲：學習者選 **A（IntelliJ 排除清單）**，不做 ArchUnit 規則（理由沒寫）→ 寫進 traps.md（環境類）。
  **Step 4 開始（2026-11-21）：** ① 不輪替的問題選 B 對。② 寫法一（先 SELECT 再 UPDATE）兩條同時 **答錯選 C（DB 偵測衝突、500）**→ 追蹤表＋E4（8 條都成功）；補：C 只在 REPEATABLE READ 以上成立（`could not serialize access`），預設 READ COMMITTED 只排隊。寫法二（條件進 WHERE）**又答 C** → 直接給答案（重新檢查最新版本 → 0 列）＋售票員類比。弱點「執行緒安全／DB 並發行為」再現 → quiz-me 候選。
  4a：port／Spring Data（`@Modifying` 不含 `clearAutomatically`）／adapter 一次寫對；測試照範本（導師先在副本驗證）。學習者回報「如預期」未附訊息、也沒回答「為什麼」→ 導師重跑：T2、T3 綠，T1 紅在 `isNotNull`（`Expecting actual not to be null`），確認。接著出持久化脈絡（persistence context）選擇題。
  persistence context 選擇題：學習者答「我不知道」（已是選項題，缺的是事實：同一交易同一 id 只有一個物件）→ 直接給答案 C＋推論＋追蹤表，連回 P3.5-04 筆記（persistence context 以 id 為 key）。排除法用學習者自己測試的證據（第二次 `markUsed` 回 0 → DB 真的改了，排除 A）。遷移題：`findById` 會不會送 SQL。
  加 `clearAutomatically = true` → 綠；導師跑 `check`：exit 0、233 個。遷移題（`findById` 會不會送 SQL）**答錯**：以為會送 SQL、再發現工作區有 → 實際上**不送**（副本實測：`findById` 0 句 SQL、`same=true`；`findByTokenHash` 1 句 SELECT、`same=true`）。學習者質疑「為什麼不預設清除」→ 解釋工作區存在的理由（同一列＝同一物件、dirty checking）與 `clear()` 的代價（未 flush 的修改丟失、entity 變 detached）；寫進 traps.md。
  學習者說「我對資料庫不熟」，要求多講 → 從頭講：資料在兩個地方（DB＝正本、Java 物件＝影本）、交易、工作區（櫃台人員的桌面類比）、`findById` 先看桌面、批次 UPDATE 繞過櫃台且 DB 只回「改了幾列」所以 Hibernate 無從修正影本、`clear()` 的代價。確認題：哪個情境會讀到舊值（工作區的範圍＝一個交易）。**弱點：DB／ORM 基礎**（與「DB 並發行為」同一區）→ quiz-me 候選。
  確認題答 **B 對**（2026-11-22），推論完整（第一次查詢放上影本 → 批次 UPDATE 不經工作區 → 第二次查詢回傳工作區的舊影本）。4a 尚未 commit（測試檔仍是 `AM`）。
  **4a 完成：** commit `4ca96ac`。**4b 開始：** 流程表（hash → `markUsed` → 0 列丟 `InvalidRefreshTokenException` → `findByTokenHash` → 用 `userId` 找人 → 同 family、抄 `expiresAt` 發新一對）；先問教案 Step 4 第 3 點的預測題（同一交易 vs 各自交易，新券寫入失敗時重試會怎樣）。待辦：小決策「查不到使用者」（P4.6-01 ② 說 `/refresh` 沿用 401；D8 要求同一個 type → 建議 `UserService` 回 `Optional`、`AuthService` 丟 `InvalidRefreshTokenException`）。
  4b-1 預測題答 **B 對**，理由完整（X：rollback 連 `markUsed` 一起取消 → 券沒被用過；Y 相反）。接著 4b-2 小決策：查不到使用者 → A `Optional`＋`AuthService` 丟 `InvalidRefreshTokenException`（單一 type）／B `AuthenticatedUserNotFoundException`（兩種 type）。
  4b-2 小決策選 **A**（理由：對外一種風格；要求註解稀有狀況）→ decisions.md。給 4b-2 清單（port／adapter／`UserService.findById`／`InvalidRefreshTokenException` 建議無參數建構子＋固定訊息）。
  4b-2 一次寫對（`findById` port／adapter／`UserService.findById` 附註解；例外改成無參數建構子）；導師跑 `check`：exit 0、233 個。index 裡的例外檔是**舊版**（收字串的建構子）→ 要重新 `git add`。學習者決定**停掉 shaded grep 檢查點**；導師確認 IntelliJ 2026.3 排除清單已設 → traps.md 已更新。`ClickRecordingIntegrationTest` 那兩行註解去留由學習者決定（導師建議留）。
  4b-2 commit `228632e`。**4b-3 開始：** 重構（抽出發券共用方法）；先讓學習者填「login／refresh 各欄位的值」對照表、自己定簽名，測試不改、維持綠。
  4b-3：兩個「？」**先答「好像一樣」**（忘了 Step 2 的 family 與 D6=B）→ 提示（週一登入、週三換新的情境表）後答對（舊券的 `familyId`、舊券的 `expiresAt`）。重構一次寫對：`issueTokenPair(User, UUID familyId, ZonedDateTime expiresAt, ZonedDateTime now)`，`login` 只取一次 `now`；測試沒改；導師跑 `check`：exit 0、233 個。
  4b-3 commit `2cc000c`。**4b-4 開始：** 三個 refresh 單元測試＋空殼（`return null`）；導師先在副本驗證：紅燈 R1 NPE（`"pair" is null`）、R2／R3 `Expecting code to raise a throwable.`；照預定實作後 7 個全綠。重點：`originalExpiry` 要和 `now + 7d` 不同（才分得出「抄」和「重算」）；`markUsed(oldHash, now)` 的 stub 在 strict stubs 下兼驗「傳下去的是 hash」。
  4b-4 紅燈：學習者 R2／R3 自己寫對（多加 `hasMessageContaining` 固定訊息）；導師重跑確認三個紅燈原因正確、login 4 個綠。下一步：學習者照流程表實作 `refresh`；附預測題「拿掉 `@Transactional`，單元測試會紅嗎？」（答案：不會，mock 沒有 Spring 代理 → 留給 4c 整合測試抓）。
  4b-4 實作一次寫對（`@Transactional` import 正確、`now` 取一次、順序正確）；導師跑 `check`：exit 0、236 個。**漏了學習者自己要求的稀有狀況註解**；`IllegalStateException::new` 沒訊息 → 建議補。預測題答「不會紅」對、沒給理由 → 導師補（`new AuthService(...)` 沒有 Spring 代理；交給 4c）。
  學習者要求「註解你幫我加上」→ 導師只加了 `userService.findById` 上方三行英文註解（檔內註解都是英文；不寫 D8 代號）。學習者自己補的 `IllegalStateException` 訊息**少一個 `)`**（第 65 行編譯錯誤）→ 指出、不代修。 學習者要求註解改繁中 → 已改（兩行）。
  4b 完成：commit `27ea921`（含學習者補的 `IllegalStateException` 訊息、導師加的繁中註解）。**4c 開始：** 事實——`POST /api/auth/**` 已 `permitAll`（refresh 自動公開；限流 E2 留 Step 6）；`LoginResponse` 是 Lombok class、無 `toString`（不洩漏）；`ApiDocsIntegrationTest` 用 `@CsvSource` 列公開端點，不會自動抓新端點（Step 6 補）。先問 4c-1 小決策：回應 DTO（A 沿用 `TokenResponse`／B 新 `RefreshResponse`／C 改名 `TokenResponse` 共用，建議 C；RFC 6749 §6 → §5.1 同一種回應）。
  4c-1 選 **C**（改名 `TokenResponse`）→ decisions.md。先做改名的 refactor commit；roadmap B-09 文字的更新要問學習者。
  改名：IntelliJ Shift+F6 的「文字出現處」把**歷史文件也改了**（code review 07-08、學習筆記 P2-02／P2.5-04／P3-06／P3.6-06、analysis.md 的 Authentication 現況句與 B-01 任務句）。學習者「確認修改，註解給你修改」→ 導師只改 B-09（`toString` 要遮的補上 `refreshToken`）；想用 `git checkout` 還原歷史文件被權限擋下 → 交給學習者決定。學習者說 `check`「好像有問題」→ 導師跑：全部 `UP-TO-DATE`、BUILD SUCCESSFUL（推測學習者看到沒重跑以為壞了）；`cleanTest check`：236 個、exit 0。
  改名 commit `8a88d4a`。學習者要 analysis.md 那兩句改回 → 導師已改回 `LoginResponse`（Authentication 現況句、B-01 任務句），analysis.md 現在只剩 B-09 的差異。5 份歷史文件仍待學習者 `git checkout --` 還原。
  docs commit `3265fc9`（學習者已還原 5 份歷史文件）。**4c-2 開始：** 導師先在副本分三階段驗證——只有測試：3 個都 `404`；加 `RefreshRequest`＋端點：C1、C3 綠，C2 `expected:<401> but was:<500>`（例外沒有 handler → catch-all）；加 handler：全綠。問學習者「階段 1 的 C2 為什麼是 500」。
  4c-2 全部照範本寫對（含 OpenAPI 註解、ApiDocs 兩筆、C3 多斷言 content type）；導師跑 `check`：exit 0、241 個。問答「為什麼 500」答對（`handleUnexpected` catch-all）→ 補：它還會 `log.error` 整段 stack trace。`RefreshRequest` 是 `AM`（index 是空殼）。
  4c-2 commit `77cd341`。**4c-3 開始：** 導師副本驗證——4 個整合測試（換新成功＋新 access token 能建短網址＋DB 同 family／同 expires_at／舊 used_at 有值；舊券再用；`UPDATE expires_at = now() - 1h` 後過期；從未發出）全綠；**拿掉 `@Transactional` → 4 個都 500**（log：`InvalidDataAccessApiUsageException: Executing an update/delete query`）。這次沒有紅燈階段（實作已完成），改用反向檢查證明測試抓得到。
  4c-3：I2–I4 自己寫對；`@Transactional` 已加回（main 沒有 diff）；導師跑 `check`。反向檢查回報「如預期」**又沒附訊息**（第三次：3d-4、4a、4c-3）→ 無法核對，導師副本已驗證過同一情境。I1 名稱改成 `_whenRotateWithinTheSameFamily`（「when」放的是行為不是條件）→ 建議改回 `_andRotate…`。
  學習者補貼反向檢查的 console 輸出（只有「AssertionError at 行號」）→ 導師讀 XML：4 個都是 `expected … but was:<500>`、log 裡 4 次 `InvalidDataAccessApiUsageException: Executing an update/delete query` → 紅燈原因正確。I1 已改名 `_andRotate…`。**工作目錄裡 `@Transactional` 仍是拿掉的狀態** → 提醒先加回再 commit。
  4c-3 commit `6ae80bf`。**4d 開始：** 導師副本驗證——直接呼叫 `AuthService.refresh`（8 條執行緒＋`CountDownLatch` 起跑閘門，Java 21 try-with-resources `ExecutorService`）→ `successes=1`、family 2 列；**反向檢查「先查再改」**（JPQL 拿掉 `used_at IS NULL`＋service 先 `findByTokenHash` 檢查 `usedAt`）→ 3 次都 `expected: 1 but was: 8`，而 I2（依序重用）照樣綠 → 證明併發測試抓得到 I2 抓不到的 E4。先問回憶預測題（8 條同時 → ?）。
  4d 預測題答 **B 對**（沒給理由 → 導師用三列追蹤表重述 E4′）。給測試範本＋反向檢查（先查再改），反向檢查前先讓學習者預測 I2 與 4d 的結果。
  4d 測試照範本寫好。反向檢查預測：I2 綠（對）、4d「綠（成功數 8）」——**行為預測對（8 條都成功），但把「程式出錯」和「測試結果」混在一起**：斷言是 `== 1`，8 → 紅，這正是測試要抓的。輸出：只有 4d 紅在第 163 行（`assertThat(successes).isEqualTo(1)`），I2 照樣綠 → 與副本一致（副本 3 次都 `expected: 1 but was: 8`）。已改回（main 無 diff），導師跑 `check`。
  **Step 4 完成（2026-11-22）：** commits `4ca96ac`（4a）、`228632e`（4b-2）、`2cc000c`（重構）、`27ea921`（4b-4）、`8a88d4a`（改名）、`3265fc9`（B-09 文字）、`77cd341`（端點）、`6ae80bf`（整合測試）；4d 的 commit 待學習者做。導師跑 `check`：exit 0、246 個。筆記 §4 已附加（名詞 15 條、四層測試表、6 條常見誤解）。
  下一步：**Step 5 重複使用偵測**（情境題：用過的券又出現可能是誰；D3 整組作廢——先查 RFC 9700 原文；D4 正主重送；**關鍵預測題 E6：偵測到 → 作廢整組 → 丟例外，`@Transactional` 下作廢有沒有生效**；最重要的測試：舊券再用 → 401 → 新券也 401、DB 整組作廢）。注意：4d 的 I2「舊券再用 → 401」在 Step 5 之後行為會變（整組作廢），斷言要跟著擴充。
  **quiz-me 候選（Step 4）：** E4／E4′（READ COMMITTED 排隊重新檢查）、persistence context（`findById` 不送 SQL）、「測試紅＝抓到錯」。
  4d commit `e89a235`。學習者沒 `/clear` 直接「繼續」→ **Step 5 開始（2026-11-22）：** RFC 9700 §4.14.2／§2.2.2 原文已查（教案 §9）。先問情境題（用過的券又出現可能是誰）。
  5a 情境題答 **D 對**、「沒辦法分辨」對（理由沒寫 → 導師補：三種請求送來的是同一串字）。接著 D3（情境 × 選項的後果表＋RFC 9700 §4.14.2 原文）。
  D3 選 **B**（理由「跟著業界做法走」，沒說哪一列 → 導師補情況②）。D4 業界查證：Okta grace period 預設 30 秒（0–60，`leeway`）；Auth0 reuse interval 預設關閉（秒，只限上一代）；RFC 9700 沒提寬容窗口。注意：我們只存 hash，寬容時**不能回傳同一張 B**，只能再發一張 → family 分叉。
  學習者問「網路重送常見嗎？業界怎麼看？」→ 導師查 Okta／Auth0／IETF 討論串（教案 §9 已記）：沒有公開數據；廠商說是常見抱怨（行動網路），規格作者認為寬容窗口不安全；業界折衷＝做成開關（Okta 30 秒、Auth0 預設關），根本解在 client 端（同時只換一次、永遠存最新的券）。再問 D4。
  D4 選 **A**（理由：等使用者反映再修）→ decisions.md。**5b：** 關鍵預測題 E6（偵測 → `revokeFamily` → 丟例外，`@Transactional` 下作廢有沒有生效）。
  5b E6 預測題**答錯選 A**（以為作廢已生效、小偷的 B 不能用）→ 第一次答錯：縮小題目，連回 4b-1（他答對的「save 失敗 → rollback 連 markUsed 一起取消」）＋補事實：Spring 不分「故意丟」或「出錯」，`RuntimeException` 離開 `@Transactional` 方法就 rollback。
  縮小後**答對**（rollback、作廢被取消、`revoked_at` NULL、小偷的 B 還能用）。接著三個解法讓學習者選並說代價：① `noRollbackFor`（E6′ 已實測可行；代價：對這個例外的所有丟出點都生效，含 user-not-found 與日後新增的）② 交易結束後才丟（拆兩個 bean；self-invocation 陷阱）③ 作廢放 `REQUIRES_NEW`（另一個 bean；同時佔兩條連線，連線池 10 條）。
  學習者要求「仔細說說第 1 個做法的代價」→ 導師副本實驗（`NoRollbackForExperimentTest`，`@Import` 兩個測試用 bean）：plain `@Transactional` → `revoked_at` null；`noRollbackFor` 直接丟 → 有值；**`noRollbackFor` 但例外從另一個 `@Transactional` bean 丟出 → `UnexpectedRollbackException: Transaction silently rolled back because it has been marked as rollback-only`、`revoked_at` null**（client 會拿到 500、作廢也沒了）。
  學習者問「有什麼推薦」→ 導師推薦 ①（改動最小；兩個丟出點都在 `refresh` 裡；代價由註解＋5d 查 DB 的測試顧住；升級觸發：例外要從別處丟、或丟出點變多 → ②）；③ 不推薦（連線池 10 條、多人同時觸發時兩層都在等連線）。
  E6 解法選 **①**（`noRollbackFor`）→ decisions.md。下一步 5c：導師先在副本實作驗證（`revokeFamily` port、單元測試、5d 整合測試、反向檢查拿掉 `noRollbackFor`）。
  導師副本驗證 Step 5 全流程（exp5c）：5c-1 `revokeFamily`（`AND revokedAt IS NULL`、`clearAutomatically`）＋repo 測試綠；5c-2 單元測試紅燈：R4 `Wanted but not invoked: revokeFamily(...)`、R5（未用過的過期券不作廢）`UnnecessaryStubbingException`（現行程式在 0 列分支不呼叫 `findByTokenHash`，strict stubs 抓到）→ 實作（`findByTokenHash().filter(usedAt != null).ifPresent(revokeFamily)`）後 9 綠；5d 整合測試（換新 → 舊券 401 → 新券 401 → 整組 `revoked_at` 非 NULL）連跑 3 次綠（含 4d 併發）；**反向檢查拿掉 `noRollbackFor`：只有 5d 紅（`Status expected:<401> but was:<200>`＝新券還能用），I2 與 9 個單元測試照綠**。開始帶 5c-1。
  5c-1 完成（`d7ca9c9`）：學習者照模板寫完 port／Spring Data／adapter＋`revokeFamily_shouldRevokeOnlyThatFamily_once`，`saveToken` 三參數版委派四參數版；導師 `cleanTest check` 247 測試 0 失敗、exit 0。副本 exp5c 已被清掉，導師在 exp5c2 重跑 5c-2：紅燈訊息同前（R4 `Wanted but not invoked`、R5 `UnnecessaryStubbingException`），加實作後 9 綠。開始帶 5c-2 測試（先讓學習者預測 R5 紅綠）。
  5c-2 測試紅燈：學習者貼出輸出，和預期一致（R4 `Wanted but not invoked` 並附「只有 1 次互動：markUsed」；R5 `UnnecessaryStubbingException` 指向 `findByTokenHash` stub）。沒寫預測。學習者表示看不懂 R5 訊息 → 導師解釋 strict stubs（測試結束後檢查每個 `when` 是否被呼叫；R5 的紅只來自 strictness，它的斷言現在的程式本來就符合；它真正的作用是防「失敗就整組作廢」）。確認題：R4 也有沒被用到的 stub，為什麼沒報 `UnnecessaryStubbingException`（答案：測試本身已失敗時，Mockito 跳過 strictness 檢查）。
  確認題學習者答「我不知道」→ 導師給答案（測試本身已失敗時 Mockito 跳過 strictness 檢查：沒用到的 stub 多半是失敗的結果，報出來只會蓋住真正的錯）。開始帶 5c-2 實作：`noRollbackFor`＋`findByTokenHash().filter(usedAt != null).ifPresent(revokeFamily)`＋三點中文註解（副本 exp5c2 已驗 spotlessCheck 通過、AuthServiceTest 9 綠）。附帶問題：單元測試抓不抓得到漏掉 `noRollbackFor`（預期答案：抓不到，`new AuthService` 沒有 proxy → 5d 的理由）。
  5c-2 實作：學習者 check 通過（未 commit；「券」改成「token」），覺得註解要換一種寫法；附帶的 noRollbackFor 單元測試題沒答（留到 5d）。導師診斷舊註解三個問題（教學比喻「券」「0 列分支」進了程式碼；一大段講 Spring 內部機制；「為什麼作廢」和「noRollbackFor 的限制」擠在同一處）→ 給拆兩處的中／英兩版（副本 spotlessCheck 通過、每行 ≤ 120），學習者選或自己改。
  學習者答「少了 noRollbackFor 單元測試不會紅，但不知道原因」；註解沒問題，並要求寫註解時少用上課才懂的說法 → 存成 memory（code-comments-no-lesson-jargon）。導師說明原因（`new AuthService` 沒有 Spring proxy，`@Transactional` 只是沒人讀的標記；mock 也沒有 rollback）。導師在 exp5c2 重驗 5d：加 `noRollbackFor` 時 RefreshTokenIntegrationTest 7 綠；拿掉後只有 5d 紅，`Status expected:<401> but was:<200>`，落在「新 token 再換一次」那行，AuthServiceTest 9 綠。開始帶 5d（學習者尚未 commit 5c-2）。
  5c-2 學習者已 commit（`78269a3`，採中文拆兩處註解）。5d：學習者預測「斷在 refresh(newRefresh)」**正確**，輸出 `Status expected:<401> but was:<200>` @ 183 行；另兩個預測子題（舊 token 那行為何不斷、別的測試會不會紅）沒答。noRollbackFor 已加回，導師 `cleanTest check` 250 測試 0 失敗。學習者問「要啟動 Spring Boot，@Transactional 才能發揮作用？」→ 導師：精確說法是「物件由 Spring 容器建立（拿到 proxy）＋呼叫從外面經過 proxy」，以 4d 的 `@Autowired AuthService`（沒走 HTTP 但有交易）和 self-invocation 為例。確認題：為什麼 `refresh(oldRefresh)` 那行沒斷。5d 測試尚未 commit。
  5d commit `9188872`（學習者）。確認題「舊 token 那行為何沒斷」：學習者答「第二次 refresh 會作廢、丟例外、被解析成 401」→ 鏈對，缺「作廢被 rollback 時也一樣 401，狀態碼只反映例外」→ 導師補（所以 5d 要再換新 token＋查 DB）。
  **導師更正自己（5c-2 時說錯）：** 曾說 R5 防的是「失敗就作廢 → 使用者放太久，所有裝置一起被登出」——錯：family 只代表一次登入；且 D6 固定期限下同一 family 的 `expires_at` 相同，最新那張過期時整組本來就失效。R5 真正守的是「作廢只在有證據時做」→ `revoked_at` 的意義（查事故不會被過期券誤觸成假警報），不是安全。已在回覆中更正，筆記 §5 寫的是正確版本。
  **Step 5 完成（2026-11-23）。** 筆記附加 §5（名詞 8 個、程式碼、三層測試、權衡、5 個誤解）；traps.md 新增「`noRollbackFor` 擋不住從另一個 `@Transactional` bean 丟出的例外」。順手修正 IntelliJ 改名波及的導師檔案：lesson plan 3 處、traps.md 3 處（08-24 決策、§F4、springdoc 地雷）、decisions.md、session-log 各 1 處改回 `LoginResponse`（traps.md 的 B-09 那句保留 `TokenResponse`，roadmap 已改）。下一步 Step 6：登出（D7）、`/refresh`／`/logout` 限流（E1／E2）、D11 清理、README ×2、`docs/deploy.md` 停用帳號 runbook、`JwtProperties` 註解。
  學習者沒 `/clear` 直接「繼續」→ **Step 6 開始（2026-11-23）。** 分段：6a 登出（D7）→ 6b 限流（D9；`RateLimitFilterTest.java:42` 的 properties 建構要跟著改）→ 6c 清理（D11）→ 6d 文件（README ×2、`deploy.md` 停用帳號 runbook、`JwtProperties` 註解、smoke.sh？——**分工要先問**）＋本機 compose 走一遍。RFC 7009 §2.1／§2.2 已查（教案 §9）。6a 先問 D7 情境題（手機＋筆電兩個 family，手機登出：A 這一張／B 這個 family／C 全部），附「A 和 B 何時結果不同」。
  D7 選 **B**（只回一個字母：理由、問題 2 都沒答 → 導師補 A／B 何時相同何時不同、C 為何不選）→ decisions.md。下一題 6a-2：不存在／已登出的 token 送到 `/logout` 回什麼（204／401），之後引用 RFC 7009 §2.2。
  6a-2 選 **A**（一律 204）且理由正確 → decisions.md，引用 RFC 7009 §2.2。導師副本 exp6a 驗證 6a-1：先加空的 `logout` → L1 `Wanted but not invoked: revokeFamily(...)`＋`Actually, there were zero interactions with this mock.`，L2 綠（否定型測試，無 stub）；實作（`@Transactional`、一個 now、`findByTokenHash().ifPresent(revokeFamily)`）後 11 綠、spotlessCheck 過。開始帶 6a-1（先預測 L1／L2 紅綠）。
  6a-1 預測「第一支紅、第二支綠」**正確**（沒寫理由），輸出同導師副本（`Wanted but not invoked`＋`zero interactions`）。給實作；回報時附帶回憶題：漏 `@Transactional` 哪一層會紅、看到什麼（預期：單元照綠；整合／HTTP 500，`InvalidDataAccessApiUsageException`，同 4c-3）。
  6a-1 回憶題：「單元不會紅、接上端點後才會出問題」——對但沒說出是什麼問題 → 導師補（500，`InvalidDataAccessApiUsageException: Executing an update/delete query`；Spring Data 自己宣告的查詢方法預設不帶交易），6a-3 反向檢查實證。學習者回報 check 通過；導師重跑 `cleanTest check` 252 測試 0 失敗；**尚未 commit**（提醒）。6a-2 先問 request DTO：A 沿用 `RefreshRequest`／B 改名 `RefreshTokenRequest` 兩端點共用（導師推薦，同 4c-1 理由＋遮蔽的 `toString` 只寫一次）／C 新 `LogoutRequest`。
  6a-1 已 commit（`96a9c15`）。學習者對 B 有疑慮：「logout 的 body 是什麼？名字會帶來誤解」→ 導師承認：`RefreshTokenRequest` 可讀成「要求換新 token」；專案 request DTO 依動作命名（`LoginRequest`、`RegisterRequest`、`CreateUrlRequest`）→ `LogoutRequest` 合慣例；OAuth 本身也是兩種請求（RFC 6749 §6 `refresh_token`、RFC 7009 §2.1 `token`＋`token_type_hint`）→ 導師改為 C 也合理。發現：`RefreshRequest` 遮蔽的 `toString` 沒有測試釘住（`AuthRequestTest` 只測 Login／Register）→ 不管選哪個都補。
  DTO 選 **C**（`LogoutRequest`）→ decisions.md。導師副本 exp6a2 驗證 6a-2a：`LogoutRequest` 不寫 `toString` → `Expecting actual: "LogoutRequest[refreshToken=raw-refresh-token]" not to contain: "raw-refresh-token"`；`RefreshRequest` 測試一開始就綠 → 反向檢查（刪掉它的 `toString`）同樣訊息紅；補上後 6 綠、spotlessCheck 過。開始帶 6a-2a（預測兩支紅綠）。
  6a-2a 學習者回報（沒貼輸出、沒寫預測）：兩個 record 拿掉 `toString` 測試都抓到、補回綠、check 過、已 commit `ae47ac3` → 導師重跑 `cleanTest check` 254／0。導師副本 exp6a2b 驗證 6a-2b：`AuthControllerTest` 兩支（204 無 body＋`verify(logout)`；空白 → 400＋`verifyNoInteractions`）紅燈皆 `Status expected:<204|400> but was:<404>`；`ApiDocsIntegrationTest` 公開 CSV 加 logout、`…shouldStillDocument200` 改成帶 status 欄的 `…shouldStillDocumentItsSuccessStatus`（logout 204）→ 紅燈 `No value at JSON path "$.paths['/api/auth/logout'].post.…"`；加端點（`@ResponseStatus(NO_CONTENT)`＋`@ApiResponse` 400＋`@SecurityRequirements`）後全綠、spotlessCheck 過。開始帶 6a-2b（預測：沒有端點時拿到幾號）。
  6a-2b 學習者回報：controller 兩支 404、ApiDocs `No value at JSON path …`（結果對，「為什麼」沒寫 → 導師補：沒有 handler → `NoResourceFoundException` → 404；filter 關掉、正式也 permitAll，所以不是 401／403）；check 通過、**尚未 commit**；導師重跑 `cleanTest check` 258／0。導師副本 exp6a3 驗證 6a-3：`RefreshTokenIntegrationTest` 加三支（舊 token 登出 → 目前那張也 401〔D7 B 與 A 的分界〕；兩次登入，登出一個 → 另一個照樣 200；不存在 → 204、登出兩次 → 204）＋`logout` helper → 10 綠；反向檢查拿掉 `logout` 的 `@Transactional` → 三支都 `Status expected:<204> but was:<500>`（log `InvalidDataAccessApiUsageException: Executing an update/delete query` ×3）；第三支斷在第一次登出**真的** token 那行，不存在的 token 那行照過（`findByTokenHash` 空 → 沒呼叫 `revokeFamily`）。開始帶 6a-3（預測第三支斷在哪一行）。
  6a-2b 已 commit（`44ab2be`）。6a-3 學習者預測／回報：10 綠；拿掉 `@Transactional` → 三支都紅、204 期望拿到 500、第三支斷在「第二行的 logout」——**全對**（為什麼前面那行不斷沒說 → 導師補：不存在的 token 不會呼叫 `revokeFamily`，沒有 UPDATE 就不需要交易）。**`AuthService` 的 `@Transactional` 仍是拿掉的狀態**（git status M、第 55 行空白）→ 提醒加回再 check、再 commit（同 4c-3 那次）。
  6a 完成：`86d4adc`（`@Transactional` 已加回）；導師 `cleanTest check` 261／0。**6b 開始：** 事實——現有四條 policy（login 5＋1/min、register 30＋1/10min、generate-short-code 10＋1/6s、redirect 60＋1/s）各一個精確 `PathPatternRequestMatcher`；`IntegrationTestBase` 把四條 capacity 調成 50（整個套件共用一個 filter、一個 IP；refresh 相關整合測試約 12 次 refresh、5 次 logout → 新 policy 也要加進去）；`RateLimitFilterTest` 自己 new properties（第 42 行建構子要多兩個參數）、`onlyConfiguredEndpointsAreRateLimited` 列舉路徑。導師提議兩條獨立 policy（`refresh`、`logout`，和現有結構一致）。先問：要防的是什麼（猜 token／DB 負擔）＋兩組數字（學習者定）。
  6b 問題 1 選 **B** 且理由正確；refresh 20／5 per 1m（學習者），logout 沒給 → 導師提議 10／1 per 1m。導師副本 exp6b 驗證：properties 加 `Refresh`、`Logout`（接在 `register` 後）、yaml 兩段、`RateLimitFilterTest`（`REFRESH_CAPACITY`、建構子、matcher 兩行、`refresh_shouldReturn429_whenCapacityExhausted`）、`IntegrationTestBase` 兩行 50＋註解「六組」→ 紅燈：matcher `Expecting value to be false but was true`、429 測試 `expected: 429 but was: 200`；接 policy 時故意把 refresh 接成 `login()` 的設定 → 只有 429 測試紅（迴圈第 6 次 `Expecting actual not to be null`）；改對後 `cleanTest check` 262／0。開始帶 6b-1（紅燈）。
  6b-1 學習者回報：refresh 的 matcher 斷言紅、429 測試紅（沒貼訊息；logout 沒提數字 → 視為接受 10／1 per 1m）。導師補：logout 那行沒機會執行（AssertJ 第一個失敗就停）。開始帶 6b-2（接 policy＋反向檢查「refresh 接成 login 的設定」）。
  6b-2 學習者回報：全綠、反向檢查貼出 `Expecting actual not to be null` @91（迴圈內，正確）、yaml 確認、check 通過。**導師重跑 `cleanTest check` → 編譯失敗**：`RateLimitFilterTest.java:47: incompatible types: GenerateShortCode cannot be converted to Refresh`——properties 把 `refresh`、`logout` 放在 `register` 後面，測試建構子卻接在最後（學習者可能在 check 之後才搬了 properties 的順序）。另：測試用 `Duration.ofSeconds(1)` 回補（不是 `ofMinutes(1)`）→ 每 200 ms 補 1 個，迴圈慢一點 429 測試就會偶發失敗。尚未 commit；工作目錄多了未追蹤的 `.mcp.json`（不要加進 commit）。
  6b 完成：`4746340`（學習者修好建構子順序與 `ofMinutes(1)`，回報 check 通過）；`.mcp.json` 由導師加進 `.gitignore`（學習者要求），學習者 commit `1261dac`。學習者拒絕了導師那次「git＋cleanTest check」的驗證指令（原因未說）→ 之後不每步都重跑完整 check，只看 git 狀態，必要時再跑。**6c 開始：** B-03 任務原文只有「Scheduled purge job for expired URLs (`@Scheduled`)」。先問 T7（清理可以刪哪些列：已用過／已作廢／已過期）＋D11（現在做／併入 B-03）；成長估算：每列約 300 B（含索引，估算），一個持續使用的登入 7 天最多 672 列 ≈ 200 KB。
  6c 問題 1 學習者反問「拿舊的 A 來換，照目前寫法不是都會丟例外？」→ 對拿 A 的人來說是對的（一定 401），沒看到差別在「B 的命運」→ 縮小題目：情況②（小偷先用 A 換到 B、正主之後拿 A 來），A 那列已被清掉時 0 列分支做什麼、B 還能不能用。問題 2（D11）選 **現在做**（理由沒寫 → 導師補：清理是擁有這張表的一部分，D2 當初就記了這個代價；B-03 之後沿用排程設定。代價：B-01 範圍變大、第一次用 `@Scheduled`）。
  縮小題三格**全對**（查不到、不會呼叫、不會作廢）；A／B／C 的安全性沒說 → 導師補：A 不安全（正好破壞 D3 要處理的情況②）；B 對偵測安全（作廢的 family 不會再長新列：輸家的 `markUsed` 等贏家 commit 後才跑 `revokeFamily`，看得到贏家的新列）但丟掉查事故的證據；C 安全（D6：同 family 同 `expires_at`，過期就整組失效）→ 採 C（Django SimpleJWT `flushexpiredtokens` 也只刪過期的）。下一題（D11 細節）：保留期 0／7 天、頻率（每天固定 UTC 時間的 cron／每小時 fixedDelay；fixedDelay 啟動就跑，整合測試期間會在任意時間刪資料）。
  D11 細節：保留期 **7 天**（沒理由 → 導師補）、**每天一次**（理由：200 KB／人／7 天、前期人少；升級觸發：有壓力 → 每小時）→ decisions.md。導師副本 exp6c 驗證：port `deleteExpiredBefore(cutoff)`、Spring Data `@Modifying(clearAutomatically = true) DELETE … WHERE t.expiresAt < :cutoff`、adapter；repo 測試（過期超過 cutoff 1 秒 → 刪、剛好等於 cutoff → 留、用過但未過期〔用 `markUsed` 標〕→ 留，回 1）；`RefreshTokenCleanupService`（application、`@Slf4j`、`RETENTION = 7d`、`@Scheduled(cron, zone = "UTC")`＋`@Transactional`、log 刪除筆數）＋單元測試（fixed clock 11-25T04:00Z → `deleteExpiredBefore(11-18T04:00Z)`）；`infrastructure/config/SchedulingConfig`（`@EnableScheduling`）；`SchedulingIntegrationTest`（`ObjectProvider<ScheduledTaskHolder>`，task `toString()` = 類別全名.方法名）。反向檢查拿掉 `@EnableScheduling` → 265 個只有它紅（用 `List<ScheduledTaskHolder>` 注入時是看不懂的 `UnsatisfiedDependencyException` → 改 `ObjectProvider`，訊息變成 `Expecting ListN: [] to contain: [...purgeExpired]`）。`cleanTest check` 265／0。開始帶 6c-1（名冊層）。
  6c-1 commit `4483335`（學習者；4 檔）。開始帶 6c-2（service＋單元測試、`SchedulingConfig`、`SchedulingIntegrationTest`；反向檢查拿掉 `@EnableScheduling`）。
  6c-2 學習者貼出兩次紅燈（A：`Wanted but not invoked: deleteExpiredBefore(2026-11-18T04:00Z)`＋zero interactions；B：只加 `@Scheduled` → `Expecting ListN: [] to contain: [...purgeExpired]`），B 沒寫預測 → 導師補：沒有錯誤也沒有警告（靜默失效）。check 通過。**四個新檔都是 `AM`、尚未 commit** → 提醒照 commit 指令的 `git add` 重新加入（IntelliJ 先放了空殼）。traps.md 新增「`@Scheduled` 少了 `@EnableScheduling` 完全沒反應」。下一步 6d 文件：README ×2 第 258 行「沒有 refresh token」、API 表、錯誤表；`docs/deploy.md:428`〈停用帳號〉要加作廢 refresh token 的步驟；`JwtProperties.java:14` 註解「B-01 之前沒有作廢機制」要改；smoke.sh 要不要加步驟——**先問分工**。
  6c-2 commit `d8514ac`。**6d 分工選 C：全部由導師寫**（學習者：「全部都給你寫」，涵蓋 `JwtProperties.java` 註解這一處 backend/src 修改）。導師改：README ×2（功能、關鍵設計決策加一列、smoke 步驟表 7 → 10 步、API 表加 refresh／logout、錯誤表加 `invalid-refresh-token`、新設計筆記〈Refresh tokens〉、已知限制換成「access token 無法作廢」「refresh token 走 JSON body（瀏覽器要 HttpOnly cookie＋CSRF，D12）」、尚未實作加「登出所有裝置」）；`scripts/smoke.sh`（login 後 refresh、後續用新 access token、最後 logout 204 → 同一張 refresh 401）；`docs/deploy.md`／`.zh-TW.md`〈停用帳號〉（第 1 步同一交易作廢 refresh token、條件帶 `!disabled%` 自我檢查；第 3 步單獨重跑那句 UPDATE，補抓第 1 步執行中正在 commit 的換新；刪掉「B-01 會補上」）；`JwtProperties` 註解。**驗證**：臨時 compose 專案 `b01smoke`（override：不固定 container 名、自己的 app image tag、nginx 8088、拋棄式 env；學習者的 stack 沒動）→ smoke 10 步全 ok；runbook 演練：登入兩次的帳號 `UPDATE 2` → 兩張 refresh 401、別人的 200、登入 401（app log 有 BCrypt 警告）、佔位字與重跑 `UPDATE 0`（中途 login 限流 429 → 重啟臨時 app 重設 bucket）。已 `down -v`、刪 image、刪 env；`spotlessCheck` 過。兩份 runbook 的演練紀錄已補。待學習者審＋commit。
  6d commits `cb24c94`（smoke）、`1f52234`（README ×2、deploy ×2、`JwtProperties` 註解）——學習者審過後 commit。**Step 6 完成，B-01 全部 Step 完成（2026-11-26）。** 筆記補齊：§6（名詞 8 個、程式碼、10 列測試表、權衡、5 個誤解）、§7 主題關聯圖、§8 建議的下一步（前緣是 P4.6-02，不是 B-05——B-01 是跳出順序做的 Backlog）、附錄（版本、Step 6 實測與查證），拿掉「進行中」。traps.md「假空字串」標成已由 B-01 解決。**待學習者決定：** CLAUDE.md 四處（smoke 斷言序列、`AuthController → JwtTokenProvider` 那句已不成立、限流「Four policies」→ 六條、`IntegrationTestBase` 的 four capacities → six）＋要不要加一段 refresh token 定案；analysis.md 第 187 行 Authentication 現況句；ROADMAP.md 第 89 行（教到的主題、教案指標）；刪教案；tutor 文件 commit；checkbox 由學習者勾。
  學習者選「全部」→ 導師改：CLAUDE.md（smoke 斷言 10 步序列、刪 `AuthController → JwtTokenProvider` 那句、限流 Six policies＋refresh／logout 數字＋名字唯一、six capacities、新增 Settled decision〈Refresh tokens (B-01)〉）、analysis.md:187 Authentication 現況句、ROADMAP.md B-01 列（實際教到的主題、指向筆記）；`git rm` 教案 `lesson-plans/B-01.md`。**B-01 收尾完成（2026-11-26）**；待學習者：commit（CLAUDE＋roadmap、筆記、tutor 文件）、自己勾 B-01 checkbox；`dev` → `main` 的 PR 與部署尚未做。下一個前緣：P4.6-02。
- **P4.6-02 已完成**（2026-11-27 開課，跳過暖身；沒有教案，步驟由導師排：1 哪一層出錯 → 2 紅燈測試 → 3 決策 → 4 實作＋邊界測試 → 5 欄位×下游對照表；筆記草稿 `docs/learning/P4.6-02-expires-at-upper-bound.md`）。Step 1–3 完成。
  Step 1 答對「PostgreSQL 才擋」（沒寫理由，導師補）；填空題答成「`catch` 把資料庫錯誤包成 `DataIntegrityViolationException`」——主詞錯（包的是 Spring，`catch` 是翻譯），用 4 步追蹤表更正。
  Step 2 選對整合測試（理由導師補：`@Valid` 在 controller，直接呼叫 service 會跳過驗證）。學習者新增 `ExpiresAtUpperBoundIntegrationTest`（2 案例，斷言 400），兩個紅的原因各為 500／409，導師讀過檔案確認。待清：新檔 `AM`、未用的 `UrlService` import、`throws Exception{` 空格（spotless）。
  Step 3 決策（學習者拍板）：相對上限 1 年（「跟業界」，Bitly 5 分鐘～1 年）；不填＝永不過期（學習者先想選「不填預設 1 年」，導師問「B 之下怎麼建永久連結」→ 答「沒有辦法」→ 改選 A；理由句「保護下游值域，不是連結壽命」，導師補「上限的值由產品決定」）；`ZonedDateTime.now(clock).plusYears(1)` UTC（學習者問「2/29 不就虧一天」→ scratchpad 實測表：日曆年天數 ≥ 365）；包含上限；自訂 constraint＋`ClockProvider`（不選 service＋`Clock`）。
  下一步 Step 4：介紹 `ConstraintValidatorContext.getClockProvider()` 與 `Validation.byDefaultProvider().configure().clockProvider(...)`（學習者的 `CreateUrlRequestValidationTest` 目前用 `buildDefaultValidatorFactory()`）——給範本前先在 scratchpad 實作並跑過；整合測試的 detail 斷言要補。
  Step 4 完成（2026-11-29）。4a：3 個單元測試（UTC 時鐘剛好 1 年／多 1 秒；台北時鐘＋UTC 算），1 紅。**導師失誤：**預告「21 個測試」——照抄 scratchpad 裡 Gradle 印的總數，實際 13＋3＝16（學習者輸出抓到，已更正）。4b：學習者的 annotation 漏了 `@Target`／`@Retention`（導師範本只寫「複製 MaxUrlLength 改三處」，沒把這兩行寫進程式碼）→ 預設 `CLASS` retention → 驗證靜默失效、3 紅；問「哪一行、為何不報錯」學習者答「我不知道，直接給答案」→ 給推論＋三時間點表。預測題「預設 ClockProvider 的時區」答 A（UTC，錯；實為 JVM 預設 `Asia/Taipei`，scratchpad 印出）。4c 改壞實驗：① 只紅 UTC 測試；② **導師預測錯**：UTC 測試的值 `2029-02-28T17:00Z` 剛好等於上限，也跟著紅 → 學習者選 A 改成 `12:00`，之後一個測試只對應一個原因。`check` 綠（導師重跑）；邊界追問「`+08:00` 同一刻會不會通過」答對。新檔仍是 `AM`。下一步 Step 5：欄位×下游對照表（含 B-01 的 `RefreshRequest`／`LogoutRequest`、路徑上的 `{code}`）。
  Step 5 完成（2026-11-29）：對照表 9 列（CreateUrl ×3、Register ×2、Login ×2、refreshToken、路徑 `{code}`）；`Register.email` 單位題先答 B（錯）→ 130 emoji 填空表答對 → A。導師查證：spring-security-crypto 6.5.11 `matches(100 bytes)` 回 `false`、`encode` 丟 `IllegalArgumentException`（scratchpad）。最後一項驗收填空全對（email／password bytes／originalUrl header；機制＝欄位對照表）。**P4.6-02 全部 Step 完成**；decisions、traps（+2 條新地雷）、PROJECT-NOTES（Effort 表刪 P4.6-02、導師失誤、弱點）已更新；筆記補齊並拿掉「進行中」。待學習者：commit（三個新檔是 `AM` 空殼）、勾 checkbox；CLAUDE.md〈Input limits〉、README API 表要不要提 1 年上限——待問。
- **P4.6-03 已完成**（2026-11-29 – 12-01；2026-11-29 開課，跳過暖身；沒有教案，步驟由導師排：1 跨層狀態 → 2 演練機不封存進正式 repo → 3 下架紀錄放哪 → 4 學習者在新 arm64 VM 實跑＋計時 → 5 導師改兩份 deploy 文件、學習者審）。分工選 B。
  Step 1 完成：複選題「哪些不會跟著回到過去」答 ABCD（全對，E 正確排除）且 B、C 的後果答對；**導師題目措辭失誤**：B、C 的資料列其實有回到過去，停在現在的是資料庫外的決定 → 下一則更正成兩類表。「換 `JWT_SECRET` 會登出所有人」答「不成立」（對）但理由「refresh 驗的是 access token」錯 → 推論＋追蹤表更正（驗 SHA-256 查 `refresh_tokens`）。決策 refresh token 全撤（A）；順序題答 B（對，理由沒寫 → 導師補）。Step 1 時的下一步是 Step 2。
  **Step 2 完成（2026-11-29）：** 複選「演練機照大綱做會發生什麼」答 ABDE（正解 ABC）：**漏 C**（Healthchecks.io ping 網址分不出來源）、**誤選 D、E**（以為兩台 VM 之間互通；實際只共用外部服務，repo 是副本、`archive-push` 不倒灌）；A、B 後果沒寫 → 導師補。填空「共用的是 R2 和 Healthchecks.io」對，第三格「不要拿到能寫正式 repo 的 token」只擋 A、B → 導師擴成「token 和 ping 網址都算」。決策 B（臨時 bucket＋check）。學習者問「要幾把臨時 token」→ 導師答 1 把＋2 個 ping 網址，**並更正自己上一則的疏漏**：bucket 名稱也寫死在 `daily-backup.sh`，只改 compose override 跑不通。寫死的處理選 A（讀變數＋預設），理由沒寫 → 導師補。兩個檔案學習者要求導師寫（只限這次），逐行審後 OK。細節見 `decisions.md`。
  **未 commit**：`docker-compose.prod.yaml`、`ops/backup/daily-backup.sh`（正式 VM 尚未同步）。
  **留給 Step 4／5**：`docker-compose.prod.yaml` 把 `APP_REGISTRATION_ENABLED` 寫死成 `"false"` → 在演練機跑 `scripts/smoke.sh` 第 1 步一定 403，任務的完成條件「smoke.sh 通過」要先想辦法（尚未和學習者討論）；`docs/deploy.md` 的 `lsd vault:url-shortener-vault`、Restore 規則要補「演練機不持有正式站的寫入 token、ping 網址」；大綱第 1 步的 `JWT_SECRET` 說法、跨層三步驟（推序列、撤 token、`FLUSHDB`）。Step 2 時的下一步是 Step 3。
  **Step 3 完成（2026-11-29）：** 三件事（14:20 SQL 下架、14:30 owner `DELETE`、14:40 停權）VM 不見時紀錄在哪：答「D 和 E，log 沒備份會不見」——理由對、沒逐項對應 → 導師對應（14:20 D 只有檢舉 email、14:30 E、14:40 E）。插曲：學習者問 C 要什麼服務（ELK？Loki？）→ 導師：放在同一台 VM 等於沒做；**`psql` 的動作不經過 app，C 蓋不到 14:20／14:40**。選 A（密碼管理器筆記），「為什麼不是 B」沒寫 → 導師補。寫入順序題學習者提議「A、B 合在一起」→ 導師確認是 WAL 的做法、追問 done 標記的用處，答 B（不改變還原後的動作，因為整份重做是冪等的）對 → 導師補「還原點之後標 done 的正是被撤銷的」。細節見 `decisions.md`。
  Step 3 時的下一步是 Step 4（演練）；先處理了 smoke 403 → 選 A（演練專用 override），理由沒寫 → 導師補。順序改成 4a 導師寫 `deploy.md` → 4b 學習者演練 → 5 修差異（學習者同意）。
  **Step 4a 完成（2026-11-29，未 commit）：** 〈Restore production〉改寫成 10 步＋演練後清理（英文，標 not rehearsed；zh-TW 留到 Step 5）。導師實驗（本機 posix repo，臨時容器，已清掉）：`restore_command` 不帶 repo 選項 → recovery 改在 `pg-recover`；`archive_mode=off` 會靜默漏掉 `.history`（**導師先說「WAL 永遠不會封存」是推論、沒實測，補實驗後更正**）；passphrase 錯時 `restore` 只說 `no backup set found`。學習者答題：`archive_mode=off` 的後果選 C（pgBackRest 拒絕）錯 → 實驗結果＋推論；「為什麼先 `info`」第一次答不知道 → 縮成選項，選 B——**導師的題目前提沒先驗證**（錯的 passphrase 下 volume 是空的，B 只在中途斷線成立）→ 實驗後更正、說明真正理由（錯誤訊息準確、先看到還原點）；「已停用的短碼回 302」選 C 對（導師補：用 `is_active` 分辨，寫進第 9 步）。學習者自己提出 GHCR token 應該存進密碼管理器 → 決策 B（見 decisions）。審查三段都無修改。
  **待做（學習者）：** ①正式 VM 換 GHCR token（新開 PAT → VM `docker login` → 存進密碼管理器 → 刪舊的），在演練之前做；②Step 4b：開新 arm64 VM 照〈Restore production〉演練、每步記 UTC 時間、記下每個和文件不同的地方。
  **GHCR token（2026-11-30）：** 新 classic PAT（只有 `read:packages`），到期 **2027-02-28**（90 天）。學習者問 `--password-stdin` → 導師：手動登入不帶密碼、等提示貼上即可，`echo … | --password-stdin` 反而進 history。Step 5 要把 `deploy.md` 到期表的 "about 2027-05-07" 改成 2027-02-28。
  **Step 4b 準備（2026-11-30）：** 下架紀錄筆記原本不存在 → 學習者建了空的（〈You need〉沒列它＝差異 #1）。選 B 做測試下架（見 decisions）；學習者忘了舊帳號 → 選 B 用 `psql` 找回＋換 hash。`rehearsal-takedown-1` 下架完成 **2026-11-29T17:22:37Z**（`410`），演練最早 18:23Z 之後開始。`DEL` 印 `0`：學習者沒打那次 `302`，所以 cache 本來就沒有（學習者自己指出）。**導師失誤：**預測 `DEL` 印 `2`——忘了 key 是「使用者請求的 code」，只打 alias 只會有 1 個 key；下一則更正。
  **留給 Step 5：** `deploy.zh-TW.md` 同步；兩段下架 runbook 加「先寫一行（意圖）、做完補 done」；〈Restore〉規則表補「演練機不持有正式站的寫入 token、ping 網址」；`lsd vault:url-shortener-vault`；〈Known gaps〉的 "Production restore not rehearsed"；正式 VM 同步 `docker-compose.prod.yaml`、`daily-backup.sh`；`.env` 表格說 `DB_NAME`/`DB_USER` 是 `openssl rand` 產生，和 side container 的 `urlshortener` 矛盾，演練時確認。
  **Step 4b 完成（2026-11-30，收尾清理完成：VM＋volume、security group、兩個臨時 bucket（先在 VM 用 rclone `delete` 清空，R2 刪除沒被拒絕＝確實清空）、臨時 token、兩個臨時 check）：** 新 arm64 VM，14:47 → 15:48:59 UTC，**RTO 約 62 分鐘**（第 1–3 步 29、第 4 步 9、第 5 步 13（版本不符繞路）、第 6–10 步 10）；smoke（版本對應副本）7× ok、`rehearsal-takedown-1` 410、臨時備份＋vault 複製成功、兩個臨時 check 綠。還原點：WAL `…59`（`redo done at 0/59000148`），`urls` 最新 11-29 17:18:53、`click_events` 最新 11-16（11-29 20:00 備份後正式站無寫入）。序列 2 → 10002。
  **最大發現：正式站跑 app `sha-10f322b`、PostgreSQL `sha-6432984`（`deploy-history.log` 最後一行 2026-11-12），`main` 已是 `abfb962`——B-01（無 `refresh_tokens`）、P4.6-01/02 等都沒上線。** 學習者照 Actions Summary 填了最新 tag → 第 5 步才發現。決策：版本用正式站的（選 A，理由學習者寫「驗正式站真正在跑的版本」→ 導師補：還原和升版混在一起分不出錯在哪）；PostgreSQL image 不重做還原（選 B：14 層底層 digest 相同、只有我們的 `RUN` 層不同，PG 16.15／glibc 2.41 相同；學習者理由「規則目的是防 glibc 不同」）；smoke 用 `sed` 產生的 `smoke-10f322b.sh`（選 B）。
  **差異清單（Step 5 改文件用）：** ①〈You need〉沒列下架紀錄筆記；②第 1 步沒提 Credit Standard（t4g 預設 Unlimited）；③`nano … && chmod` 沒存檔不留檔、無錯誤 → 先 `install -m 600 /dev/null`；④heredoc 貼上吃掉行首空白 → override 改 flow style 一行；⑤沒寫哪個檔放哪把 token（臨時 token 進了 `restore.env` → 403 AccessDenied）；⑥`IMG` 可從 `.env` 組；⑦**VM 不見時「看 Summary」給的是最新建置、不是部署中的版本 → 部署版本要存在 VM 以外**；⑧同 Dockerfile 不同 image 的判斷法（比 `RootFS.Layers`＋版本）；⑨`.env` 檢查要驗值的格式（vim 把 `DB_NAME` 接到 digest 尾巴，名稱數和 `config` 都過）；⑩第 6 步的 `refresh_tokens` 依部署版本而定；⑪第 9 步 smoke 要對應部署版本（`10f322b` 沒有 `smoke.sh`）；⑫演練的第 9 步也要 410 檢查；⑬第 10 步健康檢查要手動 `start` 才會綠；⑭`restore` 的 `WARN: unknown group 'root'`（推論無害，未實測）；⑮沒有交易被重放時不會印 `last completed transaction` → 用 `max(created_at)` 估還原點；⑯timeline 2 從 `5A` 開始、沒有 `…20…59`（機制未查，無遺失：無 `.ready`、無封存錯誤）。
  **導師失誤：** 預告容器名 `url-shortener-postgres-1`（實為 `container_name: postgres_db`，沒先讀 compose）；預告層數 15 → `wc -l` 16，又猜「空層」——實為自己的 `layers`（`println`＋inspect 換行）多一個空行；預告 `last completed transaction` 會出現；`.env` 檢查點只驗名稱；預期 timeline 2 從 `59` 開始；疑 nginx 重啟（實為沒有 healthcheck、最後才啟動）。
  **Step 4b 時的下一步：** Step 5：決定「部署版本存在哪」與「正式站要不要先升到 `main`」，改 `deploy.md`／`deploy.zh-TW.md`（差異清單＋先前留給 Step 5 的項目）。
  **Step 5a／5b 完成（2026-12-01，未 commit）：** 決策（見 decisions）：版本記在 git（B，GitOps）→ `docker-compose.versions.yaml` override；正式站先升到 `main`、不重做演練（A）；CI Summary 印整行 `image:`（A）；部署 PR 流程（A）。學習者三個決策都沒寫理由 → 導師補。導師寫、學習者逐行審（授權只限這幾個檔）：`docker-compose.versions.yaml`（新，值＝正式站現況 `10f322b`／`6432984`）、`docker-compose.prod.yaml` 兩行 `image: !reset null`、`ci.yml`／`postgres-image.yml` 的 *Deploy values*、`deploy.md`＋`deploy.zh-TW.md`（〈The VM〉、〈Deploy〉6 步、〈Roll back〉先 VM 後 PR、新增〈Switch … (once)〉4 步、〈Restore production〉照 16 條差異改寫、PG image 更新、`lsd target:`、下架兩段「先寫一行」、GHCR 到期 2027-02-28、Known gaps；兩份行號一一對應）。導師查證（scratchpad，Compose v5.6.0）：`.env` 裡的 `COMPOSE_ENV_FILES` 不生效；`COMPOSE_FILE` 三檔合併、少 versions 檔 → `neither an image nor a build context`；切換中間態（舊 prod＋versions）`config --images` 不變；`main` ruleset：只能 PR、merge、`test`＋`smoke` 必過。
  **待做（學習者，5c）：** commit → PR → 合併 → 照〈Switch … (once)〉切換（同版本）→ 部署 PR 把 `app:` 換成合併後 `image` job 的那行 → 部署並驗收。合併會因 `postgres-image.yml` 改動另建一個 PostgreSQL image，Dockerfile 沒變，不用部署。**留給 5d：** 刪〈Switch … (once)〉、CLAUDE.md 的 Deployment 段仍寫 `IMAGE_TAG`／`deploy-history.log`（改 CLAUDE.md 要學習者同意）、筆記補齊、checkbox。
  **Step 5c 完成（2026-12-01）：** PR #27（導師代開，學習者要求、只限那次）合併 `6e6df29`；新 Summary 格式在 CI 上印出整行 `image:`。正式 VM 照〈Switch … (once)〉切換：兩次 `config --images` 相同、`up` 無 Recreated、刪掉四個 `*_IMAGE_*` 後 `config` ok。部署 PR #28（`chore(deploy): app sha-6e6df29`，學習者 push、導師代開）：`origin/main..dev` 只有一個 commit、diff 只有 `app:` 一行；合併後先手動備份、`pull`＋`up`，V5 建出 `refresh_tokens`；外部驗收 readyz UP、`/hello` 302、`rehearsal-takedown-1` 410、register 403。**正式站＝`main`**（B-01、P4.5-06、P4.6-01、P4.6-02 上線）。
  **Step 5d（2026-12-01）：** 刪掉兩份文件的〈Switch … (once)〉；`CLAUDE.md` 的 Deployment／Backups 段改成 versions 檔＋部署 PR（學習者同意）；筆記補齊（§6 GitOps、名詞表、關聯圖、下一步、附錄），拿掉「進行中」；traps：舊 §F2 條目劃掉，新增「最新 image ≠ 正式站版本」、`.env` 的 `COMPOSE_ENV_FILES` 不生效、`RootFS.Layers` 尾巴空行；`PROJECT-NOTES` Effort 表刪 P4.6-03。checkbox 由學習者勾。待查：timeline 2 為何從 `…5A` 開始（筆記 §8 思考題）。
- **2026-12-01 增量審查（B-01 與 Phase 4.6 之後；學習者跑 `/phase-review`，P4.6-03 演練完成但 checkbox 未勾）：** `docs/code-review-2026-12-01.md`，5 個 findings（🟠×2、🟡×3）＋其他觀察。`./gradlew check` 270 個測試全綠（`ff90e6b`）。
  同一天先由 Sonnet 5.5 跑一版（4 個 findings，未 commit），學習者換 Opus 5.5 要求重做 → 重做版取代它：舊的四個都重新驗證成立，補讀舊版跳過的 redirect／cache／click／測試基底，多找到一個 🟠（新 F1）。
  **F1（最優先）：** nginx、redis、rclone 三個第三方 image 是浮動或可重推的 tag，不在 `docker-compose.versions.yaml`、Dependabot 不讀 compose 檔、runbook 只 `pull app`／`postgres` → VM 上凍住（對外的 nginx 收不到修補）、CI 與還原拿最新、退不回去。
  **F2：** `logout` 的 `revokeFamily` 與同時進行的 `refresh` 重疊時漏掉剛插入的新 token（READ COMMITTED：被鎖的列重新檢查、同時插入的列不在語句快照裡），拋棄式 PostgreSQL 16 兩個 session 實測重現；reuse 偵測那條路徑不會漏。
  F3 reuse 偵測觸發時沒有 log；F4 `deploy.md:289` 的 restore token「絕不放到 VM」與步驟（`/dev/shm`）矛盾；F5 `CLAUDE.md`／`decisions.md`／B-15／`implicit-state-machines.md` 還在描述 `IMAGE_TAG`／`deploy-history.log`。
  新任務：**Phase 4.7**（P4.7-01、P4.7-02 xhigh、P4.7-03、P4.7-04）；建議順序 P4.7-04 → 勾 P4.6-03 → P4.7-01 → P4.7-02 → P4.7-03。已改 `decisions.md`（一處）、`analysis.md` B-15；**`CLAUDE.md` 沒動**（Step 5d 本來就排了這一段，要學習者同意；提案文字在報告 F5）。
  實驗（都在拋棄式容器，已刪；4 個匿名 volume 一併刪除）：F2 的兩條 SQL 重疊、300 萬筆點擊的 `COUNT(*)`（約 85 ms）。沒有對正式站送請求、沒有登入 VM。
  **合併 `dev`（2026-12-01）：** 審查分支開在 `ff90e6b`，沒看到 `dev` 的 `18cd23e`（Step 5c／5d）。合併時解 3 個衝突（`PROJECT-NOTES` Effort 表、本檔、`traps.md`），並更新：`deploy.md` 行號（刪〈Switch … (once)〉後 289 → 248 等）、P4.6-03 已由學習者勾選 → 拿掉「勾 P4.6-03 前先做 P4.7-04」、F5 的 `CLAUDE.md` 五處提案已做三處；剩下兩處（Backups 段的還原步驟、latest 審查指標）學習者同意，由導師改。合併回 `dev`（本機，學習者要求）。
- **交接（2026-12-01）：實作順序學習者同意導師建議：P4.7-04 → P4.7-01 → P4.7-02 → P4.7-03 → B-21 → B-19 → B-03**（學習者回「看起來不錯」，沒寫理由 → 導師的理由：Phase 4.7 照審查建議，P4.7-04 是文件小修當暖身、P4.7-01 對外的 nginx 暴露時間沒有上限；B-21 排在 B-19 前，因為 3.5 已無 OSS 修補而 B-19 讓陌生人能寫入，且 B-19 的核心 `AuthorizationManager` 在 Security 7 的寫法未查證（教案 §9），先遷移只寫一次；代價是 B-21 很大，B-19 晚很久才開始）。
  B-19 教案同日依 `d36ecab` 更新（8 處過時；E2 重跑變 401，T1 改寫、新增 T12）。B-03 開課前先決定「為什麼要刪」：直接刪 `urls` 列會釋放 alias／short code 字串（P3.5-01 命名空間不變式）、cascade 掉 `click_events`、410 變 404；導師傾向和 B-23 一起設計、做法 A（刪列＋`retired_codes` 保留表，即提前做 P3.5-01 方案 B），未定案。`analysis.md` 的 Suggested order 那行（B-19 在 Must、B-21 在 Optional）沒改，要改由學習者決定。
- **P4.7-04（2026-12-02，跳過暖身，分工選 B：導師起草、學習者逐段審）：** 改 `docs/deploy.md`／`deploy.zh-TW.md` 第 248 行（規則：token 不進 `.env`、不寫進硬碟，只在還原期間放 `/dev/shm/restore.env`，結束時刪；理由：寫進硬碟會跟著快照留得比還原久，而它不會到期）與第 586 行（restore token 輪替＝建新的 → 換密碼管理器 → 刪舊的，不經 `.env`）；`docs/implicit-state-machines.md` 檔頭加「更新」行、§10 加有日期的註記（縫隙部分關閉，第三方 image → P4.7-01；**學習者拍板 B：原文不動加註，理由「這份是有日期的快照」**）。`decisions.md` B-15 升級條件的 `IMAGE_DIGEST` 字樣導師順手改掉。
  答錯的點：`/dev/shm` 檔案進硬碟快照答「有」（②③）；`/dev/shm` 保證「會被系統刪除」（只對一半）；輪替後的新 token 放 `/dev/shm`（應是密碼管理器）；`rg` 漏搜隱藏資料夾答「我不知道」；歷史／現況四筆判對一筆。答對：B（結束時刪檔）並自己寫出 A、C 的理由（C 的理由導師補「災難當天要能用」）；`CLAUDE.md:69` 兩問判斷；B-15 情境的 `rg --hidden` 指令。口頭驗收兩題學習者要求導師代答。
  待確認：VM 有沒有 swap（`swapon --show`；導師沒連 VM）。驗收：`grep` 無輸出、689／689 行、45／45 heading。checkbox 由學習者勾。
- **P4.7-01 已完成（2026-12-02，一堂課，跳過暖身，分工選 B：導師起草、學習者逐段審）：** Step 1／5（`pull_policy: missing`）兩題答對並寫出理由。Step 2／5 定案（見 `decisions.md`「第三方 image 的版本放哪」）：nginx、redis 釘 base、rclone 移到 `versions.yaml`；兩題都沒寫理由（導師補）；學習者抓到導師選項表只寫了 A 的檔案數（B 也分散，兩個檔）→ 導師失誤：比較選項時，同一個代價要在每個選項都寫出來。Step 3 草稿完成（導師寫、學習者審 compose 的 diff 回 OK）：3a tag 精度選 B（理由自己寫對）、3b 先釘 VM 現況選 A（VM 三個 digest 經 Docker Hub 核對＝`nginx:1.30.8-alpine`、`redis:7.4.12-alpine`、`rclone:1.75.2`，都是最新 → 這次 commit 不改變正式站；推論 11-30 不帶服務名的 `pull` 已經把 F1 後果 #2 演過一次）、3c nginx 留 stable 選 A（理由沒寫）。學習者貼的 VM 指令因斷行讓 `grep` 報錯（不影響結果）。`dependabot.yml` 學習者審過回 OK → Step 3 完成。Step 4 完成（導師寫、學習者審回 OK）：`deploy.md`／`deploy.zh-TW.md` 新段落〈Update nginx, Redis or rclone〉＋到期日 nginx 1.32 列＋四處「兩個 image」改寫；「不帶服務名的 `pull` 會怎樣」答對 B（釘了 digest 之後無害，風險只剩檔案本身 → 只從 `main` 複製）。學習者同意導師改 `README.md:62`／`README.zh-TW.md:62`（退版不再是 `.env` 兩行）與 `CLAUDE.md` Deployment 段（第三方 image 釘選規則）。實測：`config --images` 不加 `--profile backup` 會漏 `vault-copy`；指名 `pull` profile 服務不需要 `--profile`；`imagetools inspect` 第一行 `Digest:` ＝ VM 上的 index digest。Step 5a–5c 完成：本機 `smoke.sh` 10/10（第一次 refresh 404——導師的檢查點漏了 `--build`，本機 app image 是 11-17 的、早於 B-01）；學習者 commit `a344304`、`ea64b32`、`cf2b8bf`，PR #29 由導師開（學習者要求）、學習者合併（2026-12-02，`test`／`smoke` 綠，GitHub 的 `dependabot.yml` 檢查綠；同時帶進 #26 Gradle 升級，新 app image 未部署）；VM 同步三個 compose 檔後 `config --images | grep -v @sha256:` 無輸出、`up` 沒有重建任何容器 → 驗收第 1 條通過。下一步：5d 等 Dependabot 的第一個 `docker-compose` PR（預期 rclone 1.76.0；nginx/redis 要等新 patch）走一次 PR → smoke → 部署 → 驗證；然後口頭驗收第 4 條、補齊筆記、traps.md 的 P4.7-01 條目改成已修。
  **5d 與驗收（2026-12-02）：** Dependabot 設定進 `main` 後自動跑出 PR #30（rclone 1.75.2 → 1.76.0，只改 `versions.yaml` 的 `vault-copy` 行 → `san-zero/*` ignore 有效；GitHub 的 Dependabot 頁把這段設定顯示成 `docker-compose.prod.yaml`——三個檔依字母排第一，學習者問要不要點它）；學習者合併 #30，導師教 `gh pr create`／`checks --watch`／`merge --merge`，學習者開並合併 #31（只有兩個 commit、一個檔）；VM `scp` → `pull vault-copy` → 手動備份成功（vault 快照 `20261202T141415Z`）→ 驗收第 2 條通過（rclone 路徑；nginx／redis 的「smoke 跑新版」等下一個 patch）。第 4 條口頭驗收學習者請導師代答；確認題「`1.30-alpine@<同一 digest>`」答 C（現在就壞）錯 → 追蹤表後答對「現在測不出來因為拉到同一個 digest」。導師失誤：5a 檢查點漏 `--build`（本機 app image 早於 B-01 → refresh 404）；Step 2 選項表只寫了 A 的檔案數。checkbox 由學習者勾。
- **P4.7-02 已完成**（2026-12-02 – 12-03；2026-12-02 開課，跳過暖身；沒有教案，步驟由導師排：1 UPDATE 看得到哪些列 → 2 reuse 偵測為什麼「大多時候」安全 → 3 決策：先鎖哪幾列 → 4 紅燈測試（`TransactionTemplate`＋`CountDownLatch`，等 `pg_stat_activity` 出現鎖等待才放行 T1）→ 5 實作、註解、驗收；筆記草稿 `docs/learning/P4.7-02-logout-refresh-race.md`）。
  開課前導師在拋棄式 PostgreSQL 16.15 實測 S1–S10（腳本在當時的 scratchpad，未保留）：重現審查的 bug；「鎖出示的那一列」只補同一張；**出示同 family 較舊的 token 時 logout 與 reuse 偵測都會漏**（審查漏寫，已改 `traps.md`）；鎖 family 還有效的列兩種都補；剩下「鎖完到 UPDATE 之間又被換新」的縫要人為拉長間隔才重現。
  Step 1、2 完成：三題選擇題全對（UPDATE 只看語句開始時已 commit 的列、被鎖的列醒來用最新版本重新檢查；8 條執行緒 7 條回 0 列；reuse 偵測安全是因為撤銷是 T1 commit 之後的新語句；舊 token 的情況 `markUsed` 不等、C 漏掉）。理由欄兩次沒寫（導師補：為什麼不是 C＝REPEATABLE READ 才報錯），第三、四題理由自己寫對（「commit 之後」「快照裡沒有 C」）。Step 3 完成：選方案 2（鎖 family 現在有效的那張），理由「方案 1 會漏掉新的 token」；不選方案 3 的理由沒寫（導師補）。**導師失誤：決策表把方案和 token 都叫 A／B／C，學習者兩次「看不懂」** → 方案改編號 1／2／3＋逐步追蹤表一次就懂（填空答對「現在有效的 token 被小偷鎖住，要等小偷 commit」）。追問「鎖完清單是空的就 return」答對 B，填空「用來等待，不是用來查有效 token」。Step 4 完成（2026-12-03）：「怎麼讓 T1 停在 commit 前」答「我不知道」→ 縮成 REQUIRED 加入外層交易的二選一答對；「怎麼知道 T2 卡在鎖上」選 C（`pg_stat_activity`）理由沒寫（導師補：countDown 在呼叫前只證明快要呼叫）；介紹 `TransactionTemplate`、`pg_stat_activity` 後兩題確認題全對。學習者主動要求把 a／b／c 改名（`presented`／`older`／`current`／`issuedByConcurrentRefresh`），並要求導師替 helper `refreshWhileHeldOpen` 加註解（只加註解，四處）。學習者寫的 `ILIKE '%refresh_token%'`（單數，子字串仍符合）。導師重跑：`18 tests completed, 3 failed`，3 個新測試 `Status expected:<401> but was:<200>`，spotlessCheck 綠。**導師失誤：說「工作區的改動會跟著切到 dev」——`728b009` 改過 session-log／traps，dev 沒有它 → `git switch` 拒絕；改用 `git fetch . main:dev` 快轉後再切。** Step 5 完成（2026-12-03）：`@Lock` 確認題「拿掉 `@Transactional` 鎖何時放」答 A（`logout` 結束時）錯 → 導師副本實測：Hibernate 丟 `TransactionRequiredException`、500（比原理上的「排完隊就放」更好：會報錯）。port 回傳型別先選 `List`、再「我不知道」→ 推論＋逐步表；學習者追問「兩種都可能鎖不到東西？」「鎖到東西時沒回傳值沒問題？」「為什麼 Java 不用拿著列？」「正常流程是鎖、改、寫回？」（四個好問題，用三種情況表、交易時間線、read-modify-write 對照表回答）→ 拍板 `void`。學習者照範本實作（private `revokeFamily` 兩個入口共用；port 多一個沒用到的 `List` import，spotless 刪掉），要求導師替 private `revokeFamily` 寫註解（三行）。驗收：導師確認 `RefreshTokenIntegrationTest` 13/0、`check` 綠（273 測試 0 失敗）、`git status` 只有預期檔案；口頭驗收兩題學習者請導師代答，確認題（修好後是哪一行讓 reuse 偵測等待）答對 B `lockValidTokens`。筆記 `P4.7-02-logout-refresh-race.md` 完成。checkbox 由學習者勾。學習者同意導師在 `CLAUDE.md` Refresh tokens 段加一句不變式（撤銷整個 family 一律經過 private `revokeFamily`、先 `lockValidTokens`、port 回傳 `void`）；`analysis.md` 任務原文保留不改。
- **P4.7-03 已完成**（2026-12-03，一堂課，跳過暖身；沒有教案，步驟由導師排：1 動作 vs 訊號 → 2 記在哪一行、哪些欄位 → 3 為什麼過期／未知不記 → 4 寫法＋欄位名契約 → 5 測試（重放 1 行、其他 0 行、改壞實驗）→ 6 文件；筆記 `docs/learning/P4.7-03-reuse-detection-log.md`；commit 待學習者做）。
  答題：Step 1 選 B（撤銷之後做不到的是「知道次數、分辨誤報」）、Step 2 選 ②（理由自己寫對：「① 還沒確認是重放」）、Step 3 選 B、確認題（`ClickService` 加 `requestId` key → 整行消失）選 B。**六個選擇／決策題只有 Step 2 寫了理由**，其餘導師補；學習者反問「為什麼不放 ③？放 ④ 可以嗎？」→ 呼叫圖（`logout` 也呼叫 `revokeFamily`）＋「三種失敗同一個例外」一次就懂。欄位題只答 `userId`（理由對：用 id 查、不放 PII），其他欄位導師給表。口頭驗收兩題請導師代答，確認題對。
  實作：學習者照範本寫，key 打成 `"family"`（導師讀 JSON 抓到，順勢帶出「欄位名是契約」的決策題）。rename 時兩個選項仍勾著 → `CLAUDE.md`、`traps.md`（現況，保留）與 `docs/code-review-2026-12-01.md`（歷史，`git restore`）被改；第一次 `spotlessApply` 後 IntelliJ 把未存的舊內容寫回 → `spotlessCheck` 紅；174 的新名多一個底線。改壞實驗沒先寫預測就跑（3 紅 1 綠，導師補追蹤表）。學習者要求導師在 `familyUserId` 那行加註解（只限那一次，已加）。
  **Step 6 導師發現（scratch stack 驗證 runbook 指令時）：** 重放請求帶有效 access token → MDC 已有呼叫者 `userId` → 同名 `addKeyValue` 讓 Boot JSON writer 丟例外、整行 WARN 消失（traps 🔴）。學習者選 `familyUserId`（「先選 1」），紅燈測試先寫（修前 `Expected size: 1 but was: 0`）再改 key → 14 綠；`./gradlew check` 導師重跑通過。
  **導師失誤：** ① Step 4 的範本用了 `userId` 當 key，沒先查 MDC 已有哪些 key（P3-04 ⑦ 就在 `decisions.md`）——要不是 Step 6 實跑文件指令時順手測「帶 access token」，會帶著靜默漏洞驗收。**給 log 範本前先查 MDC 的 key。** ② scratch stack 只拿掉 `container_name`、改了 port，沒改 `image:` 名稱 → build 覆寫了學習者本機的 `url-shortener:dev`、`url-shortener-postgres:dev` 標籤（內容＝學習者當時的工作區，已告知）。**scratch compose project 要連 `image:` 一起改名。**（兩條都未寫進 `SKILL.md`。）
- **B-21 已完成**（2026-12-04，一天；開課，跳過暖身；沒有教案，步驟由導師排：1 讀 migration guide、列影響 → 2 Boot 3.5.16 → 4.1.x → 3 修編譯與紅燈 → 4 Gradle 9、foojay 1.x、拿掉 `dependabot.yml` 的 major ignore → 5 部署）。分工：`backend/src` 學習者寫；`build.gradle.kts`、`settings.gradle.kts`、wrapper、`dependabot.yml` 選 B（導師起草、學習者逐段審）。
  開課時回顧 12/01 交接的待辦：P4.7 全部完成；未收：正式站仍是 `6e6df29`（#26、P4.7-02 未部署）、P4.7-03 三個 commit 未進 `main`、VM swap 未查、P4.7-01 驗收第 2 條 nginx／redis 部分等 patch、`analysis.md:335` Suggested order 與 12/01 順序不一致（學習者決定）。
  **Step 1 完成（2026-12-04）：** 影響清單：① Jackson 3 套件改名（production 2 檔、測試 7 檔）② `EndpointRequest` 搬家（`SecurityConfig`）③ Flyway 改用 starter（traps 🔴）④ starter 改名、MockMvc／`TestRestTemplate` 測試設定 ⑤ Security 7、Hibernate 7、Testcontainers 2 未知。導師在 scratchpad 副本（`boot4/`，4.1.3＋springdoc 3.2.1）跑 `compileJava`：失敗只在三個檔（兩個 Jackson、`SecurityConfig` 的 `EndpointRequest`）；副本下載的 Boot 4.1.3 jar 進了學習者的 Gradle 快取（已告知）。答題：「只改版本號會怎樣」選 A（編譯失敗）對，但題目沒把 Flyway 隔開（**導師失誤：預測題要先隔離要測的變因**）；隔離後選 1（測試紅、正式站照常）理由對；「V6 加欄位」答 1（V6 照常執行）錯 → 啟動步驟表＋填空答對；「哪個 migration 會被靜默跳過」答「我不知道」→ 缺的事實是 `validate` 不檢查 index，直接給答案＋三列表；學習者要求「db 的問題重新說一次」→ 不用表格、用敘事＋一張啟動流程圖重講，填空答對（理由兩格都對）。下一步：Step 2，導師起草 `build.gradle.kts`（4.1.3、springdoc 3.2.x、`starter-flyway`、`starter-webmvc`、test starters），學習者逐段審。
  **Step 2 完成（2026-12-04）：** 導師在 `feat/boot-4` 改 `build.gradle.kts`（未 commit；建議等 Step 3 編譯通過再一起 commit，避免歷史裡有編譯不過的 commit），學習者分兩段審回 OK。springdoc 決策（`decisions.md` ⑤）：學習者先「看不懂」→ 補「現在是 2.10.1、2.x 只支援 Boot 3」＋依賴圖＋iOS 比喻後答對 3.1.1、理由自己寫對。`starter-security-test` 的理由由導師查 4.1.3 jar 得到：Security 加進 MockMvc 測試的 `AutoConfigureMockMvc.imports` 在 `spring-boot-security-test` 裡（4 個 `@WebMvcTest` 都 `addFilters = false`，少了它多半仍綠＝不知情地改變測試環境）。
  **Step 3 進行中：** 3a `compileJava` 只剩 `SecurityConfig`（`EndpointRequest` → `org.springframework.boot.security.autoconfigure.actuate.web.servlet`，學習者改、導師重跑 `compileJava` 綠）。Jackson 的編譯錯誤消失：springdoc 3.1.1 → swagger-core-jakarta 2.2.55 → Jackson 2 在 compile classpath。預測題「Jackson 2 `ObjectMapper` 注入會怎樣」答 2（啟動失敗）對、沒寫理由（導師補：注入看型別、`spring-boot-jackson2` 不在 classpath）。**導師失誤：springdoc 決策時只查 Jackson 3 的降版就說 3.1.1「只有升版」**——完整比較後結論不變，已揭露並更正 `decisions.md` ⑤。**比較依賴版本時，列出整個 classpath 的所有降版，不只看一個函式庫。**
  3a 之後順序改成 3c 修測試 import → 3d ArchUnit 紅 → 3e Jackson 遷移（規則要測試能編譯才跑得起來）。3c：四種搬家（`AutoConfigureMockMvc` 15、`WebMvcTest` 4、`TestRestTemplate` 5、`ClientHttpRequestFactorySettings.Redirects` → `HttpRedirects` 3）＋導師在 `build.gradle.kts` 加 `starter-restclient-test`（`HttpRedirects` 在 `spring-boot-http-client`）；學習者用 IntelliJ Replace in Files，`compileTestJava` 0 錯；檢查點漏了 `spotlessCheck`（import 排序，7 檔）→ 導師重跑發現，學習者 `spotlessApply`。3d：學習者加 `production_code_uses_jackson3_only`（選 1，沒寫理由，導師補），紅燈 6/1、9 次違規、只有兩個類別，與導師副本預測一致。
  **導師副本全套測試（兩個 production 檔＋四個測試改成 Jackson 3 後）：275 個測試 22 紅，兩個原因：** ① 14 個 `TestRestTemplate` bean 不存在（Boot 4 的 `@SpringBootTest` 不再提供，要加 `@AutoConfigureTestRestTemplate`：Actuator 6、RequestIdHeader 3、ValidationError 3、ForwardedHeaders 1、StructuredLogging 1）；② 8 個 `type` 不見了：**Spring 7 的 `ProblemDetail.type` 預設 `null`**（6.2 有 `BLANK_TYPE`；7.0.11 原始碼 Javadoc「By default, this is not set. According to the spec, when not present, the type is assumed to be "about:blank"」）→ JSON 少了 `"type"`（ProblemDetailResponseWriterTest 3、MissingAccount 3、SecurityRouting 1、GlobalExceptionHandlerTest 1）——公開契約變了，要學習者決策。mixin 正常（沒有 `properties`）；Redis、Flyway、structured logging 其餘綠。Jackson 3 事實（javap 3.1.8）：`JacksonException extends RuntimeException`；`JsonNode.fieldNames()` → `propertyNames()`；測試用 `JsonMapper.builder().addMixIn(ProblemDetail.class, ProblemDetailJacksonMixin.class).build()` 取代已標 removal 的 `Jackson2ObjectMapperBuilder`。
  3e：「`get()` 的 catch 刪掉會怎樣」答「我不知道」→ checked／unchecked 定義表後答對 2（編譯過、500）；學習者改兩個 production 檔（`toJson` 的 try/catch 拿掉），`compileTestJava` 剛好紅 4 檔。3f：4 個測試改 `JsonMapper.builder()`（Writer／RateLimitFilter 加 `addMixIn(ProblemDetail, ProblemDetailJacksonMixin)`）、`propertyNames()`；33 個 3 紅＝Writer 的 `type`，ArchUnit 轉綠。3g：`about:blank` 決策（`decisions.md` ⑥，選 1 沒寫理由）；學習者照範本改，**範本的兩行註解沒加**（提一次）。3h：5 個 `@AutoConfigureTestRestTemplate`。**導師重跑 `check`：275 測試 0 失敗、exit 0。** Dockerfile 用 `-Djarmode=tools … extract --layers`（4.1 移除的是 `layertools`，不受影響）。下一步：commit 程式碼 → 本機 `docker compose up -d --build --wait` ＋ `scripts/smoke.sh`（`test` 看不到 nginx／compose／環境變數）→ Step 4 Gradle 9。
  **Step 3 完成（2026-12-04）：** 學習者 commit `6c3a2b9`（30 檔，只有 `backend/`）。本機 `up -d --build --wait` exit 0（舊 volume、Flyway 12.4：`Successfully validated 5 migrations`、`Schema "public" is up to date`——同時證明 starter 讓 Flyway 有在跑）；`smoke.sh` 10/10 ok。下一步 Step 4：Gradle 9、foojay 1.x、`dependabot.yml`（拿掉 Boot／springdoc／Gradle／foojay 的 major ignore，加 springdoc minor ignore 到 Boot 4.2）。
  **Step 4 完成（2026-12-04）：** 導師在 scratchpad 副本先驗 Gradle 9.9.3（11/27 發布，`services.gradle.org/versions/current`）＋foojay 1.0.0：`check --warning-mode all` 綠，唯一的 Gradle 棄用是 `tasks.registering`（9.6 棄用、10 移除）→ 改 `tasks.register<Exec>`；`-Xlint:deprecation` 另有 4 個 Java 棄用（`org.springframework.lang.NonNull`、舊套件 `PostgreSQLContainer`、`JsonNode.asText()`），不影響建置，留到 Step 5 問。wrapper 跑兩次（第一次只改 properties）；`gradlew.bat` 86 行 diff 是真的內容變更（`--ignore-cr-at-eol` 同數、`check-attr` 仍 CRLF）。學習者審兩段回 OK。Dependabot 決策（`decisions.md` ⑦，選 1）：**導師原計畫只 ignore springdoc minor，沒想到 gradle group PR 會帶 Boot 4.2.0** → 開題前自己發現並說明。`deploy.md`／`deploy.zh-TW.md`〈Expiry dates〉加 Boot 4.1 一列。學習者 commit `0c15398`（Gradle）、`c73c492`（dependabot＋到期日）。待辦（Step 5）：README／README.zh-TW 第 7、9 行「Spring Boot 3.5」、`analysis.md:3`／`:201`「3.x」（學習者決定）、`CLAUDE.md` 提案（Spring 7 `type`、Flyway starter、Jackson 3＋ArchUnit、Dependabot minor ignore）。
  **Step 5a–5b（2026-12-04）：** 5a 棄用清理（`decisions.md` ⑧，選 A）：學習者改 6 行，`deprecated API` 提示 0、導師重跑 `check` exit 0，commit `98f8bb5`（導師第一則寫 `asText()` 3 行，`-Xlint` 完整清單是 4 行，已更正）。5b 分工選 B：導師改 README／README.zh-TW（3.5 → 4.1，各 2 處）與 `CLAUDE.md` 五處（Flyway starter、Jackson 3＋ArchUnit 新 bullet、Error contract 的 Spring 7 `type`＋`JsonMapper`、Deployment 的 Dependabot minor ignore），學習者審回 OK。`analysis.md:3`／`:201`「3.x」與 B-21 任務原文「先升 Gradle」未改（學習者決定）。
  **Step 5c 完成（2026-12-04）：** 學習者把 `feat/boot-4` 合回 `dev`（IntelliJ 快轉，`--no-ff` 沒生效，無害；導師預告「16 個 commit」算錯，實際 14）→ PR #33：`test`／`smoke` 綠（`gh pr checks --watch` 在 CI 登記前就結束，只看到 Dependabot 檢查 → 導師改用 `gh run watch`）→ 合併。**`main` 的 run #64 `test` 紅：P4.7-02 引入的偶發 deadlock**（traps 🔴，登記 **P4.7-05**，學習者選「rerun、照常部署」＝`decisions.md` ⑨）。導師 scratchpad：Boot 3.5 與 4 各 2/400、P4.7-02 之前 0/400；探針：deadlock 那輪 family 仍全撤銷。rerun 綠 → image `sha-9dcb0a1@sha256:a8219b5e…`。**合併 PR #33 時 GitHub 刪掉了 `dev`**（repo 的 `delete_branch_on_merge` 是 `true`；PR #32 時沒刪，原因未確認）→ 學習者 `push -u origin dev`、把設定改成 `false`、刪掉 `feat/boot-4`。部署 PR #34（只有 `versions.yaml`）→ VM：`Successfully validated 5 migrations`、`Started … in 13.0 seconds`；外部 `/readyz` UP、`/hello` 302、register 403。口頭驗收「哪個改動 CI 抓不到」先答 A（錯）→ 四列表後填對 C（Dependabot 的 minor ignore，只靠到期日清單）。checkbox 由學習者勾。`analysis.md` 的 B-21 原文（「先升 Gradle 再升 Boot」順序寫反）與 `:3`／`:201` 的「Spring Boot 3.x」沒改，學習者決定。
  Step 1 的決策：兩個決策定案（見 `decisions.md`「Boot 4 遷移的目標與部署時機」）。查證：endoflife.date（12/01 更新）4.2.0 已在 11/19 發布、4.1.3 為 4.1 最新；springdoc 3.2.1 用 4.2.0 建置、相容 4.1。學習者看不懂「先部署」的理由（回退目標）→ 時間線圖＋三列對照表後自己做選擇（選了另一邊，理由成立）。學習者追問 C 部署哪個版本 → 時間線一次就懂。決策題都寫了選擇的理由，沒寫「為什麼不選另外兩個」。
  **導師失誤：** 說 branch 問題只屬於選項 C——遷移期間（任何選項）`dev` 上有 Boot 4 就會卡住 Dependabot 的修補，C 只是拉長，下一則更正。② 說遷移要「好幾週」沒估算過 → 學習者問「遷移需要這麼久？」→ 數範圍（production Jackson 2 檔、測試 7 檔、MockMvc 整合測試 14 檔、`TestRestTemplate` 5 檔、`@MockBean` 0）後改估 3–6 堂課。
- **P4.7-05**（2026-12-04 開課，2026-12-06 完成，跳過暖身；沒有教案，步驟由導師排：1 改到 0 列的 UPDATE 會不會留下鎖 → 2 畫出循環、為什麼 P4.7-02 之前沒有 → 3 決策：怎麼改鎖的順序 → 4 紅燈測試（每次都 deadlock）→ 5 實作、驗收；筆記草稿 `docs/learning/P4.7-05-refresh-replay-deadlock.md`）。分工：交付物都在 `backend/src`，學習者寫。開課時學習者把 effort 從 xhigh 降到 high。
  開課前導師在拋棄式 PostgreSQL 16.15（容器 `p475-pg`，腳本 `scratchpad/p475/run.sh`）實測：S1 等過的 `markUsed` 回 0 仍握著 R；W commit 後才開始的不鎖不等。S2 現在的程式碼每次 deadlock（E 握 R 等 N、L 握 N 等 R），倖存者撤銷整個 family。S3「`revokeFamily` 只改還有效的列（加 `used_at IS NULL`）」不死結、N 被撤銷、R `revoked_at` 留 NULL。S4「整個 family `ORDER BY id` 先鎖」：family 有更舊的已用 token A 時仍 deadlock（E 的順序 R→A→N，L 的 A→R→N）；S4b 新登入的 family（只有 R）不死結——既有的並發測試抓不到這個錯誤修法。S5 P4.7-02 之前不死結。S6 S3 的修法下 P4.7-02 的 race（logout 交舊的 A、B 正在換新）仍補上（C 被撤銷）。
  **Step 1、2 完成：** 「等過的 UPDATE 0 有沒有鎖」答 A（錯，少知道「先鎖最新版本再重新檢查」這個事實）→ 一行推論＋步驟表；「W commit 後才開始的 L 有沒有鎖」答 A（錯，同一個事實的另一面：只鎖快照裡符合 WHERE 的列）→ 直接給答案＋對照表；學習者追問「會跟 E 互搶嗎？」（好問題，正好接 Step 2）。Step 2 填空三格全對；「P4.7-02 之前 L 撞上 R 時握著什麼」選 B 對，理由對（「L 先拿到 N 才去等 R」）。下一步：Step 3 決策（xhigh）。
  **Step 3 完成（2026-12-04）：** 3a 教科書修法（整個 family `ORDER BY id`）預測：E 的順序答 R→N→A（漏了 `ORDER BY id`）、L「我不知道」→ 給順序＋半填的追蹤表後自己填對「L 等 E 放 R、E 等 L 放 A，會死結」。學習者兩次要求重講（「拿鎖對我來說還是有點複雜」→ 三條規則＋「拿掉一個箭頭」；「從之前的決策開始講，角色用正常名稱」→ P4.7-02 回顧＋搶到的／排隊的／晚到的請求＋時間線），一次誤解「晚到的請求拿 N 去發請求」（token 值 vs 列鎖，對照圖後選對 B）。決策前追問四題（`revoked_at` 留空只在死結時？還有必要嗎？換新會改嗎？會被誤會成還能用嗎？）＋「另外兩個的優缺點」「一般後端選哪個」「升級條件記成哪個 Backlog」→ 拍板 **選 1**，沒寫理由，要求記錄欄位意義（`decisions.md`）；**登記 B-26**（一次登入一把鎖，學習者要求）。導師副本（真程式碼、16 執行緒 ×400）：現在 22/400、選項 1 0/400、壞的既有測試正好是 `refresh_shouldRevokeTheWholeFamily…` 的 `revoked_at IS NULL` 斷言。**導師失誤：** 3b 的「多蓋一次章」是沒定義的比喻（學習者問「是什麼意思」）；回答學習者問題時用「上例的 C」等沿用代號沒問題，但 W／E／L 單字母角色名學習者讀不順 → 之後用描述性角色名。下一步：Step 4 紅燈測試（high）。
  **Step 4 完成（2026-12-04）：** 紅燈測試 `refresh_shouldReturn401ToEveryReplay_whenOneWaitsForTheWinnerAndOneArrivesAfterItCommits`（`winner`／`queued`／`late`，四個 `CountDownLatch`，`queued` 用 `executeWithoutResult` 先單獨呼叫 port 的 `markUsed` 再在同一個交易裡 `refresh`；放行 `winner` 前 `await` `isWaitingForRefreshTokenLock`（學習者從 `refreshWhileHeldOpen` 抽出，兩處共用）；`late` 之後等「`isDone()` 或在等鎖」；斷言 `queued`／`late` 的 `ExecutionException` cause 是 `InvalidRefreshTokenException`＋三個條件數「還能用」的 token）。新 helper `waitFor(latch)`（逾時丟例外）。學習者的版本 Gradle 重跑兩次都紅在 `late`（`CannotAcquireLockException`）；導師副本選項 1 下 5/5 綠。 答題：「怎麼讓 `refresh()` 停在中間」選 B 但「不知道」理由 → 一行推論＋步驟表；「拆成兩個交易會怎樣」「我不知道」→ 直接給答案（commit 放鎖）；**學習者說「看不懂你要怎麼測試」→ 用導演＋三個演員的劇本表重講後「懂了」**；骨架一次給太多新東西（學習者：「這裡的寫法對我來說都太新了」）→ 改成 4a–4e 每步一個新東西、每步跑一次測試；`CountDownLatch` 插曲（介紹卡＋兩組門的圖），確認題答 A（錯，正解 B：逾時 10 秒丟例外）；「太早放行 `winner`，`queued` 算哪種請求」答 B 對；「哪個斷言會紅」答 A（`queued`），正解 B（`late` 先開始等、先滿 `deadlock_timeout`、自己被中止）。 **導師失誤：** ① 骨架裡寫了不存在的 `sha256HexUnchecked`，又在說明裡叫學習者別用它（學習者問「sha256HexUnchecked?」）；`waitFor` 沒先說明是要新增的 helper（學習者問「waitFor()?」）。**範本裡每個不存在的名稱都要標「你要新增」並先給定義。** ② 範本註解用了「演員一／導演／開門」和步驟編號「4c／4d」→ 學習者指出「沒有參與這次課程會看不懂」，要求導師重寫（只限那一次，已改：角色用變數名，寫規則與違反的後果）；記憶 `code-comments-no-lesson-jargon` 已補這個例子。③ 一次給完整骨架＝一則裡 3 個新東西，違反〈新工具教學〉。 待辦：方法上方說明順序的註解還沒寫（學習者決定誰寫）；測試是紅的，**不要單獨 commit**（`dev` 的 CI 會紅）→ Step 5 修正後一起 commit。**之後學習者要求導師把測試註解補完整**（授權只限這次）：導師寫了方法上方的五步順序說明、四個 latch 各自的方向、`queued` 同一個交易的理由、`late` 等待條件、`ExecutionException`、三個條件數 token、`waitFor` 的註解；只改註解，`spotlessCheck` 綠、測試仍紅在 `late`（5c 已完成）。學習者說「這個章節沒有你我根本寫不出來這個測試，弄得我有點自卑」→ 導師回應：可重現的並發測試本來就難，節奏太快是導師的問題；之後寫新型測試時先給「這種測試長什麼樣」的完整小例子，再拆步驟。下一步：Step 5 實作（high）→ 驗收（xhigh）：`revokeFamily` query 加 `t.usedAt IS NULL`＋說明三個欄位意義的註解；`refresh_shouldRevokeTheWholeFamily…` 的 `revoked_at IS NULL` 改三個條件；`./gradlew check`；三個 `refreshWhileHeldOpen` 測試仍綠。
  **Step 5 完成（2026-12-06，新 session，先做簡單回顧）：** 回顧時學習者問「重放是什麼意思」（導師的回顧用了沒定義的詞 → 補定義＋App 兩個請求同時帶 R 的例子）。5a 學習者照範本改 `revokeFamily`（`t.usedAt IS NULL`＋五行說明三個欄位意義與「不要拿掉」的註解），類別測試剛好 1 紅如預期。5b「剩下那 1 列是哪張」答 B（`newRefresh`，錯）→ 拆成填表（`used_at` 有值／NULL）後填對；學習者說「我還是不懂」→ 提醒 effort（切 xhigh）→ 逐步追蹤表（兩張 token × 五步）＋「`oldRefresh` 還能用嗎」確認題答對（`used_at` 不符合 `used_at IS NULL`）。改成 `stillUsable`＋三個條件；`check` 綠，導師 `--rerun` 類別 3 次 15/0。驗收講解題「交舊 token 登出，有效的那張會被撤銷嗎」選 A 對、沒寫理由 → 導師補（用 `family_id` 找列）。共用三個條件的 SQL 沒抽 helper（學習者沒抽，可接受）。**導師失誤：** 回顧裡「重放」沒定義就用。CLAUDE.md 的 Refresh tokens 段還沒寫 P4.7-05 的不變式（被要求才改，已問學習者）。
- **Backlog 順序更新（2026-12-06）：** 學習者想從 B-02 開始 → 導師只看 `frontier.sh`（照勾選框順序）先建議 B-08 → B-02，**導師失誤：沒查 12/01 交接的順序**；學習者問「之前討論的順序」並說明**打算 B-19 完成後做前端**。學習者同意導師的提案，`analysis.md:335` Suggested order 改成：**B-19 → B-04（前端「我的連結」頁要用）→ 前端（不是 B- 任務；要先加 §7 的 CORS 白名單）→ B-03（先決定為什麼要刪，和 B-23 一起設計）** → B-05 → B-20 → B-08 → B-02 → B-15 → B-25 → B-07；B-21 從 Optional 移到 Done，B-24、B-26 補進 Optional。12/01 交接那條「Suggested order 不一致」的待辦已結。下一課：B-19（有教案，xhigh）。
- **B-19 已完成**（2026-12-06 – 12-10，跳過暖身；照教案的 7 個 Step（教案已刪，定案在 `decisions.md`「匿名建立短網址（B-19）」）；筆記 `docs/learning/B-19-anonymous-links.md`；checkbox 由學習者勾）。
  開課前導師在 scratchpad 副本（`a859f7a`）重跑 Security 7.1.3 的 E1／E3／E5／E6：結果和教案相同，lambda 原樣編譯（`authorize` 取代 `check`，教案 §9 已更新）。
  **Step 0、1 完成（2026-12-06）：** 開場題「哪一項是匿名才新增的」學習者回「看不懂你的問題」（**導師失誤：「新增」沒講比較基準**）→ 改成「今天登入的人做得到嗎？」三格填空，全對（A 做得到、B 做不到、C 做得到）。
  D1 回「都可以，A 好像好一點」、沒填小明會得到什麼 → 導師補時間表＋RFC 6750 §3.1；填空寫出「被當成匿名、使用者不會發現」，沒寫「誰」（導師補：正當的登入使用者）。**D1＝A（沒帶 `Authorization` header 才算匿名）。**
  D2 填空對（「401，登入後再送一次會成功」）。**D2＝401。** D3 又回「都可以」→ 縮成「開關關＋不合法 body：今天 401，A 401，B 400，哪個和今天一樣」→ 選 A。**D3＝授權規則（`SecurityConfig`）**；理由與代價由導師補（只有一條建立路徑、401 現成；代價是 service 不知道開關，要整合測試釘住「關 → 401、沒寫入」）。
  觀察：兩個選項技術上都做得出來時，學習者會答「都可以」→ 把判準綁回他自己剛定的決策（D2「和今天一模一樣」）就一次選對。下一步：Step 2（`AuthorizationManager` 介紹卡 → 範本 → 套用；預測題 E6、E1、E2）。
  **Step 2 完成（2026-12-06，未 commit：測試是紅的，Step 2＋3 同一個 PR）：** `AuthorizationManager` 介紹卡 → 預測題「只寫 `isAuthenticated()` 會不會擋」答 A（錯，少知道 `AnonymousAuthenticationToken`）→ 一行推論＋追蹤表；填空「確認不是匿名」對。預測「只加規則 → ?」問「`principal.getName()` 會拿到什麼」→ 直接給答案（`principal` 是 `null` → 500）。學習者問「傳空字串還是匿名專用 email」（好問題）→ 對照表 → `null`。E2 預測 B 對、「只跳過查帳號時 `expiresAt`」B 對。
  測試：第一版漏了 `SecurityRoutingIntegrationTest` 的案例、stats 路徑打錯（`/api/urls/test`）、沒有 `Basic` header、前置建立沒斷言 → 學習者要求說明 1、3 → 補完；兩個案例寫進同一個方法 → 學習者問「不建議這樣寫？」→ 改 `@ValueSource`（3 值）。前置斷言加上後抓到 `post("/api/urls/")` 的 404（結尾斜線）。
  2b：第一次跑時 `src/main` 沒有變動（還沒做或沒存檔）→ `grep` 檢查點；之後檢查點 1 `but was:<500>`、檢查點 2 `but was:<401>`，導師兩次都讀 XML 確認原因。學習者第一版的規則多一層括號＋`Objects.requireNonNull(context)`（IntelliJ 依 Spring 7 的 JSpecify `@Nullable` 建議）→ 說明後自己拿掉，並加上欄位註解。
  導師查證：Security 7.1.3 的 `AuthorizationManager` 型別參數與 `Supplier<? extends @Nullable Authentication>` 都標了 JSpecify `@Nullable`（javap）。下一步：Step 3（service 的匿名規則：`email == null` 先判斷＋強制期限＋alias，D4、D5 是決策題 → xhigh）。
  **Step 3 決策（2026-12-07，實作未開始）：** 期限規則：學習者問「不是說匿名全設成 24 小時嗎？」→ 導師用真值表區分「沒送／送得比上限短／比上限長／剛好等於上限」→ 三格填空對（現在＋1 小時；超過上限改成現在＋24 小時；剛好等於上限就維持）。回應的 `expiresAt` 必須是存進資料庫的值。
  `Clock` 題選 A 對（要注入 `Clock`，`createdAt` 也改用它）；ArchUnit 題選 B 對（`AnonymousLinkProperties` 放 `application/config/`，前綴 `app.anonymous-links`，開關仍是 `SecurityConfig` 的 `@Value`）；「`ttl: 24` 綁成什麼」選 C 對（24ms）。
  **D5＝B**（`@DurationMin(hours = 1) @DurationMax(hours = 24)`，預設 24h；沒寫理由 → 導師補：設定只能把期限調短，要放寬得改程式碼、走 review）。
  D4 前學習者問「這種不是應該在前端就不提供 alias 欄位嗎？」（好問題）→ 插曲：前端隱藏是給正常使用者的體驗，後端檢查才是規則（信任邊界；目前還沒有前端）→ D4 的讀者是繞過前端、直接打 API 的開發者。
  **D4＝1**（401＋`WWW-Authenticate: Bearer`＋新 type；沒寫理由 → 導師補：登入後再送會成功＝D2 的規則；3 會讓人去改 alias 格式）。**type 名＝`/problems/login-required`，title `Login Required`**（學習者選 A，判準：client 要做的事只有登入一件 → 同一個 type，以後別的匿名限制可共用）。
  下一步：alias 檢查的順序（要在查 alias 是否已存在之前）→ `UrlServiceTest` 先寫測試（`Clock.fixed`，建構在 `UrlServiceTest.java:58`）→ 實作 → `GlobalExceptionHandler` 的 401 要自己加 `WWW-Authenticate`（`problem(...)` helper 不會加）。
  **Step 3 完成（2026-12-07，`check` 綠，303 tests；Step 2＋3 由學習者一起 commit）：** alias 檢查位置：學習者答「匿名不能建 alias，先檢查省資源」（沒提回應會把人引錯方向 → 導師補；沒落入「防列舉」陷阱 → 導師補 alias 本來就公開、和 B-17 email 的差別）。
  實作分 3a（建構子加 `Clock`＋`AnonymousLinkProperties`，行為不變，284/1 紅）→ 3b（測試先紅，27/5）→ 3c → 3d（`LoginRequiredException` → `ResponseEntity<ProblemDetail>` 加 `WWW-Authenticate`）。
  答錯／卡住：`Duration.ofHours(25)` 是打錯（`new` 不跑 `@DurationMax` → 導師直接給答案）；測試 ttl 選 A（等於預設 24h）→ 追蹤表「寫死 24h 的 service」後自己改答 B（2h）；`@MethodSource` 參數為何放 `Duration` 答「我不知道」→ 給答案（static、`setUp` 前呼叫）。
  第一版 `handleExpiresAt` 套給所有人（登入者 30 天變 2h、`null` 變 24h）：學習者自己覺得「怪怪的」來問 → 追蹤表 → 自己說出「匿名才呼叫」；改名 `anonymousExpiresAt`／`latestAllowed`。學習者問：`now` 放迴圈前後（無差，建議靠近使用處）、IDE 的 extract method 提示（不在這個 PR，要做另開 refactor commit）、`defaultExpiresAt` 要不要移出（不用）。
  3d 第一次跑檢查點時測試檔還沒存檔（總數仍 290、`BUILD SUCCESSFUL`）→ 導師查 XML 與檔案時間抓到；學習者要求「說說測試細節」→ 給完整範本。`AnonymousLinkPropertiesTest` 打成 `1141m`（在範圍內 → 紅）、範圍內的測試沒斷言值、預設值測試名稱抄成 `7Days` → 都改了。
  學習者授權導師代寫註解兩次（`handleLoginRequired` 上方三行；`AnonymousLinkProperties` 的 `ttl` 三行＋`UrlServiceTest` 第 5 列）。驗收講解題（三個請求各在哪層被擋）學習者回「給你回答」→ 導師給答案。
  下一步：學習者 commit Step 2＋3 → Step 4（匿名自己的 per-/64 限流，排在 `generate-short-code` 之前；`IntegrationTestBase` 容量 50）。未決：既有 `invalid-credentials` 401 沒帶 `WWW-Authenticate`（教案 D4 附註），要不要處理還沒問。
  **Step 3 commit：** 學習者 `c13004e feat(url): allow anonymous link creation behind a toggle`（Step 2＋3）。學習者問「這次 application.yaml 不用更新？」→ 不用：兩個值在程式碼都有預設（`@Value` 的 `false`、`@DefaultValue("24h")`），yaml 排 Step 6 和 `ApplicationYamlTest`、env、compose 一起改。
  **Step 4 完成（2026-12-09，`check` 綠，308 tests；未 commit）：** filter 怎麼分辨匿名選 A（看 header，沒寫理由 → 導師補）。垃圾 header 預測題答「我不知道」→ 導師給追蹤圖＋規則句，再問「授權改成『沒有有效 token 就算匿名』會怎樣」→ 答對（寬額度＋匿名連結）。`findFirst` 排在後面的預測答 B 對。
  **D8＝B**（容量 5、每小時補 1 個；三個選項的一天最多 27／29／154 都算對；沒寫理由 → 導師補）。
  實作 4a（`AnonymousCreate` record、`RateLimitFilterTest` 建構、`IntegrationTestBase` 第七組 capacity 50；303 綠）→ 4b（單元 3 紅＋整合 1 紅，308/4）→ 4c（共用 `createUrl` matcher，匿名 policy 排前面）。小錯：常數 `AnonymousCreate_CAPACITY`、測試 refill 寫成 6h、整合測試的 `CAPACITY = 3` 和設定的 2 對不起來 → 學習者說「沒辦法理解你說的測試修改」→ 改前／改後完整對照後改好。
  **導師失誤**：第一版範本在 class 的 `@TestPropertySource` 直接寫 `ANONYMOUS_CAPACITY`（編譯不過，要寫 `類別名.常數`，且不能 `private`）→ 下一則用 javac 實測後更正。學習者授權導師代寫 `anonymous-create` policy 上方的四行註解。
  下一步：學習者 commit Step 4 → Step 5（全站每日上限：D6 存哪、D7 用完回什麼、全站 N；port 放 domain、記憶體實作；先驗證再扣）。仍未決：既有 `invalid-credentials` 401 沒帶 `WWW-Authenticate`。
  **Step 4 commit：** 學習者 `99863eb feat(rate-limit): give anonymous link creation its own per-client limit`。
  **Step 5 決策（2026-12-09，新 session，實作未開始）：** 「一個來源第一天幾條／100 個來源」填空全對（29、2900）；「全站額度被用光誰受影響」選 B 對、理由沒填（導師補：全站計數器分不出誰）。
  **D6＝A 記憶體**（理由「可以接受代價」，「不選 B」由導師補）。學習者追問「之後要過渡到 B-02 呢？」→ 寫法 1（`UrlService` 直接拿 `Bucket`）vs 寫法 2（`domain/port` 的 port＋`infrastructure` adapter）；導師 `javap` 確認 Bucket4j 8.23.0 `BucketProxy extends Bucket`（Redis 版也是 `Bucket`，只換儲存兩種寫法都不必改 service）→ 差別在 Redis 故障時 fail open／closed 寫在哪：填空對（寫法 1 在 `UrlService`、寫法 2 在 adapter）。插曲：學習者問「Bucket4j 可以直接接 Redis？」→ `ProxyManager`、`bucket4j_jdk17-lettuce`、`RateLimitFilter.java:43` 的 B-02 退路註解。**選寫法 2**，理由自己寫對（「fail open 的邏輯會跑進 `UrlService`」）。
  2N 題：填空對（1000＋1000）；一般化「任何 24 小時最多 C＋R、長期每天 R」對。演算法對照表（token bucket 平均補／一次補滿／固定視窗／滑動視窗紀錄）。扣的位置選 ②（alias 檢查之後、`nextId()` 之前），兩個理由都自己寫對（① 白扣、③ 每次打 DB）；導師補：① 白扣不留資料列、③ 在被攻擊時打 DB＋燒序列；`save` 失敗不退額度（接受）。
  **D7＝A 429**（沒寫理由 → 導師補）；業界對照由 web-fetch 讀官方文件：AWS API Gateway 帳號層級共用上限 → 429；Anthropic 組織額度 429、全體過載 529；GitHub 403／429＋`retry-after`／`x-ratelimit-reset`。**type＝`/problems/anonymous-quota-exhausted`、title `Anonymous Quota Exhausted`**（學習者選，理由「精確」）。**不給 `Retry-After`**（學習者選 A，沒寫理由 → 導師補：B 讓 service 知道算法、C 讓 port 變複雜，兩者給的秒數都不是承諾；Anthropic 的花費上限 429 也沒有 `retry-after`）。port 維持 `boolean tryAcquire()`。
  WARN 填空：第二格對（攻擊者決定 log 量）；第一格答「外部服務」→ 更正：目前沒有東西讀 WARN（UptimeRobot／Healthchecks.io 不看 log），讀者是事後調查的人，告警要等 B-20。照 `ClickService` 的模式（`AtomicLong`、第 1 次＋每 1000 次）。執行緒安全：`++count` 交錯選 B 對、自寫 `remaining--` 的 check-then-act 選 B 對（弱點 P3.6-05 這次全對）。
  **D8＝A（全站 C＝20、R＝100／24h → 任何 24 小時 ≤ 120，5 個來源用得光）**，理由學習者自己寫完整：作品集 demo、夠面試官用、可疑連結少；被用光等真的發生再處理（升級觸發），也可當面試談資。
  下一步：設定放哪（建議 `rate-limit.anonymous-quota`，和 `click-recording` 同一種）→ 實作：port `AnonymousLinkQuota`、adapter 自己持有 `Bucket`（不是 bean，避開 T5）、`AnonymousQuotaExhaustedException` → 429、`UrlService` 在 ② 呼叫＋`AtomicLong`＋WARN；測試先紅（`UrlServiceTest`：用完 → 例外且 `nextId`／`save` 沒呼叫、登入者 `verifyNoInteractions`、匿名帶 alias 不扣；handler 的 429 type 用 controller slice test；adapter 單元測試）；匿名整合測試的 context 要調高 capacity。仍未決：D12（建立時記 log）、既有 `invalid-credentials` 401 沒帶 `WWW-Authenticate`。
  **Step 5 完成（2026-12-09～10，`check` 綠，313 tests）：** 設定放哪選 1（`rate-limit.anonymous-quota`，理由自己寫：流量控制參數放一起）。
  實作 5a（record＋port＋adapter＋例外；`RateLimitFilterTest` 建構、`IntegrationTestBase` 第八組 capacity 50；308 綠）→ 5b（3 個新測試，只有「額度用完」紅，另兩個守順序／短路，寫完就綠）→ 5c（實作後既有 4 個匿名成功測試紅：mock 的 `tryAcquire()` 預設 `false` → 補 `thenReturn(true)`；311 綠）→ 5d（`UrlControllerTest` 429；第一次 404 是 `post("/api/")` 打錯，自己改回 `/api/urls` 後紅在預期的 500；handler 上方建議的兩行註解沒加，已提一次；312 綠）。學習者題外問「第三個測試怎麼知道要 stub 哪幾項」→ Mockito 預設回傳值＋strict stubs。
  5e **導師失誤**：第一版範本 mock `RateLimitProperties`（record＝value object，和 `RateLimitFilterTest` 的慣例不同，紅燈是 Mockito 回 null 造成的 NPE），而且改壞步驟只換方法名（宣告型別是 `AnonymousQuota` → 編譯失敗，紅錯原因）→ 學習者問「確定沒有問題嗎」抓到；改成 `new` 真 record（`AnonymousCreate` 容量 5 ≠ `AnonymousQuota` 2）、改壞用 `var`，導師在 scratchpad 兩種都跑過。
  學習者提 B（constructor 收 `AnonymousQuota`、拿掉 `@Component`、config `@Bean`），問「測試目的只有避免呼叫 `anonymousCreate()`？」→ 四種寫錯法對照表（讀錯設定／欄位對調／true-false 反了／每次新建 bucket）；「B 之後哪幾列還受保護」答對（除了讀錯設定）。學習者再指出「`limit` 有宣告型別，除非同時一起改」（好觀察）→ 導師承認並更正比較：B 由 constructor 參數型別守住讀錯設定，導師改傾向 B。**學習者維持 A**；B 留給 B-02 改寫 adapter 時再評估。
  插曲：「多個 class 收 `RateLimitProperties` 是共用的嗎」→ singleton scope、record 不可變、各自的 `Bucket` 是獨立狀態；「`ClickRecordingConfig` 也要改？」→ 不用，它就是 B 的形狀（config 收整包、`ClickService` 只拿 `Bucket`）。導師更正前一則：多一個 `Bucket` bean 不是「分不清」，是參數名剛好等於 bean 名才啟動得了（T5／E9）。
  驗收講解題學習者回「給你回答」（和 Step 3 一樣）→ 導師給完整路徑（filter → JWT → 授權 → `@Valid` → service → handler）與驗收標準對照表。觀察：開放式講解題兩次都交給導師 → Step 6、7 的驗收改用填空或「排出順序」題。邊界題「兩台 app」答對（各自記憶體 → 兩倍；導師補：240 條、per-source 也翻倍、D6 升級觸發＝B-02）。
  **Step 5 commit：** 學習者 `f1485e2 feat(url): cap anonymous link creation with a site-wide quota`（11 檔，`AM` 空殼已換成完整內容，導師核對過）。
  下一步：Step 6（`application.yaml` 的 `app.anonymous-links.*`、`rate-limit.anonymous-create`、`rate-limit.anonymous-quota`；`ApplicationYamlTest` 釘 `enabled: false`；`.env.example`；兩個 compose（D10）；README ×2 錯誤表加 `anonymous-quota-exhausted`、`login-required`，註明沒有 `Retry-After`；`docs/deploy.md` ×2；OpenAPI（T9））。開課先問分工（README、compose、deploy.md 不在 `backend/src`）。仍未決：D9、D10、D12、D13、既有 `invalid-credentials` 401 沒帶 `WWW-Authenticate`。
  **Step 6 完成（2026-12-10）：** 分工選 B（只限 B-19）：6c、6e、6f 由導師寫、學習者逐段審；`backend/src` 裡的 6a、6b、6d 由學習者寫。
  6a：`application.yaml` 加三段（`rate-limit.anonymous-create` 5／1／1h、`rate-limit.anonymous-quota` 20／100／24h、`app.anonymous-links.enabled: false`＋`ttl: 24h`）；`ApplicationYamlTest` 釘住 `false`。兩個檢查點都在 IntelliJ 跑（`out/` 是新的、`build/test-results` 是舊的）→ 導師補跑 `check` 314 綠，建議改用 IntelliJ 的 Gradle 視窗。
  6b：**D12＝B（建立時寫一行 INFO `Anonymous link created`＋`shortCode`，`requestId` 由 MDC 帶上）**，沒寫理由 → 導師補（A：同一秒內分不出；C：可指認的資料永久存進 DB，和 P4.5-02 不一致）。追問「每次都記，為什麼不像 Step 5 的 WARN 那樣由攻擊者決定 log 量」答對（bucket 限制）→ 導師補精確：限制 log 量的是全站 bucket，所以 log 要寫在 `save` 之後。`OutputCaptureExtension` 整合測試 2 個；檢查點 2 又在 IntelliJ 跑 → 導師補跑 316 綠。導師實測環境變數名稱：`APP_ANONYMOUS_LINKS_ENABLED` 和 `APP_ANONYMOUSLINKS_ENABLED` 都綁得上（relaxed binding）。
  6c：**D10＝A（寫死在 `docker-compose.prod.yaml`）**，沒寫理由 → 導師補。三個檔案各加一行；`docker compose config` 驗過三種組合（沒設 → false、設 true → true、疊上 prod → false）。
  6d：T9 解開：導師在 scratchpad 試出 `OperationCustomizer` 可以產生 `security: [{}, {"bearerAuth": []}]`；**選 B（customizer＋description）**，沒寫理由 → 導師補。介紹卡 → 範本 → 學習者寫：既有測試 `protectedEndpoint_shouldInheritGlobalBearerAuth` 的例子換成 stats（契約真的變了，不是為了過關）、新測試、`@CsvSource` 加 201 那列、401／429 的 `@ApiResponse`。`check` 318 綠（這次用 Gradle 跑，導師重跑是 UP-TO-DATE）。
  6e：**D13＝B（記成升級觸發：網域第一次被標記）**，沒寫理由 → 導師補。README ×2 分兩段寫（功能、API 表、錯誤表＋`Retry-After` 說明；Open redirect 改寫、Shared domain、Single instance、D9「沒有自己的標記」、Expiration 改成「登入的使用者」），學習者兩段都回「通過」。順手改了兩行過時的內容（`README:84` 部署改成釘在 versions.yaml；Operations 改成有備份和告警），學習者同意。
  6f：deploy ×2：〈The VM〉加開關那段、新增〈Turn off anonymous links〉、〈Take down a link〉加匿名那句和一個小節（列出匿名連結的 SQL；shortCode → requestId → nginx `rid=` → IP）、〈Logs〉的保存期限、〈Known gaps〉改一條加一條。用拋棄式 compose 專案 `b19-6f`（nginx 8089、自己的 app image、不固定容器名）演練了全部指令。**導師在演練中發現：重建容器會丟掉它的 log**（`up` 重建 app 之後 `Anonymous link created` 剩 0 行，nginx 的還在）→ D12 的代價比「10 MB × 3」大：每次部署都會清掉，關開關這個動作本身也會清掉 → 關閉步驟的第一行改成先存檔（學習者同意加入）；`docker restart` 會保留 log（導師另外實測）。演練完 stack、volume、image、暫存目錄都刪了。
  驗收（排序題）：第一次答 `d a e c`（c 排在重建之後），並問 b 的用意 → 導師答 b（下次從 `main` 複製 compose 檔或做還原時會被打開），並提示演練結果 → 改成 `d c a e b`，對了；說「重啟 log 會消失」→ 更正為「重建」。
  **Step 6 commit（學習者要求導師代 commit，只限這次）：** `1fd38aa` feat(config)、`06b13a1` feat(url) log、`f3e1361` docs(api)、`4657305` docs README＋runbook（body 註明那兩行過時資訊）。README 那兩行原本建議獨立成一個 commit，但 Operations 那行緊鄰 B-19 改的 Single instance 行，所以併進來（已向學習者說明）。
  觀察：這一步的開放式理由題都沒寫（D10、D12、D13、6d）；排序題有效（第一次錯，提示後自己改對）。
  下一步 Step 7：本機驗收（`.env` 手動加 `APP_ANONYMOUS_LINKS_ENABLED=true`、`up -d --build --wait`、curl 201／302／401；拿掉那行後確認 401）；決定 `smoke.sh` 要不要加匿名步驟、正式站要不要打開（打開＝PR 改 prod 那一行；README 的「Live」那行和 deploy〈Known gaps〉的「都是關的」要跟著改）、deploy 第 5 步的驗收要不要加匿名檢查。仍未決：既有的 `invalid-credentials` 401 沒帶 `WWW-Authenticate`。
  **Step 7 完成（2026-12-10，新 session，「繼續 B-19」）：** 7a `.env` 加開關、`up -d --build --wait`（學習者只回「完成」→ 導師自己核對 `printenv`）。7b 第一次 502：`--build` 連 postgres image 也重建，postgres 拿走 app 舊 IP `172.18.0.3`，nginx 還指著它（traps「nginx 只在啟動時解析 `app`」第一次真的踩到）→ `--force-recreate nginx` 後 201（`cT`，`expiresAt` 字尾 `Z`、奈秒；DB 微秒、`1 day`）／302／401／log 一行。7c 拿掉那行 → `false`、401 和以前一字不差、匿名列數不變。
  7d 三個決定全都只選選項、沒填理由句（導師補）：正式站**先不打開**（B，release toggle）；`smoke.sh` **不加**（A，打開那天的 PR 再加）；部署第 5 步**加一行 401**（B）。導師寫 deploy ×2（分工 B），學習者回「通過」。未決的 `invalid-credentials`／`invalid-refresh-token` 401 沒帶 `WWW-Authenticate` → 學習者選**登記 B-27**（Optional）。
  驗收：`check` 318 綠；§8 驗收標準逐條對到測試或實測；排序題答 `c b e a d f`（正解 `b c e a d f`：限流在授權前面）→ 一行推論＋圖後，確認題「開關關著會不會扣匿名額度」答 A 對。學習者同意導師更新 `CLAUDE.md` 與 `ROADMAP.md`（選 A）。
  **導師失誤：** ① 先只改了 `docs/deploy.md`，驗收時看 diff 才發現 `deploy.zh-TW.md` 也有同一段 → 補上並告知（兩份文件的步驟，寫完一份就 `grep` 另一份）。② 7a 的檢查點沒預告「重建後 nginx 可能 502」，已知地雷卻沒先查會重建哪些容器。③ 在學習者本機跑部署檢查花掉一個匿名額度（有告知）。
  觀察：這一步四個決策題都沒寫理由（填空句也跳過）；排序題、二選一的確認題有效。下一步：學習者勾 checkbox、commit（deploy ×2、analysis.md 的 B-27、筆記、導師檔案）；部署 B-19（開關關著，第 5 步新的那行要 401）；之後 B-04。
- **B-19 上線前後（2026-12-10 – 12-11）：** 學習者要求導師代 commit＋push＋開 PR（只限這次）→ PR #37（`dev` → `main`）；學習者自己合併（`5028e1b`），`image` 綠。Dependabot #36（postgres 16.15 → 16.16）：學習者問「這種 PR 都直接合併？」→ 合併前三件事（CI、版本跨度、release notes）＋依 ecosystem 分的合併後動作表；導師讀 16.16 release notes（約 45 個 CVE；要 `REINDEX` 的是 `bpchar` B-tree、`pg_trgm` GiST、GIN、TOAST）並查本機 schema：14 個索引全是 B-tree、沒有 `character` 欄位、只有 `plpgsql` → 不用 `REINDEX`。學習者選「#36 跟 #37 一起進 `main`」，但 #37 已先合併 → 改成先部署 B-19、再合 #36。**導師失誤：** 把部署規則簡化成「一個部署 PR 只改一行」，學習者問意思 → 更正為原文（`origin/main..dev` 只能有那一個 commit）＋「`main` 等於正式站」的三個依賴（還原、部署紀錄、看線上狀態）；確認題「夾帶 nginx 設定會不會生效」答 B 對。
- **部署 `sha-5028e1b`（2026-12-11，B-19＋P4.7-05；部署 PR #38，導師代開，學習者合併）：** 正式站匿名開關關著（第 5 步匿名 POST `401`）。第一次學習者在 #38 合併**之前**就從 `main` 複製檔案並 `up` → VM 拿到新的兩個 compose 檔＋舊的 `versions.yaml`，app 用舊 image 重建；第 5 步四行照樣全過（舊版不帶 token 的 POST 本來就 401）→ 導師查 PR 狀態才發現，VM 上 `docker compose ps` 確認是 `sha-9dcb0a1`。合併 #38 後重做，`ps` 顯示 `sha-5028e1b`、四行檢查通過。**教訓：** 第 5 步的行為檢查在新舊版本結果相同時證明不了部署發生過 → 要看執行中容器的 image（runbook 只有 `config --images`，看的是設定不是執行中的容器）。
- **部署 PostgreSQL 16.16（2026-12-11，`url-shortener-postgres:sha-6060a5e`；PR #39 合 #36＋runbook，部署 PR #40，兩個 PR 導師代開、學習者合併）：** runbook 新增「執行中 image」檢查（〈Deploy a new version〉第 4 步、〈Update the PostgreSQL image〉各一行 `docker compose ps … | grep`；學習者選 A、照 B-19 的分工由導師寫）。這次學習者在 #40 合併前跑 `grep` 檢查點就停下來回報（上次漏掉的那一步被擋住）。VM：備份 `exit=0` → `ps` `sha-6060a5e (healthy)` → `pgbackrest check` `exit=0`（成功時不印任何東西，預設 console 只印 warn 以上）→ 第 5 步四行全過。
- **B-04 我的短網址列表＋分頁**（2026-12-11 開課，12-12 完成，跳過暖身；照教案 `references/lesson-plans/B-04.md`）。開課前導師跑 §0 檢查：最新 migration 是 V5（教案寫 V4）→ index 用 V6；其餘相同。教案的 E2–E5 是 Boot 3 時測的 → 在 scratchpad 副本（`59a9b44`，Boot 4.1.3）重跑，結果全部相同（PageImpl WARN 現在來自 `SpringDataJackson3Configuration`；`sort=nope` → 500＋ERROR stack trace，例外是 `org.springframework.data.core.PropertyReferenceException`）。E6（覆寫兩個 hook）還沒在 Boot 4 重跑，Step 4 前要跑。
  **Step 1 完成（2026-12-11）：** 開場「30 萬條一次回傳」選 D 對。預測「`OFFSET 250000` 讀幾列」答 A（20 列，以為 index 能直接跳）→ 一行推論＋追蹤表（index 記順序不記名次）。對照表第一列反了（offset 能跳頁答「否」、keyset 答「是」：把「能不能」和「快不快」混在一起）→ 導師更正。「翻頁時新增一筆，offset 第 1 頁第一筆是哪個 id」答 A（80，正解 81）→ 名次表；keyset 版的確認題答對。
  **D1＝A offset**（只選選項、沒填理由 → 導師補：個人列表、規模小、前端要頁碼；升級觸發：深頁變慢或改無限捲動）。`sort` 開放的風險選 D 對（導師用 Boot 4 實測結果說明）。
  **排序：學習者推翻導師建議**——導師推薦固定「新的在前」，學習者問「前端使用者沒辦法調整排序？」→ 插曲：白名單（GitHub `sort`／`direction`）vs 任意欄位名；選 **B 白名單**（理由導師補）。再問白名單裡放哪些欄位 → 學習者自己提出「先只開 `created`，其餘之後再加」：**`sort` 只收 `created`（預設，對應 `ORDER BY id`）、`direction` 收 `asc`／`desc`（預設 `desc`）**；`(user_id, id)` 一個 index 兩個方向都能用。`created_at` vs `id` 選 B、填空前半對（建立時間可能相同），後半由導師補（翻頁重複或漏掉）；tiebreaker 位置選 B 對。
  **D4：預設 20、上限 100**（業界對照 GitHub 30／100、Stripe 10／100）。超過上限拒絕或夾住留到 Step 4。
  觀察：選擇題 6 題對 4 題；錯的兩題都是「少知道一個事實」（index 沒有名次、名次被推後），追蹤表一次就懂。開放式理由仍然跳過，但這次主動挑戰導師的建議（排序）並自己提出折衷方案。
  下一步：Step 2（分頁型別放哪一層：`Pageable` 進 port → `ArchitectureTest` 紅；port 簽名設計多了 `sort`／`direction` 要放進去；`Slice`／`Page` 介紹卡；D2 `hasNext` vs `total`）。
  **Step 2 完成（2026-12-11，`check` 綠，321 tests；未 commit）：** `Pageable` 進 port 預測 B 對（`ArchitectureTest` 紅、編譯會過）。**port 參數＝B `PageQuery` record**（`page`、`size`、`SortField sort`、`SortDirection direction`，都在 `domain/model`；理由導師補）。**D2＝B 回 `total`**（理由導師補：前端要頁碼、能跳最後一頁＝D1 的理由；升級觸發：`count(*)` 變慢 → 改 `hasNext`）。回傳 `PageResult<T>(List<T> items, long total)`。**`findAllByUserId` 刪掉**（A）。`PageRequest.of(2, 20)` 的 OFFSET 選 C（40）對。
  實作照範本（adapter 用沒有 `default` 的 `switch` 把 `SortField`→`"id"`、`SortDirection`→`Sort.Direction`）＋`UrlPagingIntegrationTest` 3 個（DESC＋total、第二頁、ASC；別人的連結夾在中間、`createdAt` 全相同）。學習者回「三個檢查點都如預期」沒貼輸出 → 導師重跑 `check` 321 綠、看 diff：5 個新檔是 `AM`（index 裡是 IntelliJ 的空殼，commit 時 `git add` 會換成完整內容）。
  下一步：Step 3（回應契約：直接回 `Page` 的預測題 E2、自己的 record、D7 欄位、空頁 200、D8 點擊數＝N+1）。service 方法和 controller 在 Step 3／4 才寫。
  **Step 2 commit：** 學習者 `50dc75e feat(url): page through a user's links in the repository port`（8 檔，`AM` 空殼已換成完整內容）。
  **Step 3 完成（2026-12-11，`check` 綠，328 tests；未 commit）：** 直接回 `Page<UrlEntity>` 預測 C 對（導師用 Boot 4.1.3 實測輸出：頂層 11 個 key＋entity 全部欄位＋每次一行 WARN，來源 `SpringDataJackson3Configuration`）；「不保證結構穩定」的影響選 A 對。**D7a＝A 全部列出**（停用、過期都列，附 `active`、`expiresAt`；導師確認 stats 不檢查 `isActive`）。不放 `id` 選 B 對（導師補：code 是 id 的 Base62，不是保密）。**每筆欄位：`shortCode`、`originalUrl`、`customAlias`、`createdAt`、`expiresAt`、`active`**（和 `CreateUrlResponse` 的 key 一致）。**外層＝A 扁平 `{items, page, size, total, totalPages}`**（理由導師補）。超過最後一頁回什麼答「我不知道，常見的做法是什麼？」→ 直接給答案（200＋空陣列；400 不行：合不合法不能取決於會變的資料量）＋確認題「新使用者」答 A 對。**D8＝A 不附點擊數**（N+1）。`@RequestParam` 介紹卡；`size=` 空字串預測 A 對（Boot 4 實測：用預設值）。
  實作：`UrlSummary`（`from(Url)`）、`UrlListResponse`、`UrlService.listUrls`（`@Transactional(readOnly = true)`、`getAuthenticatedUser` → 帳號不存在時 401 和 `deactivate` 一致、`Math.ceilDiv`）、controller `GET` 只收 `page`、`size`（固定 `CREATED`／`DESC`，Step 4 才加 `sort`、`direction` 與驗證）。測試：`UrlControllerTest` 1 個（每個 key＋`length()` 5／6）、`UrlServiceTest` 2 個（`@CsvSource` 5 列進位、全欄位對應用 `isActive(false)`）。紅燈實驗：元件 `active` → `isActive` 時 key 變成 `isActive`（Jackson 3 實測），`No value at JSON path "$.items[0].active"`。學習者回「都如預期」沒貼輸出 → 導師重跑 328 綠、看 diff。`UrlSummary` 上建議的那行「元件名稱就是 JSON key」註解沒加（提一次）。
  下一步：Step 4（`sort`／`direction` 參數、`page`／`size` 驗證、拒絕或夾住、`HandlerMethodValidationException` 與 `handleTypeMismatch` 兩個 hook；E6 要先在 Boot 4 重跑）。
  **Step 3 commit：** 學習者 `3498dd3 feat(url): list the owner's links, newest first`（6 檔）。
  **Step 4 進行中：** E6 已在 Boot 4.1.3 重跑（兩個 hook＋大小寫轉換器，結果見筆記附錄）。**D4b＝A 拒絕**（理由導師補：夾住把 client 的錯藏起來）。`@Min` 的 `page=-1` 預測 B 對；「為什麼沒有 `errors`」答 C（以為只能另寫 `@ExceptionHandler`）→ 追蹤表＋P4-03 的 ambiguous 規則。`page=abc` 答「我不知道」→ 拆成「在轉型還是在 `@Min` 失敗」答 A 對。**4-4＝C 不分大小寫的 Converter**（理由導師補：白名單只在 enum 一處）。`getParameterValidationResults()` 筆數 B 對。
  **導師失誤：** 出「拿掉 `.sorted` 會怎樣」時把 B（順序每次不同）當正解，學習者選 B。查 Spring 7.0.11 `MethodValidationAdapter`：結果依**參數位置**排序（`ResultComparator`），所以外層是確定的；不確定的只有同一個參數的多個違規（Hibernate 的 Set）。已向學習者更正；保留 `.sorted` 的理由改成「契約是依 field 名稱排序，不是依宣告順序」＋同參數多違規。
  **Step 4 完成（2026-12-11，`check` 綠，342 tests；未 commit）：** 型別錯誤的 `detail` 選 B（拼進 `getValue()`）→ 更正為 C 固定句子（拼進輸入值＝原樣送回 client 的資料）。Converter 失敗落到哪個 hook 選 A 對；簽名改成 `(size, page)` 時 `errors[0]` 選 B 對。實作照範本：controller `@Min(0) page`、`@Min(1) @Max(100) size`、`sort`／`direction` enum（`defaultValue` 小寫）、`SortParamConfig`（`interfaces/rest`，package-private）、兩個 hook；`UrlControllerTest` +14（紅燈 11 → 8 → 0，導師先在 scratchpad 量過）。學習者每個檢查點都回「如預期」沒貼輸出 → 導師每次重跑，數字都對。`.sorted` 上那行註解沒加（這行沒有測試能釘住，已提醒）；`SortParamConfig` 是 `AM` 空殼。
  下一步：Step 5（V6 index `(user_id, id)`；先讀 `MigrationIntegrationTest`；學習者自己跑 `EXPLAIN`；T6、T7、T8）。
  **Step 4 commit：** 學習者 `2a12c88 feat(url): sort the link list and reject invalid paging parameters`（4 檔，`.sorted` 註解有補）。
  **Step 5 完成（2026-12-11；未 commit）：** `urls` 現有 index 選 B 對；小明沒 index 怎麼找選 B 對；**大華會怎樣答 B（以為也要 Seq Scan）**→ 追蹤表＋「`LIMIT` 湊滿就停、越少越慢」；0 條的新人答 B 對；欄位順序 C 對；最左前綴（`count(*)`＋外鍵）C 對；**自己指定 id 後 sequence 會怎樣答 C（以為 DB 會跳過）**→ 追蹤表＋連到還原 runbook；補救方法 C 對；`loops=3` 讀法 B 對。導師先在臨時容器把 seed／`EXPLAIN` 跑過（注意：用子查詢取 user id 時 planner 不知道值，小明會變成走 primary key 往回 28 萬列 → 給學習者的指令用字面值）。學習者自己在 `b04-explain` 容器跑前後兩輪 `EXPLAIN` 並貼出輸出（這次有貼），但「誰變快、為什麼」沒回答 → 導師補。V6＋`MigrationIntegrationTest` +1（1 紅 → 綠，導師重跑）；V6 是 `AM` 空殼。
  下一步：Step 6（整合測試 A 看不到 B、21 筆三頁；`SecurityRoutingIntegrationTest` 註解；OpenAPI＋`ApiDocsIntegrationTest`；README 兩份；`smoke.sh` 由學習者決定；本機 compose 實打）。
  **Step 5 commit：** 學習者 `8455f0a perf(url): index urls by user_id and id for the link list`。插曲「怎麼讀 EXPLAIN」＋「loops 是什麼」（平行查詢；rows 乘 loops、時間不乘）→ 確認題兩題都對，讀法已附到筆記 Step 5。容器 `b04-explain` 還沒刪（已提醒兩次）。
  **Step 6 進行中：** 「只有整合測試抓得到的錯」選 A。**導師失誤：** 選項 A 的例子寫「service 把 email 對到別人的 userId，service 測試也綠」——scratchpad 實驗（`listUrls` 用 `getId() + 1`）：`UrlServiceTest` 紅 6 個（stub 綁定 id），`UrlControllerTest` 綠，`UrlListIntegrationTest` 紅 2 個。已更正：真正只有整合測試看得到的接縫是 token → `Principal`（`UrlControllerTest` 直接塞 `.principal(...)`，跳過 `JwtAuthenticationFilter`）和 `SecurityConfig` 對 `GET /api/urls` 的規則。
  6-3 OpenAPI：`@ApiResponse` 吃掉 200 預測 B 對；`@ResponseStatus(OK)` 靠什麼守選 A 對；**enum 文件大寫＝A 保留**（理由導師補：允許的值只在 enum 一處）。三步紅燈（1 紅 errorSchemas → 1 紅 `get, 200` → 15 綠）學習者回報如預期。**驗收時導師重跑 `check`：347 tests 綠但 `spotlessJavaCheck` FAILED**（`UrlController` 的 `@Operation`／`@Content` 排版；學習者回「都如預期」）。**導師失誤：** 給的 `@Operation` 範本是三行，formatter 要排成一行——沒先用 spotlessApply 預覽。
  6-4：分工選 **B 導師寫**（README 兩份：API 表加一列＋刪掉「尚未實作」裡的「列出自己的連結」）；學習者審過「同意」。**`smoke.sh` 不加＝B**（理由導師補：smoke 只放 `check` 看不到的；nginx `location /` 與 token 這條路 stats 已經走過。升級觸發：前端「我的連結」頁上線）。導師實測：`size=101&direction=nope` 只回 `direction` 一筆（binding 失敗就不跑驗證），`page=abc&size=xyz` 只回 `page`。
  6-5 本機 compose：V6 已套用、`201`×4、兩頁排序與 `total` 正確；預測題沒作答，結果是只回 `direction`（binding 先於驗證）。§8 驗收標準逐條通過。學習者同意（A）導師更新 `CLAUDE.md`（B-04 決策＋Error contract 補 query 參數）與 `ROADMAP.md`；決策寫進 `decisions.md`、地雷 4 條寫進 `traps.md`（query 參數與兩個 hook、`@ApiResponse` 吃 200、沒 index 時小戶最慢、造資料跳過 sequence）；教案已刪；`PROJECT-NOTES` 的 Effort 表拿掉 B-04、補一條檢查點觀察。commits：`50dc75e`、`3498dd3`、`2a12c88`、`8455f0a`、`2c68160`、`7d7dbcd`、`4991c63`。
  觀察：決策題的理由**一次都沒填**（D1、排序、D4b、4-4、OpenAPI enum、smoke，全由導師補）；明確要求「貼上來」的兩次都照貼；「我不知道」3 次，拆成二選一後都答對。導師失誤 3 次（`.sorted` 的正解、整合測試接縫的例子、`@Operation` 範本排版），都已更正並記在上面。下一步：學習者勾 B-04 checkbox；Suggested order 下一個是前端（先加 CORS 白名單）。
- **前端前置 已完成**（2026-12-12 開課並完成，跳過暖身；任務還沒有編號，問題 4 才登記進 `analysis.md`；Effort 表已加一列 xhigh）。問題清單：1 前端網址、2 refresh token 放哪、3 多分頁同時換新、4 誰寫前端＋拆任務。
  **問題 1 完成**：選獨立子網域 `url-app.sanzero.me`（定案在 `decisions.md`「前端放在哪個網址」）。學習者自己提了兩個變形（`url.be.sanzero.me` 給後端、`url.app.sanzero.me` 給前端）——前者用「`/hello` 由誰回應」追出撞名，後者因第二層子網域不在免費憑證而改成 `url-app`。
  答錯的點：「nginx 能拿什麼分辨頁面和短碼」選「查資料庫」（少一個事實：nginx 不連 DB）→ 給推論＋「先問 app、404 才給頁面」的追蹤表，填空答對（302 照樣把瀏覽器帶走）。其餘選擇題（`/dashboard` 404、Base62 拼出 `login`、同源政策保護使用者、預檢 401）全對，兩題有寫理由。「甲會回到哪個問題」沒作答，直接提新方案（導師補答案）。
  **問題 2 完成**：access token 放記憶體、refresh token 放 `HttpOnly; Secure; SameSite=Strict; Path=/api/auth` cookie，body 不再帶 refresh token，refresh／logout 要求自訂 header（定案在 `decisions.md`「token 存放」）。選擇題四題全對（被偷後最多 7 天、HttpOnly 擋「帶走」不擋「動手」、同 site 子網域不受 SameSite 限制、自訂 header 靠預檢擋），四題都沒寫理由（導師補）；決策題自己寫了選與不選的理由。學習者兩次追問值得記：「2 有確實解決嗎」→ 威脅×選項表（第三列全 ❌、3 只多第二列）；「預檢屬於這些解法嗎」→ 同一個機制在問題 1 是關卡、在問題 2 是防線。
  **問題 3 完成**：前端用 Web Locks API 包住 refresh，後端不加寬限期（定案在 `decisions.md`「多分頁同時換新」；地雷寫進 `traps.md`）。「t3 之後使用者看到什麼」答對並自己寫了理由（R2 也被撤銷）；決策題選 1，理由用導師的判準，學習者要求「記錄選擇的原因和代價」。
  **問題 4 完成**：分工選 C（學習者寫 `backend/src`＋前端交界層 P5-04，導師寫 UI；只選了選項，理由導師補）；7 個任務照導師提案寫進 `analysis.md` 的 Phase 5（學習者回「照這個寫」）。Effort 表換成 P5 各任務；Web Locks 地雷改掛 P5-04；筆記改名 `P5-frontend-prerequisites.md`。`ROADMAP.md` 還沒有 P5 的列（改它要學習者同意）。
  觀察：選擇題 10 題全對、只有 1 題主動寫了理由（R2 也被撤銷）；決策題 4 題有 2 題寫了選與不選的理由（問題 1、2）。兩次好問題：「2 有確實解決嗎」「預檢屬於這些解法嗎」→ 威脅×選項表、「同一機制兩個角色」各一次就清楚。下一步：P5-01（CORS）。
- **P5-01 已完成**（2026-12-12 開課，12-13 完成；commit `e3fc83a` feat(security)、`e624ac1` chore(compose)、`a5f2bc7` docs，學習者自己 commit；筆記 `P5-01-cors-allow-list.md`；checkbox 由學習者勾；做了 2 題回憶暖身，兩題都對、都沒寫理由）。問題清單：1 誰回答預檢、2 回哪些 header、3 allow-list 從哪來、4 錯誤回應讀不讀得到、5 實作與測試。實作步驟：Step 1 `CorsProperties`＋yaml＋測試 → Step 2 `SecurityConfig` → Step 3 `CorsIntegrationTest` → Step 4 compose／`.env.example`／文件（**分工 B：導師寫、學習者審**，只限本任務）→ Step 5 經本機 nginx 實送預檢＋`check`＋commit。
  已定案（全在 `decisions.md`「CORS …」四條）：問題 1 選 1（`http.cors`＋`CorsConfigurationSource`）、問題 2 header 內容與 `Max-Age` 7200（選 3）、問題 3 預設空清單（選 1）、問題 4 拒絕時沿用 Spring 的純文字 403（選 1）。四題決策都只選了選項，理由由導師補。
  **Step 1 完成**（未 commit）：`infrastructure/security/CorsProperties`（`@DefaultValue List<@Pattern(...) String> allowedOrigins`）、`application.yaml` 的 `app.cors.allowed-origins: []`、`CorsPropertiesTest`（7）、`ApplicationYamlTest.cors_shouldAllowNoOriginByDefault`。導師重跑 10 綠；紅燈實驗（拿掉 `@Pattern` → 4 紅）學習者說做了、沒貼輸出，導師在 scratchpad 重跑確認。還沒註冊進 `SecurityConfig`（Step 2）。格式未整理（record 縮排、`throws IOException{`）→ Step 5 前 `spotlessApply`；註解有兩處中英文之間少空白（`allowedOrigins照字面`、`同site`），小事。
  答錯／卡住的點：「403 純文字誰看得到」答「我不知道，全新領域」（少一個事實：沒有 `Allow-Origin` 的回應瀏覽器不交給 JS）→ 推論＋誰送的四列表，回「懂」；`allowedMethods` 填空題回「不知道這裡的意思」→ 端點×方法表＋三選一就答對；yaml 少了 `cors:` 這層（`app.allowed-origins`，靜默被忽略）→ 預測題沒作答；測試初稿：`@EnableConfigurationProperties(CorsPropertiesTest.class)`（全部 context 起不來）、兩個 `shouldBind`／`shouldBeEmpty` 寫 `hasFailed()`、`containsExactly` 傳一個含逗號的字串 → 「方法名 vs 斷言」填空提示後自己改對（填空沒作答，直接改）。
  觀察：選擇題全對（約 8 題），理由一次都沒寫；「我不知道」兩次都在瀏覽器端的事實。
  **Step 2 完成**（未 commit）：`/api/**` 學習者自己答對（理由「轉址不需要比對 Origin」，導師補精確版：GET 導航不帶 `Origin`，真正理由是最小權限）；接線選 2（private 方法＋`cors.configurationSource(...)`，見 `decisions.md`）。導師在 scratchpad 實測「bean 名字錯 → 預檢 200 但沒有 CORS header」（寫進 `traps.md`）。學習者要求「再給一次範本」（diff 格式不好複製 → 改成 5 段可直接貼的程式碼；之後給範本用可貼的段落）。`SecurityConfig` 與範本逐字相同；導師重跑 355 綠（347＋8）。學習者回「測試通過」沒貼輸出。`CorsPropertiesTest` 在 index 是 `AM`（IDE 自動 add）→ commit 前要 `git add` 最新版。
  **Step 3 完成**（未 commit）：`CorsIntegrationTest`（7：允許的預檢斷言 6 個 header、4 個被拒來源〔同 site 子網域、`http`、`.evil.com` 後綴、無關網站〕、401 帶 `Allow-Origin`＋`Expose-Headers`、60 次預檢不被限流）＋`IntegrationTestBase` 加 `app.cors.allowed-origins`（建議的註解行沒加）。「為什麼測 `url-app.sanzero.me.evil.com`」選對 A（回歸測試；理由沒寫，導師補）。紅燈實驗學習者**貼了輸出**：改成 `allowedOriginPatterns("https://*.sanzero.me")` → `blog.sanzero.me` 預檢 200、`Allow-Origin` 原樣回寫＋`Allow-Credentials: true`（問題 2 的攻擊實證）。導師重跑 362 綠、已改回 `setAllowedOrigins`。Step 4 由導師寫（分工 B）。
  **Step 4 完成**：導師寫 `.env.example`、兩個 compose、README（〈Errors〉加 CORS 403 例外、新節〈Cross-origin requests (CORS)〉）、`deploy.md`／`.zh-TW` 各一段；`docker compose config` 驗過三種情況（沒設 → `""`、本機 → localhost、prod 疊加 → `url-app` 蓋過 `.env`）。**導師失誤**：README 插入新節時把 `### Refresh tokens` 標題吃掉（replace 沒把舊字串放回），`git diff` 發現並補回——用 replace 插入內容時，新字串要含被取代的錨點。學習者審查回「通過」。
  **Step 5 完成**：學習者貼了經 nginx 的兩個 curl（允許 → 200＋6 個 header；`blog` → `Invalid CORS request` 403）與 smoke 10 行 ok；`check` 回「通過」沒貼，導師重跑 `BUILD SUCCESSFUL`。口頭驗收：第 1 題（刪掉 prod 那行會怎樣）答 A「啟動失敗」（錯：空清單是合法設定，只有格式錯的值才擋）→ 導師給推論＋追蹤表；第 2 題 **導師出錯**：選項 A 寫「只有 `preflight_shouldPass` 會紅」，實測（scratchpad）是 6 紅——名字錯時 4 個被拒來源的預檢也回 200（不是 403）、401 沒有 `Allow-Origin`，只有限流那個綠；學習者照導師的提示選了 A → 揭露並更正。**出「哪些測試會紅」的題目前，先在 scratchpad 跑一次那個改壞的版本。**
  觀察（整堂）：選擇題約 12 題，錯 1 題（口頭驗收第 1 題）；「我不知道」3 次，都是少一個事實（瀏覽器藏起沒有 `Allow-Origin` 的回應、`allowedMethods` 在問什麼、空清單算合法）→ 推論＋追蹤表或縮成選擇題都一次就懂。理由欄全堂只主動寫了 1 次（`/api/**`「轉址不需要比對 Origin」）；五題決策都選了導師推薦的選項，有一次自己說「判準和你一樣」。範本：diff 格式不好複製，要求改成可直接貼的段落。紅燈實驗這堂開始會貼輸出（Step 3）。下一步：P5-02（自訂 header 的名字定了之後加進 `allowedHeaders` 和 `CorsIntegrationTest` 的預檢）。
  結束後學習者說「感覺什麼都沒做，就是知道有 CORS 要處理，沒有 AI 就什麼都不是」→ 導師列出實際做了什麼與被代勞了什麼（範本近乎完整、決策都選推薦、理由多由導師補），提議 A 改上課方式／B 閉卷三題；學習者先要了三題的答案（預檢為何 401、為何不能 `*.sanzero.me`、少了 prod 那行會怎樣——都已給，**沒有閉卷作答**，quiz-me 候選題），然後要求範本不要那麼完整（寫進 `PROJECT-NOTES.md`〈互動偏好〉）。
- **P5-02 完成**（2026-12-13 開課，2026-12-14 完成，跳過暖身；沒有教案；Effort 表 xhigh）。問題清單：1 Set-Cookie 在哪一層、2 cookie 名字與 `Max-Age`、3 自訂 header（名字、檢查放哪、哪些端點、缺 cookie 時）、4 logout 清 cookie、5 CORS `allowedHeaders`、6 測試／`smoke.sh`／README／OpenAPI。分工選 **B**：`smoke.sh` 與 README 由導師寫、學習者審（只限本任務；導師推薦 C 未被採用）。
  **Step 1（決策）完成**：七個決策全在 `decisions.md`（「Set-Cookie 在哪一層組」「refresh cookie 的名字與 Path」「refresh cookie 的 `Max-Age`」「自訂 header 的名字」「自訂 header 的檢查放哪」「哪些端點要檢查」「cookie 沒帶時」）：`AuthController` 組 cookie；`__Host-refresh_token`、`Path=/`（推翻前置課的 `/api/auth`）；`Max-Age` = 登入剩餘時間（`TokenPair` 多一個欄位）；`X-CSRF-Protection: 1` 只查存在；`SecurityConfig` `.access(…)` 規則放在 `permitAll` 前；列舉 login／refresh／logout；缺 cookie → refresh 401 invalid-refresh-token、logout 204＋清 cookie。
  答錯／卡住的點：`__Secure-` 擋不擋得住兄弟子網域 → 「我不知道」兩次（少一個事實：blog 也是 https）→ 推論＋追蹤表；接著要求「`__Host-` 再解釋」→ 寄信比喻（整棟大樓 vs 單一門牌）＋三種寫法對照，確認題答對。login CSRF 三種送法選 C「只有 JSON 的 fetch 能登入」（漏了 `application/json` 觸發預檢）→ 三格追蹤表填對。其餘選擇題（層、tossing 能不能寫、登入誰的帳號、表單帶不帶 cookie）全對。
  觀察：理由欄前六題都沒寫（導師補）；**最後一題「哪些端點」自己寫了理由並選了和導師推薦不同的 2**（「register 不碰 cookie 不該被管到，之後新增要記得加」），之前追問了兩個好問題：「還有哪個 endpoint 要加？未來呢？」「login 也加的話是不是該獨立成 filter？」→ 導師答「清單怎麼寫才決定未來好不好加，跟哪一層無關」，並把三個清單選項合併成一題。
  **導師失誤：** 選項表寫「測試約 30 處 login 呼叫要加 header」——是 grep 字串的次數（含不走安全規則的 `RateLimitFilterTest` 16、`ProblemDetailResponseWriterTest` 2、`addFilters = false` 的 `AuthControllerTest`、預檢）；學習者追問「是測試裡 login 的部分都要改？」才在 scratchpad 實跑：紅 39、只要改 5 個檔 7 處 → 推薦從 2 改成 3（之後學習者仍選 2）。P4.6-01 已記過同一條（搜尋行為不是字串、先跑完整套件對數字），這次又犯。
  **Step 2 完成**（2026-12-14，未 commit）：步驟重排成 2 service 層 → 3 login／refresh 送 cookie → 4 讀 cookie＋header 規則＋CORS → 5 OpenAPI → 6 smoke／README／實打／commit（下面那行「下一步」的編號是重排前的）。`TokenPair` 加 `Duration refreshTokenExpiresIn`（OAuth `expires_in` 的命名，避開 HTTP 用語；`toString` 自己加上了它），`issueTokenPair` 回 `Duration.between(now, expiresAt)`；`AuthServiceTest` login 斷言 7 天、refresh 斷言 `ofDays(3).plusMinutes(30)`。型別題先選 `ZonedDateTime`（A），追問「controller 的『現在』從哪來」選對「要注入 `Clock`」後改選 `Duration`（導師推薦）。refresh 的期望值「看不懂你的意思」→ 時間軸圖＋兩段填空（3 天、30 分）答對。紅燈實驗貼了輸出：AssertJ 印成 `72H30M`／`168H`（導師預告寫 `PT72H30M`——AssertJ 的 Duration 表示法拿掉了 `PT`）。`check` 回「都通過」沒貼，導師重跑 362 綠。
  **Step 3 完成**（2026-12-14，未 commit——這一步刻意留 14 紅在 `RefreshTokenIntegrationTest`，與 Step 4 一起 commit）：`AuthController` 的 login／refresh 回 `ResponseEntity<TokenResponse>`＋Set-Cookie（private `refreshTokenCookie(String, Duration)`、常數 `REFRESH_TOKEN_COOKIE`，`__Host-` 的註解加在 helper 上）；`TokenResponse` 刪 `refreshToken`（維持 Lombok class，B-09 才轉 record）。導師 review 四點（常數名的 `HOST`、helper 註解、`ok()`、helper 名）學習者全採用。「`AuthControllerTest` 要斷言什麼才抓得到漏設屬性」選 C 對。學習者先問「說說實作 1 的細節」（給三部分大綱＋`handleLoginRequired` 骨架＋無關的 theme 示範）、「`TokenResponse` 要改嗎」，測試第一版用 `jsonPath(...).isEmpty()`（key 不存在時會失敗）→ 之後**明確要求「直接給我測試的 code，這裡需要文件才能寫，我完全沒接觸過」**→ 導師給兩個測試的完整程式碼（scratchpad 先跑過、spotless 過）＋`CookieResultMatchers`／`JsonPathResultMatchers` 文件連結與找法。紅燈實驗回「如預期」沒貼；`test` 回 362／14 紅，導師重跑確認 14 紅全在 `RefreshTokenIntegrationTest`。scratchpad 實測：`@CookieValue(required = false)` 沒有 cookie → null、空值 → `""`、兩個同名 → 第一個；必填缺 cookie → `MissingRequestCookieException` 400。
  **Step 4a 完成**（2026-12-14，未 commit）：refresh／logout 改 `@CookieValue(required = false)`，null 或空白 → refresh 丟 `InvalidRefreshTokenException`、logout 不呼叫 service；logout 回 `ResponseEntity<Void>` 204＋`refreshTokenCookie("", Duration.ZERO)`；刪 `RefreshRequest`／`LogoutRequest`（IntelliJ 刪除時已 `git rm`，`D `）與 `AuthRequestTest` 兩個 toString 測試；`AuthControllerTest` 9 個（logout blank 用 `@ValueSource({"", " "})`）。「哪個值會 500」選 A（只有 null）對。學習者要「看我的修改、說說測試細節」→ 導師 review 抓到 **logout 的 header 名寫成 `REFRESH_TOKEN_COOKIE`（不是 `SET_COOKIE`）**——沒有 Set-Cookie、cookie 清不掉、不報錯；`isEmpty` vs `isBlank`（`" "` 會進 service）——學習者改成 `isBlank`。給一個示範測試＋其餘大綱表。檢查點回「都如預期」沒貼，導師重跑 362／14 紅（全在 `RefreshTokenIntegrationTest`）、header 與 `isBlank` 都已修。scratchpad 4b 原型：365 全綠；規則移到 `permitAll` 後 → 3 紅（新的參數化測試）；`allowedHeaders` 少了 header → `CorsIntegrationTest` 1 紅。新測試必須帶有效帳密＋cookie：不帶的話 refresh 沒 cookie 本來就 401，測試證明不了規則。
  **Step 4b 完成**（2026-12-14，未 commit）：`SecurityConfig` 常數 `CSRF_HEADER`、規則在 `permitAll` 前（兩行註解）、CORS `allowedHeaders` 加上它；`RefreshTokenIntegrationTest` helper 改 cookie（`login()` 回 `MvcResult`、`refreshCookieOf`；導師給了 helper 的完整程式碼），7 處 `$.refreshToken` 清光；新參數化測試 `refreshCookieEndpoints_shouldReturn401_whenCsrfHeaderIsMissing`（帶有效 cookie＋帳密；建議的「為什麼帶有效值」註解沒加、方法寫成 `public`）；4 個檔的 login 加 header；`CorsIntegrationTest` 預檢加 `x-csrf-protection`。學習者三次要求細節（「說說步驟 2」「檢查 1～3、說說測試 4」「不懂『只讀 refresh token』」→ 改前／改後對照＋對照第 142 行一次就懂）。review：`.access(((…)))` 多一層括號（已改）。檢查點回「都如預期」沒貼，導師重跑 `check` 365 綠、`BUILD SUCCESSFUL`。
  **Step 3＋4 commit**：學習者 `e047a21 feat(auth)!: move the refresh token into an HttpOnly __Host- cookie`（含 `BREAKING CHANGE:` 段；第一次 `00ef442` 標題被 zsh 歷史展開吃掉 `!: `，導師給的指令用了雙引號 → 單引號 `--amend` 修好，未 push）。**還沒開 PR**：CI 的 `smoke` 仍讀 body 的 `refreshToken`，Step 6 改完 `smoke.sh` 再開。
  **Step 5（OpenAPI）完成**（2026-12-14；`check` 374 綠，導師重跑）：三個方法上加 `@Parameter`（header）、200／204 加 `@Header(SET_COOKIE)`、refresh／logout 刪 400、logout 加 401、刪三個 `@ResponseStatus`；`ApiDocsIntegrationTest` 加 4 個測試（9 案例）。定案與地雷見 decisions「OpenAPI 怎麼描述 cookie 與 CSRF header」、traps「swagger annotation 寫錯位置…」「`jsonPath` 少了 … 開頭」。
  開場題（哪幾項和行為不一致）選 1～5，第 5 項 `required: false` 其實是對的 →「OpenAPI 的 required＝少了就是格式錯誤」＋對照表後接受；「為什麼 springdoc 看不到 header」選 B 對；「三種錯現在的測試抓得到幾種」選 C 對。header 名來源選 B（推薦），沒寫理由。
  動手的錯（都能編譯，導師在 scratchpad 產生文件給他看）：`@Parameter` 放在 body 參數上（body 變成叫 `request` 的 header）；`example` 放 `@Parameter`（變數字）；`@Header` 沒 `schema`；logout description 打成 `‵`（中文輸入法）；description「缺少 Header」沒寫名字。**要求導師代寫 Set-Cookie 的 description**（導師只改了 login 那一行的字串，另兩段給在聊天裡）。測試第一版：`@CsvSource` 用空格分欄（3 紅 `ParameterResolutionException`）、`authy` 拼錯、`post("/v3/api-docs")`、兩處 jsonPath 少了 `$.paths…` 開頭（一處紅、一處 `doesNotExist` 永遠綠）、class 上多一個沒用到的常數。紅燈實驗 A（把 login 加進 cookieOnly 的 CsvSource，訊息要講 `requestBody`）、B（`example` 移回 `@Parameter`）都照預期並貼了訊息；B 忘了還原（導師在 grep 時發現）。
  **Step 5 commit**：`d94996e docs(auth): document the CSRF header and the refresh cookie in OpenAPI`——學習者要求導師補 refresh 401 的「沒帶 cookie」description 並代為 commit（只授權這一次；提醒過兩次沒自己補）。
  **Step 6 完成**（2026-12-14）：導師寫 `smoke.sh`（cookie jar `-c/-b`、`CSRF` 變數、awk 取第 6／7 欄、`REFRESH` 空值就 FAIL、第 10 步 `-b "$COOKIE=$REFRESH"` 明送）——先在另取名的 compose project（`-p p502smoke`、override 改 `container_name`、`image`、nginx `ports: !override`；`!reset [值]` 不會發布 port，第一次 curl 逾時）跑 10/10，並單獨確認：無 header login 經 nginx 401、Set-Cookie 經 nginx 屬性完整、未登出時明送 token 的 refresh 200（第 10 步的 401 不是假通過）；臨時 stack／volume／image 已刪。學習者本機 `--build` 後 smoke 10/10（貼了輸出）；導師 `check` 374 綠。
  兩題：「refresh 弄丟 Set-Cookie，腳本怎樣」選 A（`[ -n ]` 會 FAIL）錯——少一個事實：`-c` 只覆寫回應裡有的 cookie，jar 保留 login 那張（已用過），logout 用 hash 找到它照樣撤銷 family → 10 步全 ok（C）；追蹤表後「可以接受嗎」選 A（`AuthControllerTest` 已釘，smoke 只負責 `check` 看不到的）對，理由沒寫（導師補）。
  README 兩份（導師寫、學習者審「OK」）：Accounts、smoke 表＋header 一句、API 表＋header 一句、Errors 的 401／403、CORS header、Refresh tokens 段加 **The cookie**／**CSRF** 兩條、刪 limitations 的「JSON body」與過時的「No CORS configuration」。**發現 P5-01 缺口：`a5f2bc7` 只改英文 README，中文版沒有 CORS 段與純文字 403 段** → 學習者選 A：導師翻譯、獨立 commit（導師用 scratchpad patch＋`git apply --cached` 拆出）。`CLAUDE.md`（學習者同意）：CORS header 清單、Refresh tokens 改 cookie＋刪 `AuthRequestTest` 句、新增「Refresh cookie (P5-02)」條。
  commits（學習者）：`07387ba docs: translate the CORS section into the Chinese README`、`5d148b7 test(smoke): …`、`0ad889c docs(auth): document the refresh cookie and the CSRF header`。
  **口頭驗收（xhigh，學習者切了 effort）**：三句講解題學習者回「你來回答」→ 導師給答案（token 在三個時間點的位置圖、`__Host-` 擋寫入／header 擋送出、規則移到 `permitAll` 後 → 3 紅）。邊界題「剩 0.4 秒 → `Max-Age=0`」選 B（無害）對，沒寫理由（導師補）。驗收標準 7 條全過；唯一的小地方：`logout_…_whenCookieIsMissing` 斷言了 `verifyNoInteractions` 名稱沒說 → 學習者改名，`1e9bc56 test(auth): name the missing-cookie logout test after its assertions`；導師重跑 `check` 374 綠。學習者勾了 checkbox。筆記收尾、導師檔案與 checkbox 一起由學習者 commit；之後開 PR（dev → main，`smoke` 會跑新腳本）。
  收尾時導師發現 `docs/deploy.md`〈Refresh token reuse〉「沒有 app log 的 401＝過期或不存在」已不完整（沒帶 cookie、沒帶 header 也是）→ 學習者同意改；中文 runbook 根本沒有這段（P4.7-03 `8d46343` 只改英文）→ 學習者同意導師翻譯補上。
  剩下：Step 6（導師寫 `smoke.sh`：cookie 檔＋header，「logout 後 refresh」要明送舊 token，因為 logout 已清掉 cookie jar；README 兩處 API 表／main flow／Refresh tokens 一節，學習者審；本機 compose 實打；`check`；commit；`CLAUDE.md` 補 P5-02 決策與「新增讀寫 refresh cookie 的端點要加進 `SecurityConfig` 清單」、`AuthRequestTest` 那句改寫；開 PR）→ 口頭驗收（xhigh）→ 筆記收尾。導師檔案（`.claude/` 三個、筆記草稿）都還沒 commit，Step 6 一起。
  （Step 1 結束時寫的原始計畫，步驟編號已過時；以上面的進度為準）下一步（實作，照這個順序）：Step 2 login／refresh 送 cookie（`ResponseCookie` 介紹卡；`TokenPair` 加剩餘效期、`TokenResponse` 只剩 access token；`AuthServiceTest`、`AuthControllerTest`）→ Step 3 refresh／logout 讀 cookie（`@CookieValue` 介紹卡；null 處理、logout 清 cookie 要 `Path=/`；`SecurityConfig` 規則＋CORS `allowedHeaders`；刪 `RefreshRequest`／`LogoutRequest` 與 `AuthRequestTest` 對應部分；`RefreshTokenIntegrationTest` 改 cookie、5 個檔加 header、`CorsIntegrationTest` 預檢加 header、三個「沒帶 header → 401」）→ Step 4 OpenAPI（`@Parameter` header、Set-Cookie 回應 header、`ApiDocsIntegrationTest`）→ Step 5 導師寫 `smoke.sh`（cookie 檔；「logout 後 refresh」要明送舊 token，因為 logout 已把 cookie 清掉）與 README，學習者審；本機 compose 實打、`check`、commit；`CLAUDE.md` 補 P5-02 決策與「新端點要加進清單」。

- **P5-02 追問（2026-12-15，任務已完成，沒有 commit）**：學習者要 `__Host-` 的具體說明，接著要「瀏覽器、網頁、cookie、JavaScript 怎麼一起工作」的全貌。給了：一句話＋從「只屬於這台 Host」推三條規則、Domain 的送出範圍表、四角色表與方框圖、登入流程表、三種攻擊總表，再各用一張時序圖。學習者回饋「用時序圖就滿好理解的」；看到大段規則時問「這麼多我怎麼記的起來」。答對：`.path("/api/auth")` → B（瀏覽器丟掉、login 照樣 200）；`Domain=url.sanzero.me` 會送到 `api.url.sanzero.me`；分頁開著時 XSS 能停用短網址（A）；tossing 寫入時分頁不需開著（B）。學習者指出「`HttpOnly` 擋不住 XSS 做壞事、只限制損失」從單一做法的圖上看不出來 → 改用 cookie 與 localStorage 兩種做法的時間軸對照。
  - 導師失誤 1：把「JS 拿不到 refresh token」全算在 `HttpOnly` 上；前端在 `url-app`、cookie 屬於 `url.sanzero.me`，JS 本來就看不到 → 當場更正，筆記 §1 補一點。
  - 導師失誤 2（P5-02 課中，今天實測發現）：說 blog 的自動表單 CSRF 會讓 logout／refresh 生效；實際上 Spring `CorsFilter` 對帶了不允許 `Origin` 的實際請求回 403，到不了 controller → 更正 `decisions.md`（自訂 header 一條）與筆記 §1。CSRF 的時序圖要畫三道關卡：SameSite（瀏覽器）、`CorsFilter` 看 `Origin`（伺服器，隱性）、自訂 header（伺服器，明確）。

- **P5-03 完成**（2026-12-15 開課並完成，跳過暖身；沒有教案；Effort 表 high，學習者開課時切到 high）。問題清單：1 框架與建置工具、2 套件管理（工具、Node／pnpm 版本、install 腳本）、3 目錄結構、4 `ci.yml` 前端 job、5 Dependabot `npm` ecosystem。分工：`frontend/` 導師寫、學習者審（前置課定案）；第 4、5 項學習者選 **B**（導師寫、學習者逐段審；導師推薦 A 未被採用）。
  已定：1 React＋Vite＋TS（理由自己寫了「業界案例多、AI agent 參考多」，「不選 4」沒寫）；2 pnpm 12.28.0（只回「選 3」，理由導師補）；3 依功能分＋oxlint 方向規則（明知推薦 1 仍選 2，理由「很想選」；中途問「api 就是純 TypeScript？沒用其他套件？」——好問題，答：只用 `fetch`／`navigator.locks`，axios／openapi-typescript 留給 P5-04）。
  導師失誤：問題 2 的選項 3 寫「沒驗證過 Dependabot 支援 pnpm 11」就出題，學習者選了它之後才查（github/docs 原始檔：支援）→ 下一則更正。**選項的代價先查證再寫，不寫「未驗證」就出題。**
  骨架（導師寫）：範本去掉示範內容；`packageManager`、`.node-version`、`lint --deny-warnings`、`.oxlintrc.json` 方向規則、`vite.config.ts` 的 `strictPort`（導師自己加：實測 5173 被佔用時不加會換到 5174、加了直接失敗——CORS 只允許 5173）、`frontend/README.md`。學習者檢查點只回「完成」沒貼輸出 → 導師重跑：install／lint／build 都過。
  問題 4：學習者先問「main ruleset 是什麼」（自己在 P2.5-07 建的，忘了名字）→ 直接解釋＋`gh api` 查現況表，然後選 1（理由沒寫，導師補）。問題 5 選 1（理由沒寫，導師補）。
  學習者審 dependabot diff「OK」→ 自己三個 commit（`e3452df`、`c3e4cf2`、`d675637`）→ 請導師開 PR #42（導師 push `dev`）：`frontend` 19s、`test` 2m34s、`smoke` 2m27s 全綠。log 揭露導師說錯「`setup-node` 每次取最新 patch」（`Found in cache` 26.13.1）→ 更正、出題，學習者選 1 維持現狀。學習者合併（`2db113e`）、自己在 ruleset 加 `frontend`（`gh api` 確認 `integration_id` 15368）。筆記 `P5-03-frontend-skeleton.md`。
  觀察：五題決策＋兩個小題，理由只主動寫了 1 次（問題 1）；兩次問名詞／範圍（「api 是純 TypeScript？」「main ruleset 是什麼」），都是好問題。問題 3 第一次不選導師推薦、明說原因是想練。檢查點又只回「完成」沒貼輸出（導師重跑確認）。
  導師失誤 2：問題 5 說 Node patch 每次取最新，沒看 `setup-node` 的預設（`check-latest: false`）。**說「X 會自動拿到新版」前，先查它的預設是快取還是查詢。**
- **P5-04**（2026-12-15 開課、2026-12-18 完成，跳過暖身；沒有教案；Effort 表 xhigh，學習者開課後自己切到 xhigh）。學習者自評 TypeScript 程度 B（會 `async/await`、`fetch`，型別不熟）。問題清單：1 token 放哪＋頁面載入、2 每個請求帶什麼、3 401 → refresh → 重試一次（同分頁多個 401）、4 多分頁 Web Locks、5 錯誤分流（`type`、`Retry-After`、`X-Request-ID`）、6 怎麼驗證（本機怎麼跑＋要不要測試工具）。順序調整：問題 6 前半（本機）提到實作之前。
  **已定（設計）**：問題 1、2、6（前半：環境檔與 build 時檢查；後半：Vitest），見 `decisions.md` 的五條 P5-04；Step 5 的「測試之間重設 module 狀態」選 1（`vi.resetModules`＋動態 import）。**分工改了（2026-12-17）：`frontend/` 全由導師寫、學習者逐段審**（`decisions.md`〈前端分工與任務〉）。
  **已做**：環境檔、`checkApiBaseUrl`、Vitest（commit `416f9d4`）。**Step 5 完成（2026-12-17）**：導師寫 `src/api/client.ts`（`apiFetch`、`login`、不 export 的 `refresh`、`restoreSession`）＋`client.test.ts`（12 綠；scratchpad 改壞 4 種——`credentials` 放 `...init` 前、`Bearer null`、所有 401 都登出、refresh 漏 CSRF——各至少 1 紅）＋`ci.yml` 的 `Unit tests` 步驟＋`vite.config.ts` 的 `server.host: '127.0.0.1'`（WSL2 的 `[::1]` 陷阱，見 `traps.md`）。逐段審 4 題，第 1 題錯一次、其餘全對。Chrome 手動驗證（Console `await import('/src/api/client.ts')`）：login → F5 → `restoreSession` 得 `'loggedIn'`；刪 cookie → `'loggedOut'`。commit 由學習者做（指令在對話裡給了）。
  **Step 6（問題 3）完成（2026-12-17）**：決策 3a 選 2、3b 預測答對、3c 選 1＋補強、3d 預測答對＋通知選 1（見 `decisions.md` 三條 P5-04 問題 3），四題決策都只選了選項，理由導師照句型補。導師寫：`send`（不重試，login／refresh 直接用）＋`apiFetch`（帶 token 的 401 → `refreshOnce` → 重試一次；補強：token 已被換過就直接重試）＋`refreshOnce`（single-flight，`.finally` 清）＋`refresh` 在 `try` 外套用結果（`loggedOut` 清 token、通知；`unavailable` 保留 token）＋`subscribe`／`getSessionState`（`SessionSnapshot` 多一個 `'loading'`）。測試 25 綠；scratchpad 改壞 9 種各至少 1 紅。插曲：重試無限迴圈的改壞版讓 Vitest 卡死（只在 microtask 打轉、計時器永遠輪不到，`testTimeout` 也停不了）→ 假伺服器加「refresh 超過 10 次就讓 fetch 失敗」。逐段審 4 題全對（`accessToken === null` 不 refresh、沒清 `refreshing` 的後果、套用結果在 `try` 外、`settle()` 再放行 refresh）；第 2 題的選項文字「每 15 分鐘壞一次」不精確，已更正為「第二次過期後一直壞」。Chrome 手動驗（登入後等 18 分鐘，`Promise.all` 兩個 `apiFetch`）：`[200, 200]`；nginx log 07:34:44 兩個 401 → 一個 refresh 200 → 兩個 200（導師讀本機 nginx log 確認次數，學習者沒回報 Network 的次數）。commit `b4b5fd6`（學習者）。
  **Step 7（問題 4）完成（2026-12-17）**：Web Locks。預測題「排隊的分頁帶哪個 cookie」答 A（開始時的 R1）→ 縮成「R1 能存在哪」答對；4a 選 1（照樣 refresh）、4b 預測答對＋選 2（等鎖 15 秒、請求不取消）、4c 選 1（沒有 `navigator.locks` 不退回）——三題都只選了選項，理由導師照句型補（見 `decisions.md`〈跨分頁的 refresh 鎖〉）。學習者照提醒切 xhigh 做決策、切回 high 做逐段審。導師寫：`refresh()` 包 `navigator.locks.request`＋抽出 `callRefreshEndpoint`；測試 3 個（兩分頁同時還原、等鎖上限、沒有 `navigator.locks`），28 綠；scratchpad 改壞 7 種各至少 1 紅（「等鎖不設上限」會讓鎖留到下一個測試、連帶紅一個，預期內）。另實測：拿掉鎖＋拿掉假伺服器的 `await settle()` → 兩分頁測試照樣綠（拿來出逐段審第 2 題）。逐段審 3 題全對（送出就放鎖的後果、假伺服器延遲的用途、`init.signal` 斷言不多餘）。Chrome 手動驗：兩個視窗並排、`setTimeout` 對準同一個整分鐘呼叫 `restoreSession()` → 兩邊 `loggedIn`；nginx log 11:48:00 兩個 refresh 200、無 401，app log 無 reuse WARN（導師讀）。dev server 從 Windows 端先用 `curl.exe` 確認過。commit 由學習者做。
  **Step 8（問題 5）完成（2026-12-17）**：錯誤分流。學習者照提醒切 xhigh 做決策。預測題：5b「nginx 502 頁面拿到什麼」答 B（502＋HTML）→ 縮成「沒有 `Access-Control-Allow-Origin` 的回應」答對；「`fetch` reject 時 POST 有沒有建立」答 A（一定沒有）→ 看時間線縮成「回程斷線時 DB 有沒有這列」答對；5c「429 有沒有建立」、5d「漏列 expose header 讀到什麼」直接答對。決策：5a 選 2 結果物件（不採導師推薦的 1 丟例外）、5b 選 B（`kind`）、5c 選 2（不自動重送）、5e 選 3（`network`／`loggedOut`）——都只選了選項，理由導師照句型補（見 `decisions.md`〈錯誤分流：失敗交給頁面的形狀〉）。導師寫：`ApiResult`／`ApiError`／`HttpError` 型別、`trySend`（只包 `send`）、`sendWithRefresh`（原 `apiFetch` 的邏輯）、`apiFetch<T>` 回傳結果、`toResult`／`toHttpError`／`readProblem`／`parseRetryAfter`／`parseFieldErrors`、`login` 回 `ApiResult<void>`；測試 41 綠（新 13）；scratchpad 改壞 13 種各至少 1 紅（第一版「2xx body 讀不出來」的改壞把 `catch` 換成 `finally`，等於每個成功都回 `network`、紅 13 個——改壞本身寫錯，重做成 `throw` 後紅 1 個）。逐段審 4 題：前 3 題（`try/catch` 包整個的後果、① `accessToken === null` 的意思、2xx 讀不出來為何 `network`）答對；第 4 題「`await login()` 後直接跳頁，TypeScript 擋不擋」答 B（編譯失敗）→ 導師在 scratchpad 實際 `tsc` 兩個函式，縮成「哪個報錯」答對 → 對策記給 P5-05（`traps.md`）。Chrome 手動驗：錯密碼 → `http`／`invalid-credentials`／`requestId` 有值；連打到 429 → `retryAfterSeconds: 21`；兩個 id 都在 nginx log 的 `rid=`（app 不替登入失敗寫 log）。commit 由學習者做。
  **Step 9（收尾＋logout）完成（2026-12-18）**：收尾驗收時導師發現 `logout()` 沒做（Step 1 的問題清單就漏了）→ 學習者選 1 補在 P5-04。學習者照提醒切 xhigh 做決策。決策 1 先問清楚「token 在 cookie 裡所以只清本機清不完整？伺服器重啟後登入還在？」才選 1，並主動加上畫面文字的要求（是網站的問題、不是操作錯誤、仍是登入狀態）；預測題「logout 和同分頁進行中的 refresh 撞上」答對；決策 2 選 2（同一把鎖）、決策 3 選 2（BroadcastChannel），兩題只選了選項，理由導師補（見 `decisions.md`〈前端的 logout〉）。導師寫：`logout()`＋`sessionChannel` 的 listener；測試 49 綠（新 8）；scratchpad 改壞 9 種各至少 1 紅。導師在 Node 實測鎖的交接順序後，拿掉選項 2 文字裡的「先等本分頁的 refresh 套用完」（沒有測試能釘住的死碼），逐段審開頭先向學習者說明。逐段審 2 題全對（排在 logout 後的 refresh 得 `loggedOut`；先廣播再通知訂閱者）。Chrome 手動驗（兩個分頁、Console import）：Offline 下 logout → `network`、仍 `loggedIn`；恢復後 logout → 另一個分頁自己印出 `loggedOut`、`restoreSession()` 得 `'loggedOut'`（學習者回「都如預期」，沒貼畫面）。commit 由學習者做。
  導師失誤：問題清單只照前端的動作想（載入、請求、401、多分頁、錯誤），沒對照後端 auth 的三個端點，logout 到收尾才補。**開課列問題清單時，把任務會碰到的後端端點逐一列出，每個都要有對應的問題。**
  **交給 P5-05**：App 依 `subscribe`／`getSessionState` 換頁，頁面不自己跳頁（`traps.md`）；每個呼叫依 `kind` 分流；logout 失敗的訊息照學習者的要求寫。CLAUDE.md〈Frontend skeleton〉還沒寫 `src/api` 的結果形狀和 logout（只在學習者要求時改）。
  Step 5 的觀察：三張介紹卡的預測題（`mockResolvedValueOnce` 用完、module 狀態跨測試、兩份 module）全對；決策題選 1 沒寫理由（導師照句型補）；拿到規格＋平行範例（氣象站 client）後說「很少寫 TS，JS 也很少寫」→「前端這裡都給你寫」。逐段審第 1 題（展開順序）答「所有請求都不帶 cookie」，縮成 Python `{**init}` 一題答對；login 漏 CSRF、拿掉 `try/catch`、檔頭靜態 import 三題直接答對。導師失誤：沒讀就覆蓋了 IntelliJ 建的 `client.ts`（index 是空殼 `AM`，工作區內容未知）→ 已告知可用 Local History 找回。**寫入學習者可能開著的檔案前，先 `git status`／讀檔。**
  答錯的點：token 放哪先答「我不知道，A（`useState`）」→ 縮成「`src/api` import `react` 時 lint 過不過」答對；login 漏 `credentials` 選「後端回 401」→ 縮成「login 讀 body 還是 cookie」答對，再給追蹤表。其餘選擇題（載入時 401 的意義、暫時錯誤不登出、F5／新分頁要 refresh、`Bearer null`、`VITE_` 前綴、缺值 build 照樣綠、`localhost` vs `127.0.0.1`）全對；主動寫理由 4 次（暫時錯誤、`Bearer null`、環境檔一致性、build 時檢查）。
  決策：`credentials` 選 2（不採導師推薦，理由「外洩多反而容易發現」經追問不成立後仍選，記為「感覺沒有壞處」）；環境檔先選「和後端一樣」，自己指出 2a 也不在根目錄、問業界做法 → 改選 Vite 模式檔；問「後端 `.env` 要不要搬到 `backend/`」→ 不搬（compose 的檔）。好問題：「換頁也要 refresh？」「部署會分兩台嗎？」「業界前後端設定怎麼管？」。
- **P5-05**（2026-12-18 開課、2026-12-19 完成，跳過暖身；沒有教案；Effort 表 high，學習者開課時是 xhigh，導師提醒可降）。分工照 `decisions.md`〈前端分工與任務〉：`frontend/` 導師寫、學習者逐段審，設計決策學習者拍板。問題清單（照 P5-04 的教訓逐一對照後端端點）：0 範圍（註冊、匿名建立）→ 1 前端路由 → 2 App 外框（四種登入狀態）→ 3 頁面怎麼驗證 → 4 登入／登出 → 5 輸出跳脫 → 6 我的連結（分頁排序狀態、時區、短網址怎麼組）→ 7 建立（alias、`expiresAt`、`network` 結果未知）→ 8 統計（UTC）→ 9 停用。
  **Step 1（問題 0–3）完成（2026-12-18）**：決策 0a 選 1、0b 選 2（不採導師推薦）、1 選 1（React Router 8.5.4）、2 守門元件＋2a 選 2（`history.state` 的 `from`）、3 選 2（元件測試＋手動）——除了問題 2 的預測題，都只選了選項，理由導師補（見 `decisions.md` 五條 P5-05）。問題 2 的預測題「誰換頁」先答「都可以」→ 縮成「別的分頁登出時誰把 `/links` 換掉」答對 B。介紹卡（React Router）的預測題「`<a href>` 會怎樣」答對。導師寫：`main.tsx`（`BrowserRouter`、載入時 `restoreSession()`）、`features/auth/useSessionState.ts`、`guards.tsx`（`RequireLoggedIn`／`RequireLoggedOut`，`replace`＋`from`）、`App.tsx`（載入中、連不上＋重試、路由表、導覽列、找不到）、五個只有標題的頁面、`App.test.tsx`（11 個；60 綠）；scratchpad 改壞 8 種各至少 1 紅。逐段審時先實驗再出題，發現「拿掉 `replace`」沒有測試抓得到 → 補測試（上一頁）。逐段審 3 題全對（`useState` 只讀一次、拿掉 `replace`、拿掉 `loading`）。Chrome 手動 5 步，學習者回「都如預期」，導師讀 nginx log 對上。筆記草稿 `docs/learning/P5-05-pages.md`（§1–4）。畫面文字用英文（導師預設，學習者沒有反對）。
  **Step 2（問題 4：登入、註冊、登出）完成（2026-12-18）**：學習者開課時照提醒從 xhigh 降到 high。決策 4a 選 1、4b 選 3、4c 選 3（不採導師推薦的 1，理由「前端要先檢查一遍」）——見 `decisions.md`〈登入、註冊、登出頁〉。預測題 2 題全對（201 後沒有登入；前端比後端嚴格的後果）；4b 先問「業界做法對應哪個選項」→ 導師更正 GitHub 的說法並承認是憑記憶。問「email size 最大只能 8？」→ 是表格讀錯（8 是密碼下限），導師附 `RegisterRequest` 兩行說明。導師寫：`validation.ts`、`shared/`（`formFailure`、`FormStatus`、`Field`、`useCountdown`）、`LoginPage`、`RegisterPage`、`auth/api.ts`（`register`）、`useLogout`＋`App.tsx` 導覽列的 Log out；測試 104 綠（新 44）；scratchpad 改壞 18 種各至少 1 紅；導師實測 Hibernate Validator 9.1.6 `@Email` 接受 `café@x.com`／`"a b"@x.com`、jsdom `type="email"` 拒絕。實作時發現表格的「登入 email 同註冊」會比後端嚴格（多了 255）→ 拿掉，審查開頭告知。逐段審 4 題全對（NFKC、register `network` 先登入、登出訊息要看 state、倒數用截止時刻）。Chrome 手動 6 步：白畫面 → 學習者貼 Console 的 `ReferenceError` → 導師的分兩次 Edit 造成（`traps.md`），`touch` 後正常；學習者回「都如預期」沒給 N，導師讀 nginx log 對到 register 201 → login 200、logout 204、register 409、login 401×4 → 429。學習者要求：所有頁面做完後，錯誤訊息改成右上角的 toast（選 D 延後）。導師失誤：Vite 白畫面（見上）；4b 業界說法憑記憶、GitHub 部分不精確。下一步：問題 5（輸出跳脫）。
  **Step 3（問題 5：輸出跳脫）完成（2026-12-18）**：預測題「`{originalUrl}` 含 `<img onerror>` 會怎樣」答 A（會執行）→ 少知道「`{}` 是文字節點」這個事實，直接給答案＋推論＋追蹤表；追問「要顯示 HTML 用哪個寫法、風險」只答了寫法，風險導師補。5b 選 1、5c 選 1（都同推薦、只選了選項；見 `decisions.md`〈輸出跳脫〉）。導師實測：React 19.3 擋 `javascript:`、不擋 `data:`；oxlint 三條規則預設沒開。導師寫：`.oxlintrc.json` 三條規則、`shared/ExternalLink.tsx`＋8 個測試（112 綠）；scratchpad 改壞 6 種各至少 1 紅。逐段審 1 題答對（允許清單 vs 禁止清單）。沒有 Chrome 手動（還沒有頁面用 `ExternalLink`，問題 6 的列表頁一起看）。下一步：問題 6（我的連結：分頁排序狀態、時區、短網址怎麼組）。
  **Step 4（問題 6：我的連結）完成（2026-12-18）**：6a 預測題答對、選 1；6b 選 1；6c 問「選 2 能不能解決 1 的問題」後選 1，並決定把 3 登記為 **B-28**（導師寫進 `analysis.md` Backlog）——見 `decisions.md`〈我的連結頁〉。導師寫：`shortLinkUrl`、`formatDateTime`、`links/api.ts`、`listParams.ts`、`LinksPage.tsx`（表格、分頁、空狀態、錯誤＋重試、擋舊回應）＋測試（145 綠，新 33）；scratchpad 改壞 16 種，第一輪「最後一頁仍顯示 Next」沒抓到 → 補測試後全部至少 1 紅。逐段審 3 題全對（第 2 題的選項描述不精確，導師更正為「卡在 Loading」）。Chrome 手動 9 步：Console 建 22 個連結（本機 DB 留下 22 列、序列前進）；學習者回「都如預期」，導師讀 nginx log 對到 201×22、429 自動等待、`page=0/1/8`、`asc`、DELETE 204——但第 4 步的轉址不在 log → 問了才補點一次，15:53:56 `GET /dk` 302。觀察：Console `import('/src/api/client.ts')` 一開始送出 5 個不帶 token 的 POST（401、沒有 refresh），推測是導師改過 `client.ts` 後頁面用的是 Vite 加時間戳的新 module、Console 拿到另一份（未查證）；學習者在 Console 登入後正常。下一步：問題 7（建立頁：alias、`expiresAt`、`network` 結果未知、匿名表單）。
  **Step 5（問題 7：建立頁）完成（2026-12-19）**：沒有暖身。預測題「`new Date('2026-12-26')` vs `'2026-12-26T00:00'`」答 D（應為 C）→ 少知道一條規則，直接給答案＋追蹤表，追問「只選日期框會在幾點過期」答對（8 點）；7b 預測題答對 C、理由跳過（導師補）；7c 預測題答對 B。7a 選 1（理由「簡單、不用處理時區」）、7b 選 1＋**冪等金鑰登記為 B-29**（導師寫進 `analysis.md`）、7c 選 1——都同推薦；學習者在 7c 主動提出「沒登入不該看到期限選單」→ 改了 0a（見 `decisions.md`〈建立頁〉）。導師寫：`expiry.ts`（364 天）、`createValidation.ts`、`api.ts` 的 `createUrl`、`CreatePage.tsx`＋測試、`shared/CopyButton.tsx`、`shared/ShortLink.tsx`（從 `LinksPage` 搬出，列表每列多 Copy）、`index.css` 的 `.created`；測試 172 綠（新 25）；scratchpad 改壞 17 種各至少 1 紅。導師原本想的「一年減一天」在閏日剛好等於上限（JS `setUTCFullYear` 進位、Java `plusYears` 退位）→ 改 364 天。逐段審 2 題全對（瀏覽器時鐘快 5 秒 → 400；401 只會是匿名）。Chrome 手動 9 步：第 1 步先看到 `Try again in 1653 s`——Step 4 Console 的 5 個匿名 POST 用完 `anonymous-create`（5、+1/h；限流排在匿名開關之前）→ 00:46 補回後重做看到「請登入」（`traps.md`）；其餘 nginx log 都對上。學習者沒反對的導師預設：alias 的 409／保留字錯誤放欄位旁、匿名表單下方說明＋登入連結、倒數超過 60 秒改顯示分鐘（記進最後一個 Step）。下一步：問題 8（統計頁：UTC 分組要在頁面上說明）。
  **Step 6（問題 8：統計頁）完成（2026-12-19）**：Effort high（表上 high）。預測題 3 題答對（07:30 算前一天、紐約 `Dec 12`、台北測試抓不到），理由都跳過、導師補；插曲「前端為什麼換不了日期」答 A → 正解 C。8a 選 1＋**`?tz=` 登記為 B-30**、8b 選 2（補充：之後換圖表套件）、8c 選 1——都同推薦（見 `decisions.md`〈統計頁〉）。學習者要求「去查文件」→ 導師查證業界說法：GitHub 成立、Google Analytics 要更正（一個資源一個時區，不是每人自己的時區，不能說「接近 4」）、Bitly 查不到。學習者問「為什麼前端換不了」→ 甲乙兩情況表＋時間軸圖。導師寫：`stats/api.ts`、`formatUtcDate.ts`、`StatsPage.tsx`、`index.css` 三段、三個測試檔、`App.test.tsx` 加 mock；說明句的寫法和選項表不同（UTC 以西說不清），審查開頭告知。scratchpad 改壞 16 種各至少 1 紅。**導師失誤：審查題「拿掉 key 比對、abc 的回應比 other 晚到會怎樣」時間順序出錯**——晚到的回應是 `current` 擋的，照題目畫面是對的；學習者答 A（症狀對，但發生在「abc 已載入完成再換頁」）。導師承認並實驗：拿掉 key 比對兩頁測試全綠 → 學習者同意補 → 兩頁各補一個測試（193 綠），拿掉後各 1 紅（`traps.md`）。Chrome 手動 6 步（含 DevTools Sensors 換時區），學習者回「都如預期」，導師讀 nginx log 對上（本機 DB 多一個帳號和連結 `p50501`）。每個 GET 出現兩次＝開發模式 `StrictMode`。下一步：問題 9（停用）。
  **Step 7（問題 9：停用）完成（2026-12-19）**：預測題答對 A（冪等，理由導師補）；9a 選 1、9b 選 2、9c 選 1，都同推薦、只選了選項（見 `decisions.md`〈停用〉）。導師實測 jsdom 沒有 `confirm`、`showModal`，查了 GitHub 刪 repo 的官方文件。導師寫：`links/api.ts` 的 `deactivateUrl`、`LinksPage.tsx` 的確認與只改一列、`index.css`、12 個測試（205 綠）；scratchpad 改壞 13 種各至少 1 紅。導師失誤：在 scratchpad 經 `pnpm` 跑測試改壞專案 `node_modules` 中繼資料（`traps.md`），審查開頭告知、請學習者重開 `pnpm dev`。逐段審 1 題答對（函式形式的 setState）。Chrome 手動 7 步「都如預期」，nginx log 對上。**學習者主動指出：訪客打開停用的短網址看到 410 JSON 不好** → 導師說明前端修不了（前端沒有載入），學習者決定登記 **B-31**（導師寫進 `analysis.md`）。下一步：最後一個 Step 8——錯誤訊息改成右上角的 toast（欄位錯誤留在欄位旁）＋ 429 倒數超過 60 秒改顯示分鐘；做完後補齊筆記（關聯圖、下一步）、拿掉「進行中」。
  **Step 8（toast＋分鐘）完成（2026-12-19）**：導師先盤點三類錯誤、查 GOV.UK／W3C／Material（Material 只有二手）再出題；8-1 選 3（只有單一動作失敗改 toast——把學習者原本「全部錯誤」的要求縮小，學習者同意）、8-2 選 1、8-3 選 1，都同推薦、只選了選項（見 `decisions.md`〈Toast〉）。導師寫：`toasts.ts`、`Toasts.tsx`、`useLogout`／`App.tsx`／`LinksPage`／`CopyButton` 改用 toast、`formatWait`、CSS、測試（221 綠，新 16）；scratchpad 直接跑 `node_modules/.bin/vitest`，改壞 13 種各至少 1 紅。逐段審 1 題答對（另一個分頁登出 → 只有 `Layout` 的 effect 看得到）。Chrome 手動 7 步「都如預期」，nginx log 對上（`DELETE dl` 204、另一分頁 logout 204、匿名 POST 401×5 → 429；本機匿名額度一小時內用完）。**P5-05 全部完成**：筆記補齊 §11–13、拿掉「進行中」；Effort 表刪掉 P5-05。學習者全程跳過理由的題目多（導師補），答錯的點：Step 5 日期字串規則（D→C）、Step 3 `{}` 是文字節點、Step 6 插曲（A→C）。導師失誤：Step 6 審查題時間順序、Step 7 scratchpad 經 `pnpm` 改壞 `node_modules`、Step 2 Vite 白畫面、業界說法憑記憶兩次（之後改為先查文件）。下一個任務：P5-06。
- **P5-05a**（2026-12-19 開課、同日完成，P5-05 完成後學習者提出「前端太陽春」；沒有暖身；Effort 表 high）。分工照〈前端分工與任務〉。範圍 A＋B；決策 1 Tailwind（不採推薦）；插曲：常見元件庫、shadcn vs Headless UI → shadcn；toast 保留自己的機制只換外觀（見 `decisions.md`〈前端視覺〉）。導師在 scratchpad 跑 `shadcn init` 被 auto mode 分類器擋下兩次（第一次的指令還在 scratchpad 做了假身分的 `git commit`），學習者核准後實測。
  **Step 1–3 完成（2026-12-19）**：`shadcn` 依賴移除（選 1）、預設代碼 `b5J4p96yu`、深色模式選 2（問 CSP → `theme-init.js` 外部檔）、版面選 1、名稱不變；導師寫：依賴與設定、`index.css`、`styles/shadcn.css`、`components/ui/` 10 個元件、`theme.ts`／`ThemeMenu`／`FormPage`／`ErrorAlert`／`FieldLayout`、每一頁改樣式、9 個主題測試（230 綠）。學習者 Chrome 看過「都如預期」，接著要求 Copy、Deactivate、Stats 改成圖示（見 `decisions.md`）。學習者先 commit。
  **Step 4（學習者看截圖再調整）完成**：表格 A＋B＋C＋D（含導師的錯：動作圖示上下疊）、導覽列顯示登入者（解 JWT `sub`，B-32 登記）、Expires after 換 shadcn Select（jsdom 實測可行）——見 `decisions.md`〈前端視覺〉。最後 243 個測試綠、lint、build 過；mutation：日期分行 1 種、email 解碼 2 種、Select 1 種，各至少 1 紅。學習者這個任務全程主動提出需求（陽春、元件庫、toast 換不換、CSP、icon、寬度、登入者、Select），決策大多同推薦；兩次不採推薦（Tailwind、深色模式切換）。導師失誤：動作欄 `flex-wrap` 讓「並排」變成上下疊；「連不上伺服器」頁兩個 `max-w`（`traps.md`）。學習者說「目前沒有其他要調整的了」→ 收尾。下一個任務：P5-06。
- **P5-06 進行中**（2026-12-19 開課，跳過暖身；沒有教案；Effort 表 xhigh，開課時 high，決策題前學習者切到 xhigh）。分工 A（學習者寫 `frontend/` 以外的檔案）。**Step 1 完成（託管）**：1 選 1（VM 的 nginx）、1b 選 B（另開 `frontend` 容器），見 `decisions.md`〈前端託管〉。學習者說「看不懂選項 1 的做法」→ 導師把選項 1、2 各拆成 (a)～(e)＋一張圖，之後一次選定。導師失誤：第一版選項表把 server block、`try_files`、A 紀錄、Full (strict) 都塞進一格，沒有先講機制。**Step 2 完成（`frontend` 容器）**：2-1 學習者寫 `.dockerignore` 和 build 階段（問「怎麼讀 package.json 的版本」→ 導師講 `node -p`＋`$( )` → 學習者要「直接給指令」→ 給了那一行），註解由學習者要求導師加；層快取預測題答對（B）。2-2 決策選 B（見 `decisions.md`），`try_files` 預測題（`/assets/missing.js` 拿到 200＋HTML）答對、`=404` 填空答對、`theme-init.js` 為何不能快取一年答對（A）；`nginx.conf` 和第二段學習者說「給你操作」→ 導師寫（學習者已先刪 `user`、改 `pid`）。審查題「刪掉暫存目錄何時出錯」答對（啟動時）。2-3 學習者自己寫 compose 的 `frontend` 服務，檢查點全過（`docker compose exec nginx wget … http://frontend:8080/login` → 200＋`no-cache`）。導師失誤：說「1024 以下的 port 要 root，所以 8080」——Docker 在容器設 `ip_unprivileged_port_start=0`，非 root 也能開 80；實測後更正註解與決策（8080 只是慣例）。學習者 commit 了 Step 2。**Step 3 完成（前面 nginx 的 `url-app` server block）**：3-1 server 選擇預測題答「我不知道」→ 拆小後答錯 → 導師給答案（沒有區塊相符 → 第一個區塊），「寫上面還是下面」答對；3-2 憑證決策選 A（見 `decisions.md`），log 預測題（`rid=-` 會誤判）答對；`default.conf`（`log_format frontend`、`url-app` 區塊排在後面）和 compose 的 `depends_on: frontend` 學習者說「給你操作」→ 導師寫；`nginx -t` 過。3-3 學習者的手動驗證第一行是 `0`：curl 在 nginx 重建後立刻送出，log 沒有前兩個請求 → 導師重跑是 `1`／`404`、log `host=`（第二行那個 404 是誰回的無法確定）。`smoke.sh` 第 7 段學習者自己寫：第一版有 `-X POST`（實測 405）和 `[ grep … ]`（`[` 報錯 exit 2 → 永遠 FAIL），導師指出後改對，smoke 12 步全過；README 第 11、12 列學習者說「給你加」→ 導師加。導師失誤：說明 body 檢查的理由時寫了一句講不清楚的話（「短碼剛好叫 login 時 app 也可能回 200 以外的轉址」），下一則更正。學習者 commit 了 Step 3（`ad095f3`）。**Step 4 完成（CSP 與安全 header，2026-12-20，新 session「繼續 P5-06」）**：4-1 放哪一層選 A（`frontend` image 的 `nginx.conf`，同推薦）；CSP 預測題「只寫 `default-src 'self'` 時 fetch API」答「我不知道」→ 拆成比較 origin 三部分後答對；學習者說「CSP 給你寫」→ 導師寫；Base UI `<style>` 預測題答 A（錯：以為 CSP 只管 script）→ 導師給答案；4-2 學習者連問「1 壞掉怎麼修」「1b 的代價」「有需要這麼嚴格嗎」→ 導師兩次改推薦（1 → 1b → 3），假畫面預測題答 A（錯：以為沒有 inline style 就排不出版面；CSP 不管 `class`）→ 導師給答案，選 3；4-3 照推薦（`nosniff`＋HSTS 一年）；`add_header` 繼承預測題答對（B）、404 要 `always` 答對（B）。導師寫 `frontend/nginx.conf`（`add_header_inherit merge;`＋三行 `always`）；學習者說「smoke.sh 給你寫」→ 導師寫 `expect_security_headers`（200 和 404 各查一次），本機 stack 實測全 ok，拿掉 `merge` 那行 FAIL 在 `frontend page`，已還原並重 build；README 第 11、12 列導師順手補上 header。本機 smoke 多留了 3 組 smoke 帳號與連結（三次執行）。**沒做的驗證：瀏覽器在 CSP 下實際跑頁面**——本機 `frontend` image 的 API 網址是正式站、Chrome 也連不到 `url-app` 區塊（`server_name` 只有 `url-app.sanzero.me`），改到 Step 6 部署後在 Chrome DevTools console 逐頁確認沒有 `Refused to …`（含打開 Expires after 選單）。導師失誤：第一則說「依賴套件被植入惡意程式碼，CSP 設好就跑不起來」（打包進 bundle 就是 `'self'`），下一則更正；4-2 先推薦「最嚴格」卻沒算它多擋住什麼，學習者追問後才算出幾乎沒有。**Step 5 完成（CI build／push `frontend` image，2026-12-20 同一 session）**：needs 預測題答 B（對，沒寫理由→導師補：Vitest 只在 `frontend` job，smoke 的 Dockerfile 只跑 `pnpm build`）；決策 5-1 選 2（另開 `frontend-image` job）、5-2 選 B（`needs: [frontend, smoke]`），都同推薦、只選了選項，見 `decisions.md`〈前端託管〉；gha 快取 scope 預測題答對（B，互相覆蓋）。job 學習者說「給你操作」→ 導師寫，學習者審「OK」。導師失誤：檢查點預告 actionlint「沒有輸出」，實際有 3 則 `SC2016:info`（Summary 的 Markdown 反引號，舊 job 本來就有）——預告前沒先對現有檔案跑一次。job 只在 push 到 `main` 時跑，第一次實跑在 Step 6。本機留下 `rhysd/actionlint:latest` image。**下一步：Step 6**。之後：Step 6 DNS、Origin CA 憑證、部署、驗證正式站 CORS；Step 7 runbook 兩份。
