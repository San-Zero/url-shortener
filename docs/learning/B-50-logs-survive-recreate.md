# 📚 學習筆記：重建容器後 log 還在

> **學習日期：** 2026-12-29 ～ 2026-12-30
> **涵蓋主題：** B-50（journald driver、保留期限、大小上限、rate limit）
> **學習者程度：** Intermediate（維運部分照新手教）

---

## 名詞表

| 名詞 | 全名／中文 | 白話定義 | 出現在 |
|------|-----------|---------|--------|
| logging driver | log 驅動 | 決定 Docker 把容器輸出送去哪裡的元件 | §1 |
| json-file | — | Docker 預設的 driver：log 檔放在容器自己的資料夾 | §1 |
| journald | systemd 的日誌服務 | 主機上統一收 log 的程式，不屬於任何容器 | §1 |
| journal | — | journald 存下來的那批檔案，用 `journalctl` 查 | §1 |
| drop-in | — | 只寫要改的幾項的小設定檔，蓋過系統預設 | §2 |
| rate limit（journald 的） | 寫入速率限制 | 同一個服務短時間寫太多行，後面的直接丟掉 | §3 |

---

## 1. log 為什麼會消失

**核心概念**：`json-file` 的 log 跟著容器走，重建容器（刪掉舊的、開新的）就一起刪掉；重啟不會。

```
json-file：container ──► 容器自己的資料夾 ──► 重建時一起刪除
journald ：container ──► Docker ──► 主機的 journal ──► 重建後還在
```

- `docker compose logs` 只看得到現在的容器；跨部署要用 `journalctl CONTAINER_NAME=url_shortener_app`。
- 只換 `app` 和 `nginx`：追查 IP 只需要這兩份，其他服務會搶共用的空間。
- **第一次部署這個改動時，舊容器還是 `json-file`**，重建前仍要手動存一次。

## 2. 保留期限：整個檔案一起刪

**核心概念**：到期看的是檔案裡最舊的一行，而且刪掉整個檔案。

```
最差時查得到幾天 = MaxRetentionSec − MaxFileSec

30 − 1    = 29 天   ← 我們的設定
30 − 10   = 20 天
30 − 15   = 15 天   （在 15～30 天之間來回）
30 − 一個月 ≈ 0 天   （整批消失，MaxFileSec 的預設值）
```

- ❌ 誤解：`MaxFileSec=15day` 會每 30 天整批清空。
- ✅ 正解：同時有兩個檔案，刪掉舊的還剩新的。整批清空只發生在兩個值差不多長的時候。

## 3. 大小上限和 rate limit

| 設定 | 選擇 | 沒設的後果 |
|---|---|---|
| `SystemMaxUse` | 2G | 預設是硬碟的 10%，換一台 VM 就跟著變 |
| `RateLimitIntervalSec` | 0（關掉） | 所有容器共用 `docker.service` 的額度：nginx 被狂打時，app 的註冊行被靜默丟掉 |
| `ForwardToSyslog` | no | Ubuntu 預設 yes：每一行再抄進 `/var/log/syslog`，不受大小和期限限制 |

**設計權衡**

| 優點 | 缺點 |
|------|------|
| 不用記得手動存檔 | VM 整台不見時 log 也不見（B-51） |
| 期限自動生效，隱私說明能寫明確的天數 | 留下的是每個訪客的完整 IP，不只是註冊的人 |
| 硬碟用量有上限 | 大量請求能把舊紀錄擠掉（已接受，寫在 runbook） |

**一句話記憶法**
> log 要活得比容器久，就不能放在容器裡；設了期限，還要看刪除的單位是一行還是一個檔案。

---

## 4. 上線清單（2026-12-31 隨 B-46 完成，只剩重開機後的確認）

1. VM 上先存舊 log（只有這一次）：`docker compose logs app --no-log-prefix > ~/app-before-b50.jsonl`，nginx 同樣存一份；`chmod 600`。刪除期限從檔案裡最舊的一行算 30 天，不是從存檔那天：這次是 2027-01-21 前。
2. VM 上 `mkdir -p ~/url-shortener/ops/journald`，否則 `scp` 會失敗。
3. **先**安裝 journald 設定檔，**再** `up`（runbook〈改了 nginx、compose 或 ops 檔〉）。
4. 部署後確認 `journalctl CONTAINER_NAME=url_shortener_app` 有輸出；下次 VM 重開機後，再確認重開前的行還在。

## 5. 建議的下一步

1. **下一個任務：** B-46 開放註冊。隱私說明要寫 log 的保留期限；`frontend` 容器的 log 也有完整 IP，還是 `json-file`，**沒有天數限制**，寫說明前要先處理。
2. **思考：** 如果攻擊者能把 log 擠掉，哪些線索還留在資料庫裡？

---

## 附錄：查證紀錄

- **環境：** 臨時容器，Ubuntu 24.04、systemd 255、docker-ce；本機的 Docker Desktop 不支援 journald（`journald is not enabled on this host`）。
- **每行大小：** 模擬 20 萬行 nginx log，原文 256 bytes，journal 裡約 1.17 KB。
- **到期（用秒代替天，保留 60 秒）：** `MaxFileSec=10s` 穩定留約 50 秒；`60s` 每 60 秒整批清空。真的設定檔：29 天前的檔案留下，31 天前的刪掉。
- **rate limit：** 上限取決於 journal 剩下的空間。2G 空的時候 30 秒約 35,000 行；200M 寫滿時約 17,500 行。關掉後 20 萬行全留。
- **大小上限：** 設 200M、不限速寫 30 萬行，停在 194 MB，最舊的行被刪。
- **完整追查：** 註冊兩個帳號、建一條匿名連結 → 重建 app 和 nginx → 再註冊一個。`docker compose logs` 看到 1 筆註冊，journal 看到 3 筆；兩份 runbook 的指令都從帳號追到位址，再找到 1、2、3。
- **學習者實測：** 重建後舊容器的行還在；狂寫期間的一行消失、35 秒後的留下。

---

*此筆記由 Backend Tutor（Socratic Teaching Session）生成。*
