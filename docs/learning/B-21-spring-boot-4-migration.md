# 📚 學習筆記：Spring Boot 3.5 → 4.1 遷移（進行中）

> **學習日期：** 2026-12-04 起
> **涵蓋主題：** B-21 — 目標版本與部署時機、Boot 4 模組化、Flyway 改用 starter
> **學習者程度：** Intermediate
> **狀態：進行中**（Step 1／5 完成；名詞表、關聯圖、下一步、附錄在任務完成時補齊）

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
