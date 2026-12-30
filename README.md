# URL Shortener

**English** | [繁體中文](README.zh-TW.md)

**Live:** <https://url.sanzero.me> — try `curl -s -o /dev/null -w '%{http_code} %{redirect_url}\n' https://url.sanzero.me/hello`. Registration on the live site is temporarily closed, but anyone can create a short link without an account at <https://url-app.sanzero.me> (it expires within 24 hours); to try the whole API, run it locally with the [Quick start](#quick-start-docker-compose). To report a short link used for phishing or malware, see [Reporting abuse and security issues](#reporting-abuse-and-security-issues).

A URL-shortener backend in **Java 21 / Spring Boot 4.1**, built to practise backend engineering end to end: a hexagonal architecture enforced by tests, PostgreSQL as the source of truth with a Redis cache in front of redirects, JWT authentication, per-IP rate limiting, asynchronous click analytics, and a stable RFC 9457 error contract. CI runs unit, slice and Testcontainers integration tests plus a format check on every pull request, then runs the main flow against the full Compose stack.

**Stack:** Java 21 · Spring Boot 4.1 (Web, Security, Data JPA, Data Redis, Validation, Actuator) · PostgreSQL 16 + Flyway · Redis 7 · jjwt · Bucket4j · springdoc-openapi · JUnit 5, Mockito, Testcontainers, ArchUnit · Gradle (Kotlin DSL), Spotless · Docker Compose · Nginx · GitHub Actions · AWS EC2 · Cloudflare

## Features

- **Short links**: turn a long `http`/`https` URL into a Base62 short code — signed in, or anonymously when the server allows it.
- **Anonymous links**: off by default (`app.anonymous-links.enabled`); the live site turns them on. A request with no `Authorization` header (an invalid or expired token is a `401`, never anonymous) creates a link that expires within 24 hours and cannot take a custom alias. It has no owner, so nobody can see its stats or deactivate it through the API. The whole site creates at most 120 anonymous links in any 24 hours.
- **Custom aliases**: signed-in users can choose their own alias; the generated short code still works.
- **Redirect**: anyone can open `/{code}` — short code or alias — and gets a `302` to the original URL.
- **Accounts**: register and log in with email and password; API calls carry a 15-minute JWT access token, and a refresh token, kept in an `HttpOnly` cookie, renews it for up to 7 days without the password. Logging out ends that login.
- **Click analytics**: owners see all-time clicks and daily clicks for the last 7 days (UTC).
- **Expiration**: a link can carry an `expiresAt` (at most one year ahead; a signed-in user can omit it for a link that never expires); after that its redirect returns `410 Gone`.
- **Deactivation**: owners can deactivate a link; its redirect then returns `410 Gone`, while its click history and its code are kept.
- **Rate limiting**: per-IP limits on creating links, logging in, registering, refreshing tokens and logging out (`429` with `Retry-After`); anonymous creation has its own, stricter limit. Reading stats, listing links and deactivating them are limited per account.
- **Account limits**: one account creates at most 10 links in any 24 hours, one IP (an IPv6 /64) registers 5 accounts and then one every 4 hours, and the whole site accepts about 50 new accounts in any 24 hours ([why a site-wide limit](#limits-on-new-accounts)).

## Architecture

```mermaid
%%{init: {"flowchart": {"wrappingWidth": 480}}}%%
flowchart TB
    client(["Client"]) --> nginx["nginx<br/>reverse proxy · sets X-Forwarded-For"]
    nginx --> filters

    subgraph boot["Spring Boot app"]
        filters["Filters<br/>RequestId → RateLimit → JwtAuthentication"]
        rest["interfaces<br/>REST controllers · GlobalExceptionHandler (RFC 9457)"]
        services["application<br/>AuthService · UrlService · UserService<br/>AnalyticsService · ClickService (@Async)"]
        domain["domain<br/>models: Url · User · ClickEvent · RefreshToken<br/>ports: repositories · UrlCache<br/>AccessTokenIssuer · AnonymousLinkQuota"]
        adapters["infrastructure<br/>JPA adapters · RedisCacheService<br/>JwtTokenProvider · InMemoryAnonymousLinkQuota"]
        filters --> rest --> services -->|"calls ports"| domain
        adapters -.->|"implements ports"| domain
    end

    adapters --> pg[("PostgreSQL 16<br/>schema by Flyway")]
    adapters --> redis[("Redis 7")]

    classDef edge fill:#fde68a,stroke:#b45309,color:#1f2937
    classDef service fill:#bfdbfe,stroke:#1d4ed8,color:#1f2937
    classDef core fill:#fecaca,stroke:#b91c1c,color:#1f2937
    classDef data fill:#bbf7d0,stroke:#15803d,color:#1f2937
    class nginx edge
    class filters,rest,services,adapters service
    class domain core
    class pg,redis data
```

Solid arrows follow a request; the dotted one shows that `infrastructure` depends on the domain, not the other way round. Transaction boundaries live in `application`, which reaches adapters only through ports.

The dependency direction is a test, not a convention: `ArchitectureTest` (ArchUnit) fails the build if the domain depends on Spring or on any outer layer, or if `application` depends on `infrastructure`.

## Key design decisions

| Decision | Why | Cost we accept |
|---|---|---|
| Short code = Base62 of an ID reserved with `nextval` | Shortest possible codes; collision-free and race-free across instances; one INSERT | Sequential codes are enumerable ([details](#short-code-generation)) |
| Redirect with `302`, not `301` | Browsers don't cache it, so every click reaches the server and can be counted | Every click costs a request — kept cheap by the Redis cache |
| Cache-aside in Redis; deactivation evicts **after** the DB commit | Redirects are read-heavy; the DB stays the source of truth | One narrow race can leave a deactivated link cached for up to 12 h; a repeat `DELETE` repairs it |
| Soft delete (`is_active = false`) | Click history survives, and a retired code is never handed to someone else | Every read path must check `is_active`; rows are never removed |
| Clicks recorded `@Async`, best-effort | The redirect never waits for an INSERT | Clicks can be dropped when the queue is full or lost on restart |
| Stats queries are limited twice: per account, and to two at a time for the whole site | They are the slowest queries and share the connection pool with redirects. The first limit keeps one account from crowding out the others; the second keeps connections free for redirects | At a busy moment a user can get `503` and has to try again |
| Nginx in front; the app trusts `X-Forwarded-For` only from private-network peers | One entry point; per-client rate limits still work behind the proxy, and a forged header from anyone else is ignored | Behind Cloudflare, nginx keeps Cloudflare's IP ranges in a hand-maintained list ([details](#client-ip-behind-the-proxy)) |
| Refresh tokens are random, stored as SHA-256 hashes in PostgreSQL, rotated on every use | Logins can be revoked without another datastore; a used token coming back reveals a theft and ends that login ([details](#refresh-tokens)) | Expired rows need a cleanup job; a client that refreshes twice at once is logged out |
| Errors are RFC 9457 `application/problem+json` with a stable `type` | Clients branch on `type`, not on message text | Renaming a `type` is a breaking change |
| Images built in CI on an ARM runner, deployed by commit tag plus digest (`sha-…@sha256:…`) | The VM runs exactly the image CI built from a tested commit — a tag pushed again cannot change it; a rollback is one line of `docker-compose.versions.yaml`, whose git history is the deploy log | Every deploy restarts the only instance (a short outage) |

## Deployment

The live service runs on one AWS EC2 instance (`t4g.small`, ARM, Docker Compose) behind Cloudflare. Solid arrows are requests; dotted ones are deploys and backups:

```mermaid
%%{init: {"flowchart": {"wrappingWidth": 480}}}%%
flowchart TB
    user(["Browser / curl"]) -->|HTTPS| cf["Cloudflare<br/>TLS · DDoS protection"]
    cf -->|"HTTPS · Full (strict)"| nginx

    subgraph vm["AWS EC2"]
        nginx["nginx<br/>real client IP · routes by host"]
        nginx -->|url-app.sanzero.me| fe["Frontend<br/>React, static files"]
        nginx -->|url.sanzero.me| app["Spring Boot API"]
        app --> pg[("PostgreSQL")]
        app --> redis[("Redis")]
    end

    pg -.->|"backups + WAL"| r2[("Cloudflare R2")]
    ci["GitHub Actions"] -.->|"push images"| ghcr[("GHCR")]
    ghcr -.->|"manual deploy"| vm

    classDef edge fill:#fde68a,stroke:#b45309,color:#1f2937
    classDef service fill:#bfdbfe,stroke:#1d4ed8,color:#1f2937
    classDef data fill:#bbf7d0,stroke:#15803d,color:#1f2937
    classDef delivery fill:#e9d5ff,stroke:#7e22ce,color:#1f2937
    class cf,nginx edge
    class fe,app service
    class pg,redis,r2 data
    class ci,ghcr delivery
```

- Cloudflare terminates TLS for browsers; the instance's firewall accepts port 443 only from Cloudflare's IP ranges, so nobody can bypass it.
- nginx takes the client IP from Cloudflare's header only when the connection really comes from Cloudflare, and passes a single trusted value on to the app ([details](#client-ip-behind-the-proxy)).
- Alerts reach the operator by email: UptimeRobot checks both hosts from outside; the instance reports backups, WAL archiving and disk space to Healthchecks.io, and, in two checks of their own, bursts of new links and accounts, and Google Safe Browsing flags on either host or on the destination of a recent link ([monitoring](docs/deploy.md#monitoring-and-alerts)).
- Merging into `main` builds an arm64 image and pushes it to GHCR tagged with the commit; a deploy is a pull request that pins that tag and its digest in `docker-compose.versions.yaml`.

Deploy, rollback and maintenance steps: [`docs/deploy.md`](docs/deploy.md).

## Quick start (Docker Compose)

Requires Docker with Compose v2.

```bash
cp .env.example .env    # first time only: this overwrites an existing .env
# Edit .env: set DB_NAME, DB_USER and DB_PASSWORD,
# and set JWT_SECRET to the output of: openssl rand -base64 32
docker compose up -d --build --wait
curl -fsS http://127.0.0.1/readyz
```

Compose refuses to start until `DB_*` and `JWT_SECRET` are set (an empty `JWT_SECRET=` counts as missing). Requests go through Nginx on `127.0.0.1:80`; the app's own port is not published, and neither is the Actuator port `8081`. Every published port binds to `127.0.0.1`.

Try the main flow with the smoke script (needs `curl` and `jq`). It runs the steps below, checks every status code, and stops at the first one that differs:

```bash
scripts/smoke.sh                        # http://127.0.0.1 by default; another base URL can be passed as the first argument
```

| Step | Request | Expected |
|---|---|---|
| 1 | `POST /api/auth/register` | `201` |
| 2 | `POST /api/auth/login` (returns `accessToken`; the refresh token arrives as a cookie, which curl keeps in a cookie jar) | `200` |
| 3 | `POST /api/auth/refresh` with the cookie (returns a new access token and replaces the cookie; the steps below use the new access token) | `200` |
| 4 | `POST /api/urls` with a `customAlias` | `201` |
| 5 | `GET /{alias}` | `302` |
| 6 | `GET /api/urls/{alias}/stats` | `200` |
| 7 | `DELETE /api/urls/{alias}` | `204` |
| 8 | `GET /{alias}` again | `410` |
| 9 | `POST /api/auth/logout` with the cookie (clears it) | `204` |
| 10 | `POST /api/auth/refresh` with that token again, sent explicitly because the jar is now empty | `401` |
| 11 | `POST /api/urls` without an `Authorization` header (anonymous; needs `APP_ANONYMOUS_LINKS_ENABLED=true`, as in `.env.example`) | `201` |
| 12 | `GET /{shortCode}` with the code from that response | `302` |
| 13 | `GET /login` with `Host: url-app.sanzero.me` (Nginx hands it to the frontend container, which answers with the frontend's `index.html` and the security headers: the Content-Security-Policy, `nosniff` and HSTS) | `200` |
| 14 | `GET /assets/missing.js` with the same `Host` (a missing asset is a `404`, not `index.html`, and still carries the security headers) | `404` |
| 15 | `GET /.well-known/security.txt` (Nginx serves it from `docker/nginx/static/`: `text/plain; charset=utf-8` with a `Contact:` line) | `200` |
| 16 | The same with `Host: url-app.sanzero.me` (the content is checked too: without its own `location`, the frontend would answer `200` with `index.html`) | `200` |
| 17 | `GET /` (the short-link host's root redirects to `https://url-app.sanzero.me/`, whose footer lists where to report) | `302` |
| 18 | `GET /{alias}` of the deactivated link with `Accept: text/html`, as a browser sends (Nginx swaps the JSON for a page a person can read, with `Cache-Control: no-store`) | `410` |
| 19 | The same without that header (an API client still gets `application/problem+json`) | `410` |
| 20 | `GET /favicon.ico` on the short-link host (Nginx answers it itself) | `404` |

Steps 2, 3, 9 and 10 also send the `X-CSRF-Protection` header ([why](#refresh-tokens)).

Each run registers a new `smoke-<timestamp>-<random>` account and alias, so the script can be run again; both stay in the database (deleting a link only deactivates it), and so does the anonymous link, which expires within 24 hours. One address can run it five times; after that step 1 answers `429`, and allows one more run every 4 hours. `docker compose restart app` resets that limit, which lives in memory. The site-wide limit of 50 new accounts in 24 hours is counted in the database, so a restart does not reset it. Don't point it at the live site: registration is closed there, so step 1 returns `403`. CI runs the same script against a fresh Compose stack on every pull request (the `smoke` job), so the script, not this table, is the source of truth.

## Local development

Requires JDK 21 and a running Docker daemon.

```bash
cp .env.example .env                    # once; fill in the values as above
docker compose up -d postgres redis     # dependencies only
cd backend
set -a; source ../.env; set +a          # Spring does not read .env itself
./gradlew bootRun                                          # JSON logs
./gradlew bootRun --args='--spring.profiles.active=dev'    # plain-text logs, SQL logging, Swagger UI
```

`bootRun` listens on `localhost:8080`. The Compose stack can keep running alongside it: its `app` publishes no port and is reached only through Nginx on port 80.

### Tests and checks

```bash
cd backend
./gradlew test             # unit, slice and integration tests
./gradlew check            # tests + Spotless format check (CI's test job)
./gradlew spotlessApply    # format the code
```

Integration tests start their own PostgreSQL and Redis with Testcontainers, so they need Docker but neither `.env` nor the Compose stack.

### Load test

The target is a redirect p99 under 50 ms at 500 requests per second. [k6](https://grafana.com/docs/k6/latest/) sends the load through Nginx, and a run passes only if at least 99.9% of the responses have the expected status and no request was skipped. Each run lasts 75 seconds, because a shorter one missed the problem described below.

| Request | Work per request | p99 | Result |
|---------|------------------|-----|--------|
| Cached link (`302`) | 1 Redis read | 1.96 ms | pass |
| Unknown code (`404`) | 1 Redis read, 2 `SELECT`s | 2.84 ms | pass |
| Deactivated link (`410`) | 1 Redis read, 1 `SELECT` | 2.32 ms | pass |

- **What it found**: Nginx opened a new connection to the app for every request. A closed connection holds its local port for 60 seconds, so 500 requests per second used up all 28,232 ports within a minute, and 7% of a 75-second run failed with `502`. An `upstream` block, which keeps connections open for reuse, brought that to 0.
- **Above the target**: in 12-second runs all three cases still passed at 4,000 requests per second. For cached links, that took about two CPU cores (app, Nginx and Redis together).
- **After a restart**, the first 5 seconds are slow (p99 about 500 ms) while the JVM warms up; the next 5 seconds are back to about 2 ms.
- **Limits of these numbers**: they were measured in December 2026 on one 20-core development machine that also ran k6, with a healthy database. The live site is a smaller machine and has not been load-tested. 500 requests per second is an assumed load, not a measured one.

To repeat it, start the stack with `docker-compose.loadtest.yaml`, which raises the per-IP redirect limit (otherwise almost every response is `429`). Never use that file or this script against the live site.

```bash
docker compose -f docker-compose.yaml -f docker-compose.loadtest.yaml up -d --build --wait

# create a link that points nowhere, and note its shortCode
curl -s -H 'Content-Type: application/json' \
  -d '{"originalUrl":"https://loadtest.invalid/"}' http://127.0.0.1/api/urls

docker run --rm --network url-shortener_app_network -v "$PWD/loadtest:/loadtest:ro" \
  -e CODE=<shortCode> -e EXPECT=302 -e RATE=500 -e DURATION=75s \
  grafana/k6:2.4.0 run --quiet /loadtest/redirect.js

docker compose up -d --wait    # back to the normal limits
```

### Database migrations

Flyway applies `backend/src/main/resources/db/migration/` at startup. Migrations are append-only: never edit an applied `V*` file; add a new version.

### Git blame

`.git-blame-ignore-revs` lists bulk-reformatting commits (the Spotless baseline) that would otherwise dominate `git blame` and hide the commit that actually wrote each line.

Git does **not** read this file automatically. It is local config, so it does not travel with a clone — run this once per clone:

```bash
git config blame.ignoreRevsFile .git-blame-ignore-revs
```

GitHub's blame view picks the file up on its own, so this step is only needed locally.

Note that some IDE plugins implement their own blame and ignore this setting (GitToolBox's inline blame is one). If a reformatting commit still shows up on a line, compare against the CLI to see whether it is git or the IDE:

```bash
git blame -L 23,27 backend/src/main/java/com/urlshortener/backend/application/dto/CreateUrlRequest.java
```

## API overview

| Method | Path | Auth | Success | Purpose |
|---|---|---|---|---|
| `POST` | `/api/auth/register` | — | `201` | Create an account (rate-limited, and limited for the whole site); `403` while registration is closed, as it temporarily is on the live site |
| `POST` | `/api/auth/login` | — | `200` | Get a 15-minute access token; the refresh token is set as an `HttpOnly` cookie (rate-limited) |
| `POST` | `/api/auth/refresh` | — | `200` | Trade the refresh-token cookie for a new access token and a new cookie; the old token stops working, and presenting it again ends that login (rate-limited) |
| `POST` | `/api/auth/logout` | — | `204` | End the login the cookie belongs to and clear the cookie; also `204` without a cookie or for an unknown or already revoked token (rate-limited) |
| `POST` | `/api/urls` | Bearer, optional | `201` | Create a short link; optional `customAlias` (signed in only) and `expiresAt` (at most one year ahead; anonymous links expire within 24 hours, and a later `expiresAt` is cut to that). Without a token only while anonymous creation is enabled (rate-limited; at most 10 links per account in any 24 hours) |
| `GET` | `/api/urls` | Bearer | `200` | List your own links, deactivated and expired ones included: `?page=0&size=20&sort=created&direction=desc` (all optional, defaults shown; `size` 1–100). Returns `{items, page, size, total, totalPages}`; a page past the last one is `200` with empty `items` (rate-limited per account, together with `DELETE`) |
| `GET` | `/{code}` | — | `302` | Redirect by short code or alias; `410` once expired or deactivated. A browser (`Accept: text/html`) sees a page instead of the JSON for `404`, `410` and `429` |
| `GET` | `/api/urls/{code}/stats` | Bearer, owner | `200` | All-time clicks and daily clicks for the last 7 days (UTC) (rate-limited per account; `503` while two stats queries are already running) |
| `DELETE` | `/api/urls/{code}` | Bearer, owner | `204` | Deactivate a link; repeating it returns `204` again (rate-limited per account, together with the list) |
| `GET` | `/livez`, `/readyz` | — | `200` | Liveness and readiness probes |

Login, refresh and logout also require an `X-CSRF-Protection` header (any value; `401` without it) — see [Refresh tokens](#refresh-tokens).

Field-level details (request bodies, validation rules, every response) are in Swagger UI. It is disabled by default and enabled by the `dev` profile: start the app with `--spring.profiles.active=dev` (see [Local development](#local-development)) and open <http://localhost:8080/swagger-ui.html>.

### Errors

Every error is an RFC 9457 problem detail (`application/problem+json`). Errors with their own meaning have a `type` that clients can branch on. The one exception is a browser opening a short link that does not work: Nginx keeps the status and swaps the body for a page.

| Status | `type` |
|---|---|
| `400` | `/problems/validation-error` (adds `errors: [{"field", "detail"}]`), `/problems/unreadable-body`, `/problems/invalid-alias` |
| `401` | `/problems/invalid-credentials`, `/problems/invalid-refresh-token` (unknown, expired, revoked or reused — one type on purpose), `/problems/login-required` (a `customAlias` without signing in) |
| `403` | `/problems/access-denied`, `/problems/registration-closed` |
| `404` | `/problems/url-not-found` |
| `409` | `/problems/duplicate-alias`, `/problems/duplicate-email` |
| `410` | `/problems/url-expired`, `/problems/url-deactivated` |
| `429` | `/problems/anonymous-quota-exhausted` (the site-wide anonymous quota is used up; signed-in users are not affected), `/problems/daily-link-limit-reached` (this account created 10 links in the last 24 hours), `/problems/registration-quota-exhausted` (the whole site has no room for new accounts right now) |
| `503` | `/problems/stats-busy` (two stats queries are already running, whoever sent them) |

Everything else — framework errors such as `404`/`405`/`415`, a missing or invalid token (`401`), a missing `X-CSRF-Protection` header (`401`, or `403` when the request carries a valid access token), per-IP and per-account rate limiting (`429`), and `500` — uses `type: about:blank`. That `401` keeps its `WWW-Authenticate` header and that `429` its `Retry-After` header. `/problems/login-required` also carries `WWW-Authenticate: Bearer`; `/problems/daily-link-limit-reached` carries `Retry-After`, because the next free slot belongs to that account alone. `/problems/anonymous-quota-exhausted`, `/problems/registration-quota-exhausted` and `/problems/stats-busy` have none: anyone may take the next slot, so no waiting time would be honest.

The one exception is a cross-origin request from an origin, method or header that is not allowed: Spring's `CorsFilter` answers it with a plain-text `403 Invalid CORS request` before anything else runs. Only a client that forges its own `Origin` header can read that body — a browser hides any cross-origin response without `Access-Control-Allow-Origin` from the page — so it is left as it is.

## Design notes

### Short code generation

Short codes are generated by **Base62-encoding a database-allocated ID**.

#### How it works
1. Reserve an ID up front from a PostgreSQL sequence: `SELECT nextval('urls_id_seq')`.
2. Base62-encode that ID (`[a-zA-Z0-9]`) to produce the short code (e.g. `id=1 → "b"`).
3. Insert the row **once**, with the ID and short code already set.

#### Why this approach
- **Shortest codes**: sequential IDs are small numbers, so Base62 yields the shortest possible codes (~1–7 chars even for billions of URLs — the information-theoretic minimum).
- **Collision-free**: every ID is unique, so no hash-collision checks or retries are needed.
- **Race-free across instances**: `nextval` is atomic, so concurrent app instances never receive the same value (the database is the single shared authority).
- **Single INSERT, no invalid state**: the ID (and thus the short code) is known before insert, so the row is written once with `short_code` already set. (An earlier `IDENTITY`-based approach needed a second write and briefly left `short_code` NULL.)

#### Alternatives considered
| Strategy | Code length | DB round-trip | Uniqueness | Enumerable |
|----------|-------------|---------------|------------|------------|
| **Sequence + Base62 (current)** | shortest (~1–7) | 1 per create | guaranteed | yes (sequential) |
| Snowflake (64-bit) | ~11 (fixed) | none (in-process) | needs unique worker IDs | partly |
| UUID (128-bit) | ~22 | none | guaranteed | no |
| Hash + retry | ~2× (birthday paradox) | 1–N | probabilistic | no |

The sequence approach wins on **code length** and **simplicity** at this scale: URL creation is low-volume, and the 10k redirects/sec target is read traffic that never touches ID generation. Decentralized generators (Snowflake/UUID) are only warranted without a shared database, or at write volumes where the sequence becomes a bottleneck. Sequential codes are enumerable; if non-enumerability is required, a reversible bijection (e.g. a Feistel permutation) can scramble the ID before Base62 while keeping codes short and collision-free.

### Custom aliases

User-provided aliases share a single lookup namespace with generated codes: creation checks both columns (`existsByCustomAlias || existsByShortCode`) so an alias can never shadow a generated code, and redirects resolve `short_code` first, then `custom_alias`.

### Redirect cache

Redirects use cache-aside: look up `url:v2:{code}` in Redis; on a miss, read PostgreSQL, check that the link is active and not expired, and only then cache `{"id", "originalUrl"}`. The TTL is the shorter of the link's remaining lifetime and 12 hours. A cache hit knows only the ID and the destination, so anything that checks ownership or state reads the database instead.

```mermaid
sequenceDiagram
    actor B as Browser
    participant N as nginx
    participant A as Spring Boot app
    participant R as Redis
    participant P as PostgreSQL
    participant W as Async worker

    B->>N: GET /{code}
    N->>A: forward with the client IP
    Note over A: rate limit per client IP (429 if exceeded)
    A->>R: GET url:v2:{code}

    alt cache hit
        R-->>A: id + originalUrl
    else cache miss
        R-->>A: nil
        A->>P: find by short_code, then custom_alias
        P-->>A: row or nothing
        break unknown, deactivated or expired
            A-->>B: 404 unknown / 410 deactivated or expired
        end
        A->>R: SET with TTL = min(default, time to expiry)
    end

    A-)W: record click (masked IP, truncated User-Agent)
    A-->>B: 302 Found, Location: originalUrl

    Note over A,W: the redirect does not wait for the click INSERT
    opt within the site-wide click budget
        W->>P: INSERT click_events
    end
```

Deactivating a link evicts both of its keys (short code and alias) after the database commit — evicting before the commit would let a concurrent redirect re-cache the old row.

### Client IP behind the proxy

Rate limits and click analytics key on the client IP, so the app must still see it behind proxies. Each layer trusts only its direct neighbour:

```
user ──► Cloudflare ──► nginx ──────────────► app
         trusted by nginx                    trusts nginx only
         (IP ranges in                       (Boot's default private-network
          docker/nginx/                       list, which covers Docker networks)
          cloudflare-realip.conf)
```

- **Nginx** takes the client IP from `CF-Connecting-IP` only when the connection comes from a Cloudflare IP range, then **overwrites** `X-Forwarded-For` with that single value. Appending instead would let a client on a private network forge its IP, because Tomcat skips private addresses while reading the header from right to left.
- **The app** sets `server.forward-headers-strategy: native`: Tomcat's `RemoteIpValve` replaces `getRemoteAddr()` with the `X-Forwarded-For` value only when the direct peer is a private address. The app's port is not published, so only Nginx can be that peer. `ForwardedHeadersIntegrationTest` pins this on a real Tomcat (MockMvc never runs Tomcat valves).
- **Request IDs** flow outward: the app generates one per request and returns it in `X-Request-ID`; Nginx writes it, together with Cloudflare's `CF-Ray`, into its access log. A line there leads to the app's logs without trusting any incoming header.

### Cross-origin requests (CORS)

The frontend lives on its own origin, `https://url-app.sanzero.me`, so the browser asks before its API calls (a preflight `OPTIONS` without the token) and lets the page read a response only when the API allows it.

- **Answered before authentication.** Spring Security's `CorsFilter` runs ahead of rate limiting and the JWT check, answers the preflight itself, and adds the CORS headers before any later filter writes a `401` or `429` — so the frontend can read those errors and their `Retry-After`.
- **Exact origins only**, from `app.cors.allowed-origins`: empty by default (no cross-origin access at all), pinned to the frontend in `docker-compose.prod.yaml`, `http://localhost:5173` locally through `.env`. A wildcard, a missing scheme or a trailing slash stops the app at startup. Credentials are allowed (the refresh-token cookie), so a pattern such as `https://*.sanzero.me` would let any compromised subdomain read the API with the user's cookie.
- **Only what the frontend uses:** `/api/**`, `GET`/`POST`/`DELETE`, the `Authorization`, `Content-Type` and `X-CSRF-Protection` headers; `X-Request-ID` and `Retry-After` are exposed to JavaScript; browsers may cache a preflight for 2 hours.

### Refresh tokens

Logging in returns a 15-minute access token in the body and a refresh token in a cookie. `POST /api/auth/refresh` trades the cookie for a new access token and a new cookie, so a client stays logged in without sending the password again.

- **Format and storage**: a refresh token is 32 random bytes (Base64url). PostgreSQL stores only its SHA-256 hash, so a leaked database or backup holds no token that `/refresh` accepts. A fast hash is enough because 256 random bits cannot be guessed; BCrypt's per-hash salt would also make the row impossible to look up by hash.
- **Rotation**: a refresh marks the old token used with one conditional `UPDATE … WHERE used_at IS NULL AND revoked_at IS NULL AND expires_at > now()` and checks the row count, so of two concurrent requests with the same token exactly one succeeds. The new token keeps the login's `family_id` and its original expiry: a login lasts at most 7 days.
- **Reuse detection**: a used token coming back means two parties hold it, and the server cannot tell which one is legitimate, so it revokes every token of that login ([RFC 9700 §4.14.2](https://www.rfc-editor.org/rfc/rfc9700#section-4.14.2)). There is no grace period: a client that refreshes twice at once, or loses a response, is logged out.
- **The cookie**: `__Host-refresh_token`, `HttpOnly; Secure; SameSite=Strict; Path=/`, with `Max-Age` set to what is left of the login (7 days at login, less after each refresh). No response body carries the refresh token, so a script injected into the page (XSS) cannot read it. The `__Host-` prefix makes the browser refuse the cookie unless it is `Secure`, has `Path=/` and no `Domain`: another subdomain of `sanzero.me` cannot plant a cookie of the same name that the API would read first (cookie tossing). `SameSite` does not stop that, because every subdomain of `sanzero.me` is the same site.
- **CSRF**: the browser attaches the cookie by itself, so another page could make it send refresh or logout. Login, refresh and logout therefore require an `X-CSRF-Protection` header; only its presence is checked, and without it the answer is `401`. An HTML form cannot send a custom header, and `fetch` with one triggers a preflight that only the [allowed origin](#cross-origin-requests-cors) passes. Login is on the list so that another page cannot log the browser into the attacker's account. Spring Security's own CSRF tokens stay off. A new endpoint that reads or sets the cookie must be added to that list in `SecurityConfig`.
- **One error for every failure**: a missing cookie and unknown, expired, revoked and reused tokens all get `401 /problems/invalid-refresh-token`, so a response never confirms that a token was once real.
- **Logout** revokes the login the cookie belongs to, clears the cookie (`Max-Age=0`) and returns `204` even without a cookie or for an unknown or already revoked token ([RFC 7009 §2.2](https://www.rfc-editor.org/rfc/rfc7009#section-2.2)). Access tokens are not stored, so one keeps working for up to 15 minutes after logout.
- **Cleanup**: a daily job deletes rows that expired more than 7 days ago. A used but unexpired row is what reuse detection reads, so expiry is the only condition.

### Limits on new accounts

A limit per account is worth little while new accounts are free, so three limits work together:

| Limit | Stops | What it leaves open |
|---|---|---|
| 10 links per account in 24 hours | One account creating many links | Using another account |
| 5 registrations per IP, then one every 4 hours | One address opening many accounts | Using another address |
| About 50 new accounts in 24 hours, site-wide | Many addresses opening accounts together | — |

- **The site-wide limit is a temporary fuse.** Sites usually rely on email verification and a CAPTCHA instead, and this one has neither yet. One person runs it and cannot react to an alert at any hour, so the limit caps the damage until then. The price: once someone has used up the 50, nobody else can register either.
- **Counted in PostgreSQL, not in memory.** A deployment does not reset the per-account and site-wide counts, and a failed request does not use them up. The per-IP limit does live in memory.
- **Exact per account, approximate site-wide.** Creating a link locks the account's row before counting, so parallel requests cannot pass the limit. Registration takes no lock: requests that arrive together can push the total slightly past 50 (to about 59, with a pool of 10 connections), which matters less than making every registration wait for the one before it.
- **A full site reveals nothing.** The site-wide limit is checked before the email, so the answer is the same whether or not that email is registered.

### Learning notes

Each task has a detailed note in [`docs/learning/`](docs/learning/) (in Traditional Chinese) covering the options considered, the decision and how it is tested.

## Scope and known limitations

- **Open redirect**: anyone who can register can create links, and so can anyone at all while anonymous creation is enabled. Both are off by default (`app.registration.enabled`, `app.anonymous-links.enabled`); the live site keeps registration closed and anonymous creation open. Destinations are restricted to `http`/`https` but not screened for malicious sites (no blocklist, no warning page). Anonymous abuse is bounded rather than prevented: a link lives at most 24 hours, one IP (an IPv6 /64) can create at most 29 a day and the whole site 120, and a reported link is taken down by hand ([`docs/deploy.md`](docs/deploy.md#take-down-a-link)). Reports go to `abuse@sanzero.me` ([below](#reporting-abuse-and-security-issues)); a burst of new links or accounts raises an alert, and so does a Google Safe Browsing flag on either host or on the destination of a link from the last 7 days (looked up every 30 minutes). Checking each destination before the link is created is the likely next step.
- **Shared domain**: short links live on a subdomain of a personal domain. If an anonymous link is used for phishing and a blocklist flags the domain, other services on it may be flagged too. A domain used only for short links would contain that; but moving means the old links must keep working on the old domain, so the move waits until the domain is first flagged.
- **Single instance**: rate-limit buckets and the site-wide anonymous quota live in memory, so limits are per instance — a second instance would double them.
- **Operations**: one VM and manual deploys; backups (continuous WAL archiving plus a daily full backup) and alerts exist, but no metrics or dashboards ([`docs/deploy.md`](docs/deploy.md#known-gaps)).
- **Redis is required** for redirects: if it is down, redirects fail instead of falling back to the database.
- **Access tokens cannot be revoked**: they are checked by signature and expiry only, so one keeps working for up to 15 minutes after logout or after an account is locked.
- **Anonymous links have no marker of their own**: `user_id IS NULL` means either an anonymous link or a link whose owner was deleted (`ON DELETE SET NULL`). There is no account deletion yet, so today it always means anonymous, and the health check counts anonymous links that way (`ops/backup/vm-health.sh`); account deletion will need a column of their own first.
- Not yet built: purging expired links, logging out every device, non-enumerable short codes.

## Reporting abuse and security issues

- **A short link used for phishing, malware or other abuse:** email `abuse@sanzero.me` with the short link. Reported links are taken down by hand ([`docs/deploy.md`](docs/deploy.md#take-down-a-link)).
- **A security issue in the site or in this code:** email `security@sanzero.me` rather than opening a public issue.

Both addresses are also in the footer of <https://url-app.sanzero.me> and in `/.well-known/security.txt` on both hosts ([RFC 9116](https://www.rfc-editor.org/rfc/rfc9116)).
