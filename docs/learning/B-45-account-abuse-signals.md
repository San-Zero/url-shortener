# 📚 學習筆記：看得到帳號的濫用警報

> **狀態：** 進行中（Step 3／5 完成）
> **學習日期：** 2026-12-28 –
> **涵蓋主題：** B-45：新帳號、帳號連結、連結目的地的警報，以及找出同一個人的其他帳號
> **學習者程度：** Intermediate（shell 是新手）

---

## 名詞表

| 名詞 | 全名／中文 | 白話定義 | 出現在 |
|------|-----------|---------|--------|
| Healthchecks.io | — | 外部監控服務：收到失敗回報，或太久沒收到回報，就寄信 | §1 |
| `abuse-signals` | 濫用訊號 | 我們在 Healthchecks.io 上的一個檢查項目，只放和濫用有關的問題 | §1 |
| exit code | 結束代碼 | 每個指令結束時留下的數字：0 是成功，其他是失敗 | §1 |
| `set -e` | — | 有指令失敗，而且沒有被 `if` 或 `\|\|` 接住，就結束腳本 | §1 |
| `ON_ERROR_STOP` | — | `psql` 的設定：SQL 一出錯就停止，並回傳失敗的 exit code | §2 |
| Safe Browsing | — | Google 的惡意網址資料庫，可以用 API 查一個網址有沒有被標記 | §2 |
| `jq` | — | 在命令列處理 JSON 的工具 | §2 |
| `pipefail` | — | `指令1 \| 指令2` 裡只要有一個失敗，整串就算失敗 | §1 |
| `requestId` | 請求編號 | app 給每個請求的唯一 id；nginx 的 log 也會記，寫成 `rid=` | §3 |
| MDC | Mapped Diagnostic Context | 自動附加到同一個請求每一行 log 的欄位 | §3 |
| journald | — | Linux 內建的系統日誌服務，可以讓容器的 log 由主機保存 | §3 |

---

## 1. 計數警報：查不到，不等於 0 筆

**核心概念**
監控腳本最危險的錯，是自己壞掉了卻回報正常。

**運作原理**
- shell 沒有 exception，失敗只留在 exit code 裡。沒有人看它，失敗就消失了。
- 腳本把每個問題加進 `abuse` 清單；清單是空的就回報正常。所以「沒有加進清單的失敗」看起來和「沒事」一樣。

PostgreSQL 停掉時，三種寫法的結果：

| 寫法 | 結果 |
|---|---|
| `anon=$(查詢 \|\| echo 0)` | 0 沒到門檻 → 回報正常，沒有人知道 |
| `anon=$(查詢)` | 腳本中途停止 → 晚一點收到「沒有回報」的信，沒有原因 |
| `if ! anon=$(查詢); then abuse+=(…)` | 這一次執行就回報失敗，信裡有原因 |

**實際應用**

```bash
# 📍 Where: ops/backup/vm-health.sh ⑤
# ⚠️ What to notice: 失敗（if !）和超過門檻（elif）是兩種問題，各有自己的訊息
if ! accounts=$(echo "select count(*) from users where created_at > now() - interval '24 hours';" \
      | docker compose exec -T postgres sh -c 'psql -v ON_ERROR_STOP=1 -U "$POSTGRES_USER" -d "$POSTGRES_DB" -At'); then
  abuse+=("cannot count new accounts")
elif [ "$accounts" -ge "$account_limit" ]; then
  abuse+=("${accounts} accounts registered in the last 24 hours (limit ${account_limit})")
fi
```

**門檻從 B-44 的上限推算**（還沒開放註冊，沒有平常的流量可以參考）

| 計數（24 小時內） | 門檻 | 為什麼 |
|---|---|---|
| 新帳號 | 12 | 一個 IP 一天最多 5 + 6 = 11 個 → 至少有兩個 IP |
| 帳號建立的連結 | 40 | 每個帳號一天 10 條 → 至少有 4 個帳號 |

兩個計數互補：一個 IP 開 11 個帳號，不會觸發第一個；每個帳號用滿就是 110 條，會觸發第二個。
3 個以下的帳號每天用滿，兩個都不會響，要靠檢查目的地（Step 2）。

**設計權衡**

| 優點 | 缺點 |
|------|------|
| 門檻低，濫用早點知道 | 正常使用變多時會誤報，要用環境變數調高 |
| 從資料庫計數，重建容器也不會歸零 | 每 30 分鐘才查一次 |

**常見誤解**
- ❌ 誤解：有了 `if !`，檢查寫錯就會被發現。
- ✅ 正解：`if !` 只接得住「查不到」。條件寫錯（`is null` 沒改成 `is not null`）時，查詢成功並回答 0。要放進剛好到門檻的資料，看它真的回報失敗，才抓得到。

**一句話記憶法**
> 沒看過它響的警報，不算警報。

---

## 2. 檢查連結的目的地：失敗會從哪裡漏掉

**核心概念**
每多一個步驟，就多一個「壞掉卻回報正常」的地方，每一步都要有人看它的失敗。

**運作原理**

```
PostgreSQL ──► links ──► jq 切批 ──► curl 問 Google ──► jq 讀回應 ──► flagged ──► report
               (JSON)    每批 500                       網址換成短碼
```

- 只查 7 天內建立、還活著的連結，加上兩個根網址。Google 可能過幾天才標記，所以同一條要重複查。
- 切批前用 `unique` 去掉重複的網址；`links` 保留全部短碼，所以同一個網址的每個短碼都會列出來。
- `flagged-links` 是獨立的檢查項目。Healthchecks.io 只在變成失敗的那一刻寄信，和計數放在一起會被蓋掉。

**實際應用**：這一步遇到的四種靜默失敗

| 寫法 | 為什麼沒有聲音 | 修法 |
|---|---|---|
| `done < <(jq …)` | `< <(…)` 裡的 exit code 不會傳出來，迴圈跑 0 次 | 先 `if ! batches=$(jq …)`，再 `done <<< "$batches"` |
| `echo "SQL" \| psql` | 從標準輸入讀 SQL 時，SQL 出錯的 exit code 仍是 0 | `psql -v ON_ERROR_STOP=1` |
| Google 回空的內容 | `jq` 沒有東西可讀，不算錯誤 | 檢查真的有讀到回應 |
| `expires_at < now()` | 查詢成功，只是查到另一批連結 | 用已知答案的資料驗證 |

**設計權衡**

| 決策 | 接受了什麼 |
|---|---|
| 只查 7 天 | 一週後才被標記的漏掉，靠檢舉信箱補 |
| 一批失敗就停止 | 這次沒查完，信裡會寫；30 分鐘後再查 |
| 信裡只放短碼 | 要自己查目的地，但不會把釣魚網址寄給自己 |
| 問 Google | 完整的目的地網址會送出去，要寫進隱私說明（B-46） |

**常見誤解**
- ❌ 誤解：`break` 之後，前面查到的結果就沒了。
- ✅ 正解：`break` 只離開迴圈，`flagged` 裡已經有的還在，會一起回報。
- ❌ 誤解：修好之後，正常的情況跑對了就代表修正有效。
- ✅ 正解：SQL 正確時，有沒有 `ON_ERROR_STOP` 結果都一樣。要弄壞一次，才看得出修正在不在。

**一句話記憶法**
> 「沒有找到問題」和「沒有去找」，要看起來不一樣。

---

## 3. 註冊紀錄：從帳號找到 IP

**核心概念**
註冊成功時留一行 log，之後才能從帳號查到 IP，再找出同一個 IP 的其他帳號。

**運作原理**

```
app log:    newUserId=42   requestId=abc
                                │
nginx log:  203.0.113.7  POST /api/auth/register  201  rid=abc
                │
                └─► 同一個 IP 的其他 201 ──► 它們的 rid ──► 其他帳號的 id
```

- app 知道帳號 id，nginx 知道 IP，靠 `requestId` 連起來，兩邊的 log 都要在。
- log 跟著容器走：重建容器時一起刪掉。每次部署都會重建 app。

**實際應用**

```java
// 📍 Where: UserService.register 的結尾
// ⚠️ What to notice: 寫在 catch 之後，走到這裡就代表 INSERT 成功；id 從 savedUser 拿，user 的 id 還是 null
log.atInfo()
        .setMessage("Account registered")
        .addKeyValue("newUserId", savedUser.getId())
        .log();
```

- 欄位不能叫 `userId`：請求帶 access token 時會和 MDC 撞名，整行 log 會消失。
- 兩個請求同時註冊同一個 email：都通過 `existsByEmail`，輸家在 `save` 被 UNIQUE 擋下，從 `catch` 丟例外離開，所以只有 1 行。

**設計權衡**

| 做法 | 接受了什麼 |
|---|---|
| 寫 log，重建前手動存檔（現在） | 要記得存；存檔含完整 IP，要定期刪 |
| log 交給主機保存（B-50，journald） | 要改正式站設定；VM 壞了就沒了 |
| 遮罩過的 IP 存進 `users`（沒選） | 多一種個資、要 migration；同網段的人混在一起 |

**常見誤解**
- ❌ 誤解：log 只是給人看的，不用測。
- ✅ 正解：runbook 靠欄位名稱查資料，改名或刪掉時註冊仍回 201，只有測試會發現。
- ❌ 誤解：同一個 IP 就是同一個人。
- ✅ 正解：學校、公司、行動網路會共用 IP。先看連結，再決定停不停權。

**一句話記憶法**
> 出事那天才發現沒有紀錄，就補不回來了。

---

## 附錄：查證紀錄

- **導師實測（2026-12-28）：** 臨時的 PostgreSQL 16 加上假的 `docker` 和 `curl`，跑完整的 `vm-health.sh`：空資料庫、11 個帳號＋39 條連結 → 正常；12 個帳號、40 條連結 → `/fail`；資料庫停掉 → 兩個檢查項目都 `/fail`。
- **導師實測（2026-12-28，Step 2）：** 假的 `curl`：兩條連結指向同一個被標記的網址、根網址被標記、403、不是 JSON、空的內容、切批寫錯、1,701 個網址（4 個請求，最大約 1 MB）、五個 SQL 全部弄壞。沒有真的問過 Google，配額和 1 MB 的請求收不收都還沒確認。
- **學習者實測（2026-12-28）：** 本機資料庫：`from urlz` 時，加 `ON_ERROR_STOP` 前回報正常，加了之後 `cannot list links to check`。
- **Step 3（2026-12-29）：** `RegistrationLogIntegrationTest` 兩個測試先紅（預期 1 行、實際 0 行），加了 log 之後轉綠；導師重跑 `./gradlew check`：429 個測試、0 個失敗。
