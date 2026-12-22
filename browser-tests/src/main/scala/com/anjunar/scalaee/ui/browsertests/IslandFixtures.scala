package com.anjunar.scalaee.ui.browsertests

import com.anjunar.scalaee.property.Property
import com.anjunar.scalaee.ui.browser.{EventLoopDispatcher, IslandElement, UiBrowser}
import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.ui.forms.IslandInput
import com.anjunar.scalaee.ui.forms.IslandInput.islandInput
import com.anjunar.scalaee.ui.html.Button.button
import com.anjunar.scalaee.ui.html.Div.div
import com.anjunar.scalaee.ui.html.EventDsl.on
import com.anjunar.scalaee.ui.html.Island.{give, island}
import com.anjunar.scalaee.ui.html.TextComponent.text
import com.anjunar.scalaee.ui.html.{Div, ElementComponent, Island}
import com.anjunar.scalaee.ui.ssr.UiServer
import com.anjunar.scalaee.ui.statement.when
import org.scalajs.dom

import scala.concurrent.ExecutionContext
import scala.scalajs.js
import scala.scalajs.js.JSConverters.*
import scala.scalajs.js.annotation.{JSExport, JSExportTopLevel}

/** Test application only: islands (ARCHITECTURE 16.8) in a page of the browser's own, in one that runs on a server, and in
  * one that a server has rendered (`test/islands.spec.mjs`). A test defines what fills them, before the page or after it.
  */
@JSExportTopLevel("islandFixtures")
object IslandFixtures {
  private given ExecutionContext = EventLoopDispatcher.executionContext

  private val isShown           = Property(true)
  private val tone              = Property("calm")
  private val said              = Property(Vector.empty[String])
  private var note: IslandInput = null
  private var wired: WiredPage  = null
  private var written           = 0
  private var gone              = 0

  private def say(what: String): Unit = said.set(said.get :+ what)

  private final class Page extends ElementComponent {
    val tagName                  = "main"
    override def compose(): Unit = DslLayer.render(this) {
      div { summon[Div].setAttribute("id", "said"); text(said.map(_.mkString(", "))) {} }
      when(isShown) {
        note = islandInput("test-note", "note", standalone = true) {
          summon[Island].setAttribute("id", "note")
          give("tone", tone)
          on("shouted")(event => say(s"shouted ${event.detail}"))
        }
        note.value.set("Hello")
        note.own(note.focusedProperty.onChange((_, now) => say(if (now) "in" else "out")))
      }
      // An element of somebody else's, which only says when the user is done.
      val range = islandInput("test-range", "range", standalone = true) { summon[Island].setAttribute("id", "range") }
      range.own(range.value.onChange((_, now) => say(s"range $now")))
      island("test-quiet") { on("click")(_ => say("clicked")) }
      button("Save") { summon[ElementComponent].onClickHandler(_ => say(s"saved ${if (note.isDisposed) "" else note.value.get}")) }
    }
  }

  /** The program of `test-note`: a text to edit, and a field that is nobody's business. */
  @JSExport def define(): Unit = IslandElement.define("test-note") { island =>
    val editor = dom.document.createElement("div").asInstanceOf[dom.HTMLElement]
    val inner  = dom.document.createElement("input").asInstanceOf[dom.HTMLInputElement]
    val mood   = dom.document.createElement("i").asInstanceOf[dom.HTMLElement]
    editor.setAttribute("contenteditable", "true")
    Seq(editor, inner, mood).foreach(island.element.appendChild)
    editor.addEventListener("input", (_: dom.Event) => island.changed())
    editor.addEventListener("keydown", (event: dom.KeyboardEvent) => if (event.key == "F4") island.tell("shouted", editor.textContent.toUpperCase))
    island.field { () => written += 1; editor.textContent }(text => editor.textContent = text)
    island.view(() => inner.value)(text => inner.value = text)
    island.own(island.property("tone", "none").observe(tone => mood.textContent = tone))
    island.own(island.property("readOnly", false).observe(fixed => editor.setAttribute("contenteditable", (!fixed).toString)))
    island.onFocus(editor.focus())
    island.own(com.anjunar.scalaee.property.Subscription.onClose { island.element.textContent = ""; gone += 1 })
  }

  /** How often the note has written down what it holds. */
  @JSExport def writes(): Int = written

  /** How many notes have ended. */
  @JSExport def ended(): Int = gone

  @JSExport def mount(container: dom.Element): Unit = { val _ = UiBrowser.render(container)(new Page) }

  /** The same page beyond a wire that takes `delay` milliseconds each way. */
  @JSExport def play(container: dom.Element, delay: Int): Unit = wired = new WiredPage(container, delay)(new Page)

  @JSExport def serve(): String = UiServer.renderToString()(new Page)

  @JSExport def hydrate(container: dom.Element): js.Promise[Unit] = UiBrowser.hydrate(container)(new Page).complete().toJSPromise

  private def turn(body: => Unit): Unit = if (wired == null) body else wired.turn(body)

  /** What the page does by itself. */
  @JSExport def setNote(value: String): Unit       = turn(note.value.set(value))
  @JSExport def setTone(value: String): Unit       = turn(tone.set(value))
  @JSExport def setEditable(value: Boolean): Unit  = turn(note.editableProperty.set(value))
  @JSExport def show(value: Boolean): Unit         = turn(isShown.set(value))
  @JSExport def focusNote(): Unit                  = turn(note.host.focus())
  @JSExport def held(): String                     = note.value.get
  @JSExport def isDirty(): Boolean                 = note.dirtyProperty.get
  @JSExport def sent(): js.Array[String]           = wired.messages
  @JSExport def cut(): Unit                        = wired.cut()
  @JSExport def join(): Unit                       = wired.join()
}
