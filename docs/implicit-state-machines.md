# 隱式狀態機盤點

> **日期：** 2026-11-11
> **基準 commit：** `da50f49`（branch `dev`）
> **更新：** 2026-12-01 §10 加註（P4.7-04）；其餘各節仍對應基準 commit。
> **範圍：** `backend/src/main`、`docker-compose*.yaml`、`.github/workflows/`、`ops/backup/`、`docs/url-shortener-analysis.md` 的結構
> **驗證方式：** 只讀原始碼，沒有跑測試，也沒有實測任何 race。行號對應基準 commit，程式碼改動後會漂移。

「隱式狀態機」指的是：系統裡確實有「狀態」和「允許的轉移」，但程式碼沒有用 enum、狀態欄位或轉移表把它寫出來，而是散在布林欄位、nullable 欄位、時間比較、檢查順序、註解或外部服務裡。

這份文件只是盤點，不是任務清單。要不要處理、排在哪裡，由 `docs/url-shortener-analysis.md` 決定。

共 12 個：1–3 是領域狀態，4–8 是執行期，9–12 是維運與流程。

---

## 領域層

### 1. URL 生命週期

**位置：** `domain/model/Url.java:21-36`、`application/service/UrlService.java:126-137`、`:141-160`

```mermaid
stateDiagram-v2
    [*] --> ACTIVE: POST /api/urls
    ACTIVE --> EXPIRED: 時間超過 expiresAt（沒有任何寫入）
    ACTIVE --> DEACTIVATED: DELETE /api/urls/{code}
    EXPIRED --> DEACTIVATED: DELETE /api/urls/{code}
    DEACTIVATED --> DEACTIVATED: 重複 DELETE（204，再清一次 cache）
```

- **編碼方式：** `boolean isActive` + nullable `expiresAt` + 當下時間。兩個欄位有 4 種組合，靠 `findAndCache` 的檢查順序（先停用、後過期）壓成 3 個狀態。「已停用且已過期」回的是 `url-deactivated`，這個決定只存在於 if 的先後。
- **轉移：** `ACTIVE → EXPIRED` 由時間自動推進，資料庫裡沒有任何東西改變。`DEACTIVATED` 是終點，沒有 reactivate；`expiresAt` 建立後也沒有修改的路徑，所以 `EXPIRED` 實際上回不到 `ACTIVE`。
- **各操作怎麼看狀態：** redirect 區分三個狀態（302 / 410 expired / 410 deactivated）；stats 和 deactivate 走 `findByCodeIncludingExpired`，三個狀態一視同仁。
- **縫隙：**
  - `Url.isAvailable()` 沒有任何呼叫端。
  - `Url.isExpired()` 用 `ZonedDateTime.now()`（系統時鐘），`RedisCacheService.set` 的 TTL 用注入的 `Clock`，是兩個時間來源。
- **第二維（擁有權）：** `urls.user_id` nullable 且 `ON DELETE SET NULL`，形成 `OWNED / ORPHANED`。孤兒 URL 沒人能停用或看統計（`Url.isOwnedBy` fail closed），但照常轉址。目前沒有刪除 user 的程式路徑，要手動 SQL 刪 user，或 token 還有效但 user 已不在（`UrlService.java:57` 的 `orElse(null)`）才到得了。

### 2. Cache 項目 × DB 狀態

**位置：** `infrastructure/cache/RedisCacheService.java:41-66`、`:93-103`；`UrlService.java:122-137`、`:141-160`

- **每個 key 的轉移：** `ABSENT → CACHED → ABSENT`。回到 `ABSENT` 的路徑有三條：TTL 到期、`evict`、值讀不懂被當成 miss。
- **組合狀態：** 真正的狀態是「DB 狀態 × cache 狀態」。

  | DB | Cache | 合法？ |
  |---|---|---|
  | ACTIVE | ABSENT | 合法（下一次 redirect 會寫入） |
  | ACTIVE | CACHED | 合法 |
  | DEACTIVATED / EXPIRED | ABSENT | 合法 |
  | DEACTIVATED | CACHED | **非法但到得了**：已接受的 race，上限是 TTL（預設 12h），重複 DELETE 可修復 |
  | EXPIRED | CACHED | 靠 TTL = min(剩餘壽命, 預設) 避免；`ttl < 1` 時刻意不寫 |

- **順序協定：** 必須「commit 之後才 evict」。這是靠 `UrlService.deactivate` **不加** `@Transactional` 維持的，除了註解和測試，沒有東西擋住別人加回去。
- **其他：**
  - 一條 URL 有 short code 和 alias 兩個獨立的 key，各自有自己的 `ABSENT / CACHED`。
  - `set` 內部是 4 路分支：無期限、已過期（改成 delete）、TTL < 1 秒（不寫）、正常。
  - key 前綴的 `v2` 是手動維護的值格式版本號。

### 3. Code 命名空間與序列

**位置：** `UrlService.java:31-47`、`:64-88`、`:162-164`

- **每個字串的轉移：** `FREE → RESERVED（保留字）| 當 short_code | 當 alias`。單向，永遠不回到 `FREE`：軟刪除不釋放 code。
- **序列：** `urls_id_seq` 只進不退。每個 id 是「已領 → 已用」或「已領 → 燒掉」（`isTaken` 跳號、INSERT 失敗後 rollback）。
- **縫隙：**
  - 「這個字串被誰佔了」分散在兩個各自 UNIQUE 的欄位和一個 Java `Set`，跨欄沒有 DB constraint，所以兩條寫入路徑都要記得查另一欄。
  - 剩餘的 race（建立 alias V 與序列剛好產生 V 同時發生）是已接受的，見 `docs/code-review-2026-10-16.md` §F1。
  - 還原備份時要手動推進序列，原因就是這台機器「永不回到 FREE」。

---

## 執行期

### 4. Token bucket

**位置：** `infrastructure/security/RateLimitFilter.java:83-91`、`:105-112`；`infrastructure/config/ClickRecordingConfig.java`

- **狀態：** 每個 `policy:clientKey` 是 `FULL ↔ PARTIAL ↔ EMPTY（429）`，另外有 `EVICTED`（項目不存在）。
- **轉移：** 消耗一個 token 往 `EMPTY` 走，時間經過往 `FULL` 走；補滿後 10 秒被 Caffeine 移除。
- **縫隙：** `EVICTED` 之後的下一個請求等於拿到全新額度。到得了的路徑有三條：補滿後過期（無害）、bucket 數量撐到 10 萬被踢掉、app 重啟（全部歸零，因為狀態只在記憶體）。
- **同型實例：** 全站的 `clickRecordingBudget` 是同一種機器的單一實例，沒有 key。

### 5. 點擊事件管線

**位置：** `interfaces/rest/RedirectController.java:68-78`、`infrastructure/config/AsyncConfig.java:24-30`、`application/service/ClickService.java:27-47`

```mermaid
stateDiagram-v2
    [*] --> CAPTURED: request 執行緒取時間/IP/User-Agent
    CAPTURED --> QUEUED: 進 executor queue（上限 50000）
    CAPTURED --> REJECTED: queue 滿
    QUEUED --> RUNNING: worker 取出
    QUEUED --> LOST: app 重啟
    RUNNING --> DROPPED: 全站預算用完
    RUNNING --> PERSISTED: INSERT 成功
```

- **縫隙：**
  - 事件本身不帶狀態，沒辦法問「這一次點擊後來怎麼了」。
  - 兩種丟棄各有一個 `AtomicLong`（`AsyncConfig.rejectedCount`、`ClickService.clickEventDropCount`），只有前者接到 metric。
  - log 節流（`n == 1 || n % 1000 == 0`）是一個小的計數器狀態機，寫了兩份。
  - `LOST` 沒有任何計數。

### 6. 認證與 JWT

**位置：** `infrastructure/security/JwtAuthenticationFilter.java:24-45`、`JwtTokenProvider.java:31-48`

- **每個 request：** `ANONYMOUS → AUTHENTICATED`（帶有效的 Bearer token）。壞掉或過期的 token 靜默留在 `ANONYMOUS`，之後才由授權規則變成 401。狀態存在 thread-local 的 `SecurityContextHolder`。
- **Token：** `VALID → EXPIRED`（15 分鐘）。沒有 `REVOKED`，也不跟 user 是否還存在連動。
- **變體：** 沒有 `userId` claim 的舊 token 照常通過，只是 log 少一個欄位（observability fail open）。

### 7. Thread-local 與 response commit

**位置：** `infrastructure/logging/RequestIdFilter.java`、`AsyncConfig.java:34-49`

- **MDC（request 執行緒）：** `空 → 有 requestId → 加上 userId → clear`。正確性依賴 filter 順序：`RequestIdFilter` 在最外層，才能用 `MDC.clear()` 連內層放的一起清。
- **MDC（`@Async` 執行緒）：** `submit 當下拍快照 → worker 貼上 → 執行 → 清空`。只在 `TaskDecorator` bean 唯一時成立。
- **Response：** `UNCOMMITTED → COMMITTED` 是 Tomcat 的隱式狀態。commit 之後設定的 header 會被靜默丟掉，所以 `X-Request-ID` 必須在 `filterChain.doFilter` 之前設定。

### 8. DB 交易的 aborted 狀態

**位置：** `application/service/UserService.java:62-69`、`UrlService.java:100-108`

- **轉移：** `ACTIVE → ABORTED`（constraint 違反之後）`→ ROLLED BACK`。
- **規則：** 進入 `ABORTED` 之後只能丟例外離開。在 catch 裡再查 DB 會失敗；吞掉例外則 commit 時丟 `UnexpectedRollbackException`，變成 500。
- **縫隙：** 這個狀態是 PostgreSQL 的，Java 這邊看不到，只存在於註解裡。

---

## 維運與流程

### 9. 啟動與 schema 版本

**位置：** `docker-compose.yaml:75-106`、`backend/src/main/resources/db/migration/`

- **啟動鏈：** postgres healthy、redis healthy → app 的 `/readyz` 通過 → nginx 啟動。由 `depends_on: condition: service_healthy` 串起來。
- **App 內部：** 設定解析（`JWT_SECRET` 等 fail fast）→ Flyway migrate → Tomcat 開始接請求。
- **縫隙：** readiness 不含 Redis，所以存在「healthy 但 Redis 連不上」的狀態，只有實際做一次 redirect 才看得出來。
- **Schema：** Flyway 的 V1→V4 是線性、append-only 的版本機，狀態存在 `flyway_schema_history`。

### 10. CI 與部署

**位置：** `.github/workflows/ci.yml:25-26`、`docker-compose.prod.yaml:11`、`:17`

- **轉移：** `test 通過 → （push 到 main）build arm64 image → 推 sha tag → 手動改 VM 的 IMAGE_TAG → 新版上線`。
- **縫隙：** 「現在部署的是哪一版」只存在 VM 的 `.env`，repo 裡沒有紀錄。rollback 就是把它改回上一個 sha。
- **第二條線：** PostgreSQL image 有自己的 workflow 和 `POSTGRES_IMAGE_TAG`，兩個版本各自前進。
- **更新（2026-12-01，P4.6-03）：** 上面三行是基準 commit 當時的做法。縫隙**部分關閉**：`app` 和 `postgres` 的版本（tag＋digest）改記在 git 的 `docker-compose.versions.yaml`，部署＝一個只改這個檔的 PR（`dev` → `main`），再把檔案 `scp` 到 VM 執行 `up`；它的 git 歷史就是部署紀錄。rollback 先改 VM 上的那份，當天再補 PR。`IMAGE_TAG`／`POSTGRES_IMAGE_TAG` 不再使用。仍然開著：nginx、redis、rclone 三個第三方 image 不在這個檔裡，VM 上跑哪一版沒有紀錄 → P4.7-01。

### 11. 備份與 WAL 封存

**位置：** `ops/backup/daily-backup.sh`、`ops/backup/vm-health.sh`

- **每日備份：** `/start → 等 PostgreSQL 就緒 → full backup → 複製到 vault → 成功 ping`。任何一步失敗都走 `ERR` trap 打 `/fail`。
- **狀態在哪：** 腳本自己不記狀態。真正的狀態（up / late / down）存在 Healthchecks.io；腳本完全沒跑時，靠對方的逾時判定。
- **WAL 封存：** 「是否正在失敗」不是一個欄位，而是由 `pg_stat_archiver` 的 `last_failed_time > last_archived_time` 兩個時間戳推導出來。持續失敗時還有下一階段：queue 超過 4GiB 開始丟 WAL。

### 12. 學習進度

**位置：** `docs/url-shortener-analysis.md` §9

- **Task：** `- [ ]` → `- [x]`。只有學習者能勾（教過 ≠ 做完）。
- **Frontier：** 第一個未勾的 task，由 checkbox 的位置推導，沒有另外記錄。
- **Phase：** 全部勾完 → 跑 phase-review → findings 變成下一個 Hardening phase 的 task 或進 Backlog。

---

## 觀察

- **最值得顯式化的是 #1。** 三個狀態現在由兩個欄位加一個檢查順序決定。用一個由 `(isActive, expiresAt, now)` 推導的 `status` enum 取代，順序就寫在一個地方，新的呼叫端不必自己記得先查哪個。
- **其次是 #5。** 事件沒有任何可觀測的狀態，兩種丟棄各自計數，其中一個沒有 metric，`LOST` 完全沒有數字。
- **#2、#3、#8 的共同點：** 正確性靠「不要做某件事」維持（不加 `@Transactional`、不釋放 code、不在 catch 裡查 DB），保護它們的是註解和測試。
- **#4、#6、#9–#11 是刻意的取捨或框架行為**，列出來是為了知道狀態存在哪裡，不代表需要改。
