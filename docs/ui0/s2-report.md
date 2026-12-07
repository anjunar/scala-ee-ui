# Spike S2: the kernel on Property, on three platforms

| | |
|---|---|
| Status | Done, 2026-12-07. Throwaway code; nothing of it is product code. |
| Asks | A-UI2 (scala-jfx's kernel with the holders exchanged compiles for the JVM, Scala.js and Scala Native and behaves the same on each), A-UI5 (the capability DSL compiles on all three), the first numbers of B-UI1 (ARCHITECTURE 21.2, 17.2, 22.1) |
| Code | `spikes/s2-kernel` (the kernel, the headless backend, the scenarios, the benchmark); `spikes/s2-baseline` (scala-jfx's kernel, unchanged, on the same kind of headless container) |
| Answer | **A-UI2 holds.** **A-UI5 holds for what S2 can test** (its second half, the compile time of large vocabularies, stays with S3 and S4). **B-UI1 is met on the JVM** with room: the new kernel is faster and smaller than scala-jfx's. S2 found one defect of scala-jfx's kernel that the new kernel corrects: a list of n rows costs O(n²) to mount. |

## 1. What was built

The kernel of scala-jfx, ported onto Scala EE Property and freed of every JavaFX type. It is about 1,000 lines against about 1,250 for the same parts of scala-jfx (the component package, the statements, `Context`, `TextValue`, `DslLayer`).

| File (`kernel/src/main/scala/com/anjunar/scalaee/ui/…`) | Lines | Taken from | What changed |
|---|---|---|---|
| `component/Host.scala` | 29 | scala-jfx `HostNode`, `ChildHost` | `adoptChild` (6.4); `pinnedChild` and `captureFocus` replace the JavaFX focus code of `Runtime` |
| `component/UiEnvironment.scala` | 26 | new (6.6) | `UiDispatcher`, `UiErrorHandler`, `UiEnvironment` with T3's guard and `dispatch` = `Property.batch` |
| `component/AbstractComponent.scala` | 148 | scala-jfx `AbstractComponent`, `AbstractCustomComponent` | Property's `Subscription` in `own`; nullable parent; environment and root host; the dispose order unchanged |
| `component/SlotComponent.scala` | 34 | scala-jfx `SlotComponent` | getter and setter of a `HostNode` instead of a JavaFX property |
| `component/Runtime.scala` | 404 | scala-jfx `Runtime` | `mountRoot` (6.6), adoption (6.4), the thread guard (T3), the index hint (finding F1), a virtual detached root refused (F2); the focus helpers gone |
| `context/Context.scala` | 49 | scala-jfx `di/Context` | none but the nullable parent |
| `text/TextValue.scala` | 44 | scala-jfx `text/TextValue` | `ReadOnlyProperty` for `ObservableValue`; a plain value still registers nothing |
| `dsl/DslLayer.scala` | 55 | scala-jfx `dsl/DslLayer` | `root` added |
| `statement/Statements.scala` | 205 | scala-jfx `Condition`, `Foreach`, `DynamicComponentRenderer`; scalajs-ui `KeyedChildren` | on Property: `when` and `dynamic` observe a holder; `foreach` applies `ListStep`s; `foreachIndexed` hands out index holders; the keyed form keeps a key's component |

The conformance program (`conformance/`, about 800 lines) is a headless backend, whose nodes have DOM-like sibling links and record every native operation, nineteen scenarios, and the benchmark. Property comes from `~/.ivy2/local` for the JVM and Scala.js (1.0.0-SNAPSHOT); for Scala Native, whose rows Property does not publish yet (XR-UI1), its core sources are compiled from the neighbouring folder, read-only.

## 2. A-UI2: the same behaviour on three platforms

`sbt s2Check` links the program for the JVM, for Node.js (Scala.js, `fastLinkJS`) and as a Scala Native binary, runs it on each and compares each log with `golden/kernel.log`. The golden file was written from the JVM run and then read line by line; it is right (section 2.1).

| Platform | Runtime | Log |
|---|---|---|
| JVM | Oracle GraalVM 25.0.4.1 | 470 lines, identical |
| Node.js | v26.4.0, Scala.js 1.23.0 | 470 lines, identical |
| Scala Native | 0.5.13, Windows, immix | 470 lines, identical |

Nineteen scenarios, 75 checks, none failed:

| Scenario (section) | What it shows |
|---|---|
| Mount order (6.3) | `A, when{B}, foreach{C1, C2}, D` gives the physical order A B C1 C2 D; a `when` and a `foreach` that turn empty and full again insert at the right place |
| Nested virtual components (6.3) | a `when` in a `foreach` in a `when`: every node lands after its row; the outer `when` removes and rebuilds all |
| `whenElse` (6.7) | the old branch is detached before the new one is created |
| `foreach` on steps (6.7) | `Inserted`, `Removed`, `Replaced`, `Moved` (one native move, nothing rebuilt), `Permuted` (sorted with one move), three steps in one delivery, `setAll`, `clear` |
| `foreachIndexed` (6.7) | removal, insertion and move renumber through the holders; no row is rebuilt |
| Keyed `foreach` (6.7) | keys that remain keep their nodes, a changed value reaches its row through the holder, duplicate keys are refused |
| `dynamic` (6.7) | the old content goes before the new is created; the component form swaps components |
| `Runtime.move` (6.5) | to another host (detach and attach), within one host (one move), a virtual component's nodes in order; a move across different context values is refused and changes nothing |
| `reorderChildren` (6.5) | a rotation is one move, a reversal of six is five, a pinned child never moves |
| Slots (6.2) | a slot is emptied before it is filled; a filled slot refuses a second child; `top` inside a box inside a frame is refused (D2) and rolled back |
| Detached children and a bound cell (6.2, 6.8) | the owner's physical children stay as they are; another item in a bound cell is one text write; releasing the owner releases the cell and its listener |
| Rollback (6.5) | a failing block leaves nothing attached; the cleanup failure is attached to the first with `addSuppressed`; a failing `compose` is rolled back |
| Dispose order (6.5) | children in reverse, then own subscriptions last in, first out; a failing cleanup does not stop the next |
| Batch (9.4) | two writes in a handler reach a text once; without the batch twice |
| A plain value (8.4, D4) | registers nothing; a holder registers one subscription |
| Release (M1, M2) | a subtree goes with one native detach; a write afterwards reaches nothing |
| Thread guard (T3) | a mount off the UI thread is refused; with the guard off it is allowed |
| Adoption (6.4) | a server-rendered tree is adopted node by node, nothing created or attached; afterwards new nodes are created |
| Compile-time rules (8.2, D3) | `spacing` compiles inside a box and not inside a frame; `leaf(42)` does not compile |

### 2.1 Reading the golden file

Every native operation in it was checked against the expected one, for example: the sort of `[c, d, e, x, f]` arrives as `Permuted(0,[0,1,2,4,3])`, and the longest increasing subsequence leaves four rows where they are and moves `f` before `x`; the reversal around the pinned row moves the five others and never it; the batch of `add`, `removeAt`, `move` arrives as one delivery with three steps, applied in order.

## 3. A-UI5: the capability DSL

`spacing[C <: AbstractComponent](value: Int)(using scope: C)(using ev: C <:< HasSpacing)` is scala-jfx's pattern. The scenario checks it with `scala.compiletime.testing.typeCheckErrors`, so the check runs inside each platform's compiler: it compiles inside a box, it does not compile inside a frame, on all three. What S2 cannot say is how quickly Android's and UIKit's larger vocabularies compile; that stays with S3 and S4, as 21.2 already has it.

## 4. B-UI1: first numbers

Method: the same benchmark on both kernels, 10,000 components, medians of 20 runs after 20 warm-up runs, nodes included; three runs each, the range is given. No JMH: the numbers are for orders of magnitude and ratios, not for the third digit. Scala.js is `fullLinkJS`, Scala Native `release-fast` without LTO. The new kernel's nodes are heavier than the baseline's (they carry the fields of slots and of adoption), so its numbers for memory are conservative.

**JVM, against scala-jfx's kernel (the budget: at most 1.10):**

| Per component or row | scala-jfx 0.1.0-SNAPSHOT | New kernel | Ratio |
|---|---|---|---|
| Mount 10,000 leaves | 72 to 73 ns | 60 to 68 ns | 0.82 to 0.94 |
| Unmount them | 14 to 16 ns | 12 to 14 ns | about 0.9 |
| Allocation on mount | 461 B | 373 B | 0.81 |
| Retained while mounted (after GC, rough) | 438 B | 366 B | 0.84 |
| Mount a `foreach` of 10,000 rows | 3,210 to 3,467 ns | 57 to 114 ns | 0.02 to 0.03 (F1) |
| Reverse it (one permutation) | 227 to 280 ns | 139 to 183 ns | about 0.6 |
| Unmount it | 25 to 26 ns | 22 to 23 ns | about 0.9 |

**Node.js and Scala Native (B-UI1: this is the baseline later phases must keep within 1.10):**

| Per component or row | Node.js | Scala Native |
|---|---|---|
| Mount 10,000 leaves | 129 to 132 ns | 109 to 113 ns |
| Unmount them | 22 to 24 ns | 21 to 24 ns |
| Mount a `foreach` of 10,000 rows | 413 to 439 ns | 191 to 200 ns |
| Reverse it | 676 to 738 ns | 321 to 330 ns |
| Unmount it | 43 to 45 ns | 78 to 86 ns |

Allocation and retained size are measured on the JVM only; Node.js and Scala Native have no per-thread allocation counter, and their memory is part of B-UI6 to B-UI8 with real backends.

## 5. Findings

| Id | Finding | Consequence |
|---|---|---|
| F1 | **scala-jfx's kernel mounts a list of n rows in O(n²).** `nextPhysicalHostAfter` finds a parent's index among its siblings by a linear search, once per mount. At 10,000 rows that is 3.3 µs per row on the JVM instead of 0.06, and it grows with the square: 100,000 rows would take seconds. scala-jfx has the defect today; the spike did not change scala-jfx. The new kernel keeps each component's index from its last mount, move or reorder as a hint, checks it in constant time and searches only when it is stale | The hint is part of the kernel (6.3 in draft 0.3). Removing rows far from their hint still searches; a maintained index would make that constant too, to be decided by UI1's measurements. scala-jfx could take the same correction before UI3, on the owner's word |
| F2 | A virtual detached root that is no slot would put its children's nodes into the owner's host in scala-jfx, and anchor them at the owner's first child. No caller does it: every detached root there is a slot or a node. The new kernel refuses it with a message | 6.2 in draft 0.3: a detached root is a node or a slot |
| F3 | `dynamic(component: ReadOnlyProperty[AbstractComponent])` wins overload resolution against `dynamic[V](value)(body)` when V is a component, so `dynamic(holderOfComponents)(c => …)` does not compile. The two other forms compile as designed | A small question for UI1: keep it (the body form is pointless for components) or name the component form differently. Not put to the owner now |
| F4 | A context function `AbstractComponent ?=> Unit` stored in a parameter of type `(AbstractComponent ?=> Unit) \| Null` or in an `Option` is applied at once by Scala 3, with whatever component is in scope. The statements wrap such blocks in a function | A rule for authors of DSL members (19.1's rule set): a block is stored as `() => Component` or as a context function type, never inside a union or an option |
| F5 | The DSL block of a component runs after its node is attached (scala-jfx's order: 6.5's steps 2 and 3). A server-rendered or JavaFX tree does not mind; a browser applies the writes to an attached element. Within one task the browser lays out once, so this is a question of measurement, not of correctness | Measured in UI2 with B-UI4 before anything changes |
| F6 | `ListProperty.setAll` arrives as `Removed` of all and `Inserted` of all, so a `foreach` rebuilds every row; Property's choice, consistent with its steps | None for the kernel: the keyed form is the tool when rows should survive a new sequence (6.7 says so) |
| F7 | Scala Native links in debug mode by default; the benchmark needs `release-fast` (link time about 5 s here) | Recorded for UI1's build |

## 6. Deviations from the API draft of 6.1

The spike follows scala-jfx where 6.1 simplified, and these go into draft 0.3: `createHostNode(): HostNode | Null` instead of `createHost(): Option[HostNode]` (no allocation per mount, as in scala-jfx); `own` returns the subscription; `ChildHost` has `pinnedChild` and `captureFocus`, which 6.5 describes in words; `UiEnvironment` has `checkThreads` and no i18n yet (i18n was not in S2's scope).

## 7. What S2 did not cover

Hydration in a browser and the cursor (S1); i18n; real threads (the dispatcher is simulated, so T3 is checked as a rule and not under a second thread); a real backend, cells on a toolkit, and the memory of whole applications (UI2, UI3, B-UI6 to B-UI8); the compile time of large vocabularies (S3, S4).

## 8. Reproducing it

```powershell
cd scala-ee-ui\spikes\s2-kernel
$env:LLVM_BIN = 'C:/Program Files/LLVM/bin'
sbt --server "s2Check; s2Bench"
cd ..\s2-baseline
sbt --server run
```

`s2Check` writes `target/s2/kernel-<platform>.log` and fails on any difference from `golden/kernel.log` or on any line with `FAIL`; `s2Bench` writes `target/s2/bench-<platform>.log`.
