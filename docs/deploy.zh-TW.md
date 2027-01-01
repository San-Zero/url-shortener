# 部署手冊

[English](deploy.md) | **繁體中文**

線上服務是怎麼建置、部署和維運的：API 和短網址在 **<https://url.sanzero.me>**，前端在 **<https://url-app.sanzero.me>**。每個決定的理由寫在學習筆記 [`docs/learning/P4-06-cloud-vm-deployment.md`](learning/P4-06-cloud-vm-deployment.md)（部署）、[`docs/learning/B-16-backups-and-monitoring.md`](learning/B-16-backups-and-monitoring.md)（備份、還原、監控）和 [`docs/learning/P5-06-deploy-frontend.md`](learning/P5-06-deploy-frontend.md)（前端）。

## 架構

**請求與部署。** 全部跑在 AWS `ap-southeast-2` 的一台 EC2 `t4g.small`（ARM、2 GB）上，有一個 Elastic IP。實線是請求，虛線是部署：

```mermaid
%%{init: {"flowchart": {"wrappingWidth": 480}}}%%
flowchart TB
    user(["Browser / curl"]) -->|HTTPS| cf["Cloudflare edge<br/>TLS for browsers · DDoS protection<br/>Always Use HTTPS (301)"]
    cf -->|"HTTPS :443 · Full (strict)"| sg

    subgraph vm["EC2"]
        sg{{"Security group<br/>443 ← Cloudflare prefix list<br/>22 ← admin IP only"}}
        nginx["nginx<br/>TLS with Cloudflare Origin CA<br/>realip · sets X-Forwarded-For/Proto · routes by Host"]
        sg --> nginx
        nginx -->|"url-app.sanzero.me<br/>HTTP :8080"| frontend["frontend<br/>nginx (non-root) + built app<br/>CSP · SPA fallback"]
        nginx -->|"url.sanzero.me<br/>HTTP :8080"| app["Spring Boot app"]
        app --> pg[("PostgreSQL 16")]
        app --> redis[("Redis 7")]
    end

    gha["GitHub Actions<br/>ubuntu-24.04-arm"] -.->|"push sha-&lt;short sha&gt;<br/>and latest"| ghcr[("GHCR<br/>url-shortener · url-shortener-frontend<br/>url-shortener-postgres")]
    ghcr -.->|"docker pull, by digest"| vm

    classDef edge fill:#fde68a,stroke:#b45309,color:#1f2937
    classDef service fill:#bfdbfe,stroke:#1d4ed8,color:#1f2937
    classDef data fill:#bbf7d0,stroke:#15803d,color:#1f2937
    classDef delivery fill:#e9d5ff,stroke:#7e22ce,color:#1f2937
    class cf,sg,nginx edge
    class frontend,app service
    class pg,redis data
    class gha,ghcr delivery
```

**備份與監控。** 同一台機器，從它的 timer 和外部檢查來看：

```mermaid
%%{init: {"flowchart": {"wrappingWidth": 480}}}%%
flowchart TB
    subgraph vm["EC2"]
        pg[("PostgreSQL 16<br/>+ pgBackRest")]
        timers["systemd timers<br/>backup 20:00 UTC · health every 30 min"]
        timers -->|"start the backup,<br/>check WAL and links"| pg
    end

    pg -->|"WAL at least hourly<br/>full backup daily"| repo[("R2 url-shortener-backup<br/>pgBackRest repo, encrypted")]
    repo -->|"rclone copy<br/>after each backup"| vault[("R2 url-shortener-vault<br/>copies · bucket lock 14 days")]

    timers -->|"look up both roots<br/>and recent links"| sb["Google Safe Browsing<br/>Lookup API"]
    timers -->|pings| hc["Healthchecks.io<br/>daily-backup · vm-health<br/>abuse-signals · flagged-links"]
    ur["UptimeRobot<br/>every 5 min"] -->|"HEAD /readyz<br/>HEAD url-app /"| cf["Cloudflare edge"]
    cf --> vm

    classDef edge fill:#fde68a,stroke:#b45309,color:#1f2937
    classDef service fill:#bfdbfe,stroke:#1d4ed8,color:#1f2937
    classDef data fill:#bbf7d0,stroke:#15803d,color:#1f2937
    classDef monitor fill:#fbcfe8,stroke:#be185d,color:#1f2937
    class cf edge
    class timers service
    class pg,repo,vault data
    class hc,sb,ur monitor
```

| 層 | 做什麼 | 設定在哪裡 |
|---|---|---|
| Cloudflare | DNS `url` 和 `url-app` → A `<elastic-ip>`，兩筆都開橘色雲（proxied）；SSL/TLS 模式 **Full (strict)**（整個網域共用）；Always Use HTTPS。Email Routing 把 `abuse@sanzero.me` 和 `security@sanzero.me` 轉寄到管理者的信箱（catch-all 關閉：其他地址都會退信）；寄給 Cloudflare 的濫用檢舉會轉給帳號設定的 abuse contact | Cloudflare 後台，網域 `sanzero.me`（Email → Email Routing）；帳號的 abuse contact |
| Security group | 443 只接受 prefix list `cloudflare-ipv4`（`<prefix-list-id>`，目前 15 筆、上限 20）；22 只接受管理者的 IP | AWS 主控台 → EC2 → Security Groups |
| nginx | 處理 TLS（一張 Origin CA 憑證，涵蓋 `url.sanzero.me` 和 `url-app.sanzero.me`，效期到 2041-12-16）；只有連線來自 Cloudflare 的 IP 範圍時才相信 `CF-Connecting-IP`；自己寫入 `X-Forwarded-For` 和 `X-Forwarded-Proto`，不轉傳 client 送來的。兩個網域的 `/.well-known/security.txt` 都由 nginx 自己回，`https://url.sanzero.me/` 轉到前端（`302`）。瀏覽器打開的短網址回 `404`、`410` 或 `429` 時，nginx 把 app 的 JSON 換成 `static/_err/` 裡的網頁。依 `Host` 分流：`url-app.sanzero.me` 交給前端，其他都交給 app——app 的 server block 必須排第一，因為對不上任何名字的請求會交給第一個區塊 | `docker/nginx/default.conf`、`docker/nginx/cloudflare-realip.conf`、`docker/nginx/tls.conf`、`docker/nginx/static/` |
| app | 只相信私有網段送來的 `X-Forwarded-*`（`server.forward-headers-strategy: native`）；不對外發布 port | `application.yaml`（打包在 image 裡） |
| frontend | build 好的 React app，由以 `nginx` 使用者執行的 nginx 提供：找不到的路徑回 `index.html`、`/assets/` 裡缺的檔案回 404、帶 hash 的檔案快取一年。送出 Content-Security-Policy、`nosniff` 和 HSTS——它們跟著程式碼一起部署、一起回滾。API 網址在 build 時就固定（`https://url.sanzero.me`）；不對外發布 port | `frontend/Dockerfile`、`frontend/nginx.conf`、`frontend/.env.production`（打包在 image 裡） |
| Compose | 正式環境 override：不 build、PostgreSQL／Redis 不發布 port、發布 443、log 輪替、WAL 封存。三個 GHCR image（tag＋digest）放在獨立的檔案裡，部署只改一兩行 | `docker-compose.yaml` ＋ `docker-compose.prod.yaml` ＋ `docker-compose.versions.yaml` |
| 備份 | PostgreSQL image 裡的 pgBackRest：WAL 至少每小時封存一次、每天一次完整備份、保留 7 份，加密後上傳到 R2 `url-shortener-backup`；每次備份完再複製到上鎖的 R2 `url-shortener-vault` | `docker/postgres/Dockerfile`、`docker-compose.prod.yaml`、`ops/backup/`、Cloudflare 後台 → R2 |
| 監控 | UptimeRobot 從外面檢查 `/readyz` 和前端；VM 向 Healthchecks.io 報到，回報失敗或沒報到就告警。同一次健康檢查也會數匿名連結，並向 Google Safe Browsing 查兩個根網址 | UptimeRobot、Healthchecks.io 後台，`ops/backup/`；Google Cloud（Safe Browsing API key）、Search Console |

## VM

`<elastic-ip>`、`<instance-id>`、`<prefix-list-id>` 是占位符，因為這個 repo 是公開的。真正的值在 AWS 主控台：EC2 → Elastic IPs、EC2 → Instances、VPC → Managed prefix lists。

- **機器：** `<instance-id>`（`url-shortener`），Ubuntu 24.04 LTS（arm64），20 GiB gp3，CPU credit 設 **Standard**（不會產生超額費用），IMDSv2 required，沒有 IAM role。
- **帳號：** AWS 新版帳號（AWS (new)）。區域（雪梨）依聯絡地址的國家自動指定，要改只能啟用 advanced features，而那是不能復原的。目前是 Free plan。
- **SSH：** `ssh -i ~/.ssh/url-shortener-aws ubuntu@<elastic-ip>`。如果突然連不上（逾時），多半是管理者家裡的 IP 變了，去更新 port 22 那條規則。
- **VM 上的檔案**（`~/url-shortener/`，用 `scp` 複製，不是 git checkout）：

```
~/url-shortener/
├── docker-compose.yaml
├── docker-compose.prod.yaml
├── docker-compose.versions.yaml   # 只在正式環境用的版本：app、frontend、postgres、rclone，tag@digest
├── .env                     # 只存在 VM 上，-rw-------；絕不從筆電複製
├── deploy-history.log       # 不再寫入（2026 年 12 月起）：由 docker-compose.versions.yaml 的 git 歷史取代
├── docker/
│   └── nginx/
│       ├── default.conf
│       ├── cloudflare-realip.conf
│       ├── tls.conf
│       ├── static/
│       │   ├── .well-known/security.txt
│       │   └── _err/            # 404.html、410.html、429.html：瀏覽器看到的錯誤頁
│       └── certs/           # 只存在 VM 上，drwx------：origin.pem、origin.key
└── ops/
    ├── backup/
    │   ├── daily-backup.sh                       # pgBackRest 完整備份，接著複製到 vault
    │   ├── vm-health.sh                          # 檢查 WAL 封存、磁碟；新連結、新帳號；Safe Browsing
    │   ├── url-shortener-backup.service / .timer
    │   └── url-shortener-health.service / .timer
    └── journald/
        └── url-shortener.conf                    # journal 留多少、留多久：app 和 nginx 的 log 在那裡
```

**這裡的每個檔案都來自 `main`，而 `main` 就是正式環境在跑的東西。** 部署是一個修改 `docker-compose.versions.yaml` 的 pull request（見[部署新版](#部署新版)），還原時也從 `main` 複製這些檔案（見[還原正式環境](#還原正式環境)）。絕不從 `dev` 或 feature branch 複製。

這個目錄以外還有：`/etc/systemd/system/` 裡那四個 unit 檔的副本，`/etc/systemd/journald.conf.d/` 裡那個 journald 設定檔的副本，`/etc/url-shortener/healthchecks.env`（root，`-rw-------`：Healthchecks.io 的 ping URL，`HC_DAILY_BACKUP_URL`、`HC_VM_HEALTH_URL`、`HC_ABUSE_SIGNALS_URL` 和 `HC_FLAGGED_LINKS_URL`），以及 `/etc/url-shortener/safe-browsing.env`（root，`-rw-------`：`SAFE_BROWSING_API_KEY`，只有 `url-shortener-health.service` 讀它）。

VM 上的 `.env`：

| 變數 | 意義 |
|---|---|
| `COMPOSE_FILE=docker-compose.yaml:docker-compose.prod.yaml:docker-compose.versions.yaml` | 直接下 `docker compose …` 就會讀三個檔案，systemd 的腳本也一樣。少了第三個，compose 會停下來：`service "postgres" has neither an image nor a build context specified`。**每個 `docker compose` 指令都在 `~/url-shortener` 跑：** 在子目錄（例如 `docker/nginx/certs`）跑時，compose 會往上找到 `docker-compose.yaml`，卻不會套用這個設定，於是只用 base 檔和它的 `:dev` image，`nginx -t` 也會在沒掛 TLS 檔案的情況下照樣通過 |
| `DB_NAME`、`DB_USER` | `urlshortener`。它們是資料目錄裡的資料庫和 role 的名稱，所以還原出來的資料庫要用同樣的 |
| `DB_PASSWORD` | 在 VM 上產生（`openssl rand -base64 24`） |
| `JWT_SECRET` | 在 VM 上產生（`openssl rand -base64 32`）；和其他環境都不一樣，所以 token 不能跨環境使用 |
| `R2_ENDPOINT` | `<帳號 ID>.r2.cloudflarestorage.com`，**不含** `https://`：pgBackRest 要的是主機名稱；rclone 需要的 `https://` 由 compose 補上 |
| `BACKUP_R2_ACCESS_KEY_ID`、`BACKUP_R2_SECRET_ACCESS_KEY` | R2 token，只能存取 `url-shortener-backup`（Object Read & Write），不設到期。pgBackRest 和讀取 repo 的 rclone 共用 |
| `BACKUP_CIPHER_PASS` | 加密所有備份的 passphrase。密碼管理器裡也有一份：沒有它，任何備份都讀不出來 |
| `VAULT_R2_ACCESS_KEY_ID`、`VAULT_R2_SECRET_ACCESS_KEY` | R2 token，只能存取 `url-shortener-vault`（Object Read & Write），不設到期 |
| `BACKUP_BUCKET`、`VAULT_BUCKET` | 正式環境不設：預設值是 `url-shortener-backup` 和 `url-shortener-vault`。只有還原演練會設，指向演練的臨時 bucket |

compose 執行任何指令之前都會先讀完整個檔案，所以 `.env` 少了一個 `${VAR:?}` 用到的變數，連 `docker compose ps` 都會停下來：**先**把新變數加進 `.env`，**再**複製用到它的 compose 檔。

註冊開關不在 `.env` 裡：`docker-compose.prod.yaml` 寫死了 `APP_REGISTRATION_ENABLED: "true"`（B-46 起打開），不管 VM 的 `.env` 寫什麼。app 自己的預設是關，所以那一行不見時，結果是註冊關閉，而不是打開。要關閉，見[關閉註冊](#關閉註冊)。

匿名建立也用同樣的方式寫死：`docker-compose.prod.yaml` 設定了 `APP_ANONYMOUS_LINKS_ENABLED: "true"`（P5-07 起打開），不管 VM 的 `.env` 寫什麼（app 自己的預設是關）。要緊急關掉，見[關閉匿名建立](#關閉匿名建立)；要重新打開，就開一個改那一行的 pull request。

前端的來源也用同樣的方式寫死：`docker-compose.prod.yaml` 設定了 `APP_CORS_ALLOWED_ORIGINS: "https://url-app.sanzero.me"`（app 自己的預設是不允許任何跨來源請求）。只有前端換網址時才改它，而且只寫確切來源：萬用字元或結尾的 `/` 會讓 app 啟動失敗，`localhost` 永遠不能出現在這裡。

## 部署新版

部署是一個 pull request，只改 `docker-compose.versions.yaml` 的 `app:` 或 `frontend:` 那一行，或兩行都改。合併之後，`main` 就寫著正式環境在跑什麼，還原時只靠 `main` 就能重建正式環境。2026 年 12 月以前，版本只存在 VM 的 `.env` 裡：2026-11-30 的演練因此拿了最新的 image，比正式環境新了兩週。

1. 把改動 merge 進 `main`。CI 會跑 `test` 和 `smoke`（對一套全新的 Compose stack 跑 `scripts/smoke.sh`），兩個都通過，`image` 才會在 ARM 機器上 build，推送 `ghcr.io/san-zero/url-shortener:sha-<merge commit 的前 7 碼>` 和 `latest`。同時，`frontend-image` 等 `frontend` 和 `smoke` 通過後，用同樣的 tag 推送 `ghcr.io/san-zero/url-shortener-frontend`。不管改了什麼，每次合併兩個都會跑。
2. 確認 `image` 和 `frontend-image` 兩個 job 都是綠的。打開那次執行的 **Summary**，會有兩段 *Deploy values*（一個 job 一段），印出 `docker-compose.versions.yaml` 要用的 `image:` 那幾行，從這裡複製。合併改到 `frontend/` 才部署 frontend 那行，改到後端才部署 app 那行。不要事後再用 tag 去查 digest：GHCR 的 tag 可以被重新推送（重跑 job、帳號被盜），digest 不行。絕不用 `latest`。
3. 部署用的 pull request。`dev` 上只能有這一個 commit，否則 `main` 會多出 image 裡沒有的程式碼：

```bash
# 筆電
git fetch
git switch dev && git pull
git log --oneline origin/main..dev      # 不能有任何輸出：dev 上的東西都已經在 main 裡
# 在 docker-compose.versions.yaml 裡，把 app: 和／或 frontend: 那行 image 換成 Summary 印的那一行
git add docker-compose.versions.yaml
git commit -m "chore(deploy): app sha-NEWSHA"      # 或：frontend sha-NEWSHA、app and frontend sha-NEWSHA
git push
```

開一個從 `dev` 到 `main` 的 pull request，`test` 和 `smoke` 通過後合併。合併會再 build 一個 image，用不到，不用理它。

4. 從 `main` 複製檔案，再啟動新的 image：

```bash
# 筆電
git switch main && git pull
scp -i ~/.ssh/url-shortener-aws docker-compose.versions.yaml ubuntu@<elastic-ip>:~/url-shortener/
```

```bash
# VM
cd ~/url-shortener
docker compose config --images | grep ghcr       # docker-compose.versions.yaml 裡 app、frontend 和 postgres 那三行
docker compose pull app frontend
docker compose up -d --wait                       # 重建有變的：app 約 20–30 秒中斷，frontend 一兩秒
docker compose up -d --force-recreate nginx       # 每次都跑，而且一定在上一行之後：約一秒連不上
docker compose ps --format '{{.Service}}  {{.Image}}  {{.Status}}' | grep -E '^(app|frontend) '   # 第 2 步那幾行 image；app 要 (healthy)
```

**每次部署都最後重建 nginx，就算它的檔案沒有改。** nginx 只在啟動時查 `app` 和 `frontend` 的位址，而這兩個容器在同一次 `up` 重建時，位址可能對調：2026-12-23 那次 app 從 `172.18.0.4` 變成 `.6`，frontend 從 `.6` 變成 `.4`。兩個都聽 8080，所以沒有重建的 nginx 會把短網址和 API 的請求送到前端，而前端對不認識的路徑（包括 `/readyz`）一律回 `200` 和自己的頁面：短網址全部壞掉，UptimeRobot 卻還是綠的。讓 nginx 自己重新查位址是 B-40。

最後一行看的是正在跑的 image，不是檔案裡寫的那個。新版本對第 5 步各項檢查的回應和舊版一樣時，第 5 步分不出兩者：2026 年 12 月有一次在部署 PR 合併之前就從 `main` 複製了檔案，app 用舊 image 重建，第 5 步的檢查照樣全部通過。

如果這次合併也改了 `docker/nginx/`、`ops/` 底下的檔案或其他 compose 檔，也要一起複製：見〈改了 nginx、compose 或 ops 檔〉，那一節的 `nginx -t` 要在上面兩行 `up` 之前跑。要和這個檔案在同一次一起複製：`default.conf` 要是轉發到 VM 的 compose 還沒在跑的服務，nginx 啟動時就會停下來，兩個網站一起掛。

5. 從外面驗收。要真的打一次 redirect，不能只看 health（Redis 主機設錯時，app 照樣顯示 healthy）：

```bash
curl -sS https://url.sanzero.me/readyz                                    # {"status":"UP"}；拿到 HTML 網頁代表 nginx 沒有最後重建（第 4 步）
curl -s -o /dev/null -w '%{http_code}\n' https://url.sanzero.me/hello     # 302
curl -s -o /dev/null -w '%{http_code}\n' -X POST https://url.sanzero.me/api/auth/register \
  -H 'Content-Type: application/json' -d '{}'                                                         # 400
curl -s -o /dev/null -w '%{http_code}\n' -X POST https://url.sanzero.me/api/urls \
  -H 'Content-Type: application/json' -d '{}'                                                         # 400
curl -s -o /dev/null -w '%{http_code}\n' https://url-app.sanzero.me/login                               # 200
curl -s -D - -o /dev/null https://url-app.sanzero.me/login | grep -ci -E 'content-security-policy|strict-transport|nosniff'   # 3
```

```bash
# VM，~/url-shortener
docker compose exec app printenv APP_REGISTRATION_ENABLED     # true
```

要用 GET，不要用 `curl -I`：安全規則對短碼只放行 GET，HEAD 請求會拿到 `401`（B-18）。最後兩行經過 Cloudflare 檢查前端：頁面本身，和它的三個安全 header——少了一個 header 畫面上看不出來，只有檢查抓得到。部署前端之後，還要用 Chrome 打開 <https://url-app.sanzero.me>，DevTools → Console 篩選 `Refused`，登入、打開到期時間選單、建立一條連結：CSP 擋到東西只會出現在那裡。

註冊那條送的 body 是空的，所以不會建立帳號。它回 `400` 只代表端點有回應：驗證排在註冊開關之前，註冊關著時也是同樣的回應。開關要看 `printenv` 那一行，它讀的是正在跑的容器。印出 `false` 代表註冊是關的：除非是刻意關掉的（[關閉註冊](#關閉註冊)，那時 `main` 也寫著關），否則就要查出原因。

`POST /api/urls` 那條就看得出開關。正式站的匿名建立是開的（P5-07），這條檢查不建立連結就能確認。沒帶 `Authorization` header、body 是空的請求會通過安全規則、停在驗證，所以回 `400`（`/problems/validation-error`）代表匿名建立開著、沒有寫入任何資料。回 `401` 代表它是關的：除非是刻意關掉的（[關閉匿名建立](#關閉匿名建立)，那時 `main` 也寫著關），否則就是 VM 上的檔案和 `main` 寫的不一樣了——查出原因。這裡絕不要送有效的 body：回 `201` 會讓每次部署都留下一條連結。每跑一次會用掉你這個位址的 1 個匿名額度（5 個，每小時補 1 個）。

這幾條只檢查 CI 看不到的部分：Cloudflare、origin 憑證、正式環境的 override 和 VM。完整的主要流程已經在 CI 對這個 commit 跑過（`image` 會等 `smoke`），而且不能在這裡跑：`scripts/smoke.sh` 每跑一次，都會在正式資料庫留下一個帳號和兩條連結。

6. 有任何一項檢查失敗，就[退回上一版](#退回上一版)。

每次部署都會短暫中斷：只有一個 app，而且是原地重建。`docker-compose.versions.yaml` 的 git 歷史就是部署紀錄。

## 退回上一版

先救正式環境，再讓 `main` 跟上：

1. 在筆電上跑 `git log -p -- docker-compose.versions.yaml`，每次部署都在裡面；拿要退掉的那一版之前那次改動的 `app:` 或 `frontend:` 那一行。前端呼叫的是和它一起 build 的那版 app 的 API：前端在跑的時候，app 絕不要退到 `sha-2cef2e2` 之前（它是第一個上線、帶 refresh token cookie 和 `url-app` CORS 的版本）——否則 `url-app` 上無法登入。不確定時，兩行一起退到曾經一起部署過的那一組。
2. 在 VM 上把那一行寫進 `docker-compose.versions.yaml`，跑第 4 步的 `pull` 和兩行 `up`（nginx 最後），再跑第 5 步的檢查。因為是照 digest 拉，拿到的一定是之前跑過的那個 image，就算它的 tag 被重新推送過也一樣。舊的 image 還在 GHCR 上（通常 VM 上也還留著：`docker image ls --digests ghcr.io/san-zero/url-shortener`）；如果它已經從 GHCR 刪掉，pull 會失敗，而不是拉到別的東西。退版**無法還原已經跑過的 Flyway migration**：migration 只能往後加，所以帶有 schema 變更的版本出問題時，要用新的修正版往前修，不能靠退版。只要還有帳號被停權，app 絕不要退到加入 `users.suspended_at`（V7）之前的版本：舊版不認得這個欄位，被停權的帳號會恢復可用。註冊開著時，app 也不要退到 `sha-5be7420` 之前：舊版認得註冊開關，卻沒有帳號的各種上限和 15 字密碼規則，不會報錯。非退不可時，先[關閉註冊](#關閉註冊)。
3. 當天就讓 `main` 跟上：在 `dev` commit 同一行（`chore(deploy): roll back app to sha-OLDSHA`），照部署第 3 步合併。在那之前，`main` 記錄的版本是錯的，這時候還原，會把剛退掉的那一版又裝回來。

## 改了 nginx、compose 或 ops 檔

這些檔案不在 image 裡。和 VM 上所有檔案一樣，它們來自 `main`：先合併，再從切到 `main` 的 checkout 複製（`git switch main && git pull`）：

```bash
# 筆電，repo 根目錄，在 main 上
scp -i ~/.ssh/url-shortener-aws docker-compose.yaml docker-compose.prod.yaml docker-compose.versions.yaml ubuntu@<elastic-ip>:~/url-shortener/
scp -i ~/.ssh/url-shortener-aws docker/nginx/*.conf ubuntu@<elastic-ip>:~/url-shortener/docker/nginx/
scp -r -i ~/.ssh/url-shortener-aws docker/nginx/static ubuntu@<elastic-ip>:~/url-shortener/docker/nginx/
scp -i ~/.ssh/url-shortener-aws ops/backup/* ubuntu@<elastic-ip>:~/url-shortener/ops/backup/
scp -i ~/.ssh/url-shortener-aws ops/journald/url-shortener.conf ubuntu@<elastic-ip>:~/url-shortener/ops/journald/
```

`static` 要整個目錄複製，不要寫 `static/*`：shell 的 `*` 會跳過點開頭的名字，例如 `.well-known/`。compose 會把這個目錄掛進 nginx；VM 上沒有這個目錄的話，下一次 `up` 時 Docker 會自己建一個空的、屬於 root 的目錄。結果 nginx 照常啟動，`security.txt` 回 `404`，瀏覽器打開過期的連結也會拿到 `404` 而不是 `410`（錯誤頁的檔案不在），下一次 `scp` 會停在 `Permission denied`：在 VM 上跑 `sudo rm -r ~/url-shortener/docker/nginx/static`，再複製一次。

```bash
# VM
cd ~/url-shortener
docker compose run --rm --no-deps nginx nginx -t   # 開一個臨時容器檢查新檔案，不動到正在跑的那個
docker compose up -d --force-recreate nginx
```

用 `run` 檢查，不要用 `exec`：正在跑的容器可能還看到舊檔案。nginx 啟動時就會解析 `proxy_pass` 裡的每個名字，所以它轉發的服務必須已經在跑：改動新增了一個這樣的服務時（像 P5-06 新增的 `frontend`），先部署它的 image 並啟動它（`docker compose up -d --wait <服務>`），再跑 `nginx -t`。否則檢查和重建的 nginx 都會停在 `host not found in upstream`，而重建的那個會讓每個網站都掛掉。用重建（`--force-recreate`），不要用 `restart` 或 `nginx -s reload`：檔案被編輯器或複製工具換掉之後，單一檔案的掛載會一直指向舊檔案。

unit 檔改了之後，要複製過去並重新載入才會生效：

```bash
# VM
cd ~/url-shortener/ops/backup
systemd-analyze verify ./url-shortener-*.service ./url-shortener-*.timer
sudo cp url-shortener-*.service url-shortener-*.timer /etc/systemd/system/
sudo systemctl daemon-reload
```

腳本或 unit 檔要讀新的變數或新的環境檔時，要先準備好，兩個都還沒複製之前就要準備：把變數加進 `/etc/url-shortener/` 底下對應的檔案，或在那裡建新檔（`sudo install -m 600 /dev/null …`，再 `sudo nano …`）。timer 在下一個 `:00` 或 `:30` 會執行磁碟上現有的檔案；少了變數，腳本會在 ping 之前就停下，寬限期一過，它負責的 check 就會變紅。腳本和 unit 檔一次複製完，接著手動跑一次 service（`sudo systemctl start url-shortener-health.service`）：馬上驗證這次的改動；萬一 timer 剛好在兩次複製之間執行而失敗，這次的 ping 也能補上。

`ops/journald/url-shortener.conf` 改了之後，要安裝並重啟 journald 才會生效。容器不會停，也會繼續寫 log：

```bash
# VM
sudo install -D -m 644 ~/url-shortener/ops/journald/url-shortener.conf /etc/systemd/journald.conf.d/url-shortener.conf
sudo systemctl restart systemd-journald
systemd-analyze cat-config systemd/journald.conf | grep -E '^[A-Z]'     # 檔案裡的每個 key；前面會先出現 Ubuntu 自己的 ForwardToSyslog=yes，以最後一個為準
journalctl -u systemd-journald -n 20 --no-pager -o cat | grep 'max 2.0G'   # 一行以上
```

從對話或網頁複製的長指令，有時貼上時會被斷成兩行。後半段會變成另一條指令執行，後面印出的 `exit=` 也是那半段的結果。每個參數各放一行，行尾加 `\`。

## 備份

只備份 PostgreSQL。Redis 是快取，可以從 PostgreSQL 重建；`.env` 和原站憑證是可以重新產生的密鑰，多一份副本就多一個外洩的地方。

| | |
|---|---|
| 工具 | pgBackRest，裝在 PostgreSQL 的 image 裡（`docker/postgres/Dockerfile`）。只能裝在那裡：`archive_command` 是 PostgreSQL 在自己的容器裡執行的 |
| WAL | 每個檔案寫滿就封存；只要有任何寫入，至少每小時封存一次（`archive_timeout=3600`）：**RPO 1 小時** |
| 完整備份 | 每天 20:00 UTC（台北 04:00），由 `url-shortener-backup.timer` 執行；保留 7 份（`repo1-retention-full`），所以能還原到最近大約 7 天內的任何時間點。`Persistent=true`：錯過的備份開機後會補做 |
| 加密 | 上傳前在 client 端用 `aes-256-cbc` 加密。passphrase 是 `BACKUP_CIPHER_PASS`，密碼管理器裡也有一份。已經建好的 repo 不能再開啟或關閉加密 |
| Repository | R2 `url-shortener-backup`，路徑 `/repo`。不設 bucket lock，也不設 lifecycle 規則：那裡只有 pgBackRest 的 `expire` 會刪東西，而且它刪的時候會同步更新 `backup.info` |
| Vault | 每次備份完，`vault-copy`（rclone，compose profile `backup`）把整個 repository 複製到 `url-shortener-vault/<UTC 時間戳>/`。它只會寫入新的 key，所以 bucket lock（整個 bucket、14 天）永遠不會擋到它；lifecycle 規則在 15 天後刪掉副本 |
| 保險 | `archive-push-queue-max=4GiB`：封存一直失敗時，超過 4 GiB 的 WAL 會被丟掉，磁碟不會滿，PostgreSQL 繼續運作。代價是從那一刻起時間點還原會斷掉，要等下一次完整備份才恢復 |
| 大小 | 29.8 MB 的資料庫 → 3.9 MB 的備份；完整備份約 15 秒，複製到 vault 約 10 秒（`repo1-bundle=y`；沒有打包時同一份備份約 1000 個物件、花 8 分鐘） |

**為什麼要有 vault：** VM 上的 token 能刪掉 repository 裡的所有東西（Code Spaces，2014 年）。直接鎖住 repository 行不通：pgBackRest 會改寫 `backup.manifest.copy`、`backup.info` 和 `archive.info`，而 R2 不允許覆寫上鎖的物件（`409 ObjectLockedByBucketPolicy`，2026-11-08 實測）。lock 只能擋刪除：控制了 VM 的人還是可以停掉複製、等 14 天，所以 Healthchecks.io 的 `daily-backup` 一定要保持運作。Cloudflare 帳號要開 2FA：它能刪掉 lock 規則。

檢查狀態：

```bash
# VM
cd ~/url-shortener
docker compose exec -u postgres postgres pgbackrest info          # status: ok，最多 7 份完整備份
systemctl list-timers 'url-shortener-*'
journalctl -u url-shortener-backup.service --since today --no-pager -o cat
docker compose run --rm -T vault-copy lsd target:                 # vault 副本，每次備份一個目錄
```

`pgbackrest info` 和 `pgbackrest verify` 就算輸出寫著 `status: error`，exit code 還是 `0`：要看輸出內容。

在跑 migration 或任何有風險的變更之前，手動做一份備份：

```bash
sudo systemctl start url-shortener-backup.service    # 和 timer 走同一條路，包括 Healthchecks.io 的報到
```

不要直接執行 `daily-backup.sh`：ping URL 只存在 service 的環境變數裡，腳本在第一個檢查就會停下來。對 `docker compose exec … pgbackrest backup` 按 `Ctrl+C`，停掉的是 client，不是容器裡的 pgBackRest，備份還是會跑完。

## 還原

| 情況 | 做法 |
|---|---|
| 邏輯錯誤：下錯的 `DELETE` 或 `UPDATE`、有問題的 migration | 還原到**旁邊的臨時容器**，時間點選在出錯之前，再把遺失的資料列複製回正式資料庫。出錯之後寫入的資料都還在 |
| 正式環境的資料沒了：volume 或整台 VM 消失 | 把正式環境本身還原到最新的時間點（[還原正式環境](#還原正式環境)，2026-11-30 演練過） |

每次還原都要遵守：

- **只用密碼管理器裡的東西：** restore token（兩個 bucket 都只能讀、不設到期）和 passphrase。VM 消失時，你手上就只有這些。token 不進 `.env`、不寫進任何硬碟：只在還原期間放在 `/dev/shm/restore.env`（記憶體），結束時刪掉。寫進硬碟的話，它會跟著快照、舊的 volume、檔案備份留存得比這次還原更久，而它永遠不會到期。
- **用正式環境的 image**：`main` 上 `docker-compose.versions.yaml` 的 `postgres:` 那一行。實體備份不能跨 CPU 架構或 glibc 版本（collation）：筆電是 amd64。不要從最新一次執行的 Summary 拿：最新建好的不一定是正式環境跑的。同一份 Dockerfile 的另一次 build，只有底層完全相同時才能用：比對兩個 image 的 `docker image inspect -f '{{range .RootFS.Layers}}{{println .}}{{end}}'`，只有最後一層（我們的 `RUN apt-get install pgbackrest …`）可以不同。輸出結尾會多一個空行。
- **旁邊的臨時容器不能封存 WAL：** 不能帶 `archive_mode` 或 `archive_command`。promote 之後，它就是同一個資料庫的另一條 timeline；它的 WAL 一旦進了 repository，之後的還原會跟著它走（`recovery_target_timeline = latest`）。唯讀的 token 是第二道防線。
- **還原正式環境之後、重新開放之前，先把短碼序列往前推。** 還原點之後發出去的短碼已經流傳在外；不推的話，同樣的短碼會再發一次，舊連結會悄悄轉到新的目的地。還原到「最新」也一樣要推：最後最多一小時的 WAL 可能還沒封存。那段時間建立的自訂 alias 沒辦法用這個方法保護。

```sql
SELECT setval('urls_id_seq', (SELECT last_value FROM urls_id_seq) + 10000);
```

### 還原到旁邊的臨時容器

2026-11-08 演練過（B-16）：先建立一個命名的還原點，接著點三次，還原出來的點擊數正好是點擊之前的數字。

```bash
# VM。值都從密碼管理器拿；/dev/shm 在記憶體裡，重開機就消失
install -m 600 /dev/null /dev/shm/restore.env && nano /dev/shm/restore.env   # 先用正確的權限建檔：nano 沒存檔就離開時不會留下檔案
```

```
PGBACKREST_STANZA=main
PGBACKREST_PG1_PATH=/var/lib/postgresql/data
PGBACKREST_REPO1_TYPE=s3
PGBACKREST_REPO1_PATH=/repo
PGBACKREST_REPO1_S3_BUCKET=url-shortener-backup
PGBACKREST_REPO1_S3_ENDPOINT=<帳號 ID>.r2.cloudflarestorage.com
PGBACKREST_REPO1_S3_REGION=auto
PGBACKREST_REPO1_S3_URI_STYLE=path
PGBACKREST_REPO1_S3_KEY=<restore token 的 access key id>
PGBACKREST_REPO1_S3_KEY_SECRET=<restore token 的 secret>
PGBACKREST_REPO1_CIPHER_TYPE=aes-256-cbc
PGBACKREST_REPO1_CIPHER_PASS=<passphrase>
```

```bash
IMG=$(grep -o 'ghcr.io/san-zero/url-shortener-postgres:[^[:space:]]*' docker-compose.versions.yaml); echo "$IMG"   # 正式環境的 tag@digest；docker 照 digest 拉
docker run --rm -u postgres --env-file /dev/shm/restore.env "$IMG" pgbackrest info   # 證明 token 和 passphrase 都對
docker volume create pg-restore
docker run --rm -u postgres \
  --env-file /dev/shm/restore.env \
  -v pg-restore:/var/lib/postgresql/data \
  "$IMG" \
  pgbackrest restore \
  --type=time \
  --target="2026-11-08 18:10:00+00" \
  --target-action=promote
docker run -d --name pg-restore \
  --env-file /dev/shm/restore.env \
  -v pg-restore:/var/lib/postgresql/data \
  "$IMG"
docker logs pg-restore 2>&1 | grep -E 'recovery stopping|selected new timeline|ready to accept connections'
docker exec -it -u postgres pg-restore psql -U urlshortener -d urlshortener   # DB_USER / DB_NAME
```

- **還原目標：** `--type=time --target="<UTC 時間>"`；或者事先用 `SELECT pg_create_restore_point('名稱');` 建一個命名的還原點，再用 `--type=name --target=名稱`。不加 `--type` 的話，會重播所有已封存的 WAL。
- `docker volume create` 遇到同名的 volume 會直接沿用、不會報錯，而 pgBackRest 拒絕還原到非空的目錄（`[040] … contains files`）：要重來就先刪掉 volume。
- **從 vault 還原**（repository 被刪了）：`PGBACKREST_REPO1_S3_BUCKET=url-shortener-vault`、`PGBACKREST_REPO1_PATH=/<UTC 時間戳>`；restore token 兩個 bucket 都讀得到。一份副本裡的 WAL，只到複製當下為止。
- **收拾：** `docker rm -f pg-restore && docker volume rm pg-restore && rm /dev/shm/restore.env`。

### 還原正式環境

用在整台 VM 或 PostgreSQL 的 volume 消失時。標 **演練** 的是演練時不一樣的做法：正式環境照常運作，另開一台用完即丟的 VM 來還原它的備份。每一步開始時記下 UTC 時間（`date -u +%T`），加起來就是 RTO。2026-11-30 在一台全新的 VM 上演練過：**62 分鐘**，其中約 20 分鐘花在這一節現在已經避開的問題上。

**演練不能寫入任何正式環境在用的東西。** 正式環境和演練機之間沒有網路相通，共用的只有外部服務。演練產生的 WAL 或備份一旦進了 repository，之後的還原就會跟著演練的 timeline 走，`expire` 也可能刪掉正式環境的備份；演練機對正式環境的 Healthchecks.io URL 報到，等於替正式環境回報「成功」。所以演練機上不放任何正式環境的寫入 token 和 ping URL，只放唯讀的 restore token。它也不接 Elastic IP、不設 DNS 記錄。

需要準備：

- 密碼管理器裡的：restore token、`BACKUP_CIPHER_PASS`、GHCR 拉 image 用的 token、下架紀錄。
- 登入：AWS、Cloudflare（R2、Origin CA）、Healthchecks.io。
- 筆電上的：SSH 金鑰，以及切到 `main` 的 repo（`git switch main && git pull`）。`main` 就是正式環境當時跑的東西：每個 image 都釘了 digest（nginx 和 Redis 在 `docker-compose.yaml`，其餘在 `docker-compose.versions.yaml`），VM 需要的每個檔案也都在。不要從最新一次 CI 執行的 Summary 拿 image：演練時那個版本比正式環境新了兩週。

這台 VM 上會有兩把 R2 token，不要放錯：`restore.env` 放錯 token 時只會回 `403 AccessDenied`，不會告訴你是哪一把。

| 檔案 | token | 能碰到什麼 |
|---|---|---|
| `/dev/shm/restore.env`（第 4 步） | 唯讀的 restore token | 正式環境的 repository，只能讀 |
| `.env`（第 3 步） | 真的還原：新的 backup 和 vault token。演練：臨時 token | 這台 VM 自己的 repository 和 vault |

**1. 一台新的 VM。** 和 [VM](#vm) 那一節一樣：`t4g.small`、Ubuntu 24.04 LTS arm64、20 GiB gp3、IMDSv2 required、**CPU credit 設 Standard**（`t4g` 預設是 Unlimited，超用 CPU 會另外收費）。真的還原沿用原本的 security group；**演練**另外建一個：只開 port 22 給管理者的 IP，其他都不開。接著在 VM 上裝 Docker：

```bash
sudo install -m 0755 -d /etc/apt/keyrings
sudo curl -fsSL https://download.docker.com/linux/ubuntu/gpg -o /etc/apt/keyrings/docker.asc
echo "deb [arch=$(dpkg --print-architecture) signed-by=/etc/apt/keyrings/docker.asc] https://download.docker.com/linux/ubuntu $(. /etc/os-release && echo "$VERSION_CODENAME") stable" \
  | sudo tee /etc/apt/sources.list.d/docker.list
sudo apt-get update && sudo apt-get install -y docker-ce docker-ce-cli containerd.io docker-compose-plugin jq
sudo usermod -aG docker ubuntu    # 登出再登入才會生效
mkdir -p ~/url-shortener/docker/nginx ~/url-shortener/ops/backup ~/url-shortener/ops/journald ~/url-shortener/scripts
```

在筆電的 repo 根目錄、切到 `main` 之後（`<vm>` 是新機器的 public IP）：

```bash
scp -i ~/.ssh/url-shortener-aws docker-compose.yaml docker-compose.prod.yaml docker-compose.versions.yaml ubuntu@<vm>:~/url-shortener/
scp -i ~/.ssh/url-shortener-aws docker/nginx/*.conf ubuntu@<vm>:~/url-shortener/docker/nginx/
scp -r -i ~/.ssh/url-shortener-aws docker/nginx/static ubuntu@<vm>:~/url-shortener/docker/nginx/
scp -i ~/.ssh/url-shortener-aws ops/backup/* ubuntu@<vm>:~/url-shortener/ops/backup/
scp -i ~/.ssh/url-shortener-aws ops/journald/url-shortener.conf ubuntu@<vm>:~/url-shortener/ops/journald/
scp -i ~/.ssh/url-shortener-aws scripts/smoke.sh ubuntu@<vm>:~/url-shortener/scripts/    # 只有演練需要
```

接著先安裝 journald 設定檔，再啟動任何容器：指令在[改了 nginx、compose 或 ops 檔](#改了-nginxcompose-或-ops-檔)。沒裝的話，journal 會用預設值：裡面的 client 位址沒有保留期限，短時間大量寫入時會丟行（[Log](#log)）。

**2. 新的憑證。**

| | 真的還原 | 演練 |
|---|---|---|
| R2 token | 新的 backup token 和 vault token，權限照 `.env` 表。刪掉舊的兩把：它們在消失的 VM 上 | 兩個沒有 lock、沒有 lifecycle rule 的臨時 bucket（例如 `url-shortener-rehearsal-backup` 和 `-vault`），加上一把 token（R2 → Manage API tokens），只能存取這兩個 bucket（Object Read & Write） |
| Healthchecks.io | 原本的 check：從後台複製四個 ping URL | 四個臨時 check |
| Origin 憑證 | 新的 Origin CA 憑證（SSL/TLS → Origin Server），只列 `url.sanzero.me` 和 `url-app.sanzero.me`——刪掉表單預設的 `*.sanzero.me` 和 `sanzero.me`；撤銷舊的 | 自簽：不會有人經過 Cloudflare 連進來 |
| GHCR 拉 image 用的 token | 密碼管理器裡那把。網站恢復之後要換掉：舊 VM 上也有它（步驟見[到期日](#到期日)） | 密碼管理器裡那把：它只能讀 image |
| Safe Browsing API key | 密碼管理器裡那把。網站恢復之後要換掉：舊 VM 上也有它。在 Google Cloud（APIs & Services → Credentials）建一把只能用 Safe Browsing API 的新 key，更新密碼管理器和 `safe-browsing.env`，再刪掉舊的 | 密碼管理器裡那把：它只能查網址 |

```bash
# VM
docker login ghcr.io -u <GitHub 帳號>    # 密碼貼拉 image 用的 token
install -d -m 700 ~/url-shortener/docker/nginx/certs
cd ~/url-shortener/docker/nginx/certs
nano origin.pem && nano origin.key && chmod 600 origin.*      # 真的還原：從 Cloudflare 貼上
openssl req -x509 -newkey rsa:2048 -nodes -days 7 -subj /CN=url.sanzero.me \
  -keyout origin.key -out origin.pem && chmod 600 origin.*    # 演練
```

**3. 新的 `.env`**，[`.env` 表](#vm)裡的每個變數都要有。先用正確的權限建立空檔，再寫內容：

```bash
# VM
cd ~/url-shortener
install -m 600 /dev/null .env && nano .env
```

和平常設定不一樣的地方：

- `DB_NAME` 和 `DB_USER` 是 `urlshortener`，也就是還原出來的資料庫用的；`DB_PASSWORD` 是新的（第 5 步設定）。
- `JWT_SECRET` 是新的。所有 access token 因此失效；refresh token 是拿資料庫比對、不經過這個 secret，所以第 6 步要撤銷它們。
- **演練：** 另外把 `BACKUP_BUCKET` 和 `VAULT_BUCKET` 設成臨時 bucket，臨時 token 同時填進 `BACKUP_R2_*` 和 `VAULT_R2_*`。`scripts/smoke.sh` 需要註冊和匿名建立都打開。平常 `main` 的 `docker-compose.prod.yaml` 已經把 `APP_REGISTRATION_ENABLED` 和 `APP_ANONYMOUS_LINKS_ENABLED` 都設成 `"true"`，不必多做什麼。只有其中一個是 `"false"` 時（緊急關閉之後），才加下面的 override。它只存在這台 VM 上：絕不複製到正式環境。用 `printf` 寫：貼上的 heredoc 可能被吃掉行首的空白，YAML 就會把 `app:` 讀成和 `services:` 同一層。

```bash
# VM，只有演練需要，而且只在 main 上有一個開關是 "false" 時
printf '%s\n' \
  '# Rehearsal VM only: opens registration and anonymous links for scripts/smoke.sh. Never copy to production.' \
  'services: {app: {environment: {APP_REGISTRATION_ENABLED: "true", APP_ANONYMOUS_LINKS_ENABLED: "true"}}}' \
  > docker-compose.rehearsal.yaml
# .env 裡：
# COMPOSE_FILE=docker-compose.yaml:docker-compose.prod.yaml:docker-compose.versions.yaml:docker-compose.rehearsal.yaml
```

繼續之前先檢查：

```bash
# VM
cut -d= -f1 .env | sort                        # 只印名稱：對照 .env 表
docker compose config --quiet && echo ok
docker compose config --images | grep ghcr     # docker-compose.versions.yaml 裡 app、frontend 和 postgres 那三行
docker compose config | grep -E 'APP_(REGISTRATION|ANONYMOUS_LINKS)_ENABLED'  # 演練：兩個都是 "true"
```

**4. 還原到 compose 的 volume，在封存暫停的狀態下 recovery。** 照[還原到旁邊的臨時容器](#還原到旁邊的臨時容器)寫 `/dev/shm/restore.env`，填**唯讀的 restore token**（不是 `.env` 裡那把），只改一行：`PGBACKREST_PG1_PATH=/var/lib/postgresql/data/pgdata`（compose 的 `PGDATA`）。

```bash
# VM。/dev/shm 在記憶體裡，重開機就消失
install -m 600 /dev/null /dev/shm/restore.env && nano /dev/shm/restore.env
```

```bash
# VM
cd ~/url-shortener
IMG=$(grep -o 'ghcr.io/san-zero/url-shortener-postgres:[^[:space:]]*' docker-compose.versions.yaml); echo "$IMG"
docker run --rm -u postgres --env-file /dev/shm/restore.env "$IMG" pgbackrest info   # status: ok；最新的備份和 WAL 就是還原點
docker compose create postgres          # 建立 volume url-shortener_postgres_data，帶 compose 的 label
docker run --rm -u postgres \
  --env-file /dev/shm/restore.env \
  -v url-shortener_postgres_data:/var/lib/postgresql/data \
  "$IMG" \
  pgbackrest restore                    # 不加 --type：還原到已封存的最後一筆（latest）
docker run -d --name pg-recover \
  --env-file /dev/shm/restore.env \
  -e PGDATA=/var/lib/postgresql/data/pgdata \
  -v url-shortener_postgres_data:/var/lib/postgresql/data \
  "$IMG" \
  postgres -c archive_mode=on -c archive_command=false
docker logs pg-recover 2>&1 | grep -E 'redo done|selected new timeline|ready to accept connections|FATAL'   # 重複執行，直到出現 ready to accept connections
docker stop pg-recover && docker rm pg-recover
```

看 `info` 的輸出，不要看結束碼（`status: error` 時一樣是 `0`）。passphrase 打錯時，`info` 會顯示 `unable to load info file … backup.info`；`restore` 卻只說 `no backup set found to restore`，看起來像是備份不見了。`restore` 可能印出 `WARN: unknown group 'root' in backup manifest mapped to current group`，結束碼照樣是 `0`（演練時出現過，資料庫正常）。還原做到一半失敗會留下檔案，下一次會停在 `[040] … contains files`：先跑 `docker compose rm -f postgres && docker volume rm url-shortener_postgres_data`，再從 `docker compose create postgres` 重來。

`redo done at …` 說明 recovery 停在 WAL 的哪個位置。只有在備份之後至少重播過一筆交易時，log 才會多一行 `last completed transaction was at log time …`；沒有這一行時，用第 5 步的查詢看留下來的最新資料。

為什麼要另外開一個容器：recovery 用 `restore_command = 'pgbackrest archive-get %f "%p"'` 取得 WAL，這行不帶任何 repository 設定，所以讀的是執行中那個容器設定的 repository。在 compose 裡，那是這台 VM 自己的 repository；在演練機上，那是空的臨時 bucket，PostgreSQL 會停在 `could not locate required checkpoint record`。`pg-recover` 則用唯讀 token 讀正式環境的 repository。它的 `archive_command=false` 讓新 timeline 的 `.history` 檔和新的 WAL 都留著等待（`.ready`），等第 5 步用這台 VM 自己的設定封存。如果用 `archive_mode=off`，`.history` 檔永遠不會被封存，而且沒有任何東西會抗議：`pgbackrest check` 和下一次備份都會通過。之後如果從這次之前的備份還原，就會悄悄停在舊的 timeline、遺失之後的所有資料，還會重複使用新 timeline 的編號。兩種情況都在一套臨時的 PostgreSQL 加本機 repository 上測過（2026-11-29）；演練時，這個時間點的 `pg_wal/archive_status` 裡有 `00000002.history.ready`。

**5. 用 VM 自己的設定啟動 PostgreSQL。**

```bash
# VM
docker compose up -d --wait postgres
docker compose exec -u postgres postgres pgbackrest stanza-create; echo "exit=$?"     # 只有演練需要：臨時 bucket 是空的
docker compose exec -u postgres postgres pgbackrest check; echo "exit=$?"             # 出現 ERROR 代表封存壞了：停在這裡
docker compose exec postgres sh -c 'psql -U "$POSTGRES_USER" -d "$POSTGRES_DB"'
```

```sql
SELECT max(created_at) FROM urls;            -- 留下來的最新資料：還原點在它之後
SELECT max(clicked_at) FROM click_events;
```

接著單獨輸入 `\password`（不要放在一次貼上的區塊裡），輸入新的 `DB_PASSWORD`。`\password` 只送出雜湊值，所以密碼不會出現在任何歷史紀錄裡。

**6. 開放流量之前先修資料。** 在同一個 psql 裡：

```sql
SELECT setval('urls_id_seq', (SELECT last_value FROM urls_id_seq) + 10000);
UPDATE refresh_tokens SET revoked_at = now() WHERE revoked_at IS NULL;   -- 所有人重新登入一次
```

- 序列：還原點之後發出去的短碼已經流傳在外。
- refresh token：還原點之後被撤銷的（登出、重複使用偵測、被停權的帳號）又變回有效。全部撤銷的代價是每個人重新登入一次；不撤銷的話，被偷的 token 最長能用 7 天。
- 接著**重放整份下架紀錄**（密碼管理器裡），從最舊的開始，不管有沒有標 done。[下架一條連結](#下架一條連結)、[停用帳號](#停用帳號)、[解除停權](#解除停權)和[刪除帳號](#刪除帳號)重複執行都安全，所以不必判斷哪幾筆在還原點之後。唯一的例外：同一個帳號後面還有〈解除停權〉的話，略過前面那筆〈停用帳號〉（它的第 2 步會連解除之後新建的連結也停用），只跑解除那一筆（沒有回傳任何一列 → `ROLLBACK`，代表它沒有被停權）。重放〈刪除帳號〉和同一個 email 更早的紀錄之前，先跑 `SELECT id, created_at FROM users WHERE email = lower('EMAIL');`：`created_at` 比刪除那一筆的時間晚，代表他後來重新註冊了，這幾筆就略過。只跑它們的 SQL：略過 `redis-cli DEL` 和 `curl`（第 7 步會清空 Redis）。先貼 `BEGIN` 和 `UPDATE … RETURNING`，看過回傳的資料列再 `COMMIT`。

**7. 清空 Redis。** 新 VM 的 Redis 本來就是空的；VM 還在、只有 volume 消失時，Redis 裡還留著還原之前的連結，最長 12 小時。兩種情況都跑同一個指令：

```bash
# VM
docker compose up -d --wait redis
docker compose exec redis redis-cli FLUSHDB      # OK
```

**8. 啟動其他服務。**

```bash
# VM
docker compose up -d --wait
docker compose ps --format '{{.Name}}  {{.Image}}  {{.Status}}'
```

nginx 不會顯示 `(healthy)`：它沒有設 health check，而且要等 app healthy 之後才最後啟動。

**9. 檢查。**

- **演練：** 在 VM 上跑 `bash scripts/smoke.sh`（預設打 `http://127.0.0.1`，也就是 nginx 的 port 80）：二十二行 `ok`：主流程十二行、前端四行，兩個網域的 `security.txt` 和短網址根目錄的轉址三行，最後三行是錯誤頁、同一個錯誤的 JSON 和 `/favicon.ico`（少了 `static/` 會在最後六行裡失敗）。它來自 `main`，所以和部署中的 image 對得上。再拿下架紀錄裡的一個 code：`curl -s --max-time 5 -o /dev/null -w '%{http_code}\n' http://127.0.0.1/CODE` 應該回 `410`。下架紀錄是空的話，在演練前至少一小時先下架一條自己的測試連結，讓它被封存。
- **真的還原：** 絕不跑 `smoke.sh`（每跑一次都會寫入一個帳號和兩條連結）。先把 Elastic IP 轉到新機器上（EC2 → Elastic IPs → Associate）；DNS 不用改。接著跑[部署新版](#部署新版)的第 5 步，再加一個你知道已經停用的 code（`410`），以及 `https://url.sanzero.me/.well-known/security.txt`（`200`）。
- 不論哪一種，已經停用的 code 回 `302` 代表漏了一步：`SELECT is_active FROM urls WHERE short_code = 'CODE' OR custom_alias = 'CODE';` 如果是 `f`，是 Redis 沒清（第 7 步）；如果是 `t`，是下架紀錄沒重放（第 6 步）。

**10. 備份重新運作。** 還沒恢復備份之前，系統就不算恢復。

```bash
# VM
sudo install -d -m 700 /etc/url-shortener
sudo install -m 600 /dev/null /etc/url-shortener/healthchecks.env
sudo nano /etc/url-shortener/healthchecks.env      # HC_DAILY_BACKUP_URL=…  HC_VM_HEALTH_URL=…  HC_ABUSE_SIGNALS_URL=…  HC_FLAGGED_LINKS_URL=…
sudo install -m 600 /dev/null /etc/url-shortener/safe-browsing.env
sudo nano /etc/url-shortener/safe-browsing.env     # SAFE_BROWSING_API_KEY=…
cd ~/url-shortener/ops/backup
systemd-analyze verify ./url-shortener-*.service ./url-shortener-*.timer
sudo cp url-shortener-*.service url-shortener-*.timer /etc/systemd/system/
sudo systemctl daemon-reload
sudo systemctl enable --now url-shortener-backup.timer url-shortener-health.timer
sudo systemctl start url-shortener-backup.service    # 完整備份＋vault 複製：daily-backup 變綠
sudo systemctl start url-shortener-health.service    # vm-health、abuse-signals 和 flagged-links 現在就變綠，不用等下一個 :00 或 :30
cd ~/url-shortener
docker compose exec -u postgres postgres pgbackrest info
rm /dev/shm/restore.env
```

`info` 現在讀的是這台 VM 自己的 repository：一份今天的完整備份，以及新 timeline 的 WAL（`00000002…`）。四個 check 都變綠時，RTO 結束。

**演練結束後**，演練建立的東西全部刪掉，因為上面有一份真實使用者的 email 和密碼雜湊：

- 先在 VM 上清空臨時 bucket：R2 只能刪除空的 bucket。bucket 名稱用手打；`source:` 和 `target:` 這兩個別名在正式 VM 上指向的是正式環境的 bucket。

```bash
# VM，~/url-shortener
sudo systemctl disable --now url-shortener-backup.timer url-shortener-health.timer
docker compose down                       # 停掉 PostgreSQL，不然它會繼續往 bucket 封存
docker compose run --rm vault-copy delete repo:url-shortener-rehearsal-backup
docker compose run --rm vault-copy delete vault:url-shortener-rehearsal-vault
```

- 終止 instance，確認它的 volume 也一起刪掉了，再刪掉它的 security group。
- 刪掉兩個臨時 bucket（被拒絕代表還沒清空），再刪臨時的 R2 token 和四個臨時 check。
- 記下日期、RTO，以及每一個和這一節不同的地方。然後修正這一節，兩種語言都要改。

## 更新 nginx、Redis 或 rclone

這三個 image 不是我們 build 的，每個都釘完整版本 tag 加 digest：nginx 和 Redis 在 `docker-compose.yaml`，CI 的 `smoke` 跑的就是正式站跑的；rclone（`vault-copy`）在 `docker-compose.versions.yaml`，因為它只在正式站跑，`smoke` 從不啟動它。Docker 照 digest 拉 image，tag 是給人看的。2026 年 12 月以前它們是浮動 tag：compose 預設 `pull_policy: missing`，VM 一直用第一次拉下來的那一版，CI 和每次還原卻拉到最新的。

Dependabot（`docker-compose` ecosystem）每週一替每個 image 各開一個 pull request，新 tag 要先存在 7 天。它忽略 nginx 的 minor 和 major（單數 minor 是 mainline；換到下一個 stable 寫在〈[到期日](#到期日)〉）以及 Redis 的 major（Redis 8 寫出的資料檔 7 讀不了，升了就退不回去）。只換 digest 的重建（例如同一個 tag 底下的 Alpine 修補）可能不會有 pull request，要等下一個 patch 版一起來。

1. `test` 和 `smoke` 都過了，就把 Dependabot 的 pull request 合併進 `dev`。接著照〈[部署新版](#部署新版)〉第 3 步開 `dev` 到 `main` 的 pull request：`git log --oneline origin/main..dev` 只能有這個改動。一次部署只換一個 image，出事時才知道是哪個改動。
2. 從 `main` 複製改了的檔案：

```bash
# 筆電
git switch main && git pull
scp -i ~/.ssh/url-shortener-aws docker-compose.yaml ubuntu@<elastic-ip>:~/url-shortener/            # nginx 或 Redis
scp -i ~/.ssh/url-shortener-aws docker-compose.versions.yaml ubuntu@<elastic-ip>:~/url-shortener/   # rclone
```

3. 在 VM 上，只拉、只重建那一個服務：

```bash
# VM
cd ~/url-shortener
docker compose --profile backup config --images | grep -v '@sha256:'   # 必須沒有輸出；少了 --profile backup 會漏掉 vault-copy

# nginx
docker compose pull nginx
docker compose run --rm --no-deps nginx nginx -t   # 用新 image 檢查現在的設定，還沒動到正在跑的那個
docker compose up -d --wait nginx                  # 一兩秒連線被拒
docker compose exec nginx nginx -v                 # 新版本

# Redis
docker compose pull redis
docker compose up -d --wait redis                  # 幾秒內 redirect 回 500：Redis 的錯誤只有 JSON 那類有被接住
docker compose exec redis redis-cli CONFIG GET save    # save 和一個空值：不存快照。存的話，異常關閉後會載回已停用連結的 key

# rclone
docker compose pull vault-copy                     # 只屬於某個 profile 的服務，指名時照樣會拉
sudo systemctl start url-shortener-backup.service  # 用新 image 做一次完整備份和 vault 複製
journalctl -u url-shortener-backup.service --since today --no-pager -o cat
```

4. nginx 和 Redis：跑〈[部署新版](#部署新版)〉第 5 步的檢查，兩個都在請求路徑上。rclone：上面那次備份就是檢查。

現在不帶服務名的 `docker compose pull` 沒有害處：每個 image 都釘了 digest，拉到的就是檔案寫的，`up` 也不會重建任何東西。還能改變正式站的是檔案本身——只從 `main` 複製。

**退回：** `git log -p -- docker-compose.yaml`（rclone 看 `docker-compose.versions.yaml`）找到上一個 `image:` 行。在 VM 上把它放回檔案，對那個服務跑第 3 步的 `pull` 和 `up`；舊的 digest 通常還在 VM 上（`docker image ls --digests nginx`）。當天在 `dev` commit 同一行並合併進 `main`。下週一 Dependabot 會再提議那個壞掉的版本：關掉那個 pull request，並把版本加進該 image 的 `ignore`（`versions: ["1.30.9"]`），直到修好的版本出來。

## 更新 PostgreSQL 的 image

有更新的 `16.x-trixie` tag、而且已經發布滿 7 天（`cooldown`）時，Dependabot 會在週一開一個 pull request。大版本更新刻意忽略：PostgreSQL 17 打不開 16 的資料目錄，那種升級（`pg_upgrade` 或 dump 再 restore）是另一個專案。

1. 合併。`Postgres image` workflow 只在 `docker/postgres/**` 或它自己的檔案改動時才會執行（也可以手動觸發：`workflow_dispatch`），推送 `ghcr.io/san-zero/url-shortener-postgres:sha-<merge commit 的前 7 碼>`。那次執行的 Summary 會印出 `docker-compose.versions.yaml` 要用的 `postgres:` 那一行。
2. 照 app 的部署方式上線（[部署新版](#部署新版)第 3、4 步），換掉的是 `postgres:` 那一行（`chore(deploy): postgres sha-NEWSHA`）。複製完檔案後，在 VM 上：

```bash
cd ~/url-shortener
sudo systemctl start url-shortener-backup.service                      # 先做一份新的備份
docker compose config --images | grep postgres                         # 新的那一行
docker compose pull postgres
docker compose up -d --wait postgres                                   # 重啟 PostgreSQL：幾秒鐘的錯誤
docker compose ps --format '{{.Service}}  {{.Image}}  {{.Status}}' | grep postgres   # 新的那一行 image，(healthy)
docker compose exec -u postgres postgres pgbackrest check
```

如果 base image 換成新版的 Debian，glibc 跟著換，collation 版本也會變：PostgreSQL 會警告 `collation version mismatch`。這時要在每個資料庫執行 `REINDEX DATABASE …`，再執行 `ALTER DATABASE … REFRESH COLLATION VERSION`（筆電從 Debian 12 換到 13、glibc 2.36 → 2.41 時遇過）。處理完之前，文字欄位上的索引（不能重複的短碼、alias、email）可能查出錯誤的結果。

## 監控和告警

| 檢查 | 工具 | 什麼時候告警 |
|---|---|---|
| `url-shortener readyz` | UptimeRobot：每 5 分鐘從外面送 `HEAD /readyz` | 網站沒有回應：Cloudflare、VM、nginx、app 或 PostgreSQL 出了問題。用一個指向不存在主機的 monitor 測過：建立後約 5 分鐘收到 email；真正的故障可能要 5–10 分鐘 |
| `url-shortener frontend` | UptimeRobot：每 5 分鐘從外面送 `HEAD https://url-app.sanzero.me/` | 前端沒有回應：容器停了（nginx 會一直等舊的位址直到逾時）、`url-app` 的 server block 壞了、DNS 紀錄不見了，或重發的 origin 憑證沒列 `url-app.sanzero.me`（526）。這些 `/readyz` 都看不到。VM 掛掉時兩個 monitor 都會告警 |
| `daily-backup` | Healthchecks.io：cron `0 20 * * *` UTC，grace 2 小時 | 備份腳本回報 `/fail`、開始了卻沒結束，或根本沒報到（timer 停了、VM 掛了） |
| `vm-health` | Healthchecks.io：每 30 分鐘，grace 15 分鐘 | WAL 封存正在失敗（`pg_stat_archiver` 的 `last_failed_time` 比 `last_archived_time` 新）、`/` 用量達 80%，或沒報到 |
| `abuse-signals` | Healthchecks.io：每 30 分鐘，grace 15 分鐘；由同一次 `vm-health.sh` 回報 | 過去 24 小時：建立了至少 30 條匿名連結（`ANON_ALERT_COUNT`）、註冊了至少 12 個帳號（`ACCOUNT_ALERT_COUNT`），或帳號建立了至少 40 條連結（`ACCOUNT_LINK_ALERT_COUNT`）。任一項計數失敗，或沒報到，也會告警。email 裡每個問題一行 |
| `flagged-links` | Healthchecks.io：每 30 分鐘，grace 15 分鐘；由同一次 `vm-health.sh` 回報 | Google Safe Browsing 列出了 `https://url.sanzero.me/`、`https://url-app.sanzero.me/`，或某條連結的目的地（7 天內建立、還活著的，帳號和匿名都查，`LINK_CHECK_DAYS`）。查詢失敗，或沒報到，也會告警。email 只寫短碼，不寫目的地 |

- **封存要直接檢查，不能靠磁碟用量間接發現：** queue-max 是 4 GiB，磁碟還有大約 15 GB，封存壞掉時磁碟永遠不會滿，WAL 只會被悄悄丟掉。
- **為什麼是 30 條匿名連結：** 一個位址一天最多建立 29 條（`rate-limit.anonymous-create`，5 條加每小時 1 條），所以 30 條代表至少有兩個來源。時間窗內建立的 `user_id IS NULL` 都算，停用的、過期的也算：它量的是建立的速度，所以攻擊還在繼續時，下架連結不會讓這個 check 變綠。單一位址一天不超過 29 條就不會觸發，那要靠 `flagged-links` 或檢舉得知。
- **為什麼是 12 個帳號、40 條帳號連結：** 一個位址一天最多註冊 11 個帳號（`rate-limit.register`，5 個加每 4 小時 1 個；部署會歸零），所以 12 個代表至少有兩個來源。一個帳號一天最多建立 10 條（`app.account-limits.links-per-day`），所以 40 條代表至少有 4 個帳號。兩個互補：一個位址開 11 個帳號到不了第一個門檻，但它們的 110 條連結會超過第二個。3 個以下的帳號兩個都不會觸發。正常使用也到得了這些數字時就調高；上面任何一個上限改了，門檻要重算。
- **為什麼一個腳本回報三個 check：** Healthchecks.io 只在 check 變成 Down 的那一刻寄 email。一波濫用會讓 `abuse-signals` 紅上將近 24 小時（時間窗會往前移）；如果共用一個 check，這段時間內 WAL 封存壞掉、有連結被標記，都不會寄信。`flagged-links` 自己也一樣：被標記的連結下架之前，check 會一直紅著，第二條被標記時不會再寄信。所以要盡快下架，再到 Healthchecks.io 看下一次的回報。
- **拿什麼去問 Safe Browsing：** 兩個根網址（只會比對到針對整個主機的紀錄），以及最近建立的連結的目的地，一個請求最多 500 個。標記常常在連結建立幾天後才出現，所以每條連結在 7 天內每次執行都會再問一次。更晚才被標記的，或是我們的某條短網址本身被標記，只能靠檢舉得知（[下架一條連結](#下架一條連結)）。完整的目的地網址會送給 Google。每天的配額只有 Google Cloud 看得到（APIs & Services → Safe Browsing API → Quotas）：依靠這項檢查之前先確認；每 30 分鐘執行一次，一天至少 48 個請求。查詢失敗也算問題（`cannot query Safe Browsing`）：略過的話，key 被撤銷或 API 被停用時，這個檢查就永遠不會再響。key 在 Google Cloud 限制成只能用 Safe Browsing API，放在 `/etc/url-shortener/safe-browsing.env`（root，`-rw-------`，`SAFE_BROWSING_API_KEY=…`），只有 `url-shortener-health.service` 讀它。Lookup API 限非商業用途；商業網站要改用 Web Risk。Search Console（Domain property `sanzero.me`）看得到同樣的標記和細節，申請複查也在那裡，但 Google 沒有保證會為標記寄 email：這個 check 回報標記時再去看。
- UptimeRobot 免費方案送的是 `HEAD`。`/readyz` 和前端的 `/` 對 HEAD 回 `200`；短碼對 HEAD 回 `401`（B-18）。
- **ping URL 是密鑰：** 拿到的人可以替你回報「一切正常」。它們放在 `/etc/url-shortener/healthchecks.env`，透過 `EnvironmentFile=` 傳給腳本。變數名稱只能有英文字母、數字和 `_`：systemd 遇到不合法的那一行會跳過，並把**整行連同 URL** 寫進 log。URL 外洩時，刪掉那個 check 重新建立。
- Healthchecks.io 本身出問題，不會擋住備份（`/start` 的 ping 加了 `|| true`）。

不弄壞任何東西、測試一次告警：

```bash
sudo systemd-run --wait --uid=ubuntu \
  -p EnvironmentFile=/etc/url-shortener/healthchecks.env \
  -p EnvironmentFile=/etc/url-shortener/safe-browsing.env \
  -E DISK_ALERT_PERCENT=1 \
  /home/ubuntu/url-shortener/ops/backup/vm-health.sh      # vm-health 變紅，收到 email
sudo systemd-run --wait --uid=ubuntu \
  -p EnvironmentFile=/etc/url-shortener/healthchecks.env \
  -p EnvironmentFile=/etc/url-shortener/safe-browsing.env \
  -E SAFE_BROWSING_CHECK_URLS=https://testsafebrowsing.appspot.com/s/phishing.html \
  /home/ubuntu/url-shortener/ops/backup/vm-health.sh      # flagged-links 變紅，email 裡是 Google 的測試頁
sudo systemctl start url-shortener-health.service         # 全部恢復綠色：真正的計數和查詢都正常
```

`SAFE_BROWSING_CHECK_URLS` 把兩個根網址換成 Google 的測試頁，它永遠被標記：真的 key、API 和寄信的路徑都會走一遍。少了第二個 `EnvironmentFile=`，腳本在開頭那幾行就停下，它的 check 都不會收到 ping：Healthchecks.io 上什麼都沒變，看起來像測試沒觸發告警。這時 `systemd-run` 會印出 `status=1/FAILURE`；原因 `SAFE_BROWSING_API_KEY is not set` 只在 journal 裡。

沒有涵蓋到的：Redis（`/readyz` 不檢查它）、原站憑證的到期日（外部檢查看到的是 Cloudflare 的憑證，不是我們的），連結建立超過 7 天後目的地才被標記，以及 Safe Browsing 沒有列出的有害內容（例如詐騙頁面）。最後這兩種只能靠檢舉得知。

## Cloudflare 的 IP 範圍（有兩份）

Cloudflare 的 IP 範圍存在兩個地方，改的時候要一起改：

1. `docker/nginx/cloudflare-realip.conf`：nginx 相信誰說的 client IP。用檔頭註解裡的指令重新產生。
2. AWS 的 prefix list `cloudflare-ipv4`：誰能連 443。在 CloudShell（雪梨區域）：

```bash
aws ec2 get-managed-prefix-list-entries --prefix-list-id <prefix-list-id> --query 'Entries[].Cidr'
# 新增或移除：aws ec2 modify-managed-prefix-list --prefix-list-id … --current-version N --add-entries Cidr=… / --remove-entries Cidr=…
```

少了一段範圍不會變成漏洞：經過那段範圍的請求，不是被 security group 擋掉，就是被當成 Cloudflare 的 IP（共用同一份限流額度）。prefix list 裡沒有 IPv6 範圍，因為 VM 沒有 IPv6 位址。

## 到期日

| 項目 | 到期 | 過期會怎樣 |
|---|---|---|
| GHCR 拉 image 用的 token（classic PAT，只有 `read:packages`） | 2027-02-28 | `docker compose pull` 失敗；已經在跑的容器不受影響。建一把新的 token，在 VM 上重新 `docker login ghcr.io`，換掉密碼管理器裡的舊值，再到 GitHub 刪掉舊 token |
| Cloudflare Origin CA 憑證（`url.sanzero.me`、`url-app.sanzero.me`） | 2041-12-16 | Cloudflare 回 526。私鑰外洩時到 SSL/TLS → Origin Server 撤銷並重發；兩個名字都要列，絕不用表單預設的 `*.sanzero.me`。先在 VM 換上新的，再撤銷舊的：重建 nginx 後在 VM 上用 `openssl s_client -connect 127.0.0.1:443 -servername url.sanzero.me </dev/null 2>/dev/null \| openssl x509 -noout -ext subjectAltName` 確認 |
| AWS Free plan | 2027-05-07，或額度用完時 | 沒有升級成 Paid plan 的話，帳號會被關閉 |
| R2 token：backup、vault、restore（唯讀） | 不會到期，刻意這樣設 | backup token 過期會讓 WAL 封存停擺（`vm-health` 會告警）。backup、vault token 手動輪替：新 token → `.env` → `docker compose up -d --wait postgres`。restore token 不寫進任何硬碟：建一把新的，換掉密碼管理器裡的舊值，再刪掉舊 token |
| nginx 1.30（stable 分支） | nginx 1.32 發布時，通常是 2027 年 4 月 | 1.30 不再有修補，而 Dependabot 忽略 minor。開 pull request 把 tag 改成 `1.32.x-alpine` 加它的 digest（`docker buildx imagetools inspect nginx:1.32.x-alpine` 的第一行 `Digest:`），並把 `frontend/Dockerfile` 的 `FROM nginx:1.30-alpine` 改成 `1.32-alpine`（只寫 tag），讓 `smoke` 跑過，再照〈[更新 nginx、Redis 或 rclone](#更新-nginxredis-或-rclone)〉部署，並部署一次前端 |
| Spring Boot 4.1（OSS 支援） | 2027-07-31 | app 不再有免費的安全修補。Dependabot 忽略 Boot 和 springdoc 的 minor（`.github/dependabot.yml`），所以永遠不會提議 4.2：拿掉那兩行 `semver-minor`，在同一個 pull request 裡一起升 Boot 和 springdoc |
| `security.txt`（`Expires:` 那一行） | 2027-12-01 | RFC 9116 把過了 `Expires` 的檔案當成過期資訊，回報者和工具可能會忽略它。2027 年 11 月時，用 pull request 改 `docker/nginx/static/.well-known/security.txt` 的日期（照 RFC 的建議，不超過一年後），再照[改了 nginx、compose 或 ops 檔](#改了-nginxcompose-或-ops-檔)複製這個目錄。nginx 會馬上回新的檔案：掛進去的是整個目錄，所以不用重建 |
| Healthchecks.io 的 ping URL | 不會到期 | URL 外洩時重新建立那個 check |
| Safe Browsing API key | 不會到期 | 外洩時換掉：在 Google Cloud（APIs & Services → Credentials）建一把只能用 Safe Browsing API 的新 key，更新密碼管理器和 `/etc/url-shortener/safe-browsing.env`，再刪掉舊的。key 被刪掉或停用時，`flagged-links` 會變紅（`cannot query Safe Browsing`） |

## 關閉匿名建立

匿名連結被濫用的速度快過一條一條下架時，就關掉匿名建立。每個觸發條件，以及它怎麼送到你手上：

| 觸發條件 | 訊號 |
|---|---|
| 一天內好幾筆釣魚或惡意軟體檢舉 | 寄到 `abuse@sanzero.me` 的 email（網站頁尾、README 和 `security.txt` 都列了這個地址），或寄給 Cloudflare、再由它轉給帳號 abuse contact 的檢舉 |
| 一波指向有害網站的匿名連結 | `abuse-signals` 的 email：`N anonymous links created in the last 24 hours (limit 30)`。光看數字證明不了什麼：先把連結列出來（[匿名連結](#匿名連結列出來找出建立者)）看目的地，再決定 |
| Google Safe Browsing 標記了 `url.sanzero.me` 或 `url-app.sanzero.me` | `flagged-links` 的 email：`flagged by Safe Browsing: https://…`，後面是根網址。瀏覽器現在會對那個網域的每條連結顯示警告：先關掉，免得再出現新的，再下架有害的連結，然後到 Search Console → 安全性問題申請複查 |
| Safe Browsing 標記了好幾條匿名連結的目的地 | `flagged-links` 的 email：`flagged by Safe Browsing: CODE (…)`。只有一條被標記時不用關閉匿名建立：[把它下架](#下架一條連結)就好 |

app 的 `Anonymous link quota exhausted` 警告不是訊號：它只在第 1 次和每第 1000 次拒絕時寫一行，沒有人會去讀。`abuse-signals` 改成直接從資料庫數同樣的連結。

第一筆檢舉或標記，不論哪一種，也是「建立時檢查目的地（B-11）」和「管理員下架 API」的升級觸發條件：事件處理完就開始做。

跟退版一樣，先救正式環境，再讓 `main` 跟上：

1. 在 VM 上：

```bash
# VM
cd ~/url-shortener
sed -i 's/APP_ANONYMOUS_LINKS_ENABLED: "true"/APP_ANONYMOUS_LINKS_ENABLED: "false"/' docker-compose.prod.yaml
docker compose config | grep APP_ANONYMOUS_LINKS_ENABLED   # "false"
docker compose up -d --wait                                 # 只會重建 app（約 20–30 秒中斷）
curl -s -o /dev/null -w '%{http_code}\n' -X POST https://url.sanzero.me/api/urls \
  -H 'Content-Type: application/json' -d '{"originalUrl":"https://example.com/"}'   # 401
```

回 `201` 代表還開著，而且這個檢查本身就建了一條連結（24 小時內過期）：把它也下架。

2. 當天就讓 `main` 跟上：在 `dev` 做同樣的修改（`fix(config): turn off anonymous links in production`），合併進 `main`。在那之前，`main` 記錄的是「匿名建立開著」，下一次從 `main` 複製 compose 檔——或做一次還原——就會把它打開。

關閉之前建立的連結，會繼續轉址直到過期（最多 24 小時）；被檢舉的那些，用[下架一條連結](#下架一條連結)處理。

已在本機的拋棄式 stack 演練過（2026-12-10），用一個替身檔代替正式站那一行：`sed` 和 `config` 兩行跑在 `docker-compose.prod.yaml` 的副本上；`up` 只重建了 app；匿名 `POST` 從 `201` 變成 `401`，關閉前建立的連結仍然回 `302`。重建之後 app 自己的 log 是空的；B-50 之後，它的 log 會留在 VM 的 journal 裡。

## 關閉註冊

新帳號被濫用的速度快過一個一個停權時，就關閉註冊。每個觸發條件，以及它怎麼送到你手上：

| 觸發條件 | 訊號 |
|---|---|
| 短時間內出現大量新帳號，或帳號建立了大量連結 | `abuse-signals` 的 email：`N accounts registered …`，或關於帳號連結的那一行。光看數字證明不了什麼：先列出帳號和它們的連結（[找出同一個人的其他帳號](#找出同一個人的其他帳號)最後一段查詢）再決定 |
| Safe Browsing 標記了好幾個帳號的連結 | `flagged-links` 的 email：`flagged by Safe Browsing: CODE (…)`。只有一個帳號時，[把它停權](#停用帳號)就好 |
| Google Safe Browsing 標記了 `url.sanzero.me` 或 `url-app.sanzero.me` | `flagged-links` 的 email，後面是根網址。關閉註冊，同時[關閉匿名建立](#關閉匿名建立) |

**關閉註冊只擋新帳號。** 現有帳號照樣能登入、建立連結，所以濫用的帳號還要另外停權（[停用帳號](#停用帳號)）。匿名建立有自己的開關。

跟退版一樣，先救正式環境，再讓 `main` 跟上：

1. 在 VM 上：

```bash
# VM
cd ~/url-shortener
sed -i 's/APP_REGISTRATION_ENABLED: "true"/APP_REGISTRATION_ENABLED: "false"/' docker-compose.prod.yaml
docker compose config | grep APP_REGISTRATION_ENABLED        # "false"
docker compose up -d --wait                                  # 只會重建 app（約 20–30 秒中斷）
docker compose exec app printenv APP_REGISTRATION_ENABLED    # false
curl -sS https://url.sanzero.me/readyz                       # {"status":"UP"}
```

接著打開 <https://url-app.sanzero.me/register>，用一個 email 和 15 個字以上的密碼送出，應該看到 *Registration is temporarily closed.*。如果真的建立了帳號，代表開關沒有生效：回頭檢查 `config` 那一行，並[刪除那個帳號](#刪除帳號)。

2. 當天就讓 `main` 跟上：在 `dev` 做同樣的修改（`fix(config): close registration in production`），合併進 `main`。在那之前，`main` 記錄的是「註冊開著」，下一次從 `main` 複製 compose 檔——或做一次還原——就會把它打開。

要重新開放時，在 `dev` 改回來、合併，再從 `main` 複製檔案。

已在本機的拋棄式 stack 演練過（2026-12-31），用一個替身檔放正式站那一行：`up` 只重建了 app；合法的註冊從 `201` 變成 `403`（`/problems/registration-closed`），沒有寫入任何資料；空的 body 前後都是 `400`；關閉前建立的帳號照樣能登入、建立連結。註冊頁的訊息由前端測試涵蓋，這次演練沒有在瀏覽器看。

## 下架一條連結

沒有管理員 API：只有連結的擁有者能停用它。要下架別人的連結（例如收到釣魚檢舉），要在資料庫停用它，**而且**刪掉它的快取 key。已經被快取的連結，就算資料列停用了，也會繼續轉址，直到快取過期（最多 12 小時）。

匿名連結也照這個程序：它沒有擁有者，所以沒有人能透過 API 停用它。不要等它自己過期，那可能要 24 小時。

檢舉會以 email 送來：寄到 `abuse@sanzero.me`（網站頁尾、README 和 `security.txt` 都列了這個地址），或由 Cloudflare 轉來——寄給 Cloudflare 的檢舉會轉給帳號的 abuse contact。`flagged-links` 的告警會直接寫出短碼（`flagged by Safe Browsing: CODE (SOCIAL_ENGINEERING)`）：用同樣的方式下架，不要用自己的瀏覽器打開它的目的地。Email Routing 只負責轉寄：從你自己的信箱回信，檢舉人會看到那個信箱的地址。

**先在密碼管理器的下架紀錄寫一行**：UTC 時間、code、原因、這一節的名稱。最後一項檢查通過後標上 `done`。動手之前就要先寫：做了但沒寫下來的下架，資料庫還原到更早的時間點時就會遺失；寫了但沒做完的，會在還原的重放步驟補完（[還原正式環境](#還原正式環境)第 6 步）。

```bash
# VM
cd ~/url-shortener
docker compose exec postgres sh -c 'psql -U "$POSTGRES_USER" -d "$POSTGRES_DB"'
```

```sql
BEGIN;
UPDATE urls SET is_active = false WHERE short_code = 'CODE' OR custom_alias = 'CODE'
  RETURNING id, short_code, custom_alias;     -- 剛好一列 → COMMIT；其他情況 → ROLLBACK
COMMIT;
```

```bash
# 兩個 key 都來自 RETURNING 那一列；custom_alias 是空的就不用刪 alias 的 key
docker compose exec redis redis-cli DEL url:v2:SHORT_CODE url:v2:ALIAS     # 印出實際存在、被刪掉的 key 數
curl -s -o /dev/null -w '%{http_code}\n' https://url.sanzero.me/CODE        # 410
```

資料列會留著，code 也永遠不會再被使用（soft delete，P4-04）。已經在本機演練過：只跑 `UPDATE` 時，兩個 code 都還是從快取回 `302`；跑完 `DEL` 之後變成 `410`。

### 匿名連結：列出來、找出建立者

```sql
-- 還有效的匿名連結，新的在前（刪除帳號會保留 users 那一列，所以他的連結不會出現在這裡）
SELECT short_code, original_url, created_at, expires_at
FROM urls
WHERE user_id IS NULL AND is_active AND expires_at > now()
ORDER BY created_at DESC
LIMIT 50;
```

每建立一條匿名連結，app 就記一行 `Anonymous link created`，帶它的 `shortCode` 和 `requestId`；nginx 也記了同一個請求，開頭是 client IP，後面有 `rid=<requestId>`：

```bash
# VM
journalctl CONTAINER_NAME=url_shortener_app -o cat --no-pager | grep 'Anonymous link created' \
  | jq -c 'select(.shortCode == "CODE") | {time: ."@timestamp", requestId}'
journalctl CONTAINER_NAME=url_shortener_nginx -o cat --no-pager | grep 'rid=REQUEST_ID'     # 第一個欄位就是 client IP
```

大約能追溯 30 天；journal 先寫滿的話會更短（見 [Log](#log)）。追不到建立者的連結，照樣可以下架。

已在本機的拋棄式 stack 演練過（2026-12-10）：查詢列出了三條匿名連結；`jq` 找到了 `requestId`，也對到 nginx 的那一行（現在的指令改成查 journal，B-50）；上面的下架步驟讓一條匿名連結從 `302` 變成 `410`。

## 停用帳號

沒有管理員 API。要封鎖一個帳號（例如有人在大量建立釣魚連結），用 SQL 把它停權（`users.suspended_at`，B-25），再停用他所有的連結。**不要 `DELETE` 帳號那一列：** `urls.user_id` 是 `ON DELETE SET NULL`，他的連結會失去擁有者——照常轉址，而且再也查不出是誰建的。

第 1 步 commit 之後，被停權的帳號立刻不能做任何需要登入的事：登入、每次換新 token、每次使用 access token，app 都會檢查 `suspended_at`。用正確的密碼登入會得到 `403`（`/problems/account-suspended`），網站會顯示可以寫信到哪裡；密碼錯誤則和平常一樣是 `401`，所以別人查不出這個帳號存在。停權擋的是帳號，不是人：他仍然可以像任何人一樣建立匿名連結。

**先在密碼管理器的下架紀錄寫一行**：UTC 時間、email、原因、這一節的名稱。最後一項檢查通過後標上 `done`。動手之前就要先寫：做了但沒寫下來的下架，資料庫還原到更早的時間點時就會遺失；寫了但沒做完的，會在還原的重放步驟補完（[還原正式環境](#還原正式環境)第 6 步）。原因也只記在這裡：資料庫那一列只有時間。

**1. 把帳號停權，並作廢他的 refresh token。** 只靠檢查，擋得住的只有停權期間；沒作廢的 token，解除停權後又能用。

```bash
# VM
cd ~/url-shortener
docker compose exec postgres sh -c 'psql -U "$POSTGRES_USER" -d "$POSTGRES_DB"'
```

```sql
BEGIN;
UPDATE users SET suspended_at = COALESCE(suspended_at, now())   -- 重跑時保留第一次的時間
  WHERE email = lower('EMAIL')
  RETURNING id, email, suspended_at;     -- 剛好一列 → 繼續；其他情況 → ROLLBACK
UPDATE refresh_tokens SET revoked_at = now()
  WHERE user_id = (SELECT id FROM users
                    WHERE email = lower('EMAIL') AND suspended_at IS NOT NULL)
    AND used_at IS NULL AND revoked_at IS NULL AND expires_at > now();   -- UPDATE n：他還有效的登入數；0 也正常
COMMIT;
```

**2. 停用他所有的連結，刪掉快取 key。** 停權不會動到連結：做完這一步之前，它們照常轉址。和下架單一連結一樣：已經被快取的連結會繼續轉址，直到快取過期。如果是帳號被盜、本人原有的連結沒有問題，就跳過這一步，只下架有害的那幾條（[下架一條連結](#下架一條連結)）：全部停用之後，就分不出哪些是本人的了。

`UPDATE` 只會動到第 1 步停權的帳號，所以 email 打錯、或跳過了第 1 步，什麼都不會改，印出 `0`。佔位字要留在引號裡：沒加引號、又剛好和欄位同名的佔位字（`WHERE user_id = USER_ID`）會變成「欄位等於自己」，每一列都符合——有一次演練時，它停用了所有人的連結。所以這一步用加了引號的 email 找帳號，不用 id。

```bash
# VM，~/url-shortener；把 SQL 裡的 EMAIL 換掉
docker compose exec -T postgres sh -c 'psql -U "$POSTGRES_USER" -d "$POSTGRES_DB" -AtX -v ON_ERROR_STOP=1' > /tmp/disable-keys.txt <<'SQL'
WITH d AS (
  UPDATE urls SET is_active = false
   WHERE user_id = (SELECT id FROM users
                     WHERE email = lower('EMAIL') AND suspended_at IS NOT NULL)
  RETURNING short_code, custom_alias
)
SELECT 'url:v2:' || short_code FROM d
UNION ALL
SELECT 'url:v2:' || custom_alias FROM d WHERE custom_alias IS NOT NULL;
SQL
wc -l < /tmp/disable-keys.txt     # 快取 key 數：每條連結一個，有 alias 再多一個；0 → 他沒有連結，或檢查 email 和第 1 步
xargs -r docker compose exec -T redis redis-cli DEL < /tmp/disable-keys.txt     # 其中有幾個真的在快取裡
curl -s -o /dev/null -w '%{http_code}\n' "https://url.sanzero.me/$(head -1 /tmp/disable-keys.txt | cut -d: -f3)"   # 410
```

它涵蓋這個帳號的每一條連結（包括已經停用的），所以重跑沒有副作用。

### 找出同一個人的其他帳號

被停權的人可能還註冊了別的帳號。每個新帳號，app 都會寫一行 `Account registered`，裡面有帳號 id（`newUserId`）和 `requestId`，沒有 email；nginx 對同一個請求也記了一行，有 client 的位址和 `rid=<requestId>`。

從被檢舉的短碼找到帳號：

```sql
-- 和第 1 步同一個 psql；沒有任何一列：這是匿名連結
SELECT u.id, u.email, u.created_at, u.suspended_at
FROM urls l JOIN users u ON u.id = l.user_id
WHERE l.short_code = 'CODE' OR l.custom_alias = 'CODE';
```

從這個帳號找到位址，再從位址找到其他帳號：

```bash
# VM
# 1. 註冊這個帳號的那個請求。沒有輸出 → 停下來：id 沒換掉，或這個帳號的 log 已經不在了
journalctl CONTAINER_NAME=url_shortener_app -o cat --no-pager | grep 'Account registered' \
  | jq -c --arg id 'ACCOUNT_ID' 'select((.newUserId | tostring) == $id) | {time: ."@timestamp", requestId}'

# 2. 第一欄是 client 的位址
journalctl CONTAINER_NAME=url_shortener_nginx -o cat --no-pager | grep 'rid=REQUEST_ID'

# 3. 同一個位址每一次成功的註冊
journalctl CONTAINER_NAME=url_shortener_nginx -o cat --no-pager \
  | awk -v a='ADDRESS' '$1 == a && /"POST \/api\/auth\/register [^"]*" 201 /' \
  | grep -oE 'rid=[0-9a-f-]{36}' | cut -d= -f2 | sort -u > /tmp/register-rids.txt
wc -l < /tmp/register-rids.txt     # 幾次；至少是 1，也就是這個帳號自己。0 → 停下來檢查 ADDRESS

# 4. 這些請求建立了哪些帳號
journalctl CONTAINER_NAME=url_shortener_app -o cat --no-pager | grep 'Account registered' \
  | grep -F -f /tmp/register-rids.txt | jq -r '.newUserId' | sort -nu | paste -sd,     # 例如 42,45 → 就是下面的 IDS
```

- **要比對整個位址**，像上面那樣。用 `grep '^203.0.113.7'` 的話，從 `203.0.113.70` 註冊的帳號也會被列進來。
- **IPv6：** 一條網路通常有一整個 /64，位址會變。把 `$1 == a` 換成 `index($1, a) == 1`，位址只給前四組，連同後面的冒號：`2001:db8:1:2:`。
- 第 4 步的 id 數應該等於第 3 步的次數。比較少，代表 app 有些行已經不在，nginx 的還在：少掉的帳號改用時間找。`journalctl CONTAINER_NAME=url_shortener_nginx -o cat --no-pager | grep -F -f /tmp/register-rids.txt` 列出每次註冊，把少掉的那次的時間填進 `TIME`（UTC，例如 `2026-12-24 17:11:59+00`）：`SELECT id, email, created_at FROM users WHERE created_at BETWEEN timestamptz 'TIME' - interval '5 seconds' AND timestamptz 'TIME' + interval '5 seconds';` 出現好幾列，代表那幾秒內不只一個人註冊：先看連結，再決定是哪一個。
- 大約能追溯 30 天；journal 先寫滿的話會更短（[Log](#log)）。

**同一個位址不等於同一個人：** 學校、公司、行動網路都會共用位址。停權之前，先看過每個帳號和它的連結：

```sql
SELECT u.id, u.email, u.created_at, u.suspended_at, l.short_code, l.is_active, l.original_url
FROM users u LEFT JOIN urls l ON l.user_id = u.id
WHERE u.id = ANY('{IDS}'::bigint[])
ORDER BY u.id, l.id;
```

收到 `abuse-signals` 關於帳號的 email 時，改從帳號開始看：過去 24 小時內註冊的，或這段時間內有建立連結的，連結最多的排最前面。

```sql
SELECT u.id, u.email, u.created_at, count(l.id) AS links_24h
FROM users u LEFT JOIN urls l ON l.user_id = u.id AND l.created_at > now() - interval '24 hours'
WHERE u.created_at > now() - interval '24 hours' OR l.id IS NOT NULL
GROUP BY u.id
ORDER BY links_24h DESC, u.created_at DESC;
```

### 一次停權多個帳號

和上面的兩個步驟相同，只是改成一串 id。`'{IDS}'` 換成例如 `'{42,45}'`：引號和大括號都要留著。忘了換的話，PostgreSQL 會停在 `invalid input syntax for type bigint`，什麼都不會改。

**先在下架紀錄寫下來，每個帳號一行**，寫 **email**，節名寫〈停用帳號〉。不要寫 id：還原之後，新帳號可能拿到遺失的帳號用過的 id，之後再重放就會停錯人。

```sql
BEGIN;
UPDATE users SET suspended_at = COALESCE(suspended_at, now())
  WHERE id = ANY('{IDS}'::bigint[])
  RETURNING id, email, suspended_at;     -- 列數和 id 數一樣 → 繼續；其他情況 → ROLLBACK
UPDATE refresh_tokens SET revoked_at = now()
  WHERE user_id IN (SELECT id FROM users
                     WHERE id = ANY('{IDS}'::bigint[]) AND suspended_at IS NOT NULL)
    AND used_at IS NULL AND revoked_at IS NULL AND expires_at > now();   -- UPDATE n：他們還有效的登入數
COMMIT;
```

```bash
# VM，~/url-shortener；把 SQL 裡的 IDS 換掉
docker compose exec -T postgres sh -c 'psql -U "$POSTGRES_USER" -d "$POSTGRES_DB" -AtX -v ON_ERROR_STOP=1' > /tmp/disable-keys.txt <<'SQL'
WITH d AS (
  UPDATE urls SET is_active = false
   WHERE user_id IN (SELECT id FROM users
                      WHERE id = ANY('{IDS}'::bigint[]) AND suspended_at IS NOT NULL)
  RETURNING short_code, custom_alias
)
SELECT 'url:v2:' || short_code FROM d
UNION ALL
SELECT 'url:v2:' || custom_alias FROM d WHERE custom_alias IS NOT NULL;
SQL
wc -l < /tmp/disable-keys.txt     # 快取 key 數：所有帳號的連結，每條一個，有 alias 再多一個
xargs -r docker compose exec -T redis redis-cli DEL < /tmp/disable-keys.txt
curl -s -o /dev/null -w '%{http_code}\n' "https://url.sanzero.me/$(head -1 /tmp/disable-keys.txt | cut -d: -f3)"   # 410
```

這會停用清單上每個帳號的每一條連結。其中有帳號可能是被盜的，就從清單拿掉，單獨處理。

2026-12-29 演練過，用臨時的 PostgreSQL 和照真實格式寫的 log：從 alias 找到帳號，再找到同一個位址的三個帳號（從 `203.0.113.70` 註冊的、被拒絕的註冊都沒有列進來），三個都停權，連結和 token 一起處理；另一個帳號和匿名連結沒有變，`IDS` 沒換掉時什麼都沒改。同一天在本機的 stack 上從頭跑過：短碼 → 帳號 → 同一個位址的四個帳號（兩個註冊得比 log 那一行早，用時間找到）→ 四個都停權；連結在刪掉快取 key 之前仍是 `302`，刪掉之後是 `410`，登入得到 `403`。

### 解除停權

用在停錯的帳號。如果是密碼外洩，不要解除：拿到密碼的人又能登入，而現在還沒有重設密碼的功能（B-47）。

**先在下架紀錄寫一行**，寫法同上，註明這一節的名稱。還原時會重放這份紀錄，少了這一行，帳號會再被停權一次。

```bash
# VM
cd ~/url-shortener
docker compose exec postgres sh -c 'psql -U "$POSTGRES_USER" -d "$POSTGRES_DB"'
```

```sql
BEGIN;
UPDATE refresh_tokens SET revoked_at = now()
  WHERE user_id = (SELECT id FROM users
                    WHERE email = lower('EMAIL') AND suspended_at IS NOT NULL)
    AND used_at IS NULL AND revoked_at IS NULL AND expires_at > now();   -- 通常是 0
UPDATE users SET suspended_at = NULL
  WHERE email = lower('EMAIL') AND suspended_at IS NOT NULL
  RETURNING id, email;     -- 剛好一列 → COMMIT；其他情況 → ROLLBACK
COMMIT;
```

- 第一句 `UPDATE` 不是重複第 1 步：第 1 步執行時正在進行的換新，可能 commit 一張第 1 步沒看到的新 token。它在停權期間沒有用，現在卻又能用了。停權期間不會產生新的 token，所以這一次補得到。
- 使用者用原本的密碼重新登入。停權前發出的 access token，如果離發出還不到 15 分鐘（`jwt.expiration`），也會恢復有效。
- **他的連結仍然是停用的：** 資料庫沒有記錄是本人停用的，還是第 2 步停用的。

已在本機 stack 演練過（2026-12-25）：第 1 步之後，停權前發出的 access token、換新 token、錯誤的密碼都得到 `401`，正確的密碼得到 `403`，連結仍然回 `302`；第 2 步列出兩個 key，其中一個在快取裡，那條連結在 `DEL` 之前還是 `302`，之後變成 `410`。解除停權後，舊的 refresh token 仍然是 `401`，重新登入回 `200`，連結維持 `410`。另外在臨時的 PostgreSQL 上演練過：佔位字沒換、或帳號沒有被停權時，什麼都不會改；重跑第 1 步會保留第一次的時間；別的使用者的 token 和連結都沒動到；第 1 步之後才加入的 token，在解除停權時被作廢。

## 刪除帳號

有人來信要求刪除帳號時用。網站沒有讓使用者自己刪除的功能。`users` 那一列會留著，但裡面不再有任何看得出是誰的內容：刪掉那一列的話，他的連結會失去擁有者、照常轉址，而且和匿名連結分不出來（[停用帳號](#停用帳號)）。

| 資料 | 刪除之後 |
|---|---|
| Email、密碼雜湊 | 換成 `deleted-<id>` 和 `!`（任何密碼都比對不過）。同一個 email 可以重新註冊 |
| 連結 | 停用（`410`），目的地換成 `https://deleted.invalid/` |
| 短碼和 alias | 保留，別人才不能拿走已經印在某處的名稱 |
| 點擊紀錄（遮罩過的位址、User-Agent、時間） | 保留：記的是訪客，而且帳號沒了之後沒有人能打開統計 |
| nginx 的 log | 大約 30 天後消失（[Log](#log)） |
| 備份 | 大約 23 天後消失（第 4 步） |

**先確認提出要求的是本人。** Email 的寄件人很容易偽造。寄一封信到帳號的 email（開新信，不要直接回覆），對方從那個信箱回覆了才繼續。信裡說明：刪除之後無法復原，連結也會失效。

**再到密碼管理器的下架紀錄寫一行**：UTC 時間、email、帳號 id、這一節的名稱。備份過期之前都需要這個 email：還原會把帳號帶回來，重放時（[還原正式環境](#還原正式環境)第 6 步）要靠它再刪一次。

**1. 做完[停用帳號](#停用帳號)的兩個步驟。** 它們會結束他的登入、停用連結，並刪掉快取 key——快取裡也有目的地。

**2. 換掉個人資料。** 先改連結：email 一換掉，就再也找不到它們。先貼到 `RETURNING id, email;`，看過結果，再自己打 `COMMIT;`。整段一起貼的話，還沒看到結果就已經 commit，而被蓋掉的目的地只剩備份裡有。

```sql
BEGIN;
UPDATE urls SET original_url = 'https://deleted.invalid/'
  WHERE user_id = (SELECT id FROM users
                    WHERE email = lower('EMAIL') AND suspended_at IS NOT NULL);   -- UPDATE n：他所有的連結
UPDATE users SET email = 'deleted-' || id, password_hash = '!'
  WHERE email = lower('EMAIL') AND suspended_at IS NOT NULL
  RETURNING id, email;     -- 剛好一列，id 和第 1 步相同 → COMMIT；其他情況 → ROLLBACK
```

```sql
COMMIT;
```

對方也要求刪掉點擊紀錄的話，在同一個交易裡、兩個 `UPDATE` 之前跑這段：

```sql
DELETE FROM click_events
  WHERE url_id IN (SELECT id FROM urls
                    WHERE user_id = (SELECT id FROM users
                                      WHERE email = lower('EMAIL') AND suspended_at IS NOT NULL));
```

**3. 檢查。** 把 `ACCOUNT_ID` 換成第 2 步的 id：

```sql
SELECT count(*) FROM users WHERE email = lower('EMAIL');     -- 0
SELECT short_code, custom_alias, original_url, is_active FROM urls
  WHERE user_id = 'ACCOUNT_ID';     -- 每一列都是 https://deleted.invalid/ 和 f
```

再打開其中一個短碼，應該是 `410`。已刪除的帳號永遠不要解除停權。

**4. 等備份過期。** 刪除前的最後一份備份，大約 7 天後從主要備份消失（每天一份，留 7 份）。在那之前，每天複製到 vault 的複本裡都有它，而每份複本放 15 天才刪除：7 + 15 = 22 天，規則執行再加最多一天。少做一天備份，就多一天。回信告訴對方：帳號已刪除，備份中的資料會在 **30 天內**清除（實際約 23 天，多的是備份失敗時的緩衝）。過了之後，把下架紀錄裡的 email 換成 `deleted-<id>`，並刪掉往來的信件。

2026-12-31 在本機的 stack 上演練過：一個帳號，一條有 alias、已經在快取裡的連結。做完之後，短碼和 alias 都回 `410`，舊 email 不能登入（`401`），匯出整個資料庫只找得到 alias，沒有這個帳號的其他資料。刪除點擊紀錄那段，同一天在臨時的 PostgreSQL 上測過：只刪掉這個帳號的紀錄，沒有停權的帳號什麼都不會少。

## Log

```bash
docker compose logs nginx --tail 20     # access log：client IP、狀態碼、rid=<requestId>、cf_ray=<Cloudflare Ray ID>
docker compose logs app --tail 50       # 每行一個 JSON；用 requestId 搜尋
```

nginx 那一行的 `rid` 就是 app 回傳的 `X-Request-ID`，所以一個請求可以從 Cloudflare（Ray ID）一路追到 nginx，再追到 app。`rid=-` 表示 app 根本沒有回應。

**`docker compose logs` 只看得到現在正在跑的容器。** app 和 nginx 的 log 寫進 VM 的 journal（Docker 的 `journald` driver，B-50），容器重建後還在。要跨部署查，用：

```bash
# VM
journalctl CONTAINER_NAME=url_shortener_app -o cat --no-pager       # 到目前為止每一個 app 容器，從最舊的行開始
journalctl CONTAINER_NAME=url_shortener_nginx -o cat --no-pager --since '2026-12-30 08:00' --until '2026-12-30 09:00'   # VM 的時鐘是 UTC
```

其他容器各自最多保留 3 個 10 MB 的檔案，容器重建時就消失。

`ops/journald/url-shortener.conf` 限制的是整台 VM 的 journal，系統自己的 log 也算在內：

| 設定 | 效果 |
|---|---|
| `MaxRetentionSec=30day`、`MaxFileSec=1day` | 每一行留 29 到 30 天就刪掉。nginx 的 log 有每個訪客的完整位址，屬於個資。刪除以整個檔案為單位，看的是檔案裡最舊的一行：`MaxFileSec` 用預設的一個月的話，最近的行會跟著舊的一起消失 |
| `SystemMaxUse=2G` | 滿了就從最舊的檔案開始刪，不管是誰寫的。平均每天 6 萬行以內能留滿 30 天（每行約 1.2 KB，實測） |
| `RateLimitIntervalSec=0` | 不限制寫入速率。所有容器都算在 `docker.service` 名下、共用一份額度：nginx 被大量請求打的時候，journald 會連 app 的行也一起丟掉，而且不報錯 |
| `Storage=persistent` | journal 寫在硬碟上，重開機後還在 |
| `ForwardToSyslog=no` | Ubuntu 預設是 `yes`，會把每一行（包含 client 位址）再抄進 `/var/log/syslog`，上面的大小和期限都管不到。系統自己的 log 現在也只在 journal 裡：用 `journalctl` 查，不要看 `/var/log/syslog` 或 `auth.log` |

部署之前不用再存任何 log。

**refresh token 重複使用（一張用過的 token 又出現，那次登入被整個作廢）。** nginx 把每一次失敗的換新都記成同樣的 `401`；app 只在「用過的 token 又被拿出來、整個 family 被作廢」時寫一行 WARN——可能是 token 被偷，也可能是 client 重送。過期或不存在的 token、沒帶 refresh cookie 的請求、沒帶 `X-CSRF-Protection` header 的請求都不寫 log，所以 `rid` 在 app 找不到對應行的 `401`，就是這四種之一。

```bash
# journal 裡還留著的、每一次被作廢的登入
journalctl CONTAINER_NAME=url_shortener_app -o cat --no-pager | grep 'reuse detected' | jq -c '{time: ."@timestamp", requestId, familyId, familyUserId, userId}'

# 從 nginx 的一行 401 追到 app：複製它的 rid=…，再
journalctl CONTAINER_NAME=url_shortener_nginx -o cat --no-pager | grep 'POST /api/auth/refresh .* 401 '
journalctl CONTAINER_NAME=url_shortener_app -o cat --no-pager | grep '<rid>'
```

`familyId` 指出是哪一次登入（`SELECT * FROM refresh_tokens WHERE family_id = '…'`），`familyUserId` 是那次登入所屬的帳號。`userId` 只在請求同時帶了有效的 access token 時才出現，而且它是**呼叫的人**：和 `familyUserId` 不同，代表有人用自己的帳號登入著，同時重放了另一個帳號的 token。這一行從不包含 token 或它的 hash。能查的範圍只到 journal 裡還留著的：更早的回報沒辦法查。

## 目前的缺口

- **還原正式環境只演練過一次：** 2026-11-30，在一台全新的 VM 上，只用密碼管理器和 `main`：RTO 62 分鐘。下一次在 6–12 個月內，或者還原步驟改過之後。
- **監控的盲點：** `/readyz` 不檢查 Redis；原站憑證的到期日沒辦法從外面檢查。沒有 metrics 和 dashboard（B-20）。
- **保留策略很簡單：** 7 份每天的完整備份，加上 14 天的 vault 副本；更舊的都沒有（沒有每週、每月的分層）。
- **手動部署：** 開一個改 `docker-compose.versions.yaml` 的 pull request，再手動 `scp` 和 `up`（B-15）。
- **只有一個 instance：** 每次部署、重開機都會短暫中斷；限流額度存在記憶體裡（B-02）。
- **建立時不檢查目的地：** 有害的連結在下一次 `flagged-links` 執行找到它之前都能用，最多 30 分鐘；Google 還沒列出的話會更久（B-11）。任何人都能建立連結。不用帳號的（P5-07）最多存活 24 小時，受每個位址的上限（一天 29 條）和全站額度（任何 24 小時 120 條）限制。有帳號的（B-46 起開放註冊）可以一直有效，每個帳號一天 10 條，全站一天約 50 個新帳號。被檢舉的連結靠人工下架（[下架一條連結](#下架一條連結)）。
- **log 只存在 VM 上：** VM 整台不見時，log 也會不見（B-51）。app 和 nginx 的行最多留 30 天（[Log](#log)）；其他容器的 log 會跟著容器消失。
- **大量請求可以把 log 擠掉：** journal 有大小上限，而 nginx 連被它或 app 拒絕的請求也會記一行。每秒約 500 個請求時，2 GB 大約一小時就會寫滿（計算值，不是實測）：更早的註冊、建立連結的紀錄就追不到了。B-50 決定接受這一點。
- **沒有管理工具：** 下架別人的連結、把帳號停權，都要手動下 SQL——[下架一條連結](#下架一條連結)、[停用帳號](#停用帳號)。
