# 📚 學習筆記：在 CI 擋下「改了已套用的 migration」

> **學習日期：** 2026-12-24
> **涵蓋主題：** B-33——`git diff` 的狀態字母、merge commit 的兩個 parent、淺層複製、`$(…)` 怎麼吞掉失敗、檢查要看它紅一次也綠一次
> **學習者程度：** Intermediate

---

## 目錄
1. [哪些改動要擋](#1-哪些改動要擋)
2. [跟哪個版本比](#2-跟哪個版本比)
3. [失敗不能變成綠燈](#3-失敗不能變成綠燈)
4. [檢查放在哪裡、什麼時候跑](#4-檢查放在哪裡什麼時候跑)
5. [主題關聯圖](#5-主題關聯圖)
6. [建議的下一步](#6-建議的下一步)
7. [附錄：查證紀錄](#附錄查證紀錄)

---

## 名詞表

| 名詞 | 全名／中文 | 白話定義 | 出現在 |
|------|-----------|---------|--------|
| migration | 資料庫遷移檔 | `V1__…sql` 這種依版本號執行、每個只跑一次的 SQL 檔（見 P2.5-05 筆記） | §1 |
| checksum | 校驗碼 | Flyway 用檔案內容算出的數字，用來發現檔案被改過（見 P2.5-05 筆記） | §1 |
| merge commit | 合併提交 | 把兩條線合在一起的 commit，有兩個 parent | §2 |
| parent | 上一個 commit | `HEAD^1` 是第一個 parent，`HEAD^2` 是第二個 | §2 |
| shallow clone | 淺層複製 | 只下載最近幾個 commit，不下載完整歷史 | §2 |
| exit code | 結束代碼 | 指令結束時回報的數字，0 是成功，其他是失敗 | §3 |
| stderr | 標準錯誤輸出 | 錯誤訊息走的輸出，`$(…)` 不會收進來 | §3 |

---

## 1. 哪些改動要擋

**核心概念**
`main` 上已有的 migration 不能修改、刪除、改名；新增的可以。

**運作原理**
- CI 每次都從空資料庫開始，沒有舊的 checksum 可以比對，所以 `test` 和 `smoke` 都是綠的。錯誤要到正式站啟動時才出現，那時 app 已經起不來。
- `git diff --name-status` 每個檔案印一行「狀態＋檔名」，`--diff-filter=MDR` 只留下要擋的三種。
- 例外更麻煩：刪掉「版本號最大」的那個檔，Flyway 預設當成未來版本而略過（見 P2.5-05），app 照常啟動、不會報錯。這種情況只有 CI 這道檢查看得到。

| 字母 | 意思 | 處理 |
|---|---|---|
| `A` | 新增 | 放行 |
| `M` | 修改 | 擋 |
| `D` | 刪除 | 擋 |
| `R` | 改名 | 擋 |

**常見誤解**
- ❌ 誤解：改名時舊檔不見了，所以 `MD` 就擋得住。
- ✅ 正解：Git 把「舊檔消失＋內容很像的新檔」合併成一行 `R`，不會另外印 `D`。漏了 `R` 就是綠燈。

**一句話記憶法**
> 只有 `A` 可以過。

---

## 2. 跟哪個版本比

**核心概念**
比「合併後」和「合併前的 `main`」，也就是 `HEAD` 和 `HEAD^1`。

**運作原理**

PR 觸發 CI 時，`actions/checkout` 預設拿到 GitHub 暫時做出來的 merge commit，不是你的 branch：

```
main      ──●──────── M        M = HEAD^1（合併前的 main）
             \         \
              \         H      H = HEAD（合併後）
               \       /
PR branch       ●──── P        P = HEAD^2（PR 的最後一個 commit）
```

- 跟 `HEAD^2` 比：兩邊的 `V1` 都是改過的版本，沒有差異，永遠是綠的。
- 跟 `HEAD^1` 比：看到的是「這個 PR 對 `main` 做了什麼」。
- 只比兩個端點，不看中間的 commit。所以同一個 PR 新增 `V7` 之後再修改它，仍然是 `A`。
- `fetch-depth` 預設是 1，只有 `HEAD`，沒有 parent。要設成 2 才有 `HEAD^1`。

**一句話記憶法**
> 先確認比的是誰，再確認手上有沒有它。

---

## 3. 失敗不能變成綠燈

**核心概念**
指令失敗和「什麼都沒找到」的輸出都是空的，腳本要分得出來。

**運作原理**（`fetch-depth: 1`，找不到 `HEAD^1`）

| 步驟 | 包在 `if [ -n "$(git diff …)" ]` 裡 | 先存 `changed=$(git diff …)` |
|---|---|---|
| `git diff` 失敗 | exit code 128 | exit code 128 |
| `fatal: …` 印到 stderr | 只出現在 log | 只出現在 log |
| 有人檢查 exit code 嗎 | 沒有，被丟掉 | 有，這一行就算失敗，`set -e` 讓腳本停下來 |
| 結果 | 文字是空的 → **綠燈** | **紅燈** |

**實際應用**
```bash
# 📍 Where: scripts/check-migrations.sh
# ⚠️ What to notice: changed= 自己單獨一行
set -euo pipefail
cd "$(dirname "$0")/.."

base=${1:-HEAD^1}
dir=backend/src/main/resources/db/migration/
changed=$(git diff --diff-filter=MDR --name-status "$base" HEAD -- "$dir")
```

- `cd` 到 repo 根目錄：`--` 後面的路徑從目前的資料夾算起，在別處執行會什麼都比不到。
- `-- "$dir"`：少了它就會比對整個 repo，任何改到既有檔案的 PR 都會紅。
- `--name-status` 而不是 `--name-only`：改名時後者只印新檔名，看不出被動到的是哪個舊檔。

**常見誤解**
- ❌ 誤解：`git diff` 失敗了，這一步自然是紅燈。
- ✅ 正解：要看它寫在哪裡。包在 `[ … ]` 裡面的失敗沒有人檢查。

**一句話記憶法**
> 先存變數，再判斷。

---

## 4. 檢查放在哪裡、什麼時候跑

| 決定 | 選了什麼 | 為什麼不選另一個 |
|---|---|---|
| push 到 `main` 時 | 跟 PR 跑同一個檢查 | 加 `if:` 跳過的話，條件寫錯時檢查會靜靜消失，繞過 PR 的 push 也沒人查 |
| 位置 | 寫成腳本，由 `test` 在 Gradle 之前呼叫 | 直接寫在 `ci.yml` 就不能在本機跑；放 `smoke` 會連無關的前端 image 一起擋 |

push 到 `main` 時不用改指令：本專案只用 merge commit 合併，`HEAD^1` 剛好是合併前的 `main`。

**設計權衡**

| 優點 | 缺點 |
|------|------|
| 錯誤在 PR 上幾秒就看到，不用等到正式站啟動 | 真的要破例改舊檔時，PR 和 `main` 都會紅，`image` 不會 build |
| 本機和 CI 跑同一支腳本 | 靠 merge commit：改用 rebase 合併的話，push 時只會查到最後一個 commit |
| 少了 `fetch-depth: 2` 會大聲失敗 | 資料夾路徑寫在腳本裡，migration 搬家時要一起改，否則之後什麼都比不到 |

---

## 5. 主題關聯圖

```
P2.5-05  Flyway checksum ──► 正式站啟動時才發現
                                    │ 提前
                                    ▼
B-33  PR ──► test job ──► check-migrations.sh ──► 紅燈，列出檔名
                                    │
B-35  「沒紅過的規則，不知道有沒有在工作」 ◄── 同一個驗收方法
                                    │
                                    ▼
B-25  停權帳號：下一個可能新增 migration 的任務
```

---

## 6. 建議的下一步

1. **實作（下一個任務）：** B-25，停權帳號。重新開放註冊之前必須完成。
2. **閱讀：** [git diff](https://git-scm.com/docs/git-diff)、[actions/checkout](https://github.com/actions/checkout)
3. **思考：** 還有哪些檢查，在「失敗」和「沒有問題」時看起來一樣？

---

## 附錄：查證紀錄

- **版本：** `actions/checkout` v7.0.1
- **導師查證：** 暫存 repo 用深度 1 和 2 各跑過兩種寫法，結果如 §3；暫存 clone 跑過修改、刪除、改名（紅）和新增（綠）。
- **學習者實測：** 用完就丟的 PR #58（沒有合併）。改 `V1` → `test` 在 `Check database migration` 失敗，列出 `M … V1__create_tables.sql`；還原 `V1`、分兩個 commit 新增並修改 `V7` → 整個 `test` 通過。
- **沒有在 CI 上跑過的：** 刪除、改名，以及 push 到 `main` 的情況（下一次合併時會第一次執行）。

---

*此筆記由 Backend Tutor（Socratic Teaching Session）生成。*
