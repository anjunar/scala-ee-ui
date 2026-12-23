import { test, expect } from '@playwright/test';

// Tier 1 (ARCHITECTURE 18.1): the test kit's portable scenarios on the browser's DOM backends, the DOM of a client
// render, the DOM a hydration adopted, and the DOM that shows a page on a server. The string backend runs on Node.js (`sbt tier1Check`). The log has a line per
// scenario and per check and ends with the counts; a failing check is a line with FAIL.

for (const backend of ['dom', 'hydrating', 'played-dom']) {
  test(`Tier 1 on the ${backend} backend`, async ({ page }) => {
    await page.goto('/');
    await page.waitForFunction(() => window.tier1);
    const log = await page.evaluate(backend => tier1(backend), backend);
    const failed = log.split('\n').filter(line => line.includes('FAIL'));
    expect(failed, log).toEqual([]);
    expect(log).toMatch(/== \d+ checks, 0 failed\n$/);
  });
}
