import { test, expect } from '@playwright/test';

// 1.1.7's AsyncHydrationSpec of the router (browser-tests RouterFixtures). 1.x asked a test cursor whether the router
// claimed or adopted the server's range of a route; here a real hydration answers it in the DOM. The server's markup is
// rendered by the string backend and put into the page, the router hydrates it, and the test reads which server nodes
// stayed and whether hydration inserted or removed any. Every route is asynchronous: while its loader runs, the router
// adopts the server's render and replaces it once the loader delivers; a load that fails only in the browser keeps it.

test.beforeEach(async ({ page }) => {
  await page.addInitScript(() => {
    // The server's text node that reads `text`.
    window.textNode = (root, text) => {
      const walker = document.createTreeWalker(root, NodeFilter.SHOW_TEXT);
      for (let node = walker.nextNode(); node; node = walker.nextNode()) if (node.data === text) return node;
      return null;
    };
    // Watches `root`; the function it returns stops and says how many nodes were inserted or removed and how many
    // texts were changed.
    window.watch = root => {
      const observer = new MutationObserver(() => {});
      observer.observe(root, { subtree: true, childList: true, characterData: true });
      return () => {
        const records = observer.takeRecords();
        observer.disconnect();
        return {
          nodes: records.filter(record => record.type === 'childList').length,
          texts: records.filter(record => record.type === 'characterData').length,
        };
      };
    };
  });
  await page.goto('/');
  await page.waitForFunction(() => window.routerFixtures);
});

const untouched = { nodes: 0, texts: 0 };

test('a pending route adopts the server render and replaces it once its loader delivers', async ({ page }) => {
  expect(await page.evaluate(async () => {
    const root = document.querySelector('#root');
    routerFixtures.serve(root, 'server', false);
    const server = textNode(root, 'server');
    const stop = watch(root);
    routerFixtures.hydrate(root, 'pending', 'server', false);
    const adopted = {
      kept: textNode(root, 'server') === server, changes: stop(),
      loading: routerFixtures.loading(), log: [...routerFixtures.log()],
    };
    routerFixtures.resolve('geladen');
    await routerFixtures.complete();
    return {
      adopted, text: root.textContent, replaced: !server.isConnected,
      loading: routerFixtures.loading(), log: [...routerFixtures.log()],
    };
  })).toEqual({
    adopted: { kept: true, changes: untouched, loading: true, log: ['load'] },
    text: 'geladen', replaced: true, loading: false, log: ['load', 'resolved: geladen'],
  });
});

test('a resolved route claims the server render and reports its page at once', async ({ page }) => {
  expect(await page.evaluate(async () => {
    const root = document.querySelector('#root');
    routerFixtures.serve(root, 'sofort', false);
    const server = textNode(root, 'sofort');
    const stop = watch(root);
    routerFixtures.hydrate(root, 'resolved', 'sofort', false);
    const atOnce = { loading: routerFixtures.loading(), log: [...routerFixtures.log()] };
    await routerFixtures.complete();
    return { atOnce, kept: textNode(root, 'sofort') === server && server.isConnected, changes: stop() };
  })).toEqual({ atOnce: { loading: false, log: ['load', 'resolved: sofort'] }, kept: true, changes: untouched });
});

for (const [name, client] of [['later', 'pending'], ['at once', 'failed']]) {
  test(`a load that fails in the browser ${name} keeps the server render`, async ({ page }) => {
    expect(await page.evaluate(async client => {
      const root = document.querySelector('#root');
      routerFixtures.serve(root, 'server', false);
      const server = textNode(root, 'server');
      const stop = watch(root);
      routerFixtures.hydrate(root, client, 'server', false);
      if (client === 'pending') routerFixtures.fail('Laden fehlgeschlagen');
      await routerFixtures.complete();
      return {
        kept: textNode(root, 'server') === server && server.isConnected, changes: stop(),
        text: root.textContent, loading: routerFixtures.loading(),
      };
    }, client)).toEqual({ kept: true, changes: untouched, text: 'server', loading: false });
  });
}

test('a nested route claims its resolved parent and adopts its pending child', async ({ page }) => {
  expect(await page.evaluate(async () => {
    const root = document.querySelector('#root');
    routerFixtures.serve(root, 'server child', true);
    const parent = textNode(root, 'parent'), child = textNode(root, 'server child');
    const stop = watch(root);
    routerFixtures.hydrate(root, 'pending', 'server child', true);
    const hydrated = {
      parent: textNode(root, 'parent') === parent, child: textNode(root, 'server child') === child,
      changes: stop(), loading: routerFixtures.loading(),
    };
    routerFixtures.resolve('child');
    await routerFixtures.complete();
    return {
      hydrated, text: root.textContent, parentKept: parent.isConnected, childReplaced: !child.isConnected,
      loading: routerFixtures.loading(),
    };
  })).toEqual({
    hydrated: { parent: true, child: true, changes: untouched, loading: true },
    text: 'parentchild', parentKept: true, childReplaced: true, loading: false,
  });
});

test('a page that is left gives way to the one it was opened from, as that was', async ({ page }) => {
  const root = page.locator('#root');
  const at = () => page.evaluate(() => location.pathname + location.search);
  await page.evaluate(() => {
    history.replaceState(null, '', '/list?q=ada');
    routerFixtures.open(document.querySelector('#root'), '/list?q=ada');
    routerFixtures.go('/item?id=1');
  });
  await expect(root).toHaveText('/item as /item?id=1');
  const length = await page.evaluate(() => history.length);
  // Twice, before the browser has gone.
  await page.evaluate(() => { routerFixtures.leave('/list'); routerFixtures.leave('/list'); });
  await expect(root).toHaveText('/list as /list?q=ada');
  expect(await at()).toBe('/list?q=ada');
  await page.evaluate(() => history.forward());
  await expect(root).toHaveText('/item as /item?id=1');
  expect(await page.evaluate(() => history.length)).toBe(length);
  // From elsewhere, or for another search than it was: its entry becomes that page.
  await page.evaluate(() => routerFixtures.leave('/list?q=bob'));
  await expect(root).toHaveText('/list as /list?q=bob');
  expect(await page.evaluate(() => history.length)).toBe(length);
  await page.evaluate(() => history.back());
  await expect(root).toHaveText('/list as /list?q=ada');
});

for (const [name, localeInPath, prefix] of [['no language', false, ''], ['the language', true, '/de']]) {
  test(`the browser shows addresses with ${name} after a click, back and forward`, async ({ page }) => {
    const shown = page.locator('#root div div');
    const at = () => page.evaluate(() => location.pathname + location.search);
    await page.evaluate(localeInPath => {
      history.replaceState(null, '', '/list?q=ada');
      routerFixtures.openInGerman(document.querySelector('#root'), '/list?q=ada', localeInPath);
    }, localeInPath);
    await expect(shown).toHaveText(`/list as ${prefix}/list?q=ada`);
    expect(await at()).toBe('/list?q=ada');
    const link = page.getByRole('link', { name: 'to /item' });
    await expect(link).toHaveAttribute('href', `${prefix}/item`);
    await link.click();
    await expect(shown).toHaveText(`/item as ${prefix}/item`);
    expect(await at()).toBe(`${prefix}/item`);
    await page.evaluate(() => history.back());
    await expect(shown).toHaveText(`/list as ${prefix}/list?q=ada`);
    // The entry is as the browser was opened with.
    expect(await at()).toBe('/list?q=ada');
    await page.evaluate(() => history.forward());
    await expect(shown).toHaveText(`/item as ${prefix}/item`);
    expect(await at()).toBe(`${prefix}/item`);
  });
}
