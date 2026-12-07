package com.anjunar.scalaee.ui.javafx.graphics

import com.anjunar.scalaee.property.ReadOnlyProperty
import com.anjunar.scalaee.property.javafx.asObservable
import com.anjunar.scalaee.ui.javafx.fx.FxBridgeScope
import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.ui.javafx.fx.ownFx
import com.anjunar.scalaee.ui.javafx.fx.{FxDoubleSource, FxThreadGuard}
import javafx.beans.Observable
import javafx.beans.value.ObservableValue
import javafx.scene.{shape as jfxs}

class Rectangle(w: Double = 0.0, h: Double = 0.0, x: Double = 0.0, y: Double = 0.0)
    extends ShapeComponent[jfxs.Rectangle] {
  override protected def createNode(): jfxs.Rectangle = new jfxs.Rectangle(x, y, w, h)
}

object Rectangle {
  def rectangle(width: Double = 0.0, height: Double = 0.0, x: Double = 0.0, y: Double = 0.0)(
      body: Rectangle ?=> Unit = ()
  )(using AbstractComponent): Rectangle =
    DslLayer.child(new Rectangle(width, height, x, y))(body)

  def rectWidth[C <: AbstractComponent](using scope: C)(using ev: C <:< Rectangle): Double =
    ev(scope).node.getWidth

  def rectWidth_=[C <: AbstractComponent](value: Double)(using
      scope: C
  )(using ev: C <:< Rectangle): Unit = {
    val n = ev(scope).node
    FxThreadGuard.checkNodeMutation(n, "Rectangle.width")
    n.setWidth(value)
  }

  def rectWidth_=[C <: AbstractComponent, S <: Observable](value: S)(using
      scope: C
  )(using ev: C <:< Rectangle, src: FxDoubleSource[S]): Unit = {
    val comp = ev(scope)
    comp.ownFx(src.observe(value) { v =>
      if (!comp.isDisposed) {
        FxThreadGuard.checkNodeMutation(comp.node, "Rectangle.width")
        comp.node.setWidth(v)
      }
    })
  }

  def rectHeight[C <: AbstractComponent](using scope: C)(using ev: C <:< Rectangle): Double =
    ev(scope).node.getHeight

  def rectHeight_=[C <: AbstractComponent](value: Double)(using
      scope: C
  )(using ev: C <:< Rectangle): Unit = {
    val n = ev(scope).node
    FxThreadGuard.checkNodeMutation(n, "Rectangle.height")
    n.setHeight(value)
  }

  def rectHeight_=[C <: AbstractComponent, S <: Observable](value: S)(using
      scope: C
  )(using ev: C <:< Rectangle, src: FxDoubleSource[S]): Unit = {
    val comp = ev(scope)
    comp.ownFx(src.observe(value) { v =>
      if (!comp.isDisposed) {
        FxThreadGuard.checkNodeMutation(comp.node, "Rectangle.height")
        comp.node.setHeight(v)
      }
    })
  }

  def arcWidth[C <: AbstractComponent](using scope: C)(using ev: C <:< Rectangle): Double =
    ev(scope).node.getArcWidth

  def arcWidth_=[C <: AbstractComponent](value: Double)(using
      scope: C
  )(using ev: C <:< Rectangle): Unit = {
    val n = ev(scope).node
    FxThreadGuard.checkNodeMutation(n, "Rectangle.arcWidth")
    n.setArcWidth(value)
  }

  def arcHeight[C <: AbstractComponent](using scope: C)(using ev: C <:< Rectangle): Double =
    ev(scope).node.getArcHeight

  def arcHeight_=[C <: AbstractComponent](value: Double)(using
      scope: C
  )(using ev: C <:< Rectangle): Unit = {
    val n = ev(scope).node
    FxThreadGuard.checkNodeMutation(n, "Rectangle.arcHeight")
    n.setArcHeight(value)
  }
}

class Circle(r: Double = 0.0, cx: Double = 0.0, cy: Double = 0.0) extends ShapeComponent[jfxs.Circle] {
  override protected def createNode(): jfxs.Circle = new jfxs.Circle(cx, cy, r)
}

object Circle {
  def circle(radius: Double = 0.0, centerX: Double = 0.0, centerY: Double = 0.0)(
      body: Circle ?=> Unit = ()
  )(using AbstractComponent): Circle =
    DslLayer.child(new Circle(radius, centerX, centerY))(body)

  def radius[C <: AbstractComponent](using scope: C)(using ev: C <:< Circle): Double =
    ev(scope).node.getRadius

  def radius_=[C <: AbstractComponent](value: Double)(using
      scope: C
  )(using ev: C <:< Circle): Unit = {
    val n = ev(scope).node
    FxThreadGuard.checkNodeMutation(n, "Circle.radius")
    n.setRadius(value)
  }

  def radius_=[C <: AbstractComponent, S <: Observable](value: S)(using
      scope: C
  )(using ev: C <:< Circle, src: FxDoubleSource[S]): Unit = {
    val comp = ev(scope)
    comp.ownFx(src.observe(value) { v =>
      if (!comp.isDisposed) {
        FxThreadGuard.checkNodeMutation(comp.node, "Circle.radius")
        comp.node.setRadius(v)
      }
    })
  }
}

class Ellipse(rx: Double = 0.0, ry: Double = 0.0) extends ShapeComponent[jfxs.Ellipse] {
  override protected def createNode(): jfxs.Ellipse = new jfxs.Ellipse(rx, ry)
}

object Ellipse {
  def ellipse(radiusX: Double = 0.0, radiusY: Double = 0.0)(
      body: Ellipse ?=> Unit = ()
  )(using AbstractComponent): Ellipse =
    DslLayer.child(new Ellipse(radiusX, radiusY))(body)
}

class Line(sx: Double = 0.0, sy: Double = 0.0, ex: Double = 0.0, ey: Double = 0.0)
    extends ShapeComponent[jfxs.Line] {
  override protected def createNode(): jfxs.Line = new jfxs.Line(sx, sy, ex, ey)
}

object Line {
  def line(startX: Double = 0.0, startY: Double = 0.0, endX: Double = 0.0, endY: Double = 0.0)(
      body: Line ?=> Unit = ()
  )(using AbstractComponent): Line =
    DslLayer.child(new Line(startX, startY, endX, endY))(body)
}

class Polygon(points: Seq[Double] = Seq.empty) extends ShapeComponent[jfxs.Polygon] {
  override protected def createNode(): jfxs.Polygon = new jfxs.Polygon(points*)
}

object Polygon {
  def polygon(points: Double*)(body: Polygon ?=> Unit = ())(using AbstractComponent): Polygon =
    DslLayer.child(new Polygon(points))(body)
}

/** Open line through the given points (x0, y0, x1, y1, ...); unlike [[Polygon]] it is not closed. */
class Polyline(points: Seq[Double] = Seq.empty) extends ShapeComponent[jfxs.Polyline] {
  override protected def createNode(): jfxs.Polyline = new jfxs.Polyline(points*)
}

object Polyline {
  def polyline(points: Double*)(body: Polyline ?=> Unit = ())(using AbstractComponent): Polyline =
    DslLayer.child(new Polyline(points))(body)
}

class Path extends ShapeComponent[jfxs.Path] {
  override protected def createNode(): jfxs.Path = new jfxs.Path()
}

object Path {
  def path(elements: jfxs.PathElement*)(body: Path ?=> Unit = ())(using AbstractComponent): Path =
    DslLayer.child(new Path()) { p ?=>
      if (elements.nonEmpty) p.node.getElements.setAll(elements*)
      body(using p)
    }
}

class SVGPath extends ShapeComponent[jfxs.SVGPath] {
  override protected def createNode(): jfxs.SVGPath = new jfxs.SVGPath()
}

object SVGPath {
  def svgPath(content: String = "")(
      body: SVGPath ?=> Unit = ()
  )(using AbstractComponent): SVGPath =
    DslLayer.child(new SVGPath()) { p ?=>
      if (content != null && content.nonEmpty) p.node.setContent(content)
      body(using p)
    }

  def svgContent[C <: AbstractComponent](using scope: C)(using ev: C <:< SVGPath): String =
    Option(ev(scope).node.getContent).getOrElse("")

  def svgContent_=[C <: AbstractComponent](value: String)(using
      scope: C
  )(using ev: C <:< SVGPath): Unit = {
    val n = ev(scope).node
    FxThreadGuard.checkNodeMutation(n, "SVGPath.content")
    n.setContent(value)
  }

  /** The same for a holder, through Property's bridge in the component's scope (13.2). */
  def svgContent_=[C <: AbstractComponent](value: ReadOnlyProperty[String])(using
      scope: C
  )(using ev: C <:< SVGPath): Unit =
    svgContent_=[C](value.asObservable(using FxBridgeScope.componentScope(using scope)))

  def svgContent_=[C <: AbstractComponent](value: ObservableValue[String])(using
      scope: C
  )(using ev: C <:< SVGPath): Unit = {
    val comp = ev(scope)
    comp.ownFx(value.subscribe { v =>
      if (!comp.isDisposed) {
        FxThreadGuard.checkNodeMutation(comp.node, "SVGPath.content")
        comp.node.setContent(if (v == null) "" else v)
      }
    })
  }
}
