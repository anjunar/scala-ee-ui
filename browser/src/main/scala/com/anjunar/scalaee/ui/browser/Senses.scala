package com.anjunar.scalaee.ui.browser

import com.anjunar.scalaee.property.Subscription
import org.scalajs.dom

import scala.scalajs.js

// What only the browser knows of an element, how large it is and whether anybody sees it, and what only the browser can
// do with it: focus it, scroll it. `HostElement` has both for every backend, so that a component of a page on a server
// asks for them as one in a browser does (ARCHITECTURE 16.7).

/** How large the browser shows an element, in CSS pixels; nothing at all while it is not shown. */
final class ElementSize(
    /** From border to border. */
    val width: Double,
    val height: Double,
    /** Inside the border and the scroll bars: how much of its content a scrolling element shows at once. */
    val innerWidth: Double,
    val innerHeight: Double
) {
  override def equals(other: Any): Boolean = other match {
    case size: ElementSize =>
      size.width == width && size.height == height && size.innerWidth == innerWidth && size.innerHeight == innerHeight
    case _ => false
  }
  override def hashCode: Int    = ((width.hashCode * 31 + height.hashCode) * 31 + innerWidth.hashCode) * 31 + innerHeight.hashCode
  override def toString: String = s"$width x $height, $innerWidth x $innerHeight inside"
}

/** The DOM's side of it. */
private[browser] object Senses {

  def onSize(node: dom.Element, handler: ElementSize => Unit): Subscription = {
    var last: ElementSize | Null = null
    val observer = new dom.ResizeObserver((_, _) => {
      val size = sizeOf(node)
      if (last != size) {
        last = size
        handler(size)
      }
    })
    observer.observe(node)
    Subscription.onClose(observer.disconnect())
  }

  def sizeOf(node: dom.Element): ElementSize = {
    // Fractions of a pixel, which `offsetHeight` rounds away: a hundred rows of 32.4 make a difference.
    val shown = node.getBoundingClientRect()
    new ElementSize(shown.width, shown.height, node.clientWidth.toDouble, node.clientHeight.toDouble)
  }

  def onVisible(node: dom.Element, handler: Boolean => Unit): Subscription = {
    var last: Boolean | Null = null
    val callback: js.Function2[js.Array[dom.IntersectionObserverEntry], dom.IntersectionObserver, Unit] = (entries, _) => {
      val isVisible = entries(entries.length - 1).isIntersecting
      if (last != isVisible) {
        last = isVisible
        handler(isVisible)
      }
    }
    val observer = new dom.IntersectionObserver(callback)
    observer.observe(node)
    Subscription.onClose(observer.disconnect())
  }

  /** Without scrolling: a grid that takes the focus stays where it is. */
  def focus(node: dom.Element): Unit = {
    val _ = node.asInstanceOf[js.Dynamic].applyDynamic("focus")(js.Dynamic.literal(preventScroll = true))
  }

  def selectText(node: dom.Element): Unit = {
    focus(node)
    val field = node.asInstanceOf[js.Dynamic]
    if (js.typeOf(field.selectDynamic("select")) == "function") { val _ = field.applyDynamic("select")() }
  }

  /** As little as possible, in every element around it that scrolls. */
  def reveal(node: dom.Element): Unit = {
    val _ = node.asInstanceOf[js.Dynamic].scrollIntoView(js.Dynamic.literal(block = "nearest", inline = "nearest"))
  }
}

/** What a browser looks after by itself, at some elements of a page that runs on a server, because it cannot wait for the
  * page's answer: what it measures, and what follows the pointer or the scrolling. It tells how things are when they have
  * come to rest (ARCHITECTURE 16.7). [[HostElement.watch]] begins one; the numbers say which.
  */
private[ui] object Watch {

  /** `[element]`: how large it is. Tells its width, its height, and both of what is inside. */
  final val Size = 1

  /** `[element]`: whether any of it is in sight. Tells 1 or 0. */
  final val Visible = 2

  /** `[viewport, rows]`: as [[Size]], and what is seen of the rows stays where it is when some come or go above. A viewport
    * that is as high as all its rows does not scroll, but what is around it. The last number is then how much of it is
    * above what is seen, and what is inside is as high as the window; for any other the last is -1.
    */
  final val Viewport = 3

  /** `[header's content, table]`: a table's columns, which are made wider and moved, and its header, which follows the
    * rows' horizontal scrolling. Tells the number of a column, 0 and its width or 1 and the place it is moved to.
    */
  final val Columns = 4

  /** `[table]`, and the place of a visible column, 1 for the first: how wide it would have to be for what is in it. Tells
    * the width, 0 for none.
    */
  final val NaturalWidth = 5

  /** `[window]`, whether it is to be placed, whether in the middle, with what offset if not, and whether its height is its
    * content's: a window that stays in sight, and that the user moves and makes larger ([[WindowPlace]]). Tells its left
    * and its top edge, its width, its height, and 1 if the user has moved it.
    */
  final val Window = 6

  /** `[overlay, anchor]` and the numbers of an [[AnchorPlace]]: the overlay stays beside its anchor. Tells its width. */
  final val Anchor = 7

  /** How many numbers a report has. */
  def results(kind: Int): Int = kind match {
    case Size              => 4
    case Columns           => 3
    case Viewport | Window => 5
    case _                 => 1
  }
}
