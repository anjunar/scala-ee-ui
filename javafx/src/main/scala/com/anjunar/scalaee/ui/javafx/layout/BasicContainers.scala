package com.anjunar.scalaee.ui.javafx.layout

import com.anjunar.scalaee.ui.javafx.component.FxChildHost
import com.anjunar.scalaee.ui.component.{AbstractComponent, HostNode}
import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.ui.javafx.component.{NodeComponent, ObservableListChildHost, PaneComponent, RegionComponent}
import javafx.scene.{Group as JfxGroup, layout as jfxl}

class Region extends RegionComponent[jfxl.Region] {
  override protected def createNode(): jfxl.Region = new jfxl.Region()
}

object Region {
  def region(body: Region ?=> Unit = ())(using AbstractComponent): Region =
    DslLayer.child(new Region())(body)
}

class Pane extends PaneComponent[jfxl.Pane] {
  override protected def createNode(): jfxl.Pane = new jfxl.Pane()
}

object Pane {
  def pane(body: Pane ?=> Unit = ())(using AbstractComponent): Pane =
    DslLayer.child(new Pane())(body)
}

class Group extends NodeComponent[JfxGroup] with FxChildHost {
  override protected def createNode(): JfxGroup = new JfxGroup()

  override private[ui] def attachChild(child: HostNode, before: Option[HostNode]): Unit =
    ObservableListChildHost.attach(node, node.getChildren, child, before, "Group")

  override private[ui] def moveChild(child: HostNode, before: Option[HostNode]): Unit =
    ObservableListChildHost.move(node, node.getChildren, child, before, "Group")

  override private[ui] def detachChild(child: HostNode): Unit =
    ObservableListChildHost.detach(node, node.getChildren, child, "Group")
}

object Group {
  def group(body: Group ?=> Unit = ())(using AbstractComponent): Group =
    DslLayer.child(new Group())(body)
}
