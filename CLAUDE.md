# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## What this repository is

A URL-shortener backend the owner is building **to learn backend engineering**. Learning quality outranks delivery speed. A Socratic tutor system lives in `.claude/skills/backend-tutor/` and drives most sessions.

**Hands-off rule (applies to EVERY session, not just tutor sessions):** do not create or edit files under `backend/src/` — production *or* test code — unless the user explicitly asks you to write it for them. Default to guidance: explain, show minimal snippets in chat, give step checklists; the learner types the code. Writing docs, learning notes, and `.claude/` files when asked is fine.

## Read before working

- `.claude/skills/backend-tutor/PROJECT-NOTES.md` — learner profile, settled architecture decisions, known traps. Read first in any session touching the backend.
- `docs/url-shortener-analysis.md` — the roadmap. Progress = its `- [ ]` checkboxes; the first unchecked task is the frontier. Never tick a checkbox for the user（教過 ≠ 做完）.
- `docs/code-review-2026-10-27.md` (latest; Phase 3.5), `docs/code-review-2026-10-16.md` (Phase 2.5 + 3) and `docs/code-review-2026-07-08.md` — known defects with teaching notes and acceptance criteria. Some known defects are deliberately deferred to Backlog tasks (e.g. B-08, B-10) — do not silently fix them.
- Learning notes: `docs/learning/P{phase}-{task}-{slug}.md` (template in the tutor SKILL.md).

## Commands

Gradle runs from `backend/`:

```bash
cp .env.example .env                  # once, from repo root; fill in values (.env is gitignored)
docker compose up -d postgres redis   # from repo root; for bootRun (localhost:5432 / 6379); .env must already have DB_* and JWT_SECRET
docker compose up -d --build --wait   # full stack incl. the app on 127.0.0.1:8080; stop bootRun first (same port)
./gradlew test                        # unit + slice + integration
./gradlew test --tests "com.urlshortener.backend.service.UrlServiceTest"   # single class
set -a; source ../.env; set +a; ./gradlew bootRun   # start on :8080; reads DB_* and JWT_SECRET env vars, no fallback
```

- Compose (P4-02): the `app` service requires `DB_*` and `JWT_SECRET` via `${VAR:?}` (the colon also rejects the empty `JWT_SECRET=` from `.env.example`), and compose interpolates the whole file before selecting services — so even `up -d postgres redis` stops if they are missing. `DB_HOST`/`REDIS_HOST` are hard-coded to the service names in compose, never in `.env` (`bootRun` sources `.env`; `application.yaml` defaults both to `localhost`). `--build` is needed after code or `application.yaml` changes (both live in the image); compose-only changes just need `up -d`. All published ports bind `127.0.0.1`; the actuator port 8081 is never published. A wrong Redis host still starts healthy (Lettuce connects lazily, `/readyz` excludes Redis) — verify with a real redirect, not just `healthy`.

- Spring does not read `.env` itself — `bootRun` needs the `DB_*` vars exported (or set in the IDE run configuration). If they're missing, startup fails with `password authentication failed for user "${DB_USER}"`: `@ConfigurationProperties` passes unresolved placeholders through literally.
- `jwt.secret: ${JWT_SECRET}` has no fallback on purpose (P3.5-02 — never add one back): unset → `Could not resolve placeholder 'JWT_SECRET'` (`@Value` fails fast); set-but-empty or < 32 bytes → jjwt `WeakKeyException`. Generate with `openssl rand -base64 32` and paste the output into `.env`.
- Changing `DB_USER`/`DB_PASSWORD` in `.env` does not change an existing postgres volume's credentials (the image only applies them to an empty data dir).
- Integration tests use Testcontainers (singleton containers started in `IntegrationTestBase`'s static block): they create their own postgres/redis via `@ServiceConnection`, so neither local compose nor `.env` is needed for tests — but a running Docker daemon is. `jwt.secret` comes from `@TestPropertySource` on `IntegrationTestBase`: don't move it into `@SpringBootTest(properties)` (three subclasses redeclare `@SpringBootTest`, which drops the parent's properties), and never add `src/test/resources/application.yaml` (it shadows the main one).
- Flyway migrations (`backend/src/main/resources/db/migration/`) are append-only: never edit an applied `V*` file; add a new version.
- No linter is configured.

## Architecture (hexagonal — `backend/src/main/java/com/urlshortener/backend/`)

- `domain/` — pure Java, no Spring imports: models (`Url`, `User`, `ClickEvent`, `RedirectTarget`), **ports** (interfaces: the repositories and `UrlCache`), `Base62Encoder`.
- `application/` — services (`UrlService`, `UserService`) + DTOs; transaction boundaries live here.
- `infrastructure/` — adapters: `persistence/` (JPA entities + `Jpa*RepositoryAdapter` implementing the ports), `cache/RedisCacheService` (implements `UrlCache`), `security/` (JWT provider/filter, `RateLimitFilter`, `SecurityConfig`, `ProblemDetailResponseWriter`).
- `interfaces/rest/` — controllers + `GlobalExceptionHandler` (RFC 9457 problem details — see "Error contract" below).
- Dependency direction is pinned by `ArchitectureTest` (ArchUnit): domain depends on neither Spring nor any outer layer; application never depends on infrastructure (adapters are reached only through ports). A type goes in the innermost layer that uses it — `RedirectTarget` is in `domain/model` because the `UrlCache` port returns it. (`AuthController` → `JwtTokenProvider` is an interfaces → infrastructure edge no rule covers yet.)

Settled design decisions — rationale in `README.md` and PROJECT-NOTES; discuss trade-offs if asked, don't overturn:

- Short codes: reserve the id via `SELECT nextval('urls_id_seq')` → Base62-encode → single INSERT (collision-free, race-free, shortest codes).
- Redirect returns **302** (keeps per-click analytics possible); lookup resolves `short_code` first, then `custom_alias`; both columns share one uniqueness namespace at creation time. `UrlService.resolveForRedirect(code)` returns `RedirectTarget(id, originalUrl)` — on a cache hit nothing else is known, so the type has no owner or status on purpose. Anything that checks ownership or state uses `findByCodeIncludingExpired` (DB, no cache).
- Cache: cache-aside on read, key `url:v2:{code}` (`{code}` = what the user requested — short code or alias), value JSON `{"id","originalUrl"}` via the private `CachedUrl` record in `RedisCacheService` (never serialize a domain type). `UrlService` reaches it only through the `UrlCache` port: `get(code)` → `RedirectTarget`, `set(code, Url)` (needs `expiresAt` for the TTL), `evict(Url)` (the adapter owns the key scheme, so it decides which keys to drop). Bump the key version only for breaking value-schema changes; an added field with a safe default is not breaking. Unreadable value → treated as a miss. TTL = min(remaining URL lifetime, configured default).
- Soft delete (P4-04): `DELETE /api/urls/{code}` → 204, owner-only (non-owner 403, unknown code 404, repeat → 204 again). `is_active = false`; the row stays, so click history survives (`click_events` cascades on a hard delete) and the code is never released (UNIQUE still holds — don't add a "release deactivated codes" path without the P3.5-01 code registry). Redirect checks deactivated → expired → only then writes the cache; deactivated → 410 `/problems/url-deactivated`. `UrlService.deactivate` is deliberately **not** `@Transactional`: the eviction (short code **and** alias keys) must run after the commit, or a concurrent redirect re-caches the old row. It evicts even when already inactive, so a repeat DELETE repairs the one accepted race (a redirect that read before the commit and writes the cache after the eviction → stale ≤ TTL).
- Click recording (P3-01): `RedirectController` captures time/IP/User-Agent on the request thread, then calls `@Async ClickService.record`. Best-effort: bounded queue, drop-and-count on overflow, queued clicks lost on restart. Executor sizing rules are pinned by `AsyncExecutorConfigIntegrationTest`.
- Click stats (P3-02): `AnalyticsService.getUrlStats(code, requesterEmail)` → total (all-time) + last 7 days incl. today, **days bucketed in UTC** (SQL `AT TIME ZONE 'UTC'`, window bound passed as `Instant`, injected `Clock`). Aggregate in DB, zero-fill in Java; both queries in one `readOnly` `REPEATABLE_READ` transaction. URL lookup via `UrlService.findByCodeIncludingExpired` (no cache, expired allowed). Owner-only via `Url.isOwnedBy` (fail closed): `UrlAccessDeniedException` → 403, unknown code → 404.
- Stats endpoint (P3-03): `AnalyticsController` `GET /api/urls/{code}/stats` (no regex on `{code}` — only the root redirect needs one) → 200 `{"allTimeClicks", "daily": {"timezone", "buckets": [{"date", "clicks"}]}}`. The JSON is a public contract: DTO field names *are* the JSON keys (renaming is breaking; adding a field is not), pinned by `jsonPath` in `AnalyticsControllerTest`. `timezone` lives inside `daily` because it scopes only the buckets. Its value comes from `AnalyticsService.TIMEZONE = ZoneId.of("UTC")` (not `ZoneOffset.UTC`, which serializes as `"Z"`) and must match the SQL `AT TIME ZONE 'UTC'` — two sources kept in sync by tests + cross-referencing comments; turn the zone into a query parameter when adding `?tz=`.
- Structured logging (P3-04): console logs are JSON by default (`logging.structured.format.console: logstash`, Boot built-in); the `dev` profile (`application-dev.yaml`) opts out with `console: ""` and also holds the PII-leaking Hibernate bind logger and `logging.pattern.correlation` (plain text shows no MDC otherwise). `infrastructure/logging/RequestIdFilter` (`@Component`, `HIGHEST_PRECEDENCE`, outside the security chain so 401/429 get an id) generates a UUID — client `X-Request-Id` is not trusted until a trusted proxy exists (same trigger as `forward-headers-strategy`) — puts it in MDC, sets `X-Request-ID` *before* the chain (Tomcat silently drops headers after commit), and owns cleanup with `MDC.clear()` in `finally`; inner code only puts. `JwtAuthenticationFilter` puts `userId` from the JWT `userId` claim; tokens without it skip the put but still authenticate (observability fails open). `@Async` gets MDC via the unique `TaskDecorator` bean in `AsyncConfig` (a second bean silently disables it). Log field names (`requestId`, `userId`, `cacheKey`) are a contract pinned by `StructuredLoggingIntegrationTest`.
- Uniqueness races: friendly pre-check + DB unique constraint as the real guard (catch `DataIntegrityViolationException`). Rethrow the domain exception with our message *and* the cause (`new DuplicateEmailException(msg, e)`) — never the cause alone: `RuntimeException(cause)` sets the message to `cause.toString()`, which would become the client-facing `detail`. Mapping by constraint name instead of by guess is B-10.
- Error contract (P4-03): every error is RFC 9457 `application/problem+json` via Spring `ProblemDetail`. Errors with their own meaning get `type: /problems/<kebab-case>` (relative, not resolvable — clients branch on `type`; renaming one is breaking) and one fixed `title` per type; framework exceptions (404/405/415…), the 500 and the filter-layer 401/403/429 stay `about:blank`. Validation 400s add `errors: [{"field","detail"}]`, sorted by field then detail (nulls last). `detail` is always text we wrote — never a framework/DB `getMessage()` (500 and `unreadable-body` use fixed text). `GlobalExceptionHandler extends ResponseEntityExceptionHandler`: override its `handleXxx` hooks, because a second `@ExceptionHandler` for a type the base already handles fails startup as ambiguous; the catch-all logs at ERROR. The filter layer (`AuthenticationEntryPoint`, `AccessDeniedHandler`, `RateLimitFilter`) never reaches the advice and writes through `ProblemDetailResponseWriter`, which must use Boot's `ObjectMapper` bean (it carries `ProblemDetailJacksonMixin`; `new ObjectMapper()` nests extensions under `"properties"`) and sets `instance` itself; `WWW-Authenticate`/`Retry-After` headers stay. Don't drop the `AccessDeniedHandler`: without it a 403 goes through `sendError` → error dispatch → Boot's default JSON on GET, a bodiless 401 on POST. OpenAPI documents errors with the doc-only records `ProblemSchema`/`ValidationProblemSchema` (springdoc can't see the mixin), pinned by `ApiDocsIntegrationTest`.

## Conventions & environment

- Conventional commits (`feat(url): …`, `fix(config): …`); work on `dev`, PR to `main`.
- Line endings are pinned by `.gitattributes` (`* text=auto eol=lf`; `*.bat` CRLF). The owner's IDE may still write CRLF files — harmless to the index, but if a large diff appears, check `git diff --ignore-cr-at-eol` before assuming real changes. Verify `.gitattributes` edits with `git check-attr`. Stage intended paths only.
- `.git-blame-ignore-revs` lists bulk formatting/line-ending commits; add new ones there.
- Repo lives on ext4 inside WSL2 (`~/Projects/url-shortener`), moved from `/mnt/d` on 2026-08-17.
- `frontend/` is an empty placeholder.
