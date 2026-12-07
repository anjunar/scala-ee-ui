// U0 in real browsers: B-U2a and B-U2b (programs/Programs.scala), B-U5 (browser-<label>/FormBench.scala), and the
// demo's hydration: the markup after hydration for B-U3, and the time of hydration for B-UI4 (scala-ee-ui 18.x).
//
// Usage: node tools/browser.mjs <scalajs-ui copy> <label> [--browsers chromium,firefox] [--runs 3] [--markup out-dir]
//
// The harness times every call itself and forces a layout afterwards (offsetHeight), so the same harness measures any
// core: script is the call alone, "with layout" adds the style and layout work the call caused. Requests that leave
// 127.0.0.1 are aborted, so a run touches no network.
import { chromium, firefox } from '@playwright/test'
import { createServer } from 'node:http'
import { mkdir, readFile, readdir, stat, writeFile } from 'node:fs/promises'
import { dirname, extname, relative, resolve, sep } from 'node:path'
import { fileURLToPath } from 'node:url'

const here = dirname(fileURLToPath(import.meta.url))
const bench = resolve(here, '..')
const args = process.argv.slice(2)
const copy = resolve(args[0] ?? resolve(bench, '..', 'scalajs-ui-1.1.7'))
const label = args[1] ?? '117'
const option = (name, fallback) => {
  const index = args.indexOf(name)
  return index >= 0 ? args[index + 1] : fallback
}
const browsers = option('--browsers', 'chromium,firefox').split(',')
const runs = Number(option('--runs', '3'))
const markupDir = option('--markup', null)
const only = option('--only', null)?.split(',') ?? null
const wanted = name => only === null || only.includes(name)

const staticDir = resolve(copy, 'dist', 'static')
const programs = resolve(bench, 'target', `browser-${label}`)
const hydrateEntry = resolve(bench, 'target', 'hydrate', 'entry.js')
const uiCss = resolve(copy, 'npm', 'scalajs-ui')

const types = {
  '.html': 'text/html; charset=utf-8', '.js': 'text/javascript; charset=utf-8', '.mjs': 'text/javascript; charset=utf-8',
  '.css': 'text/css; charset=utf-8', '.svg': 'image/svg+xml', '.json': 'application/json', '.png': 'image/png',
  '.ttf': 'font/ttf', '.map': 'application/json', '.txt': 'text/plain', '.xml': 'application/xml'
}

const benchPage = `<!doctype html><html><head><meta charset="utf-8"><link rel="stylesheet" href="/u0/ui-css/index.css"></head>
<body><div id="root"></div><script type="module">
import * as programs from '/u0/programs/main.js';
window.bench = programs.bench; window.formBench = programs.formBench; window.ready = true;
</script></body></html>`

async function file(res, path, extraHeaders = {}) {
  try {
    const info = await stat(path)
    if (info.isDirectory()) return file(res, resolve(path, 'index.html'), extraHeaders)
    res.writeHead(200, { 'Content-Type': types[extname(path)] ?? 'application/octet-stream', ...extraHeaders })
    res.end(await readFile(path))
  } catch {
    res.writeHead(404).end()
  }
}

// Cross-origin isolation gives the bench page the finest timer both browsers offer.
const isolated = { 'Cross-Origin-Opener-Policy': 'same-origin', 'Cross-Origin-Embedder-Policy': 'require-corp' }
const inside = (root, rest) => {
  const path = resolve(root, '.' + rest)
  return path === root || path.startsWith(root + sep) ? path : null
}

const server = createServer(async (req, res) => {
  const path = decodeURIComponent(new URL(req.url, 'http://127.0.0.1').pathname)
  if (path === '/u0/bench.html') {
    res.writeHead(200, { 'Content-Type': types['.html'], ...isolated })
    return res.end(benchPage)
  }
  const routes = [
    ['/u0/programs/', programs, isolated],
    ['/u0/ui-css/', uiCss, isolated],
    ['/scalajs-ui/', staticDir, {}]
  ]
  for (const [prefix, root, headers] of routes) {
    if (path.startsWith(prefix)) {
      const target = inside(root, '/' + path.slice(prefix.length))
      return target ? file(res, target, headers) : res.writeHead(404).end()
    }
  }
  if (path === '/scalajs-ui') return file(res, staticDir)
  res.writeHead(404).end()
})
await new Promise(done => server.listen(0, '127.0.0.1', done))
const origin = `http://127.0.0.1:${server.address().port}`

async function openContext(browser) {
  const context = await browser.newContext({ viewport: { width: 1280, height: 900 } })
  await context.route('**/*', route => {
    const url = new URL(route.request().url())
    if (url.hostname !== '127.0.0.1') return route.abort()
    // The demo's client bundle is replaced by the same bundle without its call to boot() (hydrate/entry.js).
    if (/^\/scalajs-ui\/assets\/main-[^/]+\.js$/.test(url.pathname))
      return readFile(hydrateEntry).then(body => route.fulfill({ status: 200, contentType: types['.js'], body }))
    return route.continue()
  })
  return context
}

const launch = name =>
  name === 'firefox'
    ? firefox.launch(process.env.EMBER_FIREFOX_CHANNEL ? { channel: process.env.EMBER_FIREFOX_CHANNEL } : {})
    : chromium.launch()

// ------------------------------------------------------------------------------------------------- the programs

const scenarios = {
  // B-U2a: mount and unmount of 10,000 components.
  leaves: () => {
    const c = document.getElementById('root'), b = window.bench, now = () => performance.now(), layout = () => c.offsetHeight
    const r = { mount: [], mountLayout: [], unmount: [], unmountLayout: [] }
    for (let i = 0; i < 31; i++) {
      const t0 = now(); b.mountLeaves(c); const t1 = now(); layout(); const t2 = now()
      b.unmountRoot(); const t3 = now(); layout(); const t4 = now()
      if (i >= 10) { r.mount.push(t1 - t0); r.mountLayout.push(t2 - t0); r.unmount.push(t3 - t2); r.unmountLayout.push(t4 - t2) }
    }
    return { per: 2 * b.leafRows, unit: 'component', ...r }
  },
  // B-U2a: update of 1,000 bound texts.
  texts: () => {
    const c = document.getElementById('root'), b = window.bench, now = () => performance.now(), layout = () => c.offsetHeight
    b.mountTexts(c); layout()
    const r = { update: [], updateLayout: [] }
    for (let i = 0; i < 61; i++) {
      const t0 = now(); b.updateTexts(i); const t1 = now(); layout(); const t2 = now()
      if (i >= 20) { r.update.push(t1 - t0); r.updateLayout.push(t2 - t0) }
    }
    b.unmountRoot()
    return { per: b.boundRows, unit: 'text', ...r }
  },
  // B-U2b: a list of 10,000 rows: mount and unmount, then 200 edits of each kind per cycle.
  rows: () => {
    const c = document.getElementById('root'), b = window.bench, now = () => performance.now(), layout = () => c.offsetHeight
    const r = { mount: [], mountLayout: [], unmount: [], unmountLayout: [] }
    for (let i = 0; i < 16; i++) {
      const t0 = now(); b.mountRows(c); const t1 = now(); layout(); const t2 = now()
      b.unmountRoot(); const t3 = now(); layout(); const t4 = now()
      if (i >= 5) { r.mount.push(t1 - t0); r.mountLayout.push(t2 - t0); r.unmount.push(t3 - t2); r.unmountLayout.push(t4 - t2) }
    }
    const edits = 200, kinds = ['insertFront', 'insertMiddle', 'removeFront', 'removeMiddle', 'moveToFront']
    const e = Object.fromEntries(kinds.flatMap(k => [[k, []], [k + 'Layout', []]]))
    b.mountRows(c); layout()
    for (let cycle = 0; cycle < 14; cycle++) {
      for (const kind of kinds) {
        const t0 = now(); b[kind](edits); const t1 = now(); layout(); const t2 = now()
        if (cycle >= 3) { e[kind].push((t1 - t0) / edits); e[kind + 'Layout'].push((t2 - t0) / edits) }
      }
    }
    const rows = b.rowCount()
    b.unmountRoot()
    return { per: b.listRows, unit: 'row', rowsAfter: rows, ...r, edits: e }
  },
  // B-U2b, keyed: 10,000 keyed rows; one row moves from the middle to the front per step.
  keyed: () => {
    const c = document.getElementById('root'), b = window.bench, now = () => performance.now(), layout = () => c.offsetHeight
    const r = { mount: [], mountLayout: [], move: [], moveLayout: [] }
    for (let i = 0; i < 16; i++) {
      const t0 = now(); b.mountKeyed(c); const t1 = now(); layout(); const t2 = now()
      if (i >= 5) { r.mount.push(t1 - t0); r.mountLayout.push(t2 - t0) }
      if (i < 15) b.unmountRoot()
    }
    const steps = 20
    for (let cycle = 0; cycle < 9; cycle++) {
      const t0 = now(); b.moveKeyedToFront(steps); const t1 = now(); layout(); const t2 = now()
      if (cycle >= 2) { r.move.push((t1 - t0) / steps); r.moveLayout.push((t2 - t0) / steps) }
    }
    b.unmountRoot()
    return { per: b.listRows, unit: 'row', ...r }
  },
  // B-U5: a form of 50 inputs with live validation; one input event per keystroke, alternating between clearing a
  // field (two messages appear) and filling it again (they go).
  form: () => {
    const c = document.getElementById('root'), f = window.formBench, now = () => performance.now(), layout = () => c.offsetHeight
    const r = { mount: [], mountLayout: [], keystroke: [], keystrokeLayout: [] }
    for (let i = 0; i < 16; i++) {
      const t0 = now(); f.mountForm(c); const t1 = now(); layout(); const t2 = now()
      if (i >= 5) { r.mount.push(t1 - t0); r.mountLayout.push(t2 - t0) }
      if (i < 15) f.unmountForm()
    }
    const inputs = [...c.querySelectorAll('input')]
    const type = (input, value) => { input.value = value; input.dispatchEvent(new Event('input', { bubbles: true })) }
    // Script: one sample is one round over all 50 inputs, one event each, divided by 50 (a single event is near the
    // timer's resolution). With layout: one event and the layout it causes, timed alone.
    let messagesAfterClearingAll = 0
    for (let round = 0; round < 24; round++) {
      const value = round % 2 === 0 ? '' : 'abcd'
      const t0 = now()
      for (const input of inputs) type(input, value)
      const t1 = now()
      if (round >= 8) r.keystroke.push((t1 - t0) / inputs.length)
      if (round === 0) messagesAfterClearingAll = c.textContent.split('Required').length - 1
    }
    for (let k = 0; k < 400; k++) {
      const input = inputs[k % inputs.length]
      const value = Math.floor(k / inputs.length) % 2 === 0 ? '' : 'abcd'
      const t0 = now(); type(input, value); layout(); const t2 = now()
      if (k >= 100) r.keystrokeLayout.push(t2 - t0)
    }
    f.unmountForm()
    return { per: 1, unit: 'form', inputs: inputs.length, messagesAfterClearingAll, ...r }
  }
}

const median = xs => [...xs].sort((a, b) => a - b)[Math.floor(xs.length / 2)]

async function runScenario(browser, name) {
  const context = await openContext(browser)
  const page = await context.newPage()
  const errors = []
  page.on('pageerror', error => errors.push(String(error)))
  await page.goto(`${origin}/u0/bench.html`)
  await page.waitForFunction(() => window.ready === true)
  const isolatedPage = await page.evaluate(() => self.crossOriginIsolated)
  const result = await page.evaluate(scenarios[name])
  await context.close()
  if (errors.length) throw new Error(`${name}: ${errors.join('; ')}`)
  return { isolatedPage, ...result }
}

function report(browserName, run, name, result) {
  const ns = ms => ((ms * 1e6) / result.per).toFixed(0)
  const line = (what, value) => console.log(`BROWSER|${label}|${browserName}|run ${run}|${name}|${what}|${value}`)
  for (const [key, samples] of Object.entries(result)) {
    if (!Array.isArray(samples)) continue
    if (['mount', 'mountLayout', 'unmount', 'unmountLayout', 'update', 'updateLayout'].includes(key))
      line(key, `${ns(median(samples))} ns per ${result.unit} (${median(samples).toFixed(2)} ms)`)
    else line(key, `${median(samples).toFixed(3)} ms`)
  }
  if (result.edits)
    for (const [key, samples] of Object.entries(result.edits)) line(key, `${(median(samples) * 1000).toFixed(1)} µs per edit`)
  for (const key of ['inputs', 'messagesAfterClearingAll', 'rowsAfter', 'isolatedPage'])
    if (key in result) line(key, result[key])
}

// ------------------------------------------------------------------------------------------------- the demo

async function demoRoutes() {
  const routes = []
  const walk = async dir => {
    for (const name of await readdir(dir)) {
      const path = resolve(dir, name)
      if ((await stat(path)).isDirectory()) await walk(path)
      else if (name === 'index.html') routes.push('/' + relative(staticDir, dir).split(sep).join('/'))
    }
  }
  await walk(staticDir)
  return routes.map(route => (route === '/' ? '/' : route + '/')).sort()
}

/** Loads a prerendered page and hydrates it; returns the time of boot() and the document afterwards. */
async function hydrate(page, route) {
  const messages = []
  const listener = message => {
    // The one external request, the Google Fonts stylesheet of the head, is aborted on purpose; its console line is not a warning of the page.
    if (message.text().includes('net::ERR_FAILED')) return
    if (['warning', 'error'].includes(message.type())) messages.push(`${message.type()}: ${message.text()}`)
  }
  page.on('console', listener)
  await page.goto(`${origin}/scalajs-ui${route}`, { waitUntil: 'load' })
  await page.waitForFunction(() => typeof window.__u0?.boot === 'function')
  const ms = await page.evaluate(async () => {
    const t0 = performance.now()
    await window.__u0.boot()
    return performance.now() - t0
  })
  const html = await page.evaluate(() => document.documentElement.outerHTML)
  page.off('console', listener)
  return { ms, html, messages }
}

// ------------------------------------------------------------------------------------------------- main

for (const browserName of browsers) {
  for (let run = 1; run <= runs; run++) {
    const browser = await launch(browserName)
    console.log(`BROWSER|${label}|${browserName}|run ${run}|version|${browser.version()}`)
    for (const name of Object.keys(scenarios).filter(wanted)) report(browserName, run, name, await runScenario(browser, name))

    // The demo's largest page and two others: time of hydration, nine loads after two.
    if (!wanted('hydrate')) { await browser.close(); continue }
    const context = await openContext(browser)
    const page = await context.newPage()
    for (const route of ['/table/', '/', '/forms/']) {
      const samples = []
      let messages = []
      for (let i = 0; i < 11; i++) {
        const result = await hydrate(page, route)
        if (i >= 2) samples.push(result.ms)
        messages = result.messages
      }
      console.log(`BROWSER|${label}|${browserName}|run ${run}|hydrate|${route}|median ${median(samples).toFixed(1)} ms|min ${Math.min(...samples).toFixed(1)} ms|${messages.length} warnings${messages.length ? '|' + messages.join(' / ') : ''}`)
    }
    await context.close()
    await browser.close()
  }
}

// B-U3: the document after hydration, for every prerendered page, in Chromium.
if (markupDir) {
  const out = resolve(markupDir)
  const browser = await launch('chromium')
  const context = await openContext(browser)
  const page = await context.newPage()
  for (const route of await demoRoutes()) {
    const result = await hydrate(page, route)
    const name = route === '/' ? 'index' : route.slice(1, -1).replaceAll('/', '__')
    await mkdir(resolve(out, 'hydrated'), { recursive: true })
    await mkdir(resolve(out, 'ssr'), { recursive: true })
    await writeFile(resolve(out, 'hydrated', `${name}.html`), result.html)
    await writeFile(resolve(out, 'ssr', `${name}.html`), await readFile(resolve(staticDir, '.' + route, 'index.html')))
    console.log(`MARKUP|${label}|${route}|${result.html.length} chars after hydration|${result.messages.length} warnings${result.messages.length ? '|' + result.messages.join(' / ') : ''}`)
  }
  await browser.close()
}

server.close()
