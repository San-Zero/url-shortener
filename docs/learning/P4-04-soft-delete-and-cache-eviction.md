# 📚 學習筆記：URL 軟刪除——專用回傳型別、cache port 與停用時清 cache

> **學習日期：** 2026-11-04 – 11-06
> **涵蓋主題：** P4-04、還 review 2026-10-16 §F9 的設計債（`resolveForRedirect`＋`RedirectTarget`、cache port、ArchUnit 規則）、
> 型別放哪一層、軟刪除 vs 硬刪除、停用的錯誤契約（410＋新 type）、`DELETE` 端點與冪等、cache 要清哪些 key、清 cache 的時機（commit 之後）、
> cache-aside 的剩餘競態、測試分工與 mutation
> **學習者程度：** Intermediate（P2-06 做過 cache-aside；P3-02 踩過「cache 命中時 `Url` 只有一半」；P4-03 做過錯誤契約）
>
> **成果：** `04804a5` `refactor(url): resolve redirects to a dedicated RedirectTarget`、
> `ea5cd85` `refactor(url): reach the cache through a UrlCache port`、
> `7b9d74a` `feat(url): reject deactivated URLs on redirect with 410`、
> `88183c6` `feat(url): let owners deactivate a URL with DELETE /api/urls/{code}`（全套 164 綠＋`./gradlew check`）

---

## 目錄
0. [整條線（先看這張）](#0-整條線先看這張)
1. [名字是慣例，型別是強制：`RedirectTarget`](#1-名字是慣例型別是強制redirecttarget)
2. [型別放在哪一層：所有使用者裡最內層的那一層](#2-型別放在哪一層所有使用者裡最內層的那一層)
3. [cache port 與 ArchUnit：先看規則紅，再讓它綠](#3-cache-port-與-archunit先看規則紅再讓它綠)
4. [軟刪除 vs 硬刪除](#4-軟刪除-vs-硬刪除)
5. [停用的連結回什麼：410＋新 type](#5-停用的連結回什麼410新-type)
6. [停用端點：`DELETE`、冪等與重複停用](#6-停用端點delete冪等與重複停用)
7. [清 cache：清哪些 key、什麼時候清、剩下的競態](#7-清-cache清哪些-key什麼時候清剩下的競態)
8. [測試怎麼分工](#8-測試怎麼分工)
9. [決策總表](#9-決策總表)
10. [主題關聯圖](#10-主題關聯圖)
11. [建議的下一步](#11-建議的下一步)

---

## 名詞表

本篇第一次出現的專有名詞與縮寫。舊筆記定義過的詞寫「見 [筆記檔名]」。

| 名詞 | 全名／中文 | 白話定義 | 出現在 |
|------|-----------|---------|--------|
| cache 命中 | cache hit | Redis 裡已經有這個 code，不查 DB | §1 |
| source of truth | 資料的正本 | 這份資料以誰為準；本專案是 DB，cache 只是副本 | §1 |
| port | 埠 | 內層定義的介面，外層的 adapter 實作它（例：`UrlRepository`、`UrlCache`） | §2、§3 |
| ArchUnit | — | 用測試檢查「哪個 package 可以依賴哪個」的函式庫；讀的是編譯後的 class 檔（見 `P2.5-07-ci-github-actions-and-archunit.md`） | §3 |
| `resideInAnyPackage` | — | ArchUnit 的寫法：符合多個 package 中任一個就算 | §3 |
| `NoUniqueBeanDefinitionException` | — | Spring 啟動時找到兩個以上符合型別的 bean、又沒規則選一個 → 拒絕啟動 | §3 |
| `@Primary` | — | 標記「同型別有多個 bean 時，優先注入這一個」 | §3 |
| hard delete | 硬刪除 | `DELETE FROM urls …`，那一列真的消失 | §4 |
| soft delete | 軟刪除 | `UPDATE urls SET is_active = false`，那一列還在，只是不再服務 | §4 |
| `ON DELETE CASCADE` | — | 外鍵設定：被參照的列刪掉時，參照它的列一起刪掉 | §4 |
| 410 Gone | — | HTTP 狀態碼：資源以前存在、現在永久不在；404 只說「找不到」 | §5 |
| 204 No Content | — | 成功，但回應沒有 body | §6 |
| idempotent | 冪等 | 同一個請求送一次和送很多次，**伺服器狀態**結果一樣（不要求回應相同） | §6 |
| PATCH | — | 只修改資源一部分欄位的 HTTP method | §6 |
| AIP | API Improvement Proposals | Google 的 API 設計指南（AIP-135 Delete、AIP-164 軟刪除） | §6 |
| `allow_missing` | — | AIP 的請求欄位：資源不存在也算成功 | §6 |
| evict | 逐出 | 把某個 key 從 cache 刪掉 | §7 |
| READ COMMITTED | — | PostgreSQL 預設隔離等級：只看得到別人已 commit 的資料（見 `P3.5-01-generated-code-alias-collision.md`） | §7 |
| MVCC | Multi-Version Concurrency Control，多版本並行控制 | 同一列保留新舊版本；讀的人讀最後一個已 commit 的版本，不會被寫的人卡住 | §7 |
| cache-aside | — | 讀的時候才把資料放進 cache（本專案的做法，見 `P2-06-redis-cache-service.md`） | §7 |
| mutation | 變異測試（手動版） | 故意把程式改壞，確認測試會紅，證明測試真的在守那一行 | §8 |
| `never()` | — | Mockito：等於 `times(0)`，「這個方法一次都沒被呼叫」 | §8 |
| `ArgumentCaptor` | — | Mockito：抓下傳給 mock 的參數，事後檢查 | §8 |

---

## 0. 整條線（先看這張）

| # | 現況 | 後果 | 解法 | Step |
|---|---|---|---|---|
| 1 | cache 命中時 `findByShortCode` 回傳的 `Url` 只有 `id`、`originalUrl`：`userId` 是 `null`，`isActive` 永遠是 `true` | 停用端點若拿它判斷擁有者 → **只在 cache 有值時**連擁有者都 403 | 改名 `resolveForRedirect`，回傳 `RedirectTarget(id, originalUrl)` | 1 `04804a5` |
| 2 | `UrlService` 直接 import `RedisCacheService` | application → infrastructure 的反向依賴；ArchUnit 加不了規則 | `domain/port/UrlCache`＋兩條 ArchUnit 規則 | 2 `ea5cd85` |
| 3 | redirect 兩條路徑都不看 `is_active`（`Url.isAvailable()` 沒人呼叫） | 停用了照樣轉址 | DB 路徑：停用 → 過期 → 才 `set`；停用 → 410 `/problems/url-deactivated` | 3 `7b9d74a` |
| 4 | 沒有停用功能 | 擁有者停不掉自己的連結 | `DELETE /api/urls/{code}` → 204、只限擁有者、commit 後清兩個 key | 4 `88183c6` |

做完後：

```
anyone  GET /{code}                          before: 302    after deactivation: 410 at once
owner   DELETE /api/urls/{code} + Bearer     204 (again: 204);  stranger: 403;  unknown: 404

before:  UrlService ──────────────────────────────► RedisCacheService
after:   UrlService ──► UrlCache (interface) ◄──── RedisCacheService
         application    domain/port                infrastructure
```

Step 1、2 是重構（行為不變，測試數量不變）；Step 3、4 才改行為。

---

## 1. 名字是慣例，型別是強制：`RedirectTarget`

---

**核心概念**
一個方法如果只能回傳「一半的資料」，就讓它的回傳型別也只有那一半，誤用的程式根本寫不出來。

**運作原理**
- cache 只存 `{"id","originalUrl"}`。舊的 `RedisCacheService.get` 把這兩個值塞回 `Url.builder()`，其他欄位就是預設值：`userId == null`、`isActive == true`。
- `Url.isOwnedBy(requesterId)` ＝ `requesterId != null && requesterId.equals(this.userId)` → 遇到 `this.userId == null` 一律 `false`。

| 步驟 | cache 沒命中 | cache 命中 |
|---|---|---|
| 查 URL | DB → `Url{userId=7}` | Redis → `Url{userId=null}` |
| `isOwnedBy(7)` | `7.equals(7)` → `true` | `7.equals(null)` → `false` |
| 結果 | 通過 | **403** |

- 結果隨 cache 狀態變：連結剛被點過 → 擁有者停用失敗；隔天 cache 過期 → 又成功。本機測試 cache 通常是空的 → 測試全綠。
- 三種防法：A 讓 cache 也存 `userId`／`isActive`；B 只改名；C 改名＋專用型別。只有 **C 讓誤用編譯不過**。
- 在**半空物件誕生的地方**就消滅它：`RedisCacheService.get` 直接回傳 `RedirectTarget`，不是讓 `UrlService` 事後轉換（那樣半空的 `Url` 還在 adapter 裡，下一個直接呼叫 `get` 的人照樣拿到 `userId == null`）。

**實際應用**
```java
// 📍 Where: domain/model/RedirectTarget.java、infrastructure/cache/RedisCacheService.java、application/service/UrlService.java
// 🎯 Why: redirect 只需要 id（記點擊）和 originalUrl（Location），型別就只給這兩個
// ⚠️ What to notice: set 還是收 Url——算 TTL 要 expiresAt；get／set 型別不對稱是刻意的

public record RedirectTarget(Long id, String originalUrl) {}

public Optional<RedirectTarget> get(String shortCode) {
    ...
    return Optional.of(new RedirectTarget(cachedUrl.id(), cachedUrl.originalUrl()));
}

public Optional<RedirectTarget> resolveForRedirect(String code) {
    return urlCache.get(code).or(() -> findAndCache(code));
}
```

- `CachedUrl`（序列化格式）**保留**，不和 `RedirectTarget` 合併：cache 不序列化 domain 型別，否則改 domain record 的欄位名＝靜默改壞 cache 格式（P3-01 §F8 決策）。
- 參數改名 `code`：它可能裝 short code，也可能裝 alias。

**設計權衡**

| 優點 | 缺點 |
|------|------|
| 誤用（拿 redirect 結果判斷擁有者／狀態）編譯不過 | 多一個型別；呼叫端與測試都要改 |
| 型別本身就是文件：一看就知道 cache 命中時只知道這兩件事 | `get`／`set` 型別不對稱，第一次讀會疑惑 |
| 擁有者判斷被迫走 DB（source of truth） | — |

**常見誤解**
- ❌ 誤解：用半空的 `Url` 判斷擁有者，結果是「擁有者通過、別人 403」（學習者首答）。
- ✅ 正解：那是 cache **沒命中**時的結果；命中時 `userId` 是 `null` → 所有人都 403。
- ❌ 誤解：讓 cache 也存 `userId` 就解決了。
- ✅ 正解：今天的資料完整了，但權限判斷改讀副本（可能是舊的），而且沒擋住誤用、只是讓誤用剛好不出錯。

**一句話記憶法**
> 名字靠人讀，型別靠編譯器擋；只知道一半，就只給一半。

---

## 2. 型別放在哪一層：所有使用者裡最內層的那一層

---

**核心概念**
一個型別要放在「所有用到它的檔案都能 import」的位置，也就是那些檔案裡最內層的那一層。

**運作原理**

```
inner ◄──────────────────────────────────────────► outer
domain        application        interfaces / infrastructure

import 只能往內：interfaces/infrastructure → application → domain；domain 不 import 任何外層
```

三步法：
1. 列出用到這個型別的檔案
2. 看它們在哪幾層，挑最內層
3. 型別就放那一層

| 型別 | 使用者 | 最內層 | 放在 |
|---|---|---|---|
| `RedirectTarget` | `UrlCache`（domain）、`UrlService`（application）、`RedisCacheService`（infra）、`RedirectController`（interfaces） | domain | `domain/model` |
| `UrlStatsResponse` | `AnalyticsService`（application）、`AnalyticsController`（interfaces） | application | `application/dto` |

- 兩個都是「只裝資料」的型別，位置卻不同——差在 domain 裡有沒有人用到它。
- 前提：cache port 照 `UrlRepository` 的慣例放 `domain/port`。如果 port 放 application，`RedirectTarget` 放 application 或 domain 都合法。

**實際應用**

| 檔案（所在層） | import | 方向 | 合法？ |
|---|---|---|---|
| `domain/port/UrlCache` | `application.dto.RedirectTarget` | domain → application | ❌ 往外 |
| `domain/port/UrlCache` | `domain.model.RedirectTarget` | domain → domain | ✅ |
| `infrastructure/cache/RedisCacheService` | `domain.model.RedirectTarget` | infrastructure → domain | ✅ |

**設計權衡**

| 優點 | 缺點 |
|------|------|
| 規則機械化，不靠「它看起來像 DTO」的直覺 | `domain/model` 開始出現為了技術需求（cache）而存在的型別 |
| port 和它的參數／回傳型別住在同一層 | — |

**常見誤解**
- ❌ 誤解：只裝資料、要交給 controller 的型別就放 `application/dto`（學習者首答 B）。
- ✅ 正解：看誰 import 它。domain 的 port 要 import → 只能放 domain。
- ⚠️ 放錯（`application/dto`）時**照樣編譯、測試照樣綠**——當時的 ArchUnit 只檢查「domain 不依賴 Spring」。所以 Step 2 補了規則（§3）。

**一句話記憶法**
> 型別住在最內層的使用者家裡。

---

## 3. cache port 與 ArchUnit：先看規則紅，再讓它綠

---

**核心概念**
把「application 不依賴 infrastructure」寫成會失敗的測試，再用 port 讓它通過；port 讓 `UrlService` 只知道「有個 cache」，不知道它是 Redis。

**運作原理**
- 順序是**先加規則 → 看它紅 → 再改程式**。現有程式剛好違反規則，是唯一能自然看到它紅的時機（P4-03：沒看過它紅的測試，不知道它在守什麼）。
- 實測的紅燈：`was violated (4 times)`，全部是 `UrlService` → `RedisCacheService`：constructor 參數、欄位、`get` 呼叫、`set` 呼叫——正好是後面要改的 4 處。
- `domain_does_not_depend_on_outer_layers` 一開始就綠。要讓它紅一次，**光加一行沒用到的 import 不夠**：ArchUnit 讀編譯後的 class 檔，沒用到的 import 編譯後就消失，要真的用到那個型別。
- Spring 怎麼注入 port：`UrlService` 的 constructor 要 `UrlCache` → Spring 找到唯一實作它的 bean（`RedisCacheService`）。與 `UrlRepository` → `JpaUrlRepositoryAdapter` 同一個機制。

**實際應用**
```java
// 📍 Where: test/.../architecture/ArchitectureTest.java
// 🎯 Why: 讓 Step 1 那種「放錯層也編譯得過」的錯誤在 CI 就紅
// ⚠️ What to notice: 第二條用 resideInAnyPackage 一次列三個外層

@ArchTest
static final ArchRule application_does_not_depend_on_infrastructure = noClasses()
        .that().resideInAPackage("..application..")
        .should().dependOnClassesThat().resideInAPackage("..infrastructure..")
        .because("services use adapters only through ports, so an adapter can be replaced "
                + "or made to degrade (B-08) without touching a service");

@ArchTest
static final ArchRule domain_does_not_depend_on_outer_layers = noClasses()
        .that().resideInAPackage("..domain..")
        .should().dependOnClassesThat()
        .resideInAnyPackage("..application..", "..infrastructure..", "..interfaces..")
        .because("ports and models in the domain are imported by every other layer");
```

```java
// 📍 Where: domain/port/UrlCache.java（Step 4 加了 evict）
public interface UrlCache {
    Optional<RedirectTarget> get(String code);
    void set(String code, Url url);
    void evict(Url url);
}
```

**預測題：第二個實作會怎樣？** 日後 B-08 若新增 `NoOpUrlCache`＋`@Component`：

| 時間點 | 發生什麼 |
|---|---|
| 編譯 | javac 只看型別，兩個 class 都實作 `UrlCache` → 通過 |
| 啟動：掃描 bean | 找到兩個 `UrlCache` |
| 啟動：建立 `UrlService` | 參數要「一個」、候選兩個 → `NoUniqueBeanDefinitionException` → `APPLICATION FAILED TO START` |

需要兩個實作時，用 `@Primary` 或其他方式指定。

**設計權衡**

| 優點 | 缺點 |
|------|------|
| `UrlService` 不知道 Redis；B-08 的降級、P4-04 的 evict 都落在 adapter | 多一層介面；port 放 `domain/port` 代表 domain 開始放技術性 port |
| ArchUnit 守住方向，不靠 code review 記得 | 沒選 `layeredArchitecture()`：它今天會紅在 `AuthController`（interfaces）→ `JwtTokenProvider`（infrastructure），超出範圍，記成候選問題 |
| `evict` 等到 Step 4 才加，和它的測試一起 | — |

**常見誤解**
- ❌ 誤解：兩個 bean 實作同一個介面，Spring 會隨便挑一個（學習者首答 A）。
- ✅ 正解：Spring 從不隨機；拒絕啟動。和 P4-03「同一例外型別兩個 `@ExceptionHandler`」同一類：**編譯會過，啟動才失敗**。
- ❌ 誤解：在 domain 檔加一行 `import ...application.X;` 就能讓規則紅。
- ✅ 正解：沒用到的 import 不在 class 檔裡，ArchUnit 看不到。

**一句話記憶法**
> 規則先紅，程式後綠；port 在內，Redis 在外。

---

## 4. 軟刪除 vs 硬刪除

---

**核心概念**
停用連結＝把 `is_active` 設成 `false`，那一列留著；留著才保得住點擊紀錄，也才不會把 code 讓給陌生人。

**運作原理**
- `V1__create_tables.sql:34`：`url_id BIGINT NOT NULL REFERENCES urls (id) ON DELETE CASCADE` → 硬刪除一條被點 1000 次的連結，1000 筆點擊一起消失，`/stats` 只剩 404。
- 硬刪除 → `custom_alias` 的 UNIQUE 裡沒有 `promo` 了 → 別人可以建立 alias `promo` → 印在 5000 張傳單上的連結從此轉去陌生人的網站。和 P3.5-01「alias 被靜默轉給陌生人」是同一種傷害。
- 軟刪除 → 列還在 → UNIQUE 照樣擋 → 別人拿到 409。**code 永久退役。**
- 所以本專案**不釋放停用的 code**，也就不會出現 P3.5-01 說的「第三條寫入路徑」，不需要升級成 code 登記表。

**實際應用**

| | 硬刪除 | 軟刪除 |
|---|---|---|
| 點擊紀錄 | 跟著 CASCADE 被刪 | 保留 |
| code／alias | 釋放，可能被陌生人拿走 | 永久保留 |
| **代價** | — | **每一條讀取路徑都要記得過濾 `is_active`**；資料列永遠不消失 |

代價的第一項有活生生的例子：`is_active` 從 V1 就存在、預設 `true`，redirect 卻從沒檢查過它，`Url.isAvailable()` 也沒人呼叫。

**設計權衡**

| 優點 | 缺點 |
|------|------|
| 歷史資料、統計都保留 | 每個查詢都可能忘了過濾（本次就在 redirect 補上） |
| code 不會被重新分配 | 資料只增不減；真正的刪除（例：個資刪除請求）要另外設計（B-03 清理 job） |
| 可以復原（這次沒做） | — |

**常見誤解**
- ❌ 誤解：外鍵存在時，`DELETE` 父列會失敗或子列留著。
- ✅ 正解：看外鍵設定。`NO ACTION`（預設）→ 失敗；`SET NULL` → 子列留著、外鍵變 null（但 `url_id` 是 `NOT NULL`）；`CASCADE` → 一起刪（本專案）。

**一句話記憶法**
> 軟刪除留住歷史、也留住名字；代價是每條路都要記得問「還活著嗎」。

---

## 5. 停用的連結回什麼：410＋新 type

---

**核心概念**
停用的連結回 410 Gone，`type` 是新的 `/problems/url-deactivated`：狀態碼說「以前有、現在刻意沒了」，type 說「為什麼沒了」。

**運作原理**
- 不選 404 `url-not-found`：想「不透露 code 存在過」，但藏不住——任何人去建 alias `promo` 都會拿到 409，一樣知道它被用過。藏不住，又少給資訊。
- 不選沿用 410 `url-expired`：client 依 `type` 決定行為（P4-03）。看到 `url-expired` 可能提示「延長期限」，對停用的連結是錯的動作。type 說謊。
- 新增 type 是 **additive** 變更：舊 client 看不懂新 type 時，照樣看得懂 410。
- 檢查順序：**停用 → 過期 → `set`**。
  - 停用優先：同時停用又過期時，延長期限也救不回來；停用是擁有者刻意的動作，原因更準。
  - `set` 最後：停用的連結一旦進 cache，之後走命中路徑，而命中路徑不檢查停用 → 照樣 302。

**實際應用**
```java
// 📍 Where: application/service/UrlService.java
// 🎯 Why: DB 路徑是唯一知道 isActive 的地方，cache 裡只能放還活著的連結
// ⚠️ What to notice: 學習者自己把 ifPresent＋map 合成一個 map，順序不變

private Optional<RedirectTarget> findAndCache(String code) {
    return findByCodeIncludingExpired(code).map(url -> {
        if (!url.isActive()) {
            throw new UrlDeactivatedException("This url has been deactivated.");
        }
        if (url.isExpired()) {
            throw new UrlExpiredException("This url has expired.");
        }
        urlCache.set(code, url);
        return new RedirectTarget(url.getId(), url.getOriginalUrl());
    });
}
```

```java
// 📍 Where: interfaces/rest/GlobalExceptionHandler.java
@ExceptionHandler(UrlDeactivatedException.class)
public ProblemDetail handleUrlDeactivated(UrlDeactivatedException ex) {
    return problem(HttpStatus.GONE, "url-deactivated", "URL Deactivated", ex.getMessage());
}
```

**設計權衡**

| 優點 | 缺點 |
|------|------|
| 語意準確，停用與過期分得開 | 錯誤契約多一個 type，client 要多認一種 |
| additive，不破壞舊 client | 對訪客透露「被擁有者停用」（但 409 本來就透露存在） |
| 停用不記點擊（同過期） | 擁有者看不到「停用後還有多少人點」（P3-03 的同一個候選需求） |

**常見誤解**
- ❌ 誤解：回 404 可以藏住「這個 code 存在過」。
- ✅ 正解：建立同名 alias 的 409 已經洩漏；要藏得改 alias 建立的回應，代價更大。

**一句話記憶法**
> 410 說「沒了」，type 說「為什麼沒了」；檢查完才准進 cache。

---

## 6. 停用端點：`DELETE`、冪等與重複停用

---

**核心概念**
停用用 `DELETE /api/urls/{code}` → 204；冪等講的是伺服器狀態，不是回應碼，所以「重複停用回什麼」要用別的理由決定。

**運作原理**

| 選項 | 請求 | 業界例子 |
|---|---|---|
| **A（選）** | `DELETE /api/urls/{code}` → 204 | Google AIP-164：支援軟刪除的資源照樣用標準 Delete，標記為已刪除；復原另提供 `:undelete` |
| B | `PATCH /api/urls/{code}`，`{"active": false}` | GitHub 封存 repo：`PATCH /repos/{owner}/{repo}`，`{"archived": true}` |
| C | `POST /api/urls/{code}/deactivate` | 動作型 URL；Zalando 建議 URL 不放動詞 |

- 選 A：client 一看就懂、天生冪等；這次不做復原，就不提前承諾（B 等於現在就答應「可以重新啟用」）。
- **冪等的定義**：RFC 9110 §9.2.2 *"the intended effect on the server of multiple identical requests … is the same as the effect for a single such request"*；Zalando 規則 149：*"this does not require that the operation is returning the same response or status code."*
- 重複 `DELETE` 時，業界兩派（2026-11-05 讀原文）：

| 來源 | 對已刪除的資源再 `DELETE` |
|---|---|
| Microsoft Azure API 指南 | **204**，*"even if the URL identifies a resource that does not exist; do not return 404"* |
| Google AIP-135／164 | 預設 **404**；client 帶 `allow_missing=true` 時成功 |
| Zalando 規則 148 | 失敗通常 **404**；*traceably deleted*（確定刪過）→ **410** |

- 本專案選 **204**（Azure 派）：`frontend/` 還是空的，第一個 client「重試不用特別處理」比「回應說實話」實用。410＋`url-deactivated`（Zalando 派）也完全合理。
- 不論哪派：**沒存在過的 code → 404**（找不到 URL 就無法確認擁有者）；**非擁有者 → 403**，而且擁有者檢查要在停用狀態檢查**之前**，否則別人能探測「停用了沒」。

**實際應用**
```java
// 📍 Where: application/service/UrlService.java
// 🎯 Why: 擁有者才能停用；已停用就不再寫 DB，但照樣清 cache（§7 的修復手段）
// ⚠️ What to notice: 查 URL 用 findByCodeIncludingExpired——過期的也要能停用；
//    用 resolveForRedirect 的話，RedirectTarget 沒有 isOwnedBy → 編譯不過（§1 的成果）

// 不可加 @Transactional：evict 必須在 commit 之後。commit 之前 evict 的話，同時進來的 redirect
// 會讀到還沒 commit 的舊值（is_active = true）再寫回 cache。save 自己帶交易，return 時已經 commit
public void deactivate(String code, String requesterEmail) {
    Url url = findByCodeIncludingExpired(code)
            .orElseThrow(() -> new UrlNotFoundException("Short code not found: " + code));
    Long requesterId = userRepository.findByEmail(requesterEmail).map(User::getId).orElse(null);

    if (!url.isOwnedBy(requesterId)) {          // 找不到請求者 → null → false → 403
        throw new UrlAccessDeniedException("You do not have permission to deactivate this URL.");
    }
    if (url.isActive()) {
        url.deactivate();
        urlRepository.save(url);
    }
    // 已經停用也照樣清：redirect 的 set 晚於上一次 evict 時，再停用一次就能修好
    urlCache.evict(url);
}
```

```java
// 📍 Where: interfaces/rest/UrlController.java（另有 403／404 的 @ApiResponse）
@ResponseStatus(HttpStatus.NO_CONTENT)
@DeleteMapping("/{code}")
public void deactivate(@PathVariable String code, Principal principal) {
    urlService.deactivate(code, principal.getName());
}
```

- 安全設定不用改：`anyRequest().authenticated()` 已涵蓋，沒 token → 401。
- `RateLimitFilter` 精確比對 `POST /api/urls`，`/api/urls` 底下的新端點不會被誤攔。

**設計權衡**

| 優點 | 缺點 |
|------|------|
| 標準 method，client 免學 | 日後要復原得另加端點 |
| 重複停用 204：重試安全 | client 分不出「這次停用的」還是「早就停用了」 |
| `Url.deactivate()` 讓規則留在 domain | `save` 把整列寫回；目前沒有其他會改 `urls` 的寫入路徑，不會蓋掉別人 |

**常見誤解**
- ❌ 誤解：要冪等，重複 `DELETE` 就必須回同一個狀態碼（學習者的提問）。
- ✅ 正解：冪等＝伺服器狀態一樣。204、404、410 都冪等，選哪個看 client 的需求。

**一句話記憶法**
> 冪等看狀態，不看回應；重試友善選 204，誠實選 410。

---

## 7. 清 cache：清哪些 key、什麼時候清、剩下的競態

---

**核心概念**
停用時要清**這條 URL 所有可能的 key**，而且要在 **commit 之後**清；就算這樣，cache-aside 還剩一個競態，明文接受。

**運作原理**

**① 清哪些 key。** key ＝ `url:v2:{請求時打的 code}` → 同一條 URL 可能同時有 `url:v2:b` 和 `url:v2:promo`。只清請求裡的 code：

| 步驟 | 發生什麼 |
|---|---|
| `DELETE /api/urls/promo` | DB 停用，刪掉 `url:v2:promo` |
| `GET /b` | 命中 `url:v2:b` → 302（命中路徑不檢查停用），最多 12 小時 |

→ 清 short code ＋ alias 兩個 key，和請求用的是哪個無關。**誰來決定清哪些 key？** key 的組法（`URL_CACHE_PREFIX`＋code）只有 `RedisCacheService` 知道 → port 是 `evict(Url)`，不是讓 service 呼叫兩次 `evict(String)`。日後 key 改格式，只改 adapter。

**② 什麼時候清。** `@Transactional` 在方法 return 之後才 commit。若 `deactivate` 加了 `@Transactional`、`evict` 寫在最後一行：

```
deactivate (@Transactional)            redirect GET /b (cache miss)
──────────────────────────────         ──────────────────────────────
UPDATE is_active = false
  (not committed yet)
evict url:v2:b
                                       SELECT → is_active = true   (MVCC: last committed)
                                       set url:v2:b                 ← stale for ≤ 12 h
COMMIT
```

- PostgreSQL 的 MVCC：讀不會被寫卡住，讀到最後一個已 commit 的版本。只有其他「寫」會被 UPDATE 的鎖擋住。
- 解法：**`deactivate` 不加 `@Transactional`**。`save` 呼叫 Spring Data 的 `saveAndFlush`，它自帶交易、return 前已 commit → 下一行的 `evict` 自然在 commit 之後。
- 不需要整個方法包一個交易：「讀 → 檢查擁有者 → 寫」中間，唯一可能同時改這一列的是另一個 `deactivate`，寫的值一樣。
- 另一個做法：留 `@Transactional`，用 `TransactionSynchronization.afterCommit` 在 commit 後才 evict。效果一樣，多一個 API。

**③ 剩下的競態（cache-aside 的經典問題）：**

```
redirect: SELECT → true          (before the commit)
deactivate: UPDATE + COMMIT
deactivate: evict url:v2:b
redirect: set url:v2:b           ← read before the commit, written after the evict
```

另外兩種順序沒事：`set` 在 `evict` 之前 → 被 `evict` 刪掉；`SELECT` 在 `COMMIT` 之後 → 讀到 `false`、不寫 cache。

**實際應用**
```java
// 📍 Where: infrastructure/cache/RedisCacheService.java
@Override
public void evict(Url url) {
    // key 是請求時打的 code → 同一條 URL 可能存在 short code 和 alias 兩個 key 底下，兩個都要清
    ArrayList<String> keys = new ArrayList<>();
    keys.add(URL_CACHE_PREFIX + url.getShortCode());
    if (url.getCustomAlias() != null) {
        keys.add(URL_CACHE_PREFIX + url.getCustomAlias());
    }
    stringRedisTemplate.delete(keys);   // 一次 DEL；key 不存在不會報錯
}
```

**設計權衡（剩餘競態）**

| 做法 | 代價 | 結論 |
|---|---|---|
| **A 明文接受** | 需要「這個 code 剛好 cache miss」＋「那次 redirect 的讀→寫幾毫秒夾住停用」；發生了最多 12 小時自動消失，**擁有者再停用一次就修好**（所以重複停用也照樣 `evict`） | ✅ 選 |
| B 延遲再刪一次（1 秒後再 `evict`） | 非同步排程；`set` 慢超過 1 秒仍漏 | 升級觸發：停用被用於**緊急下架**（檢舉釣魚） |
| C 縮短 TTL（12h → 5 分鐘） | 全部連結命中率下降，只為罕見情況 | ✗ |

**常見誤解**
- ❌ 誤解：UPDATE 還沒 commit 時，別人的 SELECT 會被鎖卡住、等到新值。
- ✅ 正解：MVCC 下讀不被寫擋，讀到舊的已 commit 版本。
- ❌ 誤解：先寫 DB、再刪 cache，cache 就一定一致。
- ✅ 正解：cache-aside 只靠「寫後刪」消除不了「讀舊值的人晚寫入」；只能縮小或接受。

**一句話記憶法**
> 清所有名字，等 commit 再清；剩下的那個縫，留一把「再按一次」的鑰匙。

---

## 8. 測試怎麼分工

---

**核心概念**
整合測試證明整條流程接得起來；單元測試證明每個分支的規則；每個測試都先用 mutation 看它紅過。

**運作原理**

| 測試 | 檔案 | 守的是什麼 | mutation → 結果 |
|---|---|---|---|
| T1 | `UrlServiceTest` | 停用 → 丟例外，**`set` 沒被呼叫** | `set` 搬到檢查前 → `Never wanted here … But invoked here` |
| T2 | `UrlServiceTest` | 同時停用又過期 → Deactivated | 兩個 `if` 對調 → `but was: …UrlExpiredException` |
| T3 | `RedirectControllerTest` | 410、`$.type`、`$.title` | handler 的 type 改成 `url-expired` → 紅在 `$.type` |
| I1 | `UrlDeactivationIntegrationTest` | 兩個 key 都在 cache → 用 alias 停用 → 兩個 code 都馬上 410 | 拿掉 short code 那行 → `Status expected:<410> but was:<302>` |
| U1 | `UrlServiceTest` | 擁有者停用：`save` 的是停用狀態＋`evict` | — |
| U2 | `UrlServiceTest` | 已停用：`never().save`，**仍 `evict`** | `evict` 搬進 `if` → 紅 |
| U3 | `UrlServiceTest` | 非擁有者：403 例外，不 save、不碰 cache | 拿掉擁有者檢查 → 紅 |
| C1 | `UrlControllerTest` | 204、service 收到 code＋email | 拿掉 `@ResponseStatus` → 200 → 紅 |

- **T1 的承重斷言是 `never()` 那行**：mutation 時例外照丟，`assertThatThrownBy` 是綠的，只有 `never()` 紅。只斷言例外型別抓不到「停用的連結被寫進 cache」。
- **為什麼 U1～U3 不放整合測試**：「`save` 沒被呼叫」「cache 完全沒被碰」只有 mock 能直接驗；「已停用」「非擁有者」用 mock 一行就造得出來，整合測試每個案例都要多註冊一個使用者、慢得多。
- **U1 captor 的限制**：captor 記的是物件參照，`getValue()` 看到的是 `verify` 那一刻的狀態。程式若寫成「先 `save` 再 `deactivate()`」，同一個物件事後還是變 `false`，U1 照綠 → 這個順序由 I1 守（真的 DB 會存到 `true`）。
- **I1 的資料建立**：直接呼叫 `userService.register`、`urlService.generateShortUrl`、`jwtTokenProvider.generateToken`，不走 `/api/auth/register`、`/login`、`POST /api/urls`——三個都有限流，額度全部測試共用。專屬 email、專屬 alias（整合測試共用同一個 DB）。
- **I1 的前提斷言**：`redisTemplate.hasKey(...)` 兩行。沒有它們，測試可能根本沒走到 cache 命中的路徑，等於沒測到 evict。
- **測試名也要驗收**：課中兩次「名字和斷言不符」（T2 叫 `shouldThrowExpired`、C1 叫 `shouldReturn403`）。日後看到紅燈的人會照名字去「修」，結果改反。

**實際應用**
```java
// 📍 Where: test/.../integration/UrlDeactivationIntegrationTest.java（節錄）
// 🎯 Why: 唯一證明「cache 已有值時停用 → 馬上 410」的測試
// ⚠️ What to notice: 用 alias 停用，斷言 short code 那個 code 也 410

assertThat(redisTemplate.hasKey("url:v2:" + shortCode)).isTrue();      // 前提
assertThat(redisTemplate.hasKey("url:v2:deact-promo")).isTrue();

mockMvc.perform(delete("/api/urls/deact-promo").header("Authorization", "Bearer " + token))
        .andExpect(status().isNoContent());

mockMvc.perform(get("/" + shortCode))
        .andExpect(status().isGone())
        .andExpect(jsonPath("$.type").value("/problems/url-deactivated"));
```

**設計權衡**

| 優點 | 缺點 |
|------|------|
| 每條規則都有一個「改壞就紅」的測試 | 測不到 §7 的時序競態（要可控的交錯，成本高）——由承重註解守 |
| 單元快、整合真 | 整合測試共用 DB／Redis／限流額度，要專屬資料 |

**常見誤解**
- ❌ 誤解：U1～U3 也該放進整合測試（學習者的提問）。
- ✅ 正解：「沒有呼叫」這種斷言屬於 mock；整合測試留給「接起來才看得到」的事。

**一句話記憶法**
> 整合證明接得起來，單元證明每條規則；沒紅過的測試不算數。

---

## 9. 決策總表

| # | 決策 | 選擇 | 未選與理由 |
|---|---|---|---|
| 1 | 半空 `Url` 怎麼防 | 改名＋`RedirectTarget`（C） | cache 存全部（權限讀副本、沒擋誤用）；只改名（靠人讀） |
| 2 | `RedisCacheService.get` 回傳 | `RedirectTarget`（B） | 回 `Url` 再轉（半空物件還在 adapter） |
| 3 | `RedirectTarget` 放哪 | `domain/model` | `application/dto`（domain 的 port 要 import 它） |
| 4 | ArchUnit 規則 | application ↛ infra ＋ domain ↛ 外層（B） | 只加第一條（Step 1 的錯照樣綠）；`layeredArchitecture()`（`AuthController` → `JwtTokenProvider` 超出範圍） |
| 5 | 停用的 code | 永不釋放 | 釋放（舊連結轉給陌生人；需要 code 登記表） |
| 6 | 停用的回應 | 410 ＋ `/problems/url-deactivated`（C） | 404（409 已洩漏存在）；沿用 `url-expired`（type 說謊） |
| 7 | 檢查順序 | 停用 → 過期 → `set` | 過期優先（延長也救不回） |
| 8 | 端點 | `DELETE /api/urls/{code}` → 204（A） | PATCH（提前承諾復原）；`POST …/deactivate`（URL 帶動詞） |
| 9 | 重複停用 | 204（Azure 派） | 410（Zalando 派，合理）；404（AIP 預設） |
| 10 | `evict` 的形狀 | `evict(Url)`，adapter 決定 key | `evict(String)` 由 service 呼叫兩次（key 組法外洩） |
| 11 | 清 cache 的時機 | commit 之後：`deactivate` 不加 `@Transactional` | commit 前 evict（MVCC 讀到舊值再寫回）；`afterCommit`（多一個 API） |
| 12 | 剩餘競態 | 明文接受＋重複停用照樣 evict | 延遲二次刪除（升級觸發：緊急下架）；縮短 TTL |

---

## 10. 主題關聯圖

```
P2-06 cache-aside ─────────────┐
P3-01 §F8 CachedUrl (no domain │
      type in Redis) ──────────┤
P3-02 "cache hit Url is half   │
      empty" (stats via DB) ───┼──► §1 RedirectTarget ──► §2 innermost layer ──► §3 UrlCache port
                               │                                                   + ArchUnit
P2.5-07 ArchUnit ──────────────┘                                                      │
                                                                                      ▼
P3.5-01 namespace invariant ──► §4 soft delete (code never released) ──► §5 410 + url-deactivated
P4-03 error contract (type) ───────────────────────────────────────────────┘          │
                                                                                      ▼
P3.5-05 ON DELETE CASCADE ──► §4                          §6 DELETE → 204 (idempotent = state)
P3.5-01 READ COMMITTED ─────► §7 evict after commit + accepted race ◄─────────────────┘
                                         │
                                         ▼
                         B-08 Redis soft dependency (degrade inside the adapter)
                         P4-05 README (API reference: DELETE + 410 types)
```

---

## 11. 建議的下一步

1. **實作（下一個 P-task）：** **P4-05** README——架構總覽（六角架構＋port 圖、ArchUnit 守的方向）、啟動指南、API 參考（含 `DELETE /api/urls/{code}` 與 `url-deactivated`）。
   review 2026-10-16 的兩條「其他觀察」也在這時處理：open redirect 立場寫一句（「超出範圍」也算），`analysis.md` §7 的 CORS 描述與實際不符。
2. **閱讀：** Google AIP-164（Soft delete）、AIP-135（Delete）；Zalando RESTful API Guidelines 規則 148、149；RFC 9110 §9.2.2。
   延伸：「Cache-Aside pattern」與 delayed double delete 的討論。
3. **思考：**
   - B-08 要讓 Redis 掛掉時退回 DB。降級邏輯放在 `RedisCacheService` 裡，還是用另一個實作 `UrlCache` 的 decorator 包住它？如果是後者，§3 的 `NoUniqueBeanDefinitionException` 要怎麼處理？
   - `AuthController`（interfaces）直接 import `JwtTokenProvider`（infrastructure）：算違規嗎？如果要修，token 的產生該變成哪一層的 port？
   - 如果哪天要做「復原停用」：`POST /api/urls/{code}:undelete`（AIP 風格）還是 `PATCH`？復原時 cache 需要做什麼嗎？

---

## 附錄：查證紀錄

- **版本：** Spring Boot 3.5.11、spring-data-jpa 3.5.9、ArchUnit（`archunit-junit5`）1.5.1、Mockito 5.17.0、Testcontainers 映像 `postgres:16`、`redis:7`。
- **導師查證：**
  - `saveAndFlush` 自帶交易：adapter 的 `save` 沒有 `@Transactional`，呼叫 Spring Data `SimpleJpaRepository.saveAndFlush`——`javap -v`（spring-data-jpa 3.5.9 jar）確認方法上有 `@Transactional`（覆蓋 class 層的 `readOnly = true`）→ 外層無交易時自己開、自己 commit。
  - 業界做法（2026-11-05 讀原文）：Google AIP-164 Errors 段（已軟刪除再 Delete → `allow_missing=false` 時 404）、AIP-135（不存在 → 404，除非 `allow_missing`）、
    Azure Guidelines vNext「HTTP Return Codes」（DELETE 不存在也 204、*do not return 404*）、
    Zalando `chapters/http-requests.adoc`（GitHub 原始檔）規則 148 DELETE 段與規則 149 冪等定義。
  - 每個 Step 結束時導師另跑 `./gradlew check`（Step 3d、4d 的 `build/` 結果檔停在 mutation 那次紅燈，改回後重跑才是綠）。
- **學習者實測：** Step 2a ArchUnit 紅燈（4 處違規）；T1、T2、T3、I1、U2、U3、C1 的 mutation 全部看過紅再改回；每個 Step 的 `./gradlew check`。
- **課中更正：** IntelliJ Rename 連 10 個 .md 與兩行講 repository `findByShortCode` 的測試註解一起改掉 → `git restore` 還原、手動改回（檢查點加 `git status --short`）；
  `spotlessCheck` 兩次擋下過長的行（`because(...)` 字串、`Url.builder()` 單行）。

---

*此筆記由 Backend Tutor（Socratic Teaching Session）生成。*
