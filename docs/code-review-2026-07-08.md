# 🔍 Code Review 報告 — Phase 2 完成後全面審查

> **日期：** 2026-07-08
> **Reviewer：** Claude（Fable 5）— 導師模型交接前的完整審查
> **範圍：** `backend/src` 全部、設定檔、測試、DB schema、repo 衛生
> **對應任務：** `docs/url-shortener-analysis.md` → **Phase 2.5 Hardening Sprint**（P2.5-01 ~ P2.5-07）

---

## 這份報告怎麼用

- **學習者：** 每個 finding 就是一個 session 大小的維修任務。帶著「為什麼重要」去修，不要只抄修法方向。
- **導師（backend-tutor skill）：** 教 P2.5-XX 之前先讀對應章節。用「教學切入問題」開場，讓學習者自己推導出問題所在；「修法方向」只給方向，**程式碼由學習者自己寫**。
- **驗收標準 = 完成的定義。** 全部達成才算做完，才到 `analysis.md` 勾 checkbox。

---

## 總評

Phase 1–2 的品質高於一般 side project 水準，以下是應該保留、不要被「修掉」的優點：

- 六角架構的 port/adapter 分離乾淨，domain 層完全不依賴 Spring
- Alias 唯一性用「DB unique constraint + 捕捉 `DataIntegrityViolationException`」處理競態，不是天真的 check-then-act
- ID 生成策略（sequence 先拿 ID → Base62 → 單次 INSERT）有完整的 trade-off 分析（見 README），是面試等級的內容
- 測試金字塔完整：單元（Mockito）、slice（`@WebMvcTest`）、整合（Testcontainers singleton pattern）
- `GlobalExceptionHandler` 有結構化的錯誤格式與正確的狀態碼對應（409/401/404/410）

以下 findings 按優先序排列。**F1 是 Phase 3 開工就會變成安全漏洞的設計問題，最優先。**

---

## 🔴 F1. Security 規則與未來路由相撞（→ P2.5-01）

**位置：** `backend/.../infrastructure/security/SecurityConfig.java:34`、`backend/.../interfaces/rest/UrlController.java:35-44`

**問題：** 為了讓 redirect 公開，`GET /api/urls/**` 整個 prefix 被 `permitAll()`。但接下來：

- **P3-03** 的 `GET /api/urls/{code}/stats` 落在這個 public prefix 底下 → 任何人都能看別人連結的點擊分析
- **P4 dashboard** 的 `GET /api/urls`（列出我的連結）同樣變成公開

根本原因：redirect endpoint 放在 `/api/urls/{shortCode}`，但規格（analysis.md §4.1）是 `GET /{shortCode}`。短網址長成 `http://host/api/urls/xK92p` 也違背「短」的初衷。

**為什麼重要：** 「公開面（redirect）」和「API 面（管理資源）」是兩種不同性質的路由，混在同一個 prefix 下，security 規則就無法用 path 乾淨地切分。這是 API 設計和安全設計的交叉課題。

**教學切入問題：** 「P3-03 要加 `GET /api/urls/{code}/stats`——按現在的 SecurityConfig，這條 route 是公開還是保護？它應該是哪種？」

**修法方向：**
- Redirect 搬到根路徑：獨立一個 `RedirectController`（`GET /{shortCode}`），`UrlController` 專心當受保護的 API
- 注意根路徑 catch-all 的陷阱：`/{shortCode}` 會不會吃掉 `/actuator`、`/swagger-ui`（P3 都會加）？→ 研究 Spring MVC 的路由優先序（exact match > template match），並考慮 shortCode 的 pattern 約束（如 `{shortCode:[a-zA-Z0-9]+}`）與「保留字」清單（建立 alias 時擋掉 `api`、`actuator` 等）
- SecurityConfig：根路徑 GET permitAll；`/api/urls/**` 收回 `authenticated()`

**驗收標準：**
- [ ] `GET /{code}` 回 302 + Location；`GET /api/urls/**` 沒帶 JWT 回 401
- [ ] `UrlControllerTest` 與整合測試路徑同步更新、全綠
- [ ] 能說出為什麼 alias 需要保留字檢查（就算這次先不實作）

---

## 🔴 F2. `application.yaml` 的 logging 設定整段靜默失效（→ P2.5-02）

**位置：** `backend/src/main/resources/application.yaml:33-37`

**問題：** `logging:` 被縮排在 `spring:` 底下。`logging.*` 是 Spring Boot 的 **top-level namespace**，`spring.logging.*` 不是已知屬性 → 整段被靜默忽略（Spring Boot 預設不會對未知屬性報錯）。現在看得到 SQL 是因為 `show-sql: true` 直接印到 stdout，不是 logger 在運作。

**為什麼重要：** 「設定寫了但沒生效、還不報錯」是後端工程師必踩的坑。理解 configuration namespace、relaxed binding、以及怎麼「驗證設定真的生效」比背屬性名重要。

**教學切入問題：** 「你怎麼『證明』一條 logging 設定有生效？如果它沒生效，Spring Boot 為什麼不報錯？」

**修法方向：**
- `logging:` 移到最外層（與 `spring:` 平級）
- 關掉 `show-sql`，改用 logger 輸出 SQL；注意 Spring Boot 3 = Hibernate 6，參數綁定的 logger 已從 `org.hibernate.type.descriptor.sql.BasicBinder` 改名為 `org.hibernate.orm.jdbc.bind`（舊名寫了也沒用——雙重失效，剛好當教材）

**驗收標準：**
- [ ] `show-sql: false`，SQL 仍出現在 log（來自 `org.hibernate.SQL` logger）
- [ ] 綁定參數以 TRACE 可見（`org.hibernate.orm.jdbc.bind`）
- [ ] 能解釋 stdout 印 SQL 和 logger 印 SQL 在生產環境的差別

---

## 🟠 F3. RateLimitFilter 三個坑（→ P2.5-03）

**位置：** `backend/.../infrastructure/security/RateLimitFilter.java`

**問題（三件事）：**

1. **`:35` 用 `request.getRemoteHost()`** — 可能觸發反向 DNS 查詢（延遲），且語意是主機名不是 IP。應該用 `getRemoteAddr()`。進一步：架構圖上有 Nginx 反向代理——上線後兩者拿到的都是 proxy 的 IP，**所有使用者共用同一個 bucket**。要認識 `X-Forwarded-For` / `ForwardedHeaderFilter`（可以先只理解、留 TODO）。
2. **`:51-53` `shouldNotFilter` 用 `getRequestURL().contains("/api/urls")`** — 對整個 URL 做子字串比對，未來任何含這段字串的路徑都會被誤傷。改成 `request.getRequestURI().equals("/api/urls")` 之類的精確比對。
3. **`@Component` 的 Filter 被註冊了兩次** — Spring Boot 會把 Filter bean 自動註冊進 servlet container，你又在 SecurityConfig 用 `addFilterBefore` 加進 security chain。現在沒出事是因為 `OncePerRequestFilter` 用 request attribute 擋住重複執行。正規解法：`FilterRegistrationBean.setEnabled(false)` 關掉自動註冊。對照組：`JwtAuthenticationFilter` 是用 `new` 建立（不是 bean），所以沒這問題——這個不對稱本身就是好教材。

已知且已留 TODO 的（不算新 finding）：in-memory `ConcurrentHashMap` 不會淘汰（記憶體無上限成長）、多實例不共享 → 換 Redis-backed bucket（backlog B-02）。

**教學切入問題：** 「這個 filter 是 `@Component`，又被 `addFilterBefore` 加進 security chain——它一個 request 會跑幾次？怎麼驗證？」（提示：放個 log，打一發 request 看）

**驗收標準：**
- [ ] `getRemoteAddr()` + 精確路徑比對
- [ ] 能畫出 request 進來後經過的 filter 順序（container filters → security chain）
- [ ] 能解釋 `OncePerRequestFilter` 存在的理由，以及 `FilterRegistrationBean.setEnabled(false)` 解掉什麼

---

## 🟠 F4. URL scheme 白名單 + 驗證邊界 + 小修（→ P2.5-04）

**位置：** `backend/.../application/dto/CreateUrlRequest.java:19`、`UserService.java:28`、`LoginResponse`、`CreateUrlIntegrationTest.java:19`

**問題（一組相關的輸入驗證議題）：**

1. **scheme 白名單缺失：** `@URL` 擋得掉 `javascript:`/`data:`（`java.net.URL` 不認得的 scheme 會解析失敗），但 **`file:///etc/passwd`、`ftp://...` 會通過驗證**。analysis.md §7 自己就要求 URL sanitization。修法方向：只允許 `http`/`https`（自訂 validator 或 `@Pattern`；也研究一下 `@URL(protocol=...)` 為什麼不夠用——它只能鎖單一 protocol）。
2. **驗證只在邊界：** `@Future` 只在 controller 由 Bean Validation 觸發；`CreateUrlIntegrationTest` 直接呼叫 service，用 `ZonedDateTime.now()` 當 expiresAt，**建出一個立即過期的 URL 還成功了**。這是「boundary validation vs domain invariant」的經典課題：哪些規則該在 DTO 層擋、哪些該是 domain 物件自己守的不變量？
3. **小修批次：** `UserService.java:28` 錯誤訊息少空格（`"Email already in use" + email`）；`LoginResponse(token, "")` 回傳空字串 refreshToken——還沒實作的欄位寧可拿掉，不要回假值（API 契約誠實原則）；測試資料改成 `.plusDays(1)` 這類明確未來時間。

**教學切入問題：** 「`@URL` 到底驗了什麼？`file:///etc/passwd` 過得了嗎？寫個測試證明你的答案。」

**驗收標準：**
- [ ] `file:`、`ftp:`、`javascript:` 全部被 400 拒絕，http/https 通過（有測試）
- [ ] 能用自己的話說明「DTO 驗證」和「domain invariant」各自負責什麼
- [ ] 小修批次完成，`LoginResponse` 不再回假欄位

---

## 🟡 F5. 重複索引 → 用 V2 migration 移除（→ P2.5-05）

**位置：** `backend/src/main/resources/db/migration/V1__create_tables.sql`

**問題：** `short_code` 已有 `UNIQUE` constraint——PostgreSQL 會為它**自動建立 unique index**。後面的 `CREATE INDEX idx_urls_short_code` 是第二個一模一樣的索引：查詢不會更快，每次寫入卻要多維護一份 B-tree。

**為什麼重要：** 兩個課題一次教——① UNIQUE constraint 與 index 的關係（constraint 靠 index 實作）；② **migration 是 append-only 的**：V1 已經在真實 DB 上執行過，不能回頭改（checksum 會炸），要用新的 V2 migration 來修正。

**教學切入問題：** 「用 SQL 查出 `urls` 表上現在有幾個索引（`pg_indexes`）。為什麼 `custom_alias` 沒寫 `CREATE INDEX` 卻也有索引？」

**修法方向：** 新增 `V2__drop_duplicate_short_code_index.sql`（內容一行 `DROP INDEX ...`）。**不要改 V1。**

**驗收標準：**
- [ ] `flyway_schema_history` 出現 V2；`pg_indexes` 裡 `short_code` 只剩一個索引
- [ ] 能解釋為什麼不能直接改 V1

---

## 🟡 F6. Repo 衛生：換行字元、垃圾檔、compose 憑證（→ P2.5-06）

**位置：** repo root

**問題（三件）：**

1. **47 個檔案顯示 modified，其實是純 CRLF/LF 翻轉**（用 `git diff --ignore-cr-at-eol` 驗證過，唯一有實質差異的是 `bash.exe.stackdump`）。成因：Windows 磁碟（`/mnt/d`）+ WSL 混用，`.gitattributes` 沒有全域規則、`core.autocrlf=false`。
2. **`bash.exe.stackdump` 被 git 追蹤中**——WSL 的崩潰垃圾檔不該進版控。
3. **`docker-compose.yaml` 硬編了真實 email 和密碼**——`.env.example` 都建好了，compose 卻沒用 `${...}` 引用。

**修法方向：**
```bash
# 1) .gitattributes 最上面加一行全域規則（保留既有三行）
* text=auto
# 2) 重新正規化並提交
git add --renormalize .
# 3) 移除垃圾檔並忽略
git rm --cached bash.exe.stackdump && echo "*.stackdump" >> .gitignore
# 4) compose 改用 ${DB_USER} 等變數 + .env（.env 本身不進版控）
```

**為什麼重要：** 12-factor config（憑證外部化）與 git 的換行處理機制（`text=auto` / `eol` / renormalize）都是團隊協作的基本功；「乾淨的 `git status`」是專業習慣。

**驗收標準：**
- [ ] 改完後 `git status` 乾淨；新 clone 在 WSL 和 Windows 都不會出現全量 modified
- [ ] compose 讀 `.env`，repo 裡沒有任何真實憑證
- [ ] 延伸思考：為什麼專案放 `/mnt/d` 會讓 Gradle 變慢？（DrvFs vs ext4；可考慮搬到 `~/`）

---

## 🟠 F7. 沒有 CI（→ P2.5-07）

**位置：** 無 `.github/workflows/`（且原 TODO 清單完全沒有 CI 這一項——這是對照「essential backend skills」清單後最大的缺口）

**問題：** 測試金字塔已經蓋好了，但只在自己機器上跑。沒有 CI，「每個 commit 都被驗證過」就只是自律不是保證。

**修法方向：** GitHub Actions workflow：checkout → setup JDK 21（temurin）→ `./gradlew test`。Testcontainers 在 GitHub Actions 的 runner 上原生可用（有 Docker daemon），不需要額外服務設定。觸發條件：push + pull_request。

**教學切入問題：** 「integration test 在 CI 上要跑 PostgreSQL 和 Redis——你覺得需要在 workflow 裡宣告 services 嗎？為什麼 Testcontainers 讓答案變成『不用』？」

**驗收標準：**
- [ ] push 到 GitHub 後 workflow 綠燈（含 Testcontainers 整合測試）
- [ ] PR 到 main 會自動跑測試
- [ ] （選配）README 掛 status badge

---

## 🧭 F8. 設計債：cache 命中路徑回傳「殘缺」的 Url（在 P3-01 內解決，不是 P2.5 任務）

**位置：** `backend/.../application/service/UrlService.java:77-83`

**問題：** cache hit 時只用 `shortCode + originalUrl` 拼出 `Url` 物件，其他欄位全是 null。今天夠用（redirect 只要 originalUrl），但：

- **P3-01** 記錄 ClickEvent 需要 `url_id` → cache hit 路徑拿不到
- **P4-04** soft delete 需要 `isActive` → cache 裡沒有；而且停用後 cache 舊值會繼續 redirect（**cache invalidation** 課題）

**設計決策（P3-01 開工時第一件事）：** cache value 要不要從純字串升級成 JSON（含 id、url、isActive）？升級的話：序列化格式、版本相容、cache key 不變但 value schema 變了怎麼過渡？這是這個專案最有價值的設計討論之一，值得完整走一次 trade-off。

---

## 📋 與「essential backend skills」清單的對照

| 技能領域 | 狀態 |
|---|---|
| 語言與框架 | ✅ 已覆蓋（transaction 邊界、filter chain 都有實作） |
| 資料庫 | ✅ 基礎完成；⏳ 進階：EXPLAIN／索引調校（click_events 資料量大後剛好練） |
| API 設計 | ✅ REST + 驗證 + 錯誤格式；⏳ OpenAPI（P3-06） |
| 系統設計 | ✅ 快取策略、ID 生成；⏳ async／queue（P3-01 起步） |
| 資安 | ✅ JWT、BCrypt、rate limit；⏳ refresh token（B-01）、scheme 白名單（P2.5-04） |
| DevOps | ❌ **CI 是最大缺口 → P2.5-07**；Docker 打包在 P4 |
| Observability | ⏳ Phase 3 補（P3-04/05） |
| CS 基礎 | ✅ Base62、併發、競態都有實際碰到 |

---

## 🗄️ Backlog（P4 之後的選修，已同步到 analysis.md）

- **B-01** Refresh token 流程（access 15min + refresh 7d）——目前 `LoginResponse.refreshToken` 是假欄位
- **B-02** Redis-backed rate limiting（多實例正確性，取代 in-memory map）
- **B-03** 過期 URL 清理 job（`@Scheduled`）——目前過期 row 永遠留在 DB
- **B-04** Dashboard 分頁（`GET /api/urls` + `Pageable`）
- **B-05** 用 k6/wrk 實測 p99 < 50ms 的 NFR，配 Actuator metrics 讀數——「學會量測自己的系統」
- **B-06** 非枚舉性短碼（Feistel permutation 打亂 ID 再 Base62）——README 已提到的延伸

---

*此報告由 Claude（Fable 5）於導師交接前產出。後續 review 建議沿用本格式：位置／問題／為什麼重要／教學切入問題／修法方向／驗收標準。*
