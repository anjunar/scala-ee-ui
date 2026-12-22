# Getting started

Scala EE UI writes a user interface once, in a Scala DSL, and runs it in the browser, on the server and in JavaFX. One
kernel owns the components, their lifetime and their state; each platform adds its widgets and the way they are
mounted. This guide builds the same counter for the browser and for JavaFX, then renders it on the server.

What you need: JDK 25 (Scala 3.9 needs 17, OpenJFX 25 needs 23), sbt 2.1.2, Scala 3.9.0, and for the browser Scala.js 1.23.0
and a browser or Node.js.

> Until 1.0 is on Maven Central, publish this repository locally first: `sbt --server publishLocal` in its root.

## 1. In the browser

The site's starter is a complete sbt project: `site/starter/` in this repository, downloadable from the landing page.
`sbt site-starterJS/fastLinkJS` in this repository builds it against the current sources, so it cannot drift.

`project/build.properties`:

```
sbt.version=2.1.2
```

`project/plugins.sbt`:

```scala
addSbtPlugin("org.scala-js" % "sbt-scalajs" % "1.23.0")
```

`build.sbt`:

```scala
import org.scalajs.linker.interface.ModuleKind

enablePlugins(ScalaJSPlugin)

name                            := "ui-starter"
scalaVersion                    := "3.9.0"
scalaJSUseMainModuleInitializer := true
scalaJSLinkerConfig ~= (_.withModuleKind(ModuleKind.ESModule))
Compile / fastLinkJS / scalaJSLinkerOutputDirectory := baseDirectory.value / "public"
libraryDependencies += "com.anjunar" %% "scala-ee-ui-browser" % "1.1.1"
```

`src/main/scala/example/Counter.scala`, the component:

```scala
package example

import com.anjunar.scalaee.property.Property
import com.anjunar.scalaee.ui.dsl.DslLayer.render
import com.anjunar.scalaee.ui.html.Button.button
import com.anjunar.scalaee.ui.html.ElementComponent
import com.anjunar.scalaee.ui.html.EventDsl.onClick
import com.anjunar.scalaee.ui.html.TextComponent.text
import com.anjunar.scalaee.ui.html.VBox.vbox

final class Counter extends ElementComponent {
  val tagName = "div"

  override def compose(): Unit =
    render(this) {
      val count = Property(0)
      vbox {
        text(count.map(n => s"Count: $n")) {}
        button("Increment") { onClick(_ => count.set(count.get + 1)) }
      }
    }
}
```

`src/main/scala/example/Main.scala` mounts it into the page:

```scala
package example

import com.anjunar.scalaee.ui.browser.UiBrowser
import org.scalajs.dom

object Main {
  def main(args: Array[String]): Unit =
    UiBrowser.render(dom.document.getElementById("root"))(new Counter)
}
```

`index.html` loads the linked module:

```html
<!doctype html>
<html lang="en">
<meta charset="utf-8">
<title>Scala EE UI counter</title>
<div id="root"></div>
<script type="module" src="./public/main.js"></script>
</html>
```

Run `sbt fastLinkJS`, serve the directory with any static server (an ES module is not loaded from `file:`), and open
`index.html`. The label follows the property: `count.map(...)` is a holder, and `text` keeps the node in step with it
for as long as the component lives.

## 2. In JavaFX

The same component, with JavaFX's widgets. Depend on `scala-ee-ui-javafx-controls` and on OpenJFX for your platform
(the site's snippet is `site/snippets/javafx/`, compiled by `sbt site-snippets/compile`):

```scala
package example

import com.anjunar.scalaee.property.Property
import com.anjunar.scalaee.ui.dsl.DslLayer.render
import com.anjunar.scalaee.ui.component.AbstractCustomComponent
import com.anjunar.scalaee.ui.javafx.component.FxRuntime
import com.anjunar.scalaee.ui.javafx.control.button.Button.button
import com.anjunar.scalaee.ui.javafx.control.text.Label.label
import com.anjunar.scalaee.ui.javafx.dsl.EventDsl.onAction
import com.anjunar.scalaee.ui.javafx.dsl.LayoutDsl.spacing
import com.anjunar.scalaee.ui.javafx.layout.VBox.vbox

final class Counter extends AbstractCustomComponent {
  override def compose(): Unit =
    render(this) {
      val count = Property(0)
      vbox {
        spacing = 12
        label(count.map(n => s"Count: $n")) {}
        button("Increment") { onAction(_ => count.set(count.get + 1)) }
      }
    }
}

object Main {
  def main(args: Array[String]): Unit =
    FxRuntime.launch("Counter", width = 360, height = 200, args = args)(new Counter)
}
```

What changed: the imports, `label` for `text`, `onAction` for `onClick`, and `FxRuntime.launch` for `UiBrowser.render`.
The state, the blocks and the component's shape did not. A view model that only uses `Property` and the core's
statements is shared between both views unchanged; the sample in `sample/` does that (`sample/shared`, `sample/web`).

## 3. On the server, then hydrated

The browser module renders the same tree to HTML on Node.js, on the JVM or in a native image, and claims that markup in
the browser instead of building it again. Server side (`scala-ee-ui-ssr`):

```scala
import com.anjunar.scalaee.ui.ssr.UiServer

val html: String = UiServer.renderToString()(new Counter)
```

`renderToStringAsync` waits for the futures a tree starts (route loaders, remote data) before it writes, with a
deadline. Browser side, the boot hydrates the document and falls back to a client render outside development builds:

```scala
UiBrowser.boot(dom.document)(new Page(url))(renderOnClient())
```

### On the JVM

From 1.2 on the pages compile for the JVM as they are, event handlers included, so a server there renders them without a
JavaScript engine. The module of the pages is built for both, and the server depends on its JVM row:

```scala
lazy val pages = projectMatrix
  .in(file("pages"))
  .settings(libraryDependencies += "com.anjunar" %% "scala-ee-ui-ssr" % uiV)
  .jvmPlatform(scalaVersions = Seq("3.9.0"))
  .jsPlatform(scalaVersions = Seq("3.9.0"))
```

A page that waits for data gets the execution context of its tree, so that its futures continue there and not on the
thread that brought the answer:

```scala
def render(url: String): Future[String] =
  val environment = UiServer.environment()
  given ExecutionContext = environment.executionContext
  UiServer.renderToStringAsync(environment)(new Page(url))
```

What to know:

* The page's code must not call the browser while it renders (`dom.window`, `js.JSON`), as on Node.js. For
  `encodeURIComponent` there is `UriComponent.encode`.
* A mutable value in an `object` is shared by every page that renders at the same time.
* `s"$number"` writes a whole `Double` as `1.0` on the JVM and as `1` in JavaScript; a page that shows one formats it.
* A native image has only the languages it is built with. For the calendar's names in German and English:
  `-H:+UnlockExperimentalVMOptions -H:IncludeLocales=de,en`.

The documentation site (`site/`) is a complete example: `site/src/main/scala/app/Main.scala` exports `renderSsr` for
its Node.js server and `boot` for the browser.

## 4. On the server, and only shown by the browser

From 1.2 on a page can also stay on the server: `scala-ee-ui-remote` keeps it there as long as somebody looks at it, and
the browser shows it over a WebSocket. A handler runs on the server, next to the database, and the application compiles
nothing to JavaScript. It is one project for the JVM:

```scala
libraryDependencies ++= Seq(
  "com.anjunar" %% "scala-ee-ui-remote" % uiV,
  "com.anjunar" %% "scala-ee-websocket" % eeV  // and the server you have
)
```

Three things make it one. The pages that are open, and the endpoint where a browser is connected to its page:

```scala
val ui = new RemoteUi(visit => new Document(visit.url)(using visit.environment.executionContext))

@ServerEndpoint("/ui")
class UiEndpoint extends RemoteEndpoint(ui)
```

The first answer of each page, rendered as in section 3 with the same `Document`. And the program that shows the pages,
ready made and 7 KB, which the server sends at the address that the document names:

```scala
head.bind(RemoteClient.script(src = s"/${RemoteClient.fileName}", socket = "/ui"))

// for a request of s"/${RemoteClient.fileName}"
response.contentType = "text/javascript; charset=utf-8"
response.setHeader("Cache-Control", "public, max-age=31536000, immutable")
response.writer.write(RemoteClient.source)
```

What to know:

* **Work that waits goes into `later`.** A handler collects what it changes and must not wait meanwhile; Scala EE ORM
  refuses to load there. `RemoteUi.later { database.session(...) }` runs right after it and may.
* **A default is prevented where the handler is declared**, `on("dragover", preventDefault = true)` and
  `onKey("ArrowDown")`: when a handler on the server runs, the browser has long acted.
* **A `Property` belongs to one page.** What several pages show together each reads for itself, best from a live query
  (`database.live`), which brings the news to each.
* **Handlers are the server's interface.** Check in them what the user may do. `RemoteEndpoint.caller` says who is asking.
* **Give controls a `name` that is unique in the page.** After a restart of the server a page is made again, and what was
  typed is put back by name. Other state that has to survive belongs into the address or the database.
* **Long lists belong into `tableView`, `virtualList` or `dataGrid`.** The server makes the rows that are seen and a screen
  of them on either side, whether there are fifty or a hundred thousand. With a `RemoteListProperty` it also reads no more
  than these. Its loader is a `Future`: let it read the database on a pool of your own, as a route's loader does, and give
  the list the page's `ExecutionContext`:

  ```scala
  val tasks = new RemoteListProperty[Task, Rows](
    RemoteLoader(rows => Future(database.readOnlySession(read(rows)))(using reading)),
    Rows(from = 0, count = 50),
    executionContext = page,
    sortUpdater = Some((rows, sorting) => rows.copy(sorting = sorting)),
    rangeQueryUpdater = Some((rows, from, count) => rows.copy(from = from, count = count))
  )
  ```

  Give the list a height, of its own or of what is around it; without one it grows with its rows. `crawlable = true` keeps
  position and order over a reload and a restart of the server.
* The browser's own objects are not there: no `dom.window`, nothing to drag. What does not work for that reason is listed
  in ARCHITECTURE 16.4.

## 5. Where to go next

* [The concepts](concepts.md): components, the DSL, state, statements, context, lifetime, the environment.
* [Migrating from scalajs-ui 1.1.x](migrating-from-scalajs-ui.md): the rule set `ScalaEeUi` and what it leaves to you.
* [Migrating from scala-jfx](migrating-from-scala-jfx.md).
* The site, run locally: `sbt siteJS/fastLinkJS`, then `npm run dev` in `site/` (`site/package.json`).
