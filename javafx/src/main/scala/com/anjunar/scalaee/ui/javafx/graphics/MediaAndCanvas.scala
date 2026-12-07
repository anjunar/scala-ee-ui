package com.anjunar.scalaee.ui.javafx.graphics

import com.anjunar.scalaee.property.ReadOnlyProperty
import com.anjunar.scalaee.property.javafx.asObservable
import com.anjunar.scalaee.ui.javafx.fx.FxBridgeScope
import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.ui.javafx.fx.ownFx
import com.anjunar.scalaee.ui.javafx.component.NodeComponent
import com.anjunar.scalaee.ui.javafx.fx.{FxBooleanSource, FxDoubleSource, FxThreadGuard}
import javafx.beans.Observable
import javafx.beans.value.ObservableValue
import javafx.geometry.Rectangle2D
import javafx.scene.{canvas as jfxcv, image as jfxi}
import javafx.scene.canvas.GraphicsContext
import javafx.scene.image.Image

class ImageView extends NodeComponent[jfxi.ImageView] {
  override protected def createNode(): jfxi.ImageView = new jfxi.ImageView()
}

object ImageView {
  def imageView(body: ImageView ?=> Unit = ())(using AbstractComponent): ImageView =
    DslLayer.child(new ImageView())(body)

  def imageView(img: Image)(body: ImageView ?=> Unit)(using AbstractComponent): ImageView =
    DslLayer.child(new ImageView()) { iv ?=>
      iv.node.setImage(img)
      body(using iv)
    }

  /** The same for a holder, through Property's bridge in the component's scope (13.2). */
  def imageView(img: ReadOnlyProperty[Image])(body: ImageView ?=> Unit)(using
      AbstractComponent
  ): ImageView =
    imageView(img.asObservable(using FxBridgeScope.componentScope(using summon[AbstractComponent])))(body)

  def imageView(img: ObservableValue[Image])(body: ImageView ?=> Unit)(using
      AbstractComponent
  ): ImageView =
    DslLayer.child(new ImageView()) { iv ?=>
      iv.ownFx(img.subscribe { next =>
        if (!iv.isDisposed) {
          FxThreadGuard.checkNodeMutation(iv.node, "ImageView.image")
          iv.node.setImage(next)
        }
      })
      body(using iv)
    }

  def image[C <: AbstractComponent](using scope: C)(using ev: C <:< ImageView): Image | Null =
    ev(scope).node.getImage

  def image_=[C <: AbstractComponent](value: Image | Null)(using
      scope: C
  )(using ev: C <:< ImageView): Unit = {
    val n = ev(scope).node
    FxThreadGuard.checkNodeMutation(n, "ImageView.image")
    n.setImage(value)
  }

  /** The same for a holder, through Property's bridge in the component's scope (13.2). */
  def image_=[C <: AbstractComponent](value: ReadOnlyProperty[Image])(using
      scope: C
  )(using ev: C <:< ImageView): Unit =
    image_=[C](value.asObservable(using FxBridgeScope.componentScope(using scope)))

  def image_=[C <: AbstractComponent](value: ObservableValue[Image])(using
      scope: C
  )(using ev: C <:< ImageView): Unit = {
    val comp = ev(scope)
    comp.ownFx(value.subscribe { next =>
      if (!comp.isDisposed) {
        FxThreadGuard.checkNodeMutation(comp.node, "ImageView.image")
        comp.node.setImage(next)
      }
    })
  }

  def fitWidth[C <: AbstractComponent](using scope: C)(using ev: C <:< ImageView): Double =
    ev(scope).node.getFitWidth

  def fitWidth_=[C <: AbstractComponent](value: Double)(using
      scope: C
  )(using ev: C <:< ImageView): Unit = {
    val n = ev(scope).node
    FxThreadGuard.checkNodeMutation(n, "ImageView.fitWidth")
    n.setFitWidth(value)
  }

  def fitWidth_=[C <: AbstractComponent, S <: Observable](value: S)(using
      scope: C
  )(using ev: C <:< ImageView, src: FxDoubleSource[S]): Unit = {
    val comp = ev(scope)
    comp.ownFx(src.observe(value) { v =>
      if (!comp.isDisposed) {
        FxThreadGuard.checkNodeMutation(comp.node, "ImageView.fitWidth")
        comp.node.setFitWidth(v)
      }
    })
  }

  def fitHeight[C <: AbstractComponent](using scope: C)(using ev: C <:< ImageView): Double =
    ev(scope).node.getFitHeight

  def fitHeight_=[C <: AbstractComponent](value: Double)(using
      scope: C
  )(using ev: C <:< ImageView): Unit = {
    val n = ev(scope).node
    FxThreadGuard.checkNodeMutation(n, "ImageView.fitHeight")
    n.setFitHeight(value)
  }

  def fitHeight_=[C <: AbstractComponent, S <: Observable](value: S)(using
      scope: C
  )(using ev: C <:< ImageView, src: FxDoubleSource[S]): Unit = {
    val comp = ev(scope)
    comp.ownFx(src.observe(value) { v =>
      if (!comp.isDisposed) {
        FxThreadGuard.checkNodeMutation(comp.node, "ImageView.fitHeight")
        comp.node.setFitHeight(v)
      }
    })
  }

  def preserveRatio[C <: AbstractComponent](using scope: C)(using ev: C <:< ImageView): Boolean =
    ev(scope).node.isPreserveRatio

  def preserveRatio_=[C <: AbstractComponent](value: Boolean)(using
      scope: C
  )(using ev: C <:< ImageView): Unit = {
    val n = ev(scope).node
    FxThreadGuard.checkNodeMutation(n, "ImageView.preserveRatio")
    n.setPreserveRatio(value)
  }

  def preserveRatio_=[C <: AbstractComponent, S <: Observable](value: S)(using
      scope: C
  )(using ev: C <:< ImageView, src: FxBooleanSource[S]): Unit = {
    val comp = ev(scope)
    comp.ownFx(src.observe(value) { v =>
      if (!comp.isDisposed) {
        FxThreadGuard.checkNodeMutation(comp.node, "ImageView.preserveRatio")
        comp.node.setPreserveRatio(v)
      }
    })
  }

  def viewport[C <: AbstractComponent](using
      scope: C
  )(using ev: C <:< ImageView): Rectangle2D | Null =
    ev(scope).node.getViewport

  def viewport_=[C <: AbstractComponent](value: Rectangle2D | Null)(using
      scope: C
  )(using ev: C <:< ImageView): Unit = {
    val n = ev(scope).node
    FxThreadGuard.checkNodeMutation(n, "ImageView.viewport")
    n.setViewport(value)
  }
}

class Canvas(initialWidth: Double = 0.0, initialHeight: Double = 0.0)
    extends NodeComponent[jfxcv.Canvas] {
  override protected def createNode(): jfxcv.Canvas =
    new jfxcv.Canvas(initialWidth, initialHeight)
}

object Canvas {
  def canvas(width: Double = 0.0, height: Double = 0.0)(
      body: Canvas ?=> Unit = ()
  )(using AbstractComponent): Canvas =
    DslLayer.child(new Canvas(width, height))(body)

  def canvasWidth[C <: AbstractComponent](using scope: C)(using ev: C <:< Canvas): Double =
    ev(scope).node.getWidth

  def canvasWidth_=[C <: AbstractComponent](value: Double)(using
      scope: C
  )(using ev: C <:< Canvas): Unit = {
    val n = ev(scope).node
    FxThreadGuard.checkNodeMutation(n, "Canvas.width")
    n.setWidth(value)
  }

  def canvasWidth_=[C <: AbstractComponent, S <: Observable](value: S)(using
      scope: C
  )(using ev: C <:< Canvas, src: FxDoubleSource[S]): Unit = {
    val comp = ev(scope)
    comp.ownFx(src.observe(value) { v =>
      if (!comp.isDisposed) {
        FxThreadGuard.checkNodeMutation(comp.node, "Canvas.width")
        comp.node.setWidth(v)
      }
    })
  }

  def canvasHeight[C <: AbstractComponent](using scope: C)(using ev: C <:< Canvas): Double =
    ev(scope).node.getHeight

  def canvasHeight_=[C <: AbstractComponent](value: Double)(using
      scope: C
  )(using ev: C <:< Canvas): Unit = {
    val n = ev(scope).node
    FxThreadGuard.checkNodeMutation(n, "Canvas.height")
    n.setHeight(value)
  }

  def canvasHeight_=[C <: AbstractComponent, S <: Observable](value: S)(using
      scope: C
  )(using ev: C <:< Canvas, src: FxDoubleSource[S]): Unit = {
    val comp = ev(scope)
    comp.ownFx(src.observe(value) { v =>
      if (!comp.isDisposed) {
        FxThreadGuard.checkNodeMutation(comp.node, "Canvas.height")
        comp.node.setHeight(v)
      }
    })
  }

  def draw[C <: AbstractComponent](paint: GraphicsContext => Unit)(using
      scope: C
  )(using ev: C <:< Canvas): Unit = {
    val n = ev(scope).node
    FxThreadGuard.checkNodeMutation(n, "Canvas.draw")
    paint(n.getGraphicsContext2D)
  }
}
