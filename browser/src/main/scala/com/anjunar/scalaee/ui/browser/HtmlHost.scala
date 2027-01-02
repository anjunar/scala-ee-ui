package com.anjunar.scalaee.ui.browser

import com.anjunar.scalaee.ui.component.{AbstractComponent, ChildHost, HostNode, Markers}
import com.anjunar.scalaee.ui.html.{ElementComponent, TextComponent}
import com.anjunar.scalaee.ui.statement

/** The browser's child host (6.2, 7.6, 12.1): an element, or a root's container. It creates its children's nodes where
  * its own are (1.x `DomCursor` and `SsrCursor`), delimits each virtual child with comment anchors (6.3), and while a
  * hydration is open claims its children from the stream of server nodes it holds (1.x `HydratingCursor`).
  *
  * A mount claims where 1.x's cursor claimed: where it appends to its parent while the session is open. A component
  * inserted before a later sibling is inserted, as 1.x's `before(node)` inserted during hydration.
  */
trait HtmlHost extends ChildHost {
  self: AbstractComponent =>

  /** The server nodes this host's children claim, while it was adopted and its hydration is open. */
  private[ui] var _stream: ClaimStream | Null = null

  /** Where this host's children's nodes are created and inserted. */
  private[ui] def nodeParent: NodeParent

  // The kernel attaches a connected node only in a move, and captures the focus and the selection before it moves
  // anything (captureFocus).
  override private[ui] def attachChild(child: HostNode, before: Option[HostNode]): Unit =
    nodeParent.placeBefore(child, before)

  override private[ui] def moveChild(child: HostNode, before: Option[HostNode]): Unit =
    nodeParent.placeBefore(child, before)

  /** 1.x kept the focus and the selection for each node it moved (`DomMove.insert`); a move here keeps them once for
    * all the nodes it moves, a row and its anchors, or every row a reorder moves (6.5, UI2).
    */
  override private[ui] def captureFocus(moving: Seq[HostNode]): () => Unit = {
    val nodes = moving.flatMap(DomNodes.option)
    if (nodes.isEmpty) ChildHost.noRestore else DomMove.capture(nodes)
  }

  override private[ui] def detachChild(child: HostNode): Unit =
    nodeParent.removeChild(child)

  /** A node moves from another element in one step, as 1.x's `DomMove.insert` moved it (D6). */
  override private[ui] def movesFrom(source: ChildHost): Boolean = source.isInstanceOf[HtmlHost]

  /** 1.x checked a protected node before anything changed (`Runtime.unmount`). */
  override private[ui] def checkDetach(child: AbstractComponent): Unit =
    child.physicalHosts.foreach(HostMutationGuard.checkRemoval)

  override private[ui] def adoptChild(child: AbstractComponent): Option[HostNode] = {
    val stream = claimingStream(child)
    if (stream == null) None
    else
      child match {
        case element: ElementComponent =>
          val node = stream.claimElement(element.elementName)
          element._stream = stream.sub(node)
          Some(new DomHostElement(node))
        case _: TextComponent =>
          Some(new DomTextNode(stream.claimText()))
        case other =>
          throw new IllegalStateException(
            s"'${other.getClass.getSimpleName}' has a node of its own but is neither an element nor a text; it cannot be hydrated."
          )
      }
  }

  override private[ui] def createChild(child: AbstractComponent): HostNode | Null =
    child match {
      case element: ElementComponent => nodeParent.newElement(element.elementName, element.isSvg)
      case text: TextComponent       => nodeParent.newText(text.getText)
      case other                     => other.createHostNode()
    }

  override private[ui] def usesMarkers: Boolean = nodeParent.usesComments

  override private[ui] def markVirtual(child: AbstractComponent, before: Option[HostNode]): Markers | Null = {
    if (!AnchorLabels.hasRange(child)) return null
    val label  = AnchorLabels.of(child)
    val stream = claimingStream(child)
    if (stream != null) {
      val adopt = child match {
        case adopting: AdoptsHydratedContent => adopting.adoptsHydratedContent
        case _                               => false
      }
      val range = stream.range(label, adopt)
      new BrowserMarkers(new DomCommentNode(range.start), new DomCommentNode(range.end), range.adopted, range.inner)
    } else {
      val start = nodeParent.newComment(s"ui:$label:start")
      val end   = nodeParent.newComment(s"ui:$label:end")
      attachChild(start, before)
      try attachChild(end, before)
      catch {
        case error: Throwable =>
          try detachChild(start)
          catch { case cleanup: Throwable => if (cleanup ne error) error.addSuppressed(cleanup) }
          throw error
      }
      new BrowserMarkers(start, end, Nil, null)
    }
  }

  /** A virtual child claims the server's nodes of its range while it composes; what it mounts later is inserted before its
    * end anchor, as 1.x's mount point did after the initial composition and `Runtime.contentCursor` did for any virtual
    * host. A child that composes late from its range ends its claims itself ([[ComposesLate]]).
    */
  override private[ui] def composedVirtual(child: AbstractComponent): Unit =
    if (!child.isInstanceOf[ComposesLate]) BrowserMarkers.finishClaims(child)

  /** The open stream `child` claims from, or `null` when it is inserted: below this host directly its own stream, below
    * a virtual component the stream of that component's range. A virtual component without anchors, a keyed entry
    * (D5), puts its nodes into its own parent's run, so the walk passes it; every other virtual component below this
    * host has anchors. Each level passed must be appended as the last child, as the child itself.
    */
  private def claimingStream(child: AbstractComponent): ClaimStream | Null = {
    var current = child
    var parent  = child.parent.orNull
    while (parent != null && !(parent eq this) && parent._markers == null && parent.isVirtual) {
      if (!(parent._children.last eq current)) return null
      current = parent
      parent = parent.parent.orNull
    }
    val stream =
      if (parent == null || (parent eq this)) _stream
      else
        parent._markers match {
          case markers: BrowserMarkers => markers.stream
          case _                       => null
        }
    if (stream == null || !stream.isOpen) null
    else if (parent != null && !(parent._children.last eq current)) null
    else stream
  }
}

/** A virtual component's anchors in the browser, and, while it was claimed from the server and its hydration is open,
  * the stream over what lies between them (1.x `VirtualHost`).
  */
final class BrowserMarkers private[browser] (
    val start: CommentNode,
    val end: CommentNode,
    override val adopted: Seq[HostNode],
    private[browser] val stream: ClaimStream | Null
) extends Markers

private[ui] object BrowserMarkers {

  /** Ends the claims of `component`'s range: from now on, what it mounts is inserted. */
  def finishClaims(component: AbstractComponent): Unit =
    component._markers match {
      case markers: BrowserMarkers if markers.stream != null => markers.stream.nn.finish()
      case _                                                 => ()
    }
}

/** A virtual component whose first content is built after its compose, when a future completes, and claims the server's
  * nodes then, as 1.x's `FetchComponent` did with the cursor it captured. It ends its claims itself with
  * `BrowserMarkers.finishClaims` once that content is built.
  */
private[ui] trait ComposesLate {
  self: AbstractComponent =>
}

/** A virtual component that adopts its server-rendered range during hydration without validating it, because its
  * content is not known until later: a route whose loader is still running (1.x `adoptsHydratedContent`).
  */
trait AdoptsHydratedContent {
  self: AbstractComponent =>
  private[ui] def adoptsHydratedContent: Boolean = true
}

/** The label of a virtual component's anchors, `ui:<label>:start` (12.2): its class name, as in 1.x. The core's
  * statements have names of their own; where 1.x had the same construct, its name is used, so that the server's markup
  * stays 1.1.7's (UI2, D2, B-UI3).
  */
private[browser] object AnchorLabels {
  def of(component: AbstractComponent): String =
    component match {
      case _: statement.Condition           => "Condition"
      case _: statement.Foreach[?]          => "Foreach"
      case _: statement.Dynamic[?]          => "DynamicComponentRenderer"
      case _: statement.KeyedChildren[?, ?] => "KeyedChildren"
      case _ =>
        component.parent.orNull match {
          case _: statement.Condition  => "ConditionalBody"
          case _: statement.Foreach[?] => "ForeachItem"
          case _                       => component.getClass.getSimpleName
        }
    }

  /** Whether a virtual component gets anchors. A keyed entry does not: 1.x's keyed children were elements with no range
    * of their own, and an entry's position, moves and hydration need none (D5, B-UI3).
    */
  def hasRange(component: AbstractComponent): Boolean =
    !component.parent.exists(_.isInstanceOf[statement.KeyedChildren[?, ?]])
}
