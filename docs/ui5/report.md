# Phase UI5: CDI and REST

| | |
|---|---|
| Status | Done, 2026-12-07. Product code, not a spike. Committed locally; nothing is pushed or published |
| Exit (ARCHITECTURE 22.1) | As 2.0's U4 and U5: a page whose services are beans, rendered on the server and hydrated; the data pages call through the client |
| Code | `cdi/` and `rest/` (new), `core/` (`PendingWork`, `Context.local`), `browser/` (the render roots wait), `sample/web/` (the data page), `browser-tests/` (its server render and hydration), `npm/browser-tests/` (the server's resource and the suite); the build in `build.sbt` |
| Working note | `docs/ui5/plan.md` holds the decisions D1 to D9 in full; this report sums them up |
| Answer | The exit holds. The sample's task board is a page whose services are beans: the request's board and the proxy of the `@RestClient` trait `TaskApi`. Node.js renders it for the request's user, each render in a request scope of its own, and the proxy calls the server's own resource with the user's cookie; the browser hydrates the markup without creating or removing a node, and Add, Done and Remove go through the same proxy to the server. Four interleaved renders of four users each get their own tasks. The suites pass on the JVM, Node.js, Chromium and Firefox. One thing is missing in a sibling and is recorded as a requirement: the CDI plug-in puts its runtime where a JVM application runs it, but Scala.js links another class path, so a Scala.js application adds the runtime itself (F2, XR-UI9) |

## 1. What was built

| Module | Main code (lines, files) | From | What it is |
|---|---|---|---|
| `scala-ee-ui-cdi` (new) | 153, 2; JVM and Scala.js | 2.0's `scalajs-ui-cdi` (2.0, section 10), made neutral | `Cdi.provide` and `inject[T]`, `RootScope.page`, `RenderScopes` and `RenderScope`, the forms' support from the container's beans, the `PropertyValues` customizer of Validation's factory |
| `scala-ee-ui-rest` (new) | 239, 3; JVM and Scala.js | 2.0's `scalajs-ui-rest` (2.0, section 9), made neutral | `Calls.call` and `callTry`, `Latest`, `RenderRequest` and `RenderRequestFilter`, `FormSession`, `ServerViolations` |
| `scala-ee-ui-core` | 20 lines more, 1 file new | 12.3 | `PendingWork`, the work a root waits for, found through the root; `Context.local`, a component's own value of a context |
| `scala-ee-ui-browser` | a few lines | 12.3 | The render roots implement `PendingWork` with their `AsyncRenderContext` |
| sample, web view | 79 lines, 1 file new; the view gets `TaskActions` | 22.4 | `TaskPage`, the data page, with `TaskSession` (request-scoped) and the producer of `TaskApi`'s proxy |

The suites add 522 lines in 8 files. The sample's shared module (`sample/shared`) is unchanged (22.4): the page and its
beans are the web view's.

## 2. Checks

| Check | Result |
|---|---|
| `cdi/Test/testFull`, `cdiJS/Test/testFull` | 5 tests on the JVM and 6 on Node.js, 0 failed: `inject` through the tree and its failures, a page's request that stays bound, a render's request that ends with it, the forms' support from the beans with live validation of a `Property`, and on Node.js 42 interleaved renders on a dispatcher of their own, each with its own request-scoped bean (E-UI8's controls, now the framework's) |
| `rest/Test/testFull`, `restJS/Test/testFull` | 5 tests on the JVM and 5 on Node.js, 0 failed: a call's continuation on the UI thread and the render waiting for it, a disposed component that cancels its call, `Latest`, the render's request filter, a form session's submit with its merge, baseline and the server's violations routed to the form. The engine is one of the client's SPI that answers in a later turn; the JVM suite has a UI thread of its own |
| The data page, Playwright, Chromium and Firefox | 3 new tests (`test/tasks.spec.mjs`): the user's tasks rendered on the server and hydrated with no `childList` mutation and the server's markup unchanged, the bean's model equal to the server's; Add, Done and Remove through the proxy and confirmed by the server, a reload rendering the server's state; four interleaved renders, two of whose calls are answered later, each with its own user's tasks |
| The whole Playwright suite | 82 of 82 (41 tests in Chromium and Firefox, was 38) |
| `browser-testsJS/cdiValidate` | 8 beans, 0 errors, over the application's deployment (the page's beans, the producer, `RenderRequestState`, `PropertyValues`, Validation's beans) |
| Tier 0 | one log of 1,072 lines on the JVM, Node.js and Scala Native, identical to the golden file |
| Tier 1 | the string backend, 99 checks, 0 failed |
| `scanCheck` | passes: the core names no type of a container, a client or a toolkit |
| `sampleCheck` | 21 checks on the JVM and Node.js, 0 failed |
| The other module suites | `forms`, `formsJS`, `ssrJS`, `browser-routerJS`, `-viewportJS`, `-controlsJS`, `-formsJS`, `-webauthnJS`, `javafx`: see section 6 |

## 3. How a page uses it

The data page as the sample has it (`sample/web`, `TaskPage.scala`), shortened:

```scala
@RequestScoped class TaskSessionState extends TaskSession {
  private val current  = new TaskBoard
  def board: TaskBoard = current
}

@Singleton object TaskBeans {
  @Produces @Singleton def tasks(request: RenderRequest): TaskApi =
    ClientBuilder.newBuilder
      .register(JsonMapperFeature(JsonMapper.permitAll))
      .register(RenderRequestFilter(request))
      .build()
      .target("")
      .proxy[TaskApi]
}

final class TaskPage extends ElementComponent {
  override def compose(): Unit = {
    given ExecutionContext = environment.executionContext
    val board   = inject[TaskSession](using this).board
    val api     = inject[TaskApi](using this)
    val factory = inject[ValidatorFactory](using this)
    val sync    = new TaskSync(board, api)
    val actions = ...  // add, toggle, remove, each as Calls.call(_ => sync.add())(_ => ())(using page)
    DslLayer.render(this) {
      classes = "task-page"
      fetch(() => Calls.call(_ => sync.load())(_ => ())(using page)) { _ =>
        DslLayer.child(new TaskBoardView(board, factory, actions)) {}
      } { error => paragraph { ... } }
    }
  }
}
```

The application provides the container on the root (`Cdi.provide(container)`), and decides the root's scope:

* **On the server**, per request: `val scope = scopes.begin()`, the render's environment `scope.environment(base)`,
  then inside `scope.run` the request's origin and cookie into `RenderRequest`, the page, `renderToStringAsync`, and
  `scope.close()` when it has completed (`browser-tests`, `TaskFixtures.scala`).
* **In the browser**, once: `RootScope.page(container)`, then the hydration. The page is one request (2.0, 10.3).

`TaskApi` is the shared module's `@RestClient` trait, unchanged since UI1. The page names no address: the filter makes
`/api/tasks` absolute against the request's origin on the server and leaves it relative in the browser.

## 4. Decisions

All nine of the plan are built as written there; in short:

| | Decision |
|---|---|
| D1 | The container is a context value on a root; `inject[T]` finds it through the tree and throws at once, naming the type and the component, when the lookup is unsatisfied or ambiguous. Components stay outside the container (2.0, ADR-U06) |
| D2 | Two kinds of root scope: `RootScope.page` (a browser page, a desktop's UI thread: one request, left bound) and `RenderScopes.begin()` (a server render: activated inside the empty snapshot captured at start-up, every task of the render inside the render's snapshot, closed inside it). A `begin()` that finds a request active fails (F18) |
| D3 | The forms take their support from the container: the `Validator` bean, a `PropertyResolver` bean or a new one, every `MessageCatalog` bean. A `ValidatorFactoryCustomizer` bean sets `PropertyValueAccess`, so live validation reads a holder's logical value |
| D4 | Pending work is the core's (`PendingWork`), so the neutral REST module can make a render wait without naming the browser |
| D5 | A call belongs to a component: cancelled when it goes, its continuation run on the tree's UI thread, awaited by a render. One set of live calls per component |
| D6 | `Latest` cancels the previous call. A remote list's REST loader is the controls' `RemoteLoader` over `Calls`; it needed no type here, so the controls stay free of HTTP |
| D7 | The render's request is a request-scoped bean, read by a client request filter in the caller's turn (JAX-RS 11.4); in the browser it is empty and the filter does nothing |
| D8 | The client and its proxies are produced by the application until JAX-RS's `scala-ee-jax-rs-client-cdi` (its 11.7) exists |
| D9 | A form session sends whole documents until the mapper's J6; violations of a refusal go to the form |

## 5. Findings

* **F1. An asynchronous suite on Node.js must run on the test framework's queue.** ScalaTest's asynchronous suites on
  Scala.js fail with "Queue is empty while future is not completed" when their execution context is not the real
  queue, because the runner cannot wait. The suites' `TestLoop` gives the JVM a UI thread of its own and Scala.js the
  queue. A note for the guides of UI8, not a change.
* **F2. The CDI plug-in's runtime is not linked on Scala.js.** The plug-in adds `scala-ee-cdi-runtime` in `Runtime`,
  which is right for a JVM application (CDI 12.1). Scala.js links `Compile`'s class path, so the program fails with "No
  CDIProvider found". CDI's own Scala.js programs depend on the runtime's project directly, so its build never meets
  it. `browser-tests` moves the dependency to `Compile`, with a comment naming this finding; the requirement is
  XR-UI9 (21.4). The suites of `cdi` and `rest` are not affected: they add the runtime to `Test`.
* **F3. No client module of the container.** As planned (D8): the producer is five lines in the application. When
  JAX-RS builds 11.7, the producer goes and the filter is registered by configuration; nothing of `scala-ee-ui-rest`
  changes.
* **F4. The shared module stayed unchanged** (22.4). The web view's `TaskBoardView` takes the board's actions as a
  parameter (`TaskActions`, by default the local board's), so the same view serves the slice of UI2 and the data page.
* **F5. The Scala.js linker hung once.** In the run of every suite, the link of `cdiJS`'s tests made no progress for 16
  minutes: a thread dump of sbt showed the linker's task waiting on a future and three threads of the global execution
  context spinning in `ForkJoinTask.awaitDone` under `scala.collection.parallel`, 10 minutes of CPU each. The same link
  had passed nine minutes before and passed again afterwards, so it is not caused by this code. It matches no known
  report (searched: Scala.js, scala-parallel-collections, the JDK's `ForkJoinPool` on JDK 25). Recorded so that a
  second time can be recognised: `jstack <pid>` on the sbt process, then stop and rerun the command.

## 6. The other suites

`forms`, `formsJS`, `ssrJS`, `browser-routerJS`, `-viewportJS`, `-controlsJS`, `-formsJS`, `-webauthnJS` and `javafx`
were run in full after the change to the core and the browser, with `Test/testFull`. Every one passes with the counts
it had before UI5:

| Suite | Suites | Tests | Failed |
|---|---|---|---|
| `forms`, `formsJS` | 2 and 2 | 10 and 10 | 0 |
| `ssrJS` | 19 | 102 | 0 |
| `browser-routerJS` | 9 | 43 | 0 |
| `browser-viewportJS` | 3 | 18 | 0 |
| `browser-controlsJS` | 21 | 180 | 0 |
| `browser-formsJS` | 8 | 48 | 0 |
| `browser-webauthnJS` | 4 | 16 | 0 |
| `javafx` | 10 | 43 | 0 |

The first run of the whole list stopped making progress in the link of `cdiJS`'s tests (F5); run again, it passed.

## 7. How to repeat

From PowerShell in the repository, with the family's artifacts in `~/.ivy2/local` (Validation at `e85ce7a` or later):

```powershell
sbt --server "cdi/Test/testFull; cdiJS/Test/testFull; rest/Test/testFull; restJS/Test/testFull"
```

```powershell
$env:LLVM_BIN='C:/Program Files/LLVM/bin'; sbt --server "browser-testsJS/cdiValidate; scanCheck; tier0Check; tier1Check; sampleCheck"
```

```powershell
sbt --server "browser-testsJS/fastLinkJS"; cd npm/browser-tests; $env:EMBER_FIREFOX_CHANNEL='moz-firefox'; node ..\..\node_modules\@playwright\test\cli.js test --project=chromium --project=firefox --reporter=line
```

## 8. Next

With UI5 MS7 is reached: an application can be assembled. The browser track's next phase is UI8 (the rule set, the
guides, the editor's return through ember, the documentation site, the pilot feature, then 1.0); UI6 and UI7 wait for
S3 and S4 (22.2). Each starts on the owner's word.
