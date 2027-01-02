import { createServer } from 'node:http';
import { readFile } from 'node:fs/promises';

// 1.1.7's test server for its core fixture, without the editor's routes. The application is the Scala.js module that
// `sbt --server "browser-testsJS/fastLinkJS"` (or fullLinkJS) links into target/browser-tests.
const output = new URL('../../target/browser-tests/', import.meta.url);
// Fail loudly if the actual Scala.js test application has not been linked.
await readFile(new URL('main.js', output));
// The same module renders the sample's page here, on Node.js: the slice of UI2.
const { sampleServer, demoServer, taskServer, chartFixtures } = await import(new URL('main.js', output));
const html = `<!doctype html><html><body><div id="root"></div><script type="module">
import { coreFixtures, moveFixtures, tier1, routerFixtures, statementFixtures, formFixtures, listFixtures, eventFixtures, controlFixtures, islandFixtures, svgFixtures } from '/main.js';
window.fixtures = coreFixtures;
window.moveFixtures = moveFixtures;
window.tier1 = tier1;
window.routerFixtures = routerFixtures;
window.statementFixtures = statementFixtures;
window.formFixtures = formFixtures;
window.listFixtures = listFixtures;
window.eventFixtures = eventFixtures;
window.controlFixtures = controlFixtures;
window.islandFixtures = islandFixtures;
window.svgFixtures = svgFixtures;
</script></body></html>`;
// The server's markup, then the hydration with a mutation observer on the content: hydration must create and remove no
// node; what it changed is kept for the test to read.
const samplePage = content => `<!doctype html><html><head><meta charset="utf-8"><title>Tasks</title></head><body><div id="root">${content}</div><script type="module">
import { sampleClient } from '/main.js';
const root = document.querySelector('#root');
window.serverMarkup = root.innerHTML;
const observer = new MutationObserver(() => {});
observer.observe(root, { subtree: true, childList: true, characterData: true, attributes: true });
window.sampleClient = sampleClient;
sampleClient.hydrate(root).then(() => {
  window.mutations = observer.takeRecords().map(record => ({ type: record.type, target: record.target.nodeName,
    added: record.addedNodes.length, removed: record.removedNodes.length, attribute: record.attributeName }));
  observer.disconnect();
}, error => { window.hydrationError = String(error); });
</script></body></html>`;
// The demo is a whole document, `<html>` included, so its boot script is a head entry the server registered: a module
// script runs once the document is parsed, starts observing the document and hydrates it.
const demoBoot = `import { demoClient } from '/main.js';
window.serverMarkup = document.documentElement.outerHTML;
const observer = new MutationObserver(() => {});
observer.observe(document.documentElement, { subtree: true, childList: true, characterData: true, attributes: true });
window.demoClient = demoClient;
demoClient.boot().then(() => {
  window.mutations = observer.takeRecords().map(record => ({ type: record.type, target: record.target.nodeName,
    added: record.addedNodes.length, removed: record.removedNodes.length, attribute: record.attributeName }));
  observer.disconnect();
}, error => { window.hydrationError = String(error); });
`;
// UI5: the sample's REST resource, per user (the cookie `user`), in memory. A user whose name starts with `slow` waits
// before the list is answered, so that two renders interleave.
const origin = 'http://127.0.0.1:4187';
const stores = new Map();
const userOf = req => /(?:^|;\s*)user=([^;]+)/.exec(req.headers.cookie ?? '')?.[1] ?? 'anonymous';
const storeOf = user => {
  if (!stores.has(user)) stores.set(user, { next: 3, tasks: [
    { id: '1', title: `Plan for ${user}`, done: true }, { id: '2', title: `Write for ${user}`, done: false }] });
  return stores.get(user);
};
const readBody = async req => { let body = ''; for await (const chunk of req) body += chunk; return body; };
const json = (res, status, value) => {
  res.writeHead(status, { 'Content-Type': 'application/json' });
  res.end(JSON.stringify(value));
};
async function tasksApi(req, res, path) {
  const user = userOf(req);
  const store = storeOf(user);
  const id = path.split('/')[3];
  if (req.method === 'GET' && !id) {
    if (user.startsWith('slow')) await new Promise(resolve => setTimeout(resolve, 150));
    return json(res, 200, store.tasks);
  }
  if (req.method === 'POST' && !id) {
    const task = JSON.parse(await readBody(req));
    const created = { id: String(store.next++), title: task.title, done: !!task.done };
    store.tasks.push(created);
    return json(res, 200, created);
  }
  const index = store.tasks.findIndex(task => task.id === id);
  if (index < 0) return json(res, 404, { title: 'Not Found', status: 404 });
  if (req.method === 'PUT') {
    const task = JSON.parse(await readBody(req));
    store.tasks[index] = { id, title: task.title, done: !!task.done };
    return json(res, 200, store.tasks[index]);
  }
  if (req.method === 'DELETE') {
    store.tasks.splice(index, 1);
    res.writeHead(204).end();
    return;
  }
  res.writeHead(405).end();
}
// The data page: the server's markup, then the hydration under a mutation observer, as the sample's.
const taskPage = content => `<!doctype html><html><head><meta charset="utf-8"><title>Tasks</title></head><body><div id="root">${content}</div><script type="module">
import { taskClient } from '/main.js';
const root = document.querySelector('#root');
window.serverMarkup = root.innerHTML;
const observer = new MutationObserver(() => {});
observer.observe(root, { subtree: true, childList: true, characterData: true, attributes: true });
window.taskClient = taskClient;
taskClient.hydrate(root).then(() => {
  window.mutations = observer.takeRecords().map(record => ({ type: record.type, target: record.target.nodeName,
    added: record.addedNodes.length, removed: record.removedNodes.length, attribute: record.attributeName }));
  observer.disconnect();
}, error => { window.hydrationError = String(error); });
</script></body></html>`;
// A chart with its stylesheet, which is the site's (UI9). `?serve` has the server's markup; the test hydrates it. `?csp`
// has a policy that allows no style in the markup, so that only a script can set one.
const chartPage = content => `<!doctype html><html lang="en"><head><meta charset="utf-8"><title>Chart</title>
<link rel="stylesheet" href="/Chart.css"></head><body><div id="root">${content}</div><script type="module" src="/chart-boot.js"></script></body></html>`;
const chartBoot = `import { chartFixtures } from '/main.js'; window.chartFixtures = chartFixtures;`;
const chartStyles = new URL('../../site/src/main/webapp/src/app/Chart.css', import.meta.url);
const server = createServer(async (req, res) => {
  const path = new URL(req.url, 'http://127.0.0.1').pathname;
  if (path === '/tasks') {
    // UI5: the data page rendered for the request's user; its call comes back here through the JAX-RS client.
    res.setHeader('Content-Type', 'text/html; charset=utf-8');
    res.end(taskPage(await taskServer.render(origin, req.headers.cookie ?? '')));
    return;
  }
  if (path === '/api/tasks' || path.startsWith('/api/tasks/')) {
    await tasksApi(req, res, path);
    return;
  }
  if (path === '/demo') {
    res.setHeader('Content-Type', 'text/html; charset=utf-8');
    res.end(await demoServer.render());
    return;
  }
  if (path === '/demo-boot.js') {
    res.setHeader('Content-Type', 'text/javascript');
    res.end(demoBoot);
    return;
  }
  if (path === '/sample') {
    res.setHeader('Content-Type', 'text/html; charset=utf-8');
    res.end(samplePage(sampleServer.render()));
    return;
  }
  if (path === '/submit' && req.method === 'POST') {
    let body = '';
    for await (const chunk of req) body += chunk;
    res.setHeader('Content-Type', 'text/plain; charset=utf-8');
    res.end(body);
    return;
  }
  if (path === '/chart') {
    const query = new URL(req.url, 'http://127.0.0.1').searchParams;
    res.setHeader('Content-Type', 'text/html; charset=utf-8');
    if (query.has('csp')) res.setHeader('Content-Security-Policy', "default-src 'self'; style-src 'self'");
    res.end(chartPage(query.has('serve') ? chartFixtures.html(query.get('serve')) : ''));
    return;
  }
  if (path === '/chart-boot.js') {
    res.setHeader('Content-Type', 'text/javascript');
    res.end(chartBoot);
    return;
  }
  if (path === '/Chart.css') {
    res.setHeader('Content-Type', 'text/css; charset=utf-8');
    res.end(await readFile(chartStyles));
    return;
  }
  if (path === '/') {
    res.setHeader('Content-Type', 'text/html; charset=utf-8');
    res.end(html);
    return;
  }
  if (!/^\/[A-Za-z0-9_.-]+\.js$/.test(path)) {
    res.writeHead(404).end();
    return;
  }
  try {
    res.setHeader('Content-Type', 'text/javascript');
    res.end(await readFile(new URL(path.slice(1), output)));
  } catch { res.writeHead(404).end(); }
});
server.listen(4187, '127.0.0.1');
