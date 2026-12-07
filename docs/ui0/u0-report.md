# U0, first part: the baselines on scalajs-ui 1.1.7

| | |
|---|---|
| Status | First part done, 2026-12-07: the baselines of 2.0's section 16 on 1.1.7, and A-U10. The second part, the family's side of U0 (A-U1, A-U2, B-U1b with Validation and the mapper, B-U4, A-U4 to A-U6), is done the same day: `u0-report-part-two.md` (section 9). Throwaway code; nothing of it is product code |
| Asks | scalajs-ui 2.0, 19.1, U0: "the baselines of section 16 on 1.1.7; 1.1.7's build on Scala 3.9 (A-U10)". Here also the time of hydration that this project adds to B-UI4 (ARCHITECTURE 18) |
| Code | `u0/`: exact copies of scalajs-ui 1.1.7 (`git archive bd67654`), one without the demo's forms page and one on Scala 3.9.0; a copy of scala-reflect 1.1.5 on Scala 3.9.0; the browser programs and harnesses in `u0/bench`; every log in `u0/results`. `u0/README.md` says how to repeat each number |
| Answer | Every number of section 16 that 1.1.7 can give exists now (table below). The demo's client bundle is 732 KiB gzip, 642 KiB without its forms page; its largest page renders on the server in 11.7 ms; all 63 prerendered pages hydrate without a warning. 1.1.7 and scala-reflect 1.1.5 compile on Scala 3.9.0 and pass their suites there, 596 and 49 tests (A-U10, section 8). Two findings on 1.1.7 (F13, F14) |

Machine: Intel Core i7-14700KF, 32 GB, Windows 11; Node.js v26.4.0; Chromium 153.0.8010.12 (Playwright 1.63.0) and the installed Firefox 161.0. Every browser number is the range of the medians of three runs, each run in a fresh browser.

## 1. The baselines at a glance

| Id | What (2.0, 16) | 1.1.7 | Ceiling in 2.0 |
|---|---|---|---|
| B-U1a | The demo's client bundle without a form page, gzip | **642.1 KiB** (Vite, minified); 1,065 KiB full-link output | at most 1.10 |
| B-U1b | What a form page adds | **+90.2 KiB** gzip (1.1.7's forms page with its own validators); the family's side is U0's second part | the owner's, after U0 (Q-U11) |
| B-U2a | Mount of 10,000 components; update of 1,000 bound texts | Chromium 596 to 607 ns per component, 625 to 650 ns per text; Firefox 1,782 to 1,900 and 640 to 660 | at most 1.10 |
| B-U2b | Insert, remove, move in a list of 10,000 rows | Chromium: insert 30 to 67 µs, remove 66 to 226 µs, move by rebuild 291 to 303 µs per edit | insert, remove at most 1.10; a move faster than 291 µs |
| B-U2c | Server render of the demo's largest page | **11.7 ms** for `/table` (131 KB of markup), Node.js | at most 1.10 |
| B-U3 | Markup of SSR and hydration | 63 pages kept as golden files, server string and document after hydration (section 6) | identical, except where 2.0 changes it |
| B-U5 | A form of 50 controls, keystroke to last DOM write | Chromium 11 to 13 µs, 50 to 55 µs with the layout it causes; Firefox 63 to 66 and 160 to 240 µs | at most 1.25 |
| B-UI4 | (this project) hydration of the largest page | Chromium 29.8 to 30.9 ms; Firefox 45 to 46 ms | at most 1.10 |
| B-U4 | The CDI container in a bundle | 1.1.7 has none; U0's second part | information |

## 2. B-U1a and B-U1b: the bundle

The demo is built as its own scripts build it: `scalajs-ui-demo/fullLinkJS`, then `npm run build:client` (Vite 8.0.16), which minifies the full-link output into the client bundle. Sizes by `bench/tools/sizes.mjs`; gzip at zlib's default level, as Vite reports it.

| KiB | Raw | gzip | gzip -9 | brotli 11 |
|---|---|---|---|---|
| Demo, full-link output | 8,632.1 | 1,204.0 | 1,183.1 | 748.8 |
| Demo, client bundle | 3,008.7 | **732.3** | 728.6 | 520.1 |
| Demo without its forms page, full-link output | 7,728.9 | 1,065.4 | 1,046.6 | 658.6 |
| Demo without its forms page, client bundle | 2,700.6 | **642.1** | 638.8 | 456.2 |
| Stylesheet (both) | 123.9 | 21.4 | 21.2 | 18.0 |

"Without a form page" is the demo with the route `/forms`, its navigation entry, its translations, `FormsPage.scala` and `DemoProfile.scala` removed (`u0/scalajs-ui-1.1.7-noforms`). The other pages that use controls of `ui.forms` (combo box, image cropper, editor) stay, so the module itself stays linked. What remains between the two is what one form over an annotated model costs in 1.1.7: **90.2 KiB gzip** in the client bundle, 138.6 KiB in the full-link output. A form page with two fields costs that much because `ValidatorFactory` maps annotation names to validators in one `match`, so the first form over a model links all 21 of 1.1.7's validators, with `BigDecimal`, regular expressions and the `java.time` ones **(src)** (F14). This is the number the family's form page is compared with in U0's second part (B-U1b).

The demo's font file (8.2 MiB, `material-*.ttf`) is not part of these numbers.

## 3. B-U2a and B-U2b: the browser

`bench/programs/Programs.scala` is compiled against 1.1.7's modules, read from the copy; only `bench/browser-117/Compat.scala` knows 1.1.7's block type, root mount and keyed rows, so a later core is measured by the same programs. The harness (`bench/tools/browser.mjs`) times each call itself on a cross-origin isolated page and then forces a layout: "script" is the call, "with layout" adds the style and layout work it caused. Ten warm-up rounds, then 21 (mount, update) or 11 (edit cycles) measured ones.

| Per component, row or edit | Chromium script | Chromium with layout | Firefox script | Firefox with layout |
|---|---|---|---|---|
| Mount 10,000 components (5,000 spans with a text) | 596 to 607 ns | 2,245 to 2,273 ns | 1,782 to 1,900 ns | 2,266 to 2,416 ns |
| Unmount them | 172 to 175 ns | 174 to 177 ns | 434 to 456 ns | 448 to 474 ns |
| Update 1,000 texts, each bound to its own holder | 625 to 650 ns | 1,495 to 1,520 ns | 640 to 660 ns | 1,220 to 1,260 ns |
| Mount a `foreach` of 10,000 rows | 2,846 to 2,970 ns | 12,190 to 12,403 ns | 6,488 to 6,710 ns | 10,524 to 10,752 ns |
| Unmount it | 1,793 to 1,811 ns | 1,798 to 1,816 ns | 3,794 to 4,018 ns | 3,812 to 4,036 ns |
| Insert a row at the front | 62.1 to 66.9 µs | 114.8 to 117.4 µs | 87.0 to 115.6 µs | 159.9 to 201.4 µs |
| Insert a row in the middle | 30.1 to 31.0 µs | 79.3 to 83.1 µs | 60.4 to 62.0 µs | 114.4 to 133.1 µs |
| Remove the first row | 66.1 to 72.0 µs | 95.4 to 103.2 µs | 81.4 to 94.8 µs | 102.8 to 114.6 µs |
| Remove the middle row | 223.5 to 225.9 µs | 254.9 to 255.9 µs | 654.5 to 756.5 µs | 672.2 to 771.0 µs |
| Move a row from the middle to the front (1.1.7: remove and insert, the row is rebuilt) | 290.8 to 302.6 µs | 342.1 to 348.8 µs | 734.7 to 875.8 µs | 803.8 to 937.7 µs |
| Mount 10,000 keyed rows | 1,838 to 1,863 ns | 11,012 to 11,127 ns | 13,552 to 16,220 ns | 22,184 to 29,884 ns |
| Move one keyed row (`setItems` with one key moved) | 20.6 to 20.9 ms | 20.8 to 21.1 ms | 18.0 to 24.9 ms | 18.3 to 25.2 ms |

The edits run in cycles of 200 of each kind on the mounted list, so the list goes from 10,000 rows to 10,400 and back, and ends with 10,000 (checked). The ceiling of a move in 2.0 is "faster than 1.1.7's rebuild": 291 µs in Chromium. A keyed list in 1.1.7 does move nodes, but `setItems` reconciles the whole sequence, so one move in 10,000 keyed rows costs 21 ms; 2.0's `foreach` on steps (2.0, 5.5) moves a row without either.

## 4. B-U2c: the server render

`bench/tools/ssr.mjs` imports the demo's own SSR build (`dist/server/entry-server.js`) and renders with its production assets, as `server/prerender-pages.mjs` does. 20 warm-up rounds, 41 measured; three runs.

| Page | Markup | Median of the three runs |
|---|---|---|
| `/table`, the largest | 130,840 bytes | 11.68 to 11.78 ms |
| `/en/table` | 130,840 bytes | 11.30 to 11.35 ms |
| `/de/table` | 131,604 bytes | 11.14 to 11.28 ms |

Every other page, five rounds each, is in `results/ssr-117-run*.log`: from 3.1 ms (`/button`) upwards. `/rendering` waits for a timer of 120 ms by design (its loader is the demo's asynchronous example) and is not a measure of work.

## 5. B-U5: a form of 50 controls

1.1.7's side (`bench/browser-117/FormBench.scala`): a model of 50 `Property[String]` fields, each with `@NotBlank` and `@Size(min = 2, max = 40)` from `ui.forms.validators`, bound by name in `form(model) { inputContainer(…) { input("f00") {} } … }`. One keystroke is one `input` event on one field. The script time is a round of 50 events, one per field, divided by 50; with layout is one event and the forced layout after it. The values alternate between empty (both messages appear: 50 "Required" after the first round, checked) and filled (they go).

| | Chromium | Firefox |
|---|---|---|
| Mount the form | 3.03 to 3.18 ms; 4.70 to 4.96 ms with layout | 20.3 to 27.1 ms; 22.4 to 29.2 ms |
| One keystroke, script | **11 to 13 µs** | 63 to 66 µs |
| One keystroke, with layout | 50 to 55 µs | 160 to 240 µs |

In 1.1.7 every delivery is synchronous, so the last DOM write has happened when the event returns. In 2.0 a handler runs in a batch (ADR-U03), which also ends before the event returns, so the same harness measures both. A synthetic `input` event is what 1.1.7's input listens to; key events around it are not part of the measure.

## 6. B-U3 and the time of hydration

`browser.mjs` serves the prerendered pages from 127.0.0.1 and replaces the demo's client bundle by the same bundle without its call to `boot()` (`bench/hydrate/entry.js`, built by Vite against the same full-link output). The server's markup is untouched, and `boot()` itself is timed: the whole document is hydrated, with the asynchronous work it waits for. The one external request of the pages, a Google Fonts stylesheet, is aborted.

* **All 63 prerendered pages hydrate without a warning or an error in the console**, among them the three languages of every route and the asynchronous `/rendering`.
* The golden files are `results/markup-117/ssr/` (the server's strings as prerendered) and `results/markup-117/hydrated/` (the document after hydration, as Chromium serialises it). A page that shows the current date (the calendar) changes from day to day.

| Hydration, nine loads after two, per run | Chromium | Firefox |
|---|---|---|
| `/table/`, the largest page | 29.8 to 30.9 ms | 45 to 46 ms |
| `/` | 23.2 to 24.2 ms | 39 to 41 ms |
| `/forms/` | 22.5 to 22.9 ms | 36 to 40 ms |

Firefox's timer has 1 ms steps on these pages, which are not cross-origin isolated.

## 7. Findings

S1 ended with F12; these continue the count.

| Id | Finding | Consequence |
|---|---|---|
| F13 | **1.1.7 finds a component among its parent's children by a linear search when it unmounts it** (`parent._children.indexOf(component)`, Runtime.scala:366) **(src)**. Removing the middle row of 10,000 costs 224 µs in Chromium against 68 µs for the first, and 655 to 757 µs in Firefox. A move, which 1.1.7 does by removal and insertion, pays it too | The new kernel keeps each component's index as a hint (ARCHITECTURE 6.3, F1), which removes the search where the hint is fresh; UI1 measures removal in the middle. 1.x could take the same correction; scalajs-ui was not changed |
| F14 | **The first form over an annotated model links all of 1.1.7's validators**: `ValidatorFactory` is one `match` over annotation names **(src)**. The demo's forms page, two fields with three annotations, costs 90 KiB gzip | The number to compare the family's form with (B-U1b). With Validation the constraints are described per class by the plugin (2.0, 8), so what a page links depends on its models; U0's second part measures it |

## 8. A-U10: 1.1.7 and scala-reflect 1.1.5 on Scala 3.9

**A-U10 holds.** Two copies with nothing changed but the Scala version:

| | Scala 3.3.8 (as released) | Scala 3.9.0 |
|---|---|---|
| scalajs-ui 1.1.7, `sbt --server "Test/testOnly *"`, every module, against scala-reflect 1.1.5 as published | 596 tests pass | **596 tests pass**, the same per module |
| scala-reflect 1.1.5 (`8bc1b66`), its JVM suite and its Scala.js smoke test | (not run) | **49 tests pass**; the smoke test (`MethodSupportSmoke`, a method reference built by the macro and called on Node.js) passes |

The 3.9.0 build of scalajs-ui uses scala-reflect 1.1.5 as published, compiled with 3.3; its macros expand under the 3.9 compiler. A scala-reflect built with 3.9 was not put under scalajs-ui, because that would mean publishing it into `~/.ivy2/local`. AGENTS.md of 1.1.7 still says 589 tests in 81 suites (October 2026); 1.1.7 has 596.

## 9. What U0's second part does

Done; the report is `u0-report-part-two.md`. It also measures the demo's form page like for like, as a small 1.1.7 program, which puts the first form with 1.1.7's validators at 141.4 KiB gzip rather than the 90.2 KiB of section 2, which were the price of one more page inside the demo. What it was asked for:

2.0's U0 also asks for the family's side, which needs code on the family's libraries and no 1.1.7 at all: a counter, a list and a form on Scala EE Property with typed paths and Reflection's plugin in a Scala.js-only build of plain projects (A-U1, A-U2); that form with Validation and with the mapper, measured against F14's 90 KiB (B-U1b); a bundle with the CDI container and ten beans, and whether `cdiValidate` accepts Scala.js-only libraries (B-U4, A-U6); two interleaved server renders with request-scoped beans (A-U4, A-U5). The family's artifacts it needs are in `~/.ivy2/local` (Property, Reflection, Validation, CDI for Scala.js), except the mapper, which the JAX-RS client compiles from its sources.

## 10. Reproducing it

`u0/README.md`, in this order: the copy's demo build and prerender, the bench build, the Vite build of the hydration entry, then `sizes.mjs`, `ssr.mjs` and `browser.mjs`. The noforms and Scala 3.9 copies are built the same way.
