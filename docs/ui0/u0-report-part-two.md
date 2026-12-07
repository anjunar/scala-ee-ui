# U0, second part: the family's side

| | |
|---|---|
| Status | Done, 2026-12-07. With the first part (`u0-report.md`) U0 is complete: every number of 2.0's section 16 that U0 can give exists, and every assumption it was to test has an answer. Throwaway code; nothing of it is product code |
| Asks | scalajs-ui 2.0, 19.1, U0: "a counter, a list and one form on the new holders with typed paths, with Reflection's plugin (A-U1, A-U2); the same form with a validator, and with the mapper, measured (B-U1b); a container with ten beans in a browser bundle (B-U4, A-U6); two interleaved renders with request-scoped beans (A-U4, A-U5)" |
| Code | `u0/family/`: a Scala.js-only build of plain projects on sbt 2.1.2 and Scala 3.9.0 over the family's artifacts in `~/.ivy2/local`, with spike S2's kernel compiled from `spikes/s2-kernel` unchanged, a DOM backend and a string backend for it, the pages, the checks and two harnesses (`tools/pages.mjs`, `tools/sizes.mjs`). The same pages on 1.1.7 in `u0/bench/pages-117/`. Every log in `u0/results/family/` |
| Answer | A-U1, A-U2, A-U4 and A-U5 hold. A-U6 does not: `cdiValidate` stops with an uncaught `NoClassDefFoundError` as soon as a bean's signature names a type of `scalajs-dom` (F15), which makes 2.0's XR-U1 concrete. B-U1b: U0's form page with validator and mapper adds **238.5 KiB** gzip to a page without a form; with the validator alone it adds 160.7 KiB, where the same page on 1.1.7 adds 141.4 KiB (F16). B-U4: the container with ten beans adds 162.9 KiB and starts in 18 to 21 ms on a page's first load, in about 1 ms on later starts. The owner set the ceiling of B-U1b the same night at twice U0's number, **477 KiB gzip** (Q-U11, E-UI4) |

Machine and browsers as in the first part: Intel Core i7-14700KF, 32 GB, Windows 11; Node.js v26.4.0; Chromium 153.0.8010.12 (Playwright 1.63.0) and the installed Firefox 161.0. Other sbt servers ran on the machine during the runs; where that disturbed a number, it says so.

## 1. The answers at a glance

| Id | What (2.0) | Result |
|---|---|---|
| A-U1 | Reflection's plugin works in a Scala.js-only build of plain `Project`s under sbt 2 | **Holds.** Nine pages link and run in Chromium and Firefox; with the two pages on 1.1.7, 156 checks pass without a console error (section 2) |
| A-U2 | The compiler infers the model type of a selector from the form in scope | **Holds**, also in nested forms, where the innermost form wins; seven misuses fail to compile with a readable message (section 3) |
| B-U1b | What a form page adds with mapper and validator, gzip | **+238.5 KiB** (Vite, minified); +160.7 KiB with the validator alone, against +141.4 KiB for the same page on 1.1.7 (section 4) |
| B-U4 | A browser bundle with the container and ten beans: size and bootstrap time | **+162.9 KiB**; the first start 19.6 to 21.0 ms in Chromium, 18 to 20 ms in Firefox; later starts 1.0 to 1.3 ms (section 5) |
| A-U6 | `cdiValidate` accepts libraries that exist for Scala.js only | **Does not hold** for `scalajs-dom` (F15); a library such as scalajs-ui 1.1.7 is accepted with a warning (section 6) |
| A-U4 | Property's delivery state never spans two interleaved renders | **Holds**: idle at all 376 turn boundaries of the runs, the failing controls included (section 7) |
| A-U5 | Running a render's continuations inside a CDI snapshot isolates interleaved renders | **Holds** for 2 and for 40 interleaved renders. Each of the three other ways of running them leaks a request or loses it (section 7, F18) |

## 2. The build and the pages (A-U1)

`u0/family/build.sbt` has only plain `Project`s with `ScalaJSPlugin`, as 2.0's build has (2.0, 5.4), on sbt 2.1.2. It consumes Property, Validation, CDI and Reflection 1.0.0 from `~/.ivy2/local`. The JSON layer and the mapper are not published there, so the build compiles them from the sources of `scala-ee-json-mapper`, read only, as the JAX-RS client's build does. Spike S2's kernel is compiled from `spikes/s2-kernel/kernel` without a change.

What sits on the kernel is as small as the pages need:

* `dom`: a backend whose native node is a DOM node, with elements, text, a text input and events in a batch, and a DSL in the shape of scalajs-ui's: `div { span { text(count.map(_.toString)) } }`. It is not 2.0's DSL.
* `forms`: `Form[M]` over Property's paths and resolver, with `input`, `subForm` and `arrayForm` taking typed selectors (2.0, 7.2), a converter for `Int`, and a seam for messages.
* `forms-validation`: the messages from Validation's `LiveValidation`, one per form object.
* `models`: the form's model, three classes of holders with Validation's constraints (`@NotBlank`, `@Size`, `@Email`, `@Min`, `@Max`, `@URL`, `@Valid`), described by Reflection's plugin. `models-plain` is the same without constraints.

The pages, each a program of its own (`pages/<id>`):

| Page | Content |
|---|---|
| plain | A counter and a list: P0, the page the others are measured against |
| reflect | P0 and one descriptor read from Reflection's registry |
| resolve | P0, the resolver and one path |
| form-plain | P0 and the form over the model without constraints |
| form | P0 and the form over the annotated model, without validation |
| validation | The form with live validation |
| mapper | The validated form, and the mapper merging a document into the model and writing it |
| cdi-one | P0 and the container with one bean |
| cdi | P0 and the container with ten beans: application-scoped, request-scoped, dependent, a singleton object with a producer, a named value, an event with its observer |

The form, as every form page of U0 writes it:

```scala
form(settings) {
  input(_.name) { placeholder("Name") }
  input(_.email) { placeholder("E-mail") }
  input(_.mailPort) {}
  input(_.description) {}
  subForm(_.address) {
    input(_.street) {}
    input(_.zip) {}
    input(_.city) {}
  }
  arrayForm(_.links) {
    input(_.title) {}
    input(_.url) {}
  }
}
```

The plugin's module list is generated per linked program, for example `com_anjunar_scala_ee_validation,models_models` for the validation page. `tools/pages.mjs` serves each page's full-link output from 127.0.0.1, drives it in Chromium and Firefox and checks what it shows: the counter and the list on every page; on the form pages a field reaching the model, an `Int` field, an unparsable `Int` that leaves the model alone, the nested form, a new row; on the validated pages the five messages of the empty model and none once the fields are filled; on the mapper's page a merge into the model and the document written from it; on the CDI page the text the ten beans compose. With the two pages on 1.1.7 of section 4, **all 156 checks pass in both browsers, without a console error** (`results/family/a-u1-pages.log`). A-U1 holds.

## 3. Typed selectors (A-U2)

```scala
inline def input[M](using form: Form[M])(inline selector: M => Any)(body: TextInput ?=> Unit)(using AbstractComponent): TextInput
```

Implicit search instantiates `M` from the form in scope, so `_.name` is typed against the model without a type argument; inside `subForm(_.address)` the innermost form, a `Form[Address]`, is found first. `checks/selectors` compiles seven correct uses (in a `div`, nested, after a nested form, with an explicit `using`) and checks seven misuses with `typeCheckErrors` on Node.js (`results/family/a-u2-selectors.log`):

| Misuse | The compiler's first message |
|---|---|
| A misspelt member | value nmae is not a member of u0.models.SiteSettings - did you mean _$11.name? |
| An outer member in a nested form | value name is not a member of u0.models.Address |
| No form in scope | No given instance of type …Form[M] was found for parameter form of method input |
| No form, with a typed selector | the same: `M` is never taken from the selector |
| A method of the value, `_.name.get.trim` | `trim`: a path cannot step into scala.Predef.String, a standard library type, which Reflection does not describe |
| `subForm` over a list | a type mismatch naming `ListProperty[Link]` |
| `arrayForm` over a scalar | a type mismatch naming `Property[Address]` |

A-U2 holds. The compiler's suggestion in the first row names the lambda's synthetic parameter (`_$11`); that is the compiler's wording and costs nothing but looks.

## 4. The form page's bundle (B-U1b)

Every page is linked with `fullLinkJS` (ES modules, ES2021, as the demo is) and minified by Vite 8.0.16 as the demo's client build is; `tools/sizes.mjs` measures both (`results/family/b-u1b-b-u4-sizes.log`). For a like-for-like comparison the counter, the list and the same form were written on 1.1.7 (`u0/bench/pages-117`): the same model with 1.1.7's own validators, the same fields, nested form and rows, `inputContainer` for label and messages. 1.1.7's input holds text only, so its port is text with a pattern. Both 1.1.7 pages pass the same checks of binding in the browser.

| KiB, gzip | Minified | Delta to its P0 | Full link | Delta to its P0 |
|---|---|---|---|---|
| plain (P0) | 70.5 | | 113.4 | |
| reflect | 127.8 | +57.2 | 204.7 | +91.4 |
| resolve | 146.7 | +76.1 | 233.4 | +120.0 |
| form-plain | 150.2 | +79.6 | 241.0 | +127.6 |
| form | 164.2 | +93.6 | 256.8 | +143.5 |
| validation | 231.3 | **+160.7** | 361.5 | +248.2 |
| mapper | 309.0 | **+238.5** | 484.3 | +370.9 |
| 1.1.7, plain (P0) | 67.2 | | 107.2 | |
| 1.1.7, the same form with its validators | 208.6 | **+141.4** | 326.6 | +219.5 |

Brotli at quality 11 gives +122.0 KiB for the validated form, +180.0 KiB with the mapper, and +102.6 KiB on 1.1.7.

Where the 238.5 KiB go, from the differences between neighbouring pages:

| Share | KiB, minified gzip |
|---|---|
| Reflection's runtime and the descriptors of the three model classes (reflect − plain) | 57.2 |
| Property's resolver and paths (resolve − reflect) | 18.9 |
| The forms glue: `Form`, selectors, converters (form-plain − resolve) | 3.5 |
| The constraints as described annotations (form − form-plain) | 14.0 |
| `LiveValidation` and Validation's engine (validation − form) | 67.1 |
| The mapper and the JSON layer (mapper − validation) | 77.7 |

What this says:

* **With the validator, the family's form costs 1.14 times what 1.1.7's costs** on the same page: 160.7 against 141.4 KiB. 1.1.7 links all 21 of its validators with the first form (F14); the family links what the models' constraints name, and pays instead for Reflection's registry and the resolver, which are the same for every form and every bean of a program.
* The first part's 90.2 KiB for 1.1.7 were measured inside the demo, where `ui.forms` and scala-reflect are already linked by other pages, and so were the price of one more form page in a large application. The 141.4 KiB here are the price of the first form in a small program, the measure that matches the family's pages.
* **The mapper is the largest single share**, 77.7 KiB, then `LiveValidation` with 67.1 KiB and Reflection with 57.2 KiB. 2.0 estimated about 200 kB for ten models with mapper and validator from the mapper's proof of concept (2.0, 16, R-U1). U0's page has three model classes and comes to 238.5 KiB; how the number grows with the count of models is not measured here.

The ceiling is the owner's (Q-U11). Asked whether 1.1 times this page's number would do, he answered "nein sie kann doppelt so groß sein": **B-U1b is at most 477 KiB gzip**, twice U0's 238.5 KiB, measured on this page as here (E-UI4).

## 5. The container in a bundle (B-U4)

| KiB, gzip | Minified | Delta to P0 | Full link | Delta to P0 |
|---|---|---|---|---|
| cdi-one, one bean | 229.5 | +158.9 | 366.8 | +253.5 |
| cdi, ten beans | 233.5 | **+162.9** | 371.7 | +258.4 |

The container costs about 159 KiB, Reflection's runtime included; nine more beans of every kind add 4.0 KiB. A program that has both forms and the container links Reflection's runtime once; how much that saves against the sum of the two deltas is not measured.

The bootstrap, `SeContainerInitializer().initialize()`, timed by the page itself. "First start" is the container's start in a page load, ten fresh loads after one more, the median per run. "Later starts" are twenty further containers started and closed in the same page (`cycles(20)`). Three runs; Firefox's run 2 was disturbed by other work on the machine and a fourth run replaces it (`a-u1-pages.log`, `b-u4-bootstrap-run2.log`, `-run3.log`, `-run4-firefox.log`):

| Median per run | Chromium | Firefox |
|---|---|---|
| First start, ten beans | 19.6 to 21.0 ms | 18 to 20 ms |
| First start, one bean | 12.8 to 13.7 ms | 10 to 11 ms |
| Later starts, ten beans | 1.0 to 1.3 ms | 2 ms |

Firefox's timer has 1 ms steps on these pages, Chromium's 0.1 ms. The first start is dominated by work that happens once per page load, the engine meeting the container's code for the first time; a container started again costs about a millisecond. For comparison only: CDI's own budget for the bootstrap of its synthetic deployment in a native image is 20 ms (CDI Q-C16). In the JVM, `cdiValidate` boots the same deployment in 250 ms (`a-u6-page-cdi.log`). B-U4 is information in 2.0 (10.5); it decides nothing.

## 6. `cdiValidate` and libraries for Scala.js only (A-U6)

`checks/cdi-jsonly` is an application module whose beans reach two libraries without a JVM artifact: scalajs-ui 1.1.7's core (a dependent bean holds a `Context[String]` of 1.1.7 and takes an `AbstractComponent`) and `scalajs-dom` (a producer of `dom.Storage`, a bean taking a `dom.Element`).

* scalajs-ui-core 1.1.7 is accepted: the validator finds no JVM variant and validates with the Scala.js JAR, with the warning `no JVM artifact of com.anjunar:scalajs-ui-core_3: validating with the platform JARs`.
* `scalajs-dom` is not: **the validator stops with an uncaught `NoClassDefFoundError: org/scalajs/dom/Element`**, thrown while Reflection loads a bean's descriptor in `Bootstrap.discover` (`results/family/a-u6-check-cdi-jsonly.log`). It is no diagnostic: no bean, no position, no hint.

The cause is in the plugin: `CdiPlatforms.isPlatformOwn` leaves out every artifact of the organisations `org.scala-js`, `org.scala-native` and `org.scala-lang` as the platform's own, and `scalajs-dom` is published under `org.scala-js`. With its JAR added to the validator's class path, the next class missing is `scala.scalajs.js.Object`, from the Scala.js library. With both added (`check-cdi-jsonly-completed`, an experiment and not a fix), the deployment validates: 6 beans, 0 errors, 220 ms (`a-u6-check-cdi-jsonly-completed.log`). So the class files inside those Scala.js JARs are enough for the validator; only the filter keeps them out.

A-U6 does not hold, and 2.0's XR-U1 is now concrete (F15): the validator must keep the Scala.js library and Scala.js-only libraries of `org.scala-js` on its class path, dropping only what has a JVM counterpart, and a class that cannot be loaded must become a diagnostic. Until then a client's deployment is checked when it starts, as 2.0 foresaw (10.4).

## 7. Interleaved server renders (A-U4, A-U5)

`checks/interleave` runs on Node.js. Each render has its own root, its own `UiEnvironment` and its own request context; its tree is composed by S2's kernel on a string backend (2.0, 12.2), and its first turn is the one Scala EE Servlet's S0 gives a request: inside the empty snapshot it activates a request context, fills the request-scoped bean with its user (as a filter would), composes, and captures `Contexts.snapshot()`. A component awaits calls; each continuation writes to the render's holders in a batch. The beans:

* `RequestData`, request-scoped: the render's user; counts its creations and records its destructions.
* `Api`, application-scoped: a call reads the request's user when it is made, as the client's calls carry the render's cookies (2.0, 9.4), and completes in a timer.
* `Cache`, application-scoped and shared: whoever publishes an entry first completes it for every render that awaits it. So one render's turn completes what another awaits.
* `Greeter`, dependent: a line with the request's user.

The scenario: Bob starts and waits 30 ms for his profile; Alice starts 10 ms later and, in her first turn, publishes the menu that Bob awaits, so that his continuation is submitted inside her turn; then each makes a second call from a continuation. A render is right when its markup is exactly its own (`<h1>profile of bob</h1>` and three items ending "for bob"), every delivery of its title's listener saw its own user, no continuation failed, and the ledger shows one request bean per render, destroyed once with its user. At every turn boundary the check reads whether Property's delivery state is idle (`Context.current.isIdle`).

| Way the continuations run | Two renders | Forty renders | Request beans | Property idle |
|---|---|---|---|---|
| **The render's execution context: each continuation inside the render's snapshot (2.0, 10.3)** | **both right** | **all right** | 2 and 40, each destroyed once | at all 16 and 320 boundaries |
| `Contexts.propagating(queue)` | both wrong: Bob shows "menu 1 for alice"; the calls answered in a timer find no request | | 2, each once | at all 12 |
| A plain execution context | both wrong: every continuation finds no request | | 2, each once | at all 12 |
| The render's context, but the first turn outside the empty snapshot | both wrong: Alice's `activate()` finds Bob's context still bound and joins it; Bob's items say "for alice" | | 1 for two renders | at all 16 |

The forty renders start within 20 ms with calls of 1 to 25 ms and share seven cache entries; their run is seeded, so it repeats. `results/family/a-u4-a-u5-interleave.log` has every markup.

* **A-U4 holds.** Property's delivery state was idle at every one of 376 boundaries, also where continuations failed inside a batch. A batch cannot contain an `await`, and nothing of it is left between turns.
* **A-U5 holds**, with two conditions that the framework must meet and that both failing controls show (F18). The render's execution context, not `Contexts.propagating`, must run every continuation: `propagating` captures the contexts when a task is submitted, and a `Future`'s callback is submitted by whatever completes the future. That is a timer, which has no request, or another render's turn, which has the wrong one. And the first turn must run inside the empty snapshot, as S0 found for requests (its A-S5): otherwise the request context activated in it stays bound after the turn, and the next render's `activate()` joins it instead of starting its own.

2.0 placed this in `AsyncRenderContext`, whose execution context runs each continuation inside the render's snapshot (10.3 **[P]**); U0 shows the design works and the two other ways do not. Nothing in CDI has to change for it. Two things in CDI's documentation would have saved the controls' surprises; they are recorded as a requirement (XR-UI6).

## 8. Findings

The first part ended with F14; these continue the count.

| Id | Finding | Consequence |
|---|---|---|
| F15 | **`cdiValidate` stops with an uncaught `NoClassDefFoundError` when a bean's signature names a type of `scalajs-dom`**: `CdiPlatforms.isPlatformOwn` leaves out every `org.scala-js` artifact, the Scala.js library and `scalajs-dom` included. With both on the class path the deployment validates (6 beans, 0 errors) | 2.0's XR-U1, made concrete: keep the Scala.js library and Scala.js-only libraries on the validator's class path, and report a class that cannot be loaded as a diagnostic with its bean. Until then a client's deployment is checked when it starts |
| F16 | **The family's validated form costs 1.14 times 1.1.7's on the same page** (160.7 against 141.4 KiB gzip); with the mapper the page adds 238.5 KiB. Of these, the mapper is 77.7, `LiveValidation` 67.1, Reflection's runtime and three descriptors 57.2, the resolver 18.9, the described constraints 14.0, the forms glue 3.5 | The owner set B-U1b at 477 KiB (Q-U11), twice today's number, so the page has room. Should it ever reach the ceiling, the work goes to the siblings that cause the size, the mapper, Validation and Reflection, as 2.0 18.4 asks; the forms glue is not where the size is |
| F17 | **The container's first start in a page is 18 to 21 ms, a later start about 1 ms**; ten beans cost 4 KiB and a few milliseconds over one | Information (B-U4). What a page waits for is the engine meeting the container's code for the first time; if a ceiling is ever set, it is on the first start |
| F18 | **`Contexts.propagating` does not carry a render's request into a `Future`'s callbacks**: it captures at submission, and a callback is submitted by the task that completes the future, a timer (no request) or another render's turn (that render's request, a leak measured above). A first turn outside the empty snapshot leaves its request bound, and the next render joins it | A-U5 holds only with the render's own execution context and S0's empty snapshot, which 2.0 10.3 now has as verified; UI5 builds `AsyncRenderContext` so, with this check as its test. For CDI's README: XR-UI6 |
| F19 | **scalajs-ui's DSL shape runs on the new kernel in the browser as it is**: `div { span { text(…) } }`, `form(model) { input(_.name) {} }`, nested and row forms, on S2's kernel with a DOM backend of about 130 lines. The 1.1.7 version of the same page differs in the selectors and in 1.1.7's `Cursor` parameter | Evidence for G2 and 19.1: a form page keeps its shape; what changes is a typed selector in place of a string |

## 9. What follows

* **The owner's**: the ceiling of B-U1b is set, 477 KiB gzip (Q-U11). 2.0's other ceilings marked "owner" can be set from the first part's numbers.
* **CDI**: XR-U1, made concrete by F15, and XR-UI6. This report changes no file of CDI.
* **Here**: 2.0's assumptions A-U1, A-U2, A-U4 and A-U5 are verified and A-U6 is not; this project's A-UI7 is verified. UI0's remaining work is S3 and S4, which need the Android SDK and a hosted macOS runner (22.5). UI1 starts on the owner's word.

## 10. Reproducing it

`u0/README.md`, section "The family's side": `sbt --server` in `u0/family` for the pages' `fullLinkJS`, `check-selectors/run`, `check-interleave/run`, `check-cdi-jsonly/cdiValidate`; `sbt --server "page-117-plain/fullLinkJS; page-117-form/fullLinkJS"` in `u0/bench`; then `node tools/sizes.mjs …` and `node tools/pages.mjs` in `u0/family`.
