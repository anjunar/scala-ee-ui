import { test, expect } from '@playwright/test';

import { harmless, locales, recordMutations, routes, settling, unexpectedMutations, url } from './site.mjs';

// Every route in every locale hydrates the server's page: the boot resolves, nothing is reported on the console, and
// no node is created or removed but the empty texts and what `settling` allows that route, with its reason.

for (const locale of locales) {
  for (const route of routes) {
    const path = url(locale, route);
    const allowed = settling[route];

    test(`${path} hydrates without a structural change${allowed ? ` but where ${allowed.why}` : ''}`, async ({ page }) => {
      const messages = [];
      page.on('console', message => { if (!harmless(message)) messages.push(`${message.type()}: ${message.text()}`); });
      page.on('pageerror', error => messages.push(`pageerror: ${error.message}`));
      await page.addInitScript(recordMutations, allowed?.within ?? null);

      await page.goto(path);

      expect(await page.evaluate(unexpectedMutations)).toEqual([]);
      expect(messages).toEqual([]);
    });
  }
}

test('the landing page keeps the server\'s rows and cells of its table and adds the rows the window shows', async ({ page }) => {
  await page.addInitScript(() => {
    document.addEventListener('readystatechange', () => {
      if (document.readyState !== 'interactive') return;
      window.__serverRows = [...document.querySelectorAll('.ui-table-row-slot')];
      window.__serverCells = [...document.querySelectorAll('.ui-table-row-slot .ui-table-cell')];
    });
  });
  await page.goto(url('', '/'));
  const table = await page.evaluate(async () => {
    await window.siteBoot;
    const kept = nodes => nodes.filter(node => node.isConnected).length;
    return {
      rows: window.__serverRows.length, keptRows: kept(window.__serverRows),
      cells: window.__serverCells.length, keptCells: kept(window.__serverCells),
      now: document.querySelectorAll('.ui-table-row-slot').length,
    };
  });
  expect(table.rows).toBeGreaterThan(0);
  expect(table.keptRows).toBe(table.rows);
  // A column's cells were made twice when the table mounted inside the router's batch (UI8, TableColumn.cellMaking).
  expect(table.keptCells).toBe(table.cells);
  expect(table.now).toBeGreaterThanOrEqual(table.rows);
});
