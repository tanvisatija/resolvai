import { createHmac } from 'node:crypto';
import { describe, it, expect, vi, beforeEach, afterEach } from 'vitest';
import { verifyJwtToken } from '../src/ws/websocket.js';
import { parseOutboxEvent, createOutboxConsumer } from '../src/outbox/consumer.js';
import type { Logger } from '../src/logger.js';

function signToken(payload: Record<string, unknown>, secret: string): string {
  const header = Buffer.from(JSON.stringify({ alg: 'HS256', typ: 'JWT' })).toString('base64url');
  const body = Buffer.from(JSON.stringify(payload)).toString('base64url');
  const unsigned = `${header}.${body}`;
  const sig = createHmac('sha256', secret).update(unsigned).digest('base64url');
  return `${unsigned}.${sig}`;
}

describe('verifyJwtToken', () => {
  const secret = 'test-jwt-secret-at-least-8';

  it('rejects missing token', () => {
    expect(verifyJwtToken('', secret).authenticated).toBe(false);
  });

  it('accepts user: helper tokens', () => {
    const result = verifyJwtToken('user:abc-123', secret);
    expect(result).toEqual({ authenticated: true, userId: 'abc-123' });
  });

  it('accepts valid HS256 JWT', () => {
    const token = signToken({ sub: 'user-1', exp: Math.floor(Date.now() / 1000) + 60 }, secret);
    const result = verifyJwtToken(token, secret);
    expect(result.authenticated).toBe(true);
    expect(result.userId).toBe('user-1');
  });

  it('rejects expired JWT', () => {
    const token = signToken({ sub: 'user-1', exp: Math.floor(Date.now() / 1000) - 10 }, secret);
    const result = verifyJwtToken(token, secret);
    expect(result.authenticated).toBe(false);
    expect(result.reason).toBe('expired_token');
  });

  it('rejects invalid signature', () => {
    const token = signToken({ sub: 'user-1', exp: Math.floor(Date.now() / 1000) + 60 }, secret);
    const tampered = `${token.slice(0, -4)}xxxx`;
    expect(verifyJwtToken(tampered, secret).authenticated).toBe(false);
  });
});

describe('parseOutboxEvent', () => {
  it('accepts a valid event schema', () => {
    const parsed = parseOutboxEvent({
      id: 'evt-1',
      eventType: 'TICKET_CREATED',
      aggregateType: 'Ticket',
      aggregateId: 't-1',
      status: 'PENDING',
      payload: { userId: 'u-1', title: 'Hello' },
    });
    expect(parsed?.id).toBe('evt-1');
    expect(parsed?.payload.userId).toBe('u-1');
  });

  it('rejects malformed events', () => {
    expect(parseOutboxEvent(null)).toBeNull();
    expect(parseOutboxEvent({ id: 1 })).toBeNull();
    expect(parseOutboxEvent({ id: 'x', eventType: 'A' })).toBeNull();
  });

  it('defaults missing payload to empty object', () => {
    const parsed = parseOutboxEvent({
      id: 'evt-2',
      eventType: 'X',
      aggregateType: 'Ticket',
      aggregateId: 't-2',
      status: 'PENDING',
    });
    expect(parsed?.payload).toEqual({});
  });
});

describe('outbox idempotent processing', () => {
  const logger: Logger = {
    debug: vi.fn(),
    info: vi.fn(),
    warn: vi.fn(),
    error: vi.fn(),
    child: () => logger,
  };

  const fetchMock = vi.fn();

  beforeEach(() => {
    fetchMock.mockReset();
    vi.stubGlobal('fetch', fetchMock);
  });

  afterEach(() => {
    vi.unstubAllGlobals();
  });

  it('acks without re-delivering when event already processed', async () => {
    fetchMock.mockResolvedValue({ ok: true, status: 200, json: async () => ([]) });

    const deliverInApp = vi.fn();
    const broadcastToUser = vi.fn();
    const sendPreview = vi.fn();

    const consumer = createOutboxConsumer(
      {
        OUTBOX_POLL_INTERVAL_MS: 60_000,
        BACKEND_URL: 'http://backend.test',
        BACKEND_SERVICE_TOKEN: 'token',
        CONSUMER_ID: 'test-consumer',
      },
      logger,
      { deliverInApp },
      { sendPreview },
      { broadcastToUser },
    );

    consumer.clearProcessedForTest?.();

    const event = {
      id: 'evt-idem-1',
      eventType: 'TICKET_CREATED',
      aggregateType: 'Ticket',
      aggregateId: 'ticket-1',
      status: 'PENDING',
      payload: { userId: 'user-1', title: 'Created', body: 'Body' },
    };

    await consumer.processEventForTest?.(event);
    expect(deliverInApp).toHaveBeenCalledTimes(1);

    await consumer.processEventForTest?.(event);
    expect(deliverInApp).toHaveBeenCalledTimes(1);

    const ackCalls = fetchMock.mock.calls.filter(
      (call) => String(call[0]).includes('/ack'),
    );
    expect(ackCalls.length).toBeGreaterThanOrEqual(2);
  });
});
