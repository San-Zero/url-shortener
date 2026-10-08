# Essential backend developer skills

**Created:** 2/22/2026 23:36:57  
**Updated:** 3/4/2026 4:50:28  
**Exported:** 3/8/2026 14:59:15  
**Link:** [https://claude.ai/chat/c34f7877-42ba-460f-8980-85dd33fe39ce](https://claude.ai/chat/c34f7877-42ba-460f-8980-85dd33fe39ce)  

## Prompt:
2/24/2026, 4:23:47 AM

I want to be a good backend developer. What skills should I need to know? Reply to me in Traditional Chinese



## Response:
2/24/2026, 4:24:07 AM

````plaintext
Thought process: Scrutinized grammar and prepared multilingual backend developer guidance.

The user asked in English, so I should check grammar and provide suggestions. They explicitly requested a reply in Traditional Chinese.

Grammar check: "What skills should I need to know?" - slightly awkward, better: "What skills do I need to know?" or "What skills should I have?"

This is Type A question. Let me respond in Traditional Chinese as requested.
````

✅ **Suggested phrasing:** *"What skills do I need to become a good backend developer?"*

---

## 🧑‍💻 成為優秀後端工程師所需的核心技能

### 🏗️ 1. 程式語言與框架

扎實掌握至少一門後端語言是基礎。常見選擇包括 Java（Spring Boot）、Go、Python（FastAPI / Django）、Node.js 等。重點不只是會寫，而是理解語言的運作機制、記憶體管理與並發模型。

### 🗄️ 2. 資料庫

這是許多後端工程師的弱點，也是面試高頻考點。需要掌握：
- **關聯式資料庫**（PostgreSQL、MySQL）：SQL 查詢優化、索引設計、Transaction 與 ACID 特性
- **非關聯式資料庫**（Redis、MongoDB）：適用場景與資料建模
- **資料庫設計原則**：正規化、分片（Sharding）、複寫（Replication）

### 🌐 3. API 設計

理解並能設計良好的 RESTful API，進階則需了解 gRPC 與 GraphQL。重點在於 API 版本控制、錯誤處理規範與文件撰寫（OpenAPI / Swagger）。

### ⚙️ 4. 系統設計與分散式系統

這是資深工程師與初階工程師最大的分水嶺：
- **負載均衡、快取策略、訊息佇列**（Kafka、RabbitMQ）
- **CAP 定理、一致性模型**
- **微服務架構 vs 單體架構的取捨**

### 🔒 5. 資安基礎

包含 OAuth 2.0 / JWT 認證授權機制、SQL Injection 防禦、HTTPS 與加密概念，以及 Rate Limiting 設計。

### 🐳 6. DevOps 與部署

現代後端工程師需具備基本的 Docker 與 Kubernetes 知識、CI/CD 流程概念，以及雲端平台（AWS / GCP）的基礎使用經驗。

### 📊 7. 可觀測性（Observability）

系統上線後，要能監控、追蹤與排查問題。需了解 Logging（結構化日誌）、Metrics（Prometheus）與 Distributed Tracing（OpenTelemetry）。

### 🧠 8. 電腦科學基礎

資料結構與演算法是面試必考項目，作業系統（Process、Thread、I/O 模型）與網路協定（TCP/IP、HTTP/2、DNS）的理解也是長期競爭力的根基。

---

> 🔭 **You might also want to explore:**
> 1. How to systematically prepare for system design interviews at international tech companies?
> 2. What are the key differences between Go and Java for backend development, and how to choose between them?
> 3. What are the most effective strategies for improving database query performance in production systems?



## Prompt:
2/24/2026, 4:27:53 AM

我需要一個可以用來練習這些核心技能的專案



## Response:
2/24/2026, 4:28:12 AM

````plaintext
Thought process: Navigated language preference conflict regarding Traditional Chinese response.

The user is asking in Traditional Chinese for a project to practice backend skills. Let me respond accordingly.

💬 Translation first, then answer in Traditional Chinese as requested (wait, the preference says "Always respond in English unless I explicitly request an explanation in Traditional Chinese" - but the user is asking in Chinese, so I should translate their question and respond... but they also said "Reply to me in Traditional Chinese" in the previous message. Actually the previous message explicitly asked for Traditional Chinese, but this message doesn't. However, since the user is writing in Chinese, I should respond in English per the preferences, but translate their question first.

Wait, re-reading: "Always respond in English unless I explicitly request an explanation in Traditional Chinese". The user didn't explicitly request Traditional Chinese this time, so I should respond in English.
````

> 💬 **Your question in English:** *"I need a project that I can use to practice these core backend skills."*

---

## 🚀 The Recommended Practice Project: **URL Shortener Service**

This is one of the best starter projects for backend engineers because it's simple enough to build quickly, yet deep enough to incorporate virtually every core skill mentioned.

### 🎯 Core Features to Implement

- Users can submit a long URL and receive a shortened one (e.g., `short.ly/xK92p`)
- Redirection from short URL to the original URL
- Click tracking and basic analytics (count, timestamp, geo)
- User accounts with authentication (JWT / OAuth)
- Rate limiting to prevent abuse

---

### 🗄️ Skills You'll Practice

- **Database design** — store URLs, users, and click events; design indexes for fast lookup
- **Caching** — use Redis to cache hot URLs and drastically reduce DB reads
- **API design** — build a clean RESTful API with proper error handling and versioning
- **Auth** — implement JWT-based login and protect private routes
- **System design thinking** — handle hash collision, short code generation strategies (Base62 encoding)
- **Containerization** — Dockerize the service and write a `docker-compose` for local development
- **Observability** — add structured logging and expose a `/metrics` endpoint

---

### 📈 How to Scale This Project Over Time

You can grow this project in phases to match your skill level:

- **Phase 1 (Beginner):** Single service, PostgreSQL, basic REST API
- **Phase 2 (Intermediate):** Add Redis caching, rate limiting, and user auth
- **Phase 3 (Advanced):** Split into microservices, add a message queue (Kafka) for async analytics, and deploy on a cloud platform

---

### 🛠️ Suggested Tech Stack (based on your background)

Since you're targeting international backend roles and have experience with Go and Java, a strong choice would be to **build it twice** — once in **Go** for performance and simplicity, and once in **Java Spring Boot** for enterprise-style architecture. This directly strengthens your interview positioning.

---

> 🔭 **You might also want to explore:**
> 1. How to design the short code generation algorithm to handle billions of URLs without collision?
> 2. How would you architect this service to handle 10,000 redirects per second — what bottlenecks appear first?
> 3. What does a production-ready Dockerfile and CI/CD pipeline look like for a Go or Spring Boot service?



## Prompt:
3/4/2026, 12:48:14 AM

我決定使用Java Springboot來實現URL Shortener Service，我想像個架構師/工程師，來實現這個專案，我想要先確定位來實現的方向，請你建立一個分析報告和TODO



## Response:
3/4/2026, 12:51:02 AM



````plaintext
Thought process: 籌劃URL縮短服務架構與實施藍圖。

The user wants to build a URL Shortener Service using Java Spring Boot, and wants to approach it like an architect/engineer. They want an analysis report and TODO list. Let me create a proper document for this.

Let me check the docx skill first since this is a document creation request.
````

> 💬 **Your question in English:** *"I've decided to use Java Spring Boot to implement the URL Shortener Service. I want to approach this like an architect/engineer. I'd like to first confirm the direction of implementation — please create an analysis report and TODO list."*

Let me check the document skill first and then build your report!

````plaintext
View: Reading docx skill
````

````plaintext
Thought process

Let me try the pdf skill or just create a well-formatted markdown document.
````

````plaintext
View: Check available skills
````

````plaintext
Create File: Creating URL Shortener architecture analysis report and TODO
````

````plaintext
Create File: Creating URL Shortener architecture report
````

````plaintext
Bash Tool: Copy to outputs
````

````plaintext
Bash Tool: Check output directory
````

````plaintext
Present File: /home/claude/url-shortener-analysis.md
````

Your architecture report is ready! Here's a quick summary of what's inside:

## 📄 Report Overview

The document is structured across **10 sections** covering everything you need to start like a real architect:

- **Sections 1–3** define what you're building — functional requirements (F1–F9) prioritized by MoSCoW, and clear non-functional targets (p99 < 50ms, 99.9% uptime)
- **Section 4** lays out the full system architecture — the redirect critical path with Redis cache-aside, and the Base62 encoding algorithm for collision-free short code generation
- **Section 5** gives you production-ready SQL DDL for all 3 tables with proper indexes
- **Section 6** uses a hexagonal (ports & adapters) structure — clean separation between domain, application, infrastructure, and REST layers
- **Sections 7–8** cover security design (JWT + BCrypt + Bucket4j) and the full tech stack table
- **Section 9** breaks down **26 concrete TODOs** across 4 phases (6 weeks total)
- **Section 10** defines your Definition of Done with measurable success metrics

---

> 🔭 **You might also want to explore:**
> 1. Should we start with **P1-01** right now — generating the full Gradle project structure with all dependencies pre-configured?
> 2. How does the **Base62 encoding** algorithm work in detail, and what are the edge cases to handle?
> 3. What does a proper **Hexagonal Architecture** look like in Spring Boot, and why is it better than a standard layered architecture for this project?

> File: /home/claude/url-shortener-analysis.md



## Prompt:
3/4/2026, 12:54:17 AM

我想確認 Java Springboot也適用 Hexagonal-Inspired的專案架構嗎? 還有其他架構的選擇嗎?



## Response:
3/4/2026, 12:54:52 AM



````plaintext
Thought process: 評估了 Hexagonal 架構適用性與替代方案。

The user is asking about whether Hexagonal Architecture is suitable for Java Spring Boot, and what other architecture options exist.
````

> 💬 **Your question in English:** *"I want to confirm — is Hexagonal Architecture suitable for Java Spring Boot projects? And are there other architecture options to consider?"*

---

## 🏛️ Is Hexagonal Architecture Suitable for Spring Boot?

Yes, absolutely. Spring Boot is one of the **best frameworks** for implementing Hexagonal Architecture because its core mechanisms map almost perfectly to the pattern's concepts.

### 🔗 How Spring Boot Maps to Hexagonal Concepts

| Hexagonal Concept | Spring Boot Mechanism |
|---|---|
| **Port** (interface) | Java `interface` in `domain/port/` |
| **Adapter** (implementation) | `@Repository`, `@Service`, `@RestController` |
| **Dependency Inversion** | `@Autowired` / Constructor Injection |
| **Application Core isolation** | `domain/` and `application/` modules have zero Spring dependencies |
| **Testability** | Swap real adapters with mocks via `@MockBean` / Testcontainers |

The key principle is that your **domain and application layers never import Spring annotations**. Only the infrastructure and interface layers depend on Spring — making your business logic portable, testable, and framework-independent.

---

## 🗂️ Other Architecture Options to Consider

### 🅐 Option 1 — Classic Layered Architecture (N-Tier)

```
┌──────────────────────┐
│   Controller Layer   │  ← @RestController
├──────────────────────┤
│   Service Layer      │  ← @Service
├──────────────────────┤
│  Repository Layer    │  ← @Repository / JPA
├──────────────────────┤
│   Database           │
└──────────────────────┘
```

**✅ Pros:** Simple to understand, widely taught, fast to scaffold, familiar to all Java developers.

**⚠️ Cons:** Layers tend to bleed into each other over time. Business logic often leaks into controllers or repositories. Hard to test without a running database.

**📌 Best for:** Small projects, quick prototypes, or teams new to Spring Boot.

---

### 🅑 Option 2 — Hexagonal Architecture (Ports & Adapters) ⭐ Recommended

```
         ┌─────────────────────────────┐
         │        Application Core      │
         │  ┌────────────────────────┐  │
[REST] ──┼─►│   Application Service  │◄─┼── [DB Adapter]
[CLI]  ──┼─►│   (Use Cases / Ports)  │◄─┼── [Redis Adapter]
[Queue]──┼─►│                        │◄─┼── [External API Adapter]
         │  └────────────────────────┘  │
         └─────────────────────────────┘
```

**✅ Pros:** Business logic is completely isolated and testable without any infrastructure. Easy to swap adapters (e.g., replace PostgreSQL with MongoDB without touching business logic). Excellent for long-lived, growing projects.

**⚠️ Cons:** More boilerplate upfront — you need to define interfaces (ports) before writing implementations. Steeper learning curve for beginners.

**📌 Best for:** Projects that need to scale in complexity, or when you want to practice real-world architecture patterns for interviews.

---

### 🅒 Option 3 — Domain-Driven Design (DDD) Slices

```
src/
├── url/               ← "URL" bounded context
│   ├── UrlController.java
│   ├── UrlService.java
│   ├── UrlRepository.java
│   └── Url.java
│
├── auth/              ← "Auth" bounded context
│   ├── AuthController.java
│   └── ...
│
└── analytics/         ← "Analytics" bounded context
    └── ...
```

**✅ Pros:** All code for one feature lives together — extremely easy to navigate. Natural path toward microservices (each slice becomes a service). Low cognitive overhead per feature.

**⚠️ Cons:** Can lead to duplicated utilities across slices. Requires discipline to prevent cross-slice dependencies from becoming tangled.

**📌 Best for:** Medium to large projects, or when you anticipate splitting into microservices later.

---

### 🅓 Option 4 — CQRS (Command Query Responsibility Segregation)

```
Write Side (Commands)         Read Side (Queries)
─────────────────────         ───────────────────
POST /api/urls                GET /{shortCode}
  → CreateUrlCommand            → ReadUrlQuery
  → CommandHandler              → QueryHandler
  → PostgreSQL (write)          → Redis / Read replica
```

**✅ Pros:** Read and write paths are optimized independently. Perfect when read volume far exceeds write volume — which is exactly the URL shortener's use case (millions of redirects vs. a few URL creations).

**⚠️ Cons:** Overkill for simple CRUD. Introduces eventual consistency complexity if combined with event sourcing.

**📌 Best for:** Systems with asymmetric read/write loads. Great to layer on top of Hexagonal as a Phase 3 enhancement.

---

## 🏆 Recommendation for Your Project

For this URL Shortener, the best approach is:

> **Hexagonal Architecture as the base structure, with DDD-style feature slicing as you grow.**

Start with Hexagonal because it enforces good habits and makes your code highly testable. As you add more features (auth, analytics), you can naturally organize them into DDD-style bounded contexts within the same hexagonal structure. This combination is what most senior engineers and architects would choose for a project of this scope.

---

> 🔭 **You might also want to explore:**
> 1. How do you write a unit test for `UrlService` in Hexagonal Architecture without spinning up a real database?
> 2. When does a project become complex enough that you should consider splitting it into microservices?
> 3. How does CQRS integrate with Spring Boot in practice — what does a `CommandHandler` and `QueryHandler` look like in code?



## Prompt:
3/4/2026, 1:00:06 AM

我應該使用Gradle還是Maven



## Response:
3/4/2026, 1:00:32 AM



````plaintext
Thought process: 評估Gradle與Maven的選擇考量。

The user is asking whether to use Gradle or Maven for their Spring Boot project.
````

> 💬 **Your question in English:** *"Should I use Gradle or Maven for this project?"*

---

## ⚔️ Gradle vs Maven — Which Should You Choose?

Both are mature, production-proven build tools fully supported by Spring Boot. The right choice depends on your priorities.

---

## 📊 Direct Comparison

| Dimension | Maven | Gradle |
|---|---|---|
| **Configuration** | XML (`pom.xml`) — verbose but explicit | Kotlin/Groovy DSL (`build.gradle.kts`) — concise |
| **Build Speed** | Slower — no incremental builds by default | ⚡ Faster — incremental builds + build cache |
| **Learning Curve** | Easier — massive documentation, Stack Overflow coverage | Steeper — DSL takes time to get comfortable with |
| **Industry Adoption** | Dominant in enterprise Java | Dominant in Android; growing fast in backend |
| **Spring Boot Support** | First-class ✅ | First-class ✅ |
| **Dependency Management** | `pom.xml` — rigid but predictable | `build.gradle.kts` — flexible, programmable |
| **Multi-module Projects** | Verbose to configure | Much cleaner and more powerful |
| **IDE Support** | Excellent (IntelliJ, Eclipse, VS Code) | Excellent (IntelliJ, Eclipse, VS Code) |
| **CI/CD Integration** | Battle-tested everywhere | Fully supported, slightly more config needed |

---

## 🔍 The Real Deciding Factors

### 🏢 If your goal is enterprise job readiness
Most large enterprises (banking, insurance, government-adjacent systems) still run on **Maven**. If you're targeting those roles, Maven familiarity is directly valuable. The `pom.xml` format is also easier for teams to read without knowing the build tool deeply.

### ⚡ If your goal is modern backend development
**Gradle with Kotlin DSL** is the direction the industry is moving. Google chose Gradle as the official Android build tool, and many modern Spring Boot projects — especially those that will grow into multi-module structures — benefit significantly from Gradle's speed and flexibility.

### 🎓 If your goal is learning
**Maven** is easier to start with because its conventions are rigid — there are fewer decisions to make. You write XML, the lifecycle is fixed, and it just works. Gradle is more powerful but you'll spend more time learning the DSL itself.

---

## 🏆 Recommendation for Your Project

Given that your URL Shortener is a **learning-focused, modern Spring Boot project** where you want to practice real-world patterns:

> **Use Gradle with Kotlin DSL (`build.gradle.kts`)**

Here's why this fits your specific situation:
- Spring Initializr generates clean Gradle Kotlin DSL projects out of the box
- Build times are noticeably faster during active development (you'll run builds constantly)
- The Kotlin DSL gives you type-safety and IDE autocompletion in IntelliJ — fewer typos, faster navigation
- Multi-module setup (if you ever split into modules per Hexagonal layer) is significantly cleaner in Gradle
- It's the better long-term skill investment for modern backend roles

---

## 📄 What Your `build.gradle.kts` Will Look Like

```kotlin
plugins {
    java
    id("org.springframework.boot") version "3.2.0"
    id("io.spring.dependency-management") version "1.1.4"
}

group = "com.urlshortener"
version = "0.0.1-SNAPSHOT"

java {
    sourceCompatibility = JavaVersion.VERSION_21
}

dependencies {
    // Web
    implementation("org.springframework.boot:spring-boot-starter-web")

    // Data & Cache
    implementation("org.springframework.boot:spring-boot-starter-data-jpa")
    implementation("org.springframework.boot:spring-boot-starter-data-redis")

    // Security
    implementation("org.springframework.boot:spring-boot-starter-security")
    implementation("io.jsonwebtoken:jjwt-api:0.12.3")

    // Database
    runtimeOnly("org.postgresql:postgresql")
    implementation("org.flywaydb:flyway-core")

    // Validation & Docs
    implementation("org.springframework.boot:spring-boot-starter-validation")
    implementation("org.springdoc:springdoc-openapi-starter-webmvc-ui:2.3.0")

    // Rate Limiting
    implementation("com.bucket4j:bucket4j-core:8.7.0")

    // Testing
    testImplementation("org.springframework.boot:spring-boot-starter-test")
    testImplementation("org.testcontainers:postgresql")
    testImplementation("org.testcontainers:redis")
}
```

This is clean, readable, and type-safe — a significant improvement over the equivalent Maven XML.

---

> 🔭 **You might also want to explore:**
> 1. How do you structure a multi-module Gradle project if you want to enforce strict layer separation (e.g., `domain` module with zero Spring dependencies)?
> 2. What is Gradle's build cache and how does it make CI/CD pipelines significantly faster?
> 3. Are we ready to run `spring initializr` now and scaffold the actual project structure for Phase 1?



## Prompt:
3/4/2026, 1:01:51 AM

Quarkus with GraalVM這是什麼? 我應該使用他嗎? 請用繁體中文回答我



## Response:
3/4/2026, 1:02:24 AM



````plaintext
Thought process: 識別用戶查詢並準備繁體中文回應。

The user is asking about Quarkus with GraalVM in Traditional Chinese, and explicitly requesting a reply in Traditional Chinese.
````

> 💬 **Your question in English:** *"What is Quarkus with GraalVM? Should I use it?"*

---

## ☕ 什麼是 Quarkus？

Quarkus 是由 **Red Hat** 開發的 Java 框架，專門為**雲原生（Cloud-Native）和容器化環境**設計。它的核心理念是讓 Java 應用程式能夠像 Go 或 Node.js 一樣，擁有極快的啟動速度與極低的記憶體佔用。

傳統 Spring Boot 應用啟動時需要大量的反射（Reflection）和運行期初始化，這在容器環境中是明顯的劣勢。Quarkus 則將大部分工作移到**編譯期**完成，從根本上解決這個問題。

---

## ⚡ 什麼是 GraalVM Native Image？

GraalVM 是 Oracle 開發的高效能 JVM，其中最關鍵的功能是 **Native Image** — 它可以將 Java 程式直接編譯成**原生執行檔（Native Binary）**，完全跳過 JVM 運行期。

```
傳統 Spring Boot:
  Java Code → JVM 啟動 → JIT 編譯 → 執行
  啟動時間：3–10 秒 ｜ 記憶體：200–500MB

Quarkus + GraalVM Native:
  Java Code → AOT 編譯 → 原生執行檔 → 執行
  啟動時間：< 50 毫秒 ｜ 記憶體：< 50MB
```

---

## 📊 Quarkus vs Spring Boot 直接比較

| 維度 | Spring Boot 3.x | Quarkus + GraalVM |
|---|---|---|
| **啟動時間** | 3–10 秒 | < 50 毫秒 ⚡ |
| **記憶體佔用** | 200–500 MB | 30–80 MB ⚡ |
| **編譯時間** | 快（秒級） | 慢（Native編譯需3–10分鐘）|
| **生態系豐富度** | 🏆 極為成熟 | 持續成長中 |
| **學習資源** | 🏆 極為豐富 | 相對較少 |
| **開發體驗** | 成熟穩定 | 優秀（Dev Mode 熱重載）|
| **反射/動態代理支援** | 完整支援 | 有限制，需額外設定 |
| **Kubernetes 整合** | 需額外設定 | 🏆 原生支援 |
| **企業採用率** | 🏆 主流 | 快速成長，尚未主流 |

---

## 🎯 Quarkus 真正發光的場景

Quarkus + GraalVM 在以下情境具有壓倒性優勢：

- **Serverless / FaaS（如 AWS Lambda）** — 冷啟動時間從數秒縮短到毫秒級，直接影響費用與使用者體驗
- **微服務大規模部署** — 數百個容器同時運行時，記憶體節省非常顯著
- **Kubernetes 環境** — Pod 啟動極快，滾動更新幾乎無感知
- **邊緣運算（Edge Computing）** — 資源受限環境下 Java 終於有競爭力

---

## 🤔 那我應該用在 URL Shortener 專案嗎？

**結論：現階段不建議使用。** 理由如下：

### ❌ 不適合的原因

**學習成本與回報不成比例。** 你目前的目標是練習後端核心技能 — 資料庫設計、快取策略、JWT 認證、系統架構。Quarkus 的限制（反射支援受限、部分 Spring 生態無法直接移植）會讓你花大量時間在框架本身的坑，而非真正的後端知識。

**編譯等待時間破壞開發節奏。** Native Image 編譯一次需要 3–10 分鐘，對於學習型專案來說，這個迴圈非常痛苦。

**Spring Boot 是業界標準面試語言。** 大部分後端面試討論的架構、設計模式、問題場景，預設都是 Spring Boot 環境。先把 Spring Boot 掌握紮實，對求職更有直接幫助。

### ✅ 什麼時候值得學 Quarkus？

> 當你的 Spring Boot 基礎已經紮實，開始接觸 Kubernetes 或 Serverless 架構時，Quarkus 是非常值得深入的下一步技能。

---

## 🗺️ 建議的學習路徑

```
現在          →    6個月後        →    1年後
Spring Boot       Spring Boot        Quarkus / GraalVM
+ Hexagonal       + Kubernetes       + Native Image
+ PostgreSQL      + Docker Swarm     + Serverless
+ Redis           + Observability    + Edge Computing
（打好地基）       （學會部署）        （進階優化）
```

---

> 🔭 **You might also want to explore:**
> 1. Spring Boot 3.x 本身也開始支援 GraalVM Native Image，它和 Quarkus 的 Native 支援有何差異？
> 2. 什麼是 Serverless 架構？URL Shortener 如果部署在 AWS Lambda 上，架構會有哪些根本性的改變？
> 3. 我們是否可以開始進行 P1-01 — 使用 Spring Initializr 初始化專案並建立完整的 Gradle 專案結構？



## Prompt:
3/4/2026, 1:06:06 AM

我想知道SWE SaaS等專業術語是什麼，還有哪些專業術語我需要知道



## Response:
3/4/2026, 1:06:43 AM



````plaintext
Thought process: 組織專業術語教學，按類別結構化呈現給使用者。

The user is asking about professional terminology like SWE, SaaS, and wants to know what other terms they should know. This is a good learning opportunity. Let me think about how to approach this with the teaching style guidelines.

This isn't an advanced PhD-level question, so I should apply the pedagogical principles. I should start by understanding what they already know, then guide them through the terms. But given the broad nature of the question, I'll provide a structured glossary while making it engaging.

Let me think about what terms are important for a backend developer to know, organized by category.
````

> 💬 **Your question in English:** *"I want to know what professional terms like SWE and SaaS mean, and what other terms I should know."*

---

Great question — and before I dive in, let me ask you something first:

When you see terms like **SaaS**, **API**, or **DevOps** in job descriptions or technical articles, do you feel like you roughly understand the concept but can't precisely explain it, or does it feel completely unfamiliar?

This matters because there's a big difference between *recognizing* a term and being able to *use it correctly in a technical conversation or interview*. 💡

---

## 🗂️ Essential Tech Glossary — Organized by Category

---

### 👨‍💻 Career & Role Terms

**SWE** — Software Engineer. The standard job title for developers at most tech companies (especially FAANG/Big Tech). When a job post says "Senior SWE", it means Senior Software Engineer.

**IC** — Individual Contributor. An engineer who writes code and delivers technical work directly, as opposed to a manager. Most engineers start as ICs.

**TL / Tech Lead** — A senior engineer who guides technical direction for a team, without necessarily being a manager.

**EM** — Engineering Manager. Manages people, not code. Different from a Tech Lead.

---

### ☁️ Business & Product Model Terms

**SaaS** — Software as a Service. Software delivered over the internet via subscription, rather than installed locally. Examples: Slack, Notion, GitHub, your URL Shortener *could* be positioned as a SaaS product.

**PaaS** — Platform as a Service. A cloud environment where developers deploy apps without managing the underlying servers. Examples: Heroku, Google App Engine.

**IaaS** — Infrastructure as a Service. Raw cloud computing resources (VMs, storage, networking) you manage yourself. Examples: AWS EC2, GCP Compute Engine.

**B2B / B2C** — Business-to-Business / Business-to-Consumer. Describes who your product's customers are. A URL shortener targeting marketing teams is B2B; one targeting general users is B2C.

---

### 🏗️ System Design & Architecture Terms

**Latency** — The time it takes for a single request to complete. Your project targets p99 < 50ms for redirects.

**Throughput** — How many requests a system can handle per unit of time. Your project targets 10,000 redirects/sec.

**p99 (99th Percentile)** — 99% of requests complete within this time. It's a more honest measure than "average" because it captures worst-case real user experience.

**Horizontal Scaling** — Adding more machines to handle load. The opposite is Vertical Scaling (making one machine bigger).

**CAP Theorem** — A foundational distributed systems principle: a distributed system can only guarantee two of three properties simultaneously — **C**onsistency, **A**vailability, **P**artition Tolerance.

**SLA / SLO / SLI** — Three related reliability terms:
- **SLI** (Service Level Indicator): a measured metric, e.g. "redirect success rate"
- **SLO** (Service Level Objective): your internal target, e.g. "99.9% success rate"
- **SLA** (Service Level Agreement): a contractual promise made to customers

---

### 🔧 Backend & Infrastructure Terms

**CRUD** — Create, Read, Update, Delete. The four basic database operations behind almost every backend feature.

**ORM** — Object-Relational Mapper. A library that lets you interact with a database using objects instead of raw SQL. In your project: Hibernate / Spring Data JPA.

**CI/CD** — Continuous Integration / Continuous Deployment. Automating the process of testing and deploying code on every push. Tools: GitHub Actions, Jenkins, GitLab CI.

**IaC** — Infrastructure as Code. Managing servers and cloud resources via code (e.g., Terraform) instead of clicking through a console.

**Idempotency** — A critical API design concept: calling the same operation multiple times produces the same result. Example: a `PUT` request to update a URL should be idempotent; submitting it 5 times should not create 5 records.

**TTL** — Time To Live. How long a cached entry (or a URL, in your project) remains valid before expiring.

---

### 🔒 Security Terms

**JWT** — JSON Web Token. A compact, self-contained token used for authentication. Already in your project's design.

**OAuth 2.0** — An authorization framework allowing users to log in via a third-party provider (e.g., "Login with Google") without sharing passwords.

**RBAC** — Role-Based Access Control. Controlling what users can do based on their assigned role (e.g., admin vs regular user).

**XSS / CSRF / SQLi** — Three classic web security vulnerabilities: Cross-Site Scripting, Cross-Site Request Forgery, SQL Injection. Every backend engineer should be able to explain and defend against all three.

---

### 📊 Observability Terms

**Observability (O11y)** — The ability to understand what's happening inside a system from its outputs. Built on three pillars: Logs, Metrics, and Traces.

**APM** — Application Performance Monitoring. Tools like Datadog or New Relic that give real-time visibility into app performance.

**Distributed Tracing** — Tracking a single request as it flows across multiple services. Critical for microservices debugging.

---

## 🧭 Now, a question for you

Looking at this list, which category feels **most unfamiliar** to you right now — Career terms, System Design concepts, or Security terms?

That'll help us figure out where to spend more time digging deeper. 🎯

---

> 🔭 **You might also want to explore:**
> 1. What does **idempotency** mean in practice for your URL Shortener API — which of your endpoints must be idempotent and why?
> 2. How do **SLI, SLO, and SLA** apply concretely to your URL Shortener's success metrics defined in the architecture document?
> 3. What is the difference between **Authentication and Authorization**, and how do JWT and RBAC each address one of these two concerns?



## Prompt:
3/4/2026, 1:07:26 AM

Start to implement P1-01



## Response:
3/4/2026, 1:07:38 AM



````plaintext
Thought process: Weighed collaborative guidance against direct implementation approach.

The user wants to start implementing P1-01: "Initialize Spring Boot project with Gradle, configure dependencies." This is a practical coding task. Given the teaching style instructions, I should guide them through the process rather than just doing it for them. Let me ask what they already know and guide them.

However, they said "Start to implement P1-01" - this is a direct request to start building. Let me balance between doing the work and teaching. I should ask a few guiding questions first to assess their knowledge, then proceed collaboratively.

Let me think about what P1-01 entails:
- Initialize Spring Boot project with Gradle (Kotlin DSL)


- Configure the dependencies we designed in the build.gradle.kts file

I should ask them what they know about Spring Initializr and guide them through the process rather than just generating all the code.
````

✅ **Your question looks good!**

---

Great, let's kick off Phase 1! Before I generate everything for you, I want to make sure this actually becomes a learning experience rather than just copy-pasting code. 🎯

Let me ask you a few quick questions first:

**When you initialize a Spring Boot project, do you know the difference between these two approaches?**

```
Option A: Use Spring Initializr (start.spring.io)
Option B: Manually create the project structure from scratch
```

Which one have you used before — and do you know *why* you'd choose one over the other?

---

Also, thinking back to our architecture document, we listed quite a few dependencies. Before I show you the final `build.gradle.kts`, can you try to recall — **which dependencies do you think belong in Phase 1 only?**

For example, we don't need Redis or JWT in Phase 1. So which ones would *you* include right now to keep things minimal and focused?

Take a guess — even if you're not sure, just reason through it out loud. 🧠 There's no wrong answer here, and your reasoning matters more than getting it exactly right.



## Prompt:
3/4/2026, 1:08:07 AM

我會使用idea來建立專案



## Response:
3/4/2026, 1:08:18 AM



````plaintext
Thought process: 決定採用引導式教學來協助專案建立。

The user wants to use IntelliJ IDEA to create the Spring Boot project. Given the teaching style instructions, I should guide them through the process rather than just doing it for them. Let me ask leading questions to help them think through what they need to set up.
````

> 💬 **Your question in English:** *"I will use IntelliJ IDEA to create the project."*

---

Great choice! IntelliJ IDEA has built-in Spring Initializr support, which makes this very smooth. 🎉

Before we click anything, let's think through the setup together — because the decisions you make at initialization matter.

---

## 🤔 Let's Think Before We Click

When IntelliJ opens the Spring Initializr wizard, it'll ask you for several things. Let's reason through each one:

**Question 1 — Project Metadata**

It will ask for a **Group ID** and **Artifact ID**. Based on our architecture document, what do you think these should be for our project?

> 💡 Hint: Group ID usually follows the pattern `com.yourname` or `com.projectname`. What would make sense here?

---

**Question 2 — Java Version**

Our architecture document already decided this. Do you remember which Java version we chose, and *why* we chose that specific version over Java 17?

---

**Question 3 — Dependencies for Phase 1 only**

This is the most important decision right now. Look back at our `build.gradle.kts` from our earlier discussion — it had many dependencies. But remember, **P1-01 is Foundation only**, no Redis, no JWT yet.

Which dependencies do you think we genuinely need *right now* for Phase 1?

Try listing them out — I'll tell you if anything's missing or if you've included something we don't need yet. 🧠



## Prompt:
3/4/2026, 1:09:31 AM

在建立專案前，我想先確定，我會需要前端的頁面來展示功能，那我的專案架構會如何變化



## Response:
3/4/2026, 1:09:45 AM



````plaintext
Thought process: 考慮採用蘇格拉底式提問引導架構設計思考。

The user is asking whether they need a frontend for their URL Shortener project and how that would change the architecture. This is a good learning opportunity. Let me guide them with Socratic questioning rather than just dumping an answer.
````

> 💬 **Your question in English:** *"Before creating the project, I want to confirm — I'll need a frontend page to showcase the features. How will my project architecture change?"*

---

Great instinct to think about this *before* initializing the project! This is exactly what architects do. 🏗️

Let me guide you through this with a few questions, because the answer actually depends on a decision you need to make first.

---

## 🤔 First, Let's Clarify What You Actually Need

There are fundamentally **two different approaches** to adding a frontend. Before I show you how the architecture changes, I want you to think about this:

> **Who is going to consume your API?**

Consider these two scenarios:

**Scenario A** — A separate frontend app (React, Vue, etc.) running on a different port calls your Spring Boot backend via REST API.

**Scenario B** — Your Spring Boot app itself serves HTML pages using a server-side template engine like Thymeleaf.

Can you think of **one key architectural difference** between these two approaches? 🧠

---

## 💡 A Hint to Guide Your Thinking

Ask yourself these questions:

- In Scenario A, where does the HTML live — in your Spring Boot project or somewhere else?
- In Scenario B, who is responsible for rendering the page — the browser or the server?
- Which scenario keeps your backend a **pure API**, and which one makes it a **full-stack monolith**?

---

## 🎯 Why This Decision Matters Right Now

This affects your project structure *before you even click "Create"* in IntelliJ, because:

- Scenario A → you may need to configure **CORS** in Spring Security
- Scenario B → you need to add **Thymeleaf** as a dependency at initialization

---

So before I show you the architecture changes — which scenario feels more aligned with what you had in mind? And here's a bonus question:

> For a **learning project** focused on backend skills, which approach do you think is actually more valuable to implement, and why? 🤔



## Prompt:
3/4/2026, 1:10:23 AM

我打算使用htmx來實作前端



## Response:
3/4/2026, 1:10:37 AM



````plaintext
Thought process: 審視HTMX架構含義與引導式學習策略。

The user wants to use HTMX for the frontend. This is an interesting choice! Let me think about what this means architecturally and use the Socratic/guided learning approach.

HTMX is a library that allows you to access AJAX, CSS Transitions, WebSockets and Server Sent Events directly in HTML using attributes. It works by having the server return HTML fragments instead of JSON.

Key architectural implications:
1. Spring Boot needs to serve HTML (Thymeleaf pairs naturally with HTMX)
2. The API returns HTML fragments instead of JSON for HTMX requests
3. CORS is less of a concern since frontend is served from the same origin


4. We're moving away from a traditional REST API model toward a hypermedia-driven architecture where the server guides interactions through HTML responses

Rather than just laying this out, I should help them discover these implications through questions.
````

> 💬 **Your question in English:** *"I plan to use HTMX to implement the frontend."*

---

Interesting choice! HTMX is actually quite clever, and it pairs really naturally with Spring Boot. But before I show you the architectural changes, let's make sure you understand *why* — because this affects some fundamental decisions.

---

## 🤔 Let's Reason Through This Together

Here's a key question to start:

> HTMX is different from React or Vue in one very fundamental way — instead of receiving **JSON** from the server and rendering it in the browser, HTMX expects the server to return **\_\_\_\_\_** instead.

Do you know what fills that blank? 🧠

---

## 💡 A Follow-Up Hint

Think about this flow:

```
React approach:
Browser → GET /api/urls → Server returns JSON → 
Browser renders HTML using JavaScript

HTMX approach:
Browser → GET /urls → Server returns _____ → 
Browser swaps it directly into the DOM
```

Once you figure out what HTMX expects back from the server, ask yourself:

- Does this mean our Spring Boot controllers still return `@ResponseBody` JSON?
- Or do they need to return something different now?
- Which **template engine** would Spring Boot need to produce that output?

---

## 🎯 Why This Matters Before Initializing

Your answer directly determines **which dependency** you need to add in IntelliJ's Spring Initializr wizard right now — before you click create.

Take a guess — what do you think needs to change? 🎯



## Prompt:
3/4/2026, 1:11:35 AM

我會比較喜歡React approach，這好像是比較常見的做法



## Response:
3/4/2026, 1:13:32 AM



````plaintext
Thought process: 評估React架構與設計決策影響。

The user wants to use React for the frontend. Let me discuss how this changes the architecture and what decisions need to be made.
````

> 💬 **Your question in English:** *"I would prefer the React approach — it seems to be the more common practice."*

---

Great decision! React + Spring Boot REST API is indeed the **industry standard pattern** for modern full-stack applications. And you're right — it's far more common in real-world projects and job requirements. 🎯

Now let's think through what this means architecturally.

---

## 🤔 One Key Question Before We Proceed

Since React lives **completely separately** from your Spring Boot backend, think about this scenario:

```
React App        Spring Boot
localhost:3000 → localhost:8080/api/urls
```

Your browser will see these as **two different origins**. Do you know what security mechanism browsers enforce when a frontend on port `3000` tries to call a backend on port `8080`?

> 💡 Hint: We actually listed this as a security concern in our architecture document. The acronym is **4 letters** and starts with **C**.

---

## 🏗️ Now Let's Think About Project Structure

Given that React is a completely separate app, you now have **two sub-decisions** to make:

How would you like to organise your question?

````plaintext
Tool: Generating ask_user_input_v0...
````

````plaintext
Thought process: 等待用户进一步指示以继续对话。

Let me wait for the user's response to proceed.
````

While you think about those, here's a preview of **what changes** in your architecture once you confirm:

---

## 🗂️ How The Architecture Shifts With React

```
WITHOUT React (pure API):            WITH React Frontend:
──────────────────────               ──────────────────────────────
Spring Boot                          React App (port 3000)
  └── REST API only                    └── Vite + React Router
                                        └── Axios / Fetch → API calls

                                     Spring Boot (port 8080)
                                       └── REST API (JSON only)
                                       └── CORS config ← NEW
                                       └── No Thymeleaf needed
```

**What stays the same** in your Spring Boot project — all controllers remain `@RestController`, all responses remain JSON, the Hexagonal architecture is untouched.

**What gets added** — a `CorsConfig.java` in your security layer, and a new `frontend/` folder either alongside or inside your repo.

---

Your answers above will determine the final folder structure before we open IntelliJ. 🎯

> 🔭 **You might also want to explore:**
> 1. What is CORS exactly, and how do you configure it correctly in Spring Security without accidentally exposing your API to all origins?
> 2. What is Vite, and why is it preferred over Create React App for new React projects in 2025?
> 3. For a learning project, should the React frontend live in the same GitHub repository as the Spring Boot backend — what are the real tradeoffs?



## Prompt:
3/4/2026, 1:15:04 AM

Q: How do you want to organize your React frontend and Spring Boot backend?
A: 我想知道業界比較頃向Separate 還是 Mono repo

Q: For this learning project, what is your frontend priority?
A: Minimal UI — just enough to demo the API



## Response:
3/4/2026, 1:15:31 AM



````plaintext
Thought process: Synthesized architectural preferences and frontend scope priorities.

The user is asking about industry preference for separate repos vs monorepo, and chose minimal UI for frontend priority.
````

> 💬 **Your question in English:** *"I want to know which approach the industry tends to prefer — Separate repos or Monorepo?"*

---

## 🏢 What Does The Industry Actually Do?

The honest answer is: **both exist, but for different reasons**. Let me break down the real-world context.

---

## 📊 Industry Landscape

| Company Type | Tendency | Reason |
|---|---|---|
| **Startups / Small teams** | Monorepo | Less overhead, faster iteration, one PR covers full-stack changes |
| **Large enterprises** | Separate repos | Independent deployment, different team ownership, separate CI/CD pipelines |
| **Big Tech (Google, Meta, Twitter)** | Giant Monorepo | Specialised internal tooling (Bazel, Buck) to manage scale |
| **Modern SaaS products** | Monorepo (trending) | Tools like Turborepo and Nx made monorepo management much easier |

---

## 🔍 The Real Deciding Factor

The industry doesn't choose based on preference — it chooses based on **team and deployment boundaries**:

```
One team owns both frontend + backend?
  → Monorepo makes daily work much smoother

Different teams own frontend vs backend?
  → Separate repos enforces clear ownership

Frontend and backend deploy independently on different schedules?
  → Separate repos gives cleaner CI/CD control

You want one `git clone` and everything works?
  → Monorepo wins every time for developer experience
```

---

## 🎯 Recommendation For Your Project

Given that this is a **learning project built by one person**, and your frontend priority is **minimal UI just to demo the API**:

> **Go with Monorepo — one repo, two folders.**

```
url-shortener/
├── backend/          ← Spring Boot (Gradle)
│   ├── src/
│   ├── build.gradle.kts
│   └── docker-compose.yml
│
├── frontend/         ← React (Vite)
│   ├── src/
│   ├── package.json
│   └── vite.config.ts
│
└── README.md         ← One README covers the whole project
```

Here's why this is the right call for you specifically:

- **One `git clone`** gets everything — backend reviewers and interviewers see the full picture immediately
- **One README** tells the complete story of your project
- **Easier CORS reasoning** — you always know exactly which frontend talks to which backend
- **Simpler for portfolio** — one GitHub link showcases the full stack
- When you're ready to split later, extracting into separate repos takes minutes

---

## 🗂️ Updated Architecture With This Decision

```
Client (React on :3000)
  │  Vite dev proxy → :8080
  │
  ▼
[Spring Boot REST API on :8080]
  ├── CORS Config     ← allows localhost:3000 in dev
  ├── URL Controller  ← POST /api/urls, GET /{shortCode}
  ├── Auth Controller ← POST /auth/register, /auth/login
  │
  ├── URL Service
  ├── Cache (Redis)
  └── DB (PostgreSQL)
```

### 🖥️ What The Minimal Frontend Will Cover

Since you chose **Minimal UI**, your React app needs just 3 pages:

- **Home page** — input box to shorten a URL, displays the result
- **Redirect** — handled entirely by Spring Boot, React not involved
- **Login / Register** — simple forms for JWT auth demo

This keeps the frontend effort minimal while still making your backend features *visible and demonstrable* to anyone reviewing your project. 💡

---

## ✅ Final Decision Summary

| Decision | Choice |
|---|---|
| Frontend framework | React + Vite |
| Repo structure | Monorepo (`backend/` + `frontend/`) |
| Frontend scope | Minimal — Home, Auth pages only |
| API communication | Axios + REST JSON |
| CORS | Configured in Spring Security |

---

Now we have everything we need to open IntelliJ and initialize the project properly. Are you ready to start **P1-01**? 🚀

> 🔭 **You might also want to explore:**
> 1. What is **Vite's dev proxy** and how does it let you avoid CORS issues entirely during local development?
> 2. How do you configure **CORS in Spring Security 3.x** correctly — what are the common mistakes that create security vulnerabilities?
> 3. Should we update the architecture document (`url-shortener-analysis.md`) to reflect the React + Monorepo decision before we start coding?



## Prompt:
3/4/2026, 1:16:24 AM

如果說之後要使用雲端來託管這個服務，Separate 還是 Mono repo比較適合



## Response:
3/4/2026, 1:16:53 AM



````plaintext
Thought process: 評估雲端託管下的架構選擇差異。

The user is asking about whether Separate repos or Monorepo is better for cloud hosting.
````

> 💬 **Your question in English:** *"If I want to host this service on the cloud in the future, which is more suitable — Separate repos or Monorepo?"*

---

## ☁️ Cloud Hosting Changes The Equation

Great timing to ask this — because cloud deployment introduces a new factor that pure local development doesn't have: **where and how each piece gets built and deployed independently**.

---

## 🔍 How Major Cloud Platforms Handle Each Approach

| Cloud Service | Monorepo Support | Separate Repos |
|---|---|---|
| **AWS Amplify** (Frontend) | ✅ Can specify `frontend/` as root | ✅ Natural fit |
| **AWS Elastic Beanstalk** (Backend) | ✅ Can specify `backend/` as root | ✅ Natural fit |
| **Vercel / Netlify** (Frontend) | ✅ Excellent monorepo support | ✅ Natural fit |
| **Railway / Render** (Backend) | ✅ Can specify subfolder | ✅ Natural fit |
| **GitHub Actions CI/CD** | ✅ Path-based triggers | ✅ Simpler config |
| **Docker / Kubernetes** | ✅ Per-folder Dockerfile | ✅ Per-repo Dockerfile |

The key insight is: **modern cloud platforms have all solved the monorepo problem**. You can tell Vercel "my frontend lives in `frontend/`" and it handles the rest.

---

## 🏗️ What Cloud Deployment Actually Looks Like

### Monorepo Deployment Flow
```
url-shortener/ (one repo)
│
├── backend/
│   └── Dockerfile  ──────────→ AWS EC2 / Railway / Render
│                                 (deploy backend/ subfolder)
│
├── frontend/
│   └── vite.config.ts ───────→ Vercel / Netlify
│                                 (deploy frontend/ subfolder)
│
└── .github/workflows/
    ├── backend-ci.yml   ← triggered when backend/** changes
    └── frontend-ci.yml  ← triggered when frontend/** changes
```

### Separate Repos Deployment Flow
```
url-shortener-backend/  (repo 1)
└── Dockerfile ───────────────→ AWS EC2 / Railway

url-shortener-frontend/ (repo 2)
└── vite.config.ts ───────────→ Vercel / Netlify
```

Both flows end up at **exactly the same cloud architecture**. The difference is purely in how you manage your source code, not where it runs.

---

## ⚖️ The Real Tradeoff For Cloud Specifically

### Where Monorepo Has a Slight Edge ☁️

**Atomic changes across the stack.** When your backend API changes a response shape and your frontend needs to update simultaneously, one single PR covers both. On separate repos, this requires coordinating two PRs, two reviews, and two deployments in the right order — which becomes genuinely painful.

**Easier environment management.** One `.env.example` at the root, one README describing the full deployment, one place to store shared Docker Compose configs.

### Where Separate Repos Have a Slight Edge ☁️

**Independent deployment pipelines without path filters.** Every push to the backend repo *only* triggers the backend pipeline — no need for the `paths:` filter in GitHub Actions. Slightly simpler CI/CD YAML.

**Cleaner access control at scale.** If you eventually hire a frontend contractor, you give them access to only the frontend repo. With a monorepo, you'd need branch protection rules to restrict access per folder — which is more complex.

---

## 🎯 Final Verdict For Your Specific Situation

```
Learning project  +  Solo developer  +  Cloud hosting planned?
                         ↓
              Monorepo is still the right call
```

Here's the definitive reasoning:

**Short term** — Monorepo is easier to develop, demo, and share as a portfolio piece. One GitHub link, one README, everything visible.

**Long term (cloud)** — Modern platforms handle monorepos perfectly. GitHub Actions path-based triggers solve the "only deploy what changed" problem cleanly.

**The only reason to switch to separate repos** is when you add a second developer who owns exclusively one side — and at that point, splitting a monorepo takes less than an hour.

---

## 🚀 Your GitHub Actions Strategy For Cloud (Preview)

```yaml
# .github/workflows/backend-ci.yml
on:
  push:
    paths:
      - 'backend/**'   ← only runs when backend code changes

# .github/workflows/frontend-ci.yml
on:
  push:
    paths:
      - 'frontend/**'  ← only runs when frontend code changes
```

This gives you **the deployment independence of separate repos** while keeping **the developer experience of a monorepo**. Best of both worlds. ✅

---

## ✅ Decision Confirmed

| Consideration | Winner |
|---|---|
| Local development experience | Monorepo ✅ |
| Portfolio & demo clarity | Monorepo ✅ |
| Cloud deployment flexibility | Tie — both work equally well |
| CI/CD simplicity | Slight edge to Separate repos |
| Solo developer workflow | Monorepo ✅ |
| **Overall for your project** | **Monorepo** 🏆 |

Monorepo it is — now let's open IntelliJ and make it real. Ready for **P1-01**? 🚀

> 🔭 **You might also want to explore:**
> 1. What does a **production-ready GitHub Actions workflow** look like for deploying a Spring Boot app to AWS EC2 automatically on every push?
> 2. What is **Vercel** and why is it the fastest way to deploy a React + Vite frontend for free with zero configuration?
> 3. Should we update the architecture document now to reflect all the decisions we've made — React, Monorepo, Minimal UI, and CORS strategy — before starting P1-01?



## Prompt:
3/4/2026, 1:18:02 AM

我決定使用Mono repo了，開始使用Intellij來初始化專案



## Response:
3/4/2026, 1:18:31 AM



````plaintext
Thought process: 籌劃 IntelliJ 專案初始化步驟與技術堆疊配置。

The user wants to start initializing the project in IntelliJ IDEA. Let me guide them through the Spring Initializr wizard step by step, with the decisions we've made so far:

- Monorepo structure
- Java 21
- Spring Boot 3.x
- Gradle Kotlin DSL
- Phase 1 dependencies only

Let me provide clear, step-by-step guidance for IntelliJ IDEA's Spring Initializr.
````

> 💬 **Your question in English:** *"I've decided to use Monorepo. Let's start initializing the project using IntelliJ IDEA."*

---

Perfect! Let's do this step by step. Open IntelliJ now and follow along. 🚀

---

## 🖥️ Step 1 — Create New Project

In IntelliJ IDEA:
> **File → New → Project → Spring Boot**

You should see the Spring Initializr wizard. Let's fill it in together.

---

## 📝 Step 2 — Fill In Project Metadata

Set these values exactly:

| Field | Value | Why |
|---|---|---|
| **Name** | `url-shortener` | Root project name |
| **Location** | Your chosen folder | This becomes the monorepo root |
| **Language** | Java | Our confirmed choice |
| **Type** | Gradle - Kotlin | We decided this earlier |
| **Group** | `com.urlshortener` | Standard reverse-domain convention |
| **Artifact** | `backend` | Because `frontend/` will sit alongside it |
| **Package name** | `com.urlshortener.backend` | Auto-filled from Group + Artifact |
| **JDK** | 21 | Virtual Threads support |
| **Java** | 21 | Confirmed in our architecture doc |
| **Packaging** | Jar | Standard for Spring Boot deployments |

> ⚠️ **Important:** Notice we set Artifact to `backend` — this is intentional. When IntelliJ generates the project, it will create a `backend/` folder. We'll later add `frontend/` at the same level, giving us our monorepo structure.

---

## 📦 Step 3 — Select Dependencies (Phase 1 Only)

This is critical — **only add what Phase 1 actually needs**. Do not add Redis, Security, or JWT yet.

Search and select these dependencies:

```
✅ Spring Web
✅ Spring Data JPA
✅ PostgreSQL Driver
✅ Flyway Migration
✅ Spring Boot DevTools
✅ Validation
✅ Lombok
```

**Why NOT these yet:**
- ❌ Spring Security → Phase 2
- ❌ Spring Data Redis → Phase 2
- ❌ Spring Boot Actuator → Phase 3
- ❌ OAuth2 / JWT → Phase 2

---

## 🗂️ Step 4 — After IntelliJ Generates The Project

Once created, your folder should look like this:

```
url-shortener/              ← Monorepo root
└── backend/                ← Spring Boot project lives here
    ├── src/
    │   └── main/java/com/urlshortener/backend/
    │       └── BackendApplication.java
    ├── build.gradle.kts
    ├── settings.gradle.kts
    └── src/main/resources/
        └── application.properties
```

---

## ✅ Step 5 — Three Quick Verifications

Once the project loads, verify these three things before moving on:

**1. Check `build.gradle.kts` has the right Java version:**
```kotlin
java {
    sourceCompatibility = JavaVersion.VERSION_21
}
```

**2. Check `settings.gradle.kts` has the right project name:**
```kotlin
rootProject.name = "backend"
```

**3. Try building once to confirm everything compiles:**
> IntelliJ toolbar → **Build → Build Project** (or `Ctrl+F9` / `Cmd+F9`)

You should see `BUILD SUCCESSFUL` with no errors. ✅

---

## 🏗️ Step 6 — Prepare The Monorepo Structure

Once the build passes, do this in your terminal at the **root level**:

```bash
# Move into the monorepo root (parent of backend/)
cd url-shortener

# Create the README at root level
touch README.md

# Create placeholder for frontend (we'll fill this in later)
mkdir frontend
touch frontend/.gitkeep

# Initialize git at the root, not inside backend/
git init
git add .
git commit -m "chore: initialize monorepo with Spring Boot backend"
```

Your final monorepo structure should now be:

```
url-shortener/              ← git root
├── README.md
├── backend/                ← Spring Boot
│   ├── src/
│   ├── build.gradle.kts
│   └── settings.gradle.kts
└── frontend/               ← placeholder for React (Phase 3+)
    └── .gitkeep
```

---

## 🎯 P1-01 Completion Checklist

Before calling this task done, confirm all of these:

- [ ] Spring Boot project created with **Gradle Kotlin DSL**
- [ ] **Java 21** selected
- [ ] Only **Phase 1 dependencies** added
- [ ] Project is inside `backend/` subfolder
- [ ] `frontend/` placeholder exists at root
- [ ] `git init` done at **monorepo root** (not inside `backend/`)
- [ ] First commit made
- [ ] `BUILD SUCCESSFUL` confirmed in IntelliJ

---

Once you've done all of this, let me know and we'll move straight to **P1-02 — Docker Compose setup** for PostgreSQL and Redis. 🐳

> 🔭 **You might also want to explore:**
> 1. What should a good `.gitignore` file contain for a Java + Gradle monorepo — what files should never be committed?
> 2. What does `Spring Boot DevTools` actually do, and why is it only useful in development and never in production?
> 3. What is `Lombok` and how does it reduce boilerplate in Java — which specific annotations will we use most in this project?



## Prompt:
3/4/2026, 1:19:50 AM

which options of Configuration should I choose, Properties or YAML ?



## Response:
3/4/2026, 1:20:16 AM



````plaintext
Thought process: Identified Spring Boot configuration format comparison question.

The user is asking about Properties vs YAML configuration in Spring Boot.
````

✅ **Your question looks good!**

---

Great question to ask *right now* — before the project is generated. Let's think through this properly.

---

## 🤔 Think Before I Answer

You've already seen both formats exist. Based on what you know about our project so far — we have multiple layers of config: database, Redis, JWT, Flyway, logging, and more.

Ask yourself this first:

> Which format do you think is **easier to read** when you have deeply nested configuration like this?

```properties
# Properties style
spring.datasource.url=jdbc:postgresql://localhost:5432/urlshortener
spring.datasource.username=postgres
spring.datasource.password=secret
spring.datasource.hikari.maximum-pool-size=10
spring.jpa.hibernate.ddl-auto=validate
spring.jpa.show-sql=false
spring.flyway.enabled=true
spring.flyway.locations=classpath:db/migration
```

```yaml
# YAML style
spring:
  datasource:
    url: jdbc:postgresql://localhost:5432/urlshortener
    username: postgres
    password: secret
    hikari:
      maximum-pool-size: 10
  jpa:
    hibernate:
      ddl-auto: validate
    show-sql: false
  flyway:
    enabled: true
    locations: classpath:db/migration
```

Which one feels more readable to you at a glance? 👀

---

## 📊 Direct Comparison

| Dimension | Properties | YAML |
|---|---|---|
| **Readability** | Repetitive prefixes get verbose | ✅ Hierarchical, clean nesting |
| **Simplicity** | ✅ Dead simple, one value per line | Indentation-sensitive — one wrong space breaks everything |
| **Multi-environment profiles** | One file per profile | ✅ Multiple profiles in one file using `---` separator |
| **List & array syntax** | Awkward | ✅ Natural and readable |
| **Industry adoption** | Common in older projects | ✅ Dominant in modern Spring Boot projects |
| **Docker / K8s familiarity** | Less aligned | ✅ YAML is universal in DevOps tooling |
| **IDE support** | ✅ Excellent | ✅ Excellent |
| **Beginner friendliness** | ✅ Easier to start | Slightly steeper due to indentation rules |

---

## 🎯 The Killer Feature of YAML — Multi-Profile In One File

This is the most practical reason to choose YAML for your project. Since you're planning cloud deployment, you'll need different configs for `dev`, `test`, and `prod`. YAML handles this elegantly:

```yaml
# Single application.yml handles all environments

spring:
  datasource:
    url: jdbc:postgresql://localhost:5432/urlshortener

---
# Dev profile
spring:
  config:
    activate:
      on-profile: dev
  jpa:
    show-sql: true

---
# Prod profile
spring:
  config:
    activate:
      on-profile: prod
  jpa:
    show-sql: false
  datasource:
    url: ${DATABASE_URL}   ← injected from environment variable
```

With Properties, you'd need **three separate files** to achieve the same thing:
- `application.properties`
- `application-dev.properties`
- `application-prod.properties`

---

## 🏆 Recommendation For Your Project

> **Choose YAML.**

Here's the complete reasoning for your specific situation:

Your project has **rich nested configuration** — database, Redis, JWT, Flyway, CORS, rate limiting, and logging all need to be configured. YAML's hierarchical structure will make this dramatically more readable as the project grows.

You're also planning **cloud deployment**, which means you'll need environment profiles. YAML's multi-profile support in a single file is cleaner for a solo developer managing multiple environments.

Finally, **YAML is universal in DevOps** — your future `docker-compose.yml`, Kubernetes manifests, and GitHub Actions workflows all use YAML. Staying consistent across your toolchain reduces cognitive switching.

---

## ✅ What To Do In IntelliJ Right Now

When you see the Configuration option in the Spring Initializr wizard:

```
Configuration File Format:
  ○ Properties
  ● YAML          ← select this
```

After the project generates, IntelliJ will create:

```
src/main/resources/
└── application.yml    ← instead of application.properties
```

One small but important habit: **never commit secrets to this file**. Passwords and API keys always go into environment variables, referenced like this:

```yaml
spring:
  datasource:
    password: ${DB_PASSWORD}   ← pulled from environment, never hardcoded
```

---

> 🔭 **You might also want to explore:**
> 1. What is the correct way to manage secrets and environment variables in Spring Boot — what is the difference between `.env` files, OS environment variables, and Spring profiles?
> 2. How do you structure `application.yml` for three environments (dev, test, prod) in a way that works both locally and on a cloud VM?
> 3. Are you ready to confirm all settings and click **Create** in IntelliJ to generate the project?



## Prompt:
3/4/2026, 1:23:18 AM

plugins {
    java
    id("org.springframework.boot") version "4.0.3"
    id("io.spring.dependency-management") version "1.1.7"
}
group = "org.urlshortener"
version = "0.0.1-SNAPSHOT"
description = "url-shortener"
java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(21)
    }
}
configurations {
    compileOnly {
        extendsFrom(configurations.annotationProcessor.get())
    }
}
repositories {
    mavenCentral()
}
dependencies {
    implementation("org.springframework.boot:spring-boot-starter-data-jpa")
    implementation("org.springframework.boot:spring-boot-starter-flyway")
    implementation("org.springframework.boot:spring-boot-starter-validation")
    implementation("org.springframework.boot:spring-boot-starter-webmvc")
    implementation("org.flywaydb:flyway-database-postgresql")
    compileOnly("org.projectlombok:lombok")
    developmentOnly("org.springframework.boot:spring-boot-devtools")
    runtimeOnly("org.postgresql:postgresql")
    annotationProcessor("org.projectlombok:lombok")
    testImplementation("org.springframework.boot:spring-boot-starter-data-jpa-test")
    testImplementation("org.springframework.boot:spring-boot-starter-flyway-test")
    testImplementation("org.springframework.boot:spring-boot-starter-validation-test")
    testImplementation("org.springframework.boot:spring-boot-starter-webmvc-test")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}
tasks.withType<Test> {
    useJUnitPlatform()
}

以上是專案初步建立的結果



## Response:
3/4/2026, 1:23:54 AM



````plaintext
Thought process: Identified dependency errors and configuration discrepancies in build file.

The user has shared their generated `build.gradle.kts` file. Let me analyze it and point out what's correct and what needs to be fixed.

Key observations:
1. Spring Boot version is `4.0.3` - this is actually Spring Boot 4.x which is very new (released in 2025). Our architecture doc specified 3.x. Let me think about this... Spring Boot 4.0 was released in 2025, so it's actually valid given today's date is March 2026. However, it might have breaking changes.
2. Group is `org.urlshortener` but we decided `com.urlshortener`


3. The test dependencies are incorrectly named - there's no `spring-boot-starter-data-jpa-test` or `spring-boot-starter-flyway-test`. They should just use `spring-boot-starter-test` as the main test dependency.
4. `spring-boot-starter-webmvc` isn't the right artifact name either - it should be `spring-boot-starter-web`.
5. The group ID `org.urlshortener` is unconventional; `com.urlshortener` would be more standard.
6. Spring Boot 4.0.3 is actually a newer major version than the 3.x we'd planned for, which could introduce compatibility issues.
````

✅ **Your question looks good!**

Good work getting the project initialized! Let me review what IntelliJ generated and flag what needs attention before we go further. 🔍

---

## 🧪 Code Review — `build.gradle.kts`

### ✅ What Looks Good

- Java 21 toolchain correctly configured
- Core Phase 1 dependencies present — JPA, Flyway, Validation, Lombok, PostgreSQL
- `annotationProcessor` for Lombok correctly wired
- `useJUnitPlatform()` correctly set

---

### ⚠️ Issues To Fix — 4 Problems Found

---

**🔴 Problem 1 — Spring Boot Version Is 4.0.3**

```kotlin
// What you have
id("org.springframework.boot") version "4.0.3"
```

Spring Boot 4.x is brand new and has significant breaking changes from 3.x. Our architecture document specified **3.x** because it has a vastly larger ecosystem of tutorials, Stack Overflow answers, and library compatibility. For a learning project, 3.x is the safer and smarter choice.

```kotlin
// Change to
id("org.springframework.boot") version "3.4.3"
```

---

**🔴 Problem 2 — Wrong Starter For Web**

```kotlin
// What you have — this is not a standard Spring Boot starter
implementation("org.springframework.boot:spring-boot-starter-webmvc")
```

The correct standard starter is `spring-boot-starter-web`, which internally includes Spring MVC, an embedded Tomcat, and Jackson for JSON serialization. `spring-boot-starter-webmvc` is not a recognized artifact and will cause a build failure.

```kotlin
// Change to
implementation("org.springframework.boot:spring-boot-starter-web")
```

---

**🔴 Problem 3 — Test Dependencies Are Incorrect**

```kotlin
// What you have — these starters do not exist
testImplementation("org.springframework.boot:spring-boot-starter-data-jpa-test")
testImplementation("org.springframework.boot:spring-boot-starter-flyway-test")
testImplementation("org.springframework.boot:spring-boot-starter-validation-test")
testImplementation("org.springframework.boot:spring-boot-starter-webmvc-test")
```

There is only **one** test starter in Spring Boot that covers everything — `spring-boot-starter-test`. It bundles JUnit 5, Mockito, AssertJ, Spring Test, and MockMvc all together. The individual `-test` variants you see above do not exist and will cause Gradle sync to fail.

```kotlin
// Replace ALL four lines with just this one
testImplementation("org.springframework.boot:spring-boot-starter-test")
```

---

**🟡 Problem 4 — Group ID Mismatch**

```kotlin
// What you have
group = "org.urlshortener"
```

We agreed on `com.urlshortener` in our project setup discussion. This also affects your package structure — IntelliJ will have generated `org.urlshortener.backend` instead of `com.urlshortener.backend`. Minor, but worth keeping consistent with our architecture document.

```kotlin
// Change to
group = "com.urlshortener"
```

---

## ✅ Corrected `build.gradle.kts`

Here is the clean version with all issues resolved:

```kotlin
plugins {
    java
    id("org.springframework.boot") version "3.4.3"
    id("io.spring.dependency-management") version "1.1.7"
}

group = "com.urlshortener"
version = "0.0.1-SNAPSHOT"
description = "url-shortener"

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(21)
    }
}

configurations {
    compileOnly {
        extendsFrom(configurations.annotationProcessor.get())
    }
}

repositories {
    mavenCentral()
}

dependencies {
    // Web
    implementation("org.springframework.boot:spring-boot-starter-web")

    // Data & Migration
    implementation("org.springframework.boot:spring-boot-starter-data-jpa")
    implementation("org.flywaydb:flyway-core")
    implementation("org.flywaydb:flyway-database-postgresql")

    // Validation
    implementation("org.springframework.boot:spring-boot-starter-validation")

    // Database Driver
    runtimeOnly("org.postgresql:postgresql")

    // Lombok
    compileOnly("org.projectlombok:lombok")
    annotationProcessor("org.projectlombok:lombok")

    // Dev Tools
    developmentOnly("org.springframework.boot:spring-boot-devtools")

    // Testing
    testImplementation("org.springframework.boot:spring-boot-starter-test")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks.withType<Test> {
    useJUnitPlatform()
}
```

---

## 🎯 What To Do Right Now

**Step 1** — Apply the fixes above in IntelliJ by editing `build.gradle.kts` directly.

**Step 2** — Sync Gradle:
> IntelliJ will show a notification to reload — click **"Load Gradle Changes"**, or press `Ctrl+Shift+O` / `Cmd+Shift+O`

**Step 3** — Verify the build passes:
```
Build → Build Project → expect BUILD SUCCESSFUL
```

**Step 4** — Also rename the package if IntelliJ generated `org.urlshortener`:
> Right-click the package in Project view → **Refactor → Rename** → change to `com.urlshortener.backend`

---

Once `BUILD SUCCESSFUL` is confirmed, P1-01 is officially done and we move to **P1-02 — Docker Compose**. 🐳

> 🔭 **You might also want to explore:**
> 1. What is the difference between `spring-boot-starter-flyway` and `flyway-database-postgresql` — why do we need both?
> 2. What breaking changes did Spring Boot 4.x introduce, and when would it actually make sense to use it over 3.x?
> 3. What does `developmentOnly` mean in Gradle — why is DevTools scoped differently from regular `implementation` dependencies?



## Prompt:
3/4/2026, 1:26:30 AM

我發現專案沒有再 backend這個資料夾底下



## Response:
3/4/2026, 1:26:51 AM



````plaintext
Thought process: 識別專案結構問題並籌劃修正方案。

The user is saying the project wasn't created inside a `backend/` subfolder as we planned for the monorepo structure. Let me help them fix this.
````

> 💬 **Your question in English:** *"I noticed the project was not created inside a `backend/` folder."*

---

This is a common gotcha with IntelliJ's Spring Initializr! Don't worry — it's easy to fix. But first, let me understand your current situation.

What does your current folder structure look like right now? It's likely one of these two scenarios:

````plaintext
Tool: Generating ask_user_input_v0...
````

````plaintext
Thought process: 籌備協助使用者定位專案檔案位置。

Let me provide guidance while waiting for the answer.
````

While you answer, here's what likely happened and how we'll fix it either way 👇

---

## 🔍 What Probably Happened

IntelliJ's Spring Initializr creates the Spring Boot project **directly at the location you specified**, rather than creating a subfolder named `backend/` inside it. So instead of:

```
url-shortener/          ← monorepo root
└── backend/            ← Spring Boot lives here
    ├── src/
    └── build.gradle.kts
```

You likely got:

```
url-shortener/          ← Spring Boot lives directly here
├── src/
└── build.gradle.kts
```

---

## 🛠️ The Fix — Two Options

### Option A — Restructure via Terminal (Recommended)

If your Spring Boot files are directly inside `url-shortener/`, run this in your terminal:

```bash
# Navigate to the parent folder of url-shortener
cd path/to/parent

# Create a temp folder, move everything into backend/
mkdir -p url-shortener/backend
cd url-shortener

# Move all Spring Boot files into backend/
mv src build.gradle.kts settings.gradle.kts gradlew gradlew.bat gradle .gitignore backend/

# Create monorepo-level files
touch README.md
mkdir frontend
touch frontend/.gitkeep
```

Your structure becomes:
```
url-shortener/
├── README.md
├── frontend/
│   └── .gitkeep
└── backend/
    ├── src/
    ├── build.gradle.kts
    ├── settings.gradle.kts
    └── gradlew
```

### Option B — Recreate The Project Cleanly

If you haven't written any code yet (you haven't — we're still on P1-01), the cleanest approach is:

**Step 1** — Create the monorepo root folder manually first:
```
mkdir url-shortener
cd url-shortener
mkdir frontend
touch README.md
```

**Step 2** — In IntelliJ, create a **New Project** and set the **Location** to:
```
/your/path/url-shortener/backend
```

This forces IntelliJ to generate the Spring Boot project inside `backend/` directly. ✅

---

## 🎯 Which Option Should You Choose?

> Since no code has been written yet, **Option B is cleaner** — delete the current project, manually create the `url-shortener/` root folder, then point IntelliJ's location to `url-shortener/backend` when creating the Spring Boot project.

Tell me your current structure and I'll give you the exact steps! 🚀



## Prompt:
3/4/2026, 1:28:17 AM

![1772558894483_image.png](data:image/webp;base64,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)





## Response:
3/4/2026, 1:28:38 AM



````plaintext
Thought process: I notice the user prompt is empty, so I cannot determine the primary language. However, based on the thinking block being in English, here is my summary:

Diagnosed project structure misconfiguration and prescribed corrective adjustments.

The user shared a screenshot of IntelliJ's New Project wizard. I can see the issue clearly now. The Location is set to `D:\let02_workspace` and the Name is `url-shortener`, so it will create `D:\let02_workspace\url-shortener` — the Spring Boot project is created directly at that path, not inside a `backend/` subfolder.

To fix this for the monorepo structure, they need to:
- Change the Name to `backend`
- Change the Location to `D:\let02_workspace\url-shortener`

This way IntelliJ will create `D:\let02_workspace\url-shortener\backend\` which is what we want.


Also, I'm noticing the Group is set to `org.urlshortener` when it should be `com.urlshortener`.
````

✅ **Your question looks good!**

I can see exactly what's happening from your screenshot. The fix is simple — just **two field changes** before clicking Next. 🎯

---

## 🔍 The Problem

Looking at your current settings:

```
Name:     url-shortener
Location: D:\let02_workspace

→ Creates: D:\let02_workspace\url-shortener\  ← Spring Boot lives HERE
```

This makes `url-shortener/` the Spring Boot project itself — not the monorepo root. There's no room for a `backend/` subfolder.

---

## ✅ The Fix — Change These Two Fields

**Field 1 — Change `Name`:**
```
From: url-shortener
To:   backend
```

**Field 2 — Change `Location`:**
```
From: D:\let02_workspace
To:   D:\let02_workspace\url-shortener
```

After the change, IntelliJ will show:
```
Project will be created in: D:\let02_workspace\url-shortener\backend  ✅
```

---

## 📝 Also Fix These While You're Here

Looking at your screenshot, two more things need correcting before clicking Next:

**Group ID:**
```
From: org.urlshortener   ← wrong
To:   com.urlshortener   ← correct
```

**Package name** will auto-update to:
```
com.urlshortener.backend  ✅
```

---

## 🎯 Your Correct Final Settings

| Field | Value |
|---|---|
| **Name** | `backend` |
| **Location** | `D:\let02_workspace\url-shortener` |
| **Language** | Java ✅ |
| **Type** | Gradle - Kotlin ✅ |
| **Group** | `com.urlshortener` |
| **Artifact** | `backend` ✅ |
| **Package name** | `com.urlshortener.backend` |
| **JDK** | Oracle OpenJDK 21.0.2 ✅ |
| **Java** | 21 ✅ |
| **Packaging** | Jar ✅ |
| **Configuration** | YAML ✅ |

Everything else in your screenshot is already correct — Gradle Kotlin, Java 21, Jar, and YAML are all exactly what we decided. 👍

---

Make those two changes and click **Next** to proceed to dependency selection! 🚀

> 🔭 **You might also want to explore:**
> 1. After the project is created, should we also create a root-level `settings.gradle.kts` to link the `backend/` module — and what does that enable for future multi-module support?
> 2. Does IntelliJ's "Create Git repository" checkbox create the `.git` at the right level — inside `backend/` or at the monorepo root?
> 3. What should our `.gitignore` cover for a Windows + IntelliJ + Gradle project specifically?



## Prompt:
3/4/2026, 1:29:50 AM

![1772558986484_image.png](data:image/webp;base64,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)





## Response:
3/4/2026, 1:30:12 AM



````plaintext
Thought process: Verified project configuration details and flagged potential Git repository concern.

The screenshot looks perfect now. Let me check everything:

- Name: backend ✅
- Location: D:\let02_workspace\url-shortener ✅
- Project will be created in: D:\let02_workspace\url-shortener\backend ✅
- Language: Java ✅
- Type: Gradle - Kotlin ✅
- Group: com.urlshortener ✅
- Artifact: backend ✅
- Package name: com.urlshortener.backend ✅
- JDK: Oracle OpenJDK 25.0.1 ⚠️ - This is JDK 25 but Java target is 21, which is fine actually since we set Java 21 in the toolchain


- Java: 21 ✅
- Packaging: Jar ✅
- Configuration: YAML ✅

I notice the JDK version changed from 21.0.2 to 25.0.1, but since we're using Gradle's toolchain configuration to target Java 21, it should work fine as long as Java 21 is available on the system.

One thing I need to flag - the "Create Git repository" option is checked, which will initialize .git inside the backend directory rather than at the monorepo root, so I should mention that.
````

✅ **Your question looks good!**

This looks almost perfect! 🎉 I can see all the key fields are now correct. Let me do a final check before you click **Next**.

---

## ✅ Settings Verification

| Field | Value | Status |
|---|---|---|
| **Name** | `backend` | ✅ |
| **Location** | `D:\let02_workspace\url-shortener` | ✅ |
| **Created in** | `D:\let02_workspace\url-shortener\backend` | ✅ |
| **Language** | Java | ✅ |
| **Type** | Gradle - Kotlin | ✅ |
| **Group** | `com.urlshortener` | ✅ |
| **Artifact** | `backend` | ✅ |
| **Package name** | `com.urlshortener.backend` | ✅ |
| **Java** | 21 | ✅ |
| **Packaging** | Jar | ✅ |
| **Configuration** | YAML | ✅ |

---

## ⚠️ One Thing To Address — JDK Version

I notice your JDK changed from the previous screenshot:

```
Before: Oracle OpenJDK 21.0.2
Now:    Oracle OpenJDK 25.0.1
```

This is actually fine because we're using Gradle **toolchain** configuration, which targets Java 21 bytecode regardless of which JDK runs the build. However, be aware that Gradle may try to auto-download JDK 21 if it can't find it locally. If you see a toolchain resolution error later, it just means you need to point it at your JDK 21 installation.

---

## ⚠️ One More Thing — `Create Git repository` Checkbox

I can see **"Create Git repository" is checked** ✅ — but this will create `.git` inside `backend/`, not at the monorepo root. That's the wrong level for our monorepo structure.

**Uncheck it now**, and we'll initialize Git manually at the correct level after the project is created:

```
❌ Uncheck "Create Git repository"
```

We want our Git root to be here:
```
D:\let02_workspace\url-shortener\   ← .git goes here
└── backend\                         ← NOT here
└── frontend\
└── README.md
```

---

## 🚀 You're Ready

With "Create Git repository" unchecked, click **Next** to proceed to dependency selection. 

Select these Phase 1 dependencies on the next screen:

```
✅ Spring Web
✅ Spring Data JPA
✅ PostgreSQL Driver
✅ Flyway Migration
✅ Spring Boot DevTools
✅ Validation
✅ Lombok
```

Then click **Create**! 🎯

> 🔭 **You might also want to explore:**
> 1. After the project is created, how do we initialize Git correctly at the monorepo root level and what should our first commit message look like?
> 2. What does Gradle toolchain auto-provisioning do — and should we disable it to use our locally installed JDK instead?
> 3. Should we add a root-level `.gitignore` that covers both `backend/` (Java/Gradle) and `frontend/` (Node/React) in one file?



## Prompt:
3/4/2026, 1:30:54 AM

![1772559040208_image.png](data:image/webp;base64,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)

which Springboot version should I choose



## Response:
3/4/2026, 1:31:11 AM



````plaintext
Thought process: Evaluated available versions and recommended latest stable option.

The user is on the dependency selection screen and the Spring Boot version dropdown is open. I can see versions: 4.1.0 (SNAPSHOT), 4.1.0 (M2), 4.0.4 (SNAPSHOT), 4.0.3, 3.5.12 (SNAPSHOT), 3.5.11.

We decided to use Spring Boot 3.x. The latest stable 3.x version shown is 3.5.11.
````

✅ **Your question looks good!**

---

## 🎯 Choose `3.5.11`

Looking at the dropdown, select **`3.5.11`** — here's the reasoning in one glance:

| Version | Status | Verdict |
|---|---|---|
| `4.1.0 (SNAPSHOT)` | Unstable, unreleased | ❌ Never use in a real project |
| `4.1.0 (M2)` | Milestone, incomplete | ❌ Not production ready |
| `4.0.4 (SNAPSHOT)` | Unstable, unreleased | ❌ Never use in a real project |
| `4.0.3` | Stable but breaking changes | ❌ Too new, we decided against 4.x |
| `3.5.12 (SNAPSHOT)` | Unstable, unreleased | ❌ Never use in a real project |
| **`3.5.11`** | **Latest stable 3.x** | ✅ **This one** |

---

## 💡 The Rule For Picking Versions

> Always pick the **latest version that is stable AND in the major version you've committed to.**

- **SNAPSHOT** = code that hasn't been officially released yet — can break at any time
- **M1, M2** = Milestone releases — feature-incomplete, APIs may still change
- **RC** = Release Candidate — close to stable but still not guaranteed
- **No suffix** = Official stable release ✅ — always prefer this

---

Select `3.5.11`, then proceed to add your Phase 1 dependencies. 🚀

> 🔭 **You might also want to explore:**
> 1. What is the difference between a SNAPSHOT, Milestone, RC, and GA release — and why should you never use SNAPSHOT in production?
> 2. Spring Boot 4.x requires Spring Framework 7 and Jakarta EE 11 — what are the most significant breaking changes from 3.x?
> 3. How does Spring Boot's release cadence work — how often do minor versions like 3.4 → 3.5 get released, and when do they reach end-of-life?



## Prompt:
3/4/2026, 1:32:18 AM

![1772559135342_image.png](data:image/webp;base64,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)

這裡的每一個 dependency 的功能是什麼?



## Response:
3/4/2026, 1:32:46 AM



````plaintext
Thought process: 準備逐一闡述各項依賴功能。

The user is asking what each dependency does. Let me explain each one clearly.
````

> 💬 **Your question in English:** *"What is the function of each dependency listed here?"*

---

## 📦 Your Phase 1 Dependencies — Explained

This is a perfect selection! Let me explain exactly what each one does and *why* it's in Phase 1.

---

### 🌐 Spring Web
The core of your REST API. It brings in Spring MVC, an embedded **Tomcat server**, and **Jackson** (JSON serializer). Without this, your app has no HTTP server and can't handle any API requests.

```
Client sends POST /api/urls
       ↓
Spring Web receives it → routes to your @RestController
```

---

### 🗄️ Spring Data JPA
Gives you the ability to talk to a database using Java objects instead of raw SQL. It bundles **Hibernate** (the actual ORM) and Spring's repository abstraction — so instead of writing `SELECT * FROM urls WHERE short_code = ?`, you just call `urlRepository.findByShortCode("xK92p")`.

```java
// Without JPA → raw SQL, manual mapping
// With JPA → this is all you need:
Optional<Url> findByShortCode(String shortCode);
```

---

### 🐘 PostgreSQL Driver
The **JDBC driver** that physically connects your app to a PostgreSQL database. Spring Data JPA knows *how* to build queries, but it needs this driver to actually *send* them over the network to PostgreSQL.

Think of JPA as the navigator and PostgreSQL Driver as the car engine — you need both.

---

### 🛫 Flyway Migration
Manages your **database schema versioning**. Instead of manually running SQL scripts every time you change the database structure, Flyway tracks which scripts have already been applied and runs only the new ones automatically on startup.

```
V1__create_tables.sql    ← runs on first startup
V2__add_index.sql        ← runs only after V1 is done
V3__add_expires_at.sql   ← runs only after V2 is done
```

This is exactly how teams keep database schemas in sync across dev, staging, and production.

---

### 🔥 Spring Boot DevTools
A **developer productivity tool** that automatically restarts your Spring Boot app whenever you save a file — so you don't have to manually stop and restart the server after every code change. It is automatically **disabled in production** builds.

```
You edit UrlService.java → Save → App restarts in ~1 second ✅
Without DevTools → You manually restart every time ❌
```

---

### ✅ Validation
Enables **Bean Validation (JSR-380)** — lets you annotate your DTOs with rules like `@NotNull`, `@Size`, `@Email`, `@URL`, and Spring automatically validates incoming requests before they reach your service layer.

```java
public class CreateUrlRequest {
    @NotBlank
    @URL                          // rejects "javascript:alert(1)" etc.
    private String originalUrl;

    @Size(max = 50)
    private String customAlias;   // optional, but max 50 chars if provided
}
```

Without this, you'd have to write all validation logic manually inside your service.

---

### ✂️ Lombok
A **code generation tool** that eliminates Java boilerplate. Instead of writing getters, setters, constructors, `equals()`, `hashCode()`, and `toString()` manually, you use annotations and Lombok generates them at compile time.

```java
// Without Lombok → 60+ lines of boilerplate
// With Lombok → just this:
@Data                  // generates getters, setters, equals, hashCode, toString
@Builder               // generates builder pattern
@NoArgsConstructor     // generates empty constructor
@AllArgsConstructor    // generates full constructor
public class Url {
    private Long id;
    private String shortCode;
    private String originalUrl;
}
```

---

## 🗺️ How They All Work Together

```
HTTP Request arrives
       ↓
Spring Web          → receives and routes the request
Validation          → validates the request body automatically
Spring Data JPA     → queries the database using Java objects
PostgreSQL Driver   → sends the actual SQL to PostgreSQL
Flyway Migration    → ensures the DB schema is up to date
Lombok              → keeps your model classes clean and concise
DevTools            → restarts the app fast during development
```

---

Everything looks correct — click **Create**! 🚀

> 🔭 **You might also want to explore:**
> 1. What is the difference between `@Data`, `@Value`, and `@Builder` in Lombok — and which one should you use for domain models vs DTOs?
> 2. What happens if you forget to add a Flyway migration script when you change your database schema — what error will Spring Boot throw on startup?
> 3. What is Hibernate's `ddl-auto` setting and why should it **never** be set to `create-drop` or `update` in a project that uses Flyway?



## Prompt:
3/4/2026, 1:33:36 AM

作為練習，也許我不應該使用ORM? 應該使用raw sql?



## Response:
3/4/2026, 1:34:03 AM



````plaintext
Thought process: 評估了原始SQL與ORM在學習中的權衡。

The user is asking whether they should use raw SQL instead of ORM for practice purposes. This is a great learning question.
````

> 💬 **Your question in English:** *"For practice purposes, maybe I shouldn't use an ORM? Should I use raw SQL instead?"*

---

Excellent instinct to question this — this is exactly the kind of thinking that separates good engineers from great ones. 🧠

The honest answer is: **both skills matter, and they're not mutually exclusive.**

---

## 🔍 What You Actually Learn From Each Approach

### Using Raw SQL (JDBC)
```java
// You write this yourself
String sql = "SELECT * FROM urls WHERE short_code = ?";
PreparedStatement stmt = connection.prepareStatement(sql);
stmt.setString(1, shortCode);
ResultSet rs = stmt.executeQuery();

// Then manually map each column to your object
Url url = new Url();
url.setId(rs.getLong("id"));
url.setShortCode(rs.getString("short_code"));
url.setOriginalUrl(rs.getString("original_url"));
```

You learn: SQL fluency, JDBC lifecycle, result set mapping, transaction management, connection pooling awareness.

### Using Spring Data JPA (ORM)
```java
// Spring generates the SQL for you
Optional<Url> findByShortCode(String shortCode);
```

You learn: Repository pattern, entity mapping, lazy vs eager loading, the N+1 problem, transaction boundaries, and how ORMs abstract persistence.

---

## ⚖️ The Real Industry Reality

| Situation | What Engineers Actually Use |
|---|---|
| Standard CRUD operations | JPA / ORM ✅ |
| Complex reporting queries | Raw SQL / Native Query ✅ |
| High-performance bulk operations | Raw SQL / JDBC Batch ✅ |
| Simple lookups by ID or field | JPA ✅ |
| Aggregations, joins across many tables | Raw SQL ✅ |

**Most production codebases use both** — JPA for everyday operations and raw SQL for complex queries where the ORM generates inefficient SQL.

---

## 🎯 My Recommendation For Your Learning

Rather than choosing one exclusively, here's the approach that teaches you the most:

> **Use Spring Data JPA as the foundation, but deliberately write raw SQL for at least two specific cases in this project.**

Concretely, here's where to apply each in your URL Shortener:

```
JPA (Spring Data Repository):
  ✅ findByShortCode()         → simple lookup, perfect for JPA
  ✅ save(url)                 → standard insert
  ✅ findAllByUserId()         → basic relationship query

Raw SQL (Native Query / JDBC):
  ✅ Click analytics queries   → aggregations, GROUP BY, date ranges
  ✅ Bulk expiry cleanup       → UPDATE urls SET is_active = false WHERE expires_at < now()
```

This way you get hands-on experience with both, understand *why* engineers reach for raw SQL in specific situations, and your project demonstrates genuine depth.

---

## 💡 How Spring Boot Supports Both Simultaneously

Spring Boot lets you mix both approaches cleanly without adding any new dependencies:

```java
// Option 1 — JPA for simple queries
public interface UrlRepository extends JpaRepository<Url, Long> {
    Optional<Url> findByShortCode(String shortCode);
}

// Option 2 — Native SQL inside the same repository
@Query(value = """
    SELECT DATE(clicked_at) as date, COUNT(*) as clicks
    FROM click_events
    WHERE url_id = :urlId
    GROUP BY DATE(clicked_at)
    ORDER BY date DESC
    """, nativeQuery = true)
List<ClickStatsRow> findDailyClickStats(@Param("urlId") Long urlId);

// Option 3 — Pure JDBC Template for maximum control
jdbcTemplate.update("""
    UPDATE urls SET is_active = false
    WHERE expires_at < now() AND is_active = true
    """);
```

All three live in the same project — you pick the right tool for each situation.

---

## ✅ Final Answer

> Don't remove Spring Data JPA. Instead, use it as your default and intentionally write raw SQL for the analytics and expiry features. This is more realistic, more educational, and produces a better portfolio project than going all-in on either approach.

The engineers who impress in interviews are the ones who can explain *why* they chose JPA here and raw SQL there — not the ones who used only one tool for everything. 💡

---

> 🔭 **You might also want to explore:**
> 1. What is the **N+1 query problem** in JPA — how does it happen silently and how do you detect and fix it?
> 2. What is **Spring's JdbcTemplate** and how does it differ from raw JDBC — why is it safer and cleaner than writing `PreparedStatement` manually?
> 3. Since we've now confirmed our dependency choices, shall we click **Create** and move on to setting up the project structure for Hexagonal Architecture?



## Prompt:
3/4/2026, 1:53:54 AM

> File: 

plugins {
    java
    id("org.springframework.boot") version "3.5.11"
    id("io.spring.dependency-management") version "1.1.7"
}
group = "com.urlshortener"
version = "0.0.1-SNAPSHOT"
description = "backend"
java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(21)
    }
}
configurations {
    compileOnly {
        extendsFrom(configurations.annotationProcessor.get())
    }
}
repositories {
    mavenCentral()
}
dependencies {
    implementation("org.springframework.boot:spring-boot-starter-data-jpa")
    implementation("org.springframework.boot:spring-boot-starter-validation")
    implementation("org.springframework.boot:spring-boot-starter-web")
    implementation("org.flywaydb:flyway-core")
    implementation("org.flywaydb:flyway-database-postgresql")
    compileOnly("org.projectlombok:lombok")
    developmentOnly("org.springframework.boot:spring-boot-devtools")
    runtimeOnly("org.postgresql:postgresql")
    annotationProcessor("org.projectlombok:lombok")
    testImplementation("org.springframework.boot:spring-boot-starter-test")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}
tasks.withType<Test> {
    useJUnitPlatform()
}

I got these logs while starting the backend



## Response:
3/4/2026, 1:54:21 AM



````plaintext
Thought process: Diagnosed missing database configuration causing startup failure.

The user got a startup error. This is the classic "Failed to determine a suitable driver class" error because no database configuration is set in application.yml yet. This is expected - they haven't configured the datasource yet.
````

✅ **Your question looks good!**

---

## 🎉 Good News First — `build.gradle.kts` Is Perfect!

Spring Boot `3.5.11`, correct group, all Phase 1 dependencies properly structured. The build file is exactly right. ✅

---

## 🔍 The Error — What It Means

The error is **completely expected** at this stage. Don't worry — nothing is broken. 😊

```
Failed to configure a DataSource: 'url' attribute is not specified
Reason: Failed to determine a suitable driver class
```

Spring Boot sees that you have `spring-boot-starter-data-jpa` and `postgresql` driver on the classpath, so it tries to auto-configure a database connection on startup — but your `application.yml` is still empty, so it has no idea *where* to connect.

The fix is simply to configure your database connection in `application.yml`.

---

## 🛠️ The Fix — Configure `application.yml`

Open `src/main/resources/application.yml` and add this:

```yaml
spring:
  application:
    name: url-shortener

  datasource:
    url: jdbc:postgresql://localhost:5432/urlshortener
    username: postgres
    password: postgres
    driver-class-name: org.postgresql.Driver
    hikari:
      maximum-pool-size: 10
      connection-timeout: 20000

  jpa:
    hibernate:
      ddl-auto: validate        # Flyway manages schema, NOT Hibernate
    show-sql: false
    properties:
      hibernate:
        format_sql: true
        dialect: org.hibernate.dialect.PostgreSQLDialect

  flyway:
    enabled: true
    locations: classpath:db/migration
    baseline-on-migrate: true

server:
  port: 8080
```

---

## ⚠️ One Critical Setting To Understand

```yaml
jpa:
  hibernate:
    ddl-auto: validate    ← this is very important
```

There are 5 possible values — do you know what each one does and why `validate` is the correct choice when using Flyway?

| Value | Behaviour |
|---|---|
| `create` | Drops and recreates schema on every startup 💥 |
| `create-drop` | Creates on start, drops on shutdown 💥 |
| `update` | Tries to auto-alter schema — dangerous in production 💥 |
| `validate` | Only checks entities match DB schema — safe ✅ |
| `none` | Does nothing — use when you manage schema elsewhere ✅ |

Since **Flyway is responsible for managing your schema**, Hibernate should never touch it. `validate` tells Hibernate to only verify that your Java entities match the actual database tables — and throw an error if they don't. This is the safest and most correct setting for a Flyway-managed project.

---

## ⚠️ But Wait — You'll Get Another Error Next

Even after adding `application.yml`, the app will still fail because **PostgreSQL isn't running yet**. That's expected — we haven't done **P1-02 (Docker Compose)** yet.

You have two options right now:

```
Option A — Skip ahead to P1-02 (Docker Compose) now
           → Gets PostgreSQL running → app starts fully ✅

Option B — Temporarily disable JPA/Flyway to verify the app boots
           → Add this to application.yml to bypass DB for now:
```

```yaml
# Temporary bypass — remove this once Docker is running
spring:
  autoconfigure:
    exclude:
      - org.springframework.boot.autoconfigure.orm.jpa.HibernateJpaAutoConfiguration
      - org.springframework.boot.autoconfigure.flyway.FlywayAutoConfiguration
      - org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration
```

---

## 🎯 My Recommendation

> **Go straight to P1-02 — Docker Compose.** The error you're seeing is the natural signal that the foundation is ready and it's time to bring the database up.

This is the right moment to move forward. Shall we set up Docker Compose? 🐳

> 🔭 **You might also want to explore:**
> 1. What is **HikariCP** — why is it the default connection pool in Spring Boot and what does `maximum-pool-size` actually control?
> 2. What does `baseline-on-migrate: true` do in Flyway — when would you need it and when would you not?
> 3. What is the difference between `ddl-auto: validate` and `ddl-auto: none` — which one should you use in a production deployment?



## Prompt:
3/4/2026, 1:58:59 AM

I already create postgres database with Docker Compose.  It says FATAL: database "urlshortener" does not exist while starting backend



## Response:
3/4/2026, 1:59:18 AM



````plaintext
Thought process

The user has Docker Compose running with PostgreSQL, but the database "urlshortener" doesn't exist. They need to create the database. Let me help them fix this.
````

✅ **Your question looks good!**

---

## 🔍 What's Happening

PostgreSQL is running successfully inside Docker — but the **database named `urlshortener` hasn't been created yet**. Docker Compose starts the PostgreSQL server, but it only creates the default `postgres` database automatically. You need to explicitly tell it to create `urlshortener`.

---

## 🛠️ The Fix — Two Options

### Option A — Fix Docker Compose (Recommended ✅)

Add `POSTGRES_DB` to your `docker-compose.yml`. Can you share your current `docker-compose.yml`? It likely looks something like this:

```yaml
services:
  postgres:
    image: postgres:16
    environment:
      POSTGRES_USER: postgres
      POSTGRES_PASSWORD: postgres
      # ❌ POSTGRES_DB is missing — this is why urlshortener doesn't exist
    ports:
      - "5432:5432"
```

Add the missing line:

```yaml
services:
  postgres:
    image: postgres:16
    environment:
      POSTGRES_USER: postgres
      POSTGRES_PASSWORD: postgres
      POSTGRES_DB: urlshortener    # ← add this line
    ports:
      - "5432:5432"
    volumes:
      - postgres_data:/var/lib/postgresql/data

volumes:
  postgres_data:
```

Then restart your containers:

```bash
# Stop and remove the existing container (data will be lost — that's fine at this stage)
docker compose down -v

# Start fresh with the new config
docker compose up -d
```

The `-v` flag removes the old volume so PostgreSQL reinitializes with the correct database name.

---

### Option B — Create The Database Manually (Quick Fix)

If you don't want to restart Docker, connect to the running container and create the database manually:

```bash
# Connect into the running PostgreSQL container
docker exec -it <your-postgres-container-name> psql -U postgres

# Then inside psql, run:
CREATE DATABASE urlshortener;

# Verify it was created:
\l

# Exit
\q
```

To find your container name:
```bash
docker ps
```

---

## 🎯 Which Option Should You Choose?

> **Option A is the right fix.** Defining `POSTGRES_DB` in `docker-compose.yml` means anyone who clones your project gets the correct database automatically — no manual steps needed. This is the production-minded approach.

Option B is only useful as a quick debug step to verify connectivity while you fix the compose file properly.

---

## ✅ After The Fix — Expected Startup Sequence

Once `urlshortener` database exists, your next startup should show:

```
Flyway: Migrating schema to version V1  ← Flyway runs migrations
Hibernate: ValidatorFactory             ← JPA validates entities
Tomcat started on port 8080             ← Server is up ✅
```

Though since we haven't written any Flyway migration scripts yet (`V1__create_tables.sql`), you'll likely hit the next expected error — **Flyway finding no migrations**. That's **P1-03** and completely normal. 🚀

Share your `docker-compose.yml` if you'd like me to review the full config! 👀

> 🔭 **You might also want to explore:**
> 1. What does `docker compose down -v` do exactly — what is the difference between removing a container and removing a volume?
> 2. What is the purpose of the `volumes:` section in Docker Compose — why do we need persistent storage for PostgreSQL specifically?
> 3. How do you connect to your running PostgreSQL container using **IntelliJ's built-in Database tool** to visually inspect tables and run queries?



## Prompt:
3/4/2026, 2:00:56 AM

services:
  postgres:
    image: postgres:16
    container_name: postgres_db
    restart: unless-stopped
    environment:
      POSTGRES_USER: user
      POSTGRES_PASSWORD: qqq123
      POSTGRES_DB: mydatabase
      PGDATA: /var/lib/postgresql/data/pgdata
    ports:
      - "5432:5432"
    volumes:
      - postgres_data:/var/lib/postgresql/data
      # Optional: mount init scripts
      # - ./init-scripts:/docker-entrypoint-initdb.d
    networks:
      - postgres_network
    # Optional: healthcheck
    healthcheck:
      test: ["CMD-SHELL", "pg_isready -U myuser -d mydatabase"]
      interval: 30s
      timeout: 10s
      retries: 3
      start_period: 60s
  # pgAdmin for database management
  pgadmin:
    image: dpage/pgadmin4:latest
    container_name: pgadmin
    restart: unless-stopped
    environment:
      PGADMIN_DEFAULT_EMAIL: let024568@gmail.com
      PGADMIN_DEFAULT_PASSWORD: qqq123
      PGADMIN_CONFIG_SERVER_MODE: "False"
    ports:
      - "8080:80"
    volumes:
      - pgadmin_data:/var/lib/pgadmin
    networks:
      - postgres_network
    depends_on:
      postgres:
        condition: service_healthy
volumes:
  postgres_data:
  pgadmin_data:
networks:
  postgres_network:
    driver: bridge

here is my postgres docker-compose.yml



## Response:
3/4/2026, 2:01:20 AM



````plaintext
Thought process: Identified multiple configuration mismatches and port conflicts.

Let me analyze the docker-compose.yml and identify all the issues.

1. Database name mismatch: `POSTGRES_DB: mydatabase` but `application.yml` uses `urlshortener`
2. Username mismatch: `POSTGRES_USER: user` but `application.yml` uses `postgres`
3. Password mismatch: `POSTGRES_PASSWORD: qqq123` but `application.yml` uses `postgres`
4. Port conflict: pgAdmin is mapped to `8080:80` but Spring Boot also runs on `8080`
5. Healthcheck uses `myuser` but the actual user is `user`


6. The docker-compose.yml file is sitting separately from the project structure—it needs to be placed either in the backend directory or at the monorepo root for proper organization.
````

✅ **Your question looks good!**

---

## 🔍 Code Review — Found 4 Problems

---

### 🔴 Problem 1 — Database Credentials Don't Match `application.yml`

Your Docker Compose defines:
```yaml
POSTGRES_USER: user
POSTGRES_PASSWORD: qqq123
POSTGRES_DB: mydatabase
```

But your `application.yml` expects:
```yaml
datasource:
  url: jdbc:postgresql://localhost:5432/urlshortener
  username: postgres
  password: postgres
```

Three mismatches — wrong username, wrong password, and wrong database name. Spring Boot can't connect because it's knocking on the wrong door with the wrong key.

---

### 🔴 Problem 2 — Port Conflict: pgAdmin vs Spring Boot

```yaml
pgadmin:
  ports:
    - "8080:80"    # ← pgAdmin occupies port 8080

# Spring Boot also runs on 8080 ← CONFLICT 💥
```

When you start Spring Boot, it will fail to bind to port 8080 because pgAdmin already owns it. pgAdmin should be on a different port.

---

### 🟡 Problem 3 — Healthcheck Uses Wrong Username

```yaml
healthcheck:
  test: ["CMD-SHELL", "pg_isready -U myuser -d mydatabase"]
                               # ↑ myuser doesn't exist
                               # your actual user is "user"
```

This means the healthcheck always fails, so `pgadmin` which depends on `service_healthy` may never start correctly.

---

### 🟡 Problem 4 — This File Should Live Inside Your Monorepo

Where is this `docker-compose.yml` located right now? It should live inside your project, not as a standalone file:

```
url-shortener/
├── backend/
│   ├── src/
│   ├── build.gradle.kts
│   └── docker-compose.yml    ← belongs here
└── frontend/
```

---

## ✅ Corrected `docker-compose.yml`

```yaml
services:
  postgres:
    image: postgres:16
    container_name: postgres_db
    restart: unless-stopped
    environment:
      POSTGRES_USER: postgres          # ← matches application.yml
      POSTGRES_PASSWORD: postgres      # ← matches application.yml
      POSTGRES_DB: urlshortener        # ← matches application.yml
      PGDATA: /var/lib/postgresql/data/pgdata
    ports:
      - "5432:5432"
    volumes:
      - postgres_data:/var/lib/postgresql/data
    networks:
      - app_network
    healthcheck:
      test: ["CMD-SHELL", "pg_isready -U postgres -d urlshortener"]
      interval: 30s                    # ← fixed username and db name
      timeout: 10s
      retries: 3
      start_period: 60s

  pgadmin:
    image: dpage/pgadmin4:latest
    container_name: pgadmin
    restart: unless-stopped
    environment:
      PGADMIN_DEFAULT_EMAIL: let024568@gmail.com
      PGADMIN_DEFAULT_PASSWORD: qqq123
      PGADMIN_CONFIG_SERVER_MODE: "False"
    ports:
      - "5050:80"                      # ← changed from 8080 to 5050
    volumes:
      - pgadmin_data:/var/lib/pgadmin
    networks:
      - app_network
    depends_on:
      postgres:
        condition: service_healthy

volumes:
  postgres_data:
  pgadmin_data:

networks:
  app_network:
    driver: bridge
```

---

## 🔄 Apply The Fix

Run these commands to restart with the corrected config:

```bash
# Tear down everything including volumes (fresh start)
docker compose down -v

# Start back up with corrected config
docker compose up -d

# Verify both containers are running
docker ps

# Confirm postgres is healthy
docker inspect postgres_db --format='{{.State.Health.Status}}'
```

You should see:
```
postgres_db   Up X seconds (healthy)   ✅
pgadmin       Up X seconds             ✅
```

---

## 🗺️ Also Update `application.yml` To Match

Make sure these three values are consistent with your fixed Docker Compose:

```yaml
spring:
  datasource:
    url: jdbc:postgresql://localhost:5432/urlshortener
    username: postgres
    password: postgres
```

---

## ✅ Summary of Changes

| Issue | Before | After |
|---|---|---|
| DB name | `mydatabase` | `urlshortener` |
| DB user | `user` | `postgres` |
| DB password | `qqq123` | `postgres` |
| pgAdmin port | `8080` ← conflict | `5050` ✅ |
| Healthcheck user | `myuser` ← wrong | `postgres` ✅ |

Once containers are healthy, restart your Spring Boot app and it should progress to the next stage — Flyway looking for migration scripts. That's **P1-03**! 🚀

> 🔭 **You might also want to explore:**
> 1. How do you access pgAdmin at `localhost:5050` and register your PostgreSQL server — what connection details do you enter?
> 2. Should database credentials ever be hardcoded in `application.yml` and `docker-compose.yml` — how do you properly manage secrets using environment variables and a `.env` file?
> 3. Are we ready to move to **P1-03** — writing the first Flyway migration script `V1__create_tables.sql`?



## Prompt:
3/4/2026, 2:02:22 AM

db user db password 應該要保持預設?



## Response:
3/4/2026, 2:02:44 AM



````plaintext
Thought process: 評估資料庫預設認證是否應保留。

The user is asking whether the DB user and password should be kept as the default values (postgres/postgres).
````

> 💬 **Your question in English:** *"Should the DB username and password be kept as the default values?"*

---

**Short answer: No — but for different reasons depending on the environment.**

---

## 🔍 The Real Concern

The issue isn't whether you use `postgres/postgres` or `user/qqq123` — **the real issue is that credentials should never be hardcoded in any file that gets committed to Git**, regardless of what the values are.

```yaml
# ❌ Both of these are wrong for the same reason
username: postgres      # default — obvious target
password: postgres      # weak and predictable

username: user
password: qqq123        # slightly better, but still hardcoded in Git
```

---

## 🌍 Environment-Based Thinking

The correct approach is to think in two separate environments:

```
Local Development          Production
──────────────────         ──────────────────────────────
postgres / postgres  ✅    Strong random password ✅
(convenience only)         (injected via env variable,
                            never in Git)
```

For **local dev**, simple credentials are perfectly fine — your database is only accessible on your own machine, not exposed to the internet.

For **production**, credentials must be strong, random, and injected through environment variables — never written in any file.

---

## ✅ The Right Pattern — Use a `.env` File

This is the industry standard approach for managing local credentials:

**Step 1 — Create `.env` at your project root:**
```bash
# url-shortener/backend/.env
DB_NAME=urlshortener
DB_USER=postgres
DB_PASSWORD=postgres
PGADMIN_EMAIL=let024568@gmail.com
PGADMIN_PASSWORD=qqq123
```

**Step 2 — Reference variables in `docker-compose.yml`:**
```yaml
services:
  postgres:
    environment:
      POSTGRES_USER: ${DB_USER}
      POSTGRES_PASSWORD: ${DB_PASSWORD}
      POSTGRES_DB: ${DB_NAME}

  pgadmin:
    environment:
      PGADMIN_DEFAULT_EMAIL: ${PGADMIN_EMAIL}
      PGADMIN_DEFAULT_PASSWORD: ${PGADMIN_PASSWORD}
```

**Step 3 — Reference variables in `application.yml`:**
```yaml
spring:
  datasource:
    url: jdbc:postgresql://localhost:5432/${DB_NAME}
    username: ${DB_USER}
    password: ${DB_PASSWORD}
```

**Step 4 — Add `.env` to `.gitignore` immediately:**
```bash
# .gitignore
.env
.env.local
.env.production
```

**Step 5 — Commit a `.env.example` instead:**
```bash
# .env.example (safe to commit — no real values)
DB_NAME=urlshortener
DB_USER=your_db_user
DB_PASSWORD=your_db_password
PGADMIN_EMAIL=your_email
PGADMIN_PASSWORD=your_password
```

---

## 🗺️ The Complete Picture

```
Git Repository                    Your Local Machine
──────────────────                ──────────────────
✅ docker-compose.yml             ✅ .env (never committed)
✅ application.yml                    DB_USER=postgres
✅ .env.example                       DB_PASSWORD=postgres
✅ .gitignore                         DB_NAME=urlshortener
❌ .env  ← blocked by .gitignore
```

---

## 🎯 For Your Project Right Now

Since you're in local development, keep it simple and consistent:

```bash
# .env
DB_NAME=urlshortener
DB_USER=postgres
DB_PASSWORD=postgres
PGADMIN_EMAIL=let024568@gmail.com
PGADMIN_PASSWORD=qqq123
```

Use `postgres/postgres` locally — it's a well-known convention for local dev, easy to remember, and poses zero security risk on your own machine. The habit to build now is **never hardcoding these values directly in files that go into Git**.

---

> 🔭 **You might also want to explore:**
> 1. What happens if you accidentally commit a `.env` file with real credentials to GitHub — how do you properly clean it from Git history?
> 2. How do cloud platforms like AWS and Railway inject environment variables into a running container without using `.env` files?
> 3. Are we ready to set up the `.env` file and restart Docker Compose, then move on to **P1-03 — Flyway migration scripts**?



## Prompt:
3/4/2026, 2:14:30 AM

![1772561630745_image.png](data:image/webp;base64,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)

![1772561640358_image.png](data:image/webp;base64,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)

我想讓docker container的頁面裡顯示的是 url-shortener 不是顯示backend



## Response:
3/4/2026, 2:14:43 AM



````plaintext
Thought process: 識別了Docker容器顯示名稱的自訂需求。

The user wants the Docker Compose group name to show "url-shortener" instead of "backend" in Docker Desktop.
````

> 💬 **Your question in English:** *"I want the Docker container group name to display 'url-shortener' instead of 'backend' in Docker Desktop."*

---

## 🔍 Why It Shows "backend"

Docker Desktop groups containers by the **project name**, which it automatically infers from the **folder name** where `docker-compose.yml` lives. Since your file is inside `url-shortener/backend/`, Docker picks up `backend` as the project name.

---

## ✅ The Fix — Add `name:` to `docker-compose.yml`

Simply add one line at the very top of your `docker-compose.yml`:

```yaml
name: url-shortener    # ← add this as the first line

services:
  postgres:
    image: postgres:16
    container_name: postgres_db
    ...

  pgadmin:
    image: dpage/pgadmin4:latest
    container_name: pgadmin
    ...
```

---

## 🔄 Apply The Change

```bash
# Restart with the updated config
docker compose -f .\url-shortener\backend\docker-compose.yml down
docker compose -f .\url-shortener\backend\docker-compose.yml up -d
```

Docker Desktop should now show:

```
url-shortener          ← ✅ correct group name
  ├── postgres_db      Healthy
  └── pgadmin          Running
```

---

## 💡 Good Observation

Noticing this kind of detail — that the grouping name reflects your monorepo structure — is exactly the mindset of someone thinking like an architect, not just a developer. 👏

Ready to move on to **P1-03 — Flyway migration scripts**? 🚀

> 🔭 **You might also want to explore:**
> 1. What other Docker Compose `name:` conventions do teams use in monorepos with multiple services — e.g., separate compose files per environment?
> 2. How do you verify your PostgreSQL container is truly ready to accept connections before starting Spring Boot — beyond just checking the "Healthy" status?
> 3. Shall we now write **`V1__create_tables.sql`** — the first Flyway migration that creates your `urls`, `users`, and `click_events` tables?



## Prompt:
3/4/2026, 2:17:08 AM

> File: 





## Response:
3/4/2026, 2:17:31 AM



````plaintext
Thought process: Analyzed startup logs and prepared constructive feedback.

The user shared the Spring Boot startup logs. The app started successfully! Let me analyze the logs and provide feedback.
````

✅ **Your question looks good!**

---

## 🎉 Spring Boot Started Successfully!

The application booted in **1.915 seconds** and is running on port 8080. This is a huge milestone — your entire foundation is working. Let me walk you through what the logs are telling you.

---

## 📋 Log Analysis — Line By Line

### ✅ Database Connection Succeeded
```
HikariPool-1 - Start completed.
```
HikariCP successfully connected to your PostgreSQL container. The credential and URL configuration in `application.yml` is correct.

---

### ✅ Flyway Initialized Correctly
```
Database: jdbc:postgresql://localhost:5432/urlshortener (PostgreSQL 16.9)
Schema history table "public"."flyway_schema_history" does not exist yet
```
Flyway connected to the database and created its tracking table. This is exactly correct for a fresh database.

```
Successfully validated 0 migrations
No migrations found.
Schema "public" is up to date. No migration necessary.
```
Flyway found no migration scripts yet — because we haven't written `V1__create_tables.sql` yet. This is expected. **P1-03 is next.**

---

### ✅ Hibernate Started
```
Hibernate ORM core version 6.6.42.Final
Initialized JPA EntityManagerFactory for persistence unit 'default'
```
JPA and Hibernate initialized successfully.

---

### ✅ Tomcat Running
```
Tomcat started on port 8080 (http) with context path '/'
Started UrlShortenerBackendApplication in 1.915 seconds
```
Your REST API is live and ready to receive requests.

---

## ⚠️ Two Warnings To Fix Now

### Warning 1 — Remove Explicit PostgreSQL Dialect
```
HHH90000025: PostgreSQLDialect does not need to be specified explicitly
```
Hibernate 6.x auto-detects the dialect. Remove this line from `application.yml`:

```yaml
# Remove this line
properties:
  hibernate:
    dialect: org.hibernate.dialect.PostgreSQLDialect  # ← delete this
```

---

### Warning 2 — Disable `open-in-view`
```
spring.jpa.open-in-view is enabled by default.
Database queries may be performed during view rendering.
```
This is a well-known Spring Boot gotcha. `open-in-view` keeps the database connection open for the entire duration of an HTTP request — including the response serialization phase. This is a performance and resource waste for a REST API that only returns JSON, never renders views.

Add this to `application.yml`:

```yaml
spring:
  jpa:
    open-in-view: false    # ← add this
```

---

## ✅ Your Cleaned-Up `application.yml`

```yaml
spring:
  application:
    name: url-shortener

  datasource:
    url: jdbc:postgresql://localhost:5432/${DB_NAME}
    username: ${DB_USER}
    password: ${DB_PASSWORD}
    driver-class-name: org.postgresql.Driver
    hikari:
      maximum-pool-size: 10
      connection-timeout: 20000

  jpa:
    hibernate:
      ddl-auto: validate
    show-sql: false
    open-in-view: false     # ← fixed

  flyway:
    enabled: true
    locations: classpath:db/migration
    baseline-on-migrate: true

server:
  port: 8080
```

---

## 🏁 P1-01 and P1-02 — Officially Complete!

Let's update your checklist:

```
✅ P1-01 — Spring Boot project initialized with Gradle Kotlin DSL
✅ P1-02 — Docker Compose running (PostgreSQL healthy, pgAdmin on 5050)
⬜ P1-03 — Flyway migration scripts (V1__create_tables.sql)  ← NEXT
```

---

Ready to write your first Flyway migration script? We'll be turning the SQL from our architecture document into `V1__create_tables.sql` — creating `users`, `urls`, and `click_events` tables. 🚀

> 🔭 **You might also want to explore:**
> 1. What is `open-in-view` exactly — why was it ever the default in Spring Boot and why is it considered an anti-pattern for REST APIs?
> 2. Before writing migrations, should we set up the **Hexagonal project package structure** first so we have a clean codebase to build on?
> 3. What is **`flyway_schema_history`** — what information does Flyway store in this table and how does it prevent the same migration from running twice?



## Prompt:
3/4/2026, 2:18:31 AM

> File: 





## Response:
3/4/2026, 2:18:41 AM



````plaintext
Thought process: The user prompt is empty, so there is no primary language to match. However, I'll provide a summary of the thinking block in English:

Verified successful app initialization and resolved previous issues.

The logs show the app started successfully with no warnings this time. Both previous warnings are gone. Ready for P1-03.
````

## 🎉 Perfect — Zero Warnings This Time!

Both warnings are gone and the app is clean:

```
✅ No PostgreSQLDialect warning
✅ No open-in-view warning  
✅ HikariPool connected successfully
✅ Flyway initialized
✅ Tomcat started on port 8080 in 1.85 seconds
```

---

## ✅ P1-01 and P1-02 Complete

```
✅ P1-01 — Spring Boot initialized with Gradle Kotlin DSL
✅ P1-02 — Docker Compose running (PostgreSQL healthy)
⬜ P1-03 — Flyway migration V1__create_tables.sql  ← NEXT
```

---

## 🚀 Ready for P1-03 — Let's Write Your First Migration

Before I give you the SQL, I want you to think through this first. 🧠

Look back at our architecture document — we designed three tables: `users`, `urls`, and `click_events`. There's actually a **specific order** these tables must be created in.

> Can you figure out the correct creation order, and explain *why* that order is required?

💡 Hint: Look at the `REFERENCES` constraints in the SQL from our architecture doc. Which table does `urls` depend on? Which table does `click_events` depend on?

Once you answer that, we'll write `V1__create_tables.sql` together and place it in exactly the right location for Flyway to find it. 🎯



## Prompt:
3/4/2026, 2:19:33 AM

![1772561942675_image.png](data:image/webp;base64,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)

我的springboot主程式目前的名稱叫做 UrlShortenerBackendApplication.java



## Response:
3/4/2026, 2:19:52 AM



````plaintext
Thought process: 识别了用户对Spring Boot应用命名的疑问。

The user is showing that their main Spring Boot class is named `UrlShortenerBackendApplication.java` and asking about it. This seems like they want to know if this name is correct or needs to be changed.
````

> 💬 **Your question in English:** *"My Spring Boot main application class is currently named `UrlShortenerBackendApplication.java`."*

---

## ✅ The Name Is Fine — But Let's Understand Why

`UrlShortenerBackendApplication.java` is a perfectly valid name. Spring Boot doesn't care what the main class is called — it just needs the `@SpringBootApplication` annotation to be present.

However, it's worth knowing **why IntelliJ generated this name** and whether you'd want to change it.

---

## 🔍 How IntelliJ Named It

IntelliJ combined your **Artifact ID** + `Application`:

```
Artifact: backend  →  No... wait
Name field: url-shortener  →  UrlShortener + Backend + Application
                                           ↑
                               came from Artifact = "backend"
```

So the generated name reflects both your project name and artifact ID — which is actually descriptive and clear.

---

## 🤔 Should You Rename It?

There are two schools of thought:

| Option | Class Name | Reasoning |
|---|---|---|
| **Keep it** | `UrlShortenerBackendApplication` | Explicit — makes clear this is the backend module of the url-shortener monorepo |
| **Simplify it** | `UrlShortenerApplication` | Cleaner — the `Backend` part is implied by the project structure |

---

## 🎯 Recommendation

> **Rename it to `UrlShortenerApplication.java`** — it's cleaner and more conventional.

The fact that it's the backend is already clear from:
- The `backend/` folder in your monorepo
- The package `com.urlshortener.backend`

You don't need to repeat it in the class name too.

---

## 🛠️ How To Rename Safely in IntelliJ

Never rename a Java class by editing the filename directly — always use IntelliJ's refactor tool so all references update automatically:

```
Right-click UrlShortenerBackendApplication.java
  → Refactor
    → Rename
      → Type: UrlShortenerApplication
        → Press Enter
```

IntelliJ will automatically update:
- The filename
- The class name inside the file
- Any references to this class elsewhere

---

## ✅ What It Should Look Like After Renaming

```java
package com.urlshortener.backend;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class UrlShortenerApplication {

    public static void main(String[] args) {
        SpringApplication.run(UrlShortenerApplication.class, args);
    }
}
```

Clean, simple, and conventional. ✅

---

Once renamed, restart the app once to confirm it still boots cleanly — then we move straight to **P1-03**! 🚀

> 🔭 **You might also want to explore:**
> 1. What does `@SpringBootApplication` actually do — what three annotations does it combine and what does each one enable?
> 2. Why is it important to use IntelliJ's **Refactor → Rename** instead of just renaming the file directly in the file system?
> 3. Before writing `V1__create_tables.sql`, should we first set up the **Hexagonal package structure** so the project has a clean foundation to build on?



## Prompt:
3/4/2026, 2:21:24 AM

application.yaml裡的
spring:
  application:
    name: url-shortener

代表什麼?



## Response:
3/4/2026, 2:21:40 AM



````plaintext
Thought process: 識別了Spring應用配置屬性的用途。

The user is asking what `spring.application.name` means in application.yaml.
````

> 💬 **Your question in English:** *"What does `spring.application.name: url-shortener` in `application.yml` represent?"*

---

## 🏷️ What `spring.application.name` Does

This single line gives your application an **identity** — a name that the Spring framework and its ecosystem use to identify your service in various contexts.

By itself, it doesn't change how your app runs. But it powers several important features the moment you add them.

---

## 🔍 Where This Name Actually Appears

### 1️⃣ In Your Logs — Right Now
You've already seen it working. Look at your startup logs:

```
INFO --- [url-shortener] [restartedMain] c.u.b.UrlShortenerApplication
              ↑
     This comes directly from spring.application.name
```

Without it, logs would show the generic thread name instead — much harder to read.

---

### 2️⃣ In Distributed Tracing (Phase 3)
When you add observability tools like Zipkin or OpenTelemetry, every trace and span gets tagged with this name:

```json
{
  "service": "url-shortener",   ← comes from spring.application.name
  "traceId": "abc123",
  "operation": "GET /{shortCode}"
}
```

This becomes critical when you have multiple services running — you need to know which service generated which trace.

---

### 3️⃣ In Spring Cloud Service Discovery (Future)
If you ever scale this into microservices using Spring Cloud, this name becomes the **service identifier** that other services use to find and call yours:

```yaml
# Another service calling yours by name
url: http://url-shortener/api/urls
              ↑
   Resolved via service discovery using spring.application.name
```

---

### 4️⃣ In Actuator & Metrics (Phase 3)
When you expose `/actuator/metrics`, all metrics are tagged with this name — making it easy to filter dashboards by service in tools like Grafana or Datadog.

---

## 🎯 Summary

```yaml
spring:
  application:
    name: url-shortener    # Your service's identity across the entire ecosystem
```

Think of it as your application's **name tag** — harmless when you're running alone locally, but essential the moment you add logging aggregation, distributed tracing, metrics dashboards, or service discovery.

It's a best practice to always set this from day one, which is exactly what you've done. ✅

---

> 🔭 **You might also want to explore:**
> 1. What is **distributed tracing** and how does a single user request get tracked across multiple microservices using a `traceId`?
> 2. What is **Spring Cloud** — at what point does a monolithic Spring Boot app need to be broken into microservices?
> 3. Are we ready to move to **P1-03** — creating the Hexagonal package structure and writing `V1__create_tables.sql`?



## Prompt:
3/4/2026, 2:22:28 AM

let's go P1-03



## Response:
3/4/2026, 2:22:43 AM



````plaintext
Thought process: Orchestrated step-by-step guidance for Flyway configuration and migration setup.

The user wants to proceed with P1-03 - Configure Flyway and write initial migration scripts. Let me guide them through this step by step, starting with creating the correct folder structure and then writing the SQL.
````

✅ **Your question looks good!**

---

## 🧠 Before We Write Any Code — Think First

P1-03 has two parts:
1. Creating the **correct folder structure** for Flyway to find your migration
2. Writing the **`V1__create_tables.sql`** script

---

## Part 1 — Folder Structure

Flyway looks for migration scripts in a specific location by default. Based on your `application.yml`:

```yaml
flyway:
  locations: classpath:db/migration
```

> Where exactly does `classpath:db/migration` map to in your project folder structure?

💡 Hint: `classpath:` in Spring Boot always points to the `src/main/resources/` folder.

So you need to create:
```
src/main/resources/
└── db/
    └── migration/
        └── V1__create_tables.sql   ← goes here
```

Create those folders now in IntelliJ:
```
Right-click src/main/resources
  → New → Directory
    → Type: db/migration
```

---

## Part 2 — Think Through The SQL First 🧠

Before I give you the complete script, answer these two questions:

**Question 1 — Creation order:**
Looking at our architecture document, which order must the three tables be created in and why?

```
users, urls, click_events  →  is this correct?
urls, users, click_events  →  or this?
click_events, urls, users  →  or this?
```

**Question 2 — Naming the file:**
Flyway has strict rules about migration file naming:

```
V1__create_tables.sql
↑  ↑↑
│  ││
│  │└─ description (your choice)
│  └── double underscore (required)
└───── version number
```

> Why do you think Flyway requires a **double underscore** `__` instead of a single one `_`?

Take a guess at both questions — then we'll write the complete migration together! 🎯



## Prompt:
3/4/2026, 2:25:24 AM

I don't know how to answer these two answer



## Response:
3/4/2026, 2:25:46 AM



````plaintext
Thought process: Resolved to clarify concepts and guide through solution.

The user doesn't know the answers. Let me explain both concepts clearly and then guide them through writing the migration.
````

✅ **Your question looks good!**

No problem at all — let me explain both concepts clearly, and then we'll write the migration together. 🎓

---

## Question 1 — Table Creation Order

The answer comes from **foreign key constraints**. Look at our SQL from the architecture document:

```sql
-- urls table references users
user_id BIGINT REFERENCES users(id)
                            ↑
                   users must exist first!

-- click_events table references urls
url_id BIGINT REFERENCES urls(id)
                           ↑
                  urls must exist first!
```

Think of it like building a house — you can't build the second floor before the first floor exists. If you try to create `urls` before `users`, PostgreSQL will throw an error because it can't create a reference to a table that doesn't exist yet.

```
✅ Correct order:
  1. users         ← no dependencies, create first
  2. urls          ← depends on users
  3. click_events  ← depends on urls
```

---

## Question 2 — Why Double Underscore `__`

The double underscore is a **separator** that allows version numbers to contain single underscores without ambiguity:

```
V1_2__create_tables.sql
  ↑↑↑
  │││
  │└┴── double underscore separates version from description
  └──── version is "1_2" (meaning version 1.2)

V1__create_tables.sql
  ↑↑
  └┴── double underscore separates version "1" from description
```

If Flyway used a single underscore, it couldn't tell whether `V1_2_create_tables` means version `1.2` with description `create_tables`, or version `1` with description `2_create_tables`. The double underscore removes all ambiguity.

---

## 🚀 Now Let's Write `V1__create_tables.sql`

Create the file at:
```
backend/src/main/resources/db/migration/V1__create_tables.sql
```

Add this SQL:

```sql
-- =============================================
-- V1: Initial Schema
-- Creates: users, urls, click_events
-- =============================================

-- 1. users (no dependencies)
CREATE TABLE users
(
    id            BIGSERIAL PRIMARY KEY,
    email         VARCHAR(255) NOT NULL UNIQUE,
    password_hash VARCHAR(255) NOT NULL,
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT now()
);

-- 2. urls (depends on users)
CREATE TABLE urls
(
    id           BIGSERIAL PRIMARY KEY,
    short_code   VARCHAR(10)  NOT NULL UNIQUE,
    original_url TEXT         NOT NULL,
    custom_alias VARCHAR(50) UNIQUE,
    user_id      BIGINT REFERENCES users (id) ON DELETE SET NULL,
    created_at   TIMESTAMPTZ  NOT NULL DEFAULT now(),
    expires_at   TIMESTAMPTZ,
    is_active    BOOLEAN      NOT NULL DEFAULT true
);

CREATE INDEX idx_urls_short_code ON urls (short_code);

-- 3. click_events (depends on urls)
CREATE TABLE click_events
(
    id         BIGSERIAL PRIMARY KEY,
    url_id     BIGINT      NOT NULL REFERENCES urls (id) ON DELETE CASCADE,
    clicked_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    ip_address VARCHAR(45),
    user_agent TEXT,
    country    VARCHAR(100)
);

CREATE INDEX idx_click_events_url_id ON click_events (url_id);
```

---

## 🔍 Two Things To Notice Compared To The Architecture Doc

### Addition 1 — `ON DELETE SET NULL` on `urls.user_id`
```sql
user_id BIGINT REFERENCES users(id) ON DELETE SET NULL
```
If a user deletes their account, their URLs don't get deleted — `user_id` just becomes `NULL`. This is safer than cascading the delete and losing all their shortened URLs.

### Addition 2 — `ON DELETE CASCADE` on `click_events.url_id`
```sql
url_id BIGINT NOT NULL REFERENCES urls(id) ON DELETE CASCADE
```
If a URL gets deleted, all its click events are automatically deleted too. Click events without a parent URL are meaningless data — cascade deletion keeps your database clean.

---

## ✅ Expected Result After Saving

Restart Spring Boot and you should see:

```
Flyway: Migrating schema to version 1 - create tables  ✅
Flyway: Successfully applied 1 migration               ✅
```

Go ahead and save the file, restart the app, and share the new logs! 🚀

> 🔭 **You might also want to explore:**
> 1. What is the difference between `ON DELETE CASCADE`, `ON DELETE SET NULL`, and `ON DELETE RESTRICT` — when would you use each one?
> 2. What happens if you make a mistake in `V1__create_tables.sql` after it has already been applied — can you edit it, or do you need a `V2__` migration?
> 3. After the migration runs successfully, how do you verify the tables were actually created — using pgAdmin or IntelliJ's database tool?



## Prompt:
3/4/2026, 2:28:26 AM

> File: 





## Response:
3/4/2026, 2:28:45 AM



````plaintext
Thought process: Diagnosed database migration checksum conflict and solutions.

The error is a Flyway checksum mismatch. This happens because Flyway already ran an empty V1 migration (when the file didn't exist yet, it created an entry in flyway_schema_history with checksum 0), and now the actual V1__create_tables.sql has a different checksum (981147170).

The fix is to run `flyway repair` or reset the database.
````

✅ **Your question looks good!**

---

## 🔍 What This Error Means

This is a classic Flyway learning moment! The error is:

```
Migration checksum mismatch for migration version 1
-> Applied to database : 0
-> Resolved locally    : 981147170
```

Here's exactly what happened:

```
First run (no SQL file yet):
  Flyway ran V1 with empty content → stored checksum = 0 in flyway_schema_history

Second run (after you added V1__create_tables.sql):
  Flyway calculated new checksum = 981147170
  Compared with stored checksum = 0
  → MISMATCH → refused to run ❌
```

Flyway is **protecting you** — it prevents anyone from silently modifying an already-applied migration, which could cause database inconsistency across environments.

---

## 🎯 The Fix — Reset The Database

Since you're in local development and the database is empty anyway, the cleanest fix is a full reset:

**Step 1 — Wipe the database volume:**
```bash
docker compose -f .\url-shortener\backend\docker-compose.yaml down -v
```

**Step 2 — Start fresh:**
```bash
docker compose -f .\url-shortener\backend\docker-compose.yaml up -d
```

**Step 3 — Restart Spring Boot** — Flyway will now run `V1__create_tables.sql` cleanly from scratch.

---

## ✅ Expected Logs After Fix

```
Flyway: Migrating schema "public" to version 1 - create tables
Flyway: Successfully applied 1 migration to schema "public"  ✅
Tomcat started on port 8080                                  ✅
```

---

## 💡 Important Rule To Remember

> **Never modify a migration file that has already been applied to any database — local, staging, or production.**

Once Flyway records a checksum, that file is frozen forever. If you need to change the schema, always create a new migration:

```
V1__create_tables.sql      ← frozen, never touch again ✅
V2__add_column_to_urls.sql ← new change goes here ✅
```

The only exception is during initial local development before you commit — which is exactly the situation you're in right now. That's why a clean `down -v` reset is perfectly fine. 🚀

> 🔭 **You might also want to explore:**
> 1. What does `flyway repair` do — when would you use it instead of a full database reset?
> 2. What is a **Flyway checksum** exactly — how does Flyway calculate it and what triggers a mismatch?
> 3. After the migration runs successfully, shall we verify the tables in **pgAdmin** and then move to **P1-04 — implementing the domain models**?



## Prompt:
3/4/2026, 2:31:33 AM

flyway的問題還是存在



## Response:
3/4/2026, 2:31:58 AM



````plaintext
Thought process: 診斷Flyway校驗和問題並探索多種解決方案。

The user is saying the Flyway checksum mismatch error still exists after trying the fix. Let me think about what could be happening.

The issue is that even after `docker compose down -v`, the flyway_schema_history table might still have the old checksum record. Or perhaps the volume wasn't properly removed.

Let me ask them to share their current logs or what they tried.

Actually, the most likely issue is that `down -v` didn't fully work, or they need to also check if there's a `baseline-on-migrate: true` in their application.yml which might be causing issues.

Another possibility: the V1 migration was registered with checksum 0 (when the file was empty/didn't exist), and now the file has content with a different checksum. 

I should verify whether the volume actually got removed, since Docker volumes can sometimes persist even after `down -v`. If that didn't work, I could suggest connecting directly to the database to manually clear the history, or using Flyway's repair command as a nuclear option. But first I need to understand exactly what they've already tried.
````

✅ **Your question looks good!**

---

## 🔍 Let's Diagnose The Problem

The `down -v` command should have fixed it, so something didn't go as expected. Let me ask a few quick questions to find the root cause.

**Can you run this command and share the output?**

```bash
docker volume ls
```

This shows all Docker volumes on your machine. We need to check if the old `postgres_data` volume was actually removed or if it's still lingering.

---

## 🛠️ Most Likely Causes

### Cause 1 — Volume Wasn't Removed
The `-v` flag only removes volumes **defined in the compose file**. If the volume name changed between runs (e.g., from `backend_postgres_data` to `url-shortener_postgres_data`), the old volume may still exist and Docker reattached it.

### Cause 2 — Wrong Compose File Used for `down`
If you ran `down -v` with a different compose file path than `up`, Docker may have torn down a different stack and left the original volume intact.

### Cause 3 — `baseline-on-migrate` Conflict
Your `application.yml` has `baseline-on-migrate: true` which in certain states can cause Flyway to record a baseline entry with checksum `0` before your actual migration runs.

---

## ✅ Nuclear Fix — Guaranteed To Work

Run these commands one by one:

**Step 1 — Force remove everything:**
```bash
docker compose -f .\url-shortener\backend\docker-compose.yaml down -v --remove-orphans
```

**Step 2 — Manually delete the volume by name:**
```bash
# First find the exact volume name
docker volume ls

# Then delete it (replace with your actual volume name)
docker volume rm url-shortener_postgres_data
```

**Step 3 — Verify the volume is gone:**
```bash
docker volume ls
# Should NOT show postgres_data anymore
```

**Step 4 — Start fresh:**
```bash
docker compose -f .\url-shortener\backend\docker-compose.yaml up -d
```

**Step 5 — Verify PostgreSQL is healthy before starting Spring Boot:**
```bash
docker ps
# Wait until postgres_db shows "(healthy)"
```

**Step 6 — Restart Spring Boot**

---

## 🔧 Alternative Fix — Without Resetting Docker

If you prefer not to wipe the volume, connect directly to PostgreSQL and clean Flyway's history table manually:

```bash
# Connect to the running container
docker exec -it postgres_db psql -U postgres -d urlshortener

# Inside psql — delete Flyway's history so it starts fresh
DELETE FROM flyway_schema_history;

# Also drop the tables if they were partially created
DROP TABLE IF EXISTS click_events;
DROP TABLE IF EXISTS urls;
DROP TABLE IF EXISTS users;

# Exit
\q
```

Then restart Spring Boot — Flyway will treat everything as fresh. ✅

---

## 🔧 Also Remove `baseline-on-migrate` From `application.yml`

This setting is likely contributing to the problem. Since your database is brand new, you don't need it:

```yaml
flyway:
  enabled: true
  locations: classpath:db/migration
  baseline-on-migrate: true    # ← remove this line
```

`baseline-on-migrate` is only needed when you're adding Flyway to an **existing** database that already has tables. For a fresh database, it can cause exactly the checksum confusion you're seeing.

---

Share the output of `docker volume ls` and I'll tell you exactly which command to run! 🎯

> 🔭 **You might also want to explore:**
> 1. What is `baseline-on-migrate` designed for — what specific real-world scenario does it solve?
> 2. What does `--remove-orphans` do in Docker Compose — when does it become necessary?
> 3. How do you prevent this checksum issue from ever happening again in future development?



## Prompt:
3/4/2026, 2:34:35 AM

OK 已經解決了



## Response:
3/4/2026, 2:34:46 AM



````plaintext
Thought process: 已确认问题得到解决。

The user solved the Flyway issue.
````

✅ **Your question looks good!**

---

## 🎉 P1-03 Complete!

Let's update the checklist:

```
✅ P1-01 — Spring Boot initialized with Gradle Kotlin DSL
✅ P1-02 — Docker Compose running (PostgreSQL healthy)
✅ P1-03 — Flyway migration V1__create_tables.sql applied
⬜ P1-04 — Domain models: Url, User, ClickEvent     ← NEXT
⬜ P1-05 — UrlRepository interface + JPA adapter
⬜ P1-06 — Base62 encoding utility
⬜ P1-07 — UrlService
⬜ P1-08 — UrlController POST /api/urls
⬜ P1-09 — UrlController GET /{shortCode}
```

---

## 🧠 Before We Start P1-04 — Think First

P1-04 is where your **Hexagonal Architecture** structure comes to life. Before writing any Java code, we need to create the package structure.

Look at our architecture document:

```
src/main/java/com/urlshortener/backend/
├── domain/
│   ├── model/       ← Url.java, User.java, ClickEvent.java
│   └── port/        ← repository interfaces
├── application/
│   ├── service/     ← business logic
│   └── dto/         ← request/response objects
├── infrastructure/
│   ├── persistence/ ← JPA implementations
│   └── cache/       ← Redis (Phase 2)
└── interfaces/
    └── rest/        ← controllers
```

> Before I walk you through creating this structure, I have one question for you:
>
> **Why does the `domain/model/` layer have zero Spring annotations like `@Service` or `@Repository`?** What is the architectural reason for keeping it completely framework-free?

Take a guess — this is the core idea behind Hexagonal Architecture! 🎯



## Prompt:
3/4/2026, 2:49:44 AM

I don't know，請用繁體中文回覆我



## Response:
3/4/2026, 2:50:13 AM



````plaintext
Thought process: 籌劃以繁體中文解釋Spring註解缺失原因。

The user wants an explanation in Traditional Chinese about why the domain/model layer has zero Spring annotations.
````

> 💬 **Your question in English:** *"I don't know — please reply in Traditional Chinese."*

---

## 🏛️ 為什麼 `domain/model/` 層不能有 Spring 的註解？

這是 Hexagonal Architecture 最核心的概念，理解這件事之後，整個架構的設計邏輯就會豁然開朗。

---

## 🤔 先想一個問題

假設你今天把 Spring Boot 換成另一個框架，例如 Quarkus 或 Micronaut。

如果你的 `Url.java` 長這樣：

```java
// ❌ 充滿 Spring 的 domain model
@Entity                        // Spring / Hibernate 的註解
@Table(name = "urls")          // Spring / Hibernate 的註解
public class Url {

    @Id                        // Spring / Hibernate 的註解
    @GeneratedValue
    private Long id;

    @Column(name = "short_code")  // Spring / Hibernate 的註解
    private String shortCode;
}
```

這個 `Url.java` 現在**完全依賴 Spring 才能存活**。你換框架，這個檔案就必須全部重寫。

---

## 💡 Hexagonal Architecture 的核心思想

```
你的業務邏輯（Domain）是永恆的
框架和工具是會替換的
```

URL 縮短這個**商業邏輯**，跟你用什麼框架、什麼資料庫完全無關。一個 URL 有 `shortCode`、有 `originalUrl`、有 `createdAt` — 這些是**業務事實**，不是技術細節。

所以 `domain/model/` 層的原則是：

> **只描述業務概念，不依賴任何技術框架**

---

## 🗂️ 各層的職責分離

```
domain/model/          ← 純粹的業務概念，零框架依賴
  Url.java               "一個 URL 有哪些屬性？"
  User.java              純 Java，可以在任何地方執行

domain/port/           ← 定義能力的介面（Interface）
  UrlRepository.java     "我需要能儲存和查詢 URL"
                         只定義需求，不管怎麼實現

infrastructure/        ← 技術實現細節放這裡
  JpaUrlRepository.java  ← Spring + Hibernate 的 @Entity 放這裡 ✅
  RedisCacheService.java ← Redis 相關程式碼放這裡 ✅
```

---

## 🔄 實際的好處

**好處 1 — 測試超級簡單**
```java
// 測試 UrlService 的業務邏輯
// 完全不需要啟動 Spring、不需要資料庫
Url url = new Url();
url.setOriginalUrl("https://google.com");
// 直接測試，零依賴 ✅
```

**好處 2 — 換資料庫不影響業務邏輯**
```
今天用 PostgreSQL → 明天換 MongoDB
只需要換 infrastructure/ 的實作
domain/ 完全不動 ✅
```

**好處 3 — 程式碼意圖清晰**
```
看到 domain/ → 這裡是業務規則
看到 infrastructure/ → 這裡是技術細節
任何工程師一看就懂架構邊界在哪裡 ✅
```

---

## 🏗️ 所以我們的 `Url.java` 會長這樣

```java
// ✅ 純粹的 domain model — 零 Spring 依賴
package com.urlshortener.backend.domain.model;

import java.time.ZonedDateTime;

public class Url {
    private Long id;
    private String shortCode;
    private String originalUrl;
    private String customAlias;
    private Long userId;
    private ZonedDateTime createdAt;
    private ZonedDateTime expiresAt;
    private boolean isActive;

    // 業務邏輯方法
    public boolean isExpired() {
        return expiresAt != null && ZonedDateTime.now().isAfter(expiresAt);
    }
}
```

而 Spring 的 `@Entity`、`@Table`、`@Column` 這些技術細節，會放在 `infrastructure/persistence/` 層的另一個類別裡處理。

---

## 🎯 一句話總結

> **Domain 層描述「是什麼」，Infrastructure 層描述「怎麼做」。框架是工具，業務邏輯才是核心資產。**

理解了這個概念，我們就可以開始建立 package 結構，然後實作 P1-04 了！準備好了嗎？ 🚀

> 🔭 **You might also want to explore:**
> 1. 在 Hexagonal Architecture 中，`port/` 裡的 Interface 和 `infrastructure/` 裡的實作類別，是如何透過 Spring 的依賴注入（DI）自動連接在一起的？
> 2. 什麼是「貧血模型（Anemic Domain Model）」vs「充血模型（Rich Domain Model）」— 我們的 `Url.java` 應該選擇哪一種？
> 3. 現在可以開始在 IntelliJ 建立 Hexagonal package 結構，然後實作 `Url.java`、`User.java`、`ClickEvent.java` 了嗎？



## Prompt:
3/4/2026, 2:50:48 AM

I'm ready for P1-04



## Response:
3/4/2026, 2:50:58 AM



````plaintext
Thought process: Charted pathway for domain modeling implementation.

The user is ready for P1-04 - implementing domain models. Let me guide them through creating the Hexagonal package structure first, then the domain models.
````

✅ **Your question looks good!**

---

## 🏗️ Step 1 — Create The Package Structure First

Before writing any code, create these packages in IntelliJ:

```
Right-click com.urlshortener.backend
  → New → Package
```

Create each of these one by one:

```
com.urlshortener.backend.domain.model
com.urlshortener.backend.domain.port
com.urlshortener.backend.application.service
com.urlshortener.backend.application.dto
com.urlshortener.backend.infrastructure.persistence
com.urlshortener.backend.interfaces.rest
```

Your project tree should look like this after:

```
com.urlshortener.backend/
├── UrlShortenerApplication.java
├── domain/
│   ├── model/          ← empty for now
│   └── port/           ← empty for now
├── application/
│   ├── service/        ← empty for now
│   └── dto/            ← empty for now
├── infrastructure/
│   └── persistence/    ← empty for now
└── interfaces/
    └── rest/           ← empty for now
```

---

## 🧠 Step 2 — Think Before Writing Domain Models

We have three domain models to create: `Url`, `User`, `ClickEvent`.

Before I show you the code, one important question:

> We just discussed that `domain/model/` should have **zero Spring annotations**. But we're using Lombok — is `@Data` or `@Builder` from Lombok acceptable in the domain layer?

💡 Think about it this way:

```
Spring annotations (@Entity, @Column)  → tied to a framework ❌
Lombok annotations (@Data, @Builder)   → just generates boilerplate Java code
                                          Does it tie you to a framework? 🤔
```

What's your answer? Once you respond we'll write all three models together! 🎯



## Prompt:
3/4/2026, 2:52:16 AM

my answer is acceptable using Lombok in the domain layer



## Response:
3/4/2026, 2:52:40 AM



````plaintext
Thought process: Validated Lombok usage and prepared domain model implementation.

The user answered correctly. Lombok annotations are acceptable in the domain layer because they're just compile-time code generation tools, not runtime framework dependencies. Let's proceed to write the three domain models.
````

✅ **Your question looks good!**

---

## 🎯 Correct! Here's Why

Lombok annotations are processed at **compile time** and generate pure Java code. At runtime, there's zero Lombok dependency — just plain Java getters, setters, and constructors. It doesn't tie your domain to any framework. ✅

---

## 🏗️ Now Let's Write The Three Domain Models

Create each file inside `com.urlshortener.backend.domain.model/`

---

### 1️⃣ `User.java`

We create `User` first because `Url` depends on it.

```java
package com.urlshortener.backend.domain.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.ZonedDateTime;

@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class User {

    private Long id;
    private String email;
    private String passwordHash;
    private ZonedDateTime createdAt;
}
```

---

### 2️⃣ `Url.java`

Notice the business logic method `isExpired()` — this is what a **rich domain model** looks like. Business rules live in the domain, not in the service layer.

```java
package com.urlshortener.backend.domain.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.ZonedDateTime;

@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Url {

    private Long id;
    private String shortCode;
    private String originalUrl;
    private String customAlias;
    private Long userId;
    private ZonedDateTime createdAt;
    private ZonedDateTime expiresAt;

    @Builder.Default
    private boolean isActive = true;

    // ✅ Business logic belongs in the domain
    public boolean isExpired() {
        return expiresAt != null && ZonedDateTime.now().isAfter(expiresAt);
    }

    public boolean isAvailable() {
        return isActive && !isExpired();
    }
}
```

---

### 3️⃣ `ClickEvent.java`

```java
package com.urlshortener.backend.domain.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.ZonedDateTime;

@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ClickEvent {

    private Long id;
    private Long urlId;
    private ZonedDateTime clickedAt;
    private String ipAddress;
    private String userAgent;
    private String country;
}
```

---

## 🔍 Design Decisions To Notice

### Why `@Getter` only — not `@Data`?

```java
// @Data generates: getters + setters + equals + hashCode + toString
// @Getter generates: getters only

// Domain models should be as immutable as possible
// If anything can call setShortCode("hacked"), that's dangerous
// @Getter + @Builder gives you construction flexibility with read safety
```

### Why `@Builder.Default` on `isActive`?
```java
@Builder.Default
private boolean isActive = true;
```
Without `@Builder.Default`, Lombok's `@Builder` ignores field initializers — `isActive` would default to `false` instead of `true` when using the builder pattern. This annotation tells Lombok to respect the default value.

### Why `ZonedDateTime` instead of `LocalDateTime`?
```java
private ZonedDateTime createdAt;  // ✅
// vs
private ZonedDateTime createdAt;  // ❌ loses timezone info
```
Your users could be anywhere in the world. `ZonedDateTime` stores the timezone alongside the timestamp — critical for correctly displaying "created at" times per user's local timezone, and for accurate TTL expiration calculation.

---

## ✅ P1-04 Completion Checklist

```
✅ Package structure created (domain, application, infrastructure, interfaces)
✅ User.java — pure domain model, zero Spring dependencies
✅ Url.java — includes business logic: isExpired(), isAvailable()
✅ ClickEvent.java — pure domain model
```

---

## 🧠 Quick Check Before Moving To P1-05

Looking at `Url.java`, we have `isExpired()` and `isAvailable()` as business logic methods.

> Can you think of **one more** business rule that naturally belongs in `Url.java` as a method — something you'd need to check about a URL before redirecting a user?

💡 Hint: Think about what could go wrong when someone tries to access a shortened URL. We check expiry and active status — what other state could a URL be in?

Answer this, then we move straight to **P1-05 — UrlRepository interface**! 🚀

> 🔭 **You might also want to explore:**
> 1. What is the difference between a **rich domain model** and an **anemic domain model** — why do experienced architects prefer rich models?
> 2. Why is `@Builder` pattern preferred over constructors for creating domain objects — what problem does it solve when a class has many fields?
> 3. What is `ZonedDateTime` vs `OffsetDateTime` vs `Instant` — which one is truly the best choice for storing timestamps in a global application?



## Prompt:
3/4/2026, 2:58:39 AM

should I use boolean or Boolean?



## Response:
3/4/2026, 2:58:55 AM



````plaintext
Thought process: Weighed primitive versus wrapper type considerations.

The user is asking about whether to use primitive `boolean` or wrapper `Boolean` in Java for the `isActive` field in the domain model.
````

✅ **Your question looks good!**

---

Great attention to detail — this is a question that trips up many Java developers. Let me break it down clearly.

---

## ⚔️ `boolean` vs `Boolean` — The Core Difference

| | `boolean` (primitive) | `Boolean` (wrapper) |
|---|---|---|
| **Possible values** | `true` or `false` only | `true`, `false`, or **`null`** |
| **Default value** | `false` | `null` |
| **Memory** | 1 bit | Object reference (~16 bytes) |
| **Nullable** | ❌ Never null | ✅ Can be null |
| **Use in generics** | ❌ `List<boolean>` impossible | ✅ `List<Boolean>` works |

---

## 🎯 The Guiding Rule

> **Use `boolean` by default. Only use `Boolean` when `null` is a meaningful business state.**

Ask yourself: **Does `null` mean something different from `false` for this field?**

```
is_active = true    → URL is active       ✅ meaningful
is_active = false   → URL is inactive     ✅ meaningful
is_active = null    → ??? unknown state?  🤔 does this make sense?
```

For `isActive`, `null` has no meaningful business interpretation. A URL is either active or it isn't — there's no "unknown" state. Therefore `boolean` is the correct choice.

---

## 🗄️ What About The Database Column?

Your SQL migration defines:

```sql
is_active BOOLEAN NOT NULL DEFAULT true
```

The `NOT NULL` constraint means the database will never store `null` for this column — perfectly aligned with Java's primitive `boolean`.

---

## 📋 Applied To Your Domain Models

```java
// ✅ Url.java — use primitive boolean
@Builder.Default
private boolean isActive = true;      // NOT NULL in DB, no null state needed

// ✅ ClickEvent.java — use Boolean wrapper for nullable fields
private String ipAddress;             // String already nullable
private String country;               // String already nullable

// 🤔 When would you actually need Boolean wrapper?
// Example: a tri-state field like "email verified"
private Boolean emailVerified;
// null  = user hasn't been sent a verification email yet
// false = email sent but not yet verified
// true  = email verified ✅
// Here null IS meaningfully different from false!
```

---

## ✅ Final Answer For Your Project

```java
// domain/model/Url.java
@Builder.Default
private boolean isActive = true;    // ✅ primitive — NOT NULL in DB
```

Keep `boolean` as you have it. It's the right call. 🎯

---

> 🔭 **You might also want to explore:**
> 1. What is **NullPointerException (NPE)** and why does using wrapper types like `Boolean`, `Integer`, `Long` carelessly increase the risk of NPEs in your code?
> 2. When JPA maps a `boolean` primitive vs `Boolean` wrapper to a database column — is there any behavioral difference you need to be aware of?
> 3. Are we ready to move to **P1-05 — implementing the `UrlRepository` port interface**?



## Prompt:
3/4/2026, 4:10:22 AM

@Builder.Default
    @JsonProperty("is_active")
    private boolean isActive = true;

我需要指定JsonProperty("is_active")嗎?



## Response:
3/4/2026, 4:10:45 AM



````plaintext
Thought process: 評估了 JSON 屬性註解的必要性。

The user is asking whether they need to specify `@JsonProperty("is_active")` in the domain model.
````

> 💬 **Your question in English:** *"Do I need to specify `@JsonProperty("is_active")` in the domain model?"*

---

Short answer: **No — and you shouldn't put it there.** Let me explain why. 🎯

---

## 🔍 What `@JsonProperty` Does

`@JsonProperty` is a **Jackson annotation** that controls how a field is serialized to JSON:

```java
@JsonProperty("is_active")
private boolean isActive = true;

// Produces JSON:
{ "is_active": true }

// Without @JsonProperty:
{ "isActive": true }   // Java camelCase naming
```

---

## ❌ Why It Doesn't Belong In The Domain Layer

Remember our core principle — the domain layer should have **zero framework dependencies**. Jackson is a serialization framework, and `@JsonProperty` is a technical concern, not a business concern.

```java
// ❌ Wrong — domain model knows about JSON serialization
public class Url {
    @JsonProperty("is_active")    // Why does a domain object care about JSON?
    private boolean isActive;
}

// ✅ Correct — domain model is pure business concept
public class Url {
    private boolean isActive;     // Clean, no framework knowledge
}
```

Think about it this way — your `Url` domain object might be serialized to JSON today, but tomorrow it could be serialized to XML, stored in a message queue, or written to a CSV file. It shouldn't be coupled to any specific serialization format.

---

## ✅ Where JSON Concerns Actually Belong

JSON serialization is a **presentation layer concern** — it belongs in your DTOs inside `application/dto/`:

```java
// application/dto/UrlResponse.java  ← JSON concerns live HERE
@Getter
@Builder
public class UrlResponse {

    private Long id;

    @JsonProperty("short_code")
    private String shortCode;

    @JsonProperty("original_url")
    private String originalUrl;

    @JsonProperty("is_active")       // ✅ JsonProperty belongs in DTO
    private boolean isActive;

    @JsonProperty("created_at")
    private ZonedDateTime createdAt;
}
```

---

## 💡 Even Better — Configure Jackson Globally

Instead of adding `@JsonProperty` to every field, configure Jackson once in `application.yml` to automatically convert camelCase to snake_case for all responses:

```yaml
spring:
  jackson:
    property-naming-strategy: SNAKE_CASE
```

Now Jackson automatically converts:
```
isActive      → is_active      ✅
shortCode     → short_code     ✅
originalUrl   → original_url   ✅
createdAt     → created_at     ✅
```

Zero annotations needed anywhere — one config line handles everything. This is the cleaner, more maintainable approach. 🎯

---

## ✅ Your Clean `Url.java` Domain Model

```java
@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Url {

    private Long id;
    private String shortCode;
    private String originalUrl;
    private String customAlias;
    private Long userId;
    private ZonedDateTime createdAt;
    private ZonedDateTime expiresAt;

    @Builder.Default
    private boolean isActive = true;    // ✅ clean — no JSON annotations

    public boolean isExpired() {
        return expiresAt != null && ZonedDateTime.now().isAfter(expiresAt);
    }

    public boolean isAvailable() {
        return isActive && !isExpired();
    }
}
```

---

## 🗂️ Layer Responsibility Summary

```
domain/model/Url.java          → business concept only, zero annotations
application/dto/UrlResponse    → JSON shape, @JsonProperty if needed
application.yml                → global Jackson config (SNAKE_CASE)
```

Remove `@JsonProperty` from your domain model and add the Jackson config to `application.yml` instead. 🚀

> 🔭 **You might also want to explore:**
> 1. What is the **Mapper pattern** — how do you cleanly convert between a domain model (`Url`) and a DTO (`UrlResponse`) without polluting either layer?
> 2. Besides `SNAKE_CASE`, what other Jackson configurations are worth setting globally — such as handling `null` values, date formats, and unknown properties?
> 3. Are we ready to move to **P1-05 — implementing the `UrlRepository` port interface**?



## Prompt:
3/4/2026, 4:15:29 AM

I am ready for the next TODO



## Response:
3/4/2026, 4:15:37 AM



````plaintext
Thought process: Identified next development task: UrlRepository interface implementation.

The user is ready for P1-05 — UrlRepository interface + JPA adapter.
````

✅ **Your question looks good!**

---

## 🚀 P1-05 — UrlRepository Port Interface + JPA Adapter

This is where Hexagonal Architecture really comes to life. We're building **two things** that work together:

```
domain/port/UrlRepository.java          ← the "what" (interface/port)
infrastructure/persistence/             ← the "how" (JPA adapter)
```

---

## 🧠 Think First — One Question

Before writing any code, look at our redirect flow from the architecture document:

```
GET /{shortCode}
  → find URL by short code
  → check if active and not expired
  → redirect user
```

And for creating a URL:
```
POST /api/urls
  → save new URL to database
  → return the short code
```

> Based on these two flows, what methods do you think `UrlRepository` interface needs to declare?

Try to write them out in plain English first — e.g. *"find a URL by its short code"*, *"save a URL"*. Don't worry about Java syntax yet.

Once you answer, we'll translate them into the interface and then build the JPA adapter together! 🎯



## Prompt:
3/4/2026, 4:20:41 AM

package com.urlshortener.backend.domain.port;
import com.urlshortener.backend.domain.model.Url;
public class UrlRepository {
    public String save(Url url) {
        return null;
    }
    public Url findByShortUrl(String shortUrl) {
        return null;
    }
    
    public boolean validateUrl(Url url) {
        return false;
    }
}

here is my answer



## Response:
3/4/2026, 4:22:36 AM



````plaintext
Thought process: Identified architectural missteps and prepared constructive critique.

The user wrote a class instead of an interface, has some naming issues, and an unnecessary method. Let me give constructive feedback.
````

✅ **Your question looks good!**

---

## 🎯 Great Thinking! Three Things To Refine

You have the right instincts — `save` and `findBy` are exactly correct. Let me give you feedback on each issue.

---

### 🔴 Issue 1 — `class` Should Be `interface`

```java
// ❌ What you wrote
public class UrlRepository { ... }

// ✅ Should be
public interface UrlRepository { ... }
```

This is the most important fix. In Hexagonal Architecture, the **port is always an interface** — it declares *what* is needed without caring *how* it's implemented. The `class` implementation lives in `infrastructure/persistence/`, not here.

---

### 🟡 Issue 2 — Method Naming and Return Types

```java
// ❌ What you wrote
public String save(Url url)           // why return String?
public Url findByShortUrl(String shortUrl)  // "ShortUrl" vs "ShortCode"

// ✅ Should be
Url save(Url url)                          // return the saved Url with its generated id
Optional<Url> findByShortCode(String shortCode)  // Optional because it might not exist
```

Two things here — `save` should return the full `Url` object (with the database-generated `id` populated), not just a `String`. And `findByShortCode` is more precise naming — we're searching by `shortCode`, not `shortUrl`.

The `Optional<Url>` return type is critical — it forces the caller to explicitly handle the case where the URL doesn't exist, preventing NullPointerExceptions.

---

### 🔴 Issue 3 — `validateUrl` Doesn't Belong Here

```java
// ❌ Remove this
public boolean validateUrl(Url url) { ... }
```

Validation is a **business logic concern** that belongs in `UrlService`, not in the repository. The repository's only responsibility is data access — storing and retrieving data. Mixing validation here violates the Single Responsibility Principle.

---

## ✅ Correct `UrlRepository.java`

```java
package com.urlshortener.backend.domain.port;

import com.urlshortener.backend.domain.model.Url;
import java.util.Optional;
import java.util.List;

public interface UrlRepository {

    // Save a new URL or update existing — returns saved Url with id populated
    Url save(Url url);

    // Find by short code — Optional because the code might not exist
    Optional<Url> findByShortCode(String shortCode);

    // Find all URLs belonging to a specific user
    List<Url> findAllByUserId(Long userId);

    // Check if a custom alias is already taken
    boolean existsByShortCode(String shortCode);
}
```

---

## 🔍 Why Each Method Is Here

```
save()                → P1-07 UrlService needs this to create new URLs
findByShortCode()     → P1-09 redirect flow — the most critical path
findAllByUserId()     → Phase 2 user dashboard
existsByShortCode()   → custom alias validation — check before saving
```

---

## 🏗️ Now Let's Build The JPA Adapter

Create two new files in `infrastructure/persistence/`:

### File 1 — `UrlEntity.java`

This is where Spring and Hibernate annotations live — completely separate from your clean domain model:

```java
package com.urlshortener.backend.infrastructure.persistence;

import jakarta.persistence.*;
import lombok.*;
import java.time.ZonedDateTime;

@Entity
@Table(name = "urls")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UrlEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "short_code", nullable = false, unique = true, length = 10)
    private String shortCode;

    @Column(name = "original_url", nullable = false, columnDefinition = "TEXT")
    private String originalUrl;

    @Column(name = "custom_alias", unique = true, length = 50)
    private String customAlias;

    @Column(name = "user_id")
    private Long userId;

    @Column(name = "created_at", nullable = false)
    private ZonedDateTime createdAt;

    @Column(name = "expires_at")
    private ZonedDateTime expiresAt;

    @Column(name = "is_active", nullable = false)
    private boolean isActive;
}
```

---

### File 2 — `JpaUrlRepositoryAdapter.java`

This class **implements the port** from the domain layer and translates between `UrlEntity` ↔ `Url`:

```java
package com.urlshortener.backend.infrastructure.persistence;

import com.urlshortener.backend.domain.model.Url;
import com.urlshortener.backend.domain.port.UrlRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;
import java.util.List;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class JpaUrlRepositoryAdapter implements UrlRepository {

    private final SpringDataUrlRepository springDataUrlRepository;

    @Override
    public Url save(Url url) {
        UrlEntity entity = toEntity(url);
        UrlEntity saved = springDataUrlRepository.save(entity);
        return toDomain(saved);
    }

    @Override
    public Optional<Url> findByShortCode(String shortCode) {
        return springDataUrlRepository
                .findByShortCode(shortCode)
                .map(this::toDomain);
    }

    @Override
    public List<Url> findAllByUserId(Long userId) {
        return springDataUrlRepository
                .findAllByUserId(userId)
                .stream()
                .map(this::toDomain)
                .toList();
    }

    @Override
    public boolean existsByShortCode(String shortCode) {
        return springDataUrlRepository.existsByShortCode(shortCode);
    }

    // ─── Mappers ────────────────────────────────────────────

    private UrlEntity toEntity(Url url) {
        return UrlEntity.builder()
                .id(url.getId())
                .shortCode(url.getShortCode())
                .originalUrl(url.getOriginalUrl())
                .customAlias(url.getCustomAlias())
                .userId(url.getUserId())
                .createdAt(url.getCreatedAt())
                .expiresAt(url.getExpiresAt())
                .isActive(url.isActive())
                .build();
    }

    private Url toDomain(UrlEntity entity) {
        return Url.builder()
                .id(entity.getId())
                .shortCode(entity.getShortCode())
                .originalUrl(entity.getOriginalUrl())
                .customAlias(entity.getCustomAlias())
                .userId(entity.getUserId())
                .createdAt(entity.getCreatedAt())
                .expiresAt(entity.getExpiresAt())
                .isActive(entity.isActive())
                .build();
    }
}
```

---

### File 3 — `SpringDataUrlRepository.java`

The actual Spring Data JPA interface that talks to PostgreSQL:

```java
package com.urlshortener.backend.infrastructure.persistence;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface SpringDataUrlRepository extends JpaRepository<UrlEntity, Long> {

    Optional<UrlEntity> findByShortCode(String shortCode);
    List<UrlEntity> findAllByUserId(Long userId);
    boolean existsByShortCode(String shortCode);
}
```

---

## 🗂️ What You Now Have

```
domain/port/
  UrlRepository.java              ← interface (port) — zero Spring deps ✅

infrastructure/persistence/
  UrlEntity.java                  ← JPA entity with @Entity, @Table ✅
  SpringDataUrlRepository.java    ← Spring Data JPA magic ✅
  JpaUrlRepositoryAdapter.java    ← connects port to Spring Data ✅
```

---

## ✅ P1-05 Completion Checklist

```
✅ UrlRepository interface defined in domain/port/
✅ UrlEntity created in infrastructure/persistence/
✅ SpringDataUrlRepository created
✅ JpaUrlRepositoryAdapter implements UrlRepository
⬜ P1-06 — Base62 encoding utility  ← NEXT
```

Restart Spring Boot — if everything compiles cleanly with no errors, P1-05 is done! Share the logs and we'll move to **P1-06 — Base62Encoder** 🚀

> 🔭 **You might also want to explore:**
> 1. Why do we need three separate files (`UrlEntity`, `SpringDataUrlRepository`, `JpaUrlRepositoryAdapter`) instead of just one — isn't this over-engineering for a simple project?
> 2. What does `@RequiredArgsConstructor` do — how does it work together with Spring's dependency injection?
> 3. What is the **Mapper pattern** and should we eventually extract `toEntity()` and `toDomain()` into a dedicated `UrlMapper.java` class?



## Prompt:
3/4/2026, 4:43:50 AM

請用繁體中文對到目前P1-05的進度做一個整理和總結，有哪寫知識我需要記住



## Response:
3/4/2026, 4:44:38 AM



````plaintext
Thought process: 籌劃整理P1-05進度與核心知識重點。

The user wants a summary in Traditional Chinese of everything covered up to P1-05, highlighting key knowledge to remember.
````

> 💬 **Your question in English:** *"Please summarize and recap the progress up to P1-05 in Traditional Chinese, and highlight the key knowledge I need to remember."*

---

## 📋 URL Shortener 專案進度總結 — P1-01 到 P1-05

---

## ✅ 已完成的任務

```
✅ P1-01 — Spring Boot 專案初始化（Gradle Kotlin DSL）
✅ P1-02 — Docker Compose（PostgreSQL + pgAdmin）
✅ P1-03 — Flyway 第一個 Migration（V1__create_tables.sql）
✅ P1-04 — Domain Models（Url, User, ClickEvent）
✅ P1-05 — UrlRepository 介面 + JPA Adapter
```

---

## 🧠 你需要記住的核心知識

---

### 🏗️ 1. Hexagonal Architecture 的核心原則

```
domain/        → 純業務邏輯，零框架依賴
application/   → 用例（Use Case）和 DTO
infrastructure/→ 技術實作（JPA、Redis、外部 API）
interfaces/    → 對外接口（REST Controller）
```

> **記住：** Domain 層永遠不 import Spring、Hibernate、Jackson 等框架。它是你最珍貴的資產，應該能在任何框架下執行。

---

### 🔌 2. Port & Adapter 模式

```
Port（介面）    → domain/port/UrlRepository.java
                  定義「需要什麼能力」，不管怎麼實現

Adapter（實作） → infrastructure/persistence/JpaUrlRepositoryAdapter.java
                  實作 Port，使用具體技術（JPA）完成工作
```

> **記住：** 這三層結構讓你可以輕鬆替換技術，例如把 PostgreSQL 換成 MongoDB，只需要換 Adapter，Domain 完全不動。

```
SpringDataUrlRepository    ← Spring Data JPA，真正執行 SQL
JpaUrlRepositoryAdapter    ← 把 JPA Entity 轉換成 Domain Model
UrlRepository (interface)  ← Domain 只認識這個介面
```

---

### 🗄️ 3. 兩種 Model 的區別

```java
// domain/model/Url.java       ← 純業務概念
@Getter @Builder               // 只有 Lombok，零框架
public class Url { ... }

// infrastructure/persistence/UrlEntity.java  ← JPA 技術細節
@Entity @Table(name = "urls")  // Spring + Hibernate 的註解放這裡
public class UrlEntity { ... }
```

> **記住：** 永遠需要 `toEntity()` 和 `toDomain()` 兩個 Mapper 方法在 Adapter 裡做轉換。這個轉換成本是 Hexagonal Architecture 的代價，但換來的是乾淨的架構邊界。

---

### 🛫 4. Flyway Migration 的鐵律

```
✅ V1__create_tables.sql   → 已 apply，永遠不能修改
✅ V2__xxx.sql             → 新變更永遠開新檔案
❌ 修改已 apply 的檔案     → Checksum mismatch 錯誤
```

表格建立順序必須遵守外鍵依賴：
```
1. users        ← 無依賴，最先建立
2. urls         ← 依賴 users
3. click_events ← 依賴 urls
```

> **記住：** `ON DELETE SET NULL` 用在 urls.user_id（刪除用戶不刪 URL），`ON DELETE CASCADE` 用在 click_events.url_id（刪除 URL 連帶刪除點擊紀錄）。

---

### ⚙️ 5. Gradle 依賴的四種 Scope

```kotlin
implementation(...)      // 主程式用，編譯 + 執行都需要
compileOnly(...)         // 只在編譯期需要（例如 Lombok）
runtimeOnly(...)         // 只在執行期需要（例如 PostgreSQL Driver）
developmentOnly(...)     // 只在開發期需要（例如 DevTools）
testImplementation(...)  // 只在測試需要
```

---

### 🐳 6. Docker Compose 重要觀念

```yaml
POSTGRES_DB: urlshortener     # 指定初始化的資料庫名稱
POSTGRES_USER: postgres       # 必須與 application.yml 一致
POSTGRES_PASSWORD: postgres   # 必須與 application.yml 一致
```

> **記住：** 永遠不要 hardcode 密碼在 Git 裡。使用 `.env` 檔搭配 `${DB_PASSWORD}` 變數，並把 `.env` 加入 `.gitignore`。

---

### 🌿 7. Spring Boot 設定重點

```yaml
jpa:
  hibernate:
    ddl-auto: validate    # Flyway 管 Schema，Hibernate 只驗證
  open-in-view: false     # REST API 不需要，關掉省資源

flyway:
  baseline-on-migrate: false  # 全新資料庫不需要這個
```

---

### 💡 8. Java 細節要記住

```java
// boolean vs Boolean
boolean isActive = true;   // 欄位 NOT NULL → 用 primitive
Boolean emailVerified;     // null 有意義時 → 用 wrapper

// Optional 用在可能不存在的查詢結果
Optional<Url> findByShortCode(String shortCode);
// 強迫呼叫端處理「找不到」的情況，避免 NPE

// ZonedDateTime vs LocalDateTime
ZonedDateTime createdAt;   // ✅ 含時區資訊，適合全球用戶
LocalDateTime createdAt;   // ❌ 沒有時區，可能造成時間錯誤
```

---

### 📦 9. 版本選擇原則

```
SNAPSHOT  → 開發中，不穩定  ❌
M1, M2    → Milestone，未完成 ❌
RC        → Release Candidate，接近穩定但還不保證 ⚠️
3.5.11    → 正式穩定版 ✅ 永遠選這種
```

---

## 🗺️ 目前的完整專案結構

```
url-shortener/                          ← Monorepo 根目錄
├── .env                                ← 環境變數（不進 Git）
├── .env.example                        ← 範本（進 Git）
├── README.md
├── frontend/                           ← React（Phase 3）
└── backend/
    ├── docker-compose.yaml
    ├── build.gradle.kts
    └── src/main/
        ├── resources/
        │   ├── application.yml
        │   └── db/migration/
        │       └── V1__create_tables.sql
        └── java/com/urlshortener/backend/
            ├── UrlShortenerApplication.java
            ├── domain/
            │   ├── model/
            │   │   ├── Url.java          ✅
            │   │   ├── User.java         ✅
            │   │   └── ClickEvent.java   ✅
            │   └── port/
            │       └── UrlRepository.java ✅
            ├── application/
            │   ├── service/              ← P1-07
            │   └── dto/                  ← P1-07
            ├── infrastructure/
            │   └── persistence/
            │       ├── UrlEntity.java              ✅
            │       ├── SpringDataUrlRepository.java ✅
            │       └── JpaUrlRepositoryAdapter.java ✅
            └── interfaces/
                └── rest/                 ← P1-08
```

---

## 🚀 接下來的任務

```
⬜ P1-06 — Base62Encoder（短碼生成演算法）
⬜ P1-07 — UrlService（業務邏輯）
⬜ P1-08 — UrlController POST /api/urls
⬜ P1-09 — UrlController GET /{shortCode}
```

準備好繼續 **P1-06 — Base62Encoder** 了嗎？這是整個專案最有趣的演算法部分！ 🎯

> 🔭 **You might also want to explore:**
> 1. 在 `JpaUrlRepositoryAdapter` 裡的 `toEntity()` 和 `toDomain()` 轉換方法，什麼時候應該抽取成獨立的 `UrlMapper.java` 類別？
> 2. 為什麼 `SpringDataUrlRepository` 繼承 `JpaRepository<UrlEntity, Long>` 就能自動擁有 `save()`、`findById()` 等方法 — Spring Data JPA 背後做了什麼魔法？
> 3. 在開始 P1-06 之前，是否應該先為 `Url.java` 和 `UrlRepository.java` 補上 **JavaDoc 註解**，養成良好的文件習慣？



## Prompt:
3/4/2026, 4:45:54 AM

我確認一下，所以依照目前SpringDataUrlRepository的寫法，已經會自動對postgres下sql?



## Response:
3/4/2026, 4:46:19 AM



````plaintext
Thought process: 評估SpringDataUrlRepository實作是否自動執行PostgreSQL查詢。

The user is asking whether SpringDataUrlRepository will automatically execute SQL against PostgreSQL based on the current implementation.
````

> 💬 **Your question in English:** *"Let me confirm — based on the current implementation of `SpringDataUrlRepository`, will it automatically execute SQL against PostgreSQL?"*

---

**Yes, exactly right!** 🎯 This is one of Spring Data JPA's most powerful features. Let me show you exactly what's happening under the hood.

---

## 🪄 What Spring Data JPA Does Automatically

```java
public interface SpringDataUrlRepository extends JpaRepository<UrlEntity, Long> {
    Optional<UrlEntity> findByShortCode(String shortCode);
    List<UrlEntity> findAllByUserId(Long userId);
    boolean existsByShortCode(String shortCode);
}
```

You wrote **zero SQL** and **zero implementation code** — yet Spring Data JPA automatically generates and executes real SQL against your PostgreSQL at runtime.

---

## 🔍 The SQL Spring Generates For Each Method

### From `JpaRepository<UrlEntity, Long>` — inherited for free:

```java
repository.save(entity)
// INSERT INTO urls (short_code, original_url, ...) VALUES (?, ?, ...)
// or UPDATE urls SET short_code=?, ... WHERE id=?

repository.findById(1L)
// SELECT * FROM urls WHERE id = 1

repository.findAll()
// SELECT * FROM urls

repository.deleteById(1L)
// DELETE FROM urls WHERE id = 1

repository.count()
// SELECT COUNT(*) FROM urls
```

### From your custom method declarations:

```java
findByShortCode("xK92p")
// SELECT * FROM urls WHERE short_code = 'xK92p'

findAllByUserId(42L)
// SELECT * FROM urls WHERE user_id = 42

existsByShortCode("xK92p")
// SELECT COUNT(*) > 0 FROM urls WHERE short_code = 'xK92p'
```

---

## 🧠 How Spring Knows What SQL To Generate

Spring Data JPA reads your **method names** and parses them using a naming convention:

```
findBy    ShortCode
  ↑           ↑
"SELECT    column name
  *          (maps to short_code via @Column)
FROM urls
WHERE"

existsBy  ShortCode
  ↑           ↑
"SELECT    column name
COUNT(*) > 0
FROM urls
WHERE"
```

This is called **Derived Query Methods** — Spring parses the method name at startup and builds the SQL query automatically.

---

## 🔬 Want To See The Generated SQL?

Add this to your `application.yml` temporarily:

```yaml
spring:
  jpa:
    show-sql: true
    properties:
      hibernate:
        format_sql: true

logging:
  level:
    org.hibernate.SQL: DEBUG
    org.hibernate.orm.jdbc.bind: TRACE    # shows actual parameter values
```

Then when you call `findByShortCode("xK92p")`, you'll see in the logs:

```sql
SELECT
    u.id, u.short_code, u.original_url, u.user_id, ...
FROM
    urls u
WHERE
    u.short_code = ?

binding parameter (1:VARCHAR) <- [xK92p]
```

> ⚠️ Remember to set `show-sql: false` in production — logging every SQL query is expensive at scale.

---

## 🗂️ The Full Picture — How Everything Connects

```
UrlService calls:
  urlRepository.findByShortCode("xK92p")
        ↓
  UrlRepository (interface/port)
        ↓
  JpaUrlRepositoryAdapter.findByShortCode()
        ↓
  springDataUrlRepository.findByShortCode()  ← Spring generates SQL here
        ↓
  SELECT * FROM urls WHERE short_code = 'xK92p'
        ↓
  PostgreSQL executes query
        ↓
  Returns UrlEntity
        ↓
  JpaUrlRepositoryAdapter.toDomain()
        ↓
  Returns Url (domain model) back to UrlService ✅
```

---

## 💡 When Derived Queries Are Not Enough

Spring's auto-generation works perfectly for simple queries. But for complex ones — like our analytics queries with `GROUP BY` and date ranges — you write raw SQL using `@Query`:

```java
// Spring can't auto-generate this → write it manually
@Query(value = """
    SELECT DATE(clicked_at) as date, COUNT(*) as clicks
    FROM click_events
    WHERE url_id = :urlId
    GROUP BY DATE(clicked_at)
    ORDER BY date DESC
    """, nativeQuery = true)
List<ClickStatsRow> findDailyClickStats(@Param("urlId") Long urlId);
```

---

> 🔭 **You might also want to explore:**
> 1. 什麼是 Spring Data JPA 的 **JPQL（Java Persistence Query Language）** — 它和原生 SQL 有什麼差別，什麼時候該用哪一個？
> 2. Spring Data JPA 的 Derived Query 命名規則支援哪些關鍵字 — 例如 `findBy`、`countBy`、`deleteBy`、`findTop3By` 各代表什麼 SQL？
> 3. 準備好繼續 **P1-06 — Base62Encoder** 了嗎？這是整個專案最有趣的演算法！ 🚀



## Prompt:
3/4/2026, 4:50:00 AM

I want to know why JPA can't auto-generate the example you gave



## Response:
3/4/2026, 4:50:28 AM



````plaintext
Thought process: Examined limitations of JPA's query generation capabilities.

The user wants to understand why JPA can't auto-generate complex queries like the GROUP BY analytics example.
````

✅ **Your question looks good!**

---

## 🔍 Why JPA Can't Auto-Generate Complex Queries

Let's compare what JPA's Derived Query system can and cannot handle.

---

## 🤖 What Derived Queries Actually Do

Spring reads your method name and maps it to a simple formula:

```
findBy[Field][Condition]
  ↓
SELECT * FROM [table] WHERE [column] = ?
```

It works by matching **method name keywords** to **SQL clauses** — one to one:

```java
findByShortCode()        → WHERE short_code = ?
findByUserId()           → WHERE user_id = ?
findByIsActiveTrue()     → WHERE is_active = true
findByExpiresAtBefore()  → WHERE expires_at < ?
```

---

## 🚧 The Fundamental Limitations

Now look at the complex query:

```sql
SELECT DATE(clicked_at) as date, COUNT(*) as clicks
FROM click_events
WHERE url_id = :urlId
GROUP BY DATE(clicked_at)
ORDER BY date DESC
```

This query contains **four things** that Derived Queries simply cannot express:

---

### ❌ Limitation 1 — Custom SELECT Columns

```sql
SELECT DATE(clicked_at) as date, COUNT(*) as clicks
       ↑                              ↑
  SQL function on a column        Aggregation
```

Derived Queries always generate `SELECT *` — the entire entity. They have no way to express:
- Calling SQL functions like `DATE()`, `YEAR()`, `UPPER()`
- Selecting specific computed columns
- Renaming columns with `AS`

---

### ❌ Limitation 2 — `GROUP BY`

```sql
GROUP BY DATE(clicked_at)
```

`GROUP BY` is an **aggregation concept** — it collapses multiple rows into one summary row. Derived Query naming convention has zero keywords that map to `GROUP BY`. There's simply no way to express:

```java
// This is NOT valid — there's no "GroupBy" keyword in Derived Queries
findAndGroupByDateOfClickedAt()  ← impossible ❌
```

---

### ❌ Limitation 3 — Aggregate Functions

```sql
COUNT(*) as clicks
```

Derived Queries cannot produce `COUNT(*)`, `SUM()`, `AVG()`, `MAX()`, `MIN()` as **columns in a result set**. The only aggregate Spring Data supports natively is `countBy` — but that returns a single `long`, not a column inside a multi-row result:

```java
// This works — returns a single number
long countByUrlId(Long urlId);      → SELECT COUNT(*) FROM ... WHERE url_id = ?

// This does NOT work — you can't get COUNT as a column per group
// alongside other columns in a multi-row result
```

---

### ❌ Limitation 4 — Return Type Mapping

Even if Spring could generate the SQL, what would the result map to? Your query returns:

```sql
date     | clicks
---------|-------
2026-03-01 | 142
2026-03-02 | 89
2026-03-03 | 203
```

This doesn't map to any single `@Entity` class. Derived Queries always return entity objects (`UrlEntity`, `ClickEventEntity`). They can't return **custom projections** or **aggregated result shapes**.

---

## 🗺️ Visual Summary — What Each Approach Handles

```
Simple lookup:
  findByShortCode()
  ──────────────────────────────────────────
  SELECT * FROM urls WHERE short_code = ?
  ✅ Derived Query handles this perfectly

Complex analytics:
  findDailyClickStats()
  ──────────────────────────────────────────
  SELECT DATE(clicked_at), COUNT(*)
  FROM click_events
  WHERE url_id = ?
  GROUP BY DATE(clicked_at)
  ORDER BY date DESC
  ❌ Four things Derived Query can't express:
     1. Custom SELECT columns
     2. SQL functions (DATE())
     3. GROUP BY
     4. Custom return type mapping
  → Must use @Query with native SQL ✅
```

---

## 💡 The General Rule To Remember

> **Derived Queries = filtering rows from one entity. The moment you need to transform, aggregate, or reshape data across rows — write the SQL yourself with `@Query`.**

```java
// ✅ Derived Query is perfect for:
findByShortCode()               // filter one entity by field
findAllByUserId()               // filter multiple entities by field
existsByShortCode()             // check existence

// ✅ @Query is needed for:
GROUP BY, COUNT, SUM, AVG       // aggregations
DATE(), YEAR(), EXTRACT()       // SQL functions on columns
JOIN across multiple tables     // complex relationships
Custom result shapes            // not mapping to a single entity
```

---

> 🔭 **You might also want to explore:**
> 1. 什麼是 **Spring Data JPA Projection** — 當你只需要 entity 的部分欄位時，如何避免 `SELECT *` 造成的效能浪費？
> 2. `@Query` 裡的 **JPQL** 和 **nativeQuery = true** 有什麼差別 — 什麼情況下你應該選擇其中一個？
> 3. 準備好繼續 **P1-06 — Base62Encoder** 了嗎？ 🚀





---
Powered by [Claude Exporter](https://www.ai-chat-exporter.net)
