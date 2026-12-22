import { defineConfig } from '@playwright/test'

const launchedPort = process.env.EB_TEST_WEB_PORT
if (launchedPort && (!/^\d{4,5}$/.test(launchedPort) || +launchedPort < 1024 || +launchedPort > 65535)) {
  throw new Error('EB_TEST_WEB_PORT must be a local port from 1024 to 65535.')
}

export default defineConfig({
  testDir: './tests',
  workers: 1,
  use: {
    baseURL: 'http://127.0.0.1:' + (launchedPort || '3000'),
    launchOptions: { executablePath: process.env.CHROMIUM_PATH },
    trace: 'retain-on-failure',
  },
  webServer: launchedPort ? undefined : {
    command: 'npm run dev -- --host 127.0.0.1',
    url: 'http://127.0.0.1:3000',
    reuseExistingServer: !process.env.CI,
  },
})
