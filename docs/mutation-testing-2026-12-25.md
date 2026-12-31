# 🧬 B-37 Mutation testing 紀錄（2026-12-25）

> **狀態：** 測試跑完、結果分類完。還沒補測試，也還沒決定要不要放進 CI。
> **基準：** `d915479`，在 scratchpad 的副本上跑；專案的程式碼和 `build.gradle.kts` 都沒有改。
> **範圍：** `domain`、`application`。其他套件沒有測。

## 回來先做這些

- [ ] 補測試 1：過期的連結要回 `410`，而且不寫入快取
- [ ] 補測試 2：alias 和現有短碼相同時，要回 `409`
- [ ] 補測試 3：沒送 `originalUrl` 時，要回 `400`
- [ ] 補測試 4：停用不存在的 code 時，要回 `404`
- [ ] 決定死碼 `Url.isAvailable()` 要不要刪
- [ ] 決定 PIT 要不要放進 CI（建議在最後一節）

每個新測試都要看它紅一次：照下表改壞那一行，確認測試失敗，再改回來。

## 結果

- **PIT，只用單元測試：** 39 秒，196 個 mutant，抓到 154 個（79%）；24 個有執行到但沒抓到，18 個沒有執行到。行覆蓋率是 96%。
- **人工複驗：** 從沒抓到的裡面挑出 21 個改法，逐一用全部測試（含整合測試）再跑，每個約 1 分鐘。抓到 8 個，**13 個仍然沒有任何測試變紅**。

## 13 個倖存的 mutant

### 缺測試，要補（5 個，對應 4 個測試）

| 改壞的地方 | 正式環境會發生什麼 | 為什麼測試沒抓到 |
|---|---|---|
| `UrlService.java:182` 拿掉過期檢查 | 過期的連結照樣轉址 | `RedirectControllerTest` 的 `410` 是 mock 直接丟例外，沒有經過真的判斷 |
| `UrlService.java:98` 拿掉 `existsByShortCode(alias)` | 建立 alias 成功，但打開後會到別人的網址（轉址先查 short code） | 只測了反方向：產生短碼時避開現有 alias。**跨欄位沒有資料庫約束，這行是唯一的防線** |
| `SafeUrlValidator.java:18` 拿掉 `null` 檢查 | 沒送 `originalUrl` 時，應該會從 `400` 變成 `500`（從程式碼推論） | 沒有測試送出缺少 `originalUrl` 的請求 |
| `MaxUrlLengthValidator.java:19` 同上 | 同上 | 同一個測試就能涵蓋兩個 |
| `UrlService.java:209` 不丟 `UrlNotFoundException` | 停用不存在的 code 時，應該會從 `404` 變成 `500`（從程式碼推論） | 只測了擁有者和非擁有者，沒測 code 不存在 |

### 可補可不補（5 個）

| 改壞的地方 | 說明 |
|---|---|
| `UrlService.java:106`：永遠不 log、每次都 log（2 個） | 匿名額度用完的 WARN。每次都 log 的話，log 量由攻擊者決定 |
| `ClickService.java:32`：同樣 2 個 | 點擊被丟棄的 WARN，同上 |
| `UrlService.java:146` 一律當成 alias 重複 | 沒有 alias 時的寫入失敗會被誤報成 `409`，和 B-10 有關，到時一起處理 |

### 不用補（3 個）

| 改壞的地方 | 說明 |
|---|---|
| `UrlService.java:98` 拿掉 `existsByCustomAlias(alias)` | 資料庫的唯一約束會擋下，一樣回 `409`；這行只是提早檢查 |
| `UrlService.java:86` 拿掉 `isBlank()` | 空白的 alias 已經被 `@Pattern` 擋下，走不到這裡 |
| `Url.java:30` `isAvailable()` | 死碼，沒有任何地方呼叫；之前的審查也提過 |

## 被整合測試抓到的 8 個

單元測試沒抓到，但整合測試有，不用補：

- alias 的 `null` 檢查
- 匿名建立的 log（永遠不記、每次都記，共 2 個）
- 快取沒命中時的轉址結果
- 沒有到期日的連結
- `UserService.findById`
- `AuthService` 撤銷前的 `lockValidTokens`
- 密碼剛好 72 bytes

**其餘沒有複驗：** `toString` 改成空字串（3 個，遮罩仍有效）、`SafeUrlValidator.java:39` 的 `isEmpty()`、`AuthService.java:99` 的防禦性例外。判斷都不用補。

## 怎麼重跑

PIT 可以配 JUnit 6.0.3 和 Gradle 9.9.4，但一定要加 `addJUnitPlatformLauncher = false`。不加的話，plugin 會帶進舊的 launcher 1.14.4，所有測試都失敗，錯誤是 `NoSuchMethodError: ExecutionRequest.create`。

在副本的 `build.gradle.kts` 加上：

```kotlin
plugins {
    id("info.solidsoft.pitest") version "1.19.0"
}

pitest {
    pitestVersion = "1.31.1"
    junit5PluginVersion = "1.2.3"
    addJUnitPlatformLauncher = false
    targetClasses = setOf("com.urlshortener.backend.domain.*", "com.urlshortener.backend.application.*")
    // 單元測試分散在三個套件；只寫前兩個會漏掉 service 的測試
    targetTests = setOf(
        "com.urlshortener.backend.domain.*",
        "com.urlshortener.backend.application.*",
        "com.urlshortener.backend.service.*",
    )
    mutators = setOf("STRONGER")
    threads = 8
    outputFormats = setOf("XML", "HTML")
    timestampedReports = false
}
```

執行 `./gradlew pitest`，報告在 `build/reports/pitest/index.html`。

## 要不要放進 CI（建議，等你決定）

**建議先不設門檻，在每個 phase 結束時手動跑一次。**

- 只用單元測試時，有些沒抓到的其實已被整合測試涵蓋，分數會誤導人。
- 連整合測試一起跑太慢：這次一個 mutant 約 1 分鐘。
- 有價值的是逐一看倖存的 mutant，不是分數。
