package com.anjunar.scalaee.ui.viewport

import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.html.ClassDsl.{classIf, classes}
import com.anjunar.scalaee.ui.dsl.DslLayer.{child, render, renderInto}
import com.anjunar.scalaee.ui.html.EventDsl
import com.anjunar.scalaee.ui.html.EventDsl.*
import com.anjunar.scalaee.ui.html.StyleDsl.*
import com.anjunar.scalaee.ui.html.Button.{button, buttonType}
import com.anjunar.scalaee.ui.html.Div
import com.anjunar.scalaee.ui.html.Div.div
import com.anjunar.scalaee.ui.html.TextComponent.text
import com.anjunar.scalaee.ui.browser.UiEvent
import com.anjunar.scalaee.ui.browser.{DomNodes, EventRule, Rendering, Watch, WindowPlace}
import com.anjunar.scalaee.ui.html.ElementComponent
import com.anjunar.scalaee.property.Subscription
import org.scalajs.dom

import scala.compiletime.uninitialized
import scala.scalajs.js

final class Window(conf: Viewport.WindowConf) extends ElementComponent {
  val tagName = "div"

  private var containerHost: Div                      = uninitialized
  private var activeResizeCleanup: Option[() => Unit] = None
  private var activeDragCleanup: Option[() => Unit]   = None

  override def compose(): Unit = {
    given AbstractComponent = this

    render(this) {
      addClass("ui-window")
      if (conf.resizable && !conf.autoHeight) addClass("ui-window--resizable")
      if (!conf.mobileSheet) addClass("ui-window--floating")
      if (conf.autoHeight) addClass("ui-window--auto-height")
      classIf("is-hidden", conf.visible.map(!_))

      style {
        position = "absolute"
        left = conf.leftPx.map(px => s"${px.round}px")
        top = conf.topPx.map(px => s"${px.round}px")
        width = conf.widthProperty.map(px => s"${px.round}px")
        if (conf.autoHeight) height = "auto"
        else height = conf.heightProperty.map(px => s"${px.round}px")
        zIndex = conf.zIndex.map(_.toString)
      }

      // Activate before a descendant's click handler can open another window. A bubbling click
      // would otherwise bring this parent back over the window that was just created.
      on("pointerdown") { _ => Viewport.touchWindow(conf) }
      // Where the focus is, the keys are: a page on a server need not hear of each.
      if (!isServed) on("keydown") { _ => Viewport.touchWindow(conf) }
      on("focusin") { _ => Viewport.touchWindow(conf) }
      onClick { _ => conf.onClick.foreach(_(this)) }

      div {
        classes = Seq("ui-window__surface")

        div {
          classes = Seq("ui-window__header")
          letFingersDrag()

          if (!isServed) on("pointerdown") { event =>
            startDrag(event)
          }

          div {
            classes = Seq("ui-window__title")
            text(conf.title) {}
          }

          div {
            classes = Seq("ui-window__actions")

            button("close") {
              classes = Seq("material-icons", "ui-window__chrome-button")
              buttonType("button")

              on("click", EventRule.stop) { _ =>
                conf.onClose.foreach(_(this))
                conf.closeBehavior match {
                  case Viewport.WindowCloseBehavior.Remove => Viewport.closeWindow(conf)
                  case Viewport.WindowCloseBehavior.Hide   => Viewport.hideWindow(conf)
                }
              }
            }
          }
        }

        containerHost = div {
          classes = Seq("ui-window__container")
        }
      }

      if (conf.resizable && !conf.autoHeight) {
        Seq(
          ("n", 0, -1),
          ("ne", 1, -1),
          ("e", 1, 0),
          ("se", 1, 1),
          ("s", 0, 1),
          ("sw", -1, 1),
          ("w", -1, 0),
          ("nw", -1, -1)
        ).foreach { case (name, horizontal, vertical) =>
          div {
            classes = Seq("ui-window__handle", s"ui-window__handle--$name")
            letFingersDrag()
            if (!isServed) on("pointerdown") { event => startResize(event, horizontal, vertical) }
          }
        }
      }
    }

    renderInto(containerHost) {
      conf.body
    }
  }

  override def afterCompose(): Unit =
    if (Rendering.isBrowser(using this)) {
      val reposition: js.Function1[dom.Event, Unit] = _ => keepInsideViewport()
      keepInsideViewport()
      dom.window.addEventListener("resize", reposition)
      val sizeObserver =
        if (conf.autoHeight) element match {
          case Some(element) =>
            val observer = new dom.ResizeObserver((_, _) => positionMeasured(element))
            observer.observe(element)
            positionMeasured(element)
            Some(observer)
          case None => None
        }
        else None
      own(Subscription.onClose {
        dom.window.removeEventListener("resize", reposition)
        sizeObserver.foreach(_.disconnect())
        stopResize()
        stopDrag()
      })
    } else if (isServed) {
      own(Subscription.onClose { placing.close(); conf.place = _ => () })
      conf.place = letBrowserPlace
      letBrowserPlace(conf.leftPx.get)
    }

  /** A finger here moves the window. Else the browser takes it for one that scrolls the page. */
  private def letFingersDrag()(using part: Div): Unit = part.setStyle("touch-action", "none")

  /** Whether the page runs on a server and a browser shows it, which then moves the window by itself. */
  private lazy val isServed: Boolean = !Rendering.isBrowser(using this) && Rendering.isLive(using this)

  private var placing: Subscription = Subscription.empty

  /** The browser places the window, keeps it in sight and lets the user move it, and tells where it is by then. */
  private def letBrowserPlace(offset: Double): Unit = {
    def flag(is: Boolean): Double = if (is) 1.0 else 0.0
    placing.close()
    placing = host.watch(
      Watch.Window,
      Nil,
      List(flag(!conf.userPositioned), flag(conf.placement == Viewport.WindowPlacement.Centered), offset, flag(conf.autoHeight))
    ) { told =>
      environment.dispatch {
        // The browser shows them already.
        List("left", "top", "width", "height").zip(told).foreach { (name, length) =>
          if (name != "height" || !conf.autoHeight) host.showsStyle(name, s"${length.round}px")
        }
        conf.leftPx.set(told(0))
        conf.topPx.set(told(1))
        conf.widthProperty.set(told(2))
        if (!conf.autoHeight) conf.heightProperty.set(told(3))
        if (told(4) != 0) conf.userPositioned = true
      }
    }
  }

  // The window's element in a browser render; none on a server.
  private def element: Option[dom.HTMLElement] =
    DomNodes.option(host).collect { case element: dom.HTMLElement => element }

  private def positionMeasured(element: dom.HTMLElement): Unit =
    Viewport.positionMeasuredWindow(
      conf,
      element.offsetWidth.toDouble,
      element.offsetHeight.toDouble
    )

  private def viewportWidth: Double =
    element match {
      case Some(element) =>
        element.offsetParent match {
          case parent: dom.HTMLElement if parent.clientWidth > 0 => parent.clientWidth.toDouble
          case _                                                 => dom.window.innerWidth.toDouble
        }
      case None => dom.window.innerWidth.toDouble
    }

  /** After a browser resize: the viewport clamps to its visible area, for every placement. An
    * auto-height window is measured first, since its height is the content's.
    */
  private def keepInsideViewport(): Unit =
    if (conf.autoHeight) element.foreach(positionMeasured)
    else Viewport.constrainWindow(conf)

  private def stopResize(): Unit = {
    val cleanup = activeResizeCleanup
    activeResizeCleanup = None
    cleanup.foreach(_())
  }

  private def stopDrag(): Unit = {
    val cleanup = activeDragCleanup
    activeDragCleanup = None
    cleanup.foreach(_())
  }

  private def startResize(event: UiEvent, horizontal: Int, vertical: Int): Unit =
    event.raw match {
      case pointer: dom.PointerEvent if pointer.button == 0 =>
        stopResize()
        event.preventDefault()
        event.stopPropagation()
        Viewport.touchWindow(conf)

        val startX      = pointer.clientX.toDouble
        val startY      = pointer.clientY.toDouble
        val startLeft   = conf.leftPx.get
        val startTop    = conf.topPx.get
        val startWidth  = conf.widthProperty.get.min(WindowPlace.Widest).min(viewportWidth - 2 * WindowPlace.Margin)
        val startHeight = conf.heightProperty.get.min(WindowPlace.Highest)
        val pointerId   = pointer.pointerId

        val moveListener: js.Function1[dom.PointerEvent, Unit] = next =>
          if (next.pointerId == pointerId) {
            val dx    = next.clientX.toDouble - startX
            val dy    = next.clientY.toDouble - startY
            val width = horizontal match {
              case -1 => (startWidth - dx).max(WindowPlace.Smallest).min(startLeft + startWidth - WindowPlace.Margin)
              case 1  => (startWidth + dx).max(WindowPlace.Smallest).min(viewportWidth - startLeft - WindowPlace.Margin)
              case _  => startWidth
            }
            val height = vertical match {
              case -1 => (startHeight - dy).max(WindowPlace.Smallest)
              case 1  => (startHeight + dy).max(WindowPlace.Smallest)
              case _  => startHeight
            }
            if (horizontal != 0) {
              conf.widthProperty.set(width)
              if (horizontal < 0) conf.leftPx.set(startLeft + startWidth - width)
            }
            if (vertical != 0) {
              conf.heightProperty.set(height)
              if (vertical < 0) conf.topPx.set(startTop + startHeight - height)
            }
          }

        val finishListener: js.Function1[dom.PointerEvent, Unit] = next =>
          if (next.pointerId == pointerId) stopResize()

        dom.window.addEventListener("pointermove", moveListener)
        dom.window.addEventListener("pointerup", finishListener)
        dom.window.addEventListener("pointercancel", finishListener)
        activeResizeCleanup = Some(() => {
          dom.window.removeEventListener("pointermove", moveListener)
          dom.window.removeEventListener("pointerup", finishListener)
          dom.window.removeEventListener("pointercancel", finishListener)
        })
      case _ => ()
    }

  private def startDrag(event: UiEvent): Unit =
    event.raw match {
      case pointer: dom.PointerEvent
          if pointer.button == 0 &&
            (pointer.target match {
              case element: dom.Element => element.closest("button") == null
              case _                    => true
            }) =>
        stopDrag()
        event.preventDefault()
        Viewport.touchWindow(conf)

        val startX      = pointer.clientX.toDouble
        val startY      = pointer.clientY.toDouble
        val initialLeft = conf.leftPx.get
        val initialTop  = conf.topPx.get
        val pointerId   = pointer.pointerId

        val moveListener: js.Function1[dom.PointerEvent, Unit] = next =>
          if (next.pointerId == pointerId) {
            conf.userPositioned = true
            conf.leftPx.set(initialLeft + next.clientX.toDouble - startX)
            conf.topPx.set(initialTop + next.clientY.toDouble - startY)
            if (conf.autoHeight) element.foreach(positionMeasured)
            else Viewport.constrainWindow(conf)
          }

        val finishListener: js.Function1[dom.PointerEvent, Unit] = next =>
          if (next.pointerId == pointerId) stopDrag()

        dom.window.addEventListener("pointermove", moveListener)
        dom.window.addEventListener("pointerup", finishListener)
        dom.window.addEventListener("pointercancel", finishListener)
        activeDragCleanup = Some(() => {
          dom.window.removeEventListener("pointermove", moveListener)
          dom.window.removeEventListener("pointerup", finishListener)
          dom.window.removeEventListener("pointercancel", finishListener)
        })
      case _ =>
        ()
    }
}

object Window {
  def window(conf: Viewport.WindowConf)(using AbstractComponent): Window =
    child(new Window(conf)) {}
}
