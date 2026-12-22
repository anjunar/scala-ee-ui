package com.anjunar.scalaee.ui.control.table

import com.anjunar.scalaee.ui.control.ListOperations.*
import com.anjunar.scalaee.ui.ssr.{SsrRoot, UiServer}
import com.anjunar.scalaee.ui.html.ElementComponent
import com.anjunar.scalaee.ui.control.table.TableColumn.*
import com.anjunar.scalaee.ui.control.table.TableView.*
import com.anjunar.scalaee.ui.component.{AbstractComponent, Runtime}
import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.ui.html.TextComponent.text
import com.anjunar.scalaee.property.{computed, ReadOnlyListProperty, Subscription, ListProperty, Property, ReadOnlyProperty}
import com.anjunar.scalaee.ui.browser.testkit.UiSuite
import com.anjunar.scalaee.ui.control.data.ListDataSource
import org.scalatest.flatspec.AnyFlatSpec
import org.scalatest.matchers.should.Matchers

import scala.collection.mutable
import scala.scalajs.js

class TableCellSpec extends AnyFlatSpec with UiSuite with Matchers {

  private final class Person(val name: Property[String], var snapshot: String = "initial")

  private def mountTable[S](items: ReadOnlyListProperty[S])(
      configure: TableView[S] ?=> Unit
  ): (AbstractComponent, TableView[S], SsrRoot) =
    mountTable(ListDataSource.of(items))(configure)

  private def mountTable[S](source: ListDataSource[S])(
      configure: TableView[S] ?=> Unit
  ): (AbstractComponent, TableView[S], SsrRoot) = {
    val cursor              = new SsrRoot()
    var table: TableView[S] = null
    val root                = Runtime.mountRoot(
      new ElementComponent {
        override val tagName                       = "main"
        override def compose(): Unit = DslLayer.render(this) {
          table = tableView(source)(configure)
        }
      },
      cursor,
      UiServer.environment()
    )
    (root, table, cursor)
  }

  "TableCell values" should "observe values and detach the old binding when the factory or row changes" in {
    val first                                   = new Person(Property("Ada"))
    val replacement                             = new Person(Property("Grace"))
    val values                                  = ListProperty(first)
    val observed                                = new WatchedValue(first.name)
    val alternative                             = new WatchedValue(Property("Augusta"))
    var nameColumn: TableColumn[Person, String] = null

    val (root, table, cursor) = mountTable(values) {
      nameColumn = column[Person, String]("Name") {
        cellValueFactory = _ => observed.property
      }
    }
    observed.isObserved shouldBe true
    cursor.collectHtml() should include("Ada")
    first.name.set("Lovelace")
    cursor.collectHtml() should include("Lovelace")
    nameColumn.getCellData(0) shouldBe "Lovelace"
    nameColumn.getCellObservableValue(first) shouldBe observed.property
    nameColumn.getCellData(99) shouldBe null

    nameColumn.cellValueFactoryProperty.set(Some(_ => alternative.property))
    observed.isObserved shouldBe false
    alternative.isObserved shouldBe true
    cursor.collectHtml() should include("Augusta")

    nameColumn.cellValueFactoryProperty.set(Some(features => features.value.name))
    alternative.isObserved shouldBe false
    values.update(0, replacement)
    first.name.set("obsolete")
    cursor.collectHtml() should not include "obsolete"
    replacement.name.set("Hopper")
    cursor.collectHtml() should include("Hopper")

    nameColumn.cellValueFactoryProperty.set(Some(_ => observed.property))
    Runtime.unmount(root)
    observed.isObserved shouldBe false
    nameColumn.tableViewProperty.get shouldBe null
  }

  it should "retain overlapping row cells through scrolling, viewport measurement and height changes" in {
    val values                = ListProperty((0 until 60)*)
    val cells                 = mutable.Map.empty[Int, TableCell[Int, Int]]
    val mounts                = mutable.Map.empty[Int, Int].withDefaultValue(0)
    val (root, table, cursor) = mountTable(values) {
      columnResizePolicy = ColumnResizePolicy.FlexLastColumn
      scrolling = true
      summon[TableView[Int]].viewportHeightProperty.set(64)
      column[Int, Int]("Index") {
        cellValueFactory = features => Property(features.value)
        cellFactory = _ =>
          new TableCell[Int, Int] {
            override protected def renderContent(using AbstractComponent): Unit = {
              val index = indexProperty.get
              cells(index) = this
              mounts(index) += 1
              text(itemProperty.map(_.toString)) {}
            }
          }
      }
    }
    val retained = cells(3)
    val first    = cells(0)
    retained.tableView shouldBe table
    retained.tableColumn.tableViewProperty.get shouldBe table
    retained.tableRow.indexProperty.get shouldBe 3

    table.scrollTopProperty.set(256)
    cells(3) should be theSameInstanceAs retained
    mounts(3) shouldBe 1
    first.isDisposed shouldBe true
    cells.contains(14) shouldBe true

    table.scrollTopProperty.set(64)
    cells(3) should be theSameInstanceAs retained
    mounts(0) shouldBe 2
    table.applyViewportSize(1200, 96)
    table.rowHeightProperty.set(40)
    cells(3) should be theSameInstanceAs retained
    retained.host.style("width") shouldBe Some("1200px")
    cursor.collectHtml() should include("top: 120px")

    Runtime.unmount(root)
    retained.isDisposed shouldBe true
  }

  it should "attach direct column additions, detach their subscriptions and support reattachment" in {
    val values                = ListProperty("Ada")
    val (root, table, cursor) = mountTable(values) {}
    val nameColumn            = new TableColumn[String, String]("Name")
    nameColumn.cellValueFactoryProperty.set(Some(features => Property(features.value)))
    table.columns.add(nameColumn)
    nameColumn.tableViewProperty.get shouldBe table
    cursor.collectHtml() should include("Ada")

    var widthUpdates = 0
    val subscription = table.renderedWidthsProperty.observe(_ => widthUpdates += 1)
    table.columns.removeAt(0)
    nameColumn.tableViewProperty.get shouldBe null
    nameColumn.isDisposed shouldBe false
    val detachedUpdates = widthUpdates
    nameColumn.prefWidthProperty.set(500)
    widthUpdates shouldBe detachedUpdates
    cursor.collectHtml() should not include "Ada"

    table.columns.add(nameColumn)
    cursor.collectHtml() should include("Ada")
    val attachedUpdates = widthUpdates
    nameColumn.prefWidthProperty.set(300)
    widthUpdates shouldBe attachedUpdates + 1
    subscription.close()
    Runtime.unmount(root)
    nameColumn.isDisposed shouldBe true
  }

  it should "reject invalid column mutations before changing the list or its mounted cells" in {
    val values                            = ListProperty("Ada")
    var name: TableColumn[String, String] = null
    val (root, table, cursor)             = mountTable(values) {
      name = column[String, String]("Name") { cell(value => text(value) {}) }
    }
    val (otherRoot, other, _) = mountTable(values) {}
    val disposed              = new TableColumn[String, String]("Disposed")
    disposed.dispose()
    val before = cursor.collectHtml()
    intercept[IllegalArgumentException](table.columns.add(name))
    intercept[IllegalArgumentException](table.columns.insert(0, name))
    intercept[IllegalArgumentException](table.columns.insertAll(0, Seq(name)))
    intercept[IllegalArgumentException](table.columns.setAll(Seq(name, name)))
    intercept[IllegalArgumentException](table.columns.patchInPlace(0, Seq(name, name), 1))
    intercept[IllegalArgumentException](table.columns.update(0, disposed))
    intercept[IllegalArgumentException](other.columns.add(name))
    table.columns.toVector shouldBe Vector(name)
    other.columns shouldBe empty
    name.tableViewProperty.get shouldBe table
    cursor.collectHtml() shouldBe before
    table.columns.clear()
    other.columns.add(name)
    name.tableViewProperty.get shouldBe other
    Runtime.unmount(root)
    name.isDisposed shouldBe false
    Runtime.unmount(otherRoot)
    name.isDisposed shouldBe true
  }

  "TableColumn trees" should "derive ownership, visible leaves, group widths and multi-row headers" in {
    val values                              = ListProperty("Ada")
    var group: TableColumn[String, Any]     = null
    var first: TableColumn[String, String]  = null
    var second: TableColumn[String, String] = null
    val (root, table, cursor)               = mountTable(values) {
      group = columnGroup[String]("Identity") {
        first = column[String, String]("First") {
          prefWidth = 120
          cell(value => text(value) {})
        }
        second = column[String, String]("Second") {
          prefWidth = 180
          cell(value => text(value.reverse) {})
        }
      }
    }

    table.columns.toVector shouldBe Vector(group)
    group.columns.toVector shouldBe Vector(first, second)
    first.parentColumn shouldBe group
    second.parentColumn shouldBe group
    group.parentColumn shouldBe null
    Seq(group, first, second).foreach(_.tableViewProperty.get shouldBe table)
    table.visibleLeafColumns.get shouldBe Vector(first, second)
    group.width shouldBe (first.width + second.width +- 0.001)

    val initialHtml = cursor.collectHtml()
    initialHtml should include("ui-table-header-cell-group")
    initialHtml should include("aria-colspan=\"2\"")
    initialHtml should include("grid-row: 1 / span 1")
    initialHtml should include("grid-row: 2 / span 1")
    initialHtml should include("aria-rowcount=\"3\"")
    // One header row per depth; the body row continues below both.
    initialHtml should include("class=\"ui-table-header-row\" role=\"row\" aria-rowindex=\"1\"")
    initialHtml should include("class=\"ui-table-header-row\" role=\"row\" aria-rowindex=\"2\"")
    initialHtml should include("role=\"row\" aria-rowindex=\"3\"")

    first.visible = false
    table.visibleLeafColumns.get shouldBe Vector(second)
    group.width shouldBe (second.width +- 0.001)
    cursor.collectHtml() should not include "First"

    group.visible = false
    table.visibleLeafColumns.get shouldBe empty
    cursor.collectHtml() should include("ui-table-placeholder")
    Runtime.unmount(root)
    Seq(group, first, second).foreach(_.isDisposed shouldBe true)
  }

  it should "validate dynamic child mutations atomically and preserve detached subtrees" in {
    val values                = ListProperty("Ada")
    val (root, table, cursor) = mountTable(values) {}
    val group                 = new TableColumn[String, Any]("Group")
    val first                 = new TableColumn[String, String]("First")
    val second                = new TableColumn[String, String]("Second")
    first.setCellRenderer(value => text(value) {})
    second.setCellRenderer(value => text(value.reverse) {})
    group.columns.setAll(Seq(first, second))
    table.columns.add(group)

    table.visibleLeafColumns.get shouldBe Vector(first, second)
    intercept[IllegalArgumentException](group.columns.add(first))
    intercept[IllegalArgumentException](first.columns.add(group))
    group.columns.toVector shouldBe Vector(first, second)
    table.columns.toVector shouldBe Vector(group)

    group.columns.removeAt(0) shouldBe first
    first.parentColumn shouldBe null
    first.tableViewProperty.get shouldBe null
    first.isDisposed shouldBe false
    table.visibleLeafColumns.get shouldBe Vector(second)
    cursor.collectHtml() should not include "First"

    group.columns.insert(0, first)
    first.parentColumn shouldBe group
    first.tableViewProperty.get shouldBe table
    table.columns.clear()
    Seq(group, first, second).foreach(_.tableViewProperty.get shouldBe null)
    group.columns.toVector shouldBe Vector(first, second)

    val (otherRoot, other, _) = mountTable(values) {}
    other.columns.add(group)
    Seq(group, first, second).foreach(_.tableViewProperty.get shouldBe other)
    Runtime.unmount(root)
    Seq(group, first, second).foreach(_.isDisposed shouldBe false)
    Runtime.unmount(otherRoot)
    Seq(group, first, second).foreach(_.isDisposed shouldBe true)
  }

  it should "compose arbitrarily nested groups through the Scala DSL" in {
    val values                             = ListProperty("Ada")
    var outer: TableColumn[String, Any]    = null
    var inner: TableColumn[String, Any]    = null
    var first: TableColumn[String, String] = null
    var last: TableColumn[String, String]  = null
    var year: TableColumn[String, String]  = null
    val (root, table, cursor)              = mountTable(values) {
      outer = columnGroup[String]("Person") {
        inner = columnGroup[String]("Name") {
          first = column[String, String]("First") {}
          last = column[String, String]("Last") {}
        }
        year = column[String, String]("Year") {}
      }
    }

    outer.columns.toVector shouldBe Vector(inner, year)
    inner.columns.toVector shouldBe Vector(first, last)
    table.visibleLeafColumns.get shouldBe Vector(first, last, year)
    cursor.collectHtml() should include("aria-colspan=\"3\"")
    cursor.collectHtml() should include("aria-rowspan=\"2\"")
    cursor.collectHtml() should include("grid-template-rows: repeat(3,")
    Runtime.unmount(root)
  }

  it should "refresh unobserved data in both value columns and existing row renderers" in {
    val person                = new Person(Property("Ada"))
    val values                = ListProperty(person)
    val (root, table, cursor) = mountTable(values) {
      column[Person, String]("Value") {
        cellValueFactory = features => Property("value:" + features.value.snapshot)
      }
      column[Person, String]("Renderer") {
        cell { row => text("renderer:" + row.snapshot) {} }
      }
    }
    person.snapshot = "updated"
    table.refresh()
    cursor.collectHtml() should include("value:updated")
    cursor.collectHtml() should include("renderer:updated")
    person.snapshot = "notified"
    values.notified()
    cursor.collectHtml() should include("value:notified")
    cursor.collectHtml() should include("renderer:notified")
    Runtime.unmount(root)
    table.refresh()
  }

  it should "replace only the affected column's renderer" in {
    val values                               = ListProperty("Ada")
    var renders                              = 0
    var changed: TableColumn[String, String] = null
    val (root, table, cursor)                = mountTable(values) {
      column[String, String]("Unchanged") {
        cell { value => renders += 1; text(value) {} }
      }
      changed = column[String, String]("Changed") {
        cell { value => text("before:" + value) {} }
      }
    }
    changed.setCellRenderer(value => text("after:" + value) {})
    renders shouldBe 1
    cursor.collectHtml() should include("after:Ada")
    cursor.collectHtml() should not include "before:Ada"
    Runtime.unmount(root)
  }

  it should "provide the standard control cell factories through the Scala DSL" in {
    final class EditableRow(
        val name: Property[String],
        val active: Property[Boolean],
        val role: Property[String],
        val progress: Property[Double],
        val age: Property[Int]
    )
    val row = new EditableRow(
      Property("Ada"),
      Property(true),
      Property("author"),
      Property(0.65),
      Property(42)
    )
    val roles                                           = ListProperty("author", "editor")
    var nameColumn: TableColumn[EditableRow, String]    = null
    var activeColumn: TableColumn[EditableRow, Boolean] = null
    var roleColumn: TableColumn[EditableRow, String]    = null
    var ageColumn: TableColumn[EditableRow, Int]        = null
    val (root, table, cursor)                           = mountTable(ListProperty(row)) {
      editable = true
      nameColumn = column[EditableRow, String]("Name") {
        cellValueFactory = _.value.name
        textFieldCell()
      }
      activeColumn = column[EditableRow, Boolean]("Active") {
        cellValueFactory = _.value.active
        checkBoxCell
      }
      roleColumn = column[EditableRow, String]("Role") {
        cellValueFactory = _.value.role
        choiceBoxCell(roles, _.capitalize)
      }
      column[EditableRow, Double]("Progress") {
        cellValueFactory = _.value.progress
        progressBarCell
      }
      ageColumn = column[EditableRow, Int]("Age") {
        cellValueFactory = _.value.age
        convertingTextFieldCell(text => text.toIntOption.toRight("Whole number required"))
      }
    }

    cursor.collectHtml() should include("ui-table-text-field-cell__display")
    cursor.collectHtml() should include("ui-table-check-box-cell__editor")
    cursor.collectHtml() should include("ui-table-choice-box-cell__display")
    cursor.collectHtml() should include("ui-table-progress-bar-cell__fill")
    cursor.collectHtml() should include("width: 65%")
    cursor.collectHtml() should include("aria-valuenow=\"65\"")
    table.edit(0, nameColumn) shouldBe true
    cursor.collectHtml() should include("ui-table-text-field-cell__editor")
    table.commitEdit("Grace") shouldBe true
    row.name.get shouldBe "Grace"
    cursor.collectHtml() should include("ui-table-text-field-cell__display")
    table.edit(0, activeColumn) shouldBe true
    table.commitEdit(false) shouldBe true
    row.active.get shouldBe false
    table.edit(0, roleColumn) shouldBe true
    cursor.collectHtml() should include("ui-table-choice-box-cell__editor")
    cursor.collectHtml() should include("Editor")
    table.commitEdit("editor") shouldBe true
    row.role.get shouldBe "editor"
    table.edit(0, ageColumn) shouldBe true
    cursor.collectHtml() should include("ui-table-text-field-cell__editor-host")
    table.commitEdit(43) shouldBe true
    row.age.get shouldBe 43
    Runtime.unmount(root)
  }

  it should "project visibility into headers, cells, widths and leaf lookups without remounting other cells" in {
    val source                                = ListProperty("Ada")
    val shown                                 = Property(false)
    var first: TableColumn[String, String]    = null
    var second: TableColumn[String, String]   = null
    val observed                              = new WatchedValue(Property("observed"))
    var firstMounts                           = 0
    var secondMounts                          = 0
    var secondCell: TableCell[String, String] = null
    val (root, table, cursor)                 = mountTable(source) {
      columnResizePolicy = ColumnResizePolicy.FlexLastColumn
      first = column[String, String]("First") {
        visible = shown
        cellValueFactory = _ => observed.property
        cell { value => firstMounts += 1; text("first:" + value) {} }
      }
      second = column[String, String]("Second") {
        cellFactory = _ =>
          new TableCell[String, String] {
            override protected def renderContent(using AbstractComponent): Unit = {
              secondMounts += 1
              secondCell = this
              text("second") {}
            }
          }
      }
    }
    table.visibleLeafColumns.get shouldBe Vector(second)
    table.getVisibleLeafIndex(first) shouldBe -1
    table.getVisibleLeafColumn(-1) shouldBe null
    table.getVisibleLeafColumn(1) shouldBe null
    table.getVisibleLeafColumn(0) shouldBe second
    cursor.collectHtml() should not include "First"
    firstMounts shouldBe 0
    observed.isObserved shouldBe false
    table.renderedWidthsProperty.get shouldBe Vector(800.0)
    val retained = secondCell

    shown.set(true)
    table.visibleLeafColumns.get shouldBe Vector(first, second)
    table.getVisibleLeafIndex(second) shouldBe 1
    firstMounts shouldBe 1
    observed.isObserved shouldBe true
    secondCell should be theSameInstanceAs retained
    secondMounts shouldBe 1
    retained.host.style("width") shouldBe Some("400px")
    cursor.collectHtml() should include("first:Ada")

    first.visible = false
    observed.isObserved shouldBe false
    retained.host.style("width") shouldBe Some("800px")
    secondMounts shouldBe 1
    first.tableViewProperty.get shouldBe table
    first.isDisposed shouldBe false
    Runtime.unmount(root)
  }

  it should "show the placeholder without visible columns and restore rows and selection when shown again" in {
    val source                            = ListProperty("Ada")
    var name: TableColumn[String, String] = null
    val (root, table, cursor)             = mountTable(source) {
      placeholder { text("No visible data") {} }
      name = column[String, String]("Name") { cell(value => text(value) {}) }
    }
    table.select(0)
    name.visible = false
    cursor.collectHtml() should include("No visible data")
    cursor.collectHtml() should not include "ui-table-row-slot"
    table.selectedItemProperty.get shouldBe "Ada"
    table.renderedWidthsProperty.get shouldBe Vector.empty
    name.visible = true
    cursor.collectHtml() should not include "No visible data"
    cursor.collectHtml() should include("ui-table-row-selected")
    cursor.collectHtml() should include("Ada")
    Runtime.unmount(root)
  }

  it should "release visibility listeners on detach and keep the visible projection ordered after replacement" in {
    val source                = ListProperty("Ada")
    val (root, table, cursor) = mountTable(source) {}
    val first                 = new TableColumn[String, String]("First")
    val hidden                = new TableColumn[String, String]("Hidden")
    val last                  = new TableColumn[String, String]("Last")
    hidden.visible = false
    table.columns.setAll(Seq(first, hidden, last))
    table.visibleLeafColumns.get shouldBe Vector(first, last)
    table.columns.setAll(Seq(last, first))
    table.visibleLeafColumns.get shouldBe Vector(last, first)
    var changes      = 0
    val subscription = table.visibleLeafColumns.onChange((_, _) => changes += 1)
    hidden.visible = true
    changes shouldBe 0
    table.visibleLeafColumns.get shouldBe Vector(last, first)
    table.columns.add(hidden)
    table.visibleLeafColumns.get shouldBe Vector(last, first, hidden)
    subscription.close()
    Runtime.unmount(root)
  }

  it should "rebind row, cell, CSS and ARIA state when the selection model changes" in {
    val source                                  = ListProperty("Ada")
    var name: TableColumn[String, String]       = null
    var renderedCell: TableCell[String, String] = null
    val (root, table, cursor)                   = mountTable(source) {
      name = column[String, String]("Name") {
        cellFactory = _ =>
          new TableCell[String, String] {
            override protected def renderContent(using AbstractComponent): Unit = {
              renderedCell = this
              text("Ada") {}
            }
          }
      }
    }

    val original = table.selectionModel
    original.select(0)
    cursor.collectHtml() should include("ui-table-row-selected")
    renderedCell.selectedProperty.get shouldBe false

    val replacement = new TableSelectionModel(table)
    replacement.selectionMode = TableSelectionMode.Multiple
    replacement.cellSelectionEnabled = true
    replacement.select(0, name)
    table.selectionModel = replacement

    renderedCell.selectedProperty.get shouldBe true
    cursor.collectHtml() should include("ui-table-cell-selected")
    cursor.collectHtml() should not include "ui-table-row-selected"
    table.host.attribute("aria-multiselectable") shouldBe Some("true")
    table.host.attribute("class").get should include("ui-table-view-cell-selection")

    table.selectionModel = original
    renderedCell.selectedProperty.get shouldBe false
    cursor.collectHtml() should include("ui-table-row-selected")
    table.host.attribute("aria-multiselectable") shouldBe Some("false")
    table.host.attribute("class").get should not include "ui-table-view-cell-selection"
    Runtime.unmount(root)
  }

  it should "expose the enclosing cell's own index/selected/editing state to a lightweight cell renderer (D05)" in {
    val source                            = ListProperty("Ada", "Grace")
    var name: TableColumn[String, String] = null
    val (root, table, cursor)             = mountTable(source) {
      editable = true
      name = column[String, String]("Name") {
        cellValueFactory = features => Property(features.value)
        cell { value =>
          val self = TableCell.enclosingCell
          text(computed {
            val selected = self.selectedProperty()
            val editing  = self.editingProperty()
            s"${self.indexProperty.get}:$value" +
              (if (selected) ":selected" else "") +
              (if (editing) ":editing" else "")
          }) {}
        }
      }
    }
    cursor.collectHtml() should include("0:Ada")
    cursor.collectHtml() should include("1:Grace")
    cursor.collectHtml() should not include ":selected"
    cursor.collectHtml() should not include ":editing"

    table.selectionModel.cellSelectionEnabled = true
    table.selectionModel.clickCell(0, name, toggle = false, extend = false)
    cursor.collectHtml() should include("0:Ada:selected")

    table.edit(0, name) shouldBe true
    cursor.collectHtml() should include("0:Ada:selected:editing")
    table.commitEdit("Ada")
    cursor.collectHtml() should not include ":editing"

    Runtime.unmount(root)
  }

  /** A cell value that tells whether a cell listens to it. 1.x's suite counted the listeners of a value of its own; a
    * value of Property is the core's and cannot be counted from outside. A derived value is evaluated at a write only
    * while something observes it, which is what `isObserved` asks: it writes and restores the value it is derived
    * from.
    */
  private final class WatchedValue(underlying: Property[String]) {
    private var evaluations = 0

    val property: ReadOnlyProperty[String] = computed { evaluations += 1; underlying() }

    def isObserved: Boolean = {
      val current = underlying.get
      val before  = evaluations
      underlying.set(current + "?")
      val evaluated = evaluations > before
      underlying.set(current)
      evaluated
    }
  }
}
