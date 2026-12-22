# 📚 學習筆記：短網址網域除了轉址還要回什麼

> **學習日期：** 2026-12-22
> **涵蓋主題：** B-31＋B-38 — 給瀏覽器看的錯誤頁、`/favicon.ico`、`/robots.txt`
> **學習者程度：** Intermediate（nginx 照新手教）

---

## 目錄
1. [失效的短網址：瀏覽器看網頁，程式看 JSON](#1-失效的短網址瀏覽器看網頁程式看-jsonstep-13)
2. [`/favicon.ico` 與爬蟲](#2-faviconico-與爬蟲step-45)
3. [只有 `smoke.sh` 看得到的設定](#3-只有-smokesh-看得到的設定step-6)
4. [主題關聯圖](#4-主題關聯圖)
5. [建議的下一步](#5-建議的下一步)

---

## 名詞表

| 名詞 | 全名／中文 | 白話定義 | 出現在 |
|------|-----------|---------|--------|
| `Accept` | 請求 header | client 告訴伺服器自己想收哪種格式；瀏覽器開網頁時有 `text/html`，`curl` 預設是 `*/*` | §1 |
| content negotiation | 內容協商 | 同一個網址，依 `Accept` 回不同格式 | §1 |
| `location` | nginx 的路由區塊 | 決定哪些網址套用哪些設定；順序是 `=` 完全相同 → `~` 正規表示式 → 最長的開頭相同 | §1 |
| `error_page` | nginx 指令 | 遇到某個狀態碼時，改送另一個網址路徑的內容 | §1 |
| `proxy_intercept_errors` | nginx 指令 | 後端回的錯誤也交給 `error_page` 處理；預設關閉 | §1 |
| `map` | nginx 對照表 | 從一個變數的內容算出另一個變數 | §1 |
| `internal` | nginx 指令 | 這個 `location` 只有 nginx 自己能用，訪客直接打是 404 | §1 |
| `$upstream_http_…` | nginx 變數 | 後端回應裡的某個 header | §1 |
| favicon | 網站圖示 | 分頁標題旁的小圖示；網頁沒指定時，瀏覽器自己去要 `/favicon.ico` | §2 |
| 爬蟲、`robots.txt` | 見 [P5.5-01 筆記](P5.5-01-abuse-signal-paths.md) | 自動抓網頁的程式；告訴它哪些路徑不要抓的檔案 | §2 |

---

## 1. 失效的短網址：瀏覽器看網頁，程式看 JSON（Step 1–3）

**核心概念**

同一個錯誤，依對方想收的格式給不同的內容，狀態碼不變。

**運作原理**

- 錯誤在哪一層產生，就只有那一層和它外面的層改得到：429 在 `RateLimitFilter` 就回應了，`GlobalExceptionHandler` 碰不到；nginx 在最外面，全部都經過它。
- nginx 只看狀態碼選頁面，不讀 body，所以分不出過期和停用（都是 410）。
- 對方是不是瀏覽器，看 `Accept` header 有沒有 `text/html`；`curl` 預設送 `*/*`。

```
browser            nginx                          app
   │── GET /abc ────►│── GET /abc ─────────────────►│
   │                 │◄── 410 + JSON ───────────────│
   │                 │ error_page → /_err/410.html
   │                 │ 用新路徑再挑一次 location
   │◄── 410 + HTML ──│
```

**實際應用**

```nginx
# 📍 Where: docker/nginx/default.conf（節錄）
map $http_accept $wants_html {      # 對照表：從 Accept 算出「是不是瀏覽器」
  default 0;
  "~*text/html" 1;
}

location ~ ^/[^/]+$ {               # 只有一段的路徑；/api/... 不會進來
    proxy_pass http://app:8080;
    proxy_intercept_errors on;      # app 回的錯誤也要攔，預設是 off
    if ($wants_html) { error_page 410 /_err/410.html; }
}

location /_err/ {
    internal;                       # 訪客直接打是 404
    root /usr/share/nginx/static;
    add_header Cache-Control "no-store" always;                 # always：錯誤狀態碼也要加
    add_header Retry-After $upstream_http_retry_after always;   # 從 app 的回應抄過來
}
```

**設計權衡**

| 做法 | 得到 | 付出 |
|---|---|---|
| nginx 換（採用） | 404、410、429 都涵蓋；HTML 固定，沒有 XSS | app 的 header 全部消失，要自己補；只有 `smoke.sh` 測得到 |
| app 換 | 分得出過期和停用；MockMvc 測得到 | 429 仍是 JSON |

**常見誤解**

- ❌ `error_page` 後面寫的是檔案位置。✅ 是網址路徑，nginx 會用它再挑一次 `location`。忘了寫 `location /_err/` 時，它落到 `location /`，轉給 app，得到狀態碼 404、內容寫著 401 的回應，nginx 不會報錯。
- ❌ `add_header Retry-After always;` 會抄 app 的值。✅ 格式是「名稱 值 `always`」；這樣寫，`always` 被當成值，錯誤回應裡根本沒有這個 header。
- ❌ 錯誤頁不會被快取。✅ 瀏覽器可以存 404 和 410；沒有 `no-store`，昨天 404 的 `/promo` 今天建立了，訪客仍看到舊的 404。

**一句話記憶法**

> 錯誤是誰產生的，就只有它和它外面的人改得了。

---

## 2. `/favicon.ico` 與爬蟲（Step 4–5）

**核心概念**

不是短碼的路徑，也要決定回什麼；「維持現況」可以是決定，但要寫下理由。

**運作原理**

- `/favicon.ico` 原本轉給 app：扣一次轉址額度（符合 `GET /{shortCode}` 的限流規則），再回 401。改由 nginx 直接回 404：`location =` 優先於正規表示式。
- `robots.txt` 是請求，不是門禁。爬蟲拿到 4xx 時可以當成沒有限制，拿到 5xx 時要當成全部不准（RFC 9309 §2.3.1.3、§2.3.1.4）。
- 我們現在回 401（`url`）和 `index.html`（`url-app`），效果已經是「全部允許」，所以不加檔案。

**設計權衡**

| 政策 | 得到 | 付出 |
|---|---|---|
| 全部允許（採用） | 不會擋到任何掃描釣魚連結的程式 | 點擊數包含爬蟲 |
| 全部不准 | 守規矩的爬蟲不算進點擊數 | 守規矩的掃描程式也看不到壞連結；不守規矩的照樣會來 |

**常見誤解**

- ❌ 選了「全部允許」就要有一個檔案。✅ 沒有檔案本來就是全部允許。
- ❌ `Disallow` 能讓網址不出現在搜尋結果。✅ 別的網站有連結的話，Google 仍可能收錄。

**一句話記憶法**

> `robots.txt` 是門口的告示，不是門鎖。

---

## 3. 只有 `smoke.sh` 看得到的設定（Step 6）

**核心概念**

nginx 的設定壞了通常不會報錯，要有會自己變紅的檢查，而且檢查的是內容和 header，不只狀態碼。

**運作原理**

| 弄壞什麼 | 狀態碼 | 抓到的檢查 |
|---|---|---|
| 刪掉 410 的 `error_page` | 仍是 410 | 內容不是 `410.html` |
| `map` 的 `default` 改成 `1` | 仍是 410 | `Content-Type` 不是 `application/problem+json` |
| 刪掉 `no-store` | 仍是 410 | 少了 `cache-control: no-store` |
| 沒有 HTML 檔 | 變成 404 | 狀態碼 |
| `location` 裡加一行 `proxy_set_header Host $host;` | 不變 | **抓不到** |

最後一列最危險：`location` 裡只要自己寫一行 `proxy_set_header`，`server` 層的就全部不沿用。`X-Forwarded-For` 不再被覆蓋，訪客可以偽造 IP 繞過限流。目前只靠 `default.conf` 的註解提醒。

**一句話記憶法**

> 狀態碼對，不代表內容對。

---

## 4. 主題關聯圖

```
P4-03 problem details ──► JSON body (unchanged for API clients)
                               │
P4-06 nginx + X-Forwarded-For ─┼─► B-31 error_page + Accept ──► HTML for browsers
                               │
P4.5-02 redirect rate limit ───┘   (429 page, favicon no longer spends a token)

P5.5-01 abuse signals ──► B-38 allow crawlers ──► no robots.txt file
P4.5-05 smoke.sh ───────► section 10 checks all of the above
```

---

## 5. 建議的下一步

1. **實作（下一個任務）：** B-05 負載測試，之後是檢查點（一次部署 `dev` 上的東西）。部署時先複製 `docker/nginx/static`，再重建 nginx。
2. **閱讀：** nginx 文件的 [location](https://nginx.org/en/docs/http/ngx_http_core_module.html#location) 和 [error_page](https://nginx.org/en/docs/http/ngx_http_core_module.html#error_page)。
3. **思考：** 怎麼寫一個檢查，抓得到「`X-Forwarded-For` 沒有被覆蓋」？

---

## 附錄：查證紀錄

- **版本：** nginx 1.30.8-alpine
- **導師查證：** 臨時容器實測 `if ($wants_html)` 裡的 `error_page`、`proxy_set_header` 的沿用、缺 `location /_err/` 的結果、上表前四種壞法；Spring 的 `@ExceptionHandler(produces = "text/html")` 在 scratchpad 副本可行。RFC 9309 和 Google 的爬蟲文件讀過原文。正式站的 502 由 Cloudflare 換掉是查文件，沒有實測。
- **學習者實測：** 瀏覽器和 `curl` 的 `Accept` 各拿到 HTML 和 JSON；429 帶 `Retry-After: 1`；`/_err/404.html` 直接打是 404；`/favicon.ico` 是 404。

---

*此筆記由 Backend Tutor（Socratic Teaching Session）生成。*
