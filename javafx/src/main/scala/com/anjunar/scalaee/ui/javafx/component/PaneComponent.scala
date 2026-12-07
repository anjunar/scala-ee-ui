package com.anjunar.scalaee.ui.javafx.component

import com.anjunar.scalaee.ui.component.HostNode
import com.anjunar.scalaee.ui.javafx.fx.FxThreadGuard
import javafx.collections.ObservableList
import javafx.scene.{Node, layout as jfxl}

/** Helper implementing [[FxChildHost]] operations against a JavaFX `ObservableList[Node]` with
  * explicit duplicate-child protection and thread-guard checks.
  */
private[ui] object ObservableListChildHost {

  def extractNode(hostNode: HostNode, ownerName: String): Node = hostNode match {
    case jfx: JfxHostNode[?] => jfx.node
    case other               =>
      throw new IllegalArgumentException(
        s"$ownerName accepts only JavaFX Node children, got '${other.underlying.getClass.getSimpleName}'."
      )
  }

  def attach(
      ownerNode: Node | Null,
      list: ObservableList[Node],
      child: HostNode,
      before: Option[HostNode],
      ownerName: String
  ): Unit = {
    if (ownerNode != null) FxThreadGuard.checkNodeMutation(ownerNode, "attachChild")
    val childNode = extractNode(child, ownerName)
    if (list.contains(childNode)) {
      throw new IllegalArgumentException(
        s"Duplicate JavaFX child '${childNode.getClass.getSimpleName}' in $ownerName."
      )
    }
    before match {
      case Some(refHost) =>
        val refNode = extractNode(refHost, ownerName)
        val idx     = list.indexOf(refNode)
        if (idx >= 0) list.add(idx, childNode)
        else list.add(childNode)
      case None =>
        list.add(childNode)
    }
  }

  def move(
      ownerNode: Node | Null,
      list: ObservableList[Node],
      child: HostNode,
      before: Option[HostNode],
      ownerName: String
  ): Unit = {
    if (ownerNode != null) FxThreadGuard.checkNodeMutation(ownerNode, "moveChild")
    val childNode = extractNode(child, ownerName)
    val oldIdx    = list.indexOf(childNode)
    if (oldIdx < 0) return

    val targetIdx = before match {
      case Some(refHost) =>
        val idx = list.indexOf(extractNode(refHost, ownerName))
        if (idx >= 0) idx else list.size()
      case None =>
        list.size()
    }

    val adjustedIdx = if (oldIdx < targetIdx) targetIdx - 1 else targetIdx
    if (oldIdx != adjustedIdx) {
      list.remove(oldIdx)
      list.add(adjustedIdx, childNode)
    }
  }

  def detach(
      ownerNode: Node | Null,
      list: ObservableList[Node],
      child: HostNode,
      ownerName: String
  ): Unit = {
    if (ownerNode != null) FxThreadGuard.checkNodeMutation(ownerNode, "detachChild")
    val childNode = extractNode(child, ownerName)
    list.remove(childNode)
  }
}

abstract class PaneComponent[N <: jfxl.Pane] extends RegionComponent[N] with FxChildHost {

  override private[ui] def attachChild(child: HostNode, before: Option[HostNode]): Unit =
    ObservableListChildHost.attach(
      node,
      node.getChildren,
      child,
      before,
      getClass.getSimpleName
    )

  override private[ui] def moveChild(child: HostNode, before: Option[HostNode]): Unit =
    ObservableListChildHost.move(
      node,
      node.getChildren,
      child,
      before,
      getClass.getSimpleName
    )

  override private[ui] def detachChild(child: HostNode): Unit =
    ObservableListChildHost.detach(
      node,
      node.getChildren,
      child,
      getClass.getSimpleName
    )
}
