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

/**
 * Platform service discovery hands out a bare `host:port` pair — Render's `fromService` with
 * `property: hostport` is one such source. The config schema wants a full URL, so an address
 * arriving without a scheme is assumed to be plain HTTP on the private network.
 */
function withScheme(backendUrl: string | undefined): string | undefined {
  if (!backendUrl || backendUrl.trim() === '') {
    return backendUrl;
  }
  const trimmed = backendUrl.trim();
  return /^[a-z][a-z0-9+.-]*:\/\//i.test(trimmed) ? trimmed : `http://${trimmed}`;
}

export function loadConfig(env: NodeJS.ProcessEnv = process.env): Config {
  // The backend calls this same shared secret INTERNAL_SERVICE_TOKEN. Accepting that name as an
  // alias lets both services read one variable from a single deployment-wide secret, rather than
  // relying on an operator to copy the value into two differently-named settings.
  const source: NodeJS.ProcessEnv = {
    ...env,
    BACKEND_SERVICE_TOKEN: env.BACKEND_SERVICE_TOKEN ?? env.INTERNAL_SERVICE_TOKEN,
    BACKEND_URL: withScheme(env.BACKEND_URL),
  };

  const parsed = configSchema.safeParse(source);

  if (!parsed.success) {
    const formatted = parsed.error.issues
      .map((issue) => `${issue.path.join('.')}: ${issue.message}`)
      .join('; ');
    throw new Error(`Invalid configuration: ${formatted}`);
  }

  return parsed.data;
}
