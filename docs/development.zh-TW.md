# 開發指南

[English](development.md) | **繁體中文**

開發這個專案時會用到的細節。啟動環境、執行 app 和跑測試的方式，請看 [README](../README.zh-TW.md#快速開始docker-compose)。

## Smoke 腳本

`scripts/smoke.sh` 會走一遍主要流程（需要 `curl` 和 `jq`）。它會依序執行下表的步驟並檢查每個狀態碼，一遇到不符的就停止：

```bash
scripts/smoke.sh                        # 預設打 http://127.0.0.1；第一個參數可以換成別的 base URL
```

| 步驟 | 請求 | 預期 |
|---|---|---|
| 1 | `POST /api/auth/register` | `201` |
| 2 | `POST /api/auth/login`（回傳 `accessToken`；refresh token 以 cookie 送回，curl 把它存在 cookie 檔） | `200` |
| 3 | `POST /api/auth/refresh`，帶 cookie（回傳新的 access token 並換掉 cookie；後面的步驟改用新的 access token） | `200` |
| 4 | `POST /api/urls`，帶 `customAlias` | `201` |
| 5 | `GET /{alias}` | `302` |
| 6 | `GET /api/urls/{alias}/stats` | `200` |
| 7 | `DELETE /api/urls/{alias}` | `204` |
| 8 | 再一次 `GET /{alias}` | `410` |
| 9 | `POST /api/auth/logout`，帶 cookie（並清掉它） | `204` |
| 10 | 再拿同一個 token 打 `POST /api/auth/refresh`；cookie 檔已經空了，所以明確送出這個 token | `401` |
| 11 | `POST /api/urls`，不帶 `Authorization` header（匿名；需要 `APP_ANONYMOUS_LINKS_ENABLED=true`，`.env.example` 裡有） | `201` |
| 12 | 用那個回應裡的 code 打 `GET /{shortCode}` | `302` |
| 13 | `GET /login`，帶 `Host: url-app.sanzero.me`（Nginx 交給前端容器，它回前端的 `index.html` 和安全 header：Content-Security-Policy、`nosniff`、HSTS） | `200` |
| 14 | `GET /assets/missing.js`，帶同一個 `Host`（缺的 asset 回 `404` 而不是 `index.html`，而且一樣帶安全 header） | `404` |
| 15 | `GET /.well-known/security.txt`（Nginx 從 `docker/nginx/static/` 直接回：`text/plain; charset=utf-8`，有 `Contact:` 那一行） | `200` |
| 16 | 同一個請求，帶 `Host: url-app.sanzero.me`（也會檢查內容：少了它自己的 `location`，前端會回 `200` 的 `index.html`） | `200` |
| 17 | `GET /`（短網址網域的根目錄轉到 `https://url-app.sanzero.me/`，那裡的頁尾列了檢舉信箱） | `302` |
| 18 | 對停用的連結打 `GET /{alias}`，帶瀏覽器會送的 `Accept: text/html`（Nginx 把 JSON 換成一般人看得懂的網頁，並帶 `Cache-Control: no-store`） | `410` |
| 19 | 同一個請求，不帶那個 header（API client 照舊拿到 `application/problem+json`） | `410` |
| 20 | 在短網址網域打 `GET /favicon.ico`（Nginx 自己回答） | `404` |

第 2、3、9、10 步也會送 `X-CSRF-Protection` header（[原因](../README.zh-TW.md#refresh-token)）。

每次執行都會註冊一個新的 `smoke-<時間戳>-<隨機數>` 帳號和 alias，所以腳本可以重複執行，但有幾點要注意：

- **會留下資料**：帳號和 alias 會留在資料庫裡（刪除連結只是停用），匿名連結也會留著，24 小時內過期。
- **有次數限制**：同一個位址可以跑五次，之後第 1 步會回 `429`，每 4 小時才能再跑一次。這個限制存在記憶體裡，`docker compose restart app` 就能重置；全站 24 小時 50 個新帳號的上限則是從資料庫計算，重啟不會重置。
- **不要對線上版執行**：每跑一次都會在那裡留下一個帳號和兩條連結。

CI 的 `smoke` job 會在每個 pull request 用全新的 Compose 環境跑同一個腳本，所以步驟以腳本為準，不是這張表。

## 重跑壓力測試

目標和結果寫在 [README](../README.zh-TW.md#壓力測試)。

要重跑測試，啟動時請加上 `docker-compose.loadtest.yaml`，它會調高每個 IP 的轉址限流（否則幾乎都會是 `429`）。這個檔案和測試腳本都不可以用在線上版。

```bash
docker compose -f docker-compose.yaml -f docker-compose.loadtest.yaml up -d --build --wait

# 建立一條不指向任何網站的連結，記下 shortCode
curl -s -H 'Content-Type: application/json' \
  -d '{"originalUrl":"https://loadtest.invalid/"}' http://127.0.0.1/api/urls

docker run --rm --network url-shortener_app_network -v "$PWD/loadtest:/loadtest:ro" \
  -e CODE=<shortCode> -e EXPECT=302 -e RATE=500 -e DURATION=75s \
  grafana/k6:2.4.0 run --quiet /loadtest/redirect.js

docker compose up -d --wait    # 恢復原本的限流
```

## 資料庫 migration

Flyway 會在啟動時套用 `backend/src/main/resources/db/migration/`。Migration 只能新增：不要修改已經套用過的 `V*` 檔案，要變更就新增一個版本。

## Git blame

`.git-blame-ignore-revs` 列出大量重新排版的 commit（Spotless 基準線）。如果不排除它們，`git blame` 會被這些 commit 佔滿，看不出每一行真正是由哪個 commit 寫的。

Git **不會**自動讀取這個檔案。這是本機設定，不會隨 clone 帶過去，所以每個 clone 都要執行一次：

```bash
git config blame.ignoreRevsFile .git-blame-ignore-revs
```

GitHub 的 blame 畫面會自動讀取這個檔案，所以只有本機需要這一步。

有些 IDE 外掛自己實作 blame，會忽略這個設定（例如 GitToolBox 的行內 blame）。如果某一行仍然顯示排版的 commit，可以和 CLI 的結果對照，確認是 git 還是 IDE 的問題：

```bash
git blame -L 23,27 backend/src/main/java/com/urlshortener/backend/application/dto/CreateUrlRequest.java
```
