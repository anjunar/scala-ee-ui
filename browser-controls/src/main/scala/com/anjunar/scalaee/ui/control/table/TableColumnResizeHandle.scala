package com.anjunar.scalaee.ui.control.table

import com.anjunar.scalaee.ui.browser.{Engine, Rendering}
import com.anjunar.scalaee.ui.html.ElementComponent
import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.ui.html.ClassDsl.addClass
import com.anjunar.scalaee.ui.html.EventDsl.on
import com.anjunar.scalaee.ui.control.DomElements
import com.anjunar.scalaee.property.Subscription
import org.scalajs.dom
import scala.scalajs.js
import scala.util.control.NonFatal

/** A separate hit target so resizing never bubbles into the header's sort action. */
private[table] final class TableColumnResizeHandle[S](
    table: TableView[S],
    column: TableColumn[S, ?]
) extends ElementComponent {
  override val tagName               = "div"
  private var finishDrag: () => Unit = () => ()

  override def compose(): Unit = DslLayer.render(this) {
    addClass("ui-table-column-resize-handle")
    setStyle("position", "absolute")
    own(table.directionProperty.observe {
      case TableDirection.LeftToRight =>
        setStyle("left", "auto")
        setStyle("right", "0")
      case TableDirection.RightToLeft =>
        setStyle("left", "0")
        setStyle("right", "auto")
    })
    own(table.directionProperty.onChange((_, _) => finishDrag()))
    setStyle("top", "0")
    setStyle("bottom", "0")
    setStyle("width", "8px")
    setStyle("cursor", "col-resize")
    setStyle("touch-action", "none")
    setStyle("user-select", "none")
    setAttribute("role", "separator")
    setAttribute("aria-orientation", "vertical")
    setAttribute("tabindex", "0")
    own(
      column.textProperty.observe(text => if (isBound) setAttribute("aria-label", s"Resize $text"))
    )
    own(
      column.widthProperty.observe(width =>
        if (isBound) setAttribute("aria-valuenow", Engine.number(width))
      )
    )
    def updateBounds(): Unit = {
      if (isBound) {
        val spec = column.widthSpec(column.prefWidth)
        setAttribute("aria-valuemin", Engine.number(spec.minimum))
        setAttribute("aria-valuemax", Engine.number(spec.maximum))
      }
    }
    own(column.minWidthProperty.observe(_ => updateBounds()))
    own(column.maxWidthProperty.observe(_ => updateBounds()))
    own(column.resizableProperty.observe { enabled =>
      if (isBound) setStyle("display", if (enabled) "block" else "none")
      if (!enabled) finishDrag()
    })
    own(table.columnResizePolicyProperty.onChange((_, _) => finishDrag()))
    own(Subscription.onClose(finishDrag()))
    on("click") { event => event.preventDefault(); event.stopPropagation() }
    on("dblclick") { event =>
      event.preventDefault()
      event.stopPropagation()
      finishDrag()
      table.autoFitColumn(column)
    }
    own(onKeydown(Seq("Enter", "ArrowLeft", "ArrowRight", "Shift+ArrowLeft", "Shift+ArrowRight")) { event =>
      val key = event.details
      key.key match {
        case "Enter" =>
          event.preventDefault()
          event.stopPropagation()
          finishDrag()
          table.autoFitColumn(column)
        case "ArrowLeft" | "ArrowRight" =>
          event.preventDefault()
          event.stopPropagation()
          val step = if (key.shift) 1.0 else 10.0
          table.resizeColumn(
            column,
            table.horizontalResizeDelta(if (key.key == "ArrowLeft") -step else step)
          )
        case _ => ()
      }
    })
    if (Rendering.isBrowser(using this)) {
      on("lostpointercapture")(_ => finishDrag())
      on("pointerdown") { event =>
        event.raw match {
          case pointer: dom.PointerEvent if pointer.button == 0 && column.resizable =>
            event.preventDefault()
            event.stopPropagation()
            finishDrag()
            val pointerId                                  = pointer.pointerId
            val startX                                     = pointer.clientX
            val startWidth                                 = column.width
            val move: js.Function1[dom.PointerEvent, Unit] = next =>
              if (next.pointerId == pointerId) {
                next.preventDefault()
                table.resizeColumn(
                  column,
                  startWidth + table.horizontalResizeDelta(next.clientX - startX) - column.width
                )
              }
            val up: js.Function1[dom.PointerEvent, Unit] =
              next => if (next.pointerId == pointerId) finishDrag()
            val blur: js.Function1[dom.Event, Unit] = _ => finishDrag()
            dom.window.addEventListener("pointermove", move)
            dom.window.addEventListener("pointerup", up)
            dom.window.addEventListener("pointercancel", up)
            dom.window.addEventListener("blur", blur)
            val element = DomElements.element(this)
            finishDrag = () => {
              finishDrag = () => ()
              dom.window.removeEventListener("pointermove", move)
              dom.window.removeEventListener("pointerup", up)
              dom.window.removeEventListener("pointercancel", up)
              dom.window.removeEventListener("blur", blur)
              element.foreach { node =>
                try { if (node.hasPointerCapture(pointerId)) node.releasePointerCapture(pointerId) }
                catch { case NonFatal(_) => () }
              }
            }
            element.foreach { node =>
              try node.setPointerCapture(pointerId)
              catch { case NonFatal(_) => () }
            }
          case _ => ()
        }
      }
    }
  }
}
