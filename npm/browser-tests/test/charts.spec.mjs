import { test, expect } from '@playwright/test';

// The cartesian chart (browser-tests ChartFixtures) with the site's Chart.css. The chart writes parts of its width and
// height and knows no size, so what is asked here is the browser's layout: whether a text stands at its line, and what a
// pointer, a key and a screen reader find.

const open = async (page, query = '') => {
  await page.goto('/chart' + query);
  await page.waitForFunction(() => window.chartFixtures);
};
const mount = (page, kind, style = '') => page.evaluate(([kind, style]) => {
  const root = document.querySelector('#root');
  root.style.cssText = style;
  chartFixtures.mount(root, kind);
  if (style) document.querySelector('.ui-chart').style.height = '100%';
}, [kind, style]);
const tooltips = page => page.evaluate(() => [...document.querySelectorAll('.ui-chart-slot')]
  .filter(slot => getComputedStyle(slot, '::after').display === 'block').map(slot => slot.dataset.tip));
const focused = page => page.evaluate(() => document.activeElement.ariaLabel);
const firstTip = 'Jan\nRevenue 82\nPlan 90';

/** How far the texts of the axes and the bars are from where their values are, in pixels; the largest distance. */
const distances = page => page.evaluate(() => {
  const plot = document.querySelector('.ui-chart-plot').getBoundingClientRect();
  const middle = box => ({ x: (box.left + box.right) / 2, y: (box.top + box.bottom) / 2 });
  const boxes = selector => [...document.querySelectorAll(selector)].map(element => element.getBoundingClientRect());
  const worst = values => Math.max(...values.map(Math.abs));
  const ticks = [...document.querySelectorAll('.ui-chart-axis--y .ui-chart-tick')];
  const values = ticks.map(tick => Number(tick.textContent));
  const [high, low] = [values[0], values.at(-1)];
  const band = plot.width / document.querySelectorAll('.ui-chart-slot').length;
  const revenue = [82, 95, 120, 110, 134, 151, 146, 128, 160, 172, 158, 190];
  const line = document.querySelector('.ui-chart-line-path').getBoundingClientRect();
  return {
    y: worst(ticks.map((tick, i) => middle(tick.getBoundingClientRect()).y - (plot.top + (high - values[i]) / (high - low) * plot.height))),
    x: worst(boxes('.ui-chart-axis--x .ui-chart-tick').map((box, i) => middle(box).x - (plot.left + (i + .5) * band))),
    bars: worst(boxes('.ui-chart-bars .ui-chart-bar').map((box, i) => middle(box).x - (plot.left + (i + .5) * band))),
    tops: worst(boxes('.ui-chart-bars .ui-chart-bar').map((box, i) => box.top - (plot.top + (1 - revenue[i] / 200) * plot.height))),
    bottoms: worst(boxes('.ui-chart-bars .ui-chart-bar').map(box => box.bottom - plot.bottom)),
    slots: worst(boxes('.ui-chart-slot').map((box, i) => box.left - (plot.left + i * band))),
    // The line's box is that of its path, without the width of the line, in Firefox with it.
    line: worst([middle(line).x - (plot.left + plot.width / 2)]),
  };
});

for (const [width, height] of [[300, 220], [640, 340], [1100, 260]]) {
  test(`texts stand at their lines and bars in their bands at ${width} by ${height}`, async ({ page }) => {
    await page.setViewportSize({ width: 1200, height: 800 });
    await open(page);
    await mount(page, 'months', `width:${width}px;height:${height}px`);
    for (const [name, distance] of Object.entries(await distances(page))) expect.soft(distance, name).toBeLessThanOrEqual(.5);
    // The chart is as large as it was told to be: the drawing takes what the texts leave.
    const box = await page.locator('.ui-chart').boundingBox();
    expect([Math.round(box.width), Math.round(box.height)]).toEqual([width, height]);
  });
}

test('the ticks of a line stand at their values, and the outer ones in the chart', async ({ page }) => {
  await open(page);
  await mount(page, 'numbers', 'width:600px;height:300px');
  const found = await page.evaluate(() => {
    const plot = document.querySelector('.ui-chart-plot').getBoundingClientRect();
    return [...document.querySelectorAll('.ui-chart-axis--x .ui-chart-tick')].map(tick => {
      const box = tick.getBoundingClientRect();
      return { text: tick.textContent, at: ((box.left + box.right) / 2 - plot.left) / plot.width * 20, left: box.left - plot.left, right: box.right - plot.right };
    });
  });
  expect(found.map(tick => tick.text)).toEqual(['0', '5', '10', '15', '20']);
  for (const tick of found.slice(1, -1)) expect(tick.at).toBeCloseTo(Number(tick.text), 1);
  expect(Math.abs(found[0].left)).toBeLessThanOrEqual(.5);
  expect(Math.abs(found.at(-1).right)).toBeLessThanOrEqual(.5);
});

test('a tooltip opens over a place and at the focus, without a script', async ({ browser, baseURL }) => {
  const context = await browser.newContext({ baseURL, javaScriptEnabled: false });
  const page = await context.newPage();
  await page.goto('/chart?serve=months');
  const slots = page.locator('.ui-chart-slot');
  expect(await tooltips(page)).toEqual([]);
  await slots.nth(8).hover();
  expect(await tooltips(page)).toEqual(['Sep\nRevenue 160\nPlan 160']);
  await page.mouse.move(1, 1);
  expect(await tooltips(page)).toEqual([]);
  await page.keyboard.press('Tab');
  expect(await tooltips(page)).toEqual([firstTip]);
  await context.close();
});

test('the tooltips at the sides open in the chart', async ({ page }) => {
  await open(page);
  await mount(page, 'months', 'width:320px;height:220px');
  const sides = await page.evaluate(() => [...document.querySelectorAll('.ui-chart-slot')].map(slot => {
    // The box of a pseudo-element has no API: an element of the same style in its place has one.
    const style = getComputedStyle(slot, '::after');
    const copy = document.createElement('div');
    for (const name of ['position', 'left', 'right', 'transform', 'white-space', 'margin', 'padding', 'font-size', 'width']) copy.style.setProperty(name, style.getPropertyValue(name));
    copy.style.width = 'max-content';
    copy.style.left = slot.classList.contains('ui-chart-slot--end') ? 'auto' : slot.classList.contains('ui-chart-slot--start') ? '0' : '50%';
    copy.style.right = slot.classList.contains('ui-chart-slot--end') ? '0' : 'auto';
    copy.style.transform = slot.className === 'ui-chart-slot' ? 'translateX(-50%)' : 'none';
    copy.textContent = slot.dataset.tip;
    slot.append(copy);
    const box = copy.getBoundingClientRect(), chart = document.querySelector('.ui-chart').getBoundingClientRect();
    copy.remove();
    return box.left >= chart.left && box.right <= chart.right;
  }));
  expect(sides).toEqual(sides.map(() => true));
});

test('a tap opens a tooltip, and one elsewhere closes it', async ({ browser, baseURL }) => {
  const context = await browser.newContext({ baseURL, hasTouch: true });
  const page = await context.newPage();
  await open(page);
  await mount(page, 'months', 'width:600px;height:300px');
  await page.locator('.ui-chart-slot').nth(2).tap();
  expect(await tooltips(page)).toEqual(['Mar\nRevenue 120\nPlan 110']);
  await page.locator('.ui-chart-slot').nth(5).tap();
  expect(await tooltips(page)).toEqual(['Jun\nRevenue 151\nPlan 140']);
  // On another control: WebKit leaves the focus where it is when a text is tapped, and a touch screen shows the tooltip at
  // the focus too, for a browser that knows no `:hover` there.
  await page.evaluate(() => document.body.insertAdjacentHTML('beforeend', '<button id="beside">Beside the chart</button>'));
  await page.locator('#beside').tap();
  expect(await tooltips(page)).toEqual([]);
  await context.close();
});

test('the arrow keys, Home and End move the focus, and the tab key stops once', async ({ page }) => {
  await open(page);
  await mount(page, 'months');
  await page.keyboard.press('Tab');
  expect(await focused(page)).toBe('Jan: Revenue 82, Plan 90');
  await page.keyboard.press('ArrowRight');
  await page.keyboard.press('ArrowRight');
  expect(await focused(page)).toBe('Mar: Revenue 120, Plan 110');
  expect(await tooltips(page)).toEqual(['Mar\nRevenue 120\nPlan 110']);
  await page.keyboard.press('ArrowLeft');
  expect(await focused(page)).toBe('Feb: Revenue 95, Plan 100');
  await page.keyboard.press('End');
  expect(await focused(page)).toBe('Dec: Revenue 190, Plan 180');
  await page.keyboard.press('ArrowRight');
  expect(await focused(page)).toBe('Dec: Revenue 190, Plan 180');
  await page.keyboard.press('Home');
  expect(await focused(page)).toBe('Jan: Revenue 82, Plan 90');
  expect(await page.locator('.ui-chart-slot[tabindex="0"]').count()).toBe(1);
});

test('a click, Enter and the space bar pick a place', async ({ page }) => {
  await open(page);
  await mount(page, 'pick');
  const picked = () => page.evaluate(() => chartFixtures.picked());
  await page.locator('.ui-chart-slot').nth(3).click();
  expect(await picked()).toBe('3 Apr 110');
  await page.keyboard.press('ArrowRight');
  await page.keyboard.press('Enter');
  expect(await picked()).toBe('4 May 134');
  await page.keyboard.press('ArrowRight');
  await page.keyboard.press(' ');
  expect(await picked()).toBe('5 Jun 151');
  expect(await page.evaluate(() => scrollY)).toBe(0);
});

for (const kind of ['months', 'days', 'numbers', 'losses', 'pick']) {
  test(`a server's chart is claimed as it is, and the browser's own is the same: ${kind}`, async ({ page }) => {
    await open(page, `?serve=${kind}`);
    const found = await page.evaluate(kind => {
      const root = document.querySelector('#root');
      const served = root.cloneNode(true);
      const before = [...root.querySelectorAll('*')];
      const observer = new MutationObserver(() => {});
      observer.observe(root, { subtree: true, childList: true, attributes: true, characterData: true, attributeOldValue: true });
      chartFixtures.hydrate(root, kind);
      // What is not as it was: an element's classes are written again when it is claimed, and so are its styles, which a
      // policy may have refused in the markup.
      const changes = observer.takeRecords().filter((record, i, all) => record.type !== 'attributes' ||
        all.find(first => first.target === record.target && first.attributeName === record.attributeName).oldValue !== record.target.getAttribute(record.attributeName)).length;
      const after = [...root.querySelectorAll('*')];
      const hydrated = root.isEqualNode(served);
      chartFixtures.dispose();
      root.innerHTML = '';
      chartFixtures.mount(root, kind);
      // The browser writes a style's text in its own way.
      served.querySelectorAll('[style]').forEach(element => { element.style.cssText = element.style.cssText; });
      return { changes, same: before.length === after.length && before.every((node, i) => node === after[i]), hydrated, 
        own: root.querySelector('figure').isEqualNode(served.querySelector('figure')) };
    }, kind);
    expect(found).toEqual({ changes: 0, same: true, hydrated: true, own: true });
  });
}

test('under a policy without inline styles the layout is right once the page lives', async ({ page }) => {
  await open(page, '?serve=months&csp');
  await page.evaluate(() => chartFixtures.hydrate(document.querySelector('#root'), 'months'));
  for (const [name, distance] of Object.entries(await distances(page))) expect.soft(distance, name).toBeLessThanOrEqual(.5);
});

test('a narrow chart leaves out every second text of its x axis, then more', async ({ page }) => {
  await open(page);
  await mount(page, 'months', 'width:700px;height:300px');
  // WebKit may answer with the styles of before until the page is drawn again.
  const shows = async (width, texts) => {
    await page.evaluate(width => { document.querySelector('#root').style.width = `${width}px`; }, width);
    await expect.poll(() => page.evaluate(() => [...document.querySelectorAll('.ui-chart-axis--x .ui-chart-tick')]
      .filter(tick => getComputedStyle(tick).visibility === 'visible').map(tick => tick.textContent).join(' '))).toBe(texts);
  };
  await shows(700, 'Jan Feb Mar Apr May Jun Jul Aug Sep Oct Nov Dec');
  await shows(330, 'Jan Mar May Jul Sep Nov');
  await shows(180, 'Jan May Sep');
  await shows(110, 'Jan Sep');
});

test('a screen reader finds a figure with its name and what each place shows', async ({ page }) => {
  await open(page);
  await mount(page, 'months');
  const tree = await page.locator('#root').ariaSnapshot();
  expect(tree).toContain('- figure "Revenue and plan by month"');
  expect(tree).toContain('Revenue, Plan. From Jan to Dec, between 0 and 200.');
  expect(tree.match(/- 'img "/g)).toHaveLength(12);
  expect(tree).toContain(`- 'img "Sep: Revenue 160, Plan 160"'`);
  await expect(page.getByRole('figure', { name: 'Revenue and plan by month' })).toBeVisible();
});

test('a chart follows its rows: what is there stays, and what is new is drawn', async ({ page }) => {
  await open(page);
  await mount(page, 'months');
  const found = await page.evaluate(() => {
    const bars = () => [...document.querySelectorAll('.ui-chart-bars .ui-chart-bar')];
    const slots = () => [...document.querySelectorAll('.ui-chart-slot')];
    const [bar, slot] = [bars()[1], slots()[1]];
    const changes = new MutationObserver(() => {});
    changes.observe(document.querySelector('#root'), { subtree: true, childList: true, attributes: true, characterData: true });
    chartFixtures.revenue(1, 100);
    const value = changes.takeRecords().map(record => `${record.target.localName} ${record.attributeName}`).sort();
    chartFixtures.removeFirst();
    chartFixtures.add('Jan 27', 99, 88);
    return { value, kept: bars()[0] === bar && slots()[0] === slot, height: bar.getAttribute('height'), tip: slot.dataset.tip,
      stop: slot.tabIndex, kind: bars().at(-1).constructor.name, label: slots().at(-1).ariaLabel,
      texts: [...document.querySelectorAll('.ui-chart-axis--x .ui-chart-tick')].map(tick => tick.textContent).join(' ') };
  });
  expect(found).toEqual({
    value: ['div aria-label', 'div data-tip', 'rect height', 'rect y'], kept: true, height: '50%', tip: 'Feb\nRevenue 100\nPlan 100', stop: 0,
    kind: 'SVGRectElement', label: 'Jan 27: Revenue 99, Plan 88', texts: 'Feb Mar Apr May Jun Jul Aug Sep Oct Nov Dec Jan 27',
  });
});

test('a bar moves to its new value, and a hidden series leaves the others their colours', async ({ page }) => {
  await open(page);
  await mount(page, 'months');
  const moving = await page.evaluate(async () => {
    const frame = () => new Promise(done => requestAnimationFrame(() => requestAnimationFrame(done)));
    await frame();
    chartFixtures.revenue(0, 180);
    await frame();
    return document.querySelector('.ui-chart-bars .ui-chart-bar').getAnimations().map(animation => animation.transitionProperty).sort();
  });
  expect(moving).toEqual(['height', 'y']);
  const colour = () => page.evaluate(() => getComputedStyle(document.querySelector('.ui-chart-line')).color);
  expect(await colour()).toBe('rgb(213, 94, 0)');
  await page.evaluate(() => chartFixtures.showRevenue(false));
  await expect(page.locator('.ui-chart-bars')).toHaveCount(0);
  await expect(page.locator('.ui-chart-legend-item')).toHaveText(['Plan']);
  expect(await colour()).toBe('rgb(213, 94, 0)');
  // The design's colour comes before the palette's.
  await page.evaluate(() => document.documentElement.style.setProperty('--color-chart-2', 'rgb(1, 2, 3)'));
  expect(await colour()).toBe('rgb(1, 2, 3)');
});
