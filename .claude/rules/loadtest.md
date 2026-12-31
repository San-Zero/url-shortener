---
paths:
  - "loadtest/**"
  - "docker-compose.loadtest.yaml"
---

# Load test

- Load test (B-05): `loadtest/redirect.js` (k6, run from `grafana/k6:2.4.0`; `CODE`, `EXPECT` = expected status, `RATE`, `DURATION`, `VUS` via `-e`) against the local stack started with `-f docker-compose.yaml -f docker-compose.loadtest.yaml` — pass both `-f` to every `up`, or compose recreates the app with the normal limits; commands in `docs/development.md`, *Repeating the load test*. The override raises only `rate-limit.redirect` and turns on the p50/p99 of `http.server.requests` (Actuator has no percentiles otherwise); click recording stays at production's budget unless `CLICK_CAPACITY`/`CLICK_REFILL` are set. Never use either file against production. Target: 500/s for 75 s, p99 < 50 ms, ≥ 99.9% expected status, 0 dropped iterations. Keep runs over 60 s (a 20 s run missed the port exhaustion below) and keep `redirects: 0` (k6 follows a 302 by default and would load the destination site).
