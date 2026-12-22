# The concepts

What every platform of Scala EE UI shares, and where the platforms differ. The design behind it is
`docs/ARCHITECTURE.md`; this page is the user's view.

## One kernel, several platforms

| Module | What it is |
|---|---|
| `scala-ee-ui-core` | The kernel: components, their tree and lifetime, the DSL layer, statements, context, i18n. No platform code; it runs on the JVM, on Scala.js and on Scala Native |
| `scala-ee-ui-browser` | The DOM's elements and events, client rendering, hydration (Scala.js; from 1.2 on also the JVM, for the server's rendering) |
| `scala-ee-ui-ssr` | Rendering the browser tree to HTML on Node.js, and from 1.2 on on the JVM and in a native image |
| `scala-ee-ui-browser-router`, `-viewport`, `-controls`, `-forms`, `-webauthn` | The browser's router, windows and notifications, controls (tables, grids, lists, calendar, combo box), forms, WebAuthn |
| `scala-ee-ui-forms` | Forms without a platform: controls, bindings, conversion, checks from Scala EE Validation |
| `scala-ee-ui-cdi`, `scala-ee-ui-rest` | Beans from Scala EE CDI in the tree; calls through the JAX-RS proxy client, owned by a component |
| `scala-ee-ui-javafx`, `-javafx-controls`, `-richtext`, `-terminal` | JavaFX's nodes and controls on the same kernel |

State is not part of Scala EE UI: it is Scala EE Property (`com.anjunar.scalaee.property`), which the kernel binds to.

## Components

A component is a class whose `compose()` builds its children once. The DSL adds children to the component in scope:

```scala
final class Greeting(name: ReadOnlyProperty[String]) extends ElementComponent {
  val tagName = "section"

  override def compose(): Unit =
    render(this) {
      heading(2) { text("Hello") {} }
      paragraph { text(name.map(n => s"Welcome, $n")) {} }
    }
}
```

* `ElementComponent` (browser) is a component with its own element, named by `tagName`. `AbstractCustomComponent`
  (core) is a component without one: its children go where it is placed. JavaFX's components are nodes.
* `render(this) { ... }` opens the component's scope; a factory such as `paragraph { ... }` creates a child and opens
  its scope in turn. A block is a context function: inside it, `summon[AbstractComponent]` is the component being
  built, and attribute setters such as `classes = Seq("card")` apply to it.
* `child(new Greeting(name)) {}` places a component of your own; its block can set attributes on it as on any other.
* A page can also be a function with a `(using AbstractComponent)` parameter, as the site's pages are
  (`LandingPage.render(books)`): it adds to whatever component calls it.

## State and holders

A setter that takes a value also takes a holder (`ReadOnlyProperty`) and keeps the target in step with it while the
component lives:

```scala
val count = Property(0)
val label = count.map(n => s"Count: $n")          // a derived holder
val total = computed { price() * quantity() }    // reads inside computed are tracked
text(label) {}
```

Writes inside one event handler are batched: listeners see the end state once. Lists, sets and maps have their own
holders (`ListProperty`, `SetProperty`, `MapProperty`), which the statements below render incrementally.

## Statements

Control flow is a component too, so that what it shows comes and goes with its lifetime:

| Statement | Shows |
|---|---|
| `when(active) { ... }` | its block while `active` is true |
| `whenElse(active) { ... } { ... }` | one block or the other |
| `foreach(list) { item => ... }` | one block per element of a `ListProperty`, moved and removed as the list changes |
| `foreach(items, key) { item => ... }` | a block per key of a `Seq` held by a property; the block receives the element's holder |
| `foreachIndexed`, `foreach(set)`, `foreach(map)` | the same over indexes, sets and maps |
| `dynamic(value) { v => ... }` | a block rebuilt whenever `value` changes |

They are in `com.anjunar.scalaee.ui.statement` and the same on every platform.

## Lifetime

A component is composed once, lives while it is mounted, and is disposed when its parent removes it or its root
unmounts. Everything it starts belongs to it: bindings made by the DSL, `own(subscription)` for your own listeners and
timers, calls of the REST module (`Calls.call`), which are cancelled with it. `onDispose()` is the last hook. There is
no `dispose()` to call by hand on a child: remove it, and its subtree goes with it.

## Context

Values for a subtree, without passing them down:

```scala
val CurrentUser = Context.create[User]("currentUser")

CurrentUser.provide(user)        // in a parent's compose
CurrentUser.require              // in any descendant
CurrentUser.inject               // Option, when it may be missing
```

The router, the theme, the request of a server render and the CDI container reach a tree this way.

## The environment

Each root runs in a `UiEnvironment`: the UI thread's dispatcher, the error handler for asynchronous failures, and the
i18n runtime. The browser's is `UiBrowser.environment(i18n)`, the server's `UiServer.environment(i18n)`, JavaFX's
`FxEnvironment()`. A component reads it as `environment`; it is the reason the kernel needs no global state, and why
several roots, or several server renders at once, do not see each other.

## Text and i18n

Messages are written in the source language with the `i18n"..."` interpolator and translated in catalogs:

```scala
button(i18n"Increment") { onClick(_ => count.set(count.get + 1)) }
```

A message's text is a holder: when the runtime's locale changes, every text follows. The site's
`site/src/main/scala/app/i18n/` shows catalogs per page and their registration.

## Rendering on the server and hydration (browser)

The server renders the same tree to HTML (`UiServer.renderToStringAsync`), waiting for the futures it starts. The
browser then hydrates: it builds the same tree and claims the server's nodes instead of creating new ones
(`UiBrowser.boot`). Code that must only run in the browser asks `Rendering.isBrowser`; work that must wait until the
page is live goes into `Rendering.afterHydration { ... }`. A route preloads what its page shows, so that the hydrating
browser finds the data the server used and requests nothing again.

On the JVM a server renders pages on many threads, each page's tree in turns of its own: `environment.executionContext`,
given to the page, keeps its futures in them ([getting started](getting-started.md)).

## Where the platforms differ

* The widgets: `div`, `button`, `text` in the browser; `vbox`, `button`, `label` in JavaFX. The view is per platform,
  the view model is shared.
* The events: `onClick` and the DOM's events; `onAction` and JavaFX's.
* The mount: `UiBrowser.render`, `UiBrowser.boot`, `UiServer.renderToString`; `FxRuntime.launch`, `FxRuntime.mountRoot`.
* The thread: the browser has one; JavaFX's tree runs on the FX thread, and setters check it. Work that finishes on
  another thread comes back through the environment: `environment.executionContext` for futures, `environment.dispatcher` for tasks.
