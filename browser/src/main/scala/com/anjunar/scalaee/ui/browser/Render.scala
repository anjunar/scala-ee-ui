package com.anjunar.scalaee.ui.browser

import com.anjunar.scalaee.property.Subscription
import com.anjunar.scalaee.ui.component.{AbstractComponent, HostNode, PendingWork}
import org.scalajs.dom

import scala.concurrent.Future

// The render a tree belongs to (6.6, 7.6, 12.1). A root is mounted into one of these hosts; it stands outside the tree
// and is never mounted itself, like the test kit's screen. What 1.x asked a cursor in its third role -- whether this is a
// browser, whether it hydrates, its URL, its pending futures, what to run when hydration completes -- is asked of the
// component in scope (`Rendering`), which finds it here or on the way up.

/** The place a root goes, and the state of its render. */
trait RenderRoot extends HtmlHost with PendingWork {
  self: AbstractComponent =>

  /** Whether this render builds live DOM nodes, not a server render's string nodes. */
  def isBrowser: Boolean

  /** The futures the render waits for, where it waits for any. */
  def asyncContext: Option[AsyncRenderContext]

  /** The core's pending work (UI5, D4): a task joins the render's futures, where it waits for any. */
  def await(task: Future[Unit]): Unit = asyncContext.foreach(_.add(task))

  /** The hydration this render is, or `null` for a client or a server render. */
  private[ui] def hydrationSession: HydrationSession | Null

  /** The URL the browser shows (1.x `Cursor.browserUrl`): the window's for a browser render, none for a server's. A
    * render without a window answers its own, as 1.x's test cursors did.
    */
  def browserUrl: Option[String] = if (isBrowser) RenderRoot.windowUrl() else None

  /** What a page that lives on a server asks of its browser (16.5). `null` where the tree is in its browser, or where it is
    * rendered once and is gone.
    */
  private[ui] def remoteWindow: RemoteWindow | Null = null
}

/** The browser that shows a tree of this server, beside its document (16.5): its history, as the router drives its own, and
  * its cookies.
  */
private[ui] trait RemoteWindow {
  def push(url: String): Unit
  def replace(url: String): Unit

  /** Back and Forward: the browser is at the entry already, and `browserUrl` names it. */
  def onPopState(listener: () => Unit): Subscription

  /** To the element of that id, or to the top without one, once the browser shows what the tree is by then. */
  def scrollTo(fragment: Option[String]): Unit

  /** The cookies that say where the browser's lists were (`Rendering.cookies`), as they were when the page was made. */
  def cookies: String
  def setCookie(text: String): Unit
}

object RenderRoot {

  /** Path, query and fragment of the window's location. */
  def windowUrl(): Option[String] = {
    val location = dom.window.location
    Some(s"${location.pathname}${location.search}${location.hash}")
  }
}

/** A client render into an element (1.x `DomCursor.root`): every node is created and inserted. */
final class DomRoot(container: dom.Element, val asyncContext: Option[AsyncRenderContext] = None)
    extends AbstractComponent
    with RenderRoot {
  private val parentNode                                    = new DomHostElement(container)
  private[ui] def nodeParent: NodeParent                    = parentNode
  def isBrowser: Boolean                                    = true
  private[ui] def hydrationSession: HydrationSession | Null = null
  override private[ui] def createHostNode(): HostNode | Null = parentNode
}

/** The hydration of a document or of an element's content that a server rendered (1.x `HydratingCursor.root`): while
  * the session is open, each mount claims the next server node; `completeHydration` checks that every one was claimed
  * and runs what waited for the end of hydration.
  */
final class HydratingRoot(target: dom.Node, val asyncContext: Option[AsyncRenderContext] = None)
    extends AbstractComponent
    with RenderRoot {
  private val session = new HydrationSession(null)

  private val parentNode: NodeParent = target match {
    case document: dom.Document => _stream = ClaimStream.root(document, session); new DomDocumentParent(document)
    case element: dom.Element   => _stream = ClaimStream.root(element, session); new DomHostElement(element)
    case other => throw new IllegalArgumentException(s"Hydration needs a document or an element, not ${other.nodeName}.")
  }

  private[ui] def nodeParent: NodeParent                    = parentNode
  def isBrowser: Boolean                                    = true
  private[ui] def hydrationSession: HydrationSession | Null = session
  override private[ui] def createHostNode(): HostNode | Null = null

  /** Completes the hydration: every server node must have been claimed. */
  def completeHydration(): Unit = session.complete()

  def isCompleted: Boolean = session.isCompleted
}

/** The answers `Rendering` gives, found from a component. */
private[ui] object RenderTree {

  /** The root host of `component`'s tree, if it is a render's. */
  def root(component: AbstractComponent): RenderRoot | Null = {
    var current = component
    while (current._parent != null) current = current._parent.nn
    current._rootHost match {
      case root: RenderRoot => root
      case _                => null
    }
  }

  /** The stream `component`'s children claim from. */
  def stream(component: AbstractComponent): ClaimStream | Null = {
    var current: AbstractComponent | Null = component
    while (current != null) {
      val c = current.nn
      c match {
        case host: HtmlHost => return host._stream
        case _              => ()
      }
      c._markers match {
        case markers: BrowserMarkers => return markers.stream
        case _                       => ()
      }
      current = c._parent
      if (current == null) {
        c._rootHost match {
          case host: HtmlHost => return host._stream
          case _              => ()
        }
      }
    }
    null
  }

  /** The browser that shows `component`'s tree, where that is another process. */
  def remoteWindow(component: AbstractComponent): RemoteWindow | Null = {
    val root = RenderTree.root(component)
    if (root == null) null else root.remoteWindow
  }

  /** Whether `component` is in a browser render: the nearest node says so, the root where there is none. */
  def isBrowser(component: AbstractComponent): Boolean = {
    var current: AbstractComponent | Null = component
    while (current != null) {
      val c = current.nn
      c._host match {
        case node: HtmlNode => return node.isBrowser
        case _              => ()
      }
      c._markers match {
        case markers: BrowserMarkers => return markers.start.isBrowser
        case _                       => ()
      }
      current = c._parent
      if (current == null) {
        c._rootHost match {
          case root: RenderRoot => return root.isBrowser
          case _                => ()
        }
      }
    }
    false
  }

  /** The nearest hydration session: a boundary's, else the root's; `null` outside hydration. */
  def session(component: AbstractComponent): HydrationSession | Null = {
    var current: AbstractComponent | Null = component
    while (current != null) {
      val c = current.nn
      c match {
        case boundary: HydrationBoundary[?] if boundary._session != null => return boundary._session
        case _                                                            => ()
      }
      current = c._parent
      if (current == null) {
        c._rootHost match {
          case root: RenderRoot => return root.hydrationSession
          case _                => ()
        }
      }
    }
    null
  }

  /** Where a node is created for a component mounted without a host: a detached child (6.2). */
  def nodeParent(component: AbstractComponent): NodeParent = {
    var current: AbstractComponent | Null = component._parent
    while (current != null) {
      current.nn match {
        case host: HtmlHost if host._host != null || host.isInstanceOf[RenderRoot] => return host.nodeParent
        case _                                                                      => ()
      }
      current = current.nn._parent
    }
    val root = RenderTree.root(component)
    if (root == null)
      throw new IllegalStateException(s"'${component.getClass.getSimpleName}' is in no browser render.")
    root.nodeParent
  }
}
