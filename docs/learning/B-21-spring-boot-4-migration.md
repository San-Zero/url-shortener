# 📚 學習筆記：Spring Boot 3.5 → 4.1 遷移

> **學習日期：** 2026-12-04
> **涵蓋主題：** B-21 — 目標版本與部署時機、Boot 4 模組化、Flyway starter、BOM 降版、Jackson 3、Spring 7 的 ProblemDetail、Gradle 9、Dependabot、部署
> **學習者程度：** Intermediate

---

## 目錄
1. [Step 1：讀 migration guide、列出影響](#step-1讀-migration-guide列出影響)
2. [Step 2：改寫 build.gradle.kts](#step-2改寫-buildgradlekts)
3. [Step 3：修編譯錯誤與紅燈](#step-3修編譯錯誤與紅燈)
4. [Step 4：Gradle 9 與 Dependabot](#step-4gradle-9-與-dependabot)
5. [Step 5：收尾與部署](#step-5收尾與部署)

---

## 名詞表

| 名詞 | 全名／中文 | 白話定義 | 出現在 |
|---|---|---|---|
| OSS 支援 | open-source support，免費社群維護期 | 官方免費發 bug 與安全修補的期間；結束後只剩付費支援 | Step 1 |
| patch | 修補版本 | 版本號第三段（4.1.**3**）：只修 bug，不改 API | Step 1 |
| Modularization | 模組化 | Boot 4 把 auto-configuration 拆成每種技術一個模組，由 starter 帶進來 | Step 1 |
| Auto-configuration | 自動設定 | Boot 啟動時看 classpath 上有什麼，自動建出對應的 bean | Step 1 |
| `ddl-auto: validate` | — | Hibernate 啟動時比對 entity 和資料表（表、欄位、型別；不看 index），對不上就啟動失敗 | Step 1 |
| BOM | Bill of Materials，版本清單 | Boot 測過彼此相容的版本表；dependency-management plugin 強制套用 | Step 2 |
| springdoc | — | 從 controller 產生 `/v3/api-docs` 與 Swagger UI 的函式庫 | Step 2 |
| checked exception | 受檢例外 | 編譯器檢查你有沒有 catch 或宣告 `throws` | Step 3 |
| unchecked exception | 非受檢例外 | `RuntimeException` 的子類別；編譯器不檢查 | Step 3 |
| `addMixIn` | — | 把 B 類別身上的 Jackson annotation 套用到 A 類別 | Step 3 |
| `createResponseEntity` | — | `ResponseEntityExceptionHandler` 包裝回應的最後一個 hook，框架例外都經過它 | Step 3 |
| Dependabot group | — | 把多個依賴的升級合成一個 PR | Step 4 |
| deadlock | 死結 | 兩個交易各握一把鎖、等對方那把；PostgreSQL 偵測到後中止其中一個 | Step 5 |
| Rebase | 重新接枝 | 把 commit 重新接到另一條 branch 前端，hash 全部改變（改寫歷史） | Step 1 收尾 |

---

## Step 1：讀 migration guide、列出影響

---

**核心概念**
跨 major 的升級是一個專案：先決定升到哪個版本、什麼時候部署、在哪條 branch 上做，再用「編譯 → 測試 → 官方文件」三種來源列出會壞的地方。

**運作原理**
- **OSS 支援**（open-source support，免費的社群維護期）結束後，官方不再免費發安全修補。3.5 在 2026-06-30 結束；Tomcat、Security 這些由 Boot 的 BOM 管的依賴，Dependabot 也送不來修補。
- **patch**（版本號第三段，例：4.1.**3**）只修 bug 和漏洞、不改 API。x.y.0 還沒有 patch，問題由第一批使用者先踩。
- **Modularization**（模組化）：Boot 3.x 的 auto-configuration 全在一個大 jar；4.x 拆成每種技術一個模組（`spring-boot-webmvc`、`spring-boot-flyway`…），由對應的 starter 帶進來。classpath 上沒有模組，那項技術就不會被自動設定。
- **Auto-configuration**（自動設定）：Boot 啟動時看 classpath 上有什麼，自動建出對應的 bean。

**實際應用：Flyway 沒有 starter 時會怎樣**

```
app starts
   │
   ├─► Flyway: run V6 (not run yet) ──► DB gets new column     ← Boot 4 + flyway-core only:
   │                                                              this arrow disappears
   ├─► Hibernate validate: entity vs tables ──► OK
   │
   └─► accept requests
```

| 環境 | 資料庫 | `validate` | 結果 |
|---|---|---|---|
| 整合測試（Testcontainers） | 每次都是空的 | 找不到表 | 紅燈（大聲） |
| 正式站 | 已有 V1–V5 的表 | 通過 | 照常啟動（安靜） |

之後的 migration：

| Migration | `validate` 看到什麼 | 結果 |
|---|---|---|
| 加欄位、entity 也加 | entity 有、表沒有 | 部署時啟動失敗（大聲） |
| 只加 index | 不檢查 index | **永遠不會執行，沒有人發現** |
| 欄位改名、entity 也改 | entity 的欄位表裡沒有 | 部署時啟動失敗（大聲） |

```kotlin
// 📍 Where: backend/build.gradle.kts
// 🎯 Why: Boot 4 的 Flyway auto-configuration 在 spring-boot-flyway 模組裡，只有 starter 會帶進來
// ⚠️ What to notice: 只寫 flyway-core 編譯得過、正式站也啟動得了——錯誤是靜默的
implementation("org.flywaydb:flyway-core")   // 3.5 夠用；4.x 要換成 spring-boot-starter-flyway
```

**影響清單（Step 1 的產出）**

| # | 影響 | 怎麼發現的 |
|---|---|---|
| 1 | Jackson 3 套件改名 `com.fasterxml.jackson` → `tools.jackson`（production 2 檔、測試 7 檔） | 編譯錯誤 |
| 2 | `EndpointRequest` 搬家（`SecurityConfig`） | 編譯錯誤 |
| 3 | Flyway 改用 starter | 整合測試紅燈；正式站不會報錯 |
| 4 | starter 改名、MockMvc／`TestRestTemplate` 的測試設定 | 官方 guide |
| 5 | Security 7、Hibernate 7、Testcontainers 2 | 要等跑起來 |

**設計權衡（本步的三個決策，學習者拍板）**

| 決策 | 選了 | 接受的代價 | 被否決 |
|---|---|---|---|
| 部署時機 | B-21 完成後一起部署 | 正式站停在 `6e6df29`；Boot 4 上線時一次跳過多個改動 | 先部署 P4.7-02/03（讓回退目標含 race 修正）——沒有其他使用者，race 沒有受害者 |
| 目標版本 | 4.1.x（OSS 到 2027-07-31） | 約 8 個月後再升 4.2 | 4.2.0 立即部署（沒有 patch）；4.2.0 開發、等 4.2.1 部署（日期不由自己決定） |
| 在哪做 | `feat/boot-4` branch | 要定期合 `dev` 進來 | 直接在 `dev` 做（Dependabot 的修補會被卡住） |

順序更正：Boot 3.5 不支援 Gradle 9、Boot 4 支援 Gradle 8.14 → **先升 Boot，再升 Gradle 9**。

**常見誤解**
- ❌ 誤解：`V6__*.sql` 放進資料夾，部署後就會執行。
- ✅ 正解：檔案不會自己執行，要有 Flyway 的 bean 在啟動時讀它；Boot 4 沒有 starter 就沒有這個 bean。
- ❌ 誤解：Hibernate 的 `validate` 會發現 migration 沒跑。
- ✅ 正解：它只比對表、欄位、型別，不看 index、資料、constraint。

**一句話記憶法**
> 測試每次從空資料庫開始，所以抓得到「Flyway 沒在跑」；正式站已經有表，只會安靜地跳過。

---

## Step 2：改寫 `build.gradle.kts`

---

**核心概念**
**BOM**（Bill of Materials，版本清單）是 Boot 附帶、測過彼此相容的版本表；`io.spring.dependency-management` plugin 會強制套用它——函式庫要求別的版本，也會被換成表上的版本。

**運作原理**
- 被換成**較新**的版本通常安全（新版保留舊功能）；被換成**較舊**的版本有風險：用到新版才有的方法時，執行期才丟 `NoSuchMethodError`，編譯看不到。
- 查法：`./gradlew dependencyInsight --configuration runtimeClasspath --dependency <group:artifact>`，看 `A -> B` 是升還是降。
- Boot 4 模組化之後，測試用的 auto-configuration 也拆開了：Security 加進 MockMvc 測試的設定清單在 `spring-boot-security-test` 裡。

**實際應用**

| 改動 | 理由 |
|---|---|
| Boot `4.1.3` | Step 1 決策 |
| `starter-web` → `starter-webmvc` | 4.x 把 `starter-web` 標成 deprecated |
| `flyway-core` → `starter-flyway`（保留 `flyway-database-postgresql`） | 沒有 starter，Flyway 不在啟動時執行（Step 1） |
| springdoc `2.10.1` → `3.1.1` | 2.x 只支援 Boot 3；3.2.1 會讓 Jackson 被 BOM 降版 |
| 拿掉 `starter-test`，加 `starter-webmvc-test`、`starter-security-test` | 4.x 的 test starter 會帶進 `starter-test`；保留 security-test 讓測試環境和 3.5 一樣 |
| Testcontainers `junit-jupiter`、`postgresql` → `testcontainers-*` | Testcontainers 2.x 的 artifact 加了前綴 |

**設計權衡**

| springdoc | Jackson 3 | 代價 |
|---|---|---|
| 3.1.1（選了） | 要 3.1.1 → BOM 升到 3.1.8 | Dependabot 會提議 3.2.x，要加 ignore 直到 Boot 4.2 |
| 3.2.1 | 要 3.2.3 → BOM **降**到 3.1.8 | 執行期才會發現的不相容 |

**常見誤解**
- ❌ 誤解：沒用 `@WithMockUser` 就不需要 `starter-security-test`。
- ✅ 正解：4.x 裡它也負責把 Security 設定帶進 MockMvc 測試；少了它，測試環境會安靜地和 3.5 不同。

**一句話記憶法**
> BOM 往上換通常沒事，往下換要小心：舊的 jar 裡沒有新的方法。

---

## Step 3：修編譯錯誤與紅燈

---

**核心概念**
跨 major 升級的錯誤分三層：編譯錯誤（類別搬家）、啟動錯誤（bean 型別對不上）、行為改變（測試紅燈）。最危險的是「編譯得過」的那種，因為編譯器沒有替你檢查。

**運作原理**
- **checked exception**：編譯器檢查你有沒有處理，沒有就編譯失敗。**unchecked exception**（`RuntimeException` 的子類別）：編譯器不檢查，丟出來時一路往上拋。Jackson 2 的 `JsonProcessingException` 是 checked；Jackson 3 的 `JacksonException` 是 unchecked → 原本被逼著寫的 `catch`，現在要自己記得留。
- Jackson 3 換了套件（`tools.jackson.*`），所以 2 和 3 可以同時在 classpath 上。springdoc 3.1.1 帶進 Jackson 2 → 用 Jackson 2 的程式碼照樣編譯得過，但 Boot 4 只建 Jackson 3 的 mapper → 注入時啟動失敗。ArchUnit 規則 `production_code_uses_jackson3_only` 把它變成測試紅燈。
- Spring 7 的 `ProblemDetail` 不再預設 `type = about:blank`（RFC 9457：不存在＝`about:blank`），JSON 會少掉 `"type"`。

**實際應用**

| 子步驟 | 改了什麼 | 怎麼發現的 |
|---|---|---|
| 3a | `EndpointRequest` → `org.springframework.boot.security.autoconfigure.actuate.web.servlet` | 編譯錯誤 |
| 3c | 測試 import：`AutoConfigureMockMvc`、`WebMvcTest`、`TestRestTemplate`、`HttpRedirects`；import 順序 → `spotlessApply` | 編譯錯誤；`spotlessCheck` |
| 3d | ArchUnit 規則（先紅：9 次違規、兩個類別） | 自己加的防線 |
| 3e | `RedisCacheService`、`ProblemDetailResponseWriter` 改 Jackson 3；`toJson` 的 try/catch 拿掉，`get()` 的保留 | ArchUnit 紅燈 |
| 3f | 測試改 `JsonMapper.builder().addMixIn(ProblemDetail.class, ProblemDetailJacksonMixin.class)`、`propertyNames()` | 測試編譯錯誤 |
| 3g | 補回 `about:blank`：writer、500、`createResponseEntity` | 8 個測試紅燈 |
| 3h | 5 個 `@AutoConfigureTestRestTemplate` | 14 個測試：沒有 `TestRestTemplate` bean |

```java
// 📍 interfaces/rest/GlobalExceptionHandler.java
// 🎯 Why: 框架例外（404/405/415…）最後都經過 createResponseEntity；Spring 7 不設 type
// ⚠️ What to notice: 只補 null——validation 的 /problems/... 不能被蓋掉
@Override
protected ResponseEntity<Object> createResponseEntity(
        Object body, HttpHeaders headers, HttpStatusCode statusCode, WebRequest request) {
    if (body instanceof ProblemDetail problem && problem.getType() == null) {
        problem.setType(ProblemDetailResponseWriter.BLANK_TYPE);
    }
    return super.createResponseEntity(body, headers, statusCode, request);
}
```

**設計權衡**

| 決策 | 選了 | 被否決 |
|---|---|---|
| 擋 Jackson 2 | ArchUnit 規則 | 靠啟動失敗（抓不到自己 `new` 的）；從 compile classpath 排除（沒驗證、難懂） |
| `type` 不見 | 自己補回 `about:blank`（契約不變） | 接受省略（README、測試、client 都要跟著變——那是另一個決定） |

**常見誤解**
- ❌ 誤解：編譯通過就代表遷移完成。
- ✅ 正解：Jackson 2 仍在 classpath 上，用到它的程式碼編譯得過、啟動才失敗；Spring 7 的 `type` 改變編譯也看不到——要靠測試。
- ❌ 誤解：例外變成 unchecked，`catch` 就可以全拿掉。
- ✅ 正解：「讀不懂就當沒命中」這種 `catch` 是行為，不是編譯器的要求；拿掉會變 500。

**一句話記憶法**
> checked 變 unchecked 之後，編譯器不再提醒你——留下來的 `catch` 要靠測試守。

**驗收（3i）：** 本機 compose 用舊的 postgres volume 重 build → Flyway 12.4 `Successfully validated 5 migrations`、`Schema "public" is up to date`；`scripts/smoke.sh` 10/10。這行 log 也證明了 Step 1 的 starter 有效：Flyway 真的在啟動時執行了。

---

## Step 4：Gradle 9 與 Dependabot

---

**核心概念**
升級順序看「誰支援誰」：Boot 3.5 只支援 Gradle 8，Boot 4 支援 Gradle 8.14+ 和 9.x → 先升 Boot、再升 Gradle。升完之後，自動化工具（Dependabot）的規則也要跟著改，否則它會在下週一把你剛決定不要的版本送來。

**運作原理**
- `./gradlew wrapper --gradle-version X` 要跑兩次：第一次是舊 Gradle 在跑，只改 `gradle-wrapper.properties`；第二次由新 Gradle 重新產生 `gradlew`、`gradlew.bat`、`gradle-wrapper.jar`。
- `--warning-mode all` 會印出所有 Gradle 棄用警告；`-Xlint:deprecation` 印出 Java 的。棄用＝下一個 major 會移除。
- Dependabot 的 **group** 把所有 minor＋patch 合成一個 PR。group 裡只要有一個你不想要的升級，整個 PR 就卡住 → 用 `ignore` 在進 group 之前擋掉。

**實際應用**

```yaml
# 📍 .github/dependabot.yml
# 🎯 Why: 留在 Boot 4.1，等 4.2 出 patch；springdoc 3.2 要的依賴比 4.1 的 BOM 新
# ⚠️ What to notice: 只擋 minor——4.1.x 的 patch 照收；期限寫進 deploy.md〈Expiry dates〉
- dependency-name: org.springframework.boot
  update-types:
    - version-update:semver-major
    - version-update:semver-minor
```

**設計權衡**

| 選項 | 代價 |
|---|---|
| ignore Boot＋springdoc minor（選了） | 要記得拿掉 → 寫進到期日清單（2027-07-31） |
| 不 ignore | 下週就收到 4.2.0，推翻 Step 1 的決策 |
| 每次在 PR 留言 ignore | group PR 關掉會連其他 patch 一起丟；每週手動 |

**常見誤解**
- ❌ 誤解：只 ignore springdoc 的 minor 就能留在 4.1。
- ✅ 正解：Boot 本身也是 Dependabot 管的依賴，4.2.0 是 minor，會跟著 group PR 進來。

**一句話記憶法**
> 自己決定不升的版本，要告訴 Dependabot，也要寫進到期日——不然它會替你升，或者沒人記得要升。

---

## Step 5：收尾與部署

---

**核心概念**
遷移的最後一段是「讓別人和自動化工具也知道」：清掉棄用 API、更新 README 與 `CLAUDE.md`、走一次完整的 PR → CI → image → 部署 PR → VM → 外部驗證。

**運作原理**
- `-Xlint:deprecation` 列出所有棄用：`org.springframework.lang.NonNull`（Spring 7 改 JSpecify）、舊套件 `PostgreSQLContainer<?>`（Testcontainers 2）、Jackson 3 的 `asText()` → `asString()`。棄用＝下一個 major 移除，趁脈絡還在時清。
- 部署 PR 只能有 `versions.yaml` 一個檔：`main` 就是正式站在跑的東西。
- CI 在 `main` 上紅了，原因不是這次的改動：P4.7-02 加的 `lockValidTokens` 讓並發重放偶發 deadlock（2/400；P4.7-02 之前 0/400）。重現、記錄、登記 P4.7-05 之後才 rerun——rerun 不是掩蓋，是先把問題變成任務。
- GitHub 的 `delete_branch_on_merge` 會在 PR 合併後刪掉來源 branch；`dev` 是長期 branch（Dependabot 的 `target-branch`），被刪要推回去、關掉設定。

**實際應用**

```
feat/boot-4 ─► dev ─► PR #33 ─► main ─► CI (test flaky → rerun) ─► image sha-9dcb0a1
                                                    │
dev ─► PR #34 (versions.yaml only) ─► main ─► scp ─► VM: pull app, up -d --wait
                                                    │
                     /readyz UP · /hello 302 · register 403
```

**設計權衡**

| 決策 | 選了 | 被否決 |
|---|---|---|
| 棄用警告 | B-21 裡一起清（7 行） | 登記 Backlog（下次被迫處理時已忘了脈絡） |
| `main` 的 CI 紅（既有的 deadlock） | rerun、照常部署，登記 P4.7-05 | 先修再部署（正式站繼續缺 P4.7-02 的修正） |

**常見誤解**
- ❌ 誤解：PR 上綠了，合併後的 `main` 一定也綠。
- ✅ 正解：低機率的並發問題每次跑結果都可能不同；紅一次就要先重現、找原因，再決定 rerun。
- ❌ 誤解：所有改動都有測試守著。
- ✅ 正解：`dependabot.yml` 的 ignore CI 讀不到，只能靠到期日清單（2027-07-31）提醒。

**一句話記憶法**
> 測試守得住程式碼，守不住設定檔裡的「以後記得拿掉」——那要寫進到期日。

---

## 6. 主題關聯圖

```
P4.5-04 (3.5.16 + Dependabot) ──► B-21
                                   │
  Step 1 decide: 4.1 / deploy later / feat branch
  Step 2 build: starters (flyway!), springdoc 3.1.1 (no BOM downgrade)
  Step 3 code:  Jackson 3 + ArchUnit, about:blank, test annotations
  Step 4 tools: Gradle 9.9.3, Dependabot minor ignore → Expiry dates
  Step 5 ship:  deprecations, docs, PR → image → VM
                                   │
          found on main: deadlock from P4.7-02 ──► P4.7-05 (xhigh)
                                   │
                    next: B-19 (anonymous links, Security 7)
```

---

## 7. 建議的下一步

1. **實作：** P4.7-05（refresh token 並發重放的 deadlock，xhigh），之後是 12/01 排定的 B-19、B-03。
2. **閱讀：** Spring Boot 4.0 Migration Guide（https://github.com/spring-projects/spring-boot/wiki/Spring-Boot-4.0-Migration-Guide）的 Security 7 段落——B-19 的 `AuthorizationManager` 會用到。
3. **思考：** 2027 年升 Boot 4.2 時，除了拿掉兩行 `semver-minor`，還要重做這次的哪幾個檢查（BOM 降版、`-Xlint`、`--warning-mode all`、smoke）？

---

## 附錄：查證紀錄

- **版本：** Spring Boot 3.5.16 → 4.1.3（Spring Framework 7.0.11、Hibernate 7.4.15、Flyway 12.4.0、Jackson 3.1.8、Testcontainers 2.0.5）；springdoc 2.10.1 → 3.1.1；Gradle 8.14.8 → 9.9.3；foojay-resolver 0.10.0 → 1.0.0。
- **導師查證：**
  - endoflife.date（2026-12-01 更新）：4.2.0（11/19）、4.1.3、4.0.10、3.5.16 的支援期；docs.spring.io 兩個版本的 system-requirements（3.5：Gradle 7.6.4+／8.4+；4.x：Gradle 8.14+／9.x）；springdoc 相容表（4.1.x → 3.1.x–3.2.x）。
  - scratchpad 副本：只改版本號的 `compileJava`（Jackson、`EndpointRequest` 錯誤）；`runtimeClasspath` 沒有 `spring-boot-flyway`；`dependencyInsight` 比較 springdoc 3.1.1／3.2.1 的所有降版；4.1.3 jar 內 `spring-boot-security-test` 的 `AutoConfigureMockMvc.imports`；`javap`：`JacksonException extends RuntimeException`、`JsonNode.propertyNames()`、`TestRestTemplate.withRedirects(HttpRedirects)`；spring-web 6.2.19 有 `BLANK_TYPE`、7.0.11 的 `ProblemDetail.type` 預設 null（原始碼 Javadoc）；全套測試 275 個 22 紅的兩個原因；Gradle 9.9.3 `--warning-mode all`、`-Xlint:deprecation` 完整清單。
  - deadlock：16 條執行緒、`@RepeatedTest(400)`、`taskset -c 0,1`、rate limit 調大——`3ac2e70` 2/400、B-21 2/400、`faaf5bf~1` 0/400；探針：deadlock 那輪 family 全撤銷。
- **學習者實測：** `compileJava`／`compileTestJava` 錯誤數、ArchUnit 紅燈（9 次違規）、33 個測試 3 紅、`check` 綠（275/0）、本機 `up -d --build --wait`＋`smoke.sh` 10/10、PR #33／#34 CI、VM 部署與外部驗證。

---

*此筆記由 Backend Tutor（Socratic Teaching Session）生成。*
