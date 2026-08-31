# ResolveAI Architecture

## Overview

ResolveAI is a monorepo containing three deployable services sharing a PostgreSQL database:

```mermaid
flowchart TB
    subgraph clients [Clients]
        Browser[Next.js Dashboard]
        API[External API Clients]
    end

    subgraph services [Services]
        Backend[Spring Boot Backend<br/>Port 8080]
        Notify[Notification Service<br/>Port 3001]
    end

    subgraph data [Data Layer]
        PG[(PostgreSQL 16)]
    end

    Browser -->|REST /api/v1| Backend
    Browser -->|WebSocket| Notify
    API -->|REST /api/v1| Backend
    Notify -->|Internal API| Backend
    Backend --> PG
    Notify --> PG
```

## Service Boundaries

### Backend (Spring Boot)

**Owns:** All business logic, authorization, persistence, scheduled jobs, AI orchestration.

| Domain | Responsibility |
|--------|----------------|
| auth | JWT, refresh tokens, rate limiting |
| user | User CRUD, profiles, roles |
| team | Teams, skills, capacity |
| ticket | Ticket lifecycle, state machine |
| assignment | Skill-based routing |
| sla | Policies, deadlines, escalation |
| knowledge | Articles, search, versioning |
| automation | Routing rules, scheduled tasks |
| ai | Classification, troubleshooting |
| audit | Immutable audit trail |
| analytics | Aggregations, reporting |
| outbox | Transactional event publishing |

### Notification Service (Node.js)

**Owns:** Event consumption, WebSocket broadcasting, email delivery, idempotency.

Does **not** own business rules. Reads outbox via internal API, broadcasts to authorized clients.

### Dashboard (Next.js)

**Owns:** UI, client-side validation, session management (cookie-based refresh).

Does **not** trust WebSocket events as authoritative — triggers refetch from backend API.

## Database Model

See [database-schema.md](./database-schema.md) for full DDL outline.

Core entity groups:
- **Identity:** users, roles, refresh_tokens, organizations
- **Support:** teams, team_members, skills, engineer_skills
- **Tickets:** tickets, ticket_messages, ticket_attachments, ticket_tags
- **SLA:** sla_policies, ticket_sla_events
- **Knowledge:** knowledge_articles, article_versions, article_feedback
- **Operations:** audit_logs, outbox_events, notifications, processed_events
- **Config:** routing_rules, ai_provider_config

## Authentication Flow

```mermaid
sequenceDiagram
    participant C as Client
    participant B as Backend
    participant DB as PostgreSQL

    C->>B: POST /auth/login
    B->>DB: Verify credentials
    B->>C: Access token (JSON) + Refresh token (HttpOnly cookie)
    C->>B: API requests with Bearer token
    B->>C: 401 when expired
    C->>B: POST /auth/refresh (cookie)
    B->>DB: Validate + rotate refresh token
    B->>C: New access token
```

- Access token: 15 minutes, JWT in Authorization header
- Refresh token: 7 days, HttpOnly Secure SameSite=Strict cookie
- Refresh rotation on each use; old token revoked

## Ticket Lifecycle

State transitions enforced by `TicketStateMachine` domain service. See PLAN.md for diagram.

Optimistic locking via `@Version` on ticket entity. Conflict returns HTTP 409 with current version.

## Assignment Engine

```mermaid
flowchart TD
    A[New/Updated Ticket] --> B{Mandatory skills?}
    B --> C[Filter active team engineers]
    C --> D[Filter by skills]
    D --> E[Exclude at capacity]
    E --> F{Candidates?}
    F -->|Yes| G[Rank by skill match, workload, recency]
    G --> H[SELECT FOR UPDATE on chosen engineer]
    H --> I[Assign + record explanation]
    F -->|No| J[Leave unassigned + notify manager if URGENT]
```

Concurrency: pessimistic lock on engineer row during assignment increment.

## SLA Processing

1. On ticket creation/classification, compute deadlines from matching SLA policy
2. Scheduled job (every 60s, ShedLock) scans active tickets
3. Transitions: ON_TRACK → AT_RISK → BREACHED
4. Each transition creates outbox event + SLA audit entry
5. Pause when status is WAITING_FOR_CUSTOMER
6. Idempotent: check existing SLA event before creating duplicate

## Duplicate Detection

On ticket creation input:
1. Normalize text (lowercase, strip punctuation, collapse whitespace)
2. PostgreSQL `ts_rank` on title+description + `similarity()` via pg_trgm
3. Search open/recently-resolved tickets + published KB articles
4. Return top 5 candidates with scores — never auto-merge
5. Support staff confirm merge → status DUPLICATE with duplicate_of FK

## AI Provider Abstraction

```java
interface TicketIntelligenceProvider {
    ClassificationResult classify(TicketInput input);
    List<TroubleshootingSuggestion> suggest(TicketContext context);
}
```

- **LocalProvider:** Keyword rules, always available, deterministic
- **OpenAiProvider:** Optional, env-gated, strict JSON schema, timeout 5s, 1 retry, fallback to LocalProvider

AI never bypasses authorization or directly assigns tickets.

## Transactional Outbox

Why not in-process notifications?
- **Reliability:** Domain commit and event publish are atomic
- **Decoupling:** Notification service can restart without losing events
- **Retry:** Failed deliveries retried independently
- **Multi-instance:** Backend instances don't duplicate WebSocket broadcasts

Flow:
1. Backend inserts outbox row in same `@Transactional` as domain change
2. Notification service polls `GET /internal/outbox/pending`
3. Claims event with optimistic lock
4. Processes (WebSocket, email, in-app notification)
5. Acknowledges via `POST /internal/outbox/{id}/ack`

## Real-Time Updates

WebSocket events are **hints**, not source of truth:

```typescript
ws.on('TICKET_UPDATED', (event) => {
  queryClient.invalidateQueries(['ticket', event.ticketId]);
});
```

## Scaling Strategy

| Component | Scale approach |
|-----------|----------------|
| Backend | Horizontal, stateless, ShedLock for schedulers |
| Notification | Horizontal, sticky sessions optional for WS |
| Dashboard | Static/SSR via CDN |
| PostgreSQL | Read replicas for analytics, connection pooling |
| Search | pg_trgm → Elasticsearch at 1M+ articles |

## Failure Handling

| Failure | Response |
|---------|----------|
| DB unavailable | 503, readiness probe fails |
| AI provider timeout | Fallback to local provider |
| Outbox processing failure | Retry with backoff, then FAILED state |
| Optimistic lock conflict | 409 with refresh instruction |
| Rate limit exceeded | 429 with Retry-After |

## Observability

- Structured JSON logs with `correlationId`
- Spring Actuator: `/actuator/health`, `/actuator/metrics`
- Notification service: `/health`, `/ready`
- Correlation ID propagated via `X-Correlation-Id` header

## Security Summary

- RBAC + resource ownership checks on every endpoint
- BCrypt password hashing (strength 12)
- CORS whitelist via env
- Input validation (Bean Validation + Zod)
- Attachment: max 10MB, allowed MIME types
- Rich text sanitized (OWASP Java HTML Sanitizer)
- Pagination max 100 items
- No sensitive data in logs
