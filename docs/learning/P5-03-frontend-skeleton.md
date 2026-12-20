# 📚 學習筆記：前端骨架（框架、套件管理、目錄、CI、Dependabot）

> **學習日期：** 2026-12-15
> **涵蓋主題：** P5-03：框架與建置工具、套件管理與 install 腳本、目錄結構與依賴方向、CI job 與 required check、Dependabot 與版本來源
> **學習者程度：** Intermediate
> **分工：** `frontend/` 由導師寫、學習者審（前端前置課定案）；`ci.yml`、`dependabot.yml` 學習者選 B（導師寫、學習者審）。
> **成果：** PR #42（`e3452df` 骨架、`c3e4cf2` CI、`d675637` Dependabot），合併後 `frontend` 加進 `main` ruleset 的 required checks。

---

## 目錄
1. [框架與建置工具](#1-框架與建置工具)
2. [套件管理：誰的程式會在安裝時執行](#2-套件管理誰的程式會在安裝時執行)
3. [目錄結構與依賴方向](#3-目錄結構與依賴方向)
4. [CI job 與 required check](#4-ci-job-與-required-check)
5. [Dependabot 與版本從哪裡來](#5-dependabot-與版本從哪裡來)
6. [主題關聯圖](#6-主題關聯圖)
7. [建議的下一步](#7-建議的下一步)

---

## 名詞表

| 名詞 | 全名／中文 | 白話定義 | 出現在 |
|------|-----------|---------|--------|
| build tool | 建置工具 | 把 TypeScript 編譯、打包成瀏覽器能跑的檔案（這裡是 Vite） | §1 |
| 框架 | framework | 你描述「資料長這樣時畫面長什麼樣」，它負責把畫面更新成那樣（這裡是 React） | §1 |
| hooks | — | React 元件裡保存狀態、處理副作用的函式（`useState` 等） | §1 |
| 跳脫 | escape | 把 API 傳來的文字當純文字顯示，不當 HTML 執行 | §1 |
| XSS | Cross-Site Scripting | 別人的腳本在你的頁面上執行；見 `P5-frontend-prerequisites.md` | §1 |
| SSR | Server-Side Rendering，伺服器端產生畫面 | 頁面由一個伺服器（通常是 Node）產生，不是靜態檔 | §1 |
| install 腳本 | lifecycle script | 套件在 `package.json` 宣告、安裝時自動執行的程式（`preinstall`／`postinstall` 等） | §2 |
| lockfile | 鎖定檔 | 記下每個套件（含間接依賴）確切版本的檔案；這裡是 `pnpm-lock.yaml` | §2 |
| `--frozen-lockfile` | — | 安裝時不准改 lockfile；它和 `package.json` 對不上就失敗 | §2 |
| `allowBuilds` | — | pnpm 在 `pnpm-workspace.yaml` 裡的放行清單：列在上面的套件才能跑 install 腳本 | §2 |
| `minimumReleaseAge` | — | pnpm 的設定：發布未滿這段時間的版本不安裝（pnpm 12 內建 1 天） | §2 |
| `packageManager` | — | `package.json` 的欄位，寫死要用哪個套件管理工具的哪個版本 | §2 |
| LTS | Long-Term Support，長期支援版 | 會長期收到修補的版本；Node 的偶數大版本會成為 LTS | §2 |
| linter | — | 靜態檢查程式碼寫法的工具；這裡是 oxlint（Rust 寫的、相容 ESLint 規則） | §3 |
| `no-restricted-imports` | — | lint 規則：某些檔案不准 import 某些模組 | §3 |
| interceptor | 攔截器 | 每個請求／回應都先經過的一段共用程式（axios 的功能） | §3 |
| ruleset | 規則集 | GitHub repo 設定，規定某些分支能怎麼被改；`main` 的叫 `protect main branch` | §4 |
| required status check | 必要檢查 | 名單上的 CI job 沒有通過就不能合併；照 job 名字比對 | §4 |
| `strictPort` | — | Vite 設定：指定的 port 被佔用時直接失敗，不換下一個 | §1 |

---

## 1. 框架與建置工具

---

**核心概念**
React 19＋Vite 8＋TypeScript（學習者拍板；理由：業界案例最多、AI agent 實作時參考也多）。

**運作原理**
- Vite 是現在的預設建置工具（React 官方的 Create React App 2025 年停止維護）。
- TypeScript 7 預設 `strict`：範本的 `tsconfig` 沒寫 `strict`，沒標型別的參數照樣報 `TS7006`（實測）。
- React、Vue、Svelte 預設會跳脫，要放原始 HTML 得明寫（`dangerouslySetInnerHTML`、`v-html`）。不用框架時，每次都要自己選 `textContent`（安全）或 `innerHTML`（不安全）。

**實際應用**
```ts
// 📍 Where: frontend/vite.config.ts
// 🎯 Why: 後端 CORS 只允許 http://localhost:5173 這一個來源
// ⚠️ What to notice: 不加 strictPort，5173 被佔用時 Vite 會換到 5174 照常啟動，
//    之後每個 API 呼叫都是 CORS 錯誤；加了就直接 "Port 5173 is already in use"
server: { port: 5173, strictPort: true },
```

**設計權衡**

| 選項 | 接受了什麼 |
|------|-----------|
| **React（選這個）** | 概念最多（hooks），要另裝路由套件 |
| Vue | 職缺較少 |
| Svelte | 職缺與資料少 |
| 不用框架 | 路由、畫面更新手寫；跳脫要每次自己選對 → 要審的程式碼與 XSS 入口都變多 |
| SSR 框架（Next.js） | 不列：要多跑一個 Node 伺服器，P5-06 放的是靜態檔 |

**常見誤解**
- ❌ 誤解：框架影響 P5-04 的 API client。
- ✅ 正解：`src/api/` 是純 TypeScript，只用瀏覽器內建的 `fetch` 和 `navigator.locks`，不 import 框架。

**一句話記憶法**
> 壞就要壞得大聲：port 被佔用就停，不要換一個讓 CORS 默默失敗。

---

## 2. 套件管理：誰的程式會在安裝時執行

---

**核心概念**
`npm install` 會執行套件宣告的 install 腳本，權限就是你的帳號；pnpm 預設不執行，而且「擋了就失敗」，逼你決定放不放行。

**運作原理**
- 2025 年 9 月的 Shai-Hulud 蠕蟲靠 install 腳本散播：裝一次就偷走機器上的 token，再用它們發布被感染的新版本。
- 同一個指令、不同版本，行為不一樣（scratchpad 實測，`postinstall` 會寫檔的假套件）：

  | 工具 | 誰會用到 | 腳本 |
  |---|---|---|
  | npm 11.21.3 | CI（Node 26 LTS 內建） | **執行** |
  | npm 12.2.3 | 學習者的電腦 | 擋下，只警告，exit 0 |
  | pnpm 11／12 | — | 擋下；`--frozen-lockfile` 安裝失敗，直到寫進 `allowBuilds` |

- 版本釘在檔案裡，本機與 CI 只有一個來源：pnpm 寫在 `package.json` 的 `packageManager`（本機的 pnpm 11 讀到它會自動切換成 12.28.0），Node 寫在 `.node-version`。
- 小版本挑「發布滿 7 天的最新版」：12.29.0 只有 5 天，用 12.28.0——和 Dependabot 的 `cooldown` 同一條規則。

**設計權衡**

| 選項 | 接受了什麼 |
|------|-----------|
| npm＋`ignore-scripts=true` | 需要腳本的套件要到 build／執行才壞（導師原推薦） |
| npm 12 靠預設 | 安全靠「每個人都用 npm 12」，CI 的 npm 11 照跑 |
| **pnpm 12（選這個）** | 多一個要釘 SHA 的 action、多學一套工具 |

**常見誤解**
- ❌ 誤解：本機擋住了，CI 也會擋。
- ✅ 正解：CI 用的是 Node 內建的 npm 11，會照跑；要看「CI 實際用哪一版」，不是本機。

**一句話記憶法**
> 安裝就是執行別人的程式：預設不跑，要跑就明寫。

---

## 3. 目錄結構與依賴方向

---

**核心概念**
依功能分（學習者拍板；明知導師推薦依類型分，想練中大型專案的做法）：`src/api/` 是共用核心，`src/features/<名稱>/` 放頁面和各自的薄 `api.ts`。方向只能 features → api。

**運作原理**
- 和後端 `ArchitectureTest` 同一個想法：核心不依賴外層（domain 不依賴 Spring ↔ `api/` 不依賴 React）。
- 約定不會報錯，規則會：頁面由導師或 AI agent 寫，所以寫成 lint 規則讓 CI 擋。

**實際應用**
```json
// 📍 Where: frontend/.oxlintrc.json（節錄）
// 🎯 Why: src/api 不准 import React 或 features
// ⚠️ What to notice: 實測四種違規都報錯、exit 1（react、react-dom/client、
//    ../features/links/api、../features）；features 用 api 不報
"overrides": [{
  "files": ["src/api/**"],
  "rules": { "no-restricted-imports": ["error", { "patterns": [
    { "group": ["react", "react/*", "react-dom", "react-dom/*"] },
    { "group": ["**/features", "**/features/**"] }
  ]}]}
}]
```

```
features/auth   features/links   features/stats
        \              |              /
         v             v             v
              api/  (P5-04)
              - no React imports
              - no features/ imports
```

**設計權衡**

| 選項 | 接受了什麼 |
|------|-----------|
| 依類型分（`api/`、`pages/`、`components/`） | 頁面多了以後，改一個功能要跳好幾個資料夾 |
| **依功能分（選這個）** | 五個頁面的規模多一層資料夾 |

**一句話記憶法**
> 箭頭只往核心走；寫成規則，CI 才擋得住。

---

## 4. CI job 與 required check

---

**核心概念**
`frontend` job（install → lint → build）和 `test`、`smoke` 平行跑，是 `main` 的 required check；`image` 不等它。

**運作原理**
- **不加 `paths` 篩選**：required check 每次都要跑。加了篩選，只改後端的 PR 不會執行這個 job，GitHub 永遠停在 `Expected — Waiting`，誰都不能合併。
- 版本不寫在 workflow：`pnpm/action-setup` 讀 `packageManager`，`setup-node` 讀 `.node-version`。
- 順序 pnpm → Node：`setup-node` 的 `cache: pnpm` 要用 pnpm 指令找快取位置。
- annotated tag 要取它指向的 commit SHA，不是 tag 物件本身的 SHA（`pnpm/action-setup` v6.1.1）。
- required check 要等 job 在 PR 上跑過一次再加：GitHub 要先看過這個名字。來源選 GitHub Actions（`integration_id` 15368），不選 Any source。
- PR #42 實跑：`frontend` 19 秒，`test` 2 分 34 秒，平行跑，總等待時間不變。

**設計權衡**

| 選項 | 接受了什麼 |
|------|-----------|
| **加進 required（選這個）** | 前端壞掉時後端的 PR 也得等 |
| 不加 | 紅叉照樣能合併，`main` 會有建置不起來的前端 |

**常見誤解**
- ❌ 誤解：`image` 也要 `needs: frontend` 才安全。
- ✅ 正解：`image` 是後端的，前端另外部署（P5-06）；擋合併靠 required check，不靠 `needs`。

**一句話記憶法**
> required check 一定要每次都跑——不能有 `paths`。

---

## 5. Dependabot 與版本從哪裡來

---

**核心概念**
`npm` ecosystem 管 `frontend/` 的套件：minor＋patch 一組、大版本各一個 PR、`cooldown` 7 天、忽略 `@types/node` 的大版本。

**運作原理**
- `@types/node` 的大版本跟著 Node 走；runtime 是 26，Dependabot 不認得 LTS，會提議 27（和 `eclipse-temurin` 同一個理由）。
- 每個版本是誰送來的：

  | 東西 | 誰升 |
  |---|---|
  | `frontend/` 的套件 | Dependabot `npm` |
  | 兩個新 `uses:` | Dependabot `github-actions`（既有的那段） |
  | pnpm 本身（`packageManager`） | 手動：Dependabot 的 parser 不把它當依賴 |
  | Node patch | runner image 更新時（`setup-node` 預設先用預裝的 26.x：PR #42 跑出 26.13.1，本機 26.15.0） |
  | Node 大版本 | 手動改 `.node-version` |

**設計權衡**

| 選項 | 接受了什麼 |
|------|-----------|
| **大版本各一個 PR（選這個）** | 沒有測試，畫面壞掉擋不住，只擋得住型別與建置錯誤 |
| 大版本全忽略 | 要自己記得查、到期日寫進 runbook |
| 不分組 | 一週可能好幾個 PR |
| `setup-node` 加 `check-latest: true` | 不選：每次查詢下載，剛發布的 patch 沒有 cooldown；等 runner image 等於免費的 cooldown |

**常見誤解**
- ❌ 誤解（導師課中說錯）：`setup-node` 每次都取最新 patch。
- ✅ 正解：預設先用 runner 預裝的版本，log 會寫 `Found in cache`。

**一句話記憶法**
> 每個版本號都要問：誰會把下一版送來？

---

## 6. 主題關聯圖

```
P5-frontend-prerequisites (origin, cookie, Web Locks, division of work)
        |
P5-01 CORS allow-list (http://localhost:5173) <---- strictPort keeps it true
P5-02 refresh cookie + X-CSRF-Protection
        |
        v
P5-03 skeleton: React + Vite + pnpm 12
   |-- src/api/       (empty)  ---> P5-04 API client (learner writes)
   |-- src/features/  (empty)  ---> P5-05 pages (tutor writes)
   |-- ci.yml frontend (required)
   `-- dependabot npm (cooldown 7d)  <--- same rules as P4.5-04, P4.7-01
        |
        v
P5-06 deploy url-app.sanzero.me (static files, CSP)
```

---

## 7. 建議的下一步

1. **實作（下一個 P-task）：** P5-04 API client 與登入流程（學習者寫）：access token 只在記憶體、401 → refresh → 重送一次、`navigator.locks.request` 包住 refresh、依 problem `type` 分流、`Retry-After`、`X-Request-ID`。開課時決定：要不要用 openapi-typescript 產生型別、P5-04 的測試工具（骨架還沒有測試）。
2. **閱讀：** pnpm〈Settings〉的 `allowBuilds`、`minimumReleaseAge`；GitHub Docs〈Supported ecosystems and repositories〉的 pnpm 段。
3. **思考：** 現在 CI 只擋得住型別和建置錯誤。React 的大版本 PR 來了，你要看到什麼才敢合併？

---

## 附錄：查證紀錄

- **版本（2026-12-15）：** vite 8.4.4、react 19.3.1、typescript 7.0.2、create-vite 9.4.1、oxlint 1.98.0、pnpm 12.28.0（12.29.0 發布於 12-10，未滿 7 天）、Node 26.15.0 LTS（內建 npm 11.21.3）、`actions/setup-node` v7.2.0（`8fccf15…`）、`pnpm/action-setup` v6.1.1（tag 物件 `9bbca1e…` → commit `73e4699…`）。
- **導師查證：**
  - Vite 原始碼 `DEFAULT_DEV_PORT = 5173`；`strictPort` 兩種結果都實測（佔用 5173 的程式要綁 `::`，只綁 `127.0.0.1` 時 Vite 仍能在 `localhost` 起來）。
  - install 腳本：npm 11／12、pnpm 11／12 用同一個假套件實測（見 §2 表）；React＋Vite 範本 28 個套件沒有 install 腳本。
  - pnpm 12 內建 `minimumReleaseAge` 1440 分鐘、非 strict；明寫就變 strict（pnpm CHANGELOG）。沒有明寫 7 天：和 Dependabot 更新 lockfile 的互動沒有驗證過。
  - Dependabot 支援 npm 12、pnpm 11／12（github/docs `data/reusables/dependabot/supported-package-managers.md`；changelog 2026-10-20）。導師在問題 2 先寫「未驗證」就出題，學習者選了之後才查證、更正。
  - Dependabot 不把 `packageManager` 當依賴（dependabot-core `npm_and_yarn/file_parser.rb`）。
  - oxlint 方向規則：在 scratchpad 和 `frontend/` 都實測紅綠。
- **學習者實測：** `pnpm install --frozen-lockfile && pnpm lint && pnpm build`（回報「完成」，導師重跑確認）；PR #42 四個 check 全綠；ruleset 用 `gh api` 確認三個 required checks 都帶 `integration_id` 15368。

---

*此筆記由 Backend Tutor（Socratic Teaching Session）生成。*
