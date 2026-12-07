import { createServer } from 'node:http';
import { readFile } from 'node:fs/promises';

// 1.1.7's test server for its core fixture, without the editor's routes. The application is the Scala.js module that
// `sbt --server "browser-testsJS/fastLinkJS"` (or fullLinkJS) links into target/browser-tests.
const output = new URL('../../target/browser-tests/', import.meta.url);
// Fail loudly if the actual Scala.js test application has not been linked.
await readFile(new URL('main.js', output));
// The same module renders the sample's page here, on Node.js: the slice of UI2.
const { sampleServer, demoServer } = await import(new URL('main.js', output));
const html = `<!doctype html><html><body><div id="root"></div><script type="module">
import { coreFixtures, moveFixtures, tier1, routerFixtures, statementFixtures, formFixtures } from '/main.js';
window.fixtures = coreFixtures;
window.moveFixtures = moveFixtures;
window.tier1 = tier1;
window.routerFixtures = routerFixtures;
window.statementFixtures = statementFixtures;
window.formFixtures = formFixtures;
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
const server = createServer(async (req, res) => {
  const path = new URL(req.url, 'http://127.0.0.1').pathname;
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
