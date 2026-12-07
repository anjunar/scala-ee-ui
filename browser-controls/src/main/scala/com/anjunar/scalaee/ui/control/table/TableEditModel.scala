package com.anjunar.scalaee.ui.control.table

import com.anjunar.scalaee.ui.control.data.ListDataSource
import com.anjunar.scalaee.property.{Equality, Property, ReadOnlyProperty}

/** One table-owned edit session. It coordinates state and write-back, but deliberately does not
  * prescribe an editor component or keyboard policy.
  */
final class TableEditModel[S] private[table] (val tableView: TableView[S]) {

  private final class Session[T](
      var row: Int,
      val rowValue: S,
      val column: TableColumn[S, T],
      val observable: ReadOnlyProperty[T],
      val oldValue: T,
      var draftValue: T
  )

  private var session: Session[?] | Null = null
  private val editingCellState           = Property[TablePosition[S] | Null](null)
  private val editingItemState           = Property[S | Null](null)
  // Every draft is published, also an equal one (1.x wrote both with setAlways).
  private val originalValueState         = Property[Any | Null](null, Equality.never)
  private val editingValueState          = Property[Any | Null](null, Equality.never)
  private val editingState               = Property(false)

  val editingCellProperty: ReadOnlyProperty[TablePosition[S] | Null] = editingCellState
  val editingItemProperty: ReadOnlyProperty[S | Null]                = editingItemState
  val originalValueProperty: ReadOnlyProperty[Any | Null]            = originalValueState
  val editingValueProperty: ReadOnlyProperty[Any | Null]             = editingValueState
  val isEditingProperty: ReadOnlyProperty[Boolean]                   = editingState

  def isEditing: Boolean = session != null

  def edit[T](row: Int, column: TableColumn[S, T]): Boolean = {
    if (!tableView.canStartEdit(row, column)) return false
    session match {
      case current: Session[?] if current.row == row && (current.column eq column) => return true
      case _                                                                       => ()
    }

    cancelInternal(TableEditCancelReason.Replaced)
    if (session != null || !tableView.canStartEdit(row, column)) return false
    val rowValue   = tableView.items.itemAt(row).get
    val observable = column.observableValue(rowValue, row)
    if (observable == null) return false
    val oldValue = observable.get

    val next = new Session(row, rowValue, column, observable, oldValue, oldValue)
    session = next
    publish(next)
    column.onEditStartProperty.get.foreach(
      _(TableEditStartEvent(tableView, column, position(next), rowValue, oldValue))
    )
    true
  }

  def updateEdit(value: Any | Null): Boolean = session match {
    case current: Session[?] if !tableView.isDisposed =>
      updateDraft(current, value)
      true
    case _ => false
  }

  def commitEdit(): Boolean = session match {
    case current: Session[?] if !tableView.isDisposed => commit(current)
    case _                                            => false
  }

  def commitEdit(value: Any | Null): Boolean = session match {
    case current: Session[?] if !tableView.isDisposed =>
      updateDraft(current, value)
      commit(current)
    case _ => false
  }

  def cancelEdit(): Boolean =
    if (tableView.isDisposed) false else cancelInternal(TableEditCancelReason.Explicit)

  private def updateDraft[T](current: Session[T], value: Any | Null): Unit = {
    current.draftValue = value.asInstanceOf[T]
    editingValueState.set(value)
  }

  private def commit[T](current: Session[T]): Boolean = {
    val handler  = current.column.editCommitHandlerProperty.get
    val writable = Option(current.observable).collect { case property: Property[?] =>
      property.asInstanceOf[Property[T]]
    }
    if (handler.isEmpty && writable.isEmpty) return false

    val event = TableEditCommitEvent(
      tableView,
      current.column,
      position(current),
      current.rowValue,
      current.oldValue,
      current.draftValue
    )
    clearState()
    handler match {
      case Some(commitHandler) => commitHandler(event)
      case None                => writable.get.set(current.draftValue)
    }
    current.column.onEditCommitProperty.get.foreach(_(event))
    true
  }

  private def cancelInternal(reason: TableEditCancelReason): Boolean = session match {
    case current: Session[?] => cancel(current, reason)
    case null                => false
  }

  private def cancel[T](current: Session[T], reason: TableEditCancelReason): Boolean = {
    val event = TableEditCancelEvent(
      tableView,
      current.column,
      position(current),
      current.rowValue,
      current.oldValue,
      current.draftValue,
      reason
    )
    clearState()
    current.column.onEditCancelProperty.get.foreach(_(event))
    true
  }

  private def position[T](current: Session[T]): TablePosition[S] =
    TablePosition(tableView, current.row, current.column)

  private def publish[T](current: Session[T]): Unit = {
    editingCellState.set(position(current))
    editingItemState.set(current.rowValue)
    originalValueState.set(current.oldValue.asInstanceOf[Any | Null])
    editingValueState.set(current.draftValue.asInstanceOf[Any | Null])
    editingState.set(true)
  }

  private def clearState(): Unit = {
    session = null
    editingCellState.set(null)
    editingItemState.set(null)
    originalValueState.set(null)
    editingValueState.set(null)
    editingState.set(false)
  }

  private[table] def reconcile(change: ListDataSource.Change[S]): Unit = session match {
    case current: Session[?] =>
      change match {
        case ListDataSource.Reset(_)            => cancelInternal(TableEditCancelReason.SourceReset)
        case ListDataSource.Add(_, _)           => ()
        case ListDataSource.Insert(index, _, _) => rebase(current, index, 0, 1)
        case ListDataSource.InsertAll(index, elements, _) =>
          rebase(current, index, 0, elements.length)
        case ListDataSource.RemoveAt(index, _, _)           => rebase(current, index, 1, 0)
        case ListDataSource.RemoveRange(index, elements, _) =>
          rebase(current, index, elements.length, 0)
        case ListDataSource.UpdateAt(index, _, _, _) if index == current.row =>
          cancelInternal(TableEditCancelReason.RowReplaced)
        case ListDataSource.UpdateAt(_, _, _, _)              => ()
        case ListDataSource.Patch(from, removed, inserted, _) =>
          rebase(current, from, removed.length, inserted.length)
        case ListDataSource.Clear(_, _) => cancelInternal(TableEditCancelReason.RowRemoved)
      }
    case null => ()
  }

  private def rebase(
      current: Session[?],
      from: Int,
      removed: Int,
      inserted: Int
  ): Unit = {
    if (current.row >= from && current.row < from + removed)
      cancelInternal(
        if (inserted > 0) TableEditCancelReason.RowReplaced else TableEditCancelReason.RowRemoved
      )
    else if (current.row >= from + removed && (removed != inserted || inserted > 0)) {
      current.row += inserted - removed
      editingCellState.set(position(current))
    }
  }

  private[table] def reconcileColumns(visible: Vector[TableColumn[S, ?]]): Unit = session match {
    case current: Session[?] if !visible.exists(_ eq current.column) =>
      cancelInternal(TableEditCancelReason.ColumnUnavailable)
    case current: Session[?] if !tableView.isColumnEditable(current.column) =>
      cancelInternal(TableEditCancelReason.ColumnDisabled)
    case _ => ()
  }

  private[table] def reconcileRangeLoaded(from: Int, untilExclusive: Int): Unit = session match {
    case current: Session[?] if current.row >= from && current.row < untilExclusive =>
      val sameRow = tableView.items
        .itemAt(current.row)
        .exists(value => value.asInstanceOf[AnyRef] eq current.rowValue.asInstanceOf[AnyRef])
      if (!sameRow) cancelInternal(TableEditCancelReason.RowReplaced)
    case _ => ()
  }

  private[table] def tableEditableChanged(): Unit =
    if (!tableView.editableProperty.get) cancelInternal(TableEditCancelReason.TableDisabled)

  private[table] def cellEditableChanged(cell: TableCell[S, ?]): Unit = session match {
    case current: Session[?]
        if !cell.editableProperty.get && current.row == cell.indexProperty.get &&
          (current.column eq cell.tableColumn) =>
      cancelInternal(TableEditCancelReason.CellUnavailable)
    case _ => ()
  }

  /** A cell that goes away ends the edit only when it is the edited cell: at the session's row and column, showing the
    * session's row value. A write to the source rebases the session first ([[reconcile]]) and then gives the slots of
    * the window their new items. 1.x did both within the write and ignored the cells it disposed meanwhile (an item
    * refresh depth). Property delivers the window's change after the write (ADR-P03), when that depth is over again,
    * so a slot that now shows another item is told apart by its item: after an insertion above the edited row, the
    * slot at the session's new row disposes the cell of the item that was there before.
    */
  private[table] def cellDisposed(cell: TableCell[S, ?]): Unit = session match {
    case current: Session[?]
        if current.row == cell.indexProperty.get && (current.column eq cell.tableColumn) &&
          Option(cell.tableRow).exists(row =>
            row.itemProperty.get.asInstanceOf[AnyRef] eq current.rowValue.asInstanceOf[AnyRef]
          ) =>
      cancelInternal(
        if (tableView.isDisposed) TableEditCancelReason.Disposed
        else TableEditCancelReason.CellUnavailable
      )
    case _ => ()
  }

  private[table] def dispose(): Unit = {
    cancelInternal(TableEditCancelReason.Disposed)
    clearState()
  }
}
