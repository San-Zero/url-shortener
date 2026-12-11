# 📚 學習筆記：列出我的短網址並分頁

> **學習日期：** 2026-12-11 – 2026-12-12
> **涵蓋主題：** B-04 — offset 與 keyset 分頁、排序鍵與 tiebreaker、白名單排序、每頁大小的預設與上限、port 不用框架型別、`Page` 與 `count(*)`、回應契約、N+1 查詢、參數驗證與錯誤契約、enum 參數轉換、複合 index 與 `EXPLAIN`、sequence、整合測試的接縫、OpenAPI 與 README
> **學習者程度：** Intermediate

---

## 目錄
1. [Step 1：一頁是什麼（分頁方式、排序、大小）](#step-1一頁是什麼分頁方式排序大小)
2. [Step 2：分頁用的型別放哪一層](#step-2分頁用的型別放哪一層)
3. [Step 3：回應長什麼樣（公開契約）](#step-3回應長什麼樣公開契約)
4. [Step 4：參數不合法時回什麼](#step-4參數不合法時回什麼)
5. [Step 5：幫列表查詢加 index](#step-5幫列表查詢加-index)
6. [Step 6：收尾（整合測試、文件、實際打一次）](#step-6收尾整合測試文件實際打一次)
7. [主題關聯圖](#主題關聯圖)
8. [建議的下一步](#建議的下一步)
9. [附錄：查證紀錄](#附錄查證紀錄)

---

## 名詞表

| 名詞 | 全名／中文 | 白話定義 | 出現在 |
|---|---|---|---|
| 分頁 | pagination | 資料太多時一次只回一小段（一頁），client 要更多再來拿下一段 | Step 1 |
| offset 分頁 | — | client 送頁碼與每頁筆數，DB「跳過前 N 筆，取接下來的 M 筆」（`LIMIT M OFFSET N`） | Step 1 |
| keyset 分頁 | 也叫游標分頁（cursor pagination） | client 送上一頁最後一筆的 id，DB「取 id 比 X 小的 M 筆」（`WHERE id < X ORDER BY id DESC LIMIT M`） | Step 1 |
| buffer | — | PostgreSQL 讀資料的單位，一塊 8 KB；`EXPLAIN (ANALYZE, BUFFERS)` 會列出讀了幾塊 | Step 1 |
| 升級觸發 | — | 事先寫下「什麼情況發生就該換做法」，現在先用簡單的方案 | Step 1 |
| 白名單 | allow-list | 只接受事先列好的值，其他一律拒絕 | Step 1 |
| tiebreaker | — | 排序值相同時，用來決定先後的第二個欄位；必須唯一、放在 `ORDER BY` 最後 | Step 1 |
| `NULL` | — | SQL 裡的「沒有值」；PostgreSQL 排序時當成最大值（`ASC` 排最後、`DESC` 排最前） | Step 1 |
| `Pageable` | — | Spring Data 的介面，把「第幾頁、幾筆、怎麼排序」包成一個物件 | Step 2 |
| port／adapter | — | port 是 `domain` 定義的介面；adapter 是 `infrastructure` 裡實作它的類別 | Step 2 |
| `PageRequest`／`Sort`／`Page` | — | `Pageable` 的實作／排序描述／查詢結果（這一頁的資料＋總筆數） | Step 2 |
| 衍生查詢 | derived query | Spring Data 從方法名產生 SQL（例：`findByUserId`） | Step 2 |
| 泛型 | generic | 型別當參數，用的時候才填（`PageResult<Url>`） | Step 2 |
| 公開契約 | public contract | client 依賴的格式；key 改名就是 breaking change | Step 3 |
| N+1 查詢 | N+1 query problem | 列表查 1 次，再對每一筆各查 1 次；20 筆＝21 次查詢 | Step 3 |
| query 參數 | query parameter | 網址 `?` 後面的 `page=0&size=20` | Step 3 |
| `@RequestParam` | — | Spring MVC 把 query 參數轉成方法參數型別的 annotation；`defaultValue` 讓它變選填 | Step 3 |
| breaking change | 破壞性變更 | 讓既有 client 壞掉的契約改動；加一個有預設值的參數、加一個白名單值都不是 | Step 1 |
| `@Min`／`@Max` | Jakarta Bean Validation | 值小於／大於指定數字就算違規 | Step 4 |
| method validation | 方法參數驗證 | Spring 7 自動檢查直接標在 controller 參數上的約束（不是 request body，不用 `@Valid`） | Step 4 |
| hook | 掛勾方法 | 父類別預留、讓子類別覆寫的方法；`ResponseEntityExceptionHandler` 每種 Spring 例外一個 | Step 4 |
| binding | 綁定 | Spring 把 URL 裡的字串轉成方法參數型別的過程；在驗證之前 | Step 4 |
| `flatMap` | — | Stream 方法：每個元素換成零到多個元素，再接成一條（兩層攤成一層） | Step 4 |
| Converter | 轉換器 | 「字串 → 某型別」的轉換規則；用 `WebMvcConfigurer.addFormatters` 註冊，對整個 app 生效 | Step 4 |
| `WebMvcConfigurer` | — | Spring MVC 的設定介面，實作它就能加入自己的規則 | Step 4 |
| `Locale.ROOT` | — | 不屬於任何語言的中性規則；轉大小寫不受 JVM 語系影響（土耳其語的 `i` → `İ`） | Step 4 |
| `@ValueSource` | — | `@ParameterizedTest` 的資料來源，每個值跑一次 | Step 4 |
| index | 索引 | DB 另外維護的排好序的目錄，不用逐列翻整張表（見 `P3.5-05-composite-index-and-explain.md`） | Step 5 |
| 複合 index | composite index | 多個欄位一起排序：先依第一欄、相同時再依第二欄 | Step 5 |
| 最左前綴 | leftmost prefix | 複合 index 也能給只用到前面幾欄的查詢用：`(user_id, id)` 能查 `WHERE user_id = ?` | Step 5 |
| `EXPLAIN (ANALYZE, BUFFERS)` | — | 印出查詢計畫；`ANALYZE` 真的執行並量時間，`BUFFERS` 列出讀了幾塊（一塊 8 KB） | Step 5 |
| Seq Scan／Index Scan／Index Only Scan | — | 讀整張表邊讀邊篩／先查 index 再讀那些列／只讀 index 不碰表 | Step 5 |
| planner | 查詢規劃器 | PostgreSQL 裡估算成本、挑執行方式的元件 | Step 5 |
| `loops` | — | 這個節點執行了幾次（平行查詢的 leader＋worker、Nested Loop 的內層）；`rows`、`Rows Removed by Filter` 是每次的平均，要乘 `loops`；`Buffers` 是總數 | Step 5 |
| 平行查詢 | parallel query | planner 判斷要讀很多列時，找 worker 程序分工各讀一部分，再由 `Gather` 合併 | Step 5 |
| `Index Cond` vs `Filter` | — | 用條件在 index 裡定位（只讀符合的）vs 讀出來之後才檢查（不符合的也讀了） | Step 5 |
| sequence | 序列 | PostgreSQL 的計數器；只有 `nextval` 會讓它前進，自己指定 id 寫進去它不知道 | Step 5 |
| 整合測試 | integration test | 從真的 token 一路打到真的 DB，中間沒有 mock；看得到零件之間的接縫 | Step 6 |
| OpenAPI／springdoc | — | 描述 API 的 JSON 文件（`/v3/api-docs`）／從 controller 自動產生它的函式庫 | Step 6 |
| `@ResponseStatus` | — | 宣告方法成功時的狀態碼；這裡只為了讓 springdoc 保留 200 | Step 6 |
| smoke test | 冒煙測試 | 把整套服務啟動後打主要流程，抓 `check` 看不到的接線問題（`scripts/smoke.sh`） | Step 6 |

---

## Step 1：一頁是什麼（分頁方式、排序、大小）

**核心概念**
一次只回傳一頁，「頁」由三件事決定：怎麼定位（offset）、照什麼排（固定由我們決定的白名單）、一頁多大（預設 20、上限 100）。

**運作原理**
- index 是排好序的樹，只記「順序」不記「名次」：找「id 比 X 小的」可以直接定位，找「第 250,001 筆」只能從頭數。所以 `OFFSET 250000 LIMIT 20` 要讀 250,020 列（教案實測 20.8 ms），keyset 只讀 4 個 buffer（0.03 ms）。
- offset 記的是「跳過幾筆」：翻頁期間前面新增一筆，所有名次往後推一格，上一頁最後一筆會在下一頁再出現一次；刪除一筆則會有一筆兩頁都看不到。keyset 錨定在「某個 id 之後」，不受影響。
- 排序鍵不唯一時，相同值之間的先後 DB 不保證，每次查詢可能不同 → 翻頁時重複或漏掉。`id` 來自 sequence，唯一且大致等於建立順序。

| 問題 | offset | keyset |
|---|---|---|
| 可以直接跳到第 50 頁嗎？ | 是（但慢） | 否（要先讀過第 49 頁才知道游標） |
| 頁數越後面，查詢越慢嗎？ | 是 | 否 |
| 翻頁時有人新增或刪除資料 | 會重複或漏掉 | 不受影響 |

**實際應用（本任務的定案）**

```
GET /api/urls?page=0&size=20&sort=created&direction=desc

page       offset 分頁的頁碼（D1）
size       預設 20，上限 100（D4；超過時拒絕或夾住，Step 4 決定）
sort       白名單，目前只有 created → ORDER BY id
direction  asc | desc，預設 desc（新的在前）
```

新的一筆插在最前面時，offset 的名次變化：

| 名次 | t1（看第 0 頁時） | t3（按下一頁時） |
|---|---|---|
| 1 | 100 | **101**（新建） |
| 20 | 81 | 82 |
| 21 | 80 | **81** ← `OFFSET 20` 從這裡開始，81 重複出現 |

不唯一的欄位要補 tiebreaker，而且放在最後：

```sql
-- ✅ original_url 相同時再用 id 分勝負
ORDER BY original_url ASC, id DESC
-- ❌ id 放前面：id 每筆都不同，original_url 永遠用不上，等於只依 id 排
ORDER BY id DESC, original_url ASC
```

**設計權衡**

| 決定 | 得到 | 接受的代價 |
|---|---|---|
| D1 offset（不選 keyset） | 頁碼、可跳頁、實作簡單；個人列表規模小（幾十到幾百條） | 深頁變慢；翻頁時可能重複或漏一筆。升級觸發：單一使用者的連結多到深頁變慢，或前端改無限捲動 |
| 排序用白名單（不開放任意欄位、也不固定死） | 前端第一版就能切換最新／最舊；不合法的值是 400 | 多一組參數驗證與測試 |
| 白名單先只放 `created` | 一個 `(user_id, id)` index 兩個方向都能用；之後加值不是 breaking change | 前端第一版不能依網址或別名排序 |
| D4 預設 20、上限 100 | 和業界一致（GitHub 30／100、Stripe 10／100） | 要一次看更多的 client 得翻頁 |

**常見誤解**
- ❌ 有 index 時 `OFFSET` 可以直接跳到第 N 筆。
- ✅ index 只知道順序、不知道名次，`OFFSET N` 要讀過前 N 筆再丟掉。
- ❌ 「能不能跳頁」和「跳頁快不快」是同一件事。
- ✅ offset 能跳但越後面越慢；keyset 不能跳但每頁一樣快。
- ❌ 開放 `sort` 參數只是多一個功能。
- ✅ 接受任意欄位名時，打錯字是 500（Boot 4.1.3 實測：`PropertyReferenceException` 落到 catch-all，ERROR log 一整段 stack trace），而且能用沒有 index 的欄位排序。要開就開白名單。

**一句話記憶法**
> index 記得順序，記不得名次；排序鍵要唯一，不唯一就在最後補 id。

---

## Step 2：分頁用的型別放哪一層

**核心概念**
port 只能用 domain 自己的型別；Spring Data 的 `Pageable`／`Page` 只出現在 adapter 裡，adapter 負責翻譯。

**運作原理**
- 編譯器只看 classpath：Spring Data 在 classpath 上，把 `Pageable` 放進 port 照樣編譯得過；分層是我們的規則，只有 `ArchitectureTest`（`domain_has_no_spring`）會擋。
- `PageRequest.of(page, size, sort)` 的 `page` 從 0 起算，`OFFSET = page × size`；`Sort.by(...)` 寫的是 entity 的 Java 欄位名。
- 衍生查詢多一個 `Pageable` 參數、回傳 `Page<…>`，Spring Data 就自動加上 `LIMIT`／`OFFSET`／`ORDER BY`，並另外跑一條 `count(*)`。

**實際應用**

```
service ──PageQuery──► port (UrlRepository) ◄── adapter ──PageRequest──► Spring Data
        ◄─PageResult──                             ◄──────Page<UrlEntity>──
```

```java
// 📍 domain/model/（port 用到的型別放在 domain）
public record PageQuery(int page, int size, SortField sort, SortDirection direction) {}
public record PageResult<T>(List<T> items, long total) {}

// 📍 infrastructure/persistence/JpaUrlRepositoryAdapter.java
// 🎯 把 domain 的查詢條件翻成 Spring Data 的物件
// ⚠️ switch 沒有 default：SortField 加新值時編譯器會停在這裡——正是要補 id tiebreaker 的時候
private static String toProperty(SortField field) {
    return switch (field) {
        case CREATED -> "id";
    };
}
```

**設計權衡**

| 決定 | 得到 | 接受的代價 |
|---|---|---|
| port 收一個 `PageQuery` record（不收 4 個個別參數） | 簽名穩定，加條件只改 record；欄位有名字，兩個 `int` 不會傳反 | 多一個型別和兩個 enum |
| D2 回 `total`（不只回 `hasNext`） | 前端能顯示「共 N 筆」、頁碼、跳到最後一頁（和 D1 的理由一致） | 每個請求多一次 `count(*)`，成本和這個人的連結數成正比。升級觸發：`count(*)` 變慢 → 改成多抓一筆判斷 `hasNext`（Spring Data 的 `Slice`） |
| 刪掉沒人用的 `findAllByUserId` | 沒有「一次全拿」的方法可以被誤用 | 需要匯出全部時再加回來 |
| 用 `switch` 對應 enum（不用 `valueOf(name())`） | 改名時編譯期就壞 | 多幾行 |

**常見誤解**
- ❌ 違反分層會編譯不過。
- ✅ 編譯器不懂分層，只有 ArchUnit 這類測試會擋。
- ❌ `PageRequest.of(2, 20)` 是 `OFFSET 2`。
- ✅ 是 `OFFSET 40`：`page` 是頁碼，不是筆數。

**一句話記憶法**
> 框架的型別停在 adapter；port 說的是自己的語言。

---

## Step 3：回應長什麼樣（公開契約）

**核心概念**
回應是我們自己的 record，欄位一個一個挑；不直接回框架的 `Page`，也不回 entity。

**運作原理**
- controller 直接回 `Page<UrlEntity>`（Boot 4.1.3 實測）：頂層是 Spring 的 11 個內部 key（`pageable`、`sort`、`numberOfElements`…），每筆是 entity 的全部欄位（含 `id`、`userId`），而且每個回應記一行 WARN「Serializing PageImpl instances as-is is not supported」——Spring 自己不保證這個結構穩定，升級後前端可能悄悄壞掉。
- record 的元件名稱就是 JSON key：元件叫 `isActive`，key 就是 `"isActive"`（Jackson 3 實測）。所以先決定 key，再用 `jsonPath` 釘住，連 key 的數量（`length()`）一起釘。
- `@RequestParam(defaultValue = …)`：把 query 參數轉成方法參數的型別；有 `defaultValue` 就是選填，空字串（`size=`）也用預設值。

**實際應用**

```json
GET /api/urls?page=0&size=20
{"items":[{"shortCode":"b","originalUrl":"https://example.com","customAlias":null,
           "createdAt":"2026-12-11T00:00:00Z","expiresAt":null,"active":true}],
 "page":0,"size":20,"total":21,"totalPages":2}
```

```java
// 📍 application/service/UrlService.java
// 🎯 帳號不存在時和 deactivate 一樣是 401（同一個 getAuthenticatedUser）
// ⚠️ Math.ceilDiv 無條件進位：21 筆、每頁 20 → 2 頁；21 / 20 會得到 1
@Transactional(readOnly = true)
public UrlListResponse listUrls(String email, PageQuery query) {
    Long userId = userService.getAuthenticatedUser(email).getId();
    PageResult<Url> result = urlRepository.findByUserId(userId, query);
    return new UrlListResponse(
            result.items().stream().map(UrlSummary::from).toList(),
            query.page(), query.size(), result.total(),
            (int) Math.ceilDiv(result.total(), query.size()));
}
```

**設計權衡**

| 決定 | 得到 | 接受的代價 |
|---|---|---|
| 停用、過期的也列出（附 `active`、`expiresAt`） | 使用者看得到停用過哪些，還能查它們的統計；查詢只有 `WHERE user_id = ?` | 前端要自己標示狀態、拿 `expiresAt` 和現在比 |
| 不放 `id`、`userId` | client 只依賴 code 這一種識別；以後改 code 的產生方式（B-06）不受綁 | 無（`id` 不是機密：code 就是它的 Base62） |
| 外層扁平 `{items, page, size, total, totalPages}` | key 和 query 參數一一對應，最好讀 | 和 Spring 的 `PagedModel` 形狀不同（不需要相同） |
| 超過最後一頁 → 200＋空陣列 | 同一個請求不會因為資料量變了就從合法變不合法 | client 要看 `total`／`totalPages` 判斷有沒有更多 |
| 不附點擊數 | 列表不碰 `click_events` | 要看點擊數得進 stats。升級方向：一個 `GROUP BY` 聚合查詢，或 B-23 的彙總表 |

**常見誤解**
- ❌ 直接回 `Page` 很方便，JSON 反正是 Spring 產生的。
- ✅ 那是 Spring 的內部結構、不保證穩定，還會把 entity 的每個欄位公開出去。
- ❌ 超過最後一頁應該回 404 或 400。
- ✅ 列表存在、頁碼也合法，只是這一段沒資料 → 200＋空陣列。
- ❌ 不放 `id` 是為了保密。
- ✅ 是為了少一個 client 會依賴的東西。

**一句話記憶法**
> 公開契約用自己的 record 寫，一個 key 一個 key 挑、一個 key 一個 key 釘。

---

## Step 4：參數不合法時回什麼

**核心概念**
參數超出範圍、型別不對，一律回 400 `/problems/validation-error`＋`errors`，和 body 驗證同一個格式；不悄悄改值，`detail` 不放任何 client 送來的值。

**運作原理**
- 參數經過兩關，各丟一種例外、各落到 `ResponseEntityExceptionHandler` 的一個 hook。沒覆寫的 hook 回預設的 `about:blank`（Boot 4.1.3 實測）：

```
"abc" ──binding──► int ──@Min/@Max──► listUrls(...)
          │                  │
          ▼                  ▼
 MethodArgumentType-   HandlerMethodValidation-
 MismatchException     Exception
          │                  │
          ▼                  ▼
 handleTypeMismatch    handleHandlerMethodValidationException
 預設 detail:          預設 detail: "Validation failure"
 "Failed to convert    沒有 errors
  'page' with value:
  'abc'"（印出輸入值）
```

- body 驗證丟的是第三種例外 `MethodArgumentNotValidException`，專案早就覆寫了它的 hook，所以只有 body 錯誤有 `errors`。
- 父類別已經處理的例外，只能覆寫 hook；另加一個 `@ExceptionHandler` 會讓啟動失敗（ambiguous，P4-03）。
- Spring 綁 enum 用 `Enum.valueOf`，大小寫要一樣：`direction=desc` 原本是 400。註冊一個先轉大寫的 Converter 後，`desc`、`DESC`、`Desc` 都接受；`nope` 在轉換器裡失敗，也落到 `handleTypeMismatch`。
- `getParameterValidationResults()` 是兩層：每個參數一筆，每筆底下是這個參數的每個違規。Spring 依**參數宣告位置**排外層；同一個參數的多個違規來自 Hibernate Validator 的 `Set`，順序不保證。

**實際應用**

```java
// 📍 interfaces/rest/UrlController.java
// 🎯 白名單就是 enum；defaultValue 也經過轉換器，所以寫小寫
@GetMapping
public UrlListResponse listUrls(
        @RequestParam(defaultValue = "0") @Min(0) int page,
        @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size,
        @RequestParam(defaultValue = "created") SortField sort,
        @RequestParam(defaultValue = "desc") SortDirection direction,
        Principal principal) { ... }
```

```java
// 📍 interfaces/rest/GlobalExceptionHandler.java
// 🎯 兩層攤平成一層，再照錯誤契約排序（field、再 detail）
// ⚠️ 排序不能省：Spring 依宣告位置排，簽名一改 JSON 就變；這行沒有測試能釘住
List<FieldViolation> errors = ex.getParameterValidationResults().stream()
        .flatMap(result -> result.getResolvableErrors().stream()
                .map(error -> new FieldViolation(
                        result.getMethodParameter().getParameterName(), error.getDefaultMessage())))
        .sorted(Comparator.comparing(FieldViolation::field)
                .thenComparing(FieldViolation::detail, Comparator.nullsLast(Comparator.naturalOrder())))
        .toList();

// handleTypeMismatch：一次只有一個錯誤（binding 遇到第一個轉不了的就停）
String field = ex instanceof MethodArgumentTypeMismatchException m ? m.getName() : ex.getPropertyName();
problem.setProperty("errors", List.of(new FieldViolation(field, "has the wrong type")));
```

```java
// 📍 interfaces/rest/SortParamConfig.java（對整個 app 生效；目前只有 GET /api/urls 用這兩個 enum）
registry.addConverter(String.class, SortDirection.class, s -> SortDirection.valueOf(s.toUpperCase(Locale.ROOT)));
```

測試（`UrlControllerTest`，+14）：大小寫 3、邊界值 200 的 3（`page=0`、`size=1`、`size=100`）、超出範圍 3、兩個同時違規 1、型別錯誤 4（`page=abc`、`size=1.5`、`sort=originalUrl`、`direction=nope`，斷言 `detail` 是固定句子）。預設值由 Step 3 的 `listUrls_shouldReturnOwnKeysOnly` 釘住。紅燈順序：只寫測試 11 紅 → 加轉換器與 controller 8 紅 → 加兩個 hook 全綠。

**設計權衡**

| 決定 | 得到 | 接受的代價 |
|---|---|---|
| D4b 超出範圍拒絕（400），不夾住 | 寫錯的 client（`page=-1`）馬上知道；格式現成 | client 要處理一種 400。業界兩種都有：Stripe 拒絕、GitHub 和 Spring 的 `Pageable` 夾住 |
| 兩個 hook 都回 `/problems/validation-error` | client 只認得一種驗證錯誤，不用管錯在 body 還是參數 | 型別錯誤的 `detail` 只能說「has the wrong type」 |
| `detail` 用固定句子，不拼輸入值 | 不把任意長度、可能含 HTML 的輸入送回去；措辭是我們的，升級 Spring 不會變 | client 要自己知道送了什麼（它本來就知道） |
| 4-4 不分大小寫的 Converter（不用大寫 API 值、不用 `String`＋`@Pattern`） | 允許的值只寫在 enum 一處；adapter 的 `switch` 沒有 `default`，漏處理會編譯失敗 | 對整個 app 生效；`DESC`、`Desc` 也接受；錯誤訊息不列出允許的值 |

**常見誤解**
- ❌ `@Min` 擋下來的錯誤，會自動用和 body 驗證一樣的格式。
- ✅ 是另一種例外、另一個 hook；沒覆寫就是預設的 `about:blank`。
- ❌ 父類別沒處理到的，再寫一個 `@ExceptionHandler` 就好。
- ✅ 父類別有處理（只是格式不對），另加會啟動失敗；要覆寫 hook。
- ❌ `page=abc` 會被 `@Min` 擋下。
- ✅ 它在 binding 就失敗，根本走不到 `@Min`。
- ❌ `detail` 寫成 `"'" + value + "' is not valid"` 就算「我們寫的文字」。
- ✅ 句子和內容都要是我們的；拼進輸入值就是把 client 的資料原樣送回去。
- ❌ 沒有 `.sorted`，多個錯誤的順序每次不同。（導師一開始也這樣說，錯了。）
- ✅ Spring 依參數宣告位置排；問題是宣告位置不是契約，同一個參數內的多個違規才真的不保證順序。

**一句話記憶法**
> 先轉型、再驗證，兩關各有一個 hook；兩個都覆寫，錯誤才長得和 body 一樣。

---

## Step 5：幫列表查詢加 index

**核心概念**
列表查詢是 `WHERE user_id = ? ORDER BY id LIMIT 20`；加一個 `(user_id, id)` 複合 index，DB 就能直接跳到這個人的區段、依 id 讀 20 筆就停。

**運作原理**
- `urls` 原本只有 `PRIMARY KEY` 和兩個 `UNIQUE` 自動建的 index；外鍵 `user_id` 不會自動建 index。
- 沒有 index 時，`LIMIT 20` 讓 DB「湊滿就停」：符合條件的列越密集，越早湊滿。所以**連結越少的人越慢**，0 條的人要讀完整張表才能確定沒有。用自己資料很多（或整張表很小）的本機帳號測，永遠看不出來。
- 欄位順序：等值條件在前、排序在後。`(user_id)` 段內不依 id 排，要全讀出來再排序；`(id, user_id)` 等於走 primary key。
- 最左前綴：同一個 index 也服務 `count(*) WHERE user_id = ?`（Index Only Scan）和外鍵 `ON DELETE SET NULL`。`ASC` 往前讀，不用另建。
- 造測試資料不要自己指定 id：sequence 不看表，下一個 `nextval` 會撞上已存在的 id。不寫 `id` 讓預設值發號，或寫完再 `setval`。和「還原正式站要先推進 `urls_id_seq`」是同一個陷阱。

**實際應用**

```sql
-- 📍 backend/src/main/resources/db/migration/V6__create_idx_urls_user_id_id.sql
CREATE INDEX idx_urls_user_id_id ON urls (user_id, id);
```

學習者在拋棄式容器（`postgres:16.15-trixie`，V1–V6，30 萬列）實測：

| 查詢 | 沒有 index | 有 `(user_id, id)` |
|---|---|---|
| 小明（20 條，散在整張表） | Parallel Seq Scan，`loops=3` × 約 10 萬列，3766 塊，12.1 ms | Index Scan Backward using `idx_urls_user_id_id`，`Index Cond`，26 塊，0.39 ms |
| 大華（299,980 條） | Index Scan Backward using `urls_pkey`，4 塊，0.08 ms | 不變（planner 仍選 primary key） |
| 新人（0 條） | Parallel Seq Scan，3766 塊，8.3 ms | Index Scan，6 塊，0.03 ms |
| 小明的 `count(*)` | Seq Scan（導師實測 8.1 ms） | Index Only Scan，`Heap Fetches: 0`，7 塊，0.06 ms |

測試：`MigrationIntegrationTest.urls_shouldHaveIndexOnUserIdThenId` 比對 `pg_indexes.indexdef` 結尾 `USING btree (user_id, id)`（比對定義不比名稱：改名不紅、欄位順序寫反要紅）。

**設計權衡**

| 決定 | 得到 | 接受的代價 |
|---|---|---|
| `(user_id, id)`（不是 `(user_id)`、不是 `(id, user_id)`） | 列表兩個方向、`count(*)`、外鍵都用同一個 index | 每次 `INSERT` 多維護一個 index |
| 普通 `CREATE INDEX`（不用 `CONCURRENTLY`） | Flyway 預設的交易內執行就能跑 | 建 index 期間擋住 `urls` 的寫入；正式站表很小，瞬間完成。升級觸發：表大到建 index 要好幾秒 |
| `total` 照樣跑 `count(*)` | 小戶變快 | 大戶的 `count(*)` 仍是 Seq Scan（他幾乎擁有整張表），成本和連結數成正比（Step 2 的 D2） |

**常見誤解**
- ❌ 資料越多的人查詢越慢。
- ✅ 沒有 index 時正好相反：`LIMIT` 湊滿就停，資料少的人反而要掃整張表。
- ❌ 外鍵會自動建 index。
- ✅ `PRIMARY KEY`、`UNIQUE` 會；`REFERENCES` 不會。
- ❌ `EXPLAIN` 裡的 `Rows Removed by Filter` 就是總共丟掉幾列。
- ✅ `loops=3` 時是每次的平均，要乘 3。
- ❌ 自己指定 id 造資料後，sequence 會自動從最大值接下去。
- ✅ sequence 不看表；要嘛不指定 id，要嘛寫完 `setval`。

**一句話記憶法**
> 等值在前、排序在後；沒有 index 時，連結最少的人最慢。

**附：怎麼讀 `EXPLAIN` 的輸出**（課中插曲）

- 輸出是一棵樹：從縮排最深的節點往上讀，資料經過 `->` 一層層往上交。
- 節點行 `名稱 (actual time=A..B rows=R loops=L)`：A＝吐出第一列、B＝做完（毫秒，每次的值）；`rows` 是每次平均交出的列數；`loops` 是執行次數。
- `loops` > 1 的兩個來源：平行查詢（leader＋worker 各跑一次，`Gather` 合併）、Nested Loop（外層每一列跑一次內層）。`rows`、`Rows Removed by Filter` 要乘 `loops` 才是總量；平行時的時間**不能乘**（同時跑），整句看 `Execution Time`。
- `Buffers` 包含底下所有節點，是總數；`hit` 來自 PostgreSQL 的快取，`read` 向作業系統要。比時間穩定。
- 三個問題：最底下是哪一種 Scan？白讀多少（`Rows Removed by Filter` × `loops` 對比交出的 `rows`）？讀了幾塊？
- 不加 `COSTS OFF` 時會顯示估計的 `rows`；估計和實際差很多 → 統計過時，跑 `ANALYZE`。

---

## Step 6：收尾（整合測試、文件、實際打一次）

**核心概念**
每一層的測試都把旁邊那一層換成假的；最後要有一個從真的 token 打到真的 DB 的測試，守住零件之間的接縫。

**運作原理**
- `UrlControllerTest` 直接塞 `.principal(...)`、關掉 filter；`UrlServiceTest` 的 repository 是 mock（但 stub 綁定 id，傳錯 id 它也會紅）。只有整合測試看得到：filter 放進 `Principal` 的值、`SecurityConfig` 對 `GET /api/urls` 的規則。
- 不存在的路徑沒登入也回 401（security 在路由之前），沒登入的人探測不到哪些路徑存在——`SecurityRoutingIntegrationTest` 守這件事，所以路徑保留 `/api/urls/anything`，只修正註解。
- springdoc 看到 `@ApiResponse` 就不再自動產生 200；加 `@ResponseStatus(HttpStatus.OK)`，由 `ApiDocsIntegrationTest` 的一列守住（執行期本來就是 200，`UrlControllerTest` 擋不住有人刪掉它）。
- binding 先於驗證、遇到第一個錯就停：`size=101&direction=nope` 只回 `direction`。

**實際應用**

```java
// 📍 backend/src/test/java/.../integration/UrlListIntegrationTest.java
// 🎯 真的 token 經過 JwtAuthenticationFilter；Principal 的值錯了，A 就會看到 B 的連結
String aliceCode = createLink("list-alice@example.com");   // 夾在 Bob 的兩條中間
mockMvc.perform(get("/api/urls").header("Authorization", "Bearer " + aliceToken))
        .andExpect(jsonPath("$.total").value(1))
        .andExpect(jsonPath("$.items[0].shortCode").value(aliceCode));
```

本機 compose 實測（`docker compose up -d --build --wait`）：`flyway_schema_history` 最新是 V6、`idx_urls_user_id_id` 存在；建 3 條 → `?size=2` 回 `.../3`、`.../2`，`total: 3`、`totalPages: 2`；`?size=2&page=1&direction=ASC` 回 `.../3`。

**設計權衡**

| 決定 | 得到 | 接受的代價 |
|---|---|---|
| 整合測試 3 個（A 看不到 B、21 筆三頁、沒登入 401） | 守住 token → `Principal` → 查詢這條接縫 | 跑起來比 slice test 慢；建連結直接呼叫 service（避開限流） |
| OpenAPI 的 enum 保留大寫 | 允許的值只在 enum 一處；文件列的值都合法 | 文件大寫、README 小寫 |
| `smoke.sh` 不加列表 | smoke 保持只測 `check` 看不到的東西 | 升級觸發：前端「我的連結」頁上線 |

**常見誤解**
- ❌ 三層測試都綠，整條路就沒問題。
- ✅ 每一層都換掉了旁邊那層；接縫只有整合測試看得到。
- ❌ 過時的測試註解，連測試一起刪或改路徑就好。
- ✅ 先問這個測試守的是什麼；`/api/urls/anything` 守的是「不存在的路徑也回 401」。
- ❌ `@ResponseStatus(HttpStatus.OK)` 是多餘的。
- ✅ 它對 client 沒影響，但少了它，文件裡的 200 會消失。

**一句話記憶法**
> 每一層測試都假設鄰居是好的；整合測試負責檢查鄰居。

---

## 主題關聯圖

```
GET /api/urls?page&size&sort&direction
   │
   ├─ JwtFilter ─► Principal(email)            ← Step 6 整合測試守接縫
   ├─ binding (Converter, enum any case) ─┐
   ├─ @Min/@Max validation ───────────────┼─► 400 /problems/validation-error  ← Step 4（P4-03 的錯誤契約）
   │                                       ┘
   ├─ UrlService.listUrls ─► PageQuery ─► port (no Pageable)   ← Step 2（P3.6-06 依賴方向）
   │                                        │
   │                          adapter: PageRequest + Sort.by(id)  ← Step 1 offset、唯一排序鍵
   │                                        │
   │                          SQL: WHERE user_id = ? ORDER BY id LIMIT/OFFSET + count(*)
   │                                        │
   │                          V6 index (user_id, id)          ← Step 5（P3.5-05 複合 index）
   │
   └─ UrlListResponse {items, page, size, total, totalPages}  ← Step 3（P3-03 JSON 契約）
```

---

## 建議的下一步

1. **實作（下一個任務）：** `docs/url-shortener-analysis.md` 的 Suggested order：B-04 之後是**前端**（不是 B- 任務；要先加 §7 的 CORS 白名單），「我的連結」頁就是用這個端點。
2. **閱讀：** PostgreSQL 文件〈Using EXPLAIN〉（`loops`、`Buffers`）；Spring Framework 文件〈Method Validation〉。
3. **思考：** 前端做成無限捲動時，offset 的哪個缺點會先出現？改 keyset 時，`sort`／`direction` 和 `total` 要怎麼處理？

---

## 附錄：查證紀錄

- **版本：** Spring Boot 4.1.3（Spring Framework 7.0.11）、Jackson 3、springdoc 3.x、PostgreSQL 16.15。
- **導師查證（scratchpad 副本與拋棄式容器）：**
  - Boot 4 重跑教案的 E2–E6：直接回 `Page` 是 11 個 Spring key＋entity 全部欄位＋每次一行 WARN（`SpringDataJackson3Configuration`）；`Pageable` 悄悄改值（`size=1000000` → 2000、`page=-1` → 0、`size=0` → 20）；`sort=nope` → 500；`@Min` 違規 → `about:blank` 沒有 `errors`；`page=abc` → `Failed to convert…`。
  - enum binding 大小寫敏感（`desc` → 400）；Converter 失敗被包成 `MethodArgumentTypeMismatchException`。
  - `MethodValidationAdapter`（spring-context 7.0.11）用 `ResultComparator` 依參數位置排序結果——導師一開始誤說「順序每次不同」，讀原始碼後更正。
  - 紅燈順序：`UrlControllerTest` 只寫測試 11 紅 → 加 Converter 與 controller 8 紅 → 加 hook 0 紅；`ApiDocsIntegrationTest` 1 紅（400 ref）→ 1 紅（`get, 200`）→ 綠。
  - `listUrls` 故意查 `userId + 1`：`UrlServiceTest` 紅 6、`UrlControllerTest` 綠、`UrlListIntegrationTest` 紅 2（導師原本說 service 測試也會綠，錯了）。
  - `EXPLAIN` 用子查詢取 user id 時 planner 不知道值，小明會改走 primary key 往回讀 28 萬列；給學習者的指令改用字面值。
- **學習者實測：** 拋棄式容器 `b04-explain` 前後兩輪 `EXPLAIN`（數字在 Step 5 的表）；本機 compose 實打（Step 6）；每個檢查點的紅綠數字。

---

*此筆記由 Backend Tutor（Socratic Teaching Session）生成。*

