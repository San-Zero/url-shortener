# 已知地雷與設計債

> `PROJECT-NOTES.md` 的一部分。不要整份讀：在 repo 根目錄跑 `bash .claude/skills/backend-tutor/find-notes.sh '<任務編號或類別名>'`，只讀相關條目。
> 例外：phase-review 的地雷重驗要逐條讀完「仍然有效」一節（另外兩節不用）。
>
> **維護規則：**
> 1. 一個地雷一個頂層 bullet，附 §F 與任務編號。新地雷加在「仍然有效」：有任務的放第一小節，沒有的放第二小節。
> 2. 修掉的：整條搬到「已修」，開頭標任務編號、日期、commit，原文留著（定案、不要做的事、守門測試都在裡面）。只是待辦、沒有守門細節的，修掉就刪。
> 3. 條目裡的事實過時了，就地改掉或刪掉，不要在後面追加「更正」。
> 4. 決策寫 `decisions.md`，不寫這裡。第三節是拆檔前留下的紀錄，維持原樣、不再新增。
> 5. §F 編號：沒有日期的見 `docs/code-review-2026-07-08.md`；標「§F@10-16」「§F@10-27」「§F@11-09」「§F@11-15」「§F@12-01」「§F@12-20」的見同日期的 `docs/code-review-*.md`。
> 6. 條目裡的「架構決策區」指 `decisions.md`；「下方」「上方」指本檔的其他條目，用條目名稱跑 `find-notes.sh` 找。

## 仍然有效

### 有任務追蹤

- ~~🟠 **匿名建立打開了，但濫用的訊號沒有路徑送到人手上**（§F1@12-20 → **P5.5-01**，2026-12-20）~~ → **P5.5-01 已修（2026-12-21，commits `e3ab33d`、`8649bc5`、`1d21696`、`5630907`，PR #50／#51，正式站已部署；筆記 `P5.5-01-abuse-signal-paths.md`）：`abuse@`／`security@`（Email Routing）、兩個網域的 `security.txt`、前端頁尾、`abuse-signals` check（匿名連結數 ≥ 30、Safe Browsing 查兩個根網址），runbook 每個觸發條件都寫了訊號來源。** 原始紀錄：B-19 的升級觸發（第一次檢舉、Safe Browsing 標記）與〈Turn off anonymous links〉的觸發（一天好幾筆檢舉、每天出現 `Anonymous link quota exhausted`）都沒有來源：網站與 README 沒有檢舉方式、沒有 `security.txt`；WARN 只在 app log（第 1／每 1000 次），重建容器就沒了。教訓：**log 不是告警來源**；runbook 的觸發條件要對應一個有人在看的訊號。數字從資料庫算（`vm-health.sh` 已經查 PostgreSQL）。`url.sanzero.me/.well-known/security.txt` 會落到 `anyRequest().authenticated()` → 401，要由 nginx 回。**P5.5-01 Step 1 查證（2026-12-21）：** ① WARN 的計數從 app 啟動起累計（不是每天歸零）→「每天都出現」第二天起就不成立，除非一天被拒絕 1000 次；② 檢舉不是完全沒路：查 IP 會找到 Cloudflare，Trust & Safety 轉寄給帳號的 abuse contact（2026-12-21 已設；沒設時兩頁文件矛盾：Super Administrator 或主機商）；③ RFC 9116 的範圍是資安漏洞回報，不含濫用檢舉——別把 `security.txt` 當成唯一的檢舉收件口。
- 🧭 **nginx 沒有覆蓋 `X-Forwarded-Host`／`X-Forwarded-Port`**（§F4@11-15 → **B-24**，B-07 之前）：`native` 讓 `RemoteIpValve` 也讀這兩個（Boot 3.5.16 預設值），client 帶的值會變成 `getServerName()`。
  今天沒有程式讀它 → 無法實測、沒有錯誤結果。`$host` 也是 client 的 `Host`（沒有 `server_name`）→ 絕對網址的網域要從設定來
- 🧭 **cache 不保護 miss 路徑**（§F5@11-15 → B-05 量過、2026-12-23 決定不修 → **B-39**）：不存在的 code 每次 2 條 `SELECT`；已停用／過期的連結每次查 DB 後 410、不快取。本機、資料庫健康時 500/s 的 p99 是 2.84／2.32 ms，4000/s 也過；**沒量過資料庫變慢的情況**（擊穿的請求數 ≈ 流量 × 重建時間：200 ms 時約 100 個，10 條連線會排隊）
- 🟠 **nginx 的 `proxy_pass` 直接寫主機和 port，就沒有連線重用**（B-05 已修，2026-12-22）：每個請求一條新連線，約 470/s 以上持續一分鐘就 502（`Address not available`），短時間的測試看不到。以後新增 `location` 一律用 `proxy_pass http://app;`；`upstream "app" may not have port 8080` 代表有一處還寫著 port，nginx 會不斷重啟。前端那段還是直接寫 `http://frontend:8080`（流量小，沒有改）
- 🧭 **壓測的假綠燈**（B-05）：只看時間會讓 429／502 也「通過」；k6 預設會跟著 302 打到目標網站（`redirects: 0`）；環境變數沒生效時 `queued` 是 0，看起來像跟得上 → 跑之前先在容器裡 `env | grep` 確認
- 🧭 **origin 接受任何 Cloudflare 帳號的流量**（review 11-09 其他觀察 → **B-22**，依 Cloudflare 文件、未實測）：SG 的 Cloudflare IP 範圍是所有客戶共用的 → zone 上的 edge 規則可被繞過；AOP 要用**自己 zone 的憑證**
- 🟡 **`POST /api/auth/**` 整段公開**（`SecurityConfig.java:92`；P2.5-01 修掉 `GET /api/urls/**` 之後留下的同型問題）：
  B-01 加的 `refresh`／`logout` 都是刻意公開（持有 refresh token 就是憑證），所以沒有出事；**觸發條件改成「下一個需要身分的 `/api/auth` 端點」**（登出所有裝置、改密碼）——
  那時公開的路徑要改成逐條列出（`/register`、`/login`、`/refresh`、`/logout`），否則新端點一建立就是公開的
- 過期 row 永遠留在 DB（備忘：`@Scheduled` 清理 job = Backlog B-03）
- 🔴 **Redis 是事實上的硬依賴（P3-05 課中實測，2026-10-09，學習者的 dev `bootRun`）：** `RedisCacheService.get/set` 不 catch Redis 本身的例外
  → Redis 不可用時**所有** redirect 經 catch-all 回 500（cache 本該是軟依賴；對比 §F8「value 讀不懂 → 當 miss」）。
  失敗的**形狀**取決於故障型態：
  ① `docker compose stop redis`（對端 RST／refused）→ **約 4 ms 快速失敗**，+5 s、+20 s 都一樣：lettuce 6.6.0 重連失敗時
  `DefaultEndpoint.notifyException` 記下 `connectionError`（`:537-539`），斷線期間的新指令在 `writeToDisconnectedBuffer` 直接以它失敗（`:340-345`），
  重連成功才清掉（`:454`）。② `docker compose pause redis`（行程凍結、TCP 沒斷＝黑洞）→ **整整 60.0 秒**才 500：沒設 `spring.data.redis.timeout`
  → command timeout 預設 60 s（spring-data-redis 3.5.9 `LettuceClientConfiguration:186`、lettuce `RedisURI:223`）。黑洞型才是殺手（每個 redirect 佔住 Tomcat 執行緒 60 秒）。
  start／unpause 後立即恢復 302。⚠️ 導師原本預測 stop 也會卡 60 秒——**錯**（`ClientOptions` 的 `DisconnectedBehavior.DEFAULT`「斷線時接受指令」被 `connectionError` 短路）。
  模擬「依賴卡死」用 `docker pause`，不是 `stop`。
  **已登記為 Backlog B-08**（學習者拍板，2026-10-09：P3-05 先讓它看得見，再修）。課中結論：catch `DataAccessException`（三種轉譯例外皆其子類，
  spring-data-redis 3.5.9 `LettuceExceptionConverter:52-72`）＋短 timeout（只 catch 會變成「60 秒後 302」）＋`set` 也要降級（`findAndCache:117`）。
  學習者首答「降級成讀 DB、DB 也掛就 500」正確，但漏了 timeout 與 `set`

### 沒有任務追蹤（框架行為、環境、已接受的風險、測試地雷）

- 🔴 **`addKeyValue` 的 key 和 MDC 的 key 同名 → 整行 log 消失**（P4.7-03 Step 6，2026-12-03，導師 scratch stack＋整合測試實測，Boot 3.5.16 structured logging `logstash`）：Boot 的 `JsonValueWriter.writePair` 丟 `IllegalStateException: The name 'userId' has already been written` → `ConsoleAppender` 這一行 append 失敗，console 只剩 Logback 的 status 錯誤（`ERROR in ConsoleAppender[CONSOLE] - Appender [CONSOLE] failed to append`），**請求照常完成、沒有任何例外往上拋**。MDC 現有的 key：`requestId`（每個請求）、`userId`（帶有效 JWT 的請求，P3-04 ⑦）；`@Async` 也透過 `TaskDecorator` 帶著它們。只在「請求剛好帶了 access token」時才撞 → 一般測試全綠。加 key-value 欄位前先查 MDC 有哪些 key；測試要覆蓋「帶 `Authorization` header」的情境。
- 🟠 **CI Summary 上「最新建好的 image」≠ 正式站在跑的版本**（P4.6-03 演練，2026-11-30）：部署是手動的，正式站停在 `sha-10f322b`、`main` 已是 `abfb962`（B-01 未上線）；演練照 Summary 填 tag，到第 5 步才因為沒有 `refresh_tokens` 發現。已修：版本只寫在 `docker-compose.versions.yaml`、部署走 PR（`main`＝正式站）。教訓：任何「去哪裡查正式站狀態」的指引，要指向正式站實際讀取的那個來源。
- 🟡 **`.env` 裡寫 `COMPOSE_ENV_FILES=…` 不生效**（Compose v5.6.0，2026-12-01 scratchpad 實測）：只有 export 或 `--env-file` 才會讀第二個 env 檔；`COMPOSE_FILE` 寫在 `.env` 才有效。所以「每個進入點都要讀到」的設定（systemd 腳本也跑 `docker compose`）用 override 檔＋`COMPOSE_FILE`。
- 🟡 **`docker image inspect -f '{{range .RootFS.Layers}}{{println .}}{{end}}'` 的輸出尾巴多一個空行**：`wc -l` 會多 1（導師據此誤判「16 層」，2026-11-30）。比對層數時用 `nl` 看最後幾行，或 `grep -c sha256`。
- 🟠 **`pgbackrest restore` 寫進 `postgresql.auto.conf` 的只有 `restore_command = 'pgbackrest archive-get %f "%p"'`，不帶任何 repo 選項**（P4.6-03，2026-11-29 本機 posix repo 實測）：recovery 時 `archive-get` 讀的是**正在跑的容器**設定的 repo。在 compose 裡就是 VM 自己的 repo → 演練機指向空的臨時 bucket → `FATAL: could not locate required checkpoint record`（大聲失敗，不是靜默）。解法：在獨立容器 `pg-recover`（`--env-file restore.env`、`archive_mode=on`、`archive_command=false`）做 recovery，停掉後才 `docker compose up postgres`。`archive_command=false` 讓新 timeline 的 `.history` 和 WAL 留在 `.ready`，交給 VM 自己的設定封存；`archive_mode=off` 則 `.history` 永遠不會封存（WAL 段之後還是會被推上去），而且**完全靜默**：`check`、下一次 backup 都通過；之後從 promotion 之前的 backup 還原到 latest → 停在舊 timeline（redo 只到 timeline 1 的終點），還重用 timeline 編號 2（之後封存會和 repo 裡同名的檔撞）。從 promotion 之後的 backup 還原則正常。
- 🟡 **passphrase 打錯時，`pgbackrest restore` 只說 `[075] no backup set found to restore`**（像是備份不見了），volume 保持空的；`pgbackrest info` 則顯示 `status: error (other)` ＋ `unable to load info file … backup.info`，而且 exit 0（P4.6-03，2026-11-29 本機加密 posix repo 實測）。還原中途失敗才會留下檔案 → 下一次 `[040] … contains files`。同一個實驗也證實 Step 2 的 A：第一輪演練推進 repo 的 `00000002.history`，第二輪還原 latest 就跟著 timeline 2 走（選了 timeline 3）。
- 🟡 **自訂 constraint 的 annotation 少了 `@Retention(RUNTIME)` → 驗證靜默失效**（P4.6-02 課中發生）：預設 `CLASS` 是合法 Java，編譯、啟動都不報錯；執行時反射讀不到 → Hibernate Validator 以為欄位上沒有這條 constraint。B-35（2026-12-24）起由 ArchUnit 規則 `constraint_annotations_are_retained_at_runtime` 擋。複製既有 annotation（`@MaxUrlLength`）時 `@Target`／`@Retention` 兩行要一起帶。
- 🟡 **Bean Validation 預設 `ClockProvider` 的時區是 JVM 預設時區，不是 `ClockConfig` 的 UTC**（P4.6-02，scratchpad 印出 `Asia/Taipei`）：比先後（`@Future`）不受影響；在 validator 裡做日曆運算（`plusYears`）必須明確 `atZone(ZoneOffset.UTC)`，否則筆電和容器結果不同（2/28 17:00Z 起算差 24 小時）。
- 🟠 **本機前端打 `127.0.0.1` 的 API → refresh cookie 被靜默丟掉**（P5-04 問題 6，2026-12-16 headless Chromium 實測）：`localhost` 和 IP 沒有可註冊網域，整個主機名稱就是 site → 頁面 `http://localhost:5173` 打 `http://127.0.0.1` 是跨 site，`SameSite=Strict` 的 `__Host-refresh_token` 不存也不送；login 照樣 200，F5 才發現登出（和漏寫 `credentials: 'include'` 同一個症狀）。`localhost` → `localhost`（不同 port 同 site）正常；`__Host-` 要求的 `Secure` 在 `http://localhost` 上 Chromium 接受（Firefox、Safari 未測）。所以 `frontend/.env.development` 寫 `http://localhost`，compose 的 nginx 雖然綁 `127.0.0.1:80` 也照樣連得到。
- 🟠 **替 refresh 的 `fetch` 加用戶端逾時 → 伺服器慢一點就撤銷整個登入**（P5-04 問題 4b，2026-12-17）：`AbortSignal.timeout` 取消請求後，回應（含 `Set-Cookie`）不會被處理；伺服器若已經把舊 token 標成用過，罐子卻還是舊的 → 下一次 refresh 被當成重複使用 → `revokeFamily`。後端合理地會超過 10 秒（Hikari 等連線 20 秒）。改變伺服器狀態的請求不在用戶端取消；要限制的是**等鎖**（`locks.request` 的 `signal`），不是請求。`client.test.ts` 斷言 refresh 的 `init.signal` 是 `undefined`。
- 🟡 **頁面呼叫 `login()` 沒檢查結果就跳頁 → 打錯密碼照樣進「我的連結」，TypeScript 不報錯**（P5-04 Step 8，2026-12-17 scratchpad 實測 `tsc`、`oxlint` 都過）：5a 選了回傳 `ApiResult`，它只擋「沒檢查 `ok` 就讀 `data`」；`login` 回 `ApiResult<void>`，沒人讀 `data`，`await login(e, p); showMyLinksPage()` 完全合法。P5-05 的對策：頁面不自己跳頁，App 依 `subscribe`／`getSessionState()` 決定顯示哪一頁（只有成功的 `login` 會變成 `'loggedIn'`），登入頁只讀 `result.error` 顯示訊息——漏寫檢查最多是錯誤訊息沒出現。同理，`DELETE` 這類 `ApiResult<void>` 的呼叫也要在頁面明確檢查 `ok`。
- 🟡 **`pnpm dev` 在 WSL2 只聽 `[::1]`，Windows 的 Chrome 開 `localhost:5173` 逾時**（P5-04 Step 5 手動驗證，2026-12-17 實測）：Vite 預設 `host: 'localhost'`，Node 在這台解析成 `::1`，只綁 IPv6；mirrored 網路模式只把 Windows 的 IPv4 loopback 轉進 WSL（Windows 端 `curl.exe` 打 `localhost`／`127.0.0.1`／`[::1]` 的 5173 全部 `000`；同時 port 80 是 Docker Desktop 在 Windows 端發布的，所以正常）。修法：`vite.config.ts` 的 `server.host: '127.0.0.1'`（改完 Vite 自己重啟，Windows 端 `localhost:5173` → 200 `127.0.0.1`）。頁面仍然要用 `http://localhost:5173` 開：`127.0.0.1` 對 CORS 是另一個 origin、對 refresh cookie 是另一個 site（見「本機前端打 `127.0.0.1` 的 API」那一條）。不要改成 `host: true`（綁 `0.0.0.0`，區網的人都連得到 dev server）。從 WSL 驗 Windows 看得到什麼：`/mnt/c/Windows/System32/curl.exe`。
- 🟡 **dev server 開著時分兩次改同一個檔案 → Vite 送出寫到一半的版本，瀏覽器白畫面，`tsc`／測試照綠**（P5-05 Step 2，2026-12-18）：導師對 `App.tsx` 連續兩次 Edit（先加 `useLogout()` 呼叫、幾毫秒後才加 `import`），Vite 只重讀了第一次存檔，持續送「有呼叫、沒 import」的版本 → `ReferenceError: useLogout is not defined`。`tsc`、Vitest 讀磁碟，看不到。對策：學習者的 `pnpm dev` 開著時，一個檔案一次改完（一個 Edit 或 Write）；出現時 `touch` 該檔，用 `curl http://127.0.0.1:5173/src/<file>` 確認送出的版本。
- 🟡 **Vitest 的假計時器讓 Testing Library 卡死**（P5-05 Step 2，2026-12-18，@testing-library/react 16.3.3／Vitest 5.1.2）：`vi.useFakeTimers()` 會換掉 `setTimeout`，Testing Library 每次事件後等一個 `setTimeout(0)`、只在偵測到 `jest` 時推進它 → 測試逾時 5 秒。對策：`vi.useFakeTimers({ toFake: ['Date', 'setInterval', 'clearInterval'] })`，只假造要用的部分（`LoginPage.test.tsx` 的 429 倒數）。
- 🟡 **UTC 的日期標籤用瀏覽器時區顯示 → UTC 以西少一天；在台北跑的測試抓不到**（P5-05 Step 6，2026-12-19，Node 26）：統計的 `"2026-12-13"` 是「UTC 的那一天」，`new Date` 讀成 UTC 午夜，`Intl.DateTimeFormat` 沒給 `timeZone` 就換到使用者時區 → 紐約 `Dec 12`、台北 `Dec 13`（台北在 UTC 以東，兩種寫法一樣）。對策：日期標籤一律 `timeZone: 'UTC'`（`stats/formatUtcDate.ts`）；時間點（`createdAt`）才換成使用者時區。測試用 `vi.stubEnv('TZ', 'America/New_York')`＋`afterEach(vi.unstubAllEnvs)`，並留一個「確定在 UTC 以西」的測試，`stubEnv` 失效時會先紅。
- 🟡 **「擋舊回應」要兩道防線，測試常只測到一道**（P5-05 Step 6，2026-12-19）：同一條路由換參數時 React 沿用元件和 state。`current` 旗標擋「換頁後才到的舊回應」；`loaded?.key === key` 擋「換頁前已經到、留在 state 的舊結果」（沒有它，等待中會顯示上一頁的資料）。只測「舊回應晚到」的話，拿掉 key 比對照樣全綠——`LinksPage`、`StatsPage` 原本都是這樣，已各補「先載入完成、再換頁、新請求不回應 → 顯示 Loading」的測試。導師出審查題時也把兩道混在一起（見 session-log）。
- 🟡 **同一個元素放兩個同類的 Tailwind class（`max-w-6xl` 和 `max-w-md`）→ 生效的是 CSS 檔裡排在後面的那個，不是 `className` 裡寫在後面的**（P5-05a，2026-12-19）：「連不上伺服器」頁把共用的 `MAIN` 常數（`max-w-…`）和自己的 `max-w-md` 串在一起，寬度看 Tailwind 輸出順序而定，不報錯。對策：一個元素只放一個同類 class（各自寫完整的 class 字串），或用會合併衝突 class 的 `cn()`。
- 🟡 **Base UI 的 `Select.Icon` 預設內容是「▼」字元：被 `render` 換成 SVG 後仍留在裡面 → 觸發按鈕的 `textContent` 是 `Never▼`**（P5-05a，2026-12-19，@base-ui/react 1.9.0）：畫面看不到（SVG 裡的文字不畫）、有 `aria-hidden`，只會讓測試比對文字失敗。對策：測試讀 `[data-slot="select-value"]` 那一格。
- 🟡 **在 scratchpad 副本用 `pnpm` 跑指令，而 `node_modules` 是連到專案的符號連結 → 專案的 `node_modules` 被改寫，下一次在專案跑 `pnpm` 時整個重新連結**（P5-05 Step 7，2026-12-19，pnpm 12.28）：輸出 `The modules directory … has to be recreated. Unexpected store location`。鎖檔沒變、套件從同一個 store 重連（`100% reused`），但學習者開著的 `pnpm dev` 要重開。對策：scratchpad 裡直接跑 `./node_modules/.bin/vitest run …`，不要經過 `pnpm`。
- 🟡 **手動檢查前的匿名請求用完了 `anonymous-create` 限流 → 下一步看到 `Try again in 1653 s`，不是預期的 401**（P5-05 Step 5，2026-12-19）：`RateLimitFilter` 排在授權規則之前，匿名建立關著時每次不帶 token 的 `POST /api/urls` 照樣扣一次（5 次、每小時補 1 次）；Step 4 在 Console 送了 5 個不帶 token 的 POST，半小時後的手動第 1 步就是 429。不是頁面的錯，頁面照規則倒數。對策：排手動步驟時，把「不帶 token 的建立」放在第一步、在任何 Console 實驗之前；或先讀 nginx log 數過去一小時的匿名 POST。正式站一樣：沒登入的人一小時內第 6 次看到的是倒數。
- 🟡 **curl `-c` 只覆寫回應裡有的 cookie：smoke 看不到「refresh 忘了發新 cookie」**（P5-02 Step 6，2026-12-14）：cookie 檔留著 login 那張（已用過）→ logout 用 hash 找到它照樣撤銷 family → 10 步全 `ok`。已接受：`AuthControllerTest` 斷言 refresh 回應的每個 cookie 屬性。驗證腳本的「登出後 401」時，要確認同樣送法在沒登出時是 200（否則 401 可能只是「沒帶 cookie」）。
- 🟡 **compose override 的 `ports: !reset ["127.0.0.1:8089:80"]` 不會發布 port**（導師 scratch compose，2026-12-14）：`!reset` 只清空、忽略後面的值，容器起來但 `docker ps` 只顯示 `80/tcp`，curl 逾時。換成別的值要用 `!override`。scratch compose project 照舊連 `container_name`、`image` 一起改名。
- 🟡 **swagger annotation 寫錯位置或少寫屬性：能編譯、文件靜靜變錯**（P5-02 Step 5，2026-12-14 scratchpad 實測，springdoc 3.1.1／OpenAPI 3.1.0）：① `@Parameter(in = HEADER)` 放在 `@RequestBody` 參數上（不是方法上）→ 文件的 `requestBody` 消失，多一個叫 `request`、型別是 body DTO 的 header 參數；放在參數上描述的是**那個參數**，要新增參數就放方法上並寫 `name`。② `@Parameter(example = "1")` → swagger 把字串當 JSON 解析 → `"example": 1`（數字），和 `type: string` 矛盾；寫進 `@Schema(type = "string", example = "1")` 才保持字串。③ `@Header` 沒寫 `schema` → 產生的 header 只有 `description`、`style`，不合 3.1 規格（header 要有 `schema` 或 `content`）。三種原本的 `ApiDocsIntegrationTest` 都綠；守門測試見 decisions「OpenAPI 怎麼描述 cookie 與 CSRF header」。
- 🟡 **`jsonPath` 少了 `$.paths['…'].post.` 開頭：`doesNotExist()` 永遠通過**（P5-02 Step 5，2026-12-14，學習者第一版）：`jsonPath("requestBody")` 從整份文件的最上層找，最上層永遠沒有這個 key → `exists()`／`value()` 會紅（容易發現），`doesNotExist()` 卻永遠綠（什麼都沒測）。驗證法：把一個「應該存在」的案例（login）暫時加進 `@CsvSource`，失敗訊息要講到那個 key，講的是別的斷言就代表那行沒測到。JsonPath filter `[?(…)]` 回傳陣列，但 Spring 的 `.value(x)` 在陣列只有一個元素時會拿出來比（零個 → `No matching value`），所以可以不用 `hasItem`。
- 🟡 **query 參數的錯誤預設不走錯誤契約**（B-04 Step 4，Boot 4.1.3 實測；已由兩個 hook 處理）：`@RequestParam` 上的 `@Min`／`@Max` 失敗丟 `HandlerMethodValidationException`，型別轉不過丟 `MethodArgumentTypeMismatchException`——各有自己的 hook，沒覆寫就是 `about:blank`（前者 `"Validation failure"` 沒有 `errors`；後者 `detail` 是 `Failed to convert 'page' with value: 'abc'`，把輸入原樣送回去）。現在 `GlobalExceptionHandler` 覆寫了 `handleHandlerMethodValidationException`、`handleTypeMismatch`，新的 query 參數自動適用。還要記得：①binding 先於驗證、遇到第一個轉不了的就停 → `size=101&direction=nope` 只回 `direction` 一筆；②enum 參數用 `Enum.valueOf`，大小寫敏感（`SortParamConfig` 註冊了先轉大寫的 Converter，對整個 app 生效）；③Spring 依**參數宣告位置**排 `getParameterValidationResults()`，和依 field 名稱排剛好一樣 → `.sorted` 沒有測試能釘住，只靠註解。
- 🟡 **`@ApiResponse` 會讓 springdoc 把 200 從文件拿掉**（B-04 6-3 實測；P3-06 起就有）：寫了任何 `@ApiResponse`，springdoc 就不再自動產生成功回應。方法上加 `@ResponseStatus(HttpStatus.OK)`（執行期沒差，看起來多餘）＋`ApiDocsIntegrationTest.endpointWithApiResponse_shouldStillDocument200` 加一列。成功回應本身也用 `@ApiResponse` 明寫時（P5-02 的 login／refresh／logout，為了描述 `Set-Cookie`）就不需要 `@ResponseStatus`，也已拿掉——別把「有 `@ApiResponse` 就要加」的註解抄回去。另外 enum 參數在文件裡是常數名（大寫）；B-04 選擇保留（定案在 decisions）。
- 🟡 **沒有 index 時，連結最少的人最慢**（B-04 Step 5，拋棄式容器 30 萬列實測）：`WHERE user_id = ? ORDER BY id DESC LIMIT 20` 的 `LIMIT` 是「湊滿就停」——幾乎擁有整張表的人沿 primary key 往回讀 4 塊就湊滿；只有 20 條的人 Seq Scan 3766 塊；0 條的人也要讀完整張表才知道沒有。用自己資料多（或整張表很小）的本機帳號測，永遠看不出來。實驗時 user id 要寫字面值：用子查詢取 id，planner 不知道值，會改走 primary key 往回 28 萬列，和 app 實際的計畫不同。
- 🟡 **造測試資料時自己指定 id，sequence 不會前進**（B-04 Step 5）：`INSERT … (id, …) SELECT g …` 之後，`nextval('urls_id_seq')` 還是回 1 → 建短網址時撞 primary key。不寫 `id` 讓預設值發號，或寫完 `setval`。和「還原正式站後要先推進 `urls_id_seq`」同一個陷阱。
- 🟡 **IntelliJ 改名（Shift+F6）也會改文件裡的文字**（B-01 Step 4c，2026-11-22）：`LoginResponse` → `TokenResponse` 時，「Search in comments and strings／Search for text occurrences」把 code review、學習筆記、roadmap 裡記錄**當時狀態**的名字一起改掉。改名前在對話框取消這兩個勾選，或改完先 `git status --short` 看有沒有 `docs/` 被動到。
- 🟡 **`@Modifying` 批次 UPDATE 不會更新手上的 entity**（B-01 Step 4a，2026-11-21，導師副本實測＋學習者測試重現）：同一交易先 `save`（或載入）再 `markUsed`，之後 `findByTokenHash`（會送 SELECT）或 `findById`（工作區有就**不送 SQL**）拿回的都是**同一個舊物件**（`usedAt = null`），DB 其實已更新。Spring Data 的 `clearAutomatically`／`flushAutomatically` 預設都是 `false`：`clear()` 讓工作區所有 entity 變 detached、未 flush 的修改直接丟掉，所以框架不替你清。`markUsed` 已加 `clearAutomatically = true`，由 `RefreshTokenRepositoryIntegrationTest` 的 `markUsed_shouldSucceedOnlyOnce` 釘住；Step 5 的作廢整個 family 也是批次 UPDATE，同樣要加。學習者的看法：「預設不清」本身就是陷阱。
  B-35（2026-12-24）起由 ArchUnit 規則 `modifying_queries_clear_the_persistence_context` 擋住每個 `@Modifying` 方法；原本的整合測試抓得到 `markUsed`、`revokeFamily`，抓不到 `deleteExpiredBefore`（副本實測）。
- 🟡 **`noRollbackFor` 擋不住從另一個 `@Transactional` bean 丟出的例外**（B-01 Step 5，2026-11-22，導師副本實測）：例外先穿過內層 bean 的代理時，內層照自己的規則（`RuntimeException` → rollback）把共用的交易標成 rollback-only；外層照 `noRollbackFor` 要求 commit → `UnexpectedRollbackException: Transaction silently rolled back because it has been marked as rollback-only` → 500，該留下的寫入也沒了。`AuthService.refresh` 的 `InvalidRefreshTokenException` 因此只能在方法本體直接丟（程式碼註解寫了），由 `RefreshTokenIntegrationTest.refresh_shouldRevokeTheWholeFamily_andLogOneWarning_whenUsedTokenIsReplayed` 查 DB 釘住。單元測試（`new AuthService`）看不到任何 `@Transactional` 設定：拿掉 `noRollbackFor` 只有這支整合測試紅。
- 🟡 **`@Scheduled` 少了 `@EnableScheduling` 時完全沒有反應**（B-01 Step 6c，2026-11-26，導師副本＋學習者實測）：沒有錯誤、沒有警告，app 照常啟動，排程就是不會跑——清理靜靜地不發生，表一直長。單元測試直接呼叫方法，看不到。由 `SchedulingIntegrationTest` 釘住（`ObjectProvider<ScheduledTaskHolder>` 列出已註冊的 task，`toString()` 是「類別全名.方法名」；用 `List<ScheduledTaskHolder>` 注入的話，排程沒開時是看不懂的 `UnsatisfiedDependencyException`）。`@EnableScheduling` 在 `infrastructure/config/SchedulingConfig`。另：排程在整合測試的 Spring context 裡也是開著的——別用 `fixedDelay`／`fixedRate`（啟動就跑，會在測試中途刪資料），cron 的時間要讓測試碰不到。
- 🔴 **runbook SQL 的佔位字沒加引號、又和欄位同名 → 每一列都符合**（P4.6-01 Step 5，導師在臨時資料庫實測）：`WHERE user_id = USER_ID` 沒被替換時，PostgreSQL 把 `USER_ID` 當成欄位 `user_id`（不分大小寫）→ `user_id = user_id` → **停用了所有人的連結**，沒有任何錯誤。寫給人照抄的 SQL：佔位字一律放在引號裡（`'EMAIL'` 沒換 → 比對不到 → 0 列），或用一定會語法錯誤的形式（`<ID>`）；能用「會自我檢查」的條件（例如 `password_hash LIKE '!disabled%'`）把影響範圍鎖在前一步確認過的對象。
- 🟡 **nginx 只在啟動時解析 `app`**（review 11-15 其他觀察，隔離實測；B-19 Step 7 在學習者本機真的踩到，2026-12-10）：單純重建 app 會拿回同一個 IP（所以部署一直沒事）；中間若有別的容器先拿走那個 IP → app 換 IP → **502**，要 `--force-recreate nginx`。會搶 IP 的：`vault-copy`、`nginx -t` 的臨時容器，以及**同一次 `up` 一起重建的別的服務**——B-19 那次 `up -d --build` 連 postgres 的 image 也重建了，postgres 先拿走 app 原本的 `172.18.0.3`，nginx 的 error log 是 `connect() failed (111: Connection refused) … upstream: "http://172.18.0.3:8080/…"`。請求停在 nginx（`rid=-`），app 沒看到，不扣額度、不寫 DB。正式站上同時換 app 和 postgres 的 image 時一樣會發生。**app 和 frontend 在同一次 `up` 重建時 IP 會對調，而且不會報錯**（檢查點部署，2026-12-23 正式站 VM 實際發生：app `.4`→`.6`、frontend `.6`→`.4`；拋棄式 compose 重現過）：兩個容器都聽 8080 → nginx 把 `url` 的流量送到 frontend，`/readyz` 回 200 的 `index.html`，UptimeRobot 不會響，`/hello` 回 200 而不是 302。nginx 要在 `up` **之後**重建；驗證 `/readyz` 要看內容是不是 JSON。根治：`upstream` 用 `server app:8080 resolve;`＋`zone`＋`resolver 127.0.0.11 valid=5s`（nginx 1.27.3 起開源版可用；1.30.8 拋棄式實測：對調後幾秒內自己恢復，nginx 不用重建）→ **B-40**；在那之前 runbook 第 4 步每次部署都最後重建 nginx **也可能是 405、不是 502**（B-45 Step 5，2026-12-29 本機）：`up --build` 同時重建 app 和 frontend，frontend 拿走 app 的舊 IP，而它也聽 8080 → API 請求全送到前端：`POST` 回 405 HTML（`rid=-`、帶前端的 CSP header），兩個容器都 healthy。修法相同。
- 🟡 **journald 的三個「設了但沒有用」**（B-50，2026-12-30 實測）：① `MaxRetentionSec` 刪的是整個檔案、看最舊的一行，`MaxFileSec` 和它差不多長時（預設一個月）會連最近的行整批消失；② 所有容器共用 `docker.service` 的 rate limit，超過就靜默丟行；③ Ubuntu 的 `/usr/lib/systemd/journald.conf.d/syslog.conf` 設了 `ForwardToSyslog=yes`，每一行再抄進 `/var/log/syslog`，上限管不到——檢查設定用 `systemd-analyze cat-config systemd/journald.conf`，不要只看自己的檔案。
- 🟡 **重建容器會丟掉它的 log，重啟不會**（正式站的 app 和 nginx 從 B-50 起改用 journald，不再受影響；其他服務和本機 stack 仍然如此）（B-19 Step 6f，拋棄式 compose 專案實測，2026-12-10）：`up` 因設定或 image 變了而重建容器時，舊容器的 json-file log 跟著刪除；`docker restart`（和 VM 重開機）保留。所以 app log 只能追到上一次部署，緊急關閉匿名建立本身也會重建 app → 〈Turn off anonymous links〉第一步先把 `Anonymous link created` 存檔。教「log 留多久」時先分清楚重啟與重建
- 🟡 **本機 `.env` 不會跟著 `.env.example` 更新**（P5-07，2026-12-20 學習者本機實際踩到）：`.env` 是當初複製的副本；之後新增的變數（例：B-19 的 `APP_ANONYMOUS_LINKS_ENABLED=true`）舊的 `.env` 沒有，compose 的 `${VAR:-false}` 就默默關掉功能 → smoke 紅在 `anonymous create 401`。新增 `.env.example` 變數的任務，檢查點要請學習者把那一行加進自己的 `.env`。另：smoke 第 7 步每跑一次扣本機 IP 的 `anonymous-create`（5、每小時補 1），一小時內第 6 次是 `429`；`docker compose restart app` 清空（記憶體裡的 bucket）。
- 🟡 **B-19 留下的四個「寫錯不報錯」**（2026-12-06 – 12-10）：① **「匿名」的定義寫在兩處**（`SecurityConfig` 的 `access(…)` 與 `RateLimitFilter` 的 `anonymous-create`，都是「沒有 `Authorization` header」），只改一邊時帶垃圾 header 的請求會拿寬額度又被當匿名放行——兩處都有註解，`AnonymousRateLimitIntegrationTest` 釘住；② **policy 順序**：`anonymous-create` 要排在 `generate-short-code` 前面（`findFirst`），排後面永遠用不到；③ **限流在授權前面**：開關關著時，沒帶 header 的 POST 被 401 擋下前已經扣了 per-IP 的匿名額度——所以 `IntegrationTestBase` 第七、八組 capacity 要調到 50；本機手動驗收時額度會比想像中少（5、每小時補 1）；④ **mock 的 `tryAcquire()` 預設回 `false`**：`UrlServiceTest` 每個匿名成功的案例都要 `when(quota.tryAcquire()).thenReturn(true)`，漏了就紅在 429 而不是預期的地方。另：Spring Security 的 `AnonymousAuthenticationToken.isAuthenticated()` 是 `true`，自訂授權規則要先排除它
- 🟡 **`psql -c "A; B"` 是同一個交易**（review 11-15 mini 演練踩到；psql 文件：一個 `-c` 裡的多個語句以單一交易執行）：`insert …; select pg_switch_wal();` 寫在同一個 `-c` 時，那筆 insert 沒出現在還原結果裡
  （推論：commit 寫在切換之後的 WAL 檔，而那個檔沒封存；未另外驗證）——做 WAL／封存實驗時每個語句各用一個 `-c`
- 🟡 **`@MaxUrlLength(2048)` 的前提寫在別的檔案**（P4.5-03，2026-11-12）：2,048 成立是因為 nginx `proxy_buffer_size` 用預設值（這台一個 page＝4 KB，`docker/nginx/default.conf` 沒設）且 `Location` 以外的回應 header 只有約 350 bytes（實測 302 整個 header 2,401 bytes，餘裕約 1.7 KB）。
  之後加大的回應 header（CSP、多個 `Set-Cookie`）或調高上限而沒同時調 nginx／Tomcat → 回到 502，沒有任何測試會紅（`ForwardedHeadersIntegrationTest` 等都不經 nginx）。`scripts/smoke.sh`（P4.5-05，CI 每個 PR 跑、經過 nginx）可以多一步「最長合法網址 → 302」釘住它——P4.5-05 沒做，列為延伸（筆記 §7）。
- 🟡 **點擊的語意＝「對有效連結發出請求」，不是「成功抵達」**（P4.5-03）：`clickService.record` 在回應寫出前呼叫；nginx 的 502／504、訪客斷線、目的地掛掉 app 都看不到。`RedirectController` 只保證「`URI.create` 成功才記」（`redirectToOriginalUrl_shouldNotRecordClick_whenStoredUrlIsNotValidUri`）。別把 `URI.create` 搬回 `return` 裡。
- 🟡 **釘選的兩個反直覺**（P4.5-04）：① `@v7` 這類浮動 tag 讓 Dependabot 的冷卻期完全失效——新版直接被用、不經 PR；冷卻期只保護釘 SHA 的 action。② Dockerfile 的 `FROM x:tag@sha256:…` 可能讓 base image 默默凍住：dependabot-core 的實驗開關 `docker_digest_only_update_suppression`（PR #15103）開啟時不開 digest-only PR。別「好心」替 `backend/Dockerfile` 加 digest（註解已寫在那裡）。
- 🔴 **測試地雷（P3.6-06 驗收時發現）：整合測試 class 共用同一個 DB，class 之間不清資料** → 兩個測試註冊同一個 email，結果看執行順序。
  全套跑時被 `SecurityRoutingIntegrationTest` 的 `@BeforeEach userRepo.deleteAll()` 蓋住（剛好排在中間）；單獨跑兩個 class 才看到 `201 → 409`。
  **每個整合測試用專屬 email**；懷疑時用 `--tests A --tests B` 單獨跑
- **`org.hibernate.orm.jdbc.bind: TRACE` 會印出查詢參數實際值（含 email 等 PII）**——~~留在主 `application.yaml`~~ →
  P3-04 已移到 `application-dev.yaml`（2026-10-16 驗收）。正式設定檔永遠不可出現這個 logger
- ⚠️ **`AntPathRequestMatcher` 在 Spring Security 6.5.8 已 `@Deprecated(forRemoval = true)`**——
  要寫路徑比對請用 `org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher`
  （`withDefaults()` 會自動處理 context path）。教學給 snippet 前先確認 API 現況。
- 🧭 **`Url` 沒有 domain invariant**（P2.5-04 留下，未登記為任務）：`@Builder`＋`@AllArgsConstructor`＋`@NoArgsConstructor` 是三條無檢查的建構管道，
  `@SafeUrl`、`@MaxUrlLength`、`@Future` 只在 controller 邊界（DTO 的 `@Valid`）生效——直接呼叫 service 的程式（整合測試就是這樣建資料）不經過驗證。
  `Url` 是 domain model、JPA 用的是 `UrlEntity`，所以 `@NoArgsConstructor` **不是** JPA 需要的；`UrlServiceTest` 有兩處 `new Url()` 當測試道具
- **Flyway 地雷（P2.5-05 課中以 11.7.2 sources 查證，細節見筆記 §5–§8）：**
  ① 決定是否執行**只看版本號**，checksum 只做驗證；② DB 有紀錄但本地無檔的 migration，版本 > 本地最新 → `FUTURE`
  （`BaseAppliedMigration:225-234`），預設 `ignoreMigrationPatterns = *:future`（`FlywayModel:70`）→ **無聲忽略**；
  版本 < 本地最新 → `MISSING` → 啟動失敗；③ **`repair` 改帳不改 schema**——對內容不同的同版本號用 repair，
  DB 會宣稱跑過其實沒跑的 SQL；④ **空的 migration 檔也會被記成已套用**（原始碼無擋空檔邏輯）；
  ⑤ checksum 逐行 `readLine()` 算（`ChecksumCalculator:69-76`），**行尾字元與 BOM 不計入** → P2.5-06 renormalize 安全；
  ⑥ Hibernate `ddl-auto: validate` **不驗 nullability**，抓不到那類 drift。
  **歷史事件：** 學習者 dev DB 曾有一筆從未進 git 的幽靈 `V2__allow_nullable_short_code.sql`（2026-04-05 套用，
  讓 `short_code` 變 nullable），因 ② 無聲存在 5 個月；2026-09-30 以 `DROP SCHEMA public CASCADE` 重建 dev DB 清除
- 🟡 **IntelliJ 自動 import 到 shaded／間接依賴的同名類別**（環境；P3-01、P3.6、P4.5、B-01 共五次）：Awaitility→`org.testcontainers.shaded…`、jackson→`org.testcontainers.shaded…`、`StringUtils`→`commons.lang3`（springdoc 間接帶進來）、`DigestUtils.sha256Hex`→`com.github.dockerjava.zerodep.shaded…`、`InvalidCredentialsException`→`…zerodep.shaded.org.apache.hc.client5…`。多半測試照綠、很難發現；最後一次是 checked exception → Mockito `Checked exception is invalid for this method!`，紅燈原因整個錯掉。五次有四次在測試碼，**`ArchitectureTest` 設了 `DoNotIncludeTests`，在那裡加規則擋不到**。**學習者 2026-11-21 選 A：IntelliJ Settings → Editor → General → Auto Import → Exclude from auto-import and completion 加 `com.github.dockerjava.zerodep.shaded`、`org.testcontainers.shaded`**（只在這台 IDE，CI 不管）；B（另建涵蓋測試碼的 ArchUnit 規則）沒做。~~→ 新增測試／用到 JDK 工具類的步驟，檢查點仍加 `grep -rn "shaded" backend/src`~~ **2026-11-22 學習者決定停掉這個檢查點**（理由：「我自己知道現在的專案不需要這個套件」）；導師確認排除清單確實存在：`IntelliJIdea2026.3/options/editor.xml` 的兩個 `EXCLUDED_PACKAGE`（IDE 層級設定，換機器或全新安裝不會帶過去）。殘餘風險低：Testcontainers 只在 test classpath，日後升級拿掉 shaded 類別會是編譯錯誤（大聲失敗）。不要再在檢查點加 grep。
- ⚠️ **（P2.5-05 課中發現）「`short_code` 與 `custom_alias` 共用命名空間」沒有任何 DB constraint 在守。**
  兩個 unique constraint 各管各的欄位。當時只看到「建 alias 時先查後寫」的 race、評為低機率——
  **2026-10-16 phase review 發現另一側完全沒檢查（確定會發生），已升級為 §F1@10-16 → P3.5-01**（見本節第一條）。
  P3.5-01 後兩側都在應用層檢查，**仍然沒有 DB constraint**——同時寫入的 race 為明文接受（見架構決策區）
- 🔴 **`@ConfigurationProperties` 遇到解析不了的 placeholder 會保留字面值、不報錯**（2026-09-30 P2.5-06 課中查證）：
  spring-boot 3.5.11 `PropertySourcesPlaceholdersResolver.java:51-53` 以 `ignoreUnresolvablePlaceholders = true` 建 helper；
  `@Value` 則會丟 `Could not resolve placeholder`。實例：datasource 沒設 `DB_USER` → PostgreSQL 收到帳號 `"${DB_USER}"`。
  **fail fast 靠的是下游剛好拒絕**：若 JWT secret 改成 `@ConfigurationProperties`，目前只有 jjwt 0.12.6
  `Keys.hmacShaKeyFor` 的 ≥256 bits 檢查（`Keys.java:59-80`）擋著——`${JWT_SECRET}` 13 bytes 會被擋，
  但 `${APP_SECURITY_JWT_SIGNING_SECRET}` 34 bytes 會通過 → 用 repo 裡的字串當簽章金鑰。
  `JwtTokenProvider` 目前用 `@Value`，**重構成 properties class 時務必加邊界檢查**
- **`postgres` image 的 `POSTGRES_USER`/`POSTGRES_PASSWORD` 只在資料目錄為空時使用一次**
  （entrypoint `docker-entrypoint.sh:258-259,351,380`，看到 `PG_VERSION` 就 "Skipping initialization"）。
  只改 `.env` 再重建 container，新密碼被無聲忽略。要換：`ALTER USER` 或 `docker compose down -v`（刪資料）。
  目前 `.env` 的值與 volume 裡的相同（`postgres`），所以沒事
- **P3-02 課中查證的地雷（細節與出處見筆記 §3–§5、§9）：**
  ① 沒寫時區的 SQL 日期運算依 **session 時區**，而它由 client 決定——PgJDBC 42.7.10 連線時送 JVM 預設時區
  （`ConnectionFactoryImpl.java:410, 463-464`）；dev DB server 是 `Etc/UTC`，本機 WSL 是 Asia/Taipei，CI 是 UTC。
  ② `timestamptz >= :date`（`LocalDate` 參數）→ date 被轉成 **session 時區的午夜**。邊界參數一律 `Instant`。
  ③ `AT TIME ZONE '+08:00'` 被當 POSIX 格式、**正負號相反**（= UTC−8）；若做 `?tz=` 只收 region ID。
  ④ native interface projection 的 alias 沒加引號 → PostgreSQL 轉小寫 → Spring Data `TupleBackedMap.get` 吞例外回 **null**。
  `::date` 原始型別 `java.sql.Date`，getter 宣告 `LocalDate` 可自動轉。
  ⑤ 衍生查詢方法多一個沒出現在方法名的參數 → **啟動失敗**（`At least 2 parameter(s) provided but only 1 ...`），整個 context 起不來。
  ⑥ 整合測試要守時區規則，必須 `SET LOCAL TIME ZONE` 強制非 UTC——否則在 CI（UTC）永遠綠；`SET LOCAL` 交易外無效
  （只發 WARNING）→ 測試 class 要 Spring 的 `@Transactional`。**不要把 `@Transactional` 加到 `IntegrationTestBase`**
  （`ClickRecordingIntegrationTest` 的 `@Async` 寫入用另一條連線，看不到未 commit 的資料）。
  ⑦ Spring 測試交易也認得 `jakarta.transaction.Transactional`（spring-test 6.2.16 `TransactionalTestExecutionListener:161` →
  spring-tx `AnnotationTransactionAttributeSource:86-90`），所以 import 錯了**不會報錯**，只是跟專案慣例不一致。
  ⑧ Mockito mock interface 時 `default` 方法也被 mock 掉（不執行實作）——把規則放進 port 的 `default` 方法會讓既有 stub 失效
- **Spring Boot 的 `Duration` 簡寫只接受「一個數字＋一個單位」**（P4.5-06 Step 3 發現；`DurationStyle.SIMPLE`，Boot 3.5.16）：`299s`、`15m` 可以，**`4m59s`、`1h1s`、`1h30m` 不行** →
  `IllegalArgumentException: '4m59s' is not a valid duration`，啟動照樣失敗（最外層點名屬性），但 **`rootCause()` 只有值、沒有屬性名**。
  組合值用 ISO-8601（`PT4M59S`）。測試地雷：驗證規則的失敗案例用了組合寫法 → 空殼階段就紅（轉換錯誤，不是缺規則）＝**紅在錯的原因**；
  斷言 `rootCause()` 含屬性名才把它抓出來。紅燈檢查點要核對失敗訊息，不只數量。
- **nginx 的 `add_header` 不會從外層合併，404 預設也不帶**（P5-06 Step 4，2026-12-20 nginx 1.30.9 暫存容器實測）：某一層（`location`）只要有**任何一個** `add_header`，外層（`server`、`http`）的 `add_header` 就全部不繼承，不報錯、`nginx -t` 照過。`frontend/nginx.conf` 兩個 `location` 都有自己的 `Cache-Control` → server 層的安全 header 等於沒寫。修法：server 層 `add_header_inherit merge;`（nginx 1.29.3 起；放在 server 層會往下作用到每個 `location`）。另外 `add_header` 沒有 `always` 只加在 2xx、3xx，404 什麼都沒有。釘住：`smoke.sh` 第 7 段在 200 和 404 各檢查一次三個安全 header（拿掉 `merge` 那行實測 FAIL 在 `frontend page`）。
- **在 VM 的子目錄跑 `docker compose`，`COMPOSE_FILE` 不會套用**（P5-06 Step 6-3，2026-12-20 正式站 VM 實際發生）：在 `~/url-shortener/docker/nginx/certs` 跑 `docker compose …`，compose 往上找到 `docker-compose.yaml`，但 `.env` 裡的 `COMPOSE_FILE` 沒套用 → 只用 base 檔：app／postgres 變成 `:dev`（`pull access denied`，build 被拒：`additional privileges requested`），`up` 在建任何容器之前就停（nginx 仍 `Up 2 weeks`，什麼都沒換）；同一個目錄的 `nginx -t` 照樣 `successful`，但只驗了 base 設定，沒掛 `tls.conf`／`certs/`，**等於沒驗**。給 VM 指令時每一段都以 `cd ~/url-shortener` 開頭，檢查點先看提示字元和 `docker compose config --images | grep ghcr`。同一天學習者也把 VM 的指令貼到筆電跑過一次（提示字元 `let02-desktop`）：驗收輸出時先看提示字元是哪台機器。
- **Buildx 的 `type=gha` 快取預設名字都是 `buildkit`**（P5-06 Step 5，2026-12-20 查 Docker 文件 build/cache/backends/gha）：同一個 repo 裡兩個 image 都寫 `cache-to: type=gha` 不加 `scope=`，後寫完的蓋掉先寫的（"each build will overwrite the cache of the previous, leaving only the final cache"）——不報錯、CI 照綠，只是 build 一直變慢。每個 image 給自己的 `scope=`，`cache-from` 和 `cache-to` 都要加。`frontend-image` 用 `scope=frontend`；新增第三個 image 時也要給。
- **actionlint 對 Summary 的 echo 報 `SC2016:info`**（P5-06 Step 5）：`echo '…`docker-compose.versions.yaml`…'` 的反引號是 Markdown，本來就不該展開；`ci.yml` 兩個 job 和 `postgres-image.yml` 都有，是 info 不是錯誤。用 actionlint 當檢查點時，預期輸出要先對現有檔案跑一次再寫。
- **`curl -D` 寫出的 header 每行以 `\r\n` 結尾**（P5-06 Step 4）：`grep -x` 或用 `$` 對齊行尾會因為多一個 `\r` 對不到 → 先 `tr -d '\r'`。比對含 `'`、`;` 的 CSP 用 `grep -F`。
- **`IntegrationTestBase` 的 `@Testcontainers` 是 no-op**（2026-10-01 P2.5-07 課中發現，未登記為任務）：
  它只管理 `@Container` 欄位，而這裡沒有任何 `@Container`（容器由 static block 手動 `start()`）。
  真正起作用的是容器欄位＋`@ServiceConnection`。拿掉行為不變；留著會誤導讀者（學習者就以為它是必要元件）

## 已修（碰到同一區域時用 find-notes 查；不要整節讀）

- ~~🟡 **每次載入頁面都 refresh，沒有 cookie 也扣 `refresh` 的每位址額度**（§F2@12-20 → **P5.5-02**，2026-12-20 拋棄式 stack 實測：20 次 `401` 後 `429`、`Retry-After: 12`）~~ → **P5.5-02 已修（2026-12-22，commits `1063cc7` 後端、`7e608c4` 前端；筆記 `P5.5-02-refresh-limit-on-page-load.md`）：** 前端在 `localStorage` 存登入旗標，沒有旗標就不在載入時 refresh；`RateLimitFilter` 的 `refresh` 規則只在請求帶著 `RefreshTokenCookie.NAME` 時扣令牌；429 時 `Unavailable` 頁和登出 toast 照實說並給秒數。仍有效的地雷：① 「有沒有 refresh cookie」存在兩處（filter 的 `WebUtils.getCookie`、controller 的 `@CookieValue`），只能往一個方向不同——filter 判定免費的請求，controller 一定不碰資料庫；filter 改成自己解析 `Cookie` header 會讓帶假 cookie 的 refresh 不受限流，沒有測試會紅（和 B-19 匿名的兩處定義同一種）。② 旗標和 cookie 可能不同步：部署這個改動的當天，所有已登入的人要重新登入一次；以後改旗標的鍵名也一樣。③ 使用中 refresh 的 429 仍回 `network`（「Can't reach the server」）；改它要連 `LinksPage`、`StatsPage` 一起補分支。教訓不變：**限流額度會被新的呼叫者悄悄繼承**——加一個「每次載入就打」的請求時，先問它扣哪個 bucket、誰共用那個 bucket。
- ~~🟡 **README 有中英兩份，文件 commit 常只改一份**~~ → **P5.5-03 已修（2026-12-21）：** `smoke` job 第一個 step `scripts/check-doc-sync.sh` 比對三種數量（每份 README 的 smoke 表列數＝`grep -c '^expect '`、兩份 README 的標題數、兩份 runbook 的標題數；標題只數程式碼區塊外的，區塊裡的 bash `#` 註解會誤報——`grep -c '^#'` runbook 是 58、真正的標題 21）。**剩下的風險：** 只比數量，同一列或同一段沒翻、翻錯它看不到；`smoke.sh` 的 `expect` 寫在縮排裡（迴圈、函式內）不會被 `^expect ` 數到。原文：（→ **P5.5-03**；P5.5-01 Step 5（2026-12-21，學習者選 3）已把中文版的落後處補齊——線上版那一行、功能清單的匿名連結、smoke 表 11–17 與 429 段、CORS「會放在」、Open redirect，比 §F3 列的四處多一處功能清單——兩份各 312 行、smoke 表各 17 列＝`grep -c '^expect '`，P5.5-03 剩 CI 檢查；§F3@12-20：P5-06 `ad095f3`、`3c30866` 與 P5-07 `359d29e`（導師代寫）又只改英文版，第三次 → 改成 CI 檢查）（2026-12-14 發現）：P5-01 的 `a5f2bc7` 只改 `README.md`，`README.zh-TW.md` 缺了整段 CORS 和純文字 403 段，到 P5-02 才補（`07387ba`）。改 README 時 `git diff --stat` 要同時出現兩份；`docs/deploy.md`／`deploy.zh-TW.md` 同理——P4.7-03 的 `8d46343` 只在英文 runbook 加了〈Refresh token reuse〉一段，中文版沒有（2026-12-14 發現）。
- ~~🟠 **P4.7-01：nginx、redis、rclone 三個第三方 image 沒有版本紀錄、也沒有人會更新**（§F1@12-01 → **P4.7-01**）~~ → **P4.7-01 已修（2026-12-02，commits `a344304`、`ea64b32`，PR #29；rclone 1.76.0 經 Dependabot PR #30／#31 部署；筆記 `P4.7-01-third-party-image-pinning.md`）。** 仍有效的地雷：別把 tag 改回浮動的（`1.30-alpine@…`，當下測不出來）；`config --images` 要加 `--profile backup`。原文：`nginx:1.30-alpine`、`redis:7-alpine` 是浮動 tag，`rclone/rclone:1.75.2` 可被重新推送；
  `docker-compose.versions.yaml` 只有 `app`、`postgres`，Dependabot 不讀 compose 檔，runbook 只 `pull app`／`pull postgres`。compose 預設 `pull_policy: missing` → VM 上的 nginx 停在第一次拉下來的版本（對外終結 TLS，卻收不到修補）；
  不帶服務名的 `docker compose pull` 會讓下一次 app 部署順便重建 nginx／redis，舊 digest 沒記、退不回去；CI 的 `smoke` 與還原演練每次拉最新的 → 「`main` 就是正式站」對這三個不成立。
  修的時候：釘**完整版本 tag**＋digest，不要只在浮動 tag 後面加 digest（見下方「釘選的兩個反直覺」②：digest-only 更新可能被 Dependabot 壓掉）；Dependabot `docker-compose` ecosystem 會不會掃到這些檔名要先查證
- ~~🟠 **P4.7-02：`logout` 與同時進行的 `refresh` 重疊時，logout 回 204、新簽的 refresh token 仍有效**（§F2@12-01 → **P4.7-02**）~~ → **P4.7-02 已修（2026-12-03）：`AuthService` 的 private `revokeFamily` 先 `lockValidTokens(familyId)`（`@Lock(PESSIMISTIC_WRITE)` → `for no key update`，port 回傳 `void`）再撤銷，logout 與 reuse 偵測共用；3 個 `refreshWhileHeldOpen` 測試釘住；筆記 `P4.7-02-logout-refresh-race.md`。剩下的縫與升級條件見 `decisions.md`。** 原文（拋棄式 PostgreSQL 16 實測）：`revokeFamily` 是單一 `UPDATE … WHERE family_id = ? AND revoked_at IS NULL`；
  READ COMMITTED 下它在被 refresh 鎖住的舊列上等待、等完只重新檢查**那一列**，refresh 同一個交易插入的新列不在它的語句快照裡 → 舊列 `revoked_at` 有值、新列 `revoked_at IS NULL`，登入活到 `expires_at`（最長 7 天）。
  **reuse 偵測只在「出示的就是正在被換新的那張」時不會漏**（它的 `markUsed` 被同一列的鎖擋住，之後的 `findByTokenHash`／`revokeFamily` 是 competing 交易 commit 之後的新語句）。
  **出示的是同 family 較舊、已用過的 token 時，reuse 偵測和 logout 都會漏**（2026-12-02 導師在拋棄式 PostgreSQL 16.15 實測：A 已用、B 有效，T1 換新 B→C 並暫停；T2 用 A 做 reuse 偵測或 logout → `markUsed(A)` 立刻回 0、沒有等待，`revokeFamily` 在 T1 commit 前開始 → C `revoked_at IS NULL`）。審查與任務原文「Reuse detection does not have this hole」只涵蓋同一張的情況；
  「先鎖住出示的那一列」也只補同一張（同次實測：同一張 → B 被撤銷；舊的 A → C 仍漏）。鎖住 family 裡還有效的列（`… WHERE family_id = ? AND used_at IS NULL AND revoked_at IS NULL FOR UPDATE`，或 `FOR NO KEY UPDATE`）兩種情況都補上；剩下的縫：鎖完到 UPDATE 之間，剛拿到新 token 的 client 又換新（實測要人為拉長間隔才重現）。
  `docs/deploy.md` 的 *Disable an account* 第 3 步已為同一個視窗補償。測試用 latch 控制重疊，隨機撞執行緒不穩定。不要靠提高全域隔離等級，也不要「撤銷兩次」
- ~~🟡 **P4.7-03：reuse 偵測觸發時沒有任何 log**（§F3@12-01 → **P4.7-03**）~~ → **P4.7-03 已修（2026-12-03）：只在 reuse 分支記一行 WARN（`familyId`、`familyUserId`），過期／未知不記，`docs/deploy.md` Logs 一節寫了從 nginx 401 的 `rid` 找到它；決策見 `decisions.md`「reuse 偵測的 log」。**
- ~~🟡 **P4.7-04：runbook 第一條規則被自己的步驟違反**（§F4@12-01 → **P4.7-04**）~~ → **P4.7-04 已修（2026-12-02）：規則改成「不進 `.env`、不寫進硬碟，只在還原期間放 `/dev/shm`，結束時刪」，第 586 行到期表的 restore token 輪替改成「換密碼管理器 → 刪舊的」；筆記 `P4.7-04-docs-follow-the-rehearsal.md`。** 原文：`docs/deploy.md:248`／`deploy.zh-TW.md:248` 寫 restore token「絕不放到 VM 上」，但 `:262-263`、`:403` 的步驟把它放在 VM 的 `/dev/shm/restore.env`（RAM，第 10 步刪除）。2026-11-15 §F2 就點過這條，演練重寫文件時沒碰到。兩種語言一起改
- ~~🟠 **正式環境還原沒演練過；大綱沒處理 Redis 與還原點之後的下架**（§F2@11-15 → **P4.6-03**）~~ → **P4.6-03 已修（2026-11-30 新 VM 演練，RTO 62 分；`FLUSHDB`、下架紀錄重放進了 runbook；筆記 `P4.6-03-production-restore-rehearsal.md`；剩下的文件一致性 → P4.7-04）**。序列還原後往前跳（WAL 每次預記 32 個值），遺失區間超過 32 次 `nextval` 就不夠 → `setval` 仍必要。
- **P5-04 已實作（2026-12-17，commit `62e273a`；logout 也進同一把鎖：`1a75178`）。** 🟠 **前端的 refresh 沒有用 Web Locks 包住 → 同時開兩個分頁就被登出**（前端前置 問題 3，2026-12-12；**P5-04 Step 7 已實作**，2026-12-17）：access token 只在記憶體（每個分頁各一份），refresh cookie 所有分頁共用；兩個分頁同時拿 R1 換新 → 後到的是重放 → `revokeFamily` 連剛發的 R2 一起撤銷 → 兩個分頁都登出。不會報錯，只會被回報「莫名登出」。single-flight（`refreshOnce`）只合併**同一個分頁**的 refresh，擋不住這個。修法：`refresh()` 的網路呼叫包在 `navigator.locks.request('url-shortener:refresh', …)` 裡，**回應處理完才放鎖**（送出就放鎖等於沒鎖——改壞版實測紅）。釘住它的是 `client.test.ts` 的 `two tabs restoring at once…`，它的假伺服器必須在讀罐子和換罐子之間 `await`，否則拿掉鎖也綠。**已接受的剩餘風險**：伺服器已換新、回應在路上遺失（斷網、請求途中關分頁）→ 瀏覽器還拿著用過的 token → 下次換新被登出；升級條件仍是 B-01 的「使用者回報被誤登出」→ 才考慮後端寬限期。
- **P4.7-05 已修（2026-12-06，commit `22fe85f`）。** 🔴 **同一張 refresh token 並發重放時偶發 deadlock → 輸家回 500（P4.7-02 引入，Boot 3.5／4 都有；P4.7-05 已修，2026-12-06）**（2026-12-04，B-21 合進 `main` 後 CI run #64 的 `test` 紅：`refresh_shouldLetExactlyOneOfConcurrentRequestsSucceed` → `CannotAcquireLockException`；同一個 commit 在 PR #33 上是綠的）。導師 scratchpad 實測（16 條執行緒、`@RepeatedTest(400)`、`taskset -c 0,1`、rate limit 調大）：`3ac2e70`（Boot 3.5，含 `lockValidTokens`）2/400、B-21（Boot 4）2/400，PostgreSQL `ERROR: deadlock detected`（`waits for ShareLock on transaction` / `ExclusiveLock on tuple`，其中一次被中止的是 `markUsed` 的 UPDATE）；**`faaf5bf~1`（P4.7-02 之前）0/400**。探針：發生 deadlock 的那一輪（16 條裡 14 條 deadlock）仍是 1 個成功、family 0 張未撤銷 → 觀察到的後果是輸家 500 而不是 401，撤銷沒有漏（只有一個樣本）。正式站 `6e6df29` 早於 P4.7-02，目前沒有這個問題。**循環（P4.7-05 Step 1–2 分析，拋棄式 PostgreSQL 每次重現）：** 等過鎖的 `markUsed` 回 0 時仍握著 R（先鎖最新版本再重新檢查 WHERE）；W commit 後才開始的請求不鎖 R、先由 `lockValidTokens` 握住 N，再由 `revokeFamily` 的 UPDATE 要 R → 與「握 R 要 N」的排隊請求成環。**修法定案：** `revokeFamily` 只改還有效的列（`decisions.md`「撤銷只改還有效的 token」）；教科書的「整個 family `ORDER BY id`」在 family 有更舊的已用 token 時仍死結，而只有兩列時不會 → 既有並發測試抓不到這個錯誤修法。總鎖 → B-26。 **已修（P4.7-05）：** `revokeFamily` 的 UPDATE 加 `t.usedAt IS NULL`，由 `refresh_shouldReturn401ToEveryReplay_whenOneWaitsForTheWinnerAndOneArrivesAfterItCommits` 每次重現的順序釘住。**留下的通則：** ① 等過鎖的 UPDATE 回 0 列仍握著那一列到交易結束——加任何「先鎖別的列」的步驟前，把同交易裡前面語句留下的鎖也算進去；② 新的撤銷路徑（例：登出所有裝置）若又去改用過的列，循環就回來 → B-26；③ 數「還能用的 token」一律三個條件，不能只看 `revoked_at IS NULL`。
- **B-21 已修（2026-12-04，commit `6c3a2b9`：`spring-boot-starter-flyway`）。** 🔴 **Boot 4 只依賴 `flyway-core`、沒有 `spring-boot-starter-flyway` → Flyway 不會在啟動時執行，正式站不報錯**（B-21 Step 1，2026-12-04，scratchpad 副本把版本改成 4.1.3 後查 `runtimeClasspath`：沒有 `spring-boot-flyway` 模組；官方 4.0 migration guide：「now need to replace that with `spring-boot-starter-flyway`」）。整合測試從空資料庫開始 → `ddl-auto: validate` 找不到表、大聲失敗；正式站已有 V1–V5 的表 → `validate` 通過、照常啟動。之後改欄位的 migration 會在部署時讓 `validate` 失敗（大聲）；**不改 entity 的 migration（index、資料修正、constraint）永遠不會執行，也沒有人發現**。同類：Boot 4 模組化後，任何「直接依賴函式庫、沒用 starter」的技術都要查 auto-configuration 模組還在不在 classpath。
- ~~🟡 **3.5 線之後的 Tomcat／Security 修補沒有人會送來**（P4.5-04）~~ → **B-21 已修（2026-12-04 部署 `sha-9dcb0a1`，Boot 4.1.3）**：BOM 管的修補隨 4.1.x patch 由 Dependabot 送來（Boot／springdoc 的 minor 被 ignore 到 4.2，期限 2027-07-31，見 `decisions.md` ⑦）。

- ~~🟡 **`expiresAt` 沒有上限**（§F3@11-15 → **P4.6-02**）~~ → **P4.6-02 已修（2026-11-29，commit `53940d1`，`@MaxYearsFromNow(1)`，筆記 `P4.6-02-expires-at-upper-bound.md`；12-01 phase review 確認 image `6e6df29` 含此修正）**。守門：`CreateUrlRequestValidationTest`（邊界 `+0 s`／`+1 s` 兩側）、`ExpiresAtUpperBoundIntegrationTest`。原問題：`+300000-01-01T00:00:00Z` → PostgreSQL `timestamp out of range`（SQLState 22008）→ 500；帶 alias → 被 B-10 的猜測翻成 409 `duplicate-alias`。
  「上限沒對齊下游」家族第四次，第一次是**值域**不是長度（`ZonedDateTime` 年份到 9 位數、`timestamptz` 到 294276 年）
- ~~🟠 **帳號列不見後，有效的 token 仍能建立無主連結**~~ → **P4.6-01 已修（2026-11-18，commit `60bf75a`＋測試 `133f271`＋runbook `c7e6b0e`，筆記 `P4.6-01-valid-token-missing-account.md`；正式站未部署）**，決策見架構決策區「token 有效、帳號不在」。守門：`MissingAccountIntegrationTest`（三端點同一個 401）、`UrlOwnershipIntegrationTest`（非擁有者 403＋`type`＋DB 仍啟用）、三個 service 測試的 `verifyNoInteractions`（先查帳號）。不要做：把 `getAuthenticatedUser` 改回 `orElse(null)`；在 handler 自組 401（格式只由 `problemWriter` 決定）；runbook 改成先 `DELETE` 帳號。原文：（§F1@11-15 → **P4.6-01**）：`UrlService.generateShortUrl:57` `orElse(null)` → 201、`user_id NULL`、任何人用 API 都停用不了（本機實測）；`deactivate`／stats 同一個查詢卻是 403。
  `ON DELETE SET NULL` → **刪帳號不會下架對方的連結**。至少 3 個整合測試（`ForwardedHeaders`／`RequestIdHeader`／`StructuredLogging`）用不存在的 `nobody@example.com` 建資料，修好會紅
- ~~🟠 **IPv6 下 per-IP 限流失效**~~ → **P4.5-01 已修（2026-11-10，commit `e04bc98`，筆記 `P4.5-01-ipv6-rate-limit-key-and-bucket-expiry.md`；正式站已部署 2026-11-12 `sha-10f322b`）**。原文：（§F1@11-09 → **P4.5-01**）：key ＝ 完整位址，一個 /64 有 2⁶⁴ 個位址 → 登入 BCrypt 無限次（2 vCPU burstable）；限流排在授權之前 → **匿名請求也會長 bucket**（本機實測 `401×10 → 429`）。正式站有 AAAA。修：IPv6 用 /64、IPv4-mapped 當 IPv4、解析不可觸發 DNS；「補滿的 bucket ＝ 新 bucket」→ 閒置超過補滿時間可安全丟
- ~~🟠 **redirect 每請求寫一列、UA 原樣入庫且不限流**~~ → **P4.5-02 已修（2026-11-10，commit `221b765`；正式站已部署 2026-11-12 `sha-10f322b`）**，決策見架構決策區「點擊資料與 redirect 防濫用」。原文：（§F2@11-09 → **P4.5-02**）：本機實測 8000 bytes 照存（隨機字元 TOAST 壓不動；8300 → nginx 400）；`queue-capacity` 註解的「25 MB」假設 ~500 bytes/task → 8 KB UA 時 ≈ 400 MB。**有上限的 queue 只限筆數不限大小**。`user_agent`／`ip_address` 沒有任何功能在讀
- ~~🟠 **`originalUrl` 無長度上限**~~ → **P4.5-03 已修（2026-11-12，commit `f50a431`，筆記 `P4.5-03-original-url-length-limit.md`；正式站已部署 2026-11-12 `sha-10f322b`）**，決策見架構決策區「`originalUrl` 長度上限」。原文：（§F3@11-09 → **P4.5-03**）：本機實測 ≈4.5 KB → 201 但經 nginx **502**（`proxy_buffer_size` 預設一個 page＝4 KB）、≈9 KB → Tomcat `HeadersTooLargeException` 500；**失敗的 redirect 仍記點擊**（點擊在回應寫出前記錄）。
- ~~🟠 **README main flow 用保留字 `docs` 當 alias → 第 2 步 400**~~ → **P4.5-05 已修（2026-11-15，commits `c421ae7`（腳本）、`7943b2d`（`smoke` job）＋README／`deploy.md`／CLAUDE.md；筆記 `P4.5-05-executable-docs-smoke-script.md`）**，決策見架構決策區「文件指令的執行機制」。守門：`scripts/smoke.sh` 由 CI 的 required `smoke` job 每個 PR 跑；README 只留步驟表＋指向腳本（**不要把可執行的 curl 加回 README**）。原文：（§F5@11-09 → **P4.5-05**）：B-18（`curl -sI` 沒跑過）之後**第二次**「文件指令沒被執行」→ 修機制（可執行的 smoke 腳本），不只修內容
  spring-web 6.2.16 `HttpHeaders:1370-1371` `setLocation` 用 `toASCIIString()` → 中文 1 字＝9 個 header 字元 → 要量編碼後長度（長度單位家族第三次：P3.5-04、P3.6-01）
- ~~🟠 **Spring Boot 3.5.11：3.5 OSS 2026-06-30 結束、最後 OSS patch 3.5.16**~~ → **P4.5-04 repo 端已修（2026-11-12：3.5.16、Dependabot 四段＋7 天冷卻期、actions 釘 SHA、VM 釘 tag＋digest；正式站已部署 2026-11-12 `sha-10f322b`、第一批 Dependabot PR #16／#17 已合併）**，決策見架構決策區「依賴更新與供應鏈釘選」。原文：（§F4@11-09 → **P4.5-04**、**B-21**）：Dependabot 只看 `docker/postgres`；actions 用可變 tag 且 `image` job 有 `packages: write`；GHCR 的 `sha-` tag 也可被覆寫（釘 digest 才算釘死）
- ~~🟡 **`jwt.expiration` 是無單位、無驗證的毫秒 `@Value Long`**~~ → **P4.5-06 已修（2026-11-17，commit `659894e`，筆記 `P4.5-06-jwt-expiration-duration.md`）**，決策見架構決策區「JWT 設定分兩處讀」。守門：`JwtPropertiesTest`（`0`／`-5m`／`15`／`299s`、`3601s`／`15h` 啟動失敗）；secret 的 fail fast 只有 `env -u JWT_SECRET` 手動實測，**沒有自動測試**。原文：（§F6@11-09 → **P4.5-06**）：`JWT_EXPIRATION=15` 啟動成功、登入後全部 401。搬進 `@ConfigurationProperties` 時 **`JWT_SECRET` 別跟著搬**（placeholder 字面值地雷 → 失去 P3.5-02 的 fail fast）
- ~~🟠 **註冊密碼 > 72 UTF-8 bytes → 500**（§F1@10-27 → **P3.6-01**）~~ → **P3.6-01 已修（2026-10-27，commit `27c4ca6`，筆記 `P3.6-01-password-length-units.md`）**。
  原問題：`@Size(max = 72)` 數 UTF-16 `char`，BCrypt（spring-security-crypto 6.5.8 `BCrypt:590,615-616`）數 UTF-8 bytes → `encode` 丟 `IllegalArgumentException` → catch-all 500。
  **定案：** `password` ＝ `@NotBlank`＋`@BcryptPassword`（72 UTF-8 bytes、`<=`、`getBytes(UTF_8)` 與 BCrypt 同換算；72 寫死在有名字的 constraint）＋`@Size(min = 8)`（政策，字元）。
  **不要把 `max` 加回 `@Size`**：被 bytes 涵蓋、只會造成同欄位雙觸發（→ P3.6-04）。**接受 Unicode**（學習者否決 ASCII-only：違反驗收標準與 NIST）。
  守門測試：`UserPasswordLengthIntegrationTest`（72 bytes → 201、75 bytes → 400，皆有前提斷言；整合測試才會執行真 BCrypt）
- ~~🟡 **`Retry-After` 往下取整**（§F2@10-27 → **P3.6-02**）~~ → **P3.6-02 已修（2026-10-27，commit `2762573`，筆記 `P3.6-02-retry-after-rounding.md`）**。
  原問題：`/ 1000_000_000` 往 0 截斷 → 剩 0.59 s 送 `0`、59.4 s 送 59。與 P3.5-08 TTL **取整方向相反**（TTL「最多」→ 往下、`Retry-After`「至少」→ 往上）。
  **定案：** package-private `static toRetryAfterSeconds(long nanos)` ＝ `Math.max(1, Math.ceilDiv(nanos, 1_000_000_000))`。
  **不要拿掉 `max`：** Bucket4j 8.14.0 被拒絕時也可能回 **0 ns**——Javadoc 只保證 consumed → 0；greedy refill 的等待時間本身是整數除法
  （`BucketState64BitsInteger:564` `divided / refillPeriodTokens`）→ `refillToken ≥ 2` 時、真實等待 < 1 ns 會捨成 0（scratch 以自訂 `TimeMeter` 實測：
  capacity 2、每 1_000_000_001 ns 補 2、t=0 用光、t=5e8 再要 → `isConsumed=false nanosToWait=0`）。`RateLimitProperties` 的 `refillToken` 只有 `@Positive`，2 是合法設定。
  另：`:533-534` 要求 token > capacity 時回 `Long.MAX_VALUE` → 不要手寫 `(n + 999_999_999) / 1e9`（溢位）。
  守門測試：`RateLimitFilterTest` `@CsvSource`（0／1／1e9／1e9+1）＋MAX 溢位測試（換算）、`login_shouldReturn429…`（接線，要留著）。
  ⚠️ **`@CsvSource` 裡數字不能寫底線**：JUnit 用 `Long::decode`（junit-platform-commons 1.12.2 `StringToNumberConverter:29`）
- ~~🟡 **`cache.ttl-hours` 無驗證**（§F3@10-27 → **P3.6-03**）~~ → **P3.6-03 已修（2026-10-28，commit `2f6591d`，筆記 `P3.6-03-cache-ttl-startup-validation.md`）**。
  原問題：`0` 啟動成功 → 無期限分支 `Duration.ofHours(0)` → `EX 0` → cache miss 全 500；有期限分支 `min(remaining, 0)` → guard → 安靜地永不 cache。
  **定案：** `CacheProperties` record（`@Validated`、prefix `cache`、`@DurationMin(seconds = 1) @DefaultValue("12h") Duration ttl`＋一行註解「不是 `millis = 1`」），
  由 `infrastructure/config/CacheConfig` 註冊（**不要**放 `SecurityConfig`：那裡只放它自己用的 `RateLimitProperties`）。
  **key 改名 `cache.ttl-hours` → `cache.ttl: 12h`**（學習者選 A；不選 `@DurationUnit(HOURS)`：`ttl-hours: 30m` 也合法、名字會說謊）。
  **實測（scratch，Boot 3.5.11）：** `0s`／`-1s`／`999ms`／`12`（純數字 = 12 ms）→ 啟動失敗；`1s`、`12h` 成功；沒設 → `PT12H`；
  **舊 key `cache.ttl-hours=0` → 安靜忽略**（`ignoreUnknownFields = true`）→ `PT12H`；**`cache.ttl=`（空字串）→ 安靜退回 `PT12H`**（P4-02：compose 的「沒設 → 空字串」對這個值不會報錯，與 `JWT_SECRET=` 被 jjwt 擋下不同；P4-02 因此不在 compose 傳 `CACHE_TTL`）；
  啟動報告 `Property: cache.ttl`／`Origin: System Environment Property "CACHE_TTL"`（relaxed binding 已驗證）。
  守門測試：`CachePropertiesTest`（`ApplicationContextRunner`，**不讀 YAML**；失敗案例兩行斷言 `hasFailed()`＋`getFailure().rootCause().hasMessageContaining("cache.ttl")`——
  課中第一版 `long ttl` 的三個失敗案例在只有 `hasFailed()` 時會**綠**（`NumberFormatException`），第二行才抓到）。
  ⚠️ `new CacheProperties(...)` 直接建構**不經驗證**（只有綁定時才驗）——目前只有測試這樣做
- ~~🟠 **同一欄位兩條驗證錯誤 → 401 空 body**（P3.6-01 課中發現 → **P3.6-04**）~~ → **P3.6-04 已修（2026-10-28，commit `a7ad218`，筆記 `P3.6-04-multi-violation-error-contract.md`）**。
  原問題：`extractFieldErrors` 的 `toMap` 沒 merge function → handler 本身丟 `Duplicate key` → **Spring 不替 handler 丟的例外找任何 handler**
  （spring-webmvc 6.2.16 `ExceptionHandlerExceptionResolver:473-483`：WARN 後 `return null`，回頭預設處理原例外）→ `sendError(400)` → `/error` 未 permit → **401、空 body**。
  **不只 password**：email `" "`（`@NotBlank`＋`@Email`）、300 字元（`@Email`＋`@Size`）同樣雙觸發（scratch 實測）。
  **錯誤契約定案（學習者選 C，推翻導師建議的 B「接成字串」；理由：`frontend/` 是空的，沒有 client 時改契約最便宜）：**
  `ErrorResponse.fields` ＝ `Map<String, List<String>>`，**一律陣列**（不做「1 條字串／多條陣列」）；陣列依訊息字母序（`sorted` 在 `groupingBy` 之前即可，`groupingBy` 依序入組）；
  `Comparator.nullsLast`（`getDefaultMessage()` 是 `@Nullable`——handler 內 NPE 會重演 401）。以 `fix(api)!:`＋`BREAKING CHANGE:` footer 宣告。
  **改 `fields` 形狀的觸發條件：** 出現真正的 client 後，任何形狀變更都要走 additive（另加欄位）或版本化，不能再直接改。
  **查證：** HV 8.0.3 violation 存在 `HashSet`（`AbstractValidationContext:415`），`hashCode` 含 `identityHashCode(rootBean)`（`ConstraintViolationImpl:315`）→
  同一請求順序隨機（1000 次：428／572；同一支程式重跑結果相同 → 測試裡可能一直剛好綠）。
  守門測試：`ValidationErrorIntegrationTest`（`RANDOM_PORT`，password `""`／`" "`、email `" "`；狀態碼放第一個斷言）、
  `GlobalExceptionHandlerTest`（純 JUnit；反向加入 `FieldError` 守排序、`null` 訊息守 `nullsLast`；`new MethodArgumentNotValidException(null, …)`——
  `MethodParameter` 只有 `getMessage()` 用到（spring-web 6.2.16 `:93-96`），**handler 若改成 log `ex.getMessage()` 這兩個測試會 NPE**）、
  `UserPasswordLengthIntegrationTest`（`hasItem(containsString("72 bytes"))`，不用 `[0]`：綁死排序）。
  🔴 **測試地雷：MockMvc 不做 error dispatch → 這類 bug 在 MockMvc 是「400 空 body」，只斷言 `status().isBadRequest()` 修前修後都綠**；
  斷言 body 或用 `RANDOM_PORT` 才抓得到。Jackson `JsonNode.get("a/b")` 是查名字叫 `a/b` 的欄位（回 `null`），路徑要用 `at("/a/b")`
- ~~🟡 **密碼下限數的是 UTF-16 `char`**（P3.6-01 課中發現 → **P3.6-05**）~~ → **P3.6-05 已修（2026-10-29，commit `5272272`）**。
  原問題：`@Size(min = 8)` 對 BMP 外字元算 2——`"😀"×7`（`length()` 14）、家庭 emoji 👨‍👩‍👧（5 code points、`length()` 8）都能註冊；NIST SP 800-63B §5.1.1.2 以 code point 計。
  **定案：** `password` ＝ `@NotBlank`＋`@BcryptPassword`＋`@MinCodePoints(8)`（`value()` 參數、`initialize` 存 `min`、`codePointCount(...) >= min`、`null → true`）。
  不塞進 `@BcryptPassword`：72 是技術限制（寫死）、8 是政策（使用處參數）——改變理由不同。下限**不可**改成 bytes。
  **純收緊**（code point ≤ `length()` → 沒有「修前擋、修後放」）；`LoginRequest` 只有 `@NotBlank`——**登入不可加政策 constraint**（收緊政策會鎖死既有帳號）。
  訊息 `"password must be at least {value} characters"`：單位寫 characters（code point ≥ grapheme → 照訊息數的人不會被誤擋）。
  ⚠️ 已知瑕疵（導師建議的）：annotation 名通用、訊息寫死 `password`——第二個欄位要用時拿掉前綴（字母序會變：`must b…` < `must n…`，測試順序要改）。
  守門測試：`RegisterRequestValidationTest`（真 HV、`validateProperty(…, "password")`、`containsExactly(訊息)` 不用 `isNotEmpty`；😀×7、👨‍👩‍👧 擋＝單位，😀×8 放＝邊界（防 `>`））＋
  `ValidationErrorIntegrationTest` 兩個 password 案例（`["must not be blank", "password must be at least 8 characters"]`）。
  `GlobalExceptionHandlerTest` 仍用舊字串 `size must be between 8 and 2147483647` 當 fixture（綠、只測排序；學習者未換）
- ~~🟡 **密碼未正規化**（P3.6-05 課中發現 → **P3.6-06**）~~ → **P3.6-06 已修（2026-10-29，commit `81a5e04`，筆記 `P3.6-06-password-nfkc-normalization.md`）**。
  原問題：BCrypt 雜湊 bytes → NFC `café`（5 bytes）與 NFD（6）、全形 `１２３４５６７８`（24）與半形（8）hash 不同 →「密碼對卻 401」。NIST SP 800-63B SHOULD 雜湊前 NFKC／NFKD。
  **只驗原始字串會兩邊漏：** `"ﷺ".repeat(8)`（8 code point／24 bytes → NFKC 264 bytes → 500）、`"é".repeat(4)`（8 → 4 code point → **安靜地 201**）。
  ⚠️ 舊的錯例子 `"ﷺ".repeat(4)` 只有 4 code point，原始字串就被 `@MinCodePoints(8)` 擋下（P3.6-06 的 U4 第一版因此紅錯原因；P3.6-05 筆記 §7、analysis.md 已更正）。
  **定案：** `RegisterRequest`／`LoginRequest` 改 **record**，compact constructor 呼叫 `PasswordNormalizer.normalize`（`application/dto`、package-private `final`、`null → null`、`Form.NFKC`）。
  為什麼是建構時（scratch 實測）：HV 8.0.3 對欄位 constraint **讀欄位不讀 getter**；Jackson 2.19.4 沒 setter 時**反射寫 private 欄位**、有 setter 時走 setter；
  Lombok `@AllArgsConstructor` 是 `putfield`、**不走 setter**（`javap`）→ setter 只顧到 Jackson；record 所有建立方式都經過 canonical constructor。
  record 下驗證不重複、違規路徑仍是 `password`。**不要**：把正規化搬去 service／getter、改 NFKC 以外的形式（既有 hash 全部對不上）、拿掉 null 檢查——
  compact constructor 的 NPE → Jackson `ValueInstantiationException`（`JsonMappingException` 子類）→ spring-web 6.2.16 `AbstractJackson2HttpMessageConverter:407-408`
  → `HttpMessageNotReadableException` → **400 `MALFORMED_JSON`、沒有 `fields`**（不是 500）。register 與 login **必須同時改**：只改 register → 同一種寫法也 401。
  record 預設 `toString` 印出所有 component → 兩個 record 都覆寫成 `[email=***, password=***]`（B-09 的 `TokenResponse.accessToken` 同理）。
  helper 不放 `infrastructure/security`（application → infrastructure 反向依賴；且與 BCrypt 無關）；domain 層要處理明文密碼時再搬 domain。
  部署前就註冊的帳號：只有 `NFKC(密碼) ≠ 密碼` 的會 401，server 查不出是誰（沒有真實使用者 → 不加「先試正規化、再試原始、成功就 rehash」）。
  守門測試：`AuthRequestTest`（`MIXED = "café１２３４"` 四種形式只有 NFKC 得到 `"café1234"`；兩個 DTO 各一；`toString` 不含密碼／email）、
  `RegisterRequestValidationTest`（U3 `é`×4、U4 ﷺ×8 前提斷言**兩條規則都寫**、U5 `null` → `must not be blank`）、
  `PasswordNormalizationIntegrationTest`（NFC 註冊 → NFD 登入 → 200；單獨看漏「只改 login」，由 `AuthRequestTest` 補）
- ~~🔴 **自動產生的 short code 會搶走既有 alias**（§F1@10-16 → **P3.5-01**）~~ → **P3.5-01 已修（2026-10-16，commit `918921a`）**，決策見上方架構決策區「命名空間不變式」。
  原問題：產碼迴圈只查 `RESERVED` → `Base62(386) = "go"` 搶走 alias `go`，redirect 先查 `short_code` → 靜默轉去陌生人的網址。
  P2-09 筆記 §6 的錯誤宣稱已更正（刪除線保留＋更正段落）。教訓：**驗證不變式要列出所有寫入路徑**，不是問「我在哪裡檢查過」
- ~~🔴 **`jwt.secret` fallback 是已 commit 的字串、`.env.example` 沒有 `JWT_SECRET`**（§F2@10-16 → **P3.5-02**）~~ → **P3.5-02 已修（2026-10-18，commit `0de73d7`）**，
  決策與實測見下方「P3.5-02 決策與實測」。舊字串仍在 git 歷史——**永遠不可用於任何真實環境**
- ~~🟠 **登入／註冊沒有限流**（§F3@10-16 → **P3.5-03**）~~ → **P3.5-03 已修（2026-10-22，commits `694e8b8`、`063918d`）**，
  決策見上方架構決策區「認證端點限流與時序列舉」，查證見下方「P3.5-03 課中查證」。
  原問題：BCrypt-12 ≈ 267 ms CPU／次 → 每秒 50 次錯誤密碼 ≈ 13 核心；email 不存在時不跑 BCrypt → 時序可列舉帳號
- ~~🟠 **`UserService.register` 沒 catch `DataIntegrityViolationException`**（§F4@10-16 → **P3.5-04**）~~ → **P3.5-04 已修（2026-10-24，commits `8acbbdc`、`c90551e`、`7ef284a`）**，
  決策見上方架構決策區「註冊唯一性與 email 大小寫」。原問題：連點註冊 → 500；email UNIQUE 區分大小寫。
  課中發現、留給 **P4-03**：`UrlService` 的 `alias != null` 分支會把 FK／`short_code` 違反誤標成 409；`DuplicateEmailException` 沒帶 cause
  → P4-03 決策 ⑪：cause 已補（兩個 Duplicate 例外都是 `(message, cause)`）；constraint name 精確翻譯拆成 **B-10**
- ~~🟠 **`click_events` 只有 `(url_id)` 索引**（§F5@10-16 → **P3.5-05**）~~ → **P3.5-05 已修（2026-10-25，commit `02b31b1`）**，決策見架構決策區「`click_events` 複合索引」。
  原問題：7 天查詢成本 ∝ 該 URL 全歷史點擊數；`MigrationIntegrationTest` 是空方法。仍未做：釘住 P2.5-05「`short_code` 只剩一個索引」（可選）
- ~~🟡 **`RedisCacheService.set` 剩餘壽命 < 1 秒 → `EX 0`**（§F8@10-16 → **P3.5-08**）~~ → **P3.5-08 已修（2026-10-27，commits `0dde24a`、`e2433f6`、`a951fb7`）**。
  原問題：`toSeconds()` 捨去，Redis 回 `ERR invalid expire time`→ redirect 500；`:40`／`:48` 兩次 `now()`。B-08 的 catch 會把它蓋掉而不是修好
  🔴 **更正 review §F8「兩次 `now()` 之間過期 → 負數 TTL，同樣出錯」——錯，實際更糟（2026-10-26 備課，scratch 副本打本機 compose Redis 實測；review 文件已就地更正）：**
  `Duration.toSeconds()` 對負值是**往下取整**（`-1µs`、`-0.3s` 都 → `-1`）→ `Duration.ofSeconds(-1)` → spring-data-redis 3.5.9 `ValueOperations:102-106`（`hasMillis` 為 false）
  → `Expiration.from(-1, SECONDS)`，而 `Expiration.isPersistent()` 就是 `expirationTime == -1`（`Expiration:203-205`）→ `LettuceConverters.toSetArgs:557` 不加 `EX`
  → **`SET key value` 沒有 TTL＝永久 key**（實測 `getExpire = -1`）→ cache 命中路徑不檢查過期 → **已過期連結永遠 302，不是 410**，而且沒有任何例外（B-08 的 catch 也看不到）。
  其餘實測：`EX 0`、`-2s`、`-300ms`（→ `PX -300`）、`500µs`（`toMillis` 0 → `EX 0`）全部 `RedisSystemException`；`400ms` → `PX 400` 正常。
  → **改用毫秒精度不能取代 guard**（< 1 ms 仍是 `EX 0`）
  **P3.5-08 決策（2026-10-27 課中，學習者選 A）：剩餘壽命 < 1 秒 → 不寫 cache**（不選 B 進位：cache 比 URL 多活 < 1 秒＝刻意的 302-after-expiry；
  不選 C 毫秒：仍需 guard、只多換到最後一秒的命中）。不變式：**寫入的 TTL ≥ 1 秒且 ≤ 剩餘壽命，否則不寫**。時鐘只讀一次（`else` 內 remaining ≥ 0 → `-1` 消失）；
  `Clock` 用 constructor 注入（`ClockConfig` 既有 bean）。guard 檢查 `ttl`（送給 Redis 的值）不檢查 `remainingSeconds`。
  **兩行承重註解**（`RedisCacheService:39`、`:58-59`）：`now` 那行擋「inline 回去」；`if` 內兩句分別擋「刪掉 `if`」與「湊成最少 1 秒」——別當成冗餘清掉。
  **測試：** `RedisCacheServiceTest` 三個——剩 0.6 秒 `verifyNoInteractions`（修前紅在 NPE：未 stub 的 `opsForValue()` 回 `null`，紅的原因是對的）、
  剛好 1 秒 `EX 1`（防修過頭）、**stepping clock**（`@Mock Clock` 連續回傳兩個 `Instant`，守「只讀一次」——fixed clock 測不到；⚠️ 它 stub 了 `getZone()`，
  `set()` 改用 `clock.instant()` 時要拿掉那行 stub，否則 `UnnecessaryStubbingException`）；`RedisCacheServiceIntegrationTest` 兩個（自己 `new` 被測物＋fixed clock，
  **不覆寫 `Clock` bean**——會另起 context 且波及 `AnalyticsService`；Redis 用自己的真實時鐘倒數 → `getExpire` 斷言 1–1000 ms，實測 998）
  ~~候選任務（未登記）~~ → **已登記為 P3.6-03（§F3@10-27）：`cache.ttl-hours: 0` → 無期限分支 `Duration.ofHours(0)` 一樣送 `EX 0`**（設定值無驗證；與 `Retry-After` 捨去同家族）→ **P3.6-03 已修（`2f6591d`）**。
  `Url.isExpired()` 仍直接 `ZonedDateTime.now()`——`set()` 自己再檢查，不依賴它，刻意不動
- ~~`application.yaml` 的 `logging:` 巢狀在 `spring:` 底下 → 整段靜默失效~~ → **P2.5-02 已修（2026-08-20）**。
  課中發現這是**兩層**靜默失效疊在一起：命名空間錯了之外，`org.hibernate.type.descriptor.sql.BasicBinder`
  是 **Hibernate 5** 的 logger 名，Boot 3.x（Hibernate 6）已改名為 **`org.hibernate.orm.jdbc.bind`**
  （結果取值則是 `org.hibernate.orm.jdbc.extract`）。修好外層後內層仍是死的，而且不會有任何徵兆。
  **驗證設定生效的手法（可重複使用）：看輸出的「形狀」——沒有時間戳前綴的行不是 logger 印的**
- `RateLimitFilter`：`getRemoteHost()`、子字串路徑比對、`@Component` Filter 雙重註冊 → **P2.5-03（§F3）已修**（2026-10-16 驗收）。
  **2026-08-21 課中查證（Boot 3.5.11 / Security 6.5.8 / Tomcat 10.1.52 sources）：**
  ① **review §F3 有一處需修正**——`getRemoteHost()` 在 Boot 內嵌 Tomcat **不會**觸發反向 DNS
  （`Connector.enableLookups` 預設 `false`），現況與 `getRemoteAddr()` 回傳完全相同。改它的理由是
  **契約明確性**（Servlet 規格允許容器回傳 hostname），不是效能。
  ② **雙重註冊現在沒出事是三重僥倖**：security chain order `-100`（`SecurityProperties.DEFAULT_FILTER_ORDER`）
  < `@Component` 自動註冊的 `Ordered.LOWEST_PRECEDENCE` → security chain 那份先跑；`OncePerRequestFilter`
  的便利貼 attribute 名取自 **bean name**（`GenericFilterBean implements BeanNameAware`），同一 instance 故同名；
  `shouldNotFilterAsync/ErrorDispatch()` 預設皆 `true`。**任何一項被改動都會靜默改變行為**
  （例如加 `@Order(-200)`，或把 chain 那份改成 `new` 導致 attribute 改用 class name → 真的跑兩次）。
  **更正（2026-10-01）：** 跑兩次**不會**讓額度腰斬——兩個 instance 各有自己的 `cache` map，看到同一批流量，額度數字不變、
  完全無症狀；要到 **B-02 共用 Redis bucket** 時才會腰斬。啟動時的 `Mapping filters: ...` 是 DEBUG 等級
  （`ServletContextInitializerBeans:242-254`），預設看不到 → 這個不變式只能靠 ArchUnit（P2.5-07）守
  ③ 坑 2 是**誤攔不是繞過**：`POST /api/urls/` 與 `POST /API/URLS` 都會 404（Boot 3 關閉 trailing-slash 比對、
  路徑比對 case-sensitive）。對外別講成安全漏洞。真正會炸的時機是**第一次加 `/api/urls` 底下的 POST 子資源**
  （最可能是 P4-04 若做成 `POST /api/urls/{id}/deactivate`）。→ 已不成立：`RateLimitFilter` 改用 `PathPatternRequestMatcher` 精確比對 `POST /api/urls`，
  P4-04 也選了 `DELETE /api/urls/{code}`。
  ④ **決策：現在不要開 `server.forward-headers-strategy`。** 沒有 proxy 卻信任 `X-Forwarded-For`
  = 任何人可偽造 IP 繞過限流，並讓 in-memory map 無限成長（OOM）。等 **P4-06** 真有 Nginx 再開（P4-02 沒有加 Nginx），
  且選 `native`（Tomcat `RemoteIpValve` 有 `internalProxies` 信任清單；Spring `ForwardedHeaderFilter` **沒有**）。
  ~~同一時機要一起做：`X-Request-Id` 改成信任 proxy 傳來的值~~ → P4-06 改成 nginx 記錄 app 回傳的 id（見 P3-04 段 ④、B-12）。**P4-06 已開 `native`**（信任清單＝Boot 預設私有網段）。
- ~~`@URL` 擋不住 `file:`/`ftp:`；`@Future` 只在 controller 邊界生效~~ → **P2.5-04 已修（2026-08-24）**，
  改用自訂 `@SafeUrl` + `SafeUrlValidator`（`application/dto/validation/`）。課中查證（HV 8.0.3 sources + Java 21 實測）：
  ① **`@URL` 的全部邏輯只有 `new java.net.URL(value)` 一行**——它問的是「JDK 有沒有 handler」不是「安不安全」。
  `file:` `ftp:` `jar:` `mailto:` 全部通過；`javascript:`/`data:` 被擋純屬副作用（沒註冊 handler），**不是設計**。
  `@URL(protocol=...)` 只能鎖單一 protocol，無法表達「http **或** https」。
  ② **`@Pattern("^https?://.*")` 兩頭漏**：`HTTP://example.com` 誤擋（regex 大小寫敏感，但 RFC 3986 的 scheme 是
  case-insensitive）、`http://`（空 host）誤放（`.*` 匹配空字串）。有 parser 可用就別用 regex 猜。
  ③ **`java.net.URI` 比 `URL` 寬鬆**：`javascript:alert(1)` 它照解析成功，所以**必須自己比對白名單**；
  `URI.getScheme()` **不會**轉小寫（`URL` 會），且 `getScheme()`/`getHost()` 都可能是 `null`。
  ④ **`Set.of(...).contains(null)` 會拋 NPE**（`HashSet` 不會）——validator 裡沒防 null scheme 會讓 400 變 500。
  ⑤ **非 ASCII 網域（`https://例子.com`）會被擋**：`URI.getHost()` 回 `null`。**這是刻意的取捨**——短網址服務藏起網址列，
  支援 IDN 等於替 homograph 釣魚消滅最後一道視覺線索。若將來要支援：`IDN.toASCII()` 只吃**主機名**，
  丟整個 authority 進去，有 userinfo 就會產生垃圾（`user:pw@例子.com` → `xn--user:pw@-sx2m358g.com`）。
- ~~`short_code` 的 UNIQUE constraint 已隱含 index，`idx_urls_short_code` 是重複索引~~ →
  **P2.5-05 已修（2026-09-30，commit `065c340`，`V2__drop_duplicate_short_code_index.sql`）**。
  ⚠️ PostgreSQL 不會自動為 FOREIGN KEY 建 index（MySQL InnoDB 會）——`click_events.url_id` 的 `ON DELETE CASCADE` 與依 `url_id` 聚合
  原本靠 `idx_click_events_url_id`；**P3.5-05 起改靠 `idx_click_events_url_id_clicked_at` 的前綴**（V4 已刪舊索引，見架構決策區）
- ~~🔴 **`GlobalExceptionHandler` 的 `@ExceptionHandler(Exception.class)` catch-all 把 Spring MVC 框架例外全部壓成 500**~~
  → **P4-03 Step 1 已修（2026-11-01，commit `9453f9b`）**：`extends ResponseEntityExceptionHandler`＋catch-all `log.error`，守門 `FrameworkExceptionIntegrationTest`。以下為原內容：
  （2026-08-22 P2.5-03 驗收時**由學習者自己發現**：`POST /api/urls/` 回 500 而非 404）。
  `NoResourceFoundException` 自己 `implements ErrorResponse` 且 `getStatusCode()` 回 **404**
  （spring-webmvc 6.2.16 `NoResourceFoundException.java:36,72-73`），但被 catch-all 接走後變 500。
  同樣受害的還有 `ResponseEntityExceptionHandler` 覆蓋的另外 19 個框架例外，例如
  `HttpRequestMethodNotSupportedException`(405)、`HttpMediaTypeNotSupportedException`(415)、
  `MissingServletRequestParameterException`(400)。**後果：4xx 偽裝成 5xx → 上線後告警為使用者打錯網址而狂響，
  客戶端也無從判斷該怎麼修。**
  **修法方向（併入 P4-03）：** ① 讓 handler `extends ResponseEntityExceptionHandler`（它一次涵蓋那 20 個例外）——
  但要注意現有的 `MethodArgumentNotValidException` / `HttpMessageNotReadableException` handler 與 base class 重疊，
  必須改成 override 對應的 `handleXxx` 方法，否則同一例外對到兩個 handler 會在啟動時報 ambiguous；
  ② 或在 catch-all 內先判斷 `if (ex instanceof ErrorResponse er)` 並改用 `er.getStatusCode()`。
  ⚠️ **不能寫 `@ExceptionHandler(ErrorResponse.class)`**——`ErrorResponse` 是普通 interface，不是 `Throwable`，編譯不過。
  🔴 **而且 catch-all 自己完全不 log 例外**（`handleUnexpected` 只組 body）→ **正式環境**的 500 沒有任何痕跡。
  ⚠️ **更正（2026-10-10）：dev `bootRun` 會有一行 WARN**——devtools（`developmentOnly`，不進 bootJar）預設
  `spring.mvc.log-resolved-exception=true`（devtools 3.5.11 `devtools-property-defaults.properties:11`）→ `ExceptionHandlerExceptionResolver : Resolved [...]`，
  **只有例外類別與訊息、沒有 stack／cause**。導師 2026-10-09 說「console 應該一行都沒有」是錯的（dev 有、prod 沒有）。
  要 stack 只能靠 JFR（`jcmd <pid> JFR.start settings=<開了 jdk.JavaExceptionThrow 的 .jfc>`）。修法併入 P4-03。
  **P3-05 Step 1 實例：** 未公開的 `/actuator/metrics`（帶 token）→ `NoResourceFoundException` → catch-all → **500**（導師預測 404，忘了本專案的 catch-all）
- ~~⚠️ **待辦：單元測試改用 `@ExtendWith(MockitoExtension.class)` ＋ `@Mock`**（§F7@10-16 → P3.5-07）~~ → **P3.5-07 已修（2026-10-26，commit `27adb0d`）**。
  原問題：手動 `mock(...)`／`openMocks` 沒有 strict stubs → stub 錯參數（`findByShortCode("b")`）因 `Optional.empty()` 預設值而假綠，學習者犯過兩次。
  **單元測試慣例（自 P3.5-07）：** `@ExtendWith(MockitoExtension.class)`＋`@Mock` 欄位；被測物在 `@BeforeEach` **手動 `new`**（不用 `@InjectMocks`）；
  `setUp` 不放 `when(...)`；`lenient()` 只用在說得出理由的單行。切換時浮出的無效 stub：0 個。Mockito 行為細節見上方「Mockito 地雷（P3.5-07）」
- **Filter 層與 controller 層是兩套獨立的錯誤處理系統**：`@RestControllerAdvice` 接不到 filter 內產生的回應。
  未認證的回應由 `AuthenticationEntryPoint` 決定，Spring 的預設是 `Http403ForbiddenEntryPoint`（→ 403）；
  純 JWT 專案沒有 `httpBasic()`/`formLogin()` 去覆蓋它，所以 P2.5-01 前「沒帶 token」回的是 403 而非 401。
  已於 P2.5-01 覆寫為 401 + `WWW-Authenticate: Bearer`；錯誤 JSON 格式的統一延到 **P4-03** 一起做（避免做兩次）
  → **P4-03 Step 3 已統一（2026-11-02，`33ef471`）**：entry point／`AccessDeniedHandler`／`RateLimitFilter` 都經 `ProblemDetailResponseWriter`（決策 ⑨⑩）

## 拆檔前留在這裡的決策與查證紀錄（新的決策寫 `decisions.md`）

- ~~**決策（2026-08-24，學習者拍板）：`LoginResponse.refreshToken` 的假空字串先不動。**~~ **已由 B-01 解決（2026-11-26）**：登入回應的 `refreshToken` 是真的 token（類別已改名 `TokenResponse`）。
  導師建議拿掉（API 契約誠實；新增欄位對 JSON API 向後相容，B-01 再加回來成本很低），學習者選擇保留。
  → review §F4 驗收標準「`LoginResponse` 不再回假欄位」**未達成**，這是已知且刻意的，別當成漏做
- **§F8 決策（2026-10-01，P3-01 課中，學習者拍板）：** cache key 改 `url:v2:{code}`（舊 `url:{code}` 純字串交給 12h TTL 清掉，
  代價是部署後一次 cold cache）；value 改 JSON `{"id","originalUrl"}`，型別是 `RedisCacheService` 內的
  **private 巢狀 `record CachedUrl`**（不直接序列化 domain `Url`——domain 改名會悄悄變成 cache breaking change）；
  JSON 雙向轉換都封裝在 `RedisCacheService`，對外只出現 `Url`；`ObjectMapper` 用注入的（Spring 版已關
  `FAIL_ON_UNKNOWN_PROPERTIES`，自己 `new` 的預設是開）；value 解析失敗 → `Optional.empty()` 當 miss 退回 DB＋WARN（外部資料錯 → 降級）；
  `set` 序列化失敗 → 包成 `IllegalStateException` 往上丟（只有程式寫錯才會發生且必定重現 → fail fast 讓測試／CI 抓）。
  版本號只留給 breaking change。~~P4-04 加 `isActive` 不需升 v3~~ → **P4-04 沒有把 `isActive` 放進 cache**：停用時 `evict`，DB 路徑先檢查停用才 `set`
  → cache 裡只會有啟用中的連結；value 仍是 `{"id","originalUrl"}`、key 仍是 v2（CLAUDE.md 已更新）
- **P3-01 設計決策（2026-10-01）：** 由 `RedirectController` 在查到 URL 後呼叫 `ClickService.record(urlId, ip, ua)`
  （查詢不帶副作用——放進 `findByShortCode` 會讓 P3-03 stats 查詢也算點擊）；`ClickService` 在 `application/service`，
  `@EnableAsync` ＋ `ThreadPoolTaskExecutorCustomizer` 在 `infrastructure/config/AsyncConfig`（不放 main class，避免 slice test 帶入）。
  **點擊紀錄是 best-effort**：有上限 queue ＋ 丟棄並計數（P3-05 前用 `AtomicLong` ＋ 取樣 WARN）。
  查證（Boot 3.5.11 / Spring 6.2.16）：預設 pool = core 8、max/queue 皆 `Integer.MAX_VALUE`（`TaskExecutionProperties:116-140`）
  → 實質「8 執行緒＋無上限 queue」；預設 `AbortPolicy`（`ExecutorConfigurationSupport:86`），void `@Async` 的 submit
  在**呼叫端執行緒**（`AsyncExecutionAspectSupport:297`）→ 被拒時 redirect 回 500；`shutdown.await-termination` 預設 `false`
  → 重啟會丟 queue 內點擊。`@RequestHeader("User-Agent")` 預設必填，缺 header 會經 catch-all 變 500 → 要 `required = false`。
  `click_events.id` 是 BIGSERIAL → `ClickEventEntity` 需要 `@GeneratedValue(IDENTITY)`（`UrlEntity` 沒有，別照抄）。
  測非同步用 Awaitility（`spring-boot-starter-test` 3.5.11 已帶 4.2.2）。未做：`UrlService` 直接依賴 `RedisCacheService`（反向依賴，cache port 待議）
- **P3.5-02 決策（2026-10-18 實作完成，commit `0de73d7`）：** `application.yaml` 為 `secret: ${JWT_SECRET}`（無 fallback；學習者沒加 why 註解）；
  dev 的值放 `.env`（`openssl rand -base64 32` 的輸出值）；`.env.example` 的 `JWT_SECRET=` **留空**（看起來像真值的佔位字串＝另一把公開金鑰；
  佔位值 ≥ 32 bytes 會靜默啟動）；**不**在 `application-dev.yaml` 放 dev secret（又是可用的 commit 金鑰＋誤開 dev profile 即 fail silent）；
  測試值由 `IntegrationTestBase` 的 `@TestPropertySource(properties = "jwt.secret=test-only-secret-not-for-production-0123456789")` 提供；
  `getBytes(StandardCharsets.UTF_8)`。原則（可達性）：危險與否看**正式環境的程式路徑走不走得到它**——測試值在 `src/test`，不進 `bootJar`。
  ~~**P4-02 必須接住：** compose 傳 `JWT_SECRET` 進 container 時別讓「沒設」變成「空字串」而換掉錯誤訊息~~ → **P4-02 已處理**：`${JWT_SECRET:?…}`（見架構決策「Compose」②）
- **P3.5-02 課中實測補充（2026-10-17～18）：**
  ① **留空 ≠ 沒設**（spring-core 6.2.16 `StandardEnvironment`）：`JWT_SECRET=` 已 export → `${JWT_SECRET}` 解析成 `""`、**Spring 不報錯**，改由 jjwt `WeakKeyException: ... 0 bits` 擋下；
  沒設才是 `Could not resolve placeholder`。環境變數 `JWT_SECRET` 也能**直接**滿足 `${jwt.secret}`（relaxed 對應）。
  ② jjwt 0.12.6 `Keys.hmacShaKeyFor` **依長度選演算法**：≥ 32 bytes HS256、≥ 48 HS384、≥ 64 **HS512**（`signWith(key)` 跟著變，token 115 → 158 字元）；
  `openssl rand -base64 48`（64 字元）會默默換成 HS512。簽／驗一次 5–7 µs 與長度無關；純 HMAC < 1 µs。
  RFC 2104：金鑰長於 block size 先 hash（實測 `HMAC-SHA256(256-byte key) == HMAC-SHA256(SHA-256(key))`）→ 加長不加強度。
  ③ Java 21：`LANG=C` 仍是 UTF-8（JEP 400）；只有 `-Dfile.encoding=COMPAT`＋`LANG=C` 變 US-ASCII（`"密鑰-secret"` 13 → 9 bytes）。
  做這種實驗時字串要用 `\uXXXX` 跳脫——source-file 模式下原始碼本身也會被用 US-ASCII 讀壞
- **P3.5-02 備課實測（2026-10-16，scratch 副本，`env -u JWT_SECRET`，yaml 改成 `${JWT_SECRET}`）：**
  ① `@Value` 啟動失敗訊息是 `Could not resolve placeholder 'JWT_SECRET' in value "${JWT_SECRET}" <-- "${jwt.secret}"`（兩層都點名）→ 驗收第一條靠 `@Value` 即達成。
  ② 拿掉 fallback → 99 個測試紅 34 個＝**全部 12 個整合測試 class**；3 個 `@WebMvcTest` 與 unit test（`ReflectionTestUtils` 自塞 secret）照綠。
  ③ 測試 secret 放哪（三種實測）：**`IntegrationTestBase` 的 `@SpringBootTest(properties=…)` → 紅 9 個**＝剛好是自己再宣告 `@SpringBootTest` 的三個子類別
  （`ActuatorIntegrationTest`、`RequestIdHeaderIntegrationTest`、`StructuredLoggingIntegrationTest`：最近的那個 annotation 勝出、屬性**不合併**）；
  **base 加 `@TestPropertySource(properties=…)` → 全綠**（與子類別的 `@SpringBootTest(properties)` 疊加）；
  **新建 `src/test/resources/application.yaml` → 紅 38 個**——同名檔在 test classpath 前面，**整個遮蔽 main 的 `application.yaml`**
  （`Could not resolve placeholder 'cache.ttl-hours'`），連 `RedirectControllerTest`（WebMvcTest，讀 `app.short-code.pattern`）也紅。
  未實測：Gradle `test { environment … }`、`src/test/resources/config/application.yaml`——學習者選到時先實測再背書
- **P3.5-03 課中查證（2026-10-18～22）：**
  ① **`@ConfigurationProperties` 巢狀 record**（Boot 3.5.11）：`@EnableConfigurationProperties(X.class)` 的 X 沒有 `@ConfigurationProperties` →
  `ConfigurationPropertiesBeanRegistrar:86` 啟動失敗 `No ConfigurationProperties annotation found on '...'`；`@Validated` 只在**頂層型別**生效
  （`ConfigurationPropertiesBinder:155`）；巢狀參數加不帶值的 `@DefaultValue` → YAML 缺整段時仍建出物件（否則 `null` → 第一個請求 NPE）；
  YAML 純數字綁到 `Duration` 時單位是 ms（`DurationStyle`）。
  ② **HV 8.0.3 `@DurationMin` 不帶參數 ＝ 下限 0 且 `inclusive = true`** → 0 會通過；Bucket4j 要求正數 → 啟動成功、第一個請求才失敗（fail late）。
  寫 `@DurationMin(millis = 1)`。`@Positive` 不支援 `Duration`；`@Valid` 放在 primitive 上被忽略（scratch 實測）。
  ③ **非 bean 的 `OncePerRequestFilter` 多個 instance 共用「已處理」attribute 名**：沒有 bean name → 用 class name
  （spring-web 6.2.16 `OncePerRequestFilter:168-171`、`GenericFilterBean:295-296`）→ 同一 class `new` 多次、matcher 重疊時，後面的 instance **靜默跳過**。
  （與上方 P2.5-03 ② 的 bean-name 推論互補。）
  ④ **`BCryptPasswordEncoder.matches`（spring-security-crypto 6.5.8 `:121-133`）對 `null`／空字串、或不像 BCrypt 的 hash 只 WARN 並 `return false`，不跑 BCrypt**
  → dummy hash 寫死成假字串或是 `null`（例如 `@InjectMocks` 的坑）＝ 0 ms，時序防護無聲失效。dummy 必須由同一個 encoder 產生（cost 寫在 hash 裡）。
  Spring 的做法：`DaoAuthenticationProvider`（spring-security-core 6.5.8）`USER_NOT_FOUND_PASSWORD` `:52`、lazy＋`volatile` `:63`／`:158`、
  `mitigateAgainstTimingAttack` `:164-167`、換 encoder 時重置 `:181`。
- **P3.5-04 課中查證（2026-10-22～24；主要版本與行號在架構決策區「註冊唯一性與 email 大小寫」）：**
  spring-test 6.2.16 `TransactionalTestExecutionListener:161` → `AnnotationTransactionAttributeSource:68,90` 也解析 `jakarta.transaction.Transactional`
  → IDE 選錯 import 的測試照樣 rollback（功能沒壞，專案慣例用 Spring 的）；`HibernateJpaDialect:293-294` 把約束名放進 `DataIntegrityViolationException` 訊息，測試可斷言
  ⑤ **整合測試共用一個 `RateLimitFilter`**：context 被快取 → 整個套件一個 filter、一個 map；MockMvc IP 固定 `127.0.0.1`；
  `SecurityRoutingIntegrationTest` 的 `@BeforeEach` 每次登入（9 次執行）→ 用正式 capacity 5 時紅 4 個（`Status expected:<200> but was:<429>`）。
  修法（學習者選 B）：`IntegrationTestBase` 的 `@TestPropertySource` 把三組 capacity 調成 50，原因只寫在那裡。**限流邏輯只由 `RateLimitFilterTest`（自己 `new` properties）守**；
  新增會大量打 login／register／`POST /api/urls` 的整合測試時，記得總量 < 50
  ⑥ ~~候選任務（未登記）~~ → **已登記為 P3.6-02（§F2@10-27）**：`RateLimitFilter:68` 的 `Retry-After` 用整數除法捨去 → 剩不到 1 秒時送 `Retry-After: 0`，client 立刻重試又 429。
  應無條件進位。`4d28691` 起的舊碼；與 P3.5-08 的 `EX 0` 同型（秒數捨去成 0）→ **P3.6-02 已修（`2762573`）**
- **決策（2026-09-30，學習者拍板）：pgAdmin 密碼 `<pgadmin-password>` 留在 git 歷史，不改寫。** 理由：只用於本機 pgAdmin、
  學習者確認沒有重複使用、repo private；改寫會讓 46 個 commit hash 全變、兩個遠端分支 force push。
  原則：密碼進過 commit 就當外流，**輪替才是讓它失效的方法**；改寫歷史只留給無法輪替的內容（個資）
- **health 語意（P3-05 課中定案，2026-10-09）：** DB、Redis **都不放進 liveness／readiness**（Boot 預設也只放 `livenessState`／`readinessState`，
  `AvailabilityProbesHealthEndpointGroups:66-67`；probe group 只在 Kubernetes 或 `management.endpoint.health.probes.enabled=true` 時出現，
  `AvailabilityProbesAutoConfiguration:73-97`）。理由：重啟修不好外部問題；共用依賴會讓所有 pod 同時 not ready，把「cache 命中仍可 302」的部分服務變成零服務。
  共用依賴交給 `/actuator/health` 的 indicator＋告警。docker compose healthcheck 只標 unhealthy、不重啟。學習者沒用過 probe（用過 Prometheus／Grafana）
- **actuator 暴露與保護（P3-05 課中定案，2026-10-10，學習者拍板選 A，B 為升級路徑）：**
  ① `management.server.port: 8081`（只在內網，P4-02 **絕不可出現在 compose `ports:`**）；`exposure.include: health,metrics`（`env`／`heapdump` 永不開）。
  ② `probes.enabled: true`＋`probes.add-additional-paths: true` → `/livez`、`/readyz` 掛回 8080。**compose healthcheck 打 8080 `/readyz`**：
  8081 是另一個 Tomcat、另一個執行緒池，8080 卡死（例：Redis pause 60 秒）時 8081 的 health 照樣 UP——health 會說謊。
  `show-details: always`（學習者選；8081 只給維運看。8080 的 `/readyz` 不會洩漏：自動建立的 probe group 寫死不顯示 components／details，
  `AvailabilityProbesHealthEndpointGroup:52-58`）。學習者曾把 discovery `/actuator` 多出的 `metrics` 連結誤認為 `show-details` 的效果——那是 `exposure.include`。
  ③ 放行一律用 `EndpointRequest`（8081：`toAnyEndpoint()`；8080：`toAdditionalPaths(WebServerNamespace.SERVER, "health")`），**不寫死 `/actuator/**`**。
  查證（Boot 3.5.11）：獨立 port 仍走主 context 的 `springSecurityFilterChain`（`ServletManagementChildContextConfiguration:111-116`）；
  `EndpointRequest` 會辨識 port（`:181-182`）。預設 web exposure 只有 `health`（`EndpointExposure:35`）；`show-details` 預設 `never`（`HealthEndpointProperties:41`）；
  discovery `/actuator` 預設開（`WebEndpointProperties:119`）。actuator handler mapping `order -100`（`AbstractWebMvcEndpointHandlerMapping:139`）先於 controller。
  ④ **加依賴前的現況陷阱：** `GET /actuator` 一段路徑 → 符合 redirect 的 `permitAll`（巧合放行，學習者自己看出來）→ discovery JSON；`/actuator/health` → 401。
  `/livez`、`/readyz` 同樣會被 redirect 規則巧合放行，且**不在 `RESERVED`** → 使用者的 alias（或未來序列產生的 code）會被 actuator mapping 遮蔽
  （Step 3 已加進 `RESERVED`）。**Step 3 後實測（2026-10-10）：** 8081 `GET /foo` 不帶 token → **500**（導師心中預測 401，錯）。
  原因同一課：redirect 規則是字串 pattern、**不分 port**，在 8081 也放行任何一段路徑的 GET → management context 沒有 handler →
  `NoResourceFoundException` → 主 context 的 `GlobalExceptionHandler` catch-all 也管到 8081 → 500（P4-03 後 → 404 about:blank）。無資料外洩（8081 沒東西可給），接受並記錄；
  兩段路徑（`/foo/bar`）→ 401。8080 `/actuator/health` 不帶 token → 401（`toAnyEndpoint()` 不認 8080，預測正確）
  **Step 5 測試（`ActuatorIntegrationTest`，2026-10-13）：** 必須 `RANDOM_PORT`——MOCK 環境根本不建 management 子 context
  （`ChildManagementContextInitializer:84-86`：父 context 不是 `WebServerApplicationContext` 就 return），MockMvc 也只打主 context。
  類別層級覆寫 `app.short-code.pattern=[0-9]+` 關掉巧合放行（學習者選 B；實驗：刪 `toAdditionalPaths` 規則＋拿掉覆寫 → 又綠）。
  白名單用 discovery `_links` 的 `containsOnlyKeys`（當時為了繞開 P4-03 的 500；P4-03 後理由改為「打一個沒暴露的 endpoint 只證明那一個，證明不了沒有多出來的」）。同 port 時 `local.management.port` 是 `local.server.port` 的別名
  （`ManagementContextAutoConfiguration:86-121`）→ 註解掉 `management.server.port` 時只有「主 port `/actuator/health` → 401」那條會紅
  （P4-03 Step 4 起「帶 token → 404」那條也會紅：401 那條得到 200、404 那條得到 200，2026-11-02 scratchpad 實測；見架構決策「錯誤格式」Step 4）
  ⑤ **升級成 B（同 port 不變，疊加）：** `@Order(1)` 第二條 `SecurityFilterChain`＋`securityMatcher(EndpointRequest.toAnyEndpoint())`＋`httpBasic`＋`hasRole("ACTUATOR")`
  （帳密來自環境變數），Prometheus `basic_auth`。觸發條件：8081 必須跨越不可信網路，或內網有其他團隊／服務共用。學習者首答「白名單」（方向對）／「Prometheus 用長效 JWT」（已糾正：無法撤銷＋註冊公開→`authenticated()` 擋不住陌生人）
- **metrics（P3-05 課中定案，2026-10-10）：** 學習者要求降到 Intermediate（PromQL 已忘）。`rejectedCount` 保留 `AtomicLong`＋取樣邏輯，
  以 **`FunctionCounter.builder("async.tasks.rejected", rejectedCount, AtomicLong::get)`** 公開（學習者選 B：`incrementAndGet` 單一原子步驟＋單一真實來源；
  A「`increment()` 後 `count()`」是兩步、會漏印取樣 log）。⚠️ `FunctionCounter` 對物件只持 **WeakReference**，被回收後**靜默停在最後的值**
  （Micrometer 1.15.9 `CumulativeFunctionCounter:27,35,40-41`；builder 沒有 strongReference 選項）——欄位在 singleton bean 上所以安全。
  Boot 自動綁 `executor.queued`／`queue.remaining`／`active`（`TaskExecutorMetricsAutoConfiguration:62-63`、`ExecutorServiceMetrics:381-419`），**沒有 rejection**。
  tag 基數：每個 tag 組合＝一條時間序列且常駐 registry；`http.server.requests` 的 `uri` 用 pattern、Boot 另有 `max-uri-tags: 100` 防護（`MetricsProperties:141`）。
  分工：單一請求 → log（P3-04）；系統整體 → metrics（低基數 tag）；每個實體的業務數字 → DB（`click_events`，P3-02）。學習者答對基數與 `click_events`。
  **Step 4 實作（2026-10-10）：** 註冊用 `@Bean MeterBinder`（Boot 自動綁，`MeterRegistryPostProcessor:54`；`AsyncConfig` 不需認識 `MeterRegistry`、不動 constructor）。
  測試放 `AsyncExecutorConfigIntegrationTest`（不是 `SimpleMeterRegistry` 單元測試）：直接呼叫真 executor 的 handler，斷言真 registry 的計數 `before + 1`——
  一條測試抓三種接線錯（customizer 沒套 → `RejectedExecutionException`；binder 沒綁 → `MeterNotFoundException`；沒遞增 → 數字錯）。
  `@SpringBootTest` 關掉匯出但保留 `SimpleMeterRegistry`（spring-boot-test-autoconfigure `ObservabilityContextCustomizerFactory:64-65`）。
  學習者答「`before` 不一定是 0」，補充：context 快取 → 所有整合測試共用同一個 `AtomicLong`，寫死 `1` 會變成依執行順序的 flaky test
- **API 文件（P3-06 課中定案，2026-10-13，學習者拍板選 C）：** springdoc 用 **2.8.x**（2.8.17 以 Boot 3.5.13 建置；3.x 是 Boot 4 線）。
  **預設關、`dev` profile 開、掛 8080**（同源，Try it out 可用）。理由（學習者原話）：忘了開 dev 只是本機看不到文件，不會在正式環境外洩——同 P3-04「預設安全」原則。
  未選 B1（8081 `use-management-port`＋CORS）：springdoc 在 management port 時把 `servers` 設成主程式 port（2.8.17 `AbstractOpenApiResource:1446-1458`）→ 跨來源；
  本專案無 CORS 設定，Security 只在有 `UrlBasedCorsConfigurationSource` bean 時自動套 CORS（6.5.8 `HttpSecurityConfiguration:136-140`）→ preflight 401。
  **升級觸發：** 出現學習者以外的 API 使用者（別人寫前端）或 P4-06 部署後要給面試官看 → 重評 B1／A。
  課中查證（springdoc 2.8.17 `GenericResponseService`）：① 一般 operation 沒有 `@ResponseStatus` → 文件寫 200（`ResponseEntity.status(...)` 在方法內容裡，反射看不到）；
  ② `@ExceptionHandler` 沒有 `@ResponseStatus` → `evaluateResponseStatus(..., isGeneric=true)` 回 `null`（`:669-679`）→ **一個錯誤都不列**（本專案 handler 全是此型）；
  加了 `@ResponseStatus` → `RuntimeException`／catch-all `Exception` 算 global（`:861-865`）→ **掛到每個 endpoint**；只有 checked＋`throws` 能縮小（`:847-853`）；
  ③ 方法上有明確 `@ApiResponse` 而沒有 `@ResponseStatus` → **成功回應不會自動補上**（`:464-486`，`:474` 才補回 `@ResponseStatus` 的碼）。①② 已於 Step 2 實測（`POST /api/urls` 的 responses keys 只有 `["200"]`）；③ Step 4 實測成立（`login` 只剩 `401`）→ `login` 加 `@ResponseStatus(HttpStatus.OK)`。
  🔴 **地雷（學習者實際踩到）：`@ApiResponse` 不寫 `content` → springdoc 拿方法回傳型別補上**（`:604-607`）→ 401 的範例變成 `LoginResponse`（文件說「密碼錯會拿到 token」）。
  錯誤回應一律寫 `content = @Content(schema = @Schema(implementation = ErrorResponse.class))`；`ErrorResponse` 與 controller 同 package 免 import，小心 IDE 補成 `org.springframework.web.ErrorResponse`。
  （P4-03 起 `ErrorResponse` 已刪除，改 `ProblemSchema`／`ValidationProblemSchema`＋`mediaType = APPLICATION_PROBLEM_JSON_VALUE`，見架構決策「錯誤格式」⑧；「一定要寫 `content`」的地雷不變）
  學習者首版另有：`register` 的「帳號已存在」寫成 400（實為 409 `DUPLICATE_EMAIL`）、400 描述只寫一種原因——手寫文件會說謊、編譯與測試都抓不到，正是「契約分工」的實例。
  redirect 的 302 用明確 `@ApiResponse`＋`@Header(name = "Location")`、**不加** `@ResponseStatus`（`ResponseEntity` 執行期會蓋過它＝第二來源）；`ResponseEntity<Void>` 經 `isVoid`（`:687-694`）不補 body。
  Try it out 打 redirect → `Failed to fetch`（`fetch` 自動跟隨 302 到外站 → CORS）；伺服器端照樣記點擊。已寫進 `@Operation` description，驗證用 `curl -i`。
  **Step 5 測試（只釘「壞了不會有人叫」的承諾，不寫 change-detector）：** `SecurityRoutingIntegrationTest` 預設 property 下匿名 `/v3/api-docs` → 401；
  `ApiDocsIntegrationTest`（`@TestPropertySource` 開開關，不用 `@ActiveProfiles("dev")` 免帶進 dev 的 log 設定）：開啟時 200、
  公開 endpoint `security` 恰為 `[]`（`isArray()`＋`isEmpty()`；欄位不存在時 spring-test 6.2.16 `evaluateJsonPath` 直接 `AssertionError`）、
  **規則測試**（`$.security[0].bearerAuth` exists＋`/api/urls` 的 `security` doesNotExist——學習者先做紅燈才發現只測例外時刪掉 `addSecurityItem` 全綠）、
  `login`／stats 的 `responses['200']` exists（201 不測：`@ResponseStatus(CREATED)` 是唯一來源，runtime 測試已守）。
  紅燈全做：A 拿掉 `if` → **500**（`NoResourceFoundException` → catch-all，見上方 🔴；P4-03 修好後會變 404，測試照樣紅）。
  `.paths` 不含 `/livez`／`/readyz`（`springdoc.show-actuator` 預設 `false`），redirect 路徑的 regex 被剝掉成 `/{shortCode}`。
  security 放行規則讀同一個開關：`@Value("${springdoc.api-docs.enabled:false}")`（預設 false＝刪掉 yaml 那行時 fail closed；springdoc 自己是 `matchIfMissing = true`），
  永遠放行的寫法會讓正式環境匿名 `/v3/api-docs` 經 catch-all 變 500（學習者以 token 實測預設 profile → 500）
  **Step 3 鎖頭：全域＋排除**（`OpenApiConfig` 全域 `addSecurityItem`，公開的 `register`／`login`／redirect 在**方法上**標空的 `@SecurityRequirements`——
  不標 class，免得 `AuthController` 日後的受保護 endpoint 被誤標公開）。學習者首答「逐個加入」——已糾正：`SecurityConfig` 逐條列的是公開例外，預設在 `anyRequest()`。
  不做 401／500 集中宣告：本專案 401 無 body（entry point 只設 status＋header），鎖頭即代表 401；錯誤格式待 P4-03。（P4-03 後 401 有 problem+json body，仍未集中宣告）
  🔴 **地雷（學習者實際踩到）：單數 `@SecurityRequirement`（無參數）編譯得過、靜默無效**——`name()` 預設 `""`（swagger-annotations 2.2.47 `:35`），
  springdoc 找到它後因 name 空白 `continue`（`SecurityService:206-207`），陣列長度 1 ≠ 0 → 不會走 `setSecurity(emptyList)`（`OpenAPIService:381-383`）→ 全域鎖頭照套。
  要用**複數** `@SecurityRequirements`（`value() default {}`）
  契約分工：程式碼＝現在的行為、測試（`jsonPath`）＝承諾、文件＝說明（code-first 生成部分不漂移但守不住契約；手寫 `@ApiResponse` 會漂移）。學習者首答「程式碼才是真實來源」——已補「改名時程式碼與文件一起錯」
- **決策（2026-10-01，學習者拍板）：CI 觸發條件選 B——`push` 只限 `main` ＋ `pull_request`（不過濾）。**
  學習者的實際流程是**單人、直接 commit 到 `dev`、不開 feature branch**，導師因此建議 A（`push` 不過濾），學習者仍選 B。
  後果：沒開 PR 時 push `dev` **完全沒有 CI**（PR #1 開出時已實證）。緩解做法：工作期間讓 `dev → main` 的 draft PR 開著，
  每次 push `dev` 經 `synchronize` 被測到。若學習者日後常在沒開 PR 時 push，再提一次改回 A 或 push 加 `dev`
- **規則：`dev → main` 一律用「Create a merge commit」（已由 ruleset 強制，只允許 Merge）。** squash 與 GitHub 的 rebase merge 都會產生新 SHA →
  `dev` 與 `main` 歷史分岔，下一次 PR 舊 commit 全部重列並衝突。學習者曾描述「PR + squash 合回 dev 或 main」的流程，已說明差別
- **CORS 的 `CorsConfigurationSource` bean 名字錯了不報錯（P5-01，2026-12-13 scratchpad 實測，Security 7.1.3）：** `http.cors(Customizer.withDefaults())` 只用**名字**找 bean（`corsConfigurationSource`，`CorsConfigurer.getCorsConfigurationSource`）；名字不對 → 退回 MVC 的 `HandlerMappingIntrospector`（沒有任何設定）→ 預檢回 **200 但沒有任何 `Access-Control-*`**，401 也沒有 `Allow-Origin`，瀏覽器全部擋下。只斷言狀態碼的測試會綠——CORS 測試一定要斷言 header。另外：context 裡只要有 `UrlBasedCorsConfigurationSource` 型別的 bean，Security 7.1 會自動 `http.cors()`（`HttpSecurityConfiguration.applyCorsIfAvailable`）。避開兩者：來源寫成 `SecurityConfig` 的 private 方法（不是 bean），用 `http.cors(cors -> cors.configurationSource(...))` 明確傳入（實測行為與 bean 版相同）。
- 🟡 **nginx 的錯誤頁設定壞掉時不會報錯**（B-31，2026-12-22 臨時容器實測）：① `/_err/` 的 HTML 不在 VM 上 → 瀏覽器拿到的狀態碼從 410 變成 404（先 `scp -r` `docker/nginx/static`，再重建 nginx）。② 少了 `location /_err/` → 落到 `location /` 轉給 app：狀態碼 404、內容是 401 的 JSON。③ `add_header 名稱 always;` 漏了值 → `always` 被當成值，錯誤回應裡沒有這個 header；名稱多打冒號 → 送出 `Cache-Control::`。①②③ 都由 `smoke.sh` 第 10 段抓到（③ 只查 `no-store`，不查 `Retry-After`、`X-Request-ID`、`nosniff`）。④ `location` 裡寫了任何一行 `proxy_set_header`，外層的 `X-Forwarded-For`／`-Proto` 就全部不沿用 → client 可以偽造 IP；**`smoke.sh` 抓不到**，只靠 `default.conf` 的註解。
- **限流規則只比對 `GET` 時，`HEAD` 繞得過（B-48 Step 3b 前實測，2026-12-27）：** Spring MVC 的 `@GetMapping` 也會處理 `HEAD`，controller 和查詢照跑，只是不回 body。scratch 副本把統計的規則寫成 `matcher(HttpMethod.GET, …)`、容量 2：第 3 次 `GET …/stats` 是 429，`HEAD` 連續 4 次都是 200；`GET /api/urls` 同樣。→ 規則用路徑比對、不寫 method（列表要排除 `POST`，建立連結另有規則）。**現有的 `redirect` 規則也只寫 `GET`：** 沒登入的 `HEAD /{code}` 是 401（B-18），登入後的 `HEAD` 不受 60 次限制（同一次實測只看到 4 次都沒被擋，沒有打滿 60）；每次最多查兩次資料庫，便宜，還沒決定要不要修。
- **`@ConcurrencyLimit` 有兩種設定錯誤不會報錯（B-48 Step 3c，2026-12-27 查 class 檔與 scratch 實測，Spring 7.0.11）：** ① 沒有 `@EnableResilientMethods` → annotation 沒有作用，第 3 個照樣進得去。② `policy` 預設是 `BLOCK`（排隊等），要寫 `REJECT` 才會立刻丟 `InvocationRejectedException`。它的 message 含 class 全名，不能放進回應的 `detail`。單元測試直接 `new` 物件時看不到它，要用整合測試。
- **整合測試多一個 `@MockitoBean` 或不同的 `@TestPropertySource`，就多一個 Spring context 和一個 10 條連線的連線池（B-48 Step 3c，2026-12-27）：** 所有 context 共用同一個 PostgreSQL 容器（上限 100），到第 10 個連線池時，後面不相干的測試紅在 `FATAL: sorry, too many clients already`（這次是 `RegistrationQuotaIntegrationTest`）；單獨跑任何一個測試都是綠的。scratch 實測 `IntegrationTestBase` 加 `spring.datasource.hikari.minimum-idle=1` 後 421 個全綠（上限仍是 10，只是不先開滿）。
- **`psql` 從標準輸入讀 SQL 時，SQL 出錯的 exit code 仍是 0（B-45 Step 2，2026-12-28 實測，`vm-health.sh` 五個查詢都中）：** `if ! x=$(echo "…" | psql)` 接不住，`x` 是空的；`[ "" -ge 12 ]` 只印錯誤、當成不成立 → 回報正常。改了欄位名稱卻忘了改腳本，警報就永遠安靜。一律加 `-v ON_ERROR_STOP=1`；驗證要弄壞 SQL，停掉資料庫測不出來。
- **`while … done < <(指令)` 裡的指令失敗，`set -euo pipefail` 看不到（B-45 Step 2）：** 先 `if ! x=$(指令)`，再 `done <<< "$x"`；`x` 是空的時候 `<<<` 仍會給一個空行，要跳過。
