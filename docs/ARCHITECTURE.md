# Scala EE UI — Architecture Document

| | |
|---|---|
| Status | Draft 0.35 (2027-01-02): on `master` for 2.1, SVG's elements are components (12.1), and a chart of lines, bars or both stands on them (12.10, ADR-UI22, ADR-UI23). Draft 0.34 (2026-12-26): on `master` for 1.5, a form keeps nothing of a control that it has refused (12.9), and a server render says which islands the page listens to (16.8). Draft 0.33 (2026-12-24): on `master` for 1.5, the modules of Remote's other design are removed (16). Draft 0.32 (2026-12-24): on `master` for 1.4, addresses without the language (12.7). Draft 0.31 (2026-12-23): for 1.3, what a backend of its own finds here, for Scala EE Remote's earlier design, which is its base again (16.11). Draft 0.30 (2026-12-23): on `master` for 1.2, the branch of Remote is merged. The router says why a route could not be loaded, the first click into a scrolled table selects its row, and a server render's elements are lighter. Draft 0.29 (2026-12-23): for 1.2, a table without a height on a page on a server has the rows that the window shows (16.7; E-UI30, 5). Draft 0.28 (2026-12-23): for 1.2, a browser's window that is none, for the tests of a page on a server, and what the load test and the security review of Scala EE Remote changed here (16.9, 16.10; E-UI30). Draft 0.27 (2026-12-23): for 1.2, islands: an element that a program in the browser fills, with properties, events and a value, in a page of the browser's own and in one on a server, which has a long value once and then what is new in it (16.8; E-UI29). Draft 0.26 (2026-12-22): for 1.2, what a page on a server learns of its browser, what it has it do, and what the browser does by itself: tables that scroll, columns and windows that are dragged, and less than half of the memory for a page with a table (16.7; E-UI28). Draft 0.25 (2026-12-22): for 1.2, what a page remembers for the one that follows it, entries of forms and values with a name (12.9), and a display that hands over to the next (16.6; E-UI27). Draft 0.24 (2026-12-22): for 1.2, a page on a server goes to addresses and writes the document's head, a route can keep its page, and `Router.back` leaves a page for the one it was opened from (16.5, 12.7; E-UI26). Draft 0.23 (2026-12-22): for 1.2, a listener's pace and lock, and a page that goes on over another connection, for the connection that Scala EE Remote brings (16.4; E-UI25). Draft 0.22 (2026-12-22): for 1.2, listeners that say beforehand what they want and what the browser does at once, with what happened told the same on every backend; keyboard, router links, sorting and form fields run on a server's page (16.3; E-UI24). Draft 0.21 (2026-12-22): for 1.2, `scala-ee-ui-remote`: a page that runs on a server, recorded into batches and played in the browser (16.2; E-UI23). Draft 0.20 (2026-12-22): on `master` for 1.2, the answers a page was rendered from travel with it, so that the browser asks for nothing twice when it takes the page over (12.8; E-UI22). Draft 0.19 (2026-12-22): on `master` for 1.2, the pages of an application as a contract, a trait whose methods are the pages, so that a link to a page that is not there does not compile (12.7; E-UI21). Draft 0.18 (2026-12-22): on `master` for 1.2, the browser's modules have a JVM row, so a server on the JVM or in a native image renders the pages, with the markup of Node.js (12.5; E-UI20). Draft 0.17 (2026-12-12): the family's security review, UI-1 and UI-2: the server's markup refuses what the browser's DOM refuses, and JSON-LD cannot end its script or hide the rest of the page (12.2; E-UI19). Draft 0.16 (2026-12-08): the stack plan's A-U4: scalajs-ember 2.0 on UI 1.0.0, with the editor as `scalajs-ember-control`, is the local branch `2.0` of its checkout, its suites and the browser suite (939) passing; the stack's editor code, its 528 imports in eight feature frontends, and the user and newsletter frontends compile against it and their suites pass, after five gaps of the rule were closed (19.3; E-UI18). Draft 0.15 (2026-12-08): on `master` for 1.1, the stack plan's A-U2: a UI bundle runs in Javet as the Anjunar stack hosts it, and since 1.1 every task of a server render runs in Node.js's async context of its first turn, which a host that keeps a page's request in an `AsyncLocalStorage` needs; on 1.0.0 seven of eight pages that waited for a shared value called the service with the first page's cookie (12.3, 12.6; E-UI17). The stack's host keeps setting the headers of a page's calls, the bundle passes the public origin only (12.6, proposed). Draft 0.14 (2026-12-08): the stack plan's A-U5, documents only: `FormSession`'s whole document is the design since the owner's form of a save (A-RS11), JAX-RS's client module exists (11.4); a form on a contract (11.4); `RenderScopes` and CDI 1.1's `Contexts.unbound` (11.2, 12.3); why the sample keeps its producer (22.4). Draft 0.13 (2026-12-08): on `master` for 1.1, the stack plan's A-U6: `Calls` and `Latest` take a deferred call of a service's one trait, JAX-RS 1.1's, and the sample's `TaskApi` is a trait its server implements (11.4, 22.4; E-UI16). Draft 0.12 (2026-12-08): the family's API check built (18, `docs/compatibility.md`). Draft 0.11 (2026-12-07). The owner decided the eleven questions of 21.3 as recommended, the same day (E-UI4): among them, the browser module is scalajs-ui 2.0 (Q-UI1), and scalajs-ui and scala-jfx are carried over onto a new common kernel, not reimplemented (section 19). The spikes S2 and S1 of phase UI0 have passed (E-UI5, E-UI6), so both conditions of those decisions are met: the kernel behaves the same on the JVM, Node.js and Scala Native, and the DSL works without a cursor on scalajs-ui's own suites. U0's measurements are complete (E-UI7, E-UI8): interleaved server renders stay apart (A-UI7), and `cdiValidate` does not yet accept `scalajs-dom` (F15, XR-U1). The owner set the ceiling for a form page's bundle at twice U0's number, 477 KiB gzip (Q-U11, E-UI4). **Phase UI1 is done** (E-UI9, `docs/ui1/report.md`): `scala-ee-ui-core` and `scala-ee-ui-testkit` exist as product code, Tier 0 passes with one log on the JVM, Node.js and Scala Native, B-UI1, B-UI2 and the scans are met, and the sample's shared module is written. **Phase UI2 is done** (E-UI10, `docs/ui2/report.md`): the browser module, the server render and 1.1.7's router, viewport, controls, WebAuthn and forms run on the core; Tier 1 passes on the string, DOM and hydrating backends, B-UI3 and B-UI4 are met, the ported suites (406 tests) and the Playwright suite (76 runs) pass. Draft 0.6 took two of its decisions into 5.1 (D10, D11) and closed the note on F29 (6.7). **Phase UI3 is done** (E-UI11, `docs/ui3/report.md`): scala-jfx's sources run on the core as `scala-ee-ui-javafx`, `-javafx-controls`, `-javafx-richtext` and `-javafx-terminal`; Tier 1 passes on JavaFX (114 checks), scala-jfx's 73 tests pass, JCommander's pilot passes its suites and builds its native image as on scala-jfx, and B-UI6 holds (every row at most 1.05), so A-UI6 holds and MS6 is reached. Draft 0.7 records what the pilot found in 13.2 and 19.2. Everything not marked otherwise is still a proposal. **Phase UI4 is done** (E-UI12, `docs/ui4/report.md`): the neutral `scala-ee-ui-forms` on the JVM and Scala.js, and the browser's forms rebuilt on it with typed fields, converters, checks, live validation in the tree's locale and the server's violations; a misspelt field does not compile, `ui.forms.validators` and scala-reflect are gone,. At first B-U5's keystroke missed the ceiling by far, because Validation's live validation published every field on every change; the owner set the keystroke's ceiling to 3 times 1.1.7's (Q-UI12 (b) **[D]**) and had XR-UI8 applied in Validation the same day (its `e85ce7a`). Measured again, **B-U5 is met**: the mount 0.85 to 0.95 of 1.1.7's, a keystroke 1.8 times in Chromium and 2.5 in Firefox, 1.25 and 1.75 with layout, so **UI4 is done**. **Phase UI5 is done** (E-UI13, `docs/ui5/report.md`): `scala-ee-ui-cdi` and `scala-ee-ui-rest` on the JVM and Scala.js; the sample's data page, whose services are beans, is rendered on Node.js per request in a request scope of its own, calls the server through the JAX-RS proxy with the user's cookie, is hydrated without a structural change and calls through the same proxy in the browser; MS7 is reached. **Phase UI8 is done** up to the publication (E-UI14, `docs/ui8/report.md`): the rule set `ScalaEeUi` migrated 1.1.7's demo into the documentation site, ember (the editor's home) and one feature of the application, and what it left is counted; the site with its landing page in Scala renders every route on the server and hydrates it; G1 to G10 hold for 1.0's platforms; B-U1b on the product is +244.4 KiB gzip against 477; XR-UI10 and XR-UI11 are met. 1.0 is prepared and published locally, not signed or uploaded: MS8 waits for the family's publication by the owner. UI6 and UI7 follow after their proofs of concept (22.5). |
| Project | `scala-ee-ui`, organisation `com.anjunar`, proposed root package `com.anjunar.scalaee.ui`, licence MIT. Proposed as a member of the Scala EE family (Q-UI5). |
| Date | 2026-12-08 |
| Responds to | The owner's request of 2026-12-07, "Scala EE UI – Multiplatform Native UI Architecture", with his correction that the DSL is to look very much like scalajs-ui and not like the request's own sketch; and the coordinator's brief the same day (E-UI0) |
| Builds on | `docs/MATERIAL.md` (the survey, E-UI1; cited as "Mat."). `scalajs-ui` 1.1.7 and its architecture 2.0, draft 0.3 ("2.0", cited by section); `scala-jfx` 0.1.0-SNAPSHOT and its architecture ("JFX"); `jcommander`; Scala EE Property ("Prop."), Reflection ("Refl."), CDI, Validation ("Val."), JSON Mapper ("JM"), JAX-RS, draft 0.2 ("RS") |
| Scope | The architecture of a UI framework for the browser, server-side rendering, JavaFX, Android and iOS: what is common and what is each platform's own; modules and dependencies; the component model and its lifecycle; the evaluation of the cursor; the DSL with examples for the four UI platforms; binding on Scala EE Property; threads and memory; integration with the family; feasibility of Android and iOS; readiness for a later Remote variant; budgets; tests and conformance; migration of scalajs-ui and scala-jfx; decisions, risks, assumptions, questions; the roadmap |
| Not in scope | An implementation. The spikes of UI0 are throwaway code with reports of their own in `docs/ui0`; this document takes their results (E-UI5, E-UI6). The proofs of concept for Android and iOS are planned here and not started. The design of Scala EE UI Remote. New widgets. The stylesheets. The application's migration itself |

## How to read this document

Every non-trivial statement carries one of these markers, as in the sibling documents.

| Marker | Meaning |
|---|---|
| **[R]** | Requirement: the owner's request (E-UI0), or a rule of the family. |
| **[D]** | Decided by the owner: for this project, his answers of 2026-12-07 to Q-UI1 to Q-UI11 (E-UI4); otherwise a decision of a sibling project, cited by its id. |
| **[P]** | Proposal of this document. The larger ones have a decision record (ADR-UI*nn*, section 20). Later sections build on proposals as working assumptions. |
| **[V]** | Verified by an experiment: this project's spikes (E-UI5, E-UI6), or evidence of a sibling, cited by its id. A spike is throwaway code; what it verifies is the design's assumption, not product code. |
| **(src)**, **(doc)** | Read in source code, or in a document of the project named, on 2026-12-07. |
| **(web)** | Read on the public web on 2026-12-07 (Mat. 8). **(k)** is general knowledge that was not re-read. Neither is an experiment. |
| **[A]** | Assumption: designed for, not verified. Each names the phase that verifies it (21.2). |
| **[Q-UIn]** | Question for the owner, with options and a recommendation (21.3). |
| **[E]** | Experimental: may ship behind an explicit opt-in, may be removed. **[U]** unsupported. |

Identifiers carry the letters UI: ADR-UI*nn*, Q-UI*n*, A-UI*n*, R-UI*n* (risks), E-UI*n* (evidence), B-UI*n* (budgets), XR-UI*n* (requirements on sibling projects). The phases are UI0 to UI9.

**Names used throughout.** A *holder* is an instance of one of Scala EE Property's types. A *component* is a node of the framework's logical tree. A *native node* is an object of a platform's toolkit: a DOM node, a JavaFX `Node`, an Android `View`, a `UIView`; a *physical* component has one, a *virtual* component has none. A *backend* is the part of a platform module that joins components to native nodes. The *kernel* is the platform-neutral code that keeps the tree. A *view model* is an application class whose members are holders and plain values and which names no UI type. The *family* is the set of Scala EE libraries.

## Contents

1. Executive summary
2. Starting point
3. Goals and non-goals
4. One architecture, native platforms
5. Modules and dependencies
6. The component model and its lifecycle
7. The cursor: a critical evaluation
8. The DSL
9. Binding: state on Scala EE Property
10. Threads and memory
11. Integration with the family
12. Browser, server-side rendering and hydration
13. JavaFX
14. Android
15. iOS
16. Scala EE UI Remote
17. Performance budgets
18. Tests and the conformance suite
19. Migration
20. Decision records
21. Risks, assumptions and questions
22. Roadmap
Appendices: A Evidence, B Sources, C Change log

The fourteen deliverables of the request (E-UI0, 15) are found in: 1 the survey, `docs/MATERIAL.md`; 2 this document; 3 section 20; 4 section 6; 5 section 7; 6 section 5; 7 section 8.4; 8 section 9; 9 section 10; 10 section 17; 11 section 18; 12 sections 14 and 15; 13 section 19; 14 section 22.

---

## 1. Executive summary

The owner has two UI frameworks with one design: `scalajs-ui` for the browser and `scala-jfx` for JavaFX. The second is a port of the first, so the same kernel exists twice, on two state systems, and neither can be used on Android or iOS (Mat. 7). Scala EE UI is one architecture for five targets **[R]**: the browser, server-side rendering, JavaFX, Android and iOS. It unifies what is the same everywhere and leaves to each platform what makes it native.

What Scala EE UI is, in twelve statements:

1. **One kernel, native widgets** **[P]** (ADR-UI01). Common are the logical component tree, its lifecycle and ownership, the composition context, control flow, binding to state, threading rules and the idiom of the DSL. A platform keeps its widgets, its layout, its styling, its events and its resources. There is no common `Button` and no common layout; a view is written per platform.
2. **The kernel is platform-neutral code** in `scala-ee-ui-core`, built for the JVM, Scala.js and Scala Native **[P]** (ADR-UI02). It is taken from scala-jfx's kernel, which has no cursor and already handles slots, children that are no nodes, detached subtrees and recycled cells, and it takes the adoption of existing nodes and keyed children from scalajs-ui. S2 ported it onto Property: one golden log of native operations on all three platforms, and a mount as fast as scala-jfx's or faster **[V]** (E-UI5).
3. **The cursor leaves the DSL** **[P]** (ADR-UI03, section 7). Today's cursor carries three things: where a node comes from, where it goes, and which render it belongs to. Where a node goes follows from the logical tree on every platform. Which render it belongs to is a property of the tree's root. Only the first remains, and only for hydration: a stream of server nodes to claim, which becomes an internal of the browser backend. JavaFX, Android and iOS need no cursor, and scala-jfx with JCommander is the proof (Mat. 3, 4). A DSL function then has one context parameter on every platform, the component in scope. A spike on scalajs-ui's own suites was to verify this before anything is built on it (A-UI1), and it did: S1 passes every test of 1.1.7's core without the cursor, hydration included **[V]** (E-UI6).
4. **The DSL is scalajs-ui's, on every platform** **[R]** (the owner's correction, E-UI0). Factories imported from companions, a leading argument for what a widget is about, a block as a context function, configuration by assignment, events as `onClick { e => … }`, the same `when` and `foreach` everywhere. Names inside a block are the platform's own: `spacing` on a JavaFX `VBox`, `orientation` on an Android `LinearLayout`, `axis` on a `UIStackView` (section 8).
5. **State is Scala EE Property, and nothing else** **[R]** (ADR-UI06). A setter takes a value or a `ReadOnlyProperty` of it; a change runs one listener that calls one native setter. There is no re-render and no virtual tree. A toolkit's own observables appear only at its edge, through the bridge that exists for JavaFX.
6. **Editing in both directions is explicit** **[P]** (ADR-UI07): `bindValue(model.name)` on a control, or a form field `input(_.name)`. An assignment never binds back.
7. **Lists render from steps** **[P]** (ADR-UI08). `foreach` consumes Property's `ListStep`s in the kernel: an insertion mounts, a removal unmounts, a move moves native nodes. Virtualised lists (`RecyclerView`, `UITableView`, `ListView`) translate the same steps into their toolkit's notifications and mount cell content through one cell contract.
8. **One UI thread per tree, and everything is owned** **[P]** (ADR-UI10, ADR-UI11). A tree belongs to its platform's UI thread, as a Property graph belongs to one thread. Background work returns through the tree's dispatcher. Every subscription, listener, timer, child window and native handle belongs to a component and is released in a fixed order when it is unmounted.
9. **`scala-ee-ui-browser` is scalajs-ui 2.0** **[D]** (Q-UI1). The phases U1 to U7 of 2.0 become the browser track of this project, so that the application's 800 files migrate once. It revises what 2.0 fixed on 2026-12-06 in four places: the package names (Q-U8), the module names, the non-goal that keeps the component model and the cursors as they are, and the sentence that scalajs-ui is no member of the family.
10. **`scala-ee-ui-javafx` is scala-jfx on the common core** **[D]** (Q-UI4). Its components, capability DSL, cell hosts and two test tiers stay; its copy of the kernel goes; its setters take holders directly, so the `.asObservable` calls of JCommander disappear.
11. **Android and iOS are feasible in principle and unproven in practice.** Android runs the family's JVM artifacts on ART; what is not known is the build and a handful of run-time details (section 14). iOS became realistic two weeks ago: Scala Native 0.5.13 of 2026-11-24 targets iOS and is tested in the simulator **(web)**; UIKit is reached through the Objective-C runtime's C API. It is the highest risk of the project, and three members of the family have no Scala Native artifacts (section 15). Both get a proof of concept before a line of their backends is written.
12. **Remote stays possible at no cost** **[R]** (section 16). The kernel runs on the JVM, native nodes are reached through one seam, and what belongs to a render belongs to its root and not to the process. Nothing of Remote is built or linked.

**What the owner decided** (21.3; all eleven as recommended, 2026-12-07, E-UI4). The ones that shape the next steps:

| | Question | Decision |
|---|---|---|
| Q-UI1 | How does this project relate to scalajs-ui 2.0? | The browser module *is* 2.0. U0 becomes UI0, with spikes added; the browser track waits for their result. S2, its condition, passed (E-UI5) |
| Q-UI3 | The cursor | Out of the DSL on every platform. Its condition, the spike S1, passed (E-UI6), so the fallback that kept it in the browser's DSL is not needed |
| Q-UI4 | scala-jfx | Absorbed as `scala-ee-ui-javafx`; JCommander is its pilot |
| Q-UI5 | Membership and release | A member by name and rules that does not hold up the family's publication; Android and iOS as experimental rows after 1.0 |
| Q-UI8 | The family on Scala Native, for iOS | Decided after the iOS proof of concept has measured the gap |

**Carried over, not reimplemented** (section 19). A new kernel of about 2,000 lines replaces the two existing ones, and scalajs-ui's cursors become the browser backend's hosts. Everything above the kernel is carried over and adapted: about 18,400 lines of scalajs-ui and 11,200 of scala-jfx. What 2.0 already decided to delete stays deleted.

**What the spikes showed** (E-UI5, E-UI6). The kernel, ported from scala-jfx onto Property, gives one identical log of native operations on the JVM, Node.js and Scala Native, and mounts as fast as scala-jfx's or faster (A-UI2, B-UI1). The DSL without a cursor passes all 171 unit tests and all 38 Playwright runs of scalajs-ui 1.1.7's core, the hydration tests among them, and renders the same markup in 46 of 47 cases; the 47th corrects a defect of 1.1.7 (A-UI1, A-UI3).

**What is not known.** Whether the rest of scalajs-ui (router, forms, editor, components) follows the core without surprises; S1 copied only the core. How fast hydration is in a real browser (B-UI4). Everything about Android's and iOS's toolchains that only a running program shows (A-UI8 to A-UI20). How the size of a form page grows with the count of its models; U0 measured one page with three model classes (E-UI8).

---

## 2. Starting point

`docs/MATERIAL.md` is the survey (E-UI1); this section repeats only what later sections lean on.

* **scalajs-ui 1.1.7**: about 40,000 lines, Scala.js only. Its core keeps a logical tree of `AbstractComponent`s and builds the DOM directly, with server-side rendering to a string and hydration of the server's nodes. Every DSL function takes `(using AbstractComponent, Cursor)` **(src)** (Mat. 1).
* **scalajs-ui 2.0**: decided on 2026-12-06 and not begun. It replaces the framework's own state, reflection, JSON and validation by the family's, keeps the component model, the DSL and the cursors as they are, keeps the packages `ui.*`, and names "no rendering on the JVM" a non-goal **(doc)** (Mat. 2).
* **scala-jfx**: about 13,000 lines on JavaFX 25. The same component model without a cursor, with typed hosts, slots, detached children and cell hosts, on JavaFX's own observables **(doc)** (Mat. 3).
* **JCommander**: a native-image application on scala-jfx, CDI and Property. Its UI code converts every holder by hand (`.asObservable`) **(src)** (Mat. 4).
* **The family**: Property, Reflection and CDI run on the JVM, in a native image and on Scala.js; Reflection and CDI also on Scala Native, Property links and runs there unpublished; Validation and the JSON mapper have no Scala Native artifacts; the JAX-RS client is designed and not built **(doc)** (Mat. 5, 6).
* **Toolchains**: Scala Native 0.5.13 targets iOS; Mill builds Scala for Android experimentally; nothing maintained binds Objective-C for Scala Native **(web)** (Mat. 8).

### 2.1 What grew historically, and what this document does with it

The request asks to question decisions that grew (E-UI0, 1).

| Grown in scalajs-ui | Finding | Here |
|---|---|---|
| The cursor as a parameter of every DSL function | It is determined by the component in scope (Mat. 1.2); a second parameter can only be wrong or redundant | Out of the DSL (section 7) |
| Two nested context functions per block (`A ?=> Cursor ?=> Unit`) | Two closures for one scope | One |
| `tagName` on every component, empty for a virtual one | One class for elements, text and virtual components, told apart by a string | Typed base classes per kind, as scala-jfx has them (6.1) |
| A comment range for every virtual component | Needed to hydrate and to recover; not needed to find a position | Kept in the browser, where the markup must stay the same (B-UI3); positions come from the logical tree (ADR-UI05) |
| `scalajs-dom` and `js.Array` throughout the core | The reason 2.0 rules out the JVM | A neutral kernel below a browser module (section 5) |
| Its own state, reflection, JSON and validators | Replaced by the family | As 2.0 decided **[D]** |
| Form fields named by strings; handlers outside a batch | | As 2.0 decided **[D]** (Q-U9, Q-U10) |
| Control flow that each handles cursors (`DynamicMountPoint`) | Four places that must agree on hydration | One path through the kernel (6.5) |

| Grown in scala-jfx | Finding | Here |
|---|---|---|
| JavaFX observables as the only state, to stay free of dependencies | View models cannot be shared with another platform; an application on Property converts every binding (Mat. 4) | Holders in the DSL; JavaFX observables stay accepted at the edge (13.2) |
| A copy of the kernel | Two kernels to keep equal | One (ADR-UI02) |
| Scheduler and error handler as lexical givens with defaults; a process-wide thread guard | Cannot differ per window, per render or per session | Part of the tree's root (6.6) |

---

## 3. Goals and non-goals

### 3.1 Goals

| Goal | Measured by |
|---|---|
| G1. One kernel for all backends | No backend contains tree, lifecycle or control-flow logic; the conformance suite passes on each (section 18) |
| G2. The DSL reads as scalajs-ui's on every platform | The examples of 8.4; a page of the scalajs-ui demo ports with mechanical changes only (19.1) |
| G3. Native on every platform | A backend creates only objects of its toolkit; every widget, layout and style of a toolkit is expressible, the unwrapped ones through an escape hatch (8.3) |
| G4. One state system | No holder type besides Scala EE Property's in any public API; JavaFX observables accepted as sources only |
| G5. Targeted updates | The headless backend counts native operations: one changed holder causes one native write (B-UI2) |
| G6. Deterministic release | After an unmount no listener remains on a longer-lived source and no native handle is held (B-UI9) |
| G7. Models, services and view models are shared | The sample application's shared module compiles for the JVM, Scala.js and Scala Native and is used unchanged by four view modules (22) |
| G8. What worked keeps working | The suites of scalajs-ui and scala-jfx, ported, pass; SSR and hydration produce the same markup (B-UI3); JCommander runs |
| G9. Not slower than the predecessors | B-UI1 to B-UI8 |
| G10. Remote remains possible and costs nothing now | The kernel's suite runs on the JVM without a toolkit; no Remote code is linked (B-UI10) |

### 3.2 Non-goals

* **No rendering engine and no widget abstraction** **[R]**. Nothing is drawn by the framework; there is no component that means "a button on any platform".
* **No common layout, styling or event vocabulary** **[R]**. CSS stays CSS, JavaFX CSS stays JavaFX CSS, Android keeps layout parameters, themes and resources, iOS keeps Auto Layout.
* **No write-once view.** A view is written once per platform, in the same idiom. What is shared is everything below the view (G7).
* **No virtual tree, no diffing of views, no re-render** **[R]**.
* **No second property framework** **[R]**.
* **No WebView on Android or iOS** **[R]**.
* **Not Jetpack Compose and not SwiftUI.** Both are declarative runtimes of their own, tied to their languages' compilers **(k)**. The targets are Android's `View` system and UIKit **[R]**.
* **No common navigation or routing in 1.0** **[P]**. The browser has its router, Android its activities and back stack, iOS its navigation controllers. A screen is chosen by a holder in a view model where an application wants that to be common.
* **No Remote** **[R]** (section 16), and no implementation at all in this step.

---

## 4. One architecture, native platforms

The line between common and native is the centre of the design **[P]** (ADR-UI01).

| Concern | Common, in the kernel or a neutral module | Each platform's own |
|---|---|---|
| Component identity, tree, lifecycle, ownership | all of it (section 6) | which platform object owns a root: a document, a `Stage`, an `Activity`, a view controller |
| Composition | the context function, child scopes, slots, detached children, the cell contract | which containers exist and how they take children |
| Position of a child | computed from the logical tree | the container's own operation: insert before, set a slot, add a view with layout parameters, insert an arranged subview |
| Control flow | `when`, `whenElse`, `foreach`, keyed children, `dynamic` | |
| State and binding | Scala EE Property; one-way by assignment, two-way explicit; batches | the native setter and the native change event; a toolkit's observables at its edge |
| Text and translation | `TextValue`, the `i18n` interpolator, the runtime's locale as a holder | a platform's own resources, where it has them (Android string resources) |
| Threads | the contract and the dispatcher's interface | the event loop, the FX thread, the main looper, the main queue |
| Forms, validation, REST, CDI | the form session, typed fields, converters, messages; calls owned by a component; the container in the tree | the controls |
| Widgets, layout, styling, events, resources, navigation, windows, accessibility | nothing | all of it |
| Nodes that exist before their component | the notion of adopting a node (6.4) | hydration in the browser; possibly inflated layouts and nib files later **[E]** |

Two consequences are worth stating plainly.

* **An application has one shared module and one view module per platform.** The shared module holds models, view models, validation, REST interfaces and services and compiles wherever the family does. A view module is thin: it turns view models into native widgets.
* **The kernel knows no widget.** It knows components, hosts and positions. Everything a developer sees in a block besides control flow comes from a platform module.

---

## 5. Modules and dependencies

### 5.1 Modules

All **[P]**. Artifacts are `scala-ee-ui-*`, packages `com.anjunar.scalaee.ui.*`.

| Module | Built for | Depends on | Holds | Does not hold |
|---|---|---|---|---|
| `scala-ee-ui-core` | JVM, Scala.js, Scala Native | `scala-ee-property` | The kernel: components, runtime, hosts, slots, detached children, the cell contract; the DSL's base (`render`, `child`); control flow; `Context`; `TextValue` and i18n; the dispatcher's and the error handler's interfaces; the root's environment | Any widget, any toolkit type, any `js.*` or `java.*` type the three platforms do not share |
| `scala-ee-ui-testkit` | JVM, Scala.js, Scala Native | core | A headless backend that records native operations; a manual dispatcher with virtual time; the conformance scenarios (section 18) | |
| `scala-ee-ui-forms` | JVM, Scala.js | core, `scala-ee-property-resolution`, `-path`, `scala-ee-validation`, `-validation-property` | The form session over a model, fields by typed path, converters, dirty state, messages as one derived value (2.0, sections 7 and 8). Built in UI4 **[V]** (E-UI12) | Controls |
| `scala-ee-ui-cdi` | JVM, Scala.js; Scala Native without the forms part | core, forms, `scala-ee-cdi-api`, `scala-ee-validation-cdi` | The container in the tree, `inject[T]`, a container scope per root, the container's validator and resolver for the forms (2.0, section 10). Built in UI5 for the JVM and Scala.js **[V]** (E-UI13) | |
| `scala-ee-ui-rest` | JVM, Scala.js | core, forms, cdi, the JAX-RS client and through it the mapper; since 1.1 their 1.1 | Calls that belong to a component and are cancelled with it, results delivered on the UI thread, calls superseded by the next (`Latest`), since 1.1 deferred calls of a service's trait among them (11.4), the render's request and its client filter, form sessions with the server's violations (2.0, section 9), since 1.2 the answers a page was rendered from (12.8). Built in UI5 for the JVM and Scala.js **[V]** (E-UI13); a remote list's loader is the controls' `RemoteLoader` over its calls and needs no type of its own (UI5, D6) | The client itself; its producer, which is the application's until JAX-RS 11.7 (UI5, D8) |
| `scala-ee-ui-browser` | Scala.js; since 1.2 the JVM, for a server's rendering (12.5) | core, scalajs-dom | HTML components and their DSL (package `ui.html`), the DOM backend, hydration, events, the document head, the boot | Server-only code |
| `scala-ee-ui-ssr` | Scala.js on Node.js; since 1.2 the JVM and a native image | browser | The string backend, `renderToString`, the asynchronous render, the incoming request | |
| `scala-ee-ui-browser-router`, `-viewport`, `-controls`, `-forms`, `-webauthn` | Scala.js; since 1.2 the JVM, as the browser module | browser (and forms) | scalajs-ui's modules of the same names, as 2.0 keeps them (2.0, 4.1). The router has the page contracts since 1.2 (12.7). The controls hold the contract of a remotely loaded list (pages, changes, loader) without HTTP (UI2, D11). The browser's forms are controls on the neutral forms since UI4; scala-reflect has left the build **[V]** (E-UI12) | The REST loader of a remote list |
| `scala-ee-ui-charts` | JVM, Scala.js; since 2.1 | nothing; java.time on Scala.js, for a page whose axis shows dates | What a chart calculates: scales and their ticks, the path of a line, bars beside each other, thinning, the texts of numbers and times (12.10). Built in UI9 **[V]** (E-UI31) | A chart. Any element, any holder |
| `scala-ee-ui-browser-charts` | JVM, Scala.js; since 2.1 | charts, browser | `cartesianChart` with its axes, line series and bar series, in HTML and SVG (12.10). Built in UI9 **[V]** (E-UI31) | Its layout and its look, which are `Chart.css`, a file the application takes over |
| `scala-ee-ui-browser-testkit` | Scala.js; since 1.2 the JVM | browser | Test nodes and a test root for the browser modules' suites on Node.js and the JVM; a hydration is tested in the Playwright suite instead (UI2, D10) | |
| `scala-ee-ui-remote` | JVM and Scala.js, published with 1.2 alone, removed after 1.4 (16.11) | browser | Remote's backend (16.2): the mirror of a page that runs on a server, the recorder that writes its batches, the player that shows them in a browser, the turns of a page on the JVM | What carries the messages, the runtime and its client, which are the member `scala-ee-remote`'s |
| `scala-ee-ui-remote-testkit` | JVM and Scala.js, published with 1.2 alone, removed after 1.4 (16.11) | remote | `Screen`: a browser's window that is none, which shows a page that runs on a server and does what a user does (16.9) | A test framework, a connection |
| `scala-ee-ui-javafx` | JVM, native image | core, `scala-ee-property-javafx`, `javafx-graphics` | The JavaFX backend, stage and scene, layouts, text, image, shapes, the capability DSL, the FX dispatcher | Controls |
| `scala-ee-ui-javafx-controls` | JVM, native image | javafx, `javafx-controls` | The controls, cell hosts, dialogs | |
| `scala-ee-ui-android` | JVM class files for ART | core; the Android SDK at compile time only | The Android backend on `android.view`, `android.widget` and `android.app`; the activity host; the main-looper dispatcher | AndroidX |
| `scala-ee-ui-android-x` | JVM class files for ART | android, AndroidX libraries | `RecyclerView`, AppCompat and Material widgets, fragments | |
| `scala-ee-ui-ios` | Scala Native | core | The Objective-C runtime binding (package `ui.ios.objc`) with a small C shim, the UIKit backend, the main-queue dispatcher | |

The request's list (E-UI0, 3) is met and extended: forms, CDI and REST are separate so that the core stays free of them **[R]**; the platform modules are split where the platform splits its own libraries (JavaFX graphics and controls, Android's platform and AndroidX), as scala-jfx does **(doc)** (JFX 2).

### 5.2 Layers

```text
application:   shared module (models, view models, REST interfaces, services)
               view modules: web · desktop · android · ios
                    │
platform:      browser ── ssr          javafx ── javafx-controls     android ── android-x      ios
               router · viewport       (later: javafx-forms)
               controls · browser-forms · browser-charts
                    │                        │                            │                     │
neutral:       ┌────┴────────────────────────┴────────────────────────────┴─────────────────────┘
               │   rest ── cdi ── forms       charts (numbers alone, on nothing)
               └── core ── testkit
                    │
Scala EE:      property (core, resolution, path, javafx) · reflection · validation · cdi · the JAX-RS client · json-mapper
```

### 5.3 Rules

* **The core depends on `scala-ee-property` and on nothing else** **[R]**. A tree renders without a container, without Reflection and without a toolkit; that is what makes the headless suite possible.
* **A neutral module never depends on a platform module, and platform modules do not depend on each other**, except `ssr` on `browser`, which shares its HTML components.
* **No member of the family depends on Scala EE UI**, so there is no cycle **[R]**. `scala-ee-property-javafx` stays in Property's repository and is used, not copied.
* **The forms need neither REST nor a container** (2.0, 4.2). They take their validator and resolver from the tree.
* **A platform type never appears in a neutral module's API**, and a view model never names a type of `scala-ee-ui` at all. A class-file and IR scan checks the first, as the family checks forbidden APIs (RS 13).
* **Where a module is built follows its dependencies.** The forms and REST exist where Validation, the mapper and the JAX-RS client exist. For iOS that is a gap, stated in 15.5 and asked in Q-UI8.

### 5.4 Platforms and build

| | Proposal |
|---|---|
| Scala | 3.9.0, and 3.10.1 in CI, as the family |
| Build | sbt 2.1.2 with a project matrix for the neutral modules. The Android application shell and the iOS application are built by their platforms' own tools (14.2, 15.2) |
| Scala.js | The family's plugin version (1.23.0 in CDI's guide); ES modules as 1.1.7 |
| Scala Native | 0.5.13 or later; iOS needs it **(web)** |
| JavaFX | Compiled against OpenJFX 25 LTS, tested also on 26, whose headless platform a CI can use (Q-UI11) |
| Android | `minSdk` 26 **[A]** (A-UI9), compiled against a current SDK |
| iOS | A current deployment target, arm64 devices and arm64 simulators **[A]** (A-UI15) |
| Repository | One repository `scala-ee-ui` for the core and all platform modules **[D]** (Q-UI2) |

---

## 6. The component model and its lifecycle

All of this section is **[P]** (ADR-UI02). It is scala-jfx's kernel **(doc)** (JFX 3.1, 3.2) with the holders exchanged and two additions from scalajs-ui: adoption of existing nodes (6.4) and keyed children (6.7). The names `AbstractComponent`, `AbstractCustomComponent`, `Runtime`, `DslLayer` and `Context` are those both frameworks already share.

### 6.1 Types

```scala
package com.anjunar.scalaee.ui.component

/** A native node as the kernel sees it: a DOM node, a string node of a server render, a JavaFX Node, Tab or MenuItem,
  * an Android View, a UIView or UIViewController. */
trait HostNode:
  def underlying: Any

/** A component that takes physical children. A backend implements it; only the kernel calls it. */
trait ChildHost:
  private[ui] def attachChild(child: HostNode, before: Option[HostNode]): Unit
  private[ui] def moveChild(child: HostNode, before: Option[HostNode]): Unit
  private[ui] def detachChild(child: HostNode): Unit
  /** A node that exists already and becomes this child's (6.4); `None` has one created. */
  private[ui] def adoptChild(child: AbstractComponent): Option[HostNode] = None
  /** The index into `wanted` of a child that must not move during a reorder, such as JavaFX's focus owner; -1 for none. */
  private[ui] def pinnedChild(wanted: IndexedSeq[AbstractComponent]): Int = -1
  /** Called with the nodes about to move; the result runs after the move, and after its rollback. */
  private[ui] def captureFocus(moving: Seq[HostNode]): () => Unit = () => ()

abstract class AbstractComponent:
  final def parent: Option[AbstractComponent]
  final def children: IndexedSeq[AbstractComponent]       // the logical children, in order
  final def isBound: Boolean                              // part of a tree
  final def isDisposed: Boolean
  def isVirtual: Boolean                                  // has no native node of its own

  def compose(): Unit = ()                                // builds the children; runs once
  def afterCompose(): Unit = ()

  final def own(subscription: Subscription): Subscription // released when the component is unmounted
  final def dispose(): Unit                               // idempotent

  private[ui] def createHostNode(): HostNode | Null       // a backend's base classes implement it; null if virtual
  private[ui] def physicalHosts: Seq[HostNode]            // what this subtree contributes to its child host

/** A component without a native node: what an application extends, and what control flow is made of. */
abstract class AbstractCustomComponent extends AbstractComponent

/** A virtual child that stands for one named place of a container. */
abstract class SlotComponent extends AbstractComponent with ChildHost

object Runtime:
  def mount[A <: AbstractComponent](component: A, parent: AbstractComponent, index: Int = -1): A
  def mountDetached[A <: AbstractComponent](component: A, owner: AbstractComponent): A
  def mountRoot[A <: AbstractComponent](component: A, host: ChildHost, environment: UiEnvironment): A
  def unmount(component: AbstractComponent): Unit
  def move(component: AbstractComponent, parent: AbstractComponent, index: Int): Unit
  def reorderChildren(parent: AbstractComponent, order: IndexedSeq[AbstractComponent]): Unit
```

`own` is 1.x's `addDisposable` and scala-jfx's `addSubscription`; the handle is Property's `Subscription` (2.0, statement 2 **[D]**), and `own` returns it so that a call can stay an expression.

**What the spikes changed** **[V]** (E-UI5, E-UI6). Draft 0.2 simplified where scala-jfx had its reasons, and S2 went back to scala-jfx: `createHostNode()` answers a node or `null` instead of an `Option`, which saves an allocation per mount; `pinnedChild` and `captureFocus` are the two seams that 6.5's move describes in words; `UiEnvironment` carries `checkThreads` (6.6). S1 showed that the DSL works without a cursor parameter when the kernel keeps one internal value, the cursor of the component it is working on, and that every query of 1.x's cursor about the render can be asked of the component in scope (7.7).

Each backend adds typed base classes on top, as scala-jfx does with `NodeComponent[N <: Node]` **(doc)**: `ElementComponent` in the browser, `ViewComponent[V <: View]` on Android, `UIViewComponent[V]` on iOS. The untyped `tagName` of 1.x disappears from the common class (2.1).

### 6.2 Hosts

A container is whatever implements `ChildHost`. The kernel does not know what kind it is.

| Kind | Browser | JavaFX **(doc)** (JFX 3.2) | Android | iOS |
|---|---|---|---|---|
| A list of children | every element | `Pane`, `Group`, `ToolBar`, `SplitPane` | `ViewGroup` (`addView(child, index)`) | `UIView` subviews; `UIStackView` arranged subviews |
| One child | | `ScrollPane`, `TitledPane`, `Scene` | `ScrollView`, the activity's content view | a view controller's `view`, a scroll view's content |
| Named places (`SlotComponent`) | | `BorderPane.top`, `Labeled.graphic`, `Tab.content`, `DialogPane` | a toolbar's title and menu | a navigation item's title view and bar buttons |
| Children that are no views | text and comment nodes | `Tab`, `MenuItem`, `TableColumn`, `TreeItem` | `MenuItem`, fragments | view controllers in a navigation or tab-bar controller, gesture recognisers |
| Cells, filled by the toolkit (6.8) | a virtual scroller | `ListView`, `TableView`, `TreeView` | `RecyclerView`, `AdapterView` | `UITableView`, `UICollectionView` |
| Subtrees with their own root (detached, below) | overlays in a viewport | `Stage`, `Dialog`, `Popup`, `Tooltip` | `Dialog`, `PopupWindow` | presented view controllers, popovers |

Rules a backend's hosts follow:

* **A host checks what it is given** and rejects a child it cannot take with a message that names both ("`TabPane` takes only `tab { … }`"). Where the DSL can know the parent's type, the mistake does not compile (8.2).
* **`attachChild` and `moveChild` are different operations**, because several toolkits refuse to insert a node that is already a child **(doc)** (JFX 3.2). A host that cannot move removes and inserts.
* **A slot is emptied before it is filled.** Control flow tears the old branch down before it builds the new one (6.7), so a single-child host never sees two children.
* **An `AdapterView` or a table view is not a child host.** It refuses children added from outside **(k)**; its content is cells.

**Detached children.** Some subtrees belong to a component logically and hang elsewhere physically: a dialog, a popup, a second window, the content of a cell. `Runtime.mountDetached(root, owner)` makes `owner` the parent for lifecycle, context values and theme, and keeps the subtree out of the owner's physical children **(doc)** (JFX 3.2). Releasing the owner releases them in the same traversal. A detached root is a component with a node or a slot; a virtual one would have no place for its children's nodes, and the kernel refuses it with a message **[V]** (E-UI5, F2: scala-jfx would have put them into the owner's host, though none of its callers does).

### 6.3 Position

Where a child goes physically is computed, never passed in **[P]** (ADR-UI05). The algorithm is scala-jfx's **(doc)** (JFX 3.2):

```text
Logical tree                          Physical children of the VBox
VBox                                  [ Label A, Label B, Label C1, Label C2, Button D ]
├─ Label "A"
├─ when(…)         ← virtual
│  └─ Label "B"
├─ foreach(…)      ← virtual
│  ├─ Label "C1"
│  └─ Label "C2"
└─ Button "D"
```

* `nearestChildHost(c)`: `c` if it is a child host, else its parent, through virtual components only. Reaching a physical component that takes no children is a composition error.
* `firstPhysicalHost(c)`: its own node if it has one; nothing if it is a slot; else the first of its children that has one.
* `nextPhysicalHostAfter(parent, index)`: the first following sibling with a physical host, continuing upwards through virtual parents until the child host is reached. The result is the node to insert before, or the end.

Two rules came out of the spikes **[V]**:

* **Every position is derived from the logical children list**, and from nothing a statement keeps on the side. 1.1.7's `Foreach` placed a new row's node by its own list and its component by the children list; with a foreign child mounted into the `Foreach`, which 1.x allows, the two disagreed (E-UI6, F8). Deriving both from the children list, as this algorithm does, made them agree, and UI1 keeps the case as a test.
* **Each component keeps its index among its siblings as a hint**, set by its last mount, move or reorder. Climbing through a virtual parent checks the hint in constant time and searches the siblings only when it is stale. Without it, scala-jfx's kernel mounts a list of n rows in O(n²): 3.3 µs per row at 10,000 rows on the JVM, against 0.06 µs with the hint (E-UI5, F1). Removing rows far from their hint still searches; whether a maintained index is worth its upkeep is decided by UI1's measurements.

**Markers are a backend's option.** JavaFX, Android and iOS have none, since an invisible dummy node disturbs spacing, dividers and style indices **(doc)**. The browser keeps the comment anchors of 1.x for its virtual components: there a virtual component contributes a run of nodes, from its start anchor to its end anchor, and `physicalHosts` returns that run. The server's markup therefore stays what it is (B-UI3), hydration keeps its boundaries (7.6), and the kernel's algorithm is the same, since an anchor is a physical host like any other. Whether the browser could drop anchors later is a measurement and not part of this design.

### 6.4 Adoption

On three of four platforms a native node never exists before its component. In the browser it does, after a server render. The kernel has one notion for that **[P]** (ADR-UI04): before it creates a node, it asks the child host whether it has one to adopt.

```scala
host.adoptChild(component) match
  case Some(node) => component.bind(node)                       // already in place: nothing is attached
  case None       => val node = component.createHostNode()      // a new node
                     host.attachChild(node, nextPhysicalHostAfter(parent, index))
```

Every host except the browser's hydrating ones answers `None`, at the cost of one virtual call per mount. What the browser's hosts do is section 7.6. Adoption by name, such as a view found in an inflated Android layout or an outlet of a nib file, would use the same seam and is not designed here **[E]**.

### 6.5 Lifecycle

The request asks to tell three things apart (E-UI0, 4). They are different objects with different lifetimes:

| | What | Lifetime | Seen by |
|---|---|---|---|
| **Component lifecycle** | The states of a component: created, bound, composed, moved any number of times, disposed | From `mount` to `unmount` | The component's hooks; `own` |
| **Composition context** | The innermost component of a block, as a given of its exact type | One block | Every DSL call inside the block |
| **Physical insertion position** | A child host and the node to insert before | One structural operation | The kernel and the backend only |

A fourth lifetime is the platform's: the object that owns a root.

| Platform | A root is mounted | and unmounted |
|---|---|---|
| Browser | at boot, by hydrating or by rendering into the document | when the page goes, or explicitly |
| Server render | per request | when its string has been produced |
| JavaFX | when a `Stage` is opened | on `WINDOW_HIDDEN` **(doc)** (JFX 3.6) |
| Android | in `Activity.onCreate` | in `onDestroy`; a configuration change destroys the activity, so the tree is built again over view models that outlive it (14.4) |
| iOS | in a view controller's `viewDidLoad` | when the controller is dismissed or released |

A platform's further states (an activity resumed, a view controller visible, a window focused) are offered as holders by its module, so that `when(activity.resumed) { … }` needs no mechanism of its own.

**Mount**, in this order **(doc)** (JFX 3.1):

1. The component is entered into the tree: its parent, its place among the children.
2. Its node is adopted or created and attached (6.3, 6.4). A virtual component skips this.
3. `compose()` runs and builds the children, each by these same steps.
4. `afterCompose()` runs.

Binding comes before composing, because a virtual component's children find their child host through the parents. In consequence a component's DSL block writes to a node that is already attached. A server render and JavaFX do not mind; a browser lays out once per task, so whether it costs anything there is measured with B-UI4 in UI2 before anything changes (E-UI5, F5). Composition is synchronous: mount, block and a possible rollback happen within one turn of the UI thread, so a half-built subtree is never shown. The one exception is the asynchronous render of the server and its hydration (12.3). If a step fails, what was built is taken down again, the component leaves the tree, and the failure is rethrown with any cleanup failure attached to it.

**Unmount:**

1. The topmost native nodes of the subtree are detached, as one structural change and not one per descendant.
2. The subtree is released from the bottom up: children in reverse mount order, detached children likewise, then the component's own subscriptions last in, first out.
3. A failing cleanup never stops the next one. The first failure is thrown at the end, the others are attached to it (`addSuppressed`).

`dispose()` is idempotent; a DSL call on a released component throws at once.

**Move.** `Runtime.move` and `reorderChildren` move native nodes and keep the component, its children, its subscriptions and its state. A move to another parent is refused if it would change the context values the subtree has already resolved **(src)** (both frameworks). `reorderChildren` moves the fewest nodes by a longest increasing subsequence, and a backend may name a child that must stay where it is, as JavaFX does for the one that holds the focus **(doc)** (JFX 3.2).

### 6.6 The root and its environment

What 1.x's cursor carried about the render (Mat. 1.2), and what scala-jfx passes as lexical givens, belongs to the root of a tree **[P]** (ADR-UI09):

```scala
final class UiEnvironment(
    val dispatcher: UiDispatcher,                       // the tree's UI thread (10.1)
    val errors: UiErrorHandler,                         // failures of asynchronous callbacks
    val i18n: I18nRuntime = I18nRuntime.Identity,       // the locale as a holder, and the catalogues
    val checkThreads: Boolean = true                    // the kernel refuses structural changes off the UI thread (10.1)
)
```

Under `I18nRuntime.Identity`, the default, a translatable message is its source text and a plain value: it registers no listener, so a tree without catalogues pays nothing for i18n **[V]** (E-UI9). The environment also runs a task for the kernel, `run(where)(task)`, which sends a failure to `errors`, and has an `executionContext` that runs each continuation on the UI thread, in a batch, with its failure sent to `errors` (T2, T6).

A component reaches it through its root in constant time. What a kind of root adds is provided on the root as context values (6.9): the browser's render session with its mode (client, hydrating, server) and its pending futures; the incoming request of a server render; an Android activity's `android.content.Context`; a JavaFX scene's stylesheets. Nothing of it is a process-wide variable, for three reasons: a server renders several requests interleaved in one event loop **(doc)** (2.0, 2.3); a desktop application has several windows; and a Remote server would hold one tree per session (section 16).

**A root is handed over whole.** Whoever renders a tree gets the root component, by name, and mounts it: `UiServer.renderToString(root)` and not a function that receives a position and mounts more after the root. In 1.1.7 one fixture used that function to mount after its root; S1 moved the work into the root's composition with the same markup **[V]** (E-UI6, F10). A hook after the mount is added only if UI2 finds a caller that needs one.

### 6.7 Control flow

Control flow is part of the core and is written once **[P]** (ADR-UI08). Each construct is a virtual component over the kernel.

```scala
package com.anjunar.scalaee.ui.statement

def when(active: ReadOnlyProperty[Boolean])(body: AbstractComponent ?=> Unit)(using AbstractComponent): Condition
def whenElse(active: ReadOnlyProperty[Boolean])(body: AbstractComponent ?=> Unit)(orElse: AbstractComponent ?=> Unit)
    (using AbstractComponent): Condition

def foreach[V](items: ReadOnlyListProperty[V])(body: V => AbstractComponent ?=> Unit)(using AbstractComponent): Foreach[V]
def foreachIndexed[V](items: ReadOnlyListProperty[V])(body: (V, ReadOnlyProperty[Int]) => AbstractComponent ?=> Unit)
    (using AbstractComponent): Foreach[V]
def foreach[V, K](items: ReadOnlyProperty[Seq[V]], key: V => K)(body: ReadOnlyProperty[V] => AbstractComponent ?=> Unit)
    (using AbstractComponent): KeyedChildren[V, K]

def dynamic[V](value: ReadOnlyProperty[V])(body: V => AbstractComponent ?=> Unit)(using AbstractComponent): Dynamic[V]
def dynamic(component: ReadOnlyProperty[AbstractComponent])(using AbstractComponent): Dynamic[AbstractComponent]
```

`foreach` over a `ReadOnlyListProperty` applies the steps of a change in order (Prop. 7.3):

| Step | The kernel |
|---|---|
| `Inserted(index, elements)` | mounts one child scope per element at `index` |
| `Removed(index, elements)` | unmounts the scopes at `index` |
| `Replaced(index, oldElements, newElements)` | unmounts and mounts in place |
| `Moved(from, to)` | `Runtime.move`: the native nodes move, nothing is rebuilt |
| `Permuted(from, permutation)` | `Runtime.reorderChildren`: the fewest moves |

The keyed form is scalajs-ui's `KeyedChildren`: for a source that is a whole sequence and not a list of steps, it keeps the component of a key that remains and hands it the new value through a holder. `ListProperty.setAll` needs no keyed form: Property delivers a small diff, so a reload of `[a, b, c, d, e]` as `[a, b, x, d, e, f]` arrives as `Replaced(2,[c],[x]) Inserted(5,[f])` and the plain `foreach` rebuilds two rows; only a list with nothing in common arrives as the removal of all and the insertion of all **[V]** (E-UI9, F20, which corrects S2's F6). A `SetProperty` and a `MapProperty` render through the keyed form, by element and by key, in their insertion order (Prop. 7.2) **[V]** (E-UI9).

The invariant of every construct is **tear down before build** **(doc)** (JFX 3.5). The same constructs run on every backend unchanged; a backend only exports them.

Two rules for whoever writes a construct, both from the spikes **[V]**:

* **A block is stored as a function or as a context function type, never inside a union or an `Option`.** Scala 3 applies a context function at once, with whatever component is in scope, when it is stored as `(AbstractComponent ?=> Unit) | Null` or wrapped in an `Option` (E-UI5, F4). The statements store a block as `() => …` or keep the context function type itself.
* **The kernel's scope helpers are `inline`.** A helper that sets the component a block runs for, and restores it afterwards, cost about 5 % on the mount of a row when it took a closure; inlined, nothing (E-UI6, F12).

`dynamic(component: ReadOnlyProperty[AbstractComponent])` wins overload resolution against `dynamic[V](value)(body)` when `V` is a component (E-UI5, F3). The body form is of no use for components, so this is harmless, and UI1 kept 1.x's name for the component form; a compile-time check of Tier 0 holds both forms as they are **[V]** (E-UI9).

1.x's statements differ from these in two places a migration meets: its unkeyed `foreach` over a `ReadOnlyProperty[Seq[V]]`, and `foreachIndexed` with a plain `Int` (E-UI9, F29). UI2's migration needed nothing new for them **[V]** (E-UI10): the unkeyed `foreach` over a sequence is `dynamic` over it, which rebuilds as 1.x did; 1.x's `keyedChildren` is the keyed `foreach`, whose row gets a new value through a holder; a plain `Int` index becomes an index property.

### 6.8 Cells

A virtualised list creates and recycles its rows itself. Its content is not children but cells, and the kernel has one contract for them **[P]**, taken from scala-jfx's `CellMountHost` **(doc)** (JFX 4.2):

* The content of a cell is a **detached child** of the list component. It is released with the list, or when the toolkit discards the cell.
* **Declarative mode:** `cell { item => … }`. The content is unmounted and mounted when the cell shows another item.
* **Bound mode:** `cellBound { item => … }` with `item: ReadOnlyProperty[V]`. The content is mounted once per recycled cell, and showing another item is one write to that holder.
* The list's data is a `ReadOnlyListProperty`. The backend translates its steps into the toolkit's notifications: an `ObservableList` change through Property's bridge on JavaFX, `notifyItemRangeInserted`, `-Removed`, `-Moved` and `-Changed` on a `RecyclerView.Adapter`, `performBatchUpdates` on a table or collection view. No diff is computed, since the steps are exact.
* **A cell's content is one component**, as a toolkit's cell graphic is one node: several are put into a container (E-UI9, F23).

The kernel's part is `CellMount` (one per cell: `show(item)`, `clear()`, `release()`) over a `CellRenderer`, `Declarative` or `Bound`; the content is a detached slot of the list **[V]** (E-UI9).

### 6.9 Context

`Context.create[A](name)`, `provide(value)` on the component in scope and `inject`, which walks up the logical tree, through virtual components, slots and detached children **(src)** (both frameworks). It stays as it is. UI1 added `require`, which fails with the key's name and the component's when no ancestor provides a value **[V]** (E-UI9). It is the framework's own means for values that are scoped by the tree, which CDI's scopes are not (2.0, 10.1).

### 6.10 Identity

A component is an object, and it is the same object from mount to unmount. Nothing re-creates it: a change of state writes to its native node, a move keeps it, a keyed `foreach` keeps it for as long as its key remains. This is the identity bindings, focus and scroll positions hold on to. Two other identities are derived and belong to one backend each: the position of a server node with its anchors' labels, which hydration matches (12.2), and an id a Remote backend would assign when it attaches a node (16).

---

## 7. The cursor: a critical evaluation

### 7.1 What it is today

`Cursor` has four implementations and about twenty members, and they answer three different questions (Mat. 1.2) **(src)**:

1. **Where does a node come from?** A `DomCursor` creates it, an `SsrCursor` creates a string node, a `HydratingCursor` takes the next node the server sent.
2. **Where does it go?** Into the cursor's parent, at its end or before a given node.
3. **Which render is this?** Its pending futures, whether it hydrates, whether it runs in a browser, its URL, what to do when hydration completes.

Only the first is the cursor's own. The second is a pair of a parent and a sibling that the logical tree already determines. The third is state of the render and not of a position in it.

### 7.2 Which of its aspects are common

The request lists the candidates (E-UI0, 4).

| Aspect | Common to all platforms? | Where it lives here | Needs a cursor? |
|---|---|---|---|
| Hierarchical composition | Yes | The logical tree (6.1) | No |
| Child scopes | Yes | The context function `A ?=> Unit` (8.2) | No |
| Mount and unmount | Yes | `Runtime` (6.5) | No |
| Insert, remove, move | Yes, as intents; the operation differs per container | `Runtime` computes, `ChildHost` performs (6.2) | No |
| Insertion position | As a logical index, yes. As "before this node", only where a container is a list | Computed per operation (6.3) | No |
| Slots | Yes, wherever a toolkit has containers that are not lists, which is everywhere but the DOM | `SlotComponent` (6.2) | No; a cursor cannot express a slot |
| Dynamic components and control flow | Yes | The core's statements (6.7) | No |
| Stable component identity | Yes | The component object (6.10) | No |
| Nodes that exist before the component | Browser only | `ChildHost.adoptChild` (6.4) | **Yes, inside the backend** |

### 7.3 Do JavaFX, Android and iOS need a cursor?

No **[P]**. A typed composition context is enough, for three reasons.

* **It has been done.** scala-jfx has no cursor and carries JCommander, with conditional and repeated content in panes, slots, tabs, menus, table columns, dialogs and cells **(doc)**, **(src)** (Mat. 3, 4).
* **A cursor models a list of siblings, and these toolkits are not lists of siblings.** "Insert before this node" means nothing for `BorderPane.center`, for the content of a `ScrollView`, for a navigation stack or for an adapter's cells. The component that owns the container knows what an insertion is; a position object handed around by the DSL does not.
* **Their nodes never pre-exist.** Without a source of existing nodes, what remains of a cursor is the parent and the index, and both are in the tree.

Names such as `FxCursor`, `AndroidCursor` and `IosCursor` (E-UI0, 4) therefore have no counterpart in this design, and no common cursor interface is defined. This follows the request's own rule not to force an abstraction.

### 7.4 Does the browser need one?

For a client render, no: the DOM backend's hosts create nodes and insert them at the computed position. For a server render, no: the string backend's hosts do the same with string nodes. For hydration, yes, in one sense: something has to walk the server's nodes in order and hand each to the component that claims it. That is a stream with a position, and it is what `HydratingCursor` is at its heart **(src)**.

### 7.5 Options

| | Option | For | Against |
|---|---|---|---|
| A | The cursor stays as it is, in the browser. Each platform has its own kernel | No change to 1.x | Two kernels today and four tomorrow; control flow written per platform; the request's point |
| B | A generalised cursor in the core, on every platform | One signature everywhere | Ceremony without function on three platforms; cannot express slots or cells (7.3) |
| B′ | One kernel without a cursor. The browser's DSL alone keeps its second parameter and passes it to its backend | Hydration is reached as today; the browser's sources change least | The browser's signatures differ from every other platform's; the core's control flow cannot serve the browser as it is, since its blocks would need the cursor; stale cursors remain possible |
| **C** | **One kernel without a cursor, and no cursor in any DSL. The stream of server nodes is state of the browser backend's hosts** | One context parameter everywhere; control flow shared in full; a block is one closure; a stale cursor cannot exist | Every browser signature changes, mechanically (19.1); the way into the most delicate code of 1.x changes, so it must be proven first |

### 7.6 The proposal: C

**[D]** (Q-UI3). The owner's condition, that the spike S1 holds, is met **[V]** (7.7, E-UI6); the details are **[P]** (ADR-UI03, ADR-UI04). Hydration keeps its logic and loses its parameter.

* **A host holds the stream.** When an element or an anchor range is adopted from the server's markup, its host starts a stream over that node's children: the next node, the end of the range, the mode (`Strict`, `Head`, `Adopt`), and the session. This is the state a `HydratingCursor` holds today, in the place where `Runtime` already stores it per component (`_contentCursor`) **(src)**.
* **`adoptChild` claims.** While the session is open, a mount into such a host takes the next node, by the rules of today's `claimElement`, `claimText`, `claimComment`, `claimRange` and `adoptRange`: whitespace skipped for elements and never for text, the empty-text anchor replaced by a text node, the head matched by tag, the fault message with path and context. The code moves; it is not rewritten.
* **A node created during hydration never claims.** A host that was created and not adopted answers `None`, so everything below it is inserted. This is today's insertion cursor.
* **After the session completes, nothing claims.** Every stream is closed, strict hosts check that all their nodes were claimed, and the callbacks registered for the end of hydration run. This is what `fresh` decides today, per captured cursor.
* **Insertions asked for while the session is open are deferred** to its completion where 1.x defers them (`DeferredHydrationCursor`) **(src)**.
* **A hydration boundary** is a host with a local session that falls back to a client render for its range, as today.
* **The render's state is the root's** (6.6): pending futures, mode, URL.

* **What components ask a cursor today stays available without one.** Outside the core's own render package, code uses a cursor almost only in its third role **(src)** (Mat. 1.2): `isBrowser`, `isHydrating`, `afterHydration { … }`, `asyncContext`, `browserUrl`. In the browser module these are functions that take the component in scope and ask its root's session (12.1).

What a developer loses is a parameter that held no information of its own: in the places read, a cursor that is used to mount is always the one that belongs to the component it is used with (Mat. 1.2).

### 7.7 What would prove it wrong, and what S1 found

**The result first** **[V]** (E-UI6, S1 report). In a copy of 1.1.7's core the cursor was removed from every component and DSL signature: `compose()`, `afterCompose()`, blocks of type `A ?=> Unit`, factories `(using AbstractComponent)`. All 171 unit tests of the core's 24 suites and all 38 Playwright runs of its browser application, 19 tests in Chromium and Firefox, pass as they did on 1.1.7. Among them are every hydration test of the core: the textarea that keeps its live value, focus and selection; the hydration boundary with a failed preflight, a wrong text, a wrong tag and an extra node; disposing a claimed and a recovered boundary. No expectation changed, and no case needed a position that the tree does not determine. B′ is not needed.

How S1 finds the cursor without the parameter is the precondition of 7.6: the kernel keeps, per component, the cursor in effect while it works on that component (the mount cursor while the host is bound, the content cursor while it composes, the isolated cursor of a boundary's attempt, the target's cursor in `renderInto`, the cursor captured for a `FetchComponent`'s late render), and every mount asks for it. Each caller of 1.1.7 had passed exactly that cursor. The queries of the third role became `Rendering.isBrowser`, `isHydrating`, `browserUrl`, `asyncContext` and `afterHydration { … }`, each `(using AbstractComponent)`. The one public signature that keeps a cursor is the root's mount, where it names the render's target and not a position; 7.6 replaces even that with hosts that hold the stream, which is UI2's work.

What S1 did not reach: the modules other than the core (router, forms, editor, bridge, components), among them the editor's toolbar that stores a cursor; WebKit, which is not installed on the machine that ran it; the timing of hydration in a browser (B-UI4). UI2 reads the toolbar first.

**The claim as draft 0.2 put it.** The claim that the cursor is a function of the component rests on a reading of `DslLayer`, `Runtime`, the statements and a search for stored cursors, not on every one of the 589 tests **[A]** (A-UI1). Places to look at first: `KeyedChildren`, which uses an initial cursor for its first render and the content cursor afterwards; `FetchComponent`, which composes after a future has completed; `HydrationBoundary`; the textarea's content, which a component claims itself; the document head; the editor's toolbar, which stores a cursor and was not examined. The spike S1 of phase UI0 removes the parameter in a copy of 1.1.7's core and runs its suites and the hydration tests of the Playwright suite. If a case needs a position that the tree does not determine, the fallback is B′: the kernel and the other platforms are unaffected, and only the browser keeps its parameter. S1 found no such case, among the places named here or elsewhere in the core.

---

## 8. The DSL

**[R]** The DSL looks like scalajs-ui's (the owner's correction, E-UI0). The request's own sketch, with infix `bind`, `bindBidirectional` and `:=`, is not used anywhere in this document.

### 8.1 Rules

All **[P]** (ADR-UI19), each read off scalajs-ui (Mat. 1.1) and kept by scala-jfx (Mat. 3):

| | Rule | Example |
|---|---|---|
| D1 | A component has a factory function in its companion, named after the native type in lower camel case and imported by name | `import …ui.html.VBox.vbox`, `import …ui.android.widget.LinearLayout.linearLayout` |
| D2 | What a component is about is a leading argument, followed by a block. The block is written even when it is empty | `button(i18n"Save") { … }`, `text(status) {}` |
| D3 | A block is a context function of the component's exact type. Inside it the component is the innermost scope | `vbox { spacing = 8 }` |
| D4 | Configuration is assignment. A name has a getter and a setter for a value and for a `ReadOnlyProperty` of it | `disabled = false`, `disabled = form.invalid` |
| D5 | An assignment binds one way. Editing in both directions is said in words | `bindValue(model.name)`, `input(_.name) {}` |
| D6 | An event is `onName { event => … }`. The event object is the toolkit's | `onClick { _ => save() }` |
| D7 | Children are written by nesting. A container with named places has a block per place | `borderPane { top { … }; center { … } }` |
| D8 | Control flow is the core's and reads the same everywhere | `when(…) { … }`, `foreach(items) { item => … }` |
| D9 | A component of the application is a class that overrides `compose()`; a page may be a function | `override def compose(): Unit = render(this) { … }` |
| D10 | Names inside a block are the platform's own, in the platform's spelling. The framework invents no common vocabulary (Q-UI10) | `onAction` on JavaFX, `onClick` on Android, `spacing` and `axis` on a `UIStackView` |

Against 1.x one thing changes in every signature, and only if Q-UI3 is answered as recommended: the `Cursor` is gone. `def render()(using AbstractComponent, Cursor)` becomes `def render()(using AbstractComponent)`, and `compose(cursor)` with `render(this, cursor)` becomes `compose()` with `render(this)`, which is what scala-jfx already has.

Code of the framework is written in the family's style; the examples of application code below keep the braces of scalajs-ui's demo.

### 8.2 How a block is typed

```scala
object DslLayer:
  def render[A <: AbstractComponent](root: A)(body: A ?=> Unit): Unit
  def renderInto[A <: AbstractComponent](target: A)(body: A ?=> Unit): Unit
  def child[A <: AbstractComponent](component: A)(body: A ?=> Unit)(using parent: AbstractComponent): A

// a factory (browser)
object Div:
  def div(body: Div ?=> Unit = {})(using AbstractComponent): Div = DslLayer.child(new Div())(body)

// a name with a getter and two setters (D4)
object ButtonDsl:
  def disabled(using b: Button): Boolean = b.isDisabled
  def disabled_=(value: Boolean)(using b: Button): Unit = b.setDisabled(value)
  def disabled_=(value: ReadOnlyProperty[Boolean])(using b: Button): Unit = b.own(value.observe(b.setDisabled))
```

On the typed toolkits a name such as `spacing`, `text` or `alignment` exists on many classes. scala-jfx's answer is kept for JavaFX, Android and iOS: one definition per name over a capability, resolved against the innermost scope **(doc)** (JFX 3.3, 8):

```scala
def spacing_=[C <: AbstractComponent](value: Double)(using scope: C)(using C <:< HasSpacing): Unit
```

`spacing = 8` inside a `label { … }` then does not compile, and it does not silently reach an enclosing `vbox`. What depends on the parent and not on the component (a JavaFX margin, Android layout parameters, the constraints of a `GridPane`) is checked at compile time where the parent is known from the factory's type, and otherwise resolved against the real parent when the node is attached, with a clear failure **(doc)** (JFX 3.2, 3.3). HTML keeps its open vocabulary: an attribute fits every element.

### 8.3 Completeness

**[R]** A platform's components must be expressible in full. Three layers do that **[P]**:

1. **Wrappers** for a toolkit's widgets, with typed names, written by hand as scala-jfx's are. The browser and JavaFX have theirs; Android and iOS begin with the set their samples need (Q-UI9).
2. **`configure { node => … }`** in every block gives the native object itself **(doc)** (JFX 3.1), so no setter is out of reach for lack of a wrapper.
3. **A generic wrapper** mounts any native object the application constructs: `native(new com.google.android.material.chip.Chip(context)) { configure { … } }`. Its lifecycle and position are the kernel's like any other component's.

### 8.4 Examples

One view model, four views. The view model is the shared part and names no UI type. It is the sample application's shared module (22.4), as UI1 wrote it in `sample/shared` **[V]** (E-UI9); its REST interface and its synchronisation are left out here:

```scala
final class Task(text: String, val id: String = "") {
  val title = Property(text)
  val done  = Property(false)
}

final class TaskForm {                                   // the validated form (22.4, 9.3)
  @NotBlank @Size(max = TaskForm.MaxTitle) val title = Property("")
  @Size(max = TaskForm.MaxNote) val note              = Property("")
  def clear(): Unit = Property.batch { title.set(""); note.set("") }
}

final class TaskBoard {
  val draft  = new TaskForm
  val tasks  = ListProperty[Task]()
  val open   = computed { tasks().iterator.count(task => !task.done()) }
  val canAdd = computed { val t = draft.title().trim; t.nonEmpty && t.length <= TaskForm.MaxTitle }

  def add(): Unit = if (canAdd.get) Property.batch { tasks.add(new Task(draft.title.get.trim)); draft.clear() }
  def remove(task: Task): Unit = tasks.remove(task)
}
```

A `ReadOnlyListProperty` is no Scala collection (Prop. ADR-P07), so the count goes through `iterator` (E-UI9, F26). A view binds the form's fields and shows live validation's messages beside them (9.3); when it shows them, on touch or on submit, is the forms layer's, since live validation validates at once (F27). UI4 shows a control's own messages once the user changed it or `validate()` asked for them, and while it is editable **[V]** (E-UI12).

**Browser** (`scala-ee-ui-browser`). HTML elements, CSS classes, DOM events:

```scala
final class TaskPage(board: TaskBoard) extends AbstractCustomComponent {

  override def compose(): Unit = render(this) {
    vbox {
      classes = Seq("task-page")
      style { gap = "12px" }

      hbox {
        input {
          placeholder = i18n"What needs to be done?"
          bindValue(board.draft.title)
          onKeyDown { event => if (event.key == "Enter") board.add() }
        }
        button(i18n"Add") {
          classes = Seq("calm-action", "calm-action--primary")
          disabled = board.canAdd.map(!_)
          onClick { _ => board.add() }
        }
      }

      text(board.open.map(count => s"$count open")) {}

      foreach(board.tasks) { task =>
        div {
          classes = "task-row"
          classIf("is-done", task.done)
          checkbox { bindValue(task.done) }
          text(task.title) {}
          button(i18n"Remove") { onClick { _ => board.remove(task) } }
        }
      }
    }
  }
}
```

**JavaFX** (`scala-ee-ui-javafx`, `-controls`). The scene graph's containers and slots, JavaFX CSS, JavaFX events:

```scala
final class TaskPane(board: TaskBoard) extends AbstractCustomComponent {

  override def compose(): Unit = render(this) {
    borderPane {
      top {
        toolBar {
          textField {
            promptText = i18n"What needs to be done?"
            bindValue(board.draft.title)
            onAction { _ => board.add() }
          }
          button(i18n"Add") {
            disable = board.canAdd.map(!_)
            onAction { _ => board.add() }
          }
        }
      }
      center {
        scrollPane {
          vbox {
            spacing = 8
            padding = Insets(16)
            foreach(board.tasks) { task =>
              hbox {
                spacing = 8
                alignment = Pos.CENTER_LEFT
                checkBox { bindValue(task.done) }
                label(task.title) { classIf("done", task.done) }
                button(i18n"Remove") { onAction { _ => board.remove(task) } }
              }
            }
          }
        }
      }
      bottom {
        label(board.open.map(count => s"$count open")) { classes = Seq("status") }
      }
    }
  }
}
```

**Android** (`scala-ee-ui-android`, `-android-x`). Views, view groups, layout parameters, a recycled list. A sketch until the proof of concept **[A]**:

```scala
final class TaskScreen(board: TaskBoard) extends AbstractCustomComponent {

  override def compose(): Unit = render(this) {
    linearLayout {
      orientation = LinearLayout.VERTICAL
      padding = 16.dp

      linearLayout {
        orientation = LinearLayout.HORIZONTAL
        editText {
          layoutParams { width = 0; weight = 1f }
          hint = i18n"What needs to be done?"
          singleLine = true
          bindValue(board.draft.title)
          onEditorAction { (_, _, _) => board.add(); true }
        }
        button(i18n"Add") {
          enabled = board.canAdd
          onClick { _ => board.add() }
        }
      }

      textView(board.open.map(count => s"$count open")) {}

      recyclerView(board.tasks) {
        layoutParams { width = MatchParent; height = 0; weight = 1f }
        layoutManager = new LinearLayoutManager(context)
        cell { task =>
          linearLayout {
            orientation = LinearLayout.HORIZONTAL
            checkBox { bindValue(task.done) }
            textView(task.title) { layoutParams { width = 0; weight = 1f } }
            button(i18n"Remove") { onClick { _ => board.remove(task) } }
          }
        }
      }
    }
  }
}

final class TaskActivity extends UiActivity {
  override def content(): AbstractComponent = new TaskScreen(retained(new TaskBoard))
}
```

**iOS** (`scala-ee-ui-ios`). UIKit views, stack views and Auto Layout, a table view. A sketch until the proof of concept **[A]**:

```scala
final class TaskScreen(board: TaskBoard) extends AbstractCustomComponent {

  override def compose(): Unit = render(this) {
    stackView {
      axis = Axis.Vertical
      spacing = 12
      pin(Edges.All, to = SafeArea, inset = 16)

      stackView {
        axis = Axis.Horizontal
        spacing = 8
        textField {
          placeholder = i18n"What needs to be done?"
          borderStyle = BorderStyle.RoundedRect
          bindValue(board.draft.title)
          onPrimaryAction { _ => board.add() }
        }
        button(i18n"Add") {
          enabled = board.canAdd
          onPrimaryAction { _ => board.add() }
        }
      }

      label(board.open.map(count => s"$count open")) {}

      tableView(board.tasks) {
        cell { task =>
          stackView {
            axis = Axis.Horizontal
            switchControl { bindValue(task.done) }
            label(task.title) {}
            button(i18n"Remove") { onPrimaryAction { _ => board.remove(task) } }
          }
        }
      }
    }
  }
}
```

What is the same in all four: the class and `compose()`, `render(this)`, the factories with a block, assignment, `bindValue`, `foreach` and `cell`, `i18n`, and the view model. What differs is every name that belongs to a toolkit, which is the point.

**A form** in the browser, as 2.0 decided it (2.0, 7.2 **[D]**); the other platforms get the same field functions over their own controls (`textField(_.name)`, `editText(_.name)`) when their form modules are built:

```scala
form(profile) {
  inputContainer(i18n"Name")   { input(_.name) {} }
  inputContainer(i18n"E-mail") { input(_.email) {} }
  button(i18n"Save") {
    disabled = saving
    onClick { _ => save() }
  }
}
```

### 8.5 Scala 3 features

| Feature | Used for | Not used for |
|---|---|---|
| Context functions | Every block; the innermost scope | |
| Givens and `using` | The component in scope; `TextValue` and similar sources | Services of the framework: they come from the root (6.6), not from lexical scope |
| Extension methods | Units (`16.dp`), conversions at a toolkit's edge | Setters: they are functions in a DSL object, so that assignment works |
| `inline` | `Property.batch` (it exists); a factory's fast path for a constant | Hiding logic from the debugger |
| Macros | The `i18n` interpolator and Property's path selectors, which exist; since 1.2 the addresses and the route table of a page contract (12.7) | Generating components or bindings. A wrapper is ordinary code that can be read and stepped through |
| Opaque types | Native handles on iOS, resource ids on Android | |
| Type evidence (`<:<`) | The capability DSL (8.2) | |
| Compile-time checks | A name on a component that lacks it; a field of a form that does not exist; a child in a container that cannot take it | Layout rules of a toolkit |
| Type classes | `TextValue[T]` for the leading argument | A hierarchy of sources per setter: two overloads are plainer |

---

## 9. Binding: state on Scala EE Property

**[R]** Scala EE Property is the state of every platform; there is no second property framework (ADR-UI06).

### 9.1 One way

A setter that receives a holder registers one listener, owned by the component in scope (8.2):

```scala
label(board.open.map(count => s"$count open")) {}      // text follows the holder
disabled = board.canAdd.map(!_)                         // one native write per change
classIf("is-done", task.done)
```

* **A change costs one listener and one native setter.** Nothing is compared, nothing is re-composed. The headless backend counts it (B-UI2).
* **A constant costs nothing reactive.** `TextValue` has a fast path for a `String`, and a setter for a plain value writes once and registers nothing **(doc)** (JFX 3.5).
* **Derived values** are `map` and `computed { a() + b() }`. They are cached and tracked by Property; a view model is the place for them.
* **Text** is a `TextValue[T]` for `String`, `ReadOnlyProperty[String]`, a translatable message and a holder of one, on every platform. The translation follows the locale, which is a holder of the root's `I18nRuntime`.

### 9.2 Both ways

**[P]** (ADR-UI07). A control that edits a value implements one neutral contract of the core:

```scala
trait ValueControl[V] extends AbstractComponent:
  def value: Property[V]                      // the control's own holder
  def bindValue(source: Property[V]): Unit    // own(value.bindBidirectional(source))
```

* The control's holder adopts the source's value when the binding is made (Prop. Q-P12 **[D]**).
* **Native to holder:** the toolkit's change event writes the control's holder, inside a batch (9.4).
* **Holder to native:** a listener writes the widget. The control marks its own writes with `skipPending()` on that listener's subscription, which is what Property offers in place of guard flags (Prop. guide 2) **[V]** (E-P39, the forms' four guards rebuilt on it).
* **No overload decides the direction.** A `Property` is also a `ReadOnlyProperty`; if `value = model.name` bound back for one static type and not for the other, a type annotation would change what a screen does. `value = …` is always one way, `bindValue(…)` always both.
* A conversion between a model's type and a control's is the forms' converter, or Property's `bindBidirectional(other, to, from)`.

### 9.3 Collections

* `foreach` renders a `ReadOnlyListProperty` from its steps (6.7). A list that is replaced as a whole reports a small diff itself (`setAll`, Prop. guide 6), so a reload does not rebuild the rows.
* A virtualised list takes the same holder and translates the same steps (6.8).
* Sets and maps render keyed, in insertion order (6.7).
* `computed { tasks().size }` depends on the list; `computed { tasks.size }` does not (Prop. guide 6). The guide of this project repeats that, since it is the mistake of every first screen.

### 9.4 Batches and frames

* **Code the framework dispatches runs in `Property.batch`**: every native event handler, every task of the dispatcher, every lifecycle callback. This is 2.0's decision for the browser (Q-U10 **[D]**, ADR-U03), extended to every platform **[P]**. A handler that changes five holders causes each bound native property to be written once, with the net value.
* **Delivery is synchronous and queued** (Prop. 8). There is no scheduler between a holder and a widget. Layout and painting are coalesced by the toolkits themselves: the browser's frame, the JavaFX pulse, Android's choreographer, the run loop on iOS.
* A handler sees the old native state until it returns (2.0, 5.3).

### 9.5 A toolkit's own observables

| Platform | Its observables | Here |
|---|---|---|
| Browser | none | events write holders |
| JavaFX | `ObservableValue`, `ObservableList` | Accepted by every setter beside holders, and convertible in both directions through `scala-ee-property-javafx`, whose scope the component provides (13.2). They are the right source for a widget's own state: hover, focus, a selection model |
| Android | none in the platform; `LiveData` and `StateFlow` belong to AndroidX and Kotlin | Listeners write holders. Adapters are not planned **[U]** |
| iOS | key-value observing; Combine belongs to Swift | Target-action and delegates write holders |

A platform module offers a widget's state as a holder where an application binds to it (text, checked, selected index, focus). Such a holder is created on first use, so a widget nobody observes registers no native listener.

---

## 10. Threads and memory

### 10.1 Threads

All **[P]** (ADR-UI10). The contract is scala-jfx's **(doc)** (JFX 3.4), which is Property's rule of one thread per graph (Prop. ADR-P09 **[D]**) applied to a tree.

```scala
trait UiDispatcher:
  def isUiThread: Boolean
  def turn[A](body: => A): A = body                                         // since 1.2: now, as a turn of the UI thread (12.5)
  def execute(task: () => Unit): Unit                                       // on the UI thread, later
  def schedule(delay: FiniteDuration)(task: => Unit): Subscription
  def interval(period: FiniteDuration)(task: => Unit): Subscription
  def executionContext: ExecutionContext                                   // for the continuations of a Future
```

| Platform | The UI thread of a tree | `execute` |
|---|---|---|
| Browser | the event loop | a microtask or a timer |
| Server render on Node.js | Node's event loop, one tree per request, interleaved | the same |
| Server render on the JVM (1.2) | a turn of the tree's own, on whichever thread has it; many trees at once (12.5) | a virtual thread that runs the tree's tasks in its next turns |
| JavaFX | the FX application thread | `Platform.runLater` |
| Android | the main looper | a `Handler` on it |
| iOS | the main thread | the main dispatch queue |
| Tests | the test's thread | a manual dispatcher with virtual time, as scala-jfx's `ManualUiScheduler` |

* **T1. A tree, its holders and its native nodes belong to its UI thread.** Mounting, DSL calls and writes to a bound holder happen there.
* **T2. Nothing is marshalled silently.** Work on another thread returns through the dispatcher: `Future` continuations on `executionContext`, or `execute`. A REST call that belongs to a component delivers its result on the UI thread and delivers nothing once the component is released (11.4).
* **T3. A guard fails early.** In development, structural operations and setters check `isUiThread` and throw, instead of producing a display error some time later. The guard is the environment's, so a test and a production window can differ.
* **T4. Composition is one turn.** No frame is drawn between a mount and the end of its block (6.5).
* **T5. Timers belong to components** and stop with them. On JavaFX they do not run inside the animation pulse **(doc)** (JFX 3.4).
* **T6. Failures of asynchronous callbacks reach the root's `UiErrorHandler`.** A failure inside a handler or a listener propagates as Property defines it (Prop. guide 7).

A component reaches these rules through `UiThread`: `check(operation)` is T3's guard, which every setter of a backend calls; `runLater`, `schedule` and `interval` are owned by the component, skipped or cancelled once it is released (T5), and run their task in a batch with its failure sent to the root (T6). Tier 0 checks all of it in virtual time on three platforms **[V]** (E-UI9).
* **T7. The mutation guard of 1.x** (`HostMutationGuard`) stays the browser backend's: it catches writes to nodes the framework does not own.
* **T8. There is no main loop of the framework.** Each platform runs its own.

### 10.2 Ownership and release

All **[P]** (ADR-UI11).

* **M1. Everything a block creates belongs to the innermost component**: subscriptions, native listeners, timers, child windows, the content of cells, native handles.
* **M2. Release has one order** (6.5): native nodes detached first, then the subtree from the bottom up, each component's subscriptions last in, first out.
* **M3. Release is explicit.** Nothing depends on a garbage collector, a finaliser or a weak reference.
* **M4. A view model never holds a component or a native node.** The arrows point one way: a component listens to a view model and is removed from its listeners when it is unmounted. This is what keeps an Android activity or a JavaFX window from being held by application state.

| Platform | What must be released | What checks it |
|---|---|---|
| Browser | listeners on holders; listeners on `window` and `document`; observers | listener counts on holders after an unmount (B-UI9) |
| JavaFX | listeners on observables that outlive the node, timers, child stages | `assertCollectable`: a weak reference and a forced collection **(doc)** (JFX 6) |
| Android | listeners on holders of retained view models; the activity is reachable from every view | the same on ART, after `onDestroy` |
| iOS | retained Objective-C objects; entries of the handle table (15.4) | the handle table is empty; no object of the tree is retained |

---

## 11. Integration with the family

| Member | Used by | How | Without it |
|---|---|---|---|
| Property | core | The only dependency of the core: holders, steps, batches, subscriptions | — |
| Property, JavaFX bridge | javafx | The component is the bridge's scope (13.2) | — |
| Property, resolution and paths | forms | Fields by typed path; the logical value of a holder | no forms |
| Reflection | forms, through Property's resolution; the application's models | Models are described at build time by its sbt plugin (2.0, ADR-U04 **[D]**) | a tree renders; a form does not |
| Validation | forms | Constraints, `LiveValidation` as holders, messages (2.0, section 8 **[D]**) | no validation in forms |
| CDI | cdi | Services, clients and the validator are beans; a component is not a bean and obtains one with `inject[T]` (2.0, ADR-U06 **[D]**) | the application passes its services itself |
| JAX-RS client | rest | Calls owned by a component; form sessions; remote lists (2.0, section 9 **[D]**) | no REST layer |
| JSON mapper | rest, through the client | `read`, `merge` and, later, `track` (2.0, 9.4) | — |

### 11.1 A core without a container

**[R]** The core, the platform modules and the forms have no dependency on CDI. A suite of components needs no container, and a small tool needs none either.

### 11.2 CDI

`scala-ee-ui-cdi` is 2.0's `scalajs-ui-cdi` made neutral **[P]**: the container is provided on a root; `inject[T]` finds it through the tree; the container's validator and resolver are put where the forms look for them. A root may carry a container scope of its own, which is the request scope of a server render (2.0, 10.3) and would be the scope of a Remote session. On the desktop and on a phone an application has one container and its application scope; a window or an activity does not get a scope by default.

UI5 built it **[V]** (E-UI13). `Cdi.provide(container)` puts the container on a root, with the `FormSupport` its beans make: the `Validator` bean, a `PropertyResolver` bean or a new resolver, every `MessageCatalog` bean; a `ValidatorFactoryCustomizer` bean of the module sets Property's value access, so live validation reads a holder's logical value. `inject[T]` finds the container through the tree and fails at once, naming the type and the component. Since 1.2 a `@Dependent` bean belongs to the component that injects it and is destroyed when the component is disposed; a bean of another scope lives as long as its scope (the Anjunar stack's G-63). A root's scope is one of two: `RootScope.page` activates a request and leaves it bound, for a browser page or a desktop's UI thread; `RenderScopes.begin()` gives a server render a request of its own, activated inside the empty snapshot captured at start-up, with an execution context and a dispatcher that run every task inside the render's snapshot, and `close()` ends it there (12.3). The empty snapshot is what CDI 1.1 names `Contexts.unbound` (CDI 7.5, its draft 0.40): a body run with no request or session context active, wherever it is called. `RenderScopes` is built on CDI 1.0 and captures that state by hand when it is made, which is why it must be made where no request is active (F18). On CDI 1.1 `begin()` activates the render's request inside `Contexts.unbound`, and the condition goes **[P]**; it is a change of this project's move to CDI 1.1, not of 1.0.

### 11.3 Reflection and Validation

Nothing of either is in the core. The forms module is 2.0's design (2.0, sections 6 to 8), moved below the platforms: the form session, the fields, the converters and the messages are neutral; a control is a platform's. A model with constraints is therefore validated by the same code in a browser, in a JavaFX window and on a phone.

UI4 built it **[V]** (E-UI12). `scala-ee-ui-forms` holds `Control`, `FieldControl` (the core's `ValueControl` as a form's field), `Formular`, the bindings by path and by name, the converters, the checks, the server's violations and `FormSupport`, which a tree finds as a context (the resolver, the validator, Validation's catalogues) and which a container will provide (UI5). It runs on the JVM and on Node.js with the headless backend of the test kit; the browser's `Form`, `SubForm`, `ArrayForm`, `FieldSet` and controls are built on it. A model is described by Reflection's plug-in in the module that declares it, and only a public class is described (Refl. 7.4). One `LiveValidation` per form level and model instance validates live; a control shows the violations of its own member, rendered by Validation in the tree's locale and passed through the tree's resolver, so an application's catalogue still translates a custom text.

### 11.4 REST

`scala-ee-ui-rest` is 2.0's `scalajs-ui-rest` made neutral **[P]**. What it adds to the client is the same on every platform: a call belongs to a component, is cancelled when the component goes (the client's `Cancellation`, RS 11.4), and delivers on the UI thread. On the JVM the client completes a call on a virtual thread **(doc)** (RS 11.4), so the module re-dispatches; on Scala.js it completes in a later turn of the same loop.

UI5 built it **[V]** (E-UI13). `Calls.call(c => api.read(id, c))(result => ...)` hands the start the client's `Cancellation`, cancels the call when the component is disposed, runs the continuation on the environment's execution context and makes a render or a hydration wait for it through the core's `PendingWork` (12.3); `Latest` cancels the previous call. The render's request is a request-scoped bean that `RenderRequestFilter` reads in the caller's turn: it makes a relative address absolute against the request's origin and carries the cookie, the language and the authorisation, and in a browser it does nothing. `FormSession` sends a form's whole document, merges the answer into the model, and routes the violations of a refusal to the form. UI5 wrote "until the mapper's J6"; J6 built the mapper's change tracking (`track`), and the whole document stayed, since 2026-12-08 by decision: the owner's form of a save sends the whole object, which the server applies to its stored object with the parameter's view (the stack plan's A-RS11, `save(@PathParam("id") user: User, body: User): Future[User]`; RS 12.4) **[D]**. UI5 also had the application produce the client and the proxies of its `@RestClient` traits "until JAX-RS builds its CDI module". That module, `scala-ee-jax-rs-client-cdi` (RS 11.7), is part of JAX-RS since 1.0: a `Client` bean built from the `ClientCustomizer` beans with the filters that are beans registered, every `@RestClient` trait a `@Singleton` bean and, since 1.1, a `DeferredCalls[T]` bean for every trait with `@Path`, made on the target that a `ClientTargets` bean names. The sample still produces its own (22.4).

**Deferred calls of a service's trait** (since 1.1, the stack plan's A-U6). At the owner's decision for one JAX-RS API (the stack plan's Q-AS14), a service is one trait: the server's resource class implements it, written without `Future`, and a client calls it through JAX-RS's deferred calls (RS 11.3, its A-RS10), `client.target(base).calls[TaskApi]`, a `DeferredCalls[TaskApi]` each of whose calls is a `Future` on every platform. `Calls.call(tasks)(_.read(id))(task => ...)`, `Calls.callTry`, and `Latest`'s `call` and `callTry` take such a call: the method the lambda names, sent with the call's `Cancellation`, so that it is cancelled with its component, superseded by the next in `Latest`, delivered on the UI thread and awaited by a render or a hydration, as `call(c => api.read(id, c))` is **[V]** (E-UI16). They are inline, as `DeferredCalls.apply` is, whose macro takes the lambda apart where it is written, and forward to `call` and `callTry`, so the calls' life is the same code. A method of the trait that returns a `Future` itself gives that `Future`'s value (RS's `DeferredCalls.Flat`). The proxies of `@RestClient` traits and `call(c => ...)` stay. With JAX-RS's client module every `@Path` trait is a bean `DeferredCalls[T]` (RS 11.7); the sample's page produces its own, with the render's request filter (22.4).

**A form on a contract** (since 1.1; the stack plan's A-RS11 and D4). Where the service is a contract whose save takes the entity, a form passes its model object as the path's entity and as the body, `Calls.callTry(users)(_.save(user, user)) { ... }`. The client writes the whole object with the parameter's view, or the method's `@UseView`, and reads the answer as a new object; the form takes it, or merges it into its model through the mapper (`write` with the form's view, then `merge`), so that holders keep their identity and bindings as with `FormSession`. The violations of a refusal are read with `ServerViolations.of` and shown with `setServerViolations`, as `FormSession.submit` does. `FormSession` takes no deferred call yet; a `submit` that takes one, with the baseline, `reset` and the violations as today, is a candidate for 1.1 **[P]**. Two rules come from the stack plan's check of the entity as a parameter (its D4): an object read under a narrower view (a table's row) is not saved under a wider one, since what the narrow view did not carry is cleared on the server; and a client of the ORM's entities builds its mapper with `OrmJson.configure(builder, versions = false)`, or it never learns a version and every save is refused with 409.

### 11.5 What the family is asked for

Listed in 21.4. In short: Scala Native artifacts of Property for the core's third platform; an executor for CDI's asynchronous observers where there are no virtual threads; client engines for Android and for Scala Native; Scala Native rows for Validation and the mapper if iOS is to have forms. From U0: `cdiValidate` for applications whose beans name types of `scalajs-dom` (2.0's XR-U1, made concrete by F15), and two notes in CDI's README on carrying a request across a render's turns (XR-UI6).

---

## 12. Browser, server-side rendering and hydration

**[R]** What scalajs-ui does well stays: the DOM is built directly, a page is rendered to a string on the server and hydrated in the browser, the structure is deterministic, CSS and DOM events are used as they are, long lists are virtualised, forms validate. None of its specifics enters the core.

### 12.1 What the browser module is

`scala-ee-ui-browser` is scalajs-ui's core without its kernel **[P]** (ADR-UI12):

| Part of 1.x **(src)** | Here |
|---|---|
| `AbstractComponent`, `Runtime`, `DslLayer`, the statements, `Context`, `TextValue`, i18n | the core (section 6) |
| `HostElement`, `HostNode`, `TextNode`, `CommentNode` with their DOM and string implementations | stay, as the browser's node abstraction; elements implement `ChildHost` |
| `DomCursor` | the DOM hosts: create a node, insert it at the computed position |
| `SsrCursor` | the string hosts of `scala-ee-ui-ssr` |
| `HydratingCursor`, `DeferredHydrationCursor`, `HydrationBoundary` | the hydrating hosts: the same rules, held per host (7.6) |
| `VirtualHost` with its anchors | stays: a virtual component's run of nodes (6.3) |
| `isBrowser`, `isHydrating`, `afterHydration`, `browserUrl`, `asyncContext` of a cursor | functions of the browser module that ask the root's session: `afterHydration { … }` inside a block |
| Elements, the class, attribute, style and event DSLs, the document head | stay, in package `ui.html` |
| `HostMutationGuard` | stays |
| `ui.core.state` | gone, replaced by Property as 2.0 decided **[D]** |

Router, viewport, controls, the form controls and WebAuthn are 2.0's modules under new names (5.1).

**SVG's elements are components too**, since 2.1 **[V]** (E-UI31): `svg`, `g`, `path`, `rect`, `circle` and `line` in package `ui.svg`, and `SvgElement` for one of an application's own. They are elements of the browser like HTML's, with classes, styles, events and `setAttribute`, which writes an attribute's name as it is given. What sets them apart is where a node comes from: a document has to make it in SVG's namespace, and the component says so, `isSvg` (ADR-UI23). Markup needs nothing, since the parser knows an `svg` when it reads one, and hydration takes over the nodes that it has made. There are no typed setters for `d` or `viewBox`: an application that draws writes the attribute.

```scala
// client: hydrates a document the server rendered, or renders into an empty one
UiBrowser.boot(dom.document) { new AppDocument(request) }

// server
UiServer.renderToString(new AppDocument(request)): Future[String]
```

### 12.2 Three backends, one component code

(And a fourth in a module of its own, the mirror of a page that runs on a server: 16.2.)

| | Nodes | Position | Used |
|---|---|---|---|
| DOM | created | inserted before the computed sibling | client render; everything after hydration |
| String | created as string nodes | appended, since a server render only ever appends | server render |
| Hydrating DOM | adopted from the server's markup, in document order | already in place | the first composition in the browser |

The same components run on all three, which is what makes the structure deterministic: the browser composes the tree the server composed, and each mount takes the next server node. A hydration identity is a position plus, for a virtual component, the label of its anchors, `ui:<Label>:start` and `ui:<Label>:end`, where the label is the component's class name **(src)**. A mismatch is reported with the path and its surroundings as today, and a hydration boundary recovers by rendering its range on the client.

**The string backend takes what the DOM takes** **[V]** (E-UI19). Text and attribute values were always escaped. A name and a style value come from the application's code too, and where the code takes them from data, the DOM is the last check in a browser: `createElement` and `setAttribute` throw on a name with a character that ends it, and `style.setProperty` ignores a value that is more than one declaration. The server wrote them as they were, so the same component was safe in the browser and a script on the server. Since 1.1 (and 1.0.1) the string hosts throw an `IllegalArgumentException` for such an element's or attribute's name and leave out a style whose name or value the DOM would not take; a comment's text cannot end the comment. In the document head, a `<` in JSON-LD is written as its Unicode escape, which is the same JSON: `</script` ends a script element, and `<!--` with `<script` after it keeps it open past its end tag. What stays with the application, on both sides: where a `href` or `src` points (`javascript:` is a valid URL), and markup it hands over as markup.

### 12.3 The asynchronous render

A server render may wait for data: a component registers a future with the render, `renderToStringAsync` drains them with a timeout, and a component such as `FetchComponent` composes its content when its future completes **(src)**. In the browser the hydration session stays open until the same futures have completed, and falls back to a client render if hydration fails **(src)** (the demo's `Main`). Here the pending futures belong to the root's session (6.6), and a composition that continues in a later turn is the one exception to T4. The kernel needs nothing for it: a component that mounts children later does so by `renderInto`, and whether those mounts claim or insert is its host's answer (7.6).

Several renders are interleaved in one Node process (2.0, 2.3). Each has its own root, its own environment and, with CDI, its own request scope. That holders and the container keep interleaved renders apart was 2.0's assumption A-U4 and A-U5; U0 verified both with 2 and with 40 interleaved renders on S2's kernel and a string backend (A-UI7 **[V]**, E-UI8). It holds on two conditions, which the framework meets and not the application: every continuation of a render runs through the render's execution context, inside the snapshot its first turn captured (2.0, 10.3), and that first turn runs inside an empty snapshot, as Scala EE Servlet's first turn of a request does (CDI 1.1's `Contexts.unbound`, 11.2). `Contexts.propagating` is not enough, because it captures the contexts of whatever completes a future, a timer or another render's turn; without the empty snapshot the next render joins the previous render's request (F18). Property's delivery state was idle at every turn boundary, so it needs nothing. Since UI5 both conditions are the framework's code, `RenderScopes` in `scala-ee-ui-cdi` (11.2), and the sample's data page is rendered that way in the Playwright suite, four interleaved users with calls answered late **[V]** (E-UI13). A component that waits registers its future through the core's `PendingWork`, which the browser's render roots implement with their `AsyncRenderContext`, so the neutral REST module needs no browser type.

On Node.js a third condition holds since 1.1, also the framework's: every task of a render runs in Node's async context of the turn that started it. A host may keep a page's request in an `AsyncLocalStorage` and read it when the page calls a service, as the Anjunar stack's SSR host sets the headers of a page's calls (12.6). A JavaScript promise continues in the context of the code that registered it, but a Scala future runs its callbacks when it completes, in the context of whoever completed it; `RenderScopes` restores CDI's snapshot in each task, not the host's store. A value that several renders wait for, settings loaded once or a catalogue, therefore carried the first render's context into the others: on 1.0.0 in Javet, seven of eight pages called the service with the first page's cookie **[V]** (E-UI17). Since 1.1 `renderToStringAsync` captures `AsyncLocalStorage.snapshot()` where Node.js offers it (`process.getBuiltinModule`, Node.js 22.3 and 20.16 on) and runs each task, timer and continuation of the tree's dispatcher inside it, with `RenderScopes`' snapshot inside that; on 1.1 all eight pages were their own, and `AsyncContextSpec` shows it on Node.js **[V]** (E-UI17). A browser has no such context and is unchanged.

### 12.4 What stays out of the core

DOM types and `scalajs-dom`; `HostElement` and tag names; anchors; the stream of server nodes; hydration sessions and boundaries; the asynchronous render and its timeout; the request; the document head; the router. The core has one seam for all of it, `adoptChild` (6.4), and one place, the root's environment (6.6).

### 12.5 Rendering on the JVM

2.0 named it a non-goal (2.0, 3.2), and 1.0 left it as a later split of an artifact. Since 1.2 the browser's modules have a JVM row **[V]** (E-UI20): `scala-ee-ui-browser`, `-ssr`, `-browser-router`, `-viewport`, `-controls`, `-forms`, `-webauthn` and `-testkit`, so a server on the JVM, or its native image, renders the pages itself, with no JavaScript engine beside it.

**No split was needed.** The facades of `scalajs-dom` and the types of `scala.scalajs.js` are ordinary class files in their Scala.js artifacts, so the same sources compile for the JVM, an application's event handlers included. Calling one of them throws there, as `dom.window` does on Node.js, and a server render calls neither. The JVM row therefore depends on `scalajs-dom_sjs1_3` and `scalajs-library_2.13`, without what they need to be linked. What the engine provides is behind one seam, `Engine`, a file per platform: the dispatcher, timers, the console or `System.Logger`, `encodeURIComponent`, JSON, today's date. The calendar's names come from `java.time` instead of `Intl`.

**The UI thread is a turn, not a thread.** Node.js interleaves renders on one thread; a JVM renders as many pages at once as it has processors. Each tree has a `TurnDispatcher` of its own (10.1): whoever has its turn is on its UI thread, one at a time. The thread that mounts the tree takes the first turn, tasks and continuations take theirs on virtual threads. Three rules keep that whole:

* A tree that is made inside a turn, an editor's document inside its page, shares the turn's dispatcher.
* A continuation of the framework's never waits for a turn, it is queued for it, so two trees that wait for each other's futures cannot lock each other.
* What changes a tree from outside takes a turn: mounting and unmounting a root do so themselves, other code through `UiDispatcher.turn`.

**What an application does.** It gives a page `environment.executionContext`, the context in which the page's own continuations run in the tree's turns; on Node.js the same line changes nothing.

```scala
def render(url: String): Future[String] =
  val environment = UiServer.environment(translationsFor(url))
  given ExecutionContext = environment.executionContext
  UiServer.renderToStringAsync(environment)(new Page(url, new Api(origin)))
```

With another context a component's own `onComplete` runs on a thread of that context's, beside the tree; the framework's components (`FetchComponent`, the router's loaders, `Calls`) are right with any. Whatever the page has to show belongs into the future the render waits for: a second callback on the same future may run after the page is written. State that a program keeps in an `object` is shared by the pages of all threads and has to be safe for them.

**No reactive value is shared between trees** **[V]** . In a browser an `object` belongs to one page; on a server it belongs to all visitors at once, and a holder is not made for several threads (Prop. section 16): two trees that register with it at the same time break its list of readers, and from then on every registration fails until the process ends. The kernel had two such values, the locale of `I18nRuntime.Identity` and the empty violations of a control that no form with a validator binds. Forms that 16 threads opened at once failed in 4,800 of 4,800 cases. Neither is shared now: the runtime without catalogues hands each reader a holder of its own and a tracked read of its locale registers nothing. `scanCheck` reads the JARs of the modules a page is made of and refuses a holder in an object; `ConcurrentFormsSpec` opens the forms.

**The markup is the same**, character for character: `markupCheck` and `tier1Check` run their corpora on both and compare, and the blog's 21 public pages are byte for byte those of Node.js, so the browser hydrates either (E-UI20). Two differences are the application's to know: a whole `Double` it interpolates itself is `1.0` on the JVM and `1` in JavaScript (the framework writes its own as JavaScript does), and of 35 languages compared the calendar's names differ in five, by a space, a comma or a case (en-AU, fi, ru, uk, bg). A native image has only the languages it is built with: `-H:IncludeLocales=de,en`.

A page still reads its data through the JAX-RS client, over HTTP from its own server where that is the source. Remote (section 16) finds the browser's components on the JVM with this.

### 12.6 Who hosts the server render

On the JVM the application's server is the host: it calls `renderToStringAsync` (12.5). For JavaScript the server render is an ES module the application links (`ModuleKind.ESModule`) and an export it writes; Scala EE UI ships no host. Any engine with an event loop and `fetch` runs it: Node.js, as the UI's Playwright suite does (`npm/browser-tests/server.mjs`), or a Node embedded in the JVM by Javet, as the Anjunar stack does (its `SsrNode`: one platform thread owns the runtime, each bundle is a module of its own, a host script wraps `fetch`). The export is the application's; the stack's is `render(path, assets, application, publicOrigin, userAgent)` and answers `{ html, status }`. What it calls of the UI is the same on every host: `RenderScopes.begin()`, the render's `RenderRequest.begin`, `renderToStringAsync`.

A UI bundle runs in Javet as the stack hosts it **[V]** (E-UI17, the stack plan's A-U2): Javet 6.0.4 with Node.js 26.13.1, the stack's host script verbatim, a page whose data comes through the JAX-RS client on CDI, eight users at once, each page with its own user's data, through relative addresses that the host resolves and through absolute ones on the public origin. A bundle of 9.5 MB (`fastLinkJS`) loaded in 123 to 147 ms; the first page took about 110 ms, later pages a median of 5 ms.

**Where the headers of a page's calls are set.** Both ways work once the render keeps its async context (12.3; E-UI17): the host's patched `fetch` sets the page's cookie, language and tenant headers from its own store, or the host passes them into the bundle, which sets them through `RenderRequest.begin(origin, headers)` and `RenderRequestFilter`. The host's `fetch` stays **[P]** (A-U2, chosen under the owner's word of 2026-12-08 to settle what is not hard; he may overrule it): it enforces what a bundle cannot enforce against its own code (GET and HEAD only, `/service` on the page's own origin only, the page's calls aborted when it ends, a time limit per call); it keeps the cookie and the tenant's internal token out of a bean every component can inject; and the call the Java side makes keeps its signature. Passing the headers in would change that signature, put the token into the bundle, and gain nothing. The bundle passes the public origin and no headers, `RenderRequest.begin(publicOrigin, Nil)` **[P]**: its addresses are then absolute and `RenderRequestFilter`'s rule of the own origin applies (F-AS8), so the same bundle also runs on a host that does not resolve relative addresses, such as the Playwright suite's.

Not shown: the stack's own pages and its `fullLinkJS` bundle, the host's watchdog, heap guard and rebuild, Javet on Linux. The wire format against the stack's server is the stack plan's A-U3.

### 12.7 Pages as a contract

The router's table has paths as text, a loader reads `pathParams("slug")` from a `Map[String, String]`, and a link is a text that nothing compares with the table. Since 1.2 the pages of an application can be a contract instead **[V]** (E-UI21), as the resources of a REST service are: a trait with a method for every page. What the address carries are the method's parameters.

```scala
trait Pages:
  @At("/")                        def posts(search: Search = Search()): Page
  @At("/posts/:slug")             def post(slug: String): Page
  @At("/not-found", status = 404) def notFound: Page

object Pages extends PageContract[Pages]
```

* **A link is a call**: `routerLink(Pages(_.post(slug))) { ... }`, `Router.navigate(Pages(_.post(slug)))`, `router.hrefFor`, `router.localizedPath`, and `Some(Pages(_.notFound).path)` for `onFailure`. `Pages(...)` is a `PageAddress`; the page's method is not run. A parameter left to its default stays out of the address.
* **The table is an implementation**: `Pages.routes(new BlogPages(api))` makes ordinary `Route`s, whose loaders call the methods with the values of the address. `Page` is `RouteContext ?=> Future[AbstractComponent]`, so a method's body has the locale, the signal and the failure where it needs them.

So the compiler knows both ends. A link to a page that is not there, a value that is missing or of another type, a page without an implementation, a path whose `:name` is no parameter, two pages at one address: none of them compiles.

**What the address says is typed both ways.** `PathValue[T]` writes a value as a segment and reads it again (`String`, `Int`, `Long`, `Boolean`, `UUID`; an enum derives it); `QueryValue[T]` does it for the query (a `PathValue`'s type, an `Option`, a `Seq`; a case class derives it, a parameter per field). An application's own givens stand in the type's companion or in the contract's, where links and table find the same one. An address whose values cannot be read, `/products/abc` for a number, is not the page's: the router answers it as one that fits no route, before a loader runs. A reader that throws instead is the page's failure (`LoadFailed`). A segment that is empty, `.` or `..` would lead a browser to another page; making such an address throws.

**The order of the methods does not count.** The table is sorted, a word before a value, a value before the rest of a path (`*path`), a longer path before the one it begins with. Two paths that fit the same addresses are an error, also where their types differ. `inside = "products"` puts a page into the outlet of another.

**Written by a macro, beside the contract.** 8.5 keeps macros away from components; these write what is only text in between, an address from its parts and a table of routes, from trees the compiler has. Nothing is read at run time **[R]**. The table is a given of `PageContract`'s constructor, so it is written where the companion is declared. Written at the call of `routes` it went stale: a build that compiles only what a change concerns did not compile that file again when the contract got a page (E-UI21).

**Why a trait and not a value per page.** A value (`val post = page("/posts/:slug")`) types a link as well. But a value that no table holds is a link to a page that is not there, which no compiler sees; an abstract method without an implementation is one it does see. The trait is also the family's form of a contract (JAX-RS's `calls(_.read(id))`, 11.4).

**The language in the address.** In a tree with an i18n runtime the router puts the language before the path, `/de/posts/7`, and takes an address without one for the default language's: it is what tells two languages of a page apart, for the visitor's bookmark and for a search engine. A site in one language has nothing to tell apart, and one that keeps the language in a cookie or with the user says it there. Since 1.4 `RouterConfig(localeInPath = false)` leaves it out of all that the router writes: links, the history, `hrefFor`, `localizedPath`, the state's `browserPath`. The application says so, and the router does not conclude it from the number of languages: a site with one language may have it in its addresses, because it had more once or will have. An address that names a language is read in both cases, since old links do; the entry that the browser was opened with is the browser's and stays (16.5). One that names none says nothing of the language then: the router leaves the runtime's as it is, at the first address too, where it sets the default otherwise.

`Route`, `routerLink("/text")` and `navigate("/text")` stay as they are, for a table that is made at run time and for links that arrive as text. Routes of both kinds may stand in one table. The contract is the browser's router's; there is still no common navigation (section 3).

### 12.8 The answers a page was rendered from

Hydration builds the same tree once more (12.2), so it needs the same data. Until 1.2 that was the application's work: a preload cache it fills on the server, writes into the document under names of its own and reads before each call. `PageAnswers` (`scala-ee-ui-rest`) does it once, one level below, since 1.2 **[V]** (E-UI22): a filter of the JAX-RS client that keeps what a render's GETs were answered, and answers the same GETs in the browser. The pages call their services as ever and do not know of it.

* **On the server** `PageAnswers.recording(origin)`, one per page, is registered at the page's client. `embedIn(html)` puts the answers before the end of `<body>`, as JSON in a `script` element without a `<`, so that no answer can end it.
* **In the browser** `PageAnswers.inPage()` takes the element out of the document before the hydration, which so finds the markup the server rendered. An answer serves one call, the first with its address; `finish()`, called once the page is taken over, drops what is left, so that no later navigation sees old data.
* **What is kept**: status, six headers that a reader of the answer needs, and the body, for JSON and text. A refusal is an answer as well: the browser meets the failure the server met, without a call, and the router keeps the page the server rendered for it. A call that is no GET, an answer in bytes and a stream of events go out in the browser as before.
* **An address without the origin.** The server calls itself at `http://127.0.0.1:8080`, the browser at the page's origin. Both sides cut their own off; a call of another server keeps it.
* **It is public.** The document carries whole answers, also members no component shows. The browser would be given the same for the same calls, as long as the server's calls carry only the user's rights (12.6). A call with a right of its own belongs to a client without the filter.

**Why on the level of HTTP.** The alternative is a cache of values at the call, `cached("post", slug)(api.read(slug))`, as the blog has one: every loader names a key, on both sides alike, and a mapper reads the value a second way. A filter needs neither, sees the calls of components and of loaders, and its replay runs through the client's own path, the mapper, the other filters and the errors included. The price is that the body stands in the document as it came, a list with members the page does not show too.

`RenderRequestFilter` (11.4) and `PageAnswers` are independent and go together: the one makes an address absolute, the other, registered at a later priority, sees that address.

### 12.9 What a page remembers

A page that a server runs ends sooner than its user thinks: the server is started again, the tab was hidden for long, somebody presses reload. What the user has entered and not saved must not end with it **[V]** (E-UI27). The kernel, the forms and the browser's forms know what that is and how it gets into the next page; who keeps it between the two, and where, is not theirs. Scala EE Remote is the first that does (16.6).

* **`PageMemory`** (core, `com.anjunar.scalaee.ui.memory`) is in the root's context. A component gives it an entry with a name and a function that says what is to be kept; `state` asks them all and is a list of names and texts. The next page's memory is made with that list, and a component of the same name takes what is its own. What nobody has taken yet stays in the state: its form may be in a window that is not open. Components with one name are counted in the order in which they are mounted.
* **`remembered(name, initial)`** is a `Property` that begins with what it had. `Remembered[T]` writes and reads the value: given for texts, numbers, `Boolean`, `UUID`, for an `Option`, a `Seq` and a `Set` of them, and derived by an enum. A text that names no value any more is dropped. What is still the initial value takes no place.
* **A form over a model keeps its entries by itself.** `FormEntries` watches the model from the moment the form gets it, and offers what comes back before the form's controls are there, so that they show it like any value. How a model is compared and written is a `FormMemory`, which the root provides as well: the core module of the forms knows no JSON. The form asks all its controls whether they are secret, so it must have none that is not mounted any more: a control owns its leaving before it joins, since joining may fail.

**A tree without a `PageMemory` is as before**: a page in the browser, a server render, JavaFX. `remembered` is a `Property` there, a form has no `entries`, and nothing is written to the DOM. A local page could be given one, with `sessionStorage` behind it; nobody has asked for it.

**Nothing is overwritten.** A `FormMemory` answers what has become of the model since: it is another record, it has the entries already, it is what it was, or it has changed. In the last case the form shows it as it is, and `FormEntries.state` is `Changed` until the user takes the entries over or discards them. The browser's form shows this by itself, as `div.ui-form-notice` before its fields (`FormNotice`, its texts are `i18n` messages and there in German). A form that stays open after it was saved says `Form.saved()`; one that is closed, or gets another model, needs nothing.

**What is secret stays in the page.** `Control.isSecret` is true for a password, a code that is good for once and a card's data, by the field's `type` and `autocomplete`, as a browser decides what it does not store; any other control says `Control.secret()`. The member of such a control is left out of what is written, in every row of a list, and also when the control is gone while its value is still in the model.

**The name is the only way from one page to the next.** Two forms over models of one type in one page need names, `form("billing", address)`. A component's position in the tree would do without, and would be another one after each release.

### 12.10 Charts

A chart of lines and bars, since 2.1 **[V]** (E-UI31, ADR-UI22): `scala-ee-ui-browser-charts`, over the numbers of `scala-ee-ui-charts`.

```scala
cartesianChart(sales) {
  caption = i18n"Revenue and plan by month"
  xAxis(_.month) {}
  yAxis { axisTitle = "EUR" }
  barSeries(i18n"Revenue", _.revenue) {}
  lineSeries(i18n"Plan", _.plan) { curve = Curve.Smooth }
  onPick { slot => chosen.set(Some(slot.item)) }
}
```

**Nobody draws** (3.2). What is geometry is SVG, what is text is HTML, and the browser lays both out. The chart writes parts of its width and its height and never a length: a bar is a `rect` in percent, a line a path in a box of 1000 by 1000 that is stretched over the plot while its stroke is not (`vector-effect`), and a text stands in a track of a grid that is as long as its place on the axis says. So a chart knows no size and needs none. It is the same markup from Node.js, from the JVM, in the DOM and in a page on a server, a window that changes its size calls no code, and there is no second drawing when the page comes alive.

**What the eye needs at once is CSS.** Over the plot lies a field for each place of the x axis. Its tooltip is its `::after` with the text of `data-tip`, shown by `:hover` and by the focus; the mark under the pointer is its background. The texts of an x axis that has too little room lose every second one, by a container query whose `em` the chart has set from the length of its texts. A page on a server hears of none of this. What it does hear is a key and a click: one tab stop for the whole chart, the arrows, Home and End from place to place, and `onPick`, whose listener is there only if the chart has one.

**The numbers are a module of their own**, neutral and on no library, since they have to be the same on both sides of a hydration. Every text of a number is made by `NumberFormat`, not by `toString`, which differs between the JVM and JavaScript, and no scale asks a logarithm. Ticks are Heckbert's round numbers, of time the steps of a calendar. A smooth line is Steffen's, which shows no height that the data does not have. Above `maxPoints`, 1,000 by default, a line is thinned by Steinarsson's largest triangles. The sources are in `docs/ui9/report.md`.

**A change writes what it changes.** The chart is one derived value: its rows, its settings and the language in, a *scene* out, in which every text and every attribute stands as the markup will have it. The elements compare the scene with what they showed and write the difference; no component is made for a place that stays. A bar that grows is four writes, its `y` and `height`, and the name and the tip of its place. Several changes of one handler are one scene (9.4).

**The type of the x values decides the axis.** `ChartValue[V]` is given for numbers, for `LocalDate`, `LocalDateTime` and `Instant`, and for texts, booleans and enums, which make bands; a chart with bars has bands whatever the type is. What a date needs is linked only where a page has an axis of dates. `ChartNumber[V]` takes any number for y, and an `Option` of one, whose `None` is a gap.

**It can be read.** A chart is a `figure` with its `figcaption`; the drawing is hidden from a screen reader, which hears a sentence about the whole and then the places by their names, `Jan: Revenue 82, Plan 90`. Lines differ by their pattern and not by their colour alone. Series have a number, and by that a class, `ui-chart-s1` to `-s8`; the colours are the design's.

**The style sheet is the application's**, as `TableView.css` is: `Chart.css`, here in `site/`, taken over as a file. Its first half is the layout, without which a chart has none. The markup of a server has its tracks in `style` attributes, which a policy `style-src 'self'` refuses (16.10): they come with hydration then.

**Open for other charts.** A `ChartFrame` is what each kind has around its drawing, the caption, the sentence, the notice and the legend, and a kind answers with a scene and the elements that show it. `cartesianChart` is the first; a kind of series is a class with a shape and its marks. What they have to answer is the library's own until a second one has tried it. Shapes that are stacked, areas, pies and a graph of nodes and edges are later stages of the plan (`docs/ui9/plan.md`); a canvas with a hundred thousand points, or one that is zoomed by the hand, stays an island's (16.8).

---

## 13. JavaFX

**[R]** The existing Scala JFX DSL is integrated without needless reimplementation. `scala-ee-ui-javafx` is scala-jfx, moved onto the common core **[D]** (Q-UI4, ADR-UI13).

### 13.1 What stays, what goes, what changes

| scala-jfx **(doc)** | |
|---|---|
| `NodeComponent[N]`, `RegionComponent`, `PaneComponent`, stage, scene and popup components; every wrapper of `javafx.scene.layout` and `javafx.scene.control` | **Stay**, under a new package |
| The capability DSL and the innermost rule; style classes, pseudo-classes, inline styles; layout constraints | **Stay** |
| `ChildHost` implementations for panes, slots, tabs, menus, columns, tree items | **Stay**; the trait is the core's |
| `CellMountHost` with its two modes; the sorted-list guard; selection adapters | **Stay**, on the core's cell contract (6.8) |
| `FxRuntime`, the launcher, the stage registry, focus preservation in moves | **Stay** |
| The two test tiers | **Stay**; most of the headless tier becomes the core's suite |
| `AbstractComponent`, `Runtime`, `SlotComponent`, the statements, `Context`, `TextValue`, i18n | **Go**: the core has them |
| `javafx.util.Subscription` as the handle | **Changes** to Property's `Subscription`; a JavaFX subscription is owned through an adapter |
| `UiScheduler`, `UiErrorHandler` as lexical givens | **Change** to the root's environment (6.6); `FxUiScheduler` becomes the FX dispatcher |
| Setters that take `ObservableValue` | **Change**: they take holders as well (13.2) |
| `I18nRuntime.locale` as a JavaFX property | **Changes** to a holder |

### 13.2 State

* **A setter takes a value, a `ReadOnlyProperty` or an `ObservableValue`.** The first two are the common binding of section 9; the third keeps JavaFX's own observables first-class where they are the natural source: `hoverProperty`, a selection model, a `FilteredList`.
* **The component is the bridge's scope.** `scala-ee-property-javafx` asks for an `FxScope` that owns subscriptions, checks the thread and reports failures (Prop. guide 11). JCommander writes that given itself in four lines **(src)** (Mat. 4); the module provides it from the component in scope and the root's environment.
* **Two-way** is `bindValue`, over the bridge's `asFxProperty` and its rule against echoes (Prop. guide 11).
* What JCommander writes today as `visibleAndManaged = computed { … }.asObservable` and `foreach(manager.jobs.asObservableList)` loses its conversions.

**Collection changes between Property and JavaFX.** The request asks for this translation in particular (E-UI0, 10). There are three paths, and none of them computes a diff of two snapshots:

| Path | What happens |
|---|---|
| A `ReadOnlyListProperty` rendered as children, by `foreach` | The kernel applies the steps (6.7) and the pane's host performs them on its child list. No `ObservableList` stands in between |
| A `ReadOnlyListProperty` as the items of a `ListView`, `TableView` or `TreeTableView` | The control needs an `ObservableList` and gets the bridge's mirror, `asObservableList` (Prop. 24.5 **[D]**), with the translation below |
| A list that JavaFX owns: a `FilteredList`, a `SortedList`, a selection | Accepted by `foreach` through scala-jfx's listener, which turns `wasPermutated`, `wasRemoved` and `wasAdded` into the same kernel operations **(doc)** (JFX 3.5). The bridge carries no list from JavaFX into a `ListProperty`; a selection is followed as a value |

The bridge's translation, as Property decided it (Prop. 24.5, rules 3 to 5):

| Step | In the JavaFX change |
|---|---|
| `Inserted` | the elements are added |
| `Removed` | the elements are removed |
| `Replaced` | the old elements are removed and the new ones added |
| `Moved` | the element is removed and added, since JavaFX has no move |
| `Permuted` | a permutation, where the kept elements change their order |

* **One delivery is one JavaFX change.** A batch reaches a control once, with all its steps.
* **The bridge computes that change itself.** JavaFX's own change builder builds wrong changes for some sequences of steps on OpenJFX 25 to 27 **[V]** (Prop. Q-P68, E-P74). The module never goes back to the builder.
* **The mirror is read-only for JavaFX.** A `TableView` sorts its items in place by default, which a mirror refuses. scala-jfx already has both answers **(doc)** (JFX 4.3, 4.4): `tableView(items)` lays a `SortedList` over the items and sorts that, and `externalSort` hands a click on a column header to the view model through a sort policy.
* **Sets and maps** have no adapters in the bridge yet (Prop. guide 11). They render through the keyed `foreach` in the kernel; a control that wants an `ObservableSet` or an `ObservableMap` is not served.
* **A bound selection survives a change of the items** **[V]** (E-UI11, D13). scala-jfx's guard against the resets of list changes **(doc)** (JFX 4.4) held for `TableView`'s cursor only; a `ListView` over a holder lost a moved row's selection (F1). `ListView` and `TableView` now register a listener ahead of the control's and one behind it: while a change is delivered the selection writes nothing to the bound property, and after it the bound item is selected again at its new index, or, if it is gone, the property takes the model's selection. UI3's test moves, permutes and removes rows around a selected one.
* **A setter given an `ObservableValue[String]` writes it through one listener** **[V]** (E-UI11, D3, F5), as scala-jfx did; where a text is resolved (an action, a tooltip, a mapped observable) it is followed by a holder and is the core's `ResolvedText`. A holder and a derived text in between cost up to 1.45 times scala-jfx's update of bound labels (17.2).

### 13.3 The rest

Scene graph, native controls, layout containers, CSS, the FX thread and its guard, timers outside the pulse, detached windows and theme hand-down are scala-jfx's design and are not repeated here **(doc)** (JFX 3 to 5).

**Native image.** JCommander is built as a GraalVM native image with static JavaFX libraries **(doc)** (Mat. 4). The module keeps what makes that work: no reflection of its own, no class loading by name, the family's run-time rules (Refl. 13.1). JCommander's native build is part of the acceptance of phase UI3: on the port it builds and its smoke test passes, as on scala-jfx **[V]** (E-UI11).

**Versions.** scala-jfx compiles against OpenJFX 25 LTS; JCommander runs on 26; the headless platform that lets a CI run scene-graph tests without a display exists from 26 **(doc)** (JFX 6). Q-UI11 proposes: compile against 25, test on both.

`scala-jfx-richtext` and `scala-jfx-terminal` are small modules that JCommander uses. They were ported with JCommander's pilot and live here as `scala-ee-ui-javafx-richtext` and `-javafx-terminal`, outside 1.0's promise, as Q-UI4's answer says **[V]** (E-UI11).

---

## 14. Android

**[R]** A native DSL on Android's own UI APIs, Scala 3 on ART, no WebView. Everything in this section is **[P]** or **[A]**; nothing has run.

### 14.1 What is known

* Scala compiled to JVM class files can be packaged for ART like Java and Kotlin; Mill does it, experimentally, with unit and instrumented tests **(web)** (Mat. 8).
* The family's members are JVM libraries without run-time reflection **(doc)**, which is what R8's shrinking and renaming want.
* ART is not a JVM. It has no virtual threads and no `java.net.http`; method handles and `invokedynamic` with arbitrary bootstrap methods need API level 26 **(k)**.
* CDI's JVM variant creates the executor of asynchronous observers with `Executors.newVirtualThreadPerTaskExecutor()`, on the first asynchronous event **(src)**. The JAX-RS client's JVM engine stands on `java.net.http.HttpClient` **(doc)** (RS 11.4).
* Not verified: which implementation of `lazy val` Scala 3.9.0 emits and what R8 does to it; whether the family's class files, built on JDK 25 without a `-release` option **(src)**, use a JDK API that ART lacks (Mat. 8).

### 14.2 The build

The family's build integration is sbt: Reflection's plugin generates the descriptors, CDI's plugin validates the deployment **(doc)**. Android's is the Android Gradle plugin, which knows Java and Kotlin **(k)**. Three ways to join them; the owner decided that the proof of concept tries (a) and (b) and that the choice follows its report **[D]** (Q-UI6):

| | Way | For | Against |
|---|---|---|---|
| a | **sbt builds every line of Scala into JARs, compiled against the SDK's `android.jar`. A minimal Gradle project with the Android Gradle plugin packages them**: manifest, resources, D8, R8, signing, APK and AAB | The reference toolchain does what only it does well; the family's plugins work unchanged | Two build tools. Scala code cannot see the generated `R` class of the application's resources, since it is compiled first |
| b | Mill's Android support for the shell | One tool for the Android part; it generates `R` before compiling Scala **(web)** | Experimental; the family's plugins are sbt plugins |
| c | An sbt plugin of this project that calls `aapt2`, D8 and R8 itself | One tool | A build tool to write and to keep current with Android |

Recommendation: the proof of concept uses (a), because it answers the questions about ART, D8 and R8 with the least machinery, and tries (b) for the shell as a second arm. The `R` gap is small for a UI built in code, which references few resources, and it is the first thing a real application meets; how it is closed (generate `R` in sbt with `aapt2`, or let Mill do it) is decided after the proof of concept.

### 14.3 The backend

* **A root** is an activity's content: `UiActivity` mounts in `onCreate` and unmounts in `onDestroy`. A `UiView` hosts a tree inside an existing layout, for applications that adopt the framework screen by screen.
* **`ViewComponent[V <: View]`** creates its view with the `android.content.Context` of its root, or of a themed wrapper provided in the tree. That class shares its name with the framework's `Context` (6.9); the module refers to Android's by a package alias, as scala-jfx does for JavaFX's names **(doc)** (JFX 2).
* **A `ViewGroup` is a child host**: `addView(child, index)`, `removeView`, and a move as remove and add. As on JavaFX, a reorder keeps the focused child in place.
* **Layout parameters depend on the parent.** `layoutParams { width = MatchParent; weight = 1f }` is checked against the parent's type where the DSL knows it, and resolved against the real parent when the view is attached (8.2).
* **Resources and themes are Android's.** A text may be a string resource, typed so that an arbitrary `Int` is not taken for one, beside the framework's i18n. Styles, themes, dimensions and drawables are referenced as Android references them.
* **`RecyclerView` is a cell host** (6.8): the adapter is built from a `ReadOnlyListProperty`, its steps become `notifyItemRange…` calls, a view holder holds a cell scope. `ListView` and other adapter views work the same way on the platform's adapters.
* **Dialogs, popups and menus** are detached children or non-view children of their owners (6.2).
* **Events** are the platform's listeners (`onClick`, `onLongClick`, `onTextChanged`), dispatched in a batch.
* **The dispatcher** is a `Handler` on the main looper; the guard compares loopers.
* **AndroidX** (RecyclerView, AppCompat, Material, fragments) is a second module, since it is a set of libraries outside the platform.

### 14.4 Lifecycle and state

A configuration change, such as a rotation, destroys the activity and creates a new one **(k)**. The tree is released and built again, which is cheap by design; what must survive is the state. `retained(new TaskBoard)` keeps a view model across such a change, through the platform's retained instance or AndroidX's view-model store in the second module **[A]** (A-UI13). Since a view model holds no view (M4), nothing of the old activity survives with it. What a process death must restore is written to the saved-instance bundle by the application; a helper that saves chosen holders is a detail of phase UI6. An activity's states are holders (`resumed`, `started`).

### 14.5 The family on ART

| Member | Expectation | To verify or to ask |
|---|---|---|
| Property | Plain Scala, no threads, no reflection | its conformance program on ART (A-UI10) |
| Reflection | Generated Scala sources; the registry is found through `ServiceLoader` on the JVM **(doc)** (Refl. 9.3, as CDI's document cites it) | `ServiceLoader` with R8 (A-UI10) |
| CDI | Runs as on the JVM | an executor without virtual threads (XR-UI2); bootstrap time on a device (B-UI7) |
| Validation, JSON mapper | Plain Scala; `java.time` exists from API 26 **(k)** | their suites on ART (A-UI10) |
| JAX-RS client | Needs an engine | an engine on Android's own HTTP stack (XR-UI3) |

### 14.6 The proof of concept (S3)

Throwaway code. It answers, in this order: does a Scala 3.9 program with holders, lambdas, enums and a `lazy val` pass D8 and run on an emulator with `minSdk` 26 (A-UI8, A-UI9); does it survive R8 in full mode, and with which keep rules (A-UI12); do Property's and CDI's conformance programs print their JVM logs on ART (A-UI10); does a counter and a list built by a hand-written miniature of the kernel on `LinearLayout`, `TextView`, `Button`, `EditText` and `RecyclerView` behave, including a rotation (A-UI13); how large is the APK and how long is a cold start (B-UI7); how does Scala code reach `R` (A-UI11). Its report states what failed as work or as a requirement on a sibling.

---

## 15. iOS

**[R]** A UIKit DSL on Scala Native. This is the part with the least ground under it. Everything is **[P]** or **[A]**.

### 15.1 What is known

* Scala Native 0.5.13 targets iOS, tvOS and watchOS and runs its unit tests in the iOS simulator; a Scala Native static library is used from a host program with its own threads in one of its scripted tests; threads the runtime did not create are attached automatically; `VarHandle` is supported **(web)** (Mat. 8). The release is two weeks old.
* The family builds with that version; Reflection and CDI run on Scala Native, Property links and runs **(doc)** (Mat. 6).
* UIKit is an Objective-C API, and the Objective-C runtime is reachable from C **(k)**. Scala Native calls C. Nothing maintained binds the two (Mat. 8).
* Building for iOS needs macOS and Xcode; running on a device needs an Apple developer account **(k)**. The owner works on Windows (Q-UI7).

### 15.2 Build and packaging

sbt links the shared module and the iOS view module with Scala Native into a static library per target, arm64 for devices and arm64 for simulators **[A]** (A-UI15). An Xcode project holds the application: its bundle, its assets, its signing. Two shapes are possible:

| | Shape | |
|---|---|---|
| a | **A host application in Xcode with a few lines of Swift or Objective-C that call an exported Scala function at launch** | The shape Scala Native tests upstream **(web)**; storyboards, assets and entitlements stay where Xcode expects them |
| b | Scala Native's own `main` calls `UIApplicationMain` with a delegate class it has registered | No foreign source in the application; untested |

The proof of concept takes (a). A macOS CI runner can build and run the simulator (A-UI20); a device needs a Mac at hand.

### 15.3 Reaching UIKit

A small binding of the Objective-C runtime, package `ui.ios.objc` **[P]** (ADR-UI16):

```scala
opaque type Id  = Ptr[Byte]        // an Objective-C object
opaque type Sel = Ptr[Byte]        // a selector, looked up once and kept

@extern object runtime:
  def objc_getClass(name: CString): Id                = extern
  def sel_registerName(name: CString): Sel            = extern
  def objc_retain(obj: Id): Id                        = extern
  def objc_release(obj: Id): Unit                     = extern
  def objc_allocateClassPair(superclass: Id, name: CString, extraBytes: CSize): Id = extern
  def class_addMethod(cls: Id, name: Sel, imp: Ptr[Byte], types: CString): CBool   = extern
```

* **Messages** are sent by casting `objc_msgSend` to a function pointer of the call's exact signature, once per signature. The UIKit facade above it is typed Scala: `UILabel.setText(label, text)`.
* **Callbacks without blocks.** A target of a control, a delegate and a data source are classes defined at run time (`objc_allocateClassPair`, `class_addMethod`) whose methods are Scala function pointers. Target-action needs no block.
* **A C shim** covers what Scala Native's interop does not: structures passed by value (`CGRect`, `UIEdgeInsets`) **(k)**, blocks for the APIs that take only blocks (animations, completion handlers), and the main dispatch queue, which is a macro in the headers. It is C, compiled with the Apple SDK; the library ships no Objective-C or Swift source **[A]** (A-UI16).
* **Layout** uses Auto Layout anchors and stack views, whose APIs pass objects and numbers and no structures. A constraint is owned by the component that created it and deactivated with it.
* An API that exists only in Swift is out of reach without a Swift shim **(k)**. UIKit itself is not such an API.

### 15.4 Ownership

Objective-C counts references; Scala Native collects garbage. Neither knows the other. Rules **[P]**:

* **O1. Scala holds an Objective-C object strongly and explicitly.** A component retains its native object when it creates it and releases it when it is disposed. Release is part of the kernel's order (M2) and never a finaliser.
* **O2. Objective-C never holds a Scala object.** A run-time class instance carries an integer handle; a table on the Scala side maps the handle to the Scala object and is what keeps it alive. A callback looks the handle up; an entry leaves the table when its component is disposed, and a callback for a handle that has left is ignored. How this sits with what 0.5.13 documents for keeping Scala objects alive in native memory is read in the proof of concept (A-UI17).
* **O3. Autoreleased objects** are drained by the run loop on the main thread; work on another thread that touches Objective-C runs inside a pool of its own.
* **O4. No cycles across the boundary**, by O2: the only strong references from Scala to Objective-C form a tree, the component tree.
* **O5. The check** is the table: after an unmount it holds no entry of the released subtree (B-UI9).

### 15.5 The family on Scala Native

| Member | Scala Native today **(doc)** | For an iOS application |
|---|---|---|
| Reflection, CDI | built and verified | usable |
| Property | links, runs its conformance program; not published, no promise (Prop. Q-P14, Q-P57 **[D]**) | the core's third platform needs its artifacts (XR-UI1) |
| Validation, JSON mapper | not built | no forms, no validation, no JSON |
| JAX-RS client | "no rows in 1.0" (RS 13) | no REST; an engine would stand on the platform's URL loading or on libcurl |

An iOS application on today's family would have components, holders, view models and CDI, and no forms and no server calls. That is the gap Q-UI8 asks about: accept it for a first iOS row, close it in the siblings, or reach iOS another way. The proof of concept measures it by linking the siblings' shared sources for Scala Native, which shows whether the work is a build setting or a port (A-UI19).

### 15.6 The backend

* **A root** is a view controller's view; the application's delegate, or the host application, attaches it to a window.
* **`UIViewComponent[V]`**; a plain view is a child host over its subviews, a `UIStackView` over its arranged subviews, which are a different list **(k)**.
* **View controllers are children that are no views** (6.2). A navigation controller is a host whose children are screens: a `ListProperty` of screens rendered by `foreach` pushes on an insertion at the end and pops on a removal, and a pop the user makes with the back gesture is written back to the list by the component.
* **`UITableView` and `UICollectionView` are cell hosts** (6.8). Their batch updates take deletions by the old indices and insertions by the new ones **(k)**, where a `ListChange` is a sequence in which each step refers to the list after the one before; the adapter applies one step per batch, or translates a change as a whole (a detail of phase UI7).
* **Events** are control events and delegate methods under their UIKit names, dispatched in a batch.
* **The dispatcher** is the main queue; the guard asks whether the current thread is the main thread.
* **A garbage collection stops the main thread too**, and a pause there is a dropped frame. The proof of concept measures the longest pause while a long table scrolls, with Immix and with Commix (A-UI18, B-UI8).

### 15.7 The proof of concept (S4)

Throwaway code, on a macOS runner. In this order: Property and a miniature kernel linked for the arm64 simulator as a static library inside a host application (A-UI14); a label and a button created through the runtime binding, a counter bound to a holder (A-UI15, A-UI16); a table of 10,000 rows with recycled cells, the handle table checked after the screen is dismissed, and the longest pause measured (A-UI17, A-UI18); the siblings' shared sources linked (A-UI19); the size of the binary and the launch time. On a device, the same application, if a Mac and an account are available (Q-UI7).

### 15.8 Another way, not taken

The family is built for GraalVM native images, and Gluon's Substrate builds native images for iOS **(web)**. That way would bring the family's JVM artifacts to iOS unchanged and would avoid the gap of 15.5. It is not what the request asks for **[R]**, its state in 2026 could not be established (Mat. 8), and UIKit would still be reached through a C boundary. It is noted so that the answer to Q-UI8 can weigh it.

---

## 16. Scala EE UI Remote

What 16.2 to 16.10 say of the recorder, the player, `LivePage`, `LivePageView` and `Screen` describes the design of 1.2. Its modules, `scala-ee-ui-remote` and `scala-ee-ui-remote-testkit`, were removed after 1.4; their code is in the tag [`v1.4.0`](https://github.com/anjunar/scala-ee-ui/tree/v1.4.0/remote) and on the branch `1.2.x`. What these sections say of the browser's modules, `EventRule`, `Watch`, `PageHistory` and islands, holds. Today's Remote describes itself in [its own repository](https://github.com/anjunar/scala-ee-remote/blob/master/docs/ARCHITECTURE.md).

### 16.1 Readiness

**[R]** A variant in which the UI logic runs on a server and a thin client shows it, planned for 2027. It is to remain possible, nothing of it is to be built, and a local application is to pay nothing for it. That was 1.0's request. On 2026-12-22 the owner had it built, as a product of its own, the member `scala-ee-remote` **[D]**; its backend is a module of this repository (16.2), and the last clause stays.

What the local architecture already is, and Remote needs:

| Remote would need | Here |
|---|---|
| The tree, the lifecycle and control flow on a JVM without a toolkit | The core is built for the JVM and its suite runs there on the headless backend (G10) |
| One place where native operations leave the kernel | `ChildHost` and the backends' setters (6.2). A remote backend would record operations instead of performing them |
| One tree per client, each with its own thread of execution | Everything a tree needs hangs on its root (6.6); a holder graph belongs to one thread at a time (Prop. ADR-P09) |
| A unit of transfer | A batch (9.4): the framework already runs every event in one and delivers the net change at its end |
| Components that do not read the native side | State flows from a widget to a holder through events (9.5). A wrapper that reads a native value synchronously is marked as local-only in the platform module |
| Identity across the wire | The component object locally (6.10); ids would be the remote backend's, assigned when it attaches a node |
| The browser's components on a JVM | They run there since 1.2, for the server render (12.5) |
| A container scope per session | A root may carry one (11.2) |

What is deliberately absent from every module a page is made of: no ids on components, no serialisable state, no hooks in setters, no protocol. The budget B-UI10 states it as a check: no class of Remote exists in a local application, and the kernel's mount benchmark is the same with and without the idea.

### 16.2 Recording and playing

`scala-ee-ui-remote` is the fourth backend of the browser module's nodes **[V]** (E-UI23). The page's tree, its handlers and its state are on the server; the same components, unchanged, are mounted into a `RemoteTree` instead of a `DomRoot`.

**The mirror is the truth, and a batch is a difference.** The backend's nodes are the mirror: they hold what the DOM's would. They note that they changed, and at the end of a turn the recorder writes one batch that brings the browser from what it has to what the mirror has. A node that is new goes out once and whole, a value that changed ten times goes out once, what came and went within the turn does not go out. No trees are compared: only the lists of children that changed are looked at, and of a list in a new order as few nodes move as its order allows. Because the batch comes from the mirror and not from a list of calls, a handler that throws in the middle of its work leaves both sides alike.

**The order inside a batch** keeps every step possible in a DOM. Lists of children are put in order from the outside to the inside, so that no node goes into one of its own; what is gone is removed after that, when everything it held and the page keeps has left it; then the values; then the choice of each select whose options changed, since the browser had chosen for itself; at last the numbers of the nodes that are gone, which both sides forget. No number is given twice.

| Operation | Form |
|---|---|
| insert, move, remove | `[0, parent, before, node...]`, `[1, parent, before, node]`, `[2, parent, node...]` |
| a text; an attribute, a property, a style | `[3, node, text]`; `[4` or `5` or `6, node, name, value]`, `null` to remove |
| listen, and no longer | `[7, node, event]`, `[8, node, event]`, each with the number of a rule if there is one (16.3) |
| forget | `[9, first, last, ...]` |
| a value of the browser's that is long | `[start, end, text]` in place of the whole, see 16.8 |
| a rule, once and before everything else | `[10, rule, flags, pace, ignored, key...]` |
| what is around the page | `[11]` to `[15]`, see 16.5 |
| what the browser looks after, and what it is to do | `[16]` and `[17]`, see 16.7 |

A batch is `[number, answered, operation...]`, a message of the browser's `[number, applied, [field, edits, value...], event, [details...], node, rule, node, rule...]`, both JSON (`Protocol`). A message `[applied]` only says which batches are shown (16.4). Both count from 1 without a gap. What was received before does nothing, a gap is refused. `LivePage.Version` and `LivePageView.Version` are the number of all this, for whoever carries the messages to compare.

**A user's typing does not wait for the server.** The player counts the edits of each field; a message carries the count with the value, and what the server later says of `value`, `checked` or `selectedIndex` carries the count it knew. A field that the user has changed since keeps what it holds.

**What comes from the browser is a stranger's.** A message of another form is refused and changes nothing. A message can name only an element the page listens to or a field; an event reaches an element only when a user could have used it, not one that is `disabled` itself or in a disabled field set, and a field takes a value only when a user could have changed it.

**Live is not the browser.** `Rendering.isBrowser` asks for a DOM, `Rendering.isLive` whether handlers run:

| | `isBrowser` | `isLive` |
|---|---|---|
| client render, hydration | yes | yes |
| server render | no | no |
| a page on a server that a browser shows | no | yes |

A component that reads the DOM asks the first, one that only reacts asks the second. What a component wants to know of its element or to have done with it, it says to the element (16.7), and needs neither.

**No comments.** A virtual component's nodes stand between two comments where the markup is read by somebody or a hydration claims it (6.3). A page on a server is built by its player, and has none: the components know where a node belongs. That is one node in five of a table, on both sides.

**A page on the JVM** is a `LivePage`: its dispatcher (12.5) tells the end of each outermost turn, also of one whose code threw, and there the batch goes out. Any number of pages run at once, each in turns of its own.

**What proves it.** The corpus of `markupCheck` and Tier 1 run over recorder and player, on string nodes on Node.js and the JVM and on the DOM in Chromium, Firefox and WebKit; trees that change at random are compared after every batch.

**Not here**: what carries the messages, which is Scala EE Remote's.

### 16.3 Events and fields

A handler in a browser looks at the event, decides, and calls `preventDefault()` before the browser goes on. A handler on a server cannot: when it hears of the event the browser has scrolled, followed the link or sent the form. So a listener says beforehand what it wants, and the browser acts on that **[V]** (E-UI24):

```scala
on("keydown", Keys("ArrowDown", "ArrowUp").plain.ignoreInside(EventRule.Fields).prevent) { event => move(event.key) }
on("click", PrimaryClick.prevent) { _ => open() }
on("keydown", open.map(if (_) ClosingKeys else EventRule.never)) { _ => close() }
declare("submit", EventRule.prevent)
onWindow("keydown", Keys("Escape")) { _ => close() }
```

**An `EventRule` is a value.** It names the keys, what the event must not be (`plain`: no shortcut, no input method's, not prevented further inside; `noRepeat`), where it must not come from (`ignoreInside`, `onlySelf`), and what the browser does with an event it lets through (`prevent`, `stop`). It is no function, so it can be sent. A property in its place follows the page's state. In a local page the same rule runs in the listener itself, so the components have one form for both, and `KeyboardEvents`, which looked at the browser's event for each of them, is gone.

**What happened is told without the browser's types.** `UiEvent` has `key`, `shift`, `ctrl`, `alt`, `meta`, `button`, `x`, `y`, `value`, `checked` and `isPrevented` on every backend; `value` and `checked` are the listening field's. `raw` stays for what only a browser has, and in a remote page it is no DOM event.

**One event is one message.** A click on a button in a form reaches the listeners of both. The browser asks each rule on the way, and the message carries the way, from the inside to the outside, with the event once. The page's handlers run in that order in one turn, so one of them can still call `stopPropagation()`; `preventDefault()` in a handler comes too late and logs a warning that names the declaration. What no listener wants is not sent: a letter typed into a cell of a table that listens to arrow keys costs nothing.

**The fields come before the event.** The player listens to `input` and `change` of every field by itself, counts the user's edits and sends what changed with the next event, so that a handler of `submit` finds what every field holds, one without a listener too. Of a group of radio buttons it reports all, since the choice of one takes the others'. A native reset is reported as the edit it is. Before the page or the user has said it, a field holds what its markup says, as in the DOM.

**The server looks again** (A-R7 of the plan). A rule that the browser applied is applied to the message once more, as far as it can be read from it: the keys, the modifiers, the button. A listener whose rule has changed since hears of an event under the rule that held at the message's `applied`; eight of them are kept. A `<select>` takes only an option it has and that can be chosen, a field only a value of its kind, hidden, read-only and disabled fields none, and a refused value is answered with the one the page holds. If an element on the way was disabled when the message arrived, the event does nothing.

**What it does not do.** A `<select multiple>` reports its first choice only; `comboBox` with `multiSelect` has them all.

### 16.4 Time, and a connection that breaks

Between a page on a server and its browser is a network: it takes time, and it breaks. `LivePage` and `LivePageView` are made for both; who carries the messages, and when a connection is given up, is Scala EE Remote's **[V]** (E-UI25).

**A listener says how often.** `debounce(300.millis)` tells the last event after a pause, `throttle(100.millis)` the first at once and then the last of each interval. They are parts of the rule (16.3), so the browser waits and not the server, and in a local page they do the same.

```scala
on("input", EventRule.any.debounce(300.millis)) { event => search(event.value) }
on("click", PrimaryClick.oneAtATime) { _ => pay() }
```

**What comes in runs is thinned by itself.** Of `input`, `scroll`, `pointermove` and their like only the last counts. In a remote page they go at most every 50 ms, and not before the page has answered the one before: a slow connection gets fewer messages and no queue. What waits goes ahead of any other event, so a handler of `submit` or of a click never runs before the `input` that came before it. While an input method composes, its runs wait.

**`oneAtATime` lets the next event through when the first is answered.** A button that pays is pressed twice as easily on a slow connection as on a fast one. Every `submit` has it.

**The browser shows that it waits.** What the user has clicked gets `data-remote-waiting` after 100 ms without an answer, and the page's element `aria-busy`. Typing, scrolling and the focus do not: they tell how something is, and the user expects nothing back.

**What is under way is limited.** The browser confirms what it has shown, with its next message or after 8 KiB by `[applied]`. More than 64 KiB that are not confirmed, and the page makes no batch; what changes meanwhile goes out as one.

**A connection breaks, the page does not.** `LivePage.connect(applied)(send)` takes a connection for a browser that has shown the batches up to `applied`; the page keeps the ones after it and sends them again. Without a connection it makes none. `LivePageView` keeps every message until it is answered and sends them again on the next connection, and the page takes each number once. So an order that was given is carried out once, whether the message or the answer was lost.

**`suspend()` is for a connection that is gone for longer.** What the user did until then stays in the queue. From then on a click or a key does nothing, since nobody expects it to act minutes later; what tells how something is, a field's value first of all, is kept.

### 16.5 What is around the page

A page in the browser has an address line, a history, a scroll position and a document with a head. A page on a server has the same, at the other end of a wire **[V]** (E-UI26). `PageFrame` is what the player asks for it; who shows the page decides whether that is the window's own or what an application around it gives away.

| Operation | |
|---|---|
| `[11, address, replaces, ways]` | the page has gone to an address of its own; before the changes it comes with |
| `[12, node or 0, ways]` | scroll to a node, or to the top; after them |
| `[13, [attribute...], entry...]` | everything the page wants in the head, in place of what it wanted before |
| `[14, address]` | the browser loads a file from there, and the page stays |
| `[15, address, ways]` | leave the page for the one at this address, if the entry shown was made from it |
| a message `[number, applied, fields, address]` | the user has gone there, Back, Forward or by a link of the browser's own |

**The router does not know where it runs.** It drives a `RouterHistory`; on a live root that is no browser's it drives the root's (`RenderRoot.history`). An address, its page and its title leave in one batch, when the page is there: the address line does not run ahead of what is shown. An entry that is replaced in the turn that made it was never there, so a page that forwards leaves none.

**The user is there first.** While a click is on its way to the server, the user may have gone Back. Every navigation says how many of the user's ways the page knew (`ways`), and the browser passes over one that does not know the last. The page hears of each way in its order and is then where the browser is. The history needs no lock and no undoing.

**An address is a path of this server.** `LivePage.isAddress` takes what begins with a `/` that neither another one nor a backslash follows, without a space or a control character, on both ends: neither side can send the other to another origin.

**The head is written as a whole**, and only when it has changed: `DocumentHead` keeps its entries, and the browser compares the ones it has by their keys. What the document brought along and the page never named stays.

**A route that lasts keeps its page.** `Route.lasting("/erp/*")(load)` loads once for all addresses below it, and tells its component where it is (`UrlScope.changes`). A page of a server's within an application of the browser's needs it, since each address would open another page; a page with its own tabs or steps in the address has use for it anywhere.

**`Router.back(path)`** is for a form that has been saved. The entry of a page remembers the address it was made from. If that is `path`, the browser goes back to it: the list is searched and scrolled as it was, and Back does not lead into the form again. Otherwise, on a bookmark for one, the entry shown becomes `path`. A `path` without a query is that page whatever its query was. For a page on a server only the browser knows what its entries were made from, so the page asks and hears of the outcome as of a way of the user's.

### 16.6 A display that hands over to the next

A page on a server may be gone when its browser comes back. Another one is built with what the first remembered (12.9), and plays into another element. The user has one of them before him all the time, and is to notice nothing **[V]** (E-UI27).

**What to remember is asked at the end of a turn.** `LivePage` takes a function that is called then, after which anything may be different. The state goes to the browser beside the batches. When it arrives, `LivePageView.keep()` notes the last message that the page had answered by then: what the user typed later is not in it.

**`LivePageView.handOver()`** takes from a display what no server knows, once it is suspended: the values that the page has not kept, the focus with its selection, and everything that is scrolled. `Handover.fits(next)` says whether the next display has a place for all of it and about as much text, so that it can be shown without a gap; `give(next)` puts it in, and again with each call what had no place before. A value goes in with `input` and `change`, so the page takes it as the user's. An element is found by its `id`, a field by its name and its number among those of that name, everything else by its way from the top.

**A form in which the user has to decide holds them back.** The form says so on its element, `data-ui-entries`: `kept`, `changed` or `taken`. While it is `changed`, what was typed over the record of somebody else is not typed into theirs. It goes in with `taken`, and is dropped with `kept`.

**When nothing was kept** (`keepNothing()`: the state could not be read), a typed value goes only where the next page shows what the user typed it over.

### 16.7 Senses, commands and behaviours

How large an element is, how far it is scrolled, whether anybody sees it: only the browser knows. To focus it, to scroll it: only the browser can. And what follows the pointer has to be there with the next frame, which no answer from a server is **[V]** (E-UI28). So a page on a server has three things more:

| | | |
|---|---|---|
| **Senses** | the browser tells how something is, first and then whenever it changes | `onSize`, `onVisible`, the `scroll` event's `scrollTop` |
| **Commands** | the page has it do something once | `host.focus()`, `selectText()`, `scrollTo(top, left)`, `reveal()` |
| **Behaviours** | the browser does it by itself and tells how it ended | a column, a window, an overlay beside its anchor, rows that stay where they are |

**The element has them, on every backend.** `onSize { size => … }` in a component's block, and `host.measure()`, a `Future`, are the same in a page of the browser's own. On a page that nobody sees nothing of it happens, and `measure()` has no answer.

| Operation, message | Form |
|---|---|
| look after something, and no longer | `[16, watch, kind, [node...], [number...]]`, `[16, watch]` |
| a command | `[17, node, command]` or `[17, node, command, number]`, after everything else of the batch |
| what the watches tell | `[number, applied, [field...], [[watch, number...], ...]]` |

**A watch tells the last only**, all of them in one message, and the next when that one is answered. A table's rows, measured at once, are one message. What is scrolled is told after the heights that were measured before: how far a list is scrolled says nothing without them. A report of another length, of a watch that is over or of a number that is none does nothing.

**The user keeps the focus.** A page gives the focus where the user's own action asked for it. If the user has gone elsewhere since that message went out, the command does nothing.

**A gesture runs in the browser, by what the elements say of themselves.** `data-ui-column` on a header or its handle is the number of a column, `--ui-w3` the width of the third, a style of the table. The player changes that one style while the pointer moves; every cell names it, so header and rows are as wide in the same frame, whatever the way to the server takes. It tells the width as it goes, and the page's policy answers: how the other columns share the rest, and how far this one may go. **The page's word on a style that the user is changing waits** until the page has heard the last of it; so a column never jumps back to where it was a moment ago. A window tells where it is when the pointer goes up.

**Rows stand one below the other, between two empty boxes** in place of all that are not there. A row that turns out higher than was thought moves the ones below at once, and the browser's own scroll anchoring keeps what is seen where it is; the player does it in a browser that has none (WebKit). The page is told the heights and corrects the boxes. `scrollTo(index)` in a list of unknown heights scrolls to where the row is thought to be, and has the browser bring it into sight once it is there.

**Tables, lists and grids scroll on a page on a server** as they do in a browser, and load what is seen; `paging = true` pages. The pager is left out where there is one page or none. **A table that nobody gave a height** is as high as all its rows, as on a phone, where the page scrolls and nothing in it; in a browser it would make them all. The player tells of its viewport what the window shows, or the box that scrolls: as high as the window, and scrolled by what is above it. The page has the rows of that place and knows no difference, `scrollTo` scrolls the window, and what is seen stays where it is when rows come in above, for which no browser's own scroll anchoring sees through a viewport. Only in a window without an end, as a frame that grows with its document, it stops at 8192 pixels and says so in the log.

**What is scrolled to is there before it is seen.** What the page is asked for when it is seen comes after the way to the server and back, and the edge of a list that is scrolled was empty for as long. So a page on a server has the rows of one screen more on either side, of at most 800 pixels: how far it has to reach depends on how fast somebody scrolls, and not on how tall the list is. Over a line of 40 ms the wheel leaves no gap at 48 turns a second or fewer **[V]** (E-UI30, 6); a jump with the scroll bar takes one way there and back.

**The rest of the controls** say what they want in the same words: the editors in a table's cells, the column menu, `comboBox` whose list lies at its field, the tabs, the calendar, overlays and windows. `imageCropper` needs the browser's canvas and does not run on a page on a server; an island (16.8) is the way to have one there.

**The memory of a page** is what the server holds for each open tab, and a table is most of it. The table tells its rows and cells what concerns them, and none of them follows the table by itself: a row of a hundred cells follows the focus with one listener and not with three hundred. That holds on every backend. On a page on a server a row has its cells in slots without an entry of a keyed list for each. A page with a table of 50 rows and five columns takes 0.96 MB, where it took 2.5. 0.4 of that are the properties of the rows and cells, eight of a cell, which are part of the API of 1.x whether somebody asks for them or not; made on demand they would leave 0.6 (E-UI28, 2).

**What it does not do.** Widths and places that the user gave to columns and windows are the page's state; a page that is built again (16.6) has them only if the application remembers them. A carousel on a page on a server does not advance by itself. Tab in the column menu closes it and goes no further.

### 16.8 Islands

An editor for documents, a map, a drawing that one moves about in: what draws at the speed of the hand, or needs what only a browser has, runs in the browser. In a page that runs on a server it needs a place, and in any other page a border: an element of which the page knows the properties and the events, and nothing of what is in it **[V]** (E-UI29).

```scala
island("sales-map", HeadEntry.module("/maps.js")) {
  give("places", places.map(_.asJson))
  on("picked") { event => region.set(event.detail) }
}
```

**It is a custom element**, so the browser itself joins the element and its program, in whichever order they come, and anybody's will do. This library's own are filled with `IslandElement.define("sales-map")(island => …)` in a Scala.js program: `property` is a holder that the page fills, `tell` an event with a text, `field` a value, `view` what the user sees beside it, `show` mounts a component of Scala EE UI. The program is another one than the page's and is built by itself; the two share no class, only texts, numbers and booleans. A text may be JSON.

| | The page says | The island says |
|---|---|---|
| properties | `give(name, value or holder)` | |
| events | `on(name)`, any of its own | `tell(name, text)`; the page reads `event.detail` |
| a value | `value`, `disabled`, `readOnly` | `changed()`, which is an `input`; it writes the value down when somebody asks |
| the focus | `focus()` | `focus` and `blur` of the element, whatever in it has the focus |

**`islandInput(tagName, code*)(_.member) { … }` is one as a field of a form**, bound, checked and remembered like an `input`. A control with functions of its own extends `IslandInput` and is bound with `IslandInput.bound`. The form has the value when the user pauses for half a second, leaves the island or does anything else in the page: writing down a document takes longer than a key.

**Its code is in the document's head as long as it is there**: `HeadEntry.module` and `HeadEntry.styleSheet`, each once however many islands ask for it. An island is filled when the page has said what it had to say about it and the document's style sheets are loaded, three seconds later in any case: an editor that measures itself without its styles measures something else. Until then nothing that the page says is lost, the focus included.

**A server that renders the page writes the empty element.** A browser that takes the page over leaves alone what an island's program may have put into it by then.

**An island works before its page does**, which on a server may sleep until its user wants something of it (Scala EE Remote). So the server's markup says what the page has to do with the island: `data-ui-hears` at its element is `*` where the page listens to the island, or to something of its own in it, and otherwise the events that it listens for at the elements around it. An island without the attribute is its program's alone, and what happens in it is no reason to wake the page. What the browser does by a rule alone, without a handler, is not in it, and neither are listeners at the window.

**On a page on a server** the player treats an island as it does a field, by its name with a hyphen, and goes no further into it: what happens inside reaches the page only as the island tells it. `disabled` and `readOnly` are looked at again there.

**A long value goes to the server once.** From 1024 characters on the browser says where the text begins and ends as the last one did, and what is new in between: `[start, end, text]`. The page puts it together with what the browser said last, and refuses what cannot be. A sentence typed into a document of a megabyte is a message of a sentence. How long a value may be is `LivePage`'s `longestText`.

**A display that hands over** (16.6) gives the next one the island's value, and what the island says of itself with `view`: a text, for the cursor or for what is open. The island there begins anew with both. What it does not say is gone, an editor's history of changes for one.

**What it does not do.** Components of the page do not go into an island, and a page cannot call one: it gives it a property. `IslandElement` puts what it is filled with into the element itself and not into a shadow tree, so the page's styles reach it.

### 16.9 A page in a test

`scala-ee-ui-remote-testkit` has `Screen`, a browser's window that is none **[V]** (E-UI30). It plays the batches of a `LivePage` with the player that a browser has, on nodes of its own, and says to the page what a user does there, as the browser would. What brings the messages from one to the other is Scala EE Remote's test kit (its ARCHITECTURE 8.1), on the JVM and without a network.

```scala
screen.field("Name").enter("Ada")
screen.button("Save").click()
assert(screen.text.contains("Saved"))
```

**A test finds what a user finds**: a button by its name, a field by its label or its placeholder, everything else by a CSS selector. What nobody could click, because it is hidden, disabled or gone, is refused with the reason. A click takes the focus along, says `change` for the field that was left, follows a label to its field, checks a box and sends a form; a key moves nothing by itself. The rules of a listener (16.3) hold as in a browser: what is to be prevented is, and what is thinned there by time is told at once here.

**It has no layout and no style sheets.** An element is as large as its own style says, or as the test says with `showAs`; a list has 600 pixels for its rows and 32 for each, so that a table shows some of its rows and gets the others by `scrollTo`. What the browser does by itself (16.7), dragging a column, a test cannot do, and it tells the page the result instead. An island (16.8) is an empty element: the test fires its events and enters its value.

### 16.10 What a page on a server guards against

A browser says what it likes, and a page is there for many (Scala EE Remote's ARCHITECTURE 7.3). Of that, this belongs here **[V]** (E-UI30):

- **Styles go by the style's own interface**, in the browser module and in the player: `setAttribute("style", …)` is what `style-src 'self'` refuses, `style.cssText` it allows. The markup of a server render still has the attribute, so a page that is rendered on a server and has styles of its elements needs `'unsafe-inline'` or none.
- **A window is as large as a window can be.** A table makes the rows and the columns that are in sight, and on a server the browser says how large that is: at most 16 384 by 8192 pixels are believed.
- **Long texts have one limit for the whole page**, `longestText`, not one for each field.
- **A message names a field once**, an address is written down as an address, in ASCII, and a number that cannot be ends the page.
- **A handler's time is the page's time**, whoever has started it: `TurnDispatcher` says since when somebody has the turn and who, for timers and for the answers of calls too.
- **The controller of a request is given back.** `RootScope` and `RenderScopes` (11.2) destroy the `RequestContextController` they have asked the container for. The container kept it until its own end, some 700 bytes for each server render.

### 16.11 A backend of its own

Scala EE Remote went back to its earlier design on 2026-12-23 **[D]**: the first answer is HTML with everything on it, and a program of 15 KB takes that over. It does not record operations and play them (16.2). Its nodes are those of a server render, each of which also knows what its browser has been told, and they come from its own repository. It speaks this module's words, `EventRule`, `Watch`, `PageHistory`, so the components are the same in both, and needed two things more **[V]**:

- **The string backend's nodes are open.** `SsrHostElement` and `SsrTextNode` are classes that another may build on, and what a tree that lives on reads of them, its children, attributes and styles, is `private[ui]`. A server render makes these classes themselves and costs what it did.
- **`RenderRoot.cookies`**, the cookies of the browser that shows the tree, if the tree can ask for them. A list with `crawlable` keeps its place in one, and does it on every page that has a keeper. In a page of 16.2 there is none, and a list begins at its top there, as before.

A list that is told to go to a row says so to its viewport, `scrollTopTo(row)`. The answer of a backend that has none of its own is to bring the row into sight, as before; one that has puts it under the upper edge, where it is in a page of the browser's own.

The module `scala-ee-ui-remote` and Scala EE Remote's `scala-ee-remote` have the same package and names of classes in common, and cannot be on one class path. Remote keeps the package, since it implements what is `private[ui]` here. So `scala-ee-ui-remote` and `scala-ee-ui-remote-testkit` are published no more from 1.3 on **[D]** (2026-12-23); 1.2.0 stays on Maven Central for Remote 0.9.0. The modules were removed after 1.4 (2026-12-24).

---

## 17. Performance budgets

### 17.1 The request's priorities, and what holds the design to each

**[R]** (E-UI0, 13).

| Priority | Held to by |
|---|---|
| Native performance | A backend calls its toolkit's own operations, and nothing of the framework stands between a holder and a widget but one listener (B-UI2). Scrolling, layout and painting are the toolkit's, with its own recycling (B-UI8) |
| A small runtime | The core depends on Property alone (5.3). Sizes are measured where they matter: the browser's bundle (B-UI5), the APK (B-UI7), the iOS binary (S4) |
| Low memory consumption | A component carries what the kernel needs and nothing else: no id, no render state, no cursor. A binding is one listener record. What the framework adds is budgeted as allocation per operation (B-UI1); the memory of whole applications is reported (B-UI6, B-UI7) |
| A fast start | No class-path scanning and no run-time reflection in any module, as the family rules; B-UI6, B-UI7, S4 |
| Incremental updates | B-UI2, as exact counts |
| Type safety | Compile tests (18.4): a name on a component that lacks it, a field a form's model does not have, a child a container cannot take |
| Deterministic resource management | B-UI9 |
| An understandable API | One idiom on every platform (G2); the rules D1 to D10 fit on a page |
| Minimal abstraction | The kernel's public surface is `AbstractComponent`, `ChildHost`, `HostNode`, `SlotComponent`, `Runtime`, `DslLayer`, the statements, `Context`, `ValueControl`, `UiDispatcher` and `UiEnvironment`. There is no cursor, no widget interface and no layout interface |
| No needless dependencies | The rules of 5.3, checked by the class-file and IR scan |

On memory, two statements of the owner meet. The request names low memory consumption; for Property he ruled that holders are budgeted by time and allocation per operation and not by bytes (Prop. 17, E-P11). This document follows both: it budgets what the framework itself adds per component and per binding, and it reports the memory of applications as information.

### 17.2 The budgets

All ceilings are **[P]**. Baselines are measured on the predecessors with the same programs, as 2.0 does it (2.0, 16): on 1.1.7 in U0, on scala-jfx in the spike S2 and in phase UI3. The ceilings marked "owner" are set by the owner after the measurement. A number that a sibling causes becomes a requirement on that sibling (21.4).

| Id | What | Against | Ceiling |
|---|---|---|---|
| B-UI1 | The kernel alone, on the headless backend: mount and unmount of 10,000 components, as time and allocation per component; the retained size of the mounted tree without native nodes | scala-jfx's kernel on its headless container, on the JVM | JVM: at most 1.10. Node.js and Scala Native: the first measurement of UI1 is the baseline, and later phases stay within 1.10 of it |
| B-UI2 | Targeted updates, as counts of native operations on the headless backend (below) | — | exact |
| B-UI3 | The markup of a server render and of a hydrated page | 1.1.7, for the demo's pages | identical, except where a section of 2.0 changes it (2.0's B-U3). This document changes nothing in it (6.3) |
| B-UI4 | The browser's speed: mount of 10,000 components and update of 1,000 bound texts; insert, remove and move in a rendered list of 10,000 rows; a server render of the demo's largest page (2.0's B-U2a to B-U2c); and, new here, hydration of that page | 1.1.7, measured in U0 (E-UI7): in Chromium 596 to 607 ns per component, 291 to 303 µs for a move by rebuild, 11.7 ms for the server render of `/table` on Node.js, 29.8 to 30.9 ms for its hydration | at most 1.10; a move faster than 1.1.7's rebuild |
| B-UI5 | The browser's size and its forms: 2.0's B-U1a, B-U1b, B-U4 and B-U5, unchanged | 1.1.7, measured in U0 (E-UI7, E-UI8): B-U1a 642.1 KiB gzip; a form page with its validators adds 141.4 KiB to a small 1.1.7 program. The family's side: the same page adds 160.7 KiB with Validation, **238.5 KiB** with Validation and the mapper (B-U1b); the container with ten beans adds 162.9 KiB and starts in 18 to 21 ms (B-U4) | as 2.0 sets them. **B-U1b at most 477 KiB gzip**, twice U0's number, measured on U0's form page as U0 measures it (the owner's answer to Q-U11 **[D]**, E-UI4). The neutral core adds nothing to B-U1a's ceiling of 1.10. B-U5 as UI4 measured it (E-UI12), 1.1.7 and 2.0 alternating: the mount 0.85 to 0.95 of 1.1.7's against a ceiling of 1.25; a keystroke, whose ceiling is 3 times 1.1.7's (Q-UI12 (b) **[D]**), was 10 to 12 times 1.1.7's with Validation as it was, and is 1.8 times in Chromium (21 against 11.5 µs) and 2.5 in Firefox (49.5 against 20 µs), 1.25 and 1.75 with layout, since Validation applied XR-UI8. Met |
| B-UI6 | JavaFX: mount of 10,000 nodes in a scene; update of 1,000 bound labels; a scroll through a `TableView` of 10,000 rows with bound cells; JCommander's time to its first window and its resident memory, as a native image | scala-jfx 0.1.0-SNAPSHOT, where state is JavaFX's observables | at most 1.10. This is where holders behind the bridge meet JavaFX's own observables (A-UI6) |
| B-UI7 | Android: the release APK of the sample application after R8; a cold start to the first frame; the bootstrap of a container with ten beans on ART | — | information from S3; the owner sets ceilings after it |
| B-UI8 | Frames while a virtualised list of 10,000 rows scrolls, on JavaFX, Android and iOS. As a count: rebinding a recycled cell in bound mode is one write to the cell's holder and one native write per bound property whose value differs, with no mount. As a time: the longest pause of the UI thread during the scroll, on iOS including garbage collection | — | the count is exact. The time: under one frame of the device, 16.7 ms at 60 Hz; confirmed or changed by the owner after S3 and S4 (A-UI18) |
| B-UI9 | Release. After an unmount no listener of the tree remains on a holder that outlives it and no timer of it runs. JavaFX: the root is collectable. Android: the activity is collectable after `onDestroy`. iOS: the handle table holds no entry of the subtree, and every retained object was released once | — | exact |
| B-UI10 | Remote costs nothing to an application that does not use it. It is a module of its own that no module a page is made of knows; the seams it uses are the ones the local backends use | — | exact: the scan finds no type of Remote in the JARs of those modules, and B-UI1 is the measure of the seams |
| B-UI11 | The markup of a chart of twelve places with a series of bars, one of lines, a caption and a legend, the *reference chart* of 12.10 | — | 8 KiB, not compressed |
| B-UI12 | That chart in a page on a server: what a changed value of a bar sends, and a changed line | — | 300 bytes; 12 bytes for each point |
| B-UI13 | That chart's heap on a server, and one more bar or place | a page without it | 64 KiB; 1.5 KiB |
| B-UI14 | What SVG adds to Remote's program in the browser, with gzip | the program of Remote 2.0.1 | 0.2 KiB |
| B-UI15 | What the reference chart adds to a program in the browser, minified and with gzip | a page with one text that can be translated | 40 KiB |
| B-UI16 | The path of a line with 1,000 points, warm, on the JVM | — | 1 ms |

**B-UI2 in detail.** The headless backend records every native operation, so "targeted" is a number and not an impression:

| Event | Native operations |
|---|---|
| A write to a holder that is bound to *k* native properties | *k* writes; no structural operation; no component created |
| A handler that writes five holders feeding one derived text | one write, with the net value |
| A write that leaves the net value equal | none |
| A setter given a plain value | one write at composition; no listener |
| `when` changes | the mounts or unmounts of its branch; nothing outside it |
| One row inserted into a rendered list of 10,000 | the row's own mounts; one attach per native node the row contributes |
| `Moved(from, to)` | one `moveChild` per native node of the row; no mount, no unmount, no write |
| A sort, `Permuted` | the rows outside the longest run that keeps its order are moved; nothing is rebuilt |
| The keyed form: a key remains and its value changes | one write to that row's holder; the component stays |

**Measured in UI1** **[V]** (E-UI9). B-UI2: every row of the table is an exact check of Tier 0 and holds. B-UI1 on the JVM: the new kernel mounts a leaf in 68 ns against scala-jfx's 74 (medians of seven and five runs, 0.92; the single runs scatter from 0.80 to 1.49, F21), allocates 0.81 and retains 0.84 of scala-jfx's per component, and mounts a list of 10,000 rows in 0.02 to 0.04 of its time (F1). The first numbers of UI1 on Node.js and Scala Native, now the baseline, are in `docs/ui1/report.md`, section 3: for example 126 to 134 ns per leaf on Node.js and 118 to 119 ns on Scala Native.

**Measured in UI3** **[V]** (E-UI11). B-UI6 holds: one program on the port and on scala-jfx 0.1.0-SNAPSHOT, run alternately on the P-cores, medians of three rounds. Mount of 10,000 labels into a root in a scene with a layout pass 1.01; update of 1,000 labels bound to JavaFX properties 0.81 (per round 0.78 to 1.00), with a layout pass 0.99; a scroll through a `TableView` of 10,000 rows with bound cells 1.00; JCommander's native image, time to its first window 1.05, working set and private bytes 1.00. The first run found the update at 1.21, a holder and a derived text behind each JavaFX observable; a setter now writes an observable string with one listener (13.2, F5). Labels bound to Property's holders update as fast as those bound to JavaFX properties, so A-UI6 holds. `docs/ui3/report.md`, section 5, has the absolute numbers.

**Measured in UI8** **[V]** (E-UI14). B-U1b on the product: U0's form page, its models and its form with an input, a sub-form and an array form on `browser-forms` and the mapper, against the same page without the form, both linked with `fullLinkJS` and measured as U0 measures (Vite's minifier, then gzip): the form page adds **244.4 KiB** (U0 on S2's kernel: 238.5) against the ceiling of 477. **Met.** `docs/ui8/report.md`, section 2.

**Measured in UI9** **[V]** (E-UI31). B-UI11: 5,693 bytes. B-UI12: 149 bytes for a bar, 9.6 bytes for each point of a straight or a stepped line. **A smooth line needs 31.3, over the ceiling**, since each of its points has two more that bend it; 1,000 points are 31 KB before compression, and a source that is fast is better shown by a straight line. B-UI13: 55.5 KiB, and 1.1 KiB for a bar as for a place. B-UI14: 74 bytes. B-UI15: 31.7 KiB, and 12.5 KiB more where an axis has dates. The plan had put its 40 KiB against a page without any text that can be translated, where it is 62.0, of which 30.3 are the library's i18n that any control with a text of its own brings too; the ceiling stays and what it is measured against has changed. B-UI16: 0.06 ms for a straight or stepped line, 0.13 ms for a smooth one. `docs/ui9/report.md`, section 3.

G9, "not slower than the predecessors", is B-UI1 to B-UI8.

---

## 18. Tests and the conformance suite

**[R]** The common semantics of lifecycle, binding and composition get conformance tests (E-UI0, 13). **[P]** (ADR-UI18): the suite is the definition of the kernel's behaviour, and a backend is a backend of Scala EE UI when the suite passes on it.

### 18.1 Tiers

| Tier | What | Runs on |
|---|---|---|
| 0. Kernel conformance | The scenarios of 18.2 against the headless backend of `scala-ee-ui-testkit`. A scenario prints a log of lifecycle events and native operations. The log is a golden file and is the same on every platform, as the family's conformance programs are **(doc)** | JVM, Node.js, Scala Native; nothing but Property is needed |
| 1. Backend conformance | The same scenarios against each real backend, through a probe (18.3) | The DOM in real browsers; the string backend with a hydration round trip; a JavaFX scene; an Android emulator; the iOS simulator |
| 2. Ported suites | scalajs-ui's 589 tests in 81 suites and its Playwright suite **(src)**; scala-jfx's two tiers **(doc)** (JFX 6) | as today |
| 3. Applications | The sample application (22); the documentation site; JCommander | per platform |

The headless backend has list containers, single-child containers, slots, children that are no views, cells and detached roots (6.2), and it can be given a tree of existing nodes, so that adoption (6.4) is covered on three platforms without a browser.

### 18.2 The scenarios

Each line is a scenario, or a small group of them, with a golden log.

**Lifecycle**

* Mount order: entered, attached, composed, `afterCompose`; children in order; a virtual child's children land in the nearest child host, because binding comes before composing (6.5).
* A failure in `compose()` rolls back: nothing stays attached or subscribed, the failure is rethrown, a cleanup failure is attached to it.
* Unmount order: the topmost native nodes are detached as one operation; children are released in reverse mount order, detached children likewise, a component's subscriptions last in, first out.
* A failing cleanup does not stop the next; the first failure is thrown at the end with the others attached.
* `dispose()` twice does nothing the second time; a DSL call on a released component throws.

**Composition**

* Position: nested virtual components (`when` in `foreach` in `when`) with insertions in the middle; the node to insert before is found through virtual parents (6.3).
* Slots: a slot is emptied before it is filled; control flow inside a slot; a slot refuses a second child.
* A host rejects a child it cannot take, with a message that names both.
* Detached children: lifecycle and context values through the owner; absent from the owner's physical children; released with the owner.
* Move: the component, its children, its subscriptions and its state are kept; a move that would change resolved context values is refused.
* Reorder: the fewest moves; a child the backend pins stays in place.
* Context: `provide` and `inject` through virtual components, slots and detached children; a missing value fails with its name.

**Control flow**

* `when` and `whenElse`: tear down before build; a condition that changes and changes back within one batch mounts nothing.
* `foreach` with each of the five steps, and with several steps in one change, where each index refers to the list after the step before it (Prop. 7.3).
* `foreachIndexed`: the index holders follow insertions, removals and moves.
* The keyed form: a key that remains keeps its component; a new value reaches it through its holder.
* `dynamic`: the old content is released before the new is built.
* Releasing a statement releases everything it mounted.

**Binding**

* One way: one listener and one write per change; a plain value registers nothing; the listener is gone after the unmount.
* A batch: several writes in a handler cause one native write with the net value; the handler sees the old native state until it returns (9.4).
* Both ways, on `ValueControl`: the control adopts the source's value; a native edit writes the holder; nothing echoes.
* Text: a `String`, a holder and a translatable message; a change of locale rewrites translated texts and nothing else.

**Cells**

* Declarative mode: the content is unmounted and mounted when a cell shows another item. Bound mode: one write. Either way the content is released with the list.

**Threads**

* The guard: a structural operation or a setter off the UI thread throws.
* The dispatcher: `execute` runs later, on the UI thread, in a batch; a timer stops with its component; time is virtual in tests.
* A failure of an asynchronous callback reaches the root's error handler and nothing else.

**Adoption**

* A host with existing nodes hands them out in order; a host that was created adopts nothing; after completion nothing is adopted; a mismatch is reported with its path; a boundary recovers by building its range.

**Release**

* After a root is unmounted, a write to any holder the scenario used causes no native operation and no call into the tree (B-UI9). Counting a holder's listeners directly needs a hook in Property (XR-UI5).

### 18.3 The probe

Tier 1 needs a way to run a neutral scenario against a toolkit. A backend's test module implements a small probe. UI1 built it as follows, wider than draft 0.4's sketch, because the binding, text, thread and B-UI2 scenarios need controls, time and the native operations **[V]** (E-UI9):

```scala
package com.anjunar.scalaee.ui.testkit

final case class RootOptions(i18n: I18nRuntime = I18nRuntime.Identity, checkThreads: Boolean = true)

trait BackendProbe:
  def name: String
  def reset(): Unit = ()                                                  // before each scenario
  /** Runs a scenario on the backend's UI thread, in a fresh root that is a container with a list of children. */
  def run(options: RootOptions = RootOptions())(scenario: ProbeDsl ?=> Unit): Unit

trait ProbeDsl:
  def root: AbstractComponent
  def environment: UiEnvironment
  given rootScope: AbstractComponent = root                               // `import probe.{*, given}`
  def box(body: AbstractComponent ?=> Unit)(using AbstractComponent): AbstractComponent      // a container with a list of children
  def leaf[T](text: T)(using TextValue[T], AbstractComponent): AbstractComponent             // a String, a holder, a message
  def button[T](text: T)(handler: => Unit)(using TextValue[T], AbstractComponent): AbstractComponent
  def field(source: Property[String])(using AbstractComponent): ValueControl[String]         // bound both ways (9.2)
  def slots: Option[SlotProbe]                  // a container with named places, where the toolkit has one
  def cells: Option[CellProbe]                  // a virtualised list, where the toolkit has one
  def snapshot(): NativeTree                    // the native tree, read back from the toolkit
  def snapshot(component: AbstractComponent): NativeTree
  def activate(component: AbstractComponent): Unit                        // the toolkit's primary event on that node
  def edit(control: ValueControl[String], text: String): Unit             // the user types
  def settle(): Unit                            // until the UI thread has nothing left to do
  def advance(time: FiniteDuration): Unit       // virtual time where the backend has it
  def offUiThread[A](body: => A): A             // as if on another thread
  def journal: Journal                          // the native operations: create, attach, move, detach, text, slot, adopt, …
```

The portable scenarios (`Scenarios` in the test kit) are written against this trait alone; what needs the headless backend itself (pinning, adoption, B-UI2's exact counts, the compile-time rules) is a suite of its own.

`snapshot()` reads the toolkit and not the framework's bookkeeping: `childNodes` in a browser, `getChildren` in a scene, `getChildAt` on a view group, `subviews` on iOS. What a scenario asserts is therefore what a user would see. A later backend, Remote among them, starts by implementing the probe.

### 18.4 Per platform, and other kinds of test

| Platform | Besides the common scenarios |
|---|---|
| Browser and server | For every page of the demo: server render, hydration, and a comparison of the hydrated DOM with a client render's, with a mutation observer proving that hydration created and removed no node. The markup against 1.1.7's (B-UI3). The asynchronous render with its timeout. Interleaved renders (A-UI7). The Playwright suite in the browsers 1.x supports |
| JavaFX | scala-jfx's headless tier and its tier on the real toolkit. The bridge's list changes under a `TableView` and scala-jfx's listener under `foreach` (13.2). Focus kept in reorders. `assertCollectable`. JCommander's native-image run |
| Android | Instrumented tests on an emulator: a rotation rebuilds the tree, keeps the view model and leaves the old activity collectable; a `RecyclerView` receives the notification that belongs to each step. The same tests on the release build, so that the keep rules are tested and not assumed |
| iOS | A test binary in the simulator: the handle table is empty after a screen is dismissed; retains and releases balance; a callback for a released component is ignored |

* **Compile tests** assert that a mistake does not compile and what its message says: `spacing = 8` inside a `label`, a `tab` outside a `tabPane`, `input(_.nmae)`. They use the compiler's `typeCheckErrors`, as Property's suites do **(doc)**.
* **Scans.** No toolkit type in a neutral module, no JVM-only API in shared code, no API that ART lacks in what the Android module links (5.3).
* **Benchmarks.** One program per budget, kept in the repository and run at the end of every phase that can move it.
* **The API check** of the family (MiMa and TASTy-MiMa in Property **(doc)**) guards the published surface from 1.0 on. Built on 2026-12-08 as in CDI and Validation: the JVM rows of the published libraries with MiMa and TASTy-MiMa, the Scala.js rows with TASTy-MiMa, against `project/compatibility-baselines.txt` (`scripts/verify-compatibility.sh`); `docs/compatibility.md` states what is API, and that the artifacts of one release go together, since the modules call each other's `private[ui]` members. Its 31 checks pass against the last commit as baseline, and a removed public method fails MiMa and TASTy-MiMa on both platforms **[V]** (E-UI15).
* **CI.** The neutral modules on the JVM, Node.js and Scala Native, on Scala 3.9.0 and 3.10.1; the browser suites; JavaFX 25 under a virtual display and 26 headless (13.3); an Android emulator; a macOS runner for the simulator (A-UI20). The last two are added when their proofs of concept have shown that they work.

---

## 19. Migration

Two code bases move: scalajs-ui with its application, and scala-jfx with JCommander. Neither can be mixed with its successor in one tree, since a tree has one kernel; each consumer therefore migrates in one branch, as 2.0 decided for the browser (2.0, 14.1 **[D]**).

**Carried over, not reimplemented.** The owner asked whether scalajs-ui and scala-jfx are reimplemented in full (E-UI4). They are not **[D]** (Q-UI1, Q-UI4): one part is written anew, and the rest is carried over with the changes this section lists. The counts are lines of main code per package, without the demos **(src)**:

| | scalajs-ui 1.1.7 (35,300 lines) | scala-jfx 0.1.0-SNAPSHOT (13,100 lines) |
|---|---|---|
| **Written anew: the common kernel** (section 6). Neither existing kernel can stay as it is: scalajs-ui's depends on the DOM and the cursor, scala-jfx's on JavaFX's observables and subscriptions and on the JVM. The new one takes scala-jfx's design, algorithms and kernel tests (positions without markers, mount and unmount order, rollback, reorder, slots, detached children, cells), scalajs-ui's keyed children and the notion of adoption, and is built for three platforms on Property | replaced: `AbstractComponent`, `Runtime`, `DynamicMountPoint`, the statements, `Condition`, `Context`, `TextValue`: about 1,200 | replaced: the same classes with `ChildHost`, `HostNode`, `SlotComponent`, the scheduler and error-handler interfaces, and its copy of i18n: about 1,900 |
| **Rebuilt: the cursors become the browser's hosts** (7.6, 12.1). The rules of hydration move with them: claiming, whitespace, anchors, the head, faults, boundaries | `Cursor`, `DomCursor`, `SsrCursor`, `HydratingCursor`, `DeferredHydrationCursor`: 900 | — |
| **Replaced by the family or removed, as 2.0 decided** (2.0, 4.1 **[D]**) | `ui.core.state` 600, `ui.forms.validators` 900, `scalajs-ui-json` 1,500, the TypeScript bridge 5,400 | — |
| **Rebuilt inside, as 2.0 decided** (2.0, 7) | the forms: binding by path and validation new, their controls carried over; 3,200 | — |
| **Moved, as 2.0 decided** | the editor to ember: 3,200 | — |
| **Carried over and adapted** | the HTML components and their DSLs, the node abstraction, the mutation guard, the document head, the request, i18n (into the core), remote lists; router, viewport, controls, WebAuthn: about 18,400 | the node, pane and region components, `FxRuntime`, the capability DSL, graphics, input, layouts, stages, `FxObservables` and the FX scheduler; the controls with their cell hosts; richtext and terminal: about 11,200 |

What "adapted" means: almost every file is touched, and its logic stays. The changes are the cursor parameter (19.1), imports and packages, and the calls on state, which follow 2.0's rule set in scalajs-ui (2.0, 14.2) and gain holder overloads in scala-jfx (19.2). The tests move with the code: scalajs-ui's 589 tests and its Playwright suite, and scala-jfx's two tiers, are ported and remain the gate of every phase (section 18). That is the reason for carrying over rather than rewriting: the suites, the server's markup (B-UI3) and JCommander keep proving that nothing that worked was lost, which a rewrite would have to prove again from nothing.

### 19.1 scalajs-ui and its applications

This section assumes the recommended answers to Q-UI1 and Q-UI3. The application then migrates once, and one rule set does it: 2.0's `ScalajsUi2` (2.0, 14.2), with what this document adds. Everything 2.0 lists stays as it is there: the holders, the handles, the list operations, the annotations, the validators, `input("name")` to `input(_.name)`.

Added by this document **[P]**:

| Mechanical (rewritten) | By hand (reported with its location) |
|---|---|
| Imports. `ui.core.component`, `ui.core.statement`, `ui.core.di`, `ui.core.text` and `ui.core.i18n` to the core's packages; `ui.core.layout`, `ui.core.dsl` and `ui.core.document` to `com.anjunar.scalaee.ui.html`; the other modules to their new roots (Q-UI2) | An import of `ui.core.render` in application code that is more than the cursor's type |
| `(using AbstractComponent, Cursor)` to `(using AbstractComponent)`; the import of `Cursor` removed | A cursor kept in a field or handed to a function that does something with it |
| `A ?=> Cursor ?=> Unit` to `A ?=> Unit` | `cursor.sub`, `before` and `fresh`, and the `claim…` operations |
| `compose(cursor: Cursor)` to `compose()`; `render(this, cursor)` to `render(this)` | The boot code: `DomCursor`, `SsrCursor` and `HydratingCursor` created by hand, to `UiBrowser.boot` and `UiServer.renderToString` (12.1) |
| `cursor.isBrowser`, `isHydrating`, `afterHydration { … }`, `browserUrl` and `asyncContext` to the browser module's functions | |
| A component that declares a `tagName` extends the browser's `ElementComponent`, which keeps that member; `AbstractCustomComponent` stays | A `tagName` that is computed |

How much that is: in the demo of 1.1.7 the cursor is named in 110 lines of 31 of its 65 files, and all but the boot code in its `Main` have the shapes of the left column **(src)**. In the framework's own modules it is named in 77 of the core's 171 files, 66 of the controls' 107 and 44 of the forms' 108 **(src)**; those are ported by the phases and not by the rule set.

What does not change for an application: its pages and components as text, apart from the lines above; its stylesheets; its routes; the markup the server sends (B-UI3); the wire format (2.0, 14.3).

The application's own steps are 2.0's (2.0, 14.3): Scala 3.9; the rule set; services as beans; `HttpJson` replaced by the REST module. One of its features is migrated as the pilot in phase UI8, and its diff is the evidence for G2.

**If Q-UI1 is answered with "2.0 first"** (R2), the application migrates to scalajs-ui 2.0 with 2.0's rule set, and a second time, later, with the rules of the table above alone. The second migration is mechanical and touches every file that names the cursor or imports a package of the framework; in the demo the first alone is about half of the files.

**If Q-UI3 is answered with B′**, the three rows about the cursor fall away and the browser keeps its signatures.

1.1.x receives fixes while consumers are on it and no features (Q-U13 **[D]**).

### 19.2 scala-jfx and JCommander

scala-jfx is a snapshot with one consumer and no repository of its own **(src)** (Mat. 3), so its sources are moved and not released a last time **[P]**:

1. The sources of `core` and `controls` move into `scala-ee-ui-javafx` and `scala-ee-ui-javafx-controls`; the package `com.anjunar.scala.jfx` becomes `com.anjunar.scalaee.ui.javafx`.
2. Its kernel classes are deleted and their imports point to the core (13.1). `addSubscription` becomes `own`; a `javafx.util.Subscription` is owned through an adapter.
3. `UiScheduler` and `UiErrorHandler` leave the signatures and come from the root's environment.
4. Every setter gains the overload for a `ReadOnlyProperty`; `bindValue` takes a `Property`; the overloads for `ObservableValue` stay.
5. The kernel tests of its headless tier become scenarios of the core's suite; the others stay with the module. UI3 kept the kernel tests in the module as well, where they run against the core through JavaFX's hosts on a root that checks no thread **[V]** (E-UI11, D6): all 73 of scala-jfx's tests pass.
6. `richtext` and `terminal` are ported with their consumer's pilot (Q-UI4).

JCommander then changes in two steps, and the second is optional line by line:

* **To build again:** the dependency, the imports, and its `ComponentBridge` with the `componentScope` given, which is deleted because the module provides that scope (13.2) **(src)**. UI3's pilot found more **[V]** (E-UI11, F2): JCommander's language was a lexical `I18nRuntime` and is now the root's, given to `FxRuntime.launch`, with a five-line `RuntimeTexts` for its `message.text` and `resolveNow`; and since a message's text is a holder, 15 chains of JavaFX's `flatMap` over texts became `computed` blocks. 23 files in all (`pilot/jcommander.patch`).
* **To read better:** its 96 conversions (`asObservable`, `asObservableList` and their typed variants) **(src)** can go one at a time, since a setter takes the holder itself and the converted form stays valid. The pilot left them as they are; they compile.

Its suites and its native-image build are the acceptance of phase UI3. **Reached** **[V]** (E-UI11): on the port and on scala-jfx alike, 127 tests pass and one cancels itself, `cdiValidate` finds 103 beans and no error, and the native image builds and passes its smoke test.

### 19.3 What follows them

* **scalajs-ember and the editor module** follow as 2.0 decided: the editor lives with ember (Q-U5 **[D]**) and returns when ember has been ported onto the new browser module (2.0, 19.2). **Ported** **[V]** (E-UI18, the stack plan's A-U4): ember 2.0 on UI 1.0.0, the editor as `scalajs-ember-control` (`ember.editor.control`), every suite and the browser suite (939) passing, the local branch `2.0` of the checkout; its release is the owner's, and the npm package its harness names is missing (F-UI18-1). Against it the stack's editor code compiles, the 528 imports of eight feature frontends, with user and newsletter, and their suites pass (130 tests); porting real code closed five gaps of the rule (E-UI18, 2.1).
* **The documentation site and the landing page** are 2.0's (Q-U17 **[D]**).
* **The TypeScript facade** ended with 1.x (Q-U4 **[D]**).
* **Applications on JavaFX's own observables** keep working on `scala-ee-ui-javafx`: a view model may hold JavaFX properties, at the price that it is not shared with another platform.

---

## 20. Decision records

*Accepted* by the owner's answers of 2026-12-07 (E-UI4): ADR-UI12 by Q-UI1, ADR-UI13 by Q-UI4, ADR-UI19 by Q-UI10, and ADR-UI02, which those two answers presuppose; ADR-UI03 by Q-UI3, on the condition of the spike S1, which passed (E-UI6), so ADR-UI03 holds without condition and B′ of 7.5 is not needed. ADR-UI12's condition, the spike S2, passed as well (E-UI5). ADR-UI15 and ADR-UI16 wait for their proofs of concept (Q-UI6, Q-UI8). The others are *Proposed*: they are accepted with the report of the phase that builds them, or by the owner's approval of this draft as a whole.

**ADR-UI01 — One architecture, native widgets.** Context: five targets. A framework can share a widget set, which it draws or maps, or it can share what lies beneath the widgets. Decision: common are the logical tree, its lifecycle, composition, control flow, binding, the threading rules and the idiom of the DSL; widgets, layout, styling, events and resources stay each platform's, and a view is written per platform (section 4). Reasons: the request; a mapped widget set is the smallest common denominator of four toolkits and a drawn one is a rendering engine; the owner's two frameworks already share exactly this much. Rejected: a common `Button` and a common layout vocabulary. Cost: an application has one view module per platform.

**ADR-UI02 — One kernel, in a neutral core, taken from scala-jfx.** Context: the kernel exists twice. scalajs-ui's is tied to the DOM and to the cursor; scala-jfx's has neither and reaches containers through an interface. Decision: `scala-ee-ui-core`, built for the JVM, Scala.js and Scala Native, holds the kernel; it is scala-jfx's with the holders exchanged, plus adoption and keyed children from scalajs-ui (section 6). Reasons: hosts as an interface cover lists, slots, children that are no views, cells and detached subtrees, which a kernel shaped after the DOM cannot; JCommander has carried it; three platforms make the headless suite and Remote possible. Rejected: generalising scalajs-ui's kernel, which keeps the cursor and `tagName`; a kernel per platform held equal by convention, which is today's state. Cost: the larger code base with the larger suites moves onto the kernel of the smaller, so the spikes S1 and S2 come first.

**ADR-UI03 — One composition context; the cursor leaves the DSL.** Question: Q-UI3. Context: 7.1 to 7.5. Decision: a DSL function takes `(using AbstractComponent)` on every platform; the core defines no cursor; positions are computed; what belongs to a render belongs to its root. Reasons: a cursor used to mount is the one of the component in scope, so the parameter carries nothing; a cursor cannot express a slot or a cell; a stale cursor cannot exist; control flow is written once. Rejected: A, B and B′ of 7.5; B′ was the fallback and is not needed, since S1 passed (E-UI6). Cost: every signature of the browser's DSL changes, mechanically (in 1.1.7's core 70 files, about 450 lines each way, by S1's count); the way into hydration changes.

**ADR-UI04 — Hydration is adoption.** Decision: before the kernel creates a node it asks `ChildHost.adoptChild`; the browser's hydrating hosts hold the stream of server nodes and the session; every other host answers `None` (6.4, 7.6). Reasons: one seam for the one platform whose nodes pre-exist; hydration's rules move unchanged; the same seam would serve an inflated layout or a nib file. Rejected: a cursor interface in the core for hydration alone; hydrating by a second walk after a client render, which gives up claiming while composing and with it the report of a mismatch where it happens. Cost: one virtual call per mount on every platform.

**ADR-UI05 — Positions are computed from the logical tree; markers are a backend's option.** Decision: 6.3. The browser keeps its anchors as a run of nodes. Reasons: typed containers have no place for a dummy node; the server's markup stays (B-UI3). Rejected: anchors everywhere; dropping the browser's anchors now, which changes the markup and the ranges hydration boundaries need.

**ADR-UI06 — Scala EE Property is the only state system.** Decision: every public API takes holders; a toolkit's observables appear at its edge only (section 9). Reasons: the request; view models are shared; batches and exact list steps come with it. Rejected: an abstraction over reactive sources, a type class per setter; JavaFX's observables as the JavaFX module's only state, which is scala-jfx today and keeps view models from being shared. Cost: JavaFX pays for the bridge (B-UI6).

**ADR-UI07 — Assignment binds one way; editing both ways is explicit.** Decision: `name = holder` is one way for every static type; `bindValue(holder)` on a `ValueControl[V]` and a form's `input(_.name)` are both ways (9.2). Reasons: no overload by static type decides what a screen does; `bindValue` is scalajs-ui's own word; the rule against echoes lives in one place. Rejected: the request's sketch with infix `bind`, `bindBidirectional` and `:=`, by the owner's correction; binding back whenever the right-hand side happens to be a `Property`.

**ADR-UI08 — Control flow lives in the core and renders lists from steps.** Decision: `when`, `whenElse`, `foreach`, the keyed form and `dynamic` are virtual components of the core; `foreach` applies `ListStep`s; virtualised lists translate the same steps through the cell contract (6.7, 6.8). Reasons: written once for every backend; exact steps need no diff; 2.0 decided `Foreach` on steps. Rejected: control flow per platform, as today; diffing snapshots.

**ADR-UI09 — What belongs to a render belongs to its root.** Decision: a `UiEnvironment` per root and context values on the root; no process-wide state (6.6). Reasons: interleaved server renders, several windows, and later one tree per remote session. Rejected: lexical givens, which cannot differ per tree without passing through every signature; globals.

**ADR-UI10 — One UI thread per tree; nothing is marshalled silently; dispatched code runs in a batch.** Decision: T1 to T8 (10.1). Reasons: Property's ADR-P09; every toolkit here is single-threaded; silent marshalling hides the order of effects; one batch per event is one update per event (2.0, ADR-U03 **[D]**). Rejected: setters that hop to the UI thread; a scheduler or frame loop of the framework.

**ADR-UI11 — Release is explicit and ordered.** Decision: M1 to M4 (10.2): everything is owned by a component and released in one order, without weak references and without finalisers. Reasons: Property's rule that lifetimes come from the owner; on iOS nothing else is possible; on Android a held activity is the classic leak. Rejected: weak listeners; cleanup by the collector.

**ADR-UI12 — `scala-ee-ui-browser` is scalajs-ui 2.0.** Question: Q-UI1. Decision: what 2.0 decided about state, forms, validation, CDI and REST is built in this project, as its browser track, on the common core; scalajs-ui stays at 1.1.x. Reasons: the application migrates once; one kernel; the hardest consumer of the kernel is its first. It revises 2.0 in four places: the packages (Q-U8 **[D]**), the module names (2.0, 4.1), the sentence of its header that scalajs-ui is not a member of the family, and the non-goal "no redesign of the component model, the DSL, the router or the cursors" (2.0, 3.2) as far as the kernel and the cursor go. Rejected: R2 and R3 of Q-UI1. Cost: 2.0's phase U1 grows by the exchange of the kernel (R-UI2).

**ADR-UI13 — `scala-ee-ui-javafx` is scala-jfx on the core.** Question: Q-UI4. Decision: 13.1, 19.2. Reasons: the request asks for integration without needless reimplementation; scala-jfx has one consumer and no released version to stay compatible with. Rejected: scala-jfx kept beside this project behind an adapter, which keeps two kernels; a rewrite.

**ADR-UI14 — Forms, CDI and REST are neutral modules; controls are each platform's.** Decision: `scala-ee-ui-forms`, `-cdi` and `-rest` are built wherever the family's members they stand on are built; a platform module adds controls (5.1, section 11). Reasons: a model is validated by the same code on every platform; the core stays free of a container. Rejected: forms per platform; forms in the core. Cost: 2.0's forms module is cut along a line it does not have today, between the session with its fields and the controls.

**ADR-UI15 — Android: the family's JVM artifacts on ART, the `View` system, sbt with a packaging shell.** Question: Q-UI6. Decision: section 14. Reasons: the request (native views, no WebView); the family's build integration is sbt's; Compose is a runtime of its own behind a Kotlin compiler plugin. Rejected: Compose; Scala.js in a WebView; Scala Native through the NDK, which reaches views only through JNI. Waits for S3.

**ADR-UI16 — iOS: Scala Native, the Objective-C runtime's C API, a C shim, a handle table.** Decision: 15.2 to 15.4. Reasons: the request (Scala Native, UIKit, the smallest bridge); nothing maintained binds Objective-C; the runtime's C API is small and stable. Rejected: an Objective-C or Swift wrapper per widget, which is a large bridge; a binding generator in 1.0 (Q-UI9); the route of 15.8. Waits for S4.

**ADR-UI17 — Readiness for Remote is seams, not code.** Decision: section 16. Reasons: the request. Rejected: ids, serialisable state or a recording backend now. The backend came with 1.2, in a module of its own on these seams (16.2); what it asked of the others is `isLive` and the end of a turn.

**ADR-UI18 — A conformance suite on a headless backend defines the kernel's behaviour.** Decision: section 18. Reasons: the request; the family's practice of conformance programs with golden output; five backends are not kept equal by review. Rejected: suites per backend only, which today say the same thing twice in two vocabularies.

**ADR-UI19 — The DSL is scalajs-ui's idiom with each platform's own names.** Question: Q-UI10. Decision: D1 to D10 (8.1). Reasons: the owner's correction; scala-jfx kept the idiom on a typed toolkit and it carried an application; a common name would hide a difference, as between HTML's `disabled`, JavaFX's `disable` and Android's `enabled`. Rejected: the request's sketch; a common vocabulary; macros that generate components.

**ADR-UI22 — A chart is elements of SVG and HTML that the browser lays out.** Decision: 12.10. Geometry in SVG, in parts of the plot and never in pixels; every text in HTML, in tracks of a grid; tooltips, highlights and the thinning of labels in the style sheet; the numbers in a neutral module of their own. Reasons: 3.2 forbids a layer that draws; the same markup serves a server's render, hydration, the DOM and a page on a server, which cannot measure; the pointer and the window send nothing to a server; a text stays one, for a reader, a search and a translation. Rejected: a canvas, as ExtJS draws on, which renders on no server and is silent to a screen reader; an SVG in pixels, which needs a size before it can begin and is drawn again with each change of it; texts in SVG, which a stretched drawing distorts and no style sheet wraps or hides; a chart library in an island, which sends a program for what is a hundred elements. Cost: a file of styles that an application has to take over; a label's width is estimated, at 0.6 em a character; WebKit does not animate the path of a line.

**ADR-UI23 — A component says that it is SVG's, and a document makes its node so.** Decision: 12.1, `SvgElement` and `NodeParent.newElement(tagName, svg)`. Reasons: `a`, `title`, `style` and `script` are names of both, so a list of names decides nothing; the component knows, and asks nobody. Rejected: to follow the parent, which the kernel would have to ask of every node that is made and which is wrong for the nodes of a detached tree. In a page on a server it is the other way round: what goes to the browser is a tree, whose program follows the parent as the parser does (Scala EE Remote, ADR-RE3), and no message grows.

---

## 21. Risks, assumptions and questions

### 21.1 Risks

| Id | Risk | Weight | Answer |
|---|---|---|---|
| R-UI1 | A DSL without a cursor does not reproduce hydration in every case that 1.x's suites know | High, medium | The spike S1 before anything is built on it (A-UI1). The fallback B′ is confined to the browser and leaves the kernel and the other platforms as designed. **Mitigated** for the core: S1 passed every suite of 1.1.7's core (E-UI6). What remains is the other modules, which UI2 changes by the same rules, the editor's toolbar first |
| R-UI2 | Joining 2.0 to a larger project delays the application's move off 1.x, which was a day from starting | High, likely | U0 starts on 2026-12-08 unchanged. The spikes are bounded and run beside it. The browser is the first track after the core. If the spikes fail, or if the owner prefers, "2.0 first" (R2 of Q-UI1) stays possible at the price of a second, mechanical migration |
| R-UI3 | Five targets and one owner: breadth before depth, and nothing reaches the quality of a product | High, likely | 1.0 is the core, the browser, the server render and JavaFX (Q-UI5). Android and iOS are proofs of concept until a decision of their own. No common widget layer keeps each backend small |
| R-UI4 | Scala Native's support for iOS is two weeks old, has no users to learn from, and the bridge to Objective-C is made by hand | High, likely | S4 before the design of section 15 is relied on; the smallest binding that works; 15.8 or no iOS row as the ways out |
| R-UI5 | The family's gap on Scala Native makes an iOS application poorer than the others: no forms, no validation, no JSON, no REST | High, certain today | Q-UI8; XR-UI1, XR-UI3, XR-UI4; the size of the gap is measured in S4 |
| R-UI6 | Android's build needs two tools, leaves the `R` gap, and follows the pace of the Android Gradle plugin | Medium, likely | Q-UI6; S3 tries two ways |
| R-UI7 | Scala 3 on ART: `lazy val`, R8 on Scala's class files, JDK APIs that ART lacks, virtual threads in CDI | Medium, medium | S3; XR-UI2; a scan of what the Android module links against the API level |
| R-UI8 | The collector pauses the iOS main thread long enough to drop frames | Medium, unknown | S4 measures it (A-UI18). The design allocates little per frame: bound cells, no re-composition |
| R-UI9 | JCommander regresses when scala-jfx moves onto the core and its state passes through the bridge | Medium, medium | scala-jfx's suites are ported first and stay the gate; JCommander's suites and native build are the acceptance of UI3; the setters for `ObservableValue` stay, so its sources can move in two steps (19.2) |
| R-UI10 | Computed positions are slower in the browser than a cursor that already knows where it stands | Medium, low | S1 measures the mount of 10,000 components. An anchor gives a virtual component's insertion point at once. B-UI4 is a gate of UI2. On Node.js and the server render S1 measured no difference beyond the spread of the measurement (E-UI6); the browser's numbers are still open |
| R-UI11 | What 2.0 already carries comes along: the bundle's size (R-U1), behaviour that changes without a failing test (R-U2), request scopes in interleaved renders (R-U3), siblings that still move (R-U4), a JAX-RS client that is not built (R-U9) | as 2.0 | as 2.0 (2.0, 18.1). U0 answered R-U3: no leak with the render's execution context and the empty snapshot, and the check becomes UI5's test (E-UI8, F18). R-U1 has its numbers (B-UI5) |
| R-UI12 | The family publishes together once every member is at 1.0. A UI framework for five platforms as a member would make the family wait | High, if membership gates | Q-UI5: a member that follows the family's publication and does not hold it up |
| R-UI13 | The four DSLs drift apart, since each has its own names, and after a year four views of one screen no longer read alike | Medium | D1 to D10 as rules of review; what is common comes from the core (`render`, the statements, `bindValue`, `cell`, `configure`) and cannot drift; the sample application exists in all four |
| R-UI14 | Android's and UIKit's APIs are large; hand-written wrappers never catch up, and applications live in `configure` | Medium, likely | Q-UI9. `configure` and `native(…)` are typed and first-class, and the wrapped set grows by what applications use |

### 21.2 Assumptions

| Id | Assumption | Checked in |
|---|---|---|
| A-UI1 | A DSL without a cursor reproduces hydration, and every other use of a cursor, on 1.x's own suites | S1 (UI0). **Verified** for the core: 171 of 171 unit tests, 38 of 38 Playwright runs (E-UI6). The other modules in UI2 |
| A-UI2 | scala-jfx's kernel, with the holders exchanged, compiles for the JVM, Scala.js and Scala Native and behaves the same on each | S2 (UI0). **Verified**: one golden log on three platforms (E-UI5) |
| A-UI3 | With anchors as runs of nodes, computed positions produce 1.1.7's markup unchanged | S1; UI2 (B-UI3). **Verified for 1.x's anchors**: 46 of 47 states identical, the 47th corrects 1.1.7 (E-UI6, F8). Anchors as runs of nodes are UI2's |
| A-UI4 | Computed positions and one context parameter are not slower than 1.x's cursors | S1; UI2 (B-UI4). On Node.js no measurable cost (E-UI6); the browser in UI2 |
| A-UI5 | The capability DSL compiles on Scala.js and Scala Native as on the JVM, and stays quick to compile for the larger vocabularies of Android and UIKit | S2; S3; S4. **Verified** for the first half on three platforms (E-UI5); the vocabularies of Android and UIKit with S3 and S4 |
| A-UI6 | Holders behind Property's JavaFX bridge are fast enough for setters, cells and tables | UI3 (B-UI6). **Verified**: B-UI6 at most 1.05 of scala-jfx in every row; 1,000 labels bound to holders update in 0.82 of scala-jfx's time with JavaFX properties (E-UI11). A holder between a JavaFX observable and a setter was the one cost found, and is gone (F5) |
| A-UI7 | Interleaved server renders stay apart with an environment per root (2.0's A-U4 and A-U5) | UI0, as U0. **Verified** with 2 and 40 interleaved renders, on the two conditions of 12.3; the three other ways of running a render's continuations fail (E-UI8, F18) |
| A-UI8 | Scala 3.9 class files, with lambdas, enums, `lazy val` and the standard library, pass D8 and run on ART | S3 |
| A-UI9 | `minSdk` 26 is enough for what Scala and the family use, and acceptable as a floor | S3 |
| A-UI10 | The family's JVM artifacts run on ART: the conformance programs of Property and CDI, Reflection's registry through `ServiceLoader`, the suites of Validation and the mapper | S3; UI6 |
| A-UI11 | Scala code built by sbt can reach the application's generated `R` | S3 |
| A-UI12 | R8 in full mode, with few keep rules, shrinks a Scala application without breaking it | S3 |
| A-UI13 | The kernel's operations map onto `ViewGroup` and `RecyclerView` as designed, and a view model kept across a configuration change leaves the old activity collectable | S3 |
| A-UI14 | Scala Native 0.5.13 links Property and a kernel into a static library that runs inside a host application in the iOS simulator | S4 |
| A-UI15 | arm64 is enough for devices and simulators, and `objc_msgSend` works when cast to a typed function pointer | S4 |
| A-UI16 | Classes defined at run time serve as targets, delegates and data sources, and the shim stays plain C | S4 |
| A-UI17 | The handle table with explicit retain and release leaves no leak and no dangling pointer | S4 |
| A-UI18 | The collector's pauses on the main thread stay under a frame while a long table scrolls | S4 (B-UI8) |
| A-UI19 | The shared sources of Validation and the mapper link for Scala Native with bounded work | S4 |
| A-UI20 | A hosted macOS runner builds for the simulator and runs tests in it | S4 |

An assumption that fails where a sibling is concerned becomes a requirement on that sibling (21.4). A-UI1 and A-UI2 decide the shape of the browser track; A-UI8 to A-UI20 decide whether Android and iOS become rows at all.

### 21.3 Questions

Eleven, each with a recommendation. **The owner decided all eleven as recommended on 2026-12-07** **[D]** (E-UI4), with the conditions the recommendations carry: Q-UI1 holds if the spike S2 passes, and is asked again if it does not; Q-UI3 is C if the spike S1 passes and B′ if not; Q-UI6 and Q-UI8 are settled by the reports of S3 and S4. S2 and S1 passed the same day (E-UI5, E-UI6), so Q-UI1 holds and Q-UI3 is C. The text below keeps the questions as they were put. Q-UI12 was added by draft 0.8, after phase UI4; the owner decided it as recommended, (b), the same day **[D]** (E-UI4, section 5).

**Q-UI1 — How does this project relate to scalajs-ui 2.0?**

On 2026-12-06 the owner decided 2.0: the phases U0 to U7, with U0 to start on 2026-12-08; the component model, the DSL and the cursors kept as they are; the packages `ui.*`; a build for Scala.js only; "not a member of the family" (2.0, 3.2, 4.3, 19.1 **[D]**). A day later this request asks for a framework whose browser part is the same code on a common core.

| | Option | What it means |
|---|---|---|
| R1 | **One project: `scala-ee-ui-browser` is 2.0** | U0 runs as decided. U1 to U7 become the browser track of this project (22.2). The application migrates once. Four things of 2.0 are revised: the packages (Q-U8 **[D]**), the module names, the non-goal that keeps the component model and the cursors, and the sentence "not a member of the family". Everything 2.0 decided about state, forms, validation, CDI and REST stands |
| R2 | 2.0 first, then the port | scalajs-ui 2.0 is built and released as decided. Scala EE UI begins with the core, JavaFX and the proofs of concept, and the browser joins later as a port of 2.0. The application migrates twice, the second time mechanically. Two kernels exist in the meantime, and the common one is designed without its hardest consumer |
| R3 | Two products | scalajs-ui stays the browser's framework; Scala EE UI covers JavaFX, Android and iOS. Against the request, which names the browser first |

Recommendation: **R1**, provided the spikes S1 and S2 pass. **U0 can start on Tuesday under every answer**: it measures 1.1.7 and the family, and nothing it builds depends on this question. Under R1 two spikes are added to it, and U1 waits for their reports. If S1 fails, the browser keeps its cursor (B′) and R1 still holds. If S2 fails, R2 is the answer.

**The other questions**

| Id | Question | Options | Recommendation |
|---|---|---|---|
| Q-UI2 | Repository and names | (a) One repository `scala-ee-ui` with every module; artifacts `scala-ee-ui-*`; packages `com.anjunar.scalaee.ui.*`; scalajs-ui's repository stays for 1.1.x; scala-jfx's sources move in. (b) The core in `scala-ee-ui`, each platform in a repository of its own. (c) As (a), but the browser's packages stay `ui.*` (Q-U8) | (a). A change to the kernel must build and test every backend at once. The qualified root costs a mechanical rewrite of imports in files the rule set touches anyway, and a root package named `ui` invites collisions on the JVM and on Android. Modules a machine cannot build (iOS on Windows) are left out of its aggregate |
| Q-UI3 | The cursor | C: out of every DSL (7.6). B′: the browser's DSL keeps it. A: as today, a kernel per platform | C if S1 passes, B′ if not. S1 passed: C (E-UI6) |
| Q-UI4 | scala-jfx | (a) Absorbed: its sources become `scala-ee-ui-javafx` and `-javafx-controls`, scala-jfx ends, JCommander is the pilot. (b) It stays a project of its own on the common core. (c) It stays as it is, behind an adapter | (a). `richtext` and `terminal` are ported with the pilot and live here as modules outside 1.0's promise, so that JCommander's build holds no UI library |
| Q-UI5 | Membership and release | (a) A full member: the family's first publication waits for Scala EE UI 1.0. (b) A member by name, conventions and rules that publishes after the family and does not hold it up, as Q-U14 decided for 2.0. (c) No member: a consumer | (b). 1.0 is the core, the testkit, forms, CDI, REST, the browser with its modules, the server render and JavaFX. Android and iOS are experimental rows **[E]**, published when their phases pass |
| Q-UI6 | The Android build (14.2) | (a) sbt builds the Scala, a minimal Gradle project packages. (b) Mill for the Android part. (c) An sbt plugin of this project | The proof of concept with (a) and with (b) as a second arm; the decision after its report |
| Q-UI7 | What iOS needs that the owner's machine does not have (15.1) | (a) A hosted macOS runner for S4, simulator only; it needs a remote repository and the owner's word for every push. (b) A Mac at hand, which a device and daily work need. (c) iOS waits until one of the two exists | (a) for the proof of concept. A Mac and an Apple developer account only if S4 passes and iOS is to become a row |
| Q-UI8 | The family on Scala Native, for iOS (15.5) | (a) Accept the gap for a first row: components, holders, view models and CDI. (b) Close it in the siblings: Property publishes its rows, Validation and the mapper add theirs, the JAX-RS client gets an engine. (c) Another way to iOS (15.8) | Decide after S4 has measured the gap. The direction is (b), in the order Property, Validation, the mapper, the client; (a) is what an iOS row has until then |
| Q-UI9 | Wrappers for Android and UIKit (8.3) | (a) Written by hand, a set that grows with samples and applications, with `configure` and `native(…)` for the rest. (b) Generated from the SDKs | (a) for 1.0. scala-jfx wrote its controls by hand in 5,000 lines. A generator is worth judging once the hand-written set has fixed the shape |
| Q-UI10 | Names inside a block (D10) | (a) Each platform's own names. (b) A common vocabulary on top for the commonest (`enabled`, `text`, `visible`, `onClick`) | (a). Aliases can be added later without breaking a source; a common vocabulary cannot be taken back |
| Q-UI11 | Platform baselines (5.4) | JavaFX: compiled against 25 LTS, tested on 25 and 26. Android: `minSdk` 26. iOS: a current deployment target, arm64 only. Browsers and Node.js: as 2.0 | As listed; Android's and iOS's are confirmed by S3 and S4 |
| Q-UI12 | B-U5's keystroke (17.2), which UI4 measured at 10 to 12 times 1.1.7's script time, 3 to 4 times with layout; the cause is Validation's live validation (XR-UI8), and with XR-UI8 it is 2.3 to 2.8 times, 1.4 to 1.9 with layout (`docs/ui4/report.md`, section 5) | (a) Keep 2.0's 1.25 for the keystroke: Validation also needs to check one property about as fast as 1.1.7's two hand-written validators, beyond XR-UI8, and UI4's exit waits for that. (b) Keep 1.25 for the mount; for the keystroke, after XR-UI8, at most 3 times 1.1.7's, script and with layout, in Chromium and Firefox, as the ratio of the medians of runs alternating in one session. (c) An absolute ceiling instead: a keystroke of the 50-field form within 0.2 ms with layout in both browsers | (b). The DOM work per keystroke is the same as 1.1.7's and the UI's own script is about as fast as all of 1.1.7's; what remains is a general validation engine with paths, violations and messages against two hand-written checks, and 60 µs is below half a percent of a frame. (a) asks Validation for a second fast path that only this benchmark needs. **Decided: (b)** **[D]** (E-UI4) |

### 21.4 Requirements on sibling projects

Recorded here and not carried into the siblings' repositories by this document. 2.0's XR-U1 to XR-U5 stand as they are (2.0, 18.4).

| Id | To | Requirement | Until it is met |
|---|---|---|---|
| XR-UI1 | Property | Published Scala Native artifacts of the core, which today link and run unpublished (Q-P14, Q-P57 **[D]**) | The core's Scala Native row builds against a local snapshot and cannot be published |
| XR-UI2 | CDI | A way to run asynchronous observers where there are no virtual threads: an executor that the application or a platform module supplies | An Android application fires no asynchronous event |
| XR-UI3 | JAX-RS | Client engines for Android, on the platform's HTTP stack, and for Scala Native, beside the engines on `fetch` and on the JDK's client | No `scala-ee-ui-rest` on Android and iOS; an application calls its server with the platform's own client and writes the results to holders |
| XR-UI4 | Validation, JSON mapper | Scala Native rows, if Q-UI8 is answered with (b) | No forms, validation or JSON on iOS |
| XR-UI5 | Property | A way for a test to read how many listeners a holder has; optional | The suite checks that a write causes nothing (18.2); the JVM platforms check reachability |
| XR-UI6 | CDI | Two notes in the README, where it explains `Contexts.propagating` and `Contexts.snapshot`: that `propagating` captures the contexts of the task that completes a future, so a `Future`'s callbacks get the completer's request and not the registrant's; and that a request activated on Scala.js stays bound after the turn unless the turn runs inside an empty snapshot (Scala EE Servlet's S0, A-S5). Optional, and a name for that empty snapshot would help (S0 calls it "the one device the API lacks a name for") | The framework does it right in its render (12.3); an application that carries a request on its own can repeat the controls of E-UI8 |
| XR-UI7 | Validation | A public interpolation of a message template with its parameters for a locale, beside `Violations.render`; optional | A server's violation with a template is rendered through a `Violation` made for it, with no constraint (UI4, `FormSupport.render`) |
| XR-UI8 | Validation | Live validation whose cost per change does not grow with the form: `LiveValidation` publishes only the fields a change touches and keeps `violations` and `isValid` without gathering every violation; and whole numbers printed as their digits on Scala.js, where `Int`s now take the `Float` path and an approximate one prints differently from the JVM (`docs/ui4/xr-ui8.md`) | **Met** on 2026-12-07: applied in Validation on the owner's word (its `e85ce7a`, draft 0.16) and published locally; B-U5 is met with it. Before, a keystroke cost 10 to 12 times 1.1.7's and `@Size(max = 2147483520)` read "2147483500" in the browser |
| XR-UI9 | CDI | Its sbt plug-in adds `scala-ee-cdi-runtime` in `Runtime`, which a JVM application runs with; Scala.js links `Compile`'s class path, so a Scala.js application without it finds no `CDIProvider`. For a Scala.js or Scala Native application the runtime belongs in `Compile` (CDI's own programs on those platforms depend on the runtime's project and never meet it). Found in UI5 (F2) | **Met** by CDI on 2026-12-07 (its `dbe2a6e`, E-C59, published locally): the plug-in adds the runtime in `Compile` on Scala.js and Scala Native; `browser-tests` no longer moves it, and its Playwright suite passes in Chromium, Firefox and WebKit |
| XR-UI10 | Reflection | Its generator reads a Scala.js module that calls `js.JSON.stringify`, whose parameter is a Scala.js pseudo-union pickled by Scala 2; the TASTy inspector refused it with R111 (found in UI8, `docs/ui8/evidence/xr-ui10/`) | **Met** on 2026-12-07 in Reflection (its `0f3c37d`, ADR-030), 1.0.1-SNAPSHOT; the site and the sample need it, so the release needs it (`docs/release.md`) |
| XR-UI11 | JSON mapper | An input rule that reads an object with an unknown or missing type key as its declared concrete class, as 1.1.7's mapper did; the application's service root depends on it (UI8, F2) | **Met** on 2026-12-07 on the owner's word: `InputRules.unknownType` with `UnknownType.Declared` (its `926e8fe`, draft 0.13), published locally; the application's pilot passes with it |

2.0's XR-U1 is made concrete by U0 (F15): `CdiPlatforms.isPlatformOwn` leaves out every artifact of `org.scala-js`, so the validator lacks `scalajs-dom` and the Scala.js library and stops with an uncaught `NoClassDefFoundError` when a bean names a DOM type. Keeping both on its class path is enough (6 beans, 0 errors in the experiment); a class that cannot be loaded should become a diagnostic naming its bean.

---

## 22. Roadmap

### 22.1 Phases

Each phase starts on the owner's word and ends with a report in `docs/ui<n>/report.md`, as the siblings do. The order follows the request: the browser's slice and the integration of scala-jfx first, Android and iOS secured early by proofs of concept (E-UI0, 15). All **[P]**.

| Phase | Content | Exit |
|---|---|---|
| **UI0** Measurements and spikes | U0 as decided (2.0, 19.1). Four spikes, each throwaway code in `spikes/` with a report: **S1** the cursor taken out of a copy of 1.1.7's core, run against its suites and the hydration tests of the Playwright suite (A-UI1, A-UI3, A-UI4); **S2** scala-jfx's kernel extracted, on Property, built for three platforms on a headless host (A-UI2, A-UI5; first numbers for B-UI1); **S3** the Android proof of concept (14.6); **S4** the iOS proof of concept (15.7) | U0's numbers are before the owner (Q-U11). S1 and S2 say whether Q-UI1 and Q-UI3 hold as recommended. S3 and S4 say what Android and iOS need, as work or as requirements on siblings; they may end later than the others without holding up UI1 |
| **UI1** Core | `scala-ee-ui-core` and `scala-ee-ui-testkit`: the kernel, the statements, `Context`, `TextValue` and i18n, the environment and the dispatcher; the headless backend; the scenarios of 18.2. The sample application's shared module | Tier 0 passes with the same logs on the JVM, Node.js and Scala Native; B-UI1, B-UI2; the scans |
| **UI2** Browser | First the slice: the sample's page and one page of the demo with control flow and asynchronous content, rendered on the server, hydrated and updated, on the core. Then the breadth: every element and DSL of 1.x's core, the DOM, string and hydrating hosts, the document head, the request; router, viewport, controls and WebAuthn; the forms kept compiling on their old binding (2.0, 19.2). This is 2.0's U1 | Tier 1 for the three browser backends; the ported suites and the Playwright suite; B-UI3, B-UI4 |
| **UI3** JavaFX | scala-jfx's sources on the core (19.2): `scala-ee-ui-javafx`, `-javafx-controls`, with `richtext` and `terminal`; JCommander as the pilot. Can run beside UI2 | Tier 1; scala-jfx's suites; JCommander's suites and its native image; B-UI6 |
| **UI4** Forms and validation | The neutral `scala-ee-ui-forms`; the browser's form controls on it; validation. This is 2.0's U2 and U3 | As 2.0: the forms' suites, a misspelt field does not compile, `ui.forms.validators` and `scala-reflect` are gone, B-U5 |
| **UI5** CDI and REST | The neutral `scala-ee-ui-cdi` and `scala-ee-ui-rest`. This is 2.0's U4 and U5, and it needs the JAX-RS client (XR-U5) | As 2.0: a page whose services are beans, rendered on the server and hydrated; the data pages call through the client |
| **UI6** Android | After S3 and the owner's word: `scala-ee-ui-android`, `-android-x`, the sample's Android view | Tier 1 on an emulator; the rotation test; the release build; B-UI7, B-UI8 |
| **UI7** iOS | After S4 and the answer to Q-UI8: `scala-ee-ui-ios`, the sample's iOS view | Tier 1 in the simulator; B-UI8, B-UI9; a device, if one is available |
| **UI8** Around it, and the release | The rule set and the guides (19.1); the editor's return through ember; the documentation site with the landing page; one feature of the application as the pilot. This is 2.0's U6 and U7. Then 1.0 | The pilot's diff; G1 to G10; the publication after the family's, signed and uploaded by the owner |
| **UI9** Charts, first stage | On the owner's word of 2027-01-01, after 2.0: SVG's elements; the numbers of a chart; a chart of lines, bars or both; the same live in Scala EE Remote; its guide. Later stages (other kinds of charts, a picture of nodes and edges) each wait for his word | `docs/ui9/plan.md`'s checks; B-UI11 to B-UI16; the publication, by the owner |

### 22.2 Order, and where 2.0's phases went

```text
UI0 ──► UI1 ──┬──► UI2 browser ──► UI4 forms ──► UI5 CDI, REST ──┬──► UI8
 │            ├──► UI3 JavaFX ───────────────────────────────────┤
 │            ├──► UI6 Android   (needs S3)                      ┆   experimental rows,
 └─ S3, S4 ───┴──► UI7 iOS       (needs S4 and Q-UI8)            ┆   not part of 1.0
```

| 2.0 | Here |
|---|---|
| U0 Measurements | UI0, unchanged, with S1 to S4 beside it |
| U1 Core | UI1 for what becomes neutral, UI2 for the rest |
| U2 Forms, U3 Validation | UI4 |
| U4 CDI, U5 REST | UI5 |
| U6 Around it, U7 Release | UI8 |

UI6 and UI7 need the core and their own proofs of concept and nothing else of this plan, so they can run beside the browser track or after 1.0, as the owner chooses. How the build stays green between the phases of the browser track is 2.0's (2.0, 19.2).

### 22.3 Milestones

| | Milestone | Reached when |
|---|---|---|
| MS1 | The design is proven where it is new | The reports of S1 and S2. **Reached** on 2026-12-07 (E-UI5, E-UI6) |
| MS2 | Android and iOS are known quantities | The reports of S3 and S4 |
| MS3 | One kernel | UI1: one log on three platforms |
| MS4 | The browser's slice | The first half of UI2: a page rendered on the server and hydrated through the common kernel, with the markup of 1.1.7 |
| MS5 | The browser is whole | UI2: every ported suite passes |
| MS6 | The desktop is on the core | UI3: JCommander runs as a native image. **Reached** on 2026-12-07 in the pilot (E-UI11) |
| MS7 | An application can be assembled | UI4 and UI5. UI4's half, forms with validation on the neutral module, on 2026-12-07 (E-UI12); **reached** with UI5 on 2026-12-07 (E-UI13) |
| MS8 | Scala EE UI 1.0 | UI8. Built, checked and prepared on 2026-12-07 (E-UI14); **reached** when the owner publishes it with the family |
| MS9, MS10 | The Android row, the iOS row | UI6, UI7 |

### 22.4 The sample application

One small application accompanies the phases and is the evidence for G7: the task board of 8.4, with one shared module (the model, the view model, a validated form, a REST interface) and one view module per platform. The shared module is written in UI1 and is not changed afterwards for the sake of a platform; a change that a platform forces on it is a finding of that phase's report.

UI1 wrote it in `sample/shared` **[V]** (E-UI9): `Task`, `TaskForm` with Validation's constraints, `TaskBoard`, the `@RestClient` trait `TaskApi` with `TaskData`, and `TaskSync`, which applies the server's answers on the executor of the UI thread. A scan shows that it names no type of Scala EE UI. `sample/check` renders it on the headless backend through a view in the shape of 8.4's, validates the form live and as a server would, makes the trait's proxy with JAX-RS's client and runs the synchronisation against an in-memory server, with the same log on the JVM and Node.js. Validation, JAX-RS and the mapper have no Scala Native rows, so neither has the sample.

Since 1.1 `TaskApi` is one trait for both sides (A-U6, 11.4; E-UI16): `@Path` without `@RestClient`, its methods without `Future`, as the owner's one JAX-RS API has it. `sample/server` implements it in `MemoryTaskApi` as a resource class does and puts it on JAX-RS's test kit (`TaskServer`), whose client sends in the same process; `TaskSync` calls it through `DeferredCalls[TaskApi]`, and the check and the JavaFX suite run the synchronisation through `TaskServer`. The web page sends each call through `Calls`, so that it belongs to the page, `Calls.call(tasks)(_.list())(sync.loaded)`, and takes the board's side of each call from `TaskSync`; its producer gives `DeferredCalls[TaskApi]`. The producer (`TaskBeans` in `sample/web`) is the sample's own and not JAX-RS's client module (11.4), because it registers the render's `RenderRequestFilter` on its client, a filter that holds the request-scoped `RenderRequest`. With the module, an application registers the same filter from a `ClientCustomizer` bean that injects `RenderRequest` and reads it through the bean's client proxy in the caller's turn, and names its server's base address in a `ClientTargets` bean **[P]** (not built). The shared module changed for the owner's one API, not for a platform.

### 22.5 What the next step is

1. The owner answered Q-UI1 to Q-UI11 (E-UI4) and asked the same night to drive this project forward first, without waiting for 2026-12-08. UI0 started at once. **S2** and **S1** have passed (`docs/ui0/s2-report.md`, `docs/ui0/s1-report.md`), and their findings F1 to F12 are in this draft.
2. **U0's measurements** are complete. The first part (`docs/ui0/u0-report.md`, E-UI7) has the baselines on 1.1.7: the bundle (B-U1a), mount, lists and the server render (B-U2a to B-U2c), the markup of all 63 prerendered pages (B-U3), the form (B-U5), the time of hydration, and 1.1.7 on Scala 3.9 (A-U10 holds). The second part (`docs/ui0/u0-report-part-two.md`, E-UI8) has the family's side: A-U1, A-U2, A-U4 and A-U5 hold, A-U6 does not (F15); B-U1b is 238.5 KiB gzip with Validation and the mapper, 160.7 KiB with Validation alone against 141.4 KiB for the same page on 1.1.7; B-U4 is 162.9 KiB and a first start of 18 to 21 ms. The programs are throwaway code in this repository (`u0/`); scalajs-ui is only read. The owner set the ceiling of B-U1b the same night: **at most twice U0's number, 477 KiB gzip** (Q-U11 **[D]**, E-UI4). With it UI0's exit for U0 is reached.
3. **UI1 is done** (`docs/ui1/report.md`, E-UI9), on the owner's word to drive the project forward, passed on by the coordinator: the core and the test kit, Tier 0 with 157 checks and one log of 1,072 lines on the JVM, Node.js and Scala Native, B-UI1 met on the JVM (0.92), B-UI2 exact, the scans, and the sample's shared module with its check. Its findings F20 to F29 are in this draft (6.7, 6.8, 8.4, 17.2). Nothing is committed: the repository and its commits are the owner's.
4. Next, each on the owner's word: **UI2** (the browser's slice: the sample's page and a page of the demo on the core, rendered on the server, hydrated, updated) and **UI3** (scala-jfx's sources on the core, with JCommander as pilot), which can run side by side (22.2). UI2 copies scalajs-ui's sources into this repository, as Q-UI2 decided; scalajs-ui's repository is only read and stays for 1.1.x.
   **UI2 is done** (`docs/ui2/report.md`, E-UI10) and **UI3 is done** (`docs/ui3/report.md`, E-UI11): scala-jfx's sources on the core, JCommander's pilot on two copies of its working tree (its checkout is only read), Tier 1 on JavaFX, scala-jfx's suites, JCommander's suites and native image, B-UI6. JCommander itself moves when its owner says so; `pilot/jcommander.patch` is the change. Next is **UI4**, the neutral forms.
   **UI4 is done** (`docs/ui4/report.md`, E-UI12): `scala-ee-ui-forms` on the JVM and Scala.js, the browser's forms rebuilt on it with typed selectors, converters, checks, live validation and server violations; `ui.forms.validators` and scala-reflect are gone; the suites pass, in Firefox too. B-U5 is met: 79 % of a keystroke was Validation's `LiveValidation.publish`; XR-UI8 (`docs/ui4/xr-ui8.md`) was applied in Validation on the owner's word, and a keystroke now costs 1.8 to 2.5 times 1.1.7's against the ceiling of 3 he set (Q-UI12 (b) **[D]**). Next is **UI5**, CDI and REST, with the JAX-RS proxy client for the forms' server calls.
   **UI5 is done** (`docs/ui5/report.md`, E-UI13): `scala-ee-ui-cdi` and `scala-ee-ui-rest` on the JVM and Scala.js; the sample's data page, whose services are beans, rendered on Node.js per request with the user's cookie through the JAX-RS proxy, hydrated without a structural change, calling through the proxy in the browser; MS7 is reached. One requirement on CDI is new (XR-UI9). Next, each on the owner's word: **UI8** for the browser track, and **UI6** and **UI7** after S3 and S4.
   **UI8 is done** up to the publication (`docs/ui8/report.md`, E-UI14): the rule set and its fixtures, the documentation site with the landing page, the guides, the sample's JavaFX view, ember and the application's pilot as patches on copies, G1 to G10, B-U1b on the product, and 1.0 prepared as the family's members are (`docs/release.md`). XR-UI10 and XR-UI11 are met. Two things are the owner's: the repository's line endings (F13) and WebKit for Playwright. Next: the family's publication, by the owner; then **UI6** and **UI7** after S3 and S4.
5. S3 needs the Android SDK on a machine or a runner. S4 needs a hosted macOS runner (Q-UI7 **[D]**), and with it a remote repository and the owner's word for every push.
6. This document changes no file of a sibling. Recording Q-UI1's answer in 2.0's document is a step of UI0, in scalajs-ui's repository and on the owner's word.

---

## Appendix A — Evidence

The throwaway code and the raw logs behind the finished phases, `spikes/`, `pilot/`, `bench/` and most of `u0/results/`, are no longer in
the repository. They are in its history up to [`9d70100`](https://github.com/anjunar/scala-ee-ui/tree/9d70100662065bb44668c3de2ede5b84a28c1fcf); the reports stay.

| Id | Kind | What | Where |
|---|---|---|---|
| E-UI0 | rec | The owner's request of 2026-12-07 in short, his correction in his words, the coordinator's brief, and this project's reading | `docs/evidence/E-UI0-owner-request.md` |
| E-UI1 | src, doc, web | The survey of 2026-12-07: scalajs-ui 1.1.7 and its architecture 2.0, scala-jfx, JCommander, the family's members, the toolchains for Android and iOS | `docs/MATERIAL.md` |
| E-UI2 | src | Readings for this draft, the same day: in scalajs-ui `Cursor`, `HydratingCursor`, `Runtime`, `DslLayer`, `FetchComponent`, the demo's `App` and `Main`, and counts of the lines and files that name the cursor; in JCommander `ComponentBridge` and the count of its conversions; in Property the public types of the core, `Changes.scala`, the guide's sections 6 to 8 and 11, the architecture's 24.5; in CDI the JVM variant of `Platform` | the sources at the revisions of Appendix B |
| E-UI3 | web | Scala Native 0.5.13's release notes and the pull request that added the iOS targets; Mill's page on Android applications in Scala; searches without a usable result for a maintained Objective-C binding, a current sbt plugin for Android and the state of Gluon's Substrate | Mat. 8, with the addresses |
| E-UI4 | rec | The owner's decisions of 2026-12-07 in his words: Q-UI1 to Q-UI11 as recommended; his question whether scalajs-ui and scala-jfx are reimplemented; his order to drive this project forward first; after U0, the ceiling of B-U1b (2.0's Q-U11); with this project's reading | `docs/evidence/E-UI4-owner-decisions.md` |
| E-UI5 | exp | Spike S2: scala-jfx's kernel ported onto Property and built for the JVM, Scala.js and Scala Native; one golden log of native operations on all three; first numbers for B-UI1 against scala-jfx's kernel; findings F1 to F7 | `docs/ui0/s2-report.md`; code in `spikes/s2-kernel` and `spikes/s2-baseline` |
| E-UI6 | exp | Spike S1: a copy of scalajs-ui 1.1.7's core with the cursor removed from every signature; its 24 suites and the Playwright tests of its browser application in Chromium and Firefox; a corpus of 47 markup states compiled against both cores; first numbers for A-UI4 on Node.js; findings F8 to F12 | `docs/ui0/s1-report.md`; code in `spikes/s1-cursor` |
| E-UI7 | exp | U0, first part: the baselines of scalajs-ui 2.0's section 16 on 1.1.7 (bundle with and without the forms page, mount, lists, form, server render, hydration, markup of 63 pages) in Chromium, Firefox and Node.js; 1.1.7 and scala-reflect 1.1.5 on Scala 3.9.0; findings F13 and F14 | `docs/ui0/u0-report.md`; code and logs in `u0/` |
| E-UI8 | exp | U0, second part: a Scala.js-only build of plain projects over the family's artifacts with S2's kernel; nine pages (counter and list, Reflection, resolver, forms with typed selectors, Validation, the mapper, the container with one and ten beans) checked in Chromium and Firefox and measured, and the same form page on 1.1.7; seven misuses of selectors; `cdiValidate` over Scala.js-only libraries; 2 and 40 interleaved server renders with request-scoped beans against three controls; findings F15 to F19 | `docs/ui0/u0-report-part-two.md`; code in `u0/family` and `u0/bench/pages-117`, logs in `u0/results/family` |
| E-UI9 | exp | Phase UI1: `scala-ee-ui-core` and `scala-ee-ui-testkit` as product code; Tier 0 (39 scenarios, 157 checks) with one golden log on the JVM, Node.js and Scala Native; B-UI1 against scala-jfx's kernel rerun the same day, and the first UI1 numbers on Node.js and Scala Native; B-UI2's nine counts; the class-file scans; the sample's shared module and its check on the JVM and Node.js; findings F20 to F29 | `docs/ui1/report.md`, `docs/ui1/b-ui1-runs.txt`; code in `core/`, `testkit/`, `conformance/` (golden file `conformance/golden/tier0.log`), `sample/` |
| E-UI10 | exp | Phase UI2: `scala-ee-ui-browser`, `-ssr`, `-browser-testkit` and 1.1.7's router, viewport, controls, WebAuthn and forms on the core; Tier 1 (99 checks) on the string, DOM and hydrating backends in Chromium and Firefox; B-UI3 (47 of 49 states identical, 2 intended); B-UI4 in Chromium and Firefox; the ported suites (406 tests in 65 suites); the Playwright suite (76 runs); decisions D1 to D11 | `docs/ui2/report.md`, `docs/ui2/plan.md`; code in `browser*/`, `ssr/`, `markup/`, `sample/web/`, `npm/browser-tests/` |
| E-UI11 | exp | Phase UI3: `scala-ee-ui-javafx`, `-javafx-controls`, `-javafx-richtext` and `-javafx-terminal`, scala-jfx's sources on the core; Tier 1 on JavaFX (114 checks); scala-jfx's 73 tests and two new ones; JCommander's pilot on two copies of its working tree, with its suites (127 tests), `cdiValidate` and its native image on both; B-UI6 in two runs against scala-jfx on the P-cores; decisions D1 to D14, findings F1 to F5 | `docs/ui3/report.md`, `docs/ui3/plan.md`; code in `javafx*/`, `bench/`, `spikes/b-ui6-baseline`, `pilot/` |
| E-UI12 | exp | Phase UI4: `scala-ee-ui-forms` on the JVM and Scala.js, with its suites on the headless backend; `scala-ee-ui-browser-forms` rebuilt on it (48 tests in 8 suites); a misspelt typed field that does not compile; the Playwright suite in Chromium and Firefox; B-U5 against 1.1.7 in Chromium and Firefox, alternating on the P-cores, and with two patched copies of `LiveValidation` to measure XR-UI8; B-U5 again after XR-UI8, met; decisions D1 to D16, findings F1 to F7 | `docs/ui4/report.md`, `docs/ui4/plan.md`, `docs/ui4/xr-ui8.md`; code in `forms/`, `browser-forms/`, `browser-bench/` |
| E-UI13 | exp | Phase UI5: `scala-ee-ui-cdi` and `scala-ee-ui-rest` on the JVM and Scala.js with their suites (42 interleaved renders with request-scoped beans on Node.js; an engine of the client's SPI that answers later); the sample's data page rendered on Node.js per request through the JAX-RS proxy, hydrated and updated in Chromium and Firefox, four interleaved users; `cdiValidate` over the application; decisions D1 to D9, findings F1 to F5 | `docs/ui5/report.md`, `docs/ui5/plan.md`; code in `cdi/`, `rest/`, `sample/web/`, `browser-tests/`, `npm/browser-tests/` |
| E-UI14 | exp | Phase UI8: the rule set `ScalaEeUi` with 9 fixture cases; 1.1.7's demo through the rules into the documentation site, the by-hand rest counted, every route rendered on Node.js and hydrated in Chromium and Firefox (273 runs), 1.1.7's markup where nothing changes; the landing page in Scala; the guides; the sample's JavaFX view; ember (1,426 tests, 626 browser runs) and the application's pilot feature on copies; JCommander retested; G1 to G10; B-U1b on the product; 1.0 prepared and published locally; decisions D1 to D7, findings F1 to F15, R1 to R4 | `docs/ui8/report.md`, `docs/ui8/plan.md`, `docs/ui8/pilot-notes.md`, `docs/ui8/status.md`; code in `rules/`, `site/`, `docs/guide/`, `sample/javafx/`, `browser-bench/pages/`; the pilots' patches in `pilot/` |
| E-UI15 | exp | The API check of 1.0: its 31 checks pass with the commit `37748ff` as baseline 1.0.0 (the wiring, not a release); in an export without `MessageCatalog.keys` (core) and `RequestContext.isDesktop` (browser) MiMa and TASTy-MiMa fail on the JVM and on Scala.js, each naming the method | `docs/evidence/E-UI15-compatibility.md` |
| E-UI16 | exp | 1.1, the stack plan's A-U6: `Calls` and `Latest` with deferred calls of a service's trait (JAX-RS 1.1.0-SNAPSHOT), their suite on the JVM and Node.js; the sample's `TaskApi` as one trait for both sides, `sample/server` on JAX-RS's test kit, the check on the JVM and Node.js, the JavaFX suite, the web page linked and rendered; the API check against 1.0.0 | `docs/evidence/E-UI16-deferred-calls.md` |
| E-UI17 | exp | 1.1, the stack plan's A-U2: a UI bundle (UI 1.0.0 and 1.1.0-SNAPSHOT, `fastLinkJS`) in Javet 6.0.4 with the Anjunar stack's host script, eight users at once in six scenarios (`IdeaProjects/_stack/lab/ssr-in-javet`): on 1.0.0 a value shared by the renders carries the first page's cookie into seven others; on 1.1 every page is its own; `AsyncContextSpec` on Node.js; the choice of where a page's headers are set | `docs/evidence/E-UI17-ssr-in-javet.md` |
| E-UI18 | port | 1.1, the stack plan's A-U4: scalajs-ember 2.0 on UI 1.0.0 (branch `2.0`, `9d1e627`), suites and 939 browser tests; the stack's ten editor-using and dependent feature frontends ported in `pilot/anjunar-stack`, 130 tests; five gaps of the rule closed; four findings (npm CSS, `private[pkg]` and `@reflect`, the whole document instead of what changed, the snapshot dependency) | `docs/evidence/E-UI18-ember-and-stack-editor.md` |
| E-UI19 | review, build | 1.1 (and 1.0.1), the family's security review of 2026-12-12, UI-1 and UI-2: `ssrJS`'s suite with `ChecksSpec` and the head's cases (115 tests), `markupCheck` (46 of 49 states as 1.1.7's, 3 differ on purpose, `document|async` new), `tier1Check` (99 checks), the Playwright suite on Chromium, Firefox and WebKit (123), the API check | `ssr/src/test/`, `build.sbt` (`markupDeviations`) |
| E-UI20 | exp | 1.2, the browser's modules on the JVM: 405 tests of the ported suites there, 8 left out as they imitate the browser's events, and the same suites on Node.js; `markupCheck` and `tier1Check` with the same output on both; 200 pages at once equal to those rendered alone; ember's editor (258 tests); the blog's 21 public pages byte for byte those of Node.js on the JVM and in a native image, hydrated in Chrome without a further call; the API check against 1.0.0, 1.1.0 and 1.1.1 (31 checks) | `docs/evidence/E-UI20-jvm-rendering.md` |
| E-UI21 | exp | 1.2, pages as a contract: 26 tests on Node.js and the JVM, 30 pieces of code that must not compile; a build that compiles only what a change concerns, with the table at the call of `routes` (stale) and beside the contract (right); the blog's 18 pages and all its links on a contract, 28 addresses byte for byte as before, the editorial pages in Chrome; a page removed there is a compile error at each of its seven links; the API check against 1.0.0, 1.1.0 and 1.1.1 | `docs/evidence/E-UI21-page-contracts.md` |
| E-UI22 | exp | 1.2, a page's answers travel with it: 8 tests on Node.js and 7 on the JVM; the template's application in Chrome, a list and a form without one GET when they are opened, the form usable a round trip earlier; the API check against 1.0.0, 1.1.0 and 1.1.1 | `docs/evidence/E-UI22-page-answers.md` |
| E-UI23 | exp | 1.2, a page on a server, recorded and played: 27 tests on the JVM, 25 of them on Node.js too, among them 7,200 batches of trees that change at random and 2,400 pages on 16 threads; the 48 states of `markupCheck` and Tier 1's 99 checks over recorder and player, in three browsers as on string nodes; the player's size | `docs/evidence/E-UI23-recording-and-playing.md` |
| E-UI24 | exp | 1.2, declared listeners, neutral events and fields: 14 tests of the rules and 16 of a page on a server on the JVM and Node.js, the seven suites of the forms on the remote backend (41), one page with every kind of field in the browser and behind a wire, in three browsers (51 runs); every check of the browser module as before; the player at 18.8 KB | `docs/evidence/E-UI24-events-and-fields.md` |
| E-UI25 | exp | 1.2, a listener's pace and lock, and a page that goes on over another connection: 18 tests of the rules on Node.js and 17 on the JVM, new ones of `LivePage` with a connection that breaks; 28 checks in the browser, in three browsers (84 runs), 7 of them over a wire that is slow or cut; the player at 24.5 KB | `docs/evidence/E-UI25-time-and-connections.md` |
| E-UI26 | exp | 1.2, what is around a page on a server: the browser's history, scrolling and head over the wire, `Route.lasting` and `Router.back`; 15 tests of a page's navigation and 4 of the lasting route on the JVM and Node.js, 2 of the way back on Node.js and one in three browsers; the whole way in `scala-ee-remote` (E-R4) | `docs/evidence/E-UI26-navigation.md` |
| E-UI27 | exp | 1.2, what a page remembers for the one that follows it, and a display that hands over to the next: 19 tests on the JVM and Node.js, 6 of them on the remote backend too, and 11 of the whole way in `scala-ee-remote` in three browsers (E-R5); every other check as before | `docs/evidence/E-UI27-what-a-page-remembers.md` |
| E-UI28 | exp | 1.2, senses, commands and behaviours: 37 tests of tables, lists, windows and editors of a page on a server on the JVM and Node.js, 3 of the controls in the browser, in three browsers; the whole way in `scala-ee-remote` with 100 ms there and back (E-R6); the memory of a page with a table, before and after; two errors of the controls in the browser found and fixed | `docs/evidence/E-UI28-senses-commands-behaviours.md` |
| E-UI29 | exp | 1.2, islands: 10 tests of a page on a server with islands on the JVM and Node.js, 22 checks in the browser, in three browsers (66 runs), in the page's own program, after a server render and over a wire; the whole way in `scala-ee-remote`, with Ember's document editor as the first island (E-R7) | `docs/evidence/E-UI29-islands.md` |

| E-UI30 | exp | 1.2, a page in a test, and what a page on a server guards against: 8 tests of `Screen` on the JVM and Node.js, 13 of the test kit in `scala-ee-remote` on top of it (E-R8); the review's findings here, each with its test; a style under `style-src 'self'` in three browsers | `docs/evidence/E-UI30-tests-and-guards.md` |

| E-UI31 | exp | 2.1, SVG's elements and charts: 251 texts of numbers and times worked out apart from the code, equal on the JVM and Node.js; 28 tests of the chart on the JVM and Node.js, one golden markup for both; 72 checks in three browsers of the chart and of SVG, hydration among them; a chart on a server in `scala-ee-remote`, in three browsers; B-UI11 to B-UI16 | `docs/evidence/E-UI31-charts.md` |

E-UI0 to E-UI4 are no experiments; E-UI5 to E-UI16 and E-UI20 to E-UI31 are, and each report (for E-UI15, E-UI16 and E-UI20 to E-UI31 its file) says how to repeat it. Evidence of siblings cited in this document: E-P11, E-P39 (Property); E-U3 (scalajs-ui 2.0).

## Appendix B — Sources

| Source | Revision | Used for |
|---|---|---|
| `scalajs-ui` | 1.1.7, `bd67654` | sections 2, 7, 12, 19 |
| scalajs-ui 2.0, `architecture/2.0/` | draft 0.3 of 2026-12-06, not committed | the browser track; sections 9, 11, 17, 19, 21, 22 |
| `scala-jfx` | 0.1.0-SNAPSHOT, no repository; `ARCHITECTURE.md` and sources as on disk on 2026-12-07 | sections 6, 8, 10, 13 |
| `jcommander` | `e9c8bdb` with uncommitted changes, as on disk on 2026-12-07 | sections 13, 19 |
| Scala EE Property | `a689a08`; architecture draft 0.19, `docs/guide.md` | sections 6, 9, 13 |
| Scala EE Reflection | `29dfec8`, 1.0.0 | sections 11, 14 |
| Scala EE CDI | `f5012b4`; README | sections 11, 14, 15 |
| Scala EE Validation | `393c8d5` | section 11 |
| Scala EE JSON Mapper | `f1b425a` | section 11 |
| Scala EE JAX-RS | architecture draft 0.2; for UI1's sample its api, client and JSON mapper module, 1.0.0-SNAPSHOT from the local Ivy repository | sections 11, 14, 15, 22.4 |
| Scala Native | 0.5.13 of 2026-11-24, release notes; pull request 5278 | section 15 |
| Mill | its documentation of Android applications in Scala, as read on 2026-12-07 | section 14 |

## Appendix C — Change log

| Draft | Date | Change |
|---|---|---|
| 0.1 | 2026-12-07 | First draft |
| 0.2 | 2026-12-07 | The owner's decisions recorded (E-UI4): Q-UI1 to Q-UI11 as recommended, with their conditions; the markers of the decided statements from [P] and [Q-UIn] to [D]; ADR-UI02, -UI03 (conditionally), -UI12, -UI13 and -UI19 accepted. New at the head of section 19, after his question: what of scalajs-ui and scala-jfx is written anew, rebuilt, removed and carried over, counted per package. 22.5: UI0 starts at once, S2 first. 13.2: how collection changes cross between Property and JavaFX, on three paths. Milestones renamed MS1 to MS10, apart from the memory rules M1 to M4 |
| 0.3 | 2026-12-07 | The results of the spikes S2 and S1 (E-UI5, E-UI6). Both conditions of the owner's decisions are met: Q-UI1 holds, Q-UI3 is C, ADR-UI03 holds without condition, MS1 is reached. 6.1 follows S2: `createHostNode()` instead of `createHost()`, `own` returns the subscription, `pinnedChild` and `captureFocus` on `ChildHost`, `checkThreads` on `UiEnvironment`. 6.2: a detached root is a node or a slot (F2). 6.3: positions are derived from the children list (F8), and each component keeps its index as a hint (F1). 6.6: a root is handed over whole, `renderToString(root)` (F10). 6.7: rules for blocks and scope helpers (F4, F12), and the overload of `dynamic` (F3). 7.7: what S1 did and did not cover. The marker [V] now covers this project's experiments. Risks R-UI1 and R-UI10, assumptions A-UI1 to A-UI5 updated. 22.5: U0's measurements are next. Later the same day: U0's first part (E-UI7), the baselines on 1.1.7 in B-UI4 and 22.5 |
| 0.4 | 2026-12-07 | U0's second part, the family's side (E-UI8): A-U1, A-U2, A-U4 and A-U5 hold, A-U6 does not. 12.3: interleaved renders stay apart on two conditions, the render's execution context and the empty snapshot of its first turn (A-UI7 verified, F18). B-UI5 and R-UI11 carry U0's numbers: B-U1b 238.5 KiB gzip with Validation and the mapper, 160.7 KiB with Validation against 141.4 KiB for the same page on 1.1.7 (F16); B-U4 162.9 KiB and a first start of 18 to 21 ms (F17). 21.4: XR-U1 made concrete (F15), XR-UI6 new. 1 and 22.5: U0 is complete. Later the same night the owner set B-U1b at most twice U0's number, 477 KiB gzip (Q-U11, E-UI4); B-UI5 carries it |
| 0.5 | 2026-12-07 | Phase UI1 (E-UI9): the core and the test kit exist; Tier 0, B-UI1, B-UI2 and the scans are met; the sample's shared module is written. 6.6: `i18n` defaults to `I18nRuntime.Identity`, under which a message registers nothing; `run` and `executionContext` of the environment. 6.7: `setAll` delivers a small diff (F20, correcting F6); `dynamic` keeps both forms (F3 decided); two migration notes (F29). 6.8: a cell's content is one component (F23); `CellMount`. 6.9: `Context.require`. 8.4: the view model as the sample has it, with the validated form `TaskForm`, the count through `iterator` (F26), the views binding `board.draft.title`. 10.1: `UiThread`. 17.2: UI1's measurements (F21). 18.3: the probe as built. 22.4, 22.5: the sample written, UI1 done, UI2 and UI3 next |
| 0.6 | 2026-12-07 | Phase UI2 (E-UI10): the browser module, the server render and 1.1.7's router, viewport, controls, WebAuthn and forms on the core; Tier 1 on three backends, B-UI3, B-UI4, the ported suites and the Playwright suite. 5.1 takes D10 (hydration tested in a browser, the module suites on a test kit) and D11 (a remote list's contract); 6.7 closes the note on F29. (This row was missing in 0.6 and is added in 0.7.) |
| 0.7 | 2026-12-07 | Phase UI3 (E-UI11): scala-jfx on the core, JCommander's pilot, Tier 1 on JavaFX, B-UI6. 13.2: a bound selection survives a change of the items in `ListView` and `TableView` (D13, F1); a setter writes an observable string with one listener (D3, F5). 13.3: richtext and terminal live here as modules; JCommander's native image builds on the port. 17.2: UI3's measurements. 19.2: the pilot's first step was larger than said (F2); the kernel tests stayed in the module. 21.2: A-UI6 verified. 22.3: MS6 reached. 22.5: UI2 and UI3 done, UI4 next |
| 0.8 | 2026-12-07 | Phase UI4 (E-UI12): the neutral forms and the browser's forms on them. 5.1: the forms row, and the browser's forms without scala-reflect. 8.4: when a control shows its messages. 11.3: what UI4 built. 17.2: B-U5 measured, the mount met, the keystroke not. 21.3: Q-UI12 new, decided (b). 21.4: XR-UI7 and XR-UI8 new. 22.3: MS7's first half, open on B-U5. 22.5: UI4 built, UI5 next |
| 0.9 | 2026-12-07 | Q-UI12 decided (b) (E-UI4, section 5); XR-UI8 applied in Validation on the owner's word and met; B-U5 measured again and met (17.2, E-UI12); UI4 done (status, 22.3, 22.5) |
| 0.10 | 2026-12-07 | Phase UI5 (E-UI13): the neutral CDI and REST modules and the sample's data page. 5.1: the rows of `scala-ee-ui-cdi` and `scala-ee-ui-rest` as built. 11.2, 11.4: what UI5 built. 12.3: the render's scope is the framework's; `PendingWork`. 21.4: XR-UI9 new. 22.3: MS7 reached. 22.5: UI5 done, UI8 next |
| 0.11 | 2026-12-07 | Phase UI8 (E-UI14): the rule set, the documentation site, the guides, the sample's JavaFX view, the pilots; G1 to G10; 1.0 prepared. 17.2: B-U1b measured on the product, met. 21.4: XR-UI10 and XR-UI11 new, both met. 22.3: MS8 waits for the publication. 22.5: UI8 done |
| 0.12 | 2026-12-08 | 18: the API check of the family built, MiMa and TASTy-MiMa of the published libraries against `project/compatibility-baselines.txt` (`scripts/verify-compatibility.sh`, `project/TastyMima.scala` as in CDI and Validation); Reflection's generated code and `private[ui]` members not API, the generated TASTy files kept in the described JVM JARs; `docs/compatibility.md`, `docs/release.md` sections 2 to 5; a positive and a negative run (E-UI15) |
| 0.13 | 2026-12-08 | 1.1 on `master`, the stack plan's A-U6 (E-UI16): 5.1, 11.4: `Calls.call`, `Calls.callTry` and `Latest` take a deferred call of a service's trait, JAX-RS 1.1's; the build reads JAX-RS and the mapper at 1.1.0-SNAPSHOT. 22.4: `TaskApi` one trait for both sides, `sample/server`. 11.4: the lost name `@RestClient` restored |
| 0.14 | 2026-12-08 | The stack plan's A-U5, documents only (the audit's 6.8 found three passages stale). 11.4: `FormSession`'s whole document is the design since the owner's form of a save (A-RS11), not a stopgap until the mapper's J6; JAX-RS's client module exists since its 1.0; a form on a contract (the model object as the path's entity and the body, the answer merged, violations as in `FormSession`, D4's two rules; a `submit` that takes a deferred call proposed). 11.2, 12.3: `RenderScopes`' empty snapshot is CDI 1.1's `Contexts.unbound`, F18's condition goes with the move to CDI 1.1. 22.4: why the sample produces its own `DeferredCalls[TaskApi]` and how the client module would do it. The scaladoc of `FormSession` and `RenderScopes` says the same |
| 0.15 | 2026-12-08 | 1.1 on `master`, the stack plan's A-U2 (E-UI17): status; 12.3, a third condition of interleaved renders on Node.js, each task in the async context of its render's first turn, met by `renderToStringAsync` since 1.1 (`6a7efea`); 12.6, new: who hosts the server render, the run in Javet as the stack hosts it, and where the headers of a page's calls are set (the host's `fetch`, the public origin into the bundle; proposed); Appendix A E-UI17 |
| 0.16 | 2026-12-08 | 1.1 on `master`, the stack plan's A-U4 (E-UI18): status; 19.3, ember and the editor module ported, the stack's editor code against them; the rule's five new rewrites (forms' standalone fields and `validate()`, `observeWithoutInitial`'s parameter, an unread `summon[Cursor]`, `Pattern`'s arguments) and the guide's by-hand list; Appendix A E-UI18 |
| 0.17 | 2026-12-12 | 1.1 on `master`, the family's security review (E-UI19): status; 12.2, what the string backend refuses as the DOM does (UI-2), and JSON-LD's `<` (UI-1) |
| 0.18 | 2026-12-22 | 1.2 on `master` (E-UI20): status; 12.5 rewritten, the browser's modules on the JVM: no split, `Engine`, a turn as the UI thread, the execution context a page is given, what differs; 5.1 platforms; 10.1 `UiDispatcher.turn` and the JVM's row; 12.6, the application's server as the host; 16; Appendix A E-UI20 |
| 0.19 | 2026-12-22 | 1.2 on `master` (E-UI21): status; 12.7 new, pages as a contract: `@At`, `PageContract`, `PageAddress`, `PathValue`, `QueryValue`, why a trait, why the table is written beside it; 5.1, the router's row; 8.5, what macros write; Appendix A E-UI21 |
| 0.20 | 2026-12-22 | 1.2 on `master` (E-UI22): status; 12.8 new, the answers a page was rendered from: `PageAnswers`, what is kept, why on the level of HTTP; 5.1, the row of `scala-ee-ui-rest`; Appendix A E-UI22 |
| 0.21 | 2026-12-22 | 1.2 on the branch `remote` (E-UI23): status; 16 split, 16.1 readiness as it was and what was decided since, 16.2 new, recording and playing: the mirror, the order inside a batch, the protocol, typing, what a message may do, `isLive`, `LivePage`, what is not there yet; 5.1, the row of `scala-ee-ui-remote`; 12.2, the fourth backend; B-UI10's wording; 18.1, Tier 1; ADR-UI17; Appendix A E-UI23 |
| 0.22 | 2026-12-22 | 1.2 on the branch `remote` (E-UI24): status; 16.3 new, events and fields: `EventRule`, `declare`, `onWindow`, the neutral members of `UiEvent`, one message per event, fields before the event, what the server asks again; 16.2, the rule's operation, the form of a message, what is not there yet; Appendix A E-UI24 |
| 0.23 | 2026-12-22 | 1.2 on the branch `remote` (E-UI25): status; 16.4 new, time and a connection that breaks: pace, runs, `oneAtATime`, what shows that it waits, what is under way, going on, `suspend()`; 16.2, the rule's pace, the confirmation, the version, what is not here; Appendix A E-UI25 |
| 0.24 | 2026-12-22 | 1.2 on the branch `remote` (E-UI26): status; 16.5 new, what is around the page: `PageFrame`, the operations 11 to 15, the router's history on a server, whose way counts, what an address is, the head, `Route.lasting`, `Router.back`; 16.2, what is not here; Appendix A E-UI26 |
| 0.25 | 2026-12-22 | 1.2 on the branch `remote` (E-UI27): status; 12.9 new, what a page remembers: `PageMemory`, `remembered`, `FormEntries`, `FormNotice`, secrets; 16.6 new, a display that hands over to the next; 16.2, what is not here; Appendix A E-UI27 |
| 0.26 | 2026-12-22 | 1.2 on the branch `remote` (E-UI28): status; 16.7 new, senses, commands and behaviours: `onSize`, `onVisible`, `measure`, `focus`, `reveal`, the operations 16 and 17, gestures in the player, tables that scroll on a server, the memory of a page; 16.2, no comments, what is not here; 16.3, what it does not do; Appendix A E-UI28 |
| 0.27 | 2026-12-23 | 1.2 on the branch `remote` (E-UI29): status; 16.8 new, islands: `Island`, `IslandInput`, `IslandElement`, the change of a long value; 16.2 and 16.7, what is not here; Appendix A E-UI29 |
| 0.28 | 2026-12-23 | 1.2 on the branch `remote` (E-UI30): status; the module `scala-ee-ui-remote-testkit`; 16.9 new, a page in a test: `Screen`; 16.10 new, what a page on a server guards against; Appendix A E-UI30 |
| 0.29 | 2026-12-23 | 1.2 on the branch `remote` (E-UI30, 5): status; 16.7, a table without a height on a page on a server |
| 0.30 | 2026-12-23 | 1.2: the branch `remote` is merged into `master`, where a second Remote of 2026-12-22 (drafts 0.21 and 0.22 there) was taken out before; what it had corrected in every page stays: status |
| 0.31 | 2026-12-23 | 1.3: status; 16.11 new, a backend of its own: the open nodes of the string backend, `RenderRoot.cookies`, `scrollTopTo` with a row; `scala-ee-ui-remote` and its test kit are published no more (4, 16.11) |
| 0.32 | 2026-12-24 | 1.4 on `master`: status; 12.7, the language in the address and `RouterConfig.localeInPath` |
| 0.33 | 2026-12-24 | 1.5 on `master`: status; `scala-ee-ui-remote`, its test kit and the checks over recorder and player are removed (4, 16, 16.11) |
| 0.34 | 2026-12-26 | 1.5 on `master`: status; 12.9, a control that a form refuses leaves nothing; 16.8, `data-ui-hears` in a server render |
| 0.35 | 2027-01-02 | Phase UI9, 2.1 on `master`: status; 5.1, 5.2, `scala-ee-ui-charts` and `scala-ee-ui-browser-charts`; 12.1, SVG's elements; 12.10 new, charts; 16.8, its example is a map, since a common chart is no island any more; 17.2, B-UI11 to B-UI16; ADR-UI22, ADR-UI23; 22.1, UI9; E-UI31 |
