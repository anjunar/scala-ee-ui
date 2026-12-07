// U0, B-U1a: sizes of the demo's bundles. Usage: node tools/sizes.mjs <scalajs-ui copy> [label]
// Reads only file sizes; gzip at zlib's default level (what Vite reports) and at level 9, brotli at quality 11.
import { readFileSync, readdirSync } from 'node:fs'
import { resolve } from 'node:path'
import { brotliCompressSync, constants, gzipSync } from 'node:zlib'

const copy = resolve(process.argv[2] ?? '../scalajs-ui-1.1.7')
const label = process.argv[3] ?? 'demo'

const assets = resolve(copy, 'dist', 'client', 'assets')
const pick = prefix => readdirSync(assets).find(name => name.startsWith(prefix) && !name.endsWith('.map'))

const files = [
  ['full link (fullLinkJS main.js)', resolve(copy, 'scala', 'scalajs-ui-demo', 'target', 'vite', 'fullopt', 'main.js')],
  ['client bundle (Vite, minified)', resolve(assets, pick('main-'))],
  ['stylesheet (Vite)', resolve(assets, pick('styles-'))]
]

const kb = n => (n / 1024).toFixed(1).padStart(9)
console.log(`SIZES|${label}|file|raw KiB|gzip KiB|gzip -9 KiB|brotli KiB`)
for (const [name, path] of files) {
  const bytes = readFileSync(path)
  const gz = gzipSync(bytes).length
  const gz9 = gzipSync(bytes, { level: 9 }).length
  const br = brotliCompressSync(bytes, {
    params: { [constants.BROTLI_PARAM_QUALITY]: 11, [constants.BROTLI_PARAM_SIZE_HINT]: bytes.length }
  }).length
  console.log(`SIZES|${label}|${name}|${kb(bytes.length)}|${kb(gz)}|${kb(gz9)}|${kb(br)}`)
}
