# 📚 學習筆記：備份、還原與監控——WAL 封存、上鎖的 vault、死人開關

> **學習日期：** 2026-11-08 – 11-09（一堂課完成；跳過暖身）
> **涵蓋主題：** B-16：備份什麼與 RPO、WAL 封存與時間點還原（PITR）、故障範圍與存放位置（R2）、client-side 加密、pgBackRest 與自訂 PostgreSQL image（CI、Dependabot）、
> bucket lock 為什麼鎖不住 pgBackRest、append-only 的 vault、retention／queue-max／bundle／lifecycle、正式環境切換（compose、collation）、systemd timer 與 shell 腳本、
> 還原演練（還原點、timeline、序列陷阱）、外部 uptime 監控、死人開關告警
> **學習者程度：** Intermediate（Phase 1–4 全部完成）；備份與監控是第一次
>
> **成果：** 正式站 WAL 每小時封存、每天 UTC 20:00 完整備份（7 份）並複製到上鎖 14 天的 vault；還原演練成功（點擊數 9 = 還原點前的值）；
> UptimeRobot＋Healthchecks.io 三個告警都實測觸發過。commits：`55bfb8c`（nginx 搬到 `docker/`）、`bb4199b`、`2f26fdd`（PR #13）、`fb83e71`、`bab5c92`、`04ae3bc`

---

## 目錄
0. [整條線（先看這張）](#0-整條線先看這張)
1. [備份什麼、要多新：source of truth 與 RPO](#1-備份什麼要多新source-of-truth-與-rpo)
2. [WAL 封存與時間點還原](#2-wal-封存與時間點還原)
3. [存在哪：故障範圍與最小權限](#3-存在哪故障範圍與最小權限)
4. [client-side 加密](#4-client-side-加密)
5. [pgBackRest 與自訂 PostgreSQL image](#5-pgbackrest-與自訂-postgresql-image)
6. [bucket lock 與 vault](#6-bucket-lock-與-vault)
7. [參數：保留多久、塞爆前丟什麼、為什麼慢](#7-參數保留多久塞爆前丟什麼為什麼慢)
8. [切換正式環境](#8-切換正式環境)
9. [排程：systemd timer 與 shell 腳本](#9-排程systemd-timer-與-shell-腳本)
10. [還原演練](#10-還原演練)
11. [監控與告警](#11-監控與告警)
12. [決策總表](#12-決策總表)
13. [地雷與導師失誤](#13-地雷與導師失誤)
14. [主題關聯圖](#14-主題關聯圖)
15. [建議的下一步](#15-建議的下一步)
- [附錄：查證紀錄](#附錄查證紀錄)

---

## 名詞表

本篇第一次出現的專有名詞與縮寫。舊筆記定義過的詞寫「見 [筆記檔名]」。

| 名詞 | 全名／中文 | 白話定義 | 出現在 |
|------|-----------|---------|--------|
| source of truth | 真實來源 | 資料的正本；遺失就找不回來（PostgreSQL）。其他是能重建的衍生資料（Redis 快取） | §1 |
| RPO | Recovery Point Objective | 出事時最多能接受遺失多久的資料 | §1 |
| RTO | Recovery Time Objective | 出事後最多能接受多久才恢復服務 | §1 |
| WAL | Write-Ahead Log，預寫日誌 | PostgreSQL 每次改資料前先寫下的「修改紀錄」，每個檔 16 MB | §2 |
| WAL 封存 | WAL archiving | 每寫滿（或時間到）一個 WAL 檔，就把它送到別的地方保存 | §2 |
| PITR | Point-In-Time Recovery，時間點還原 | 完整備份＋重播 WAL，回到任意一刻 | §2 |
| `archive_command` | — | PostgreSQL 每封存一個 WAL 檔就執行一次的 shell 指令；exit 0 才算成功 | §2 |
| `archive_timeout` | — | 有寫入時，最久多少秒一定切換 WAL 檔（低流量時檔案寫不滿） | §2 |
| 故障範圍 | failure domain | 會因為同一件事一起壞掉的東西的範圍 | §3 |
| 3-2-1 原則 | — | 3 份資料、2 種媒介、1 份在異地 | §3 |
| 最小權限 | least privilege | 每把鑰匙只給它工作需要的權限 | §3 |
| at-rest encryption | 靜態加密 | 存放端（R2）自己加密；持有效 token 讀取時自動解密 | §4 |
| client-side encryption | 用戶端加密 | 上傳前自己加密；存放端只拿到亂碼 | §4 |
| passphrase | — | 加解密備份用的密碼；遺失＝所有備份解不開 | §4 |
| pgBackRest | — | PostgreSQL 的備份工具：完整／差異備份、WAL 封存、加密、還原 | §5 |
| stanza | — | pgBackRest 對「一套 PostgreSQL 的備份設定」的稱呼（我們叫 `main`） | §5 |
| image digest | — | image 內容的雜湊（`sha256:…`），內容不同就不同；tag 則可以移動 | §5 |
| path filter | — | GitHub Actions 的 `on.push.paths`：只有改到這些路徑才觸發**整個** workflow | §5 |
| Dependabot | — | GitHub 內建機器人：依賴有新版就開 PR | §5 |
| bucket lock | — | R2 的物件鎖：符合前綴的物件在期限內不能刪除、不能覆寫 | §6 |
| append-only | 只新增 | 只寫入新的 key，從不改寫、從不刪除 | §6 |
| vault | 保險庫 | 這個專案對「上鎖的備份副本 bucket」的稱呼 | §6 |
| lifecycle rule | 生命週期規則 | R2 依物件年齡自動刪除 | §7 |
| retention | 保留 | 留幾份（或幾天）備份 | §7 |
| bundle | 打包 | pgBackRest 把小檔合成大物件，減少上傳次數 | §7 |
| collation | 排序規則 | 字串怎麼比大小；PostgreSQL 交給作業系統的 glibc 決定 | §8 |
| systemd timer | — | systemd 的排程器；`.timer` 定時間、`.service` 定要做什麼 | §9 |
| `set -euo pipefail` | — | bash：出錯就停、未定義變數算錯、管線任一段失敗就算失敗 | §9 |
| shebang | — | 腳本第一行 `#!…`，告訴系統用哪個程式執行 | §9 |
| 還原點 | restore point | `pg_create_restore_point('名稱')` 在 WAL 裡寫下的記號 | §10 |
| timeline | 時間線 | 還原後 promote 時分出的新歷史（像 git 分支），ID 加 1 | §10 |
| promote | — | 結束還原模式，變成可讀寫的資料庫 | §10 |
| black-box／white-box monitoring | 黑箱／白箱監控 | 從外面像使用者一樣打／看內部指標 | §11 |
| pull／push 監控 | — | 監控服務主動來檢查／系統主動報到 | §11 |
| dead man's switch | 死人開關 | 「沒報到」本身觸發告警；控制了系統也關不掉它 | §11 |
| grace time | 寬限時間 | 超過預期時間多久才算沒報到 | §11 |
| MTTD | Mean Time To Detect | 平均多久發現問題 | §11 |
| alert fatigue | 告警疲勞 | 告警太多，最後沒人看 | §11 |
| SLI／SLO／SLA、error budget | — | 指標／內部目標／對外承諾；SLO 允許的失敗額度（99.9% ≈ 每月 43 分鐘） | §11 |
| liveness／readiness | — | 見 `P4-02-compose-health-checks-and-env.md` | §11 |

---

## 0. 整條線（先看這張）

```
Step 1 備份什麼、多新   只備份 PostgreSQL；以「註冊開放」設計 → RPO 1 小時 → 完整備份＋WAL 封存（PITR）
Step 2 怎麼做、存哪裡   R2（換故障範圍）＋ client-side 加密 ＋ pgBackRest（裝進自訂 image，CI 建 arm64）
       2-4 實驗          bucket lock 鎖不住 pgBackRest（覆寫 → 409）→ 改成 append-only 的 vault（鎖 14 天）
       2-5 參數          retention 7、queue-max 4GiB、bundle、lifecycle 只設 vault、每天 UTC 20:00
       2-6 上線          compose（封存只在 prod）→ 第一份正式備份 → rclone vault-copy → systemd timer
Step 3 還原演練         只用密碼管理器 → 臨時容器還原到命名還原點 → 點擊數 9 ✅；timeline、序列陷阱
Step 4 外部監控         UptimeRobot：HEAD /readyz 每 5 分鐘
Step 5 告警             Healthchecks.io：daily-backup（備份 heartbeat）＋ vm-health（封存正在失敗、磁碟 80%）
Step 6 文件             deploy 兩份、本筆記、CLAUDE.md、ROADMAP、B-20（Prometheus＋Grafana）
```

---

## 1. 備份什麼、要多新：source of truth 與 RPO

---

**核心概念**
只備份「遺失就找不回來」的東西；備份要多新，取決於你能接受遺失多久的資料。

**運作原理**
- 候選有 PostgreSQL、Redis、`.env`、origin 憑證、程式碼。學習者初答 ABEF（多選了）。
  - **PostgreSQL**：source of truth，必備。
  - **Redis**：快取，從 PostgreSQL 重建 → 不備份。
  - **`.env`、origin 憑證**：可以重新產生的密鑰。多存一份就多一個外洩點 → 不備份。
  - **程式碼**：在 GitHub（另一個故障範圍）。
- **RPO 依「誰在用」決定。** 導師原本建議照現況（註冊關閉、只有自己）訂寬鬆的 RPO；學習者決定**以「註冊開放」設計**：「這是基本功能」。
- 兩種達成 RPO 1 小時的做法：

| | 每小時 `pg_dump` | 完整備份＋WAL 封存 |
|---|---|---|
| 能回到 | 只有整點的備份點 | **任何一刻**（PITR） |
| 零件 | 少 | 多：官方 image 沒有上傳工具、改 `archive_mode` 要重啟 |
| 失敗時 | 少一份備份 | **會拖垮線上服務**（§2） |

學習者選後者，理由：「想學時間點還原」。

**常見誤解**
- ❌ 誤解：什麼都備份最安全。
- ✅ 正解：密鑰的備份本身就是外洩點；可重建的東西不需要備份。

**一句話記憶法**
> 只備份找不回來的；多新，看你能丟多少。

---

## 2. WAL 封存與時間點還原

---

**核心概念**
完整備份是某一天的「帳本影本」，WAL 是之後「每一筆修改的紀錄」。影本＋修改紀錄重播到某一刻＝時間點還原。

**運作原理**
- PostgreSQL 每寫滿一個 WAL 檔（16 MB）就執行 `archive_command`，`%p` 換成該檔的路徑。
- **exit 0 才算封存成功**，那個檔才能回收；非 0 → **一直重試同一個檔**，後面的 WAL 全部排隊留在 `pg_wal/`。
- 低流量時檔案很久寫不滿 → 要設 `archive_timeout`（我們 3600 秒）強制切檔，RPO 才有保證。代價：近乎空的 16 MB 檔也會封存（壓縮後約 16 KB，實測）。
- **封存失敗的連鎖反應**（學習者提示後答出）：

```
token 過期 → ① archive-push 失敗、重試 → ② pg_wal 每天至少 +384 MB → ③ 磁碟滿（剩 10 GB 約 26 天）→ PostgreSQL PANIC
```

  到期那天什麼都沒發生；26 天後網站掛掉，沒人會聯想到一個月前的 token。

**實際應用**
```
# 📍 Where: lab 容器的 log（stanza 還沒建，archive-push 失敗）
# ⚠️ What to notice: PostgreSQL 重試同一個檔，不會跳過
ERROR: [103]: unable to find a valid repository … archive.info …
LOG:  archive command failed with exit code 103
WARNING:  archiving write-ahead log file "000000010000000000000001" failed too many times, will try again later
```

**設計權衡**

| 優點 | 缺點 |
|------|------|
| 任一刻都能回去；RPO 由 `archive_timeout` 控制 | 備份進入資料庫的**寫入路徑**：備份壞了會拖垮服務 |

**常見誤解**
- ❌ 誤解：token 過期只是「寫不進 R2、沒辦法備份」。
- ✅ 正解：WAL 封存失敗會一路堆到磁碟滿、資料庫停擺。dump 失敗才只是少一份。

**一句話記憶法**
> WAL 封存把備份放進寫入路徑：它壞，服務跟著壞。

---

## 3. 存在哪：故障範圍與最小權限

---

**核心概念**
備份要放在「不會和正本一起壞掉」的地方，而且拿得到備份的鑰匙要越少越好。

**運作原理**
- 同一個 AWS 帳號的 S3 躲不過「Free plan 到期、帳號被盜、帳號被關」（學習者初答漏了這一項）→ 選 **Cloudflare R2**（另一家公司、另一個帳號）。
- 免費額度：Standard 儲存每月 10 GB、Class A 約 100 萬次、Class B 約 1000 萬次。
- **token 依用途切開，各自只碰一個 bucket**：

| token | 權限 | 放哪 |
|---|---|---|
| backup | Object R&W，只限 `url-shortener-backup` | VM `.env` |
| vault | Object R&W，只限 `url-shortener-vault` | VM `.env` |
| restore | **Object Read only**，兩個 bucket | **只在密碼管理器** |
| 測試用 | 只限 `*-test` bucket，30 天 TTL | 筆電 `~/.config/url-shortener/`（600） |

- **正式 token 不設 TTL**：§2 的連鎖反應就是從「過期」開始。要換就排進行事曆手動輪替。
- 密鑰類選項 pgBackRest **不准放命令列**（`[031] … could expose secrets in the process list`），只能放環境變數或設定檔。

**常見誤解**
- ❌ 誤解：bucket 是私有的就夠了。
- ✅ 正解：私有只擋「沒有 token 的人」。要問的是：**拿到 token 的人能做什麼**——這引出 §4（讀）和 §6（刪）。

**一句話記憶法**
> 換一個故障範圍，也換一群信任對象。

---

## 4. client-side 加密

---

**核心概念**
在上傳**之前**自己加密，存放端拿到的只有亂碼。

**運作原理**
- R2 本身有 at-rest 加密，但金鑰在 Cloudflare 手上：**拿有效 token 來讀就自動解密**。
- 學習者先問「真的有需要嗎？」→ 導師答「不是必要」，用情境表判斷：

| 情境 | 不加密 | client-side 加密 |
|---|---|---|
| VM 被入侵 | 能讀 | **一樣能讀**（passphrase 也在 VM 上，而且他能直接讀線上資料庫） |
| token 單獨外洩（history、截圖、對話、CI log） | 所有歷史備份都能讀 | 亂碼 |
| Cloudflare 帳號被盜、Cloudflare 那一端 | 能讀 | 亂碼 |

- 學習者選加密（`aes-256-cbc`）。**加密與否只能在建 repo 時決定**：本機實測，未加密的 stanza 之後開加密 → `CryptoError: cipher header invalid`。
- passphrase 必須**同時**在 VM（每天用）和密碼管理器（VM 不見時用）。測試與正式各一個。

**常見誤解**
- ❌ 誤解：`PGBACKREST_REPO1_CIPHER_PASS` 是另一個新設定（學習者 2-6 時問「這是在管什麼的？」）。
- ✅ 正解：它就是 2-3 選加密時產生的 passphrase；最重要的一個密鑰——弄丟它，所有備份都解不開。

**一句話記憶法**
> at-rest 加密防的是偷硬碟；client-side 加密防的是拿到鑰匙的人。

---

## 5. pgBackRest 與自訂 PostgreSQL image

---

**核心概念**
`archive_command` 是 PostgreSQL 在**自己的容器裡**執行的，所以 pgBackRest 必須裝進 PostgreSQL 的 image。

**運作原理**
- 學習者初答「另開一個容器，它掛了不影響 postgres」——兩個前提都錯：PostgreSQL 呼叫不到別的容器的程式；而且兩者綁在一起的是**回傳值**（§2）。
- **tag 會移動**：同一個 `postgres:16`，筆電是 16.9／Debian 12（2025-06 抓的），VM 是 16.15／Debian 13。學習者原本說「只需要建一次」→ 引導出要在 CI 建、推 GHCR、VM 用 sha tag 固定。
- digest 的陷阱：多架構 image 有**索引 digest**（涵蓋所有平台）和**各平台 digest**；抄到 amd64 的就會鎖死單一架構。最後學習者選 `FROM postgres:16.15-trixie` 不加 digest、pgbackrest 不寫死版本：「不需要常常重建」（Debian 大版本與 PG 小版本已由 tag 固定）。
- **官方 image 沒有 CA 憑證**：`repo-ls` → `[095] unable to get local issuer certificate`。`ca-certificates` 不在 pgbackrest 的 Depends／Recommends 裡。
- **CI 只在 Dockerfile 變動時建置**，而且要**獨立的 workflow**：`on.push.paths` 篩的是**整個 workflow**（學習者答「只會多建 postgres image」→ 相反：改 Java 時整個 ci.yml 都不跑，main 沒測試、沒 app image；PR 上照跑所以更難發現）。
- `paths` 要把 workflow 自己也列進去：改了建置方式的那一刻就實際跑一次，不會等到急著修安全漏洞時才發現 workflow 壞了。
- 拿掉建置快取：Dockerfile 文字沒變時，快取會沿用舊的 `apt-get install` 那一層 → 手動重建拿不到新的 pgbackrest。
- **Dependabot 要忽略大版本**：PostgreSQL 17 打不開 16 的資料目錄。

**實際應用**
```dockerfile
# 📍 Where: docker/postgres/Dockerfile
# 🎯 Why: archive_command 在這個容器裡執行；連 R2 需要 CA 憑證
# ⚠️ What to notice: 官方 image 沒有 ca-certificates
FROM postgres:16.15-trixie

RUN apt-get update \
 && apt-get install -y --no-install-recommends pgbackrest ca-certificates \
 && rm -rf /var/lib/apt/lists/*
```

```yaml
# 📍 Where: .github/workflows/postgres-image.yml（節錄）
# ⚠️ What to notice: 獨立檔案；paths 列自己；沒有 cache-from/cache-to
on:
  push:
    branches: [ main ]
    paths:
      - docker/postgres/**
      - .github/workflows/postgres-image.yml
  workflow_dispatch:
```

```yaml
# 📍 Where: .github/dependabot.yml（節錄）
# ⚠️ What to notice: "04:00" 要加引號（§13 地雷 ⑦）；update-types 是列表
    schedule:
      interval: weekly
      day: monday
      time: "04:00"
      timezone: Asia/Taipei
    ignore:
      - dependency-name: postgres
        update-types:
          - version-update:semver-major
```

**常見誤解**
- ❌ 誤解：PR 上的 CI 跑完，就該看到 Postgres image（學習者一度這樣以為）。
- ✅ 正解：它只在 **push 到 main** 時觸發，tag 是 **merge commit** 的 sha（`sha-6432984`），不是 feature commit 的。
- ❌ 誤解：actionlint／schema 驗證通過就代表寫對了。
- ✅ 正解：它們只檢查語法。漏了 `paths`、YAML 1.1 把 `04:00` 讀成 14400，都抓不到。

**一句話記憶法**
> 程式在哪個容器執行，工具就裝在哪個 image；tag 會動，sha 不會。

---

## 6. bucket lock 與 vault

---

**核心概念**
lock 只擋**覆寫**和**刪除**，不擋**新建**。會改寫自己檔案的 pgBackRest 鎖不住；每天把它整個複製到新路徑的副本鎖得住。

**運作原理**
- 為什麼要 lock：VM 上的 token 能**刪掉**所有備份。學習者初答「多出來的傷害是被讀走」→ 正解是刪除（**Code Spaces，2014**：攻擊者進了 AWS 後台，刪光資料和備份，公司倒閉）。
- R2 lock 的規則（官方文件 2026-10-28）：依**前綴**比對、沒有萬用字元；擋刪除＋覆寫（`409 ObjectLockedByBucketPolicy`）；規則生效前就存在的物件也受保護；有「編輯 bucket 設定」權限的人能刪掉規則。
- **哪些檔案會被改寫**（導師用 trace log 數一輪「備份＋清理」）：

| 檔案 | 寫入次數 |
|---|---|
| `archive.info(.copy)` | 各 1 次（內容沒變也重寫） |
| `backup.info(.copy)` | 各 2 次 |
| `<label>/backup.manifest.copy` | **同一次備份裡 3 次** |
| `pg_data/…`、`backup.manifest`、WAL | 各 1 次 |

- 學習者答出 `archive.info`，漏了另外兩個。對「鎖 `repo/backup/main/2`，明天的備份會怎樣」先答「不知道」→ 拆成三步時間軸後答出「覆寫被擋 409，備份失敗」。
- **R2 實驗證實**：975 個檔上傳完，`PUT …/backup.manifest.copy` → 409 → `exit 39`。失敗的 975 個物件還被鎖了 1 天、刪不掉。
- 只鎖 WAL 等於沒保護：沒有完整備份當起點，修改紀錄不知道要套在什麼上面。
- **重新設計**（學習者一路推出來）：`repo/` 不鎖；每天把 repo 複製到 **vault 的新路徑** `<UTC 時間戳>/`——只新建，lock 永遠不擋。

```
url-shortener-backup（不上鎖）   pgBackRest 照常寫入、改寫、清理
url-shortener-vault（整桶鎖 14 天）
├── 20261108T173528Z/   ← 每次備份後複製一份到新路徑
├── 20261108T200016Z/
└── …
```

- **lock 不看是誰的 token**（學習者答「它只能新建」）→ 複製可以放在 VM 上做。
- 兩個弱點：
  1. **刪規則**：要 bucket 設定權限 → VM token 只給 Object 權限；Cloudflare 帳號開 2FA。
  2. **停掉複製、等鎖到期**（學習者答出）→ lock 只能拖延，防線是「N 天內發現」→ 告警必須在 VM 外（§11）。
- N：學習者先答 3 天或一週 → 「週末＋沒看信、一趟出國」→ **14 天**。副本壓縮後很小，代價幾乎只剩「鎖定期內自己也刪不掉」。
- vault 另開 bucket（學習者選）：整桶上鎖不用填前綴（不會打錯），lifecycle 各自設定，token 範圍分得清楚。
- 副本目錄精確到秒：只到日期的話，一天複製兩次就要覆寫 `backup.info` → 409。

**實際應用**
```bash
# 📍 Where: 2-4 實驗（測試 bucket），扮演拿到 vault token 的攻擊者
# ⚠️ What to notice: 連試 3 次都被擋；物件數不變
rclone deletefile "vault:url-shortener-vault-test/$snap/backup/main/backup.info"
# ERROR … StatusCode: 409 … ObjectLockedByBucketPolicy   ×3 → exit 1
pgbackrest verify --output=text --verbose     # 讀 vault 副本：status ok、966 檔 valid
```

**設計權衡**

| 優點 | 缺點 |
|------|------|
| 拿到 VM 也刪不掉最近 14 天的副本 | 多一個 bucket、一把 token、一個複製步驟；只能拖延，最後靠告警 |

**常見誤解**
- ❌ 誤解：lock 是針對「某把 token」的權限。
- ✅ 正解：lock 只看動作（覆寫、刪除），連你自己在 dashboard 也一樣擋。
- ❌ 誤解：retention 要 ≥ lock（Step 2 的舊規則）。
- ✅ 正解：那是「repo 自己上鎖」時的規則；改成 vault 後，repo 的 retention 和 vault 的 lock 互不相干。

**一句話記憶法**
> 會改寫自己的東西鎖不住；把它複製到新路徑，鎖那份副本。

---

## 7. 參數：保留多久、塞爆前丟什麼、為什麼慢

---

**核心概念**
每個參數都在回答一個問題：能回到多久以前、出事時先保住什麼、一次要上傳多少個物件、誰負責刪除。

**運作原理**

| 參數 | 值 | 回答的問題 |
|---|---|---|
| `repo1-retention-full` | 7（每天一份） | 能回到最近 7 天的任一刻。學習者「先學會備份、展示用」 |
| `archive-push-queue-max` | 4GiB | 封存一直失敗時：超過就**回報成功並丟掉 WAL**，磁碟不滿、服務不停；時間點還原從此斷掉。學習者：「不能讓服務中斷」 |
| `repo1-bundle` / `process-max` | `y` / `2` | 一份備份從約 1000 個物件變 4 個：8 分 27 秒 → **17.6 秒** |
| vault lifecycle | 15 天 | 鎖到期後自動清掉 |
| repo lifecycle | **不設** | 見下方 |
| 排程 | UTC 20:00（台北 04:00） | 流量低、隔天早上看得到告警 |

- **專業的保留做法**：依「多久才會發現資料壞了」、法規與隱私（不能無限期保留）、分層保留（GFS：每天 7、每週 4、每月 12）、`repo1-retention-archive`（舊備份不留 WAL）。
- queue-max 的大小：學習者原想 384 MB × 14 天 ≈ 5.376 GB，和 lock 對齊 → 兩個期限保護的東西不同（vault 副本 vs. PITR 連續性），不必對齊；選約 10 天的 4GiB。
- **一個地方只能有一個負責刪除的人**（學習者答「repo 不留，vault 就不能備份」→ 方向對但不是重點）：

| | pgBackRest `expire` | R2 lifecycle |
|---|---|---|
| 依據 | 「保留 7 份完整備份和它們需要的 WAL」 | 「物件超過 N 天」 |
| 什麼時候刪 | **只在備份成功後** | 照天數，不管別的 |
| 刪完 | 更新 `backup.info` | 不通知任何人 |

  備份停 10 天時，lifecycle 會連最新的完整備份和 `archive.info` 都刪掉，而 `backup.info` 還記著它們。

- 第一次帶 bundle 參數時，pgBackRest **續做**了 lock 實驗留下的失敗備份（沿用舊 label、刪掉 975 個舊檔）——如果 lock 還在，之後**每一次**備份都會失敗。

**常見誤解**
- ❌ 誤解：retention 比 lock 短就可以了（學習者）。
- ✅ 正解：repo 不上鎖之後兩者無關；retention 要看「多久才發現資料壞了」。

**一句話記憶法**
> 保險（queue-max）保住的是服務，不是備份；刪除只能交給一個人。

---

## 8. 切換正式環境

---

**核心概念**
封存設定只放 prod；先改 `.env` 再傳 compose 檔；切換前先做保險，切換後實際驗證。

**運作原理**
- **封存只在 `docker-compose.prod.yaml`**：寫進 base 的話，筆電沒有 R2 設定 → 封存永遠失敗、log 洗版、`pg_wal` 吃磁碟，而且筆電沒有 queue-max（學習者初答只到「筆電沒辦法備份」）。
- `command` **一定要寫成列表**：`archive_command=pgbackrest archive-push %p` 本身有空格。學習者第一版拆成兩組 `-c` → 實測 `FATAL: -c archive-push %p requires a value`；而單獨的 `pgbackrest` **exit 0**——如果能啟動，就是「假封存」：沒上傳卻回報成功。
- 這個專案的超級使用者叫 `DB_USER`，不是 `postgres` → 要設 `PGBACKREST_PG1_USER`，否則 `role "postgres" does not exist`（實測）。`PG1_PATH` 是 compose 的 `PGDATA`（`…/pgdata`），不是預設值。
- `.env` 名稱依用途加前綴（學習者要「更有辨識度」）：`R2_ENDPOINT`、`BACKUP_R2_*`、`BACKUP_CIPHER_PASS`、`VAULT_R2_*`。等號左邊是容器裡的名字（pgBackRest 規定），右邊 `${…}` 是 `.env` 的名字（自由取）。
- compose 會先展開**整個檔案**的 `${…:?}` → 先改 `.env` 再 `scp`，否則連 `docker compose ps` 都會停。
- 切換順序：保險 dump（`exec -T`，二進位輸出不能經過 TTY）→ `.env` → `scp` → `config` → `compose run --rm --no-deps -u postgres postgres pgbackrest repo-ls`（臨時容器測 token，不動正在跑的資料庫）→ `up -d --wait postgres` → stanza-create／check／backup → 外部 302。
- **collation 版本不一致**（筆電實際發生）：筆電 volume 是 glibc 2.36 建的，換成 trixie（2.41）→ WARNING。索引是依當時的排序規則排好的樹；規則變了，查詢可能找不到存在的資料、UNIQUE 可能放過重複值。修法：每個資料庫 `REINDEX DATABASE` 再 `ALTER DATABASE … REFRESH COLLATION VERSION`。VM 從一開始就是 2.41，沒有這個問題（實測）。學習者初猜「資料的版本不一樣」——不一樣的是規則。

**實際應用**
```yaml
# 📍 Where: docker-compose.prod.yaml（節錄）
# ⚠️ What to notice: 列表裡每個 - 是一個參數，空格留在同一個參數裡
    command:
      - postgres
      - -c
      - archive_mode=on
      - -c
      - archive_command=pgbackrest archive-push %p
      - -c
      - archive_timeout=3600
    environment:
      PGBACKREST_PG1_PATH: /var/lib/postgresql/data/pgdata
      PGBACKREST_PG1_USER: ${DB_USER:?請在 .env 設定 DB_USER}
      PGBACKREST_REPO1_CIPHER_PASS: ${BACKUP_CIPHER_PASS:?請在 .env 設定 BACKUP_CIPHER_PASS}
      PGBACKREST_ARCHIVE_PUSH_QUEUE_MAX: 4GiB
```

**一句話記憶法**
> 有空格的參數用列表；先改 `.env` 再送檔；換 glibc 先重建索引。

---

## 9. 排程：systemd timer 與 shell 腳本

---

**核心概念**
備份最怕「悄悄沒跑」：排程要會補做、看得到結果；腳本要一出錯就停，而且 exit code 要是對的那一個。

**運作原理**
- systemd timer（學習者選）vs cron：

| | cron | systemd timer |
|---|---|---|
| 時間到時 VM 在重開機 | 跳過 | `Persistent=true` 開機後補做 |
| 輸出 | 寄本機郵件，VM 沒設 → 消失 | `journalctl -u …` |
| 上次還沒跑完 | 同時跑兩個 | 不會再啟動第二個 |
| 時區 | 系統時區 | `OnCalendar=… UTC` |

- `set -euo pipefail` 對備份腳本特別重要：沒有 `-e`，備份失敗還會繼續報「我還活著」，**死人開關被騙過去**。
- **shebang 只能有一個參數**：學習者把 `set -euo pipefail` 寫在 shebang 同一行 → `env: 'bash set -euo pipefail': No such file or directory`，腳本連第一行都跑不起來（ShellCheck SC2096）。
- `Persistent=true` 屬於 `.timer`，不是腳本（學習者寫進腳本，SC2034）。
- 最後留 `; echo "copy exit=$?"` 的話，`-e` 失效時腳本的 exit code 永遠是 echo 的 0。
- 開機補跑時容器可能還沒好 → 用 `pg_isready` 等最多 5 分鐘。
- **Ctrl+C 停不了容器裡的程式**（發生兩次）：`docker exec`（沒 `-t`）不轉送 Ctrl+C，停掉的是 client；pgBackRest 照樣跑完，而終端機印的 `exit=0` 是 docker client 的。第二次是腳本被停掉、備份照跑 → 3 份備份只有 2 份副本——導師追「數字對不上」才問出來。
- rclone 做成 compose 的 `vault-copy` 服務（`profiles: ["backup"]`：`up` 不啟動、`run` 可以執行），版本與連線設定進 git，密鑰從 `.env` 來。
- `.service` 沒有 `[Install]` → 顯示 `static`，正常；要 `enable` 的是 timer。

**實際應用**
```bash
# 📍 Where: ops/backup/daily-backup.sh（最終版節錄）
# 🎯 Why: 每天由 url-shortener-backup.timer 執行
# ⚠️ What to notice: /start 失敗不能擋住備份；任何一步失敗 → trap 打 /fail
#!/usr/bin/env bash
set -euo pipefail

: "${HC_DAILY_BACKUP_URL:?HC_DAILY_BACKUP_URL is not set}"
trap 'curl -fsS -m 10 --retry 3 -o /dev/null "$HC_DAILY_BACKUP_URL/fail"' ERR
curl -fsS -m 10 --retry 3 -o /dev/null "$HC_DAILY_BACKUP_URL/start" || true

cd "$(dirname "$0")/../.."
for _ in $(seq 30); do
  docker compose exec -T postgres pg_isready -q && break
  sleep 10
done

snap=$(date -u +%Y%m%dT%H%M%SZ)
docker compose exec -T -u postgres postgres pgbackrest backup --type=full
docker compose run --rm -T vault-copy copy repo:url-shortener-backup/repo "vault:url-shortener-vault/$snap"
echo "vault snapshot: $snap"
curl -fsS -m 10 --retry 3 -o /dev/null "$HC_DAILY_BACKUP_URL"
```

**常見誤解**
- ❌ 誤解：終端機印出 `exit=0` 就是成功了。
- ✅ 正解：先問「這是哪一條指令留下的」：docker client 的、echo 的、還是被斷行後第二行的（`exit=127`）。

**一句話記憶法**
> 錯過要補、失敗要停、exit code 要先查是誰的。

---

## 10. 還原演練

---

**核心概念**
沒有實際還原過的備份，只能算一個希望。演練要模擬「VM 不見了」：只能用密碼管理器裡的東西。

**運作原理**
- 地點選 A：VM 上的臨時容器（同架構、同 image、不花錢）。完整災難演練（新的 arm64 機器）排成每 6–12 個月一次。筆電不行：amd64，實體備份不保證能跨架構。
- 流程：正式資料庫建還原點 `b16-drill-1` → 點 `/hello` 三次（9 → 12）→ `pg_switch_wal()` 立刻封存 → 密鑰檔放 `/dev/shm`（在記憶體，重開機消失）→ `pgbackrest info` 先證明 token 和 passphrase 對 → 還原到新 volume → 啟動 → **9** ✅。
- `pg_control` 最後才還原：還原到一半中斷時，PostgreSQL 根本啟動不了，不會拿殘缺的資料開始運作。
- **臨時容器絕對不能帶封存設定**（學習者答「避免洩露 secret」→ 錯）：promote 後它是 **timeline 2**，同一個 system identifier、同一個 stanza；它的 WAL 進了正式 repo，之後還原預設跟著**最新的** timeline 走 → 沿著演練的假歷史重播。唯讀 token 是第二道防線。
- **序列陷阱**（學習者答「會和已建立的短網址衝突」→ 不夠精確）：資料庫**不會報錯**，因為那些列已經不在了；是**已經分享出去的連結被悄悄換成別人的網址**。任何一次還原正式環境（包括還原到最新，因為 RPO 1 小時）都要先 `setval` 往前推。自訂 alias 保護不了。
- 兩種救法（學習者答 A＝短網址會被替換〔對但不完整〕、B＝序列會大增〔錯〕）：

| | 做法 | 代價 | 序列 |
|---|---|---|---|
| A | 整個正式資料庫回到過去 | **所有人**之後的資料都消失、網站停擺 | 倒退 → 必須推 |
| B | 還原到旁邊，只把被刪的列複製回去 | 工夫多：找出刪了哪些、連同關聯一起搬 | **不受影響** |

  邏輯錯誤選 B；實體災難只能 A（還原到最新）。

**實際應用**
```bash
# 📍 Where: VM，Step 3 演練
# ⚠️ What to notice: 每個參數一行（避免貼上時斷行）；容器不帶 archive 設定
docker run --rm -u postgres \
  --env-file /dev/shm/b16-drill.env \
  -v b16-drill:/var/lib/postgresql/data \
  "$IMG" \
  pgbackrest restore \
  --type=name \
  --target=b16-drill-1 \
  --target-action=promote \
  --log-level-console=info
# recovery stopping at restore point "b16-drill-1", time 2026-11-08 18:10:47…
# selected new timeline ID: 2
```

```sql
-- 📍 Where: 還原正式環境後、重新開放前
SELECT setval('urls_id_seq', (SELECT last_value FROM urls_id_seq) + 10000);
```

**常見誤解**
- ❌ 誤解：「還原到最新」就不會有序列問題。
- ✅ 正解：最後最多一小時的 WAL 可能還沒封存，那段時間發出去的短碼一樣會被重發。

**一句話記憶法**
> 演練只用密碼管理器；臨時容器不封存；還原正式環境先推序列。

---

## 11. 監控與告警

---

**核心概念**
網站有沒有回應，從外面問（pull）；背後的工作有沒有做完，讓它自己報到（push），沒報到就是告警。

**運作原理**
- 監控的詞彙（學習者先要了關鍵字）：black-box vs white-box（Google SRE《Monitoring Distributed Systems》）、synthetic vs RUM、pull vs push、liveness／readiness、SLI／SLO／SLA、error budget、MTTD／MTTR、alert fatigue。Grafana 是「看板＋告警」那一層，資料要靠 Prometheus 等收集（LGTM），登記成 **B-20**。
- **Step 4：UptimeRobot 監控 `/readyz`**（學習者選）。免費方案只送 HEAD：`/readyz` 回 200；短碼回 401（B-18）。監控真實轉址還會每天灌 288 筆假點擊。盲點：Redis、origin 憑證到期。
- **沒測過的告警不算告警**：用一個指向不存在子網域的 monitor 測，約 5 分鐘收到 email（第一次檢查就失敗＝最快；真實故障 5–10 分鐘）。測完要刪掉，否則每天的 Down 信會養成忽略告警的習慣。
- **Step 5：告警要設在連鎖反應最前端。** 學習者答出：只能選一點時選「封存失敗」，因為 queue-max 4GiB < 剩下的 15 GB，**磁碟告警永遠不會響**，WAL 被悄悄丟掉。
- 「封存正在失敗」不能用「多久沒封存」判斷（閒置時本來就不切檔），要比 `pg_stat_archiver` 的兩個時間。
- Healthchecks.io（死人開關）：

| check | 排程 | 誰報到 |
|---|---|---|
| `daily-backup` | cron `0 20 * * *` UTC、grace 2 小時 | 備份腳本：`/start`、成功、`/fail` |
| `vm-health` | 每 30 分鐘、grace 15 分鐘 | 檢查腳本：封存、磁碟 ≥ 80% |

- ping URL 是密鑰（拿到的人能假裝「一切正常」）：放 `/etc/url-shortener/healthchecks.env`（root、600），`EnvironmentFile=` 由 systemd 以 root 讀進來。
- **監控不能擋住它監控的東西**：`/start` 加 `|| true`；成功 ping 失敗頂多是誤報。

**實際應用**
```bash
# 📍 Where: ops/backup/vm-health.sh（節錄）
# ⚠️ What to notice: 查詢失敗不會讓 set -e 結束腳本，而是記成一個問題
if ! failing=$(echo "select coalesce(last_failed_time > coalesce(last_archived_time, '-infinity'), false) from pg_stat_archiver;" \
      | docker compose exec -T postgres sh -c 'psql -U "$POSTGRES_USER" -d "$POSTGRES_DB" -At'); then
  problems+=("cannot query PostgreSQL")
elif [ "$failing" = "t" ]; then
  problems+=("WAL archiving is failing (pg_stat_archiver)")
fi
```

```bash
# 📍 Where: VM，不弄壞任何東西地測一次告警
sudo systemd-run --wait --uid=ubuntu \
  -p EnvironmentFile=/etc/url-shortener/healthchecks.env \
  -E DISK_ALERT_PERCENT=1 \
  /home/ubuntu/url-shortener/ops/backup/vm-health.sh
```

**常見誤解**
- ❌ 誤解：磁碟用量告警就能抓到封存壞掉。
- ✅ 正解：你自己設的保險（queue-max）會在磁碟滿之前把訊號吃掉。
- ❌ 誤解：告警程式放在 VM 上就好。
- ✅ 正解：VM 掛了它也掛了；攻擊者也能把它關掉。「沒報到」才是關不掉的訊號。

**一句話記憶法**
> 在連鎖反應的最前端告警；讓「沒有報到」成為告警。

---

## 12. 決策總表

| # | 決策 | 選擇 | 理由（學習者的／導師補的） | 未選 |
|---|------|------|------|------|
| 1 | 備份什麼 | 只有 PostgreSQL | Redis 可重建；密鑰備份＝多一個外洩點 | 連 `.env`、憑證一起備份 |
| 2 | 設計前提 | 註冊開放 | 「這是基本功能」 | 照現況（只有自己） |
| 3 | RPO 與做法 | 1 小時；完整備份＋WAL 封存 | 「想學時間點還原」 | 每小時 dump |
| 4 | 存放 | Cloudflare R2 | 換故障範圍（不同公司、不同帳號） | 同帳號 S3 |
| 5 | 加密 | client-side `aes-256-cbc` | token 單獨外洩時只有亂碼 | 只靠 at-rest |
| 6 | 工具 | pgBackRest，裝進自訂 image | （導師推薦）PITR、加密、bundle；archive_command 在 PG 容器裡跑 | 另開容器、WAL-G |
| 7 | image 固定方式 | `16.15-trixie`，不加 digest、不鎖 apt 版本 | 「不需要常常重建」 | digest＋apt 鎖版本（導師原推薦） |
| 8 | nginx 位置 | `docker/nginx/` | 學習者選「也搬進去」 | `postgres/`、`nginx/` 並列 |
| 9 | 封存失敗時 | `archive-push-queue-max=4GiB` | 「不能讓服務中斷」；約 10 天 | 不設（磁碟滿 → 網站掛） |
| 10 | 防刪除 | vault（另開 bucket、整桶鎖 14 天） | 實驗證實 repo 鎖不住；出國兩週也來得及 | 鎖 repo、只鎖 WAL、3／7 天 |
| 11 | 保留 | 每天完整備份、留 7 份 | 「先學會備份，展示用」 | GFS 分層 |
| 12 | lifecycle | 只設 vault（15 天） | 一個地方只能有一個負責刪除的人 | repo 也設 |
| 13 | 排程 | systemd timer，UTC 20:00 | 會補做、看得到結果 | cron |
| 14 | 演練地點 | VM 上的臨時容器 | （導師推薦）同架構、同 image、免費 | 新 EC2（排成定期）、筆電 |
| 15 | uptime 目標 | `/readyz` | 免費方案只送 HEAD；不灌假點擊 | 真實轉址 |
| 16 | Grafana | 登記 B-20 | 規模大、VM 只有 2 GB、不能取代外部檢查 | 在 B-16 做 |
| 17 | 文件 | 導師寫、學習者確認 | 學習者選 | — |

---

## 13. 地雷與導師失誤

**地雷**
- ① `git mv nginx docker/nginx`，而 `docker/nginx/` 已存在 → 變成 `docker/nginx/nginx/`（`mv` 的語意）。
- ② `.gitignore` 的 `nginx/certs/` 中間有斜線＝從根目錄錨定 → 搬家後擋不到 `docker/nginx/certs/`（`git check-ignore` 驗證）。
- ③ compose 短語法 bind mount 的來源不存在時，會**自動建立空資料夾** → VM 上要先 `mv` 再送新的 compose。
- ④ 學習者把 VM 的步驟跑在筆電上，外網 302 照樣通過（舊容器還掛著搬走的那個檔案）→ 檢查點要能證明「在 VM 上、真的重建了」（`docker inspect … {{.Mounts}}`）。
- ⑤ 官方 `postgres` image 沒有 `ca-certificates` → `[095] unable to get local issuer certificate`。
- ⑥ Ctrl+C 停不了 `docker exec` 裡的程式；印出的 `exit=0` 是 docker client 的（發生兩次）。
- ⑦ `time: 04:00` 沒加引號：schema 驗證（YAML 1.2）過了，但 Ruby 的 YAML（1.1）讀成整數 **14400**。
- ⑧ 筆電 volume 從 glibc 2.36 換到 2.41 → `collation version mismatch`。
- ⑨ `archive_command` 被拆成兩組 `-c` → PostgreSQL 啟動失敗；單獨的 `pgbackrest` exit 0 → 會「假封存」。
- ⑩ 長指令貼上時被斷行（發生三次）：第二行變成另一條指令，`exit=127` 是它的 → 每個參數一行、行尾加 `\`。
- ⑪ env 檔變數名用了連字號 → systemd 跳過那一行，並把**整行連同 ping URL** 寫進 journal，又被貼進對話 → 換掉 URL（刪掉重建 check），不是去清 log。
- shebang 和 `set` 寫在同一行 → 腳本跑不起來。
- `docker volume create` 遇到同名不報錯；pgBackRest 拒絕還原到非空目錄（`[040]`）。
- `pgbackrest info`／`verify` 輸出 `status: error` 時 exit 仍是 0。
- R2 dashboard 的 lock 規則對話框**預設 Indefinite＋空前綴**＝整個 bucket 永久鎖。
- 在 shell 函式外 `sql` 接錯（`| sql` vs `| drill`）會打到正式資料庫 → 危險的那一行加註解。

**導師失誤**
- 開場說「硬體故障 → 磁碟消失」：錯。EBS 不會因為主機故障消失，只有 EBS volume 本身壞掉（每年 0.1–0.2%）才會。
- 第一次確認 pgBackRest 能裝時，用的是筆電上舊的 Debian 12 image → 改在 trixie 的 arm64／amd64 重新確認。
- Step 2 一開始把 lock 設計在 repo bucket 上（「retention ≥ lock」），**還沒查證 pgBackRest 會改寫檔案**就給了規則 → 2-4 實驗推翻，改成 vault。→ 設計前先查工具的寫入模式。
- 說「第一份備份完成就刪保險 dump」→ 改成「還原演練成功後才刪」：沒還原過的備份不算數。
- 說「systemd 底下 `exec` 一定要 `-T`」→ 實測 compose 5.6 會自動偵測，改成「明確寫出來，不依賴偵測」。
- 預測帶 bundle 的第一次備份會「大幅縮短」→ 實際 247 秒（在續做失敗的備份、刪舊檔），要再跑一次才看到 17.6 秒。
- 給的長指令一行太長，貼上時一再被斷行 → 之後改成每個參數一行。
- 學習者兩度說「看不懂」（vault 結論、`repo/` 和 `vault/` 從哪來）→ 先畫目錄樹、用帳本比喻，再出題。

---

## 14. 主題關聯圖

```mermaid
flowchart TD
    P406["P4-06 上線<br/>t4g.small arm64"] --> B16["B-16 備份＋監控"]
    B17["B-17 密碼外流<br/>＝當作外洩"] --> SEC["密鑰只在密碼管理器<br/>ping URL 外洩就換"]
    B16 --> RPO["Step 1：只備份 PG<br/>RPO 1 小時 → PITR"]
    RPO --> WAL["WAL 封存<br/>archive_command 在寫入路徑"]
    WAL --> CHAIN["token 過期 → pg_wal 堆積<br/>→ 磁碟滿 → PANIC"]
    CHAIN --> QMAX["queue-max 4GiB<br/>保服務、丟 WAL"]
    B16 --> WHERE["Step 2：R2＋加密<br/>pgBackRest 自訂 image"]
    P401["P4-01 Dockerfile"] --> WHERE
    WHERE --> CI["CI 獨立 workflow<br/>paths、Dependabot"]
    WHERE --> LOCK["bucket lock<br/>repo 鎖不住（409）"]
    LOCK --> VAULT["vault：append-only<br/>整桶鎖 14 天"]
    VAULT --> HB["死人開關<br/>N 天內要發現"]
    B16 --> PROD["切換正式環境<br/>prod compose、collation"]
    P402["P4-02 compose env"] --> PROD
    PROD --> TIMER["systemd timer<br/>set -euo pipefail"]
    B16 --> DRILL["Step 3 還原演練<br/>還原點、timeline"]
    P3501["P3.5-01 code 永不重用"] --> SEQ["還原後推序列"]
    DRILL --> SEQ
    P404["P4-04 soft delete"] --> SEQ
    B16 --> MON["Step 4–5 監控"]
    MON --> UR["UptimeRobot<br/>HEAD /readyz"]
    B18["B-18 HEAD 401"] --> UR
    MON --> HB
    QMAX --> ARCH["告警看封存，不看磁碟"]
    HB --> ARCH
    MON --> B20["B-20 Prometheus＋Grafana"]
    B05["B-05 壓力測試"] --> B20
```

---

## 15. 建議的下一步

1. **實作：** 先開 PR 把 `fb83e71`、`bab5c92`、`04ae3bc` 和文件送進 main（VM 現在跑的檔案比 main 新）。接著建議跑 Phase 4 的 **phase review**；Backlog 中上線相關的下一個是 **B-15**（自動部署：現在部署、`scp`、`.env` 的順序全靠手動），或 **B-18**（HEAD 請求）。
2. **閱讀：** Google《Site Reliability Engineering》第 6 章 *Monitoring Distributed Systems*（免費線上版）：black-box vs white-box、四個黃金訊號；pgBackRest User Guide 的 *Restore* 與 *Point-in-Time Recovery* 兩節。
3. **思考：** 真正的災難演練（新的 arm64 機器、只有密碼管理器）會卡在哪一步？`DB_PASSWORD` 不在密碼管理器裡、GHCR 的 PAT 在 VM 上、`R2_ENDPOINT` 要去哪裡查——哪些東西應該**現在**就補進密碼管理器？

---

## 附錄：查證紀錄

- **版本：** PostgreSQL 16.15（Debian 13 trixie、glibc 2.41；`postgres:16.15-trixie` index digest `sha256:f9a7b9eb…`，2026-11-05 建）、pgBackRest 2.60.0（`2.60.0-1.pgdg13+1`）、
  rclone 1.75.2（`rclone/rclone:1.75.2`，2026-10-09）、actionlint 1.7.12、ShellCheck 0.11.0、check-jsonschema 0.33.0、Docker Compose 5.6.0（筆電）、Ubuntu 24.04（VM）、
  正式 image `ghcr.io/san-zero/url-shortener-postgres:sha-6432984`。
- **導師查證：**
  - image 內：pgBackRest 拒絕 root（`[031]`）、密鑰不准放命令列（`[031] … process list`）、預設 host style 把 bucket 拼進主機名稱、`ca-certificates` 不在 Depends／Recommends、補上後假 token 從 TLS 錯誤變成認證錯誤（exit 39）。
  - 本機 posix repo：未加密 stanza 再開加密 → `cipher header invalid`；`role "postgres" does not exist` → `[056]`；trace log 數寫入次數（§6 表）；`info` 在 `status: error` 時 exit 0；
    命名還原點完整預演（count 9、timeline 2、`restore_command` 寫進 `postgresql.auto.conf`）。
  - 拋棄式 volume：16.9／glibc 2.36 → 2.41 的 collation 警告與 `REINDEX`＋`REFRESH COLLATION VERSION`。
  - 啟動參數：拆開的 `archive_command` → `FATAL: -c archive-push %p requires a value`；單獨 `pgbackrest` exit 0。
  - compose：profile 服務不在 `config --services`、`run` 可執行；`https://${R2_ENDPOINT}` 組合；多個 `--env-file` 後者覆蓋前者、`-e` 蓋全部；compose 5.6 的 `exec` 在非 TTY 自動停用 TTY。
  - bash：`set -e` 下 ERR trap 的觸發條件、`false && break` 不觸發；shebang 帶參數 → `env: 'bash set -euo pipefail'` exit 127；Ruby Psych 把 `04:00` 解析成 14400。
  - `vm-health.sh` 的 SQL 三種情況（從未失敗 f、失敗且從未成功 t、失敗早於成功 f）；用假 curl 乾跑正常與門檻 1%。
  - 文件：R2 bucket locks（2026-10-28 版）、R2 定價、UptimeRobot 部落格（HTTP monitor 預設 HEAD、選 method 是 Pro 功能）、Healthchecks.io FAQ；免費 20 個 check 來自第三方。
- **學習者實測：**
  - 測試 bucket：`repo-ls` exit 0；lab 第一份備份 2.9 MB／8 分 27 秒；**lock 實驗 409 → exit 39**；rclone 複製 1949 物件、vault token 刪除被擋 409 ×3；`verify` status ok；bundle 後 17.6 秒。
  - 正式站：保險 dump 4 張表；`repo-ls`（臨時容器）exit 0；第一份正式備份 `20261108-172155F`（29.8 MB → 3.9 MB、14.4 秒）；第一份 vault 副本 `20261108T173528Z`（14 物件／7319696 B）；
    systemd 手動執行 27 秒；**timer 第一次自動執行 2026-11-08 20:00:16 UTC**（vault `20261108T200016Z`）。
  - 還原演練：密碼管理器的 token＋passphrase → `info` 4 份；還原 1289 檔 5.8 秒；`recovery stopping at restore point "b16-drill-1"`、timeline 2、點擊數 **9**；演練容器 `setval` → 10001。
  - 監控：UptimeRobot 正式 monitor Up、測試 monitor 約 5 分鐘收到 email；Healthchecks.io `daily-backup` 綠燈；`vm-health` 用 `systemd-run`（門檻 1%）觸發告警後恢復。

---

*此筆記由 Backend Tutor（Socratic Teaching Session）生成。*
