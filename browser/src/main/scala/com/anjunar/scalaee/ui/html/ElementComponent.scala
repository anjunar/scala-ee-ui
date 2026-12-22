package com.anjunar.scalaee.ui.html

import com.anjunar.scalaee.property.{ReadOnlyProperty, Subscription}
import com.anjunar.scalaee.ui.browser.{
  HostElement,
  HostMutationGuard,
  HtmlHost,
  NodeParent,
  RenderTree,
  Rendering,
  TextAreaContent,
  UiBrowser,
  UiEvent
}
import com.anjunar.scalaee.ui.component.{ChildHost, HostNode, PhysicalComponent, UiThread}
import org.scalajs.dom

import scala.collection.mutable
import scala.scalajs.js

/** An HTML element (12.1, 19.1): what a component of 1.1.7 that declared a `tagName` extends now. It keeps that member,
  * the class, attribute, property, style and event members 1.x's `AbstractComponent` had, and is the child host of its
  * element: its node is created, or claimed from the server, by the host it is mounted into.
  */
abstract class ElementComponent
    extends PhysicalComponent
    with HtmlHost
    with ClassDsl
    with EventDsl
    with AttributeDsl
    with PropertyDsl
    with StyleDsl {

  val tagName: String

  private val baseClasses = new mutable.ArrayBuffer[String](1)
  private val userClasses = new mutable.ArrayBuffer[String](1)
  private var hostReady   = false

  def host: HostElement = _host match {
    case h: HostElement => h
    case _              =>
      throw new IllegalStateException(s"Component '${getClass.getSimpleName}' (tagName='$tagName') is not mounted.")
  }

  private[ui] def nodeParent: NodeParent = host

  /** `tagName`, checked where the node is made or claimed. The browser refuses an empty name and the server's string
    * would be `<>`; 1.1.7's `tagName = ""` was a component without an element, which is `AbstractCustomComponent` now.
    */
  private[ui] final def elementName: String = {
    if (tagName == null || tagName.isEmpty)
      throw new IllegalStateException(
        s"Component '${getClass.getSimpleName}' has an empty tagName: a component without an element of its own " +
          "extends AbstractCustomComponent (1.1.7's tagName = \"\")."
      )
    tagName
  }

  /** Only for a detached mount; otherwise the host creates the node (D1). */
  override protected def create(): HostNode = RenderTree.nodeParent(this).newElement(elementName)

  override private[ui] def onHostAttached(mountHost: ChildHost): Unit =
    if (!hostReady) {
      hostReady = true
      beforeHostBinding(_host)
      hostBound()
    }

  /** The value adapter of this `<textarea>`'s content (1.x `Cursor.claimTextAreaContent`). The content is the
    * adapter's, not text components': while the element hydrates, the adapter takes the server's content as it is and
    * the element claims all of it, or the hydration's end finds the server's text unclaimed.
    */
  private[ui] def claimTextAreaContent(initial: String): TextAreaContent = {
    val hydrating = Rendering.isHydrating(using this)
    val content   = host.attachTextAreaContent(initial, hydrating)
    if (hydrating) _stream.nn.takeRest()
    content
  }

  /** Runs after claiming a host, before bindings can overwrite server values. */
  def beforeHostBinding(node: HostNode): Unit = ()

  def addClass(name: String): Unit = {
    if (!baseClasses.contains(name)) {
      checkClassWrite()
      baseClasses += name
      syncClasses()
    }
  }

  def removeClass(name: String): Unit = {
    val idx = baseClasses.indexOf(name)
    if (idx >= 0) {
      checkClassWrite()
      baseClasses.remove(idx)
      syncClasses()
    }
  }

  def getClasses: Seq[String] = userClasses.toSeq

  def setClasses(names: Seq[String]): Unit = {
    checkClassWrite()
    userClasses.clear()
    userClasses ++= names
    syncClasses()
  }

  private def checkClassWrite(): Unit = {
    UiThread.check("classes")(using this)
    if (_host != null) HostMutationGuard.checkWrite(_host)
  }

  private def hostBound(): Unit =
    syncClasses()

  private def syncClasses(): Unit =
    if (_host != null) host.setClassNames((baseClasses ++ userClasses).distinct.toSeq)

  def classCondition(name: String, condition: ReadOnlyProperty[Boolean]): Unit =
    own(condition.observe { enabled =>
      if (enabled) addClass(name)
      else removeClass(name)
    })

  /** A DOM event's handler runs in the tree's batch (9.4). */
  def onHandler(eventName: String)(handler: UiEvent => Unit): Unit =
    own(onDisposable(eventName)(handler))

  def onClickHandler(handler: UiEvent => Unit): Unit =
    onHandler("click")(handler)

  def onDoubleClickHandler(handler: UiEvent => Unit): Unit =
    onHandler("dblclick")(handler)

  def onWindowKeyDownHandler(handler: dom.KeyboardEvent => Unit): Unit =
    if (UiBrowser.hasWindow) {
      val window                                        = dom.window
      val listener: js.Function1[dom.KeyboardEvent, Any] = event => dispatchEvent(handler(event))
      window.addEventListener("keydown", listener)
      own(Subscription.onClose(window.removeEventListener("keydown", listener)))
    }

  def onDisposable(eventName: String)(handler: UiEvent => Unit): Subscription =
    host.on(eventName)(event => dispatchEvent(handler(event)))

  override def onInstead(eventName: String)(handler: UiEvent => Unit): Unit =
    own(host.onInstead(eventName)(event => dispatchEvent(handler(event))))

  override def onKeys(keys: Seq[String])(handler: UiEvent => Unit): Unit =
    own(host.onKeys(keys)(event => dispatchEvent(handler(event))))

  /** Presses of keys that this element takes from the browser where it wants to, see `HostElement.onKeydown`. */
  private[ui] def onKeydown(keys: Seq[String], onlyHere: Boolean = false)(handler: UiEvent => Unit): Subscription =
    host.onKeydown(keys, onlyHere)(event => dispatchEvent(handler(event)))

  /** A click on a link that the application follows itself, see `HostElement.onFollow`. */
  private[ui] def onFollow(handler: UiEvent => Unit): Unit =
    own(host.onFollow(event => dispatchEvent(handler(event))))

  /** Moves the keyboard focus to this element, once it is in a document that is shown: in a handler, or when the tree
    * has been composed. Nothing happens in a page that a server renders once.
    */
  def focus(): Unit = {
    UiThread.check("focus")(using this)
    host.focus()
  }

  private def dispatchEvent(body: => Unit): Unit =
    if (!isDisposed) environment.dispatch(body)

  // Every setter calls the guard of T3 first (10.1): in a browser there is one thread, a server or a test may have more.
  def setAttribute(name: String, value: String): Unit = {
    UiThread.check("attribute")(using this)
    host.setAttribute(name, value)
  }

  def removeAttribute(name: String): Unit = {
    UiThread.check("attribute")(using this)
    host.removeAttribute(name)
  }

  def attribute(name: String): Option[String] =
    host.attribute(name)

  def setProperty(name: String, value: Any): Unit = {
    UiThread.check("property")(using this)
    host.setProperty(name, value)
  }

  def property[T](name: String): Option[T] =
    host.property[T](name)

  def setStyle(name: String, value: String): Unit = {
    UiThread.check("style")(using this)
    host.setStyle(name, value)
  }

  def removeStyle(name: String): Unit = {
    UiThread.check("style")(using this)
    host.removeStyle(name)
  }
}
