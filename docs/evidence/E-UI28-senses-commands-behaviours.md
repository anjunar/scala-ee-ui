# E-UI28 — 1.3: senses, commands and behaviours

Kind: experiment and build, 2026-12-22. ARCHITECTURE 16.7. The part of package R6 of the plan for Scala EE Remote that belongs
here; the whole way, with a server and a slow network between, is tried in the repository `scala-ee-remote` (E-R6).

Setup: as in E-UI25.

## 1. The checks

| Check | Where | What it shows |
|---|---|---|
| `SensesSpec` (8, `remote`) | JVM, Node.js | size, sight and `measure()` over the wire; the last of each watch in one message; commands after the rest of the batch; the focus of a user who has gone elsewhere; reports of another length, of a watch that is over |
| `RemoteScrollingSpec` (15, `remote`) | JVM, Node.js | a table, a list and a grid that scroll and load; rows of their own heights; the pager only where there is another page; scrolling to a row, also one whose place is not known; the keyboard through rows and cells; columns made wider, moved, fitted; a header that follows |
| `RemoteWindowSpec` (4, `remote`) | JVM, Node.js | a window that is placed, dragged and made larger, an overlay beside its anchor |
| `RemoteEditorSpec` (10, `remote-suites`) | JVM, Node.js | the editors of a table's cells, `comboBox` with one and with several choices, the column menu, the calendar, the tabs |
| `controls.spec.mjs` (3, `npm/browser-tests`) | three browsers | the same controls in a page of the browser's own: the calendar's keys, the column menu, a table's editors |
| `tables.spec.mjs` (7), `windows.spec.mjs` (5), one of `resume.spec.mjs` (`scala-ee-remote`) | three browsers, 100 ms there and back | see E-R6 |

## 2. The memory of a page with a table

`remote/Test/runMain com.anjunar.scalaee.ui.remote.PageMemory`: what one more open page holds on the server after a full
collection, of 60 pages; a table of 5,000 rows and five columns, one of them a link. The rows themselves are shared and count
for none. Oracle GraalVM 25, compressed references. "Before" was measured with the first batch still on its way to the browser,
which is 0.1 MB of the 50 rows.

| | Rows made | Before | Now |
|---|---|---|---|
| scrolls, 620 px high | 18 | 1,005 KB | 406 KB |
| scrolls, 1,200 px high | 30 | 1,599 KB | 603 KB |
| pages of 10 | 10 | 645 KB | 279 KB |
| pages of 25 | 25 | 1,407 KB | 580 KB |
| pages of 50 | 50 | 2,620 KB | 962 KB |
| pages of 50, rows of one height | 50 | 2,618 KB | 922 KB |

What it was made of, by a class histogram (`PageMemory` with a part of a case's name): each cell followed the table's
focus, selection, editing, column width and column order by itself, with a holder and a listener for each; each cell was
an entry of a keyed list; each virtual component had two comments; each element had growable lists for children and classes.

**What is left** is to 0.4 MB the public properties of rows and cells, 160 bytes each. The first version made them on demand,
as `lazy val`, and took 721 KB for the 50 rows. TASTy-MiMa refused it: a `val` of 1.x that becomes a `lazy val` breaks a subclass
of `TableCell` that overrides it. So they are `val` again, and the rest was saved elsewhere: a listener is its own subscription, a cell
registers with one object, a row's component needs no holder. A smaller node in Scala EE Property, whose fields for
failures, limits and bindings most properties never use, would help every application more than anything that is left to do here.

## 3. Two errors of the controls, in a browser too

They are in every release from 1.0.0 on. The new tests found them, and the fixes belong into 1.2 as well.

- The arrow keys of `calendar` into another month left the focus on a day of the old grid's place, so the next key went on from the wrong
  date.
- The menu of a table's columns did not take the focus when it opened, so its keys did nothing until a click.

A third thing is no error and is better now: a table that loads asked again for rows that it had, when it needed the ones
next to them. Those rows were made a second time a moment after they had appeared. It asks for what is missing.

## 4. What the browser tests taught

- **How far a list is scrolled says nothing without the heights of its rows.** The scroll event comes before the
  `ResizeObserver` of the same frame. The page took the new place with the old heights, and a jump to row 3000 ended ten rows further
  on, in Chromium and without a delay in the network only. What was measured goes before what was scrolled.
- **A jump to a row of unknown surroundings needs the browser.** The page does not know how high the rows are that it makes above the wanted
  one. It has the browser bring the row into sight, and once more when the row has its data.
- **The player doubled its size over one line.** `sortBy` on a list brought the whole of the collections: 48.8 KiB instead of 31.6.
  `playerCheck` has a budget and no eye for that; it is worth a look after every package.

## 5. Nothing else changed

| Check | Result |
|---|---|
| all suites on the JVM and Node.js, with `testFull` | passed |
| `tier1Check`, 99 checks | 0 failed on every backend |
| `tier0Check`, `scanCheck`, `sampleCheck`, `markupCheck`, `rulesCheck`, `siteCheck` | passed |
| `npm/browser-tests` | 228 of 228 |
| `scripts/verify-compatibility.sh` against 1.0.0, 1.1.0 and 1.1.1 | 31 checks passed |

`RestSpec` failed twice in a run of all suites at once, with "No CDIProvider found": the container's runtime is found by the
thread's class loader, and an asynchronous test runs on any thread. The suite looks for it at its beginning now.

## 6. What an existing application notices

- A table that loads asks its `RemoteLoader` for the missing rows only, so `index` and `limit` are other numbers than before. No
  loader could count on whole pages before either.

## 7. Not covered

Safari and phones. A touch on a column's handle was not tried apart from what pointer events have in common. Right to left
is covered by the unit tests alone.
