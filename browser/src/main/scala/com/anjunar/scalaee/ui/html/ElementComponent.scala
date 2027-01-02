package com.anjunar.scalaee.ui.html

import com.anjunar.scalaee.property.{ReadOnlyProperty, Subscription}
import com.anjunar.scalaee.ui.browser.{
  ElementSize,
  EventRule,
  HostElement,
  HostMutationGuard,
  HtmlHost,
  NodeParent,
  PacedListener,
  RenderTree,
  Rendering,
  TextAreaContent,
  UiBrowser,
  UiEvent
}
import com.anjunar.scalaee.ui.component.{ChildHost, HostNode, PhysicalComponent, UiThread}
import org.scalajs.dom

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

  // Lists: an element has few classes, and a page on a server is held with all its elements.
  private var baseClasses = List.empty[String]
  private var userClasses = List.empty[String]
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
  override protected def create(): HostNode = RenderTree.nodeParent(this).newElement(elementName, isSvg)

  /** Whether the element is one of SVG's ([[com.anjunar.scalaee.ui.svg.SvgElement]]): a document makes it in SVG's
    * namespace, without which a browser draws nothing of it.
    */
  private[ui] def isSvg: Boolean = false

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
      baseClasses = baseClasses :+ name
      syncClasses()
    }
  }

  def removeClass(name: String): Unit = {
    if (baseClasses.contains(name)) {
      checkClassWrite()
      baseClasses = baseClasses.filterNot(_ == name)
      syncClasses()
    }
  }

  def getClasses: Seq[String] = userClasses

  def setClasses(names: Seq[String]): Unit = {
    checkClassWrite()
    userClasses = names.toList
    syncClasses()
  }

  private def checkClassWrite(): Unit = {
    UiThread.check("classes")(using this)
    if (_host != null) HostMutationGuard.checkWrite(_host)
  }

  private def hostBound(): Unit =
    syncClasses()

  private def syncClasses(): Unit =
    if (_host != null) host.setClassNames(if (userClasses.isEmpty) baseClasses else (baseClasses ::: userClasses).distinct)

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

  override def onHandler(eventName: String, rule: EventRule | ReadOnlyProperty[EventRule])(handler: UiEvent => Unit): Unit =
    own(onDisposable(eventName, rule)(handler))

  override def onDisposable(eventName: String, rule: EventRule | ReadOnlyProperty[EventRule])(
      handler: UiEvent => Unit
  ): Subscription =
    withPace(eventName, rule, handler)(host.on(eventName, rule))

  override def onWindowHandler(eventName: String, rule: EventRule | ReadOnlyProperty[EventRule])(
      handler: UiEvent => Unit
  ): Unit =
    own(withPace(eventName, rule, handler)(host.onWindow(eventName, rule)))

  override def onSizeHandler(handler: ElementSize => Unit): Unit =
    own(host.onSize(size => dispatchEvent(handler(size))))

  override def onVisibleHandler(handler: Boolean => Unit): Unit =
    own(host.onVisible(isVisible => dispatchEvent(handler(isVisible))))

  /** Listens with `listen`, and hands `handler` as many of the events as the rule wants (16.4). */
  private def withPace(eventName: String, rule: EventRule | ReadOnlyProperty[EventRule], handler: UiEvent => Unit)(
      listen: (UiEvent => Unit) => Subscription
  ): Subscription = {
    val tell: UiEvent => Unit = event => dispatchEvent(handler(event))
    val isPaced               = rule match {
      case rule: EventRule => rule.isPaced
      case _               => true // or can be some time
    }
    if (!isPaced || host.pacesEvents) listen(tell)
    else {
      val paced     = new PacedListener(this, eventName, tell)
      val listening = listen(event => paced.take(EventRule.now(rule), event))
      Subscription.onClose { listening.close(); paced.close() }
    }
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
