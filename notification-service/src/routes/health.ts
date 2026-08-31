import type { FastifyInstance } from 'fastify';

export interface HealthRouteOptions {
  serviceName: string;
  version: string;
}

export async function registerHealthRoutes(
  app: FastifyInstance,
  options: HealthRouteOptions,
): Promise<void> {
  app.get('/health', async (_request, reply) => {
    return reply.code(200).send({
      status: 'ok',
      service: options.serviceName,
      version: options.version,
      timestamp: new Date().toISOString(),
    });
  });

  app.get('/ready', async (_request, reply) => {
    return reply.code(200).send({
      status: 'ready',
      service: options.serviceName,
      checks: {
        server: 'up',
        outbox: 'idle',
      },
      timestamp: new Date().toISOString(),
    });
  });
}
