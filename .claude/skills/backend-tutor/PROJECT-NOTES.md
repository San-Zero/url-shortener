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
- **通用教法已升級到 SKILL.md（2026-11-03）**：〈回覆格式〉〈術語規則〉〈新工具教學〉〈圖解〉、Step 2 多步驟任務、
  Step 5 出題規則、If the Learner is Stuck。來源是 P3.5-08～P4-03 反覆出現的觀察：推論出錯時「一行推論＋逐步追蹤表」每次一次就懂
  （9 堂課都有）；開放題常答「我不知道」、選項題幾乎全對；理由欄常被跳過；一則兩題只答第一題；術語／縮寫沒定義就出題；
  情境切換與插入舊主題時覺得「這個章節有點亂」；新工具要細到「骨架 → 一個案例 → 檢查點 → 其餘案例」；
  學習者回饋回覆有時太擠、看不懂導師的自造詞、沒碰過的 Spring 寫法要先介紹或給範本、希望教學時有圖。下面只留這個專案特有的內容。
- **互動偏好（P3-01 起）：**
  - 測試寫完後常**明確要求**導師「在測試加上註解」——只加註解、不改程式碼，並用 formatter 預覽
    （`spotlessApply -PspotlessIdeHook=<abs path> -PspotlessIdeHookUseStdOut`）確認格式。也會要求替新測試加 Javadoc、分段 commit、
    補其餘測試案例、「直接提供我 commit message」（只給訊息與 `git add` 指令，由學習者自己 commit）。**每次都只授權那一次，不延伸到下一堂課。**
  - 實作要點逐步索取：「說說 Step N 的實作細節」。
  - 註解要精簡（P3.5-04 回饋）：每個事實只寫在「有人會在那裡做出危險改動」的那一處，只寫「為什麼／改了會壞什麼」，一個區塊約 1–3 行；
    推理過程留給學習筆記。被否決的做法要講具體（意圖＋後果）。學習者會自己檢查註解讀不讀得懂（P3.5-08 起）。
  - 常要求跳過暖身（P3.6-03 起）。
  - 會直接問沒看懂的輸出或結論（「`000` 是什麼意思」「差別在哪裡？」）——好習慣，也抓到過導師檢查點的缺陷。
  - 決策題喜歡看「業界實際範例＋最佳實踐」（P4-03：RFC 原文＋Zalando／Google／Stripe／GitHub 對照表有效）。
- **內容弱點（候選 weak-spots）：**
  - **執行緒安全**（P3.6-05）：忘了 P3.5-03「`Policy` 不存欄位」；`isValid` 裡 `this.count = …` 答「安全」。兩執行緒交錯的追蹤表有效；
    規則句「共用物件的欄位放設定、單次請求的狀態放區域變數」。
  - **六角架構的依賴方向**（P3.6-06）：「哪個位置違反」附選項表仍答「我不知道」。
  - **漏看中間層、少知道一個事實**（P3.6-06、P4-01～03；預測題＋實測表有效）：Lombok constructor 不走 setter；NPE 會先被 Jackson／Spring 包兩層；
    `./gradlew build` 在 Docker 裡需要 daemon（Testcontainers）；「app 執行的檔案 app 就能改」（執行 ≠ 擁有）；「JVM 看不到容器限制」；
    binder 照抄字面佔位符；compose 把沒設的變數換成空字串；`set -a; source` 會 export 整份 `.env`；curl 收到 503 也是 exit 0；
    Lettuce 不在啟動時連線；`sendError` 會走 error dispatch；同一例外型別兩個 `@ExceptionHandler` → 啟動失敗（不是隨機、也不是編譯錯誤）；
    `RuntimeException(cause)` 的 message ＝ `cause.toString()`；層快取「一層重跑、後面全重跑」也適用於 `RUN`。
  - 問「差別」會答成「原因」（P3.6-02）→ 用「A 證明了什麼／B 證明了什麼」的對照框架問；通則題會先只描述眼前這一側 → 給填空句一般化。
  - 卡住時會提「縮小允許的輸入」繞開問題（P3.6-01：不會寫 message → 只收 ASCII）→ 用驗收標準＋使用者代價拉回，讓它變成有意識的政策選擇。
    政策題曾用技術理由回答 → 先問「它保護誰」（P3.6-02 起已改善，會從「誰付代價」回答）。
  - 測試初稿會混案例（P3.6-04：empty／blank 互換、第二案例混入 email 期望值、`JsonNode.get` 當路徑）→ 先給術語定義（empty vs blank）再給骨架。
  - 會提前做後面的步驟（P3.6-03：Step 4 前先改 YAML）→ 步驟表標「這步之前不要動 X」。
- **環境與工具造成的錯：**
  - **IntelliJ 沒存檔**（P4-02）：兩次 `up` 都讀到舊的 compose 檔 → 改設定的步驟要把「確認磁碟上的檔案」寫成獨立檢查點，標「沒看到就別往下」。
  - 貼上指令時多出 `\;`（P4-02）。
  - IntelliJ rename 可能連 markdown 一起改（P4-03：PROJECT-NOTES 的 `FieldViolation` 被改成 `ValidationProblemSchema`，已還原）。
    **P4-04 再犯（導師事先提醒過取消勾選仍發生）**：`findByShortCode` → `resolveForRedirect` 改了 10 個 .md（筆記歷史被竄改）＋
    `UrlServiceTest` 兩行講 **repository** `findByShortCode` 的註解（同名方法在兩個 class）→ `git restore` md、手動改回。
    → rename 步驟的檢查點固定加 `git status --short`（不得出現 .md）＋ `git diff` 搜尋被改的註解。
  - 改註解時多刪仍成立的句子、漏刪過時的句子（P4-03）→ 改註解的 checklist 寫明「換掉哪幾行、保留哪一行」。
  - snippet 的關鍵值要寫進程式碼（P3.6-06：專屬 email 只寫在大綱註解，學習者照抄既有測試的 email → 撞名）。
- **導師失誤（不要再犯）：**
  - P4-01：說 `gradlew dependencies` 會預先下載 jar（錯，只有 POM——`--offline` 實測抓到）；curl 檢查點沒加 `--max-time`；
    說 `000`＝「連不上（拒絕）」（這台是逾時）；scratch build 預熱了整台 builder 共用的 BuildKit 快取，學習者沒經歷冷 build →
    **在學習者機器上做 Docker 實驗前，先想清楚會不會改變學習者之後要觀察的結果（必要時讓學習者先跑），並主動告知。**
  - P4-02：Step 5 開頭寫 app `"8080:8080"`（同一則改成 `127.0.0.1`）；6a 的 `/readyz` 檢查點只驗得到 DB 那行（Redis 那行到 6e 才驗）；
    `ports:` 那題沒先定義「發布」「`0.0.0.0`」就出選擇題。
  - P3.6-04：「HV」（Hibernate Validator）沒定義就用，還寫進註解。
  - P4-03：用「`switch` 兩個 `case 1:` 編譯不過」類比啟動期失敗 → 學習者記成編譯錯誤。**類比要對齊「何時失敗」。**
  - P3.6-01：步驟表與文字說明矛盾（Step 2／3 的「轉綠」）造成因果混淆。
  - P4-06 → B-17 抓到：README 兩份、deploy.md 兩份寫了 `curl -sI .../hello  # HTTP/2 302`，**從沒跑過**——HEAD 不在 `permitAll`（只放 GET）→ 401。
    B-17 任務原文「用真帳號建立 `/hello`」也沒想到 alias 永不釋放（P4-04）→ 只能 SQL 改擁有者。**寫進文件的指令一律實跑一次；寫任務描述時對照已定案的不變式。**
  - B-17 開場直接丟問題清單＋選擇題，學習者回「我看不懂這次 Backlog 要解決的問題」→ 維運類任務先用白話故事（「從只有自己用變成公開」、詐騙流程圖），再出題。
  - P4.5-02：斷言 filter 行為前沒讀 `shouldNotFilter`（說「`RateLimitFilter` 對每個請求都算 `clientKey`」）；benchmark 只量了健康狀態，漏了「DB 卡住、背景執行緒全卡在 INSERT」；
    檢查點的紅綠數與測試總數沒逐案算（恆等案例在空殼下本來就綠、`@CsvSource` 每列算一個測試）。**量效能時連故障狀態一起模擬；檢查點的預期數字逐案數過再寫。**
- **正面紀錄：** 檢查點（「暫時刪掉 → 確認紅 → 改回來」、compose curl）全部自己跑並貼完整輸出；契約與設計決策會自己做、會推翻導師建議
  （P3.6-04 選 C 並接受 breaking change；P3.6-06 record、單元＋整合、登記 B-09；P4-01 `*.jar`、維持 `21-jre`），並主動追問副作用。

## 架構決策（已定案——教學時可以討論 trade-off，但不要推翻）

- **ID 生成：** 先 `SELECT nextval('urls_id_seq')` 拿 ID → Base62 encode → 單次 INSERT。
  無碰撞、跨實例 race-free、code 最短。完整的替代方案比較在 `README.md`（面試等級素材，值得反覆引用）
- **六角架構：** `domain`（model + port，零 Spring 依賴）→ `application`（service + dto）→
  `infrastructure`（JPA adapter、Redis、security）→ `interfaces`（REST controller）
- **快取：** write-on-read（cache-aside），key 為 `url:v2:{code}`（P3-01 起；`{code}` 是使用者傳入的 short code 或 alias），
  value 為 JSON `{"id","originalUrl"}`，TTL = min(URL 剩餘壽命, `cache.ttl` 預設 12h)。決策細節見下方「§F8 決策」。
  P3.6-03 起 `cache.ttl` 由 `CacheProperties`（`Duration`、`@DurationMin(seconds = 1)`）在啟動時驗證——下限是 1 **秒**因為有期限分支用 `toSeconds()`；
  有期限分支的 `if (ttl < 1)` 仍要留（守的是執行期的剩餘壽命，不是設定值）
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

## 已知地雷與設計債（教案素材；細節、教學切入問題、驗收標準見 `docs/code-review-2026-07-08.md`（§F 編號無日期者）、`docs/code-review-2026-10-16.md`（標「§F@10-16」者）、`docs/code-review-2026-10-27.md`（標「§F@10-27」者）與 `docs/code-review-2026-11-09.md`（標「§F@11-09」者））

- ~~🟠 **IPv6 下 per-IP 限流失效**~~ → **P4.5-01 已修（2026-11-10，commit `e04bc98`，筆記 `P4.5-01-ipv6-rate-limit-key-and-bucket-expiry.md`；正式站待部署）**。原文：（§F1@11-09 → **P4.5-01**）：key ＝ 完整位址，一個 /64 有 2⁶⁴ 個位址 → 登入 BCrypt 無限次（2 vCPU burstable）；限流排在授權之前 → **匿名請求也會長 bucket**（本機實測 `401×10 → 429`）。正式站有 AAAA。修：IPv6 用 /64、IPv4-mapped 當 IPv4、解析不可觸發 DNS；「補滿的 bucket ＝ 新 bucket」→ 閒置超過補滿時間可安全丟
- ~~🟠 **redirect 每請求寫一列、UA 原樣入庫且不限流**~~ → **P4.5-02 已修（2026-11-10，commit `221b765`；正式站待部署）**，決策見架構決策區「點擊資料與 redirect 防濫用」。原文：（§F2@11-09 → **P4.5-02**）：本機實測 8000 bytes 照存（隨機字元 TOAST 壓不動；8300 → nginx 400）；`queue-capacity` 註解的「25 MB」假設 ~500 bytes/task → 8 KB UA 時 ≈ 400 MB。**有上限的 queue 只限筆數不限大小**。`user_agent`／`ip_address` 沒有任何功能在讀
- 🟠 **`originalUrl` 無長度上限**（§F3@11-09 → **P4.5-03**）：本機實測 ≈4.5 KB → 201 但經 nginx **502**（`proxy_buffer_size` 預設一個 page＝4 KB）、≈9 KB → Tomcat `HeadersTooLargeException` 500；**失敗的 redirect 仍記點擊**（點擊在回應寫出前記錄）。
  spring-web 6.2.16 `HttpHeaders:1370-1371` `setLocation` 用 `toASCIIString()` → 中文 1 字＝9 個 header 字元 → 要量編碼後長度（長度單位家族第三次：P3.5-04、P3.6-01）
- 🟠 **Spring Boot 3.5.11：3.5 OSS 2026-06-30 結束、最後 OSS patch 3.5.16**（§F4@11-09 → **P4.5-04**、**B-21**）：Dependabot 只看 `docker/postgres`；actions 用可變 tag 且 `image` job 有 `packages: write`；GHCR 的 `sha-` tag 也可被覆寫（釘 digest 才算釘死）
- 🟠 **README main flow 用保留字 `docs` 當 alias → 第 2 步 400**（§F5@11-09 → **P4.5-05**）：B-18（`curl -sI` 沒跑過）之後**第二次**「文件指令沒被執行」→ 修機制（可執行的 smoke 腳本），不只修內容
- 🟡 **`jwt.expiration` 是無單位、無驗證的毫秒 `@Value Long`**（§F6@11-09 → **P4.5-06**）：`JWT_EXPIRATION=15` 啟動成功、登入後全部 401。搬進 `@ConfigurationProperties` 時 **`JWT_SECRET` 別跟著搬**（placeholder 字面值地雷 → 失去 P3.5-02 的 fail fast）
- 🧭 **origin 接受任何 Cloudflare 帳號的流量**（review 11-09 其他觀察 → **B-22**，依 Cloudflare 文件、未實測）：SG 的 Cloudflare IP 範圍是所有客戶共用的 → zone 上的 edge 規則可被繞過；AOP 要用**自己 zone 的憑證**

- ~~🟠 **註冊密碼 > 72 UTF-8 bytes → 500**（§F1@10-27 → **P3.6-01**）~~ → **P3.6-01 已修（2026-10-27，commit `27c4ca6`，筆記 `P3.6-01-password-length-units.md`）**。
  原問題：`@Size(max = 72)` 數 UTF-16 `char`，BCrypt（spring-security-crypto 6.5.8 `BCrypt:590,615-616`）數 UTF-8 bytes → `encode` 丟 `IllegalArgumentException` → catch-all 500。
  **定案：** `password` ＝ `@NotBlank`＋`@BcryptPassword`（72 UTF-8 bytes、`<=`、`getBytes(UTF_8)` 與 BCrypt 同換算；72 寫死在有名字的 constraint）＋`@Size(min = 8)`（政策，字元）。
  **不要把 `max` 加回 `@Size`**：被 bytes 涵蓋、只會造成同欄位雙觸發（→ P3.6-04）。**接受 Unicode**（學習者否決 ASCII-only：違反驗收標準與 NIST）。
  守門測試：`UserPasswordLengthIntegrationTest`（72 bytes → 201、75 bytes → 400，皆有前提斷言；整合測試才會執行真 BCrypt）
- ~~🟡 **`Retry-After` 往下取整**（§F2@10-27 → **P3.6-02**）~~ → **P3.6-02 已修（2026-10-27，commit `2762573`，筆記 `P3.6-02-retry-after-rounding.md`）**。
  原問題：`/ 1000_000_000` 往 0 截斷 → 剩 0.59 s 送 `0`、59.4 s 送 59。與 P3.5-08 TTL **取整方向相反**（TTL「最多」→ 往下、`Retry-After`「至少」→ 往上）。
  **定案：** package-private `static toRetryAfterSeconds(long nanos)` ＝ `Math.max(1, Math.ceilDiv(nanos, 1_000_000_000))`。
  **不要拿掉 `max`：** Bucket4j 8.14.0 被拒絕時也可能回 **0 ns**——Javadoc 只保證 consumed → 0；greedy refill 的等待時間本身是整數除法
  （`BucketState64BitsInteger:564` `divided / refillPeriodTokens`）→ `refillToken ≥ 2` 時、真實等待 < 1 ns 會捨成 0（scratch 以自訂 `TimeMeter` 實測：
  capacity 2、每 1_000_000_001 ns 補 2、t=0 用光、t=5e8 再要 → `isConsumed=false nanosToWait=0`）。`RateLimitProperties` 的 `refillToken` 只有 `@Positive`，2 是合法設定。
  另：`:533-534` 要求 token > capacity 時回 `Long.MAX_VALUE` → 不要手寫 `(n + 999_999_999) / 1e9`（溢位）。
  守門測試：`RateLimitFilterTest` `@CsvSource`（0／1／1e9／1e9+1）＋MAX 溢位測試（換算）、`login_shouldReturn429…`（接線，要留著）。
  ⚠️ **`@CsvSource` 裡數字不能寫底線**：JUnit 用 `Long::decode`（junit-platform-commons 1.12.2 `StringToNumberConverter:29`）
- ~~🟡 **`cache.ttl-hours` 無驗證**（§F3@10-27 → **P3.6-03**）~~ → **P3.6-03 已修（2026-10-28，commit `2f6591d`，筆記 `P3.6-03-cache-ttl-startup-validation.md`）**。
  原問題：`0` 啟動成功 → 無期限分支 `Duration.ofHours(0)` → `EX 0` → cache miss 全 500；有期限分支 `min(remaining, 0)` → guard → 安靜地永不 cache。
  **定案：** `CacheProperties` record（`@Validated`、prefix `cache`、`@DurationMin(seconds = 1) @DefaultValue("12h") Duration ttl`＋一行註解「不是 `millis = 1`」），
  由 `infrastructure/config/CacheConfig` 註冊（**不要**放 `SecurityConfig`：那裡只放它自己用的 `RateLimitProperties`）。
  **key 改名 `cache.ttl-hours` → `cache.ttl: 12h`**（學習者選 A；不選 `@DurationUnit(HOURS)`：`ttl-hours: 30m` 也合法、名字會說謊）。
  **實測（scratch，Boot 3.5.11）：** `0s`／`-1s`／`999ms`／`12`（純數字 = 12 ms）→ 啟動失敗；`1s`、`12h` 成功；沒設 → `PT12H`；
  **舊 key `cache.ttl-hours=0` → 安靜忽略**（`ignoreUnknownFields = true`）→ `PT12H`；**`cache.ttl=`（空字串）→ 安靜退回 `PT12H`**（P4-02：compose 的「沒設 → 空字串」對這個值不會報錯，與 `JWT_SECRET=` 被 jjwt 擋下不同；P4-02 因此不在 compose 傳 `CACHE_TTL`）；
  啟動報告 `Property: cache.ttl`／`Origin: System Environment Property "CACHE_TTL"`（relaxed binding 已驗證）。
  守門測試：`CachePropertiesTest`（`ApplicationContextRunner`，**不讀 YAML**；失敗案例兩行斷言 `hasFailed()`＋`getFailure().rootCause().hasMessageContaining("cache.ttl")`——
  課中第一版 `long ttl` 的三個失敗案例在只有 `hasFailed()` 時會**綠**（`NumberFormatException`），第二行才抓到）。
  ⚠️ `new CacheProperties(...)` 直接建構**不經驗證**（只有綁定時才驗）——目前只有測試這樣做
- 🧭 **`RateLimitFilter` 的 map 永不清除**（review 10-27 其他觀察 → 併入 **B-02**）：key ＝ 規則名 × IP；IPv6 下一個 client 擁有整個 /64，不靠 XFF 也能製造無限 key
  → **部署後已可達，升級為 §F1@11-09 → P4.5-01**（見本節開頭）
- ~~🟠 **同一欄位兩條驗證錯誤 → 401 空 body**（P3.6-01 課中發現 → **P3.6-04**）~~ → **P3.6-04 已修（2026-10-28，commit `a7ad218`，筆記 `P3.6-04-multi-violation-error-contract.md`）**。
  原問題：`extractFieldErrors` 的 `toMap` 沒 merge function → handler 本身丟 `Duplicate key` → **Spring 不替 handler 丟的例外找任何 handler**
  （spring-webmvc 6.2.16 `ExceptionHandlerExceptionResolver:473-483`：WARN 後 `return null`，回頭預設處理原例外）→ `sendError(400)` → `/error` 未 permit → **401、空 body**。
  **不只 password**：email `" "`（`@NotBlank`＋`@Email`）、300 字元（`@Email`＋`@Size`）同樣雙觸發（scratch 實測）。
  **錯誤契約定案（學習者選 C，推翻導師建議的 B「接成字串」；理由：`frontend/` 是空的，沒有 client 時改契約最便宜）：**
  `ErrorResponse.fields` ＝ `Map<String, List<String>>`，**一律陣列**（不做「1 條字串／多條陣列」）；陣列依訊息字母序（`sorted` 在 `groupingBy` 之前即可，`groupingBy` 依序入組）；
  `Comparator.nullsLast`（`getDefaultMessage()` 是 `@Nullable`——handler 內 NPE 會重演 401）。以 `fix(api)!:`＋`BREAKING CHANGE:` footer 宣告。
  **改 `fields` 形狀的觸發條件：** 出現真正的 client 後，任何形狀變更都要走 additive（另加欄位）或版本化，不能再直接改。
  **查證：** HV 8.0.3 violation 存在 `HashSet`（`AbstractValidationContext:415`），`hashCode` 含 `identityHashCode(rootBean)`（`ConstraintViolationImpl:315`）→
  同一請求順序隨機（1000 次：428／572；同一支程式重跑結果相同 → 測試裡可能一直剛好綠）。
  守門測試：`ValidationErrorIntegrationTest`（`RANDOM_PORT`，password `""`／`" "`、email `" "`；狀態碼放第一個斷言）、
  `GlobalExceptionHandlerTest`（純 JUnit；反向加入 `FieldError` 守排序、`null` 訊息守 `nullsLast`；`new MethodArgumentNotValidException(null, …)`——
  `MethodParameter` 只有 `getMessage()` 用到（spring-web 6.2.16 `:93-96`），**handler 若改成 log `ex.getMessage()` 這兩個測試會 NPE**）、
  `UserPasswordLengthIntegrationTest`（`hasItem(containsString("72 bytes"))`，不用 `[0]`：綁死排序）。
  🔴 **測試地雷：MockMvc 不做 error dispatch → 這類 bug 在 MockMvc 是「400 空 body」，只斷言 `status().isBadRequest()` 修前修後都綠**；
  斷言 body 或用 `RANDOM_PORT` 才抓得到。Jackson `JsonNode.get("a/b")` 是查名字叫 `a/b` 的欄位（回 `null`），路徑要用 `at("/a/b")`
- ~~🟡 **密碼下限數的是 UTF-16 `char`**（P3.6-01 課中發現 → **P3.6-05**）~~ → **P3.6-05 已修（2026-10-29，commit `5272272`）**。
  原問題：`@Size(min = 8)` 對 BMP 外字元算 2——`"😀"×7`（`length()` 14）、家庭 emoji 👨‍👩‍👧（5 code points、`length()` 8）都能註冊；NIST SP 800-63B §5.1.1.2 以 code point 計。
  **定案：** `password` ＝ `@NotBlank`＋`@BcryptPassword`＋`@MinCodePoints(8)`（`value()` 參數、`initialize` 存 `min`、`codePointCount(...) >= min`、`null → true`）。
  不塞進 `@BcryptPassword`：72 是技術限制（寫死）、8 是政策（使用處參數）——改變理由不同。下限**不可**改成 bytes。
  **純收緊**（code point ≤ `length()` → 沒有「修前擋、修後放」）；`LoginRequest` 只有 `@NotBlank`——**登入不可加政策 constraint**（收緊政策會鎖死既有帳號）。
  訊息 `"password must be at least {value} characters"`：單位寫 characters（code point ≥ grapheme → 照訊息數的人不會被誤擋）。
  ⚠️ 已知瑕疵（導師建議的）：annotation 名通用、訊息寫死 `password`——第二個欄位要用時拿掉前綴（字母序會變：`must b…` < `must n…`，測試順序要改）。
  守門測試：`RegisterRequestValidationTest`（真 HV、`validateProperty(…, "password")`、`containsExactly(訊息)` 不用 `isNotEmpty`；😀×7、👨‍👩‍👧 擋＝單位，😀×8 放＝邊界（防 `>`））＋
  `ValidationErrorIntegrationTest` 兩個 password 案例（`["must not be blank", "password must be at least 8 characters"]`）。
  `GlobalExceptionHandlerTest` 仍用舊字串 `size must be between 8 and 2147483647` 當 fixture（綠、只測排序；學習者未換）
- ~~🟡 **密碼未正規化**（P3.6-05 課中發現 → **P3.6-06**）~~ → **P3.6-06 已修（2026-10-29，commit `81a5e04`，筆記 `P3.6-06-password-nfkc-normalization.md`）**。
  原問題：BCrypt 雜湊 bytes → NFC `café`（5 bytes）與 NFD（6）、全形 `１２３４５６７８`（24）與半形（8）hash 不同 →「密碼對卻 401」。NIST SP 800-63B SHOULD 雜湊前 NFKC／NFKD。
  **只驗原始字串會兩邊漏：** `"ﷺ".repeat(8)`（8 code point／24 bytes → NFKC 264 bytes → 500）、`"é".repeat(4)`（8 → 4 code point → **安靜地 201**）。
  ⚠️ 舊的錯例子 `"ﷺ".repeat(4)` 只有 4 code point，原始字串就被 `@MinCodePoints(8)` 擋下（P3.6-06 的 U4 第一版因此紅錯原因；P3.6-05 筆記 §7、analysis.md 已更正）。
  **定案：** `RegisterRequest`／`LoginRequest` 改 **record**，compact constructor 呼叫 `PasswordNormalizer.normalize`（`application/dto`、package-private `final`、`null → null`、`Form.NFKC`）。
  為什麼是建構時（scratch 實測）：HV 8.0.3 對欄位 constraint **讀欄位不讀 getter**；Jackson 2.19.4 沒 setter 時**反射寫 private 欄位**、有 setter 時走 setter；
  Lombok `@AllArgsConstructor` 是 `putfield`、**不走 setter**（`javap`）→ setter 只顧到 Jackson；record 所有建立方式都經過 canonical constructor。
  record 下驗證不重複、違規路徑仍是 `password`。**不要**：把正規化搬去 service／getter、改 NFKC 以外的形式（既有 hash 全部對不上）、拿掉 null 檢查——
  compact constructor 的 NPE → Jackson `ValueInstantiationException`（`JsonMappingException` 子類）→ spring-web 6.2.16 `AbstractJackson2HttpMessageConverter:407-408`
  → `HttpMessageNotReadableException` → **400 `MALFORMED_JSON`、沒有 `fields`**（不是 500）。register 與 login **必須同時改**：只改 register → 同一種寫法也 401。
  record 預設 `toString` 印出所有 component → 兩個 record 都覆寫成 `[email=***, password=***]`（B-09 的 `LoginResponse.accessToken` 同理）。
  helper 不放 `infrastructure/security`（application → infrastructure 反向依賴；且與 BCrypt 無關）；domain 層要處理明文密碼時再搬 domain。
  部署前就註冊的帳號：只有 `NFKC(密碼) ≠ 密碼` 的會 401，server 查不出是誰（沒有真實使用者 → 不加「先試正規化、再試原始、成功就 rehash」）。
  守門測試：`AuthRequestTest`（`MIXED = "café１２３４"` 四種形式只有 NFKC 得到 `"café1234"`；兩個 DTO 各一；`toString` 不含密碼／email）、
  `RegisterRequestValidationTest`（U3 `é`×4、U4 ﷺ×8 前提斷言**兩條規則都寫**、U5 `null` → `must not be blank`）、
  `PasswordNormalizationIntegrationTest`（NFC 註冊 → NFD 登入 → 200；單獨看漏「只改 login」，由 `AuthRequestTest` 補）
- 🔴 **測試地雷（P3.6-06 驗收時發現）：整合測試 class 共用同一個 DB，class 之間不清資料** → 兩個測試註冊同一個 email，結果看執行順序。
  全套跑時被 `SecurityRoutingIntegrationTest` 的 `@BeforeEach userRepo.deleteAll()` 蓋住（剛好排在中間）；單獨跑兩個 class 才看到 `201 → 409`。
  **每個整合測試用專屬 email**；懷疑時用 `--tests A --tests B` 單獨跑

- ~~🔴 **自動產生的 short code 會搶走既有 alias**（§F1@10-16 → **P3.5-01**）~~ → **P3.5-01 已修（2026-10-16，commit `918921a`）**，決策見上方架構決策區「命名空間不變式」。
  原問題：產碼迴圈只查 `RESERVED` → `Base62(386) = "go"` 搶走 alias `go`，redirect 先查 `short_code` → 靜默轉去陌生人的網址。
  P2-09 筆記 §6 的錯誤宣稱已更正（刪除線保留＋更正段落）。教訓：**驗證不變式要列出所有寫入路徑**，不是問「我在哪裡檢查過」
- ~~🔴 **`jwt.secret` fallback 是已 commit 的字串、`.env.example` 沒有 `JWT_SECRET`**（§F2@10-16 → **P3.5-02**）~~ → **P3.5-02 已修（2026-10-18，commit `0de73d7`）**，
  決策與實測見下方「P3.5-02 決策與實測」。舊字串仍在 git 歷史——**永遠不可用於任何真實環境**
- ~~🟠 **登入／註冊沒有限流**（§F3@10-16 → **P3.5-03**）~~ → **P3.5-03 已修（2026-10-22，commits `694e8b8`、`063918d`）**，
  決策見上方架構決策區「認證端點限流與時序列舉」，查證見下方「P3.5-03 課中查證」。
  原問題：BCrypt-12 ≈ 267 ms CPU／次 → 每秒 50 次錯誤密碼 ≈ 13 核心；email 不存在時不跑 BCrypt → 時序可列舉帳號
- ~~🟠 **`UserService.register` 沒 catch `DataIntegrityViolationException`**（§F4@10-16 → **P3.5-04**）~~ → **P3.5-04 已修（2026-10-24，commits `8acbbdc`、`c90551e`、`7ef284a`）**，
  決策見上方架構決策區「註冊唯一性與 email 大小寫」。原問題：連點註冊 → 500；email UNIQUE 區分大小寫。
  課中發現、留給 **P4-03**：`UrlService` 的 `alias != null` 分支會把 FK／`short_code` 違反誤標成 409；`DuplicateEmailException` 沒帶 cause
  → P4-03 決策 ⑪：cause 已補（兩個 Duplicate 例外都是 `(message, cause)`）；constraint name 精確翻譯拆成 **B-10**
- ~~🟠 **`click_events` 只有 `(url_id)` 索引**（§F5@10-16 → **P3.5-05**）~~ → **P3.5-05 已修（2026-10-25，commit `02b31b1`）**，決策見架構決策區「`click_events` 複合索引」。
  原問題：7 天查詢成本 ∝ 該 URL 全歷史點擊數；`MigrationIntegrationTest` 是空方法。仍未做：釘住 P2.5-05「`short_code` 只剩一個索引」（可選）
- ~~🟡 **`RedisCacheService.set` 剩餘壽命 < 1 秒 → `EX 0`**（§F8@10-16 → **P3.5-08**）~~ → **P3.5-08 已修（2026-10-27，commits `0dde24a`、`e2433f6`、`a951fb7`）**。
  原問題：`toSeconds()` 捨去，Redis 回 `ERR invalid expire time`→ redirect 500；`:40`／`:48` 兩次 `now()`。B-08 的 catch 會把它蓋掉而不是修好
  🔴 **更正 review §F8「兩次 `now()` 之間過期 → 負數 TTL，同樣出錯」——錯，實際更糟（2026-10-26 備課，scratch 副本打本機 compose Redis 實測；review 文件已就地更正）：**
  `Duration.toSeconds()` 對負值是**往下取整**（`-1µs`、`-0.3s` 都 → `-1`）→ `Duration.ofSeconds(-1)` → spring-data-redis 3.5.9 `ValueOperations:102-106`（`hasMillis` 為 false）
  → `Expiration.from(-1, SECONDS)`，而 `Expiration.isPersistent()` 就是 `expirationTime == -1`（`Expiration:203-205`）→ `LettuceConverters.toSetArgs:557` 不加 `EX`
  → **`SET key value` 沒有 TTL＝永久 key**（實測 `getExpire = -1`）→ cache 命中路徑不檢查過期 → **已過期連結永遠 302，不是 410**，而且沒有任何例外（B-08 的 catch 也看不到）。
  其餘實測：`EX 0`、`-2s`、`-300ms`（→ `PX -300`）、`500µs`（`toMillis` 0 → `EX 0`）全部 `RedisSystemException`；`400ms` → `PX 400` 正常。
  → **改用毫秒精度不能取代 guard**（< 1 ms 仍是 `EX 0`）
  **P3.5-08 決策（2026-10-27 課中，學習者選 A）：剩餘壽命 < 1 秒 → 不寫 cache**（不選 B 進位：cache 比 URL 多活 < 1 秒＝刻意的 302-after-expiry；
  不選 C 毫秒：仍需 guard、只多換到最後一秒的命中）。不變式：**寫入的 TTL ≥ 1 秒且 ≤ 剩餘壽命，否則不寫**。時鐘只讀一次（`else` 內 remaining ≥ 0 → `-1` 消失）；
  `Clock` 用 constructor 注入（`ClockConfig` 既有 bean）。guard 檢查 `ttl`（送給 Redis 的值）不檢查 `remainingSeconds`。
  **兩行承重註解**（`RedisCacheService:39`、`:58-59`）：`now` 那行擋「inline 回去」；`if` 內兩句分別擋「刪掉 `if`」與「湊成最少 1 秒」——別當成冗餘清掉。
  **測試：** `RedisCacheServiceTest` 三個——剩 0.6 秒 `verifyNoInteractions`（修前紅在 NPE：未 stub 的 `opsForValue()` 回 `null`，紅的原因是對的）、
  剛好 1 秒 `EX 1`（防修過頭）、**stepping clock**（`@Mock Clock` 連續回傳兩個 `Instant`，守「只讀一次」——fixed clock 測不到；⚠️ 它 stub 了 `getZone()`，
  `set()` 改用 `clock.instant()` 時要拿掉那行 stub，否則 `UnnecessaryStubbingException`）；`RedisCacheServiceIntegrationTest` 兩個（自己 `new` 被測物＋fixed clock，
  **不覆寫 `Clock` bean**——會另起 context 且波及 `AnalyticsService`；Redis 用自己的真實時鐘倒數 → `getExpire` 斷言 1–1000 ms，實測 998）
  ~~候選任務（未登記）~~ → **已登記為 P3.6-03（§F3@10-27）：`cache.ttl-hours: 0` → 無期限分支 `Duration.ofHours(0)` 一樣送 `EX 0`**（設定值無驗證；與 `Retry-After` 捨去同家族）→ **P3.6-03 已修（`2f6591d`）**。
  `Url.isExpired()` 仍直接 `ZonedDateTime.now()`——`set()` 自己再檢查，不依賴它，刻意不動
- ~~`GET /api/urls/**` permitAll 與 P3 stats / P4 dashboard 相撞~~ → **P2.5-01 已修**（2026-10-16 phase review 驗收）。
  前綴版的同型問題仍在：`POST /api/auth/**` 整段公開，B-01 加需要身分的 auth 端點時要逐條列
- ~~`application.yaml` 的 `logging:` 巢狀在 `spring:` 底下 → 整段靜默失效~~ → **P2.5-02 已修（2026-08-20）**。
  課中發現這是**兩層**靜默失效疊在一起：命名空間錯了之外，`org.hibernate.type.descriptor.sql.BasicBinder`
  是 **Hibernate 5** 的 logger 名，Boot 3.x（Hibernate 6）已改名為 **`org.hibernate.orm.jdbc.bind`**
  （結果取值則是 `org.hibernate.orm.jdbc.extract`）。修好外層後內層仍是死的，而且不會有任何徵兆。
  **驗證設定生效的手法（可重複使用）：看輸出的「形狀」——沒有時間戳前綴的行不是 logger 印的**
- **`org.hibernate.orm.jdbc.bind: TRACE` 會印出查詢參數實際值（含 email 等 PII）**——~~留在主 `application.yaml`~~ →
  P3-04 已移到 `application-dev.yaml`（2026-10-16 驗收）。正式設定檔永遠不可出現這個 logger
- `RateLimitFilter`：`getRemoteHost()`、子字串路徑比對、`@Component` Filter 雙重註冊 → **P2.5-03（§F3）已修**（2026-10-16 驗收）。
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
  （最可能是 P4-04 若做成 `POST /api/urls/{id}/deactivate`）。→ 已不成立：`RateLimitFilter` 改用 `PathPatternRequestMatcher` 精確比對 `POST /api/urls`，
  P4-04 也選了 `DELETE /api/urls/{code}`。
  ④ **決策：現在不要開 `server.forward-headers-strategy`。** 沒有 proxy 卻信任 `X-Forwarded-For`
  = 任何人可偽造 IP 繞過限流，並讓 in-memory map 無限成長（OOM）。等 **P4-06** 真有 Nginx 再開（P4-02 沒有加 Nginx），
  且選 `native`（Tomcat `RemoteIpValve` 有 `internalProxies` 信任清單；Spring `ForwardedHeaderFilter` **沒有**）。
  ~~同一時機要一起做：`X-Request-Id` 改成信任 proxy 傳來的值~~ → P4-06 改成 nginx 記錄 app 回傳的 id（見 P3-04 段 ④、B-12）。**P4-06 已開 `native`**（信任清單＝Boot 預設私有網段）。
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
  ⚠️ PostgreSQL 不會自動為 FOREIGN KEY 建 index（MySQL InnoDB 會）——`click_events.url_id` 的 `ON DELETE CASCADE` 與依 `url_id` 聚合
  原本靠 `idx_click_events_url_id`；**P3.5-05 起改靠 `idx_click_events_url_id_clicked_at` 的前綴**（V4 已刪舊索引，見架構決策區）
- **Flyway 地雷（P2.5-05 課中以 11.7.2 sources 查證，細節見筆記 §5–§8）：**
  ① 決定是否執行**只看版本號**，checksum 只做驗證；② DB 有紀錄但本地無檔的 migration，版本 > 本地最新 → `FUTURE`
  （`BaseAppliedMigration:225-234`），預設 `ignoreMigrationPatterns = *:future`（`FlywayModel:70`）→ **無聲忽略**；
  版本 < 本地最新 → `MISSING` → 啟動失敗；③ **`repair` 改帳不改 schema**——對內容不同的同版本號用 repair，
  DB 會宣稱跑過其實沒跑的 SQL；④ **空的 migration 檔也會被記成已套用**（原始碼無擋空檔邏輯）；
  ⑤ checksum 逐行 `readLine()` 算（`ChecksumCalculator:69-76`），**行尾字元與 BOM 不計入** → P2.5-06 renormalize 安全；
  ⑥ Hibernate `ddl-auto: validate` **不驗 nullability**，抓不到那類 drift。
  **歷史事件：** 學習者 dev DB 曾有一筆從未進 git 的幽靈 `V2__allow_nullable_short_code.sql`（2026-04-05 套用，
  讓 `short_code` 變 nullable），因 ② 無聲存在 5 個月；2026-09-30 以 `DROP SCHEMA public CASCADE` 重建 dev DB 清除
- ⚠️ **（P2.5-05 課中發現）「`short_code` 與 `custom_alias` 共用命名空間」沒有任何 DB constraint 在守。**
  兩個 unique constraint 各管各的欄位。當時只看到「建 alias 時先查後寫」的 race、評為低機率——
  **2026-10-16 phase review 發現另一側完全沒檢查（確定會發生），已升級為 §F1@10-16 → P3.5-01**（見本節第一條）。
  P3.5-01 後兩側都在應用層檢查，**仍然沒有 DB constraint**——同時寫入的 race 為明文接受（見架構決策區）
- **§F8 決策（2026-10-01，P3-01 課中，學習者拍板）：** cache key 改 `url:v2:{code}`（舊 `url:{code}` 純字串交給 12h TTL 清掉，
  代價是部署後一次 cold cache）；value 改 JSON `{"id","originalUrl"}`，型別是 `RedisCacheService` 內的
  **private 巢狀 `record CachedUrl`**（不直接序列化 domain `Url`——domain 改名會悄悄變成 cache breaking change）；
  JSON 雙向轉換都封裝在 `RedisCacheService`，對外只出現 `Url`；`ObjectMapper` 用注入的（Spring 版已關
  `FAIL_ON_UNKNOWN_PROPERTIES`，自己 `new` 的預設是開）；value 解析失敗 → `Optional.empty()` 當 miss 退回 DB＋WARN（外部資料錯 → 降級）；
  `set` 序列化失敗 → 包成 `IllegalStateException` 往上丟（只有程式寫錯才會發生且必定重現 → fail fast 讓測試／CI 抓）。
  版本號只留給 breaking change。~~P4-04 加 `isActive` 不需升 v3~~ → **P4-04 沒有把 `isActive` 放進 cache**：停用時 `evict`，DB 路徑先檢查停用才 `set`
  → cache 裡只會有啟用中的連結；value 仍是 `{"id","originalUrl"}`、key 仍是 v2（CLAUDE.md 已更新）
- **P3-01 設計決策（2026-10-01）：** 由 `RedirectController` 在查到 URL 後呼叫 `ClickService.record(urlId, ip, ua)`
  （查詢不帶副作用——放進 `findByShortCode` 會讓 P3-03 stats 查詢也算點擊）；`ClickService` 在 `application/service`，
  `@EnableAsync` ＋ `ThreadPoolTaskExecutorCustomizer` 在 `infrastructure/config/AsyncConfig`（不放 main class，避免 slice test 帶入）。
  **點擊紀錄是 best-effort**：有上限 queue ＋ 丟棄並計數（P3-05 前用 `AtomicLong` ＋ 取樣 WARN）。
  查證（Boot 3.5.11 / Spring 6.2.16）：預設 pool = core 8、max/queue 皆 `Integer.MAX_VALUE`（`TaskExecutionProperties:116-140`）
  → 實質「8 執行緒＋無上限 queue」；預設 `AbortPolicy`（`ExecutorConfigurationSupport:86`），void `@Async` 的 submit
  在**呼叫端執行緒**（`AsyncExecutionAspectSupport:297`）→ 被拒時 redirect 回 500；`shutdown.await-termination` 預設 `false`
  → 重啟會丟 queue 內點擊。`@RequestHeader("User-Agent")` 預設必填，缺 header 會經 catch-all 變 500 → 要 `required = false`。
  `click_events.id` 是 BIGSERIAL → `ClickEventEntity` 需要 `@GeneratedValue(IDENTITY)`（`UrlEntity` 沒有，別照抄）。
  測非同步用 Awaitility（`spring-boot-starter-test` 3.5.11 已帶 4.2.2）。未做：`UrlService` 直接依賴 `RedisCacheService`（反向依賴，cache port 待議）
- ~~⚠️ **新發現（2026-08-20，P2.5-02 課中）：`jwt.secret` 的 fallback 是已 commit 進 repo 的字串**~~ → **P3.5-02 已修**（`0de73d7`，見下方「P3.5-02 決策與實測」）。
  ⚠️ **P2.5-06 補充仍然有效：「不給 fallback」不保證 fail fast。** 見下一條
- 🔴 **`@ConfigurationProperties` 遇到解析不了的 placeholder 會保留字面值、不報錯**（2026-09-30 P2.5-06 課中查證）：
  spring-boot 3.5.11 `PropertySourcesPlaceholdersResolver.java:51-53` 以 `ignoreUnresolvablePlaceholders = true` 建 helper；
  `@Value` 則會丟 `Could not resolve placeholder`。實例：datasource 沒設 `DB_USER` → PostgreSQL 收到帳號 `"${DB_USER}"`。
  **fail fast 靠的是下游剛好拒絕**：若 JWT secret 改成 `@ConfigurationProperties`，目前只有 jjwt 0.12.6
  `Keys.hmacShaKeyFor` 的 ≥256 bits 檢查（`Keys.java:59-80`）擋著——`${JWT_SECRET}` 13 bytes 會被擋，
  但 `${APP_SECURITY_JWT_SIGNING_SECRET}` 34 bytes 會通過 → 用 repo 裡的字串當簽章金鑰。
  `JwtTokenProvider` 目前用 `@Value`，**重構成 properties class 時務必加邊界檢查**
- **P3.5-02 決策（2026-10-18 實作完成，commit `0de73d7`）：** `application.yaml` 為 `secret: ${JWT_SECRET}`（無 fallback；學習者沒加 why 註解）；
  dev 的值放 `.env`（`openssl rand -base64 32` 的輸出值）；`.env.example` 的 `JWT_SECRET=` **留空**（看起來像真值的佔位字串＝另一把公開金鑰；
  佔位值 ≥ 32 bytes 會靜默啟動）；**不**在 `application-dev.yaml` 放 dev secret（又是可用的 commit 金鑰＋誤開 dev profile 即 fail silent）；
  測試值由 `IntegrationTestBase` 的 `@TestPropertySource(properties = "jwt.secret=test-only-secret-not-for-production-0123456789")` 提供；
  `getBytes(StandardCharsets.UTF_8)`。原則（可達性）：危險與否看**正式環境的程式路徑走不走得到它**——測試值在 `src/test`，不進 `bootJar`。
  ~~**P4-02 必須接住：** compose 傳 `JWT_SECRET` 進 container 時別讓「沒設」變成「空字串」而換掉錯誤訊息~~ → **P4-02 已處理**：`${JWT_SECRET:?…}`（見架構決策「Compose」②）
- **P3.5-02 課中實測補充（2026-10-17～18）：**
  ① **留空 ≠ 沒設**（spring-core 6.2.16 `StandardEnvironment`）：`JWT_SECRET=` 已 export → `${JWT_SECRET}` 解析成 `""`、**Spring 不報錯**，改由 jjwt `WeakKeyException: ... 0 bits` 擋下；
  沒設才是 `Could not resolve placeholder`。環境變數 `JWT_SECRET` 也能**直接**滿足 `${jwt.secret}`（relaxed 對應）。
  ② jjwt 0.12.6 `Keys.hmacShaKeyFor` **依長度選演算法**：≥ 32 bytes HS256、≥ 48 HS384、≥ 64 **HS512**（`signWith(key)` 跟著變，token 115 → 158 字元）；
  `openssl rand -base64 48`（64 字元）會默默換成 HS512。簽／驗一次 5–7 µs 與長度無關；純 HMAC < 1 µs。
  RFC 2104：金鑰長於 block size 先 hash（實測 `HMAC-SHA256(256-byte key) == HMAC-SHA256(SHA-256(key))`）→ 加長不加強度。
  ③ Java 21：`LANG=C` 仍是 UTF-8（JEP 400）；只有 `-Dfile.encoding=COMPAT`＋`LANG=C` 變 US-ASCII（`"密鑰-secret"` 13 → 9 bytes）。
  做這種實驗時字串要用 `\uXXXX` 跳脫——source-file 模式下原始碼本身也會被用 US-ASCII 讀壞
- **P3.5-02 備課實測（2026-10-16，scratch 副本，`env -u JWT_SECRET`，yaml 改成 `${JWT_SECRET}`）：**
  ① `@Value` 啟動失敗訊息是 `Could not resolve placeholder 'JWT_SECRET' in value "${JWT_SECRET}" <-- "${jwt.secret}"`（兩層都點名）→ 驗收第一條靠 `@Value` 即達成。
  ② 拿掉 fallback → 99 個測試紅 34 個＝**全部 12 個整合測試 class**；3 個 `@WebMvcTest` 與 unit test（`ReflectionTestUtils` 自塞 secret）照綠。
  ③ 測試 secret 放哪（三種實測）：**`IntegrationTestBase` 的 `@SpringBootTest(properties=…)` → 紅 9 個**＝剛好是自己再宣告 `@SpringBootTest` 的三個子類別
  （`ActuatorIntegrationTest`、`RequestIdHeaderIntegrationTest`、`StructuredLoggingIntegrationTest`：最近的那個 annotation 勝出、屬性**不合併**）；
  **base 加 `@TestPropertySource(properties=…)` → 全綠**（與子類別的 `@SpringBootTest(properties)` 疊加）；
  **新建 `src/test/resources/application.yaml` → 紅 38 個**——同名檔在 test classpath 前面，**整個遮蔽 main 的 `application.yaml`**
  （`Could not resolve placeholder 'cache.ttl-hours'`），連 `RedirectControllerTest`（WebMvcTest，讀 `app.short-code.pattern`）也紅。
  未實測：Gradle `test { environment … }`、`src/test/resources/config/application.yaml`——學習者選到時先實測再背書
- **P3.5-03 課中查證（2026-10-18～22）：**
  ① **`@ConfigurationProperties` 巢狀 record**（Boot 3.5.11）：`@EnableConfigurationProperties(X.class)` 的 X 沒有 `@ConfigurationProperties` →
  `ConfigurationPropertiesBeanRegistrar:86` 啟動失敗 `No ConfigurationProperties annotation found on '...'`；`@Validated` 只在**頂層型別**生效
  （`ConfigurationPropertiesBinder:155`）；巢狀參數加不帶值的 `@DefaultValue` → YAML 缺整段時仍建出物件（否則 `null` → 第一個請求 NPE）；
  YAML 純數字綁到 `Duration` 時單位是 ms（`DurationStyle`）。
  ② **HV 8.0.3 `@DurationMin` 不帶參數 ＝ 下限 0 且 `inclusive = true`** → 0 會通過；Bucket4j 要求正數 → 啟動成功、第一個請求才失敗（fail late）。
  寫 `@DurationMin(millis = 1)`。`@Positive` 不支援 `Duration`；`@Valid` 放在 primitive 上被忽略（scratch 實測）。
  ③ **非 bean 的 `OncePerRequestFilter` 多個 instance 共用「已處理」attribute 名**：沒有 bean name → 用 class name
  （spring-web 6.2.16 `OncePerRequestFilter:168-171`、`GenericFilterBean:295-296`）→ 同一 class `new` 多次、matcher 重疊時，後面的 instance **靜默跳過**。
  （與上方 P2.5-03 ② 的 bean-name 推論互補。）
  ④ **`BCryptPasswordEncoder.matches`（spring-security-crypto 6.5.8 `:121-133`）對 `null`／空字串、或不像 BCrypt 的 hash 只 WARN 並 `return false`，不跑 BCrypt**
  → dummy hash 寫死成假字串或是 `null`（例如 `@InjectMocks` 的坑）＝ 0 ms，時序防護無聲失效。dummy 必須由同一個 encoder 產生（cost 寫在 hash 裡）。
  Spring 的做法：`DaoAuthenticationProvider`（spring-security-core 6.5.8）`USER_NOT_FOUND_PASSWORD` `:52`、lazy＋`volatile` `:63`／`:158`、
  `mitigateAgainstTimingAttack` `:164-167`、換 encoder 時重置 `:181`。
- **P3.5-04 課中查證（2026-10-22～24；主要版本與行號在架構決策區「註冊唯一性與 email 大小寫」）：**
  spring-test 6.2.16 `TransactionalTestExecutionListener:161` → `AnnotationTransactionAttributeSource:68,90` 也解析 `jakarta.transaction.Transactional`
  → IDE 選錯 import 的測試照樣 rollback（功能沒壞，專案慣例用 Spring 的）；`HibernateJpaDialect:293-294` 把約束名放進 `DataIntegrityViolationException` 訊息，測試可斷言
  ⑤ **整合測試共用一個 `RateLimitFilter`**：context 被快取 → 整個套件一個 filter、一個 map；MockMvc IP 固定 `127.0.0.1`；
  `SecurityRoutingIntegrationTest` 的 `@BeforeEach` 每次登入（9 次執行）→ 用正式 capacity 5 時紅 4 個（`Status expected:<200> but was:<429>`）。
  修法（學習者選 B）：`IntegrationTestBase` 的 `@TestPropertySource` 把三組 capacity 調成 50，原因只寫在那裡。**限流邏輯只由 `RateLimitFilterTest`（自己 `new` properties）守**；
  新增會大量打 login／register／`POST /api/urls` 的整合測試時，記得總量 < 50
  ⑥ ~~候選任務（未登記）~~ → **已登記為 P3.6-02（§F2@10-27）**：`RateLimitFilter:68` 的 `Retry-After` 用整數除法捨去 → 剩不到 1 秒時送 `Retry-After: 0`，client 立刻重試又 429。
  應無條件進位。`4d28691` 起的舊碼；與 P3.5-08 的 `EX 0` 同型（秒數捨去成 0）→ **P3.6-02 已修（`2762573`）**
- **`postgres` image 的 `POSTGRES_USER`/`POSTGRES_PASSWORD` 只在資料目錄為空時使用一次**
  （entrypoint `docker-entrypoint.sh:258-259,351,380`，看到 `PG_VERSION` 就 "Skipping initialization"）。
  只改 `.env` 再重建 container，新密碼被無聲忽略。要換：`ALTER USER` 或 `docker compose down -v`（刪資料）。
  目前 `.env` 的值與 volume 裡的相同（`postgres`），所以沒事
- **決策（2026-09-30，學習者拍板）：pgAdmin 密碼 `qqq123` 留在 git 歷史，不改寫。** 理由：只用於本機 pgAdmin、
  學習者確認沒有重複使用、repo private；改寫會讓 46 個 commit hash 全變、兩個遠端分支 force push。
  原則：密碼進過 commit 就當外流，**輪替才是讓它失效的方法**；改寫歷史只留給無法輪替的內容（個資）
- 過期 row 永遠留在 DB（備忘：`@Scheduled` 清理 job = Backlog B-03）
- `LoginResponse.refreshToken` 目前回空字串（假欄位）；refresh token 流程 = Backlog B-01
- ~~🔴 **`GlobalExceptionHandler` 的 `@ExceptionHandler(Exception.class)` catch-all 把 Spring MVC 框架例外全部壓成 500**~~
  → **P4-03 Step 1 已修（2026-11-01，commit `9453f9b`）**：`extends ResponseEntityExceptionHandler`＋catch-all `log.error`，守門 `FrameworkExceptionIntegrationTest`。以下為原內容：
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
  🔴 **而且 catch-all 自己完全不 log 例外**（`handleUnexpected` 只組 body）→ **正式環境**的 500 沒有任何痕跡。
  ⚠️ **更正（2026-10-10）：dev `bootRun` 會有一行 WARN**——devtools（`developmentOnly`，不進 bootJar）預設
  `spring.mvc.log-resolved-exception=true`（devtools 3.5.11 `devtools-property-defaults.properties:11`）→ `ExceptionHandlerExceptionResolver : Resolved [...]`，
  **只有例外類別與訊息、沒有 stack／cause**。導師 2026-10-09 說「console 應該一行都沒有」是錯的（dev 有、prod 沒有）。
  要 stack 只能靠 JFR（`jcmd <pid> JFR.start settings=<開了 jdk.JavaExceptionThrow 的 .jfc>`）。修法併入 P4-03。
  **P3-05 Step 1 實例：** 未公開的 `/actuator/metrics`（帶 token）→ `NoResourceFoundException` → catch-all → **500**（導師預測 404，忘了本專案的 catch-all）
- 🔴 **Redis 是事實上的硬依賴（P3-05 課中實測，2026-10-09，學習者的 dev `bootRun`）：** `RedisCacheService.get/set` 不 catch Redis 本身的例外
  → Redis 不可用時**所有** redirect 經 catch-all 回 500（cache 本該是軟依賴；對比 §F8「value 讀不懂 → 當 miss」）。
  失敗的**形狀**取決於故障型態：
  ① `docker compose stop redis`（對端 RST／refused）→ **約 4 ms 快速失敗**，+5 s、+20 s 都一樣：lettuce 6.6.0 重連失敗時
  `DefaultEndpoint.notifyException` 記下 `connectionError`（`:537-539`），斷線期間的新指令在 `writeToDisconnectedBuffer` 直接以它失敗（`:340-345`），
  重連成功才清掉（`:454`）。② `docker compose pause redis`（行程凍結、TCP 沒斷＝黑洞）→ **整整 60.0 秒**才 500：沒設 `spring.data.redis.timeout`
  → command timeout 預設 60 s（spring-data-redis 3.5.9 `LettuceClientConfiguration:186`、lettuce `RedisURI:223`）。黑洞型才是殺手（每個 redirect 佔住 Tomcat 執行緒 60 秒）。
  start／unpause 後立即恢復 302。⚠️ 導師原本預測 stop 也會卡 60 秒——**錯**（`ClientOptions` 的 `DisconnectedBehavior.DEFAULT`「斷線時接受指令」被 `connectionError` 短路）。
  模擬「依賴卡死」用 `docker pause`，不是 `stop`。
  **已登記為 Backlog B-08**（學習者拍板，2026-10-09：P3-05 先讓它看得見，再修）。課中結論：catch `DataAccessException`（三種轉譯例外皆其子類，
  spring-data-redis 3.5.9 `LettuceExceptionConverter:52-72`）＋短 timeout（只 catch 會變成「60 秒後 302」）＋`set` 也要降級（`findAndCache:117`）。
  學習者首答「降級成讀 DB、DB 也掛就 500」正確，但漏了 timeout 與 `set`
- **health 語意（P3-05 課中定案，2026-10-09）：** DB、Redis **都不放進 liveness／readiness**（Boot 預設也只放 `livenessState`／`readinessState`，
  `AvailabilityProbesHealthEndpointGroups:66-67`；probe group 只在 Kubernetes 或 `management.endpoint.health.probes.enabled=true` 時出現，
  `AvailabilityProbesAutoConfiguration:73-97`）。理由：重啟修不好外部問題；共用依賴會讓所有 pod 同時 not ready，把「cache 命中仍可 302」的部分服務變成零服務。
  共用依賴交給 `/actuator/health` 的 indicator＋告警。docker compose healthcheck 只標 unhealthy、不重啟。學習者沒用過 probe（用過 Prometheus／Grafana）
- **actuator 暴露與保護（P3-05 課中定案，2026-10-10，學習者拍板選 A，B 為升級路徑）：**
  ① `management.server.port: 8081`（只在內網，P4-02 **絕不可出現在 compose `ports:`**）；`exposure.include: health,metrics`（`env`／`heapdump` 永不開）。
  ② `probes.enabled: true`＋`probes.add-additional-paths: true` → `/livez`、`/readyz` 掛回 8080。**compose healthcheck 打 8080 `/readyz`**：
  8081 是另一個 Tomcat、另一個執行緒池，8080 卡死（例：Redis pause 60 秒）時 8081 的 health 照樣 UP——health 會說謊。
  `show-details: always`（學習者選；8081 只給維運看。8080 的 `/readyz` 不會洩漏：自動建立的 probe group 寫死不顯示 components／details，
  `AvailabilityProbesHealthEndpointGroup:52-58`）。學習者曾把 discovery `/actuator` 多出的 `metrics` 連結誤認為 `show-details` 的效果——那是 `exposure.include`。
  ③ 放行一律用 `EndpointRequest`（8081：`toAnyEndpoint()`；8080：`toAdditionalPaths(WebServerNamespace.SERVER, "health")`），**不寫死 `/actuator/**`**。
  查證（Boot 3.5.11）：獨立 port 仍走主 context 的 `springSecurityFilterChain`（`ServletManagementChildContextConfiguration:111-116`）；
  `EndpointRequest` 會辨識 port（`:181-182`）。預設 web exposure 只有 `health`（`EndpointExposure:35`）；`show-details` 預設 `never`（`HealthEndpointProperties:41`）；
  discovery `/actuator` 預設開（`WebEndpointProperties:119`）。actuator handler mapping `order -100`（`AbstractWebMvcEndpointHandlerMapping:139`）先於 controller。
  ④ **加依賴前的現況陷阱：** `GET /actuator` 一段路徑 → 符合 redirect 的 `permitAll`（巧合放行，學習者自己看出來）→ discovery JSON；`/actuator/health` → 401。
  `/livez`、`/readyz` 同樣會被 redirect 規則巧合放行，且**不在 `RESERVED`** → 使用者的 alias（或未來序列產生的 code）會被 actuator mapping 遮蔽
  （Step 3 已加進 `RESERVED`）。**Step 3 後實測（2026-10-10）：** 8081 `GET /foo` 不帶 token → **500**（導師心中預測 401，錯）。
  原因同一課：redirect 規則是字串 pattern、**不分 port**，在 8081 也放行任何一段路徑的 GET → management context 沒有 handler →
  `NoResourceFoundException` → 主 context 的 `GlobalExceptionHandler` catch-all 也管到 8081 → 500（P4-03 後 → 404 about:blank）。無資料外洩（8081 沒東西可給），接受並記錄；
  兩段路徑（`/foo/bar`）→ 401。8080 `/actuator/health` 不帶 token → 401（`toAnyEndpoint()` 不認 8080，預測正確）
  **Step 5 測試（`ActuatorIntegrationTest`，2026-10-13）：** 必須 `RANDOM_PORT`——MOCK 環境根本不建 management 子 context
  （`ChildManagementContextInitializer:84-86`：父 context 不是 `WebServerApplicationContext` 就 return），MockMvc 也只打主 context。
  類別層級覆寫 `app.short-code.pattern=[0-9]+` 關掉巧合放行（學習者選 B；實驗：刪 `toAdditionalPaths` 規則＋拿掉覆寫 → 又綠）。
  白名單用 discovery `_links` 的 `containsOnlyKeys`（當時為了繞開 P4-03 的 500；P4-03 後理由改為「打一個沒暴露的 endpoint 只證明那一個，證明不了沒有多出來的」）。同 port 時 `local.management.port` 是 `local.server.port` 的別名
  （`ManagementContextAutoConfiguration:86-121`）→ 註解掉 `management.server.port` 時只有「主 port `/actuator/health` → 401」那條會紅
  （P4-03 Step 4 起「帶 token → 404」那條也會紅：401 那條得到 200、404 那條得到 200，2026-11-02 scratchpad 實測；見架構決策「錯誤格式」Step 4）
  ⑤ **升級成 B（同 port 不變，疊加）：** `@Order(1)` 第二條 `SecurityFilterChain`＋`securityMatcher(EndpointRequest.toAnyEndpoint())`＋`httpBasic`＋`hasRole("ACTUATOR")`
  （帳密來自環境變數），Prometheus `basic_auth`。觸發條件：8081 必須跨越不可信網路，或內網有其他團隊／服務共用。學習者首答「白名單」（方向對）／「Prometheus 用長效 JWT」（已糾正：無法撤銷＋註冊公開→`authenticated()` 擋不住陌生人）
- **metrics（P3-05 課中定案，2026-10-10）：** 學習者要求降到 Intermediate（PromQL 已忘）。`rejectedCount` 保留 `AtomicLong`＋取樣邏輯，
  以 **`FunctionCounter.builder("async.tasks.rejected", rejectedCount, AtomicLong::get)`** 公開（學習者選 B：`incrementAndGet` 單一原子步驟＋單一真實來源；
  A「`increment()` 後 `count()`」是兩步、會漏印取樣 log）。⚠️ `FunctionCounter` 對物件只持 **WeakReference**，被回收後**靜默停在最後的值**
  （Micrometer 1.15.9 `CumulativeFunctionCounter:27,35,40-41`；builder 沒有 strongReference 選項）——欄位在 singleton bean 上所以安全。
  Boot 自動綁 `executor.queued`／`queue.remaining`／`active`（`TaskExecutorMetricsAutoConfiguration:62-63`、`ExecutorServiceMetrics:381-419`），**沒有 rejection**。
  tag 基數：每個 tag 組合＝一條時間序列且常駐 registry；`http.server.requests` 的 `uri` 用 pattern、Boot 另有 `max-uri-tags: 100` 防護（`MetricsProperties:141`）。
  分工：單一請求 → log（P3-04）；系統整體 → metrics（低基數 tag）；每個實體的業務數字 → DB（`click_events`，P3-02）。學習者答對基數與 `click_events`。
  **Step 4 實作（2026-10-10）：** 註冊用 `@Bean MeterBinder`（Boot 自動綁，`MeterRegistryPostProcessor:54`；`AsyncConfig` 不需認識 `MeterRegistry`、不動 constructor）。
  測試放 `AsyncExecutorConfigIntegrationTest`（不是 `SimpleMeterRegistry` 單元測試）：直接呼叫真 executor 的 handler，斷言真 registry 的計數 `before + 1`——
  一條測試抓三種接線錯（customizer 沒套 → `RejectedExecutionException`；binder 沒綁 → `MeterNotFoundException`；沒遞增 → 數字錯）。
  `@SpringBootTest` 關掉匯出但保留 `SimpleMeterRegistry`（spring-boot-test-autoconfigure `ObservabilityContextCustomizerFactory:64-65`）。
  學習者答「`before` 不一定是 0」，補充：context 快取 → 所有整合測試共用同一個 `AtomicLong`，寫死 `1` 會變成依執行順序的 flaky test
- **API 文件（P3-06 課中定案，2026-10-13，學習者拍板選 C）：** springdoc 用 **2.8.x**（2.8.17 以 Boot 3.5.13 建置；3.x 是 Boot 4 線）。
  **預設關、`dev` profile 開、掛 8080**（同源，Try it out 可用）。理由（學習者原話）：忘了開 dev 只是本機看不到文件，不會在正式環境外洩——同 P3-04「預設安全」原則。
  未選 B1（8081 `use-management-port`＋CORS）：springdoc 在 management port 時把 `servers` 設成主程式 port（2.8.17 `AbstractOpenApiResource:1446-1458`）→ 跨來源；
  本專案無 CORS 設定，Security 只在有 `UrlBasedCorsConfigurationSource` bean 時自動套 CORS（6.5.8 `HttpSecurityConfiguration:136-140`）→ preflight 401。
  **升級觸發：** 出現學習者以外的 API 使用者（別人寫前端）或 P4-06 部署後要給面試官看 → 重評 B1／A。
  課中查證（springdoc 2.8.17 `GenericResponseService`）：① 一般 operation 沒有 `@ResponseStatus` → 文件寫 200（`ResponseEntity.status(...)` 在方法內容裡，反射看不到）；
  ② `@ExceptionHandler` 沒有 `@ResponseStatus` → `evaluateResponseStatus(..., isGeneric=true)` 回 `null`（`:669-679`）→ **一個錯誤都不列**（本專案 handler 全是此型）；
  加了 `@ResponseStatus` → `RuntimeException`／catch-all `Exception` 算 global（`:861-865`）→ **掛到每個 endpoint**；只有 checked＋`throws` 能縮小（`:847-853`）；
  ③ 方法上有明確 `@ApiResponse` 而沒有 `@ResponseStatus` → **成功回應不會自動補上**（`:464-486`，`:474` 才補回 `@ResponseStatus` 的碼）。①② 已於 Step 2 實測（`POST /api/urls` 的 responses keys 只有 `["200"]`）；③ Step 4 實測成立（`login` 只剩 `401`）→ `login` 加 `@ResponseStatus(HttpStatus.OK)`。
  🔴 **地雷（學習者實際踩到）：`@ApiResponse` 不寫 `content` → springdoc 拿方法回傳型別補上**（`:604-607`）→ 401 的範例變成 `LoginResponse`（文件說「密碼錯會拿到 token」）。
  錯誤回應一律寫 `content = @Content(schema = @Schema(implementation = ErrorResponse.class))`；`ErrorResponse` 與 controller 同 package 免 import，小心 IDE 補成 `org.springframework.web.ErrorResponse`。
  （P4-03 起 `ErrorResponse` 已刪除，改 `ProblemSchema`／`ValidationProblemSchema`＋`mediaType = APPLICATION_PROBLEM_JSON_VALUE`，見架構決策「錯誤格式」⑧；「一定要寫 `content`」的地雷不變）
  學習者首版另有：`register` 的「帳號已存在」寫成 400（實為 409 `DUPLICATE_EMAIL`）、400 描述只寫一種原因——手寫文件會說謊、編譯與測試都抓不到，正是「契約分工」的實例。
  redirect 的 302 用明確 `@ApiResponse`＋`@Header(name = "Location")`、**不加** `@ResponseStatus`（`ResponseEntity` 執行期會蓋過它＝第二來源）；`ResponseEntity<Void>` 經 `isVoid`（`:687-694`）不補 body。
  Try it out 打 redirect → `Failed to fetch`（`fetch` 自動跟隨 302 到外站 → CORS）；伺服器端照樣記點擊。已寫進 `@Operation` description，驗證用 `curl -i`。
  **Step 5 測試（只釘「壞了不會有人叫」的承諾，不寫 change-detector）：** `SecurityRoutingIntegrationTest` 預設 property 下匿名 `/v3/api-docs` → 401；
  `ApiDocsIntegrationTest`（`@TestPropertySource` 開開關，不用 `@ActiveProfiles("dev")` 免帶進 dev 的 log 設定）：開啟時 200、
  公開 endpoint `security` 恰為 `[]`（`isArray()`＋`isEmpty()`；欄位不存在時 spring-test 6.2.16 `evaluateJsonPath` 直接 `AssertionError`）、
  **規則測試**（`$.security[0].bearerAuth` exists＋`/api/urls` 的 `security` doesNotExist——學習者先做紅燈才發現只測例外時刪掉 `addSecurityItem` 全綠）、
  `login`／stats 的 `responses['200']` exists（201 不測：`@ResponseStatus(CREATED)` 是唯一來源，runtime 測試已守）。
  紅燈全做：A 拿掉 `if` → **500**（`NoResourceFoundException` → catch-all，見上方 🔴；P4-03 修好後會變 404，測試照樣紅）。
  `.paths` 不含 `/livez`／`/readyz`（`springdoc.show-actuator` 預設 `false`），redirect 路徑的 regex 被剝掉成 `/{shortCode}`。
  security 放行規則讀同一個開關：`@Value("${springdoc.api-docs.enabled:false}")`（預設 false＝刪掉 yaml 那行時 fail closed；springdoc 自己是 `matchIfMissing = true`），
  永遠放行的寫法會讓正式環境匿名 `/v3/api-docs` 經 catch-all 變 500（學習者以 token 實測預設 profile → 500）
  **Step 3 鎖頭：全域＋排除**（`OpenApiConfig` 全域 `addSecurityItem`，公開的 `register`／`login`／redirect 在**方法上**標空的 `@SecurityRequirements`——
  不標 class，免得 `AuthController` 日後的受保護 endpoint 被誤標公開）。學習者首答「逐個加入」——已糾正：`SecurityConfig` 逐條列的是公開例外，預設在 `anyRequest()`。
  不做 401／500 集中宣告：本專案 401 無 body（entry point 只設 status＋header），鎖頭即代表 401；錯誤格式待 P4-03。（P4-03 後 401 有 problem+json body，仍未集中宣告）
  🔴 **地雷（學習者實際踩到）：單數 `@SecurityRequirement`（無參數）編譯得過、靜默無效**——`name()` 預設 `""`（swagger-annotations 2.2.47 `:35`），
  springdoc 找到它後因 name 空白 `continue`（`SecurityService:206-207`），陣列長度 1 ≠ 0 → 不會走 `setSecurity(emptyList)`（`OpenAPIService:381-383`）→ 全域鎖頭照套。
  要用**複數** `@SecurityRequirements`（`value() default {}`）
  契約分工：程式碼＝現在的行為、測試（`jsonPath`）＝承諾、文件＝說明（code-first 生成部分不漂移但守不住契約；手寫 `@ApiResponse` 會漂移）。學習者首答「程式碼才是真實來源」——已補「改名時程式碼與文件一起錯」
- **決策（2026-10-01，學習者拍板）：CI 觸發條件選 B——`push` 只限 `main` ＋ `pull_request`（不過濾）。**
  學習者的實際流程是**單人、直接 commit 到 `dev`、不開 feature branch**，導師因此建議 A（`push` 不過濾），學習者仍選 B。
  後果：沒開 PR 時 push `dev` **完全沒有 CI**（PR #1 開出時已實證）。緩解做法：工作期間讓 `dev → main` 的 draft PR 開著，
  每次 push `dev` 經 `synchronize` 被測到。若學習者日後常在沒開 PR 時 push，再提一次改回 A 或 push 加 `dev`
- **規則：`dev → main` 一律用「Create a merge commit」（已由 ruleset 強制，只允許 Merge）。** squash 與 GitHub 的 rebase merge 都會產生新 SHA →
  `dev` 與 `main` 歷史分岔，下一次 PR 舊 commit 全部重列並衝突。學習者曾描述「PR + squash 合回 dev 或 main」的流程，已說明差別
- **P3-02 課中查證的地雷（細節與出處見筆記 §3–§5、§9）：**
  ① 沒寫時區的 SQL 日期運算依 **session 時區**，而它由 client 決定——PgJDBC 42.7.10 連線時送 JVM 預設時區
  （`ConnectionFactoryImpl.java:410, 463-464`）；dev DB server 是 `Etc/UTC`，本機 WSL 是 Asia/Taipei，CI 是 UTC。
  ② `timestamptz >= :date`（`LocalDate` 參數）→ date 被轉成 **session 時區的午夜**。邊界參數一律 `Instant`。
  ③ `AT TIME ZONE '+08:00'` 被當 POSIX 格式、**正負號相反**（= UTC−8）；若做 `?tz=` 只收 region ID。
  ④ native interface projection 的 alias 沒加引號 → PostgreSQL 轉小寫 → Spring Data `TupleBackedMap.get` 吞例外回 **null**。
  `::date` 原始型別 `java.sql.Date`，getter 宣告 `LocalDate` 可自動轉。
  ⑤ 衍生查詢方法多一個沒出現在方法名的參數 → **啟動失敗**（`At least 2 parameter(s) provided but only 1 ...`），整個 context 起不來。
  ⑥ 整合測試要守時區規則，必須 `SET LOCAL TIME ZONE` 強制非 UTC——否則在 CI（UTC）永遠綠；`SET LOCAL` 交易外無效
  （只發 WARNING）→ 測試 class 要 Spring 的 `@Transactional`。**不要把 `@Transactional` 加到 `IntegrationTestBase`**
  （`ClickRecordingIntegrationTest` 的 `@Async` 寫入用另一條連線，看不到未 commit 的資料）。
  ⑦ Spring 測試交易也認得 `jakarta.transaction.Transactional`（spring-test 6.2.16 `TransactionalTestExecutionListener:161` →
  spring-tx `AnnotationTransactionAttributeSource:86-90`），所以 import 錯了**不會報錯**，只是跟專案慣例不一致。
  ⑧ Mockito mock interface 時 `default` 方法也被 mock 掉（不執行實作）——把規則放進 port 的 `default` 方法會讓既有 stub 失效
- ~~⚠️ **待辦：單元測試改用 `@ExtendWith(MockitoExtension.class)` ＋ `@Mock`**（§F7@10-16 → P3.5-07）~~ → **P3.5-07 已修（2026-10-26，commit `27adb0d`）**。
  原問題：手動 `mock(...)`／`openMocks` 沒有 strict stubs → stub 錯參數（`findByShortCode("b")`）因 `Optional.empty()` 預設值而假綠，學習者犯過兩次。
  **單元測試慣例（自 P3.5-07）：** `@ExtendWith(MockitoExtension.class)`＋`@Mock` 欄位；被測物在 `@BeforeEach` **手動 `new`**（不用 `@InjectMocks`）；
  `setUp` 不放 `when(...)`；`lenient()` 只用在說得出理由的單行。切換時浮出的無效 stub：0 個。Mockito 行為細節見上方「Mockito 地雷（P3.5-07）」
- ✅ **已完成（P4-04 Step 1，commit `04804a5`；Javadoc 沒寫，改由型別表達）。原待辦（2026-10-07，P3-02 收尾後；2026-10-16 掛到 P4-04 開工第一件事，§F9@10-16——P4-04 停用端點若用它查擁有者，cache 命中時 `userId == null` → 隨 cache 狀態忽好忽壞的 403）：`UrlService.findByShortCode` 改名＋專用回傳型別。**
  現在的名字有三個問題：① 看不出 cache 命中時回傳的 `Url` **只有 `id`、`originalUrl`**（P3-02 主題 5 踩到的坑）、也看不出會擋過期；
  ② 也會用 alias 查，「ShortCode」名不副實（`UrlServiceTest` 已有參數改名 `code` 的 TODO）；③ 與 `UrlRepository.findByShortCode`
  同名但語意不同（後者只查 `short_code` 欄、不走 cache、回完整物件）。
  **第一步（小）：依用途改名** `resolveForRedirect(String code)`，加 Javadoc 寫明三個行為；與 `findByCodeIncludingExpired` 成對。
  不用 `...Cached`：cache 是機制、會變，呼叫者要知道的是後果（不完整、擋過期）。IntelliJ Rename 不會改測試方法名
  （`UrlServiceTest` 的 `findByShortCode_should...`）與註解，要手動改。單獨一個 `refactor(url): ...` commit。
  **第二步（大）：回傳專用 `record RedirectTarget(Long id, String originalUrl)`** 取代半空的 `Url` —— 名字是慣例、型別是強制，
  誤用時編譯就不過（沒有 `getUserId()`）。要動到 `RedisCacheService.get` 的回傳型別與 `RedirectController`
- **`IntegrationTestBase` 的 `@Testcontainers` 是 no-op**（2026-10-01 P2.5-07 課中發現，未登記為任務）：
  它只管理 `@Container` 欄位，而這裡沒有任何 `@Container`（容器由 static block 手動 `start()`）。
  真正起作用的是容器欄位＋`@ServiceConnection`。拿掉行為不變；留著會誤導讀者（學習者就以為它是必要元件）
- **Filter 層與 controller 層是兩套獨立的錯誤處理系統**：`@RestControllerAdvice` 接不到 filter 內產生的回應。
  未認證的回應由 `AuthenticationEntryPoint` 決定，Spring 的預設是 `Http403ForbiddenEntryPoint`（→ 403）；
  純 JWT 專案沒有 `httpBasic()`/`formLogin()` 去覆蓋它，所以 P2.5-01 前「沒帶 token」回的是 403 而非 401。
  已於 P2.5-01 覆寫為 401 + `WWW-Authenticate: Bearer`；錯誤 JSON 格式的統一延到 **P4-03** 一起做（避免做兩次）
  → **P4-03 Step 3 已統一（2026-11-02，`33ef471`）**：entry point／`AccessDeniedHandler`／`RateLimitFilter` 都經 `ProblemDetailResponseWriter`（決策 ⑨⑩）
- ~~🔴 **P4-02 必須接住（P4-01 課中實測，2026-10-29 – 10-30）**~~ → **P4-02 已全部處理（2026-10-31，`d567f62`；決策見架構決策「Compose」）。** 原內容： ① **容器裡的 `localhost` 是容器自己**：`application.yaml` 的 datasource／redis 寫死 `localhost`
  → 不覆蓋就 `Connection to localhost:5432 refused`；P4-01 驗收用 `SPRING_DATASOURCE_URL`／`SPRING_DATA_REDIS_HOST` 環境變數覆蓋＋`--network url-shortener_app_network`
  （預設 `bridge` 網路沒有名稱 DNS → `UnknownHostException`）。P4-02 要決定主機名的設定方式（例如 `${DB_HOST:localhost}`）。
  ② **優雅關閉時間不對齊**：Boot 3.5.11 `server.shutdown: graceful`、`spring.lifecycle.timeout-per-shutdown-phase: 30s`（metadata 已查）；
  `docker stop` 文件預設 10 秒，這台 Docker Desktop 不加 `-t` 實測約 3 秒 → compose 設 `stop_grace_period`。`await-termination` 預設 `false`：`@Async` 佇列照樣遺失（P3-01 已接受）。
  ③ **一定要設記憶體上限**：沒設 `-m` → `MaxRAMPercentage=75` 以主機 32 GB 計算（25% 預設時實測 8 GB）。
  ④ healthcheck 打 8080 `/readyz`（P3-05）；image 有 `curl`；8081 不進 `ports:`。⑤ `JWT_SECRET` 見上方「考慮 `${JWT_SECRET:?…}`」

## 環境注意（WSL2）

- **Repo 已於 2026-08-17 透過 `git clone` 搬到 ext4：`~/Projects/url-shortener`**（原本在 `/mnt/d` DrvFs）。
  搬家理由是 Windows 檔案系統上的 IntelliJ 連不到 Claude Code，不是為了效能或換行
- **換行（P2.5-06 已修，2026-09-30）：** `.gitattributes` 第一行 `* text=auto eol=lf`，例外 `backend/gradlew`（LF）、
  `*.bat`（CRLF）、`*.jar binary`。原本的 `/gradlew` 規則**從來沒套用到** `backend/gradlew`（`/` 錨定根目錄）。
  學習者的 IDE（`.idea` 未設 line separator = System-Dependent，最可能是 Windows 端）**仍會寫出 CRLF、也會吃掉檔案結尾換行**——
  現在 index 不受影響，但看到大量假 diff 時仍先用 `git diff --ignore-cr-at-eol` 判斷。改完 `.gitattributes` 用 `git check-attr` 驗證
- **IntelliJ 兩個造成假 diff／錯誤 commit 的行為（P3-03 課中確認）：** ① 建立新檔的當下自動 `git add` → index 裡是**空殼**
  （`AnalyticsController` 的 index 一度是空 class）→ `AM` 狀態下直接 commit 會 commit 空的 class；學習者的 `AM` 已是慣性問題，
  驗收前務必看 `git diff`（工作區 vs index）。② IDE 會把 Javadoc 段落合併成一行（spotless／palantir 不格式化 Javadoc，
  `spotlessCheck` 前後都通過）→ 兩次雜訊 hunk。建議關 Settings → Editor → Code Style → Java → JavaDoc →「Enable JavaDoc formatting」（未確認學習者已關）。
  ③ **編輯後沒存檔**（P4-02 6g）：compose／CLI 讀的是磁碟上的檔案，兩次 `up` 都讀到舊版（證據：檔案修改時間、`up` 沒有 `Recreated`）→ 改設定後先 `grep` 確認再執行
- `.git-blame-ignore-revs` 已啟用（本機 `blame.ignoreRevsFile` 已設），renormalize commit `5e2ee25` 在內
- Docker Compose（`docker-compose.yaml`）服務：`postgres:16`（`127.0.0.1:5432`）、`redis:7-alpine`（`127.0.0.1:6379`）、`app`（P4-02：`build: ./backend`、`image: url-shortener:dev`、`127.0.0.1:8080`）；
  `pgadmin` 區塊目前被註解停用（已改讀 `${PGADMIN_*}`；打開時 `"5050:80"` 要比照加 `127.0.0.1:`）。完整啟動：`docker compose up -d --build --wait`（先停 `bootRun`：同一個 8080）
- **Docker 是 Docker Desktop（29.8.2，WSL2 integration），不是 WSL 裡的原生 engine；WSL 網路模式 `mirrored`（`wslinfo --networking-mode`）。**
  後果（2026-10-30 實測）：主機連到**沒人聽的 port 不會被拒絕，而是等到逾時**（curl exit 28，不是 7）→ 檢查「port 沒對外」一律加 `--max-time`；
  `docker stop` 不加 `-t` 約 3 秒就 SIGKILL（文件寫 10 秒）。連**區網 IP**（`192.168.50.40`）上沒人在聽的 port 則是**被拒絕**（2026-10-31，P4-02 6b）。BuildKit 的 layer 快取與 cache mount 是整台 builder 共用的（任何目錄的 build 都會命中）
- **憑證來自 repo 根目錄的 `.env`（gitignored，範本 `.env.example`）。** compose 自動讀；`application.yaml` 的
  datasource **沒有 fallback**（學習者決定），所以 `bootRun` 前要載入環境變數：
  `set -a; source ../.env; set +a`（在 `backend/`）或 IntelliJ Run Configuration。沒設時錯誤是
  `password authentication failed for user "${DB_USER}"`（見上方地雷）
- 測試：`./gradlew test`（整合測試用 Testcontainers singleton pattern + `@ServiceConnection`，需要本機 Docker，**不需要 `.env`**）。
  這句話在 2026-10-01 刪掉 `BackendApplicationTests`（`abfad28`）之後才真正成立——它是純 `@SpringBootTest`，
  靠本機 compose 的 5432 ＋ 已載入的 `DB_*` 才會過，CI 第一次跑就抓到
- **CI（P2.5-07，2026-10-01；P3.5-06 改跑 `check`，2026-10-26，commit `da537d7`）：** `.github/workflows/ci.yml`，`ubuntu-latest` + `actions/checkout@v7` +
  `actions/setup-java@v6`（`temurin` / `21` / `cache: gradle`）→ step `Run checks`：`./gradlew check`（`working-directory: backend`）。
  **job 名維持 `test`＝ required check 的名字**：ruleset 按名字等，改 job 名 → PR 永遠 `Expected — Waiting for status to be reported`（bypass list 空 → 誰都不能合併），
  要改名必須同時改 ruleset。step 名可隨意改。熱 cache 實測：`check` 99s vs `test` 95s（+4s）；本機 `--profile` 新增 task 合計 1.8s
  （`spotlessJava` 1.26s > `jacocoTestCoverageVerification` 0.58s；覆蓋率的記錄成本早在 `test` 期間付了）。
  執行順序 `test` → `jacocoTestCoverageVerification` → `spotless*`：格式錯誤要等測試跑完才紅（紅燈實驗 PR #8 實證）。
  runner 設 `CI=true` → `installGitHooks` 顯示 SKIPPED（log 已證實）。PR 事件 checkout 的是 `refs/pull/N/merge`
  （run 列表的 `headSha` 會誤導）。
  🔴 **Actions cache 地雷（2026-10-26 實測）：** ① 超過 7 天沒被存取的 cache 會被清掉（10/15 → 10/26 → miss：`Run tests` 163s vs 熱 95s，含重新下載 Gradle 本體）；
  ② cache 有 scope：run 只讀得到自己 ref（PR 是 `refs/pull/N/merge`）與 base branch（`main`）的 cache——PR #8 讀不到 PR #7 存的（`gh cache list --json ref` 可查）。
  → 比較 CI 時間前先確認兩邊 cache 狀態一致（log 的 `Cache hit for:`／`cache is not found`）；不一致時用 `gh run rerun <id>` 在熱 cache 下重跑基準。
  `ubuntu-latest` 自 2026-10-19 起陸續改指 Ubuntu 26（run annotation）；10/26 的 run 仍是 `ubuntu-24.04`——行為或時間突變時先看 log 的 `Image:`／`Version:`
  **`main` 有 ruleset `protect main branch`（id `24262736`，2026-10-01 學習者建立）**：只能經 PR（approvals 0）、
  allowed merge methods 只有 **Merge**、required check `test`、禁 force push 與刪除、bypass list 空、**不**要求 linear history。
  驗證方式：`gh api repos/San-Zero/url-shortener/rules/branches/main`（建立 ≠ 生效，要查套用到分支的規則）。
  ⚠️ 導師曾推測「GitHub Free 的 private repo 不能設 required checks」——實測可以，該推測是錯的。
  後果：`main` 不能直接 push；CI 因外部因素壞掉時要先暫停 ruleset 才能合併
- **JaCoCo（2026-10-07，commit `4c9e077`）：** `test` 結束後自動產生報告（`build/reports/jacoco/test/html/index.html`）；
  80% 行覆蓋率門檻 `jacocoTestCoverageVerification` 掛在 **`check`**，`lombok.config` 讓 Lombok 產生的程式碼不計入。
  ~~CI 只跑 `./gradlew test` → 門檻（與 `spotlessCheck`）在 CI 不生效~~ → **P3.5-06（§F6@10-16）已修（2026-10-26，`da537d7`）**：CI 跑 `check`，
  門檻與格式都由 required check `test` 擋下合併（格式的紅燈實驗已做；覆蓋率門檻沒做紅燈實驗，同一機制）
- **ArchUnit：** `archunit-junit5:1.5.1`（聚合包；只加 `archunit` 核心會缺 `@AnalyzeClasses`/`@ArchTest`，
  只有 api 沒 engine 會 0 測試綠燈）。engine 以 JUnit Platform 1.14.4 編譯，Boot 3.5.11 BOM 釘在 1.12.2，實測可跑。
  規則在 `backend/src/test/.../architecture/ArchitectureTest.java`：security filter 不得 `beMetaAnnotatedWith(Component)`、
  domain 不依賴 `org.springframework..`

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
