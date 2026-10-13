# 📚 學習筆記：Actuator health 與 metrics：讓系統的狀態看得見，而且只給該看的人看

> **學習日期：** 2026-10-09 – 2026-10-13
> **涵蓋主題：** P3-05（開放 `/actuator/health`、`/actuator/metrics`）、liveness／readiness／health 的語意分工、
> 依賴失效的兩種形狀（快速失敗 vs 黑洞）、actuator 的暴露與保護（獨立 management port、`EndpointRequest`、巧合放行）、
> Counter 與 Gauge、`FunctionCounter`＋`MeterBinder`、tag 基數、log／metrics／DB 的分工、actuator 的整合測試、
> 「health 會說謊」的實測
> **學習者程度：** Intermediate（用過 Prometheus＋Grafana，PromQL 已生疏；沒寫過 probe，也沒處理過 actuator 的權限）。
> metrics 段落應學習者要求降低深度
>
> **驗證環境：** Java 21 / Spring Boot 3.5.11 / Spring Security 6.5.8 / Micrometer 1.15.9 / spring-data-redis 3.5.9 /
> Lettuce 6.6.0 / reactor-core 3.7.16 / Tomcat 10.1.52。文中的原始碼行號都由導師在專案 Gradle cache 的 sources jar 查證；
> Redis stop／pause 的行為用 JFR 錄例外確認。
>
> **成果：** commits `1b0cced`、`043cc48`、`e32bee7`；`./gradlew check` 通過：89 個測試全綠（P3-04 結束時 81）、
> `spotlessCheck`、JaCoCo 行覆蓋率 86.7%（分支 69.7%）

---

## 目錄
1. [health 的三種問題：活著嗎、能接客嗎、哪裡壞了](#1-health-的三種問題活著嗎能接客嗎哪裡壞了)
2. [依賴失效的兩種形狀：快速失敗 vs 黑洞](#2-依賴失效的兩種形狀快速失敗-vs-黑洞)
3. [暴露與保護：獨立的 management port](#3-暴露與保護獨立的-management-port)
4. [字串規則不分 port：巧合放行](#4-字串規則不分-port巧合放行)
5. [metrics：里程表與油表](#5-metrics里程表與油表)
6. [測試：只有真的 server 才測得到](#6-測試只有真的-server-才測得到)
7. [手動驗證：health 會說謊](#7-手動驗證health-會說謊)
8. [實作與驗收](#8-實作與驗收)
9. [主題關聯圖](#9-主題關聯圖)
10. [建議的下一步](#10-建議的下一步)

---

## 1. health 的三種問題：活著嗎、能接客嗎、哪裡壞了

---

**核心概念**
平台（Docker、Kubernetes、load balancer）問應用程式兩個問題：「你還活著嗎？」和「你現在能接客嗎？」。
答案要能直接轉成動作：不活 → 重啟；不能接客 → 暫時不分流量給你。「哪個依賴壞了」是第三個問題，要問的是人，不是平台。

**運作原理**

| 端點 | 問題 | 失敗時平台做什麼 | 本專案放了什麼 |
|---|---|---|---|
| liveness（`/livez`） | 程式本身卡死了嗎？ | **重啟** | 只有 `livenessState` |
| readiness（`/readyz`） | 現在能處理請求嗎？ | **移出 load balancer** | 只有 `readinessState` |
| `/actuator/health`（8081） | 每個依賴的狀態？ | 不做事，給人和告警看 | db、redis、diskSpace、ping、ssl… |

- **DB、Redis 都不放進 probe。** 學習者第一個反應是「會因為連不上而不斷重啟 container？」，這正是重點：
  - 放進 liveness：Redis 掛了 → 重啟 → 重啟修不好 Redis → 一直重啟，queue 裡的點擊也跟著丟光。
  - 放進 readiness：所有 instance 共用同一個 Redis，會**同時** not ready → 「cache 命中仍可 302」的部分服務變成零服務。
  - 學習者自己看出 DB 掛了時熱門 URL 還在 cache 裡、還能轉址，只是不確定要不要放 readiness。答案：不放。
- Boot 預設的 probe group 也只有這兩個 state（`AvailabilityProbesHealthEndpointGroups:66-67`）。
  probe group 只在 Kubernetes 上，或設了 `management.endpoint.health.probes.enabled=true` 時才會出現（`AvailabilityProbesAutoConfiguration:73-97`）。
- docker compose 的 healthcheck 只會把 container 標成 unhealthy，**不會重啟**它。重啟是 Kubernetes liveness 的行為。

**實際應用**
```yaml
# 📍 Where: backend/src/main/resources/application.yaml（commit 1b0cced）
# 🎯 Why: 不在 K8s 上，要手動打開 probe group，並把它們掛回主 port
# ⚠️ What to notice: show-details 只影響 8081 的 /actuator/health；自動建立的 probe group 寫死不顯示細節
management:
  endpoint:
    health:
      show-details: always
      probes:
        enabled: true             # 產生 liveness / readiness 兩個 group
        add-additional-paths: true  # 把它們掛到主 port 的 /livez、/readyz
```

- `/readyz` 在公開的 8080 上，但不會洩漏細節：自動建立的 probe group 寫死不顯示 components（`AvailabilityProbesHealthEndpointGroup:52-58`）。
  Step 5 的測試 a 把這件事釘住（`doesNotContain("components")`）。
- 8081 的 health 多了一個沒預測到的 `ssl`：Boot 3.4 起預設啟用的 indicator，檢查 SSL bundle 憑證是否過期。專案沒有 bundle，所以清單是空的。

**設計權衡**

| 優點 | 缺點 |
|---|---|
| 平台只看「重啟能不能修好」「分流量有沒有用」的訊號，不會因外部依賴誤殺 | 依賴壞了平台不知道，必須另外靠 `/actuator/health`＋告警通知人 |
| 部分服務（cache 命中）在依賴故障時仍然可用 | Redis 掛掉時 readiness 仍是 UP，流量照樣進來、照樣 500（B-08 才會降級） |

**常見誤解**
- ❌ 誤解：health 越完整越好，所有依賴都該放進 readiness。
- ✅ 正解：probe 的答案會被轉成動作。共用依賴放進去，壞一個 Redis 就會讓整個叢集一起下線或一起重啟。

**一句話記憶法**
> probe 是問平台「該不該動手」，health 是問人「哪裡壞了」——重啟修不好的東西，不要放進 probe。

---

## 2. 依賴失效的兩種形狀：快速失敗 vs 黑洞

---

**核心概念**
外部依賴壞掉有兩種樣子：一種是「馬上說不行」（連線被拒），一種是「永遠不回答」（卡住）。後者比前者危險得多，而唯一的防線是 timeout。

**運作原理**
- 打電話的類比：stop 是「您撥的號碼是空號」，馬上知道；pause 是電話接通了，對方一直不出聲，只能等到你決定掛斷。
- 實測（Redis 沒有任何例外處理，`RedisCacheService.get`／`set` 都直接把例外往上丟）：

| 操作 | redirect 的結果 | 機制 |
|---|---|---|
| `docker compose stop redis` | **500，0.36 秒**（server 端約 4 ms） | 連線被拒 → Lettuce 設 `connectionError`（`DefaultEndpoint:537-539`），之後的指令直接失敗（`:340-345`），重連成功才清掉（`:454`） |
| `docker compose pause redis` | **500，60.0 秒** | TCP 連線還在、沒人回應 → 等 command timeout，預設 60 秒（spring-data-redis `LettuceClientConfiguration:186`、Lettuce `RedisURI:223`） |

- 三種轉換後的例外都是 `DataAccessException` 的子類別（`LettuceExceptionConverter:52-72`）：
  `RedisConnectionFailureException`、`QueryTimeoutException`、`RedisSystemException`。
  Step 6 pause 時 8081 health 回報的正是 `QueryTimeoutException: Redis command timed out`。
- 導師用 JFR 錄例外確認（不改程式碼）：

```bash
# 預設設定沒有開例外事件，要先複製一份把它打開
cp $JAVA_HOME/lib/jfr/default.jfc /tmp/exc.jfc
# 把 jdk.JavaExceptionThrow 那段的 control="enable-exceptions">false 改成 true
jcmd <pid> JFR.start settings=/tmp/exc.jfc filename=/tmp/r.jfr
# ...重現問題...
jcmd <pid> JFR.dump filename=/tmp/r.jfr
jfr print --events jdk.JavaExceptionThrow /tmp/r.jfr
```

**實際應用**
修法登記為 **Backlog B-08**（學習者決定，P3-05 之後做），不在本課修：
- `RedisCacheService.get`／`set` catch `DataAccessException`，降級改讀 DB；DB 讀成功後 `set` 失敗也不能回 500（`UrlService.findAndCache:117`）。
- `spring.data.redis.timeout` 設短。**只 catch 不設 timeout，結果會從「60 秒後 500」變成「60 秒後 302」**，一樣卡住執行緒。
- log 用 counter＋取樣，不能每個請求一行；`toJson` 的 `IllegalStateException`（程式錯誤）維持 fail fast。
- 測試要用 pause 的 Testcontainers Redis，stop 測不到黑洞。

**設計權衡**

| 降級（B-08 之後） | 維持 fail fast（現在） |
|---|---|
| Redis 掛了，redirect 照樣能用 | 實作簡單，錯誤馬上被看見 |
| 所有流量改打 DB，DB 壓力暴增；log 可能洪水 | Redis 只是 cache，卻成了硬依賴：它一壞整個 redirect 就壞 |

**常見誤解**
- ❌ 誤解：依賴掛了就是連不上，程式會馬上收到錯誤。
- ✅ 正解：「連不上」會馬上失敗，「卡住」才是真正危險的情況。沒有 timeout，一個卡住的依賴會把所有執行緒一起拖住（§7 的實驗）。
- ❌ 誤解（學習者首答，方向對但不完整）：「降級成讀 DB、DB 也掛就 500」就夠了。
- ✅ 正解：還要短 timeout，而且 `set` 也要降級。

**一句話記憶法**
> 空號比不出聲好——快速失敗只是錯誤，黑洞會吃掉你所有的執行緒；timeout 是黑洞唯一的防線。

---

## 3. 暴露與保護：獨立的 management port

---

**核心概念**
actuator 的資訊是給維運看的：DB 種類、Redis 版本、磁碟路徑、每條路由的流量。它不該出現在公開的 port 上。本課的做法是把它整個搬到另一個 port（8081），靠網路隔離保護。

**運作原理**
- 學習者第一個想法是「白名單」（方向對）或「讓 Prometheus 的 JWT 久一點」。後者不行：
  - JWT 發出後撤不回來，長效 token 外洩就是長期外洩。
  - 註冊是公開的，`authenticated()` 擋不住陌生人。任何人註冊一個帳號，就能看所有 metrics。
- 兩種做法：

| | A：獨立 port、網路隔離（**本課採用**） | B：同 port＋Basic auth＋角色 |
|---|---|---|
| 做法 | `management.server.port: 8081`，不對外開放 | 第二條 `SecurityFilterChain`（`@Order(1)`、`securityMatcher(EndpointRequest.toAnyEndpoint())`、`httpBasic`、`hasRole("ACTUATOR")`），帳密來自環境變數 |
| 前提 | 8081 只在內網可達 | 帳密管理、Prometheus 設 `basic_auth` |
| 何時升級 | — | 8081 必須跨越不可信網路，或內網有其他團隊／服務共用 |

- A 可以直接疊加成 B，不用推翻：port 不變，再加一層認證。
- 查證過的預設值（Boot 3.5.11）：
  - web 預設只暴露 `health`（`EndpointExposure:35`）；`show-details` 預設 `never`（`HealthEndpointProperties:41`）。
  - discovery 頁 `/actuator` 預設開啟（`WebEndpointProperties:119`）。學習者曾把 discovery 多出 `metrics` 連結誤認為 `show-details` 的效果，那其實是 `exposure.include`。
  - actuator 的 handler mapping 是 `order -100`，先於一般 controller（`AbstractWebMvcEndpointHandlerMapping:139`）。
  - 獨立 port 仍然走主 context 的 `springSecurityFilterChain`：子 context 直接跟父 context 拿（`ServletManagementChildContextConfiguration:111-118`）。
  - 其他 filter **不會**帶到 8081：子 context 找 filter 時不看父 context（spring-boot `ServletContextInitializerBeans:226`，
    `getBeanNamesForType` 不含 ancestors），所以 Boot 才要特地橋接 security chain。因此 8081 上沒有 `RequestIdFilter`，
    也沒有 `http.server.requests` 的量測（Step 6 實測：`uri` tag 裡沒有任何 `/actuator/...`）。

**實際應用**
```yaml
# 📍 Where: backend/src/main/resources/application.yaml（commit 1b0cced）
# 🎯 Why: actuator 全部搬到內網的 8081，而且只開兩個 endpoint
# ⚠️ What to notice: P4-02 寫 compose 時，8081 絕不能出現在 ports:
management:
  server:
    port: 8081
  endpoints:
    web:
      exposure:
        include: health, metrics  # 白名單；env、heapdump 永不開
```

```java
// 📍 Where: infrastructure/security/SecurityConfig.java（commit 1b0cced）
// 🎯 Why: 8081 的 endpoint 和 8080 的 probe 都不需要 token
// ⚠️ What to notice: 用 EndpointRequest，不寫死 "/actuator/**"——它分得出請求從哪個 port 進來，路徑也跟著設定走
auth -> auth.requestMatchers(EndpointRequest.toAnyEndpoint())          // 只在 8081 匹配
        .permitAll()
        .requestMatchers(EndpointRequest.toAdditionalPaths(WebServerNamespace.SERVER, "health")) // 只在 8080 匹配 /livez、/readyz
        .permitAll()
        .requestMatchers(HttpMethod.GET, "/{shortCode:" + shortCodePattern + "}")
        .permitAll()
        // ...
```

- `toAnyEndpoint()`：management port 不同時，只匹配從 management 子 context 進來的請求（`EndpointRequest:180-182`），8080 上永遠不匹配。
  它也包含 discovery 頁（`new EndpointRequestMatcher(true)`，`:79-80`）。
- `toAdditionalPaths(SERVER, "health")`：從 `PathMappedEndpoints` 讀出真正的 additional paths，只在 SERVER namespace（8080）生效（`:454-455`）。
- `@WebMvcTest` 這類沒有 actuator bean 的 slice 測試不會壞：找不到 bean 時 matcher 退化成什麼都不匹配（`:209-214`）。
- `UrlService.RESERVED` 加上 `livez`、`readyz`：actuator mapping 是 order -100，使用者若建立 alias `readyz`，建立會成功，
  但 `/readyz` 永遠由 probe 回答，使用者拿到一條死連結。產生出來的短碼撞到保留字時，原本的 while 迴圈已經會跳過。

**設計權衡**

| 優點 | 缺點 |
|---|---|
| 沒有帳密要管；8080 上完全沒有 actuator | 安全性全靠網路設定：哪天 8081 被誤開到外網，就全部公開 |
| `show-details: always` 可以放心開，維運一眼看到細節 | 8081 是另一個 Tomcat，它的回應**不代表** 8080 的狀況（§7） |

**常見誤解**
- ❌ 誤解：所有請求都 `authenticated()` 就安全了。
- ✅ 正解：註冊公開的系統裡，「有登入」不等於「有權限」。維運資料要靠網路隔離或專屬角色保護。

**一句話記憶法**
> actuator 是員工通道：不是在大門口查證件，而是根本不讓它開在大門口。

---

## 4. 字串規則不分 port：巧合放行

---

**核心概念**
一條規則「剛好」讓某個請求通過，不代表它是為這個請求寫的。巧合放行的危險在於：它讓真正的規則看起來可有可無，測試也測不出真正的規則還在不在。

**運作原理**
- redirect 的放行規則是 `GET /{shortCode:[a-zA-Z0-9_-]+}`，任何**一段路徑**都會匹配：`/actuator`、`/livez`、`/readyz` 全被它放行。
- 它是字串規則，**不分 port**，所以在 8081 上也有效。這次課中三個「沒預測到」的結果都來自這裡：

| 請求 | 結果 | 原因 |
|---|---|---|
| 8080 `/actuator`（Step 2） | 404 | 被 redirect 規則放行 → `RedirectController` 把 `actuator` 當短碼查 → 找不到 |
| 8080 `/actuator/metrics` 帶 token、未暴露（Step 1） | **500**（導師預測 404） | 沒有 handler → `NoResourceFoundException` → catch-all 壓成 500（P4-03 地雷） |
| 8081 `/foo` 不帶 token（Step 3） | **500**（導師心中預測 401） | redirect 規則在 8081 也放行一段路徑 → 子 context 沒有 handler → 主 context 的 `GlobalExceptionHandler` 也管到 8081 → 500。對照：`/foo/bar` → 401 |

- 8081 `/foo` 的 500 不修：8081 除了已暴露的 endpoint 沒有東西可以給，不會外洩資料。記錄為已知行為。
- 主 port 上帶 token 打 actuator 也是 500。測試裡**不能把 500 寫死成正確答案**，要等 P4-03 修好 catch-all。

**實際應用**
怎麼證明放行 `/readyz` 的是新規則，不是巧合？學習者選了 B：

| 做法 | 能證明嗎 |
|---|---|
| A：刪掉新規則，看測試會不會紅 | 單獨用不行：巧合還在，刪掉照樣綠 |
| **B：測試裡把 `app.short-code.pattern` 覆寫成 `[0-9]+`**，讓巧合不可能發生 | ✅ 能。之後再用 A 確認測試真的會紅 |

> B 讓測試「有能力」失敗，A 確認它「真的會」失敗。

**設計權衡**

| 優點 | 缺點 |
|---|---|
| 覆寫一個屬性就關掉巧合，不用改 production code | 這個測試類別多啟動一個 Spring context（設定不同，不能共用快取） |
| 主規則被刪掉時測試一定會紅 | 這行覆寫看起來很奇怪，沒有註解很可能被「順手清掉」 |

**常見誤解**
- ❌ 誤解：測試綠了，就代表我寫的規則有效。
- ✅ 正解：要看過它紅。測試綠可能是別的東西在撐著，Step 5 的實驗 3（刪規則＋拿掉覆寫）就是又變綠。

**一句話記憶法**
> 門沒鎖不代表鑰匙有用——先把旁邊那扇剛好開著的門關上，再試你的鑰匙。

---

## 5. metrics：里程表與油表

---

**核心概念**
metrics 回答「系統整體現在怎麼樣」：一組數字，固定時間被收集一次。它不記錄個別請求，那是 log 的工作。

**運作原理**
- **Counter 是里程表**：只會往上加。絕對值沒有意義，要看「一段時間內增加了多少」（PromQL 的 `increase(x[5m]) > 0`）。
- **Gauge 是油表**：直接讀現在的值，會上下變動。
- Boot 自動綁好 executor 的 `executor.queued`、`executor.queue.remaining`、`executor.active`
  （`TaskExecutorMetricsAutoConfiguration:62-63`、Micrometer `ExecutorServiceMetrics:381-419`），但**沒有被拒絕的任務數**，所以要自己補。
- 學習者選 B：保留 `AtomicLong`，用 `FunctionCounter` 讀它。
  - `incrementAndGet` 一步完成遞增和取值，也只有一個真實來源。
  - A（`Counter.increment()` 後再 `count()`）是兩步，取樣 log 會漏印。
- ⚠️ `FunctionCounter` 對被讀的物件只持有 **WeakReference**。物件被回收後，計數**靜默停在最後的值**，不會報錯
  （Micrometer `CumulativeFunctionCounter:27,35,40-41`）。`rejectedCount` 是 singleton bean 的欄位，所以安全。
- **tag 基數**：每一種 tag 組合是一條獨立的時間序列，而且會一直留在 registry 裡。學習者答對：
  「高基數會讓 metrics 爆掉，每個 URL 的點擊數已經在 `click_events` 裡了」。
  Step 6 實測 `http.server.requests` 的 `uri` tag：值是路由樣式 `/{shortCode:[a-zA-Z0-9_-]+}`，**不是**真的短碼。
  不管有多少短碼，都只有一條序列。Boot 另外有 `max-uri-tags: 100` 防護（`MetricsProperties:141`）。

**實際應用**
```java
// 📍 Where: infrastructure/config/AsyncConfig.java（commit 043cc48）
// 🎯 Why: 把 P3-01 的「丟棄計數」從只出現在取樣 log，變成可以被監控的數字
// ⚠️ What to notice: 用 MeterBinder bean，Boot 會自動綁到 registry；AsyncConfig 不必認識 MeterRegistry
@Bean
public MeterBinder asyncRejectedTasksMetric() {
    return registry -> FunctionCounter.builder("async.tasks.rejected", rejectedCount, AtomicLong::get)
            .description("@Async tasks dropped because the executor queue was full")
            .register(registry);
}
```

- Boot 會自動把每個 `MeterBinder` bean 綁到 registry 上（`MeterRegistryPostProcessor:54`）。
- 取樣的 WARN 保留：metric 回答「丟了多少、丟得多快」，log 回答「從什麼時候開始丟、當時是哪個 request」（P3-04 的 MDC）。
- 名稱不加 tag（只有一個 executor）。被 Prometheus 抓時會變成 `async_tasks_rejected_total`。

三種工具的分工：

| 問題 | 工具 |
|---|---|
| 這一個請求發生了什麼？ | log（P3-04，`requestId`） |
| 系統整體現在怎麼樣？ | metrics（低基數 tag） |
| 每個實體的業務數字？ | DB（`click_events`，P3-02） |

**設計權衡**

| 優點 | 缺點 |
|---|---|
| `FunctionCounter` 不用改動既有的計數邏輯 | WeakReference 陷阱：物件被回收時靜默失效 |
| metric 很便宜，可以長期保存、畫圖、告警 | 只能回答「多少」，回答不了「是誰」 |

**常見誤解**
- ❌ 誤解：每個 URL 的點擊數也做成 metric，用 tag 區分。
- ✅ 正解：每個 tag 值是一條常駐的序列，短碼數量沒有上限，registry 會被撐爆。每個實體的數字放 DB。

**一句話記憶法**
> 里程表看差值，油表看現值；要知道是哪一台車，去翻行車紀錄（log），不是在儀表板上幫每台車加一根指針。

---

## 6. 測試：只有真的 server 才測得到

---

**核心概念**
actuator 的行為一半在 8081 上，而 8081 只有在真的啟動 web server 時才存在。所以這組測試必須用 `RANDOM_PORT`，不能用 MockMvc。

**運作原理**
- MockMvc 不開任何 port，直接呼叫主 context 的 `DispatcherServlet`。
- 更根本的原因：MOCK 環境根本不會建立 management 子 context。父 context 不是 `WebServerApplicationContext` 就直接 return
  （`ChildManagementContextInitializer:84-86`）。（這題學習者跳過兩次，導師直接給答案。）
- `RANDOM_PORT` 會把 management port 也改成隨機（spring-boot-test `SpringBootTestRandomPortEnvironmentPostProcessor:51-60`），
  用 `@LocalManagementPort` 取得。
- 兩個 port 相同時，`local.management.port` 是 `local.server.port` 的別名（`ManagementContextAutoConfiguration:86-121`）。
- `@SpringBootTest` 會關掉所有 metrics 匯出，但保留 in-memory 的 `SimpleMeterRegistry`
  （spring-boot-test-autoconfigure `ObservabilityContextCustomizerFactory:64-65`）。

**實際應用**
```java
// 📍 Where: backend/src/test/java/.../integration/ActuatorIntegrationTest.java（commit e32bee7）
// 🎯 Why: 釘住 probe 公開、exposure 白名單、actuator 不在主 port 三件事
// ⚠️ What to notice: 類別層級的 pattern 覆寫是用來關掉巧合放行的（§4）
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT, properties = "app.short-code.pattern=[0-9]+")
public class ActuatorIntegrationTest extends IntegrationTestBase {

    @LocalManagementPort
    int managementPort;

    @Test
    void exposure_shouldBeOnlyHealthAndMetrics() {
        ResponseEntity<String> response = restTemplate.getForEntity(management("/actuator"), String.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);     // 狀態碼放第一行：紅燈訊息才看得懂
        Map<String, Object> links = JsonPath.read(response.getBody(), "$._links");
        assertThat(links).containsOnlyKeys("self", "health", "health-path", "metrics", "metrics-requiredMetricName");
    }
}
```

| 測試 | 斷言 | 守住什麼 |
|---|---|---|
| a | 主 port `/livez`、`/readyz` → 200，body 沒有 `components` | probe 公開，而且不洩漏細節 |
| b | 8081 `/actuator/health` → 200，`$.status` 是 `UP` | 8081 不帶 token 也能用 |
| c | 8081 discovery 的 `_links` 剛好是那 5 個 | exposure 白名單：多加 `env` 就紅 |
| d | 主 port `/actuator/health` → 401 | actuator 不在公開 port |
| `rejectedTask_shouldBeCountedInMetric` | 呼叫真 executor 的 handler，計數 = `before + 1` | customizer 有套用、binder 有綁上、`AtomicLong` 有遞增 |

- **c 用 `containsOnlyKeys`**：`containsKeys("health","metrics")` 在多了 `env` 時照樣通過。白名單測試要防的是「多出來」。
  而且它繞開了 P4-03 的 500：不需要去打一個沒暴露的 endpoint。
- **b 用 JsonPath 讀 `$.status`**：`contains("UP")` 會被某個 component 的 UP 騙過。
- **d 只斷言 401，名稱叫 `shouldNotBePublic`**：401 只證明「不公開」，沒證明「沒提供」。測試名稱不該宣稱它沒證明的事。
- **metric 測試寫在整合測試，不寫單元測試**：真正的風險是接線，`SimpleMeterRegistry` 的單元測試證明不了。
- **`before + 1` 而不是 `isEqualTo(1)`**：學習者答「`before` 不一定是 0」。更完整的原因：Spring 測試會快取 context，
  所有整合測試共用同一個 `AsyncConfig`、同一個 `AtomicLong`。寫死 1 會變成依執行順序決定成敗的 flaky test。

紅燈實驗（學習者全部做過，結果都如預期）：

| # | 暫時的破壞 | 結果 |
|---|---|---|
| 1 | 無 | 全綠 |
| 2 | 刪 `toAdditionalPaths` 規則 | a 紅（401） |
| 3 | 承 2，再拿掉 pattern 覆寫 | a **又綠**：巧合放行 |
| 4 | 刪 `toAnyEndpoint()` 規則 | b、c 紅（401） |
| 5 | 註解掉 `management.server.port` | **只有 d 紅**；b、c 的 port 退回主 port，照樣綠 |
| 4b-d | 拿掉 `MeterBinder` 的 `@Bean` | metric 測試紅（`MeterNotFoundException`） |

**設計權衡**

| 優點 | 缺點 |
|---|---|
| 測的是真的 Tomcat、真的兩個 port、真的 security chain | 比 MockMvc 慢；pattern 覆寫多一個 context |
| 每條測試都看過它紅 | 401 只證明不公開；「主 port 沒有 actuator」要等 P4-03 才能精確斷言 |

**常見誤解**
- ❌ 誤解：`containsKeys` 和 `containsOnlyKeys` 差不多。
- ✅ 正解：白名單要擋的是「多出來的」，只有 `containsOnlyKeys` 擋得住。

**一句話記憶法**
> 8081 只存在於真的 server 上；白名單測「剛好這些」，不是「至少這些」。

---

## 7. 手動驗證：health 會說謊

---

**核心概念**
8081 是另一個 Tomcat、另一組執行緒。它說「我很好」，只代表 8081 很好，不代表 8080 還能處理請求。所以給平台看的 probe 要掛在 8080 上。

**運作原理**
- **6c：Redis pause**

| 請求 | 結果 |
|---|---|
| 8080 `/readyz` | 200，**0.007 秒**（Redis 不在 readiness 裡） |
| 8081 `/actuator/health` | **503，60.08 秒**；`redis: DOWN`，`QueryTimeoutException: Redis command timed out`；整體 DOWN 對應 503 |
| unpause 後 | `UP` |

  health 也要等 60 秒的原因：classpath 上有 reactor（Lettuce 帶進來），所以 Redis 用的是 reactive indicator
  （`RedisReactiveHealthContributorAutoConfiguration:46`）。actuator 用 `.block()` 等它，沒有另外設 timeout
  （`HealthEndpointConfiguration:172-177`），只能等 Lettuce 的 command timeout。Boot 對所有 Lettuce API 都開了 timeout
  （`LettuceConnectionConfiguration:213`）。**B-08 把 timeout 調短，health 也會跟著變快。**

- **6d：250 個 redirect 同時卡在 Redis 上**

| 請求 | 結果 |
|---|---|
| 8081 `/actuator/health/liveness` | 200，**0.0047 秒** |
| 8080 `/livez` | 200，**32.8 秒** |

  時間對得上：redirect 洪水在 12:18:15 開始，`/livez` 在 12:18:42 送出，等了 32.8 秒，在 12:19:14.8 完成，
  剛好是洪水開始後 60 秒（依提示字元的時間戳）。Tomcat 預設 200 條執行緒全部卡在 Redis 的 timeout 上，
  `/livez` 只能排隊，等第一批請求 timeout 釋放執行緒。
  （`findByShortCode` 沒有 `@Transactional`、`open-in-view: false`，等 Redis 時不佔 DB 連線，瓶頸純粹是 Tomcat 執行緒。）

**實際應用**
- 這個實驗是「compose healthcheck 打 8080 `/readyz`，不打 8081」的直接證據（P4-02）。healthcheck 的 timeout 若設 5 秒，
  6d 的狀況會正確地被判定為 unhealthy；打 8081 的話會一直回報健康。
- 這也是 B-08 最有力的理由：一個卡住的依賴吃光所有執行緒，**連不需要 Redis 的路由**（建立短網址、stats API、probe）都一起停擺。
  短 timeout 讓執行緒快點被釋放，這就是 cascading failure 的第一道防線。
- 6b 的其他結果：`async.tasks.rejected` 的 `COUNT` 是 0.0；`/readyz` 回 `{"status":"UP"}`。

**設計權衡**

| 優點 | 缺點 |
|---|---|
| 8080 上的 probe 反映的是「主程式真的能接客嗎」 | 主程式壞掉時 probe 也慢，平台要設合理的 timeout 和失敗次數 |
| 8081 在主程式被打爆時仍然能查狀態、看 metrics | 8081 的「UP」容易被誤讀成整個服務健康 |

**常見誤解**
- ❌ 誤解：actuator 說 UP，服務就是好的。
- ✅ 正解：要看是誰說的、在哪個 port 說的。8081 只能替自己作證。

**一句話記憶法**
> 櫃台說「店裡一切正常」的時候，廚房可能已經塞爆了——要知道廚房能不能出菜，就去廚房門口問。

---

## 8. 實作與驗收

| commit | 內容 |
|---|---|
| `1b0cced` feat(actuator) | `spring-boot-starter-actuator`；`management.*` 設定（8081、exposure、show-details、probes）；`SecurityConfig` 加兩條 `EndpointRequest` 規則；`RESERVED` 加 `livez`、`readyz`；`UrlServiceTest` 保留字案例 |
| `043cc48` feat(async) | `MeterBinder` 公開 `async.tasks.rejected`；刪 `TODO(P3-05)`；`AsyncExecutorConfigIntegrationTest` 新增 metric 測試 |
| `e32bee7` test(actuator) | `ActuatorIntegrationTest`（a～d，共 5 個案例） |

- Step 1–3 合成一個 commit，避免任何一個 commit 停在「`/actuator` 只靠巧合放行」的狀態。
- `./gradlew check` 通過：89 個測試全綠、`spotlessCheck`、JaCoCo 行 86.7%（分支 69.7%）。
- 註解：學習者要求導師替 `ActuatorIntegrationTest` 加 class、欄位與方法註解（只加註解；`spotlessCheck` 通過、5 個案例重跑全綠；學習者 amend 進 `e32bee7`）。
- 手動驗證 6a–6d 全部完成（2026-10-13）：啟動 log 有 `Exposing 2 endpoints` 和兩個 Tomcat port；結果見 §5、§7。

**課中答錯並已修正的點（quiz-me 素材）**

- 主題 1：沒寫過 probe；問「會因為連不上而不斷重啟 container？」（好問題，正是答案的核心）；不確定 DB 要不要放 readiness。
- 主題 2：首答「降級成讀 DB、DB 也掛就 500」，漏了 timeout 與 `set` 的降級。
- 主題 3：建議「Prometheus 用長效 JWT」（撤不回＋註冊公開，`authenticated()` 擋不住陌生人）。
- Step 2：把 discovery 頁多出的 `metrics` 連結誤認為 `show-details: always` 的效果（實為 `exposure.include`）。
- Step 5：
  - **`ActuatorIntegrationTest` 沒繼承 `IntegrationTestBase`——第二次（P3-04 的 `RequestIdHeaderIntegrationTest` 也是）**。
    沒有它就不會啟動 Testcontainers，會改連 `${DB_*}`，甚至連到本機的 dev DB。
  - `management("/health")` 少了 `/actuator`；`heath-path` 少了 `l`。兩個都被測試抓到（狀態碼優先的斷言讓紅燈訊息很清楚）。
  - MockMvc 那一題跳過兩次。
- 答對：rejection handler 的 WARN **有** `requestId`（P3-04 的弱點已補上）；`RequestIdFilter` 放最外層的理由；tag 基數；
  `FunctionCounter` 選 B 的理由；`before` 不一定是 0（原因補充為 context 快取）。

**導師的錯誤與修正**

- 預測 Redis **stop** 會卡 60 秒。實測 0.36 秒快速失敗，用 JFR 查出 `connectionError` 機制；只有 pause 會卡 60 秒。
- 說 500 時「console 完全沒有 log」。實際上 dev 有一行 WARN `Resolved [...]`：devtools 開了
  `spring.mvc.log-resolved-exception=true`（devtools `devtools-property-defaults.properties:11`）。正式環境（沒有 devtools）才是完全沒有。
- Step 1 預測未暴露的 `/actuator/metrics` 帶 token 回 404，實為 500（P4-03）。
- 沒預測到 8081 health 的 `ssl` component。
- Step 3 心中預測 8081 `/foo` 回 401，實為 500：自己剛講完「字串不分 port」，卻沒套用到 redirect 規則本身。
- Step 4 改了原本的計畫：`MeterRegistry` 改用 `MeterBinder`，單元測試改成整合測試（理由見 §5、§6）。
- Step 5 實驗 5 的預期一開始沒說明 b、c 為什麼不紅，查原始碼後補上（`local.management.port` 別名）。

**亮點**

- 主動指出「`/actuator` 會直接被放過」：自己看出巧合放行。
- 自己判斷每個 URL 的點擊數不該做成 metric，因為 `click_events` 已經有了。
- 選擇 B（覆寫 pattern）來證明新規則，而不是只刪規則看紅燈。
- 6d 的選做實驗做了，而且時間戳完整，數字可以精確對上 60 秒的 timeout。
- 5c 的六個紅燈實驗全部做完。

---

## 9. 主題關聯圖

```
                    平台（Docker / K8s / LB）              人（維運 / 告警）
                          │                                      │
               8080 /livez、/readyz                     8081 /actuator/health、/metrics
          （只有 livenessState / readinessState）     （db、redis、diskSpace、ssl…、async.tasks.rejected）
                          │                                      │
        EndpointRequest.toAdditionalPaths(SERVER)     EndpointRequest.toAnyEndpoint()（只認 8081）
                          │                                      │
                          └────── 同一條 springSecurityFilterChain ──┘
                                         │
             redirect 規則 /{shortCode:...}：字串、不分 port → 巧合放行（§4，測試用 pattern 覆寫關掉）
                                         │
     ┌───────────────────────────────────┼───────────────────────────────────┐
     │                                   │                                   │
P2-06 cache-aside                  P3-01 @Async 丟棄計數                  P3-04 log／MDC
Redis 硬依賴：stop 快速失敗、       AtomicLong → FunctionCounter          單一請求的故事
pause 黑洞 60 秒                    （MeterBinder）                         ↕ 分工
     │                                   │                              metrics：系統整體
     ▼                                   ▼                              DB：每個實體（P3-02）
B-08 降級＋短 timeout ◄──── §7 執行緒耗盡：health 會說謊 ────► P4-02 compose healthcheck 打 8080 /readyz，
（也讓 health 變快）                                              8081 不進 ports:
                                         │
                              P4-03 catch-all 把 NoResourceFoundException 壓成 500
                              （測試不寫死 500；修好後 d 可以改成精確斷言）
```

---

## 10. 建議的下一步

### 1. 收尾

1. ✅ 文件 commit（本筆記、`PROJECT-NOTES.md`、`ROADMAP.md`、`analysis.md` 的 B-08；`P3-04` 筆記的紅燈實驗紀錄另一個 commit）。
2. 到 `docs/url-shortener-analysis.md` 自己勾 P3-05。
3. ✅ push `dev`、建立 `dev → main` 的 PR（導師應學習者要求）。等 CI 通過後合併，照慣例用 **merge commit**。

### 2. 實作（下一個 P-task）

**P3-06**：SpringDoc OpenAPI／Swagger UI。開工前想好：
- `/swagger-ui`、`/v3` 已經在 `RESERVED` 裡。Swagger UI 應該放 8080 還是 8081？正式環境要不要公開？（套用本課的「給誰看」）
- `/v3/api-docs` 只有一段嗎？redirect 規則會不會又巧合放行它？
- P3-03 說「DTO 欄位名稱就是 JSON 契約」。OpenAPI 文件產生之後，它和 `AnalyticsControllerTest` 的 `jsonPath` 誰才是契約的真實來源？

### 3. 待決定（未登記為任務）

| 項目 | 說明 |
|---|---|
| B-08 | 已登記：Redis 降級＋短 timeout＋取樣 log；用 pause 的 Testcontainers 測 |
| P4-02 healthcheck | 打 8080 `/readyz`，設合理的 timeout；8081 **絕不**出現在 `ports:` |
| P4-03 之後 | `ActuatorIntegrationTest` d 可以加上「帶 token → 404」的精確斷言 |
| Prometheus | 要抓 metrics 時加 `micrometer-registry-prometheus`，`exposure.include` 加 `prometheus`；`c` 的白名單測試會提醒你更新 |
| 升級成 B | 8081 跨越不可信網路，或內網有其他團隊共用時（§3） |
| P3-04 的問題「健康檢查會不會淹沒 log」 | 不會：沒有 access log，`RequestIdFilter` 不寫 log；8081 根本不經過它（§3）。`/readyz` 會出現在 `http.server.requests`，但只有一條序列 |

### 4. 閱讀

- Spring Boot Reference：*Actuator → Endpoints*（exposure、health groups、Kubernetes Probes）
- Spring Boot Reference：*Actuator → Metrics → Registering Custom Metrics*（`MeterBinder`）
- Micrometer Docs：*Counters*、*Function-tracking Counters*
- Kubernetes Docs：*Configure Liveness, Readiness and Startup Probes*
- Google SRE Book：*Chapter 22 — Addressing Cascading Failures*（本課 §7 的執行緒耗盡就是一個小型案例）

### 5. 思考

> §7 的實驗裡，8080 `/livez` 等了 32.8 秒才回答。如果這是 Kubernetes，liveness probe 設 `timeoutSeconds: 1`、`failureThreshold: 3`，
> Redis 卡住 30 秒以上時 pod 會被重啟嗎？重啟能解決問題嗎？會不會讓情況更糟（queue 裡的點擊、所有 pod 同時重啟）？
> 如果答案是「不該重啟」，要改的是 probe 的設定、probe 放的位置，還是 B-08 的 timeout？

---

*此筆記由 Backend Tutor（Socratic Teaching Session）生成。*
