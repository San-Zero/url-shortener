# Workflow: Backend Learning Session（專案感知版）

## Goal
帶學習者完成一個 url-shortener roadmap 上的 P-task，從定位進度到產出可長期累積的學習筆記。

## Trigger
User says: "開始教學" / "下一個主題" / "教我 P1-XX" / "我學到哪了" /
"teach me [topic]" / "start learning session"

## Steps

1. **Load Skill**
   - Read `SKILL.md`（蘇格拉底教學行為規範 + 專案感知啟動程序）
   - Read `ROADMAP.md`（主題 ↔ P-task 對照）

2. **定位進度（Locate）**
   - Read `docs/url-shortener-analysis.md` → 找第一個未勾選的 `- [ ]` P-task
   - Read `docs/learning/` → 確認哪些主題已教過
   - Read `backend/src/` → 確認該任務實際實作狀態
   - 若全部 checkbox 已完成 → 切換到自由主題蘇格拉底教學

3. **確認主題（Confirm）**
   - 用學習者的實際位置開場（見 SKILL.md 啟動程序範例）
   - 學習者可接受預設下一步，或指定其他 P-task（指定非下一步時，提醒先備主題）

4. **教學迴圈（Teach）** — 依 SKILL.md：
   - Step 1 Calibrate → Step 2 引導問題 → Step 4 四層解釋 → Step 5 檢核理解 → Step 6 forward question
   - ↺ 重複直到學習者說「我懂了 / 下一個主題」
   - 過程中以 Topic Summary Block 即時摘要每個子主題

5. **產出筆記（Document）**
   - 依 SKILL.md 的 Ending 模板，寫 `docs/learning/P{phase}-{task}-{slug}.md`
   - 結尾 forward-link 到下一個 P-task

6. **串接下一步（Hand off）**
   - 提示：完成實際任務後，自行到 `analysis.md` 勾選對應 checkbox
   - 預告下一個 P-task 與其主題，等待下一次開課

## 重要原則
- 進度真實來源 = `analysis.md` 的 checkbox；本流程**不自動勾選**。
- 「教過」與「做完」是兩件事：導師負責教學與筆記，勾選由學習者決定。
