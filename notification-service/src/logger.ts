import type { Config } from './config.js';

export type LogLevel = 'debug' | 'info' | 'warn' | 'error';

const LOG_LEVELS: Record<LogLevel, number> = {
  debug: 0,
  info: 1,
  warn: 2,
  error: 3,
};

export interface Logger {
  debug(message: string, context?: Record<string, unknown>): void;
  info(message: string, context?: Record<string, unknown>): void;
  warn(message: string, context?: Record<string, unknown>): void;
  error(message: string, context?: Record<string, unknown>): void;
  child(context: Record<string, unknown>): Logger;
}

function writeLog(
  level: LogLevel,
  service: string,
  message: string,
  context: Record<string, unknown>,
  minLevel: LogLevel,
): void {
  if (LOG_LEVELS[level] < LOG_LEVELS[minLevel]) {
    return;
  }

  const entry = {
    timestamp: new Date().toISOString(),
    level,
    service,
    message,
    ...context,
  };

  process.stdout.write(`${JSON.stringify(entry)}\n`);
}

export function createLogger(config: Pick<Config, 'LOG_LEVEL'>, service = 'notification-service'): Logger {
  const minLevel = config.LOG_LEVEL;

  const logger: Logger = {
    debug(message, context = {}) {
      writeLog('debug', service, message, context, minLevel);
    },
    info(message, context = {}) {
      writeLog('info', service, message, context, minLevel);
    },
    warn(message, context = {}) {
      writeLog('warn', service, message, context, minLevel);
    },
    error(message, context = {}) {
      writeLog('error', service, message, context, minLevel);
    },
    child(childContext) {
      return createChildLogger(logger, childContext);
    },
  };

  return logger;
}

function createChildLogger(parent: Logger, childContext: Record<string, unknown>): Logger {
  return {
    debug(message, context = {}) {
      parent.debug(message, { ...childContext, ...context });
    },
    info(message, context = {}) {
      parent.info(message, { ...childContext, ...context });
    },
    warn(message, context = {}) {
      parent.warn(message, { ...childContext, ...context });
    },
    error(message, context = {}) {
      parent.error(message, { ...childContext, ...context });
    },
    child(nestedContext) {
      return createChildLogger(parent, { ...childContext, ...nestedContext });
    },
  };
}
