import { test, expect } from '@playwright/test';

// A statement claims the server's nodes of its range while it composes (browser-tests StatementFixtures). What it mounts
// later, while the hydration is still open, is inserted before its end anchor, as 1.1.7's mount point inserted after
// its initial composition; the session still checks, when it completes, that every server node was claimed.

test.beforeEach(async ({ page }) => {
  await page.addInitScript(() => {
    window.textNode = (root, text) => {
      const walker = document.createTreeWalker(root, NodeFilter.SHOW_TEXT);
      for (let node = walker.nextNode(); node; node = walker.nextNode()) if (node.data === text) return node;
      return null;
    };
  });
  await page.goto('/');
  await page.waitForFunction(() => window.statementFixtures);
});

test('a condition and a list that change before the hydration completes insert their new content', async ({ page }) => {
  expect(await page.evaluate(() => {
    const root = document.querySelector('#root');
    statementFixtures.serve(root, true, 'a,b');
    const on = textNode(root, 'an'), a = textNode(root, '[a]');
    statementFixtures.hydrate(root, true, 'a,b');
    const claimed = textNode(root, 'an') === on && textNode(root, '[a]') === a;
    statementFixtures.flip(false);
    statementFixtures.add('c');
    statementFixtures.flip(true);
    let error = null;
    try { statementFixtures.complete(); } catch (e) { error = String(e); }
    return { claimed, error, text: root.textContent, replaced: !on.isConnected, rowKept: a.isConnected };
  })).toEqual({ claimed: true, error: null, text: 'an[a][b][c]', replaced: true, rowKept: true });
});

test('a server node no statement claimed still fails the hydration when it completes', async ({ page }) => {
  expect(await page.evaluate(() => {
    const root = document.querySelector('#root');
    statementFixtures.serve(root, true, 'a,b,c');
    statementFixtures.hydrate(root, true, 'a,b');
    statementFixtures.add('d');
    try { statementFixtures.complete(); return 'completed'; } catch (e) { return String(e); }
  })).toContain('Server-rendered nodes were not claimed by the client component tree.');
});
