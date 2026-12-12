# 📚 學習筆記：前端前置作業（Phase 5 的四個決定）

> **學習日期：** 2026-12-12
> **涵蓋主題：** 前端網址與跨來源（問題 1）、token 存放與 CSRF（問題 2）、多分頁同時換新（問題 3）、分工與拆任務（問題 4）
> **學習者程度：** Intermediate
> **對應任務：** 這堂課的產出是 `docs/url-shortener-analysis.md` 的 Phase 5（P5-01～P5-07）。

---

## 目錄
1. [前端放在哪個網址](#1-前端放在哪個網址)
2. [token 存在瀏覽器的哪裡](#2-token-存在瀏覽器的哪裡)
3. [多分頁同時換新](#3-多分頁同時換新)
4. [分工與任務](#4-分工與任務)
5. [主題關聯圖](#5-主題關聯圖)
6. [建議的下一步](#6-建議的下一步)

---

## 名詞表

| 名詞 | 全名／中文 | 白話定義 | 出現在 |
|------|-----------|---------|--------|
| origin | 來源 | 網址的「協定＋主機名稱＋port」；三樣都相同才算同一個來源 | §1 |
| Same-Origin Policy | 同源政策 | 瀏覽器的規則：網頁上的 JavaScript 可以向別的來源發請求，但讀不到回應，除非對方允許 | §1 |
| CORS | Cross-Origin Resource Sharing，跨來源資源共用 | 後端用回應 header（`Access-Control-Allow-Origin` 等）告訴瀏覽器「哪些來源的網頁可以讀我的回應」 | §1 |
| preflight | 預檢請求 | 真正的請求之前，瀏覽器先送 `OPTIONS` 問後端「可以用這個方法、帶這些 header 過來嗎」；它不帶 `Authorization`、也不帶 cookie | §1 |
| allow-list | 允許清單 | 明確列出允許的值（例如來源），清單外的一律拒絕 | §1 |
| phishing | 釣魚 | 假冒可信的頁面，騙使用者輸入密碼等資料 | §1 |
| Universal SSL | Cloudflare 免費邊緣憑證 | 只涵蓋網域本身和第一層子網域（`sanzero.me`、`*.sanzero.me`） | §1 |
| XSS | Cross-Site Scripting，跨站腳本攻擊 | 攻擊者的 JavaScript 在**你的頁面上**執行（被植入的第三方套件、沒跳脫的使用者輸入）；同源政策擋不住它 | §2 |
| localStorage | 瀏覽器本機儲存 | 每個來源一塊鍵值儲存，關掉瀏覽器還在，同來源的 JavaScript 都能讀寫 | §2 |
| HttpOnly cookie | — | 瀏覽器照常自動帶上，但頁面上的 JavaScript 讀不到；只有後端能用 `Set-Cookie` 設定 | §2 |
| CSRF | Cross-Site Request Forgery，跨站請求偽造 | 別的網站的頁面讓使用者的瀏覽器對你的網站發請求；瀏覽器自動帶 cookie，後端以為是使用者自己發的 | §2 |
| SameSite | cookie 屬性 | 決定「從別的 site 發起的請求帶不帶這個 cookie」：`Strict` 一律不帶、`Lax` 只在點連結跳頁時帶、`None` 都帶（要 `Secure`） | §2 |
| site | — | 協定＋可註冊網域（這裡是 `sanzero.me`）；比 origin 寬：`url-app.sanzero.me` 和 `url.sanzero.me` 不同 origin、同一個 site | §2 |
| CSP | Content-Security-Policy，內容安全政策 | 伺服器宣告「這個頁面只准執行哪些來源的程式碼」，瀏覽器拒絕其他來源 | §2 |
| BFF | Backend for Frontend | 專為前端服務的一層後端，代替瀏覽器保管 token，瀏覽器只拿 session cookie | §2 |
| OWASP | Open Worldwide Application Security Project | 整理網站安全實務的開放社群 | §2 |
| Web Locks API | 瀏覽器內建的鎖 | 同一個來源的所有分頁共用同名的鎖，一次只有一個分頁拿得到，其他排隊 | §3 |
| API client | — | 前端裡專門呼叫後端的一層：帶 token、遇到 401 換新再重試、把錯誤轉成頁面看得懂的形式 | §4 |
| fallback | 後備 | 網址找不到對應的檔案時一律回 `index.html`，由前端決定顯示哪一頁 | §4 |
| grace period | 寬限期 | token 用掉後 N 秒內再被拿出來，不當成重放 | §3 |

---

## 1. 前端放在哪個網址

---

**核心概念**
前端要有自己的網址。和短連結共用 `url.sanzero.me` 會讓「頁面」和「短碼」搶同一批路徑，所以前端放在獨立子網域 `url-app.sanzero.me`，代價是要設定 CORS。

**運作原理**
- nginx 不連資料庫，只看得到請求本身（方法、路徑、header），所以它只能靠路徑字串分辨「頁面」和「短碼」。
- 今天 `GET /dashboard` 會被 app 當成短碼去查（符合 `[a-zA-Z0-9_-]+`）：沒有這個 alias 就是 404；有人先建了 alias `dashboard` 或 `login`，就是 302 到他的網站（釣魚）。「先問 app、404 才給頁面」也擋不住，因為 302 不是 404，會原樣轉回瀏覽器。
- 保留字清單只擋 alias 不夠：產生的短碼是 `Base62(序號)`，序號遲早拼出單字（`login` = 165,899,861）。以 `a` 開頭的字永遠不會產生（`a` 代表 0，前導 0 不寫）。
- 同源政策保護的是**使用者**，不是後端：curl 和攻擊者自己的伺服器根本不受它限制。它擋的是「惡意網站的程式借使用者的瀏覽器（和瀏覽器自動帶上的 cookie）讀資料」。
- 檢查 CORS 的是瀏覽器；後端只負責宣告允許誰。

**實際應用**

```
Short links + API: https://url.sanzero.me/abc123, /api/...
Frontend:          https://url-app.sanzero.me/...

browser (page on url-app.sanzero.me)
  1. OPTIONS /api/urls      (preflight: no Authorization, no cookie)
     today -> anyRequest().authenticated() -> 401 -> real request never sent
     needed -> answered before authentication, origin on the allow-list
  2. POST /api/urls         (real request, with Authorization)
     response must carry Access-Control-Allow-Origin: https://url-app.sanzero.me
```

後端要做的事（之後的任務）：`SecurityConfig` 讓預檢在驗證之前被回答；來源用 allow-list；開放 `X-Request-ID`、`Retry-After` 給 JavaScript 讀。`RateLimitFilter` 的規則都綁了方法，`OPTIONS` 不會被限流。

**設計權衡**

| 選項 | 優點 | 缺點 |
|------|------|------|
| 同網域＋前綴 `/app/...` | 不用 CORS | 網址多一段；要擋 alias `app` |
| 同網域＋保留字 | 網址最短 | 清單要上線前定死（alias 永不釋放）；產生的短碼也要跳過保留字 |
| **獨立子網域 `url-app.sanzero.me`（選這個）** | 短連結網域不跟頁面搶名字；業界常見（`bit.ly`／`app.bitly.com`、`dub.sh`／`app.dub.co`） | 要 CORS；每個 API 呼叫前多一次預檢（可用 `Access-Control-Max-Age` 快取）；多一個網域要部署 |
| `url.app.sanzero.me` | 辨識度 | 第二層子網域不在免費憑證內，要付費 |

**常見誤解**
- ❌ 誤解：nginx 可以查資料庫，看路徑是不是短碼。
- ✅ 正解：nginx 只有請求本身；要「查」就得問 app，而 app 的 302 會贏過頁面。
- ❌ 誤解：CORS 保護後端，不讓別人呼叫 API。
- ✅ 正解：它保護使用者；curl 不受限制。

**一句話記憶法**
> 短連結網域是公開承諾，頁面另外找家；搬出去的代價是 CORS。

---

## 2. token 存在瀏覽器的哪裡

---

**核心概念**
access token 放 JavaScript 變數，refresh token 放 HttpOnly cookie：XSS 讀不到 refresh token，攻擊只能在使用者的分頁開著時進行，而不是拿走一次 7 天的登入。

**運作原理**
- 換新的 token 沿用 family 的 `expires_at`，所以偷到 refresh token 最多用到登入後第 7 天；重放偵測要等**兩邊都用過**同一顆才觸發——使用者關掉瀏覽器不再換新，攻擊者就能安靜用滿 7 天。
- HttpOnly 擋的是「帶走」，不是「動手」：XSS 還是能叫瀏覽器帶著 cookie 去打 refresh，拿回應裡的 access token。
- cookie 會被自動帶上 → CSRF。`SameSite=Strict` 擋跨 site 的請求；但 SameSite 看 site 不看 origin，`blog.sanzero.me` 被攻破時照樣帶 cookie。
- 第二道防線：refresh／logout 要求自訂 header。HTML 表單送不出自訂 header（→ 401）；`fetch` 帶了會觸發預檢，CORS allow-list 只有 `url-app.sanzero.me` → 預檢失敗、真正的請求不送出。header 的值不是秘密，它只負責逼出預檢。
- 同一個預檢：在問題 1 是自己人要**通過**的關卡（CORS 要在驗證前回答），在這裡是其他人**過不了**的防線——都落在同一份 allow-list。

**實際應用**

```
POST /api/auth/login  -> 200 {"accessToken": "..."}        (no refreshToken in the body)
                         Set-Cookie: <refresh>; HttpOnly; Secure; SameSite=Strict; Path=/api/auth

page reload -> POST /api/auth/refresh  (cookie sent automatically + custom header)
            -> 200 {"accessToken": "..."} + Set-Cookie: <new refresh>
```

body 裡只要還有 refresh token，XSS 從回應就讀得到，HttpOnly 白做——這是選項 2 的成立條件，也是 JSON 契約的 breaking change（`smoke.sh` 改用 curl 的 cookie 檔）。

**設計權衡**

| 威脅 | localStorage | **記憶體＋cookie（選這個）** | BFF |
|------|------|------|------|
| XSS 帶走 refresh token（離線 7 天） | ❌ | ✅ | ✅ |
| XSS 帶走 access token（15 分鐘） | ❌ | ❌ | ✅ |
| XSS 在分頁開著時動手 | ❌ | ❌ | ❌ |
| 跨 site 的 CSRF | ✅（不用 cookie） | ✅ SameSite | 要另外做 |
| 同 site 子網域的 CSRF | ✅ | ✅ 自訂 header＋預檢 | 要另外做 |

第三列三個都擋不住：真正防 XSS 要讓攻擊程式跑不起來（輸出跳脫、套件管理、CSP）。BFF 比選項 2 多得到的只有第二列，代價是多一個伺服器元件。

**常見誤解**
- ❌ 誤解：HttpOnly cookie 就擋住了 XSS。
- ✅ 正解：它只擋 token 被帶走；XSS 在頁面上仍能借瀏覽器發請求。
- ❌ 誤解：`SameSite=Strict` 擋住所有別人的頁面。
- ✅ 正解：它看 site；同一個網域的其他子網域不受它限制。

**一句話記憶法**
> 存放位置決定被攻破後的損害有多大，防住 XSS 的是 CSP 和跳脫。

---

## 3. 多分頁同時換新

---

**核心概念**
access token 在記憶體、每個分頁各一份，refresh cookie 卻是共用的；兩個分頁同時換新會被當成重放而全部登出。前端用鎖讓 refresh 一次只跑一個，後端的重放偵測維持嚴格。

**運作原理**
- 兩個分頁同時拿 R1 換新：先到的拿到 R2；後到的送出已用過的 R1 → 重放 → 撤銷整個 family 所有**還有效**的 token → R2 也被撤銷 → 兩個分頁都登出。
- 加了鎖之後，後到的分頁要等前一個的回應（含 `Set-Cookie`）處理完才送，送出去的已經是 R2。
- 留下的洞：伺服器已經換新、回應在路上遺失 → 瀏覽器還拿著用過的 token → 下次換新被登出。

**實際應用**

```
tab A: lock -> POST /refresh (R1) -> Set-Cookie R2 -> unlock
tab B:   waits ...................................... lock -> POST /refresh (R2) -> R3
```

**設計權衡**

| 選項 | 優點 | 缺點 |
|------|------|------|
| **前端排隊（選這個）** | 後端不改，重放偵測維持嚴格 | 回應遺失的洞；前端漏包一處不會報錯 |
| 後端寬限期 | 回應遺失也不會登出 | 推翻 B-01 定案；N 秒內小偷的重放偵測不到；要重驗鎖與交易時序 |

選擇原因：誤登出的根源在客戶端同時發送，就在客戶端修。寬限期留給 B-01 的升級條件（使用者回報被誤登出）。業界兩種都有：Auth0 的 Reuse Interval 預設 0 秒、Okta 的 grace period 預設 30 秒。

**常見誤解**
- ❌ 誤解：只有後到的分頁會被登出。
- ✅ 正解：撤銷是整個 family，先到的分頁剛拿到的新 token 也還有效，所以一起被撤銷。

**一句話記憶法**
> cookie 大家共用，換新就要排隊。

---

## 4. 分工與任務

---

**核心概念**
前三個決定都落在前端與後端的交界層，所以那一層由學習者親手寫；UI 由導師寫、學習者審。

**實際應用**

| 任務 | 內容 | 誰寫 |
|---|---|---|
| P5-01 | 後端 CORS（allow-list、預檢在驗證前、允許 cookie、開放 header） | 學習者 |
| P5-02 | 後端 refresh cookie（body 拿掉 refresh token、自訂 header、logout 清 cookie、`smoke.sh`） | 學習者 |
| P5-03 | 前端骨架（框架、CI、Dependabot） | 導師寫、學習者審 |
| P5-04 | API client 與登入流程（記憶體、換新重試、Web Locks、problem `type`） | 學習者 |
| P5-05 | 頁面（登入、我的連結、建立、統計、停用） | 導師寫、學習者審 |
| P5-06 | 部署 `url-app.sanzero.me`（託管、DNS、憑證、CSP、fallback、runbook） | 開課時問 |
| P5-07 | 正式站開啟匿名連結 | 開課時問 |

**設計權衡**

| 選項 | 優點 | 缺點 |
|------|------|------|
| 全部自己寫 | 全端都熟 | 時間花在框架、樣式，和後端無關 |
| 全部導師寫 | 最快 | 今天的三個決定沒有親手實作 |
| **混合（選這個）** | 親手寫最值得的那一層 | 要學一點 TypeScript 與 `fetch`；UI 細節不熟 |

**一句話記憶法**
> 決定落在哪一層，就親手寫哪一層。

---

## 5. 主題關聯圖

```
B-01 refresh rotation (replay -> revoke family)
        |
        v
P1 frontend on url-app.sanzero.me ---> needs CORS (P5-01)
        |                                   |
        v                                   v
P2 refresh token in HttpOnly cookie --> custom header + preflight
   (P5-02)                               blocks same-site CSRF
        |
        v
P3 cookie shared by tabs ---> Web Locks around refresh (P5-04)
        |
        v
P4 learner writes P5-01/02/04, tutor writes UI (P5-03/05)
        |
        v
P5-06 deploy (CSP) -> P5-07 anonymous links on -> B-03 purge job
```

---

## 6. 建議的下一步

1. **實作：** P5-01（CORS）。先想好：本機開發的來源是哪一個？allow-list 怎麼依環境切換？
2. **閱讀：** MDN〈Cross-Origin Resource Sharing (CORS)〉；OWASP〈Cross-Site Request Forgery Prevention Cheat Sheet〉的 custom request headers 一節。
3. **思考：** 選項 2 擋不住「XSS 在分頁開著時動手」。CSP 要怎麼寫，才不會因為前端框架需要 inline script 而被迫放寬？

---

## 附錄：查證紀錄

- **導師查證：** `docker/nginx/default.conf` 只有 `location /`；`app.short-code.pattern` 與 alias 的 `@Pattern` 都是 `[a-zA-Z0-9_-]+`；`RedirectController` 查不到回 404 `/problems/url-not-found`；`SecurityConfig` 的規則順序（`OPTIONS` 落到 `anyRequest().authenticated()`）與 `csrf` 關閉；`RateLimitFilter` 七條規則都綁方法；`AuthController` 的 login／refresh 回 `TokenResponse(accessToken, refreshToken)`，refresh／logout 從 body 讀；`docs/deploy.md` 的 Origin CA 憑證只發給 `url.sanzero.me`。
- **計算：** 用 `Base62Encoder` 的字母表反推：`login` = 165,899,861、`links` = 164,496,930、`stats` = 270,503,476；`api`、`app` 以 `a`（= 0）開頭，永遠不會被產生。本機 `urls_id_seq` 當時是 172。
- **未實測（實作任務時驗證）：** 瀏覽器的預檢行為、`SameSite` 在子網域之間的行為、Web Locks 排隊的時序。

---

*此筆記由 Backend Tutor（Socratic Teaching Session）生成。*
