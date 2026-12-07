package com.anjunar.scalaee.ui.javafx.control

import com.anjunar.scalaee.ui.javafx.component.FxChildHost
import com.anjunar.scalaee.ui.component.{AbstractComponent, HostNode}
import javafx.collections.ObservableList
import scala.reflect.ClassTag

private[control] final class NativeHostNode[A <: AnyRef](val underlying: A) extends HostNode

abstract class NativeComponent[A <: AnyRef] extends AbstractComponent {
  private var nativeRef: A | Null = null

  protected def createNative(): A

  final def native: A = {
    checkAlive("native")
    Option(nativeRef).getOrElse(
      throw new IllegalStateException(s"${getClass.getSimpleName} is not mounted.")
    )
  }

  override private[ui] final def createHostNode(): HostNode = {
    val value = createNative()
    nativeRef = value
    new NativeHostNode(value)
  }

  override protected def onDispose(): Unit = {
    nativeRef = null
    super.onDispose()
  }
}

private[control] trait NativeListHost[A <: AnyRef] extends FxChildHost { self: AbstractComponent =>
  protected def nativeChildren: ObservableList[A]
  protected def childType: ClassTag[A]

  private def extract(child: HostNode): A = child match {
    case host: NativeHostNode[?] if childType.runtimeClass.isInstance(host.underlying) =>
      host.underlying.asInstanceOf[A]
    case _ =>
      throw new IllegalArgumentException(
        s"${getClass.getSimpleName} accepts only ${childType.runtimeClass.getSimpleName} children."
      )
  }

  private def insertionIndex(children: ObservableList[A], before: Option[HostNode]): Int =
    before.map(ref => children.indexOf(extract(ref))).filter(_ >= 0).getOrElse(children.size())

  override private[ui] def attachChild(child: HostNode, before: Option[HostNode]): Unit = {
    val children = nativeChildren
    val value    = extract(child)
    require(!children.contains(value), s"Duplicate child in ${getClass.getSimpleName}.")
    children.add(insertionIndex(children, before), value)
  }

  override private[ui] def moveChild(child: HostNode, before: Option[HostNode]): Unit = {
    val children = nativeChildren
    val value    = extract(child)
    val oldIndex = children.indexOf(value)
    require(oldIndex >= 0, "Cannot move an unattached child.")
    val target   = insertionIndex(children, before)
    val newIndex = if (oldIndex < target) target - 1 else target
    if (newIndex != oldIndex) {
      children.remove(oldIndex)
      children.add(newIndex, value)
    }
  }

  override private[ui] def detachChild(child: HostNode): Unit =
    nativeChildren.remove(extract(child))
}
