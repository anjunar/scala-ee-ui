package com.anjunar.scalaee.ui.javafx.graphics

import com.anjunar.scalaee.property.ReadOnlyProperty
import com.anjunar.scalaee.property.javafx.asObservable
import com.anjunar.scalaee.ui.javafx.fx.FxBridgeScope
import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.ui.javafx.fx.ownFx
import com.anjunar.scalaee.ui.javafx.text.FxTextValue
import com.anjunar.scalaee.ui.javafx.component.{NodeComponent, PaneComponent}
import com.anjunar.scalaee.ui.javafx.fx.{FxBooleanSource, FxDoubleSource, FxThreadGuard}
import javafx.beans.Observable
import javafx.beans.value.ObservableValue
import javafx.scene.paint.Paint
import javafx.scene.{shape as jfxs, text as jfxt}
import javafx.scene.text.{Font, TextAlignment, TextBoundsType}

abstract class ShapeComponent[N <: jfxs.Shape] extends NodeComponent[N] {
  final def shapeNode: jfxs.Shape = node
}

object ShapeDsl {

  def fill[C <: AbstractComponent](using
      scope: C
  )(using ev: C <:< ShapeComponent[?]): Paint | Null =
    ev(scope).shapeNode.getFill

  def fill_=[C <: AbstractComponent](value: Paint | Null)(using
      scope: C
  )(using ev: C <:< ShapeComponent[?]): Unit = {
    val s = ev(scope).shapeNode
    FxThreadGuard.checkNodeMutation(s, "fill")
    s.setFill(value)
  }

  /** The same for a holder, through Property's bridge in the component's scope (13.2). */
  def fill_=[C <: AbstractComponent](value: ReadOnlyProperty[? <: Paint])(using
      scope: C
  )(using ev: C <:< ShapeComponent[?]): Unit =
    fill_=[C](value.asObservable(using FxBridgeScope.componentScope(using scope)))

  def fill_=[C <: AbstractComponent](value: ObservableValue[? <: Paint])(using
      scope: C
  )(using ev: C <:< ShapeComponent[?]): Unit = {
    val comp = ev(scope)
    comp.ownFx(value.subscribe { p =>
      if (!comp.isDisposed) {
        FxThreadGuard.checkNodeMutation(comp.shapeNode, "fill")
        comp.shapeNode.setFill(p)
      }
    })
  }

  def stroke[C <: AbstractComponent](using
      scope: C
  )(using ev: C <:< ShapeComponent[?]): Paint | Null =
    ev(scope).shapeNode.getStroke

  def stroke_=[C <: AbstractComponent](value: Paint | Null)(using
      scope: C
  )(using ev: C <:< ShapeComponent[?]): Unit = {
    val s = ev(scope).shapeNode
    FxThreadGuard.checkNodeMutation(s, "stroke")
    s.setStroke(value)
  }

  /** The same for a holder, through Property's bridge in the component's scope (13.2). */
  def stroke_=[C <: AbstractComponent](value: ReadOnlyProperty[? <: Paint])(using
      scope: C
  )(using ev: C <:< ShapeComponent[?]): Unit =
    stroke_=[C](value.asObservable(using FxBridgeScope.componentScope(using scope)))

  def stroke_=[C <: AbstractComponent](value: ObservableValue[? <: Paint])(using
      scope: C
  )(using ev: C <:< ShapeComponent[?]): Unit = {
    val comp = ev(scope)
    comp.ownFx(value.subscribe { p =>
      if (!comp.isDisposed) {
        FxThreadGuard.checkNodeMutation(comp.shapeNode, "stroke")
        comp.shapeNode.setStroke(p)
      }
    })
  }

  def strokeWidth[C <: AbstractComponent](using
      scope: C
  )(using ev: C <:< ShapeComponent[?]): Double =
    ev(scope).shapeNode.getStrokeWidth

  def strokeWidth_=[C <: AbstractComponent](value: Double)(using
      scope: C
  )(using ev: C <:< ShapeComponent[?]): Unit = {
    val s = ev(scope).shapeNode
    FxThreadGuard.checkNodeMutation(s, "strokeWidth")
    s.setStrokeWidth(value)
  }

  def strokeWidth_=[C <: AbstractComponent, S <: Observable](value: S)(using
      scope: C
  )(using ev: C <:< ShapeComponent[?], src: FxDoubleSource[S]): Unit = {
    val comp = ev(scope)
    comp.ownFx(src.observe(value) { w =>
      if (!comp.isDisposed) {
        FxThreadGuard.checkNodeMutation(comp.shapeNode, "strokeWidth")
        comp.shapeNode.setStrokeWidth(w)
      }
    })
  }

  def smooth[C <: AbstractComponent](using
      scope: C
  )(using ev: C <:< ShapeComponent[?]): Boolean =
    ev(scope).shapeNode.isSmooth

  def smooth_=[C <: AbstractComponent](value: Boolean)(using
      scope: C
  )(using ev: C <:< ShapeComponent[?]): Unit = {
    val s = ev(scope).shapeNode
    FxThreadGuard.checkNodeMutation(s, "smooth")
    s.setSmooth(value)
  }

  def smooth_=[C <: AbstractComponent, S <: Observable](value: S)(using
      scope: C
  )(using ev: C <:< ShapeComponent[?], src: FxBooleanSource[S]): Unit = {
    val comp = ev(scope)
    comp.ownFx(src.observe(value) { v =>
      if (!comp.isDisposed) {
        FxThreadGuard.checkNodeMutation(comp.shapeNode, "smooth")
        comp.shapeNode.setSmooth(v)
      }
    })
  }
}

class Text extends ShapeComponent[jfxt.Text] {
  override protected def createNode(): jfxt.Text = new jfxt.Text()
}

object Text {
  def text[T](content: T)(body: Text ?=> Unit = ())(using
      parent: AbstractComponent,
      tv: FxTextValue[T]
  ): Text =
    DslLayer.child(new Text()) { t ?=>
      FxTextValue.applyTo(content) { str =>
        if (!t.isDisposed) {
          FxThreadGuard.checkNodeMutation(t.node, "Text.text")
          t.node.setText(str)
        }
      }(using tv, t)
      body(using t)
    }

  def font[C <: AbstractComponent](using scope: C)(using ev: C <:< Text): Font =
    ev(scope).node.getFont

  def font_=[C <: AbstractComponent](value: Font)(using scope: C)(using ev: C <:< Text): Unit = {
    val n = ev(scope).node
    FxThreadGuard.checkNodeMutation(n, "Text.font")
    n.setFont(value)
  }

  /** The same for a holder, through Property's bridge in the component's scope (13.2). */
  def font_=[C <: AbstractComponent](value: ReadOnlyProperty[Font])(using
      scope: C
  )(using ev: C <:< Text): Unit =
    font_=[C](value.asObservable(using FxBridgeScope.componentScope(using scope)))

  def font_=[C <: AbstractComponent](value: ObservableValue[Font])(using
      scope: C
  )(using ev: C <:< Text): Unit = {
    val comp = ev(scope)
    comp.ownFx(value.subscribe { f =>
      if (!comp.isDisposed && f != null) {
        FxThreadGuard.checkNodeMutation(comp.node, "Text.font")
        comp.node.setFont(f)
      }
    })
  }

  def wrappingWidth[C <: AbstractComponent](using scope: C)(using ev: C <:< Text): Double =
    ev(scope).node.getWrappingWidth

  def wrappingWidth_=[C <: AbstractComponent](value: Double)(using
      scope: C
  )(using ev: C <:< Text): Unit = {
    val n = ev(scope).node
    FxThreadGuard.checkNodeMutation(n, "Text.wrappingWidth")
    n.setWrappingWidth(value)
  }

  def wrappingWidth_=[C <: AbstractComponent, S <: Observable](value: S)(using
      scope: C
  )(using ev: C <:< Text, src: FxDoubleSource[S]): Unit = {
    val comp = ev(scope)
    comp.ownFx(src.observe(value) { w =>
      if (!comp.isDisposed) {
        FxThreadGuard.checkNodeMutation(comp.node, "Text.wrappingWidth")
        comp.node.setWrappingWidth(w)
      }
    })
  }

  def underline[C <: AbstractComponent](using scope: C)(using ev: C <:< Text): Boolean =
    ev(scope).node.isUnderline

  def underline_=[C <: AbstractComponent](value: Boolean)(using
      scope: C
  )(using ev: C <:< Text): Unit = {
    val n = ev(scope).node
    FxThreadGuard.checkNodeMutation(n, "Text.underline")
    n.setUnderline(value)
  }

  def strikethrough[C <: AbstractComponent](using scope: C)(using ev: C <:< Text): Boolean =
    ev(scope).node.isStrikethrough

  def strikethrough_=[C <: AbstractComponent](value: Boolean)(using
      scope: C
  )(using ev: C <:< Text): Unit = {
    val n = ev(scope).node
    FxThreadGuard.checkNodeMutation(n, "Text.strikethrough")
    n.setStrikethrough(value)
  }

  def textAlignment[C <: AbstractComponent](using scope: C)(using ev: C <:< Text): TextAlignment =
    ev(scope).node.getTextAlignment

  def textAlignment_=[C <: AbstractComponent](value: TextAlignment)(using
      scope: C
  )(using ev: C <:< Text): Unit = {
    val n = ev(scope).node
    FxThreadGuard.checkNodeMutation(n, "Text.textAlignment")
    n.setTextAlignment(value)
  }

  def boundsType[C <: AbstractComponent](using scope: C)(using ev: C <:< Text): TextBoundsType =
    ev(scope).node.getBoundsType

  def boundsType_=[C <: AbstractComponent](value: TextBoundsType)(using
      scope: C
  )(using ev: C <:< Text): Unit = {
    val n = ev(scope).node
    FxThreadGuard.checkNodeMutation(n, "Text.boundsType")
    n.setBoundsType(value)
  }
}

class TextFlow extends PaneComponent[jfxt.TextFlow] {
  override protected def createNode(): jfxt.TextFlow = new jfxt.TextFlow()
}

object TextFlow {
  def textFlow(body: TextFlow ?=> Unit = ())(using AbstractComponent): TextFlow =
    DslLayer.child(new TextFlow())(body)

  def lineSpacing[C <: AbstractComponent](using scope: C)(using ev: C <:< TextFlow): Double =
    ev(scope).node.getLineSpacing

  def lineSpacing_=[C <: AbstractComponent](value: Double)(using
      scope: C
  )(using ev: C <:< TextFlow): Unit = {
    val n = ev(scope).node
    FxThreadGuard.checkNodeMutation(n, "TextFlow.lineSpacing")
    n.setLineSpacing(value)
  }

  def lineSpacing_=[C <: AbstractComponent, S <: Observable](value: S)(using
      scope: C
  )(using ev: C <:< TextFlow, src: FxDoubleSource[S]): Unit = {
    val comp = ev(scope)
    comp.ownFx(src.observe(value) { v =>
      if (!comp.isDisposed) {
        FxThreadGuard.checkNodeMutation(comp.node, "TextFlow.lineSpacing")
        comp.node.setLineSpacing(v)
      }
    })
  }
}
