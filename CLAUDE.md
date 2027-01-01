# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## What this repository is

A URL-shortener backend the owner is building **to learn backend engineering**. Learning quality outranks delivery speed. A Socratic tutor system lives in `.claude/skills/backend-tutor/` and drives most sessions.

**Hands-off rule (applies to EVERY session, not just tutor sessions):** do not create or edit files under `backend/src/` — production *or* test code — unless the user explicitly asks you to write it for them; a request covers that one change, not the next file or the next session. Default to guidance: explain, show minimal snippets in chat, give step checklists; the learner types the code. Writing docs, learning notes, and `.claude/` files when asked is fine. When a roadmap task's deliverable lives outside `backend/src` (compose, nginx, `scripts/`, workflows, README, `docs/deploy.md`), the learner still writes it by default — ask who writes it before starting (tutor SKILL.md, Quality Contract 1).

**Working language:** talk to the user in Traditional Chinese; code, identifiers, commands and commit messages are in English. `docs/learning/` notes and review reports are in Chinese; `docs/url-shortener-analysis.md` and `README.md` are in English.

## Read before working

- `.claude/skills/backend-tutor/PROJECT-NOTES.md` — learner profile, environment quirks, and the index to `references/` (settled architecture decisions, known traps, per-task session log). Read first in any session touching the backend; look up `references/` with `find-notes.sh '<task id or class>'` instead of reading it whole.
- `PROJECT-NOTES.md` and `references/session-log.md` are gitignored: they exist only on the owner's machine (the repository is public). Never `git add -f` them, and skip them if they are missing. Never write real IP addresses, AWS ids or personal details into tracked files; use placeholders such as `<elastic-ip>`.
- `docs/url-shortener-analysis.md` — the roadmap. Progress = its `- [ ]` checkboxes; the first unchecked task is the frontier (`bash .claude/skills/backend-tutor/frontier.sh` prints it; don't grep the checkbox list — task lines run to about 2,000 characters), except in the Backlog, where the next task is the first unfinished item of *Suggested order* at the top of that section. Never tick a checkbox for the user（教過 ≠ 做完）.
- `docs/code-review-2026-12-01.md` (latest; B-01 and Phase 4.6 → Phase 4.7), `docs/code-review-2026-11-15.md` (full-project cross-layer review → Phase 4.6, B-24), `docs/code-review-2026-11-09.md` (Phase 3.6 + 4, B-16, B-17), `docs/code-review-2026-10-27.md` (Phase 3.5), `docs/code-review-2026-10-16.md` (Phase 2.5 + 3) and `docs/code-review-2026-07-08.md` — known defects with teaching notes and acceptance criteria. Some known defects are deliberately deferred to Backlog tasks (e.g. B-08, B-10) — do not silently fix them.
- Learning notes: `docs/learning/P{phase}-{task}-{slug}.md` (template in the tutor SKILL.md).

### Path-scoped rules (`.claude/rules/`)

Claude Code loads a rule file by itself when a file matching its `paths` is read, edited or written — not for `sed -i`, and not when no such file is opened. Read the rule file yourself before discussing one of these areas without opening its files, before adding a file to it (a new name may match no pattern), and before changing its keys in `application.yaml` (which matches no rule on purpose). Everything in these files is a settled decision: discuss trade-offs if asked, don't overturn.

- `auth.md` — registration toggle, refresh tokens, suspended accounts, CORS, the refresh cookie and its CSRF header
- `links.md` — redirect, cache, soft delete, anonymous links, link list, uniqueness races
- `api-errors.md` — input limits, error contract (RFC 9457)
- `clicks.md` — click recording, stats, the stats endpoint
- `rate-limit.md` — the per-address and per-account policies, the stats concurrency limit, bucket keys, test capacities
- `logging.md` — JSON logs, request id, MDC
- `nginx.md` — `upstream app`, client IP, browser error pages, recreating nginx
- `deploy.md` — compose wiring, deployment, image pins, Dependabot, backups and monitoring
- `ci.md` — the `smoke` and `frontend` jobs, what `smoke.sh` checks
- `loadtest.md` — k6 against the local stack
- `frontend.md` — pnpm commands, structure, deployment and security headers

Kept here because the mistake is silent, or is made without opening a matching file:

- Never put `proxy_set_header` inside a `location` in `docker/nginx/default.conf`: it switches off the two `server`-level ones, clients can then spoof `X-Forwarded-For`, and no test sees it.
- Never add a `paths` filter to `ci.yml`: it filters the whole workflow, and a required check that does not run blocks the PR.
- Never run `scripts/smoke.sh` or `loadtest/` against production. Locally, a sixth `smoke.sh` run gets 429 at step 1 (the register limit: 5, then one every 4 hours): `docker compose restart app`. The site-wide 50 new accounts per 24 hours is counted in the database, so a restart does not reset it.
- A new login path must check `User.isSuspended()` and, if it creates accounts, go through the registration flag in `UserService`. A new endpoint that reads or sets the refresh cookie must be added to `SecurityConfig`'s CSRF list.
- `user_id IS NULL` means an anonymous link. Deleting an account keeps its `users` row and replaces the contents (`docs/deploy.md`, *Delete an account*): never `DELETE` that row, or its links count as anonymous.
- An `addKeyValue` key must never repeat an MDC key (such as `userId`): the whole log line is lost. A second `TaskDecorator` bean silently disables MDC in `@Async`.
- Never roll the app back past V7 while an account is suspended, past `sha-5be7420` while registration is open (no account limits before it, and no error says so), or past `sha-2cef2e2` while the frontend runs.
- Never put a lock or lifecycle rule on the backup repo bucket. Cloudflare's IP ranges exist twice, in `docker/nginx/cloudflare-realip.conf` and the AWS prefix list: change both.

## Commands

Gradle runs from `backend/`:

```bash
cp .env.example .env                  # once, from repo root; fill in values (.env is gitignored)
docker compose up -d postgres redis   # from repo root; for bootRun (localhost:5432 / 6379); .env must already have DB_* and JWT_SECRET
docker compose up -d --build --wait   # full stack behind nginx on 127.0.0.1:80; the app's 8080 is not published, so bootRun can run alongside
scripts/smoke.sh                      # from repo root, against that stack: the main flow, what CI's required smoke job runs (leaves a smoke-* account and link)
./gradlew test                        # unit + slice + integration
./gradlew unitTest                    # everything except integration/, no Docker, ~25 s; for quick feedback, not a replacement for check
./gradlew check                       # what CI's test job runs: test + JaCoCo 80% line-coverage gate + spotlessCheck
./gradlew test --tests "com.urlshortener.backend.service.UrlServiceTest"   # single class
set -a; source ../.env; set +a; ./gradlew bootRun   # start on :8080; reads DB_* and JWT_SECRET env vars, no fallback
```

- `--build` is needed after code or `application.yaml` changes (both live in the image); compose-only changes just need `up -d`. The app and the frontend publish no port (P4-06, P5-06): nginx (`docker/nginx/default.conf`, `127.0.0.1:80`) is the only entry — reach the app directly with `docker compose exec app curl …`. If one `up` recreates the app together with another service (B-19: `--build` rebuilt the postgres image too), the app can come back on a new IP and nginx answers 502 (`connect() failed … upstream: "http://<old ip>:8080…"`, `rid=-`) — run `docker compose up -d --force-recreate nginx`.
- Registration is off unless `APP_REGISTRATION_ENABLED=true` is set (B-17): `.env.example` has it; if register returns 403 locally, the `.env` is missing that line — add it by hand. Smoke-test redirects with GET (`curl -s -o /dev/null -w '%{http_code}'`), never `curl -I`: HEAD is not permitted on `/{code}` and returns 401 (B-18).
- Spring does not read `.env` itself — `bootRun` needs the `DB_*` vars exported (or set in the IDE run configuration). If they're missing, startup fails with `password authentication failed for user "${DB_USER}"`: `@ConfigurationProperties` passes unresolved placeholders through literally.
- `jwt.secret: ${JWT_SECRET}` has no fallback on purpose (P3.5-02 — never add one back): unset → `Could not resolve placeholder 'JWT_SECRET'` (`@Value` fails fast); set-but-empty or < 32 bytes → jjwt `WeakKeyException`. Generate with `openssl rand -base64 32` and paste the output into `.env`.
- Changing `DB_USER`/`DB_PASSWORD` in `.env` does not change an existing postgres volume's credentials (the image only applies them to an empty data dir).
- Integration tests use Testcontainers (singleton containers started in `IntegrationTestBase`'s static block): they create their own postgres/redis via `@ServiceConnection`, so neither local compose nor `.env` is needed for tests — but a running Docker daemon is. `jwt.secret` comes from `@TestPropertySource` on `IntegrationTestBase`: don't move it into `@SpringBootTest(properties)` (several subclasses redeclare `@SpringBootTest`, which drops the parent's properties), and never add `src/test/resources/application.yaml` (it shadows the main one).
- Flyway migrations (`backend/src/main/resources/db/migration/`) are append-only: never edit an applied `V*` file; add a new version. Flyway needs `spring-boot-starter-flyway` (B-21): Boot 4 moved its auto-configuration into that module, and with `flyway-core` alone nothing runs the migrations — tests fail on their empty database, but production starts and silently skips every new migration that leaves the entities unchanged (an index, a data fix).
- Formatting is a gate: Spotless (palantir-java-format) runs in `check`, and CI's required `test` job runs `./gradlew check` — run `check`, not only `test`, before calling a change done; `./gradlew spotlessApply` fixes formatting. No other Java linter is configured (the frontend has oxlint and oxfmt).

## Architecture (hexagonal — `backend/src/main/java/com/urlshortener/backend/`)

- `domain/` — pure Java, no Spring imports: models (`Url`, `User`, `ClickEvent`, `RedirectTarget`), **ports** (interfaces: the repositories and `UrlCache`), `Base62Encoder`.
- `application/` — services (`UrlService`, `UserService`) + DTOs; transaction boundaries live here.
- `infrastructure/` — adapters: `persistence/` (JPA entities + `Jpa*RepositoryAdapter` implementing the ports), `cache/RedisCacheService` (implements `UrlCache`), `security/` (JWT provider/filter, `RateLimitFilter`, `SecurityConfig`, `ProblemDetailResponseWriter`).
- `interfaces/rest/` — controllers + `GlobalExceptionHandler` (RFC 9457 problem details — see `.claude/rules/api-errors.md`).
- Dependency direction is pinned by `ArchitectureTest` (ArchUnit): domain depends on neither Spring nor any outer layer; application never depends on infrastructure (adapters are reached only through ports). A type goes in the innermost layer that uses it — `RedirectTarget` is in `domain/model` because the `UrlCache` port returns it.
- Production code uses Jackson 3 only (`tools.jackson.*`; annotations stay in `com.fasterxml.jackson.annotation`), pinned by the ArchUnit rule `production_code_uses_jackson3_only` (B-21). springdoc keeps Jackson 2 on the classpath, so Jackson 2 code still compiles, but Boot 4 builds only a Jackson 3 `JsonMapper`: injecting a Jackson 2 `ObjectMapper` fails at startup, and one made with `new` misses Boot's configuration. Jackson 3 exceptions are unchecked: keep the `catch` in `RedisCacheService.get` (unreadable value → miss), the compiler no longer asks for it.

Settled design decisions — rationale in `README.md` and PROJECT-NOTES; discuss trade-offs if asked, don't overturn. The others are in `.claude/rules/`:

- Short codes: reserve the id via `SELECT nextval('urls_id_seq')` → Base62-encode → single INSERT (collision-free, race-free, shortest codes).

## Conventions & environment

- Conventional commits (`feat(url): …`, `fix(config): …`); work on `dev`, PR to `main` (merge commits only — squash and rebase make `dev` and `main` diverge). The learner commits their own work: give the `git add` paths and the message, and commit yourself only when asked. Before any commit run `git status --short`: a letter in the first column means the file is already in the index (IntelliJ stages new files as empty shells, shown as `AM`), and a plain `git commit` takes it along.
- Experiments: run them in the scratchpad or in throwaway containers and compose projects with their own names. If one has to touch the learner's local stack, remove the data it created and say what is left (a sequence cannot be rolled back). Never send requests to the live site or log in to the VM unless the user asks.
- Line endings are pinned by `.gitattributes` (`* text=auto eol=lf`; `*.bat` CRLF). The owner's IDE may still write CRLF files — harmless to the index, but if a large diff appears, check `git diff --ignore-cr-at-eol` before assuming real changes. Verify `.gitattributes` edits with `git check-attr`. Stage intended paths only.
- `.git-blame-ignore-revs` lists bulk formatting/line-ending commits; add new ones there.
- Repo lives on ext4 inside WSL2 (`~/Projects/url-shortener`), moved from `/mnt/d` on 2026-08-17.
