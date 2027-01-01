import { test, expect } from '@playwright/test';

// SVG's elements as components (browser-tests SvgFixtures): a node that is made in the browser has to be made in SVG's
// namespace, or it is an unknown element of HTML and draws nothing. The parser does it by itself for a server's markup.

test.beforeEach(async ({ page }) => {
  await page.goto('/');
  await page.waitForFunction(() => window.svgFixtures);
});

const kinds = page => page.evaluate(() => [...document.querySelectorAll('#root *')].map(element => element.constructor.name));

test('a drawing made in the browser is made of SVG elements, a later child too', async ({ page }) => {
  await page.evaluate(() => svgFixtures.mount(document.querySelector('#root')));
  expect(await kinds(page)).toEqual(['HTMLDivElement', 'SVGSVGElement', 'SVGGElement', 'SVGRectElement']);
  await page.evaluate(() => svgFixtures.showMore(true));
  expect(await kinds(page)).toEqual(['HTMLDivElement', 'SVGSVGElement', 'SVGGElement', 'SVGRectElement', 'SVGPathElement']);
  // viewBox keeps its capital: it scales the drawing, and the rectangle is as wide as half of it.
  expect(await page.evaluate(() => document.querySelector('#root svg').viewBox.baseVal.width)).toBe(10);
});

test('a style is set at an element of SVG, read and removed', async ({ page }) => {
  await page.evaluate(() => svgFixtures.mount(document.querySelector('#root')));
  const fill = () => page.evaluate(() => getComputedStyle(document.querySelector('#root rect')).fill);
  await page.evaluate(() => svgFixtures.style('fill', 'rgb(1, 2, 3)'));
  expect(await fill()).toBe('rgb(1, 2, 3)');
  expect(await page.evaluate(() => svgFixtures.styleOf('fill'))).toBe('rgb(1, 2, 3)');
  await page.evaluate(() => svgFixtures.unstyle('fill'));
  expect(await fill()).toBe('rgb(0, 0, 0)');
  expect(await page.evaluate(() => svgFixtures.styleOf('fill'))).toBe('');
});

test("a server's drawing is claimed as it is", async ({ page }) => {
  expect(await page.evaluate(() => {
    const root = document.querySelector('#root');
    svgFixtures.serve(root);
    const before = [...root.querySelectorAll('*')];
    const observer = new MutationObserver(() => {});
    observer.observe(root, { subtree: true, childList: true, attributes: true, characterData: true });
    svgFixtures.hydrate(root);
    const changes = observer.takeRecords().length;
    const after = [...root.querySelectorAll('*')];
    svgFixtures.showMore(true);
    return { changes, same: before.length === after.length && before.every((node, i) => node === after[i]),
      later: root.querySelector('path').constructor.name };
  })).toEqual({ changes: 0, same: true, later: 'SVGPathElement' });
});
