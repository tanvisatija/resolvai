# Deploying ResolveAI to Railway

The whole stack — PostgreSQL, backend, notification service, and dashboard — runs as four services
in one Railway project. Each application service builds from its own Dockerfile and is configured by
the `railway.json` next to it.

Railway has no single repo-wide blueprint file for a monorepo like this one. Instead you create one
service per directory and point each at its own **Root Directory**; Railway then picks up that
directory's `railway.json` automatically.

## What is already in the repo

| File | Purpose |
|------|---------|
| `backend/railway.json` | Dockerfile build, `/actuator/health` healthcheck |
| `notification-service/railway.json` | Dockerfile build, `/health` healthcheck |
| `dashboard/railway.json` | Dockerfile build, `/api/health` healthcheck |
| `backend/docker-entrypoint.sh` | Prepares the attachment volume, then drops to a non-root user |

## 1. Create the project and the database

1. Push the repository to GitHub.
2. In Railway: **New Project → Deploy from GitHub repo**, select the repo.
3. Add the database: **New → Database → Add PostgreSQL**. Name the service `Postgres`.

The schema is created on first backend boot — Flyway runs the migrations itself. There is no
separate migration step.

## 2. Create the three application services

For each one: **New → GitHub Repo → (same repo)**, then in **Settings → Source** set the root
directory. Name the services exactly as below, because the variable references depend on the names.

| Service name | Root directory |
|--------------|----------------|
| `backend` | `/backend` |
| `notification` | `/notification-service` |
| `dashboard` | `/dashboard` |

Under **Settings → Networking**, click **Generate Domain** for all three. Do this *before* setting
variables — the values below reference those domains, and the dashboard bakes two of them into its
JavaScript bundle at build time.

## 3. Attach a volume for attachments

Attachments are written to the container filesystem, which is wiped on every redeploy. On the
`backend` service: **Settings → Volumes → New Volume**, mount path `/app/data/attachments`.

Skip this and uploads will vanish on each deploy. (Multiple backend replicas would also need shared
storage — S3 — which is not implemented; keep `numReplicas` at 1.)

## 4. Set the variables

`${{...}}` is Railway's reference syntax; it resolves at deploy time, so no secret is copied by hand.

Generate two secrets first — they must match between `backend` and `notification`:

```bash
openssl rand -base64 48
```

### backend

| Variable | Value |
|----------|-------|
| `DATABASE_URL` | `${{Postgres.DATABASE_URL}}` |
| `JWT_SECRET` | your first generated secret |
| `INTERNAL_SERVICE_TOKEN` | your second generated secret |
| `CORS_ALLOWED_ORIGINS` | `https://${{dashboard.RAILWAY_PUBLIC_DOMAIN}}` |

That is the whole list. Three things that would otherwise need setting are handled in code by
`PlatformEnvironmentPostProcessor`:

- **The database URI.** Railway hands out `postgresql://user:pass@host:port/db`, which the JDBC
  driver cannot read. The post-processor splits it into `spring.datasource.url`, `.username`, and
  `.password`, preserving query parameters like `sslmode`. A `jdbc:` URL passes through untouched,
  so local development and Docker Compose are unaffected.
- **`COOKIE_SECURE` / `COOKIE_SAME_SITE`.** When `RAILWAY_ENVIRONMENT` is present these default to
  `true` and `None`. They have to: each Railway service gets its own subdomain of `up.railway.app`,
  which the Public Suffix List treats as *separate sites*, so the refresh cookie is cross-site and a
  browser drops it under the default `Lax`. Setting either variable explicitly overrides the
  default.
- **`ATTACHMENTS_STORAGE_PATH`.** Defaults to `./data/attachments`, and the image's working
  directory is `/app` — so it already resolves to the volume mount from step 3.

### notification

| Variable | Value |
|----------|-------|
| `JWT_SECRET` | **the same value as the backend** |
| `BACKEND_SERVICE_TOKEN` | the same value as `INTERNAL_SERVICE_TOKEN` |
| `BACKEND_URL` | `http://${{backend.RAILWAY_PRIVATE_DOMAIN}}:${{backend.PORT}}` |

A mismatched `JWT_SECRET` is the single most common failure here: the service starts cleanly, and
WebSocket connections then fail authentication with no obvious cause.

`BACKEND_URL` uses Railway's private network, so outbox polling never leaves the project. If private
networking is unavailable, `https://${{backend.RAILWAY_PUBLIC_DOMAIN}}` works too.

### dashboard

| Variable | Value |
|----------|-------|
| `NEXT_PUBLIC_API_URL` | `https://${{backend.RAILWAY_PUBLIC_DOMAIN}}/api/v1` |
| `NEXT_PUBLIC_WS_URL` | `wss://${{notification.RAILWAY_PUBLIC_DOMAIN}}/ws/notifications` |

Both are `NEXT_PUBLIC_*`, so Next.js compiles them into the browser bundle **at build time**, not at
startup. The Dockerfile already declares matching `ARG`s for Railway to pass through. Changing either
one requires a rebuild, not just a restart — use **Deploy → Redeploy**, not **Restart**.

Note `wss://`, not `ws://`. A secure page cannot open an insecure WebSocket.

## 5. Deploy

Redeploy `backend` first and watch the logs for Flyway applying `V1` through `V902`. Then redeploy
`notification`, then `dashboard`.

Open the dashboard domain and sign in with any seeded account — all use `Demo1234!`:

| Email | Role |
|-------|------|
| customer@resolveai.dev | Customer |
| engineer@resolveai.dev | Customer support |
| manager@resolveai.dev | Support manager |
| admin@resolveai.dev | Administrator |

## Demo credentials are public

Those accounts, including the administrator, ship in `backend/src/main/resources/db/seed/` and their
password is published in this repository. Anyone who finds your URL can sign in as an administrator
of that instance.

That is fine for a portfolio demo holding only fake data. It is not fine for anything else. To
deploy without them, set on the `backend` service:

```
FLYWAY_LOCATIONS=classpath:db/migration
```

Schema migrations still run; the demo organisations, users, tickets, and SLA policy assignments do
not. You will need to register the first account through the sign-up page and promote it to
administrator directly in the database.

Never reuse a demo instance's `JWT_SECRET` or `INTERNAL_SERVICE_TOKEN` anywhere else.

## Turning this into a one-click template

Railway templates are authored in the dashboard, not from a file in the repository — there is no
committed blueprint that provisions services, volumes, and variables. `railway.json` covers build
and deploy settings only.

The supported route is to generate a template *from the project you just deployed*:

1. Open the project → **Settings → Generate Template from Project**.
2. Railway reads the four services, their volumes, and their variables into the template composer.
3. Replace the two secrets with generated ones so every deploy gets its own:
   - `JWT_SECRET` → `${{secret(48)}}` on `backend`, and `${{backend.JWT_SECRET}}` on `notification`
     so the two stay identical.
   - `INTERNAL_SERVICE_TOKEN` → `${{secret(48)}}` on `backend`, referenced as
     `${{backend.INTERNAL_SERVICE_TOKEN}}` from `notification`.
4. **Publish**. You get a `https://railway.com/template/...` URL.

Add the badge to the README so the project deploys in one click:

```markdown
[![Deploy on Railway](https://railway.com/button.svg)](https://railway.com/template/YOUR_ID)
```

Anyone using that button gets their own database, their own secrets, and their own domains. Do this
once the manual deploy is working — the template is a snapshot, so it inherits whatever is broken.

## Costs

Four services on Railway's Hobby plan run roughly $5–20/month depending on usage. The backend is the
heaviest — a JVM idles around 300–400 MB. Compare with the AWS design in
[aws-deployment.md](aws-deployment.md) at roughly $115/month.

## Troubleshooting

| Symptom | Cause |
|---------|-------|
| Backend crash-loops on boot, Flyway error | Check `DATABASE_URL` resolved — a bare `${{Postgres.DATABASE_URL}}` fails if the service is not named `Postgres` |
| Backend healthcheck times out | JVM cold start can exceed the default window; `healthcheckTimeout` is already 300s |
| Login succeeds, then logs out on refresh | `COOKIE_SECURE`/`COOKIE_SAME_SITE` were set explicitly to something other than `true`/`None` |
| Browser console shows a CORS error | `CORS_ALLOWED_ORIGINS` must be the exact dashboard origin, with `https://` and no trailing slash |
| WebSocket connects then immediately closes | `JWT_SECRET` differs between `backend` and `notification` |
| Dashboard calls `localhost:8080` in production | `NEXT_PUBLIC_*` were set after the build — redeploy, do not restart |
| Attachments disappear after a deploy | Volume not mounted at `/app/data/attachments` |
