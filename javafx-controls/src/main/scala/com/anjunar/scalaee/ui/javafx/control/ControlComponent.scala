package com.anjunar.scalaee.ui.javafx.control

import com.anjunar.scalaee.ui.javafx.component.{FxChildHost, FxFocus}
import com.anjunar.scalaee.ui.component.{HostNode, Runtime}
import com.anjunar.scalaee.ui.javafx.component.RegionComponent
import com.anjunar.scalaee.ui.javafx.dsl.HasAlignment
import com.anjunar.scalaee.ui.javafx.fx.FxThreadGuard
import javafx.beans.property.Property
import javafx.geometry.Pos
import javafx.scene.{Node, control as jfxc}

private[control] object ControlRuntimeHooks {
  @volatile private var installed = false

  def ensureInstalled(): Unit =
    if (!installed) {
      installed = true
      FxFocus.textSelectionHook = {
        case tic: jfxc.TextInputControl =>
          val anchor = tic.getAnchor
          val caret  = tic.getCaretPosition
          Some(() => tic.selectRange(anchor, caret))
        case _ =>
          None
      }
    }
}

abstract class ControlComponent[N <: jfxc.Control]
    extends RegionComponent[N]
    with HasContextMenu {
  ControlRuntimeHooks.ensureInstalled()

  final def controlNode: jfxc.Control = node

  override private[ui] def contextMenuProperty: javafx.beans.property.ObjectProperty[jfxc.ContextMenu] = {
    val ctrl = controlNode
    FxThreadGuard.checkNodeMutation(ctrl, "Control.contextMenu")
    ctrl.contextMenuProperty()
  }
}

abstract class LabeledComponent[N <: jfxc.Labeled]
    extends ControlComponent[N]
    with FxChildHost
    with HasAlignment
    with HasText
    with HasGraphicSlot {

  final def labeledNode: jfxc.Labeled = node

  override private[ui] def getAlignmentValue: Pos = labeledNode.getAlignment
  override private[ui] def setAlignmentValue(value: Pos): Unit = {
    FxThreadGuard.checkNodeMutation(labeledNode, "Labeled.alignment")
    labeledNode.setAlignment(value)
  }

  override private[ui] def getTextValue: String = Option(labeledNode.getText).getOrElse("")
  override private[ui] def setTextValue(value: String): Unit = {
    FxThreadGuard.checkNodeMutation(labeledNode, "Labeled.text")
    labeledNode.setText(value)
  }

  override private[ui] def graphicProperty: Property[Node] = labeledNode.graphicProperty()

  override private[ui] def attachChild(child: HostNode, before: Option[HostNode]): Unit =
    throw new IllegalArgumentException(
      s"${getClass.getSimpleName} rejects direct children; mount into graphic { ... }."
    )

  override private[ui] def moveChild(child: HostNode, before: Option[HostNode]): Unit = ()
  override private[ui] def detachChild(child: HostNode): Unit                         = ()
}
