package com.anjunar.scalaee.ui.component

/** A native node as the kernel sees it (ARCHITECTURE 6.1). */
trait HostNode:
  def underlying: Any

/** The two nodes that delimit a virtual component's run of nodes, where a backend uses markers (6.3): the browser's
  * comment anchors. Nodes a backend adopted between them without a component of their own belong to the component and
  * leave with it.
  */
trait Markers:
  def start: HostNode
  def end: HostNode
  def adopted: Seq[HostNode] = Nil

/** A component that takes physical children. A backend implements it; only the kernel calls it (6.2). */
trait ChildHost:
  self: AbstractComponent =>

  private[ui] def attachChild(child: HostNode, before: Option[HostNode]): Unit
  private[ui] def moveChild(child: HostNode, before: Option[HostNode]): Unit
  private[ui] def detachChild(child: HostNode): Unit

  /** A node that exists already and becomes `child`'s (6.4). `None` has one created. */
  private[ui] def adoptChild(child: AbstractComponent): Option[HostNode] = None

  /** Creates `child`'s node when none was adopted. The default asks the component. A backend whose nodes depend on the
    * render rather than on the component, as the browser's are DOM or string nodes, creates them here (UI2, D1).
    */
  private[ui] def createChild(child: AbstractComponent): HostNode | Null = child.createHostNode()

  /** Whether this host delimits each virtual child's run of nodes with markers (6.3). Only the browser's do. */
  private[ui] def usesMarkers: Boolean = false

  /** The markers of the virtual `child`: created and attached before `before`, or adopted (6.3, 6.4); `null` for a child
    * that needs none, whose nodes then stand in the run of its parent's as a slot's do (UI2, D5). Called only when
    * `usesMarkers`.
    */
  private[ui] def markVirtual(child: AbstractComponent, before: Option[HostNode]): Markers | Null =
    throw new UnsupportedOperationException(s"'${getClass.getSimpleName}' uses no markers.")

  /** Called when the virtual `child`, whose markers this host made, has composed: its first content is built. The browser
    * ends its claims of the server's nodes there, so that what the child mounts later is inserted, as 1.x's mount point
    * inserted after its initial composition (UI2).
    */
  private[ui] def composedVirtual(child: AbstractComponent): Unit = ()

  /** Called before `child`, mounted into this host, leaves its place (unmounted, moved or reordered), while nothing has
    * changed yet: a host may refuse by throwing, as the browser's mutation guard does for a protected node (UI2).
    */
  private[ui] def checkDetach(child: AbstractComponent): Unit = ()

  /** The index into `wanted` of a child that must not move during a reorder (JavaFX: the one holding the focus);
    * -1 for none (6.5).
    */
  private[ui] def pinnedChild(wanted: IndexedSeq[AbstractComponent]): Int = -1

  /** Whether attaching a node that `source` holds moves it here in one step, so that a move between the two hosts does
    * not detach it first. The DOM moves a connected node with `moveBefore` or `insertBefore` and keeps its focus, its
    * selection and an iframe's document, which a detach would lose (UI2, D6).
    */
  private[ui] def movesFrom(source: ChildHost): Boolean = false

  /** Called once before a move or a reorder with all the nodes that move; the result runs after them, and after a
    * move's rollback. JavaFX returns the focus to its owner and restores a text selection; the browser keeps the focus
    * and the document's selection (6.5, UI2).
    */
  private[ui] def captureFocus(moving: Seq[HostNode]): () => Unit = ChildHost.noRestore

object ChildHost:
  private[ui] val noRestore: () => Unit = () => ()
