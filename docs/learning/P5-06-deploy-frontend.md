# 📚 學習筆記：部署前端到 url-app.sanzero.me

> **學習日期：** 2026-12-19 – 2026-12-20
> **涵蓋主題：** P5-06——託管方式（Step 1）、`frontend` 容器（Step 2）、前面 nginx 的 server block（Step 3）、CSP 與安全 header（Step 4）、CI 推 `frontend` image（Step 5）、上線（Step 6）、runbook 與監控（Step 7）
> **學習者程度：** Intermediate

---

## 名詞表

本篇第一次出現的專有名詞與縮寫。舊筆記定義過的詞寫「見 [筆記檔名]」。

| 名詞 | 全名／中文 | 白話定義 | 出現在 |
|------|-----------|---------|--------|
| static files | 靜態檔案 | `pnpm build` 在 `frontend/dist/` 產生的 HTML、JS、CSS；沒有伺服器端程式，任何能送檔案的伺服器都能放 | §1 |
| SPA fallback | 單頁應用的後備規則 | 網址找不到對應的檔案（例：`/login`）時改送 `index.html`，由前端決定顯示哪一頁 | §1 |
| CSP | Content-Security-Policy，內容安全政策 | 見 P5-frontend-prerequisites.md；伺服器用 header 宣告這個頁面只准執行哪些來源的程式碼 | §1 |
| Origin CA 憑證 | Cloudflare Origin CA certificate | Cloudflare 簽給 VM 的憑證，只有 Cloudflare 信任；現在那張只寫了 `url.sanzero.me` | §1 |
| A 紀錄 | DNS A record | DNS 裡「名字 → IPv4 位址」的一筆資料 | §1 |
| server block | nginx 的 `server { … }` 區塊 | nginx 設定裡負責一個網站的區塊；nginx 用請求的 `Host` header 比對 `server_name` 決定交給哪一塊 | §1 |
| `try_files` | nginx 指令 | 依序找檔案，全部找不到就用最後一個（`try_files $uri /index.html;` 就是 SPA fallback） | §1 |
| Workers static assets | Cloudflare 的靜態檔託管 | 把資料夾傳給 Cloudflare，由它的邊緣伺服器發送；Cloudflare 現在推薦新專案用它，不再推薦 Pages | §1 |
| wrangler | Cloudflare 的部署 CLI | 讀 `wrangler.jsonc`、把檔案傳上 Cloudflare | §1 |
| `_headers` | Cloudflare 的 header 規則檔 | 純文字的「路徑 → header」規則，放在要上傳的資料夾裡 | §1 |
| API token | — | 呼叫某個服務 API 的金鑰；能部署的 token 等於能換掉所有使用者拿到的 JS | §1 |
| corepack | — | Node 內建、依 `packageManager` 自動裝 pnpm 的工具；Node 25 起官方 image 不再附它 | §2 |
| `node -p` | — | 執行一段 JavaScript 運算式並印出結果 | §2 |
| `$( … )` | command substitution，指令替換 | shell 先執行括號裡的指令，把它印出的文字放回原處 | §2 |
| master／worker | nginx 的兩種行程 | master 讀設定、開 port、開出 worker；worker 處理請求 | §2 |
| `location` 前綴比對 | — | 多個前綴都符合時，nginx 選最長的那個（`/assets/x.js` 交給 `/assets/`，不是 `/`） | §2 |
| Cache-Control | HTTP 回應 header | 告訴瀏覽器和 CDN 這個回應可以存多久、用之前要不要先問伺服器 | §2 |
| content hash | 內容雜湊 | 從檔案內容算出的短字串，放在檔名裡（`index-DwzBq_oj.js`）；內容一改，檔名就變 | §2 |
| `no-cache` | Cache-Control 的值 | 可以存，但每次用之前都要問伺服器有沒有變（沒變回 304） | §2 |
| `immutable` | Cache-Control 的值 | 這個網址的內容永遠不會變，有效期內連問都不用問 | §2 |
| default server | 預設區塊 | Host 對不上任何 `server_name` 時接手的區塊：設定檔裡第一個監聽該 port 的區塊（除非某塊加了 `default_server`） | §3 |
| SAN | Subject Alternative Name | 憑證上列出的主機名稱清單；Full (strict) 下請求的名字不在清單裡就是 526 | §3 |
| `[ … ]` | `test` 指令 | shell 裡做比較的指令（`[ -n "$X" ]`）；`grep` 本身就是指令，不要包進 `[ ]` | §3 |
| directive | 指令 | CSP 裡的一條規則，管一類資源（`script-src` 管 JS、`style-src` 管 CSS、`connect-src` 管 `fetch()`） | §4 |
| `default-src` | — | 沒寫出來的資源類型都套用它；寫了自己那一條的類型就只看那一條 | §4 |
| `'self'` | — | CSP 的來源寫法：和頁面同一個 origin（協定＋主機＋port 全部相同） | §4 |
| inline script／style | — | 直接寫在 HTML 裡的 `<script>…</script>`、`<style>…</style>`、`onerror="…"`、`style="…"`，不是 `src=`／`href=` 指向的檔案 | §4 |
| `'unsafe-inline'` | — | 准許 inline 內容的來源寫法；名字本身就是警告 | §4 |
| hash（`'sha256-…'`） | — | CSP 列出一段 inline 內容的指紋，內容一字不差的那一段才准套用 | §4 |
| nonce | number used once | 每次回應附一個隨機值，帶著這個值的 inline 內容才准套用；要伺服器每次產生 | §4 |
| clickjacking | 點擊劫持 | 惡意網站把頁面放進看不見的 iframe，騙使用者點到按鈕；`frame-ancestors 'none'` 擋住 | §4 |
| HSTS | HTTP Strict Transport Security，HTTP 嚴格傳輸安全 | 用 https 開過一次後，一段時間內這個網域只走 https | §4 |
| `nosniff` | `X-Content-Type-Options: nosniff` | 瀏覽器照 `Content-Type` 處理檔案，不自己猜類型 | §4 |
| `add_header_inherit merge` | nginx 指令（1.29.3 起） | 讓 `location` 的 `add_header` 加在外層的後面，不再整批丟掉外層的 | §4 |
| `curl -D <檔案>` | — | 把回應的 header 寫進檔案；每行以 `\r\n` 結尾 | §4 |
| GHCR | GitHub Container Registry | GitHub 的 image 倉庫；CI 推上去，VM 從這裡拉 | §5 |
| matrix | `strategy.matrix` | 一份 job 定義，用不同的變數各跑一次 | §5 |
| `fail-fast` | matrix 的設定 | 預設 `true`：matrix 裡一條失敗，其餘的被取消 | §5 |
| monorepo | — | 一個 repo 放好幾個元件（這裡是後端和前端） | §5 |
| reusable workflow | 可重用的 workflow | 可以被其他 workflow 呼叫的 workflow，用來收掉重複的 job 步驟 | §5 |
| flaky test | 不穩定的測試 | 程式碼沒變，有時過、有時不過的測試 | §5 |
| `type=gha` | Buildx 的 GitHub Actions 快取 | 把 image 的每一層存進 GitHub Actions 的快取，下次 build 沒變的層直接用 | §5 |
| scope | 快取的名字 | `type=gha` 快取物件的鍵，預設 `buildkit`；同名就互相覆蓋 | §5 |
| actionlint／shellcheck | — | 檢查 GitHub workflow 語法的工具；shellcheck 是它內建、檢查 `run:` 裡 shell 腳本的工具 | §5 |
| 不相容的改動 | breaking change | 舊的用戶端照原本的方式呼叫會壞掉的改動（P5-02：refresh token 不再出現在 body） | §6 |
| CSR | Certificate Signing Request，憑證簽署請求 | 申請憑證時交給 CA 的檔案，裡面有公鑰和名字 | §6 |
| 撤銷 | revoke | 讓 CA 宣告某張憑證不再可信；Cloudflare 撤銷後就不接受 origin 用它 | §6 |
| `--resolve` | curl 選項 | 指定某個名字要連到哪個 IP，不查 DNS；DNS 還沒設好時用來先測 | §6 |
| BCrypt | — | 專門存密碼的雜湊函式，故意算得慢；資料庫裡存的是雜湊，不是密碼 | §6 |

---

## 1. 前端放在哪裡（Step 1）

---

**核心概念**
前端 build 出來只是一包靜態檔案，放哪裡都能跑；選擇的重點是「誰保管檔案、安全 header 能不能在 CI 測、要不要多一把部署用的 secret」。我們選 VM 上的 nginx，並把前端打包成自己的 `frontend` 容器。

**運作原理**
- 選項 1（選這個）的四塊：(a) DNS 加 `url-app` 的 A 紀錄、打開橘色雲朵；(b) Cloudflare 以 Full (strict) 連 VM 時會檢查憑證上的名字，現在那張只有 `url.sanzero.me` → 要再簽一張，否則 526；(c) 前面的 nginx 新增 `server_name url-app.sanzero.me` 的 server block；(d) `dist/` 要進到容器裡。
- 選項 2（Workers）把 (a)(b) 交給 Cloudflare 自動處理，fallback 用 `not_found_handling`，header 用 `_headers`；代價是 GitHub 要存能部署的 API token，header 只能部署後才驗。
- `dist/` 怎麼進容器（1b）：選 B，另開 `frontend` 容器，和 app 一樣由 CI build、用 digest 釘住；前面的 nginx 維持官方 image，只負責轉發。

**實際應用**

```
browser: GET https://url-app.sanzero.me/login
   │  DNS: url-app.sanzero.me -> Cloudflare (orange cloud)
   ▼
Cloudflare ──TLS, checks the cert's name──► VM :443  nginx (official image)
                                              │ Host: url-app.sanzero.me
                        ┌─────────────────────┴───────────────┐
            server_name url-app.sanzero.me       today's server block
            proxy_pass frontend                  proxy_pass app:8080
                        │
                        ▼
            frontend container (nginx + dist/)
            /login: no such file -> index.html
```

**設計權衡**

| 選項 | 接受了什麼 | 結果 |
|------|-----------|------|
| 1 VM 的 nginx | 工作最多：新憑證、server block、`dist/` 怎麼進容器；VM 掛了前端也掛 | ✅ 選：CSP 能讓 CI 的 `smoke` 每個 PR 測；沿用 digest 釘選的部署規則 |
| 2 Cloudflare Workers static assets | GitHub 存一把能換掉所有使用者 JS 的 token；header 部署後才驗得到 | ❌ 業界最常見、改動最少，但和「CSP 要測得到」衝突 |
| 3 Cloudflare Pages | 同 2；Cloudflare 文件寫新專案從 Workers 開始 | ❌ |
| 1b-A 打包進前面的 nginx image | nginx 的安全更新和前端版本綁在一起 | ❌ |
| 1b-B 另開 `frontend` 容器 | 多一個容器、CI 多 build 一個 image | ✅ 選：部署、回滾和 app 一樣 |
| 1b-C `scp` `dist/` 加 bind mount | 上線的檔案沒有 digest、git 沒紀錄 | ❌ |

**常見誤解**
- ❌ 誤解：前端是「另一台伺服器上跑的程式」。
- ✅ 正解：build 完只是一包靜態檔案，後端網址在 build 時就寫進 JS（`.env.production`）；伺服器只負責送檔案、fallback 和 header。
- ❌ 誤解：多一個子網域只要加 DNS。
- ✅ 正解：Full (strict) 下 Cloudflare 會檢查 VM 憑證上的名字；舊憑證沒寫 `url-app` → 526。

**一句話記憶法**
> 前端是一包檔案；選放哪裡，看的是「header 測不測得到、部署要不要多一把鑰匙」。

---

## 2. `frontend` 容器（Step 2）

---

**核心概念**
`frontend/Dockerfile` 分兩段：第一段用 Node build 出 `dist/`，第二段把 `dist/` 放進以 `nginx` 使用者執行的官方 nginx。容器自己的 `nginx.conf` 負責 SPA fallback 和快取規則；compose 的 `frontend` 服務不對外開 port。

**運作原理**
- 層快取：先 `COPY package.json pnpm-lock.yaml`、install，再 `COPY . .`、build。改一行元件只重跑 build；順序反過來，install 也跟著重跑（前一層變了，後面全重跑）。
- `node:26-alpine` 沒有 corepack → `npm install -g "$(node -p 'require("./package.json").packageManager')"`，版本只寫在 `packageManager`。
- 非 root 的 nginx 要改：刪 `user`（只印警告）、`pid` 和五個 `*_temp_path` 改到 `/tmp`（不改就在**啟動時**失敗：`mkdir() "/var/cache/nginx/client_temp" failed (13: Permission denied)`）、不 include `conf.d`。監聽 8080 只是慣例：Docker 讓容器裡的非 root 也能開 80（`ip_unprivileged_port_start=0`）。
- `location /`：`try_files $uri /index.html` → `/login` 拿到 `index.html`。`location /assets/`：`try_files $uri =404` → 不存在的 hash 檔回 404，不回 HTML（否則部署前開著的分頁只看到「MIME type text/html」錯誤）。
- 快取：`/assets/` 檔名帶 hash → 一年＋`immutable`；`index.html`、`theme-init.js`、`favicon.svg` 網址固定 → `no-cache`。`try_files` 轉到 `/index.html` 後回到 `location /`，所以 fallback 也帶 `no-cache`。

**實際應用**

```
frontend/Dockerfile
  FROM node:26-alpine AS build      -> pnpm install, pnpm build -> /workspace/dist
  FROM nginx:1.30-alpine            -> COPY nginx.conf, COPY dist, USER nginx, EXPOSE 8080

GET /login              -> location /         -> index.html, 200, no-cache
GET /assets/index-X.js  -> location /assets/  -> file, 200, max-age=1y immutable
GET /assets/missing.js  -> location /assets/  -> 404
```

**設計權衡**

| 優點 | 缺點 |
|------|------|
| 整個容器不用 root；和前面的 nginx 用同一個官方 image | 多維護一份完整的 `nginx.conf` |
| 檔案和設定在同一個 image，用 digest 釘住 | image 裡的後端網址固定是 `https://url.sanzero.me`（`.env.production`），本機的 `frontend` 容器也一樣 |

**常見誤解**
- ❌ 誤解：非 root 開不了 80，所以要改 8080。
- ✅ 正解：Docker 預設允許（`ip_unprivileged_port_start=0`）；8080 是慣例，不依賴這個預設值。真正擋住啟動的是屬於 root 的暫存目錄。
- ❌ 誤解：SPA fallback 寫一條 `try_files $uri /index.html` 就夠。
- ✅ 正解：`/assets/` 要另外回 404，否則缺檔變成 200＋HTML。

**一句話記憶法**
> 網址會變的檔案存一年，網址不變的每次都問；頁面找不到給 `index.html`，資源找不到給 404。

---

## 3. 前面 nginx 的 `url-app` server block（Step 3）

---

**核心概念**
前面的 nginx 用 `Host` header 分流：`server_name url-app.sanzero.me` 的區塊轉給 `frontend` 容器，其他請求照舊交給 app。新區塊必須排在現有那塊之後，因為對不上任何名字的請求交給第一個區塊。

**運作原理**
- 選擇順序：先找 `server_name` 相符的區塊；都不相符 → default server ＝ **第一個**監聽該 port 的區塊。沒寫 `server_name` 不代表「什麼都收」，只代表名字是空的。
- 新區塊排第一的話（scratchpad 實測）：`url.sanzero.me`、`127.0.0.1`、`localhost` 全部拿到前端的 `index.html`。
- 憑證：Full (strict) 要求 SAN 裡有請求的名字；已簽出的憑證不能追加名字 → 簽一張列 `url` 和 `url-app` 的新憑證取代舊的，兩個區塊 include 同一份 `tls.conf`。
- log：frontend 的回應沒有 `X-Request-ID`，用 `with_ids` 每行都是 `rid=-`，會被誤讀成 app 沒有回應 → 新區塊用自己的 `frontend` 格式（`host=`）。
- nginx 啟動時就要解析得到 `frontend`，否則 `[emerg] host not found in upstream "frontend"` → compose 的 `depends_on: frontend`（`service_started`）。
- 重建 nginx 後馬上送請求可能撲空：`Started` 不代表已經在聽 port。

**實際應用**

```nginx
server {                       # first: default server -> app (url.sanzero.me, 127.0.0.1)
    listen 80;
    ...
}
server {                       # must stay second
    listen 80;
    server_name url-app.sanzero.me;
    include /etc/nginx/server.d/*.conf;        # 443 + the shared certificate in production
    access_log /var/log/nginx/access.log frontend;
    include /etc/nginx/cloudflare-realip.conf;
    location / { proxy_pass http://frontend:8080; }
}
```

```bash
# scripts/smoke.sh, step 7
expect 200 "frontend page" "$BASE/login" -H "Host: url-app.sanzero.me"
grep -q 'id="root"' "$body" || { echo "FAIL ..." >&2; exit 1; }
expect 404 "frontend missing asset" "$BASE/assets/missing.js" -H "Host: url-app.sanzero.me"
```

**設計權衡**

| 選項 | 接受了什麼 | 結果 |
|------|-----------|------|
| 憑證 A：一張新的，列兩個名字 | Step 6 要替換正在用的憑證 | ✅ 選：最小權限、`tls.conf` 不用改 |
| 憑證 B：另簽一張只列 `url-app` | 拆兩個掛載目錄、多一個到期日 | ❌ |
| 憑證 C：`*.sanzero.me` | 金鑰涵蓋所有第一層子網域 | ❌ |

**常見誤解**
- ❌ 誤解：沒寫 `server_name` 的區塊會收下所有對不上的請求。
- ✅ 正解：收下的是**排第一**的區塊；順序決定一切（或明寫 `default_server`）。
- ❌ 誤解：`[ grep -q … ]` 可以檢查 grep 有沒有找到。
- ✅ 正解：`[` 是另一個指令，看不懂裡面的內容就報錯（exit 2）；直接 `grep -q … || …`。
- ❌ 誤解：smoke 用 `-X POST` 測頁面也可以。
- ✅ 正解：瀏覽器開頁面是 GET；靜態檔案對 POST 回 405。

**一句話記憶法**
> 對不上名字的請求交給排第一的區塊——新網站永遠排在後面。

---

## 4. CSP 與安全 header（Step 4）

---

**核心概念**
CSP 是伺服器用 header 告訴瀏覽器「這個頁面只准執行哪些來源的程式碼、只准連到哪裡」。它寫在 `frontend` image 的 `nginx.conf`，跟著程式碼的版本一起部署、一起回滾；另外加 `nosniff` 和 HSTS。

**運作原理**
- `'self'` 比的是整個 origin：`url-app.sanzero.me` 和 `url.sanzero.me` 不同，所以 `connect-src` 要明寫 API 的網址，否則登入的 `fetch` 被擋。
- CSP 也管 CSS：`style-src` 沒寫就用 `default-src`，inline 的 `<style>` 被擋。JavaScript 用 `element.style` 設的樣式（React 的 `style={…}`）不受影響。
- CSP 擋的是**寫進頁面**的程式碼（例：漏掉跳脫時的 `<img onerror="…">`）。被汙染的依賴套件打包進 bundle 就是 `'self'`，照樣執行；`connect-src` 只擋它用 `fetch` 送出資料，改 `location` 擋不住——那一類靠 lockfile、冷卻期、審 install script。
- `frame-ancestors`、`base-uri`、`form-action` 不會退回 `default-src`，沒寫就是不限制。
- nginx：某一層只要有一個 `add_header`，外層的全部不繼承 → `add_header_inherit merge;`；沒有 `always` 的 header 不加在 404。

**實際應用**

```nginx
# 📍 Where: frontend/nginx.conf，server 層
add_header_inherit merge;
add_header Content-Security-Policy "default-src 'self'; style-src 'self' 'unsafe-inline'; connect-src https://url.sanzero.me; base-uri 'none'; form-action 'none'; frame-ancestors 'none'" always;
add_header X-Content-Type-Options "nosniff" always;
add_header Strict-Transport-Security "max-age=31536000" always;
```

```
GET /login              -> Cache-Control: no-cache + 3 security headers
GET /assets/missing.js  -> 404 + 3 security headers (always)
smoke.sh step 7: expect_security_headers after both requests
```

**設計權衡**

| 決策 | 選了 | 接受了什麼 | 否決 |
|------|------|-----------|------|
| CSP 放哪 | A `frontend` image 的 `nginx.conf` | 改 CSP 要重 build、部署；`pnpm dev` 沒有 CSP | B 前面 nginx（回滾 image 不回滾 CSP）、C `<meta>`（不支援 `frame-ancestors`；dev 有 inline script） |
| Base UI 的 `<style>` | 3 `style-src 'unsafe-inline'` | 植入的 `<style>` 能套用；前提是 `img-src`、`font-src`、`connect-src` 不放寬 | 1／1b `CSPProvider disableStyleElements`（依賴內部名稱或改生成檔；擋住的東西用現成 class 也做得到）、2 hash、4 不處理 |
| 其他 header | `nosniff`、HSTS 一年 | https 壞掉時開過的人無法略過警告 | `Referrer-Policy`（預設值已夠）、`X-Frame-Options`（已被 `frame-ancestors` 涵蓋）、`Permissions-Policy`、COOP（B-07 再談） |

**常見誤解**
- ❌ 誤解：同在 `sanzero.me` 底下就算 `'self'`。
- ✅ 正解：`'self'` 是同一個 origin，主機名稱要完全相同。
- ❌ 誤解：CSP 只管 JavaScript。
- ✅ 正解：CSS、字型、圖片、`fetch`、表單、iframe 都管；inline `<style>` 預設也擋。
- ❌ 誤解：不准 inline style，攻擊者就排不出假畫面。
- ✅ 正解：CSP 不管 `class`；我們 CSS 檔裡現成的 Tailwind class 就夠疊出一層假畫面。嚴格要用在擋得住東西的地方（`script-src`）。
- ❌ 誤解：server 層寫了 `add_header`，每個回應都有。
- ✅ 正解：`location` 有自己的 `add_header` 時外層的全部消失；404 還要 `always`。

**一句話記憶法**
> CSP 跟著程式碼走；嚴格要花在擋得住東西的地方——script 從嚴，style 看它多擋了什麼。

---

## 5. CI 推 `frontend` image（Step 5）

---

**核心概念**
`ci.yml` 另開一個 `frontend-image` job，只在 push 到 `main`、而且 `frontend` 和 `smoke` 都通過時，build arm64 的 `frontend` image 推上 GHCR，並在 Summary 印出部署要用的 `image: …:sha-…@sha256:…` 那行。

**運作原理**
- job 之間預設平行：一個 job 失敗不會停掉別的，只有 `needs` 列出的才會被等。舊的 `needs: [test, smoke]` 不等 `frontend`，而 Dockerfile 只跑 `pnpm build`，所以 Vitest 沒過的程式碼照樣會被推上去。
- 每個 image 只等真正測到它的 job：`frontend` 測程式碼，`smoke` 實際 build 並啟動容器、驗證 fallback 和安全 header；後端的 `test` 跟這個 image 無關。
- 另開 job，不塞進 `image` job：塞在一起時 `needs` 是兩邊的聯集，前端出錯會擋住後端部署；app 推了、前端才失敗就變成推一半。
- `type=gha` 快取有名字（scope），預設 `buildkit`。兩個 image 同名會互相覆蓋，不報錯，只是 build 變慢 → 前端用 `scope=frontend`。

**實際應用**

```
push to main
   ├─ test ─────────┐
   ├─ smoke ────────┼──► image           -> ghcr.io/san-zero/url-shortener:sha-xxxxxxx
   └─ frontend ─────┴──► frontend-image  -> ghcr.io/san-zero/url-shortener-frontend:sha-xxxxxxx
                         (needs: frontend, smoke; cache scope=frontend)
```

```yaml
# 📍 Where: .github/workflows/ci.yml，frontend-image job（只列和 image job 不同的地方）
needs: [frontend, smoke]
images: ghcr.io/san-zero/url-shortener-frontend
context: ./frontend
cache-from: type=gha,scope=frontend
cache-to: type=gha,mode=max,scope=frontend
```

**設計權衡**

| 決策 | 選了 | 接受了什麼 | 否決 |
|------|------|-----------|------|
| 在哪 build | 2 另開 `frontend-image` job | 約 40 行和 `image` job 重複；Summary 兩段 | 1 加進 `image` job（失敗互相牽連）、3 matrix（共用 `needs`，`fail-fast` 互相取消）、4 另開 workflow（等不到測試） |
| 等哪些 job | B `[frontend, smoke]` | 後端測試沒過時前端 image 照推（部署是手動換 digest） | A 只等 `frontend`（沒驗 image 本身）、C 加 `test`（後端 flaky test 擋前端） |

升級觸發：出現第三個 image 時，把重複的步驟抽成 reusable workflow。

**常見誤解**
- ❌ 誤解：`smoke` 會 build 前端，所以前端測試失敗就推不上去。
- ✅ 正解：`smoke` 的 Dockerfile 只跑 `pnpm build`；Vitest 只在 `frontend` job。沒列進 `needs` 的 job 就不會被等。
- ❌ 誤解：job 名字不同，快取就各存各的。
- ✅ 正解：快取看 scope，預設都是 `buildkit`；同名互相覆蓋，CI 照綠，只是變慢。

**一句話記憶法**
> 每個 image 只等測它的 job、只用自己名字的快取——失敗不牽連，快取不互蓋。

---

## 6. 上線（Step 6）

---

**核心概念**
上線的每一步都要讓 `url.sanzero.me` 保持可用：先換憑證（舊設定、新憑證），再一次把 compose、nginx 設定和 `frontend` image 一起放上 VM，最後才加 DNS，讓使用者看得到 `url-app`。

**運作原理**
- `proxy_pass http://frontend:8080` 的名字在 nginx **啟動時**解析。`frontend` 不存在 → `[emerg] host not found` → 整個 nginx 起不來，連 `url.sanzero.me` 一起掛。所以 VM 上先 `up -d --wait frontend`，再 `nginx -t`，最後才重建 nginx。
- `docker-compose.prod.yaml` 的 `frontend` 用 `!reset null` 清掉 build 和 image：`versions.yaml` 沒有 `frontend` 那行時 compose 拒絕啟動，不會去找本機的 `:dev`。
- 兩個 PR：程式碼 PR（產生 image 和 digest）→ 部署 PR（只改 `versions.yaml`）。digest 在 image 推上去之前不存在，所以不能合成一個。
- 換憑證：新憑證先在 VM 上用 `s_client` 確認 nginx 真的在用，再從外面確認 Cloudflare 接受，最後才撤銷舊的。順序反了，撤銷的瞬間就是 526。
- 在子目錄跑 `docker compose`：compose 往上找到 `docker-compose.yaml`，但 `.env` 的 `COMPOSE_FILE` 沒套用，只用 base 檔。`nginx -t` 照樣 successful，但根本沒檢查到 TLS。
- 驗收先看提示字元：同一段指令在筆電和 VM 上跑，結果完全不同。

**實際應用**

```
6-1 prod.yaml: frontend build/image !reset null      (repo)
6-2 PR #43 code -> main -> image + frontend-image     (sha-2cef2e2 + digests)
6-3 new Origin CA cert (url, url-app) -> VM -> s_client -> readyz -> revoke old
6-4 PR #44 versions.yaml -> scp compose + nginx conf
    VM: pull app frontend -> up frontend -> nginx -t -> up -> recreate nginx
    VM: curl --resolve url-app.sanzero.me:443:127.0.0.1 -> 200 + 3 headers
6-5 DNS A url-app (Proxied) -> dig shows Cloudflare IPs -> 200 / 301 / headers
6-6 Chrome: no "Refused", CORS preflight, __Host- cookie, F5 keeps login
```

```bash
# 忘記密碼（沒有重設功能、註冊關著）：先把新密碼存進密碼管理器
docker run --rm -it httpd:2.4-alpine htpasswd -nBC 12 ""   # 去掉開頭的 ":"
# VM，~/url-shortener：docker compose exec postgres sh -c 'psql -U "$POSTGRES_USER" -d "$POSTGRES_DB"'
# BEGIN;
# UPDATE users SET password_hash = '$2y$12$…'
#   WHERE email = lower('…') AND password_hash NOT LIKE '!disabled%'   -- 不要順手解鎖被停用的帳號
#   RETURNING id, email;      -- 剛好 1 列 → COMMIT；其他 → ROLLBACK
# 還原到重設之前的時間點時，舊雜湊會回來 → 還原後重做一次
```

**設計權衡**

| 做法 | 接受了什麼 |
|------|-----------|
| 先換憑證、再部署、最後 DNS | 步驟多、要跑好幾次驗證；換來每一步 `url.sanzero.me` 都不中斷，出錯時只退一步 |
| 撤銷舊憑證提前到 6-3 結尾 | 撤銷後沒有舊憑證可退；所以撤銷前一定先從外面確認新憑證被接受 |
| 這次部署一併帶上 B-04、P5-01、P5-02 | 一次換很多東西；但前端沒有 P5-01（CORS）和 P5-02（cookie）就不能用 |

**常見誤解**
- ❌ 誤解：只上新的 `default.conf`，`frontend` 還不在，壞的只有 `url-app`。
- ✅ 正解：名字在啟動時解析，解析失敗整個 nginx 退出，所有網站都掛。
- ❌ 誤解：`nginx -t` 通過就代表設定沒問題。
- ✅ 正解：要看它檢查的是哪一份設定；在子目錄跑時連 TLS 都沒掛進去。
- ❌ 誤解：`readyz` 回 UP 就代表換上了新憑證。
- ✅ 正解：舊憑證也有 `url.sanzero.me`，分不出來；要用 `s_client` 看名字清單。

**一句話記憶法**
> 先讓新東西存在，再讓別人依賴它，最後才讓使用者看到它——每一步都先看提示字元。

---

## 7. runbook 與監控（Step 7）

---

**核心概念**
這次上線學到的順序和地雷，寫進 `docs/deploy.md` 和 `docs/deploy.zh-TW.md`；再加一個從外部檢查前端的監控，因為 `/readyz` 看不到前端那條路。

**運作原理**
- 前端在 nginx 前面另有一條路（`url-app` 的 server block → `frontend` 容器）。這條路斷了，`/readyz` 照樣回 200。
- frontend 容器停掉時，nginx 會一直等舊的位址到逾時，不會立刻回 502（導師在本機實測：5 秒內沒有回應）。UptimeRobot 等不到回應，一樣算 Down。
- runbook 寫的是「出事時照著做」的事：每個 compose 指令都在 `~/url-shortener` 跑、轉發的服務先啟動再跑 `nginx -t`、先換憑證再撤銷、app 不能退到 `sha-2cef2e2` 之前。

**設計權衡**

| 決策 | 選了 | 接受了什麼 | 否決 |
|------|------|-----------|------|
| 前端監控 | 1 UptimeRobot `HEAD https://url-app.sanzero.me/` 每 5 分鐘 | VM 掛掉時收到兩封信 | 2 只靠 `/readyz`（前端那條路的四種故障都要等使用者回報） |
| 忘記密碼 | 2 不寫進 runbook，查本筆記 §6 | 還原演練照 runbook 做，不會想到翻筆記 | 1 runbook 一節（導師推薦）、3 email 重設功能（另一個任務的規模） |

**常見誤解**
- ❌ 誤解：`/readyz` 綠的，整個網站就是好的。
- ✅ 正解：`/readyz` 只走 `url.sanzero.me` → app 那條路；每個使用者會打開的主機名稱都要有自己的外部檢查。

**一句話記憶法**
> 一個網址一個監控；出過一次錯的順序，寫進出事時會打開的那份文件。

---

## 8. 主題關聯圖

```mermaid
flowchart LR
    P501["P5-01 CORS<br/>allow url-app origin"] --> S6
    P502["P5-02 refresh cookie<br/>__Host-, CSRF header"] --> S6
    P505["P5-05 / P5-05a<br/>pages and look"] --> S2
    S1["Step 1 hosting:<br/>VM nginx + frontend container"] --> S2["Step 2 frontend image<br/>non-root nginx, SPA fallback, cache"]
    S2 --> S3["Step 3 url-app server block<br/>first block = default"]
    S2 --> S4["Step 4 CSP + nosniff + HSTS<br/>in the frontend image"]
    S3 --> S5
    S4 --> S5["Step 5 CI frontend-image<br/>needs frontend + smoke"]
    S5 --> S6["Step 6 go live:<br/>cert, deploy, DNS, Chrome"]
    S6 --> S7["Step 7 runbook + monitor"]
    S6 --> P507["P5-07 turn on<br/>anonymous links"]
```

---

## 9. 建議的下一步

1. **實作（下一個 P-task）：** P5-07——在正式站打開 B-19 的匿名連結。前端已經上線，沒登入時的首頁表單現在會被正式站回 401。
2. **閱讀：** MDN〈Content Security Policy (CSP)〉；Cloudflare 文件〈Origin CA certificates〉。
3. **思考：** 前端和 app 是分開部署的兩個 image。如果有一天 API 做了不相容的改動，要怎麼安排兩邊的部署順序，才不會有一段時間前端呼叫到它不認得的 API？

---

## 附錄：查證紀錄

- **版本：** nginx 1.30.8／1.30.9（alpine）、Node 26、pnpm 12.28.0、Spring Security 7.1.3（`BCryptPasswordEncoder(12)`）、Docker Buildx `type=gha` 快取。
- **導師查證：**
  - scratchpad：nginx server 選擇順序（四種 Host 全進第一塊）、非 root nginx 的暫存目錄、`add_header` 繼承（1.30.9）、`docker-compose.prod.yaml` 缺少 `frontend` image 時的錯誤訊息。
  - scratchpad：`htpasswd -nBC 12` 產生的 `$2y$` 雜湊，`BCryptPasswordEncoder(12).matches` 正確密碼 `true`、錯誤密碼 `false`。
  - 本機 stack：`HEAD /`（Host `url-app`）200；frontend 停掉時 5 秒內 `000`、`/readyz` 照樣 200（實驗後已重新啟動 frontend）。
  - 文件：Docker〈GitHub Actions cache〉（scope 預設 `buildkit`，多個 image 會互相覆蓋）；Cloudflare Origin CA（Full (strict) 要求名字相符，否則 526；已簽出的憑證不能追加名字）。
- **學習者實測（正式站，2026-12-20）：** PR #43（`2cef2e2`）五個 job 全綠；新憑證 SAN `url-app`＋`url`、到期 2041-12-16，`s_client` 確認 nginx 換上新憑證後才撤銷舊的；PR #44（`7ad1220`）部署後 app、frontend 都是 `sha-2cef2e2`，postgres／redis 沒動；runbook 第 5 步四項全過；`url-app` 經 Cloudflare：200、http → 301、三個 header；Chrome 七項（無 `Refused`、CORS preflight、`__Host-` cookie、F5 保持登入、建立＋選單、轉址＋統計、停用＋登出）全部如預期；UptimeRobot `url-shortener frontend` 綠。

---

*此筆記由 Backend Tutor（Socratic Teaching Session）生成。*
