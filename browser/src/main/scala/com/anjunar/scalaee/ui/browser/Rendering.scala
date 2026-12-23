package com.anjunar.scalaee.ui.browser

import com.anjunar.scalaee.ui.component.AbstractComponent

/** What components asked a cursor in its third role (7.6), asked of the component in scope. S1 found the cursor in
  * effect for the component; here the answer comes from its hosts and its root (12.1).
  */
object Rendering {

  def isBrowser(using component: AbstractComponent): Boolean =
    RenderTree.isBrowser(component)

  /** Whether `component`'s children still claim the server's nodes. */
  def isHydrating(using component: AbstractComponent): Boolean = {
    val stream = RenderTree.stream(component)
    stream != null && stream.isOpen
  }

  /** The URL the browser shows, path, query and fragment, as the render's root reports it; none on a server. */
  def browserUrl(using component: AbstractComponent): Option[String] =
    if (!isBrowser) None
    else {
      val root = RenderTree.root(component)
      if (root == null) RenderRoot.windowUrl() else root.browserUrl
    }

  def asyncContext(using component: AbstractComponent): Option[AsyncRenderContext] = {
    val root = RenderTree.root(component)
    if (root == null) None else root.asyncContext
  }

  /** Runs `callback` once the server's markup has been claimed in full; at once outside hydration. Inside a hydration
    * boundary it waits for the boundary's session, and is dropped with a failed attempt.
    */
  def afterHydration(callback: => Unit)(using component: AbstractComponent): Unit = {
    val session = RenderTree.session(component)
    if (session == null) callback
    else session.afterComplete(() => callback)
  }
}
