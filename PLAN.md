# ResolveAI Implementation Plan

> Intelligent customer-support and incident-management platform.
> Last updated: 2026-08-31

## Status Summary

| Phase | Name | Status | Notes |
|-------|------|--------|-------|
| 0 | Planning and design | ✅ Complete | Architecture, schema, API, auth matrix, tokens, ADRs |
| 1 | Repository and infrastructure | ✅ Complete* | *Compose files ready; live `docker compose up` needs Docker Desktop |
| 2 | Authentication and user management | 🔄 Partial | Forgot/reset password done; live cookie/CORS E2E still needs Compose |
| 3 | Ticket lifecycle | ✅ Complete | Triage edit, advanced filtering, bulk ops, hardened attachments |
| 4 | Intelligence and routing | 🔄 Partial | Local classifier + troubleshooting suggestions + AI config API |
| 5 | SLA and escalation | ✅ Complete | Business-hours calendars, true pause/resume, breach escalation |
| 6 | Knowledge and duplicate detection | 🔄 Partial | List `q` search wired; merge/detail adapters on FE |
| 7 | Notifications and real-time | 🔄 Partial | REST notifications + outbox consumer + JWT/idempotency tests |
| 8 | Dashboard | 🔄 Partial | 31 routes build; analytics/KB/notifications contracts aligned |
| 9 | Analytics | ✅ Complete | CSAT, engineer performance, trend, category health, CSV export |
| 10 | End-to-end quality | 🔄 Partial | Smoke + journey Playwright specs; k6 script; needs Docker to run |
| 11 | Documentation and final verification | 🔄 Partial | README Docker Desktop requirement documented |

---

## Phase 0: Planning and Design ✅

### Deliverables
- [x] `PLAN.md`
- [x] `docs/architecture.md` — service boundaries, Mermaid diagrams
- [x] `docs/architecture-decisions.md` — ADRs (outbox, JWT cookie, pg_trgm, ShedLock, …)
- [x] `docs/database-schema.md` — full relational model
- [x] `docs/api-contracts.md` — `/api/v1` endpoint catalog
- [x] `docs/authorization-matrix.md` — role × resource matrix
- [x] `docs/design-tokens.md` — color/type/motion system
- [x] Ticket state machine defined (see below)

### Ticket State Machine

```
NEW → TRIAGED → ASSIGNED → IN_PROGRESS
                              ↓
                    WAITING_FOR_CUSTOMER ↔ IN_PROGRESS
                    WAITING_FOR_INTERNAL_TEAM ↔ IN_PROGRESS
                              ↓
                          RESOLVED → CLOSED
                              ↓ (reopen)
                          IN_PROGRESS

Any (except CLOSED, DUPLICATE) → ESCALATED → IN_PROGRESS
NEW/TRIAGED/ASSIGNED → DUPLICATE (requires duplicate_of)
CLOSED → IN_PROGRESS (reopen within policy window only)
```

### Demo Accounts (development only)

| Email | Password | Role |
|-------|----------|------|
| customer@resolveai.dev | Demo1234! | CUSTOMER |
| engineer@resolveai.dev | Demo1234! | SUPPORT_ENGINEER |
| manager@resolveai.dev | Demo1234! | SUPPORT_MANAGER |
| admin@resolveai.dev | Demo1234! | ADMINISTRATOR |

---

## Phase 1: Repository and Infrastructure ✅*

### Tasks
- [x] Spring Boot backend (Java 21 target, Maven Wrapper)
- [x] Notification service (Node 20+, Fastify, TypeScript)
- [x] Dashboard (Next.js 15 App Router)
- [x] `docker-compose.yml` with PostgreSQL healthchecks
- [x] Multi-stage Dockerfiles for all three apps
- [x] `.dockerignore` for backend, notification-service, dashboard
- [x] `.env.example`, `Makefile`, `scripts/`, root `README.md`
- [x] Flyway V1 schema + V2 seed + V3 idempotency keys
- [x] GitHub Actions CI (`.github/workflows/ci.yml`)
- [x] AWS docs + optional CloudFormation scaffold
- [ ] Live `docker compose up --build` — **Docker Desktop required; not installed on this host**

### Commands that passed (2026-08-28)

| Command | Result |
|---------|--------|
| Backend `mvn -B test` (unit + skipped Testcontainers) | ✅ 15 run, 7 passed, 8 skipped (no Docker) |
| Backend unit-focused suite (state machine, AI, suggestions) | ✅ 7 passed |
| Backend `mvn -B -DskipTests package` | ✅ |
| Notification `npm run lint/typecheck/test/build` | ✅ 11 tests |
| Dashboard `npm run typecheck/lint/test/build` | ✅ 11 tests, 31 routes |
| Live `docker compose up --build` | ⛔ blocked — Docker not on host |
| Playwright E2E | ⛔ needs Docker |

---

## Phase 2: Authentication and User Management 🔄

### Remaining
- [x] Forgot/reset password API + documented dev flow
- [x] Security permits forgot/reset endpoints
- [ ] Confirm refresh cookie path/CORS for dashboard against live stack
- [ ] Auth integration tests (need Docker/Testcontainers)

### Done
- Password reset token entity + repository
- `POST /auth/forgot-password` (enumeration-safe; logs reset URL in dev)
- `POST /auth/reset-password`
- FE ticket/message/SLA adapters for backend DTO nesting

---

## Phases 3–9: Session progress (2026-08-28)

### Done this session
1. Docker readiness: `.dockerignore` ×3, README Docker Desktop requirement, compose already healthy
2. Notifications REST API (list/mark-read/read-all) reading from DB
3. `GET /tickets/{id}/assignments` and `GET /tickets/{id}/suggestions`
4. Knowledge list `q` search param
5. Ticket create: `suggestedArticles` from KB search; optional `X-Idempotency-Key` (V3 table)
6. Analytics overview fields aligned with manager dashboard; FE converts `30d` → ISO
7. Admin `GET`/`PATCH /admin/ai-config`
8. Notification-service SMTP stub via env; JWT verify + outbox schema + idempotency tests
9. Dashboard notifications/KB/analytics contract fixes (no fake metrics)

---

## Session 2026-08-31: SLA engine, ticket depth, analytics

### Defects fixed

1. **SLA pause never moved the deadline.** `WAITING_FOR_CUSTOMER` set a `PAUSED` status flag but
   left `first_response_deadline` and `resolution_deadline` untouched, so a ticket waiting a day on
   the customer came back already breached. The clock now records when it stopped, and on resume it
   pushes both outstanding deadlines out by exactly that duration and banks the total on the ticket.
2. **`business_hours_only` and `escalation_minutes` were dead columns.** Both existed in the schema
   from V1 and no code read either. Both are now honoured.
3. **Breaches never escalated.** Nothing set `ESCALATED` or notified anyone. Breach plus the
   policy's grace period now escalates once per SLA type and notifies team leads.
4. **`SlaCheckerScheduler` loaded every ticket.** `findAll()` on a 60-second timer, filtered in
   memory. Replaced with a paged id query, one transaction per ticket, errors contained per ticket.
5. **`/sla/at-risk` and `/sla/breached` did the same** and serialized raw JPA entities (lazy proxies
   included). Both now use indexed queries and a flat projection.
6. **SLA compliance could never reach 100%.** The denominator counted every ticket in range while
   the numerator counted only resolved ones, so tickets still open and still within target scored as
   failures. Now measured only over tickets whose obligation has come due.
7. **Attachment uploads trusted the client filename** and put it straight into the storage path,
   with no size, type, or count limit and no way to read a file back. Now server-generated storage
   names, an allow-list of content types, 10MB / 20-file caps, and download and delete endpoints
   with re-checked ticket access.
8. **No ticket could be re-prioritised.** There was no update endpoint at all.

### Added

- `BusinessHoursCalculator` — timezone-aware working-time arithmetic, DST-correct, holiday-aware.
- `business_calendars` + `business_calendar_holidays` (V5), wired to `sla_policies`.
- `PATCH /tickets/{id}` triage edit, re-deriving the SLA policy on priority/category change.
- Ticket list filters: free text, multi-status, multi-priority, SLA state, unassigned, date range,
  whitelisted sorts.
- `POST /tickets/bulk` — assign / move team / set priority / transition / tag, per-ticket outcomes,
  orchestrated outside a shared transaction so one failure cannot roll back the successes.
- Attachment list, download, and delete; `apiFetchBlob` on the client for authenticated downloads.
- Analytics: CSAT, per-engineer performance, created-vs-resolved trend, category health, CSV export
  with formula-injection guarding.
- `GET /users?role=` with managers scoped to engineers.
- Customer replies resume the SLA clock and return the ticket to `IN_PROGRESS`.
- Dashboard: attachment panel, triage panel, SLA clock context, queue filter bar, bulk action bar,
  SLA-state flags in ticket rows, rebuilt analytics and SLA policy pages.

### Verified 2026-08-31

| Command | Result |
|---------|--------|
| Backend `mvn -B test` | ✅ 60 run, 52 passed, 8 skipped (Testcontainers, no Docker) |
| Backend `mvn -B -DskipTests package` | ✅ |
| Dashboard `npm run typecheck` | ✅ |
| Dashboard `npm run lint` | ✅ no warnings |
| Dashboard `npm test` | ✅ 15 passed (6 files) |
| Dashboard `npm run build` | ✅ 31 routes |
| Notification `npm run lint / typecheck / test` | ✅ 11 passed |
| Live `docker compose up --build` | ⛔ Docker not installed on this host |
| Playwright E2E | ⛔ needs Docker |

### Still open

- Live Compose E2E + Playwright journeys (needs Docker Desktop)
- Deeper WS auth integration against a running stack
- Business-calendar editing UI (read-only today; the API supports full CRUD)

---

## Phase 10–11

- Playwright 14 journeys + k6 benchmarks after Compose works
- Final README accuracy pass against implemented behavior

---

## Dependency Versions

| Component | Version |
|-----------|---------|
| Java (target) | 21 |
| Spring Boot | 3.4.2 |
| Node.js | 20+ (local: 22) |
| Next.js | 15.5.x |
| PostgreSQL | 16 |
| Maven | 3.9.9 (portable under `.tools/`) |
