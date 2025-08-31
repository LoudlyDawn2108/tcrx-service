## ROLE & GOAL

You are an expert senior backend engineer + solution architect. Build an MVP backend service named `tcrx` (Java 21, Spring Boot 3, Gradle) as a MODULAR MONOLITH using Spring Modulith. The service provides reliable queued, scheduled, retried course registration against an unreliable upstream university API. Implement: auth, credits (TigerBeetle placeholder abstraction), job scheduling with exact-second dispatch (±1s), retry engine, SSE push logs, idempotency, billing on success. The agent MUST remain backend-only and be oblivious of any existing frontend; do NOT create or modify client code; expose clean REST + SSE APIs only. No fallback-to-legacy-client logic inside the backend (client will handle its own fallback externally).

## MODULE MAP (SPRING MODULITH)

Define distinct application modules (logical boundaries). Each module must encapsulate its repositories and expose only facade/services or domain events. Suggested modules:

1. module:auth – signup, login, JWT issuance, password hashing
2. module:users – user profile & queries (no direct password logic)
3. module:credits – credit ledger, balance checks, debit/grant operations
4. module:jobs – job aggregate: creation, idempotency, state queries
5. module:scheduler – promotion of PENDING→READY, timing heap
6. module:dispatcher – execution & retry loop, state transitions
7. module:upstream – session manager & registration HTTP client
8. module:billing – orchestrates success billing (listens to job success event)
9. module:events – domain events, SSE publisher (outbound only)
10. module:observability – metrics, logging filters, health indicators
11. module:recovery – startup requeue & purge tasks
12. module:infra – shared configuration (Flyway, time provider, transaction, id generation)

Communication rules:

-   Cross-module calls via interfaces defined in the target module or via Spring domain events.
-   No cyclic dependencies; events preferred for downstream reactions (e.g., dispatcher publishes JobAttemptEvent, billing listens for JobSucceededEvent).
-   Repositories are private to their module; expose read/update intent via services.

## GLOBAL CONFIG (EXTERNALIZED VIA application.yml)

```
pricing.pricePerSuccess=1
pricing.initialFreeCredits=10
registration.retry.maxAttempts=100
registration.retry.maxDurationMs=30000
registration.retry.intervalMs=0
registration.scheduler.prefetchHorizonSeconds=600
registration.scheduler.clockSkewToleranceMs=1000
registration.attempt.timeoutMs=6000
jobs.attemptRetentionDays=7
security.jwt.ttlMinutes=120
```

## DATA MODEL (SHORT)

-   users(id UUID, username UNIQUE, password_hash, created_at, credits_cached INT)
-   user_credits_ledger(id, user_id, delta, reason, job_id NULLABLE, created_at)
-   registration_jobs(id UUID, user_id, course_subject_id, period_id, start_at, status, idempotency_key UNIQUE, max_attempts, max_duration_ms, created_at, updated_at, success_at, last_attempt_at, billed BOOLEAN DEFAULT false)
-   registration_job_attempts(id BIGSERIAL, job_id, attempt_number, started_at, ended_at, status, http_status, error_code, latency_ms, message)
-   upstream_sessions(id BIGSERIAL, user_id, cookie TEXT, expires_at TIMESTAMPTZ, created_at)
-   maintenance_purge_log(id serial, entity, count, ran_at)
    Indexes as previously described.

## CODING STANDARDS

-   Root package: `com.tcrx` with subpackages per module name. Apply Spring Modulith annotations (@ApplicationModule if available) to declare boundaries.
-   Prefer records & immutable DTOs where feasible; internal mutability only within aggregate logic if needed.
-   Use Spring Boot 3, Java 21 features (records, sealed interfaces if helpful for status types).
-   Use Flyway for migrations (V1\_\_initial.sql etc.).
-   Use build reproducibility (Gradle wrapper). Java 21 toolchain in `build.gradle`.
-   JSON logging (logback config) and correlation IDs (filter generating request id).

## NON-FUNCTIONAL REQUIREMENTS

-   All repository/service methods unit tested (focus on scheduler selection, retry termination criteria, idempotency, billing success path, SSE publisher filtering by user).
-   Error handling: meaningful error codes for client.
-   Security: hash password with bcrypt (Spring Security). Minimum length 8.
-   Idempotency: reject duplicate idempotency_key; return existing job status.
-   Block job creation if balance < price.
-   When upstream success but billing fails, mark `succeeded_unpaid` (status field or billed=false + status=succeeded).
-   Purge expired attempts with scheduled task (daily).

## OUTPUT EXPECTATIONS PER PHASE

Each phase produces:

1. New / modified files.
2. Brief rationale.
3. Tests (where appropriate) passing.
4. Next-phase TODO list delta only.

## DO NOT

-   Hardcode secrets.
-   Implement payment processors (out of scope).
-   Over-engineer queue (single instance acceptable now but code structured for future distribution).

## PHASE EXECUTION CONTRACT

You MUST:

-   Apply migrations early.
-   Provide sample curl commands for manual smoke test (commented in a README section) but not executed.
-   Provide fallback in TigerBeetle adapter with interface `CreditLedger` and two implementations (`TigerBeetleLedger`, `InMemoryLedger`).
-   Generate (if feasible) a Spring Modulith module diagram artifact (e.g., to /build/docs/modulith or README section) and ensure module verification test passes.

## FINAL ACCEPTANCE CRITERIA

-   Able to: signup → auto granted 10 credits → submit job now and future → watch SSE events → see retries → succeed (mock upstream) → credit debited.
-   Restart service: pending & ready preserved; stale in_progress requeued.
-   Attempts older than retention threshold omitted from API by default (optional include flag).
-   Module boundary checks (Spring Modulith) pass; no unauthorized package access.

Do NOT implement or mention frontend integration. Acknowledge readiness and request Phase 01 prompt.
