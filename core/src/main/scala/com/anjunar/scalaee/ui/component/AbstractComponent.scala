package com.anjunar.scalaee.ui.component

import com.anjunar.scalaee.property.Subscription
import com.anjunar.scalaee.ui.context.Context

/** A node of the logical tree (6.1). scala-jfx's `AbstractComponent` with Property's `Subscription` in place of
  * JavaFX's, the parent as a nullable field, and the tree's environment (6.6).
  */
abstract class AbstractComponent:

  private[ui] var _host: HostNode | Null              = null
  private[ui] var _parent: AbstractComponent | Null   = null
  private[ui] var _mountHost: ChildHost | Null        = null
  private[ui] var _detachedFlag: Boolean              = false
  private[ui] val _children                           = new Children
  private[ui] var _detached: Children | Null          = null
  private[ui] var _contextValues: Map[Context[?], AnyRef] = Map.empty
  private[ui] var _environment: UiEnvironment | Null  = null
  private[ui] var _rootHost: ChildHost | Null         = null
  private[ui] var _indexHint: Int                     = -1
  // A virtual component's markers where its host uses them (6.3); its host is then `_mountHost`.
  private[ui] var _markers: Markers | Null            = null

  private var subscriptions: Array[Subscription] = null
  private var subscriptionCount                  = 0
  private[ui] var _bound                         = false
  private[ui] var _disposed                      = false

  final def parent: Option[AbstractComponent]        = Option(_parent)
  final def children: IndexedSeq[AbstractComponent]  = _children.toVector
  final def detachedChildren: IndexedSeq[AbstractComponent] =
    val detached = _detached
    if detached == null then Vector.empty else detached.toVector
  final def isBound: Boolean                         = _bound
  final def isDisposed: Boolean                      = _disposed
  def isVirtual: Boolean                             = false

  /** The tree's environment, in constant time (6.6). */
  final def environment: UiEnvironment =
    val env = _environment
    if env == null then throw new IllegalStateException(s"Component '${getClass.getSimpleName}' is not in a tree.")
    env

  /** Creates this component's native node; `null` for a virtual component. A backend's base classes implement it. */
  private[ui] def createHostNode(): HostNode | Null

  final def hostNodeOption: Option[HostNode] = Option(_host)

  private[ui] def checkAlive(operation: String): Unit =
    if _disposed then
      throw new IllegalStateException(s"Component '${getClass.getSimpleName}' is already disposed ($operation).")

  final def firstPhysicalHost: Option[HostNode] =
    if _host != null then Some(_host)
    else
      val markers = _markers
      if markers != null then Some(markers.start)
      else if isVirtual && this.isInstanceOf[ChildHost] then None
      else _children.iterator.flatMap(_.firstPhysicalHost).nextOption()

  /** What this subtree contributes to its child host (6.3): a virtual component with markers contributes the run from
    * its start marker to its end marker.
    */
  final def physicalHosts: Seq[HostNode] =
    if _host != null then Vector(_host)
    else
      val markers = _markers
      if markers != null then
        val run = Vector.newBuilder[HostNode]
        run += markers.start
        run ++= markers.adopted
        _children.foreach(child => run ++= child.physicalHosts)
        run += markers.end
        run.result()
      else if isVirtual && this.isInstanceOf[ChildHost] then Vector.empty
      else _children.iterator.flatMap(_.physicalHosts).toVector

  /** Builds the children; runs once (6.5). */
  def compose(): Unit = ()

  def afterCompose(): Unit = ()

  private[ui] def onHostAttached(host: ChildHost): Unit  = ()
  private[ui] def onHostDetaching(host: ChildHost): Unit = ()

  protected def onDispose(): Unit = ()

  /** Released when this component is unmounted, last in, first out (M1, M2). */
  final def own(subscription: Subscription): Subscription =
    checkAlive("own")
    require(subscription != null, "Subscription must not be null.")
    if subscriptions == null then subscriptions = new Array[Subscription](4)
    else if subscriptionCount == subscriptions.length then
      subscriptions = java.util.Arrays.copyOf(subscriptions, subscriptionCount * 2)
    subscriptions(subscriptionCount) = subscription
    subscriptionCount += 1
    subscription

  /** How many subscriptions this component holds; for the conformance suite (18.2). */
  private[ui] final def ownedSubscriptions: Int = subscriptionCount

  /** Idempotent. Detached children, children in reverse mount order, the hook, then the subscriptions last in, first
    * out; a failing step never stops the next, and further failures are attached to the first (6.5).
    */
  final def dispose(): Unit =
    if _disposed then return
    // A component that is still mounted leaves its host, which may refuse before anything changes (UI2).
    if _bound && !_detachedFlag then Runtime.checkLeave(this)
    disposeTree()

  /** `dispose` without asking the host: for a component whose host was asked already, or that left it. */
  private[ui] final def disposeTree(): Unit =
    if _disposed then return
    _disposed = true
    _bound = false

    var primary: Throwable | Null = null
    def record(error: Throwable): Unit =
      if primary == null then primary = error
      else if primary ne error then primary.addSuppressed(error)

    val detached = _detached
    if detached != null then
      var i = detached.length - 1
      while i >= 0 do
        val detachedChild = detached(i)
        try Runtime.detachTopmostPhysical(detachedChild)
        catch case error: Throwable => record(error)
        try detachedChild.disposeTree()
        catch case error: Throwable => record(error)
        i -= 1
      _detached = null

    var i = _children.length - 1
    while i >= 0 do
      try _children(i).disposeTree()
      catch case error: Throwable => record(error)
      i -= 1
    _children.clear()

    try onDispose()
    catch case error: Throwable => record(error)

    i = subscriptionCount - 1
    while i >= 0 do
      try subscriptions(i).close()
      catch case error: Throwable => record(error)
      subscriptions(i) = null
      i -= 1
    subscriptionCount = 0
    _contextValues = Map.empty

    _host = null
    _markers = null
    _parent = null
    _mountHost = null
    _rootHost = null
    _environment = null
    _detachedFlag = false

    if primary != null then throw primary

object AbstractComponent:
  def own(subscription: Subscription)(using component: AbstractComponent): Subscription = component.own(subscription)

/** A component without a native node: what an application extends, and what control flow is made of (6.1). */
abstract class AbstractCustomComponent extends AbstractComponent:
  override final def isVirtual: Boolean               = true
  override private[ui] final def createHostNode(): Null = null

/** A component with a native node, created by `create` (a backend's base classes are of this kind). */
abstract class PhysicalComponent extends AbstractComponent:
  protected def create(): HostNode
  override private[ui] final def createHostNode(): HostNode = create()
