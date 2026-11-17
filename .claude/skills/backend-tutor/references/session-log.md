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
