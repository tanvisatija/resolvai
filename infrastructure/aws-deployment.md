# AWS Deployment Guide

This document describes how to deploy ResolveAI to AWS. **No resources are created automatically.** Review pricing and run deploy commands only when intentional.

## Architecture

```
Internet
   │
   ▼
Route 53 + ACM (TLS)
   │
   ▼
Application Load Balancer
   ├── /api/*          → Backend (ECS Fargate)
   ├── /ws/*           → Notification Service (ECS Fargate)
   └── /*              → Dashboard (ECS Fargate)
           │
           ├── RDS PostgreSQL 16 (private subnet)
           ├── S3 (attachments)
           └── Secrets Manager (JWT, DB, SMTP, AI keys)
```

## Services

### Amazon RDS for PostgreSQL
- Engine: PostgreSQL 16
- Multi-AZ for production
- Parameter group enabling `pg_trgm`
- Security group: allow 5432 only from ECS task security groups

### ECS Fargate
Three services (backend, notification-service, dashboard) behind one ALB with path-based routing.

Suggested task sizing for demo:
- Backend: 1 vCPU / 2 GB
- Notification: 0.5 vCPU / 1 GB
- Dashboard: 0.5 vCPU / 1 GB

### Application Load Balancer
- HTTPS listener (ACM certificate)
- Health checks:
  - Backend: `/actuator/health`
  - Notification: `/health`
  - Dashboard: `/api/health`

### S3 Attachments
- Private bucket
- Server-side encryption (SSE-S3 or SSE-KMS)
- Backend IAM role with least-privilege `s3:PutObject` / `GetObject` / `DeleteObject` on the attachments prefix

### Secrets Manager
Store:
- `JWT_SECRET`
- `DATABASE_URL` / credentials
- `INTERNAL_SERVICE_TOKEN`
- Optional `AI_OPENAI_API_KEY`, SMTP credentials

### CloudWatch
Suggested alarms:
- Backend 5xx rate > 1% for 5 minutes
- RDS CPU > 80% for 10 minutes
- SLA checker missing heartbeats (custom metric)
- Notification outbox lag (pending events age)
- ALB unhealthy host count > 0

### ECR
Push images built by CI:
```bash
aws ecr get-login-password | docker login --username AWS --password-stdin <account>.dkr.ecr.<region>.amazonaws.com
docker tag resolveai-backend:latest <account>.dkr.ecr.<region>.amazonaws.com/resolveai-backend:latest
docker push <account>.dkr.ecr.<region>.amazonaws.com/resolveai-backend:latest
```

## Environment variables (production)

Copy from `.env.example` and replace all secrets. Set:
- `SEED_ENABLED=false`
- `AI_OPENAI_ENABLED=false` unless configured
- `CORS_ALLOWED_ORIGINS` to the public dashboard origin
- Cookie `Secure=true` and correct domain for refresh tokens

## Deployment checklist

1. Create VPC with public/private subnets
2. Provision RDS and run Flyway via backend startup
3. Create ECR repositories and push images
4. Create Secrets Manager secrets
5. Create ECS cluster, task definitions, services
6. Configure ALB + ACM + Route 53
7. Verify health endpoints
8. Disable demo seed accounts in production

## Cost note

Even a small always-on Fargate + RDS deployment incurs charges. Prefer stopping non-production stacks when idle.
