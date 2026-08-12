# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## What this repository is

A URL-shortener backend the owner is building **to learn backend engineering**. Learning quality outranks delivery speed. A Socratic tutor system lives in `.claude/skills/backend-tutor/` and drives most sessions.

**Hands-off rule (applies to EVERY session, not just tutor sessions):** do not create or edit files under `backend/src/` — production *or* test code — unless the user explicitly asks you to write it for them. Default to guidance: explain, show minimal snippets in chat, give step checklists; the learner types the code. Writing docs, learning notes, and `.claude/` files when asked is fine.

## Read before working

- `.claude/skills/backend-tutor/PROJECT-NOTES.md` — learner profile, settled architecture decisions, known traps. Read first in any session touching the backend.
- `docs/url-shortener-analysis.md` — the roadmap. Progress = its `- [ ]` checkboxes; the first unchecked task is the frontier. Never tick a checkbox for the user（教過 ≠ 做完）.
- `docs/code-review-2026-07-08.md` — known defects with teaching notes and acceptance criteria. Several current "bugs" are intentional pending tasks (P2.5-01…07) — do not silently fix them.
- Learning notes: `docs/learning/P{phase}-{task}-{slug}.md` (template in the tutor SKILL.md).

## Commands

Gradle runs from `backend/`:

```bash
docker compose up -d postgres redis   # from repo root; app expects localhost:5432 / 6379
./gradlew test                        # unit + slice + integration
./gradlew test --tests "com.urlshortener.backend.service.UrlServiceTest"   # single class
./gradlew bootRun                     # start on :8080
```

- Integration tests use Testcontainers (singleton containers started in `IntegrationTestBase`'s static block): they create their own postgres/redis, so local compose isn't needed for tests — but a running Docker daemon is.
- Flyway migrations (`backend/src/main/resources/db/migration/`) are append-only: never edit an applied `V*` file; add a new version.
- No linter is configured.

## Architecture (hexagonal — `backend/src/main/java/com/urlshortener/backend/`)

- `domain/` — pure Java, no Spring imports: models (`Url`, `User`, `ClickEvent`), repository **ports** (interfaces), `Base62Encoder`.
- `application/` — services (`UrlService`, `UserService`) + DTOs; transaction boundaries live here.
- `infrastructure/` — adapters: `persistence/` (JPA entities + `Jpa*RepositoryAdapter` implementing the ports), `cache/RedisCacheService`, `security/` (JWT provider/filter, `RateLimitFilter`, `SecurityConfig`).
- `interfaces/rest/` — controllers + `GlobalExceptionHandler` (structured error contract: 400/401/404/409/410).

Settled design decisions — rationale in `README.md` and PROJECT-NOTES; discuss trade-offs if asked, don't overturn:

- Short codes: reserve the id via `SELECT nextval('urls_id_seq')` → Base62-encode → single INSERT (collision-free, race-free, shortest codes).
- Redirect returns **302** (keeps per-click analytics possible); lookup resolves `short_code` first, then `custom_alias`; both columns share one uniqueness namespace at creation time.
- Cache: cache-aside on read, key `url:{code}`, TTL = min(remaining URL lifetime, configured default).
- Uniqueness races: friendly pre-check + DB unique constraint as the real guard (catch `DataIntegrityViolationException`).

## Conventions & environment

- Conventional commits (`feat(url): …`, `fix(config): …`); work on `dev`, PR to `main`.
- **Do not `git add -A`**: until task P2.5-06 lands, dozens of files show phantom CRLF-only modifications (WSL2 + Windows drive). Stage intended paths only; identify noise with `git diff --ignore-cr-at-eol`.
- Repo lives on `/mnt/d` under WSL2 — slow Gradle builds are the environment, not a regression.
- `frontend/` is an empty placeholder.