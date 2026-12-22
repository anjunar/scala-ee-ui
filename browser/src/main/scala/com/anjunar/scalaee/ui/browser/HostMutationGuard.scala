package com.anjunar.scalaee.ui.browser

import com.anjunar.scalaee.property.Subscription
import com.anjunar.scalaee.ui.component.HostNode
import org.scalajs.dom

/** A scoped write barrier, not an input controller or scheduler. Native browser changes are deliberately unaffected.
  * Release the lease before retrying a projection or unmounting its host.
  *
  * 1.1.7's guard; a node says itself whether another lies below it (D3), so the guard knows neither backend.
  */
object HostMutationGuard {
  private final class Lease(val root: HtmlNode)
  // Only active, explicitly owned leases are retained. No per-node registry or editor state. A server on the JVM renders
  // several trees at once: a change replaces the list, and a check reads it without a lock.
  @volatile private var leases: List[Lease] = Nil

  def protect(root: HostNode): Subscription = {
    val node = root match {
      case html: HtmlNode => html
      case _              => throw new IllegalArgumentException("Mutation guards require a DOM or SSR host.")
    }
    val lease = new Lease(node)
    synchronized { leases = leases :+ lease }
    Subscription.onClose { synchronized { leases = leases.filterNot(_ eq lease) } }
  }

  def checkWrite(node: HostNode): Unit =
    if (leases.nonEmpty && leases.exists(lease => contains(lease.root, node))) throw new HostWriteBlocked

  def checkRemoval(node: HostNode): Unit =
    if (
      leases.nonEmpty &&
      leases.exists(lease => contains(lease.root, node) || (node match {
        case html: HtmlNode => html.containsNode(lease.root)
        case _              => false
      }))
    )
      throw new HostWriteBlocked

  private[ui] def checkInsertion(parent: HostNode, child: HostNode): Unit = {
    checkWrite(parent)
    checkRemoval(child)
  }

  private[ui] def checkDomInsertion(parent: dom.Node, child: dom.Node): Unit = {
    checkDom(parent, destructive = false)
    checkDom(child, destructive = true)
  }

  private[ui] def checkDom(node: dom.Node, destructive: Boolean): Unit =
    if (
      leases.nonEmpty &&
      leases.exists(lease =>
        DomNodes.option(lease.root).exists { root =>
          root.contains(node) || (destructive && node.contains(root))
        }
      )
    ) throw new HostWriteBlocked

  private def contains(outer: HtmlNode, inner: HostNode): Boolean =
    inner match {
      case html: HtmlNode => outer.containsNode(html)
      case _              => false
    }
}
