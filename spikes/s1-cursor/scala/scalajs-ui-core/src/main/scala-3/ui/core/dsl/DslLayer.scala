package ui.core.dsl

import ui.core.component.{AbstractComponent, Runtime}

/** S1: no signature here carries a cursor. A block is a context function of one component; where a
  * child goes is derived from that component by Runtime.
  */
object DslLayer {

  def render(root: AbstractComponent)(body: AbstractComponent ?=> Unit): Unit =
    body(using root)

  def renderInto[A <: AbstractComponent](target: A)(body: A ?=> Unit): Unit = {
    if (!target.isBound || target.isDisposed) {
      throw new IllegalStateException(
        s"Component '${target.getClass.getSimpleName}' has no mounted content cursor."
      )
    }
    // Not the raw composition cursor: once hydration has completed, that one has no server nodes
    // left to claim and the next claim faults. Runtime resolves the cursor for resumed work --
    // `fresh` after hydration, before the end anchor of a virtual component.
    Runtime.composing(target, Runtime.contentCursor(target)) {
      body(using target)
    }
  }

  def child[A <: AbstractComponent](component: A)(body: A ?=> Unit)(using
      parent: AbstractComponent
  ): A = {
    val mounted = Runtime.mount(component, parent)

    try {
      // The block continues the child's composition: its children follow what compose mounted.
      Runtime.composing(mounted, mounted._contentCursor) {
        body(using mounted)
      }
      mounted
    } catch {
      case error: Throwable =>
        Runtime.unmount(mounted)
        throw error
    }
  }
}
