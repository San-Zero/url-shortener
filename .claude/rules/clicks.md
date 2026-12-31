---
paths:
  - "**/*Click*.java"
  - "**/Analytics*.java"
  - "**/UrlStats*.java"
  - "**/RedirectController*.java"
  - "**/AsyncConfig*.java"
  - "**/AsyncExecutor*.java"
---

# Click recording and stats

- Click recording (P3-01, P4.5-02): `RedirectController` captures time, client IP and User-Agent on the request thread, only after `URI.create` accepted the stored URL, then calls `@Async ClickService.record`. What is stored is deliberately coarse: the IP is masked to /24 (IPv4) or /48 (IPv6) and becomes `null` when it cannot be parsed (never store the raw value, never fail the redirect); the User-Agent is cut to 512 chars before it enters the queue (the queue bounds the count, not the size). `record` first takes a token from one site-wide budget (`rate-limit.click-recording`, 1000 + 20/s); when it is empty the click is dropped and counted, logged on the 1st and every 1000th drop. Best-effort throughout: bounded queue, drop-and-count on overflow, queued clicks lost on restart. A click means "a request for a live link", not "the visitor arrived" (a 502 from nginx is invisible to the app). Executor sizing rules are pinned by `AsyncExecutorConfigIntegrationTest`. Retention is B-23.
- Click stats (P3-02): `AnalyticsService.getUrlStats(code, requesterEmail)` → total (all-time) + last 7 days incl. today, **days bucketed in UTC** (SQL `AT TIME ZONE 'UTC'`, window bound passed as `Instant`, injected `Clock`). Aggregate in DB, zero-fill in Java; the total is a native `count(*)`, never a derived `countBy…` (it counts `id`, which the `(url_id, clicked_at)` index does not hold, so PostgreSQL can read the whole table, and no test sees it); both queries in one `readOnly` `REPEATABLE_READ` transaction. URL lookup via `UrlService.findByCodeIncludingExpired` (no cache, expired allowed). Owner-only via `Url.isOwnedBy` (fail closed): `UrlAccessDeniedException` → 403, unknown code → 404. Limits (per account, and two at a time) are in `.claude/rules/rate-limit.md`.
- Stats endpoint (P3-03): `AnalyticsController` `GET /api/urls/{code}/stats` (no regex on `{code}` — only the root redirect needs one) → 200 `{"allTimeClicks", "daily": {"timezone", "buckets": [{"date", "clicks"}]}}`. The JSON is a public contract: DTO field names *are* the JSON keys (renaming is breaking; adding a field is not), pinned by `jsonPath` in `AnalyticsControllerTest`. `timezone` lives inside `daily` because it scopes only the buckets. Its value comes from `AnalyticsService.TIMEZONE = ZoneId.of("UTC")` (not `ZoneOffset.UTC`, which serializes as `"Z"`) and must match the SQL `AT TIME ZONE 'UTC'` — two sources kept in sync by tests + cross-referencing comments; turn the zone into a query parameter when adding `?tz=`.
