import { test, expect } from '@playwright/test';

// Controls that move the browser's focus, and the editors in a table's cells (browser-tests ControlFixtures).

test.beforeEach(async ({ page }) => {
  await page.goto('/');
  await page.waitForFunction(() => window.controlFixtures);
});

const focused = page => page.evaluate(() => {
  const active = document.activeElement;
  return active.getAttribute('data-date') ?? active.getAttribute('aria-label') ?? active.className;
});

// Playwright's two clicks are two single ones to a Firefox that it drives over BiDi.
const twice = async target => {
  if (test.info().project.name !== 'firefox') return target.dblclick();
  await target.click();
  await target.dispatchEvent('dblclick', { detail: 2 });
};

test('the keys of a calendar take the focus into the next month', async ({ page }) => {
  await page.evaluate(() => controlFixtures.calendar(document.querySelector('#root'), '2026-12-31'));
  await page.locator('[data-date="2026-12-31"]').focus();
  await page.keyboard.press('ArrowRight');
  expect(await focused(page)).toBe('2027-01-01');
  await page.keyboard.press('PageDown');
  expect(await focused(page)).toBe('2027-02-01');
  await page.keyboard.press('ArrowLeft');
  expect(await focused(page)).toBe('2027-01-31');
  await expect(page.locator('[data-date][tabindex="0"]')).toHaveAttribute('data-date', '2027-01-31');
});

test('the menu of a table\'s columns has the focus while it is open', async ({ page }) => {
  await page.evaluate(() => controlFixtures.table(document.querySelector('#root')));
  const trigger = page.locator('.ui-table-column-menu-button');
  await trigger.click();
  expect(await focused(page)).toBe('Name');
  await page.keyboard.press('ArrowUp');
  expect(await focused(page)).toBe('Age');
  await page.keyboard.press('Enter');
  await expect(page.locator('[role=columnheader]')).toHaveCount(4);
  await page.keyboard.press('Escape');
  await expect(page.locator('[role=menu]')).toHaveCount(0);
  await expect(trigger).toBeFocused();
  await page.keyboard.press('ArrowUp');
  expect(await focused(page)).toBe('Age');
  await page.locator('[role=gridcell]').first().click();
  await expect(page.locator('[role=menu]')).toHaveCount(0);
});

test('the cells of a table are edited in place', async ({ page }) => {
  await page.evaluate(() => controlFixtures.table(document.querySelector('#root')));
  const cell = (row, column) => page.locator('[role=row]:not(:has([role=columnheader]))').nth(row).locator('[role=gridcell]').nth(column);
  const row = index => page.evaluate(index => controlFixtures.row(index), index);

  await twice(cell(0, 0));
  await expect(page.locator('.ui-table-text-field-cell__editor')).toBeFocused();
  await page.keyboard.type('Grace');                          // over what was selected
  await page.keyboard.press('Enter');
  expect(await row(0)).toBe('Grace false author Backlog 42');
  await expect(page.locator('.ui-table-view')).toBeFocused();
  await page.keyboard.press('F2');
  await page.keyboard.type('Hedy');
  await page.keyboard.press('Escape');
  expect(await row(0)).toBe('Grace false author Backlog 42');

  await cell(0, 1).locator('input').click();
  expect(await row(0)).toBe('Grace true author Backlog 42');
  await cell(0, 1).locator('input').focus();                  // which a click does not do in WebKit
  await page.keyboard.press('Enter');
  expect(await row(0)).toBe('Grace false author Backlog 42');

  await twice(cell(0, 2));
  await expect(page.locator('select')).toBeFocused();
  await page.locator('select').selectOption('1');
  expect(await row(0)).toBe('Grace false editor Backlog 42');
  await expect(page.locator('.ui-table-view')).toBeFocused();

  await twice(cell(1, 3));
  await expect(page.locator('.ui-combo-box')).toBeFocused();
  await page.locator('.ui-combo-box__item', { hasText: 'Archive' }).click();
  expect(await row(1)).toBe('Bea false author Archive 42');
  await expect(page.locator('.ui-combo-box')).toHaveCount(0);

  await twice(cell(1, 4));
  await page.keyboard.type('old');
  await page.keyboard.press('Enter');
  await expect(page.locator('.ui-table-text-field-cell__editor')).toHaveAttribute('aria-invalid', 'true');
  await page.keyboard.press('ControlOrMeta+a');
  await page.keyboard.type('43');
  await page.keyboard.press('Shift+Tab');
  expect(await row(1)).toBe('Bea false author Archive 43');
  await expect(page.locator('.ui-table-view')).toBeFocused();
});
