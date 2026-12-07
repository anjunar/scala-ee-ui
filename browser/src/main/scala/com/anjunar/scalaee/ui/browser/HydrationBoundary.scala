package com.anjunar.scalaee.ui.browser

import com.anjunar.scalaee.property.Subscription
import com.anjunar.scalaee.ui.component.{AbstractComponent, HostNode, Runtime}
import com.anjunar.scalaee.ui.html.ElementComponent

import scala.util.control.NonFatal

/** A stable physical boundary around replaceable content. Keep input fallbacks outside it. Capture/preflight happen
  * before host bindings. Only this boundary's children are rebuilt after a failed claim; callbacks from that attempt are
  * cancelled. Missing/wrong boundary hosts remain outer hydration errors because their ownership cannot safely be
  * inferred.
  *
  * 1.1.7's boundary (7.6): its range is claimed in a local session, which checks it when the body has composed and runs
  * its callbacks after the enclosing session's; a failed attempt is cancelled, and the range is built once more on the
  * client.
  */
final class HydrationBoundary[A](
    override val tagName: String,
    capture: HostElement => A,
    preflight: (HostElement, A) => Unit,
    onRecovery: Throwable => Unit = (_: Throwable) => ()
)(body: AbstractComponent ?=> Unit)
    extends ElementComponent {
  private var snapshot: Option[A]                 = None
  private var preflightFailure: Option[Throwable] = None
  private var rebuilt                             = false

  /** The session the boundary's range belongs to while it hydrates or was rebuilt during a hydration. */
  private[ui] var _session: HydrationSession | Null = null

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

  override def compose(): Unit = {
    val stream = _stream
    if (stream == null || !stream.isOpen) body(using this)
    else {
      val enclosing = stream.session
      val local     = new HydrationSession(enclosing)
      try {
        _session = local
        _stream = stream.isolate(local)
        preflightFailure.foreach(throw _)
        body(using this)
        local.complete()
        own(Subscription.onClose(local.cancel()))
      } catch {
        case NonFatal(error) =>
          local.cancel()
          children.foreach(Runtime.unmount)
          host.clearChildren()
          _stream = null
          rebuilt = true
          onRecovery(error)
          // Exactly one fresh attempt. Its errors propagate rather than looping. Its callbacks still wait for the
          // enclosing hydration.
          val fresh = new HydrationSession(enclosing)
          _session = fresh
          own(Subscription.onClose(fresh.cancel()))
          body(using this)
          fresh.complete()
      }
    }
  }
}
