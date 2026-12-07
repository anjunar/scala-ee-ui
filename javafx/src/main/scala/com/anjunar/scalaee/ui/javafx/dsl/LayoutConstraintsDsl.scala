package com.anjunar.scalaee.ui.javafx.dsl

import com.anjunar.scalaee.property.ReadOnlyProperty
import com.anjunar.scalaee.property.javafx.asObservable
import com.anjunar.scalaee.ui.javafx.fx.FxBridgeScope
import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.javafx.fx.ownFx
import com.anjunar.scalaee.ui.javafx.component.NodeComponent
import com.anjunar.scalaee.ui.javafx.fx.FxThreadGuard
import java.lang.{Double as JDouble}
import javafx.beans.value.ObservableValue
import javafx.geometry.{HPos, Insets, Pos, VPos}
import javafx.scene.{layout as jfxl}
import javafx.scene.layout.Priority

object LayoutConstraintsDsl {

  // --- Dynamic container-resolved margin (§3.2 & §3.3) ---

  def margin[C <: AbstractComponent](using
      scope: C
  )(using ev: C <:< NodeComponent[?]): Option[Insets] =
    ev(scope).getLogicalMargin

  def margin_=[C <: AbstractComponent](value: Insets | Null)(using
      scope: C
  )(using ev: C <:< NodeComponent[?]): Unit =
    ev(scope).setLogicalMargin(Option(value))

  def margin_=[C <: AbstractComponent](value: Option[Insets])(using
      scope: C
  )(using ev: C <:< NodeComponent[?]): Unit =
    ev(scope).setLogicalMargin(value)

  /** The same for a holder, through Property's bridge in the component's scope (13.2). */
  def margin_=[C <: AbstractComponent](value: ReadOnlyProperty[Insets])(using
      scope: C
  )(using ev: C <:< NodeComponent[?]): Unit =
    margin_=[C](value.asObservable(using FxBridgeScope.componentScope(using scope)))

  def margin_=[C <: AbstractComponent](value: ObservableValue[Insets])(using
      scope: C
  )(using ev: C <:< NodeComponent[?]): Unit = {
    val comp = ev(scope)
    comp.ownFx {
      value.subscribe { next =>
        if (!comp.isDisposed) comp.setLogicalMargin(Option(next))
      }
    }
  }

  // --- VBox / HBox grow ---

  def vgrow[C <: AbstractComponent](using
      scope: C
  )(using ev: C <:< NodeComponent[?]): Priority | Null =
    jfxl.VBox.getVgrow(ev(scope).node)

  def vgrow_=[C <: AbstractComponent](value: Priority | Null)(using
      scope: C
  )(using ev: C <:< NodeComponent[?]): Unit = {
    val n = ev(scope).node
    FxThreadGuard.checkNodeMutation(n, "vgrow")
    jfxl.VBox.setVgrow(n, value)
  }

  /** The same for a holder, through Property's bridge in the component's scope (13.2). */
  def vgrow_=[C <: AbstractComponent](value: ReadOnlyProperty[Priority])(using
      scope: C
  )(using ev: C <:< NodeComponent[?]): Unit =
    vgrow_=[C](value.asObservable(using FxBridgeScope.componentScope(using scope)))

  def vgrow_=[C <: AbstractComponent](value: ObservableValue[Priority])(using
      scope: C
  )(using ev: C <:< NodeComponent[?]): Unit = {
    val comp = ev(scope)
    comp.ownFx {
      value.subscribe { next =>
        if (!comp.isDisposed) {
          val n = comp.node
          FxThreadGuard.checkNodeMutation(n, "vgrow")
          jfxl.VBox.setVgrow(n, next)
        }
      }
    }
  }

  def hgrow[C <: AbstractComponent](using
      scope: C
  )(using ev: C <:< NodeComponent[?]): Priority | Null =
    jfxl.HBox.getHgrow(ev(scope).node)

  def hgrow_=[C <: AbstractComponent](value: Priority | Null)(using
      scope: C
  )(using ev: C <:< NodeComponent[?]): Unit = {
    val n = ev(scope).node
    FxThreadGuard.checkNodeMutation(n, "hgrow")
    jfxl.HBox.setHgrow(n, value)
  }

  /** The same for a holder, through Property's bridge in the component's scope (13.2). */
  def hgrow_=[C <: AbstractComponent](value: ReadOnlyProperty[Priority])(using
      scope: C
  )(using ev: C <:< NodeComponent[?]): Unit =
    hgrow_=[C](value.asObservable(using FxBridgeScope.componentScope(using scope)))

  def hgrow_=[C <: AbstractComponent](value: ObservableValue[Priority])(using
      scope: C
  )(using ev: C <:< NodeComponent[?]): Unit = {
    val comp = ev(scope)
    comp.ownFx {
      value.subscribe { next =>
        if (!comp.isDisposed) {
          val n = comp.node
          FxThreadGuard.checkNodeMutation(n, "hgrow")
          jfxl.HBox.setHgrow(n, next)
        }
      }
    }
  }

  // --- StackPane / BorderPane / TilePane alignment ---

  def stackAlignment[C <: AbstractComponent](using
      scope: C
  )(using ev: C <:< NodeComponent[?]): Pos | Null =
    jfxl.StackPane.getAlignment(ev(scope).node)

  def stackAlignment_=[C <: AbstractComponent](value: Pos | Null)(using
      scope: C
  )(using ev: C <:< NodeComponent[?]): Unit = {
    val n = ev(scope).node
    FxThreadGuard.checkNodeMutation(n, "stackAlignment")
    jfxl.StackPane.setAlignment(n, value)
  }

  def borderAlignment[C <: AbstractComponent](using
      scope: C
  )(using ev: C <:< NodeComponent[?]): Pos | Null =
    jfxl.BorderPane.getAlignment(ev(scope).node)

  def borderAlignment_=[C <: AbstractComponent](value: Pos | Null)(using
      scope: C
  )(using ev: C <:< NodeComponent[?]): Unit = {
    val n = ev(scope).node
    FxThreadGuard.checkNodeMutation(n, "borderAlignment")
    jfxl.BorderPane.setAlignment(n, value)
  }

  def tileAlignment[C <: AbstractComponent](using
      scope: C
  )(using ev: C <:< NodeComponent[?]): Pos | Null =
    jfxl.TilePane.getAlignment(ev(scope).node)

  def tileAlignment_=[C <: AbstractComponent](value: Pos | Null)(using
      scope: C
  )(using ev: C <:< NodeComponent[?]): Unit = {
    val n = ev(scope).node
    FxThreadGuard.checkNodeMutation(n, "tileAlignment")
    jfxl.TilePane.setAlignment(n, value)
  }

  // --- AnchorPane anchors ---

  def topAnchor[C <: AbstractComponent](using
      scope: C
  )(using ev: C <:< NodeComponent[?]): Option[Double] =
    Option(jfxl.AnchorPane.getTopAnchor(ev(scope).node)).map(_.doubleValue())

  def topAnchor_=[C <: AbstractComponent](value: Double)(using
      scope: C
  )(using ev: C <:< NodeComponent[?]): Unit = {
    val n = ev(scope).node
    FxThreadGuard.checkNodeMutation(n, "topAnchor")
    jfxl.AnchorPane.setTopAnchor(n, JDouble.valueOf(value))
  }

  def rightAnchor[C <: AbstractComponent](using
      scope: C
  )(using ev: C <:< NodeComponent[?]): Option[Double] =
    Option(jfxl.AnchorPane.getRightAnchor(ev(scope).node)).map(_.doubleValue())

  def rightAnchor_=[C <: AbstractComponent](value: Double)(using
      scope: C
  )(using ev: C <:< NodeComponent[?]): Unit = {
    val n = ev(scope).node
    FxThreadGuard.checkNodeMutation(n, "rightAnchor")
    jfxl.AnchorPane.setRightAnchor(n, JDouble.valueOf(value))
  }

  def bottomAnchor[C <: AbstractComponent](using
      scope: C
  )(using ev: C <:< NodeComponent[?]): Option[Double] =
    Option(jfxl.AnchorPane.getBottomAnchor(ev(scope).node)).map(_.doubleValue())

  def bottomAnchor_=[C <: AbstractComponent](value: Double)(using
      scope: C
  )(using ev: C <:< NodeComponent[?]): Unit = {
    val n = ev(scope).node
    FxThreadGuard.checkNodeMutation(n, "bottomAnchor")
    jfxl.AnchorPane.setBottomAnchor(n, JDouble.valueOf(value))
  }

  def leftAnchor[C <: AbstractComponent](using
      scope: C
  )(using ev: C <:< NodeComponent[?]): Option[Double] =
    Option(jfxl.AnchorPane.getLeftAnchor(ev(scope).node)).map(_.doubleValue())

  def leftAnchor_=[C <: AbstractComponent](value: Double)(using
      scope: C
  )(using ev: C <:< NodeComponent[?]): Unit = {
    val n = ev(scope).node
    FxThreadGuard.checkNodeMutation(n, "leftAnchor")
    jfxl.AnchorPane.setLeftAnchor(n, JDouble.valueOf(value))
  }

  // --- GridPane child constraints ---

  def gridPosition[C <: AbstractComponent](
      column: Int,
      row: Int,
      colSpan: Int = 1,
      rowSpan: Int = 1
  )(using scope: C)(using ev: C <:< NodeComponent[?]): Unit = {
    val n = ev(scope).node
    FxThreadGuard.checkNodeMutation(n, "gridPosition")
    jfxl.GridPane.setConstraints(n, column, row, colSpan, rowSpan)
  }

  def gridHgrow[C <: AbstractComponent](using
      scope: C
  )(using ev: C <:< NodeComponent[?]): Priority | Null =
    jfxl.GridPane.getHgrow(ev(scope).node)

  def gridHgrow_=[C <: AbstractComponent](value: Priority | Null)(using
      scope: C
  )(using ev: C <:< NodeComponent[?]): Unit = {
    val n = ev(scope).node
    FxThreadGuard.checkNodeMutation(n, "gridHgrow")
    jfxl.GridPane.setHgrow(n, value)
  }

  def gridVgrow[C <: AbstractComponent](using
      scope: C
  )(using ev: C <:< NodeComponent[?]): Priority | Null =
    jfxl.GridPane.getVgrow(ev(scope).node)

  def gridVgrow_=[C <: AbstractComponent](value: Priority | Null)(using
      scope: C
  )(using ev: C <:< NodeComponent[?]): Unit = {
    val n = ev(scope).node
    FxThreadGuard.checkNodeMutation(n, "gridVgrow")
    jfxl.GridPane.setVgrow(n, value)
  }

  def gridHalignment[C <: AbstractComponent](using
      scope: C
  )(using ev: C <:< NodeComponent[?]): HPos | Null =
    jfxl.GridPane.getHalignment(ev(scope).node)

  def gridHalignment_=[C <: AbstractComponent](value: HPos | Null)(using
      scope: C
  )(using ev: C <:< NodeComponent[?]): Unit = {
    val n = ev(scope).node
    FxThreadGuard.checkNodeMutation(n, "gridHalignment")
    jfxl.GridPane.setHalignment(n, value)
  }

  def gridValignment[C <: AbstractComponent](using
      scope: C
  )(using ev: C <:< NodeComponent[?]): VPos | Null =
    jfxl.GridPane.getValignment(ev(scope).node)

  def gridValignment_=[C <: AbstractComponent](value: VPos | Null)(using
      scope: C
  )(using ev: C <:< NodeComponent[?]): Unit = {
    val n = ev(scope).node
    FxThreadGuard.checkNodeMutation(n, "gridValignment")
    jfxl.GridPane.setValignment(n, value)
  }
}
