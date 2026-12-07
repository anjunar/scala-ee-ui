package com.anjunar.scalaee.ui.browser.testkit

import com.anjunar.scalaee.property.Subscription
import com.anjunar.scalaee.ui.browser.*
import com.anjunar.scalaee.ui.component.{AbstractComponent, HostNode, Runtime}
import com.anjunar.scalaee.ui.html.HeadSink
import com.anjunar.scalaee.ui.i18n.I18nRuntime

import scala.collection.mutable

// Browser nodes without a DOM, for the suites of the browser's modules on Node.js. 1.x's suites built such nodes as the
// nodes of test cursors (`TestHostElement`, `LinkTestCursor`, `TabsEventCursor`, ...); without a cursor a suite mounts
// its root into a `TestRoot`, whose nodes say that they are a browser's and record what the components write and
// listen to. A suite that needs a real hydration runs in the Playwright suite instead (UI2, D10).

/** A node of a test render. Each knows its parent, so that a move between two elements takes it out of the first, as
  * the DOM does (D6).
  */
sealed trait TestNode extends HtmlNode {
  private[testkit] var parent: TestElement | Null = null

  final def underlying: Any    = this
  final def isBrowser: Boolean = true

  /** The element this node is in. */
  def parentElement: Option[TestElement] = Option(parent)

  def textContent: String

  private[ui] def containsNode(inner: HtmlNode): Boolean = inner eq this
}

final class TestText(private var value: String) extends TextNode with TestNode {
  def setText(next: String): Unit = value = next
  def getText: String             = value
  def textContent: String         = value
  def renderHtml(): String        = HtmlText.escape(value)
}

final class TestComment(val text: String) extends CommentNode with TestNode {
  def textContent: String  = ""
  def renderHtml(): String = s"<!--$text-->"
}

/** An element: attributes, properties, styles, children and listeners, and events a suite fires. */
final class TestElement(val tagName: String, onCreate: TestElement => Unit = _ => ()) extends HostElement with TestNode {
  private val attributes = mutable.LinkedHashMap.empty[String, String]
  private val properties = mutable.Map.empty[String, Any]
  private val styles     = mutable.LinkedHashMap.empty[String, String]
  private val children   = mutable.ArrayBuffer.empty[TestNode]
  private val listeners  = mutable.LinkedHashMap.empty[String, mutable.ArrayBuffer[UiEvent => Unit]]

  def setAttribute(name: String, value: String): Unit = attributes.update(name, value)
  def removeAttribute(name: String): Unit             = attributes.remove(name)
  def attribute(name: String): Option[String]         = attributes.get(name)
  def setProperty(name: String, value: Any): Unit     = properties.update(name, value)
  def property[T](name: String): Option[T]            = properties.get(name).map(_.asInstanceOf[T])
  def setStyle(name: String, value: String): Unit     = styles.update(name, value)
  def removeStyle(name: String): Unit                 = styles.remove(name)
  def style(name: String): Option[String]             = styles.get(name)
  def setClassNames(names: Seq[String]): Unit         = attributes.update("class", names.mkString(" "))

  def insertChild(index: Int, child: HostNode): Unit = {
    val node = take(child)
    children.insert(math.min(index, children.size), node)
    node.parent = this
  }

  def insertBefore(child: HostNode, before: Option[HostNode]): Unit = {
    val node = take(child)
    before.map(b => children.indexWhere(_ eq b)).filter(_ >= 0) match {
      case Some(index) => children.insert(index, node)
      case None        => children += node
    }
    node.parent = this
  }

  def removeChild(child: HostNode): Unit = {
    val index = children.indexWhere(_ eq child)
    if (index >= 0) children.remove(index).parent = null
  }

  def clearChildren(): Unit = {
    children.foreach(_.parent = null)
    children.clear()
  }

  def childCount: Int = children.size

  /** A connected node leaves its parent when it is inserted elsewhere. */
  private def take(child: HostNode): TestNode = {
    val node = child.asInstanceOf[TestNode]
    node.parentElement.foreach(_.removeChild(node))
    node
  }

  override def on(eventName: String)(handler: UiEvent => Unit): Subscription = {
    val handlers = listeners.getOrElseUpdate(eventName, mutable.ArrayBuffer.empty)
    handlers += handler
    Subscription.onClose {
      val index = handlers.indexWhere(_ eq handler)
      if (index >= 0) handlers.remove(index)
      if (handlers.isEmpty) listeners.remove(eventName)
    }
  }

  // ------------------------------------------------------------------------------------------------- for the suites

  def childNodes: Seq[TestNode] = children.toSeq

  /** The element children, without texts and anchors. */
  def elements: Seq[TestElement] = children.collect { case element: TestElement => element }.toSeq

  /** This element and every element below it, in document order. */
  def descendants: Seq[TestElement] = this +: elements.flatMap(_.descendants)

  def find(tag: String): Seq[TestElement] = descendants.filter(_.tagName == tag)

  def classNames: Seq[String] = attribute("class").toSeq.flatMap(_.split(" ")).filter(_.nonEmpty)

  def hasListener(eventName: String): Boolean = listeners.contains(eventName)

  def textContent: String = children.map(_.textContent).mkString

  /** Runs the listeners of `eventName` with an event whose native event is `rawEvent`; whether one prevented the
    * default.
    */
  def fire(eventName: String, rawEvent: Any = null): Boolean = {
    var prevented = false
    val event = new UiEvent {
      def raw: Any                = rawEvent
      def preventDefault(): Unit  = prevented = true
      def stopPropagation(): Unit = ()
    }
    listeners.get(eventName).toSeq.flatMap(_.toSeq).foreach(_(event))
    prevented
  }

  def fireClick(rawEvent: Any = null): Boolean = fire("click", rawEvent)

  def renderHtml(): String = {
    val attrs = attributes.map((name, value) => s""" $name="${value.replace("\"", "&quot;")}"""").mkString
    if (VoidElements.contains(tagName)) s"<$tagName$attrs>"
    else s"<$tagName$attrs>${children.map(_.renderHtml()).mkString}</$tagName>"
  }

  override private[ui] def containsNode(inner: HtmlNode): Boolean =
    (inner eq this) || children.exists(_.containsNode(inner))

  private[ui] def newElement(tag: String): HostElement = {
    val element = new TestElement(tag, onCreate)
    onCreate(element)
    element
  }

  private[ui] def newText(text: String): TextNode        = new TestText(text)
  private[ui] def newComment(text: String): CommentNode  = new TestComment(text)

  private[ui] def attachTextAreaContent(initial: String, hydrating: Boolean): TextAreaContent = new TextAreaContent {
    private var current          = TextAreaContent.normalize(initial)
    private var initialValue     = current
    def value: String            = current
    def defaultValue: String     = initialValue
    def setValue(next: String): Unit = current = TextAreaContent.normalize(next)
    def setDefaultValue(next: String): Unit = initialValue = TextAreaContent.normalize(next)
    def reset(): Unit            = current = initialValue
  }

  private[ui] def headSink(html: Option[HostElement]): HeadSink =
    throw new UnsupportedOperationException("A test render has no document head.")
}

/** The root of a test render: a browser render without a window. Its URL is the suite's, as 1.x's
  * `BrowserTestCursor` answered its test history's; `onCreate` sees every element the tree creates.
  *
  * With `deferredHydration` the render belongs to a hydration session that completes only on [[completeHydration]]:
  * `Rendering.afterHydration` callbacks wait for it, as 1.x's `TabsEventCursor(deferredHydration = true)` let them
  * wait. The render claims no server nodes, so `Rendering.isHydrating` stays false; a suite that needs real claiming
  * runs in the Playwright suite (D10).
  */
final class TestRoot(
    url: () => Option[String] = () => None,
    onCreate: TestElement => Unit = _ => (),
    deferredHydration: Boolean = false
) extends AbstractComponent
    with RenderRoot {
  val element: TestElement = new TestElement("main", onCreate)

  private val session: HydrationSession | Null = if (deferredHydration) new HydrationSession(null) else null

  private[ui] def nodeParent: NodeParent                     = element
  def isBrowser: Boolean                                     = true
  def asyncContext: Option[AsyncRenderContext]               = None
  private[ui] def hydrationSession: HydrationSession | Null  = session
  override def browserUrl: Option[String]                    = url()
  override private[ui] def createHostNode(): HostNode | Null = element

  /** Whether a deferred hydration has not been completed yet: 1.x's `isHydrating` of the test cursors. */
  def isHydrationPending: Boolean = session != null && !session.nn.isCompleted

  /** Completes the deferred hydration: the waiting `afterHydration` callbacks run. Nothing without one. */
  def completeHydration(): Unit = if (session != null) session.nn.complete()

  def html: String = element.childNodes.map(_.renderHtml()).mkString
}

object TestRender {

  /** Mounts `component` as the root of a test render. */
  def mount[A <: AbstractComponent](
      component: A,
      root: TestRoot = new TestRoot(),
      i18n: I18nRuntime = I18nRuntime.Identity
  ): A =
    Runtime.mountRoot(component, root, UiBrowser.environment(i18n))
}
