# Deploying ResolveAI to Render

The repository root holds a [`render.yaml`](../render.yaml) blueprint. Render reads it and creates
the database, both backend services, and the dashboard in one action — there is no per-service
click-through, and no secret to copy by hand.

## Deploy

1. Push the repository to GitHub.
2. In Render: **New → Blueprint**.
3. Connect the repository. Render finds `render.yaml` and lists what it will create.
4. Give the blueprint a name and click **Apply**.

Render then provisions:

| Resource | Name | Notes |
|----------|------|-------|
| PostgreSQL 16 | `resolveai-db` | free plan |
| Spring Boot API | `resolveai-backend` | free plan, JVM tuned for a small instance |
| Notification service | `resolveai-notification` | free plan |
| Next.js dashboard | `resolveai-dashboard` | free plan |
| Secret group | `resolveai-secrets` | `JWT_SECRET`, `INTERNAL_SERVICE_TOKEN`, both generated |

The first backend build takes several minutes — Maven downloads the full Spring dependency tree.
Flyway creates the schema on first boot; there is no separate migration step.

## Confirm the generated hostnames

This is the one thing the blueprint cannot know in advance. Render hostnames come from service
names, and names must be globally unique — if `resolveai-backend` is already taken, Render appends a
random suffix and three variables will point at the wrong place.

After the first deploy, compare the actual service URLs against these:

| Service | Variable to check | Expected value |
|---------|-------------------|----------------|
| `resolveai-backend` | `CORS_ALLOWED_ORIGINS` | the dashboard's URL |
| `resolveai-dashboard` | `NEXT_PUBLIC_API_URL` | the backend's URL + `/api/v1` |
| `resolveai-dashboard` | `NEXT_PUBLIC_WS_URL` | `wss://` + the notification host + `/ws/notifications` |

If any differ, edit them in the dashboard. For the two `NEXT_PUBLIC_*` values you must then use
**Manual Deploy → Clear build cache & deploy** — Next.js compiles them into the browser bundle at
build time, so a restart will not pick up a change.

## Verify

Open the dashboard URL and sign in with a seeded account — all use `Demo1234!`:

| Email | Role |
|-------|------|
| customer@resolveai.dev | Customer |
| engineer@resolveai.dev | Support engineer |
| manager@resolveai.dev | Support manager |
| admin@resolveai.dev | Administrator |

Then check the two things that fail quietly:

1. **Refresh the page.** Still signed in means the cross-site refresh cookie is working. The backend
   sets `Secure` and `SameSite=None` automatically once it sees Render's `RENDER` environment
   variable, because each service sits on its own hostname.
2. **Open the notifications bell.** No WebSocket error in the browser console means both services
   resolved the same `JWT_SECRET` from the shared group.

## What the blueprint handles for you

- **Database URL.** Render exposes `connectionString` as a `postgres://` URI, which the JDBC driver
  cannot read. `PlatformEnvironmentPostProcessor` converts it, preserving `sslmode`.
- **Shared secrets.** `JWT_SECRET` and `INTERNAL_SERVICE_TOKEN` are generated once in the
  `resolveai-secrets` group and linked into both services with `fromGroup`, so they cannot drift.
  The notification service reads `INTERNAL_SERVICE_TOKEN` as an alias for its own
  `BACKEND_SERVICE_TOKEN`, so one secret covers both.
- **Private networking.** `BACKEND_URL` is wired with `fromService` / `hostport`, so outbox polling
  stays inside Render. That yields a bare `host:port`, and the service adds the `http://` scheme.
- **Cookie flags.** Defaulted to `Secure` + `SameSite=None` on a detected platform.
- **JVM sizing.** `JAVA_OPTS` sets `MaxRAMPercentage` and the serial collector so the heap is sized
  against the container instead of guessed, and the connection pool is dropped from 20 to 5 to stay
  within a small database's connection limit.

## Everything runs on the free plan — know the trade-offs

This blueprint puts all four resources on free plans. Three consequences follow, and none of them is
a bug to be fixed later:

**The database is deleted after 30 days.** Free Render Postgres expires 30 days after creation, with
a 14-day grace period to upgrade before the data is gone for good. When that happens the demo stops
working and the seeded accounts vanish with it. Either upgrade the database before the deadline, or
plan to re-run the blueprint and let Flyway seed a fresh one.

**Attachments do not survive a deploy.** Free instances cannot mount a persistent disk, so uploads
live on the container filesystem and disappear on every deploy and every spin-down. Everything else
— tickets, messages, SLA state, audit history — is in Postgres and unaffected. To make attachments
durable, move the backend to a paid plan and add:

```yaml
    disk:
      name: resolveai-attachments
      mountPath: /var/data
      sizeGB: 1
```

along with `ATTACHMENTS_STORAGE_PATH=/var/data/attachments`.

**The first request after idle takes about a minute.** Free instances spin down after 15 minutes
without traffic. The backend is a JVM, so its cold start is the slowest of the three — expect the
sign-in page to hang briefly on the first visit of the day. If you are sending the link to someone,
open it yourself a minute beforehand.

A JVM on a free instance is tight but workable, which is why `JAVA_OPTS` caps the heap as a
percentage of the container rather than letting the JVM assume it owns the machine. If the backend
is OOM-killed during startup, lowering `MaxRAMPercentage` to `60` is the first thing to try.

## Demo credentials are public

The seeded accounts, administrator included, live in `backend/src/main/resources/db/seed/` and their
password is published in this repository. Anyone who finds your URL can sign in as an administrator
of that instance.

That is fine for a demo holding fake data, and not fine for anything else. To deploy without them,
add to the backend service:

```
FLYWAY_LOCATIONS=classpath:db/migration
```

Schema migrations still run; the demo organisations, users, tickets, and SLA policy assignments do
not. You would then register the first account through the sign-up page and promote it to
administrator directly in the database.

## Troubleshooting

| Symptom | Cause |
|---------|-------|
| Backend crash-loops, `Connection to localhost:5432 refused` | `DATABASE_URL` did not resolve — check the backend is linked to `resolveai-db` |
| Backend healthcheck times out on first deploy | JVM cold start; give it a few minutes before assuming failure |
| Dashboard calls `localhost:8080` | `NEXT_PUBLIC_*` changed without a rebuild — clear build cache and deploy |
| CORS error in the browser console | `CORS_ALLOWED_ORIGINS` must be the exact dashboard origin, `https://`, no trailing slash |
| WebSocket connects then closes | The two services resolved different `JWT_SECRET` values — confirm both link `resolveai-secrets` |
| Uploads vanish after a deploy | Expected on the free plan — no persistent disk |
| Backend killed during startup, exit 137 | Out of memory; lower `MaxRAMPercentage` in `JAVA_OPTS` to `60` |
| Everything worked, now the database is gone | Free Postgres expires 30 days after creation |
| First request after idle takes ~60s | Free instances spin down; expected |
