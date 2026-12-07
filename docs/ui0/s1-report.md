# Spike S1: the DSL without a cursor, on scalajs-ui 1.1.7's own tests

| | |
|---|---|
| Status | Done, 2026-12-07. Throwaway code; nothing of it is product code. |
| Asks | A-UI1 (a DSL without a cursor reproduces hydration and every other use of a cursor on 1.x's own suites), A-UI3 (computed positions produce 1.1.7's markup unchanged), the first numbers of A-UI4 (computed positions are not slower than 1.x's cursors) (ARCHITECTURE 7.6, 7.7, 21.2, 22.1, R-UI1, R-UI10) |
| Code | `spikes/s1-cursor`: a copy of scalajs-ui 1.1.7's core (commit bd67654) and of its browser test application, with the cursor removed; `spikes/s1-cursor/compare`: one corpus of trees, compiled against 1.1.7's core as released and against S1's |
| Answer | **A-UI1 holds.** With the cursor gone from every component and DSL signature, all 171 unit tests and all 38 Playwright runs pass, the hydration tests among them, and no case needed a position that the tree does not determine. **The fallback B′ is not needed; Q-UI3 stays C.** **A-UI3 holds for 1.x's anchors:** 46 of 47 markup states of the corpus are identical, and the one difference corrects a defect of 1.1.7 (F8). **A-UI4 on Node.js:** no cost beyond the noise of the measurement; the browser's numbers are B-UI4, a gate of UI2. |

## 1. What changed

The copy is the core module (`scala/scalajs-ui-core`, main and tests) and the core's browser test application (`scala/scalajs-ui-core-browser-tests` and `npm/scalajs-ui-core-browser-tests`), built as 1.1.7 builds them: Scala 3.3.8, sbt 2.0.8, Scala.js 1.22.0, scalajs-dom 2.8.1. The scalajs-ui checkout was only read.

| 1.1.7 | S1 |
|---|---|
| `compose(cursor: Cursor)`, `afterCompose(cursor: Cursor)`, `beforeHostBinding(node, cursor)` | `compose()`, `afterCompose()`, `beforeHostBinding(node)` |
| Blocks `A ?=> Cursor ?=> Unit`; factories `(using AbstractComponent, Cursor)` | Blocks `A ?=> Unit`; factories `(using AbstractComponent)` |
| `DslLayer.render(root, cursor)`, `child(c)(body)(using parent, cursor)` | `DslLayer.render(root)`, `child(c)(body)(using parent)`; `renderInto(target)` unchanged |
| `Runtime.mount(c, cursor, parent, childIndex)` | `Runtime.mountRoot(c, cursor)` for a root; `Runtime.mount(c, parent, childIndex)` below a parent |
| `Runtime.renderToString(cursor => …)`, `renderToStringAsync(cursor => …)` | `renderToString(root)`, `renderToStringAsync(root)` |
| `Runtime.contentCursor` public | `private[ui]` |
| `cursor.isBrowser`, `isHydrating`, `browserUrl`, `asyncContext`, `afterHydration(() => …)`; `Cursor.isBrowser(using Cursor)` | `Rendering.isBrowser`, `isHydrating`, `browserUrl`, `asyncContext`, `afterHydration { … }`, each `(using AbstractComponent)` |
| `DynamicMountPoint` in `Condition`, `Foreach`, `DynamicComponentRenderer`, `FetchComponent` | gone; Runtime derives the position |
| `HeadSink(cursor, head, html)` | `HeadSink(isBrowser, head, html)` |

Outside its render package, 1.1.7's core names `Cursor` on 204 lines: 57 block types, 53 using clauses, 20 overrides of `compose`, `afterCompose` and `beforeHostBinding`. In S1 one public signature keeps a cursor, `Runtime.mountRoot`, and there the cursor is not a position but the render's target: `DomCursor.root(container)`, `HydratingCursor.root(container)`, a `SsrCursor`. Everything else that still names a cursor is `private[ui]` inside `Runtime`, `DslLayer`, `FetchComponent` and `KeyedChildren`. The change touches 70 files of the core, main and tests, with 449 lines added and 471 removed, and one file of the test application, with 31 added and 26 removed; line ends ignored.

## 2. How the cursor is found without the parameter

1.x already stored each component's content cursor (`_contentCursor`). S1 adds one field, `_activeCursor`: the cursor in effect while Runtime works on a component, and `null` otherwise.

| While | The cursor in effect for the component |
|---|---|
| its host is bound (`beforeHostBinding`) | the cursor it is mounted with |
| it composes (`compose`, `afterCompose`) and while the block of `child` runs | its content cursor; during hydration the one that claims the server's nodes in order |
| a hydration boundary's body runs | the isolated cursor of that attempt, on recovery the fresh one |
| `renderInto(target)` runs | the target's resumed content cursor |
| `FetchComponent`'s late first render runs | the cursor captured when it composed |

`Runtime.cursorFor(parent, childIndex)` then answers every mount: the cursor in effect; failing that, with an index, the content cursor placed before the first physical host of the children from that index; failing that, the content cursor (before a virtual component's end anchor, `fresh` after hydration).

This is the same cursor that each caller in 1.1.7 passed. The places 7.7 named first:

| Caller in 1.1.7 | Cursor it passed | S1 |
|---|---|---|
| `DslLayer.child` | the block's cursor, the parent's while it composes | the parent's cursor in effect |
| `Condition`, `DynamicComponentRenderer` (`DynamicMountPoint.appendCursor`) | the composition cursor first, the end cursor afterwards | in effect during compose; content cursor afterwards |
| `Foreach` (`cursorBefore`) | before the first host of `mounted(index)` | before the first host of the children from `index` (F8) |
| `KeyedChildren` | the composition cursor for the first render, `contentCursor` for later ones | the same, derived |
| `FetchComponent` | the initial cursor, captured in compose and used when the future completes | captured with `cursorFor(this)` in compose and put in effect for the late render |
| `HydrationBoundary` | the isolated cursor of `withHydrationBoundary`, handed to the body | put in effect for the boundary while the body runs |
| `TextArea` | its composition cursor's `claimTextAreaContent` and `isHydrating` | `cursorFor(this)` and `Rendering.isHydrating` while it composes |
| `Head` | its `afterCompose` cursor's `isBrowser` | `Rendering.isBrowser` |
| `renderInto` | `contentCursor(target)` | the same, put in effect |

## 3. A-UI1: the suites

| Suite | 1.1.7 in the copy | S1 |
|---|---|---|
| `sbt "scalajs-ui-core/Test/testOnly *"`, 24 suites | 171 passed | 171 passed |
| Playwright 1.63.0, `core.spec.mjs`, 19 tests in Chromium and Firefox | 38 passed | 38 passed |

The Playwright runs are the ones that hydrate in a real browser: textarea hydration that keeps the live value, focus and selection; the hydration boundary with no fault, a failed preflight, a wrong text, a wrong tag and an extra node, each without touching the adjacent fallback; disposing a claimed and a recovered boundary, which cancels the deferred activation; and the server-rendered textarea, with and without JavaScript. WebKit was not run: its browser is not installed here, and installing it is a download.

The tests were adapted by rule: a block loses `Cursor ?=>`, a using clause loses `Cursor`, `compose(cursor)` becomes `compose()`, a root mount becomes `mountRoot`, and a mount with the parent's own cursor becomes `mount(c, parent)`. No expectation changed. Five places handed in a cursor of their own and were rewritten:

* `RuntimeLifecycleSpec`, "DslLayer.child should reuse the content cursor created during mounting", gave `child` a counting cursor. It is now the root's target, every cursor derived from it counts into one counter, and the test still asserts that `child` adds exactly one `sub`.
* `RuntimeLifecycleSpec`'s rollback test mounted with `cursor.sub(root.host)`, a second cursor at the root's position; it now mounts below the root.
* `ForeachChildOwnershipSpec` mounted a stranger with `foreach._contentCursor`; it now mounts below the Foreach.
* `AsyncRenderContextSpec`'s timeout test added pending work through the render's cursor after mounting; the root now adds it through `Rendering.asyncContext` while it composes.
* The test application's `renderArea` mounted a field after the form had composed, through `renderToString`'s cursor; it now mounts it while the form composes. The markup is the same, and its Playwright test passes.

## 4. A-UI3: the markup

`compare/corpus/Corpus.scala` is one program compiled twice: against 1.1.7's core, read from the scalajs-ui checkout, and against S1's. Only a small `Compat` object differs (the block type, the root component, the root mount). Each step prints the server render's markup.

| Scenario | States |
|---|---|
| A static tree: header, heading, section with classes and style, paragraph with mixed text, list, anchor, button, boxes | 1 |
| `when` with a nested `when`, switched in every order | 6 |
| `foreach`: insert, remove, update, add, `insertAll`, `prepend`, remove of a range, `setAll`, `clear`, add | 11 |
| Virtual components nested in `foreach` items, items inserted before and after them | 7 |
| `foreachIndexed`, which rebuilds from the changed index | 4 |
| `keyedChildren` in a composition, and one mounted later and reordered four times | 5 |
| `dynamic`, two swaps | 3 |
| Textareas and a hydration boundary, rendered on the server | 1 |
| `Drawer`, whose slots are filled by `renderInto` during the block | 1 |
| `renderInto` after the composition, with a `when` inside | 3 |
| `FetchComponent`, loaded and failed, rendered asynchronously | 2 |
| A stranger in a `foreach` (F8) | 3 |

Of the 47 states 46 are identical. The one that differs is the stranger's: F8. A-UI3 as 21.2 states it speaks of the new kernel's anchors as runs of nodes; S1 keeps 1.x's comment anchors, so what it shows is that computed positions alone change no markup. The new anchors are UI2's (B-UI3).

## 5. A-UI4: first numbers on Node.js

The same corpus program times the core on the server render's backend, where only the core's own work differs: 10,000 components, medians of 21 runs after 15 warm-up runs, `fullLinkJS`, Node.js v26.4.0. Five runs of 1.1.7 and four of S1's final code, mostly alternating; the table gives the range over them.

| Per component, row or edit | 1.1.7 | S1 |
|---|---|---|
| Mount 10,000 leaves | 1,838 to 2,013 ns | 1,940 to 1,998 ns |
| Unmount them | 265 to 313 ns | 304 to 322 ns |
| Mount a `foreach` of 10,000 rows | 6,397 to 6,801 ns | 6,389 to 6,767 ns |
| Unmount it | 4,192 to 4,437 ns | 4,203 to 4,336 ns |
| Insert a row at the front | 303 to 323 µs | 302 to 311 µs |
| Insert a row in the middle | 211 to 223 µs | 201 to 218 µs |
| Remove the first row | 1,184 to 1,241 µs | 1,187 to 1,214 µs |

The two cores are within each other's spread; unmounting, which S1 did not change, varies as much as mounting. An edit costs the same in both, because the server render's insertion dominates it. A first version of S1, whose helper for the cursor in effect took a closure, mounted rows 5 % slower (7,062 to 7,111 ns); making the helper `inline` removed that (F12). These numbers are for Node.js and the server render. In the browser the DOM and hydration decide, and that is B-UI4, a gate of UI2.

## 6. Findings

S2 ended with F7; these continue the count.

| Id | Finding | Consequence |
|---|---|---|
| F8 | **1.1.7's `Foreach` can put a node and its component in different places.** It places a new item's node by its own list (`mounted`) and the component by the parent's children list. When something else is mounted into the `Foreach`, which P4-3 allows, the two disagree: the children are `a, b, c, stranger`, the nodes `a, b, stranger, c`. S1 derives the node's position from the children list, so both say `a, b, c, stranger` | The kernel's rule in 6.3 already derives positions from the children list; UI1 adds this case as a test. 1.x could take the correction; scalajs-ui was not changed |
| F9 | The third role is asked before there is a content cursor: `HydrationBoundary` captures the server's state in `beforeHostBinding`. S1 puts the mount cursor in effect for the binding | In the target design these questions go to the root's session (12.1), which needs no position at all; nothing to add |
| F10 | `renderToString` took a function of the cursor so that a caller could mount more after the root. One fixture did. Without the cursor the root is passed by name; later work goes into the root's composition or into `renderInto` | 6.6: `renderToString(root)`; a hook after the mount only if UI2 finds a caller that needs it |
| F11 | A difference no test reaches: if a statement's holder changes while the statement itself still composes, S1 mounts at the composition cursor, where 1.1.7's `DynamicMountPoint` had already switched to the end cursor. Holders do not fire when they are registered, and the statements' own blocks are empty | Disappears in the target design, where hosts hold the stream of server nodes (7.6). Noted for UI2's hydration tests |
| F12 | A closure per scope costs about 5 % when rows mount | The kernel's scope helpers are `inline` (UI1) |

## 7. What S1 did not cover

Only the core was copied. The other modules of scalajs-ui (router, forms, editor, bridge, components) still need the same mechanical change (19.1); the editor's toolbar, which stores a cursor and which 7.7 lists as unexamined, is among them, and UI2 reads it first. WebKit (not installed here). Hydration timing in the browser (B-UI4). The target mechanism of 7.6, where hosts hold the stream of server nodes and no cursor exists at all, is UI2's work: S1 proves its precondition, that the cursor is a function of the component in scope.

## 8. Reproducing it

```powershell
cd scala-ee-ui\spikes\s1-cursor
sbt --server "scalajs-ui-core/Test/testOnly *; scalajs-ui-core-browser-tests/fullLinkJS"
cd npm\scalajs-ui-core-browser-tests
$env:EMBER_FIREFOX_CHANNEL = 'moz-firefox'
npx playwright test --project=chromium --project=firefox --reporter=list
cd ..\..
sbt --server "compare-original/run; compare-s1/run"
```

`node_modules` in the npm folder is a junction to the scalajs-ui checkout's, so nothing is downloaded. The two `run`s print the markup on lines that start with `CMP|` and the measurements on lines that start with `BENCH|`; the `CMP|` lines of the two runs differ only in the stranger's state.
