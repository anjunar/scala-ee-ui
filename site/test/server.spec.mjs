import { test, expect } from '@playwright/test';
import { readFile } from 'node:fs/promises';
import { resolve } from 'node:path';

import { starterFiles } from '../tools/starter-files.mjs';
import { projectRoot } from '../tools/site-config.mjs';
import { basePath, file117, locales, read117, routes, unexpectedDifferences, url } from './site.mjs';

// What the server sends, for every route in every locale: the page, and its markup against 1.1.7's (B-UI3).

for (const locale of locales) {
  for (const route of routes) {
    const path = url(locale, route);

    test(`${path} is rendered by the server`, async ({ request }) => {
      const response = await request.get(path);
      expect(response.status()).toBe(200);
      const html = await response.text();
      expect(html).toContain(`lang="${locale === '/de' ? 'de' : 'en'}"`);
      expect(html).toContain('<!--ui:RoutedComponent:start-->');
      expect(html).toContain(`<link data-ui-head="link:canonical" rel="canonical"`);
    });

    const name = file117(locale, route);
    if (name) {
      test(`${path} has 1.1.7's markup (B-UI3)`, async ({ request }) => {
        const html = await (await request.get(path)).text();
        expect(unexpectedDifferences(route, html, await read117(name))).toEqual([]);
      });
    }
  }
}

test('an unknown path answers 404 with the not-found page', async ({ request }) => {
  const response = await request.get(`${basePath}/nope`);
  expect(response.status()).toBe(404);
  expect(await response.text()).toContain('Page not found');
});

test('the landing page offers the starter, and every download is the file the page shows', async ({ request }) => {
  const html = await (await request.get(`${basePath}/`)).text();
  const links = [...html.matchAll(/<a[^>]*href="(starters\/[^"]+)"[^>]*download="([^"]+)"/g)].map(([, href, file]) => ({ href, file }));
  expect(links.map(link => link.file)).toEqual(Object.keys(starterFiles));
  for (const { href, file } of links) {
    const response = await request.get(`${basePath}/${href}`);
    expect(response.status(), href).toBe(200);
    const expected = (await readFile(resolve(projectRoot, 'starter', starterFiles[file]), 'utf8')).replace(/\r\n/g, '\n');
    expect(await response.text(), href).toBe(expected);
  }
});
