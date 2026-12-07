import { test, expect } from '@playwright/test';

// UI5's exit (ARCHITECTURE 22.1): the sample's data page, whose services are beans. The server renders it for the
// request's user, calling its own REST resource through the JAX-RS client with the user's cookie (the render's request
// filter); the browser hydrates it, calling again through the client and creating no node; Add, Done and Remove go
// through the client to the server. Each test has users of its own, since the server keeps the tasks per user.

const userFor = testInfo => `${testInfo.project.name}-${testInfo.title.replace(/\W+/g, '-')}-${Date.now()}`;

async function open(page, user) {
  await page.context().addCookies([{ name: 'user', value: user, url: 'http://127.0.0.1:4187' }]);
  await page.goto('/tasks');
  await page.waitForFunction(() => window.mutations || window.hydrationError);
}

test('the server renders the user\'s tasks, and the browser hydrates them without creating or removing a node', async ({ page }, testInfo) => {
  const user = userFor(testInfo);
  await open(page, user);
  const result = await page.evaluate(() => ({
    error: window.hydrationError ?? null,
    structural: window.mutations.filter(record => record.type === 'childList'),
    sameAsServer: document.querySelector('#root').innerHTML === window.serverMarkup,
    model: taskClient.model(),
  }));
  expect(result).toEqual({
    error: null, structural: [], sameAsServer: true,
    model: [`1 Plan for ${user} (done)`, `2 Write for ${user}`],
  });
  await expect(page.locator('.tasks li span')).toHaveText([`Plan for ${user}`, `Write for ${user}`]);
  await expect(page.locator('.open')).toHaveText('1 open');
});

test('add, done and remove go through the client to the server', async ({ page }, testInfo) => {
  const user = userFor(testInfo);
  await open(page, user);
  const server = () => page.evaluate(() => fetch('/api/tasks').then(response => response.json()));

  await page.locator('textarea[name=title]').fill('Ship UI5');
  await page.getByRole('button', { name: 'Add' }).click();
  await expect(page.locator('.tasks li span')).toHaveText([`Plan for ${user}`, `Write for ${user}`, 'Ship UI5']);
  await expect(page.locator('textarea[name=title]')).toHaveValue('');
  expect(await page.evaluate(() => taskClient.model())).toContain('3 Ship UI5');

  const write = page.locator('.tasks li', { hasText: `Write for ${user}` });
  await write.getByRole('button', { name: 'Done' }).click();
  await expect(write).toHaveClass('done');
  await expect(page.locator('.open')).toHaveText('1 open');
  await expect.poll(server).toContainEqual({ id: '2', title: `Write for ${user}`, done: true });

  await page.locator('.tasks li', { hasText: `Plan for ${user}` }).getByRole('button', { name: 'Remove' }).click();
  await expect(page.locator('.tasks li span')).toHaveText([`Write for ${user}`, 'Ship UI5']);
  await expect.poll(server).toEqual([
    { id: '2', title: `Write for ${user}`, done: true },
    { id: '3', title: 'Ship UI5', done: false },
  ]);

  // A reload renders the server's state, for the same user.
  await page.goto('/tasks');
  await page.waitForFunction(() => window.mutations || window.hydrationError);
  await expect(page.locator('.tasks li span')).toHaveText([`Write for ${user}`, 'Ship UI5']);
});

test('interleaved server renders each call with their own request', async ({ request }, testInfo) => {
  const base = userFor(testInfo);
  // The slow user's list is answered after the fast user's render has started and finished.
  const users = [`slow-${base}`, `fast-${base}`, `slow-2-${base}`, `fast-2-${base}`];
  const pages = await Promise.all(users.map(user =>
    request.get('/tasks', { headers: { cookie: `user=${user}` } }).then(response => response.text())));
  pages.forEach((html, index) => {
    const titles = [...html.matchAll(/<span>(.*?)<\/span>/g)].map(match => match[1]);
    expect(titles).toEqual([`Plan for ${users[index]}`, `Write for ${users[index]}`]);
  });
});
