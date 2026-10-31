# 📚 學習筆記：docker compose——把 app 放進 compose（健康檢查與環境變數）

> **學習日期：** 2026-10-30 – 10-31
> **涵蓋主題：** P4-02、容器裡的主機名與預設值（什麼時候 fail fast）、compose 變數替換（`${VAR:?}`）、`.env` 的兩個讀者、
> `depends_on` 與 `service_healthy`、healthcheck（exit code、`curl -f`、healthy ≠ 正常）、`stop_grace_period` 與記憶體上限、
> `ports:` 的綁定位址、image 裡的設定 vs container 的設定
> **學習者程度：** Intermediate（P4-01 剛寫完 Dockerfile；P3-05 定過 health／probe 的語意）
>
> **驗證環境：** Docker Desktop（Compose v5.6.0）on WSL2（`mirrored`）、Spring Boot 3.5.11、spring-data-redis 3.5.9。
> 導師查證：`LettuceConnectionFactory` 的 `eagerInitialization`（原始碼）、Boot binder 對解析不了的佔位符（原始碼）、
> curl 對 503 的 exit code（scratch 起 503 server）、compose 對沒設／空字串變數的替換與整檔替換（scratch `config`／`up --dry-run`）、
> 區網 IP 連 Redis（修改前 `PING`）。學習者實測：Step 6a–6g 全部檢查點。
>
> **成果：** `d567f62` `feat(docker): run the app in docker compose with health checks`

---

## 目錄
0. [整條線（先看這張）](#0-整條線先看這張)
1. [主機名與預設值：什麼時候會 fail fast](#1-主機名與預設值什麼時候會-fail-fast)
2. [compose 的變數替換：沒設 → 空字串](#2-compose-的變數替換沒設--空字串)
3. [值寫在誰那裡：`.env` 的兩個讀者](#3-值寫在誰那裡env-的兩個讀者)
4. [啟動順序：`depends_on` 與 `service_healthy`](#4-啟動順序depends_on-與-service_healthy)
5. [healthcheck：只看 exit code](#5-healthcheck只看-exit-code)
6. [關閉與記憶體](#6-關閉與記憶體)
7. [`ports:`：門開在哪張網卡](#7-ports門開在哪張網卡)
8. [實作與驗收](#8-實作與驗收)
9. [主題關聯圖](#9-主題關聯圖)
10. [建議的下一步](#10-建議的下一步)

---

## 0. 整條線（先看這張）

| # | 問題 | 答案 | 寫在哪裡 |
|---|---|---|---|
| 1 | app 在容器裡怎麼找到 DB／Redis？ | 主機名開成變數，預設 `localhost` | `application.yaml`：`${DB_HOST:localhost}`、`${REDIS_HOST:localhost}` |
| 2 | 預設值會不會讓設錯的值安靜通過？ | 看啟動時有沒有人用它：DB 大聲失敗、Redis 安靜失敗 | 驗收一定要真的打 redirect |
| 3 | compose 遇到沒設的變數會怎樣？ | 換成空字串＋一行 WARN | `${JWT_SECRET:?…}`（冒號：空字串也擋） |
| 4 | 主機名放 `.env` 還是 compose？ | 誰的事實就寫在誰那裡 | compose 寫死 `postgres`、`redis` |
| 5 | app 什麼時候啟動？ | 等依賴 **healthy**，不是 started | `depends_on: … condition: service_healthy` |
| 6 | 怎麼判斷 app 健康？ | Docker 只看 exit code；curl 要 `-f`；打 8080 `/readyz` | `healthcheck:` |
| 7 | 關閉時給多久？ | 比 Spring 每階段的 30 秒多 | `stop_grace_period: 40s` |
| 8 | heap 多大？ | compose 給上限，JVM 拿 75% | `deploy.resources.limits.memory: 1g` |
| 9 | 誰連得到 port？ | 門只開在 loopback | `127.0.0.1:…`；8081 不發布 |
| 10 | 改了什麼要重新 build？ | image 裡的東西要；container 設定不用 | `docker compose up -d --build --wait` |

---

## 1. 主機名與預設值：什麼時候會 fail fast

---

**核心概念**
預設值安不安全，看「設錯的值什麼時候第一次被用到」：啟動時就用到 → 大聲失敗；用到才連線 → 安靜地啟動成功。

**運作原理**

主機名的四種給法（第 1 題，學習者選 A ✅；理由「本機 bootRun 照常」只淘汰了 C——B、D 也做得到）：

| 選項 | 長相 | 代價 |
|---|---|---|
| **A** | yaml：`${DB_HOST:localhost}`；compose 設 `DB_HOST: postgres` | 多一個預設值（下面討論它安不安全） |
| B | yaml 不動；compose 設整條 `SPRING_DATASOURCE_URL` | URL 格式有兩份；yaml 的 URL 日後加參數（如 `?ApplicationName=`），容器裡被整條蓋掉、**安靜地不生效** |
| C | yaml 寫死 `postgres` | 本機 `bootRun` 解析不了 `postgres` → 壞掉 |
| D | `application-docker.yaml`＋`SPRING_PROFILES_ACTIVE` | 為一個主機名多一個檔案，還要記得啟用 |

compose 忘了設主機變數會怎樣？（第 2 題，學習者答「兩個都啟動失敗」——DB ✅、Redis ❌）

| 時間點 | 忘了 `DB_HOST` | 忘了 `REDIS_HOST` |
|---|---|---|
| 啟動：Flyway migrate | 連自己的 `localhost:5432` 被拒 → **啟動失敗** | 無關 |
| 啟動：建 `LettuceConnectionFactory` | — | `start()` 只建 client、**不連線**：`eagerInitialization` 預設 `false`，Boot 沒打開（spring-data-redis 3.5.9 `LettuceConnectionFactory:130,951`） |
| healthcheck 打 `/readyz` | — | **UP**：readiness 不含 Redis（P3-05） |
| 第一個 redirect | — | `RedisCacheService.get` 連不上 → catch-all → **500**（B-08） |

那把 Redis 的預設值拿掉（`host: ${REDIS_HOST}`）會變成啟動失敗嗎？（第 3 題，學習者答「會」❌，理由沒填）

推論：`${DB_USER}` 的錯誤訊息裡 user 名稱就是字面的 `${DB_USER}` → 沒設的佔位符不會讓綁定失敗，會被原樣當成值 → `${REDIS_HOST}` 也一樣。

| 讀取方式 | 佔位符沒設 | 例子 |
|---|---|---|
| `@Value` | **啟動失敗**：`Could not resolve placeholder` | `jwt.secret`（P3.5-02） |
| `@ConfigurationProperties` | 照抄字面字串，不報錯（spring-boot 3.5.11 `PropertySourcesPlaceholdersResolver:51-53`，最後一個參數 `ignoreUnresolvablePlaceholders = true`） | `spring.datasource.*`、`spring.data.redis.*` |

就算綁定成功，錯的值也要等到有人用它才會爆。DB 有 Flyway 在啟動時用；Redis 沒有。

**實際應用**

```yaml
# 📍 Where: backend/src/main/resources/application.yaml
# 🎯 Why: container 裡的 localhost 是 container 自己 → 主機名要能從外面給；沒給時本機 bootRun 照常
spring:
  datasource:
    url: jdbc:postgresql://${DB_HOST:localhost}:5432/${DB_NAME}
  data:
    redis:
      host: ${REDIS_HOST:localhost}
```

6g 在真的系統上驗證（暫時註解掉 compose 的 `REDIS_HOST: redis`）：

| 情境 | container 裡 | redirect `/co` | 8081 整體 `status` | `redis` |
|---|---|---|---|---|
| 沒有 `REDIS_HOST` | `no REDIS env` | **500** | **DOWN** | DOWN |
| 還原後 | `REDIS_HOST=redis` | 302 | UP | UP |

**設計權衡**

| 優點 | 缺點 |
|------|------|
| 本機 `bootRun` 不用多設變數；yaml 一眼看出哪段可以換 | Redis 主機設錯不會在啟動時被發現 → 只能靠驗收（真的打 redirect）和 8081 的告警 |
| DB 主機設錯照樣大聲失敗（Flyway） | 拿掉預設值也買不到 fail fast（`@ConfigurationProperties` 照抄字面）——要真的 fail fast 得讓 Redis 在啟動時就連線，或把 Redis 放進 readiness（違反 P3-05 的決策） |

這裡的預設值和 P3.5-02 拿掉的 `JWT_SECRET` 預設值不同：主機名設錯最壞是連不上（可見的故障），金鑰的預設值是安靜地用公開字串簽 token（安全事故）。

**常見誤解**
- ❌ 誤解：拿掉預設值，沒設時就會啟動失敗
- ✅ 正解：只有 `@Value` 會。`@ConfigurationProperties` 把 `${VAR}` 原樣當成值；而且綁定成功之後，錯的值要等到第一次被用到才會爆

**一句話記憶法**
> 預設值安不安全，看錯的值第一次被用到是什麼時候。

---

## 2. compose 的變數替換：沒設 → 空字串

---

**核心概念**
compose 在建立 container **之前**，就把檔案裡的 `${VAR}` 當文字替換掉；沒設的變數會變成空字串，P3.5-02 的「留空 ≠ 沒設」又回來了。

**運作原理**（第 4 題，學習者答 ①「container 裡沒有這個變數」❌，正解 ②）

| 時間點 | `JWT_SECRET: ${JWT_SECRET}`，`.env` 沒有這一行 |
|---|---|
| `docker compose up` 解析 yaml | 換成 `""`，只印一行 `level=warning msg="The \"JWT_SECRET\" variable is not set. Defaulting to a blank string."` |
| 建立 container | `JWT_SECRET=""`（有這個變數、值是空的） |
| Spring 解析 `@Value("${jwt.secret}")` | 找得到 → `""`，**不報錯** |
| `Keys.hmacShaKeyFor` | `WeakKeyException: ... 0 bits` → 啟動失敗 |

app 還是沒啟動，但錯誤從「`JWT_SECRET` 沒設」變成「金鑰太短」，會把人導去查錯的方向。

替換語法（和 shell 相同；**冒號＝空字串也算沒設**；scratch 實測）：

| 寫法 | 沒設 | 設了但是空的 |
|---|---|---|
| `${VAR}` | `""`＋WARN | `""` |
| `${VAR?訊息}` | **報錯停止** | `""`（放行） |
| `${VAR:?訊息}` | **報錯停止** | **報錯停止** |

第 5 題（學習者選 ② `:?` ✅）：`.env.example` 的那一行是 `JWT_SECRET=` → 新同事 `cp` 後忘了填 = 「設了但是空的」→ 只有 `:?` 擋得住。

第 11 題（學習者選 ②「一樣被擋下」✅）：`JWT_SECRET= docker compose up -d postgres`——postgres 完全沒用到 `JWT_SECRET`。

推論：compose 先載入並替換**整個檔案**，之後才挑出指定的服務 → app 的 `${JWT_SECRET:?}` 失敗 → 整個指令停止。

```
$ env -u X docker compose up --dry-run a        # scratch：a 沒用 X，b 用了 ${X:?}
error while interpolating services.b.environment.X: required variable X is missing a value: please set X
```

**實際應用**

```yaml
# 📍 Where: docker-compose.yaml → app.environment
JWT_SECRET: ${JWT_SECRET:?請在 .env 設定 JWT_SECRET}   # 要有冒號：.env.example 的 JWT_SECRET= 是「設了但是空的」
```

```bash
docker compose config -q && echo OK          # 只驗證；不加 -q 會把密碼和金鑰印到終端機
JWT_SECRET= docker compose config -q         # shell 的變數優先於 .env → 不改 .env 就能模擬
# error while interpolating services.app.environment.JWT_SECRET: required variable JWT_SECRET is missing a value: 請在 .env 設定 JWT_SECRET
```

**設計權衡**

| 優點 | 缺點 |
|------|------|
| 在建立任何 container 之前就停下，錯誤訊息直接說缺哪個變數 | 整檔替換 → 只想起 postgres／redis 跑 `bootRun` 的人也必須先填好 `JWT_SECRET`、`DB_*`（可接受：`bootRun` 本來就需要 `JWT_SECRET`） |
| 和 Spring 這一側的 fail fast 互補：compose 擋「沒給」，jjwt 擋「給了但太短」 | `${VAR:?}` 只檢查有沒有值，不檢查值對不對 |

**常見誤解**
- ❌ 誤解：`.env` 沒設的變數，container 裡就不會有
- ✅ 正解：compose 先做文字替換 → 變成空字串＋一行容易被淹沒的 WARN

**一句話記憶法**
> compose 先替換、後建 container；冒號代表「空字串也算沒設」。

---

## 3. 值寫在誰那裡：`.env` 的兩個讀者

---

**核心概念**
`.env` 同時被 compose 和本機 `bootRun` 讀；只屬於 compose 網路的事實（服務名）要寫死在 compose，不放 `.env`。

**運作原理**（第 6 題：`.env` 加 `DB_HOST=postgres`、compose 用 `${DB_HOST:?}`，本機 `bootRun` 連到哪？學習者答 ①「`localhost`，照常」❌——漏看中間層）

推論：`set -a; source ../.env` 會 export **每一行** → `DB_HOST=postgres` 也被 export → `${DB_HOST:localhost}` 只在**沒設**時用 `localhost` → 這次有設。

| 時間點 | 發生什麼 |
|---|---|
| `set -a; source ../.env` | export 所有變數，包括 `DB_HOST=postgres` |
| Spring 解析 `${DB_HOST:localhost}` | 有設 → `postgres`，預設值沒用上 |
| Flyway 連線 | WSL 主機上沒有叫 `postgres` 的主機名 → `UnknownHostException` → 啟動失敗 |

**實際應用**（app 的 `environment:`）

| 變數 | 寫法 | 理由 |
|---|---|---|
| `DB_HOST`、`REDIS_HOST` | 寫死 `postgres`、`redis` | compose 網路的事實 |
| `DB_NAME`、`DB_USER`、`DB_PASSWORD` | `${…:?…}` | 每台機器不同、沒有安全的預設值 |
| `JWT_SECRET` | `${JWT_SECRET:?…}` | 秘密，空字串也要擋 |
| `CACHE_TTL` | **不傳** | yaml 已有 `12h`；傳 `${CACHE_TTL}` 的話沒設 → 空字串 → 又安靜退回 12h（P3.6-03 實測），只是多一條看不出來的路徑 |

**設計權衡**

| 優點 | 缺點 |
|------|------|
| `bootRun` 和 compose 共用一份 `.env` 而不互相干擾 | 主機名寫死在 compose：換成別的部署方式（P4-06）要在那邊重新給 |
| `.env` 只剩「每台機器不同」或「是秘密」的值 | — |

**常見誤解**
- ❌ 誤解：`.env` 只有 compose 會讀
- ✅ 正解：本專案的 `bootRun` 也 `source` 它，而且是整份 export

**一句話記憶法**
> 誰的事實，就寫在誰那裡：服務名屬於 compose，秘密屬於 `.env`。

---

## 4. 啟動順序：`depends_on` 與 `service_healthy`

---

**核心概念**
`depends_on` 的短寫法只等對方的 container **啟動**；要等它**能用**，得改成 `condition: service_healthy`，並靠對方自己的 healthcheck。

**運作原理**（第 7 題，學習者答 ② ✅）
- `- postgres` 等同 `condition: service_started`：postgres 的程序跑起來就啟動 app → 第一次初始化資料目錄時，Flyway 可能搶在前面 → 連線被拒 → app 結束
- `service_healthy` 等 postgres 的 `pg_isready` 通過；Redis 也一樣寫（它不擋啟動，但沒好之前前幾個 redirect 會 500）

**實際應用**

```yaml
# 📍 Where: docker-compose.yaml → app
depends_on:
  postgres:
    condition: service_healthy
  redis:
    condition: service_healthy
```

實測（`time docker compose up -d --wait`；兩次都是冷啟動——輸出有 `Network ... Created`）：

| 數字 | 解讀 |
|---|---|
| Spring `Started ... in 4.606 seconds` | `start_period: 30s` 有約 6 倍餘裕 |
| postgres、redis **都是 8.2 秒** healthy | Redis 幾毫秒就能回應卻也是 8.2 秒 → 時間由**第一次檢查的時間點**決定，不是服務本身慢（推測：container 啟動約 3 秒＋`start_interval` 5 秒） |
| app 13.1 秒 healthy、`--wait` 共 13.6 秒 | 等依賴 8.2 秒＋約 5 秒後的第一次檢查 |

postgres 的 `interval: 30s` 沒有讓 app 多等：在 `start_period`（postgres 設 60s）內，Docker 改用 `start_interval` 檢查（預設 5 秒；Docker Engine 25 起）。

**設計權衡**

| 優點 | 缺點 |
|------|------|
| app 不會搶在 DB 準備好之前啟動、也不需要靠重啟碰運氣 | 每一層依賴至少等一次檢查（約 5 秒） |
| `docker compose up --wait` 可以當腳本的「全部準備好了」訊號 | 依賴要有 healthcheck 才能用 `service_healthy` |

**常見誤解**
- ❌ 誤解：`depends_on` 會等對方準備好
- ✅ 正解：短寫法只等 container 啟動；準備好要靠 `service_healthy`＋對方的 healthcheck

**一句話記憶法**
> 啟動了不等於準備好了；要等準備好，就讓對方自己證明（healthcheck）。

---

## 5. healthcheck：只看 exit code

---

**核心概念**
Docker 只看 healthcheck 指令的 exit code（0 健康、非 0 不健康），看不到 HTTP 狀態碼；所以 curl 一定要加 `-f`。

**運作原理**（第 8 題：沒有 `-f`，`/readyz` 回 503 時 Docker 標什麼？學習者答 ① unhealthy ❌，正解 ② healthy）

推論：curl 的工作是「傳輸」→ 收到 503 也算傳輸成功 → exit 0 → healthy。

scratch 實測（固定回 503 的小 server）：

| 指令 | 輸出 | exit code | Docker 判定 |
|---|---|---|---|
| `curl -s …/readyz` | `{"status":"OUT_OF_SERVICE"}` | **0** | healthy ❌ |
| `curl -fsS …/readyz` | `curl: (22) The requested URL returned error: 503` | **22** | unhealthy ✅ |

- 打 **8080** `/readyz`、不打 8081：8081 是另一個 Tomcat、另一個執行緒池，8080 卡死時 8081 照樣 UP（P3-05 6d 實測）
- 這裡的 `localhost` **是對的**：healthcheck 在 app 自己的 container 裡執行（§1 的反面）
- compose 只會把 container 標成 unhealthy，**不會重啟**（P3-05）。看這個狀態的是 `docker ps`、`docker compose up --wait`、以及之後放在前面的 Nginx

healthy ≠ 一切正常（第 12 題：Redis 連不上時，8081 的整體 `status`？學習者未作答，正解 ② `DOWN`）：

推論：`/actuator/health` 彙總**所有** component，一個 `DOWN` 整體就 `DOWN` → `/readyz` 只看 `readinessState` → 照樣 UP。資訊一直都在，只是不在 compose 盯的那個 endpoint——這就是告警要盯 8081 的原因。

**實際應用**

```yaml
# 📍 Where: docker-compose.yaml → app
healthcheck:
  test: [ "CMD", "curl", "-fsS", "http://localhost:8080/readyz" ]   # -f：沒有它，503 也是 exit 0
  interval: 10s
  timeout: 3s        # P3-05：執行緒被 Redis 卡住時 /livez 等了 32.8 秒 → 超時就算失敗
  retries: 3
  start_period: 30s  # 啟動期間的失敗不計入 retries
```

```bash
docker compose exec -T app curl -s http://localhost:8081/actuator/health | jq '.components | map_values(.status)'
# {"db":"UP","diskSpace":"UP","livenessState":"UP","ping":"UP","readinessState":"UP","redis":"UP","ssl":"UP"}
```

`-T`：不配置 TTY，避免輸出多出 `\r`，影響 `jq` 和 `--scan`。

**設計權衡**

| 優點 | 缺點 |
|------|------|
| 打 8080 → Tomcat 執行緒被卡死時會被判定不健康 | `/readyz` 不含 DB／Redis → Redis 掛了照樣 healthy（P3-05 的刻意選擇：重啟修不好外部依賴） |
| image 已經有 `curl`（P4-01），不用另外裝 | healthcheck 依賴 image 裡有 `curl`；換成 distroless 之類的 base 要改寫法 |

**常見誤解**
- ❌ 誤解：curl 拿到 503 就會回報失敗
- ✅ 正解：不加 `-f` 時，只要收到 HTTP 回應，exit code 就是 0
- ❌ 誤解：healthy 代表服務正常
- ✅ 正解：healthy 只代表 healthcheck 指令成功——這裡是「8080 的 Tomcat 能回應、readiness 是 UP」

**一句話記憶法**
> Docker 只看 exit code；curl 不加 `-f`，503 也是成功。

---

## 6. 關閉與記憶體

---

**核心概念**
`docker stop` 先送 SIGTERM、等 `stop_grace_period` 後送 SIGKILL；這段時間要比 Spring 自己的優雅關閉長。記憶體上限要由 compose 給，JVM 才不會以整台主機計算 heap。

**運作原理**（第 9 題，學習者選 ③「比 30 秒多，例如 40s」✅）
- Spring：`timeout-per-shutdown-phase: 30s` 是**每個關閉階段**的上限；「等處理中的請求」只是其中一個階段，之後還有關連線池等
- 推論：最慢的請求用滿 30 秒 → 後面還有其他階段 → 剛好 30 秒送 SIGKILL 會砍在收尾途中 → 多留 10 秒
- Docker 預設：文件 10 秒，這台實測約 3 秒（P4-01）

實測：

| 檢查 | 結果 | 證明了什麼 |
|---|---|---|
| `docker inspect -f '{{.Config.StopTimeout}}'` | `40` | Docker 會等到 40 秒（這一行才是 `stop_grace_period` 的證據） |
| `time docker compose stop app` | 0.6 秒 | 沒有處理中的請求，一下就關完——**不能**用來證明 40 秒 |
| exit code | 143 | 自己處理 SIGTERM 後結束（137 才是被 SIGKILL） |
| `GracefulShutdown` log | **兩組** `Commencing …`／`… complete`，同一毫秒、同一個 `SpringApplicationShutdownHook` 執行緒 | 同一次 stop 關了**兩個 Tomcat**：8080 和 8081（P3-05：8081 是另一個 Tomcat） |
| `MaxHeapSize` | 805306368 | compose 的 `1g` 有傳到 JVM（× 75%，P4-01） |

**實際應用**

```yaml
# 📍 Where: docker-compose.yaml → app
restart: unless-stopped        # 和 postgres、redis 一致：被 OOM kill 或 Docker 重開後自己回來
stop_grace_period: 40s         # Spring 每個關閉階段最多 30s，再加上後面階段的餘裕
deploy:
  resources:
    limits:
      memory: 1g               # JAVA_TOOL_OPTIONS 的 75% → heap 768 MB
```

**設計權衡**

| 優點 | 缺點 |
|------|------|
| 處理中的請求有機會做完；exit 143 而不是 137 | `docker compose down` 最久要等 40 秒 |
| heap 跟著上限走，不會以主機 32 GB 計算 | 上限太小 → 超過時被 kernel OOM kill（exit 137），不是 Java 的 `OutOfMemoryError` |
| `restart: unless-stopped`：當機或 Docker 重開後自動回來（導師提議、未另外討論） | 設定錯誤時會一直重啟，`docker compose ps` 顯示 `Restarting` |

`@Async` 佇列裡的點擊照樣在關閉時遺失（P3-01 已接受；`await-termination` 預設 `false`）。

**常見誤解**
- ❌ 誤解：`stop_grace_period` 設成和 Spring 一樣的 30 秒剛好
- ✅ 正解：30 秒是**每個階段**的上限，總時間可能更長
- ❌ 誤解：`docker compose stop` 很快就結束、exit 143，就證明 grace period 有設好
- ✅ 正解：閒置時任何 grace period 都夠；要看 `StopTimeout`

**一句話記憶法**
> Docker 的耐心要比 Spring 的耐心長，籠子要由 compose 給。

---

## 7. `ports:`：門開在哪張網卡

---

**核心概念**
container 之間走 compose 網路，不需要 `ports:`；`ports:` 是在主機上開一扇門，冒號前的 IP 決定這扇門開在哪張網卡。

**運作原理**（第 10 題：redis 的 `ports:` 要選哪個？學習者先問「差別在哪裡」，定義後選 ② ✅）
- `"6379:6379"` = `0.0.0.0:6379:6379`：**所有網卡**（本機＋區網 IP），compose 還會多綁一個 `[::]`
- `"127.0.0.1:6379:6379"`：只有 loopback，只有這台機器自己
- 類比：compose 網路是大樓內部走廊；`0.0.0.0` 是在臨街的牆上開門，`127.0.0.1` 是只從自己家裡才進得去的門

| 寫法 | app container（compose 網路） | 本機 `bootRun`（`localhost:6379`） | 同一個 Wi-Fi 的其他電腦 |
|---|---|---|---|
| ① `"6379:6379"` | ✅ | ✅ | ✅（實際擋不擋得住要看 Windows 防火牆） |
| **② `"127.0.0.1:6379:6379"`** | ✅ | ✅ | ❌ |
| ③ 不寫 `ports:` | ✅ | ❌ | ❌ |

**實際應用**

```bash
# 修改前（導師實測，唯讀）：用區網 IP 連 Redis，沒有密碼
timeout 3 bash -c 'exec 3<>/dev/tcp/192.168.50.40/6379; printf "PING\r\n" >&3; head -c 7 <&3'
+PONG
# 修改後（學習者實測）
bash: connect: Connection refused   → exit=1
```

- postgres、redis、app 三個都綁 `127.0.0.1`；**8081 不發布**：主機 `curl --max-time 3 localhost:8081/...` → `000`、exit 28
- 這台的兩種「連不到」：區網 IP 上沒人在聽 → **被拒絕**（`Connection refused`）；主機連 `localhost` 上沒人在聽的 port → **逾時**（P4-01）

**設計權衡**

| 優點 | 缺點 |
|------|------|
| 不需要密碼的 Redis 不再出現在區網上；本機 `bootRun` 照常 | 想從手機或另一台電腦測 app，要暫時改綁定 |
| app 也只給本機——P4-06 前面放 Nginx 時，app 就完全不需要發布 | — |

**常見誤解**
- ❌ 誤解：`"6379:6379"` 只開給本機
- ✅ 正解：沒寫 IP 就是 `0.0.0.0`，所有網卡都開

**一句話記憶法**
> 住戶之間走內部走廊；`ports:` 是在外牆開門——開在 `127.0.0.1`，就只有自己家進得去。

---

## 8. 實作與驗收

---

**最終改動**（`d567f62`）

```yaml
# backend/src/main/resources/application.yaml（兩行）
    url: jdbc:postgresql://${DB_HOST:localhost}:5432/${DB_NAME}
      host: ${REDIS_HOST:localhost}
```

```yaml
# docker-compose.yaml：postgres、redis 的 ports 改成 "127.0.0.1:5432:5432"、"127.0.0.1:6379:6379"，並新增：
  app:
    build: ./backend
    image: url-shortener:dev
    container_name: url_shortener_app
    restart: unless-stopped
    environment:
      DB_HOST: postgres            # compose 網路的事實 → 寫死在這裡，不放 .env（bootRun 也會讀 .env）
      REDIS_HOST: redis
      DB_NAME: ${DB_NAME:?請在 .env 設定 DB_NAME}
      DB_USER: ${DB_USER:?請在 .env 設定 DB_USER}
      DB_PASSWORD: ${DB_PASSWORD:?請在 .env 設定 DB_PASSWORD}
      JWT_SECRET: ${JWT_SECRET:?請在 .env 設定 JWT_SECRET}   # 要有冒號：.env.example 的 JWT_SECRET= 是「設了但是空的」
    depends_on:
      postgres:
        condition: service_healthy
      redis:
        condition: service_healthy
    healthcheck:
      test: [ "CMD", "curl", "-fsS", "http://localhost:8080/readyz" ]   # -f：沒有它，503 也是 exit 0
      interval: 10s
      timeout: 3s
      retries: 3
      start_period: 30s
    stop_grace_period: 40s         # Spring 每個關閉階段最多 30s，再加上後面階段的餘裕
    deploy:
      resources:
        limits:
          memory: 1g
    ports:
      - "127.0.0.1:8080:8080"      # 8081（actuator）不可加進來
    networks:
      - app_network
```

**驗收結果**

| 步驟 | 檢查點 | 結果 |
|---|---|---|
| 6a | yaml 改後本機 `bootRun`，`/readyz` | ✅ 200（只證明 DB 那行；Redis 那行由 6e 證明） |
| 6b | `ports` 只綁 loopback；區網 IP 連不到；`bootRun` 照常 | ✅ `127.0.0.1:5432->5432/tcp`；`Connection refused`；200 |
| 6c | `config -q`；`JWT_SECRET=` 被擋；只起 postgres 也被擋 | ✅ ✅ ✅（第 11 題預測對） |
| 6d | `build`＋`up -d --wait`；狀態；啟動時間；冷啟動 | ✅ app `(healthy)`、`127.0.0.1:8080`；Spring 4.6 秒；冷啟動 13.6 秒 |
| 6e | 註冊 → 登入 → 建短網址 → redirect；Redis key；8081 | ✅ 201、`code=co`、`302 -> https://example.com/`；`url:v2:co`；主機 000／exit 28、container 內全部 UP |
| 6f | heap；`StopTimeout`；stop exit code；graceful log | ✅ 805306368；40；143（0.6 秒）；兩組（兩個 Tomcat） |
| 6g | 拿掉 `REDIS_HOST` | ✅ redirect 500、8081 `DOWN`；還原後 302、`UP` |

6e 的流程同時證明三件事：登入發得出 token → `JWT_SECRET` 有傳進去；`url:v2:co` 存在 → `REDIS_HOST=redis` 真的有用上（healthy 證明不了）；8081 只有 container 裡看得到。

**改了什麼要重新 build？**（學習者提問：「註解掉後，要重新 build 嗎？」；第 13 題：改 Java 後只跑 `up -d`，學習者答 ②「舊程式碼」✅）

| 改了什麼 | 在哪個時間點生效 | 要 build 嗎 |
|---|---|---|
| `application.yaml`、Java 程式碼、`Dockerfile` | build 時打包進 image | **要**：`docker compose up -d --build --wait` |
| compose 的 `environment:`、`ports:`、`healthcheck:`、`deploy:` | 建立 container 時 | 不用：`up -d` 發現設定變了會自動 `Recreate` |

判斷方式：這個設定在 `docker build` 的時候讀得到嗎？讀得到 → image 的一部分。
同時寫了 `image:` 和 `build:` 時，image 已存在 → compose 直接用，**不會**自己重建；設定沒變 → 連 container 都不重建。

**課中的操作失誤**
- **編輯器沒存檔**（6g，兩次）：compose 讀的是磁碟上的檔案。證據：檔案修改時間停在 6c 的 `14:53:46`、`up` 輸出只有 `Healthy` 沒有 `Recreated`、container 建立時間沒變、container 裡仍是 `REDIS_HOST=redis`。檢查點 0 的 `grep` 就是為這個設計的：**改設定之後、`up` 之前，先確認磁碟上的檔案真的改了**
- **貼上時多了 `\;`**（6e ③）：`\;` 是普通字元，不是指令分隔符 → curl 收到三個「網址」→ 三個 `000`，`C:3` 是 curl 的 exit 3（網址格式錯誤），不是 8081 的結果

**導師更正**
- Step 5 開頭說 app 是 `"8080:8080"`，同一則裡改成 `"127.0.0.1:8080:8080"`
- 6a 的檢查點（`/readyz` 200）只驗得到 DB 那行，Redis 那行要到 6e 才驗到——就是 §1 的教訓

---

## 9. 主題關聯圖

```
P3.5-02 JWT_SECRET 無預設值      P3.6-03 cache.ttl 驗證      P3-05 health 語意（8080 /readyz、8081 不對外）
      │ 留空 ≠ 沒設                   │ CACHE_TTL 不傳                 │
      ▼                               ▼                               ▼
┌──────────────────────── docker-compose.yaml（P4-02）────────────────────────┐
│ environment：主機名寫死（§3）、${VAR:?}（§2）                                │
│ depends_on: service_healthy（§4）   healthcheck: curl -f 8080 /readyz（§5） │
│ stop_grace_period 40s、memory 1g（§6）   ports: 127.0.0.1、無 8081（§7）    │
└──────────────────────────────────────────────────────────────────────────────┘
      ▲ build: ./backend（P4-01 Dockerfile；改程式碼要 --build）
      │
application.yaml：${DB_HOST:localhost}、${REDIS_HOST:localhost}（§1）
      │
      └─ Redis 設錯 → healthy 但 redirect 500 ──► B-08（Redis 降級＋短 timeout）
                                              ──► 告警盯 8081 /actuator/health
          │
          ▼
P4-06 部署：Nginx 放在 app 前面 → app 不再發布 port；forward-headers-strategy、X-Request-Id 的觸發條件成立
```

---

## 10. 建議的下一步

1. **實作（下一個 P-task）：** **P4-03** RFC 7807 錯誤格式——同時統一 filter 層的錯誤路徑（`AuthenticationEntryPoint`／`AccessDeniedHandler`）、
   把 `ErrorResponse` 搬出 `interfaces.rest`、修好把框架例外（404／405／415／400）壓成 500 的 catch-all。
   本堂 6g 的 500 就是經過那個 catch-all 出來的。
2. **閱讀：** Docker 文件 Compose file reference 的「Interpolation」「depends_on」「healthcheck」「deploy → resources」；
   Dockerfile reference 的 `HEALTHCHECK`（`--start-interval`）；Spring Boot 文件「Graceful Shutdown」「Kubernetes Probes」。
3. **思考：** P4-06 在 app 前面放 Nginx 之後：app 的 `ports:` 要怎麼改？Nginx 的 `depends_on` 要等 app 的哪個狀態？
   P2.5-03 的 `forward-headers-strategy` 和 P3-04 的 `X-Request-Id`，都以「有可信的 proxy」為觸發條件——那時要一起改什麼？

---

*此筆記由 Backend Tutor（Socratic Teaching Session）生成。*
