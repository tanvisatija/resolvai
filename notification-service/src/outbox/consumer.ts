import type { Config } from '../config.js';
import type { Logger } from '../logger.js';
import type { NotificationService } from '../notifications/service.js';
import type { EmailAdapter } from '../email/dev-adapter.js';
import type { WebSocketHub } from '../ws/websocket.js';

export interface BackendOutboxEvent {
  id: string;
  eventType: string;
  aggregateType: string;
  aggregateId: string;
  payload: Record<string, unknown>;
  status: string;
  createdAt?: string;
}

export function parseOutboxEvent(raw: unknown): BackendOutboxEvent | null {
  if (!raw || typeof raw !== 'object') return null;
  const event = raw as Record<string, unknown>;
  if (typeof event.id !== 'string' || event.id.length === 0) return null;
  if (typeof event.eventType !== 'string') return null;
  if (typeof event.aggregateType !== 'string') return null;
  if (typeof event.aggregateId !== 'string') return null;
  if (typeof event.status !== 'string') return null;
  const payload =
    event.payload && typeof event.payload === 'object' && !Array.isArray(event.payload)
      ? (event.payload as Record<string, unknown>)
      : {};
  return {
    id: event.id,
    eventType: event.eventType,
    aggregateType: event.aggregateType,
    aggregateId: event.aggregateId,
    payload,
    status: event.status,
    createdAt: typeof event.createdAt === 'string' ? event.createdAt : undefined,
  };
}

export interface OutboxConsumer {
  start(): void;
  stop(): void;
  isRunning(): boolean;
  /** Test hook: process a single event (idempotent). */
  processEventForTest?(event: BackendOutboxEvent): Promise<void>;
  /** Test hook: clear in-memory processed set. */
  clearProcessedForTest?(): void;
}

const PROCESSED = new Set<string>();

function sleep(ms: number): Promise<void> {
  return new Promise((resolve) => setTimeout(resolve, ms));
}

async function fetchWithRetry(
  url: string,
  options: RequestInit,
  logger: Logger,
  maxAttempts = 3,
): Promise<Response> {
  let lastError: unknown;
  for (let attempt = 1; attempt <= maxAttempts; attempt += 1) {
    try {
      const response = await fetch(url, options);
      if (response.status >= 500 && attempt < maxAttempts) {
        const delay = Math.min(1000 * 2 ** (attempt - 1) + Math.random() * 200, 8000);
        logger.warn('Backend transient error, retrying', { status: response.status, attempt, delay });
        await sleep(delay);
        continue;
      }
      return response;
    } catch (error) {
      lastError = error;
      if (attempt < maxAttempts) {
        const delay = Math.min(1000 * 2 ** (attempt - 1) + Math.random() * 200, 8000);
        logger.warn('Backend request failed, retrying', { attempt, delay, error: String(error) });
        await sleep(delay);
      }
    }
  }
  throw lastError instanceof Error ? lastError : new Error(String(lastError));
}

export function createOutboxConsumer(
  config: Pick<
    Config,
    'OUTBOX_POLL_INTERVAL_MS' | 'BACKEND_URL' | 'BACKEND_SERVICE_TOKEN' | 'CONSUMER_ID'
  >,
  logger: Logger,
  notificationService: NotificationService,
  emailAdapter: EmailAdapter,
  wsHub: WebSocketHub,
): OutboxConsumer {
  let timer: NodeJS.Timeout | undefined;
  let running = false;
  let polling = false;

  const headers = {
    'Content-Type': 'application/json',
    'X-Service-Token': config.BACKEND_SERVICE_TOKEN,
  };

  const processEvent = async (event: BackendOutboxEvent): Promise<void> => {
    if (PROCESSED.has(event.id)) {
      logger.debug('Skipping already processed event', { eventId: event.id });
      await fetchWithRetry(
        `${config.BACKEND_URL}/internal/outbox/${event.id}/ack`,
        { method: 'POST', headers },
        logger,
      );
      return;
    }

    const claimResponse = await fetchWithRetry(
      `${config.BACKEND_URL}/internal/outbox/${event.id}/claim`,
      {
        method: 'POST',
        headers,
        body: JSON.stringify({ claimedBy: config.CONSUMER_ID }),
      },
      logger,
    );

    if (!claimResponse.ok) {
      logger.warn('Failed to claim event', { eventId: event.id, status: claimResponse.status });
      return;
    }

    try {
      const payload = event.payload ?? {};
      const userId = typeof payload.userId === 'string' ? payload.userId : undefined;
      const title =
        typeof payload.title === 'string'
          ? payload.title
          : event.eventType.replace(/_/g, ' ');
      const body =
        typeof payload.body === 'string'
          ? payload.body
          : typeof payload.message === 'string'
            ? payload.message
            : '';

      if (userId) {
        notificationService.deliverInApp({ userId, title, body, eventType: event.eventType, entityId: event.aggregateId });
        wsHub.broadcastToUser(userId, {
          type: event.eventType,
          aggregateType: event.aggregateType,
          aggregateId: event.aggregateId,
          payload,
        });
      }

      if (payload.email && typeof payload.email === 'string') {
        await emailAdapter.sendPreview({
          to: payload.email,
          subject: title,
          body,
        });
      }

      PROCESSED.add(event.id);

      await fetchWithRetry(
        `${config.BACKEND_URL}/internal/outbox/${event.id}/ack`,
        { method: 'POST', headers },
        logger,
      );

      logger.info('Processed outbox event', { eventId: event.id, eventType: event.eventType });
    } catch (error) {
      const message = error instanceof Error ? error.message : String(error);
      await fetchWithRetry(
        `${config.BACKEND_URL}/internal/outbox/${event.id}/fail`,
        {
          method: 'POST',
          headers,
          body: JSON.stringify({ error: message }),
        },
        logger,
      );
      logger.error('Event processing failed', { eventId: event.id, error: message });
    }
  };

  const poll = async (): Promise<void> => {
    if (polling) return;
    polling = true;
    try {
      const response = await fetchWithRetry(
        `${config.BACKEND_URL}/internal/outbox/pending?limit=25`,
        { headers },
        logger,
      );

      if (!response.ok) {
        logger.warn('Outbox poll failed', { status: response.status });
        return;
      }

      const raw = await response.json();
      const list = Array.isArray(raw) ? raw : [];
      for (const item of list) {
        const event = parseOutboxEvent(item);
        if (!event) {
          logger.warn('Skipping malformed outbox event', { item });
          continue;
        }
        await processEvent(event);
      }
    } catch (error) {
      logger.error('Outbox poll error', { error: String(error) });
    } finally {
      polling = false;
    }
  };

  return {
    start() {
      if (running) return;
      running = true;
      logger.info('Outbox consumer started', {
        pollIntervalMs: config.OUTBOX_POLL_INTERVAL_MS,
        backendUrl: config.BACKEND_URL,
      });
      timer = setInterval(() => {
        void poll();
      }, config.OUTBOX_POLL_INTERVAL_MS);
      void poll();
    },
    stop() {
      if (!running) return;
      running = false;
      if (timer) {
        clearInterval(timer);
        timer = undefined;
      }
      logger.info('Outbox consumer stopped');
    },
    isRunning() {
      return running;
    },
    processEventForTest: processEvent,
    clearProcessedForTest() {
      PROCESSED.clear();
    },
  };
}
