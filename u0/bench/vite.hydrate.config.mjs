// U0: bundles hydrate/entry.js against the demo's full-link output, as the demo's own Vite build does.
import { defineConfig } from 'vite'
import { dirname, resolve } from 'node:path'
import { fileURLToPath } from 'node:url'

const here = dirname(fileURLToPath(import.meta.url))
const demo = resolve(here, '..', 'scalajs-ui-1.1.7', 'scala', 'scalajs-ui-demo', 'target', 'vite', 'fullopt', 'main.js')

export default defineConfig({
  root: resolve(here, 'hydrate'),
  logLevel: 'warn',
  resolve: { alias: { 'scalajs:main.js': demo } },
  build: {
    outDir: resolve(here, 'target', 'hydrate'),
    emptyOutDir: true,
    chunkSizeWarningLimit: 100000,
    rollupOptions: {
      input: resolve(here, 'hydrate', 'entry.js'),
      output: { entryFileNames: 'entry.js' }
    }
  }
})
