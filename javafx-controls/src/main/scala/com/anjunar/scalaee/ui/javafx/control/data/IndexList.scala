package com.anjunar.scalaee.ui.javafx.control.data

import javafx.collections.ObservableListBase

/** Read-only observable list of the numbers `0 until size`. A `tableView` or `listView` over it
  * renders only the visible rows, so a cell can read its row on demand – the lines of a huge file,
  * the rows of a hex dump – without the data ever living in the list.
  */
final class IndexList(initialSize: Int = 0) extends ObservableListBase[Integer] {
  require(initialSize >= 0, "size must not be negative")
  private var count = initialSize

  override def get(index: Int): Integer = {
    if (index < 0 || index >= count) throw new IndexOutOfBoundsException(s"$index of $count")
    Integer.valueOf(index)
  }

  override def size(): Int = count

  /** Grows or shrinks the list; observers see one add or remove change. */
  def resize(next: Int): Unit = {
    require(next >= 0, "size must not be negative")
    if (next != count) {
      val previous = count
      beginChange()
      try {
        count = next
        if (next > previous) nextAdd(previous, next)
        else
          nextRemove(
            next,
            new java.util.AbstractList[Integer] {
              override def get(index: Int): Integer = Integer.valueOf(next + index)
              override def size(): Int              = previous - next
            }
          )
      } finally endChange()
    }
  }

  /** Tells observers that every row changed (e.g. after the content behind the rows was replaced). */
  def invalidateAll(): Unit = {
    val n = count
    resize(0)
    resize(n)
  }
}
