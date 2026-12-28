import { defineConfig, devices } from '@playwright/test';

const CI = Boolean(process.env['CI']);
const FRONTEND_PORT = process.env['E2E_FRONTEND_PORT'] || '4200';
const BACKEND_PORT = process.env['E2E_BACKEND_PORT'] || '8080';
const FRONTEND_URL = `http://127.0.0.1:${FRONTEND_PORT}`;
const BACKEND_URL = `http://127.0.0.1:${BACKEND_PORT}`;

// E2E tests (US-T11) run against a real Spring Boot backend using the deterministic stub
// flight provider (no external network dependency) and the Angular dev server proxy.
// P3 relies on the alert scheduler running every 2 seconds, so the backend is always started
// with ALERT_SCHEDULER_ENABLED=true and a fast ALERT_SCHEDULER_CRON (every 2 seconds).
export default defineConfig({
  testDir: './e2e',
  fullyParallel: false,
  workers: 1,
  forbidOnly: CI,
  retries: CI ? 1 : 0,
  timeout: 60_000,
  expect: {
    timeout: 15_000,
  },
  reporter: CI ? [['list'], ['html', { open: 'never' }]] : 'list',
  use: {
    baseURL: FRONTEND_URL,
    trace: 'on-first-retry',
    screenshot: 'only-on-failure',
    video: 'retain-on-failure',
    locale: 'fr-FR',
    timezoneId: 'UTC',
  },
  projects: [
    {
      name: 'chromium',
      use: { ...devices['Desktop Chrome'] },
    },
  ],
  webServer: [
    {
      command: 'node e2e/support/start-backend.mjs',
      url: `${BACKEND_URL}/api/v1/health`,
      reuseExistingServer: !CI,
      timeout: 240_000,
      env: {
        SPRING_PROFILES_ACTIVE: 'local',
        FLIGHT_PROVIDER_TYPE: 'stub',
        ALERT_SCHEDULER_ENABLED: 'true',
        ALERT_SCHEDULER_CRON: '*/2 * * * * *',
        JWT_SECRET: 'dHJpcG1pbnQtbG9jYWwtZGV2LWp3dC1zZWNyZXQta2V5IQ==',
        SERVER_PORT: BACKEND_PORT,
      },
    },
    {
      command: `npm start -- --host 127.0.0.1 --port ${FRONTEND_PORT}`,
      url: FRONTEND_URL,
      reuseExistingServer: !CI,
      timeout: 180_000,
    },
  ],
});
