package com.anjunar.scalaee.ui.browser

import com.anjunar.scalaee.ui.component.AbstractComponent
import org.scalajs.dom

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

  /** Whether the tree goes on living once it is shown: in a browser, or on a server for a browser that shows it (16).
    * What a server renders once and forgets is not.
    */
  def isLive(using component: AbstractComponent): Boolean =
    isBrowser || isRemote

  /** Whether the tree lives on a server for a browser that shows it (16): it knows of an element what that browser tells. */
  private[ui] def isRemote(using component: AbstractComponent): Boolean =
    RenderTree.remoteWindow(component) != null

  /** The URL the browser shows, path, query and fragment, as the render's root reports it; none for what a server
    * renders once.
    */
  def browserUrl(using component: AbstractComponent): Option[String] = {
    val root = RenderTree.root(component)
    if (root != null) root.browserUrl
    else if (isBrowser) RenderRoot.windowUrl()
    else None
  }

  /** `document.cookie` of the browser that shows a living tree. A page on a server knows those alone whose name begins with
    * `CookiePrefix`: what a component of ours keeps for the next visit.
    */
  private[ui] def cookies(using component: AbstractComponent): String = {
    val window = RenderTree.remoteWindow(component)
    if (window != null) window.cookies
    else if (isBrowser) dom.document.cookie
    else ""
  }

  /** Sets a cookie in the browser that shows a living tree, `text` as for `document.cookie`. */
  private[ui] def setCookie(text: String)(using component: AbstractComponent): Unit = {
    val window = RenderTree.remoteWindow(component)
    if (window != null) window.setCookie(text)
    else if (isBrowser) dom.document.cookie = text
  }

  private[ui] final val CookiePrefix = "ui-crawl-"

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
