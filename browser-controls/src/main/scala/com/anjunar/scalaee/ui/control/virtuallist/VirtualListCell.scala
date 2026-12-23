package com.anjunar.scalaee.ui.control.virtuallist

import com.anjunar.scalaee.ui.browser.Rendering
import com.anjunar.scalaee.ui.html.ElementComponent
import com.anjunar.scalaee.ui.control.virtuallist.VirtualListView.VisibleSlot
import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.html.ClassDsl.addClass
import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.ui.html.StyleDsl.*
import com.anjunar.scalaee.ui.control.DomElements
import com.anjunar.scalaee.property.Subscription
import org.scalajs.dom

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
        if (!owner.isServed) {
          position = "absolute"
          left = "0"
          top = owner.slotTopProperty(slot.index)
        }
        width = "100%"
        minHeight = owner.slotMinHeightProperty
        boxSizing = "border-box"
      }

      owner.getRenderer(slot.item.orNull, slot.index)(using this)
    }

  override def afterCompose(): Unit =
    if (Rendering.isBrowser(using this)) {
      owner.registerCell(this)
      domElement.foreach { element =>
        var active  = true
        val measure = () => {
          if (active) {
            val height = heightOf(element)
            if (height > 0) owner.handleMeasuredHeight(slot.index, height)
          }
        }

        val frame    = dom.window.requestAnimationFrame(_ => measure())
        val observer = new dom.ResizeObserver((_, _) => measure())
        observer.observe(element)
        own(Subscription.onClose {
          active = false
          dom.window.cancelAnimationFrame(frame)
          observer.disconnect()
        })
      }
    } else if (owner.isServed) {
      owner.registerCell(this)
      onSizeHandler { size =>
        toldHeight = size.height
        owner.rowMeasured(slot.index, this, size.height, owner.estimateHeightProperty.get)
      }
    }

  /** What the browser of a page on a server told last. */
  private var toldHeight = 0.0

  /** The current rendered height, for the list to read back after it discarded its measurements. */
  private[virtuallist] def measuredHeight: Option[Double] =
    (if (owner.isServed) Some(toldHeight) else domElement.map(heightOf)).filter(_ > 0)

  private def heightOf(element: dom.html.Element): Double = element.offsetHeight.toDouble

  private def domElement: Option[dom.html.Element] =
    if (!isBound || isDisposed) None
    else
      DomElements.htmlElement(this)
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
