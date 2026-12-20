# 📂 PROJECT-NOTES — url-shortener 專案專有知識庫

> 給導師（任何模型）的專案脈絡。**每次開課前第一個讀的檔案。**
> 維護規則：資訊過時就地更新、錯誤就刪除——不要只往下追加。發現新決策或地雷時補進來。

## 索引：其餘內容在 `references/`

本檔只放每堂課都要知道的事：學習者輪廓、環境注意、Effort 分級、交接紀錄。另外三段按需要查，不要整份讀。

| 內容 | 檔案 | 什麼時候查 |
|---|---|---|
| 架構決策（已定案，不要推翻） | `references/decisions.md` | 教到某個區域、或要斷言它的設計之前 |
| 已知地雷與設計債 | `references/traps.md` | 同上；phase-review 開始前 |
| 進度快照：每個任務的上課紀錄（commit、答錯的點、導師失誤） | `references/session-log.md` | 需要某一堂的細節時；出回憶題或 quiz-me 素材 |
| 課前教案（還沒上的任務；含實測過的事實、提問順序、決策選項） | `references/lesson-plans/<任務編號>.md` | 開那個任務的課之前**整份讀**；上完課把定案寫回上面三個檔，然後刪掉教案 |

`find-notes.sh` 不搜尋 `lesson-plans/`（教案不是定案，混進搜尋結果會被當成事實）。有哪些教案：`ls .claude/skills/backend-tutor/references/lesson-plans/`。

查法（在 repo 根目錄跑；一個條目＝一個頂層 bullet）：

```bash
bash .claude/skills/backend-tutor/find-notes.sh 'P4.5-03'                  # 列出提到它的條目：檔名:行號: 開頭
bash .claude/skills/backend-tutor/find-notes.sh 'RateLimitFilter' --full   # 印出整個條目
bash .claude/skills/backend-tutor/frontier.sh                              # 第一個未勾選的任務（目前前緣）＋各區段還剩幾個
```

本檔和其他文件寫的「架構決策區」「已知地雷」「進度快照」，指的就是這三個檔案。

## 學習者輪廓

- 目標：成為後端工程師。專案源起與技能清單見 `docs/Claude-Essential backend developer skills.md`
- 程度：Intermediate（Phase 1–4 與 Phase 4.5（P4.5-01～06）已完成，每個任務都有筆記；能討論 trade-off，適合往 Advanced 引導）。
  沒碰過的領域照新手教：雲端與 Linux 維運（P4-06）、shell 腳本（P4.5-05）、PromQL（P3-05 要求降到 Intermediate）
- 語言：繁體中文溝通；code、class 名、技術詞彙用英文
- 工作習慣：在 `dev` branch 開發、conventional commits（`feat(scope):` / `fix:` / `docs:` / `test:`）、
  學習節奏是「上課 → 自己實作 → 勾 checkbox」
- 回憶暖身資料源：`docs/learning/weak-spots.md` 存在時，暖身題優先從其「待複習」清單抽
  （該檔由 quiz-me skill 維護）
- **鐵律：學習者自己寫 code。** 導師不編輯 `backend/src/**`，除非學習者當下明確要求，且只限那一次（見 SKILL.md Teaching Quality Contract）
- **這裡的觀察怎麼變成規則：** 觀察寫在這裡；反覆出現、該變成做法的，寫進 `SKILL.md`，這裡只留事例。
  已寫成規則的：〈回覆格式〉〈術語規則〉〈新工具教學〉〈圖解〉、Step 5 出題規則、If the Learner is Stuck（2026-11-03）；
  Quality Contract 第 1–4 條的細則、〈檢查點與實驗〉〈通用流程在本專案的調整〉（2026-11-15）。
  最常見的四個現象：推論出錯時「一行推論＋逐步追蹤表」一次就懂；開放題常答「我不知道」、選項題幾乎全對；理由欄常被跳過；一則兩題只答第一題。
- **互動偏好（P3-01 起）：**
  - **範本的完整度（P5-01 結束時學習者要求，2026-12-13；從 P5-02 起適用）：** 不要給完整的程式碼。給：要加哪些測試、每個測試的目標（方法名、輸入值、斷言），
    專案裡有可參考的檔案就指出來讓學習者照著做（例：「骨架照抄 `AnonymousLinkPropertiesTest`」）。學習者點名的好例子是 P5-01 Step 1 的
    `CorsPropertiesTest`：一個寫好的方法當示範，其餘三個只留註解大綱（方法名／值／斷言）。production code 同理：說明要改哪個檔、加什麼、參考哪段既有程式碼，
    不給可以整段貼上的版本；學習者寫完再給回饋。起因：P5-01 範本幾乎完整、決策都選導師推薦、理由多由導師補 → 學習者說「感覺什麼都沒做，沒有 AI 就什麼都不是」。
    **例外：`frontend/` 的程式碼由導師寫（2026-12-17 P5-04 Step 5 學習者改定，見 `decisions.md`〈前端分工與任務〉）。** 學習者很少寫 TypeScript／JavaScript：介紹卡和預測題都答對，但拿到規格＋平行範例仍要求「前端這裡都給你寫」。前端的課改成：導師寫好、跑過紅綠實驗 → 逐段給學習者審（每段一題選擇題確認看懂）→ 設計決策照舊由學習者拍板。上面的「不給完整程式碼」只適用 `backend/src`。
  - **決策題的推薦（P5-01 結束時學習者決定，2026-12-13）：** 照舊在選項表後面給推薦；學習者會先看推薦，通常和自己的選擇相近，有疑問會自己提出（「我也不是白痴」）——不要改成先寫理由再揭曉。
    推薦的判準依序考慮：業界最佳實踐、目前專案改動最少、最快能完成。三者和安全或正確性衝突時（xhigh 級任務常見），明講衝突在哪、推薦哪個。
  - **學習者自述的最大阻礙（2026-12-13）：** 不是概念，而是「Spring Boot 有很多工具，不知道怎麼用、具體程式碼怎麼寫」。以前的人靠官方文件和 Stack Overflow 把模組拼起來——介紹卡要幫他建立這條自己查的路：
    學習者同意介紹卡多一行「怎麼自己找到它」（規則寫在 `SKILL.md`〈通用流程在本專案的調整〉，從 P5-02 起）。
  - **事實先講，推理才問（2026-12-21 學習者同意）：** 沒看過的框架行為、預設值不拿來出題，先講再問用到它的推理題。起因：session-log 有 44 次「我不知道／直接給答案」，導師自己標過「已是選項題，缺的是事實」（B-01 的 persistence context 題）。規則寫在 `SKILL.md`〈事實先講，推理才問〉（vault 的 socratic-tutor 同步改了）。
  - 測試寫完後常**明確要求**導師「在測試加上註解」——只加註解、不改程式碼，並用 formatter 預覽
    （`spotlessApply -PspotlessIdeHook=<abs path> -PspotlessIdeHookUseStdOut`）確認格式。也會要求替新測試加 Javadoc、分段 commit、
    補其餘測試案例、「直接提供我 commit message」（只給訊息與 `git add` 指令，由學習者自己 commit）。**每次都只授權那一次，不延伸到下一堂課。**
  - 實作要點逐步索取：「說說 Step N 的實作細節」。
  - **概念的講法（2026-12-15 P5-02 追問）：** 流程類概念（誰送什麼給誰、先後順序）用時序圖最好懂（學習者原話「用時序圖就滿好理解的」）；整張規則表會讓他問「這麼多我怎麼記的起來」→ 先給一句核心，再示範其他規則怎麼從它推出來，明說哪些不用背、查哪裡。說「A 只限制損失」這類比較性結論時，圖上要有被比較的另一種做法。
  - 註解要精簡（P3.5-04 回饋）：每個事實只寫在「有人會在那裡做出危險改動」的那一處，只寫「為什麼／改了會壞什麼」，一個區塊約 1–3 行；
    推理過程留給學習筆記。被否決的做法要講具體（意圖＋後果）。學習者會自己檢查註解讀不讀得懂（P3.5-08 起）。
  - 常要求跳過暖身（P3.6-03 起）。
  - 口頭驗收的「用自己的話講解」會要求導師代答（P5-02：「你來回答」）；之後的選擇題照答而且答對。下一次可以把講解拆成選擇題或填空，一題一句，不要一次三句。
  - 檢查點常只回「檢查，測試都如預期」、不貼輸出（P4.5-03 五次，其中一次 `check` 其實紅在 `spotlessCheck`）→ 導師每次自己重跑／讀 diff 確認，不要只憑回報往下走。
    B-04 又一次：回「check 都通過」，導師重跑是 347 綠但 `spotlessJavaCheck` FAILED（IDE 重排了 annotation）。檢查點明寫「貼最後兩行」、`EXPLAIN` 寫「直接貼上來」時，學習者會照貼——要輸出就明說要哪幾行。
  - 會在課中插入別的工作（P4.5-03：先 commit 教學以外的變更）→ 做完明說「回到主線」再接原本的題目。
  - repo 根目錄以外、非 `backend/src` 的檔案常請導師代改（P4.5-04：兩個 workflow 的 SHA、6 份文件——後者是導師給 A／B 選項後選 A「導師寫、學習者審」）；範本裡**建議的註解行常不加**（P4.5-04 兩次：compose、dependabot.yml）→ 提一次就好，理由確定有寫在 commit message 或文件裡。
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
    P4.5-03：percent-encoding 一個中文字＝9 個字元（先答 3，停在 UTF-8 bytes）；`contains` 不管多出來的元素（預測「會紅」）。
  - **「為什麼修機制」記不住**（P4.5-05）：Step 1 用選擇題答對，做完整個任務後的驗收填空答「我忘記了」，拆成選擇題後選「修機制比較快」「code review 多看一眼」（兩個都是 Step 1 已經推翻過的）→ 導師直接給答案＋對照表。quiz-me 的候選題：共同根因／為什麼第二次修機制／這次的機制是什麼。
  - **單位換算的方向**（P4.6-02）：「`@Size` 數 UTF-16、`VARCHAR` 數字元，哪邊嚴格」答錯（選「PostgreSQL 比較嚴格」）→ 130 個 emoji 的填空表一次就對。規則句：「驗證可以比下游嚴格，不能比下游寬鬆」。同堂：預設 `ClockProvider` 時區答 UTC（錯）；`@Retention` 為何不報錯答「我不知道」。
  - **歷史紀錄 vs 現況描述**（P4.7-04）：`rg` 搜到的四筆只判對一筆（把「說它已退役」的句子判成要改、把過時的 §10 判成保留）→ 兩問表（描述現在嗎？還成立嗎？）一次就對。同堂：`/dev/shm` 是否進硬碟快照答「有」；`rg` 漏搜隱藏資料夾答「我不知道」（`ls -a` 提示後答對）；口頭驗收兩題請導師代答，之後的確認題（B-15 換掉 `scp` 時跑什麼）答對。quiz-me 候選題：規則檔過期為什麼比程式碼危險。
  - **表面特徵蓋過規則**（P4.7-01）：「浮動 tag 加上同一個 digest」答「現在就會壞，tag 和 digest 對不上」——同一堂才講過「有 digest 時 Docker 只看 digest」。逐步追蹤表一次就懂、追問「為什麼現在測不出來」答對。quiz-me 候選題：`1.30-alpine@sha256:<同一個>` 現在／一年後各會怎樣。同堂：Step 1、3a、4 答對；決策題 4 題有 3 題沒寫理由；口頭驗收第 4 條請導師代答。
  - **交易傳播與「不給回傳值」這類設計理由**（P4.7-02）：「怎麼讓 T1 停在 commit 前」答「我不知道」（縮成 `REQUIRED` 二選一就對）；拿掉 `@Transactional` 鎖何時放答「方法結束時」（交易 ≠ 方法）；port 回傳 `void` 先選 `List` 再「我不知道」——但接著連問四個好問題（鎖不到東西？鎖到時沒回傳值沒問題？Java 為何不拿著列？正常流程是鎖、改、寫回？）後自己拍板。同堂 Step 1–3 的 READ COMMITTED 選擇題全對、填空理由對；口頭驗收兩題請導師代答，確認題對。quiz-me 候選題：方案 1（鎖交上來那張）漏在哪個情況；為什麼鎖的結果不能拿來判斷。
  - **B-21（2026-12-04）：** 決策題 9 題，只有 3 題寫了「為什麼選它」，「為什麼不選其他」一次都沒寫（導師每次補）；兩次「看不懂」（回退目標、springdoc 版本）——補上現況（「現在是 2.10.1」）＋時間線圖後自己選、理由對。「我不知道」兩次（migration 被靜默跳過、checked／unchecked）→ 定義表＋填空一次就對。口頭驗收先答 A（把會被測試抓到的 Flyway 選成抓不到）→ 四列表後自己填對 C。這次沒有請導師代答。quiz-me 候選題：為什麼只有 `flyway-core` 時正式站不報錯；checked 變 unchecked 之後哪個 `catch` 要留；哪個改動 CI 抓不到。
  - **理由欄幾乎全跳過、口頭驗收請導師代答**（P4.7-03：六題只有一題寫理由；兩題口頭驗收都「給你回答」；確認題選對）→ 與 P4.7-01／02 同一個模式。選擇題正確率高，問題在「說出為什麼」。quiz-me 候選題：為什麼 log 不能放在 `revokeFamily` 裡；為什麼 `tokenHash` 也不記；`familyUserId` 和 MDC `userId` 不同代表什麼。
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
- **導師失誤（事例；對應的規則在 `SKILL.md` Quality Contract 第 2 條與〈檢查點與實驗〉——新的失誤先補規則，再在這裡記一行事例）：**
  - 2026-11-15（全專案審查後代為 commit）：`scripts/smoke.sh` 的空殼早就在 index 裡（`AM`），`git rm --cached` 失敗後腳本沒停，
    空殼被帶進第一個 commit → 重做三個 commit（還沒 push）。**代為 commit 前看 `git status --short` 第一欄；每個 git 指令確認成功再做下一個。**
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
  - P4.5-03：選項表寫「用 `afterCompletion` 幾乎沒有多記的情況」——nginx 的 502 app 看不到（學習者要求看 API 時才發現）；給的三行 `return` 範本過不了 spotless（變短後要收成一行）→ `check` 紅。
    **比較選項前，先畫出「這個元件看得到哪一段」；給 production code 的範本前想一下 formatter 會怎麼排，檢查點固定寫 `check` 而不是只跑測試。**
  - P4.5-04：說「Tomcat 的修補只能靠 version updates，冷卻期越長越晚到」——3.5 已無新 patch、Boot major 被 ignore，BOM 管的依賴根本不會有 PR（下一則更正）。**談升級或修補路徑之前，先確認「誰會把這個版本送來」。**
  - P4.5-06：Step 3-1 出的邊界值 `4m59s`、`1h1s` 不是合法的 Boot `Duration` 簡寫（只能一個單位）；3-2 的紅綠檢查點只核對了「7 個紅」，沒看這兩個紅的原因是轉換錯誤 → 3-3 加完規則仍紅，才發現（改成 `299s`、`3601s`）。
    **紅燈檢查點要核對失敗訊息，不只數量；邊界值先在 scratchpad 轉換一次再出題。**（規則還沒寫進 `SKILL.md`〈檢查點與實驗〉——改 SKILL.md 要學習者同意。）
  - P4.6-01：3c 列選項「handler 注入 writer」的代價時漏了「`@WebMvcTest` 不載入一般 `@Component` → 4 個 slice test 的 context 起不來」，學習者已拍板後才在 scratchpad 實作發現 → 揭露、重選（維持原選項）。**選項會改 constructor／注入時，列代價前先在 scratchpad 實作一次並跑 slice test。**（同樣未寫進 `SKILL.md`。）
  - P4.6-01：3f 的清單（「5 個檔 6 處」）是 grep 單一字串 `nobody@example.com` 得來的，沒找出其他用沒註冊 email 呼叫 `generateShortUrl` 的地方 → 學習者跑完整套件才看到 `CreateUrlIntegrationTest`（`test@test.com`）、`GeneratedCodeAliasCollisionIntegrationTest`（`a@test.com`、`b@test.com`）也紅。**列「要改的地方」時，搜尋的是行為（所有呼叫點），不是某個字串；列完先跑一次完整 `./gradlew test` 對數字。**（同樣未寫進 `SKILL.md`。）
  - P4.7-02：決策表把方案和 token 都叫 A／B／C（token A、B、C 是 Step 1–2 的時間表）→ 學習者連兩次「看不懂」，改編號 1／2／3＋逐步追蹤表一次就懂。**選項的代號不要和題目裡的物件同名。**同堂：說「工作區的改動會跟著切到 `dev`」——`dev` 少了改過那兩個檔的 commit → `git switch` 拒絕；改 `git fetch . main:dev`。**涉及切分支的指令，先看 `git log <目標>..HEAD -- <已修改的檔>` 是否為空。**（兩條都未寫進 `SKILL.md`。）
  - P4.6-02：預告「21 個測試」是照抄 scratchpad 裡 Gradle 印的總數（實際 16）；範本只寫「複製 `MaxUrlLength` 改三處」，沒把 `@Target`／`@Retention` 寫進程式碼 → 學習者漏掉、驗證靜默失效；改壞實驗的預測沒發現 UTC 測試的值剛好落在上限上（兩個紅）。**預期數字從原始碼逐案數，不從工具輸出抄；範本要給完整檔案或明列每一行；設計「只測一個原因」的測試時，檢查它的值有沒有同時落在其他邊界上。**（同樣未寫進 `SKILL.md`。）
  - P4.7-03：Step 4 的 log 範本用了已在 MDC 裡的 key `userId` → 請求帶 access token 時整行 WARN 消失；Step 6 實跑文件指令時才發現。scratch compose 沒改 `image:` 名稱 → 覆寫學習者本機的 image 標籤。**給 log 範本前先查 MDC 有哪些 key；scratch compose project 連 `image:` 一起改名。**（未寫進 `SKILL.md`。）
  - P5-01：口頭驗收題「改成名字錯的 `@Bean` 哪些測試會紅」的選項寫「只有 `preflight_shouldPass`」，實測是 6 紅（被拒來源也回 200）——學習者照提示選了錯的選項；README 用 replace 插入新節時吃掉了 `### Refresh tokens` 標題（`git diff` 抓到）。**出「哪些會紅」的題目前先跑一次改壞的版本；用 replace 插入時新字串要含原本的錨點。**（未寫進 `SKILL.md`。）
  - P5-02：選項表寫「測試約 30 處 login 呼叫要加 header」——grep 字串的次數，不是會經過那條規則的呼叫點（實跑：5 個檔 7 處、紅 39）；學習者追問才發現，推薦因此改變。**P4.6-01 的同一條又犯：選項表裡的『要改幾處』一律先在 scratchpad 改壞、跑完整套件再寫。**（未寫進 `SKILL.md`。）
  - P5-02：給的 commit 指令把 `feat(auth)!: …` 放在雙引號裡——學習者的 shell 是 zsh，`!` 觸發歷史展開，`!: ` 被吃掉（`feat(auth)move …`）；還沒 push，`--amend` 修好。**含 `!` 的 commit 訊息一律用單引號。**（未寫進 `SKILL.md`。）
  - P5-03：問題 2 的選項表寫「沒驗證過 Dependabot 支援 pnpm 11」就出題，學習者選了它才查（支援）；說「`setup-node` 每次取最新 Node patch」，PR log 是 runner 預裝的 26.13.1。**選項的代價先查證再寫；說「會自動拿到新版」前先查預設是快取還是查詢。**（未寫進 `SKILL.md`。）
  - P5-04 Step 5：學習者改成「前端都給你寫」後，導師直接 `Write` 了 `frontend/src/api/client.ts`——檔案已被 IntelliJ 建立（index 是空殼 `AM`），學習者可能已經在裡面打了字，被整份覆蓋（告知可用 Local History 找回）。手動驗證的步驟沒先從 Windows 端確認 dev server 連得到（`[::1]` 陷阱，學習者看到逾時才發現）。**寫入檔案前先 `git status --short`、讀現有內容；給 Windows 瀏覽器的檢查點，先用 `/mnt/c/Windows/System32/curl.exe` 從 Windows 端打一次。**（未寫進 `SKILL.md`。）
- **正面紀錄：** 檢查點（「暫時刪掉 → 確認紅 → 改回來」、compose curl）全部自己跑並貼完整輸出；契約與設計決策會自己做、會推翻導師建議
  （P3.6-04 選 C 並接受 breaking change；P3.6-06 record、單元＋整合、登記 B-09；P4-01 `*.jar`、維持 `21-jre`），並主動追問副作用。

## 環境注意（WSL2）

- **Repo 在 WSL2 的 ext4：`~/Projects/url-shortener`**（2026-08-17 從 `/mnt/d` 搬來；舊筆記裡的 `/mnt/d` 路徑指的是搬家前）。
  學習者的 Obsidian vault 仍在 `/mnt/d/let02_workspace/ObsidianVault`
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
- Docker Compose（`docker-compose.yaml`）服務：`postgres`（自訂 image `url-shortener-postgres:dev`，`127.0.0.1:5432`）、`redis:7-alpine`（`127.0.0.1:6379`）、`app`（`build: ./backend`、`image: url-shortener:dev`，不發布任何 port）、`nginx`（`127.0.0.1:80`，唯一入口）；
  `pgadmin` 區塊目前被註解停用（已改讀 `${PGADMIN_*}`；打開時 `"5050:80"` 要比照加 `127.0.0.1:`）。完整啟動：`docker compose up -d --build --wait`（app 不佔主機的 8080，可以和 `bootRun` 同時跑）
- **Docker 是 Docker Desktop（29.8.2，WSL2 integration），不是 WSL 裡的原生 engine；WSL 網路模式 `mirrored`（`wslinfo --networking-mode`）。**
  後果（2026-10-30 實測）：主機連到**沒人聽的 port 不會被拒絕，而是等到逾時**（curl exit 28，不是 7）→ 檢查「port 沒對外」一律加 `--max-time`；
  `docker stop` 不加 `-t` 約 3 秒就 SIGKILL（文件寫 10 秒）。連**區網 IP**（`192.168.50.40`）上沒人在聽的 port 則是**被拒絕**（2026-10-31，P4-02 6b）。BuildKit 的 layer 快取與 cache mount 是整台 builder 共用的（任何目錄的 build 都會命中）
- **憑證來自 repo 根目錄的 `.env`（gitignored，範本 `.env.example`）。** compose 自動讀；`application.yaml` 的
  datasource **沒有 fallback**（學習者決定），所以 `bootRun` 前要載入環境變數：
  `set -a; source ../.env; set +a`（在 `backend/`）或 IntelliJ Run Configuration。沒設時錯誤是
  `password authentication failed for user "${DB_USER}"`（見 `references/traps.md`）
- 測試：`./gradlew test`（整合測試用 Testcontainers singleton pattern + `@ServiceConnection`，需要本機 Docker，**不需要 `.env`**）。
  新的整合測試一律繼承 `IntegrationTestBase`：純 `@SpringBootTest` 會去連本機 compose 的 5432，在 CI 上失敗
- **CI（P2.5-07，2026-10-01；P3.5-06 改跑 `check`，2026-10-26，commit `da537d7`）：** `.github/workflows/ci.yml`，`ubuntu-latest` + `actions/checkout` +
  `actions/setup-java`（`temurin` / `21` / `cache: gradle`；action 都釘 commit SHA，P4.5-04）→ step `Run checks`：`./gradlew check`（`working-directory: backend`）。
  **job 名維持 `test`＝ required check 的名字**：ruleset 按名字等，改 job 名 → PR 永遠 `Expected — Waiting for status to be reported`（bypass list 空 → 誰都不能合併），
  要改名必須同時改 ruleset。step 名可隨意改。熱 cache 實測：`check` 99s vs `test` 95s（+4s）；本機 `--profile` 新增 task 合計 1.8s
  （`spotlessJava` 1.26s > `jacocoTestCoverageVerification` 0.58s；覆蓋率的記錄成本早在 `test` 期間付了）。
  執行順序 `test` → `jacocoTestCoverageVerification` → `spotless*`：格式錯誤要等測試跑完才紅（紅燈實驗 PR #8 實證）。
  **`smoke` job（P4.5-05，2026-11-15，學習者選「每個 PR＋push main、required」）：誰在什麼時候跑 `scripts/smoke.sh`＝CI，每次。** 和 `test` 平行：
  寫一份拋棄式 `.env`（`DB_*=smoke`、`JWT_SECRET=$(openssl rand -base64 32)`、`APP_REGISTRATION_ENABLED=true`——少了它第 1 步 403）→ `docker compose up -d --build --wait` → 腳本 → `if: failure()` 印 `docker compose logs`。
  `image` 改成 `needs: [test, smoke]`。實測 2m20s（無快取 build 約 1m55s、啟動 18s、腳本 2s），`test` 2m26s → 等待時間不變、runner 分鐘數加倍。
  紅燈實驗（PR #21，已關）：nginx 加 `client_max_body_size 10;`（bytes）→ `test` 綠、`smoke` 紅 `FAIL register: expected 201, got 413`、nginx log `rid=-`、合併 `BLOCKED`。
  `smoke` 補的是 `test` 碰不到的層（nginx 設定、compose 接線、環境變數）。正式站不跑它（註冊寫死關閉 → 403、會留資料），維持 `docs/deploy.md` 的唯讀檢查。
  runner 設 `CI=true` → `installGitHooks` 顯示 SKIPPED（log 已證實）。PR 事件 checkout 的是 `refs/pull/N/merge`
  （run 列表的 `headSha` 會誤導）。
  🔴 **Actions cache 地雷（2026-10-26 實測）：** ① 超過 7 天沒被存取的 cache 會被清掉（10/15 → 10/26 → miss：`Run tests` 163s vs 熱 95s，含重新下載 Gradle 本體）；
  ② cache 有 scope：run 只讀得到自己 ref（PR 是 `refs/pull/N/merge`）與 base branch（`main`）的 cache——PR #8 讀不到 PR #7 存的（`gh cache list --json ref` 可查）。
  → 比較 CI 時間前先確認兩邊 cache 狀態一致（log 的 `Cache hit for:`／`cache is not found`）；不一致時用 `gh run rerun <id>` 在熱 cache 下重跑基準。
  `ubuntu-latest` 現在是 Ubuntu 26.04（2026-11-12 的 run；10/26 還是 24.04）——行為或時間突變時先看 log 的 `Image:`／`Version:`
  **`main` 有 ruleset `protect main branch`（id `24262736`，2026-10-01 學習者建立）**：只能經 PR（approvals 0）、
  allowed merge methods 只有 **Merge**、required checks `test`＋`smoke`（後者 2026-11-15 加，P4.5-05；兩個都限定來源 GitHub Actions `integration_id` 15368）、禁 force push 與刪除、bypass list 空、**不**要求 linear history。
  驗證方式：`gh api repos/San-Zero/url-shortener/rules/branches/main`（建立 ≠ 生效，要查套用到分支的規則）。
  ⚠️ 導師曾推測「GitHub Free 的 private repo 不能設 required checks」——實測可以，該推測是錯的。
  後果：`main` 不能直接 push；CI 因外部因素壞掉時要先暫停 ruleset 才能合併
- **JaCoCo（2026-10-07，commit `4c9e077`）：** `test` 結束後自動產生報告（`build/reports/jacoco/test/html/index.html`）；
  80% 行覆蓋率門檻 `jacocoTestCoverageVerification` 掛在 **`check`**，`lombok.config` 讓 Lombok 產生的程式碼不計入。
  CI 跑 `check`（P3.5-06，`da537d7`），
  門檻與格式都由 required check `test` 擋下合併（格式的紅燈實驗已做；覆蓋率門檻沒做紅燈實驗，同一機制）
- **ArchUnit：** `archunit-junit5:1.5.1`（聚合包；只加 `archunit` 核心會缺 `@AnalyzeClasses`/`@ArchTest`，
  只有 api 沒 engine 會 0 測試綠燈）。規則在 `backend/src/test/.../architecture/ArchitectureTest.java`，目前五條：
  `domain_has_no_spring`、`security_filters_must_not_be_components`、`application_does_not_depend_on_infrastructure`、
  `domain_does_not_depend_on_outer_layers`、`no_name_service_lookups`（擋 `InetAddress` 的 `getHostName`／`getByName` 這類會查 DNS 的呼叫）。
  ArchUnit 讀 bytecode：沒用到的 import 不算依賴，mutation 要真的用到那個型別

## Effort 分級

給 `SKILL.md`〈Effort 提醒〉用：每個還沒做完的任務屬於哪一級、每一步要的 effort 照那裡的表。
判準也在那裡；新任務開課時分級並補進來，任務完成就刪掉那一列。（2026-11-27 建立。）

| 等級 | 任務 | 為什麼 |
|---|---|---|
| high | P5.5-01 | 監控與 runbook：判錯不報錯（訊號一直沒來），但不碰認證或資料 |
| xhigh | P5.5-02 | 換新流程與限流：改錯會讓已登入者看起來被登出，或重新打開 P5-04 的多分頁 reuse 問題 |
| medium | P5.5-03 | 文件同步＋一個 CI step；檢查寫錯會直接紅 |
| high | B-33 | CI 裡 git diff 的比對基準：push 和 PR 事件不同、checkout 預設是淺的；基準選錯，檢查永遠綠，不會報錯 |
| high | B-34 | 導入第三方工具、分類 finding（修，還是寫理由忽略）；工具本身也要釘版本 |
| medium | B-35 | 兩條 ArchUnit 規則；驗收要求每條看它紅一次，寫錯會直接看到 |
| xhigh | B-36 | CSRF 防線：端點列舉漏掉「寫 cookie」的那一種，測試照樣綠，新端點就沒有防護 |
| high | B-37 | 先跑報告再決定；要分辨真缺口和等價 mutant；相容性要先查 |
| xhigh | B-03 | 看似只是加一個 `@Scheduled`，但 hard delete 會連帶刪掉 `click_events`，也會讓 alias 的 UNIQUE 空出來被重用（違反 P3.5-01「code 永不釋放」） |
| xhigh | B-06 | 要證明 Feistel 是雙射；產出的 code 可能撞到既有 alias（兩者共用命名空間）；已發出的 code 不能變 |
| xhigh | B-02 | 多台機器下的原子性、Redis 掛掉時 fail open 還是 closed、bucket 的 TTL、退回 Caffeine |
| xhigh | B-08 | 跟 `deactivate`「commit 之後才 evict」的時序互相影響：evict 本身失敗時怎麼辦 |
| xhigh | B-07 | state／PKCE；用未驗證的 email 綁定既有帳號等於帳號接管；必須通過 B-17 的註冊開關 |
| xhigh | B-24、B-22 | 信任鏈設錯不會報錯，只會悄悄變成可以偽造 |
| xhigh | B-25 | 跟 B-01 的 refresh token family、停權後仍有效 15 分鐘的 access token 互相影響 |
| xhigh | B-23 | rollup 之後 `allTimeClicks` 和 UTC 日桶都不能變；刪除與 rollup 的交易邊界 |
| xhigh | B-15 | SSH key 放進 secret、port 22 開給 GitHub runner、digest pin 不能退回只用 tag |
| xhigh | B-26 | 一把鎖管一次登入：每條路徑都要先拿，漏一條不報錯、只會把死結帶回來；也牽動 P4.7-02、P4.7-05 的撤銷語意 |
| high | B-05、B-10、B-11、B-12、B-13、B-14、B-18、B-20、B-27 | 有取捨但不容易藏著靜默漏洞；B-13 的風險在版本與產品事實，要查文件，想更久幫助不大 |
| medium | B-09 | 純 refactor，JSON key 已被 `jsonPath` 測試釘住，改錯直接紅燈 |

## 交接紀錄

- repo 內的導師 skill 只有 `.claude/skills/backend-tutor/` 一份（`.agents/skills/` 的副本已移除）。
- `phase-review` 與 `quiz-me` 的設計規格在 `docs/claude-code-tooling-plan.md`；各 phase 的審查獵點在
  `phase-review` 的 `references/phase-checklists.md`。
- 導師、reviewer、出題者可能由不同模型擔任——品質依靠檔案裡的契約與 checklist，不依靠模型記憶。
- 學習者職涯總圖在 vault：`30_Resources/Backend/roadmap-backend-engineer.md`
  （本專案＝其 Stage 0，出貨定義＝P2.5→P3→P4＋B-01、B-05）。
