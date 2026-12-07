package com.anjunar.scalaee.ui.control.data

import com.anjunar.scalaee.property.{ListStep, ReadOnlyListProperty, Subscription}

/** Read-only, observable data source for indexed controls.
  *
  * A local list and a remote, sparsely loaded list expose the same contract to TableView, DataGrid and
  * VirtualListView without sharing a mutable implementation. `itemAt` returns `None` for a position that exists but has
  * not been loaded yet.
  *
  * 1.1.7 kept it beside its properties, and its `ListProperty` was one. It is a contract of the controls (Property's
  * architecture 2.2: it stays in the UI); a list of Scala EE Property becomes one through [[ListDataSource.of]].
  */
trait ListDataSource[V] {

  /** Number of positions represented by this source, including unloaded ones. */
  def totalLength: Int

  /** Loaded value at `index`, or `None` when the position is absent/unloaded. */
  def itemAt(index: Int): Option[V]

  /** Structural and value changes relevant to indexed consumers. */
  def observeChanges(listener: ListDataSource.Change[V] => Unit): Subscription
}

object ListDataSource {

  sealed trait Change[V] {
    def source: ListDataSource[V]
  }

  final case class Reset[V](source: ListDataSource[V])                                        extends Change[V]
  final case class Add[V](element: V, source: ListDataSource[V])                              extends Change[V]
  final case class Insert[V](index: Int, element: V, source: ListDataSource[V])               extends Change[V]
  final case class InsertAll[V](index: Int, elements: Seq[V], source: ListDataSource[V])      extends Change[V]
  final case class RemoveAt[V](index: Int, element: V, source: ListDataSource[V])             extends Change[V]
  final case class RemoveRange[V](index: Int, elements: Seq[V], source: ListDataSource[V])    extends Change[V]
  final case class UpdateAt[V](index: Int, oldElement: V, newElement: V, source: ListDataSource[V])
      extends Change[V]
  final case class Patch[V](from: Int, removed: Seq[V], inserted: Seq[V], source: ListDataSource[V])
      extends Change[V]
  final case class Clear[V](removed: Seq[V], source: ListDataSource[V]) extends Change[V]

  /** A list of Scala EE Property as a data source. */
  def of[V](list: ReadOnlyListProperty[V]): ListDataSource[V] = new LocalListDataSource(list)

  private[ui] def retarget[V](change: Change[V], source: ListDataSource[V]): Change[V] =
    change match {
      case Reset(_)                                   => Reset(source)
      case Add(element, _)                            => Add(element, source)
      case Insert(index, element, _)                  => Insert(index, element, source)
      case InsertAll(index, elements, _)              => InsertAll(index, elements, source)
      case RemoveAt(index, element, _)                => RemoveAt(index, element, source)
      case RemoveRange(index, elements, _)            => RemoveRange(index, elements, source)
      case UpdateAt(index, oldElement, newElement, _) => UpdateAt(index, oldElement, newElement, source)
      case Patch(from, removed, inserted, _)          => Patch(from, removed, inserted, source)
      case Clear(removed, _)                          => Clear(removed, source)
    }

  /** The change of 1.1.7's list that a step stands for. 1.x reported each mutation at once; a change of Property may
    * hold several steps, delivered after the write, when the list is already in its final state. A consumer that reads
    * `itemAt` in its listener then sees that state, so a change of several steps is reported as one `Reset`, as 1.x
    * reported `setAll`. A move or a permutation, which 1.x had no change for, is a `Reset` as well.
    *
    * A replacement of more than one element comes only from `setAll`, whose difference may replace a range whose
    * elements stay in the list at other places (a swap is one such range). 1.x reported `setAll` as a `Reset`, after
    * which the selection, focus and edit models find their rows again by identity; a `Patch` would drop a row that
    * merely moved. It is a `Reset` here too. `Patch` stays for sources of their own that know a range was replaced.
    */
  private[data] def changesOf[V](steps: IndexedSeq[ListStep[V]], size: Int, source: ListDataSource[V]): Change[V] =
    if (steps.length != 1) Reset(source)
    else
      steps.head match {
        case ListStep.Inserted(index, elements) if elements.length == 1 =>
          if (index == size - 1) Add(elements.head, source) else Insert(index, elements.head, source)
        case ListStep.Inserted(index, elements)                         => InsertAll(index, elements, source)
        case ListStep.Removed(0, elements) if elements.length > 0 && size == 0 => Clear(elements, source)
        case ListStep.Removed(index, elements) if elements.length == 1  => RemoveAt(index, elements.head, source)
        case ListStep.Removed(index, elements)                          => RemoveRange(index, elements, source)
        case ListStep.Replaced(index, before, after) if before.length == 1 && after.length == 1 =>
          UpdateAt(index, before.head, after.head, source)
        case ListStep.Replaced(_, _, _) => Reset(source)
        case ListStep.Moved(_, _) | ListStep.Permuted(_, _) => Reset(source)
      }
}

/** A list of Scala EE Property as an indexed data source (1.1.7's `ListProperty` was one itself). */
final class LocalListDataSource[V](val list: ReadOnlyListProperty[V]) extends ListDataSource[V] {

  def totalLength: Int = list.size

  def itemAt(index: Int): Option[V] =
    if (index >= 0 && index < list.size) Some(list(index)) else None

  def observeChanges(listener: ListDataSource.Change[V] => Unit): Subscription =
    list.onChange(change => listener(ListDataSource.changesOf(change.steps, list.size, this)))
}
