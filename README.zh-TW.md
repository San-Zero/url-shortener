# URL Shortener

[English](README.md) | **繁體中文**

用 **Java 21 / Spring Boot 4.1** 寫的短網址後端，目的是把後端工程從頭到尾練習一遍：以測試把關的六角架構、以 PostgreSQL 為準並用 Redis 快取加速轉址、JWT 認證、依 IP 限流、非同步的點擊統計，以及穩定的 RFC 9457 錯誤格式。每個 pull request 都會在 CI 跑單元測試、slice 測試、Testcontainers 整合測試和格式檢查，再用完整的 Compose 環境跑一遍主要流程。

**線上版：** <https://url-app.sanzero.me>。不註冊也能建立短網址，但最多 24 小時就會過期；註冊後可以保留更久、自訂 alias，也能查看點擊數。

想試用 API，請依照[快速開始](#快速開始docker-compose)在本機執行，不要直接打線上版。如果發現短網址被用來釣魚或散布惡意軟體，請見[檢舉濫用與回報漏洞](#檢舉濫用與回報漏洞)。

**技術棧：** Java 21 · Spring Boot 4.1（Web、Security、Data JPA、Data Redis、Validation、Actuator）· PostgreSQL 16 + Flyway · Redis 7 · jjwt · Bucket4j · springdoc-openapi · JUnit 5、Mockito、Testcontainers、ArchUnit · Gradle（Kotlin DSL）、Spotless · Docker Compose · Nginx · GitHub Actions · AWS EC2 · Cloudflare

## 功能

- **短網址**：把 `http`/`https` 長網址轉成 Base62 的 short code。登入後即可建立；伺服器開放匿名建立時，不登入也可以。
- **匿名連結**：預設關閉（`app.anonymous-links.enabled`），線上版已開啟。請求沒帶 `Authorization` header 才算匿名；token 無效或過期會回 `401`，不會被當成匿名。匿名連結最多 24 小時就過期，不能自訂 alias，而且沒有擁有者，所以沒有人能透過 API 查看統計或停用它。全站在任何 24 小時內最多建立 120 條匿名連結。
- **自訂 alias**：登入的使用者可以自訂 alias，系統產生的 short code 仍然有效。
- **轉址**：任何人打開 `/{code}`（short code 或 alias 都可以），都會收到 `302` 並轉到原始網址。
- **帳號**：用 email 和密碼註冊、登入。呼叫 API 時使用效期 15 分鐘的 JWT access token；到期後用 `HttpOnly` cookie 裡的 refresh token 換新，最多 7 天不必重新輸入密碼。登出會結束該次登入。
- **點擊統計**：擁有者可以查看總點擊數，以及近 7 天的每日點擊數（以 UTC 計日）。
- **到期時間**：連結可以設定 `expiresAt`，最遠 1 年後；登入的使用者不填就永不過期。過期後，轉址會回 `410 Gone`。
- **停用**：擁有者可以停用連結。停用後轉址會回 `410 Gone`，但點擊紀錄和 code 都會保留。
- **限流**：建立連結、登入、註冊、換新 token 和登出都依 IP 限流，超過時回 `429` 並附上 `Retry-After`；匿名建立另有更嚴格的限制。查統計、列出連結和停用連結則依帳號限流。
- **帳號相關上限**：每個帳號在任何 24 小時內最多建立 10 條連結；同一個 IP（IPv6 以 /64 計）可以註冊 5 個帳號，之後每 4 小時 1 個；全站在任何 24 小時內大約只接受 50 個新帳號（[為什麼要有全站上限](#新帳號的上限)）。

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

實線是請求經過的路徑；虛線表示 `infrastructure` 依賴 domain，而不是反過來。交易邊界在 `application`，這一層只透過 port 使用 adapter。

依賴方向不只是慣例，而是由測試強制執行：只要 domain 依賴 Spring 或任何外層，或是 `application` 依賴 `infrastructure`，`ArchitectureTest`（ArchUnit）就會讓建置失敗。

## 關鍵設計決策

| 決策 | 理由 | 接受的代價 |
|---|---|---|
| Short code 是用 `nextval` 預先取得的 ID 做 Base62 編碼 | code 最短；跨 instance 也不會碰撞或產生競態；只需要一次 INSERT | 連續的 code 可以被列舉（[細節](#short-code-產生方式)） |
| 轉址用 `302`，不用 `301` | 瀏覽器不會快取 302，所以每次點擊都會到伺服器，才能計數 | 每次點擊都是一個請求，靠 Redis 快取壓低成本 |
| Redis cache-aside；停用連結時，在 DB commit **之後**才清快取 | 轉址以讀取為主；資料仍以 DB 為準 | 極少數情況下，競態會讓已停用的連結在快取裡最多多留 12 小時；再 `DELETE` 一次即可修復 |
| 軟刪除（`is_active = false`） | 點擊紀錄得以保留，停用的 code 也不會再分配給別人 | 每條讀取路徑都必須檢查 `is_active`；資料列永遠不會刪除 |
| 用 `@Async` 記錄點擊，盡力而為，不保證不漏 | 轉址不必等 INSERT | 佇列滿了會丟棄點擊，重啟時佇列裡的點擊也會遺失 |
| 統計查詢有兩道限制：每個帳號的次數，以及全站同時最多 2 個 | 這是最慢的查詢，而且和轉址共用連線池。第一道避免單一帳號排擠其他人，第二道替轉址保留連線 | 忙碌時使用者可能收到 `503`，需要再試一次 |
| 前面放 Nginx；app 只在連線來自私有網段時才相信 `X-Forwarded-For` | 入口只有一個；在 proxy 後面仍能依 client 限流，其他人偽造的 header 會被忽略 | 經過 Cloudflare 時，Nginx 裡的 Cloudflare IP 範圍清單要手動維護（[細節](#proxy-後面的-client-ip)） |
| Refresh token 是亂數，PostgreSQL 只存 SHA-256 hash，每次使用都會輪替 | 不必多架一個資料庫就能撤銷登入；用過的 token 再次出現代表遭竊，該次登入會整個作廢（[細節](#refresh-token)） | 過期的資料列要靠排程清理；同時換新兩次的 client 會被登出 |
| 錯誤採 RFC 9457 `application/problem+json`，並有穩定的 `type` | client 依 `type` 判斷錯誤，不必解析訊息文字 | 更改 `type` 的名稱就是 breaking change |
| image 由 CI 在 ARM 機器上 build，部署時以 commit tag 加 digest 指定（`sha-…@sha256:…`） | VM 上跑的一定是 CI 從測試過的 commit build 出來的 image，就算 tag 被重新推送也不會變；退版只要改 `docker-compose.versions.yaml` 的一行，它的 git 歷史就是部署紀錄 | 每次部署都會重啟唯一的 instance（短暫中斷） |

## 部署

線上服務跑在一台 AWS EC2 上（`t4g.small`、ARM、Docker Compose），前面是 Cloudflare。實線是請求，虛線是部署和備份：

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

- 瀏覽器端的 TLS 由 Cloudflare 處理；機器的防火牆只允許 Cloudflare 的 IP 範圍連到 443，所以沒有人能繞過 Cloudflare。
- 只有連線確實來自 Cloudflare 時，nginx 才採用 Cloudflare header 裡的 client IP，並且只把這一個可信的值傳給 app（[細節](#proxy-後面的-client-ip)）。
- 告警會以 email 通知維運者。UptimeRobot 從外部檢查兩個網域；機器則向 Healthchecks.io 回報備份、WAL 歸檔和磁碟空間。另外有兩個獨立的 check：一個回報短時間內大量新增的連結和帳號，一個回報兩個網域或近期連結的目的地是否被 Google Safe Browsing 標記（[監控](docs/deploy.zh-TW.md#監控和告警)）。
- merge 進 `main` 後，CI 會 build arm64 的 image，以 commit 為 tag 推到 GHCR。部署本身也是一個 pull request：在 `docker-compose.versions.yaml` 裡固定那個 tag 和 digest。

部署、退版與維運步驟：[`docs/deploy.zh-TW.md`](docs/deploy.zh-TW.md)。

## 快速開始（Docker Compose）

需要 Docker 和 Compose v2。

```bash
cp .env.example .env    # 只有第一次：會覆蓋既有的 .env
# 編輯 .env：設定 DB_NAME、DB_USER、DB_PASSWORD，
# 並把 JWT_SECRET 設成這個指令的輸出：openssl rand -base64 32
docker compose up -d --build --wait
curl -fsS http://127.0.0.1/readyz
```

`DB_*` 或 `JWT_SECRET` 沒設定時，Compose 會拒絕啟動（空的 `JWT_SECRET=` 也算沒設定）。請求一律經過 `127.0.0.1:80` 的 Nginx；app 自己的 port 和 Actuator 的 `8081` 都不對外發布。所有發布的 port 都只綁定 `127.0.0.1`。

接著用 smoke 腳本走一遍主要流程（需要 `curl` 和 `jq`）。它會依序執行下表的步驟並檢查每個狀態碼，一遇到不符的就停止：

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

每次執行都會註冊一個新的 `smoke-<時間戳>-<隨機數>` 帳號和 alias，所以腳本可以重複執行，但有幾點要注意：

- **會留下資料**：帳號和 alias 會留在資料庫裡（刪除連結只是停用），匿名連結也會留著，24 小時內過期。
- **有次數限制**：同一個位址可以跑五次，之後第 1 步會回 `429`，每 4 小時才能再跑一次。這個限制存在記憶體裡，`docker compose restart app` 就能重置；全站 24 小時 50 個新帳號的上限則是從資料庫計算，重啟不會重置。
- **不要對線上版執行**：每跑一次都會在那裡留下一個帳號和兩條連結。

CI 的 `smoke` job 會在每個 pull request 用全新的 Compose 環境跑同一個腳本，所以步驟以腳本為準，不是這張表。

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

`bootRun` 監聽 `localhost:8080`，可以和 Compose 環境同時執行：Compose 裡的 `app` 不對外發布 port，只能經由 port 80 的 Nginx 連到。

### 測試與檢查

```bash
cd backend
./gradlew test             # 單元、slice、整合測試
./gradlew check            # 測試 + Spotless 格式檢查（CI 的 test job 跑的就是這個）
./gradlew spotlessApply    # 自動排版
```

整合測試會用 Testcontainers 自行啟動 PostgreSQL 和 Redis，所以需要 Docker，但不需要 `.env`，也不需要先啟動 Compose。

### 壓力測試

目標是在每秒 500 個請求下，轉址的 p99 低於 50 ms。[k6](https://grafana.com/docs/k6/latest/) 經由 Nginx 送出請求；至少 99.9% 的回應是預期的狀態碼，而且沒有任何請求被跳過，才算通過。每次測試跑 75 秒，因為時間太短就測不出下面提到的問題。

| 請求 | 每個請求要做的事 | p99 | 結果 |
|------|------------------|-----|------|
| 已快取的連結（`302`） | 讀 1 次 Redis | 1.96 ms | 通過 |
| 不存在的 code（`404`） | 讀 1 次 Redis、2 次 `SELECT` | 2.84 ms | 通過 |
| 已停用的連結（`410`） | 讀 1 次 Redis、1 次 `SELECT` | 2.32 ms | 通過 |

- **找到的問題**：Nginx 原本會為每個請求對 app 開一條新連線。連線關閉後，本機 port 還會被占用 60 秒，所以每秒 500 個請求不到一分鐘就用完 28,232 個 port，75 秒的測試有 7% 回 `502`。改用 `upstream` 區塊保持連線、重複使用之後，失敗率降到 0。
- **超過目標的流量**：在 12 秒的測試裡，三種請求到每秒 4,000 個都還能通過。以已快取的連結來說，此時 app、Nginx、Redis 合計約用掉 2 個 CPU 核心。
- **重啟之後**：前 5 秒因為 JVM 還在暖機，速度較慢（p99 約 500 ms）；接下來的 5 秒就回到約 2 ms。
- **數字的限制**：這是 2026 年 12 月在一台 20 核心的開發機上量的，k6 也跑在同一台，而且資料庫狀態正常。線上版的機器比較小，沒有做過壓力測試。每秒 500 個請求是假設的流量，不是實際量到的。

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

### 資料庫 migration

Flyway 會在啟動時套用 `backend/src/main/resources/db/migration/`。Migration 只能新增：不要修改已經套用過的 `V*` 檔案，要變更就新增一個版本。

### Git blame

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

login、refresh、logout 還必須帶 `X-CSRF-Protection` header（值不限，沒帶會回 `401`），見 [Refresh token](#refresh-token)。

欄位層級的細節（request body、驗證規則、所有回應）請看 Swagger UI。它預設關閉，只在 `dev` profile 開啟：用 `--spring.profiles.active=dev` 啟動 app（見[本機開發](#本機開發)），再打開 <http://localhost:8080/swagger-ui.html>。

### 錯誤格式

所有錯誤都是 RFC 9457 problem detail（`application/problem+json`）。有特定意義的錯誤會有自己的 `type`，供 client 判斷。唯一的例外是用瀏覽器打開失效的短網址：Nginx 會保留狀態碼，但把內容換成網頁。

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

其他錯誤都用 `type: about:blank`，包括：

- 框架錯誤，如 `404`/`405`/`415`，以及 `500`
- 缺少 token 或 token 無效（`401`）
- 缺少 `X-CSRF-Protection` header（`401`；如果請求帶著有效的 access token，則是 `403`）
- 依 IP 和依帳號的限流（`429`）

其中 token 的 `401` 會保留 `WWW-Authenticate` header，限流的 `429` 會保留 `Retry-After` header。有自己 `type` 的錯誤則是：

- `/problems/login-required` 也帶 `WWW-Authenticate: Bearer`。
- `/problems/daily-link-limit-reached` 帶 `Retry-After`，因為下一個空出來的名額只有這個帳號能用。
- `/problems/anonymous-quota-exhausted`、`/problems/registration-quota-exhausted` 和 `/problems/stats-busy` 不帶 `Retry-After`：下一個名額誰都可能搶走，給出任何等待時間都不準確。

另一個不走這個格式的情況，是來源、方法或 header 不被允許的跨來源請求：Spring 的 `CorsFilter` 會搶在其他處理之前，直接用純文字回 `403 Invalid CORS request`。瀏覽器不會讓頁面讀到沒有 `Access-Control-Allow-Origin` 的跨來源回應，只有自行偽造 `Origin` header 的 client 才看得到這段內容，所以維持原樣。

## 設計筆記

### Short code 產生方式

Short code 是把**資料庫配發的 ID 做 Base62 編碼**得來的。

#### 運作方式
1. 先從 PostgreSQL sequence 取得一個 ID：`SELECT nextval('urls_id_seq')`。
2. 把這個 ID 做 Base62 編碼（`[a-zA-Z0-9]`），得到 short code（例：`id=1 → "b"`）。
3. 帶著已經確定的 ID 和 short code，**只 INSERT 一次**。

#### 為什麼這樣做
- **code 最短**：連續的 ID 是小數字，所以 Base62 編出來的 code 也最短（即使有數十億筆 URL，也只要約 1–7 個字元，這是資訊理論上的下限）。
- **不會碰撞**：每個 ID 都唯一，不需要處理 hash 碰撞或重試。
- **跨 instance 無競態**：`nextval` 是原子操作，多個 app instance 同時呼叫也不會拿到同一個值（ID 統一由資料庫配發）。
- **只 INSERT 一次，沒有中間狀態**：INSERT 前就知道 ID，也就知道 short code，所以資料列寫入時 `short_code` 已經有值。（早期用 `IDENTITY` 的做法需要寫入第二次，`short_code` 會短暫是 NULL。）

#### 考慮過的替代方案
| 策略 | code 長度 | DB 往返 | 唯一性 | 可被列舉 |
|----------|-------------|---------------|------------|------------|
| **Sequence + Base62（現行）** | 最短（~1–7） | 每次建立 1 次 | 保證 | 是（連續） |
| Snowflake（64-bit） | ~11（固定） | 無（程序內產生） | 需要唯一的 worker ID | 部分 |
| UUID（128-bit） | ~22 | 無 | 保證 | 否 |
| Hash + 重試 | ~2 倍（生日悖論） | 1–N | 機率性 | 否 |

在這個規模下，sequence 勝在 **code 短**和**簡單**：建立 URL 的量不大，而每秒 10k 次轉址的目標是讀取流量，完全不會用到 ID 產生。只有在沒有共享資料庫，或寫入量大到 sequence 成為瓶頸時，才值得採用分散式產生器（Snowflake／UUID）。連續的 code 可以被列舉；如果需要避免，可以在 Base62 之前用可逆的一對一映射（例如 Feistel permutation）打亂 ID，code 一樣短，也一樣不會碰撞。

### 自訂 alias

使用者自訂的 alias 和系統產生的 code 共用同一個命名空間：建立時兩個欄位都會檢查（`existsByCustomAlias || existsByShortCode`），所以 alias 不會蓋掉系統產生的 code；轉址時先查 `short_code`，再查 `custom_alias`。

### 轉址快取

轉址採用 cache-aside：先到 Redis 查 `url:v2:{code}`；沒命中就讀 PostgreSQL，確認連結仍啟用且未過期，才把 `{"id", "originalUrl"}` 寫進快取。TTL 取連結剩餘的有效時間和 12 小時中較短的一個。快取裡只有 ID 和目的地，所以需要檢查擁有者或狀態的操作，一律改讀資料庫。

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

停用連結時，會在資料庫 commit **之後**才清掉它的兩個 key（short code 和 alias）。如果在 commit 之前清，同時進來的轉址可能會把舊資料重新寫回快取。

### Proxy 後面的 client IP

限流和點擊統計都以 client IP 為單位，所以 app 在 proxy 後面仍然要能取得真正的 client IP。每一層只信任直接相鄰的那一層：

```
user ──► Cloudflare ──► nginx ──────────────► app
         trusted by nginx                    trusts nginx only
         (IP ranges in                       (Boot's default private-network
          docker/nginx/                       list, which covers Docker networks)
          cloudflare-realip.conf)
```

- **Nginx**：只有連線來自 Cloudflare 的 IP 範圍時，才從 `CF-Connecting-IP` 取得 client IP，然後用這個值**覆寫** `X-Forwarded-For`。如果改成附加，私有網段上的 client 就能偽造自己的 IP，因為 Tomcat 由右往左讀這個 header 時會跳過私有位址。
- **app**：設定 `server.forward-headers-strategy: native`，只有直接連進來的對象是私有位址時，Tomcat 的 `RemoteIpValve` 才會用 `X-Forwarded-For` 的值取代 `getRemoteAddr()`。app 的 port 不對外發布，所以這個對象只可能是 Nginx。`ForwardedHeadersIntegrationTest` 用真正的 Tomcat 驗證這個行為（MockMvc 不會執行 Tomcat 的 valve）。
- **Request ID 只往外傳**：app 為每個請求產生一個 ID，放在回應的 `X-Request-ID`；Nginx 把它和 Cloudflare 的 `CF-Ray` 一起寫進 access log。從那一行就能找到 app 對應的 log，而且不必信任任何傳進來的 header。

### 跨來源請求（CORS）

前端有自己的來源（origin）`https://url-app.sanzero.me`，所以瀏覽器呼叫 API 之前會先送出預檢（preflight，一個不帶 token 的 `OPTIONS`），而且只有 API 允許時才讓頁面讀取回應。

- **在驗證之前回應**：Spring Security 的 `CorsFilter` 排在限流和 JWT 檢查之前，會自行回應預檢，並在後面的 filter 寫出 `401` 或 `429` 之前加上 CORS header，所以前端讀得到這些錯誤和 `Retry-After`。
- **只接受完全相符的來源**：清單來自 `app.cors.allowed-origins`。預設是空的（完全不允許跨來源），`docker-compose.prod.yaml` 固定為前端的來源，本機則透過 `.env` 設成 `http://localhost:5173`。如果用了萬用字元、少了 scheme 或結尾多了斜線，app 會在啟動時直接停止。由於允許帶憑證（refresh token 的 cookie），像 `https://*.sanzero.me` 這樣的樣式，會讓任何一個被攻破的子網域都能帶著使用者的 cookie 讀取 API。
- **只開放前端用得到的**：路徑 `/api/**`，方法 `GET`/`POST`/`DELETE`，header `Authorization`、`Content-Type` 和 `X-CSRF-Protection`。JavaScript 可以讀取 `X-Request-ID` 和 `Retry-After`；瀏覽器最多快取預檢結果 2 小時。

### Refresh token

登入時，回應的 body 會帶效期 15 分鐘的 access token，refresh token 則放在 cookie。`POST /api/auth/refresh` 用這個 cookie 換新的 access token 和新的 cookie，client 不必重送密碼就能維持登入。

- **格式與儲存**：refresh token 是 32 bytes 的亂數（Base64url）。PostgreSQL 只存它的 SHA-256 hash，所以就算資料庫或備份外流，裡面也沒有 `/refresh` 會接受的 token。這裡用快速的 hash 就夠了，因為 256 bit 的亂數猜不到；而 BCrypt 每次加的鹽都不同，反而無法用 hash 查到那一列。
- **輪替**：換新時用一句帶條件的 `UPDATE … WHERE used_at IS NULL AND revoked_at IS NULL AND expires_at > now()` 把舊 token 標成已使用，再檢查影響的列數，所以兩個請求同時拿同一個 token 來換，只有一個會成功。新 token 沿用這次登入的 `family_id` 和原本的到期時間，因此一次登入最多 7 天。
- **重複使用偵測**：用過的 token 再次出現，代表有兩方持有它，而伺服器無法分辨哪一方才是本人，所以會撤銷這次登入的所有 token（[RFC 9700 §4.14.2](https://www.rfc-editor.org/rfc/rfc9700#section-4.14.2)）。這裡沒有寬限時間：client 如果同時換新兩次，或是沒收到回應，就會被登出。
- **cookie**：`__Host-refresh_token`，屬性是 `HttpOnly; Secure; SameSite=Strict; Path=/`，`Max-Age` 是這次登入剩下的時間（登入時 7 天，之後每次換新遞減）。回應的 body 都不會帶 refresh token，所以注入頁面的腳本（XSS）讀不到它。有了 `__Host-` 前綴，瀏覽器只接受帶 `Secure`、`Path=/` 且沒有 `Domain` 的 cookie，因此 `sanzero.me` 的其他子網域無法植入同名、而且會被 API 先讀到的 cookie（cookie tossing）。`SameSite` 擋不住這種攻擊，因為 `sanzero.me` 的所有子網域都算同一個 site。
- **CSRF**：瀏覽器會自動附上 cookie，所以別的頁面可以讓它送出 refresh 或 logout。因此 login、refresh、logout 都必須帶 `X-CSRF-Protection` header；伺服器只檢查有沒有帶，沒帶就回 `401`。HTML 表單無法送出自訂 header，而 `fetch` 帶了它就會先送預檢，只有 [CORS 允許的來源](#跨來源請求cors)能通過。login 也列入檢查，是為了避免別的頁面讓瀏覽器登入攻擊者的帳號。Spring Security 自己的 CSRF token 維持關閉。之後新增會讀寫這個 cookie 的端點時，必須把它加進 `SecurityConfig` 的清單。
- **所有失敗都回同一個錯誤**：沒帶 cookie，或 token 不存在、過期、已撤銷、重複使用，一律回 `401 /problems/invalid-refresh-token`，所以回應不會透露某個 token 是否曾經有效。
- **登出**：撤銷 cookie 所屬的那次登入，並清掉 cookie（`Max-Age=0`）；沒帶 cookie，或 token 不存在、已撤銷，也一樣回 `204`（[RFC 7009 §2.2](https://www.rfc-editor.org/rfc/rfc7009#section-2.2)）。access token 不存在資料庫裡，所以登出後最多還能用 15 分鐘。
- **清理**：每天執行一次的排程會刪除過期超過 7 天的資料列。重複使用偵測需要讀取用過但尚未過期的資料列，所以清理時只看到期時間。

### 新帳號的上限

如果可以一直免費開新帳號，「每個帳號的上限」就沒什麼用，所以要三個上限互相搭配：

| 上限 | 擋住什麼 | 仍可如何繞過 |
|---|---|---|
| 每個帳號 24 小時 10 條連結 | 用一個帳號大量建立連結 | 換一個帳號 |
| 每個 IP 註冊 5 次，之後每 4 小時 1 次 | 從一個位址大量註冊帳號 | 換一個位址 |
| 全站 24 小時大約 50 個新帳號 | 從很多位址同時註冊帳號 | — |

- **全站上限是暫時的保護措施**：一般網站靠的是 email 驗證和 CAPTCHA，這個專案目前兩者都沒有。網站由一個人維護，無法隨時處理告警，所以先用這個上限控制損害。代價是 50 個名額用完之後，其他人也無法註冊。
- **從 PostgreSQL 計算，不放在記憶體**：重新部署不會讓每個帳號和全站的計數歸零，失敗的請求也不會占用名額。每個 IP 的限流則仍然存在記憶體裡。
- **每個帳號的上限精準，全站的是近似值**：建立連結時會先鎖住帳號那一列再計算，所以同時送出多個請求也無法超過上限。註冊則不加鎖，同時到達的請求可能讓總數略微超過 50（連線池 10 條時約 59），但這比讓每個註冊都排隊等前一個完成來得好。
- **額滿時不會洩漏資訊**：全站上限在檢查 email 之前就先檢查，所以不管那個 email 有沒有註冊過，回應都一樣。

### 學習筆記

每個任務在 [`docs/learning/`](docs/learning/) 都有一份詳細筆記，記錄考慮過的選項、最後的決定和測試方式。

## 範圍與已知限制

- **Open redirect**：能註冊的人就能建立連結；開放匿名建立時，任何人都可以。兩者預設都關閉（`app.registration.enabled`、`app.anonymous-links.enabled`），線上版則都已開啟。目的地只允許 `http`/`https`，但不會檢查是不是惡意網站（沒有黑名單，也沒有警告頁）。可能的下一步是在建立連結之前先檢查目的地。目前的做法是限制匿名濫用的規模，而不是完全防止：
  - 匿名連結最多存活 24 小時；一個 IP（IPv6 以 /64 計）一天最多建立 29 條，全站 120 條。
  - 檢舉請寄到 `abuse@sanzero.me`（[見下方](#檢舉濫用與回報漏洞)），被檢舉的連結由人工下架（[`docs/deploy.zh-TW.md`](docs/deploy.zh-TW.md#下架一條連結)）。
  - 短時間內出現大量新連結或新帳號時會告警；任一網域，或 7 天內建立的連結的目的地，被 Google Safe Browsing 標記時也會告警（每 30 分鐘查一次）。
- **共用網域**：短網址放在個人網域的子網域上。如果有人用匿名連結釣魚，導致網域被列入黑名單，同一個網域上的其他服務也可能受到牽連。改用短網址專用的網域可以把影響隔離開來，但搬過去之後，舊連結仍必須在舊網域上繼續運作，所以等網域第一次被標記時再搬。
- **只支援單一 instance**：限流的 bucket 和全站的匿名額度都存在記憶體裡，所以限制是以 instance 為單位，多一台 instance，限制就會放寬成兩倍。
- **維運**：只有一台 VM，手動部署；有備份（持續的 WAL 歸檔加上每日完整備份）和告警，但沒有 metrics 和儀表板（[`docs/deploy.zh-TW.md`](docs/deploy.zh-TW.md#目前的缺口)）。
- **轉址必須有 Redis**：Redis 故障時轉址會直接失敗，不會退回查資料庫。
- **access token 無法撤銷**：驗證只看簽章和到期時間，所以登出或帳號被鎖之後，最多還能用 15 分鐘。
- **匿名連結沒有自己的標記**：`user_id IS NULL` 就代表匿名連結，健康檢查也是這樣計算的（`ops/backup/vm-health.sh`）。如果直接刪除 `users` 的資料列，該帳號的連結也會變成 `NULL`（`ON DELETE SET NULL`），所以刪除帳號時會保留那一列，只替換內容；這個步驟在使用者提出要求後由人工執行（[`docs/deploy.zh-TW.md`](docs/deploy.zh-TW.md#刪除帳號)），目前沒有自助刪除的功能。
- 尚未實作：清除過期連結、登出所有裝置、不可列舉的 short code。

## 檢舉濫用與回報漏洞

- **短網址被用來釣魚、散布惡意軟體或其他濫用：** 請把短網址寄到 `abuse@sanzero.me`。被檢舉的連結由人工下架（[`docs/deploy.zh-TW.md`](docs/deploy.zh-TW.md#下架一條連結)）。
- **網站或這份程式碼的資安漏洞：** 請寄到 `security@sanzero.me`，不要開公開的 issue。

這兩個地址也列在 <https://url-app.sanzero.me> 的頁尾，以及兩個網域的 `/.well-known/security.txt`（[RFC 9116](https://www.rfc-editor.org/rfc/rfc9116)）。
