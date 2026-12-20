# 🔍 Code Review 報告 — Phase 5（前端）與 Phase 4.7、B-04、B-19、B-21 的增量審查

> **日期：** 2026-12-20
> **Reviewer：** Claude（Opus 5.5）— `phase-review` skill。
> **範圍：** 上次審查（2026-12-01，`981f82d`）到 `2930b25` 之間的 126 個 commit（不含 merge），共 122 個檔案：**Phase 4.7**（P4.7-01～05，含 deadlock 修正）、**B-21**（Boot 4.1）、**B-19**（匿名建立）、**B-04**（列表分頁）、
> **Phase 5**（P5-01 CORS、P5-02 refresh cookie、P5-03～05a 前端、P5-06 部署 `url-app.sanzero.me`、P5-07 正式站打開匿名建立）。
> **讀過的程式（逐檔）：** `SecurityConfig`、`RateLimitFilter`（policy 段）、`RateLimitProperties`、`CorsProperties`、`JwtAuthenticationFilter`、`AuthController`、`AuthService`、`UrlService`、`UrlController`（列表與停用）、
> `GlobalExceptionHandler` 的變更、`SpringDataRefreshTokenRepository`、`JpaUrlRepositoryAdapter`、`InMemoryAnonymousLinkQuota`、`AnonymousLinkProperties`、`SortParamConfig`、`OpenApiConfig` 的變更、`application.yaml`；
> 前端 `src/api/client.ts` 全文、`App.tsx`、`main.tsx`、`guards.tsx`、`CreatePage.tsx`、`formFailure.ts`、`ExternalLink.tsx`、`ShortLink.tsx`、`links/api.ts`、`public/theme-init.js`、`.oxlintrc.json`、`package.json`；
> 設定與維運：三個 compose 檔、`ci.yml`、`dependabot.yml`、`docker/nginx/default.conf`、`tls.conf`、`frontend/nginx.conf`、`frontend/Dockerfile`、`scripts/smoke.sh`、`ops/backup/vm-health.sh`、
> `docs/deploy.md` 的部署、監控、到期日、〈Turn off anonymous links〉、下架各節，兩份 README 的相關段落。GitHub 的 ruleset 用 `gh api` 唯讀查過。
> **對應任務：** `docs/url-shortener-analysis.md` → 新增 **Phase 5.5**（P5.5-01 ~ P5.5-03）

---

## 這份報告怎麼用

- **學習者：** 每個 finding 是一個 session 大小的任務。F1 的重點是「打開給陌生人用之後，出事時你從哪裡知道」；F2 的重點是「一個為某種呼叫者設計的限流，被一種新的呼叫者繼承了」——先自己推導，再看修法方向。
- **導師（backend-tutor skill）：** 教 P5.5-XX 之前先讀對應章節，用「教學切入問題」開場；「修法方向」只給方向。分工照現行決定：`frontend/` 由導師寫、學習者審，其餘照每個任務開課時問。
- **驗收標準 = 完成的定義。** 全部達成才到 `analysis.md` 勾 checkbox。
- **驗證方式：**
  - `./gradlew check`（2026-12-20，乾淨工作區 `2930b25`）：**374 個測試、0 失敗**，spotless 與 JaCoCo 門檻都過（Gradle 用了同一份輸入的快取結果）。
  - 前端照 CI 的 `frontend` job 跑一次：`pnpm install --frozen-lockfile`、`format:check`、`lint`、`test`（**243 個測試、0 失敗**）、`build`，全過。
  - F2 在**拋棄式 compose 專案**（`url-shortener:dev` image，不對外開 port，`docker compose exec app curl`）實測：同一個位址連續 22 次不帶 cookie 的 `POST /api/auth/refresh` → 20 次 `401`、之後 `429`（`Retry-After: 12`）。專案與 volume 已刪除。
  - F1 依 `docs/deploy.md`、`ops/backup/vm-health.sh`、前端與 README 的全文搜尋（`abuse|contact|security.txt|mailto`：零筆）推得；**沒有查 Cloudflare、Google Search Console 帳號裡的設定**。
  - `main` 的 ruleset（`gh api …/rulesets`）：必過 `test`、`smoke`、`frontend`，禁止刪除與 force push。
  - **沒有碰學習者的 compose stack、沒有對正式站送請求、沒有登入 VM。**

---

## 總評

這個區間做了很多事——一個前端、一個新網域、三個對外的新能力（CORS、cookie、匿名建立）——**安全邊界全部站得住**：逐行讀完 cookie、CSRF、CORS、token 存放與匿名的定義，沒有找到能被利用的缺陷。
真正的問題在**打開之後**：P5-07 讓陌生人能建立連結，但 B-19 寫好的「出事就升級／關閉」觸發條件，沒有一個會把訊號送到人手上（F1）；
P5-04 的換新設計把每次載入頁面都變成一次 refresh，P5-07 之後的訪客大多沒有 cookie，卻一樣在扣同一個限流（F2）；中文 README 第三次沒跟上（F3）。

以下是驗證過、**不要被「修掉」**的部分：

- **refresh cookie（P5-02）：** `__Host-` 前綴＋`Secure`、`Path=/`、沒有 `Domain`，只在 `AuthController` 的一個 private helper 建立，logout 用同一個 helper 清除（`AuthController.java:181-190`）；body 不再有 refresh token（`git grep` 零筆）。
  CSRF 規則**逐條列舉**讀寫 cookie 的三個端點、排在 `permitAll` 之前（`SecurityConfig.java:87-92`）。
- **CORS（P5-01）：** private method 不是 `@Bean`、只用 `setAllowedOrigins`、每個來源在啟動時用 `@Pattern` 檢查（`CorsProperties`）、預設空清單、正式站釘在 prod compose。
- **匿名的定義只有一個：** 「沒有 `Authorization` header」寫在授權規則與限流兩處（`SecurityConfig.java:93-99`、`RateLimitFilter` 的 `anonymous-create`），註解互相指向、有整合測試釘住；
  `Basic …` 或空字串的 header 也不會被當成匿名（`JwtAuthenticationFilter` 只認 `Bearer `，授權規則只看 header 存不存在）。前端沒有 token 就**不送** header（`client.ts` 的 `send`），不會送出 `Bearer null`。
- **前端的 token 與換新（P5-04）：** access token 只在模組變數；每次 refresh 都在 Web Locks 裡、回應處理完才放鎖；已送出的 refresh 永不取消；只有 `/problems/invalid-refresh-token` 會讓人登出，502／429 不會；
  一次 401 最多一次 refresh、一次重送；logout 先成功才清 token、再用 `BroadcastChannel` 通知其他分頁。
- **頁面輸出（P5-05）：** oxlint 開了 `react/no-danger`、`jsx-no-script-url`、`jsx-no-target-blank`；`ExternalLink` 只把 http／https 做成連結（連繞過 app 寫進 DB 的舊資料也防）；登入後的目的地放在 `history.state`，不從網址參數讀（`guards.tsx`）。
- **CSP 與 header（P5-06）：** 沒有 inline script（主題切換是同源檔案 `theme-init.js`）、`connect-src` 只有 API、`add_header_inherit merge` 加 `always`；`smoke.sh` 用完全相同的字串釘住。
- **部署：** 兩個網域的 server block 順序有註解說明為什麼；frontend image 有自己的 `scope=frontend` 快取、用 digest 釘在 `docker-compose.versions.yaml`；前端的 base image 到期日寫在 runbook〈Expiry dates〉。
- **P4.7 全部修對了**（見「上次 review 的後續」）：`revokeFamily` 先鎖再改、UPDATE 只碰 `used_at IS NULL`，deadlock 的成因寫在註解裡。
- **B-04：** 排序白名單＋沒有 `default` 的 `switch`、`ORDER BY id`（唯一）、超出範圍回 400 不夾住、列表只查 principal 自己的 `userId`。
- **P5-07 的部署檢查：** 匿名送 `{}` 預期 `400`——驗證開關的實際狀態卻不寫入資料。

findings 共 3 個：🟠 ×1、🟡 ×2。**F1 最優先**：它是唯一「正在正式站上」的缺口，而且 B-19 用來接受風險的前提（出事就升級）依賴它。

---

## 🟠 F1. 匿名建立已經對陌生人開放，但 runbook 寫的升級與關閉觸發，沒有一個訊號會送到你手上（→ P5.5-01）

**位置：** `docs/url-shortener-analysis.md:372`（B-19：「B-11 screening and an admin takedown API move from prerequisites to upgrade triggers (**first abuse report or a Safe Browsing flag**)」）；
`docs/deploy.md:657`（〈Turn off anonymous links〉的觸發：「several phishing reports in a day, or the app's `Anonymous link quota exhausted` warning every day」）、`:683`（下架的例子是「a phishing report」）、
`:730`（建立者的線索只追得到上一次重建容器）、`:605-610`（〈Monitoring and alerts〉四項檢查，沒有一項和濫用有關）；`UrlService.java:104-107`（額度用完的 WARN 只在第 1 次和每 1000 次寫）；
`ops/backup/vm-health.sh:15-21`（已經每 30 分鐘查一次 PostgreSQL）；`README.md:295`（網域被標記會連累 `sanzero.me` 的其他服務）；前端、README、runbook 全文搜尋 `abuse|contact|security.txt|mailto`：零筆

**問題：** B-19 在 2026-11-09 改了範圍：不等 B-11（建立時檢查目的地）就做匿名建立，代價是「出事再升級」——升級的觸發條件寫成**第一次檢舉**或**被 Safe Browsing 標記**；
〈Turn off anonymous links〉的觸發條件是**一天好幾筆檢舉**或**每天都出現額度用完的 WARN**。P5-07 打開之後，對照每個訊號實際會怎麼送到營運者手上：

| 觸發訊號 | 在哪裡產生 | 怎麼送到你手上 | 能活多久 |
|---|---|---|---|
| 第三方檢舉 | 收到釣魚連結的人、資安廠商 | **沒有路徑**：網站、README、`/.well-known/security.txt` 都沒有聯絡方式；runbook 沒寫檢舉會從哪裡進來 | — |
| Safe Browsing 標記 | Google | runbook 沒寫；只有在你自己打開時看到瀏覽器的紅色警告頁（Search Console 有沒有驗證過這個網域，本次沒查） | — |
| `Anonymous link quota exhausted` | app 的 log | **沒有告警讀它**；只寫第 1 次和每 1000 次 | 到下一次重建 app（每次部署） |
| `Anonymous link created`（找建立者的線索） | app 的 log → nginx 的 `rid=` | 下架時手動 `grep` | 到下一次重建 app／nginx（`:730`） |

失效情境：有人用匿名表單建立釣魚連結——一個位址一天 29 條，換位址可以用到全站 120 條。**營運者收到的第一個訊號，很可能是瀏覽器把 `url.sanzero.me` 整個標成危險網站**
（`/hello` 示範連結、面試官點的每一條都一起出現警告；README:295 寫了連累同網域其他服務的風險）。在那之前，〈Turn off anonymous links〉不會被啟動，因為它等的訊號沒有人會看到；
等到從別的管道知道時，中間只要部署過一次，找建立者的 log 就已經沒了。

**為什麼重要：** 「先開放、出事再處理」是合理的取捨，但它成立的前提是**偵測**：反應的速度上限就是訊號送到人手上的速度（MTTD，Mean Time To Detect，平均偵測時間）。
runbook 的每個觸發條件都要對應一個**有人在看**的訊號來源，否則開關存在、卻永遠不會被按下。這和 P4.7-03（偵測型機制要留下訊號）是同一個原則，這次範圍從程式碼擴大到整個營運流程。
另一個可帶走的概念：**log 不是告警來源**——它會被輪替、隨容器消失，而且沒有人在讀；要長期、可告警的數字，從資料庫（或 metrics）算。

**教學切入問題：** 「假設今晚有人用匿名表單建了 50 條釣魚連結。明天早上，你會從哪裡知道？把 runbook 寫的三個觸發條件列出來，每一個回答：訊號在哪裡產生、它怎麼送到你的 email、它能活多久？」

**修法方向：**
- **收件口**：讓陌生人找得到檢舉方式——前端頁尾或說明、README，以及 [RFC 9116](https://www.rfc-editor.org/rfc/rfc9116) 的 `/.well-known/security.txt`（至少 `Contact`、`Expires`）。
  注意 `url.sanzero.me` 上這是兩段路徑：不是 `GET /{shortCode}`，會落到 `anyRequest().authenticated()` 回 `401`，所以要由 nginx 回（`location =`）；`url-app` 上的前端 nginx 則會把不存在的路徑改送 `index.html`。
  要用哪個信箱、要不要公開，是學習者的決定（可以用別名信箱）。
- **網域被標記**：查清楚會不會有通知；例如在 Google Search Console 驗證 `sanzero.me`，它的「安全性問題」報告會寄信給驗證過的擁有者。寫進 runbook。
- **額度訊號從資料庫算**：`vm-health.sh` 已經每 30 分鐘查 PostgreSQL，可以多一項「過去 24 小時 `user_id IS NULL` 的連結數」超過門檻就 `/fail`，body 寫出數字。資料庫的數字不會因重建容器消失，也不受 WARN 只記第 1／1000 次的限制。
  先想清楚門檻（全站上限 120）與 `user_id IS NULL` 的語意（README:296：目前沒有刪帳號，所以等於匿名）；`created_at` 沒有 index，一年約 4 萬列，seq scan 還便宜——把「什麼時候要加 index」寫成升級觸發。
- **runbook**：〈Turn off anonymous links〉的每個觸發條件寫上「訊號從哪裡來」；〈Monitoring and alerts〉表多一列；兩種語言一起改。

**驗收標準：**
- [ ] 陌生人在 `url-app.sanzero.me` 和 `url.sanzero.me` 都找得到檢舉方式；本機 stack 上 `curl -s -o /dev/null -w '%{http_code}' http://127.0.0.1/.well-known/security.txt` 回 `200`
- [ ] 本機建立超過門檻的匿名連結後，`vm-health.sh` 送出 `/fail` 且 body 有數字；低於門檻時正常 ping（門檻可用環境變數調低來測，同 `DISK_ALERT_PERCENT`）
- [ ] `docs/deploy.md`（兩種語言）的每個觸發條件都寫了訊號來源；〈Monitoring and alerts〉有新的一列；`decisions.md` 記下收件口與門檻的選擇
- [ ] 能說出：為什麼 WARN log 不能當告警來源，以及為什麼 B-19 把 B-11 從「前置條件」改成「升級觸發」之後，偵測就變成必要條件

---

## 🟡 F2. 每次載入頁面都會 refresh，沒有 cookie 的訪客也一樣扣額度：同一個位址連續載入超過 20 次，之後的人看到「伺服器出問題」，連匿名表單都用不了（→ P5.5-02）

**位置：** `frontend/src/main.tsx:11`（`void restoreSession()`，每次載入都跑）；`frontend/src/api/client.ts:357-371`（refresh 回 401 以外的狀態，包含 429 → `'unavailable'`）、`:376-382`；
`frontend/src/App.tsx:28-30`（`'unavailable'` → 整個 app 換成 `Unavailable`）、`:145-157`（文案：「This is a problem on our side」）；`RateLimitFilter.java:62`（`refresh` policy 只看方法與路徑，有沒有 cookie 都扣）；
`application.yaml:74-77`（20 個、每分鐘補 5 個，依位址分）；`client.test.ts:515`（釘住「429 → unavailable」）；`decisions.md` P5-04 問題 4a（已接受「一次還原 20 個以上分頁會有幾個 429」）

**問題：** 拋棄式 stack 實測：同一個位址連續送 22 次**不帶 cookie** 的 `POST /api/auth/refresh` → 前 20 次 `401`、之後 `429`（`Retry-After: 12`）。前端在每次載入時都送這個請求（它讀不到 HttpOnly 的 cookie，不知道有沒有登入過），所以：

```
同一個 IPv4 後面的訪客（公司 NAT、學校、行動網路的 CGNAT）
   第 1～20 次載入 → refresh 401 → 'loggedOut' → 看到建立表單
   第 21 次起（之後每分鐘超過 5 次）→ refresh 429 → 'unavailable'
        → 整個 app 換成「Can't reach the server — This is a problem on our side」
          匿名表單、登入頁都看不到；Retry-After 被忽略
```

P5-04 決定 4a 接受的是「**一個已登入的使用者**一次還原 20 個以上分頁」。P5-07 改變了主要的使用者：沒有 cookie 的陌生人，而且可能很多人共用一個 IPv4 位址
（限流以 IPv4 的完整位址為鍵，`clientKey`）。例如你把連結貼給一個面試小組、或在一場分享會上，大家同一分鐘打開——第 21 個人看到的是一個**說錯原因**的錯誤頁，伺服器其實好好的。

**為什麼重要：** 限流額度是為某一種呼叫模式設計的（refresh：已登入的 client 每 15 分鐘一次）；**新的呼叫者會悄悄繼承它**——這裡是「每個載入頁面的訪客」。
另一面是錯誤分類：`429` 是「你（這個位址）太快了」，不是「伺服器壞了」；把兩者顯示成同一句話，使用者和營運者都會被誤導。

**教學切入問題：** 「一個從來沒登入過的訪客打開首頁，瀏覽器送出的第一個 API 請求是什麼？它扣的是哪一個 bucket？一間公司 30 個人在同一分鐘打開你寄的連結，第 21 個人看到什麼畫面——畫面上說的原因是真的嗎？」

**修法方向：**（學習者選；以下各有代價）
- **前端記得「這個瀏覽器可能有登入」**：login 成功時寫一個不含祕密的旗標（`localStorage`），logout、收到 `'loggedOut'` 時清掉；沒有旗標就不在載入時 refresh。
  代價：旗標和 cookie 可能不同步——cookie 被清掉旗標還在 → 多一次 refresh（無害）；旗標被清掉 cookie 還在 → 該還原的登入沒有還原（看起來被登出，cookie 到期前登入一次就好）。
- **後端：沒帶 cookie 的 refresh 不扣 bucket**（在 `RateLimitFilter` 的 matcher 加條件；帶假 cookie 的照扣）。代價：限流規則又多一個「看 header／cookie」的條件，要和 B-19 的匿名定義一樣寫註解、寫測試。
- **前端：載入時的 429 不擋整個 app**：先以未登入顯示，依 `Retry-After` 再試一次還原。代價：已登入的人可能短暫看到未登入的畫面。
- 不論選哪個：`Unavailable` 頁不再用「problem on our side」描述 429。

**驗收標準：**
- [ ] 一個沒有 cookie 的瀏覽器（或測試）連續載入 30 次，每次都看得到建立表單
- [ ] `client.test.ts:515` 的 429 案例依新決定改寫，測試名稱和斷言一致；已登入的多分頁情境（P5-04 4a）沒有變差
- [ ] `decisions.md` 記下選項、理由，並更新 P5-04 問題 4a 那條
- [ ] 能說出：為什麼這件事在 P5-04 可以接受、P5-07 之後要重新評估

---

## 🟡 F3. 中文 README 第三次落後：P5-06、P5-07 的三個 commit 只改了英文版（→ P5.5-03）

**位置：** `README.zh-TW.md:5`（線上版只說「暫時關閉註冊」，沒提匿名建立）、`:108-119`（smoke 表 10 列；英文版 14 列，`smoke.sh` 有 14 個 `expect`）、`:265`（「前端**會**放在…」）、
`:290`（「兩者預設都關閉…**線上版也都沒開**」——已經不對）；只改了 `README.md` 的 commit：`ad095f3`、`3c30866`（P5-06）、`359d29e`（P5-07，**導師代寫**，分工 B）；
`traps.md`「README 有中英兩份，文件 commit 常只改一份」（2026-12-14，P5-01 `a5f2bc7`、P4.7-03 `8d46343`）

**問題：** 讀中文版的人會被告知「線上版匿名建立沒開」——正好和 P5-07 想讓面試官做的事相反；smoke 表少了前端兩步和匿名兩步，照表檢查會以為腳本多跑了東西。
這是同一類錯誤第三次出現（runbook 也有過一次）；上次的對策是「改 README 時 `git diff --stat` 要同時出現兩份」——一個靠人記得的檢查，這次連導師都沒做到。

**為什麼重要：** 翻譯是**衍生產物**，和原文之間的一致性要有東西在守，就像 `smoke.sh` 守住 README 的步驟表、ArchUnit 守住分層。`phase-checklists.md` 的規則：「同一類錯誤第二次出現就改成可執行的腳本」。

**教學切入問題：** 「這是第三次『只改了英文版』。前兩次的對策為什麼沒擋住第三次？什麼樣的檢查，是人忘了也會擋住的？它要比對什麼——行數、標題數、還是 smoke 表的列數？」

**修法方向：**
- 先把中文版的四處補齊（線上版、smoke 表 11–14、CORS 段改現在式、Open redirect）。
- 再加一個機械檢查，放在**既有**的 job 裡當一個 step（例如 `smoke` 開 stack 之前；不要新增必過 job——ruleset 只列了三個，也不要加 `paths` 過濾）：
  兩份 README 的 smoke 表列數都等於 `grep -c '^expect ' scripts/smoke.sh`；兩份 runbook 的標題數（或行數）相同。故意刪一列看它紅。
- 檢查的極限要寫下來：它抓得到「少一列」，抓不到「同一列內容沒翻」。

**驗收標準：**
- [ ] `README.zh-TW.md` 的四處和英文版一致
- [ ] CI 有一個 step：任一份 README 的 smoke 表列數 ≠ `smoke.sh` 的 `expect` 次數時失敗；刪一列實測會紅
- [ ] 兩份 runbook 也在檢查裡
- [ ] 能說出：為什麼「提醒自己」擋不住第三次，以及這個檢查抓不到什麼

---

## 其他觀察（未列為 finding）

- **🧭 狀況變化：B-31 變急了。** 匿名連結一律在 24 小時內過期，所以「點到過期的連結」從少見變成每一條匿名連結的必經結局：收到連結的人隔天打開，看到的是 `url.sanzero.me` 回的原始 `application/problem+json`（410）。B-31 已登記，建議在 Backlog 往前排。
- **🧭 目的地可以是自己的網域。** 匿名（或登入）連結可以指向 `https://url.sanzero.me/<另一個短碼>`：串成鏈可以把最終目的地藏在自己的網域後面，指向自己則會被瀏覽器跟著轉十幾次（每一次都記一次點擊、扣一次轉址額度）。
  公開的短網址服務多半拒絕自己的網域當目的地。歸到 B-11（建立時檢查目的地）一起考慮。
- **API 網域的 HSTS（需驗證）：** `url-app` 的回應有 `Strict-Transport-Security`，`url.sanzero.me` 的 nginx 設定（`default.conf`、`tls.conf`）沒有；Cloudflare 的 HSTS 設定本次沒查。
  refresh cookie 是 `Secure`＋`__Host-`，http 上不會送出也不能被覆寫，所以影響有限。
- **到期日表少了幾個執行期元件：** 〈Expiry dates〉有 nginx 1.30、Boot 4.1，沒有 Redis 7.4、PostgreSQL 16、Node 26。redis.io 的生命週期表寫 Redis **Software**（商業版）7.4 到 2026-11-30；開源版 7.4 的日期本次沒查到（[redis.io](https://redis.io/docs/latest/operate/rs/release-notes/rs-7-4-2-releases/)）。Dependabot 忽略 Redis 的 major，所以 7.4 停止修補時不會有任何 PR。
- **refresh 的限流在 CGNAT 之外也影響匿名建立：** `anonymous-create` 一樣以 IPv4 完整位址為鍵（5 個、每小時補 1）——同一個行動網路出口後面的陌生人共用 5 次。這是 B-19 D8 接受的代價（IPv6 是每個 /64 一份），記在這裡是因為 P5-07 之後它第一次會被陌生人碰到。
- **`AnonymousLinkProperties`（`application/config`）也由 `SecurityConfig` 註冊**（`SecurityConfig.java:30-36`），和 12-01 記過的 `RefreshTokenProperties` 同一個模式，第二次出現。目前沒有後果。
- **從前幾次審查延續、仍未做：** 根目錄 `HELP.md` 仍被追蹤；`IntegrationTestBase` 的 `@Testcontainers` 仍是 no-op；`JwtAuthenticationFilter` 仍解析三次 token（`:28`、`:31`、`:40`）；`smoke.sh` 還沒有「最長合法網址 → 302」那一步。
- **Dependabot 沒有讀 `frontend/Dockerfile`：** 和 `backend/Dockerfile` 同一個刻意的做法（只寫 tag，修補隨下一次 build 進來），nginx 1.32 的切換寫在〈Expiry dates〉——不算缺口，記下來免得下次審查重報。

---

## ✅ 上次 review（2026-12-01）的後續

| 任務 | 結論 | 證據 |
|---|---|---|
| F1 → P4.7-01 第三方 image | ✅ 已修 | `docker-compose.yaml:46`（`redis:7.4.12-alpine@sha256:…`）、`:107`（`nginx:1.30.8-alpine@sha256:…`）、`docker-compose.versions.yaml:14`（`rclone/rclone:1.76.0@sha256:…`，經 Dependabot PR 部署）；`dependabot.yml:76-100` 的 `docker-compose` ecosystem |
| F2 → P4.7-02 logout vs refresh | ✅ 已修，另修掉它引入的 deadlock（P4.7-05） | `AuthService` 的 `revokeFamily` 先 `lockValidTokens`；`SpringDataRefreshTokenRepository` 的撤銷只碰 `used_at IS NULL`，註解寫了為什麼 |
| F3 → P4.7-03 reuse 偵測的 log | ✅ 已修 | 只有 reuse 分支寫 WARN，欄位 `familyId`／`familyUserId`（避開 MDC 的 `userId`） |
| F4、F5 → P4.7-04 文件 | ✅ 已修 | 規則改成「不進 `.env`、不寫硬碟，只在還原期間放 `/dev/shm`」 |
| 其他觀察：Boot 3.5 沒有修補 | ✅ B-21 完成 | `build.gradle.kts:4`（4.1.3）、`spring-boot-starter-flyway`、ArchUnit `production_code_uses_jackson3_only` |
| 其他觀察：stats／DELETE 不限流 | 🧭 沒有變化 | 仍只有七條 policy |

---

## 📋 與「essential backend skills」清單的對照

| 技能領域 | 狀態 |
|---|---|
| 語言與框架 | ✅ Boot 4 遷移完整（Jackson 3 由 ArchUnit 守、Flyway starter）；前端 TypeScript strict、`ApiResult` 讓沒檢查 `ok` 就讀 `data` 的程式編譯不過 |
| 資料庫 | ✅ V6 index 服務列表兩個方向與 `count(*)`；鎖與撤銷的順序寫進註解 |
| API 設計 | ✅ 列表的分頁與排序白名單、錯誤一律 problem detail；OpenAPI 標出「可匿名」 |
| 系統設計 | ✅ 兩個網域的分工與 nginx 路由；⚠️ **開放之後的偵測與反應 → F1** |
| 資安 | ✅ `__Host-` cookie、列舉式 CSRF、精確 CORS、CSP 沒有 inline script、token 只在記憶體 |
| DevOps | ✅ 前端 image 釘 digest、smoke 驗 header、三個必過 check；⚠️ **文件一致性靠人記 → F3** |
| Observability | ⚠️ **濫用訊號只在會消失的 log 裡 → F1**；⏳ B-20 |
| 測試 | ✅ 後端 374、前端 243 個測試；Web Locks 的測試讓假伺服器在讀寫 cookie 之間 `await`，拿掉鎖就會紅 |
| 前端 | ✅ 換新的並發、多分頁登出、錯誤分類；⚠️ **載入時的 429 被當成伺服器故障 → F2** |

---

## 🧑‍🏫 教材地圖

| 主題 | 用哪些素材 |
|---|---|
| 偵測與反應（MTTD） | **F1**：每個觸發條件對應的訊號、log 與資料庫各能活多久；對照 P4.7-03 |
| 限流的設計單位 | **F2**：同一個 bucket 被新的呼叫者繼承；IPv4 共用位址（NAT、CGNAT）對照 IPv6 /64；對照 B-19 D8 |
| 錯誤分類 | F2：429 vs 502 vs 401 對使用者該說什麼；對照 `formFailure.ts` 依 `type` 分支 |
| 衍生產物的一致性 | **F3**：翻譯、步驟表、smoke 腳本——哪一份是來源、誰在守 |
| 瀏覽器安全模型 | 做得好的部分：`__Host-`、`SameSite=Strict` 與 site 的定義、CORS 預檢、CSP |

---

## 🗄️ Backlog 與任務同步（已寫入 analysis.md、traps.md、phase-checklists.md）

- **新增 Phase 5.5 Follow-ups**：P5.5-01（§F1）、P5.5-02（§F2）、P5.5-03（§F3）。建議順序 **P5.5-01**（正式站上的缺口）→ P5.5-03（小、而且中文版現在對外說錯話）→ P5.5-02。
- Backlog 順序：B-31 往前排（見其他觀察）。
- `traps.md`：新增 F1–F3 三條（README 那條原本在「沒有任務追蹤」，現在有 P5.5-03）；「有任務追蹤」裡已修的 8 條（P4.7-01～05、P4.6-03、P5-04 的 Web Locks、B-21 的 Flyway starter）搬到「已修」，沒有任務的 12 條（四條前端、八條維運與框架）搬到「沒有任務追蹤」；`POST /api/auth/**` 那條的行號改成 `SecurityConfig.java:92`；§F 編號規則加上 `§F@12-20`。
- `phase-checklists.md`：Phase 5 段（本次審查前補的）加上「載入頁面就打的 API 扣哪個 bucket」；「每次都查」補「runbook 的每個觸發條件，訊號怎麼送到人手上」。
- `PROJECT-NOTES.md`〈Effort 分級〉：P5.5-01 → high；P5.5-02 → xhigh（認證流程與限流）；P5.5-03 → medium。
- **沒有改動 `backend/src/**`、`frontend/src/**`。**

---

*此報告由 Claude（Opus 5.5）以 `phase-review` skill 產出；格式沿用 `docs/code-review-2026-12-01.md`：位置／問題／為什麼重要／教學切入問題／修法方向／驗收標準。*
