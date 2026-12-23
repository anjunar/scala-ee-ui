package com.anjunar.scalaee.ui.browsertests

import com.anjunar.scalaee.property.{ListProperty, Property}
import com.anjunar.scalaee.ui.browser.UiBrowser
import com.anjunar.scalaee.ui.component.{AbstractComponent, AbstractCustomComponent, Runtime}
import com.anjunar.scalaee.ui.control.calendar.Calendar
import com.anjunar.scalaee.ui.control.data.{RemoteListProperty, RemoteLoader, RemotePage}
import com.anjunar.scalaee.ui.control.table.TableColumn.*
import com.anjunar.scalaee.ui.control.table.TableView
import com.anjunar.scalaee.ui.control.table.TableView.*
import com.anjunar.scalaee.ui.control.table.forms.TableComboBoxCell.comboBoxCell
import com.anjunar.scalaee.ui.html.Div.div
import com.anjunar.scalaee.ui.html.StyleDsl.*
import com.anjunar.scalaee.ui.html.TextComponent.text
import com.anjunar.scalaee.ui.viewport.Viewport
import org.scalajs.dom

import java.time.LocalDate
import scala.concurrent.Future
import scala.scalajs.js
import scala.scalajs.js.annotation.{JSExport, JSExportTopLevel}

/** Test application only. Controls that move the browser's focus, or that edit in place (test/controls.spec.mjs). */
@JSExportTopLevel("controlFixtures")
object ControlFixtures {
  private var mounted: Page = null

  final class Page(content: AbstractComponent ?=> Unit) extends AbstractCustomComponent {
    override def compose(): Unit = { given AbstractComponent = this; val _ = Viewport.viewport { content } }
  }

  private def show(target: dom.Element)(content: AbstractComponent ?=> Unit): Unit = {
    if (mounted != null) Runtime.unmount(mounted)
    mounted = UiBrowser.render(target)(new Page(content))
  }

  @JSExport def calendar(target: dom.Element, date: String): Unit = show(target) {
    val _ = Calendar.calendar(Property(Some(LocalDate.parse(date)))) {
      val shown = summon[Calendar]
      shown.showMonth(java.time.YearMonth.from(LocalDate.parse(date)))
      shown.focusedDateProperty.set(LocalDate.parse(date))
    }
  }

  private final class Row(name: String) {
    val called   = Property(name)
    val isActive = Property(false)
    val role     = Property("author")
    val shelf    = Property("Backlog")
    val age      = Property(42)
  }
  private var rows = Vector.empty[Row]

  @JSExport def table(target: dom.Element): Unit = {
    rows = Vector(new Row("Ada"), new Row("Bea"))
    show(target) {
      val _ = tableView[Row](ListProperty(rows*)) {
        editable = true
        tableMenuButtonVisible = true
        rowHeight = 40
        column[Row, String]("Name") { cellValueFactory = _.value.called; textFieldCell() }
        column[Row, Boolean]("Active") { cellValueFactory = _.value.isActive; checkBoxCell }
        column[Row, String]("Role") { cellValueFactory = _.value.role; choiceBoxCell(ListProperty("author", "editor", "owner")) }
        column[Row, String]("Shelf") { cellValueFactory = _.value.shelf; comboBoxCell(ListProperty("Backlog", "Archive")) }
        column[Row, Int]("Age") {
          cellValueFactory = _.value.age
          convertingTextFieldCell(text => text.toIntOption.toRight("A whole number"))
        }
      }
    }
  }

  private var members: RemoteListProperty[String, (String, Int, Int)] = null

  /** A table that asks for its rows, 1000 for no word and 40 for any. */
  @JSExport def search(target: dom.Element): Unit = {
    members = RemoteListProperty[String, (String, Int, Int)](
      loader = RemoteLoader { (word, index, limit) =>
        val hits  = if (word.isEmpty) 1000 else 40
        val until = math.min(hits, index + limit)
        Future.successful(RemotePage((index until until).map(i => s"Member $i$word"), Some(index), None, Some(hits), Some(until < hits)))
      },
      initialQuery = ("", 0, 50),
      rangeQueryUpdater = Some((query, index, limit) => (query._1, index, limit))
    )
    show(target) {
      val _ = tableView[String](members) {
        rowHeight = 40
        summon[TableView[String]].setStyle("height", "300px")
        column[String, String]("Name") { cell { item => text(item) {} } }
      }
    }
  }
  @JSExport def look(word: String): Unit = { val _ = members.reload((word, 0, 50)) }

  /** A window in the middle, and room for the page to scroll. */
  @JSExport def window(target: dom.Element): Unit = show(target) {
    val _ = div { style { height = "3000px" } }
    val _ = Viewport.addWindow(Viewport.WindowConf("Offer", 400, 360, placement = Viewport.WindowPlacement.Centered) {})
  }

  /** What the row of this number holds. */
  @JSExport def row(index: Int): String = {
    val row = rows(index)
    s"${row.called.get} ${row.isActive.get} ${row.role.get} ${row.shelf.get} ${row.age.get}"
  }
}
