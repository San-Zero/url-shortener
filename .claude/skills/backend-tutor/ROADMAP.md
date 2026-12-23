# 🗺️ 教學路徑地圖：URL Shortener 後端

> 這份地圖把 `docs/url-shortener-analysis.md` 的每個 P-task 對應到「可教的後端主題」。
> **進度真實來源是 `analysis.md` 的 checkbox，不是這份檔案** —— 這裡只描述「該任務能教什麼」。
> 導師據此決定每堂課的教學內容與深度。

## 如何使用
1. 跑 `frontier.sh` 找到 `analysis.md` 第一個未勾選的 `- [ ]` 任務 → 那是學習者的當前前緣。
   例外是 Backlog：檔案裡的排列不代表順序，下一個任務看該區段開頭的 **Suggested order**。
2. 在本表查該任務對應的主題與先備知識。
3. 表裡沒有的任務：Hardening／Follow-up phase（P3.5、P3.6、P4.5…）的主題在該 phase 標題所指的
   `docs/code-review-<日期>.md` 對應 §F 章節；Backlog 任務看 `analysis.md` 的條目，排課時在本檔補一列。
4. 哪些任務已有筆記：看 `docs/learning/` 的檔名，本檔不記。

## Phase 1 — Foundation

| P-task | 任務 | 可教主題 | 先備 |
|--------|------|----------|------|
| P1-01 | 初始化 Spring Boot 專案（Gradle、依賴） | 專案結構、Gradle 依賴管理、Spring Boot 啟動 | — |
| P1-02 | Docker Compose（PostgreSQL + Redis + App） | 容器化開發環境、Docker Compose、服務編排 | — |
| P1-03 | Flyway + 初始 migration | DB schema 版本控管、migration 思維、冪等性 | P1-02 |
| P1-04 | domain models：Url / User / ClickEvent | domain model 設計、六角架構 domain 層、entity vs value object | — |
| P1-05 | UrlRepository 介面 + JPA adapter | Port/Adapter、Repository pattern、DIP、依賴反轉 | P1-04 |
| P1-06 | Base62 編碼器 | Base62 進位制、純計算工具的分層、邊界與例外契約 | P1-04 |
| P1-07 | UrlService 建立短網址邏輯 | 依賴注入、DTO 設計、Service 協調 Repository+Encoder | P1-05, P1-06 |
| P1-08 | UrlController `POST /api/urls` | REST controller 職責、HTTP 狀態碼、Bean Validation | P1-07 |
| P1-09 | `GET /{shortCode}` redirect | HTTP redirect 301 vs 302、Location header | P1-08 |
| P1-10 | Base62 + UrlService 單元測試 | JUnit 5、Mockito、邊界測試、output vs interaction 測試、TDD | P1-06, P1-07 |
| P1-11 | Postman 手動測試 create + redirect | 手動 API 驗證、觀察 HTTP 往返、Location header 驗證 | P1-08, P1-09 |

## Phase 2 — Auth, Cache & Rate Limiting

| P-task | 任務 | 可教主題 | 先備 |
|--------|------|----------|------|
| P2-01 | UserService 註冊與登入 | 使用者管理、BCrypt 密碼雜湊、不可逆雜湊 vs 加密 | P1-05 |
| P2-02 | AuthController register/login | 認證端點設計、請求/回應 DTO | P2-01 |
| P2-03 | Spring Security 設定 | Filter chain、public vs protected route、SecurityFilterChain | P2-02 |
| P2-04 | JwtTokenProvider 簽發與驗證 | JWT 結構、stateless auth、簽章驗證、access/refresh token | P2-03 |
| P2-05 | URL 建立關聯到登入者 | SecurityContext、關聯資料、擁有者授權 | P2-04 |
| P2-06 | RedisCacheService write-on-read | 快取策略、cache-aside、TTL、熱路徑最佳化 | P1-09 |
| P2-07 | Bucket4j rate limiter | Rate limiting、token bucket 演算法、防濫用 | P1-08 |
| P2-08 | URL 過期檢查 | TTL 過期語意、redirect 流程中的時間判斷 | P2-06 |
| P2-09 | 自訂 alias 支援 | 唯一性約束、衝突處理（409）、DuplicateAliasException | P1-08 |
| P2-10 | Testcontainers 整合測試 | 整合測試 vs 單元測試、Testcontainers、真實 DB/Redis | P1-10, P2-06 |

## Phase 2.5 — Hardening Sprint（2026-07-08 code review 後續）

> 每個任務的完整脈絡（問題、教學切入問題、驗收標準）在 `docs/code-review-2026-07-08.md` 對應的 §F 章節。
> 教學時**先讀該章節**，用「教學切入問題」開場。

| P-task | 任務 | 可教主題 | 先備 |
|--------|------|----------|------|
| P2.5-01 | Redirect 搬根路徑 + security 規則收斂（§F1） | 公開面 vs API 面的路由切分、Spring MVC 路由優先序、SecurityFilterChain matcher、保留字驗證 | P2-03 |
| P2.5-02 | 修 logging 設定巢狀錯誤（§F2） | Spring Boot 設定命名空間、relaxed binding、「設定靜默失效」的驗證方法、Hibernate 6 logger 改名 | P1-01 |
| P2.5-03 | RateLimitFilter 加固（§F3） | servlet filter vs security filter chain、Filter bean 雙重註冊、proxy 與 X-Forwarded-For | P2-07 |
| P2.5-04 | URL scheme 白名單 + 驗證邊界（§F4） | 輸入驗證縱深、open redirect 風險、boundary validation vs domain invariant、自訂 validator | P1-08 |
| P2.5-05 | V2 migration 刪重複索引（§F5） | UNIQUE constraint 與 index 的關係、migration append-only 原則、pg_indexes 查詢 | P1-03 |
| P2.5-06 | Repo 衛生：換行/垃圾檔/憑證外部化（§F6） | git 換行機制（.gitattributes、renormalize）、12-factor config、WSL 與 DrvFs | — |
| P2.5-07 | GitHub Actions CI（§F7） | CI/CD 基礎、workflow YAML、Testcontainers in CI、品質門檻自動化 | P2-10 |

## Phase 3 — Analytics & Observability

| P-task | 任務 | 可教主題 | 先備 |
|--------|------|----------|------|
| P3-01 | ClickEvent 非同步記錄（`@Async`） | 非同步處理、執行緒池、不阻塞熱路徑 | P1-09 |
| P3-02 | AnalyticsService 聚合點擊統計 | 資料聚合、統計查詢、讀寫分離思維 | P3-01 |
| P3-03 | AnalyticsController stats 端點 | 查詢 API 設計、回應建模 | P3-02 |
| P3-04 | 結構化 JSON 日誌（Logback + MDC） | 結構化日誌、MDC（requestId/userId）、可觀測性 | — |
| P3-05 | Actuator health / metrics | health check、metrics 端點、production readiness | — |
| P3-06 | SpringDoc OpenAPI / Swagger UI | API 文件自動化、OpenAPI 規格 | P1-08 |

## Phase 4 — Polish & Production-Ready

| P-task | 任務 | 可教主題 | 先備 |
|--------|------|----------|------|
| P4-01 | Dockerfile 多階段建置 | 多階段 build、JRE slim image、image 體積最佳化 | P1-02 |
| P4-02 | docker-compose health checks | 部署設定、服務健康檢查、env 設定 | P4-01 |
| P4-03 | 全域例外處理（RFC 9457，取代 RFC 7807） | `@RestControllerAdvice`、Problem Details、統一錯誤格式 | P1-08 |
| P4-04 | URL 軟刪除（`is_active`） | 軟刪除 vs 硬刪除、查詢過濾 | P1-09 |
| P4-05 | README（架構/安裝/API） | 技術文件寫作、對外溝通 | — |
| P4-06 | 部署到雲端 VM | 部署流程、雲端基礎、stretch goal | P4-01 |

## Backlog — 選修任務（清單真實來源：`analysis.md` 🗄️ Backlog；排課時逐項補列）

> Backlog 的**實作**排在 Phase 4 之後，但**概念課可以隨時穿插**——不動 code 的堂次
> 不影響目前的前緣。筆記檔名慣例：`docs/learning/B-XX-slug.md`。

| B-task | 任務 | 可教主題 | 先備 |
|--------|------|----------|------|
| B-01 | Refresh token 流程 | access／refresh 兩種 token 的分工、不透明 token 與可作廢、存 hash 不存原文（備份也是外流途徑）、名冊的表與分層、輪替與單次使用的併發保證（條件式 `UPDATE`、persistence context 與批次 `UPDATE`）、重複使用偵測與寬容窗口、交易 rollback 會取消作廢（`noRollbackFor`、代理與 rollback-only）、strict stubs、登出的語意（範圍、一律 204）與 request DTO 命名、公開端點的限流、過期資料清理與 `@Scheduled`、停用帳號 runbook。筆記：`docs/learning/B-01-refresh-token-rotation.md` | P2-04, P3.5-04, P4-04 |
| B-04 | 我的短網址列表＋分頁 | offset 與 keyset 分頁、port 不能用 Spring 的 `Pageable`、回應契約不長在框架類別上、方法參數驗證與錯誤契約（binding 先於驗證、兩個 hook）、白名單排序與唯一排序鍵、enum 參數不分大小寫的 Converter、`count(*)` 的成本、複合 index 與 `EXPLAIN`（`loops`、最左前綴、資料少的人最慢）、sequence 與造測試資料、N+1 查詢、springdoc 的 `@ApiResponse` 吃掉 200。筆記：`docs/learning/B-04-list-and-pagination.md` | P3.5-05, P4-03 |
| B-07 | OAuth 2.0 社群登入（Login with Google/GitHub） | OAuth 2.0 四種角色與 authorization code flow（+PKCE）、OAuth vs OIDC（access token vs id_token）、redirect URI 與 `state`/CSRF 防護、Spring Security `spring-boot-starter-oauth2-client` 接線、provider 身分 ↔ 本地 `User` 的帳號連結（link-or-create）、callback 後簽發自家 JWT 的混合策略 | P2-03, P2-04 |
| B-08 | Redis 降級為軟依賴 | 依賴失效的兩種形狀（快速失敗 vs 黑洞）、timeout 是黑洞的唯一防線、`DataAccessException` 階層與 catch 範圍、「外部依賴失效降級／程式錯誤 fail fast」分界（呼應 §F8）、降級的代價（DB 壓力、log 洪水 → counter＋取樣）、Testcontainers pause 模擬卡死、circuit breaker 概念 | P2-06, P3-05 |
| B-16 | 正式站備份＋監控 | source of truth 與 RPO、WAL 封存與 PITR（`archive_command` 在寫入路徑、`archive_timeout`）、故障範圍與最小權限（R2、token 分用途）、client-side 加密、pgBackRest 裝進自訂 image（CI path filter、Dependabot 忽略大版本）、bucket lock 為什麼鎖不住會改寫自己的工具 → append-only vault、retention／queue-max／bundle／「一個地方只有一個刪除者」、collation 與 glibc、systemd timer 與 `set -euo pipefail`、還原演練（還原點、timeline、序列陷阱）、black-box／white-box、死人開關 | P4-06 |
| B-19 | 匿名建立短網址（限時、限量） | 「匿名」的定義（沒帶憑證 vs 憑證無效，RFC 6750）、自訂授權規則（`AuthorizationManager`、`AnonymousAuthenticationToken`）、fail-closed 開關放在授權規則、同一個定義在限流與授權兩處一致（policy 順序）、強制期限與注入 `Clock`、`@DurationMin`／`@DurationMax` 啟動驗證、401 `login-required`＋`WWW-Authenticate`、全站額度（token bucket 的 C＋R 保證、port＋adapter 讓 fail open／closed 留在 adapter、429 不給 `Retry-After`、`AtomicLong` 限量 WARN）、建立時記 log 供追查（重建容器會丟 log）、OpenAPI「登入可有可無」（`OperationCustomizer`）、release toggle 與部署驗收、runbook 的緊急關閉與下架 | B-17, P4.5-01, P4.5-03（P4.5-02 建議） |

> B-07 建議拆 2–3 堂：①純概念（協議與角色，零 code）→ ②Spring 接線 → ③帳號連結
> 與 token 策略設計。與 B-01（refresh token）有天然銜接點。
