# Changelog

Scala EE UI follows semantic versioning from 1.0.0 ([docs/compatibility.md](docs/compatibility.md)).

## 2.1.0 (2027-01-02)

- **Charts** (`scala-ee-ui-browser-charts`, `scala-ee-ui-charts`, both new): `cartesianChart(sales) { xAxis(_.month) {}; barSeries("Revenue", _.revenue) {} }`
  shows a list or any `Property` of a `Seq` as bars, as lines (`lineSeries`), or as both in one chart, and follows it. The type of the x values makes
  bands of texts, a line of numbers or one of time. The chart is HTML and SVG that the browser lays out, so it is the same from a server, in the browser
  and in a page of Scala EE Remote, where a changed bar is a message of some 150 bytes. Its tooltips need no program, the arrows lead from place to place,
  and a screen reader hears the values. The layout and the look are `Chart.css`, a file the application takes over like the other styles
  (ARCHITECTURE 12.10, [concepts](docs/guide/concepts.md)).
- **SVG's elements** (`scala-ee-ui-browser`, package `ui.svg`): `svg`, `g`, `path`, `rect`, `circle` and `line` as components, and `SvgElement` for one of an
  application's own. A node made in the browser is SVG's then; until now it was HTML's of that name, and showed nothing (ARCHITECTURE 12.1).

## 2.0.1 (2026-12-28)

- Bring the form-registration cleanup and server-rendered island event declarations from the parallel 1.5.0 release into the 2.0 line.

## 2.0.0 (2026-12-28)

- Add immutable value bindings for case-class forms, nested and optional paths, owned arrays and contextual live validation.

## 1.5.0 (2026-12-26)

- **A form keeps nothing of a control that it has refused** (`scala-ee-ui-browser-forms`, `scala-ee-ui-forms`). A field, a field set, a part of
  a form or its rows whose mounting failed, since the model has no such member or cannot be validated, stayed among the form's controls and
  could go on writing into the model. With a `PageMemory` the form then failed whenever it was asked what the user has entered, so that nothing
  was remembered any more; in a page of Scala EE Remote that shows its user a failure it did so without an end.
- **A server render says which islands the page listens to** (`scala-ee-ui-ssr`): `data-ui-hears` at the island's element, with the events that
  the page listens for around it, or `*` where it listens to the island itself. Scala EE Remote wakes a sleeping page by that, and leaves it
  asleep where an island is its program's alone. An island that nobody listens to has the markup that it had.

## 1.4.0 (2026-12-24)

- **Addresses without the language** (`scala-ee-ui-browser-router`): with `RouterConfig(localeInPath = false)` the router writes `/about` where it
  wrote `/de/about`, in links, in the browser's history, in `hrefFor` and `localizedPath`, for a site in one language or one that keeps the
  visitor's language elsewhere. Until now an application with an i18n runtime could not do without: a page opened at `/about` went on at
  `/de/...` with the first click. An address that names a language is still read. Without the setting nothing changes.

## 1.3.0 (2026-12-23)

- **A page on a server may have its lists' places kept in its browser** (`scala-ee-ui-browser`, `-browser-controls`): a render root whose
  tree can ask for the browser's cookies has `tableView`, `virtualList` and `dataGrid` with `crawlable` begin where the last visit
  ended, as in a page of the browser's own. Scala EE Remote's earlier design, which is its base again, does.
- **The nodes of a server render can be built on** (`scala-ee-ui-ssr`): `SsrHostElement` and `SsrTextNode` are open, for a tree that lives
  on and notes what changes (ARCHITECTURE 16.11). What they open to it is the family's own (`private[ui]`), and a server render is what it was.
- **A list on a server that ends before the place its browser is at shows its last rows.** Where the rows were higher than thought it stood
  some rows above the end until now, and Firefox and WebKit showed that.
- **A table from right to left in a page on a server begins at its right edge**, and not at its last columns.
- **`scala-ee-ui-remote` and `scala-ee-ui-remote-testkit` are published no more.** 1.2.0 is their only version, for Scala EE Remote 0.9.0,
  and an application that has these stays with 1.2. What comes after 0.9 has a backend of its own under the same package and names, so
  the two must not be on one class path (ARCHITECTURE 16.11).

## 1.2.0 (2026-12-23)

- **A page that runs on a server** (`scala-ee-ui-remote`, new, the first part of Scala EE Remote): the same components are
  mounted on the JVM, each turn of the page writes what it changed as one small batch, and a player of 33 KB shows it in
  the browser. It goes on over another connection where it was, and nothing is lost or done twice. Scala EE Remote carries
  the messages (ARCHITECTURE 16.2, 16.4).
- **Islands** (`scala-ee-ui-browser`, `-browser-forms`): `island("sales-chart", HeadEntry.module("/charts.js")) { … }` is an
  element that a program of its own fills in the browser, with `give` for its properties and `on` for its events, in every
  page and also in one that runs on a server; `islandInput` is one as a field of a form. `IslandElement.define` is the
  program's side in Scala.js ([concepts](docs/guide/concepts.md), ARCHITECTURE 16.8). `UiEvent.detail` is the text that an
  event of an element's own brings, `HeadEntry.module` and `HeadEntry.styleSheet` are new.
- **A page on a server in a test** (`scala-ee-ui-remote-testkit`, new): `Screen` shows such a page without a browser and does what a
  user does, `screen.field("Name").enter("Ada")`, `screen.button("Save").click()`. Scala EE Remote's test kit connects the two
  (ARCHITECTURE 16.9).
- **Styles of elements work under `style-src 'self'`** (`scala-ee-ui-browser`): a page in the browser sets them by the style's own
  interface instead of the attribute, which a strict policy refuses.
- **Windows are dragged with a finger** (`scala-ee-ui-browser-viewport`): the header and the handles of a window say `touch-action: none`. Without a
  style sheet that said it, the browser took the finger for one that scrolls the page.
- **The first click into a scrolled table selects the row that was clicked.** The focus that the click brings scrolled the
  table to its focused row, the first one, before the click was over, and nothing was selected. Now only a focus that a key
  brings does that.
- **A virtual list with `crawlable` that is mounted without a server render** goes to where the last visit ended.
- **The router says why a route could not be loaded**: where no error route takes a failure, the fallback shows the
  visitor nothing of it, and the page's error handler gets the error. Until now it was lost.
- **Another search begins with its first row** (`scala-ee-ui-browser-controls`): `RemoteListProperty.reload` with another query brings a table, a list or a
  grid back to its top, and to its first page if it pages. A reload of the same query stays where it is, as before. A source of one's own says it with
  `RemoteListDataSource.isOtherQuery`.
- **Fixed: windows in a viewport without a position** (`position: static` in an application's style sheet) were put as far off as the viewport
  is from the top of the page.
- **Fixed: each server render left some 700 bytes behind** (`scala-ee-ui-cdi`): the container kept the controller of its request until the
  server ended. `RootScope.page` and `RenderScopes.begin` give it back now.
- **Tables, windows and menus on a page on a server** (`scala-ee-ui-browser-controls`, `-viewport`, `-forms`): `tableView`,
  `virtualList` and `dataGrid` scroll and load as in a browser, columns are made wider, moved and fitted, windows
  dragged and made larger, all of it in the browser while the pointer moves. The keyboard, the editors of a table's cells, the
  column menu, `comboBox` and `calendar` work there too (ARCHITECTURE 16.7).
  One that nobody gave a height, and that the window scrolls, has the rows that the window shows. The rows of a screen more on
  either side are there before anybody scrolls to them.
- **What an element tells and does** (`scala-ee-ui-browser`): `onSize { size => … }`, `onVisible { isVisible => … }`,
  `component.host.measure()`, `focus()`, `selectText()`, `scrollTo(top, left)` and `reveal()`, in a page of the browser's own
  and in one that runs on a server ([concepts](docs/guide/concepts.md)).
- **A table's rows and cells are lighter**: the table tells them what concerns them, and they no longer follow it each by
  itself. On a server, a page with 50 rows takes 1.0 MB where it took 2.5.
- **Fixed: the keys of `calendar`** left the focus on the wrong day when they led into another month, and **the menu of a
  table's columns** did not take the focus when it opened.
- **A table that loads asks for the missing rows only.** It asked again for the ones it had beside them and made them a second
  time, a moment after they had appeared. A `RemoteLoader` gets other values of `index` and `limit` than before.
- **The pager is left out where a page on a server has one page of rows or none.**
- **A page on a server goes to addresses** (`scala-ee-ui-remote`): its router drives the browser's address, history and
  scrolling, its `DocumentHead` the title and the head of the document, and it has the browser load a file
  (`LivePage.download`). `PageFrame` says what becomes of it where the page is shown (ARCHITECTURE 16.5).
- **`Router.back`, and routes that keep their page** (`scala-ee-ui-browser-router`): `Router.back(path)` leaves a form for
  the list it was opened from, searched and scrolled as it was, or replaces it where it was opened from elsewhere.
  `Route.lasting("/orders/*")(load)` loads one page for all addresses below it, which follows the address in
  `UrlScope.changes` ([concepts](docs/guide/concepts.md)).
- **A page remembers for the one that follows it** (`scala-ee-ui-core`, `-forms`, `-browser-forms`): where a page's root has a
  `PageMemory`, as with Scala EE Remote, a form over a model gives what was entered and not saved to the form of the page that is
  built again, and says so in the form; `remembered("customer.tab", Tab.Contacts)` does it for any other value. A record that has
  changed meanwhile is shown as it is, and the user decides. Passwords, codes and card data stay out, as does what says
  `Control.secret()`. `form("name", model)` tells two forms over one type apart, `Form.saved()` is for one that stays open. In
  every other page nothing changes ([concepts](docs/guide/concepts.md), ARCHITECTURE 12.9, 16.6).
- **The pager speaks the page's language** (`scala-ee-ui-browser-controls`): "Previous", "Next", "No items" and "Page 1 of 3" are
  `i18n` messages, `PagingTexts.translations` has them in German. Without a translation they are what they were.
- **Listeners say beforehand what they want** (`scala-ee-ui-browser`): `on("keydown", Keys("ArrowDown").plain
  .ignoreInside(EventRule.Fields).prevent) { … }`, `on("click", PrimaryClick.prevent) { … }`, a rule that follows a
  property, `declare("submit", EventRule.prevent)` without a handler, and `onWindow`. The browser prevents and stops at
  once, which a page that runs on a server needs; `UiEvent` tells key, modifiers, button, position, value and checked
  without the browser's types. `debounce`, `throttle` and `oneAtATime` say how often. `on(name) { … }` with `preventDefault()` stays as it was for pages in the browser
  ([concepts](docs/guide/concepts.md), ARCHITECTURE 16.3).
- **Keyboard, router links, sorting and form fields without a browser's event**: `tabs`, `carousel`, `calendar`, the
  pager, `comboBox`, a table's header, `routerLink`, `drawer`, `overlay`, `form` and `input` run on a page on a server too.
  A key or click inside a field keeps its meaning only when that field is inside the control: an element around the
  control that matches no longer counts.
- **Lists turn their pages without a browser**: a `tableView`, `virtualList` or `dataGrid` on a page that a browser
  shows and a server runs loads and shows the page asked for, by the pager, by `pageIndexProperty` and by
  `pageSizeProperty`. `Rendering.isLive` tells a component whether its handlers run, `isBrowser` whether there is a DOM.
- **The answers a page was rendered from travel with it** (`scala-ee-ui-rest`): `PageAnswers`, a filter of the JAX-RS
  client, keeps what the calls of a server render were answered, `embedIn` puts it into the document, and in the browser
  `PageAnswers.inPage()` answers the same calls from there while the page is taken over. No request goes out twice, and
  the pages' code does not know of it ([concepts](docs/guide/concepts.md), ARCHITECTURE 12.8).
- **Pages as a contract, links as calls** (`scala-ee-ui-browser-router`): the pages of an application are a trait,
  `@At("/posts/:slug") def post(slug: String): Page`, with `object Pages extends PageContract[Pages]`. A link is a call
  of its page, `routerLink(Pages(_.post(slug)))`, also in `navigate`, `replace`, `hrefFor` and `localizedPath`; the
  router's table comes from an implementation, `Pages.routes(new BlogPages(api))`, whose methods get the typed values of
  the address. A link to a page that is not there, a missing or wrong value and a page without an implementation do not
  compile. `PathValue` and `QueryValue` say how a type stands in an address, an enum and a case class derive them. Routes
  and links as text stay ([concepts](docs/guide/concepts.md), ARCHITECTURE 12.7).
- **Pages rendered on the JVM**: the browser's modules (`scala-ee-ui-browser`, `-ssr`, `-browser-router`, `-viewport`,
  `-controls`, `-forms`, `-webauthn`, `-testkit`) are built for the JVM too. A server on the JVM, or its GraalVM native
  image, renders the pages itself, many at once, with the markup that Node.js writes, and the browser hydrates it. A
  page's sources need no change; its own futures get `environment.executionContext`
  ([getting started](docs/guide/getting-started.md), ARCHITECTURE 12.5).
- **Trees share no reactive value**: many forms that a server on the JVM renders at once no longer break each other. The
  locale of `I18nRuntime.Identity` and the empty violations of a control were holders that all trees registered with, from
  several threads (ARCHITECTURE 12.5).
- **`UiDispatcher.turn`** runs code as a turn of a tree's UI thread, for code that changes a tree from outside. Mounting
  and unmounting a root take a turn themselves.
- **`UriComponent`** (`scala-ee-ui-browser`) encodes and decodes a part of a URL as JavaScript's `encodeURIComponent`
  does, on both platforms.
- **A dependent bean dies with its component**: `inject[T]` destroys a `@Dependent` bean, with its `@PreDestroy` and
  its own dependents, when the component that injected it is disposed. 1.1 left it to the container until the page or
  the server render ended, so a helper of a closed window or form kept its resources that long.
- **No paths of the build in a program**: the position of an `i18n` message names its source file without the path. Until
  now every message carried the file's whole path into the browser's program, and with it the name of the directory, and
  often of the person, that built it.

## 1.1.1 (2026-12-18)

- **An icon for every window** of a JavaFX application: `FxRuntime.applicationIcons` (and `launch(..., icons = ...)`)
  gives every window, dialogs included, the application's icon in several sizes; a window with icons of its own keeps
  them.

## 1.1.0 (2026-12-13)

- **Translations** fall back as in scalajs-ui 1.1.7: a text without an entry for the tree's locale or its parents
  shows its English entry, then its source text. 1.0.0 fell back to `I18nConfig.defaultLocale` first, so a German
  site's English pages showed German wherever a text had no English entry (`I18nRuntime`, the forms' messages).
- **Fields written by name** bind to a value the model may lack, an `Option` of the control's own type (as an ORM
  model holds a nullable column or an optional embedded value): `None` shows as the control's empty value, no nested
  model for a sub-form and empty text for a text field, and that value reads back as `None`, blank text too. 1.0.0
  refused the pairing, since the types differ.
- **The server render refuses what the browser's DOM refuses** (the family's security review of 2026-12-12): an
  element's or attribute's name with a character that ends it throws an `IllegalArgumentException`, a style whose name
  or value is not one declaration is left out, and a comment's text cannot end the comment. 1.0.0 wrote them into the
  markup as they were; it matters where an application takes a name or a style value from its users' data.
- **JSON-LD in the document head** has every `<` as its Unicode escape, the same JSON: 1.0.0 escaped `</` only, and
  text with `<!--` and `<script` in it kept the script element open past its end.
- **JavaFX on every platform**: the POMs of `scala-ee-ui-javafx` and its siblings name OpenJFX without a platform. 1.0.0
  named the Windows JARs beside them, so an application on Linux or macOS got those too.

## 1.0.0 (2026-12-08)

The first release, for Scala 3 on the JVM and Scala.js, on Scala EE Property, Reflection, Validation, CDI, the JSON
Mapper and the JAX-RS client. What it contains is described in [`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md); the
reports of phases UI0 to UI8 in `docs/ui<n>/` record how each part was built and verified. It is scalajs-ui 2.0 for the
browser and scala-jfx's successor for the desktop: both are carried over onto one kernel, not reimplemented.

- **The kernel** (phase UI1, `scala-ee-ui-core`, `scala-ee-ui-testkit`): components, the runtime, hosts, slots, detached
  children and cells; the DSL's base and its statements; `Context`, `TextValue` and i18n; the root's environment and
  dispatcher. One conformance log on the JVM, Node.js and Scala Native; a headless backend that counts native writes.
- **The browser** (phase UI2, `scala-ee-ui-browser`, `-ssr`, `-browser-router`, `-browser-viewport`,
  `-browser-controls`, `-browser-webauthn`, `-browser-testkit`): scalajs-ui 1.1.7's browser modules on the kernel, with
  the DOM, string and hydrating backends, server rendering on Node.js and hydration without a structural change.
- **JavaFX** (phase UI3, `scala-ee-ui-javafx`, `-javafx-controls`, `-javafx-richtext`, `-javafx-terminal`): scala-jfx's
  sources on the kernel; JCommander runs on them, also as a native image.
- **Forms and validation** (phase UI4, `scala-ee-ui-forms`, `scala-ee-ui-browser-forms`): a neutral form session with
  fields by typed path, converters, checks, live validation in the tree's locale and the server's violations.
- **CDI and REST** (phase UI5, `scala-ee-ui-cdi`, `scala-ee-ui-rest`): the container in the tree, `inject[T]`, a
  request scope per server render; calls that belong to a component through the JAX-RS client.
- **Migration** (phase UI8, `scala-ee-ui-rules`): the Scalafix rule set `ScalaEeUi` from scalajs-ui 1.1.x, the guides
  in `docs/guide/`, and the documentation site (`site/`, not published) with the landing page and ember's editor.

Android and iOS are not part of 1.0 (phases UI6 and UI7, experimental rows after it).
