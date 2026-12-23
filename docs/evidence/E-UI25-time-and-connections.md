# E-UI25 — 1.2: a listener's pace, and a page that goes on over another connection

Kind: experiment and build, 2026-12-22. ARCHITECTURE 16.4. The part of package R3 of the plan for Scala EE Remote that belongs
here; the connection itself is in the repository `scala-ee-remote`, with its own report (E-R3).

Setup: Windows 11, Oracle GraalVM 25, Node.js 26.4.0, sbt 2.1.2, Scala 3.9.0, Scala.js 1.23.0; Chromium, Firefox and WebKit as
Playwright 1.63 drives them. Other builds ran on the machine.

## 1. The checks

| Check | Where | What it shows |
|---|---|---|
| `EventRuleSpec` (`ssr`) | JVM 17, Node.js 18 | among them, new: `debounce` tells the last after the pause, `throttle` the first and the last of each interval, `oneAtATime` in a local page, a rule whose pace changes while an event waits |
| `RemoteEventSpec` (`remote`) | JVM, Node.js | the rule's pace over the wire; a form's `submit` is one at a time |
| `LivePageSpec` (`remote`) | JVM | a page goes on over another connection with what the browser has not shown; it has no more under way than a slow browser takes |
| `events.spec.mjs` (28, `npm/browser-tests`) | three browsers, 84 runs | one page twice, in the browser and behind a wire: a search that waits for a pause, a pointer at intervals; and 7 over a slow wire: a message for each answer while the user types, what waits goes before the next click, the mark after 100 ms and one at a time, no mark for a fast answer, another connection, the confirmation of a page that changes by itself, an input method |

## 2. Nothing else changed

| Check | Result |
|---|---|
| the suites of `browser`, `ssr`, `remote` and `remote-suites` on JVM and Node.js | passed |
| `tier1Check`, 99 checks | 0 failed on every backend |
| `markupCheck` | 46 of 49 states as 1.1.7's, 3 intended; 47 of 48 recorded and played as the server render's, 1 intended |
| `tier0Check` (JVM, Node.js, native), `scanCheck`, `sampleCheck`, `rulesCheck`, `siteCheck` | passed |
| `npm/browser-tests` | 216 tests, 0 failed |
| `scripts/verify-compatibility.sh` against 1.0.0, 1.1.0 and 1.1.1 | 31 checks, 0 failed |

## 3. Two faults the checks found

What the user did in the moment before `suspend()` was lost: the event was still on its way through the page. `suspend()` lets
it arrive first now.

The player had grown from 18.8 to 33.2 KB (gzip, `size-player`, `fullLinkJS`, minified by esbuild). `List(a, b)` and `List(a)`
take their elements as a sequence and brought a good part of Scala's collections along. With `a :: Nil` and a `match` it has
24.5 KB. What the player reaches has no `Map`, no `Vector` and no list from its elements.

## 4. Not covered

A connection that is there and carries nothing, and when to give one up: that is `scala-ee-remote`'s.
