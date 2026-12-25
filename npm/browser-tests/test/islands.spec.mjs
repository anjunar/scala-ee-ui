import { test, expect } from '@playwright/test';

// Islands (ARCHITECTURE 16.8; browser-tests IslandFixtures): elements that a program of their own fills.

const mount = page => page.evaluate(() => islandFixtures.mount(document.querySelector('#root')));

// Somebody else's element: it has a value, and says so when the user is done.
const defineRange = () => customElements.define('test-range', class extends HTMLElement {
  #value = '0';
  get value() { return this.#value; }
  set value(value) { this.#value = value || '0'; }
  connectedCallback() {
    this.tabIndex = 0;
    this.addEventListener('keydown', event => { if (event.key === 'ArrowUp') this.#value = String(Number(this.#value) + 1); });
    this.addEventListener('blur', () => this.dispatchEvent(new Event('change', { bubbles: true })));
  }
});

const open = async page => {
  await page.goto('/');
  await page.waitForFunction(() => window.islandFixtures);
};
const said = page => expect(page.locator('#said'));
const editor = page => page.locator('#note [contenteditable]');
const held = page => expect.poll(() => page.evaluate(() => islandFixtures.held()));

test.describe('in the browser', () => {
  test.beforeEach(async ({ page }) => {
    await open(page);
    await page.evaluate(() => islandFixtures.define());
    await page.evaluate(defineRange);
    await mount(page);
    await expect(editor(page)).toHaveText('Hello');
  });

  test('an island has its properties, and they follow the page', async ({ page }) => {
    await expect(page.locator('#note i')).toHaveText('calm');
    await page.evaluate(() => islandFixtures.setTone('merry'));
    await expect(page.locator('#note i')).toHaveText('merry');
    await page.evaluate(() => islandFixtures.setNote('Another'));
    await expect(editor(page)).toHaveText('Another');
    await page.evaluate(() => islandFixtures.setEditable(false));
    await expect(editor(page)).toHaveCount(1);
    await expect(page.locator('#note [contenteditable=false]')).toHaveCount(1);
  });

  test('what the user enters is written down in a pause, and not with every key', async ({ page }) => {
    await editor(page).press('End');
    await page.keyboard.type(', this is a longer text', { delay: 20 });
    expect(await page.evaluate(() => islandFixtures.writes())).toBe(0);
    await held(page).toBe('Hello, this is a longer text');
    expect(await page.evaluate(() => [islandFixtures.writes(), islandFixtures.isDirty()])).toEqual([1, true]);
    // The page has it from there, and nothing comes back over it.
    await page.keyboard.type('!');
    await held(page).toBe('Hello, this is a longer text!');
    await expect(editor(page)).toHaveText('Hello, this is a longer text!');
  });

  test('a click has what was entered just before', async ({ page }) => {
    await editor(page).press('End');
    await page.keyboard.type(' you');
    await page.getByRole('button', { name: 'Save' }).click();
    await said(page).toHaveText('in, out, saved Hello you');
  });

  test('the focus is the island\'s, whatever is in it', async ({ page }) => {
    await page.evaluate(() => islandFixtures.focusNote());
    await expect(editor(page)).toBeFocused();
    await said(page).toHaveText('in');
    await page.locator('#note input').focus();
    await page.keyboard.type('nobody hears of this');
    await page.locator('#range').focus();
    await said(page).toHaveText('in, out');
    await held(page).toBe('Hello');
    expect(await page.evaluate(() => [islandFixtures.writes(), islandFixtures.isDirty()])).toEqual([0, false]);
  });

  test('an island tells what the page listens to', async ({ page }) => {
    await editor(page).press('F4');
    await said(page).toHaveText('in, shouted HELLO');
  });

  test('an element of somebody else\'s is a field as well', async ({ page }) => {
    await page.locator('#range').press('ArrowUp');
    await page.locator('#range').press('ArrowUp');
    await editor(page).click();
    await said(page).toContainText('range 2');
  });

  test('an island that goes comes back as the page has it', async ({ page }) => {
    await editor(page).press('End');
    await page.keyboard.type('!');
    await held(page).toBe('Hello!');
    await page.evaluate(() => islandFixtures.show(false));
    await expect(page.locator('#note')).toHaveCount(0);
    await expect.poll(() => page.evaluate(() => islandFixtures.ended())).toBe(1);
    await page.evaluate(() => islandFixtures.show(true));
    await expect(editor(page)).toHaveText('Hello');
  });

  test('an island that is moved stays what it is', async ({ page }) => {
    await editor(page).press('End');
    await page.keyboard.type(' you');
    const same = await page.evaluate(async () => {
      const note = document.querySelector('#note'), inner = note.firstChild;
      note.parentNode.append(note);
      await new Promise(done => setTimeout(done, 20));
      const stayed = note.firstChild === inner && note.value === 'Hello you';
      note.querySelector('input').value = 'open';
      // And one that is taken out for longer has what it had.
      const parent = note.parentNode;
      note.remove();
      await new Promise(done => setTimeout(done, 20));
      const empty = note.firstChild === null;
      parent.append(note);
      await new Promise(done => setTimeout(done, 20));
      return [stayed, empty, note.value, note.firstChild.textContent, note.tone, note.querySelector('input').value];
    });
    expect(same).toEqual([true, true, 'Hello you', 'Hello you', 'calm', 'open']);
  });
});

test('a program that comes late finds everything', async ({ page }) => {
  await open(page);
  await mount(page);
  await expect(page.locator('#note')).toHaveCount(1);
  await page.evaluate(() => islandFixtures.setNote('Later'));
  await expect.poll(() => page.evaluate(() => document.querySelector('#note').value)).toBe('Later');
  await page.evaluate(() => { islandFixtures.define(); islandFixtures.define(); });
  await expect(editor(page)).toHaveText('Later');
  await expect(page.locator('#note i')).toHaveText('calm');
});

test('an island is filled when the style sheets of the document are there', async ({ page }) => {
  await open(page);
  let answer;
  await page.route('**/slow.css', async route => {
    await new Promise(done => { answer = done; });
    await route.fulfill({ contentType: 'text/css', body: '#note { width: 321px; display: block }' });
  });
  await page.evaluate(() => {
    document.head.insertAdjacentHTML('beforeend', '<link rel="stylesheet" href="/slow.css"><link rel="stylesheet" href="/none.css">');
    islandFixtures.define();
    islandFixtures.mount(document.querySelector('#root'));
  });
  await expect(page.locator('#note')).toHaveCount(1);
  await page.waitForTimeout(200);
  await expect(editor(page)).toHaveCount(0);
  await page.evaluate(() => islandFixtures.focusNote());
  answer();
  await expect(editor(page)).toHaveText('Hello');
  await expect(editor(page)).toBeFocused();
  expect(await page.evaluate(() => document.querySelector('#note').offsetWidth)).toBe(321);
});

test('a page that a server has rendered is taken over, also where the island was faster', async ({ page }) => {
  await open(page);
  await page.evaluate(async () => {
    const root = document.querySelector('#root');
    root.innerHTML = islandFixtures.serve();
    window.note = root.querySelector('#note');
    islandFixtures.define();
    await islandFixtures.hydrate(root);
  });
  await expect(editor(page)).toHaveText('Hello');
  expect(await page.evaluate(() => window.note === document.querySelector('#note'))).toBe(true);
  await editor(page).press('End');
  await page.keyboard.type('!');
  await held(page).toBe('Hello!');
});
