# E-UI27 — 1.2: what a page remembers, and a display that hands over

Kind: experiment and build, 2026-12-22. ARCHITECTURE 12.9 and 16.6. The part of package R5 of the plan for Scala EE Remote that
belongs here; who keeps it, encrypts it and builds the page again is the repository `scala-ee-remote` (E-R5), where the whole
way is tried with servers that stop and start.

Setup: as in E-UI26.

## 1. The checks

| Check | Where | What it shows |
|---|---|---|
| `PageMemorySpec` (6, `forms`) | JVM, Node.js | `remembered` with and without a memory; a value that is not there any more; components that share a name; one that comes later; every given `Remembered` reads what it wrote, and nothing else |
| `FormEntriesSpec` (6, `forms`) | JVM, Node.js | entries in the controls of the next page; a model that has changed, taken over and discarded; a form that is saved and stays open; forms with names, and a model that is loaded later; secrets, also of a control that is gone |
| `FormNoticeSpec` (6, `browser-forms`) | JVM, Node.js, and once more as a page on a server (`remote-suites`) | the notice and its texts in German, what it offers when, the mark on the form, two forms over one type, which fields are secret |
| `PagingTextsSpec` (1, `browser-controls`) | JVM, Node.js | the pager in the page's language |
| `resume.spec.mjs` (11, `scala-ee-remote`) | three browsers | `Handover`: values, passwords, the cursor, the selection, scroll positions; a page whose form comes 300 ms later without a gap on the screen |

## 2. Nothing else changed

| Check | Result |
|---|---|
| all suites on the JVM and Node.js, with `testFull` | passed |
| `tier1Check`, 99 checks | 0 failed on every backend |
| `tier0Check`, `scanCheck`, `sampleCheck`, `markupCheck`, `rulesCheck`, `siteCheck` | passed |
| `npm/browser-tests` | 219 tests, 0 failed; in a run beside other builds "a fast answer shows nothing" failed once in WebKit, whose answer then took more than the 100 ms after which something shows. Alone it passed 15 times of 15 |
| `scripts/verify-compatibility.sh` against 1.0.0, 1.1.0 and 1.1.1 | 31 checks, 0 failed |

## 3. What an existing application notices

Nothing, with one exception: the pager's words are messages now. An application whose catalogue already had a translation of
"Previous", "Next" or "No items" for texts of its own sees it in the pager too. Without one they are English as before.

A form's fields have three members more (`Control.isSecret` and what stands behind it), which add no field to a public trait
(`docs/compatibility.md`).

## 4. Not covered

Safari and phones. A `PageMemory` in a page of the browser's own, over `sessionStorage`, is possible and was not built.
