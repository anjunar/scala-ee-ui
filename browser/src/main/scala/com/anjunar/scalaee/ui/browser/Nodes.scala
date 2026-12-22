package com.anjunar.scalaee.ui.browser

import com.anjunar.scalaee.property.{ReadOnlyProperty, Subscription}
import com.anjunar.scalaee.ui.component.HostNode
import com.anjunar.scalaee.ui.html.HeadSink

// The browser's node abstraction (ARCHITECTURE 12.1): scalajs-ui 1.1.7's `ui.core.render` nodes on the core's
// `HostNode`. Two implementations exist, the DOM's here and the string backend's in scala-ee-ui-ssr. Where 1.x's
// render package knew both (the textarea's content, the mutation guard, the head sink), the nodes answer for
// themselves (UI2, D3).

/** A node of either backend; 1.x's `HostNode`. */
trait HtmlNode extends HostNode {
  def renderHtml(): String

  /** Whether this is a live DOM node, a browser render's, rather than a server render's string node. */
  def isBrowser: Boolean

  /** Whether the tree's handlers run: in a browser, and in a tree on a server that a browser shows ([[Rendering.isLive]]). */
  def isLive: Boolean = isBrowser

  /** Whether `inner` is this node or lies below it; the mutation guard asks (D3). */
  private[ui] def containsNode(inner: HtmlNode): Boolean
}

/** What nodes are created in and inserted into: an element, or during hydration the document itself. */
trait NodeParent {
  def insertBefore(child: HostNode, before: Option[HostNode]): Unit
  def removeChild(child: HostNode): Unit

  /** `insertBefore` for the kernel's moves, which keep the focus and the selection through the child host's
    * `captureFocus` once per move; the DOM's `insertBefore` keeps them for each node it moves (6.5, UI2).
    */
  private[ui] def placeBefore(child: HostNode, before: Option[HostNode]): Unit = insertBefore(child, before)

  /** The backend's nodes, created where this parent's nodes are: a DOM element in its document, a string node. */
  private[ui] def newElement(tagName: String): HostElement
  private[ui] def newText(text: String): TextNode
  private[ui] def newComment(text: String): CommentNode
}

trait HostElement extends HtmlNode, NodeParent {
  def tagName: String
  def setAttribute(name: String, value: String): Unit
  def removeAttribute(name: String): Unit
  def attribute(name: String): Option[String]
  def setProperty(name: String, value: Any): Unit
  def property[T](name: String): Option[T]
  def setStyle(name: String, value: String): Unit
  def removeStyle(name: String): Unit
  def style(name: String): Option[String]
  def setClassNames(names: Seq[String]): Unit
  def insertChild(index: Int, child: HostNode): Unit
  def clearChildren(): Unit
  def childCount: Int
  def on(eventName: String)(handler: UiEvent => Unit): Subscription = Subscription.empty
  def onClick(handler: UiEvent => Unit): Subscription               = on("click")(handler)

  /** Listens under a rule, which the browser applies as the event happens; a property's rule is the one it holds then. */
  def on(eventName: String, rule: EventRule | ReadOnlyProperty[EventRule])(handler: UiEvent => Unit): Subscription =
    on(eventName)(event => EventRule.now(rule).at(this)(event)(handler))

  /** Whether what is behind the nodes gives a listener the pace its rule asks for (`EventRule.debounce`), and the page
    * does not have to: the browser that shows a page on a server.
    */
  private[ui] def pacesEvents: Boolean = false

  /** Listens at the window that shows this element. */
  def onWindow(eventName: String, rule: EventRule | ReadOnlyProperty[EventRule])(handler: UiEvent => Unit): Subscription =
    Subscription.empty

  /** The single value of a `<textarea>` (1.x `TextAreaContent.attach`). */
  private[ui] def attachTextAreaContent(initial: String, hydrating: Boolean): TextAreaContent

  /** The sink a `<head>` element hands to the document head (1.x `HeadSink.apply`). */
  private[ui] def headSink(html: Option[HostElement]): HeadSink
}

trait TextNode extends HtmlNode {
  def setText(value: String): Unit
  def getText: String

  /** UTF-16 offsets, matching Scala.js Strings and DOM CharacterData. No grapheme policy. */
  def spliceText(start: Int, deleteCount: Int, inserted: String): Unit = {
    val current = getText
    TextNode.checkSplice(current, start, deleteCount)
    val next = current.take(start) + inserted + current.drop(start + deleteCount)
    if (next != current) setText(next)
  }
}

object TextNode {
  private[ui] def checkSplice(text: String, start: Int, deleteCount: Int): Unit =
    require(
      start >= 0 && start <= text.length && deleteCount >= 0 &&
        deleteCount <= text.length - start,
      "Text splice is outside the UTF-16 range."
    )
}

trait CommentNode extends HtmlNode {
  def text: String
}

/** What a handler gets: what happened, the same on every backend. `raw` is the browser's own event, for code that runs in
  * a browser only.
  *
  * On a page that runs on a server the browser has gone on when a handler hears of an event, so that `preventDefault()`
  * comes too late there; the listener's [[EventRule]] says it beforehand.
  */
trait UiEvent {
  def raw: Any
  def preventDefault(): Unit
  def stopPropagation(): Unit

  /** The key of a key event, as the browser names it: `"a"`, `"Enter"`, `" "`; empty for any other event. */
  def key: String = NativeEvent.text(raw, "key")

  def shift: Boolean = NativeEvent.flag(raw, "shiftKey")
  def ctrl: Boolean  = NativeEvent.flag(raw, "ctrlKey")
  def alt: Boolean   = NativeEvent.flag(raw, "altKey")
  def meta: Boolean  = NativeEvent.flag(raw, "metaKey")

  /** The button of a mouse or pointer event, 0 for the main one; -1 for any other event. */
  def button: Int = NativeEvent.number(raw, "button", -1).toInt

  /** Where in the window a mouse or pointer event happened, in CSS pixels. */
  def x: Double = NativeEvent.number(raw, "clientX", 0)
  def y: Double = NativeEvent.number(raw, "clientY", 0)

  /** What the listening field holds: the text of an `<input>` or `<textarea>`, the chosen value of a `<select>`; empty
    * for an element that is no field.
    */
  def value: String = NativeEvent.ofListener(raw, "value") match {
    case text: String => text
    case _            => ""
  }

  /** Whether the listening checkbox or radio button is checked. */
  def checked: Boolean = NativeEvent.ofListener(raw, "checked") == true

  /** Whether a listener has prevented what the browser does by default. */
  def isPrevented: Boolean = NativeEvent.flag(raw, "defaultPrevented")

  // What a rule asks besides.
  private[ui] def isComposing: Boolean                = NativeEvent.flag(raw, "isComposing")
  private[ui] def isRepeated: Boolean                 = NativeEvent.flag(raw, "repeat")
  private[ui] def isOnListener: Boolean               = NativeEvent.isOnListener(raw)
  private[ui] def isInside(selector: String): Boolean = NativeEvent.isInside(raw, selector)
}

final class HostWriteBlocked extends IllegalStateException("The host is protected from UI mutations.")

enum HydrationMode {

  /** Every server-rendered node must be claimed by the client tree. */
  case Strict

  /** `<head>`: order and completeness are not guaranteed there. */
  case Head

  /** The range is adopted without validating its contents.
    *
    * Intended for when the client cannot yet rebuild the nodes -- for example, because a route loader is still running.
    * SSR content remains visible and is replaced once the client has its own tree.
    */
  case Adopt
}

/** The HTML elements that are written without a closing tag. */
object VoidElements {

  private val names: Set[String] =
    Set("area", "base", "br", "col", "embed", "hr", "img", "input", "link", "meta", "param", "source", "track", "wbr")

  def contains(tagName: String): Boolean =
    names.contains(tagName.toLowerCase)
}

/** The comments that stand for text in server-rendered HTML, and the escaping of character data. 1.x kept them on
  * `SsrTextNode`; hydration reads them as well, and the string nodes are in another module now.
  */
object HtmlText {

  /** Marks the position of an empty text node in server-rendered HTML: an empty text serializes to nothing, and a
    * browser would parse no node at all where the client builds one.
    */
  val EmptyAnchorLabel: String = "ui:text"

  val EmptyAnchor: String = s"<!--$EmptyAnchorLabel-->"

  /** Separates two adjacent literal text nodes in server-rendered HTML, which would otherwise parse back as one merged
    * Text node. It stands for no node of its own: hydration skips it as it skips inter-element whitespace.
    */
  val BoundaryLabel: String = "ui:text-boundary"

  val Boundary: String = s"<!--$BoundaryLabel-->"

  /** Escaping for HTML character data. */
  def escape(value: String): String =
    // Most text needs no escaping; the replacements would still build three new strings.
    if (value.indexOf('&') < 0 && value.indexOf('<') < 0 && value.indexOf('>') < 0) value
    else value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
}

/** Textarea owns one RCDATA value, not separately hydrated child components. */
trait TextAreaContent {
  def value: String
  def defaultValue: String
  def setValue(value: String): Unit
  def setDefaultValue(value: String): Unit

  /** Restores the current value, equivalent to setValue(defaultValue). Native form.reset() additionally clears the
    * browser's internal dirty-value flag.
    */
  def reset(): Unit
}

object TextAreaContent {
  def normalize(value: String): String = value.replace("\r\n", "\n").replace('\r', '\n')
}
