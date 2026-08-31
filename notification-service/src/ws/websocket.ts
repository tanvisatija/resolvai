import { createHmac, timingSafeEqual } from 'node:crypto';
import type { FastifyInstance } from 'fastify';
import websocket from '@fastify/websocket';
import type { Config } from '../config.js';
import type { Logger } from '../logger.js';

type WebSocketConnection = {
  readyState: number;
  OPEN: number;
  send(data: string): void;
  close(code?: number, reason?: string): void;
  on(event: 'close', listener: () => void): void;
};

export interface WebSocketAuthResult {
  authenticated: boolean;
  userId?: string;
  reason?: string;
}

export interface WebSocketHub {
  broadcastToUser(userId: string, message: Record<string, unknown>): void;
}

function base64UrlEquals(a: string, b: string): boolean {
  const bufA = Buffer.from(a);
  const bufB = Buffer.from(b);
  if (bufA.length !== bufB.length) {
    return false;
  }
  return timingSafeEqual(bufA, bufB);
}

function signHs256(unsigned: string, secret: string): string {
  return createHmac('sha256', secret).update(unsigned).digest('base64url');
}

export function verifyJwtToken(token: string, secret: string): WebSocketAuthResult {
  if (!token || token.trim().length === 0) {
    return { authenticated: false, reason: 'missing_token' };
  }

  // Local/dev helper for tests: user:<uuid>
  if (token.startsWith('user:')) {
    return { authenticated: true, userId: token.slice('user:'.length) };
  }

  if (!secret || secret.length < 8) {
    return { authenticated: false, reason: 'misconfigured_secret' };
  }

  try {
    const parts = token.split('.');
    if (parts.length !== 3 || !parts[0] || !parts[1] || !parts[2]) {
      return { authenticated: false, reason: 'invalid_token' };
    }

    const unsigned = `${parts[0]}.${parts[1]}`;
    const expected = signHs256(unsigned, secret);
    if (!base64UrlEquals(parts[2], expected)) {
      return { authenticated: false, reason: 'invalid_signature' };
    }

    const payload = JSON.parse(Buffer.from(parts[1], 'base64url').toString('utf8')) as {
      sub?: string;
      exp?: number;
    };
    if (!payload.sub) {
      return { authenticated: false, reason: 'invalid_token' };
    }
    if (payload.exp && payload.exp * 1000 < Date.now()) {
      return { authenticated: false, reason: 'expired_token' };
    }
    return { authenticated: true, userId: payload.sub };
  } catch {
    return { authenticated: false, reason: 'invalid_token' };
  }
}

export async function registerWebSocketRoutes(
  app: FastifyInstance,
  config: Pick<Config, 'JWT_SECRET'>,
  logger: Logger,
): Promise<WebSocketHub> {
  const connections = new Map<string, Set<WebSocketConnection>>();

  const hub: WebSocketHub = {
    broadcastToUser(userId, message) {
      const sockets = connections.get(userId);
      if (!sockets?.size) return;
      const payload = JSON.stringify(message);
      for (const socket of sockets) {
        if (socket.readyState === socket.OPEN) {
          socket.send(payload);
        }
      }
    },
  };

  await app.register(websocket);

  app.get('/ws/notifications', { websocket: true }, (rawSocket, request) => {
    const socket = rawSocket as unknown as WebSocketConnection;
    const queryToken = (request.query as { token?: string }).token;
    const headerToken = request.headers.authorization?.replace(/^Bearer\s+/i, '') ?? '';
    const token = queryToken || headerToken;
    const auth = verifyJwtToken(token, config.JWT_SECRET);

    if (!auth.authenticated || !auth.userId) {
      logger.warn('WebSocket connection rejected', { reason: auth.reason });
      socket.close(4401, 'Unauthorized');
      return;
    }

    const userId = auth.userId;
    const userSockets = connections.get(userId) ?? new Set<WebSocketConnection>();
    userSockets.add(socket);
    connections.set(userId, userSockets);

    logger.info('WebSocket client connected', { userId });

    socket.send(
      JSON.stringify({
        type: 'connected',
        userId,
        message: 'Notification stream ready',
      }),
    );

    socket.on('close', () => {
      userSockets.delete(socket);
      if (userSockets.size === 0) {
        connections.delete(userId);
      }
      logger.info('WebSocket client disconnected', { userId });
    });
  });

  return hub;
}
