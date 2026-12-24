---
paths:
  - "**/infrastructure/logging/**"
  - "**/RequestId*.java"
  - "**/StructuredLogging*.java"
  - "**/AsyncConfig*.java"
  - "**/JwtAuthenticationFilter*.java"
  - "**/application-dev.yaml"
---

# Structured logging

- Structured logging (P3-04): console logs are JSON by default (`logging.structured.format.console: logstash`, Boot built-in); the `dev` profile (`application-dev.yaml`) opts out with `console: ""` and also holds the PII-leaking Hibernate bind logger and `logging.pattern.correlation` (plain text shows no MDC otherwise). `infrastructure/logging/RequestIdFilter` (`@Component`, `HIGHEST_PRECEDENCE`, outside the security chain so 401/429 get an id) generates a UUID — a client's `X-Request-Id` is never adopted; nginx logs the app's id from the response instead (P4-06; adopting an nginx-generated id is B-12) — puts it in MDC, sets `X-Request-ID` *before* the chain (Tomcat silently drops headers after commit), and owns cleanup with `MDC.clear()` in `finally`; inner code only puts. `JwtAuthenticationFilter` puts `userId` from the JWT `userId` claim; tokens without it skip the put but still authenticate (observability fails open). `@Async` gets MDC via the unique `TaskDecorator` bean in `AsyncConfig` (a second bean silently disables it). Log field names (`requestId`, `userId`, `cacheKey`) are a contract pinned by `StructuredLoggingIntegrationTest`; `familyId` and `familyUserId` on the reuse WARN are pinned by `RefreshTokenIntegrationTest`. An `addKeyValue` key must never repeat an MDC key: Boot's JSON writer throws `The name '…' has already been written` and the whole line is lost (only a Logback status error reaches the console) — `userId` is the MDC caller, so the reuse line names the token's owner `familyUserId` (P4.7-03, pinned by `refresh_shouldLogOneWarning_whenReplayCarriesAnAccessToken`).
