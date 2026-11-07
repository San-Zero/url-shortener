# 部署手冊

[English](deploy.md) | **繁體中文**

線上服務 **<https://url.sanzero.me>** 是怎麼建置、部署和維運的。每個決定的理由寫在學習筆記 [`docs/learning/P4-06-cloud-vm-deployment.md`](learning/P4-06-cloud-vm-deployment.md)。

## 架構

```mermaid
flowchart LR
    user(["Browser / curl"])
    cf["Cloudflare edge<br/>TLS for browsers · DDoS protection<br/>Always Use HTTPS (301)"]
    user -- "HTTPS" --> cf

    subgraph aws["AWS ap-southeast-2 · EC2 t4g.small (ARM, 2 GB) · Elastic IP 15.134.22.31"]
        sg{{"Security group<br/>443 ← Cloudflare prefix list<br/>22 ← admin IP only"}}
        nginx["nginx<br/>TLS with Cloudflare Origin CA<br/>realip · sets X-Forwarded-For/Proto"]
        app["Spring Boot app<br/>image pinned by IMAGE_TAG"]
        pg[("PostgreSQL 16")]
        redis[("Redis 7")]
        sg --> nginx -- "HTTP :8080" --> app
        app --> pg
        app --> redis
    end

    cf -- "HTTPS :443<br/>Full (strict)" --> sg

    gha["GitHub Actions<br/>ubuntu-24.04-arm"]
    ghcr[("GHCR<br/>ghcr.io/san-zero/url-shortener")]
    gha -- "push sha-&lt;short sha&gt;, latest" --> ghcr
    ghcr -. "docker pull" .-> app
```

| 層 | 做什麼 | 設定在哪裡 |
|---|---|---|
| Cloudflare | DNS `url` → A `15.134.22.31`，開橘色雲（proxied）；SSL/TLS 模式 **Full (strict)**（整個網域共用）；Always Use HTTPS | Cloudflare 後台，網域 `sanzero.me` |
| Security group | 443 只接受 prefix list `cloudflare-ipv4`（`pl-051a9337dff8b52a4`，目前 15 筆、上限 20）；22 只接受管理者的 IP | AWS 主控台 → EC2 → Security Groups |
| nginx | 處理 TLS（`url.sanzero.me` 的 Origin CA 憑證，效期到 2041 年）；只有連線來自 Cloudflare 的 IP 範圍時才相信 `CF-Connecting-IP`；自己寫入 `X-Forwarded-For` 和 `X-Forwarded-Proto`，不轉傳 client 送來的 | `nginx/default.conf`、`nginx/cloudflare-realip.conf`、`nginx/tls.conf` |
| app | 只相信私有網段送來的 `X-Forwarded-*`（`server.forward-headers-strategy: native`）；不對外發布 port | `application.yaml`（打包在 image 裡） |
| Compose | 正式環境 override：依 tag 使用 GHCR 的 image、不 build、PostgreSQL／Redis 不發布 port、發布 443、log 輪替 | `docker-compose.yaml` ＋ `docker-compose.prod.yaml` |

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
└── nginx/
    ├── default.conf
    ├── cloudflare-realip.conf
    ├── tls.conf
    └── certs/               # 只存在 VM 上，drwx------：origin.pem、origin.key
```

VM 上的 `.env`：

| 變數 | 意義 |
|---|---|
| `COMPOSE_FILE=docker-compose.yaml:docker-compose.prod.yaml` | 直接下 `docker compose …` 就會讀兩個檔案 |
| `IMAGE_TAG=sha-…` | 目前部署的 commit。沒設的話 compose 會拒絕啟動 |
| `DB_NAME`、`DB_USER`、`DB_PASSWORD` | 在 VM 上產生（`openssl rand -base64 24`） |
| `JWT_SECRET` | 在 VM 上產生（`openssl rand -base64 32`）；和其他環境都不一樣，所以 token 不能跨環境使用 |

## 部署新版

1. 把改動 merge 進 `main`。CI 先跑 `test`，接著 `image` 在 ARM 機器上 build，推送 `ghcr.io/san-zero/url-shortener:sha-<merge commit 的前 7 碼>` 和 `latest`。
2. 確認 `image` job 是綠的，記下 tag。
3. 在 VM 上：

```bash
cd ~/url-shortener
sed -i 's/^IMAGE_TAG=.*/IMAGE_TAG=sha-NEWSHA/' .env     # 一律寫 sha tag，不要寫 latest
docker compose pull app
docker compose up -d --wait                            # 只會重建 app（約 20–30 秒中斷）
```

4. 從外面驗收。要真的打一次 redirect，不能只看 health（Redis 主機設錯時，app 照樣顯示 healthy）：

```bash
curl -sS https://url.sanzero.me/readyz                 # {"status":"UP"}
curl -sI https://url.sanzero.me/hello | head -1        # HTTP/2 302
```

每次部署都會短暫中斷：只有一個 app，而且是原地重建。

## 退回上一版

把上一個 sha 寫回 `IMAGE_TAG`，再跑一次第 3 步。舊的 image 還在 GHCR 上（通常 VM 上也還留著）。退版**無法還原已經跑過的 Flyway migration**：migration 只能往後加，所以帶有 schema 變更的版本出問題時，要用新的修正版往前修，不能靠退版。

## 改了 nginx 或 compose 檔

這些檔案不在 image 裡。在 repo 改完之後：

```bash
# 筆電，repo 根目錄
scp -i ~/.ssh/url-shortener-aws docker-compose.yaml docker-compose.prod.yaml ubuntu@15.134.22.31:~/url-shortener/
scp -i ~/.ssh/url-shortener-aws nginx/*.conf ubuntu@15.134.22.31:~/url-shortener/nginx/
```

```bash
# VM
cd ~/url-shortener
docker compose run --rm --no-deps nginx nginx -t   # 開一個臨時容器檢查新檔案，不動到正在跑的那個
docker compose up -d --force-recreate nginx
```

用 `run` 檢查，不要用 `exec`：正在跑的容器可能還看到舊檔案。用重建（`--force-recreate`），不要用 `restart` 或 `nginx -s reload`：檔案被編輯器或複製工具換掉之後，單一檔案的掛載會一直指向舊檔案。

## Cloudflare 的 IP 範圍（有兩份）

Cloudflare 的 IP 範圍存在兩個地方，改的時候要一起改：

1. `nginx/cloudflare-realip.conf`：nginx 相信誰說的 client IP。用檔頭註解裡的指令重新產生。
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

## Log

```bash
docker compose logs nginx --tail 20     # access log：client IP、狀態碼、rid=<requestId>、cf_ray=<Cloudflare Ray ID>
docker compose logs app --tail 50       # 每行一個 JSON；用 requestId 搜尋
```

nginx 那一行的 `rid` 就是 app 回傳的 `X-Request-ID`，所以一個請求可以從 Cloudflare（Ray ID）一路追到 nginx，再追到 app。`rid=-` 表示 app 根本沒有回應。每個容器最多保留 3 個 10 MB 的 log 檔。

## 目前的缺口

- **沒有備份：** PostgreSQL 的資料存在這台機器磁碟上的 Docker volume 裡。volume 沒了，資料就沒了（B-16）。
- **沒有監控和告警：** 網站掛了沒有人會收到通知（B-16）。
- **手動部署：** 要手動改 tag、手動 `scp`（B-15）。
- **只有一個 instance：** 每次部署、重開機都會短暫中斷；限流額度存在記憶體裡（B-02）。
- **開放註冊：** 任何人都能註冊，並在 `url.sanzero.me` 上建立轉址，目的地也沒有檢查（B-11、B-17）。
