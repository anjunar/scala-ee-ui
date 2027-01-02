# Phase UI9: charts of lines and bars

| | |
|---|---|
| Status | Done, 2027-01-02, up to the publication. Committed locally in three repositories; nothing is pushed, tagged, signed or published |
| Code | `browser/…/ui/svg`, `charts/`, `browser-charts/`, `site/…/ChartPage.scala` and `Chart.css` here; the browser's program, tests and the sample's page `/sales` in `scala-ee-remote`; the guide, its examples and the designs' colours in `scala-ee-docs` |
| Answer | A chart shows bars, lines, or both over one axis, from a server, in the browser and live in a page on a server, with one markup. Five of the six budgets hold as they were set or as the first run may set them; a smooth line in Remote is over its own (section 3) |

## 1. What was built

* **SVG's elements** as components, `svg`, `g`, `path`, `rect`, `circle`, `line`, and `SvgElement` for others.
* **`scala-ee-ui-charts`**: scales and ticks of numbers and of time, a line's path with three curves, bars beside each other, thinning, the texts of numbers and times. On no library, but for
  `java.time` in a browser whose page has an axis of dates.
* **`scala-ee-ui-browser-charts`**: `cartesianChart` with `xAxis`, `yAxis`, `lineSeries`, `barSeries`, their settings, `onPick`, `ChartTexts` in English and German.
* **`Chart.css`**, which the application takes over: the layout in its first half, the look in its second.
* **In `scala-ee-remote`** the namespace of SVG in the program for the browser. The protocol is as it was.
* **In `scala-ee-docs`** the guide "Charts" with four live examples, a chart of live data in the guide to Remote, and eight colours for each design, light and dark.

![The four designs, light: Atlas, Flora, Terra, Ember](designs-light.png)

![The four designs, dark](designs-dark.png)

## 2. Where it is checked

`docs/evidence/E-UI31-charts.md` has the checks and how to repeat them. The whole suites of the three repositories ran after the last change; what they found is in section 6.

## 3. The budgets

| | Ceiling | Measured | |
|---|---|---|---|
| B-UI11, markup of the reference chart | 8 KiB | 5.6 KiB | met |
| B-UI12, a changed bar | 300 bytes | 149 | met |
| B-UI12, a changed line, each point | 12 bytes | 9.6 straight or stepped | met |
| | | **31.3 smooth** | **over** |
| B-UI13, heap of the chart in a page | 64 KiB | 55.5 KiB | met |
| B-UI13, one more bar or place | 1.5 KiB | 1.1 KiB | met |
| B-UI14, Remote's program | + 0.2 KiB | + 0.07 KiB | met |
| B-UI15, a program in the browser | + 40 KiB | + 31.7 KiB against a page with a translatable text | met, as set anew |
| | | **+ 62.0 KiB against a page with none** | **over, as planned** |
| B-UI16, 1,000 points | 1 ms | 0.06 to 0.13 ms | met |

**The smooth line.** Each point of a curve has two more that bend it, so three times as much is written. With 100 points a change is 3 KB, with the 1,000 that a line has at most 31 KB, before compression.
Whoever shows a fast source draws it straight, which is the default. To send only what is new of a line would need a word of its own in Remote's protocol; that is stage 5.

**The program's size.** The plan let the first run set this one anew. Of the 62.0 KiB, 30.3 are the library's i18n with its numbers, which every table, calendar or form brings too; the chart has five texts of its own that can be
translated. So the ceiling stays at 40 KiB, against a page that has one translatable text. The first version added 83.5 KiB; what was taken out is in the evidence, section 3. An axis of dates is 12.5 KiB more, for
`java.time`. An application that wants the chart without i18n would need its texts as plain ones: possible, and not done, since no application of the family is without it.

## 4. Where it is not as planned

| Planned | Built | Why |
|---|---|---|
| `div role="figure"` with an id for its caption | `figure` with `figcaption` | the same for a screen reader, without an id that has to be unique in a page |
| labels in four ranks, by classes | `:nth-child` | less markup, and nothing to write when a label comes |
| labels thinned in three steps, from a container of 100 em on | five steps, from 10 em on | long labels in a tile of 150 pixels needed them, and the font size that makes the unit is above the smallest one that a reader may have set |
| bars of more than 500 rows end | bars and bands of more than 500 rows end, with a sentence | a place costs as much as a bar |
| `maxSlots` takes the first places | spread over the whole line | a tooltip at the end matters as much as one at the start |
| a kind on `ChartValue` | the axis' line itself | a page without dates links no calendar |
| setters of lines in `LineSeries` | in `ChartSeries` with the others | two companions with one name cannot both be imported |
| B-UI13 over real connections | over sessions that send nowhere | the connection is the same with and without the chart |
| colours by distance alone | the first two also differ in lightness | a line over bars of the same lightness was hard to see, which the pictures showed |

Besides: lines of a chart differ by their pattern too, as colours are not enough; ticks between whole numbers are left out where the values are whole; with `onPick` a place has the role of a button.

## 5. What is open for later charts

* **A kind of chart** extends `ChartFrame` (caption, sentence, notice, legend) and answers with its scene. `caption`, `legendPosition` and `emptyText` are the frame's, so they hold for the next kind too. A page that has both imports them from one.
* **A kind of series** is a class with a shape and its marks. Areas and points need no more than that; bars on top of each other need the sums of the series before, which the layout has at hand.
* **These seams are `private[ui]`.** They become public when a second kind has tried them.
* **A picture of nodes and edges** shares SVG's elements and `LinePath`, and not the axes. It is a module of its own, whose hard part is the layout.

## 6. What the last runs found

| Repository | Run | Result |
|---|---|---|
| `scala-ee-ui` | `Test/testFull` | 211 of 212 test tasks passed. `app.AppSsrSpec` failed in two of its 18 tests, as it does on `master` (`5de71c4`) without this phase: since Ember 4.0.0 a `textarea` has its `name` before its `class`, and the test expected the earlier order. Afterwards the test was brought to the order of now, and its 18 tests passed |
| | `tier0Check`, `tier1Check`, `scanCheck`, `sampleCheck`, `markupCheck`, `rulesCheck` | passed |
| | `siteCheck` | passed, after the correction to `AppSsrSpec`, which it begins with |
| | The Playwright suite, 333 runs in three browsers | 332 passed. One was a race in a test of this phase, in WebKit: it read a style before the container query was evaluated again. The test waits for it now, 60 of 60 |
| | MiMa and TASTy-MiMa against 2.0.0 and 2.0.1 | compatible, every module that has a baseline |
| `scala-ee-remote` | the five test tasks | 238 passed |
| | The Playwright suite, 444 runs | 440 passed, 4 skipped by the suite itself, as before |
| `scala-ee-docs` | `docsCheck`, `site/test`, `siteJVM/test`, `appJVM/test`, `npm run same` | passed |
| | `npm run check`, every page in Chromium | passed but for one page, `ember/json`, on which the container ran out of memory; four times by itself it is well |
| | the examples' builds that changed: `ui`, `uiServices`, `uiJavafx`, `ember` of `guides`, and `ui-remote` | passed |

Not run: Windows, a Mac, the examples' builds that did not change, the publication itself.

## 7. By hand, which a cloud cannot

| What | How | What to see |
|---|---|---|
| A screen reader | NVDA with Firefox, or VoiceOver with Safari, on the guide's first example | the caption, one sentence about the chart, then with the arrows each month with its values; no numbers of the drawing |
| A phone | the same page with a finger, on iOS and Android | a tap shows the tooltip, a second one moves it; no sideways scrolling; readable labels upright |
| Print | the page as PDF | the bars are filled: browsers leave out backgrounds and keep SVG's fills |
| Windows with a contrast theme | Edge, *Settings, Accessibility, Contrast themes* | texts and lines in the theme's colours, the series in their own, a frame around the tooltip |
| Safari on a Mac | the live example | bars glide; the line jumps, since WebKit does not animate a path |

## 8. The release, by the owner, in this order

1. **scala-ee-ui**: merge `charts-1`; in `version.sbt` the version, 2.1.0 proposed; the heading of the change log; `scripts/verify-compatibility.sh`; publish. Two modules are new: `scala-ee-ui-charts` and `scala-ee-ui-browser-charts`.
2. **scala-ee-remote**: merge `charts-1`; `uiV` in `build.sbt` from `2.1.0-SNAPSHOT` to the released version; its own version, 2.1.0 proposed, which the change log's "Unreleased" becomes; publish.
3. **scala-ee-docs**: merge `charts-1` only then. `2.1.0-SNAPSHOT` stands in `build.sbt`, `examples/guides/build.sbt` and `examples/ui-remote/build.sbt`; `sbt docsSync docsCheck examplesCheck`. Where a page names 2.0.1 as the
   current version (`README.md`, `start/`, `guides/ui/moving.md`, links to Remote's tag) it is to name the new one. Then `scala-ee-docs-site` and the site's deployment.

## 9. Sources

| For | Source |
|---|---|
| Round ticks | P. Heckbert, *Nice Numbers for Graph Labels*, in Graphics Gems, 1990, [page of the author's university](https://www.ri.cmu.edu/publications/nice-numbers-for-graph-labels) |
| The smooth line | M. Steffen, *A simple method for monotonic interpolation in one dimension*, Astronomy and Astrophysics 239, 443, 1990, [ADS](https://ui.adsabs.harvard.edu/abs/1990A%26A...239..443S) |
| Thinning | S. Steinarsson, *Downsampling Time Series for Visual Representation*, University of Iceland, 2013; an implementation to compare with, [lttb.py](https://github.com/eshard/lttb.py) |
| Days without a calendar class | H. Hinnant, [*chrono-Compatible Low-Level Date Algorithms*](https://howardhinnant.github.io/date_algorithms.html) |
