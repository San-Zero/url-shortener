# 📚 學習筆記：正式站的清理與註冊開關——外流的密碼、改正式資料、fail closed

> **學習日期：** 2026-11-07 – 11-08（一堂課完成；跳過暖身）
> **涵蓋主題：** B-17：上線後的風險怎麼排優先（機率 × 損失、隱匿式安全）、外流密碼的處理、在正式資料庫上安全地改資料（盤點、交易、保險條件、驗收）、
> FK `ON DELETE SET NULL` 與孤兒列、alias 永不釋放的後果、什麼時候要清快取；註冊開關：預設值（fail closed）、關閉時的錯誤契約、檢查放哪一層與順序、
> 「會安靜壞掉」的測試、本機與正式站的設定（compose 合併）、驗收時「通過的理由」、下架別人的連結；被否決的提案：匿名建立（B-19）
> **學習者程度：** Intermediate（Phase 1–4 全部完成）；維運是第一次
>
> **成果：** 正式站手動清理（`/hello` 移到真帳號、刪除 `smoke@example.com`）；`04e191c` `feat(auth): close public registration by default`
> （PR #12 → `sha-413557d` 已部署，外網註冊回 403）；`49ee957` `docs: document closed registration and link takedown, add B-18 and B-19`

---

## 目錄
0. [整條線（先看這張）](#0-整條線先看這張)
1. [B-17 在解決什麼：從只有自己用到公開](#1-b-17-在解決什麼從只有自己用到公開)
2. [風險怎麼排優先：機率 × 損失](#2-風險怎麼排優先機率--損失)
3. [外流的密碼：當作已經外洩](#3-外流的密碼當作已經外洩)
4. [在正式資料庫上改資料](#4-在正式資料庫上改資料)
5. [`ON DELETE SET NULL` 與孤兒列](#5-on-delete-set-null-與孤兒列)
6. [`/hello` 為什麼不能重建](#6-hello-為什麼不能重建)
7. [用 SQL 改資料後，什麼時候要清快取](#7-用-sql-改資料後什麼時候要清快取)
8. [註冊開關的預設值：fail closed](#8-註冊開關的預設值fail-closed)
9. [關閉時回什麼：403 與自己的 type](#9-關閉時回什麼403-與自己的-type)
10. [檢查放哪一層，為什麼一定是第一行](#10-檢查放哪一層為什麼一定是第一行)
11. [測試要釘住「會安靜壞掉」的地方](#11-測試要釘住會安靜壞掉的地方)
12. [本機打開、正式站關閉：compose 合併](#12-本機打開正式站關閉compose-合併)
13. [驗收：通過的理由是什麼](#13-驗收通過的理由是什麼)
14. [下架別人的連結](#14-下架別人的連結)
15. [被否決的提案：匿名建立](#15-被否決的提案匿名建立)
16. [決策總表](#16-決策總表)
17. [地雷與導師失誤](#17-地雷與導師失誤)
18. [主題關聯圖](#18-主題關聯圖)
19. [建議的下一步](#19-建議的下一步)
- [附錄：查證紀錄](#附錄查證紀錄)

---

## 名詞表

本篇第一次出現的專有名詞與縮寫。舊筆記定義過的詞寫「見 [筆記檔名]」。

| 名詞 | 全名／中文 | 白話定義 | 出現在 |
|------|-----------|---------|--------|
| 維運 | operations | 服務上線後，讓它保持安全、可用的日常工作 | §1 |
| smoke test | 冒煙測試 | 上線後先打一個最簡單的請求，確認系統至少沒「冒煙」 | §1 |
| 瀏覽器黑名單 | 例：Google Safe Browsing | Chrome、Firefox、Safari 共用的危險網址清單；被列入後，點連結會先看到紅色警告頁 | §1 |
| 風險 | risk | 發生的機率 × 發生之後的損失 | §2 |
| security through obscurity | 隱匿式安全 | 只靠「別人不知道」來保護；秘密一洩漏保護就沒了，而且你不知道何時洩漏 | §2 |
| FK | foreign key，外鍵 | 這一欄的值一定是另一張表某一列的 id | §5 |
| `ON DELETE` | — | 被 FK 指到的那一列刪掉時，這一欄怎麼辦（`CASCADE` 跟著刪、`SET NULL` 清空、預設擋下來） | §5 |
| 孤兒列 | orphan row | 父列被刪掉後，指向它的那欄變成空的資料列 | §5 |
| psql 互動模式 | — | 進去後一行一行下 SQL；`;` 才送出，`\q` 離開；提示字元 `=*#` 代表在交易裡、還沒 commit | §4 |
| `read -rs` | — | 從鍵盤讀一行存進變數；`-s` 不顯示、`-r` 反斜線不跳脫。歷史檔只記到變數名 | §3 |
| fail closed／fail open | — | 設定缺漏或出錯時，系統預設拒絕（closed）還是放行（open） | §8 |
| 403 Forbidden | — | 伺服器懂這個請求但拒絕執行；換一組帳密重試也沒用（RFC 9110 §15.5.4） | §9 |
| HEAD | HTTP 方法 | 只要回應的 header、不要 body。`curl -I` 送的就是它 | §13 |
| relaxed binding | 寬鬆綁定 | Spring Boot 把環境變數 `APP_REGISTRATION_ENABLED` 自動對應到屬性 `app.registration.enabled` | §12 |
| `YamlPropertySourceLoader` | — | Spring Boot 的 YAML 讀取器；可以不啟動 Spring，直接把 yaml 讀成 key → value | §11 |
| `verifyNoInteractions` | Mockito | 斷言某個 mock 完全沒有被呼叫過 | §11 |
| 下架 | takedown | 讓一條（別人的）連結停止轉址 | §14 |
| 列舉 | enumeration | 靠回應差異一個個試出哪些 email 註冊過（見 `P3.5-03-auth-rate-limiting.md`） | §10 |
| cache-aside、TTL | — | 見 `P2-06-redis-cache-service.md` | §7 |

---

## 0. 整條線（先看這張）

```
問題 1：smoke 密碼外流 → 只影響 demo 連結 → Step 1 在 VM 上手動處理（不改程式）
  1a 盤點 → 1b 註冊真帳號 → 1c 交易內改 /hello 的擁有者 → 1d 刪 smoke → 1e 外網驗收

問題 2：任何人能註冊 = 任何人能在你的網域建轉址 → Step 2 決策、Step 3 實作
  決策：關掉（開關屬性）、預設關、403 registration-closed、檢查在 UserService 第一行
  測試：順序（verifyNoInteractions）、handler 對應、預設值（讀 yaml）
  設定：本機 .env.example 打開；正式站 prod compose 寫死 false
  部署：PR #12 → sha-413557d → printenv false、/hello 302、註冊 403

問題 3：文件 → README、deploy（含「下架一條連結」）、CLAUDE.md、B-18、B-19
```

---

## 1. B-17 在解決什麼：從只有自己用到公開

---

**核心概念**
P4-06 之前只有你連得到這個服務；P4-06 之後全世界都連得到，網址還寫在 README 上。B-17 處理「變成公開」後冒出來的兩個問題。

**運作原理**
- **問題 1：** P4-06 冒煙測試建的 `smoke@example.com`，密碼打在對話裡。登入它的人能停用 `/hello`（README 叫大家點的連結）、看它的統計。
- **問題 2：** 註冊是開放的，而建立短網址只要登入。詐騙集團喜歡短網址：把釣魚網站藏在一個看起來正常的網域後面。

```
scammer ──register──► url.sanzero.me/abc ──302──► fake bank login page
                              │
victims click ◄── SMS / email ┘
                              │
Google Safe Browsing finds it ──► marks url.sanzero.me as dangerous
                              │
interviewer clicks /hello ◄───┘  sees a red warning page
```

- 共同點：帳號建立在你的網域上，所以你要為那個帳號做的事負責。受損的是網域的**信譽**——被列入黑名單後，正常的 `/hello` 也會先跳警告頁；檢舉信也可能寄到 Cloudflare／AWS。

**實際應用：哪個問題比較急？**

| 拿到 smoke 密碼的人能做的事 | 拿到 smoke 密碼 | 自己註冊新帳號 | 原因 |
|------|:-:|:-:|------|
| 建立轉址 | ✅ | ✅ | 任何登入的人都能 `POST /api/urls` |
| 停用／看統計 `/hello` | ✅ | ❌ | `deactivate` 與 stats 都檢查 `Url.isOwnedBy` |
| 看別人的連結 | ❌ | ❌ | 沒有列表 endpoint（`GET /api/urls` 是 B-04） |

→ 外流的密碼額外給的只有 `/hello`；最危險的「建轉址」是**任何人**都做得到 → 問題 2 比較大。問題 1 還是先做：它要趁註冊還開著時做（真帳號要註冊得進去）。

**常見誤解**
- ❌ 誤解：帳號被盜就能看到所有使用者的資料（學習者第一題答 C）。
- ✅ 正解：要看系統**實際有哪些 endpoint**、每個 endpoint 檢查什麼。這個專案每條連結不是公開轉址就是 owner-only。

**一句話記憶法**
> 上線改變的不是程式，是「誰連得到」；先問每個帳號能做什麼，再排優先。

---

## 2. 風險怎麼排優先：機率 × 損失

---

**核心概念**
**風險 ＝ 機率 × 損失。** 不是每個風險都要馬上處理；但要知道機率會在什麼時候改變。

**運作原理**
- 學習者質疑：「這個服務被發現的機率本來就低，需要現在想嗎？」——合理。用證據檢查：nginx log 第一欄是真實來源 IP（P4-06 的 `realip`）。

```bash
docker compose logs nginx --no-log-prefix | awk '{print $1}' | sort | uniq -c | sort -rn | head -20
```

  結果只有學習者自己（`1.173.174.104`）和 VM 自己的 Elastic IP（從 VM 打公開網址，經 Cloudflare 繞回來）。⚠️ `docker compose logs` 只看得到**這個容器建立之後**的 log。
- 但「沒公布」≠「找不到」：**security through obscurity** 的問題是洩漏時間點你不知道。這次的洩漏時間點甚至是已知的：

```
repo private ──► repo public (for interviewers) ──► README line 5 shows the URL
                                                    │
                       bots that scrape GitHub ◄────┘
```

**設計權衡**

| | 機率 | 損失 | 結論 |
|---|---|---|---|
| 現狀（註冊開著、沒人知道網址） | 低（log 證據） | 高：網域被標記、解除要時間、履歷連結變紅 | 不急，但 repo 轉 public 之前用低成本的開關先關掉 |
| 新增匿名建立 | **功能的前提就是陌生人會來** | 同上 | 「機率低」不成立（§15） |

**常見誤解**
- ❌ 誤解：沒公布網址，就不需要防護。
- ✅ 正解：「別人不知道」可以當**排優先的依據**，不能當**防護**。要寫下觸發條件（這裡：repo 轉 public）。

**一句話記憶法**
> 機率低可以晚點做，但要知道「機率會在哪一天跳上來」。

---

## 3. 外流的密碼：當作已經外洩

---

**核心概念**
密碼只要寫進密碼管理器以外的地方，就當作已經外洩：副本（備份、截圖、同步）追蹤不完，換掉卻很便宜。

**運作原理**
- 「對話紀錄」：P4-06 那堂 Claude Code 對話。存在學習者電腦的 `~/.claude/projects/-home-let02-Projects-url-shortener/*.jsonl`（一行一則訊息），內容也送到 Anthropic 處理。**不在 git 裡**（導師查過整個歷史，只有 email）。
- 實際風險不高（看得到的人＝能登入電腦或 Claude 帳號的人、你分享過的對象），但處理成本很低。
- 同一條規則適用於 VM 的 `.env`：`JWT_SECRET` 外洩比 smoke 密碼嚴重得多（任何人能偽造任何帳號的 token）。

**實際應用：建立真帳號時不重蹈覆轍**

```bash
# 筆電
read -rs PW          # 從密碼管理器貼上；畫面不顯示，歷史檔只記到 $PW
curl -sS -X POST https://url.sanzero.me/api/auth/register \
  -H 'Content-Type: application/json' \
  -d "{\"email\":\"<你的 email>\",\"password\":\"$PW\"}"
unset PW
```

- 密碼只用英數字：`"`、`\` 會弄壞手組的 JSON。
- 回應只貼結果、不貼指令。

**一句話記憶法**
> 密碼出了密碼管理器就算外洩；換比追便宜。

---

## 4. 在正式資料庫上改資料

---

**核心概念**
沒有 API 可用時，直接用 SQL 改正式資料是常見的維運動作。風險是「沒有驗證、沒有測試、`WHERE` 寫錯會改到別列」——用固定流程壓下來。

**運作原理（業界修資料的標準流程）**
1. **先盤點**（只讀）：知道現在有什麼，也順便確認有沒有陌生人。
2. **包在交易裡**：`BEGIN` … `COMMIT`；中途 `ERROR` → 交易中止，後面每條都 `current transaction is aborted`（P3.5-04）→ `ROLLBACK` 重來。
3. **先 `SELECT` 看會改到哪幾列**。
4. **保險條件**：`WHERE` 多加一個「應該成立的現況」，不成立就是 0 列、不會改錯。
5. **確認影響列數**（`UPDATE 1`）才 `COMMIT`。
6. **從使用者的角度驗收**：DB 的 `SELECT` 只證明資料改了，不證明 API 認得。

**實際應用（Step 1c、1d 實際跑過的）**

```bash
# VM：$POSTGRES_* 只存在容器裡 → 單引號交給容器內的 sh 展開
docker compose exec postgres sh -c 'psql -U "$POSTGRES_USER" -d "$POSTGRES_DB"'
```

```sql
BEGIN;
SELECT id, email FROM users ORDER BY id;                                   -- 1 smoke、2 你
UPDATE urls SET user_id = 2 WHERE custom_alias = 'hello' AND user_id = 1;  -- UPDATE 1
SELECT id, short_code, custom_alias, user_id FROM urls ORDER BY id;        -- hello → 2
COMMIT;

BEGIN;
SELECT id, short_code, custom_alias FROM urls WHERE user_id = 1;           -- (0 rows)：不會產生孤兒列
DELETE FROM users WHERE id = 1 AND email = 'smoke@example.com';            -- DELETE 1
COMMIT;
```

- `AND user_id = 1`、`id = 1 AND email = ...`：兩個條件都對得上才動手。
- **id 寫死，不用子查詢** `(SELECT id FROM users WHERE email = '...')`：email 打錯 → 子查詢回 `NULL` → `UPDATE` 照樣成功 → `user_id` 被設成 `NULL`（孤兒列）。寫死一個親眼看過的 id 比較安全。
- 驗收：`GET /hello` → 302；用真帳號登入後 `GET /api/urls/hello/stats` → 200（證明 `isOwnedBy(2)` 成立）。

**設計權衡：`/hello` 怎麼「移」**

| | X：SQL 改擁有者（學習者選） | Y：換新 alias |
|---|---|---|
| README 連結 | 不變 | 四份文件都要改；`/hello` 變 410 |
| 點擊紀錄 | 保留 | 從 0 開始 |
| 風險 | 繞過 API → 用上面的流程壓 | 全走 API |
| `hello` | 繼續用 | 永遠被佔著沒人用 |

**刪除 vs 鎖住：** `users` 沒有「停用」欄位，鎖住要 migration ＋程式；smoke 已經不擁有任何連結 → 刪掉不留痕跡。舊 JWT 15 分鐘就過期，早已失效。

**一句話記憶法**
> 改正式資料：先看、包交易、加保險條件、數影響列數、從外面驗收。

---

## 5. `ON DELETE SET NULL` 與孤兒列

---

**核心概念**
`urls.user_id BIGINT REFERENCES users (id) ON DELETE SET NULL`（V1）：使用者被刪，他的連結留下來、擁有者欄位清成 `NULL`。

**運作原理**

```java
// 📍 domain/model/Url.java
public boolean isOwnedBy(Long userId) {
    return userId != null && userId.equals(this.userId);  // this.userId 是 null → 誰比對都是 false
}
```

推論：擁有者 `NULL` → 誰來比對都不相等 → 停用、看統計一律 403（P3-02 的「預設拒絕」，設計是對的）→ 這一列從此只能用 SQL 處理。

| 跳過 1c 直接刪 smoke | 結果 |
|---|---|
| `/hello` 轉址 | 照常 302 |
| 停用／統計 | 任何人 403 |
| 唯一的出路 | VM 上下 SQL |

**常見誤解**
- ❌ 誤解：「管理員可以刪」（學習者回答）。
- ✅ 正解：這個專案**沒有管理員角色**。今天的「管理員」就是你本人＋VM 上的 SQL（§14）。

**一句話記憶法**
> 先移交、再刪人；`SET NULL` 留下的是一條誰都管不了的連結。

---

## 6. `/hello` 為什麼不能重建

---

**核心概念**
B-17 原文寫「用真帳號建立 `/hello`」——**做不到**：P4-04 定案停用的 code 永不釋放，而 `UrlService` 建 alias 前查的是 `existsByCustomAlias`（存不存在），不是「有沒有在用」。

**運作原理**
- 真帳號 `POST /api/urls {"customAlias":"hello"}` → 409 `/problems/duplicate-alias`，不管 smoke 刪了沒、`/hello` 停用了沒。
- 釋放 code 需要 P3.5-01 的 code 登記表，否則同一字串可能指向兩個不同的 URL。

**常見誤解**
- ❌ 誤解：舊的擁有者刪掉，alias 就空出來了。
- ✅ 正解：alias 綁的是**那一列**，列還在就一直佔著。

**一句話記憶法**
> code 跟著列走，不跟著人走。

---

## 7. 用 SQL 改資料後，什麼時候要清快取

---

**核心概念**
**只有改到快取裡有存的欄位，才需要清快取。**

**運作原理**

```java
// 📍 infrastructure/cache/RedisCacheService.java:113
private record CachedUrl(Long id, String originalUrl) {}   // 只有這兩個欄位
```

| 路徑 | 讀哪裡 | 改擁有者後 |
|------|--------|-----------------|
| `GET /hello` | 先查快取（`resolveForRedirect`） | 用不到擁有者，不受影響 |
| `GET /api/urls/hello/stats` | 資料庫（`findByCodeIncludingExpired`） | 看到新擁有者 |
| `DELETE /api/urls/hello` | 資料庫（`findByCodeIncludingExpired`） | 看到新擁有者 |

| SQL 修改 | 要清快取？ | 原因 |
|---|---|---|
| `UPDATE urls SET user_id = ...` | ❌ | 快取裡沒有擁有者 |
| `UPDATE urls SET original_url = ...` | ✅ 兩個 key | 舊目的地最多再轉 12 小時（`url:v2:hello` 和 `url:v2:b`） |
| `UPDATE urls SET is_active = false` | ✅ 兩個 key | 命中快取時不檢查狀態，照樣轉址（§14 實測） |
| `UPDATE users SET email = ...` | ❌ | 不在快取裡 |

**常見誤解**
- ❌ 誤解：直接改 DB 之後一律要清快取（學習者一開始覺得 A、B 都對）。
- ✅ 正解：看快取的**值的形狀**。P4-04 讓快取只存轉址需要的東西，所以擁有權檢查一律走 DB——這正是改擁有者不用清的原因。

**一句話記憶法**
> 快取裡沒有的欄位，改了也不會過時。

---

## 8. 註冊開關的預設值：fail closed

---

**核心概念**
`app.registration.enabled` **預設 `false`**。預設值要選「忘了設定時，壞得大聲」的那一邊。

**運作原理**

| | 忘了設定時壞在哪 | 誰會發現、什麼時候 |
|---|---|---|
| A 預設開 | **正式站**：註冊照常可用 | **沒有人**；看起來一切正常，直到網域被標記 |
| B 預設關 | **本機和 CI**：註冊回 403 | **你自己，馬上**：Quick start 失敗、整合測試變紅 |

- 學習者先選 A：「註冊本來就應該有，有特殊需要才關」——一種合理的觀點（預設反映正常行為，Spring Boot 大多這樣設計）。差別不在麻煩，在**出錯時是安靜還是大聲**；P3-04「預設 JSON log」是同一個理由。
- 業界：GitLab 原本預設開放註冊，**13.6 起新安裝的實例預設要管理員核准新註冊**；GitLab Dedicated 預設關閉註冊。文件的理由：沒有限制時，任何造訪你網域的人都能註冊。
- 學習者改選 B，理由之一：和 `springdoc.api-docs.enabled:false` 統一。

**實際應用**

```yaml
# 📍 application.yaml
app:
  registration:
    # 預設關（fail closed，B-17）：忘了設定時壞在本機（註冊 403，馬上發現），而不是正式站安靜地開放。
    # 本機用 .env 的 APP_REGISTRATION_ENABLED=true 打開
    enabled: false
```

```java
// 📍 UserService 建構子：yaml 那行被刪掉也一樣是關
@Value("${app.registration.enabled:false}") boolean registrationEnabled
```

**設計權衡**

| 優點 | 缺點 |
|------|------|
| 正式站什麼都不設也是關的；換部署方式（Raspberry Pi、B-13）也不會安靜地打開 | 本機、測試、Quick start 都要記得打開（`.env.example`、`IntegrationTestBase`） |

**常見誤解**
- ❌ 誤解：預設值應該反映「大多數時候的用法」。
- ✅ 正解：對**安全相關**的開關，預設值要反映「忘了設定時，哪一邊的損失比較小、比較容易被發現」。

**一句話記憶法**
> 要壞就壞在看得見的地方。

---

## 9. 關閉時回什麼：403 與自己的 type

---

**核心概念**
關閉時回 **403 `/problems/registration-closed`**，title 固定 `"Registration Closed"`，`detail` 是自己寫的固定文字。

**運作原理**

| 選項 | 為什麼（不）選 |
|---|---|
| ✅ 403 ＋ 新 type | 403＝懂這個請求但拒絕，換帳密也沒用；有自己意義的錯誤就給自己的 type（P4-03） |
| ❌ 403 ＋ 沿用 `access-denied` | client 會以為「這個帳號沒權限」→ 換帳號重試；兩種意義共用 type，日後拆開是 breaking change |
| ❌ 404 | 假裝 endpoint 不存在，自己除錯時會以為路由壞了 |
| ❌ 503 | 「暫時無法使用」，通常配 `Retry-After` → client 一直重試 |

```json
{"type":"/problems/registration-closed","title":"Registration Closed","status":403,
 "detail":"Registration is closed on this server.","instance":"/api/auth/register"}
```

**一句話記憶法**
> client 用 `type` 決定下一步；意義不同就給不同的 `type`。

---

## 10. 檢查放哪一層，為什麼一定是第一行

---

**核心概念**
檢查寫在 `UserService.register` 的**第一行**，丟 `RegistrationClosedException`（`domain/exception/`）。

**運作原理**

| 位置 | 結果 |
|---|---|
| `SecurityConfig`（關閉時不 `permitAll`） | 匿名請求被 entry point 擋下 → **401 `about:blank`**，不是要的 403 |
| `AuthController.register` | 只守住 HTTP 這個入口 |
| ✅ `UserService.register` | 「能不能註冊」是業務規則，跟著用例走；B-07 OAuth 自動建帳號也要經過 |

**為什麼一定是第一行：**

```java
public User register(RegisterRequest request) {
    // 必須是第一行（B-17）：挪到 existsByEmail 之後，關閉時已註冊的 email 會回 409、其他回 403 → 可列舉 email。
    // 放在 service、不放 controller：之後其他建立帳號的路徑（B-07 OAuth）也要經過同一個開關。
    if (!registrationEnabled) {
        throw new RegistrationClosedException("Registration is closed on this server.");
    }
    String email = normalizeEmail(request.email());
    if (userRepository.existsByEmail(email)) { ... }   // ← 開關寫在這後面 → 409 vs 403 = 列舉
```

- B、C 都在 `@Valid` 之後執行 → 關閉時送格式錯誤的 body 還是先拿到 400。接受：400 不洩漏任何資訊。
- **業界的缺口例子：** GitLab 文件寫明「新註冊要管理員核准」**不適用於** LDAP 和 OmniAuth（OAuth）建立的使用者，要另外設 `block_auto_created_users`。開關只擋表單註冊、OAuth 那條路默默開著——這就是放 service 想避免的。一個開關管全部還是分開管，是 B-07 時的產品決定。

**常見誤解**
- ❌ 誤解：開關在哪裡檢查都一樣，反正會丟例外。
- ✅ 正解：**丟例外之前做過什麼**也是回應的一部分。先查了 DB，回應就可能帶著 DB 的資訊。

**一句話記憶法**
> 關門的檢查要在任何「查資料」之前。

---

## 11. 測試要釘住「會安靜壞掉」的地方

---

**核心概念**
測試要釘住的是：有人「好心修改」後，**不會有任何紅燈、行為卻變了**的地方。

**運作原理**

| # | 有人改了… | 後果 | 誰釘住 |
|---|---|---|---|
| 1 | 把檢查挪到 `existsByEmail` 後面 | 關閉時仍洩漏 email 有沒有註冊（409 vs 403） | `UserServiceTest`：`verifyNoInteractions(userRepository)` |
| 2 | 例外沒對應到 handler | 回 500 | `AuthControllerTest`（新，`@WebMvcTest`） |
| 3 | 預設值改成 `true` | **正式站安靜地重新開放** | `ApplicationYamlTest`（新）＋ prod compose 寫死＋部署驗收 |

**#3 的難處：** 6 個整合測試類別經 API 註冊、共用一個 Spring context → `IntegrationTestBase` 必須設 `app.registration.enabled=true` → 共用 context **看不到預設值**。
- ❌ 另開一個類別 `@TestPropertySource(properties = "app.registration.enabled=false")`：**釘不住**——測試自己設了 `false`，預設值被改成 `true` 它照樣綠。「通過的理由是錯的」的典型。
- ✅ X：直接讀 yaml（不啟動 Spring，毫秒級）。✅ Y：正式站不再依賴預設值（§12）＋驗收測真正的行為。學習者兩個都要。

**實際應用**

```java
// 📍 test/.../service/UserServiceTest.java
@Test
void register_closed_throws_andNeverTouchesRepository() {
    UserService closed = new UserService(userRepository, passwordEncoder, false);

    assertThrows(RegistrationClosedException.class,
            () -> closed.register(new RegisterRequest("test@test.com", "password123")));
    verifyNoInteractions(userRepository);   // 連 existsByEmail 都沒呼叫
}
// ⚠️ 不能加 verifyNoInteractions(passwordEncoder)：建構子已經呼叫 encode("dummy")（P3.5-03）
```

```java
// 📍 test/.../interfaces/rest/AuthControllerTest.java（節錄）
@WebMvcTest(AuthController.class)
@AutoConfigureMockMvc(addFilters = false)
class AuthControllerTest {
    @MockitoBean UserService userService;
    @MockitoBean JwtTokenProvider jwtTokenProvider;   // AuthController 的建構子需要它
    // register → thenThrow(RegistrationClosedException) → 403、application/problem+json、type、title
}
```

```java
// 📍 test/.../infrastructure/config/ApplicationYamlTest.java
@Test
void registration_shouldBeClosedByDefault() throws IOException {
    List<PropertySource<?>> sources =
            new YamlPropertySourceLoader().load("application", new ClassPathResource("application.yaml"));
    Object enabled = sources.getFirst().getProperty("app.registration.enabled");
    // false 和 "false" 對 Spring 一樣是關；key 被刪 → "null" → 紅（刻意：大家找預設值都看 yaml）
    assertThat(String.valueOf(enabled)).isEqualTo("false");
}
```

**紅燈實驗（三個都做過）：**

| 測試 | 暫時改成 | 看到的紅燈 |
|---|---|---|
| `AuthControllerTest` | handler 還沒寫 | `Status expected:<403> but was:<500>`（catch-all 接走） |
| `UserServiceTest` | `if` 搬到 `existsByEmail` 後面 | `No interactions wanted here` … `UserService.register(UserService.java:44)` |
| `ApplicationYamlTest` | yaml 改成 `true` | `expected: "false" but was: "true"` |

**設計權衡**

| 優點 | 缺點 |
|------|------|
| X 在 CI 就抓到「有人改預設值」 | 測的是設定檔，不是行為；`src/test/resources/application.yaml` 一加就讀錯檔（CLAUDE.md 禁止加） |
| `@WebMvcTest` 比整合測試便宜、不用新的 context | 只證明 handler 對應，不證明真實設定下會關 |

**一句話記憶法**
> 自己設值的測試，測不到預設值。

---

## 12. 本機打開、正式站關閉：compose 合併

---

**核心概念**
本機主動打開；正式站把 `false` **寫在 git 裡、只有正式站會用的檔案**，不靠 VM 的 `.env`。

**運作原理**

| 地方 | 設定 | 為什麼 |
|---|---|---|
| `.env.example` | `APP_REGISTRATION_ENABLED=true` | 本機打開；`bootRun`（`set -a; source`）和 compose 都讀它 |
| `docker-compose.yaml`（app） | `APP_REGISTRATION_ENABLED: ${APP_REGISTRATION_ENABLED:-false}` | compose **只把 `environment:` 列出的變數傳進容器**；`:-false` 避免傳空字串（P4-02） |
| `docker-compose.prod.yaml`（app） | `APP_REGISTRATION_ENABLED: "false"` | override 的同名 key 蓋過 base，`.env` 寫 `true` 也一樣 |
| `application.yaml` | 不用 `${...}` | relaxed binding：環境變數自動對應到屬性 |

- 導師在暫存資料夾實測合併規則：base only ＋ `.env` true → `true`；base ＋ prod → `false`；沒有 `.env` → `false`；base 的其他 key 保留。
- 學習者自己的 `.env` 要**手動**補一行（重跑 `cp .env.example .env` 會整份蓋掉）。

**實際應用：檢查合併結果（`| jq` 不能省——完整的 `config` 會印出密碼與 JWT 金鑰）**

```bash
docker compose config --format json | jq -r '.services.app.environment.APP_REGISTRATION_ENABLED'     # true
IMAGE_TAG=check docker compose -f docker-compose.yaml -f docker-compose.prod.yaml config --format json \
  | jq -r '.services.app.environment.APP_REGISTRATION_ENABLED'                                        # false
```

**部署順序不影響安全**（選 B 換來的）：

| 先更新 | 中間那段時間 |
|---|---|
| image | 新程式、沒有變數 → yaml 預設 `false` → 關 |
| compose | 舊程式不讀這個變數 → 跟改之前一樣開著 |

**一句話記憶法**
> 預設值保底，正式站再寫死一次；兩層都在 git 裡。

---

## 13. 驗收：通過的理由是什麼

---

**核心概念**
每個檢查點都要問「這個結果**證明了什麼**、前提是什麼」。

**運作原理**

| 結果 | 證明了什麼 | 前提 |
|---|---|---|
| 本機註冊 201 | `.env` 的 `true` 真的綁到 `app.registration.enabled`（yaml 預設 false，沒綁上會是 403） | **跑的是新 image**：舊 image 沒有開關、一律 201。導師查過 image 建立時間 |
| VM `printenv` → `false` | 新版 prod compose 已在 VM 上 | 舊版沒有這個變數，`printenv` 會印不出東西 |
| 外網註冊 403 ＋ `registration-closed` | Cloudflare → nginx → app 整條路走到新程式 | — |
| 外網 `/hello` 302 | demo 連結沒被影響 | — |

**`curl -I` 的 401：**
- `curl -I` 送 **HEAD**；`SecurityConfig` 只放行 `HttpMethod.GET, "/{shortCode:...}"` → HEAD 掉到 `anyRequest().authenticated()` → 401，連 controller 都沒進。
- 導師本機實測（不存在的 code，不會記點擊）：HEAD → 401、GET → 404。
- 改用 GET：`curl -s -o /dev/null -w '%{http_code} %{redirect_url}\n' https://url.sanzero.me/hello` → `302 https://example.com`（GET 會記一次點擊）。
- 要不要放行 HEAD → **B-18**：Spring MVC 讓 `@GetMapping` 也處理 HEAD → 放行後連結檢查工具、預覽機器人都會被記成點擊。

**常見誤解**
- ❌ 誤解：檢查點綠了就代表改對了。
- ✅ 正解：同一個綠燈可能有兩種原因。要找出「如果改錯了，結果會不一樣」的檢查。

**一句話記憶法**
> 先問「改錯的話會看到什麼」，再看實際看到什麼。

---

## 14. 下架別人的連結

---

**核心概念**
沒有管理員 API：只有擁有者能停用。下架別人的連結（例如收到釣魚檢舉）＝ SQL 停用 **＋** 刪兩個快取 key。

**運作原理**
- `resolveForRedirect` 命中快取就直接回 `RedirectTarget`，不檢查狀態 → 只停用不刪 key，已快取的連結最多再轉 12 小時。
- 本機演練（`cr`／`b17-takedown`）：

| 步驟 | alias | 短碼 |
|---|---|---|
| 建立後各 GET 一次（寫進快取） | 302 | 302 |
| SQL `UPDATE ... is_active = false`（`UPDATE 1`） | **302** | **302** |
| `redis-cli DEL url:v2:cr url:v2:b17-takedown`（回 `2`） | 410 | 410 |

**實際應用（已寫進 `docs/deploy.md`「Take down a link」）**

```sql
BEGIN;
UPDATE urls SET is_active = false WHERE short_code = 'CODE' OR custom_alias = 'CODE'
  RETURNING id, short_code, custom_alias;     -- 剛好一列 → COMMIT；其他 → ROLLBACK
COMMIT;
```

```bash
docker compose exec redis redis-cli DEL url:v2:SHORT_CODE url:v2:ALIAS
curl -s -o /dev/null -w '%{http_code}\n' https://url.sanzero.me/CODE        # 410
```

**一句話記憶法**
> 停用改的是 DB，轉址讀的是快取；兩邊都要動。

---

## 15. 被否決的提案：匿名建立

---

**核心概念**
學習者兩次提出「不用註冊就能建短網址，登入才能指定 alias」（常見的公開短網址服務就是這樣）。結論：**不放進 B-17，登記為 B-19。**

**運作原理**
- 「關註冊＋開放匿名建立」＝把門從註冊搬到建立，門還是開的：釣魚不需要 alias，系統產生的 `url.sanzero.me/b3X` 一樣能騙人。
- 匿名連結 `user_id` 是 `NULL` → §5 的孤兒列：API 停用不了、統計看不到。
- 匿名建立的價值來自「有陌生人會來用」→ **價值和風險一起變大**，不能用「被發現機率低」替它辯護。
- 允許匿名建立的服務，背後都有：建立時的黑名單檢查（B-11）、檢舉管道、管理員下架工具——這裡都還沒有。

**設計權衡**

| 優點 | 缺點 |
|------|------|
| 使用門檻最低，面試官不用註冊就能試 | 拆掉唯一的門；無主連結沒人管；需要 B-11、下架工具、無主連結政策、自己的限流 |

**常見誤解**
- ❌ 誤解：要登入才能指定 alias，就擋住濫用了。
- ✅ 正解：濫用要的是**轉址本身**，alias 只是外觀。

**一句話記憶法**
> 先別做邀請陌生人進來的功能；要開門，防護一起做。

---

## 16. 決策總表

| # | 決策 | 選擇 | 理由（學習者的／導師補的） | 未選 |
|---|------|------|------|------|
| 1 | `/hello` 怎麼移 | X：SQL 改擁有者 | 改的地方少、alias 不會永遠被佔用；點擊紀錄保留 | Y 換新 alias |
| 2 | smoke 刪除或鎖住 | 刪除 | 沒有停用欄位；名下已無連結 | 鎖住（要 migration） |
| 3 | 正式站註冊 | A：開關屬性、正式站關 | 改動最小；面試官很少會註冊 | B 邀請碼、C nginx 擋、D 先不做 |
| 4 | 匿名建立 | 登記 B-19 | 風險隨價值一起變大 | 這堂課做、放棄 |
| 5 | 預設值 | 關（fail closed） | 和 api-docs 開關統一；忘了設定時壞在看得見的地方 | 預設開（＋prod 寫 false） |
| 6 | 關閉時回應 | 403 `/problems/registration-closed` | （導師補）共用 `access-denied` 會讓 client 以為換帳號有用 | 沿用 type、404、503 |
| 7 | 檢查位置 | `UserService.register` 第一行 | 業務規則；B-07 OAuth 也要經過；排在任何查詢之前 | `SecurityConfig`、controller |
| 8 | 釘住預設值 | X 讀 yaml ＋ Y prod 寫死＋驗收 | 兩個都要 | 另開 context 設 false（釘不住） |
| 9 | HEAD | 文件改 GET；放行與否登記 B-18 | 放行會灌水點擊 | 這堂課放行 |
| 10 | 文件 | 導師寫、學習者確認；「**暫時**關閉註冊」 | 學習者措辭 | — |

---

## 17. 地雷與導師失誤

**地雷**
- `docker compose logs` 只看得到這個容器建立之後的 log（重建過就沒了）。
- `$POSTGRES_USER` 只存在容器裡 → `docker compose exec postgres sh -c '...'`，單引號交給容器內的 `sh` 展開。
- 子查詢取 id 打錯 email → `NULL` → 孤兒列。
- `docker compose config` 不接 `| jq` 會印出密碼與金鑰（P4-02）。
- compose 只把 `environment:` 列出的變數傳進容器；`.env` 有不代表容器有。
- IntelliJ 新檔 `AM`：index 裡是建檔當下的空殼 → commit 前重新 `git add`（3e-5 又出現）。
- `verifyNoInteractions(passwordEncoder)` 在 `UserService` 一定紅：建構子已 `encode("dummy")`。

**導師失誤**
- P4-06 在 README 兩份、deploy 兩份寫了 `curl -sI .../hello  # HTTP/2 302`，**從沒跑過** → 實際 401。→ 寫進文件的指令一律實跑一次。
- B-17 任務原文「用真帳號建立 `/hello`」沒對照 P4-04「code 永不釋放」→ 只能 SQL 改擁有者。→ 寫任務描述時對照已定案的不變式。
- 開場直接丟問題清單＋選擇題，學習者回「看不懂這次要解決的問題」→ 維運類任務先講白話故事，再出題。

---

## 18. 主題關聯圖

```mermaid
flowchart TD
    P406["P4-06 上線<br/>url.sanzero.me 公開"] --> B17["B-17 正式站衛生"]
    B17 --> S1["Step 1：smoke 帳號<br/>（VM 上 SQL）"]
    B17 --> S2["Step 2–3：註冊開關"]
    S1 --> FK["ON DELETE SET NULL<br/>孤兒列"]
    P302["P3-02 isOwnedBy<br/>預設拒絕"] --> FK
    P404["P4-04 code 永不釋放<br/>快取只存 id+originalUrl"] --> S1
    P404 --> TD["下架一條連結<br/>SQL + DEL 兩個 key"]
    S2 --> DEF["預設關<br/>fail closed"]
    P304["P3-04 預設 JSON log<br/>壞在看得見的地方"] --> DEF
    S2 --> ORD["第一行檢查<br/>防 409/403 列舉"]
    P3503["P3.5-03 列舉防護"] --> ORD
    S2 --> ERR["403 registration-closed"]
    P403["P4-03 錯誤契約"] --> ERR
    S2 --> CMP["prod compose 寫死 false"]
    P402["P4-02 compose env"] --> CMP
    S2 --> B19["B-19 匿名建立"]
    B11["B-11 目的地檢查"] --> B19
    TD --> B19
    S2 --> B07["B-07 OAuth 建帳號<br/>要經過同一個開關"]
    B17 --> B18["B-18 HEAD 請求"]
```

---

## 19. 建議的下一步

1. **實作：** Phase 4 已全部完成——建議先跑 **phase review**（Phase 4 的品質審查），再從 Backlog 挑。上線相關最急的是 **B-16**（備份＋監控：資料庫目前沒有備份，網站掛了沒人知道），其次 **B-15**（自動部署）。
2. **閱讀：** GitLab 的 [Sign-up restrictions](https://docs.gitlab.com/administration/settings/sign_up_restrictions/)：看一個成熟產品把註冊管控拆成哪些開關（核准、網域白名單、OmniAuth 另外管）。
3. **思考：** 哪天要重新開放註冊，條件該是什麼？「B-11 上線」夠嗎——Safe Browsing 擋得住剛建好、還沒被回報的釣魚網址嗎？如果不夠，還缺哪一塊（檢舉管道、下架 API、新帳號的建立額度）？

---

## 附錄：查證紀錄

- **版本：** Spring Boot 3.5.11（spring-core／spring-beans 6.2.16、snakeyaml 2.4）、Docker Compose v5.x（本機）／v5.7.0（VM）、PostgreSQL 16.15
- **導師查證：**
  - repo 完整 git 歷史：`smoke@example.com` 只出現在文件，沒有密碼（`git log -S`）。
  - 本機 HEAD vs GET（不存在的 code `zzzzzz`）：HEAD 401、GET 404；`POST /api/urls` 不帶 token：401。
  - `YamlPropertySourceLoader`（暫存資料夾，Boot 3.5.11 jar）：`enabled: false` → `java.lang.Boolean`；`"false"` → `java.lang.String`；缺 key → `null`；`load` 回 1 個文件。缺 `spring-beans` 時 `NoClassDefFoundError: YamlProcessor`（測試 classpath 本來就有）。
  - compose 合併（暫存資料夾）：base＋`.env` true → `"true"`；base＋prod → `"false"`；無 `.env` → `"false"`；base 其他 key 保留。
  - 本機 `curl -w '%{http_code} %{redirect_url}'` → `302 http://example.com/`。
  - 本機下架演練：`UPDATE 1` 後兩個 code 仍 302，`DEL` 回 `2` 後 410。
  - formatter 預覽（`spotlessApply -PspotlessIdeHook=… -PspotlessIdeHookUseStdOut`）：導師加註解後兩個 Java 檔皆 clean。
  - GitLab 文件：「Require administrator approval for new sign ups」13.5 引入、13.6 起新實例預設開啟；不適用於 LDAP／OmniAuth 使用者；GitLab Dedicated 預設關閉新註冊。
- **學習者實測：**
  - VM 盤點：`users` 只有 smoke（id 1）、`urls` 只有 `b`／`hello`（user 1）；nginx log 只有 `1.173.174.104`（7 次）與 `15.134.22.31`（1 次）。
  - Step 1c `UPDATE 1`、1d `(0 rows)`＋`DELETE 1`；外網 GET `/hello` 302、stats 200（`allTimeClicks` 5）、`curl -sI` 401。
  - 紅燈實驗三個（§11 表）；全套 `./gradlew check` 綠。
  - 本機 compose：三個 grep、`config` 合併 `true`／`false`、註冊 201。
  - 正式站：`sha-413557d`，`printenv` `false`、`/hello` 302、註冊 403 `registration-closed`。

---

*此筆記由 Backend Tutor（Socratic Teaching Session）生成。*
