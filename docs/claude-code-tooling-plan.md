# 🧰 Claude Code 工具鏈計畫 — 輔助開發的 Skill 佈局

> **日期：** 2026-07-08（Fable 5 交接 session 的建議整理）
> **用途：** 記錄「為了學習品質，Claude Code 該怎麼配置」的完整計畫。
> 未來要建 skill 時，把本文件對應章節給導師（Opus）當規格書。
> **維護規則：** 每完成一項就把狀態改成 ✅ 並記日期；計畫變更就地更新。

---

## 總原則（選工具的唯一判準）

> **自動化「衛生」，絕不自動化「學習」。**
> 會幫忙寫 code、改 code 的功能都要擋在學習碼（`backend/src/**`）之外；
> 值得加的是幫忙「驗證、審查、提問、記錄」的能力。

---

## 第一層：地基 ✅（2026-07-08 完成）

每個 session 無條件生效的基礎，比任何 skill 優先。

### 1.1 `CLAUDE.md`（repo 根目錄）✅

每個 session 自動載入。內容：hands-off 鐵律（適用所有 session，不只教學模式）、
開工前必讀清單（PROJECT-NOTES → analysis.md → review 報告）、指令、六角架構大圖、
已定案設計決策、環境陷阱（CRLF / `git add -A` 禁令 / WSL 慢建置）。

### 1.2 護欄 `.claude/settings.json` ✅

```json
{ "permissions": { "ask": ["Edit(backend/src/**)", "Write(backend/src/**)"] } }
```

- 任何對 `backend/src/**` 的編輯/寫入強制跳確認。優先序 deny > ask > allow，
  蓋得過 acceptEdits 和 auto mode。
- 定位是**減速丘不是牆**：真的要 Claude 代寫時，按同意即通過。

---

## 第二層：自建 Skill（規格書）

放在 `.claude/skills/<name>/SKILL.md`。三個就夠——skill 蔓生會稀釋 context。

### 2.1 `phase-review` — 品質迴圈 skill ✅（2026-07-10 提前建置，含 `references/phase-checklists.md` 各 phase 獵點清單；首次實戰仍排在 Phase 2.5 結束）

把 2026-07-08 那次人工全面 review 變成每個 phase 結束喊一聲就跑的流程。

- **觸發：**「phase review」、「跑品質審查」、每個 phase 全部 checkbox 勾完時由導師建議執行
- **行為：**
  1. 讀 `CLAUDE.md`、`.claude/skills/backend-tutor/PROJECT-NOTES.md`、上一份 `docs/code-review-*.md`（格式範本）
  2. 全面審查 `backend/src`、設定檔、測試、DB migration、repo 衛生（可先用內建 `/code-review` 和 `/security-review` 當引擎收集 findings，但輸出必須轉成教學格式）
  3. 產出 `docs/code-review-YYYY-MM-DD.md`，每個 finding 依既定格式：
     **位置／問題／為什麼重要／教學切入問題／修法方向／驗收標準**
  4. Findings 轉成新任務追加到 `docs/url-shortener-analysis.md`（新的 hardening 小節或 Backlog），並把新地雷折進 `PROJECT-NOTES.md`
  5. 也要寫「做得好的（不要修掉）」章節——保護正確的既有決策
- **硬性約束：** 只產報告與任務，**絕不修改 `backend/src/**`**；不給完整修法程式碼（方向即可，實作留給學習者）
- **驗收：** 報告格式與 `docs/code-review-2026-07-08.md` 一致；analysis.md 與 PROJECT-NOTES 同步更新

### 2.2 專案版 `verify` — 可執行的驗收標準 ⬜（現在就可建：跑一次內建 `/verify` 讓它 bootstrap）

- **觸發：** 內建 `/verify` 會優先找專案版 skill；tutor 的「驗收 diff」步驟也引用它
- **行為（冒煙流程）：**
  1. `docker compose up -d postgres redis`（repo 根目錄）
  2. `cd backend && ./gradlew test`（含 Testcontainers 整合測試，需 Docker daemon）
  3. `./gradlew bootRun` 起服務後走完整流程：
     `POST /api/auth/register` → `POST /api/auth/login` 取 token →
     帶 `Authorization: Bearer` `POST /api/urls` 取 shortCode →
     `GET` redirect 端點驗證 302 + `Location` header →（P2.5-01 完成後改打根路徑）
  4. 回報每一步實際觀察到的結果，不以測試綠燈代替端到端驗證
- **價值：** 「證明它會動，不是相信它會動」的職業習慣；讓任何模型都能一致地驗收

### 2.3 `quiz-me` — 複習與面試準備 skill ✅（2026-07-10 提前建置，隨時可用）

把 `docs/learning/` 的 15+ 篇筆記變成題庫。**成為專業工程師 = 過面試**，
用自己專案的設計決策練面試，比刷題有效。

- **觸發：**「考我」、「quiz me」、「模擬面試」
- **行為：**
  1. 從 `docs/learning/` 隨機抽 2–3 篇筆記（優先抽 weak-spots 裡的概念）出題
  2. 蘇格拉底式追問到底層（「為什麼 sequence 不用 UUID？」「302 和 301 對 analytics 的差別？」），不直接給答案
  3. 面試模式：以面試官口吻問系統設計題（以本專案架構為底），追問 trade-off 與 scale 情境
  4. 結束時給評語，把答不穩的概念記進 `docs/learning/weak-spots.md`
     （backend-tutor 的回憶暖身要優先複習這個檔案裡的概念）
- **硬性約束：** 遵守 backend-tutor 的 Teaching Quality Contract（不判定羞辱、不一次多概念）

---

## 第三層：內建 Skill 排進學習節奏（不用建，直接用）

| 內建 skill | 什麼時候用 | 注意 |
|---|---|---|
| `/code-review` | 每個 P-task 自己實作完、tutor 驗收後，當「第二位 reviewer」 | **絕不加 `--fix`** |
| `/security-review` | 每個 phase 結束、dev → main 合併前 | 專案全是安全面（JWT、redirect、rate limit），高度對口 |
| `/verify` | commit 前驗證改動真的會動 | 第一次跑會 bootstrap 專案版（見 2.2） |
| `/run` | 想親眼看改動在真的 app 上運作 | |
| `/fewer-permission-prompts` | 跑一次即可 | 減少之後 session 的權限彈窗 |

---

## 明確「不要」的

- **`/simplify`、`/code-review --fix`** 用在學習碼上——會直接改 code，等於請人代練
- **Skill 蔓生**——每個 skill 都是模型要讀的 context；三個銳利的自建 skill 就是上限
- **`dataviz` / `loop` / `schedule`**——等真的做 P3 dashboard 或有排程需求再說

---

## 導入時間表（對齊 roadmap）

| 時間點 | 動作 | 狀態 |
|---|---|---|
| 現在 | CLAUDE.md + 護欄 | ✅ 2026-07-08 |
| 現在 | 跑一次 `/verify` bootstrap 專案版 verify skill（§2.2） | ⬜ |
| Phase 2.5 結束 | 跑 `phase-review`（§2.1）第一次實戰（skill 已提前建置） | skill ✅ 2026-07-10；首跑 ⬜ |
| Phase 3 開始前 | 建 `quiz-me`（§2.3） | ✅ 2026-07-10（提前） |
| 每個 phase 結束 | `phase-review` + `/security-review`，findings 進 analysis.md | ⬜（常態） |

---

*來源：2026-07-08 Fable 5 交接 session。建 skill 時把對應章節整段餵給導師當規格即可。*
