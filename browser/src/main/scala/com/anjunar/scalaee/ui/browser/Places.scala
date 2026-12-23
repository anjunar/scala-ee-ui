package com.anjunar.scalaee.ui.browser

import com.anjunar.scalaee.property.Subscription
import org.scalajs.dom

import scala.scalajs.js

// Where windows and overlays go. A page in a browser asks from its components; for a page on a server the browser's end
// does it by itself (`Watch.Window`, `Watch.Anchor`), since the page would come too late (ARCHITECTURE 16.7).

/** The place of a window in the part of its viewport that can be seen, along one axis: `start` is where that part begins,
  * `extent` how long it is, `size` the window's.
  */
private[ui] object WindowPlace {
  final val Margin   = 8.0
  final val Smallest = 360.0
  final val Widest   = 1600.0
  final val Highest  = 1024.0

  /** `offset` into the part, pulled back so that the window still fits, but never before the margin. */
  def place(start: Double, extent: Double, offset: Double, size: Double): Double =
    start + math.min(offset, math.max(Margin, extent - size - Margin))

  def center(start: Double, extent: Double, size: Double): Double = start + math.max(Margin, (extent - size) / 2)

  def clamp(start: Double, extent: Double, position: Double, size: Double): Double =
    math.min(math.max(position, start + Margin), start + math.max(Margin, extent - size - Margin))

  /** As `[left, top, width, height]`: the part of `viewport` that the browser's window shows, in the coordinates of its
    * absolutely positioned children. The page may have scrolled past the viewport, and the viewport its own content.
    */
  def visiblePart(viewport: dom.HTMLElement): js.Array[Double] = {
    // An application's style sheet may have taken its position from the viewport (`static`): its children lie in whatever is
    // around it then, and in the document if nothing is.
    var around: dom.Element | Null = viewport
    while (around != null && dom.window.getComputedStyle(around.nn).position == "static")
      around = around.nn.asInstanceOf[dom.HTMLElement].offsetParent
    val from   = if (around == null) dom.document.documentElement else around.nn
    val origin = from.getBoundingClientRect()
    // How far the document has scrolled is in its rectangle already.
    val fromX = origin.left + from.clientLeft - (if (around == null) 0.0 else from.scrollLeft)
    val fromY = origin.top + from.clientTop - (if (around == null) 0.0 else from.scrollTop)

    val rect   = viewport.getBoundingClientRect()
    val left   = rect.left + viewport.clientLeft
    val top    = rect.top + viewport.clientTop
    val root   = dom.document.documentElement
    val startX = math.max(0.0, left)
    val startY = math.max(0.0, top)
    js.Array(
      startX - fromX,
      startY - fromY,
      math.max(0.0, math.min(root.clientWidth.toDouble, left + viewport.clientWidth) - startX),
      math.max(0.0, math.min(root.clientHeight.toDouble, top + viewport.clientHeight) - startY)
    )
  }
}

/** How an overlay lies at its anchor; what is not there is `Absent`. */
private[ui] final class AnchorPlace(
    val width: Double,
    val offsetX: Double,
    val offsetY: Double,
    val minWidth: Double,
    val maxHeight: Double,
    val margin: Double,
    val flips: Boolean,
    /** Its right edge is where the anchor's is, and not its left one. */
    val alignsEnd: Boolean = false
) {
  import AnchorPlace.Absent

  def numbers: List[Double] =
    List(width, offsetX, offsetY, minWidth, maxHeight, margin, if (flips) 1.0 else 0.0, if (alignsEnd) 1.0 else 0.0)

  /** Keeps `overlay` at `anchor` while anything scrolls or changes its size, and tells `resolved` how wide it is. */
  def follow(overlay: dom.HTMLElement, anchor: dom.HTMLElement)(resolved: Double => Unit): Subscription = {
    var isClosed = false
    var frame    = 0

    def apply(): Unit = {
      frame = 0
      val at     = anchor.getBoundingClientRect()
      val across = dom.window.innerWidth.toDouble
      val down   = dom.window.innerHeight.toDouble
      val wide   = if (width == Absent) at.width else width
      resolved(wide)

      val maxLeft = across - wide - margin
      val start   = if (alignsEnd) at.right - wide else at.left
      val left    = if (maxLeft <= margin) margin else math.min(math.max(start + offsetX, margin), maxLeft)
      val height  = overlay.offsetHeight.toDouble
      val below   = at.bottom + offsetY
      val isAbove = flips && height > 0 && {
        val spaceBelow = down - below - margin
        val spaceAbove = at.top - margin
        spaceBelow < height && spaceAbove > spaceBelow
      }
      val style = overlay.style
      style.left = s"${left}px"
      style.top = s"${AnchorPlace.clampTop(if (isAbove) at.top - height - offsetY else below, height, down, margin)}px"
      if (width == Absent) {
        style.removeProperty("width")
        style.minWidth = s"${wide}px"
      } else {
        style.width = s"${wide}px"
        style.removeProperty("min-width")
      }
      if (minWidth != Absent) style.minWidth = s"${minWidth}px"
      if (maxHeight != Absent) style.maxHeight = s"${maxHeight}px" else style.removeProperty("max-height")
    }

    def soon(): Unit = if (!isClosed && frame == 0) frame = dom.window.requestAnimationFrame(_ => if (!isClosed) apply())
    val changed: js.Function1[dom.Event, Unit] = _ => soon()

    // At once, so that the first layout does not wait for a frame. The scrolling of whatever is around the anchor is
    // captured on the document. The overlay's own size is its content's: it is known after the first layout only.
    apply()
    dom.window.addEventListener("resize", changed)
    dom.window.addEventListener("scroll", changed)
    dom.document.addEventListener("scroll", changed, true)
    val sizes = new dom.ResizeObserver((_, _) => soon())
    sizes.observe(overlay)

    Subscription.onClose {
      isClosed = true
      if (frame != 0) dom.window.cancelAnimationFrame(frame)
      sizes.disconnect()
      dom.window.removeEventListener("resize", changed)
      dom.window.removeEventListener("scroll", changed)
      dom.document.removeEventListener("scroll", changed, true)
    }
  }
}

private[ui] object AnchorPlace {
  final val Absent = -1.0

  def of(numbers: List[Double]): AnchorPlace = numbers match {
    case width :: offsetX :: offsetY :: minWidth :: maxHeight :: margin :: flips :: alignsEnd :: _ =>
      new AnchorPlace(width, offsetX, offsetY, minWidth, maxHeight, margin, flips != 0, alignsEnd != 0)
    case _ => throw new IllegalArgumentException("An anchor's place has eight numbers.")
  }

  /** The top edge that keeps an overlay of `height` in the browser's window: never above the margin, and only as far down
    * as its bottom edge still fits. Too high for the window, it begins at the margin and goes on at the bottom, where it
    * can scroll.
    */
  def clampTop(preferred: Double, height: Double, viewportHeight: Double, margin: Double): Double =
    math.min(math.max(preferred, margin), math.max(margin, viewportHeight - height - margin))
}
