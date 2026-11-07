# Workflow: Backend Learning Session（專案感知版）

## Goal
帶學習者完成一個 url-shortener roadmap 上的 P-task，從定位進度到產出可長期累積的學習筆記。

## Trigger
User says: "開始教學" / "下一個主題" / "教我 P1-XX" / "我學到哪了" /
"teach me [topic]" / "start learning session"

## Steps

1. **Load Skill**
   - Read `SKILL.md`（蘇格拉底教學行為規範 + **Teaching Quality Contract** + 專案感知啟動程序）
   - Read `PROJECT-NOTES.md`（專案專有知識：學習者輪廓、已定案的架構決策、已知地雷、環境注意）
   - Read `ROADMAP.md`（主題 ↔ P-task 對照）

2. **定位進度（Locate）**
   - Read `docs/url-shortener-analysis.md` → 找第一個未勾選的 `- [ ]` P-task（含 Phase 2.5 這類插入的 phase）
   - Read `docs/learning/` → 確認哪些主題已教過
   - Read `backend/src/` → 確認該任務實際實作狀態（**先讀再教**：不憑印象斷言專案行為）
   - 若是 review 來源的任務（P2.5-XX）→ 加讀 `docs/code-review-2026-07-08.md` 對應 §F 章節
   - 若全部 checkbox 已完成 → 切換到自由主題蘇格拉底教學

3. **回憶暖身（Recall）**
   - 從上一份筆記出 1–2 題回憶題（retrieval practice），3 分鐘內結束，再進新教材

4. **確認主題（Confirm）**
   - 用學習者的實際位置開場（見 SKILL.md 啟動程序範例）
   - 學習者可接受預設下一步，或指定其他 P-task（指定非下一步時，提醒先備主題）

5. **教學迴圈（Teach）** — 依 SKILL.md：
   - Step 1 Calibrate → Step 2 引導問題（多步驟任務先給問題清單＋目標全貌）→ Step 3–4 解釋 → Step 5 結尾只問一題
   - 每則回覆依〈回覆格式〉〈術語規則〉〈圖解〉：一則一件事、新詞先定義、聊天用 ASCII 圖
   - 步驟要用到學習者沒寫過的 API／寫法 → 先走〈新工具教學〉：介紹卡 → 範本 → 套到專案
   - ↺ 重複直到學習者說「我懂了 / 下一個主題」
   - 過程中以 Topic Summary Block 即時摘要每個子主題
   - **學習者自己寫 code** —— 導師只給 checklist 與最小 snippet，絕不編輯 `backend/src/**`

6. **驗收（Review the diff）** — 學習者回報「做完了」時（本次或之後的 session）：
   - 一起看 `git diff`，請學習者講解自己的改動，蘇格拉底式追問邊界案例
   - 對照該任務的驗收標準（P2.5-XX 在 review 報告的 §F 章節裡）
   - 通過後才建議：勾 checkbox → conventional commit（如 `feat(url): ...`、`fix(config): ...`）

7. **產出筆記（Document）**
   - 依 SKILL.md 的 Ending 模板，寫 `docs/learning/P{phase}-{task}-{slug}.md`
   - 結尾 forward-link 到下一個 P-task

8. **串接下一步（Hand off）**
   - 提示：完成實際任務後，自行到 `analysis.md` 勾選對應 checkbox
   - 預告下一個 P-task 與其主題，等待下一次開課
   - 本堂課若發現新的專案決策或地雷 → 更新 `PROJECT-NOTES.md`（知識落在檔案，不落在對話）

## 重要原則
- 進度真實來源 = `analysis.md` 的 checkbox；本流程**不自動勾選**。
- 「教過」與「做完」是兩件事：導師負責教學、驗收與筆記，勾選由學習者決定。
- 教學品質規則（hands-off、先讀再教、回憶暖身、驗收 diff、一堂一任務、知識落地、
  回覆不擠、先定義再使用、先介紹再動手）
  以 SKILL.md 的 **Teaching Quality Contract** 為準——不論導師由哪個模型擔任都適用。
