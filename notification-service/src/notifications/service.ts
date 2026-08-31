import type { Logger } from '../logger.js';

export interface InAppNotification {
  userId: string;
  title: string;
  body: string;
  eventType?: string;
  entityId?: string;
}

export interface NotificationService {
  deliverInApp(notification: InAppNotification): void;
  listForUser(userId: string): InAppNotification[];
}

export function createNotificationService(logger: Logger): NotificationService {
  const store = new Map<string, InAppNotification[]>();

  return {
    deliverInApp(notification) {
      const existing = store.get(notification.userId) ?? [];
      existing.push(notification);
      store.set(notification.userId, existing);

      logger.info('In-app notification delivered', {
        userId: notification.userId,
        title: notification.title,
        eventType: notification.eventType,
      });
    },
    listForUser(userId) {
      return [...(store.get(userId) ?? [])];
    },
  };
}
