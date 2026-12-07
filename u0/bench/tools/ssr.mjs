// U0, B-U2c: server-side render of the demo's pages in Node.js, through the demo's own SSR build
// (dist/server/entry-server.js) and with its production assets, as server/prerender-pages.mjs renders them.
// Usage: node tools/ssr.mjs <scalajs-ui copy> [label]
import { readdirSync, statSync } from 'node:fs'
import { relative, resolve, sep } from 'node:path'
import { pathToFileURL } from 'node:url'

const copy = resolve(process.argv[2] ?? '../scalajs-ui-1.1.7')
const label = process.argv[3] ?? 'demo'

const { render } = await import(pathToFileURL(resolve(copy, 'dist', 'server', 'entry-server.js')).href)
const { productionAssets } = await import(pathToFileURL(resolve(copy, 'tools', 'client-assets.mjs')).href)
const assets = JSON.stringify(await productionAssets(resolve(copy, 'dist', 'client')))

// The pages the prerender wrote: one index.html per route.
const staticDir = resolve(copy, 'dist', 'static')
const routes = []
const walk = dir => {
  for (const name of readdirSync(dir)) {
    const path = resolve(dir, name)
    if (statSync(path).isDirectory()) walk(path)
    else if (name === 'index.html') {
      const route = '/' + relative(staticDir, dir).split(sep).join('/')
      routes.push(route === '/' ? '/' : route)
    }
  }
}
walk(staticDir)
routes.sort()

const median = xs => [...xs].sort((a, b) => a - b)[Math.floor(xs.length / 2)]

async function time(route) {
  const t0 = process.hrtime.bigint()
  const rendered = await render(route, 'GET', '{}', assets)
  const t1 = process.hrtime.bigint()
  return { ms: Number(t1 - t0) / 1e6, bytes: Buffer.byteLength(rendered.html) }
}

// The largest page, many rounds: B-U2c.
const largest = ['/table', '/en/table', '/de/table']
for (let i = 0; i < 20; i++) for (const route of largest) await time(route)
for (const route of largest) {
  const samples = []
  let bytes = 0
  for (let i = 0; i < 41; i++) {
    const { ms, bytes: size } = await time(route)
    samples.push(ms)
    bytes = size
  }
  console.log(`SSR|${label}|largest|${route}|${bytes} B|median ${median(samples).toFixed(2)} ms|min ${Math.min(...samples).toFixed(2)} ms`)
}

// Every page, a few rounds: the overview.
for (let i = 0; i < 2; i++) for (const route of routes) await time(route)
for (const route of routes) {
  const samples = []
  let bytes = 0
  for (let i = 0; i < 5; i++) {
    const { ms, bytes: size } = await time(route)
    samples.push(ms)
    bytes = size
  }
  console.log(`SSR|${label}|page|${route}|${bytes} B|median ${median(samples).toFixed(2)} ms`)
}
