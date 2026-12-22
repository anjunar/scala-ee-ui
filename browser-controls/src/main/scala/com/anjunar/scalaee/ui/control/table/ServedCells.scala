package com.anjunar.scalaee.ui.control.table

import com.anjunar.scalaee.ui.component.{AbstractCustomComponent, Runtime}
import com.anjunar.scalaee.ui.html.ElementComponent

/** The cells of a row in a page that runs on a server: the nodes of [[TableColumnProjection]], without a holder for each
  * cell that follows its column. The table says when the columns are others or make their cells another way.
  */
private[table] final class ServedCells[S](table: TableView[S], make: TableColumn[S, ?] => TableCell[S, ?])
    extends AbstractCustomComponent {

  private final class Slot(val column: TableColumn[S, ?]) extends ElementComponent {
    val tagName: String             = "div"
    private var making: Any         = null
    private var cell: TableCell[S, ?] | Null = null

    override def compose(): Unit = {
      addClass("ui-table-column-slot")
      setStyle("display", "contents")
      fill()
    }

    /** A column that says how its cells are made while the page is being built is heard after the rows are there. */
    def fill(): Unit = if (making != column.cellMaking.get) {
      val previous = cell
      cell = null
      if (previous != null) Runtime.unmount(previous.nn)
      making = column.cellMaking.get
      cell = Runtime.mount(make(column), this)
    }
  }

  override def compose(): Unit = table.visibleLeafColumns.get.foreach(add)

  private def add(column: TableColumn[S, ?]): Slot = Runtime.mount(new Slot(column), this)
  private def slots: Vector[Slot]                  = children.map(_.asInstanceOf[Slot]).toVector

  def columnsChanged(): Unit = if (!isDisposed) {
    val wanted = table.visibleLeafColumns.get
    slots.filterNot(slot => wanted.contains(slot.column)).foreach(Runtime.unmount)
    val known = slots
    Runtime.reorderChildren(this, wanted.map(column => known.find(_.column eq column).getOrElse(add(column))))
  }

  def makingChanged(column: TableColumn[S, ?]): Unit =
    if (!isDisposed) slots.find(_.column eq column).foreach(_.fill())
}
