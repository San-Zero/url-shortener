# 📚 學習筆記：前端視覺（P5-05a）——進行中

> **學習日期：** 2026-12-19 起
> **涵蓋主題：** 樣式工具的選擇（Tailwind、元件庫）、shadcn/ui 的運作方式、依賴的取捨、深色模式與 CSP、版面
> **學習者程度：** Intermediate（`frontend/` 由導師寫、學習者審；視覺方向學習者拍板）

---

## 名詞表

| 名詞 | 全名／中文 | 白話定義 | 出現在 |
|------|-----------|---------|--------|
| Tailwind CSS | — | 在 `className` 裡用小 class（`text-sm`、`p-4`）組出樣式的 CSS 工具 | §1 |
| Preflight | — | Tailwind 內建的基礎樣式：先清掉瀏覽器預設的標題大小、按鈕邊框等 | §1 |
| shadcn/ui | — | 用 CLI 把「設計好外觀的元件原始碼」複製進專案的元件集；之後由專案自己維護 | §1 |
| Headless UI | — | 只提供互動行為和無障礙、不帶樣式的元件 | §1 |
| CSS 變數 | custom properties | `--primary: …` 這種值；改一處，用 `var(--primary)` 的地方一起變 | §2 |
| CSP | Content-Security-Policy | 回應標頭，限制網頁能執行哪些 script；`script-src 'self'` 會擋寫在 HTML 裡的 script | §3 |

---

## 1. 樣式工具：Tailwind＋shadcn/ui

**核心概念**
Tailwind 負責「怎麼寫樣式」，shadcn/ui 負責「長什麼樣子」；Headless UI 只給行為，解決不了「太陽春」。

**運作原理**
- 一引入 Tailwind，Preflight 就清掉瀏覽器的預設樣式 → 所有頁面要一起重上樣式。
- shadcn 的元件是複製進來的原始碼（`src/components/ui/`），不是 npm 套件；底層互動用 Base UI。
- `init` 會把 `shadcn` CLI 裝成正式依賴（只為了一個 CSS 檔）→ 複製那個 CSS、移除依賴：421 → 212 個套件。
- 元件測試用角色和文字找元素，不看 class，所以換樣式時測試幾乎不用改；改到的只有 toast 的「×」和 Stats 的名稱。

**決策**

| 題 | 選擇 | 接受什麼 |
|---|---|---|
| 1 寫樣式的方式 | Tailwind 4.3.5（不採推薦的自己寫 CSS） | 每個元件的 `className` 都改、diff 大 |
| 元件庫 | shadcn/ui（Base UI 底層） | 複製進來的元件要審、要自己維護 |
| toast | 保留自己的機制，只換外觀 | 沒有 Sonner 的動畫 |
| `shadcn` 依賴 | 複製 CSS、移除依賴 | 那段 CSS 要自己更新 |

---

## 2. 視覺方向與版面

- 預設代碼 `b5J4p96yu`：nova 風格、neutral（近黑主色）、sky 圖表色、Inter、Tabler 圖示、small 圓角。改主色只要改 `index.css` 的 `--primary`。
- 版面：頂部導覽列＋置中單欄；登入、註冊、建立是卡片（`FormPage`）。
- 動作都改成圖示：Copy（`IconCopy` → `IconCheck`）、Stats（`IconChartBar`）、Deactivate（`IconLinkOff`——不是垃圾桶：停用後這一列和點擊紀錄都還在）。只放圖示時，無障礙名稱要每列不同（`Stats for dk`）。

---

## 3. 深色模式與 CSP

- shadcn 的深色模式是在 `<html>` 加 `dark` class。選了「讓使用者切換」（Light／Dark／System），選擇存在 localStorage。
- 頁面畫出來之前就要決定顏色，否則深色使用者會先看到一下白色 → 在 `<head>` 同步執行一段 script。
- 寫成 inline `<script>…</script>` 的話，之後加 CSP `script-src 'self'` 就會被擋；改成獨立檔 `public/theme-init.js`，`'self'` 允許它，現在做的成本一樣。
- shadcn 文件的 ThemeProvider 只在載入時讀一次系統設定；我們加了監聽，系統切換時頁面跟著變。

---

## 附錄：查證紀錄

- **版本：** tailwindcss／@tailwindcss/vite 4.3.5、shadcn CLI 4.24.1、@base-ui/react 1.9.0、@tabler/icons-react 3.57.0、@fontsource-variable/inter 5.3.1、tw-animate-css 1.4.0、class-variance-authority 0.7.1、cn 0.5.2。
- **導師查證：** npm 官方下載量 API（2026-12-12～18）比較各元件庫；scratchpad 獨立副本實測 Tailwind 安裝與 frozen install、`shadcn init`（缺 `@/` 別名會失敗；帶進 7 個依賴；`shadcn` 本身成為依賴）、`preset decode`／`apply`；shadcn 文件（theming、cli、dark-mode/vite）；jsdom 下 Base UI Menu 可操作。mutation：主題 5 種（1 種測不出 → 發現是多餘的判斷，刪掉）、Copy 圖示 1 種。
- **學習者實測：** Chrome 看過每一頁、淺色與深色，回「都如預期」；之後要求三個動作改成圖示。

---

*此筆記由 Backend Tutor（Socratic Teaching Session）生成。*
