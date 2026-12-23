# E-UI24 — 1.2: declared listeners, neutral events and fields

Kind: experiment and build, 2026-12-22. ARCHITECTURE 16.3. Package R2 of the plan for Scala EE Remote. Its done: the forms'
suites run on the remote backend, arrow keys in a text field inside a table stay with the text field, and every page in the
browser behaves as before.

Setup: Windows 11, Oracle GraalVM 25, Node.js 26.4.0, sbt 2.1.2, Scala 3.9.0, Scala.js 1.23.0; Chromium, Firefox and WebKit as
Playwright 1.63 drives them. Other builds ran on the machine, so this file has no times.

## 1. The suites

| Suite | Where | What it shows |
|---|---|---|
| `EventRuleSpec` (14, `ssr`) | JVM, Node.js | what each part of a rule lets through and does, a rule that follows a property, `declare`, how a browser's event reads |
| `RemoteEventSpec` (16, `remote`) | JVM, Node.js | an event is one message with its whole way; a rule goes out once; the arrow key in a table's text field; what a stranger sends against the rules; stop, the window, a late `preventDefault()`, disabled controls, a select's options, radio groups, fields without a listener; the keys of tabs and combo box, sorting by a click and by keys, router links |
| the seven suites of the forms (41, `remote-suites`) | JVM (40), Node.js | `FormSpec`, `FormBindingSpec`, `FormValidationI18nSpec`, `SelectOptionI18nSpec`, `NativeControlsSpec`, `ComboBoxSpec` and `InputSpec`, unchanged in what they expect, once on the string backend and once on a server's page whose player shows them |
| `MirrorSpec` | JVM, Node.js | its random trees now change rules and listen at the window as well |
| `events.spec.mjs` (17, `npm/browser-tests`) | three browsers, 51 runs | one page twice, in the browser as always and behind a wire of 60 ms each way, with real keys and clicks: the caret and the number of a field in a table, a link with and without a modifier, a carousel, `Escape` for a menu, every kind of field when a form is sent and after a reset, typing while the page answers, a combo box; then what went over the wire |

`remote-suites` is a module of its own that is not published: the forms' models need Reflection's plug-in, whose module list a
linked test program has once.

The browser found a fault that the string backend's nodes had not: a field that neither the page nor the user had written was
empty for the page, instead of what its markup says.

## 2. Nothing else changed

| Check | Result |
|---|---|
| the suites of `browser-controls`, `-forms`, `-router`, `-viewport`, `ssr` on JVM and Node.js | passed |
| `tier1Check`, 99 checks | 0 failed on every backend |
| `markupCheck` | 46 of 49 states as 1.1.7's, 3 intended; 47 of 48 recorded and played as the server render's, 1 intended |
| `tier0Check`, `scanCheck`, `sampleCheck`, `rulesCheck`, `siteCheck` | passed |
| `npm/browser-tests` | 183 tests, 0 failed; 51 of them new, the other 132 as before |
| `scripts/verify-compatibility.sh` against 1.0.0, 1.1.0 and 1.1.1 | 31 checks, 0 failed |

One difference is meant: `ignoreInside` looks for a match between the event's target and the listening element.
`KeyboardEvents` had asked `closest`, which also found an element around the control, so that a carousel inside a
`[role=grid]` did not turn by its keys.

## 3. What it costs

The player with the least that carries its messages is 18.8 KB (gzip, `size-player`, `fullLinkJS`, minified by esbuild),
16.3 before; the budget B-R1 of the plan is 60 KiB. It has the rules, the reporter and the counting of the fields now.

## 4. Not covered

A combo box's list opens where the page puts it, since a page on a server cannot measure yet (R6); the suite clicks its item
by a script there. How often a field's value is sent while the user types is the client's (R3).
