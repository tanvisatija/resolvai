# API Contracts

Base URL: `/api/v1`

All responses use consistent envelope. Errors follow standard structure from spec.

## Authentication Headers

```
Authorization: Bearer <access_token>
X-Correlation-Id: <uuid>  (optional, generated if absent)
X-Idempotency-Key: <uuid>  (required for POST /tickets via API channel)
```

## Auth (`/auth`)

| Method | Path | Auth | Description |
|--------|------|------|-------------|
| POST | /auth/register | Public | Customer registration |
| POST | /auth/login | Public | Returns access token + sets refresh cookie |
| POST | /auth/refresh | Cookie | Rotate refresh, new access token |
| POST | /auth/logout | Authenticated | Revoke refresh token |
| POST | /auth/forgot-password | Public | Dev: logs reset link |
| POST | /auth/reset-password | Public | Reset with token |

### POST /auth/register
```json
// Request
{
  "email": "user@example.com",
  "password": "SecurePass1!",
  "firstName": "Jane",
  "lastName": "Customer",
  "organizationName": "Acme Corp"
}

// Response 201
{
  "id": "uuid",
  "email": "user@example.com",
  "role": "CUSTOMER"
}
```

### POST /auth/login
```json
// Request
{ "email": "...", "password": "..." }

// Response 200
{
  "accessToken": "eyJ...",
  "expiresIn": 900,
  "user": { "id": "...", "email": "...", "role": "...", "firstName": "..." }
}
// + Set-Cookie: refreshToken=...; HttpOnly; Secure; SameSite=Strict
```

## Users (`/users`)

`GET /users` accepts an optional `role` filter. Administrators may list any role; managers are
restricted to `SUPPORT_ENGINEER`, which is what the assignment and queue screens need.

| Method | Path | Roles | Description |
|--------|------|-------|-------------|
| GET | /users/me | All | Current user profile |
| PATCH | /users/me | All | Update profile |
| GET | /users | ADMIN | List users (paginated) |
| POST | /users | ADMIN | Create user |
| PATCH | /users/{id} | ADMIN | Update user/role |
| GET | /users/{id}/workload | MGR, ADMIN | Engineer workload |

## Teams (`/teams`)

| Method | Path | Roles | Description |
|--------|------|-------|-------------|
| GET | /teams | ENG+, MGR, ADMIN | List teams |
| POST | /teams | ADMIN | Create team |
| PATCH | /teams/{id} | ADMIN, MGR | Update team |
| GET | /teams/{id}/members | ENG+, MGR, ADMIN | Team members |
| POST | /teams/{id}/members | ADMIN, MGR | Add member |
| DELETE | /teams/{id}/members/{userId} | ADMIN, MGR | Remove member |

## Tickets (`/tickets`)

| Method | Path | Roles | Description |
|--------|------|-------|-------------|
| GET | /tickets | All (scoped) | List tickets |
| POST | /tickets | CUSTOMER, API | Create ticket |
| GET | /tickets/{id} | Owner/Staff | Get ticket detail |
| PATCH | /tickets/{id} | Staff | Update fields |
| POST | /tickets/{id}/transitions | Staff, Customer* | State transition |
| POST | /tickets/{id}/rate | CUSTOMER | Rate resolution |
| POST | /tickets/{id}/merge | ENG+ | Merge duplicate |
| GET | /tickets/{id}/duplicates | Staff | Similar tickets |
| GET | /tickets/{id}/suggestions | ENG+ | AI troubleshooting |
| POST | /tickets/bulk | MGR, ADMIN | Apply one operation to many tickets |
| GET | /tickets/{id}/attachments | Owner/Staff | List attachments |
| POST | /tickets/{id}/attachments | Owner/Staff | Upload attachment |
| GET | /tickets/{id}/attachments/{attachmentId} | Owner/Staff | Download attachment |
| DELETE | /tickets/{id}/attachments/{attachmentId} | Uploader or Staff | Remove attachment |

*Customer: reopen only

### List query parameters

| Param | Notes |
|-------|-------|
| `status` | One or more, comma separated (`NEW,TRIAGED`) |
| `priority` | One or more, comma separated |
| `teamId`, `assignedTo` | UUID |
| `unassigned` | `true` restricts to tickets with no engineer |
| `category` | Exact match |
| `slaStatus` | `ON_TRACK`, `AT_RISK`, `BREACHED`, `PAUSED`, `MET` — matches either clock |
| `q` | Case-insensitive contains over ticket key, title, and description |
| `createdFrom`, `createdTo` | ISO-8601 instants |
| `sort` | `createdAt,desc` (default), `createdAt,asc`, `priority,desc`, `priority,asc`, `updatedAt,desc`, `resolutionDeadline,asc` |
| `page`, `size` | `size` is capped at 100 |

Results are always scoped by role before any filter is applied.

### PATCH /tickets/{id}

Triage edit. Only the supplied fields change; `null` and omitted fields are left alone.

```json
// Request
{
  "priority": "URGENT",
  "category": "Authentication",
  "tags": ["login", "production"],
  "teamId": "..."
}
```

Changing `priority` or `category` re-derives the SLA policy and recomputes both deadlines from the
ticket's creation time, preserving any time already banked as paused.

### POST /tickets/bulk

Each ticket is attempted independently, so a partially permitted selection still applies where it
can. Maximum 100 ticket ids per call.

```json
// Request
{
  "operation": "ASSIGN",
  "ticketIds": ["...", "..."],
  "engineerId": "..."
}

// Response 200
{
  "requested": 2,
  "succeeded": 1,
  "failed": 1,
  "outcomes": [
    { "ticketId": "...", "success": true, "error": null },
    { "ticketId": "...", "success": false, "error": "Engineer at maximum capacity" }
  ]
}
```

`operation` is one of `ASSIGN` (needs `engineerId`), `TEAM` (needs `teamId`), `PRIORITY` (needs
`priority`), `TRANSITION` (needs `targetStatus`), or `TAG` (needs `tags`).

### Attachments

Uploads are limited to 10MB and 20 files per ticket, and the content type must be on the server's
allow-list (images, PDF, plain text, CSV, JSON, zip, Office documents). The stored filename is
server-generated: the client-supplied name is kept only for display, so it cannot influence the
storage path. Downloads are served as `Content-Disposition: attachment` with `nosniff`.

### POST /tickets
```json
// Request
{
  "title": "Cannot log in to production",
  "description": "All users affected since 9am...",
  "product": "ResolveAI Platform",
  "impact": "CRITICAL",
  "affectedUsersCount": 500,
  "tags": ["login", "production"],
  "channel": "WEB"
}

// Response 201
{
  "ticket": {
    "id": "...",
    "ticketKey": "RAI-1042",
    "status": "TRIAGED",
    "priority": "URGENT",
    "category": "Authentication",
    "classificationExplanation": "Detected outage keywords...",
    "firstResponseDeadline": "...",
    "resolutionDeadline": "..."
  },
  "duplicateCandidates": [...],
  "suggestedArticles": [...]
}
```

## Messages (`/tickets/{id}/messages`)

| Method | Path | Roles | Description |
|--------|------|-------|-------------|
| GET | /tickets/{id}/messages | Scoped | Timeline (filtered by role) |
| POST | /tickets/{id}/messages | Scoped | Add reply/note |
| POST | /tickets/{id}/attachments | Scoped | Upload attachment |

Message types in POST: `PUBLIC_REPLY`, `INTERNAL_NOTE` (staff only)

## Assignments (`/tickets/{id}/assignments`)

| Method | Path | Roles | Description |
|--------|------|-------|-------------|
| POST | /tickets/{id}/assignments/accept | ENG | Accept unassigned |
| POST | /tickets/{id}/assignments | MGR, ADMIN | Manual assign |
| GET | /tickets/{id}/assignments | Staff | Assignment history |

## SLA (`/tickets/{id}/sla`)

| Method | Path | Roles | Description |
|--------|------|-------|-------------|
| GET | /tickets/{id}/sla | Scoped | SLA status + events |
| GET | /sla/policies | MGR, ADMIN | List policies |
| POST | /sla/policies | ADMIN | Create policy |
| PATCH | /sla/policies/{id} | ADMIN | Update policy |
| PUT | /sla/policies/{id} | ADMIN | Replace policy |
| DELETE | /sla/policies/{id} | ADMIN | Deactivate policy (soft; tickets keep the reference) |
| GET | /sla/calendars | MGR, ADMIN | List business-hours calendars |
| POST | /sla/calendars | ADMIN | Create calendar |
| PUT | /sla/calendars/{id} | ADMIN | Update calendar |
| GET | /sla/at-risk | MGR, ADMIN | At-risk tickets (flat projection, soonest deadline first) |
| GET | /sla/breached | MGR, ADMIN | Breached tickets (flat projection) |

### The SLA clock

A policy runs on one of two clocks:

- **Continuous (24/7)** — the default. Deadlines are creation time plus the target in wall-clock
  minutes.
- **Business hours** — set `businessHoursOnly` and point `businessCalendarId` at a calendar.
  Only minutes inside the calendar's working window count, so a ticket raised at 16:30 on Friday
  with a 60-minute first-response target is due at 09:30 on Monday, not 17:30 on Friday. Weekends
  and the calendar's holidays are skipped, and the window follows the calendar's timezone across
  daylight-saving changes.

The clock **stops** when a ticket enters `WAITING_FOR_CUSTOMER` and **restarts** when it leaves —
either through a transition or when the customer posts a reply, which also returns the ticket to
`IN_PROGRESS`. On restart, both outstanding deadlines move out by exactly how long the clock was
stopped, and the total is banked on the ticket so a later re-triage keeps that grace.

Once a deadline passes, the SLA status becomes `BREACHED`. After a further `escalationMinutes`, the
ticket escalates once per SLA type: it moves to `ESCALATED` where the state machine allows, its
escalation level increments, and team leads (or the whole team, plus the assigned engineer) are
notified. A discharged obligation freezes as `MET` or `BREACHED` and no longer drifts.

### GET /tickets/{id}/sla

```json
{
  "firstResponseStatus": "PAUSED",
  "resolutionStatus": "PAUSED",
  "firstResponseDeadline": "...",
  "resolutionDeadline": "...",
  "pausedAt": "...",
  "pausedMillis": 7200000,
  "escalatedAt": null,
  "escalationLevel": 0,
  "policyName": "Standard - Medium",
  "businessHoursOnly": true,
  "calendarName": "Standard Business Hours (Mon-Fri 09:00-17:00 UTC)",
  "events": [{ "eventType": "WARNING", "slaType": "FIRST_RESPONSE", "occurredAt": "..." }]
}
```

### Business calendar shape

```json
{
  "name": "Standard Business Hours",
  "timezone": "Europe/London",
  "workStartMinute": 540,
  "workEndMinute": 1020,
  "workDays": "1,2,3,4,5",
  "holidays": ["2026-12-25"],
  "active": true
}
```

`workStartMinute` and `workEndMinute` are minutes from local midnight (540 = 09:00). `workDays`
uses ISO day numbers, 1 = Monday.

## Knowledge (`/knowledge-articles`)

| Method | Path | Roles | Description |
|--------|------|-------|-------------|
| GET | /knowledge-articles | All (published for customer) | Search/list |
| GET | /knowledge-articles/{id} | All (scoped) | Article detail |
| POST | /knowledge-articles | MGR, ADMIN | Create draft |
| PATCH | /knowledge-articles/{id} | MGR, ADMIN | Update |
| POST | /knowledge-articles/{id}/publish | MGR, ADMIN | Publish |
| POST | /knowledge-articles/{id}/feedback | All | Helpful feedback |
| GET | /knowledge-articles/{id}/versions | MGR, ADMIN | Version history |

## Search (`/search`)

| Method | Path | Roles | Description |
|--------|------|-------|-------------|
| GET | /search | All (scoped) | Global search |
| GET | /search/duplicates | CUSTOMER+ | Duplicate check during creation |

Query: `q`, `types=tickets,articles,customers`, `page`, `size`

## Analytics (`/analytics`)

| Method | Path | Roles | Description |
|--------|------|-------|-------------|
| GET | /analytics/overview | MGR, ADMIN | Dashboard metrics |
| GET | /analytics/tickets/volume | MGR, ADMIN | Time series |
| GET | /analytics/sla/compliance | MGR, ADMIN | SLA % |
| GET | /analytics/engineers/workload | MGR, ADMIN | Workload |
| GET | /analytics/categories | MGR, ADMIN | Top categories |
| GET | /analytics/tickets/trend | MGR, ADMIN | Daily created / resolved / breached |
| GET | /analytics/csat | MGR, ADMIN | Satisfaction summary |
| GET | /analytics/engineers/performance | MGR, ADMIN | Per-engineer throughput and SLA |
| GET | /analytics/categories/breakdown | MGR, ADMIN | Per-category resolution and breach counts |
| GET | /analytics/export/tickets | MGR, ADMIN | CSV export (max 10,000 rows) |

Query: `from`, `to`, `teamId`

`slaCompliancePercent` is measured over tickets whose resolution obligation has come due — resolved,
or past their deadline. Tickets still open and still within target are excluded rather than counted
as failures.

The CSV export quotes every cell and prefixes any leading `=`, `+`, `-`, or `@` so customer-supplied
text is not interpreted as a spreadsheet formula.

## Notifications (`/notifications`)

| Method | Path | Roles | Description |
|--------|------|-------|-------------|
| GET | /notifications | All | List in-app notifications |
| PATCH | /notifications/{id}/read | All | Mark read |
| POST | /notifications/read-all | All | Mark all read |

## Admin (`/admin`)

| Method | Path | Roles | Description |
|--------|------|-------|-------------|
| GET | /admin/audit | ADMIN | Audit explorer |
| GET | /admin/routing-rules | ADMIN | Routing rules |
| POST | /admin/routing-rules | ADMIN | Create rule |
| GET | /admin/ai-config | ADMIN | AI provider status |
| PATCH | /admin/ai-config | ADMIN | Update AI config |
| GET | /admin/health | ADMIN | Service health summary |

## Internal (`/internal/outbox`)

| Method | Path | Auth | Description |
|--------|------|------|-------------|
| GET | /internal/outbox/pending | Service token | Fetch pending events |
| POST | /internal/outbox/{id}/claim | Service token | Claim event |
| POST | /internal/outbox/{id}/ack | Service token | Acknowledge processed |
| POST | /internal/outbox/{id}/fail | Service token | Mark failed |

## Pagination

```json
{
  "content": [...],
  "page": 0,
  "size": 20,
  "totalElements": 142,
  "totalPages": 8
}
```

Max `size`: 100

## Error Response

```json
{
  "timestamp": "2026-08-27T12:00:00Z",
  "status": 409,
  "code": "OPTIMISTIC_LOCK_CONFLICT",
  "message": "Ticket was modified by another user.",
  "fieldErrors": [],
  "correlationId": "abc-123",
  "details": { "currentVersion": 5 }
}
```

## OpenAPI

Available at `/swagger-ui.html` and `/v3/api-docs` when running backend.
