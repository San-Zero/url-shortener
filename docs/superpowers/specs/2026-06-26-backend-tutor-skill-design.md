# 設計文件：專案感知的後端導師 Skill

> **日期：** 2026-06-26
> **狀態：** 設計已認可，待實作規劃
> **目標檔案：** `.agents/skills/backend-tutor/`

---

## 1. 問題與目標

這個 `url-shortener` 專案是學習者用來練習成為後端工程師的實作場域。
專案裡已經有：

- 一個通用的蘇格拉底教學 skill：[`.agents/skills/backend-tutor/SKILL.md`](../../../.agents/skills/backend-tutor/SKILL.md)（`name: socratic-tutor`，什麼主題都能教）
- 一份完整的路線圖：[`docs/url-shortener-analysis.md`](../../url-shortener-analysis.md)（Phase 1–4 TODO，含完成進度 checkbox）
- 既有的學習筆記：[`docs/learning/`](../../learning/)（P1-06、P1-07、P1-08，格式逐步演化成熟）
- 實際的專案 code（Java 21 + Spring Boot 六角架構）

**核心問題：** 現有 skill 是「通用教學模式」，它不知道這個專案——每次開課都要從零問「你想學什麼」，也不會跟著 roadmap 走、不會自動延續既有筆記格式。

**目標：** 把現有 `backend-tutor` 演化成一個**專案感知的後端導師**——保留蘇格拉底教學核心，但讓它接上這個專案的進度、路線圖與筆記系統，成為一個「知道學習者走到哪、下一步該學什麼」的長期學習夥伴。

---

## 2. 設計決策

### 選定方案：演化既有 `backend-tutor`（而非新建或重寫）

| 方案 | 取捨 | 採用 |
|------|------|------|
| **A. 演化既有 backend-tutor** | 保留成熟的蘇格拉底核心，只補上專案感知；改動集中、風險低 | ✅ |
| B. 新建獨立 skill | 兩個 skill 並存，職責重疊、容易混淆 | ❌ |
| C. 完全重寫 | 丟掉已驗證可用的教學核心，浪費 | ❌ |

### 三個關鍵升級

#### 升級 1 — 專案感知（Project Awareness）
Skill 啟動時，自動讀取三個來源來「定位學習者」：

1. [`docs/url-shortener-analysis.md`](../../url-shortener-analysis.md) → Phase 1–4 roadmap 與完成進度（checkbox）
2. [`docs/learning/`](../../learning/) → 已經教過的主題（避免重複、銜接前一堂）
3. 專案 code → 目前實際的分層結構與實作狀態

**效果：** 開課第一句從「你想學什麼？」變成「你已完成到 P1-09，下一步是 **P1-10 單元測試**，要從這裡開始嗎？」

#### 升級 2 — 主題 ↔ 任務對應（Topic-to-Task Map）
每個學習主題綁定一個 P-task，讓教學跟著 roadmap 走，不會發散。

- **進度的唯一真實來源**：直接用 `docs/url-shortener-analysis.md` 的 checkbox。
- **不另建 progress 追蹤檔**，避免兩份進度不同步（DRY）。
- 對照表本身放在新增的 `ROADMAP.md`（教學路徑地圖），但它只描述「主題與任務的對應關係」，不重複記錄完成與否。

#### 升級 3 — 標準化筆記輸出
把 `SKILL.md` 裡較舊的筆記模板，升級成 [`P1-08`](../../learning/P1-08-rest-controller.md) 那種成熟格式：

- 開頭 metadata（學習日期、涵蓋主題、學習者程度）
- 目錄
- 每個主題：核心概念 → 運作原理 → 實際應用（含 `📍Where / 🎯Why / ⚠️Notice` 程式碼註解）→ 設計權衡 → 常見誤解 → 一句話記憶法
- 主題關聯圖
- 建議的下一步（forward-link 到下一個 P-task，像 P1-07 → P1-08 那樣串起來）

每堂課結束自動產出 `docs/learning/P{phase}-{task}-{slug}.md`。

---

## 3. 檔案結構

演化既有資料夾，不散落新檔：

```
.agents/skills/backend-tutor/
├── SKILL.md       ← 演化：socratic 核心 + 專案感知區塊 + 升級版筆記模板
├── WORKFLOW.md    ← 演化：開課流程 = 定位進度 → 教學迴圈 → 產出筆記 → 串接下一步
└── ROADMAP.md     ←（新增）主題 ↔ P-task 對照表，教學路徑地圖
```

### 各檔職責（單一明確職責）

| 檔案 | 做什麼 | 依賴什麼 |
|------|--------|----------|
| `SKILL.md` | 教學「行為規範」：蘇格拉底迴圈、4-layer 解釋、專案感知啟動程序、筆記模板 | 讀 analysis.md / learning/ / code |
| `WORKFLOW.md` | 一堂課的「執行流程」：從定位進度到產出筆記的步驟 | 引用 SKILL.md 與 ROADMAP.md |
| `ROADMAP.md` | 「主題 ↔ P-task」對照地圖，告訴導師每個任務對應哪些可教的概念 | 對應 analysis.md 的 P-task 編號 |

---

## 4. 行為流程（一堂課的資料流）

```
學習者觸發（"開始教學" / "教我 P1-10" / "下一個主題"）
        │
        ▼
① 定位進度  ── 讀 analysis.md（找第一個未完成的 P-task）
        │      讀 learning/（確認哪些已教過）
        │      讀 code（確認實際實作狀態）
        ▼
② 確認主題  ── "你的進度在 P1-10，要從這開始嗎？"（學習者可改選）
        │
        ▼
③ 教學迴圈  ── SKILL.md 的蘇格拉底流程（calibrate → 引導問題 → 4-layer → 檢核 → forward question）
        │      ↺ 重複直到學習者說「我懂了 / 下一個」
        ▼
④ 產出筆記  ── 以升級版模板寫 docs/learning/P{phase}-{task}-{slug}.md
        │      結尾 forward-link 到下一個 P-task
        ▼
⑤ 串接下一步 ── 提示下一個任務，等待下一次開課
```

**注意：** Skill **不自動**勾選 analysis.md 的 checkbox——完成與否由學習者實際做完任務後自行決定，導師只負責教學與產出筆記。（避免「教過 ≠ 做完」的語意混淆。）

---

## 5. 邊界情境與錯誤處理

| 情境 | 行為 |
|------|------|
| analysis.md 全部 checkbox 已完成 | 進入「自由主題」模式，回到通用蘇格拉底教學 |
| 學習者想跳著學（非下一個 P-task） | 允許，但提醒前置主題是否已掌握 |
| learning/ 已有同名筆記 | 詢問是覆蓋、補充，還是另存新版本 |
| 學習者用英文提問 | 依 SKILL.md 既有語言規則，回應語言跟隨學習者 |
| 觸發通用教學詞（「教我 X」但 X 與專案無關） | 保留通用模式，不強迫綁進 roadmap |

---

## 6. 驗收標準（Definition of Done）

- [ ] `SKILL.md` 含「專案感知啟動程序」區塊，且筆記模板對齊 P1-08 格式
- [ ] `WORKFLOW.md` 流程改為「定位進度 → 教學 → 產筆記 → 串接」
- [ ] 新增 `ROADMAP.md`，涵蓋 Phase 1–4 所有 P-task 的主題對照
- [ ] 既有通用教學能力（「教我 X」）不被破壞
- [ ] 不新增重複的 progress 追蹤檔
- [ ] 用一個實際情境走查：模擬「下一步是 P1-10」能正確定位並開課

---

## 7. 刻意不做（YAGNI）

- ❌ 不另建 progress 追蹤檔（analysis.md checkbox 已是真實來源）
- ❌ 不重寫蘇格拉底教學核心
- ❌ 不改 SKILL.md 的 `name` 與通用觸發詞
- ❌ 不自動修改 analysis.md 的 checkbox
- ❌ 不做與本目標無關的重構
