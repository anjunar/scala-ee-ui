package com.anjunar.scalaee.ui.javafx.layout

import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.ui.javafx.fx.ownFx
import com.anjunar.scalaee.ui.javafx.component.PaneComponent
import com.anjunar.scalaee.ui.javafx.dsl.{HasAlignment, HasSpacing}
import com.anjunar.scalaee.ui.javafx.fx.{FxBooleanSource, FxThreadGuard}
import javafx.beans.Observable
import javafx.geometry.{Insets, Pos}
import javafx.scene.{Node, layout as jfxl}

class VBox extends PaneComponent[jfxl.VBox] with HasSpacing with HasAlignment {
  override protected def createNode(): jfxl.VBox = new jfxl.VBox()

  override private[ui] def getSpacingValue: Double = node.getSpacing
  override private[ui] def setSpacingValue(value: Double): Unit = {
    FxThreadGuard.checkNodeMutation(node, "VBox.spacing")
    node.setSpacing(value)
  }

  override private[ui] def getAlignmentValue: Pos = node.getAlignment
  override private[ui] def setAlignmentValue(value: Pos): Unit = {
    FxThreadGuard.checkNodeMutation(node, "VBox.alignment")
    node.setAlignment(value)
  }

  override private[ui] def applyChildMargin(child: Node, margin: Option[Insets]): Unit =
    jfxl.VBox.setMargin(child, margin.orNull)
}

object VBox {
  def vbox(body: VBox ?=> Unit = ())(using AbstractComponent): VBox =
    DslLayer.child(new VBox())(body)

  def fillWidth[C <: AbstractComponent](using scope: C)(using ev: C <:< VBox): Boolean =
    ev(scope).node.isFillWidth

  def fillWidth_=[C <: AbstractComponent](value: Boolean)(using
      scope: C
  )(using ev: C <:< VBox): Unit = {
    val n = ev(scope).node
    FxThreadGuard.checkNodeMutation(n, "VBox.fillWidth")
    n.setFillWidth(value)
  }

  def fillWidth_=[C <: AbstractComponent, S <: Observable](value: S)(using
      scope: C
  )(using ev: C <:< VBox, src: FxBooleanSource[S]): Unit = {
    val comp = ev(scope)
    comp.ownFx {
      src.observe(value) { v =>
        if (!comp.isDisposed) {
          FxThreadGuard.checkNodeMutation(comp.node, "VBox.fillWidth")
          comp.node.setFillWidth(v)
        }
      }
    }
  }
}

class HBox extends PaneComponent[jfxl.HBox] with HasSpacing with HasAlignment {
  override protected def createNode(): jfxl.HBox = new jfxl.HBox()

  override private[ui] def getSpacingValue: Double = node.getSpacing
  override private[ui] def setSpacingValue(value: Double): Unit = {
    FxThreadGuard.checkNodeMutation(node, "HBox.spacing")
    node.setSpacing(value)
  }

  override private[ui] def getAlignmentValue: Pos = node.getAlignment
  override private[ui] def setAlignmentValue(value: Pos): Unit = {
    FxThreadGuard.checkNodeMutation(node, "HBox.alignment")
    node.setAlignment(value)
  }

  override private[ui] def applyChildMargin(child: Node, margin: Option[Insets]): Unit =
    jfxl.HBox.setMargin(child, margin.orNull)
}

object HBox {
  def hbox(body: HBox ?=> Unit = ())(using AbstractComponent): HBox =
    DslLayer.child(new HBox())(body)

  def fillHeight[C <: AbstractComponent](using scope: C)(using ev: C <:< HBox): Boolean =
    ev(scope).node.isFillHeight

  def fillHeight_=[C <: AbstractComponent](value: Boolean)(using
      scope: C
  )(using ev: C <:< HBox): Unit = {
    val n = ev(scope).node
    FxThreadGuard.checkNodeMutation(n, "HBox.fillHeight")
    n.setFillHeight(value)
  }

  def fillHeight_=[C <: AbstractComponent, S <: Observable](value: S)(using
      scope: C
  )(using ev: C <:< HBox, src: FxBooleanSource[S]): Unit = {
    val comp = ev(scope)
    comp.ownFx {
      src.observe(value) { v =>
        if (!comp.isDisposed) {
          FxThreadGuard.checkNodeMutation(comp.node, "HBox.fillHeight")
          comp.node.setFillHeight(v)
        }
      }
    }
  }
}
