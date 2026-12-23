package com.anjunar.scalaee.ui.remote.testkit

import com.anjunar.scalaee.property.{computed, ListProperty, Property, Subscription}
import com.anjunar.scalaee.ui.browser.{EventRule, Keys}
import com.anjunar.scalaee.ui.component.{AbstractComponent, UiErrorHandler}
import com.anjunar.scalaee.ui.control.table.TableColumn.*
import com.anjunar.scalaee.ui.control.table.TableView.*
import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.ui.html.ElementComponent
import com.anjunar.scalaee.ui.html.EventDsl.on
import com.anjunar.scalaee.ui.html.TextComponent.text
import com.anjunar.scalaee.ui.remote.LivePage
import com.anjunar.scalaee.ui.statement.{foreach, when}
import org.scalatest.exceptions.TestFailedException
import org.scalatest.flatspec.AnyFlatSpec
import org.scalatest.matchers.should.Matchers

import java.util.concurrent.ConcurrentLinkedQueue
import scala.collection.mutable

/** What a user does with a page, without a browser. */
class ScreenSpec extends AnyFlatSpec with Matchers {

  private final class Tag(val tagName: String)(body: Tag ?=> Unit) extends ElementComponent {
    override def compose(): Unit = DslLayer.render(this)(body(using this))
  }

  private def tag(name: String, attributes: (String, String)*)(body: Tag ?=> Unit)(using AbstractComponent): Tag =
    DslLayer.child(new Tag(name)({ attributes.foreach((key, value) => summon[Tag].setAttribute(key, value)); body })) {}

  /** A page and the window that shows it, with the batches of a thread of the page's handed over when the test looks. */
  private final class Shown(body: Tag ?=> Unit) {
    val errors                  = mutable.ArrayBuffer.empty[String]
    val said                    = mutable.ArrayBuffer.empty[String]
    private val come            = new ConcurrentLinkedQueue[String]
    private val note: UiErrorHandler = (error, _) => { val _ = errors += error.getMessage }
    val page                    = new LivePage(errors = note)
    val screen: Screen          = new Screen(new Screen.Line {
      def look(): Unit     = while (!come.isEmpty) screen.receive(come.poll())
      def answered(): Unit = { look(); assert(screen.isAnswered) }
    })
    private var connection = Subscription.empty

    def connect(): Unit = {
      connection = page.connect(screen.applied)(batch => { val _ = come.add(batch) })
      screen.connect { message => said += message; page.receive(message) }
    }
    def disconnect(): Unit = { connection.close(); screen.disconnect() }

    connect()
    page.open(new Tag("main")(body))
    screen.look()
    export screen.{all, button, exists, field, link, one, text}
  }

  /** What the handlers have heard. */
  private final class Log {
    private val heard = mutable.ArrayBuffer.empty[String]
    def add(what: String): Unit = heard += what
    def clear(): Unit           = heard.clear()
    def asSeq: Seq[String]      = heard.toSeq
  }

  private def shown(body: Tag ?=> Unit): Shown = new Shown(body)

  "A window" should "read what a user reads" in {
    val isOpen = Property(false)
    val page   = shown {
      tag("h1") { text("Customers") {} }
      tag("p") { tag("b") { text("two") {} }; text(" words") {}; tag("br") {}; text("a line") {} }
      tag("p", "hidden" -> "") { text("a secret") {} }
      tag("p", "style" -> "display: none") { text("another") {} }
      tag("style") { text("p { color: red }") {} }
      when(isOpen) { text("open") {} }
      tag("button", "type" -> "button") { on("click")(_ => isOpen.set(!isOpen.get)); text("more") {} }
    }
    page.text shouldBe "Customers two words a line more"
    page.button("more").click()
    page.text shouldBe "Customers two words a line open more"
    page.one("p[hidden]").isShown shouldBe false
  }

  it should "find what a style sheet finds, and say what it does not" in {
    val page = shown {
      tag("ul", "id" -> "first", "class" -> "list wide") { (1 to 3).foreach(number => tag("li", "data-number" -> s"$number") { tag("span") { text(s"$number") {} } }) }
      tag("p") { tag("span") { text("4") {} } }
    }
    page.all("li").map(_.text) shouldBe Seq("1", "2", "3")
    page.all("ul > li > span, p span").map(_.text) shouldBe Seq("1", "2", "3", "4")
    page.all("ul > span") shouldBe empty
    page.one("#first.wide [data-number='2']").text shouldBe "2"
    page.all("li:not([data-number=2])").map(_.text) shouldBe Seq("1", "3")
    page.one("li", "3").attribute("data-number") shouldBe Some("3")
    page.one("ul").one("li[data-number$=1]").text shouldBe "1"
    (the[ScreenException] thrownBy page.one("li")).getMessage shouldBe "There are 3 elements for 'li' in <main>: <li>, <li>, <li>"
    (the[ScreenException] thrownBy page.button("Save")).getMessage shouldBe "There is no button 'Save' in <main>, which reads: 1 2 3 4"
    an[IllegalArgumentException] should be thrownBy page.all("li:hover")
  }

  it should "let the user fill in a form and send it" in {
    val log  = new Log
    val page = shown {
      tag("form") {
        on("submit", EventRule.prevent)(_ => log.add("sent"))
        tag("label", "for" -> "name") { text("Name *") {} }
        tag("input", "id" -> "name", "required" -> "") {
          on("input")(event => log.add(s"input ${event.value}"))
          on("change")(event => log.add(s"change ${event.value}"))
          on("blur")(_ => log.add("blur"))
        }
        tag("label") { text("Note") {}; tag("textarea") { on("input")(event => log.add(s"note ${event.value}")) } }
        tag("label") { text("Town") {}; tag("select") {
          on("change")(event => log.add(s"town ${event.value}"))
          tag("option", "value" -> "b") { text("Berlin") {} }
          tag("option", "value" -> "k") { text("Kiel") {} }
        } }
        tag("label") { tag("input", "type" -> "checkbox") { on("change")(event => log.add(s"mail ${event.checked}")) }; text("Mail") {} }
        Seq("small", "large").foreach { size =>
          tag("input", "type" -> "radio", "name" -> "size", "value" -> size, "aria-label" -> size) { on("change")(event => log.add(s"$size ${event.checked}")) }
        }
        tag("button") { text("Save") {} }
      }
    }
    page.button("Save").click()
    log.asSeq shouldBe empty // the browser keeps it back
    page.field("Name").isFocused shouldBe true

    page.field("Name").enter("Ada")
    log.asSeq shouldBe Seq("input Ada")
    page.field("Note").enter("two\r\nlines")
    log.asSeq.drop(1) shouldBe Seq("change Ada", "blur", "note two\nlines")
    log.clear()

    page.field("Town").value shouldBe "b"
    page.field("Town").choose("Kiel")
    page.field("Mail").check()
    page.field("Mail").check()
    page.field("large").check()
    page.field("small").check()
    page.field("large").isChecked shouldBe false
    log.asSeq shouldBe Seq("town k", "mail true", "large true", "small true")
    log.clear()

    page.field("Name").press("Enter")
    page.button("Save").click()
    log.asSeq shouldBe Seq("sent", "blur", "sent")
  }

  it should "refuse what no user can do" in {
    val isOff = Property(false)
    val page  = shown {
      tag("input", "name" -> "fixed", "readonly" -> "") {}
      tag("fieldset") { tag("input", "name" -> "off") {}; summon[Tag].host.setProperty("disabled", true) }
      when(isOff.map(!_)) { tag("button", "type" -> "button") { on("click")(_ => isOff.set(true)); text("once") {} } }
    }
    val once = page.button("once")
    once.click()
    (the[ScreenException] thrownBy once.click()).getMessage should endWith("the page does not show it any more.")
    (the[ScreenException] thrownBy page.field("fixed").enter("x")).getMessage should endWith("it is only to be read.")
    (the[ScreenException] thrownBy page.field("off").enter("x")).getMessage should endWith("it is disabled.")
  }

  it should "keep to the listeners' rules" in {
    val log  = new Log
    val page = shown {
      on("click")(_ => log.add("page"))
      on("keydown", Keys("ArrowDown").ignoreInside(EventRule.Fields))(event => log.add(event.key))
      tag("div", "id" -> "stops") { on("click", EventRule.stop)(event => log.add(s"stops ${event.shift}")); text("stops") {} }
      tag("div", "id" -> "self") { on("click", EventRule.any.onlySelf)(_ => log.add("self")); tag("b") { text("inner") {} } }
      tag("input", "name" -> "field") {}
      tag("a", "href" -> "/elsewhere") { text("away") {} }
      tag("a", "href" -> "/here") { on("click", EventRule.prevent)(_ => log.add("here")); text("here") {} }
    }
    page.one("#stops").click(Modifier.Shift)
    page.one("b").click()
    page.one("#self").click()
    page.one("#self").press("ArrowDown")
    page.one("#self").press("ArrowUp")
    page.field("field").press("ArrowDown")
    log.asSeq shouldBe Seq("stops true", "page", "self", "page", "ArrowDown")
    page.link("here").click()
    page.screen.takeFollowed() shouldBe None
    page.link("away").click()
    page.screen.takeFollowed() shouldBe Some("/elsewhere")
  }

  it should "go on after an interruption with what the user did meanwhile" in {
    val count = Property(0)
    val page  = new Shown({
      tag("button", "type" -> "button") { on("click")(_ => count.set(count.get + 1)); text(count.map(n => s"$n clicks")) {} }
    })
    page.button("0 clicks").click()
    page.disconnect()
    a[TestFailedException] should be thrownBy page.button("1 clicks").click()
    page.text shouldBe "1 clicks"
    page.connect()
    page.text shouldBe "2 clicks"
  }

  it should "show the rows of a table that are in sight" in {
    val page = shown {
      val table = tableView[Int](ListProperty((1 to 1000)*)) {
        rowHeight = 30
        column[Int, String]("Number") { cell { number => text(s"No. $number") {} } }
      }
      tag("p", "id" -> "selected") { text(computed(s"${table.selectedIndexProperty()}")) {} }
    }
    page.one(".ui-table-viewport").showAs(400, 300)
    page.exists("[role=row]") shouldBe true
    page.text should include("No. 10 ")
    page.text should not include "No. 500 "
    page.one(".ui-table-viewport").scrollTo(30 * 499)
    page.text should include("No. 500 ")
    page.one("[role=gridcell]", "No. 502").click()
    page.one("#selected").text shouldBe "501"
  }

  it should "say a long text once and then what is new in it" in {
    val entered = Property("")
    val page    = shown(tag("textarea", "name" -> "long") { on("input")(event => entered.set(event.value)) })
    val long    = "0123456789" * 200
    page.field("long").enter(long)
    page.field("long").enter(s"${long}x")
    entered.get shouldBe s"${long}x"
    page.said.last should include("[2000,0,\"x\"]")
  }
}
