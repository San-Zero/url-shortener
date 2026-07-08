# 📂 PROJECT-NOTES — url-shortener 專案專有知識庫

> 給導師（任何模型）的專案脈絡。**每次開課前第一個讀的檔案。**
> 維護規則：資訊過時就地更新、錯誤就刪除——不要只往下追加。發現新決策或地雷時補進來。

## 學習者輪廓

- 目標：成為後端工程師。專案源起與技能清單見 `docs/Claude-Essential backend developer skills.md`
- 程度：Intermediate（Phase 1–2 已完成且每個任務都有筆記；能討論 trade-off，適合往 Advanced 引導）
- 語言：繁體中文溝通；code、class 名、技術詞彙用英文
- 工作習慣：在 `dev` branch 開發、conventional commits（`feat(scope):` / `fix:` / `docs:` / `test:`）、
  學習節奏是「上課 → 自己實作 → 勾 checkbox」
- **鐵律：學習者自己寫 code。** 導師絕不編輯 `backend/src/**`（見 SKILL.md Teaching Quality Contract）

## 架構決策（已定案——教學時可以討論 trade-off，但不要推翻）

- **ID 生成：** 先 `SELECT nextval('urls_id_seq')` 拿 ID → Base62 encode → 單次 INSERT。
  無碰撞、跨實例 race-free、code 最短。完整的替代方案比較在 `README.md`（面試等級素材，值得反覆引用）
- **六角架構：** `domain`（model + port，零 Spring 依賴）→ `application`（service + dto）→
  `infrastructure`（JPA adapter、Redis、security）→ `interfaces`（REST controller）
- **快取：** write-on-read（cache-aside），key 為 `url:{code}`，TTL = min(URL 剩餘壽命, 預設 12h)
- **Redirect 用 302 not 301：** 保留未來統計每次點擊的可能（301 會被瀏覽器快取、跳過 server）
- **Alias 與 shortCode 共用查詢命名空間：** 建立時查兩欄（`existsByCustomAlias || existsByShortCode`），
  redirect 先查 `short_code` 再查 `custom_alias`
- **唯一性競態處理模式：** 先 exists 檢查（friendly error）+ DB unique constraint 兜底
  （捕 `DataIntegrityViolationException` 轉 `DuplicateAliasException`）——這是本專案的標準做法

## 已知地雷與設計債（教案素材；細節、教學切入問題、驗收標準見 `docs/code-review-2026-07-08.md`）

- `GET /api/urls/**` permitAll 與 P3 stats / P4 dashboard 相撞；redirect 該搬根路徑 → **P2.5-01（§F1）**
- `application.yaml` 的 `logging:` 巢狀在 `spring:` 底下 → 整段靜默失效 → **P2.5-02（§F2）**
- `RateLimitFilter`：`getRemoteHost()`、子字串路徑比對、`@Component` Filter 雙重註冊 → **P2.5-03（§F3）**
- `@URL` 擋不住 `file:`/`ftp:`；`@Future` 只在 controller 邊界生效（service 直呼不驗）→ **P2.5-04（§F4）**
- `short_code` 的 UNIQUE constraint 已隱含 index，`idx_urls_short_code` 是重複索引；
  修正必須用 V2 migration（migration append-only）→ **P2.5-05（§F5）**
- **cache hit 回傳只有兩個欄位的殘缺 `Url` 物件**（`UrlService.findByShortCode`）→
  P3-01 開工的第一個設計決策：cache value 是否升級為 JSON（要含 id、isActive）；
  P4-04 soft delete 還會需要 cache invalidation → **§F8**
- 過期 row 永遠留在 DB（備忘：`@Scheduled` 清理 job = Backlog B-03）
- `LoginResponse.refreshToken` 目前回空字串（假欄位）；refresh token 流程 = Backlog B-01

## 環境注意（WSL2 + Windows 磁碟）

- Repo 在 `/mnt/d`（DrvFs）：Gradle 建置慢是正常現象；曾產生 `bash.exe.stackdump` 垃圾檔
- 換行字元有歷史混亂（曾出現全 repo 47 檔假性 modified）；P2.5-06 會加 `* text=auto` 並 renormalize，
  完成後如再看到大量假 diff，先用 `git diff --ignore-cr-at-eol` 判斷是否為換行問題
- Docker Compose 服務：`postgres:16`（5432）、`redis:7`（6379）、`pgadmin`（5050）；
  app 本身尚未進 compose（P4-02）
- 測試：`./gradlew test`（整合測試用 Testcontainers singleton pattern，需要本機 Docker）

## 進度快照（2026-07-08；真實來源永遠是 `analysis.md` 的 checkbox）

- Phase 1、Phase 2：全部完成，`docs/learning/` 有 15 篇筆記（P1-09 併入 P1-08）
- 下一個前緣：**Phase 2.5 Hardening Sprint（P2.5-01 起）**，之後才進 Phase 3

## 交接紀錄

- **2026-07-08** — Claude Fable 5 完成 Phase 2 後全面 review（`docs/code-review-2026-07-08.md`），
  新增 Phase 2.5 與 Backlog、建立本檔案與 Teaching Quality Contract；此後導師模型改為 Opus 4.8。
  同日移除 `.agents/skills/` 重複副本，`.claude/skills/backend-tutor/` 為唯一正本。
