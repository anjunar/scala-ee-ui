package com.anjunar.scalaee.ui.component

import com.anjunar.scalaee.ui.context.Context

import scala.annotation.tailrec

/** The structural operations of the kernel (6.1, 6.3 to 6.5). scala-jfx's `Runtime` without JavaFX: the focus a move
  * preserves and the child a reorder pins are asked of the child host; adoption (6.4), the root's environment (6.6) and
  * the thread guard (T3) are new.
  */
object Runtime:

  /** Mounts `component` as the root of a tree, in a turn of the tree's UI thread (10.1). Its node, if it has one, goes
    * into `host`, which is outside the tree.
    */
  def mountRoot[A <: AbstractComponent](component: A, host: ChildHost, environment: UiEnvironment): A =
    require(environment != null, "A root needs an environment.")
    component.checkAlive("mountRoot")
    require(!component.isBound, s"Component '${component.getClass.getSimpleName}' is already mounted.")
    component._environment = environment
    environment.dispatcher.turn {
      checkThread(component, "mountRoot")
      component._parent = null
      component._rootHost = host
      component._detachedFlag = false
      component._bound = true
      build(component, null, 0, host)
    }

  /** Mounts `component` below `parent`. `index = -1` appends; a non-negative index inserts at that logical position. */
  def mount[A <: AbstractComponent](component: A, parent: AbstractComponent, index: Int = -1): A =
    component.checkAlive("mount")
    require(!component.isBound, s"Component '${component.getClass.getSimpleName}' is already mounted.")
    parent.checkAlive("mount child")
    require(parent.isBound, s"Parent '${parent.getClass.getSimpleName}' is not mounted.")
    checkThread(parent, "mount")

    component._parent = parent
    component._environment = parent._environment
    component._detachedFlag = false
    val siblings      = parent._children
    val insertedIndex = if index < 0 || index >= siblings.length then siblings.length else index
    siblings.insert(insertedIndex, component)
    component._indexHint = insertedIndex
    component._bound = true
    build(component, parent, insertedIndex, null)

  private def build[A <: AbstractComponent](
      component: A,
      parent: AbstractComponent | Null,
      insertedIndex: Int,
      rootHost: ChildHost | Null
  ): A =
    try
      if !component.isVirtual then
        val host =
          if parent != null then nearestChildHost(parent, component)
          else rootHost
        if host == null then component._host = component.createHostNode()
        else
          // Adoption first (6.4): a node that exists already is bound, nothing is attached.
          host.adoptChild(component) match
            case Some(node) =>
              component._host = node
              component._mountHost = host
              component.onHostAttached(host)
            case None =>
              val created = host.createChild(component)
              component._host = created
              if created != null then
                val before = if parent != null then nextPhysicalHostAfter(parent, insertedIndex, host) else None
                host.attachChild(created, before)
                component._mountHost = host
                component.onHostAttached(host)
      else if !component.isInstanceOf[ChildHost] then
        // Markers, where the host uses them (6.3): the run of the virtual component's nodes starts and ends with them.
        val host = if parent != null then markerHost(parent) else rootHost
        if host != null && host.usesMarkers then
          val before  = if parent != null then nextPhysicalHostAfter(parent, insertedIndex, host) else None
          val markers = host.markVirtual(component, before)
          if markers != null then
            component._markers = markers
            component._mountHost = host
      component.compose()
      component.afterCompose()
      // Its first content is built: a host that claimed server nodes for it inserts what it mounts later (UI2).
      val marking = component._mountHost
      if component._markers != null && marking != null then marking.composedVirtual(component)
      component
    catch
      case error: Throwable =>
        try unmount(component)
        catch case cleanup: Throwable => if cleanup ne error then error.addSuppressed(cleanup)
        throw error

  /** Mounts `component` as a detached child of `owner`: owned for lifecycle and context, outside `owner`'s physical
    * children (6.2).
    */
  def mountDetached[A <: AbstractComponent](component: A, owner: AbstractComponent): A =
    component.checkAlive("mountDetached")
    require(!component.isBound, s"Component '${component.getClass.getSimpleName}' is already mounted.")
    owner.checkAlive("mountDetached owner")
    require(owner.isBound, s"Owner '${owner.getClass.getSimpleName}' is not mounted.")
    checkThread(owner, "mountDetached")

    component._parent = owner
    component._environment = owner._environment
    component._detachedFlag = true
    val detached = owner._detached
    if detached != null then detached.insert(detached.length, component)
    else
      val first = new Children
      first.insert(0, component)
      owner._detached = first
    component._bound = true

    try
      component._host = component.createHostNode()
      component.compose()
      component.afterCompose()
      component
    catch
      case error: Throwable =>
        try unmount(component)
        catch case cleanup: Throwable => if cleanup ne error then error.addSuppressed(cleanup)
        throw error

  /** Takes `component` out of its tree and disposes it; the root of a tree in a turn of its UI thread, as it came. */
  def unmount(component: AbstractComponent): Unit =
    if component.isDisposed then return
    require(component.isBound, s"Component '${component.getClass.getSimpleName}' is not mounted.")
    val environment = component._environment
    if component._parent == null && environment != null then environment.dispatcher.turn(leave(component))
    else leave(component)

  private def leave(component: AbstractComponent): Unit =
    checkThread(component, "unmount")
    checkLeave(component)

    var detachError: Throwable | Null = null
    try detachTopmostPhysical(component)
    catch case error: Throwable => detachError = error

    val owner = component._parent
    if owner != null then
      val list = if component._detachedFlag then owner._detached else owner._children
      if list != null then
        val idx = if component._detachedFlag then list.indexOf(component) else indexInParent(owner, component)
        if idx >= 0 then list.remove(idx)

    try component.disposeTree()
    catch
      case disposeError: Throwable =>
        if detachError != null then
          if detachError ne disposeError then detachError.addSuppressed(disposeError)
          throw detachError
        else throw disposeError

    if detachError != null then throw detachError

  /** Moves a mounted component to `destination` at the final logical `index` (measured after removing it from its
    * previous parent). The context values it resolved must stay the same (6.5).
    */
  def move(component: AbstractComponent, destination: AbstractComponent, index: Int): Unit =
    component.checkAlive("move")
    destination.checkAlive("move destination")
    require(component.isBound && !component._detachedFlag, "Only mounted non-detached components can be moved.")
    require(destination.isBound, "Destination component is not mounted.")
    checkThread(component, "move")

    val source = component._parent
    if source == null then throw new IllegalArgumentException("A mounted root component cannot be reparented.")

    var ancestor: AbstractComponent | Null = destination
    while ancestor != null do
      require(!(ancestor eq component), "Cannot move a component into its own subtree.")
      ancestor = ancestor._parent

    val sameParent    = source eq destination
    val remainingSize = destination._children.length - (if sameParent then 1 else 0)
    require(index >= 0 && index <= remainingSize, s"Move index $index is outside destination children (0..$remainingSize).")
    if sameParent && (destination._children(index) eq component) then return
    if !sameParent then Context.checkMove(component, source, destination)
    checkLeave(component)

    val sourceIndex    = indexInParent(source, component)
    val targetHost     = nearestChildHost(destination)
    val movable        = movables(component)
    val sourceHost     = movable.headOption.flatMap(m => Option(m.owner._mountHost))
    val originalAnchor = sourceHost.flatMap(nextPhysicalHostAfter(source, sourceIndex, _))
    val sameHost       = sourceHost.exists(_ eq targetHost)
    val restoreFocus   = targetHost.captureFocus(movable.map(_.node))

    // The destination anchor is resolved from the final logical order.
    source._children.remove(sourceIndex)
    destination._children.insert(index, component)
    component._parent = destination
    component._indexHint = index

    // Per node: 0 untouched, 1 moved within the host or detached from the source, 2 attached to the target.
    val state = new Array[Int](movable.length)
    try
      val before = nextPhysicalHostAfter(destination, index, targetHost)
      var i      = 0
      while i < movable.length do
        val item = movable(i)
        if sameHost then
          state(i) = 1
          targetHost.moveChild(item.node, before)
        else
          sourceHost.foreach { previous =>
            if !item.marker then item.owner.onHostDetaching(previous)
            if !targetHost.movesFrom(previous) then previous.detachChild(item.node)
          }
          state(i) = 1
          item.owner._mountHost = targetHost
          targetHost.attachChild(item.node, before)
          state(i) = 2
        if !item.marker then item.owner.onHostAttached(targetHost)
        i += 1
      restoreFocus()
    catch
      case error: Throwable =>
        destination._children.remove(index)
        source._children.insert(sourceIndex, component)
        component._parent = source

        def rollback(step: => Unit): Unit =
          try step
          catch case cleanup: Throwable => if cleanup ne error then error.addSuppressed(cleanup)

        sourceHost.foreach { originalHost =>
          var anchor = originalAnchor
          for i <- movable.indices.reverse do
            val item = movable(i)
            if state(i) > 0 then
              if sameHost then rollback(originalHost.moveChild(item.node, anchor))
              else
                if state(i) == 2 then
                  if !item.marker then rollback(item.owner.onHostDetaching(targetHost))
                  rollback(targetHost.detachChild(item.node))
                rollback(originalHost.attachChild(item.node, anchor))
              if !item.marker then rollback(item.owner.onHostAttached(originalHost))
            anchor = Some(item.node)
          if !sameHost then movable.foreach(item => item.owner._mountHost = originalHost)
        }
        rollback(restoreFocus())
        throw error

  /** Puts `owner`'s children into the order `desired` with the fewest native moves: a longest increasing subsequence
    * stays where it is, around a child the host pins (6.5).
    */
  def reorderChildren(owner: AbstractComponent, desired: Seq[AbstractComponent]): Unit =
    owner.checkAlive("reorderChildren")
    require(owner.isBound, "Owner is not mounted.")
    checkThread(owner, "reorderChildren")

    val previous = owner._children
    val wanted   = desired.toIndexedSeq
    val size     = previous.length
    require(wanted.length == size, "Reordering requires every existing child exactly once.")
    if size <= 1 then return
    // An unchanged order, a keyed update's common case and its first mount, costs one pass and no hashing.
    var unchanged = 0
    while unchanged < size && (previous(unchanged) eq wanted(unchanged)) do unchanged += 1
    if unchanged == size then return

    val positions = new java.util.IdentityHashMap[AbstractComponent, Integer](size * 2)
    var i         = 0
    while i < size do
      positions.put(previous(i), Integer.valueOf(i))
      i += 1

    val order = new Array[Int](size)
    val seen  = new Array[Boolean](size)
    var same  = true
    i = 0
    while i < size do
      val c = wanted(i)
      val p = positions.get(c)
      require(p != null, "Reordering cannot add or reparent children.")
      val oldIdx = p.intValue
      require(!seen(oldIdx), "Duplicate child in desired order.")
      seen(oldIdx) = true
      order(i) = oldIdx
      same &&= (oldIdx == i)
      i += 1
    if same then return

    val host       = nearestChildHost(owner)
    val stationary = computeStationaryMask(order, host.pinnedChild(wanted))

    // Moves the others from right to left, each before the rolling anchor.
    val fallbackAfterOwner =
      if owner eq host then None
      else
        val markers = owner._markers
        if markers != null then Some(markers.end)
        else
          val ownerParent = owner._parent
          if ownerParent == null then None
          else nextPhysicalHostAfter(ownerParent, indexInParent(ownerParent, owner), host)

    // Every child that moves may leave its place, before anything changes (1.x checked each moving host).
    i = 0
    while i < size do
      if !stationary(i) then checkLeave(wanted(i))
      i += 1

    // The host keeps the focus and the selection once for every node that moves, as a single move does.
    val moving = new Array[Vector[Movable]](size)
    i = 0
    while i < size do
      if !stationary(i) then moving(i) = movables(wanted(i))
      i += 1
    val restoreFocus = host.captureFocus(moving.iterator.filter(_ != null).flatMap(_.iterator.map(_.node)).toVector)

    // Links over the old indices follow the moves made, `size` being the end: should the host refuse one, the children
    // describe the nodes as they stand, as 1.x's did. Each update is constant work.
    val next = Array.tabulate(size + 1)(k => if k == size then 0 else k + 1)
    val prev = Array.tabulate(size + 1)(k => if k == 0 then size else k - 1)

    // Where `index`'s run stands in the order the links describe: before the next child that has a node.
    def followingHost(index: Int): Option[HostNode] =
      var k = next(index)
      while k != size do
        val first = previous(k).firstPhysicalHost
        if first.nonEmpty then return first
        k = next(k)
      fallbackAfterOwner

    var failure: Throwable | Null = null
    var moved                     = false
    var anchor                    = size
    var anchorHost: Option[HostNode] = fallbackAfterOwner
    try
      i = size - 1
      while i >= 0 do
        val index = order(i)
        if !stationary(i) then
          val run  = moving(i)
          var done = 0
          try
            while done < run.length do
              val item = run(done)
              host.moveChild(item.node, anchorHost)
              done += 1
              if !item.marker then item.owner.onHostAttached(host)
          catch
            case error: Throwable =>
              // A run the host refused half-way goes back before the part that stayed, so the child stays whole.
              val back = if done < run.length then Some(run(done).node) else followingHost(index)
              var k    = 0
              while k < done do
                try host.moveChild(run(k).node, back)
                catch case cleanup: Throwable => if cleanup ne error then error.addSuppressed(cleanup)
                k += 1
              throw error
          next(prev(index)) = next(index)
          prev(next(index)) = prev(index)
          prev(index) = prev(anchor)
          next(index) = anchor
          next(prev(anchor)) = index
          prev(anchor) = index
          moved = true
        val first = wanted(i).firstPhysicalHost
        if first.nonEmpty then anchorHost = first
        anchor = index
        i -= 1
    catch case error: Throwable => failure = error

    if moved then
      if failure == null then
        previous.reorder(wanted)
      else
        val stands = new Array[AbstractComponent](size)
        var k      = next(size)
        i = 0
        while k != size do
          stands(i) = previous(k)
          k = next(k)
          i += 1
        previous.reorder(stands(_))
      i = 0
      while i < size do
        previous(i)._indexHint = i
        i += 1

    if failure == null then restoreFocus()
    else
      try restoreFocus()
      catch case cleanup: Throwable => if cleanup ne failure then failure.addSuppressed(cleanup)
      throw failure

  // ---------------------------------------------------------------------------------------------- position (6.3)

  /** `child`'s index among `parent`'s children. scala-jfx searches linearly, which makes a list of n rows cost O(n²)
    * to mount (S2 finding); here the index of the last mount, move or reorder is tried first and the search is the
    * fallback, so the answer is always right and in the common cases constant time.
    */
  private[ui] def indexInParent(parent: AbstractComponent, child: AbstractComponent): Int =
    val siblings = parent._children
    val hint     = child._indexHint
    if hint >= 0 && hint < siblings.length && (siblings(hint) eq child) then hint
    else
      val found = siblings.indexOf(child)
      child._indexHint = found
      found

  /** The child host `component`'s children go into (6.3). `child`, if given, is named in the message of a refusal, so
    * that it names both (6.2).
    */
  private[ui] def nearestChildHost(component: AbstractComponent, child: AbstractComponent | Null = null): ChildHost =
    @tailrec
    def loop(current: AbstractComponent): ChildHost =
      current match
        case host: ChildHost => host
        case c if !c.isVirtual =>
          val what = if child == null then "" else s"; '${child.getClass.getSimpleName}' cannot be mounted into it"
          throw new IllegalArgumentException(s"Component '${c.getClass.getSimpleName}' takes no children$what.")
        case virtual if virtual._detachedFlag =>
          // scala-jfx would continue to the owner and put the nodes into the owner's host; its callers mount slots
          // detached, so this never happened. Here it is an error.
          throw new IllegalStateException(
            s"Detached component '${virtual.getClass.getSimpleName}' is virtual and no ChildHost; mount a slot detached."
          )
        case virtual =>
          val next = virtual._parent
          if next != null then loop(next)
          else
            val root = virtual._rootHost
            if root != null then root
            else
              throw new IllegalStateException(
                s"Virtual component '${virtual.getClass.getSimpleName}' has no enclosing ChildHost."
              )
    loop(component)

  @tailrec
  private[ui] def nextPhysicalHostAfter(
      parent: AbstractComponent,
      afterIndex: Int,
      targetHost: ChildHost
  ): Option[HostNode] =
    val siblings = parent._children
    var i        = afterIndex + 1
    var found    = Option.empty[HostNode]
    while i < siblings.length && found.isEmpty do
      found = siblings(i).firstPhysicalHost
      i += 1
    if found.nonEmpty then found
    else if parent eq targetHost then None
    else
      val markers = parent._markers
      // The end of a virtual parent's run is its end marker, where it has one (6.3).
      if markers != null then Some(markers.end)
      else
        val grandParent = parent._parent
        if grandParent == null || parent._detachedFlag then None
        else nextPhysicalHostAfter(grandParent, indexInParent(grandParent, parent), targetHost)

  /** The child host a virtual child of `component` would put markers into, or `null` where there is none to ask: below a
    * physical component that takes no children, below a detached virtual component, or without a root host. Unlike
    * `nearestChildHost` it refuses nothing, since a virtual component alone puts no node anywhere.
    */
  @tailrec
  private def markerHost(component: AbstractComponent): ChildHost | Null =
    component match
      case host: ChildHost                  => host
      case c if !c.isVirtual                => null
      case virtual if virtual._detachedFlag => null
      case virtual =>
        val next = virtual._parent
        if next != null then markerHost(next) else virtual._rootHost

  /** Asks the host of every native node that `component` takes along whether it may leave, before anything changes; a
    * virtual component without markers of its own has its nodes in its children's hosts.
    */
  private[ui] def checkLeave(component: AbstractComponent): Unit =
    val mountHost = component._mountHost
    if mountHost != null then mountHost.checkDetach(component)
    else if component._host == null && component.isVirtual && !component.isInstanceOf[ChildHost] then
      component._children.foreach(checkLeave)

  private[ui] def detachTopmostPhysical(component: AbstractComponent): Unit =
    if component._host != null then
      val host = component._mountHost
      if host != null then
        component.onHostDetaching(host)
        host.detachChild(component._host)
        component._mountHost = null
    else if component.isVirtual && !component.isInstanceOf[ChildHost] then
      val markers = component._markers
      val host    = component._mountHost
      if markers == null || host == null then component._children.foreach(detachTopmostPhysical)
      else
        host.detachChild(markers.start)
        markers.adopted.foreach(host.detachChild)
        component._children.foreach(detachTopmostPhysical)
        host.detachChild(markers.end)
        component._mountHost = null

  /** A native node that moves with a component, and the component it belongs to: its own node, or a marker or an
    * adopted node of a virtual component, which gets no host callbacks.
    */
  private final class Movable(val node: HostNode, val owner: AbstractComponent, val marker: Boolean)

  /** The topmost nodes of `component` in their host, in order. */
  private def movables(component: AbstractComponent): Vector[Movable] =
    if component._host != null then Vector(new Movable(component._host, component, false))
    else if component.isVirtual && !component.isInstanceOf[ChildHost] then
      val markers = component._markers
      val inner   = component._children.iterator.flatMap(movables)
      if markers == null then inner.toVector
      else
        val run = Vector.newBuilder[Movable]
        run += new Movable(markers.start, component, true)
        markers.adopted.foreach(node => run += new Movable(node, component, true))
        run ++= inner
        run += new Movable(markers.end, component, true)
        run.result()
    else Vector.empty

  // ---------------------------------------------------------------------------------------------- threads (T3)

  private[ui] def checkThread(component: AbstractComponent, operation: String): Unit =
    val env = component._environment
    if env != null && env.checkThreads && !env.dispatcher.isUiThread then
      throw new IllegalStateException(
        s"$operation of '${component.getClass.getSimpleName}' off the UI thread (T3)."
      )

  // ---------------------------------------------------------------------------------------------- reorder (6.5)

  private def computeStationaryMask(order: Array[Int], pinnedIndex: Int): Array[Boolean] =
    val size       = order.length
    val stationary = new Array[Boolean](size)
    if pinnedIndex < 0 then markLis(order, Array.range(0, size), stationary)
    else
      val pinnedValue = order(pinnedIndex)
      stationary(pinnedIndex) = true
      markLis(order, Array.range(0, pinnedIndex).filter(idx => order(idx) < pinnedValue), stationary)
      markLis(order, Array.range(pinnedIndex + 1, size).filter(idx => order(idx) > pinnedValue), stationary)
    stationary

  /** Patience-sorting LIS over the selected `indices` into `order`, O(k log k). */
  private def markLis(order: Array[Int], indices: Array[Int], stationary: Array[Boolean]): Unit =
    val k = indices.length
    if k == 0 then return
    val tails       = new Array[Int](k)
    val predecessor = Array.fill(k)(-1)
    var length      = 0
    var pos         = 0
    while pos < k do
      val value = order(indices(pos))
      var low   = 0
      var high  = length
      while low < high do
        val mid = (low + high) >>> 1
        if order(indices(tails(mid))) < value then low = mid + 1
        else high = mid
      if low > 0 then predecessor(pos) = tails(low - 1)
      tails(low) = pos
      if low == length then length += 1
      pos += 1
    var cur = tails(length - 1)
    while cur >= 0 do
      stationary(indices(cur)) = true
      cur = predecessor(cur)
