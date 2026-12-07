package com.anjunar.scalaee.ui.dsl

import com.anjunar.scalaee.ui.component.{AbstractComponent, ChildHost, Runtime, UiEnvironment}

/** A DSL member used in a block whose innermost component is not its target (8.2, D2). */
final class DslScopeException(member: String, target: AnyRef, scope: AbstractComponent)
    extends IllegalStateException(
      s"'$member' applies to '${target.getClass.getSimpleName}', but the innermost component is " +
        s"'${scope.getClass.getSimpleName}'."
    )

/** The base of every DSL (8.1, 8.2). scala-jfx's `DslLayer`, plus `root`, which mounts a tree with its environment
  * (6.6).
  */
object DslLayer:

  def root[A <: AbstractComponent](component: A, host: ChildHost, environment: UiEnvironment)(body: A ?=> Unit): A =
    compose(Runtime.mountRoot(component, host, environment))(body)

  /** A component's own composition: `override def compose(): Unit = render(this) { … }` (8.1 D9). */
  def render[A <: AbstractComponent](component: A)(body: A ?=> Unit): Unit =
    component.checkAlive("render")
    body(using component)

  def renderInto[A <: AbstractComponent](target: A)(body: A ?=> Unit): Unit =
    target.checkAlive("renderInto")
    require(target.isBound, s"Target component '${target.getClass.getSimpleName}' is not mounted.")
    body(using target)

  def child[A <: AbstractComponent](component: A)(body: A ?=> Unit)(using parent: AbstractComponent): A =
    parent.checkAlive("child")
    compose(Runtime.mount(component, parent))(body)

  def detached[A <: AbstractComponent](component: A, owner: AbstractComponent)(body: A ?=> Unit): A =
    compose(Runtime.mountDetached(component, owner))(body)

  private def compose[A <: AbstractComponent](mounted: A)(body: A ?=> Unit): A =
    try
      body(using mounted)
      mounted
    catch
      case error: Throwable =>
        try Runtime.unmount(mounted)
        catch case cleanup: Throwable => if cleanup ne error then error.addSuppressed(cleanup)
        throw error

  /** The innermost rule: a configuration member applies to the innermost component only (D2). */
  def innermost[T <: AnyRef](target: T, scope: AbstractComponent, member: String): T =
    scope.checkAlive(member)
    if target eq scope then target
    else throw new DslScopeException(member, target, scope)

  /** The innermost rule for slot factories (`top`, `tab`): virtual control flow may stand between, nothing else. */
  def innermostSlotOwner[T <: AbstractComponent](target: T, scope: AbstractComponent, member: String): T =
    scope.checkAlive(member)
    var cur: AbstractComponent | Null = scope
    while cur != null do
      val c = cur
      if c eq target then return target
      if !c.isVirtual || c.isInstanceOf[ChildHost] then throw new DslScopeException(member, target, scope)
      cur = c.parent.orNull
    throw new DslScopeException(member, target, scope)
