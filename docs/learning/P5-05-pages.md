# 📚 學習筆記：前端頁面（P5-05）——進行中

> **學習日期：** 2026-12-18 起
> **涵蓋主題：** P5-05 範圍、前端路由、守門元件與登入後去哪、頁面的驗證方式（之後的 Step 會往下補）
> **學習者程度：** Intermediate（TypeScript 自評 B；`frontend/` 由導師寫、學習者逐段審，設計決策學習者拍板）

---

## 名詞表

本篇第一次出現的專有名詞。舊筆記定義過的詞寫「見 [筆記檔名]」。

| 名詞 | 全名／中文 | 白話定義 | 出現在 |
|------|-----------|---------|--------|
| release toggle | 功能開關 | 程式碼先上線、功能用設定關著，之後改設定就打開（B-19 的匿名建立就是這樣） | §1 |
| 前端路由 | client-side routing | 在瀏覽器裡換頁，不向伺服器要新的 HTML，module 變數（access token）都還在。見 `P5-04-api-client-auth-flow.md` | §2 |
| fallback | SPA fallback | 伺服器遇到不存在的路徑（`/links/abc/stats`）時回 `index.html`，讓前端路由接手 | §2 |
| 守門元件 | route guard | 包在頁面外面的元件，看登入狀態決定顯示頁面或轉到別頁 | §3 |
| `useSyncExternalStore` | — | React 內建函式：讀 React 以外的狀態，狀態一變就重畫 | §3 |
| `replace` | — | 用新網址取代瀏覽紀錄裡目前這一筆，而不是在後面加一筆 | §3 |
| `history.state` | — | 瀏覽器存在每一筆瀏覽紀錄上的資料，F5 還在，不出現在網址上 | §3 |
| open redirect | 開放重導向 | 網站照網址參數把使用者送到任意網址；攻擊者寄 `?next=https://evil.com`，登入後被送去釣魚網站 | §3 |
| 元件測試 | component test | 在 Node 裡把 React 元件畫出來，像使用者那樣找文字、點按鈕，再檢查畫面 | §4 |
| jsdom | — | 用 JavaScript 寫的假瀏覽器，跑在 Node 裡，有網頁結構沒有畫面 | §4 |
| React Testing Library | — | React 官方文件推薦的元件測試工具，用「使用者看得到的東西」（標題、按鈕文字）找元素 | §4 |
| E2E | end-to-end test，端對端測試 | 用真的瀏覽器操作整個系統（前端＋nginx＋後端） | §4 |

---

## 1. 範圍：匿名建立與註冊頁

**核心概念**
正式站關著的功能，前端要不要先做——看那個功能的價值是不是要靠頁面才拿得到。

**運作原理**
- 匿名建立（B-19）的目標是「面試官不用登入就能試」：後端已經做好、用 release toggle 關著，P5-07 才打開；但 P5-07 只列了後端、CI、文件——沒有表單，打開的是只有 `curl` 能用的 API。
- 註冊在正式站寫死關閉（B-17，「暫時」不開放），重新開放前要先做 B-25。

**決策**

| 題目 | 選擇 | 接受的代價 |
|---|---|---|
| 0a 匿名表單 | 1：P5-05 一起做，不加前端開關 | P5-07 打開前，正式站沒登入送出 → 401 → 顯示「目前要登入才能建立」 |
| 0b 註冊頁 | 2：做（導師推薦 1 不做） | 正式站送出永遠 403 → 顯示「暫時不開放註冊」 |

**常見誤解**
- ❌ 誤解：後端開關打開，功能就上線了。
- ✅ 正解：使用者碰得到的是頁面。開關只決定 API 會不會拒絕。

---

## 2. 前端路由：React Router 8

**核心概念**
依網址決定畫哪個元件，換頁時只改網址列、不重新載入。

**運作原理**
- 每次網址改變（點 `Link`、呼叫 `navigate()`、按上一頁），`Routes` 重新比對路徑，畫出對應的 `element`。
- 一般的 `<a href="/links">` 會整頁重載 → 記憶體裡的 access token 消失 → 重跑 `restoreSession()` 多一次 refresh（預測題答對）。能回到 `/links` 是因為有 fallback，沒有 fallback 就是 404。

**決策**：React Router 8.5.4 宣告式模式（理由：P5-03 自己訂的判準——業界案例最多、AI 參考多）。8.5.5 在 7 天冷卻期內不用。否決 TanStack Router（概念多）、自己寫（Ctrl＋點擊、路徑參數都要自己審）、不用網址（F5 回首頁、書籤不能用）。

**怎麼自己找到它**：reactrouter.com 左上角選 Declarative；同一份文件在 `frontend/node_modules/react-router/docs/start/declarative/`；IntelliJ Ctrl+Q 看說明、Ctrl+B 跳型別檔。

---

## 3. 守門元件：誰換頁、登入後去哪

**核心概念**
頁面不自己換頁，守門元件照登入狀態換。

**運作原理**
- 有些狀態改變不是頁面觸發的：別的分頁登出（BroadcastChannel）、refresh 得到 `loggedOut`。只有守門元件看得到 → 它一定要有 → 登入成功也交給它，所有換頁只有一條規則。
- 登入頁只做一件事：`!result.ok` 時顯示錯誤。漏寫最多是沒訊息，不會誤闖（P5-04 記下的地雷的對策）。
- 狀態用 `useSyncExternalStore(subscribe, getSessionState)` 讀；改成 `useState(getSessionState)` 只讀一次 → 別的分頁登出時畫面停在原頁（預測題答對，實測 3 個測試紅）。

**實際應用**

```
App reads the state: useSyncExternalStore(subscribe, getSessionState)
 ├─ 'loading'      → Loading screen (no route yet)
 ├─ 'unavailable'  → "Can't reach the server" + [Try again]
 └─ 'loggedIn' / 'loggedOut' → Routes
      /                    Create   (anonymous or full form)
      /login, /register    RequireLoggedOut → else back to `from`, or /links
      /links               RequireLoggedIn  → else /login, remembering `from`
      /links/:code/stats   RequireLoggedIn
      *                    Not found
```

```tsx
// 📍 Where: frontend/src/features/auth/guards.tsx
// 🎯 Why: send a logged-out visitor to log in, and remember where they were going
// ⚠️ What to notice: `from` lives in history.state (not the URL), and `replace`
export function RequireLoggedIn({ children }: { children: ReactNode }) {
  const state = useSessionState()
  const location = useLocation()
  if (state !== 'loggedIn') {
    const fromState: FromState = { from: location }
    return <Navigate to="/login" replace state={fromState} />
  }
  return children
}
```

**登入後去哪（決策 2a 選 2）**：記在 `history.state` 的 `from`，登入後轉回去，沒有就 `/links`。

| 選項 | 代價 |
|---|---|
| 1 一律 `/links` | 書籤進來要再找一次 |
| **2 `history.state`（選這個）** | 新分頁或複製網址時記錄不見 → `/links` |
| 3 `?next=` | open redirect：要驗證只能是 `/` 開頭、不是 `//`，漏了不報錯 |

**三個細節（逐段審都答對）**
- 拿掉 `replace`：上一頁回到 `/login` 那一筆 → 守門元件看到已登入又送回來 → 像是按了沒反應（實測：上一頁後還停在統計頁；有 `replace` 時回首頁）。由測試 `leave the login page out of the history…` 釘住。
- 拿掉 `'loading'` 分支：已登入的人按 F5 → 登入頁閃一下 → 靠 `from` 回到原頁。
- `restoreSession()` 放在 `main.tsx`、不放元件裡：每次載入頁面只跑一次，不管哪個元件掛載幾次。

**常見誤解**
- ❌ 誤解：「登入頁自己 `navigate`」和「守門元件換頁」都可以，挑一個就好（學習者第一個回答）。
- ✅ 正解：寫對的話兩個都能跑，但守門元件因為要處理別的分頁登出，一定得有；再讓登入頁自己換頁，就變成兩個地方在決定要去哪——還會蓋掉 `from`。

**一句話記憶法**
> 頁面只管顯示，換頁看狀態；狀態變了，守門元件自己會動。

---

## 4. 頁面怎麼驗證：元件測試＋手動

**核心概念**
頁面的決定（誰換頁、錯誤怎麼分）出錯時不報錯、只顯示錯的畫面——用元件測試釘住，真的 cookie／CORS 到 Chrome 手動看。

**運作原理**
- Vitest＋React Testing Library＋jsdom；頁面測試檔第一行 `// @vitest-environment jsdom`，`src/api` 的測試照舊跑 Node。
- `src/api/client` 用假的代替：`vi.hoisted` 建一個假的登入狀態（`set` 時通知訂閱者），`vi.mock` 換掉 module；`changeStateTo` 用 `act` 包住，模擬登入、別的分頁登出。
- `MemoryRouter`（把瀏覽紀錄放記憶體的 router）讓測試指定起始網址和前幾筆紀錄。

**設計權衡**

| 優點 | 缺點 |
|------|------|
| 回歸測試：每種改壞的寫法至少 1 紅（scratchpad 改壞 8 種） | 4 個開發依賴；每頁一份測試要審 |
| 快：11 個測試不到 1 秒 | jsdom 看不到排版，cookie／CORS 仍要手動 |

否決：只手動（沒有回歸測試）、Playwright E2E（CI 要瀏覽器＋整個 stack＋前端伺服器）。

---

## 附錄：查證紀錄

- **版本：** react-router 8.5.4、@testing-library/react 16.3.3、@testing-library/dom 10.4.2、@testing-library/user-event 14.6.15、jsdom 31.1.0、Vitest 5.1.2、React 19.3.1。
- **導師查證：**
  - `npm pack react-router@8.5.4`：`BrowserRouter`、`Routes`、`Route`、`Link`、`Navigate`、`useSearchParams` 都在型別檔；`NavigateProps.state` 存進 `history.state`；v8 要求 `react >= 19.2.7`、Node 22.22+。
  - `package.json` 改成 `^8.5.4` 後 `pnpm install` 保留鎖檔的 8.5.4，`--frozen-lockfile` 照過。
  - scratchpad 改壞 8 種，各至少 1 紅：拿掉 `'loading'` 分支、拿掉 `'unavailable'` 分支、重試不呼叫 `restoreSession`、登入後忽略 `from`、守門元件不記 `from`、`useState` 只讀一次（3 紅）、兩個守門元件各自拿掉 `replace`。
- **學習者實測（Chrome，2026-12-18）：** 書籤網址 → `/login` → Console `login` → 回到 Stats for abc → 上一頁回首頁 → 擋掉 refresh → Can't reach the server → Try again 恢復 → 第二個分頁 `logout` → 第一個分頁換成 Log in。學習者回「都如預期」；導師讀 nginx log 對到：refresh 401 → login 200 → 數次 refresh 200 → 第二個分頁 login 200 → logout 204。

---

*此筆記由 Backend Tutor（Socratic Teaching Session）生成。*
