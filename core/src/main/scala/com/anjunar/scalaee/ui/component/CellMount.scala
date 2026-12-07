package com.anjunar.scalaee.ui.component

import com.anjunar.scalaee.property.{Property, ReadOnlyProperty}
import com.anjunar.scalaee.ui.dsl.DslLayer

/** How the content of a cell is built (6.8). A block is kept as a function returning a context function, never in a
  * union or an option (6.7, F4).
  */
enum CellRenderer[A]:
  /** `cell { item => … }`: the content is unmounted and mounted when the cell shows another item. */
  case Declarative(render: A => AbstractComponent ?=> Unit)

  /** `cellBound { item => … }`: the content is mounted once per cell; another item is one write to `item`. */
  case Bound(render: ReadOnlyProperty[A] => AbstractComponent ?=> Unit)

/** The content of one cell of a virtualised list (6.8): a detached child of the list component, in the cell's native
  * place. The toolkit creates and recycles its cells; a backend's cell calls `show` when it is given an item, `clear`
  * when it becomes empty and `release` when the toolkit discards it. Releasing the list releases every content.
  *
  * scala-jfx's `CellMountHost` without JavaFX: when a cell leaves its scene and when its cleanup runs is the backend's
  * decision, and `setGraphic` is the toolkit's own setter of the cell's place.
  */
final class CellMount[A](owner: AbstractComponent, renderer: CellRenderer[A], setGraphic: (HostNode | Null) => Unit):

  private var slot: SlotComponent | Null    = null
  private var graphic: HostNode | Null      = null
  private var displayed: HostNode | Null    = null
  private var item: Any                     = null
  private var empty                         = true
  private var boundItem: Property[A] | Null = null

  /** The cell shows `next`. */
  def show(next: A): Unit =
    if owner.isDisposed || !owner.isBound then return
    val changed = !(item.asInstanceOf[AnyRef] eq next.asInstanceOf[AnyRef])
    empty = false
    item = next
    renderer match
      case CellRenderer.Declarative(_) =>
        if changed then unmount()
      case CellRenderer.Bound(_) =>
        val holder = boundItem
        if holder == null then boundItem = Property(next) else holder.set(next)
    if slot == null then mount()
    sync()

  /** The cell is empty. Declarative content is released; bound content stays for the cell's next item. */
  def clear(): Unit =
    empty = true
    item = null
    renderer match
      case CellRenderer.Declarative(_) => unmount()
      case CellRenderer.Bound(_)       => ()
    sync()

  /** The toolkit discarded the cell. */
  def release(): Unit =
    unmount()
    empty = true
    item = null

  /** Whether content is mounted, for tests. */
  def isMounted: Boolean = slot != null

  private def mount(): Unit =
    val next = new SlotComponent(
      "cell",
      () => graphic,
      node =>
        graphic = node
        sync()
    )
    renderer match
      case CellRenderer.Declarative(render) =>
        val value = item.asInstanceOf[A]
        slot = DslLayer.detached(next, owner)((mounted: SlotComponent) ?=> render(value)(using mounted))
      case CellRenderer.Bound(render) =>
        val holder = boundItem.nn
        slot = DslLayer.detached(next, owner)((mounted: SlotComponent) ?=> render(holder)(using mounted))

  /** Writes the cell's place only when what it should show changed. */
  private def sync(): Unit =
    val wanted = if empty then null else graphic
    if !(wanted eq displayed) then
      displayed = wanted
      setGraphic(wanted)

  private def unmount(): Unit =
    val previous = slot
    slot = null
    if previous != null && !previous.isDisposed then Runtime.unmount(previous)
