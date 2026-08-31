import { z } from 'zod';

const configSchema = z.object({
  NODE_ENV: z.enum(['development', 'test', 'production']).default('development'),
  PORT: z.coerce.number().int().positive().default(3001),
  LOG_LEVEL: z.enum(['debug', 'info', 'warn', 'error']).default('info'),
  JWT_SECRET: z.string().min(1).default('dev-jwt-secret-change-in-production'),
  OUTBOX_POLL_INTERVAL_MS: z.coerce.number().int().positive().default(2000),
  BACKEND_URL: z.string().url().default('http://localhost:8080'),
  BACKEND_SERVICE_TOKEN: z.string().min(1).default('dev-internal-service-token-change-in-prod'),
  CONSUMER_ID: z.string().min(1).default('notification-service-1'),
  SMTP_ENABLED: z.coerce.boolean().default(false),
  SMTP_HOST: z.string().optional(),
  SMTP_PORT: z.coerce.number().int().optional(),
  SMTP_USER: z.string().optional(),
  SMTP_PASSWORD: z.string().optional(),
  SMTP_FROM: z.string().email().optional(),
});

export type Config = z.infer<typeof configSchema>;

export function loadConfig(env: NodeJS.ProcessEnv = process.env): Config {
  const parsed = configSchema.safeParse(env);

  if (!parsed.success) {
    const formatted = parsed.error.issues
      .map((issue) => `${issue.path.join('.')}: ${issue.message}`)
      .join('; ');
    throw new Error(`Invalid configuration: ${formatted}`);
  }

  return parsed.data;
}
