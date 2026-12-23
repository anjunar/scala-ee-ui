# E-UI30 — 1.2: a page in a test, and what a page on a server guards against

Kind: experiment and build, 2026-12-23. ARCHITECTURE 16.9 and 16.10. The part of package R8 of the plan for Scala EE Remote that belongs
here. The load test, the native image, phones and the rest of the security review are in the repository `scala-ee-remote` (E-R8).

Setup: as in E-UI25.

## 1. The checks

| Check | Where | What it shows |
|---|---|---|
| `ScreenSpec` (8, `remote-testkit`) | JVM, Node.js | a page is found by what its user reads and used as they do: buttons, fields, boxes, choices, keys with their rules, a form that is sent; what is hidden or disabled is refused; a table shows the rows in sight; an island is filled in by the test; a page goes on in another window |
| `TestKitSuite` (13, `scala-ee-remote`) | JVM | the same `Screen` with everything around it: restart, interruption, files, sign-in, history |
| `RemoteScrollingSpec`, `RemoteIslandSpec`, `NavigationSpec` | JVM, Node.js | an endless window, more long texts than a page may have, addresses with umlauts and control characters |
| `TurnDispatcherSpec` | JVM | since when somebody has the turn, and who, for a handler, a timer and an answer |
| `CdiSpec`, `InterleaveSpec`, `RestSpec` | JVM, Node.js | the scopes of pages and of renders with the controller given back |
| `npm/browser-tests` here and in `scala-ee-remote` | three browsers | a page whose elements have styles under `style-src 'self'`; there each document has a policy, and a refusal fails the check |

## 2. What the review found here

Of eight findings of the whole review, these are Scala EE UI's. None of them was in a release: the backend for a server is new.

| | What a stranger could do | Now |
|---|---|---|
| Width of a grid | say that the window is a billion pixels wide, and have a `dataGrid` make as many columns | 16 384 pixels at most; the height was limited already |
| Long texts | fill each of a page's fields with as much as one message may have | one limit for all fields of a page together |
| Addresses | send an address with a line separator, which a log takes for the end of a line | an address is ASCII, everything else is percent-encoded |
| Styles | nothing; but a strict policy refused the `style` attributes of a page on a server, so nobody could have one | set by the style's own interface |

## 3. What the load test found

A server render, and a page on a server with CDI, asks the container for a `RequestContextController`. That is a dependent instance, and a container keeps
those until it ends: some 700 bytes for each. `RootScope.page` and `RenderScopes.begin` destroy it now. Scala EE Servlet has the same in each
request, in its own repository.

## 4. A finger

A window's header and handles had no `touch-action`. A browser takes a finger that moves there for one that scrolls the page, sends `pointercancel` after some pixels, and the
window stands still. An application's style sheet could say it; nothing in this repository did. The component says it now, as the headers of a table
already do.

## 5. Three findings of the first application

The first application has its pages on a server. The first two were there in a page of the browser's own too:

- **A window stood 80 pixels too high**, and its header under the site's own. The site's style sheet had `position: static` for the viewport, so its
  windows lay in what was around it, and `WindowPlace` counted from the viewport. It looks for what the windows lie in now
  (`controls.spec.mjs`: with and without a position, scrolled and not; without the correction it is off by the same 80 pixels).
- **A new search left the table where it had been**, in the middle of the new hits or past their end. A reload with another query begins with the first row now, one with
  the same stays (`RemoteScrollingSpec`, `controls.spec.mjs`). A sorting does what it did: the table itself goes to the top, and a sorting that is restored
  leaves the place that is restored with it.
- **A table without a height ended after 8192 pixels.** On a phone the site lets its tables grow with the page, so the viewport is as high as all rows. The
  server made rows for the first 8192 pixels, some 70 customers, and left the rest of the page empty, with a warning in the log that no user sees. The limit is
  right, a browser may say any height; what was wrong is that the viewport's height is not what is seen. The player tells what the window shows of it now
  (16.7). In Chromium, Firefox and WebKit, with 5000 rows of their own heights, scrolled by the window and by a box below a header: rows everywhere
  that is seen and never 80 of them, down to the last, up again through rows that nobody had measured without a jerk of 2 pixels, `scrollTo`, and the same
  place after a restart of the server (`tables.spec.mjs`, `resume.spec.mjs` in scala-ee-remote; `RemoteScrollingSpec`).

## 6. Rows that are there before they are seen

A table over 100,000 rows of a database showed what 5000 rows on the same machine had not: on a line of 40 ms the edge of the
table was empty while the wheel turned, in 55 of 121 frames. A page had six rows beside the ones that are seen. It has a screen
more on either side now, of at most 800 pixels, where it was tried with none, half of one and one (`tasks.mjs` and E-R9 in
scala-ee-remote; Chromium, a table of 15 rows, the wheel turned 40 times by 120 pixels):

| Frames with a gap | 40 turns in 4 s | in 2 s | in 1 s | A page after a jump |
|---|---|---|---|---|
| 40 ms there and back: none, half, one screen | 0, 0, 0 of 240 | 55, 4, 0 of 121 | 54, 35, 2 of 62 | 535, 680, 838 KiB |
| 100 ms | 118, 0, 0 of 240 | 112, 75, 2 of 121 | 56, 54, 43 of 62 | |

What a page holds with a table of five columns (E-UI28, 2) is more by that: 627 KB for one that is 620 pixels high, which was
406, and 821 KB for 1200 pixels, which was 603. A table with pages of rows holds what it did.

## 7. Nothing else changed

| Check | Result |
|---|---|
| all suites on the JVM, Node.js and Scala Native, with `testFull` | 1477 passed |
| `tier0Check`, `tier1Check`, `scanCheck`, `sampleCheck`, `markupCheck`, `rulesCheck`, `siteCheck` | passed |
| `npm/browser-tests` | 300 of 300: 100 tests in each of three browsers |
| `scripts/verify-compatibility.sh` against 1.0.0, 1.1.0 and 1.1.1 | passed for every module, on the JVM and in Scala.js |
