# Architecture Decision Records

## ADR-001: Monorepo with Three Services

**Decision:** Single repository with Spring Boot backend, Node.js notification service, and Next.js dashboard.

**Alternatives considered:**
- Single Spring Boot monolith with embedded WebSocket
- Microservices per domain (ticket-service, auth-service, etc.)

**Why selected:** Demonstrates polyglot skills (Java + Node + React) while keeping operational complexity manageable for a portfolio project. Clear service boundaries without premature microservice overhead.

**Trade-offs:** More Docker/CI complexity than a monolith. Shared database requires careful schema ownership.

**Revisit when:** Team exceeds 20 engineers or independent scaling of notification delivery becomes a bottleneck.

---

## ADR-002: Transactional Outbox over Direct WebSocket from Backend

**Decision:** Backend writes outbox events; Node.js service consumes and broadcasts.

**Alternatives considered:**
- Spring WebSocket/STOMP directly from backend
- Message broker (RabbitMQ, Kafka)

**Why selected:** Guarantees at-least-once delivery tied to DB commits. Notification service can restart independently. Avoids adding RabbitMQ/Kafka for initial deployment.

**Trade-offs:** Slight latency (~1-2s poll interval). Requires idempotent consumer.

**Revisit when:** Event volume exceeds 1000/sec or sub-second delivery is required.

---

## ADR-003: PostgreSQL Full-Text Search over Elasticsearch

**Decision:** Use PostgreSQL `tsvector` + `pg_trgm` for ticket/KB search and duplicate detection.

**Alternatives considered:** Elasticsearch, OpenSearch, Meilisearch

**Why selected:** Single database simplifies local dev and AWS deployment. Sufficient for demo scale (80-120 tickets, 30 articles).

**Trade-offs:** Less sophisticated relevance tuning. Heavier load on primary DB at scale.

**Revisit when:** Search latency exceeds 200ms p95 or corpus exceeds 100K documents.

---

## ADR-004: JWT Access + HTTP-Only Refresh Cookie

**Decision:** Short-lived JWT in memory/header; refresh token in HttpOnly Secure cookie.

**Alternatives considered:** Session cookies only, localStorage JWT, OAuth2/OIDC provider

**Why selected:** Stateless API scaling with secure refresh. No long-lived tokens in localStorage (XSS mitigation).

**Trade-offs:** CSRF protection needed on refresh endpoint. Cross-domain deployment requires careful cookie config.

**Revisit when:** Enterprise SSO (SAML/OIDC) is required.

---

## ADR-005: Local Deterministic AI Provider as Default

**Decision:** Keyword/rule-based classifier always available; OpenAI-compatible provider optional via env.

**Alternatives considered:** Require API key, embed ML model (ONNX), no AI features

**Why selected:** Project must work without paid services. Demonstrates provider abstraction and graceful fallback.

**Trade-offs:** Lower classification accuracy vs. LLM. Rules require maintenance.

**Revisit when:** Classification accuracy metrics fall below acceptable threshold in production.

---

## ADR-006: Optimistic Locking on Tickets

**Decision:** JPA `@Version` on ticket entity; 409 on conflict.

**Alternatives considered:** Pessimistic locking for all reads, last-write-wins

**Why selected:** Better concurrency for read-heavy ticket views. Clear conflict signal to UI.

**Trade-offs:** UI must handle refresh-on-conflict.

**Revisit when:** Conflict rate exceeds 5% of updates.

---

## ADR-007: ShedLock for Scheduled Jobs

**Decision:** Use ShedLock to ensure single-instance execution of SLA checker across replicas.

**Alternatives considered:** Leader election, database advisory locks, single scheduler pod

**Why selected:** Simple, well-tested Spring integration. Works with existing PostgreSQL.

**Trade-offs:** Clock skew sensitivity. Lock table overhead.

**Revisit when:** Moving to Kubernetes CronJobs with explicit single-replica scheduling.

---

## ADR-008: Fastify for Notification Service

**Decision:** Fastify over Express for the Node.js notification service.

**Alternatives considered:** Express, NestJS

**Why selected:** Better performance, built-in schema validation, lower overhead for a focused service.

**Trade-offs:** Smaller ecosystem than Express.

**Revisit when:** Service grows to need full NestJS module structure.

---

## ADR-009: Domain-Based Package Structure (Backend)

**Decision:** Packages by business domain (ticket, sla, auth) not technical layer (controller, service).

**Alternatives considered:** Traditional layered architecture, hexagonal with ports/adapters per module

**Why selected:** Easier navigation as domains grow. Each domain owns its controller, service, repository, DTOs.

**Trade-offs:** Potential cross-domain import discipline needed.

**Revisit when:** Domains need independent deployment (extract to microservices).

---

## ADR-010: Flyway for Schema Management

**Decision:** Flyway migrations; Hibernate `ddl-auto=validate` in production.

**Alternatives considered:** Liquibase, Hibernate auto-DDL

**Why selected:** Industry standard, SQL-first, version-controlled migrations, Testcontainers compatible.

**Trade-offs:** Manual migration authoring.

**Revisit when:** Never for production — auto-DDL is unacceptable.

---

## ADR-011: Attachment Storage Abstraction

**Decision:** Local filesystem for dev; S3-compatible interface for production.

**Alternatives considered:** Database BLOBs, always S3

**Why selected:** Works locally without AWS. Clean production path documented.

**Trade-offs:** Dev/prod parity gap for attachment URLs.

**Revisit when:** Multi-region deployment requires CDN-backed object storage.

---

## ADR-012: TanStack Query for Dashboard Data

**Decision:** React Query for server state; WebSocket triggers invalidation.

**Alternatives considered:** Redux, SWR, server components only

**Why selected:** Excellent cache invalidation, loading/error states, refetch on focus. Industry standard.

**Trade-offs:** Client-side bundle size.

**Revisit when:** Moving to full RSC data fetching pattern.
