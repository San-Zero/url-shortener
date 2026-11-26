# 部署手冊

[English](deploy.md) | **繁體中文**

線上服務 **<https://url.sanzero.me>** 是怎麼建置、部署和維運的。每個決定的理由寫在學習筆記 [`docs/learning/P4-06-cloud-vm-deployment.md`](learning/P4-06-cloud-vm-deployment.md)（部署）和 [`docs/learning/B-16-backups-and-monitoring.md`](learning/B-16-backups-and-monitoring.md)（備份、還原、監控）。

## 架構

```mermaid
flowchart LR
    user(["Browser / curl"])
    cf["Cloudflare edge<br/>TLS for browsers · DDoS protection<br/>Always Use HTTPS (301)"]
    user -- "HTTPS" --> cf

    subgraph aws["AWS ap-southeast-2 · EC2 t4g.small (ARM, 2 GB) · Elastic IP 15.134.22.31"]
        sg{{"Security group<br/>443 ← Cloudflare prefix list<br/>22 ← admin IP only"}}
        nginx["nginx<br/>TLS with Cloudflare Origin CA<br/>realip · sets X-Forwarded-For/Proto"]
        app["Spring Boot app<br/>image pinned by IMAGE_TAG + IMAGE_DIGEST"]
        pg[("PostgreSQL 16 + pgBackRest<br/>image pinned by POSTGRES_IMAGE_TAG + _DIGEST")]
        redis[("Redis 7")]
        timers["systemd timers<br/>backup 20:00 UTC · health every 30 min"]
        sg --> nginx -- "HTTP :8080" --> app
        app --> pg
        app --> redis
    end

    cf -- "HTTPS :443<br/>Full (strict)" --> sg

    gha["GitHub Actions<br/>ubuntu-24.04-arm"]
    ghcr[("GHCR<br/>url-shortener · url-shortener-postgres")]
    gha -- "push sha-&lt;short sha&gt;, latest" --> ghcr
    ghcr -. "docker pull" .-> app

    repo[("R2 url-shortener-backup<br/>pgBackRest repo, encrypted")]
    vault[("R2 url-shortener-vault<br/>copies · bucket lock 14 days")]
    pg -- "WAL at least hourly<br/>full backup daily" --> repo
    repo -. "rclone copy after each backup" .-> vault

    hc["Healthchecks.io<br/>daily-backup · vm-health"]
    ur["UptimeRobot<br/>HEAD /readyz every 5 min"]
    timers -- "pings" --> hc
    ur --> cf
```

| 層 | 做什麼 | 設定在哪裡 |
|---|---|---|
| Cloudflare | DNS `url` → A `15.134.22.31`，開橘色雲（proxied）；SSL/TLS 模式 **Full (strict)**（整個網域共用）；Always Use HTTPS | Cloudflare 後台，網域 `sanzero.me` |
| Security group | 443 只接受 prefix list `cloudflare-ipv4`（`pl-051a9337dff8b52a4`，目前 15 筆、上限 20）；22 只接受管理者的 IP | AWS 主控台 → EC2 → Security Groups |
| nginx | 處理 TLS（`url.sanzero.me` 的 Origin CA 憑證，效期到 2041 年）；只有連線來自 Cloudflare 的 IP 範圍時才相信 `CF-Connecting-IP`；自己寫入 `X-Forwarded-For` 和 `X-Forwarded-Proto`，不轉傳 client 送來的 | `docker/nginx/default.conf`、`docker/nginx/cloudflare-realip.conf`、`docker/nginx/tls.conf` |
| app | 只相信私有網段送來的 `X-Forwarded-*`（`server.forward-headers-strategy: native`）；不對外發布 port | `application.yaml`（打包在 image 裡） |
| Compose | 正式環境 override：依 tag 使用 GHCR 的 image、不 build、PostgreSQL／Redis 不發布 port、發布 443、log 輪替、WAL 封存 | `docker-compose.yaml` ＋ `docker-compose.prod.yaml` |
| 備份 | PostgreSQL image 裡的 pgBackRest：WAL 至少每小時封存一次、每天一次完整備份、保留 7 份，加密後上傳到 R2 `url-shortener-backup`；每次備份完再複製到上鎖的 R2 `url-shortener-vault` | `docker/postgres/Dockerfile`、`docker-compose.prod.yaml`、`ops/backup/`、Cloudflare 後台 → R2 |
| 監控 | UptimeRobot 從外面檢查 `/readyz`；VM 向 Healthchecks.io 報到，回報失敗或沒報到就告警 | UptimeRobot、Healthchecks.io 後台，`ops/backup/` |

## VM

- **機器：** `i-0d491974fed9c3c9f`（`url-shortener`），Ubuntu 24.04 LTS（arm64），20 GiB gp3，CPU credit 設 **Standard**（不會產生超額費用），IMDSv2 required，沒有 IAM role。
- **帳號：** AWS 新版帳號（AWS (new)）。區域（雪梨）依聯絡地址的國家自動指定，要改只能啟用 advanced features，而那是不能復原的。目前是 Free plan。
- **SSH：** `ssh -i ~/.ssh/url-shortener-aws ubuntu@15.134.22.31`。如果突然連不上（逾時），多半是管理者家裡的 IP 變了，去更新 port 22 那條規則。
- **VM 上的檔案**（`~/url-shortener/`，用 `scp` 複製，不是 git checkout）：

```
~/url-shortener/
├── docker-compose.yaml
├── docker-compose.prod.yaml
├── .env                     # 只存在 VM 上，-rw-------；絕不從筆電複製
├── deploy-history.log       # 只存在 VM 上；每次部署一行：時間、tag 和 digest（退版時讀它）
├── docker/
│   └── nginx/
│       ├── default.conf
│       ├── cloudflare-realip.conf
│       ├── tls.conf
│       └── certs/           # 只存在 VM 上，drwx------：origin.pem、origin.key
└── ops/
    └── backup/
        ├── daily-backup.sh                       # pgBackRest 完整備份，接著複製到 vault
        ├── vm-health.sh                          # 檢查 WAL 封存和磁碟
        ├── url-shortener-backup.service / .timer
        └── url-shortener-health.service / .timer
```

這個目錄以外還有：`/etc/systemd/system/` 裡那四個 unit 檔的副本，以及 `/etc/url-shortener/healthchecks.env`（root，`-rw-------`：Healthchecks.io 的 ping URL，`HC_DAILY_BACKUP_URL` 和 `HC_VM_HEALTH_URL`）。

VM 上的 `.env`：

| 變數 | 意義 |
|---|---|
| `COMPOSE_FILE=docker-compose.yaml:docker-compose.prod.yaml` | 直接下 `docker compose …` 就會讀兩個檔案 |
| `IMAGE_TAG=sha-…` | 目前部署的 commit，給人看的：compose 照 `IMAGE_DIGEST` 拉 image，tag 會被忽略。沒設的話 compose 會拒絕啟動 |
| `IMAGE_DIGEST=sha256:…` | image 本身。和 tag 一起從 `image` 那次執行的 Summary（*Deploy values*）複製。GHCR 的 tag 可以被重新推送（重跑 job、帳號被盜），digest 不行 |
| `DB_NAME`、`DB_USER`、`DB_PASSWORD` | 在 VM 上產生（`openssl rand -base64 24`） |
| `JWT_SECRET` | 在 VM 上產生（`openssl rand -base64 32`）；和其他環境都不一樣，所以 token 不能跨環境使用 |
| `POSTGRES_IMAGE_TAG=sha-…` | PostgreSQL 的 image（`url-shortener-postgres`）。只有 `docker/postgres/` 改了才會重新 build，所以它和 `IMAGE_TAG` 各自變動 |
| `POSTGRES_IMAGE_DIGEST=sha256:…` | PostgreSQL image 本身，從 `Postgres image` 那次執行的 Summary 複製。規則和 `IMAGE_DIGEST` 相同 |
| `R2_ENDPOINT` | `<帳號 ID>.r2.cloudflarestorage.com`，**不含** `https://`：pgBackRest 要的是主機名稱；rclone 需要的 `https://` 由 compose 補上 |
| `BACKUP_R2_ACCESS_KEY_ID`、`BACKUP_R2_SECRET_ACCESS_KEY` | R2 token，只能存取 `url-shortener-backup`（Object Read & Write），不設到期。pgBackRest 和讀取 repo 的 rclone 共用 |
| `BACKUP_CIPHER_PASS` | 加密所有備份的 passphrase。密碼管理器裡也有一份：沒有它，任何備份都讀不出來 |
| `VAULT_R2_ACCESS_KEY_ID`、`VAULT_R2_SECRET_ACCESS_KEY` | R2 token，只能存取 `url-shortener-vault`（Object Read & Write），不設到期 |

compose 執行任何指令之前都會先讀完整個檔案，所以 `.env` 少了一個 `${VAR:?}` 用到的變數，連 `docker compose ps` 都會停下來：**先**把新變數加進 `.env`，**再**複製用到它的 compose 檔。

註冊開關不在 `.env` 裡：`docker-compose.prod.yaml` 寫死了 `APP_REGISTRATION_ENABLED: "false"`，所以不管 VM 的 `.env` 寫什麼，註冊都是關的（app 自己的預設也是關）。要暫時重新開放，就改那一行、`scp` 上去，再跑 `docker compose up -d --wait`。改之前先看 B-17：能註冊的人就能在這個網域上建立轉址。

## 部署新版

1. 把改動 merge 進 `main`。CI 會跑 `test` 和 `smoke`（對一套全新的 Compose stack 跑 `scripts/smoke.sh`），兩個都通過，`image` 才會在 ARM 機器上 build，推送 `ghcr.io/san-zero/url-shortener:sha-<merge commit 的前 7 碼>` 和 `latest`。
2. 確認 `image` job 是綠的。打開那次執行的 **Summary**，*Deploy values* 會列出 `IMAGE_TAG=…` 和 `IMAGE_DIGEST=…`，兩行都從這裡複製。不要事後再用 tag 去查 digest：tag 如果被重新推送過，查到的就是另一個 image。
3. 在 VM 上：

```bash
cd ~/url-shortener
sed -i -e 's/^IMAGE_TAG=.*/IMAGE_TAG=sha-NEWSHA/' \
       -e 's/^IMAGE_DIGEST=.*/IMAGE_DIGEST=sha256:NEWDIGEST/' .env   # 兩個都從 Summary 複製；不要寫 latest
docker compose pull app
docker compose up -d --wait                            # 只會重建 app（約 20–30 秒中斷）
```

4. 從外面驗收。要真的打一次 redirect，不能只看 health（Redis 主機設錯時，app 照樣顯示 healthy）：

```bash
curl -sS https://url.sanzero.me/readyz                                    # {"status":"UP"}
curl -s -o /dev/null -w '%{http_code}\n' https://url.sanzero.me/hello     # 302
curl -s -o /dev/null -w '%{http_code}\n' -X POST https://url.sanzero.me/api/auth/register \
  -H 'Content-Type: application/json' -d '{"email":"deploy-check@example.com","password":"password123"}'   # 403
```

要用 GET，不要用 `curl -I`：安全規則對短碼只放行 GET，HEAD 請求會拿到 `401`（B-18）。如果註冊那條回 `201`，代表註冊是開著的，而且剛剛建立了一個帳號——先查出原因，再到 psql 刪掉它（怎麼連線見[下架一條連結](#下架一條連結)）：`DELETE FROM users WHERE email = 'deploy-check@example.com';`。

這幾條只檢查 CI 看不到的部分：Cloudflare、origin 憑證、正式環境的 override 和 VM。完整的主要流程已經在 CI 對這個 commit 跑過（`image` 會等 `smoke`），而且不能在這裡跑：正式環境關閉了註冊，`scripts/smoke.sh` 會停在第 1 步、回 `403`；就算註冊開著，每跑一次也會在正式資料庫留下一個帳號和一條連結。

5. 記下現在跑的是哪一版，退版時會讀它：

```bash
{ date -u +%FT%TZ; grep -E '^(POSTGRES_)?IMAGE_(TAG|DIGEST)=' .env; } | paste -sd' ' >> deploy-history.log
```

每次部署都會短暫中斷：只有一個 app，而且是原地重建。

## 退回上一版

在 `deploy-history.log` 裡找最新一行、`IMAGE_TAG` 不是要退掉的那一版的紀錄（部署失敗、沒跑到第 5 步的版本不會留下紀錄），把它的 `IMAGE_TAG` 和 `IMAGE_DIGEST` 抄回 `.env`，跑第 3 步的 `pull` 和 `up` 兩行，再跑第 4 步。因為是照 digest 拉，拿到的一定是之前跑過的那個 image，就算它的 tag 被重新推送過也一樣。舊的 image 還在 GHCR 上（通常 VM 上也還留著：`docker image ls --digests ghcr.io/san-zero/url-shortener`）；如果它已經從 GHCR 刪掉，pull 會失敗，而不是拉到別的東西。退版**無法還原已經跑過的 Flyway migration**：migration 只能往後加，所以帶有 schema 變更的版本出問題時，要用新的修正版往前修，不能靠退版。

## 改了 nginx、compose 或 ops 檔

這些檔案不在 image 裡。在 repo 改完之後：

```bash
# 筆電，repo 根目錄
scp -i ~/.ssh/url-shortener-aws docker-compose.yaml docker-compose.prod.yaml ubuntu@15.134.22.31:~/url-shortener/
scp -i ~/.ssh/url-shortener-aws docker/nginx/*.conf ubuntu@15.134.22.31:~/url-shortener/docker/nginx/
scp -i ~/.ssh/url-shortener-aws ops/backup/* ubuntu@15.134.22.31:~/url-shortener/ops/backup/
```

```bash
# VM
cd ~/url-shortener
docker compose run --rm --no-deps nginx nginx -t   # 開一個臨時容器檢查新檔案，不動到正在跑的那個
docker compose up -d --force-recreate nginx
```

用 `run` 檢查，不要用 `exec`：正在跑的容器可能還看到舊檔案。用重建（`--force-recreate`），不要用 `restart` 或 `nginx -s reload`：檔案被編輯器或複製工具換掉之後，單一檔案的掛載會一直指向舊檔案。

unit 檔改了之後，要複製過去並重新載入才會生效：

```bash
# VM
cd ~/url-shortener/ops/backup
systemd-analyze verify ./url-shortener-*.service ./url-shortener-*.timer
sudo cp url-shortener-*.service url-shortener-*.timer /etc/systemd/system/
sudo systemctl daemon-reload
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
docker compose run --rm -T vault-copy lsd vault:url-shortener-vault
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
| 正式環境的資料沒了：volume 或整台 VM 消失 | 把正式環境本身還原到最新的時間點（步驟見下方，**還沒演練過**） |

每次還原都要遵守：

- **只用密碼管理器裡的東西：** restore token（兩個 bucket 都只能讀、不設到期、絕不放到 VM 上）和 passphrase。VM 消失時，你手上就只有這些。
- **用正式環境的 image**（`POSTGRES_IMAGE_TAG`＋`POSTGRES_IMAGE_DIGEST`：`deploy-history.log` 的最後一行；VM 不見時，看 build 它的那次 `Postgres image` 執行的 Summary）。實體備份不能跨 CPU 架構或 glibc 版本（collation）：筆電是 amd64。
- **旁邊的臨時容器不能封存 WAL：** 不能帶 `archive_mode` 或 `archive_command`。promote 之後，它就是同一個資料庫的另一條 timeline；它的 WAL 一旦進了 repository，之後的還原會跟著它走（`recovery_target_timeline = latest`）。唯讀的 token 是第二道防線。
- **還原正式環境之後、重新開放之前，先把短碼序列往前推。** 還原點之後發出去的短碼已經流傳在外；不推的話，同樣的短碼會再發一次，舊連結會悄悄轉到新的目的地。還原到「最新」也一樣要推：最後最多一小時的 WAL 可能還沒封存。那段時間建立的自訂 alias 沒辦法用這個方法保護。

```sql
SELECT setval('urls_id_seq', (SELECT last_value FROM urls_id_seq) + 10000);
```

### 還原到旁邊的臨時容器

2026-11-08 演練過（B-16）：先建立一個命名的還原點，接著點三次，還原出來的點擊數正好是點擊之前的數字。

```bash
# VM。值都從密碼管理器拿；/dev/shm 在記憶體裡，重開機就消失
nano /dev/shm/restore.env && chmod 600 /dev/shm/restore.env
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
IMG=ghcr.io/san-zero/url-shortener-postgres:sha-…@sha256:…   # 正式環境的 tag@digest；docker 照 digest 拉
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

### 還原正式環境（步驟大綱，還沒演練過）

1. 照 [VM](#vm) 那一節準備新機器：Docker、`docker login ghcr.io`、compose 和 `ops/` 的檔案、新的 `.env`。`DB_PASSWORD` 只存在已經消失的 `.env` 裡，所以要產生新的；新的 `JWT_SECRET` 會讓所有人都被登出。
2. 在 PostgreSQL 第一次啟動之前，還原到 compose 的 volume `url-shortener_postgres_data`，`PGBACKREST_PG1_PATH=/var/lib/postgresql/data/pgdata`（compose 的 `PGDATA`），不加 `--type`（還原到最新）。
3. `docker compose up -d --wait postgres`，再把還原出來的 role 密碼改成新的 `DB_PASSWORD`（透過本機 socket 執行 `ALTER ROLE … PASSWORD …`）。
4. 推進 `urls_id_seq`，然後 `docker compose up -d --wait`。
5. `pgbackrest check`、手動備份一次、安裝並啟用 timer。

## 更新 PostgreSQL 的 image

有更新的 `16.x-trixie` tag、而且已經發布滿 7 天（`cooldown`）時，Dependabot 會在週一開一個 pull request。大版本更新刻意忽略：PostgreSQL 17 打不開 16 的資料目錄，那種升級（`pg_upgrade` 或 dump 再 restore）是另一個專案。

1. 合併。`Postgres image` workflow 只在 `docker/postgres/**` 或它自己的檔案改動時才會執行（也可以手動觸發：`workflow_dispatch`），推送 `ghcr.io/san-zero/url-shortener-postgres:sha-<merge commit 的前 7 碼>`。從那次執行的 Summary 複製 *Deploy values* 的兩行。
2. 在 VM 上：

```bash
cd ~/url-shortener
sudo systemctl start url-shortener-backup.service                      # 先做一份新的備份
sed -i -e 's/^POSTGRES_IMAGE_TAG=.*/POSTGRES_IMAGE_TAG=sha-NEWSHA/' \
       -e 's/^POSTGRES_IMAGE_DIGEST=.*/POSTGRES_IMAGE_DIGEST=sha256:NEWDIGEST/' .env
docker compose pull postgres
docker compose up -d --wait postgres                                   # 重啟 PostgreSQL：幾秒鐘的錯誤
docker compose exec -u postgres postgres pgbackrest check
{ date -u +%FT%TZ; grep -E '^(POSTGRES_)?IMAGE_(TAG|DIGEST)=' .env; } | paste -sd' ' >> deploy-history.log
```

如果 base image 換成新版的 Debian，glibc 跟著換，collation 版本也會變：PostgreSQL 會警告 `collation version mismatch`。這時要在每個資料庫執行 `REINDEX DATABASE …`，再執行 `ALTER DATABASE … REFRESH COLLATION VERSION`（筆電從 Debian 12 換到 13、glibc 2.36 → 2.41 時遇過）。處理完之前，文字欄位上的索引（不能重複的短碼、alias、email）可能查出錯誤的結果。

## 監控和告警

| 檢查 | 工具 | 什麼時候告警 |
|---|---|---|
| `url-shortener readyz` | UptimeRobot：每 5 分鐘從外面送 `HEAD /readyz` | 網站沒有回應：Cloudflare、VM、nginx、app 或 PostgreSQL 出了問題。用一個指向不存在主機的 monitor 測過：建立後約 5 分鐘收到 email；真正的故障可能要 5–10 分鐘 |
| `daily-backup` | Healthchecks.io：cron `0 20 * * *` UTC，grace 2 小時 | 備份腳本回報 `/fail`、開始了卻沒結束，或根本沒報到（timer 停了、VM 掛了） |
| `vm-health` | Healthchecks.io：每 30 分鐘，grace 15 分鐘 | WAL 封存正在失敗（`pg_stat_archiver` 的 `last_failed_time` 比 `last_archived_time` 新）、`/` 用量達 80%，或沒報到 |

- **封存要直接檢查，不能靠磁碟用量間接發現：** queue-max 是 4 GiB，磁碟還有大約 15 GB，封存壞掉時磁碟永遠不會滿，WAL 只會被悄悄丟掉。
- UptimeRobot 免費方案送的是 `HEAD`。`/readyz` 對 HEAD 回 `200`；短碼對 HEAD 回 `401`（B-18）。
- **ping URL 是密鑰：** 拿到的人可以替你回報「一切正常」。它們放在 `/etc/url-shortener/healthchecks.env`，透過 `EnvironmentFile=` 傳給腳本。變數名稱只能有英文字母、數字和 `_`：systemd 遇到不合法的那一行會跳過，並把**整行連同 URL** 寫進 log。URL 外洩時，刪掉那個 check 重新建立。
- Healthchecks.io 本身出問題，不會擋住備份（`/start` 的 ping 加了 `|| true`）。

不弄壞任何東西、測試一次告警：

```bash
sudo systemd-run --wait --uid=ubuntu \
  -p EnvironmentFile=/etc/url-shortener/healthchecks.env \
  -E DISK_ALERT_PERCENT=1 \
  /home/ubuntu/url-shortener/ops/backup/vm-health.sh      # vm-health 變紅，收到 email
sudo systemctl start url-shortener-health.service         # 恢復綠色
```

沒有涵蓋到的：Redis（`/readyz` 不檢查它），以及原站憑證的到期日（外部檢查看到的是 Cloudflare 的憑證，不是我們的）。

## Cloudflare 的 IP 範圍（有兩份）

Cloudflare 的 IP 範圍存在兩個地方，改的時候要一起改：

1. `docker/nginx/cloudflare-realip.conf`：nginx 相信誰說的 client IP。用檔頭註解裡的指令重新產生。
2. AWS 的 prefix list `cloudflare-ipv4`：誰能連 443。在 CloudShell（雪梨區域）：

```bash
aws ec2 get-managed-prefix-list-entries --prefix-list-id pl-051a9337dff8b52a4 --query 'Entries[].Cidr'
# 新增或移除：aws ec2 modify-managed-prefix-list --prefix-list-id … --current-version N --add-entries Cidr=… / --remove-entries Cidr=…
```

少了一段範圍不會變成漏洞：經過那段範圍的請求，不是被 security group 擋掉，就是被當成 Cloudflare 的 IP（共用同一份限流額度）。prefix list 裡沒有 IPv6 範圍，因為 VM 沒有 IPv6 位址。

## 到期日

| 項目 | 到期 | 過期會怎樣 |
|---|---|---|
| GHCR 拉 image 用的 token（classic PAT，只有 `read:packages`） | 約 2027-05-07 | `docker compose pull` 失敗；已經在跑的容器不受影響。建一把新的 token，重新 `docker login ghcr.io` |
| Cloudflare Origin CA 憑證 | 2041-11-03 | Cloudflare 回 526。私鑰外洩時到 SSL/TLS → Origin Server 撤銷並重發 |
| AWS Free plan | 註冊後約 6 個月，或額度用完時 | 沒有升級成 Paid plan 的話，帳號會被關閉 |
| R2 token：backup、vault、restore（唯讀） | 不會到期，刻意這樣設 | backup token 過期會讓 WAL 封存停擺（`vm-health` 會告警）。手動輪替：新 token → `.env` → `docker compose up -d --wait postgres` |
| Healthchecks.io 的 ping URL | 不會到期 | URL 外洩時重新建立那個 check |

## 下架一條連結

沒有管理員 API：只有連結的擁有者能停用它。要下架別人的連結（例如收到釣魚檢舉），要在資料庫停用它，**而且**刪掉它的快取 key。已經被快取的連結，就算資料列停用了，也會繼續轉址，直到快取過期（最多 12 小時）。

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

## 停用帳號

沒有管理員 API，也還沒有「停權」狀態（B-25）。要封鎖一個帳號（例如有人在大量建立釣魚連結），先鎖住帳號並作廢他的 refresh token，再停用他所有的連結，等他手上最後一顆 access token 過期後，這兩件事都再做一次。**不要 `DELETE` 帳號那一列：** `urls.user_id` 是 `ON DELETE SET NULL`，他的連結會失去擁有者——照常轉址，而且再也查不出是誰建的。

**1. 鎖住帳號，並作廢他的 refresh token。** 把密碼 hash 換成一段說明。它看起來不像 BCrypt，所以每次登入都會失敗（app 會記一行 `Encoded password does not look like BCrypt`），這一列也記下了何時、為什麼被封鎖。refresh token 不需要密碼就能換到新的 token，所以在同一個交易裡把它們作廢。記下現在的時間：第 3 步從這裡開始算。

```bash
# VM
cd ~/url-shortener
docker compose exec postgres sh -c 'psql -U "$POSTGRES_USER" -d "$POSTGRES_DB"'
```

```sql
BEGIN;
UPDATE users SET password_hash = '!disabled YYYY-MM-DD 原因'   -- 開頭的 '!disabled' 要留著：第 2、3 步會檢查它
  WHERE email = lower('EMAIL')
  RETURNING id, email;     -- 剛好一列 → 繼續；其他情況 → ROLLBACK
UPDATE refresh_tokens SET revoked_at = now()
  WHERE user_id = (SELECT id FROM users
                    WHERE email = lower('EMAIL') AND password_hash LIKE '!disabled%')
    AND revoked_at IS NULL;    -- UPDATE n：他還有效的 token 數；0 也正常（7 天內沒登入過）
COMMIT;
```

他的 refresh token 立刻失效。鎖住之前發出的 access token 最多還能用 15 分鐘（`jwt.expiration`），因為驗證只看簽章和到期時間。帳號也還在，所以 access token 過期前他還能建立連結。

**2. 停用他所有的連結，刪掉快取 key。** 和下架單一連結一樣：已經被快取的連結會繼續轉址，直到快取過期。`UPDATE` 只會動到第 1 步鎖住的帳號，所以 email 打錯、或跳過了第 1 步，什麼都不會改，印出 `0`。佔位字要留在引號裡：沒加引號、又剛好和欄位同名的佔位字（`WHERE user_id = USER_ID`）會變成「欄位等於自己」，每一列都符合——演練時它停用了所有人的連結。所以這一步用加了引號的 email 找帳號，不用 id。

```bash
# VM，~/url-shortener；把 SQL 裡的 EMAIL 換掉
docker compose exec -T postgres sh -c 'psql -U "$POSTGRES_USER" -d "$POSTGRES_DB" -AtX -v ON_ERROR_STOP=1' > /tmp/disable-keys.txt <<'SQL'
WITH d AS (
  UPDATE urls SET is_active = false
   WHERE user_id = (SELECT id FROM users
                     WHERE email = lower('EMAIL') AND password_hash LIKE '!disabled%')
  RETURNING short_code, custom_alias
)
SELECT 'url:v2:' || short_code FROM d
UNION ALL
SELECT 'url:v2:' || custom_alias FROM d WHERE custom_alias IS NOT NULL;
SQL
wc -l < /tmp/disable-keys.txt     # 快取 key 數：每條連結一個，有 alias 再多一個；0 → 檢查 email 和第 1 步
xargs -r docker compose exec -T redis redis-cli DEL < /tmp/disable-keys.txt     # 其中有幾個真的在快取裡
curl -s -o /dev/null -w '%{http_code}\n' "https://url.sanzero.me/$(head -1 /tmp/disable-keys.txt | cut -d: -f3)"   # 410
```

它涵蓋這個帳號的每一條連結（包括已經停用的），所以重跑沒有副作用。

**3. 第 1 步滿 15 分鐘後，再跑一次第 2 步，並單獨再跑一次第 1 步裡 `refresh_tokens` 的那句 `UPDATE`。** 第 2 步會掃到他用「鎖住之前拿到的 access token」建立的連結。那句 `UPDATE` 則是補抓第 1 步執行時正在進行的換新：它可能在 `UPDATE` 讀過這張表之後，才 commit 一張新的 token。這次應該印出 `UPDATE 0`。之後這個帳號什麼都做不了：不能登入，refresh token 都已作廢，手上的 access token 也全部過期了。

B-25 加入停權狀態之後，第 1 步會換成設定停權。

已經在臨時的 PostgreSQL＋Redis 演練過：第 2 步停用了被鎖帳號的連結（其中一條有 alias）並刪掉它們的 key，另一個使用者的連結和 key 都沒動到；帳號沒鎖、或佔位字沒換時都印出 `0`；第二次執行掃到了第一次之後才新增的連結。也在本機 stack 演練過（2026-11-18）：第 1 步之後登入回 `401`，app 記下了 BCrypt 的警告；第一次跑第 2 步找到 3 個 key（兩條連結＋一個 alias）、刪掉 3 個，三個 code 都回 `410`；之後用鎖住前拿到的 token 建的連結回 `302`，直到第二次執行（4 個 key、刪掉 1 個）後變成 `410`。作廢 refresh token 的部分在臨時的 Compose stack 演練過（2026-11-26）：一個登入過兩次的帳號，第 1 步印出 `UPDATE 2`；之後它的兩個 refresh token 都回 `401`，另一個使用者的仍回 `200`，登入也回 `401`；佔位字沒換、以及第 3 步重跑，都印出 `UPDATE 0`。

## Log

```bash
docker compose logs nginx --tail 20     # access log：client IP、狀態碼、rid=<requestId>、cf_ray=<Cloudflare Ray ID>
docker compose logs app --tail 50       # 每行一個 JSON；用 requestId 搜尋
```

nginx 那一行的 `rid` 就是 app 回傳的 `X-Request-ID`，所以一個請求可以從 Cloudflare（Ray ID）一路追到 nginx，再追到 app。`rid=-` 表示 app 根本沒有回應。每個容器最多保留 3 個 10 MB 的 log 檔。

## 目前的缺口

- **還沒演練過還原正式環境：** B-16 的演練是還原到同一台 VM 上的臨時容器。在一台全新的機器上、只靠密碼管理器還原（也就是真正的災難情況）還沒練過（計畫每 6–12 個月一次）。
- **監控的盲點：** `/readyz` 不檢查 Redis；原站憑證的到期日沒辦法從外面檢查。沒有 metrics 和 dashboard（B-20）。
- **保留策略很簡單：** 7 份每天的完整備份，加上 14 天的 vault 副本；更舊的都沒有（沒有每週、每月的分層）。
- **手動部署：** 要手動改 tag、手動 `scp`（B-15）。
- **只有一個 instance：** 每次部署、重開機都會短暫中斷；限流額度存在記憶體裡（B-02）。
- **目的地沒有檢查：** 連結不會拿去查威脅情資（B-11）。註冊暫時關閉，所以目前只有管理者自己的帳號能建立連結。
- **沒有管理工具：** 下架別人的連結、封鎖帳號都只能手動操作——[下架一條連結](#下架一條連結)、[停用帳號](#停用帳號)。還沒有停權狀態（B-25）。
