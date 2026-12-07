import { test, expect } from '@playwright/test';

// The slice of UI2 (ARCHITECTURE 22.1, 18.5): the sample's task board, rendered by the server on Node.js, hydrated in
// the browser without creating or removing a node, equal to a client render, and then updated through its view model.

test.beforeEach(async ({ page }) => {
  await page.goto('/sample');
  await page.waitForFunction(() => window.mutations || window.hydrationError);
});

test('the server render hydrates without creating or removing a node and equals a client render', async ({ page }) => {
  const result = await page.evaluate(() => {
    const root = document.querySelector('#root');
    const probe = document.createElement('div');
    sampleClient.render(probe);
    return {
      error: window.hydrationError ?? null,
      structural: window.mutations.filter(record => record.type === 'childList'),
      attributes: window.mutations.filter(record => record.type === 'attributes'),
      sameAsServer: root.innerHTML === window.serverMarkup,
      sameAsClient: root.innerHTML === probe.innerHTML,
      model: sampleClient.model(),
    };
  });
  expect(result).toEqual({
    error: null, structural: [], attributes: [], sameAsServer: true, sameAsClient: true,
    model: ['Write the plan (done)', 'Port the browser', 'Hydrate the sample'],
  });
});

test('the hydrated page updates: live validation, add, done and remove', async ({ page }) => {
  const add = page.getByRole('button', { name: 'Add' });
  await expect(page.locator('.open')).toHaveText('2 open');
  await expect(page.locator('.messages li')).toHaveText(['must not be blank']);
  await expect(add).toBeDisabled();

  await page.locator('textarea[name=title]').fill('Ship UI2');
  await expect(page.locator('.messages li')).toHaveCount(0);
  await expect(add).toBeEnabled();
  await add.click();
  await expect(page.locator('.tasks li span')).toHaveText(['Write the plan', 'Port the browser', 'Hydrate the sample', 'Ship UI2']);
  await expect(page.locator('.open')).toHaveText('3 open');
  await expect(page.locator('textarea[name=title]')).toHaveValue('');
  await expect(add).toBeDisabled();
  expect(await page.evaluate(() => sampleClient.draft())).toBe('');

  const port = page.locator('.tasks li', { hasText: 'Port the browser' });
  await port.getByRole('button', { name: 'Done' }).click();
  await expect(port).toHaveClass('done');
  await expect(port.getByRole('button', { name: 'Reopen' })).toBeVisible();
  await expect(page.locator('.open')).toHaveText('2 open');

  await page.locator('.tasks li', { hasText: 'Write the plan' }).getByRole('button', { name: 'Remove' }).click();
  await expect(page.locator('.tasks li span')).toHaveText(['Port the browser', 'Hydrate the sample', 'Ship UI2']);
  expect(await page.evaluate(() => sampleClient.model()))
    .toEqual(['Port the browser (done)', 'Hydrate the sample', 'Ship UI2']);
});
