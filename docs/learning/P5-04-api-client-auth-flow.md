# 📚 學習筆記：API client 與登入流程

> **學習日期：** 2026-12-15 至 2026-12-18
> **涵蓋主題：** P5-04：access token 放哪裡、頁面載入、每個請求要帶什麼、API 網址與環境檔、缺值時在 build 失敗、驗證方式、TypeScript 型別、Vitest 與假 `fetch`、測試之間的 module 狀態、`client.ts` 第一批、401 自動 refresh 與重試、single-flight、通知畫面、跨分頁的 Web Locks、等鎖的上限、錯誤分流（結果物件、`network`／`loggedOut`／`http`、`Retry-After`、`X-Request-ID`）、logout（伺服器先登出、同一把鎖、通知其他分頁）
> **學習者程度：** Intermediate（TypeScript 自評：會 `async/await` 與 `fetch`，型別不熟）

---

## 目錄
1. [access token 放在哪裡、頁面載入](#1-access-token-放在哪裡頁面載入)
2. [每個 API 請求要帶什麼](#2-每個-api-請求要帶什麼)
3. [API 網址、環境檔與本機環境](#3-api-網址環境檔與本機環境)
4. [驗證方式](#4-驗證方式)
5. [TypeScript 型別、Vitest 與 `client.ts` 第一批](#5-typescript-型別vitest-與-clientts-第一批)
6. [401 → refresh → 重試一次](#6-401--refresh--重試一次)
7. [跨分頁：refresh 包在 Web Locks 裡](#7-跨分頁refresh-包在-web-locks-裡)
8. [錯誤分流：失敗交給頁面的形狀](#8-錯誤分流失敗交給頁面的形狀)
9. [logout：伺服器說好才算登出](#9-logout伺服器說好才算登出)
10. [主題關聯圖](#10-主題關聯圖)
11. [建議的下一步](#11-建議的下一步)

---

## 名詞表

本篇第一次出現的專有名詞。前端前置課定義過的詞（origin、site、CORS、preflight、SameSite、XSS、CSRF、Web Locks API、OWASP）見 `P5-frontend-prerequisites.md`；`HttpOnly`、`Max-Age` 見 `P5-02-refresh-token-cookie.md`。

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
| type annotation | 型別註記 | 變數、參數、回傳值後面的 `: 型別`；tsc 在編譯時檢查，執行時全部刪掉 | §5 |
| union | 聯集型別 | `string \| null`：是這個或那個 | §5 |
| strict | 嚴格模式 | TypeScript 7 預設開啟；`string` 不包含 `null`，可能是 null 要寫出來 | §5 |
| literal union | 字串字面值 union | `'a' \| 'b'`：只能是這幾個字串之一，拼錯 tsc 就報錯 | §5 |
| type alias | 型別別名 | `type X = …`：替一個型別取名字 | §5 |
| `Promise<T>` | — | 非同步結果的容器；`async` 函式一定回傳它，`await` 拆開得到 `T` | §5 |
| reject | — | Promise 以錯誤結束；`await` 那一行會拋例外（例：網路斷線時的 `fetch`） | §5 |
| `erasableSyntaxOnly` | tsconfig 選項 | 只允許「刪掉也不影響執行」的語法；`enum` 會產生執行時程式碼，所以被擋 | §5 |
| `export` | — | 其他檔案能 `import` 它；沒寫就只有本檔看得到 | §5 |
| spread | 展開 | `{ ...init, x: 1 }`：複製所有屬性，寫在後面的蓋掉前面的（同 Python `{**init, 'x': 1}`） | §5 |
| optional chaining | — | `a?.b`：`a` 是 `undefined`／`null` 時結果是 `undefined`，不拋錯 | §5 |
| `vi.stubGlobal` | Vitest | 把全域的東西（例如 `fetch`）換成假的；`vi.unstubAllGlobals()` 換回來 | §5 |
| `mockResolvedValueOnce` | Vitest | 下一次呼叫回傳一個已完成的 Promise；用完之後回 `undefined` | §5 |
| order-dependent | 順序相依 | 測試的結果取決於前面還跑了誰 | §5 |
| isolation | 隔離 | 每次執行從乾淨的狀態開始；Vitest 以檔案為單位 | §5 |
| dynamic import | 動態 import | `await import('./x')`：執行時才載入 module | §5 |
| module registry | module 快取 | 同一個 module 只執行一次，之後的 import 都拿同一份；`vi.resetModules()` 清掉它 | §5 |
| single-flight | — | 同一件事同時只做一次：第一個人去做，同時要做的人等同一個結果 | §6 |
| `.finally` | Promise 的方法 | 成功或失敗都會執行的 callback（同 Java 的 `finally`）；回傳的 Promise 等 callback 跑完才完成 | §6 |
| observer | 觀察者模式 | 對方登記一個 listener，狀態改變時呼叫所有 listener（同 Java 的 listener、Spring 的 `ApplicationEvent`） | §6 |
| `useSyncExternalStore` | React 的 hook | 讓 React 畫面跟著「React 以外的狀態」更新；吃 `subscribe` 和 `getSnapshot` 兩個函式 | §6 |
| deferred | — | 何時完成由測試決定的 Promise：測試握著 `resolve`，呼叫時假伺服器才算回應 | §6 |
| `navigator.locks.request` | Web Locks API 的方法 | `request(名稱, 選項, callback)`：拿到同名的鎖才執行 callback，callback 回傳的 Promise 結束時放鎖；同一個 origin 的所有分頁排同一個隊 | §7 |
| `AbortSignal.timeout(ms)` | 瀏覽器內建 | 產生一個 ms 毫秒後自動觸發的取消訊號；交給 `fetch` 會取消請求，交給 `locks.request` 只取消「還沒拿到鎖」的等待 | §7 |
| `AbortController` | 瀏覽器內建 | 手動觸發的取消訊號：`controller.abort()`；測試用它頂替計時器 | §7 |
| secure context | 安全環境 | HTTPS，或 `http://localhost`／`127.0.0.1`；`navigator.locks` 只在這裡存在 | §7 |
| BroadcastChannel | 瀏覽器內建 | 同一個 origin 的分頁之間互傳訊息的頻道，發送的分頁自己收不到；4a 否決拿它共享 token，logout 拿它通知其他分頁 | §7、§9 |
| double-check | — | 拿到鎖之後再查一次共用的快取，別人已經做完就直接用（我們的 token 不共用，用不上） | §7 |
| problem detail | RFC 9457 的錯誤格式 | 後端每個錯誤的 JSON body：`type`、`title`、`status`、`detail`，見 `P4-03-problem-details-error-contract.md` | §8 |
| unhandled rejection | 沒人接住的 Promise 失敗 | `async` 函式丟了例外、呼叫者沒有 `catch`：只在 Console 印紅字，畫面沒反應 | §8 |
| discriminated union | 可辨識聯集 | 每種形狀都有一個固定欄位（這裡是 `kind`、`ok`），TypeScript 看它的值就知道其他欄位有哪些 | §8 |
| `instanceof` | — | `x instanceof Response`：`x` 是不是這個 class 產生的物件；TypeScript 也會因此縮小 `x` 的型別 | §8 |
| `Access-Control-Expose-Headers` | CORS 的 header | 跨 origin 時，除了少數基本 header，頁面只讀得到這裡列出的 header；沒列的 `headers.get` 得 `null` | §8 |
| `Retry-After` | HTTP header | 429、503 回應上的「至少等幾秒再來」；也可以是日期，我們只認秒數 | §8 |
| `import type` | 只 import 型別 | 編譯後整行刪掉，不會在執行時載入那個 module | §8 |
| axios、ky | — | 常見的 `fetch` 包裝函式庫，非 2xx 預設丟例外 | §8 |
| TanStack Query | — | React 常用的資料請求函式庫，預期失敗以例外表示 | §8 |
| microtask | 微任務 | Promise 完成後排隊執行的小段程式；目前的程式一跑完就執行，比任何計時器和網路回應都早 | §9 |
| supabase-js | — | Supabase（提供資料庫和登入功能的服務）的 JavaScript client，常被拿來當登入流程的參考實作 | §9 |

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

## 5. TypeScript 型別、Vitest 與 `client.ts` 第一批

---

**核心概念**
`client.ts` 第一批做三件事：每個請求帶對的東西、login 存 token、整頁載入時用 refresh 決定畫面；Vitest 用假的 `fetch` 測邏輯，每個測試先拿一份新的 module。

**運作原理**
- **型別只在編譯時存在**：`pnpm build` 的 `tsc -b` 檢查型別；`pnpm test`（Vitest）和 `pnpm dev` 只把型別刪掉就跑。實測：測試檔裡 `const n: number = 'x'`，Vitest 照樣綠 → 每批都要跑 `pnpm build`。
- **和 Python typing 的對照**：`str | None` ↔ `string | null`；`Literal['a','b']` ↔ `'a' | 'b'`；`async def f() -> T` ↔ `async function f(): Promise<T>`（TypeScript 寫 Promise 本身，少了它 tsc 報 `TS1064`）。不能用 `enum`：`erasableSyntaxOnly` 擋下（`TS1294`）。
- **`fetch` 是全域函式** → `vi.stubGlobal('fetch', vi.fn())` 換掉；`mockResolvedValueOnce` 用完後假 `fetch` 回 `undefined`，程式多打一次請求會紅在 `TypeError: Cannot read properties of undefined (reading 'ok')`——重試的測試要另外斷言 `toHaveBeenCalledTimes`。
- **Vitest 的隔離以檔案為單位**：同一個測試檔裡 module 只執行一次，最上層的 `let accessToken` 被所有測試共用。實測：第二個測試拿到前一個留下的 `'Bearer abc'`，單獨跑卻是綠（順序相依）。

**實際應用**

```ts
// 📍 Where: frontend/src/api/client.ts
// 🎯 Why: one place decides what every request carries
// ⚠️ What to notice: credentials comes AFTER ...init, so a caller cannot turn it off
export async function apiFetch(path: string, init?: RequestInit): Promise<Response> {
  const headers = new Headers(init?.headers)
  if (accessToken !== null) {
    headers.set('Authorization', `Bearer ${accessToken}`)   // no token → no header at all
  }
  return fetch(`${API_BASE_URL}${path}`, { ...init, headers, credentials: 'include' })
}
```

| 呼叫者傳的 `init` | `{ credentials: 'include', ...init }` | `{ ...init, credentials: 'include' }` |
|---|---|---|
| 沒有 `credentials` | `'include'` | `'include'` |
| `credentials: 'omit'` | `'omit'`：cookie 被丟掉 | `'include'` |

| refresh 的結果 | `refresh()` 回傳 | 為什麼 |
|---|---|---|
| 200 | `'loggedIn'`（並存 token） | — |
| 401 `/problems/invalid-refresh-token` | `'loggedOut'` | 只有這個 type 代表登入結束 |
| 401 `about:blank`（漏 CSRF header）、429、5xx | `'unavailable'` | 程式錯或暫時問題，不能把人踢去登入頁 |
| `fetch` reject（斷線、CORS 擋下）、body 不是 JSON | `'unavailable'` | `try/catch` 接住；沒接住的話例外傳到畫面，停在「載入中」 |

```ts
// 📍 Where: frontend/src/api/client.test.ts
// 🎯 Why: a fresh module per test, so one test's login never leaks into the next
// ⚠️ What to notice: never import client statically too — that copy is not reset
let client: typeof import('./client')

beforeEach(async () => {
  vi.resetModules()
  client = await import('./client')
  vi.stubGlobal('fetch', vi.fn())
})
afterEach(() => vi.unstubAllGlobals())     // resetModules does not undo stubGlobal
```

驗證：12 個測試全綠；在 scratchpad 副本故意改壞 4 種（`credentials` 放 `...init` 前、`Bearer null`、所有 401 都登出、refresh 漏 CSRF header），每種至少 1 個紅。Chrome 手動驗（Console 貼 `const c = await import('/src/api/client.ts')`）：login → F5 → `restoreSession()` 得 `'loggedIn'`；刪掉 cookie → `'loggedOut'`（Console 那行紅色的 `401` 是 Chrome 記錄失敗請求，不是程式錯）。

**設計權衡（測試之間怎麼重設 module 狀態）**

| 選項 | 優點 | 缺點 |
|------|------|------|
| **1 `vi.resetModules()`＋動態 import（選這個）** | 之後新增的最上層變數自動重設；Vitest 文件寫明的用途 | 測試檔不能在檔頭 import client，每次呼叫寫 `client.xxx` |
| 2 export `resetForTests()` | 檔頭照常 import | 每加一個變數都要記得補，漏了不報錯；正式程式碼多一個任何 feature 都能呼叫的清除函式 |
| 3 `afterEach` 呼叫 `logout()` | 不用新工具 | 測試依賴另一個函式；清不掉進行中的 refresh |

**常見誤解**
- ❌ `{ credentials: 'include', ...init }` 會讓所有請求都不帶 cookie。✅ 展開只覆蓋 `init` 裡**有**的 key；只有呼叫者自己傳 `credentials` 時才被蓋掉。
- ❌ 拿掉 `try/catch` 也會走到最後的 `return 'unavailable'`。✅ reject 讓 `await` 那一行直接拋例外，後面都不執行。
- ❌ `pnpm test` 綠就代表型別沒錯。✅ Vitest 不檢查型別，要看 `pnpm build`。
- ❌ 在 WSL2 跑 `pnpm dev`，Windows 的瀏覽器一定連得到 `localhost:5173`。✅ Vite 預設只綁 `[::1]`，Windows 只轉 IPv4 進來 → 逾時；`server.host: '127.0.0.1'` 修好，網址仍用 `localhost`。

**一句話記憶法**
> 型別看 `tsc`、邏輯看 Vitest、cookie 看瀏覽器；module 狀態每個測試重拿一份。

---

## 6. 401 → refresh → 重試一次

---

**核心概念**
帶著 token 卻收到 401，就 refresh 一次、重試一次；同一個分頁同時收到的 401 共用同一個 refresh；只有 refresh 說「登入結束」才清 token、通知畫面。

**運作原理**
- **哪些 401 要 refresh（3a）**：這個後端裡，帶了 token 卻 401 只有一個原因（無效或過期）；沒帶 token 的 401 refresh 救不了。前端讀不到 `WWW-Authenticate`（CORS 只開放 `X-Request-ID`、`Retry-After`），所以只能用「有沒有帶 token」判斷。login、refresh 走不重試的 `send`，否則 refresh 自己的 401 會再 refresh → 無限遞迴。
- **只重試一次（3b）**：剛發的 token 還 401，就不是過期問題，再 refresh 也一樣；結果原樣交給呼叫者。
- **single-flight（3c）**：兩個 refresh 帶同一個 cookie → 第二個被當成重複使用 → 整個家族撤銷 → 莫名登出、不報錯。把進行中的 refresh 存在 `refreshing`，同時來的 401 都 `await` 它；`.finally` 清回 `null`，否則下一次過期會一直拿到舊結果。補強：請求送出時的 token 已經被換過 → 直接用新的重試，不再 refresh。
- **refresh 沒成功（3d）**：`loggedOut` → 清 token、通知；`unavailable` → **保留過期的 token**，伺服器恢復後下一個請求自己觸發 refresh（清掉的話請求不帶 token，3a 不 refresh，一直 401 到 F5）。
- **通知**：`subscribe(listener)`＋`getSessionState()`，正好是 React `useSyncExternalStore` 吃的形狀，`src/api` 不用 import `react`。套用結果寫在 `try` 外面：listener 拋例外時，`loggedOut` 不會被 `catch` 改判成 `unavailable`。

**實際應用**

```
A: GET /api/urls (Bearer old) ─► 401 ─► refreshing is null → start refresh ─┐
B: GET /api/urls (Bearer old) ─► 401 ─► refreshing is set  → await it ──────┤
                                        one POST /refresh ─► 200 new token ─┘
A, B: retry with Bearer new ─► 200, 200        finally: refreshing = null
```

```ts
// 📍 Where: frontend/src/api/client.ts
// 🎯 Why: one refresh per expiry, however many requests hit the 401 at once
// ⚠️ What to notice: .finally clears it, or the next expiry reuses this old result
function refreshOnce(): Promise<SessionState> {
  if (refreshing === null) {
    refreshing = refresh().finally(() => {
      refreshing = null
    })
  }
  return refreshing
}
```

| refresh 的結果（因 401 觸發） | `accessToken` | 通知畫面 | 呼叫者拿到 |
|---|---|---|---|
| `loggedIn` | 換成新的 | 不用 | 重試的結果 |
| `loggedOut` | `null` | 要 | 原本的 401 |
| `unavailable` | 保留舊的 | 不用 | 原本的 401（問題 5 再定） |

測試製造「同時」：refresh 回 deferred → `await settle()`（等一個計時器，所有排隊中的 Promise 回呼都跑完）→ 兩個 401 都已進 `refreshOnce` → 才讓 refresh 回應。改壞 9 種（不做 single-flight、沒清 `refreshing`、拿掉補強、沒帶 token 也 refresh、重試後再 refresh、`unavailable` 清 token、`loggedOut` 不清、login 走 `apiFetch`、listener 例外被吞），每種至少 1 紅。重試無限迴圈只在 Promise 之間打轉，計時器永遠輪不到，連 Vitest 的逾時都停不下來 → 假伺服器在 refresh 超過 10 次時讓 `fetch` 失敗，迴圈自己結束、斷言報出次數。

Chrome 手動驗：登入後等 15 分鐘以上，`Promise.all` 兩個 `apiFetch('/api/urls')` → `[200, 200]`；nginx log 同一秒內是兩個 401 → 一個 refresh 200 → 兩個 200。

**設計權衡**

| 決策 | 選的 | 否決的（代價） |
|---|---|---|
| 3a 哪些 401 | 帶 token 的 401；auth 三個不重試 | 任何 401（遞迴、白白 refresh）；讀 `WWW-Authenticate`（要改後端） |
| 3c 同分頁合併 | single-flight＋補強 | 只靠問題 4 的鎖排隊（每個 401 各 refresh 一次，限流 20／+5 per min） |
| 3d 通知 | `subscribe`／`getSessionState` | 每頁自己看 401（漏寫、分不出原因）；`CustomEvent`（字串事件名、全域） |

**常見誤解**
- ❌ 401 就 refresh。✅ 只有帶 token 的 401；refresh 自己的 401 再 refresh 是無限遞迴。
- ❌ refresh 失敗就清 token。✅ 只有 `invalid-refresh-token` 才清；暫時失敗清掉 token，伺服器恢復後也回不來。
- ❌ 同一個分頁不會有重複使用的問題。✅ 兩個請求同時 401、各自 refresh，就是重複使用。
- ❌ Vitest 的 `testTimeout` 一定停得下卡住的測試。✅ 只在 Promise 之間打轉的迴圈不讓計時器執行，要在假伺服器加上限。

**一句話記憶法**
> 帶 token 的 401 才 refresh，一次過期只 refresh 一次，只有 `invalid-refresh-token` 才登出。

---

## 7. 跨分頁：refresh 包在 Web Locks 裡

---

**核心概念**
single-flight 只合併同一個分頁的 refresh；所有分頁共用一個 cookie 罐，所以 refresh 再包一層所有分頁共用的鎖，一次只讓一個分頁換 cookie。

**運作原理**
- **為什麼要鎖**：每個分頁各載入一份 module，`refreshing` 各一份；兩個分頁同時 refresh（例：重開 Chrome 一次還原兩個分頁）就是帶同一個 cookie 換兩次 → 後到的被當成重複使用 → 整個登入撤銷，前端不報錯。
- **拿到鎖之後照樣 refresh（4a）**：cookie 是 `HttpOnly`，程式碼碰不到它的值；`fetch` **送出那一刻**瀏覽器才從罐子拿 cookie。前一個分頁換完 → 罐子裡是沒用過的 R2 → 再 refresh 是安全的。
- **鎖放到回應處理完（逐段審 1）**：瀏覽器在 `fetch` resolve 之前就存下 `Set-Cookie`；鎖包住「送出 → 回應」整段，下一個分頁拿到鎖時罐子一定已經換好。送出就放鎖 → 下一個分頁帶 R1 → 撤銷。
- **等鎖有上限，請求不取消（4b）**：用戶端的逾時不能比伺服器做完的時間短——請求被取消，回應就不會被處理，罐子留著已用過的 R1，伺服器卻已經換新 → 下一次 refresh 撤銷整個登入。所以 `AbortSignal.timeout(15_000)` 只交給 `locks.request`（還沒拿到鎖才有作用），不交給 `fetch`。
- **沒有 `navigator.locks` 不退回（4c）**：Vite 8 的 build 目標（Chrome 111、Firefox 114、Safari 16.4）都比 Web Locks 新；只有非 secure context 會缺，那裡 CORS 也擋掉所有 API。缺的時候丟 `TypeError` → `catch` → `'unavailable'`。

**實際應用**

```
Tab A: get lock ─► POST /refresh (R1) ─► 200, Set-Cookie: R2 ─► release
Tab B: wait (at most 15 s) ......................................─► get lock
                                       ─► POST /refresh (R2) ─► 200, R3
```

```ts
// 📍 Where: frontend/src/api/client.ts, refresh()
// 🎯 Why: one refresh at a time across all tabs of this origin
// ⚠️ What to notice: the signal limits the wait only; callRefreshEndpoint handles the
//    whole response before the lock is released
outcome = await navigator.locks.request(
  REFRESH_LOCK,
  { signal: AbortSignal.timeout(REFRESH_LOCK_WAIT_MS) },
  callRefreshEndpoint,
)
```

鎖加在 `refresh()` 裡，`refreshOnce` 的 single-flight 不變：同一個分頁先合併成一個 refresh，再和其他分頁排隊。

測試：第二份 module（`vi.resetModules()` 後再 import）就是第二個分頁，兩份共用 `fetch` 和 Node 26 真的 `navigator.locks`。假伺服器模擬共用的 cookie 罐和重複使用偵測：送出時讀罐子、`await settle()` 之後才換罐子——少了這個延遲，A 讀 R1 到換成 R2 在同一個同步步驟做完，拿掉鎖測試照樣綠（scratchpad 實測）。等鎖上限的測試用 `AbortController` 頂替 `AbortSignal.timeout`，自己觸發；假 `fetch` 不理會 `signal`，所以要另外斷言 refresh 的 `init.signal` 是 `undefined`。改壞 7 種（不加鎖、送出就放鎖、每個分頁不同鎖名、等鎖的訊號也取消請求、等 1.5 秒、沒有鎖就不加鎖照送、等鎖不設上限），每種至少 1 紅。

Chrome 手動驗：兩個視窗並排，`setTimeout` 對準同一個整分鐘呼叫 `restoreSession()` → 兩邊都 `loggedIn`；nginx log 同一秒兩個 `POST /api/auth/refresh` 200、沒有 401，app log 沒有 `Refresh token reuse detected`。

**設計權衡**

| 決策 | 選的 | 否決的（代價） |
|---|---|---|
| 4a 拿到鎖之後 | 照樣 refresh（每個分頁各一次） | BroadcastChannel 共享 token（多一套機制，只省幾個請求） |
| 4b 卡住時 | 等鎖最多 15 秒，請求不取消 | 不設上限（第 k 個分頁最多等 k × 60 秒）；`fetch` 加逾時（比伺服器短 → 撤銷整個登入） |
| 4c 沒有 `navigator.locks` | 不退回 → `'unavailable'` | 退回不加鎖（在那裡默默換回撤銷登入的漏洞） |

**常見誤解**
- ❌ 排隊的分頁會帶它開始時的 cookie。✅ 瀏覽器在送出那一刻才從罐子拿；程式碼根本拿不到 `HttpOnly` cookie 的值。
- ❌ single-flight 已經防住重複 refresh。✅ 它只在一個分頁裡；每個分頁有自己的 module 狀態。
- ❌ 請求卡住就加逾時取消。✅ 會改變伺服器狀態的請求，用戶端取消不代表伺服器沒做；要限制的是「等待」，不是「請求」。
- ❌ 測試綠了就代表抓得到錯。✅ 假伺服器沒模擬出時間差，拿掉鎖也是綠的——要用改壞版確認測試會紅。

**一句話記憶法**
> 鎖包住「送出到回應」整段；等鎖可以放棄，送出去的請求不能取消。

---

## 8. 錯誤分流：失敗交給頁面的形狀

---

**核心概念**
頁面呼叫 API 只會拿到兩種結果：成功的資料，或一個說明「哪一種失敗」的物件；失敗用回傳的，不用丟的。

**運作原理**
- **頁面只會看到兩種失敗**（5b 預測題）：app 回的錯誤（409、429…）有 `Access-Control-Allow-Origin`，頁面拿到 `Response`、problem detail 和 `X-Request-ID`；nginx／Cloudflare 自己回的 502、504、52x 沒有 CORS header，跨 origin 時瀏覽器整個藏起來，`fetch` 直接 reject——和網路斷線一樣，頁面不知道狀態碼。Network 分頁看得到 502，頁面的程式看不到。
- **`network` 的意思是「結果不知道」**：reject 只說明瀏覽器沒收到回應；app 可能已經 commit、回程才斷。所以 `src/api` 不自動重送，建立頁面要請使用者到列表確認。2xx 的 body 讀不出來也算 `network`：201 之後連結確實存在，只是頁面不知道短碼。
- **429 重送是安全的，但不自動做**（5c）：429 在 `RateLimitFilter` 就回，請求什麼都沒做。問題只剩誰來等：login 最多要等 60 秒，自動等看起來像當掉，所以把 `retryAfterSeconds` 交給頁面倒數。
- **`requestId` 可能是 `null`**（5d 預測題）：跨 origin 時，沒列在 `Access-Control-Expose-Headers` 的 header 頁面讀不到，Network 分頁卻看得到。後端列了 `X-Request-ID` 和 `Retry-After`（`CorsIntegrationTest` 釘住）。
- **refresh 沒成功時照結果分**（5e）：`unavailable` → `network`（還在登入中，稍後再試）；`loggedOut`（包括「別的請求已經結束登入」）→ `loggedOut`，頁面不顯示錯誤，換頁交給 `subscribe`。
- **`try/catch` 只包住 `send`**（逐段審 1）：包住整個 `apiFetch` 的話，頁面 listener 在 refresh 通知時丟的例外會被當成「連不上伺服器」，真正的 bug 被藏起來。

**實際應用**

```ts
// 📍 Where: frontend/src/api/client.ts
// 🎯 Why: every failure reaches the page in one of three shapes, chosen by kind
// ⚠️ What to notice: reading data before checking ok is a compile error
export type ApiResult<T> = { ok: true; data: T } | { ok: false; error: ApiError }
export type ApiError = { kind: 'network' } | { kind: 'loggedOut' } | HttpError
// HttpError: kind 'http', status, type, title, detail, requestId, retryAfterSeconds, fieldErrors

const result = await apiFetch<{ shortCode: string }>('/api/urls', { method: 'POST', body })
if (!result.ok) {
  switch (result.error.kind) {
    case 'network':   /* 「連不上伺服器，請到列表確認剛才的連結有沒有建好」 */ break
    case 'loggedOut': /* 不顯示：App 已經換到登入頁 */ break
    case 'http':      /* 依 type 顯示；附上 requestId；429 依 retryAfterSeconds 倒數 */ break
  }
} else {
  result.data.shortCode
}
```

```
fetch rejects ─────────────────────────────► { kind: 'network' }
refresh 'unavailable' ─────────────────────► { kind: 'network' }
refresh 'loggedOut' / token already cleared ► { kind: 'loggedOut' }
non-2xx Response ──► problem detail ───────► { kind: 'http', type, requestId, ... }
2xx, body unreadable ──────────────────────► { kind: 'network' }
2xx ───────────────────────────────────────► { ok: true, data }
```

`login` 也改成回傳 `ApiResult<void>`，不再丟例外。

測試 13 個新的，共 41 綠；改壞 13 種（`unavailable` 照舊回 401、`loggedOut` 當成 `network`、`try/catch` 包住整個 `apiFetch`、429 自動重送、漏讀 `X-Request-ID`、`Retry-After` 不檢查格式、204 用 `json()` 讀……），每種至少 1 紅。Chrome 手動驗：打錯密碼 → `kind: 'http'`、`type: '/problems/invalid-credentials'`、`requestId` 有值；連打到 429 → `retryAfterSeconds: 21`。兩個 `requestId` 都在 nginx 的 log 找得到（app 不替登入失敗寫 log）。

**設計權衡**

| 決策 | 選的 | 否決的（代價） |
|---|---|---|
| 5a 失敗怎麼交給頁面 | 回傳結果物件（導師推薦的是丟例外） | 丟 `ApiError`（忘了 `catch` 編譯器抓不到）；每個功能自己讀 `Response`（解析寫好幾份） |
| 5b `error` 的形狀 | 用 `kind` 區分 `network`／`http` | 網路失敗時 `status: 0`（漏判顯示「錯誤 0」）；網路失敗照樣丟例外（兩套處理方式） |
| 5c 429 | 不自動重送，`retryAfterSeconds` 交給頁面 | 自動等（login 最多轉圈 60 秒）；秒數短才自動（多一條路徑） |
| 5e refresh 沒成功 | 照結果分成 `network`、`loggedOut` | 原樣回 401（暫時掛掉卻顯示未授權）；都當 `network`（登入結束時訊息錯） |

**常見誤解**
- ❌ nginx 回的 502，頁面拿得到狀態碼和 HTML。✅ 沒有 `Access-Control-Allow-Origin` 的跨 origin 回應會被整個藏起來，`fetch` 直接 reject。
- ❌ `fetch` reject 代表請求沒送到伺服器。✅ 只代表瀏覽器沒收到回應；`POST` 可能已經做完了。
- ❌ 選了結果物件，TypeScript 就會逼我處理每個失敗。✅ 它只擋「沒檢查 `ok` 就讀 `data`」；`login` 的 `data` 是空的，`await login(...)` 之後直接跳頁照樣編譯得過。所以頁面不自己跳頁，換頁交給 session 狀態。
- ❌ DevTools 看得到的 header，程式就讀得到。✅ 跨 origin 時要列在 `Access-Control-Expose-Headers`。

**一句話記憶法**
> 失敗有三種：`network`（不知道發生什麼）、`loggedOut`（交給 App）、`http`（看 `type`，附上 `requestId`）。

---

## 9. logout：伺服器說好才算登出

---

**核心概念**
登出要等伺服器回 204 才算數。refresh cookie 只有伺服器清得掉；204 之後才清掉本分頁的 token、通知其他分頁。

**運作原理**
- **登入存在兩個地方（決策 1）**：access token 在記憶體裡，JS 清得掉；refresh token 在 `HttpOnly` cookie 裡，JS 讀不到也刪不掉。只有伺服器回的 `Set-Cookie`（`Max-Age=0`）能清掉它，撤銷登入也只有伺服器做得到。只清本機的話，畫面看起來登出了，下次載入 `restoreSession` 就用 cookie 登入回來；在公用電腦上，下一個人打開網站就是你的帳號。所以 logout 失敗（`network`、429、5xx、等鎖逾時）時維持登入，把 `error` 交給頁面。
- **伺服器掛掉時**：使用者仍是登入狀態，頁面要說清楚：「網站暫時有問題，不是你的操作錯誤；你目前仍是登入狀態，請稍後再登出一次。」這是學習者加上的要求，由 P5-05 的頁面實作。
- **和 refresh 撞上（決策 2）**：logout 用 Step 7 的同一把鎖。
  - 已經在跑的 refresh 先做完，套用新 token；logout 等到 204 才清 token，所以最後的狀態一定是清掉的。
  - logout 進行中才開始的 refresh（任何分頁）排在後面。拿到鎖時 cookie 已經清掉，所以得到 `invalid-refresh-token`，結果是 `loggedOut`。
  - 不用鎖的話：refresh 的回應比 204 晚到，就會套用新 token，畫面回到已登入。那個 access token 撤銷不了，還能用 15 分鐘。
- **其他分頁（決策 3）**：cookie 整個瀏覽器共用，access token 卻各在各分頁的記憶體裡。
  - logout 成功後，在 BroadcastChannel `url-shortener:session` 送出 `'loggedOut'`。其他分頁收到就清掉自己的 token、改狀態，不打伺服器。
  - 頻道上只有這一種訊息，收到幾次、多晚收到，結果都一樣。所以不會有 4a 否決「共享 token」時的新舊問題。
  - 被凍結的背景分頁可能收不到，就退回原本的路：token 過期 → refresh 失敗 → `loggedOut`。
- **先廣播，再通知本分頁（逐段審 2）**：`setSessionState` 依序呼叫訂閱者，訂閱者拋出的例外會一路穿出 `logout()`。順序反過來的話，一個出錯的訂閱者就讓其他分頁留在登入狀態。

**實際應用**

```ts
// 📍 Where: frontend/src/api/client.ts
// 🎯 Why: the HttpOnly cookie is gone only when the server says so
// ⚠️ What to notice: the same lock as refresh; nothing is cleared before the 204
export async function logout(): Promise<ApiResult<void>> {
  let response: Response | ApiError
  try {
    response = await navigator.locks.request(REFRESH_LOCK, { signal: AbortSignal.timeout(REFRESH_LOCK_WAIT_MS) },
      () => trySend('/api/auth/logout', { method: 'POST', headers: CSRF_HEADER }, null))
  } catch {
    return NETWORK_FAILURE                   // lock wait ran out, or no navigator.locks: nothing sent
  }
  if (!(response instanceof Response)) return { ok: false, error: response }
  const result = await toResult<void>(response)
  if (!result.ok) return result              // still logged in
  accessToken = null
  sessionChannel.postMessage('loggedOut')    // other tabs first
  setSessionState('loggedOut')               // then this tab's subscribers
  return result
}
```

```
Tab A  logout ─► get lock ─► POST /logout ─► 204: cookie cleared, login revoked
                               accessToken = null
                               postMessage('loggedOut') ──► Tab B: token = null,
                               setSessionState('loggedOut')        loggedOut
       release lock
Tab C  refresh, waiting ─► gets lock ─► POST /refresh (no cookie) ─► 401
                                        invalid-refresh-token ─► loggedOut
```

| logout 的結果 | 本分頁 | 其他分頁 | 呼叫者拿到 |
|---|---|---|---|
| 204 | 清 token、`loggedOut` | 收到廣播，清 token、`loggedOut` | `{ ok: true }` |
| `fetch` reject、等鎖超過 15 秒、沒有 `navigator.locks` | 維持登入 | 不變 | `{ kind: 'network' }` |
| 429、5xx 等 | 維持登入 | 不變 | `{ kind: 'http', … }` |

**實作時拿掉的一行**：決策 2 的選項原本寫「先等本分頁進行中的 refresh 套用完，再拿鎖」。導師用 Node 實測：鎖交給下一個人時，下一個人的 callback 會比前一個 refresh「套用結果」的程式碼先開始。照這個結果看，那一行好像需要。但 logout 要等網路回應才清狀態，而 refresh 的套用只隔幾個 microtask，一定先完成。那一行沒有任何測試能讓它變紅，是死碼，所以拿掉了；測試「waits for a refresh already running」釘住了這個行為。

測試新增 8 個，共 49 個全綠。在 scratchpad 改壞 9 種，每種至少讓 1 個測試變紅：不用鎖、失敗也登出本機、不廣播、先 `setSessionState` 再廣播、還沒確認結果就廣播、漏 CSRF header、帶 access token、其他分頁收到卻沒清 token、等鎖沒有 `catch`。第二個分頁用 `openTab()`（另一份 module）模擬，Node 26 內建真的 BroadcastChannel。

Chrome 手動驗（兩個分頁，Console import `client.ts`）：
- 設成 Offline 時 logout → `{ kind: 'network' }`，狀態仍是 `loggedIn`。
- 恢復網路後 logout → 另一個分頁自己印出 `loggedOut`，它的 `restoreSession()` 也得 `'loggedOut'`。

**設計權衡**

| 決策 | 選的 | 否決的（代價） |
|---|---|---|
| 1 失敗時 | 維持登入，頁面說明是網站的問題 | 本機一律登出（使用者**以為**登出了，cookie 還在）；一律登出並警告（登入頁上「再登出一次」按不到） |
| 2 和 refresh 撞上 | 用同一把鎖 | 不處理（少見，但登出無效又不報錯）；登出計數（看不到 logout 請求送出後才開始的 refresh） |
| 3 其他分頁 | BroadcastChannel 通知 | 不通知（公用電腦上別的分頁最多 15 分鐘還能操作上一個人的帳號） |

業界：OWASP〈Session Management Cheat Sheet〉要求登出時伺服器端的 session 失效。supabase-js 把 refresh 和登出放在同一把 `navigator.locks` 裡，也用 BroadcastChannel 傳登出事件。token 放在 `localStorage` 的 SPA 常在本機一律登出，因為 JS 刪得掉那個 token；我們的 refresh token 在 `HttpOnly` cookie，JS 刪不掉。

**常見誤解**
- ❌ 登出就是把前端的 token 清掉。✅ refresh cookie 是 `HttpOnly`，JS 清不掉；只清本機的話，下次載入就登入回來了。
- ❌ 伺服器掛掉時，先在本機登出比較安全。✅ 使用者會以為登出了，其實 cookie 還在。維持登入並說明，使用者才知道要再登出一次。
- ❌ 收到廣播的分頁也要送一次 logout。✅ cookie 是共用的，已經清掉了；收到廣播的分頁只要清自己記憶體裡的 token。
- ❌ 登出後，access token 就立刻失效。✅ JWT 撤銷不了，最多還能用 15 分鐘（B-01）。前端清掉它，是為了讓畫面不再拿它來用。

**一句話記憶法**
> 伺服器回 204 才算登出：清掉本分頁的 token，先廣播給其他分頁，最後才通知畫面。

---

## 10. 主題關聯圖

```mermaid
flowchart TD
  P501["P5-01 CORS: allow-list, exposed headers"] --> client
  P502["P5-02 refresh cookie, X-CSRF-Protection"] --> client
  P503["P5-03 skeleton: src/api never imports react"] --> client
  B01["B-01 reuse detection: a used cookie revokes the login"] --> lock
  subgraph client["P5-04 src/api/client.ts"]
    load["page load: restoreSession"] --> once["refreshOnce: one refresh per tab"]
    apiCall["apiFetch: 401 with a token"] --> once
    once --> lock["refresh under the lock: one per origin"]
    logout["logout: 204 first"] -. same lock .- lock
    logout --> channel["BroadcastChannel: other tabs"]
    apiCall --> result["ApiResult: ok, network, loggedOut, http"]
    login["login"] --> state["subscribe / getSessionState"]
    lock --> state
    logout --> state
    channel --> state
  end
  state --> P505["P5-05 pages: useSyncExternalStore, branch on kind"]
  result --> P505
```

- **往前**：P5-01 的 CORS 決定頁面讀得到哪些回應和 header（§8）；P5-02 的 cookie 與 CSRF header 決定每個請求要帶什麼（§2）；P5-03 的 lint 規則讓 token 只能住在 module 裡（§1）。後端 B-01 的重複使用偵測，是 single-flight 和鎖存在的原因（§6、§7）。
- **往後**：P5-05 的頁面只碰 `apiFetch`、`login`、`logout`、`subscribe`／`getSessionState`。

---

## 11. 建議的下一步

1. **實作（下一個 P-task）：** P5-05 頁面（login、我的連結、建立、統計、停用）。從這個任務帶過去三件事：
   - App 依 session 狀態換頁，頁面不自己跳頁（`await login()` 之後直接跳頁，TypeScript 擋不住）。
   - 每個呼叫依 `kind` 分流：`http` 依 `type` 顯示並附上 `requestId`，429 依 `retryAfterSeconds` 倒數，`network` 在建立頁提醒「到列表確認」。
   - logout 失敗時，訊息要寫明這是網站的問題，而且使用者仍是登入狀態。
2. **閱讀：** OWASP〈Session Management Cheat Sheet〉的 Session Expiration 與 Logout 段落；MDN〈Web Locks API〉與〈BroadcastChannel〉。
3. **思考：** 分頁 A 登出時，分頁 B 的表單打到一半、還沒送出。B 收到廣播就換到登入頁，打到一半的內容跟著消失。要不要幫使用者保留？保留在哪裡、保留多久，才不會在公用電腦上留給下一個人？

---

## 附錄：查證紀錄

- **版本：** React 19.3.1、Vite 8.4.3、TypeScript 7.0.2、Vitest 5.1.2、oxlint 1.98.0、pnpm 12.28.0、Node 26（本機 26.15.0）。
- **導師查證：**
  - headless Chromium 實測 `__Host-` Strict cookie：只有 `localhost` → `localhost` 而且 `credentials: 'include'` 時，cookie 才會存下來（§3 的表）。
  - Vitest 不檢查型別：測試檔裡寫 `const n: number = 'x'` 照樣綠。同一個檔的 module 狀態跨測試共用，實測出順序相依（§5）。
  - 重試無限迴圈只在 Promise 之間打轉，連 `testTimeout` 都停不下來（§6）。
  - 拿掉鎖、也拿掉假伺服器的 `await settle()`，兩個分頁的測試照樣綠；Vite 8.4 預設的 build 目標是讀 `node_modules/vite` 確認的（§7）。
  - `tsc` 實測：`await login()` 之後直接跳頁可以編譯，讀 `r.data` 才報 `TS2339`（§8）。
  - Node 實測鎖的交接：持鎖者的 callback 結束後，下一個等待者的 callback 比持鎖者的 `.then` 先開始（§9）。
  - 一般的 `node` 程序開著 BroadcastChannel 就不會結束（實測被逾時砍掉），Vitest 則正常結束。
  - 每批都在 scratchpad 副本故意改壞，確認測試會紅：Step 5 4 種、Step 6 9 種、Step 7 7 種、Step 8 13 種、Step 9 9 種。
  - Step 6、7、8 的手動驗證，都讀本機 nginx log 核對請求次數和 `rid=`。
- **學習者實測（Chrome、Console `await import('/src/api/client.ts')`）：**
  - login → F5 → `restoreSession()` 得 `'loggedIn'`；刪掉 cookie 再跑一次，得 `'loggedOut'`。
  - 等 token 過期（18 分鐘）後，`Promise.all` 兩個 `apiFetch` → `[200, 200]`，只 refresh 一次。
  - 兩個視窗在同一個整分鐘 `restoreSession()` → 兩邊都 `loggedIn`，沒有重複使用的 WARN。
  - 錯密碼 → `http`／`invalid-credentials`，`requestId` 有值；連打到 429 → `retryAfterSeconds: 21`。
  - Offline 時 logout → `network`，仍是登入狀態；恢復網路後 logout → 另一個分頁跟著 `loggedOut`。

---

*此筆記由 Backend Tutor（Socratic Teaching Session）生成。*
