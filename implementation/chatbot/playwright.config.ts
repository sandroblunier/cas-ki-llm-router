import { defineConfig, devices } from '@playwright/test';

// Standard: Entwicklungsserver gegen den simulierten Router.
// Mit E2E_BASE_URL laufen dieselben Tests gegen eine andere Auslieferung (z. B. nginx),
// deren Proxy auf den simulierten Router (Port 8099) zeigt.
const external = process.env['E2E_BASE_URL'];
const API_KEY = 'e2e-geheimer-schluessel';

export default defineConfig({
  testDir: 'e2e',
  fullyParallel: true,
  reporter: 'list',
  use: {
    baseURL: external ?? 'http://localhost:4299',
    trace: 'retain-on-failure',
    ...devices['Desktop Chrome'],
  },
  webServer: [
    {
      command: 'node e2e/fake-router.mjs',
      url: 'http://127.0.0.1:8099/health',
      env: { PORT: '8099', ROUTER_API_KEY: API_KEY },
      reuseExistingServer: false,
    },
    ...(external
      ? []
      : [
          {
            command: 'npx ng serve --port 4299',
            url: 'http://localhost:4299',
            env: { ROUTER_URL: 'http://127.0.0.1:8099', ROUTER_API_KEY: API_KEY },
            timeout: 120_000,
          },
        ]),
  ],
});
