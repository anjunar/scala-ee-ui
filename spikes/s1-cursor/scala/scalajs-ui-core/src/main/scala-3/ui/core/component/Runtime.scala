package ui.core.component

import ui.core.async.AsyncRenderContext
import ui.core.di.Context
import ui.core.layout.TextComponent
import ui.core.render.{Cursor, HostElement, SsrCursor, VirtualHost}
import ui.core.render.*

import scala.annotation.tailrec
import scala.concurrent.{ExecutionContext, Future, Promise}
import scala.scalajs.js.timers.{clearTimeout, setTimeout}
import java.lang.{Integer as JavaInteger}
import scala.collection.mutable.HashMap
import java.util

object Runtime {

  val DefaultSsrTimeoutMs: Int = 10_000

  /** Mounts a root into a backend's target: a DOM container, server markup to hydrate, a server
    * render. S1: this is the one entry that still takes a cursor, because here the cursor is not a
    * position in the tree but the target the tree is rendered into.
    */
  def mountRoot[C <: AbstractComponent](component: C, cursor: Cursor): C =
    mountAt(component, cursor, None, None)

  /** Mounts `component` below `parent`.
    *
    * `childIndex` specifies the position in the children list. Without it, the component is
    * appended -- the normal case because most components compose in order. Containers that insert
    * at arbitrary positions (Foreach) provide it.
    *
    * Before P4-3 there was no such parameter: Runtime always appended, and Foreach then rebuilt the
    * children list from its own bookkeeping. That created two sources of truth for the same list,
    * and anything mounted into a Foreach by another path vanished at the next reconciliation.
    *
    * S1: the physical position is derived from `parent` and `childIndex` ([[cursorFor]]); no caller
    * hands in a cursor.
    */
  def mount[C <: AbstractComponent](
      component: C,
      parent: AbstractComponent,
      childIndex: Option[Int] = None
  ): C = {
    require(parent.isBound && !parent.isDisposed, "Parent is not mounted.")
    mountAt(component, cursorFor(parent, childIndex), Some(parent), childIndex)
  }

  /** S1: the cursor for work on `component`'s content, derived from the tree.
    *
    *   - While Runtime works on `component` -- binding its host, composing it, running the DSL block
    *     of `child`, the body of a hydration boundary, `renderInto` -- the cursor in effect then. During
    *     hydration that is the cursor that claims the server's nodes in order, exactly the one 1.x
    *     passed down as a parameter.
    *   - Otherwise, with `childIndex`, before the first physical host of the child now at that index.
    *     This is what Foreach's `DynamicMountPoint.cursorBefore` computed from its own list.
    *   - Otherwise the content cursor: before a virtual component's end anchor, `fresh` after
    *     hydration.
    */
  private[ui] def cursorFor(
      component: AbstractComponent,
      childIndex: Option[Int] = None
  ): Cursor =
    if (component._activeCursor != null) component._activeCursor
    else
      childIndex.flatMap(firstPhysicalHostFrom(component, _)) match {
        case Some(next) =>
          require(component.isBound && !component.isDisposed, "Component is not mounted.")
          component._contentCursor.before(next)
        case None => contentCursor(component)
      }

  /** The first physical host of the children from `index` on: the node a child mounted at `index`
    * goes before.
    */
  private def firstPhysicalHostFrom(component: AbstractComponent, index: Int): Option[HostNode] = {
    val children                = component._children
    var i                       = index.max(0)
    var found: Option[HostNode] = None
    while (found.isEmpty && i < children.length) {
      found = children(i).firstPhysicalHost
      i += 1
    }
    found
  }

  /** S1: runs `body` with `cursor` in effect for `component` and restores what was in effect before. */
  private[ui] inline def composing[T](component: AbstractComponent, cursor: Cursor)(inline body: T): T = {
    val previous = component._activeCursor
    component._activeCursor = cursor
    try body
    finally if (!component.isDisposed) component._activeCursor = previous
  }

  private def mountAt[C <: AbstractComponent](
      component: C,
      cursor: Cursor,
      parent: Option[AbstractComponent],
      childIndex: Option[Int]
  ): C = {
    require(
      !component.isBound && !component.isDisposed,
      "Component is already mounted or disposed."
    )
    parent.foreach(owner => require(owner.isBound && !owner.isDisposed, "Parent is not mounted."))
    cursor.parentHost.foreach(HostMutationGuard.checkWrite)
    component._parent = parent
    parent.foreach { owner =>
      childIndex match {
        case Some(index) =>
          owner._children.insert(index.max(0).min(owner._children.length), component)
        case None =>
          owner._children += component
      }
    }
    component._mountParentHost = cursor.parentHost.orElse(parentHostElement(parent))

    try {
      component._host = if (component.isVirtual) {
        if (cursor.supportsAnchors) {
          val range =
            if (component.adoptsHydratedContent) cursor.adoptRange(component.getClass.getSimpleName)
            else cursor.claimRange(component.getClass.getSimpleName)
          new VirtualHost(
            component._mountParentHost,
            Some(range.start),
            Some(range.end),
            Some(range.cursor),
            range.adopted
          )
        } else {
          new VirtualHost(component._mountParentHost)
        }
      } else if (component.isText) {
        val initial = component match {
          case text: TextComponent => text.getText
          case _                   => ""
        }
        val textNode = cursor.claimText(initial)
        textNode
      } else {
        cursor.claimElement(component.tagName)
      }

      // Binding sees the cursor the component was mounted with, as 1.x passed it.
      composing(component, cursor)(component.beforeHostBinding(component._host))
      component match {
        case text: TextComponent => text.setTextNode(component._host.asInstanceOf[TextNode])
        case _                   => ()
      }
      component.hostBound()

      val subCursor: Cursor =
        component._host match {
          case host: VirtualHost      => host.cursor.getOrElse(cursor)
          case _ if !component.isText => cursor.sub(component.host)
          case _                      => cursor
        }

      component._contentCursor = subCursor

      composing(component, subCursor) {
        component.compose()
        component.afterCompose()
      }

      component
    } catch {
      case error: Throwable =>
        detach(component)
        component.dispose()
        throw error
    }
  }

  /** S1: takes the root component and mounts it itself; 1.x took a function of the SSR cursor. */
  def renderToString(root: => AbstractComponent): String = {
    val cursor    = new SsrCursor()
    val component = mountRoot(root, cursor)
    try renderMountedRoot(component, cursor)
    finally component.dispose()
  }

  def renderToStringAsync(
      root: => AbstractComponent
  )(using ec: ExecutionContext): Future[String] =
    renderToStringAsync(root, DefaultSsrTimeoutMs)

  /** Asynchronously renders an SSR tree, failing and disposing it when the deadline expires. */
  def renderToStringAsync(
      root: => AbstractComponent,
      timeoutMs: Int
  )(using ec: ExecutionContext): Future[String] = {
    require(timeoutMs > 0, "SSR timeout must be greater than zero")

    val async  = new AsyncRenderContext()
    val cursor = new SsrCursor(async)

    val mounted =
      try mountRoot(root, cursor)
      catch {
        case error: Throwable =>
          async.cancel()
          return Future.failed(error)
      }

    val timeout       = Promise[Unit]()
    val timeoutHandle = setTimeout(timeoutMs.toDouble) {
      timeout.tryFailure(new SsrTimeoutException(timeoutMs))
    }

    Future
      .firstCompletedOf(Seq(async.drain(), timeout.future))
      .transform { result =>
        clearTimeout(timeoutHandle)
        if (result.isFailure) async.cancel()

        try result.map(_ => renderMountedRoot(mounted, cursor))
        finally mounted.dispose()
      }
  }

  def unmount(component: AbstractComponent): Unit = {
    component.physicalHosts.foreach(HostMutationGuard.checkRemoval)
    detach(component)
    component.dispose()
  }

  /** Cursor for a mounted component's content, including a virtual component's end anchor. S1: no
    * longer public.
    */
  private[ui] def contentCursor(component: AbstractComponent): Cursor = {
    require(component.isBound && !component.isDisposed, "Component is not mounted.")
    component._host match {
      case host: VirtualHost if host.end.nonEmpty => component._contentCursor.before(host.end.get)
      case _                                      => component._contentCursor.fresh
    }
  }

  /** Move a physical element component. Index is its final position, after removing it from the
    * source. Virtual/text roots and changes to inherited services or render contexts are rejected.
    * Descendant cursors stay rooted in the same physical element, so later updates remain valid.
    */
  def move(component: AbstractComponent, destination: AbstractComponent, index: Int): Unit = {
    require(
      component.isBound && !component.isDisposed && !component.isVirtual && !component.isText,
      "Only mounted physical element components can be moved."
    )
    val source = component._parent.getOrElse(
      throw new IllegalArgumentException("A mounted root cannot be reparented.")
    )
    require(destination.isBound && !destination.isDisposed, "Destination is not mounted.")
    var ancestor: Option[AbstractComponent] = Some(destination)
    while (ancestor.nonEmpty) {
      require(!(ancestor.get eq component), "Cannot move a component into its own subtree.")
      ancestor = ancestor.get._parent
    }
    val sameParent    = source eq destination
    val remainingSize = destination._children.length - (if (sameParent) 1 else 0)
    require(index >= 0 && index <= remainingSize, "Move index is outside destination children.")
    if (sameParent && (destination._children(index) eq component)) return
    val remaining       = destination._children.filterNot(_ eq component).toVector
    val previousContext = effectiveContext(component, source)
    val nextContext     = effectiveContext(component, destination)
    require(
      previousContext.keySet == nextContext.keySet &&
        previousContext.forall { case (key, value) => value eq nextContext(key) },
      "Moving across different inherited contexts is not supported."
    )
    val cursor = contentCursor(destination)
    require(
      component._contentCursor.asyncContext == cursor.asyncContext,
      "Moving across render contexts is not supported."
    )
    val targetHost = cursor.parentHost.getOrElse(
      throw new IllegalArgumentException("Destination has no physical parent host.")
    )
    HostMutationGuard.checkWrite(targetHost)
    HostMutationGuard.checkRemoval(component._host)
    val before = remaining
      .drop(index)
      .iterator
      .flatMap(_.firstPhysicalHost)
      .nextOption()
      .orElse(destination._host match {
        case host: VirtualHost => host.end
        case _                 => None
      })
    // Physical insertion validates the backend/anchor before logical ownership changes.
    targetHost.insertBefore(component._host, before)
    source._children -= component
    destination._children.insert(index, component)
    component._parent = Some(destination)
    component._mountParentHost = Some(targetHost)
  }

  /** Permutes one owner's physical children. Ownership stays in Runtime; callers supply only the
    * desired permutation. A longest increasing subsequence keeps already ordered hosts stationary,
    * so rotating a large list moves one host rather than every sibling.
    */
  private[ui] def reorderChildren(
      owner: AbstractComponent,
      desired: Seq[AbstractComponent]
  ): Unit = {
    require(owner.isBound && !owner.isDisposed, "Parent is not mounted.")
    val previous = owner._children.toVector
    val wanted   = desired.toVector
    val size     = previous.length
    require(wanted.length == size, "Reordering requires every existing child exactly once.")
    val positions = new util.IdentityHashMap[AbstractComponent, JavaInteger]()
    previous.zipWithIndex.foreach { (component, index) => positions.put(component, index) }
    val order = new Array[Int](size)
    val seen  = new Array[Boolean](size)
    var same  = true
    var i     = 0
    while (i < size) {
      val component = wanted(i)
      require(positions.containsKey(component), "Reordering cannot add or reparent children.")
      val index = positions.get(component).intValue()
      require(!seen(index), "Duplicate reordered child.")
      require(
        component.isBound && !component.isDisposed && !component.isVirtual && !component.isText,
        "Reordering requires mounted physical element children."
      )
      require(component._parent.exists(_ eq owner), "Child ownership differs from its parent list.")
      seen(index) = true
      order(i) = index
      same &&= index == i
      i += 1
    }
    if (same) return

    // Patience sorting, O(n log n), followed by reconstruction of stationary indices.
    val tails       = new Array[Int](size)
    val predecessor = Array.fill(size)(-1)
    var length      = 0
    i = 0
    while (i < size) {
      var low  = 0
      var high = length
      while (low < high) {
        val middle = (low + high) >>> 1
        if (order(tails(middle)) < order(i)) low = middle + 1 else high = middle
      }
      if (low > 0) predecessor(i) = tails(low - 1)
      tails(low) = i
      if (low == length) length += 1
      i += 1
    }
    val stationary = new Array[Boolean](size)
    i = tails(length - 1)
    while (i >= 0) { stationary(i) = true; i = predecessor(i) }

    val cursor = contentCursor(owner)
    val target = cursor.parentHost.getOrElse(
      throw new IllegalArgumentException("Destination has no physical parent host.")
    )
    HostMutationGuard.checkWrite(target)
    i = 0
    while (i < size) {
      if (!stationary(i)) {
        HostMutationGuard.checkRemoval(wanted(i)._host)
        require(
          wanted(i)._contentCursor.asyncContext == cursor.asyncContext,
          "Moving across render contexts is not supported."
        )
      }
      i += 1
    }

    // Transient links track only successful physical insertions. Even if a backend
    // rejects a later insertion, the owner's list must describe the hosts already moved.
    // Unlike repeated ArrayBuffer remove/insert, each link update is constant work.
    val next = Array.tabulate(size + 1)(index => if (index == size) 0 else index + 1)
    val prev = Array.tabulate(size + 1)(index => if (index == 0) size else index - 1)
    val end: Option[HostNode] = owner._host match {
      case host: VirtualHost => host.end
      case _                 => None
    }
    var anchor = size
    var moved  = false
    try {
      i = size - 1
      while (i >= 0) {
        val index = order(i)
        if (!stationary(i)) {
          val before = if (anchor == size) end else Some(previous(anchor)._host)
          target.insertBefore(previous(index)._host, before)
          next(prev(index)) = next(index)
          prev(next(index)) = prev(index)
          prev(index) = prev(anchor)
          next(index) = anchor
          next(prev(anchor)) = index
          prev(anchor) = index
          moved = true
        }
        anchor = index
        i -= 1
      }
    } finally
      if (moved) {
        owner._children.clear()
        var index = next(size)
        while (index != size) { owner._children += previous(index); index = next(index) }
      }
  }

  private def effectiveContext(
      component: AbstractComponent,
      parent: AbstractComponent
  ): Map[AnyRef, AnyRef] = {
    val values                             = HashMap.from(component._contextValues)
    var current: Option[AbstractComponent] = Some(parent)
    while (current.nonEmpty) {
      current.get._contextValues.foreach { case (key, value) =>
        if (!values.contains(key)) values(key) = value
      }
      current = current.get._parent
    }
    values.toMap
  }

  private def detach(component: AbstractComponent): Unit = {
    component._mountParentHost.foreach { physicalParent =>
      component.physicalHosts.foreach(physicalParent.removeChild)
    }

    component._parent.foreach { parent =>
      val idx = parent._children.indexOf(component)
      if (idx >= 0) parent._children.remove(idx)
    }

    component._parent = None
  }

  private def renderMountedRoot(component: AbstractComponent, cursor: SsrCursor): String =
    component._host match {
      case host: HostElement => host.renderHtml()
      // A virtual or text root has no element of its own; the cursor's nameless root holds
      // whatever it inserted.
      case _ => cursor.collectHtml()
    }

  private[ui] def nearestPhysicalParent(component: AbstractComponent): Option[AbstractComponent] =
    if (!component.isVirtual) Some(component)
    else component._parent.flatMap(nearestPhysicalParent)

  @tailrec
  private def parentHostElement(parent: Option[AbstractComponent]): Option[HostElement] =
    parent match {
      case None            => None
      case Some(component) =>
        if (!component.isVirtual) Some(component.host)
        else parentHostElement(component._parent)
    }

}
