# 🔍 Code Review 報告 — Phase 4 完成後審查（含 Phase 3.6、B-16、B-17）

> **日期：** 2026-11-09
> **Reviewer：** Claude（Opus 5.5）— `phase-review` skill
> **範圍：** 自 2026-10-27 review（`334efca`）以來的 59 個 commit——Phase 3.6 六個修復（P3.6-01～P3.6-06）、Phase 4 全部（P4-01～P4-06）、B-16、B-17；
> `backend/src` 的變更與其周邊、`docker/`、兩個 compose 檔、`ops/backup/`、CI 兩個 workflow＋Dependabot、README、`docs/deploy.md`
> **對應任務：** `docs/url-shortener-analysis.md` → **Phase 4.5 Hardening Sprint**（P4.5-01 ~ P4.5-06）、Backlog **B-21**、**B-22**

---

## 這份報告怎麼用

- **學習者：** 每個 finding 就是一個 session 大小的維修任務。帶著「為什麼重要」去修，不要只抄修法方向。
- **導師（backend-tutor skill）：** 教 P4.5-XX 之前先讀對應章節。用「教學切入問題」開場，讓學習者自己推導出問題所在；「修法方向」只給方向，**程式碼由學習者自己寫**。
- **驗收標準 = 完成的定義。** 全部達成才算做完，才到 `analysis.md` 勾 checkbox。
- 驗證方式：每個 finding 的位置都回到原始碼讀過；F1–F3 在**本機 compose stack** 實測（image 建於 2026-11-08 00:18，晚於 redirect／限流／DTO 相關檔案的最後一次修改），
  實測留下的帳號、連結、點擊與 cache key 都已刪除（`click_events` 回到 31 筆）；F1 另查了正式站的 DNS（有 AAAA 紀錄）；
  F3 的 header 編碼對照 spring-web 6.2.16 原始碼；F4 的支援期查 endoflife.date（2026-10-23 更新）。**沒有對正式站送任何請求。**
  `./gradlew check`：168/168、spotless、JaCoCo 門檻通過（2026-11-09，`959ffbb`）。

---

## 總評

Phase 4 把服務放上公開網路，而**部署本身做得很紮實**：信任鏈逐層只信直接鄰居、秘密不進 repo 也不進 image、正式站設定釘在 git 裡、備份有離線副本也演練過還原。
Phase 3.6 六個修復與 Phase 4 的程式部分**全部修對**（逐條驗收見文末表格）。以下是應該保留、**不要被「修掉」**的優點：

- **信任鏈（P4-06）**：nginx **覆蓋** `X-Forwarded-For`／`X-Forwarded-Proto`（不附加、不轉傳），註解寫了實測過的反例；app 用 `native` 而不是 `framework`（後者沒有信任清單）；
  Cloudflare 範圍放 nginx 不放 app；`real_ip_header` 那行的註解寫明「漏了 `nginx -t` 照過」；`ForwardedHeadersIntegrationTest` 用 `RANDOM_PORT`（MockMvc 不跑 Tomcat valve）
- **設定 fail closed**：compose 的 `${VAR:?}`（冒號是承重的）、正式站 `APP_REGISTRATION_ENABLED: "false"` 寫死在 `docker-compose.prod.yaml`、註冊預設值由不啟動 Spring 的 `ApplicationYamlTest` 釘住、
  開關檢查在 `register` **第一行**（否則 409／403 可列舉 email）
- **軟刪除（P4-04）**：`deactivate` 刻意**不加** `@Transactional`、evict 在 commit 之後、重複停用照樣 evict；`RedirectTarget` 讓「cache 命中時拿不到擁有者」變成編譯錯誤；
  兩條 ArchUnit 規則釘住依賴方向；接受的競態有寫升級條件
- **錯誤契約（P4-03）**：filter 層與 advice 共用一套 problem 格式，writer 用 Boot 的 `ObjectMapper`；`detail` 一律是自己寫的文字；catch-all 終於有 `log.error`
- **image 與 CI**：非 root、程式檔屬於 root；`image` job 只在 `main` 且 `test` 通過後跑、`packages: write` 只給這個 job；VM 釘 sha tag 不用 `latest`；
  `postgres-image.yml` 獨立出來，沒有把 `paths` 塞進 `ci.yml`
- **備份與監控（B-16）**：WAL 封存直接看 `pg_stat_archiver`（不靠磁碟——queue-max 會先丟 WAL）；上鎖的 vault 與 pgBackRest repo 分開（repo 不能上鎖的理由實測過）；
  dead man's switch＋外部 uptime；還原演練過；WAL 封存只在 prod compose（筆電不會無限重試）
- **下架 runbook 的順序是對的**：先 `UPDATE … COMMIT`、再 `DEL`、最後用 `curl` 確認 410——最後那一步同時是「二次檢查」，別省

以下 findings 按嚴重度排序。這次的 6 個都和「**上線**」有關：F1–F3 是本機永遠碰不到、公開網路上才成立的失效（IPv6 用戶、任意長度的 header、任意長度的網址）；
F4 是「上線之後誰負責更新」；F5 是 B-18 的同一類錯誤第二次出現。**F1 最優先；F4 的 patch 升級成本最低，下次部署前做完。**

---

## 🟠 F1. 正式站的 IPv6 用戶，per-IP 限流等於沒有：登入可以無限跑 BCrypt，匿名請求就能讓 bucket map 無限成長（→ P4.5-01）

**位置：** `backend/src/main/java/com/urlshortener/backend/infrastructure/security/RateLimitFilter.java:53`（`clientIp = request.getRemoteAddr()`）、
`:61-62`（key ＝ `policy.name() + ":" + clientIp`）、`:26`（`ConcurrentHashMap`，永不清除）；
`backend/src/main/java/com/urlshortener/backend/infrastructure/security/SecurityConfig.java:67-68`（限流 filter 排在 JWT 與授權之前）；
`backend/src/main/java/com/urlshortener/backend/application/service/UserService.java:82-84`（兩條登入路徑都跑一次 BCrypt）

**問題：** 限流的 key 是「完整的 client IP」。`url.sanzero.me` 有 AAAA 紀錄（2026-11-09 查詢：`2606:4700:3030::…`），IPv6 用戶經 Cloudflare 進來時，
`CF-Connecting-IP` 是他的 IPv6 位址（Cloudflare 的 Pseudo IPv4 預設關閉）→ nginx `realip` → `X-Forwarded-For` → Tomcat `getRemoteAddr()`。一台 VPS 通常拿到整個 **/64**（2⁶⁴ 個位址），
每換一個來源位址就是一個全新的 bucket：

- **登入**：每個新位址都有 5 次額度，每次都跑一次 BCrypt-12（P3.5-03 在筆電量到 ≈ 267 ms CPU）。正式站是 2 vCPU 的 t4g.small、CPU credits **Standard**——
  每秒個位數的請求就能吃滿 CPU，credits 用完後還會被降到基準效能（每 vCPU 20%），所有使用者一起變慢。P3.5-03 的整個前提（「登入有限流，dummy BCrypt 才不是 CPU 放大器」）在 IPv6 下不成立
- **記憶體**：限流 filter 在**授權之前**執行，所以**不需要帳號**也會建立 bucket。本機實測：匿名 `POST /api/urls` 連打 12 次 → `401 ×10, 429 ×2`（第 11 次起被限流＝bucket 已建立並扣款）。
  輪換 IPv6 位址打匿名 `POST /api/urls` 或已關閉的 `register`（403，也在限流之後）→ 每個請求在 map 裡留一筆、永不移除 → heap（約 768 MB）慢慢被吃光

review 10-27 的其他觀察已把「IPv6 下 map 可被製造無限 key」併入 B-02，當時是**部署前**、只談記憶體。部署（P4-06）讓它變成可達，而且後果多了一條 CPU——這是重新列為 finding 的理由。

**為什麼重要：** 「per-IP」在 IPv4 大約等於「一個家庭／一個 NAT 後面的所有人」，在 IPv6 等於「一個行程」——同一個詞，在兩個位址空間裡是完全不同粒度的身分。
限流 key 是一種**身分的近似**：近似得太細，攻擊者可以隨意換身分；太粗，無辜的人共用額度（Cloudflare 的 IP 全部共用一個 bucket 就是太粗的例子，P4-06 避開了）。
另一層：資源上限要算在**攻擊者能控制的那個維度**上——這裡攻擊者控制的是 key 的數量，而 map 只有「每個 key 幾次」的上限。

**教學切入問題：** 「一個 IPv4 家用網路通常有幾個公開位址？一台拿到 IPv6 /64 的 VPS 有幾個？`RateLimitFilter` 的 key 對這兩種用戶，各自代表多大的『一個人』？用一台有 /64 的機器，每秒能讓正式站跑幾次 BCrypt？」

**修法方向：**
- key 改成「IPv4 用 /32、IPv6 用 /64 前綴」（業界常見的粒度；要不要更粗是取捨，寫下理由）。IPv4-mapped 位址（`::ffff:203.0.113.7`）要當 IPv4 處理
- 解析位址時**不可以觸發 DNS**：`InetAddress.getByName` 遇到不是位址字面值的字串會去查 DNS。`getRemoteAddr()` 現在一定是字面值，但限流在請求路徑上，要選一個「只解析、不查詢」的做法，並說出為什麼
- map 要有上限或過期：**一個已經補滿的 bucket 和新建的 bucket 等價**，所以閒置超過「補滿所需時間」的 bucket 可以安全丟掉——這是不會改變限流行為的清除條件。
  也可以決定延到 B-02（Redis TTL），但要寫下現在接受什麼、觸發條件是什麼
- 考慮在 Cloudflare 加一條 rate limiting rule 當第二層——但先讀「其他觀察」的 origin 問題：只要別的 Cloudflare 帳號能直接打到 origin，edge 規則就能被繞過（→ B-22）
- 測試放 `RateLimitFilterTest`（它自己 `new` properties，不受整合測試額度影響）：用 `MockHttpServletRequest.setRemoteAddr` 餵不同位址

**驗收標準：**
- [ ] 紅燈測試：同一個 /64 的兩個位址共用額度（第一個用完 5 次後，第二個的第 1 次就 429）——修前第二個位址拿到的是新額度
- [ ] 不同 /64 互不影響；IPv4 行為不變；`::ffff:` 映射位址與對應的 IPv4 共用額度
- [ ] map 的成長有上限或過期策略，並有測試或明文決策（延到 B-02 也要寫下理由與觸發條件）
- [ ] 能說出：為什麼「per-IP」在 IPv6 下要改成 per-/64，以及為什麼限流 filter 排在授權之前會讓匿名請求也能長出 bucket

---

## 🟠 F2. 公開的 redirect 每次都寫一列 `click_events`，`User-Agent` 長度由請求者決定（實測 8000 bytes 原樣入庫），而且不限流（→ P4.5-02）

**位置：** `backend/src/main/java/com/urlshortener/backend/interfaces/rest/RedirectController.java:67`（`request.getHeader("User-Agent")` 原樣交給 `clickService.record`）；
`backend/src/main/resources/db/migration/V1__create_tables.sql:37`（`user_agent TEXT`）；
`backend/src/main/resources/application.yaml:10`（`queue-capacity: 50000 # … 約 25 MB`）；
`backend/src/main/java/com/urlshortener/backend/infrastructure/security/RateLimitFilter.java:31-43`（三條 policy，沒有 redirect）

**問題：** redirect 是公開端點、不限流，每個請求在 request thread 上抓 IP 與 UA，丟進 queue，由 `@Async` 寫一列 `click_events`。UA 沒有長度上限：
本機實測（經 nginx，隨機英數字）**8000 bytes → 302，`length(user_agent) = 8000`、`pg_column_size = 8000`**（隨機字元壓不動，TOAST 不會救你）；8300 bytes → nginx `400`。所以上限 ≈ 8 KB／請求，由 nginx 的 `large_client_header_buffers 4 8k` 決定，而不是由我們決定。

- **磁碟**：VM 是 20 GiB、約 15 GB 可用（`docs/deploy.md`）→ 大約 **190 萬個請求**就寫滿。每一列也進 WAL → 封存到 R2 → 進每天的 full backup，
  而 vault 每天複製**整個 repo** 到新路徑、鎖 14 天——同一份灌水資料在備份端被乘上好幾倍
- **記憶體**：`queue-capacity` 的註解「約 25 MB」假設每個 task 約 500 bytes。UA 8 KB 時，滿 queue ≈ 50,000 × 8 KB ≈ **400 MB**，而 heap 上限約 768 MB（1 GiB × 75%）。
  DB 變慢時（每天 20:00 UTC 的 full backup、或寫入本身被灌爆）queue 才會積——那正是攻擊會製造的狀態
- vm-health 會在磁碟 80% 時告警，但**沒有任何開關能讓它停下來**，只能手動擋

P3-01 的「best-effort、bounded queue」決策限制的是**筆數**，沒限制**大小**；而 PROJECT-NOTES 的 health 討論假設寫入量跟著真實點擊走。上線後，點擊數由任何人決定。

**為什麼重要：** 「有上限的 queue」只有在**每個元素的大小也有上限**時，才等於有上限的記憶體——上限要加在攻擊者能控制的那個維度（同 F1）。
更一般的原則：**未認證的請求造成的每一筆持久化寫入，都要問「單次多大 × 能打幾次」**——這是 checklist「公開端點的濫用面」的寫入版（P3.5-03 問的是 CPU）。
另外值得問一次：**`user_agent` 和 `ip_address` 目前沒有任何功能在讀**（stats 只數筆數）。存了不用的個資，是成本也是責任。

**教學切入問題：** 「`queue-capacity: 50000` 限制的是什麼的數量？如果每個 task 帶一個 8 KB 的字串，滿的 queue 佔多少 heap？一個不需要帳號的人，要送幾個請求才能把正式站的磁碟寫滿？」

**修法方向：**
- 在**擷取的當下**（request thread、`clickService.record` 之前）截斷 UA 到一個選定的長度（例如 512 字元）——同時限制 queue 記憶體與儲存量。
  想清楚截斷的單位：Tomcat 把 header 的每個 byte 解成一個字元（ISO-8859-1），所以這裡 `length()` 剛好等於 bytes——和 P3.6-01 的情況不同，要說得出為什麼。不建議只在 DB 加 `CHECK`：INSERT 失敗＝點擊默默消失
- 先決定**要不要存 UA／IP**：沒有功能在讀它們。可以不存、只存截斷值、或存粗粒度的衍生值（例如裝置類型）——這是產品決策，寫進 PROJECT-NOTES
- 決定 redirect 本身的濫用立場：per-IP（F1 的 /64 粒度）寬鬆限流、同一 IP＋code 在短時間內只記一次點擊、或接受並靠告警——每個選項都寫下它接受了什麼
- 修正 `application.yaml` 的 queue 註解，讓「25 MB」的前提和截斷長度一致
- 測試放在能證明「真的接上」的層：整合測試打 redirect 帶長 UA，斷言入庫的長度（Awaitility，同 `ForwardedHeadersIntegrationTest`）

**驗收標準：**
- [ ] 紅燈測試：帶超長 UA 的 redirect → 入庫的 `user_agent` 長度 ≤ 選定上限（修前＝原長度）；剛好等於上限的 UA 原樣保存
- [ ] 「要不要存 UA／IP」與「redirect 的濫用立場」兩個決策寫進 PROJECT-NOTES（含接受的風險與升級條件）
- [ ] `queue-capacity` 的記憶體估算註解與截斷長度一致
- [ ] 能說出：為什麼「有上限的 queue」不等於「有上限的記憶體」，以及這和 F1 的 map 是同一個問題

---

## 🟠 F3. `originalUrl` 沒有長度上限：約 4.5 KB 的網址建立時 201，正式站 redirect 卻是 502；約 9 KB 則連 app 都 500（→ P4.5-03）

**位置：** `backend/src/main/java/com/urlshortener/backend/application/dto/CreateUrlRequest.java:19-21`（只有 `@NotBlank`＋`@SafeUrl`）；
`backend/src/main/java/com/urlshortener/backend/interfaces/rest/RedirectController.java:70`（`location(URI.create(...))`）；
spring-web 6.2.16 `HttpHeaders.java:1370-1371`（`setLocation` 寫入的是 `location.toASCIIString()`）；`docker/nginx/default.conf:17-23`（沒設 `proxy_buffer_size`）

**問題：** 網址整段放進 `Location` header，而 header 有兩道下游上限，建立時都沒檢查。本機實測（自建帳號建三條連結，經 nginx 與直連 app 各打一次）：

| `originalUrl` 長度 | 建立 | 經 nginx | 直連 app |
|---|---|---|---|
| ≈ 3,000 | 201 | 302 | 302 |
| ≈ 4,500 | 201 | **502**（nginx：`upstream sent too big header`） | 302 |
| ≈ 9,000 | 201 | **500** | **500**（Tomcat `HeadersTooLargeException`） |

- nginx 讀 upstream 回應 header 的 buffer 預設是**一個 memory page（這裡 4 KB）**→ 約 4 KB 以上的 `Location` 在正式站變 502；Tomcat 的回應 header 上限 8 KB → 再長連 app 都 500
- **單位又不一致**：Spring 寫 header 時用 `toASCIIString()`，非 ASCII 字元被百分比編碼——一個中文字＝3 個 UTF-8 bytes＝`%E8%B7%AF` 共 **9 個字元**。
  `java.net.URI` 接受路徑與 query 裡的非 ASCII 字元，所以大約 **450 個中文字**的網址就會 502（由已驗證的 `toASCIIString` 與 4.5 KB 實測推得，未另外實測中文）
- 連結**永久**壞掉、建立者完全不知道；而且點擊在回應寫出**之前**就記錄了——實測 6 次 GET（含 3 次 5xx）寫了 6 筆點擊，失敗的轉址也被算進統計

目前正式站只有管理員能建立連結（B-17），實際受害機率低；但這是 P3.6-01（72 bytes）、P3.5-04（`VARCHAR(255)`）之後，**同一家族第三次**出現。

**為什麼重要：** 驗證的上限要從**下游最緊的那一道**反推，而且要用**它的單位**量。這次的下游不只一層（nginx buffer、Tomcat header 上限、Cloudflare），
而且單位在中途變了（我們存的是字元，header 送的是百分比編碼後的 ASCII）。好的做法是「在建立時就拒絕任何之後一定會失敗的輸入」——錯誤越早越便宜，
而且建立時有人在看（400 有人讀），轉址時沒有（502 只會出現在陌生人的瀏覽器裡）。

**教學切入問題：** 「一個 5,000 字元的網址可以建立成功嗎？轉址時它會出現在回應的哪裡？這條回應要經過哪幾個元件，每一個對 header 大小的限制是多少？如果網址裡有中文，`Location` 實際送出的字元數是多少？」

**修法方向：**
- 先選上限：常見做法是 2,048（實務上幾乎所有網址都在此內），或依 RFC 9110 建議支援到 8,000 octets——後者要同時調大 nginx `proxy_buffer_size` 與 Tomcat 的回應 header 上限。這是取捨，寫下理由
- 用**送出時的形式**量長度：對 `new URI(value).toASCIIString()` 量，而不是 `value.length()`——可以併進 `@SafeUrl`（它已經解析過 URI），或另寫一個 constraint；想清楚哪個比較符合「一個 validator 只管一件事」
- 收緊前先查正式站既有資料（`SELECT max(length(original_url)) FROM urls`）；新規則只影響建立，既有超長連結本來就已經壞了
- 測試：controller 或整合層的 400（含中文邊界兩側）；最長的合法網址在 compose stack 經 nginx 實際打一次 302（手動驗收、記在筆記）
- 「失敗的轉址也記點擊」在上限修好後幾乎消失；要不要另外處理，寫一句決策即可

**驗收標準：**
- [ ] 紅燈測試：超過上限的 `originalUrl` → 修前 201、修後 400 `/problems/validation-error`，訊息說明上限
- [ ] 邊界：剛好在上限的網址 201；以中文組成、編碼後超過上限的網址 400（證明量的是編碼後長度）
- [ ] compose stack 經 nginx 打最長的合法網址 → 302（記在學習筆記）
- [ ] 能說出：`Location` 經過的每一道上限、為什麼要量 `toASCIIString()` 的長度，以及這和 P3.6-01、P3.5-04 是同一家族

---

## 🟠 F4. 正式站跑的 Spring Boot 3.5.11 落後 5 個 patch，3.5 線的免費支援已在 2026-06-30 結束，而 repo 沒有任何東西會通知 app 的依賴更新（→ P4.5-04、B-21）

**位置：** `backend/build.gradle.kts:4`（`org.springframework.boot` `3.5.11`）、`:48`（springdoc `2.8.17`）、`:67-71`（jjwt、Bucket4j）；
`backend/Dockerfile:2,12`（`eclipse-temurin:21-jdk`／`21-jre` 浮動 tag，只有 push 到 `main` 才重建）；
`.github/dependabot.yml:3-6`（只有 `docker` → `/docker/postgres`）；`.github/workflows/ci.yml:13-51`（第三方 action 用可變的 tag，`image` job 持有 `packages: write`）

**問題：** endoflife.date（2026-10-23 更新）：Spring Boot **3.5 的 OSS 支援 2026-06-30 結束**，最後一個 OSS patch 是 **3.5.16（2026-06-25）**；目前有 OSS 支援的只有 4.0（到 2026-12-31）與 4.1（到 2027-07-31）。
正式站跑 3.5.11——3.5.12～3.5.16 帶的 Tomcat／Spring Framework／Spring Security 修補都不在線上（具體修了哪些 CVE 未逐一核對，升級時讀 release notes）。之後 3.5 線再有漏洞，免費版本不會再出修補。

repo 裡唯一的 Dependabot 設定只看 PostgreSQL base image。Gradle 依賴、app 的 base image、GitHub Actions 都沒有人看：一個公開的 Tomcat CVE 出來時，沒有 PR、沒有紅燈、沒有通知。
JRE 的修補也只在下一次有人 push 到 `main` 時才會被重建帶進 image。

另一面：`ci.yml` 的 action 都用 tag（`docker/build-push-action@v7` 等），tag 可以被改指向別的 commit（2025 年 `tj-actions/changed-files` 事件就是這樣）；`image` job 有 `packages: write`，
而 GHCR 的 `sha-xxxx` tag 本身也可以被覆寫——「VM 釘 sha tag」防得住誤用 `latest`，防不住 tag 被換掉（要防得用 digest）。

**為什麼重要：** 服務上線後，「誰負責更新」就是功能的一部分。依賴更新分兩種成本：**patch**（同一個 minor 內，相容、低風險，應該自動化）與**跨 major**（Boot 4：Jakarta、Jackson 3、Security 7 等破壞性變更，是一個專案）。
把兩者混在一起，常見的結果是「怕升級壞掉 → 什麼都不升」。另一個可遷移的概念：**支援期是選型的一部分**——選 3.5 的時候它還有一年的 OSS 支援，現在沒有了。

**教學切入問題：** 「如果明天 Tomcat 出了一個 CVSS 9.8 的漏洞，你會從哪裡知道？從知道到正式站修好，要經過哪幾步？3.5.11 → 3.5.16 和 3.5 → 4.1 這兩種升級，風險差在哪裡？」

**修法方向：**
- 現在：升到 3.5.16（patch 升級），`./gradlew check` 綠＋compose stack 跑一次 F5 的 smoke 流程，部署並記下 sha。讀 3.5.12～3.5.16 的 release notes，挑出和本專案有關的修補寫進筆記
- Dependabot 加三個 ecosystem：`gradle`（`/backend`）、`docker`（`/backend`，Dockerfile 的 base image）、`github-actions`（`/`）；用 `groups` 把 patch 合成一個 PR，避免 PR 洪水。
  注意 Spring Boot plugin 會帶出整組 BOM——Dependabot 對 `io.spring.dependency-management` 管理的版本看得到多少，要實際看第一批 PR
- Actions 釘 commit SHA（Dependabot 會幫忙更新）或明文接受 tag 的風險；部署端考慮用 digest 而不是 tag（和 B-15 一起想）
- Boot 4.1 遷移是另一個專案：已登記 **B-21**，不要和本任務混在一起

**驗收標準：**
- [ ] `build.gradle.kts` 為 3.5.16，`./gradlew check` 綠，正式站已部署該 sha（記在 deploy 紀錄或筆記）
- [ ] Dependabot 涵蓋 gradle、backend 的 docker、github-actions，且至少看過一批 PR 的 CI 結果
- [ ] Actions 釘 SHA 與否、部署用 tag 還是 digest，兩個決策寫進 PROJECT-NOTES
- [ ] 能說出：OSS 支援期結束對這個專案代表什麼，以及 patch 升級和 major 升級為什麼要分開處理

---

## 🟠 F5. README 的 Quick start 第 2 步就失敗：範例 alias `docs` 是保留字（→ P4.5-05）

**位置：** `README.md:115`、`README.zh-TW.md:115`（`"customAlias":"docs"`），以及接著使用 `/docs` 的 `:118-123`；
`backend/src/main/java/com/urlshortener/backend/application/service/UrlService.java:47`（`RESERVED` 含 `"docs"`，2026-08-12 起）、`:64`（在任何 DB 寫入前就檢查）

**問題：** README 的「Try the main flow」：註冊 → 登入 → **以 alias `docs` 建立連結** → 打 `/docs` → 看 stats → 停用。`docs` 從 P2.5-01 起就在保留字清單裡，所以：
第 2 步 **400 `/problems/invalid-alias`**（`Alias docs is reserved and cannot be used`），第 3、4 步全部 **404 `/problems/url-not-found`**。中英兩份相同。
（依程式碼推得：`UrlService:64` 是 `generateShortUrl` 裡第一個可能丟例外的檢查，不需要實測。）

README 寫給 reviewer／面試官看（P4-05），這是他們照著做的第一個流程。而這是**第二次**：B-18 記錄了 README 與 runbook 的 `curl -sI` 「出貨前從沒跑過」。
同一類錯誤出現第二次，表示「寫完再小心一點」不夠，需要結構上的修法。

**為什麼重要：** 文件裡的指令是**沒有測試的程式碼**——它和程式碼一起演化，但沒有任何東西會在它壞掉時變紅。
處理重複錯誤的原則：第一次修內容，第二次修**產生錯誤的機制**（讓它變成可執行、可被 CI 跑的東西）。這和 P2.5-07 用 ArchUnit 釘住「filter 不准 `@Component`」是同一個想法。

**教學切入問題：** 「README 的範例 alias 是什麼？`UrlService` 的 `RESERVED` 裡有什麼？B-18 的 `curl -sI` 和這次，是怎麼通過你的檢查的？要怎樣才能讓 README 壞掉時有東西變紅？」

**修法方向：**
- 換一個不在保留字裡的 alias（並確認它不會在可預見的未來被加進 `RESERVED`），兩份 README 同步
- 把 main flow 抽成一個可執行的 smoke 腳本（例如 `scripts/smoke.sh`，參數是 base URL），斷言每一步的狀態碼；README 引用它或與它逐行一致
- 選一個「誰會跑它」：CI 多一個 job 起 compose stack 跑腳本（GitHub runner 有 Docker，約幾分鐘）、或寫進部署 checklist 每次跑。前者自動、後者便宜，寫下選擇
- `docs/deploy.md` 的 smoke 步驟可以共用同一個腳本（它已經用 `/hello` 並且避開了 HEAD）

**驗收標準：**
- [ ] 兩份 README 的 main flow 在乾淨的 compose stack 上逐步跑過：201／200／201／302／200／204／410
- [ ] smoke 腳本存在、會在任一步狀態碼不符時以非 0 結束；先用目前的 `docs` 跑一次看它紅
- [ ] 「誰在什麼時候跑它」的決策寫進 PROJECT-NOTES
- [ ] 能說出：B-18 與這次的共同根因，以及為什麼第二次要修機制而不是只修內容

---

## 🟡 F6. `jwt.expiration` 是沒有單位、沒有驗證的毫秒數：`0`、負數或「以為是分鐘」的 `15` 都能啟動成功（→ P4.5-06）

**位置：** `backend/src/main/resources/application.yaml:55`（`expiration: 900000 # 15 minutes in milliseconds`）；
`backend/src/main/java/com/urlshortener/backend/infrastructure/security/JwtTokenProvider.java:21-22`（`@Value Long expiration`）、`:36`（`currentTimeMillis() + expiration`）

**問題：** 這是 checklist「設定值在啟動時驗證」裡唯一還沒處理的數值設定。單位只寫在註解裡，值沒有下限：

- `JWT_EXPIRATION=15`（以為是分鐘；relaxed binding 讓環境變數直接蓋掉 yaml）→ token 15 ms 後過期 → **登入成功、之後每個請求 401**，而 app 照樣 healthy
- `0` 或負數 → 簽出來就過期，同上
- 打錯成很大的數 → token 實質上永不過期（沒有 refresh／撤銷機制，B-01）

錯誤要到第一個使用者登入後才出現，而且看起來像「token 有問題」，不像「設定有問題」。

**為什麼重要：** 同 P3.6-03 的兩個教訓：**單位寫在值上**（`15m` 比 `900000 # ms` 不會被誤讀），**在邊界驗證一次**（啟動時）比在使用點防守可靠。
多一個轉折：如果把它搬進 `@ConfigurationProperties`，PROJECT-NOTES 的地雷「解析不了的 placeholder 會保留字面值」就適用於**同一個 class 裡的 secret**——
`JWT_SECRET` 目前靠 `@Value` 的 `Could not resolve placeholder` fail fast（P3.5-02），搬家時很容易一起搬、然後安靜地失去這道防線。

**教學切入問題：** 「`jwt.expiration` 的單位寫在哪裡？在 VM 的 `.env` 加一行 `JWT_EXPIRATION=15`，會在什麼時候、以什麼樣子壞掉？P3.6-03 處理 `cache.ttl` 的哪個做法可以直接套用？」

**修法方向：**
- 型別改 `Duration`、值寫 `15m`、加下限（同 `CacheProperties` 的模式：`@Validated`＋`@DurationMin`＋`@DefaultValue` 與 yaml 一致）；上限要不要也設，想一下 B-01 之前的風險
- 若改用 `@ConfigurationProperties`：**secret 留在 `@Value`**，或在 properties 上加能擋住 `${…}` 字面值與過短值的驗證——並用 `env -u JWT_SECRET` 實際確認啟動仍失敗
- key 改名是設定檔的 breaking change：查 VM 的 `.env`、compose、`IntegrationTestBase` 有沒有人設它（目前只有 yaml）
- 測試同 `CachePropertiesTest`：`ApplicationContextRunner`、不讀 yaml、失敗案例斷言錯誤訊息點名屬性

**驗收標準：**
- [ ] `0`、負數、無單位的小數值（例：`15`）→ 啟動失敗，錯誤訊息點名該屬性（修前：啟動成功）
- [ ] `JWT_SECRET` 沒設 → 啟動仍然失敗（P3.5-02 的行為沒有被搬家弄丟）
- [ ] 能說出：單位寫在值上與寫在註解裡的差別，以及搬進 `@ConfigurationProperties` 時 secret 為什麼要特別處理

---

## 其他觀察（未列為 finding；有空順手，或在對應任務內處理）

- **Origin 接受任何 Cloudflare 帳號的流量**（未在本專案實測，依 Cloudflare 文件的已知行為）：security group 只放 Cloudflare 的 IP 範圍，而那些 IP 由所有 Cloudflare 客戶共用——
  別人可以把自己的 domain 指到我們的 Elastic IP、經 Cloudflare 打進 origin，繞過我們 zone 上的任何規則。現在 zone 上沒有規則，所以沒有實際影響；
  但 F1／F2 若選擇「在 Cloudflare 加規則」，這條就變成前提。解法：Authenticated Origin Pulls（**用自己 zone 的憑證**——全域共用憑證一樣能被其他帳號用）或 Cloudflare Tunnel。已登記 **B-22**
- **點擊資料沒有保存期限**：`ip_address`、`user_agent` 永久保存、沒有功能在讀（見 F2）。B-03 的清除 job 可以一併處理，或在 F2 的決策裡直接決定不存
- **非擁有者 `DELETE /api/urls/{code}` → 403 只有單元測試**（`UrlServiceTest` U3）：沒有經過真 security chain 的測試證明「別人的 token 停用不了、連結照常 302」。
  stats 的同類整合測試也是從 10-16 延續至今未做——兩個可以一起補
- **`JwtTokenProvider` 每個請求解析 token 三次**（`validateToken`、`getEmailFromToken`、`getUserIdFromToken`）：效能可忽略；但 token 恰好在第一次與第二次解析之間過期時，
  第二次會丟 `ExpiredJwtException`（窗口是微秒級）。下次碰這個 filter 時改成「解析一次、拿 claims」即可
- **`docker/postgres` 的 Dependabot PR 在 merge 前不會建 image**：CI 的整合測試用 `postgres:16`，不是自建 image——pgBackRest 與新 base image 的相容性要到部署時才知道。目前每次升級都手動釘 `POSTGRES_IMAGE_TAG`，可接受；F4 加 Dependabot 時一起想
- **JVM 非 heap 的空間**：`MaxRAMPercentage=75` 在 1 GiB 限制下只留約 256 MB 給 metaspace、thread stack、Netty（Lettuce）的 direct memory。未量測；若看到容器被 OOM kill（exit 137）而不是 Java `OutOfMemoryError`，先用 NMT 量再調
- 從前幾次 review 延續、仍未做：根目錄 `HELP.md` 仍被追蹤（`.gitignore` 寫的是 `backend/HELP.md`，對不到它）；`IntegrationTestBase` 的 `@Testcontainers` 仍是 no-op；`Url.isAvailable()` 仍無人呼叫

---

## ✅ Phase 3.6／Phase 4／B-16／B-17 驗收

| 任務 | 結論 | 證據 |
|---|---|---|
| P3.6-01 密碼 72 UTF-8 bytes | ✅ | `BcryptPasswordValidator.java:17`（`getBytes(UTF_8).length <= 72`）；`UserPasswordLengthIntegrationTest` 72 bytes → 201、75 → 400 |
| P3.6-02 `Retry-After` 往上取整 | ✅ | `RateLimitFilter.java:86` `max(1, ceilDiv(…))`；`RateLimitFilterTest` 邊界＋溢位 |
| P3.6-03 cache TTL 啟動驗證 | ✅ | `CacheProperties.java:13` `@DurationMin(seconds = 1) @DefaultValue("12h")`；`CachePropertiesTest`（`ApplicationContextRunner`、斷言屬性名） |
| P3.6-04 同欄位多條錯誤 | ✅ | `GlobalExceptionHandler.java:107-110` 先 field 後 detail、`nullsLast`；`ValidationErrorIntegrationTest`（`RANDOM_PORT`） |
| P3.6-05 密碼下限以 code point 計 | ✅ | `MinCodePointsValidator.java:20`；`RegisterRequestValidationTest` 😀×7／👨‍👩‍👧 擋、😀×8 放 |
| P3.6-06 NFKC 正規化 | ✅ | 兩個 record 的 compact constructor 呼叫 `PasswordNormalizer`（`:15` NFKC）；`AuthRequestTest`、`PasswordNormalizationIntegrationTest`；`toString` 遮蔽 |
| P4-01 Dockerfile | ✅ | multi-stage、只跑 `bootJar`、`extract --layers`、`USER app`（`:22`）、程式檔屬 root、`MaxRAMPercentage`（`:21`）、`.dockerignore`。⚠️ base image 無人更新 → **F4** |
| P4-02 compose | ✅ | `${VAR:?}`、`service_healthy`、`curl -fsS …/readyz`、`stop_grace_period: 40s`、`memory: 1g`、port 綁 `127.0.0.1`、8081 不發布 |
| P4-03 problem details | ✅ | `extends ResponseEntityExceptionHandler`（`:31`）、catch-all `log.error`（`:100`）；filter 層經 `ProblemDetailResponseWriter`；`FrameworkExceptionIntegrationTest`、`ApiDocsIntegrationTest` |
| P4-04 軟刪除 | ✅ | `findAndCache` 停用 → 過期 → `set`（`UrlService.java:128-134`）；`deactivate`（`:141`）無 `@Transactional`、`evict` 在最後（`:159`）；`UrlDeactivationIntegrationTest` 兩個 key 的前提斷言 |
| P4-05 README | ⚠️ | 結構、架構圖、API 表都正確；**main flow 第 2 步失敗 → F5** |
| P4-06 雲部署 | ✅ | secrets 在 VM `.env`、TLS（Origin CA＋Full strict）、DB／Redis `ports: !reset []`、XFF 覆蓋（`default.conf:20,22`）、`native`、`restart: unless-stopped`、log 輪替、runbook。⚠️ IPv6 → **F1**；公開寫入 → **F2** |
| B-16 備份與監控 | ✅ | pgBackRest＋WAL 封存只在 prod、vault 分離上鎖、systemd timer＋Healthchecks.io、`pg_stat_archiver` 檢查、還原演練（臨時容器） |
| B-17 註冊開關 | ✅ | `UserService.java:47` 第一行檢查；`ApplicationYamlTest`；prod compose 寫死 `"false"`；下架 runbook 順序正確 |

`./gradlew check`：168/168、spotless、JaCoCo 門檻通過（2026-11-09，`959ffbb`）。

---

## 📋 與「essential backend skills」清單的對照

| 技能領域 | 狀態 |
|---|---|
| 語言與框架 | ✅ record compact constructor、`ResponseEntityExceptionHandler` 的 hook、`@ConfigurationProperties` 驗證；⚠️ **header 編碼（`toASCIIString`）→ F3** |
| 資料庫 | ✅ 軟刪除與 MVCC、append-only migration（本期零 migration）、`pg_stat_archiver`；⚠️ **未認證寫入的大小 → F2** |
| API 設計 | ✅ RFC 9457、`type` 即契約、DELETE 冪等（204）、410 vs 404；⚠️ **輸入上限要對齊下游 → F3** |
| 系統設計 | ✅ cache 只存啟用中的連結、evict 在 commit 後、接受的競態有升級條件；⚠️ **有上限的 queue ≠ 有上限的記憶體 → F2** |
| 資安 | ✅ 信任鏈逐層、註冊 fail closed、秘密不進 repo／image；⚠️ **IPv6 下 per-IP 限流失效 → F1**；⏳ origin 只信自己的 zone（B-22） |
| DevOps | ✅ multi-stage image、prod override、sha 釘選、備份＋離線副本＋還原演練、dead man's switch；⚠️ **依賴更新與支援期 → F4**；⚠️ **文件指令沒有被執行 → F5** |
| Observability | ✅ requestId 貫穿 nginx／app、Ray ID、catch-all 有 log；⏳ 指標與儀表板（B-20） |
| 測試 | ✅ `RANDOM_PORT` 測 valve、`ApplicationYamlTest` 不啟動 Spring、前提斷言；⏳ 非擁有者 DELETE 的整合測試（其他觀察） |
| CS 基礎 | ✅ 取整方向、單位；⚠️ **IPv4／IPv6 位址空間的粒度差異 → F1** |

---

## 🗄️ Backlog 同步（已寫入 analysis.md 與 PROJECT-NOTES）

- **新增 Phase 4.5 Hardening Sprint**（排在 Backlog 之前）：P4.5-01（§F1）～P4.5-06（§F6）。
  建議順序：**P4.5-01**（正式站可被利用、修法小）→ **P4.5-02**（同一個「未認證請求的成本」家族，接著上）→ **P4.5-04**（patch 升級成本最低，下一次部署前做完）→ P4.5-03 → P4.5-05 → P4.5-06
- **新增 B-21**：Spring Boot 4.1 遷移（3.5 OSS 已結束、4.0 OSS 到 2026-12-31）
- **新增 B-22**：origin 只接受自己 Cloudflare zone 的流量（Authenticated Origin Pulls 用 zone 憑證，或 Cloudflare Tunnel）——任何 Cloudflare edge 規則的前提
- **B-02** 描述補上：P4.5-01 處理 key 粒度與（可能的）過期；Redis bucket 仍需 TTL
- PROJECT-NOTES：新增 F1–F6 地雷、記下本次 review；`phase-checklists.md` 補三條「每次都查」（部署後重估可達性、文件指令要被執行、依賴支援期）

---

*此報告由 Claude（Opus 5.5）以 `phase-review` skill 產出，格式沿用 `docs/code-review-2026-07-08.md`：位置／問題／為什麼重要／教學切入問題／修法方向／驗收標準。*
