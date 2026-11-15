# 🔍 Code Review 報告 — 全專案跨層審查（Phase 4.5 進行中）

> **日期：** 2026-11-15
> **Reviewer：** Claude（Fable 5.2）— `phase-review` skill ＋ `/security-review`
> **範圍：** 整個專案，不只上次 review 之後的變更：`backend/src/main`（70 個 Java 檔中，service、controller、security、cache、persistence、config、domain model／port、請求 DTO 與 validator 逐檔讀過；
> 例外類別、回應 DTO、annotation 定義只看清單）、設定檔與 4 個 migration、兩個 compose 檔、`docker/`、`ops/backup/`、兩個 workflow、`docs/deploy.md`。
> 鎖定四條跨層的線：**快取與交易的競態**、**IP 信任鏈**、**JWT**、**備份還原流程**。
> **對應任務：** `docs/url-shortener-analysis.md` → **Phase 4.6 Hardening Sprint**（P4.6-01 ~ P4.6-03）、Backlog **B-24**、B-05 補充
> **提醒：** 這次是提前做的——P4.5-05（smoke 腳本，進行中）與 P4.5-06（`jwt.expiration`）還沒完成，它們不在本報告重複列出。

---

## 這份報告怎麼用

- **學習者：** 每個 finding 是一個 session 大小的任務。帶著「為什麼重要」去修，不要只抄修法方向。
- **導師（backend-tutor skill）：** 教 P4.6-XX 之前先讀對應章節，用「教學切入問題」開場；「修法方向」只給方向，**程式碼由學習者自己寫**。
  文末「教材地圖」把 findings 對到交易隔離、併發、快取一致性、系統設計四個主題。
- **驗收標準 = 完成的定義。** 全部達成才到 `analysis.md` 勾 checkbox。
- **驗證方式：** 每個位置都回到原始碼讀過。F1、F2 在**本機 compose stack** 實測（image 建於 2026-11-12 22:16 +08:00，晚於 `backend/src` 最後一次變更 `f50a431`；
  依賴升級 `f9d7989` 不在這個 image 裡）。F3 用**隔離的臨時容器**做了一次 mini 還原演練（本機 image、posix repo、amd64），其他觀察的 nginx 項目也用隔離的 compose project 實測。
  F4 依 Spring Boot 3.5.16 的設定 metadata 與 nginx 設定推得，**沒有可觀察的後果可測**（原因見該節）。
  實測留下的資料都已清掉（`users` 19、`urls` 17、`click_events` 50 回到原值；臨時容器與 volume 已刪）；**`urls_id_seq` 從 157 走到 160，退不回去**，無害。
  **沒有對正式站送任何請求。** `./gradlew check`：193/193、spotless、JaCoCo 門檻通過（2026-11-15，`ddee329`）。
- **/security-review**（範圍：`main...dev` 的 4 個 commit ＋ 暫存中的 `scripts/smoke.sh`）：依賴版本升級、一個 action SHA、Dependabot ignore 規則、本機用的 smoke 腳本——
  **沒有信心 ≥ 8/10 的漏洞。** 這個 skill 預設開子代理；範圍很小，這次由 reviewer 直接審。

---

## 總評

四條線裡，**三條的核心都站得住**：這次讀到的大部分「看起來可疑」的地方，回頭查都是已經寫下理由的決策。真正的新問題集中在**兩層之間的交界**——
JWT 與資料庫（F1）、驗證與資料庫值域（F2）、還原流程與 cache（F3）、nginx 與 Tomcat 對 header 的信任（F4）。

以下是驗證過、**不要被「修掉」**的部分：

- **快取與交易：** `UrlService.deactivate` 刻意不加 `@Transactional`、`evict` 在 commit 之後、已停用也照樣 `evict`；`findAndCache` 的順序是停用 → 過期 → `set`，
  所以 cache 裡只會有啟用中的連結；`RedisCacheService.set` 只讀一次時鐘、TTL < 1 秒不寫。兩個 adapter 都用 `saveAndFlush`，UNIQUE 違反才會落在 service 的 `try` 裡。
  stats 用 `readOnly` ＋ `REPEATABLE_READ` 讓兩條查詢看同一張快照。
  **接受的競態（redirect 在 commit 前讀、在 evict 後寫）這次重新算過，維持接受**：它需要「key 當下不在 cache」，而熱門連結幾乎永遠在 cache 裡、命中路徑不寫 cache。
- **IP 信任鏈：** nginx 覆蓋 `X-Forwarded-For`／`X-Forwarded-Proto`；app 用 `native`；Cloudflare 範圍只在 nginx；`real_ip_header` 那行有註解。
  `clientKey` 解析失敗丟例外（保護伺服器）、`maskIp` 解析失敗回 `null`（保護訪客）——方向相反是刻意的。兩者都用 Guava `forString`，不會觸發 DNS。
- **JWT：** secret 沒有 fallback；只用 `verifyWith(...).parseSignedClaims`（不接受未簽章的 token）；`userId` claim 只拿來寫 log，**身分一律用 `sub` 回資料庫查**——
  這個設計是對的，F1 只是其中一個呼叫點查不到人時走錯方向。
- **防濫用：** redirect 的 per-/64 限流 ＋ 全站點擊記錄上限只丟「可以丟的工作」；UA 在擷取當下截斷、IP 遮蔽後才進 queue。
- **備份：** vault 與 repo 分開、restore token 唯讀且不常駐 VM、`archive_timeout=3600`、還原後推進 `urls_id_seq` 的規則。
  這次的 mini 演練證明還原大綱的第 2、3、5 步在機制上可行（詳見 F3）。
- **供應鏈：** image 釘 digest、action 釘 SHA、Dependabot 冷卻期；Dockerfile 的 base image 刻意只寫 tag。

findings 共 5 個：🟠 ×2、🟡 ×1、🧭 ×2。**F1 最優先**（修法小、而且會讓至少 3 個整合測試變紅，越晚修越多）。

---

## 🟠 F1. 帳號列不見之後，還沒過期的 token 能建立「沒有擁有者」的連結，而且沒有人能用 API 停用它（→ P4.6-01）

**位置：** `backend/src/main/java/com/urlshortener/backend/application/service/UrlService.java:57`（`findByEmail(email).map(User::getId).orElse(null)`）；
對照同一個查詢的另外兩個呼叫點：`UrlService.java:145-151`（`deactivate`，找不到人 → 403）、`AnalyticsService.java:64-67`（stats，找不到人 → 403）；
`backend/src/main/java/com/urlshortener/backend/infrastructure/security/JwtAuthenticationFilter.java:28-36`（只驗簽章與效期）；
`backend/src/main/resources/db/migration/V1__create_tables.sql:22`（`user_id … ON DELETE SET NULL`）

**問題：** JWT 驗的是「這顆 token 是我們簽的、還沒過期」，不是「這個帳號現在還在」。三個需要身分的操作都會拿 `sub`（email）回資料庫查人，
但查不到時方向不一致：停用與 stats **拒絕**，建立連結卻**照做**，只是把擁有者記成 `NULL`。本機實測：

| 步驟 | 結果 |
|---|---|
| 註冊、登入拿 token | 201／200 |
| `DELETE FROM users WHERE email = …`（帳號列消失，token 還有 15 分鐘） | `DELETE 1` |
| 同一顆 token `POST /api/urls` | **201**，`{"shortCode":"cK",…}` |
| 資料庫裡那一列 | `user_id IS NULL`、`is_active = true` |
| 同一顆 token `DELETE /api/urls/cK`、`GET …/stats` | **403**、**403** |

這條連結會正常轉址，但 `Url.isOwnedBy` 對 `NULL` 擁有者永遠回 `false`——**沒有任何人能透過 API 停用它**，只剩 SQL。

帳號列什麼時候會消失：
- **管理者刪掉濫用者的帳號。** 而且這裡還有第二個後果：`ON DELETE SET NULL` 讓對方**既有的連結全部留著、照常轉址**，只是變成沒有擁有者。
  「刪帳號」看起來像封鎖，實際上什麼都沒下架；對方手上的 token 在 15 分鐘內還能繼續建立新的無主連結。目前沒有「停用帳號」的 runbook
- 還原資料庫之後（還原點之後註冊的帳號不見了，token 還在）
- `docs/deploy.md` 部署驗收第 4 步的 `DELETE FROM users WHERE email = 'deploy-check@example.com'`（這個帳號沒登入過，沒有實際影響，但它是 runbook 裡現成的刪除路徑）

正式站註冊是關的，目前只有管理者的帳號，所以今天沒有人會受害。但 B-19（匿名建立連結）與重新開放註冊都在 Backlog 的「Must」裡，「處理濫用帳號」到時候是日常操作。

另一個要先知道的事實：**至少 3 個整合測試靠這個行為建立測試資料**——`ForwardedHeadersIntegrationTest.java:36`、`RequestIdHeaderIntegrationTest.java:35`、
`StructuredLoggingIntegrationTest.java:49` 都用不存在的 `nobody@example.com` 呼叫 `generateShortUrl`。修好之後它們會變紅（其餘呼叫點修的時候逐一確認）。

**為什麼重要：** 兩個可以帶走的概念。
① **token 是「簽發當下」的身分快照。** 無狀態的 JWT 換來的是不用每個請求查資料庫，付出的是「撤銷」：帳號被刪、被停用、改密碼，token 都不知道。
能縮短這段時間的只有兩種做法——縮短效期，或在某個地方回去查狀態。本專案選了回去查，那麼**每個查的地方都要回答「查不到怎麼辦」**。
② **同一個問題在三個地方回答，答案就會不一樣。** 兩個 fail closed、一個 fail open，不是誰故意選的，是同一段邏輯寫了三次的結果。
安全相關的判斷要有唯一的出處（checklist「不變式的每條寫入路徑」的授權版）。

**教學切入問題：** 「`JwtAuthenticationFilter` 確認了 token 的哪些事？沒確認哪些事？`generateShortUrl`、`deactivate`、`getUrlStats` 各自在『token 有效、但 `findByEmail` 找不到人』時會怎麼做？
管理者想封鎖一個濫用者，執行 `DELETE FROM users …` 之後，對方的連結會怎樣？對方手上的 token 還能做什麼？」

**修法方向：**
- 先決定「token 有效、帳號不在」代表什麼：401（這顆憑證已經無效，請重新登入）還是 403。三個呼叫點要給一樣的答案——想一下現在 stats／停用回的 403 `access-denied` 對 client 說的是不是實話
- 再決定在哪裡查：留在 service（把「email → 使用者」收成一個地方，查不到就丟例外），或移到 filter（每個帶 token 的請求查一次資料庫；redirect 是公開的，不受影響）。
  後者順便讓「刪帳號」立刻生效而不是等 15 分鐘，代價是失去無狀態。和 B-01（refresh token、撤銷）一起想，寫下理由
- 若會動到 `JwtAuthenticationFilter`：順手把「解析三次」改成解析一次、拿 claims（2026-11-09 其他觀察，token 剛好在兩次解析之間過期會丟出未處理的例外）
- 依賴舊行為的整合測試改成先建立真的使用者（`UrlDeactivationIntegrationTest` 已有現成的做法）
- 寫「停用帳號」的 runbook：**先**停用對方的連結並刪 cache key，**再**處理帳號列；想清楚要不要真的 `DELETE`（`SET NULL` 之後就查不出這些連結是誰建的）
- 補上從 2026-10-16 延續至今、三次 review 都沒做的整合測試：別人的 token 經過真的 security chain 停用／看 stats → 403，連結照常 302

**驗收標準：**
- [ ] 紅燈測試：以不存在的 email 建立連結 → 修前成功、修後被拒絕；HTTP 回應碼與 `type` 符合上面的決策，三個端點一致
- [ ] 整合測試（真 security chain）：別人的 token `DELETE /api/urls/{code}` → 403，之後 `GET /{code}` 仍是 302；stats 同理
- [ ] 原本靠不存在的 email 建資料的整合測試都改用真的使用者，`./gradlew check` 綠
- [ ] `docs/deploy.md`（兩種語言）有「停用帳號」步驟，在本機 compose 上演練過（對方的連結全部 410）
- [ ] 能說出：JWT 驗了什麼、沒驗什麼；「撤銷」在無狀態 token 下為什麼難；為什麼同一個查詢的三個呼叫點必須同方向

---

## 🟠 F2. 正式環境的還原從沒演練過，大綱也沒處理 Redis 與「資料庫回到過去」之後其他層的狀態（→ P4.6-03）

**位置：** `docs/deploy.md`／`docs/deploy.zh-TW.md`「還原正式環境（步驟大綱，還沒演練過）」五個步驟、「目前的缺口」第一條；
`docker-compose.yaml:45-52`（Redis 有 volume `redis_data`，沒有覆寫 `save`）；`backend/src/main/java/com/urlshortener/backend/infrastructure/cache/RedisCacheService.java:47`（TTL 預設 12 小時）

**問題：** 備份做得很完整，但備份存在的目的是「VM 或 volume 消失那天把服務救回來」，而那條路徑從頭到尾沒有人走過。B-16 演練的是「同一台 VM 上的臨時容器」，
正式還原多出來的每一步（新機器、只靠密碼管理器、還原進 compose 的 volume、改 role 密碼、推序列、裝 timer）都只存在文件裡。這是文件自己承認的缺口，但它沒有對應的任務，所以不會被排進進度。

這次做了一個**本機 mini 演練**替大綱排雷（臨時容器、本機的 `url-shortener-postgres:dev`、pgBackRest 2.60.0、posix repo）：建 stanza → 完整備份 → 再寫入 2 筆（WAL 還沒封存）→ 直接殺掉容器 →
還原到全新的 volume（`pgdata` 子目錄事先不存在）→ 用正式環境的 `command` 啟動。結果：

- 還原成功、PostgreSQL 重播 WAL 後切到 timeline 2、`pgbackrest check` 與新的完整備份都通過 → **大綱第 2、3、5 步的機制是對的**
- 備份之後寫入、還沒封存的 2 筆如預期消失（7 筆 → 5 筆）
- 序列在還原後是 38（資料最大 id 是 5）：PostgreSQL 每次預先在 WAL 記 32 個值，所以還原後序列通常會**往前跳**——但遺失區間內超過 32 次 `nextval` 就不夠，runbook 的 `setval(… + 10000)` 仍然必要

沒驗到的：R2、arm64、compose 的 volume 名稱、`ALTER ROLE`、systemd timer、從零準備 VM——這些要在真的機器上做。

讀大綱時另外發現**兩個它沒處理的跨層後果**。資料庫還原之後，資料庫回到過去，但其他層沒有跟著回去：

1. **Redis 還記得未來。** Redis 有 volume，而 `redis:7-alpine` 預設開著 RDB 快照（本機實測 `CONFIG GET save` → `3600 1 300 100 60 10000`），所以 cache 撐得過重啟。
   只有 PostgreSQL 的 volume 壞掉、或用 SQL 把資料列改回來的情況下，Redis 裡的內容和還原後的資料庫對不上，最長 12 小時：還原點之後建立的連結，資料列已經不在，卻還會從 cache 轉址，
   點擊寫入則因為 `url_id` 不存在而失敗。大綱五個步驟裡沒有「清 Redis」。「下架一條連結」那一節知道要 `DEL`，還原這一節不知道
2. **還原點之後的下架會復活。** 最後一小時內（RPO）停用的連結——不論是擁有者自己停用，還是管理者照 runbook 下架的釣魚連結——還原後 `is_active` 又是 `true`。
   沒有任何資料庫以外的地方記錄「下架過哪些 code」，所以還原之後無從得知要重做哪些

**為什麼重要：** 「沒還原過的備份不算備份」講的不是備份檔壞掉，是**還原流程本身是一段沒執行過的程式**——和 P4.5-05「文件裡的指令是沒有測試的程式碼」是同一件事，只是這段程式只會在最糟的那天第一次執行。
第二個概念是**還原的單位是整個系統的狀態，不是一個資料庫**：cache、已經簽出去的 token、已經流傳在外的短碼、已經做過的管理動作，都是狀態。
runbook 已經想到其中一個（推序列），用同一個問法把其他的列完：「資料庫回到一小時前，誰還活在現在？」

**教學切入問題：** 「如果現在這台 VM 不見了，你手上有哪些東西？照 runbook 做，第一個你不確定會不會成功的步驟是哪一步？
還原完成後，資料庫是一小時前的樣子——Redis 是什麼時候的樣子？一小時內你下架的那條釣魚連結，現在是什麼狀態？」

**修法方向：**
- 開一台臨時的 arm64 VM（用完就刪，費用很低），**只用密碼管理器裡的東西**把正式環境還原起來；用 P4.5-05 的 smoke 腳本驗收（這是它的第二個用途）；記下從開始到 smoke 通過花了多久——那就是 RTO，現在沒有人知道這個數字
- 演練用的資料庫不可以往正式的 repository 封存 WAL（runbook 已經寫了理由：另一條 timeline 會污染之後的還原）。想清楚演練機要怎麼設定才碰不到正式 repo——restore token 唯讀是第二道防線，第一道是什麼
- 大綱補上：還原或用 SQL 修資料之後清 Redis（清整個 cache 的代價只是一次 cold cache）；還原點之後的下架要重做，以及「下架紀錄」放在資料庫以外的哪裡
- 把演練中每個和文件不符的地方改回文件（兩種語言），拿掉「還沒演練過」並寫上演練日期；決定下次演練的時間
- `docs/deploy.md` 寫 restore token「絕不放到 VM 上」，但臨時容器的演練步驟把它放在 VM 的 `/dev/shm`——把規則寫成實際遵守的樣子（例如「不常駐」）

**驗收標準：**
- [ ] 在全新的 arm64 機器上、只靠密碼管理器完成還原，smoke 腳本通過；RTO 寫進 `docs/deploy.md`
- [ ] 還原大綱有「清 Redis」與「重做還原點之後的下架」兩步，並寫明下架紀錄放在哪裡
- [ ] 文件與實際步驟一致（兩種語言），「還沒演練過」改成演練日期
- [ ] 能說出：RPO 與 RTO 各是多少、各由什麼決定；為什麼 cache 也是還原要處理的狀態；序列為什麼還原後會往前跳、又為什麼不能靠它

---

## 🟡 F3. `expiresAt` 沒有上限：超出 PostgreSQL 範圍的年份 → 500；同時帶 alias 則回「alias 已被使用」的 409（→ P4.6-02）

**位置：** `backend/src/main/java/com/urlshortener/backend/application/dto/CreateUrlRequest.java:31-33`（只有 `@Future`）；
`backend/src/main/resources/db/migration/V1__create_tables.sql:24`（`expires_at TIMESTAMPTZ`）；
`backend/src/main/java/com/urlshortener/backend/application/service/UrlService.java:101-108`（`alias != null` 時把任何 `DataIntegrityViolationException` 翻成 409）

**問題：** `ZonedDateTime` 的年份可以到 9 位數，PostgreSQL 的 `timestamptz` 只到西元 294276 年。本機實測：

| 請求 | 回應 |
|---|---|
| `{"originalUrl":"https://example.com/far","expiresAt":"+300000-01-01T00:00:00Z"}` | **500** `about:blank`（log：`ERROR: timestamp out of range`，SQLState 22008） |
| 同上，加 `"customAlias":"rv1115far"`（這個 alias 不存在） | **409** `/problems/duplicate-alias`：`Alias rv1115far is already taken` |

第一種是把 client 的輸入錯誤回成伺服器錯誤（catch-all 會寫一筆 ERROR log，上線後這類 500 會觸發告警）。第二種更糟：**回應在說謊**——alias 沒有被使用，client 換再多 alias 都是 409。
409 那一半是已知的 B-10（用猜的翻譯約束違反）；這裡新的是輸入端：過期時間沒有上限。

這是「驗證的上限沒有對齊下游」家族的**第四次**：P3.5-04（`VARCHAR(255)`）、P3.6-01（BCrypt 72 bytes）、P4.5-03（`Location` header），這次是值域。
前三次都是長度，checklist 也只寫了長度的單位——所以這一次沒被清單抓到。

**為什麼重要：** 每個欄位在下游都有兩種上限：**多長**（長度與單位）和**多大**（值域）。型別系統不會幫你對齊它們——Java 的 `ZonedDateTime`、JSON 的字串、PostgreSQL 的 `timestamptz` 是三個不同的值域。
同一類錯誤第四次出現，表示逐個修不夠（同 F5@11-09 的原則：第二次就該修機制）：把「每個輸入欄位對照它的下游」做成一張表，一次查完。
另外，上限應該從**產品**決定，不是從資料庫決定：一條「29 萬年後過期」的連結和「永不過期」沒有差別，卻要每一層都正確處理 6 位數的年份。

**教學切入問題：** 「`expiresAt` 最大可以填多少？Java 這邊的上限是多少？PostgreSQL 的 `timestamptz` 呢？超過時錯誤會在哪一層、以什麼樣子出現？
如果這個請求同時帶了一個沒人用過的 alias，client 會看到什麼？他會怎麼反應？」

**修法方向：**
- 選一個產品上合理的上限（例如從現在起 N 年），理由寫進筆記；比較一下「超過就 400」和「沒填就是永不過期」兩種語意有沒有衝突
- 檢查放哪裡：自訂 constraint（和 `@MaxUrlLength` 同一個模式），或 service 裡用注入的 `Clock`。「現在」是會動的——想清楚測試怎麼固定時間（`@Future` 用的是 validator 的 `ClockProvider`，不是 `ClockConfig` 的 bean）
- 把 `CreateUrlRequest`、`RegisterRequest`、`LoginRequest` 的每個欄位列成一張表：Java 型別／驗證／DB 欄位型別／長度單位／值域——這張表就是機制上的修法，寫進筆記
- B-10 仍然要做：這裡只是拿掉一種會觸發誤譯的輸入

**驗收標準：**
- [ ] 紅燈測試：`expiresAt` 為 `+300000-01-01T00:00:00Z` → 修前 500（帶 alias 時 409）、修後 400 `/problems/validation-error`，訊息說明上限
- [ ] 上限兩側各一個測試；上限的理由寫進筆記
- [ ] 「輸入欄位 × 下游上限」對照表寫進筆記，表中沒有空格
- [ ] 能說出：長度與值域是兩種上限；這是同一家族的第四次，前三次是什麼

---

## 🧭 F4. nginx 只覆蓋了一半的 forwarded header：`X-Forwarded-Host`／`X-Forwarded-Port` 原樣交給 app，而 Tomcat 會相信（→ B-24，在 B-07 或第一個產生絕對網址的功能之前）

**位置：** `docker/nginx/default.conf:17-23`（只覆蓋 `X-Forwarded-For` 與 `X-Forwarded-Proto`）、`:6-7`（沒有 `server_name`，任何 `Host` 都收）；
`backend/src/main/resources/application.yaml:51`（`forward-headers-strategy: native`）；
Spring Boot 3.5.16 設定 metadata：`server.tomcat.remoteip.host-header` 預設 `X-Forwarded-Host`、`port-header` 預設 `X-Forwarded-Port`

**問題：** 信任鏈的規則是「每一層只信直接鄰居，而且鄰居送來的每個值都是它自己寫的」。對 client IP 與協定，nginx 做到了。
但 `native` 讓 Tomcat 的 `RemoteIpValve` 一共讀四個 header，另外兩個 nginx 沒有動——nginx 預設會把 client 送來的 header 原樣轉給後端。
所以 client 帶 `X-Forwarded-Host: evil.example` → nginx 轉傳 → Tomcat 看到請求來自私有網段（nginx）→ 採信 → `request.getServerName()` 變成 `evil.example`。

**今天沒有錯誤的結果**：整個 app 沒有任何地方讀 server name 或 port（redirect 的 `Location` 是資料庫裡的絕對網址、problem 的 `instance` 只有路徑、springdoc 在正式環境是關的）。
這也是沒辦法實測的原因——沒有回應會反映它。這條依設定與原始碼推得，Cloudflare 會不會先濾掉這個 header 也沒有驗證。

會讓它變成問題的功能都在 Backlog 裡：**B-07 OAuth**（Spring Security 預設用請求的 host 組 `redirect_uri`——帶偽造 host 的登入請求會組出攻擊者網域的回呼位址；
provider 的白名單通常會擋下，但不該把自己的防線交給別人的設定）、回應裡加完整的短網址（`https://…/{code}`）、201 加 `Location`、在正式環境打開 springdoc（`servers` 取自請求）。

**為什麼重要：** `Host` 是 client 的輸入，和 `User-Agent` 一樣。任何「用請求裡的 host 組出絕對網址」的程式，都是把攻擊者給的字串放進自己的回應或信件裡
（host header injection：密碼重設信、OAuth 回呼、快取污染）。另一個概念：**信任清單要逐項列舉**——「nginx 會覆蓋 forwarded header」這句話對四個裡的兩個成立，
而文件與註解讀起來像是全部。

**教學切入問題：** 「`forward-headers-strategy: native` 讓 Tomcat 相信哪幾個 header？`default.conf` 寫了哪幾個？剩下的，nginx 會怎麼處理 client 送來的值？
如果之後 `CreateUrlResponse` 要回傳完整的短網址，網域要從哪裡來？」

**修法方向：**
- nginx 對另外兩個 header 也要有明確的立場：覆蓋成自己知道的值，或清空。注意 `$host` 本身來自 client 的 `Host`——沒有 `server_name` 限制時，覆蓋成 `$host` 等於沒覆蓋
- 產生絕對網址時，網域從**設定**來（一個公開網址的設定值），不從請求來——這是最不容易出錯的做法；想一下本機、compose、正式站各自的值
- 和 B-22 一起想：只接受自己網域的 `Host`、其他的直接拒絕
- 測試：`ForwardedHeadersIntegrationTest` 的模式（`RANDOM_PORT`）可以證明 app 這一側；nginx 那一側要在 compose stack 上驗（smoke 腳本可以加一步）

**驗收標準：**
- [ ] app 相信的每個 forwarded header，nginx 都有一行明確的處理；`docs/deploy.md` 的架構表同步
- [ ] 帶偽造 `X-Forwarded-Host` 的請求經過 nginx 後，app 看到的 host 不是偽造值（有測試或記在筆記的實測）
- [ ] 「絕對網址的網域從哪裡來」的決策寫進 PROJECT-NOTES
- [ ] 能說出：為什麼 `Host` 是不可信的輸入，以及 B-07 為什麼是觸發條件

---

## 🧭 F5. cache 只保護「存在、啟用中、而且剛好在 cache 裡」的連結；其他三種請求每次都直接打資料庫（→ 併入 B-05，先量再修）

**位置：** `backend/src/main/java/com/urlshortener/backend/application/service/UrlService.java:118-136`（查不到 → 不寫 cache；停用／過期 → 丟例外、不寫 cache）；
`backend/src/main/java/com/urlshortener/backend/infrastructure/cache/RedisCacheService.java:47`（所有 key 同一個 12 小時 TTL）；
`backend/src/main/resources/application.yaml:17-19`（連線池 10 條，其中最多 4 條給點擊寫入）

**問題：** cache-aside 現在只有一條快的路徑。另外三種請求永遠走資料庫：

| 請求 | 現在的行為 | 業界的名字 |
|---|---|---|
| 不存在的 code | 每次 2 條 `SELECT`（先 `short_code`、再 `custom_alias`），結果不快取 | cache penetration（穿透） |
| **已停用／已過期**的連結 | 每次 1–2 條 `SELECT` 之後回 410，結果不快取 | 同上——而且是最實際的一種 |
| 熱門 key 剛好過期的那一刻 | 同時進來的請求全部 miss，各自查資料庫、各自 `SET` | cache stampede（擊穿） |

第二列值得多想：**一條熱門連結被停用（或下架）的那一刻，它的全部流量從 Redis 轉到 PostgreSQL**，而且不會再回到 cache。
限流是 per-IP 的，擋不住一群真實訪客。這些查詢都走唯一索引、很便宜，目前的流量下不會出事；會先撐不住的大概是 6 條可用連線前面排隊的 Tomcat 執行緒（`connection-timeout` 20 秒）——
但這是推論，**沒有量過**。

這不是現在要修的缺陷，而是 B-05（壓測）該量的東西：目前的 NFR 只寫了「命中時 p99 < 50 ms」，沒有任何一條描述 miss 路徑。

**為什麼重要：** cache 的價值不只是「命中時很快」，還有「miss 時資料庫撐不撐得住」。設計 cache 時要把請求分成幾類、每一類各自回答「這類請求能打到資料庫幾次」。
負面快取（把「不存在」「已停用」也存起來）能解決前兩類，但它帶來新的一致性問題：連結建立後，舊的「不存在」必須失效——這正是 P4-04 的 evict 問題反過來的版本。
先量、再決定值不值得付這個複雜度，是這一課的重點。

**教學切入問題：** 「一條每秒 500 次點擊的連結被停用了。停用前，這 500 個請求各打了什麼？停用後呢？
如果要把『已停用』也放進 cache，建立連結、停用、過期各自要多做什麼？哪一步做錯會讓一條有效的連結回 404？」

**修法方向（在 B-05 內）：**
- 壓測時把三種 miss 分開量：不存在的 code、已停用的 code、冷啟動；記錄資料庫連線池的等待時間（Actuator 的 `hikaricp.connections.pending`）
- 量完再決定要不要做負面快取；要做的話先寫下它的失效規則（哪些寫入要清哪些 key），並重讀 P4-04「evict 在 commit 之後」的理由——它同樣適用
- TTL 加隨機抖動、單一 key 的互斥重建是擊穿的常見解法；同樣先確認量得到問題

**驗收標準（併入 B-05）：**
- [ ] 壓測報告有 miss 路徑的數字（三類分開），以及當時連線池的狀態
- [ ] 「要不要做負面快取」的決策寫進 PROJECT-NOTES，含資料與理由
- [ ] 能說出：穿透、擊穿各是什麼；負面快取會把哪個既有的不變式變難維護

---

## 其他觀察（未列為 finding；有空順手，或在對應任務內處理）

- **nginx 只在啟動時解析一次 `app`**（隔離的 compose project 實測）：單純重建 app 容器會拿回同一個 IP，nginx 照常運作——所以每次部署都沒事。
  但若在舊容器刪掉、新容器建立之間，有別的容器先拿走那個 IP（實驗中刻意安排），新的 app 會換 IP，nginx 繼續連舊位址 → **502**，重建 nginx 才恢復。
  正式站上會加入同一個網路的臨時容器有 `vault-copy`（每天 20:00 UTC）與 `nginx -t` 檢查用的容器。機率低，而且部署驗收第 4 步會看到 502；
  在 runbook 加一句「502 → `docker compose up -d --force-recreate nginx`」即可，B-15 自動化部署時一併處理
- **下架 runbook 的最後一步沒寫「不是 410 怎麼辦」**：`curl` 回 302 代表剛好碰上那個接受的競態（有 redirect 在 `DEL` 之後把舊值寫回 cache），再 `DEL` 一次就好。
  P4-04 寫下的升級條件是「停用被用於緊急下架」，B-17 的 runbook 已經是這個用途——目前由 runbook 的人工複查補上，值得在文件裡寫明
- **Redis 沒有 `maxmemory`**（實測 `0`，不限）：key 的數量上限是連結數 × 2、每個值最多約 2 KB，目前不會長大。B-19 開放匿名建立之後重新估一次
- **`P4.5-05` 進行中的 `scripts/smoke.sh`** 每跑一次會留下一個帳號與一條連結；F2 的還原演練要用它，跑在正式資料上之前先想清楚
- 從前幾次 review 延續、仍未做：根目錄 `HELP.md` 仍被追蹤；`IntegrationTestBase` 的 `@Testcontainers` 仍是 no-op；`Url.isAvailable()`（`Url.java:30`）仍無人呼叫
- **規則檔對照**：`traps.md` 四條寫著「正式站待部署」，但 session log 記錄 2026-11-12 已部署 `sha-10f322b`——已就地更新。
  `CLAUDE.md` 的「Click recording (P3-01)」沒有提到 P4.5-02 之後的 UA 截斷、IP 遮蔽、redirect 限流與全站記錄上限——留給 tutor 系統檢修時一起處理

---

## ✅ 上次 review（2026-11-09）的後續

| 任務 | 結論 | 證據 |
|---|---|---|
| P4.5-01 IPv6 限流 | ✅ 已部署 | `RateLimitFilter.java:122-139` `clientKey`（/64、IPv4-mapped 當 IPv4、解析失敗丟例外）；Caffeine 上限 10 萬筆＋補滿後過期（`:105-112`） |
| P4.5-02 點擊資料 | ✅ 已部署 | `RedirectController.java:86-108` 截斷 512、遮蔽 /24・/48；`ClickService.java:29` 全站上限；redirect policy（`RateLimitFilter.java:61-64`） |
| P4.5-03 `originalUrl` 上限 | ✅ 已部署 | `MaxUrlLengthValidator.java:30` 量 `toASCIIString()`；`CreateUrlRequest.java:22` |
| P4.5-04 依賴更新 | ✅ 已部署 | Boot 3.5.16；`ci.yml` 全部釘 SHA；`docker-compose.prod.yaml:11,17` tag＋digest |
| P4.5-05 README／smoke 腳本 | ⏳ 進行中 | `README.md:115` 仍是 `"customAlias":"docs"`；`scripts/smoke.sh` 尚未 commit |
| P4.5-06 `jwt.expiration` | ⏳ 未開始 | `application.yaml:55`、`JwtTokenProvider.java:21-22` 未變 |

---

## 📋 與「essential backend skills」清單的對照

| 技能領域 | 狀態 |
|---|---|
| 語言與框架 | ✅ `saveAndFlush` 讓約束違反落在 `try` 裡、`Optional` 的組合；⚠️ **`orElse(null)` 把「查不到」變成合法值 → F1** |
| 資料庫 | ✅ MVCC 與隔離等級（stats）、序列、append-only migration；⚠️ **欄位值域 → F3**；⚠️ **`ON DELETE SET NULL` 的後果 → F1** |
| API 設計 | ✅ RFC 9457、冪等的 DELETE；⚠️ **輸入錯誤回 500／說謊的 409 → F3** |
| 系統設計 | ✅ cache-aside、evict 在 commit 後、接受的競態有升級條件；🧭 **miss 路徑沒有設計 → F5** |
| 資安 | ✅ 信任鏈（IP、協定）、secret 無 fallback、防濫用分級；⚠️ **token 活得比帳號久 → F1**；🧭 **`Host` 是不可信輸入 → F4** |
| DevOps | ✅ 備份、離線副本、digest 釘選、告警；⚠️ **還原沒演練、RTO 未知 → F2** |
| Observability | ✅ requestId／Ray ID 貫穿、catch-all 有 log；⏳ 指標（B-20）——F5 的量測需要它 |
| 測試 | ✅ 對的層、前提斷言、mutation；⚠️ **整合測試依賴一個錯誤行為建資料 → F1**；⏳ 擁有權的整合測試（併入 P4.6-01） |
| CS 基礎 | ✅ 單位、取整方向、位址空間粒度；⚠️ **三個型別三個值域 → F3** |

---

## 🧑‍🏫 教材地圖（接下來幾堂概念課可以用的素材）

| 主題 | 用哪些素材 |
|---|---|
| 交易隔離 | stats 的 `REPEATABLE_READ`（做得好的範例）；P4-04 插曲的異常家族；F2 mini 演練（commit 沒進已封存的 WAL，還原後就不存在）可以當 WAL 與持久性的實例 |
| 併發 | 接受的 evict 競態：為什麼熱門連結幾乎不會碰上（命中路徑不寫 cache）；`deactivate` 整列寫回的 lost update（已記錄的候選設計債）；F5 的擊穿 |
| 快取一致性 | F5（穿透、擊穿、負面快取的失效規則）；F2「還原之後 Redis 還記得未來」；下架 runbook 為什麼要 `DEL` 兩個 key |
| 系統設計 | F1（無狀態 token 的代價：撤銷）；F4（信任邊界逐項列舉）；F2（RPO／RTO、還原的單位是整個系統）；nginx 啟動時解析 DNS |

---

## 🗄️ Backlog 同步（已寫入 analysis.md、traps.md、phase-checklists.md）

- **新增 Phase 4.6 Hardening Sprint**（排在 Phase 4.5 之後、Backlog 之前）：P4.6-01（§F1）、P4.6-02（§F3）、P4.6-03（§F2）。
  建議順序：先收完 **P4.5-05 → P4.5-06**，再 **P4.6-01**（修法小，越晚修依賴它的測試越多）→ **P4.6-02** → **P4.6-03**（需要 P4.5-05 的 smoke 腳本；在 B-19 開放給陌生人之前做完）
- **新增 B-24**（§F4）：nginx 覆蓋全部 forwarded header、絕對網址的網域來自設定；B-07 的前置
- **B-05** 描述補上 §F5：三種 miss 路徑分開量，量完再決定負面快取
- `traps.md`：新增 F1–F5 與 nginx DNS 六條；四條「正式站待部署」更新為已部署
- `phase-checklists.md`「每次都查」補四條：身分查不到時的方向、欄位值域、繞過 app 的寫入與還原對 cache 的影響、proxy 轉傳的 header 逐項列舉

---

*此報告由 Claude（Fable 5.2）以 `phase-review` skill 產出，格式沿用 `docs/code-review-2026-07-08.md`：位置／問題／為什麼重要／教學切入問題／修法方向／驗收標準。*
