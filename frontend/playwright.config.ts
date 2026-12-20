import { defineConfig, devices } from '@playwright/test';

/**
 * End-to-end tests run against a full stack (web + API + database with the demo profile):
 *   docker compose up --build            # http://localhost:4200
 *   npm run e2e
 * E2E_BASE_URL points at another deployment; E2E_BROWSER_CHANNEL=chrome uses the system Chrome instead of the
 * browser downloaded by `npx playwright install chromium`.
 */
export default defineConfig({
  testDir: './e2e',
  // The scenarios share one database (stock, orders), so they run one after another.
  fullyParallel: false,
  workers: 1,
  retries: process.env['CI'] ? 1 : 0,
  forbidOnly: !!process.env['CI'],
  reporter: process.env['CI'] ? [['list'], ['html', { open: 'never' }]] : 'list',
  use: {
    baseURL: process.env['E2E_BASE_URL'] ?? 'http://localhost:4200',
    locale: 'es-CO',
    trace: 'retain-on-failure',
    screenshot: 'only-on-failure',
  },
  projects: [
    {
      name: 'chromium',
      use: {
        ...devices['Desktop Chrome'],
        channel: process.env['E2E_BROWSER_CHANNEL'] || undefined,
      },
    },
  ],
});
