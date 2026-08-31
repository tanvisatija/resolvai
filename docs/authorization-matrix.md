# Authorization Matrix

Legend: ✅ Allowed | ❌ Denied | 🔒 Scoped (own/team/assigned only)

## Role Hierarchy

```
ADMINISTRATOR > SUPPORT_MANAGER > SUPPORT_ENGINEER > CUSTOMER
```

Higher roles do not automatically inherit lower-role customer views unless explicitly granted.

## Resource Access Matrix

### Tickets

| Action | CUSTOMER | SUPPORT_ENGINEER | SUPPORT_MANAGER | ADMINISTRATOR |
|--------|----------|------------------|-----------------|---------------|
| Create ticket | ✅ | ❌ | ❌ | ❌ |
| View own tickets | 🔒 | ❌ | ❌ | ❌ |
| View assigned tickets | ❌ | 🔒 | ❌ | ❌ |
| View team tickets | ❌ | ❌ | 🔒 | ✅ |
| View all tickets | ❌ | ❌ | ❌ | ✅ |
| View unassigned queue | ❌ | ✅ | ✅ | ✅ |
| Accept assignment | ❌ | ✅ | ❌ | ❌ |
| Manual assign/reassign | ❌ | ❌ | ✅ | ✅ |
| Update status | ❌ | 🔒 assigned | 🔒 team | ✅ |
| Override priority | ❌ | ❌ | ✅ (with reason) | ✅ |
| Public reply | 🔒 own | 🔒 assigned | 🔒 team | ✅ |
| Internal note | ❌ | 🔒 assigned | 🔒 team | ✅ |
| View internal notes | ❌ | 🔒 assigned | 🔒 team | ✅ |
| Merge duplicates | ❌ | ✅ | ✅ | ✅ |
| Rate resolution | 🔒 own | ❌ | ❌ | ❌ |
| Reopen ticket | 🔒 own (policy) | ❌ | ✅ | ✅ |
| Escalate | ❌ | 🔒 assigned | ✅ | ✅ |

### Knowledge Base

| Action | CUSTOMER | SUPPORT_ENGINEER | SUPPORT_MANAGER | ADMINISTRATOR |
|--------|----------|------------------|-----------------|---------------|
| Search published | ✅ | ✅ | ✅ | ✅ |
| View published | ✅ | ✅ | ✅ | ✅ |
| View drafts | ❌ | ❌ | ✅ | ✅ |
| Create/edit draft | ❌ | ❌ | ✅ | ✅ |
| Publish | ❌ | ❌ | ✅ | ✅ |
| View versions | ❌ | ❌ | ✅ | ✅ |
| Submit feedback | ✅ | ✅ | ✅ | ✅ |

### Users & Teams

| Action | CUSTOMER | SUPPORT_ENGINEER | SUPPORT_MANAGER | ADMINISTRATOR |
|--------|----------|------------------|-----------------|---------------|
| View own profile | ✅ | ✅ | ✅ | ✅ |
| Edit own profile | ✅ | ✅ | ✅ | ✅ |
| List all users | ❌ | ❌ | ❌ | ✅ |
| Create/edit users | ❌ | ❌ | ❌ | ✅ |
| Manage roles | ❌ | ❌ | ❌ | ✅ |
| View teams | ❌ | ✅ own | ✅ | ✅ |
| Manage team skills | ❌ | ❌ | ✅ | ✅ |
| Configure capacity | ❌ | ❌ | ✅ | ✅ |

### SLA & Analytics

| Action | CUSTOMER | SUPPORT_ENGINEER | SUPPORT_MANAGER | ADMINISTRATOR |
|--------|----------|------------------|-----------------|---------------|
| View ticket SLA | 🔒 own | 🔒 assigned | 🔒 team | ✅ |
| SLA command center | ❌ | ❌ | ✅ | ✅ |
| Configure policies | ❌ | ❌ | ❌ | ✅ |
| Analytics overview | ❌ | ❌ | ✅ | ✅ |
| Engineer workload | ❌ | 🔒 self | ✅ | ✅ |

### Admin & Audit

| Action | CUSTOMER | SUPPORT_ENGINEER | SUPPORT_MANAGER | ADMINISTRATOR |
|--------|----------|------------------|-----------------|---------------|
| Audit explorer | ❌ | ❌ | ❌ | ✅ |
| Routing rules | ❌ | ❌ | ❌ | ✅ |
| AI config | ❌ | ❌ | ❌ | ✅ |
| System health | ❌ | ❌ | ❌ | ✅ |

### Search

| Action | CUSTOMER | SUPPORT_ENGINEER | SUPPORT_MANAGER | ADMINISTRATOR |
|--------|----------|------------------|-----------------|---------------|
| Search tickets | 🔒 own | 🔒 assigned+unassigned | 🔒 team | ✅ all |
| Search customers | ❌ | ❌ | ✅ | ✅ |
| Search KB | ✅ published | ✅ published | ✅ all | ✅ all |

## Enforcement Strategy

### Backend (Authoritative)

1. **Method security:** `@PreAuthorize("hasRole('ADMINISTRATOR')")` for admin endpoints
2. **Resource checks:** Custom `@TicketAccess` aspect validates ownership/assignment/team
3. **Query scoping:** Repository methods apply role-based WHERE clauses
4. **Message filtering:** GET messages excludes INTERNAL_NOTE for CUSTOMER role
5. **Search scoping:** Search service applies same rules as direct resource access

### Example: TicketAccessEvaluator

```java
boolean canView(User user, Ticket ticket) {
    return switch (user.getRole()) {
        case CUSTOMER -> ticket.getCustomerId().equals(user.getId());
        case SUPPORT_ENGINEER -> isAssigned(user, ticket) || isUnassignedEligible(user, ticket);
        case SUPPORT_MANAGER -> isTeamMember(user, ticket.getAssignedTeamId());
        case ADMINISTRATOR -> true;
    };
}
```

### Frontend (UX Only)

- Hide navigation items for unauthorized roles
- Disable buttons user cannot use
- Never rely on frontend alone — all checks duplicated in backend

## Security-Sensitive Actions (Audit Required)

- Login success/failure
- Logout
- Password change/reset
- Role change
- Priority override
- Ticket merge
- SLA policy change
- Knowledge article publish
- Routing rule change
- AI config change
- Manual assignment

## Internal API Auth

Notification service authenticates to `/internal/*` via:
- Header: `X-Service-Token: <shared secret from env>`
- IP allowlist in production (optional)
- Separate from user JWT

## WebSocket Authorization

- Connect with access token in query or first message
- Server validates JWT and subscribes to user-specific channel
- Events filtered: customer receives only own ticket events
- Engineer receives assigned + team events per role
