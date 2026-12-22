package com.anjunar.scalaee.ui.statement

import com.anjunar.scalaee.property.{
  computed,
  ListChange,
  ListStep,
  Property,
  ReadOnlyListProperty,
  ReadOnlyMapProperty,
  ReadOnlyProperty,
  ReadOnlySetProperty
}
import com.anjunar.scalaee.ui.component.{AbstractComponent, AbstractCustomComponent, Runtime}
import com.anjunar.scalaee.ui.dsl.DslLayer

import scala.collection.mutable

// Control flow (6.7, ADR-UI08): virtual components over the kernel, written once for every backend. Every construct
// tears the old content down before it builds the new (JFX 3.5). A block is stored as a function or as a context
// function type, never in a union or an option (F4).

/** The content of one branch, one row or one value: a virtual component that runs its block when it is composed. */
final class Scope(body: AbstractComponent ?=> Unit) extends AbstractCustomComponent:
  override def compose(): Unit = body(using this)

// ------------------------------------------------------------------------------------------------- when, whenElse

final class Condition private[statement] (
    active: ReadOnlyProperty[Boolean],
    thenCreate: () => AbstractComponent,
    elseCreate: (() => AbstractComponent) | Null
) extends AbstractCustomComponent:

  private var branch: AbstractComponent | Null = null
  private var branchFlag                       = false

  override def compose(): Unit = own(active.observe(value => if !isDisposed then sync(value)))

  private def sync(value: Boolean): Unit =
    if branch != null && branchFlag == value then return
    val previous = branch
    branch = null
    if previous != null then Runtime.unmount(previous)
    val create = if value then thenCreate else elseCreate
    if create != null then
      branchFlag = value
      branch = Runtime.mount(create(), this)

def when(active: ReadOnlyProperty[Boolean])(body: AbstractComponent ?=> Unit)(using AbstractComponent): Condition =
  DslLayer.child(new Condition(active, () => new Scope(body), null)) {}

def whenElse(active: ReadOnlyProperty[Boolean])(body: AbstractComponent ?=> Unit)(orElse: AbstractComponent ?=> Unit)(
    using AbstractComponent
): Condition =
  // Each block is wrapped in a function: a context function passed where none is expected would be applied at once.
  DslLayer.child(new Condition(active, () => new Scope(body), () => new Scope(orElse))) {}

// ------------------------------------------------------------------------------------------------- foreach on steps

/** A row per element of a `ReadOnlyListProperty`; the steps of a change are applied in order (6.7). */
final class Foreach[V] private[statement] (
    items: ReadOnlyListProperty[V],
    build: (V, ReadOnlyProperty[Int] | Null) => AbstractComponent ?=> Unit,
    indexed: Boolean
) extends AbstractCustomComponent:

  private final class Row(val value: V, val index: Property[Int] | Null) extends AbstractCustomComponent:
    override def compose(): Unit = build(value, index)(using this)

  private val rows = mutable.ArrayDeque.empty[Row]

  override def compose(): Unit =
    val n = items.size
    var i = 0
    while i < n do
      mountAt(i, items(i))
      i += 1
    // Registered after the rows exist: its baseline is the list the rows show (Prop. 8.3).
    own(items.onChange(change => if !isDisposed then applyChange(change)))

  private def applyChange(change: ListChange[V]): Unit =
    change.steps.foreach {
      case ListStep.Inserted(index, elements) =>
        var k = 0
        while k < elements.length do
          mountAt(index + k, elements(k))
          k += 1
      case ListStep.Removed(index, elements) =>
        var k = elements.length
        while k > 0 do
          unmountAt(index)
          k -= 1
      case ListStep.Replaced(index, _, newElements) =>
        var k = 0
        while k < newElements.length do
          unmountAt(index + k)
          mountAt(index + k, newElements(k))
          k += 1
      case ListStep.Moved(from, to) =>
        val row = rows(from)
        Runtime.move(row, this, to)
        rows.remove(from)
        rows.insert(to, row)
      case ListStep.Permuted(from, permutation) =>
        val desired = rows.toArray
        var i       = 0
        while i < permutation.length do
          desired(from + permutation(i)) = rows(from + i)
          i += 1
        Runtime.reorderChildren(this, desired.toIndexedSeq)
        rows.clear()
        rows ++= desired
    }
    if indexed then reindex()

  private def reindex(): Unit =
    var i = 0
    while i < rows.length do
      val holder = rows(i).index
      if holder != null && holder.get != i then holder.set(i)
      i += 1

  private def mountAt(index: Int, value: V): Unit =
    val row = new Row(value, if indexed then Property(index) else null)
    Runtime.mount(row, this, index)
    rows.insert(index, row)

  // The row leaves the bookkeeping once it left the tree: an unmount the host refuses keeps it in both (1.x, P4-3).
  private def unmountAt(index: Int): Unit =
    Runtime.unmount(rows(index))
    rows.remove(index)

def foreach[V](items: ReadOnlyListProperty[V])(body: V => AbstractComponent ?=> Unit)(using AbstractComponent): Foreach[V] =
  DslLayer.child(new Foreach[V](items, (v, _) => body(v), indexed = false)) {}

def foreachIndexed[V](items: ReadOnlyListProperty[V])(body: (V, ReadOnlyProperty[Int]) => AbstractComponent ?=> Unit)(
    using AbstractComponent
): Foreach[V] =
  DslLayer.child(new Foreach[V](items, (v, i) => body(v, i.asInstanceOf[ReadOnlyProperty[Int]]), indexed = true)) {}

// ------------------------------------------------------------------------------------------------- keyed

/** scalajs-ui's `KeyedChildren` on Property: a key that remains keeps its component and gets its new value through a
  * holder; a key that goes is unmounted, a new one mounted; then the order follows the source (6.7).
  */
final class KeyedChildren[V, K] private[statement] (
    items: ReadOnlyProperty[Seq[V]],
    key: V => K,
    body: ReadOnlyProperty[V] => AbstractComponent ?=> Unit
) extends AbstractCustomComponent:

  private final class Entry(val key: K, val value: Property[V]) extends AbstractCustomComponent:
    override def compose(): Unit = body(value)(using this)

  private val entries  = mutable.HashMap.empty[K, Entry]
  private var updating = false

  override def compose(): Unit = own(items.observe(seq => if !isDisposed then sync(if seq == null then Nil else seq)))

  private def sync(seq: Seq[V]): Unit =
    if updating then throw new IllegalStateException("A keyed foreach changed its own source while it was updating.")
    updating = true
    try
      val values = seq.toIndexedSeq
      val keys   = values.map(key)
      val wanted = mutable.HashSet.empty[K]
      keys.foreach { k =>
        if !wanted.add(k) then throw new IllegalArgumentException(s"Duplicate key '$k' in a keyed foreach.")
      }
      // Gone keys first, in the current order (tear down before build).
      children.foreach { child =>
        val entry = child.asInstanceOf[Entry]
        if !wanted.contains(entry.key) then
          // The bookkeeping follows the tree: an unmount the host refuses leaves the entry in both.
          Runtime.unmount(entry)
          entries.remove(entry.key)
      }
      var i = 0
      while i < values.length do
        entries.get(keys(i)) match
          case Some(entry) => entry.value.set(values(i))
          case None =>
            val entry = new Entry(keys(i), Property(values(i)))
            entries(keys(i)) = entry
            Runtime.mount(entry, this)
        i += 1
      Runtime.reorderChildren(this, keys.map(entries))
    finally updating = false

def foreach[V, K](items: ReadOnlyProperty[Seq[V]], key: V => K)(body: ReadOnlyProperty[V] => AbstractComponent ?=> Unit)(
    using AbstractComponent
): KeyedChildren[V, K] =
  DslLayer.child(new KeyedChildren[V, K](items, key, body)) {}

/** A row per element of a set, in its insertion order, keyed by the element (6.7, Prop. 7.2). */
def foreach[V](items: ReadOnlySetProperty[V])(body: V => AbstractComponent ?=> Unit)(using AbstractComponent): KeyedChildren[V, V] =
  DslLayer.child(new KeyedChildren[V, V](computed(items().snapshot), identity, element => body(element.get))) {}

/** A row per entry of a map, in its insertion order, keyed by the key; a new value for a key that remains reaches its
  * row through the holder (6.7, Prop. 7.2).
  */
def foreach[K, V](entries: ReadOnlyMapProperty[K, V])(body: (K, ReadOnlyProperty[V]) => AbstractComponent ?=> Unit)(
    using AbstractComponent
): KeyedChildren[(K, V), K] =
  DslLayer.child(
    new KeyedChildren[(K, V), K](computed(entries().snapshot.toSeq), _._1, entry => body(entry.get._1, entry.map(_._2)))
  ) {}

// ------------------------------------------------------------------------------------------------- dynamic

/** The content follows a holder: a new value tears the old content down and builds the new (6.7). */
final class Dynamic[V] private[statement] (value: ReadOnlyProperty[V], create: V => AbstractComponent | Null)
    extends AbstractCustomComponent:

  private var current: AbstractComponent | Null = null

  override def compose(): Unit = own(value.observe(v => if !isDisposed then replace(v)))

  private def replace(next: V): Unit =
    val created = create(next)
    if created != null && (created eq current) then return
    val previous = current
    current = null
    if previous != null then Runtime.unmount(previous)
    if created != null then current = Runtime.mount(created, this)

def dynamic[V](value: ReadOnlyProperty[V])(body: V => AbstractComponent ?=> Unit)(using AbstractComponent): Dynamic[V] =
  DslLayer.child(new Dynamic[V](value, v => new Scope(body(v)))) {}

/** scalajs-ui 1.x's `dynamic`: the holder's component itself is mounted. For a holder of components it wins overload
  * resolution against the form with a block (F3), which is of no use for components; it keeps 1.x's name (UI1).
  */
def dynamic(component: ReadOnlyProperty[AbstractComponent])(using AbstractComponent): Dynamic[AbstractComponent] =
  DslLayer.child(new Dynamic[AbstractComponent](component, c => c)) {}

/** `dynamic(value.map(create))` without a holder for the component: a table has one of these for each row. */
private[ui] def mountedAnew[V](value: ReadOnlyProperty[V])(create: V => AbstractComponent)(using
    AbstractComponent
): Dynamic[V] =
  DslLayer.child(new Dynamic[V](value, create)) {}
