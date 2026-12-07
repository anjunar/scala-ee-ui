# Migrating from scalajs-ui 1.1.x

Scala EE UI's browser module is scalajs-ui carried over onto the shared kernel: the components, the DSL, the
controls, the router, the forms and the markup the server sends are the same. What changes is mechanical, and one
Scalafix rule, `ScalaEeUi`, does it. What it cannot decide from the source alone it reports, with its location.

## 1. Before you start

* Scala 3.9.0, sbt 2.1.2, Scala.js 1.23.0.
* The dependencies: `scala-ee-ui-browser` for the core and the DOM, plus the modules you use (`-browser-router`,
  `-browser-viewport`, `-browser-controls`, `-browser-forms`, `-browser-webauthn`), and `scala-ee-ui-ssr` where the
  server renders. State is Scala EE Property; form checks are Scala EE Validation.
* The editor (`ui.editor`) moved to scalajs-ember and returns with ember's port. A page that uses it stays on 1.1.x or
  waits for it.

## 2. Run the rule set

The rule is syntactic: it needs no compile, so it runs on a code base that still compiles against 1.1.x, and again on
one that is half migrated. In `project/plugins.sbt`:

```scala
addSbtPlugin("ch.epfl.scala" % "sbt-scalafix" % "0.14.9")
```

In `build.sbt`:

```scala
ThisBuild / scalafixDependencies += "com.anjunar" %% "scala-ee-ui-rules" % "1.0.0"
```

Then, per project:

```
sbt "scalafix ScalaEeUi"
```

Commit before, and look at the diff after. The rule's warnings are the by-hand list of section 4.

sbt-scalafix remembers the files it has seen. After sources were restored to an earlier state (a `git checkout`, a fresh
copy over an old target), run it with `--no-cache`, or it skips them: `sbt "scalafix --no-cache ScalaEeUi"`.

## 3. What the rule rewrites

| From 1.1.x | To |
|---|---|
| `ui.core.component`, `.statement`, `.di`, `.text`, `.i18n` | `com.anjunar.scalaee.ui.component`, `.statement`, `.context`, `.text`, `.i18n` |
| `ui.core.layout`, `.dsl`, `.document` | `com.anjunar.scalaee.ui.html` |
| `ui.core.render`, `.async`, `.context`, `.request` | `com.anjunar.scalaee.ui.browser` |
| `ui.core.state` | `com.anjunar.scalaee.property` |
| `ui.forms`, `ui.forms.validators` | `com.anjunar.scalaee.ui.forms`, `com.anjunar.scalaee.validation.constraints` |
| `ui.control`, `ui.router`, `ui.viewport`, `ui.webauthn`, `ui.core.remote` | `com.anjunar.scalaee.ui.control`, `.router`, `.viewport`, `.webauthn`, `.control.data` |
| `(using AbstractComponent, Cursor)` | `(using AbstractComponent)` |
| `A ?=> Cursor ?=> Unit` | `A ?=> Unit` |
| `compose(cursor: Cursor)`, `render(this, cursor)` | `compose()`, `render(this)` |
| `cursor.isBrowser`, `isHydrating`, `afterHydration`, `browserUrl`, `asyncContext` | the browser module's `Rendering` functions |
| `afterHydration(() => body)`, `afterHydration(callback)` | `afterHydration { body }`, `afterHydration(callback())`: it takes a block now, and a lambda passed as it was would compile to a value nobody calls |
| `DomCursor.root(e)`, `HydratingCursor.root(t, async)`, `new SsrCursor(async)` | `new DomRoot(e)`, `new HydratingRoot(t, Some(async))`, `new SsrRoot(Some(async))` |
| `Runtime.mount(c, DomCursor.root(e))` | `UiBrowser.render(e)(c)` |
| `Runtime.mount(c, root)` at a root made in place or held in a value in scope | `Runtime.mountRoot(c, root, UiBrowser.environment())`, or `UiServer.environment()` for an `SsrRoot` |
| `Runtime.mount(c, cursor, Some(parent), Some(i))` | `Runtime.mount(c, parent, i)`: the kernel places a child itself |
| `Disposable(f)` | `Subscription.onClose(f)`; where the file already has a `Subscription` of its own, the import keeps the old name, `Subscription as Disposable` |
| A component that declares `tagName` | extends the browser's `ElementComponent`, which keeps the member |
| `observeWithoutInitial(f)` | `onChange((_, v) => f(v))` |
| `addDisposable` | `own` |
| `subscribeBidirectional(a, b)` | `b.bindBidirectional(a)` |
| `input("name")` in a typed form | `input(_.name)` |
| Names that moved on their own (`HydrationBoundary`, `SsrTimeoutException`, `SsrHeadSink`, `DslLayer`, `when`, `foreach`, ...) | their new place |

Imports the rewrites need are added after the file's last import.

## 4. What it reports, and what to do

| Report | What to do |
|---|---|
| A cursor in an explicit parameter list, or used beyond its signature | Remove it; what it gave comes from `Rendering` or from the root |
| `sub`, `before`, `fresh`, `claim…` on a cursor | These have no counterpart: the browser's hosts keep the server's nodes now. Rewrite the code around the component it builds |
| `DomCursor`, `SsrCursor`, `HydratingCursor` used otherwise, `Runtime.mount` at a cursor the rule cannot trace | Boot code: `UiBrowser.render`, `UiBrowser.hydrate`, `UiBrowser.boot` in the browser, `UiServer.renderToString` and `renderToStringAsync` on the server |
| `Runtime.mount` of a child at a cursor's position, `Runtime.contentCursor` | `Runtime.mount(child, parent)` appends, `Runtime.mount(child, parent, index)` inserts |
| A component's `override def dispose()` | `dispose()` is the kernel's and final. Move the clean-up to `override protected def onDispose()`, which runs after the children are disposed: what ran before `super.dispose()` runs later now |
| `ui.core.statement.KeyedChildren` | The core's keyed list is `foreach(items, key)(row)`, a row per key with a holder for its value. A list that is set from outside, or that hands a component to another list, is the application's own (scalajs-ember keeps 1.x's class for its projection) |
| `Runtime.renderToString...` | `UiServer.renderToString(environment)(component)` |
| A given cursor | Remove it; the roots above take its place |
| A computed `tagName` | Keep it if it never changes for an instance; `ElementComponent` reads it once |
| `setAlways` | Property has no write that notifies an equal value. Make the change visible in the value, or use a property with `Equality.never` |
| `dispose()` | On a subscription handle it is `close()`; a component's own `dispose()` stays, but prefer removing it from its parent |
| `I18nRuntime.provide` | A tree's runtime is its root's: give it to the environment at boot (`UiBrowser.environment(i18n)`, `UiServer.environment(i18n)`) and read it with `I18nRuntime.require` |
| `I18nRuntime.managed` | It takes the initial locale now; a URL's is `Router.localeOf(url, routerConfig, i18nConfig)` |
| A name that is gone | The report says why and what replaces it |
| `ui.editor` | Moved to scalajs-ember (see section 1) |

## 5. After the rule

Compile, and expect a short list of errors the rule could not see because they need types:

* `host`, `setAttribute` and `removeAttribute` on a value typed `AbstractComponent`: only an `ElementComponent` has an
  element. Type the value as `ElementComponent`, or read `hostNodeOption` where any component will do.
* `dispose()` on what is now Property's `Subscription`: it is `close()`. The rule reports every `dispose()` call; the
  ones on your own types stay.
* A `HydrationBoundary`'s body takes the boundary as its component and no cursor: mount the replaceable content as the
  boundary's children, and set the boundary's own attributes on it after it is mounted.
* A list's `+=` and `-=` on what is now Property's `ListProperty`, which is final and has its own operations.
* A guard flag around one's own write in an event handler: handlers run in a batch, so the flag is reset before the
  listeners see the write. Write, then `subscription.skipPending()`.
* Holders where 1.x took an uncached view: use `Equality.never` where a listener must see every write.
* The services your pages called through `HttpJson`: declare them as JAX-RS interfaces and call them through
  `scala-ee-ui-rest` (`Calls.call`), so that a component owns the call and it ends with the component.

What does not change: the pages and components as text beyond these lines, the stylesheets, the routes, and the markup
the server sends; a page hydrates as it did.

## 6. How much that is, measured

The documentation site of this repository is 1.1.7's demo carried over this way (`site/`, 65 files). Its port and the
count of what the rule did and what was left by hand are in `docs/ui8/report.md`.
