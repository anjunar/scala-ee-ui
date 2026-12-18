# Migrating from scalajs-ui 1.1.x

Scala EE UI's browser module is scalajs-ui carried over onto the shared kernel: the components, the DSL, the
controls, the router, the forms and the markup the server sends are the same. What changes is mechanical, and one
Scalafix rule, `ScalaEeUi`, does it. What it cannot decide from the source alone it reports, with its location.

## 1. Before you start

* Scala 3.9.0, sbt 2.1.2, Scala.js 1.23.0.
* The dependencies: `scala-ee-ui-browser` for the core and the DOM, plus the modules you use (`-browser-router`,
  `-browser-viewport`, `-browser-controls`, `-browser-forms`, `-browser-webauthn`), and `scala-ee-ui-ssr` where the
  server renders. State is Scala EE Property; form checks are Scala EE Validation.
* The editor (`ui.editor`) moved to scalajs-ember (Q-U5): it is ember's module `scalajs-ember-control`, package
  `ember.editor.control`, on Scala EE UI. Its DSL and its value, Markdown, stay; the rule moves its imports. Its
  Markdown codec uses regular expressions Scala.js supports from ES2018 on (`(?m)`), so a page with the editor links
  with ES2018 or later, as 1.1.7's builds did (ES2021): under Scala.js's default, ES2015, the editor shows the
  linker's message where its view belongs.
* A typed form, `form(model)`, binds through the model's description: mark the model `@reflect` and enable Scala EE
  Reflection's sbt plug-in (`ScalaEeReflectionPlugin`, `reflectionScope := ReflectionScope.Annotated`).
* `scalajs-ui-json` is replaced by the family's mapper, `scala-ee-json-mapper`, the one the server uses: it binds the
  classes Reflection describes, so the models are marked `@reflect` too, and a document is a `Json` tree.

## 2. Run the rule set

The rule is syntactic: it needs no compile, so it runs on a code base that still compiles against 1.1.x, and again on
one that is half migrated. In `project/plugins.sbt`:

```scala
addSbtPlugin("ch.epfl.scala" % "sbt-scalafix" % "0.14.9")
```

In `build.sbt`:

```scala
ThisBuild / scalafixDependencies += "com.anjunar" %% "scala-ee-ui-rules" % "1.1.1"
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
| `ui.editor`, `ui.editor.plugins` | `ember.editor.control`, `ember.editor.control.plugins` (scalajs-ember-control) |
| `ui.json`'s `JsonId`, `JsonProperty`, `JsonIgnore`, `JsonType`, `JsonMapper` | `com.anjunar.scalaee.json.mapper.annotation`'s `JsonId`, `JsonProperty`, `JsonIgnore`, `JsonTypeName`; `com.anjunar.scalaee.json.mapper.JsonMapper` |
| `ui.json.JsonSchema` | Reflection's `TypeToken` |
| `@(JsonId @field)()`, `@(JsonProperty @field)("x")` | `@JsonId`, `@JsonProperty("x")`: the mapper reads a constructor `var`'s annotation as it is |
| `JsonIgnore(serializable, deserializable)`, whose flags said what is mapped | `JsonIgnore(output, input)`, whose flags say what is ignored: each flag given is negated, `@JsonIgnore(deserializable = true)` is `@JsonIgnore(input = false)` |
| `given JsonSchema[A] = JsonSchema.derived[A]`, `@JsonSubTypes(...)` | Removed: the mapper binds what Reflection describes and finds the subtypes in its registry. `A`, the listed subtypes and every class with one of the mapper's annotations get `@reflect` |
| `JsonMapper.deserialize[M](value)` | `JsonMapper.permitAll.read[M](JsJson.fromJs(value))` |
| `(using AbstractComponent, Cursor)` | `(using AbstractComponent)` |
| `val cursor = summon[Cursor]` that nothing reads | goes |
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
| A virtual component, `tagName = ""` | extends `AbstractCustomComponent`, which has no element of its own, as 1.1.7's had none; the member goes |
| `observeWithoutInitial(f)` | `onChange((_, v) => f(v))`, with a name for `v` that `f` does not use |
| `addDisposable` | `own` |
| `addDisposable(() => body)` | `own(Subscription.onClose { body })`: 1.x's `Disposable` was a function, Property's `Subscription` is not |
| `subscribeBidirectional(a, b)` | `b.bindBidirectional(a)` |
| `input("name")` in a typed form | `input(_.name)`; a standalone field (`standalone = true`) keeps its name, it is not bound to the model |
| `form.validate().isEmpty`, `form.validate().nonEmpty` | `form.validate()`, `!form.validate()`: it answers whether the form is valid now |
| `@Pattern("re", "message")`, `@Pattern(regex = "re")` | `@Pattern("re", message = "message")`, `@Pattern(regexp = "re")`: Validation's second place holds the flags |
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
| `JsonMapper.serialize` | 1.1.x sent the changed properties only. The family's mapper writes the whole document: `JsJson.toJs(JsonMapper.permitAll.write(model))`, which a server that merges takes as it is: what did not change asks for nothing there. Sending only what changed is the mapper's tracking, `JsonMapper.track`, once it is built (json-mapper 12) |
| `JsonSubTypes` | Mark each subtype it listed `@reflect`, where the rule could not (another file) |
| Other calls of `JsonMapper`, a `JsonSchema` written out, `JsonProperty`'s `model` | `JsonMapper.permitAll`'s `read[T](json)` and `write(value)` with a `TypeToken[T]`; the class's description in place of the schema; the declared type in place of `model` |

## 5. After the rule

Compile, and expect a short list of errors the rule could not see because they need types:

* `host`, `addClass`, `setAttribute`, `removeAttribute`, `setStyle`, `setProperty`, `property` and `onHandler` on a
  value typed `AbstractComponent`: only an `ElementComponent` has an element. Type the value as `ElementComponent`, the
  helper's `(using component: AbstractComponent)` too; inside an element's body, such as `section { ... }`, the given
  is that element. Read `hostNodeOption` where any component will do.
* A lambda 1.x converted to a `Disposable`, such as `() => listeners -= listener` returned from a method that declares
  `Disposable`: `Subscription.onClose { listeners -= listener }`.
* `dispose()` on what is now Property's `Subscription`: it is `close()`. The rule reports every `dispose()` call; the
  ones on your own types stay.
* A `HydrationBoundary`'s body takes the boundary as its component and no cursor: mount the replaceable content as the
  boundary's children, and set the boundary's own attributes on it after it is mounted.
* A list's `+=` and `-=` on what is now Property's `ListProperty`, which is final and has its own operations. 1.x's
  buffer methods map as: `+=`, `addOne` to `add`; `remove(i)` to `removeAt(i)` (`remove(x)` removes an element);
  `remove(i)` then `insert(j, x)` to `move(i, j)`; `length` to `size`; `toSeq`, `toList` to `snapshot`; `++=` to
  `addAll`; the other collection operations, and iterating a list as a page is built, through `snapshot`
  (`items.snapshot.foreach`). `RemoteListProperty.remove(i)` is `removeAt(i)` too. The compiler names each.
* A guard flag around one's own write in an event handler: handlers run in a batch, so the flag is reset before the
  listeners see the write. Write, then `subscription.skipPending()`.
* Holders where 1.x took an uncached view: use `Equality.never` where a listener must see every write.
* `flatMap` on a holder: `computed { outer()() }`, as `holder.flatMap(v => f(v))` is `computed { f(holder())() }`.
* A model the rule did not mark: every class a document is read into or written from is described, `@reflect`, or the
  mapper reports `not-described` with its path when it meets it. A class reached through the signature of a described
  one is described with it.
* A property named `@type`: that is the mapper's type key, written where a position admits more than one class.
  schema.org's JSON-LD names its type so: write those documents with a mapper of their own whose key is moved aside,
  `JsonMapper.builder.access(AccessControl.permitAll).typeKey("$jsonLdType").build()`.
* A class marked `@reflect` must be public: a `private[pkg]` one was not described at run time (E-UI18).
* What a page sends: `scalajs-ui-json` wrote only the properties a person had changed (`isDirty`, with `setDefault` as
  the baseline); the family's mapper writes the whole document. Where a server must not receive the rest (a visitor's
  form beside an administrator's fields), write it under a view of the fields that may go, with
  `WriteOptions.default.withInclusion(Inclusion.NonEmpty)` for blank ones, or track the model (`mapper.track`) and send
  its `changes` (json-mapper 12). `setDefault` calls go.
* A `BigDecimal` is written as a JSON number whose lexeme keeps every digit, no longer as a string.
* An input's `errors` are its `messages`.
* A class the client does not know: `scalajs-ui-json` read an object with an unknown or missing `@type` as the
  declared class, and a client that describes only part of a server's hierarchy (a service root's modules) relies on
  it. The family's mapper refuses it (`unknown-subtype`, `missing-type`) unless the client's mapper says otherwise:
  `JsonMapper.builder.access(AccessControl.permitAll).inputRules(InputRules.lenient.withUnknownType(UnknownType.Declared)).build()`,
  one mapper for the client in place of `JsonMapper.permitAll` (json-mapper 6.7, XR-UI11). The declared class must be
  concrete.
* A control of your own (2.0, 8): its value is `value`, and a `FieldControl[V]` names its type in `valueToken`, by
  which a form binds it by name. `validators` are `checks` (`Check(message)(invalid)`, a `RuntimeMessage` in the tree's
  locale); what it shows is `messages`, derived from the server's violations, live validation and the checks while it
  is dirty or `validate()` forced it, so the observers that called `validate()` go. Call `observeChecks()` in
  `compose`, and register with `Form.FormContext.inject`, closing with `own(Subscription.onClose(...))`.
* A suite that wrote its own test cursor: a render root cannot be written outside the framework. Mount on
  `scala-ee-ui-browser-testkit` (`TestRender.mount`, `TestRoot`, `TestElement`, whose `fireClick()` answers whether
  the handler prevented the default), or render to a string with `UiServer.renderToString()(component)`.
* The services your pages called through `HttpJson`: declare them as JAX-RS interfaces and call them through
  `scala-ee-ui-rest` (`Calls.call`), so that a component owns the call and it ends with the component.

What does not change: the pages and components as text beyond these lines, the stylesheets, the routes, and the markup
the server sends; a page hydrates as it did.

## 6. How much that is, measured

The documentation site of this repository is 1.1.7's demo carried over this way (`site/`, 65 files). Its port and the
count of what the rule did and what was left by hand are in `docs/ui8/report.md`.
