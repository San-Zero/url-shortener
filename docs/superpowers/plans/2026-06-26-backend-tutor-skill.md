# Project-Aware Backend-Tutor Skill Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 把 `.agents/skills/backend-tutor/` 從通用蘇格拉底教學，演化成「專案感知的後端導師」——能定位學習者在 url-shortener roadmap 上的進度、跟著教、並產出對齊 P1-08 格式的學習筆記。

**Architecture:** 三個 markdown 檔各司其職：`ROADMAP.md`（主題↔P-task 對照地圖，新增）、`SKILL.md`（教學行為規範，演化）、`WORKFLOW.md`（一堂課的執行流程，演化）。進度真實來源沿用 `docs/url-shortener-analysis.md` 的 checkbox，不另建追蹤檔。

**Tech Stack:** Markdown skill 檔（Claude Code / `.agents/skills` 格式）；對應的學習專案為 Java 21 + Spring Boot 六角架構。

**驗證方式說明：** 本計畫產出為 skill 文件，無自動化測試。每個任務的「驗證」= 對照 spec 驗收標準做內容檢核，最後一個任務做端到端情境走查（模擬「下一步是 P1-10」）。

---

## File Structure

| 檔案 | 動作 | 單一職責 |
|------|------|----------|
| `.agents/skills/backend-tutor/ROADMAP.md` | Create | 主題 ↔ P-task 對照地圖（Phase 1–4），不記錄完成與否 |
| `.agents/skills/backend-tutor/SKILL.md` | Modify | 加入「專案感知啟動程序」區塊 + 升級筆記模板；保留蘇格拉底核心與通用觸發 |
| `.agents/skills/backend-tutor/WORKFLOW.md` | Modify | 開課流程改為「定位進度 → 教學迴圈 → 產出筆記 → 串接下一步」 |

參考文件（唯讀，不改）：`docs/url-shortener-analysis.md`、`docs/learning/P1-08-rest-controller.md`。

---

## Task 1: 建立 ROADMAP.md（主題 ↔ P-task 對照地圖）

**Files:**
- Create: `.agents/skills/backend-tutor/ROADMAP.md`

- [ ] **Step 1: 寫入 ROADMAP.md 完整內容**

將以下內容完整寫入 `.agents/skills/backend-tutor/ROADMAP.md`：

````markdown
# 🗺️ 教學路徑地圖：URL Shortener 後端

> 這份地圖把 `docs/url-shortener-analysis.md` 的每個 P-task 對應到「可教的後端主題」。
> **進度真實來源是 `analysis.md` 的 checkbox，不是這份檔案** —— 這裡只描述「該任務能教什麼」。
> 導師據此決定每堂課的教學內容與深度。

## 如何使用
1. 在 `analysis.md` 找到第一個未勾選的 `- [ ]` P-task → 那是學習者的當前前緣。
2. 在本表查該 P-task 對應的主題與先備知識。
3. 進入 `SKILL.md` 的蘇格拉底教學迴圈。
4. 已產出筆記的任務會在「筆記」欄標示對應檔名。

## Phase 1 — Foundation

| P-task | 任務 | 可教主題 | 先備 | 筆記 |
|--------|------|----------|------|------|
| P1-01 | 初始化 Spring Boot 專案（Gradle、依賴） | 專案結構、Gradle 依賴管理、Spring Boot 啟動 | — | |
| P1-02 | Docker Compose（PostgreSQL + Redis + App） | 容器化開發環境、Docker Compose、服務編排 | — | |
| P1-03 | Flyway + 初始 migration | DB schema 版本控管、migration 思維、冪等性 | P1-02 | |
| P1-04 | domain models：Url / User / ClickEvent | domain model 設計、六角架構 domain 層、entity vs value object | — | |
| P1-05 | UrlRepository 介面 + JPA adapter | Port/Adapter、Repository pattern、DIP、依賴反轉 | P1-04 | |
| P1-06 | Base62 編碼器 | Base62 進位制、純計算工具的分層、邊界與例外契約 | P1-04 | `P1-06-base62-encoder.md` ✅ |
| P1-07 | UrlService 建立短網址邏輯 | 依賴注入、DTO 設計、Service 協調 Repository+Encoder | P1-05, P1-06 | `P1-07-url-service.md` ✅ |
| P1-08 | UrlController `POST /api/urls` | REST controller 職責、HTTP 狀態碼、Bean Validation | P1-07 | `P1-08-rest-controller.md` ✅ |
| P1-09 | `GET /{shortCode}` redirect | HTTP redirect 301 vs 302、Location header | P1-08 | （併入 `P1-08`）✅ |
| P1-10 | Base62 + UrlService 單元測試 | JUnit 5、Mockito、邊界測試、output vs interaction 測試、TDD | P1-06, P1-07 | |
| P1-11 | Postman 手動測試 create + redirect | 手動 API 驗證、觀察 HTTP 往返、Location header 驗證 | P1-08, P1-09 | |

## Phase 2 — Auth, Cache & Rate Limiting

| P-task | 任務 | 可教主題 | 先備 |
|--------|------|----------|------|
| P2-01 | UserService 註冊與登入 | 使用者管理、BCrypt 密碼雜湊、不可逆雜湊 vs 加密 | P1-05 |
| P2-02 | AuthController register/login | 認證端點設計、請求/回應 DTO | P2-01 |
| P2-03 | Spring Security 設定 | Filter chain、public vs protected route、SecurityFilterChain | P2-02 |
| P2-04 | JwtTokenProvider 簽發與驗證 | JWT 結構、stateless auth、簽章驗證、access/refresh token | P2-03 |
| P2-05 | URL 建立關聯到登入者 | SecurityContext、關聯資料、擁有者授權 | P2-04 |
| P2-06 | RedisCacheService write-on-read | 快取策略、cache-aside、TTL、熱路徑最佳化 | P1-09 |
| P2-07 | Bucket4j rate limiter | Rate limiting、token bucket 演算法、防濫用 | P1-08 |
| P2-08 | URL 過期檢查 | TTL 過期語意、redirect 流程中的時間判斷 | P2-06 |
| P2-09 | 自訂 alias 支援 | 唯一性約束、衝突處理（409）、DuplicateAliasException | P1-08 |
| P2-10 | Testcontainers 整合測試 | 整合測試 vs 單元測試、Testcontainers、真實 DB/Redis | P1-10, P2-06 |

## Phase 3 — Analytics & Observability

| P-task | 任務 | 可教主題 | 先備 |
|--------|------|----------|------|
| P3-01 | ClickEvent 非同步記錄（`@Async`） | 非同步處理、執行緒池、不阻塞熱路徑 | P1-09 |
| P3-02 | AnalyticsService 聚合點擊統計 | 資料聚合、統計查詢、讀寫分離思維 | P3-01 |
| P3-03 | AnalyticsController stats 端點 | 查詢 API 設計、回應建模 | P3-02 |
| P3-04 | 結構化 JSON 日誌（Logback + MDC） | 結構化日誌、MDC（requestId/userId）、可觀測性 | — |
| P3-05 | Actuator health / metrics | health check、metrics 端點、production readiness | — |
| P3-06 | SpringDoc OpenAPI / Swagger UI | API 文件自動化、OpenAPI 規格 | P1-08 |

## Phase 4 — Polish & Production-Ready

| P-task | 任務 | 可教主題 | 先備 |
|--------|------|----------|------|
| P4-01 | Dockerfile 多階段建置 | 多階段 build、JRE slim image、image 體積最佳化 | P1-02 |
| P4-02 | docker-compose health checks | 部署設定、服務健康檢查、env 設定 | P4-01 |
| P4-03 | 全域例外處理（RFC 7807） | `@RestControllerAdvice`、Problem Details、統一錯誤格式 | P1-08 |
| P4-04 | URL 軟刪除（`is_active`） | 軟刪除 vs 硬刪除、查詢過濾 | P1-09 |
| P4-05 | README（架構/安裝/API） | 技術文件寫作、對外溝通 | — |
| P4-06 | 部署到雲端 VM | 部署流程、雲端基礎、stretch goal | P4-01 |
````

- [ ] **Step 2: 內容檢核**

確認 ROADMAP.md 符合：
- 涵蓋 Phase 1–4 所有 P-task（P1-01~11、P2-01~10、P3-01~06、P4-01~06）。
- 開頭明確聲明「進度真實來源是 analysis.md，本檔不記錄完成與否」。
- P1-06/07/08/09 在「筆記」欄標出既有檔名。

- [ ] **Step 3: Commit**

```bash
git add .agents/skills/backend-tutor/ROADMAP.md
git commit -m "feat(skill): add ROADMAP topic-to-task map for backend-tutor"
```

---

## Task 2: SKILL.md 加入「專案感知啟動程序」區塊

**Files:**
- Modify: `.agents/skills/backend-tutor/SKILL.md`（在 frontmatter 之後、`# 🎓 Socratic Tutor` 標題之前插入新區塊；並更新 frontmatter 的 `description` 加上專案觸發詞）

- [ ] **Step 1: 更新 frontmatter description，加入專案觸發詞**

把 frontmatter 的 `description` 區塊（目前結尾為 `...rather than a direct answer.`）末尾，新增一行說明專案模式觸發：

將這段（檔案第 7–8 行附近）：
```yaml
  Also trigger when the user seems confused about a concept and needs guided discovery
  rather than a direct answer.
```
改為：
```yaml
  Also trigger when the user seems confused about a concept and needs guided discovery
  rather than a direct answer.
  When running inside the url-shortener project, additionally trigger on
  "開始教學", "下一個主題", "教我 P1-XX", "我學到哪了", "start learning session"
  to enter project-aware backend mentoring mode (see Project Context Awareness).
```

- [ ] **Step 2: 在 `# 🎓 Socratic Tutor — Universal Teaching Mode` 標題「之後、`## Role & Identity` 之前」插入專案感知區塊**

插入以下內容：

````markdown
## 🧭 Project Context Awareness — URL Shortener 後端學習模式

When this skill runs inside the `url-shortener` project, switch on **project-aware mode**
BEFORE starting the Socratic loop. This mode wires the tutor into the project's roadmap,
progress, and note system instead of asking "你想學什麼" from scratch.

**Triggers:** "開始教學", "下一個主題", "教我 P1-XX", "我學到哪了", "start learning session".

### Startup Procedure (run BEFORE the Socratic loop)

1. **定位進度（locate the learner）** — read three sources:
   - `docs/url-shortener-analysis.md` → find the FIRST unchecked `- [ ]` P-task in Phase 1–4.
     That is the learner's current frontier.
   - `docs/learning/` → list existing notes (e.g. P1-06, P1-07, P1-08) to know what is already taught.
   - `backend/src/` code → confirm the real implementation state of that task.
2. **對應主題（map to topics）** — look up the current P-task in `ROADMAP.md` to get its
   teachable topics and prerequisites.
3. **確認開課（confirm the session）** — open with the learner's actual position, e.g.:
   > "你已完成到 P1-09，下一步是 **P1-10：為 Base62Encoder 和 UrlService 補單元測試**。
   > 這堂課會帶你學 JUnit 5 + Mockito 的測試設計與邊界案例。要從這裡開始嗎？"
   The learner may accept, or pick a different P-task.

### Mode Boundaries

- If ALL Phase 1–4 checkboxes are done → fall back to free-topic Socratic teaching.
- If the learner jumps to a non-next P-task → allow it, but flag any prerequisite topics
  from the `先備` column in `ROADMAP.md`.
- **Never auto-tick checkboxes** in `analysis.md`. 「教過 ≠ 做完」—— the learner ticks them
  after actually completing the task.
- If `docs/learning/` already has a note for this task → ask whether to overwrite, append,
  or save a new version.
- Generic triggers ("教我 X" unrelated to the project) keep the universal teaching mode below;
  do NOT force them into the roadmap.

---
````

- [ ] **Step 3: 走查檢核**

對照 spec 第 2.1 升級點，確認：
- 啟動程序讀取三個來源（analysis.md / learning/ / code）。
- 明確「不自動勾選 checkbox」。
- 保留通用觸發（generic triggers fall back to universal mode）。

- [ ] **Step 4: Commit**

```bash
git add .agents/skills/backend-tutor/SKILL.md
git commit -m "feat(skill): add project-aware startup procedure to backend-tutor SKILL"
```

---

## Task 3: SKILL.md 升級筆記模板對齊 P1-08 格式

**Files:**
- Modify: `.agents/skills/backend-tutor/SKILL.md`（替換 `### Ending a Session (Generating the Full Document)` 區段，約第 228–280 行）

- [ ] **Step 1: 替換筆記產生模板**

把現有 `### Ending a Session (Generating the Full Document)` 整個區段（從該標題到其後 "放進你的專案 `docs/` 資料夾。有需要調整任何部分嗎？" 為止），替換為以下內容：

`````markdown
### Ending a Session — Generate a Learning Note

When the learner says "結束" / "產生筆記" / "generate document" / "我要完整筆記",
write the note to `docs/learning/P{phase}-{task}-{slug}.md`
(e.g. `docs/learning/P1-10-unit-testing.md`) using the **matured format below**,
which aligns with the existing `docs/learning/P1-08-rest-controller.md`.

````markdown
# 📚 學習筆記：[主題名稱]

> **學習日期：** [YYYY-MM-DD]
> **涵蓋主題：** [對應的 P-task 與子主題，逗號分隔]
> **學習者程度：** [Beginner / Intermediate / Advanced]

---

## 目錄
1. [子主題 1](#1-子主題-1)
2. [子主題 2](#2-子主題-2)
...

---

## 1. [子主題 1]

---

**核心概念**
[一句話定義 WHAT，無術語]

**運作原理**
- [內部機制 / 類比先行，再講技術現實]

**實際應用**
```java
// 📍 Where: [layer / file path]
// 🎯 Why: [這段程式碼為何存在]
// ⚠️ What to notice: [關鍵洞見]

[最小可說明問題的程式碼]
```

**設計權衡**

| 優點 | 缺點 |
|------|------|
| ... | ... |

**常見誤解**
- ❌ 誤解：[學習者常錯的點]
- ✅ 正解：[修正後的理解]

**一句話記憶法**
> [一句抓住本質的記憶句]

---

[重複每個子主題...]

---

## [N]. 主題關聯圖

```
[ASCII 圖：說明本堂各概念如何串接，以及與前後 P-task 的關係]
```

---

## [N+1]. 建議的下一步

1. **實作（下一個 P-task）：** [forward-link 到 analysis.md 的下一個任務]
2. **閱讀：** [延伸資料]
3. **思考：** [一個指向更深理解的開放問題]

---

*此筆記由 Backend Tutor（Socratic Teaching Session）生成。*
````

After writing the file, say:
"筆記已寫到 `docs/learning/P{phase}-{task}-{slug}.md`。
記得：完成實際任務後，到 `docs/url-shortener-analysis.md` 把對應的 `- [ ]` 勾起來。
有需要調整任何部分嗎？"
`````

- [ ] **Step 2: 走查檢核**

對照既有 `docs/learning/P1-08-rest-controller.md`，確認新模板涵蓋：metadata 區塊、目錄、每子主題的「核心概念/運作原理/實際應用（含 📍🎯⚠️ 註解）/設計權衡/常見誤解/一句話記憶法」、主題關聯圖、建議的下一步（forward-link）、結尾署名。

- [ ] **Step 3: 確認新舊模板不重複衝突**

確認 SKILL.md 內既有的「Topic Summary Block」（`### Topic Summary (After Each Topic)`）與新的 Ending 模板職責不衝突：前者是「每個主題的即時摘要」，後者是「整堂課的完整筆記」。若文字有重疊造成矛盾，保留兩者但在 Ending 區段註明「彙整本堂所有 Topic Summary Block 成完整筆記」。

- [ ] **Step 4: Commit**

```bash
git add .agents/skills/backend-tutor/SKILL.md
git commit -m "feat(skill): upgrade note template to matured P1-08 format"
```

---

## Task 4: 改寫 WORKFLOW.md 為新流程

**Files:**
- Modify: `.agents/skills/backend-tutor/WORKFLOW.md`（整檔替換）

- [ ] **Step 1: 整檔替換 WORKFLOW.md**

將 `.agents/skills/backend-tutor/WORKFLOW.md` 全部內容替換為：

````markdown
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
````

- [ ] **Step 2: 走查檢核**

確認 WORKFLOW.md 六個步驟對齊 spec 第 4 節資料流（定位 → 確認 → 教學 → 產筆記 → 串接），且明確「不自動勾選 checkbox」。

- [ ] **Step 3: Commit**

```bash
git add .agents/skills/backend-tutor/WORKFLOW.md
git commit -m "feat(skill): rewrite WORKFLOW to project-aware session flow"
```

---

## Task 5: 端到端情境走查（Definition of Done 驗證）

**Files:**
- 唯讀走查：`.agents/skills/backend-tutor/SKILL.md`、`WORKFLOW.md`、`ROADMAP.md`、`docs/url-shortener-analysis.md`、`docs/learning/`

- [ ] **Step 1: 模擬定位**

人工走查：開啟 `docs/url-shortener-analysis.md`，確認第一個未勾選任務是 **P1-10**（P1-01~P1-09 為 `[x]`，P1-10 為 `[ ]`）。

- [ ] **Step 2: 模擬導師開場**

依 SKILL.md 啟動程序推導導師的第一句話。預期：能正確指出「下一步是 P1-10 單元測試」，並從 ROADMAP.md 帶出主題「JUnit 5、Mockito、邊界測試、output vs interaction 測試、TDD」與先備「P1-06, P1-07」。

- [ ] **Step 3: 驗證筆記路徑與格式**

確認若 P1-10 完成，筆記會寫到 `docs/learning/P1-10-unit-testing.md`（或相近 slug），且套用 P1-08 格式。

- [ ] **Step 4: 對照 spec 驗收標準逐項打勾**

逐項確認 spec 第 6 節：
- [ ] SKILL.md 含專案感知啟動程序，且筆記模板對齊 P1-08
- [ ] WORKFLOW.md 流程為「定位 → 教學 → 產筆記 → 串接」
- [ ] ROADMAP.md 涵蓋 Phase 1–4 所有 P-task
- [ ] 既有通用教學（「教我 X」）未被破壞
- [ ] 未新增重複的 progress 追蹤檔
- [ ] 「下一步是 P1-10」情境可正確定位並開課

- [ ] **Step 5: Commit 走查結論（如有微調）**

若走查發現措辭需微調則修正後：
```bash
git add .agents/skills/backend-tutor/
git commit -m "docs(skill): polish backend-tutor wording after dry-run review"
```
若無需修改，跳過此步。

---

## Self-Review 對照（撰寫者已執行）

- **Spec coverage：** 升級1（專案感知）→ Task 2；升級2（主題↔任務對應）→ Task 1；升級3（筆記模板）→ Task 3；流程改寫 → Task 4；DoD → Task 5。✅ 無遺漏。
- **Placeholder scan：** 無 TBD/TODO；所有檔案內容為完整可貼上的文字。✅
- **一致性：** 筆記檔名格式統一為 `P{phase}-{task}-{slug}.md`；「不自動勾選 checkbox」原則在 Task 2/4/5 一致出現。✅
