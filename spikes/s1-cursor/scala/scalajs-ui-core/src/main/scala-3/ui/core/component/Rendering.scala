package ui.core.component

import ui.core.async.AsyncRenderContext

/** S1: what components asked a cursor in its third role, asked of the component in scope instead.
  *
  * 1.x read these off whatever cursor was in scope. Here they are read off the cursor that Runtime
  * derives for the component ([[Runtime.cursorFor]]): during composition the one 1.x passed down,
  * later the component's content cursor. In the target design (ARCHITECTURE.md 7.6, 12.1) they ask
  * the root's render session; S1 only proves that the component in scope is enough to find it.
  */
object Rendering {

  def isBrowser(using component: AbstractComponent): Boolean =
    Runtime.cursorFor(component).isBrowser

  def isHydrating(using component: AbstractComponent): Boolean =
    Runtime.cursorFor(component).isHydrating

  def browserUrl(using component: AbstractComponent): Option[String] =
    Runtime.cursorFor(component).browserUrl

  def asyncContext(using component: AbstractComponent): Option[AsyncRenderContext] =
    Runtime.cursorFor(component).asyncContext

  /** Runs `callback` once the server's markup has been claimed in full; at once outside hydration. */
  def afterHydration(callback: => Unit)(using component: AbstractComponent): Unit =
    Runtime.cursorFor(component).afterHydration(() => callback)
}
