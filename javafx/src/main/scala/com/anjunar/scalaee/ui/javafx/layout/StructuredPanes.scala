package com.anjunar.scalaee.ui.javafx.layout

import com.anjunar.scalaee.ui.javafx.component.FxChildHost
import com.anjunar.scalaee.ui.component.{AbstractComponent, HostNode}
import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.ui.javafx.fx.ownFx
import com.anjunar.scalaee.ui.javafx.component.{PaneComponent, RegionComponent, FxSlotComponent}
import com.anjunar.scalaee.ui.javafx.dsl.{HasAlignment, HasGaps, HasOrientation}
import com.anjunar.scalaee.ui.javafx.fx.{FxBooleanSource, FxDoubleSource, FxIntSource, FxThreadGuard}
import javafx.beans.Observable
import javafx.geometry.{HPos, Insets, Orientation, Pos, VPos}
import javafx.scene.{Node, layout as jfxl}

class StackPane extends PaneComponent[jfxl.StackPane] with HasAlignment {
  override protected def createNode(): jfxl.StackPane = new jfxl.StackPane()

  override private[ui] def getAlignmentValue: Pos = node.getAlignment
  override private[ui] def setAlignmentValue(value: Pos): Unit = {
    FxThreadGuard.checkNodeMutation(node, "StackPane.alignment")
    node.setAlignment(value)
  }

  override private[ui] def applyChildMargin(child: Node, margin: Option[Insets]): Unit =
    jfxl.StackPane.setMargin(child, margin.orNull)
}

object StackPane {
  def stackPane(body: StackPane ?=> Unit = ())(using AbstractComponent): StackPane =
    DslLayer.child(new StackPane())(body)
}

class AnchorPane extends PaneComponent[jfxl.AnchorPane] {
  override protected def createNode(): jfxl.AnchorPane = new jfxl.AnchorPane()
}

object AnchorPane {
  def anchorPane(body: AnchorPane ?=> Unit = ())(using AbstractComponent): AnchorPane =
    DslLayer.child(new AnchorPane())(body)
}

class FlowPane
    extends PaneComponent[jfxl.FlowPane]
    with HasAlignment
    with HasGaps
    with HasOrientation {
  override protected def createNode(): jfxl.FlowPane = new jfxl.FlowPane()

  override private[ui] def getAlignmentValue: Pos = node.getAlignment
  override private[ui] def setAlignmentValue(value: Pos): Unit = {
    FxThreadGuard.checkNodeMutation(node, "FlowPane.alignment")
    node.setAlignment(value)
  }

  override private[ui] def getHgapValue: Double = node.getHgap
  override private[ui] def setHgapValue(value: Double): Unit = {
    FxThreadGuard.checkNodeMutation(node, "FlowPane.hgap")
    node.setHgap(value)
  }

  override private[ui] def getVgapValue: Double = node.getVgap
  override private[ui] def setVgapValue(value: Double): Unit = {
    FxThreadGuard.checkNodeMutation(node, "FlowPane.vgap")
    node.setVgap(value)
  }

  override private[ui] def getOrientationValue: Orientation = node.getOrientation
  override private[ui] def setOrientationValue(value: Orientation): Unit = {
    FxThreadGuard.checkNodeMutation(node, "FlowPane.orientation")
    node.setOrientation(value)
  }

  override private[ui] def applyChildMargin(child: Node, margin: Option[Insets]): Unit =
    jfxl.FlowPane.setMargin(child, margin.orNull)
}

object FlowPane {
  def flowPane(body: FlowPane ?=> Unit = ())(using AbstractComponent): FlowPane =
    DslLayer.child(new FlowPane())(body)

  def prefWrapLength[C <: AbstractComponent](using scope: C)(using ev: C <:< FlowPane): Double =
    ev(scope).node.getPrefWrapLength

  def prefWrapLength_=[C <: AbstractComponent](value: Double)(using
      scope: C
  )(using ev: C <:< FlowPane): Unit = {
    val n = ev(scope).node
    FxThreadGuard.checkNodeMutation(n, "FlowPane.prefWrapLength")
    n.setPrefWrapLength(value)
  }

  def prefWrapLength_=[C <: AbstractComponent, S <: Observable](value: S)(using
      scope: C
  )(using ev: C <:< FlowPane, src: FxDoubleSource[S]): Unit = {
    val comp = ev(scope)
    comp.ownFx(src.observe(value) { v =>
      if (!comp.isDisposed) {
        FxThreadGuard.checkNodeMutation(comp.node, "FlowPane.prefWrapLength")
        comp.node.setPrefWrapLength(v)
      }
    })
  }

  def columnHalignment[C <: AbstractComponent](using scope: C)(using ev: C <:< FlowPane): HPos =
    ev(scope).node.getColumnHalignment

  def columnHalignment_=[C <: AbstractComponent](value: HPos)(using
      scope: C
  )(using ev: C <:< FlowPane): Unit = {
    val n = ev(scope).node
    FxThreadGuard.checkNodeMutation(n, "FlowPane.columnHalignment")
    n.setColumnHalignment(value)
  }

  def rowValignment[C <: AbstractComponent](using scope: C)(using ev: C <:< FlowPane): VPos =
    ev(scope).node.getRowValignment

  def rowValignment_=[C <: AbstractComponent](value: VPos)(using
      scope: C
  )(using ev: C <:< FlowPane): Unit = {
    val n = ev(scope).node
    FxThreadGuard.checkNodeMutation(n, "FlowPane.rowValignment")
    n.setRowValignment(value)
  }
}

class TilePane
    extends PaneComponent[jfxl.TilePane]
    with HasAlignment
    with HasGaps
    with HasOrientation {
  override protected def createNode(): jfxl.TilePane = new jfxl.TilePane()

  override private[ui] def getAlignmentValue: Pos = node.getAlignment
  override private[ui] def setAlignmentValue(value: Pos): Unit = {
    FxThreadGuard.checkNodeMutation(node, "TilePane.alignment")
    node.setAlignment(value)
  }

  override private[ui] def getHgapValue: Double = node.getHgap
  override private[ui] def setHgapValue(value: Double): Unit = {
    FxThreadGuard.checkNodeMutation(node, "TilePane.hgap")
    node.setHgap(value)
  }

  override private[ui] def getVgapValue: Double = node.getVgap
  override private[ui] def setVgapValue(value: Double): Unit = {
    FxThreadGuard.checkNodeMutation(node, "TilePane.vgap")
    node.setVgap(value)
  }

  override private[ui] def getOrientationValue: Orientation = node.getOrientation
  override private[ui] def setOrientationValue(value: Orientation): Unit = {
    FxThreadGuard.checkNodeMutation(node, "TilePane.orientation")
    node.setOrientation(value)
  }

  override private[ui] def applyChildMargin(child: Node, margin: Option[Insets]): Unit =
    jfxl.TilePane.setMargin(child, margin.orNull)
}

object TilePane {
  def tilePane(body: TilePane ?=> Unit = ())(using AbstractComponent): TilePane =
    DslLayer.child(new TilePane())(body)

  def prefColumns[C <: AbstractComponent](using scope: C)(using ev: C <:< TilePane): Int =
    ev(scope).node.getPrefColumns

  def prefColumns_=[C <: AbstractComponent](value: Int)(using
      scope: C
  )(using ev: C <:< TilePane): Unit = {
    val n = ev(scope).node
    FxThreadGuard.checkNodeMutation(n, "TilePane.prefColumns")
    n.setPrefColumns(value)
  }

  def prefColumns_=[C <: AbstractComponent, S <: Observable](value: S)(using
      scope: C
  )(using ev: C <:< TilePane, src: FxIntSource[S]): Unit = {
    val comp = ev(scope)
    comp.ownFx(src.observe(value) { v =>
      if (!comp.isDisposed) {
        FxThreadGuard.checkNodeMutation(comp.node, "TilePane.prefColumns")
        comp.node.setPrefColumns(v)
      }
    })
  }

  def prefRows[C <: AbstractComponent](using scope: C)(using ev: C <:< TilePane): Int =
    ev(scope).node.getPrefRows

  def prefRows_=[C <: AbstractComponent](value: Int)(using
      scope: C
  )(using ev: C <:< TilePane): Unit = {
    val n = ev(scope).node
    FxThreadGuard.checkNodeMutation(n, "TilePane.prefRows")
    n.setPrefRows(value)
  }

  def prefTileWidth[C <: AbstractComponent](using scope: C)(using ev: C <:< TilePane): Double =
    ev(scope).node.getPrefTileWidth

  def prefTileWidth_=[C <: AbstractComponent](value: Double)(using
      scope: C
  )(using ev: C <:< TilePane): Unit = {
    val n = ev(scope).node
    FxThreadGuard.checkNodeMutation(n, "TilePane.prefTileWidth")
    n.setPrefTileWidth(value)
  }

  def prefTileHeight[C <: AbstractComponent](using scope: C)(using ev: C <:< TilePane): Double =
    ev(scope).node.getPrefTileHeight

  def prefTileHeight_=[C <: AbstractComponent](value: Double)(using
      scope: C
  )(using ev: C <:< TilePane): Unit = {
    val n = ev(scope).node
    FxThreadGuard.checkNodeMutation(n, "TilePane.prefTileHeight")
    n.setPrefTileHeight(value)
  }
}

class GridPane extends PaneComponent[jfxl.GridPane] with HasAlignment with HasGaps {
  override protected def createNode(): jfxl.GridPane = new jfxl.GridPane()

  override private[ui] def getAlignmentValue: Pos = node.getAlignment
  override private[ui] def setAlignmentValue(value: Pos): Unit = {
    FxThreadGuard.checkNodeMutation(node, "GridPane.alignment")
    node.setAlignment(value)
  }

  override private[ui] def getHgapValue: Double = node.getHgap
  override private[ui] def setHgapValue(value: Double): Unit = {
    FxThreadGuard.checkNodeMutation(node, "GridPane.hgap")
    node.setHgap(value)
  }

  override private[ui] def getVgapValue: Double = node.getVgap
  override private[ui] def setVgapValue(value: Double): Unit = {
    FxThreadGuard.checkNodeMutation(node, "GridPane.vgap")
    node.setVgap(value)
  }

  override private[ui] def applyChildMargin(child: Node, margin: Option[Insets]): Unit =
    jfxl.GridPane.setMargin(child, margin.orNull)
}

object GridPane {
  def gridPane(body: GridPane ?=> Unit = ())(using AbstractComponent): GridPane =
    DslLayer.child(new GridPane())(body)

  def columnConstraints[C <: AbstractComponent](constraints: jfxl.ColumnConstraints*)(using
      scope: C
  )(using ev: C <:< GridPane): Unit = {
    val n = ev(scope).node
    FxThreadGuard.checkNodeMutation(n, "GridPane.columnConstraints")
    n.getColumnConstraints.setAll(constraints*)
  }

  def rowConstraints[C <: AbstractComponent](constraints: jfxl.RowConstraints*)(using
      scope: C
  )(using ev: C <:< GridPane): Unit = {
    val n = ev(scope).node
    FxThreadGuard.checkNodeMutation(n, "GridPane.rowConstraints")
    n.getRowConstraints.setAll(constraints*)
  }

  def gridLinesVisible[C <: AbstractComponent](using
      scope: C
  )(using ev: C <:< GridPane): Boolean =
    ev(scope).node.isGridLinesVisible

  def gridLinesVisible_=[C <: AbstractComponent](value: Boolean)(using
      scope: C
  )(using ev: C <:< GridPane): Unit = {
    val n = ev(scope).node
    FxThreadGuard.checkNodeMutation(n, "GridPane.gridLinesVisible")
    n.setGridLinesVisible(value)
  }

  def gridLinesVisible_=[C <: AbstractComponent, S <: Observable](value: S)(using
      scope: C
  )(using ev: C <:< GridPane, src: FxBooleanSource[S]): Unit = {
    val comp = ev(scope)
    comp.ownFx(src.observe(value) { v =>
      if (!comp.isDisposed) {
        FxThreadGuard.checkNodeMutation(comp.node, "GridPane.gridLinesVisible")
        comp.node.setGridLinesVisible(v)
      }
    })
  }
}

/** Multi-slot layout container (`top`, `bottom`, `left`, `right`, `center`). Direct children
  * without an explicit slot are rejected (§3.2 & §3.7).
  */
class BorderPane extends RegionComponent[jfxl.BorderPane] with FxChildHost {
  override protected def createNode(): jfxl.BorderPane = new jfxl.BorderPane()

  override private[ui] def attachChild(child: HostNode, before: Option[HostNode]): Unit =
    throw new IllegalArgumentException(
      "BorderPane rejects direct children; mount into top { ... }, bottom { ... }, left { ... }, right { ... }, or center { ... }."
    )

  override private[ui] def moveChild(child: HostNode, before: Option[HostNode]): Unit = ()

  override private[ui] def detachChild(child: HostNode): Unit = ()
}

object BorderPane {
  def borderPane(body: BorderPane ?=> Unit = ())(using AbstractComponent): BorderPane =
    DslLayer.child(new BorderPane())(body)

  def top(body: AbstractComponent ?=> Unit)(using
      scope: AbstractComponent,
      owner: BorderPane
  ): FxSlotComponent[Node] = {
    val bp   = DslLayer.innermostSlotOwner(owner, scope, "BorderPane.top")
    val slot = FxSlotComponent.propertySlot(
      "BorderPane.top",
      bp.node.topProperty(),
      jfxl.BorderPane.setMargin
    )
    DslLayer.child(slot)(body)(using scope)
  }

  def bottom(body: AbstractComponent ?=> Unit)(using
      scope: AbstractComponent,
      owner: BorderPane
  ): FxSlotComponent[Node] = {
    val bp   = DslLayer.innermostSlotOwner(owner, scope, "BorderPane.bottom")
    val slot = FxSlotComponent.propertySlot(
      "BorderPane.bottom",
      bp.node.bottomProperty(),
      jfxl.BorderPane.setMargin
    )
    DslLayer.child(slot)(body)(using scope)
  }

  def left(body: AbstractComponent ?=> Unit)(using
      scope: AbstractComponent,
      owner: BorderPane
  ): FxSlotComponent[Node] = {
    val bp   = DslLayer.innermostSlotOwner(owner, scope, "BorderPane.left")
    val slot = FxSlotComponent.propertySlot(
      "BorderPane.left",
      bp.node.leftProperty(),
      jfxl.BorderPane.setMargin
    )
    DslLayer.child(slot)(body)(using scope)
  }

  def right(body: AbstractComponent ?=> Unit)(using
      scope: AbstractComponent,
      owner: BorderPane
  ): FxSlotComponent[Node] = {
    val bp   = DslLayer.innermostSlotOwner(owner, scope, "BorderPane.right")
    val slot = FxSlotComponent.propertySlot(
      "BorderPane.right",
      bp.node.rightProperty(),
      jfxl.BorderPane.setMargin
    )
    DslLayer.child(slot)(body)(using scope)
  }

  def center(body: AbstractComponent ?=> Unit)(using
      scope: AbstractComponent,
      owner: BorderPane
  ): FxSlotComponent[Node] = {
    val bp   = DslLayer.innermostSlotOwner(owner, scope, "BorderPane.center")
    val slot = FxSlotComponent.propertySlot(
      "BorderPane.center",
      bp.node.centerProperty(),
      jfxl.BorderPane.setMargin
    )
    DslLayer.child(slot)(body)(using scope)
  }
}
