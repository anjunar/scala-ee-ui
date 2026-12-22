# E-UI20 — 1.2: the browser's modules on the JVM

Kind: experiment and build, 2026-12-22. ARCHITECTURE 12.5, 10.1. The request: the owner's roadmap of 2026-12-22, phase 2,
"server rendering on the JVM and in a native image", done when the blog on the JVM delivers a post's text in its HTML.

Setup: Linux, 4 processors (Xeon, 2.3 GHz), OpenJDK 25.0.5, GraalVM CE 25.0.1, Node.js 26.15.1, Chrome 159, sbt 2.1.2,
Scala 3.9.0, Scala.js 1.23.0, PostgreSQL 19.

## 1. No split

`scalajs-dom_sjs1_3` and `scalajs-library_2.13` hold ordinary class files beside their Scala.js IR. A trial added both to
JVM rows of the eight browser modules: every one compiled after the calls into native JavaScript had a second side. These
were few: the event loop, timers, the console, `encodeURIComponent`, `JSON.parse`, `Intl`, `Date`, `JSON.stringify` of an
id. `Engine` (`browser/src/main/scala-js`, `scala-jvm`) holds them, and `IntlCalendarFormat` and `MediaId` have a file per
platform. The sample's web module and the blog's pages compile for the JVM without a change to a handler.

What differed at run time, and where it is solved: `100.0px` against `100px` and every other number in a style or an
attribute (`Engine.number`, `Css.px`); mutable sequences for ids (`AtomicLong`); a batch of pending renders that another
thread adds to (`AsyncRenderContext`); a guard's list of names (`HostMutationGuard`).

## 2. Suites

| | JVM | Node.js |
|---|---:|---:|
| `ssr`, with `EngineSpec`, on the JVM `TurnDispatcherSpec` and `ConcurrentRenderSpec` | 122 | 119 |
| `browser-router` | 39, 2 left out | 46 |
| `browser-viewport` | 19 | 19 |
| `browser-controls` | 176, 5 left out | 181 |
| `browser-forms` | 49, 1 left out | 50 |

All pass. The tests left out on the JVM say `onJavaScriptOnly()`: they imitate an event or the browser's history with
JavaScript objects. The WebAuthn suites do so throughout and stay on Node.js.

`markupCheck` writes its 49 states on both and compares: 46 as 1.1.7's, 3 differ on purpose, and the two outputs are the
same text. `tier1Check` likewise: 99 checks, 0 failed on both, the same log.

`ConcurrentRenderSpec` renders 200 pages with awaited data on a pool of threads: each equals the page rendered alone. In a
second test 50 pages wait for shared values and are continued by whichever thread completes them (a parasitic context):
all finish.

ember's editor (branch `jvm-rendering` of its repository) has JVM rows for its ten view modules: 258 tests pass there.

## 3. The API

`scripts/verify-compatibility.sh --use-published` against 1.0.0, 1.1.0 and 1.1.1: 31 checks pass. The JVM rows of the
browser's modules have no earlier release; the script checks them from the baseline 1.2.0 on.

## 4. The blog

`scala-ee-blog-projekt` on UI 1.2.0-SNAPSHOT and ember 3.8.0-SNAPSHOT, its pages with a JVM row, 28 posts, one with every
Markdown construct. 21 public addresses (lists, posts in both languages, searches, error pages) were requested from the
server on Node.js, on the JVM, and as a native image, and from the blog's `master` on Node.js (UI 1.1.0, ember 2.0.0):
status and body are byte for byte the same on all four.

* **Hydration.** Eight of them in Chrome, from the JVM's server and from the native image: the browser keeps the server's
  nodes, calls the API not once for the first page, and navigates on from there.
* **Native image.** Built with the class path alone, no metadata and no option for UI: 2 min 20 s, 72 MB, 237 MB resident
  after 4,500 pages.
* **Pages per second**, one post, 1,500 requests after a warm-up, the client and PostgreSQL on the same four processors.
  Each page also calls the blog's REST API and reads the database. Every answer was compared with the first.

| Requests at once | Node.js | JVM | Native image |
|---|---:|---:|---:|
| 1 | 114/s, median 8.1 ms | 143/s, 6.0 ms | 183/s, 5.2 ms |
| 8 | 125/s, 61.8 ms | 602/s, 11.3 ms | 558/s, 10.3 ms |

Node.js renders on one thread; the numbers are of one run on a shared machine and are there for their order, not as a
benchmark.

## 5. Locales

`IntlCalendarFormat` with `java.time` against `Intl.DateTimeFormat`, month, weekdays and the full date in 35 languages: 30
the same. en-AU has another comma, fi another case, ru, uk and bg another space. A native image built without
`-H:IncludeLocales` writes German and French dates in the root's form (`2026 Oct 27, Tue`); with
`-H:+UnlockExperimentalVMOptions -H:IncludeLocales=de` the German ones are right.

## 6. How to repeat it

`sbt "ssr/testFull; browser-router/testFull; browser-viewport/testFull; browser-controls/testFull; browser-forms/testFull"`
for the JVM, the same with `JS` after each name for Node.js; `sbt "markupCheck; tier1Check"`.

The Playwright suite passes in Chromium (41 tests), for what the browser's row of `Engine` does. Not run here: that suite
in Firefox and WebKit, `tier0Check` (it needs Scala Native; the kernel's part is `UiDispatcher.turn` and the turn of
`Runtime.mountRoot`), the site's suite, and JavaFX on a display.
