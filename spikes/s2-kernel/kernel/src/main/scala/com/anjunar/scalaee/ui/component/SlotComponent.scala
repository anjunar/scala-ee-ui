package com.anjunar.scalaee.ui.component

/** A virtual child that stands for one named place of a container (6.2). scala-jfx's `SlotComponent`, with the native
  * place reached through two functions instead of a JavaFX property.
  */
class SlotComponent(
    slotName: String,
    getter: () => HostNode | Null,
    setter: (HostNode | Null) => Unit
) extends AbstractComponent
    with ChildHost:

  private var ownedContent: HostNode | Null = null

  override final def isVirtual: Boolean                 = true
  override private[ui] final def createHostNode(): Null = null

  override private[ui] def attachChild(child: HostNode, before: Option[HostNode]): Unit =
    val current = getter()
    if current != null && (current ne child) then
      throw new IllegalStateException(s"Slot '$slotName' already holds a mounted child.")
    ownedContent = child
    setter(child)

  override private[ui] def moveChild(child: HostNode, before: Option[HostNode]): Unit = ()

  override private[ui] def detachChild(child: HostNode): Unit =
    if getter() eq child then setter(null)
    if ownedContent eq child then ownedContent = null

  override protected def onDispose(): Unit =
    if ownedContent != null then
      if getter() eq ownedContent then setter(null)
      ownedContent = null
