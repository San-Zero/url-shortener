# 📚 學習筆記：API client 與登入流程（進行中）

> **狀態：** 進行中。已完成問題 1、2、6 的設計，以及環境檔和 Vitest 的設定；`src/api` 的實作、問題 3～5 還沒做。
> **學習日期：** 2026-12-15 開始
> **涵蓋主題：** P5-04：access token 放哪裡、頁面載入、每個請求要帶什麼、API 網址與環境檔、缺值時在 build 失敗、驗證方式
> **學習者程度：** Intermediate（TypeScript 自評：會 `async/await` 與 `fetch`，型別不熟）

---

## 目錄
1. [access token 放在哪裡、頁面載入](#1-access-token-放在哪裡頁面載入)
2. [每個 API 請求要帶什麼](#2-每個-api-請求要帶什麼)
3. [API 網址、環境檔與本機環境](#3-api-網址環境檔與本機環境)
4. [驗證方式](#4-驗證方式)

---

## 名詞表

本篇第一次出現的專有名詞。前端前置課定義過的詞（origin、site、CORS、preflight、SameSite、XSS、CSRF、Web Locks API）見 `P5-frontend-prerequisites.md`。

| 名詞 | 全名／中文 | 白話定義 | 出現在 |
|------|-----------|---------|--------|
| ES module | — | 每個 `.ts` 檔是一個 module；同一個分頁裡只執行一次，最上層的變數整個分頁共用一份 | §1 |
| 檔案最上層 | module scope | 寫在任何函式外面；不 export 時，只有同檔案的函式碰得到（像 Java 的 `private static` 欄位） | §1 |
| SPA | Single-Page Application，單頁應用程式 | 瀏覽器只載入一次 `index.html`，之後的換頁由 JavaScript 換畫面、改網址 | §1 |
| 前端路由 | client-side routing | SPA 的換頁方式：不向伺服器要新的 HTML，module 變數都還在 | §1 |
| `credentials` | `fetch` 的選項 | 決定帶不帶 cookie、存不存 `Set-Cookie`；`'same-origin'`（預設）、`'include'`、`'omit'` | §2 |
| template literal | 樣板字串 | 反引號字串，`${x}` 會把值轉成字串插進去；`null` 會變成 `"null"` | §2 |
| `import.meta.env` | Vite 的環境變數 | build 時把 `VITE_` 開頭的變數換成字串寫進 JS 檔 | §3 |
| 12-Factor App | — | 一套服務設計原則；其中一條是設定放在環境變數、不放在程式碼 | §3 |
| monorepo | — | 一個 repo 裡放好幾個 app（例如這裡的 `backend/` 與 `frontend/`） | §3 |
| `.test` 網域 | 保留網域 | 保留給測試用的頂層網域，永遠不會解析成真的主機 | §3 |
| Vitest | — | Vite 生態系的測試工具，寫法類似 JUnit | §4 |
| Playwright | — | 真的開瀏覽器跑的端對端測試工具 | §4 |
| testing pyramid | 測試金字塔 | 底層大量單元測試、上層少量端對端測試 | §4 |

---

## 1. access token 放在哪裡、頁面載入

---

**核心概念**
access token 放在 `src/api/` 某個檔案最上層、不 export 的變數；每次整頁載入都先 refresh，依結果決定畫面。

**運作原理**
- 重新整理會清掉所有 JavaScript 變數、留下 cookie → 每次載入都只剩 refresh cookie。
- `src/api` 不能 import `react`（P5-03 的 oxlint 規則）→ 用不了 `useState` → token 只能放在 module 最上層。
- 代價：token 改變時畫面不知道 → 問題 3 處理（由 `src/api` 主動通知）。
- SPA 內換頁不用 refresh；F5、輸入網址、新分頁、一般的 `<a href>` 才要。

**實際應用：載入時 refresh 的結果 → 畫面**

| refresh 的結果 | 畫面 |
|---|---|
| 還沒回來 | 載入中（不要先閃登入頁） |
| 200 | 已登入 |
| 401 `/problems/invalid-refresh-token` | 登入頁（正常狀態，不是錯誤，不重試） |
| 429、5xx、網路斷線 | 「暫時無法連線」，不當成已登出 |

```
Full page load (F5, typed URL, new tab)
  browser ── GET /links ──► server returns index.html
  JS starts from zero → accessToken = null → refresh first

In-app navigation (SPA)
  click "My links" → JS swaps the screen, URL becomes /links
  same document → module variables survive → no refresh
```

**設計權衡**

| 優點 | 缺點 |
|------|------|
| XSS 拿不到 refresh token；token 只有一份、只有一處能改 | 每次整頁載入多一次 refresh；畫面要另外接通知 |

**常見誤解**
- ❌ token 放 React state。✅ `src/api` 不能 import `react`；而且每個請求都要讀它，它屬於 client。
- ❌ refresh 回 401 就再試一次。✅ 回 401 時沒有 `Set-Cookie`，cookie 沒變，重試還是 401，還會消耗限流（20 次、每分鐘補 5 次）。
- ❌ refresh 失敗就是沒登入。✅ 只有 `/problems/invalid-refresh-token` 是；部署重啟時的 502／503 若當成登出，那 20 秒內打開網站的人都會被踢去重新登入。少了 `X-CSRF-Protection` 的 401 是 `about:blank`，是程式漏寫 header。

**一句話記憶法**
> token 住在 module 裡，載入時先問 refresh；只有 `invalid-refresh-token` 才代表登出。

---

## 2. 每個 API 請求要帶什麼

---

**核心概念**
前端和 API 不同來源：cookie、token、CSRF header 都要明確設定，設錯不報錯，只會之後「莫名登出」。

**運作原理**
- 判斷要不要 `credentials: 'include'` 的兩題：後端要從 cookie 讀資料嗎？回應會設定或清除 cookie 嗎？有一題「是」就要。login 只讀 body，但回 `Set-Cookie` → 要。
- CORS 管「JavaScript 能不能讀回應」，`credentials` 管「cookie 帶不帶、存不存」——兩道分開的檢查。
- 匿名＝沒有 `Authorization` header（B-19）；`Bearer null` 是無效 token → 401。

**實際應用：login 漏寫 `credentials` 的追蹤**

| 步驟 | 發生什麼事 | 結果 |
|---|---|---|
| 1 | `fetch` login，沒設 `credentials` | 不帶 cookie（login 本來就不需要） |
| 2 | 後端驗證 body | 200 `{accessToken}` ＋ `Set-Cookie` |
| 3 | CORS 檢查 | 來源在允許清單 → JavaScript 讀得到 body → 顯示已登入 |
| 4 | 處理 `Set-Cookie` | 不是 `include` 又跨來源 → 靜默丟掉 |
| 5 | 按 F5 | refresh 沒有 cookie → 401 → 登入頁 |

| 項目 | 規則 |
|---|---|
| `credentials` | 每個請求都用 `'include'`（學習者選 2） |
| `Authorization` | 有 access token 才送；沒有就整個 header 不送 |
| `X-CSRF-Protection` | login、refresh、logout 一定要帶 |
| `Content-Type: application/json` | 有 JSON body 才帶（沒帶會 415） |

**設計權衡**

| 選項 | 優點 | 缺點 |
|------|------|------|
| 1 只有 auth 三個請求 `include`（導師推薦） | 最小權限；和 CSRF header 同一組，幾乎沒有成本 | client 有兩種送法 |
| **2 每個請求都 `include`（選這個）** | client 只有一種送法 | refresh token 隨每個請求送出；日後有人把 cookie 寫進 log 時外洩次數較多，而且不會報錯 |

**常見誤解**
- ❌ login 沒帶 `credentials` 會失敗。✅ 會成功，cookie 被丟掉，F5 才發現。
- ❌ 外洩次數越多越容易被發現。✅ 外洩不報錯，次數不會變成警訊。

**一句話記憶法**
> 跨來源的 cookie 要自己說 `include`；沒有 token 就不送 header。

---

## 3. API 網址、環境檔與本機環境

---

**核心概念**
API 網址是公開的 build 時設定：放在 commit 進 repo 的 `frontend/.env.development`／`.env.production`，缺值時讓 build 失敗。

**運作原理**
- 後端在**啟動時**讀環境變數（值留在伺服器）；Vite 在 **build 時**把 `VITE_*` 換成字串寫進 JS（每個訪客都下載得到）→ 只能放公開值。沒有 `VITE_` 前綴的變數不會進 bundle。
- 業界照「是不是秘密、什麼時候讀」分設定，不照前後端分：後端的 `.env` 不進 git 是因為有秘密。
- 根目錄的 `.env` 是 compose 的檔（compose、VM 的 `COMPOSE_FILE`、CI smoke、`bootRun` 都讀它），不搬。
- 缺值時 `vite build` 照樣 exit 0、網址變成字串 `undefined` → 在 `vite.config.ts` 檢查，讓 `pnpm dev`、`pnpm build`、`pnpm test` 一開始就失敗。
- `localhost` 和 `127.0.0.1` 是不同 site（沒有可註冊網域時，整個主機名稱就是 site；port 不算）→ 頁面 `localhost:5173` 打 `127.0.0.1` 的 API，`SameSite=Strict` cookie 不存也不送。

**實際應用**

```
frontend/.env.development   VITE_API_BASE_URL=http://localhost        (pnpm dev)
frontend/.env.production    VITE_API_BASE_URL=https://url.sanzero.me  (pnpm build)
frontend/.env.test          VITE_API_BASE_URL=http://api.test         (pnpm test / Vitest)
```

```ts
// 📍 Where: frontend/vite.config.ts
// 🎯 Why: a missing or malformed value still builds; stop before anything is served
// ⚠️ What to notice: loadEnv reads .env.[mode]; Vitest runs in mode "test"
export default defineConfig(({ mode }) => {
  checkApiBaseUrl(loadEnv(mode, process.cwd(), 'VITE_').VITE_API_BASE_URL)
  // ...
})
```

實測（headless Chromium，`__Host-` Strict cookie）：

| 頁面 → API | login 的 `credentials` | cookie 存下？ | 下一個請求帶？ |
|---|---|---|---|
| `localhost` → `localhost` | `include` | 是 | 是 |
| `localhost` → `localhost` | 預設值 | 否 | 否 |
| `localhost` → `127.0.0.1` | `include` | 否 | 否 |

**設計權衡**

| 選項 | 優點 | 缺點 |
|------|------|------|
| **1 模式檔進 git（選這個）** | Vite 官方做法；CI 不用改；不用範本檔 | 前後端設定方式不同 |
| 2a `frontend/.env`＋範本 | 和後端同一套做法 | 多一份要複製的檔；CI 要傳值 |
| 2b 根目錄 `.env`＋`envDir: '..'` | 只複製一次 | 前端讀的檔裡有秘密，只剩 `VITE_` 前綴一道防線 |

**常見誤解**
- ❌ 前後端應該用同一種設定方式。✅ 兩邊的設定本質不同：執行時的秘密 vs build 時的公開值。
- ❌ `127.0.0.1` 和 `localhost` 是同一個東西。✅ 對 cookie 來說是兩個 site。
- ❌ 前端要部署到另一台伺服器。✅ build 完是靜態檔案；P5-06 會在同一台 EC2 的 nginx 和 Cloudflare Pages 之間選。值在 build 時就寫死了。

**一句話記憶法**
> `VITE_` 的值全世界都看得到；缺了就讓 build 倒下，不要讓使用者先看到。

---

## 4. 驗證方式

---

**核心概念**
邏輯用 Vitest 加假的 `fetch` 測；cookie 和 CORS 只有真的瀏覽器看得到，每批到 Chrome 手動驗一次。

**運作原理**
- 這個任務的風險（只重試一次、兩次 refresh 排隊）都是「剛好同時」的情境，手動幾乎測不到。
- Node 26 內建 `navigator.locks`（和瀏覽器同一個 API）→ 測試跑的是真的鎖；兩個並行呼叫模擬兩個分頁。
- `.env.test` 用 `http://api.test`：不小心送出真的請求會直接失敗，不會打到本機。

**設計權衡**

| 選項 | 優點 | 缺點 |
|------|------|------|
| 1 只手動 | 不用新工具 | 沒有回歸測試；同時發生的情境測不到 |
| **2 Vitest＋手動（選這個）** | 測得到邏輯；鎖是真的 | 多一個套件和 CI 步驟；cookie 仍要手動 |
| 3 Playwright | 什麼都看得到 | CI 要下載瀏覽器、起整個 stack；同時 refresh 仍難觸發 |

**一句話記憶法**
> 邏輯交給 Vitest，cookie 交給瀏覽器。

---

*進行中：完成任務後補上問題 3～5、主題關聯圖、建議的下一步與附錄。*
