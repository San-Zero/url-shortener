# URL Shortener

[English](README.md) | **繁體中文**

一個用 **Java 21 / Spring Boot 3.5** 寫的短網址後端，目的是完整練習後端工程：由測試守住的六角架構、以 PostgreSQL 為資料正本並在轉址前加一層 Redis 快取、JWT 認證、依 IP 限流、非同步點擊統計，以及穩定的 RFC 9457 錯誤格式。每個 pull request 都會在 CI 跑單元測試、slice 測試、Testcontainers 整合測試與格式檢查。

**技術棧：** Java 21 · Spring Boot 3.5（Web、Security、Data JPA、Data Redis、Validation、Actuator）· PostgreSQL 16 + Flyway · Redis 7 · jjwt · Bucket4j · springdoc-openapi · JUnit 5、Mockito、Testcontainers、ArchUnit · Gradle（Kotlin DSL）、Spotless · Docker Compose · GitHub Actions

## 功能

- **短網址**：登入的使用者可以把 `http`/`https` 長網址轉成 Base62 的 short code。
- **自訂 alias**：可以自己取一個 alias；系統產生的 short code 仍然可以用。
- **轉址**：任何人打開 `/{code}`（short code 或 alias 皆可）都會收到 `302`，轉到原始網址。
- **帳號**：用 email 和密碼註冊、登入；呼叫 API 時帶上 15 分鐘有效的 JWT access token。
- **點擊統計**：擁有者可以看到總點擊數，以及近 7 天每天的點擊數（以 UTC 切天）。
- **到期**：連結可以設定 `expiresAt`；過期後轉址回 `410 Gone`。
- **停用**：擁有者可以停用連結；之後轉址回 `410 Gone`，但點擊紀錄和 code 都會保留。
- **限流**：依 IP 限制建立連結、登入、註冊的頻率（超過回 `429` 並附 `Retry-After`）。

## 架構

```
client
  │
  ▼
filters          RequestIdFilter → RateLimitFilter → JwtAuthenticationFilter
  │
  ▼
interfaces       REST controllers, GlobalExceptionHandler (RFC 9457)
  │
  ▼
application      UrlService, UserService, AnalyticsService, ClickService (@Async)
  │                transaction boundaries; reaches adapters only through ports
  ▼
domain           models: Url, User, ClickEvent, RedirectTarget
                 ports:  UrlRepository, UserRepository, ClickEventRepository, UrlCache
  ▲
  │ implements the ports
infrastructure   JPA adapters ───────► PostgreSQL 16 (schema by Flyway)
                 RedisCacheService ──► Redis 7
```

依賴方向是一個測試，不只是慣例：`ArchitectureTest`（ArchUnit）在 domain 依賴 Spring 或任何外層、或 `application` 依賴 `infrastructure` 時，會讓建置失敗。

## 關鍵設計決策

| 決策 | 理由 | 接受的代價 |
|---|---|---|
| Short code ＝ 用 `nextval` 預先保留的 ID 做 Base62 編碼 | code 最短；跨 instance 不碰撞、無競態；只要一次 INSERT | 連續的 code 可以被列舉（[細節](#short-code-產生方式)） |
| 轉址用 `302`，不用 `301` | 瀏覽器不會快取 302，每次點擊都會到伺服器，才能逐次統計 | 每次點擊都要一個請求——靠 Redis 快取壓低成本 |
| Redis cache-aside；停用時在 DB commit **之後**才清快取 | 轉址以讀為主；DB 仍是資料正本 | 一個很窄的競態可能讓已停用的連結在快取裡多留最多 12 小時；再 `DELETE` 一次即可修復 |
| 軟刪除（`is_active = false`） | 點擊紀錄保得住，退役的 code 也不會交給別人 | 每條讀取路徑都必須檢查 `is_active`；資料列永遠不刪 |
| 點擊用 `@Async` 盡力記錄 | 轉址不必等 INSERT | 佇列滿了會丟棄點擊，重啟時佇列中的點擊會遺失 |
| 錯誤採 RFC 9457 `application/problem+json`，並有穩定的 `type` | client 依 `type` 分辨錯誤，不必解析訊息文字 | 改 `type` 的名字就是 breaking change |

## 快速開始（Docker Compose）

需要 Docker 與 Compose v2。

```bash
cp .env.example .env    # 只有第一次：會覆蓋既有的 .env
# 編輯 .env：設定 DB_NAME、DB_USER、DB_PASSWORD，
# 並把 JWT_SECRET 設成這個指令的輸出：openssl rand -base64 32
docker compose up -d --build --wait
curl -fsS http://127.0.0.1:8080/readyz
```

`DB_*` 和 `JWT_SECRET` 沒設定時，Compose 會拒絕啟動（空的 `JWT_SECRET=` 也算沒設定）。所有對外的 port 都只綁 `127.0.0.1`；Actuator 的 `8081` 不對外。

走一遍主要流程：

```bash
# 1. 註冊，然後登入
curl -s -X POST http://127.0.0.1:8080/api/auth/register \
  -H 'Content-Type: application/json' \
  -d '{"email":"alice@example.com","password":"correct-horse-battery"}'
curl -s -X POST http://127.0.0.1:8080/api/auth/login \
  -H 'Content-Type: application/json' \
  -d '{"email":"alice@example.com","password":"correct-horse-battery"}'
TOKEN='<登入回應裡的 accessToken>'

# 2. 建立一個帶 alias 的連結
curl -s -X POST http://127.0.0.1:8080/api/urls \
  -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' \
  -d '{"originalUrl":"https://example.com/docs","customAlias":"docs"}'

# 3. 打開它（302），再看統計
curl -si http://127.0.0.1:8080/docs | head -n 5
curl -s http://127.0.0.1:8080/api/urls/docs/stats -H "Authorization: Bearer $TOKEN"

# 4. 停用它（204）；之後轉址回 410
curl -si -X DELETE http://127.0.0.1:8080/api/urls/docs -H "Authorization: Bearer $TOKEN" | head -n 1
curl -si http://127.0.0.1:8080/docs | head -n 1
```

點擊是非同步記錄的，所以統計可能比轉址晚一點點才更新。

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

如果 Compose 的 `app` 服務正在跑，先停掉它——兩者都用 port 8080。

### 測試與檢查

```bash
cd backend
./gradlew test             # 單元、slice、整合測試
./gradlew check            # 測試 + Spotless 格式檢查（CI 跑的就是這個）
./gradlew spotlessApply    # 自動排版
```

整合測試用 Testcontainers 自己啟動 PostgreSQL 和 Redis，所以需要 Docker，但不需要 `.env`，也不需要 Compose。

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
| `POST` | `/api/auth/register` | — | `201` | 建立帳號（有限流） |
| `POST` | `/api/auth/login` | — | `200` | 取得 15 分鐘有效的 access token（有限流） |
| `POST` | `/api/urls` | Bearer | `201` | 建立短網址；可選 `customAlias` 與 `expiresAt`（有限流） |
| `GET` | `/{code}` | — | `302` | 依 short code 或 alias 轉址；過期或停用後回 `410` |
| `GET` | `/api/urls/{code}/stats` | Bearer，限擁有者 | `200` | 總點擊數，以及近 7 天每天的點擊數（UTC） |
| `DELETE` | `/api/urls/{code}` | Bearer，限擁有者 | `204` | 停用連結；重複呼叫仍回 `204` |
| `GET` | `/livez`、`/readyz` | — | `200` | Liveness 與 readiness 探測 |

欄位層級的細節（request body、驗證規則、每一種回應）在 Swagger UI。它預設關閉，由 `dev` profile 開啟：用 `--spring.profiles.active=dev` 啟動 app（見[本機開發](#本機開發)），再打開 <http://localhost:8080/swagger-ui.html>。

### 錯誤格式

所有錯誤都是 RFC 9457 problem detail（`application/problem+json`）。有自己意義的錯誤會有一個 `type`，讓 client 據以分辨：

| 狀態碼 | `type` |
|---|---|
| `400` | `/problems/validation-error`（另含 `errors: [{"field", "detail"}]`）、`/problems/unreadable-body`、`/problems/invalid-alias` |
| `401` | `/problems/invalid-credentials` |
| `403` | `/problems/access-denied` |
| `404` | `/problems/url-not-found` |
| `409` | `/problems/duplicate-alias`、`/problems/duplicate-email` |
| `410` | `/problems/url-expired`、`/problems/url-deactivated` |

其他錯誤——框架錯誤如 `404`/`405`/`415`、缺少或無效的 token（`401`）、限流（`429`）、以及 `500`——都用 `type: about:blank`。`401` 保留 `WWW-Authenticate` header，`429` 保留 `Retry-After` header。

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

停用連結時，會在資料庫 commit **之後**清掉它的兩個 key（short code 和 alias）——如果在 commit 之前清，同時進來的轉址可能把舊資料重新寫回快取。

### 學習筆記

每個任務在 [`docs/learning/`](docs/learning/) 都有一份詳細筆記，記錄考慮過的選項、最後的決定，以及怎麼測試。

## 範圍與已知限制

- **Open redirect**：目的地只允許 `http`/`https`，但不會檢查是不是惡意網站（沒有黑名單、沒有警告頁）。這超出本專案範圍；可能的下一步是把每個新目的地拿去查威脅情資服務，例如 Google Safe Browsing。
- **只支援單一 instance**：限流的 bucket 存在記憶體裡，所以限制是以 instance 為單位；client IP 取自連線的 socket 位址，因為還沒有設定可信任的 proxy。
- **轉址必須有 Redis**：Redis 掛掉時，轉址會失敗，不會退回查資料庫。
- **沒有 refresh token**：登入回應裡的 `refreshToken` 永遠是空字串；15 分鐘後要重新登入。
- **沒有 CORS 設定**：其他來源（origin）上的瀏覽器應用程式目前無法呼叫這個 API。
- 尚未實作：清除過期連結、列出自己的連結、不可列舉的 short code。
