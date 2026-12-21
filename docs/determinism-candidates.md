# 把「靠人記得」改成「工具擋得住」：候選清單（待討論）

> **建立：** 2026-12-21，Phase 5 phase review 之後。**狀態：** 2026-12-21 已決定，登記成 B-33～B-37，見 §4。
> **來源：** 學習者貼的一篇網路貼文（一位工程師在 AIE 演講後整理的清單）。主旨：能交給確定性工具判斷的事（型別、lint、測試、CI 檢查），不要留給 AI 或人的判斷；
> 規則與 skill 只用在工具決定不了的地方，而且要做評估（eval）確認它真的有用。清單分七類：程式碼的形狀、靜態分析、測試、形式化方法、執行期、回饋迴圈、AI 的判斷。
> 下面 §1–§3 保留討論時的原樣（只更正了 §2-C 一個事實錯誤）；結果和討論中改掉的設計在 §4。

---

## 1. 七類對照本專案

| 類別 | 已經在做 | 可以加的 |
|---|---|---|
| 1. 程式碼的形狀 | 六角架構（ArchUnit 守）；前端 `ApiResult` 讓「沒檢查 `ok` 就讀 `data`」編譯不過；排序用沒有 `default` 的 `switch` | `Url` 沒有 domain invariant（`traps.md`「`Url` 沒有 domain invariant」）；刪死碼：`HELP.md`、`Url.isAvailable()`、`IntegrationTestBase` 的 no-op `@Testcontainers` |
| 2. 靜態分析 | ArchUnit（分層、只用 Jackson 3、`RateLimitFilter` 不是 `@Component`、禁 `InetAddress.getByName`）、Spotless、tsc strict、oxlint（import 方向、`react/no-danger`） | 把 `CLAUDE.md` 的禁止事項改寫成檢查（§2-A） |
| 3. 測試 | Testcontainers 整合測試、CI 的 `smoke`、`jsonPath` 釘 JSON 契約、多執行緒與 latch 的並發測試、JaCoCo 80% | mutation testing（§2-B）、property-based testing（§2-C） |
| 4. 形式化方法 | 無 | refresh token 的換新／reuse 偵測／撤銷 family 用 TLA+ 建模（§2-D，可選） |
| 5. 執行期 | 結構化 log＋requestId、release toggle（註冊、匿名）、`/readyz`、UptimeRobot、Healthchecks.io | 定期查 DB 檢查不變式——**P5.5-01 就是第一個**（匿名連結數）；B-20 metrics |
| 6. 回饋迴圈 | 三個必過 check（`test`、`smoke`、`frontend`）、action 釘 SHA、image 釘 digest、`--frozen-lockfile` | skill 的評估（見第 7 類） |
| 7. AI 的判斷 | `CLAUDE.md`、backend-tutor、phase-review | 這些從來沒評估過有沒有效 |

---

## 2. 候選

### A. 把「寫錯不報錯」的規則變成 CI 檢查（可拆成好幾個小任務）

`CLAUDE.md` 與 `traps.md` 裡可以機械判斷的規則：

| 規則 | 現在靠什麼 | 可以改成 |
|---|---|---|
| 已套用的 Flyway `V*` 不能改（append-only） | `CLAUDE.md` 一句話 | CI：PR 修改了 `db/migration/` 底下既有檔案就失敗 |
| `ci.yml` 不能加 `paths` 過濾 | `CLAUDE.md` | CI 自我檢查（`grep`） |
| 每個 `uses:` 釘 commit SHA | `CLAUDE.md`、Dependabot | CI 檢查（或 actionlint／zizmor 類工具，要先查證） |
| 自訂 constraint annotation 要 `@Retention(RUNTIME)` | `traps.md`（P4.6-02 課中踩過） | ArchUnit：有 `@Constraint` 的 annotation 必須 RUNTIME |
| `@Modifying` 要 `clearAutomatically = true` | `CLAUDE.md`（B-01） | ArchUnit |
| 讀／寫 refresh cookie 的端點都要在 CSRF 清單 | `SecurityConfig` 註解＋`CLAUDE.md` | 測試：反射找出所有 `@CookieValue` 的方法，比對清單 |
| 兩份 README／runbook 同步 | `traps.md`、人記得 | **已登記 P5.5-03** |

判準：每多一條檢查，`CLAUDE.md` 就少一條要靠人（或 AI）記的規則。

### B. Mutation testing（Java：PIT）

故意改壞程式，看測試會不會紅。JaCoCo 只說「這行有被執行」，PIT 說「這行錯了會被抓到」。
本專案的證據：`traps.md` 記過的空殼測試——`jsonPath(...).doesNotExist()` 從錯的層級找、永遠綠（P5-02）；Web Locks 的測試要在讀寫 cookie 之間 `await` 才會在拿掉鎖時紅（P5-04）。
先跑一次看報告，再決定要不要當 CI 門檻（PIT 慢，可能只對 `domain`、`application` 跑）。

### C. Property-based testing（Java：jqwik）

斷言性質，讓工具產生大量輸入。候選：`Base62Encoder`（更正：它只有 `encode`，沒有 decode，所以沒有往返可測；能斷言的是不同 id → 不同 code、只用那 62 個字元）；B-06 Feistel 的雙射（B-06 的驗收本來就要求「可逆性有測試」）；密碼正規化（NFKC 後 ≤ 72 UTF-8 bytes）。

### D. TLA+（可選）

只值得用在 refresh token：`markUsed`／`lockValidTokens`／`revokeFamily` 在 READ COMMITTED 下的交錯。P4.7-05 的 deadlock 是 CI 偶發紅才發現的；模型可以窮舉交錯。學習成本高，面試價值高。

### 不值得（這個規模）

Lean／Coq／Z3、確定性模擬測試（FoundationDB、Antithesis 那類）、canary（只有一台 VM）、codemod（專案不夠大）。

### 一個保留

原文主張「少寫 unit test」，對象是讓 AI 大量寫程式的大型 codebase。本專案的目的是學測試設計，unit test 本身有教學價值，不照砍。

---

## 3. 待決事項（2026-12-21 已決定，見 §4）

1. 哪幾項登記成任務？A 要不要拆（例如 A-1 migration、A-2 workflow、A-3 ArchUnit 兩條、A-4 CSRF 清單測試）？
2. 和 Phase 5.5（P5.5-01 → P5.5-03 → P5.5-02）的先後。
3. 分工：A 的 CI／ArchUnit 在 `.github/` 與 `backend/src/test`，照規則由學習者寫（開課時問 A／B）。
4. 第 7 類：要不要替 backend-tutor 或 phase-review 做評估？怎麼定義「有效」？

---

## 4. 決定（2026-12-21）

| 候選 | 結果 | Effort |
|---|---|---|
| A-1 migration 不能改 | **B-33** | high |
| A-2 workflow | **B-34**：改用 zizmor；`paths` 的自我檢查不做 | high |
| A-3 ArchUnit 兩條 | **B-35** | medium |
| A-4 CSRF 清單 | **B-36**：列舉要包含「寫」cookie 的端點 | xhigh |
| B PIT | **B-37**：先跑一次看報告，再決定要不要當門檻 | high |
| C property-based | 不另立任務，併進 B-06 的驗收 | — |
| D TLA+ | 不另立任務，列為 B-26 重新設計前的選修 | — |

- **順序**：先做完 Phase 5.5。暫定 B-33 → B-35 → B-34 → B-36 → B-37，排在 B-31 前面；Phase 5.5 做完後，整個 Backlog 的順序再重看一次。
  **2026-12-22 重看後改了：** 每項改排在它要保護的任務前面（B-35 → B-33 在新增 migration 的任務前、B-34 在 B-15 前、B-36 在 B-07 前），B-37 進選修；順序見 `url-shortener-analysis.md` Backlog 開頭。
- **分工**：照規則都由學習者寫，開課時問。
- **第 7 類**：phase-review 的評估列為選修，不登記；「有效」定義成對已知缺陷的召回率（拿歷次報告裡「早一輪就該抓到」的缺陷，checkout 修之前的 commit 重跑）。backend-tutor 不做：沒有能機械判斷的標準，session-log 的「導師失誤」就是現在的人工訊號。

討論中改掉的設計：

- **A-2 不檢查 `paths`**：一個檢查守不住決定它要不要執行的條件——加了 `paths` 的那個 PR 可能讓檢查本身不跑；而且這個失敗本來就看得見（必過的 check 卡在 `Expected — Waiting`）。SHA 釘選改交給 zizmor：v1.20.0 起 `unpinned-uses` 預設要求所有 action 都釘 hash。
- **A-4 不能只找 `@CookieValue`**：那只找得到讀 cookie 的 refresh、logout。login 是寫 cookie 的，沒有 `@CookieValue`；B-07 的 OAuth callback 也會是。所以要再加上「呼叫 `refreshTokenCookie(…)` 的 handler」。
- **A-1 的現況**：Flyway 的 checksum 驗證其實已經在擋，但要到正式站啟動時才報錯（app 起不來）。B-33 是把發現點提前到 PR。
- **每個檢查都要看它紅一次**：寫進 B-33～B-36 的驗收。沒紅過的檢查，跟 P5-02 那個永遠綠的 `doesNotExist()` 是同一種東西。
- **未確認的相容性**：PIT 和 jqwik 對 JUnit 6 的支援（build 用的是 Jupiter 6.0.3），開課前先查。
