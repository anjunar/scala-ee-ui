package com.anjunar.scalaee.ui.control.table

import com.anjunar.scalaee.ui.browser.{Rendering, UiEvent}
import com.anjunar.scalaee.ui.control.DomElements
import com.anjunar.scalaee.ui.html.ElementComponent
import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.ui.html.Button
import com.anjunar.scalaee.ui.html.Button.button
import com.anjunar.scalaee.property.{Subscription, Property}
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
  private def element(component: AbstractComponent): dom.HTMLElement =
    DomElements.htmlElement(component).getOrElse(throw new IllegalStateException("The column menu is not in a browser."))

  // Where the page is on a server, the window's edges are the browser's to mind (`Overlay`).
  private def isHere: Boolean      = Rendering.isBrowser(using this)
  private def widthOfPopup: Double =
    if (isHere) math.min(240.0, math.max(0.0, dom.window.innerWidth - 16.0)) else 240.0
  private def widthOfTrigger: Double =
    if (isHere) element(trigger).getBoundingClientRect().width else trigger.host.view.fold(0.0)(_.clientWidth)

  private def focusEntry(index: Int): Unit = if (entries.nonEmpty) {
    val next = (index % entries.size + entries.size) % entries.size
    entries.zipWithIndex.foreach { (entry, i) =>
      entry.setAttribute("tabindex", if (i == next) "0" else "-1")
    }
    entries(next).focus()
  }

  private def close(returnFocus: Boolean): Unit = {
    val previous = registration
    registration = None
    previous.foreach(Viewport.closeOverlay)
    if (!trigger.isDisposed) {
      trigger.setAttribute("aria-expanded", "false")
      trigger.removeAttribute("aria-controls")
      if (returnFocus && ready) trigger.focus()
    }
  }

  private def open(last: Boolean = false): Unit = if (ready && table.allColumns.nonEmpty) {
    if (registration.isEmpty) {
      table.cancelColumnDrag()
      val width  = widthOfPopup
      val menuId = TableColumnMenu.nextId()(using this)
      val conf   = new Viewport.OverlayConf(
        anchor = DomElements.htmlElement(trigger),
        widthPx = Some(width),
        effectiveWidthProperty = Property(width),
        offsetXPx =
          if (table.directionProperty.get == TableDirection.RightToLeft) 0.0
          else widthOfTrigger - width,
        body = (_: Overlay) ?=>
          {
            val popup = summon[Overlay]
            popup.addClass("ui-table-column-menu-panel")
            popup.setAttribute("dir", table.directionProperty.get.htmlValue)
            popup.setAttribute("role", "menu")
            popup.setAttribute("id", menuId)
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
                item.own(item.onKeydown(TableColumnMenu.itemKeys) { event =>
                  event.details.key match {
                    case "ArrowDown" => event.preventDefault(); focusEntry(index + 1)
                    case "ArrowUp"   => event.preventDefault(); focusEntry(index - 1)
                    case "Home"      => event.preventDefault(); focusEntry(0)
                    case "End"       => event.preventDefault(); focusEntry(entries.size - 1)
                    case "Escape"    =>
                      event.preventDefault(); event.stopPropagation(); close(true)
                    case "Tab" =>
                      close(true) // Let the native Tab action continue from the trigger.
                    case _ => () // Buttons supply native Enter/Space activation.
                  }
                })
              }
            }
            // The entries are in the document once the overlay is, which is after the event that opens it.
            popup.own(popup.host.onFrame(() => focusEntry(if (last) entries.size - 1 else 0)))
            popup.own(if (isHere) onLeavingDocument(popup) else onLeavingPage(popup))
            popup.own(Subscription.onClose {
              entries = Vector.empty
              registration = None
              if (!trigger.isDisposed) {
                trigger.setAttribute("aria-expanded", "false")
                trigger.removeAttribute("aria-controls")
              }
            })
          }
      )
      conf.anchorComponent = Some(trigger)
      registration = Some(conf)
      try {
        Viewport.addOverlay(conf)(using this)
        trigger.setAttribute("aria-controls", menuId)
        trigger.setAttribute("aria-expanded", "true")
      } catch {
        case error: Throwable => close(false); throw error
      }
    } else focusEntry(if (last) entries.size - 1 else 0)
  }

  private def onLeavingDocument(popup: Overlay): Subscription = {
    val outside: js.Function1[dom.Event, Unit] = event =>
      event.target match {
        case node: dom.Node if !element(popup).contains(node) && !element(trigger).contains(node) => close(false)
        case _                                                                                  => ()
      }
    val blur: js.Function1[dom.Event, Unit] = _ => close(false)
    dom.document.addEventListener("pointerdown", outside, true)
    dom.document.addEventListener("focusin", outside)
    dom.window.addEventListener("blur", blur)
    Subscription.onClose {
      dom.document.removeEventListener("pointerdown", outside, true)
      dom.document.removeEventListener("focusin", outside)
      dom.window.removeEventListener("blur", blur)
    }
  }

  /** The same for a page on a server, which hears of what happens in the page. */
  private def onLeavingPage(popup: Overlay): Subscription = {
    val page                       = Viewport.requireCurrent(using this)
    def outside(event: UiEvent): Unit =
      if (event.pathTo(popup.host).isEmpty && event.pathTo(trigger.host).isEmpty) close(false)
    // A cell keeps its click to itself, and takes the focus.
    val click = page.onDisposable("click")(outside)
    val focus = page.onDisposable("focusin")(outside)
    Subscription.onClose {
      click.close()
      focus.close()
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
      control.own(control.onKeydown(Seq("ArrowDown", "ArrowUp", "Escape")) { event =>
        event.details.key match {
          case key @ ("ArrowDown" | "ArrowUp") => event.preventDefault(); open(key == "ArrowUp")
          case "Escape"                        => event.preventDefault(); close(true)
          case _                               => ()
        }
      })
      if (Rendering.isRemote(using control)) control.own(control.host.onResize(() => ())) // `widthOfTrigger`
    }
    own(table.allColumnsProperty.onChange { (_, _) =>
      close(ready && registration.nonEmpty)
      if (ready) trigger.disabled = table.allColumns.isEmpty
    })
    own(table.directionProperty.onChange((_, _) => close(ready)))
    own(Subscription.onClose { ready = false; close(false) })
    if (Rendering.isLive(using this)) Rendering.afterHydration {
      if (!isDisposed) { ready = true; trigger.disabled = table.allColumns.isEmpty }
    }(using this)
  }
}

private[table] object TableColumnMenu {
  private val sequence = new AtomicLong()
  // With the page on a server Tab leads back to the trigger, and the next one on from it.
  private val itemKeys = Seq("ArrowDown", "ArrowUp", "Home", "End", "Escape", "Tab", "Shift+Tab")

  def nextId()(using AbstractComponent): String = {
    val id = s"ui-table-column-menu-${sequence.incrementAndGet()}"
    if (Rendering.isBrowser && dom.document.getElementById(id) != null) nextId() else id
  }
}
