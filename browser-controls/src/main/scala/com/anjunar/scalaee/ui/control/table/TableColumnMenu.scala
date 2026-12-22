package com.anjunar.scalaee.ui.control.table

import com.anjunar.scalaee.ui.browser.{EventRule, Keys, Rendering}
import com.anjunar.scalaee.ui.control.DomElements
import com.anjunar.scalaee.ui.html.ElementComponent
import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.ui.html.Button
import com.anjunar.scalaee.ui.html.Button.button
import com.anjunar.scalaee.property.{Equality, Property, Subscription}
import com.anjunar.scalaee.ui.viewport.{Overlay, Viewport}
import org.scalajs.dom
import java.util.concurrent.atomic.AtomicLong
import scala.scalajs.js

/** The table owns the menu lifetime; Viewport owns its overlay, anchoring and positioning. */
private[table] final class TableColumnMenu[S](table: TableView[S]) extends ElementComponent {
  override val tagName                                               = "div"
  private var trigger: Button                                        = null
  private var registration: Option[Viewport.OverlayConf]             = None
  private var ready                                                  = false
  private var entries                                                = Vector.empty[Button]
  // Changes that a handler makes are shown after it, the menu that it opens too: whoever hears of this one, hears of it
  // when the entries are there.
  private val opened = Property(false, Equality.never)
  private def element(component: AbstractComponent): dom.HTMLElement =
    DomElements.htmlElement(component).getOrElse(throw new IllegalStateException("The column menu is not in a browser."))

  /** Gives it the focus and brings it into sight. */
  private def focus(button: Button): Unit =
    if (table.isServed) { button.host.focus(); button.host.reveal() }
    else element(button).focus()

  private def focusEntry(index: Int): Unit = if (entries.nonEmpty) {
    val next = (index % entries.size + entries.size) % entries.size
    entries.zipWithIndex.foreach { (entry, i) =>
      entry.setAttribute("tabindex", if (i == next) "0" else "-1")
    }
    focus(entries(next))
  }

  private def close(returnFocus: Boolean): Unit = {
    val previous = registration
    registration = None
    previous.foreach(Viewport.closeOverlay)
    if (!trigger.isDisposed) {
      trigger.setAttribute("aria-expanded", "false")
      trigger.removeAttribute("aria-controls")
      if (returnFocus && ready) focus(trigger)
    }
  }

  private def open(last: Boolean = false): Unit = if (ready && table.allColumns.nonEmpty) {
    if (registration.isEmpty) {
      table.cancelColumnDrag()
      val isServed = table.isServed
      val width    = if (isServed) 240.0 else math.min(240.0, math.max(0.0, dom.window.innerWidth - 16.0))
      val menuId   = TableColumnMenu.nextId(!isServed)
      val conf     = new Viewport.OverlayConf(
        anchor = if (isServed) None else Some(element(trigger)),
        widthPx = Some(width),
        effectiveWidthProperty = Property(width),
        offsetXPx =
          if (isServed || table.directionProperty.get == TableDirection.RightToLeft) 0.0
          else element(trigger).getBoundingClientRect().width - width,
        body = (_: Overlay) ?=>
          {
            val popup = summon[Overlay]
            popup.addClass("ui-table-column-menu-panel")
            popup.setAttribute("dir", table.directionProperty.get.htmlValue)
            popup.setAttribute("role", "menu")
            popup.setAttribute("id", menuId)
            if (isServed) popup.setStyle("max-width", "calc(100vw - 16px)")
            popup.own(
              table.columnMenuTextProperty.observe(popup.setAttribute("aria-label", _))
            )
            entries = table.allColumns.zipWithIndex.map { (column, index) =>
              button(column.textProperty) {
                val item = summon[Button]
                item.addClass("ui-table-column-menu-item")
                item.setAttribute("type", "button")
                item.setAttribute("role", "menuitemcheckbox")
                item.own(column.textProperty.observe(item.setAttribute("aria-label", _)))
                item.setAttribute("tabindex", "-1")
                item.own(
                  column.visibleProperty.observe(value =>
                    item.setAttribute("aria-checked", value.toString)
                  )
                )
                item.onHandler("click") { event =>
                  event.stopPropagation()
                  if (table.canMoveColumns) column.visible = !column.visible
                }
                // Buttons supply native Enter/Space activation.
                item.onHandler("keydown", TableColumnMenu.Moves) { event =>
                  focusEntry(event.key match {
                    case "ArrowDown" => index + 1
                    case "ArrowUp"   => index - 1
                    case "Home"      => 0
                    case _           => entries.size - 1
                  })
                }
                item.onHandler("keydown", TableColumnMenu.Closes)(_ => close(true))
                // The native Tab action continues from the trigger. The browser of a page on a server would have done
                // it before the trigger has the focus: there the first Tab only closes the menu.
                item.onHandler("keydown", if (isServed) Keys("Tab").prevent else Keys("Tab"))(_ => close(true))
              }
            }
            if (isServed) {
              val outside = EventRule.any.ignoreInside(s"[id=$menuId], [aria-controls=$menuId]")
              List("pointerdown", "focusin").foreach(popup.onWindowHandler(_, outside)(_ => close(false)))
              popup.onWindowHandler("blur", EventRule.any)(_ => close(false))
              popup.own(Subscription.onClose(closed()))
            } else {
              val outside: js.Function1[dom.Event, Unit] = event =>
                event.target match {
                  case node: dom.Node
                      if !element(popup).contains(node) && !element(trigger).contains(node) =>
                    close(false)
                  case _ => ()
                }
              val blur: js.Function1[dom.Event, Unit] = _ => close(false)
              dom.document.addEventListener("pointerdown", outside, true)
              dom.document.addEventListener("focusin", outside)
              dom.window.addEventListener("blur", blur)
              popup.own(Subscription.onClose {
                dom.document.removeEventListener("pointerdown", outside, true)
                dom.document.removeEventListener("focusin", outside)
                dom.window.removeEventListener("blur", blur)
                closed()
              })
            }
          }
      )
      if (isServed) {
        conf.anchorHost = Some(trigger.host)
        conf.alignsEnd = table.directionProperty.get != TableDirection.RightToLeft
      }
      registration = Some(conf)
      try {
        Viewport.addOverlay(conf)(using this)
        trigger.setAttribute("aria-controls", menuId)
        trigger.setAttribute("aria-expanded", "true")
      } catch {
        case error: Throwable => close(false); throw error
      }
    }
    opened.set(last)
  }

  private def closed(): Unit = {
    entries = Vector.empty
    registration = None
    if (!trigger.isDisposed) {
      trigger.setAttribute("aria-expanded", "false")
      trigger.removeAttribute("aria-controls")
    }
  }

  override def compose(): Unit = DslLayer.render(this) {
    Viewport.requireCurrent(using this) // Fail at configuration, not at the first click.
    addClass("ui-table-column-menu")
    trigger = button(table.columnMenuTextProperty) {
      val control = summon[Button]
      control.addClass("ui-table-column-menu-button")
      control.setAttribute("type", "button")
      control.setAttribute("aria-haspopup", "menu")
      control.setAttribute("aria-expanded", "false")
      control.setAttribute("disabled", "")
      control.onHandler("click") { event =>
        event.stopPropagation()
        if (registration.nonEmpty) close(true) else open()
      }
      control.onHandler("keydown", Keys("ArrowDown", "ArrowUp").prevent)(event => open(event.key == "ArrowUp"))
      control.onHandler("keydown", Keys("Escape").prevent)(_ => close(true))
    }
    own(table.allColumnsProperty.onChange { (_, _) =>
      close(ready && registration.nonEmpty)
      if (ready) trigger.disabled = table.allColumns.isEmpty
    })
    own(table.directionProperty.onChange((_, _) => close(ready)))
    own(opened.onChange((_, last) => focusEntry(if (last) entries.size - 1 else 0)))
    own(Subscription.onClose { ready = false; close(false) })
    if (Rendering.isBrowser(using this)) Rendering.afterHydration {
      if (!isDisposed) { ready = true; trigger.disabled = table.allColumns.isEmpty }
    }(using this)
    else if (table.isServed) { ready = true; trigger.disabled = table.allColumns.isEmpty }
  }
}

private[table] object TableColumnMenu {
  private val Moves  = Keys("ArrowDown", "ArrowUp", "Home", "End").prevent
  private val Closes = Keys("Escape").prevent.stop

  private val sequence = new AtomicLong()
  def nextId(isBrowser: Boolean): String = {
    val id = s"ui-table-column-menu-${sequence.incrementAndGet()}"
    if (!isBrowser || dom.document.getElementById(id) == null) id else nextId(isBrowser)
  }
}
