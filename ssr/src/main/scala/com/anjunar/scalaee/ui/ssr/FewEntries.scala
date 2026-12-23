package com.anjunar.scalaee.ui.ssr

import scala.collection.mutable

/** A map for the few attributes, styles or listeners of one element, in the order they came in. Most elements have none or
  * two of each, and a page has thousands of elements: an empty one is one object, and a search compares some names.
  */
private[ssr] final class FewEntries[V] extends mutable.AbstractMap[String, V] {
  // A name, then its value.
  private var entries: Array[Any] = FewEntries.Nothing
  private var count               = 0

  private def indexOf(name: String): Int = {
    var index = 0
    while (index < count) {
      if (entries(2 * index) == name) return index
      index += 1
    }
    -1
  }

  def get(name: String): Option[V] = {
    val index = indexOf(name)
    if (index < 0) Option.empty else Some(entries(2 * index + 1).asInstanceOf[V])
  }

  override def contains(name: String): Boolean = indexOf(name) >= 0

  def addOne(entry: (String, V)): this.type = {
    update(entry._1, entry._2)
    this
  }

  override def update(name: String, value: V): Unit = {
    val index = indexOf(name)
    if (index >= 0) entries(2 * index + 1) = value
    else {
      if (2 * count == entries.length) {
        val larger = new Array[Any](math.max(4, 2 * entries.length))
        System.arraycopy(entries, 0, larger, 0, entries.length)
        entries = larger
      }
      entries(2 * count) = name
      entries(2 * count + 1) = value
      count += 1
    }
  }

  def subtractOne(name: String): this.type = {
    val index = indexOf(name)
    if (index >= 0) {
      System.arraycopy(entries, 2 * index + 2, entries, 2 * index, 2 * (count - index - 1))
      count -= 1
      entries(2 * count) = null
      entries(2 * count + 1) = null
    }
    this
  }

  def iterator: Iterator[(String, V)] =
    Iterator.tabulate(count)(index => entries(2 * index).asInstanceOf[String] -> entries(2 * index + 1).asInstanceOf[V])

  override def knownSize: Int   = count
  override def isEmpty: Boolean = count == 0
}

private[ssr] object FewEntries {
  val Nothing = new Array[Any](0)
}
