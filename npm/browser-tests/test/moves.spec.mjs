import { test, expect } from '@playwright/test';

// The moves 2.0 adds to 1.1.7's suite (browser-tests MoveFixtures): a row of a list moves as one step of the list's
// change, a keyed reorder moves its rows in one go. Both keep the row's nodes, its focus and the selection inside it.

test.beforeEach(async ({ page }) => {
  await page.goto('/');
  await page.waitForFunction(() => window.moveFixtures);
});

const words = ['alpha', 'beta', 'gamma', 'delta', 'epsilon', 'zeta', 'eta', 'theta'];

test('a list move keeps the row, its focus and a backward selection inside it', async ({ page }) => {
  expect(await page.evaluate(words => {
    moveFixtures.mountList(document.querySelector('#root'), words.slice(0, 4));
    const row = document.querySelector('#gamma'), text = row.firstChild;
    row.focus();
    getSelection().setBaseAndExtent(text, 4, text, 1);
    moveFixtures.move(2, 0);
    const selection = getSelection();
    return {
      order: moveFixtures.order().join(' '), rows: [...document.querySelectorAll('li')].map(li => li.id).join(' '),
      same: document.querySelector('#gamma') === row && row.firstChild === text,
      focus: document.activeElement === row,
      selection: [selection.anchorNode === text, selection.anchorOffset, selection.focusNode === text, selection.focusOffset],
    };
  }, words)).toEqual({ order: 'gamma alpha beta delta', rows: 'gamma alpha beta delta', same: true, focus: true,
    selection: [true, 4, true, 1] });
});

test('a keyed reorder keeps every row, the focus and the selection inside a moved row', async ({ page }) => {
  expect(await page.evaluate(words => {
    moveFixtures.mountKeyed(document.querySelector('#root'), words);
    const before = [...document.querySelectorAll('li')];
    const row = document.querySelector('#zeta'), text = row.firstChild;
    row.focus();
    getSelection().setBaseAndExtent(text, 3, text, 1);
    moveFixtures.reorder([...words].reverse());
    const selection = getSelection();
    const after = [...document.querySelectorAll('li')];
    return {
      rows: after.map(li => li.id).join(' '), same: after.every(li => before.includes(li)),
      focus: document.activeElement === row,
      selection: [selection.anchorNode === text, selection.anchorOffset, selection.focusNode === text, selection.focusOffset],
    };
  }, words)).toEqual({ rows: [...words].reverse().join(' '), same: true, focus: true, selection: [true, 3, true, 1] });
});

// A move finds the selection empty and remembers that until its script run ends; a selection made later, in a run of
// its own, is read again and kept.
test('a selection made after a run that found none is kept by the next move', async ({ page }) => {
  expect(await page.evaluate(async words => {
    moveFixtures.mountList(document.querySelector('#root'), words.slice(0, 4));
    const empty = getSelection().rangeCount;
    moveFixtures.move(3, 0);
    await new Promise(resolve => setTimeout(resolve, 0));
    const row = document.querySelector('#beta'), text = row.firstChild;
    getSelection().setBaseAndExtent(text, 1, text, 3);
    moveFixtures.move(2, 0);
    const selection = getSelection();
    return {
      empty, order: moveFixtures.order().join(' '),
      selection: [selection.anchorNode === text, selection.anchorOffset, selection.focusNode === text, selection.focusOffset],
    };
  }, words)).toEqual({ empty: 0, order: 'beta delta alpha gamma', selection: [true, 1, true, 3] });
});
