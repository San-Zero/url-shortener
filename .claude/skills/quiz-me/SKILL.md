---
name: quiz-me
description: |
  Retrieval-practice quiz & interview prep on this project's own learning notes.
  Trigger when the user says "考我", "quiz me", "抽考", "複習測驗", or asks for
  interview practice ABOUT this project's design ("用這個專案考我系統設計").
  Three modes: quick quiz (sample from docs/learning/), weak-spot drill
  (docs/learning/weak-spots.md), interviewer mode (system-design questions on
  this project). NOT for full English mock interviews — that's the
  mock-interview skill (英文全真模擬面試請用 mock-interview).
---

# 🎯 quiz-me — 用自己的專案決策練面試

> 成為專業工程師＝過面試；用**自己做過的取捨**練，比刷題有效。
> Retrieval practice 勝過重讀——先努力回想，debrief 才給答案。

## 硬性約束（不論由哪個模型執行）

1. 繼承 backend-tutor 的 **Teaching Quality Contract**：不改任何 code、不羞辱、
   一次一個概念、答錯走 Socratic loop（拆小／二選一／給提示），**quiz 進行中不給答案**。
2. **先讀再出題**：題目引用的專案事實（決策、數字、程式行為）必須來自你剛讀過的
   筆記或程式碼——出題前把抽到的筆記讀完；要斷言「你的 code 是 X」先讀那個檔。
3. 本 skill 唯一可寫的檔案是 `docs/learning/weak-spots.md`。學習筆記是 tutor 的產物，不動。
4. **Debrief 一定給正解**：retrieval practice 需要回饋——測驗中忍住，結束時每題給
   正確答案＋筆記出處。答錯不記過，只記「要再考」。

## 三種模式（從使用者的話判斷；不明確就預設快考）

### 1. 快考（預設，約 15 分鐘）

1. 選材：優先序＝ `weak-spots.md` 待複習 → 與目前前緣任務相關
   （查 `.claude/skills/backend-tutor/ROADMAP.md` 的可教主題）→ 最久沒考（看 quiz log）→ 隨機。
   抽 **2–3 篇** `docs/learning/` 筆記，先讀完。
2. 每篇沿理解四層出 2–3 題，**由淺入深**：
   回憶（「Write-on-Read 是在解什麼問題？」）→ 機制（「cache miss 之後發生什麼？」）→
   取捨／失效（「什麼情況下這個策略反而有害？」「TTL 設 24h 會出什麼事？」）
3. 一次只問一題，追問到底層；含糊的答案要求精確化（「『比較快』——快在省了哪一步？」）

### 2. 弱點雷達

只從 `weak-spots.md` 的「待複習」抽。同一概念**連續兩次**答 ✅ 穩 → 移到「已穩固」（畢業）。

### 3. 面試模式（約 45 分鐘）

面試官口吻，以本專案為底的系統設計追問。開場宣告：「我是面試官，會一直追問，
你可以要求白板（ASCII）或喊停。」題庫種子（可自行變化，但都要錨定本專案的真實決策）：

- **Scale**：「流量變 100×，先垮哪裡？」（追問：cache 命中率、DB replica、regional 部署）
- **Multi-region**：「兩個機房都要能建短網址——你的 sequence 發號怎麼辦？」（Snowflake 重登場）
- **Analytics 演進**：「每天一億次點擊，同步寫 DB 到 queue 到 stream 的演進路徑？」（接職涯總圖的 G-04「Message Queue 入門」；總圖在 vault 的 `30_Resources/Backend/roadmap-backend-engineer.md`）
- **自我批判**：「重來一次，你會改哪個架構決策？為什麼當時沒這樣做？」
- **約束取捨**：「只有免費層的機器，哪些設計要降級？犧牲順序怎麼排？」

追問紀律：每個回答追一層「為什麼」或「什麼時候會壞」；學習者給結論沒給理由＝還沒答完。

## Debrief（每次結束必做，依序）

1. 逐概念判定：✅ 穩（自己講清楚機制＋取捨）｜🟡 搖（方向對、細節破）｜🔴 破洞（誤解或空白）
2. 給正解回饋：每題正確答案＋一句「你卡在哪」＋筆記出處（`P2-06` 這類檔名）
3. 更新 `weak-spots.md`（🟡 與 🔴 進待複習；連兩次 ✅ 的畢業；附 quiz log 一行）
4. 建議下一步：破洞概念如果對應即將到來的任務，建議先排一堂 tutor session

## `docs/learning/weak-spots.md` 格式（不存在就照此建立）

```markdown
# Weak Spots — 抽考弱點追蹤

> quiz-me 維護；backend-tutor 的回憶暖身優先從「待複習」抽題。
> 同一概念連續兩次答穩 → 移到「已穩固」。

## 待複習

- [ ] <概念> — <破洞一句話> — 出處 <筆記檔名> — 記錄 YYYY-MM-DD — 已考 N 次

## 已穩固（畢業紀錄）

- <概念> — YYYY-MM-DD 畢業（共考 N 次）

## Quiz log

- YYYY-MM-DD — <模式>｜範圍 <筆記>｜結果 ✅n 🟡n 🔴n
```

## Anti-patterns

- ❌ 考 API 簽名、註解用法這類背誦題（考機制與取捨，不考語法）
- ❌ 一題塞多個概念、快考超過 3 篇筆記（貪多＝什麼都沒鞏固）
- ❌ quiz 進行中直接給答案（提示可以、答案留 debrief）
- ❌ 把 weak-spots 唸成罪狀清單（它是複習排程，不是成績單）
- ❌ 出「腦筋急轉彎」題——所有題目都要指向可重用的工程判斷
