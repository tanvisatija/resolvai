import type { Logger } from '../logger.js';
import type { Config } from '../config.js';

export interface EmailPreview {
  to: string;
  subject: string;
  body: string;
}

export interface EmailAdapter {
  sendPreview(email: EmailPreview): Promise<void> | void;
}

/** Dev adapter: logs email content only (no network). */
export function createEmailDevAdapter(logger: Logger): EmailAdapter {
  return {
    sendPreview(email) {
      logger.info('Email preview (dev adapter)', {
        to: email.to,
        subject: email.subject,
        bodyPreview: email.body.slice(0, 200),
        bodyLength: email.body.length,
      });
    },
  };
}

/**
 * SMTP stub controlled by env. When SMTP_ENABLED=true, logs intended SMTP delivery
 * using host/port/from from config. Does not open a real SMTP connection (no secrets sent).
 * Swap this adapter for a real transporter in production.
 */
export function createSmtpStubAdapter(
  config: Pick<Config, 'SMTP_ENABLED' | 'SMTP_HOST' | 'SMTP_PORT' | 'SMTP_FROM' | 'SMTP_USER'>,
  logger: Logger,
): EmailAdapter {
  return {
    async sendPreview(email) {
      if (!config.SMTP_ENABLED) {
        logger.debug('SMTP disabled; skipping email', { to: email.to, subject: email.subject });
        return;
      }
      logger.info('SMTP stub delivery', {
        host: config.SMTP_HOST ?? '(unset)',
        port: config.SMTP_PORT ?? 587,
        from: config.SMTP_FROM ?? 'noreply@resolveai.dev',
        user: config.SMTP_USER ? '[set]' : '(unset)',
        to: email.to,
        subject: email.subject,
        bodyPreview: email.body.slice(0, 200),
      });
    },
  };
}

export function createEmailAdapter(
  config: Pick<Config, 'SMTP_ENABLED' | 'SMTP_HOST' | 'SMTP_PORT' | 'SMTP_FROM' | 'SMTP_USER'>,
  logger: Logger,
): EmailAdapter {
  if (config.SMTP_ENABLED) {
    return createSmtpStubAdapter(config, logger);
  }
  return createEmailDevAdapter(logger);
}

/** @deprecated Prefer EmailAdapter */
export type EmailDevAdapter = EmailAdapter;
