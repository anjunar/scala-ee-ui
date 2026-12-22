package com.anjunar.scalaee.ui.control.table

import com.anjunar.scalaee.ui.html.Div
import com.anjunar.scalaee.ui.control.DomElements
import com.anjunar.scalaee.property.{ReadOnlyProperty, Subscriptions, Subscription}
import com.anjunar.scalaee.ui.browser.{EventRule, Keys}
import org.scalajs.dom
import scala.scalajs.js
import scala.util.control.NonFatal

/** Pointer capture owns only the gesture; Runtime owns the eventual component move. Sorting needs no
  * browser: a click on the header, or `Enter` and Space while it has the focus.
  */
private[table] final class TableColumnReorderGesture[S](
    table: TableView[S],
    column: TableColumn[S, ?],
    header: Div,
    sort: Boolean => Boolean,
    sortKeys: ReadOnlyProperty[EventRule],
    browser: Boolean
) extends Subscription {
  private var closed             = false
  private val subscriptions      = new Subscriptions()
  private var finish: () => Unit = () => ()
  private var suppressClick      = false
  header.setAttribute("tabindex", "0")
  header.setStyle("user-select", "none")
  header.setStyle("touch-action", "pan-y")
  header.classCondition(
    "ui-table-column-drop-before",
    table.columnDropMarker.map(_.contains(column -> true))
  )
  header.classCondition(
    "ui-table-column-drop-after",
    table.columnDropMarker.map(_.contains(column -> false))
  )
  subscriptions += (header.onDisposable("click") { event =>
    if (suppressClick) { event.preventDefault(); event.stopPropagation(); suppressClick = false }
    else if (!event.isPrevented && event.button <= 0) { val _ = sort(event.shift) }
  })
  subscriptions += (header.onDisposable("keydown", sortKeys) { event => val _ = sort(event.shift) })
  subscriptions += (column.reorderableProperty.onChange((_, _) => finish()))
  subscriptions += (table.visibleLeafColumns.onChange((_, _) => finish()))
  if (table.isServed) {
    // The browser of a page on a server does it by itself ([[Watch.Columns]]), but for what the keyboard says.
    header.setAttribute("data-ui-column", table.numberOf(column).toString)
    subscriptions += (column.reorderableProperty.observe { isReorderable =>
      if (isReorderable) header.setAttribute("data-ui-moves", "") else header.removeAttribute("data-ui-moves")
    })
    subscriptions += (header.onDisposable("keydown", TableColumnReorderGesture.MoveKeys) { event =>
      if (event.alt && event.shift && column.reorderable) moveBy(if (event.key == "ArrowLeft") -1 else 1)
    })
  }
  private def moveBy(distance: Int): Unit = {
    val _ = table.moveColumn(column, table.getVisibleLeafIndex(column) + table.horizontalColumnDelta(distance))
  }
  if (browser) {
    subscriptions += (header.onDisposable("keydown") { event =>
      event.raw match {
        case key: dom.KeyboardEvent
            if key.altKey && key.shiftKey &&
              (key.key == "ArrowLeft" || key.key == "ArrowRight") =>
          event.preventDefault()
          event.stopPropagation()
          if (column.reorderable) {
            finish()
            moveBy(if (key.key == "ArrowLeft") -1 else 1)
          }
        case _ => ()
      }
    })
    subscriptions += (header.onDisposable("lostpointercapture")(_ => finish()))
    subscriptions += (header.onDisposable("pointerdown") { event =>
      event.raw match {
        case pointer: dom.PointerEvent if pointer.button == 0 =>
          suppressClick = false
          if (column.reorderable && table.canMoveColumns) {
            event.preventDefault() // Retain focus and selection in an active cell editor.
            table.cancelColumnDrag()
            val pointerId                            = pointer.pointerId
            val startX                               = pointer.clientX
            val startY                               = pointer.clientY
            var dragging                             = false
            var boundary: Option[Int]                = None
            def update(next: dom.PointerEvent): Unit = {
              if (!table.canMoveColumns) finish()
              else {
                if (!dragging && math.hypot(next.clientX - startX, next.clientY - startY) >= 5) {
                  dragging = true
                  suppressClick = true
                  header.addClass("ui-table-column-dragging")
                }
                if (dragging) {
                  boundary = table.columnDropAt(next.clientX, next.clientY)
                  table.markColumnDrop(boundary)
                }
              }
            }
            val move: js.Function1[dom.PointerEvent, Unit] =
              next => if (next.pointerId == pointerId) { next.preventDefault(); update(next) }
            val up: js.Function1[dom.PointerEvent, Unit] = next =>
              if (next.pointerId == pointerId) {
                update(next)
                val target = if (dragging) boundary else None
                finish()
                target.foreach { index =>
                  val from = table.getVisibleLeafIndex(column)
                  if (column.reorderable)
                    table.moveColumn(column, if (index > from) index - 1 else index)
                }
              }
            val cancel: js.Function1[dom.PointerEvent, Unit] =
              next => if (next.pointerId == pointerId) finish()
            val blur: js.Function1[dom.Event, Unit]           = _ => finish()
            val escape: js.Function1[dom.KeyboardEvent, Unit] =
              key => if (key.key == "Escape") { key.preventDefault(); finish() }
            val element = DomElements.element(header).get
            dom.window.addEventListener("pointermove", move)
            dom.window.addEventListener("pointerup", up)
            dom.window.addEventListener("pointercancel", cancel)
            dom.window.addEventListener("blur", blur)
            dom.window.addEventListener("keydown", escape)
            finish = () => {
              finish = () => ()
              table.cancelColumnDrag = () => ()
              dom.window.removeEventListener("pointermove", move)
              dom.window.removeEventListener("pointerup", up)
              dom.window.removeEventListener("pointercancel", cancel)
              dom.window.removeEventListener("blur", blur)
              dom.window.removeEventListener("keydown", escape)
              header.removeClass("ui-table-column-dragging")
              table.markColumnDrop(None)
              try {
                if (element.hasPointerCapture(pointerId)) element.releasePointerCapture(pointerId)
              } catch { case NonFatal(_) => () }
            }
            table.cancelColumnDrag = () => finish()
            try element.setPointerCapture(pointerId)
            catch { case NonFatal(_) => () }
          }
        case _ => ()
      }
    })
  }
  def close(): Unit =
    if (!closed) {
      closed = true
      finish()
      subscriptions.close()
    }
  def isClosed: Boolean   = closed
  def skipPending(): Unit = ()
}

private[table] object TableColumnReorderGesture {
  val SortKeys: EventRule = Keys("Enter", " ").plain.noRepeat.onlySelf.prevent.stop

  /** With Alt and Shift. */
  val MoveKeys: EventRule = Keys("ArrowLeft", "ArrowRight").onlySelf
}
