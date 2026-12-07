# Scala EE UI: material

Survey of 2026-12-07. It collects what an architecture for `scala-ee-ui` needs to know; it decides nothing.
Sources read: `scalajs-ui` 1.1.7 (`bd67654`) and its architecture 2.0 (draft 0.3), `scala-jfx` 0.1.0-SNAPSHOT (the folder has
no git repository), `jcommander` as the consumer of `scala-jfx`, and the documents and sources of the Scala EE family as
they stand in the neighbouring folders. The toolchain facts of section 8 were read on the public web the same day. Line
counts are rough counts over `src/main`.

Markers: **(src)** read in source code, **(doc)** read in a document of the project named, **(web)** read on the public
web on 2026-12-07, **(k)** general knowledge that was not re-read. A reading is not an experiment.

## 1. scalajs-ui 1.1.7

Scala 3.3.8, Scala.js only, about 40,000 lines in ten modules, 589 tests in 81 suites and a Playwright suite **(doc)**
(scalajs-ui 2.0, 2.1). What an architecture across platforms has to know about its core (`ui.core`, 7,700 lines):

| Part | What it is **(src)** |
|---|---|
| `AbstractComponent` | One class for every node of the logical tree. `val tagName` decides the kind: an empty name is a virtual component. Fields `_host`, `_parent`, `_children`, `_mountParentHost`, `_contentCursor`, `disposables`, `_contextValues`. Hooks `compose(cursor)`, `beforeHostBinding`, `afterCompose(cursor)` |
| `Runtime` | `mount(component, cursor, parent, childIndex)`: registers the child, claims its host from the cursor (`claimElement(tag)`, `claimText`, and for a virtual component `claimRange` or `adoptRange`), creates a sub-cursor, composes, rolls back on failure. `unmount`, `move` (rejects a move that would change effective context values), `reorderChildren` (longest increasing subsequence), `renderToString`, `renderToStringAsync` |
| `Cursor` | One trait with four implementations: `DomCursor` (creates nodes), `SsrCursor` (creates string nodes), `HydratingCursor` (567 lines: walks the server's nodes and claims them), `DeferredHydrationCursor` (defers insertions until hydration has completed) |
| `HostElement`, `HostNode`, `TextNode`, `CommentNode`, `VirtualRange` | The node abstraction shared by DOM and SSR. An element is addressed by a tag string and string attributes. A virtual component owns a range between two comment anchors, `<!--ui:Label:start-->` and `<!--ui:Label:end-->` |
| `DslLayer` | `render(root, cursor)(body: AbstractComponent ?=> Cursor ?=> Unit)`, `renderInto(target)(body)`, `child(component)(body)(using parent: AbstractComponent, cursor: Cursor)` |
| Control flow | `Condition.when`, `Foreach`, `KeyedChildren`, `DynamicComponentRenderer.dynamic`, each on `DynamicMountPoint` |
| Around it | `HydrationBoundary` (a range that recovers from a mismatch by rendering on the client), `HostMutationGuard`, `AsyncRenderContext` (pending futures of a render), `Context[A]` (a value provided on a component and found by walking up), `TextValue[T]`, the `i18n"…"` interpolator, forms |

### 1.1 The DSL

This is the look the owner asks for on every platform (his correction of 2026-12-07, E-UI0). From the demo **(src)**:

```scala
def render()(using AbstractComponent, Cursor): Unit = {
  vbox {
    style { gap = "34px" }
    div {
      classes = Seq("form-page__field-grid")
      inputContainer(i18n"Name") { input("name") {} }
    }
    button(i18n"Validate form") {
      classes = Seq("calm-action", "calm-action--primary")
      onClick { _ => validate() }
    }
    text(validationStatus) {}
    comboBox[Member]("team-selector", standalone = true) {
      placeholder = i18n"Choose a team member..."
      items = members
      converter = _.name
      itemRenderer { (member, selected) => hbox { classIf("is-selected", selected) } }
    }
  }
}
```

Its rules, read off the sources:

* A component has a factory function in its companion, imported by name: `import ui.core.layout.VBox.vbox`.
* What a component is about is a leading argument (`button(label)`, `text(value)`), followed by a block.
* The block is a context function; inside it the component is the innermost scope.
* Configuration is assignment (`classes = …`, `placeholder = …`, `disabled = …`). A setter exists for a plain value and
  for a `ReadOnlyProperty` of it, with a getter beside it, which Scala needs for the assignment syntax.
* Events are `onClick { event => … }` with the DOM's event object.
* A custom component overrides `compose(cursor)` and writes `render(this, cursor) { … }`.
* Editing a value in both directions is explicit: `ValueControl.bindValue(source: Property[V])`, or a form field.

### 1.2 What the cursor does

The trait carries three different things **(src)** (`render/Cursor.scala`):

| Role | Members |
|---|---|
| Where a node comes from | `claimElement(tag)`, `claimText(initial)`, `claimComment`, `claimRange(label)`, `adoptRange(label)`, `claimTextAreaContent` |
| Where a node goes | `sub(host)`, `before(node)`, `insertion`, `fresh`, `parentHost`, `supportsAnchors` |
| The render it belongs to | `asyncContext`, `isBrowser`, `isHydrating`, `browserUrl`, `completeHydration()`, `afterHydration(callback)`, `withHydrationBoundary(body)` |

Two findings matter for the design:

* **The cursor in scope is a function of the component in scope.** `DslLayer.render` and `child` always introduce the
  two givens together, and `Runtime.mount` stores the sub-cursor on the component (`_contentCursor`). `renderInto` and
  `Runtime.contentCursor(component)` already obtain the cursor from the component instead of from the caller
  **(src)** (`DslLayer.scala:24`, `Runtime.scala:102` and `169`).
* **`fresh` exists because a captured cursor goes stale.** A block that runs after hydration has completed must not
  claim server nodes any more; `HydratingCursor.fresh` returns itself while its session is open and an insertion
  cursor afterwards **(src)**.
* **Stored cursors belong to the component that stores them.** A search over all modules finds a cursor kept for
  later in `DynamicMountPoint` and `FetchComponent` (the cursor of their own component, used when a future completes),
  in `KeyedChildren` (an initial cursor, then the content cursor), in the TypeScript bridge (always as a pair with its
  component) and in the editor's toolbar, which was not examined **(src)**.
* **Outside the core's render package a cursor is used almost only in its third role** **(src)** (a search over
  `src/main` of all modules): `isBrowser` 32 times, `isHydrating` 14, `afterHydration` 8 (tables, tabs, the virtualised
  collection), `asyncContext` 5, `browserUrl` 4. The exceptions are `claimTextAreaContent` in the two textarea
  components and the bridge.

## 2. scalajs-ui 2.0 (architecture draft 0.3)

Decided by the owner on 2026-12-06, all seventeen questions as recorded there **(doc)**. No code exists. What binds or
touches a design across platforms:

* 2.0 builds on Scala EE Property, Reflection, Validation, CDI and the JAX-RS client. State is Property's holders under
  their own name; handlers run in `Property.batch`; `Foreach` renders from `ListStep`s; form fields are typed paths
  (`input(_.name)`); a clean break with a Scalafix rule set.
* **Packages stay `ui.*`** (Q-U8). **The modules stay `scalajs-ui-*`** (4.1). **"It is not a member of the Scala EE
  family; it is the family's first consumer in the browser."**
* Non-goals (3.2): "No rendering on the JVM", because the core depends on `scalajs-dom` and `js.Array` in many places;
  "No new controls and no redesign of the component model, the DSL, the router or the cursors."
* Phases U0 to U7. U0 (measurements, throwaway code) starts on 2026-12-08. U1 ports the core onto Property, U2 forms,
  U3 validation, U4 CDI, U5 REST, U6 the application's pilot and the rule set, U7 the release after the family's.
* The application (`anjunar-stack`) has about 800 frontend files that import `ui.*` and migrates once (ADR-U01, ADR-U07).

## 3. scala-jfx

Scala 3.9.0, OpenJFX 25.0.5.1, about 13,000 lines of main code (`core` 7,000, `controls` 5,000, `richtext`, `terminal`
and a demo) and 3,200 lines of tests; no dependency besides Scala and OpenJFX **(src)**, **(doc)** (its
`ARCHITECTURE.md`). It is a port of scalajs-ui's component
model to JavaFX, and it differs from the original in exactly the places a common architecture asks about:

| | scalajs-ui | scala-jfx **(doc)** (its section 1) |
|---|---|---|
| Context of a DSL call | `(using AbstractComponent, Cursor)` | `(using AbstractComponent)`: "Kein `Cursor`!" |
| Physical containers | the cursor inserts into a DOM parent | a component implements `ChildHost`: `attachChild(child, before)`, `moveChild(child, before)`, `detachChild(child)` |
| Virtual components | a range between two comment nodes | no marker node. The position is computed from the logical tree (`nearestChildHost`, `firstPhysicalHost`, `nextPhysicalHostAfter`), because a dummy node would break `VBox` spacing, `SplitPane` dividers and CSS indices |
| Containers that are not lists | none | single-slot hosts (`ScrollPane`, `Scene`), named slots as `SlotComponent`s (`BorderPane.top`, `Labeled.graphic`, `Tab.content`), children that are no nodes (`Tab`, `MenuItem`, `TableColumn`, `TreeItem`) |
| Subtrees that live elsewhere | overlays in the same document | detached children: a logical child with its own physical root (`Stage`, `Dialog`, `Popup`, cell content) |
| Hosts | `HostElement` by tag string | `NodeComponent[N <: javafx.scene.Node]` with `node: N` |
| Names that exist on many types | every attribute fits every element | one definition per name and the innermost rule: `def spacing_=[C <: AbstractComponent](v: Double)(using scope: C)(using C <:< HasSpacing)` |
| State | its own `Property`, `ListProperty` | native JavaFX: `ObservableValue`, `ObservableList`, `javafx.util.Subscription`. No Scala EE Property, on purpose |
| Threads | one event loop | FX thread confinement, `UiScheduler` SPI with a `ManualUiScheduler` for tests, `FxThreadGuard`, `UiErrorHandler` |
| Virtualised cells | its own controls | `CellMountHost`: a declarative mode (remount per item) and a bound mode (mount once per recycled cell, the item as an observable) |
| Release | disposables | children in reverse mount order, then the component's subscriptions last in, first out; a failing cleanup never blocks the next, further failures are attached with `addSuppressed` |
| Tests | suites on the DOM | two tiers: headless on a `TestContainer` without the toolkit, and real scene-graph tests |

Its DSL has the look of 1.1:

```scala
borderPane {
  top { toolBar { label(i18n"Counter Demo") { classes = Seq("app-title") } } }
  center {
    vbox {
      spacing = 12; padding = Insets(24); alignment = Pos.CENTER
      label(count.map(v => s"Count: $v")) { style { fontSize = "18px" } }
      button(i18n"Reset") { disable = count.map(_ == 0); onAction { _ => count.set(0) } }
      when(count.map(_ >= 5)) { label(i18n"Reached five!") { classes = Seq("badge") } }
    }
  }
}
```

## 4. JCommander: scala-jfx with the family

`jcommander` is an application on `scala-jfx`, Scala EE CDI and Scala EE Property with the JavaFX bridge, built as a
GraalVM native image (an executable of 88.5 MB, OpenJFX 26.0.2 with static JavaFX libraries) **(doc)** (its
`HANDOVER.md`). Because scala-jfx takes JavaFX observables and the application's state is Property's, every binding
crosses the bridge by hand **(src)**:

```scala
given componentScope(using c: AbstractComponent, errors: UiErrorHandler): FxScope with
  override def own(s: Subscription): Unit = c.addSubscription(s)
  override def checkThread(): Unit        = FxThreadGuard.requireFxThread("bridge")
  override def report(e: Throwable): Unit = errors.handle(e, "bridge")

visibleAndManaged = computed { manager.jobs().size > 0 }.asObservable
foreach(manager.jobs.asObservableList) { job => … }
```

It is the proof that a cursor-free kernel with Property behind it carries a real application, and it shows the cost of
keeping the two state systems apart.

## 5. Scala EE Property

`Property`, `ReadOnlyProperty`, `ListProperty`, `SetProperty`, `MapProperty`; `computed { a() + b() }`; `observe`,
`onChange`; `bind`, `bindBidirectional`; `Property.batch`; `Subscription` with `skipPending()` for a component's own
writes; `Subscriptions` as a group **(doc)** (its guide). What a UI kernel builds on:

* **Lists report steps.** A `ListChange` carries `Inserted`, `Removed`, `Replaced`, `Moved` and `Permuted`; each step's
  index refers to the list after the steps before it, so a mirror that applies them in order ends up equal.
* **Delivery is queued**, and a batch delivers the net change once.
* **One thread per graph**, no locks (its ADR-P09).
* **Platforms:** JVM, GraalVM native image and Scala.js are supported. On Scala Native the conformance program links
  and runs; the artifacts are not published and carry no promise (its Q-P14, Q-P57).
* **The JavaFX bridge** `scala-ee-property-javafx`: `asObservable`, `asFxProperty`, `asObservableList` (a mirror that
  computes its own change), `follow`, an `FxScope` that owns subscriptions, checks the thread and reports failures.
* **The resolution engine and typed paths** (`PropertyPath[E, V]`), which the forms of 2.0 use.

## 6. The other members

| Member | State **(doc)** | JVM, native image | Scala.js | Scala Native | For a UI |
|---|---|---|---|---|---|
| Reflection 1.0.0 | released locally | yes | yes | yes | models described at build time; nothing reflective at run time |
| CDI 1.0.0-SNAPSHOT | built, API frozen | yes | yes | yes | services, REST clients, validator as beans; `Contexts.snapshot` for a render. Its JVM variant creates asynchronous observers' executor with `Executors.newVirtualThreadPerTaskExecutor()` **(src)** |
| Property | see 5 | yes | yes | links and runs, not published | state |
| Validation | built | yes | yes | no | constraints, `LiveValidation` on Property, catalogues |
| JSON and mapper | built to J5a | yes | yes | no | models read, merged and written |
| JAX-RS | architecture draft 0.2, nothing built | planned | planned | "no rows in 1.0" | the client is built first: `Future` results, proxies over `@RestClient` traits, engines on `fetch` and on the JDK's `HttpClient`, cancellation, filters |
| Servlet, ORM | not a client's concern | | | | |

Family rules that a new member inherits **(doc)**: organisation `com.anjunar`, root package
`com.anjunar.scalaee.<name>`, MIT, sbt 2.1.2 with project matrices, Scala 3.9.0 (and 3.10.1), JDK 25 and GraalVM 25;
no run-time reflection, native image first, no `lazy val` in a core; documents in English with markers and ids that
carry a project letter; every experiment has an evidence file; nothing goes to Maven Central before every member is at
1.0; the owner commits and pushes.

## 7. What repeats, and what differs

The two frameworks hold the same kernel twice: a logical tree with mount, unmount, move, reorder by longest increasing
subsequence, rollback, `Context`, `when`, `foreach`, `dynamic`, `TextValue` and the i18n interpolator. scala-jfx's copy
is the later one and already answers the questions a third and a fourth platform would ask (slots, non-node children,
detached children, cells, threads). scalajs-ui's copy has what a browser needs and JavaFX does not: nodes that already
exist (hydration), keyed children, a mutation guard, the asynchronous render.

| Concern | Same on every platform | The platform's own |
|---|---|---|
| The logical tree, its lifecycle and ownership | yes | |
| Blocks as context functions, factories, assignment, control flow | yes | |
| State and change events | yes, Scala EE Property | observables of a toolkit at its edge (JavaFX) |
| Position of a child | computed from the logical tree | how a container takes it: a DOM child list, a `Pane`, a slot, a `ViewGroup` with layout parameters, arranged subviews, a navigation stack |
| Nodes that exist before the component | the idea of adopting one | hydration; possibly inflated layouts and nib files |
| Widgets, layout, styling, events, resources | | entirely |
| The UI thread | the contract | the event loop, the FX thread, the main looper, the main queue |

## 8. Toolchains outside the family

| Topic | Finding |
|---|---|
| Scala Native on iOS | Scala Native 0.5.13 of 2026-11-24 lists as new targets "iOS, tvOS and watchOS, tested in the iOS simulator" (pull request 5278, merged 2026-11-17). The Apple SDK is passed with `SDKROOT` or `-isysroot`; a linked binary is launched through `SCALANATIVE_TARGET_RUNNER`; CI runs the unit tests in the iOS simulator; a scripted test uses a Scala Native static library from a host program that runs its own threads. The same release lets exported methods and function pointers be called from threads Scala Native did not create, and documents how Scala objects are kept alive in native memory ("Embedding Scala Native") **(web)**. The family already builds with `sbt-scala-native` 0.5.13 **(doc)** (CDI's README) |
| Objective-C from Scala Native | No maintained binding was found. `scalanative-cocoa` dates from 2018 and tracked arm64 iOS as open **(web)**. The Objective-C runtime has a C API (`objc_msgSend`, `sel_registerName`, `objc_allocateClassPair`, `class_addMethod`) **(k)** |
| Scala 3 on Android | Mill documents Android builds for Scala: "Scala code is compiled to JVM bytecode and packaged into an Android APK/AAB, running on the Android Runtime (ART) just like Java or Kotlin sources", marked experimental; its example uses Scala 3.3.4, `androidMinSdk = 26`, build tools 35.0.0, unit tests and instrumented tests on an emulator **(web)**. No current sbt plugin for Android was found **(web)**. The Android Gradle plugin compiles Java and Kotlin only **(k)** |
| Lazy values of Scala 3 on Android | Scala 3's `lazy val` used `sun.misc.Unsafe` with field offsets; a `VarHandle` implementation for newer targets was added and back-ported as an option **(web)**. Which one Scala 3.9.0 emits by default, and what R8 does to the field names it looks up, was not verified |
| JavaFX in a native image | Done by JCommander **(doc)**. JavaFX has a built-in headless platform from version 26 on; under 25 a Linux CI needs `Xvfb` **(doc)** (scala-jfx 6) |
| JavaFX on mobile through GraalVM | Gluon's Substrate builds native images for iOS and Android; no statement of its state in 2026 was found **(web)**. It is not what the owner asks for |

Sources of the web readings: the release notes of Scala Native 0.5.13 and pull request 5278 on GitHub; Mill's page
"Android Scala Projects"; the Scala contributors' forum and the Scala 3 repository on lazy values.
