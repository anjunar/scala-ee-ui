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

A page that a server runs is built again after a restart or a reload. What should still be there then gets a name; in every other
page it is nothing but the property:

```scala
val tab = remembered("customer.tab", Tab.Contacts)      // enum Tab derives Remembered
```

The entries of a form over a model come back by themselves, without passwords. A form that stays open after it was saved says
`Form.saved()`, a field that is nobody else's business `Control.secret()`.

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

## Events (browser)

`onClick` and `on("keydown")` take a handler. A listener that wants only some of the events, or that keeps the browser
from doing what it does by itself, says so with a rule (since 1.2):

```scala
on("keydown", Keys("ArrowDown", "ArrowUp").plain.ignoreInside(EventRule.Fields).prevent) { event => move(event.key) }
on("click", PrimaryClick.prevent) { _ => open() }
declare("submit", EventRule.prevent)
onWindow("keydown", Keys("Escape")) { _ => close() }
```

`plain` leaves shortcuts and what an input method composes alone, `ignoreInside` what happens in a text field inside the
element, `prevent` and `stop` are `preventDefault()` and `stopPropagation()`. A property in place of the rule follows the
page's state. The handler reads `event.key`, `event.shift`, `event.button`, `event.value`, `event.checked` and the like;
`event.raw` is the browser's own event, for code that runs in a browser only.

A rule also says how often: `debounce(300.millis)` tells the last event after a pause, for a search while the user types,
`throttle(100.millis)` one in each interval, and `oneAtATime` none before the last one is done, for a button that pays on a
page on a server.

The same can be written with `preventDefault()` in the handler as long as the page runs in the browser. On a page that
runs on a server the browser has gone on when the handler hears of the event, so there the rule is the only way.

How large an element is and whether anybody sees it, the element tells (since 1.2), first and then whenever it changes:

```scala
div {
  onSize { size => columns.set((size.width / 240).toInt.max(1)) }
  onVisible { isVisible => if (isVisible) loadMore() }
}
```

`component.host` can be asked and told: `measure()` answers with a `Future`, `focus()`, `selectText()`,
`scrollTo(top, left)` and `reveal()` do what they say. All of it works in a page that runs on a server too, where the DOM
is out of reach.

### Charts (since 2.1)

`scala-ee-ui-browser-charts` has lines and bars, alone or in one chart:

```scala
cartesianChart(sales) {                      // a ListProperty[Sale], or any Property of a Seq
  caption = "Revenue and plan by month"
  xAxis(_.month) {}
  barSeries("Revenue", _.revenue) {}
  lineSeries("Plan", _.plan) { curve = Curve.Smooth }
}
```

The chart follows its rows. It is HTML and SVG that the browser lays out by `Chart.css`, a file of the application's like the styles of
the other controls; so a server renders it, and in a page that runs on one a changed bar is a message of some 150 bytes. SVG of your
own is made of `svg`, `path`, `rect` and the others in `com.anjunar.scalaee.ui.svg`.

### Islands (since 1.2)

What another program in the browser draws, an editor, a map, is an *island* in the page: a custom element with
properties and events, of which the page knows nothing else.

```scala
island("sales-map", HeadEntry.module("/maps.js"), HeadEntry.styleSheet("/maps.css")) {
  give("places", places.map(_.asJson))
  on("picked") { event => region.set(event.detail) }
}
```

The page has it the same whether it runs in the browser or on a server. The program loads when the first such element is
there. It may be anybody's custom element, or one of your own in Scala.js, linked as a program by itself:

```scala
@main def maps(): Unit = IslandElement.define("sales-map") { island =>
  val places = island.property("places", "[]")
  island.show(new SalesMap(places, region => island.tell("picked", region)))
}
```

One that the user writes in is a field: `islandInput("note-pad", HeadEntry.module("/pad.js"))(_.note) {}` binds it to a
member of the form's model, and its program calls `island.field(write = () => pad.text)(show = pad.text = _)` once and
`island.changed()` whenever the user has changed something. What the user sees beside the value, where the cursor is for one, it
hands over with `island.view(write)(restore)`: a page on a server that is built again brings the island up anew.

A page on a server that sleeps until it is wanted is not woken by what happens in an island, unless the page listens there: with
`on` at the island, in it or around it. An `islandInput` always is a reason.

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

Where the pages call their services through the JAX-RS client, that preload is a filter, from 1.2 on: `PageAnswers`
(`scala-ee-ui-rest`) sends the answers of the server's calls along with the page. Both sides build the page's client the
same way, with the filter registered:

```scala
// the server, for each page
val answers = PageAnswers.recording("http://127.0.0.1:8080") // where its client calls its own server
UiServer.renderToStringAsync(environment)(new Document(url, client(answers))).map(answers.embedIn)

// the browser
val answers = PageAnswers.inPage()
UiBrowser.boot(dom.document, environment)(new Document(url, client(answers)))(fallback).onComplete(_ => answers.finish())
```

It keeps the GETs whose answers are JSON or text, and each answers one call. The document shows its reader every one of
them, also what no component shows; a call that the server makes with a right of its own belongs to a client without the
filter.

On the JVM a server renders pages on many threads, each page's tree in turns of its own: `environment.executionContext`,
given to the page, keeps its futures in them ([getting started](getting-started.md)).

## Pages and links (browser)

The router renders the page of the current address. From 1.2 on the pages can be a trait, as a REST service is one: a
method per page, with what its address carries as parameters.

```scala
import com.anjunar.scalaee.ui.router.{At, Page, PageContract, QueryValue}

final case class Search(q: String = "", page: Int = 1) derives QueryValue

trait Pages:
  @At("/")                        def products(search: Search = Search()): Page
  @At("/products/:id")            def product(id: Int): Page
  @At("/not-found", status = 404) def notFound: Page

object Pages extends PageContract[Pages]
```

One class makes the pages. A method answers the component once its data is there, and has the `RouteContext` (language,
abort signal, failure) at hand:

```scala
final class ShopPages(api: Api)(using ExecutionContext) extends Pages:
  def products(search: Search): Page = api.find(search.q, search.page).map(new ProductsPage(_, search))
  def product(id: Int): Page         = api.read(id).map(new ProductPage(_))
  def notFound: Page                 = Future.successful(new NotFoundPage(summon[RouteContext].browserPath))

val config = RouterConfig(onFailure = { case _: RouteFailure.NotMatched => Some(Pages(_.notFound).path); case _ => None })
val router = new Router(Pages.routes(new ShopPages(api)), url, config)
```

A link is a call of its page, and so is a navigation:

```scala
routerLink(Pages(_.product(42))) { text("Read on") {} }                  // /products/42
routerLink(Pages(_.products(search.copy(page = 2)))) { text("Next") {} }  // /?q=tea&page=2
Router.navigate(Pages(_.products()))                                      // /
```

Take a page out of the trait, or change what it needs, and every link to it is a compile error. An address whose values
cannot be read (`/products/abc`) is answered as "not found" before a page loads anything.

* Path and query: a parameter named in the path is a segment, `*path` at the end is the rest of the path, every other
  parameter is the query's. An `Option` may be missing, a `Seq` repeats, a parameter with a default stays out of the
  address when a link leaves it out.
* Types: `String`, `Int`, `Long`, `Boolean` and `UUID`; an enum `derives PathValue`, a case class `derives QueryValue`;
  any other type takes a given `PathValue.of(write)(read)` in its companion or the contract's.
* `@At("/products/:id", inside = "products")` renders the page in the `routerOutlet()` of the page `products`.
* `routerLink("https://...")` and routes with a path as text (`Route.view`) stay.
* In a tree with catalogs the addresses begin with the language, `/de/products/42`, and one without it is the default
  language's. `RouterConfig(localeInPath = false)` leaves it out, for a site in one language or one that keeps the
  visitor's language elsewhere; such a site gives its runtime the language to start with and changes it with
  `setLocale`. An address that names a language is read all the same.

**A form that is saved** goes back to the list with `Router.back(Pages(_.products()))`: through the browser's history if it
was opened from there, so that the list is searched and scrolled as it was, and otherwise in place of the form.

**A page that stays while the address changes**, for its tabs or for a part of the application that has its own router, is
`Route.lasting("/orders/*")(load)`: loaded once, it reads the address in `UrlScope.current.get.changes`.

## Where the platforms differ

* The widgets: `div`, `button`, `text` in the browser; `vbox`, `button`, `label` in JavaFX. The view is per platform,
  the view model is shared.
* The events: `onClick` and the DOM's events; `onAction` and JavaFX's.
* The mount: `UiBrowser.render`, `UiBrowser.boot`, `UiServer.renderToString`; `FxRuntime.launch`, `FxRuntime.mountRoot`.
* The thread: the browser has one; JavaFX's tree runs on the FX thread, and setters check it. Work that finishes on
  another thread comes back through the environment: `environment.executionContext` for futures, `environment.dispatcher` for tasks.
