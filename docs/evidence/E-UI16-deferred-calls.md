# E-UI16 — 1.1, A-U6: deferred calls of a service's trait in `Calls`, and the sample's one trait

Kind: experiment, 2026-12-08. ARCHITECTURE 5.1, 11.4, 22.4. The request: A-U6 of the Anjunar stack plan
(`IdeaProjects/ANJUNAR-STACK-PLAN.md`, approved by the owner on 2026-12-08): "`Calls` of `scala-ee-ui-rest` owns a
deferred call of a shared contract (A-RS10): `call(api)(_.read(id))(onSuccess)`, cancelled with its component and
awaited by a server render as today's `call(c => api.m(…, c))` is; the sample's `TaskApi` as a trait its server would
implement". It follows the owner's decision for one JAX-RS API (the plan's Q-AS14, 2026-12-08 17:12).

Setup: Windows 11, Oracle GraalVM 25.3.4.1 (JDK 25.0.4.1), sbt 2.1.2, Scala 3.9.0, Scala.js 1.23.0, Node.js 26, Git
Bash, Playwright's Chromium, WebKit and the installed Firefox (`EMBER_FIREFOX_CHANNEL=moz-firefox`). Scala EE JAX-RS and
the JSON mapper at 1.1.0-SNAPSHOT from `~/.ivy2/local` (JAX-RS `0258b57`, its A-RS10; published 2026-12-08 18:34), the
rest of the family at 1.0.0 and Reflection at 1.0.1, as before. The builds ran on the machine's E-cores while another
thread's load run held the P-cores.

## 1. What was built

`rest/.../Calls.scala`:

```scala
inline def call[C, M, R](service: DeferredCalls[C])(inline method: C => M)(using flat: DeferredCalls.Flat[M])(
    onSuccess: flat.Out => R
)(using component: AbstractComponent): Future[R] =
  call[flat.Out, R](cancellation => service(method, cancellation)(using flat))(onSuccess)
```

and the same for `Calls.callTry`, `Latest.call` and `Latest.callTry`. Each is inline, as JAX-RS's `DeferredCalls.apply`
is, whose macro takes the lambda apart where it is written; each forwards to the existing `call` or `callTry` with a
start function that sends the named method with the call's `Cancellation`. So a deferred call is cancelled with its
component, superseded in `Latest`, delivered on the UI thread and awaited by a render through `PendingWork` by the same
code as `call(c => api.read(id, c))`. A method that returns a `Future` itself gives that `Future`'s value
(`DeferredCalls.Flat`). Nothing else in the module changed; the proxies of `@RestClient` traits stay.

The sample:

* `sample/shared`: `TaskApi` is `@Path("/api/tasks")` without `@RestClient`, its methods without `Future`
  (`list(): Seq[TaskData]`, `create`, `update`, `delete(id): Unit`). `TaskSync` takes `DeferredCalls[TaskApi]`; the
  board's side of each call is public (`loaded`, `takeDraft`, `added`, `dataOf`). The module depends on
  `scala-ee-jax-rs-client` instead of `-api`.
* `sample/server` (new, `sample-server`, JVM and Scala.js, not published): `MemoryTaskApi extends TaskApi`, the
  resource class, which takes its path and annotations from the trait (JAX-RS 5.3, its A-RS8); `TaskServer` deploys it
  on JAX-RS's test kit with one instance for every request (an `InstanceFactory` whose lease gives it) and makes
  `tasks: DeferredCalls[TaskApi]` through the test kit's client. The two copies of `MemoryTaskApi` in sample-check and
  in the JavaFX suite are gone.
* `sample/check`: the scenario "the REST interface" makes `calls[TaskApi]` instead of `proxy[TaskApi]` (a trait
  without `Future` has no proxy on Node.js); the synchronisation runs through `TaskServer`.
* `sample/web`: the producer gives `DeferredCalls[TaskApi]` (with the render's request filter, as before); the page sends
  each call through `Calls`, `Calls.call(tasks)(_.list())(sync.loaded)`, `_.create(data)`, `_.update(...)`,
  `_.delete(id)`, so that each belongs to the page.
* `sample/javafx`: its suite's synchronisation scenario through `TaskServer`.

## 2. Checks

| Check | Result |
|---|---|
| `rest/Test/testFull`, `restJS/Test/testFull` | 9 tests on the JVM and 9 on Node.js, 0 failed (6 before). New: a deferred call delivered on the UI thread with the render waiting for it, its URI `http://server/notes/1`; a deferred `callTry` cancelled with its component through the call's `Cancellation` (the engine's call cancelled, `CancelledException`, the continuation not run); `Latest` with deferred calls, the first cancelled at the engine when the second starts. The trait `NoteService` of the suite has `@Path` and no `@RestClient`, its methods no `Future` |
| `sampleCheck` | 21 checks, 0 failed, on the JVM and on Node.js, the two logs equal. The synchronisation's server log is unchanged: `GET /api/tasks`, `POST /api/tasks "Ship UI1"`, `PUT /api/tasks/2 done=true`, `DELETE /api/tasks/1` |
| `sample-javafx/test` | 5 tests, 0 failed, the synchronisation through `TaskServer` on the FX thread among them |
| `browser-testsJS/cdiValidate` | 8 beans, 0 errors, 0 warnings: the producer's `DeferredCalls[TaskApi]` resolves for the page's `inject` |
| Playwright, `test/tasks.spec.mjs` and `test/sample.spec.mjs` | 15 of 15 in Chromium, Firefox and WebKit: the user's tasks rendered on the server through the deferred call and hydrated without creating or removing a node; add, done and remove through the client to the server; interleaved server renders, each call with its own request; the sample's slice |
| `scripts/verify-compatibility.sh` (MiMa and TASTy-MiMa against 1.0.0, from the tag `v1.0.0`) | see section 3 |

Commands, from Git Bash in the repository (PowerShell works the same):

```
sbt --server -batch "rest/Test/testFull; restJS/Test/testFull; sampleCheck; sample-javafx/test; browser-testsJS/cdiValidate; browser-testsJS/fastLinkJS"
cd npm/browser-tests && EMBER_FIREFOX_CHANNEL=moz-firefox node ../../node_modules/@playwright/test/cli.js test test/tasks.spec.mjs test/sample.spec.mjs
sbt --server -batch shutdown; SBT="sbt -batch" scripts/verify-compatibility.sh
```

## 3. The API check

`scripts/verify-compatibility.sh` against 1.0.0, built from the tag `v1.0.0` (`13d1ee7`, Release 1.0.0) and published
into the run's scratch Ivy home (23 JARs; the siblings' 145 modules copied from `~/.ivy2`). The working tree held, besides
this change, another thread's uncommitted change to `javafx/.../FxRuntime.scala`, which this work does not touch:

```
FAIL javafx/mimaReportBinaryIssues: method launch(java.lang.Object,Double,Double,scala.collection.immutable.Seq,
     Array[java.lang.String],javafx.stage.StageStyle,scala.Function0,scala.Function0,...FxTextValue)Unit in object
     ...javafx.component.FxRuntime does not have a correspondent in current version
```

sbt stops at the first failing check, so the remaining 29 ran in one more sbt process against the same scratch Ivy home,
every check of the script but javafx's two (its list of rows without `javafx`, with its `SBT_OPTS` and the same
Ivy home):

```
PASS mimaReportBinaryIssues of core, testkit, forms, cdi, rest, javafx-controls, javafx-richtext, javafx-terminal
PASS tastyMiMaReportIssues of the same and of coreJS, testkitJS, formsJS, cdiJS, restJS, browserJS, ssrJS,
     browser-webauthnJS, browser-routerJS, browser-viewportJS, browser-controlsJS, browser-formsJS, browser-testkitJS
     tastyMiMaReportIssues[rest]: TASTy compatible with com.anjunar:scala-ee-ui-rest_3:1.0.0
     tastyMiMaReportIssues[restJS]: TASTy compatible with com.anjunar:scala-ee-ui-rest_sjs1_3:1.0.0
```

So the four inline methods are additions only. javafx's failure belongs to the change in `FxRuntime.scala` and was
reported to its thread through the coordinator.

## 4. Findings

* The overloads compile next to the existing `call(start)`: a function literal goes to `call(start)`, a
  `DeferredCalls[C]` to the new one, and the inline body names the existing method with two type arguments, so the call
  sites of 1.0 are unchanged.
* `TaskSync` is still the board's logic for every view, but a view that wants its calls owned by a component, as a web
  page does, sends them itself and takes the board's side of each call from it. A trait method's lambda in a shared
  module is taken apart where the shared module is compiled, so `TaskSync` needs JAX-RS's client, not only its API.
* `CHANGELOG.md` is not changed: it has another thread's uncommitted changes. Its 1.1.0 entry for A-U6 is to be added
  with them (11.4 has the text).
* A form that passes its model object to a contract's method (JAX-RS's A-RS11 as changed on 2026-12-08 at 18:35, the
  answer merged into the same object) needs nothing more of `Calls`: the call is a deferred call like any other.
  `FormSession` stays until A-RS11 is built and A-U5 documents the change.
