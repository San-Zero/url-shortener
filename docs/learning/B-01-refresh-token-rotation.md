# 📚 學習筆記：Refresh token——兩張票、名冊與輪替

> **狀態：** 完成（Step 6／6）
> **學習日期：** 2026-11-19 – 2026-11-26
> **涵蓋主題：** B-01：為什麼要兩張票；refresh token 的形式（亂數 vs JWT）；名冊放 PostgreSQL 還是 Redis；存 SHA-256 hash 而不是原文；名冊的表（V5）、外鍵、索引與分層；登入時發券（簽發放哪、期限設定、亂數與 hash、執行緒安全、測試寫法）；換新（輪替、帶條件的 `UPDATE` 與併發、persistence context、交易邊界、單一 401、端點與四層測試）；重複使用偵測（整組作廢、寬容窗口、`noRollbackFor` 與交易代理、strict stubs）；登出（範圍、一律 204、request DTO 命名）、公開端點限流、過期資料清理（`@Scheduled`）、文件與 runbook
> **學習者程度：** Intermediate

---

## 目錄
1. [兩張票：券的形式與名冊放在哪裡](#1-兩張票券的形式與名冊放在哪裡)
2. [名冊的表：欄位、外鍵、索引與分層](#2-名冊的表欄位外鍵索引與分層)
3. [登入時發券：誰簽發、期限、亂數與測試](#3-登入時發券誰簽發期限亂數與測試)
4. [換新：一張券只能用一次](#4-換新一張券只能用一次)
5. [重複使用偵測：用過的券又出現，就整組作廢](#5-重複使用偵測用過的券又出現就整組作廢)
6. [登出、限流、清理、文件](#6-登出限流清理文件)
7. [主題關聯圖](#7-主題關聯圖)
8. [建議的下一步](#8-建議的下一步)

---

## 名詞表

| 名詞 | 全名／中文 | 白話定義 | 出現在 |
|------|-----------|---------|--------|
| JWT | JSON Web Token | 伺服器簽過名的通行證。見 [P2-04-jwt-token-provider.md] | §1 |
| access token | — | 每個 API 請求都帶的 JWT；這個專案 15 分鐘過期，驗證只看簽章與 `exp`，不查 DB | §1 |
| refresh token | 換新憑證 | 只在 access token 過期時拿來換新的憑證；伺服器有名冊，可以作廢 | §1 |
| 名冊 | registry | 伺服器存在 DB 的表，記下發出去的每張 refresh token | §1 |
| 作廢 | revoke | 讓一張還沒過期的券從此不能再用 | §1 |
| opaque token | 不透明的 token | 一串沒有意義的亂數，本身不帶資訊，要查名冊才知道是誰的 | §1 |
| 軟依賴 | soft dependency | 壞了 app 還能照常運作，只是比較慢（B-08 對 Redis 的目標） | §1 |
| TTL | Time To Live，存活時間 | 時間一到，Redis 自動刪掉那個 key | §1 |
| hash | 雜湊 | 把一串字算成固定長度的指紋，算不回原文 | §1 |
| SHA-256 | — | 很快的 hash；同樣的輸入永遠得到同樣的輸出 | §1 |
| BCrypt | — | 故意很慢的密碼 hash；每次混入隨機的鹽，鹽存在結果字串裡。見 [P2-01-user-service.md] | §1 |
| 鹽 | salt | 算 hash 前混入的隨機值，讓相同的輸入得到不同的結果 | §1 |
| Base64url | — | 把位元組轉成網址安全的文字（只用英數字和 `-`、`_`） | §1 |
| UUID | Universally Unique Identifier，通用唯一識別碼 | 128 bit 的隨機 ID，不查 DB 就能產生，幾乎不會重複 | §2 |
| `family_id` | 券的家族 | 同一次登入衍生出的所有券共用的 UUID；換新時從舊列抄到新列 | §2 |
| `ON DELETE CASCADE` | — | 被參照的列被刪掉時，參照它的列跟著刪掉（對照 `SET NULL`，見 [P4.6-01-valid-token-missing-account.md]） | §2 |
| 複合索引 | composite index | 一個索引包含好幾個欄位，依欄位順序排序。見 [P3.5-05-composite-index-and-explain.md] | §2 |
| 最左前綴 | leftmost prefix | 複合索引只能服務「條件包含第一個欄位」的查詢 | §2 |
| port | — | domain 定義的介面，只說「我需要什麼」 | §2 |
| adapter | — | infrastructure 裡實作 port 的類別，負責「怎麼做到」 | §2 |
| `AccessTokenIssuer` | — | domain 的 port：「給我一個 user，還你一張 access token」；`JwtTokenProvider` 實作它 | §3 |
| `TokenPair` | — | application 層的 record，裝一次登入發出的兩張票；覆寫 `toString` 免得 log 洩漏 | §3 |
| `@ConfigurationProperties` | — | 把 yaml 的一段綁成一個 Java 物件；加 `@Validated` 後，值不合法就啟動失敗。見 [P4.5-06] | §3 |
| `SecureRandom` | 密碼學用亂數 | 種子來自作業系統的雜訊，看過再多輸出也推不出下一個；可多執行緒共用 | §3 |
| `MessageDigest` | — | JDK 算 hash 的類別；內部記著算到哪裡，不能多執行緒共用 | §3 |
| `HexFormat` | — | Java 17 起的工具，把每個 byte 轉成兩個十六進位字元 | §3 |
| `Clock` | — | 可注入的「現在幾點」；測試用 `Clock.fixed` 固定時間。見 [P3-02] | §3 |
| `ArgumentCaptor` | — | Mockito 的工具：攔下 mock 收到的參數，讓測試打開來檢查欄位 | §3 |
| 套套邏輯 | tautology | 怎樣都成立的敘述；寫成斷言等於沒檢查 | §3 |
| shaded | — | 函式庫把別人的程式碼複製一份、改名藏進自己的 package 給自己用；不是給你用的 API | §3 |
| checked exception | 受檢例外 | 方法簽名一定要寫 `throws` 才能丟的例外（繼承 `Exception` 但不是 `RuntimeException`） | §3 |
| `@MockitoBean` | — | 在 Spring 測試的 context 裡，用 mock 取代某個 bean | §3 |
| 輪替 | rotation | 每次換新都發一張新的 refresh token，舊的從此不能用 | §4 |
| 先查再改 | check-then-act | 先讀「能不能做」，再另外一句去改；兩步之間有空隙，併發時多個人都會通過檢查 | §4 |
| 帶條件的 `UPDATE` | conditional update | 把檢查寫進 `UPDATE` 的 `WHERE`，看影響幾列決定成功與否；檢查和修改合成一句 | §4 |
| 列鎖 | row lock | `UPDATE` 改到一列時鎖住它，其他想改同一列的交易要排隊到 commit／rollback | §4 |
| READ COMMITTED | — | PostgreSQL 預設的隔離等級；排隊的 `UPDATE` 拿最新版本重新檢查 `WHERE`，不報錯 | §4 |
| 交易 | transaction | 一批 DB 操作綁在一起：`commit` 全部生效、`rollback` 全部作廢 | §4 |
| `@Transactional` | — | Spring 透過包在 bean 外面的代理開交易；測試自己 `new` 出來的物件沒有代理，它就不生效 | §4 |
| JPQL | Jakarta Persistence Query Language | 寫在 `@Query` 裡的查詢語言，用 entity 和 Java 欄位名稱，不是表名 | §4 |
| `@Modifying` | — | 標記 `@Query` 是 `UPDATE`／`DELETE`，回傳影響列數；一定要在交易裡呼叫 | §4 |
| persistence context | 工作區 | Hibernate 在一個交易裡的「桌面」：用 id 當 key 放 entity 影本，同一個 id 只放一份 | §4 |
| flush | — | 把工作區裡影本的修改寫回 DB | §4 |
| detached | 脫離 | 工作區被清掉後，你手上的 entity 不再被追蹤，改了也不會寫回 | §4 |
| `clearAutomatically` | — | `@Modifying` 的選項：`UPDATE` 跑完就清空整個工作區；預設 `false` | §4 |
| `invalid_grant` | — | OAuth 2.0（RFC 6749 §5.2）對無效、過期、作廢的 refresh token 統一回的錯誤碼 | §4 |
| `CountDownLatch` | 起跑閘門 | 多條執行緒先在 `await()` 等，`countDown()` 一次放行，讓它們真的同時開始 | §4 |
| 重複使用偵測 | reuse detection | 用過的 refresh token 又出現 → 視為外洩，作廢它所屬的整個 family | §5 |
| 寬容窗口 | grace period／leeway | 換新後幾秒內，舊券再來仍放行；Okta 預設 30 秒，Auth0 預設關閉 | §5 |
| proxy | 代理 | Spring 包在 bean 外面的物件：呼叫先經過它，由它開交易、決定 commit 或 rollback | §5 |
| `noRollbackFor` | — | `@Transactional` 的選項：列出的例外離開方法時，交易照樣 commit | §5 |
| rollback-only | — | 交易被標記成「只能 rollback」；之後要求 commit 會丟 `UnexpectedRollbackException` | §5 |
| self-invocation | 自我呼叫 | 類別裡用 `this.method()` 呼叫自己的方法，不經過代理，`@Transactional` 不生效 | §5 |
| `REQUIRES_NEW` | — | 交易傳播設定：不管外面有沒有交易，都另開一個獨立交易（要另一條連線） | §5 |
| strict stubs | — | `MockitoExtension` 的預設：測試通過後檢查每個 `when(...)` 有沒有被用到，沒用到就判失敗（`UnnecessaryStubbingException`） | §5 |
| 冪等 | idempotent | 做一次和做很多次，結果一樣；重複登出、重複作廢都回同樣的結果 | §6 |
| RFC 7009 | OAuth 2.0 Token Revocation | OAuth 撤銷 token 的規格；送來無效的 token 也不回錯誤 | §6 |
| `NoResourceFoundException` | — | 沒有任何 handler 接這個路徑時 Spring 丟的例外 → 404 | §6 |
| `refillGreedy` | 平均回補 | Bucket4j 的回補方式：「每分鐘 5 個」是平均每 12 秒補 1 個，不是一次補 5 個 | §6 |
| `@Scheduled` | — | 標在方法上，讓 Spring 依 cron 或固定間隔呼叫它；要有 `@EnableScheduling` 才會生效 | §6 |
| cron | — | 「秒 分 時 日 月 星期」的排程寫法；`0 0 4 * * *` 是每天 04:00，`zone` 決定是哪個時區的 04:00 | §6 |
| `ScheduledTaskHolder` | — | Spring 裡記錄「目前排了哪些定時工作」的元件；測試用它確認排程真的註冊了 | §6 |
| 保留期 | retention | 資料過期後還留多久才刪；這裡是 7 天，留給查事故用 | §6 |

---

## 1. 兩張票：券的形式與名冊放在哪裡

---

**核心概念**
把「登入狀態」拆成兩張票：短命、不查 DB 的 access token，和長命、查名冊、可以作廢的 refresh token。

**運作原理**
- access token 若改成 7 天：被偷能用 7 天，而且伺服器沒辦法讓它提早失效（JWT 只驗簽章與 `exp`，伺服器不記錄發過哪些）——P4.6-01 的 runbook 寫的「鎖帳號後還能用 15 分鐘」會變成 7 天。
- 拆成兩張：access 被偷最多用 15 分鐘；封鎖某人＝在名冊上作廢他的 refresh token，最多再 15 分鐘他就完全進不來（這 15 分鐘是接受的代價）。
- refresh token 要能作廢 → 換新時一定要查名冊 → token 本身不需要帶資訊，用亂數就好。
- 名冊是「不能掉的唯一資料」，不是副本：放 Redis 的話，Redis 清空＝整本名冊消失、所有人重新登入，而且 B-16 的備份不含 Redis。
- 名冊存原文的話，DB、每日備份、dev 的 SQL 參數 log 任何一處外洩，拿到的人就能直接換 access token → 存 SHA-256 hash，外洩的 hash 拿去 `/refresh` 沒用。

**實際應用**

```
every API request (many times):
  client ──[access token, 15 min]──► API        check: signature + exp (no DB)

only after the access token expired (rarely):
  client ──[refresh token, 7 d]────► /refresh   check: registry (DB)
         ◄──[new access token]──────

store vs lookup:
  login:    raw token ──► client          sha256(raw) ──► DB
  refresh:  client ──► raw token ──► sha256(raw) ──► WHERE token_hash = ?
  leak:     attacker has hash only ──► /refresh needs raw ──► useless
```

實際產生的一組（32 bytes 亂數）：

```
token (Base64url, 43 chars): YlTUXL-j8nbUKXr4tRrYjwaUwXE6YDC-2fmXV0srIe4
sha256 (hex, 64 chars):      d3e4a25328fc393c459e83cc93088d022590979fb0caae28cbe3e5b905dc4754
```

為什麼不用 BCrypt：

| 步驟 | SHA-256 | BCrypt |
|---|---|---|
| 登入：算 hash 存進 DB | `9f2c…` | `$2a$10$<S1><H1>`（鹽 S1 存在字串裡） |
| 換新：同一張券再算一次 | `9f2c…`（一樣） | 新的鹽 → 不一樣 |
| `WHERE token_hash = ?` | 找到 1 列 | 0 列；只能每一列都比對一次 |

密碼能用 BCrypt，是因為登入先用 **email** 找到唯一那一列，再用那一列的鹽比對；換新時沒有東西能先定位到一列。

**設計權衡（Step 1 的三個決策，學習者拍板）**

| 決策 | 選擇 | 接受的代價 | 業界 |
|---|---|---|---|
| D1 券的形式 | 亂數（opaque） | 一定要查 DB（反正本來就要） | Entra ID、Cognito 的 refresh token 是加密、client 讀不到的；Keycloak 是 JWT 但換新時仍查 server session |
| D2 名冊放哪 | PostgreSQL | 過期列要排程清（`@Scheduled`／`pg_cron`／systemd timer；Step 6 決定時機） | Keycloak 26 預設存 DB；Ory Hydra 只支援 SQL；SimpleJWT 存 DB＋`flushexpiredtokens`；Spring Authorization Server 有 JDBC 與 Redis 範例 |
| D5 存什麼 | SHA-256 hash | client 弄丟券就找不回來（本來就不該找回） | — |

選 Redis 不是錯，但要把它當資料庫維運（持久化、備份、不能隨便清）；這個專案的 Redis 是「可以丟的 cache」，選它就得改掉這個定義。

**常見誤解**
- ❌ 誤解：Redis 被清空沒關係，從 PostgreSQL 重建就好。
- ✅ 正解：只有「真資料在 PostgreSQL、Redis 放副本」時才成立。名冊只放 Redis 的話，Redis 就是唯一那一份。
- ❌ 誤解：BCrypt 和 SHA-256 都能拿來查是哪一列。
- ✅ 正解：BCrypt 每次加不同的鹽，同一張券每次算出不同結果，`WHERE token_hash = ?` 找不到；它能比對密碼，是因為先用 email 定位到一列。
- ❌ 誤解：存 hash 是為了「避免外洩」。
- ✅ 正解：外洩照樣會發生（DB、備份、log）；存 hash 讓外洩的東西不能直接拿來用。

**一句話記憶法**
> 手環短命、不查名冊；換票券長命、一定查名冊——既然要查名冊，券就只是一串亂數，名冊上只寫它的指紋。

## 2. 名冊的表：欄位、外鍵、索引與分層

---

**核心概念**
名冊的每一列是一張發出去的券；欄位從「名冊要回答哪些問題」推出來，外鍵、索引從「誰會怎麼查它」推出來。

**運作原理**
- 六個問題 → 六個欄位：是哪一張（`token_hash`）、發給誰（`user_id`）、到期沒（`expires_at`）、用過沒（`used_at`）、作廢沒（`revoked_at`）、同一次登入（`family_id`）。
- 「到期」不能是 BOOLEAN：PostgreSQL 不會自己去改資料列，第 7 天沒有人把它改成 `true` → 存時間點，查的時候比 `expires_at > now()`（和 `urls.expires_at` 同一招）。
- 用過／作廢存時間（`NULL`＝還沒）：一欄同時回答「有沒有」和「什麼時候」，Step 5 的寬容規則需要「什麼時候」。
- `family_id`：登入時產生，換新時抄到新列 → 偵測到重複使用時一句 `UPDATE … WHERE family_id = ?` 作廢整串。
- 外鍵 `CASCADE`：券唯一的用途是換一張發給某人的 access token，沒有主人就沒用；連結沒有主人訪客還在用，所以 `urls` 是 `SET NULL`。
- PostgreSQL 會替 `PRIMARY KEY`、`UNIQUE` 自動建索引，不會替外鍵建 → `user_id`、`family_id` 自己建。
- 原文只出現在 service 和回應裡；port 以下只看得到 hash。

**實際應用**

```sql
-- 📍 Where: backend/src/main/resources/db/migration/V5__create_refresh_tokens.sql
-- 🎯 Why: 名冊；只存 hash，約束都命名
-- ⚠️ What to notice: user_id CASCADE（和 urls 相反）；兩個獨立索引，不是一個複合索引
CREATE TABLE refresh_tokens
(
    id         BIGSERIAL   PRIMARY KEY,
    token_hash VARCHAR(64) NOT NULL,
    user_id    BIGINT      NOT NULL,
    family_id  UUID        NOT NULL,
    expires_at TIMESTAMPTZ NOT NULL,
    used_at    TIMESTAMPTZ,              -- NULL = not used yet
    revoked_at TIMESTAMPTZ,              -- NULL = not revoked
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_refresh_tokens_token_hash UNIQUE (token_hash),
    CONSTRAINT fk_refresh_tokens_user FOREIGN KEY (user_id)
        REFERENCES users (id) ON DELETE CASCADE
);
CREATE INDEX idx_refresh_tokens_family_id ON refresh_tokens (family_id);
CREATE INDEX idx_refresh_tokens_user_id   ON refresh_tokens (user_id);
```

`family_id` 的一生：

| 事件 | 新增的列 | family_id |
|---|---|---|
| 登入 | A | F1（新產生） |
| 用 A 換新 | B | F1（從 A 抄過來） |
| 用 B 換新 | C | F1 |
| 有人拿 A 又來換 | — | `UPDATE … SET revoked_at = now() WHERE family_id = F1` → A、B、C 全部作廢 |

索引對照：

| 查詢 | 誰在跑 | 索引 |
|---|---|---|
| `WHERE token_hash = ?` | 每次 `/refresh` | `UNIQUE` 自帶 |
| `WHERE family_id = ?` | 重複使用、登出 | `idx_refresh_tokens_family_id` |
| `WHERE user_id = ?` | 刪使用者的 `CASCADE`、封鎖帳號 runbook | `idx_refresh_tokens_user_id` |
| `WHERE expires_at < now()` | 背景清理（還沒做） | 先不建（學習者拍板：真的有效能問題再加） |

分層（照 `Url` 那一套）：

```
domain/model           RefreshToken
domain/port            RefreshTokenRepository   (findByTokenHash(String tokenHash) …)
infrastructure/        RefreshTokenEntity  ← Step 2 已寫，啟動時 ddl-auto: validate 比對 V5
  persistence          SpringDataRefreshTokenRepository, JpaRefreshTokenRepositoryAdapter
application/service    產生亂數、算 SHA-256（Step 3 決定哪個 service）
```

**設計權衡**

| 決策 | 優點 | 缺點 |
|---|---|---|
| 時間欄位取代 BOOLEAN | 一欄回答「有沒有＋何時」 | 查詢要寫 `IS NULL`，比 `= false` 不直覺 |
| `CASCADE` | 刪帳號就沒有孤兒券；`user_id` 可以 `NOT NULL` | 刪帳號會連帶刪掉稽核紀錄（runbook 本來就不刪帳號列） |
| 兩個獨立索引 | 兩種查詢都能用 | 每次換新（1 INSERT＋1 UPDATE）多維護兩個索引 |
| `expires_at` 不建索引 | 寫入少一份維護 | 清理時掃全表（表小、背景工作，可以接受） |

**常見誤解**
- ❌ 誤解：「過期了沒」可以存成 `is_expire BOOLEAN`。
- ✅ 正解：資料庫不會在時間到時自己改值；存到期的時間點，查詢時再比。
- ❌ 誤解：一個 `(family_id, user_id)` 複合索引可以同時服務 `WHERE family_id = ?` 和 `WHERE user_id = ?`。
- ✅ 正解：複合索引先照第一個欄位排，同一個 `user_id` 散在各處 → 只服務包含 `family_id` 的查詢（最左前綴；像電話簿能找「姓陳的」，不能找「名叫小明的」）。
- ❌ 誤解：hash 是「怎麼存」的細節，放在 adapter 就好。
- ✅ 正解：「DB 只存 hash」是安全規則，放 adapter 會被藏起來——換一個 adapter 就忘了做，mock 掉 port 的 service 測試也看不到。

**一句話記憶法**
> 欄位回答問題、索引服務查詢、外鍵跟著用途走：券沒有主人就沒用，所以一起刪。

---

## 3. 登入時發券：誰簽發、期限、亂數與測試

---

**核心概念**
登入時由 application 層的 `AuthService` 一次發兩張票：access token 交給 port 去簽，refresh token 自己產生亂數、只把 hash 交給名冊；controller 只負責把結果轉成 HTTP 回應。

**運作原理**
- **D10 簽發放哪（學習者選 B，理由：「只讓 controller 負責 HTTP 的轉換」）**：`AuthService` 組裝 `TokenPair`；簽 JWT 藏在 `AccessTokenIssuer` port 後面，所以 application 不碰 infrastructure（`ArchitectureTest` 擋著）。順便收掉 `AuthController → JwtTokenProvider` 這條沒有規則管的依賴。
- **D6 期限**：`RefreshTokenProperties` 是 application 層的 record，`refresh-token.expiration: 7d`；`@DurationMin(hours = 1)`、`@DurationMax(days = 30)` 是護欄不是設定值——下限＝access token 的上限（refresh 比 access 短就沒意義），上限＝「最久多久要重新輸入密碼」的安全決策。超出範圍，啟動時就失敗。
- **亂數與 hash**：`SecureRandom` 產生 32 bytes（256 bit）→ Base64url 去掉 `=` → 43 個字元；DB 只存 `SHA-256` 的 64 字元 hex。
- **執行緒安全的規則**：共用物件的欄位只放設定，每個請求自己的狀態放區域變數。`SecureRandom` 可以共用（`static final`）；`MessageDigest` 每次 new；`familyId` 是區域變數；`now` 每個請求只取一次。

**實際應用**

```java
// 📍 Where: application/service/AuthService.java
// 🎯 Why: one place assembles both tokens; the raw refresh token never goes below this class
// ⚠️ What to notice: familyId and now are local; the repository only ever sees the hash

public TokenPair login(LoginRequest request) {
    User user = userService.login(request);            // throws → nothing below runs
    String accessToken = accessTokenIssuer.issue(user);
    String raw = generateRawToken();                    // SecureRandom, 32 bytes → 43 chars
    ZonedDateTime now = ZonedDateTime.now(clock);       // once: createdAt and expiresAt agree

    refreshTokenRepository.save(RefreshToken.builder()
            .tokenHash(sha256Hex(raw))
            .userId(user.getId())
            .familyId(UUID.randomUUID())                 // local: a field would be shared by everyone
            .createdAt(now)
            .expiresAt(now.plus(refreshTokenProperties.expiration()))
            .build());

    return new TokenPair(accessToken, raw);
}
```

```
AuthController ──► AuthService ──► AccessTokenIssuer (port) ◄── JwtTokenProvider
  (HTTP only)          │
                       └──────► RefreshTokenRepository (port) ◄── JPA adapter ──► refresh_tokens
                                 receives the hash only
```

測試分三層，各守一件事：

| 測試 | 守什麼 | 關鍵寫法 |
|---|---|---|
| `AuthServiceTest`（單元） | 組裝規則：回傳原文、只存 hash、每次登入一個新家族、密碼錯什麼都不發 | `ArgumentCaptor` 攔下 `save` 的參數再逐欄檢查；hash 的期望值由測試自己算；`verifyNoInteractions` |
| `AuthControllerTest`（slice） | JSON 的 key 名稱是對外合約 | `@MockitoBean AuthService` 回傳兩個不同的值，順序寫反就紅 |
| `RefreshTokenIntegrationTest` | 從 controller 一路寫到真的表 | 用 `JdbcTemplate` 直接查 `token_hash`，不經過 entity 對應 |

**設計權衡**

| 決策 | 優點 | 缺點 |
|---|---|---|
| 簽發搬進 service＋port | controller 只管 HTTP；Step 4 換新可以共用同一套組裝 | 多一個 port 和一個 DTO |
| 期限上下限在啟動時驗證 | 打錯單位（`7` 沒寫 `d`）不會上線 | 要改到 90 天得改程式碼（學習者確認：這是刻意的） |
| 測試的期望值自己算、自己用 SQL 讀 | 實作和讀取路徑錯了測試抓得到 | 測試裡有一份重複的 `sha256Hex` |

**常見誤解**
- ❌ 誤解：`verify(repo).save(captor.capture())` 之後再 `verify(repo).save(captor.getValue())` 就驗證了存進去的內容。
- ✅ 正解：那是套套邏輯——captor 抓的就是那個物件。要打開它，逐欄斷言。
- ❌ 誤解：單元測試綠了，`@Service`／`@Repository` 有沒有加不重要。
- ✅ 正解：單元測試自己 `new`，沒人注入時少了 annotation 抓不到；要靠整合測試啟動 Spring 才驗得到接線。
- ❌ 誤解：IDE 自動 import 的類別名稱對了就好。
- ✅ 正解：`DigestUtils`、`InvalidCredentialsException` 都被 import 成 `…zerodep.shaded…` 的副本；後者還是 checked exception，讓 Mockito 在 stub 那行就拒絕，紅燈原因整個錯掉。看到 `shaded`／`internal` 的 package 一律換掉。
- ❌ 誤解：測試沒加 `@ExtendWith(MockitoExtension.class)`，`@Mock` 也會自動建立。
- ✅ 正解：沒有它，mock 欄位全是 null，NPE 出在測試自己的 `when(...)` 那行。

**一句話記憶法**
> 原文只活在 service 和回應裡；往下只給 hash，往外只給 JSON。測試的答案自己算，別問被測的程式。

---

## 4. 換新：一張券只能用一次

---

**核心概念**
`POST /api/auth/refresh` 收舊券、發一對新的：舊券用一句帶條件的 `UPDATE` 標成用過（DB 保證同一張只有一個人成功），新券沿用舊券的家族和到期時間；整件事在同一個交易裡，任何失敗對外都是同一種 401。

**運作原理**
- **輪替（學習者選 B）**：不輪替的話，被偷的券和正主可以並用 7 天，看不出異狀；輪替讓「同一張券出現兩次」變成可以偵測的痕跡（Step 5）。
- **先查再改 vs 帶條件的 `UPDATE`（E4／E4′；學習者答錯兩次後，遷移題與 4d 預測題答對）**：「先 `SELECT` 看用過沒、再 `UPDATE`」在兩條執行緒同時進來時，兩邊都讀到「沒用過」→ 都成功。把條件寫進 `WHERE`：第一個 `UPDATE` 鎖住那一列，其他人排隊；commit 後 PostgreSQL 用**最新版本**重新檢查 `WHERE` → 0 列。預設的 READ COMMITTED 不報錯（REPEATABLE READ 以上才丟 `could not serialize access`）。規則句：**「檢查」和「修改」分成兩步，中間就有空隙；合成一句，讓 DB 保證只有一個人成功。**
- **工作區（persistence context）與批次 `UPDATE`**：JPQL `UPDATE` 直接改 DB、不經過工作區，DB 也只回「改了幾列」，Hibernate 無從修正桌上的影本。同一個交易裡先 `save`／載入、再 `markUsed`、再查 → 拿到舊影本（`usedAt = null`）。`findByTokenHash` 會送 SELECT，但發現同一個 id 已在桌上就回傳舊的；`findById` 連 SQL 都不送。解法：`@Modifying(clearAutomatically = true)`，並且「先批次 `UPDATE`、再讀」。框架預設不清，因為 `clear()` 清的是整張桌子——未 flush 的修改會消失、手上的 entity 變 detached（讀到舊值看得出來，寫入消失看不出來）。
- **同一個交易（學習者答對）**：「消耗舊券」和「寫入新券」分開時，新券寫入失敗 → 舊券已用掉 → 重試 401；Step 5 之後還會被當成重複使用、整組作廢。放在同一個交易，失敗就一起 rollback，舊券回到沒用過。
- **E5：從名冊認人**：換新的人 access token 通常已經過期，讀不出身分；名冊那一列有 `user_id`，不需要也不能信 client 給的 email。
- **D8 單一 401（學習者選 A）**：不存在、過期、作廢、用過，全部 401 `/problems/invalid-refresh-token`。分開的話等於告訴拿著偷來的券的人「這張曾經是真的」；而且三種情況 client 的動作都一樣（重新登入）。OAuth 2.0 RFC 6749 §5.2 一律回 `invalid_grant`。例外用**無參數建構子＋固定訊息**，`detail` 不可能洩漏是哪一種、也不可能帶進 token 原文。
- **D6 固定期限（學習者選 B）**：新券抄舊券的 `expires_at`；`refresh-token.expiration` 的意義維持「登入最久多久」。升級觸發：使用者抱怨每週要重新登入 → idle＋absolute。
- **查不到使用者（學習者選 A）**：`UserService.findById` 回 `Optional`，由 `AuthService` 丟同一個 `InvalidRefreshTokenException`；這條路幾乎碰不到（`ON DELETE CASCADE` 讓刪帳號時券先消失）。程式碼裡有註解。
- **回應 DTO（學習者選 C）**：`LoginResponse` 改名 `TokenResponse`，登入和換新共用——RFC 6749 §6：換新成功回 §5.1 同一種 access token response。

**實際應用**

```java
// 📍 Where: application/service/AuthService.java
// 🎯 Why: the conditional UPDATE is the only guard; everything after it runs for exactly one caller
// ⚠️ What to notice: markUsed before any read (stale-entity trap); one now; same family, same expiry

@Transactional
public TokenPair refresh(String rawRefreshToken) {
    String tokenHash = sha256Hex(rawRefreshToken);
    ZonedDateTime now = ZonedDateTime.now(clock);

    if (refreshTokenRepository.markUsed(tokenHash, now) == 0) {
        throw new InvalidRefreshTokenException();           // unknown, expired, revoked, used: one answer
    }

    RefreshToken old = refreshTokenRepository.findByTokenHash(tokenHash)
            .orElseThrow(() -> new IllegalStateException("Refresh token row missing right after markUsed"));
    User user = userService.findById(old.getUserId()).orElseThrow(InvalidRefreshTokenException::new);

    return issueTokenPair(user, old.getFamilyId(), old.getExpiresAt(), now);
}
```

```java
// 📍 Where: infrastructure/persistence/SpringDataRefreshTokenRepository.java
@Modifying(clearAutomatically = true)
@Query("UPDATE RefreshTokenEntity t SET t.usedAt = :now WHERE t.tokenHash = :tokenHash"
        + " AND t.usedAt IS NULL AND t.revokedAt IS NULL AND t.expiresAt > :now")
int markUsed(@Param("tokenHash") String tokenHash, @Param("now") ZonedDateTime now);
```

```
8 條執行緒同時換同一張券（READ COMMITTED）
  T1: UPDATE … WHERE used_at IS NULL → 1 列，鎖住 ─► 發新券 ─► commit，放鎖
  T2–T8: UPDATE 同一列 → 排隊 ………………………………► 重新檢查最新版本 → 0 列 → 401
```

測試分四層，每一層抓別層看不到的錯：

| 測試 | 守什麼 | 只有它抓得到的錯（反向檢查實證） |
|---|---|---|
| `RefreshTokenRepositoryIntegrationTest`（真 DB、測試交易） | SQL 條件：只能用一次、過期／作廢回 0；`usedAt` 真的寫入 | 少 `clearAutomatically` → T1 讀回 `usedAt = null`（`Expecting actual not to be null`） |
| `AuthServiceTest`（單元，mock） | 流程：同家族、抄 `expiresAt`、只傳 hash、失敗時什麼都不發 | `expiresAt` 重算而不是抄（預期值刻意選 10/8 ≠ `now + 7d`） |
| `AuthControllerTest`（slice） | HTTP 合約：200 的 JSON key、401 的 `type`／`title`／`detail`、空白 → 400 | 少了 handler → 500（`handleUnexpected` 接走，還會 `log.error`） |
| `RefreshTokenIntegrationTest`（全套） | 端到端：新 access token 能建短網址、DB 同家族、舊券再用／過期／從未發出 → 同一種 401；8 條同時恰好 1 成功、家族 2 列 | 少 `@Transactional` → 4 個都 500（`InvalidDataAccessApiUsageException`）；改成先查再改 → 依序重用照樣綠、**只有併發測試紅**（`expected: 1 but was: 8`） |

**設計權衡**

| 決策 | 優點 | 缺點 |
|---|---|---|
| 帶條件的 `UPDATE` 當唯一防線 | 一句 SQL、不用鎖表、不報錯，DB 保證只有一個人成功 | 繞過工作區 → 要 `clearAutomatically` 和「先改再讀」的紀律 |
| `clearAutomatically = true` | 不管呼叫順序，讀回來都是新的 | 清整個工作區：同交易裡未 flush 的修改會丟（`refresh` 裡 `markUsed` 排第一，所以沒事） |
| 一律 401 同一個 type | 不洩漏券的狀態；client 只要處理一種 | 除錯要看 log |
| 固定期限 | 實作最簡單；設定值意義清楚 | 每 7 天一定要重新登入 |
| `TokenResponse` 共用 | 兩個端點的 JSON 不會漸漸不一致 | 多一個改名 commit；OpenAPI 的 schema 名稱改變 |

**常見誤解**
- ❌ 誤解：兩個請求同時改同一列，DB 會偵測到衝突、讓其中一個報錯（Step 4 開頭答了兩次 C）。
- ✅ 正解：預設 READ COMMITTED 只會排隊。先查再改 → 兩個都成功；條件寫進 `WHERE` → 後到的重新檢查、改到 0 列，不報錯。
- ❌ 誤解：`findById` 會先查 DB，發現工作區有同一個 id 才回傳舊的。
- ✅ 正解：用 id 查時 Hibernate 先看工作區，有就直接給，**一句 SQL 都不送**；用其他欄位查才必須問 DB。
- ❌ 誤解：框架應該預設在批次 `UPDATE` 後清掉工作區。
- ✅ 正解：清掉的是整個工作區，會讓別的未寫回修改默默消失。讀到舊值是看得見的錯，掉資料是看不見的錯。
- ❌ 誤解：單元測試綠了，`@Transactional` 就沒問題。
- ✅ 正解：單元測試自己 `new`，沒有 Spring 代理，拿掉也照綠；只有整合測試會紅（500）。
- ❌ 誤解：「依序重用舊券 → 401」的測試已經證明一張券只能用一次。
- ✅ 正解：先查再改在依序執行時完全正確，錯誤只在同時發生時出現；要用起跑閘門讓 8 條執行緒真的同時開始。
- ❌ 誤解：反向檢查時「程式出錯」等於「測試綠」（4d 預測時說「綠，成功數 8」）。
- ✅ 正解：斷言寫的是「恰好 1 個成功」，程式讓 8 個都成功 → 測試**紅**。測試紅，就是它抓到了錯。

**一句話記憶法**
> 檢查和修改寫成同一句，讓 DB 決定誰贏；繞過工作區就先改再讀；交易包住「用掉舊的」和「發新的」；失敗只有一種說法。

---

## 5. 重複使用偵測：用過的券又出現，就整組作廢

---

**核心概念**
輪替之後，「一張用過的券又被拿來換」只有一種解釋：有兩個人拿著同一張券。伺服器分不出誰是正主，所以作廢整個 family，讓雙方都得重新登入；這筆作廢必須在回 401 之後仍然留在 DB。

**運作原理**
- **5a 誰會拿用過的券來（學習者答 D、「沒辦法分辨」對）**：正主（網路重送、同時換兩次）、偷到舊券的人，或是小偷先換走、正主之後才拿舊券來。三種請求送來的是同一串字，伺服器看不出差別。
- **D3 整組作廢（學習者選 B，理由「跟著業界做法走」）**：決定性的是第三種情況——只回 401 的話，小偷手上的新券可以一路輪替到期滿；作廢整組，攻擊就停了。分不出是哪種情況時，選「最壞結果可以接受」的那個：這裡最壞是正主被登出、重新登入。RFC 9700 §4.14.2："The authorization server cannot determine which party submitted the invalid refresh token, but it will revoke the active refresh token. This stops the attack at the cost of forcing the legitimate client to obtain a fresh authorization grant."
- **D4 嚴格，不設寬容窗口（學習者選 A，「等真的有使用者反映再修」）**：網路重送是廠商常聽到的抱怨（行動網路），但沒有公開數據。Okta 預設放行 30 秒（可設 0–60），Auth0 預設關閉、開了也只放行上一代；IETF OAuth 工作小組的討論裡，規格作者認為寬容窗口不安全（攻擊者看得到正主何時換新），RFC 9700 也沒有提。代價：同一個 client 同時換兩次、或回應在路上遺失 → 被登出；根本解在 client 端（同時只換一次、永遠存最新的券）。我們只存 hash，就算要寬容也不能回傳同一張，只能再發一張（family 分叉）。升級觸發：使用者反映被誤登出 → 寬容窗口，不超過 60 秒。
- **只有「用過」才算證據**：`markUsed` 回 0 之後再查一次那一列，`usedAt` 有值才作廢；過期、作廢但沒換過、根本不存在 → 只回 401。作廢是破壞性的動作，只在有證據時做：`revoked_at` 被寫入，就代表真的出現過重複使用（Step 6 之後還有登出），查事故時不會被過期的券誤觸成假警報。（同一個 family 的 `expires_at` 都一樣，最新那張過期時整組本來就全部失效，所以這條規則守的是資料的意義，不是安全。）
- **E6：例外會把作廢一起 rollback（學習者第一次選 A，縮小題目後答對）**：Spring 不分「故意丟」或「出錯」，`RuntimeException` 離開 `@Transactional` 方法就 rollback——剛寫進去的作廢跟著消失，小偷的新券還能用，而 client 照樣拿到 401，從外面完全看不出來。
- **E6 的解法選 ①（`noRollbackFor`，導師推薦）**：這個例外離開方法時照樣 commit。兩條限制寫在程式碼註解裡：例外只能直接從 `refresh` 丟（E6″：從另一個 `@Transactional` bean 丟出時，那層代理先把交易標成 rollback-only，commit 變成 `UnexpectedRollbackException`、回 500、作廢消失）；不能在存新 token 之後丟（新 token 會存進 DB，呼叫者卻拿到 401）。升級觸發：例外需要從別處丟、或丟出點變多 → ②。
- **`@Transactional` 什麼時候生效（學習者問「要啟動 Spring Boot 才有作用？」）**：兩個條件——物件由 Spring 容器建立（拿到的是代理），而且呼叫從外面經過代理。4d 的併發測試沒發 HTTP，直接呼叫 `@Autowired` 的 `authService.refresh` 也有交易；單元測試 `new AuthService(...)`、類別裡 `this.refresh(...)` 都沒有。
- **`revokeFamily` 的 `AND t.revokedAt IS NULL`**：已作廢的列保留**第一次**作廢的時間（查事故最有用），重複呼叫回 0、不改任何東西。少了 `familyId` 條件會作廢所有人的券、而且不報錯，所以 repository 測試一定放一列別的 family。
- **5d 為什麼要再換一次新 token、還要查 DB**：拿掉 `noRollbackFor` 時，「舊 token 再用一次」照樣是 401——狀態碼只反映「丟了例外」，不反映作廢有沒有留下。要看出差別，得拿同一個 family 的新 token 再換一次（應該 401），或直接查 `revoked_at`。

**實際應用**

```java
// 📍 Where: application/service/AuthService.java
// 🎯 Why: a rotated token coming back means two parties hold it; revoke the family and keep that write
// ⚠️ What to notice: noRollbackFor holds only for a throw directly in this method, before issueTokenPair

// noRollbackFor：回 401 時，下面 revokeFamily 的作廢也要 commit；照預設，例外會讓它跟著 rollback。
// 限制：這個例外只能直接從本方法丟出（從別的 @Transactional bean 丟出仍會 rollback，還會變成 500），
// 也不能在 issueTokenPair 之後丟（新 token 會存進 DB，呼叫者卻拿到 401）。
@Transactional(noRollbackFor = InvalidRefreshTokenException.class)
public TokenPair refresh(String rawRefreshToken) {
    String tokenHash = sha256Hex(rawRefreshToken);
    ZonedDateTime now = ZonedDateTime.now(clock);

    if (refreshTokenRepository.markUsed(tokenHash, now) == 0) {
        // 已經換過的 token 又被拿來用：可能有人持有副本，整個 family 一起作廢（RFC 9700 §4.14.2）。
        // 過期、已作廢但沒換過、或不存在的 token，只回 401。
        refreshTokenRepository
                .findByTokenHash(tokenHash)
                .filter(token -> token.getUsedAt() != null)
                .ifPresent(token -> refreshTokenRepository.revokeFamily(token.getFamilyId(), now));

        throw new InvalidRefreshTokenException();
    }
    // …以下同 §4
}
```

```java
// 📍 Where: infrastructure/persistence/SpringDataRefreshTokenRepository.java
@Modifying(clearAutomatically = true)
@Query("UPDATE RefreshTokenEntity t SET t.revokedAt = :now WHERE t.familyId = :familyId AND t.revokedAt IS NULL")
int revokeFamily(@Param("familyId") UUID familyId, @Param("now") ZonedDateTime now);
```

```
使用者換新過一次，之後小偷拿著舊的 A 來
  使用者: A ─► 換到 B（A.used_at 有值）
  小偷:   A ─► markUsed 0 列 ─► A.used_at 有值 ─► revokeFamily（A、B 都作廢）─► 401
  使用者: B ─► markUsed 0 列（B 已作廢）─► 401 ─► 重新登入
  少了 noRollbackFor：小偷那次的作廢被 rollback ─► 小偷照樣拿到 401 ─► 但 B 還能用
```

| 測試 | 守什麼 | 只有它抓得到的錯 |
|---|---|---|
| `RefreshTokenRepositoryIntegrationTest`（真 DB） | 只作廢那個 family；第二次回 0；保留第一次的時間 | `WHERE` 少了 `familyId` → 別的 family 也被作廢 |
| `AuthServiceTest` R2／R4／R5（單元，mock） | 用過 → 呼叫 `revokeFamily`、不發新券；不存在、過期沒換過 → 不呼叫 | 實作寫成「失敗就作廢」→ R5 紅 |
| `RefreshTokenIntegrationTest` 5d（全套） | 作廢在回 401 之後還留在 DB：舊 token 401 → 新 token 也 401 → 整個 family 的 `revoked_at` 都有值 | 少了 `noRollbackFor` → **只有它紅**（實測：`Status expected:<401> but was:<200>`，斷在新 token 那行；I2 與 9 個單元測試照綠） |

**設計權衡**

| 決策 | 優點 | 缺點 |
|---|---|---|
| 整組作廢（D3） | 小偷先換走時也能停下攻擊 | 正主也被登出 |
| 嚴格、無寬容窗口（D4） | 不留空檔給攻擊者；實作簡單 | 網路重送、同時換兩次 → 被登出（4d：贏家的新券也被另外 7 條觸發的作廢帶走） |
| `noRollbackFor`（E6 ①） | 改一行；兩個丟出點都在 `refresh` 裡 | 從 `throw` 那行看不出會 commit；從別的 bean 丟會 500；只靠註解和 5d 守 |
| 被比較：② 交易結束後才丟 | 最乾淨：commit 完才決定回 401 | 多一個 bean 和結果型別；self-invocation 陷阱 |
| 被比較：③ 作廢放 `REQUIRES_NEW` | 作廢自成一個交易，外層怎樣都不影響 | 一個請求同時佔兩條連線（池 10 條），被攻擊時最容易卡住 |
| `revokedAt IS NULL` | 保留第一次作廢的時間；重複呼叫無害 | 回傳的列數只算這次新作廢的 |

**常見誤解**
- ❌ 誤解：作廢已經寫進 DB，之後丟例外不會影響它（E6 第一次選 A）。
- ✅ 正解：同一個交易裡的寫入要等 commit 才算數；`RuntimeException` 離開 `@Transactional` 方法 → rollback，作廢一起消失。
- ❌ 誤解：加了 `noRollbackFor`，這個例外從哪裡丟都會 commit。
- ✅ 正解：例外若先穿過另一個 `@Transactional` bean，那層代理照自己的規則把交易標成 rollback-only → `UnexpectedRollbackException`、500。
- ❌ 誤解：單元測試綠，`noRollbackFor` 就有作用（學習者答對「不會紅」，但說不出原因）。
- ✅ 正解：`new` 出來的物件沒有代理，annotation 沒人讀；mock 的 `revokeFamily` 只記下被呼叫，沒有東西可以 rollback。只有 5d 會紅。
- ❌ 誤解：斷言全部成立，測試就會綠（R5 的訊息看不懂）。
- ✅ 正解：strict stubs 在測試通過後檢查每個 `when(...)` 有沒有被用到，沒用到 → `UnnecessaryStubbingException`。測試本身已經失敗時跳過這項檢查（所以 R4 只報 `Wanted but not invoked`），免得多餘的訊息蓋住真正的錯。
- ❌ 誤解：舊 token 再用拿到 401，就證明作廢生效了。
- ✅ 正解：401 只說明丟了例外；作廢被 rollback 時一樣是 401。要拿新 token 再換一次，或直接查 DB。

**一句話記憶法**
> 分不出誰是正主，就讓兩邊都重新登入；回錯誤時還要留下的寫入，得告訴交易別 rollback——而這件事只有真的經過 Spring 的測試看得到。

---

## 6. 登出、限流、清理、文件

---

**核心概念**
登出作廢送來那張 token 所屬的整個 family，不管 token 是否有效都回 204；兩個公開端點各加一條限流，防的是 DB 負擔而不是猜 token；每天清掉過期超過 7 天的列，條件只看到期時間；README、smoke 腳本與〈停用帳號〉runbook 跟上新的行為。

**運作原理**
- **D7 登出範圍（學習者選 B，理由與 A／B 比較題沒答 → 導師補）**：正常登出送的是最新那張，同 family 其他列都已用過、本來就換不出東西，所以「只作廢這一張（A）」和「作廢整個 family（B）」結果相同；差別出在送來的是舊的那張（client 存錯、或別人手上的舊副本）——A 只作廢一張早就沒用的，最新那張照樣能換，使用者以為登出了其實還在；B 不管拿到這次登入的哪一張都真的登出。C（全部裝置）會讓手機登出連筆電一起登出，記成之後的功能（改密碼、帳號外洩時需要）。
- **一律 204（學習者選 A，理由「三種狀況 token 都無法再被使用」）**：不存在、已登出、已過期，登出的目的都已達成，和 P4-04「重複 DELETE 也回 204」同一個道理（冪等）。RFC 7009 §2.2：無效的 token 不回錯誤，"since the client cannot handle such an error in a reasonable way"。`/logout` 不看 access token——持有 refresh token 本身就是憑證；空白 body 仍是 400（請求格式錯，不是 token 的狀態）。
- **request DTO 另建 `LogoutRequest`（學習者選 C，理由是自己提出的「共用的名字會帶來誤解」）**：導師原本推薦改名 `RefreshTokenRequest` 共用，收回：名字可讀成「要求換新 token」，而且專案的 request 類別依動作命名（`LoginRequest`、`RegisterRequest`、`CreateUrlRequest`）；OAuth 本身也是兩種請求（RFC 6749 §6 的 `refresh_token`、RFC 7009 §2.1 的 `token`）。代價是遮蔽 token 的 `toString` 寫兩份 → 兩支測試各守一份；順便發現 `RefreshRequest` 的遮蔽原本沒有任何測試釘住。
- **`logout` 也要 `@Transactional`（回憶題答對「單元不紅、接上端點才出問題」，問題內容由導師補）**：Spring Data 只替內建的 `save`、`findById` 這類方法加交易，自己用 `@Query` 宣告的方法預設沒有；`@Modifying` 的 UPDATE 一定要在交易裡 → 少了它是 500（`InvalidDataAccessApiUsageException: Executing an update/delete query`）。反向檢查三支整合測試都紅（預測全對），但 `logout("never-issued-token")` 那行照過：查不到就不呼叫 `revokeFamily`，沒有 UPDATE 就不需要交易。
- **端點還沒寫時是 404**：沒有 handler 接這個路徑 → `NoResourceFoundException` → 404。不是 401／403：controller 測試關掉了 filter，正式環境 `/api/auth/**` 也是公開的。
- **D9 限流（學習者答對「防的是 DB 負擔，32 bytes 亂數猜不到 → 比 login 寬鬆」）**：refresh 容量 20、每分鐘回補 5（學習者定；`refillGreedy` 平均每 12 秒 1 個 → 每個 IP 每小時 300 次 ≈ 同一個 IP 後面 75 個登入）；logout 容量 10、每分鐘回補 1（導師提議，一次登入只登出一次）。各一條 policy，名字是 bucket key 的一部分，不能重複。matcher 測試只證明「有被限流」，證明不了「用的是哪組數字」——反向檢查把 refresh 接成 `login()` 的設定，只有 429 測試在第 6 次請求紅。測試的回補週期要和正式一樣用分鐘：寫成每秒補 5 個，迴圈一慢就偶發失敗。按 IP 的限流擋不住分散在很多 IP 的請求。
- **清理條件只看到期時間（縮小題答對）**：清掉「用過但還沒過期」的列 → 情況②（小偷先換走、正主拿舊的來）查不到 → 不作廢 → 小偷的新券一路換到期滿，正好破壞 D3 要處理的情況。清掉「已作廢」的對偵測安全但丟掉證據；「已過期」安全，因為 D6 讓同一個 family 一起到期。Django Simple JWT 的 `flushexpiredtokens` 也只刪過期的。
- **D11 現在做（學習者選）、保留 7 天、每天 04:00 UTC（學習者理由：一個人持續使用 7 天約 200 KB、前期人少；升級觸發：系統有壓力 → 每小時）**：`fixedDelay` 啟動就先跑一次，整合測試的 Spring context 也會開排程，會在測試中途刪資料；cron 選一個測試碰不到的時間。只有一個 app instance 才不會重複執行（`DELETE` 冪等，重複也無害，但多台時通常會加 ShedLock 之類的鎖）。
- **`@Scheduled` 少了 `@EnableScheduling` 完全沒反應**：沒有錯誤、沒有警告、app 照常啟動，排程就是不跑。單元測試直接呼叫方法看不到，所以用 `SchedulingIntegrationTest` 問 Spring「排了哪些工作」。注入用 `ObjectProvider` 而不是 `List`：排程沒開時拿到空清單，失敗訊息才看得懂。
- **文件（學習者選「全部給導師寫」）**：smoke 腳本 7 → 10 步（登入後換新、後面改用新的 access token、最後登出 204 → 同一張 refresh 401）；〈停用帳號〉第 1 步在同一個交易裡作廢 refresh token，第 3 步單獨再跑一次——第 1 步執行時正在進行的換新，可能在 UPDATE 讀過表之後才 commit 新 token（READ COMMITTED：UPDATE 看不到它開始之後才 commit 的列）；README 的已知限制寫明 access token 無法作廢、refresh token 放 JSON body（瀏覽器前端要改 `HttpOnly` cookie，那時要處理 CSRF）。
- **寫註解的規則（學習者要求）**：程式碼註解只用程式裡本來就有的詞（token、family、revoke），不要用上課才懂的說法（「券」「工作區」「0 列分支」）；每處只講一件事，寫「限制是什麼、違反了會怎樣」，不講框架內部機制。

**實際應用**

```java
// 📍 Where: application/service/AuthService.java
// 🎯 Why: logout ends the whole login, whichever of its tokens is presented
// ⚠️ What to notice: no exception on an unknown token (the controller always answers 204); @Transactional for the UPDATE

@Transactional
public void logout(String rawRefreshToken) {
    ZonedDateTime now = ZonedDateTime.now(clock);

    refreshTokenRepository
            .findByTokenHash(sha256Hex(rawRefreshToken))
            .ifPresent(token -> refreshTokenRepository.revokeFamily(token.getFamilyId(), now));
}
```

```java
// 📍 Where: application/service/RefreshTokenCleanupService.java
static final Duration RETENTION = Duration.ofDays(7);

@Scheduled(cron = "0 0 4 * * *", zone = "UTC")
@Transactional
public void purgeExpired() {
    ZonedDateTime cutoff = ZonedDateTime.now(clock).minus(RETENTION);
    int deleted = refreshTokenRepository.deleteExpiredBefore(cutoff);   // DELETE … WHERE expires_at < :cutoff
    log.info("Purged {} refresh tokens that expired before {}", deleted, cutoff);
}
// infrastructure/config/SchedulingConfig: @Configuration @EnableScheduling — without it nothing above ever runs
```

```sql
-- docs/deploy.md〈Disable an account〉step 1 (inside the same BEGIN … COMMIT as the password lock); step 3 runs it again
UPDATE refresh_tokens SET revoked_at = now()
  WHERE user_id = (SELECT id FROM users
                    WHERE email = lower('EMAIL') AND password_hash LIKE '!disabled%')
    AND revoked_at IS NULL;
```

| 測試 | 守什麼 | 只有它抓得到的錯（反向檢查實證） |
|---|---|---|
| `AuthServiceTest` L1／L2（單元） | 查得到 → 作廢那個 family；查不到 → 什麼都不做、不丟例外 | 空方法 → L1 `Wanted but not invoked`（L2 照綠：否定型測試） |
| `AuthRequestTest`（單元） | 兩個 request 的 `toString` 都不含 token | 拿掉任一個 `toString` → 對應那支紅（學習者回報，沒貼輸出） |
| `AuthControllerTest`（slice） | 204 且沒有 body、呼叫 `logout`；空白 → 400、完全不呼叫 service | 沒有端點 → 兩支都 `but was:<404>` |
| `ApiDocsIntegrationTest` | `/logout` 是公開端點、文件寫的是 204 | 沒有端點 → `No value at JSON path` |
| `RefreshTokenIntegrationTest` 三支 | 拿舊的登出 → 目前那張也 401（D7 B）；登出一個登入，另一個照樣 200；不存在／重複登出 → 204 | 少了 `@Transactional` → 三支都 `expected:<204> but was:<500>` |
| `RateLimitFilterTest` | refresh、logout 都有被限流；refresh 第 21 次 429 | 接錯設定（用了 login 的 5）→ 只有 429 測試在第 6 次紅 |
| `RefreshTokenRepositoryIntegrationTest` | 只刪比 cutoff 早過期的；剛好在 cutoff、用過但未過期的都留著 | 條件改成「刪用過的」→ 會紅（沒有實跑） |
| `RefreshTokenCleanupServiceTest`（單元） | cutoff = 現在 − 7 天 | 空方法 → `Wanted but not invoked` |
| `SchedulingIntegrationTest` | `purgeExpired` 真的註冊成排程 | 少了 `@EnableScheduling` → 全套件只有它紅（`Expecting ListN: [] to contain`） |
| `scripts/smoke.sh`（CI 的 smoke job） | 經過 nginx：換新 200、登出 204、登出後換新 401 | nginx／compose 的接線（測試看不到） |

**設計權衡**

| 決策 | 優點 | 缺點 |
|---|---|---|
| 登出＝作廢整個 family（D7 B） | 拿到這次登入的哪一張都能真的登出 | 「全部裝置登出」要另外做 |
| 登出一律 204 | 冪等；client 不用處理一種沒辦法處理的錯誤 | 打錯 token 也看不出來 |
| 另建 `LogoutRequest` | 名字表達用途、符合命名慣例 | 遮蔽的 `toString` 兩份，要兩支測試守 |
| refresh 20＋5/分、logout 10＋1/分 | NAT 後面多人共用 IP 也夠用；擋住單一 IP 灌 DB | 擋不住分散的來源 |
| 現在就清、只看到期時間、保留 7 天 | 表不會無限長；偵測不受影響；查事故有一週緩衝 | 第一次用排程；多 instance 時要處理重複執行 |
| 每天 04:00 UTC（cron） | 時間固定、測試碰不到 | 表長得快時一次刪很多 → 升級觸發：每小時 |

**常見誤解**
- ❌ 誤解：登出時只作廢送來的那一張，和作廢整個 family 一樣（D7 只回答 B、沒說差別）。
- ✅ 正解：只有送來最新那張時一樣；送來舊的那張時，只作廢它等於沒登出。
- ❌ 誤解：拿舊的 A 來換反正都是 401，清掉用過的列沒差（6c 問題 1 的反問）。
- ✅ 正解：拿 A 的人一定 401，差別在**另一張 B 的命運**：A 的列還在 → 查得到「用過」→ 整組作廢；被清掉 → 查不到 → B 繼續換到期滿。
- ❌ 誤解：加了 `@Scheduled` 排程就會跑。
- ✅ 正解：要有 `@EnableScheduling`；少了它不會有任何錯誤或警告，排程就是不跑。
- ❌ 誤解：matcher 測試綠，限流設定就對了。
- ✅ 正解：它只證明「有被限流」；複製貼上接錯設定，只有數到容量的 429 測試抓得到。
- ❌ 誤解：單元測試綠，`logout` 的交易就沒問題。
- ✅ 正解：`new` 出來的 service 沒有交易，mock 也不執行 SQL；少了 `@Transactional` 只有整合測試看得到（500）。

**一句話記憶法**
> 登出就結束整次登入、而且永遠說好；公開端點限的是成本；清理只刪過期的，因為「用過」正是偵測要讀的證據；排程沒開，不會有人告訴你。

---

## 7. 主題關聯圖

```
                 登入（§3）
                    │ 發 access 15m ＋ refresh 7d（family 新開，§2 名冊只存 hash）
                    ▼
   ┌──────────── 換新（§4）──────────────┐
   │ 帶條件的 UPDATE：只有一個人成功      │
   │ 新券抄 family、抄 expires_at（D6）   │
   └───────┬─────────────────────────────┘
           │ 0 列＋used_at 有值
           ▼
   重複使用偵測（§5）──► revokeFamily ◄── 登出（§6，D7：整個 family）
           │  noRollbackFor：401 也要留下作廢                ▲
           │                                                 │ runbook：鎖帳號時
           ▼                                                 │ 作廢該使用者全部 token
   清理排程（§6）：只刪 expires_at 早於 7 天前的列 ──► 不能刪「用過但沒過期」的（偵測的證據）

   前後任務：P2-04 JWT（access token 的驗證只看簽章＋exp → 登出後最多再用 15 分鐘）
             P4-04 軟刪除（重複 DELETE 也回 204 → 重複登出也回 204）
             P4.5-02 限流（不用登入就能觸發的成本）→ §6 的 refresh／logout policy
             P4.6-01 停用帳號 runbook → §6 補上作廢 refresh token
             B-03 清除過期連結（沿用 §6 的 SchedulingConfig）、B-07 OAuth（登入後也發這一對）、
             B-09 DTO 轉 record（`toString` 遮蔽）、B-25 停權狀態（`/refresh` 也要檢查）
```

---

## 8. 建議的下一步

1. **實作（下一個任務）：** roadmap 的前緣是 **P4.6-02**（`expiresAt` 沒有上限，超出 PostgreSQL 的範圍會變成 500）。和 B-01 相關的後續：B-03 做排程時直接沿用 `SchedulingConfig`；B-07（OAuth 登入）登入成功後要發同一對 token；B-25 加停權狀態時，`/refresh` 也要檢查。
2. **閱讀：** [RFC 9700 §4.14（Refresh Token Protection）](https://www.rfc-editor.org/rfc/rfc9700#section-4.14)；[RFC 7009（Token Revocation）](https://www.rfc-editor.org/rfc/rfc7009)；Spring Framework 參考文件的〈Task Execution and Scheduling〉一章。
3. **思考：** access token 目前登出後最多還能用 15 分鐘。如果要讓它「立刻失效」，有哪幾種做法（例如把 access token 縮短、在 filter 查一份黑名單、在 JWT 裡帶 family 並查它有沒有被作廢）？每一種會讓「驗證 access token 不查 DB」這個前提付出什麼代價？

---

## 附錄：查證紀錄

- **業界做法（2026-11-19 查官方文件）：** [Microsoft — Refresh tokens](https://learn.microsoft.com/en-ca/entra/identity-platform/refresh-tokens)、[Amazon Cognito — Refresh tokens](https://docs.aws.eu/cognito/latest/developerguide/amazon-cognito-user-pools-using-the-refresh-token.html)、[Auth0 — Refresh Tokens Format](https://community.auth0.com/t/refresh-tokens-format/188035)、[Keycloak — Storing sessions in Keycloak 26](https://www.keycloak.org/2024/12/storing-sessions-in-kc26)、[Ory Hydra — Dependencies](https://www.ory.com/docs/hydra/self-hosted/dependencies-environment)、[Simple JWT — Blacklist app](https://django-rest-framework-simplejwt.readthedocs.io/en/latest/blacklist_app.html)、[Spring Authorization Server — Redis how-to](https://docs.spring.io/spring-authorization-server/reference/guides/how-to-redis.html)
- **學習者實測：** Step 2 紅燈：`MigrationIntegrationTest` 新測試在建表前失敗，訊息 `Expecting any element of: [] to satisfy …`（表不存在）；V5＋entity 後導師重跑 `./gradlew check`：214 個測試全綠。
- **學習者實測（Step 3）：** `RefreshTokenPropertiesTest` 紅燈階段 6 紅 3 綠（範圍外的值紅、範圍內與預設綠）；`AuthServiceTest` 4 紅（NPE、`Wanted but not invoked` ×2、`Expecting code to raise a throwable`）→ 4 綠；反向檢查（`familyId` 改成欄位）只有 T3 紅；3e 兩紅（`Status expected:<200> but was:<500>`、`expected: 1 but was: 0`）→ 綠。`./gradlew check`：223 → 228 → 230，導師每次重跑確認。
- **導師查證（Step 3）：** `DurationStyle` 在 jshell 驗過 `7`（無單位＝毫秒）、`59m`、`3599s`、`721h`、`31d` 的解析結果；AssertJ 的 `Duration` 訊息印 `168H` 而不是 `PT168H`。`javap` 確認 docker-java 內的 shaded `InvalidCredentialsException` 繼承 `Exception`（checked），Mockito 回 `Checked exception is invalid for this method!`。3e 先在暫存副本跑過：舊 controller＋新測試 → 500；換 `AuthService` 後綠；拿掉 `@MockitoBean JwtTokenProvider` 仍綠；`check` 230 個全綠（`userRepo.deleteAll()` 靠 `ON DELETE CASCADE` 帶走 refresh tokens）。
- **學習者實測（Step 4）：** 4a T1 紅在 `isNotNull`（`Expecting actual not to be null`）→ 加 `clearAutomatically` 後綠；4b-4 三紅（NPE `"pair" is null`、`Expecting code to raise a throwable` ×2）→ 綠；4c-2 階段 1 C2 `expected:<401> but was:<500>`；4c-3 反向檢查（拿掉 `@Transactional`）4 個都 `but was:<500>`，log 有 `InvalidDataAccessApiUsageException: Executing an update/delete query`；4d 反向檢查（先查再改）只有併發測試紅（第 163 行，`successes` 斷言），依序重用照樣綠。`./gradlew check`：233 → 236 → 241 → 245 → 246，導師每次重跑確認。
- **導師查證（Step 4，暫存副本）：** `@Modifying` 在交易外 → `InvalidDataAccessApiUsageException`；8 條各自交易 → 恰好 1 個得到 1；同交易 `save` → `markUsed` → `findByTokenHash` 拿到 `usedAt = null`、DB 已有值；Hibernate SQL log：`findById` 0 句、`findByTokenHash` 1 句 SELECT，兩者都回同一個物件（`same=true`）；先查再改的版本跑 3 次都 `expected: 1 but was: 8`。RFC 6749 §5.2（`invalid_grant`）、§6（換新回 §5.1 的格式）。JPA 規格 §4.10「批次操作不會同步到 persistence context」來自二手引用：[GlassFish 郵件列表](https://download.oracle.com/javaee-archive/glassfish.java.net/persistence/2007/01/2614.html)、[JHU 課程](https://jcs.ep.jhu.edu/ejava-javaee/coursedocs/content/html/jpa-queryex-bulkupdate.html)。
- **版本：** Spring Boot 3.5.16、Bucket4j 8.22.0、jjwt 0.13.0、springdoc 2.10.0、PostgreSQL 16。
- **學習者實測（Step 6）：** 6a L1 `Wanted but not invoked: revokeFamily(...)`＋`Actually, there were zero interactions with this mock.`（預測「第一支紅、第二支綠」正確）；端點紅燈兩支 `but was:<404>`、ApiDocs `No value at JSON path`；拿掉 `logout` 的 `@Transactional` → 三支 `Status expected:<204> but was:<500>`、斷在第一次登出真的 token 那行（預測全對）；`RateLimitFilterTest` matcher 與 429 兩支紅 → 接好 policy 後綠，接成 `login()` 的設定 → 第 91 行 `Expecting actual not to be null`；`RefreshTokenCleanupServiceTest` `Wanted but not invoked: deleteExpiredBefore(2026-11-18T04:00Z)`；只加 `@Scheduled` → `Expecting ListN: [] to contain: [...purgeExpired]`。`./gradlew check`：254 → 258 → 261 → 262 → 265（導師在 6b 前每次重跑確認；之後以學習者回報為準）。
- **導師查證（Step 6）：** RFC 7009 §2.1／§2.2（rfc-editor.org，經 web-fetch）。每個子步驟先在暫存副本跑過：`exp6a`（logout 單元測試紅綠）、`exp6a2`（兩個 request 的 `toString` 紅燈與反向檢查）、`exp6a2b`（端點紅燈 404、ApiDocs 紅燈）、`exp6a3`（三支整合測試；拿掉 `@Transactional` → 3 個 500，log `InvalidDataAccessApiUsageException` ×3）、`exp6b`（限流紅燈、接錯設定只有 429 測試紅、`check` 262）、`exp6c`（清理全套；拿掉 `@EnableScheduling` → 265 個只有 `SchedulingIntegrationTest` 紅；`List` 注入是 `UnsatisfiedDependencyException` → 改 `ObjectProvider`）。6d 在臨時 compose 專案（不固定 container 名稱、自己的 app image、nginx 8088；學習者的 stack 沒動）跑新的 smoke 腳本 10 步全過；runbook 演練：登入兩次的帳號 `UPDATE 2`，之後兩張 refresh 都 401、別人的 200、登入 401（log 有 BCrypt 警告），佔位字沒換與第 3 步重跑都 `UPDATE 0`；演練中登入撞到限流 429，重啟臨時 app 重設 bucket 後重跑。臨時 stack 已 `down -v`。
- **學習者實測（Step 5）：** 5c-1 `revokeFamily` 的 repository 測試綠（沒有紅燈階段：方法還不存在時編譯不過）；5c-2 R4 `Wanted but not invoked: mockRefreshTokenRepository.revokeFamily(...)`（附「只有 1 次互動：`markUsed`」）、R5 `UnnecessaryStubbingException`（指向 `findByTokenHash` 的 stub）→ 實作後綠；5d 反向檢查（拿掉 `noRollbackFor`）預測「斷在 `refresh(newRefresh)`」正確，`Status expected:<401> but was:<200>`。`./gradlew check`：247（5c-1）→ 250（5d），導師重跑確認。
- **導師查證（Step 5，暫存副本）：** E6／E6′／E6″——plain `@Transactional` → `revoked_at` NULL；`noRollbackFor` 直接丟 → 有值；`noRollbackFor` 但例外從另一個 `@Transactional` bean 丟出 → `UnexpectedRollbackException: Transaction silently rolled back because it has been marked as rollback-only`、NULL。5c、5d 全流程先在副本跑過：拿掉 `noRollbackFor` 只有 5d 紅、`AuthServiceTest` 9 綠；兩種註解寫法都過 `spotlessCheck`。RFC 9700 §4.14.2、§2.2.2 原文（[rfc-editor.org](https://www.rfc-editor.org/rfc/rfc9700)）；寬容窗口：Okta 文件（grace period 預設 30 秒，0–60）、Auth0 文件〈Configure Refresh Token Rotation〉（leeway 預設關閉、只放行上一代）、IETF OAuth WG 郵件列表〈Rotating RTs and grace periods〉（Aaron Parecki 2021-11-02、Neil Madden）。
- **導師查證：** `JwtAuthenticationFilter.doFilterInternal` 只呼叫 `validateToken`（簽章＋`exp`）就設定登入身分；`application-dev.yaml` 的 `org.hibernate.orm.jdbc.bind: TRACE` 會印出 SQL 參數值；token 範例由 `head -c 32 /dev/urandom | base64`（轉 url-safe、去 `=`）＋`sha256sum` 產生。

---

*此筆記由 Backend Tutor（Socratic Teaching Session）生成。*
