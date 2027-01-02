package com.anjunar.scalaee.ui.browser

import com.anjunar.scalaee.property.{ReadOnlyProperty, Subscription}
import com.anjunar.scalaee.ui.component.HostNode
import com.anjunar.scalaee.ui.html.{BrowserHeadSink, HeadSink}
import org.scalajs.dom

import scala.concurrent.Future
import scala.scalajs.js

// The DOM backend's nodes (12.2): 1.x's DomHostElement, DomTextNode and DomCommentNode, which now also create the nodes
// their children get (DomCursor's part) and answer the questions 1.x's render package asked about them (D3).

/** A node of the DOM backend. */
sealed trait DomNode extends HtmlNode {
  private[ui] def node: dom.Node

  final def underlying: Any       = node
  final def isBrowser: Boolean    = true
  private[ui] final def containsNode(inner: HtmlNode): Boolean = inner match {
    case other: DomNode => node.contains(other.node)
    case _              => false
  }
}

final class DomHostElement(private[ui] val node: dom.Element) extends HostElement, DomNode {
  def tagName: String = node.tagName.toLowerCase

  def setAttribute(name: String, value: String): Unit = {
    if (attribute(name).contains(value)) return
    HostMutationGuard.checkWrite(this)
    node.setAttribute(name, value)
  }
  def removeAttribute(name: String): Unit = {
    if (attribute(name).isEmpty) return
    HostMutationGuard.checkWrite(this)
    node.removeAttribute(name)
  }
  def attribute(name: String): Option[String] = Option(node.getAttribute(name))

  def setProperty(name: String, value: Any): Unit = {
    HostMutationGuard.checkRemoval(this)
    node.asInstanceOf[js.Dynamic].updateDynamic(name)(value.asInstanceOf[js.Any])
  }

  def property[T](name: String): Option[T] = {
    val value = node.asInstanceOf[js.Dynamic].selectDynamic(name)
    if (js.isUndefined(value) || value == null) None else Some(value.asInstanceOf[T])
  }

  def setStyle(name: String, value: String): Unit = {
    HostMutationGuard.checkWrite(this)
    val styles = inlineStyles
    if (styles != null) styles.setProperty(name, value)
  }

  def removeStyle(name: String): Unit = {
    HostMutationGuard.checkWrite(this)
    val styles = inlineStyles
    if (styles != null) styles.removeProperty(name)
  }

  override private[ui] def setStyles(text: String): Unit = {
    HostMutationGuard.checkWrite(this)
    val styles = inlineStyles
    if (styles == null) setAttribute("style", text) else styles.cssText = text
  }

  /** The element's own styles, HTML's and SVG's alike, or `null` for an element that has none (one of MathML's in some
    * browsers, one of an unknown namespace).
    */
  private def inlineStyles: dom.CSSStyleDeclaration | Null = {
    val styles = node.asInstanceOf[js.Dynamic].style
    if (js.isUndefined(styles)) null else styles.asInstanceOf[dom.CSSStyleDeclaration]
  }

  /** The inline value, not the computed one — the same scope as `setStyle`. */
  def style(name: String): Option[String] = {
    val styles = inlineStyles
    if (styles == null) None else Option(styles.getPropertyValue(name)).filter(_.nonEmpty)
  }

  def setClassNames(names: Seq[String]): Unit =
    if (names.isEmpty) removeAttribute("class")
    else setAttribute("class", names.mkString(" "))

  def insertChild(index: Int, child: HostNode): Unit = {
    val reference =
      if (index >= 0 && index < node.childNodes.length) node.childNodes.item(index)
      else null
    DomMove.insert(node, DomNodes.raw(child), reference)
  }

  def insertBefore(child: HostNode, before: Option[HostNode]): Unit =
    DomMove.insert(node, DomNodes.raw(child), before.map(DomNodes.raw).orNull)

  override private[ui] def placeBefore(child: HostNode, before: Option[HostNode]): Unit =
    DomMove.place(node, DomNodes.raw(child), before.map(DomNodes.raw).orNull)

  def removeChild(child: HostNode): Unit = {
    val rawChild = DomNodes.raw(child)
    if (rawChild.parentNode == node) {
      HostMutationGuard.checkRemoval(child)
      HostMutationGuard.checkWrite(this)
      node.removeChild(rawChild)
    }
  }

  def clearChildren(): Unit = {
    HostMutationGuard.checkRemoval(this)
    while (node.firstChild != null) node.removeChild(node.firstChild)
  }

  def childCount: Int = node.childNodes.length

  override def on(eventName: String)(handler: UiEvent => Unit): Subscription = {
    val listener: js.Function1[dom.Event, Unit] = event => handler(new DomUiEvent(event))
    node.addEventListener(eventName, listener)
    Subscription.onClose(node.removeEventListener(eventName, listener))
  }

  override def onWindow(eventName: String, rule: EventRule | ReadOnlyProperty[EventRule])(handler: UiEvent => Unit): Subscription =
    if (!UiBrowser.hasWindow) Subscription.empty
    else {
      val window                                  = dom.window
      val listener: js.Function1[dom.Event, Unit] = event => EventRule.now(rule).at(this)(new DomUiEvent(event))(handler)
      window.addEventListener(eventName, listener)
      Subscription.onClose(window.removeEventListener(eventName, listener))
    }

  override def onSize(handler: ElementSize => Unit): Subscription = Senses.onSize(node, handler)
  override def onVisible(handler: Boolean => Unit): Subscription  = Senses.onVisible(node, handler)
  override def measure(): Future[ElementSize]                     = Future.successful(Senses.sizeOf(node))

  override def focus(): Unit                                   = Senses.focus(node)
  override def selectText(): Unit                              = Senses.selectText(node)
  override def reveal(): Unit                                  = Senses.reveal(node)
  override private[ui] def scrollTopTo(top: Double): Unit      = node.scrollTop = top
  override private[ui] def scrollLeftTo(left: Double): Unit    = node.scrollLeft = left
  override private[ui] def scrollTopBy(distance: Double): Unit = node.scrollTop += distance

  def renderHtml(): String = node.outerHTML

  private[ui] def newElement(tagName: String): HostElement =
    new DomHostElement(node.ownerDocument.createElement(tagName))
  override private[ui] def newElement(tagName: String, svg: Boolean): HostElement =
    if (svg) SvgNamespace.newElement(node.ownerDocument, tagName) else newElement(tagName)
  private[ui] def newText(text: String): TextNode =
    new DomTextNode(node.ownerDocument.createTextNode(text))
  private[ui] def newComment(text: String): CommentNode =
    new DomCommentNode(node.ownerDocument.createComment(text))

  private[ui] def attachTextAreaContent(initial: String, hydrating: Boolean): TextAreaContent = {
    require(tagName == "textarea", "Textarea content requires a textarea host.")
    val content = new DomTextAreaContent(this, node.asInstanceOf[dom.HTMLTextAreaElement])
    if (!hydrating) {
      content.setDefaultValue(initial)
      content.setValue(initial)
    }
    content
  }

  private[ui] def headSink(html: Option[HostElement]): HeadSink =
    new BrowserHeadSink(node, html.collect { case element: DomHostElement => element.node })
}

/** SVG's elements in a document: one that `createElement` makes is an unknown element of HTML, whatever its name. */
private[browser] object SvgNamespace {
  private val Name = "http://www.w3.org/2000/svg"

  def newElement(document: dom.Document, tagName: String): HostElement =
    new DomHostElement(document.createElementNS(Name, tagName))
}

final class DomTextNode(private[ui] val node: dom.Text) extends TextNode, DomNode {
  def setText(value: String): Unit =
    if (node.data != value) {
      HostMutationGuard.checkWrite(this)
      node.data = value
    }

  override def spliceText(start: Int, deleteCount: Int, inserted: String): Unit = {
    TextNode.checkSplice(node.data, start, deleteCount)
    if (node.data.substring(start, start + deleteCount) != inserted) {
      HostMutationGuard.checkWrite(this)
      node.replaceData(start, deleteCount, inserted)
    }
  }
  def getText: String      = node.data
  def renderHtml(): String = node.data
}

final class DomCommentNode(private[ui] val node: dom.Comment) extends CommentNode, DomNode {
  def text: String         = node.data
  def renderHtml(): String = s"<!--${node.data}-->"
}

final class DomUiEvent(private val event: dom.Event) extends UiEvent {
  def raw: Any                = event
  def preventDefault(): Unit  = event.preventDefault()
  def stopPropagation(): Unit = event.stopPropagation()
}

/** The document as a parent, for the hydration of a whole document: its element is `<html>`, which the root claims. */
private[browser] final class DomDocumentParent(document: dom.Document) extends NodeParent {
  def insertBefore(child: HostNode, before: Option[HostNode]): Unit =
    DomMove.insert(document, DomNodes.raw(child), before.map(DomNodes.raw).orNull)

  override private[ui] def placeBefore(child: HostNode, before: Option[HostNode]): Unit =
    DomMove.place(document, DomNodes.raw(child), before.map(DomNodes.raw).orNull)

  def removeChild(child: HostNode): Unit = {
    val rawChild = DomNodes.raw(child)
    if (rawChild.parentNode == document) {
      HostMutationGuard.checkRemoval(child)
      document.removeChild(rawChild)
    }
  }

  private[ui] def newElement(tagName: String): HostElement = new DomHostElement(document.createElement(tagName))
  override private[ui] def newElement(tagName: String, svg: Boolean): HostElement =
    if (svg) SvgNamespace.newElement(document, tagName) else newElement(tagName)
  private[ui] def newText(text: String): TextNode          = new DomTextNode(document.createTextNode(text))
  private[ui] def newComment(text: String): CommentNode    = new DomCommentNode(document.createComment(text))
}

private final class DomTextAreaContent(host: HostElement, node: dom.HTMLTextAreaElement) extends TextAreaContent {
  import TextAreaContent.normalize

  def value: String                 = node.value
  def defaultValue: String          = normalize(node.defaultValue)
  def setValue(value: String): Unit = {
    val next = normalize(value)
    if (node.value != next) {
      HostMutationGuard.checkRemoval(host)
      node.value = next
    }
  }
  def setDefaultValue(value: String): Unit = {
    val next = normalize(value)
    if (defaultValue != next) {
      HostMutationGuard.checkRemoval(host)
      node.defaultValue = next
    }
  }
  def reset(): Unit = setValue(defaultValue)
}

/** Explicit browser interop for integrations such as selection and native input adapters. Document writes should use
  * UI hosts; raw DOM writes cannot be checked by mutation guards.
  */
object DomNodes {
  def option(node: HostNode): Option[dom.Node] = node match {
    case domNode: DomNode => Some(domNode.node)
    case _                => None
  }

  def raw(node: HostNode): dom.Node =
    node match {
      case domNode: DomNode => domNode.node
      case other            =>
        throw new IllegalArgumentException(s"Not a browser DOM node: ${other.getClass.getName}")
    }

  /** Counterpart to [[raw]]: wraps a DOM node in the matching HostNode. */
  def wrap(node: dom.Node): HtmlNode =
    node.nodeType match {
      case kind if kind == dom.Node.ELEMENT_NODE => new DomHostElement(node.asInstanceOf[dom.Element])
      case kind if kind == dom.Node.TEXT_NODE    => new DomTextNode(node.asInstanceOf[dom.Text])
      case kind if kind == dom.Node.COMMENT_NODE => new DomCommentNode(node.asInstanceOf[dom.Comment])
      case other                                 => throw new IllegalArgumentException(s"Unsupported DOM node type: $other")
    }
}

private[browser] object DomMove {

  /** Inserts or moves `child` before `before` and keeps the focus and the selection inside it (1.x `DomMove.insert`):
    * the nodes' own API, `insertBefore` and `insertChild`, which moves one node at a time.
    */
  def insert(parent: dom.Node, child: dom.Node, before: dom.Node): Unit =
    if (!inPlace(parent, child, before)) {
      check(parent, child)
      if (child.parentNode == null) parent.insertBefore(child, before)
      else {
        val restore = capture(Seq(child))
        move(parent, child, before)
        restore()
      }
    }

  /** Inserts or moves `child` before `before`, as `insert` does, but keeps nothing: the kernel moves a run of nodes and
    * has the host capture the focus and the selection once for all of them (`HtmlHost.captureFocus`, 6.5).
    */
  def place(parent: dom.Node, child: dom.Node, before: dom.Node): Unit =
    if (!inPlace(parent, child, before)) {
      check(parent, child)
      if (child.parentNode == null) parent.insertBefore(child, before)
      else move(parent, child, before)
    }

  /** What a move of `nodes` would lose, read before it: the focus inside one of them, with a text control's selection,
    * and the document's selection where its anchor or its focus lies inside one of them. The result puts it back after
    * the move. Native IME state cannot be reconstructed: protect its host with a mutation guard instead.
    */
  def capture(nodes: Seq[dom.Node]): () => Unit = {
    val attached = nodes.filter(_.parentNode != null)
    if (attached.isEmpty) return noRestore
    val inside           = new Inside(attached)
    val document         = attached.head.ownerDocument.asInstanceOf[dom.HTMLDocument]
    val active           = document.activeElement
    val hadFocus         = active != null && inside(active)
    val selection        = selectionWithRange(document)
    val restoreSelection = selection != null && (inside(selection.anchorNode) || inside(selection.focusNode))
    if (!hadFocus && !restoreSelection) return noRestore

    val anchor       = if (restoreSelection) selection.anchorNode else null
    val focus        = if (restoreSelection) selection.focusNode else null
    val anchorOffset = if (restoreSelection) selection.anchorOffset else 0
    val focusOffset  = if (restoreSelection) selection.focusOffset else 0
    val control      = if (hadFocus) active.asInstanceOf[js.Dynamic] else null
    val start        = if (hadFocus) control.selectDynamic("selectionStart") else js.undefined
    val end          = if (hadFocus) control.selectDynamic("selectionEnd") else js.undefined
    val direction    = if (hadFocus) control.selectDynamic("selectionDirection") else js.undefined
    () => {
      if (hadFocus && document.activeElement != active)
        control.applyDynamic("focus")(js.Dynamic.literal(preventScroll = true))
      if (restoreSelection && anchor.isConnected && focus.isConnected)
        selection
          .asInstanceOf[js.Dynamic]
          .applyDynamic("setBaseAndExtent")(anchor, anchorOffset, focus, focusOffset)
      // Restoring a range can focus its editing host, including when a nested control was active.
      if (restoreSelection && active != null && active.isConnected && document.activeElement != active)
        active
          .asInstanceOf[js.Dynamic]
          .applyDynamic("focus")(js.Dynamic.literal(preventScroll = true))
      if (hadFocus && !js.isUndefined(start) && start != null)
        control.applyDynamic("setSelectionRange")(start.asInstanceOf[js.Any], end.asInstanceOf[js.Any], direction.asInstanceOf[js.Any])
    }
  }

  private val noRestore: () => Unit = () => ()

  /** The document whose selection was found empty during the current script run, or `null`. */
  private var emptySelectionIn: dom.Document = null

  /** The document's selection where it holds a range, else `null`.
    *
    * Reading a selection is not free: Chromium brings style and layout up to date for every read of a selection that
    * holds no range (`DomSelection::rangeCount`, crbug.com/590369), and every move makes them stale again. In a list of
    * 10,000 rows a read costs as much as 50 moves (UI2, D7). So an empty selection is read once per script run: while a
    * script runs, only the script itself can select, since the user's selections arrive in tasks of their own, and a
    * move never selects anything. The answer is forgotten when the run ends, at the next microtask. A selection that
    * the same run makes later, through the Selection API, is not kept by its later moves; the focus and a text
    * control's selection are read for every move.
    */
  private def selectionWithRange(document: dom.HTMLDocument): dom.Selection =
    if (document == emptySelectionIn) null
    else {
      val selection = Option(document.defaultView).map(_.getSelection()).orNull
      if (selection == null || selection.anchorNode != null) selection
      else {
        if (emptySelectionIn == null)
          js.Promise.resolve[Unit](()).`then`[Unit]((_: Unit) => emptySelectionIn = null)
        emptySelectionIn = document
        null
      }
    }

  private def inPlace(parent: dom.Node, child: dom.Node, before: dom.Node): Boolean =
    child == before || (child.parentNode == parent && child.nextSibling == before)

  private def check(parent: dom.Node, child: dom.Node): Unit = {
    HostMutationGuard.checkDomInsertion(parent, child)
    val targetDocument =
      if (parent.nodeType == dom.Node.DOCUMENT_NODE) parent else parent.ownerDocument
    require(child.ownerDocument == targetDocument, "Moving across DOM documents is not supported.")
  }

  /** A connected node moves in one step where the browser can (`moveBefore`), which keeps its focus. */
  private def move(parent: dom.Node, child: dom.Node, before: dom.Node): Unit = {
    val dynamicParent = parent.asInstanceOf[js.Dynamic]
    if (
      js.typeOf(dynamicParent.selectDynamic("moveBefore")) == "function" &&
      parent.isConnected == child.isConnected && (child.nodeType == 1 || child.nodeType == 3)
    )
      dynamicParent.applyDynamic("moveBefore")(child, before)
    else parent.insertBefore(child, before)
  }

  /** Whether a node is one of `nodes` or lies below one: a walk up from the node, whatever the number of nodes. */
  private final class Inside(nodes: Seq[dom.Node]) {
    private val few = nodes.lengthCompare(4) <= 0
    private val set = if (few) null else { val s = js.Set.empty[dom.Node]; nodes.foreach(s.add); s }

    def apply(node: dom.Node): Boolean =
      if (node == null) false
      else if (few) nodes.exists(_.contains(node))
      else {
        var current = node
        while (current != null && !set.contains(current)) current = current.parentNode
        current != null
      }
  }
}
