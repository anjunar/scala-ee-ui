package com.anjunar.scalaee.ui.control.table

import com.anjunar.scalaee.ui.control.data.ListDataSource
import com.anjunar.scalaee.ui.browser.{Css, EventRule, Rendering, UiEvent, Watch}
import com.anjunar.scalaee.ui.control.virtualized.{CollectionDisplayMode, CrawlableCollection, FixedRowGeometry, ItemGeometry, MeasuredRowGeometry, VirtualizedCollection}
import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.control.data.{RemoteListChange, RemoteSort}
import com.anjunar.scalaee.ui.html.ClassDsl.{addClass, classIf, classes}
import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.ui.html.EventDsl.{on, onClick}
import com.anjunar.scalaee.ui.html.StyleDsl.*
import com.anjunar.scalaee.ui.html.StyleProxy
import com.anjunar.scalaee.ui.statement.when
import com.anjunar.scalaee.ui.html.{Div, ElementComponent}
import com.anjunar.scalaee.ui.html.Div.div
import com.anjunar.scalaee.ui.html.TextComponent.text
import com.anjunar.scalaee.ui.browser.{HostMutationGuard, HostWriteBlocked}
import com.anjunar.scalaee.property.{computed, computedWith, Equality, ListProperty, Property, ReadOnlyListProperty, ReadOnlyProperty, Subscription, Subscriptions}
import com.anjunar.scalaee.ui.statement.foreach
import com.anjunar.scalaee.ui.statement.mountedAnew
import org.scalajs.dom

import scala.collection.mutable
import scala.scalajs.js

final class TableView[S] private (
    source: ListDataSource[S],
    configure: TableView[S] ?=> Unit
) extends VirtualizedCollection[S](source),
      CrawlableCollection[S] {

  override val tagName: String = "div"

  val columns: TableColumns[S]                                    = TableColumns.of(this)
  val rowFactoryProperty: Property[Option[TableView[S] => TableRow[S]]] = Property(None)
  val editableProperty: Property[Boolean]                               = Property(false)
  val editModel: TableEditModel[S]                                      = new TableEditModel(this)
  val editingCellProperty: ReadOnlyProperty[TablePosition[S] | Null]    =
    editModel.editingCellProperty
  val editingItemProperty: ReadOnlyProperty[S | Null]         = editModel.editingItemProperty
  val originalEditValueProperty: ReadOnlyProperty[Any | Null] = editModel.originalValueProperty
  val editingValueProperty: ReadOnlyProperty[Any | Null]      = editModel.editingValueProperty
  val editingProperty: ReadOnlyProperty[Boolean]              = editModel.isEditingProperty

  def editable: Boolean                = editableProperty.get
  def editable_=(value: Boolean): Unit = editableProperty.set(value)
  def editing: Boolean                 = editingProperty.get

  /** Optional stable entity identity used to restore selection and focus after a source reset. Keys
    * must be unique in a result. Resolution scans loaded values only and never fetches gaps.
    */
  val rowKeyProperty: Property[Option[S => Any]] = Property(None)

  /** Optional per-item predicate (V05). A disabled row and its cells stay visible and reachable by
    * keyboard focus -- disabled is not the same as absent -- but cannot be selected, edited, or
    * fire the row double-click event; `TableRow`/`TableCell` project it as `.ui-table-row-disabled`
    * `/.ui-table-cell-disabled` and `aria-disabled`. An unloaded row is never disabled by this: the
    * predicate only runs against a value that has actually arrived.
    */
  val rowDisabledProperty: Property[Option[S => Boolean]] = Property(None)

  private[table] def isRowDisabled(index: Int): Boolean =
    rowDisabledProperty.get.exists(predicate => items.itemAt(index).exists(predicate))
  private val rowRendererRevisionProperty = Property(0)
  private[table] val visibleColumns       = ListProperty[TableColumn[S, ?]]()
  val visibleLeafColumns: ReadOnlyProperty[Vector[TableColumn[S, ?]]] =
    computed(visibleColumns().snapshot)
  private val placeholderVisibleProperty                = Property(true)
  val showHeaderProperty: Property[Boolean]             = Property(true)
  val tableMenuButtonVisibleProperty: Property[Boolean] = Property(false)
  val columnMenuTextProperty: Property[String]          = Property("Columns")
  val showFooterProperty: Property[Boolean]             = Property(true)
  val rowHeightProperty: Property[Double]               = Property(32.0)

  /** When enabled, rowHeight is the minimum and estimate until a row has been measured. */
  val variableRowHeightProperty: Property[Boolean]  = Property(false)
  val prefWidthProperty: Property[Option[Double]]   = Property(None)
  val fixedHeightProperty: Property[Option[Double]] = Property(None)

  /** Horizontal offset from the inline start: left in LTR, right in RTL. */
  val scrollLeftProperty: Property[Double]        = Property(0.0)
  val directionProperty: Property[TableDirection] = Property(TableDirection.LeftToRight)
  val viewportWidthProperty: Property[Double]     = Property(800.0)
  val columnResizePolicyProperty: Property[ColumnResizePolicy] = Property(
    ColumnResizePolicy.Unconstrained
  )
  // C05: an escape hatch alongside the seven built-in strategies, not a replacement for them --
  // None (the default) keeps using columnResizePolicyProperty. Set, it takes over both re-layout
  // and every resize, including a group column's overflow into its neighbors (resizeGroupColumn).
  val customResizePolicyProperty: Property[Option[CustomColumnResizePolicy]] = Property(None)
  private val userColumnWidths = mutable.Map.empty[TableColumn[S, ?], Double]

  // Alternate models remain table-owned while detached so source and column changes cannot leave
  // stale coordinates behind when callers install them again.
  private val registeredSelectionModels = mutable.ArrayBuffer.empty[TableSelectionModel[S]]
  private val registeredFocusModels     = mutable.ArrayBuffer.empty[TableFocusModel[S]]

  private[table] def registerSelectionModel(model: TableSelectionModel[S]): Unit = {
    require(!isDisposed, "Cannot create a selection model for a disposed TableView")
    require(
      model != null && (model.tableView eq this),
      "Selection model belongs to another TableView"
    )
    if (!registeredSelectionModels.exists(_ eq model)) registeredSelectionModels += model
  }

  private[table] def registerFocusModel(model: TableFocusModel[S]): Unit = {
    require(!isDisposed, "Cannot create a focus model for a disposed TableView")
    require(model != null && (model.tableView eq this), "Focus model belongs to another TableView")
    if (!registeredFocusModels.exists(_ eq model)) registeredFocusModels += model
  }

  private val selectionModelState: Property[TableSelectionModel[S]] =
    Property(new TableSelectionModel(this))
  private val focusModelState: Property[TableFocusModel[S]] = Property(new TableFocusModel(this))

  val selectionModelProperty: ReadOnlyProperty[TableSelectionModel[S]] = selectionModelState
  val focusModelProperty: ReadOnlyProperty[TableFocusModel[S]]         = focusModelState

  def selectionModel: TableSelectionModel[S]                = selectionModelState.get
  def selectionModel_=(model: TableSelectionModel[S]): Unit =
    if (!isDisposed) {
      require(model != null, "Selection model must not be null")
      require(model.tableView eq this, "Selection model belongs to another TableView")
      selectionModelState.set(model)
    }

  def focusModel: TableFocusModel[S]                = focusModelState.get
  def focusModel_=(model: TableFocusModel[S]): Unit =
    if (!isDisposed) {
      require(model != null, "Focus model must not be null")
      require(model.tableView eq this, "Focus model belongs to another TableView")
      focusModelState.set(model)
    }

  val focusedIndexProperty: ReadOnlyProperty[Int] =
    computedWith(Equality.never) { focusModelProperty().focusedIndexProperty() }
  val focusedItemProperty: ReadOnlyProperty[S | Null] =
    computedWith(Equality.never) { focusModelProperty().focusedItemProperty() }
  val focusedCellProperty: ReadOnlyProperty[TablePosition[S] | Null] =
    computedWith(Equality.never) { focusModelProperty().focusedCellProperty() }
  val selectedIndexProperty: ReadOnlyProperty[Int] =
    computedWith(Equality.never) { selectionModelProperty().selectedIndexProperty() }
  val selectedItemProperty: ReadOnlyProperty[S | Null] =
    computedWith(Equality.never) { selectionModelProperty().selectedItemProperty() }
  val selectedIndicesProperty: ReadOnlyProperty[Vector[Int]] =
    computedWith(Equality.never) { selectionModelProperty().selectedIndicesProperty() }
  val selectedItemsProperty: ReadOnlyProperty[Vector[S]] =
    computedWith(Equality.never) { selectionModelProperty().selectedItemsProperty() }
  val selectedCellsProperty: ReadOnlyProperty[Vector[TablePosition[S]]] =
    computedWith(Equality.never) { selectionModelProperty().selectedCellsProperty() }
  val rowDoubleClickHandlerProperty: Property[Option[S => Unit]]            = Property(None)
  val onScrollToProperty: Property[Option[Int => Unit]]                     = Property(None)
  val onScrollToColumnProperty: Property[Option[TableColumn[S, ?] => Unit]] = Property(None)
  val headerRowsProperty: Property[Int]                                     = Property(0)

  private final class VisibleRow(val index: Int, val item: Option[S])

  private val visibleRowsProperty                      = ListProperty[VisibleRow]()
  private val columnStateRevisionProperty              = Property(0)
  private val columnTreeRevisionProperty               = Property(0)
  private[table] val columnEditabilityRevisionProperty = Property(0)
  private val headerStateRevisionProperty              = Property(0)
  private[table] val allColumnsProperty: ReadOnlyProperty[Vector[TableColumn[S, ?]]] =
    columnTreeRevisionProperty.map(_ => allColumns)

  private final case class HeaderEntry(
      column: TableColumn[S, ?],
      depth: Int,
      leafIndex: Int,
      leafCount: Int,
      rowSpan: Int,
      leaf: Boolean
  )

  private def currentHeaderEntries: Vector[HeaderEntry] = {
    final case class Raw(
        column: TableColumn[S, ?],
        depth: Int,
        leafIndex: Int,
        leafCount: Int,
        leaf: Boolean
    )
    val raw      = Vector.newBuilder[Raw]
    var nextLeaf = 0
    var maxDepth = 0
    def visit(column: TableColumn[S, ?], depth: Int, ancestorsVisible: Boolean): Int = {
      if (!ancestorsVisible || !column.visible) 0
      else {
        val start    = nextLeaf
        val children = column.columns.toVector
        val count    = if (children.isEmpty) {
          nextLeaf += 1
          maxDepth = math.max(maxDepth, depth)
          1
        } else children.map(visit(_, depth + 1, ancestorsVisible = true)).sum
        if (count > 0) raw += Raw(column, depth, start, count, children.isEmpty)
        count
      }
    }
    columns.toVector.foreach(visit(_, 0, ancestorsVisible = true))
    raw
      .result()
      .map(entry =>
        HeaderEntry(
          entry.column,
          entry.depth,
          entry.leafIndex,
          entry.leafCount,
          if (entry.leaf) maxDepth - entry.depth + 1 else 1,
          entry.leaf
        )
      )
      .sortBy(entry => (entry.depth, entry.leafIndex))
  }

  private[table] val headerRowCountProperty: ReadOnlyProperty[Int] =
    columnStateRevisionProperty.map(_ =>
      currentHeaderEntries.map(entry => entry.depth + entry.rowSpan).maxOption.getOrElse(1)
    )

  // The slot of a column keeps its component; a new placement arrives through the keyed foreach's holder (1.x
  // called `update` on the slot, F29).
  private final class HeaderSlot(entryProperty: ReadOnlyProperty[HeaderEntry], browser: Boolean) extends Div {
    private val initial = entryProperty.get

    override def compose(): Unit = DslLayer.render(this) {
      val column      = initial.column
      val typedColumn = column.asInstanceOf[TableColumn[S, Any]]
      setAttribute("role", "columnheader")
      classes = Seq("ui-table-header-cell")
      own(entryProperty.observe { entry =>
        setStyle("grid-column", s"${entry.leafIndex + 1} / span ${entry.leafCount}")
        setStyle("grid-row", s"${entry.depth + 1} / span ${entry.rowSpan}")
        setAttribute("aria-colindex", (entry.leafIndex + 1).toString)
        if (entry.leafCount > 1) setAttribute("aria-colspan", entry.leafCount.toString)
        else removeAttribute("aria-colspan")
        if (entry.rowSpan > 1) setAttribute("aria-rowspan", entry.rowSpan.toString)
        else removeAttribute("aria-rowspan")
      })
      column.headerCellBody match {
        case Some(body) => body
        case None       => text(column.textProperty) {}
      }
      own(TableColumn.applyClasses(this, column.headerClassesProperty))

      if (initial.leaf) {
        addClass("ui-table-header-cell-leaf")
        if (isServed) {
          setStyle("width", widthOf(column))
          setStyle("min-width", widthOf(column))
        } else
          own(renderedWidthsProperty.observe { widths =>
            if (isBound) {
              val width =
                Css.px(widths.lift(getVisibleLeafIndex(column)).getOrElse(typedColumn.prefWidth))
              setStyle("width", width)
              setStyle("min-width", width)
            }
          })
        classIf(
          "ui-table-header-cell-last",
          visibleLeafColumns.map(_.lastOption.contains(column))
        )
        DslLayer.child(new TableColumnResizeHandle(TableView.this, column)) {}
        columnHeaders.update(column, this)
        // Only unregister this slot. A column that changes header depth gets a fresh slot in its
        // new row, and that row may have been reconciled before the old one is disposed.
        own(Subscription.onClose {
          if (columnHeaders.get(column).exists(_ eq this)) columnHeaders.remove(column)
        })
        own(
          new TableColumnReorderGesture(
            TableView.this,
            column,
            this,
            additive => toggleSort(column, additive),
            headerStateRevisionProperty.map(_ =>
              if (isRemoteSortable(typedColumn)) TableColumnReorderGesture.SortKeys else EventRule.never
            ),
            browser
          )
        )
        classCondition(
          "ui-table-header-cell-sortable",
          headerStateRevisionProperty.map(_ => isRemoteSortable(typedColumn))
        )
        own(headerStateRevisionProperty.observe { _ =>
          if (!isDisposed) {
            val sorting  = currentRemoteSorting
            val priority = sortKeyOf(column).fold(-1)(key => sorting.indexWhere(_.field == key))
            if (priority >= 0) setAttribute("data-sort-priority", (priority + 1).toString)
            else removeAttribute("data-sort-priority")
            if (
              priority == 0 && visibleColumns.asSeq
                .find(c => sortKeyOf(c) == sortKeyOf(column))
                .contains(column)
            ) setAttribute("aria-sort", if (sorting.head.ascending) "ascending" else "descending")
            else removeAttribute("aria-sort")
            if (priority >= 0)
              setAttribute(
                "aria-description",
                s"${if (sorting(priority).ascending) "Ascending" else "Descending"}, ${priority + 1}/${sorting.size}"
              )
            else removeAttribute("aria-description")
          }
        })
        classCondition(
          "ui-table-header-cell-sorted",
          headerStateRevisionProperty.map(_ => currentSortFor(typedColumn).nonEmpty)
        )
        classCondition(
          "ui-table-header-cell-sorted-asc",
          headerStateRevisionProperty.map(_ => currentSortFor(typedColumn).exists(_.ascending))
        )
        classCondition(
          "ui-table-header-cell-sorted-desc",
          headerStateRevisionProperty.map(_ => currentSortFor(typedColumn).exists(!_.ascending))
        )
        column.sortIndicatorBody.foreach { body =>
          // Suppresses the default CSS-only ::after arrow (TableView.css) so a custom indicator
          // does not double up with it; the sortable/sorted/priority classes and ARIA above are
          // otherwise unaffected, so CSS-only theming keeps working for every other column.
          addClass("ui-table-header-cell-sort-indicator-custom")
          val state = headerStateRevisionProperty.map { _ =>
            val sorting = currentRemoteSorting
            currentSortFor(typedColumn) match {
              case Some(term) =>
                val priority =
                  sortKeyOf(column).fold(0)(key => sorting.indexWhere(_.field == key) + 1)
                TableSortIndicatorState(
                  sorted = true,
                  ascending = term.ascending,
                  priority = priority
                )
              case None => TableSortIndicatorState(sorted = false, ascending = true, priority = 0)
            }
          }
          DslLayer.child(new Div {
            override def compose(): Unit = DslLayer.render(this) {
              addClass("ui-table-header-cell-sort-indicator")
              body(state)
            }
          }) {}
        }
      } else {
        addClass("ui-table-header-cell-group")
        // A group has no width of its own -- only its visible leaves do (widthProperty sums them,
        // TableColumn.scala) -- but it still gets a handle: resizeColumn(group, delta) offers the
        // delta to the group's own children first and only spills into neighbors outside the
        // group with whatever is left (C05, TableView.resizeGroupColumn).
        DslLayer.child(new TableColumnResizeHandle(TableView.this, column)) {}
      }
    }
  }

  /** One header row per depth, so every `columnheader` is owned by a `row` as the grid pattern
    * requires and the row carries the `aria-rowindex` that body rows count on. `display: contents`
    * keeps the slots direct grid items of the header content: placement stays per slot.
    */
  private final class HeaderRow(depth: Int, entries: ReadOnlyProperty[Vector[HeaderEntry]], browser: Boolean)
      extends Div {
    override def compose(): Unit = DslLayer.render(this) {
      classes = Seq("ui-table-header-row")
      setAttribute("role", "row")
      setAttribute("aria-rowindex", (depth + 1).toString)
      style { display = "contents" }
      foreach(entries, (entry: HeaderEntry) => entry.column -> entry.leaf) { entry =>
        DslLayer.child(new HeaderSlot(entry, browser)) {}
      }
    }
  }

  /** The header entries grouped by row. Every depth up to the header row count gets a row, so the
    * markup matches `headerRowCountProperty` and the body rows' `aria-rowindex` offset.
    */
  private def currentHeaderRows: Vector[(Int, Vector[HeaderEntry])] = {
    val entries = currentHeaderEntries
    val rows    = entries.map(entry => entry.depth + entry.rowSpan).maxOption.getOrElse(1)
    (0 until rows).toVector.map(depth => depth -> entries.filter(_.depth == depth))
  }

  /** Requested remote sort descriptors, not a promise that the corresponding load succeeded. */
  val sortingProperty: ReadOnlyProperty[Vector[RemoteSort]] =
    headerStateRevisionProperty.map(_ => currentRemoteSorting)
  private val contentHeaderHeightProperty = Property(0.0)
  private val attachedColumns = mutable.LinkedHashMap.empty[TableColumn[S, ?], Subscriptions]

  private var contentHeaderBody: Option[AbstractComponent ?=> Unit] = None
  private var placeholderBody: Option[AbstractComponent ?=> Unit]   = None
  private var contentHeaderComponent: Div | Null                               = null
  private var scrollNavigationMounted                                          = false
  private val mountedRows                                    = mutable.Map.empty[Int, TableRow[S]]
  private var rowFocusPrefix: Option[String]                 = None
  private var pendingScrollIndex: Option[Int]                = None
  private var pendingScrollColumn: Option[TableColumn[S, ?]] = None
  private var pendingColumnMove: Option[(TableColumn[S, ?], Int)] = None
  private var pendingAutoFit: Option[TableColumn[S, ?]]           = None
  private var columnParentStack: List[TableColumn[S, ?]]          = Nil
  private val mountedCells                      = mutable.LinkedHashSet.empty[TableCell[S, ?]]
  private val mountedCellIds                    = mutable.Map.empty[TableCell[S, ?], String]
  private var nextCellFocusId                   = 0L
  private var composingTarget: Option[dom.Node] = None
  private var headerViewport: Div | Null        = null
  private var rowsSurface: Div | Null           = null
  private val physicalScrollLeftProperty        = Property(0.0)
  private[table] val columnHeaders              = mutable.Map.empty[TableColumn[S, ?], Div]
  private[table] val columnDropMarker = Property[Option[(TableColumn[S, ?], Boolean)]](None)
  private[table] var cancelColumnDrag: () => Unit = () => ()

  private[table] def horizontalColumnDelta(physicalDelta: Int): Int =
    if (directionProperty.get == TableDirection.RightToLeft) -physicalDelta else physicalDelta

  private[table] def horizontalResizeDelta(physicalDelta: Double): Double =
    if (directionProperty.get == TableDirection.RightToLeft) -physicalDelta else physicalDelta

  private[table] def checkColumnMutation(): Unit =
    if (isBound) HostMutationGuard.checkRemoval(host)

  private[table] def validateRootColumns(candidate: Seq[TableColumn[S, ?]]): Unit =
    TableColumnTree.validate(candidate, this)

  private[table] def validateColumnChildren(
      parent: TableColumn[S, ?],
      candidate: Seq[TableColumn[S, ?]]
  ): Unit = {
    require(!isDisposed, "Cannot change the columns of a disposed TableView")
    checkColumnMutation()
    TableColumnTree.validate(columns.toVector, this, Some(parent -> candidate))
  }

  private[table] def registerCell(cell: TableCell[S, ?]): Unit = {
    mountedCells.add(cell)
    // A page on a server gives an id to the cell and the row that need one.
    if (!isServed) ensureCellFocusId(cell)
    updateActiveRow()
    val row = cell.tableRow
    if (row != null) row.nn.cells ::= cell
    cell.own(new Registration(cell))
  }

  /** One object for each cell: a page on a server is held with all of them. */
  private final class Registration(cell: TableCell[S, ?]) extends Subscription {
    private var isOver      = false
    def isClosed: Boolean   = isOver
    def skipPending(): Unit = ()
    def close(): Unit       = if (!isOver) {
      isOver = true
      cell.onDisposed()
      editModel.cellDisposed(cell)
      mountedCells.remove(cell)
      val row = cell.tableRow
      if (row != null) row.nn.cells = row.nn.cells.filterNot(_ eq cell)
      mountedCellIds.remove(cell)
      updateActiveRow()
    }
  }

  private def ensureCellFocusId(cell: TableCell[S, ?]): Option[String] =
    rowFocusPrefix.map { prefix =>
      mountedCellIds.getOrElseUpdate(
        cell, {
          nextCellFocusId += 1
          val id = s"${prefix}cell-$nextCellFocusId"
          cell.setAttribute("id", id)
          id
        }
      )
    }

  override private[control] def mountedRow(index: Int): Option[ElementComponent] = mountedRows.get(index)

  private[table] def registerRow(row: TableRow[S]): Unit = {
    val index = row.shownIndex
    mountedRows.update(index, row)
    rowMounted(index, row)
    if (!isServed) rowFocusPrefix.foreach(prefix => row.setAttribute("id", s"$prefix$index"))
    updateActiveRow()
    row.own(Subscription.onClose {
      row.onDisposed()
      if (mountedRows.get(index).contains(row)) mountedRows.remove(index)
      updateActiveRow()
    })
  }

  // What a row or a cell shows of the table is told to all of them: one that followed it by itself would need a holder
  // and a listener for each, and a page on a server is held with all its cells.
  private def tellRows(tell: TableRow[S] => Unit): Unit =
    mountedRows.values.toVector.foreach(row => if (!row.isDisposed) tell(row))

  private def tellCells(tell: TableCell[S, ?] => Unit): Unit =
    mountedCells.toVector.foreach(cell => if (!cell.isDisposed) tell(cell))

  private def tellCellsOf(column: TableColumn[S, ?])(tell: TableCell[S, ?] => Unit): Unit =
    tellCells(cell => if (cell.tableColumn eq column) tell(cell))

  private def installRowObservers(): Unit = {
    own(headerRowCountProperty.onChange((_, _) => tellRows(_.onTableHeader())))
    own(showHeaderProperty.onChange((_, _) => tellRows(_.onTableHeader())))
    own(focusedIndexProperty.onChange((_, index) => tellRows(_.onTableFocus(index))))
    own(focusedCellProperty.onChange { (_, position) =>
      tellRows(_.onTableCellFocus(position))
      tellCells(_.onTableFocus(position))
    })
    own(selectedIndicesProperty.onChange((_, _) => tellRows(_.onTableSelection(selectionModel))))
    own(selectedCellsProperty.onChange((_, _) => tellCells(_.onTableSelection(selectionModel))))
    own(rowDisabledProperty.onChange((_, predicate) => tellRows(_.onTableDisabling(predicate))))
    own(editingCellProperty.onChange((_, position) => tellCells(_.onTableEditing(position))))
    own(editableProperty.onChange((_, _) => tellCells(_.onTableEditability())))
    own(columnEditabilityRevisionProperty.onChange((_, _) => tellCells(_.onTableEditability())))
    own(visibleLeafColumns.onChange { (_, columns) =>
      if (isServed) tellRows(_.onTableColumns())
      tellCells(_.onTableColumns(columns))
    })
    if (!isServed) own(renderedWidthsProperty.onChange((_, widths) => tellCells(_.onTableWidths(widths))))
  }

  private def updateActiveRow(): Unit = if ((browserRendering || isServed) && !isDisposed) {
    val focusedColumn = Option(focusModel.focusedColumn)
    val id            = focusedColumn match {
      case Some(column) =>
        mountedCells.iterator
          .find(cell =>
            !cell.isDisposed && cell.shownIndex == focusModel.focusedIndex &&
              (cell.tableColumn eq column)
          )
          .flatMap(ensureCellFocusId)
      case None =>
        for {
          prefix <- rowFocusPrefix
          row    <- mountedRows.get(focusModel.focusedIndex) if !row.isDisposed
        } yield {
          val id = s"$prefix${row.shownIndex}"
          if (isServed) row.setAttribute("id", id)
          id
        }
    }
    id match {
      case Some(value) => setAttribute("aria-activedescendant", value)
      case None        => removeAttribute("aria-activedescendant")
    }
  }

  private[table] def focusRowFromPointer(index: Int): Unit = if (canMoveColumns) {
    focusModel.focus(index)
    takeFocusFromPointer()
  }

  private[table] def focusCellFromPointer(
      index: Int,
      column: TableColumn[S, ?]
  ): Unit = if (canMoveColumns) {
    focusModel.focus(index, column)
    takeFocusFromPointer()
  }

  /** A browser that shows a page of a server's has given the focus to the table by itself, when the pointer went down. */
  private def takeFocusFromPointer(): Unit = if (browserRendering) host.focus()

  private[table] def focusGridAfterEditor(): Unit =
    if (live && !isDisposed) host.focus()

  /** Starts the integrated editor in the focused cell. Row-only focus chooses the first mounted
    * integrated cell in visible-column order.
    */
  private[table] def startFocusedIntegratedEdit(): Boolean = {
    val row = focusModel.focusedIndex
    if (row < 0) false
    else {
      val focusedColumn = Option(focusModel.focusedColumn)
      val candidates    = mountedCells.iterator
        .filter(cell =>
          !cell.isDisposed && !cell.isEmptyNow && cell.shownIndex == row &&
            cell.supportsIntegratedEditor
        )
        .toVector
        .sortBy(cell => getVisibleLeafIndex(cell.tableColumn))
      val candidate = focusedColumn match {
        case Some(column) => candidates.find(cell => cell.tableColumn eq column)
        case None         => candidates.headOption
      }
      candidate.exists(_.startIntegratedEdit())
    }
  }

  /** Tab order is row-major across the current visible leaf columns. It changes logical focus and
    * reveals the destination, but deliberately does not open a second edit session.
    */
  private[table] def moveFocusAfterEdit(
      row: Int,
      column: TableColumn[S, ?],
      backwards: Boolean
  ): Unit = {
    val leaves      = visibleLeafColumns.get
    val columnIndex = leaves.indexOf(column)
    val count       = math.max(0, items.totalLength)
    if (columnIndex >= 0 && count > 0 && leaves.nonEmpty) {
      val current = row.toLong * leaves.size + columnIndex
      val next    = current + (if (backwards) -1L else 1L)
      val limit   = count.toLong * leaves.size
      if (next >= 0 && next < limit) {
        val nextRow    = (next / leaves.size).toInt
        val nextColumn = leaves((next % leaves.size).toInt)
        focusModel.focus(nextRow, nextColumn)
        scrollTo(nextRow)
        scrollToColumn(nextColumn)
      }
    }
    focusGridAfterEditor()
  }

  /** Browser-only intrinsic sizing of the header and at most 100 mounted, loaded cells. No remote
    * fetch or renderer calls. Bounds and the current resize policy still apply. True means a width
    * changed, or a valid hydration-time request was queued, or in a page that runs on a server that the browser was asked.
    */
  def autoFitColumn(column: TableColumn[S, ?]): Boolean =
    if (
      !live || column == null || !column.resizable ||
      getVisibleLeafIndex(column) < 0 || !canMoveColumns
    ) false
    else if (isServed) {
      host.ask(Watch.NaturalWidth, List(getVisibleLeafIndex(column) + 1.0)) { told =>
        environment.dispatch {
          if (told(0) > 0 && getVisibleLeafIndex(column) >= 0) { val _ = resizeColumn(column, told(0) - column.width) }
        }
      }
      true
    }
    else if (!scrollNavigationMounted) {
      pendingAutoFit = Some(column)
      true
    } else {
      cancelColumnDrag()
      val cells = mountedCells.iterator
        .filter(cell => (cell.tableColumn eq column) && !cell.isEmptyNow)
        .toVector
        .sortBy(_.shownIndex)
        .take(TableColumnAutoFit.sampleLimit)
      val samples = columnHeaders.get(column).toVector ++ cells
      val widths  = samples.flatMap(TableColumnAutoFit.measure)
      widths.maxOption.exists(width => resizeColumn(column, width - column.width))
    }

  /** The user has gone to the table itself: some row has the focus from now on. */
  private def focusSomeRow(otherwise: => Int): Unit =
    if (focusModel.focusedIndex < 0)
      focusModel.focus(if (selectedIndexProperty.get >= 0) selectedIndexProperty.get else otherwise)

  private def firstVisibleRow: Int =
    if (isPaging) pageStart
    else {
      val index = geometry.indexForOffset(math.max(0.0, scrollTopProperty.get - geometry.headerOffset))
      math.max(0, math.min(index, renderableCount - 1))
    }

  /** The user has pressed a key at the table itself; whether it had a meaning. */
  private def navigate(event: UiEvent): Boolean = {
    val pageRows =
      if (variableRowHeightProperty.get) {
        measuredRowGeometry.rebuildPrefixIfDirty()
        val start = math.max(0.0, scrollTopProperty.get - geometry.headerOffset)
        math.max(
          1,
          measuredRowGeometry.indexForOffset(start + viewportHeightProperty.get) -
            measuredRowGeometry.indexForOffset(start) - 1
        )
      } else
        math.max(
          1,
          (viewportHeightProperty.get / math.max(1.0, rowHeightProperty.get)).toInt - 1
        )
    val isHandled = TableRowKeyboard.handle(this, event, pageRows)
    if (isHandled) event.stopPropagation()
    isHandled
  }

  private[table] def canMoveColumns: Boolean =
    if (isDisposed || composingTarget.exists(_.isConnected)) false
    else {
      try { checkColumnMutation(); true }
      catch { case _: HostWriteBlocked => false }
    }

  /** Browser command: move to a final visible index. Hidden columns retain their relative order.
    * Reorderable restricts user gestures, not this API. Hydration defers the latest valid request.
    */
  def moveColumn(column: TableColumn[S, ?], toVisibleIndex: Int): Boolean = {
    val visible = visibleLeafColumns.get
    val from    = visible.indexOf(column)
    val target  = visible.lift(toVisibleIndex)
    val parent  = Option(column).flatMap(value => Option(value.parentColumn)).orNull
    if (
      !live || from < 0 || toVisibleIndex < 0 || toVisibleIndex >= visible.size ||
      from == toVisibleIndex || target.isEmpty ||
      !(Option(target.get.parentColumn).orNull eq parent) || !canMoveColumns
    ) false
    else if (!scrollNavigationMounted) {
      pendingColumnMove = Some((column, toVisibleIndex))
      true
    } else {
      val siblings  = if (parent == null) columns else parent.columns
      val targetCol = target.get
      val remaining = siblings.toVector.filterNot(_ eq column)
      val insertion = remaining.indexOf(targetCol) + (if (from < toVisibleIndex) 1 else 0)
      siblings.setAll(remaining.patch(insertion, Seq(column), 0))
      true
    }
  }

  /** Drop boundary in visible coordinates; outside the clipped header is not a valid drop. */
  private[table] def columnDropAt(x: Double, y: Double): Option[Int] =
    domElement(headerViewport).flatMap { viewport =>
      val bounds = viewport.getBoundingClientRect()
      if (x < bounds.left || x > bounds.right || y < bounds.top || y > bounds.bottom) None
      else {
        val visible     = visibleLeafColumns.get
        val rightToLeft = directionProperty.get == TableDirection.RightToLeft
        Some(visible.indexWhere { column =>
          columnHeaders.get(column).flatMap(header => domElement(header)).exists { header =>
            val rect = header.getBoundingClientRect()
            if (rightToLeft) x > (rect.left + rect.right) / 2
            else x < (rect.left + rect.right) / 2
          }
        } match { case -1 => visible.size; case index => index })
      }
    }

  private[table] def markColumnDrop(boundary: Option[Int]): Unit = {
    val visible = visibleLeafColumns.get
    columnDropMarker.set(boundary.flatMap { index =>
      visible.lift(index).map(_ -> true).orElse(visible.lastOption.map(_ -> false))
    })
  }

  /** Makes an absolute view position visible without selecting it or changing the display mode.
    * Browser-only: requests during composition/hydration wait for the mounted viewport. Unknown
    * positions are ignored; unloaded positions inside the known remote extent are supported.
    */
  def scrollTo(index: Int): Unit =
    if (!isDisposed && live && index >= 0 && index < renderableCount) {
      pendingScrollIndex = Some(index)
      flushScrollRequest()
    }

  /** Finds the first loaded matching item. Searching does not fetch missing remote items. */
  def scrollTo(item: S): Unit =
    if (!isDisposed && live)
      (0 until renderableCount).find(index => itemAt(index).contains(item)).foreach(scrollTo)

  /** Reveals a visible column with minimal horizontal movement, without selecting or focusing it.
    * The latest browser request waits for hydration and a measurable viewport. It follows the
    * column instance across reordering; hidden, removed and foreign columns are ignored.
    */
  def scrollToColumn(column: TableColumn[S, ?]): Unit =
    if (!isDisposed && live && column != null && getVisibleLeafIndex(column) >= 0) {
      pendingScrollColumn = Some(column)
      flushColumnScrollRequest()
    }

  /** Index in the current visible leaf projection, resolved to a column at request time. */
  def scrollToColumnIndex(index: Int): Unit = scrollToColumn(getVisibleLeafColumn(index))

  private def horizontalMaximum(viewport: dom.html.Element): Double =
    horizontalMaximum(viewport.clientWidth.toDouble)

  private def horizontalMaximum(viewportWidth: Double): Double =
    math.max(0.0, renderedWidthsProperty.get.sum - viewportWidth)

  private def logicalHorizontalOffset(viewport: dom.html.Element, physical: Double): Double =
    logicalHorizontalOffset(horizontalMaximum(viewport), physical)

  private def logicalHorizontalOffset(maximum: Double, physical: Double): Double = {
    val raw     =
      if (directionProperty.get == TableDirection.RightToLeft) maximum - physical else physical
    math.max(0.0, math.min(raw, maximum))
  }

  private def applyLogicalHorizontalOffset(): Unit =
    if (isServed) {
      val maximum  = horizontalMaximum(viewportWidthProperty.get)
      val logical  = math.max(0.0, math.min(scrollLeftProperty.get, maximum))
      val physical = if (directionProperty.get == TableDirection.RightToLeft) maximum - logical else logical
      // The browser tells how far it is scrolled when it is, and the header follows it there.
      if (hasServedSize && math.abs(physical - physicalScrollLeftProperty.get) > 0.5) {
        physicalScrollLeftProperty.set(physical)
        viewportHost.foreach(_.scrollLeftTo(physical))
      }
      scrollLeftProperty.set(logical)
    } else domElement(viewportComponent).foreach(applyLogicalHorizontalOffset)

  private def applyLogicalHorizontalOffset(viewport: dom.html.Element): Unit = {
    val maximum  = horizontalMaximum(viewport)
    val logical  = math.max(0.0, math.min(scrollLeftProperty.get, maximum))
    val physical =
      if (directionProperty.get == TableDirection.RightToLeft) maximum - logical else logical
    viewport.scrollLeft = physical
    physicalScrollLeftProperty.set(viewport.scrollLeft)
    scrollLeftProperty.set(logicalHorizontalOffset(viewport, viewport.scrollLeft))
  }

  private def flushColumnScrollRequest(): Unit =
    if (!isDisposed && scrollNavigationMounted)
      pendingScrollColumn.foreach { column =>
        val index = getVisibleLeafIndex(column)
        if (index < 0) pendingScrollColumn = None
        else
          measuredViewportWidth.foreach { viewportWidth =>
            pendingScrollColumn = None
            val widths = renderedWidthsProperty.get
            val next   = TableScrollPosition.reveal(
              widths.take(index).sum,
              widths(index),
              scrollLeftProperty.get,
              viewportWidth,
              widths.sum
            )
            scrollLeftProperty.set(next)
            applyLogicalHorizontalOffset() // Includes native clamping; sync header now.
            onScrollToColumnProperty.get.foreach(_(column))
          }
      }

  private def measuredViewportWidth: Option[Double] =
    if (isServed) Option.when(hasServedSize)(viewportWidthProperty.get)
    else domElement(viewportComponent).map(_.clientWidth.toDouble).filter(_ > 0)

  private def flushServedScrollRequest(): Unit =
    if (hasServedSize) pendingScrollIndex.foreach { index =>
      pendingScrollIndex = None
      if (index < renderableCount) {
        initialScrollIndex = -1
        if (isPaging) pageIndexProperty.set(pageIndexForOffset(index))
        val next = TableScrollPosition.reveal(
          geometry.headerOffset + rowTopInSurface(index),
          rowHeightFor(index),
          scrollTopProperty.get,
          viewportHeightProperty.get,
          geometry.headerOffset + rowsSurfaceHeight
        )
        if (next != scrollTopProperty.get) {
          scrollTopProperty.set(next)
          scrollViewportTo(next)
        } else recomputeVisible()
        if (variableRowHeightProperty.get) seekRow(index)
        onScrollToProperty.get.foreach(_(index))
      }
    }

  private def flushScrollRequest(): Unit =
    if (isDisposed || !scrollNavigationMounted || visibleColumns.isEmpty) ()
    else if (isServed) flushServedScrollRequest()
    else
      domElement(viewportComponent).filter(_.clientHeight > 0).foreach { viewport =>
        pendingScrollIndex.foreach { index =>
          pendingScrollIndex = None
          if (index < renderableCount) {
            // An explicit request supersedes cookie/URL restoration, including a jump to row 0.
            initialScrollIndex = -1
            hydrating = false
            domElement(contentHeaderComponent)
              .foreach(header => contentHeaderHeightProperty.set(header.offsetHeight.toDouble))
            applyViewportSize(viewport.clientWidth.toDouble, viewport.clientHeight.toDouble)
            if (isPaging) pageIndexProperty.set(pageIndexForOffset(index))
            val next = TableScrollPosition.reveal(
              geometry.headerOffset + rowTopInSurface(index),
              rowHeightFor(index),
              scrollTopProperty.get,
              viewportHeightProperty.get,
              geometry.headerOffset + rowsSurfaceHeight
            )
            scrollTopProperty.set(next)
            recomputeVisible() // Also loads a missing range when the offset did not change.
            viewport.scrollTop = next
            scrollTopProperty.set(viewport.scrollTop) // Keep the model in sync with DOM clamping.
            onScrollToProperty.get.foreach(_(index))
          }
        }
      }

  override protected def onViewportMeasured(): Unit = {
    if (isServed && !hasServedSize) {
      hasServedSize = true
      // From right to left it begins at the other end, which nobody knew until now.
      applyLogicalHorizontalOffset()
    }
    // Releasing hydration may move the surface from the server's absolute crawl slice to a layout
    // relative to the page. Rows that stay mounted follow the geometry revision for their `top`,
    // so the release publishes one -- as VirtualListView and DataGrid do.
    val releasingHydration = hydrating
    super.onViewportMeasured()
    if (releasingHydration && !hydrating) bumpItemState()
    flushScrollRequest()
    flushColumnScrollRequest()
  }

  private val fixedRowGeometry =
    new FixedRowGeometry(
      rowHeight = () => rowHeightProperty.get,
      headerHeightValue = () => contentHeaderHeight,
      overscanRows = TableView.overscanRows
    )

  private val measuredRowGeometry =
    new MeasuredRowGeometry(
      estimateHeight = () => math.max(1.0, rowHeightProperty.get),
      headerHeightValue = () => contentHeaderHeight,
      overscanPx = () => math.max(1.0, rowHeightProperty.get) * TableView.overscanRows
    )

  override protected def geometry: ItemGeometry =
    if (variableRowHeightProperty.get) measuredRowGeometry else fixedRowGeometry

  private def rowOffset(index: Int): Double =
    if (variableRowHeightProperty.get) {
      measuredRowGeometry.rebuildPrefixIfDirty()
      measuredRowGeometry.offsetFor(math.max(0, index))
    } else math.max(0, index) * math.max(1.0, rowHeightProperty.get)

  private def rowTopInSurface(index: Int): Double =
    rowOffset(index) - (if (pagedVisibleRange) rowOffset(pageStart) else 0.0)

  private def rowHeightFor(index: Int): Double =
    if (variableRowHeightProperty.get) measuredRowGeometry.heightFor(index)
    else math.max(1.0, rowHeightProperty.get)

  private def rowsSurfaceHeight: Double =
    if (pagedVisibleRange) {
      val (start, end) = pageRange(displayItemCount)
      rowOffset(end) - rowOffset(start)
    } else geometry.contentHeight(displayItemCount)

  override protected def crawlControlName: String = "TableView"
  override protected def crawlDefaultLimit: Int   = TableView.defaultLimit
  override protected def pagingUrlKey: String     = crawlIdProperty.get.getOrElse("table")

  override protected def renderableCount: Int = math.max(0, dataSource.totalLength)

  override protected def resetMeasurements(): Unit = {
    measuredRowGeometry.clear()
    scheduleMountedRowMeasure()
  }

  private var mountedRowMeasureFrame = 0

  private def scheduleMountedRowMeasure(): Unit =
    if (isServed) {
      if (variableRowHeightProperty.get)
        remeasureServed(applyRowMeasurements(mountedRows.toVector.flatMap { (index, row) =>
          row.measuredHeight.map(height => (index, row, height))
        }))
    } else if (browserRendering && variableRowHeightProperty.get && mountedRowMeasureFrame == 0) {
      mountedRowMeasureFrame = dom.window.requestAnimationFrame { _ =>
        mountedRowMeasureFrame = 0
        if (!isDisposed && !hydrating)
          applyRowMeasurements(mountedRows.toVector.flatMap { (index, row) =>
            row.measuredHeight.map(height => (index, row, height))
          })
      }
    }

  private[table] def handleMeasuredRowHeight(row: TableRow[S], height: Double): Unit =
    applyRowMeasurements(Vector((row.shownIndex, row, height)))

  private def applyRowMeasurements(measurements: Seq[(Int, TableRow[S], Double)]): Unit =
    if (!isDisposed && !hydrating && variableRowHeightProperty.get) {
      measuredRowGeometry.rebuildPrefixIfDirty()
      val anchor = measuredRowGeometry.indexForOffset(
        math.max(0.0, scrollTopProperty.get - geometry.headerOffset)
      )
      var anchorDelta = 0.0
      var changed     = false
      measurements.foreach { (index, row, height) =>
        if (height > 0 && mountedRows.get(index).contains(row))
          measuredRowGeometry.updateHeight(index, height).foreach { delta =>
            changed = true
            // The browser of a page on a server has kept in place what is seen, and has told it if it scrolled for that.
            if (!isPaging && !isServed && index < anchor) anchorDelta += delta
          }
      }
      if (changed) {
        measuredRowGeometry.rebuildPrefixIfDirty()
        bumpItemState()
        if (anchorDelta != 0.0) {
          val adjusted = math.max(0.0, scrollTopProperty.get + anchorDelta)
          scrollTopProperty.set(adjusted)
          scrollViewportTo(adjusted)
        } else recomputeVisible()
      }
    }

  /** Structural changes invalidate absolute-index measurements; mounted rows are remeasured. */
  override protected def handleLocalItemsChange(change: ListDataSource.Change[S]): Unit = {
    resetMeasurements()
    editModel.reconcile(change)
    registeredFocusModels.toVector.foreach(_.reconcile(change))
    registeredSelectionModels.toVector.foreach(_.reconcile(change))
    change match {
      case ListDataSource.Reset(_) => refresh()
      case _                       => refreshItemState()
    }
  }

  override protected def handleRemoteItemsChange(change: RemoteListChange[S]): Unit = {
    change match {
      case RemoteListChange.Reset() =>
        editModel.reconcile(ListDataSource.Reset(dataSource))
        registeredSelectionModels.toVector.foreach(
          _.reconcileReset(allowReferenceFallback = false)
        )
        registeredFocusModels.toVector.foreach(_.reconcileReset(allowReferenceFallback = false))
      case RemoteListChange.Structural(change) =>
        editModel.reconcile(change)
        registeredSelectionModels.toVector.foreach(_.reconcile(change))
        registeredFocusModels.toVector.foreach(_.reconcile(change))
      case RemoteListChange.RangeLoaded(from, untilExclusive) =>
        editModel.reconcileRangeLoaded(from, untilExclusive)
    }
    super.handleRemoteItemsChange(change)
  }

  /** Only TableView scrolls horizontally. Keep a browser-independent inline-start offset. */
  override protected def onScrollLeftChanged(scrollLeft: Double): Unit =
    if (isServed) {
      physicalScrollLeftProperty.set(scrollLeft)
      scrollLeftProperty.set(logicalHorizontalOffset(horizontalMaximum(viewportWidthProperty.get), scrollLeft))
    } else domElement(viewportComponent).foreach { viewport =>
      physicalScrollLeftProperty.set(scrollLeft)
      scrollLeftProperty.set(logicalHorizontalOffset(viewport, scrollLeft))
    }

  /** Update the measured viewport width used by column layout. */
  override protected def onViewportWidthMeasured(width: Double): Unit =
    val logical = scrollLeftProperty.get
    viewportWidthProperty.set(width)
    scrollLeftProperty.set(logical)
    applyLogicalHorizontalOffset()

  val renderedWidthsProperty: ReadOnlyProperty[Vector[Double]] =
    computed {
      val viewportWidth = viewportWidthProperty()
      columnStateRevisionProperty()
      val specs = columnWidthSpecs
      customResizePolicyProperty.get match {
        case Some(policy) =>
          TableColumnLayout.applyCustom(specs, specs.map(_.initial), viewportWidth, None, policy)
        case None =>
          TableColumnLayout.layout(specs, viewportWidth, columnResizePolicyProperty.get)
      }
    }

  private def columnWidthSpecs: Vector[TableColumnLayout.Column] =
    visibleColumns.snapshot.map(column =>
      column.widthSpec(userColumnWidths.getOrElse(column, column.prefWidth))
    )

  /** A resize of exactly `indices` (one leaf, or every visible leaf of a group -- C05), through the
    * active custom policy if one is set, the built-in strategy otherwise.
    */
  private def resizeAt(
      specs: Vector[TableColumnLayout.Column],
      widths: Vector[Double],
      indices: Vector[Int],
      delta: Double
  ): Vector[Double] =
    customResizePolicyProperty.get match {
      case Some(policy) =>
        TableColumnLayout.applyCustom(
          specs,
          widths,
          viewportWidthProperty.get,
          Some((indices, delta)),
          policy
        )
      case None =>
        TableColumnLayout.resizeGroup(specs, widths, indices, delta, columnResizePolicyProperty.get)
    }

  /** Resizes a visible leaf or group column by a pixel delta. A group has no width of its own --
    * only its visible leaf descendants do (`TableColumn.widthProperty` sums them) -- so resizing
    * one means resizing all of them together: they share `delta` proportionally to their current
    * width, and whatever they collectively cannot absorb compensates columns outside the group
    * through the same active policy as any other resize (`TableColumnLayout.resize`). True when any
    * part of the request was applied.
    */
  def resizeColumn(column: TableColumn[S, ?], delta: Double): Boolean = {
    if (isDisposed || column == null || !delta.isFinite || !column.resizable) return false
    val indices =
      if (column.columns.isEmpty) Vector(getVisibleLeafIndex(column))
      else visibleLeavesUnder(column).map(getVisibleLeafIndex)
    if (indices.isEmpty || indices.contains(-1)) false
    else {
      val specs  = columnWidthSpecs
      val before = renderedWidthsProperty.get
      val next   = resizeAt(specs, before, indices, delta)
      if (before == next) false
      else {
        visibleColumns.snapshot.zip(next).foreach { (col, width) =>
          userColumnWidths.update(col, width)
        }
        bumpColumnState()
        true
      }
    }
  }

  private val totalColumnWidthProperty: ReadOnlyProperty[Double] =
    renderedWidthsProperty.map(_.sum)

  // --- a page that runs on a server -----------------------------------------------------------

  /** Whether the browser of a page on a server has told how large the viewport is. */
  private var hasServedSize = false

  // There the widths and the height of the rows are the table's own CSS variables, and a cell names its column's: a
  // column that is made wider changes one style of the table, which the browser does by itself while the pointer moves,
  // and a row is made without asking the table for anything.
  private val columnNumbers = mutable.Map.empty[TableColumn[S, ?], Int]

  private[table] def numberOf(column: TableColumn[S, ?]): Int = columnNumbers.getOrElseUpdate(column, columnNumbers.size + 1)
  private[table] def widthName(column: TableColumn[S, ?]): String    = s"--ui-w${numberOf(column)}"

  private val columnWidths = mutable.Map.empty[TableColumn[S, ?], String]

  /** The style of a page on a server for the width of `column`, one text for all its cells. */
  private[table] def widthOf(column: TableColumn[S, ?]): String = columnWidths.getOrElseUpdate(column, s"var(${widthName(column)})")

  private def spanColumns()(using StyleProxy, AbstractComponent): Unit =
    if (isServed) {
      width = "var(--ui-wt)"
      minWidth = "var(--ui-wt)"
    } else {
      width = totalColumnWidthProperty.map(value => Css.px(value))
      minWidth = totalColumnWidthProperty.map(value => Css.px(value))
    }

  /** Whether the only column is as wide as the table, which the browser knows before the page on a server does. */
  private[ui] var fillsWidth: Boolean = false

  private def shareSizes(): Unit = {
    own(renderedWidthsProperty.observe { widths =>
      visibleColumns.snapshot.zip(widths).foreach((column, width) => setStyle(widthName(column), if (fillsWidth) "100%" else Css.px(width)))
    })
    own(visibleLeafColumns.observe { columns =>
      setStyle("--ui-wt", if (columns.isEmpty) "0px" else columns.map(widthOf).mkString("calc(", " + ", ")"))
    })
    own(rowHeightProperty.observe(height => setStyle("--ui-rm", Css.px(math.max(1.0, height)))))
    own(computed(if (variableRowHeightProperty()) "auto" else Css.px(math.max(1.0, rowHeightProperty()))).observe(setStyle("--ui-rh", _)))
  }

  /** What the browser has done with a column, the one of this number: made it so wide, or moved it before the one that is
    * at `value` by now.
    */
  private def columnGesture(number: Int, isMove: Boolean, value: Double): Unit =
    columnNumbers.collectFirst { case (column, `number`) => column }.foreach { column =>
      val index = getVisibleLeafIndex(column)
      if (isMove) {
        val target = value.toInt
        if (column.reorderable && index >= 0) { val _ = moveColumn(column, if (target > index) target - 1 else target) }
      } else if (column.resizable) {
        val before = column.width
        // The browser may show another width than the user wants, and gets the page's word on each.
        if (index >= 0) host.showsStyle(widthName(column), "")
        val _ = resizeColumn(column, value - before)
        if (index >= 0) setStyle(widthName(column), Css.px(column.width))
      }
    }

  def items: ListDataSource[S]                                   = dataSource
  def getVisibleLeafIndex(column: TableColumn[S, ?]): Int        = visibleColumns.indexOf(column)
  def getVisibleLeafColumn(index: Int): TableColumn[S, ?] | Null = visibleColumns.asSeq.lift(index).orNull
  private[table] def visibleLeavesUnder(column: TableColumn[S, ?]): Vector[TableColumn[S, ?]] =
    TableColumnTree.visibleLeaves(Seq(column))
  private[table] def allColumns: Vector[TableColumn[S, ?]] =
    TableColumnTree.nodes(columns.toVector).map(_.column)

  private[table] def isColumnEditable(column: TableColumn[S, ?]): Boolean = {
    var current: TableColumn[S, ?] | Null = column
    var result                            = true
    while (current != null && result) {
      result = current.editableProperty.get
      current = current.parentColumn
    }
    result
  }

  private[table] def canStartEdit[T](row: Int, column: TableColumn[S, T]): Boolean = {
    val mounted = mountedCells.iterator.find(cell =>
      cell.shownIndex == row && (cell.tableColumn eq column)
    )
    !isDisposed && editableProperty.get && column != null &&
    (column.tableViewProperty.get eq this) && getVisibleLeafIndex(column) >= 0 &&
    row >= 0 && row < items.totalLength && items.itemAt(row).nonEmpty && !isRowDisabled(row) &&
    isColumnEditable(column) && mounted.forall(_.isEditableNow)
  }

  def edit[T](row: Int, column: TableColumn[S, T]): Boolean = editModel.edit(row, column)
  def updateEdit(value: Any | Null): Boolean                = editModel.updateEdit(value)
  def commitEdit(): Boolean                                 = editModel.commitEdit()
  def commitEdit(value: Any | Null): Boolean                = editModel.commitEdit(value)
  def cancelEdit(): Boolean                                 = editModel.cancelEdit()

  private[control] def registerColumn(column: TableColumn[S, ?]): Unit = {
    columnParentStack.headOption match {
      case Some(parent) => if (!parent.columns.contains(column)) parent.columns.add(column)
      case None         => if (!columns.contains(column)) columns.add(column)
    }
  }

  private[control] def withColumnParent[T](parent: TableColumn[S, ?])(body: => T): T = {
    columnParentStack = parent :: columnParentStack
    try body
    finally columnParentStack = columnParentStack.tail
  }

  /** Detaching releases table-owned listeners; a removed column can be reused by its caller. */
  private def syncColumns(): Unit = {
    val tree    = TableColumnTree.nodes(columns.toVector)
    val current = tree.map(_.column)
    editModel.reconcileColumns(TableColumnTree.visibleLeaves(columns.toVector))
    attachedColumns.keys.filterNot(current.contains).toVector.foreach { column =>
      attachedColumns.remove(column).foreach(_.close())
      userColumnWidths.remove(column)
      column.detach(this)
    }
    tree.foreach(node => node.column.attach(this, node.parent))
    tree.map(_.column).filterNot(attachedColumns.contains).foreach { column =>
      val subscriptions = new Subscriptions()
      subscriptions += (column.prefWidthProperty.onChange { (_, _) =>
        userColumnWidths.remove(column)
        bumpColumnState()
      })
      subscriptions += (column.minWidthProperty.onChange((_, _) => bumpColumnState()))
      subscriptions += (column.maxWidthProperty.onChange((_, _) => bumpColumnState()))
      subscriptions += (column.resizableProperty.onChange((_, _) => bumpColumnState()))
      subscriptions += (
        column.editableProperty.onChange { (_, _) =>
          columnEditabilityRevisionProperty.set(columnEditabilityRevisionProperty.get + 1)
          editModel.reconcileColumns(TableColumnTree.visibleLeaves(columns.toVector))
        }
      )
      subscriptions += (column.sortableProperty.onChange((_, _) => bumpHeaderState()))
      subscriptions += (column.sortKeyProperty.onChange((_, _) => bumpHeaderState()))
      subscriptions += (column.visibleProperty.onChange((_, _) => syncVisibleColumns()))
      subscriptions += (column.columns.onChange(_ => syncColumns()))
      subscriptions += (column.cellClassesProperty.onChange((before, now) => tellCellsOf(column)(_.onColumnClasses(before, now))))
      subscriptions += (column.cellValueFactoryProperty.onChange((_, _) => tellCellsOf(column)(_.onValueFactory())))
      if (isServed) subscriptions += (column.cellMaking.onChange((_, _) => tellRows(_.onColumnMaking(column))))
      attachedColumns.put(column, subscriptions)
    }
    columnTreeRevisionProperty.set(columnTreeRevisionProperty.get + 1)
    columnEditabilityRevisionProperty.set(columnEditabilityRevisionProperty.get + 1)
    syncVisibleColumns()
  }

  /** A visibility change removes only hidden cells, retaining all other column instances. */
  private def syncVisibleColumns(): Unit = {
    val wanted = TableColumnTree.visibleLeaves(columns.toVector)
    editModel.reconcileColumns(wanted)
    if (visibleColumns.snapshot != wanted) visibleColumns.setAll(wanted)
    registeredFocusModels.toVector.foreach(_.reconcileColumns())
    registeredSelectionModels.toVector.foreach(_.reconcileColumns())
    bumpColumnState()
    placeholderVisibleProperty.set(renderableCount == 0 || visibleColumns.isEmpty)
    recomputeVisible()
    if (pendingScrollIndex.nonEmpty && scrollNavigationMounted) scheduleViewportMeasure()
  }

  /** Re-evaluates visible cells, including unobserved mutable data, without reloading the source.
    */
  def refresh(): Unit = {
    if (isDisposed) return
    refreshItemState()
    invalidateRows()
  }

  private def invalidateRows(): Unit =
    rowRendererRevisionProperty.set(rowRendererRevisionProperty.get + 1)

  private[control] def setContentHeader(
      body: AbstractComponent ?=> Unit
  ): Unit =
    contentHeaderBody = Some(body)

  private[control] def setPlaceholder(
      body: AbstractComponent ?=> Unit
  ): Unit =
    placeholderBody = Some(body)

  override def compose(): Unit = {
    browserRendering = Rendering.isBrowser(using this)
    hydrating = Rendering.isHydrating(using this)

    // Structural configuration must run before the dynamic mount points are created.
    // This gives SSR and hydration the same initial columns, rows and optional slots.
    configure(using this)
    initializeCrawlState()
    initializeUrlState()
    startAtKeptPlace()
    installObservers()
    installRowObservers()

    DslLayer.render(this) {
      addClass("ui-table-view")
      classIf("ui-table-view-editable", editableProperty)
      classIf("ui-table-view-editing", editingProperty)
      classIf(
        "ui-table-view-cell-selection",
        computed { selectionModelProperty().cellSelectionEnabledProperty() }
      )
      own(
        directionProperty.observe(direction => setAttribute("dir", direction.htmlValue))
      )
      setAttribute("role", "grid")
      setAttribute("tabindex", "0")
      own(focusedIndexProperty.observe(_ => updateActiveRow()))
      own(focusedCellProperty.observe(_ => updateActiveRow()))
      own(
        computed { selectionModelProperty().selectionModeProperty() }
          .observe(mode =>
            setAttribute("aria-multiselectable", (mode == TableSelectionMode.Multiple).toString)
          )
      )
      def updateCounts(): Unit = {
        setAttribute(
          "aria-rowcount",
          (renderableCount.toLong +
            (if (showHeaderProperty.get) headerRowCountProperty.get else 0)).toString
        )
        setAttribute("aria-colcount", visibleColumns.size.toString)
      }
      own(itemStateRevisionProperty.observe(_ => updateCounts()))
      own(visibleLeafColumns.observe(_ => updateCounts()))
      own(headerRowCountProperty.observe(_ => updateCounts()))
      own(showHeaderProperty.observe(_ => updateCounts()))
      resolvedCrawlId.foreach(setAttribute("id", _))
      if (isServed) {
        shareSizes()
        // Whether the pointer or a key has brought the focus here, the browser does not tell, and a click must not scroll.
        on("focusin", EventRule.any.onlySelf)(_ => focusSomeRow(firstVisibleRow))
        List(TableRowKeyboard.Moves, TableRowKeyboard.Edits, TableRowKeyboard.All)
          .foreach(rule => on("keydown", rule) { event => val _ = navigate(event) })
      }
      if (browserRendering) {
        // A click focuses the table before it is over. It says itself which row it means, and that row must not have moved
        // away from under the pointer by then.
        on("focusin") { event =>
          event.raw match {
            case raw: dom.FocusEvent
                if domElement(this).exists(table => table == raw.target && table.matches(":focus-visible")) &&
                  scrollNavigationMounted =>
              focusSomeRow(0)
              scrollTo(focusModel.focusedIndex)
            case _ => ()
          }
        }
        on("keydown") { event =>
          event.raw match {
            case key: dom.KeyboardEvent
                if domElement(this).exists(_ == key.target) && scrollNavigationMounted &&
                  !key.defaultPrevented && !key.isComposing =>
              if (navigate(event)) event.preventDefault()
            case _ => ()
          }
        }
        on("compositionstart") { event =>
          event.raw match {
            case raw: dom.Event =>
              composingTarget = Option(raw.target).collect { case node: dom.Node => node }
            case _ => ()
          }
          cancelColumnDrag()
        }
        on("compositionend")(_ => composingTarget = None)
      }
      classIf("ui-table-view-loading", remoteStateRevisionProperty.map(_ => remoteLoading))
      own(
        remoteStateRevisionProperty.observe(_ => setAttribute("aria-busy", remoteLoading.toString))
      )
      classIf("ui-table-view-error", remoteStateRevisionProperty.map(_ => remoteError.nonEmpty))

      style {
        display = "flex"
        flexDirection = "column"
        width = "100%"
        overflow = "hidden"
      }

      own(prefWidthProperty.observe {
        case Some(value) => setStyle("width", Css.px(value))
        case None        => ()
      })

      own(fixedHeightProperty.observe {
        case Some(value) =>
          val cssHeight = Css.px(math.max(0.0, value))
          setStyle("height", cssHeight)
          setStyle("min-height", cssHeight)
          setStyle("max-height", cssHeight)
        case None => ()
      })

      when(showHeaderProperty) {
        when(tableMenuButtonVisibleProperty) {
          DslLayer.child(new TableColumnMenu(TableView.this)) {}
        }
        headerViewport = div {
          classes = Seq("ui-table-header-viewport")
          style {
            position = "relative"
            css("direction", "ltr") // Match the normalized body scroll coordinate.
            overflow = "hidden"
            width = "100%"
            flex = "0 0 auto"
            height = computed(Css.px(headerRowCountProperty() * math.max(30.0, rowHeightProperty())))
          }

          div {
            val content = summon[Div]
            classes = Seq("ui-table-header-content")
            content.setAttribute("role", "rowgroup")
            style {
              display = "grid"
              spanColumns()
              height = "100%"
              if (!isServed) transform = physicalScrollLeftProperty.map(value => s"translateX(-${Css.px(value)})")
            }
            if (isServed)
              content.own(content.host.watch(Watch.Columns, List(TableView.this.host), Nil) { told =>
                environment.dispatch(columnGesture(told(0).toInt, told(1) == 1, told(2)))
              })
            own(
              directionProperty.observe(direction =>
                content.setStyle("direction", direction.htmlValue)
              )
            )
            if (isServed)
              own(visibleLeafColumns.observe(columns => content.setStyle("grid-template-columns", columns.map(widthOf).mkString(" "))))
            else
              own(
                renderedWidthsProperty.observe(widths =>
                  content.setStyle(
                    "grid-template-columns",
                    widths.map(value => Css.px(value)).mkString(" ")
                  )
                )
              )
            own(
              headerRowCountProperty.observe(rows =>
                content.setStyle(
                  "grid-template-rows",
                  s"repeat($rows, ${Css.px(math.max(30.0, rowHeightProperty.get))})"
                )
              )
            )
            own(
              rowHeightProperty.observe(value =>
                content.setStyle(
                  "grid-template-rows",
                  s"repeat(${headerRowCountProperty.get}, ${Css.px(math.max(30.0, value))})"
                )
              )
            )

            // 1.x's KeyedChildren over rows of its own: written only once hydration has claimed the server's rows (F29).
            val initial = currentHeaderRows
            val rows    = Property[Seq[(Int, Vector[HeaderEntry])]](initial)
            val browser = Rendering.isBrowser(using this)
            foreach(rows, (row: (Int, Vector[HeaderEntry])) => row._1) { row =>
              DslLayer.child(new HeaderRow(row.get._1, row.map(_._2), browser)) {}
            }
            var ready = !Rendering.isHydrating(using this)
            own(columnStateRevisionProperty.onChange { (_, _) =>
              if (ready) rows.set(currentHeaderRows)
            })
            Rendering.afterHydration {
              if (!content.isDisposed) {
                ready = true
                val current = currentHeaderRows
                if (current != initial) rows.set(current)
              }
            }(using this)
          }
        }
      }

      div {
        classes = Seq("ui-table-body-wrapper")
        style {
          position = "relative"
          flex = "1 1 auto"
          overflow = "hidden"
          width = "100%"
        }

        viewportComponent = div {
          classes = Seq("ui-table-viewport")
          style {
            position = "relative"
            css("direction", "ltr") // Normalize native scrollLeft across browsers.
            display = placeholderVisibleProperty.map(empty => if (empty) "none" else "block")
            width = "100%"
            height = "100%"
            overflowY = displayModeProperty.map {
              case CollectionDisplayMode.Paging    => "hidden"
              case CollectionDisplayMode.Scrolling => "auto"
            }
            overflowX = "auto"
          }
          on("scroll")(scrolled)

          div {
            val content = summon[Div]
            classes = Seq("ui-table-content")
            style {
              spanColumns()
            }
            own(
              directionProperty.observe(direction =>
                content.setStyle("direction", direction.htmlValue)
              )
            )
            own(
              totalColumnWidthProperty.onChange((_, _) => applyLogicalHorizontalOffset())
            )

            contentHeaderComponent = div {
              classes = Seq("ui-table-content-header")
              style {
                spanColumns()
                minHeight = itemStateRevisionProperty.map(_ => Css.px(declaredContentHeaderHeight))
                boxSizing = "border-box"
              }
              contentHeaderBody.foreach { body => body }
            }

            rowsSurface = div {
              classes = Seq("ui-table-rows-surface")
              style {
                position = "relative"
                spanColumns()
                // The rows are placed absolutely: without a height the pager would lie over them.
                if (browserRendering) height = contentHeightProperty
              }

              renderRows(foreach(visibleRowsProperty) { rowDefinition =>
                div {
                  classes = Seq("ui-table-row-slot")
                  if (isServed) style {
                    width = "var(--ui-wt)"
                    height = "var(--ui-rh)"
                    minHeight = "var(--ui-rm)"
                    display = "flex"
                  }
                  else style {
                    position = "absolute"
                    top = itemStateRevisionProperty.map(_ =>
                      Css.px(rowTopInSurface(rowDefinition.index))
                    )
                    left = "0"
                    width = totalColumnWidthProperty.map(value => Css.px(value))
                    height = computed(if (variableRowHeightProperty()) "auto" else Css.px(rowHeightProperty()))
                    minHeight = rowHeightProperty.map(value => Css.px(math.max(1.0, value)))
                    display = "flex"
                  }

                  mountedAnew(rowRendererRevisionProperty) { _ =>
                    val row = rowFactoryProperty.get.fold(new TableRow[S])(_(TableView.this))
                    require(row != null, "A row factory must not return null")
                    require(
                      row.tableView == null && !row.isBound && !row.isDisposed,
                      "A row factory must return a fresh, unmounted TableRow"
                    )
                    row.bindItem(rowDefinition.index, rowDefinition.item, TableView.this)
                    row
                  }
                }
              })
            }
          }

        }

        when(placeholderVisibleProperty) {
          div {
            classes = Seq("ui-table-placeholder")
            style { display = "flex" }
            placeholderBody match {
              case Some(body) => body
              case None       =>
                div {
                  classes = Seq("ui-table-default-placeholder")
                  text(placeholderTextProperty) {}
                }
            }
          }
        }
      }

      when(showFooterProperty) {
        renderPagingFooter("ui-table")
      }
    }
  }

  override def afterCompose(): Unit =
    if (isServed) {
      if (hasKeeper) initializeBrowserCrawlState()
      observeHeaderHeight(contentHeaderComponent, contentHeaderHeightProperty)
      observeServedViewport(rowsSurface.nn)
      onRowsMeasured { measured =>
        applyRowMeasurements(measured.map((index, row, height) => (index, row.asInstanceOf[TableRow[S]], height)))
        persistVisibleScrollOffset()
      }
      scrollNavigationMounted = true
      rowFocusPrefix = Some(TableRowKeyboard.nextServedRowPrefix())
      updateActiveRow()
    } else if (browserRendering) {
      initializeBrowserCrawlState()
      enableDefaultBrowserScrolling()
      scheduleViewportMeasure()
      observeHeaderHeight(contentHeaderComponent, contentHeaderHeightProperty)
      observeViewportSize()
      Rendering.afterHydration {
        scrollNavigationMounted = true
        rowFocusPrefix = Some(TableRowKeyboard.nextRowPrefix())
        mountedRows.foreach { (index, row) =>
          row.setAttribute("id", s"${rowFocusPrefix.get}$index")
        }
        mountedCells.foreach(ensureCellFocusId)
        updateActiveRow()
        applyLogicalHorizontalOffset()
        val move = pendingColumnMove
        pendingColumnMove = None
        move.foreach { case (column, index) => moveColumn(column, index) }
        val fit = pendingAutoFit
        pendingAutoFit = None
        fit.foreach(autoFitColumn)
        flushScrollRequest()
        flushColumnScrollRequest()
      }(using this)
    }

  private def installObservers(): Unit = {
    own(Subscription.onClose {
      if (mountedRowMeasureFrame != 0) dom.window.cancelAnimationFrame(mountedRowMeasureFrame)
      mountedRowMeasureFrame = 0
    })
    syncColumns()
    own(Subscription.onClose(editModel.dispose()))
    own(editableProperty.onChange((_, _) => editModel.tableEditableChanged()))
    own(Subscription.onClose {
      pendingScrollColumn = None
      attachedColumns.toVector.foreach { case (column, subscriptions) =>
        subscriptions.close()
        column.detach(this)
        column.dispose()
      }
      attachedColumns.clear()
    })
    own(displayModeProperty.onChange((_, _) => refreshItemState()))
    own(directionProperty.onChange { (_, _) =>
      cancelColumnDrag()
      applyLogicalHorizontalOffset()
    })
    own(columnResizePolicyProperty.onChange { (_, _) =>
      bumpColumnState()
      scrollLeftProperty.set(0.0)
      applyLogicalHorizontalOffset()
      scheduleViewportMeasure()
    })
    own(customResizePolicyProperty.onChange { (_, _) =>
      bumpColumnState()
      scrollLeftProperty.set(0.0)
      applyLogicalHorizontalOffset()
      scheduleViewportMeasure()
    })
    own(pageSizeProperty.onChange { (_, _) =>
      pageIndexProperty.set(0)
      refreshItemState()
    })
    own(pageIndexProperty.onChange((_, _) => refreshItemState()))
    own(scrollTopProperty.onChange { (_, _) =>
      recomputeVisible()
      persistVisibleScrollOffset()
    })
    own(viewportHeightProperty.onChange((_, _) => recomputeVisible()))
    own(viewportWidthProperty.onChange((_, _) => recomputeVisible()))
    own(columns.onChange(_ => syncColumns()))
    own(rowFactoryProperty.onChange((_, _) => invalidateRows()))
    own(rowHeightProperty.onChange { (_, _) =>
      if (variableRowHeightProperty.get) resetMeasurements()
      refreshItemState()
    })
    var previousVariableRowHeight = variableRowHeightProperty.get
    own(variableRowHeightProperty.onChange { (_, enabled) =>
      val oldGeometry =
        if (previousVariableRowHeight) measuredRowGeometry else fixedRowGeometry
      measuredRowGeometry.rebuildPrefixIfDirty()
      val oldOffset = math.max(0.0, scrollTopProperty.get - oldGeometry.headerOffset)
      val index     =
        if (renderableCount == 0) 0
        else math.min(renderableCount - 1, oldGeometry.indexForOffset(oldOffset))
      val withinRow =
        math.max(0.0, oldOffset - oldGeometry.topForIndex(index) + oldGeometry.headerOffset)
      previousVariableRowHeight = enabled
      resetMeasurements()
      refreshItemState()
      if (!isPaging && browserRendering && scrollNavigationMounted) {
        val target = geometry.headerOffset + rowOffset(index) +
          math.min(withinRow, math.max(0.0, rowHeightFor(index) - 1.0))
        scrollTopProperty.set(target)
        domElement(viewportComponent).foreach { viewport =>
          viewport.scrollTop = target
          scrollTopProperty.set(viewport.scrollTop)
        }
      } else if (!isPaging && isServed && hasServedSize && index > 0) {
        val target = geometry.headerOffset + rowOffset(index)
        scrollTopProperty.set(target)
        scrollViewportTo(target)
      }
    })
    own(headerRowsProperty.onChange((_, _) => refreshItemState()))
    own(crawlableProperty.onChange((_, _) => refreshConfiguredCrawlState()))
    own(crawlIdProperty.onChange((_, _) => refreshConfiguredCrawlState()))
    own(contentHeaderHeightProperty.onChange((_, _) => refreshItemState()))
    installItemObservers()
  }

  override protected def recomputeVisible(): Unit = {
    if (variableRowHeightProperty.get) measuredRowGeometry.rebuildPrefixIfDirty()
    val total = displayItemCount
    if (total == 0 || visibleColumns.isEmpty) {
      visibleRowsProperty.clear()
      setSpaces(0, 0)
    } else {
      val (start, end) = visibleRange(total)
      // Absolute slots in an overlapping window stay mounted. Source mutations may replace an
      // item at a slot; they are not interpreted as dense remote indices or stable entity keys.
      val dropBefore = visibleRowsProperty.iterator.takeWhile(_.index < start).length
      if (dropBefore > 0) visibleRowsProperty.removeRange(0, dropBefore)
      val keepUntil = visibleRowsProperty.iterator.takeWhile(_.index < end).length
      if (keepUntil < visibleRowsProperty.size)
        visibleRowsProperty.removeRange(keepUntil, visibleRowsProperty.size)

      var position = 0
      (start until end).foreach { index =>
        val item = itemAt(index)
        if (position >= visibleRowsProperty.size || visibleRowsProperty(position).index != index)
          visibleRowsProperty.insert(position, new VisibleRow(index, item))
        else {
          val previous = visibleRowsProperty(position).item
          val sameItem = (previous, item) match {
            case (Some(a), Some(b)) => a.asInstanceOf[AnyRef] eq b.asInstanceOf[AnyRef]
            case (None, None)       => true
            case _                  => false
          }
          if (!sameItem) visibleRowsProperty.update(position, new VisibleRow(index, item))
        }
        position += 1
      }
      setSpaces(rowTopInSurface(start), rowsSurfaceHeight - rowTopInSurface(end))
      // Also while hydrating: a saved crawl window may lie beyond what the client source holds, and
      // its rows are already on screen from the server. Waiting for the first viewport measurement
      // would leave them without data for a frame -- or for good where nothing measures.
      loadVisible(start, end)
    }
  }

  /** TableView adds two follow-ups to the inherited counters.
    *
    * Both were initially lost during consolidation in P3-1 because the base adopted versions from
    * the other controls -- only TableView has a header with sort indicators and a selection.
    */
  override protected def bumpRemoteState(): Unit = {
    super.bumpRemoteState()
    bumpHeaderState()
  }

  override protected def onRemoteSortingChanged(sorting: Vector[RemoteSort]): Unit = {
    super.onRemoteSortingChanged(sorting)
    bumpHeaderState()
  }

  override protected def refreshItemState(): Unit = {
    if (itemsUpdateInProgress) return
    placeholderVisibleProperty.set(renderableCount == 0 || visibleColumns.isEmpty)
    super.refreshItemState()
    refreshSelectedItem()
  }

  private def refreshSelectedItem(): Unit = {
    registeredSelectionModels.toVector.foreach(_.refresh())
    registeredFocusModels.toVector.foreach(_.refresh())
  }

  private def contentHeightProperty: ReadOnlyProperty[String] =
    itemStateRevisionProperty.map(_ => Css.px(rowsSurfaceHeight))

  private def declaredContentHeaderHeight: Double =
    if (contentHeaderBody.nonEmpty && headerRowsProperty.get > 0)
      math.max(1.0, rowHeightProperty.get) * headerRowsProperty.get
    else 0.0

  private def contentHeaderHeight: Double =
    if (contentHeaderBody.isEmpty) 0.0
    else math.max(declaredContentHeaderHeight, math.max(0.0, contentHeaderHeightProperty.get))

  private def placeholderTextProperty: ReadOnlyProperty[String] =
    remoteStateRevisionProperty.map { _ =>
      if (remoteLoading) "Loading table data..."
      else
        remoteError
          .flatMap(error => Option(error.getMessage))
          .filter(_.nonEmpty)
          .getOrElse(
            if (remoteError.nonEmpty) "Could not load table data" else "No content in table"
          )
    }

  private def currentRemoteSorting: Vector[RemoteSort] =
    Option(currentRemoteItems).fold(Vector.empty[RemoteSort])(_.getSorting)

  private def sortKeyOf(column: TableColumn[S, ?]): Option[String] =
    column.sortKeyProperty.get.map(_.trim).filter(_.nonEmpty)

  private def currentSortFor(column: TableColumn[S, Any]): Option[RemoteSort] =
    sortKeyOf(column).flatMap(key => currentRemoteSorting.find(_.field == key))

  private def isRemoteSortable(column: TableColumn[S, ?]): Boolean =
    Option(currentRemoteItems).exists(remote =>
      remote.supportsSorting && column.sortableProperty.get && sortKeyOf(column).nonEmpty
    )

  /** Browser command: cycles unsorted/ascending/descending. Shift/additive preserves priorities.
    * Returns false before hydration completes, for unavailable columns or after disposal.
    */
  def toggleSort(column: TableColumn[S, ?], additive: Boolean = false): Boolean =
    if (
      !canRequestSort || column == null ||
      getVisibleLeafIndex(column) < 0 || !isRemoteSortable(column)
    ) false
    else
      applyRemoteSorting(
        TableSortOrder.toggle(currentRemoteSorting, sortKeyOf(column).get, additive)
      )

  def clearSort(): Boolean =
    if (!canRequestSort || currentRemoteSorting.isEmpty) false
    else applyRemoteSorting(Vector.empty)

  /** Replaces the complete requested order atomically. Invalid/hidden/foreign/locked columns, empty
    * sort keys and duplicate keys reject the whole command. Empty order requests unsorted.
    * Repeating the same order still asks the source to reload (in-flight deduplication is its own).
    */
  def setSortOrder(order: Seq[TableSort[S]]): Boolean =
    canRequestSort && TableSortOrder
      .resolve(order, visibleColumns.snapshot)
      .exists(applyRemoteSorting)

  /** Reissues the source's current requested sorting, including hidden or externally supplied keys.
    * Does not add/change terms; useful for retry after a load failure. Browser-only.
    */
  def sort(): Boolean = canRequestSort && applyRemoteSorting(currentRemoteSorting)

  private def canRequestSort: Boolean =
    live && (scrollNavigationMounted || !browserRendering) && canMoveColumns &&
      Option(currentRemoteItems).exists(_.supportsSorting)

  private def applyRemoteSorting(next: Vector[RemoteSort]): Boolean =
    Option(currentRemoteItems) match {
      case Some(remote) if remote.supportsSorting =>
        initialScrollIndex = -1
        crawlState = crawlState.copy(offset = 0).withSorting(next)
        persistCrawlState(crawlState)
        pageIndexProperty.set(0)
        scrollTopProperty.set(0.0)
        scrollViewportTo(0.0)
        discardResult(remote.applySorting(next))
        true
      case _ => false
    }

  def select(index: Int): Unit = selectionModel.select(index)
  def clearSelection(): Unit   = selectionModel.clearSelection()
  def select(item: S): Unit    = selectionModel.select(item)

  def setRowDoubleClickHandler(handler: S => Unit): Unit =
    rowDoubleClickHandlerProperty.set(Option(handler))

  private[control] def fireRowDoubleClick(item: S): Unit =
    rowDoubleClickHandlerProperty.get.foreach(_(item))

  private def bumpColumnState(): Unit = {
    columnStateRevisionProperty.set(columnStateRevisionProperty.get + 1)
    bumpHeaderState()
  }

  private def bumpHeaderState(): Unit =
    headerStateRevisionProperty.set(headerStateRevisionProperty.get + 1)

}

object TableView {
  def editable(using table: TableView[?]): Boolean                = table.editableProperty.get
  def editable_=(value: Boolean)(using table: TableView[?]): Unit =
    table.editableProperty.set(value)
  def editable_=(value: ReadOnlyProperty[Boolean])(using table: TableView[?]): Unit =
    table.own(value.observe(table.editableProperty.set))

  def columnMenuText(using table: TableView[?]): String = table.columnMenuTextProperty.get
  def columnMenuText_=(value: String)(using table: TableView[?]): Unit =
    table.columnMenuTextProperty.set(value)
  def columnMenuText_=(value: ReadOnlyProperty[String])(using table: TableView[?]): Unit =
    table.own(value.observe(table.columnMenuTextProperty.set))
  def tableMenuButtonVisible(using table: TableView[?]): Boolean =
    table.tableMenuButtonVisibleProperty.get
  def tableMenuButtonVisible_=(value: Boolean)(using table: TableView[?]): Unit =
    table.tableMenuButtonVisibleProperty.set(value)
  def tableMenuButtonVisible_=(value: ReadOnlyProperty[Boolean])(using table: TableView[?]): Unit =
    table.own(value.observe(table.tableMenuButtonVisibleProperty.set))
  def columnResizePolicy(using table: TableView[?]): ColumnResizePolicy =
    table.columnResizePolicyProperty.get
  def columnResizePolicy_=(policy: ColumnResizePolicy)(using table: TableView[?]): Unit =
    table.columnResizePolicyProperty.set(policy)
  // C05: an escape hatch alongside the seven built-in strategies. table.customResizePolicyProperty
  // .set(None) restores columnResizePolicy; there is no dedicated clearing setter here, matching
  // rowFactory's own convention below.
  def customResizePolicy[S](using table: TableView[S]): Option[CustomColumnResizePolicy] =
    table.customResizePolicyProperty.get
  def customResizePolicy_=[S](using table: TableView[S])(policy: CustomColumnResizePolicy): Unit =
    table.customResizePolicyProperty.set(Option(policy))
  private[control] val overscanRows          = 6
  private[control] val lazyLoadThresholdRows = 3
  private val defaultLimit                   = 50

  def tableView[S](
      source: ListDataSource[S]
  )(
      body: TableView[S] ?=> Unit
  )(using AbstractComponent): TableView[S] =
    DslLayer.child(new TableView[S](source, body)) {}

  /** A list of Scala EE Property as the items, as 1.1.7 took its `ListProperty`. */
  def tableView[S](
      items: ReadOnlyListProperty[S]
  )(
      body: TableView[S] ?=> Unit
  )(using AbstractComponent): TableView[S] =
    tableView(ListDataSource.of(items))(body)

  def items[S](using table: TableView[S]): ListDataSource[S] = table.items

  def selectionModel[S](using table: TableView[S]): TableSelectionModel[S] =
    table.selectionModel
  def selectionModel_=[S](model: TableSelectionModel[S])(using table: TableView[S]): Unit =
    table.selectionModel = model

  def focusModel[S](using table: TableView[S]): TableFocusModel[S]                = table.focusModel
  def focusModel_=[S](model: TableFocusModel[S])(using table: TableView[S]): Unit =
    table.focusModel = model

  def selectionMode(using table: TableView[?]): TableSelectionMode =
    table.selectionModel.selectionMode
  def selectionMode_=(mode: TableSelectionMode)(using table: TableView[?]): Unit =
    table.selectionModel.selectionMode = mode

  def cellSelectionEnabled(using table: TableView[?]): Boolean =
    table.selectionModel.cellSelectionEnabled
  def cellSelectionEnabled_=(enabled: Boolean)(using table: TableView[?]): Unit =
    table.selectionModel.cellSelectionEnabled = enabled

  def rowFactory[S](using table: TableView[S]): Option[TableView[S] => TableRow[S]] =
    table.rowFactoryProperty.get
  def rowFactory_=[S](using table: TableView[S])(factory: TableView[S] => TableRow[S]): Unit =
    table.rowFactoryProperty.set(Option(factory))

  def rowKey[S](using table: TableView[S]): Option[S => Any]      = table.rowKeyProperty.get
  def rowKey_=[S](using table: TableView[S])(key: S => Any): Unit =
    table.rowKeyProperty.set(Option(key))

  def rowDisabled[S](using table: TableView[S]): Option[S => Boolean] =
    table.rowDisabledProperty.get
  def rowDisabled_=[S](using table: TableView[S])(predicate: S => Boolean): Unit =
    table.rowDisabledProperty.set(Option(predicate))

  def rowHeight(using table: TableView[?]): Double                = table.rowHeightProperty.get
  def rowHeight_=(value: Double)(using table: TableView[?]): Unit =
    table.rowHeightProperty.set(value)

  def variableRowHeight(using table: TableView[?]): Boolean =
    table.variableRowHeightProperty.get
  def variableRowHeight_=(value: Boolean)(using table: TableView[?]): Unit =
    table.variableRowHeightProperty.set(value)
  def variableRowHeight_=(value: ReadOnlyProperty[Boolean])(using table: TableView[?]): Unit =
    table.own(value.observe(table.variableRowHeightProperty.set))

  def fixedCellSize(using table: TableView[?]): Double                = table.rowHeightProperty.get
  def fixedCellSize_=(value: Double)(using table: TableView[?]): Unit =
    table.rowHeightProperty.set(value)

  def direction(using table: TableView[?]): TableDirection = table.directionProperty.get
  def direction_=(value: TableDirection)(using table: TableView[?]): Unit =
    table.directionProperty.set(value)
  def direction_=(value: ReadOnlyProperty[TableDirection])(using table: TableView[?]): Unit =
    table.own(value.observe(table.directionProperty.set))

  def showHeader(using table: TableView[?]): Boolean                = table.showHeaderProperty.get
  def showHeader_=(value: Boolean)(using table: TableView[?]): Unit =
    table.showHeaderProperty.set(value)

  def showFooter(using table: TableView[?]): Boolean                = table.showFooterProperty.get
  def showFooter_=(value: Boolean)(using table: TableView[?]): Unit =
    table.showFooterProperty.set(value)

  def tablePrefWidth(using table: TableView[?]): Option[Double]        = table.prefWidthProperty.get
  def tablePrefWidth_=(value: Double)(using table: TableView[?]): Unit =
    table.prefWidthProperty.set(Some(value))
  def tablePrefWidth_=(value: ReadOnlyProperty[Double])(using table: TableView[?]): Unit =
    table.own(value.observe(width => table.prefWidthProperty.set(Some(width))))

  def fixedHeight(using table: TableView[?]): Option[Double]        = table.fixedHeightProperty.get
  def fixedHeight_=(value: Double)(using table: TableView[?]): Unit =
    table.fixedHeightProperty.set(Some(value))
  def fixedHeight_=(value: ReadOnlyProperty[Double])(using table: TableView[?]): Unit =
    table.own(value.observe(height => table.fixedHeightProperty.set(Some(height))))

  def paging(using table: TableView[?]): Boolean =
    table.displayModeProperty.get == CollectionDisplayMode.Paging
  def paging_=(value: Boolean)(using table: TableView[?]): Unit =
    table.configureDisplayMode(
      if (value) CollectionDisplayMode.Paging else CollectionDisplayMode.Scrolling
    )

  def scrolling(using table: TableView[?]): Boolean                = !paging
  def scrolling_=(value: Boolean)(using table: TableView[?]): Unit = paging_=(!value)

  def pageSize(using table: TableView[?]): Int                = table.pageSizeProperty.get
  def pageSize_=(value: Int)(using table: TableView[?]): Unit =
    table.pageSizeProperty.set(math.max(1, value))

  def headerRows(using table: TableView[?]): Int                = table.headerRowsProperty.get
  def headerRows_=(value: Int)(using table: TableView[?]): Unit =
    table.headerRowsProperty.set(math.max(0, value))

  def crawlable(using table: TableView[?]): Boolean                = table.crawlableProperty.get
  def crawlable_=(value: Boolean)(using table: TableView[?]): Unit =
    table.crawlableProperty.set(value)

  def crawlId(using table: TableView[?]): Option[String]        = table.crawlIdProperty.get
  def crawlId_=(value: String)(using table: TableView[?]): Unit =
    table.crawlIdProperty.set(Option(value))

  def selectedIndex(using table: TableView[?]): Int                = table.selectedIndexProperty.get
  def selectedIndex_=(value: Int)(using table: TableView[?]): Unit = table.select(value)

  def selectedItem[S](using table: TableView[S]): S | Null = table.selectedItemProperty.get

  def header[S](body: AbstractComponent ?=> Unit)(using table: TableView[S]): Unit =
    table.setContentHeader(body)

  def placeholder[S](body: AbstractComponent ?=> Unit)(using table: TableView[S]): Unit =
    table.setPlaceholder(body)

  def onRowDoubleClick[S](handler: S => Unit)(using table: TableView[S]): Unit =
    table.setRowDoubleClickHandler(handler)

  def onScrollTo[S](handler: Int => Unit)(using table: TableView[S]): Unit =
    table.onScrollToProperty.set(Option(handler))

  def onScrollToColumn[S](handler: TableColumn[S, ?] => Unit)(using table: TableView[S]): Unit =
    table.onScrollToColumnProperty.set(Option(handler))

  def columns[S](using table: TableView[S]): TableColumns[S] = table.columns
}
