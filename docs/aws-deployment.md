# AWS Deployment Design

This document describes a production deployment pattern. **No AWS resources are created automatically.**

## Architecture

```mermaid
flowchart TB
    Route53[Route 53] --> ACM[ACM Certificate]
    ACM --> ALB[Application Load Balancer]
    ALB --> Dashboard[ECS: Dashboard]
    ALB --> Backend[ECS: Backend]
    ALB --> WS[ECS: Notification Service]
    Backend --> RDS[(RDS PostgreSQL)]
    WS --> RDS
    Backend --> S3[S3 Attachments]
    Backend --> SM[Secrets Manager]
    ECS[ECS Fargate Cluster] --> Backend
    ECS --> WS
    ECS --> Dashboard
    CW[CloudWatch Logs/Alarms] --> ECS
```

## Components

| Service | AWS Resource | Notes |
|---------|--------------|-------|
| PostgreSQL | RDS PostgreSQL 16 | Multi-AZ for production, pg_trgm enabled |
| Backend | ECS Fargate | 2+ tasks, health check on /actuator/health |
| Notification | ECS Fargate | WebSocket sticky sessions optional |
| Dashboard | ECS Fargate or Amplify | Next.js standalone container |
| Load Balancer | ALB | Path routing: /api → backend, /ws → notify |
| Attachments | S3 | IAM role for backend task |
| Secrets | Secrets Manager | JWT secret, DB password, service token |
| Images | ECR | One repo per service |
| DNS/TLS | Route 53 + ACM | Custom domain |
| Monitoring | CloudWatch | Logs, CPU/memory alarms, SLA breach alerts |

## Environment Variables (Production)

Store in Secrets Manager / ECS task definitions:

- `DATABASE_URL`, `DATABASE_USERNAME`, `DATABASE_PASSWORD`
- `JWT_SECRET` (32+ chars, rotated periodically)
- `INTERNAL_SERVICE_TOKEN`
- `CORS_ALLOWED_ORIGINS=https://app.resolveai.example.com`
- `AI_OPENAI_API_KEY` (optional)
- `ATTACHMENTS_S3_BUCKET`, `AWS_REGION`

## Deployment Steps

1. Create VPC with public/private subnets
2. Provision RDS PostgreSQL with security group allowing ECS tasks only
3. Create ECR repos and push images:
   ```bash
   docker build -t resolve-ai-backend ./backend
   docker tag resolve-ai-backend:latest $ECR/backend:latest
   docker push $ECR/backend:latest
   ```
4. Create ECS cluster and task definitions with health checks
5. Configure ALB target groups and listener rules
6. Run Flyway migrations (init container or CI job)
7. Configure CloudWatch alarms:
   - Backend 5xx rate > 1%
   - RDS CPU > 80%
   - SLA breach event rate spike
   - Notification outbox FAILED count > 0

## Optional IaC

Terraform or CloudFormation templates can live in `infrastructure/aws/`. Require explicit `terraform apply` — never auto-provision.

## Cost Considerations

- RDS db.t4g.medium: ~$50/month
- ECS Fargate (3 services, 0.5 vCPU each): ~$45/month
- ALB: ~$20/month
- Use Fargate Spot for non-critical dev/staging

## Scaling Triggers

| Metric | Action |
|--------|--------|
| Backend CPU > 70% sustained | Scale ECS tasks |
| RDS connections > 80% | Add PgBouncer / RDS Proxy |
| Outbox lag > 30s | Scale notification consumers |
| Search p95 > 200ms | Introduce Elasticsearch
