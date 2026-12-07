package com.anjunar.scalaee.ui.javafx.component

import com.anjunar.scalaee.ui.component.{AbstractComponent, HostNode}
import com.anjunar.scalaee.ui.javafx.fx.FxThreadGuard
import javafx.beans.property.Property
import javafx.geometry.Insets
import javafx.scene.Node

/** Virtual single-slot child host used by multi-slot containers (e.g. BorderPane, Labeled.graphic, Tab.content,
  * DialogPane): scala-jfx's `SlotComponent` on the core (13.1). It stays generic over what the slot holds (a node, a
  * menu item, a tab), which the core's `SlotComponent`, a slot of host nodes, is not.
  */
class FxSlotComponent[T <: AnyRef](
    slotName: String,
    getter: () => T | Null,
    setter: (T | Null) => Unit,
    extractValue: HostNode => T,
    marginSetter: (Node, Insets | Null) => Unit = (_, _) => ()
) extends AbstractComponent
    with FxChildHost {

  private var ownedContent: T | Null = null

  override final def isVirtual: Boolean                 = true
  override private[ui] final def createHostNode(): Null = null

  override private[ui] def attachChild(child: HostNode, before: Option[HostNode]): Unit = {
    val value   = extractValue(child)
    val current = getter()
    if (current != null && (current ne value)) {
      throw new IllegalStateException(
        s"Slot '$slotName' already holds a mounted child (${current.getClass.getSimpleName})."
      )
    }
    ownedContent = value
    setter(value)
  }

  override private[ui] def moveChild(child: HostNode, before: Option[HostNode]): Unit = ()

  override private[ui] def detachChild(child: HostNode): Unit = {
    val value = extractValue(child)
    if (getter() eq value) {
      setter(null)
    }
    if (ownedContent eq value) {
      ownedContent = null
    }
  }

  override private[ui] def applyChildMargin(child: Node, margin: Option[Insets]): Unit =
    marginSetter(child, margin.orNull)

  override protected def onDispose(): Unit =
    if (ownedContent != null) {
      if (getter() eq ownedContent) {
        setter(null)
      }
      ownedContent = null
    }
}

object FxSlotComponent {
  private[ui] def propertySlot(
      slotName: String,
      property: Property[Node],
      marginSetter: (Node, Insets | Null) => Unit = (_, _) => ()
  ): FxSlotComponent[Node] =
    nodeSlot(
      slotName,
      () => property.getValue,
      value => {
        property.getBean match {
          case owner: Node => FxThreadGuard.checkNodeMutation(owner, slotName)
          case _           => ()
        }
        property.setValue(value)
      },
      marginSetter
    )

  def nodeSlot(
      slotName: String,
      getter: () => Node | Null,
      setter: (Node | Null) => Unit,
      marginSetter: (Node, Insets | Null) => Unit = (_, _) => ()
  ): FxSlotComponent[Node] =
    new FxSlotComponent[Node](
      slotName = slotName,
      getter = getter,
      setter = setter,
      extractValue = {
        case jfx: JfxHostNode[?] => jfx.node
        case other               =>
          throw new IllegalArgumentException(
            s"Slot '$slotName' requires a JavaFX Node, got ${other.underlying.getClass.getSimpleName}."
          )
      },
      marginSetter = marginSetter
    )
}

/** Where a root's node goes when it has no container in the tree: the caller keeps it (a scene's root, a stage, a test
  * that mounts a `VBox` on its own). scala-jfx mounted such a root without a host; the core asks for one (6.6).
  */
private[ui] final class FxRootHost extends AbstractComponent with FxChildHost {
  override private[ui] def createHostNode(): Null                                    = null
  override private[ui] def attachChild(child: HostNode, before: Option[HostNode]): Unit = ()
  override private[ui] def moveChild(child: HostNode, before: Option[HostNode]): Unit   = ()
  override private[ui] def detachChild(child: HostNode): Unit                           = ()
}
