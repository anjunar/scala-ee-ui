// U0: the demo's client entry without its call. The demo's own entry (webapp/src/main.js) is
// `import { boot } from 'scalajs:main.js'; await boot()`. The harness serves this bundle in its place,
// so the server's markup stays untouched, and times `boot()` itself: the hydration of the whole document.
import { boot } from 'scalajs:main.js'

window.__u0 = { boot }
