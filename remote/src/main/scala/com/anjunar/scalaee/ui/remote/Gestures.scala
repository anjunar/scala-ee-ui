package com.anjunar.scalaee.ui.remote

import com.anjunar.scalaee.property.Subscription
import com.anjunar.scalaee.ui.browser.WindowPlace
import org.scalajs.dom

import scala.scalajs.js
import scala.util.control.NonFatal

// What follows the pointer or the scrolling cannot wait for a page on a server. The browser's end does it by itself, by
// what the page's elements say of themselves in their attributes, and tells the page how things are then (ARCHITECTURE
// 16.7). A page in a browser has the same gestures in its components.

/** One of them, at work until it is closed. */
private[remote] trait Gesture extends Subscription {

  /** Whether this style of `element` is in the user's hands at the moment, so that the page's word on it has to wait. */
  def moves(element: dom.Element, style: String): Boolean = false

  /** Whether the page's word on this style counts only when it knows what was told last. */
  def tells(element: dom.Element, style: String): Boolean = false

  private var closing    = List.empty[() => Unit]
  private var isFinished = false

  protected final def listen[E <: dom.Event](target: dom.EventTarget, name: String, useCapture: Boolean = false)(handler: E => Unit): Unit = {
    val listener: js.Function1[E, Unit] = event => handler(event)
    target.addEventListener(name, listener, useCapture)
    onClose(target.removeEventListener(name, listener, useCapture))
  }

  protected final def onClose(body: => Unit): Unit = closing ::= (() => body)

  final def isClosed: Boolean = isFinished
  final def close(): Unit     = if (!isFinished) {
    isFinished = true
    closing.foreach(_())
  }
  final def skipPending(): Unit = ()
}

/** The way of the pointer from where it went down at `handle`, until it goes up, the browser takes it away or the user
  * leaves the window or presses Escape. `end` hears whether it went up; `after` runs in any case.
  */
private[remote] final class Drag(down: dom.PointerEvent, handle: dom.Element, after: => Unit = ())(move: dom.PointerEvent => Unit)(end: Boolean => Unit) extends Gesture {
  private val pointer = down.pointerId

  private def finish(isDone: Boolean): Unit = if (!isClosed) { close(); end(isDone) }

  listen[dom.PointerEvent](dom.window, "pointermove")(next => if (next.pointerId == pointer) { next.preventDefault(); move(next) })
  listen[dom.PointerEvent](dom.window, "pointerup")(next => if (next.pointerId == pointer) { move(next); finish(true) })
  listen[dom.PointerEvent](dom.window, "pointercancel")(next => if (next.pointerId == pointer) finish(false))
  listen[dom.Event](dom.window, "blur")(_ => finish(false))
  listen[dom.KeyboardEvent](dom.window, "keydown", useCapture = true)(key =>
    if (key.key == "Escape") { key.preventDefault(); key.stopPropagation(); finish(false) }
  )
  // A pointer that is gone by now, or one that a script made up, cannot be held.
  try handle.setPointerCapture(pointer)
  catch { case NonFatal(_) => () }
  onClose {
    try if (handle.hasPointerCapture(pointer)) handle.releasePointerCapture(pointer)
    catch { case NonFatal(_) => () }
    after
  }
}

private[remote] object Gesture {

  /** The innermost match of `selector` around the event's origin, within `outer`. */
  def closest(event: dom.Event, selector: String, outer: dom.Element): dom.html.Element | Null = {
    val found = event.target.asInstanceOf[dom.Element].closest(selector)
    if (found != null && outer.contains(found)) found.asInstanceOf[dom.html.Element] else null
  }

  /** The number that `text` begins with, `otherwise` if it does not. */
  def number(text: String | Null, otherwise: Double): Double = {
    val number = js.Dynamic.global.parseFloat(text.asInstanceOf[js.Any]).asInstanceOf[Double]
    if (number.isNaN) otherwise else number
  }

  /** A hundredth of a pixel is as good as none, and shorter to say than what a browser calculates. */
  def exact(length: Double): Double = math.round(length * 100) / 100.0

  def within(value: Double, least: Double, most: Double): Double = math.max(least, math.min(value, most))

  def all(outer: dom.Element, selector: String): List[dom.html.Element] = {
    val found = outer.querySelectorAll(selector)
    var list  = List.empty[dom.html.Element]
    var index = found.length - 1
    while (index >= 0) { list ::= found(index).asInstanceOf[dom.html.Element]; index -= 1 }
    list
  }
}

/** `Watch.Columns`: the columns of a table. `[role=separator]` with `data-ui-column`, the column's number, makes the column
  * wider, whose width is the table's style `--ui-w` and the number; a header with `data-ui-moves` is taken to another place.
  * The header's `content` stays above the rows, which scroll in `.ui-table-viewport`.
  */
private[remote] final class ColumnGestures(content: dom.html.Element, table: dom.html.Element, tell: (js.Array[Double], Boolean) => Unit)
    extends Gesture {
  import Gesture.*

  private var drag: Drag | Null  = null
  private var resized            = "" // the style of the width that the user changed last
  private var swallowsClick      = false
  private def direction: Double  = if (table.getAttribute("dir") == "rtl") -1 else 1

  override def tells(element: dom.Element, style: String): Boolean = style == resized && (element eq table)

  listen[dom.Event](table, "scroll", useCapture = true) { event =>
    val scrolled = event.target.asInstanceOf[dom.Element]
    if (scrolled.classList.contains("ui-table-viewport") && (scrolled.closest(".ui-table-view") eq table))
      content.style.transform = s"translateX(${-scrolled.scrollLeft}px)"
  }
  listen[dom.PointerEvent](content, "pointerdown") { down =>
    swallowsClick = false
    if (down.button == 0) {
      val separator = closest(down, "[role=separator][data-ui-column]", content)
      val header    = if (separator == null) closest(down, "[data-ui-moves]", content) else null
      if (separator != null) resize(down, separator.nn) else if (header != null) carry(down, header.nn)
    }
  }
  // The click that ends a drag sorts nothing.
  listen[dom.Event](content, "click", useCapture = true) { click =>
    if (swallowsClick) {
      swallowsClick = false
      click.preventDefault()
      click.stopPropagation()
    }
  }
  onClose(stop())

  private def stop(): Unit = if (drag != null) {
    val old = drag.nn
    drag = null
    old.close()
  }

  private def numberOf(element: dom.Element): Double = number(element.getAttribute("data-ui-column"), 0)

  private def resize(down: dom.PointerEvent, separator: dom.html.Element): Unit = {
    down.preventDefault()
    down.stopPropagation()
    stop()
    val column = numberOf(separator)
    val style  = s"--ui-w$column"
    def width  = number(table.style.getPropertyValue(style), -1)
    // The column of a group has no width of its own: the page says how its columns share what the user wants.
    val isOne  = width >= 0
    val from   = if (isOne) width else number(separator.getAttribute("aria-valuenow"), 0)
    val low    = number(separator.getAttribute("aria-valuemin"), 0)
    val high   = number(separator.getAttribute("aria-valuemax"), Double.PositiveInfinity)
    val sign   = direction
    var shown  = from
    var told   = from
    var least  = low
    var most   = high
    if (isOne) resized = style
    drag = new Drag(down, separator)({ next =>
      if (isOne && width != shown) {
        // The page has not taken what was told: this is as far as the column goes.
        shown = width
        least = if (shown > told) shown else low
        most = if (shown < told) shown else high
      }
      val wanted = exact(within(from + (next.clientX - down.clientX) * sign, low, high))
      if (wanted != told) {
        told = wanted
        tell(js.Array(column, 0, wanted), false)
      }
      val possible = within(wanted, least, most)
      if (isOne && possible != shown) {
        shown = possible
        table.style.setProperty(style, s"${possible}px")
      }
    })(_ => ())
  }

  /** The user takes a column by its header to another place, once the pointer has gone a bit. */
  private def carry(down: dom.PointerEvent, header: dom.html.Element): Unit = {
    down.preventDefault() // the editor of a cell keeps the focus
    stop()
    val sign                           = direction
    var isCarried                      = false
    var boundary                       = -1
    var marked: dom.html.Element | Null = null
    def mark(next: dom.html.Element | Null, name: String): Unit = {
      if (marked != null) { marked.nn.classList.remove(Before); marked.nn.classList.remove(After) }
      marked = next
      if (next != null) next.nn.classList.add(name)
    }
    def find(next: dom.PointerEvent): Unit = {
      val area = content.parentElement.getBoundingClientRect()
      boundary = -1
      if (next.clientX < area.left || next.clientX > area.right || next.clientY < area.top || next.clientY > area.bottom) mark(null, "")
      else {
        // The header that the pointer is before: of those the first. They are not always in the order of their columns.
        var before: dom.html.Element | Null = null
        var last: dom.html.Element | Null   = null
        var count                           = 0
        all(content, "[role=columnheader][data-ui-column]").foreach { header =>
          val rect = header.getBoundingClientRect()
          count += 1
          if ((next.clientX - (rect.left + rect.right) / 2) * sign < 0 && (before == null || place(header) < place(before.nn))) before = header
          if (last == null || place(header) > place(last.nn)) last = header
        }
        if (before == null) { boundary = count; mark(last, After) }
        else { boundary = 0; all(content, "[role=columnheader][data-ui-column]").foreach(header => if (place(header) < place(before.nn)) boundary += 1); mark(before, Before) }
      }
    }
    drag = new Drag(down, header, { mark(null, ""); header.classList.remove("ui-table-column-dragging") })({ next =>
      if (!isCarried && js.Math.hypot(next.clientX - down.clientX, next.clientY - down.clientY) >= 5) {
        isCarried = true
        swallowsClick = true
        header.classList.add("ui-table-column-dragging")
      }
      if (isCarried) find(next)
    })({ isDone =>
      if (isDone && isCarried && boundary >= 0) tell(js.Array(numberOf(header), 1, boundary.toDouble), true)
    })
  }

  private def place(header: dom.Element): Int = number(header.getAttribute("aria-colindex"), 0).toInt

  private inline val Before = "ui-table-column-drop-before"
  private inline val After  = "ui-table-column-drop-after"
}

/** `Watch.Window`: a window that is placed, stays in sight, and is moved by its `.ui-window__header` and made larger by its
  * `.ui-window__handle`s. While the user has it, nobody else moves it.
  */
private[remote] final class WindowGestures(window: dom.html.Element, numbers: List[Double], tell: (js.Array[Double], Boolean) => Unit)
    extends Gesture {
  import Gesture.*
  import WindowPlace.*

  private val isAutoHeight      = numbers(3) != 0
  private var isToPlace         = numbers(0) != 0
  private var isMoved           = false
  private var drag: Drag | Null = null

  private def isPlace(element: dom.Element, style: String): Boolean =
    (element eq window) && (style == "left" || style == "top" || style == "width" || style == "height")
  override def moves(element: dom.Element, style: String): Boolean = drag != null && !drag.nn.isClosed && isPlace(element, style)
  override def tells(element: dom.Element, style: String): Boolean = isPlace(element, style)

  private def length(style: String, otherwise: Double): Double = number(window.style.getPropertyValue(style), otherwise)
  private def left: Double                                     = length("left", 0)
  private def top: Double                                      = length("top", 0)
  private def width: Double                                    = if (isAutoHeight) window.offsetWidth else length("width", window.offsetWidth)
  private def height: Double                                   = if (isAutoHeight) window.offsetHeight else length("height", window.offsetHeight)
  private def set(style: String, length: Double): Unit         = window.style.setProperty(style, s"${math.round(length)}px")
  private def viewport: dom.HTMLElement                        = window.parentElement.asInstanceOf[dom.HTMLElement]

  /** Puts the window where it belongs or keeps it in sight. */
  private def put(): Unit = if (viewport != null && (!isAutoHeight || window.offsetHeight > 0)) {
    val part = visiblePart(viewport)
    // A window that nobody has moved stays in the middle when what is in it makes it higher.
    if (isToPlace && !isMoved) {
      val isCentered = numbers(1) != 0
      val (across, down) = (math.min(width, math.max(0, part(2) - 2 * Margin)), math.min(height, math.max(0, part(3) - 2 * Margin)))
      set("left", if (isCentered) center(part(0), part(2), across) else place(part(0), part(2), numbers(2), width))
      set("top", if (isCentered) center(part(1), part(3), down) else place(part(1), part(3), numbers(2), height))
      if (!isCentered || !isAutoHeight) isToPlace = false
    } else {
      set("left", clamp(part(0), part(2), left, width))
      set("top", clamp(part(1), part(3), top, height))
    }
  }

  private var told = ""
  private def report(): Unit = {
    val now  = js.Array(left, top, length("width", window.offsetWidth), length("height", 0), if (isMoved) 1.0 else 0.0)
    val text = now.join()
    if (text != told) {
      told = text
      tell(now, false)
    }
  }
  private def settle(): Unit = { put(); report() }

  settle()
  listen[dom.Event](dom.window, "resize")(_ => settle())
  if (isAutoHeight) {
    val sizes = new dom.ResizeObserver((_, _) => settle())
    sizes.observe(window)
    onClose(sizes.disconnect())
  }
  listen[dom.PointerEvent](window, "pointerdown") { down =>
    if (down.button == 0) {
      val handle = closest(down, ".ui-window__handle", window)
      val header = if (handle == null && closest(down, "button", window) == null) closest(down, ".ui-window__header", window) else null
      if (handle != null) resize(down, handle.nn) else if (header != null) move(down, header.nn)
    }
  }
  onClose(if (drag != null) drag.nn.close())

  private def begin(down: dom.PointerEvent, handle: dom.Element)(move: (Double, Double) => Unit): Unit = {
    down.preventDefault()
    if (drag != null) drag.nn.close()
    drag = new Drag(down, handle)(next => move(next.clientX - down.clientX, next.clientY - down.clientY))(_ => report())
  }

  private def move(down: dom.PointerEvent, header: dom.Element): Unit = {
    val fromLeft = left
    val fromTop  = top
    begin(down, header) { (dx, dy) =>
      if (dx != 0 || dy != 0) isMoved = true
      set("left", fromLeft + dx)
      set("top", fromTop + dy)
      put()
    }
  }

  private def resize(down: dom.PointerEvent, handle: dom.Element): Unit = {
    val name       = handle.getAttribute("class")
    val side       = name.substring(name.lastIndexOf("--") + 2)
    val across     = viewport.clientWidth.toDouble
    val fromLeft   = left
    val fromTop    = top
    val fromWidth  = math.min(math.min(width, Widest), across - 2 * Margin)
    val fromHeight = math.min(height, Highest)
    begin(down, handle) { (dx, dy) =>
      if (side.contains("e")) set("width", within(fromWidth + dx, Smallest, across - fromLeft - Margin))
      if (side.contains("w")) {
        val wide = within(fromWidth - dx, Smallest, fromLeft + fromWidth - Margin)
        set("width", wide)
        set("left", fromLeft + fromWidth - wide)
      }
      if (side.contains("s")) set("height", math.max(Smallest, fromHeight + dy))
      if (side.contains("n")) {
        val high = math.max(Smallest, fromHeight - dy)
        set("height", high)
        set("top", fromTop + fromHeight - high)
      }
    }
  }
}

/** `Watch.Viewport`: how large the viewport of a table or a list is, and what of its `rows` is seen.
  *
  * A viewport that nobody gave a height is as high as all its rows. It does not scroll, something around it does, mostly
  * the window. The page hears of it as of one that is as high as the window and scrolled to where the window shows it, and
  * `scrollTo` scrolls what is around it. So such a list has the rows that are seen, like any other.
  *
  * What is seen stays in its place when rows come, go or turn out higher above it: most browsers do that by themselves
  * (`overflow-anchor`), one does not, and none for rows that something further out scrolls.
  */
private[remote] final class RowViewport(viewport: dom.html.Element, rows: dom.html.Element, tell: js.Array[Double] => Unit) extends Gesture {
  import Gesture.{exact, number, within}

  private var row: dom.html.Element | Null = null
  private var at                           = 0.0
  private var last                         = js.Array[Double]()

  /** What scrolls the rows if the viewport does not. */
  private var around: dom.Element | Null   = null

  private def topOf(element: dom.Element): Double = element.getBoundingClientRect().top

  /** Where the window, or what scrolls in it, begins to show the rows. */
  private def edge: Double =
    if (around == null) topOf(viewport)
    else if (around eq dom.document.documentElement) 0
    else math.max(0, topOf(around.nn))

  /** How much of the viewport is above that. */
  private def above: Double = within(edge - topOf(viewport), 0, viewport.clientHeight - dom.window.innerHeight)

  private def findAround(): Unit = {
    around = null
    if (viewport.clientHeight > dom.window.innerHeight && viewport.scrollHeight <= viewport.clientHeight + 1) {
      val root          = dom.document.documentElement
      var next: dom.Node = viewport.parentNode
      while (around == null) next match {
        case element: dom.Element if element ne root =>
          val overflow = dom.window.getComputedStyle(element).overflowY
          if ((overflow == "auto" || overflow == "scroll") && element.scrollHeight > element.clientHeight + 1) around = element
          else next = element.parentNode
        case _ => around = root
      }
    }
  }

  private def say(): Unit = {
    val shown = viewport.getBoundingClientRect()
    val next  = js.Array(
      exact(shown.width), exact(shown.height), viewport.clientWidth.toDouble,
      if (around == null) viewport.clientHeight.toDouble else dom.window.innerHeight,
      if (around == null) -1.0 else exact(above)
    )
    if (next.join() != last.join()) { last = next; tell(next) }
  }

  /** Where the row is that has to stay: in the list if the viewport scrolls, and on the screen if something else does. */
  private def placeOf(row: dom.Element): Double = if (around == null) topOf(row) - topOf(rows) else topOf(row)

  /** The first row that is seen, and where it is. */
  private def remember(): Unit = {
    val top  = edge
    var next = rows.firstElementChild
    row = null
    while (row == null && next != null) {
      if (next.getAttribute("aria-hidden") != "true" && next.getBoundingClientRect().bottom > top) {
        row = next.asInstanceOf[dom.html.Element]
        at = placeOf(next)
      }
      next = next.nextElementSibling
    }
  }

  private def stay(): Unit = if (row != null && row.nn.isConnected && (around != null || RowViewport.isAnchorNeeded)) {
    val distance = placeOf(row.nn) - at
    if (math.abs(distance) >= 0.5)
      if (around != null) { if (above > 0) scrollAround(distance) }
      else if (viewport.scrollTop > 0) viewport.scrollTop += distance
  }

  private def scrollAround(distance: Double): Unit = {
    val _ = around.asInstanceOf[js.Dynamic].scrollBy(js.Dynamic.literal(top = distance, behavior = "instant"))
  }

  private def look(): Unit = { say(); remember() }

  private val sizes = new dom.ResizeObserver((_, _) => { stay(); findAround(); look() })
  sizes.observe(viewport)
  sizes.observe(rows)
  onClose(sizes.disconnect())
  listen[dom.Event](dom.window, "resize") { _ => findAround(); look() }
  // Whatever scrolls: a `scroll` does not bubble, but is on its way down first.
  listen[dom.Event](dom.document, "scroll", useCapture = true) { event =>
    if (event.target.asInstanceOf[js.Any] eq viewport) remember()
    else if (around != null) look()
  }

  /** Has the browser show `top` first; `false` if the viewport scrolls by itself. */
  def scrollTo(top: Double): Boolean = {
    findAround()
    around != null && {
      if (math.abs(top - above) >= 0.5)
        scrollAround(topOf(viewport) + top - edge - number(dom.window.getComputedStyle(around.nn).getPropertyValue("scroll-padding-top"), 0))
      true
    }
  }
}

private[remote] object RowViewport {
  private lazy val isAnchorNeeded: Boolean =
    !js.Dynamic.global.CSS.supports("overflow-anchor", "auto").asInstanceOf[Boolean]
}

/** `Watch.NaturalWidth`: how wide a table's column has to be for what is in it, in the cells that there are. */
private[remote] object NaturalWidth {
  private final val Sample = 100

  def of(table: dom.html.Element, column: Int): Double = {
    // Of these cells the first, and what style they had.
    var cells = List.empty[(dom.html.Element, String)]
    var count = 0
    Gesture.all(table, s"[aria-colindex='$column'][role=columnheader][data-ui-column], [aria-colindex='$column'][role=gridcell]").foreach { cell =>
      if (count <= Sample && (cell.closest(".ui-table-view") eq table) && cell.getClientRects().length > 0 && !cell.classList.contains("ui-table-cell-empty")) {
        cells ::= (cell, cell.style.cssText)
        count += 1
      }
    }
    var widest = 0.0
    try {
      // All of them before the first is measured, so that the browser lays the table out once.
      cells.foreach { (cell, _) =>
        cell.style.setProperty("width", "max-content")
        cell.style.setProperty("min-width", "0px")
        cell.style.setProperty("max-width", "none")
      }
      cells.foreach { (cell, _) =>
        val css                          = dom.window.getComputedStyle(cell)
        def pixels(name: String): Double = Gesture.number(css.getPropertyValue(name), 0)
        val around                       =
          if (css.boxSizing == "border-box") 0.0
          else pixels("padding-left") + pixels("padding-right") + pixels("border-left-width") + pixels("border-right-width")
        widest = math.max(widest, math.ceil(pixels("width") + around))
      }
    } finally cells.foreach((cell, text) => cell.style.cssText = text)
    widest
  }
}
