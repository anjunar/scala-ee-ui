# E-UI0 — The owner's request of 2026-12-07

Kind: record. This file keeps what the architecture document responds to, so that a later reader can check the
document against the request. The owner writes German; his words are quoted as written.

## 1. The request

Title: "Scala EE UI – Multiplatform Native UI Architecture". Leading idea: "One architecture. Native platforms.
Idiomatic Scala."

The request has fifteen sections. In short:

1. **Survey first.** scalajs-ui, the Scala JFX DSL, Scala EE Reflection, Property, CDI, Validation, the JSON mapper and
   JAX-RS are to be analysed. scalajs-ui is the architectural and idiomatic basis; decisions that grew historically are
   to be questioned.
2. **Vision.** A declarative, reactive, type-safe UI framework in Scala 3 for the browser (Scala.js), server-side
   rendering (Scala.js and Node.js), the desktop (JavaFX on the JVM and in a GraalVM native image), Android (Scala 3
   on ART) and iOS (Scala Native with UIKit). Not Flutter, not React Native, no rendering engine of its own. The
   platforms keep their native elements, layout, styling and APIs. What is unified: architecture, composition,
   reactivity, lifecycle and the idiom of the DSL.
3. **Modules** to examine: `scala-ee-ui-core`, `-browser`, `-ssr`, `-javafx`, `-android`, `-ios`; the core neutral on
   the JVM, Scala.js and Scala Native.
4. **The cursor.** Which of its aspects are common to all platforms; whether a minimal common abstraction is useful;
   whether JavaFX, Android and iOS need an explicit cursor at all or a typed composition context is enough; component
   lifecycle, composition context and physical insertion position are to be told apart; no common abstraction is to be
   forced; containers with slots are to be considered.
5. **The DSL**, oriented on scalajs-ui; Scala 3 features only where they pay; platform components fully and type-safely
   expressible.
6. **Reactivity** on Scala EE Property, with no second property framework; targeted updates, no re-render, no virtual
   DOM.
7. **Component model and lifecycle**; a common API for `condition`, `forEach`, keyed collections and dynamic
   components; deterministic release; UI threads.
8. **Integration** with CDI, Reflection, Validation, JAX-RS and the JSON mapper; a core that works without CDI; no
   cycles; models, services and view models reusable across platforms.
9. **Browser, SSR and hydration** keep their strengths; their specifics stay out of the core.
10. **JavaFX**: the existing Scala JFX DSL is integrated without needless reimplementation.
11. **Android**: a native DSL on Android's UI APIs; no WebView; the toolchain validated by a minimal proof of concept.
12. **iOS**: a UIKit DSL on Scala Native; proof of concept on the simulator and, if possible, on a device.
13. **Principles and performance**: measurable budgets and conformance tests.
14. **Scala EE UI Remote** (2027, in the manner of Vaadin): to be kept possible, not built, and without cost for
    local applications.
15. **Deliverables**: survey, architecture document, ADRs, component and lifecycle model, a critical evaluation of the
    cursor, module and dependency structure, DSL examples for all four UI platforms, the binding concept, threading
    and memory management, performance budgets, test strategy and conformance suite, feasibility of Android and iOS,
    migration plan for Scala.js UI and Scala JFX, implementation plan with milestones. The browser's vertical slice
    and the integration of the Scala JFX DSL come first; Android and iOS are secured by early proofs of concept.
    Assumptions, open questions and unvalidated prerequisites are to be marked.

Closing instruction: "Erstelle zunächst ein fundiertes Architekturdokument mit ADRs, API-Entwürfen, konkreten
DSL-Beispielen und einem Implementierungsplan. Beginne noch nicht mit der vollständigen Implementierung."

## 2. The owner's correction

Sent with the request:

> Da ist ein Fehler drin im Prompt, die DSL soll schon sehr nach Scala JS UI aussehen und nicht so wie im prompt.

The request's own DSL sketch (`text bind model.name`, `text bindBidirectional model.name`, `text := "Speichern"`,
`onAction { model.save() }`) is therefore not the target. The target is the DSL of scalajs-ui as it is (MATERIAL 1.1).

## 3. What came with it

Through the project's coordinator, the same day: the relationship to scalajs-ui 2.0 (phases U0 to U7, U0 due to start
on 2026-12-08) is to be clarified and put forward as an open question; the licence is MIT; open questions are to be
numbered and to carry a recommendation; nothing is committed without the owner's word and nothing is pushed.

## 4. How this project reads it

* The correction is a requirement on every DSL example and every API draft of the document, on all four platforms.
* "Not yet the full implementation" is read as: no product code. Proofs of concept are named and planned, not started.
* The module list of section 3 is read as the minimum to examine, not as the final set.
