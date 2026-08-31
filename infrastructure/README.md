# ResolveAI AWS Infrastructure (optional)

These templates are **documentation and scaffolding only**. They do **not** create chargeable AWS resources unless you explicitly deploy them.

## Recommended architecture

| Component | AWS service |
|-----------|-------------|
| PostgreSQL | Amazon RDS PostgreSQL 16 |
| Backend | ECS Fargate (or App Runner) |
| Notification service | ECS Fargate |
| Dashboard | ECS Fargate or CloudFront + S3 (static export alternative) |
| Load balancing | Application Load Balancer |
| Attachments | Amazon S3 |
| Secrets | AWS Secrets Manager |
| Images | Amazon ECR |
| Logs / metrics | CloudWatch |
| DNS / TLS | Route 53 + ACM |

## Explicit deploy

```bash
# Example only — review costs before running
aws cloudformation deploy \
  --template-file infrastructure/cloudformation/resolveai-stack.yaml \
  --stack-name resolveai-dev \
  --capabilities CAPABILITY_NAMED_IAM \
  --parameter-overrides EnvironmentName=dev
```

See [aws-deployment.md](./aws-deployment.md) for full guidance.
