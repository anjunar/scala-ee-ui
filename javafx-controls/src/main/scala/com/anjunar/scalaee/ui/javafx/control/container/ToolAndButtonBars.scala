package com.anjunar.scalaee.ui.javafx.control.container

import com.anjunar.scalaee.ui.javafx.component.FxChildHost
import com.anjunar.scalaee.ui.component.{AbstractComponent, HostNode}
import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.ui.javafx.control.ControlComponent
import com.anjunar.scalaee.ui.javafx.component.ObservableListChildHost
import com.anjunar.scalaee.ui.javafx.dsl.HasOrientation
import com.anjunar.scalaee.ui.javafx.fx.FxThreadGuard
import javafx.geometry.Orientation
import javafx.scene.{Node, control as jfxc}

class ToolBar extends ControlComponent[jfxc.ToolBar] with FxChildHost with HasOrientation {
  override protected def createNode(): jfxc.ToolBar = new jfxc.ToolBar()

  override private[ui] def getOrientationValue: Orientation = node.getOrientation
  override private[ui] def setOrientationValue(value: Orientation): Unit = {
    FxThreadGuard.checkNodeMutation(node, "ToolBar.orientation")
    node.setOrientation(value)
  }

  override private[ui] def attachChild(child: HostNode, before: Option[HostNode]): Unit =
    ObservableListChildHost.attach(node, node.getItems, child, before, "ToolBar")

  override private[ui] def moveChild(child: HostNode, before: Option[HostNode]): Unit =
    ObservableListChildHost.move(node, node.getItems, child, before, "ToolBar")

  override private[ui] def detachChild(child: HostNode): Unit =
    ObservableListChildHost.detach(node, node.getItems, child, "ToolBar")
}

object ToolBar {
  def toolBar(body: ToolBar ?=> Unit = ())(using AbstractComponent): ToolBar =
    DslLayer.child(new ToolBar())(body)
}

class ButtonBar extends ControlComponent[jfxc.ButtonBar] with FxChildHost {
  override protected def createNode(): jfxc.ButtonBar = new jfxc.ButtonBar()

  override private[ui] def attachChild(child: HostNode, before: Option[HostNode]): Unit =
    ObservableListChildHost.attach(node, node.getButtons, child, before, "ButtonBar")

  override private[ui] def moveChild(child: HostNode, before: Option[HostNode]): Unit =
    ObservableListChildHost.move(node, node.getButtons, child, before, "ButtonBar")

  override private[ui] def detachChild(child: HostNode): Unit =
    ObservableListChildHost.detach(node, node.getButtons, child, "ButtonBar")
}

object ButtonBar {
  def buttonBar(buttonOrder: String = "")(body: ButtonBar ?=> Unit = ())(using
      AbstractComponent
  ): ButtonBar =
    DslLayer.child(new ButtonBar()) { bb ?=>
      if (buttonOrder != null && buttonOrder.nonEmpty) bb.node.setButtonOrder(buttonOrder)
      body(using bb)
    }

  def buttonData[C <: AbstractComponent](data: jfxc.ButtonBar.ButtonData)(using
      scope: C
  )(using ev: C <:< com.anjunar.scalaee.ui.javafx.component.NodeComponent[?]): Unit = {
    val n = ev(scope).node
    FxThreadGuard.checkNodeMutation(n, "ButtonBar.buttonData")
    jfxc.ButtonBar.setButtonData(n, data)
  }
}
