# E-UI29 — 1.2: islands

Kind: experiment and build, 2026-12-22 and 2026-12-23. ARCHITECTURE 16.8. The part of package R7 of the plan for Scala EE Remote that
belongs here; the whole way, with a server, its files and the editor Ember, is tried in the repository `scala-ee-remote` (E-R7).

Setup: as in E-UI25.

## 1. The checks

| Check | Where | What it shows |
|---|---|---|
| `RemoteIslandSpec` (10, `remote`) | JVM, Node.js | properties and events over the wire; an island as a field, with `disabled` and `readOnly` looked at again; the code in the head as long as one island needs it; a long text once and then what is new in it, also in the middle of a character of two units, after the page has changed it, and in forms that no player makes |
| `islands.spec.mjs` (22, `npm/browser-tests`) | three browsers | the same page in the browser's own program and behind a wire: properties, events, the focus, a pause before the value is written down, an element of somebody else's; an island that goes, comes back, or is moved; a program that is there before the page or long after it; style sheets that take their time; a page that a server has rendered; an island without a connection |
| `islands.spec.mjs` (6), `documents.spec.mjs` (8) (`scala-ee-remote`) | three browsers | see E-R7 |

## 2. What the browser tests taught

- **A page focuses with `focus({ preventScroll: true })`.** In Scala.js that is another method than `focus()`, and an element that
  overrides one of them only has half of the calls.
- **An editor measured itself without its styles.** A style sheet that the page adds with the island comes later than the program if
  that one is in the cache already. So an island waits for the sheets of the document. Three seconds are the end of it: a sheet
  that does not come is no reason to show nothing.
- **An element that is moved is disconnected and connected.** An island that ended with the first of the two lost its content whenever the
  page put another element before it. It ends when it is still outside of the document after the turn.
- **An editor that begins anew has no cursor.** The first version handed over the value only, and after a restart the user went on writing before the first word.
  `IslandElement.view` is for that.

## 3. The size

The player has 32.4 KiB with gzip in `scala-ee-remote`, where it had 31.6 before: what is new in a text, the events' details and
the parts of a long message.

## 4. Nothing else changed

| Check | Result |
|---|---|
| all suites on the JVM and Node.js, with `testFull` | 1456 passed |
| `tier1Check`, 99 checks | 0 failed on every backend |
| `tier0Check`, `scanCheck`, `sampleCheck`, `markupCheck`, `rulesCheck`, `siteCheck` | passed |
| `npm/browser-tests` | 294 of 294: 98 tests in each of three browsers |
| `scripts/verify-compatibility.sh` against 1.0.0, 1.1.0 and 1.1.1 | passed for every module, on the JVM and in Scala.js |
