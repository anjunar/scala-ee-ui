package com.anjunar.scalaee.ui.javafx.component

import com.anjunar.scalaee.ui.component.{AbstractComponent, ChildHost, HostNode}
import javafx.geometry.Insets
import javafx.scene.Node

import scala.annotation.tailrec

/** A JavaFX container as a child host (13.1): the core's `ChildHost` with scala-jfx's margin hook, and the focus rules
  * that scala-jfx's `Runtime` applied to every move and reorder (6.5): a reorder keeps the child that holds the focus in
  * place, a move gives the focus back to its owner and restores a text control's selection.
  */
trait FxChildHost extends ChildHost { self: AbstractComponent =>

  private[ui] def applyChildMargin(child: Node, margin: Option[Insets]): Unit = ()

  override private[ui] def pinnedChild(wanted: IndexedSeq[AbstractComponent]): Int =
    wanted.indexWhere(FxFocus.containsFocusOwner)

  override private[ui] def captureFocus(moving: Seq[HostNode]): () => Unit =
    FxFocus.capture(moving) match {
      case Some(restore) => restore
      case None          => ChildHost.noRestore
    }
}

/** scala-jfx's focus helpers, which purely use javafx-graphics (Node, Parent, Scene). */
object FxFocus {

  /** `scala-ee-ui-javafx` does not depend on `javafx-controls`; the controls register here how a `TextInputControl`'s
    * caret and anchor are kept.
    */
  @volatile private[ui] var textSelectionHook: Node => Option[() => Unit] = _ => None

  private[ui] def containsFocusOwner(component: AbstractComponent): Boolean =
    component.physicalHosts.exists {
      case jfx: JfxHostNode[?] =>
        val node  = jfx.node
        val scene = node.getScene
        scene != null && scene.getFocusOwner != null && isAncestorOrSame(node, scene.getFocusOwner)
      case _ => false
    }

  /** The focus owner inside `hosts`, and how to give it back its focus and selection. */
  private[ui] def capture(hosts: Seq[HostNode]): Option[() => Unit] =
    hosts.iterator.collect { case jfx: JfxHostNode[?] => jfx.node }.flatMap { root =>
      val scene = root.getScene
      if (scene != null && scene.getFocusOwner != null && isAncestorOrSame(root, scene.getFocusOwner)) {
        val focused   = scene.getFocusOwner
        val selection = textSelectionHook(focused)
        Some { () =>
          focused.requestFocus()
          selection.foreach(_.apply())
        }
      } else None
    }.nextOption()

  @tailrec
  private def isAncestorOrSame(ancestor: Node, candidate: Node | Null): Boolean =
    if (candidate == null) false
    else if (candidate eq ancestor) true
    else isAncestorOrSame(ancestor, candidate.getParent)
}
