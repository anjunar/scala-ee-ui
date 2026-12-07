# Phase UI2: working plan

| | |
|---|---|
| Status | In progress, 2026-12-07. A working note, not a report; `docs/ui2/report.md` is the report. Reached: Tier 1 for the three backends (99 checks each, below), B-UI3 (47 of 49, 2 intended), B-UI4 (below), the ported suites (101 green, 1 pending), Playwright 58 of 58 in Chromium and Firefox. Open: the breadth (router, viewport, controls, WebAuthn, forms) |
| Order | the owner, through the coordinator: drive everything except the ORM; UI2, then UI3. Commits only on his word |
| Exit (22.1) | Tier 1 for the three browser backends; the ported suites and the Playwright suite; B-UI3, B-UI4 |

## Where the code comes from

scalajs-ui 1.1.7 (commit bd67654) is only read. The starting point is S1's copy (`spikes/s1-cursor`), whose core has
no cursor in any component or DSL signature any more (E-UI6). Its files are copied into this repository (Q-UI2) and
adapted: packages, the kernel classes deleted in favour of the core, state on Scala EE Property (2.0, 5).

| 1.x package | Here |
|---|---|
| `ui.core.component` `AbstractComponent`, `Runtime`, `AbstractCustomComponent`; `ui.core.di`; `ui.core.statement` (but see below); `ui.core.state`; `ui.core.text`; `ui.core.i18n` | the core (UI1) |
| `ui.core.layout`, `ui.core.dsl`, `ui.core.document` | `com.anjunar.scalaee.ui.html` (19.1) |
| `ui.core.render` (nodes, DOM, hydration, guard), `Rendering`, `HydrationBoundary`, `ui.core.async`, `ui.core.context`, `ui.core.request` | `com.anjunar.scalaee.ui.browser` |
| the string nodes, `renderToString`, `SsrTimeoutException`, the server's head sink | `scala-ee-ui-ssr`, `com.anjunar.scalaee.ui.ssr` |

## Decisions taken while building (each goes into the report)

* **D1. Two seams in the core.** The kernel asks the child host to create a child's node
  (`ChildHost.createChild`, default: the component's `createHostNode`), because in the browser the node's kind depends
  on the render (DOM or string) and the host knows it, as 1.x's cursor did. And it asks the host for markers of a
  virtual child (`ChildHost.markers`, `markVirtual`), stored in `AbstractComponent._markers`; `firstPhysicalHost`,
  `physicalHosts`, `nextPhysicalHostAfter`, detach, move and reorder honour them (6.3: "an anchor is a physical host
  like any other"). Every other backend answers no, at the cost of a short walk and one call per virtual mount.
* **D2. Anchor labels.** 1.x labels a virtual component's anchors with its class name. The core's statements have
  other names (`Scope`, `Row`, `Dynamic`); the browser maps them to 1.x's (`ConditionalBody`, `ForeachItem`,
  `DynamicComponentRenderer`) so that B-UI3 holds. The core knows nothing of it.
* **D3. The string backend is its own module**, as 5.1 says. Where 1.x's render package knew both backends
  (`TextAreaContent.attach`, `HostMutationGuard.contains`, `HeadSink.apply`), the node classes answer for themselves.
* **D4. Carried-over files keep 1.x's formatting** (braces, its line breaks), so that a diff against 1.1.7 shows the
  changes and nothing else. New files use the core's style.
* **D5. A keyed entry has no anchors.** 1.x's keyed children were elements without a range of their own, and B-UI3
  needs the same markup. An entry's nodes stand in its parent's run, as a slot's do (`markVirtual` answers `null`);
  position, move and hydration need no anchors for it.
* **D6. A node moves between two HTML hosts in one step** (`ChildHost.movesFrom`): the DOM moves a connected node with
  `moveBefore` or `insertBefore` and keeps its focus, its selection and an iframe's document, which a detach first
  would lose. 1.x's `DomMove.insert` did the same.
* **D7. A move reads the focus and the selection once, and an empty selection once per script run.** 1.x kept them for
  every node it moved (`DomMove.insert`). The kernel now asks the child host once per move or reorder for all the
  nodes that move (`captureFocus`, which 6.5 already names), and places each node without reading anything. The cause
  of the cost: Chromium brings style and layout up to date for every read of a selection that holds no range
  (`DomSelection::rangeCount`, crbug.com/590369), and every move makes them stale again. With the selection read per
  move, moving a row to the front of 10,000 cost 3.4 ms in Chromium; without the read, 62 µs (1.1.7's rebuild: about
  160 µs). Firefox reads a selection without layout. So an empty selection is remembered until the script run ends
  (the next microtask): while a script runs only the script itself can select, the user's selections come in tasks of
  their own, and a move never selects. The one case not kept: a selection the same run makes through the Selection API
  after an earlier move of that run, inside a row that a later move of that run moves. The focus and a text control's
  selection are read for every move; `moveBefore` keeps them anyway. The nodes' own API (`HostElement.insertBefore`,
  `insertChild`) still keeps them per node, as 1.x did.
* **D8. A host is asked before a component leaves its place, and the children follow the nodes.** 1.x checked the
  mutation guard for every host that moves before the first insertion, and kept the children list in step with the
  hosts a backend had already moved when it refused a later one. The kernel asks the host once per component that
  leaves (`checkLeave`, through `checkDetach`): before an unmount, a move, each moving child of a reorder, and the
  `dispose` of a component that is still mounted (the children of a disposed tree are not asked again). A reorder
  tracks its moves in links over the old indices, as 1.x did, so that a refusal leaves the children describing the
  nodes; a child's run that the host refuses half-way goes back before its part that stayed. `foreach` and the keyed
  `foreach` drop a row from their bookkeeping only once it left the tree. Found by 1.1.7's `KeyedReorderSpec` and
  `HostEditingSpec`; Tier 0 is unchanged.
* **D9. Children and `foreach` rows are deques.** An edit at the front of a list shifted three arrays of n elements:
  Property's list, the rows and the kernel's children. 1.x's list was a JS array (`splice`, native). With
  `ArrayDeque` for the kernel's children and the rows, a front edit shifts nothing and a middle edit the shorter half;
  Property's own list is Property's. Firefox's `removeFront` went from 1.14 to 0.49 of 1.1.7 (B-UI4).
* **Claims follow appends.** A mount claims a server node where 1.x's cursor claimed: where it appends to its parent
  while the hydration is open. A component inserted before a later sibling is inserted, as 1.x's `before(node)` was.
* **`checkDetach`**: the child host checks an unmount before anything changes, so that the mutation guard refuses it as
  1.x did (this closed the first open point).
* **Elements** keep `val tagName` and live in one package, `com.anjunar.scalaee.ui.html` (1.x's layout, dsl and document);
  a bound DSL value is written to the innermost element and owned by the innermost component; `TextComponent.bind`
  makes a plain text for a static value, so nothing is registered.

## Findings so far (each goes into the report)

* **Reflection in application modules.** A module whose classes are looked up by Scala EE Reflection (the sample's
  `@RestClient`, Validation's constraints) needs `ScalaEeReflectionPlugin` with the `Annotated` scope; without it the
  lookup fails at run time, not at build time.
* **A Scala.js main gets no arguments.** `markupBench` printed nothing because `Main` looked at `args`; it reads
  `process.argv` now.
* **A-UI4 on Node.js is a V8 heap effect.** S1's corpus on 1.1.7 and on 2.0 performs the same operations with the same
  shifts (counted), and a bare `ArrayBuffer` calibration runs equally fast on both. The ratio of the list edits follows
  V8's young generation: with `--max-semi-space-size=1` both are equal, with 64 2.0 is 2.3 times faster, with the
  default 2.0 is 1.2 to 1.5 times slower. Scala.js 1.23 on S1 changes nothing. B-UI4 is measured in browsers.

* **`style` needs an element in scope.** 1.x's `style { … }` took any component and styled its host; on this kernel only
  an element has a host, so it takes an `ElementComponent`, as the attributes take theirs. Inside an element's block
  nothing changes; a helper that passed `AbstractComponent` along passes the element.

## Tier 1 (18.1, 18.3)

The test kit's portable scenarios (`Scenarios.run`, the same as Tier 0's first part) run through a probe per backend
(`browser-conformance`): the string nodes of a server render on Node.js (`sbt --server tier1Check`), the DOM of a
client render and the DOM a hydration adopted in Chromium and Firefox (`test/tier1.spec.mjs` in the Playwright
suite). The probe reads the native tree back from the backend's own nodes (an `input`'s value, a `button`'s text) and
journals its hosts' operations in the test kit's words; the comment anchors of a virtual component are journaled with
the prefix `anchor`, so that no count sees them. A click is the element's `click()` in the DOM and the handler in a
batch on the server, which has no events; typing sets the value and fires `input`. The browser has no container with
named places and no virtualised list in its core, so the slot and cell scenarios are skipped (18.3). Result: 99
checks, 0 failed, on each of the three backends and in both browsers.

Two checks spoke the headless backend's language and were made portable; Tier 0 stays identical on the JVM, Node.js and
Scala Native:

* "a box's node is in the tree before its block runs" compared the rendered string `box[box]`; it now asks for one
  empty node of the root's kind, whatever the backend calls it (`div` in the browser).
* "one detach, one attach" for a move to another host is now "no new node: one detach and one attach, or one native
  move": the DOM moves a connected node in one step (D6). The golden log's line 250 carries the new name.

**T3 in the browser's setters.** Tier 1's guard scenario wants a setter off the UI thread to throw, as the structural
operations do. `ElementComponent`'s attribute, property, style and class writes and `TextComponent`'s text writes now
call `UiThread.check` first. In a page the dispatcher always answers that it is on the UI thread, and the optimizer
removes the check: the linked B-UI4 bundle holds no trace of the guard's message, so B-UI4 is unchanged.

## The ported suites (MS5)

1.1.7's unit suites run in `ssr/src/test` on Node.js with the string backend (`sbt ssrJS/test`): 19 suites, 101 tests
green, 1 pending. The suites keep 1.x's names and assertions; `Ssr` in the tests stands in for 1.x's `SsrCursor`
helpers, a holder with `Equality.never` for 1.x's `setItems`, `own(Subscription.onClose(…))` for `addDisposable`.

* Pending: `KeyedChildren.transferTo` (F29, decided with the controls).
* Not carried over, each with its reason in the suite: `removeDisposable` (the core owns subscriptions and has no
  take-back, M1); the cursor tests "DslLayer.child reuses the content cursor" and "renderInto inserts through the
  resolved cursor once hydration completed" (no cursor, E-UI6; the late insert after a hydration is the Playwright
  suite's "the late content is hydrated and runs too"); the refusal to move a virtual root (the core moves a virtual
  component with its run, 6.3).
* Remote lists go to UI5; 1.x's holder suites are Property's.

## B-UI4 (browser, ES2021, medians of three runs, 2.0 against 1.1.7)

| Measurement | Chromium 153 | Firefox 161 |
|---|---|---|
| leaves: mount, per component | 487 / 665 ns (0.73) | 1540 / 2438 ns (0.63) |
| leaves: unmount, per component | 148 / 193 ns (0.77) | 156 / 1082 ns (0.14) |
| texts: update, per text | 550 / 720 ns (0.76) | 320 / 740 ns (0.43) |
| rows: mount, per row | 2365 / 3888 ns (0.61) | 4858 / 7782 ns (0.62) |
| rows: unmount, per row | 1021 / 3021 ns (0.34) | 950 / 4248 ns (0.22) |
| rows: insertFront | 8.9 / 31.2 µs (0.29) | 12.3 / 27.3 µs (0.45) |
| rows: insertMiddle | 12.4 / 14.6 µs (0.85) | 17.6 / 16.8 µs (1.05) |
| rows: removeFront | 8.9 / 33.4 µs (0.27) | 11.7 / 24.1 µs (0.49) |
| rows: removeMiddle | 29.0 / 152.3 µs (0.19) | 87.3 / 258.6 µs (0.34) |
| rows: moveToFront (1.1.7 rebuilds) | 37.7 / 190.4 µs (0.20) | 102.2 / 302.7 µs (0.34) |
| keyed: mount, per row | 1750 / 2327 ns (0.75) | 4492 / 4392 ns (1.02) |
| keyed: move | 2.66 / 19.50 ms (0.14) | 5.85 / 9.92 ms (0.59) |

Every measurement is at most 1.05 of 1.1.7, and a move is three to five times faster than 1.1.7's rebuild. Before D7 a
move cost 3.4 ms in Chromium; before D9 Firefox's `removeFront` was at 1.14.

## Steps

1. Core seams, Tier 0 identical, B-UI1 rerun.
2. `scala-ee-ui-browser`: nodes, DOM hosts, hydrating hosts with their streams and sessions, elements and DSLs,
   `Rendering`, boundary, fetch, textarea, document head, boot.
3. `scala-ee-ui-ssr`: string nodes and hosts, `UiServer.renderToString(Async)`, request, head sink.
4. The slice (MS4): S1's corpus against 1.1.7 (B-UI3 for the statements); the sample's web view rendered on Node.js,
   hydrated in Chromium and updated; a page of the demo.
5. Breadth: the core's 171 tests on Property, the other modules, the Playwright suite, B-UI4.

## Open points

* 1.x's unkeyed `foreach` over `ReadOnlyProperty[Seq[V]]` (`PropertyForeach`) and `keyedChildren(values)(key)(create)
  (update)` have no counterpart in the core (F29); decided when the controls are ported.
