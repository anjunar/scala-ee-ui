# U0: measurements against scalajs-ui 1.1.7, and the family's side

Throwaway code of phase UI0 (docs/ARCHITECTURE.md 22.5; scalajs-ui 2.0, sections 16 and 19.1). Nothing here is product
code. The reports are `docs/ui0/u0-report.md` (the baselines on 1.1.7) and `docs/ui0/u0-report-part-two.md` (the
family's side). The raw logs and spike S2's kernel, which `family/` compiles, are in the history up to `9d70100`; before
building `family/`, get the kernel back with `git checkout 9d70100 -- spikes/s2-kernel` in the repository's root.

## Layout

| Folder | What |
|---|---|
| `scalajs-ui-1.1.7/` | `git archive` of scalajs-ui at `bd67654` ("Release scalajs-ui 1.1.7"), unchanged. Its `node_modules` is a junction to the checkout's, so no package is installed. Builds write only into this copy |
| `scalajs-ui-1.1.7-noforms/` | The same archive with the demo's forms page removed: its route, its navigation entry, its translations, `FormsPage.scala` and `DemoProfile.scala` (B-U1a, "the demo without a form page") |
| `scalajs-ui-1.1.7-scala39/` | The same archive with `scalaVersion := "3.9.0"` (A-U10) |
| `scala-reflect-1.1.5-scala39/` | `git archive` of scala-reflect at `8bc1b66` ("Release scala-reflect 1.1.5") with Scala 3.9.0 (A-U10) |
| `bench/` | The browser programs (`programs/`, shared; `browser-117/`, what is 1.1.7's own), compiled from the copy's sources, and the harnesses in `bench/tools/`. `pages-117/`: the family's counter, list and form page written on 1.1.7, for B-U1b like for like |
| `family/` | The family's side: a Scala.js-only build of plain projects (sbt 2.1.2, Scala 3.9.0) over the family's artifacts in `~/.ivy2/local`, with spike S2's kernel compiled from `../spikes/s2-kernel` unchanged. `dom/` and the forms are U0's own; the pages are in `pages/`, the checks of A-U2, A-U4 to A-U6 in `checks/`, the harnesses in `tools/`. Its `node_modules` is a junction to the scalajs-ui checkout's |
| `results/` | The server's markup of 1.1.7 (`markup-117/ssr`), which the site's tests compare with (`site/test/site.mjs`) |

The scalajs-ui checkout is only read: `git archive` and its `node_modules`.

The four copies are not in the repository (`.gitignore`): they are 45 MB of other repositories' sources. What the three
changed ones change is in `patches/`. To restore them from the checkouts, in Git Bash in this folder:

```bash
for copy in scalajs-ui-1.1.7 scalajs-ui-1.1.7-noforms scalajs-ui-1.1.7-scala39; do
  mkdir $copy && git -C ../../scalajs-ui archive bd67654 | tar -x -C $copy
done
mkdir scala-reflect-1.1.5-scala39 && git -C ../../scala-reflect archive 8bc1b66 | tar -x -C scala-reflect-1.1.5-scala39
for copy in scalajs-ui-1.1.7-noforms scalajs-ui-1.1.7-scala39 scala-reflect-1.1.5-scala39; do
  (cd $copy && patch -p1 -E --binary < ../patches/$copy.patch)
done
```

`--binary` because the archives come out with CRLF line ends here and the patches carry them. Tested on 2026-12-07:
the restored copies equal these, build output aside.

Then each copy gets its `node_modules` junction to the checkout's again.

## Reproducing

From PowerShell (sbt 2 needs `--server` here):

```powershell
cd scala-ee-ui\u0\scalajs-ui-1.1.7
sbt --server "scalajs-ui-demo/fullLinkJS"
npm run build:client; npm run build:server; npm run prerender
cd ..\bench
sbt --server "browser-117/fullLinkJS"
node node_modules/vite/bin/vite.js build -c vite.hydrate.config.mjs
node tools/sizes.mjs ..\scalajs-ui-1.1.7 demo
node tools/ssr.mjs ..\scalajs-ui-1.1.7 demo
$env:EMBER_FIREFOX_CHANNEL = 'moz-firefox'
node tools/browser.mjs ..\scalajs-ui-1.1.7 117 --browsers chromium,firefox --runs 3 --markup ..\results\markup-117
```

The variant without the forms page: the same demo build and `npm run build:client` in `scalajs-ui-1.1.7-noforms`, then
`node tools/sizes.mjs ..\scalajs-ui-1.1.7-noforms demo-without-forms-page`.

A-U10: `sbt --server "Test/testOnly *"` in `scalajs-ui-1.1.7-scala39` and, for comparison, in `scalajs-ui-1.1.7`;
`sbt --server "scalaReflect/Test/testOnly *; scalaReflectJS/Test/run"` in `scala-reflect-1.1.5-scala39`. Every copy of
scalajs-ui needs the `node_modules` junction, or the demo's Scala.js tests cannot import `@anjunar/scalajs-ui`.

`browser.mjs` serves everything from 127.0.0.1 and aborts every other request (the demo's head links a Google Fonts
stylesheet). It replaces the demo's client bundle by `bench/hydrate/entry.js`, the same bundle without its call to
`boot()`, so that the server's markup stays untouched and `boot()` itself is timed.

## The family's side

From PowerShell, in `u0\family` and `u0\bench`:

```powershell
cd scala-ee-ui\u0\family
sbt --server "page-plain/fullLinkJS; page-reflect/fullLinkJS; page-resolve/fullLinkJS; page-form-plain/fullLinkJS; page-form/fullLinkJS; page-validation/fullLinkJS; page-mapper/fullLinkJS; page-cdi-one/fullLinkJS; page-cdi/fullLinkJS"
sbt --server "check-selectors/run; check-interleave/run"
sbt --server "page-cdi/cdiValidate; check-cdi-jsonly/cdiValidate; check-cdi-jsonly-completed/cdiValidate"
cd ..\bench
sbt --server "page-117-plain/fullLinkJS; page-117-form/fullLinkJS"
cd ..\family
node tools/sizes.mjs plain form-plain form validation mapper cdi-one cdi reflect resolve 117-plain 117-form
$env:EMBER_FIREFOX_CHANNEL = 'moz-firefox'
node tools/pages.mjs
```

`check-cdi-jsonly/cdiValidate` is expected to fail (A-U6, F15); `check-cdi-jsonly-completed` is the same deployment
with `scalajs-dom` and the Scala.js library added to the validator's class path, an experiment and not a fix.
`pages.mjs` serves each page's full-link output from 127.0.0.1 and aborts every other request; `--pages` and
`--browsers` narrow a run. The JSON layer and the mapper are compiled from `scala-ee-json-mapper`'s sources, which the
build only reads.
