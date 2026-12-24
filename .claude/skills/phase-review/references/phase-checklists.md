# 🎯 Phase 獵點清單 — phase-review 的狩獵地圖

> 把「這個 phase 的程式碼最容易埋什麼雷」寫成清單，讓任何模型執行 review 都有相同的下限。
> **使用規則**：每一項都要對照實際程式碼驗證後才能成為 finding（附 file:line）；
> 清單是下限不是上限；發現新的 phase 級獵點就補進本檔（就地維護，同 PROJECT-NOTES 規則）。

## 每次都查（不分 phase）

- [ ] **Security 路由矩陣重推**：列出所有 route（含新加的）→ 每條「應該是 public 還是 protected」
      → 對照 `SecurityConfig` 實際規則。任何「碰巧公開」都是 🔴（F1 的教訓）
- [ ] **六角邊界**：`domain/` 是否仍零 Spring／JPA／Redis import；service 是否繞過 port 直呼 infrastructure
- [ ] **錯誤外洩**：新的例外路徑是否洩 stack trace／SQL／內部細節給 client（P1-11 的教訓）
- [ ] **Migration 紀律**：舊 migration 檔零改動（append-only）；新 schema 變更有對應 `V<n>`；
      新表／新查詢欄位有沒有該建的索引（但別重複 UNIQUE 隱含的索引——F5 的教訓）
- [ ] **測試對層**：新功能有測試、且測在對的層（mock 測邏輯、整合測接縫——單元測不到 DB 約束）
- [ ] **地雷重驗**：`.claude/skills/backend-tutor/references/traps.md` 的「仍然有效」一節逐條看是否仍成立；已修的搬到「已修」，
      事實過時的就地改掉（照該檔檔頭的維護規則）
- [ ] **Repo 衛生**：垃圾檔、`.env` 是否入版控、換行字元假 diff（`git diff --ignore-cr-at-eol` 判別）
- [ ] **不變式的每條寫入路徑**（2026-10-16 §F1 的教訓）：對每個宣稱的不變式（唯一性、命名空間、擁有權），列出**所有**會讓它變假的寫入路徑，
      逐條確認有檢查——「我在 X 檢查過」不等於「它不可能變假」。筆記裡的宣稱也要用這個方法驗
- [ ] **公開端點的濫用面**（§F3@10-16）：每個 `permitAll` 端點的「單次成本（BCrypt、DB 寫入、外部呼叫）× 不限次數」；有沒有限流、bucket 是否與其他端點混用
- [ ] **CI 跑的 task 是否涵蓋所有宣稱的品質門檻**（§F6@10-16）：覆蓋率、formatter、ArchUnit 都要在 CI 上真的會讓 PR 變紅
- [ ] **秘密與 fallback**（§F2@10-16）：設定檔裡任何 `${SECRET:預設值}`、`.env.example` 是否列出所有必填變數
- [ ] **長度驗證的單位**（§F1@10-27）：每個 `@Size`／長度檢查，對照下游限制的單位——Java `length()` 是 UTF-16 字元、BCrypt 是 UTF-8 bytes、PostgreSQL `VARCHAR(n)` 是字元；用多位元組字元（中文、emoji）實測邊界兩側
- [ ] **時間／數值換算的取整方向**（§F8@10-16、§F2@10-27）：每個整數除法換算（奈秒→秒、毫秒→秒），先問「錯的話寧可錯在哪一邊」：上限類（TTL）往下、下限類（`Retry-After`）往上；並查 0 與負數會不會撞到下游的特殊值（Redis 拒絕 `EX 0`、spring-data-redis 把 `-1` 當永久）
- [ ] **上線後重估「本機碰不到」的輸入**（§F1–F3@11-09）：對每個公開端點問「攻擊者能控制哪個維度」——位址數量（IPv6 一個 /64 ＝ 2⁶⁴ 個 per-IP 身分）、
      header 長度（nginx 約 8 KB 才擋）、每請求寫入的 bytes；有上限的 queue／map 只限筆數不限大小。輸入上限要對齊**回應**路徑的下游（nginx `proxy_buffer_size`、Tomcat header 上限、`Location` 的百分比編碼）
- [ ] **文件裡的指令真的跑過**（§F5@11-09、B-18）：README／runbook 的範例逐條執行（保留字、HTTP method、狀態碼）；同一類錯誤第二次出現就改成可執行的腳本
- [ ] **規則檔對照 repo**：`CLAUDE.md`、`.claude/rules/**` 與 `.claude/skills/**` 寫到的路徑、指令、版本、服務清單，逐項對照現況（`git ls-files`、兩個 compose 檔、
      `ci.yml`、`build.gradle.kts`）。過時的直接改掉（這些檔不在 `backend/src`）；兩個規則檔說法不同、而且牽涉禁止事項時，列進報告讓學習者決定
- [ ] **規則的觸發路徑還有效**：檔案改名或搬走後，`.claude/rules/*.md` 的 `paths` 對不到檔案，規則就不再載入，也不報錯。下面的指令要沒有輸出；
      再看這個 phase 新增的檔案（`git diff --name-only --diff-filter=A <上次 review 的 commit> HEAD`）有沒有該進某份規則卻對不到的
      `for f in .claude/rules/*.md; do sed -n 's/^  - "\(.*\)"$/\1/p' "$f" | while read -r p; do [ -n "$(git ls-files ":(glob)$p")" ] || echo "$f: $p"; done; done`
- [ ] **依賴支援期與更新機制**（§F4@11-09）：框架版本是否仍在 OSS 支援期（endoflife.date）、離最新 patch 多遠；Dependabot 是否涵蓋 build 工具、每個 Dockerfile 的 base image、GitHub Actions
- [ ] **身分查不到時的方向**（§F1@11-15）：每個「principal → 使用者」的查詢（`findByEmail`…），查不到時是拒絕還是繼續（`orElse(null)`）；同一個查詢的所有呼叫點方向要一致。
      順便查測試有沒有靠「不存在的使用者」建資料——那代表某條路徑 fail open
- [ ] **欄位值域**（§F3@11-15）：長度以外，時間與數值欄位對照下游型別的值域（`ZonedDateTime` 年份到 9 位數、PostgreSQL `timestamptz` 到 294276 年）；用超出範圍的值實測，看是 400 還是 500
- [ ] **繞過 app 的寫入與還原**（§F2@11-15）：runbook 裡每個直接改資料庫的步驟（SQL 修資料、下架、還原），是否處理了 cache 與其他層的狀態；還原流程是否整條在新機器上走過、RTO 是否有數字
- [ ] **proxy 轉傳的 header 逐項列舉**（§F4@11-15）：app 相信的每個 forwarded header（`For`／`Proto`／`Host`／`Port`），proxy 是否都明確覆蓋或清空；有沒有程式用請求的 host 組絕對網址
- [ ] **執行期 image 的更新路徑**（§F1@12-01）：`docker compose config --images` 列出正式站的每個 image，逐個回答「新版經由什麼路徑來到 VM」「上一版的 digest 記在哪」。
      浮動 tag × compose 預設 `pull_policy: missing` ＝ VM 上凍住、CI 與還原拿最新；Dependabot 有沒有讀 compose 檔；runbook 的每個 `pull` 有沒有指定服務
- [ ] **撤銷／刪除全部的操作 vs 同時新增**（§F2@12-01）：每個「作廢整個集合」的 UPDATE／DELETE（撤銷 family、停用某人所有連結、清理 job），問「有沒有別的交易正在往這個集合插入新成員」。
      READ COMMITTED 下語句只看得到開始那一刻已 commit 的列，被鎖的列等完會重新檢查、**同時插入的新列不會**。拋棄式 PostgreSQL 用兩個 session＋`pg_sleep` 重現，不要只靠推論；
      同一個視窗若 runbook 已經補償（`deploy.md` 的 *Disable an account* 第 3 步），代表團隊知道、程式碼沒補
- [ ] **偵測型機制有沒有訊號**（§F3@12-01）：每個「偵測到壞事 → 自動處置」的程式（reuse 偵測、限流、`registration-closed`），處置之外有沒有一行 log 或 counter 讓人知道它發生過；
      問「使用者說他被登出了，營運者查得到原因嗎」。同時查 log 不含 token、雜湊等祕密
- [ ] **換機制後 grep 舊名字**（§F5@12-01）：每個被取代的機制（環境變數、檔案、指令），`rg` 它的舊名字，確認 `CLAUDE.md`、`.claude/rules/`、`decisions.md`、`analysis.md`、README、runbook 只剩「歷史說明」；
      文件自己的規則也要和自己的步驟對照（§F4@12-01：「絕不放到 VM」vs 步驟把它放在 `/dev/shm`）
- [ ] **runbook 的觸發條件有沒有訊號來源**（§F1@12-20）：runbook 或任務描述裡每個「發生 X 就做 Y」（升級、關閉功能、下架、輪替），回答「X 在哪裡產生、怎麼送到人的 email、能活多久」。
      只存在 log 裡的不算（重建容器就沒了、沒有人讀）；外部的人要回報的，網站上要找得到管道
- [ ] **設定值在啟動時驗證**（§F3@10-27）：每個 `@Value`／properties 的數值，0 與負數會不會啟動成功、到第一個請求才壞；guard 加在使用點時，檢查同一個值的**其他**使用點

## Phase 2.5 結束（驗七個修復「修對了沒」——修錯比沒修更難察覺）

- [ ] **P2.5-01 redirect 搬根路徑**：`GET /{shortCode}` 會不會吃掉 `/actuator`、`/swagger-ui`、
      `/favicon.ico`（P3 就會加前兩者）？shortCode 有 pattern 約束（`{shortCode:[a-zA-Z0-9]+}`）嗎？
      alias 建立有保留字檢查嗎？`/api/urls/**` 無 JWT 確實 401？測試路徑同步更新了嗎？
- [ ] **P2.5-02 logging**：`logging:` 已在頂層（不再巢狀於 `spring:`）；`show-sql` 關閉；
      SQL 改由 `org.hibernate.SQL` logger 控制且實際生效（跑一次看得到）
- [ ] **P2.5-03 RateLimitFilter**：`getRemoteAddr()`（不是 `getRemoteHost()`）；路徑**精確**比對；
      Filter 只註冊一次（`@Component` 與 `FilterRegistrationBean` 二擇一——兩邊都在就是雙重限流）。
      🧭 前瞻：上了反向代理（P4-06）後 `getRemoteAddr()` 全變成 LB 的 IP → 限流失效，
      屆時要處理 `X-Forwarded-For`（在 P4 清單再驗）
- [ ] **P2.5-04 scheme 白名單**：`file:`／`ftp:`／`javascript:` 確實被擋且有測試；
      驗證掛在邊界（DTO）之外，service 直呼路徑有沒有第二道防線的決策記錄？
      🧭 短網址服務本質上是 open redirect——對惡意目的地的立場（不擋／黑名單／中繼警告頁）
      要有一句明文決策，哪怕是「超出範圍」
- [ ] **P2.5-05 V2 migration**：`V1` 零改動；`flyway_schema_history` 有 V2 且成功；
      重複索引在真 DB 裡確實消失（`\di`），不是只改了檔案
- [ ] **P2.5-06 衛生**：`.gitattributes` 有全域 `* text=auto`；renormalize commit 存在；
      `bash.exe.stackdump` 已 untrack＋ignore；compose 讀 `${VAR}`；`.env` 被 ignore
      且有 `.env.example`
- [ ] **P2.5-07 CI**：push／PR 都觸發；`./gradlew test` 含 Testcontainers 真的綠在 GHA 上；
      有 Gradle 快取；失敗會讓 PR 紅（沒有 `|| true` 之類的吞錯）

## Phase 3 結束（analytics 與可觀測性——本專案第一次碰非同步，雷最密的一區）

- [ ] **`@Async` 五連環**（P3-01）：
      ① 自我呼叫不過 proxy → 靜默變同步（`@Async` 方法必須從別的 bean 呼叫）；
      ② 沒配 executor → 預設可能是無上限線程，要有 bounded `ThreadPoolTaskExecutor`
      （core／max／queue／rejection policy 是一組取捨，正好對應職涯總圖的 G-03「Java 併發基礎」；
      總圖在 vault 的 `30_Resources/Backend/roadmap-backend-engineer.md`）；
      ③ `void` 方法的例外會被吞 → `AsyncUncaughtExceptionHandler` 或至少 log；
      ④ `SecurityContext`／MDC 不會跟過去 → 需要 `TaskDecorator`（否則 async log 沒 requestId）；
      ⑤ 停機時 queue 裡的 ClickEvent 會丟——「可接受」也行，但要是明文決策
- [ ] **熱路徑不變慢**：redirect 路徑上的記錄呼叫確實 fire-and-forget（用 log 的 thread name
      或測試證明真的非同步）；p99 < 50ms 的 NFR 沒被犧牲
- [ ] **F8 到期**：cache value 是否升級（含 id／isActive）？**舊格式的既有 cache 條目**怎麼過渡
      （版本化 key／反序列化 fallback／一次性清除）？這是 2026-07-08 就預告的設計決策，
      必須有明文記錄（`.claude/skills/backend-tutor/references/decisions.md`）
- [ ] **click_events 索引**：`url_id`（＋時間欄位）有索引且由新 migration 建立；
      統計查詢貼 `EXPLAIN` 的證據（資料量大後這裡是第一個慢點——對應職涯總圖的 G-01「索引與查詢計畫」）
- [ ] **stats 端點的 IDOR**（P3-03）：只有 URL 擁有者能看自己的統計——用別人的 code 打要 403／404；
      有整合測試證明
- [ ] **MDC／結構化日誌**（P3-04）：requestId filter 排在 chain 最前；`MDC.clear()` 在 `finally`
      （thread pool 重用會把上一個請求的 context 漏給下一個）；log 不含 token／密碼／完整 JWT
- [ ] **Actuator 曝露面**（P3-05）：`exposure.include` 只開 health＋metrics（不是 `*`）；
      `/actuator/health` 公開（給 LB）但 detail 收斂、其餘端點的 security 規則明確
- [ ] **OpenAPI**（P3-06）：swagger-ui 的 security 決策明文（dev 公開／prod 關閉或保護）；
      Bearer scheme 有配置（文件上能直接試打）；schema 只曝 DTO，不洩 JPA entity
- [ ] **限流範圍重估**：stats 這類可被刮的新端點要不要進 rate limit？

## Phase 4 結束（部署——每個「本機沒事」的假設都會在這裡爆）

- [ ] **Dockerfile**（P4-01）：multi-stage（JDK build → JRE slim run）；非 root `USER`；
      依賴層先 COPY（layer cache）；有 `.dockerignore`；容器記憶體用 `MaxRAMPercentage`
      而不是裸跑（container limit 下 JVM 預設值會出事）
- [ ] **Compose 定稿**（P4-02）：app 進 compose；`depends_on` 帶 `condition: service_healthy`
      ＋各服務 healthcheck；restart policy；prod 情境下 DB／Redis port 不對外發布
- [ ] **RFC 9457**（P4-03）：`ProblemDetail` 全覆蓋——特別是 **filter 層的錯誤不走
      `@RestControllerAdvice`**：401/403（`AuthenticationEntryPoint`／`AccessDeniedHandler`）
      和 RateLimitFilter 的 429 都要手工輸出 `application/problem+json`，否則格式分裂；
      全部錯誤路徑打一輪驗 content-type 與欄位一致
- [ ] **Soft delete**（P4-04）：每一條讀取路徑都過濾 `is_active`（redirect、stats、dashboard、
      **cache 命中路徑**）；停用時**主動逐出 cache**（F8 的債在這裡到期，等 TTL 不可接受）；
      410 vs 404 語意與 URL 過期課的決策一致；軟刪後同名 alias 能否重註冊
      （UNIQUE 與 is_active 的交互——partial unique index 是選項）要有明文決策
- [ ] **README**（P4-05）：從乾淨 clone 照著做一遍真的能起來；架構圖與現有 package 一致；
      API 文件和 OpenAPI 不打架；既有的 trade-off 章節（ID 生成）仍準確
- [ ] **雲部署**（P4-06）：secrets 不進 repo／image（環境注入）；TLS 終結與 HTTP→HTTPS 導向；
      DB／Redis 不對公網開；**反向代理後遺症**：client IP 由 `forward-headers-strategy: native`
      （Tomcat `RemoteIpValve`，只信任私有網段的直接對端）換進 `getRemoteAddr()`——`RateLimitFilter` 不自己讀
      `X-Forwarded-For`，也不用 `framework`／`ForwardedHeaderFilter`（沒有信任清單）；nginx 覆寫而不是附加
      `X-Forwarded-For`；redirect 的 `Location` 在 proxy 後正確；重開機自動復活（restart policy／systemd）；log 怎麼看要寫下來

## Phase 4.7 結束（2026-12-01 審查的五個修復——驗「修對了沒」）

- [ ] **P4.7-01 image 釘選**：`docker compose --profile backup config --images` 的每個第三方 image 都是完整 patch tag＋digest，沒有浮動 tag（`1.30-alpine@sha256:…` 也算浮動）；
      Dependabot 的 `docker-compose` 真的讀得到那些檔、ignore 規則和 runbook 的到期日一致
- [ ] **P4.7-02／05 撤銷 family 的並發**：`revokeFamily` 先 `lockValidTokens` 才 UPDATE；UPDATE 只碰 `used_at IS NULL` 的列；
      三個 `refreshWhileHeldOpen` 測試與「一個等贏家、一個在贏家 commit 後才到」的測試還在、名稱和斷言一致
- [ ] **P4.7-03 reuse WARN**：只有 reuse 分支 log；欄位 `familyId`／`familyUserId`，不含 token 或雜湊；`addKeyValue` 的 key 不和 MDC 重複

## Phase 5 結束（前端——第一次有瀏覽器當 client：信任邊界多了 Origin、cookie 和頁面本身）

- [ ] **CORS**（P5-01）：`allowedOrigins` 只放確切來源（不是 `allowedOriginPatterns`，尤其搭配 `allowCredentials(true)`）；空清單＝沒有跨來源；
      設定來源是 private method 不是 `@Bean`（名字不對會默默退回空設定）；`CorsIntegrationTest` 斷言 header，不只狀態碼；正式站的釘選值不含 `localhost`
- [ ] **refresh cookie 與 CSRF**（P5-02）：回應 body 不再出現 refresh token；`__Host-` 的三個條件（`Secure`、`Path=/`、沒有 `Domain`）；
      列出**所有**讀或寫 cookie 的端點，逐一確認在 `X-CSRF-Protection` 規則的清單裡，且規則排在 `permitAll` 前面；logout 清 cookie 的屬性和設定時相同
- [ ] **token 只在記憶體**（P5-04）：`rg 'localStorage|sessionStorage|document.cookie'` 只剩非機密用途（主題設定）；access token 不進網址、不進 log
- [ ] **換新的並發**（P5-04）：每一條會送 refresh 的路徑都經過 `navigator.locks`；401 → refresh → 重送只發生一次（不會迴圈）；
      `navigator.locks` 不存在時的行為是明文決策；一個分頁登出後，其他分頁的狀態
- [ ] **頁面輸出**（P5-05）：沒有 `dangerouslySetInnerHTML`／`innerHTML`；使用者提供的網址放進 `href` 前只允許 http/https（後端擋過也要問：舊資料、繞過 app 的寫入）；
      外部連結 `rel="noopener noreferrer"`；錯誤訊息只顯示後端的 `detail` 或固定文字；登入後導向的目的地只能是站內路徑（不能從網址參數帶外部網址）
- [ ] **CSP 與安全 header**（P5-06）：CSP 沒有 `'unsafe-inline'` 的 script、沒有 `'unsafe-eval'`；`index.html` 的每個 `<script>` 都是同源檔案；`connect-src` 只有 API；
      header 在 404 也帶（`always`）、`location` 有自己的 `add_header` 時外層的沒有被丟掉；`smoke.sh` 的期望值和 `frontend/nginx.conf` 一字不差
- [ ] **前端的供應鏈**（P5-03、P5-06）：`pnpm install --frozen-lockfile`；`allowBuilds` 每一項都有人讀過 install script；Dependabot 涵蓋 `frontend/` 的 npm **和** `frontend/Dockerfile` 的 base image；
      `packageManager`／`.node-version` 的更新路徑；frontend image 用 digest 釘在 `docker-compose.versions.yaml`
- [ ] **兩個網域的 nginx**（P5-06）：`url-app` 的 server block 排在 app 的後面（不符合任何 `server_name` 的請求走第一個）；憑證涵蓋兩個名字；
      `/assets/` 不存在的檔是 404 不是 `index.html`；`index.html` 是 `no-cache`、hashed asset 才是 `immutable`
- [ ] **匿名建立上線後**（P5-07）：濫用的上限有數字（每位址、全站）、有人看得到（`Anonymous link quota exhausted` 有沒有告警，還是只有 log）；
      下架流程（SQL＋兩個 cache key）和「從短碼追到 IP」演練過、log 被重建容器清掉之前有存檔；部署檢查不寫入資料
- [ ] **每次載入就打的請求**（§F2@12-20）：頁面載入時自動送出的 API（還原登入、設定、追蹤），扣的是哪個限流 bucket、誰共用那個 bucket（同一個 IPv4 後面的所有訪客）；
      那個請求被 `429` 時，頁面說的原因是不是真的
- [ ] **前端測試與 CI**：`frontend` job 是必過的 check 且沒有 `paths` 過濾；測試涵蓋 `src/api` 的換新與錯誤分類；lint 的 import 方向規則真的會讓 CI 變紅

## Backlog 項目（做了才審）

- [ ] **B-01 refresh token**：rotation（用一次換一顆）；reuse 偵測（舊 refresh 被重放 → 全家撤銷）；
      DB 存 hash 不存原文；過期兩層（token 自身＋DB 記錄）。2026-12-01 審查補：logout 與同時進行的 refresh 重疊時，
      撤銷是否涵蓋剛插入的新 token（§F2@12-01，已在拋棄式 PostgreSQL 重現）；reuse 偵測觸發時有沒有 log（§F3@12-01）；
      清理 job 只刪過期超過保留期的列、不刪「用過但未過期」的列（reuse 偵測要讀它）
- [ ] **B-02 Redis 限流**：check-and-decrement 必須原子（Lua script／`INCR`+`EXPIRE` 的競態分析）；
      Redis 掛了 fail-open 還是 fail-closed 要是明文決策
- [ ] **B-03 清理 job**：批次刪（別一條 DELETE 鎖全表）；刪除同時逐出 cache；
      多實例下 job 只跑一份（ShedLock 類方案）——正好回收 shared-state 課題
- [ ] **B-05 load test**：量測方法論——先暖機、報 p50/p95/p99 不報平均、
      cache hit 與 miss 分開量、瓶頸歸因（DB？Redis？executor queue？）
- [ ] **B-06 Feistel**：可逆性有測試（encode→decode 雙射）；打散後長度影響量化；
      「不可枚舉」用連續 id 實測（相鄰 id 的短碼距離）
- [ ] **B-04 列表分頁**：`page`／`size` 超出範圍是 400 不是夾住；排序只接受白名單（enum＋沒有 `default` 的 `switch`）；`ORDER BY` 用唯一欄位；
      只列出請求者自己的連結（用別人的 token 打）；`count(*)` 與 V6 索引的 `EXPLAIN`
- [ ] **B-19 匿名建立**：「匿名＝沒帶 header」寫在 `SecurityConfig` 與 `RateLimitFilter` 兩處且一致（帶垃圾 header → 401，不是 201）；`anonymous-create` policy 排在 `generate-short-code` 前面；
      alias 檢查在額度之前、額度在 `nextId()` 之前；期限取 `min`；`Anonymous link created` 在 `save` 之後；開關 fail closed（yaml、`@Value` 預設、`ApplicationYamlTest`）
- [ ] **B-21 Boot 4**：production code 只用 Jackson 3（ArchUnit）；`spring-boot-starter-flyway` 在、migration 真的會跑；Dependabot 對 Boot／springdoc 的 major＋minor ignore 與 runbook 的到期日（2027-07-31）一致
