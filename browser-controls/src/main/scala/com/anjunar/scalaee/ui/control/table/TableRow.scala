package com.anjunar.scalaee.ui.control.table

import com.anjunar.scalaee.ui.browser.Rendering
import com.anjunar.scalaee.ui.html.ElementComponent
import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.html.ClassDsl.{addClass, classIf}
import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.ui.html.EventDsl.{onClick, onDoubleClick}
import com.anjunar.scalaee.ui.html.StyleDsl.*
import com.anjunar.scalaee.ui.control.DomElements
import com.anjunar.scalaee.property.{computed, Property, ReadOnlyProperty, Subscription}
import com.anjunar.scalaee.ui.statement.dynamic
import org.scalajs.dom

class TableRow[S] private[control] (
    initialize: TableRow[S] ?=> Unit
) extends ElementComponent {
  def this() = this((_: TableRow[S]) ?=> ())

  override val tagName: String = "div"

  private val itemState                           = Property[S | Null](null)
  private val indexState                          = Property(-1)
  private val emptyState                          = Property(true)
  private val selectedState                       = Property(false)
  private val focusedState                        = Property(false)
  private val disabledState                       = Property(false)
  val focusedProperty: ReadOnlyProperty[Boolean]  = focusedState
  val itemProperty: ReadOnlyProperty[S | Null]    = itemState
  val indexProperty: ReadOnlyProperty[Int]        = indexState
  val emptyProperty: ReadOnlyProperty[Boolean]    = emptyState
  val selectedProperty: ReadOnlyProperty[Boolean] = selectedState
  val disabledProperty: ReadOnlyProperty[Boolean] = disabledState

  private var ownerTable: TableView[S] | Null = null
  def tableView: TableView[S] | Null          = ownerTable
  private var placeholder                     = false
  private var cellsRendered                   = false
  private[control] def isPlaceholder: Boolean = placeholder

  override final def compose(): Unit = {
    initialize(using this)

    DslLayer.render(this) {
      addClass("ui-table-row")
      setAttribute("role", "row")
      val owner = requireTableView()
      own(
        owner.headerRowCountProperty.observe(_ =>
          setAttribute(
            "aria-rowindex",
            (indexProperty.get.toLong +
              (if (owner.showHeaderProperty.get) owner.headerRowCountProperty.get + 1
               else 1)).toString
          )
        )
      )
      own(
        owner.showHeaderProperty.observe(_ =>
          setAttribute(
            "aria-rowindex",
            (indexProperty.get.toLong +
              (if (owner.showHeaderProperty.get) owner.headerRowCountProperty.get + 1
               else 1)).toString
          )
        )
      )
      own(
        owner.focusedIndexProperty.observe(index => focusedState.set(index == indexProperty.get))
      )
      classIf("ui-table-row-focused", focusedProperty)
      classIf(
        "ui-table-row-cell-focused",
        owner.focusedCellProperty.map(position =>
          Option(position).exists(current =>
            current.row == indexProperty.get && current.tableColumn != null
          )
        )
      )
      if (Rendering.isBrowser(using this)) owner.registerRow(this)
      if (indexProperty.get % 2 == 0) addClass("ui-table-row-even")
      else addClass("ui-table-row-odd")

      style {
        display = "flex"
        width = "100%"
        height = owner.variableRowHeightProperty.map(variable => if (variable) "auto" else "100%")
        minHeight = owner.rowHeightProperty.map(value => s"${math.max(1.0, value)}px")
        boxSizing = "border-box"
      }

      if (placeholder) {
        addClass("ui-table-row-empty")
        addClass("ui-table-row-placeholder")
        setAttribute("aria-selected", "false")
      } else {
        val table = requireTableView()
        own(
          table.selectedIndicesProperty.observe(_ =>
            selectedState.set(
              !table.selectionModel.cellSelectionEnabled &&
                table.selectionModel.isSelected(indexProperty.get)
            )
          )
        )
        classIf("ui-table-row-selected", selectedProperty)
        own(
          selectedProperty.observe(value => setAttribute("aria-selected", value.toString))
        )

        // V05: a disabled row stays visible and keyboard-reachable -- it just cannot be selected,
        // edited, or fire the double-click event. The selection model itself refuses select/edit
        // for a disabled index too (TableSelectionModel.click/clickCell, TableView.canStartEdit),
        // so this is a defense-in-depth short-circuit, not the only guard.
        own(
          computed {
            val predicate = table.rowDisabledProperty()
            val item      = itemProperty()
            predicate.exists { pred =>
              item match {
                case value: S @unchecked => pred(value)
                case null                => false
              }
            }
          }.observe(disabledState.set)
        )
        classIf("ui-table-row-disabled", disabledProperty)
        own(
          disabledProperty.observe(value => setAttribute("aria-disabled", value.toString))
        )

        onClick { event =>
          if (!disabledProperty.get) {
            if (Rendering.isBrowser(using this) && event.raw != null) {
              val mouse   = event.raw.asInstanceOf[dom.MouseEvent]
              val element = DomElements.element(this).get
              if (TableRowKeyboard.isRowBackground(mouse, element) && table.canMoveColumns) {
                table.selectionModel.click(
                  indexProperty.get,
                  mouse.ctrlKey || mouse.metaKey,
                  mouse.shiftKey
                )
                table.focusRowFromPointer(indexProperty.get)
              }
            } else table.selectionModel.click(indexProperty.get, toggle = false, extend = false)
          }
        }
        onDoubleClick { _ =>
          if (!disabledProperty.get) itemProperty.get match {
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
    domElement.map(heightOf).filter(_ > 0)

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
    DslLayer.child(
      new TableColumnProjection(
        requireTableView(),
        column => {
          val typedColumn = column.asInstanceOf[TableColumn[S, Any]]
          dynamic(typedColumn.rendererRevisionProperty.map { _ =>
            val cell = typedColumn.cellFactoryProperty.get
              .fold(new TableCell[S, Any])(_(typedColumn))
            cell.bind(TableRow.this, typedColumn)
            cell
          })
        }
      )
    ) {}
  }

  private[control] def bindItem(rowIndex: Int, value: Option[S], owner: TableView[S]): Unit = {
    require(ownerTable == null && !isDisposed, "A TableRow can only be assigned to a table once")
    ownerTable = owner
    indexState.set(rowIndex)
    itemState.set(value.orNull)
    placeholder = value.isEmpty
    emptyState.set(placeholder)
    selectedState.set(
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
