package com.anjunar.scalaee.ui.control.table

import com.anjunar.scalaee.ui.html.ElementComponent
import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.ui.html.EventDsl.{onClick, onDoubleClick}
import com.anjunar.scalaee.ui.html.TextComponent.text
import com.anjunar.scalaee.property.{Equality, Property, ReadOnlyProperty, Subscription}
import com.anjunar.scalaee.ui.browser.{Css, Engine}
import org.scalajs.dom.Element
import org.scalajs.dom.MouseEvent
import com.anjunar.scalaee.ui.control.DomElements

class TableCell[S, T] extends ElementComponent with TableState {
  override val tagName: String = "div"

  private var boundRow: TableRow[S] | Null             = null
  private var boundColumn: TableColumn[S, T] | Null    = null
  private var valueSubscription: Subscription          = Subscription.empty
  private var valueFactory: AnyRef | Null              = null

  // Every value the column reports is a change, also an equal one (1.x wrote it with setAlways).
  val itemProperty: Property[T | Null]            = Property[T | Null](null, Equality.never)
  val emptyProperty: Property[Boolean]            = Property(true)
  val editableProperty: Property[Boolean]         = Property(true)
  private val editingState                        = Property(false)
  val editingProperty: ReadOnlyProperty[Boolean]  = editingState
  private val focusedState                        = Property(false)
  val focusedProperty: ReadOnlyProperty[Boolean]  = focusedState
  private val selectedState                       = Property(false)
  val selectedProperty: ReadOnlyProperty[Boolean] = selectedState
  private val disabledState                       = Property(false)
  val disabledProperty: ReadOnlyProperty[Boolean] = disabledState
  private val indexState                          = Property(-1)
  val indexProperty: ReadOnlyProperty[Int]        = indexState

  override private[table] def tableStateProperty(state: Int): Property[Boolean] = state match {
    case TableState.Empty    => emptyProperty
    case TableState.Editable => editableProperty
    case TableState.Focused  => focusedState
    case TableState.Selected => selectedState
    case TableState.Disabled => disabledState
    case TableState.Editing  => editingState
  }

  private[table] def shownIndex: Int       = Option(boundRow).fold(-1)(_.shownIndex)
  private[table] def isEditableNow: Boolean = tableState(TableState.Editable)
  private[table] def isEmptyNow: Boolean    = tableState(TableState.Empty)

  def editable: Boolean                     = tableState(TableState.Editable)
  def editable_=(value: Boolean): Unit      = tableStateBecomes(TableState.Editable, value)
  def editing: Boolean                      = tableState(TableState.Editing)
  def tableRow: TableRow[S] | Null          = boundRow
  def tableColumn: TableColumn[S, T] | Null = boundColumn
  def tableView: TableView[S] | Null        =
    Option(boundColumn).fold[TableView[S] | Null](null)(_.tableViewProperty.get)

  private[control] def bind(row: TableRow[S], column: TableColumn[S, T]): Unit = {
    require(
      boundRow == null && !isBound && !isDisposed,
      "A cell factory must return a fresh, unmounted TableCell"
    )
    boundRow = row
    boundColumn = column
    indexState.set(row.shownIndex)
    tableStateBecomes(TableState.Empty, row.isPlaceholder)
  }

  override private[table] def tableStateChanged(state: Int): Unit = {
    val isOn = tableState(state)
    state match {
      case TableState.Focused  => showClass("ui-table-cell-focused", isOn)
      case TableState.Editing  => showClass("ui-table-cell-editing", isOn)
      case TableState.Selected =>
        showClass("ui-table-cell-selected", isOn)
        setAttribute("aria-selected", isOn.toString)
      case TableState.Disabled =>
        showClass("ui-table-cell-disabled", isOn)
        setAttribute("aria-disabled", isOn.toString)
      case _ => () // the application sets these too: compose listens to them
    }
  }

  // --- what the table tells its cells ---------------------------------------------------------------------------------

  private def isAt(position: TablePosition[S] | Null): Boolean =
    position != null && position.nn.row == shownIndex && (position.nn.tableColumn eq boundColumn)

  private[table] def onTableFocus(position: TablePosition[S] | Null): Unit =
    tableStateBecomes(TableState.Focused, isAt(position))

  private[table] def onTableEditing(position: TablePosition[S] | Null): Unit =
    tableStateBecomes(TableState.Editing, isAt(position))

  private[table] def onTableSelection(model: TableSelectionModel[S]): Unit =
    tableStateBecomes(
      TableState.Selected,
      model.cellSelectionEnabled && model.isSelected(shownIndex, boundColumn.nn)
    )

  private[table] def onTableEditability(): Unit =
    for (column <- Option(boundColumn); table <- Option(tableView))
      setAttribute(
        "aria-readonly",
        (!table.editableProperty.get || !table.isColumnEditable(column) || !isEditableNow).toString
      )

  private[table] def onTableColumns(columns: Vector[TableColumn[S, ?]]): Unit = {
    setAttribute("aria-colindex", TableCell.numeral(columns.indexOf(boundColumn) + 1))
    showClass("ui-table-cell-last", columns.lastOption.exists(_ eq boundColumn))
  }

  /** Where the page runs on a server, the style names the width of the column instead. */
  private[table] def onTableWidths(widths: Vector[Double]): Unit =
    for (column <- Option(boundColumn); table <- Option(tableView)) {
      val width = Css.px(widths.lift(table.getVisibleLeafIndex(column)).getOrElse(column.prefWidth))
      setStyle("width", width)
      setStyle("min-width", width)
    }

  private[table] def onColumnClasses(before: Seq[String], now: Seq[String]): Unit = {
    before.diff(now).foreach(removeClass)
    now.diff(before).foreach(addClass)
  }

  private[table] def onDisposed(): Unit = valueSubscription.close()

  override final def compose(): Unit =
    DslLayer.render(this) {
      addClass("ui-table-cell")
      setAttribute("role", "gridcell")
      if (isEmptyNow) addClass("ui-table-cell-empty")
      own(emptyProperty.onChange((_, isEmpty) => showClass("ui-table-cell-empty", isEmpty)))
      for (column <- Option(boundColumn); table <- Option(tableView)) {
        table.registerCell(this)
        onColumnClasses(Nil, column.cellClassesProperty.get)
        // Each says what it finds, and is not the change of a state for one that is as it began.
        onTableFocus(table.focusedCellProperty.get)
        onTableEditing(table.editingCellProperty.get)
        onTableEditability()
        own(editableProperty.onChange { (_, _) =>
          onTableEditability()
          table.editModel.cellEditableChanged(this)
        })
        onTableSelection(table.selectionModel)
        setAttribute("aria-selected", tableState(TableState.Selected).toString)
        // V05: a cell inherits its row's disabled state -- there is no independent per-cell
        // predicate, matching how JavaFX's own Node.disable cascades from a disabled row to its
        // cells. Stays visible and reachable by keyboard focus; cannot be selected or edited.
        Option(boundRow).foreach(row => tableStateBecomes(TableState.Disabled, row.tableState(TableState.Disabled)))
        setAttribute("aria-disabled", tableState(TableState.Disabled).toString)
        if (table.isServed) serve(table, column)
        else onClick { event =>
          event.raw match {
            case mouse: MouseEvent if !isEmptyNow && !tableState(TableState.Disabled) =>
              val element = DomElements.element(this).get
              if (TableRowKeyboard.isRowBackground(mouse, element) && table.canMoveColumns) {
                mouse.stopPropagation()
                if (table.selectionModel.cellSelectionEnabled)
                  table.selectionModel.clickCell(
                    shownIndex,
                    column,
                    mouse.ctrlKey || mouse.metaKey,
                    mouse.shiftKey
                  )
                else
                  table.selectionModel.click(
                    shownIndex,
                    mouse.ctrlKey || mouse.metaKey,
                    mouse.shiftKey
                  )
                table.focusCellFromPointer(shownIndex, column)
              }
            case _ => ()
          }
        }
        if (supportsIntegratedEditor && !table.isServed)
          onDoubleClick { event =>
            event.raw match {
              case mouse: MouseEvent if !isEmptyNow && !tableState(TableState.Disabled) =>
                val element = DomElements.element(this).get
                if (TableRowKeyboard.isRowBackground(mouse, element) && startIntegratedEdit()) {
                  mouse.preventDefault()
                  mouse.stopPropagation()
                }
              case _ => ()
            }
          }
        onTableColumns(table.visibleLeafColumns.get)
        if (isEmptyNow) addClass("ui-table-cell-loading-placeholder")
        if (table.isServed) {
          setStyle("width", table.widthOf(column))
          setStyle("min-width", table.widthOf(column))
        } else onTableWidths(table.renderedWidthsProperty.get)
        setStyle("flex", "0 0 auto")
        bindValue()
      }
      if (!isEmptyNow || boundRow == null) renderContent(using this)
    }

  /** What a click does in a page that runs on a server; the browser knows what it hit. */
  private def serve(table: TableView[S], column: TableColumn[S, T]): Unit = if (!isEmptyNow) {
    onHandler("click", TableRowKeyboard.OnBackground) { event =>
      if (!tableState(TableState.Disabled) && !event.isPrevented && table.canMoveColumns) {
        event.stopPropagation()
        val toggle = event.ctrl || event.meta
        if (table.selectionModel.cellSelectionEnabled)
          table.selectionModel.clickCell(shownIndex, column, toggle, event.shift)
        else table.selectionModel.click(shownIndex, toggle, event.shift)
        table.focusCellFromPointer(shownIndex, column)
      }
    }
    if (supportsIntegratedEditor)
      onHandler("dblclick", TableRowKeyboard.OnBackground.prevent) { event =>
        if (!tableState(TableState.Disabled) && startIntegratedEdit()) event.stopPropagation()
      }
  }

  /** Override content, not composition, so table binding and disposal remain owned by the cell. */
  protected def renderContent(using AbstractComponent): Unit =
    Option(boundColumn).flatMap(_.cellRenderer.get) match {
      case Some(renderer) =>
        Option(boundRow).foreach(row => renderer(row.shownItem.asInstanceOf[S]))
      case None =>
        val shown = text(TableCell.textOf(itemProperty.get)) {}
        own(itemProperty.onChange((_, value) => if (!isDisposed) shown.setText(TableCell.textOf(value))))
    }

  /** Marks cells whose editor can be entered from the table keyboard or a double click. */
  private[table] def supportsIntegratedEditor: Boolean = false

  private[table] final def startIntegratedEdit(): Boolean =
    (for {
      table  <- Option(tableView)
      column <- Option(boundColumn)
      if supportsIntegratedEditor && !isEmptyNow
    } yield {
      val started = table.edit(shownIndex, column)
      if (started) table.focusModel.focus(shownIndex, column)
      started
    }).getOrElse(false)

  /** The column makes its values another way, or says how while the page is being built, which is heard after the cell
    * was there.
    */
  private[table] def onValueFactory(): Unit =
    if (Option(boundColumn).exists(_.cellValueFactoryProperty.get ne valueFactory)) bindValue()

  private def bindValue(): Unit = {
    valueFactory = Option(boundColumn).map(_.cellValueFactoryProperty.get).orNull
    valueSubscription.close()
    valueSubscription = Subscription.empty
    val value = for {
      row      <- Option(boundRow) if !row.isPlaceholder
      column   <- Option(boundColumn)
      property <- Option(
        column.observableValue(row.shownItem.asInstanceOf[S], row.shownIndex)
      )
    } yield property
    value match {
      case Some(property) => valueSubscription = property.observe(itemProperty.set)
      case None           => itemProperty.set(null)
    }
  }
}

object TableCell {
  private def textOf(value: Any): String = if (value == null) "" else Engine.text(value)

  // Every cell of a page on a server is held, and says its column: the same text for the cells of one column.
  private val numerals: Array[String]         = Array.tabulate(32)(_.toString)
  private def numeral(number: Int): String    = if (number < numerals.length) numerals(number) else number.toString

  def cellEditable[S, T](using cell: TableCell[S, T]): Boolean = cell.editable
  def cellEditable_=[S, T](value: Boolean)(using cell: TableCell[S, T]): Unit =
    cell.editable = value
  def cellEditable_=[S, T](value: ReadOnlyProperty[Boolean])(using cell: TableCell[S, T]): Unit =
    cell.own(value.observe(cell.editableProperty.set))

  def editing[S, T](using cell: TableCell[S, T]): Boolean = cell.editing

  /** The enclosing cell, for a lightweight `cell { item => ... }` renderer body (D05). That body
    * only receives the item, but the ambient `AbstractComponent` given during it IS the `TableCell`
    * itself (`compose` calls `renderContent(using this)`), so this is a safe projection of
    * already-existing state, not a new channel -- a `cellFactory` subclass already has the same
    * `index`/`empty`/`selected`/`focused`/`editing` properties directly via `this`.
    */
  def enclosingCell(using component: AbstractComponent): TableCell[?, ?] =
    component.asInstanceOf[TableCell[?, ?]]

  def cell[S, T](
      body: TableCell[S, T] ?=> Unit
  )(using AbstractComponent): TableCell[S, T] =
    DslLayer.child(new TableCell[S, T]()) {
      body
    }

  def cell[S, T]()(using AbstractComponent): TableCell[S, T] =
    DslLayer.child(new TableCell[S, T]()) {}
}
