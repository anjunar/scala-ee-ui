# E-UI26 — 1.3: what is around a page on a server

Kind: experiment and build, 2026-12-22. ARCHITECTURE 16.5. The part of package R4 of the plan for Scala EE Remote that belongs
here; the browser's end of it, the session, the services and the files are in the repository `scala-ee-remote` (E-R4).

Setup: Windows 11, Oracle GraalVM 25, Node.js 26.4.0, sbt 2.1.2, Scala 3.9.0, Scala.js 1.23.0; Chromium, Firefox and WebKit as
Playwright 1.63 drives them. Other builds ran on the machine.

## 1. The checks

| Check | Where | What it shows |
|---|---|---|
| `NavigationSpec` (15, `remote`) | JVM, Node.js | a recorded page and a player: address, page and title in one batch; a page that forwards leaves no entry; the place of a page, also when it comes later; Back and Forward; the user who has gone elsewhere meanwhile; the way back; the head; what is no address |
| `RouterLastingSpec` (4, `browser-router`) | JVM, Node.js | one load for all addresses below a route, what the page is told, and when it ends |
| `RouterHistorySpec` (`browser-router`), 2 new | Node.js | `Router.back` with and without the entry of the list |
| `router.spec.mjs`, 1 new | three browsers | `Router.back` on the browser's own history: twice in one moment, Forward afterwards, another search than it was |

## 2. Nothing else changed

| Check | Result |
|---|---|
| all suites on the JVM and Node.js, with `testFull` | passed |
| `tier1Check`, 99 checks | 0 failed on every backend |
| `tier0Check`, `scanCheck`, `sampleCheck`, `markupCheck`, `rulesCheck`, `siteCheck` | passed |
| `npm/browser-tests` | 219 tests, 0 failed |
| `scripts/verify-compatibility.sh` against 1.0.0, 1.1.0 and 1.1.1 | 31 checks, 0 failed |

## 3. Two decisions that the tests made

The address changes when the page is there and not with the click. With the click the address line would name a page that a
slow server has not shown yet, and a failure would have to take it back.

`Router.back` compares addresses, and not only whether there is an entry before: `history.back()` alone leads out of the
application where the form was opened from a mail, and into another form where two were opened in a row.

## 4. Not covered

Safari and phones. How far something other than the window is scrolled is the host's to remember, `scala-ee-remote`'s player
for one.
