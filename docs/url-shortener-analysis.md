# 🏗️ URL Shortener Service — Architecture Analysis Report & TODO

> **Tech Stack:** Java 21 + Spring Boot 3.x  
> **Role:** Backend Architect / Engineer  
> **Document Version:** v1.0  
> **Status:** Planning Phase

---

## 📌 1. Project Overview

The URL Shortener Service is a backend system that accepts long URLs and returns a short, unique alias. When a user
accesses the short URL, the system redirects them to the original URL. The system must be highly available, low-latency,
and scalable.

**Core Business Goals:**

- Shorten any valid URL into a compact alias (e.g., `https://short.ly/xK92p`)
- Redirect users from the alias to the original URL with minimal latency
- Track click analytics per shortened URL
- Support user accounts for managing personal links

---

## 🎯 2. Functional Requirements

| #  | Feature                                           | Priority        |
|----|---------------------------------------------------|-----------------|
| F1 | Shorten a long URL and return a unique short code | 🔴 Must Have    |
| F2 | Redirect short URL → original URL                 | 🔴 Must Have    |
| F3 | Custom alias support (user-defined short code)    | 🟡 Should Have  |
| F4 | URL expiration (TTL per link)                     | 🟡 Should Have  |
| F5 | Click count tracking                              | 🟡 Should Have  |
| F6 | User registration & login (JWT)                   | 🟡 Should Have  |
| F7 | User dashboard (manage own links)                 | 🟢 Nice to Have |
| F8 | Geo & device analytics per click                  | 🟢 Nice to Have |
| F9 | QR code generation per short URL                  | 🟢 Nice to Have |

---

## ⚙️ 3. Non-Functional Requirements

| Attribute         | Target                                              |
|-------------------|-----------------------------------------------------|
| **Latency**       | Redirect p99 < 50ms                                 |
| **Availability**  | 99.9% uptime                                        |
| **Scalability**   | Support 10,000 redirects/sec (horizontal scale)     |
| **Security**      | Rate limiting, JWT auth, input validation           |
| **Observability** | Structured logging, health checks, metrics endpoint |

---

## 🗂️ 4. System Architecture

### 4.1 High-Level Architecture Diagram

```
Client
  │
  ▼
[API Gateway / Nginx]         ← Rate Limiting, SSL Termination
  │
  ▼
[Spring Boot Application]
  ├── URL Controller           ← POST /api/urls, GET /{shortCode}
  ├── Auth Controller          ← POST /auth/register, /auth/login
  ├── Analytics Controller     ← GET /api/urls/{code}/stats
  │
  ├── URL Service              ← Business logic, short code generation
  ├── Auth Service             ← JWT issuance & validation
  ├── Analytics Service        ← Click event recording
  │
  ├── Cache Layer (Redis)      ← shortCode → originalUrl (hot data)
  ├── DB Layer (PostgreSQL)    ← Source of truth for all data
  └── Async Queue (optional)  ← Click event processing (Phase 3)
```

### 4.2 Short Code Generation Strategy

The system uses **Base62 Encoding** over a database auto-incremented ID.

```
Characters: [a-z A-Z 0-9] = 62 characters
6-character code → 62^6 ≈ 56 billion unique URLs
```

**Algorithm Flow:**

1. User submits a long URL
2. System inserts the URL into DB → gets auto-incremented `id`
3. Encode `id` using Base62 → produces the short code
4. Store the mapping; return the short code to the user

This avoids hash collision entirely and guarantees uniqueness.

### 4.3 Redirect Flow (Critical Path)

```
GET /{shortCode}
  │
  ├── Check Redis Cache
  │     ├── HIT  → Return 301/302 redirect immediately ✅
  │     └── MISS → Query PostgreSQL
  │                   ├── Found  → Write to Redis → Return redirect ✅
  │                   └── Not Found → Return 404 ❌
```

**Cache Strategy:** Write-on-read (lazy loading). TTL aligned with URL expiration.

---

## 🗄️ 5. Database Design

### Table: `urls`

```sql
CREATE TABLE urls
(
    id           BIGSERIAL PRIMARY KEY,
    short_code   VARCHAR(10) NOT NULL UNIQUE,
    original_url TEXT        NOT NULL,
    custom_alias VARCHAR(50) UNIQUE,
    user_id      BIGINT REFERENCES users (id),
    created_at   TIMESTAMPTZ NOT NULL DEFAULT now(),
    expires_at   TIMESTAMPTZ,
    is_active    BOOLEAN     NOT NULL DEFAULT true
);

CREATE INDEX idx_urls_short_code ON urls (short_code);
```

### Table: `users`

```sql
CREATE TABLE users
(
    id            BIGSERIAL PRIMARY KEY,
    email         VARCHAR(255) NOT NULL UNIQUE,
    password_hash VARCHAR(255) NOT NULL,
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT now()
);
```

### Table: `click_events`

```sql
CREATE TABLE click_events
(
    id         BIGSERIAL PRIMARY KEY,
    url_id     BIGINT      NOT NULL REFERENCES urls (id),
    clicked_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    ip_address VARCHAR(45),
    user_agent TEXT,
    country    VARCHAR(100)
);

CREATE INDEX idx_click_events_url_id ON click_events (url_id);
```

---

## 📦 6. Project Structure (Hexagonal-Inspired)

```
src/main/java/com/urlshortener/
├── domain/
│   ├── model/          ← Url.java, User.java, ClickEvent.java
│   └── port/           ← UrlRepository.java (interface), UserRepository.java
│
├── application/
│   ├── service/        ← UrlService.java, AuthService.java, AnalyticsService.java
│   └── dto/            ← CreateUrlRequest.java, UrlResponse.java, UserLoginRequest.java
│
├── infrastructure/
│   ├── persistence/    ← JpaUrlRepository.java, JpaUserRepository.java
│   ├── cache/          ← RedisCacheService.java
│   └── security/       ← JwtTokenProvider.java, SecurityConfig.java
│
└── interfaces/
    └── rest/           ← UrlController.java, AuthController.java, AnalyticsController.java
```

---

## 🔒 7. Security Design

- **Authentication:** JWT (Access Token 15min + Refresh Token 7 days)
- **Password Hashing:** BCrypt (strength = 12)
- **Rate Limiting:** Bucket4j — 10 requests/min per IP for URL creation
- **Input Validation:** Bean Validation (`@NotNull`, `@URL`, `@Size`) on all DTOs
- **CORS:** Configured explicitly per allowed origins
- **URL Sanitization:** Reject `javascript:`, `data:`, and other dangerous schemes

---

## 🧰 8. Tech Stack Summary

| Layer      | Technology                         | Purpose                  |
|------------|------------------------------------|--------------------------|
| Language   | Java 21 (Virtual Threads)          | Core runtime             |
| Framework  | Spring Boot 3.x                    | Web, DI, Security        |
| ORM        | Spring Data JPA + Hibernate        | Database access          |
| Database   | PostgreSQL 16                      | Persistent storage       |
| Cache      | Redis 7                            | Fast URL lookup          |
| Auth       | Spring Security + JJWT             | JWT-based auth           |
| Rate Limit | Bucket4j                           | API abuse prevention     |
| Migration  | Flyway                             | DB schema versioning     |
| Build      | Gradle (Kotlin DSL)                | Dependency management    |
| Container  | Docker + Docker Compose            | Local dev environment    |
| Testing    | JUnit 5 + Mockito + Testcontainers | Unit & integration tests |
| Docs       | SpringDoc OpenAPI (Swagger UI)     | API documentation        |

---

## ✅ 9. TODO List (Phased Execution)

### 🟥 Phase 1 — Foundation (Week 1–2)

- [x] **P1-01** Initialize Spring Boot project with Gradle, configure dependencies
- [x] **P1-02** Set up Docker Compose (PostgreSQL + Redis + App)
- [x] **P1-03** Configure Flyway and write initial migration scripts (`V1__create_tables.sql`)
- [ ] **P1-04** Implement domain models: `Url`, `User`, `ClickEvent`
- [ ] **P1-05** Implement `UrlRepository` interface + JPA adapter
- [ ] **P1-06** Implement Base62 encoding utility (`Base62Encoder.java`)
- [ ] **P1-07** Implement `UrlService` — create short URL logic
- [ ] **P1-08** Implement `UrlController` — `POST /api/urls`
- [ ] **P1-09** Implement `UrlController` — `GET /{shortCode}` (redirect, no cache yet)
- [ ] **P1-10** Write unit tests for Base62 encoder and UrlService
- [ ] **P1-11** Test full create + redirect flow manually via Postman

### 🟧 Phase 2 — Auth, Cache & Rate Limiting (Week 3–4)

- [ ] **P2-01** Implement `UserService` — register & login
- [ ] **P2-02** Implement `AuthController` — `POST /auth/register`, `POST /auth/login`
- [ ] **P2-03** Configure Spring Security — public vs protected routes
- [ ] **P2-04** Implement `JwtTokenProvider` — issue & validate tokens
- [ ] **P2-05** Link URL creation to authenticated user (`user_id`)
- [ ] **P2-06** Implement `RedisCacheService` — write-on-read caching for redirects
- [ ] **P2-07** Integrate Bucket4j rate limiter on `POST /api/urls`
- [ ] **P2-08** Implement URL expiration check in redirect flow
- [ ] **P2-09** Implement custom alias support in URL creation
- [ ] **P2-10** Write integration tests using Testcontainers (PostgreSQL + Redis)

### 🟨 Phase 3 — Analytics & Observability (Week 5)

- [ ] **P3-01** Implement `ClickEvent` recording on each redirect (async with `@Async`)
- [ ] **P3-02** Implement `AnalyticsService` — aggregate click stats per URL
- [ ] **P3-03** Implement `AnalyticsController` — `GET /api/urls/{code}/stats`
- [ ] **P3-04** Add structured JSON logging with Logback + MDC (requestId, userId)
- [ ] **P3-05** Expose `/actuator/health` and `/actuator/metrics` endpoints
- [ ] **P3-06** Integrate SpringDoc OpenAPI → Swagger UI at `/swagger-ui.html`

### 🟩 Phase 4 — Polish & Production-Ready (Week 6)

- [ ] **P4-01** Write `Dockerfile` (multi-stage build, JRE 21 slim base)
- [ ] **P4-02** Finalize `docker-compose.yml` with health checks and env config
- [ ] **P4-03** Add global exception handler (`@RestControllerAdvice`) with RFC 7807 format
- [ ] **P4-04** Implement soft-delete for URLs (`is_active = false`)
- [ ] **P4-05** Write README: architecture overview, setup guide, API reference
- [ ] **P4-06** Deploy to a cloud VM (AWS EC2 or GCP Compute Engine) — stretch goal

---

## 📊 10. Success Metrics (Definition of Done)

| Metric                                           | Target |
|--------------------------------------------------|--------|
| All Phase 1–3 TODOs completed                    | ✅      |
| Unit test coverage > 80%                         | ✅      |
| Integration tests pass with Testcontainers       | ✅      |
| Swagger UI documents all endpoints               | ✅      |
| Redirect latency < 50ms (Redis HIT) locally      | ✅      |
| Docker Compose boots entire stack in one command | ✅      |

---

*Document maintained by the engineer. Update version number on each architectural decision change.*