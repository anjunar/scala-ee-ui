import { test, expect } from '@playwright/test';

// 1.1.7's two tests of hydrating form controls (InputSpec; browser-tests FormFixtures). 1.x asked a hydrating test
// cursor for an input and a text area it made up; here the server's markup is rendered by the string backend and put
// into the page, the test edits the server's controls as a user would before the script ran, and the form hydrates the
// server's nodes. An edit made before hydration wins over the model and reaches it; a control the user did not touch
// takes the model's value.

test.beforeEach(async ({ page }) => {
  await page.goto('/');
  await page.waitForFunction(() => window.formFixtures);
});

test('a hydrating form keeps an edit made before hydration and pushes it to the model', async ({ page }) => {
  expect(await page.evaluate(async () => {
    const root = document.querySelector('#root');
    formFixtures.serve(root, 'Ada', 'First line');
    const input = root.querySelector('input');
    const area = root.querySelector('textarea');
    input.value = 'Ada Lovelace';
    area.value = 'First line, edited';
    await formFixtures.hydrate(root, 'Ada', 'First line');
    const kept = root.querySelector('input') === input && root.querySelector('textarea') === area;
    const result = { kept, input: input.value, area: area.value, state: { ...formFixtures.state() } };
    formFixtures.dispose();
    return result;
  })).toEqual({
    kept: true, input: 'Ada Lovelace', area: 'First line, edited',
    state: {
      text: 'Ada Lovelace', textDirty: true, area: 'First line, edited', areaDirty: true,
      modelName: 'Ada Lovelace', modelNotes: 'First line, edited',
    },
  });
});

test('a hydrating form takes the model value for a control the user did not touch', async ({ page }) => {
  expect(await page.evaluate(async () => {
    const root = document.querySelector('#root');
    formFixtures.serve(root, 'Ada', 'First line');
    const input = root.querySelector('input');
    const area = root.querySelector('textarea');
    await formFixtures.hydrate(root, 'Grace', 'Updated');
    const kept = root.querySelector('input') === input && root.querySelector('textarea') === area;
    const result = { kept, input: input.value, area: area.value, state: { ...formFixtures.state() } };
    formFixtures.dispose();
    return result;
  })).toEqual({
    kept: true, input: 'Grace', area: 'Updated',
    state: {
      text: 'Grace', textDirty: false, area: 'Updated', areaDirty: false,
      modelName: 'Grace', modelNotes: 'Updated',
    },
  });
});
