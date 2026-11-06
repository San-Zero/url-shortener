# 📚 學習筆記：README——寫給誰、每句有證據、單一來源

> **學習日期：** 2026-11-07
> **涵蓋主題：** P4-05、讀者優先序與倒金字塔、每一句都要有證據、一個概念一個名字、單一來源（README vs Swagger）、
> OpenAPI 規格檔能不能存下來、open redirect 立場與惡意網址檢查的三個層級（B-11）、文件也要實跑驗收、翻譯是副本；
> 順手對齊 review 2026-10-16「其他觀察」：`analysis.md` §7 的 CORS 與其他過時描述
> **學習者程度：** Intermediate（P3-06 做過 OpenAPI 文件；P4-03 做過錯誤契約；P4-02 做過 compose）
>
> **成果：** `README.md` 重寫、新增 `README.zh-TW.md`、`analysis.md` §7 對齊現況並新增 **B-11**。
> 決策由學習者拍板；README 內文**由導師依決策撰寫**（學習者要求「交給你寫，我來確認」），Quick start 由導師代跑、學習者看結果。

---

## 目錄
0. [整條線（先看這張）](#0-整條線先看這張)
1. [寫給誰：讀得最少的人決定開頭](#1-寫給誰讀得最少的人決定開頭)
2. [每一句都要有證據，一個概念一個名字](#2-每一句都要有證據一個概念一個名字)
3. [單一來源：README 放什麼、Swagger 放什麼](#3-單一來源readme-放什麼swagger-放什麼)
4. [open redirect：擋到什麼程度](#4-open-redirect擋到什麼程度)
5. [文件也要驗收：照著跑一次](#5-文件也要驗收照著跑一次)
6. [決策總表](#6-決策總表)
7. [主題關聯圖](#7-主題關聯圖)
8. [建議的下一步](#8-建議的下一步)

---

## 名詞表

本篇第一次出現的專有名詞與縮寫。舊筆記定義過的詞寫「見 [筆記檔名]」。

| 名詞 | 全名／中文 | 白話定義 | 出現在 |
|------|-----------|---------|--------|
| README | — | repo 根目錄的說明文件；GitHub 打開 repo 第一個顯示的就是它 | §1 |
| 倒金字塔 | inverted pyramid | 新聞寫法：最重要的放最前面，讀者在任何地方停下都拿到最多資訊 | §1 |
| 第一屏 | above the fold | 不捲動就看得到的範圍 | §1 |
| 單一來源 | single source of truth | 同一份資訊只放一個地方；抄兩份，改的時候只會改到一份 | §3 |
| OpenAPI 規格檔 | OpenAPI spec | 用 JSON／YAML 描述所有端點、欄位、錯誤的檔案（見 `P3-06-openapi-docs-and-contract.md`） | §3 |
| Swagger UI | — | 在瀏覽器裡把 OpenAPI 規格檔畫成可操作網頁的程式；本專案由 springdoc 提供 | §3 |
| profile | Spring profile | 一組只在指定時才生效的設定（例：`application-dev.yaml`） | §3 |
| GitHub Pages | — | GitHub 免費託管靜態網站的服務 | §3 |
| Redoc | — | 另一個把 OpenAPI 規格檔畫成網頁的工具，可輸出單一 HTML 檔 | §3 |
| open redirect | 開放式轉址 | 別人用你的轉址服務，把訪客帶到惡意網站 | §4 |
| 威脅情資服務 | threat intelligence service | 維護「已知惡意網址」清單並提供查詢的服務，例：Google Safe Browsing | §4 |
| fail open／fail closed | 失效時放行／失效時拒絕 | 檢查服務掛掉時，要讓請求通過還是擋下 | §4 |
| CORS | Cross-Origin Resource Sharing，跨來源資源共用 | 瀏覽器的規則：別的網域上的網頁能不能呼叫你的 API | §4 |
| Quick start | — | README 裡「從零到跑起來」的最短步驟 | §5 |

---

## 0. 整條線（先看這張）

| # | 現況 | 後果 | 解法 |
|---|---|---|---|
| 1 | README 只有 Features、short code 生成、Git blame | 面試官 2 分鐘內看不出架構與取捨；開發者不知道怎麼跑 | 依讀者優先序重排：第一屏給面試官 |
| 2 | Features 有一條誇大、一條用錯詞 | 被追問時答不出來，加分變扣分 | 每句對照 code；short code 與 alias 分開講 |
| 3 | Swagger 預設關閉、GitHub 上看不到 | 只放連結＝什麼都沒有 | README 放端點表＋錯誤 type 表，細節留給 Swagger |
| 4 | 沒有 open redirect 的明文立場；`analysis.md` §7 寫了不存在的 CORS 設定 | 讀者不知道是沒想到還是刻意不做 | 寫「超出範圍」＋登記 B-11；§7 對齊現況 |
| 5 | README 的指令沒人跑過 | 指令錯了，第一個照做的人就卡住 | 實跑 Quick start，抓到 `cp` 會蓋掉 `.env` |

做完後的 README 骨架：

```
# URL Shortener
  what it does + tech stack (1 paragraph)      ┐
  Features (8 lines)                           │ first screen: interviewer
  Architecture diagram                         │
  Key design decisions (table)                 ┘
## Quick start (docker compose + curl flow)    ┐
## Local development (bootRun, tests)          ┘ developer
## API overview (endpoints + error types)      ── frontend
## Design notes                                ┐
## Scope and known limitations                 ┘ deep readers / future you
```

---

## 1. 寫給誰：讀得最少的人決定開頭

---

**核心概念**
一份 README 討好不了所有讀者；先排優先序，**讀得最少的那個人決定開頭寫什麼**，其他讀者往下捲或點連結。

**運作原理**
- 四種讀者：面試官（2 分鐘）、想在本機跑起來的開發者、要呼叫 API 的前端、半年後的自己。
- 學習者選面試官，理由是「最先看到」。更精確的理由：他**讀得最少**——可能只看第一屏就決定要不要往下。其他三種本來就願意多讀。
- 倒金字塔：最重要的放最前面。不是放棄其他讀者，是把他們排在後面。

**實際應用**

第一屏放什麼（學習者選 A、C）：

| 候選 | 放第一屏？ | 理由 |
|---|---|---|
| A 一段話＋技術棧 | ✅ | 2 分鐘內要知道「這是什麼、用什麼做的」 |
| B 完整 API 端點列表 | ❌ | 給前端看的；細節在 Swagger（§3） |
| C 架構圖＋有取捨的設計決策 | ✅ | 面試官要判斷的是工程判斷力，取捨最能展現 |
| D `.env` 每個變數 | ❌ | 給開發者，放 Quick start |

設計決策用三欄表：**決策／為什麼／接受的代價**。只寫優點的決策看不出判斷力；寫出代價，面試官就知道你看過另一面。

**設計權衡**

| 優點 | 缺點 |
|------|------|
| 最重要的讀者 2 分鐘內拿到重點 | 第一屏變長；開發者要捲動才找到怎麼跑 |
| 其他讀者用連結照顧到 | 要決定「誰最重要」，換了目標（例：開源給人用）就要重排 |

**常見誤解**
- ❌ 誤解：面試官優先，因為他最先看到。
- ✅ 正解：大家都是「先看到」開頭；關鍵是誰**讀得最少**。

**一句話記憶法**
> 讀得最少的人決定開頭；其他人往下捲。

---

## 2. 每一句都要有證據，一個概念一個名字

---

**核心概念**
README 的每一句都是你的主張：要能指出證據（端點、測試、程式碼）；同一個東西在 README、API、程式碼裡用同一個名字。

**運作原理**
- 面試時對方會照 README 問。寫了做不到的事，那一句從加分變成扣分。
- 舊 Features 的兩個問題：

| 舊寫法 | 問題 | 證據 |
|---|---|---|
| Analytics: clicks **and other metrics** | 誇大：統計只有總點擊數＋近 7 天每日點擊數 | `UrlStatsResponse`：`allTimeClicks`、`daily.buckets` |
| **Custom Short Codes** | 用錯詞：使用者取的是 alias，不是 short code | request 欄位 `customAlias`；README 另一段叫 Custom aliases |

- 讀者會假設「詞不同＝東西不同、詞一樣＝東西一樣」。「Custom Short Codes」讓人以為 alias **取代** short code；實際上兩個並存、兩個都能轉址（所以 P4-04 停用時要清兩個 cache key）。
- 有記錄但沒開放的東西（每次點擊的 IP、User-Agent）不能寫成功能，只能寫「有記錄、尚未開放查詢」。
- 漏寫的也要補：帳號（JWT）、到期、停用、限流都做好了；自訂網域、QR code 沒做就不寫。

**實際應用**
```markdown
<!-- 📍 Where: README.md 的 Features -->
<!-- ⚠️ What to notice: 每條＝粗體名稱＋一句使用者看得到的行為；用詞與 API 欄位一致 -->
- **Custom aliases**: optionally choose your own alias; the generated short code still works.
- **Click analytics**: owners see all-time clicks and daily clicks for the last 7 days (UTC).
```

**設計權衡**

| 優點 | 缺點 |
|------|------|
| 被追問都答得出來 | 寫得比較保守，看起來功能較少 |
| 讀者不會把兩個概念混在一起 | 每次改功能都要回頭核對 README |

**常見誤解**
- ❌ 誤解：Features 只會「少寫」，不會「寫錯」（學習者起初以為沒有不符的條目）。
- ✅ 正解：誇大和用錯詞都是錯；用錯詞更難發現，因為它聽起來沒問題。

**一句話記憶法**
> 每句話都要指得出證據；一個東西只有一個名字。

---

## 3. 單一來源：README 放什麼、Swagger 放什麼

---

**核心概念**
同一份資訊只放一個地方；README 只放**很少變動的粗資訊**，常變的細節留在單一來源，README 寫怎麼找到它。

**運作原理**
- 學習者的理由：「API 列表 Swagger 已經有了」——抄一份，改 code 時只會更新一份。
- 但有一個事實：**GitHub 上看不到 Swagger**。它要 app 在跑才有，而且 `springdoc.api-docs.enabled: false`，只有 `dev` profile 打開（P3-06）；compose 沒設 profile。只放連結＝什麼都沒有。
- 所以按「多久變一次」分：

| 資訊 | 多久變一次 | 放哪裡 |
|---|---|---|
| 有哪些端點、要不要登入、用途 | 很少 | README 表格 |
| 錯誤 `type` | 幾乎不變（改名是 breaking change，P4-03） | README 表格 |
| 欄位、驗證規則、每種回應 | 常變 | Swagger |

- 學習者問「把 Swagger 的 HTML 存起來呢？」→ 沒用：Swagger UI 頁面是空殼，執行時才去 `/v3/api-docs` 抓規格檔再畫。要存的是**規格檔**：

| 做法 | GitHub 上看到 | 代價 |
|---|---|---|
| commit `docs/openapi.json` | JSON 原文（可貼到 editor.swagger.io） | 它是副本 → 要一個測試比對「現在產生的」與「commit 的」 |
| ＋GitHub Pages 放 Swagger UI 或 Redoc | 可點的文件網站 | 再加部署 Pages 的 CI |

- 誰需要 GitHub 上就看得到欄位細節？前端——而前端可以自己跑 app 開 Swagger（學習者答）。所以這次不做；觸發條件：有人需要細節卻無法自己跑後端（例：P4-06 部署後對外）。

**實際應用**
```markdown
<!-- 📍 Where: README.md 的 API overview（節錄） -->
| Method | Path | Auth | Success | Purpose |
|---|---|---|---|---|
| `DELETE` | `/api/urls/{code}` | Bearer, owner | `204` | Deactivate a link; repeating it returns `204` again |

Field-level details ... are in Swagger UI. It is disabled by default and enabled by the `dev` profile ...
```

- 翻譯也是副本：`README.zh-TW.md` 與 `README.md` 結構逐項對齊，**改一份就要改另一份**。

**設計權衡**

| 優點 | 缺點 |
|------|------|
| 細節只有一份，不會兩邊不一致 | 想看欄位細節的人要先把 app 跑起來 |
| README 表格變動少，維護成本低 | 端點增減時仍要記得更新表格 |

**常見誤解**
- ❌ 誤解：Swagger 已經有了，README 放連結就好。
- ✅ 正解：連結指向的東西要讀者**打得開**；GitHub 上打不開。
- ❌ 誤解：把 Swagger 頁面存成 HTML 就能離線看。
- ✅ 正解：頁面只是殼，資料在規格檔。

**一句話記憶法**
> 少變的寫進 README，常變的留在源頭；連結要指向讀者打得開的地方。

---

## 4. open redirect：擋到什麼程度

---

**核心概念**
目前只擋危險的 scheme（`@SafeUrl` 只收 `http`/`https`），不檢查目的地是不是惡意網站；README 明寫「超出範圍」，下一步登記成 B-11。

**運作原理**

| 層級 | 做法 | 複雜度 | 擋得住 |
|---|---|---|---|
| 1 | 自己維護惡意網域清單 | 低 | 幾乎擋不住：釣魚網域常只活幾小時 |
| 2 | 建立時查威脅情資服務（B-11） | 中：API key、逾時、用量、網址送給第三方 | 建立當下已知的惡意網址 |
| 3 | 轉址時也查 | 高：轉址延遲預算只有幾十毫秒 → 要本地同步資料庫 | 建立後才變惡意的網址 |

- 每層都擋不住的繞法：目的地是**另一個**短網址、正常網域上的頁面再轉走。
- 第 2 層最難的是**政策**：外部服務掛掉時 fail open（那段時間不擋）還是 fail closed（整個服務跟著掛）。
- 第 2、3 層是**疊加**不是二選一，而且走同一個 port（`UrlSafetyChecker`）：升級只換 adapter、加轉址時的檢查——和 `UrlCache` 同一個模式。學習者判斷第 3 層太複雜 → 寫成 B-11 的升級觸發條件。
- 發現**既有**連結是惡意的 → 用 P4-04 的停用（410）下架；那時「停用用於緊急下架」的觸發成立 → 要補 cache 競態（延遲二次刪除，見 `P4-04-soft-delete-and-cache-eviction.md` §7）。

**實際應用**
```markdown
<!-- 📍 Where: README.md 的 Scope and known limitations -->
- **Open redirect**: destinations are restricted to `http`/`https`, but they are not screened for malicious sites
  (no blocklist, no warning page). That is out of scope for this project; the likely next step is checking each
  new destination against a threat-intelligence service such as Google Safe Browsing.
```

順手對齊 `analysis.md` §7（學習者選「一起改成符合現況」）：

| 行 | 原本 | 改成 |
|---|---|---|
| Authentication | Access 15 min ＋ Refresh 7 days | refresh token 沒實作，`refreshToken` 永遠是空字串（B-01） |
| Rate Limiting | 只寫建立 URL | 三條規則、per IP、in memory（B-02） |
| Input Validation | `@NotNull`、`@URL`、`@Size` | 實際用到的 annotation＋三個自訂 constraint |
| CORS | Configured explicitly | Not configured（`frontend/` 還是空的） |
| URL Sanitization | 拒絕 `javascript:` 等 | 白名單 `http`/`https`；惡意網站不檢查，見 B-11 |

**設計權衡**

| 優點 | 缺點 |
|------|------|
| 讀者知道是刻意不做，不是沒想到 | 服務仍可能被拿去轉址到惡意網站 |
| 下一步的形狀與要先決定的事都記在 B-11 | — |

**常見誤解**
- ❌ 誤解：黑名單就是一張表，很簡單。
- ✅ 正解：一張表很簡單，但幾乎擋不住；擋得住的做法是外部服務，難點在失效時的政策。

**一句話記憶法**
> 寫明不做什麼，和寫明做了什麼一樣重要。

---

## 5. 文件也要驗收：照著跑一次

---

**核心概念**
README 裡的指令是主張，證據是**照著跑一次**的輸出；跑的時候發現的坑，要改回文件裡。

**運作原理**
- Quick start 實跑（導師代跑，2026-11-07）：

| # | 結果 |
|---|---|
| `up -d --build --wait` | 1 分 27 秒，三個服務 Healthy |
| register／login | `alice@example.com` 在 dev DB 已存在（不同密碼）→ 409、401，後面全部 401；換專屬 email／alias 重跑 |
| 建立 → 轉址 | `302`、`Location: https://example.com/docs` |
| stats | `allTimeClicks: 1`，最後一個 bucket 是 **11-06**（台灣已是 11-07，UTC 還是 11-06——以 UTC 切天的實例） |
| 停用 → 再轉址 | `204` → `410`、`type: /problems/url-deactivated` |

- 抓到的坑：`cp .env.example .env` 會**直接覆蓋**既有的 `.env`（導師跑時刻意跳過）→ README 加註 `first time only: this overwrites an existing .env`。

**設計權衡**

| 優點 | 缺點 |
|------|------|
| 第一個照做的人不會卡住 | 實跑會在 dev DB 留下資料（user 37、已停用的 URL `cq`） |
| 順便看到文件描述的行為真的發生（UTC 切天、410） | 指令改了要重跑；沒有自動化測試守住 README |

**常見誤解**
- ❌ 誤解：指令是從能跑的設定抄來的，所以 README 一定對。
- ✅ 正解：README 的讀者是「從零開始」的人，和寫的人環境不同（已有 `.env`、已有資料）。

**一句話記憶法**
> 沒跑過的指令，就是沒驗證過的主張。

---

## 6. 決策總表

| # | 決策 | 選擇 | 未選與理由 |
|---|---|---|---|
| 1 | 優先讀者 | 面試官（讀得最少） | 開發者／前端／自己：願意多讀，排後面或用連結 |
| 2 | 第一屏 | 一段話＋技術棧、架構圖＋設計決策 | 端點列表（給前端、在 Swagger）；`.env` 說明（給開發者） |
| 3 | API 段落 | 端點表＋怎麼開 Swagger（B） | 只放連結（GitHub 上打不開）；每個端點完整範例（太長、欄位一改就過時） |
| 4 | OpenAPI 規格檔 | 不 commit | commit＋比對測試／GitHub Pages：需要的人能自己跑 app；觸發：有人無法自己跑後端 |
| 5 | open redirect | 「超出範圍」＋B-11 只登記第 2 層（B） | 只寫超出範圍（A）；第 2、3 層都登記（C：第 3 層太複雜，改成升級觸發） |
| 6 | `analysis.md` §7 | 全部對齊現況（A） | 保留為「原始設計」 |
| 7 | 中文版 | `README.zh-TW.md`，兩檔頂端互連 | 不註明「以英文版為準」（學習者要求拿掉） |

---

## 7. 主題關聯圖

```
P3-06 OpenAPI (Swagger only in dev profile) ──► §3 single source: table in README,
P4-03 error contract (type is stable) ──────────►    details in Swagger
                                                          │
P3-02 click stats (UTC) ─────────┐                        ▼
P4-02 compose (.env, --wait) ────┼──► §5 run the README ◄── §2 every claim has evidence
P4-04 soft delete (410) ─────────┘          │
                                            ▼
P2.5-04 @SafeUrl (scheme allowlist) ──► §4 open redirect stance ──► B-11
P4-04 deactivation + cache race ──────────────────────────────────┘
                                            │
                                            ▼
                              P4-06 deploy (trigger to publish the API spec)
```

---

## 8. 建議的下一步

1. **實作（下一個 P-task）：** **P4-06** 部署到雲端 VM（stretch goal）。部署後重看三件事：Swagger／規格檔要不要對外（§3 的觸發條件）、`RateLimitFilter` 的 client IP（前面有 proxy 時）、CORS（有前端時）。
2. **閱讀：** Google 的 *Documentation Style Guide*（語氣與用詞一致）；「Diátaxis」文件框架（tutorial／how-to／reference／explanation 四種文件分開寫）。
3. **思考：**
   - README 沒有測試守住。哪幾句最容易悄悄過時？能不能讓其中一部分由程式產生或由測試比對？
   - 如果目標從「面試」變成「開源給別人用」，優先讀者會換成誰？第一屏要怎麼改？

---

## 附錄：查證紀錄

- **版本：** Spring Boot 3.5.11、springdoc-openapi 2.8.17、Docker Compose v2。
- **導師查證（寫 README 前逐句對照）：** `SecurityConfig`（`permitAll` 只有 `/api/auth/**` 的 POST、轉址 GET、Swagger 路徑、Actuator；其餘 `authenticated()`；`BCryptPasswordEncoder(12)`；`RateLimitFilter` 先於 `JwtAuthenticationFilter`）、
  `application.yaml`（限流三條、`jwt.expiration` 900000、`cache.ttl` 12h、`springdoc.api-docs.enabled: false`、probes `add-additional-paths: true`）、`application-dev.yaml`（springdoc 打開）、
  `docker-compose.yaml`（`${VAR:?}`、port 綁 `127.0.0.1`、沒有 profile）、`GlobalExceptionHandler`（10 個 `/problems/*` type）、`AuthController:79`（`refreshToken` 為 `""`）、
  `UrlService`（`RESERVED`：`error`、`actuator`、`swagger-ui`、`v3`…；回應只有 code 不含完整網址）、`SafeUrlValidator`（`http`/`https` 白名單）、`.github/workflows/ci.yml`（push 到 main 與每個 PR 跑 `./gradlew check`）。
- **實跑：** §5 的 Quick start（導師代跑、學習者看結果）。
- **中文版一致性：** 兩檔標題 26 個、表格列 31、程式碼區塊 14；指令逐行比對只差 `TOKEN` 佔位文字。

---

*此筆記由 Backend Tutor（Socratic Teaching Session）生成。*
