# 📚 學習筆記：結構化日誌與 MDC：讓每一行 log 都查得到、串得起來

> **學習日期：** 2026-10-08 – 2026-10-09
> **涵蓋主題：** P3-04（結構化 JSON 日誌＋MDC：`requestId`、`userId`）、log 的信封與信紙、SLF4J／Logback 的 port–adapter 關係、
> Boot 內建 structured logging、profile 的安全預設、MDC 的 ThreadLocal 機制與錯誤歸屬、filter 的位置與順序、
> header 的信任邊界、response commit 與 header、JWT 新增 claim 的過渡期（fail open）、MDC 清理的所有權、
> `@Async` 的 `TaskDecorator`、測試方式的選擇與紅燈實驗
> **學習者程度：** Intermediate → 本主題 Advanced（用過 ELK、Grafana Loki；碩論以 Java＋Netty 實作跨機器系統，
> 用 SLF4J＋Log4j 與 MDC 替每行 log 加 `requestId`，再用 Kibana 追一個請求）
>
> **驗證環境：** Java 21 / Spring Boot 3.5.11 / Spring Framework 6.2.16 / Spring Security 6.5.8 / Tomcat 10.1.52 /
> Logback 1.5.32 / SLF4J 2.0.17 / jjwt 0.12.6 / Mockito 5.17.0。文中的原始碼行號都由導師在專案 Gradle cache 的 sources jar 查證；
> 「setHeader 放 finally 哪個測試會紅」、`StructuredLoggingIntegrationTest` 的紅燈與綠燈，都在 scratch 副本實測。
>
> **成果：** commits `b31fdb8`、`e514adf`、`b4a23b5`、`9bd2f5b`、`30fce2d`、`da4ee86`（各自可編譯）；
> `./gradlew check` 通過：81 個測試全綠（P3-03 結束時 67）、`spotlessCheck`、JaCoCo 行覆蓋率 85.7%（分支 68.4%）

---

## 目錄

1. [結構化 log：信封與信紙](#1-結構化-log信封與信紙)
2. [信封怎麼來：SLF4J 是 port，Logback 是 adapter](#2-信封怎麼來slf4j-是-portlogback-是-adapter)
3. [預設值站在正式環境那一邊](#3-預設值站在正式環境那一邊)
4. [MDC：每條執行緒一份的 Map](#4-mdc每條執行緒一份的-map)
5. [requestId：放在最外層，而且只信任自己](#5-requestid放在最外層而且只信任自己)
6. [userId：放進 JWT，舊 token 要 fail open](#6-userid放進-jwt舊-token-要-fail-open)
7. [MDC 清理的所有權：靠結構，不靠紀律](#7-mdc-清理的所有權靠結構不靠紀律)
8. [跨過 `@Async`：TaskDecorator](#8-跨過-asynctaskdecorator)
9. [測試：最便宜、又看得到那個行為](#9-測試最便宜又看得到那個行為)
10. [實作與驗收](#10-實作與驗收)
11. [主題關聯圖](#11-主題關聯圖)
12. [建議的下一步](#12-建議的下一步)

---

## 1. 結構化 log：信封與信紙

---

**核心概念**

結構化 log 的意思是：**要拿來查詢的值，放在自己的欄位裡，不藏在句子裡。** 輸出 JSON 只是格式；真正的結構化發生在寫 log 的那一行 Java。

**運作原理**

- 情境：3 台 instance、每秒幾千個 request，主管問「過去一小時，哪幾個 cache key 最常出現 `Unreadable`？」
  純文字 log 只能切字串；隊友哪天改了訊息文字，切法就壞了。
- 一行 log 分兩層，像一封信：
  - **信封**：`@timestamp`、`level`、`logger_name`、`thread_name`。formatter 自動產生，改設定檔就有。log 平台（郵局）只看信封。
  - **信紙**：`message`，寫給人讀的句子。
- 把 log 轉成 JSON 只結構化了信封。`url:v2:abc` 還埋在 `message` 裡，Kibana 上照樣要切字串。
  要讓它變成可以查的欄位，必須改**寫 log 的那一行**，把它寫到信封上。
- SLF4J 2 的 fluent API 可以附加 key-value；Boot 3.5.11 的 `LogstashStructuredLogFormatter:70-71` 會把 key-value
  **和 MDC 一起攤平成 JSON 的頂層欄位**。

**實際應用**

```java
// 📍 Where: infrastructure/cache/RedisCacheService.java（commit da4ee86）
// 🎯 Why: cacheKey 變成獨立欄位，Kibana 可以直接篩選、統計，不用切字串
// ⚠️ What to notice: key 在 message 和欄位裡各出現一次，是刻意的（見設計權衡）

log.atWarn()
        .setMessage("Unreadable cache value for key {}, falling back to DB")
        .addArgument(key)
        .addKeyValue("cacheKey", key)
        .setCause(e)
        .log();
```

實際輸出（`StructuredLoggingIntegrationTest` 抓到的那一行，`stack_trace` 省略）：

```json
{"@timestamp":"…","@version":"1","message":"Unreadable cache value for key url:v2:b, falling back to DB",
 "logger_name":"…RedisCacheService","thread_name":"http-nio-auto-1-exec-1","level":"WARN","level_value":30000,
 "requestId":"de777200-…","cacheKey":"url:v2:b","stack_trace":"…"}
```

**設計權衡**

| 優點 | 缺點 |
|------|------|
| 可以直接聚合、過濾，不用切字串 | 本機開發讀 JSON 很痛苦（§3 處理） |
| 改 message 的字不會弄壞查詢 | **欄位名就是契約**：跟 P3-03 的 JSON 一樣，改名會讓 dashboard 和告警靜默失效 |
| | 每行變長，儲存成本上升 |

**key 要不要留在 message 裡？** 導師一開始建議把 message 改成固定字串（`"Unreadable cache value, falling back to DB"`），
這樣可以直接 group by message。Step 5 改成**兩邊都留**：dev 的純文字 pattern 結尾是 `%m%n`，不印 key-value
（`DefaultLogbackConfiguration:63-66`），只放欄位的話，dev 裡就看不到是哪個 key。代價是 message 不再是固定字串；
在 Kibana 計數改用 `cacheKey:*`，或 `logger_name` 加 `level`。

**Loki 的補充（Advanced）：** Loki 的 **label** 不能放高基數值。`cacheKey`、`requestId` 都要留在 log 內容裡，查詢時用
`| json` 過濾，不能拿來當 label，否則 index 會爆。

**常見誤解**
- ❌ 誤解：輸出 JSON 就是結構化 log。
- ✅ 正解：JSON 只結構化了信封。要查的值必須是自己的欄位，這要在寫 log 的那一行 Java 做。

**一句話記憶法**
> 郵局只看信封：要被查的東西，寫在信封上，不要寫在信紙裡。

---

## 2. 信封怎麼來：SLF4J 是 port，Logback 是 adapter

---

**核心概念**

Spring Boot 沒有自己的 logger。它用的就是碩論那一套 **SLF4J＋一個實作**，只是實作從 Log4j 換成 Logback。
程式碼只依賴 SLF4J，輸出格式由 Logback 的設定決定，所以**不用替換任何東西，也不用改程式碼**。

**運作原理**

- 這就是六角架構：SLF4J 是 **port**，Logback 是 **adapter**。

  ```
  spring-boot-starter-web → … → spring-boot-starter-logging:3.5.11
    ├── logback-classic:1.5.32          ← 實作（adapter）
    ├── slf4j-api:2.0.17                ← @Slf4j 用的 API（port）
    └── log4j-to-slf4j / jul-to-slf4j   ← 橋接：用 Log4j API 或 JUL 寫 log 的函式庫，也被導進 SLF4J
  ```

- 因為有橋接，Hibernate、Tomcat、Spring 自己的 log **全部**流進同一個 Logback。改一個地方，整個應用的輸出都變成 JSON。
- Boot 啟動時讀 `application.yaml` 的 `logging.*`，用程式碼設定 Logback，所以專案沒有任何 `logback*.xml`。
- 三條路：

  | | 做法 | 依賴 |
  |---|---|---|
  | **A（採用）** | Boot 3.4 起內建：`logging.structured.format.console: logstash`（也支援 `ecs`、`gelf`） | 不用加 |
  | B | 第三方 `logstash-logback-encoder`＋自己寫 `logback-spring.xml` | ＋1 |
  | C | 自己寫 `logback-spring.xml`，裡面用 Boot 的 `StructuredLogEncoder` | 不用加 |

  roadmap 寫「Logback」的時候 Boot 3.4 還沒出，B 是當年的標準答案。property 名稱查證於 `LoggingSystemProperty:93,99`。
- 碩論的「console 純文字、file 結構化」Boot 也支援：`format.console` 和 `format.file` 是兩個獨立設定。

**實際應用**

```yaml
# 📍 Where: backend/src/main/resources/application.yaml（commit b31fdb8）
# 🎯 Why: 預設輸出 JSON（正式環境的行為）
# ⚠️ What to notice: 一行設定，MDC 和 addKeyValue 的欄位都會自動攤平成頂層欄位

logging:
  structured:
    format:
      console: logstash # JSON log
```

**設計權衡**

| A：Boot 內建 | B：第三方 encoder |
|------|------|
| 零依賴、跟著 Boot 升級 | 功能多（自訂 provider、async appender、遮罩） |
| 欄位客製只有 `logging.structured.json.*`（include、exclude、rename、add） | 要多維護一個依賴和一份 XML |

**常見誤解**
- ❌ 誤解：要讓 Spring 輸出 JSON，得先把 Spring 本身的 log 換掉。
- ✅ 正解：Spring 用的就是 SLF4J＋Logback。改的是 adapter 的設定，所有經過 port 的 log 一起變。

**一句話記憶法**
> 程式碼只認 port，格式由 adapter 決定：換格式不用改任何一行 `log.info`。

---

## 3. 預設值站在正式環境那一邊

---

**核心概念**

正式環境需要 JSON（容器的 app 只寫 stdout，Filebeat、Promtail 讀 stdout），本機開發想看純文字。
**預設值要站在正式環境安全的那一邊，開發的便利由開發者自己打開。**

**運作原理**

- 兩種做法，差在「哪天有人忘了啟用 profile」時，**錯誤被發現的時機**：

  | | 做法 | 忘了啟用 profile | 什麼時候發現 |
  |---|---|---|---|
  | (b) | 預設純文字，`prod` 打開 JSON | 正式環境吐純文字，log 平台解析不了 | **事故當下要查 log 才發現**，那時已經太晚 |
  | **(c)（採用）** | 預設 JSON，`dev` 改回純文字 | 本機看到一堆 JSON | 啟動第一秒就看到 |

  這跟「JWT secret 不該有 fallback」、P2.5-02 那次整段設定靜默失效是同一條規則。
- 關閉 JSON 要明確寫空字串：Boot 判斷是否啟用用的是 `StringUtils.hasLength`（`DefaultLogbackConfiguration:167-168`）。
- 同一條原則套到既有的兩行 Hibernate 設定：`org.hibernate.orm.jdbc.bind: TRACE` 會印出查詢參數的實際值（含 email）。
  **現在就搬進 dev**，不等 P4-02，因為：
  1. 那行 TODO 等的條件「拆 profile」，這堂課就成立了。
  2. 結構化會讓外洩更嚴重：JSON 送進 log 平台後，email 會被 index、可以全文搜尋、跟著保留期限留很久；使用者要求刪除個資時很難刪。
  3. `org.hibernate.SQL: DEBUG` 不含 PII（參數是 `?`），但每個查詢一行，正式環境不需要，一起搬。
- **dev 的純文字看不到 MDC。** Boot 預設的 console pattern 在執行緒名稱和 logger 名稱之間留了一個插槽
  （`DefaultLogbackConfiguration:65`）：

  ```
  ... [%15.15t] ${LOG_CORRELATION_PATTERN:-}%-40.40logger{39} : %m%n
  ```

  `logging.pattern.correlation`（`LoggingSystemProperty:114`）就是用來填這個插槽的。`%X{key}` 讀 MDC，`:-` 後面是缺值時的預設值。
  它只影響純文字輸出；JSON 本來就把整個 MDC 攤平成欄位。

**實際應用**

```yaml
# 📍 Where: backend/src/main/resources/application-dev.yaml（commits b31fdb8、9bd2f5b）
# 🎯 Why: 專案的第一個 profile：本機看純文字、看得到 requestId/userId、看得到 SQL 參數
# ⚠️ What to notice: console 必須是 "" 而不是省略；correlation 結尾的空格是刻意的

logging:
  structured:
    format:
      console: ""
  pattern:
    correlation: "[%X{requestId:-}] [%X{userId:-}] "  # 結尾的空格是刻意的：跟後面的 logger 名稱隔開
  level:
    org.hibernate.SQL: DEBUG
    # 會印出查詢參數的實際值（含 email 等 PII）——只能放在 dev profile
    org.hibernate.orm.jdbc.bind: TRACE
```

```
之前：... WARN 1234 --- [nio-8080-exec-1] c.u.b.i.cache.RedisCacheService : Unreadable ...
之後：... WARN 1234 --- [nio-8080-exec-1] [de777200-…] [42] c.u.b.i.cache.RedisCacheService : Unreadable ...
```

本機啟用：IntelliJ Run Configuration 的 Active profiles 填 `dev`，或 `./gradlew bootRun --args='--spring.profiles.active=dev'`。
測試沒有啟用 `dev`，所以測試輸出是 JSON（§9 的 O 測試正好靠這點）。**不要**在 `src/test/resources/` 放一份
`application.yaml`：它會把主設定檔整份遮掉，不是合併。

**設計權衡**

| 優點 | 缺點 |
|------|------|
| 忘了設定時壞在本機、立即可見 | 每個開發者都要記得設 `dev`（但忘了只是看到 JSON） |
| PII 設定預設關閉，不會被帶進正式環境 | 多一個設定檔要維護；dev 與預設的差異要靠讀兩個檔案才看得出來 |

**常見誤解**
- ❌ 誤解：`correlation:` 後面留空就是「用預設」。
- ✅ 正解：YAML 會把它讀成 null，等於沒設定，插槽就是空的，看不到 MDC。學習者第一次就寫成這樣。

**一句話記憶法**
> 忘了設定時，讓它壞在你面前，不要壞在事故現場。

---

## 4. MDC：每條執行緒一份的 Map

---

**核心概念**

MDC 是**每條執行緒各自一份的 Map**。Logback 印 log 時，讀的是「現在這條執行緒」那一份，所以 `MDC.put` 不需要傳任何 request 物件。

**運作原理**

- **類比**：Tomcat 有一群店員（執行緒池，預設最多 200 條）。客人（request）進門，分配一個店員。
  店員在胸前別上名牌「客人 A／alice」（`MDC.put`），之後寫的每張單據都抄上名牌內容。
- **技術現實**：Logback 1.5.32 的 `LogbackMDCAdapter:47` 是 `ThreadLocal<Map<String, String>>`。
  這套做法在 Spring MVC 成立，是因為 Tomcat 是 **thread-per-request**：一個 request 從頭到尾由同一條執行緒處理，
  「這條執行緒的 Map」就等於「這個 request 的 Map」。
- 它是普通的 `ThreadLocal`，**不是** `InheritableThreadLocal`，所以開新執行緒就拿不到（§8）。
- **沒清乾淨會怎樣**：request A（alice）在 `exec-7` 上 put，中途丟例外、`remove` 沒執行到。
  request B（匿名）剛好也分到 `exec-7`，B 的每一行 log 都會寫著 **A 的 `requestId` 和 `userId=alice`**。
  這**比沒有值更糟**：
  - 少了欄位一眼看得出來；**錯的值會被當成真的**。
  - 事故時拿 A 的 id 去查，會撈到 B 的 log，推論整個走偏。
  - 稽核紀錄會寫「alice 做了某件事」，但她根本沒做。
  - 錯誤會靜默擴散：這條執行緒之後的每個 request 都帶著 alice，直到某段程式碼剛好覆蓋那個 key。
- 同樣的道理適用於 `SecurityContextHolder`（也是 `ThreadLocal`）：測試的 `@AfterEach` 不清它，下一個測試一開始就是「已登入」。

**實際應用**

```java
// 📍 Where: 每個 request 都會經過、結束時一定回到這裡的地方（§5 決定是最外層 filter）
// 🎯 Why: 不論正常結束或丟出例外，都要把名牌拿下來
// ⚠️ What to notice: 清理只能寫在 finally；寫在 try 的最後一行，例外會跳過它

MDC.put("requestId", requestId);
try {
    chain.doFilter(request, response);
} finally {
    MDC.clear();   // 為什麼是 clear 不是 remove：見 §7
}
```

SLF4J 2 也有 try-with-resources 的寫法：`try (var ignored = MDC.putCloseable("key", value)) { ... }`，適合 service 這種小範圍。

**設計權衡**

| 優點 | 缺點 |
|------|------|
| 不用在 controller、service、repository 每一層多傳 `requestId` 參數；domain 層保持乾淨 | **隱性的耦合**：程式碼裡看不到它，但它依賴「同一條執行緒」這個假設 |
| 框架的 log（Hibernate、Spring）也會自動帶上 | 一跨執行緒就斷：`@Async`、`CompletableFuture`、reactive，還有碩論用的 Netty event loop（一條執行緒輪流處理很多連線） |
| | 清理要自己負責，漏了就是錯誤歸屬 |

**常見誤解**
- ❌ 誤解：沒清乾淨頂多是 log 多一個欄位。
- ✅ 正解：執行緒會被重用，殘留的值會**錯誤歸屬**給下一個 request，這比沒有值更糟。

**一句話記憶法**
> 店員服務完要把名牌拿下來，不然下一位客人的單據會寫上上一位的名字。

---

## 5. requestId：放在最外層，而且只信任自己

---

**核心概念**

`requestId` 一進門就能產生，所以要放在**最外層的 servlet filter**，排在 Spring Security 之前。
它的定義就是「每個 request 都有一個」，**失敗的 request 尤其需要**。

**運作原理**

- **位置**：三個候選（servlet `Filter`、`HandlerInterceptor`、controller）裡，401 與 429 都在 Spring Security 的 filter 層就回應，
  到不了 `DispatcherServlet`。放在 interceptor 或 controller，這兩種 request 永遠拿不到 `requestId`。
- **兩個 key 誕生的時間不一樣**，不要混成同一個位置：

  ```
  request
    │
    ▼
  [RequestIdFilter, HIGHEST_PRECEDENCE]  ◀── requestId：一進門就能產生
    │
    ▼
  [Spring Security FilterChainProxy, order -100]
    ├─ RateLimitFilter          → 429 在這裡回應
    ├─ JwtAuthenticationFilter  → 到這裡才知道「是誰」 ◀── userId 最早只能在這之後 put（§6）
    └─ AuthorizationFilter      → 401 在這裡決定
    │
    ▼
  DispatcherServlet → HandlerInterceptor → Controller
  ```

- 目前 429、401 都**沒有寫任何 log**。放在最外層的價值來自：① response header `X-Request-ID`，使用者回報
  「我收到 429，id 是 xyz」時才有東西可查；② 將來的 log（打開 `org.springframework.security: DEBUG`、替 429 加 WARN）會自動帶上。
- **註冊與順序**：`@Component` 的 Filter 會被 Boot 自動註冊到 `/*`（P2.5-03 那次是 bug，這次正是需要的）。
  只加 `@Component` 會排在 security chain 後面，要加 `@Order(Ordered.HIGHEST_PRECEDENCE)`：寫常數而不是 `-200`，
  讓意圖「包住所有東西」直接寫在程式碼上。Boot 的 `OrderedCharacterEncodingFilter:30` 也是 `HIGHEST_PRECEDENCE`，
  它要在任何人讀參數之前執行，而這個 filter 不讀參數，誰先誰後都不影響。
- **套件**：ArchUnit 規則 `security_filters_must_not_be_components` 守的是「**加進 security chain 的** filter 不能是 component」，
  只檢查 `..infrastructure.security..`。`RequestIdFilter` 不屬於 security，放在 `infrastructure/logging/`，跟規則本來就不衝突。
- **header 的信任**：同一條原則跟 P2.5-03 不開 `forward-headers-strategy` 一樣，**只有可信任的上游送來的 header 才能相信**。
  這個服務現在就是最外層，`X-Request-Id` 一定是 client 自己填的。照用會：汙染調查（攻擊者每次帶同一個 id）、撐大 log（塞 10 KB）、
  在 dev 的純文字格式用 `\n` 偽造 log 行。跟 `X-Forwarded-For` 不同，這裡**不會造成安全繞過**，只會破壞可觀測性。
  決定：**(a) 一律自己產生 UUID**；升級觸發：**P4 加 Nginx 時改成 (c) 只信任可信 proxy 傳來的值**（Nginx `$request_id`），
  與 `forward-headers-strategy` 同一時機。
- **setHeader 的時機**：HTTP 的 header 在 body 之前送出。response commit 之後，Tomcat 10.1.52 `Response.setHeader`
  （`Response.java:1214-1216`）直接 `if (isCommitted()) return;`，**不報錯，默默丟掉**。所以 header 必須在 chain **之前**設。
  哪些回應會在 chain 內 commit，見 §9。

**實際應用**

```java
// 📍 Where: infrastructure/logging/RequestIdFilter.java（commit e514adf）
// 🎯 Why: 每個 request 一進門就有 id，包括被 security 擋下的 401/429
// ⚠️ What to notice: setHeader 在 chain 之前；clear() 依賴「我在最外層」

@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class RequestIdFilter extends OncePerRequestFilter {

    private static final String MDC_KEY = "requestId";
    private static final String HEADER = "X-Request-ID";

    @Override
    protected void doFilterInternal(
            @NonNull HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        String requestId = UUID.randomUUID().toString();
        MDC.put(MDC_KEY, requestId);
        response.setHeader(HEADER, requestId); // 必須在 chain 之前：response commit 之後，Tomcat 會靜默丟掉 header

        try {
            filterChain.doFilter(request, response);
        } finally {
            MDC.clear(); // 連內層放的 userId 一起清；前提是本 filter 在最外層（見 @Order），改順序時要改成 remove
        }
    }
}
```

import 要選對：`org.slf4j.MDC`（不是 `org.jboss.logging.MDC`）、`org.springframework.core.annotation.Order`（不是 `org.junit.jupiter.api.Order`）。

**設計權衡**

| 選項 | 優點 | 缺點 |
|------|------|------|
| **(a) 一律自己產生（採用）** | 最簡單、不用寫驗證規則；現在也沒有上游要串 | 將來有 gateway 時，跨服務串不起來 |
| (b) 格式合法就沿用 | 可以串 client 端的 id | 要維護驗證規則（長度、字元集） |
| (c) 只信任可信 proxy | 正確的長期解 | 要先有 Nginx（P4） |

**常見誤解**
- ❌ 誤解：`put` 放在「通過驗證和 RateLimit 之後」。
- ✅ 正解：被擋下的 request 走不到「之後」，等於把最想調查的那一批排除在外。`requestId` 要在最外層，`userId` 才在 JWT filter 之後。

**一句話記憶法**
> 門口就發號碼牌，連被擋在門外的人也要有；別人自己帶來的號碼牌，不收。

---

## 6. userId：放進 JWT，舊 token 要 fail open

---

**核心概念**

`userId` 在**登入時寫進 JWT 的 claim**，之後每個 request 直接從 token 讀，不查 DB。
部署當下還在用的舊 token 沒有這個 claim：**不放 `userId`，認證照常**。

**運作原理**

- 三條路：

  | | 放進 MDC 的值 | 怎麼拿到 | 評估 |
  |---|---|---|---|
  | (a) | email | filter 裡現成就有 | 每一行 log 都是 PII |
  | (b1) | 數字 user id | filter 裡每個 request 用 email 查一次 DB | 只為了寫 log 就每次查 DB，不划算 |
  | **(b2)（採用）** | 數字 user id | 登入時放進 JWT claim | 登入時已經有 `User`，只查一次 |

- (b2) 的第二個理由是 **PII**：log 寫的是 `userId=42`，只看 log 認不出是誰；刪掉 `users` 那一列，42 就再也連不回真人。
  在 GDPR 下這種假名化資料**仍然算個資**，只是風險小很多。
- 補正：NFR 的 10,000/sec 指的是 redirect，而 redirect 是公開的、不帶 token，filter 不會去查。真正被拖累的是有登入的 API。
- **過渡期**：部署那一刻，使用者手上的舊 token 只有 `subject=email`，最多還能用 15 分鐘。
  - jjwt 0.12.6 `DefaultClaims.get("userId", Long.class)` 在 claim 不存在時回 `null`（`:113-115`）。
  - JSON 裡的小數字會解析成 `Integer`；`get(name, Long.class)` 會自動轉 `Long`（`:131-134`），`(Long) claims.get(...)` 會 `ClassCastException`。
  - filter 怎麼處理那個 `null` 決定一切：

    | filter 的寫法 | 這 15 分鐘內的結果 |
    |---|---|
    | `userId.toString()` 或 unboxing 成 `long` | NPE 從 security chain 拋出 → **所有已登入的 request 都 500**（NPE 不是 `AuthenticationException`） |
    | 把缺 claim 當成無效 token | 401 → 等於強制所有人重新登入 |
    | `String.valueOf(userId)` | 服務正常，但 log 寫著 `"userId": "null"` |
    | **`if (userId != null) put`（採用）** | 服務正常，那 15 分鐘的 log 少一個欄位 |

  - 規則跟 P3-01 cache 加 `isActive` 不升 v3 一樣：**加欄位＋安全的預設值＝不是 breaking change。**
- **fail open 與 fail closed**：

  | | 失敗時的方向 | 理由 |
  |---|---|---|
  | `Url.isOwnedBy`（安全） | **fail closed**：不確定就拒絕 | 放錯人進來的代價大 |
  | log 的 `userId`（可觀測性） | **fail open**：拿不到就略過 | 不能因為 log 讓服務壞掉 |

- **會自己痊癒的 bug**：少了 null 檢查時，bug 部署後立刻發生、最多持續 15 分鐘，接著舊 token 全部過期、bug 自己消失。
  事後要重現時已經沒有舊 token，現場只剩 error log。**只有能刻意造出舊 token 的測試抓得到。**

**實際應用**

```java
// 📍 Where: infrastructure/security/JwtTokenProvider.java（commit b4a23b5）
// 🎯 Why: 寫入和讀取用同一個常數（P3-01 cache key 寫讀來源不同的教訓）
// ⚠️ What to notice: 讀取回傳 Long 不是 long；用 get(name, Long.class) 不是強制轉型

private static final String USER_ID_CLAIM = "userId";

public String generateToken(String email, long userId) {   // 寫入端用 long：登入時 id 一定存在，null 代表程式壞了
    return Jwts.builder()
            .subject(email)
            .claim(USER_ID_CLAIM, userId)
            // ...
}

public Long getUserIdFromToken(String token) {
    return Jwts.parser().verifyWith(secretKey).build()
            .parseSignedClaims(token)
            .getPayload()
            .get(USER_ID_CLAIM, Long.class);
}
```

```java
// 📍 Where: infrastructure/security/JwtAuthenticationFilter.java（commit b4a23b5）
// ⚠️ What to notice: put 在 setAuthentication 之後——不論 userId 那段出什麼事，認證都已完成

SecurityContextHolder.getContext().setAuthentication(authToken);

// 升級前簽發的 token 沒有 userId claim（最多 15 分鐘）：只是 log 少一個欄位，照常放行（observability fail open）
// 不需要 remove：最外層的 RequestIdFilter 會在 finally 執行 MDC.clear()
Long userId = jwtTokenProvider.getUserIdFromToken(jwtToken);
if (userId != null) {
    MDC.put("userId", userId.toString());
}
```

**設計權衡**

| 優點 | 缺點 |
|------|------|
| 每個 request 不查 DB；log 裡不是 email | token 裡多一個 claim（JWT payload 是 base64，不是加密，任何人都讀得到 id） |
| 舊 token 自然過期，不用停機、不用強制重新登入 | 每個 request 解析 token 三次（validate、email、userId），三次 HMAC。微秒等級，日後可改成「解析一次、回傳小 record」 |

**常見誤解**
- ❌ 誤解：「離峰升級，升級後強制所有人重新登入。」（學習者首答）
- ✅ 正解：`userId` 只拿來寫 log，認證靠的是 `subject`，舊 token 照樣有效。為了一個 log 欄位讓所有人重新登入，等於讓可觀測性弄壞了主要功能。
- ❌ 誤解：舊 token 時「只能用 redirect」是因為權限不足。
- ✅ 正解：現象對，原因是 NPE 造成的 500。

**一句話記憶法**
> 安全檢查不確定就擋；log 拿不到就算了。

---

## 7. MDC 清理的所有權：靠結構，不靠紀律

---

**核心概念**

MDC 的生命週期由**最外層的 `RequestIdFilter` 統一負責**：它的 finally `MDC.clear()`，內層只 put、不 remove。

**運作原理**

| | A：誰 put 誰 remove | **B：最外層統一 `MDC.clear()`（採用）** |
|---|---|---|
| 半年後隊友在 service 加了 `MDC.put("shortCode")` 卻忘了 remove | **洩漏**：留在 Tomcat 執行緒上，被下一個 request 錯誤繼承 | **沒事**：request 結束時一律清空 |
| 正確性靠什麼 | 每個寫 put 的人都記得寫 finally，**靠紀律** | 一個地方負責，**靠結構** |
| `JwtAuthenticationFilter` | 要改成 try/finally 包住 `doFilter` | 只多一行 put |
| 代價 | 只清自己的 key，不會誤刪 | `clear()` 會刪掉**不是自己放的** key，前提是它真的在最外層 |

理由跟 §3 選 (c) 一樣：讓「沒做對」的情況由結構兜住。B 有兩個限制：

1. **只擋得住跨 request 的洩漏。** 同一個 request 裡，隊友放的 key 會一直留到 request 結束，後面不相干的 log 行也帶著它。
   所以在 service 這種小範圍 put，仍然應該用 `MDC.putCloseable`。
2. **`clear()` 依賴「我在最外層」。** 哪天有人把 order 往內移，或註冊了更外層、也用 MDC 的 filter，
   `clear()` 就會在外層還需要 MDC 的時候把它清掉。

**實際應用：兩段「寫給以後想修好它的人」的註解**

這兩段程式碼看起來都有問題，但其實是刻意的，而且背後依賴別的檔案。註解就是為了擋住「好心的修正」：

```java
// RequestIdFilter：clear() 會清掉別人放的 key，看起來太粗暴
MDC.clear(); // 連內層放的 userId 一起清；前提是本 filter 在最外層（見 @Order），改順序時要改成 remove
```

```java
// JwtAuthenticationFilter：只有 put 沒有 remove，看起來像 ThreadLocal 洩漏
// 不需要 remove：最外層的 RequestIdFilter 會在 finally 執行 MDC.clear()
```

第二段同時記錄了**跨檔案的依賴**：哪天 `RequestIdFilter` 被拿掉，這裡就真的會洩漏。

**設計權衡**

| 優點 | 缺點 |
|------|------|
| 一個地方負責，漏了 remove 也不會跨 request 洩漏 | 依賴 filter 順序，這個前提只能靠註解和測試守住 |
| 內層程式碼最簡單 | request 內部的殘留仍然要靠 `putCloseable` |

**常見誤解**
- ❌ 誤解：看到 put 沒有 remove，就是 bug。
- ✅ 正解：要先問「誰負責清」。在 B 的設計下，清理的責任在最外層；該補的是說明這個依賴的註解，不是 remove。

**一句話記憶法**
> 出口只有一個，就在出口收名牌；但要寫清楚「這裡是唯一的出口」。

---

## 8. 跨過 `@Async`：TaskDecorator

---

**核心概念**

在交出任務的那一刻，把呼叫端的 MDC **拍一張快照**綁在任務上；worker 開始執行前貼上快照，結束後清掉。

**運作原理**

- 先看哪些 log 有 `requestId`：
  - `ClickService.record` 寫 DB 失敗時，`SimpleAsyncUncaughtExceptionHandler` 印的 ERROR：在 executor 執行緒上 → **沒有**。
  - queue 滿時 `AsyncConfig` 印的 `Async task dropped` WARN：**有**。`@Async` 的 submit 在呼叫端執行
    （`AsyncExecutionAspectSupport:297`），queue 滿時 `ThreadPoolExecutor.execute` 會**同步**呼叫 rejection handler，
    還在 request 執行緒上。（學習者答「沒有」——P3-01 查過的事實沒留住。）
  - Advanced 的細節：那行 WARN 是取樣印的，內容是「總共丟了 n 筆」，但帶的 `requestId` 只是**剛好是第 n 筆**的那個 request。
    彙總型的 log 帶上 request 層級的 id，很容易誤導。
- **類比**：外場店員把單子交給廚房時，把名牌**影印一份夾在單子上**。廚師做這張單時別上影本，做完拿掉。
- **技術現實**：
  - spring-context 6.2.16 `ThreadPoolTaskExecutor:288-295`：`decorate()` 在覆寫的 `execute()` 裡呼叫，**在呼叫端執行緒上**，
    早於 `super.execute`。所以這時還讀得到 request 的 MDC。
  - Boot 3.5.11 `TaskExecutorConfigurations:96,137`：用 `taskDecorator.getIfUnique()`，context 裡**剛好有一個** `TaskDecorator` bean
    才會套用到自動設定的 executor。**多一個 bean，MDC 傳遞就靜默失效。**
- **兩層 lambda 在兩條不同的執行緒上**：外層是 `decorate(Runnable)` 本身，在呼叫端、submit 的當下執行；內層才是交給 worker 跑的 `Runnable`。
  快照搬進內層，就變成在 worker 上讀它**自己的** MDC：有 finally `clear()` 時讀到 `null`，沒有時讀到**上一個任務**留下的值。
- **`InheritableThreadLocal` 救不了**：它只在執行緒**被建立**的那一刻複製一次。pool 的執行緒建好後一直重用，
  會永遠帶著「第一個建立它的 request」的值——又是錯誤歸屬。

**實際應用**

```java
// 📍 Where: infrastructure/config/AsyncConfig.java（commit 30fce2d）
// 🎯 Why: 讓 @Async 執行緒上的 log 也帶著觸發它的 request 的 requestId
// ⚠️ What to notice: 兩層 lambda 分別在兩條不同的執行緒上執行

@Bean
public TaskDecorator mdcTaskDecorator() {
    return task -> {
        // 呼叫端（request）執行緒：在 submit 的當下拍快照（ThreadPoolTaskExecutor 的 execute 裡呼叫 decorate）
        Map<String, String> context = MDC.getCopyOfContextMap();
        return () -> {
            // worker 執行緒：貼上快照 → 執行 → 清空（pool 的執行緒會被重用）
            if (context != null) {
                MDC.setContextMap(context);
            }
            try {
                task.run();
            } finally {
                MDC.clear();
            }
        };
    };
}
```

手動驗證（dev profile）：`curl` 一個短網址，`http-nio-8080-exec-N` 上的 SQL 行與 **`task-N`** 上 `insert into click_events`
那行，帶著**同一個** uuid。

**設計權衡**

| 優點 | 缺點 |
|------|------|
| 點擊寫入失敗時，可以用 `requestId` 串回是哪一次 redirect | 每個任務多複製一份 Map（幾個 key，可以忽略） |
| 一個 bean，所有 `@Async` 自動生效 | 只對**這個** executor 有效；自己 `new` 的執行緒、`CompletableFuture.supplyAsync()`（預設 ForkJoinPool）不經過它 |
| | click 的 log 可能在 request **結束之後**才印：帶已結束的 request 的 id 是對的（因果關係），但時間戳晚於 response |

**常見誤解**
- ❌ 誤解：`@Async` 相關的 log 全都沒有 MDC。
- ✅ 正解：看那行 log **在哪條執行緒上印**。rejection handler 在呼叫端執行緒，本來就有；worker 上的才需要 decorator。

**一句話記憶法**
> 交單的那一刻影印名牌，不是廚師開工時才去找名牌。

---

## 9. 測試：最便宜、又看得到那個行為

---

**核心概念**

選測試的原則：**用最便宜、又「看得到」那個行為的測試。** 只有當行為取決於真實容器時，才需要真的啟動 Tomcat。
而一個在 bug 存在時不會變紅的測試，就沒有守住那個 bug——紅燈實驗就是在驗證這件事。

**運作原理**

- 四種測試：**U** 純單元（直接 `new` filter，`FilterChain` 傳 lambda）、**M** MockMvc、**T** `RANDOM_PORT` 真 Tomcat、
  **O** `OutputCaptureExtension` 抓 stdout。
- 學習者的答案 M、M、U、T、T，建議 U、T、U、U、O：**#2 選得太輕，#4、#5 選得太重。**

  | # | 要守住的行為 | 測試 | 理由 |
  |---|---|---|---|
  | 1 | request 結束後 MDC 清空，包括 chain 丟例外 | **U** | U 直接傳一個會丟例外的 chain；MockMvc 很難精準造出這種情況 |
  | 2 | client **真的收到** `X-Request-ID` | **T** | spring-test 6.2.16 `MockHttpServletResponse.setHeader`（`:688-695`）**不檢查 committed**，MockMvc 永遠綠 |
  | 3 | 舊 token 仍能認證、不放 `userId` | **U** | filter 是純邏輯 |
  | 4 | `@Async` 執行緒拿得到 MDC、執行完清空 | **U**（邏輯）＋整合（接線） | `TaskDecorator` 是純函式；但「Boot 有沒有套上」只有 context 看得到 |
  | 5 | 預設輸出是 JSON、`requestId` 是頂層欄位 | **O** | 要驗的是 formatter 設定 |

- **導師預測錯誤（2026-10-09，scratch 副本實測）**：導師說「`setHeader` 搬進 finally，302 會紅」。學習者回報「沒有測試報錯」，
  實測三個測試**全綠**。原因：spring-web 6.2.16 `ServletServerHttpResponse.flush()`（`:102-107`）只 `writeHeaders()`，
  **寫過 body 才 `flushBuffer()`**。`HttpEntityMethodProcessor:265` 的 "headers are flushed" 指寫進 servlet response 物件，不是送上網路。

  | 回應 | 有 body？ | 在 chain 裡 commit？ | `setHeader` 放 finally |
  |---|---|---|---|
  | 302 redirect（`ResponseEntity<Void>`） | 沒有 | 不會 | 照樣送得出去 |
  | 401（entry point 只 `setStatus`） | 沒有 | 不會 | 照樣送得出去 |
  | **404 JSON（`GlobalExceptionHandler`）** | **有** | **會** | **被 Tomcat 默默丟掉**（實測 `header=null`） |

  → 帶 body 的案例是唯一守得住「setHeader 在 chain 之前」的測試。紅燈實驗連導師的錯誤推論一起抓出來了。
- **mock 還是真物件**：導師原本建議 `JwtAuthenticationFilterTest` mock `JwtTokenProvider` 並 stub `null`。學習者改用**真的 provider**，比較好：
  - provider 便宜、結果固定、沒有 I/O，不需要 mock。
  - 舊 token 是**真的舊格式**，不是「假裝回 null」的 stub。
  - 避開 Mockito 地雷：mockito-core 5.17.0 未 stub 的方法若回傳**包裝型別**，回 `0L`／`0`／`false`，不是 `null`
    （`ReturnsEmptyValues:107-108` → `Primitives:81`）。mock 掉的話，舊 token 會被測成 `userId = 0`，null 分支根本沒執行。

    | 回傳型別 | Mockito 未 stub 時的預設值 |
    |---|---|
    | `Optional` | `empty()` |
    | 一般物件 | `null` |
    | 包裝型別 | `0` / `false` |

- **觀察點要放對**：
  - filter 測試在 chain **裡面**擷取狀態（`AtomicReference`），斷言的是「下游看到什麼」。在 `doFilter` 結束後斷言，
    哪天有人在這個 filter 加了 remove，測試會因為不相干的原因變紅。
  - decorator 的清空發生在 `task.run()` **之後**的 finally，任務裡看不到；要在**同一條**執行緒的下一個（沒 decorate 的）任務裡讀，
    所以用 `newSingleThreadExecutor`。
  - O 測試用 `readTree` 解析整行，不用 `contains("\"requestId\"")`：一次證明「是合法 JSON」「是頂層欄位」「值等於 response header」。
    OutputCapture 抓得到 Tomcat 執行緒的 log，是因為它替換全域 `System.out`，而 Logback 的 `ConsoleTarget`（`:31-34`）每次寫入都經過 `System.out`。

**實際應用**

```java
// 📍 Where: src/test/.../infrastructure/config/AsyncConfigTest.java（commit 30fce2d）
// 🎯 Why: 驗 decorator 跑完會清空 worker 的 MDC
// ⚠️ What to notice: 觀察點是「同一條執行緒的下一個任務」，不是任務本身

@Test
void decorate_shouldClearMdcAfterRun() throws ExecutionException, InterruptedException, TimeoutException {
    MDC.put("requestId", "123"); // 讓worker上有資料可以清除

    worker.submit(decorator.decorate(() -> {})).get(5, TimeUnit.SECONDS);
    Map<String, String> leftover = worker.submit(MDC::getCopyOfContextMap).get(5, TimeUnit.SECONDS);

    assertThat(leftover).isNullOrEmpty();
}
```

```java
// 📍 Where: src/test/.../integration/StructuredLoggingIntegrationTest.java（commit da4ee86）
// 🎯 Why: 驗預設 profile 的 log 是 JSON，requestId 與 cacheKey 是頂層欄位
// ⚠️ What to notice: annotation 與 RequestIdHeaderIntegrationTest 相同 → 重用同一個快取的 Spring context

String cacheKey = "url:v2:" + shortCode; // 刻意寫死：順便釘住 cache key 的格式
redis.opsForValue().set(cacheKey, "not-json"); // 故意放壞掉的值，觸發 WARN

ResponseEntity<Void> response =
        restTemplate.withRedirects(Redirects.DONT_FOLLOW).getForEntity("/" + shortCode, Void.class);

String line = output.getOut().lines()
        .filter(l -> l.contains("Unreadable cache value"))
        .findFirst()
        .orElseThrow();
JsonNode warn = new ObjectMapper().readTree(line); // 不是 JSON 會直接丟例外

assertThat(warn.path("requestId").asText()).isEqualTo(response.getHeaders().getFirst("X-Request-ID"));
assertThat(warn.path("cacheKey").asText()).isEqualTo(cacheKey);
```

`RANDOM_PORT` 測試的幾個細節：

- 必須 `extends IntegrationTestBase`，否則沒有 Testcontainers，會去連本機 5432，錯誤是 `password authentication failed for user "${DB_USER}"`。
- 子類別的 `@SpringBootTest(webEnvironment = RANDOM_PORT)` 覆蓋 base 的設定，多建一個 Spring context（慢幾秒）；容器是 static，不會重開。
- `withRedirects(Redirects.DONT_FOLLOW)` 是 Boot 3.5.0 新增的 API（`TestRestTemplate:986`）；先斷言 status 是 302，測試 client 自己跟著轉址時會立刻知道。
- 4xx 不會丟例外：TestRestTemplate 內建 `NoOpResponseErrorHandler`。

**紅燈實驗一覽**

| 改動 | 預期 | 結果 |
|---|---|---|
| `setHeader` 搬進 try（chain 前或後） | 導師預測 302 紅 | **全綠**（學習者如實回報 → 揭露導師錯誤） |
| `setHeader` 搬到 finally，加帶 body 的 404 案例 | 只有 404 案例紅 | scratch 實測 `header=null` 🔴 |
| 拿掉 `if (userId != null)` | 舊 token 案例 NPE | 學習者實測：`JwtAuthenticationFilter.java:42` NPE 🔴 |
| decorator 拿掉 `MDC.clear()` | 清空測試紅 | scratch 實測 🔴 |
| `RedisCacheService` 還沒加 `addKeyValue` | 只有 `cacheKey` 斷言紅 | scratch 實測 `expected "url:v2:b" but was ""` 🔴（紅在對的地方：`level`、`requestId` 都過） |
| 快照搬進內層 lambda | `AsyncConfigTest` 的快照測試紅（worker 讀到自己的 MDC = `null`）；接線測試走同一個 decorator，也會紅 | 學習者回報已完成（2026-10-09，未附輸出） |
| 拿掉 `mdcTaskDecorator()` 的 `@Bean` | **只有** `AsyncExecutorConfigIntegrationTest` 的 MDC 測試紅；`AsyncConfigTest` 直接 `new AsyncConfig()`，照樣綠 | 學習者回報已完成（2026-10-09，未附輸出） |
| `application.yaml` 改成 `console: ""` | `StructuredLoggingIntegrationTest` 的 `readTree` 解析失敗（那行不是 JSON） | 學習者回報已完成（2026-10-09，未附輸出） |

**設計權衡**

| 優點 | 缺點 |
|------|------|
| U 快、精準，能造出例外、舊 token 這類邊界情況 | U 證明不了接線（`@Bean`、filter 順序、Boot 自動套用） |
| T、O 驗的是真實容器與真實輸出 | 慢；多一個 Spring context |
| 真物件取代 mock，避開預設值地雷 | provider 壞掉時，filter 測試也跟著紅（`JwtTokenProviderTest` 會更精準地指出問題） |

**常見誤解**
- ❌ 誤解：MockMvc 測過 header 就代表 client 收得到。
- ✅ 正解：MockMvc 的 response 不模擬 commit；而且就算用真 Tomcat，也要有**會在 chain 內 commit** 的案例（帶 body），測試才守得住。
- ❌ 誤解：`when(...)` 可以拿來讓真物件回傳指定值。
- ✅ 正解：`when` 只能用在 mock 上（`MissingMethodInvocationException`）；而且被測對象本身被 stub，等於在測自己寫的 stub。

**一句話記憶法**
> 先問「bug 存在時，這個測試會不會紅」；答不出來，就去做紅燈實驗。

---

## 10. 實作與驗收

| commit | 內容 |
|---|---|
| `b31fdb8` feat(logging) | 預設 `console: logstash`；新增 `application-dev.yaml`（`console: ""`、Hibernate SQL／bind logger 搬入、TODO 改寫成說明） |
| `e514adf` feat(logging) | `RequestIdFilter`；`RequestIdFilterTest`（2 案例）；`RequestIdHeaderIntegrationTest`（302／401／帶 body 的 404） |
| `b4a23b5` feat(security) | `userId` claim（`JwtTokenProvider`、`AuthController`）；`JwtAuthenticationFilter` 放 MDC；`JwtTokenProviderTest`（2）、`JwtAuthenticationFilterTest`（3） |
| `9bd2f5b` feat(logging) | dev 的 `logging.pattern.correlation` |
| `30fce2d` feat(async) | `mdcTaskDecorator`；`AsyncConfigTest`（2）；`AsyncExecutorConfigIntegrationTest` 新增接線測試 |
| `da4ee86` feat(logging) | `RedisCacheService` 的 `addKeyValue("cacheKey")`；`StructuredLoggingIntegrationTest` |

- `./gradlew check` 通過：81 個測試全綠、`spotlessCheck`、JaCoCo 行 85.7%（分支 68.4%）。`RequestIdFilter`、`JwtAuthenticationFilter`、
  `JwtTokenProvider` 沒有任何一行漏測。
- 六個 commit 由導師應學習者要求代為 commit，在臨時 worktree 逐一 `compileTestJava` 確認各自可編譯。
  `application-dev.yaml` 拆在兩個 commit：correlation pattern 等 `userId` 存在後才加入。
- 註解：學習者要求導師替新增的測試加 class 與方法 Javadoc（只加註解、修正一個 import，以 `check` 驗證）。
- 手動驗證（`bootRun` 帶 `dev`、`curl -i` 看 `X-Request-ID`、`task-N` 執行緒帶同一個 id）：學習者已完成（2026-10-09 回報）。
- PR #4（`dev → main`，7 個 commit）由導師應學習者要求建立；手動驗證完成後同步更新 PR 描述的 Testing 段。

**課中答錯並已修正的點（quiz-me 素材）**

- 暖身 Q1：把「全專案時區一致」當主因（主因是契約：client 拿到 `"Z"`，且要與 SQL `AT TIME ZONE 'UTC'` 一致）。
  Q2 後半題沒答：加了 regex，不符格式的 code → `NoResourceFoundException` → catch-all → **500**（P4-03）。
- 主題 2：不知道 Spring 本身就用 SLF4J＋Logback，以為要「替代」。漏答「PII logger 現在搬還是等 P4-02」。
- 主題 3：答不出 MDC 存在哪、殘留值的後果（知道「跟執行緒有關、開新 thread 就沒有」）。
- 主題 4：`requestId` 放「通過驗證和 RateLimit 之後」；order 寫 `-200`（魔術數字）；漏答套件位置。
- 主題 5：舊 token「只能用 redirect」的原因說成權限（實為 NPE → 500）；處理方式「離峰升級＋強制全部重新登入」。
  清理所有權那題要求直接給答案。「自己痊癒的 bug 什麼時候發生、能否重現」跳過。
- 主題 6：**rejection handler 的 WARN 沒有 MDC**（實際有：在呼叫端執行緒——P3-01 查過的事實沒留住）。
- 主題 7：測試方式 M、M、U、T、T（正解 U、T、U、U、O）。
- 實作：
  - `RequestIdHeaderIntegrationTest` 沒繼承 `IntegrationTestBase`（`${DB_USER}` 錯誤）；路徑 `/api/url/` 少一個 `s`
    （`anyRequest().authenticated()` 讓它照樣回 401，**測試綠但沒經過 stats 路由**）；401 測試多建一個用不到的短網址。
  - `JwtTokenProviderTest` 對真物件呼叫 `when()` → `MissingMethodInvocationException`。
  - `AsyncConfigTest` 清空測試在任務**裡面**觀察，`seen` 必為 `"123"`，`isNull()` 必紅；`changed-after-submit` 與其註解從前一個測試複製過來。
  - `AsyncExecutorConfigIntegrationTest` 漏了 `MDC.put`：測試會紅，但紅的原因（`null ≠ "abc"`）跟 decorator 無關。
  - `RequestIdFilterTest` 案例 ③ 用 try/catch 吞例外：filter 吞掉例外時（500 變空白 200）測試照綠 → 改 `assertThatThrownBy`。
  - **`org.testcontainers.shaded.com.fasterxml.jackson` import（第二次；P3-01 是 Awaitility）**。測試照樣綠，所以更難發現。
  - `application-dev.yaml` 的 `correlation:` 沒有值（YAML 讀成 null）。
  - **`AM` 再次發生**：7 個檔案的 index 是 IDE 自動 stage 的空殼。
- 導師的錯誤與修正：「setHeader 放 finally，302 會紅」（實為不會，見 §9）；建議 filter 測試 mock provider（真物件較好）；
  建議 message 改固定字串（dev 看不到 key-value，改為兩邊都留）；「這個 context 會被其他整合測試共用」（不精確：
  汙染後續測試的是 JUnit 測試執行緒上的 ThreadLocal，不是 Spring context）。

**亮點**

- 主動帶入 ELK、Loki 與碩論跨機器追 `requestId` 的經驗，自己提出「cache key 要開一個欄位」。
- 選 (c)「預設 JSON」的理由正確（忘了設定時不影響 log 收集）。
- 正確推出「只加 `@Component` 會排在 security chain 後面」，並預見 ArchUnit 規則衝突。
- 排除 b1 的理由（每個 request 查 DB）正確；外層／內層 lambda 的結論正確。
- **自己選用真的 `JwtTokenProvider` 測 filter**，比導師的建議好，也避開了 Mockito 包裝型別地雷。
- 紅燈實驗如實回報「沒有測試報錯」，因此揭露了導師的錯誤預測；null 檢查實驗貼出了 NPE 的 stack trace。
- 主動要求替測試補 Javadoc，留給日後的自己看。

---

## 11. 主題關聯圖

```
  P2.5-02 設定靜默失效      P2.5-03 不信任 X-Forwarded-For      P3-01 加欄位＋安全預設 ≠ breaking
            │                         │                                  │
            ▼                         ▼                                  ▼
  §3 預設 JSON、dev 退回      §5 不信任 client 的 X-Request-Id      §6 舊 token 缺 userId → fail open
     PII logger 進 dev            自己產生 UUID（P4 Nginx → 信任 proxy）   （對比 P3-02 isOwnedBy fail closed）
            │                         │                                  │
            ▼                         ▼                                  ▼
  §2 Boot 內建 logstash ──► §1 信封自動、信紙裡的值要 addKeyValue（cacheKey）
            │
            ▼
  §4 MDC = ThreadLocal ──► 殘留 = 錯誤歸屬 ──► §7 最外層 finally clear()（靠結構）
            │                                        │
            ├──────────► §5 RequestIdFilter（HIGHEST_PRECEDENCE，setHeader 在 chain 前）
            │                                        │
            ├──────────► §6 JwtAuthenticationFilter 之後才有 userId（只 put）
            │
            └──────────► §8 跨執行緒就斷 ──► TaskDecorator（submit 時拍快照；Boot 只套用唯一的 bean）
                                                     │
                                                     ▼
                         §9 每一項都可能靜默失效 → 選看得到行為的最便宜測試 → 紅燈實驗驗證測試本身
                                                     │
        ┌──────────────────────────┬─────────────────┴────────────┬──────────────────────────┐
        ▼                          ▼                              ▼                          ▼
  P3-05 actuator/metrics     P4 Nginx：X-Request-Id       P4-02 Docker：stdout JSON    P4-03 錯誤格式統一
  （丟棄計數 → Micrometer；   改信任 $request_id           交給 Filebeat／Promtail       （錯誤回應可帶 requestId）
   traceId 與 requestId）     （與 forward-headers 同時）
```

---

## 12. 建議的下一步

### 1. 收尾

1. ✅ 文件 commit（`5badab7`）、手動驗證、push `dev`、建立 PR #4 都已完成。
2. 等 CI 的 `test` 通過後合併 PR #4，照慣例用 **merge commit**。
3. ✅ §9 表中 Step 4／5 的三個紅燈實驗（快照搬內層、拿掉 `@Bean`、`console: ""`）已完成。

### 2. 實作（下一個 P-task）

**P3-05**：開放 `/actuator/health` 與 `/actuator/metrics`。開工前想好：
- `/actuator/**` 要不要 permitAll？`health` 和 `metrics` 的暴露程度應該一樣嗎？（P2.5-01 的路由與安全邊界）
- P3-01 的「丟棄計數」現在是 `AsyncConfig` 裡的 `AtomicLong`，只出現在取樣的 WARN 裡。改成 Micrometer `Counter` 之後，
  「丟了多少筆」是該看 log 還是看 metric？兩者的分工是什麼？
- actuator 的請求也會經過 `RequestIdFilter`。健康檢查每幾秒打一次，會不會淹沒 log？

### 3. 待決定（未登記為任務）

| 項目 | 說明 |
|---|---|
| `X-Request-Id` 升級 (c) | P4 加 Nginx 時改成信任 `$request_id`，與 `forward-headers-strategy` 同一時機（PROJECT-NOTES 已記） |
| 401／429 沒有 log | 現在只有 header 帶 id；要不要替 429 加一行 WARN（注意被濫用時的 log 量） |
| token 解析三次 | validate、email、userId 各一次 HMAC；可改成「解析一次、回傳小 record」 |
| 其他 log 的欄位化 | 目前只有 `cacheKey`；新寫的 log 要查的值都用 `addKeyValue` |
| 沿用 P3-02／P3-03 的待辦 | `MockitoExtension`（strict stubs）、`resolveForRedirect`＋`RedirectTarget`、`now()` 改 `Clock`、`?tz=` |

### 4. 閱讀

- Spring Boot Reference：*Logging → Structured Logging*（`logstash`／`ecs`／`gelf`、`logging.structured.json.*` 的欄位客製）
- SLF4J Manual：*Fluent Logging API*（`atWarn()`、`addKeyValue`、`setCause`）
- Logback Manual：*Chapter 8: Mapped Diagnostic Context*（特別是 thread pool 與 MDC 的段落）
- Grafana Loki：*Label best practices*（為什麼高基數值不能當 label）
- W3C *Trace Context*（`traceparent` header）：跨服務追蹤的標準做法，對照本課的 `X-Request-Id`

### 5. 思考

> 這堂課的 `requestId` 是自己產生的，P4 加 Nginx 後改信任 `$request_id`。如果之後再加上 OpenTelemetry／Micrometer Tracing，
> 它會在 MDC 放 `traceId`、`spanId`，而且 Boot 會替它設定 `logging.pattern.correlation`（Boot 3.2 起的行為；
> 專案還沒有 actuator 依賴，導師未在原始碼查證）。到時候 `requestId` 和 `traceId` 是同一個東西嗎？
> 兩個都留，還是只留一個？如果只留一個，`X-Request-ID` header 這個已經回給 client 的契約要怎麼處理？

---

*此筆記由 Backend Tutor（Socratic Teaching Session）生成。*
