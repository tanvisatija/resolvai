import { describe, expect, it } from 'vitest';
import { loadConfig } from '../src/config.js';

/** The minimum a valid environment needs; individual tests layer on top of this. */
const base = { JWT_SECRET: 'test-secret', BACKEND_SERVICE_TOKEN: 'token' };

describe('loadConfig', () => {
  it('accepts INTERNAL_SERVICE_TOKEN as an alias for BACKEND_SERVICE_TOKEN', () => {
    // The backend names this same shared secret INTERNAL_SERVICE_TOKEN, so one platform-level
    // secret can feed both services.
    const config = loadConfig({ JWT_SECRET: 's', INTERNAL_SERVICE_TOKEN: 'shared-token' });
    expect(config.BACKEND_SERVICE_TOKEN).toBe('shared-token');
  });

  it('prefers an explicit BACKEND_SERVICE_TOKEN over the alias', () => {
    const config = loadConfig({
      JWT_SECRET: 's',
      BACKEND_SERVICE_TOKEN: 'explicit',
      INTERNAL_SERVICE_TOKEN: 'alias',
    });
    expect(config.BACKEND_SERVICE_TOKEN).toBe('explicit');
  });

  it('adds a scheme to a bare host:port from platform service discovery', () => {
    const config = loadConfig({ ...base, BACKEND_URL: 'resolveai-backend:10000' });
    expect(config.BACKEND_URL).toBe('http://resolveai-backend:10000');
  });

  it('leaves a fully-qualified URL untouched', () => {
    expect(loadConfig({ ...base, BACKEND_URL: 'https://api.example.com' }).BACKEND_URL)
      .toBe('https://api.example.com');
    expect(loadConfig({ ...base, BACKEND_URL: 'http://localhost:8080' }).BACKEND_URL)
      .toBe('http://localhost:8080');
  });

  it('falls back to the local default when no backend URL is given', () => {
    expect(loadConfig(base).BACKEND_URL).toBe('http://localhost:8080');
  });

  it('rejects an environment it cannot make sense of', () => {
    expect(() => loadConfig({ ...base, PORT: 'not-a-number' })).toThrow(/Invalid configuration/);
  });
});
