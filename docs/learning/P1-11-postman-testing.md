# 📚 學習筆記：Postman 手動測試與 HTTP 除錯

> **學習日期：** 2026-06-27
> **涵蓋主題：** P1-11 Postman 手動測試、302 redirect 驗證、DB constraint bug 修正、@Transactional、錯誤不暴露給前端
> **學習者程度：** Intermediate

---

## 目錄

1. [手動測試的價值：單元測試抓不到什麼](#1-手動測試的價值單元測試抓不到什麼)
2. [Postman 自動跟隨 redirect——你看到的不是真相](#2-postman-自動跟隨-redirect你看到的不是真相)
3. [302 vs 301：為什麼 URL Shortener 選 302](#3-302-vs-301為什麼-url-shortener-選-302)
4. [空字串 vs NULL：UNIQUE constraint 的陷阱](#4-空字串-vs-nullunique-constraint-的陷阱)
5. [@Transactional：兩次 save 要嘛全成功、要嘛全回滾](#5-transactional兩次-save-要嘛全成功要嘛全回滾)
6. [錯誤不暴露給前端：Server Log 才是除錯工具](#6-錯誤不暴露給前端server-log-才是除錯工具)
7. [主題關聯圖](#7-主題關聯圖)
8. [建議的下一步](#8-建議的下一步)

---

## 1. 手動測試的價值：單元測試抓不到什麼

---

**核心概念**
單元測試用 mock 隔離依賴，所以 DB constraint 根本不存在；手動測試打到真實 DB，才會觸發真實約束。

**運作原理**
- `UrlServiceTest` 用 `mock(UrlRepository.class)` 取代真實 DB
- `mockRepo.save()` 永遠回傳你設定的值，不管 `createdAt` 是不是 null
- 真實 PostgreSQL 執行 `INSERT` 時，`NOT NULL` constraint 立刻爆炸

**本次實際發現的 bug**

| Bug | 為什麼單元測試沒抓到 |
|-----|---------------------|
| `created_at` 未設定 → null | mock 不做 DB insert，無 constraint 檢查 |
| `custom_alias = ""` 違反 UNIQUE | mock 不知道 DB 的 unique index |
| 兩次 save 沒有 `@Transactional` | mock 沒有 transaction 語意 |

**一句話記憶法**
> 單元測試測的是「邏輯正確嗎」，手動測試測的是「系統真的能跑嗎」——兩者缺一不可。

---

## 2. Postman 自動跟隨 redirect——你看到的不是真相

---

**核心概念**
Postman 預設會自動跟隨 redirect，直接顯示最終頁面的 200，讓你看不到伺服器真正回的 302。

**實際發生的 HTTP 對話**
```
你以為：Client → Server → 200 + HTML

實際上：
  Client → GET /api/urls/k → Server
  Server → 302 Found + Location: https://example.com
  Client → GET https://example.com → example.com
  example.com → 200 + HTML
```

**怎麼看到真正的 302**
Postman → Settings → 關掉 **"Automatically follow redirects"** → 重送 request

關掉之後你能觀察到：
- Status: `302 Found`
- Header: `Location: https://example.com`
- Body: 空（redirect response 沒有 body）

**一句話記憶法**
> Postman 預設幫你省事，但省掉了你需要看的那一層——除錯時要親眼看到每一個 hop。

---

## 3. 302 vs 301：為什麼 URL Shortener 選 302

---

**核心概念**
301 被瀏覽器永久快取，302 每次都回到伺服器——URL Shortener 需要可修改的短網址，所以 302 更安全。

**對照表**

| | 301 Moved Permanently | 302 Found |
|---|---|---|
| 瀏覽器快取 | 永久快取，下次不再問伺服器 | 不快取，每次都打伺服器 |
| 原始 URL 可否修改 | ❌ 快取後修改無效 | ✅ 隨時可改 |
| 流量是否經過服務 | ❌ 快取後直接走，無法統計 | ✅ 每次都過，可做 click 追蹤 |
| 速度 | 快取後更快 | 每次多一個 hop |

**實際應用**
```java
// 📍 Where: UrlController.java:38
// 🎯 Why: 302 讓原始 URL 可被修改、流量可追蹤
// ⚠️ What to notice: HttpStatus.FOUND = 302，非 MOVED_PERMANENTLY = 301

return ResponseEntity
        .status(HttpStatus.FOUND)
        .location(URI.create(url.getOriginalUrl()))
        .build();
```

**一句話記憶法**
> 301 把控制權永遠讓給瀏覽器，302 讓服務保持主導權——URL Shortener 的業務需要主導權。

---

## 4. 空字串 vs NULL：UNIQUE constraint 的陷阱

---

**核心概念**
PostgreSQL UNIQUE constraint 把空字串 `""` 當一個真實值——兩筆 `""` 衝突；但 `NULL` 不等於任何 `NULL`，多筆都允許。

**PostgreSQL 行為**

| `custom_alias` 值 | 第一筆 | 第二筆 |
|------------------|--------|--------|
| `NULL` | ✅ | ✅（NULL ≠ NULL） |
| `""` | ✅ | ❌ UNIQUE violation |
| `"abc"` | ✅ | ❌ UNIQUE violation |

**根本原因**
Postman 送了 `"customAlias": ""` → Java 拿到空字串 `""` → 存進 DB → 第二次請求衝突。

**修法：服務層轉換**
```java
// 📍 Where: UrlService.generateShortUrl()
// 🎯 Why: 沒有填 alias 的請求，DB 應存 NULL 而非空字串
// ⚠️ What to notice: isBlank() 同時處理 null 和 ""

String alias = (request.getCustomAlias() == null || request.getCustomAlias().isBlank())
        ? null
        : request.getCustomAlias();
```

**常見誤解**
- ❌ 誤解：空字串和 NULL 在 DB 裡是一樣的
- ✅ 正解：空字串是真實值，會佔一個 UNIQUE slot；NULL 不佔

**一句話記憶法**
> DB 的 NULL 是「不知道」，`""` 是「知道，但是空的」——UNIQUE 只允許一個「空的」。

---

## 5. @Transactional：兩次 save 要嘛全成功、要嘛全回滾

---

**核心概念**
`generateShortUrl()` 有兩次 `save()`——若第一次成功、第二次失敗，沒有 `@Transactional` 就會留下殘留資料，永遠無法清除（除非手動刪 DB）。

**沒有 @Transactional 的問題**
```
第一次 save → DB commit ✅（id 拿到了）
Base62Encoder.encode(id) ...
第二次 save → 失敗 ❌

結果：DB 裡留著一筆沒有 shortCode 的 url——孤兒資料
```

**加上 @Transactional**
```java
// 📍 Where: UrlService.java
// 🎯 Why: 兩次 save 必須是原子操作，任一失敗就全部 rollback
// ⚠️ What to notice: 用 spring 的 @Transactional，不是 javax 的

@Transactional
public CreateUrlResponse generateShortUrl(CreateUrlRequest request) { ... }
```

**設計權衡**

| | 有 @Transactional | 無 @Transactactional |
|---|---|---|
| 兩次 save 失敗 | 全部 rollback，DB 乾淨 | 第一次 save 殘留 |
| 性能 | 略有 transaction 開銷 | 略快（但不安全） |
| 資料一致性 | ✅ 保證 | ❌ 可能不一致 |

**一句話記憶法**
> 兩個動作要當成一個動作看待——`@Transactional` 就是那個「要嘛一起、要嘛都不」的保證。

---

## 6. 錯誤不暴露給前端：Server Log 才是除錯工具

---

**核心概念**
API response 給 client 看乾淨的錯誤訊息；完整的 stack trace 寫進 server log，只有開發者看得到。

**問題：沒攔到的 exception 直接暴露**
```json
{
  "trace": "org.springframework.dao.DataIntegrityViolationException: could not execute statement...\n\tat com.urlshortener...",
  "status": 500
}
```
這暴露了：package 結構、框架版本、DB schema 細節——全是攻擊者想要的資訊。

**修法：GlobalExceptionHandler 加通用兜底**
```java
// 📍 Where: GlobalExceptionHandler.java（放在所有 handler 最後）
// 🎯 Why: 任何沒被其他 handler 攔到的 exception，都返回乾淨的 500
// ⚠️ What to notice: Exception.class 最廣泛，Spring 優先用更具體的 handler

@ExceptionHandler(Exception.class)
public ResponseEntity<ErrorResponse> handleUnexpected(Exception ex) {
    ErrorResponse body = ErrorResponse.builder()
            .status(HttpStatus.INTERNAL_SERVER_ERROR.value())
            .error("INTERNAL_ERROR")
            .message("An unexpected error occurred")
            .build();
    return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(body);
}
```

**Server Log 仍然完整**
Spring Boot 在 exception 發生時自動寫進 console log——開發者打開 IDE terminal 就能看到完整 stack trace，不需要靠 API response。

**設計原則**

| 對象 | 應該看到 | 不應該看到 |
|------|----------|------------|
| API Client | `{"error": "INTERNAL_ERROR"}` | stack trace、package 路徑 |
| 開發者 | console log 完整 stack trace | — |

**一句話記憶法**
> 錯誤細節屬於 server log，乾淨訊息屬於 API response——從 dev 就養成這個習慣，production 才不會出事。

---

## 7. 主題關聯圖

```
P1-08 UrlController              P1-09 Redirect
  POST /api/urls → 201              GET /api/urls/{code} → 302
        │                                    │
        ▼                                    ▼
  P1-11 Postman 手動測試
        │
        ├── 發現 Bug #1: createdAt null
        │     → UrlService builder 需加 .createdAt(ZonedDateTime.now())
        │
        ├── 發現 Bug #2: customAlias "" 違反 UNIQUE
        │     → 服務層轉換空字串為 null
        │
        ├── 發現 Bug #3: @Transactional 缺失
        │     → 兩次 save 加 @Transactional 保原子性
        │
        └── 發現 Bug #4: 錯誤暴露給前端
              → GlobalExceptionHandler 加 Exception.class 兜底

手動測試 vs 單元測試：
  單元測試（mock）  → 驗邏輯，抓不到 DB constraint
  手動測試（真實）  → 驗整合，抓真實 DB/HTTP 行為

HTTP redirect 觀察：
  Postman 預設   → 自動跟隨 302，看到 200
  關閉自動跟隨   → 看到真正的 302 + Location header
```

---

## 8. 建議的下一步

1. **實作（P2-01）：** 實作 `UserService`——使用者註冊與登入、BCrypt 密碼雜湊
2. **閱讀：** [Spring @Transactional 文件](https://docs.spring.io/spring-framework/reference/data-access/transaction/declarative/annotations.html)——了解 propagation 和 rollback 規則
3. **思考（P2-10）：** 這次的 DB constraint bug，如果用 Testcontainers 起真實 PostgreSQL 跑整合測試，能在 CI 就被抓到嗎？和目前的 MockMvc 單元測試相比，代價和收益是什麼？

---

*此筆記由 Backend Tutor（Socratic Teaching Session）生成。*
