# 📚 學習筆記：Dockerfile——多階段建置、層快取、容器裡的 JVM

> **學習日期：** 2026-10-29 – 10-30
> **涵蓋主題：** P4-01、多階段建置（建置環境 ≠ 執行環境）、層快取規則與 `COPY` 順序、BuildKit cache mount、
> Spring Boot layered jar（`-Djarmode=tools`、`JarLauncher`）、什麼不能進 image（測試、build context、`.dockerignore`、刪掉也沒用）、
> jar 檔名萬用字元、PID 1 與 exec form（優雅關閉）、non-root 與檔案擁有者、容器裡的 JVM 記憶體、容器裡的 `localhost`
> **學習者程度：** Intermediate（第一次寫 Dockerfile；用過 compose 與 Testcontainers）
>
> **驗證環境：** Docker Desktop 29.8.2（buildx 0.37.2，BuildKit）on WSL2（networking mode `mirrored`）、
> `eclipse-temurin:21-jdk`／`21-jre`（Ubuntu 26.04.1、JDK 21.0.12.1）、Spring Boot 3.5.11、Gradle 8.14.4。
> 導師在 scratch 實測：layered jar 各層大小、`gradlew dependencies` 是否預先下載 jar（`--offline` 驗證）、cache mount 冷／熱 build、
> 單階段 vs 多階段 image 大小、`COPY` 後 `RUN rm` 的 secret 殘留（`docker save` 逐層解開）、`RUN` 裡有沒有 Docker daemon、
> exec form vs shell form 的 `docker stop`、`COPY` 檔案擁有者、`-m 1g` 下的 `MaxHeapSize`、容器內 `localhost` 連線失敗、
> `*.jar` 遇到 plain jar 的錯誤訊息、CRLF 的 `.dockerignore`；查 jar：`spring-boot-loader` 的 `JarLauncher` 套件、Boot 設定 metadata 的預設值。
>
> **成果：** `54c4ef8` `feat(docker): add multi-stage Dockerfile for the backend`

---

## 目錄
0. [整條線（先看這張）](#0-整條線先看這張)
1. [建置環境 ≠ 執行環境：多階段建置](#1-建置環境--執行環境多階段建置)
2. [層快取：`COPY` 的順序與 cache mount](#2-層快取copy-的順序與-cache-mount)
3. [layered jar：runtime stage 也要分層](#3-layered-jarruntime-stage-也要分層)
4. [什麼不能進 image](#4-什麼不能進-image)
5. [jar 檔名：`*.jar` 的代價](#5-jar-檔名jar-的代價)
6. [PID 1：exec form 與優雅關閉](#6-pid-1exec-form-與優雅關閉)
7. [non-root：檔案留給 root](#7-non-root檔案留給-root)
8. [容器裡的 JVM 記憶體](#8-容器裡的-jvm-記憶體)
9. [容器裡的 `localhost`](#9-容器裡的-localhost)
10. [實作與驗收](#10-實作與驗收)
11. [主題關聯圖](#11-主題關聯圖)
12. [建議的下一步](#12-建議的下一步)

---

## 0. 整條線（先看這張）

| # | 問題 | 答案 | 寫進 Dockerfile 的哪裡 |
|---|---|---|---|
| 1 | 正式環境需要什麼？ | 只要 JRE＋jar | 兩個 `FROM`：`21-jdk AS build` → `21-jre` |
| 2 | 改一行程式碼，為什麼要重新下載全部套件？ | 層快取：一層重跑，同 stage 後面全部重跑 | 建置檔先 `COPY`、`src` 後 `COPY`；cache mount |
| 3 | 每次部署都要傳 72 MB？ | jar 拆成 4 層，只有 541 kB 會變 | `extract --layers`＋4 行 `COPY --from` |
| 4 | 什麼不能進 image？ | 測試不跑、`.env` 不送、本機產物擋掉 | `bootJar`、context＝`backend/`、`.dockerignore` |
| 5 | jar 檔名寫死？ | 用 `*.jar`，只能配 `bootJar` | 一行註解守住 |
| 6 | `docker stop` 時 app 有沒有好好關？ | exec form 才會讓 `java` 當 PID 1 | `ENTRYPOINT [...]` |
| 7 | 被打穿時能改程式嗎？ | 不加 `--chown`，檔案屬於 root | `useradd`＋`USER app` |
| 8 | heap 該多大？ | 跟著容器上限走 75% | `ENV JAVA_TOOL_OPTIONS` |
| 9 | 為什麼連不到 DB？ | 容器的 `localhost` 是自己 | 不改 Dockerfile；執行時覆蓋（P4-02 正式處理） |

---

## 1. 建置環境 ≠ 執行環境：多階段建置

---

**核心概念**
用一個 stage 把 jar 做出來，再從一個乾淨的 JRE image 重新開始，只把 jar 帶過去。

**運作原理**（第 1 題，學習者答對「1 和 5」）
- 執行 `java -jar app.jar` 只需要 **JRE** 和 **jar**；`javac`、Gradle、`~/.gradle` 快取、`src/` 都用不到
- `~/.gradle` 裡的套件 jar，`bootJar` 早就打包進 `BOOT-INF/lib/` 了（jar 有 72 MB 就是因為它們）
- 類比：蓋房子要搭鷹架，交屋時拆掉——住戶拿到的是房子，不是鷹架
- 每個 `FROM` 都是新的起點；產出的 image **只有最後一個 stage**；`COPY --from=build` 是唯一能跨 stage 帶東西的方式

**實際應用**

```dockerfile
# 📍 Where: backend/Dockerfile
# 🎯 Why: 第一個 stage 有編譯工具，第二個 stage 只留執行需要的東西
FROM eclipse-temurin:21-jdk AS build      # 有 javac，可以跑 Gradle
# ...
FROM eclipse-temurin:21-jre               # 從乾淨的 JRE 開始
COPY --from=build ... ./
```

為什麼不在本機 `bootJar`、Dockerfile 只 `COPY` jar？（第 2 題，學習者答對 A）因為 image 會取決於「誰、在哪台機器 build」：
忘了重新 build → 照樣打包昨天的 jar（不報錯）；有未 commit 的改動 → image 和 git 對不起來；JDK patch 版本不同 → 同 commit 不同 jar。
（先在 CI 這台受控機器 build、Dockerfile 只 `COPY`，也是正當做法；多階段是把受控環境寫進 Dockerfile。）

**設計權衡**

| 優點 | 缺點 |
|------|------|
| image 小（實測 1.71 GB → 599 MB）；正式環境沒有編譯器、建置工具、原始碼 → 被攻擊時能利用的東西少 | 每次在容器裡 build，第一次很慢（要下載 Gradle 和所有套件）→ §2 |
| build 結果不受執行 build 的機器影響 | Dockerfile 比較複雜 |

不寫 Dockerfile 的替代方案：`./gradlew bootBuildImage`（Buildpacks，自動分層）——能控制的地方少；本任務要求寫 Dockerfile。

**常見誤解**
- ❌ 誤解：runtime 需要 Gradle 的套件快取，因為程式要用那些套件
- ✅ 正解：套件已經在 fat jar 的 `BOOT-INF/lib/` 裡；runtime 只要 JRE＋jar

**一句話記憶法**
> 鷹架留在工地，交屋只交房子。

---

## 2. 層快取：`COPY` 的順序與 cache mount

---

**核心概念**
Dockerfile 每條指令產生一層；一層沒用到快取，**同一個 stage 裡**它後面的每一層都要重跑。

**運作原理**（第 3 題，學習者答 A——❌，正解 B）
- 規則：指令和輸入（`COPY` 看檔案內容）都沒變，**而且前面每一層都用了快取**，這一層才 `CACHED`
- 錯誤寫法 `COPY . .` → `RUN ./gradlew bootJar`，改一行 `UrlService.java`：

| 指令 | 指令和輸入有沒有變 | 結果 |
|---|---|---|
| ① `COPY . .` | `UrlService.java` 內容變了 | 重跑 |
| ② `RUN ./gradlew bootJar` | 指令沒變，但前一層重跑了 | **重跑**；`/root/.gradle` 是空的 → 全部重新下載 |

- `/root/.gradle` 為什麼是空的：上次下載的東西在**舊的 ②** 裡；新的 ② 疊在**新的 ①** 上
- 修法一：按「多常變動」排序——建置檔先 `COPY`、`src` 最後（第 4 題，學習者答對 C：改程式碼只從 `COPY src` 開始重跑）

**⚠️ 導師更正（課中實測）：** 原本教「在 `COPY src` 之前跑 `./gradlew dependencies` 就能預先下載套件」——**錯**。
`dependencies` 只下載 Gradle 本體與 POM（描述檔），不下載 jar：下一步用 `--offline` 跑 `bootJar` 直接失敗
（`Could not download reactor-core-3.7.16.jar ... No cached version available for offline mode`）。

修法二（採用）：**BuildKit cache mount**——`/root/.gradle` 掛在 build 機器上的快取，不屬於任何 layer：

| 情境（scratch 副本） | Gradle 耗時 | 結果 |
|---|---|---|
| 第一次 build（空快取） | 1 分 02 秒 | 下載 Gradle 本體和全部套件 |
| 改 `src/` 再 build＋`--offline` | 7 秒 | `BUILD SUCCESSFUL`——jar 都在快取裡 |

**實際應用**

```dockerfile
# 📍 Where: backend/Dockerfile（build stage）
# 🎯 Why: 建置檔很少變，先 COPY；src 最常變，最後 COPY；套件快取不跟著 layer 丟掉
COPY gradlew settings.gradle.kts build.gradle.kts lombok.config ./
COPY gradle gradle
COPY src src
RUN --mount=type=cache,target=/root/.gradle \
    ./gradlew bootJar --no-daemon
```

- `--no-daemon`：`RUN` 只跑一次就結束，常駐的 Gradle daemon 沒用、只吃記憶體
- `lombok.config` 不能漏：它讓 JaCoCo 排除 Lombok 產生的方法；漏了也能 build，但編出的 class 和 CI 不同

**設計權衡**

| 優點 | 缺點 |
|------|------|
| 改程式碼只重新編譯（實測 Gradle 7–9 秒） | 快取只在**這台 build 機器**上：不在 image、不推 registry；CI 全新 runner 每次都是冷 build（要另外設定快取匯出） |
| 不需要 `dependencies` 這種預熱步驟 | `docker builder prune` 會清掉；同一台 builder 上所有 build **共用**（target 路徑相同就共用，見 §10 的副作用） |

**常見誤解**
- ❌ 誤解：只有 `COPY` 那層重跑，後面的 `RUN` 會沿用快取（學習者答 A——「前提對、結論反」第五次）
- ✅ 正解：一層重跑 → 同 stage 後面全部重跑；重跑的 `RUN` 看不到舊 layer 裡的檔案
- ❌ 誤解：`./gradlew dependencies` 會把套件下載下來（導師的錯）
- ✅ 正解：它只解析依賴圖（POM）；要驗證就用 `--offline` 跑下一步

**一句話記憶法**
> 越少變的越早 `COPY`；要跨 build 留住的東西，放 cache mount，不要放 layer。

---

## 3. layered jar：runtime stage 也要分層

---

**核心概念**
把 fat jar 拆成 4 個目錄、各自 `COPY` 成一層，改程式碼時只有幾百 KB 的那層會變。

**運作原理**（第 5 題，學習者答對 B）

| 目錄 | 內容 | 大小（history 實測） | 什麼時候會變 |
|---|---|---|---|
| `dependencies` | 正式版本的第三方套件 | 74.9 MB | 改 `build.gradle.kts` |
| `spring-boot-loader` | 負責啟動 Spring Boot 的類別 | 692 kB | 升級 Spring Boot |
| `snapshot-dependencies` | 版本號帶 `-SNAPSHOT` 的套件（同版本號內容也可能換） | 4.1 kB（本專案沒有，只是空目錄） | 隨時 |
| `application` | 程式碼、`application.yaml`、Flyway migration | 541 kB | 每次 commit |

- 順序＝`java -Djarmode=tools -jar app.jar list-layers` 印出的順序；關鍵是 `application` 最後
- 內容沒變的 layer 有一樣的 digest → registry 和伺服器已經有 → 不重新傳輸

**修正 §2 的規則（Step 4 實測）：** build stage 的 `bootJar`、`extract` 都重跑了，runtime stage 的 `COPY --from=build .../dependencies/` 卻 `CACHED`：

| 指令類型 | 判斷要不要重跑的依據 |
|---|---|
| `RUN` | 指令文字＋前一層有沒有用快取 |
| `COPY`（含 `--from`） | 同 stage 的前一層＋**被複製檔案的內容雜湊** |

→ 「一層重跑、後面全重跑」只適用於**同一個 stage 的鏈**；跨 stage 帶進來的東西看內容。

**實際應用**

```dockerfile
# 📍 Where: backend/Dockerfile
# build stage 最後一步：拆成 4 個目錄
RUN java -Djarmode=tools -jar build/libs/*.jar extract --layers --launcher --destination extracted

# runtime stage：各自一層，最常變的放最後
COPY --from=build /workspace/extracted/dependencies/ ./
COPY --from=build /workspace/extracted/spring-boot-loader/ ./
COPY --from=build /workspace/extracted/snapshot-dependencies/ ./
COPY --from=build /workspace/extracted/application/ ./
ENTRYPOINT ["java", "org.springframework.boot.loader.launch.JarLauncher"]
```

- 拆開後**沒有 jar 了** → 不能 `java -jar`，改執行啟動類別
- Boot 3.2 起是 `org.springframework.boot.loader.launch.JarLauncher`（3.5.11 的 `spring-boot-loader.jar` 已查）；舊教學的 `...loader.JarLauncher` 是 3.1 以前
- 舊教學的 `-Djarmode=layertools` 已被 `-Djarmode=tools` 取代（`help extract` 已查：`--launcher`、`--layers`、`--destination`）
- 來源結尾 `/`＋目的地 `./` = 把目錄的**內容**複製進 `/app`

**設計權衡**

| 優點 | 缺點 |
|------|------|
| 部署實際傳輸 541 kB，不是 72 MB | Dockerfile 多 5 行；`ENTRYPOINT` 要知道 Boot 內部類別名（升級大版本時要確認） |
| registry 只多存一層小的 | — |

**常見誤解**
- ❌ 誤解：build stage 重跑了，runtime stage 的 `COPY --from` 一定全部重跑
- ✅ 正解：`COPY` 看內容；`dependencies/` 內容沒變就 `CACHED`

**一句話記憶法**
> 72 MB 的不變，541 kB 的常變——分開放，只搬會變的。

---

## 4. 什麼不能進 image

---

**核心概念**
build 時不跑測試、secret 不送進 build context、本機產物用 `.dockerignore` 擋掉；進了 layer 的東西刪不掉。

**運作原理**

**① 測試**（第 6 題，學習者答 A「成功只是比較慢」——❌，正解 B 失敗）

一行推論：`build` → `check` → `test` → `IntegrationTestBase` 的 static block 要 Testcontainers 啟動 postgres／redis → 需要 Docker daemon → `RUN` 裡沒有 → 失敗 → `docker build` 停下來。

| 步驟 | 結果 |
|---|---|
| unit tests | 綠（不需要 Docker） |
| `IntegrationTestBase` 啟動 container | ❌ 實測：`RUN` 裡沒有 `/var/run/docker.sock`，也沒有 `docker` CLI |

就算跑得起來也不該：測試是 CI（`./gradlew check`）的責任，Dockerfile 只打包。

**② 刪掉也沒用**（第 7 題，學習者答對 B）

`COPY . .` 把 `.env` 帶進去、下一行 `RUN rm .env`——scratch 實測 `docker save` 逐層解開：

```
blobs/sha256/dbfd…: app/.wh..env     ← RUN rm：只是「隱藏」標記（whiteout）
blobs/sha256/5232…: app/.env         ← COPY 那層：檔案原封不動
JWT_SECRET=demo-not-real
```

layer 一旦產生就不能改；能 `docker pull` 的人都讀得到。`ARG`／`ENV` 帶的 secret 用 `docker history`／`inspect` 就看得到。

**③ 防線：從源頭不送進來**
1. **build context＝`backend/`**：`.env` 在 repo 根目錄，不在 context 裡，`COPY` 拿不到
2. **`.dockerignore`** 擋 `backend/` 裡不該送的（第 8 題，學習者答對「1 和 2」：`build`、`.gradle`）
3. secret 一律**執行時**用環境變數給（P4-02）——和 P3.5-02 拿掉 fallback 同一原則

**實際應用**

```
# 📍 Where: backend/.dockerignore
# 🎯 Why: 本機建置產物不送進 context；image 裡的 jar 一律在容器裡重新 build
build
.gradle
```

已經只 `COPY` 指定檔案，為什麼還要 `.dockerignore`？

| 理由 | 具體來說 |
|---|---|
| context 會**整包**送給 Docker | `build/` 6.2 MB、`.gradle/` 11 MB vs `src/` 708 KB；跑過 `bootJar` 後 `build/` 再多 72 MB |
| 防止以後有人寫 `COPY . .` | `build/` 裡的舊 jar 會被帶進去 → 回到 §1「取決於誰 build」 |

**context 用 `backend/` 的另一個好處（實測）：** build log 出現 `> Task :installGitHooks SKIPPED`——容器裡沒有 `../.git`，`build.gradle.kts` 的 `onlyIf` 守住。
若 context 改成 repo 根目錄又把 `.git` 帶進去，這個 task 會執行 `git`，而 JDK image 裡沒有 `git`。

**設計權衡**

| 優點 | 缺點 |
|------|------|
| secret 物理上進不了 image | build 若將來需要 `backend/` 以外的檔案，得換 context（目前沒有） |
| context 小、build 快 | `.dockerignore` 要和 `.gitignore` 分開維護 |

**常見誤解**
- ❌ 誤解：`./gradlew build` 在 Docker 裡只是比較慢
- ✅ 正解：整合測試需要 Docker daemon，`RUN` 裡沒有 → build 失敗
- ❌ 誤解：`RUN rm` 就能把 secret 從 image 拿掉
- ✅ 正解：前一層還在；只能從源頭不送進來

**一句話記憶法**
> 進了 layer 的東西刪不掉——不想讓它在 image 裡，就別讓它進 context。

---

## 5. jar 檔名：`*.jar` 的代價

---

**核心概念**
`*.jar` 讓版本號改了也不會壞，但它綁定「只能用 `bootJar`」。

**運作原理**（第 9 題，學習者答對「兩個都有」）
- `./gradlew bootJar` → 1 個 jar；`assemble`／`build` → **2 個**（多一個 `-plain.jar`，沒有套件、不能執行；scratch 實測）
- shell 依字母排序展開：`-` 在 `.` 之前 → `-jar backend-0.0.1-SNAPSHOT-plain.jar backend-0.0.1-SNAPSHOT.jar ...`
- 實測錯誤：`no main manifest attribute, in /l/backend-0.0.1-SNAPSHOT-plain.jar`，exit 1——**build 時大聲失敗**，不會做出壞 image

**決策（學習者選 A）：**

| 選項 | 做法 | 代價 |
|---|---|---|
| **A（採用）** | `build/libs/*.jar` | 綁定 `bootJar`；改成 `assemble` 會大聲失敗 |
| B | `tasks.bootJar { archiveFileName = "app.jar" }` | 本機和 CI 的檔名也變 |
| C | `tasks.jar { enabled = false }` | 擋住多一個 jar，但仍靠萬用字元 |

理由（導師代記，學習者未補充）：改動最少；出錯時是 build 失敗而不是壞 image。repo 裡沒有文件或 CI 引用 jar 檔名（已 grep）。

**實際應用**

```dockerfile
# 只能用 bootJar：assemble/build 會多產生 -plain.jar，下面的 *.jar 會展開成兩個檔案
RUN --mount=type=cache,target=/root/.gradle \
    ./gradlew bootJar --no-daemon
```

註解寫在**有人可能把 `bootJar` 改掉的那一行**，不是寫在 `*.jar` 那一行。

**常見誤解**
- ❌ 誤解：`build/libs/` 裡永遠只有一個 jar
- ✅ 正解：跑哪個 task 決定有幾個；Boot 的 `jar` task 會產生 `-plain.jar`

**一句話記憶法**
> 萬用字元綁的是「誰產生檔案」，所以守住產生它的那一行。

---

## 6. PID 1：exec form 與優雅關閉

---

**核心概念**
`docker stop` 只對 PID 1 送 `SIGTERM`；用 exec form，`java` 才是 PID 1、才收得到。

**運作原理**（第 10 題，學習者答對 B）

scratch 實測（帶 shutdown hook 的小程式）：

| 寫法 | PID 1 | `docker stop` | exit code | shutdown hook |
|---|---|---|---|---|
| exec form `["java", ...]` | `java` | 0.19 秒 | **143**（128+15） | ✅ |
| shell form `java ...` | `/bin/sh -c java ...` | 等到逾時 | **137**（128+9，SIGKILL） | ❌ |
| shell form＋`$JAVA_OPTS` | 同上 | 同上 | 137 | ❌ |

- Linux 的 PID 1 特例：沒有自己處理的信號，**預設動作不套用**、直接忽略
- Ubuntu 的 `/bin/sh` 是 `dash`（0.5.12）：不處理 SIGTERM、也不轉給子行程 → `java` 什麼都沒收到
- 逾時多久：Docker 文件寫預設 10 秒；這台 Docker Desktop 不加參數實測約 3 秒，`-t 10` 才等滿 10 秒
- Spring Boot 3.5.11 預設 `server.shutdown: graceful`、每階段最多等 `spring.lifecycle.timeout-per-shutdown-phase: 30s`（設定 metadata 已查）

**對這個專案的影響：**
- SIGKILL → 處理到一半的請求被切斷、連線池沒正常關閉
- `@Async` 佇列裡的點擊**哪種寫法都會遺失**：`spring.task.execution.shutdown.await-termination` 預設 `false`——P3-01 已接受的 best-effort 取捨，exec form 救不了它
- 🔴 P4-02：Spring 最多等 30 秒，Docker 只等 10 秒（這台 3 秒）→ compose 要設 `stop_grace_period`

**實際應用**

```dockerfile
# 📍 Where: backend/Dockerfile（最後一行）
ENTRYPOINT ["java", "org.springframework.boot.loader.launch.JarLauncher"]
```

驗收（Step 6）：`docker stop` 後 exit code **143**，log 有 `GracefulShutdown`。

靜態檢查：`docker build --check backend/` 會對 shell form 給 `JSONArgsRecommended` 警告（實測）。

**設計權衡**

| 優點 | 缺點 |
|------|------|
| `java` 直接收信號、優雅關閉 | 不經過 shell → 不能展開 `$JAVA_OPTS` 這類變數（→ §8 用 `JAVA_TOOL_OPTIONS` 解決） |

**常見誤解**
- ❌ 誤解：shell 會把 `SIGTERM` 轉給它啟動的程式
- ✅ 正解：當 PID 1 的 `dash` 直接忽略；`java` 等到 SIGKILL

**一句話記憶法**
> `docker stop` 只敲 PID 1 的門——讓 `java` 自己當 PID 1。

---

## 7. non-root：檔案留給 root

---

**核心概念**
用一個沒有額外權限的使用者執行；程式檔留給 root，app 只能讀、不能改。

**運作原理**（第 11 題，學習者答 A「能改，因為是 app 要執行的程式」——❌，正解 B 不能）

一行推論：`COPY` 沒加 `--chown` → 擁有者 `root:root`、權限 `644` → 對 `app` 來說是「其他人」，只有 `r--` → 能讀、能執行，不能改。

參考 image 實測：

```
uid=999(app) gid=999(app) groups=999(app)
-rw-r--r-- 1 root root 2176 ... /app/BOOT-INF/classes/application.yaml
touch: ... Permission denied        ← app 改不了
/tmp writable                       ← Tomcat 暫存目錄要用，本來就能寫
```

- 「執行它」只需要讀取權限；**執行 ≠ 擁有**
- base image 已有 `ubuntu`（uid 1000），但它在 `sudo`、`adm` 等群組裡（`id ubuntu` 實測）→ 自己建一個沒有額外群組的系統使用者

**實際應用**

```dockerfile
# 📍 Where: backend/Dockerfile（runtime stage）
FROM eclipse-temurin:21-jre
RUN groupadd --system app && useradd --system --gid app --no-create-home app
WORKDIR /app
# 不加 --chown：程式檔屬於 root，app 只能讀、不能改
COPY --from=build /workspace/extracted/dependencies/ ./
# ...
USER app
```

- `groupadd` 必須在 `USER app` **之前**：`USER` 之後的 `RUN` 都以 `app` 執行，沒權限建使用者

**設計權衡**

| 優點 | 缺點 |
|------|------|
| 被打穿時改不了 class 和設定；不是 root | app 若需要寫入某個目錄（目前沒有），要個別 chown 那個目錄 |

**常見誤解**
- ❌ 誤解：`app` 要執行這些檔案，所以能改它們
- ✅ 正解：擁有者是 root；`app` 只有讀取權限
- ❌ 誤解：`COPY --chown=app:app` 是比較安全的寫法（很多教學這樣寫）
- ✅ 正解：那會讓程式檔變成 `app` 擁有 → 攻擊者拿到 `app` 身分就能改；只 chown 真的需要寫入的目錄

**一句話記憶法**
> 讓 app 讀得到自己，但改不了自己。

---

## 8. 容器裡的 JVM 記憶體

---

**核心概念**
JVM 會讀到容器的記憶體上限，但預設只拿 25% 當 heap；用 `MaxRAMPercentage` 讓它跟著上限走。

**運作原理**（第 12 題，學習者答 C「主機記憶體的 25%」——❌，正解 B 256 MB）

JDK 10 起預設開 `UseContainerSupport` → 讀 cgroup 的上限 × `MaxRAMPercentage`（預設 25）。學習者的 C 在**沒設上限**時成立：

| 情境（實測） | `MaxHeapSize` |
|---|---|
| `-m 1g`，沒加參數 | **256 MB**（1 GB × 25%） |
| `-m 1g`＋`MaxRAMPercentage=75` | **768 MB** |
| **沒設 `-m`** | **8 GB**（這台主機 32 GB × 25%）← C |

- 25% 太保守：容器有 1 GB，大部分用不到
- 沒設上限：JVM 把整台主機當成自己的 → 🔴 P4-02 compose 一定要設記憶體上限
- 剩下 25% 給 heap 以外：metaspace、執行緒堆疊、Netty（Lettuce）的 direct buffer
- 超過 `-m` 上限 → Linux OOM kill，exit 137

**實際應用**

```dockerfile
# 📍 Where: backend/Dockerfile（runtime stage）
# 🎯 Why: JVM 自己讀這個環境變數，不需要 shell 展開 → exec form 也能用
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75"
```

- 執行時可用 `docker run -e JAVA_TOOL_OPTIONS=...` 覆蓋
- 啟動時 stderr 印 `Picked up JAVA_TOOL_OPTIONS: ...`（Logback 啟動前直接印，所以是純文字、不是 JSON）
- 驗證：`docker exec <c> java -XX:+PrintFlagsFinal -version | grep " MaxHeapSize "` → `805306368`（另起一個 JVM，吃同一個變數與上限）

**設計權衡**

| 優點 | 缺點 |
|------|------|
| heap 跟著上限調整，改上限不用改 image | 容器裡**每個** JVM 都會讀到（`docker exec` 跑 `java` 也會印 `Picked up`） |
| 不寫死 `-Xmx`：上限降到 512 MB 時不會 heap＋非 heap 超過上限 | 沒設 `-m` 時照樣以主機記憶體計算——要靠 compose 補上限 |

**常見誤解**
- ❌ 誤解：JVM 看不到容器的限制
- ✅ 正解：JDK 10 起看得到；但預設只拿 25%，而沒設限制時會以整台主機計算

**一句話記憶法**
> JVM 看得到籠子，但只敢用四分之一——告訴它用 75%，並且一定要給籠子。

---

## 9. 容器裡的 `localhost`

---

**核心概念**
每個容器有自己的網路空間，`localhost` 就是容器自己。

**運作原理**（第 13 題，學習者答對 B；追問：拿掉 `--network` 會怎樣，學習者答對 B）
- 參考 image 不覆蓋設定直接跑：`Connection to localhost:5432 refused`、`Application run failed`（exit 1）
- WSL 上 `bootRun` 會成功，是因為 compose 把 postgres 的 5432 發布到主機
- Docker **預設的 `bridge` 網路沒有依名稱解析的 DNS**；compose 建的 `url-shortener_app_network` 有 → `postgres`、`redis` 解析得到

**實際應用**（P4-01 驗收用；正式寫進 compose 是 P4-02）

```bash
# 📍 repo 根目錄；不改 application.yaml，用環境變數覆蓋（環境變數優先於 application.yaml）
docker run -d --name url-shortener-app \
  --network url-shortener_app_network \
  --env-file .env \
  -e SPRING_DATASOURCE_URL=jdbc:postgresql://postgres:5432/<DB_NAME> \
  -e SPRING_DATA_REDIS_HOST=redis \
  -m 1g -p 8080:8080 \
  url-shortener:dev
```

- `--env-file` 的變數不會在 shell 指令裡展開 → URL 裡的 DB 名稱要直接寫
- 失敗對照：`localhost:5432 refused`（少了 URL 覆蓋）、`UnknownHostException: postgres`（少了 `--network`）、
  `password authentication failed`（帳密與 postgres volume 初始化時不一致）、`Could not resolve placeholder 'JWT_SECRET'`／`WeakKeyException`（`.env` 沒設）

**常見誤解**
- ❌ 誤解：容器裡的 `localhost` 是我的電腦
- ✅ 正解：是容器自己；要連別的容器，用同一個自訂網路上的服務名稱

**一句話記憶法**
> 每個容器都住在自己的房子裡，`localhost` 只會敲到自己家的門。

---

## 10. 實作與驗收

---

**最終 Dockerfile**（`54c4ef8`）

```dockerfile
# syntax=docker/dockerfile:1
FROM eclipse-temurin:21-jdk AS build
WORKDIR /workspace
COPY gradlew settings.gradle.kts build.gradle.kts lombok.config ./
COPY gradle gradle
COPY src src
# 只能用 bootJar：assemble/build 會多產生 -plain.jar，下面的 *.jar 會展開成兩個檔案
RUN --mount=type=cache,target=/root/.gradle \
    ./gradlew bootJar --no-daemon
RUN java -Djarmode=tools -jar build/libs/*.jar extract --layers --launcher --destination extracted

FROM eclipse-temurin:21-jre
RUN groupadd --system app && useradd --system --gid app --no-create-home app
WORKDIR /app
# 不加 --chown：程式檔屬於 root，app 只能讀、不能改
COPY --from=build /workspace/extracted/dependencies/ ./
COPY --from=build /workspace/extracted/spring-boot-loader/ ./
COPY --from=build /workspace/extracted/snapshot-dependencies/ ./
COPY --from=build /workspace/extracted/application/ ./

ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75"
USER app
EXPOSE 8080
ENTRYPOINT ["java", "org.springframework.boot.loader.launch.JarLauncher"]
```

- `# syntax=` 是 parser directive，必須在**第一行**，上面不能有註解或空行
- `EXPOSE` 只是文件，不會開放 port；8081（management）不寫

**驗收結果**

| 驗收標準 | 結果 |
|---|---|
| 從 `backend/` build，不跑測試 | ✅ `docker build --check` 無警告 |
| 只有 JRE、non-root、無 secret | ✅ `uid=999(app)`；history 唯一的 `ENV` 是 `JAVA_TOOL_OPTIONS` |
| 改程式碼後相依層 `CACHED` | ✅ Step 4：只有 `application` 重建、Gradle 8.7 秒；history 中 `application` 14 秒前、`dependencies` 49 分鐘前 |
| 改回來再 build | ✅ 全部 `CACHED`（學習者預測 B 正確）——快取依**內容**，不依時間（`git restore` 剛改寫檔案照樣命中） |
| 接上 compose 啟動、`/livez` UP | ✅ `Started`、`with PID 1`、`Picked up JAVA_TOOL_OPTIONS`、heap 768 MB |
| 8081 沒對外 | ✅ 見下方 |
| 優雅關閉 | ✅ exit 143＋`GracefulShutdown` log |
| 大小比較 | ✅ 見下方 |

**image 大小（`docker images`，Docker Desktop）**

| | DISK USAGE | CONTENT SIZE |
|---|---|---|
| 單階段（JDK＋Gradle＋原始碼） | 1.71 GB | 589 MB |
| **多階段（`url-shortener:dev`）** | **599 MB** | **182 MB** |
| base `21-jre` | 461 MB | 121 MB |
| base `21-jre-alpine` | 287 MB | 75 MB |

`CONTENT SIZE`＝壓縮後（push／pull 實際傳輸量）；`DISK USAGE`＝壓縮檔＋解開後的檔案兩份。
驗算：新加的層解開約 76 MB、壓縮約 61 MB → 461 + 137 ≈ 599；121 + 61 = 182。

**8081 檢查與 `000` 的意思**（學習者提問）
- `-w '%{http_code}'` 印伺服器回的狀態碼；**連線沒建立 → 沒有狀態碼 → 印 `000`**（不是 HTTP 狀態碼）
- 看原因要看 curl 的 exit code：`7` 被拒絕、`28` 逾時
- ⚠️ **導師更正：** 原本的檢查點沒加 `--max-time`。這台 WSL（`mirrored` 網路模式）連到沒人聽的 port **不會被拒絕，而是等到逾時** → 會卡好幾分鐘

```bash
curl -sS --max-time 5 -o /dev/null -w '%{http_code}\n' localhost:8081/actuator/health; echo "exit=$?"
# 預期：000、exit=28
```

| 從哪裡連 | port | 結果 |
|---|---|---|
| 主機 | 8080 | 200（`-p 8080:8080`） |
| 主機 | 8081 | 000（exit 28） |
| 主機 | 8099（沒人用） | 000（exit 28）——和 8081 一樣 |
| 容器內（`docker exec ... curl`） | 8081 | 200 |

→ app 有在聽 8081，但從主機看和沒人用的 port 沒差別 = 沒有發布。JRE image 裡有 `/usr/bin/curl`（P4-02 healthcheck 可用）。

**決策：runtime base 維持 `eclipse-temurin:21-jre`（學習者拍板）**
- alpine 省 46 MB（壓縮後），但 base 層每台機器只下載一次；有 layered jar 後平常部署只傳 541 kB
- 留著 glibc 與完整除錯工具；目前套件裡沒有任何 `.so`（導師逐一檢查），換 musl 的風險今天不存在，但省下的也不多
- 重評時機：需要頻繁在新機器上冷啟動（自動擴展），或磁碟吃緊

**commit 前抓到的兩件事**
- `git status` 是 `AM`：暫存區裡 `.dockerignore` 是**空的**、`Dockerfile` 只有 4 行（IDE 建檔時自動 add）→ commit 前再 `git add`
- IDE 存成 CRLF：`git add` 時轉 LF；`.dockerignore` 用 CRLF 照樣排除（scratch 實測）

**副作用（導師造成）：** 導師在 scratch 的 build 預熱了同一台 BuildKit builder 的快取與 cache mount →
學習者第一次 build 的 12 層和參考 image **digest 完全相同**、沒有經歷冷 build。反過來也證明學習者的 Dockerfile 與驗證過的版本 byte-for-byte 一致。

**最後一題**（學習者答對 B）：Dockerfile 不跑測試，紅燈 commit 照樣 build 得出 image——風險由**流程**擋：只從 CI（`./gradlew check`）通過的 commit build image。
P4-06 部署時改成 CI 綠燈後自動 build、用 commit SHA 當 tag。

---

## 11. 主題關聯圖

```
P1-02 compose（postgres/redis）    P2.5-07/P3.5-06 CI（./gradlew check）
          │                                   │ 測試在這裡跑
          ▼                                   ▼
┌──────────────────── backend/Dockerfile（P4-01）────────────────────┐
│ build stage（21-jdk）                                              │
│   COPY 建置檔 → COPY src → bootJar（cache mount）→ extract --layers  │
│        §2 層快取                         §5 *.jar  §3 layered jar   │
│ runtime stage（21-jre）                                            │
│   useradd → 4×COPY（不 chown）→ JAVA_TOOL_OPTIONS → USER → ENTRYPOINT│
│     §7 non-root      §3          §8 記憶體               §6 PID 1   │
└────────────────────────────────────────────────────────────────────┘
   ▲ context＝backend/、.dockerignore（§4）   P3.5-02：secret 只在執行時給
          │
          ▼
P4-02 compose 加入 app：服務名稱取代 localhost（§9）、stop_grace_period（§6）、
      記憶體上限（§8）、healthcheck 打 8080 /readyz（P3-05）、8081 不進 ports:
          │
          ▼
P4-06 部署：CI 綠燈 → build image → commit SHA tag
```

---

## 12. 建議的下一步

1. **實作（下一個 P-task）：** **P4-02** `docker-compose.yml` 加入 app、health checks、環境變數。這堂留下的地雷：
   - 容器裡的 `localhost` → datasource／redis 的主機要可設定（`application.yaml` 現在寫死 `localhost`）
   - `stop_grace_period` 對齊 Spring 的 30 秒優雅關閉
   - 一定要設記憶體上限（沒設 → heap 以主機 32 GB 計算）
   - healthcheck 打 8080 `/readyz`（P3-05 決策）；image 裡有 `curl`；8081 **絕不**進 `ports:`
   - `JWT_SECRET` 沒設時別讓 compose 把它變成空字串（PROJECT-NOTES：考慮 `${JWT_SECRET:?…}`）
2. **閱讀：** Spring Boot 文件「Efficient Container Images」與「Dockerfiles」（layered jar、`jarmode=tools`）；
   Docker 文件「Multi-stage builds」「Cache mounts」「Build checks」
3. **思考：** CI 每次都是全新 runner，cache mount 是空的——P4-06 要在 CI 裡自動 build image 時，要怎麼讓 CI 也有 Gradle 快取和 layer 快取？代價是什麼？

---

*此筆記由 Backend Tutor（Socratic Teaching Session）生成。*
