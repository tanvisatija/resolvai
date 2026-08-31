import { fileURLToPath } from 'node:url';
import Fastify from 'fastify';
import { loadConfig } from './config.js';
import { createLogger } from './logger.js';
import { registerHealthRoutes } from './routes/health.js';
import { registerWebSocketRoutes } from './ws/websocket.js';
import { createOutboxConsumer } from './outbox/consumer.js';
import { createNotificationService } from './notifications/service.js';
import { createEmailAdapter } from './email/dev-adapter.js';

const SERVICE_NAME = 'notification-service';
const SERVICE_VERSION = '1.0.0';

export async function buildApp() {
  const config = loadConfig();
  const logger = createLogger(config);

  const app = Fastify({
    logger: false,
    requestIdHeader: 'x-request-id',
    genReqId: () => crypto.randomUUID(),
  });

  const notificationService = createNotificationService(logger.child({ component: 'notifications' }));
  const emailAdapter = createEmailAdapter(config, logger.child({ component: 'email' }));
  const wsHub = await registerWebSocketRoutes(app, config, logger.child({ component: 'websocket' }));

  const outboxConsumer = createOutboxConsumer(
    config,
    logger.child({ component: 'outbox' }),
    notificationService,
    emailAdapter,
    wsHub,
  );

  await registerHealthRoutes(app, {
    serviceName: SERVICE_NAME,
    version: SERVICE_VERSION,
  });

  app.addHook('onClose', async () => {
    outboxConsumer.stop();
  });

  return { app, config, logger, outboxConsumer };
}

async function main(): Promise<void> {
  const { app, config, logger, outboxConsumer } = await buildApp();

  outboxConsumer.start();

  try {
    await app.listen({ port: config.PORT, host: '0.0.0.0' });
    logger.info('Notification service listening', {
      port: config.PORT,
      env: config.NODE_ENV,
    });
  } catch (error) {
    logger.error('Failed to start server', {
      error: error instanceof Error ? error.message : String(error),
    });
    process.exit(1);
  }
}

const isDirectRun = process.argv[1] === fileURLToPath(import.meta.url);

if (isDirectRun) {
  void main();
}
