package com.anjunar.scalaee.ui.control.table

import com.anjunar.scalaee.ui.browser.{Css, Rendering}
import com.anjunar.scalaee.ui.html.ElementComponent
import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.html.ClassDsl.addClass
import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.ui.html.EventDsl.{on, onClick, onDoubleClick}
import com.anjunar.scalaee.ui.html.StyleDsl.*
import com.anjunar.scalaee.ui.control.DomElements
import com.anjunar.scalaee.property.{computed, Property, ReadOnlyProperty, Subscription}
import com.anjunar.scalaee.ui.statement.dynamic
import org.scalajs.dom

class TableRow[S] private[control] (
    initialize: TableRow[S] ?=> Unit
) extends ElementComponent with TableState {
  def this() = this((_: TableRow[S]) ?=> ())

  override val tagName: String = "div"

  private var disabling: Subscription                = Subscription.empty
  private var servedCells: ServedCells[S] | Null     = null

  /** The cells that the row has made. */
  private[table] var cells: List[TableCell[S, ?]] = Nil

  private val focusedState  = Property(false)
  private val itemState     = Property[S | Null](null)
  private val indexState    = Property(-1)
  private val emptyState    = Property(true)
  private val selectedState = Property(false)
  private val disabledState = Property(false)

  val focusedProperty: ReadOnlyProperty[Boolean]  = focusedState
  val itemProperty: ReadOnlyProperty[S | Null]    = itemState
  val indexProperty: ReadOnlyProperty[Int]        = indexState
  val emptyProperty: ReadOnlyProperty[Boolean]    = emptyState
  val selectedProperty: ReadOnlyProperty[Boolean] = selectedState
  val disabledProperty: ReadOnlyProperty[Boolean] = disabledState

  override private[table] def tableStateProperty(state: Int): Property[Boolean] = state match {
    case TableState.Empty    => emptyState
    case TableState.Focused  => focusedState
    case TableState.Selected => selectedState
    case TableState.Disabled => disabledState
  }

  private def index: Int                 = indexState.get
  private def item: S | Null             = itemState.get
  private[table] def shownIndex: Int     = index
  private[table] def shownItem: S | Null = item

  private var ownerTable: TableView[S] | Null = null
  def tableView: TableView[S] | Null          = ownerTable
  private var placeholder                     = false
  private var cellsRendered                   = false
  private[control] def isPlaceholder: Boolean = placeholder

  override private[table] def tableStateChanged(state: Int): Unit = {
    val isOn = tableState(state)
    state match {
      case TableState.Focused  => showClass("ui-table-row-focused", isOn)
      case TableState.Selected =>
        showClass("ui-table-row-selected", isOn)
        setAttribute("aria-selected", isOn.toString)
      case TableState.Disabled =>
        showClass("ui-table-row-disabled", isOn)
        setAttribute("aria-disabled", isOn.toString)
        cells.foreach(_.tableStateBecomes(TableState.Disabled, isOn))
      case _ => ()
    }
  }

  // --- what the table tells its rows ----------------------------------------------------------------------------------

  private[table] def onTableHeader(): Unit = {
    val owner = requireTableView()
    setAttribute(
      "aria-rowindex",
      (index.toLong + (if (owner.showHeaderProperty.get) owner.headerRowCountProperty.get + 1 else 1)).toString
    )
  }

  private[table] def onTableFocus(focused: Int): Unit = tableStateBecomes(TableState.Focused, focused == index)

  private[table] def onTableCellFocus(position: TablePosition[S] | Null): Unit =
    showClass(
      "ui-table-row-cell-focused",
      position != null && position.nn.row == index && position.nn.tableColumn != null
    )

  private[table] def onTableSelection(model: TableSelectionModel[S]): Unit = if (!placeholder)
    tableStateBecomes(TableState.Selected, !model.cellSelectionEnabled && model.isSelected(index))

  /** V05: a disabled row stays visible and keyboard-reachable -- it just cannot be selected,
    * edited, or fire the double-click event. The selection model itself refuses select/edit
    * for a disabled index too (TableSelectionModel.click/clickCell, TableView.canStartEdit),
    * so this is a defense-in-depth short-circuit, not the only guard.
    */
  private[table] def onTableDisabling(predicate: Option[S => Boolean]): Unit = if (!placeholder) {
    disabling.close()
    disabling = Subscription.empty
    (predicate, item) match {
      case (Some(isDisabled), value) if value != null =>
        disabling = computed(isDisabled(value.asInstanceOf[S])).observe(tableStateBecomes(TableState.Disabled, _))
      case _ => tableStateBecomes(TableState.Disabled, false)
    }
  }

  private[table] def onTableColumns(): Unit                             = if (servedCells != null) servedCells.nn.columnsChanged()
  private[table] def onColumnMaking(column: TableColumn[S, ?]): Unit = if (servedCells != null) servedCells.nn.makingChanged(column)
  private[table] def onDisposed(): Unit                                 = disabling.close()

  override final def compose(): Unit = {
    initialize(using this)

    DslLayer.render(this) {
      addClass("ui-table-row")
      setAttribute("role", "row")
      val owner = requireTableView()
      onTableHeader()
      onTableFocus(owner.focusedIndexProperty.get)
      onTableCellFocus(owner.focusedCellProperty.get)
      owner.registerRow(this)
      if (index % 2 == 0) addClass("ui-table-row-even")
      else addClass("ui-table-row-odd")

      style {
        display = "flex"
        width = "100%"
        if (owner.isServed) {
          height = "100%" // of a slot whose height is `auto` that is `auto` too
          minHeight = "var(--ui-rm)"
        } else {
          height = owner.variableRowHeightProperty.map(variable => if (variable) "auto" else "100%")
          minHeight = owner.rowHeightProperty.map(value => Css.px(math.max(1.0, value)))
        }
        boxSizing = "border-box"
      }

      if (placeholder) {
        addClass("ui-table-row-empty")
        addClass("ui-table-row-placeholder")
        setAttribute("aria-selected", "false")
      } else {
        val table = requireTableView()
        onTableSelection(table.selectionModel)
        showClass("ui-table-row-selected", tableState(TableState.Selected)) // the table bound it before it was composed
        setAttribute("aria-selected", tableState(TableState.Selected).toString)
        onTableDisabling(table.rowDisabledProperty.get)
        setAttribute("aria-disabled", tableState(TableState.Disabled).toString)

        if (owner.isServed) on("click", TableRowKeyboard.OnBackground) { event =>
          if (!tableState(TableState.Disabled) && !event.isPrevented && table.canMoveColumns) {
            table.selectionModel.click(index, event.ctrl || event.meta, event.shift)
            table.focusRowFromPointer(index)
          }
        }
        else onClick { event =>
          if (!tableState(TableState.Disabled)) {
            if (Rendering.isBrowser(using this) && event.raw != null) {
              val mouse   = event.raw.asInstanceOf[dom.MouseEvent]
              val element = DomElements.element(this).get
              if (TableRowKeyboard.isRowBackground(mouse, element) && table.canMoveColumns) {
                table.selectionModel.click(
                  index,
                  mouse.ctrlKey || mouse.metaKey,
                  mouse.shiftKey
                )
                table.focusRowFromPointer(index)
              }
            } else table.selectionModel.click(index, toggle = false, extend = false)
          }
        }
        onDoubleClick { _ =>
          if (!tableState(TableState.Disabled)) item match {
            case item: S @unchecked => table.fireRowDoubleClick(item)
            case null               => ()
          }
        }
      }

      renderContent(using this)
    }
  }

  override def afterCompose(): Unit =
    if (Rendering.isBrowser(using this)) Rendering.afterHydration {
      if (!isDisposed) {
        var measurement: Subscription = Subscription.empty
        own(requireTableView().variableRowHeightProperty.observe { enabled =>
          measurement.close()
          measurement = if (enabled) observeHeight() else Subscription.empty
        })
        own(Subscription.onClose(measurement.close()))
      }
    }(using this)
    else if (requireTableView().isServed) {
      var measurement: Subscription = Subscription.empty
      own(requireTableView().variableRowHeightProperty.observe { enabled =>
        measurement.close()
        measurement = if (enabled) host.onSize { size =>
          toldHeight = size.height
          environment.dispatch(requireTableView().rowMeasured(index, this, size.height, requireTableView().rowHeightProperty.get))
        } else Subscription.empty
      })
      own(Subscription.onClose(measurement.close()))
    }

  /** What the browser of a page on a server told last. */
  private var toldHeight = 0.0

  private def observeHeight(): Subscription =
    domElement.fold[Subscription](Subscription.empty) { element =>
      var active  = true
      val measure =
        () => if (active) requireTableView().handleMeasuredRowHeight(this, heightOf(element))
      val frame    = dom.window.requestAnimationFrame(_ => measure())
      val observer = new dom.ResizeObserver((_, _) => measure())
      observer.observe(element)
      Subscription.onClose {
        active = false
        dom.window.cancelAnimationFrame(frame)
        observer.disconnect()
      }
    }

  private[table] def measuredHeight: Option[Double] =
    (if (ownerTable != null && ownerTable.nn.isServed) Some(toldHeight) else domElement.map(heightOf)).filter(_ > 0)

  private def heightOf(element: dom.html.Element): Double = {
    val fractional = element.getBoundingClientRect().height
    if (fractional > 0) fractional else element.offsetHeight.toDouble
  }

  private def domElement: Option[dom.html.Element] =
    if (!isBound || isDisposed) None
    else
      DomElements.htmlElement(this)

  /** Customize contents while retaining table-owned selection, binding and disposal. */
  protected def renderContent(using AbstractComponent): Unit = renderCells

  /** Compose the standard visible cells, optionally inside a custom wrapper. At most once per row.
    */
  protected final def renderCells(using AbstractComponent): Unit = {
    require(
      !cellsRendered && !isDisposed,
      "Standard cells can only be rendered once per live TableRow"
    )
    cellsRendered = true
    val table = requireTableView()
    if (table.isServed) servedCells = DslLayer.child(new ServedCells(table, makeCell)) {}
    else
      DslLayer.child(new TableColumnProjection(table, column => dynamic(column.cellMaking.map(_ => makeCell(column))))) {}
  }

  private def makeCell(column: TableColumn[S, ?]): TableCell[S, ?] = {
    val typedColumn = column.asInstanceOf[TableColumn[S, Any]]
    val cell        = typedColumn.cellFactoryProperty.get.fold(new TableCell[S, Any])(_(typedColumn))
    cell.bind(this, typedColumn)
    cell
  }

  private[control] def bindItem(rowIndex: Int, value: Option[S], owner: TableView[S]): Unit = {
    require(ownerTable == null && !isDisposed, "A TableRow can only be assigned to a table once")
    ownerTable = owner
    indexState.set(rowIndex)
    itemState.set(value.orNull)
    placeholder = value.isEmpty
    tableStateBecomes(TableState.Empty, placeholder)
    tableStateBecomes(
      TableState.Selected,
      !placeholder && !owner.selectionModel.cellSelectionEnabled &&
        owner.selectionModel.isSelected(rowIndex)
    )
  }

  private def requireTableView(): TableView[S] =
    Option(ownerTable).getOrElse {
      throw new IllegalStateException("TableRow must be bound to a TableView before composition")
    }
}

object TableRow {
  def tableRow[S](body: TableRow[S] ?=> Unit)(using AbstractComponent): TableRow[S] =
    DslLayer.child(new TableRow[S](body)) {}
}
