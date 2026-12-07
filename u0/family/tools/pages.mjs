// U0, family side: the pages in browsers (A-U1, A-U11) and the container's start (B-U4).
// Usage: node tools/pages.mjs [--browsers chromium,firefox] [--loads 11]
// Serves target/pages/<id>/main.js (the full-link output) from 127.0.0.1 and aborts every other request. Each page is
// loaded, driven through its controls and checked; console errors fail it. The CDI page is loaded `--loads` times for
// the first start of its container (the first load is a warm-up), then `cycles(20)` starts and closes 20 more.
import { chromium, firefox } from '@playwright/test'
import { createServer } from 'node:http'
import { readFileSync } from 'node:fs'
import { resolve } from 'node:path'

const root = resolve(import.meta.dirname, '..')
const option = (name, fallback) => {
  const i = process.argv.indexOf(name)
  return i >= 0 ? process.argv[i + 1] : fallback
}
const browsers = option('--browsers', 'chromium,firefox').split(',')
const loads = Number(option('--loads', '11'))
const pageIds = option('--pages', 'plain,form-plain,form,validation,mapper,cdi-one,cdi,reflect,resolve,117-plain,117-form').split(',')

// `117-<id>` is the same page on scalajs-ui 1.1.7, linked by the bench (B-U1b like for like).
const fullLink = id =>
  id.startsWith('117-')
    ? resolve(root, '..', 'bench', 'target', 'pages-117', id.slice(4), 'main.js')
    : resolve(root, 'target', 'pages', id, 'main.js')

const html = id => `<!doctype html><html><head><meta charset="utf-8"><title>${id}</title></head>
<body><div id="app"></div><script type="module">import * as m from '/pages/${id}/main.js'; window.__m = m; window.__ready = true;</script></body></html>`

const server = createServer((req, res) => {
  const url = new URL(req.url, 'http://127.0.0.1')
  const page = url.pathname.match(/^\/([0-9a-z-]+)\.html$/)
  if (page) {
    res.writeHead(200, { 'content-type': 'text/html' })
    return res.end(html(page[1]))
  }
  const js = url.pathname.match(/^\/pages\/([0-9a-z-]+)\/main\.js$/)
  if (js) {
    res.writeHead(200, { 'content-type': 'text/javascript' })
    return res.end(readFileSync(fullLink(js[1])))
  }
  res.writeHead(404)
  res.end()
})
await new Promise(r => server.listen(0, '127.0.0.1', r))
const base = `http://127.0.0.1:${server.address().port}`

const launch = name =>
  name === 'firefox'
    ? firefox.launch(process.env.EMBER_FIREFOX_CHANNEL ? { channel: process.env.EMBER_FIREFOX_CHANNEL } : {})
    : chromium.launch()

let failures = 0
const check = (browser, id, what, ok, detail = '') => {
  if (!ok) failures++
  console.log(`CHECK|${browser}|${id}|${what}|${ok ? 'ok' : 'FAIL'}${detail ? '|' + detail : ''}`)
}

const open = async (context, id, errors) => {
  const page = await context.newPage()
  page.on('console', m => { if (m.type() === 'error') errors.push(m.text()) })
  page.on('pageerror', e => errors.push(String(e)))
  await page.goto(`${base}/${id}.html`)
  await page.waitForFunction(() => window.__ready === true)
  return page
}

const texts = (page, selector) => page.$$eval(selector, els => els.map(e => e.textContent))

async function counterAndList(b, id, page) {
  await page.click('.increment')
  await page.click('.increment')
  check(b, id, 'counter', (await page.textContent('.count')) === '2')
  for (let i = 0; i < 3; i++) await page.click('.add')
  await page.click('.remove')
  check(b, id, 'list add, remove', JSON.stringify(await texts(page, 'li')) === '["Item 2","Item 3"]')
  await page.click('.reverse')
  check(b, id, 'list reverse', JSON.stringify(await texts(page, 'li')) === '["Item 3","Item 2"]')
}

// 1.1.7's form: its input holds text only and its messages are its own markup, so only the binding is checked.
async function form117(b, id, page) {
  await page.fill('input[name=name]', 'Ada')
  check(b, id, 'field to model', (await page.textContent('.summary .name')) === 'Ada')
  await page.fill('input[name=city]', 'Bonn')
  check(b, id, 'nested form', (await page.textContent('.summary .city')) === 'Bonn')
  await page.click('.add-link')
  check(b, id, 'row form', (await page.textContent('.summary .links')) === '1' && (await page.$$('input[name=url]')).length === 1)
}

async function form(b, id, page, validates) {
  const shownBefore = await texts(page, '.error')
  const errorsBefore = shownBefore.length
  await page.fill('input[name=name]', 'Ada')
  check(b, id, 'field to model', (await page.textContent('.summary .name')) === 'Ada')
  await page.fill('input[name=mailPort]', '465')
  check(b, id, 'Int field to model', (await page.textContent('.summary .port')) === '465')
  await page.fill('input[name=mailPort]', 'x')
  check(b, id, 'unparsable Int keeps the model', (await page.textContent('.summary .port')) === '465')
  await page.fill('input[name=city]', 'Bonn')
  check(b, id, 'nested form', (await page.textContent('.summary .city')) === 'Bonn')
  await page.click('.add-link')
  check(b, id, 'row form', (await page.textContent('.summary .links')) === '1' && (await page.$$('input[name=url]')).length === 1)
  const errorsAfter = (await page.$$('.error')).length
  if (validates) {
    check(b, id, 'violations shown', errorsBefore > 0, `before ${errorsBefore} (${shownBefore.join('; ')}), after ${errorsAfter}`)
    await page.fill('input[name=email]', 'ada@example.org')
    await page.fill('input[name=street]', 'Main 1')
    await page.fill('input[name=zip]', '12345')
    await page.fill('input[name=title]', 'Home')
    await page.fill('input[name=url]', 'https://example.org')
    check(b, id, 'violations gone', (await page.$$('.error')).length === 0, (await texts(page, '.error')).join('; '))
  } else check(b, id, 'no violations without validation', errorsBefore === 0 && errorsAfter === 0)
}

async function mapper(b, id, page) {
  await page.click('.load')
  check(b, id, 'merge into the model', (await page.inputValue('input[name=name]')) === 'Anjunar' &&
    (await page.textContent('.summary .city')) === 'Bonn' && (await page.textContent('.summary .links')) === '1')
  await page.click('.save')
  const written = await page.textContent('.written')
  check(b, id, 'write the model', written.includes('"name":"Anjunar"') && written.includes('"city":"Bonn"'), written.slice(0, 80))
}

const median = xs => [...xs].sort((a, b) => a - b)[Math.floor(xs.length / 2)]

for (const b of browsers) {
  const browser = await launch(b)
  console.log(`BROWSER|${b}|${browser.version()}`)
  const context = await browser.newContext()
  await context.route('**/*', route => (new URL(route.request().url()).hostname === '127.0.0.1' ? route.continue() : route.abort()))
  for (const id of pageIds) {
    const errors = []
    const page = await open(context, id, errors)
    await counterAndList(b, id, page)
    if (id === '117-form') await form117(b, id, page)
    if (['form-plain', 'form', 'validation', 'mapper'].includes(id)) await form(b, id, page, id === 'validation' || id === 'mapper')
    if (id === 'mapper') await mapper(b, id, page)
    if (id === 'cdi') check(b, id, 'beans', /Scala EE CDI in the browser: Site, Hello, guest \(1\), #1$/.test(await page.textContent('.cdi')), await page.textContent('.cdi'))
    if (id === 'reflect') check(b, id, 'descriptor', (await page.textContent('.reflect')).startsWith('name, email, mailPort'))
    if (id === 'resolve') check(b, id, 'model and path', (await page.textContent('.resolve')).includes('SiteSettings.address.city'))
    check(b, id, 'no console errors', errors.length === 0, errors.join(' / ').slice(0, 200))
    await page.close()
  }
  for (const id of ['cdi-one', 'cdi'].filter(id => pageIds.includes(id))) {
    const first = []
    for (let i = 0; i < loads; i++) {
      const page = await open(context, id, [])
      first.push(await page.evaluate(() => window.__u0cdi.bootstrap))
      if (i === loads - 1 && id === 'cdi') {
        const cycles = await page.evaluate(() => Array.from(window.__m.cycles(20)))
        console.log(`CDI|${b}|${id}|later starts (20)|median ${median(cycles).toFixed(2)} ms|min ${Math.min(...cycles).toFixed(2)}|max ${Math.max(...cycles).toFixed(2)}`)
      }
      await page.close()
    }
    const measured = first.slice(1)
    console.log(`CDI|${b}|${id}|first start per load (${measured.length})|median ${median(measured).toFixed(2)} ms|min ${Math.min(...measured).toFixed(2)}|max ${Math.max(...measured).toFixed(2)}`)
  }
  await browser.close()
}
server.close()
console.log(`RESULT|${failures === 0 ? 'all checks passed' : failures + ' checks failed'}`)
process.exit(failures === 0 ? 0 : 1)
