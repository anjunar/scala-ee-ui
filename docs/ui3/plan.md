# Phase UI3: working plan

| | |
|---|---|
| Status | Done, 2026-12-07. A working note, not a report; `docs/ui3/report.md` is the report |
| Order | the owner, through the coordinator: drive scala-ee-ui, UI3 after UI2 ("dann mal weiter"). Local commits and `publishLocal` without asking; nothing is pushed |
| Exit (22.1) | Tier 1; scala-jfx's suites; JCommander's suites and its native image; B-UI6 |

## Where the code comes from

scala-jfx 0.1.0-SNAPSHOT (`C:\Users\Patrick\IdeaProjects\scala-jfx\scala`) and JCommander
(`C:\Users\Patrick\IdeaProjects\jcommander`) are only read. scala-jfx's sources are copied into this repository and
adapted as 19.2 says; JCommander is copied twice into `pilot/` (ignored by git): `pilot/jcommander-baseline` unchanged,
`pilot/jcommander` changed for this port. The change is `pilot/jcommander.patch` (`diff -ruN` of the two, 23 files);
`pilot/README.md` says how to restore both.

| scala-jfx | Here |
|---|---|
| `scala-jfx-core`: `component`, `layout`, `stage`, `graphics`, `input`, `dsl`, `fx`, `statement`'s JavaFX sources | `scala-ee-ui-javafx`, `com.anjunar.scalaee.ui.javafx` |
| `scala-jfx-core`: `AbstractComponent`, `Runtime`, `SlotComponent`, the statements' kernel, `Context`, `TextValue`, i18n, `UiScheduler`, `UiErrorHandler` | the core (UI1), deleted here |
| `scala-jfx-controls` | `scala-ee-ui-javafx-controls`, `com.anjunar.scalaee.ui.javafx.control` |
| `scala-jfx-richtext`, `scala-jfx-terminal` | `scala-ee-ui-javafx-richtext`, `scala-ee-ui-javafx-terminal` (Q-UI4: here, as modules) |

Sizes, main code: `javafx` 5,978 lines in 37 files (scala-jfx-core: 7,003 in 50), `javafx-controls` 5,187 in 18
(4,961 in 18), `javafx-richtext` 377 in 1 (376), `javafx-terminal` 753 in 2 (752).

## Decisions taken while building (each goes into the report)

* **D1. A JavaFX subscription is owned through an adapter.** `owner.ownFx(subscription)` wraps a
  `javafx.util.Subscription` in Property's and hands it to the core's `own` (13.1). `addSubscription` is gone.
* **D2. The module provides the bridge's scope.** `FxBridgeScope.given` turns the component in scope into the
  `FxScope` that `scala-ee-property-javafx` asks for: it owns through D1, checks the thread through the root's
  environment and reports failures to its `errors` (13.2). JCommander's `ComponentBridge` is deleted.
* **D3. One text path.** `FxTextValue` is what a leading text argument of a JavaFX DSL may be: everything that is a
  text to the core (`TextValue`, its fallback) and a JavaFX `ObservableValue` of one. Where a text is resolved
  (an action, a tooltip, a mapped observable), an observable value is followed by a holder the component owns, so it
  is the core's `ResolvedText`. A setter given an `ObservableValue[String]` writes it with one owned listener, as
  scala-jfx's `subscribe` did, and no holder: the holder and its derived text cost 1.13 to 1.45 times scala-jfx's update
  of 1,000 bound labels (B-UI6, F5). `applyTo` writes a plain value once, owns a subscription for a holder, and checks
  the thread before each write (T3).
* **D4. Sources accept holders; the statements forward to the core.** `foreach`, `foreachIndexed` and `dynamic` take a
  holder (a `ReadOnlyListProperty`, `-SetProperty`, `-MapProperty`, a keyed `ReadOnlyProperty[Seq[V]]`) and go to the
  core's statements directly; scala-jfx's forms over an `ObservableList`, an `ObservableValue` of a sequence and a
  plain `Seq` stay beside them (13.2, the table's third row).
* **D5. The root and its environment.** `FxRuntime.mountRoot(component, environment)` for a tree without a window of
  its own, `FxRuntime.launch(..., environment = ...)` for an application; `openStage` mounts detached and so shares its
  owner's environment (6.6). `FxEnvironment(i18n, errors, checkThreads)` builds a `UiEnvironment` with the FX
  dispatcher.
* **D6. The headless kernel suites check no thread.** scala-jfx's kernel suites ran on the test's thread and its kernel
  checked none; `TestRoot` mounts with `checkThreads = false`. The guard itself is Tier 1's (T3).
* **D7. A host's attach is all or nothing.** The core takes back what was attached and nothing else, as the browser's
  and the headless hosts do; scala-jfx's test host failed after attaching, and its move-rollback test now fails
  before.
* **D8. An action's text is resolved per control.** An `Action` bound to a button and a menu item resolves its text in
  each control's tree: a message follows that tree's language, an observable lives as long as the control.
* **D9. Cells on the core's cell contract.** `CellMountHost` keeps its two modes on the core's `CellMount` and takes
  the core's `CellRenderer` (6.8); `ListView.cells(renderer)`, `TableColumn` and the tree controls pass theirs.
* **D10. A replaced caption closes its subscription** (M1): the tooltip's `bindCaption` closes the previous one.
* **D11. Holder overloads and two-way binding.** Every setter that took an `ObservableValue` gained an overload for a
  `ReadOnlyProperty` (55 of them), without the defaults of the originals so that overload resolution stays
  unambiguous; `bindValue` takes a `Property` beside a JavaFX property (13.2, 19.2 step 4).
* **D12. An event handler runs in its tree's batch** (9.4): what it writes reaches each listener once, after it
  returns, as UI2's DOM handlers do.
* **D13. A bound selection survives a change of the items.** JavaFX delivers a `Moved` step and a permutation of the
  mirror as a removal and an addition; between the two the selection model drops the row. `ListView` and `TableView`
  register a listener ahead of the control's and one behind it; while the change is delivered, the selection's
  listener writes nothing to the bound property, and after it the bound item is selected again at its new index, or,
  if it is gone, the property takes the model's selection.
* **D14. Tier 1 on JavaFX through a probe** (18.3): `FxProbe` in `javafx-controls`' tests, with journalled boxes,
  leaves, buttons, a text field, a `BorderPane` for slots and a `ListView` with a fixed-cell skin for cells.

## Findings (each goes into the report)

* **F1. 13.2's selection guard covered one control.** "scala-jfx guards a bound selection against the resets that list
  changes cause" held for `TableView`'s cursor only. A `ListView` over a holder lost a moved row's selection
  (`SelectionMoveSpec`: `("b", 2)` where `("c", 0)` was expected). D13 fixes it for both.
* **F2. 19.2 understated JCommander's first step.** "The dependency, the imports, and its `ComponentBridge`" was not
  all. JCommander's i18n was a lexical `I18nRuntime`; on the core it is the root's, so the window takes it from its
  environment, `Main` passes the runtime to `FxRuntime.launch`, and a five-line `RuntimeTexts` keeps its
  `message.text` and `resolveNow` (the core's need a component, JCommander's code had a runtime). A message's `text`
  is a holder now, so 15 places that chained JavaFX's `flatMap` over texts became `computed` blocks. Smaller: the
  core's `ReadOnlyProperty` where a JavaFX `ObservableValue` was (`.get`), `FxEnvironment.defaultErrors` for
  `UiErrorHandler.Default`, `Context` from the core's package, two stale `TextValue` imports.
* **F3. The pilot behaves as the baseline.** Both: 127 tests passed and the same one canceled (the SFTP suite's symlink test, which
  cancels itself where this machine creates no symbolic links), `cdiValidate` with 103 beans, the native image built and its smoke test passed (a listing and a copy
  through the native engine).
* **F4. JCommander's native build needs cmake from its own tool folder.** `buildWindowsNative` looks for `cmake` on
  the path; `CMAKE=…\jcommander\target\native-tools\cmake-3.31.6-windows-x86_64\bin\cmake.exe` in the environment of
  the sbt server finds it. A restarted server forgets it.

* **F5. A holder behind a JavaFX observable is the one cost B-UI6 found.** The first run (13:05, three alternating
  rounds on the P-cores) put the port at 1.00 of scala-jfx in the mount, the update with layout and the table, and
  at 1.06 in JCommander's first window, but at 1.21 in the update of 1,000 labels bound to JavaFX properties (0.461
  against 0.380 ms; per round 1.13 to 1.45). Each such label followed its property through a holder and a derived
  text (`holderOf`, `computed`), three listeners where scala-jfx had one. With D3's direct listener the second run
  (13:13) has the row at 0.81 (per round 0.78 to 1.00). Labels bound to Property's holders, measured beside it, update
  in 0.338 ms, as fast as the port's JavaFX row (A-UI6).

## Tier 1 (18.1, 18.3)

`sbt --server "javafx-controls/testOnly *Tier1Spec"`: 114 checks, 0 failed, on the FX thread; the log is
`target/tier1-javafx.log`. More than the browser's 99, because the JavaFX probe has slots and cells.

## B-UI6 (medians of three alternating rounds, P-cores; the logs are `bench/results/`)

| Row | Run 1, scala-jfx / port | Run 2, scala-jfx / port | Run 2 ratio |
|---|---|---|---|
| mount 10k labels | 172.9 / 172.6 ms | 172.3 / 174.6 ms | 1.01 |
| update 1k bound labels | 0.380 / 0.461 ms | 0.414 / 0.335 ms | 0.81 |
| update 1k + layout | 3.46 / 3.45 ms | 3.30 / 3.26 ms | 0.99 |
| update 1k holder labels (port only) | — | — / 0.338 ms | — |
| table 10k scroll | 626.7 / 626.6 ms | 624.5 / 622.9 ms | 1.00 |
| JCommander first window (5 starts) | 205 / 218 ms | 207 / 217 ms | 1.05 |
| JCommander working set, private | 125.2, 160.0 / 125.5, 160.3 MiB | 125.3, 160.5 / 125.4, 160.1 MiB | 1.00, 1.00 |

Run 1's first scala-jfx round overlapped another thread's load test until 13:07; its mount round had one outlier of
19.7 s, which the median does not see. The other rows of run 1 agree with run 2.

## Steps

1. `scala-ee-ui-javafx`: the kernel classes out, the package moved, the environment in, the holder overloads.
2. `scala-ee-ui-javafx-controls`, `-richtext`, `-terminal`.
3. scala-jfx's suites ported and green; Tier 1 on JavaFX; the selection test of 13.2.
4. JCommander's pilot: built, its suites, its native image.
5. B-UI6.

## Open points

None for UI3.
