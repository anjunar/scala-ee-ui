package com.anjunar.scalaee.ui.viewport

import com.anjunar.scalaee.ui.component.{AbstractComponent, AbstractCustomComponent}
import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.ui.html.EventDsl.onClick
import com.anjunar.scalaee.ui.html.StyleDsl.*
import com.anjunar.scalaee.ui.browser.{DomNodes, Rendering}
import com.anjunar.scalaee.ui.html.ElementComponent
import com.anjunar.scalaee.property.{Subscription, Property, ReadOnlyProperty}
import org.scalajs.dom

import scala.scalajs.js

final class Overlay private[viewport] (conf: Viewport.OverlayConf) extends ElementComponent {
  override val tagName: String = "div"

  def effectiveWidthProperty: ReadOnlyProperty[Double] = conf.effectiveWidthProperty

  override def compose(): Unit =
    DslLayer.render(this) {
      addClass("scalajs-ui-viewport-overlay")
      style {
        zIndex = conf.zIndex.toString
      }
      onClick(_.stopPropagation())
      conf.body(using this)
    }

  override def afterCompose(): Unit =
    if (Rendering.isBrowser(using this)) {
      (conf.anchor, DomNodes.option(host)) match {
        case (Some(anchor), Some(element: dom.HTMLElement)) => own(followAnchor(element, anchor))
        case _                                               => ()
      }
    } else if (Rendering.isRemote(using this)) conf.anchorComponent.foreach(anchor => own(placeAtAnchor(anchor)))

  /** The place of an overlay whose page lives on a server (16.4), where nothing can be measured: the browser is told the
    * rules of [[followAnchor]] in CSS and follows the anchor itself. The width is known to the browser alone.
    */
  private def placeAtAnchor(anchor: ElementComponent): Subscription = {
    val name = s"--ui-${conf.id}"
    anchor.setStyle("anchor-name", name)
    setStyle("position", "fixed")
    setStyle("position-anchor", name)
    // Within the window's edges, as far as the width is known.
    val margin = s"${conf.marginViewportPx}px"
    val left   = s"calc(anchor(left) + ${conf.offsetXPx}px)"
    setStyle(
      "left",
      conf.widthPx match {
        case Some(width) => s"max($margin, min($left, calc(100vw - ${width + conf.marginViewportPx}px)))"
        case None        => s"max($margin, $left)"
      }
    )
    setStyle("top", s"calc(anchor(bottom) + ${conf.offsetYPx}px)")
    setStyle("right", "auto")
    setStyle("bottom", "auto")
    if (conf.flipY) setStyle("position-try-fallbacks", "flip-block")
    conf.widthPx match {
      case Some(width) => setStyle("width", s"${width}px")
      case None        => setStyle("min-width", "anchor-size(width)")
    }
    conf.minWidthPx.foreach(width => setStyle("min-width", s"${width}px"))
    conf.maxHeightPx.foreach(height => setStyle("max-height", s"${height}px"))
    Subscription.onClose { if (!anchor.isDisposed) anchor.removeStyle("anchor-name") }
  }

  private def followAnchor(
      overlayElement: dom.HTMLElement,
      anchorElement: dom.HTMLElement
  ): Subscription = {
    var disposed                    = false
    var animationFrame: Option[Int] = None

    def applyPosition(): Unit = {
      if (disposed) return

      val anchorRect     = anchorElement.getBoundingClientRect()
      val viewportWidth  = dom.window.innerWidth.toDouble
      val viewportHeight = dom.window.innerHeight.toDouble
      val resolvedWidth  = conf.widthPx.getOrElse(anchorRect.width)
      conf.effectiveWidthProperty.set(resolvedWidth)

      val desiredLeft = anchorRect.left + conf.offsetXPx
      val minLeft     = conf.marginViewportPx
      val maxLeft     = viewportWidth - resolvedWidth - conf.marginViewportPx
      val left        =
        if (maxLeft <= minLeft) minLeft
        else desiredLeft.max(minLeft).min(maxLeft)

      val measuredHeight =
        Option
          .when(overlayElement.offsetHeight > 0)(overlayElement.offsetHeight.toDouble)
          .getOrElse(0.0)
      val belowTop     = anchorRect.bottom + conf.offsetYPx
      val aboveTop     = anchorRect.top - measuredHeight - conf.offsetYPx
      val preferredTop =
        if (conf.flipY && measuredHeight > 0) {
          val spaceBelow = viewportHeight - belowTop - conf.marginViewportPx
          val spaceAbove = anchorRect.top - conf.marginViewportPx
          if (spaceBelow < measuredHeight && spaceAbove > spaceBelow) aboveTop else belowTop
        } else belowTop
      val top =
        Overlay.clampTop(preferredTop, measuredHeight, viewportHeight, conf.marginViewportPx)

      overlayElement.style.left = s"${left}px"
      overlayElement.style.top = s"${top}px"

      conf.widthPx match {
        case Some(width) =>
          overlayElement.style.width = s"${width}px"
          overlayElement.style.removeProperty("min-width")
        case None =>
          overlayElement.style.removeProperty("width")
          overlayElement.style.minWidth = s"${resolvedWidth}px"
      }
      conf.minWidthPx.foreach(width => overlayElement.style.minWidth = s"${width}px")
      conf.maxHeightPx match {
        case Some(height) => overlayElement.style.maxHeight = s"${height}px"
        case None         => overlayElement.style.removeProperty("max-height")
      }
    }

    def schedulePosition(): Unit =
      if (!disposed && animationFrame.isEmpty) {
        animationFrame = Some(
          dom.window.requestAnimationFrame { _ =>
            animationFrame = None
            applyPosition()
          }
        )
      }

    val reposition: js.Function1[dom.Event, Unit] = _ => schedulePosition()

    // Position immediately so the initial layout does not wait for a frame. Subsequent changes
    // are event-driven; scroll is captured on the document because the anchor may live in a
    // scrollable element rather than in the window itself. The overlay's own size is content, so
    // it is observed: the first measurement happens before the content has laid out.
    applyPosition()
    dom.window.addEventListener("resize", reposition)
    dom.window.addEventListener("scroll", reposition)
    dom.document.addEventListener("scroll", reposition, true)
    val sizeObserver = new dom.ResizeObserver((_, _) => schedulePosition())
    sizeObserver.observe(overlayElement)

    Subscription.onClose {
      disposed = true
      animationFrame.foreach(dom.window.cancelAnimationFrame)
      sizeObserver.disconnect()
      dom.window.removeEventListener("resize", reposition)
      dom.window.removeEventListener("scroll", reposition)
      dom.document.removeEventListener("scroll", reposition, true)
    }
  }
}

object Overlay {

  /** The top edge that keeps an overlay of `height` inside the viewport: never above the margin,
    * and only as far down as its bottom edge still fits. Too tall for the viewport, it sits at the
    * margin and overflows at the bottom, where it can scroll.
    */
  private[viewport] def clampTop(
      preferred: Double,
      height: Double,
      viewportHeight: Double,
      margin: Double
  ): Double = {
    val maximum = math.max(margin, viewportHeight - height - margin)
    preferred.max(margin).min(maximum)
  }

  def overlay(
      body: Overlay ?=> Unit
  )(using AbstractComponent): AbstractComponent =
    register(None, body)

  def overlay(widthPx: Double)(
      body: Overlay ?=> Unit
  )(using AbstractComponent): AbstractComponent =
    register(Some(widthPx), body)

  def overlay(widthPx: Option[Double])(
      body: Overlay ?=> Unit
  )(using AbstractComponent): AbstractComponent =
    register(widthPx, body)

  def effectiveWidth(using overlay: Overlay): ReadOnlyProperty[Double] =
    overlay.effectiveWidthProperty

  private[viewport] def render(conf: Viewport.OverlayConf)(using AbstractComponent): Overlay =
    DslLayer.child(new Overlay(conf)) {}

  private def register(
      widthPx: Option[Double],
      body: Overlay ?=> Unit
  )(using AbstractComponent): AbstractComponent =
    DslLayer.child(new OverlayRegistration(widthPx, body)) {}

  private final class OverlayRegistration(
      widthPx: Option[Double],
      body: Overlay ?=> Unit
  ) extends AbstractCustomComponent {
    override def compose(): Unit = {
      // The anchor is the nearest element above the registration (1.x `Runtime.nearestPhysicalParent`).
      val above = Iterator
        .iterate(parent)(_.flatMap(_.parent))
        .takeWhile(_.nonEmpty)
        .flatten
        .collectFirst { case element: ElementComponent => element }
      val anchor = above
        .flatMap(element => DomNodes.option(element.host))
        .collect { case element: dom.HTMLElement => element }
      val initialWidth = widthPx.orElse(anchor.map(_.getBoundingClientRect().width)).getOrElse(0.0)
      val registration = new Viewport.OverlayConf(
        anchor = anchor,
        body = body,
        widthPx = widthPx,
        effectiveWidthProperty = Property(initialWidth)
      )
      registration.anchorComponent = above
      Viewport.addOverlay(registration)(using this)
      own(Subscription.onClose(Viewport.closeOverlay(registration)))
    }
  }
}
