package com.anjunar.scalaee.ui.browser

import com.anjunar.scalaee.ui.component.AbstractComponent

/** What components asked a cursor in its third role (7.6), asked of the component in scope. S1 found the cursor in
  * effect for the component; here the answer comes from its hosts and its root (12.1).
  */
object Rendering {

  /** Whether `component` runs in a browser: it can measure the page and call the DOM. */
  def isBrowser(using component: AbstractComponent): Boolean =
    RenderTree.isBrowser(component)

  /** Whether the handlers of `component`'s tree run: in a browser, and in a tree on a server that a browser shows
    * (Remote, section 16), not in a server render, which nobody can click. What needs the DOM asks [[isBrowser]], what
    * needs a user asks this.
    */
  def isLive(using component: AbstractComponent): Boolean =
    RenderTree.isLive(component)

  /** Whether `component`'s children still claim the server's nodes. */
  def isHydrating(using component: AbstractComponent): Boolean = {
    val stream = RenderTree.stream(component)
    stream != null && stream.isOpen
  }

  /** The URL the browser shows, path, query and fragment, as the render's root reports it; none in a server render. */
  def browserUrl(using component: AbstractComponent): Option[String] =
    if (!isLive) None
    else {
      val root = RenderTree.root(component)
      if (root == null) RenderRoot.windowUrl() else root.browserUrl
    }

  /** The history of the browser that shows `component`, if it is not this window's. */
  private[ui] def history(using component: AbstractComponent): PageHistory | Null = {
    val root = RenderTree.root(component)
    if (root == null) null else root.history
  }

  /** The cookies of the browser that shows `component`, if it is not this window's and the tree can ask for them. */
  private[ui] def cookies(using component: AbstractComponent): PageCookies | Null = {
    val root = RenderTree.root(component)
    if (root == null) null else root.cookies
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
