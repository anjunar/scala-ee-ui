# Scala EE UI

One component kernel for the browser and the desktop, on Scala EE Property: the same Scala DSL renders HTML on the
server, hydrates it in the browser, and builds JavaFX scenes. A component builds its children once; what it shows
follows the properties it reads. For Scala 3 on the JVM and Scala.js. It is scalajs-ui 2.0 for the browser and
scala-jfx's successor for JavaFX, both carried over onto the common kernel.

UI is a member of the [Scala EE family](https://docs.anjunar.com/en/start/family), Jakarta EE's concepts in Scala 3:
a form binds to the model classes the server uses, and a page calls the server through the JAX-RS trait the server
implements.

**Documentation: [docs.anjunar.com/en/guides/ui](https://docs.anjunar.com/en/guides/ui)**

The family's entry on GitHub, with a link to every library: [anjunar/scala-ee](https://github.com/anjunar/scala-ee)

## Adding it to a build

A browser module is a Scala.js project:

```scala
// project/plugins.sbt
addSbtPlugin("org.scala-js" % "sbt-scalajs" % "1.23.0")

// build.sbt
import org.scalajs.linker.interface.ModuleKind

enablePlugins(ScalaJSPlugin)
scalaVersion                    := "3.9.0"
scalaJSUseMainModuleInitializer := true
scalaJSLinkerConfig ~= (_.withModuleKind(ModuleKind.ESModule))
libraryDependencies += "com.anjunar" %% "scala-ee-ui-browser" % "1.1.1"
```

A form binds through its model's description, so a module with forms also enables Scala EE Reflection's plug-in
(`sbt-scala-ee-reflection`) and depends on `scala-ee-ui-browser-forms`. A JavaFX application depends on
`scala-ee-ui-javafx-controls` and on OpenJFX for its platform; the
[JavaFX page](https://docs.anjunar.com/en/guides/ui/javafx) has that build. It needs sbt 2.1 and Scala 3.9.0 or
later; the family is built and checked on JDK 25.

1.1.1 is the current release, on Maven Central under `com.anjunar`. The branch `master` builds the next version's
snapshot, which is not published: `sbt publishAllLocal` puts it into the local Ivy repository.

## A first example

```scala
import com.anjunar.scalaee.property.Property
import com.anjunar.scalaee.ui.browser.UiBrowser
import com.anjunar.scalaee.ui.dsl.DslLayer.render
import com.anjunar.scalaee.ui.html.Button.button
import com.anjunar.scalaee.ui.html.ElementComponent
import com.anjunar.scalaee.ui.html.EventDsl.onClick
import com.anjunar.scalaee.ui.html.TextComponent.text
import com.anjunar.scalaee.ui.html.VBox.vbox
import org.scalajs.dom

final class Counter extends ElementComponent:
  val tagName = "div"

  override def compose(): Unit =
    render(this) {
      val count = Property(0)
      vbox {
        text(count.map(n => s"Count: $n")) {}       // follows the property while the component lives
        button("Increment") { onClick(_ => count.set(count.get + 1)) }
      }
    }

object Main:
  def main(args: Array[String]): Unit =
    UiBrowser.render(dom.document.getElementById("root"))(new Counter)
```

`sbt fastLinkJS` links the module; a page with `<div id="root"></div>` loads it with `<script type="module">`. The
same component is rendered to HTML with `UiServer.renderToString()(new Counter)` (`scala-ee-ui-ssr`), on Node.js and,
from 1.2 on, on the JVM and in its native image. For JavaFX the imports, the widgets and the mounting change
(`FxRuntime.launch`); the state and the component's shape do not.

## New in 1.2

Not released yet; on `master`.

The pages of an application can be a trait, and a link is a call of its page, which the compiler checks:

```scala
trait Pages:
  @At("/")                        def tasks(filter: Filter = Filter()): Page
  @At("/tasks/:id")               def task(id: UUID): Page
  @At("/not-found", status = 404) def notFound: Page

object Pages extends PageContract[Pages]

routerLink(Pages(_.task(task.id.get))) { text(task.title) {} }   // /tasks/0193…
```

A server on the JVM renders the same pages, and `PageAnswers` sends along what its calls were answered, so that the browser asks
for nothing twice. Or the page stays on the server: with **UI Remote** (`scala-ee-ui-remote`) its handlers run there, next to the
database, and the browser shows it with a ready-made program of 7 KB, long tables included:

```scala
button("Add") {
  onClick { _ =>
    later:                                                       // after the handler, where waiting is allowed
      database.session(Session.current.save(Task("Another")))
  }
}
```

[What 1.2 brings](https://github.com/anjunar/scala-ee-docs/blob/master/content/en/start/next.md) has the rest, and [UI Remote](https://github.com/anjunar/scala-ee-docs/blob/master/content/en/guides/ui/remote.md)
a page of its own.

## Modules

| Artifact | Platforms | Contents |
|---|---|---|
| `scala-ee-ui-core` | JVM, Scala.js | the kernel: components, their tree and lifetime, the DSL's base, statements, context, i18n |
| `scala-ee-ui-browser` | Scala.js; JVM from 1.2 on, for rendering | HTML components and events, the DOM backend, hydration |
| `scala-ee-ui-ssr` | Scala.js; JVM from 1.2 on | the browser's tree rendered to HTML on Node.js, the JVM or in a native image |
| `scala-ee-ui-forms`, `-browser-forms` | JVM, Scala.js (`-browser-forms` on the JVM from 1.2 on) | forms over a model with typed fields and live validation |
| `scala-ee-ui-browser-router`, `-viewport`, `-controls`, `-webauthn` | Scala.js; JVM from 1.2 on, for rendering | routes, windows and notifications, tables, grids, lists, calendar, combo box, WebAuthn |
| `scala-ee-ui-remote` | JVM, Node.js, from 1.2 on | pages that live on the server: the browser shows them with one program of 7 KB, and the application compiles nothing for it |
| `scala-ee-ui-rest`, `scala-ee-ui-cdi` | JVM, Scala.js | calls through the JAX-RS client that a component owns; CDI beans in the tree |
| `scala-ee-ui-javafx`, `-javafx-controls`, `-javafx-richtext`, `-javafx-terminal` | JVM, native image | the JavaFX backend and scala-jfx's modules |
| `scala-ee-ui-testkit`, `-browser-testkit` | JVM, Scala.js (`-browser-testkit` on the JVM from 1.2 on) | headless trees and nodes without a DOM, for tests |
| `scala-ee-ui-rules` | Scalafix | the rule set `ScalaEeUi` that migrates scalajs-ui 1.1.x sources |

## Documentation

The family's documentation is one site, [docs.anjunar.com](https://docs.anjunar.com/en), which is itself written in
Scala EE UI. It describes the 1.1 line and marks what comes with 1.2, and the pages of the UI part run their examples.

* [UI guide](https://docs.anjunar.com/en/guides/ui): components, state, elements, events, layout, statements, styles,
  then [forms](https://docs.anjunar.com/en/guides/ui/forms), the [router](https://docs.anjunar.com/en/guides/ui/router),
  [rendering on the server](https://docs.anjunar.com/en/guides/ui/rendering), tables and grids,
  [calling the server](https://docs.anjunar.com/en/guides/ui/server-calls),
  [UI Remote](https://github.com/anjunar/scala-ee-docs/blob/master/content/en/guides/ui/remote.md) and [JavaFX](https://docs.anjunar.com/en/guides/ui/javafx).
* [Moving from scalajs-ui 1.1](https://docs.anjunar.com/en/guides/ui/moving), and the rich text editor
  [Ember](https://docs.anjunar.com/en/guides/ui/ember), which builds on UI.
* [Quickstart](https://docs.anjunar.com/en/start/quickstart) and [tutorial](https://docs.anjunar.com/en/tutorial): a
  page with its server, from an empty directory to a complete application.
* Reference: [modules](https://docs.anjunar.com/en/reference/modules).

In this repository:

| Document | For |
|---|---|
| [Getting started](docs/guide/getting-started.md), [concepts](docs/guide/concepts.md) | the same counter for the browser, JavaFX and the server; the kernel's ideas |
| [Migrating from scalajs-ui 1.1.x](docs/guide/migrating-from-scalajs-ui.md), [from scala-jfx](docs/guide/migrating-from-scala-jfx.md) | the steps of a move |
| [Architecture](docs/ARCHITECTURE.md) | the design and its decisions; each phase's report in `docs/ui<n>/` |
| [Compatibility](docs/compatibility.md) | how a release is checked against the one before |
| [Changelog](CHANGELOG.md), [release](docs/release.md) | what each release contains; the owner's steps to publish |

## Building from source

sbt 2.1 from PowerShell, Scala 3.9.0, JDK 25, Node.js for Scala.js. The other members come from
Maven Central.

```powershell
sbt --server "Test/testFull"
```

```powershell
$env:LLVM_BIN='C:/Program Files/LLVM/bin'; sbt --server "tier0Check; tier1Check; scanCheck; sampleCheck; markupCheck; rulesCheck; siteCheck"
```

The header of `build.sbt` lists every check and the Playwright suites. The API check, MiMa and TASTy-MiMa against the
baselines of `project/compatibility-baselines.txt`, runs from Git Bash as `scripts/verify-compatibility.sh`.

## Licence

MIT ([LICENSE](LICENSE)).
