package com.anjunar.scalaee.ui.viewport

import com.anjunar.scalaee.ui.component.{AbstractComponent, AbstractCustomComponent}
import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.ui.html.EventDsl.declare
import com.anjunar.scalaee.ui.html.StyleDsl.*
import com.anjunar.scalaee.ui.browser.{AnchorPlace, DomNodes, EventRule, Rendering, Watch}
import com.anjunar.scalaee.ui.html.ElementComponent
import com.anjunar.scalaee.property.{Subscription, Property, ReadOnlyProperty}
import org.scalajs.dom

final class Overlay private[viewport] (conf: Viewport.OverlayConf) extends ElementComponent {
  override val tagName: String = "div"

  def effectiveWidthProperty: ReadOnlyProperty[Double] = conf.effectiveWidthProperty

  override def compose(): Unit =
    DslLayer.render(this) {
      addClass("scalajs-ui-viewport-overlay")
      style {
        zIndex = conf.zIndex.toString
      }
      declare("click", EventRule.stop)
      conf.body(using this)
    }

  override def afterCompose(): Unit =
    if (Rendering.isBrowser(using this)) {
      (conf.anchor, DomNodes.option(host)) match {
        case (Some(anchor), Some(element: dom.HTMLElement)) => own(place.follow(element, anchor)(conf.effectiveWidthProperty.set))
        case _                                               => ()
      }
    } else if (conf.anchorHost.nonEmpty)
      own(host.watch(Watch.Anchor, conf.anchorHost.toList, place.numbers) { told =>
        environment.dispatch(conf.effectiveWidthProperty.set(told(0)))
      })

  private def place: AnchorPlace = {
    def orAbsent(length: Option[Double]): Double = length.getOrElse(AnchorPlace.Absent)
    new AnchorPlace(
      orAbsent(conf.widthPx),
      conf.offsetXPx,
      conf.offsetYPx,
      orAbsent(conf.minWidthPx),
      orAbsent(conf.maxHeightPx),
      conf.marginViewportPx,
      conf.flipY,
      conf.alignsEnd
    )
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
  ): Double = AnchorPlace.clampTop(preferred, height, viewportHeight, margin)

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
      val around = Iterator
        .iterate(parent)(_.flatMap(_.parent))
        .takeWhile(_.nonEmpty)
        .flatten
        .collectFirst { case element: ElementComponent => element.host }
      val anchor = around
        .flatMap(DomNodes.option)
        .collect { case element: dom.HTMLElement => element }
      val initialWidth = widthPx.orElse(anchor.map(_.getBoundingClientRect().width)).getOrElse(0.0)
      val registration = new Viewport.OverlayConf(
        anchor = anchor,
        body = body,
        widthPx = widthPx,
        effectiveWidthProperty = Property(initialWidth)
      )
      registration.anchorHost = around
      Viewport.addOverlay(registration)(using this)
      own(Subscription.onClose(Viewport.closeOverlay(registration)))
    }
  }
}
