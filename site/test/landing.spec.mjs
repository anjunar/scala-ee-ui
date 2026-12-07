import { test, expect } from '@playwright/test';

import { url } from './site.mjs';

// The landing page (UI8, D4): its live example is the starter's Counter, rendered by the server and hydrated in place.

test.beforeEach(async ({ page }) => {
  // The server's nodes, taken before the client runs, to show that hydration adopts them.
  await page.addInitScript(() => {
    document.addEventListener('readystatechange', () => {
      if (document.readyState !== 'interactive') return;
      window.__server = {
        proof: document.querySelector('#live-proof')?.getAttribute('data-state'),
        counter: document.querySelector('#counter-root button'),
        hero: document.querySelector('#hero-title'),
        copyHidden: [...document.querySelectorAll('.code-copy')].every(button => button.hidden),
      };
    });
  });
});

for (const [locale, increment, hydrated] of [['', 'Increment', 'Hydrated'], ['/de', 'Increment', 'Hydriert']]) {
  test(`${url(locale, '/')}: the counter the server rendered counts once hydrated`, async ({ page }) => {
    await page.goto(url(locale, '/'));
    await page.evaluate(() => window.siteBoot);

    const proof = page.locator('#live-proof');
    await expect(proof).toHaveAttribute('data-state', 'hydrated');
    await expect(proof.locator('.proof-status')).toHaveText(hydrated);
    expect(await page.evaluate(() => window.__server.proof)).toBe('ssr');

    const button = page.locator('#counter-root button');
    await expect(button).toHaveText(increment);
    expect(await button.evaluate(node => node === window.__server.counter)).toBe(true);
    await button.click();
    await button.click();
    await expect(page.locator('#counter-root')).toContainText('Count: 2');
  });
}

test('a link to a section of the landing page scrolls to it and keeps the page', async ({ page }) => {
  await page.goto(url('', '/'));
  await page.evaluate(() => window.siteBoot);

  await page.locator('a[href$="#get-started"]').first().click();
  await expect(page).toHaveURL(/#get-started$/);
  expect(await page.evaluate(() => window.__server.hero.isConnected)).toBe(true);
  await expect(page.locator('#get-started')).toBeInViewport();
});

test('the copy buttons are hidden without the runtime and shown once it runs', async ({ page }) => {
  await page.goto(url('', '/'));
  await page.evaluate(() => window.siteBoot);

  expect(await page.evaluate(() => window.__server.copyHidden)).toBe(true);
  await expect(page.locator('.code-copy').first()).toBeVisible();
});
