import { test, expect } from '@playwright/test';

// Declared listeners and every kind of field with the browser's own events (ARCHITECTURE 16.3; browser-tests
// EventFixtures): the page once in the browser as always, and once as one that runs on a server, behind a wire that takes
// its time, and that the player shows. Both have to do the same.

const kinds = [
  ['in the browser', page => page.evaluate(() => eventFixtures.mount(document.querySelector('#root')))],
  ['on a server', page => page.evaluate(() => eventFixtures.play(document.querySelector('#root'), 60))],
];

for (const [where, mount] of kinds) test.describe(where, () => {
  test.beforeEach(async ({ page }) => {
    await page.goto('/');
    await page.waitForFunction(() => window.eventFixtures);
    // The events, to see afterwards what the browser was kept from.
    await page.evaluate(() => {
      window.happened = [];
      for (const name of ['keydown', 'click', 'submit']) window.addEventListener(name, event => { window.happened.push(event); });
    });
    await mount(page);
    await expect(page.locator('#greeting')).toHaveText('Hello ');
  });
  const log = page => expect(page.locator('#log'));
  const prevented = page => page.evaluate(() => window.happened.splice(0).map(event => event.defaultPrevented));

  test('arrow keys stay with a text field in a table, and move the table everywhere else', async ({ page }) => {
    await page.locator('#cell').press('ArrowDown');
    await log(page).toHaveText('ArrowDown');
    expect(await prevented(page)).toEqual([true]);
    await page.locator('#in-table').press('ArrowUp');
    await expect(page.locator('#in-table')).toHaveValue('6');
    await page.locator('#editable').press('ArrowDown');
    await page.locator('#cell').press('Control+ArrowDown');
    await page.locator('#cell').press('a');
    expect((await prevented(page)).every(value => value === false)).toBe(true);
    await page.locator('#no-longer-editable').press('ArrowUp');
    await page.locator('#table').press('Shift+ArrowUp');
    await log(page).toHaveText('ArrowDown, ArrowUp, ArrowUp');
  });

  test('a click goes from the inside to the outside, up to a rule that stops it', async ({ page }) => {
    await page.locator('#passes').click({ modifiers: ['Shift'] });
    await log(page).toHaveText('passes, around 0 true');
    await page.locator('#quiet').click();
    await page.locator('#stops').click();
    await log(page).toHaveText('passes, around 0 true, stops');
  });

  test('a link is the page\'s for a plain click only', async ({ page }) => {
    await page.locator('#link').click();
    await log(page).toHaveText('link, around 0 false');
    expect(new URL(page.url()).hash).toBe('');
    await page.locator('#links a').click();
    await log(page).toHaveText('link, around 0 false, to /customers');
    expect(new URL(page.url()).pathname).toBe('/');
    expect(await prevented(page)).toEqual([true, true]);
    // A modifier asks for a new tab; the test keeps the browser from opening it.
    expect(await page.evaluate(() => ['#link', '#links a'].map(selector => {
      const event = new MouseEvent('click', { bubbles: true, cancelable: true, ctrlKey: true });
      let left;
      window.addEventListener('click', event => { left = !event.defaultPrevented; event.preventDefault(); }, { once: true });
      document.querySelector(selector).dispatchEvent(event);
      return left;
    }))).toEqual([true, true]);
    await log(page).toHaveText('link, around 0 false, to /customers, around 0 false');
  });

  test('a carousel turns with the arrow keys, and a text field in it keeps them', async ({ page }) => {
    await page.locator('#in-one').press('ArrowRight');
    await page.locator('#in-one').press('Home');
    await page.locator('#slides section').press('ArrowRight');
    await log(page).toHaveText('slide 1');
    await page.locator('#slides section').press('End');
    await log(page).toHaveText('slide 1, slide 2');
  });

  test('Escape closes a menu wherever the focus is, and the window hears of a key', async ({ page }) => {
    await page.locator('body').press('Escape');
    await page.locator('#menu').click();
    await log(page).toHaveText('menu');
    await page.locator('#cell').press('Escape');
    await log(page).toHaveText('menu, no menu');
    await page.locator('#cell').press('F2');
    await log(page).toHaveText('menu, no menu, F2');
    expect((await prevented(page)).at(-1)).toBe(true);
  });

  test('the page knows what every field holds when a form is sent, also after a reset', async ({ page }) => {
    await page.locator('#send').click();
    await log(page).toHaveText('a=false b=false other=false check=false choice=x note= first=preset');
    await page.locator('#a').click();
    await page.locator('#other').click();
    await page.locator('#b').press('Space');
    await page.locator('#check').click();
    await page.locator('#choice').selectOption('z');
    await page.locator('#note').fill('two\nlines');
    await page.locator('#first').press('End');
    await page.locator('#first').pressSequentially(' and more');
    await page.locator('#first').press('Enter');
    const before = 'a=false b=false other=false check=false choice=x note= first=preset';
    const all = 'a=false b=true other=true check=true choice=z note=two lines first=preset and more';
    await log(page).toHaveText(`${before}, ${all}`);
    expect(new URL(page.url()).pathname).toBe('/');
    await page.locator('#clear').click();
    await page.locator('#send').click();
    await log(page).toHaveText(`${before}, ${all}, ${before}`);
  });

  test('what is typed while the page answers stays', async ({ page }) => {
    const name = page.locator('#name');
    await name.pressSequentially('Ada Lovelace', { delay: 15 });
    await expect(page.locator('#greeting')).toHaveText('Hello Ada Lovelace');
    await expect(name).toHaveValue('Ada Lovelace');
    await name.press('!');
    await expect(name).toHaveValue('ADA LOVELACE!');
    await expect(page.locator('#greeting')).toHaveText('Hello ADA LOVELACE!');
  });

  test('a search begins when the user stops typing', async ({ page }) => {
    const search = page.locator('#search');
    await search.pressSequentially('abc', { delay: 40 });
    await log(page).toHaveText('');
    await log(page).toHaveText('search abc');
    await search.press('d');
    await search.press('Backspace');
    await log(page).toHaveText('search abc, search abc');
  });

  test('the pointer tells where it is now and then, and where it stays', async ({ page }) => {
    const pad = await page.locator('#pad').boundingBox();
    for (let step = 0; step <= 60; step++) {
      await page.mouse.move(pad.x + 20 + step, pad.y + 10);
      await page.waitForTimeout(5);
    }
    await log(page).toHaveText(new RegExp(`at ${Math.trunc(pad.x + 80)}$`));
    const told = (await page.locator('#log').textContent()).split(', ');
    expect(told[0]).toBe(`at ${Math.trunc(pad.x + 20)}`);
    expect(told.length).toBeGreaterThan(2);
    expect(told.length).toBeLessThan(12);
  });

  test('a combo box is operated by keys and by a click', async ({ page }) => {
    const box = page.locator('#towns [role=combobox]');
    await box.press('ArrowDown');
    await expect(box).toHaveAttribute('aria-expanded', 'true');
    await box.press('Escape');
    await expect(box).toHaveAttribute('aria-expanded', 'false');
    await box.click();
    // The list finds its place on the screen in a browser's own page only, until a remote page can measure.
    const item = page.locator('.ui-combo-box__item', { hasText: 'Bonn' });
    if (where === 'on a server') await item.dispatchEvent('click'); else await item.click();
    await log(page).toHaveText('Bonn');
    await expect(box).toHaveAttribute('aria-expanded', 'false');
  });
});

test('only what a listener wants goes to the server, an event in one message', async ({ page }) => {
  await page.goto('/');
  await page.waitForFunction(() => window.eventFixtures);
  await page.evaluate(() => eventFixtures.play(document.querySelector('#root'), 0));
  await expect(page.locator('#greeting')).toHaveText('Hello ');
  await page.locator('#cell').press('a');
  await page.locator('#cell').press('Control+ArrowDown');
  await page.locator('#in-table').press('ArrowUp');
  await page.locator('#quiet').click();
  await page.locator('#passes').click();
  await page.locator('#cell').press('ArrowUp');
  await expect(page.locator('#log')).toHaveText('passes, around 0 false, ArrowUp');
  const sent = await page.evaluate(() => eventFixtures.sent().map(message => JSON.parse(message)));
  expect(sent.map(message => message[3])).toEqual(['click', 'keydown']);
  const [number, applied, fields, , details, ...path] = sent[0];
  expect([number, applied, details.slice(0, 2), path.length]).toEqual([1, 1, [0, 0], 4]);
  // The number of the field in the table was changed by the arrow key, and nobody listens to it.
  expect(fields.slice(1)).toEqual([1, '6']);
  expect(sent[1].slice(4, 5)).toEqual([['ArrowUp', 0]]);
  // Two events of one task: the first does not know what the user typed after it.
  await page.evaluate(() => {
    document.querySelector('#passes').click();
    const name = document.querySelector('#name');
    name.value = 'Ada';
    name.dispatchEvent(new Event('input', { bubbles: true }));
  });
  await expect(page.locator('#greeting')).toHaveText('Hello Ada');
  const two = await page.evaluate(() => eventFixtures.sent().slice(2).map(message => JSON.parse(message)));
  expect(two.map(message => [message[2].slice(1), message[3]])).toEqual([[[], 'click'], [[1, 'Ada'], 'input']]);
});

test.describe('over a slow wire', () => {
  const log = page => expect(page.locator('#log'));
  const messages = page => page.evaluate(() => eventFixtures.sent().filter(message => message.includes('"')).map(message => JSON.parse(message)));
  const mount = async (page, delay) => {
    await page.goto('/');
    await page.waitForFunction(() => window.eventFixtures);
    await page.evaluate(delay => eventFixtures.play(document.querySelector('#root'), delay), delay);
    await expect(page.locator('#greeting')).toHaveText('Hello ');
  };

  test('typing takes a message for each answer, and nothing is lost', async ({ page }) => {
    await mount(page, 150);
    const name = page.locator('#name');
    await name.pressSequentially('the quick brown fox jumps', { delay: 30 });
    await expect(name).toHaveValue('the quick brown fox jumps');
    await expect(page.locator('#greeting')).toHaveText('Hello the quick brown fox jumps');
    const sent = (await messages(page)).filter(message => message[3] === 'input');
    // 25 letters in 750 ms or a little more, and an answer takes 300 ms.
    expect(sent.length).toBeGreaterThan(1);
    expect(sent.length).toBeLessThan(13);
    expect(sent.at(-1)[2].at(-1)).toBe('the quick brown fox jumps');
  });

  test('what waits goes before the next click', async ({ page }) => {
    await mount(page, 60);
    await page.locator('#search').pressSequentially('abc');
    await page.locator('#passes').click();
    await log(page).toHaveText('search abc, passes, around 0 false');
    await page.locator('#search').press('End');
    await page.keyboard.press('d');
    await page.keyboard.press('Enter');
    await log(page).toHaveText('search abc, passes, around 0 false, search abcd, enter abcd');
  });

  test('a click shows that it was heard, and one at a time counts once', async ({ page }) => {
    await mount(page, 400);
    const [pay, passes] = [page.locator('#pay'), page.locator('#passes')];
    await pay.click();
    await pay.click();
    await passes.click();
    await expect(pay).toHaveAttribute('data-remote-waiting', '');
    await expect(passes).toHaveAttribute('data-remote-waiting', '');
    await expect(page.locator('#root')).toHaveAttribute('aria-busy', 'true');
    await log(page).toHaveText('pay, passes, around 0 false');
    for (const gone of [pay, passes]) await expect(gone).not.toHaveAttribute('data-remote-waiting');
    await expect(page.locator('#root')).not.toHaveAttribute('aria-busy');
    await pay.click();
    await log(page).toHaveText('pay, passes, around 0 false, pay');
  });

  test('a fast answer shows nothing', async ({ page }) => {
    await mount(page, 5);
    await page.evaluate(() => {
      window.marks = 0;
      new MutationObserver(all => { window.marks += all.length; }).observe(document.querySelector('#root'),
        { subtree: true, attributes: true, attributeFilter: ['data-remote-waiting', 'aria-busy'] });
    });
    await page.locator('#pay').click();
    await log(page).toHaveText('pay');
    await page.waitForTimeout(200);
    expect(await page.evaluate(() => window.marks)).toBe(0);
  });

  test('another connection goes on where the one before broke', async ({ page }) => {
    await mount(page, 100);
    const name = page.locator('#name');
    await page.locator('#passes').click();   // on its way when the connection breaks
    await page.waitForFunction(() => eventFixtures.sent().some(message => message.includes('click')));
    await page.evaluate(() => { eventFixtures.happensThere('there'); eventFixtures.cut(); });
    await name.click();
    await name.pressSequentially('Ada');
    await page.locator('#pay').click();      // the user does not know yet
    await page.evaluate(() => { eventFixtures.happensThere('meanwhile'); eventFixtures.suspend(); });
    await page.locator('#pay').click();
    await page.locator('#passes').click();   // and now does
    await name.press('End');
    await page.keyboard.type(' L');
    await name.evaluate(field => field.setSelectionRange(1, 2));
    await page.waitForTimeout(250);
    await log(page).toHaveText('');
    await page.evaluate(() => eventFixtures.join());
    await log(page).toHaveText('there, meanwhile, passes, around 0 false, pay');
    await expect(page.locator('#greeting')).toHaveText('Hello Ada L');
    await expect(name).toHaveValue('Ada L');
    await expect(name).toBeFocused();
    expect(await name.evaluate(field => [field.selectionStart, field.selectionEnd])).toEqual([1, 2]);
    await page.locator('#passes').click();
    await log(page).toHaveText('there, meanwhile, passes, around 0 false, pay, passes, around 0 false');
    const numbers = (await messages(page)).map(message => message[0]);
    expect([...new Set(numbers)]).toEqual([...new Set(numbers)].sort((a, b) => a - b));
    expect(numbers.length).toBeGreaterThan(new Set(numbers).size); // the first click went twice
  });

  test('a page that changes by itself is confirmed now and then', async ({ page }) => {
    await mount(page, 0);
    await page.evaluate(async () => {
      for (let step = 0; step < 60; step++) {
        eventFixtures.happensThere('something of some length ' + step);
        await new Promise(resolve => setTimeout(resolve, 5));
      }
    });
    await log(page).toHaveText(/ 59$/);
    const said = await page.evaluate(() => eventFixtures.sent().map(message => JSON.parse(message)));
    expect(said.every(message => message.length === 1)).toBe(true);
    expect(said.length).toBeGreaterThan(2);
    expect(said.length).toBeLessThan(20);
  });

  test('an input method is not interrupted', async ({ page }) => {
    await mount(page, 0);
    // A composition as the browsers report it: the last input before its end, or after it.
    const compose = (after, text) => page.evaluate(([after, text]) => {
      const name = document.querySelector('#name');
      const type = (value, isComposing) => { name.value = value; name.dispatchEvent(new InputEvent('input', { bubbles: true, isComposing })); };
      name.dispatchEvent(new CompositionEvent('compositionstart', { bubbles: true }));
      type('k', true);
      type('か', true);
      return new Promise(resolve => setTimeout(() => {
        const before = document.querySelector('#greeting').textContent;
        if (!after) type(text, true);
        name.dispatchEvent(new CompositionEvent('compositionend', { bubbles: true }));
        if (after) type(text, false);
        resolve(before);
      }, 200));
    }, [after, text]);
    expect(await compose(false, '蚊')).toBe('Hello ');
    await expect(page.locator('#greeting')).toHaveText('Hello 蚊');
    expect(await compose(true, '花')).toBe('Hello 蚊');
    await expect(page.locator('#greeting')).toHaveText('Hello 花');
  });
});
