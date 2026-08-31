# Interview Walkthrough

## Elevator Pitch (30 seconds)

"I built ResolveAI, a full-stack incident-management platform with Java Spring Boot, Node.js, and Next.js. It handles ticket lifecycle, skill-based routing, SLA enforcement, duplicate detection, and real-time notifications using a transactional outbox pattern — all without requiring paid AI services."

## Architecture Story (2 minutes)

1. **Monorepo, three services** — Backend owns business logic; notification service consumes outbox events and broadcasts WebSocket updates; dashboard is a Next.js SPA with role-based routing.
2. **PostgreSQL as single source of truth** — Flyway migrations, full-text search, trigram similarity for duplicates.
3. **Reliability** — Transactional outbox ensures events are never lost; ShedLock prevents duplicate SLA processing across instances.
4. **Security** — JWT access tokens in memory, refresh in HttpOnly cookies, RBAC + resource-level checks on every endpoint.

## Demo Flow (5 minutes)

1. Sign in as customer → create ticket with outage keywords → show URGENT classification
2. Show duplicate suggestions during creation
3. Sign in as engineer → see ticket in queue → add internal note → switch to public reply
4. Sign in as customer → confirm internal note is hidden
5. Manager view → SLA command center, analytics
6. Admin → audit explorer, routing rules

## Likely Questions

### Why transactional outbox instead of direct WebSocket from Spring?

Domain changes and event publication must be atomic. If the app crashes after DB commit but before WebSocket send, events are lost. Outbox decouples delivery and enables independent retry.

### How do you prevent double assignment under concurrency?

Pessimistic lock on engineer row during assignment; capacity checked inside transaction. Integration test fires concurrent assignment requests.

### How does classification work without OpenAI?

`LocalDeterministicProvider` uses keyword rules: outage terms → URGENT, security terms → HIGH, payment terms → billing category. OpenAI provider is optional with timeout, JSON validation, and fallback.

### How are SLAs enforced server-side?

Deadlines computed at ticket creation from matching policy. Scheduled job (ShedLock) scans tickets every 60s, transitions ON_TRACK → AT_RISK → BREACHED idempotently via unique idempotency keys.

### How would you scale this?

- Backend: horizontal, stateless
- PostgreSQL: read replicas for analytics
- Search: pg_trgm → Elasticsearch at 1M+ docs
- Notifications: dedicated consumer pool

### Trade-offs you made?

Chose PostgreSQL search over Elasticsearch for simplicity. Chose monorepo over microservices per domain to keep portfolio deployable. Used Fastify over NestJS for lean notification service.

## Metrics to Mention

- 85 seeded tickets, 30 KB articles
- 8 backend test classes (unit + Testcontainers integration)
- 31 dashboard routes, role-aware navigation
- WCAG-focused UI with semantic tokens

## What You'd Improve Next

- S3 attachment storage with signed URLs
- Elasticsearch for search at scale
- OAuth2/OIDC enterprise SSO
- OpenTelemetry distributed tracing
