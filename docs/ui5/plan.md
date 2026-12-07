# Phase UI5: working plan

| | |
|---|---|
| Status | In progress, 2026-12-07. A working note, not a report; `docs/ui5/report.md` will be the report |
| Order | the owner, through the coordinator: drive scala-ee-ui, with the JAX-RS proxy client for scala-ee-ui; UI5 after UI4 ("dann mal weiter"). Local commits and `publishLocal` without asking; nothing is pushed |
| Exit (22.1) | As 2.0's U4 and U5: a page whose services are beans, rendered on the server and hydrated; the data pages call through the client |

## Where the design comes from

2.0's sections 9 and 10 (scalajs-ui, `architecture/2.0/ARCHITECTURE.md`, only read) decided what a UI adds to the
family's client and container; 11.2, 11.4 and 12.3 of this document move it below the platforms. U0 showed how
interleaved server renders keep their request contexts apart (E-UI8, F18: the render's execution context runs every
continuation inside the snapshot its first turn captured, and that first turn runs inside an empty snapshot). JAX-RS
11.3 to 11.7 say what the client gives: proxies over `@RestClient` traits, `rx()`, `Cancellation`, filters that run in
the caller's turn, the exception of a status with its response buffered, and a CDI module (11.7) that is not built yet.

| 2.0 | Here |
|---|---|
| `scalajs-ui-cdi`: root support, `inject`, the scopes of a render, the container's validator and resolver for the forms (10.2) | `scala-ee-ui-cdi` (`cdi/`, JVM and Scala.js), package `com.anjunar.scalaee.ui.cdi` |
| `scalajs-ui-rest`: calls in a component, form sessions, remote lists, the render's request, failures (9.3) | `scala-ee-ui-rest` (`rest/`, JVM and Scala.js), package `com.anjunar.scalaee.ui.rest` |
| `AsyncRenderContext` knows a render's futures (12.3) | the core's `PendingWork`, which the browser's render roots implement |

## Decisions (each goes into the report)

* **D1. The container is a context value.** `Cdi.provide(container)` puts the container (an `Instance[Any]`, which
  `SeContainer` is) on a component, usually the root, with the `FormSupport` its beans make (D3); `inject[T]` finds it
  through the tree and selects `T`. An unsatisfied or ambiguous lookup throws at once and names the type and the
  component. Components stay outside the container (2.0, ADR-U06).
* **D2. Two kinds of root scope.** `RootScope.page(container)` activates a request context in the current turn and
  leaves it bound: the browser's page is one request (2.0, 10.3), and so is a desktop application's UI thread. A server
  render gets its own (`RenderScopes.begin()`): its first turn runs inside an empty snapshot that `RenderScopes`
  captured when it was made, activates a request context there and captures the render's snapshot; its dispatcher and
  execution context run every task inside that snapshot, and `close()` ends the request inside it. That is U0's
  verified shape (E-UI8), now the framework's. A `begin()` whose empty snapshot is not empty fails, since a render would
  then join another request (F18).
* **D3. The forms take their support from the container.** `Cdi.formSupport(container)`: the `Validator` bean if there
  is one, a `PropertyResolver` bean or else a resolver of its own, every `MessageCatalog` bean. Validation's factory must
  read Property's logical values for live validation (UI4, D3), so the module declares a `ValidatorFactoryCustomizer`
  bean that sets `PropertyValueAccess`. It reads plain members as they are, so a server's validation of plain models is
  unchanged.
* **D4. Pending work is the core's.** A server render waits for a call, a hydration stays open until it completes (12.3).
  The neutral REST module cannot name the browser's `AsyncRenderContext`, so the core gets `PendingWork`: a root host
  that waits implements it, `PendingWork.of(component)` finds it through the root. The browser's render roots implement
  it with their `AsyncRenderContext` (6.6: what a kind of root adds belongs to the root).
* **D5. A call belongs to a component.** `Calls.call(c => api.read(id, c))(result => ...)`: the start function gets a
  `Cancellation` (JAX-RS 11.4), which a trait's method takes as a parameter that is not sent, or which a call without
  one ignores; disposing the component cancels the call and fails its future with the client's `CancelledException`. The
  continuation runs on the tree's UI thread in a batch (the environment's execution context, which re-dispatches on the
  JVM, 11.4), and the render waits until the continuation has run, so its changes are in the markup. `Calls.callTry`
  takes the `Try`. A component holds one set of its live calls, not a subscription per call.
* **D6. A newer call supersedes.** `Latest` cancels its previous call when it starts the next: a search typed past, a
  list reloaded (2.0, 9.2). A remote list's REST loader is the controls' `RemoteLoader` over such calls; it needs no type
  of this module, so the controls stay free of HTTP (UI2, D11).
* **D7. The render's request is a request-scoped bean.** `RenderRequest` holds the incoming request's origin and the
  headers a call carries on (the cookies, the language). The render's first turn fills it; `RenderRequestFilter`, a
  client request filter, reads it in the caller's turn (JAX-RS 11.4): it makes a relative address absolute against the
  origin, which only a server render needs, and copies the headers. In a browser the request is empty and the filter
  does nothing, since the browser sends its own cookies (2.0, 9.6).
* **D8. The client and its proxies are produced by the application.** JAX-RS's `scala-ee-jax-rs-client-cdi` (its 11.7)
  is not built; until it is, an application's producer makes the client with the filter and the proxies of its
  `@RestClient` traits. Nothing of this module depends on that choice.
* **D9. A form session sends whole documents until the mapper's J6.** `FormSession(model, mapper, view)` keeps a baseline
  document; `isChanged` compares, `submit(send)` sends the document through the view as an owned call, merges the answer
  into the model (holders keep their identity, 2.0, 9.4), resets the baseline and clears the form's server violations;
  `reset()` merges the baseline back. A refusal whose problem document carries `errors` (JAX-RS 11.6, the mapper's
  14.3) fails with a `ServerViolationException` and is routed to the form. The `always` view of 2.0's 9.5 matters only
  for difference documents and comes with J6 (A-U8).

## Steps

1. Core: `PendingWork`, `Context.local`; the browser's roots implement `PendingWork`.
2. `scala-ee-ui-cdi`: `Cdi`, `inject`, `RootScope`, `RenderScopes`, the customizer; suites on the JVM and Node.js, the
   interleaved renders of E-UI8 as a suite on the headless backend.
3. `scala-ee-ui-rest`: `Calls`, `Latest`, `RenderRequest`, `RenderRequestFilter`, `FormSession`, the server's
   violations; suites with an engine of the client's SPI that answers in a later turn, on the JVM with a UI thread of
   its own.
4. The sample's data page: `TaskPage` in `sample/web`, its beans (the request's board, the proxy of `TaskApi`), the
   server render with a render scope per request on Node.js, the hydration with the page's scope, and
   `npm/browser-tests` serving `/api/tasks` per user; the Playwright suite: the user's tasks rendered and hydrated with
   no structural mutation, add, done and remove through the client, interleaved renders of two users.
5. Report, architecture draft 0.10, memory.
