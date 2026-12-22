package com.anjunar.scalaee.ui.control.virtuallist

import com.anjunar.scalaee.ui.browser.Rendering
import com.anjunar.scalaee.ui.html.ElementComponent
import com.anjunar.scalaee.ui.control.virtuallist.VirtualListView.VisibleSlot
import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.html.ClassDsl.addClass
import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.ui.html.StyleDsl.*

/** One mounted slot of a [[VirtualListView]].
  *
  * The cell owns its item and index for its whole life; its position is the list's. `top` follows
  * the list's geometry revision, so a measurement elsewhere moves this cell without recomposing it,
  * and the renderer's output -- focus, selection, scroll state inside the cell -- survives.
  */
private final class VirtualListCell[T](
    owner: VirtualListView[T],
    slot: VisibleSlot[T]
) extends ElementComponent {
  override val tagName: String = "div"

  private[virtuallist] def index: Int = slot.index

  override def compose(): Unit =
    DslLayer.render(this) {
      addClass("ui-virtual-list-cell")
      if (slot.item.isEmpty) addClass("ui-virtual-list-cell-loading")
      setAttribute("data-item-index", slot.index.toString)
      style {
        position = "absolute"
        left = "0"
        top = owner.slotTopProperty(slot.index)
        width = "100%"
        minHeight = owner.slotMinHeightProperty
        boxSizing = "border-box"
      }

      owner.getRenderer(slot.item.orNull, slot.index)(using this)
    }

  override def afterCompose(): Unit =
    if (Rendering.isLive(using this)) {
      owner.registerCell(this)
      val measure = () => measuredHeight.foreach(owner.handleMeasuredHeight(slot.index, _))
      own(host.onFrame(measure))
      own(host.onResize(measure))
    }

  /** The current rendered height, for the list to read back after it discarded its measurements. */
  private[virtuallist] def measuredHeight: Option[Double] =
    if (!isBound || isDisposed) None
    else host.view.map(_.offsetHeight).filter(_ > 0)
}

object VirtualListCell {
  private[virtuallist] def virtualListCell[T](
      owner: VirtualListView[T],
      slot: VisibleSlot[T]
  )(
      body: VirtualListCell[?] ?=> Unit = {}
  )(using AbstractComponent): VirtualListCell[T] =
    DslLayer.child(new VirtualListCell[T](owner, slot)) {
      body
    }
}
