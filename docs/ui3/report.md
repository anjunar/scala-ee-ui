# Phase UI3: JavaFX

| | |
|---|---|
| Status | Done, 2026-12-07. Product code, not a spike. Committed locally; nothing is pushed or published |
| Exit (ARCHITECTURE 22.1) | Tier 1; scala-jfx's suites; JCommander's suites and its native image; B-UI6 |
| Code | `javafx/`, `javafx-controls/`, `javafx-richtext/`, `javafx-terminal/`, `javafx-bench/`; `bench/b-ui6.ps1` and `bench/b-ui6.pl`; `spikes/b-ui6-baseline/`; `pilot/` (the patch and its README; the two copies of JCommander are not in the repository) |
| Working note | `docs/ui3/plan.md` holds every decision (D1 to D14) and every finding (F1 to F5) in full; this report sums them up |
| Answer | **The exit is reached.** Tier 1 on JavaFX: 114 checks, none failed. **scala-jfx's suites**: all 73 tests ported, with two new ones 75, none failed. **JCommander** on the port: 127 tests passed and one canceled, as on scala-jfx; `cdiValidate` with 103 beans; the native image built and its smoke test passed. **B-UI6** holds: every row at most 1.05 of scala-jfx (mount 1.01, update of bound labels 0.81, table scroll 1.00, JCommander's first window 1.05 and its memory 1.00), after one fix that the first run asked for (F5). **A-UI6 holds**: labels bound to holders update as fast as labels bound to JavaFX properties |

## 1. What was built

| Module | Main code (lines, files) | From | What it is |
|---|---|---|---|
| `scala-ee-ui-javafx` | 5,978, 37 | scala-jfx-core (7,003, 50) without its kernel | the node, region, pane, stage, scene and popup components; the capability DSL, styles, layout constraints, events, drag and drop; `FxRuntime`, the FX dispatcher and the environment; the bridge's scope; the statements over JavaFX's lists beside the core's |
| `scala-ee-ui-javafx-controls` | 5,187, 18 | scala-jfx-controls (4,961, 18) | every control wrapper, the cells on the core's cell contract, the selection adapters, menus, dialogs, actions |
| `scala-ee-ui-javafx-richtext` | 377, 1 | scala-jfx-richtext (376, 1) | the incubator's rich text area with syntax styling |
| `scala-ee-ui-javafx-terminal` | 753, 2 | scala-jfx-terminal (752, 2) | a terminal emulator and its view |
| `javafx-bench`, `spikes/b-ui6-baseline` | 230, 1; generated | new | B-UI6: one program, on the port and on scala-jfx |

Richtext and terminal live here as modules outside 1.0's promise, as Q-UI4's answer says, so that JCommander's build
holds no UI library. They needed nothing but the packages: both depend on the controls only.

## 2. Checks

| Check | Result |
|---|---|
| `javafx/Test/testFull` | 43 tests in 10 suites, 0 failed |
| `javafx-controls/Test/testFull` | 25 tests in 10 suites, 0 failed; among them Tier 1 and the selection test of 13.2 |
| `javafx-richtext/Test/testFull`, `javafx-terminal/Test/testFull` | 2 and 5 tests, 0 failed |
| Tier 1, `javafx-controls/testOnly *Tier1Spec` | 114 checks, 0 failed, on the FX thread; log `target/tier1-javafx.log` |
| JCommander, `pilot/jcommander`: `Test/testFull`, `cdiValidate`, `nativeImageSmoke` | 127 passed, 1 canceled; 103 beans, 0 errors; `JCommander.exe` built, smoke test passed. The baseline gives the same three answers |
| B-UI6, `bench/b-ui6.ps1` | section 5 |

The core's Tier 0 and the browser's checks are unchanged by this phase: the core gained nothing.

## 3. Tier 1 and scala-jfx's suites

Tier 1 runs the test kit's portable scenarios through `FxProbe`: journalled boxes, labels, buttons and a text field,
a `BorderPane` for slots and a `ListView` with a skin of fixed cells for the cell scenarios, mounted in a scene on the
FX thread. 114 checks, more than the browser's 99, because JavaFX has slots and cells to check.

scala-jfx's 21 suites kept their names and assertions. Its kernel suites still run here, against the core through
JavaFX's hosts, on a test root that checks no thread (D6). One test changed its expectation: a move whose attach
fails now fails before anything is attached, since an attach is all or nothing on every backend (D7). Two tests are
new: Tier 1, and `SelectionMoveSpec`, which 13.2 asked for and which failed first (F1).

## 4. JCommander

The pilot is a copy of JCommander's working tree; the checkout is only read. `pilot/jcommander.patch` is the whole
change, 23 files:

* the dependency on `scala-ee-ui-javafx-controls`, `-terminal`, `-richtext` and Property 1.0.0-SNAPSHOT;
* the packages, `com.anjunar.scala.jfx` to `com.anjunar.scalaee.ui.javafx`, and the DSL layer, i18n and `Context`
  from the core;
* `ComponentBridge` deleted, its given imported from the module (13.2);
* the language: JCommander's i18n was a lexical `I18nRuntime`; now it is the root's, given to `FxRuntime.launch`, and a
  five-line `RuntimeTexts` keeps JCommander's `message.text` and `resolveNow`;
* 15 chains of JavaFX's `flatMap` over texts became `computed` blocks, since a message's text is a holder now;
* smaller: `.get` on a `ReadOnlyProperty`, `FxEnvironment.defaultErrors`, two stale imports.

19.2 said the first step was "the dependency, the imports, and its `ComponentBridge`". The language and the texts are
more than that (F2); the second step, the 96 conversions, was not taken: they compile as they are.

Both copies, unchanged and ported, give the same answers: 127 tests passed, the same one canceled (the SFTP suite's
symlink test, which cancels itself where this machine creates no links), 103 beans, and a native image whose smoke
test lists a folder and copies a file through the native engine.

## 5. B-UI6

`bench/b-ui6.ps1` runs one program twice: `javafx-bench` on the port and `spikes/b-ui6-baseline` on scala-jfx
0.1.0-SNAPSHOT from `~/.ivy2/local`, whose source `bench/b-ui6.pl` writes from the port's; only the imports and the
root's mount differ. Each JVM runs alone, pinned to the P-cores (0xFFFF, 16 processors), GraalVM 25.0.4.1 with
`-Xms1g -Xmx1g`, three rounds in alternating order; a row is the median of the rounds' medians (each over 10 to 200
repetitions after as many warm-ups). JCommander's two native images start five times each, alternately, with a new
config file in a temp folder and two folders to show; the time is until the process has a main window, the memory is
read three seconds later. The logs are `bench/results/b-ui6-run1.txt` and `-run2.txt`.

| Measurement | scala-jfx | port | Ratio | Ceiling |
|---|---|---|---|---|
| Mount of 10,000 labels into a root in a scene, with one CSS and layout pass | 172.3 ms | 174.6 ms | 1.01 | 1.10 |
| Update of 1,000 labels bound to JavaFX properties | 0.414 ms | 0.335 ms | 0.81 (per round 0.78 to 1.00) | 1.10 |
| The same, with a CSS and layout pass | 3.30 ms | 3.26 ms | 0.99 | 1.10 |
| Scroll through a `TableView` of 10,000 rows, three bound cells and one plain per row, a page at a time (500 scrolls and layouts) | 624.5 ms | 622.9 ms | 1.00 | 1.10 |
| JCommander, native image: time to its first window | 207 ms | 217 ms | 1.05 (run 1: 1.06) | 1.10 |
| JCommander: working set / private bytes after 3 s | 125.3 / 160.5 MiB | 125.4 / 160.1 MiB | 1.00 / 1.00 | 1.10 |
| *A-UI6:* update of 1,000 labels bound to Property's holders | — | 0.338 ms | 0.82 of scala-jfx's row above; 1.01 of the port's | — |

**B-UI6 holds**, every row at most 1.05 (and 1.06 for the first window in the first run). It did not at first (F5): the first run, before D3's direct listener, put the
update of the labels bound to JavaFX properties at 0.461 ms against 0.380, 1.21 (per round 1.13 to 1.45), every other
row at 1.00 to 1.06. A label followed its property through a holder and a derived text, three listeners where
scala-jfx had one. A setter now writes an observable string with one listener, and the row went to 0.81.

**A-UI6 holds**: a label bound to a holder updates as fast as one bound to a JavaFX property on the port, and faster
than scala-jfx's. The bridge is not in the way of setters, cells (the table's bound cells) or tables.

Two caveats. The time to the first window is the time until Windows reports a main window for the process; it says
nothing of the first frame's content, which both builds draw from the same code. And scala-jfx's numbers of the
update row scatter from 0.33 to 0.42 ms between rounds, the port's from 0.32 to 0.36; the ratio per round is the
honest range.


## 6. Decisions and findings

The plan has each in full. In short:

| | What | Why |
|---|---|---|
| D1 | a JavaFX subscription is owned through `ownFx` | 13.1: Property's `Subscription` is the handle |
| D2 | the module provides the bridge's scope | 13.2; JCommander's bridge goes |
| D3 | one text path; an observable string reaches a setter through one listener | the core's `ResolvedText` where a text is resolved; B-UI6 where it is only written |
| D4 | the statements take holders and go to the core; scala-jfx's forms over JavaFX's lists stay | 13.2's third path |
| D5 | `FxRuntime.mountRoot`, `launch(environment = …)`, `FxEnvironment` | 6.6 |
| D6 | the kernel suites check no thread | scala-jfx's kernel checked none; T3 is Tier 1's |
| D7 | a host's attach is all or nothing | the core takes back only what was attached |
| D8 | an action's text is resolved per control | each control's tree has its own language |
| D9 | `CellMountHost` on the core's `CellMount` and `CellRenderer` | 6.8 |
| D10 | a replaced caption closes its subscription | M1 |
| D11 | 55 setter overloads for holders, `bindValue` over a `Property` | 13.2, 19.2 step 4 |
| D12 | an event handler runs in its tree's batch | 9.4, as UI2's DOM handlers |
| D13 | a bound selection survives a change of the items | 13.2; F1 |
| D14 | Tier 1 on JavaFX through `FxProbe` | 18.3 |

Findings:

* **F1. The selection guard of 13.2 covered one control.** A `ListView` over a holder lost a moved row's selection;
  D13 guards `ListView` and `TableView` alike.
* **F2. JCommander's first step was larger than 19.2 said:** the language and the texts (section 4).
* **F3. The pilot behaves as its baseline** (section 4).
* **F4. JCommander's native build needs cmake from its own tool folder**, through `CMAKE` in the sbt server's
  environment (`pilot/README.md`).
* **F5. A holder behind a JavaFX observable cost 1.13 to 1.45** of scala-jfx's update of 1,000 bound labels; D3's
  direct listener removed it (section 5).

## 7. What follows

* **UI4**: the neutral `scala-ee-ui-forms`; the browser's forms rebuilt on it; scala-reflect leaves the build.
* **UI5**: `scala-ee-ui-rest` on the JAX-RS client.
* JCommander itself moves when its owner says so: `pilot/jcommander.patch` is the change, and its second step (the
  conversions) can follow line by line.
