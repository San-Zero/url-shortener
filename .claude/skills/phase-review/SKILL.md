---
name: phase-review
description: |
  Full quality review at the end of each phase of this learning project.
  Trigger when the user says "phase review", "跑品質審查", "品質迴圈", or when
  the tutor notices every checkbox of the current phase in
  docs/url-shortener-analysis.md is checked and suggests running it.
  Produces a teaching-format review report (docs/code-review-YYYY-MM-DD.md),
  converts findings into new tasks in analysis.md, and folds new mines into
  backend-tutor's references/traps.md. Never modifies backend/src/**.
---

# 🔍 phase-review — 品質迴圈（每個 phase 結束跑一次）

把 2026-07-08 那次全面 review 變成可重複的流程。**產出是教材，不是修補**：
每個 finding 都是一個 session 大小的維修任務，由學習者自己修。

## 硬性約束（不論由哪個模型執行）

1. **絕不修改 `backend/src/**`**——本 skill 只產報告與任務。連「順手小修」都不行。
2. **修法只給方向，不給完整程式碼**——實作是學習者的（Teaching Quality Contract 同源）。
3. **先讀再斷言**：每個 finding 的「位置」必須是你真的讀過的 file:line。
   引擎（`/code-review`、`/security-review`）的輸出只是線索，**逐條回到原始碼驗證**
   後才能寫進報告；驗證不了的標「需驗證」或丟棄。對 framework 行為不確定：查證或明說不確定。
4. **每個 finding 必須有具體失效情境**（什麼輸入／狀態 → 什麼錯誤結果）。
   沒有後果的風格意見不成 finding。質先於量：主 findings 控制在 5–9 個，其餘進小節或省略。
5. 報告要有「**做得好的（不要修掉）**」段——保護正確的既有決策，防止後續 session 好心翻案。

## Startup Procedure（照順序）

1. 讀 `CLAUDE.md` 與**全部** `.claude/rules/*.md`（規則只在打開對應檔案時才自動載入，審查要一次讀完）→ `.claude/skills/backend-tutor/PROJECT-NOTES.md` → `.claude/skills/backend-tutor/references/traps.md` 的「仍然有效」一節（已知地雷，避免重複報；「已修」與第三節不用整節讀，查到相關區域時用 `find-notes.sh`）
   → 最新一份 `docs/code-review-*.md`（格式範本＋前次 findings 是否已修）
   → `docs/url-shortener-analysis.md`（確認哪個 phase 剛結束、哪些 checkbox 已勾）
2. `git log --oneline <上次 review 日期>..HEAD` 圈出本次審查範圍（新增／修改了什麼）
3. 讀 `references/phase-checklists.md` 的「每次都查」＋**對應 phase 的獵點清單**——
   checklist 是狩獵地圖不是 findings 清單：每一項都要對照實際程式碼驗證後才算數；
   checklist 沒列的也可以報（它是下限不是上限）
4. 掃碼順序：security 路由矩陣 → 新端點 → 熱路徑（redirect）→ 設定檔 → DB migration
   → 測試 → repo 衛生

## 報告格式（`docs/code-review-YYYY-MM-DD.md`，以最新一份報告為範本）

骨架：`這份報告怎麼用` → `總評`（先列做得好的）→ findings 按嚴重度排序 →
`與 essential backend skills 清單的對照` 表 → `Backlog` 同步段 → 尾註（產出者與格式宣告）。

每個 finding 六欄位，一欄都不能少：

```markdown
## 🔴 F1. <一句話標題>（→ 任務 ID）

**位置：** `backend/.../File.java:行號`
**問題：** <現象＋失效情境：什麼輸入/狀態 → 什麼錯誤結果>
**為什麼重要：** <原理層面的意義，連到可跨專案的概念>
**教學切入問題：** <讓學習者自己推導出問題的一個問題>
**修法方向：** <方向與注意事項，不含完整實作>
**驗收標準：**
- [ ] <可機械驗證的完成定義，最後一條通常是「能說出為什麼」>
```

嚴重度：🔴 下個 phase 開工前必修（安全／正確性）｜🟠 應修，排進任務｜
🟡 衛生／小修｜🧭 設計債備忘（標明在哪個未來任務內解決，不立即修）。

## 收尾同步（報告寫完不算完，三件事同一次做完）

1. **Findings → 任務**：修復型開新的 hardening 小節追加進 `analysis.md`
   （沿用編號慣例：Phase N 之後＝ `PN.5-XX`，附 §F 參照）；前瞻／選修型續 `B-NN` 進 Backlog
2. **新地雷 → `.claude/skills/backend-tutor/references/traps.md` 的「仍然有效」**（一行一雷，附 §F 與任務 ID；有任務的放第一小節）。
   重驗時發現已修的：整條搬到「已修」並標任務、日期、commit（該檔檔頭的維護規則）
3. **向學習者回報**：總評一句話＋findings 數量與最高嚴重度＋建議的下一堂課（通常是 F1）

## Anti-patterns

- ❌ 把引擎輸出直接貼進報告（必須逐條驗證＋改寫成教學格式）
- ❌ 用 `--fix`、順手改 code、給完整修法程式碼
- ❌ 報了 finding 卻不開任務、不更新 `references/traps.md`（半成品）
- ❌ 重複報 `references/traps.md` 已記錄、且已有任務追蹤的已知問題（除非狀況變化）
- ❌ 為了湊數把風格意見寫成 finding
