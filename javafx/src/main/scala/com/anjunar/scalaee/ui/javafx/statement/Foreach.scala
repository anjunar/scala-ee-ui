package com.anjunar.scalaee.ui.javafx.statement

import com.anjunar.scalaee.property.{ReadOnlyListProperty, ReadOnlyMapProperty, ReadOnlyProperty, ReadOnlySetProperty}
import com.anjunar.scalaee.ui.component.{AbstractComponent, AbstractCustomComponent, Runtime}
import com.anjunar.scalaee.ui.statement as core
import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.ui.javafx.fx.ownFx
import javafx.beans.value.ObservableValue
import javafx.collections.{FXCollections, ListChangeListener, ObservableList}

import scala.collection.mutable

final class Foreach[V] private (
    items: ObservableList[V],
    build: (V, Int) => AbstractComponent ?=> Unit,
    reindexOnStructuralChange: Boolean
) extends AbstractCustomComponent {

  private final class ForeachItem(value: V, index: Int) extends AbstractCustomComponent {
    override def compose(): Unit = build(value, index)(using this)
  }

  private val mounted = mutable.ArrayBuffer.empty[ForeachItem]

  override def compose(): Unit = {
    resetAll()
    val listener: ListChangeListener[V] = (change: ListChangeListener.Change[? <: V]) => {
      if (!isDisposed) handleChange(change)
    }
    items.addListener(listener)
    this.ownFx(() => items.removeListener(listener))
  }

  private def handleChange(change: ListChangeListener.Change[? <: V]): Unit =
    while (change.next()) {
      if (change.wasPermutated()) {
        val from = change.getFrom
        val to   = change.getTo
        if (reindexOnStructuralChange) {
          rebuildFrom(from)
        } else if (to > from && to <= mounted.length) {
          val desired = mounted.toArray[AbstractComponent]
          var oldIdx  = from
          while (oldIdx < to) {
            val newIdx = change.getPermutation(oldIdx)
            desired(newIdx) = mounted(oldIdx)
            oldIdx += 1
          }
          Runtime.reorderChildren(this, desired.toIndexedSeq)
          val updated = desired.map(_.asInstanceOf[ForeachItem])
          mounted.clear()
          mounted ++= updated
        } else {
          resetAll()
        }
      } else if (change.wasUpdated()) {
        val from = change.getFrom
        val to   = math.min(change.getTo, items.size())
        var idx  = from
        while (idx < to) {
          replaceAt(idx, items.get(idx))
          idx += 1
        }
      } else {
        val from = change.getFrom
        if (reindexOnStructuralChange) {
          rebuildFrom(from)
        } else {
          if (change.wasRemoved()) {
            unmountRange(from, change.getRemovedSize)
          }
          if (change.wasAdded()) {
            val to  = math.min(change.getTo, items.size())
            var idx = from
            while (idx < to) {
              mountAt(idx, items.get(idx))
              idx += 1
            }
          }
        }
      }
    }

  private def resetAll(): Unit = {
    clearMounted()
    var i = 0
    val n = items.size()
    while (i < n) {
      mountAt(i, items.get(i))
      i += 1
    }
  }

  private def rebuildFrom(index: Int): Unit = {
    val from  = index.max(0).min(mounted.length)
    val count = mounted.length - from
    unmountRange(from, count)

    var i = from
    val n = items.size()
    while (i < n) {
      mountAt(i, items.get(i))
      i += 1
    }
  }

  private def replaceAt(index: Int, value: V): Unit =
    if (index >= 0 && index < mounted.length) {
      // Unmount previous BEFORE mounting replacement (§3.5 Single-Slot invariant).
      unmountAt(index)
      mountAt(index, value)
    } else {
      resetAll()
    }

  private def mountAt(index: Int, value: V): Unit = {
    val safeIndex = index.max(0).min(mounted.length)
    val item      = new ForeachItem(value, safeIndex)
    Runtime.mount(item, this, safeIndex)
    mounted.insert(safeIndex, item)
  }

  private def unmountAt(index: Int): Unit =
    if (index >= 0 && index < mounted.length) {
      val item = mounted(index)
      Runtime.unmount(item)
      mounted.remove(index)
    } else {
      resetAll()
    }

  private def unmountRange(index: Int, count: Int): Unit = {
    val safeIndex = index.max(0).min(mounted.length)
    val safeCount = count.max(0).min(mounted.length - safeIndex)
    var k         = 0
    while (k < safeCount) {
      unmountAt(safeIndex)
      k += 1
    }
  }

  private def clearMounted(): Unit = {
    var i = mounted.length - 1
    while (i >= 0) {
      Runtime.unmount(mounted(i))
      i -= 1
    }
    mounted.clear()
  }
}

/** scala-jfx's `foreach` over JavaFX's lists and observable values, beside the core's over Property's holders (13.2).
  * A JavaFX tree imports these alone: the holders' forms forward to the core's statements (6.7), so that one import
  * takes both kinds of source.
  */
object Foreach {

  def foreach[V](items: ReadOnlyListProperty[V])(body: V => AbstractComponent ?=> Unit)(using
      parent: AbstractComponent
  ): core.Foreach[V] =
    core.foreach(items)(body)

  def foreach[V, K](items: ReadOnlyProperty[Seq[V]], key: V => K)(body: ReadOnlyProperty[V] => AbstractComponent ?=> Unit)(using
      parent: AbstractComponent
  ): core.KeyedChildren[V, K] =
    core.foreach(items, key)(body)

  def foreach[V](items: ReadOnlySetProperty[V])(body: V => AbstractComponent ?=> Unit)(using
      parent: AbstractComponent
  ): core.KeyedChildren[V, V] =
    core.foreach(items)(body)

  def foreach[K, V](entries: ReadOnlyMapProperty[K, V])(body: (K, ReadOnlyProperty[V]) => AbstractComponent ?=> Unit)(using
      parent: AbstractComponent
  ): core.KeyedChildren[(K, V), K] =
    core.foreach(entries)(body)

  def foreachIndexed[V](items: ReadOnlyListProperty[V])(body: (V, ReadOnlyProperty[Int]) => AbstractComponent ?=> Unit)(using
      parent: AbstractComponent
  ): core.Foreach[V] =
    core.foreachIndexed(items)(body)

  def foreach[V](items: ObservableList[V])(
      body: V => AbstractComponent ?=> Unit
  )(using parent: AbstractComponent): Foreach[V] =
    DslLayer.child(new Foreach(items, (v, _) => body(v), reindexOnStructuralChange = false)) {}

  def foreach[V](items: ObservableValue[? <: Seq[V]])(
      body: V => AbstractComponent ?=> Unit
  )(using parent: AbstractComponent): Foreach[V] = {
    val backing = FXCollections.observableArrayList[V]()
    val mounted = DslLayer.child(
      new Foreach(backing, (v, _) => body(v), reindexOnStructuralChange = false)
    ) {}
    mounted.ownFx {
      items.subscribe { seq =>
        backing.clear()
        if (seq != null) seq.foreach(backing.add)
      }
    }
    mounted
  }

  def foreach[V](items: Seq[V])(
      body: V => AbstractComponent ?=> Unit
  )(using parent: AbstractComponent): Foreach[V] = {
    val list = FXCollections.observableArrayList[V]()
    items.foreach(list.add)
    foreach(list)(body)
  }

  def foreachIndexed[V](items: ObservableList[V])(
      body: (V, Int) => AbstractComponent ?=> Unit
  )(using parent: AbstractComponent): Foreach[V] =
    DslLayer.child(new Foreach(items, body, reindexOnStructuralChange = true)) {}

  def foreachIndexed[V](items: ObservableValue[? <: Seq[V]])(
      body: (V, Int) => AbstractComponent ?=> Unit
  )(using parent: AbstractComponent): Foreach[V] = {
    val backing = FXCollections.observableArrayList[V]()
    val mounted = DslLayer.child(
      new Foreach(backing, body, reindexOnStructuralChange = true)
    ) {}
    mounted.ownFx {
      items.subscribe { seq =>
        backing.clear()
        if (seq != null) seq.foreach(backing.add)
      }
    }
    mounted
  }

  def foreachIndexed[V](items: Seq[V])(
      body: (V, Int) => AbstractComponent ?=> Unit
  )(using parent: AbstractComponent): Foreach[V] = {
    val list = FXCollections.observableArrayList[V]()
    items.foreach(list.add)
    foreachIndexed(list)(body)
  }
}
