package com.anjunar.scalaee.ui.remote

import com.anjunar.scalaee.property.{ListProperty, Property}
import com.anjunar.scalaee.ui.browser.{AnchorPlace, HostElement, Watch}
import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.control.calendar.Calendar
import com.anjunar.scalaee.ui.control.table.TableColumn.*
import com.anjunar.scalaee.ui.control.table.TableView
import com.anjunar.scalaee.ui.control.table.TableView.*
import com.anjunar.scalaee.ui.control.table.forms.TableComboBoxCell.comboBoxCell
import com.anjunar.scalaee.ui.control.tabs.Tabs
import com.anjunar.scalaee.ui.forms.ComboBox
import com.anjunar.scalaee.ui.html.ElementComponent
import com.anjunar.scalaee.ui.html.TextComponent.text
import com.anjunar.scalaee.ui.viewport.Viewport
import org.scalatest.flatspec.AnyFlatSpec
import org.scalatest.matchers.should.Matchers

import java.time.LocalDate

/** The table's editors, its menu, and what else moves the focus, on a page of a server (ARCHITECTURE 16.7). */
class RemoteEditorSpec extends AnyFlatSpec with Matchers {

  private final class Row(name: String) {
    val name1    = Property(name)
    val isActive = Property(false)
    val role     = Property("author")
    val shelf    = Property("Backlog")
    val age      = Property(42)
  }

  private def all(component: AbstractComponent): Iterator[AbstractComponent] =
    Iterator(component) ++ component.children.iterator.flatMap(all)

  private class Shown(content: AbstractComponent ?=> Unit) {
    val page               = new PlayedPage
    var viewport: Viewport = null
    page.open(new Page({ viewport = Viewport.viewport { content } }))

    def elements(isIt: ElementComponent => Boolean): Vector[ElementComponent] =
      all(viewport).collect { case element: ElementComponent if isIt(element) => element }.toVector
    def withClass(name: String): Vector[ElementComponent] = elements(_.attribute("class").exists(_.split(" ").contains(name)))
    def element(name: String): ElementComponent           = withClass(name).head
    def tagged(tag: String): Vector[ElementComponent]     = elements(_.tagName == tag)

    def isFocused(target: ElementComponent): Boolean =
      page.commands.exists(command => command(0) == page.idOf(target) && (command(1) == Protocol.Focus || command(1) == Protocol.SelectText))
  }

  private final class Edited {
    val rows                  = Vector(new Row("Ada"), new Row("Bea"))
    val roles                 = ListProperty("author", "editor", "owner")
    var table: TableView[Row] = null
  }

  private def shown(edited: Edited) = new Shown({
    edited.table = tableView[Row](ListProperty(edited.rows*)) {
      editable = true
      column[Row, String]("Name") { cellValueFactory = _.value.name1; textFieldCell() }
      column[Row, Boolean]("Active") { cellValueFactory = _.value.isActive; checkBoxCell }
      column[Row, String]("Role") { cellValueFactory = _.value.role; choiceBoxCell(edited.roles) }
      column[Row, String]("Shelf") { cellValueFactory = _.value.shelf; comboBoxCell(ListProperty("Backlog", "Archive")) }
      column[Row, Int]("Age") {
        cellValueFactory = _.value.age
        convertingTextFieldCell(text => text.toIntOption.toRight("A whole number"))
      }
    }
  })

  private def cellOf(shown: Shown, row: Int, column: Int): ElementComponent = shown.withClass("ui-table-cell")(row * 5 + column)

  "A text in a table" should "be changed on a page of a server" in {
    val edited = new Edited
    val it     = shown(edited)
    import it.*
    page.happens(cellOf(it, 0, 0), "dblclick", 0, 0, 1, 2) shouldBe true
    val field = element("ui-table-text-field-cell__editor")
    page.shown(field).property[String]("value") shouldBe Some("Ada")
    isFocused(field) shouldBe true

    page.edited(field, "Grace")
    page.press(field, "Enter") shouldBe true
    page.isPrevented shouldBe true
    edited.rows.head.name1.get shouldBe "Grace"
    withClass("ui-table-text-field-cell__editor") shouldBe empty
    isFocused(edited.table) shouldBe true

    // Enter once more edits the cell with the focus, and Escape leaves it as it was.
    page.press(edited.table, "Enter") shouldBe true
    val again = element("ui-table-text-field-cell__editor")
    page.edit(again, "Hedy")
    page.press(again, "Escape") shouldBe true
    edited.rows.head.name1.get shouldBe "Grace"
    withClass("ui-table-text-field-cell__editor") shouldBe empty
    page.errors shouldBe empty
  }

  it should "say what is wrong with it" in {
    val edited = new Edited
    val it     = shown(edited)
    import it.*
    page.happens(cellOf(it, 1, 4), "dblclick", 0, 0, 1, 2)
    val field = element("ui-table-text-field-cell__editor")
    page.edited(field, "old")
    page.press(field, "Enter")
    page.shown(field).attribute("aria-invalid") shouldBe Some("true")
    val error = page.shown(field).attribute("aria-errormessage").get
    page.html should include(s"""id="$error"""")
    page.html should include("A whole number")
    page.edit(field, "43")
    page.shown(field).attribute("aria-invalid") shouldBe Some("false")
    page.press(field, "Tab", Protocol.Shift)
    edited.rows(1).age.get shouldBe 43
    edited.table.focusModel.focusedIndex shouldBe 1
    Option(edited.table.focusModel.focusedColumn).map(_.text) shouldBe Some("Shelf")
    page.errors shouldBe empty
  }

  "A check box in a table" should "be changed on a page of a server" in {
    val edited = new Edited
    val it     = shown(edited)
    import it.*
    val box = withClass("ui-table-check-box-cell__editor").head
    page.edit(box, true, "change") shouldBe true
    edited.rows.head.isActive.get shouldBe true
    page.press(box, "Enter") shouldBe true
    edited.rows.head.isActive.get shouldBe false
    page.shown(box).property[Boolean]("checked") shouldBe Some(false)
    page.press(box, "Tab") shouldBe false
    page.errors shouldBe empty
  }

  "A choice in a table" should "be made on a page of a server" in {
    val edited = new Edited
    val it     = shown(edited)
    import it.*
    page.happens(cellOf(it, 0, 2), "dblclick", 0, 0, 1, 2)
    val choice = tagged("select").head
    isFocused(choice) shouldBe true
    page.edit(choice, "1", "change") shouldBe true
    edited.rows.head.role.get shouldBe "editor"
    tagged("select") shouldBe empty

    // A value that is none of the choices: Enter means nothing until there is one.
    page.turn(edited.rows(1).role.set("guest"))
    page.happens(cellOf(it, 1, 2), "dblclick", 0, 0, 1, 2)
    val other = tagged("select").head
    page.press(other, "Enter") shouldBe false
    page.press(other, "Escape") shouldBe true
    tagged("select") shouldBe empty
    edited.rows(1).role.get shouldBe "guest"
    page.errors shouldBe empty
  }

  "A list in a table" should "be chosen from on a page of a server" in {
    val edited = new Edited
    val it     = shown(edited)
    import it.*
    page.happens(cellOf(it, 0, 3), "dblclick", 0, 0, 1, 2)
    val box = element("ui-combo-box")
    isFocused(box) shouldBe true
    val items = withClass("ui-combo-box__item")
    items should have size 2
    page.click(items(1)) shouldBe true
    edited.rows.head.shelf.get shouldBe "Archive"
    withClass("ui-combo-box") shouldBe empty
    page.browser.watching(Watch.Anchor, viewport) shouldBe empty

    page.happens(cellOf(it, 1, 3), "dblclick", 0, 0, 1, 2)
    val second = element("ui-combo-box")
    // The first Escape is the list's, the second one the editor's.
    page.press(second, "Escape") shouldBe true
    withClass("ui-combo-box") should have size 1
    page.press(second, "Escape") shouldBe true
    withClass("ui-combo-box") shouldBe empty
    page.errors shouldBe empty
  }

  "A combo box" should "have its list below it, as wide as itself" in {
    var box: ComboBox[String] = null
    val it                    = new Shown({
      box = ComboBox.comboBox[String]("city", standalone = true) { ComboBox.items = (0 until 100).map(n => s"City $n") }
    })
    import it.*
    page.click(box)
    val watches = page.browser.watches.values.filter(_.kind == Watch.Anchor).toVector
    watches should have size 1
    watches.head.nodes(1) shouldBe page.shown(box)
    AnchorPlace.of(watches.head.numbers).width shouldBe AnchorPlace.Absent
    val list = element("ui-combo-box__table")
    page.shown(list).style("--ui-w1") shouldBe Some("100%")
    withClass("ui-combo-box__item").size should (be >= 7 and be < 40)

    // It scrolls, in its own height.
    page.tells(element("ui-table-viewport"), Watch.Viewport, 300, 240, 285, 240, -1)
    page.scrolls(element("ui-table-viewport"), 36 * 50)
    val item = withClass("ui-combo-box__item").find(item => page.shown(item).asInstanceOf[HostElement].renderHtml().contains("City 52")).get
    page.click(item)
    box.valueProperty.get shouldBe "City 52"
    withClass("ui-combo-box__table") shouldBe empty
    page.errors shouldBe empty
  }

  it should "let the user choose several" in {
    var box: ComboBox[String] = null
    val it                    = new Shown({
      box = ComboBox.comboBox[String]("cities", standalone = true) {
        ComboBox.items = Seq("Berlin", "Rome", "Paris")
        ComboBox.multiSelect = true
        ComboBox.selectionText = _.mkString(" and ")
      }
    })
    import it.*
    page.click(box)
    page.click(withClass("ui-combo-box__item")(2))
    page.click(withClass("ui-combo-box__item")(0))
    page.html should include("Paris and Berlin")
    page.click(withClass("ui-combo-box__item")(2))
    box.selectionProperty.snapshot shouldBe Seq("Berlin")
    page.press(box, "Escape")
    withClass("ui-combo-box__item") shouldBe empty
    page.errors shouldBe empty
  }

  "The menu of a table's columns" should "hide and show them" in {
    var table: TableView[String] = null
    val it                       = new Shown({
      table = tableView[String](ListProperty("a")) {
        tableMenuButtonVisible = true
        Seq("A", "B", "C").foreach(name => column[String, String](name) { cell { item => text(item) {} } })
      }
    })
    import it.*
    val trigger = element("ui-table-column-menu-button")
    page.shown(trigger).property[Boolean]("disabled").getOrElse(page.shown(trigger).attribute("disabled").nonEmpty) shouldBe false
    page.click(trigger) shouldBe true
    val entries = withClass("ui-table-column-menu-item")
    entries should have size 3
    isFocused(entries(0)) shouldBe true
    val watch = page.browser.watches.values.find(_.kind == Watch.Anchor).get
    AnchorPlace.of(watch.numbers).alignsEnd shouldBe true
    page.press(entries(0), "ArrowUp") shouldBe true
    isFocused(entries(2)) shouldBe true
    page.click(entries(2)) shouldBe true
    table.visibleLeafColumns.get.map(_.text).mkString shouldBe "AB"
    page.shown(entries(2)).attribute("aria-checked") shouldBe Some("false")

    // What happens in the menu or at its button leaves it open, and anything else closes it.
    page.happens(entries(1), "pointerdown", 0, 0, 1, 2) shouldBe false
    page.happens(trigger, "pointerdown", 0, 0, 1, 2) shouldBe false
    page.happens(element("ui-table-cell"), "pointerdown", 0, 0, 1, 2) shouldBe true
    withClass("ui-table-column-menu-item") shouldBe empty
    page.shown(trigger).attribute("aria-expanded") shouldBe Some("false")

    page.press(trigger, "ArrowUp") shouldBe true
    isFocused(withClass("ui-table-column-menu-item").last) shouldBe true
    page.press(withClass("ui-table-column-menu-item").last, "Escape") shouldBe true
    isFocused(trigger) shouldBe true
    page.errors shouldBe empty
  }

  "A calendar" should "move the focus to the day" in {
    var calendar: Calendar = null
    val it                 = new Shown({ calendar = Calendar.calendar(Property(Some(LocalDate.of(2026, 12, 22)))) {} })
    import it.*
    page.turn(calendar.focusedDateProperty.set(LocalDate.of(2026, 12, 31)))
    page.turn(calendar.showMonth(java.time.YearMonth.of(2026, 12)))
    def day(date: String) = elements(element => page.shown(element).attribute("data-date").contains(date)).head
    page.press(day("2026-12-31"), "ArrowRight") shouldBe true
    calendar.visibleMonthProperty.get.getMonthValue shouldBe 1
    isFocused(day("2027-01-01")) shouldBe true
    page.errors shouldBe empty
  }

  "Tabs" should "say which panel belongs to which" in {
    val it = new Shown({
      val _ = Tabs.tabs {
        Tabs.tab("One") { text("first") {} }
        Tabs.tab("Two") { text("second") {} }
      }
    })
    import it.*
    val tabs = elements(_.attribute("role").contains("tab"))
    val controls = page.shown(tabs.head).attribute("aria-controls").get
    page.html should include(s"""id="$controls"""")
    page.errors shouldBe empty
  }
}
