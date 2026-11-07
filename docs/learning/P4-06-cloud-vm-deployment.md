# 📚 學習筆記：部署到雲端 VM（上）——反向代理與 proxy 後面的 client IP

> **學習日期：** 2026-11-07（Step 1–2；Step 3–6 完成後補在本篇後半）
> **涵蓋主題：** P4-06 Step 1–2：為什麼要 reverse proxy、Nginx vs Caddy、容器網路（listen vs publish、容器裡的 localhost）、
> proxy 後面的 client IP 與信任模型、`server.forward-headers-strategy: native`（Tomcat `RemoteIpValve`）、XFF 覆蓋 vs 附加、
> Cloudflare 橘色雲與 Nginx `realip`、requestId 往哪個方向流
> **學習者程度：** 雲端是新手（很久以前開過 VM），會一點 Linux；Spring／Docker 是 Intermediate（P4-01、P4-02 做過 image 與 compose）
>
> **成果：** `e1c2fb0` `feat(deploy): put nginx in front of the app and trust forwarded client IPs`、
> `bda0f90` `docs: describe the nginx proxy and client-IP trust chain, add B-12`（全套 165 綠＋`spotlessCheck`）

---

## 目錄
0. [整條線（先看這張）](#0-整條線先看這張)
1. [為什麼要在 app 前面放 proxy](#1-為什麼要在-app-前面放-proxy)
2. [選哪個 proxy：Nginx vs Caddy](#2-選哪個-proxynginx-vs-caddy)
3. [容器網路：listen vs publish、容器裡的 localhost](#3-容器網路listen-vs-publish容器裡的-localhost)
4. [proxy 後面的 client IP：問題與信任模型](#4-proxy-後面的-client-ip問題與信任模型)
5. [app 這一側：`forward-headers-strategy: native`](#5-app-這一側forward-headers-strategy-native)
6. [Nginx 這一側：XFF 要覆蓋還是附加](#6-nginx-這一側xff-要覆蓋還是附加)
7. [Cloudflare 橘色雲與 `realip`](#7-cloudflare-橘色雲與-realip)
8. [requestId 往哪個方向流](#8-requestid-往哪個方向流)
9. [這堂課踩到的地雷](#9-這堂課踩到的地雷)
10. [決策總表](#10-決策總表)
11. [主題關聯圖](#11-主題關聯圖)
12. [建議的下一步](#12-建議的下一步)

---

## 名詞表

本篇第一次出現的專有名詞與縮寫。舊筆記定義過的詞寫「見 [筆記檔名]」。

| 名詞 | 全名／中文 | 白話定義 | 出現在 |
|------|-----------|---------|--------|
| VM | Virtual Machine，虛擬機 | 雲端業者租給你的一台遠端電腦 | §0 |
| SSH | Secure Shell | 從本機登入遠端機器的加密終端機連線 | §0 |
| reverse proxy | 反向代理 | 擋在 app 前面替它接外部連線、再轉給 app 的程式（例：Nginx、Caddy） | §1 |
| TLS | Transport Layer Security | 讓 HTTP 變成 HTTPS 的加密層；伺服器要有一張「證明我是這個網域」的憑證 | §1 |
| firewall rule | 防火牆規則 | 雲端業者那一層的規則，決定網際網路能連到 VM 的哪些 port（AWS 叫 security group） | §0 |
| domain／DNS | 網域／Domain Name System | 網域是 `example.com` 這種名字；DNS 把網域翻成 IP | §0 |
| Let's Encrypt | — | 免費、可自動發 HTTPS 憑證的機構；憑證目前 90 天過期 | §1 |
| certbot | — | Let's Encrypt 官方推薦的申請、續約憑證工具（Nginx 要搭配它） | §2 |
| Caddyfile | — | Caddy 的設定檔 | §2 |
| listen | 聽 | 程式在自己所在的機器上開一個 port 等連線 | §3 |
| publish | 發布 | compose `ports:` 做的事：在**主機**上開一個口，接到容器的 port | §3 |
| XFF | `X-Forwarded-For` | proxy 轉送時附上「原本 client IP」的 header；任何人都能自己加 | §4 |
| valve | 閥 | Tomcat 自己的攔截器，排在所有 servlet filter 之前 | §5 |
| `RemoteIpValve` | — | Tomcat 的 valve：直接連進來的 IP 在信任清單上，才用 XFF 取代 `getRemoteAddr()` | §5 |
| `internal-proxies` | 信任清單 | `RemoteIpValve` 視為「自己的 proxy」的 IP；Boot 預設＝私有網段的 regex | §5 |
| regex | regular expression，正規表示式 | 用規則描述字串的寫法（例：`172\.1[6-9]\..*`） | §5 |
| CIDR | — | IP 範圍的寫法：`104.16.0.0/13`＝前 13 個 bit 相同的所有 IP | §7 |
| RFC 5737 | — | 保留給文件和範例使用的 IP 範圍（例：`203.0.113.0/24`），不會撞到真的機器 | §5 |
| `$remote_addr` | — | Nginx 變數：直接連線的來源 IP（`realip` 會換掉它） | §6 |
| `$proxy_add_x_forwarded_for` | — | Nginx 變數：client 送來的 XFF 後面加上 `, $remote_addr` | §6 |
| origin | 源站 | 真正提供服務的機器（這裡是 VM），相對於前面的 CDN | §7 |
| DDoS | Distributed Denial of Service，分散式阻斷服務攻擊 | 大量機器同時灌流量把服務打掛 | §7 |
| `CF-Connecting-IP` | — | Cloudflare 轉送時加上的 header，只有一個值：連到 Cloudflare 的 client IP | §7 |
| `realip` | `ngx_http_realip_module` | Nginx 模組：直接連進來的 IP 在 `set_real_ip_from` 清單上，才從指定 header 取出真實 IP | §7 |
| Full (strict)／Flexible | — | Cloudflare 到 origin 那一段的加密模式：Full (strict) 加密並驗憑證；Flexible 走明文 | §7 |
| `CF-Ray` | Ray ID | Cloudflare 給每個請求的編號，也顯示在 Cloudflare 的錯誤頁上 | §8 |
| access log | 存取紀錄 | Nginx 每處理完一個請求就寫一行的 log | §8 |
| `$upstream_http_<name>` | — | Nginx 變數：app 回應裡名叫 `<name>` 的 header（小寫、`-` 換成 `_`） | §8 |
| distributed tracing | 分散式追蹤 | 一個請求經過多個服務時，用同一個 id 串起每一站的紀錄 | §8 |
| bind mount | 綁定掛載 | 把主機上的檔案或目錄直接掛進容器（compose `volumes: - ./x:/y`） | §9 |
| `RANDOM_PORT` | — | 用真的 Tomcat 跑測試（見 `P3-04-structured-logging-and-mdc.md`） | §5 |
| Awaitility | — | 反覆重試斷言直到通過或逾時（見 `P3-01-async-click-recording.md`） | §5 |

---

## 0. 整條線（先看這張）

**目標全貌：**

```
              Internet
                 │ HTTPS :443   (:80 only redirects to 443)
┌────────────────▼─────────── cloud VM ─────────────────────┐
│  firewall: open 80, 443; 22 only from your IP              │
│                                                            │
│  proxy (TLS) ──► app :8080 ──► postgres :5432              │
│                      │    └──► redis :6379                 │
│                      └─ :8081 actuator, never published    │
└────────────────────────────────────────────────────────────┘
```

**直接搬上雲會出的問題：**

| # | 現況 | 直接搬上雲會怎樣 | 在哪一步解 |
|---|------|------------------|-----------|
| 1 | image 只在筆電上 | VM 上沒有東西可跑 | Step 4 |
| 2 | app 只綁 `127.0.0.1:8080`、純 HTTP | 外面連不到；改成對外又是明文——密碼和 JWT 在網路上裸奔 | Step 1（轉送）＋Step 5（加密） |
| 3 | 限流用 `getRemoteAddr()` 認人 | 加了 proxy 後全世界共用同一份額度 | **Step 2** |
| 4 | 本機不用管 port 對誰開 | SSH 22 對全世界開 → 幾分鐘內被掃描 | Step 3 |
| 5 | `.env` 在筆電 | 密碼與 `JWT_SECRET` 怎麼到 VM | Step 5 |
| 6 | compose 給 app 1 GB | 免費機型整台只有 1 GB，還要塞 postgres、redis | Step 3 |

**路線：** Step 1–2 在本機做完、驗完（不花錢），Step 3 起才上雲。本篇是 Step 1–2。

```
 local (done)                   cloud (next)
┌─────────────────────────┐    ┌──────────────────────────────────┐
│ 1 add proxy to compose  │───►│ 3 create VM, firewall, SSH key   │
│ 2 app sees real client  │    │ 4 install Docker, ship the app   │
│   IP behind the proxy   │    │ 5 secrets, domain, HTTPS, start  │
└─────────────────────────┘    │ 6 verify from the Internet       │
                               └──────────────────────────────────┘
```

Step 2 解掉的是 P2.5-03 和 P3-04 留下的兩個「觸發條件」：`forward-headers-strategy` 與 `X-Request-Id`，都約定「等真的有 proxy 再做」。

---

## 1. 為什麼要在 app 前面放 proxy

---

**核心概念**
對外的 HTTPS、憑證、入口交給一個專門的 proxy，app 在裡面只講 HTTP。

**運作原理**

```
option X:  Internet ──► app (Spring Boot does HTTPS itself)
option Y:  Internet ──► proxy (HTTPS) ──► app (plain HTTP inside)
```

Spring Boot 自己就能做 HTTPS（`server.ssl.*`），但大多數部署選 Y。真正的理由：
- **憑證會過期、要續約**：Let's Encrypt 目前 90 天（而且會越來越短）。proxy 會自己續約、自己換上新憑證，app 完全不用管。
- **固定的入口**：以後跑兩個 app 實例、或要更新又不停機時，需要一個入口把流量分過去。

不成立的理由：
- 「proxy 比 Java 快」——多一層反而多一跳；瓶頸本來就在 DB／Redis，不在 TLS。
- 「Spring Boot 開不了 443」——app 在容器裡照聽 8080，Docker 可以把主機的 443 對到容器的 8080。

**設計權衡**

| 優點 | 缺點 |
|------|------|
| 憑證、轉址、入口集中在一處 | 多一個要維護的元件、多一跳 |
| app 不用知道外面長什麼樣 | **app 看到的來源 IP 全變成 proxy 的**（§4 的整個問題） |

**一句話記憶法**
> 憑證交給會自己續約的人；代價是 app 從此看不到真正的 client。

---

## 2. 選哪個 proxy：Nginx vs Caddy

---

**核心概念**
兩個都能當 reverse proxy；差在「憑證自動化」和「普及度」。

**實際應用**

| | Caddy | Nginx |
|---|---|---|
| HTTPS 憑證 | 內建：自己申請、自己續約 | 另外裝 certbot，排程續約、續約後 reload |
| HTTP → HTTPS | 預設就做 | 自己寫 `return 301` |
| 轉送時附上 client IP | 預設加 `X-Forwarded-For` 等 | 自己寫 `proxy_set_header`，漏一行少一個 |
| 本專案設定量 | 約 3 行 | 約 20 行＋certbot |
| 普及度 | 越來越多，但少見 | 到處都是 |

導師推薦 Caddy（這堂要學的是信任模型，不是憑證續約）；**學習者選 Nginx，理由：比較多人用。**
代價：Step 5 要處理 certbot；header 要一行一行自己寫——這次在 §7 就真的漏了一行。

**一句話記憶法**
> Caddy 把憑證包起來；Nginx 什麼都要自己寫，但你到哪間公司都會遇到它。

---

## 3. 容器網路：listen vs publish、容器裡的 localhost

---

**核心概念**
**容器裡的 `localhost` 是容器自己。** `ports:` 只管「從主機那一側連進來」，容器之間走 compose 網路、不經過主機。

**運作原理**

```
host side                         inside the app container
                                  ┌───────────────────────────┐
  curl 127.0.0.1:8080 ──ports:───►│ :8080  Spring listens here │
                                  │   ▲                        │
                                  │   └ healthcheck curl       │
                                  │     localhost:8080         │
                                  └───────────────────────────┘
nginx container ──── compose network (app:8080) ────► app container
```

- Nginx 的 `proxy_pass` 要寫 `http://app:8080`：`app` 由 compose 網路的 DNS 解析成 app 容器的 IP（和 P4-02 的 `DB_HOST: postgres` 同一個機制）。寫 `localhost` 會連到 Nginx 容器自己。
- compose 的 healthcheck（`["CMD", "curl", ...]`）在**容器裡**執行，所以刪掉 app 的 `ports:` 不影響它。證據：P4-01 確認過 image 裡有 `/usr/bin/curl`——正是因為 healthcheck 在容器裡跑。

**實際應用：刪掉 app 的 `ports:`（導師建議 B，學習者同意）**

```yaml
# 📍 Where: docker-compose.yaml
# 🎯 Why: 對外只剩 nginx 一個入口
  app:
    ...
    # 不發布任何 port：對外只走 nginx（8081 actuator 也不可發布）
    networks:
      - app_network

  nginx:
    image: nginx:1.30-alpine          # 1.30 是目前的 stable 版（雙數＝stable，單數＝開發版）
    volumes:
      - ./nginx/default.conf:/etc/nginx/conf.d/default.conf:ro
      - ./nginx/cloudflare-realip.conf:/etc/nginx/cloudflare-realip.conf:ro
    ports:
      - "127.0.0.1:80:80"             # 本機先綁 127.0.0.1；Step 5 上雲時才對外開放
    depends_on:
      app:
        condition: service_healthy    # nginx 啟動時就要解析得到 "app"，解析不到會直接退出
```

刪掉的三個理由：
1. 留著的好處（繞過 Nginx 除錯）刪了還在：`docker compose exec app curl -fsS http://localhost:8080/readyz`。
2. 留著會變成漏洞：從主機打 `127.0.0.1:8080`，app 看到的來源是 Docker 閘道 `172.18.0.1`（dev DB 實測），落在「私有網段」→ §5 之後，主機上任何程式都能從這個口偽造 XFF。
3. 測的路徑＝正式環境的路徑（同 P4-02 的 Redis 地雷：驗收要走真的路）。

**常見誤解**
- ❌ 誤解：healthcheck 在主機上執行，刪掉 `ports:` 它就連不到 app。
- ✅ 正解：`CMD` 在容器裡執行；容器裡的 `localhost` 就是 app 自己，從頭到尾沒經過主機。

**一句話記憶法**
> listen 是程式自己的事，publish 是主機的事；容器裡的 localhost 永遠是自己。

---

## 4. proxy 後面的 client IP：問題與信任模型

---

**核心概念**
加了 proxy 以後，app 看到的連線來源是 proxy。要拿回真實 client IP，就得讀 proxy 傳來的 XFF——**但只能在「直接連進來的是自己的 proxy」時才信。**

**運作原理**

實測（Step 1 完成後，經 Nginx 打一次 redirect）：`click_events.ip_address` ＝ `172.18.0.5`，正是 Nginx 容器的 IP。
`RateLimitFilter` 的 key ＝ `規則名:getRemoteAddr()`：

```
user A (Taipei)  ──┐
user B (Tokyo)   ──┼──► nginx ──► app   key = "login:172.18.0.5"  (everyone!)
attacker         ──┘
```

攻擊者每分鐘打一次錯的密碼，就能讓所有人登不進去。

修法分兩半：**Nginx 負責「說」**（把 client IP 寫進 XFF），**app 負責「挑著信」**。

**實際應用：app 該在什麼條件下相信 XFF？**

- 情境 1：一般使用者正常經過 Nginx。
- 情境 2：攻擊者繞過 Nginx 直接連到 app（哪天有人又把 8080 發布出去、防火牆開錯），自己帶 `X-Forwarded-For: 1.2.3.4`，每次換一個假 IP。

| | A 永遠信 | B 永遠不信 | **C 只信自己的 proxy** |
|---|---|---|---|
| 情境 1 | 真 IP ✅ | `172.18.0.5` ❌ 全世界共用額度 | 真 IP ✅ |
| 情境 2 | 信了假 IP ❌ 額度無限 | 攻擊者真 IP ✅ | 攻擊者真 IP ✅ |

C 的判斷依據是「誰直接連進來」（TCP 連線的另一端），client 無法用 header 偽造。A 的前提「前面有 Nginx」只是現在的網路配置，app 保證不了——配置一變就靜默失效。

**常見誤解**
- ❌ 誤解：前面已經有 Nginx 了，XFF 可以直接信。
- ✅ 正解：XFF 只是普通 header，`curl -H` 就能加。信不信要看「誰直接連進來」，不看 header 說什麼。

**一句話記憶法**
> header 誰都能寫；只有連線的來源偽造不了，所以信任要綁在連線上。

---

## 5. app 這一側：`forward-headers-strategy: native`

---

**核心概念**
一行設定讓 Tomcat 在所有 filter 之前，把 `getRemoteAddr()` 換成 XFF 裡的真實 IP——只在直接連進來的 IP 在信任清單上時。

**運作原理**

```
TCP from 172.18.0.5 (nginx), header X-Forwarded-For: 203.0.113.7
   │
   ▼
Tomcat RemoteIpValve: is 172.18.0.5 in internal-proxies?
   ├─ yes ─► getRemoteAddr() becomes 203.0.113.7
   └─ no  ─► ignore the header, keep the real peer address
   │
   ▼
servlet filters (RequestIdFilter, Spring Security, RateLimitFilter) ─► controllers
   everyone from here on sees the replaced getRemoteAddr()
```

- 三個值：`native`（Tomcat 的 `RemoteIpValve`，**有信任清單**）、`framework`（Spring 的 filter，**沒有信任清單**，誰帶都信）、`none`。
- `internal-proxies` 預設是一串 **regex**：`10/8`、`192.168/16`、`169.254/16`、`127/8`、`100.64/10`、`172.16/12`、IPv6 的 `::1`、`fe80::/10`、`fc00::/7`。Docker 的 `172.18.x.x` 在裡面 → 不用改。
- XFF 有多個 IP 時，valve **從右往左**看，跳過清單上的，第一個不在清單上的當 client（§6 會用到）。
- `RateLimitFilter`、`RedirectController` 一行都不用改：它們本來就呼叫 `getRemoteAddr()`。

**實際應用**

```yaml
# 📍 Where: backend/src/main/resources/application.yaml（學習者自己寫的註解）
server:
  port: 8080
  # 在 nginx 後面：取 X-Forwarded-For 當 client IP，但只信任私有網段直接連進來的請求（Tomcat預設清單）
  # 刪掉 → 全部使用者共用限流額度；不用 framework（它沒有信任清單，誰帶都信）
  forward-headers-strategy: native
```

**測試：只能用真的 Tomcat。** MockMvc 直接呼叫 `DispatcherServlet`，沒有 Tomcat、valve 不會執行（學習者答對）。

```java
// 📍 Where: backend/src/test/java/.../integration/ForwardedHeadersIntegrationTest.java
// 🎯 Why: 刪掉 forward-headers-strategy 時要紅
// ⚠️ What to notice: RANDOM_PORT；annotation 和 RequestIdHeaderIntegrationTest 相同 → 重用 Spring context
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
public class ForwardedHeadersIntegrationTest extends IntegrationTestBase {
    // TestRestTemplate 從 127.0.0.1 連進來（在預設信任清單裡）→ 它扮演 nginx
    @Test
    void redirect_shouldRecordClientIpFromXForwardedFor_whenPeerIsInternalProxy() {
        // Arrange：urlService 建短網址
        HttpHeaders headers = new HttpHeaders();
        headers.set("X-Forwarded-For", "203.0.113.7");   // RFC 5737 文件用 IP，不在信任清單裡
        // Act：withRedirects(DONT_FOLLOW).exchange(...)，先斷言 302
        await().atMost(Duration.ofSeconds(5))
                .untilAsserted(() -> assertThat(jdbcTemplate.queryForList(
                                "SELECT ce.ip_address FROM click_events ce JOIN urls u ON u.id = ce.url_id WHERE u.short_code = ?",
                                String.class, shortCode))
                        .containsExactly("203.0.113.7"));
    }
}
```

紅燈實驗（做過）：把 yaml 那行註解掉 → 等 5 秒後紅，實際值 `127.0.0.1`。

**草稿的三個錯（值得記住）：**

| 錯 | 後果 |
|----|------|
| `untilAsserted` 裡只有 `queryForObject`，沒有斷言 | 只檢查「查詢沒丟例外」——IP 是 `127.0.0.1` 也會**綠**，正好抓不到要抓的 bug |
| 用 `queryForObject` | 點擊還沒寫入時丟 `EmptyResultDataAccessException`；`untilAsserted` 只重試 `AssertionError` → 直接紅、不重試。改 `queryForList`（空 list → 斷言失敗 → 重試） |
| 沒斷言 302 | redirect 壞了也要等滿 5 秒，紅燈訊息把你引去查 DB |

**設計權衡**

| 優點 | 缺點 |
|------|------|
| 一行設定，所有用 `getRemoteAddr()` 的地方一起生效 | 只信「私有網段」：同網段的任何東西都被信任（app 不對外，所以只剩 nginx 和其他容器） |
| 有信任清單（`framework` 沒有） | 清單是 regex，不適合放 Cloudflare 的 CIDR（§7） |
| — | 只有 `RANDOM_PORT` 測得到；**擋不住「改成 `framework`」**（從 127.0.0.1 發的測試兩種都綠） |

**常見誤解**
- ❌ 誤解：開了 `native`，MockMvc 測試帶 XFF 就能測到。
- ✅ 正解：valve 是 Tomcat 的元件，MockMvc 沒有 Tomcat。

**一句話記憶法**
> 在 Tomcat 門口換一次 IP，裡面的人都不用改；但只有真的 Tomcat 才有那扇門。

---

## 6. Nginx 這一側：XFF 要覆蓋還是附加

---

**核心概念**
Nginx 是信任邊界：它只把**一個確定的值**交給 app，不把 client 可能偽造的歷史傳下去。

**運作原理：在本機偽造一次（預測題，學習者三格全對）**

```bash
curl -H 'X-Forwarded-For: 1.2.3.4' http://127.0.0.1/co
```

用**附加**（`$proxy_add_x_forwarded_for`）：

| 步驟 | 值 |
|------|----|
| curl 送出的 XFF | `1.2.3.4` |
| Nginx 的 `$remote_addr`（本機經 Docker 轉送＝閘道） | `172.18.0.1` |
| Nginx 轉給 app 的 XFF | `1.2.3.4, 172.18.0.1` |
| Tomcat 從右往左：`172.18.0.1` 私有 → 跳過；`1.2.3.4` 不在清單 → 採用 | **`1.2.3.4`（偽造成功）** |

本機的真實 client（`172.18.0.1`）本身就是私有 IP，Tomcat 把它當 proxy 跳過，一路走到攻擊者填的值。
VM 上真實 client 是公網 IP，Tomcat 走到它就停——附加在 VM 上「碰巧」安全，前提是**真實 client 永遠不是私有 IP**。

**實測（Step 2c）：**

| 寫法 | 偽造 `X-Forwarded-For: 1.2.3.4` | app 記到 |
|------|-------------------------------|---------|
| 附加 | 被採用 | `1.2.3.4` ❌ |
| 覆蓋 | 被丟掉 | `172.18.0.1` ✅ |

**實際應用**

```nginx
# 📍 Where: nginx/default.conf
    location / {
        proxy_pass http://app:8080;
        # 覆蓋、不附加：client 自己帶的 XFF 一律丟掉。附加的話 Tomcat 會從右往左跳過私有 IP，本機可以偽造（2026-11-07 實測）
        proxy_set_header X-Forwarded-For $remote_addr;
    }
```

**設計權衡**

| | 覆蓋 `$remote_addr`（選） | 附加 `$proxy_add_x_forwarded_for` |
|---|---|---|
| 本機偽造 | 擋住 | 成功 |
| VM 上偽造 | 擋住 | 擋住（前提：真實 client 不是私有 IP） |
| 保留經過的 proxy 歷史 | 不保留 | 保留，除錯看得到路徑 |
| 適用 | Nginx 是信任邊界（最外層，或 Cloudflare 那段已由它自己處理） | 前面還有 proxy，且由下游自己判斷信任 |

**常見誤解**
- ❌ 誤解：網路教學都寫 `$proxy_add_x_forwarded_for`，照抄就對了。
- ✅ 正解：附加把 client 寫的值也傳下去，安全與否取決於下游怎麼讀、client 的 IP 是不是私有——兩個都不是 Nginx 能保證的。

**一句話記憶法**
> 最後一個知道真相的人，只交出真相，不轉交傳言。

---

## 7. Cloudflare 橘色雲與 `realip`

---

**核心概念**
開了橘色雲，請求鏈變成三段；**每一層只信任它直接的鄰居**——Cloudflare 的清單放在 Nginx，app 只信 Nginx。

**運作原理**

```
grey (DNS only):  user ──► nginx ──► app            our proxies: nginx
orange (proxied): user ──► Cloudflare ──► nginx ──► app
                                                    our proxies: Cloudflare + nginx
```

| | 灰色雲 | 橘色雲（**學習者選**） |
|---|---|---|
| 要信任的 proxy | 只有 Nginx | Cloudflare＋Nginx：Nginx 要列 Cloudflare 全部 IP 範圍（目前 IPv4 15＋IPv6 7 段） |
| 被繞過的風險 | 無 | VM 的 IP 外洩 → 跳過 Cloudflare 直接打 VM → 防火牆 443 只收 Cloudflare IP |
| HTTPS | certbot 直接申請 | 兩段加密，要設 **Full (strict)**（Flexible＝Cloudflare 到 VM 明文） |
| 好處 | 簡單、好除錯 | 擋 DDoS、隱藏 VM IP |
| 代價 | VM IP 公開 | Cloudflare 看得到解密後的流量（含密碼、JWT） |

導師推薦灰色雲（一層 proxy 就學得到信任模型）；學習者選橘色雲。

**清單放哪？** A：app（Tomcat 信任 Cloudflare＋Nginx）／**B：Nginx（選）**。用「Cloudflare 新增一段範圍那天」比較：

- 放 Nginx：設定檔加一行 → `nginx -t` → 重建 Nginx 容器 → app 完全不用動。
- 放 app：先把 CIDR 翻成 regex（Tomcat 清單是 regex）→ 改 `application.yaml` → 重新 build image（yaml 在 image 裡）→ 重啟 app（服務中斷）。

Cloudflare 的範圍是**部署環境**的資訊；放 app 等於每次環境變動都要重 build。放 Nginx 還有一個好處：app 的 image 在本機（沒有 Cloudflare）和 VM 上完全一樣——和六角架構同一個想法，外部細節留在最外層。

```
user ──► Cloudflare ──► nginx ──► app
                         │         │
          trusts Cloudflare      trusts nginx only
          (list lives here)      (Docker private IPs, Boot's default)
```

**實際應用**

```
TCP from 173.245.48.10 (Cloudflare), header CF-Connecting-IP: 203.0.113.7
   │
   ▼
realip: is 173.245.48.10 in set_real_ip_from?
   ├─ yes ─► $remote_addr = 203.0.113.7
   └─ no  ─► ignore the header
   │
   ▼
proxy_set_header X-Forwarded-For $remote_addr ──► app sees 203.0.113.7
```

```nginx
# 📍 Where: nginx/cloudflare-realip.conf（掛在 /etc/nginx/，不放 conf.d/：那裡的 *.conf 會被自動載入）
# Cloudflare 的 IP 範圍：只有從這些 IP 連進來的請求，才採用 CF-Connecting-IP 當 client IP
# 來源：https://www.cloudflare.com/ips-v4 、 https://www.cloudflare.com/ips-v6（2026-11-07 查詢：IPv4 15 段、IPv6 7 段）
# Cloudflare 改範圍時重跑下面的指令更新（防火牆若也有 Cloudflare 白名單，要一起改）
#   for v in 4 6
#   do
#     curl -s "https://www.cloudflare.com/ips-v$v"
#     echo
#   done | grep . | sed 's/^/set_real_ip_from /; s/$/;/'
set_real_ip_from 173.245.48.0/20;
# …共 22 行…
# 不能省：預設值是 X-Real-IP，Cloudflare 不送它 → nginx -t 照過，但 $remote_addr 永遠是 Cloudflare 的 IP
real_ip_header CF-Connecting-IP;
```

```nginx
# 📍 Where: nginx/default.conf 的 server 區塊內、location 之前
    include /etc/nginx/cloudflare-realip.conf;
```

- 用 `CF-Connecting-IP` 不用 XFF：它只有一個值、client 送的同名 header 會被 Cloudflare 蓋掉，不需要從右往左走。
- 清單**不是每次自動產生**：產生一次、commit；Cloudflare 改範圍時（很少、會事先公告）重跑檔頭的指令。清單過時 → 經過新範圍的使用者共用額度（變差，不是漏洞）。自動更新要先 `nginx -t` 再換檔，等真的遇過再做。

**本機能驗到什麼：** 本機沒有 Cloudflare，連進 Nginx 的是 `172.18.0.1`。
- 反向：偽造 `CF-Connecting-IP: 1.2.3.4` → 不在清單 → 被忽略 → `172.18.0.1` ✅
- 正向（**暫時**加 `set_real_ip_from 172.16.0.0/12;` 模擬 Cloudflare）→ 預期 `1.2.3.4`。**第一次跑出 `172.18.0.1`**——檔案裡漏了 `real_ip_header`，預設讀 `X-Real-IP`。補上後 `1.2.3.4` ✅，再刪掉暫時那行、`grep -c 172.16` 兩邊都是 0。

這個漏寫 `nginx -t` 照過、反向檢查也照「過」——帶上 VM 會變成「同一個 Cloudflare 節點後面的使用者共用額度」，沒有任何錯誤訊息。**正向檢查就是為了抓這種「通過的理由是錯的」。**

**常見誤解**
- ❌ 誤解：`nginx -t` 通過、偽造被擋住，設定就對了。
- ✅ 正解：反向檢查只證明「不該信的沒信」；要證明「該信的有信」，得做正向檢查。

**一句話記憶法**
> 每一層只信它的鄰居；擋住壞人不代表認得好人，兩個方向都要驗。

---

## 8. requestId 往哪個方向流

---

**核心概念**
要讓 Nginx 的 log 和 app 的 log 對得起來，id 可以從外往內傳（B），也可以從內往外傳（C）；往外傳不需要信任任何外來 header。

**運作原理**

```
B: id flows inward (nginx -> app)
   nginx: make id ──request header X-Request-ID──► app: read it, trust it?
   nginx: log id                                   app: log id

C: id flows outward (app -> nginx)
   nginx ──request──► app: make id (as today), log it
   nginx ◄──response header X-Request-ID── app
   nginx: log the id it got back
```

| | A：維持現狀 | B：Nginx 產生、app 採用 | **C：app 產生、Nginx 記下來（選）** |
|---|---|---|---|
| 改哪裡 | 不改 | `RequestIdFilter`＋測試＋Nginx | Nginx 兩行 |
| log 對得起來 | 不行 | 可以 | 可以 |
| 信任問題 | 無 | app 分不出 header 是 Nginx 加的還是 client 繞過帶的 → 要驗格式 | 無 |
| app 沒回應（502／504） | 沒 id | Nginx 那行有 id | `rid=-`——這本身就說明 app 沒回應 |
| 適合 | — | 多個服務（入口產生、一路往下傳） | 一個 app、前面一層 Nginx |

**實際應用**

```nginx
# 📍 Where: nginx/default.conf 最上面（log_format 只能在 http 層；image 的 nginx.conf 在 http { } 裡 include conf.d/*.conf）
# 改自 image 內建的 main 格式：多記 app 回傳的 requestId（rid）和 Cloudflare 的 Ray ID（cf_ray），讓三邊的 log 對得起來
#   rid 是 - → app 沒有回應（502／504）；cf_ray 是 - → 請求沒經過 Cloudflare
log_format with_ids '$remote_addr [$time_local] "$request" $status $body_bytes_sent '
                    '"$http_user_agent" rid=$upstream_http_x_request_id cf_ray=$http_cf_ray';

server {
    listen 80;
    access_log /var/log/nginx/access.log with_ids;   # image 裡這個檔案連到 stdout → docker compose logs nginx
```

實測：回應 header `X-Request-ID: 8c851e26-…`，Nginx 那一行 `rid=8c851e26-…  cf_ray=-`。上了 VM 後：使用者回報的 Ray ID → Nginx 那一行 → `rid` → app 的 log。

**B 登記為 B-12**（學習者有興趣）：只接受 32 個十六進位字元、其他自己產生；觸發條件＝請求路徑上出現第二個服務；屆時先看 W3C `traceparent`／OpenTelemetry，別自己發明 header。

**一句話記憶法**
> 讓 id 往外流，就沒有人需要相信外面送進來的東西。

---

## 9. 這堂課踩到的地雷

| 地雷 | 症狀 | 怎麼辦 |
|------|------|--------|
| **單檔 bind mount＋存檔換檔**（導師踩到） | 檔案被「寫新檔再改名」取代後，`docker compose restart nginx` 失敗：`error mounting … no such file or directory`，容器停住、站掛掉約一分鐘（這台是 Docker Desktop 的 WSL 整合） | 改 `nginx/` 底下的檔案後一律 `docker compose up -d --force-recreate nginx`；`reload` 可能讀到舊內容 |
| zsh 貼上指令 | 網址後的 `;` 前面被自動加 `\` → `curl -s "…/ips-v4;" "echo"`，`-s` 連錯誤都不印 → 沒有輸出（P4-02 也遇過） | 指令裡網址後不要緊接 `;`（改多行 `for`）；按 Enter 前看一眼 |
| 紅燈實驗後沒改回 | 磁碟上的 yaml 還是 `#  forward-headers-strategy` | 「改回來」本身是一個檢查點：`git diff`／`grep -c` |
| 新檔還沒 `git add` | `git diff` 看不到它 → 用 `git diff` 確認「暫時那行刪了」會誤判 | 用 `grep -c` 數 |
| 連沒人聽的 localhost port | 這台是 `curl: (28)` 逾時，不是 `Connection refused`（導師又預測錯，P4-01 也錯過） | 檢查點寫「逾時或拒絕都算連不上」 |
| app 設定改了沒重建 image | `application.yaml` 在 image 裡 → app 不讀 XFF，怎麼測都是 `172.18.0.5` | `docker compose up -d --build` |

---

## 10. 決策總表

| # | 決策 | 選擇 | 未選與理由 |
|---|---|---|---|
| 1 | 誰做 HTTPS | proxy（Y） | app 自己做（憑證續約要動 app；沒有固定入口） |
| 2 | 哪個 proxy | **Nginx**（學習者：普及） | Caddy（導師推薦：憑證自動化、設定少） |
| 3 | app 的 `ports:` | 刪掉（B） | 留著（`exec` 一樣能直連；主機經閘道 `172.18.0.1` 可偽造 XFF） |
| 4 | app 何時信 XFF | 只信自己的 proxy（C） | 永遠信（配置一變就靜默失效）；永遠不信（全世界共用額度） |
| 5 | 誰讀 XFF | `native`（Tomcat `RemoteIpValve`） | `framework`（沒有信任清單） |
| 6 | Nginx 的 XFF | 覆蓋 `$remote_addr` | 附加（本機實測可偽造；安全靠「client 不是私有 IP」） |
| 7 | Cloudflare | **橘色雲**（學習者） | 灰色雲（導師推薦：一層 proxy、設定少一倍） |
| 8 | Cloudflare 清單放哪 | Nginx（B）＋獨立檔案 | app（regex、重 build、重啟）；寫在 `default.conf` 裡（更新時要動主設定） |
| 9 | 清單怎麼維護 | 產生一次、commit，改範圍時手動重跑 | 排程自動更新（等真的遇過再做；要先 `nginx -t`） |
| 10 | requestId | app 產生、Nginx 記錄（C） | Nginx 產生、app 採用（B → **B-12**）；維持現狀（log 對不起來） |

---

## 11. 主題關聯圖

```
P4-01 image (curl inside, yaml inside) ─┐
P4-02 compose network, 127.0.0.1 ports ─┼──► §3 listen vs publish, nginx as only entry
                                        │
P2.5-03 "don't trust XFF without a      │
        proxy" + RateLimitFilter key ───┼──► §4 trust model (C) ──► §5 native + RemoteIpValve
P3-04 RANDOM_PORT (MockMvc != Tomcat) ──┘                              │
                                                                       ▼
                                          §6 overwrite XFF ◄── right-to-left skip of private IPs
                                                 │
                                                 ▼
                    §7 Cloudflare + realip (each layer trusts its neighbour)
                                                 │
P3-04 requestId (always generated) ─────────────►§8 id flows outward (C) ──► B-12
                                                 │
                                                 ▼
                    Step 3: firewall allows only Cloudflare (2nd copy of the list)
                    Step 5: Full (strict), certbot, X-Forwarded-Proto → HSTS
B-02 Redis buckets (IPv6 /64, bucket expiry) ◄── per-client keys now work behind the proxy
```

---

## 12. 建議的下一步

1. **實作（P4-06 Step 3）：** 選雲端業者（AWS EC2 或 GCP Compute Engine）、機器大小（app 1 GB＋PostgreSQL＋Redis，免費 1 GB 機型裝不下）、
   開 VM、防火牆（22 只收自己的 IP；80／443 只收 Cloudflare——Cloudflare 清單的第二份副本）、SSH 金鑰登入。
   也要比較 **Cloudflare Tunnel**（VM 不開任何入站 port、不需要 certbot）。
2. **閱讀：** Spring Boot how-to「Use Behind a Front-end Proxy Server」；nginx `ngx_http_realip_module`、`ngx_http_proxy_module` 文件；
   Cloudflare「Restoring original visitor IPs」與 SSL/TLS encryption modes（Full (strict) vs Flexible）。
3. **思考：**
   - Step 5 Nginx 會送 `X-Forwarded-Proto: https`，`native` 會讓 `request.isSecure()` 變成 true。Spring Security 有哪些行為只在 secure 請求才出現？對你 Cloudflare 網域上的其他子網域有什麼影響？
   - `/readyz`、`/livez` 經過 Nginx 對外公開了。它們會洩漏什麼？該不該在 Nginx 擋掉？
   - IPv6 下一個 client 能擁有整個 `/64`：限流 key 用完整 IPv6 位址，會發生什麼事？（B-02）

---

## 附錄：查證紀錄

- **版本：** Spring Boot 3.5.11、Tomcat 10.1.52、nginx 1.30（`nginx:1.30-alpine`，Docker Hub 2026-11-07：1.30 stable、1.31 mainline）、Docker Desktop（WSL 整合）、compose v5.6.0。
- **導師查證：**
  - Boot 3.5.11 `ServerProperties.Tomcat.Remoteip:1064-1112`：`internal-proxies` 預設 regex（含 `172.16/12`、`100.64/10`、IPv6 `fe80::/10`、`fc00::/7`）、`host-header` `X-Forwarded-Host`、`port-header` `X-Forwarded-Port`。
  - Boot 3.5.11 `TomcatWebServerFactoryCustomizer.customizeRemoteIpValve:230-256`：`protocol-header`／`remote-ip-header` 有值或 `forward-headers-strategy` 推定為 native 時裝 `RemoteIpValve`，protocol header 預設 `X-Forwarded-Proto`；`remoteIpHeader` 沒設時用 Tomcat 預設 `X-Forwarded-For`。
  - Tomcat 10.1.52 `RemoteIpValve:400`：`internalProxies` 是 `Pattern`（regex），不是 CIDR。
  - `nginx -V`（容器內）：有 `--with-http_realip_module`。image 的 `nginx.conf`：`log_format main`、`access_log … main` 在 `http {}`，`include /etc/nginx/conf.d/*.conf;` 在 `http {}` 內；`/var/log/nginx/access.log → /dev/stdout`。
  - Cloudflare 範圍（2026-11-07）：`ips-v4` 15 行、`ips-v6` 7 行。
  - dev DB：11-06 經 `127.0.0.1:8080`（compose 發布 port）的 redirect 記到 `172.18.0.1`（compose 網路閘道，`docker network inspect`：`172.18.0.0/16 gw=172.18.0.1`）；Nginx 容器 IP `172.18.0.5`。
- **學習者實測：** Step 1 四個檢查點（`/readyz` 經 Nginx 200、8080 連不上、`exec` 直連 UP、`compose ps` PORTS）；經 Nginx 的 redirect 記到 `172.18.0.5`；
  `ForwardedHeadersIntegrationTest` 綠 → 註解 yaml 紅 → 改回；Step 2c 附加 `1.2.3.4`／覆蓋 `172.18.0.1`；realip 反向、正向（第一次因漏 `real_ip_header` 失敗）；`rid=` 與回應 header 一致。
- **導師代跑：** 全套 `./gradlew test`（165 綠）＋`spotlessCheck`；最後一次「偽造 `CF-Connecting-IP` 被忽略」（`172.18.0.1`）。
- **課中更正：** 導師預測 `127.0.0.1:8080` 會 `Connection refused`，實際逾時；導師說用 `git diff nginx/` 確認，但新檔未追蹤看不到 → 改 `grep -c`；
  導師改 nginx 檔後 `restart` 讓容器起不來 → `up -d --force-recreate nginx` 修復（之後導師改檔改成原地寫入）。

---

*此筆記由 Backend Tutor（Socratic Teaching Session）生成。*
