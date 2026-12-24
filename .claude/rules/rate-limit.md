---
paths:
  - "**/RateLimit*.java"
  - "**/AnonymousRateLimit*.java"
  - "**/IntegrationTestBase.java"
---

# Rate limiting

- Rate limiting (P3.5-03, P4.5-01, P4.5-02): `RateLimitFilter` is created by `SecurityConfig` with `new` — never a `@Component` (Boot would register it a second time on `/*`; pinned by ArchUnit) — and runs before the JWT filter, so anonymous requests spend tokens too. Seven policies, each an exact `PathPatternRequestMatcher` and a unique name (the name is part of the bucket key), and the first match wins: `POST /api/auth/login` (5, +1/min), `POST /api/auth/register` (30, +1/10 min), `POST /api/auth/refresh` (20, +5/min), `POST /api/auth/logout` (10, +1/min), `POST /api/urls` without an `Authorization` header (`anonymous-create`, 5, +1/h, B-19 — it must stay before the next one, or it never matches and nothing complains), `POST /api/urls` (`generate-short-code`, 10, +1/6 s) and `GET /{shortCode}` (60, +1/s; matches every single-segment GET, `/readyz` included); values live in `rate-limit.*` (`RateLimitProperties`, validated at startup). The key is policy + client: the full address for IPv4, the /64 for IPv6 (`clientKey`); an address that does not parse throws (fail closed), and parsing uses Guava `InetAddresses.forString` — `InetAddress.getByName`/`getHostName` can hit DNS and are banned by ArchUnit. Buckets sit in a Caffeine-backed Bucket4j `ProxyManager` (100,000 entries, expiring once refilled); B-02 adds Redis and keeps Caffeine as the fallback. `Retry-After` is rounded up with a floor of 1. `IntegrationTestBase` raises the seven capacities and the site-wide anonymous quota to 50 because the whole suite shares one filter and one IP (an anonymous POST spends its token even while anonymous links are off: the filter runs before the authorization rule) — limiter behaviour is tested only in `RateLimitFilterTest`. Login runs BCrypt for unknown emails too (timing), which is safe only while login is rate-limited.
