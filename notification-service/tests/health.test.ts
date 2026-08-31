import { describe, it, expect, afterEach } from 'vitest';
import type { FastifyInstance } from 'fastify';
import { buildApp } from '../src/index.js';

describe('health endpoints', () => {
  let app: FastifyInstance;

  afterEach(async () => {
    if (app) {
      await app.close();
    }
  });

  it('GET /health returns ok status', async () => {
    const built = await buildApp();
    app = built.app;

    const response = await app.inject({
      method: 'GET',
      url: '/health',
    });

    expect(response.statusCode).toBe(200);

    const body = response.json<{ status: string; service: string; version: string; timestamp: string }>();
    expect(body.status).toBe('ok');
    expect(body.service).toBe('notification-service');
    expect(body.version).toBe('1.0.0');
    expect(body.timestamp).toBeDefined();
  });

  it('GET /ready returns ready status', async () => {
    const built = await buildApp();
    app = built.app;

    const response = await app.inject({
      method: 'GET',
      url: '/ready',
    });

    expect(response.statusCode).toBe(200);

    const body = response.json<{ status: string; checks: { server: string; outbox: string } }>();
    expect(body.status).toBe('ready');
    expect(body.checks.server).toBe('up');
    expect(body.checks.outbox).toBe('idle');
  });
});
