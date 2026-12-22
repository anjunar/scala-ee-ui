package com.anjunar.scalaee.ui.browsertests

import com.anjunar.scalaee.property.{ListProperty, Property}
import com.anjunar.scalaee.reflection.annotation.reflect
import com.anjunar.scalaee.ui.component.{AbstractComponent, UiEnvironment}
import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.ui.dsl.DslLayer.render
import com.anjunar.scalaee.ui.forms.CheckboxInput.checkboxInput
import com.anjunar.scalaee.ui.forms.ComboBox.*
import com.anjunar.scalaee.ui.forms.Form.form
import com.anjunar.scalaee.ui.forms.Input.input
import com.anjunar.scalaee.ui.forms.SelectInput.selectInput
import com.anjunar.scalaee.ui.forms.SelectOption
import com.anjunar.scalaee.ui.forms.TextAreaInput.textAreaInput
import com.anjunar.scalaee.ui.html.AttributeDsl.{id, id_=, lang, lang_=}
import com.anjunar.scalaee.ui.html.Body.body
import com.anjunar.scalaee.ui.html.Button.{button, buttonType}
import com.anjunar.scalaee.ui.html.Div.div
import com.anjunar.scalaee.ui.html.EventDsl.{on, onClick, onKey}
import com.anjunar.scalaee.ui.html.Head.head
import com.anjunar.scalaee.ui.html.Heading.heading
import com.anjunar.scalaee.ui.html.Li.li
import com.anjunar.scalaee.ui.html.Paragraph.paragraph
import com.anjunar.scalaee.ui.html.TextComponent.text
import com.anjunar.scalaee.ui.html.Ul.ul
import com.anjunar.scalaee.ui.html.{AttributeDsl, DocumentHead, ElementComponent, HeadEntry, Html}
import com.anjunar.scalaee.ui.remote.client.{Pipe, RemoteClient}
import com.anjunar.scalaee.ui.remote.{RemoteEndpoint, RemoteUi}
import com.anjunar.scalaee.ui.router.RouterLink.routerLink
import com.anjunar.scalaee.ui.router.{At, Page, PageContract, Router, RouterConfig}
import com.anjunar.scalaee.ui.ssr.UiServer
import com.anjunar.scalaee.ui.statement.foreach
import com.anjunar.scalaee.ui.viewport.Viewport.viewport
import com.anjunar.scalaee.websocket.{CloseReason, Session}
import org.scalajs.dom

import scala.collection.mutable
import scala.concurrent.{ExecutionContext, Future}
import scala.scalajs.js
import scala.scalajs.js.JSConverters.*
import scala.scalajs.js.annotation.{JSExport, JSExportTopLevel}

// Scala EE UI Remote (16) in a browser: the program that shows a page (`remote-client`) and the page itself, both in the
// same document, with a connection in memory between them that a test can delay and cut (`remoteFixtures`,
// test/remote.spec.mjs). The page's first markup comes from Node.js, as from any server (`remoteServer`).

@reflect
final class Letter {
  val subject: Property[String] = Property("")
  val body: Property[String]    = Property("Dear Ada,\n")
  val kind: Property[String]    = Property("plain")
  val urgent: Property[Boolean] = Property(false)
}

trait RemotePages {
  @At("/")
  def desk: Page
  @At("/letters/:number")
  def letter(number: Int): Page
  @At("/choice")
  def choice: Page
}

object RemotePages extends PageContract[RemotePages] {
  val config: RouterConfig = RouterConfig(basePath = "/remote")
}

/** What the pages of all browsers share, as a database would be. */
final class RemoteWorld {
  val sent: mutable.ArrayBuffer[String] = mutable.ArrayBuffer.empty
  val keys: mutable.ArrayBuffer[String] = mutable.ArrayBuffer.empty
}

final class RemoteDocument(url: String, environment: UiEnvironment, world: RemoteWorld, boot: Boolean) extends Html {
  private given ExecutionContext = environment.executionContext

  val rows: ListProperty[String] = ListProperty("a", "b", "c")
  val count: Property[Int]       = Property(0)

  private def section(content: AbstractComponent ?=> Unit): ElementComponent = new ElementComponent {
    val tagName                  = "section"
    override def compose(): Unit = render(this)(content)
  }

  private def press(name: String)(handler: => Unit)(using AbstractComponent): Unit = {
    val _ = button(name) { id = name; buttonType("button"); onClick(_ => handler) }
  }

  private object Content extends RemotePages {
    def desk: Page = Future.successful(section {
      DocumentHead.requireCurrent.bind(HeadEntry.title("Desk"))
      heading(1) { text("Desk") {} }
      paragraph { id = "count"; text(count.map(_.toString)) {} }
      press("add")(count.set(count.get + 1))
      press("append")(rows.add(s"row ${rows.size}"))
      press("rotate")(rows.move(rows.size - 1, 0))
      press("drop")(rows.removeAt(0))
      ul { id = "rows"; foreach(rows)(row => li { input(s"of-$row", standalone = true) { AttributeDsl.setAttribute("title", row) }; text(row) {} }) }

      form(new Letter) { edited ?=>
        val subject = input(_.subject) { id = "subject" }
        paragraph { id = "echo"; text(subject.value.map(_.toUpperCase)) {} }
        textAreaInput(_.body) {
          id = "body"
          onKey("Enter", "Ctrl+s") { event => world.keys += s"body ${event.details.chord}" }
        }
        selectInput(_.kind, Seq(SelectOption("plain", Property("Plain")), SelectOption("sealed", Property("Sealed")))) { id = "kind" }
        checkboxInput(_.urgent) { id = "urgent" }
        button("Send") { id = "send"; buttonType("submit") }
        press("clear")(subject.value.set(""))
        press("focus")(subject.focus())
        on("submit") { _ =>
          val letter = edited.value.get
          world.sent += s"${letter.subject.get}|${letter.body.get}|${letter.kind.get}|${letter.urgent.get}"
          subject.value.set("")
        }
      }

      div {
        id = "keys"
        AttributeDsl.setAttribute("tabindex", "0")
        on("keydown") { event => world.keys += s"outer ${event.details.key}" }
        input("keyed", standalone = true) {
          id = "keyed"
          on("keydown") { event =>
            world.keys += s"inner ${event.details.key}${if (event.details.ctrl) " ctrl" else ""}"
            if (event.details.key == "x") event.stopPropagation()
          }
        }
      }
      div { id = "menu"; text("menu") {}; on("contextmenu", preventDefault = true) { event => world.keys += s"menu ${event.details.button}" } }

      div {
        id = "area"
        on("pointermove") { event => world.keys += s"move ${event.details.x.toInt}" }
        on("pointerup") { event => world.keys += s"up ${event.details.x.toInt}" }
      }

      div { AttributeDsl.setAttribute("style", "height: 3000px") }
      routerLink(RemotePages(_.letter(1))) { id = "to-letter"; text("Letter 1") {} }
      routerLink(RemotePages(_.choice)) { id = "to-choice"; text("Choice") {} }
    })

    def letter(number: Int): Page = Future(section {
      DocumentHead.requireCurrent.bind(HeadEntry.title(s"Letter $number"))
      heading(1) { text(s"Letter $number") {} }
      routerLink(RemotePages(_.letter(number + 1))) { id = "next"; text("Next") {} }
      routerLink(RemotePages(_.desk)) { id = "to-desk"; text("Desk") {} }
      div { AttributeDsl.setAttribute("style", "height: 2000px") }
    })

    def choice: Page = Future.successful(section {
      heading(1) { text("Choice") {} }
      val people = comboBox[String]("person", standalone = true) {
        items = Seq("Ada", "Grace", "Barbara")
        converter = identity
        identityBy = identity
      }
      paragraph { id = "chosen"; text(people.value.map(chosen => if (chosen == null) "nobody" else chosen)) {} }
    })
  }

  private val router = new Router(RemotePages.routes(Content), url, RemotePages.config)
  private val top    = new DocumentHead

  override def compose(): Unit = {
    DocumentHead.provide(top)(using this)
    Router.provide(router)(using this)
    top.bind(HeadEntry.charset(), HeadEntry.title("Remote"))(using this)
    if (boot) top.bind(HeadEntry.script("boot", "/remote-boot.js", "type" -> "module"))(using this)
    render(this) {
      lang = "en"
      head {}
      body { viewport { DslLayer.child(router) {} } }
    }
  }
}

@JSExportTopLevel("remoteServer")
object RemoteServer {
  @JSExport
  def render(url: String): js.Promise[String] = {
    val environment        = UiServer.environment()
    given ExecutionContext = environment.executionContext
    UiServer.renderToStringAsync(environment)(new RemoteDocument(url, environment, new RemoteWorld, boot = true))
      .map("<!doctype html>" + _).toJSPromise
  }
}

/** The connection in memory, seen from the page: what it sends arrives `latency` later, if there is a connection then. */
private final class MemorySession(deliver: String => Unit, ended: () => Unit) extends Session {
  val id                                       = "memory"
  var isOpen: Boolean                          = true
  val requestUri                               = "/ui"
  val queryString: Option[String]              = None
  val pathParameters: Map[String, String]      = Map.empty
  val userProperties: mutable.Map[String, Any] = mutable.Map.empty

  def sendText(text: String): Future[Unit] = { deliver(text); Future.unit }
  def close(): Unit                        = if (isOpen) { isOpen = false; ended() }
  def close(reason: CloseReason): Unit     = close()
}

@JSExportTopLevel("remoteFixtures")
object RemoteFixtures {
  private var world                          = new RemoteWorld
  private var pages                          = mutable.ArrayBuffer.empty[RemoteDocument]
  private var ui                             = newUi()
  private var session: Option[MemorySession] = None
  private var latency                        = 0.0
  private var isReachable                    = true
  private val told                           = js.Array[String]()
  private val heard                          = js.Array[String]()

  private final class Endpoint extends RemoteEndpoint(ui)

  private def newUi(): RemoteUi = new RemoteUi(visit => {
    val page = new RemoteDocument(visit.url, visit.environment, world, boot = true)
    pages += page
    page
  })

  private def later(body: => Unit): Unit = { val _ = js.timers.setTimeout(latency)(body) }

  private def connect(opened: js.Function0[Unit], received: js.Function1[String, Unit], ended: js.Function0[Unit]): Pipe = {
    val endpoint = new Endpoint
    var isOver   = false
    val here     = new MemorySession(
      text => { heard.push(text); later(if (!isOver) received(text)) },
      () => later(if (!isOver) { isOver = true; endpoint.closed(); ended() })
    )
    if (isReachable) { session = Some(here); later(opened()) }
    else later { isOver = true; ended() }
    new Pipe {
      def send(text: String): Unit = { told.push(text); later(if (here.isOpen) endpoint.message(text, here)) }
      def close(): Unit            = here.close()
    }
  }

  /** Shows the page of this document, as the program of `RemoteClient.script` does over a WebSocket. */
  @JSExport
  def start(delay: Double): Unit = {
    latency = delay
    new RemoteClient(dom.document, dom.document, (opened, received, ended) => connect(opened, received, ended)).start()
  }

  @JSExport def delay(value: Double): Unit = latency = value

  /** Cuts the connection, and with `isReachable = false` keeps it cut until [[reach]]. */
  @JSExport
  def cut(reachable: Boolean): Unit = {
    isReachable = reachable
    session.foreach(_.close())
  }
  @JSExport def reach(): Unit = isReachable = true

  /** The server starts anew: it knows nothing of the pages it had. */
  @JSExport
  def restart(): Unit = {
    val old = ui
    world = new RemoteWorld
    pages = mutable.ArrayBuffer.empty
    ui = newUi()
    old.close()
  }

  /** Something happens on the server, to the page that was made last. */
  @JSExport def append(row: String): Unit = pages.last.rows.add(row)
  @JSExport def count(value: Int): Unit   = pages.last.count.set(value)
  @JSExport def counted(): Int            = pages.last.count.get
  @JSExport def pagesMade(): Int          = pages.size
  @JSExport def pagesAlive(): Int         = ui.size
  @JSExport def sent(): js.Array[String]  = world.sent.toJSArray
  @JSExport def keys(): js.Array[String]  = world.keys.toJSArray

  /** What went to the server and what came from it. */
  @JSExport def told(from: Int): js.Array[String]  = told.jsSlice(from)
  @JSExport def heard(from: Int): js.Array[String] = heard.jsSlice(from)
}
