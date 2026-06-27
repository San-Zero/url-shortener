# P1-06 學習筆記：Base62 編碼器

## 核心問題

> 如何把資料庫的 auto-increment `id`（Long）轉換成一個短字串（short code）？

---

## 為什麼選 Base62？

| 方案 | 優點 | 缺點 | 適合短網址？ |
|------|------|------|------------|
| **Base62** ✅ | 無碰撞、可逆、碼短 | 可預測（連續 id） | ✅ |
| Base64 | 更短 | `+`, `/` 不適合 URL | ⚠️ 需處理 |
| Hash 截斷（MD5） | 不可預測 | 有碰撞風險，需複雜處理 | ⚠️ |
| UUID | 全域唯一 | 36 個字元，太長 | ❌ |

---

## Base62 原理

字元集（62 個 URL 安全字元）：

```
"abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789"
  [0]='a'                   [25]='z' [26]='A'              [61]='9'
```

演算法：**除以 62 取餘數**，與十六進制原理相同，只是基底從 16 變成 62。

```
encode(62) 手動計算：
  62 % 62 = 0  → 'a',  id → 1
   1 % 62 = 1  → 'b',  id → 0
  反轉 → "ba"  ← 第一次進位！
```

---

## 分層決策

```
「不依賴外部技術的純計算」→ domain/util/
```

| 類別 | 路徑 | 理由 |
|------|------|------|
| `Url.java` | `domain/model/` | 業務實體 |
| `UrlRepository.java` | `domain/port/` | 對外依賴的抽象 |
| `Base62Encoder.java` | **`domain/util/`** | 純計算工具，零外部依賴 |
| `JpaUrlRepositoryAdapter.java` | `infrastructure/persistence/` | 依賴 Spring、JPA |

---

## 錯誤處理原則

```
「這個情況在正常業務流程中會發生嗎？」
         ↓ 是                    ↓ 否
   Optional / 預設值          拋出例外（IllegalArgumentException）
  (findByShortCode 查無結果)  (id 傳入 0 或負數)
```

- **PostgreSQL auto-increment 從 1 開始**，所以 `id <= 0` 屬於「不應發生的呼叫方 bug」→ 拋出例外。
- 用 **Javadoc `@throws`** 告知呼叫方例外契約（contract）。

---

## 實作成果

**`domain/util/Base62Encoder.java`**

```java
public final class Base62Encoder {

    private static final String ALPHABET =
        "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789";
    private static final int BASE = ALPHABET.length(); // 62

    private Base62Encoder() {}

    /**
     * @param id the auto-incremented database ID (must be > 0)
     * @return a Base62-encoded short code string
     * @throws IllegalArgumentException if id is zero or negative
     */
    public static String encode(long id) {
        if (id <= 0)
            throw new IllegalArgumentException("id must be positive");

        StringBuilder sb = new StringBuilder();
        while (id > 0) {
            sb.append(ALPHABET.charAt((int) (id % BASE)));
            id /= BASE;
        }
        return sb.reverse().toString();
    }
}
```

---

## 測試邊界案例

| id | 意義 | 預期結果 |
|----|------|---------|
| `1` | 最小合法 id | `"b"` |
| `61` | 最大單字元碼（62 進位的個位數上限） | `"9"` |
| `62` | **第一次進位**（最重要的邊界！） | `"ba"` |
| `0` | 非法輸入 | `IllegalArgumentException` |
| `-1` | 非法輸入 | `IllegalArgumentException` |

> **為什麼 `encode(62)` 最重要？**
> 它是「第一次需要兩個字元」的數字，任何 `reverse()` 或索引計算的 bug 都會在這裡現形。
> 類比十進制：`10` 是第一個需要兩位數表示的數字。

---

## Gradle 常用指令

```bash
# 執行所有測試
.\gradlew test

# 執行單一測試類別
.\gradlew test --tests "*.Base62EncoderTest"

# 編譯 + 測試 + 打包
.\gradlew build
```

---

## 下一步：P1-07 UrlService

- `UrlService` 呼叫 `UrlRepository.save()` 取得 auto-increment `id`
- 再呼叫 `Base62Encoder.encode(id)` 產生 short code
- 關鍵問題：`UrlService` 如何依賴 `UrlRepository`？（提示：依賴注入）
