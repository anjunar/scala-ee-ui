package ui.core.component

import ui.core.render.{HostElement, HostNode}
import scala.util.control.NonFatal

/** A stable physical boundary around replaceable content. Keep input fallbacks outside it.
  * Capture/preflight happen before host bindings. Only this boundary's children are rebuilt after a
  * failed claim; callbacks from that attempt are cancelled. Missing/wrong boundary hosts remain
  * outer hydration errors because their ownership cannot safely be inferred.
  */
final class HydrationBoundary[A](
    override val tagName: String,
    capture: HostElement => A,
    preflight: (HostElement, A) => Unit,
    onRecovery: Throwable => Unit = _ => ()
)(body: AbstractComponent ?=> Unit)
    extends AbstractComponent {
  private var snapshot: Option[A]                 = None
  private var preflightFailure: Option[Throwable] = None
  private var rebuilt                             = false

  def captured: Option[A] = snapshot
  def recovered: Boolean  = rebuilt

  override def beforeHostBinding(node: HostNode): Unit =
    if (Rendering.isHydrating(using this)) {
      // A failed capture must not trigger a rebuild that might destroy uncaptured data.
      val value = capture(node.asInstanceOf[HostElement])
      snapshot = Some(value)
      try preflight(node.asInstanceOf[HostElement], value)
      catch { case NonFatal(error) => preflightFailure = Some(error) }
    }

  // S1: the body is a block of this component alone. The isolated cursor of each attempt is put in
  // effect for this component while the body runs, so the body's children claim through it.
  override def compose(): Unit = {
    val cursor = Runtime.cursorFor(this)
    if (!cursor.isHydrating) body(using this)
    else {
      try {
        addDisposable(cursor.withHydrationBoundary { isolated =>
          preflightFailure.foreach(throw _)
          Runtime.composing(this, isolated)(body(using this))
        })
      } catch {
        case NonFatal(error) =>
          children.toVector.foreach(Runtime.unmount)
          host.clearChildren()
          rebuilt = true
          onRecovery(error)
          // Exactly one fresh attempt. Its errors propagate rather than looping.
          addDisposable(cursor.insertion.withHydrationBoundary { fresh =>
            Runtime.composing(this, fresh)(body(using this))
          })
      }
    }
  }
}
