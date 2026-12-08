# E-UI17 — 1.1, A-U2: a server render in Javet as the Anjunar stack hosts it, and its async context

Kind: experiment, 2026-12-08. ARCHITECTURE 12.3, 12.6. The request: A-U2 of the Anjunar stack plan
(`IdeaProjects/ANJUNAR-STACK-PLAN.md`, approved by the owner on 2026-12-08): "SSR in Javet: run the SSR bundle once
inside Javet as the stack hosts it; decide between the patched `fetch` and passing origin and headers into the bundle".
The stack audit (`IdeaProjects/ANJUNAR-STACK-AUDIT.md` 6.8) had found no run in Javet recorded and no member that says who
hosts the SSR runtime.

Setup: Windows 11, Oracle GraalVM 25.3.4.1 (JDK 25.0.4.1), sbt 2.1.2, Scala 3.9.0, Scala.js 1.23.0, Javet 6.0.4 with
`javet-node-windows-x86_64-i18n` (Node.js 26.13.1, V8 14.6.202.34, ICU 78.3); Node.js 26.4.0 for the suite. The lab is
`IdeaProjects/_stack/lab/ssr-in-javet` (its `README.md` and two logs), a scratch build against `~/.ivy2/local`; it read
the stack and changed nothing there.

## 1. The lab

* **The host** is the stack's (`anjunar-stack` at `69a31024`, `application/backend/.../ssr/SsrNode.scala`) reduced to one
  thread: Javet's Node, the host script copied verbatim (`SsrNode.HostScript`), each bundle compiled and evaluated as a
  module of its own as `SsrNode.compile` does, the event loop turned with `await(RunNoWait)`. The host script keeps each
  page's request in an `AsyncLocalStorage`; its `fetch` allows GET and HEAD to `/service` on the page's public origin
  only, sends them to the API origin and sets the page's cookie, language, user agent and tenant headers itself. Left
  out: the watchdog, the heap guard, the rebuild, the queue of tasks.
* **Variant B** of the host passes the page's headers into the bundle as a sixth argument of `render`, and its `fetch`
  reads nothing of the page.
* **The bundle** has the stack's export, `render(path, assets, application, publicOrigin, userAgent)`, and renders a page
  whose data comes through the JAX-RS client of the render's request, a `@Singleton` producer with `RenderRequestFilter`
  as the sample's `TaskBeans`, on CDI with `RenderScopes`. On a "shared" path the page first waits for a value every
  render shares: a `@Singleton` bean that loads the site's settings once.
* **The service** on loopback answers each user's tasks by the cookie (three users 150 ms late) and the settings after
  300 ms, and records each call with the cookie's user.
* Each scenario starts eight users' pages at once in a new Node with a freshly loaded bundle; with the shared value the
  first page starts 60 ms before the others, so that the value is still pending when they ask for it.
* The bundle was linked (`fastLinkJS`, ES module) against UI 1.0.0 (9.46 MB) and against UI 1.1.0-SNAPSHOT of `6a7efea`,
  published locally for it, with JAX-RS and the mapper at 1.1.0-SNAPSHOT (9.86 MB).

## 2. Results

| Scenario | UI 1.0.0 | UI 1.1 |
|---|---|---|
| 1. Stack host, the render's request left empty: relative addresses, which the host resolves | 8 of 8 pages their user's | 8 of 8 |
| 2. Stack host, `RenderRequest.begin(publicOrigin, Nil)`: absolute addresses on the public origin | 8 of 8 | 8 of 8 |
| 3. Stack host, as 2, after the shared value | **1 of 8**: seven pages show the first user's tasks; the service saw eight task calls, all with the first user's cookie | 8 of 8 |
| 4. Stack host, as 3, each task run in its first turn's async context by the lab's own dispatcher | 8 of 8 | 8 of 8 |
| 5. Variant B, the headers into the bundle | 8 of 8 | 8 of 8 |
| 6. Variant B, after the shared value | 8 of 8 | 8 of 8 |

Cost, in the second runs of both bundles: loading the 9.5 MB bundle took 123 to 147 ms; on a warm bundle the first page
took 108 and 110 ms, the next forty a median of 4.7 ms on 1.0.0 (3.5 to 6.5) and 5.0 ms on 1.1 (3.8 to 7.8). An earlier
run on a busier machine took 188 to 749 ms to load, 231 ms for the first page and a median of 26 ms after it, with the
same pages right and wrong.

**Why scenario 3 fails on 1.0.0.** A JavaScript promise continues in the async context of the code that registered it;
a Scala future runs its callbacks through its execution context when it completes, and Scala.js's queue puts each
callback into a promise job registered at that moment. The pages that waited for the shared value continued in the
context of the page whose call completed it, and the host's `fetch` took that page's headers. CDI's request was right in
every page, because `RenderScopes` restores the render's snapshot in each task (12.3); the host's store is not CDI's and
was not restored. The same holds for any host that keys a page by `AsyncLocalStorage`, and for the stack's current
renderer on scalajs-ui 1.x, whose continuations are Scala futures as well. A search of the stack's frontend for futures
kept across renders found four, all loaders of the browser or held per form; the exposure there is a value that would be
shared and pending on the server, which nothing prevents.

## 3. The change of 1.1 (`6a7efea`)

`UiServer.renderToStringAsync` captures `AsyncLocalStorage.snapshot()` of the turn that calls it, where Node.js offers it
(`process.getBuiltinModule`, Node.js 22.3 and 20.16 on), and runs every task, timer and continuation of the tree's
dispatcher inside it (`ssr/.../AsyncContext.scala`). With `RenderScopes` the two wrappers nest: the render's CDI snapshot
inside its async context. A browser and an older engine get the environment unchanged. `AsyncContextSpec` (`ssrJS`,
Node.js 26) renders three pages started in three contexts that wait for one value completed in a fourth: each page sees
its own context; without the change two of its four tests fail, with every page seeing the completer's context. The
suites of `ssrJS` (104 tests), `cdiJS` and `restJS` pass.

## 4. The decision

Both ways of setting a page's headers work once the render keeps its async context (scenarios 3 to 6). The stack's way
stays: its `fetch` sets them. It enforces what a bundle cannot enforce against its own code (GET and HEAD, `/service` on
the own origin, the page's calls aborted at its end, a time limit per call), it keeps the cookie and the tenant's internal
token out of a bean every component can inject, and the call the Java side makes keeps its signature. The bundle passes
the public origin and no headers, `RenderRequest.begin(publicOrigin, Nil)`: its addresses are then absolute and
`RenderRequestFilter`'s rule of the own origin applies, so the same bundle also runs on a host that does not resolve
relative ones. ARCHITECTURE 12.6 records it as a proposal for the stack's phase D; the owner had delegated what is not
hard ("Kläre so viel wie möglich selbst"), and may overrule it.

Not shown: the stack's own pages and its `fullLinkJS` bundle, the host's watchdog, heap guard and rebuild, Javet on Linux.
The wire format against the stack's server is A-U3.
