package com.anjunar.scalaee.ui.browsertests

import com.anjunar.scalaee.property.{ListProperty, Property}
import com.anjunar.scalaee.ui.browser.{AsyncRenderContext, EventLoopDispatcher, UiBrowser}
import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.ui.html.Body.body
import com.anjunar.scalaee.ui.html.Button.*
import com.anjunar.scalaee.ui.html.ClassDsl.*
import com.anjunar.scalaee.ui.html.EventDsl.onClick
import com.anjunar.scalaee.ui.html.FetchComponent.fetch
import com.anjunar.scalaee.ui.html.Head.head
import com.anjunar.scalaee.ui.html.Heading.heading
import com.anjunar.scalaee.ui.html.Li.li
import com.anjunar.scalaee.ui.html.Paragraph.paragraph
import com.anjunar.scalaee.ui.html.Section.section
import com.anjunar.scalaee.ui.html.Span.span
import com.anjunar.scalaee.ui.html.TextComponent.text
import com.anjunar.scalaee.ui.html.Ul.ul
import com.anjunar.scalaee.ui.html.{DocumentHead, ElementComponent, HeadEntry, Html}
import com.anjunar.scalaee.ui.html.AttributeDsl.id
import com.anjunar.scalaee.ui.ssr.UiServer
import com.anjunar.scalaee.ui.statement.{foreach, when, whenElse}
import org.scalajs.dom

import scala.concurrent.{ExecutionContext, Future, Promise}
import scala.scalajs.js
import scala.scalajs.js.JSConverters.*
import scala.scalajs.js.annotation.{JSExport, JSExportTopLevel}

// The demo page of UI2's slice (22.1, MS4): a whole document -- `<html>`, its head and its body are components, as in
// 1.x's demo (AppDocument) -- with control flow and content that arrives late. The server renders it on Node.js and
// waits for that content (npm/browser-tests/server.mjs calls `demoServer`); the browser hydrates the document itself,
// waits for the same content, and then runs it (`demoClient`, test/demo.spec.mjs).

/** What the page loads: a list that arrives after a delay, on the server and in the browser alike. */
private object DemoData {
  val releases: Seq[String] = Seq("1.1.7", "2.0.0-M1", "2.0.0-M2")

  def load(): Future[Seq[String]] = later(25)(releases)

  def later[A](delayMs: Double)(value: => A): Future[A] = {
    val promise = Promise[A]()
    val _       = js.timers.setTimeout(delayMs)(promise.success(value))
    promise.future
  }
}

/** The whole document. `clientAssets` is what only the server knows, the boot script here; the browser leaves the
  * entries it never registered itself in place (BrowserHeadSink), as 1.x's demo does with the bundler's tags.
  */
final class DemoDocument(clientAssets: Seq[HeadEntry]) extends Html {
  private val documentHead = new DocumentHead

  override def compose(): Unit = {
    DocumentHead.provide(documentHead)(using this)
    documentHead.htmlAttribute("lang", "en")
    documentHead.bind(HeadEntry.charset())(using this)
    DslLayer.render(this) {
      head {}
      body {
        DslLayer.child(new PageRoot(documentHead)) {}
      }
    }
  }

  /** After the body composed, so that the assets land behind what the page registered. */
  override def afterCompose(): Unit =
    documentHead.bind(clientAssets*)(using this)
}

/** The container the page lives in, and the head it describes itself to: the document's, or one of its own where the
  * page renders without a document (the client fallback, the comparison render).
  */
final class PageRoot(documentHead: DocumentHead) extends ElementComponent {
  val tagName = "div"

  override def compose(): Unit = {
    DocumentHead.provide(documentHead)(using this)
    DslLayer.render(this) {
      id = "root"
      DslLayer.child(new DemoPage) {}
    }
  }
}

/** The page: a counter with its branches, a list that grows and shrinks, and the releases that arrive late. */
final class DemoPage extends ElementComponent {
  val tagName = "main"

  private val counter  = Property(0)
  private val modules  = ListProperty("Kernel", "Browser")
  private val expanded = Property(false)

  override def compose(): Unit = {
    DocumentHead
      .requireCurrent(using this)
      .bind(
        HeadEntry.title("Scala EE UI demo"),
        HeadEntry.meta("description", "State, control flow and late content, rendered by the server and hydrated.")
      )(using this)

    given ExecutionContext = EventLoopDispatcher.executionContext

    DslLayer.render(this) {
      classes = "demo"
      heading(1) { text("State and rendering") {} }

      section {
        classes = "counter"
        paragraph {
          classes = "value"
          text(counter.map(value => s"Current value: $value")) {}
        }
        whenElse(counter.map(value => value % 2 == 0)) {
          span { classes = "parity"; text("even") {} }
        } {
          span { classes = "parity"; text("odd") {} }
        }
        when(counter.map(value => value >= 3)) {
          paragraph { classes = "milestone"; text("Three or more") {} }
        }
        button("Increment") {
          buttonType("button")
          onClick(_ => counter.set(counter.get + 1))
        }
        button("Reset") {
          buttonType("button")
          onClick(_ => counter.set(0))
        }
      }

      section {
        classes = "modules"
        ul {
          foreach(modules)(module => li { text(module) {} })
        }
        button("Add module") {
          buttonType("button")
          onClick(_ => modules.add(s"Module ${modules.size + 1}"))
        }
        button("Remove first") {
          buttonType("button")
          onClick(_ => if (modules.size > 0) modules.removeAt(0))
        }
      }

      section {
        classes = "releases"
        fetch(() => DemoData.load()) { releases =>
          paragraph { classes = "loaded"; text(s"${releases.size} releases") {} }
          ul {
            foreach(ListProperty(releases*))(release => li { text(release) {} })
          }
          when(expanded) {
            paragraph { classes = "details"; text(s"Latest: ${releases.last}") {} }
          }
          button(expanded.map(open => if (open) "Hide details" else "Show details")) {
            buttonType("button")
            onClick(_ => expanded.set(!expanded.get))
          }
        } { error =>
          paragraph { classes = "failed"; text(s"Loading failed: ${error.getMessage}") {} }
        }
      }
    }
  }
}

@JSExportTopLevel("demoServer")
object DemoServer {
  private given ExecutionContext = EventLoopDispatcher.executionContext

  /** The boot script, the one entry only the server registers. */
  val assets: Seq[HeadEntry] = Seq(HeadEntry.script("script:boot", "/demo-boot.js", "type" -> "module"))

  /** The whole document, once its late content has arrived. */
  @JSExport def render(): js.Promise[String] =
    UiServer.renderToStringAsync()(new DemoDocument(assets)).map(html => s"<!doctype html>$html").toJSPromise
}

@JSExportTopLevel("demoClient")
object DemoClient {
  private given ExecutionContext = EventLoopDispatcher.executionContext

  /** Hydrates the document (1.x demo `Main.boot`). A development build fails loudly; a production build renders the
    * page on the client instead.
    */
  @JSExport def boot(): js.Promise[Unit] =
    UiBrowser.boot(dom.document)(new DemoDocument(Nil))(renderClientSide()).toJSPromise

  /** A client render of the page's container into `container`, once its late content has arrived: what the body of the
    * hydrated document must equal.
    */
  @JSExport def renderPage(container: dom.Element): js.Promise[Unit] =
    renderInto(container).toJSPromise

  /** 1.x demo's `renderClientSide`: the document's components went away with the failed attempt, so the body is
    * rebuilt and the page's container renders into it.
    */
  private def renderClientSide(): Future[Unit] = {
    val document = dom.document
    val body     = Option(document.body).getOrElse {
      val created = document.createElement("body")
      document.documentElement.appendChild(created)
      created
    }
    while (body.firstChild != null) body.removeChild(body.firstChild)
    renderInto(body)
  }

  private def renderInto(container: dom.Element): Future[Unit] = {
    val async = new AsyncRenderContext()
    try {
      val _ = UiBrowser.render(container, asyncContext = Some(async))(new PageRoot(new DocumentHead))
      async.drain()
    } catch {
      case error: Throwable =>
        async.cancel()
        Future.failed(error)
    }
  }
}
