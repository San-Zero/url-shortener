# 📚 學習筆記：在正式站打開匿名建立

> **學習日期：** 2026-12-20
> **涵蓋主題：** P5-07 — release toggle 打開的那一天、不寫入資料的部署檢查
> **學習者程度：** Intermediate

---

## 目錄
1. [部署檢查換成什麼](#1-部署檢查換成什麼step-1)
2. [smoke 測試加上匿名建立](#2-smoke-測試加上匿名建立step-2)
3. [打開開關](#3-打開開關step-3)
4. [文件跟著改](#4-文件跟著改step-4)
5. [上線：只送設定檔的部署](#5-上線只送設定檔的部署step-5)
6. [主題關聯圖](#6-主題關聯圖)
7. [建議的下一步](#7-建議的下一步)

---

## 名詞表

| 名詞 | 全名／中文 | 白話定義 | 出現在 |
|------|-----------|---------|--------|
| release toggle | 發布開關 | 程式碼先部署出去、功能用開關關著，等條件到了再打開；打開不用重新部署程式碼 | 全篇 |
| smoke 測試 | 冒煙測試 | 開機後跑一遍主要流程、只看狀態碼，確認接線沒斷；本專案是 `scripts/smoke.sh`，見 `P4.5-05` 的筆記 | §2 |
| override | 覆蓋設定檔 | 後面載入的 compose 檔蓋過前面的同名設定；正式站用 `docker-compose.prod.yaml`，還原演練多一個只在演練 VM 的檔 | §2、§3 |
| `@Valid` | Bean Validation 觸發點 | controller 參數上的標記，Spring 在呼叫方法前檢查欄位規則，不合格回 400；見 `P2` 的筆記 | §1 |
| exit 0 | 成功結束 | 指令回報「沒出錯」；`sed` 比對不到也是 0 | §3 |

---

## 1. 部署檢查換成什麼（Step 1）

---

**核心概念**
開關打開後，部署第 5 步原本的「匿名 POST 預期 401」會變成真的建出一條連結；要換成一個分得出開關狀態、但不寫入資料的檢查。

**運作原理**
- 一個請求先過授權規則（`SecurityConfig` 的 `access(…)`：能不能進來），才到 controller 的 `@Valid`（內容填得對不對），最後才寫進 DB。
- 匿名送 `{}`：開關關 → 在授權規則就被擋，`401`；開關開 → 授權放行、`@Valid` 發現 `originalUrl` 空白，`400`，到不了 DB。
- 所以只看狀態碼就分得出開關狀態，而且兩種情況都沒寫入。

**實際應用**
```
你的 curl（匿名，body 是空的 {}）
   │
   ▼
① 授權規則：匿名可以建立嗎？
   │  開關關 ──► 401（在這裡就被擋下）
   │  開關開 ──► 放行
   ▼
② @Valid：originalUrl 有填嗎？
   │  沒填   ──► 400（在這裡被擋下，還沒寫進 DB）
   ▼
③ 寫進 DB（這次到不了）
```

**設計權衡**

| 選項 | 好處 | 代價 |
|------|------|------|
| ✅ 送 `{}` 預期 `400` | 一行 `curl`、只看狀態碼、不寫入 | 只驗到授權放行；真的建立由 CI 的 smoke 涵蓋；扣 1 個自己 IP 的匿名額度 |
| 建一條再用 SQL 刪掉 | 整條路徑都驗到 | 每次部署寫入＋手動清理，忘了就留在正式站 |
| 刪掉這行 | 最省事 | VM 的開關和 `main` 不一致時沒有檢查會發現 |

**常見誤解**
- ❌ 誤解：要驗證「匿名建立開著」，就得真的建立一條。
- ✅ 正解：只要能證明請求「通過了授權、停在後面某一關」就夠了；故意送錯的內容，讓它停在驗證那一關。

**一句話記憶法**
> 部署檢查只探門，不進屋：故意填錯表格，看警衛有沒有放你到櫃台。

---

## 2. smoke 測試加上匿名建立（Step 2）

---

**核心概念**
打開開關的 PR 要讓 CI 的 smoke 跑過匿名建立：腳本加兩步、CI 的 `.env` 打開開關、還原演練的 override 也打開。

**運作原理**
- 匿名不能指定 alias，短碼要從 `201` 的回應取（`jq -r .shortCode "$body"`），再用 GET 打它，預期 `302`。
- smoke 只測 `./gradlew check` 看不到的接線（nginx、compose、環境變數）；期限 ≤ 24 小時這類規則已由單元／整合測試釘住，不在 smoke 重複。
- compose 的預設是 `${APP_ANONYMOUS_LINKS_ENABLED:-false}`：沒設就是關 → CI 的 `.env` 和本機 `.env` 都要寫這一行，漏了 smoke 停在 `anonymous create 401`。
- 還原演練的 override 也打開開關：演練要驗的是「資料還原成功」，不該因為正式站哪天關掉開關（`main` 的 `prod.yaml` 變回 `"false"`）而失敗。

**實際應用**
```bash
# 📍 Where: scripts/smoke.sh 第 7 段
# 🎯 Why: 驗證匿名建立在 nginx → app 的完整接線上能用
# ⚠️ What to notice: 沒帶 Authorization header＝匿名；短碼從回應拿
expect 201 "anonymous create" -X POST "$BASE/api/urls" \
  -H 'Content-Type: application/json' \
  -d '{"originalUrl":"https://example.com/anonymous"}'
CODE=$(jq -r .shortCode "$body")
expect 302 "anonymous redirect" "$BASE/$CODE"
```

**設計權衡**

| 選項 | 好處 | 代價 |
|------|------|------|
| ✅ 接受本機限流（一小時內第 6 次是 429，`docker compose restart app` 清空） | 改動最少；本機和正式站的限流數值相同 | 連續除錯時偶爾要多打一行指令 |
| 本機額度從 `.env` 調大 | 不會碰到 429 | 多一個設定；本機測不到真實限流 |

**常見誤解**
- ❌ 誤解：`.env.example` 加了新變數，本機就會有。
- ✅ 正解：`.env` 是當初複製的副本，不會跟著 `.env.example` 更新；本機的 `.env` 在 B-19 前建的，就沒有這個開關（這次 smoke 第一次紅在 `401` 就是這個原因）。

**一句話記憶法**
> 開關打開的那個 PR，要把每個「會跑主要流程的地方」都一起打開：CI、本機、演練。

---

## 3. 打開開關（Step 3）

---

**核心概念**
正式站的開關寫死在 `docker-compose.prod.yaml`（B-19 D10），打開就是把那一行改成 `"true"`，走 PR，不改 VM 的 `.env`。

**運作原理**
- 緊急關閉的 runbook 用 `sed` 以文字比對這一行；`sed` 比對不到時**不報錯**、檔案原封不動。
- 所以 runbook 在 `sed` 後面接 `docker compose config | grep APP_ANONYMOUS_LINKS_ENABLED`：看的是 compose 最後算出來的值，不是 `sed` 有沒有成功。

**常見誤解**
- ❌ 誤解：`sed` 沒報錯就代表改到了。
- ✅ 正解：`sed` 的 `s///` 找不到也是成功結束（exit 0）；改檔之後一定要用另一個指令看結果。

**一句話記憶法**
> 改設定的指令只負責「動手」，確認要交給另一個指令「看結果」。

---

## 4. 文件跟著改（Step 4）

---

**核心概念**
開關的狀態寫在很多份文件裡；打開的那個 PR 要把每一處「正式站關著」的說法一起改掉，不然文件會告訴下一個人錯的事實。

**運作原理**
- 改了哪些：runbook 第 5 步（`{}` → `400`＋說明）、正式站設定段（現在開、緊急關閉、重新打開走 PR）、演練「十四行 → 十六行」、Known gaps；README 的 Live 段、Features、smoke 步驟表、429 說明、Open redirect；`CLAUDE.md` 兩處（學習者同意才改：它每次 session 都會載入，寫錯會讓之後的工作照錯的做）。
- 找的方法：`git grep` 搜「off／closed on the live site」「until … turned on」這類句子，而不是憑記憶。
- 第 5 步的 `401` 不一定是錯：照〈Turn off anonymous links〉刻意關掉、`main` 也寫著關時，`401` 正是「VM 和 `main` 一致」。

**一句話記憶法**
> 檢查的預期值，對照的是 `main` 寫的狀態，不是「功能應該開著」。

---

## 5. 上線：只送設定檔的部署（Step 5）

---

**核心概念**
這次沒有新 image：`docker-compose.versions.yaml` 沒變，部署就是把 `main` 上的 `docker-compose.prod.yaml` 複製到 VM，再 `up -d --wait`。

**運作原理**
- 順序：PR 合併（CI 的 smoke 已跑過 `anonymous create 201`）→ 筆電切到 `main` 並 `scp` 檔案 → VM 上先 `docker compose config` 看算出來的值 → `up -d --wait`。
- compose 只重建「設定變了」的容器：app 的環境變數變了 → 重建（約 20 秒停機），frontend、nginx、postgres、redis 不動。
- 驗證分三層：外部 `curl`（第 5 步，`{}` → `400`）、瀏覽器（Chrome 無痕：`201`、沒有 `Authorization`、Console 沒有 `Refused`、轉址）、VM log（`Anonymous link created` 一行，`shortCode` 對得上——被檢舉時從短碼追到 IP 的線索在正式站確實存在）。

**實際應用**
```
筆電 main ──scp──► VM docker-compose.prod.yaml
                      │
                      ▼
          docker compose config  →  "true" / "false"（先看再動）
                      │
                      ▼
          docker compose up -d --wait  →  只重建 app
                      │
                      ▼
   curl {} → 400   Chrome 匿名建立 → 201   log → shortCode e
```

**常見誤解**
- ❌ 誤解：`main` 合併後，CI 建出的新 image 也要部署。
- ✅ 正解：程式碼沒變，正式站用的版本只看 `versions.yaml`；這次只送設定檔。

**一句話記憶法**
> 先看 compose 算出來的值，再讓它動手；動完從外面、瀏覽器、log 各看一次。

---

## 6. 主題關聯圖

```
B-19（匿名建立的程式碼＋開關，正式站關著）
   │  release toggle：等前端
   ▼
P5-05（前端的匿名表單）── P5-06（前端上線）
   │
   ▼
P5-07（打開）
   ├─ 部署檢查：{} → 400（不寫入）
   ├─ smoke／CI／演練：一起打開
   ├─ prod.yaml "true"（緊急關閉：runbook 的 sed＋config 確認）
   └─ 文件、CLAUDE.md
   │
   ▼
之後：濫用時〈Turn off anonymous links〉；B-11（目的地檢查）、B-02（多台機器的額度）
```

---

## 7. 建議的下一步

1. **實作：** Phase 5 的 checkbox 全部勾完 → 跑 `phase-review`（Phase 5 的品質審查），再回到 Backlog（`frontier.sh` 會列出）。
2. **閱讀：** Pete Hodgson〈Feature Toggles (aka Feature Flags)〉（martinfowler.com）——release toggle 和其他種類開關的差別，以及為什麼 release toggle 應該短命。
3. **思考：** 匿名連結打開後，第一個需要你動手的訊號會是什麼？log 裡的 `Anonymous link quota exhausted`、一封釣魚檢舉、還是 UptimeRobot？你現在看得到哪一個？

---

## 附錄：查證紀錄

- **導師查證：** 讀 `SecurityConfig`（`POST /api/urls` 的 `access(…)` 規則）與 `UrlController.createShortUrl`（`@Valid @RequestBody`）、`CreateUrlRequest`（`originalUrl` 有 `@NotBlank`）。拋棄式 compose 專案（`url-shortener:dev` image，不對外開 port，`docker compose exec app curl`）實測：開關關 → `401` `about:blank`；開關開 → `400` `/problems/validation-error`、`errors: [{"field":"originalUrl", …}]`；`urls` 表 0 列。
- **Step 2 導師查證：** 演練 override 的 `printf` 在 scratchpad 實跑，和一個最小的 base compose 檔合併（`docker compose config`），兩個變數都是 `"true"`。`bash -n scripts/smoke.sh` 通過。
- **學習者實測（Step 2）：** 本機 `.env` 沒有開關 → `scripts/smoke.sh` 前 10 行 `ok` 後 `FAIL anonymous create: expected 201, got 401`；加 `APP_ANONYMOUS_LINKS_ENABLED=true`、`docker compose up -d --wait` → 16 行 `ok`。
- **Step 3 導師查證：** runbook 的關閉 `sed` 套在 `docker-compose.prod.yaml` 副本上 → `"false"`；`docker compose -f docker-compose.yaml -f docker-compose.prod.yaml -f docker-compose.versions.yaml config`（備份變數填假值）→ `APP_ANONYMOUS_LINKS_ENABLED: "true"`、`APP_REGISTRATION_ENABLED: "false"`。
- **學習者實測（Step 5）：** PR #46（merge `31753c3`）的 smoke log：`ok   anonymous create 201`、`ok   anonymous redirect 302`。VM：`config` → 匿名 `"true"`、註冊 `"false"`；`up -d --wait` 只重建 app（`sha-2cef2e2`）。第 5 步（在 VM 上跑，經 Cloudflare）：`{"status":"UP"}`、`302`、`403`、`400`、`200`、`3`。Chrome 無痕匿名建立正常；VM log：`{"time":"2026-12-20T15:09:34Z","shortCode":"e",…}`。
