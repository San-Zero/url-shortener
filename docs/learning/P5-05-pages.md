# 📚 學習筆記：前端頁面（P5-05）

> **學習日期：** 2026-12-18 ～ 2026-12-19
> **涵蓋主題：** P5-05 範圍、前端路由、守門元件與登入後去哪、頁面的驗證方式、登入／註冊／登出、輸出跳脫、我的連結、建立頁、統計頁、停用、單一動作失敗的 toast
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
| toast | — | 畫面角落跳出、幾秒後自動消失的小提示框（學習者要求之後改成這種顯示方式） | §5 |
| NFKC | Unicode 相容正規化 | 把外觀相同、編碼不同的字統一成一種，例如連字 `ﬁ` 變成 `f`＋`i`。見 `P3.6-06` 的筆記 | §5 |
| `role="alert"` | — | 標記「出現時要立刻念出來」的元素，螢幕閱讀器會主動播報 | §5 |
| XSS | Cross-Site Scripting，跨站腳本攻擊 | 攻擊者的 JavaScript 在你的頁面上執行。見 `P5-frontend-prerequisites.md` | §6 |
| 跳脫 | escape | 把 `<`、`>` 換成 `&lt;`、`&gt;`，讓瀏覽器當文字顯示、不當標籤 | §6 |
| 文字節點 | text node | DOM 裡只裝文字的節點；寫進去的字串不會被解析成 HTML | §6 |
| 允許清單 | allow-list | 只放行列出來的值，其他一律拒絕（相反是禁止清單 block-list） | §6 |
| 查詢字串 | query string | 網址 `?` 後面的部分，例如 `?page=2&direction=asc` | §7 |
| `useSearchParams` | — | React Router 的函式，讀寫目前網址的查詢字串 | §7 |
| `Intl.DateTimeFormat` | — | 瀏覽器內建的日期格式化工具，能換成任何時區與語言的寫法 | §7 |
| `datetime-local` | — | 瀏覽器的日期＋時間輸入框，值像 `2026-12-26T15:30`，不帶時區 | §8 |
| UTC | Coordinated Universal Time，世界標準時間 | 各地時間的基準；台灣比它快 8 小時（`GMT+8`） | §8 |
| 冪等金鑰 | idempotency key | 同一個操作帶同一把 key，送幾次都只執行一次、回同一個結果（Stripe 的 `Idempotency-Key`，B-29） | §8 |
| `navigator.clipboard` | Clipboard API | 瀏覽器的剪貼簿功能；只在 https 和 localhost 存在，寫入也可能被拒絕 | §8 |
| bucket | 分組 | 統計裡「一天一格」的點擊數；後端固定給 7 格，沒有點擊補 0 | §9 |
| `aria-hidden` | — | `aria-hidden="true"` 讓螢幕閱讀器跳過這個元素（例：重複數字的長條） | §9 |
| CSS 長條 | — | 一般的 `div`／`span` 加背景色、寬度用百分比畫成的長條，不用圖表套件 | §9 |
| `vi.stubEnv` | — | Vitest 的函式，測試中暫時改環境變數（例：`TZ`），`vi.unstubAllEnvs()` 還原 | §9 |
| 冪等 | idempotent | 同一個請求送一次和送很多次，結果一樣（DELETE 是，POST 不是） | §10 |
| 函式形式的 setState | functional update | `setX((current) => …)`：React 傳入最新的 state，避免用到 `await` 之前拿到的舊值 | §10 |
| toast | — | 浮在畫面角落的小通知；這個專案只用在單一動作的失敗，不會自己消失 | §11 |
| `role="alert"` | ARIA alert | 元素一出現，螢幕閱讀器就念出來，焦點不移動 | §11 |
| WCAG | Web Content Accessibility Guidelines，網頁內容無障礙指引 | W3C 的無障礙標準；2.2.1 談「有時間限制的內容」 | §11 |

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

## 5. 登入、註冊、登出：錯誤怎麼顯示

**核心概念**
頁面只顯示結果，換頁照舊交給守門元件；錯誤依 `type` 用頁面自己的句子，前端的檢查只能和後端一樣或更寬鬆。

**運作原理**
- 註冊（201）不會登入：後端只回 `{id, email}`，沒有 cookie 和 token → 頁面接著呼叫 `login()`，成功後守門元件換頁。
- 結果未知（`network`）時不重送：register 可能已經建好帳號，所以先叫使用者試著登入；login 失敗但帳號已建好時，整個表單換掉，因為重送只會得到 409。
- 錯誤文字：認得的 `type` 用頁面的句子；`validation-error` 的欄位錯誤顯示後端的 `detail`，因為後端只給 `{field, detail}`、沒有錯誤代碼；其他錯誤顯示通用句＋`requestId`。
- 429：依 `Retry-After` 倒數、按鈕停用；剩幾秒用「截止時刻減現在」重算，因為背景分頁的計時器會延後執行。
- 登出失敗的訊息只在仍是 `loggedIn` 時顯示：如果別的分頁已經登出，「你仍是登入狀態」就不成立了。

**實際應用**
```ts
// 📍 Where: frontend/src/features/auth/validation.ts
// 🎯 Why: 送出前先檢查，但絕不比後端嚴格
// ⚠️ What to notice: 先 NFKC 再數字元，和後端 RegisterRequest 的順序一樣
const normalized = value.normalize('NFKC')
if ([...normalized].length < 8) return 'Use at least 8 characters.'
if (new TextEncoder().encode(normalized).length > 72) return 'This password is too long…'
```

```
前端比後端寬鬆：輸入 ──► 前端放行 ──► 後端 400 ──► 欄位旁顯示訊息（有 log）
前端比後端嚴格：輸入 ──► 前端擋下 ──╳ 請求沒送出：沒有 log、沒人發現
```

**決策**

| 題 | 選擇 | 接受什麼 | 否決 |
|---|---|---|---|
| 4a 註冊之後 | 自動登入 | 多一個請求、多一種「帳號已建立」的畫面 | 轉去登入頁、後端註冊時發 token |
| 4b 錯誤文字 | 依 `type` 用頁面的句子，欄位錯誤用後端的 `detail` | 欄位用詞由後端決定 | 全部自己寫（欄位訊息只能籠統）、全部用後端的（`detail` 不是契約） |
| 4c 前端檢查 | 複製後端規則，只能一樣或更寬鬆 | 兩份規則要一起改，靠測試釘住 | 只檢查有沒有填、瀏覽器內建 `type="email"`／`minLength`（實測比後端嚴格） |

**設計權衡**

| 優點 | 缺點 |
|------|------|
| 錯誤在送出前就看得到；畫面文字不跟後端措辭變 | 前端多一份規則，後端改規則要記得改前端 |
| 註冊完直接進入，`from` 照常有效 | 「帳號已建立但登入失敗」要多一個畫面 |

**常見誤解**
- ❌ 誤解：前端檢查越嚴格越安全。
- ✅ 正解：安全由後端負責；前端更嚴格只會把後端接受的使用者擋在門外，而且不會留下任何 log。

**一句話記憶法**
> 前端的檢查是提示，不是門鎖：只能比後端寬鬆，不能比後端嚴格。

---

## 6. 輸出跳脫：API 的資料只當文字

**核心概念**
API 回來的字串只能當文字顯示；放進 `href` 前先用允許清單檢查協定；能寫錯的地方用 lint 規則擋。

**運作原理**
- `{值}` 放在標籤之間：React 建立文字節點，`<img onerror=…>` 只是幾個字元（實測輸出 `&lt;img …&gt;`）。
- `dangerouslySetInnerHTML` 是 React 唯一把字串當 HTML 解析的入口：API 資料進去就是 XSS。
- 屬性裡的危險在協定：React 19 擋 `javascript:`，但 `data:` 照樣放上 `href`；後端 `@SafeUrl` 管不到它出現之前的資料。
- lint 擋寫死的寫法，執行期的協定檢查擋資料：`jsx-no-script-url` 看不到 `href={originalUrl}`。

**實際應用**
```tsx
// 📍 Where: frontend/src/features/shared/ExternalLink.tsx
// 🎯 Why: originalUrl 是任何人都能建立的資料
// ⚠️ What to notice: 允許清單（只收 http/https），不是禁止清單
function isWebUrl(url: string): boolean {
  try {
    const { protocol } = new URL(url)
    return protocol === 'http:' || protocol === 'https:'
  } catch {
    return false
  }
}
```

```
{originalUrl}                            → 文字節點 → 顯示字串（安全）
dangerouslySetInnerHTML={{__html: ...}}  → HTML 解析 → 建立 <img>、執行 onerror（XSS）
<a href={originalUrl}>                   → 看協定：javascript: React 擋；data: 不擋 → 前端自己檢查
```

**決策**

| 題 | 選擇 | 接受什麼 | 否決 |
|---|---|---|---|
| 5b 連結 | 可點，前端檢查協定（http/https） | 多幾行程式碼和測試 | 相信後端、只顯示文字 |
| 5c 防止寫錯 | oxlint 三條規則開成 error | 真要顯示 HTML 時要用註解關規則（審查看得到） | 只開 `no-danger`、靠約定 |

**設計權衡**

| 優點 | 缺點 |
|------|------|
| 三層：React 預設跳脫＋執行期協定檢查＋lint | lint 只看得到寫死的值，資料仍靠測試 |
| 寫錯時 CI 會紅 | 真的需要 HTML 時要另外清理（DOMPurify） |

**常見誤解**
- ❌ 誤解：React 畫出使用者輸入的 HTML 就會執行。
- ✅ 正解：`{}` 永遠是文字；危險的是 `dangerouslySetInnerHTML` 和屬性裡的網址協定。

**一句話記憶法**
> 字放在標籤之間是安全的；放進 `href` 要先看協定，放進 `__html` 就是把鑰匙交出去。

---

## 7. 我的連結：狀態放網址、時間標時區、短網址自己組

**核心概念**
列表的頁碼與排序放在網址上，所以上一頁、F5、書籤都保留；但網址是使用者輸入，送給 API 前要先換掉不合法的值。

**運作原理**
- `useState` 跟著元件：離開 `/links` 元件被拆掉，回來從預設值開始 → 狀態要放在比元件活得久的地方（網址）。
- 網址從 1 數、API 從 0 數；`abc`、`-1`、10 位數以上都換回第 1 頁（照送會被後端回 400，頁面只能顯示「出了點問題」）。
- 換頁時舊請求可能比新請求晚回來：`current` 旗標不讓舊回應寫進 state，`key` 比對不讓畫面顯示別的網址的資料。
- 時間用使用者的時區，並標出 `GMT+8`：統計頁的分組是 UTC，兩邊都標時區才對得起來。
- 短網址 = API 的網址 + code（轉址和 API 同一個網址）；之後由後端回傳完整網址（B-28）。

**實際應用**
```ts
// 📍 Where: frontend/src/features/links/listParams.ts
// 🎯 Why: 網址誰都能改，不合法的值不送給 API
// ⚠️ What to notice: 9 位數以內才保證小於後端 int 的上限
const PAGE_PATTERN = /^[1-9]\d{0,8}$/
page: page !== null && PAGE_PATTERN.test(page) ? Number(page) - 1 : 0
```

```
/links?page=3 ──點 Stats──► /links/abc/stats ──上一頁──► /links?page=3（網址還在 → 第 3 頁）
useState 版本 ─────────────────────────────────────────► /links（元件重建 → 第 1 頁）
```

**決策**

| 題 | 選擇 | 接受什麼 | 否決 |
|---|---|---|---|
| 6a 狀態放哪 | 網址查詢字串 | 要驗證網址參數、處理超過最後一頁 | `useState`、`history.state` |
| 6b 時區 | 使用者的時區＋標出時區 | 和統計頁的 UTC 分組對不上，靠標示 | 一律 UTC、滑鼠移上去顯示 UTC |
| 6c 短網址 | 沿用 `VITE_API_BASE_URL` | 假設轉址和 API 同網址 | 新變數（只把程式碼換成設定）、後端回傳（→ B-28） |

**設計權衡**

| 優點 | 缺點 |
|------|------|
| 上一頁、F5、書籤、分享都保留位置 | 網址參數要像使用者輸入一樣驗證 |
| 時間對使用者直覺，又看得出時區 | 兩頁用不同時區，要靠標示說明 |

**常見誤解**
- ❌ 誤解：React 會記住離開前的 `useState`。
- ✅ 正解：元件被拆掉，state 就沒了；要跨換頁保留，放在網址或 `history.state`。

**一句話記憶法**
> 網址記位置，但網址是使用者寫的：讀進來先驗證，再送出去。

---

## 8. 建立頁：期限用選項、結果不確定就說不確定

**核心概念**
建立表單只讓使用者選「多久」，不讓他選「哪一刻」；送出後沒收到回應時，頁面不假裝知道結果，而是告訴使用者去哪裡確認。

**運作原理**
- JavaScript 解析日期字串的規則：只有日期（`'2026-12-26'`）當 **UTC**；有時間沒時區（`'2026-12-26T00:00'`）當**本地時間**。只選日期的框直接 `new Date(值)`，在台灣會變成那天早上 8 點過期。固定選項是「現在＋長度」，完全不解析字串。
- 「1 year」送 364 天：後端用**伺服器的時鐘**檢查「最多一個日曆年」，瀏覽器時鐘快幾秒，剛好一年就是 400。日曆年至少 365 天，所以 364 天永遠在上限內。
- `network`＝請求可能已經建好連結、只是回應沒回來。有 alias 時重送可能得到 409——佔走 alias 的是自己上一次的請求。頁面記住「上一次沒回應的 alias」，同一個 alias 的 409 改說「可能是你剛才建立的」。
- 結果卡的到期時間用 201 回應的 `expiresAt`：匿名連結的期限由後端的 `ttl` 決定（可以比 24 小時短）。
- 頁面看到 401 就能說「目前不開放匿名建立」：登入的人 token 過期時，`apiFetch` 會先 refresh，失敗就變成 `loggedOut`，頁面不會收到 401。
- 限流排在「匿名建立有沒有開」之前：關著的時候，每次匿名嘗試也扣一次（5 次、每小時補 1 次）；第 6 次看到的是倒數，不是「請登入」。

**實際應用**
```ts
// 📍 Where: frontend/src/features/links/expiry.ts
// 🎯 Why: 期限是「現在＋長度」，不解析日期字串、沒有時區問題
// ⚠️ What to notice: 1 year 是 364 天，瀏覽器時鐘比伺服器快也不會超過後端的上限
{ value: '1y', label: '1 year', lengthMs: 364 * DAY_MS },
```

```
送出 alias=my-trip ──► 後端建立成功 ──► 回應在路上斷了 ──► 頁面：network
再送 alias=my-trip ──► 409 duplicate-alias（被自己上一次佔走）
頁面：「可能是你剛才建立的，先到 My links 看看」（上一次 network 的 alias 相同）
```

**決策**

| 題 | 選擇 | 接受什麼 | 否決 |
|---|---|---|---|
| 7a 期限輸入 | 固定選項（Never～1 year）；匿名表單沒有期限選單（學習者在 7c 提出） | 不能指定某一天；匿名不能建更短的連結 | `datetime-local`、只選日期、選項＋Custom |
| 7b `network` | 說明不確定＋指向 My links，表單保留 | 使用者要自己確認；匿名可能多建一個 | 自動查列表、自動重送；冪等金鑰 → B-29 |
| 7c 成功後 | 留在同一頁顯示結果卡＋Copy，表單清空 | 結果和表單在同一頁 | 跳到 My links、跳到統計頁 |

**設計權衡**

| 優點 | 缺點 |
|------|------|
| 沒有時區轉換、沒有拿瀏覽器時鐘比的檢查 | 「1 year」實際少一天（結果卡顯示真正的時間） |
| 不確定時不亂說，使用者知道怎麼確認 | 匿名的人沒有列表可查 |

**常見誤解**
- ❌ 誤解：`new Date('2026-12-26')` 和 `new Date('2026-12-26T00:00')` 是同一個時間點。
- ✅ 正解：前者是 UTC 午夜，後者是本地午夜；在台灣差 8 小時。
- ❌ 誤解：送出後的 409 一定代表 alias 被別人用了。
- ✅ 正解：上一次沒收到回應的話，可能是自己上一次的請求建好了。

**一句話記憶法**
> 讓使用者選「多久」不選「哪一刻」；沒收到回應就說不知道，再告訴他去哪看。

---

## 9. 統計頁：日期是 UTC 的標籤，要在頁面上說清楚

**核心概念**
後端用 UTC 決定一次點擊算哪一天；前端沒辦法把這些格子改成使用者的日期，只能把「這是 UTC 的日子、在你那裡從幾點開始」寫在頁面上。

**運作原理**
- 台灣 12/19 早上 7:30 = UTC 12/18 23:30 → 算進 12/18 那格。台灣每天早上 8 點前，7 格的最後一格是「昨天」（預測題答對 B）。
- 前端換不了：台灣的一天橫跨兩個 UTC 格子，而格子只剩「一天的總數」，看不出每次點擊幾點。同一份 `12/18: 2` 可能是台灣的「12/18 兩次」，也可能是「12/18、12/19 各一次」。要換只能在**加總之前**：後端回傳每次點擊（A），或後端用使用者的時區分組（B，`?tz=`）——兩個都行（插曲題答 A，正解 C）。
- 格子的日期（`"2026-12-13"`）是**標籤**，不是時間點。`new Date` 讀進來再用瀏覽器時區顯示，比 UTC 慢的地方（紐約）會變成 `Dec 12`（預測題答對 B）。顯示時要指定 `timeZone: 'UTC'`。我的連結頁的 `createdAt` 相反：它是時間點，要換成使用者的時區。
- 在台北跑測試，有沒有 `timeZone: 'UTC'` 都是 `Dec 13`（追問答對 B）→ 測試要用 `vi.stubEnv('TZ', 'America/New_York')` 換到 UTC 以西才抓得到。
- 換到另一個連結的統計頁時，React 沿用同一個 `StatsPage` 和它的 state。兩道防線：`current` 旗標擋「換頁後才到的舊回應」；`loaded?.key === key` 擋「換頁前已經到、還在 state 裡的舊結果」。

**實際應用**
```tsx
// 📍 Where: frontend/src/features/stats/formatUtcDate.ts
// 🎯 Why: 格子的日期是「UTC 的某一天」，顯示時不能換時區
// ⚠️ What to notice: 拿掉 timeZone: 'UTC'，台北看不出差別，紐約少一天
new Intl.DateTimeFormat(locale, { weekday: 'short', month: 'short', day: 'numeric', timeZone: 'UTC' })
  .format(new Date(`${date}T00:00:00Z`))
```

```
UTC     |------- Dec 18 -------|------- Dec 19 -------|
        00:00             16:00 00:00            16:00
Taiwan          |------- Dec 19 (GMT+8) -------|
                08:00 Dec 19                   08:00 Dec 20
```

**決策**

| 題 | 選擇 | 接受什麼 | 否決 |
|---|---|---|---|
| 8a 說明 UTC | 標題 `Last 7 days (UTC)`＋一句「最新的一天從你的幾點開始」 | 多一句話；日光節約時間的地區只對今天準 | 只標 `(UTC)`、每列寫範圍；`?tz=` → **B-30** |
| 8b 呈現 | 表格＋CSS 長條（寬度＝這格 ÷ 7 格最大值，`aria-hidden`） | 十幾行程式碼；以後想換圖表套件再換 | 只有表格、圖表套件、自己畫 SVG |
| 8c 錯誤 | 404、403 各一句，不給 Try again | 看得出連結存在（轉址本來就公開） | 合成一句、後端 403 改 404（GitHub 的做法，前提是存在與否是秘密） |

**設計權衡**

| 優點 | 缺點 |
|------|------|
| 不用改後端，說明句讓使用者自己對得上 | 日期仍不是使用者的日期，要看說明 |
| 長條不加依賴，數字仍是文字（測試、螢幕閱讀器讀得到） | 只有 7 個點，沒有座標軸 |

**常見誤解**
- ❌ 誤解：前端拿到 UTC 的每日總數，換算一下就能變成台灣的每日總數。
- ✅ 正解：總數已經丟掉了每次點擊的時刻；換時區只能在加總之前做。
- ❌ 誤解：日期字串用 `Intl.DateTimeFormat` 格式化就好，台北測過沒問題。
- ✅ 正解：日期標籤要固定 `timeZone: 'UTC'`；台北在 UTC 以東，測不出這個錯。

**一句話記憶法**
> 加總之後就換不了時區；換不了，就把時區寫在頁面上。

---

## 10. 停用：DELETE 冪等，所以「不確定」時可以放心重按

**核心概念**
停用不能復原，所以按下去前要多一步確認；但 DELETE 是冪等的，請求結果不確定時，再按一次是安全的。

**運作原理**
- **冪等**（idempotent）：同一個請求送一次和送很多次，結果一樣。HTTP 規格（RFC 9110 §9.2.2）規定 DELETE 冪等；後端對已停用的連結照樣回 204（預測題答對 A）。POST 不冪等，所以建立頁的 `network` 不能叫人重按（B-29）。
- 204 就是確定的答案（連結現在是停用的），所以只改這一列，不重抓列表。已停用的代碼記在 `LinksPage` 的 `Set` 裡，換頁再回來還在——停用不能復原，這份紀錄不會過時。
- `await` 之後用 `setConfirm((current) => …)`：函式開始時拿到的 `confirm` 是舊的，等待期間使用者可能去別列按了 Deactivate；函式形式讓 React 傳入最新的 state（審查題答對 B）。
- 失敗訊息看殘留狀態：`network` → 「不確定，可以再按」；`loggedOut` → 關掉確認、交給守門元件；其他 → 通用訊息＋`requestId`。

**實際應用**
```tsx
// 📍 Where: frontend/src/features/links/LinksPage.tsx（LinkList 的 deactivate）
// 🎯 Why: 回應到的時候，確認可能已經移到別列
// ⚠️ What to notice: 成功就標成停用，不管確認在哪一列；只有確認還在這一列時才關掉它
const result = await deactivateUrl(code)
if (result.ok) onDeactivated(code)
setConfirm((current) => (current?.code !== code ? current : /* 關掉或顯示錯誤 */ null))
```

**決策**

| 題 | 選擇 | 接受什麼 | 否決 |
|---|---|---|---|
| 9a 按鈕位置 | 只在我的連結頁每一列 | 要先在列表找到連結 | 統計頁（統計回應沒有 `active`）、兩邊都放 |
| 9b 確認 | 同一列兩段式（Confirm／Cancel，焦點在 Cancel） | 多一個「確認中」狀態，一次一列 | `window.confirm`（jsdom 沒實作、Chrome 可停用對話框）、`<dialog>`（jsdom 沒有 `showModal`）、輸入代碼（GitHub 刪 repo 的做法，太重）、不確認 |
| 9c 成功後 | 只改這一列 | 別的分頁的改動要重新整理才看到 | 重抓列表（整張表閃 Loading）、兩者都做 |

**設計權衡**

| 優點 | 缺點 |
|------|------|
| 誤按要多一步；元件測試測得到 | 確認句在表格裡佔空間 |
| 不用多一個請求，204 就是答案 | 頁面上的狀態可能比伺服器舊（別的分頁） |

**常見誤解**
- ❌ 誤解：請求結果不確定時，重按一定危險。
- ✅ 正解：看方法是否冪等。DELETE 重按安全；POST 重按可能多建一個。
- ❌ 誤解：短網址失效時的錯誤畫面是前端的事。
- ✅ 正解：訪客打開短網址時，前端根本沒有載入（瀏覽器 → nginx → app），要修只能改後端或 nginx（學習者發現，登記為 B-31）。

**一句話記憶法**
> 不能復原的事先問一次；冪等的事，不確定就再做一次。

---

## 11. Toast：只給「單一動作失敗」，不自己消失

**核心概念**
訊息放在使用者接下來要做事的地方：表單錯誤留在表單，頁面載入失敗留在頁面，只有停用、Copy、登出這種單一動作的失敗才浮到右上角。

**運作原理**
- 查到的依據：GOV.UK 把表單錯誤放在頁面上方的錯誤摘要和欄位旁；Material 的 snackbar 只給低優先度、動作輕的回饋（這條只找到二手整理）；W3C 的討論對「會自己消失的 toast」沒有共識，比較一致的是：使用者需要看完並行動的資訊，不要讓它自己消失。
- 錯誤 toast 不會自己消失，按 × 才關；**資訊不成立了就由程式拿掉**：停用重按成功、同一個連結複製成功、登入狀態不再是 `loggedIn`（審查題答對 B：另一個分頁登出時，這個分頁的 `useLogout` 不會執行，只有監看狀態的 `Layout` 看得到）。
- 用 key 決定「哪則 toast 屬於哪個動作」（`logout`、`deactivate:<代碼>`、`copy:<網址>`）：同一個 key 只會有一則，再顯示一次就取代。
- 取代時給新的 id 當 React 的 `key`：React 會換一個新的元素，`role="alert"` 才會被螢幕閱讀器再念一次。
- 和登入狀態同樣的寫法：模組裡的變數＋`subscribe`／`getSnapshot`，元件用 `useSyncExternalStore` 讀，任何元件都能顯示或關掉 toast。
- 429 的等待超過 60 秒改用分鐘，無條件進位（不讓等待看起來比實際短）：1653 秒 → `28 min`。

**實際應用**
```ts
// 📍 Where: frontend/src/App.tsx（Layout）
// 🎯 Why: 「你還在登入」在登入結束時就不成立，不管是哪個分頁登出的
// ⚠️ What to notice: 放在 useLogout 的成功分支，別的分頁登出時抓不到
useEffect(() => {
  if (state !== 'loggedIn') {
    dismissToast(LOGOUT_TOAST)
  }
}, [state])
```

**決策**

| 題 | 選擇 | 接受什麼 | 否決 |
|---|---|---|---|
| 8-1 範圍 | 只有單一動作的失敗（停用、Copy、登出） | 錯誤分成兩種顯示方式 | 全部、表單＋單一動作、撤回 |
| 8-2 消失 | 錯誤不會自己消失，× 關掉；資訊不成立時程式關掉 | 多按一下；要定好 key | 8 秒自動消失、全部不自動關 |
| 8-3 實作 | 自己寫（store＋`<Toasts>`，約 60 行） | 自己審、沒有動畫 | sonner、react-hot-toast、react-toastify |

**設計權衡**

| 優點 | 缺點 |
|------|------|
| 不會錯過需要行動的錯誤；不成立的話會被拿掉 | 使用者要自己關掉 |
| 沒有新依賴，寫法和登入狀態一樣 | 沒有動畫、沒有數量上限（三種動作，每種一則） |

**常見誤解**
- ❌ 誤解：toast 就是放錯誤訊息的地方，越多錯誤用 toast 越一致。
- ✅ 正解：訊息要在使用者接下來要做事的地方；表單錯誤離開表單，使用者就不知道為什麼送不出去。
- ❌ 誤解：動作成功時關掉舊的錯誤就夠了。
- ✅ 正解：別的分頁也會改變狀態；看狀態的地方才抓得到全部情況。

**一句話記憶法**
> 訊息跟著下一步走；不成立的訊息要收回。

---

## 12. 主題關聯圖

```
                     src/api (P5-04: token, refresh, apiFetch)
                                   │
            ┌──────────────────────┼─────────────────────────┐
            ▼                      ▼                         ▼
  useSessionState ──► guards (§3) ──► pages        shared/ (formFailure,
   (登入狀態)             │                          FormStatus, Field,
                         ├─ Login / Register (§5)    ExternalLink §6,
                         ├─ Create (§8) ── POST: 不冪等 → B-29
                         ├─ My links (§7) ── DELETE: 冪等 (§10)
                         └─ Stats (§9) ── UTC 標籤 → B-30
                                   │
            toasts store (§11) ◄───┘ 單一動作失敗（停用、Copy、登出）

  後端還要補的：B-28（完整短網址）、B-29（冪等金鑰）、B-30（?tz=）、
                B-31（短網址失效時給瀏覽器看的頁面）
  下一步：P5-06 部署 url-app.sanzero.me → P5-07 打開匿名建立
```

---

## 13. 建議的下一步

1. **實作（下一個 P-task）：** P5-06——把前端部署到 `url-app.sanzero.me`（nginx 新的 server block、Origin CA 憑證、`index.html` fallback 給路徑式網址、正式站的 CORS 釘選）。
2. **閱讀：** GOV.UK Design System 的 [Validation pattern](https://design-system.service.gov.uk/patterns/validation)；W3C [Understanding SC 2.2.1](https://www.w3.org/WAI/WCAG22/Understanding/timing-adjustable.html)；RFC 9110 §9.2.2（Idempotent Methods）。
3. **思考：** B-30 做完後，同一個連結在台北和紐約看到的統計數字不同。兩個人截圖比對時，頁面要提供什麼，才讓他們知道兩張圖都是對的？

---

## 附錄：查證紀錄

- **版本：** react-router 8.5.4、@testing-library/react 16.3.3、@testing-library/dom 10.4.2、@testing-library/user-event 14.6.15、jsdom 31.1.0、Vitest 5.1.2、React 19.3.1。
- **導師查證：**
  - `npm pack react-router@8.5.4`：`BrowserRouter`、`Routes`、`Route`、`Link`、`Navigate`、`useSearchParams` 都在型別檔；`NavigateProps.state` 存進 `history.state`；v8 要求 `react >= 19.2.7`、Node 22.22+。
  - `package.json` 改成 `^8.5.4` 後 `pnpm install` 保留鎖檔的 8.5.4，`--frozen-lockfile` 照過。
  - scratchpad 改壞 8 種，各至少 1 紅：拿掉 `'loading'` 分支、拿掉 `'unavailable'` 分支、重試不呼叫 `restoreSession`、登入後忽略 `from`、守門元件不記 `from`、`useState` 只讀一次（3 紅）、兩個守門元件各自拿掉 `replace`。
- **學習者實測（Chrome，2026-12-18）：** 書籤網址 → `/login` → Console `login` → 回到 Stats for abc → 上一頁回首頁 → 擋掉 refresh → Can't reach the server → Try again 恢復 → 第二個分頁 `logout` → 第一個分頁換成 Log in。學習者回「都如預期」；導師讀 nginx log 對到：refresh 401 → login 200 → 數次 refresh 200 → 第二個分頁 login 200 → logout 204。

- **導師查證（Step 2）：** Hibernate Validator 9.1.6 的 `EmailValidator` 實測接受 `café@x.com`、`"a b"@x.com`、`a@b`；jsdom 31.1 的 `type="email"` 拒絕前兩個。`vi.useFakeTimers()` 會讓 Testing Library 卡住（它在每次事件後等一個 `setTimeout`）→ 只假造 `Date`、`setInterval`、`clearInterval`。scratchpad 改壞 18 種，各至少 1 紅；倒數「截止時刻重算 vs 每秒減 1」測試釘不住（假時鐘兩者同步推進）。
- **學習者實測（Chrome，Step 2）：** 註冊 → 自動進 My links；離線登出 → 紅字、仍登入；恢復後登出 → Log in；重複註冊 → 已存在；錯密碼 → Wrong email or password；連按 → 429 倒數。導師讀 nginx log 對到：register 201 → login 200、logout 204、register 409、login 401×4 → 429。過程中白畫面是導師分兩次改 `App.tsx`、Vite 送了寫到一半的版本。

- **導師查證（Step 3）：** jsdom＋React 19.3.1 實測：`<span>{'<img src=x onerror=alert(1)>'}</span>` 輸出 `&lt;img …&gt;`；`href="javascript:…"`（含 ` JAVASCRIPT:`）被換成 `javascript:throw new Error('React has blocked a javascript: URL…')`；`data:text/html,…` 原樣保留。oxlint 1.98：`react/no-danger`、`react/jsx-no-script-url`、`react/jsx-no-target-blank` 預設都沒開。scratchpad 改壞 `ExternalLink` 6 種（拿掉檢查、只禁止 `javascript:`、`startsWith('http')`、拿掉 `rel`、拿掉 `target`、改用 `dangerouslySetInnerHTML`），各至少 1 紅。

- **導師查證（Step 4）：** Node 26 `Intl.DateTimeFormat`：`dateStyle` 和 `timeZoneName` 不能一起用（`TypeError`），改用 `year/month/day/hour/minute`＋`timeZoneName: 'shortOffset'`；後端日期格式取自 `UrlControllerTest`（`2026-12-11T00:00:00Z`）。scratchpad 改壞 16 種，各至少 1 紅（第一輪漏了「最後一頁仍顯示 Next」，補測試）。
- **學習者實測（Chrome，Step 4）：** Console 建 22 個連結 → 列表、分頁、上一頁保留頁碼、排序、停用狀態、不合法參數都如預期；導師讀 nginx log 對到 201×22、`page=0/1/8`、`direction=asc`、DELETE 204、轉址 `GET /dk` 302。

---

*此筆記由 Backend Tutor（Socratic Teaching Session）生成。*

- **導師查證（Step 5）：** Node（`TZ=Asia/Taipei`）：`new Date('2026-12-26').toISOString()` → `2026-12-26T00:00:00.000Z`、`new Date('2026-12-26T00:00')` → `2026-12-25T16:00:00.000Z`；`2028-02-29` 用 `setUTCFullYear(2029)` 進位到 `2029-03-01`（Java `plusYears` 是 2/28），所以「一年減一天」在閏日剛好等於上限 → 改用 364 天。後端規則取自 `CreateUrlRequest`（alias `@Size(max = 50)`、`@Pattern("^[a-zA-Z0-9_-]+$")`）、`MaxYearsFromNowValidator`、`UrlService.RESERVED`。scratchpad 改壞 17 種，各至少 1 紅（含 1 year 改 365 天、未登入照送 alias／期限、409 的「可能是你的」判斷寫死 true／false、`network` 後不清除、Copy 不接例外、複製不含 scheme）。
- **學習者實測（Chrome，Step 5）：** 第 1 步先看到 `Too many attempts. Try again in 1653 s.`——Step 4 在 Console 送的 5 個匿名 POST（23:46）用完了 `anonymous-create` 限流（5 次、每小時補 1 次）；00:46 補回後重做，看到「請登入」。其餘 8 步學習者回「如預期」，導師讀 nginx log 對到：建立 201 → `GET /trip-1219` 302 → 同 alias 409 → `api` 400 → 1 year 201 → 列表 200；00:46:40 匿名 429、00:46:45 匿名 401。

- **導師查證（Step 6）：** GitHub REST 文件：Traffic 的每一格從 00:00 UTC 開始；存取私有 repo 沒有權限時回 404 而不是 403，為了不確認 repo 存在。Google Analytics：報表時區是資源（property）層級的一個設定，決定一天的邊界，改了不回溯。Bitly 的說明頁擋自動讀取（403），沒有採用。Node 26：`TZ=America/New_York` 時 `new Date('2026-12-13')` 顯示 `Dec 12`，指定 `timeZone: 'UTC'` 顯示 `Dec 13`；執行中改 `process.env.TZ` 會生效（`vi.stubEnv` 靠這個）。scratchpad 改壞 16 種，各至少 1 紅（含拿掉 `timeZone: 'UTC'`、長條改除以 `allTimeClicks`、全 0 時除以 0、拿掉 `aria-hidden`、說明句用最舊的一天、API 不編碼代碼）；之後發現「拿掉 key 比對」兩頁都沒有測試抓得到 → 兩頁各補一個「換頁等待中顯示 Loading」的測試，拿掉後各 1 紅。
- **學習者實測（Chrome，Step 6）：** 6 步學習者回「都如預期」（統計、轉址後 +1、DevTools Sensors 換到舊金山時說明句變 GMT-8 而列的日期不變、404、403、換連結）。導師讀 nginx log 對到：`GET /trip-1219` 302 → `dl/stats` 200、`nope999/stats` 404、無痕視窗 refresh 401 → register 201 → login 200 → 建立 201、`p50501/stats` 403、`dk/stats` 200。每個 GET 在 log 裡出現兩次：開發模式的 `StrictMode` 會把 effect 跑兩遍（掛上、拆掉、再掛上），`current` 旗標丟掉第一個回應；正式 build 不會。
- **導師查證（Step 7）：** jsdom 31.1：`window.confirm` 印 `Not implemented` 並回 `undefined`；`HTMLDialogElement` 沒有 `showModal`（呼叫丟 `TypeError`）。GitHub 文件：刪除 repository 要在文字框輸入 repo 名稱確認、無法復原。`client.ts` 的 `toResult` 把 204 的空 body 變成 `data: undefined`。scratchpad 改壞 13 種，各至少 1 紅（含拿掉確認、送 alias、成功後不標記、拿掉「確認已移到別列」的檢查、`loggedOut` 不關確認、送出中可再按、拿掉 `autoFocus`、換頁清掉已停用紀錄、改成 POST、不編碼）。導師在 scratchpad 用 `pnpm` 跑測試，改壞了專案 `node_modules` 的中繼資料（`traps.md`）。
- **學習者實測（Chrome，Step 7）：** 7 步學習者回「都如預期」；導師讀 nginx log 對到 `DELETE /api/urls/dm` 204 → `GET /dm` 410 → Offline 那次沒有紀錄 → `DELETE /api/urls/dk` 204；另有 `GET /favicon.ico` 401。學習者指出 410 給訪客看 JSON 不好 → 登記 B-31。
- **導師查證（Step 8）：** GOV.UK Design System（Validation pattern、Error summary）、W3C Understanding SC 2.2.1 與 WAI-IG 郵件論壇 2025 的討論；Material 的 snackbar 原則只找到二手整理（Flutter 的 breaking-change 說明等）。`npm view`：sonner 2.0.8（沒有 runtime 依賴，peer React 18／19）、react-hot-toast 2.6.1（`goober`、`csstype`）、react-toastify 11.2.0（`clsx`）。scratchpad 改壞 13 種，各至少 1 紅（含同 key 不取代、取代時沿用舊 id、拿掉 `Layout` 的 effect、成功後不關 toast、`loggedOut` 也顯示 toast、失敗後關掉確認、`>= 60`、`Math.floor`、拿掉 `role="alert"`）。
- **學習者實測（Chrome，Step 8）：** 7 步學習者回「都如預期」；導師讀 nginx log 對到 `DELETE /api/urls/dl` 204（Offline 那次沒有紀錄）、另一個分頁 `logout` 204、匿名 `POST /api/urls` 401×5 → 429。
