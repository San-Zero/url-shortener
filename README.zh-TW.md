# URL Shortener

[English](README.md) | **繁體中文**

**線上版：** <https://url.sanzero.me>——試試 `curl -s -o /dev/null -w '%{http_code} %{redirect_url}\n' https://url.sanzero.me/hello`。到 <https://url-app.sanzero.me> 就能建立短網址：不用帳號的 24 小時內過期；註冊之後可以保留更久、自訂 alias、看點擊數。想試 API 又不影響線上版，請照[快速開始](#快速開始docker-compose)在本機跑。要檢舉被拿來釣魚或散布惡意軟體的短網址，見[檢舉濫用與回報漏洞](#檢舉濫用與回報漏洞)。

一個用 **Java 21 / Spring Boot 4.1** 寫的短網址後端，目的是完整練習後端工程：由測試守住的六角架構、以 PostgreSQL 為資料正本並在轉址前加一層 Redis 快取、JWT 認證、依 IP 限流、非同步點擊統計，以及穩定的 RFC 9457 錯誤格式。每個 pull request 都會在 CI 跑單元測試、slice 測試、Testcontainers 整合測試與格式檢查，再對完整的 Compose stack 跑一遍主要流程。

**技術棧：** Java 21 · Spring Boot 4.1（Web、Security、Data JPA、Data Redis、Validation、Actuator）· PostgreSQL 16 + Flyway · Redis 7 · jjwt · Bucket4j · springdoc-openapi · JUnit 5、Mockito、Testcontainers、ArchUnit · Gradle（Kotlin DSL）、Spotless · Docker Compose · Nginx · GitHub Actions · AWS EC2 · Cloudflare

## 功能

- **短網址**：把 `http`/`https` 長網址轉成 Base62 的 short code——登入後建立，或在伺服器允許時匿名建立。
- **匿名連結**：預設關閉（`app.anonymous-links.enabled`），線上版有開啟。沒帶 `Authorization` header 的請求（token 無效或過期是 `401`，絕不會被當成匿名）建立的連結最多 24 小時就過期，也不能自訂 alias。它沒有擁有者，所以沒有人能透過 API 看它的統計或停用它。全站任何 24 小時內最多建立 120 條匿名連結。
- **自訂 alias**：登入的使用者可以自己取一個 alias；系統產生的 short code 仍然可以用。
- **轉址**：任何人打開 `/{code}`（short code 或 alias 皆可）都會收到 `302`，轉到原始網址。
- **帳號**：用 email 和密碼註冊、登入；呼叫 API 時帶上 15 分鐘有效的 JWT access token，並可用放在 `HttpOnly` cookie 裡的 refresh token 換新，最多 7 天不必重新輸入密碼。登出會結束該次登入。
- **點擊統計**：擁有者可以看到總點擊數，以及近 7 天每天的點擊數（以 UTC 切天）。
- **到期**：連結可以設定 `expiresAt`（最多 1 年後；登入的使用者不填就永不過期）；過期後轉址回 `410 Gone`。
- **停用**：擁有者可以停用連結；之後轉址回 `410 Gone`，但點擊紀錄和 code 都會保留。
- **限流**：依 IP 限制建立連結、登入、註冊、換新 token 和登出的頻率（超過回 `429` 並附 `Retry-After`）；匿名建立有自己的、更嚴格的限制。查統計、列出連結、停用連結則依帳號限制。
- **帳號的上限**：每個帳號在任何 24 小時內最多建立 10 條連結；同一個 IP（IPv6 以 /64 計）可以註冊 5 個帳號，之後每 4 小時 1 個；全站任何 24 小時內大約只收 50 個新帳號（[為什麼要有全站上限](#新帳號的上限)）。

## 架構

```mermaid
%%{init: {"flowchart": {"wrappingWidth": 480}}}%%
flowchart TB
    client(["Client"]) --> nginx["nginx<br/>reverse proxy · sets X-Forwarded-For"]
    nginx --> filters

    subgraph boot["Spring Boot app"]
        filters["Filters<br/>RequestId → RateLimit → JwtAuthentication"]
        rest["interfaces<br/>REST controllers · GlobalExceptionHandler (RFC 9457)"]
        services["application<br/>AuthService · UrlService · UserService<br/>AnalyticsService · ClickService (@Async)"]
        domain["domain<br/>models: Url · User · ClickEvent · RefreshToken<br/>ports: repositories · UrlCache<br/>AccessTokenIssuer · AnonymousLinkQuota"]
        adapters["infrastructure<br/>JPA adapters · RedisCacheService<br/>JwtTokenProvider · InMemoryAnonymousLinkQuota"]
        filters --> rest --> services -->|"calls ports"| domain
        adapters -.->|"implements ports"| domain
    end

    adapters --> pg[("PostgreSQL 16<br/>schema by Flyway")]
    adapters --> redis[("Redis 7")]

    classDef edge fill:#fde68a,stroke:#b45309,color:#1f2937
    classDef service fill:#bfdbfe,stroke:#1d4ed8,color:#1f2937
    classDef core fill:#fecaca,stroke:#b91c1c,color:#1f2937
    classDef data fill:#bbf7d0,stroke:#15803d,color:#1f2937
    class nginx edge
    class filters,rest,services,adapters service
    class domain core
    class pg,redis data
```

實線是請求經過的路；虛線表示是 `infrastructure` 依賴 domain，不是反過來。交易邊界在 `application`，它只透過 port 使用 adapter。

依賴方向是一個測試，不只是慣例：`ArchitectureTest`（ArchUnit）在 domain 依賴 Spring 或任何外層、或 `application` 依賴 `infrastructure` 時，會讓建置失敗。

## 關鍵設計決策

| 決策 | 理由 | 接受的代價 |
|---|---|---|
| Short code ＝ 用 `nextval` 預先保留的 ID 做 Base62 編碼 | code 最短；跨 instance 不碰撞、無競態；只要一次 INSERT | 連續的 code 可以被列舉（[細節](#short-code-產生方式)） |
| 轉址用 `302`，不用 `301` | 瀏覽器不會快取 302，每次點擊都會到伺服器，才能逐次統計 | 每次點擊都要一個請求——靠 Redis 快取壓低成本 |
| Redis cache-aside；停用時在 DB commit **之後**才清快取 | 轉址以讀為主；DB 仍是資料正本 | 一個很窄的競態可能讓已停用的連結在快取裡多留最多 12 小時；再 `DELETE` 一次即可修復 |
| 軟刪除（`is_active = false`） | 點擊紀錄保得住，退役的 code 也不會交給別人 | 每條讀取路徑都必須檢查 `is_active`；資料列永遠不刪 |
| 點擊用 `@Async` 盡力記錄 | 轉址不必等 INSERT | 佇列滿了會丟棄點擊，重啟時佇列中的點擊會遺失 |
| 查統計有兩種限制：每個帳號的次數，以及全站同時最多 2 個 | 這是最慢的查詢，而且和轉址共用連線池。前者讓一個帳號不會擠掉其他人，後者替轉址留下可用的連線 | 忙碌時使用者可能收到 `503`，要再試一次 |
| 前面放 Nginx；app 只相信私有網段直接連進來時帶的 `X-Forwarded-For` | 只有一個入口；在 proxy 後面仍能依 client 限流，其他人偽造的 header 會被忽略 | 經過 Cloudflare 時，Nginx 要手動維護 Cloudflare 的 IP 範圍清單（[細節](#proxy-後面的-client-ip)） |
| Refresh token 是亂數，PostgreSQL 只存 SHA-256 hash，每次使用都輪替 | 不必多一個資料庫就能作廢登入；用過的 token 又出現代表被偷，該次登入整個作廢（[細節](#refresh-token)） | 過期的列要靠排程清；同時換新兩次的 client 會被登出 |
| 錯誤採 RFC 9457 `application/problem+json`，並有穩定的 `type` | client 依 `type` 分辨錯誤，不必解析訊息文字 | 改 `type` 的名字就是 breaking change |
| image 由 CI 在 ARM 機器上 build，依 commit 的 tag 加上 digest（`sha-…@sha256:…`）部署 | VM 上跑的一定是 CI 從測過的 commit build 出來的那個 image，tag 被重新推送也換不掉；退版只要改 `docker-compose.versions.yaml` 的一行，它的 git 歷史就是部署紀錄 | 每次部署都會重啟唯一的 instance（短暫中斷） |

## 部署

線上服務跑在一台 AWS EC2（`t4g.small`、ARM、Docker Compose）上，前面是 Cloudflare。實線是請求，虛線是部署和備份：

```mermaid
%%{init: {"flowchart": {"wrappingWidth": 480}}}%%
flowchart TB
    user(["Browser / curl"]) -->|HTTPS| cf["Cloudflare<br/>TLS · DDoS protection"]
    cf -->|"HTTPS · Full (strict)"| nginx

    subgraph vm["AWS EC2"]
        nginx["nginx<br/>real client IP · routes by host"]
        nginx -->|url-app.sanzero.me| fe["Frontend<br/>React, static files"]
        nginx -->|url.sanzero.me| app["Spring Boot API"]
        app --> pg[("PostgreSQL")]
        app --> redis[("Redis")]
    end

    pg -.->|"backups + WAL"| r2[("Cloudflare R2")]
    ci["GitHub Actions"] -.->|"push images"| ghcr[("GHCR")]
    ghcr -.->|"manual deploy"| vm

    classDef edge fill:#fde68a,stroke:#b45309,color:#1f2937
    classDef service fill:#bfdbfe,stroke:#1d4ed8,color:#1f2937
    classDef data fill:#bbf7d0,stroke:#15803d,color:#1f2937
    classDef delivery fill:#e9d5ff,stroke:#7e22ce,color:#1f2937
    class cf,nginx edge
    class fe,app service
    class pg,redis,r2 data
    class ci,ghcr delivery
```

- 瀏覽器的 TLS 由 Cloudflare 處理；機器的防火牆只讓 Cloudflare 的 IP 範圍連 443，所以沒有人能繞過它。
- nginx 只有在連線真的來自 Cloudflare 時，才採用 Cloudflare header 裡的 client IP，再把這一個可信的值交給 app（[細節](#proxy-後面的-client-ip)）。
- 告警以 email 送到維運者手上：UptimeRobot 從外面檢查兩個網域；機器向 Healthchecks.io 回報備份、WAL 歸檔和磁碟空間，另外用兩個獨立的 check 回報短時間內大量出現的連結和帳號，以及任一網域或最近連結的目的地被 Google Safe Browsing 標記（[監控](docs/deploy.zh-TW.md#監控和告警)）。
- merge 進 `main` 會 build arm64 的 image，以 commit 為 tag 推到 GHCR；部署是一個 pull request，在 `docker-compose.versions.yaml` 裡釘住那個 tag 和它的 digest。

部署、退版與維運步驟：[`docs/deploy.zh-TW.md`](docs/deploy.zh-TW.md)。

## 快速開始（Docker Compose）

需要 Docker 與 Compose v2。

```bash
cp .env.example .env    # 只有第一次：會覆蓋既有的 .env
# 編輯 .env：設定 DB_NAME、DB_USER、DB_PASSWORD，
# 並把 JWT_SECRET 設成這個指令的輸出：openssl rand -base64 32
docker compose up -d --build --wait
curl -fsS http://127.0.0.1/readyz
```

`DB_*` 和 `JWT_SECRET` 沒設定時，Compose 會拒絕啟動（空的 `JWT_SECRET=` 也算沒設定）。請求經過 `127.0.0.1:80` 的 Nginx；app 自己的 port 不對外，Actuator 的 `8081` 也不對外。所有對外的 port 都只綁 `127.0.0.1`。

用 smoke 腳本走一遍主要流程（需要 `curl` 和 `jq`）。它會依序執行下表的每一步、檢查每個狀態碼，遇到第一個不符的就停下來：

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

第 2、3、9、10 步也會送 `X-CSRF-Protection` header（[原因](#refresh-token)）。

每次執行都會註冊一個新的 `smoke-<時間戳>-<隨機數>` 帳號和 alias，所以可以重複執行；兩者都會留在資料庫裡（刪除連結只是停用），匿名連結也會留著，24 小時內過期。同一個位址可以跑五次；之後第 1 步會回 `429`，每 4 小時才能再跑一次。這個限制存在記憶體裡，`docker compose restart app` 會把它清空。全站 24 小時 50 個新帳號的上限是從資料庫數的，重啟不會重置。不要拿它打線上版：每跑一次都會在那裡留下一個帳號和兩條連結。CI 在每個 pull request 都會對一套全新的 Compose stack 跑同一個腳本（`smoke` job），所以以腳本為準，不是這張表。

## 本機開發

需要 JDK 21 和正在執行的 Docker daemon。

```bash
cp .env.example .env                    # 只做一次；照上面填好值
docker compose up -d postgres redis     # 只啟動依賴的服務
cd backend
set -a; source ../.env; set +a          # Spring 不會自己讀 .env
./gradlew bootRun                                          # JSON log
./gradlew bootRun --args='--spring.profiles.active=dev'    # 純文字 log、SQL log、Swagger UI
```

`bootRun` 聽 `localhost:8080`。Compose 那一組可以同時開著：它的 `app` 不對外發布 port，只能經過 port 80 的 Nginx 連到。

### 測試與檢查

```bash
cd backend
./gradlew test             # 單元、slice、整合測試
./gradlew check            # 測試 + Spotless 格式檢查（CI 的 test job 跑的就是這個）
./gradlew spotlessApply    # 自動排版
```

整合測試用 Testcontainers 自己啟動 PostgreSQL 和 Redis，所以需要 Docker，但不需要 `.env`，也不需要 Compose。

### 壓力測試

目標是每秒 500 個請求時，轉址的 p99 低於 50 ms。[k6](https://grafana.com/docs/k6/latest/) 從 Nginx 入口送出請求；至少 99.9% 的回應是預期的狀態碼，而且沒有任何請求被跳過，才算通過。每次跑 75 秒，因為時間太短會漏掉下面說的問題。

| 請求 | 每個請求要做的事 | p99 | 結果 |
|------|------------------|-----|------|
| 已快取的連結（`302`） | 讀 1 次 Redis | 1.96 ms | 通過 |
| 不存在的 code（`404`） | 讀 1 次 Redis、2 次 `SELECT` | 2.84 ms | 通過 |
| 已停用的連結（`410`） | 讀 1 次 Redis、1 次 `SELECT` | 2.32 ms | 通過 |

- **找到的問題**：Nginx 原本每個請求都對 app 開一條新連線。連線關閉後，本機的 port 還要占用 60 秒，所以每秒 500 個請求不到一分鐘就用完 28,232 個 port，75 秒的測試有 7% 回 `502`。改用 `upstream` 區塊讓連線保持開啟、重複使用之後，降到 0。
- **超過目標的流量**：在 12 秒的測試裡，三種請求到每秒 4,000 個都還通過。以已快取的連結來說，這時 app、Nginx、Redis 合計約用 2 個 CPU 核心。
- **重啟之後**，前 5 秒比較慢（p99 約 500 ms），因為 JVM 還在暖機；接下來的 5 秒就回到約 2 ms。
- **這些數字的限制**：2026 年 12 月在一台 20 核心的開發機上量的，k6 也在同一台，而且資料庫是健康的。正式站的機器比較小，沒有做過壓力測試。每秒 500 個請求是假設的流量，不是量出來的。

要重跑的話，啟動時加上 `docker-compose.loadtest.yaml`，它會調高每個 IP 的轉址限流（不然幾乎都是 `429`）。這個檔案和腳本都不可以用在正式站。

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

### 資料庫 migration

Flyway 在啟動時套用 `backend/src/main/resources/db/migration/`。Migration 只能往後加：已經套用過的 `V*` 檔案絕對不要改，要改就新增一個版本。

### Git blame

`.git-blame-ignore-revs` 列出大量重新排版的 commit（Spotless 基準線）。沒有它，`git blame` 會被這些 commit 佔滿，看不到每一行真正是哪個 commit 寫的。

Git **不會**自動讀這個檔案。它是本機設定，不會跟著 clone 走——每個 clone 執行一次：

```bash
git config blame.ignoreRevsFile .git-blame-ignore-revs
```

GitHub 的 blame 畫面會自己讀這個檔案，所以只有本機需要這一步。

有些 IDE 外掛自己實作 blame，會忽略這個設定（GitToolBox 的行內 blame 就是一例）。如果某一行還是顯示排版的 commit，用 CLI 對照，看是 git 還是 IDE 的問題：

```bash
git blame -L 23,27 backend/src/main/java/com/urlshortener/backend/application/dto/CreateUrlRequest.java
```

## API 概覽

| Method | Path | 認證 | 成功 | 用途 |
|---|---|---|---|---|
| `POST` | `/api/auth/register` | — | `201` | 建立帳號（有限流，也有全站上限）；註冊關閉時回 `403` |
| `POST` | `/api/auth/login` | — | `200` | 取得 15 分鐘有效的 access token；refresh token 以 `HttpOnly` cookie 送回（有限流） |
| `POST` | `/api/auth/refresh` | — | `200` | 用 refresh token cookie 換新的 access token 和新的 cookie；舊 token 從此失效，再拿出來用會結束該次登入（有限流） |
| `POST` | `/api/auth/logout` | — | `204` | 結束 cookie 所屬的那次登入並清掉 cookie；沒帶 cookie、不存在或已作廢的 token 也回 `204`（有限流） |
| `POST` | `/api/urls` | Bearer，可省略 | `201` | 建立短網址；可選 `customAlias`（限登入）與 `expiresAt`（最多 1 年後；匿名連結最多 24 小時就過期，`expiresAt` 更晚會被縮短到 24 小時）。不帶 token 只在匿名建立開啟時可用（有限流；每個帳號在任何 24 小時內最多 10 條） |
| `GET` | `/api/urls` | Bearer | `200` | 列出自己的短網址，停用與過期的也列：`?page=0&size=20&sort=created&direction=desc`（都可省略，寫的是預設值；`size` 1–100）。回 `{items, page, size, total, totalPages}`；超過最後一頁回 `200` 和空的 `items`（依帳號限流，和 `DELETE` 共用額度） |
| `GET` | `/{code}` | — | `302` | 依 short code 或 alias 轉址；過期或停用後回 `410`。瀏覽器（`Accept: text/html`）遇到 `404`、`410`、`429` 時看到的是網頁，不是 JSON |
| `GET` | `/api/urls/{code}/stats` | Bearer，限擁有者 | `200` | 總點擊數，以及近 7 天每天的點擊數（UTC）（依帳號限流；已經有 2 個統計查詢在跑時回 `503`） |
| `DELETE` | `/api/urls/{code}` | Bearer，限擁有者 | `204` | 停用連結；重複呼叫仍回 `204`（依帳號限流，和列表共用額度） |
| `GET` | `/livez`、`/readyz` | — | `200` | Liveness 與 readiness 探測 |

login、refresh、logout 還要帶 `X-CSRF-Protection` header（值不限；沒帶回 `401`），見 [Refresh token](#refresh-token)。

欄位層級的細節（request body、驗證規則、每一種回應）在 Swagger UI。它預設關閉，由 `dev` profile 開啟：用 `--spring.profiles.active=dev` 啟動 app（見[本機開發](#本機開發)），再打開 <http://localhost:8080/swagger-ui.html>。

### 錯誤格式

所有錯誤都是 RFC 9457 problem detail（`application/problem+json`）。有自己意義的錯誤會有一個 `type`，讓 client 據以分辨。唯一的例外是用瀏覽器打開失效的短網址：Nginx 保留狀態碼，把內容換成網頁。

| 狀態碼 | `type` |
|---|---|
| `400` | `/problems/validation-error`（另含 `errors: [{"field", "detail"}]`）、`/problems/unreadable-body`、`/problems/invalid-alias` |
| `401` | `/problems/invalid-credentials`、`/problems/invalid-refresh-token`（不存在、過期、已作廢、重複使用——刻意只用一種）、`/problems/login-required`（沒登入卻帶了 `customAlias`） |
| `403` | `/problems/access-denied`、`/problems/registration-closed` |
| `404` | `/problems/url-not-found` |
| `409` | `/problems/duplicate-alias`、`/problems/duplicate-email` |
| `410` | `/problems/url-expired`、`/problems/url-deactivated` |
| `429` | `/problems/anonymous-quota-exhausted`（全站的匿名額度用完了；登入的使用者不受影響）、`/problems/daily-link-limit-reached`（這個帳號在過去 24 小時內已建立 10 條連結）、`/problems/registration-quota-exhausted`（全站目前沒有新帳號的名額） |
| `503` | `/problems/stats-busy`（已經有 2 個統計查詢在跑，不管是誰送的） |

其他錯誤——框架錯誤如 `404`/`405`/`415`、缺少或無效的 token（`401`）、缺少 `X-CSRF-Protection` header（`401`；請求帶著有效的 access token 時是 `403`）、依 IP 和依帳號的限流（`429`）、以及 `500`——都用 `type: about:blank`。這種 `401` 保留 `WWW-Authenticate` header，這種 `429` 保留 `Retry-After` header。`/problems/login-required` 也帶 `WWW-Authenticate: Bearer`；`/problems/daily-link-limit-reached` 帶 `Retry-After`，因為下一個空出的名額只有這個帳號能用。`/problems/anonymous-quota-exhausted`、`/problems/registration-quota-exhausted` 和 `/problems/stats-busy` 沒有：下一個名額誰都可能拿走，給任何等待時間都不誠實。

唯一的例外是來源、方法或 header 不被允許的跨來源請求：Spring 的 `CorsFilter` 在其他任何處理之前，就用純文字回 `403 Invalid CORS request`。只有自己偽造 `Origin` header 的 client 讀得到這個 body——瀏覽器會把沒有 `Access-Control-Allow-Origin` 的跨來源回應藏起來，頁面看不到——所以維持原樣。

## 設計筆記

### Short code 產生方式

Short code 是把**資料庫配發的 ID 做 Base62 編碼**而來。

#### 運作方式
1. 先從 PostgreSQL sequence 保留一個 ID：`SELECT nextval('urls_id_seq')`。
2. 把這個 ID 做 Base62 編碼（`[a-zA-Z0-9]`），得到 short code（例：`id=1 → "b"`）。
3. 帶著已經決定好的 ID 和 short code，**只 INSERT 一次**。

#### 為什麼這樣做
- **code 最短**：連續的 ID 是小數字，Base62 產生的 code 就是最短的（就算有數十億筆 URL，也只要約 1–7 個字元——資訊理論上的下限）。
- **不會碰撞**：每個 ID 都唯一，不需要處理 hash 碰撞或重試。
- **跨 instance 無競態**：`nextval` 是原子操作，多個 app instance 同時呼叫也不會拿到同一個值（資料庫是唯一的共享權威）。
- **一次 INSERT、沒有中間狀態**：INSERT 前就知道 ID（也就知道 short code），所以這一列寫入時 `short_code` 就已經有值。（早期用 `IDENTITY` 的做法需要第二次寫入，`short_code` 會短暫是 NULL。）

#### 考慮過的替代方案
| 策略 | code 長度 | DB 往返 | 唯一性 | 可被列舉 |
|----------|-------------|---------------|------------|------------|
| **Sequence + Base62（現行）** | 最短（~1–7） | 每次建立 1 次 | 保證 | 是（連續） |
| Snowflake（64-bit） | ~11（固定） | 無（程序內產生） | 需要唯一的 worker ID | 部分 |
| UUID（128-bit） | ~22 | 無 | 保證 | 否 |
| Hash + 重試 | ~2 倍（生日悖論） | 1–N | 機率性 | 否 |

在這個規模下，sequence 在 **code 長度**和**簡單**上勝出：建立 URL 的量不大，而每秒 10k 次轉址的目標是讀取流量，完全不碰 ID 產生。分散式產生器（Snowflake／UUID）只有在沒有共享資料庫、或寫入量大到 sequence 成為瓶頸時才值得。連續的 code 可以被列舉；如果需要不可列舉，可以在 Base62 之前用可逆的雙射（例如 Feistel permutation）打亂 ID，code 一樣短、一樣不碰撞。

### 自訂 alias

使用者提供的 alias 與系統產生的 code 共用同一個查詢命名空間：建立時兩個欄位都查（`existsByCustomAlias || existsByShortCode`），所以 alias 永遠不會遮住系統產生的 code；轉址時先查 `short_code`，再查 `custom_alias`。

### 轉址快取

轉址採 cache-aside：先在 Redis 查 `url:v2:{code}`；沒命中就讀 PostgreSQL，確認連結仍啟用且未過期，才把 `{"id", "originalUrl"}` 寫進快取。TTL 取「連結剩餘壽命」與 12 小時中較短的那個。快取命中時只知道 ID 和目的地，所以凡是要檢查擁有者或狀態的操作，都改讀資料庫。

```mermaid
sequenceDiagram
    actor B as Browser
    participant N as nginx
    participant A as Spring Boot app
    participant R as Redis
    participant P as PostgreSQL
    participant W as Async worker

    B->>N: GET /{code}
    N->>A: forward with the client IP
    Note over A: rate limit per client IP (429 if exceeded)
    A->>R: GET url:v2:{code}

    alt cache hit
        R-->>A: id + originalUrl
    else cache miss
        R-->>A: nil
        A->>P: find by short_code, then custom_alias
        P-->>A: row or nothing
        break unknown, deactivated or expired
            A-->>B: 404 unknown / 410 deactivated or expired
        end
        A->>R: SET with TTL = min(default, time to expiry)
    end

    A-)W: record click (masked IP, truncated User-Agent)
    A-->>B: 302 Found, Location: originalUrl

    Note over A,W: the redirect does not wait for the click INSERT
    opt within the site-wide click budget
        W->>P: INSERT click_events
    end
```

停用連結時，會在資料庫 commit **之後**清掉它的兩個 key（short code 和 alias）——如果在 commit 之前清，同時進來的轉址可能把舊資料重新寫回快取。

### Proxy 後面的 client IP

限流和點擊統計都以 client IP 為單位，所以 app 在 proxy 後面仍然要認得它。每一層只信任它直接的鄰居：

```
user ──► Cloudflare ──► nginx ──────────────► app
         trusted by nginx                    trusts nginx only
         (IP ranges in                       (Boot's default private-network
          docker/nginx/                       list, which covers Docker networks)
          cloudflare-realip.conf)
```

- **Nginx** 只有在連線來自 Cloudflare 的 IP 範圍時，才從 `CF-Connecting-IP` 取出 client IP，然後用這一個值**覆蓋** `X-Forwarded-For`。如果改成附加，私有網段上的 client 就能偽造自己的 IP，因為 Tomcat 由右往左讀這個 header 時會跳過私有位址。
- **app** 設定 `server.forward-headers-strategy: native`：只有在直接連進來的是私有位址時，Tomcat 的 `RemoteIpValve` 才會用 `X-Forwarded-For` 的值取代 `getRemoteAddr()`。app 的 port 不對外，所以這個「直接連進來的」只可能是 Nginx。`ForwardedHeadersIntegrationTest` 在真的 Tomcat 上釘住這件事（MockMvc 不會執行 Tomcat 的 valve）。
- **Request ID 往外傳**：app 替每個請求產生一個 id，放在回應的 `X-Request-ID`；Nginx 把它和 Cloudflare 的 `CF-Ray` 一起寫進 access log。從那一行就能找到 app 的 log，而且不必信任任何傳進來的 header。

### 跨來源請求（CORS）

前端放在自己的來源（origin）`https://url-app.sanzero.me`，所以瀏覽器在呼叫 API 之前會先問一次（預檢，preflight：一個不帶 token 的 `OPTIONS`），只有 API 允許時才讓頁面讀到回應。

- **在驗證之前回答。** Spring Security 的 `CorsFilter` 排在限流和 JWT 檢查前面，自己回答預檢，並在後面的 filter 寫出 `401` 或 `429` 之前就加上 CORS header——所以前端讀得到這些錯誤和它們的 `Retry-After`。
- **只接受完全相符的來源**，來自 `app.cors.allowed-origins`：預設是空的（完全不允許跨來源），`docker-compose.prod.yaml` 釘成前端的來源，本機透過 `.env` 設成 `http://localhost:5173`。萬用字元、少了 scheme 或結尾多了斜線，app 在啟動時就會停下來。允許帶憑證（refresh token 的 cookie），所以像 `https://*.sanzero.me` 這樣的樣式，會讓任何一個被攻破的子網域帶著使用者的 cookie 讀取 API。
- **只開前端用得到的：** `/api/**`、`GET`/`POST`/`DELETE`、`Authorization`、`Content-Type` 與 `X-CSRF-Protection` 三個 header；`X-Request-ID` 和 `Retry-After` 開放給 JavaScript 讀；瀏覽器最多快取預檢結果 2 小時。

### Refresh token

登入時，body 回傳 15 分鐘有效的 access token，refresh token 放在 cookie。`POST /api/auth/refresh` 用這個 cookie 換新的 access token 和新的 cookie，client 不必再送密碼就能維持登入。

- **形式與存放**：refresh token 是 32 bytes 的亂數（Base64url）。PostgreSQL 只存它的 SHA-256 hash，資料庫或備份外流時，裡面沒有任何 `/refresh` 會接受的 token。用快速的 hash 就夠，因為 256 bit 的亂數猜不到；BCrypt 每次加的鹽都不同，反而沒辦法用 hash 查到那一列。
- **輪替**：換新時用一句帶條件的 `UPDATE … WHERE used_at IS NULL AND revoked_at IS NULL AND expires_at > now()` 把舊 token 標成已使用，再看影響幾列，所以兩個請求同時拿同一張 token 來換，只有一個會成功。新 token 沿用這次登入的 `family_id` 和原本的到期時間：一次登入最多 7 天。
- **重複使用偵測**：用過的 token 又出現，代表有兩方持有它，而伺服器分不出哪一方是正主，所以這次登入的所有 token 一起作廢（[RFC 9700 §4.14.2](https://www.rfc-editor.org/rfc/rfc9700#section-4.14.2)）。沒有寬限時間：同時換新兩次、或回應在路上遺失的 client 會被登出。
- **cookie**：`__Host-refresh_token`，`HttpOnly; Secure; SameSite=Strict; Path=/`，`Max-Age` 是這次登入剩下的時間（登入時 7 天，之後每次換新遞減）。任何回應的 body 都不帶 refresh token，所以注入頁面的腳本（XSS）讀不到它。`__Host-` 前綴讓瀏覽器只收 `Secure`、`Path=/`、沒有 `Domain` 的 cookie：`sanzero.me` 的其他子網域無法種下一個同名、而且會被 API 先讀到的 cookie（cookie tossing）。`SameSite` 擋不住這一招，因為 `sanzero.me` 的所有子網域都是同一個 site。
- **CSRF**：瀏覽器會自動附上 cookie，所以別的頁面可以讓它送出 refresh 或 logout。因此 login、refresh、logout 都要帶 `X-CSRF-Protection` header；只檢查有沒有帶，沒帶就回 `401`。HTML 表單送不出自訂 header，`fetch` 帶了它就會先送預檢（preflight），只有 [CORS 允許的來源](#跨來源請求cors)通得過。login 也在清單裡，別的頁面才無法讓瀏覽器登入攻擊者的帳號。Spring Security 自己的 CSRF token 維持關閉。新增讀寫這個 cookie 的端點時，要把它加進 `SecurityConfig` 的清單。
- **所有失敗都是同一個錯誤**：沒帶 cookie、不存在、過期、已作廢、重複使用，一律回 `401 /problems/invalid-refresh-token`，回應不會透露某張 token 曾經是真的。
- **登出**作廢 cookie 所屬的那次登入、清掉 cookie（`Max-Age=0`）；沒帶 cookie、不存在或已作廢的 token 也回 `204`（[RFC 7009 §2.2](https://www.rfc-editor.org/rfc/rfc7009#section-2.2)）。access token 沒有存在資料庫裡，所以登出後最多還能用 15 分鐘。
- **清理**：每天一次的排程刪除過期超過 7 天的列。用過但還沒過期的列是重複使用偵測要讀的，所以只看到期時間。

### 新帳號的上限

只要還能免費再開一個帳號，「每個帳號的上限」就沒什麼用，所以三個上限要一起運作：

| 上限 | 擋住什麼 | 還留下什麼漏洞 |
|---|---|---|
| 每個帳號 24 小時 10 條連結 | 一個帳號大量建立連結 | 換一個帳號 |
| 每個 IP 註冊 5 次，之後每 4 小時 1 次 | 一個位址大量開帳號 | 換一個位址 |
| 全站 24 小時大約 50 個新帳號 | 很多位址一起開帳號 | — |

- **全站上限是臨時的保險絲。** 一般網站靠的是 email 驗證和 CAPTCHA（真人驗證），這個專案兩者都還沒有。它由一個人維護，沒辦法隨時處理告警，所以先用這個上限控制損失。代價是：50 個名額被用完之後，其他人也無法註冊。
- **從 PostgreSQL 數，不放記憶體。** 重新部署不會讓每帳號和全站的計數歸零，失敗的請求也不會用掉名額。每個 IP 的限流則仍在記憶體裡。
- **每個帳號精準，全站是近似值。** 建立連結時會先鎖住帳號那一列再數，所以同時送出的請求也無法超過上限。註冊不加鎖：同時到達的請求可能讓總數略微超過 50（連線池 10 條時約 59），這比讓每個註冊都排隊等前一個來得好。
- **額度滿時不會洩漏資訊。** 全站上限在 email 之前檢查，所以不管那個 email 有沒有註冊過，回應都一樣。

### 學習筆記

每個任務在 [`docs/learning/`](docs/learning/) 都有一份詳細筆記，記錄考慮過的選項、最後的決定，以及怎麼測試。

## 範圍與已知限制

- **Open redirect**：能註冊的人就能建立連結；匿名建立開啟時，任何人都能。兩者預設都關閉（`app.registration.enabled`、`app.anonymous-links.enabled`）；線上版兩者都開啟。目的地只允許 `http`/`https`，但不會檢查是不是惡意網站（沒有黑名單、沒有警告頁）。對匿名的濫用是設上限，而不是防止：連結最多活 24 小時，一個 IP（IPv6 以 /64 計）一天最多建立 29 條、全站 120 條，被檢舉的連結以人工下架（[`docs/deploy.zh-TW.md`](docs/deploy.zh-TW.md#下架一條連結)）。檢舉寄到 `abuse@sanzero.me`（[見下方](#檢舉濫用與回報漏洞)）；短時間內出現大量連結或帳號時會告警；任一網域，或 7 天內建立的連結的目的地，被 Google Safe Browsing 標記時也會告警（每 30 分鐘查一次）。可能的下一步是在建立連結之前就先檢查目的地。
- **共用網域**：短網址放在個人網域的子網域上。如果有人拿匿名連結釣魚、網域被黑名單標記，同一個網域上的其他服務也可能一起被標記。只給短網址用的專用網域可以把影響關在裡面；但搬過去之後，舊的連結還得在舊網域上繼續能用，所以等網域第一次被標記時再搬。
- **只支援單一 instance**：限流的 bucket 和全站的匿名額度都存在記憶體裡，所以限制是以 instance 為單位——多一台 instance，限制就變成兩倍。
- **維運**：只有一台 VM、手動部署；有備份（持續的 WAL 歸檔加上每日完整備份）和告警，但沒有 metrics 和儀表板（[`docs/deploy.zh-TW.md`](docs/deploy.zh-TW.md#目前的缺口)）。
- **轉址必須有 Redis**：Redis 掛掉時，轉址會失敗，不會退回查資料庫。
- **access token 無法作廢**：驗證只看簽章和到期時間，所以登出或帳號被鎖之後，最多還能用 15 分鐘。
- **匿名連結沒有自己的標記**：`user_id IS NULL` 可能是匿名連結，也可能是擁有者被刪掉的連結（`ON DELETE SET NULL`）。目前沒有刪除帳號的功能，所以現在一律代表匿名，健康檢查也是這樣數匿名連結的（`ops/backup/vm-health.sh`）；要做刪除帳號，得先加一個專用的欄位。
- 尚未實作：清除過期連結、登出所有裝置、不可列舉的 short code。

## 檢舉濫用與回報漏洞

- **短網址被拿來釣魚、散布惡意軟體或其他濫用：** 把短網址寄到 `abuse@sanzero.me`。被檢舉的連結以人工下架（[`docs/deploy.zh-TW.md`](docs/deploy.zh-TW.md#下架一條連結)）。
- **網站或這份程式碼的資安漏洞：** 請寄到 `security@sanzero.me`，不要開公開的 issue。

這兩個地址也列在 <https://url-app.sanzero.me> 的頁尾，以及兩個網域的 `/.well-known/security.txt`（[RFC 9116](https://www.rfc-editor.org/rfc/rfc9116)）。
