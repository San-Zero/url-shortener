# 📚 學習筆記：停權帳號——讓封鎖立刻生效

> **狀態：** 完成
> **學習日期：** 2026-12-24 – 2026-12-25
> **涵蓋主題：** B-25：要檢查停權的入口；每個入口回什麼、refresh token 何時作廢、檢查放哪裡；加欄位與守住 entity 對應的測試；三個入口的檢查與順序；停權與解除停權的 runbook
> **學習者程度：** Intermediate

---

## 目錄
1. [要檢查停權的入口](#1-要檢查停權的入口)
2. [四個決策](#2-四個決策)
3. [加上 `suspended_at` 欄位](#3-加上-suspended_at-欄位)
4. [在三個入口加上檢查](#4-在三個入口加上檢查)
5. [runbook：停權與解除停權](#5-runbook停權與解除停權)
6. [主題關聯圖](#6-主題關聯圖)
7. [建議的下一步](#7-建議的下一步)

---

## 名詞表

| 名詞 | 全名／中文 | 白話定義 | 出現在 |
|------|-----------|---------|--------|
| 停權 | suspend | 帳號還在，但不能做任何需要登入的事；可以解除 | §1 |
| access token | — | 呼叫 API 的通行證，15 分鐘過期，發出後無法作廢。見 [B-01-refresh-token-rotation.md] | §1 |
| refresh token | 換新憑證 | 換新 access token 用的憑證，存在資料庫，可以作廢。見 [B-01-refresh-token-rotation.md] | §1 |
| filter | 過濾器 | 請求到達 controller 之前先經過的關卡 | §2 |
| migration | 資料庫結構變更檔 | 依版本順序執行一次的 SQL（這次是 V7），執行過就不能改 | §3 |
| adapter | — | infrastructure 裡實作 port 的類別，負責把資料表的列轉成 domain model | §3 |
| `Predicate.not` | — | Java 內建的工具，把一個條件變成相反的條件 | §4 |
| runbook | 操作手冊 | 出事時照著做的步驟 | §5 |
| 佔位字 | placeholder | 指令裡要換成真實值的字，例如 `EMAIL` | §5 |

---

## 1. 要檢查停權的入口

**核心概念**
停權要立刻生效，每一條「拿到 token」和「使用 token」的路都要檢查，漏一條就留下一段空窗。

**運作原理**

access token（呼叫 API 的通行證，效期 15 分鐘）發出後無法作廢，驗證只看簽章和到期時間。refresh token（換新 access token 的憑證，存在資料庫）從登入起算最多用 7 天。見 [B-01-refresh-token-rotation.md]。

| 入口 | 怎麼取得使用者 | 只漏掉這裡時，停權後還能做什麼 |
|---|---|---|
| 登入 | `UserService.login`（email＋密碼） | 照樣登入成功、拿到 token，但用不了 |
| 換新 token | `AuthService.refresh` → `userService.findById` | 照樣拿到新 token，但用不了 |
| 建立、列出、停用連結，看統計 | `UserService.getAuthenticatedUser(email)` | 用停權前拿到的 access token 繼續操作，最多 15 分鐘 |

只在登入檢查、其他兩處都不檢查時，他可以一直換新 token，最多約 7 天（到這次登入滿期為止）。

`getAuthenticatedUser` 本來就會查一次 `users`，在這裡檢查不會多出資料庫查詢。

**常見誤解**
- ❌ 誤解：access token 只有 15 分鐘，所以只擋登入，他最多再用 15 分鐘。
- ✅ 正解：15 分鐘是一顆 access token 的壽命；refresh token 還有效時，可以一直換到新的。

**一句話記憶法**
> 擋登入只是不發新的登入；他手上的 token 要在「換新」和「使用」的地方擋。

---

## 2. 四個決策

**核心概念**
停權是帳號的狀態，不是憑證的問題：API 只說「這顆 token 不能用」，原因留到登入時、確認是本人之後才說。

**運作原理**

| 入口 | 被停權時回什麼 | 為什麼 |
|---|---|---|
| 使用 access token | 401，和 token 過期一樣 | 前端本來就會 refresh、失敗後跳到登入頁，不用改 |
| `POST /api/auth/refresh` | 401 `/problems/invalid-refresh-token` | 前端只認這個 `type` 為登出 |
| 登入，密碼錯誤 | 401 `/problems/invalid-credentials` | 和一般帳號相同，不洩漏 email 有註冊、被停權 |
| 登入，密碼正確 | 403 `/problems/account-suspended` | 憑證沒有錯，重試或換密碼都沒用 |

- **作廢兩次 refresh token：** 停權時一次、解除停權時一次。只靠檢查的話，解除停權後舊 token 全部恢復有效。
- **為什麼一次不夠：** `UPDATE` 只看得到它開始時已 commit 的資料，同時進行的 refresh 之後才 commit 的新 token 會漏掉（同 [P4.7-02-logout-refresh-race.md]）。解除停權時再作廢一次就補得到，因為停權期間不會產生新 token。

| 順序 | 他的 refresh | 停權 SQL | 結果 |
|---|---|---|---|
| 1 | 把 R1 標成用過，還沒 commit | | R1 被鎖住 |
| 2 | 檢查停權：還沒停權，通過 | | |
| 3 | | 設定停權，開始作廢 | 只看得到 R1，等它解鎖 |
| 4 | 新增 R2，commit | | R2 出現 |
| 5 | | 處理完 R1，結束 | R2 沒被作廢 |

**設計權衡**

| 決策 | 選了什麼 | 接受的代價 |
|---|---|---|
| API 回什麼 | 401（不選 403：前端一定要改） | 要再登入一次才知道原因 |
| 登入回什麼 | 403（不選 401：像是重試就好） | 濫用者明確知道自己被封鎖 |
| refresh token | 停權、解除各作廢一次 | runbook 有兩處同樣的 `UPDATE` |
| 檢查放哪裡 | `getAuthenticatedUser`（不選 filter：每個請求多查一次資料庫） | 新端點忘了呼叫會漏，上限 15 分鐘 |

**常見誤解**
- ❌ 誤解：refresh 會檢查停權，所以停權前的 token 永遠不能用了。
- ✅ 正解：它只檢查「現在」有沒有停權；解除之後，沒作廢的 token 又能用。

**一句話記憶法**
> 檢查管的是停權期間，作廢管的是解除之後。

---

## 3. 加上 `suspended_at` 欄位

**核心概念**
多一個欄位要改四個地方：migration、entity、domain model、adapter；只有最後一個漏掉時不會報錯。

**運作原理**
- V7：`ALTER TABLE users ADD COLUMN suspended_at TIMESTAMPTZ;`。可為 `NULL`、沒有預設值，所以既有帳號都是 `NULL`（正常）。
- 啟動時 Hibernate 核對 entity 和資料表（`ddl-auto: validate`），欄位名不一致會啟動失敗。
- adapter 的對應是手寫的，沒有東西會核對它。

| 漏掉的地方 | 結果 |
|---|---|
| `toDomain` | `User` 永遠看起來沒被停權，停權無效 |
| `save` | 之後儲存這個使用者時，停權時間被清成 `NULL` |

**實際應用**
`UserRepositoryIntegrationTest`：存一個有 `suspendedAt` 的 `User`，用 `findByEmail` 讀回來比對。漏掉任何一邊都會失敗。

測試不加 `@Transactional`：同一個交易裡，Hibernate 會直接還你剛存的那個物件，不會用資料庫的值重新建立。代價是資料會留在測試資料庫，所以 email 要專屬。

**常見誤解**
- ❌ 誤解：啟動成功、migration 測試通過，欄位就接好了。
- ✅ 正解：那只證明資料表和 entity 一致；entity 和 domain model 之間要另外測。

**一句話記憶法**
> 手寫的對應沒有人核對，就用「存進去、讀出來」核對。

---

## 4. 在三個入口加上檢查

**核心概念**
三個入口問的是同一個問題（`isSuspended()`），但檢查的時機和回應各不相同。

**實際應用**

```java
// 📍 Where: UserService.login（application）
// ⚠️ What to notice: 停權檢查在密碼比對之後
if (optionalUser.isEmpty() || !passwordMatches) {
    throw new InvalidCredentialsException("Invalid email or password");
}
User user = optionalUser.get();
if (user.isSuspended()) {
    throw new AccountSuspendedException("This account has been suspended.");
}
```

```java
// 📍 Where: AuthService.refresh（application）
// ⚠️ What to notice: 帳號不在、被停權，都是同一個 401
User user = userService.findById(old.getUserId())
        .filter(Predicate.not(User::isSuspended))
        .orElseThrow(InvalidRefreshTokenException::new);
```

`getAuthenticatedUser` 丟 `AuthenticatedUserSuspendedException`，和「帳號不在」由同一個 handler 轉成 401。

**測試在守什麼**

| 測試的做法 | 沒有它會怎樣 |
|---|---|
| 同一顆 token 停權前先成功一次 | 401 可能是別的原因造成的 |
| refresh 先成功換一次，再用新的那顆 | 沒帶 cookie、或用過的 token，都是一樣的 401 |
| 停權＋密碼錯誤 → `InvalidCredentialsException` | 檢查移到密碼比對之前也沒人發現，任何人都能查出帳號被停權 |
| `AuthControllerTest` 寫死 `__Host-refresh_token` | 改掉前綴時測試跟著變，瀏覽器的保護無聲消失 |

**常見誤解**
- ❌ 誤解：`filter(User::isSuspended)` 會濾掉被停權的人。
- ✅ 正解：`filter` 是「留下符合條件的」，要寫 `Predicate.not(User::isSuspended)`。

**設計權衡**
- 一定有值時用 `if`（`login`），可能沒有值、而且要丟同一個例外時用 `Optional`（`refresh`）。
- 不加 `isNotSuspended()`：同一件事有兩個方法，規則改變時要記得兩個都對。

**一句話記憶法**
> 先證明是本人，才告訴他為什麼不能進來。

---

## 5. runbook：停權與解除停權

**核心概念**
停權要做兩件事：擋住帳號，再停用他的連結；解除停權不是把第一件事倒過來就好。

**運作原理**
1. **停權：** 同一個交易裡設定 `suspended_at`、作廢 refresh token。commit 之後立刻生效，不用再等 15 分鐘。
2. **停用連結：** 停權不會動到連結。先改資料庫，再刪 Redis 的快取 key；轉址先看快取，不刪的話最多還會轉址 12 小時。
3. **解除停權：** 先再作廢一次 refresh token，再把 `suspended_at` 改回 `NULL`。連結不恢復。

演練時親眼看到的結果：

| 連結 | 資料庫 | 在快取裡 | 打開它 |
|---|---|---|---|
| `dL` | 已停用 | 沒有 | 410 |
| `dK` | 已停用 | 有 | 302，`DEL` 之後才是 410 |

**設計權衡**

| 規則 | 原因 |
|---|---|
| SQL 只動到 `suspended_at IS NOT NULL` 的帳號 | 漏跑第 1 步或 email 打錯時，改到 0 列，不會誤傷別人 |
| 密碼外洩時不要解除 | 拿到密碼的人又能登入，現在還沒有改密碼的功能（B-47） |
| 停權和解除都要寫進下架紀錄 | 資料庫還原後會重放紀錄，少了解除那一筆，帳號會再被停權 |
| 還有帳號被停權時，app 不能退回舊版 | 舊版不認得這個欄位，被停權的帳號會恢復可用 |

**常見誤解**
- ❌ 誤解：`suspended_at` 有值，他就登入不了。
- ✅ 正解：欄位只是資料，擋人的是檢查它的程式。新的登入路徑（例如 B-07 的 Google 登入）不經過 `UserService.login` 時，照樣會發 token；要靠 `AuthService.refresh` 和 `getAuthenticatedUser` 的檢查，他才用不了。

**一句話記憶法**
> 停權擋帳號，不擋連結；連結要自己關，快取要自己刪。

---

## 6. 主題關聯圖

```
B-01   refresh token   ──► 停權時、解除時各作廢一次
P4.6-01 token 有效、帳號不在 ──► 停權走同一條路：getAuthenticatedUser ──► 401
P4.7-02 登出與換新的競爭 ──► 為什麼作廢一次會漏掉一顆
P4-04  停用連結、清快取 ──► runbook 的第 2 步
             │
             ▼
           B-25  停權帳號
             │
             ├──► B-46  重新開放註冊（還要先做 B-44、B-45）
             └──► B-07  OAuth 登入：新的登入路徑也要檢查停權
```

---

## 7. 建議的下一步

1. **實作（下一個任務）：** B-44，限制每個帳號能建立多少東西，以及帳號的總數。
2. **閱讀：** [RFC 6750 §3.1](https://www.rfc-editor.org/rfc/rfc6750#section-3.1)：401 `invalid_token` 和 403 `insufficient_scope` 分別用在什麼情況。
3. **思考：** 停權擋的是帳號，不是人。他換一個 email 重新註冊時，B-44 和 B-45 各能擋下多少？

---

## 附錄：查證紀錄

- **Commit：** `ece037d`（欄位）、`faa1589`（後端檢查）、`2344391`（登入頁）。
- **導師查證：** 從 runbook 抽出 SQL，在臨時的 `postgres:16.15-trixie` 上執行：佔位字沒換、帳號沒有停權時都改到 0 列；重跑保留第一次的時間；第 1 步之後才加入的 token 在解除時被作廢；別的使用者沒有受影響。整個流程先在臨時的 compose project 跑過一次。
- **學習者實測：** 三個入口的測試都先看過紅燈。把停權檢查移到密碼比對之前，`login_suspended_wrongPassword_throwsInvalidCredentials` 等三個測試失敗。本機 stack 演練：停權後 401／401／401／403，連結 302 → `DEL` 後 410；解除後登入 200，連結維持 410。

---

*此筆記由 Backend Tutor（Socratic Teaching Session）生成。*
