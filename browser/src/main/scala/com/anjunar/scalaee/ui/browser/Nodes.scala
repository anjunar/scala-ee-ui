package com.anjunar.scalaee.ui.browser

import com.anjunar.scalaee.property.Subscription
import com.anjunar.scalaee.ui.component.HostNode
import com.anjunar.scalaee.ui.html.HeadSink

import scala.scalajs.js

// The browser's node abstraction (ARCHITECTURE 12.1): scalajs-ui 1.1.7's `ui.core.render` nodes on the core's
// `HostNode`. Two implementations exist, the DOM's here and the string backend's in scala-ee-ui-ssr. Where 1.x's
// render package knew both (the textarea's content, the mutation guard, the head sink), the nodes answer for
// themselves (UI2, D3). Since 1.2 there is a third, in scala-ee-ui-remote: a string backend's node whose changes go to a
// browser as messages (16).

/** A node of either backend; 1.x's `HostNode`. */
trait HtmlNode extends HostNode {
  def renderHtml(): String

  /** Whether this is a live DOM node, a browser render's, rather than a server render's string node. */
  def isBrowser: Boolean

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

  /** `on` for a handler that keeps the browser from what it would do itself. The default is prevented before `handler`
    * runs, and by the browser where the handler is on a server and could only say so too late (16.4).
    */
  def onInstead(eventName: String)(handler: UiEvent => Unit): Subscription =
    on(eventName) { event =>
      event.preventDefault()
      handler(event)
    }

  /** `on("keydown")` for the keys of these names alone (`EventDetails.chord`), in place of what the browser does with them.
    * A key that is part of a composition is none of them.
    */
  def onKeys(keys: Seq[String])(handler: UiEvent => Unit): Subscription =
    on("keydown") { event =>
      if (EventDetails.isOneOf(keys, event.details)) {
        event.preventDefault()
        handler(event)
      }
    }

  /** `on("click")` for a link that the application follows itself, unless it leads elsewhere or the click asks for
    * another window: the handler prevents the default where it does. A remote browser decides the same by itself.
    */
  private[ui] def onFollow(handler: UiEvent => Unit): Subscription = on("click")(handler)

  /** `on("keydown")` for a handler that itself keeps the browser from what it does with a press of `keys`
    * (`EventDetails.chord`). It may hear of any other key as well and leaves those alone. A remote browser prevents by
    * itself what it has to, and tells of `keys` alone.
    *
    * @param onlyHere
    *   whether the keys are the handler's only where this element itself has the focus, and not one in it
    */
  private[ui] def onKeydown(keys: Seq[String], onlyHere: Boolean)(handler: UiEvent => Unit): Subscription = on("keydown")(handler)

  /** Moves the keyboard focus here, in a document that is shown. */
  def focus(): Unit = ()

  /** `focus` without scrolling anything into view, and with the text of a field chosen where `isChosen`. */
  private[ui] def focusInPlace(isChosen: Boolean): Unit = focus()

  /** What this element measures where it is shown (16.8); none in what a server renders once. */
  private[ui] def view: Option[HostView] = None

  /** Runs `changed` once this element has a size, and whenever it has another one; never where `view` is none. */
  private[ui] def onResize(changed: () => Unit): Subscription = Subscription.empty

  /** Runs `task` with the next picture of the browser, or once the current turn is over where the tree is on a server;
    * never where `view` is none.
    */
  private[ui] def onFrame(task: () => Unit): Subscription = Subscription.empty

  /** Lets the elements in this one know how far its scroller that is listened to is scrolled sideways, as the CSS variable
    * `HostView.ScrollLeft`: where the tree is on a server, a component comes too late for what has to go along with it.
    */
  private[ui] def tellScrollLeft(): Unit = ()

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

trait UiEvent {

  /** The browser's event where the handler runs in the browser. On a server (16) it is `details`. */
  def raw: Any

  /** Keeps the browser from its default action. A handler on a server is too late for that: it is declared there, with
    * `EventDsl.on(eventName, preventDefault = true)`.
    */
  def preventDefault(): Unit
  def stopPropagation(): Unit

  /** What was pressed and where, the same wherever the handler runs. */
  def details: EventDetails = EventDetails.of(raw)

  /** The elements from where the event happened up to `element`, without it: empty where it happened at `element` itself,
    * none where it happened somewhere else or nobody knows.
    */
  private[ui] def pathTo(element: HostElement): Option[Vector[HostElement]] = None
}

/** What an event says about keys and pointer, without the browser's own type (16.4): what a handler reads that has to run
  * on a server as well.
  *
  * @param key
  *   the pressed key as `KeyboardEvent.key` names it, empty for other events
  * @param data
  *   the `detail` of a custom event as JSON, empty for other events: what a custom element tells
  * @param handled
  *   whether somebody has already prevented the default
  * @param focusVisible
  *   for `focus` and `focusin`, whether the focus is one to show, as the CSS of that name has it: it came by a key and not
  *   by a click
  * @param scrollTop
  *   for `scroll`, how far the element is scrolled down, in pixels
  */
final class EventDetails private[ui] (
    val key: String = "",
    val code: String = "",
    val button: Int = 0,
    val x: Double = 0,
    val y: Double = 0,
    val alt: Boolean = false,
    val ctrl: Boolean = false,
    val meta: Boolean = false,
    val shift: Boolean = false,
    val repeat: Boolean = false,
    val composing: Boolean = false,
    val handled: Boolean = false,
    val data: String = "",
    val focusVisible: Boolean = false,
    val scrollTop: Double = 0,
    val scrollLeft: Double = 0
) {

  /** The same, with the default prevented. */
  private[ui] def asHandled: EventDetails =
    if (handled) this
    else
      new EventDetails(
        key,
        code,
        button,
        x,
        y,
        alt,
        ctrl,
        meta,
        shift,
        repeat,
        composing,
        handled = true,
        data,
        focusVisible,
        scrollTop,
        scrollLeft
      )

  /** Without a modifier that gives a key or a click another meaning. */
  def isPlain: Boolean = !alt && !ctrl && !meta && !shift

  /** The pressed key with what was held with it, as `EventDsl.onKey` names it: `Enter`, `Shift+Tab`, `Ctrl+s`,
    * `Ctrl+Alt+Meta+Delete`, `Space` for a blank. Shift is not named for a key that writes something, whose `key` is
    * another one with it: `A`, `?`, `Ctrl+S`.
    */
  def chord: String =
    if (key.isEmpty) ""
    else
      s"${if (ctrl) "Ctrl+" else ""}${if (alt) "Alt+" else ""}${if (meta) "Meta+" else ""}${if (shift && key.length > 1) "Shift+" else ""}" +
        (if (key == " ") "Space" else key)
}

object EventDetails {

  val empty: EventDetails = new EventDetails()

  private[ui] def isOneOf(keys: Seq[String], pressed: EventDetails): Boolean =
    !pressed.composing && keys.contains(pressed.chord)

  /** Reads the properties of a browser's event, or of a plain object that a test hands in; nothing of anything else. */
  def of(raw: Any): EventDetails =
    raw match {
      case details: EventDetails => details
      case event: js.Object      =>
        val source = event.asInstanceOf[js.Dynamic]

        def flag(name: String): Boolean = {
          val value = source.selectDynamic(name)
          js.typeOf(value) == "boolean" && value.asInstanceOf[Boolean]
        }
        def text(name: String): String = {
          val value = source.selectDynamic(name)
          if (js.typeOf(value) == "string") value.asInstanceOf[String] else ""
        }
        def number(name: String): Double = {
          val value = source.selectDynamic(name)
          if (js.typeOf(value) == "number") value.asInstanceOf[Double] else 0
        }
        def data: String = {
          val value = source.selectDynamic("detail")
          if (js.typeOf(value) == "object" && value != null) js.JSON.stringify(value) else ""
        }

        val kind   = text("type")
        val target = source.selectDynamic("target")
        // A document that scrolls has its position elsewhere.
        def scrolled(name: String): Double = {
          val value = if (kind == "scroll" && target != null) target.selectDynamic(name) else ()
          if (js.typeOf(value) == "number") value.asInstanceOf[Double] else 0
        }

        new EventDetails(
          key = text("key"),
          code = text("code"),
          button = number("button").toInt,
          x = number("clientX"),
          y = number("clientY"),
          alt = flag("altKey"),
          ctrl = flag("ctrlKey"),
          meta = flag("metaKey"),
          shift = flag("shiftKey"),
          repeat = flag("repeat"),
          composing = flag("isComposing"),
          handled = flag("defaultPrevented"),
          data = data,
          focusVisible = (kind == "focusin" || kind == "focus") && js.typeOf(target.selectDynamic("matches")) == "function" &&
            target.applyDynamic("matches")(":focus-visible").asInstanceOf[Boolean],
          scrollTop = scrolled("scrollTop"),
          scrollLeft = scrolled("scrollLeft")
        )
      case _ => empty
    }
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
