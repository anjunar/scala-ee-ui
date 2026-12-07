# Phase UI1: the common core

| | |
|---|---|
| Status | Done, 2026-12-07, up to the owner's part (a commit, on his word). Product code, not a spike. |
| Exit (ARCHITECTURE 22.1) | `scala-ee-ui-core` and `scala-ee-ui-testkit`: the kernel, the statements, `Context`, `TextValue` and i18n, the environment and the dispatcher; the headless backend; the scenarios of 18.2. The sample application's shared module. Tier 0 passes with the same logs on the JVM, Node.js and Scala Native; B-UI1, B-UI2; the scans |
| Code | `core/`, `testkit/`, `conformance/` (the Tier-0 program and B-UI1's benchmark), `sample/shared/` (the sample's shared module), `sample/check/` (its check program); the build in `build.sbt` and `project/Scans.scala` |
| Answer | **The exit is reached.** Tier 0: 157 checks, none failed, one log of 1,072 lines identical on the JVM, Node.js and Scala Native. **B-UI1 is met on the JVM** (median 0.92 of scala-jfx's mount, budget 1.10); Node.js and Scala Native have their first UI1 numbers, which are now the baseline. **B-UI2**: all nine counts of 17.2 are exact checks of Tier 0. **The scans** pass: the core and the test kit name no toolkit type, no JVM-only API and nothing of Remote; the core depends on Property alone; the sample's shared module names no type of Scala EE UI. The sample's check passes 21 checks with the same log on the JVM and Node.js. Ten findings (F20 to F29), none of which reopens a decision; three of them correct the draft (6.7, 8.4, 6.8). |

## 1. What was built

The kernel is S2's port of scala-jfx onto Property (E-UI5), brought to draft 0.4 and completed by what S2 left out: i18n, the dispatcher's tasks and timers owned by components, cells, the value control, `Context.require`, the keyed form for sets and maps. Nothing of scala-jfx or scalajs-ui was changed; what came from them is copied with its provenance in a comment, as 19 has it (carried over, not reimplemented).

| File (`core/src/main/scala/com/anjunar/scalaee/ui/…`) | Lines | Taken from | What UI1 changed against S2 |
|---|---|---|---|
| `component/Host.scala`, `AbstractComponent.scala`, `SlotComponent.scala` | 29, 148, 34 | S2 (scala-jfx) | nothing |
| `component/Runtime.scala` | 408 | S2 (scala-jfx) | the message of a host that takes no children names the child (18.2) |
| `component/UiEnvironment.scala` | 58 | S2, 6.6, 10.1 | `UiDispatcher.interval`; `i18n` with the default `I18nRuntime.Identity`; `run(where)(task)` sends a failure to the error handler; `executionContext` runs each continuation in a batch and reports its failure (T2, T6) |
| `component/UiThread.scala` | 41 | new (10.1) | `check` (T3), `runLater`, `schedule`, `interval`: owned by a component, skipped once it is released, run in a batch (T5, T6) |
| `component/ValueControl.scala` | 20 | new (9.2) | `value` and `bindValue`, owned by the control |
| `component/CellMount.scala` | 91 | scala-jfx `CellMountHost` (6.8) | declarative and bound content as a detached slot of the list; writes the cell's place only when it changes |
| `context/Context.scala` | 58 | S2 | `require`, which names the key and the component when no ancestor provides it |
| `dsl/DslLayer.scala` | 62 | S2 | `render(component)(body)` for a component's own composition (8.1 D9) |
| `statement/Statements.scala` | 232 | S2 | `foreach` over a `SetProperty` and a `MapProperty` (keyed, 6.7) |
| `text/TextValue.scala` | 66 | S2, scala-jfx | `resolve(value)(using owner)`: a message is static under `I18nRuntime.Identity` and reactive under a catalogue (9.1) |
| `i18n/I18nModel.scala`, `I18nInterpolator.scala` | 71, 139 | scala-jfx, unchanged but the package | the `i18n"…"` interpolator and its model |
| `i18n/I18n.scala` | 303 | scala-jfx's runtime, on Property | `MessageCatalog`, `PluralRule`, `I18nResolver`, `I18nRuntime` (`Identity`, `apply`, `managed`); `RuntimeMessage.text` and `resolveNow` through the root's runtime |

The test kit (`testkit/`, 1,851 lines) holds the manual dispatcher with virtual time (scala-jfx's `ManualUiScheduler` behind `UiDispatcher`), the headless backend (nodes with sibling links that record every native operation; boxes, a box that pins a child, leaves, buttons, a text field, a frame with two slots, a virtualised list with cells, a hydration boundary, and adoption of prerendered nodes), its DSL, the probe of 18.3 with the headless probe, the runner, and the scenarios: `Scenarios` (the portable suite of 18.2, written against `ProbeDsl` only, so that Tier 1 runs it unchanged) and `HeadlessScenarios` (what needs the headless backend itself: pinning, detached roots with a place of their own, adoption, B-UI2's counts, the compile-time rules).

The build has the rows of 5.3: the core, the test kit and the conformance program for the JVM, Scala.js and Scala Native, the sample and its check for the JVM and Scala.js. Property's JVM and Scala.js rows come from `~/.ivy2/local` (1.0.0-SNAPSHOT); its Scala Native rows are not published (XR-UI1), so the Native rows compile Property's core sources from the neighbouring folder, read-only, and are not published themselves. Validation, JAX-RS and the JSON mapper have no Native rows, so the sample has none either.

| Check | What it does |
|---|---|
| `sbt --server tier0Check` | links the conformance program for the JVM, Node.js (`fastLinkJS`) and as a Scala Native binary (`release-fast`, F7), runs each and compares the log with `conformance/golden/tier0.log`; fails on a difference or on a line with `FAIL` |
| `sbt --server kernelBench` | B-UI1 on the three platforms (`fullLinkJS`), logs in `target/bench/` |
| `sbt --server scanCheck` | the scans of 5.3 and 18.4 (section 5) |
| `sbt --server sampleCheck` | the sample's check on the JVM and Node.js; fails on `FAIL` or when the two logs differ |

Scala Native needs `$env:LLVM_BIN = 'C:/Program Files/LLVM/bin'`.

## 2. Tier 0: the same behaviour on three platforms

| Platform | Runtime | Log |
|---|---|---|
| JVM | Oracle GraalVM 25.0.4.1 | 1,072 lines, identical |
| Node.js | v26.4.0, Scala.js 1.23.0 | 1,072 lines, identical |
| Scala Native | 0.5.13, Windows, immix | 1,072 lines, identical |

The golden file was written from the JVM's run and read line by line before it became the reference. 39 scenarios, 157 checks, none failed. Every scenario of 18.2 is there:

| Group | Scenarios |
|---|---|
| Lifecycle | mount order (entered, attached, composed, `afterCompose`; a virtual child's children in the host); rollback of a failing `compose` with the cleanup failure attached; unmount order (one detach, children in reverse, subscriptions last in, first out, a failing cleanup does not stop the next); `dispose` twice and DSL calls on a released component |
| Composition | position through nested virtual components with insertions in the middle; a foreign child in a `foreach` (F8); slots (emptied before filled, control flow inside, a second child refused, `top` in a box in a frame refused and rolled back); a host that rejects a child names both; move (component, children, subscriptions and binding kept; across context values refused); reorder with a pinned child; detached children with context through the owner; context through virtual components and slots, `require` |
| Control flow | `when` and `whenElse` (tear down before build; a change and its reversal in one batch mount nothing); `foreach` with the five steps and three steps in one delivery; `setAll` with a small diff (F20); `foreachIndexed`; the keyed form, a set and a map; `dynamic`; releasing a statement |
| Binding | one way; a batch (one native write with the net value, the handler sees the old native state); both ways on `ValueControl` (adopts the source, an edit writes it, nothing echoes); text as a `String`, a holder, a message and a holder of messages, with a change of locale that rewrites the translated texts and nothing else; a message under the identity runtime registers nothing |
| Cells | declarative content rebuilt per item, bound content one write per cell, steps passed to the list without a diff, a change outside the view builds nothing, an empty cell, release with the list |
| Threads | the guard (a mount and a bound setter off the UI thread throw); the guard off; `runLater` in a batch, an interval and a timer in virtual time, stopped with their component; failures of `runLater` and of a `Future` continuation reach the root's error handler and nothing else |
| Adoption | a host with prerendered nodes hands them out in order; after completion nothing is adopted and an unclaimed node is a fault; a mismatch is reported with its path and a boundary builds its range anew while its siblings stay adopted; a mismatch outside a boundary fails the mount |
| Release | after the root is unmounted, writes to every holder it used and the passing of time reach nothing (B-UI9) |
| B-UI2 | section 4 |
| Compile-time rules | `spacing` compiles inside a box and not inside a frame; a slot outside a frame, a cell outside a list, `leaf(42)` and `leaf(Property(42))` do not compile; both forms of `dynamic` and the keyed `foreach` compile as designed, the block form over components does not (F3, decided: section 6) |

Threads are simulated by a flag of the manual dispatcher, so that the log is the same on every platform; real threads are the backends' (UI3 to UI6). The compile-time rules run `typeCheckErrors` inside each platform's compiler.

## 3. B-UI1: the kernel alone

Method: S2's benchmark (E-UI5), on the product's headless backend, 10,000 components, medians of 20 runs after 20 warm-up runs. The JVM against scala-jfx's kernel (`spikes/s2-baseline`, rerun today), four rounds in which the two programs alternate, plus three earlier runs of the new kernel; the raw output is `docs/ui1/b-ui1-runs.txt`. No JMH: the numbers give orders of magnitude and ratios, not the third digit (F21). The new kernel's nodes carry the fields of slots and adoption and are heavier than the baseline's, so its memory numbers are conservative.

**JVM, against scala-jfx's kernel (the budget: at most 1.10):**

| Per component or row | scala-jfx 0.1.0-SNAPSHOT | New kernel | Ratio |
|---|---|---|---|
| Mount 10,000 leaves | 73 to 78 ns, one run 29 (median 74) | 59 to 74 ns, one run 110 (median 68) | **0.92** (median), 0.80 to 1.49 |
| Unmount them | 14 to 16 ns | 13 to 18 ns | about 0.95 |
| Allocation on mount | 461 B | 373 B (one run 409) | 0.81 |
| Retained while mounted, nodes included | 438 B | 366 B | 0.84 |
| Retained without the native nodes | about 400 B (k: the baseline's node is about 40 B) | 286 B (a node alone retains 80 B) | about 0.7 |
| Mount a `foreach` of 10,000 rows | 3,334 to 3,660 ns | 56 to 155 ns | 0.02 to 0.04 (F1) |
| Reverse it (one permutation) | 204 to 279 ns | 144 to 222 ns | about 0.7 |
| Unmount it | 25 to 27 ns | 22 to 26 ns | about 0.9 |
| Mount 10,000 leaves bound to a holder each | — | 74 to 93 ns; a write 23 to 27 ns; unmount 12 to 14 ns | new measure |

**Node.js and Scala Native (17.2: this first measurement of UI1 is the baseline; later phases stay within 1.10 of it):**

| Per component or row | Node.js | Scala Native | S2, for comparison (Node.js, Native) |
|---|---|---|---|
| Mount 10,000 leaves | 126 to 134 ns | 118 to 119 ns | 129 to 132, 109 to 113 |
| Unmount them | 22 to 27 ns | 21 to 24 ns | 22 to 24, 21 to 24 |
| Mount bound leaves; a write; unmount | 330 to 441; 60 to 69; 25 to 32 ns | 157 to 159; 43; 21 to 22 ns | — |
| Mount a `foreach` of 10,000 rows | 401 to 448 ns | 200 to 206 ns | 413 to 439, 191 to 200 |
| Reverse it | 675 to 709 ns | 329 to 341 ns | 676 to 738, 321 to 330 |
| Unmount it | 46 to 49 ns | 81 to 91 ns | 43 to 45, 78 to 86 |

The leaf mount on Scala Native is 5 to 9 % above S2's (F22); everything else is within the noise of S2's numbers.

## 4. B-UI2: targeted updates, as counts

Each row of 17.2's table is an exact check of Tier 0 (`HeadlessScenarios`, group "Targeted updates, as counts"), on the operations the headless backend records:

| Event (17.2) | Measured |
|---|---|
| A write to a holder bound to *k* native properties | *k* = 3: three writes, nothing else |
| A handler that writes five holders feeding one derived text | one write, with the net value (`"150"`) |
| A write that leaves the net value equal | none |
| A setter given a plain value | one write at composition (in the golden log); no listener |
| `when` changes | three nodes created and attached on true, the two topmost detached on false; nothing outside |
| One row inserted into a rendered list of 10,000 | the row's three nodes created, three attaches, no detach, no move |
| `Moved(from, to)` | one `moveChild`, nothing else |
| A sort, `Permuted` (the first 20 rows reversed) | 19 moves, nothing created or detached |
| The keyed form: a key remains and its value changes | one write; the component stays |

A recycled cell in bound mode (B-UI8's unit) is checked the same way: ten cells that move by one row are ten writes, nothing built.

## 5. The scans

`scanCheck` reads every class file of the core and the test kit (constant pool: class entries, the descriptors of name-and-type entries, and every descriptor and signature) and refuses a type outside the module itself, Scala EE Property, Scala's library and the parts of the JDK that Scala.js and Scala Native also provide: `java.lang`, `java.util`, `java.math`, `java.io.Serializable`. It refuses `scala.scalajs`, `scala.scalanative`, `java.lang.reflect` and any type of `com.anjunar.scalaee.ui.remote` (B-UI10) explicitly. It lists every JDK type used.

| Scan | Result |
|---|---|
| `scala-ee-ui-core`: 105 class files, 288 referenced types, 34 from the JDK | passes; the JDK types are `java.lang` (boxes, exceptions, `Class`, `Runnable`, `invoke` for lambdas and string concatenation), `java.util` (`Arrays`, `IdentityHashMap`, `Objects`, `NoSuchElementException`, `regex.Matcher`) and `java.math` (F25) |
| `scala-ee-ui-testkit`: 56 class files, 261 types, 25 from the JDK | passes |
| The core's JVM row depends on | `scala3-library_3`, `scala-library`, `scala-ee-property_3`: nothing else (5.3) |
| `scala-ee-ui-sample`: 9 class files | no reference to a type of Scala EE UI outside its own package (5.3: a view model names no UI type) |

That no JVM-only API is used in shared code is shown by linking: the core, the test kit and the conformance program link for Scala.js and Scala Native and run there (section 2).

## 6. Decisions UI1 took within the draft

* **F3: `dynamic` keeps both forms.** The component form `dynamic(holderOfComponents)` keeps 1.x's name; the block form over components does not compile, which is harmless because it is of no use. A compile-time check holds it (section 2).
* **The probe is wider than 18.3's sketch.** `ProbeDsl` has `environment`, `button`, `field` (a `ValueControl[String]` bound both ways), `leaf[T]` with any `TextValue` (a `String`, a holder, a message), `edit`, `advance` (virtual time), `offUiThread`, `journal` (the native operations in one vocabulary: `create`, `attach`, `move`, `detach`, `text`, `slot`, `adopt`, and the backend's own), `RootOptions` (i18n, the guard), and `reset` on `BackendProbe`. Without them the binding, text, thread and B-UI2 scenarios could not be written against the probe. 18.3 is updated.
* **`UiEnvironment.i18n` defaults to `I18nRuntime.Identity`.** A tree without catalogues pays nothing: a message is its source text, a plain value without a listener (checked in Tier 0). 6.6 is updated.
* **The scope of the scans includes `java.math`** (F25).
* **The headless backend's button has `enabled`**, and a disabled button raises no event, as a toolkit's does; the sample needs it for 8.4's "Add is enabled when the draft is valid".

## 7. The sample's shared module (22.4)

`sample/shared/` is the task board of 8.4 and names no type of Scala EE UI:

* `Task` (a title and a done flag as holders) and `TaskBoard`, the view model: `draft`, `tasks`, `open`, `canAdd`, `add`, `remove`.
* `TaskForm`, the validated form: `@NotBlank @Size(max = 80)` on the title, `@Size(max = 400)` on a note, Scala EE Validation's constraints on Property holders. `draft` is a `TaskForm` and not a bare `Property[String]`, because 22.4 asks for a validated form (F26).
* `TaskApi`, the REST interface: a `@RestClient @Path("/api/tasks")` trait of Scala EE JAX-RS with `list`, `create`, `update`, `delete`, each a `Future`; `TaskData`, the server's shape of a task; `TaskSync`, which keeps a board in step with the server and runs its continuations on the executor it is given, the root environment's `executionContext` (10.1, T2).

Reflection describes every class of the module (its default scope), so that Validation reads the constraints and JAX-RS's client finds the trait's proxy shape.

`sample/check/` renders the board on the headless backend through a view written in the headless DSL, in the shape every platform's view has (8.4: a field bound to the draft with live validation's messages under it, Add bound to `canAdd`, the count, the list with a Remove per row), and checks: the first render; typing, adding and the cleared form; live validation of a title that is too long (one message, Add disabled, a disabled button raises nothing); the model's own writes (a task done is one write, the count; Remove takes the row); the validator on the form as a server would call it; the REST interface made into a proxy by JAX-RS's client with the JSON mapper (every problem of a trait would be reported there, RS 11.3); and `TaskSync` against an in-memory implementation of the trait, whose answers reach the board only when the UI thread is free and then in a batch. 21 checks, none failed, the same log on the JVM and Node.js.

## 8. Findings

| Id | Finding | Consequence |
|---|---|---|
| F20 | **`ListProperty.setAll` delivers a small diff.** A reload of `[a, b, c, d, e]` as `[a, b, x, d, e, f]` arrives as `Replaced(2,[c],[x]) Inserted(5,[f])`, and the plain `foreach` rebuilds two rows; only a list with nothing in common arrives as the removal of all and the insertion of all. S2's F6 described an earlier state; 9.3 already said it right, 6.7 did not | 6.7 corrected; the keyed form remains the tool for a source that is a whole sequence |
| F21 | **B-UI1 on the JVM depends on the JIT's profile of the text path.** With S2's warm-up the leaf mount is 59 to 74 ns (one run 110) against scala-jfx's 73 to 78 (one run 29). When the bound leaves were warmed up in the same loop, the static leaf measured 93 to 98 ns in three runs; the baseline was not measured that way, so this is no ratio, but it shows how far one call site's profile moves the number. Without JMH the ratio is a direction | B-UI1 is met by S2's method, which the budget names; the benchmark keeps S2's warm-up for the compared measures and warms its new measure apart. A JMH harness, if a later phase needs the third digit |
| F22 | **The leaf mount on Scala Native is 5 to 9 % above S2's.** New in UI1 on that path: the guard of T3 on every setter (`UiThread.check`), which reads the environment and asks the dispatcher | Within 1.10 of S2; by 17.2 UI1's numbers are the baseline from now on. If a backend needs it, the guard can read a flag cached at mount |
| F23 | **A cell's place takes one node.** A bound cell with two leaves is refused (`Slot 'cell' already holds a mounted child.`), as a toolkit's cell graphic takes one node | 6.8 says it: a cell's content is one component, a container for several |
| F24 | **A control writes its value at composition and again when its block binds it**, two native writes on mount when the source's value differs from the control's initial one, because the block runs after `compose` (F5) | Measured with F5 in UI2 (B-UI4); a backend may skip a write equal to the native state |
| F25 | **The core uses `java.math`**: scala-jfx's plural rules count with `BigDecimal` and accept Java's numbers. Scala.js and Scala Native provide `java.math`, so it is no JVM-only API. `java.util.regex` (the placeholders of i18n) is provided by both as well; on Scala.js through JavaScript's regular expressions, which differ in corner cases the placeholder pattern does not use | The scan allows `java.math`; the i18n scenario passes on all three platforms |
| F26 | **8.4 did not compile as written.** `tasks().count(…)`: a `ReadOnlyListProperty` is no Scala collection (Prop. ADR-P07), so it is `tasks().iterator.count(…)`. And 22.4's validated form makes `draft` a form object: the views bind `board.draft.title` | 8.4 corrected |
| F27 | **Live validation validates on creation**, so an empty form shows "must not be blank" before anyone typed | When a message is shown (on touch, on submit) is the forms layer's (UI2, 2.0's 8), not the kernel's; the sample shows all messages on purpose |
| F28 | **A mismatch outside a boundary takes the adopted root down with the mount**: the rollback detaches the server's node. The headless hydration no longer reports the unclaimed children of a node the rollback removed | For UI2: a hydration that fails outside a boundary falls back to a client render of the root (12.3), so nothing is left half adopted |
| F29 | **1.x's statements differ from the draft's in two places a migration meets**: 1.x's unkeyed `foreach` over a `ReadOnlyProperty[Seq[V]]`, and `foreachIndexed` with a plain `Int`. The draft has the keyed form for whole sequences and index holders | A migration note for UI2 (19) |

XR-UI1 still holds: Property's Native rows are unpublished. XR-UI5 too: Tier 0's release scenario shows that no write reaches the tree, not that no listener remains.

## 9. What UI1 did not cover

Real threads (simulated by a flag); a real backend and Tier 1 (UI2 to UI6); the sample's view modules (one per platform, in their phases); the sample on Scala Native (its family dependencies have no Native rows); hydration in a browser (S1 and UI2); the memory of whole applications (B-UI6 to B-UI8).

## 10. Reproducing it

```powershell
cd scala-ee-ui
$env:LLVM_BIN = 'C:/Program Files/LLVM/bin'
sbt --server "tier0Check; kernelBench; scanCheck; sampleCheck"
cd spikes\s2-baseline
sbt --server run
```
