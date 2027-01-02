# E-UI31 — 2.1: SVG's elements and charts

Kind: experiment and build, 2027-01-01 and 2027-01-02. ARCHITECTURE 12.1 and 12.10, ADR-UI22 and ADR-UI23. The plan is `docs/ui9/plan.md`, the
report `docs/ui9/report.md`. The way over a connection is tried in the repository `scala-ee-remote`.

Setup: a cloud container, 4 cores, Linux; JDK 25, Node.js 26, sbt 2.1.2, Scala 3.9.0; Playwright 1.63 with its Chromium, Firefox and WebKit in the
image `mcr.microsoft.com/playwright:v1.63.0-noble`.

## 1. The checks

| Check | Where | What it shows |
|---|---|---|
| `SvgSpec` (4, `ssr`), `svg.spec.mjs` (`npm/browser-tests`) | JVM, Node.js, three browsers | the markup of SVG's elements; that a node made in the browser is SVG's, and that one taken over from a server stays the same node |
| `CorpusSpec` and the other suites of `charts` | JVM, Node.js | 251 texts of numbers, ticks and times, worked out with Python's `decimal` and `datetime` and not by the code under test, equal on both; scales, the three curves, bars beside each other, thinning |
| `CartesianChartSpec` (28, `browser-charts`) | JVM, Node.js | one golden markup for both; lines, bars and both; what a change of a row writes; gaps, negative values, an empty chart, more than 500 bars; B-UI11, B-UI12's line |
| `charts.spec.mjs` (19, `npm/browser-tests`) | three browsers (57 runs) | that a bar, a line and a text stand where the axis says, at each width; tooltips by the pointer, the focus and a finger; the arrows; `onPick`; hydration without a changed node; the layout after hydration under `style-src 'self'` |
| `charts.spec.mjs` (5), `server.spec.mjs` (1 more) (`scala-ee-remote`) | three browsers (18 runs) | the same chart in a page on a server; an arrow is one event and one answer; the pointer over a chart and another size of the window send nothing; a chart in one browser that follows what another sells |

## 2. What it costs

| | Measured | Ceiling |
|---|---|---|
| B-UI11, the reference chart's markup | 5,693 bytes | 8 KiB |
| B-UI12, a changed bar over the connection | 149 bytes | 300 |
| B-UI12, a changed line, each point | 9.6 bytes; a smooth one 31.3 | 12 |
| B-UI13, the chart's heap in a page on a server | 55.5 KiB | 64 KiB |
| B-UI13, one more place with a bar | 2.22 KiB for the two elements | 1.5 KiB for each |
| B-UI14, Remote's program, gzip | 15,040 → 15,114 bytes | + 0.2 KiB |
| B-UI15, a program with the chart, minified, gzip | 148.9 KiB; a page with one translatable text 117.2 KiB: + 31.7; a page with neither 86.9 KiB: + 62.0 | + 40 KiB |
| B-UI15 with an axis of dates | 161.4 KiB, + 12.5 more | |
| B-UI16, 1,000 points, median after warming up | 0.061 ms straight or stepped, 0.127 ms smooth | 1 ms |

How each is measured:

* **B-UI11** and the line of **B-UI12** are tests of `CartesianChartSpec`; the bar of B-UI12 is counted in `charts.spec.mjs` of `scala-ee-remote`, as the length of the message.
* **B-UI13** in one process: pages of `scala-ee-remote` over sessions that send nowhere, with the chart and without it, the heap after full collections, the difference through the number of
  pages. A page with its connection is as much larger with the chart as without, so the connection is not in the difference. Bars alone are 46 KiB, a line alone 38 KiB. A plain row of a list is 0.85 KiB in the same run, which
  Remote's 16.7 has as 0.7.
* **B-UI14**: `remoteClient/fullLinkJS`, then gzip, before and after.
* **B-UI15**: the projects `size-plain`, `size-messages`, `size-chart` and `size-chart-days`, `fullLinkJS`, then Vite's minifier and gzip, as `docs/ui8/report.md` measures B-U1b.
* **B-UI16**: `ChartBench` in the tests of `charts`.

## 3. What it taught

* **What a page links is decided by types that nobody sees.** The first chart added 83.5 KiB. `java.time` came with the type class of every axis, and the English texts of the chart brought a catalogue.
  An axis now carries its *line*, of numbers or of time, and a page without dates links no calendar; the catalogue is `lazy`; two sorts that brought half of the collections are written out.
* **A name that two companions have is no name.** `markers` was in `ChartSeries` and in `LineSeries`, and a page that imports both could use neither. All setters of a series are in `ChartSeries` alone.
* **A thing that is stretched needs strokes that are not.** `vector-effect: non-scaling-stroke` holds in all three engines, for dots too: a dot is a line of no length with a round cap.
* **WebKit keeps a tooltip open after a tap** until something else that can have the focus is tapped. Chromium and Firefox close it with any tap beside it.
* **A halo around a line by CSS does not work out.** `drop-shadow` on a drawing within a drawing is in the units of the inner one in Chromium, in pixels in Firefox, and not there in WebKit. That a line
  is seen on its bars is now the order of the colours: the first two of each design differ in lightness by 1.6 to 2.4 to 1.
