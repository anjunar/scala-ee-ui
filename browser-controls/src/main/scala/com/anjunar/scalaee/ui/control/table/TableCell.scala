package com.anjunar.scalaee.ui.control.table

import com.anjunar.scalaee.ui.html.ElementComponent
import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.html.ClassDsl.{addClass, classIf}
import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.ui.html.EventDsl.{onClick, onDoubleClick}
import com.anjunar.scalaee.ui.html.StyleDsl.*
import com.anjunar.scalaee.ui.html.TextComponent.text
import com.anjunar.scalaee.property.{Equality, Property, ReadOnlyProperty, Subscription}
import com.anjunar.scalaee.ui.browser.{Css, Engine}
import org.scalajs.dom.Element
import org.scalajs.dom.MouseEvent
import com.anjunar.scalaee.ui.control.DomElements

class TableCell[S, T] extends ElementComponent {
  override val tagName: String = "div"

  // Every value the column reports is a change, also an equal one (1.x wrote it with setAlways).
  val itemProperty: Property[T | Null] = Property[T | Null](null, Equality.never)
  val emptyProperty: Property[Boolean]              = Property(true)
  val editableProperty: Property[Boolean]           = Property(true)
  private val editingState: Property[Boolean]       = Property(false)
  val editingProperty: ReadOnlyProperty[Boolean]    = editingState
  private val focusedState: Property[Boolean]       = Property(false)
  val focusedProperty: ReadOnlyProperty[Boolean]    = focusedState
  private val selectedState: Property[Boolean]      = Property(false)
  val selectedProperty: ReadOnlyProperty[Boolean]   = selectedState
  private val disabledState: Property[Boolean]      = Property(false)
  val disabledProperty: ReadOnlyProperty[Boolean]   = disabledState
  private val indexState: Property[Int]             = Property(-1)
  val indexProperty: ReadOnlyProperty[Int]          = indexState
  private var boundRow: TableRow[S] | Null          = null
  private var boundColumn: TableColumn[S, T] | Null = null
  private var valueSubscription: Subscription         = Subscription.empty

  def editable: Boolean                     = editableProperty.get
  def editable_=(value: Boolean): Unit      = editableProperty.set(value)
  def editing: Boolean                      = editingProperty.get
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
    indexState.set(row.indexProperty.get)
    emptyProperty.set(row.isPlaceholder)
  }

  override final def compose(): Unit =
    DslLayer.render(this) {
      addClass("ui-table-cell")
      setAttribute("role", "gridcell")
      classIf("ui-table-cell-empty", emptyProperty)
      for (column <- Option(boundColumn); table <- Option(tableView)) {
        table.registerCell(this)
        own(TableColumn.applyClasses(this, column.cellClassesProperty))
        own(
          table.focusedCellProperty.observe(position =>
            focusedState.set(
              Option(position).exists(current =>
                current.row == indexProperty.get && (current.tableColumn eq column)
              )
            )
          )
        )
        classIf("ui-table-cell-focused", focusedProperty)
        own(
          table.editingCellProperty.observe(position =>
            editingState.set(
              Option(position).exists(current =>
                current.row == indexProperty.get && (current.tableColumn eq column)
              )
            )
          )
        )
        classIf("ui-table-cell-editing", editingProperty)
        def updateEditableState(): Unit =
          setAttribute(
            "aria-readonly",
            (!table.editableProperty.get || !table.isColumnEditable(column) ||
              !editableProperty.get).toString
          )
        updateEditableState()
        own(table.editableProperty.onChange((_, _) => updateEditableState()))
        own(
          table.columnEditabilityRevisionProperty.onChange((_, _) => updateEditableState())
        )
        own(editableProperty.onChange { (_, _) =>
          updateEditableState()
          table.editModel.cellEditableChanged(this)
        })
        own(
          table.selectedCellsProperty.observe(_ =>
            selectedState.set(
              table.selectionModel.cellSelectionEnabled &&
                table.selectionModel.isSelected(indexProperty.get, column)
            )
          )
        )
        classIf("ui-table-cell-selected", selectedProperty)
        own(
          selectedProperty.observe(selected => setAttribute("aria-selected", selected.toString))
        )
        // V05: a cell inherits its row's disabled state -- there is no independent per-cell
        // predicate, matching how JavaFX's own Node.disable cascades from a disabled row to its
        // cells. Stays visible and reachable by keyboard focus; cannot be selected or edited.
        Option(boundRow).foreach { row =>
          own(row.disabledProperty.observe(disabledState.set))
        }
        classIf("ui-table-cell-disabled", disabledProperty)
        own(
          disabledProperty.observe(value => setAttribute("aria-disabled", value.toString))
        )
        onClick { event =>
          event.raw match {
            case mouse: MouseEvent if !emptyProperty.get && !disabledProperty.get =>
              val element = DomElements.element(this).get
              if (TableRowKeyboard.isRowBackground(mouse, element) && table.canMoveColumns) {
                mouse.stopPropagation()
                if (table.selectionModel.cellSelectionEnabled)
                  table.selectionModel.clickCell(
                    indexProperty.get,
                    column,
                    mouse.ctrlKey || mouse.metaKey,
                    mouse.shiftKey
                  )
                else
                  table.selectionModel.click(
                    indexProperty.get,
                    mouse.ctrlKey || mouse.metaKey,
                    mouse.shiftKey
                  )
                table.focusCellFromPointer(indexProperty.get, column)
              }
            case _ => ()
          }
        }
        if (supportsIntegratedEditor)
          onDoubleClick { event =>
            event.raw match {
              case mouse: MouseEvent if !emptyProperty.get && !disabledProperty.get =>
                val element = DomElements.element(this).get
                if (TableRowKeyboard.isRowBackground(mouse, element) && startIntegratedEdit()) {
                  mouse.preventDefault()
                  mouse.stopPropagation()
                }
              case _ => ()
            }
          }
        own(
          table.visibleLeafColumns.observe(_ =>
            if (!isDisposed)
              setAttribute("aria-colindex", (table.getVisibleLeafIndex(column) + 1).toString)
          )
        )
        classIf("ui-table-cell-last", table.visibleLeafColumns.map(_.lastOption.contains(column)))
        if (emptyProperty.get) addClass("ui-table-cell-loading-placeholder")
        val widthProperty = table.renderedWidthsProperty.map { widths =>
          Css.px(widths.lift(table.getVisibleLeafIndex(column)).getOrElse(column.prefWidth))
        }
        style {
          width = widthProperty
          minWidth = widthProperty
          flex = "0 0 auto"
        }
        own(Subscription.onClose(valueSubscription.close()))
        own(column.cellValueFactoryProperty.observe(_ => bindValue()))
      }
      if (!emptyProperty.get || boundRow == null) renderContent(using this)
    }

  /** Override content, not composition, so table binding and disposal remain owned by the cell. */
  protected def renderContent(using AbstractComponent): Unit =
    Option(boundColumn).flatMap(_.cellRenderer.get) match {
      case Some(renderer) =>
        Option(boundRow).foreach(row => renderer(row.itemProperty.get.asInstanceOf[S]))
      case None => text(itemProperty.map(item => Option(item).fold("")(Engine.text))) {}
    }

  /** Marks cells whose editor can be entered from the table keyboard or a double click. */
  private[table] def supportsIntegratedEditor: Boolean = false

  private[table] final def startIntegratedEdit(): Boolean =
    (for {
      table  <- Option(tableView)
      column <- Option(boundColumn)
      if supportsIntegratedEditor && !emptyProperty.get
    } yield {
      val started = table.edit(indexProperty.get, column)
      if (started) table.focusModel.focus(indexProperty.get, column)
      started
    }).getOrElse(false)

  private def bindValue(): Unit = {
    valueSubscription.close()
    valueSubscription = Subscription.empty
    val value = for {
      row      <- Option(boundRow) if !row.isPlaceholder
      column   <- Option(boundColumn)
      property <- Option(
        column.observableValue(row.itemProperty.get.asInstanceOf[S], row.indexProperty.get)
      )
    } yield property
    value match {
      case Some(property) => valueSubscription = property.observe(itemProperty.set)
      case None           => itemProperty.set(null)
    }
  }
}

object TableCell {
  def cellEditable[S, T](using cell: TableCell[S, T]): Boolean = cell.editableProperty.get
  def cellEditable_=[S, T](value: Boolean)(using cell: TableCell[S, T]): Unit =
    cell.editableProperty.set(value)
  def cellEditable_=[S, T](value: ReadOnlyProperty[Boolean])(using cell: TableCell[S, T]): Unit =
    cell.own(value.observe(cell.editableProperty.set))

  def editing[S, T](using cell: TableCell[S, T]): Boolean = cell.editingProperty.get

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
