package com.anjunar.scalaee.ui.component

/** A native node as the kernel sees it (ARCHITECTURE 6.1). */
trait HostNode:
  def underlying: Any

/** A component that takes physical children. A backend implements it; only the kernel calls it (6.2). */
trait ChildHost:
  self: AbstractComponent =>

  private[ui] def attachChild(child: HostNode, before: Option[HostNode]): Unit
  private[ui] def moveChild(child: HostNode, before: Option[HostNode]): Unit
  private[ui] def detachChild(child: HostNode): Unit

  /** A node that exists already and becomes `child`'s (6.4). `None` has one created. */
  private[ui] def adoptChild(child: AbstractComponent): Option[HostNode] = None

  /** The index into `wanted` of a child that must not move during a reorder (JavaFX: the one holding the focus);
    * -1 for none (6.5).
    */
  private[ui] def pinnedChild(wanted: IndexedSeq[AbstractComponent]): Int = -1

  /** Called before a move with the nodes that move; the result runs after the move and after its rollback. JavaFX
    * returns the focus to its owner and restores a text selection (6.5).
    */
  private[ui] def captureFocus(moving: Seq[HostNode]): () => Unit = ChildHost.noRestore

object ChildHost:
  private[ui] val noRestore: () => Unit = () => ()
