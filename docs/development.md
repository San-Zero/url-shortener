# Development guide

**English** | [繁體中文](development.zh-TW.md)

Details for working on the code. Starting the stack, running the app and running the tests are in the [README](../README.md#quick-start-docker-compose).

## Smoke script

`scripts/smoke.sh` runs the main flow (needs `curl` and `jq`). It runs the steps below, checks every status code, and stops at the first one that differs:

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

Steps 2, 3, 9 and 10 also send the `X-CSRF-Protection` header ([why](../README.md#refresh-tokens)).

Each run registers a new `smoke-<timestamp>-<random>` account and alias, so the script can be run again; both stay in the database (deleting a link only deactivates it), and so does the anonymous link, which expires within 24 hours. One address can run it five times; after that step 1 answers `429`, and allows one more run every 4 hours. `docker compose restart app` resets that limit, which lives in memory. The site-wide limit of 50 new accounts in 24 hours is counted in the database, so a restart does not reset it. Don't point it at the live site: every run would leave an account and two links there. CI runs the same script against a fresh Compose stack on every pull request (the `smoke` job), so the script, not this table, is the source of truth.

## Repeating the load test

The target and the results are in the [README](../README.md#load-test).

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

## Database migrations

Flyway applies `backend/src/main/resources/db/migration/` at startup. Migrations are append-only: never edit an applied `V*` file; add a new version.

## Git blame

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
