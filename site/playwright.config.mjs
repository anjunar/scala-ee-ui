import { defineConfig } from '@playwright/test';

// The site's suite (UI8, D3), against its development server, which renders with the output of
// `sbt --server siteJS/fastLinkJS`. Run it from site/ with `npx playwright test`; Playwright resolves from the
// repository's node_modules. As in npm/browser-tests, EMBER_FIREFOX_CHANNEL=moz-firefox selects the installed Firefox.
const firefoxChannel = process.env.EMBER_FIREFOX_CHANNEL;
const port = Number(process.env.SITE_TEST_PORT ?? 4319);

export default defineConfig({
  testDir: './test',
  fullyParallel: true,
  workers: 3,
  outputDir: '../target/site-results',
  use: { baseURL: `http://127.0.0.1:${port}` },
  projects: [
    // What the server sends: statuses, 1.1.7's markup (B-UI3), the downloads. No browser.
    { name: 'server', testMatch: /server\.spec\.mjs/ },
    ...['chromium', 'firefox', 'webkit'].map(browserName => ({
      name: browserName,
      testIgnore: /server\.spec\.mjs/,
      use: {
        browserName,
        viewport: { width: 1280, height: 800 },
        ...(browserName === 'firefox' && firefoxChannel ? { channel: firefoxChannel } : {}),
      },
    })),
  ],
  webServer: {
    command: 'node server/server.mjs',
    env: { PORT: String(port) },
    url: `http://127.0.0.1:${port}/scala-ee-ui/`,
    reuseExistingServer: false,
    timeout: 120_000,
  },
});
