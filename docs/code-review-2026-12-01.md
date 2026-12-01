# 🔍 Code Review 報告 — B-01 refresh token 與 Phase 4.6 之後的增量審查

> **日期：** 2026-12-01
> **Reviewer：** Claude（Opus 5.5）— `phase-review` skill。同一天稍早由 Sonnet 5.5 跑過一版（未 commit），這一版**從頭重做並取代它**：舊版的四個 findings 全部重新驗證過、都成立；另外補讀舊版跳過的部分，多找到一個 🟠（本版 F1）。
> **範圍：** 上次審查（2026-11-15，`ddee329`）到 `ff90e6b` 之間約 70 個 commit：**B-01**（refresh token、logout、每日清理）、P4.5-05（smoke 腳本與 CI job）、P4.5-06（`jwt.expiration`）、
> **P4.6-01**（token 有效但帳號不在）、**P4.6-02**（`expiresAt` 上限）、**P4.6-03**（還原演練：`docker-compose.versions.yaml`、備份 bucket 名稱改讀環境變數、整份 `deploy.md` 重寫）。
> **讀過的程式（逐檔）：** `backend/src/main` 的 service、controller、security、cache、persistence adapter、config、domain model／port、請求 DTO 與 validator（例外類別與回應 DTO 只看清單）；`application.yaml`、V5 migration；
> 測試讀了 `ArchitectureTest`、`IntegrationTestBase`、`RefreshTokenIntegrationTest`、`SecurityRoutingIntegrationTest`、`AsyncExecutorConfigIntegrationTest`、`CreateUrlRequestValidationTest`，其餘看檔名與行為；
> 設定與維運：三個 compose 檔、`ci.yml`、`dependabot.yml`、`nginx/default.conf`、`scripts/smoke.sh`、`ops/backup/`、`docs/deploy.md` 全文（`deploy.zh-TW.md` 比對關鍵行）。
> **對應任務：** `docs/url-shortener-analysis.md` → 新增 **Phase 4.7**（P4.7-01 ~ P4.7-04）
> **合併 `dev` 後更新（2026-12-01）：** 審查基準 `ff90e6b` 之後，`dev` 上的 `18cd23e`（P4.6-03 Step 5d）刪掉 `deploy.md`／`deploy.zh-TW.md` 的〈Switch … (once)〉（各 41 行）、改了 `CLAUDE.md` 的 Deployment／Backups 段、勾了 P4.6-03。
> 本報告的 `deploy.md` 行號已改成合併後的版本；F4、F5 與「上次審查追蹤」已依此更新。

---

## 這份報告怎麼用

- **學習者：** 每個 finding 是一個 session 大小的任務。F1 的重點是「正式站跑的每一個 image，誰會把新版送來、版本記在哪裡」；F2 的重點是「為什麼 UPDATE 看不到同時 INSERT 的那一列」——先自己推導，再看修法方向。
- **導師（backend-tutor skill）：** 教 P4.7-XX 之前先讀對應章節，用「教學切入問題」開場；「修法方向」只給方向，**程式碼由學習者自己寫**。
- **驗收標準 = 完成的定義。** 全部達成才到 `analysis.md` 勾 checkbox。
- **驗證方式：**
  - `./gradlew check`（2026-12-01，乾淨工作區 `ff90e6b`）：**270 個測試、0 失敗**，spotless 與 JaCoCo 80% 門檻都過。
  - F2 在**拋棄式 `postgres:16` 容器**重現（兩個 session、各自的交易）。重現的是 app 送出的**兩條 SQL 語句**在 READ COMMITTED 下的互動，不是走過整個 app；
    app 沒有改隔離等級（`Isolation` 只出現在 `AnalyticsService`），語句順序由 `AuthService.java:56-63` 與 `:68-112` 讀出。
  - F1 依 compose 的預設 `pull_policy`（`missing`：本機已有同名 image 就不拉）、`deploy.md` 每個 `pull` 指令、`dependabot.yml` 推得；**沒有查 VM 上實際的 nginx／redis 版本**（沒有連線）。Dependabot 支援 compose 檔依 [GitHub changelog 2025-02-25](https://github.blog/changelog/2025-02-25-dependabot-version-updates-now-support-docker-compose-in-general-availability/)。
  - 另量了一個數字（`COUNT(*)` 的成本，見「其他觀察」）。實驗用的 3 個容器與 4 個匿名 volume 都已刪除；**沒有碰學習者的 compose stack、沒有對正式站送請求、沒有登入 VM**。

---

## 總評

這個區間的程式碼品質比上次更好：B-01 是一次從零設計的安全功能，**核心機制全部站得住**——逐行讀完沒有找到能讓 token 被冒用的缺陷。真正的問題有兩類：
**「正式站跑什麼」只管到一半**（F1：P4.6-03 把自己建的兩個 image 收進 git，第三方的三個 image 沒有版本、沒有人更新），以及 **B-01 的兩個邊緣**（F2 撤銷與並發寫入的交界、F3 偵測沒有訊號）；
其餘是演練收尾時文件與規則檔沒有跟上（F4、F5）。

以下是驗證過、**不要被「修掉」**的部分：

- **refresh token 的設計：** 資料庫只存 SHA-256（`AuthService.java:122-131`）；換新是一條**帶條件的 UPDATE，看 row count 決定**（`SpringDataRefreshTokenRepository.java:13-16`），
  不是先查再改，8 執行緒的測試釘住；新 token 沿用 `family_id` 與 `expires_at`（登入最長 7 天）；所有失敗只有一種 401；`noRollbackFor` 的限制寫在註解裡、由 `RefreshTokenIntegrationTest` 釘住；
  `RefreshRequest`／`LogoutRequest`／`TokenPair` 的 `toString` 全部遮罩（Spring MVC 的 DEBUG log 會印出參數的 `toString`，這不是多餘的）；logout 對未知 token 也回 204（RFC 7009）。
- **清理 job 的保守度：** 只刪 `expires_at` 早於 7 天前的列，不刪「用過但還沒過期」的列（reuse 偵測要讀它）；`@EnableScheduling` 有整合測試守著；用 cron 不用 `fixedDelay`。
  加了 `@EnableScheduling` 之後 context 裡多一個 `ThreadPoolTaskScheduler`，`@Async` 仍然走 Boot 的 `applicationTaskExecutor`（它同時登記了 `taskExecutor` 這個名字）——點擊寫入的有界 queue 沒有被換掉。
- **限流：** refresh／logout 各自有 policy 和獨立 bucket 名稱；`RateLimitFilter` 仍是 `new` 出來的、不是 `@Component`（ArchUnit 守著）。
- **P4.6-01：** 「查不到帳號」只有 `UserService.getAuthenticatedUser` 一個出處，三個呼叫點同方向；handler 刻意走 `problemWriter`，和 token 過期的 401 一模一樣。
- **P4.6-02：** `MaxYearsFromNowValidator` 明寫 `atZone(ZoneOffset.UTC)`（不用 validator 預設的 JVM 時區）；測試釘在邊界的 `+0 s` 與 `+1 s` 兩側；筆記的對照表包含 `refreshToken`。
- **設定的啟動驗證：** `JwtProperties`（`5m`～`1h`）、`RefreshTokenProperties`（`1h`～`30d`）；`jwt.secret` 仍留在 `@Value`、沒有 fallback。
- **熱路徑沒有退步：** redirect 仍是 cache → DB（停用 → 過期 → 才寫 cache）；`URI.create` 成功才記點擊；IP 遮蔽、UA 截斷都在 request 執行緒上；`RedisCacheService.set` 只讀一次時鐘。
- **P4.6-03 的方法：** 演練抓到約 20 分鐘的錯誤並全部寫回文件；部署版本從「VM 的 `.env`」搬進 git（`docker-compose.versions.yaml`），解決了「正式站跑哪一版只有 VM 知道」的縫隙——F1 是把同一個原則推到剩下的三個 image；
  下架 runbook 的「先寫一行再做」、重放時整份重做（冪等）；`needs: [test, smoke]` 讓冒煙測試成為出貨門檻。
- **供應鏈：** action 全釘 SHA、自建 image 釘 digest、Dependabot 冷卻期——沒有退步。

findings 共 5 個：🟠 ×2、🟡 ×3。**F1 最優先**（暴露時間沒有上限：在它修好之前，nginx 不會收到任何修補）；F2 是唯一的程式正確性問題，修法很小。

---

## 🟠 F1. 正式站的五個 image 只有兩個有版本紀錄：nginx、redis、rclone 是浮動 tag，沒有人會更新它們，也沒有人記得 VM 上是哪一版（→ P4.7-01）

**位置：** `docker-compose.yaml:46`（`redis:7-alpine`）、`:96`（`nginx:1.30-alpine`）；`docker-compose.prod.yaml:60`（`rclone/rclone:1.75.2`）；
`docker-compose.versions.yaml:5-9`（只有 `app`、`postgres`）；`.github/dependabot.yml`（四段：`/docker/postgres`、`/backend` 的 gradle 與 docker、github-actions——沒有 compose 檔）；
`docs/deploy.md:138`（部署只 `docker compose pull app`）、`:574`（`pull postgres`）、`:83`（「Every file here comes from `main`, and `main` is what production runs」）；
`.github/workflows/ci.yml` 的 `smoke` job（`docker compose up -d --build --wait`，只讀 base compose）

**問題：** compose 對沒有 `build` 的服務，預設 `pull_policy: missing`——本機已經有 `nginx:1.30-alpine` 這個名字，`up` 就直接用，不會去拉新的。整份 runbook 只有兩個 `pull`，都指定了服務名（`app`、`postgres`）。所以：

| image | 對外暴露 | 誰會把新版送來 | 版本記在哪 |
|---|---|---|---|
| `app`、`postgres` | — | CI＋部署 PR；Dependabot（postgres） | `docker-compose.versions.yaml`（tag＋digest） |
| `nginx:1.30-alpine` | **終結 TLS、解析每一個來自 Cloudflare 的請求** | 沒有 | 沒有 |
| `redis:7-alpine` | 內網 | 沒有 | 沒有 |
| `rclone/rclone:1.75.2` | 持有備份與 vault 的 R2 token | 沒有 | 沒有（版本 tag 可被重新推送） |

後果有三個，都不會報錯：
1. **修補永遠不會到。** nginx 1.30 出了修補版、Alpine 修了 openssl——VM 上的 nginx 停在第一次被拉下來的那一版，直到某天有人碰巧跑了一次不帶服務名的 `docker compose pull`
   （`decisions.md` 記載 2026-11-30 換 GHCR token 時用 `docker compose pull` 驗證過，沒寫有沒有帶服務名——VM 上的 nginx 是哪一版，取決於這類偶然，不是任何流程的結果）。
2. **不帶服務名的 `pull` 會在意料之外的時候升級。** 拉到新 image 之後，下一次部署 app 的 `docker compose up -d --wait` 會**順便重建 nginx 和 redis**——升級混進了 app 的部署，出事時分不出是誰，而且**退不回去**：舊版的 digest 沒有記在任何地方。
3. **「`main` 就是正式站」對這三個 image 不成立。** P4.6-03 的還原演練在全新 VM 上拉到的是「演練當天」的 nginx 與 redis，不是正式站跑的那一版；CI 的 `smoke` 每次也拉最新的——**smoke 驗過的 nginx 和正式站跑的可能不是同一個**。
   測試基底同樣是浮動 tag（`IntegrationTestBase.java:34,37` 的 `postgres:16`、`redis:7`），這一點 2026-11-09 已記過、影響較小。

**為什麼重要：** 釘版本有兩個目的——**可重現**（同一份設定在 CI、還原、回滾得到同一個東西）與**可更新**（新版以一個看得見、可回退的變更進來）。浮動 tag 兩個都失去：今天它讓你「不用管」，代價是你不知道自己在跑什麼。
P4.5-04 與 P4.6-03 已經為自己建的 image 把兩件事都做到了；這個 finding 是把「正式站跑的**每一個** image：誰送新版來、記在哪」這個問題問完。「依賴更新」不只是程式庫，執行期的每個容器都是依賴。

**教學切入問題：** 「正式站上現在跑著五個容器。每一個，回答兩件事：它的新版本會經由什麼路徑來到 VM？如果它出了問題要退回上一版，上一版是哪一個 digest、記在哪裡？
`docker compose up -d` 什麼時候會去拉新的 `nginx:1.30-alpine`？演練機上的 nginx 和正式站的是同一個嗎？」

**修法方向：**
- 三個 image 都改成**完整版本 tag＋digest**（例如 `nginx:1.30.x-alpine3.yy@sha256:…`），放進 git。放在 base `docker-compose.yaml` 的話本機、CI、正式站一起生效；放在 `docker-compose.versions.yaml` 則只管正式站——兩種各有代價，寫下選擇。
- 用 Dependabot 的 `docker-compose` ecosystem 讓新版以 PR 進來（同樣 `cooldown: 7`；redis 想清楚 major 要不要比照 postgres 忽略）。**先查證它會不會掃到這幾個檔名**（官方文件沒寫清楚）。
- **注意 `traps.md`「釘選的兩個反直覺」**：只釘浮動 tag 的 digest（`nginx:1.30-alpine@sha256:…`）時，Dependabot 可能壓掉「tag 不變、只有 digest 變」的 PR，image 會默默凍住——這正是 `backend/Dockerfile` 刻意不釘 digest 的原因。所以要釘**不會移動的完整版本 tag**，讓每次更新都是 tag 的變更。
- 部署 runbook：這三個 image 的更新怎麼部署（`pull <service>`、`up -d <service>`、怎麼驗證、怎麼回退）；以及**禁止**不帶服務名的 `docker compose pull`（或寫明它的後果）。
- rclone 持有 R2 token：釘 digest 也是在保護那兩把 token（被重新推送的 image 可以把環境變數送出去；`vault-copy` 的環境裡沒有 `BACKUP_CIPHER_PASS`，所以備份內容本身仍是加密的）。

**驗收標準：**
- [ ] 正式站的每個 image 都在 git 裡有 tag＋digest；`docker compose config --images` 在正式站的 `COMPOSE_FILE` 下沒有任何沒釘 digest 的行
- [ ] 至少一個第三方 image 的更新以 Dependabot PR（或寫下的替代流程）走過一次：PR → CI `smoke` 用新版跑過 → 部署 → 驗證
- [ ] `docs/deploy.md`（兩種語言）有第三方 image 的更新與回退步驟；`decisions.md` 記下「pin 放哪個檔」的選擇與理由
- [ ] 能說出：`pull_policy: missing` 為什麼讓浮動 tag 在 VM 上變成「凍住」、在 CI 與還原時變成「最新」；為什麼只釘浮動 tag 的 digest 不夠

---

## 🟠 F2. `logout` 與同時進行的 `refresh` 重疊時，logout 回 204，但新簽出的 refresh token 仍然有效（→ P4.7-02）

**位置：** `backend/src/main/java/com/urlshortener/backend/application/service/AuthService.java:56-63`（`logout`：`findByTokenHash` → `revokeFamily`）；
對照 `:68-93`（`refresh`：`markUsed` 先鎖住舊列，`:109` 的 `save` 才插入新列，交易在方法結束時才 commit）；
`backend/src/main/java/com/urlshortener/backend/infrastructure/persistence/SpringDataRefreshTokenRepository.java:18-20`（`revokeFamily` 是單一 `UPDATE … WHERE family_id = ? AND revoked_at IS NULL`）

**問題：** PostgreSQL 預設的 READ COMMITTED 下，一條 `UPDATE` 只看得到**語句開始那一刻已經 commit 的列**。被別人鎖住的列，它會等對方 commit 後重新檢查；但對方**同時插入、尚未 commit 的新列**不在它的快照裡，檢查不到。
兩條交易這樣重疊時：

| 時間 | T1：`refresh(A)` | T2：`logout(A)` |
|---|---|---|
| 1 | `markUsed(A)`：A 的 `used_at` 被寫、**A 被鎖住** | |
| 2 | `save(B)`：插入新 token B（同一個 family），**還沒 commit** | `findByTokenHash(A)` → 找到 |
| 3 | | `revokeFamily(family)`：語句開始，快照裡**沒有 B**；碰到被鎖的 A → **等待** |
| 4 | commit：A 已用、B 有效 | 解除等待、重新檢查 A（仍 `revoked_at IS NULL`）→ 更新 A；**B 不在這條語句的範圍內** |
| 5 | | 回 **204** |

拋棄式 PostgreSQL 16 實測（兩個 session，T1 在 `INSERT B` 之後 `pg_sleep(3)` 再 `COMMIT`，T2 在第 1 秒送出同一條 `UPDATE`），結束後：

```
 token_hash | used | revoked
------------+------+---------
 A          | t    | t
 B          | f    | f        ← logout 成功了，B 沒被撤銷、沒用過
```

後果：使用者按了登出、得到 204，**那個登入其實還活著**——持有 B 的一方可以繼續 refresh，一路到 `expires_at`（最長 7 天）。
現實的觸發：兩個分頁，一個剛好在自動換新、另一個按登出；或者偷到 token 的人和受害者的登出同時發生（要精準撞進這個毫秒級視窗，所以機率很低——但「登出要能登出」正是 B-01 的契約）。

**對比兩條相鄰的路徑：** reuse 偵測（`:73-82`）**不會**漏——第二個請求的 `markUsed` 等到 T1 commit 才回 0，之後的 `findByTokenHash` 與 `revokeFamily` 是**新的語句、新的快照**，看得到 B。
`docs/deploy.md:707`（*Disable an account* 第 3 步）已經知道這個視窗：「a refresh that was in flight while step 1 ran … can commit a new token after the `UPDATE` has read the table」，所以 runbook 補一次 `UPDATE`。
同一個競態，runbook 補了、程式沒補。

**為什麼重要：** 「撤銷全部」和「同時新增」是一對經典的競態：撤銷只能蓋住它**看得到**的列。READ COMMITTED 保證的是「每條語句看到一致的快照」，不是「語句執行期間世界不動」。
可以帶走的規則：**一個要涵蓋「集合」的寫入（撤銷全部、刪除全部、計數後決定），必須讓會往集合裡新增成員的交易先結束，或排在它後面。**
這跟 P4-04「`evict` 要在 commit 之後」是同一類問題——先後順序決定誰看得到誰。

**教學切入問題：** 「T2 的 `revokeFamily` 在等 A 的鎖。它等完之後，重新檢查的是哪些列？T1 插入的 B 為什麼不在裡面？
把 `refresh` 裡 reuse 偵測的 `findByTokenHash` → `revokeFamily` 放進同一張時間表，為什麼那條路徑不會漏？如果要讓 logout 也不會漏，T2 要在哪個時間點才『開始』它的 UPDATE 語句？」

**修法方向：**
- 讓 logout 的 `revokeFamily` **在競爭中的 refresh 提交之後才開始**。最小的做法是先鎖住出示的那一列（`SELECT … FOR UPDATE`，Spring Data 的 `@Lock(PESSIMISTIC_WRITE)` 加在查詢上）：它會等 T1 commit，之後的 `revokeFamily` 是新語句、看得到 B。想一下 `@Modifying` 的 `clearAutomatically` 與這把鎖的先後。
- **不要**靠提高整個專案的隔離等級（`SERIALIZABLE` 會讓其他路徑開始丟序列化失敗）；也不要「revoke 兩次」——第二次仍可能被新的 refresh 超車，只是視窗變小。
- 想清楚 `refresh` 那一側需不需要動：`markUsed` 的條件式 UPDATE 已經讓兩個 refresh 互斥；只有 logout（以及未來任何「撤銷整個 family」的入口，例如「登出所有裝置」）需要這個順序保證。
- 測試要**自己控制交易的重疊**：兩個 `TransactionTemplate` ＋ `CountDownLatch`（T1 在 `save` 之後暫停、T2 在另一個執行緒呼叫 logout、再放行 T1）。隨機撞 8 個執行緒不穩定，而且常常綠。
- `docs/deploy.md:707` 的 runbook 補償維持原樣（它保護的是另一條路徑）。

**驗收標準：**
- [ ] 紅燈測試：T1（refresh）在插入新 token 之後暫停，T2（logout）同時進行，T1 放行後——修前新 token 仍可 `refresh`（或 `revoked_at IS NULL`）、修後 401／已撤銷
- [ ] 既有的 `refresh_shouldLetExactlyOneOfConcurrentRequestsSucceed`、`logout_shouldEndTheWholeLogin_evenWhenAnOlderTokenIsPresented` 仍綠
- [ ] 程式碼註解寫下為什麼要先鎖（一句：「`revokeFamily` 看不到同時插入的列」），而不是只寫「加鎖」
- [ ] 能說出：READ COMMITTED 下一條 UPDATE 看得到哪些列、被鎖的列重新檢查時又是什麼規則；為什麼 reuse 偵測那條路徑本來就安全

---

## 🟡 F3. reuse 偵測是這個系統唯一的「token 被偷」訊號，但它觸發時沒有留下任何痕跡（→ P4.7-03）

**位置：** `backend/src/main/java/com/urlshortener/backend/application/service/AuthService.java:73-82`（偵測到重放 → `revokeFamily` → 丟 `InvalidRefreshTokenException`）；
整個 `AuthService.java` 沒有 logger（`@Slf4j` 全專案只在 `ClickService`、`RefreshTokenCleanupService`、`RedisCacheService`、`GlobalExceptionHandler`、`AsyncConfig`）；
`GlobalExceptionHandler.java:90-93`（這個例外只轉成 401，不記 log）

**問題：** 下面三種情況，app 的 log 裡**完全一樣**（什麼都沒有；nginx 只有一行 `POST /api/auth/refresh … 401`）：
① 使用者的 token 過期了、② 有人亂猜 token、③ **已經換過的 token 又被出示，整個 login 因此被撤銷**。
第三種就是 RFC 9700 §4.14.2 要偵測的「兩方持有同一顆 token」——要不是 token 被偷，就是 client 重送、兩個分頁搶著換（`decisions.md` 已接受這個代價：沒有 grace period）。後果：
- 有人的 token 被偷了，**營運者不會知道**；整個機制的價值只剩「被偷的人悄悄被登出」。
- `decisions.md` 為「無 grace period」寫的升級條件是「使用者回報被誤登出」——但沒有任何資料能說這種事每週發生一次還是一百次，也分不出誤報與真偷。
- 使用者說「我被登出了」，營運者能查到的只有 401 的次數。

**為什麼重要：** 偵測型的安全機制有兩個產出：**動作**（撤銷）與**訊號**（讓人知道發生了）。只有動作沒有訊號，就無法調整門檻、無法事後鑑識，也分不出攻擊與誤報。
這也是 B-20（metrics）最好的第一個指標：離散、罕見、一發生就值得看。

**教學切入問題：** 「使用者說昨天被登出了。你手上有 nginx 的存取 log 和 app 的 JSON log。你能查出他的 login 是被撤銷、過期、還是從沒存在過嗎？你要在 `AuthService` 的哪一行、記什麼欄位，才能回答？有哪些欄位**絕對不能**記？」

**修法方向：**
- 只在 reuse 偵測那個分支記一行（等級想一下：WARN；它不是 app 的錯誤，但值得被看到）。欄位選 `familyId`、`userId`——**不要記 token 原文，也不要記它的雜湊**。`requestId` 由既有的 MDC 自動帶上。
- **不要**替「過期」「未知」也各記一行：未知 token 是匿名的任意字串，每個都會變一行 log；想看分布用 DEBUG，或等 B-20 的 counter。
- 日誌欄位名稱是契約（CLAUDE.md「Structured logging」）：新欄位要不要加進 `StructuredLoggingIntegrationTest` 釘住，寫下決定。
- 測試：既有的 `refresh_shouldRevokeTheWholeFamily_whenUsedTokenIsReplayed` 加上對 log 輸出的斷言（`OutputCaptureExtension` 或 Logback 的 `ListAppender`），並斷言輸出**不含** token 原文。
- B-20 做的時候把它變成 counter；這個任務只做 log。

**驗收標準：**
- [ ] 重放已用過的 token → 恰好一行 WARN，含 `familyId`、`userId`；過期、未知、第一次使用都**沒有**這一行
- [ ] 測試斷言 log 不含 token 原文（也不含 `tokenHash`）
- [ ] `docs/deploy.md` 的 Logs 一節加一句：怎麼用 `requestId` 從 nginx 的 401 找到這一行
- [ ] 能說出：為什麼偵測要同時產出動作與訊號；為什麼過期、未知不記

---

## 🟡 F4. runbook 的規則說「restore token 絕不放到 VM 上」，而同一份 runbook 的步驟把它放在 VM 的 `/dev/shm`（→ P4.7-04）

**位置：** `docs/deploy.md:248`、`docs/deploy.zh-TW.md:248`（「…no expiry, **never on the VM**」「…不設到期、**絕不放到 VM 上**」）；
對照 `docs/deploy.md:262-263`（*Restore into a side container*：`install -m 600 /dev/null /dev/shm/restore.env && nano …`）、`:322`（表格：`/dev/shm/restore.env` 放 restore token）、`:403`（*Restore production* 第 4 步）；`:501`（第 10 步 `rm /dev/shm/restore.env`）

**問題：** 2026-11-15 的 F2 就點出這一條（「把規則寫成實際遵守的樣子（例如『不常駐』）」），是 P4.6-03 的修法方向之一；演練改寫了整份 runbook，這一行沒被碰到。現在文件的**第一條規則**被它自己的步驟違反。
失效情境：真的出事那天，讀者依第 248 行相信 token 不能出現在 VM 上 → 要嘛卡住（不知道還原要在哪裡跑），要嘛開始自己判斷「這條規則哪些可以不守」。
規則被自己的步驟違反時，讀者學到的是「這份文件的規則可以選擇性地遵守」——正是安全規則最需要避免的事。
實際遵守的規則其實很清楚（`:318-323` 已經寫了一半）：token **不進 `.env`、不寫進磁碟**，只存在 `/dev/shm`（RAM，重開機就沒了），用完刪掉。

**為什麼重要：** 文件裡的規則是沒有型別檢查的斷言（P4.5-05「文件裡的指令是沒有測試的程式碼」，這次是文件自己和自己對不起來）。演練後逐條拿規則對照步驟，是最便宜的檢查。

**教學切入問題：** 「第 248 行說 token 絕不放在 VM 上。第 262 行把它放在哪裡？那個位置和 `.env` 的差別是什麼——如果 VM 在還原中途被重開機，兩者各剩下什麼？你想保護的是『token 不被偷』還是『token 不在 VM 上』，兩者是同一條規則嗎？」

**修法方向：**
- 把規則改成實際遵守的樣子（例如：「不進 `.env`、不寫進磁碟；還原期間只放在 `/dev/shm`，完成後刪除」），英文與中文**同時**改。
- 順手對照 `:586` 的 Expiry 表與 Backups 一節對 token 的描述，確認三處同一個說法。
- 和 F5 一起做：同一個任務收掉「演練之後沒跟上的文件」。

**驗收標準：**
- [ ] `grep -n "never on the VM\|絕不放到 VM" docs/deploy*.md` 沒有輸出，新的說法與第 262、322、403、501 行一致
- [ ] 兩種語言行數與章節仍一致（`wc -l` 相同、heading 數相同）
- [ ] 能說出：「不在 VM 上」與「不寫進磁碟」各防什麼；為什麼 `/dev/shm` 屬於後者

---

## 🟡 F5. 部署機制換了，規則檔還在描述舊的（`IMAGE_TAG`、`deploy-history.log`）（reviewer 已改 `decisions.md`、`analysis.md` B-15；`CLAUDE.md` 部署段已在 Step 5d 改好，剩兩處；→ P4.7-04）

**位置（審查基準 `ff90e6b`；`CLAUDE.md` 的兩行已由 `18cd23e` 改掉，見下方修法方向）：** `CLAUDE.md:69`（「The VM pins tag **and** digest: `image: …:${IMAGE_TAG}@${IMAGE_DIGEST}` … copy both from the Summary … Each deploy appends a line to `deploy-history.log` on the VM」）、`CLAUDE.md:70`（「prod pins `…-postgres:${POSTGRES_IMAGE_TAG}@${POSTGRES_IMAGE_DIGEST}`」）；
`.claude/skills/backend-tutor/references/decisions.md:383-385`（P4.5-04 的決定仍寫 `${IMAGE_TAG}`、`deploy-history.log`）；`docs/url-shortener-analysis.md` B-15（「a manual `IMAGE_TAG` edit on the VM」）；
`docs/implicit-state-machines.md:146-148`（「手動改 VM 的 IMAGE_TAG」「現在部署的是哪一版只存在 VM 的 `.env`」）。實際現況：`docker-compose.prod.yaml:11,17` 把 `image` 清空，版本只在 `docker-compose.versions.yaml`，部署＝一個改那個檔的 PR，`deploy-history.log` 不再寫入（`docs/deploy.md:68`）。

**問題：** 每個 session 都先讀 `CLAUDE.md`，tutor 也把 `decisions.md` 當「已定案」。照它們做的下一個人（或模型）會叫學習者「在 VM 的 `.env` 改 `IMAGE_TAG`」——新的 compose 已經沒有任何地方讀它，
部署看起來成功（`up -d` 沒有報錯）、實際跑的還是舊 image。2026-11-15 審查「規則檔對照 repo」抓過同一類問題（當時是服務清單與 P4.5-02 之後的點擊記錄）。

**為什麼重要：** 規則檔是寫給**下一個沒有記憶的讀者**的——它們和程式碼一樣會因為重構而過期，卻沒有測試。一個機制被取代時，**同一個 PR 要搜尋舊名字**（`rg 'IMAGE_TAG|deploy-history'`），這就是它的測試。

**教學切入問題：** 「你剛把版本從 `.env` 搬到 `docker-compose.versions.yaml`。哪些檔案還提到舊的做法？你用什麼指令列出它們？哪一個是『歷史紀錄、應該保留』，哪一個是『現況描述、必須改』？」

**修法方向（已做 / 待做）：**
- ✅ `decisions.md:383-385` 就地註明已被 P4.6-03 Step 5 取代（`decisions.md` 不是 SKILL.md，維持「過時就地更新」的維護規則）。
- ✅ `analysis.md` B-15 的現況描述改掉。
- ⬜ **`CLAUDE.md`：reviewer 沒有改；學習者在 Step 5d（`18cd23e`）改了 Deployment／Backups 段，第 1–3 處已涵蓋，剩第 4、5 處。** 改 `CLAUDE.md` 要學習者同意。原本的五處提案（舊 → 新，其餘字句不動）：
  1. ✅（`18cd23e`）Deployment 段：「…prints *Deploy values* (tag + digest)… The VM pins tag **and** digest (P4.5-04): `image: …:${IMAGE_TAG}@${IMAGE_DIGEST}` … copy both from the Summary … Each deploy appends a line to `deploy-history.log` on the VM, which a rollback reads.」
     → 「…prints *Deploy values* (the whole `image:` line)… Production pins tag **and** digest (P4.5-04) in `docker-compose.versions.yaml` (P4.6-03) … copy the line from the Summary … A deploy is a pull request that changes one line of that file, then `scp` from `main` and `up` on the VM; the file's git history is the deploy log and a rollback reads it. `main` is what production runs, and a restore rebuilds from `main` alone.」
     （F1 修好之前，「`main` is what production runs」只對 `app`、`postgres` 成立——修 F1 時記得回來改這句。）
  2. ✅（`18cd23e`）同一段：`docker-compose.prod.yaml` is an override (`build: !reset null`, → 加上 `image: !reset null` — the images come from the versions file —,
  3. ✅（`18cd23e`）Backups 段：`prod pins …:${POSTGRES_IMAGE_TAG}@${POSTGRES_IMAGE_DIGEST}` → `prod pins …:sha-x@sha256:… in docker-compose.versions.yaml`
  4. ⬜ Backups 段：「Restoring production must advance `urls_id_seq` before reopening」→ 補上 P4.6-03 的定案：還原後、app 接流量之前要推進序列、**撤銷所有 refresh token**（`refresh_tokens` 還原自過去，換 `JWT_SECRET` 碰不到它）、`FLUSHDB`、重放密碼管理器裡的下架紀錄；restore token（唯讀）只在還原期間放 `/dev/shm`
  5. ⬜ 「Read before working」：把 `docs/code-review-2026-12-01.md` 放在最前面當 latest
- ⬜ `docs/implicit-state-machines.md` 第 10 節：「縫隙」那一行現在是**錯的**（版本現在記在 git 裡）——這是 P4.6-03 關掉的縫隙，值得改成「已關閉」並說明怎麼關的。它是分析文件、不是規則檔，留給學習者決定怎麼改。
- 以後換機制的 PR：在 PR 描述附上 `rg` 的輸出。

**驗收標準：**
- [ ] `rg -n 'IMAGE_TAG|IMAGE_DIGEST|deploy-history' CLAUDE.md .claude/ docs/url-shortener-analysis.md` 只剩「歷史說明」的出現處（`decisions.md`、`session-log.md` 裡標明「當時的做法」的段落可以留）
- [ ] `docs/implicit-state-machines.md` 第 10 節與現況一致
- [ ] 能說出：為什麼規則檔過期比程式碼過期更危險；舊機制被取代時用什麼指令找「還在描述它的地方」

---

## 其他觀察（未列為 finding）

- **🧭 狀況變化：Spring Boot 3.5 已經 5 個月沒有 OSS 修補。** 3.5 OSS 支援 2026-06-30 結束、最後一版 [3.5.16](https://spring.io/blog/2026/06/25/spring-boot-3-5-16-available-now/)（2026-06-25）；4.0 的 OSS 支援預計 **2026-12-31** 結束，4.1（2026-06-10 發佈）到 2027-07-31
  （來源：[HeroDevs](https://www.herodevs.com/blog-posts/spring-boot-versions-eol-dates-and-latest-releases-april-2026)、[isitpatched](https://isitpatched.com/spring-boot)、[codercops](https://blog.codercops.com/blog/spring-boot-3-5-end-of-life-upgrade-to-4-1-2026)；未連到 endoflife.date 本身）。
  `traps.md` 已記「Tomcat／Security 修補沒有人會送來」；這次的變化只有時間。B-21 在 Backlog 排「Optional」，但 B-19（對陌生人開放）的前置清單裡沒有它。**開放註冊或匿名建立之前，重新決定 B-21 的位置**（目標 4.1，不是 4.0）。和 F1 同一個問題的另一面：程式庫的修補也沒有路徑。
- **`GET /api/urls/{code}/stats` 與 `DELETE /api/urls/{code}` 不在任何限流 policy 裡**（只有六條：login、register、refresh、logout、create、redirect）。Phase 3 的 checklist「限流範圍重估」沒有留下明文決定。
  量了一次成本：一個 URL 有 300 萬筆點擊時，`SELECT count(*) … WHERE url_id = ?` 走 `idx_click_events_url_id_clicked_at` 的 index-only scan，**約 85 ms**（拋棄式 PostgreSQL 16、筆電、3 個平行 worker；t4g.small 會更慢，沒量）。
  代價與該 URL 的歷史點擊數成正比、只有擁有者能打；全站點擊預算是 20／秒，累積 300 萬筆要 41 小時以上——**今天沒有問題**。B-23（roll-up）會讓 all-time 總數不再掃全部歷史；到那時順便寫下「登入後的端點為什麼不限流」的決定。
- **`ops/backup/daily-backup.sh` 與 `docker-compose.prod.yaml` 現在互相依賴**：腳本用 `source:`／`target:` 這兩個 alias remote，只有新的 prod compose 定義它們。新腳本＋舊 compose → 當晚備份 `/fail`（大聲失敗，Healthchecks.io 會響）；
  舊腳本＋新 compose 則照常。`docs/deploy.md:216-218` 的 `scp` 順序（compose → nginx → ops）剛好是對的，但沒有寫為什麼——一句話即可。
- **`RefreshTokenProperties` 由 `SecurityConfig.java:20` 註冊**，但它的使用者是 `AuthService`（application 層）。P3.6-03 立的規則是「properties 由使用它的區塊的 config 註冊」。目前沒有後果；日後有 slice test 排除 `SecurityConfig` 時才會咬人。
- **`JwtAuthenticationFilter` 仍解析三次 token**（`:28`、`:31`、`:40`）。P4.6-01 的建議是「若動到這個 filter，順手改成一次」，這次沒動它。2026-11-09 的觀察仍成立（token 剛好在兩次解析之間過期 → 未處理的例外）；視窗是毫秒。
- **從前幾次審查延續、仍未做：** 根目錄 `HELP.md` 仍被追蹤；`IntegrationTestBase` 的 `@Testcontainers` 仍是 no-op；`Url.isAvailable()`（`Url.java:30`）仍無人呼叫；
  `scripts/smoke.sh` 還沒有「最長合法網址 → 302」那一步（P4.5-03 筆記 §7 的延伸）。

---

## ✅ 上次 review（2026-11-15）的後續

| 任務 | 結論 | 證據 |
|---|---|---|
| F1 → P4.6-01 帳號不在的 token | ✅ 已修、versions 檔指向的 image（`6e6df29`）含這個修正 | `UserService.java:103-108` 單一出處；`UrlService.java:55`、`:140`、`AnalyticsService.java:56` 三個呼叫點同方向；`GlobalExceptionHandler.java:95-101`；`MissingAccountIntegrationTest`、`UrlOwnershipIntegrationTest` |
| F2 → P4.6-03 還原演練 | ✅ 演練完成（2026-11-30，RTO 62 分鐘）、runbook 已重寫；學習者在 `18cd23e` 勾了 checkbox（審查基準 `ff90e6b` 還沒勾）；剩下的文件一致性 → P4.7-04 | `docs/deploy.md:308`、`:683`；「還沒演練過」標記已全部拿掉（兩種語言都 grep 過） |
| F3 → P4.6-02 `expiresAt` 上限 | ✅ 已修 | `MaxYearsFromNowValidator.java:26`、`CreateUrlRequest.java:33`；`CreateUrlRequestValidationTest` 邊界兩側 |
| F4 → B-24 forwarded header | 🧭 仍開放、沒有變化 | `docker/nginx/default.conf` 自上次審查後零改動，仍只覆蓋 `X-Forwarded-For`／`-Proto` |
| F5 → B-05 miss 路徑 | 🧭 仍開放、沒有變化 | `UrlService.java:124-135` 未動 |
| P4.5-05／P4.5-06／B-01 | ✅ | `ci.yml` `smoke` job 與 `image.needs`；`JwtProperties`；refresh／logout 全套（見「做得好的」） |

---

## 📋 與「essential backend skills」清單的對照

| 技能領域 | 狀態 |
|---|---|
| 語言與框架 | ✅ record 的 compact constructor、`Duration` 屬性與啟動驗證；`@Transactional(noRollbackFor)` 的限制寫在註解；`@EnableScheduling` 沒有搶走 `@Async` 的 executor |
| 資料庫 | ✅ 條件式 UPDATE 取代 check-then-act、migration append-only、FK `ON DELETE CASCADE` 對應清理策略；⚠️ **READ COMMITTED 下撤銷看不到同時新增的列 → F2** |
| API 設計 | ✅ logout 冪等 204、refresh 單一錯誤類型；契約 `type` 沒變 |
| 系統設計 | ✅ 還原的單位是整個系統（refresh token、Redis、下架紀錄）；⚠️ **偵測有動作、沒有訊號 → F3** |
| 資安 | ✅ token 只存雜湊、輪替＋family 撤銷、`toString` 遮罩、限流；⚠️ **對外的 nginx 沒有修補路徑 → F1**；🧭 Boot 3.5 已無 OSS 修補（B-21） |
| DevOps | ✅ 自建 image 進 git、smoke 當門檻、演練把差異寫回文件；⚠️ **第三方 image 沒有版本與更新路徑 → F1**；⚠️ **文件自己和自己不一致 → F4、F5** |
| Observability | ✅ requestId 貫穿；⚠️ **安全事件沒有 log → F3**；⏳ B-20 |
| 測試 | ✅ 8 執行緒搶 refresh、查 DB 的整合測試、270 個全綠；⚠️ F2 的重疊要用 latch 精準控制 |
| CS 基礎 | ✅ 交易快照與鎖的互動（F2 的教材）；SHA-256 對 256-bit 隨機值足夠、不需要 BCrypt |

---

## 🧑‍🏫 教材地圖

| 主題 | 用哪些素材 |
|---|---|
| 交易隔離與鎖 | **F2**（READ COMMITTED 的語句快照、被鎖列的重新檢查、`FOR UPDATE` 排序）；對照 stats 的 `REPEATABLE_READ`（做得好的範例）與 P4-04 的「evict 在 commit 之後」 |
| 併發 | F2 的時間表；`refresh_shouldLetExactlyOneOfConcurrentRequestsSucceed`（隨機撞）對比 latch 精準控制 |
| 供應鏈與可重現性 | **F1**（浮動 tag × `pull_policy: missing` → VM 凍住、CI 與還原拿最新）；P4.5-04 的 digest-only 抑制；B-21 |
| 安全事件與可觀察性 | F3；對照 nginx log 與 app log 各看得到哪一段 |
| 維運文件 | F4、F5；P4.5-05 的「文件指令是沒有測試的程式碼」延伸成「文件規則」 |

---

## 🗄️ Backlog 與任務同步（已寫入 analysis.md、traps.md、phase-checklists.md）

- **新增 Phase 4.7 Follow-ups**：P4.7-01（§F1）、P4.7-02（§F2）、P4.7-03（§F3）、P4.7-04（§F4＋§F5）。建議順序 **P4.7-04**（文件小修；P4.6-03 已在 `18cd23e` 勾選）→ **P4.7-01**（暴露時間沒有上限）→ **P4.7-02** → P4.7-03。
- `B-15` 描述改成現況；`B-20` 不動（F3 的 counter 在那裡做）。
- `traps.md`：新增 F1–F4 四條；`expiresAt` 那條已修的搬到「已修」；P4.6-03 那條的「沒演練過」改成已演練；`POST /api/auth/**` 那條的觸發條件更新；§F 編號規則加上 `§F@12-01`。
- `phase-checklists.md`：「每次都查」補四條（執行期 image 的更新路徑、撤銷 vs 並發新增、安全偵測事件的訊號、換機制後搜尋舊名字）；B-01 項目補上 logout 的順序。
- `PROJECT-NOTES.md`〈Effort 分級〉：P4.7-02 → xhigh；P4.7-01、P4.7-03、P4.7-04 → high。
- 規則檔：`decisions.md`（一處）與 `analysis.md` B-15 已就地修正；**`CLAUDE.md` 沒動**（要學習者同意，提案見 F5）。**沒有改動 `backend/src/**`。**

---

*此報告由 Claude（Opus 5.5）以 `phase-review` skill 產出，取代同日 Sonnet 5.5 的未 commit 版本；格式沿用 `docs/code-review-2026-11-15.md`：位置／問題／為什麼重要／教學切入問題／修法方向／驗收標準。*
