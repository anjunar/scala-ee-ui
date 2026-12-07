import { boot } from 'scalajs:main.js'

// The promise of the boot, for the site's Playwright suite (site/test): it settles when the hydration is complete, or
// rejects when it failed in a development build.
window.siteBoot = boot()
await window.siteBoot
