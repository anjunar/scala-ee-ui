# E-UI23 — 1.2: a page on a server, recorded and played

Kind: experiment and build, 2026-12-22. ARCHITECTURE 16.2. The request: the owner's yes to Scala EE Remote of 2026-12-22,
package R1 of its plan, after a probe (R0) had shown that the principle carries.

Setup: Windows 11, Oracle GraalVM 25, Node.js 26.4.0, sbt 2.1.2, Scala 3.9.0, Scala.js 1.23.0; Chromium, Firefox and WebKit as
Playwright 1.63 drives them. Other builds ran on the machine, so this file has no times.

## 1. The suites

`remote/src/test`, 27 tests on the JVM, 25 of them on Node.js too. The browser of a suite is the player on the string
backend's nodes; what a user does becomes the message a browser sends.

| Suite | What it shows |
|---|---|
| `MirrorSpec` (9) | a new node goes out once and whole, a value once per turn, nothing for what came and went; a list moves as few nodes as its order needs; a node that comes back is a new one; what the DOM refuses is refused in the page; 60 trees with 120 rounds of random changes each, compared after every batch, the number of nodes the player remembers included |
| `RemoteFieldsSpec` (7) | text field, text area, select and checkbox agree with the mirror after an edit and after an answer that differs; a field that must not change keeps its value; typing the page does not know yet stays; a select gets its choice again when its options come late; a handler that throws leaves both sides alike and the next handler runs; what is disabled, in a disabled field set or gone cannot be used |
| `RemoteMessageSpec` (5) | 29 messages no player sends are refused; a message counts once, a gap is refused; a batch is played once |
| `RemotePagingSpec` (4) | table, list and grid turn their pages by the pager, by the index and by the size, and ask for no page twice; a crawler's window does not hold them |
| `LivePageSpec` (2, JVM) | a batch per turn; 2,400 pages on 16 threads, up to seven open per thread, each filled in, clicked, turned, some with a handler that throws: every state as that of a page alone |

Where a fault was known the test was red first: without the change to the controls all four paging tests fail; without
the order from the outside to the inside a tree whose parts change places cannot be played. The random trees found a node
that stayed in the browser when it had moved, in the same turn, into an element that went.

## 2. The backend against the others

| | String nodes, Node.js and JVM | DOM, three browsers |
|---|---|---|
| the corpus of `markupCheck`, 48 states | 47 as the server render's; `document|async` differs on purpose, the string backend escapes the text of a script that the player writes as a text node | 48 as a client render's, with the comments of virtual components and without |
| Tier 1, 99 checks | 0 failed | 0 failed |

`npm/browser-tests`: 132 tests, 9 of them new (`markup.spec.mjs`, `tier1.spec.mjs` on `played-dom`).

## 3. What it costs

* **The browser** loads 16.3 KB (gzip) for the player with the least that carries its messages (`size-player`, `fullLinkJS`,
  minified by esbuild); the budget B-R1 of the plan is 60 KiB, and the probe's player with its client had 51.0.
* **A local application** contains none of it: `scanCheck` reads the JARs of the ten modules a page is made of and finds no
  type of Remote (B-UI10, B-R6).

## 4. Not covered

The memory of a page: the probe measured 2.8 MB for a table of 50 rows, which is above the plan's budget and belongs to
R6. A real connection with its delays, the focus, the keyboard, radio groups and sorting by a click on a header (R2, R3).
