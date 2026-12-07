// U0, family side, B-U1b and B-U4: the sizes of the pages' bundles.
// Usage: node tools/sizes.mjs [page ...] [--base page]
// A page is an id of target/pages/<id>/main.js, or `117-<id>` for the same page on scalajs-ui 1.1.7, linked by the
// bench into ../bench/target/pages-117/<id>/main.js. For each page: the full-link output and the same file minified by
// Vite (8.0.16, its default minifier, as the demo's client build of 1.1.7 does it) into target/minified/<page>/main.js.
// Deltas are against `--base` (default plain; 117-plain for the 1.1.7 pages). Reads only sizes.
import { readFileSync } from 'node:fs'
import { resolve } from 'node:path'
import { brotliCompressSync, constants, gzipSync } from 'node:zlib'
import { build } from 'vite'

const root = resolve(import.meta.dirname, '..')
const args = process.argv.slice(2)
const baseAt = args.indexOf('--base')
const explicitBase = baseAt >= 0 ? args.splice(baseAt, 2)[1] : null
const pages = args.length ? args : ['plain', 'form', 'validation', 'mapper', 'cdi']

const fullLink = id =>
  id.startsWith('117-')
    ? resolve(root, '..', 'bench', 'target', 'pages-117', id.slice(4), 'main.js')
    : resolve(root, 'target', 'pages', id, 'main.js')

const measure = path => {
  const bytes = readFileSync(path)
  return {
    raw: bytes.length,
    gzip: gzipSync(bytes).length,
    gzip9: gzipSync(bytes, { level: 9 }).length,
    brotli: brotliCompressSync(bytes, {
      params: { [constants.BROTLI_PARAM_QUALITY]: 11, [constants.BROTLI_PARAM_SIZE_HINT]: bytes.length }
    }).length
  }
}

const kb = n => (n / 1024).toFixed(1)
const rows = []
for (const id of pages) {
  const full = fullLink(id)
  const out = resolve(root, 'target', 'minified', id)
  await build({
    configFile: false,
    logLevel: 'warn',
    root: resolve(full, '..'),
    build: {
      outDir: out,
      emptyOutDir: true,
      minify: true,
      sourcemap: false,
      modulePreload: false,
      rollupOptions: { input: full, output: { entryFileNames: 'main.js' } }
    }
  })
  rows.push([id, 'full link', measure(full)])
  rows.push([id, 'minified', measure(resolve(out, 'main.js'))])
}

console.log('SIZES|page|file|raw KiB|gzip KiB|gzip -9 KiB|brotli KiB')
for (const [id, file, m] of rows) console.log(`SIZES|${id}|${file}|${kb(m.raw)}|${kb(m.gzip)}|${kb(m.gzip9)}|${kb(m.brotli)}`)

const baseOf = id => explicitBase ?? (id.startsWith('117-') ? '117-plain' : 'plain')
console.log('DELTA|page|file|raw KiB|gzip KiB|brotli KiB|against')
for (const [id, file, m] of rows) {
  const base = rows.find(r => r[0] === baseOf(id) && r[1] === file)
  if (!base || base[0] === id) continue
  const b = base[2]
  console.log(`DELTA|${id}|${file}|+${kb(m.raw - b.raw)}|+${kb(m.gzip - b.gzip)}|+${kb(m.brotli - b.brotli)}|${base[0]}`)
}
