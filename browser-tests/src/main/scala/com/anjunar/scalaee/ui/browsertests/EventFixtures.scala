package com.anjunar.scalaee.ui.browsertests

import com.anjunar.scalaee.property.Property
import com.anjunar.scalaee.ui.browser.{EventRule, Keys, PrimaryClick, UiBrowser}
import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.control.carousel.Carousel
import com.anjunar.scalaee.ui.control.carousel.Carousel.carousel
import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.ui.forms.ComboBox.comboBox
import com.anjunar.scalaee.ui.forms.Input.input
import com.anjunar.scalaee.ui.forms.{ComboBox, Input}
import com.anjunar.scalaee.ui.html.Drawer.drawer
import com.anjunar.scalaee.ui.html.EventDsl.{declare, on, onWindow}
import com.anjunar.scalaee.ui.html.TextComponent.text
import com.anjunar.scalaee.ui.html.{Drawer, ElementComponent}
import com.anjunar.scalaee.ui.router.{RouterLink, RouterLinkHandler}
import com.anjunar.scalaee.ui.viewport.Viewport.viewport
import org.scalajs.dom

import scala.collection.mutable
import scala.concurrent.duration.*
import scala.scalajs.js
import scala.scalajs.js.JSConverters.*
import scala.scalajs.js.annotation.{JSExport, JSExportTopLevel}

/** Test application only: one page with declared listeners and every kind of field (ARCHITECTURE 16.3), either in the
  * browser as always or as one that runs on a server and a player shows (`test/events.spec.mjs`). The wire between the
  * two takes its time each way.
  */
@JSExportTopLevel("eventFixtures")
object EventFixtures {
  private final class Tag(val tagName: String)(body: Tag ?=> Unit) extends ElementComponent {
    override def compose(): Unit = DslLayer.render(this)(body(using this))
  }

  /** An element with an id and further attributes. */
  private def tag(name: String, id: String, attributes: (String, String)*)(body: Tag ?=> Unit = {})(using AbstractComponent): Tag =
    DslLayer.child(new Tag(name)({
      if (id.nonEmpty) summon[Tag].setAttribute("id", id)
      attributes.foreach((key, value) => summon[Tag].setAttribute(key, value))
      body
    })) {}

  private val log                                 = Property(Vector.empty[String])
  private def say(what: String): Unit             = log.set(log.get :+ what)
  private val fields                              = mutable.LinkedHashMap.empty[String, Tag]
  private def field(id: String, tagName: String, attributes: (String, String)*)(body: Tag ?=> Unit = {})(using AbstractComponent): Unit =
    fields(id) = tag(tagName, id, attributes*)(body)

  /** What the page takes its fields to hold, wherever it runs. */
  private def held: String = fields.map { (id, field) =>
    val checked = field.attribute("type").exists(kind => kind == "radio" || kind == "checkbox")
    s"$id=${if (checked) field.property[Boolean]("checked").contains(true) else field.property[String]("value").getOrElse("")}"
  }.mkString(" ")

  private def content(using page: AbstractComponent): Unit = viewport {
    tag("p", "log") { text(log.map(_.mkString(", "))) {} }

    tag("table", "table", "tabindex" -> "0") {
      on("keydown", Keys("ArrowDown", "ArrowUp").plain.ignoreInside(EventRule.Fields).prevent)(event => say(event.key))
      tag("tbody", "") {
        tag("tr", "") {
          tag("td", "cell", "tabindex" -> "0") { text("cell") {} }
          tag("td", "") { tag("input", "in-table", "type" -> "number", "value" -> "5") {} }
          tag("td", "") { tag("div", "editable", "contenteditable" -> "true") { tag("b", "bold") { text("text") {} } } }
          tag("td", "") { tag("div", "no-longer-editable", "contenteditable" -> "false", "tabindex" -> "0") { text("text") {} } }
        }
      }
    }

    tag("div", "around") {
      on("click")(event => say(s"around ${event.button} ${event.shift}"))
      tag("button", "stops", "type" -> "button") { on("click", EventRule.stop)(_ => say("stops")) }
      tag("button", "quiet", "type" -> "button") { declare("click", EventRule.stop) }
      tag("button", "passes", "type" -> "button") { on("click")(_ => say("passes")) }
      tag("a", "link", "href" -> "#link") { on("click", PrimaryClick.prevent)(_ => say("link")); text("link") {} }
    }

    tag("div", "links") {
      RouterLinkHandler.provide(
        RouterLinkHandler(navigate = path => say(s"to $path"), currentPath = Property("/"), hrefForAppPath = identity)
      )
      RouterLink.routerLink("/customers") { text("Customers") {} }
    }

    tag("div", "slides") {
      carousel[String] {
        Carousel.items = Seq("one", "two", "three")
        Carousel.slideRenderer = (item: String, _: Int) => { tag("input", s"in-$item", "value" -> item) {} }
        summon[AbstractComponent].own(Carousel.activeIndexProperty.onChange((_, now) => say(s"slide $now")))
      }
    }

    val menu = drawer {}
    summon[AbstractComponent].own(menu.openProperty.onChange((_, open) => say(if (open) "menu" else "no menu")))
    tag("button", "menu", "type" -> "button") { on("click")(_ => menu.openProperty.set(true)); text("menu") {} }
    tag("div", "") { onWindow("keydown", Keys("F2").prevent)(event => say(event.key)) }

    tag("div", "runs") {
      tag("input", "search") {
        on("input", EventRule.any.debounce(300.millis))(event => say(s"search ${event.value}"))
        on("keydown", Keys("Enter"))(event => say(s"enter ${event.value}"))
      }
      tag("div", "pad", "style" -> "position: fixed; top: 0; right: 0; width: 200px; height: 40px") {
        on("pointermove", EventRule.any.throttle(200.millis))(event => say(s"at ${event.x.toInt}"))
      }
      tag("button", "pay", "type" -> "button") { on("click", PrimaryClick.oneAtATime)(_ => say("pay")) }
    }

    tag("form", "form", "action" -> "/elsewhere") {
      on("submit", EventRule.prevent)(_ => say(held))
      tag("p", "") {
        field("a", "input", "type" -> "radio", "name" -> "letter") {}
        field("b", "input", "type" -> "radio", "name" -> "letter") {}
        field("other", "input", "type" -> "radio", "name" -> "other") {}
        field("check", "input", "type" -> "checkbox") {}
        field("choice", "select") {
          Seq("x", "y", "z").foreach(value => tag("option", "", "value" -> value) { text(value) {} })
        }
        field("note", "textarea") {}
        field("first", "input", "value" -> "preset") {}
      }
      tag("button", "send") { text("send") {} }
      tag("button", "clear", "type" -> "reset") { text("clear") {} }
    }

    tag("p", "") {
      val name = input("name", standalone = true) { summon[Input].setAttribute("id", "name") }
      // What the page makes of it: a turn later, as the user goes on.
      name.own(name.value.observe(value => if (value.endsWith("!")) name.value.set(value.toUpperCase)))
      tag("span", "greeting") { text(name.value.map(value => s"Hello $value")) {} }
    }

    tag("div", "towns") {
      val towns = comboBox[String]("town", standalone = true) { ComboBox.items = Seq("Aachen", "Bonn") }
      summon[AbstractComponent].own(towns.valueProperty.onChange((_, town) => say(s"$town")))
    }
  }

  private final class Page extends ElementComponent {
    val tagName                  = "main"
    override def compose(): Unit = DslLayer.render(this)(content(using this))
  }

  @JSExport def mount(container: dom.Element): Unit = {
    val _ = UiBrowser.render(container)(new Page)
  }

  /** The same page beyond a wire that takes `delay` milliseconds each way. */
  @JSExport def play(container: dom.Element, delay: Int): Unit = {
    wired = new WiredPage(container, delay)(new Page)
  }

  private var wired: WiredPage = null

  /** The connection is gone, with everything that is on its way; it is back; the user knows that it is gone. */
  @JSExport def cut(): Unit     = wired.cut()
  @JSExport def join(): Unit    = wired.join()
  @JSExport def suspend(): Unit = wired.view.suspend()

  /** What went to the server, and what came. */
  @JSExport def sent(): js.Array[String]     = wired.messages
  @JSExport def received(): js.Array[String] = wired.batches

  /** Something changes on the server without the user. */
  @JSExport def happensThere(what: String): Unit = wired.turn(say(what))
}
