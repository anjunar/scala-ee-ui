package com.anjunar.scalaee.ui.control.table

import com.anjunar.scalaee.property.{ListChange, ListProperty, Property, ReadOnlyListProperty, Subscription}

/** The columns of a table or the children of a column group: a list that is validated before it is written, so that
  * observers never see an invalid column tree.
  *
  * 1.1.7's `TableColumnList` and `TableColumnChildren` extended its `ListProperty` and checked each mutation in an
  * override. Scala EE Property's list is final, so the list is held here and written only after the check; reads go
  * to the list as it stands, and [[property]] is the list for observers and statements. A column group's children also
  * keep their parent: `adopt` sets it in the same batch as the write, so an observer of either sees both.
  */
final class TableColumns[S] private[table] (
    validate: Seq[TableColumn[S, ?]] => Unit,
    adopt: (Vector[TableColumn[S, ?]], Vector[TableColumn[S, ?]]) => Unit = TableColumns.noAdoption[S]
) extends collection.IndexedSeq[TableColumn[S, ?]] {

  private val list = ListProperty[TableColumn[S, ?]]()

  /** The list for observers and statements. */
  def property: ReadOnlyListProperty[TableColumn[S, ?]] = list

  def apply(index: Int): TableColumn[S, ?] = list(index)
  def length: Int                          = list.size

  override def iterator: Iterator[TableColumn[S, ?]] = list.snapshot.iterator
  override def toVector: Vector[TableColumn[S, ?]]   = list.snapshot

  def onChange(listener: ListChange[TableColumn[S, ?]] => Unit): Subscription = list.onChange(listener)

  def add(column: TableColumn[S, ?]): Unit =
    write(toVector :+ column)(list.add(column))

  def addAll(columns: IterableOnce[TableColumn[S, ?]]): Unit = {
    val added = columns.iterator.toVector
    write(toVector ++ added)(list.addAll(added))
  }

  def insert(index: Int, column: TableColumn[S, ?]): Unit =
    write(toVector.patch(index, Seq(column), 0))(list.insert(index, column))

  def insertAll(index: Int, columns: IterableOnce[TableColumn[S, ?]]): Unit = {
    val inserted = columns.iterator.toVector
    write(toVector.patch(index, inserted, 0))(list.insertAll(index, inserted))
  }

  def update(index: Int, column: TableColumn[S, ?]): Unit =
    write(toVector.updated(index, column))(list.update(index, column))

  def removeAt(index: Int): TableColumn[S, ?] = {
    val removed = list(index)
    write(toVector.patch(index, Nil, 1))(list.removeAt(index))
    removed
  }

  def removeRange(from: Int, until: Int): Unit =
    write(toVector.patch(from, Nil, until - from))(list.removeRange(from, until))

  def remove(column: TableColumn[S, ?]): Boolean = {
    val index = list.indexOf(column)
    if (index < 0) false
    else {
      removeAt(index)
      true
    }
  }

  def move(from: Int, to: Int): Unit = {
    val current = toVector
    val moved   = current(from)
    write(current.patch(from, Nil, 1).patch(to, Seq(moved), 0))(list.move(from, to))
  }

  def clear(): Unit =
    write(Vector.empty)(list.clear())

  def setAll(columns: IterableOnce[TableColumn[S, ?]]): Unit = {
    val replacement = columns.iterator.toVector
    write(replacement)(list.setAll(replacement))
  }

  /** Replaces `replaced` columns at `from` with `patch` in one write, as 1.x's buffer did. Not `patch`, which the
    * sequence already has for a patched copy.
    */
  def patchInPlace(from: Int, patch: IterableOnce[TableColumn[S, ?]], replaced: Int): Unit = {
    val inserted = patch.iterator.toVector
    write(toVector.patch(from, inserted, replaced)) {
      list.removeRange(from, from + replaced)
      list.insertAll(from, inserted)
    }
  }

  private def write(candidate: Vector[TableColumn[S, ?]])(mutation: => Unit): Unit = {
    validate(candidate)
    val previous = toVector
    Property.batch {
      mutation
      adopt(previous, toVector)
    }
  }

  // A live list, not a value: equal by identity, as 1.x's list was.
  override def equals(other: Any): Boolean = this eq other.asInstanceOf[AnyRef]
  override def hashCode(): Int             = System.identityHashCode(this)
  override def toString: String            = s"TableColumns(${toVector.mkString(", ")})"
  override protected def className: String = "TableColumns"
}

object TableColumns {
  private def noAdoption[S]: (Vector[TableColumn[S, ?]], Vector[TableColumn[S, ?]]) => Unit = (_, _) => ()

  /** A table's root columns (1.x's `TableColumnList`). */
  private[table] def of[S](table: TableView[S]): TableColumns[S] =
    new TableColumns[S](candidate => {
      require(!table.isDisposed, "Cannot change the columns of a disposed TableView")
      table.checkColumnMutation()
      table.validateRootColumns(candidate)
    })

  /** A column group's children, which keep their parent (1.x's `TableColumnChildren`). */
  private[table] def childrenOf[S](parent: TableColumn[S, ?]): TableColumns[S] =
    new TableColumns[S](
      candidate =>
        Option(parent.tableViewProperty.get) match {
          case Some(table) => table.validateColumnChildren(parent, candidate)
          case None        => TableColumnTree.validate(Seq(parent), null, Some(parent -> candidate))
        },
      (previous, current) => {
        previous.filterNot(current.contains).foreach(_.setParentColumn(parent, null))
        current.foreach(_.setParentColumn(null, parent))
      }
    )
}
