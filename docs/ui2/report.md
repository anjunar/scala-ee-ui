# Phase UI2: the browser

| | |
|---|---|
| Status | Done, 2026-12-07. Product code, not a spike. Committed locally; nothing is pushed or published |
| Exit (ARCHITECTURE 22.1) | Tier 1 for the three browser backends; the ported suites and the Playwright suite; B-UI3, B-UI4. The breadth: router, viewport, controls and WebAuthn; the forms kept compiling on their old binding (2.0, 19.2) |
| Code | `browser/`, `ssr/`, `browser-testkit/`, `browser-conformance/`, `browser-webauthn/`, `browser-router/`, `browser-viewport/`, `browser-controls/`, `browser-forms/`, `markup/`, `sample/web/`, `browser-tests/` with `npm/browser-tests/`, `browser-bench/`; the build in `build.sbt` |
| Working note | `docs/ui2/plan.md` holds every decision (D1 to D11 and the named ones) and every finding in full; this report sums them up |
| Answer | **The exit is reached.** Tier 1: 99 checks, none failed, on the string, DOM and hydrating backends, in Chromium and Firefox. **B-UI3**: 47 of 49 states identical to 1.1.7, 2 different as intended. **B-UI4**: every measurement at most 1.05 of 1.1.7 in Chromium and Firefox, a move three to five times faster than 1.1.7's rebuild. **The ported suites**: 406 tests in 65 suites on Node.js, none failed, none pending. **Playwright**: 76 of 76 (38 tests in Chromium and Firefox). Tier 0 is unchanged: one log of 1,072 lines, identical on the JVM, Node.js and Scala Native. The forms found one bug in the browser module, fixed (section 6). Nothing reopens a decision of the architecture; 5.1 is made more precise (D10, D11) |

## 1. What was built

| Module | Main code (lines, files) | From | What it is |
|---|---|---|---|
| `scala-ee-ui-browser` | 4,200, 58 | 1.1.7's core without its kernel (12.1) | DOM nodes and hosts, the hydrating hosts with their claim streams and sessions, the HTML elements and their DSLs (`com.anjunar.scalaee.ui.html`), the document head, `Rendering`, the boundary, fetch, the mutation guard, the boot |
| `scala-ee-ui-ssr` | 550, 8 | 1.1.7's string nodes | the string backend, `UiServer.renderToString(Async)`, the request, the server's head sink |
| `scala-ee-ui-browser-testkit` | 216, 1 | 1.1.7's test cursors, without a cursor | test nodes with 1.x's `TestHostElement` API and a test root for the breadth's suites on Node.js (D10) |
| `scala-ee-ui-browser-webauthn` | 1,280, 37 | 1.1.7 | the passkey ceremony and its JSON |
| `scala-ee-ui-browser-router` | 1,541, 16 | 1.1.7 | routes, loaders, links and outlets |
| `scala-ee-ui-browser-viewport` | 1,121, 4 | 1.1.7 | windows, overlays, notifications |
| `scala-ee-ui-browser-controls` | 10,275, 77 | 1.1.7 | tabs, carousel, calendar, tables, data grid, virtual lists; the contract of a remote list (D11) |
| `scala-ee-ui-browser-forms` | 4,260, 81 | 1.1.7 | the form controls on their old binding, scala-reflect 1.1.5, until UI4 |
| `markup`, `browser-conformance`, `browser-bench`, `browser-tests`, `sample/web` | 417, 344, -, 697, 399 | S1, U0, new | B-UI3, Tier 1, B-UI4, the Playwright suite's application, the sample's web view |

Two seams entered the core (D1): the child host creates a child's node and gives a virtual child its markers. The core
knows nothing else of the browser; the scans pass unchanged.

## 2. Checks

| Check | Result |
|---|---|
| `sbt --server tier0Check` | the log of 1,072 lines identical to the golden on the JVM, Node.js and Scala Native |
| `sbt --server tier1Check` | the string backend: 99 checks, 0 failed |
| `sbt --server markupCheck` | B-UI3: 47 of 49 states identical to 1.1.7, 2 intended (F8: the rows' positions come from the children list; the core's row class is `Row`, its anchors keep 1.x's name, D2) |
| `sbt --server sampleCheck` | 21 checks, 0 failed, on the JVM and Node.js, the same log |
| `sbt --server scanCheck` | the core and the test kit name no toolkit type and nothing of Remote; the core depends on Property alone; the sample's shared module names no type of Scala EE UI |
| `Test/testFull` of `ssr`, `browser-webauthn`, `-router`, `-viewport`, `-controls`, `-forms` | 406 tests in 65 suites, 0 failed (section 4) |
| Playwright, `npm/browser-tests`, Chromium and Firefox | 76 of 76: the core fixture 19 tests, Tier 1 2, the moves 3, the statements' late mounts 2, the router 5, the forms 2, the sample 2, the demo 3, each in both browsers |
| B-UI4, `browser-bench` with `u0/bench/tools/browser.mjs` | section 5 |

## 3. Tier 1

The test kit's portable scenarios run through a probe per backend: the string nodes of a server render on Node.js, the
DOM of a client render and the DOM a hydration adopted in Chromium and Firefox. 99 checks, none failed, on each. Two
checks spoke the headless backend's language and were made portable; Tier 0 stayed identical. The browser's setters
call `UiThread.check` first (T3); the optimizer removes it in a page, B-UI4 is unchanged.

## 4. The ported suites

| Module | Suites | Tests | Against 1.1.7 |
|---|---|---|---|
| `ssr` (1.x's core suites) | 19 | 102 | all but five, each with its reason in the suite: `removeDisposable` (M1), two cursor tests (E-UI6), the refusal to move a virtual root (6.3), `KeyedChildren.transferTo` (F29) |
| `browser-webauthn` | 4 | 16 | all |
| `browser-router` | 9 | 43 | all; `AsyncHydrationSpec`'s nine tests are five Playwright tests that check the same on real server nodes |
| `browser-viewport` | 3 | 18 | all |
| `browser-controls` | 21 | 180 | all |
| `browser-forms` | 9 | 47 | all; `InputSpec`'s two hydration tests are Playwright tests |

The suites keep 1.x's names and assertions. What changed in them is the binding's API (Property's list has `snapshot`,
`size` and `add` where 1.x's had `toSeq`, `length` and `+=`) and the root's environment, which carries the i18n
runtime that 1.x provided in a compose.

## 5. B-UI4

Medians of three runs, ES2021, 2.0 against 1.1.7, the same programs (U0's) on both:

| Measurement | Chromium 153 | Firefox 161 |
|---|---|---|
| leaves: mount, per component | 0.73 | 0.63 |
| leaves: unmount, per component | 0.77 | 0.14 |
| texts: update, per text | 0.76 | 0.43 |
| rows: mount, per row | 0.61 | 0.62 |
| rows: unmount, per row | 0.34 | 0.22 |
| rows: insertFront / insertMiddle | 0.29 / 0.85 | 0.45 / 1.05 |
| rows: removeFront / removeMiddle | 0.27 / 0.19 | 0.49 / 0.34 |
| rows: moveToFront (1.1.7 rebuilds) | 0.20 | 0.34 |
| keyed: mount, per row / move | 0.75 / 0.14 | 1.02 / 0.59 |

The absolute numbers are in the plan. Two decisions made the difference: D7 (a move reads the focus and the selection
once; before it a move cost 3.4 ms in Chromium, after it 62 µs) and D9 (children and rows are deques; Firefox's
`removeFront` went from 1.14 to 0.49).

## 6. Decisions and findings

The plan has each in full. In short:

| | What | Why |
|---|---|---|
| D1 | the child host creates a child's node and marks a virtual child | the node's kind depends on the render, which the host knows, as 1.x's cursor did |
| D2 | anchors keep 1.x's labels | B-UI3 |
| D3 | the string backend is its own module | 5.1 |
| D4 | carried-over files keep 1.x's formatting | a diff against 1.1.7 shows the changes only |
| D5 | a keyed entry has no anchors | 1.x's markup |
| D6 | a node moves between two HTML hosts in one step | focus, selection and an iframe survive |
| D7 | a move reads focus and selection once | Chromium's layout for every empty selection read |
| D8 | a host is asked before a component leaves; the children follow the nodes | 1.x's `KeyedReorderSpec` and `HostEditingSpec` |
| D9 | children and rows are deques | front edits |
| D10 | hydration is tested in a browser, the module suites run on a test kit | there is no cursor to make nodes up |
| D11 | the remote list's contract is the controls', its REST loader UI5's | the controls need no HTTP |
| F29 | nothing enters the core: an unkeyed `foreach` over a sequence is `dynamic`, `keyedChildren` is the keyed `foreach` with a holder per row, `transferTo` had no caller | the core stays small |
| Lists | `TableColumns` validates before it writes; `ListDataSource.changesOf` maps one step to 1.x's change and everything else to a `Reset`; the DSLs take a `ReadOnlyListProperty` | Property's list is final and reports after the write |
| `Equality.never` | where 1.x wrote with `setAlways` or derived without a cache | every write reached the observers in 1.x |
| Edit model | a disposed cell ends an edit only while it shows the session's item | Property delivers after the write (ADR-P03) |
| Forms | the forms' own changes (plan) | |

Findings, beyond those the plan names for the slice (Reflection in application modules, a Scala.js main's arguments,
A-UI4 as a V8 heap effect, `style` on an element):

* **A guard flag around one's own write does not survive a batch.** A DOM event's handler runs in the tree's batch
  (9.4), so a listener runs after the flag is down. In the forms, `Control`, `ComboBox` and `ImageCropper` wrote with
  such a flag; they now write in a batch and skip their own listener's pending delivery (Prop. 10.4). Nothing else in
  the ported modules has the pattern (`RemoteListProperty.updatingItems` is a reentrancy check and stays).
* **A `<textarea>`'s content was claimed in one of two places.** `html.TextArea` attached its value adapter and claimed
  the server's content; the forms' `TextAreaInput` only attached, and the end of the hydration found the server's text
  unclaimed. The first forms test in a real browser found it. Both now go through
  `ElementComponent.claimTextAreaContent`, as both went through 1.x's `Cursor.claimTextAreaContent`.

## 7. What follows

* **UI3**: scala-jfx onto the core, the pilot JCommander.
* **UI4**: the neutral `scala-ee-ui-forms`; the browser's forms are rebuilt on it and scala-reflect leaves the build.
* **UI5**: `scala-ee-ui-rest` on the JAX-RS client, with the REST loader of a remote list.
