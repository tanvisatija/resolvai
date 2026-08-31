# ResolveAI

ResolveAI is an intelligent customer-support and incident-management platform. Customers report problems, support engineers investigate and resolve them, and the system classifies issues, assigns priorities, routes tickets, tracks SLAs, detects duplicates, searches a knowledge base, and generates troubleshooting recommendations.

```mermaid
flowchart LR
    Dashboard[Next.js Dashboard] -->|REST| Backend[Spring Boot API]
    Dashboard -->|WebSocket| Notify[Notification Service]
    Notify -->|Internal API| Backend
    Backend --> PG[(PostgreSQL)]
    Notify --> PG
```

## Capabilities

- Role-based portals (Customer, Engineer, Manager, Administrator)
- JWT auth with HTTP-only refresh cookies
- Ticket lifecycle with validated state machine and optimistic locking
- Local AI classification (no API key required) with optional OpenAI fallback
- Skill-based assignment with concurrency-safe capacity limits
- SLA engine with business-hours calendars (timezone- and holiday-aware), a clock that stops while
  waiting on the customer and extends deadlines on resume, warnings, breaches, and auto-escalation
- Bulk queue operations, free-text and SLA-state ticket filtering, and triage editing that
  re-derives the SLA policy
- Hardened attachments: server-generated storage names, content-type allow-list, size and count
  caps, authenticated download
- PostgreSQL full-text + trigram duplicate detection and KB search
- Transactional outbox with real-time WebSocket notifications
- Analytics: SLA compliance, CSAT, per-engineer performance, created-vs-resolved trend, CSV export
- Immutable audit trail

## Stack

| Layer | Technology |
|-------|------------|
| Backend | Java 21, Spring Boot 3.4, Maven, JPA, Flyway, JWT |
| Notifications | Node.js 20, TypeScript, Fastify, WebSocket |
| Dashboard | Next.js 15, React, Tailwind, TanStack Query |
| Database | PostgreSQL 16 (pg_trgm, full-text search) |
| CI | GitHub Actions |
| Deploy | Docker Compose (local), AWS ECS/RDS (documented) |

## Local Setup

### Prerequisites

- **Docker Desktop is required** for `docker compose up --build` (Compose orchestrates PostgreSQL, backend, notification-service, and dashboard with healthchecks). Install from [Docker Desktop](https://www.docker.com/products/docker-desktop/).
- Without Docker: PostgreSQL 16 + Java 21 + Maven + Node 20, and run each service locally.
- Copy environment file: `cp .env.example .env`

### Quick start (Docker Compose)

Requires Docker Desktop (or an equivalent Docker Engine + Compose v2) to be installed and running.

```bash
docker compose up --build
```

| Service | URL |
|---------|-----|
| Dashboard | http://localhost:3000 |
| Backend API | http://localhost:8080/api/v1 |
| Swagger UI | http://localhost:8080/swagger-ui.html |
| Notification WS | ws://localhost:3001/ws/notifications |
| Actuator health | http://localhost:8080/actuator/health |

### Makefile commands

```bash
make setup   # Install dependencies
make dev     # docker compose up --build
make build   # Build all services
make test    # Run all tests
make lint    # Lint/typecheck
make e2e     # Playwright E2E
make seed    # Seed info (Flyway V2 on startup)
make clean   # Remove build artifacts only
```

## Demo Accounts (Development Only)

| Email | Password | Role |
|-------|----------|------|
| customer@resolveai.dev | Demo1234! | Customer |
| engineer@resolveai.dev | Demo1234! | Support Engineer |
| manager@resolveai.dev | Demo1234! | Support Manager |
| admin@resolveai.dev | Demo1234! | Administrator |

## Testing

```bash
# Backend (requires PostgreSQL or Docker for integration tests)
cd backend && mvn test

# Notification service
cd notification-service && npm test

# Dashboard
cd dashboard && npm test && npm run test:e2e
```

**Verified locally (2026-08-31):**
- Backend: `mvn test` — 61 run, 53 passed, 8 skipped; `mvn package` succeeded
  - Skips are the Testcontainers integration tests, which need Docker
  - Unit coverage includes the state machine, the local AI classifier, the business-hours
    calculator (13 tests, DST and holidays included), the SLA clock (13 tests), and bulk
    operations (8 tests)
- Dashboard: `npm test` (15 passed), `npm run typecheck/lint/build` succeeded (31 routes)
- Notification service: `npm test` (17 passed), `npm run lint/typecheck/build` succeeded
- Integration tests / `docker compose up`: require Docker Desktop (not installed on this host)

## Documentation

- [Architecture](docs/architecture.md)
- [Architecture Decisions](docs/architecture-decisions.md)
- [Database Schema](docs/database-schema.md)
- [API Contracts](docs/api-contracts.md)
- [Authorization Matrix](docs/authorization-matrix.md)
- [Design Tokens](docs/design-tokens.md)
- [API Examples](docs/api-examples.md)
- [Interview Walkthrough](docs/interview-walkthrough.md)
- [Render Deployment](docs/render-deployment.md)
- [Railway Deployment](docs/railway-deployment.md)
- [AWS Deployment](docs/aws-deployment.md)
- [Implementation Plan](PLAN.md)
- [Implementation Report](docs/implementation-report.md)

## Deployment

**Render** is the simplest path: [docs/render-deployment.md](docs/render-deployment.md). The
[`render.yaml`](render.yaml) blueprint at the repository root provisions the database, both backend
services, the dashboard, and the shared generated secrets in a single action.

**Railway** is also supported: [docs/railway-deployment.md](docs/railway-deployment.md) runs the
whole stack — PostgreSQL, backend, notification service, and dashboard — as four services in one
project, using the `railway.json` in each service directory. Roughly $5-20/month.

[docs/aws-deployment.md](docs/aws-deployment.md) is a design sketch for RDS, ECS Fargate, ALB, S3,
Secrets Manager, and CloudWatch. It is not wired up, and attachment storage there assumes an S3
integration that does not exist yet. No AWS resources are created automatically.

## Known Limitations

- Search uses PostgreSQL (not Elasticsearch) — sufficient for demo scale
- Business calendars are editable through the API but read-only in the dashboard
- The ticket list `q` filter is a case-insensitive `LIKE`; ranked full-text relevance lives in
  `/search`
- Attachment storage is local filesystem in dev; S3 documented for production
- Docker not available in all dev environments; use `docker compose` for full stack verification
- External AI provider disabled by default; local classifier always available

## Resume Description

Built ResolveAI, a production-style incident-management platform demonstrating polyglot architecture (Java/Spring Boot, Node.js/Fastify, Next.js). Implemented JWT authentication, RBAC, ticket state machines with optimistic locking, skill-based assignment under concurrency, SLA enforcement with ShedLock, transactional outbox pattern for reliable notifications, PostgreSQL full-text duplicate detection, and role-aware React dashboards with real-time WebSocket updates.
