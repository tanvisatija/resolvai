# ResolveAI — final implementation notes

## What runs without Docker

| Check | Status |
|-------|--------|
| Backend package (`mvn -DskipTests package`) | Pass |
| Backend unit tests (no Testcontainers) | Pass |
| Notification lint / typecheck / test / build | Pass (11 tests) |
| Dashboard typecheck / lint / test / build | Pass (11 tests, 31 routes) |

## What needs Docker Desktop

```bash
cp .env.example .env
docker compose up --build
```

Then:

```bash
# Integration tests
cd backend && ./mvnw test

# Playwright
cd dashboard && npm run e2e

# Load test (optional)
k6 run scripts/load-test.js
# Save real output under docs/benchmarks/ — do not invent numbers
```

## Demo accounts

| Email | Password | Role |
|-------|----------|------|
| customer@resolveai.dev | Demo1234! | CUSTOMER |
| engineer@resolveai.dev | Demo1234! | SUPPORT_ENGINEER |
| manager@resolveai.dev | Demo1234! | SUPPORT_MANAGER |
| admin@resolveai.dev | Demo1234! | ADMINISTRATOR |

Seed: Flyway `V2` (users/teams/tickets/KB) + `V4` (messages, notes, assignments, SLA events, notifications, audit).

## Resume one-liner

Built ResolveAI, a production-style support platform with Spring Boot, Fastify, and Next.js: JWT auth, skill-based assignment with concurrency controls, SLA engine with ShedLock, PostgreSQL full-text duplicate detection, transactional outbox notifications, and role-aware dashboards — fully usable without paid AI APIs.
