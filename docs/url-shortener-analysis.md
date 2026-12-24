# 🏗️ URL Shortener Service — Architecture Analysis Report & TODO

> **Tech Stack:** Java 21 + Spring Boot 3.x
> **Role:** Backend Architect / Engineer
> **Document Version:** v1.5 — added Phase 4.5 Hardening Sprint and B-21/B-22 after the 2026-11-09 phase review (`docs/code-review-2026-11-09.md`). v1.4 — added Phase 3.6 Follow-ups after the 2026-10-27 phase review (`docs/code-review-2026-10-27.md`). v1.3 — added Phase 3.5 Hardening Sprint after the 2026-10-16 phase review (`docs/code-review-2026-10-16.md`). v1.2 — added B-07 OAuth 2.0 social-login elective, learner-requested (2026-07-12). v1.1 — added Phase 2.5 Hardening Sprint + Backlog after the 2026-07-08 code review (`docs/code-review-2026-07-08.md`)
> **Status:** Phase 1–4 and Phase 3.6 complete, live at `https://url.sanzero.me`; Phase 4.5 (six follow-ups from the 2026-11-09 review) is next, before further Backlog electives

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

- **Authentication:** JWT access token, 15 min; opaque refresh token, 7 days from login, rotated on every use — a reused one revokes that login, and logout revokes it (B-01)
- **Password Hashing:** BCrypt (strength = 12)
- **Rate Limiting:** Bucket4j, per IP, in memory (single instance; Redis-backed is B-02) — URL creation: burst 10, then 1 per 6 s; login: burst 5, then 1 per min; register: burst 30, then 1 per 10 min
- **Input Validation:** Bean Validation on the request DTOs (`@NotBlank`, `@Email`, `@Size`, `@Pattern`, `@Future`) plus custom constraints `@SafeUrl`, `@BcryptPassword`, `@MinCodePoints`
- **CORS:** Not configured — there is no browser frontend yet (`frontend/` is empty). When one exists, add an explicit allow-list of origins (never `*` together with credentials)
- **URL Sanitization:** `@SafeUrl` allows only `http`/`https` (an allowlist, so `javascript:`, `data:` and every other scheme are rejected). Destinations are not screened for malicious sites — out of scope; see B-11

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
- [x] **P1-04** Implement domain models: `Url`, `User`, `ClickEvent`
- [x] **P1-05** Implement `UrlRepository` interface + JPA adapter
- [x] **P1-06** Implement Base62 encoding utility (`Base62Encoder.java`)
- [x] **P1-07** Implement `UrlService` — create short URL logic
- [x] **P1-08** Implement `UrlController` — `POST /api/urls`
- [x] **P1-09** Implement `UrlController` — `GET /{shortCode}` (redirect, no cache yet)
- [x] **P1-10** Write unit tests for Base62 encoder and UrlService
- [x] **P1-11** Test full create + redirect flow manually via Postman

### 🟧 Phase 2 — Auth, Cache & Rate Limiting (Week 3–4)

- [x] **P2-01** Implement `UserService` — register & login
- [x] **P2-02** Implement `AuthController` — `POST /auth/register`, `POST /auth/login`
- [x] **P2-03** Configure Spring Security — public vs protected routes
- [x] **P2-04** Implement `JwtTokenProvider` — issue & validate tokens
- [x] **P2-05** Link URL creation to authenticated user (`user_id`)
- [x] **P2-06** Implement `RedisCacheService` — write-on-read caching for redirects
- [x] **P2-07** Integrate Bucket4j rate limiter on `POST /api/urls`
- [x] **P2-08** Implement URL expiration check in redirect flow
- [x] **P2-09** Implement custom alias support in URL creation
- [x] **P2-10** Write integration tests using Testcontainers (PostgreSQL + Redis)

### 🟦 Phase 2.5 — Hardening Sprint (2026-07-08 Code Review Follow-up)

> Findings, teaching angles, and acceptance criteria: `docs/code-review-2026-07-08.md` (§F1–F7).
> Do these BEFORE Phase 3 — P2.5-01 removes a security hole that P3-03's stats endpoint would expose.

- [x] **P2.5-01** Move redirect to root path (`GET /{shortCode}`); restrict `/api/urls/**` to authenticated — review §F1
- [x] **P2.5-02** Fix `application.yaml`: `logging` nested under `spring:` is silently ignored; switch off `show-sql`, log SQL via logger — review §F2
- [x] **P2.5-03** Harden `RateLimitFilter`: `getRemoteAddr()`, exact path match, resolve double filter registration — review §F3
- [x] **P2.5-04** URL scheme allowlist (http/https only) + validation-boundary lesson + quick-fix batch — review §F4
- [x] **P2.5-05** Flyway `V2`: drop redundant `idx_urls_short_code` (UNIQUE already creates an index; migrations are append-only) — review §F5
- [x] **P2.5-06** Repo hygiene: line-ending normalization (`.gitattributes` + renormalize), untrack `bash.exe.stackdump`, wire docker-compose to `.env` — review §F6
- [x] **P2.5-07** CI: GitHub Actions running `./gradlew test` on push/PR (Testcontainers works natively on GHA); add an **ArchUnit** rule pinning the P2.5-03 invariant — no `@Component` on classes under `infrastructure.security` extending `OncePerRequestFilter` (nothing else guards it today; re-adding the annotation would silently restore the double registration) — review §F7

### 🟨 Phase 3 — Analytics & Observability (Week 5)

- [x] **P3-01** Implement `ClickEvent` recording on each redirect (async with `@Async`)
- [x] **P3-02** Implement `AnalyticsService` — aggregate click stats per URL
- [x] **P3-03** Implement `AnalyticsController` — `GET /api/urls/{code}/stats`
- [x] **P3-04** Add structured JSON logging with Logback + MDC (requestId, userId)
- [x] **P3-05** Expose `/actuator/health` and `/actuator/metrics` endpoints
- [x] **P3-06** Integrate SpringDoc OpenAPI → Swagger UI at `/swagger-ui.html`

### 🟪 Phase 3.5 — Hardening Sprint (2026-10-16 Phase Review Follow-up)

> Findings, teaching angles, and acceptance criteria: `docs/code-review-2026-10-16.md` (§F1–F8; §F9 is attached to P4-04).
> P3.5-01 and P3.5-02 come BEFORE P4-02 — P4-02 puts the app into compose, the first place a missing `JWT_SECRET` would go unnoticed. The rest may interleave with Phase 4.

- [x] **P3.5-01** Generated short codes never collide with existing aliases — today `UrlService` checks alias→short_code at alias creation only, so the sequence later hands an alias (e.g. `go` = Base62(386)) to a stranger and lookup order silently redirects the alias to the stranger's URL; red test first, pick a namespace guarantee, check existing rows, correct the P2-09 note §6 claim — review §F1
- [x] **P3.5-02** Remove the committed `JWT_SECRET` fallback: startup must fail without it; add `JWT_SECRET` to `.env.example`; give tests their own value (CI has no `.env`); explicit UTF-8 for the key bytes — review §F2
- [x] **P3.5-03** Rate-limit `POST /api/auth/login` and `/register` with buckets separate from `POST /api/urls` (BCrypt-12 ≈ 267 ms CPU per attempt → brute force + CPU amplification); record a decision on login timing enumeration — review §F3
- [x] **P3.5-04** `UserService.register`: catch `DataIntegrityViolationException` → `DuplicateEmailException` (concurrent duplicate registration is a 500 today); decide on email case-insensitivity — review §F4
- [x] **P3.5-05** `V4` migration (`V3` was taken by P3.5-04): composite index `(url_id, clicked_at)` on `click_events`; before/after `EXPLAIN (ANALYZE, BUFFERS)` on seeded data in the learning note; pin the index with a test — review §F5
- [x] **P3.5-06** CI runs `./gradlew check` (coverage gate + `spotlessCheck` are not enforced in CI today); keep the job name `test` (required check) — review §F6
- [x] **P3.5-07** Unit tests under Mockito strict stubs (`MockitoExtension`); resolve every stale stub it surfaces — review §F7
- [x] **P3.5-08** `RedisCacheService.set`: < 1 s of remaining lifetime truncates to `EX 0` → Redis error → redirect 500; read the clock once, decide the sub-second policy, make time controllable in tests — review §F8

### 🟪 Phase 3.6 — Follow-ups (2026-10-27 Phase Review)

> Findings, teaching angles, and acceptance criteria: `docs/code-review-2026-10-27.md` (§F1–F3). All three are the same families Phase 3.5 just taught (length units, rounding direction, fail-fast config).
> Suggested order: P3.6-01 → P3.6-04 → P3.6-05 (same register endpoint; 05 needs 04) → P3.6-03 (before P4-02, which moves config into the environment) → P3.6-02 (any time). P3.6-04/05 were found during the P3.6-01 session; P3.6-06 (after 05, same password path) during the P3.6-05 session.

- [x] **P3.6-01** Register: a password over 72 UTF-8 bytes passes `@Size(max = 72)` (it counts chars) and makes BCrypt throw → 500 (25 Chinese characters = 75 bytes); reject it as 400 at validation with a clear message, keep 72 bytes accepted — review §F1
- [x] **P3.6-02** `RateLimitFilter` `Retry-After` floors nanoseconds to seconds → `0` in the last second and 1 s short otherwise; round up, never below 1, test the conversion boundaries — review §F2
- [x] **P3.6-03** Validate the cache TTL at startup: `cache.ttl-hours: 0` boots fine, then every cache miss for a non-expiring URL sends `EX 0` → 500 (P3.5-08's guard covers only the expiring branch); move to a validated `@ConfigurationProperties` (`Duration`, min 1 s) — review §F3
- [x] **P3.6-04** Two constraint violations on one field (register password `""` or `"   "`: `@NotBlank` + `@Size(min = 8)`) make `GlobalExceptionHandler.extractFieldErrors` throw `Duplicate key` (`Collectors.toMap` without a merge function) → the handler itself fails → error dispatch to `/error` (not permitted) → **401 with an empty body**; return 400 with the field's messages, choose the `fields` shape deliberately (public error contract), test over real HTTP (MockMvc does no error dispatch and shows 400) — found in the P3.6-01 session 2026-10-27, details in `PROJECT-NOTES.md`
- [x] **P3.6-05** Password minimum length counts UTF-16 `char`s (`@Size(min = 8)`), so characters outside the BMP count twice: `"😀".repeat(7)` (`length()` 14) and the family emoji 👨‍👩‍👧 (1 visible symbol, 5 code points, `length()` 8) both register; NIST SP 800-63B §5.1.1.2 counts each Unicode code point as one character. Replace `@Size(min = 8)` with a separate policy constraint that counts code points (e.g. `@MinCodePoints(8)`) — not inside `@BcryptPassword` (technical limit vs policy); do it after P3.6-04 (`""` would trip `@NotBlank` and the new constraint together) — decided in the P3.6-01 session 2026-10-27
- [x] **P3.6-06** Normalize passwords (NFKC) before validating and hashing: BCrypt hashes bytes, so one visible password in two encodings hashes differently and login fails with 401 — NFC `café` (4 code points, 5 bytes) vs NFD `cafe` + U+0301 (5, 6), full-width `１２３４５６７８` (24 bytes) vs `12345678` (8); NIST SP 800-63B §5.1.1.2 SHOULD apply NFKC or NFKD before hashing. Register and login go through one helper; both rules (`@BcryptPassword` 72 bytes, `@MinCodePoints(8)`) must check the **normalized** string, because NFKC can grow it: `"ﷺ".repeat(8)` is 8 code points / 24 bytes raw (passes both raw checks), 264 bytes after NFKC → BCrypt throws → 500 (P3.6-01 regression) — and shrink it: `"é".repeat(4)` is 8 code points raw, 4 after NFKC → silently passes the policy. (Corrected in the P3.6-06 session: the earlier example `"ﷺ".repeat(4)` has only 4 code points and is already rejected by `@MinCodePoints(8)`.) Design question: where to normalize so validation sees exactly what BCrypt gets. Do it before real users exist — later, existing hashes were computed on raw bytes and login needs a fallback (try normalized, then raw, rehash on success) — decided in the P3.6-05 session 2026-10-29

### 🟩 Phase 4 — Polish & Production-Ready (Week 6)

- [x] **P4-01** Write `Dockerfile` (multi-stage build, JRE 21 slim base)
- [x] **P4-02** Finalize `docker-compose.yml` with health checks and env config
- [x] **P4-03** Add global exception handler (`@RestControllerAdvice`) with RFC 7807 format — also unify the **filter-layer** error path (`AuthenticationEntryPoint` / `AccessDeniedHandler`), which `@RestControllerAdvice` cannot reach; move `ErrorResponse` out of `interfaces.rest` so `infrastructure.security` can share it without an inverted dependency (found 2026-08-12 during P2.5-01); **fix the `@ExceptionHandler(Exception.class)` catch-all that flattens Spring MVC framework exceptions to 500** — `NoResourceFoundException` (404), `HttpRequestMethodNotSupportedException` (405), `HttpMediaTypeNotSupportedException` (415), `MissingServletRequestParameterException` (400) all currently return 500; extend `ResponseEntityExceptionHandler` or honour `ErrorResponse.getStatusCode()` in the catch-all (found 2026-08-22 during P2.5-03 review)
- [x] **P4-04** Implement soft-delete for URLs (`is_active = false`) — first, pay the design debt in review 2026-10-16 §F9: `UrlService.findByShortCode` returns a half-empty `Url` on cache hit (`userId` null, `isActive` always true) → rename to `resolveForRedirect` + dedicated `RedirectTarget` record, introduce a cache port so `UrlService` stops importing `RedisCacheService`, add the ArchUnit rule; evict the cache on deactivation
- [x] **P4-05** Write README: architecture overview, setup guide, API reference
- [x] **P4-06** Deploy to a cloud VM (AWS EC2 or GCP Compute Engine) — stretch goal

### 🟫 Phase 4.5 — Hardening Sprint (2026-11-09 Phase Review Follow-up)

> Findings, teaching angles, and acceptance criteria: `docs/code-review-2026-11-09.md` (§F1–F6). F1–F3 only exist on the public internet (IPv6 clients, attacker-sized headers, arbitrarily long URLs); F4 is who updates the service once it is live; F5 is the second instance of B-18's class (documented commands never executed).
> Suggested order: P4.5-01 → P4.5-02 (same "cost of an unauthenticated request" family) → P4.5-04 (cheapest; before the next deploy) → P4.5-03 → P4.5-05 → P4.5-06.

- [x] **P4.5-01** Per-IP rate limiting is per-address, so an IPv6 client with a /64 gets a fresh bucket for every source address: unlimited BCrypt logins on the 2-vCPU burstable VM, and anonymous requests (the limiter runs before authorization — 10 × 401 then 429, tested locally) grow the never-evicted bucket map. Key buckets by /64 for IPv6 and /32 for IPv4 (IPv4-mapped counts as IPv4; parse without DNS); bound the map or record why it waits for B-02 — review §F1
- [x] **P4.5-02** The public redirect writes one `click_events` row per request with the `User-Agent` as sent — 8000 bytes stored verbatim (tested locally; nginx caps it at ~8 KB) — and is not rate-limited: ~1.9 M requests fill the VM's free disk, every row goes through WAL, R2 and the vault copies, and a full queue holds ~400 MB instead of the "~25 MB" in `application.yaml`. Truncate at capture on the request thread, decide whether UA/IP are stored at all (nothing reads them), decide the redirect's abuse stance — review §F2
- [x] **P4.5-03** `originalUrl` has no length limit: ~4.5 KB → created 201, redirect 502 behind nginx (`upstream sent too big header`); ~9 KB → 500 from Tomcat (`HeadersTooLargeException`); clicks are recorded even for those failures. Spring writes `Location` with `toASCIIString()`, so one CJK character costs 9 header bytes. Choose a limit, measure the encoded form, 400 at validation — review §F3
- [x] **P4.5-04** Spring Boot 3.5.11 in production: 3.5 OSS support ended 2026-06-30, last OSS patch 3.5.16 (2026-06-25). Upgrade to 3.5.16 and deploy; add Dependabot for `gradle` (`/backend`), `docker` (`/backend`) and `github-actions`; decide on SHA-pinned actions and tag vs digest on the VM. The Boot 4 migration is B-21 — review §F4
- [x] **P4.5-05** README main flow fails at step 2 (both languages): alias `docs` is in `RESERVED` → 400 `/problems/invalid-alias`, then 404s. Fix the example and turn the flow into an executable smoke script that fails on a wrong status; decide who runs it (CI compose job or deploy checklist) — review §F5
- [x] **P4.5-06** `jwt.expiration: 900000` is a unitless millisecond `@Value Long` with no lower bound: `JWT_EXPIRATION=15` (meant as minutes), `0` or negative all boot, then every request after login is 401. Move to a validated `Duration` (`15m`, `@DurationMin`); keep `JWT_SECRET`'s fail-fast — an unresolved placeholder in `@ConfigurationProperties` is kept as a literal — review §F6

### 🟫 Phase 4.6 — Hardening Sprint (2026-11-15 Full-Project Review Follow-up)

> Findings, teaching angles, and acceptance criteria: `docs/code-review-2026-11-15.md` (§F1–F3; §F4 → B-24, §F5 → B-05). All three sit on a boundary between two layers: JWT and the database (F1), validation and the database's value range (F3), the restore procedure and the cache (F2).
> Suggested order: finish P4.5-05 and P4.5-06 first, then P4.6-01 (small fix; the longer it waits, the more tests lean on the bug) → P4.6-02 → P4.6-03 (needs P4.5-05's smoke script; do it before B-19 opens the site to strangers).

- [x] **P4.6-01** A valid token whose account row is gone still creates links: `UrlService.generateShortUrl` maps a missing user to `userId = null` (`orElse(null)`), while `deactivate` and stats reject the same case — tested locally: delete the user row, `POST /api/urls` → 201 with `user_id NULL`, and nobody can deactivate that link through the API (403). `ON DELETE SET NULL` also means deleting an abuser's account leaves every one of their links active. Decide what "valid token, no account" means (401 or 403, one answer for all three endpoints) and where it is checked (one place in the service, or the JWT filter); move the integration tests that create links for a non-existent `nobody@example.com` onto a real user; write the "disable an account" runbook (links first, then the account); add the owner-only integration tests through the real security chain that three reviews have carried over — review §F1
- [x] **P4.6-02** `expiresAt` has no upper bound: a year beyond PostgreSQL's `timestamptz` range (`+300000-01-01T00:00:00Z`) → 500 (`timestamp out of range`), or with an unused alias → 409 `duplicate-alias` (B-10's guess). Fourth member of the "limit not aligned with the downstream" family (P3.5-04, P3.6-01, P4.5-03) and the first about a value range rather than a length. Choose a product limit, test both sides, and write the table of every request field against its downstream type, length unit and value range — review §F3
- [x] **P4.6-03** Rehearse the production restore: on a fresh arm64 VM, with only what is in the password manager, follow `docs/deploy.md` until `scripts/smoke.sh` passes, and record how long it took (the RTO nobody knows yet). The outline has never been run, and it misses two cross-layer steps: clear Redis after a restore or a SQL repair (the cache has a volume and RDB snapshots, so it outlives the database it describes for up to 12 hours), and redo any takedown made after the restore point (deactivations in the lost hour come back active; nothing outside the database records them). The rehearsal database must not archive WAL to the production repository. Fix every step that differs from the document, in both languages — review §F2

### 🟫 Phase 4.7 — Follow-ups (2026-12-01 Phase Review)

> Findings, teaching angles, and acceptance criteria: `docs/code-review-2026-12-01.md` (§F1–F5). B-01 and Phase 4.6 held up: no way to use a stolen token was found. F1 extends P4.6-03's "`main` is what production runs" to the three third-party images it does not cover; F2 sits where revocation meets concurrent writes; F3 is a detection that fires without a signal; F4 and F5 are documents that did not follow the rehearsal.
> Suggested order: P4.7-04 first (a small document fix that lets P4.6-03 be ticked) → P4.7-01 (its exposure has no end date) → P4.7-02 (the only code correctness issue) → P4.7-03.

- [x] **P4.7-01** Three of the five production images have no version record and no update path: `nginx:1.30-alpine`, `redis:7-alpine` (`docker-compose.yaml`) and `rclone/rclone:1.75.2` (`docker-compose.prod.yaml`) are floating or re-pushable tags, `docker-compose.versions.yaml` holds only `app` and `postgres`, Dependabot does not read compose files, and the runbook pulls only `app` or `postgres`. With compose's default `pull_policy: missing` the VM keeps whatever nginx it first pulled (no patches for the TLS-terminating, internet-facing proxy), a bare `docker compose pull` upgrades nginx and redis inside the next app deploy with no way back, and CI's `smoke` and every restore pull today's versions — not what production runs. Pin all three by a full version tag plus digest in git (digest on a moving tag alone can freeze silently, see the P4.5-04 trap), let Dependabot's `docker-compose` ecosystem open the updates, and write the update and rollback steps — review §F1
- [x] **P4.7-02** `logout` can return 204 while a concurrent `refresh` leaves a live token behind: `revokeFamily` is one `UPDATE … WHERE family_id = ? AND revoked_at IS NULL`, and under READ COMMITTED it waits for the row lock the refresh holds on the old token, re-checks that row, but never sees the new token the refresh inserts in the same transaction (reproduced on a throwaway PostgreSQL 16: A revoked, B `revoked_at IS NULL`). The login then survives until `expires_at` (up to 7 days). Reuse detection does not have this hole (its revoke is a new statement after the competing commit); the *Disable an account* runbook already compensates for the same window. Make the revoke start after the in-flight refresh commits (lock the presented row first), test it with a latch-controlled overlap rather than random threads — review §F2
- [x] **P4.7-03** Reuse detection is the only "a refresh token was stolen" signal the system has, and it leaves no trace: `AuthService` has no logger, so an expired token, a guessed token and a replayed one look identical in the app log (nginx shows the same `401`). Log one WARN line in the reuse branch only (`familyId`, `userId`; never the token or its hash), test that expired/unknown tokens log nothing and that the output has no token text; the counter waits for B-20 — review §F3
- [x] **P4.7-04** Close the documents that did not follow P4.6-03: `docs/deploy.md` and `docs/deploy.zh-TW.md` line 248 still say the restore token is "never on the VM", while the restore steps put it in `/dev/shm/restore.env` — write the rule that is actually followed (not in `.env`, not on disk, only in RAM while restoring, deleted at the end) in both languages; and update `docs/implicit-state-machines.md` §10, whose "gap" (the deployed version lives only in the VM's `.env`) was closed by `docker-compose.versions.yaml`. For future mechanism changes, run `rg` for the old names in the same PR. `CLAUDE.md` is already up to date (Step 5d and the merge of this review, §F5) — review §F4, §F5
- [x] **P4.7-05** Concurrent replays of one refresh token can deadlock since P4.7-02: `refresh_shouldLetExactlyOneOfConcurrentRequestsSucceed` failed on `main` (CI run #64, 2026-12-04) with `CannotAcquireLockException` / PostgreSQL `deadlock detected`, after passing on PR #33. Reproduced 2/400 with 16 threads on 2 CPUs on both Boot 3.5 (`3ac2e70`) and Boot 4; 0/400 on `faaf5bf~1` (before `lockValidTokens`). Observed effect: the aborted request gets 500 instead of 401; in the one sampled deadlock the family still ended fully revoked. Find the lock cycle (`lockValidTokens` `FOR UPDATE`, the `revokeFamily` UPDATE, a queued `markUsed` holding the tuple lock), fix the lock order without reopening the P4.7-02 race (keep the three `refreshWhileHeldOpen` tests green), and add a test that fails reliably on the current order. Until then the `test` job is flaky on this test — re-run, don't ignore (`traps.md`)

### 🟦 Phase 5 — Frontend (decided 2026-12-12)

> Decisions (learner's, 2026-12-12; rationale in the tutor's `references/decisions.md` and `docs/learning/P5-frontend-prerequisites.md`): the frontend lives on its own subdomain **`url-app.sanzero.me`**; short links and the API stay on `url.sanzero.me` (issued links are a public promise, and on one host nginx cannot tell a page path from a short code — a registered alias such as `login` would win with its 302). Cross-origin therefore needs CORS. The access token lives only in JavaScript memory; the refresh token moves to an `HttpOnly; Secure; SameSite=Strict; Path=/api/auth` cookie and leaves every response body. Concurrent refreshes from several tabs are serialised in the frontend with the Web Locks API; the backend keeps B-01's "replay revokes the family, no grace period". Division of work: the learner writes everything under `backend/src`; the tutor writes all of `frontend/` (P5-03, P5-05, and since 2026-12-17 the P5-04 API client too) for the learner to review, and design decisions stay the learner's; the rest is asked at the start of each task.
> Suggested order: P5-01 → P5-02 (the frontend needs both to reach the API) → P5-03 → P5-04 → P5-05 → P5-06 → P5-07.

- [x] **P5-01** CORS for the frontend origin: allow-list `https://url-app.sanzero.me` plus the local development origin (configurable per environment, never `*`); answer the preflight before authentication — today `OPTIONS /api/urls` falls through to `anyRequest().authenticated()` and gets a 401, so the browser never sends the real request; allow credentials (the refresh cookie); expose `X-Request-ID` and `Retry-After` to JavaScript. Test that an allowed origin's preflight passes with the right headers, that any other origin (including another `*.sanzero.me` subdomain) is refused, and that `OPTIONS` is not rate limited.
- [x] **P5-02** Refresh token in an `HttpOnly; Secure; SameSite=Strict; Path=/api/auth` cookie: login and refresh set it with `Set-Cookie` and drop `refreshToken` from the body (if the body keeps it, XSS reads it from the response and `HttpOnly` buys nothing — a breaking change to the JSON contract); refresh and logout read the cookie and require a custom request header (a missing header is a 401: an HTML form cannot send one, and `fetch` with one triggers a preflight that the P5-01 allow-list refuses — this, not `SameSite`, stops CSRF from other subdomains of `sanzero.me`, which are the same site); logout clears the cookie. Decide `Max-Age` (none = logged out when the browser closes), the header's name and the cookie's name. Update `scripts/smoke.sh` (curl cookie jar), README and OpenAPI in the same change.
- [x] **P5-03** Frontend skeleton in `frontend/`: choose the framework and build tool, project layout, a CI job in `ci.yml` (no `paths` filter — it filters the whole workflow), Dependabot's `npm` ecosystem with `cooldown`, every new `uses:` pinned to a commit SHA.
- [x] **P5-04** API client and auth flow (written by the tutor and reviewed by the learner since 2026-12-17): the access token only in memory; on page load and on a 401, refresh and retry once; every refresh inside `navigator.locks.request` with one shared name, released only after the response (and its `Set-Cookie`) is handled — without it two tabs refreshing at once present the same token, the second is a replay, and the family revocation logs both tabs out; branch on the problem `type`, honour `Retry-After`, show `X-Request-ID` on errors. Known gap, accepted: a refresh whose response is lost after the server rotated logs the user out at the next refresh (B-01's upgrade trigger still applies).
- [x] **P5-05** Pages: login, my links (B-04 paging and sorting), create (alias, `expiresAt` up to one year), stats (buckets are UTC — say so on the page), deactivate. Outputs are escaped (no raw HTML from API data).
- [x] **P5-05a** Frontend look before the deploy: overall visual style (colours, type, spacing; buttons, inputs, tables, cards) and layout (navigation bar, the home page's create form, a name or tagline), with Tailwind CSS 4 (`@tailwindcss/vite`) and shadcn/ui components copied into the project. Tailwind's Preflight resets the browser's default styles, so every page is restyled at once. Keep the native `<table>` for the lists, where the tests find rows and cells by role, and keep the project's own toast mechanism (P5-05 Step 8), restyled only. The expiry uses shadcn's `Select` (Base UI) instead of a native `<select>`, whose open list cannot be styled (learner decision 2026-12-19; tests open it and pick the option). Narrow screens and interaction details (hover, focus, loading, empty states) are out of scope. Check: `pnpm lint`, `pnpm test`, `pnpm build`, and every page in Chrome in light and dark mode. Found before P5-06 (learner decision 2026-12-19)
- [x] **P5-06** Deploy `url-app.sanzero.me`: hosting (the VM's nginx with a new server block and a new Origin CA certificate — today's covers only `url.sanzero.me` — or Cloudflare Pages), DNS (a first-level subdomain: Cloudflare's free Universal SSL covers only `*.sanzero.me`), a Content-Security-Policy and other security headers, the single-page-app fallback to `index.html`, the production CORS origin, and the runbook (`docs/deploy.md`, `docs/deploy.zh-TW.md`).
- [x] **P5-07** Turn on B-19's anonymous links in production, with the pull request listed under *Anonymous links* in `CLAUDE.md` (smoke steps, `ci.yml`'s `.env`, the rehearsal override, the runbook's step 5 and the "off on the live site" sentences in README and `docs/deploy*.md`).

### 🟫 Phase 5.5 — Follow-ups (2026-12-20 Phase Review)

> Findings, teaching angles, and acceptance criteria: `docs/code-review-2026-12-20.md` (§F1–F3). The new security boundaries held up (the `__Host-` cookie, the enumerated CSRF rule, exact CORS origins, a CSP without inline scripts, tokens only in memory, one definition of "anonymous"). F1 is what P5-07 opened without: a signal that reaches a person; F2 is a rate limit inherited by a new kind of caller; F3 is the third README that only changed in English.
> Suggested order: P5.5-01 (a gap on the live site) → P5.5-03 (small, and the Chinese README now says anonymous creation is off) → P5.5-02.

- [x] **P5.5-01** Give anonymous links' abuse a path to the operator (§F1): B-19 accepted the risk on the promise of upgrading at "the first abuse report or a Safe Browsing flag", and *Turn off anonymous links* waits for "several phishing reports in a day, or the `Anonymous link quota exhausted` warning every day" — but neither site nor README names a way to report (no contact, no `/.well-known/security.txt`), the runbook does not say how a blocklist flag would reach anyone, and the warning lives only in the app's log (written on the 1st and every 1000th refusal, gone when the container is recreated). Add a report channel on both hosts (`security.txt` per RFC 9116, served by nginx — on `url.sanzero.me` the path falls to `anyRequest().authenticated()`), find out how a Safe Browsing flag would be noticed (e.g. Search Console for `sanzero.me`), and count anonymous links from the database in `ops/backup/vm-health.sh` (it already queries PostgreSQL every 30 minutes): `/fail` with the number when the last 24 hours pass a threshold. Write each trigger's signal source into `docs/deploy.md` (both languages) and a row into *Monitoring and alerts*.
- [x] **P5.5-02** Stop page loads from spending the shared refresh limit (§F2): every load calls `restoreSession()` → `POST /api/auth/refresh`, also for visitors who never logged in; the `refresh` policy (20, +5/min per IPv4 address) counts them all, and a `429` there turns the whole app into "Can't reach the server — a problem on our side", anonymous form included. Reproduced on a throwaway stack: 20 cookie-less refreshes → `401`, then `429` (`Retry-After: 12`). P5-04 decision 4a accepted this for one logged-in user restoring many tabs; P5-07 made cookie-less strangers, possibly behind one NAT or CGNAT address, the main audience. Options: a non-secret "may be logged in" flag in the frontend, not counting cookie-less refreshes in `RateLimitFilter`, or not blocking the app on a load-time `429`; in every case stop calling a `429` a server problem. Update `client.test.ts`'s `returns unavailable on 429` and the 4a decision.
- [x] **P5.5-03** Keep the two READMEs in step mechanically (§F3): `ad095f3`, `3c30866` (P5-06) and `359d29e` (P5-07) changed only `README.md`, so `README.zh-TW.md` still says anonymous creation is off on the live site, lists 10 smoke steps instead of 14, and says the frontend "will" live on `url-app`. This is the third time (P5-01 `a5f2bc7`, P4.7-03 `8d46343` in the runbook): "check `git diff --stat`" did not hold. Sync the four places, then add a step to an existing CI job (no new required job, no `paths` filter) that fails when either README's smoke table has a row count other than `grep -c '^expect ' scripts/smoke.sh`, and when the two runbooks' heading counts differ; delete a row to see it fail.

### 🗄️ Backlog — post-Phase-4 electives (B-01…B-06 from the 2026-07-08 review)

**Suggested order** — arranged 2026-11-11 by job-search value (skills that backend job postings commonly ask for and this project cannot show yet); reviewed as a whole 2026-12-22, after Phase 5.5; reordered 2026-12-24 to open registration on the live site first. Each task's own entry below holds its details and prerequisites.

Done so far: B-01, B-04, B-05, B-16, B-17, B-19, B-21, B-31, B-38.

**Next — open registration on the live site** (learner decision 2026-12-24: registration is a complete feature and has to be open to everyone). Only these five steps go ahead of project two; everything after them stays on hold until project two's v1.

1. **B-35 → B-33** — the guards, before B-25 adds a migration
2. **B-25** — suspend an account; required before registration reopens (learner decision 2026-11-18)
3. **B-44** — limits on what accounts can create, and on how many accounts there can be
4. **B-45** — abuse signals that also see accounts and their links
5. **B-46** — open registration and deploy

**On hold until project two's v1** — each remaining guard (B-34, B-36) goes right before the tasks that could break its rule

6. **Checkpoint**
   - Deploy everything on `dev` in one go, app and frontend: P5.5-02 waits here on purpose (no other users yet). B-31 also needs the nginx files: copy `docker/nginx/static` before recreating nginx; B-05 changed `docker/nginx/default.conf` too (`upstream app`, production has the same port limit until then)
   - Sync the learning notes into the vault (its `note` skill: 「同步並提煉 url-shortener」); the vault has P-notes only up to P4-04
   - Re-run the vault roadmap's evidence inventory and update its Stage 0 section (its own rule: after each Stage; untouched since 2026-07-10)
   - Decide, from that inventory: keep working through this backlog, or start project two
7. **B-47** — email verification and password reset, the rest of a complete account feature
8. **B-24 → B-36 → B-07** — OAuth (B-07) needs B-47 and the other two first:
    - B-47: a verified email before an OAuth login is linked to an existing account by email
    - B-24: a trusted host before Spring builds the `redirect_uri` from it
    - B-36: a derived CSRF list before the callback sets the refresh cookie
9. **B-20** — metrics
10. **B-08 → B-02** — Redis failure handling, then rate-limit state shared across instances; B-02's fallback builds on B-08
11. **B-29** — idempotency, a gap the vault roadmap lists under API design
12. **B-03 + B-23** — one design: why rows are deleted at all (a deleted `urls` row releases its code and cascades its clicks); both are `@Scheduled` batch deletes
13. **B-34 → B-15** — check the workflows before adding one that holds an SSH key

**Optional, on a trigger**

- **B-11** — the first abuse report or a Safe Browsing flag (the cheaper `vm-health.sh` step in its entry is part of B-45)
- **B-26** — "log out all devices", a list of active logins, or any wider revoke
- **B-28** — before short links move to a domain of their own
- **B-39** — a redirect miss p99 above 50 ms, or requests queueing for a database connection (visible in production only after B-20)
- **B-43** — `Address not available` in nginx's log, or before expecting real traffic

**Optional, for interest:** B-37 · B-40 · B-41 · B-42 · B-27 + B-32 together (both change the login and refresh responses and the frontend's `src/api`) · B-30 · B-10

**Low job-search value, only out of interest:** B-06 · B-09 · B-12 · B-13 · B-14 · B-18 · B-22

Message queues, requirements analysis and ADRs are not in this backlog — they belong to project two (vault `30_Resources/Backend/roadmap-backend-engineer.md`, Stage 2).

- [x] **B-01** Refresh token flow (access 15 min + refresh 7 d) — `LoginResponse.refreshToken` is currently a stub. Blocking an account must also revoke all of its refresh tokens, or a blocked user keeps minting access tokens for up to 7 days without a password: add that step to `docs/deploy.md` *Disable an account* (P4.6-01; learner decision 2026-11-18)
- [ ] **B-02** Redis-backed rate limiting (multi-instance correctness; replaces in-memory map). Buckets need an expiry: the in-memory map is never evicted, and under IPv6 one client can own a whole /64 → unbounded keys even without trusting XFF (review 2026-10-27, other observations). P4.5-01 moves the key to /64 and may bound the in-memory map; Redis buckets still need a TTL (review 2026-11-09 §F1). **Done in P4.5-01 (`e04bc98`):** key = IPv4 address / IPv6 /64; buckets live in a Bucket4j Caffeine `ProxyManager` (`basedOnTimeForRefillingBucketUpToMax`, 100,000 cap) → B-02 swaps it for the Lettuce `ProxyManager` with the same expiration strategy. **Redis-down policy (learner decision 2026-11-10):** fall back to the in-memory Caffeine `ProxyManager` (per-instance limits, × N with N instances) — not fail open (the login BCrypt amplifier returns), not fail closed (login goes down with Redis); keep the Caffeine dependencies. Design the switch-over condition here; filter becomes a bean (Redis connection lifecycle, see PROJECT-NOTES)
- [ ] **B-03** Scheduled purge job for expired URLs (`@Scheduled`)
- [x] **B-04** Dashboard pagination (`GET /api/urls` + `Pageable`)
- [x] **B-05** Load-test the p99 < 50 ms redirect NFR with k6/wrk; read results via Actuator metrics. Measure the miss paths separately, not only the cache hit (review 2026-11-15 §F5): an unknown code (2 `SELECT`s, never cached), a deactivated or expired link (1–2 `SELECT`s then 410, never cached — a hot link's whole traffic moves from Redis to PostgreSQL the moment it is deactivated), and a cold start; watch `hikaricp.connections.pending`. Decide on negative caching only after measuring, and write down its invalidation rules first
- [ ] **B-06** Non-enumerable short codes (Feistel permutation over the ID before Base62). Test the permutation as a property, not with a few examples (2026-12-21, `docs/determinism-candidates.md` §C): for many generated ids, decrypting the encrypted id gives the id back, and every result stays inside the domain the code length assumes. `Base62Encoder` has only `encode`, so test the permutation on numbers (or add a decoder first). Use jqwik or a seeded random generator in plain JUnit — jqwik's support for JUnit 6 (the build runs Jupiter 6.0.3) was not confirmed.
- [ ] **B-07** OAuth 2.0 social login (Google/GitHub) via Spring Security OAuth2 Client — provider callback → link/create local `User` → issue our own JWT (keeps existing stateless auth); teaching map in tutor `ROADMAP.md` — learner elective, added 2026-07-12. Creating a local `User` on first OAuth login is account creation: it must honour `app.registration.enabled` (B-17) through the same check in `UserService` — GitLab's "require admin approval for new sign-ups" does not apply to OmniAuth users, exactly the gap to avoid. One flag for every path or a separate one per path is a product decision to make then. It must also refuse a suspended account (`User.isSuspended()`, B-25): a callback that does not go through `UserService.login` would issue tokens to it — refresh and every token use still answer 401, so the user would look logged in and be able to do nothing
- [ ] **B-08** Make Redis a soft dependency — `RedisCacheService.get`/`set` catch `DataAccessException` (connection failure, `RedisSystemException`, `QueryTimeoutException`) and degrade to DB (a failed `set` after a successful DB read must not 500); set a short `spring.data.redis.timeout` (default is 60 s: a hung Redis held every redirect for 60.0 s); counter + sampled WARN instead of one log line per request; keep `toJson`'s `IllegalStateException` fail-fast. Test the hung case with a paused Testcontainers Redis, not a stopped one. Found 2026-10-09 during P3-05 (stopped Redis → 500 in ~4 ms, paused Redis → 500 after 60 s); learner decision: Backlog, after P3-05. Do P3.5-08 first: once `DataAccessException` is caught, its `EX 0` error would be masked rather than fixed (review 2026-10-16 §F8)
- [ ] **B-09** Convert the remaining DTOs to records, matching `RegisterRequest`/`LoginRequest` (P3.6-06): `CreateUrlRequest`, `CreateUrlResponse`, `TokenResponse`, `RegisterResponse`, `UrlStatsResponse` (+ nested `Daily`/`Bucket`) (`ErrorResponse` was deleted in P4-03). Refactor only — its own `refactor(dto): …` commit, no behaviour change. Watch: response JSON is a public contract (key names pinned by `jsonPath` tests — must not change); verify Lombok `@Builder` on records before relying on it (`CreateUrlResponse`); the record default `toString` prints every component — override it wherever a component is a secret (**`TokenResponse.accessToken` and `refreshToken`**) or PII (email); `getX()` → `x()` at call sites. Until then the rule is: a DTO that must transform its input at construction is a record. Learner decision 2026-10-29 during P3.6-06
- [ ] **B-10** Translate `DataIntegrityViolationException` by constraint name instead of by guess — `UrlService`'s `alias != null` branch maps *every* constraint violation on INSERT to 409 `DuplicateAliasException`, so an FK violation (user deleted between lookup and INSERT) or a `short_code` violation would be reported as "alias already taken". Design questions: V1's constraints are unnamed (Postgres auto-names such as `urls_custom_alias_key`; only V3's `uq_users_email_lower` is named) → name them in a new migration (append-only); reading the name needs Hibernate's `ConstraintViolationException.getConstraintName()`, so the translation belongs in the persistence adapter, not in `application/` (keep it free of Hibernate imports). `UserService.register`'s unconditional translation stays: after `@Size(max = 255)` the only realistic INSERT failure is email uniqueness. Split out of P4-03, learner decision 2026-11-02
- [ ] **B-11** Screen destinations against a threat-intelligence service when a link is created (e.g. Google Safe Browsing) — the open-redirect stance from review 2026-10-16 (other observations); README says screening is out of scope today. Shape: a `UrlSafetyChecker` port in `domain/port`, an adapter in `infrastructure` that calls the service (API key from env, short timeout), a new problem type for a rejected destination. Decide first: fail open or fail closed when the service is down or slow. Not a self-maintained domain blocklist (phishing domains live hours; the list never catches up). Upgrade trigger for redirect-time checks (a locally synced database behind the same port — the redirect budget rules out a remote call per click): links that turn malicious after creation. A cheaper middle step, noted during P5.5-01 (2026-12-21): `ops/backup/vm-health.sh` already looks up the two hosts' roots with the Safe Browsing Lookup API every 30 minutes; it could also send every live anonymous link and its destination (at most 120, one request takes up to 500 URLs) and `/fail` on a match — a flag found on the destination before Google flags the short link or the host. Existing links found malicious are taken down with P4-04 deactivation — and then the accepted cache race needs closing (delayed double delete). Learner decision 2026-11-07 during P4-05
- [ ] **B-12** Edge-generated request id: nginx creates the id (`$request_id`, 32 hex chars) and sends it to the app as the `X-Request-ID` request header (`proxy_set_header` overwrites anything the client sent); `RequestIdFilter` adopts it instead of generating a UUID. Today (P4-06, learner chose C) the id flows the other way: the app generates it, returns it in the response header, and nginx writes `$upstream_http_x_request_id` into its access log — no inbound trust needed. Design questions: the app cannot tell whether the header came from nginx or from a client that bypassed it (`bootRun`, a misconfigured port) → accept only the expected format (32 hex) and generate otherwise, never trust free text (it lands in every log line); the `X-Request-ID` response header must keep working; a RANDOM_PORT test for both paths (adopted / rejected → generated). Upgrade trigger: a second service on the request path, where the entry point has to create the id and every hop propagates it (distributed tracing — compare W3C `traceparent` / OpenTelemetry before inventing a header). Learner elective, added 2026-11-07 during P4-06
- [ ] **B-13** Compare a fully managed deployment on Cloudflare with the P4-06 VM: the app in Cloudflare Containers (GA 2026-04, Workers Paid plan, a Worker in front, instances sleep when idle → JVM cold starts), PostgreSQL and Redis from partners (Cloudflare has no first-party Postgres: PlanetScale Postgres billed through Cloudflare, or Neon/Supabase via Hyperdrive; a third-party Redis), because container disks are ephemeral. What changes: no VM, firewall, certbot or nginx `realip`; the app trusts headers from the Worker instead; several container instances each hold their own rate-limit buckets (needs B-02 first); every redirect crosses the internet to the database and Redis (measure against the B-05 p99 target). Learner elective, added 2026-11-07 during P4-06 Step 3
- [ ] **B-14** Issue the origin certificate with Let's Encrypt (ACME via certbot) instead of the Cloudflare Origin CA chosen in P4-06. Two ways to prove control of the domain: **HTTP-01** (open port 80 to Cloudflare, nginx serves `/.well-known/acme-challenge/`; the first issuance collides with Cloudflare's "Always Use HTTPS" under Full (strict) and needs a temporary workaround) or **DNS-01** (certbot adds a TXT record through a Cloudflare API token — no port 80, but the VM then holds a token that can edit every record in `sanzero.me`, mail included). Both renew every ~60 days: schedule the renewal, reload nginx afterwards, and notice when it fails. Rehearse against the Let's Encrypt staging environment first (the production endpoint allows 5 duplicate certificates per week). Upgrade trigger: the origin must be trusted by browsers directly — grey cloud, Cloudflare Tunnel replaced by direct access, or the Raspberry Pi deployment. Learner elective, added 2026-11-07 during P4-06 Step 5
- [ ] **B-15** Automate deploys: today a release is a pull request that changes one line of `docker-compose.versions.yaml` (merged to `main`), then `scp` of that file and `docker compose up` on the VM (`docs/deploy.md`). Options: a workflow job that SSHes into the VM after `image` succeeds (needs an SSH key secret and port 22 reachable from GitHub's runners — today 22 accepts only the admin's IP), or a pull-based agent on the VM. Design questions: keep the sha pin (the job writes the tag **and** digest into the versions file, and `main` must stay equal to what production runs), gate on a post-deploy smoke test (`/readyz` plus a real redirect) and roll back automatically when it fails, protect the job with a GitHub environment that requires approval, sync the non-image files from the same commit. Added 2026-11-07 during P4-06 Step 6
- [x] **B-16** Backups and monitoring for the live VM: PostgreSQL sits in a Docker volume on the instance's only disk, with no backup — choose `pg_dump` to S3 on a schedule or EBS snapshots via Data Lifecycle Manager, and do one restore drill (an untested backup is not a backup). Add an outside uptime check with an alert (the site can be down for days unnoticed) and a disk-usage alert (log rotation caps container logs at about 120 MB, but the volume itself grows). Added 2026-11-07 during P4-06 Step 6
- [x] **B-17** Production hygiene on the live site: the smoke-test account `smoke@example.com` was created during P4-06 and its password appears in a session transcript — create the README's demo link (`/hello`) under a real account, then delete or lock the smoke account. Decide whether public registration stays open: anyone can create redirects on `url.sanzero.me`, and abuse (phishing or malware links) can get the domain flagged by browser blocklists, which would hurt every `sanzero.me` hostname. Options: a registration toggle property (off in production), invite codes, or B-11 screening first. Added 2026-11-07 during P4-06 Step 6
- [ ] **B-18** HEAD requests on short codes: `curl -I https://url.sanzero.me/hello` returns `401`, because `SecurityConfig` permits only `GET` on `/{shortCode}` and HEAD falls through to `anyRequest().authenticated()`. Permitting HEAD is not free: Spring MVC serves HEAD from `@GetMapping` handlers, so `RedirectController` would run and record a click for every link checker and preview bot. Design questions: answer HEAD with `302` without recording a click, or keep refusing it (`401` today; `405` would be more accurate); test both methods through the real security chain. Found 2026-11-07 during B-17 — the README and the deploy runbook had shipped `curl -sI` without it ever being run
- [x] **B-19** Anonymous link creation, as on public shorteners: create a link without an account, log in only for an alias or stats. The value and the abuse risk grow together — the feature exists for strangers — so it needs, first: B-11 screening at creation, an admin takedown path (today a manual SQL + Redis procedure in `docs/deploy.md`), and a policy for ownerless links (`user_id` `NULL` → `isOwnedBy` fails closed, so nobody can deactivate them or see their stats through the API), plus its own rate limit. Learner decision 2026-11-07 during B-17: Backlog, not part of B-17. **Rescoped 2026-11-09 (learner decision, risk accepted knowingly — open redirect / springboard abuse):** a limited anonymous mode instead of waiting for B-11 — anonymous links get a forced short lifetime (default 24 h, configurable; any `expiresAt` an anonymous client sends is capped to it), their own per-/64 creation limit and a site-wide daily cap; logged-in users keep alias, stats, deactivation and their own expiry. Prerequisites: **P4.5-01** (per-IP limits are meaningless for IPv6 without it) and **P4.5-03** (anonymous clients would create links that 502); P4.5-02 recommended (same unauthenticated-write family). Must-haves: a fail-closed toggle like B-17 (`false` by default, pinned in `docker-compose.prod.yaml`) so abuse can be switched off without a deploy; no alias for anonymous links (aliases are never released, P4-04). Design questions: where the daily cap lives (in-memory resets on restart vs a DB count — index on `created_at`?); ownerless links can only be taken down by the manual runbook; expired rows pile up (B-03); a flagged short domain hurts every `sanzero.me` hostname → consider a dedicated domain. B-11 screening and an admin takedown API move from prerequisites to upgrade triggers (first abuse report or a Safe Browsing flag)
- [ ] **B-20** Metrics and dashboards with Prometheus + Grafana — white-box monitoring, the complement of B-16's black-box checks (UptimeRobot on `/readyz`, Healthchecks.io heartbeats). Add `micrometer-registry-prometheus` and expose `/actuator/prometheus` on the management port 8081 (never published); collect it together with `postgres_exporter` (`pg_stat_archiver`, connections, cache hit ratio) and build dashboards for per-endpoint request rate, errors and latency, JVM memory and the Hikari pool; move `vm-health.sh`'s hand-written checks into alert rules. Design questions: self-host on the t4g.small (2 GB, the app already takes up to 1 GB) or use Grafana Cloud's free tier (limits not yet verified); scraping across the internet means exposing an endpoint or running an agent that pushes (Grafana Alloy); a dashboard on the same VM goes down with it, so it never replaces the outside uptime check or the dead man's switch. Pairs with B-05 (read the load test's p99 from the same metrics). Learner decision 2026-11-09 during B-16 Step 4
- [x] **B-21** Migrate to Spring Boot 4.1 (OSS support to 2027-07-31; 3.5 OSS ended 2026-06-30, 4.0 OSS ends 2026-12-31 — endoflife.date, checked 2026-11-09). A project, not a version bump: Spring Framework 7, Spring Security 7, Jackson 3 (the `ObjectMapper` injected into `RedisCacheService` and `ProblemDetailResponseWriter`, `ProblemDetailJacksonMixin`), springdoc 3.x, Hibernate and Flyway majors, Testcontainers. Read the official migration guide first; do P4.5-04 (patch to 3.5.16 + Dependabot) before it, so the jump starts from the last 3.5. Every public contract pinned by tests (problem `type`s, stats JSON keys, log field names, cache value schema) must stay green. Upgrade trigger: a security fix that 3.5 OSS no longer receives, or 4.0/4.1 features the project needs. Also in scope: Gradle 9 (Boot 3.5 supports only Gradle 7.6.4+/8.4+; upgrade Gradle first, then Boot) and foojay-resolver 1.x — `dependabot.yml` ignores both majors until then (P4.5-04, PRs #18/#19 closed 2026-11-12); remove those `ignore` entries as part of this task — review 2026-11-09 §F4
- [ ] **B-22** Make the origin accept only this Cloudflare zone: the security group allows Cloudflare's IP ranges, which every Cloudflare customer shares, so another account can point its own domain at the Elastic IP and reach nginx without passing this zone's rules (not tested in this project — follows Cloudflare's documented behaviour; verify before relying on it). Options: Authenticated Origin Pulls with a **zone-level certificate you upload** (the global Cloudflare certificate is usable by any account), or Cloudflare Tunnel (no inbound port). Prerequisite for any Cloudflare edge rule (rate limiting, WAF) chosen in P4.5-01/02. Pairs with B-13/B-14 (certificate and edge decisions) — review 2026-11-09, other observations
- [ ] **B-23** Retention for `click_events`: every recorded click is kept forever, so P4.5-02's limits (per-/64 redirect limit, site-wide click budget of 1000 + 20/s) only slow the disk down — at the budget's worst case (~1 KB per row) 15 GB fills in about 9 days, and any fixed rate fills it eventually. Keep raw rows for a fixed window (GA4 offers 2 or 14 months for event-level data), roll older rows up into per-URL daily counts, then delete them in batches (`@Scheduled`; shares the scheduling question with B-03). Stats must keep working: all-time total = roll-up sum + raw count; the 7-day window still reads raw rows. Decide: window length; roll-up table shape (new Flyway version, append-only); batch size and the index the delete uses (`(url_id, clicked_at)` from P3.5-05 leads with `url_id`, so a time-only delete needs its own index or a per-URL loop); deleted rows stay in backups until they expire (7 full backups, 14-day vault). P4.5-02 chose not to mask or truncate rows written before it — retention would also remove those. Upgrade trigger: the disk alert fires, or `click_events` passes a size you choose — learner decision 2026-11-11 during P4.5-02
- [ ] **B-24** Finish the forwarded-header trust chain: nginx overwrites `X-Forwarded-For` and `X-Forwarded-Proto` but passes a client's `X-Forwarded-Host` / `X-Forwarded-Port` through, and Tomcat's `RemoteIpValve` (`forward-headers-strategy: native`; Boot 3.5.16 defaults `host-header: X-Forwarded-Host`, `port-header: X-Forwarded-Port`) believes them from a private peer — `request.getServerName()` becomes whatever the client sent. Nothing reads the server name today, so there is no wrong result yet. Give every header the app trusts an explicit line in `docker/nginx/default.conf` (`$host` is itself the client's `Host` while there is no `server_name`), take the domain of any absolute URL from configuration rather than from the request, and consider rejecting unknown `Host` values together with B-22. **Do before B-07** (Spring Security builds the OAuth `redirect_uri` from the request host) or before any response carries an absolute short URL — review 2026-11-15 §F4
- [ ] **B-25** Suspend an account instead of deleting it: a `users` state (e.g. `disabled_at`) checked where the authenticated user is loaded (`UserService.getAuthenticatedUser`), at login and — after B-01 — at the refresh endpoint. Until then the *Disable an account* runbook in `docs/deploy.md` (P4.6-01) keeps the row, replaces `password_hash` so nobody can log in, and deactivates the links a second time once the last access token has expired (≤ 15 min); a real suspended state takes effect at once and keeps the audit trail, as Django's `is_active` and Spring Security's `UserDetails.isEnabled()` do. Decisions to make then: 401 or 403 for a suspended account (P4.6-01 decision ① left it open), what login answers without revealing that an email is registered, and where the check lives (P4.6-01 decision ②'s upgrade trigger; with B-01's refresh tokens, checking at refresh time is the cheap option). Do it after B-01 and before production registration reopens (`app.registration.enabled`) or B-07 creates accounts — learner decision 2026-11-18 during P4.6-01
- [ ] **B-26** One lock per login before any wider revocation: a login (refresh token family) has no row of its own, so a family-wide revoke can only lock token rows — P4.7-02 locks the family's valid token to wait for an in-flight refresh, and P4.7-05 revokes only still-valid tokens so that a revoke never waits on a used row (the deadlock). Upgrade trigger recorded in P4.7-02: "log out all devices", a list of active logins, or any other revoke wider than one family. Then give each login a row (a `sessions` table in a new migration, or lock the `users` row for per-user operations) that refresh, logout and reuse detection all lock first — one lock per login makes the order the same for every path by construction, and also closes the gap P4.7-02 accepted (a refresh that commits between `lockValidTokens` and the revoking `UPDATE`, followed at once by another refresh). Costs to weigh then: every refresh pays one or two more statements (find the family, take its lock) before `markUsed`; logging in must create the row; every future path that touches a login's tokens must take the lock first, and forgetting it brings lock cycles back without any error. Keep `used_at`/`revoked_at`/`expires_at` as defined in P4.7-05 unless the session row takes over revocation. Optional before the redesign (2026-12-21, `docs/determinism-candidates.md` §D): model today's interleavings — `markUsed`, `lockValidTokens` and the revoking `UPDATE` under READ COMMITTED — in TLA+ and let TLC enumerate them; P4.7-05's deadlock surfaced only as an intermittently red CI run, and the same model can then check the one-lock design.
- [ ] **B-27** Every `401` must carry `WWW-Authenticate` (RFC 9110 §15.5.2), but two do not: `/problems/invalid-credentials` (login) and `/problems/invalid-refresh-token` (refresh) come from `GlobalExceptionHandler` without it, while the filter layer's `401` and B-19's `/problems/login-required` send `WWW-Authenticate: Bearer`. Decide between (a) adding a challenge — both endpoints take their credentials in the body, not as a Bearer token, so first work out which challenge is honest — and (b) answering `400`, as OAuth 2.0's token endpoint does (RFC 6749 §5.2: `invalid_grant` for wrong resource-owner credentials or an invalid refresh token). A status code is public contract: (b) is a breaking change that also moves the last step of `scripts/smoke.sh` (`401` for a refresh after logout), the README tables and the OpenAPI responses; logout's `204` is unaffected. Found during B-19 (learner decision 2026-12-10: Backlog, not part of B-19)
- [ ] **B-28** Return the full short URL from the API: responses carry only `shortCode`, so the frontend builds the link as `VITE_API_BASE_URL` + `/` + code (P5-05, `shortLinkUrl` in `src/api`), which holds only while redirects and the API share one host (`url.sanzero.me`). Add a public base-URL setting to the backend (it cannot learn its own address: Cloudflare and nginx sit in front), add `shortUrl` to the create and list responses (an added field is not breaking), pin it with `jsonPath` and in the OpenAPI docs, and switch the frontend to it. Bitly and TinyURL return the full link. Do it before moving short links to a domain of their own. Found during P5-05 (learner decision 2026-12-18: frontend reuses the API base URL for now, this goes to the Backlog)
- [ ] **B-29** Make `POST /api/urls` safe to retry with an `Idempotency-Key` header: when the frontend gets `network` after a create, the link may already exist, and sending again makes a second link (or, with an alias, a `409 /problems/duplicate-alias` for the user's own link). For now the page only says the outcome is unknown and points to My links (P5-05 decision 7b). The client sends one random key per form submission and reuses it when the user retries the same input; the backend stores key → response for a bounded time and answers a repeat with the stored result. Decide where keys live (Redis with a TTL, or a table), what they are scoped to (the user; anonymous clients have no identity — the key alone, or no support), and what a reused key with a different body or a request still in flight returns (check the IETF draft "The Idempotency-Key HTTP Header Field" before choosing status codes). Stripe's API works this way. Found during P5-05 (learner decision 2026-12-19)
- [ ] **B-30** Bucket click stats in the requester's time zone: `GET /api/urls/{code}/stats` groups days in UTC (`AnalyticsService.TIMEZONE` and the SQL `AT TIME ZONE 'UTC'`), so in Taiwan (GMT+8) a click at 07:30 counts for the previous day, and before 08:00 the last bucket is yesterday. The frontend cannot regroup the totals (a UTC day spans two local days, and the counts no longer carry the click times), so for now the stats page says the days are UTC and when they start in the viewer's zone (P5-05 decision 8a). Add an optional `tz` query parameter (an IANA zone such as `Asia/Taipei`; omitted → `UTC`, so the change is not breaking) and pass it to the SQL as a parameter, which merges the two sources of the zone into one; compute "today" and the window start in that zone; echo it in `daily.timezone`. Decide what an unknown zone returns (a 400 `validation-error` on `tz`, never a 500 from `ZoneId.of`), whether fixed offsets (`+08:00`) are accepted, and test a day with a DST change (23 or 25 hours). The frontend then sends `Intl.DateTimeFormat().resolvedOptions().timeZone` and drops the UTC note. Neither example checked works this way: GitHub's traffic API buckets in UTC, Google Analytics in one zone set per property. Found during P5-05 (learner decision 2026-12-19)
- [x] **B-31** Show a page a browser can read when a short link does not work: a visitor who opens a deactivated or expired link (410) or an unknown code (404) on `url.sanzero.me` gets the raw `application/problem+json` body, because the redirect goes browser → nginx → app and the frontend (`url-app.sanzero.me`) never loads, so no frontend change can fix it. The same browser then asks for `/favicon.ico`, which is not a short-code path and is not permitted, so it gets a 401. Keep the status codes (404, 410): `scripts/smoke.sh` asserts the 410, and crawlers and API clients read them. Choose between content negotiation in the app (a request whose `Accept` prefers `text/html` gets a small HTML page, every other client keeps the problem detail; mind the error contract in CLAUDE.md and `GlobalExceptionHandler`), nginx `proxy_intercept_errors` + `error_page` on the redirect location only (keeps the original status without `=`; it cannot tell deactivated from expired, and it must not touch `/api/`), or a 302 to a frontend page (changes the status and the smoke script — likely rejected). Never put the requested code or the stored URL into the HTML unescaped. Decide whether `/favicon.ico` gets a real icon or a 404. Found during P5-05 (learner decision 2026-12-19)
- [ ] **B-32** Tell the frontend who is logged in through the API: the navigation bar shows the user's email by decoding the access token's `sub` claim in `src/api/client.ts` (`getUserEmail`, P5-05a), which works only because `JwtTokenProvider` puts the email there and the token is a JWT. RFC 6749 §1.4 treats access tokens as opaque to clients, and nothing pins the claim for the frontend: if `sub` changes meaning (a user id, an opaque token), the page silently shows the wrong text. Add `GET /api/me` (authenticated, 200 `{"email"}`; owner data only, no id needed) or an `email` field in the login and refresh responses (an added field is not breaking), pin it with `jsonPath` and in the OpenAPI docs, and switch the frontend to it, removing `readSubject`. Decide which: an endpoint costs a request per page load and can carry more profile data later; a field in the token responses arrives with the token, at no extra request. Found during P5-05a (learner decision 2026-12-19)
- [x] **B-33** Fail a PR that changes an applied Flyway migration: migrations are append-only (`CLAUDE.md`), and today the only tool that enforces it is Flyway's own checksum check (`validateOnMigrate`, on by default) — at production startup, where the app then refuses to start. CI cannot see it: `test` and `smoke` migrate an empty database. Add a step to an existing job (no new required job, no `paths` filter) that fails when the PR modifies, deletes or renames a file under `backend/src/main/resources/db/migration/` that exists on the base branch (`git diff --diff-filter=MDR --name-only` against the base; `main` is what production runs, so anything there counts as applied). Adding a new `V*` file, and editing one the same PR adds, must still pass. Choose the base deliberately: `ci.yml` runs on `pull_request` and on `push` to `main` (decide what the step does on a push — the PR was already checked), and the default checkout is shallow (`fetch-depth: 1`), so a diff against a base that was never fetched fails or compares nothing and stays green. Acceptance: seen red once (edit `V1__create_tables.sql`) and green once (add a new `V*`). From `docs/determinism-candidates.md` §A (2026-12-21).
- [ ] **B-34** Check the workflows with zizmor: every `uses:` must be pinned to a commit SHA with a `# vX.Y.Z` comment (`CLAUDE.md`), and only review enforces it — Dependabot keeps existing pins current but nothing rejects a new tag pin. zizmor's `unpinned-uses` audit requires hash pins for every action by default (since v1.20.0); its other audits look for template injection, over-broad `permissions` and persisted checkout credentials. Run it once over `.github/workflows/`, sort the findings (fix, or ignore one in `zizmor.yml` with a written reason), then add it as a step in an existing job, itself pinned (a SHA for an action, an exact version for the CLI — a tool that checks pins must not be fetched unpinned). Not a check for `ci.yml`'s `paths` filter: a check cannot guard its own trigger (the PR that adds a filter may not run it), and that failure is already loud (the required checks stay `Expected — Waiting`). Acceptance: a `uses:` pinned to a tag turns it red. From `docs/determinism-candidates.md` §A (2026-12-21).
- [x] **B-35** Two ArchUnit rules for mistakes that compile, start and fail silently, added to `ArchitectureTest`: (1) every annotation meta-annotated with `@Constraint` is `@Retention(RUNTIME)` — the default `CLASS` retention hides it from Hibernate Validator at runtime, so the field is not validated at all (happened during P4.6-02; traps.md: only a test that was red first catches it; five today — `@SafeUrl`, `@MaxUrlLength`, `@MaxYearsFromNow`, `@BcryptPassword`, `@MinCodePoints`); (2) every `@Modifying` query sets `clearAutomatically = true` (`CLAUDE.md`, B-01: a later read in the same transaction would otherwise get the stale entity from the persistence context; three today). Acceptance: each rule seen red once (remove a `@Retention`; set `clearAutomatically = false`), with a message that names the annotation or method. From `docs/determinism-candidates.md` §A (2026-12-21).
- [ ] **B-36** Find the refresh-cookie endpoints instead of listing them: `SecurityConfig` requires `X-CSRF-Protection` on an enumerated list (login, refresh, logout — P5-02), and `CLAUDE.md` asks that every new endpoint that reads or sets the cookie be added to it and to `RefreshTokenIntegrationTest.refreshCookieEndpoints_shouldReturn401_whenCsrfHeaderIsMissing`, whose `@ValueSource` repeats the three paths. Forgetting both fails nothing — the new endpoint just has no CSRF defence. Derive the test's parameters from the code: every handler method with a `@CookieValue` for the refresh cookie (reads: refresh, logout) **and** every one that calls `AuthController.refreshTokenCookie(…)` (sets: login has no `@CookieValue`, so scanning for the annotation alone misses it, as it would miss B-07's OAuth callback). ArchUnit finds a private method's callers; map each to its path through its `@*Mapping` or Spring's handler mapping. Keep today's request shape (valid credentials and cookie, so only the rule can cause the 401) and also assert `type` `about:blank`, which tells the rule's 401 from the controller's `/problems/invalid-credentials` or `/problems/invalid-refresh-token`; assert that the derived list holds at least the three known paths, so a broken scan cannot pass by finding nothing. Acceptance: a throwaway endpoint that calls `refreshTokenCookie` and is missing from `SecurityConfig`'s list turns the test red. From `docs/determinism-candidates.md` §A (2026-12-21).
- [ ] **B-37** Mutation testing with PIT, once, before deciding anything: JaCoCo's 80% gate says a line ran, not that a test would notice it being wrong — traps.md records a test that stayed green whatever the code did (P5-02's `jsonPath(…).doesNotExist()` looking at the wrong level). Run PIT over `domain` and `application` with the unit tests only (Testcontainers suites would cost seconds per mutant), read the surviving mutants and sort them: a missing assertion (fix the test), an equivalent mutant (ignore), dead code (delete). Then decide whether a PIT threshold belongs in CI (slow — perhaps a separate job that is not required) or the report is enough. Check compatibility first: the build runs JUnit Jupiter 6.0.3 and Gradle 9.9, and JUnit 6 support in the PIT Gradle plugin and `pitest-junit5-plugin` was not confirmed (2026-12-21). From `docs/determinism-candidates.md` §B.
- [x] **B-38** Decide what crawlers may fetch (`robots.txt`, RFC 9309): today `url.sanzero.me/robots.txt` answers `401` (`robots.txt` does not match `app.short-code.pattern`, so it falls to `anyRequest().authenticated()`) and `url-app.sanzero.me/robots.txt` answers `200` with `index.html` (the SPA fallback) — to a crawler both mean "no restrictions" (RFC 9309 §2.3.1.3 for a 4xx; HTML yields no rules). Decide whether crawlers should follow short links: their requests are recorded as clicks (P3-01: a click is a request for a live link) and spend the redirect rate limit. First find out whether a `Disallow` on the short-link host would delay Google Safe Browsing or another scanner from finding a phishing link, which would work against P5.5-01's detection (not verified, 2026-12-21). `robots.txt` is a request that only well-behaved crawlers follow, not access control, and it does not keep a URL out of search results. Serve it the way P5.5-01 serves `security.txt` on each host. Registered during P5.5-01 (2026-12-21).
- [ ] **B-39** Negative caching on the redirect: remember in Redis that a code is deactivated, expired or unknown, so those requests stop reaching PostgreSQL. Deferred by B-05's measurements (2026-12-23, local, healthy database): at 500/s for 75 s an unknown code (2 `SELECT`s) has a p99 of 2.84 ms and a deactivated link (1 `SELECT`) 2.32 ms; at 4000/s PostgreSQL uses about 0.6 of a core. **Trigger:** a miss p99 above 50 ms, or `hikaricp.connections.pending` staying above 0 — production records neither until B-20. Start with deactivated and expired links only; the invalidation rules come first: (1) deactivated — wrong once a link is reactivated (today only by hand in SQL → the runbook must also delete both cache keys); (2) expired — wrong once `expiresAt` can be edited (no such feature yet); (3) unknown — wrong as soon as someone creates that code or alias, so creation must evict both keys **after** the commit, and a redirect that read before the commit can still write the stale "unknown" back (P4-04's race, mirrored: a valid link answers 404 with no error until the TTL ends); it also lets anyone fill Redis with random codes. The value format changes (`url:v2:` holds only `id` and `originalUrl`) → decide whether to bump the key version. Learner decision 2026-12-23 during B-05 Step 5
- [ ] **B-40** Let nginx look up `app` and `frontend` again by itself. Today it resolves both names only when it starts, so a container that comes back on another address is unreachable until someone recreates nginx. Production, 2026-12-23: recreating the app and the frontend in one `up` swapped their addresses; an nginx left running would have sent every short link to the frontend, which answers `200` even on `/readyz`, so UptimeRobot would not have noticed. Until this is done the runbook recreates nginx last on every deploy (*Deploy a new version*, step 4). Approach, tried on a throwaway stack (nginx 1.30.8): `server app:8080 resolve;` and a `zone` in `upstream app`, the same for a new `upstream frontend`, and `resolver 127.0.0.11 valid=5s;` — nginx recovered from a swap within 6 s without a recreate. To settle: what nginx does at startup and later when a name does not resolve (today it refuses to start, which `nginx -t` catches before a deploy); that `keepalive_timeout 30s` still reuses connections (B-05); the few seconds right after a swap, when requests still go to the wrong container. **Acceptance:** recreate both services in one `up` until the addresses swap, leave nginx alone, and both hosts answer correctly again within the `valid` time; `smoke.sh` stays green. Then drop the extra line from the runbook. Learner decision 2026-12-23 at the checkpoint
- [ ] **B-41** Stop a late refresh `401` from deleting the login flag that another tab has just written (`frontend/src/api/client.ts`, P5.5-02). `login()` does not take `REFRESH_LOCK`, and `refresh()` calls `forgetLogin()` only after it has released the lock, so nothing orders the two. Sequence: the login is over but tab A still shows it, and A's refresh is waiting for its answer; the user logs in in tab B (new cookie, flag written); A then receives `/problems/invalid-refresh-token` for the old cookie and removes the flag. Reloading B finds no flag, sends no refresh and shows the user logged out although the cookie is valid, and a link created then has no owner. It repairs itself if B refreshes before it is reloaded. P5.5-02 accepted "flag gone, cookie still there" for the day of the deployment, not for this race. Rare: the login has to finish while the other tab's refresh is in flight. Approach: `login()` takes the same lock, and every write or removal of the flag happens inside the lock's callback (one without the other leaves the race open). To settle: what `login()` returns when the wait for the lock runs out (`logout()` returns a network failure). **Acceptance:** a test in `client.test.ts` that holds a refresh open, logs in, then answers the refresh with the `401`, and finds the flag still set; seen red first. Read from the code, not reproduced in a browser. Found by a review of `1063cc7` and `7e608c4` (2026-12-23)
- [ ] **B-42** Answer a malformed refresh cookie like any other invalid one: `Cookie: __Host-refresh_token=%` on `POST /api/auth/refresh` or `/logout` (with `X-CSRF-Protection`) gives a `500` and an ERROR log line instead of refresh's `401` `/problems/invalid-refresh-token` and logout's `204`. `@CookieValue` on a `String` URL-decodes the value (`ServletCookieValueMethodArgumentResolver`, spring-webmvc 7.0.11); an invalid `%` sequence throws `IllegalArgumentException` before the controller runs, and `GlobalExceptionHandler`'s catch-all takes it. Low impact: our tokens are Base64url and never contain `%`, so only a hand-made request gets here, and it spends a rate-limit token like any request with the cookie, which bounds the log lines. Older than P5.5-02. Approach: declare the parameter as `jakarta.servlet.http.Cookie`, which the same resolver returns without decoding, and read its value in the controller; not an `@ExceptionHandler(IllegalArgumentException.class)`, which would also turn our own bugs into client errors. Keep the lookup on `WebUtils.getCookie`, as `RateLimitFilter` does, and check that the OpenAPI docs do not change. **Acceptance:** tests for both endpoints with the value `%` — refresh `401` with its `type`, logout `204` that still clears the cookie — seen red first. Read from the source, no request sent. Found by the same review as B-41 (2026-12-23)
- [ ] **B-43** Keep the browser error pages from using up nginx's local ports. When nginx intercepts the app's `404`, `410` or `429` and sends a page instead (B-31), it closes the connection to the app rather than reusing it, so B-05's `upstream` does not help on this path: each such request leaves a port in `TIME_WAIT` for about 60 s. Measured on throwaway containers (the pinned nginx 1.30.8, this repo's `default.conf`, a stand-in app that always answers `429`): 3000 requests with `Accept: application/json` left 0 connections in `TIME_WAIT`, with `Accept: text/html` 3000. **Effect:** above about 470 such requests/s for a minute nginx runs out of ports (`connect() failed (99: Address not available)` → `502`), and other people's requests, `/api/…` included, can fail too; how many depends on the number of workers and on connection reuse (one of the review's runs hit only the flood itself). One address is enough, because the `429` is intercepted as well. B-05 missed it: `loadtest/redirect.js` sends no `Accept: text/html`. Not tested: the real app, and whether Cloudflare stops such a flood first. Approach: `net.ipv4.tcp_tw_reuse: 1` under `sysctls` of the nginx service in `docker-compose.yaml` (it applies to that container only; in the review's k6 run the `502`s disappeared); dropping `error_page 429` closes only the single-address case and shows a rate-limited browser JSON. Also in this task: `smoke.sh` checks only the `410` page, so a broken `404.html` or `429.html` stays green — add an unknown code with `Accept: text/html` → `404` with the page's text (a row in both READMEs). **Acceptance:** `loadtest/redirect.js` can send `Accept: text/html`; a run over 60 s at 500/s against a deactivated link shows `502`s before the fix and none after; `smoke.sh` fails when `404.html` is missing. Then remove the exception from `CLAUDE.md`. Found by a review of `c8bb2f9` and `c616759` (2026-12-23)
- [ ] **B-44** Limit what accounts can create before registration opens. Today only per-address limits apply to a logged-in user: `generate-short-code` (10, +1/6 s) allows about 14,400 links a day, `register` (30, +1/10 min) about 174 new accounts a day, there is no site-wide limit on either, and a link may never expire — anonymous creation, by contrast, has 29 a day per address and 120 site-wide. Three limits: links per account per day, a lower `register` policy, and new accounts per day for the whole site. A limit per account alone is worth little while one address can make a new account every 10 minutes. To settle: the numbers; where each count lives (in memory like `InMemoryAnonymousLinkQuota`, reset by a restart, or counted in PostgreSQL); the problem types, and whether `Retry-After` can be honest; and the order in `UserService.register` (the toggle stays on the first line, and an exhausted site-wide limit must not reveal whether an email is registered: check it before `existsByEmail`). The frontend shows a message for each new type. **Acceptance:** a test for each limit, one of them showing that two accounts do not share the per-account limit; both READMEs describe the limits. Learner decision 2026-12-24
- [ ] **B-45** Abuse signals that see accounts: `ops/backup/vm-health.sh` counts only `user_id IS NULL`, so once registration is open, links made by accounts raise no alert. Add to the `abuse-signals` check: accounts created in the last 24 hours, links created by accounts in the last 24 hours (deactivated and expired ones included, as for anonymous links), and B-11's cheaper step — look up live links' destinations with the Safe Browsing Lookup API. B-11's entry assumes at most 120 anonymous links in one request (up to 500 URLs); links of accounts can live forever, so decide which ones to look up and how often (batches, or only recent ones). To settle: thresholds, chosen from B-44's limits; whether one more account count makes the check red for days (Healthchecks.io emails only on the transition to Down). A failed query stays a problem, never skipped. **Acceptance:** each new signal seen to `/fail` once on a local stack, never against production; rows in *Monitoring and alerts* in both runbooks. Learner decision 2026-12-24
- [ ] **B-46** Open registration on the live site, after B-25, B-44 and B-45. Set `APP_REGISTRATION_ENABLED: "true"` in `docker-compose.prod.yaml`; the default in `application.yaml` and in `UserService` stays `false` (B-17, fail closed). Step 5 of the runbook's deploy registers `deploy-check@example.com` and expects `403`: with registration open it would leave an account on every deploy, so replace it with a request that writes nothing (as the anonymous check does: an invalid body → `400`; note that `@Valid` runs before the toggle, so that alone does not show the toggle's state). Add a *Close registration* section to the runbook, like *Turn off anonymous links*. Update every text that says registration is closed: both READMEs (the Live paragraph, the smoke note, the `register` row, *Open redirect*), both runbooks, and `CLAUDE.md`. `smoke.sh` still never runs against production. **Acceptance:** register, log in, create, open and deactivate a link in a real browser on `https://url-app.sanzero.me`; the closing procedure rehearsed on the local stack. Learner decision 2026-12-24
- [ ] **B-47** Email verification and password reset. Registration accepts any address without proof, so anyone can take someone else's email, and a forgotten password loses the account for good. Both need the same parts: an email provider behind a port (its key from env; `sanzero.me` needs SPF, DKIM and DMARC records for sending), and single-use tokens that expire, stored as hashes like refresh tokens (B-01). To settle: what an unverified account may do; what happens to accounts created before this task; what the site does when the provider is down. The reset request answers the same for known and unknown emails (enumeration, response time included) and is rate-limited per address and per email; a successful reset revokes all of the account's refresh tokens (a wider revoke: read B-26 first). Do it before B-07: linking an OAuth login to an account by an unverified email is an account takeover. Not required for B-46 — accepted until then: an email can be taken by someone else, and a lost password cannot be recovered. Learner decision 2026-12-24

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
