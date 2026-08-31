# API Examples

Base URL: `http://localhost:8080/api/v1`

## Register

```bash
curl -X POST http://localhost:8080/api/v1/auth/register \
  -H "Content-Type: application/json" \
  -d '{
    "email": "newuser@example.com",
    "password": "SecurePass1!",
    "firstName": "New",
    "lastName": "User",
    "organizationName": "Acme Corp"
  }'
```

## Login

```bash
curl -X POST http://localhost:8080/api/v1/auth/login \
  -H "Content-Type: application/json" \
  -c cookies.txt \
  -d '{"email":"customer@resolveai.dev","password":"Demo1234!"}'
```

Response:
```json
{
  "accessToken": "eyJ...",
  "expiresIn": 900,
  "user": {
    "id": "...",
    "email": "customer@resolveai.dev",
    "role": "CUSTOMER",
    "firstName": "Demo",
    "lastName": "Customer"
  }
}
```

## Create Ticket

```bash
curl -X POST http://localhost:8080/api/v1/tickets \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -H "X-Idempotency-Key: $(uuidgen)" \
  -d '{
    "title": "Production login unavailable",
    "description": "All users cannot log in since 9am. Production is unavailable.",
    "product": "ResolveAI Platform",
    "impact": "CRITICAL",
    "affectedUsersCount": 500,
    "tags": ["login", "production"]
  }'
```

## Add Public Reply

```bash
curl -X POST http://localhost:8080/api/v1/tickets/{id}/messages \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{"messageType":"PUBLIC_REPLY","content":"We are investigating the issue."}'
```

## Search Knowledge Base

```bash
curl "http://localhost:8080/api/v1/knowledge-articles?q=password+reset&status=PUBLISHED" \
  -H "Authorization: Bearer $TOKEN"
```

## Analytics Overview

```bash
curl "http://localhost:8080/api/v1/analytics/overview?from=2026-01-01&to=2026-12-31" \
  -H "Authorization: Bearer $TOKEN"
```

## Error Response

```json
{
  "timestamp": "2026-08-27T12:00:00Z",
  "status": 409,
  "code": "INVALID_TICKET_TRANSITION",
  "message": "Transition from CLOSED to IN_PROGRESS is not allowed.",
  "fieldErrors": [],
  "correlationId": "abc-123-def"
}
```
