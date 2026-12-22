package com.anjunar.scalaee.ui.remote

import com.anjunar.scalaee.property.{ListProperty, Property}
import com.anjunar.scalaee.ui.browser.{EventRule, Keys, PrimaryClick, UiEvent}
import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.control.data.{RemoteListProperty, RemoteLoader, RemotePage}
import com.anjunar.scalaee.ui.control.table.TableColumn.*
import com.anjunar.scalaee.ui.control.table.TableColumn
import com.anjunar.scalaee.ui.control.table.TableView.tableView
import com.anjunar.scalaee.ui.control.tabs.Tabs
import com.anjunar.scalaee.ui.control.tabs.Tabs.{tab, tabs}
import com.anjunar.scalaee.ui.forms.ComboBox
import com.anjunar.scalaee.ui.forms.ComboBox.*
import com.anjunar.scalaee.ui.forms.Form.form
import com.anjunar.scalaee.ui.html.Button.button
import com.anjunar.scalaee.ui.html.Drawer.drawer
import com.anjunar.scalaee.ui.html.EventDsl.{declare, on, onWindow}
import com.anjunar.scalaee.ui.html.TextComponent.text
import com.anjunar.scalaee.ui.html.{Anchor, Button, Drawer, ElementComponent}
import com.anjunar.scalaee.ui.router.{RouterLink, RouterLinkHandler}
import com.anjunar.scalaee.ui.statement.when
import com.anjunar.scalaee.ui.viewport.Viewport.viewport
import org.scalatest.flatspec.AnyFlatSpec
import org.scalatest.matchers.should.Matchers

import scala.collection.mutable
import scala.concurrent.duration.*
import scala.concurrent.{ExecutionContext, Future}

/** What a listener says beforehand, and what the browser tells of an event (ARCHITECTURE 16.3). */
class RemoteEventSpec extends AnyFlatSpec with Matchers {
  import Protocol.{Alt, Ctrl, Meta, Shift}
  import Tag.tag

  private final class Heard {
    val all                                           = mutable.ArrayBuffer.empty[String]
    def note(what: String): UiEvent => Unit           = _ => all += what
    def take(): Seq[String]                           = { val taken = all.toSeq; all.clear(); taken }
  }

  "An event" should "be one message that takes its way from the inside to the outside" in {
    val page                             = new PlayedPage
    val heard                            = new Heard
    var outer, middle, inner, plain: Tag = null
    page.open(new Page({
      outer = tag("section") {
        on("click")(heard.note("outer"))
        middle = tag("div") {
          on("click")(heard.note("middle"))
          on("click")(heard.note("middle again"))
          inner = tag("button") {
            on("click") { event =>
              heard.all += s"inner ${event.button} ${event.x.toInt} ${event.y.toInt} ${event.shift} ${event.ctrl} ${event.alt} ${event.meta} [${event.key}]"
            }
          }
          plain = tag("button") { on("click") { event => event.stopPropagation(); heard.all += "plain" } }
        }
      }
    }))
    page.click(inner, Shift + Alt) shouldBe true
    page.batches.last shouldBe "[2,1]" // nothing has changed: the answer alone
    heard.take() shouldBe Seq("inner 0 1 2 true false true false []", "middle", "middle again", "outer")
    // A handler that stops the event stops it here as well, for the elements around.
    page.click(plain)
    heard.take() shouldBe Seq("plain")
    page.click(middle, Ctrl + Meta)
    heard.take() shouldBe Seq("middle", "middle again", "outer")
    page.errors shouldBe empty
  }

  it should "go on after a handler that took the elements on its way" in {
    val page       = new PlayedPage
    val heard      = new Heard
    val shown      = Property(true)
    var close: Tag = null
    page.open(new Page({
      tag("section") {
        on("click")(heard.note("section"))
        when(shown) {
          tag("div") {
            on("click")(heard.note("div"))
            close = tag("button") { on("click") { _ => shown.set(false) } }
          }
        }
      }
    }))
    page.click(close)
    heard.take() shouldBe Seq("section") // what is unmounted listens no longer, as in a browser
    page.html should not include "button"
  }

  "A rule" should "go to the browser once, with its first listener" in {
    val page  = new PlayedPage
    val rows  = Property(1)
    val rule  = Keys("ArrowDown", "ArrowUp").plain.ignoreInside("input").prevent
    page.open(new Page({
      tag("i") { on("keydown", rule)(_ => ()); on("click")(_ => ()) }
      tag("b") { on("keydown", Keys("ArrowDown", "ArrowUp").plain.ignoreInside("input").prevent)(_ => ()) }
      when(rows.map(_ > 1)) { tag("u") { on("keydown", rule)(_ => ()); on("click", EventRule.stop)(_ => ()) } }
    }))
    page.batches.last shouldBe
      """[1,0,[10,1,33,0,"input","ArrowDown","ArrowUp"],""" +
        """[0,1,0,[3,"main",0,0,0,0,[4,"i",0,0,0,["keydown",1,"click"]],[5,"b",0,0,0,["keydown",1]]]]]"""
    page.turn(rows.set(2))
    page.batches.last shouldBe """[2,0,[10,2,64,0,""],[0,3,0,[6,"u",0,0,0,["keydown",1,"click",2]]]]"""
  }

  it should "say how many of a run it wants, and that a form is sent once" in {
    val page = new PlayedPage
    page.open(new Page({
      tag("form") {
        on("submit")(_ => ())
        tag("input") { on("input", EventRule.any.debounce(250.millis))(_ => ()) }
      }
    }))
    page.batches.last shouldBe
      """[1,0,[10,1,2080,0,""],[10,2,512,250,""],""" +
        """[0,1,0,[3,"main",0,0,0,0,[4,"form",0,0,0,["submit",1],[5,"input",0,0,0,["input",2]]]]]]"""
  }

  it should "leave an arrow key to the text field in a table" in {
    val page         = new PlayedPage
    val moves        = mutable.ArrayBuffer.empty[String]
    var cell, field: Tag = null
    page.open(new Page({
      tag("table") {
        on("keydown", Keys("ArrowDown", "ArrowUp").plain.ignoreInside(EventRule.Fields).prevent)(event => moves += event.key)
        tag("tr") {
          cell = tag("td") {}
          tag("td") { field = tag("input") {} }
        }
      }
    }))
    page.press(cell, "ArrowDown") shouldBe true
    page.isPrevented shouldBe true
    page.press(field, "ArrowDown") shouldBe false
    page.isPrevented shouldBe false
    page.press(cell, "a") shouldBe false
    page.press(cell, "ArrowUp", Ctrl) shouldBe false
    page.press(cell, "ArrowUp", Shift) shouldBe true
    moves.toSeq shouldBe Seq("ArrowDown", "ArrowUp")
  }

  it should "hold on the server too, whatever a stranger sends" in {
    val page      = new PlayedPage
    val heard     = new Heard
    var box: Tag  = null
    page.open(new Page({
      box = tag("div") {
        on("keydown", Keys("Enter").plain)(event => heard.all += event.key)
        on("click", PrimaryClick)(heard.note("click"))
        on("keydown", EventRule.never)(heard.note("never"))
      }
    }))
    val id = page.idOf(box)
    def told(event: String, details: Vector[Any], rule: Int): Seq[String] = {
      page.receive(page.browser.raw(Nil, event, details, id, rule))
      heard.take()
    }
    told("keydown", Vector("Enter", 0.0), 1) shouldBe Seq("Enter")
    told("keydown", Vector("Escape", 0.0), 1) shouldBe empty
    told("keydown", Vector("Enter", Ctrl.toDouble), 1) shouldBe empty
    told("keydown", Vector("Enter", 0.0), 0) shouldBe empty // no listener has this rule
    told("keydown", Vector("Enter", 0.0), 2) shouldBe empty // this one belongs to another event
    told("keydown", Vector("Enter", 0.0), 99) shouldBe empty
    told("click", Vector(0.0, 0.0, 1.0, 2.0), 2) shouldBe Seq("click")
    told("click", Vector(1.0, 0.0, 1.0, 2.0), 2) shouldBe empty
    told("click", Vector(0.0, Shift.toDouble, 1.0, 2.0), 2) shouldBe empty
    page.errors shouldBe empty
  }

  it should "stop the event in the browser, and be told only if there is something to do" in {
    val page               = new PlayedPage
    val heard              = new Heard
    var quiet, stops: Tag  = null
    var send: Tag          = null
    page.open(new Page({
      tag("div") {
        on("click")(heard.note("outside"))
        quiet = tag("p") { declare("click", EventRule.stop) }
        stops = tag("b") { on("click", EventRule.stop)(heard.note("inside")) }
        send = tag("form") { on("submit")(event => heard.all += s"sent ${event.isPrevented}") }
      }
    }))
    page.click(quiet) shouldBe false
    page.click(stops) shouldBe true
    heard.take() shouldBe Seq("inside")
    // A form would load another page in place of this one.
    page.happens(send, "submit") shouldBe true
    page.isPrevented shouldBe true
    heard.take() shouldBe Seq("sent true")
  }

  it should "follow the page's state, and hear what was done before the browser knew" in {
    val page     = new PlayedPage
    val heard    = new Heard
    val open     = Property(false)
    var box: Tag = null
    page.open(new Page({
      box = tag("div") {
        on("keydown", open.map(if (_) Keys("Escape").stop else Keys("Enter")))(event => heard.all += event.key)
      }
    }))
    page.press(box, "Escape") shouldBe false
    page.press(box, "Enter") shouldBe true
    val late  = page.browser.message(box, "keydown", "Enter", 0).nn
    page.turn(open.set(true))
    page.receive(late)
    heard.take() shouldBe Seq("Enter", "Enter")
    page.press(box, "Enter") shouldBe false
    page.press(box, "Escape") shouldBe true
    heard.take() shouldBe Seq("Escape")

    // What the browser knows by now is no excuse any more.
    val id = page.idOf(box)
    page.receive(page.browser.raw(Nil, "keydown", Vector("Enter", 0.0), id, 1))
    heard.take() shouldBe empty
    // There and back within a turn.
    page.turn { open.set(false); open.set(true) }
    page.player.rulesAt(id, "keydown").map(_._2) shouldBe List(Keys("Escape").stop)
    // Of the many rules of a long silence the page forgets the oldest, and it does not grow.
    (1 to 101).foreach(_ => page.environment.dispatcher.turn { open.set(!open.get); page.tree.batch() })
  }

  "The window" should "tell a page what happens in it, as long as somebody listens" in {
    val page         = new PlayedPage
    val shown        = Property(true)
    val keys         = mutable.ArrayBuffer.empty[String]
    var box: Tag     = null
    var menu: Drawer = null
    page.open(new Page({
      box = tag("div") {}
      menu = drawer {}
      when(shown) { tag("i") { onWindow("keydown", Keys("F1").prevent)(event => keys += event.key) } }
    }))
    page.press(box, "F1") shouldBe true
    page.isPrevented shouldBe true
    keys.toSeq shouldBe Seq("F1")
    page.press(box, "Escape") shouldBe false
    page.turn(menu.openProperty.set(true))
    page.press(box, "Escape") shouldBe true
    menu.openProperty.get shouldBe false
    page.press(box, "Escape") shouldBe false
    page.turn(shown.set(false))
    page.press(box, "F1") shouldBe false
  }

  "preventDefault() in a handler" should "come too late, but not end the page" in {
    val page        = new PlayedPage
    val heard       = new Heard
    var link: Tag   = null
    page.open(new Page({
      tag("div") {
        on("click", PrimaryClick)(heard.note("not reached"))
        link = tag("a") { on("click") { event => event.preventDefault(); heard.all += event.isPrevented.toString } }
      }
    }))
    page.click(link) shouldBe true
    page.isPrevented shouldBe false // the browser has followed the link
    heard.take() shouldBe Seq("true")
    page.errors shouldBe empty
  }

  "A control that is disabled" should "swallow what is done to it" in {
    val page         = new PlayedPage
    val heard        = new Heard
    var save: Button = null
    page.open(new Page({
      tag("div") {
        on("click")(heard.note("around"))
        save = button("Save") { summon[Button].onClickHandler { _ => heard.all += "saved"; summon[Button].setProperty("disabled", true) } }
      }
    }))
    val twice = page.browser
    page.click(save)
    heard.take() shouldBe Seq("saved", "around")
    page.receive(twice.message(save, "click", 0, 0, 1, 2).nn)
    heard.take() shouldBe empty
  }

  "A select" should "take only an option that it has and that can be chosen" in {
    val page        = new PlayedPage
    var select: Tag = null
    page.open(new Page({
      select = tag("select") {
        on("change")(_ => ())
        tag("option") { summon[Tag].setAttribute("value", "a") }
        tag("option") { text("  the \n second ") {} }
        tag("optgroup") {
          tag("option") { summon[Tag].setAttribute("value", "c") }
          tag("option") { summon[Tag].setAttribute("value", "d"); summon[Tag].setAttribute("disabled", "") }
        }
        tag("optgroup") { summon[Tag].setAttribute("disabled", ""); tag("option") { summon[Tag].setAttribute("value", "e") } }
      }
    }))
    val id                     = page.idOf(select)
    def value                  = select.property[String]("value")
    value shouldBe Some("a") // the first, as the browser shows it
    page.turn(select.setProperty("value", "a"))
    Seq("the second", "c", "a").foreach { choice =>
      page.edit(select, choice, "change")
      value shouldBe Some(choice)
    }
    Seq("d", "e", "nowhere", "").zipWithIndex.foreach { (choice, index) =>
      page.edit(select, choice, "change")
      value shouldBe Some("a")
      // The browser gets what the page still holds, for the edit it has just told.
      page.batches.last should endWith(s"""[5,$id,"value","a",${4 + index}]]""")
      page.shown(select).property[String]("value") shouldBe Some("a")
    }
    page.receive(page.browser.raw(List((id, 99, true)), "", Vector.empty))
    value shouldBe Some("a")
  }

  "A radio button" should "take the choice from the others of its group" in {
    val page                   = new PlayedPage
    val radios                 = mutable.ArrayBuffer.empty[Tag]
    def radio(group: String)(using AbstractComponent): Unit =
      radios += tag("input") {
        summon[Tag].setAttribute("type", "radio")
        summon[Tag].setAttribute("name", group)
        on("change")(_ => ())
      }
    page.open(new Page({ radio("a"); radio("a"); radio("b"); radio("a") }))
    def checked = radios.map(_.property[Boolean]("checked").contains(true)).toSeq
    page.edit(radios(0), true, "change")
    checked shouldBe Seq(true, false, false, false)
    page.edit(radios(2), true, "change")
    page.edit(radios(3), true, "change")
    checked shouldBe Seq(false, false, true, true)
    // The page chooses, and the browser does the rest as well.
    page.turn { radios(3).setProperty("checked", false); radios(1).setProperty("checked", true) }
    radios.map(page.shown(_).property[Boolean]("checked").contains(true)).toSeq shouldBe Seq(false, true, true, false)
  }

  "Fields without a listener" should "come with the next event" in {
    val page          = new PlayedPage
    var name, file: Tag = null
    var send: Button  = null
    page.open(new Page({
      name = tag("input") { summon[Tag].setAttribute("value", "Name") }
      file = tag("input") { summon[Tag].setAttribute("type", "file") }
      send = button("Send") { summon[Button].onClickHandler(_ => ()) }
    }))
    page.edit(name, "Ada") shouldBe false
    page.edit(file, "C:\\fakepath\\x.png") shouldBe false
    name.property[String]("value") shouldBe Some("Name")
    page.click(send)
    name.property[String]("value") shouldBe Some("Ada")
    file.property[String]("value") shouldBe None
    page.edited(name, "Ada L.")
    page.receive(page.browser.fields())
    name.property[String]("value") shouldBe Some("Ada L.")
  }

  "The components' own keys" should "work on a server's page" in {
    val page                    = new PlayedPage
    var pages: Tabs             = null
    var input: Tag              = null
    var combo: ComboBox[String] = null
    val root                    = page.open(new Page({
      viewport {
        pages = tabs {
          tab("One") { input = tag("input") {} }
          tab("Two") { text("second") {} }
          tab("Three") { text("third") {} }
        }
        combo = comboBox[String]("town", standalone = true) { items = Seq("Aachen", "Bonn") }
      }
    }))
    def byRole(role: String): ElementComponent = all(root).collectFirst {
      case element: ElementComponent if element.attribute("role").contains(role) => element
    }.get
    page.press(input, "ArrowRight") shouldBe false
    page.press(byRole("tab"), "ArrowRight") shouldBe true
    pages.getSelectedIndex shouldBe 1
    page.press(byRole("tab"), "End")
    pages.getSelectedIndex shouldBe 2

    val box = byRole("combobox")
    page.press(box, "Escape") shouldBe false
    page.press(box, "ArrowDown") shouldBe true
    page.html should include("Bonn")
    page.press(box, "a") shouldBe false
    val item = all(root).collect {
      case element: ElementComponent if element.attribute("class").exists(_.split(" ").contains("ui-combo-box__item")) => element
    }.toSeq(1)
    page.click(item) shouldBe true
    combo.valueProperty.get shouldBe "Bonn"
    combo.openProperty.get shouldBe false
    page.press(box, "Enter")
    combo.openProperty.get shouldBe true
    page.press(box, "Escape") shouldBe true
    combo.openProperty.get shouldBe false
    page.errors shouldBe empty
  }

  "A table's header" should "sort by a click and by its keys" in {
    val page                     = new PlayedPage
    val orders                   = mutable.ArrayBuffer.empty[String]
    val source                   = RemoteListProperty[String, Seq[String]](
      loader = RemoteLoader { query =>
        orders += query.mkString(",")
        Future.successful(RemotePage(items = Seq("a", "b"), offset = Some(0), totalCount = Some(2), hasMore = Some(false)))
      },
      initialQuery = Seq.empty,
      executionContext = ExecutionContext.parasitic,
      sortUpdater = Some((_, sorting) => sorting.map(sort => s"${sort.field} ${sort.ascending}"))
    )
    var name: TableColumn[String, String] = null
    val root = page.open(new Page({
      tableView[String](source) {
        name = column[String, String]("Name") { sortable = true; sortKey = "name"; cell { item => text(item) {} } }
      }
    }))
    def header: ElementComponent = all(root).collectFirst {
      case element: ElementComponent if element.attribute("role").contains("columnheader") => element
    }.get
    orders.clear()
    page.click(header) shouldBe true
    orders.toSeq shouldBe Seq("name true")
    page.press(header, "Enter") shouldBe true
    orders.toSeq shouldBe Seq("name true", "name false")
    page.isPrevented shouldBe true
    page.press(header, "a") shouldBe false
    page.turn(name.sortableProperty.set(false))
    page.press(header, "Enter") shouldBe false
    page.errors shouldBe empty
  }

  "A router's link" should "be the page's for a plain click, and the browser's for any other" in {
    val page         = new PlayedPage
    val visited      = mutable.ArrayBuffer.empty[String]
    var link: Anchor = null
    page.open(new Page({
      RouterLinkHandler.provide(
        RouterLinkHandler(navigate = visited += _, currentPath = Property("/"), hrefForAppPath = path => s"/app$path")
      )
      link = RouterLink.routerLink("/customers") { text("Customers") {} }
    }))
    page.click(link) shouldBe true
    page.isPrevented shouldBe true
    visited.toSeq shouldBe Seq("/app/customers")
    page.click(link, Ctrl) shouldBe false
    page.isPrevented shouldBe false
    page.turn(link.setAttribute("target", "_blank"))
    page.click(link) shouldBe false
    visited should have size 1
  }

  private def all(component: AbstractComponent): Iterator[AbstractComponent] =
    Iterator(component) ++ component.children.iterator.flatMap(all)
}
