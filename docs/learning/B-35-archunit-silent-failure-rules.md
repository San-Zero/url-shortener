# 📚 學習筆記：用 ArchUnit 抓「不報錯的錯」

> **學習日期：** 2026-12-24
> **涵蓋主題：** B-35——`that()` 該挑什麼、檢查 annotation 的值、`classes()`／`noClasses()`／`methods()`、為什麼每條規則都要看它紅一次
> **學習者程度：** Intermediate

---

## 目錄
1. [規則的兩段：挑對象、檢查條件](#1-規則的兩段挑對象檢查條件)
2. [檢查 annotation 的值](#2-檢查-annotation-的值)
3. [規則和測試各抓什麼](#3-規則和測試各抓什麼)
4. [主題關聯圖](#4-主題關聯圖)
5. [建議的下一步](#5-建議的下一步)
6. [附錄：查證紀錄](#附錄查證紀錄)

---

## 名詞表

| 名詞 | 全名／中文 | 白話定義 | 出現在 |
|------|-----------|---------|--------|
| ArchUnit | 程式結構的測試工具 | 讀編譯後的 `.class` 檔，檢查類別和方法是否符合規則（見 P2.5-07 筆記） | §1 |
| `@Constraint` | Bean Validation 的標記 | 標在自訂 annotation 上，表示「這是一條驗證規則」 | §1 |
| `@Retention` | 保留期限 | 決定 annotation 保留到什麼時候。預設 `CLASS`：寫進 `.class`，但執行時用反射讀不到 | §1 |
| `DescribedPredicate` | ArchUnit 的自訂條件 | 一個回傳 `true`／`false` 的判斷，加一段會出現在錯誤訊息裡的說明 | §2 |
| `@Modifying` | Spring Data JPA 的標記 | 標在會改資料的 `@Query` 方法上（`UPDATE`、`DELETE`） | §2 |
| persistence context | 工作區 | Hibernate 在一個交易裡放物件的地方（見 B-01 筆記） | §2 |

---

## 1. 規則的兩段：挑對象、檢查條件

**核心概念**
`that()` 用「它是什麼」挑對象，`should()` 檢查「它有沒有做對」。

**運作原理**
- 要抓的錯是「整行 `@Retention` 漏寫」。如果用 `@Retention` 來挑，漏寫的類別第一關就被排除，規則永遠是綠的。
- `noClasses()` 會把 `should()` 反過來：符合條件的才算違規。「不准做」用 `noClasses()`，「一定要做到」用 `classes()`。
- `@Modifying` 標在方法上，所以要用 `methods()`。用 `classes()` 一個都挑不到。
- `that()` 一個都沒挑到時，ArchUnit 預設會變紅（`failed to check any classes`）。但「挑到了別的、漏了該挑的」不會有任何提示。

**實際應用**（假設 `SafeUrl` 漏寫 `@Retention`）

| `that()` 挑什麼 | `SafeUrl` 被挑到嗎 | 結果 |
|---|---|---|
| `validation` 套件裡的所有類別 | 有，但五個 `*Validator` 也被挑到 | 誤報五個 |
| 有 `@Retention` 的 | 沒有 | 綠，漏抓 |
| 有 `@Constraint` 的 | 有 | 紅，抓到 |

**常見誤解**
- ❌ 誤解：先挑有 `@Retention` 的，再檢查值是不是 `RUNTIME`。
- ✅ 正解：拿要檢查的東西來挑，出錯的就會被漏掉。

**一句話記憶法**
> `that()` 問身分，`should()` 問有沒有做對。

---

## 2. 檢查 annotation 的值

**核心概念**
`beAnnotatedWith(X.class)` 只檢查有沒有 `X`。要檢查裡面的值，就傳一個 `DescribedPredicate`。

**實際應用**
```java
// 📍 Where: backend/src/test/java/.../architecture/ArchitectureTest.java
// ⚠️ What to notice: 先確認是哪個 annotation，再讀它的值
private static final DescribedPredicate<JavaAnnotation<?>> retainedAtRuntime = DescribedPredicate.describe(
        "@Retention(RUNTIME)",
        annotation -> annotation.getRawType().isEquivalentTo(Retention.class)
                && annotation.as(Retention.class).value().equals(RetentionPolicy.RUNTIME));
```

- 只檢查「有沒有」的話，`@Retention(CLASS)` 會通過，但欄位沒有被驗證。
- 第一個參數是錯誤訊息裡的文字，留空的話，紅燈就看不出缺了什麼。
- 沒寫的屬性會讀到預設值：`@Modifying` 不寫 `clearAutomatically` 等於 `false`，規則照樣會紅。

**命名**
判斷的名字要說出它檢查什麼：`retainedAtRuntime`，不是 `markedForRetention`（沒說到 `RUNTIME`，`marked for` 又像「預定之後要做」）。

---

## 3. 規則和測試各抓什麼

**核心概念**
測試驗證某個方法的行為，規則檢查所有同類的寫法，包括還沒寫出來的。

把 `clearAutomatically` 改成 `false` 的實驗：

| 方法 | 原本的測試 | 新規則 |
|---|---|---|
| `markUsed` | 紅 | 紅 |
| `revokeFamily` | 紅 | 紅 |
| `deleteExpiredBefore` | 綠，沒抓到 | 紅 |

**設計權衡**

| 優點 | 缺點 |
|------|------|
| 新增的方法自動被檢查，不需要有人記得寫測試 | 只看寫法，不證明行為正確 |
| 幾秒就跑完，不需要資料庫 | 規則本身寫錯可能永遠是綠的，所以要看它紅一次 |

**常見誤解**
- ❌ 誤解：規則是綠的，就代表有保護。
- ✅ 正解：綠燈也可能是沒挑到該挑的。故意改壞一次、看到它點名那個類別或方法，才算驗證過。

**一句話記憶法**
> 沒紅過的規則，不知道有沒有在工作。

---

## 4. 主題關聯圖

```
P4.6-02 漏寫 @Retention ───► rule 1: classes() + @Constraint ──┐
                                                               ├─► ./gradlew check ─► CI
B-01 工作區的舊物件 ───────► rule 2: methods() + @Modifying ───┘
                                                                         │
                                          B-33：擋「改了已套用的 migration」◄─┘ 同一招
```

---

## 5. 建議的下一步

1. **實作（下一個任務）：** B-33，在 CI 擋下修改已套用 migration 的 PR。之後才是 B-25（停權帳號），它可能會新增 migration 和 `@Modifying` 方法。
2. **閱讀：** [ArchUnit User Guide](https://www.archunit.org/userguide/html/000_Index.html)
3. **思考：** B-33 的檢查要是選錯比對基準，也會永遠是綠的。該怎麼看它紅一次？

---

## 附錄：查證紀錄

- **版本：** ArchUnit 1.5.1、spring-data-jpa 4.1.3
- **導師查證：** 暫存專案試過漏寫 `@Retention`、`@Retention(CLASS)`、`@Modifying` 不寫參數和寫 `false`，都會紅；`that()` 沒挑到任何類別也會紅。§3 後兩列在暫存副本用加規則前的 376 個測試跑出來。
- **學習者實測：** 刪掉 `SafeUrl` 的 `@Retention`，規則一變紅；`markUsed` 改成 `false`，規則二變紅並點名該方法。還原後 `./gradlew check` 378 個測試全過。
- **看完整訊息：** 終端機只印 `AssertionError`，違規清單在 `build/test-results/test/*ArchitectureTest.xml` 或 HTML 報告。

---

*此筆記由 Backend Tutor（Socratic Teaching Session）生成。*
