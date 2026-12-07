import { test, expect } from '@playwright/test';

// The demo page of UI2's slice (ARCHITECTURE 22.1, MS4): a whole document with its head, control flow and content that
// arrives late. The server renders it once that content is there; the browser hydrates the document itself, waits for
// the same content, and creates or removes no node doing so. Then the page runs.

test.beforeEach(async ({ page }) => {
  await page.goto('/demo');
  await page.waitForFunction(() => window.mutations || window.hydrationError);
});

test('the document hydrates without creating or removing a node, head included', async ({ page }) => {
  const result = await page.evaluate(async () => {
    const probe = document.createElement('div');
    await demoClient.renderPage(probe);
    return {
      error: window.hydrationError ?? null,
      structural: window.mutations.filter(record => record.type === 'childList'),
      attributes: window.mutations.filter(record => record.type === 'attributes'),
      sameAsServer: document.documentElement.outerHTML === window.serverMarkup,
      sameAsClient: document.body.innerHTML === probe.innerHTML,
      head: [...document.head.children].map(node => node.getAttribute('data-ui-head')),
      title: document.title,
      lang: document.documentElement.lang,
    };
  });
  expect(result).toEqual({
    error: null, structural: [], attributes: [], sameAsServer: true, sameAsClient: true,
    head: ['meta:charset', 'title', 'meta:name=description', 'script:boot'],
    title: 'Scala EE UI demo',
    lang: 'en',
  });
});

test('the hydrated control flow runs: counter, branches and list', async ({ page }) => {
  await expect(page.locator('.value')).toHaveText('Current value: 0');
  await expect(page.locator('.parity')).toHaveText('even');
  await expect(page.locator('.milestone')).toHaveCount(0);

  const increment = page.getByRole('button', { name: 'Increment' });
  await increment.click();
  await expect(page.locator('.value')).toHaveText('Current value: 1');
  await expect(page.locator('.parity')).toHaveText('odd');
  await increment.click();
  await increment.click();
  await expect(page.locator('.parity')).toHaveText('odd');
  await expect(page.locator('.milestone')).toHaveText('Three or more');
  await page.getByRole('button', { name: 'Reset' }).click();
  await expect(page.locator('.value')).toHaveText('Current value: 0');
  await expect(page.locator('.parity')).toHaveText('even');
  await expect(page.locator('.milestone')).toHaveCount(0);

  await page.getByRole('button', { name: 'Add module' }).click();
  await expect(page.locator('.modules li')).toHaveText(['Kernel', 'Browser', 'Module 3']);
  await page.getByRole('button', { name: 'Remove first' }).click();
  await page.getByRole('button', { name: 'Remove first' }).click();
  await expect(page.locator('.modules li')).toHaveText(['Module 3']);
});

test('the late content is hydrated and runs too', async ({ page }) => {
  await expect(page.locator('.loaded')).toHaveText('3 releases');
  await expect(page.locator('.releases li')).toHaveText(['1.1.7', '2.0.0-M1', '2.0.0-M2']);
  await expect(page.locator('.details')).toHaveCount(0);

  await page.getByRole('button', { name: 'Show details' }).click();
  await expect(page.locator('.details')).toHaveText('Latest: 2.0.0-M2');
  await page.getByRole('button', { name: 'Hide details' }).click();
  await expect(page.locator('.details')).toHaveCount(0);
  await expect(page.getByRole('button', { name: 'Show details' })).toBeVisible();
});
