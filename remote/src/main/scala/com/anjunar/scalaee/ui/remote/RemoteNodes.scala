package com.anjunar.scalaee.ui.remote

import com.anjunar.scalaee.property.Subscription
import com.anjunar.scalaee.ui.browser.{
  CommentNode,
  HostChecks,
  HostElement,
  HostMutationGuard,
  HtmlNode,
  TextAreaContent,
  TextNode,
  UiEvent
}
import com.anjunar.scalaee.ui.component.HostNode
import com.anjunar.scalaee.ui.html.HeadSink

// Remote's backend, the fourth of the browser's node abstraction (ARCHITECTURE 16.2): the mirror. A page's tree on the
// server builds and changes these nodes as it would the DOM's, and reads its own values back from them, so that no
// component asks the browser and waits. Each says to the recorder what changed; the recorder writes the batches.

/** A node of the mirror. */
private[ui] sealed trait RemoteNode extends HtmlNode {

  /** The number under which the browser has the node, 0 while it has it not. */
  private[remote] var id: Int = 0

  /** The recorder's, while it orders a list of children. */
  private[remote] var mark: Int = 0

  private[remote] var parentElement: RemoteElement | Null = null

  final def underlying: Any          = this
  final def isBrowser: Boolean       = false
  final override def isLive: Boolean = true

  private[ui] final def containsNode(inner: HtmlNode): Boolean = {
    var current: RemoteNode | Null = inner match {
      case node: RemoteNode => node
      case _                => null
    }
    while (current != null && !(current eq this)) current = current.nn.parentElement
    current != null
  }

  def renderHtml(): String =
    throw new UnsupportedOperationException("A remote page's nodes have no HTML: the browser has them.")
}

private[ui] final class RemoteText(recorder: Recorder, private var value: String) extends TextNode, RemoteNode {
  def getText: String             = value
  def setText(next: String): Unit =
    if (value != next) {
      HostMutationGuard.checkWrite(this)
      value = next
      recorder.changed(this, Protocol.Text, "")
    }
}

private[ui] final class RemoteComment(val text: String) extends CommentNode, RemoteNode

/** A listener that the tree has at an element, and the next one of the element. */
private[remote] final class Listener(val event: String, val handler: UiEvent => Unit) {
  var next: Listener | Null = null
}

private[ui] final class RemoteElement(recorder: Recorder, val tagName: String) extends HostElement, RemoteNode {
  HostChecks.tagName(tagName)

  // A server holds the nodes of every open page. Most elements have one attribute or two and nothing else, so the lists
  // are flat arrays, a name followed by its value, and `null` while they are empty.
  private[remote] var attributes: Array[AnyRef] | Null = null
  private[remote] var properties: Array[AnyRef] | Null = null
  private[remote] var styles: Array[AnyRef] | Null     = null
  private[remote] var children: Array[RemoteNode]      = RemoteElement.NoChildren
  private[remote] var count: Int                       = 0
  private[remote] var listeners: Listener | Null       = null

  /** The children as the browser has them, from their first change in a turn to its end. */
  private[remote] var sent: Array[RemoteNode] | Null = null

  /** How many of the user's edits of this field the page knows. */
  private[remote] var edits: Int = 0

  def setAttribute(name: String, value: String): Unit = {
    // The DOM writes `null` as a text; the wire has it for an attribute that goes.
    val next = if (value == null) "null" else value
    if (Pairs.get(attributes, name) != next) {
      HostChecks.attributeName(name)
      HostMutationGuard.checkWrite(this)
      attributes = Pairs.put(attributes, name, next)
      recorder.changed(this, Protocol.Attribute, name)
    }
  }

  def removeAttribute(name: String): Unit =
    if (Pairs.get(attributes, name) != null) {
      HostMutationGuard.checkWrite(this)
      attributes = Pairs.remove(attributes, name)
      recorder.changed(this, Protocol.Attribute, name)
    }

  def attribute(name: String): Option[String] = Option(Pairs.get(attributes, name).asInstanceOf[String])

  def setProperty(name: String, value: Any): Unit = {
    val next = RemoteElement.wireValue(tagName, name, value)
    HostMutationGuard.checkRemoval(this)
    if (Pairs.get(properties, name) != next) {
      properties = if (next == null) Pairs.remove(properties, name) else Pairs.put(properties, name, next.nn)
      recorder.changed(this, Protocol.Property, name)
    }
  }

  def property[T](name: String): Option[T] = Option(Pairs.get(properties, name)).asInstanceOf[Option[T]]

  /** What the user did to the field: the browser shows it already, so nothing goes back. */
  private[remote] def reported(name: String, value: AnyRef): Unit =
    properties = Pairs.put(properties, name, value)

  /** As `style.setProperty`: a name or a value that is not one declaration's is ignored, and what was set stays. */
  def setStyle(name: String, value: String): Unit =
    if (Pairs.get(styles, name) != value && value != null) {
      HostMutationGuard.checkWrite(this)
      if (HostChecks.isStyleName(name) && HostChecks.isStyleValue(value)) {
        styles = Pairs.put(styles, name, value)
        recorder.changed(this, Protocol.Style, name)
      }
    }

  def removeStyle(name: String): Unit =
    if (Pairs.get(styles, name) != null) {
      HostMutationGuard.checkWrite(this)
      styles = Pairs.remove(styles, name)
      recorder.changed(this, Protocol.Style, name)
    }

  def style(name: String): Option[String] = Option(Pairs.get(styles, name).asInstanceOf[String])

  def setClassNames(names: Seq[String]): Unit =
    if (names.isEmpty) removeAttribute("class")
    else setAttribute("class", names.mkString(" "))

  // --- children ------------------------------------------------------------------------------------------------------

  /** From the end: the kernel inserts before a virtual component's end anchor, which is mostly the last. */
  private def indexOf(node: HostNode): Int = {
    var index = count - 1
    while (index >= 0 && !(children(index) eq node)) index -= 1
    index
  }

  private def changesChildren(): Unit =
    if (id != 0 && sent == null) {
      sent = java.util.Arrays.copyOf(children, count)
      recorder.restructured(this)
    }

  def insertChild(index: Int, child: HostNode): Unit =
    insertBefore(child, if (index >= 0 && index < count) Some(children(index)) else None)

  def insertBefore(child: HostNode, before: Option[HostNode]): Unit = {
    require(!hasTextAreaContent, "Textarea content does not accept child components.")
    require(before.forall(indexOf(_) >= 0), "Insertion anchor does not belong to this host.")
    if (before.contains(child)) return
    val node = child match {
      case node: RemoteNode => node
      case _                => throw new IllegalArgumentException("A remote page's element takes a remote page's nodes.")
    }
    require(!node.containsNode(this), "Cannot insert a host into its own subtree.")
    HostMutationGuard.checkInsertion(this, node)
    val old = node.parentElement
    if (old != null) old.nn.take(node)
    changesChildren()
    val at = if (before.isEmpty) count else indexOf(before.get)
    if (count == children.length) {
      // A list of one child stays an array of one; a long one grows by half.
      val room = if (count == 0) 1 else if (count < 4) count + 2 else count + (count >> 1)
      children = java.util.Arrays.copyOf(children, room)
    }
    System.arraycopy(children, at, children, at + 1, count - at)
    children(at) = node
    count += 1
    node.parentElement = this
  }

  def removeChild(child: HostNode): Unit =
    child match {
      case node: RemoteNode if node.parentElement eq this =>
        HostMutationGuard.checkWrite(this)
        HostMutationGuard.checkRemoval(node)
        take(node)
      case _ => ()
    }

  private def take(node: RemoteNode): Unit = {
    changesChildren()
    val index = indexOf(node)
    System.arraycopy(children, index + 1, children, index, count - index - 1)
    count -= 1
    children(count) = null.asInstanceOf[RemoteNode]
    node.parentElement = null
  }

  def clearChildren(): Unit = {
    HostMutationGuard.checkRemoval(this)
    if (count > 0) {
      changesChildren()
      var index = 0
      while (index < count) { children(index).parentElement = null; index += 1 }
      children = RemoteElement.NoChildren
      count = 0
    }
  }

  def childCount: Int = count

  private[ui] def newElement(tagName: String): HostElement = new RemoteElement(recorder, tagName)
  private[ui] def newText(text: String): TextNode          = new RemoteText(recorder, text)
  private[ui] def newComment(text: String): CommentNode    = new RemoteComment(text)

  // --- events --------------------------------------------------------------------------------------------------------

  override def on(eventName: String)(handler: UiEvent => Unit): Subscription = {
    val listener = new Listener(eventName, handler)
    val first    = !listensTo(eventName)
    // In the order they were added, as a browser calls them.
    if (listeners == null) listeners = listener
    else {
      var last = listeners.nn
      while (last.next != null) last = last.next.nn
      last.next = listener
    }
    if (first) recorder.changed(this, Protocol.Listen, eventName)
    Subscription.onClose(unlisten(listener))
  }

  private def unlisten(listener: Listener): Unit = {
    var previous: Listener | Null = null
    var current                   = listeners
    while (current != null && !(current eq listener)) { previous = current; current = current.nn.next }
    if (current != null) {
      if (previous == null) listeners = listener.next else previous.nn.next = listener.next
      if (!listensTo(listener.event)) recorder.changed(this, Protocol.Listen, listener.event)
    }
  }

  private[remote] def listensTo(event: String): Boolean = {
    var current = listeners
    while (current != null && current.nn.event != event) current = current.nn.next
    current != null
  }

  /** The handlers of `event` as they are now: one that takes itself or another away does not disturb the round. */
  private[remote] def handlersOf(event: String): List[UiEvent => Unit] = {
    val found   = List.newBuilder[UiEvent => Unit]
    var current = listeners
    while (current != null) {
      if (current.nn.event == event) found += current.nn.handler
      current = current.nn.next
    }
    found.result()
  }

  // --- what a user can do ----------------------------------------------------------------------------------------------

  /** Whether a user can change what this element holds, a control of a form. */
  private[remote] def isField: Boolean = tagName == "input" || tagName == "select" || tagName == "textarea"

  private def isOn(name: String, attributeName: String): Boolean =
    property[Any](name).fold(Pairs.get(attributes, attributeName) != null)(_ == true)

  /** Whether the browser lets a user use this element: no control that is disabled, itself or by a field set around it,
    * whose first legend stays usable.
    */
  private[remote] def isUsable: Boolean =
    if (!isField && tagName != "button") true
    else {
      var usable                       = !isOn("disabled", "disabled")
      var inner: RemoteElement         = this
      var outer: RemoteElement | Null  = parentElement
      while (usable && outer != null) {
        val around = outer.nn
        if (around.tagName == "fieldset" && around.isOn("disabled", "disabled") && !(around.firstLegend eq inner)) usable = false
        inner = around
        outer = around.parentElement
      }
      usable
    }

  /** Whether the user can change the field, which can be read only as well. */
  private[remote] def isEditable: Boolean =
    isField && isUsable && (tagName == "select" || isCheckable || !isOn("readOnly", "readonly"))

  /** Whether the user checks this field and types nothing into it. */
  private[remote] def isCheckable: Boolean =
    tagName == "input" && {
      val kind = property[Any]("type").getOrElse(Pairs.get(attributes, "type"))
      kind == "checkbox" || kind == "radio"
    }

  private def firstLegend: RemoteElement | Null = {
    var index = 0
    while (index < count) {
      children(index) match {
        case element: RemoteElement if element.tagName == "legend" => return element
        case _                                                     => index += 1
      }
    }
    null
  }

  // --- the rest --------------------------------------------------------------------------------------------------------

  /** The text of a `<textarea>` is the value of two properties, as the browser has it; the player takes its cue from
    * `defaultValue` (ARCHITECTURE 12.2).
    */
  private def hasTextAreaContent: Boolean = tagName == "textarea" && Pairs.get(properties, "defaultValue") != null

  private[ui] def attachTextAreaContent(initial: String, hydrating: Boolean): TextAreaContent = {
    require(tagName == "textarea", "Textarea content requires a textarea host.")
    require(count == 0, "Textarea content cannot share a host with child components.")
    val content = new RemoteTextArea(this)
    content.setDefaultValue(initial)
    content.setValue(initial)
    content
  }

  private[ui] def headSink(html: Option[HostElement]): HeadSink = new RemoteHeadSink(this, html)
}

private[remote] object RemoteElement {
  val NoChildren: Array[RemoteNode] = new Array[RemoteNode](0)

  /** What a property can hold on the wire; every number is a `Double`, as in the browser. */
  private def wireValue(tagName: String, name: String, value: Any): AnyRef | Null = value match {
    case null             => null
    case text: String     => text
    case boolean: Boolean => Boolean.box(boolean)
    case number: Int      => Double.box(number.toDouble)
    case number: Double   => Double.box(number)
    case number: Long     => Double.box(number.toDouble)
    case number: Float    => Double.box(number.toDouble)
    case other            =>
      throw new IllegalArgumentException(
        s"The property '$name' of <$tagName> got a ${other.getClass.getName}, which cannot go to the browser."
      )
  }
}

private final class RemoteTextArea(host: RemoteElement) extends TextAreaContent {
  import TextAreaContent.normalize

  def value: String                        = host.property[String]("value").getOrElse("")
  def defaultValue: String                 = host.property[String]("defaultValue").getOrElse("")
  def setValue(value: String): Unit        = host.setProperty("value", normalize(value))
  def setDefaultValue(value: String): Unit = host.setProperty("defaultValue", normalize(value))
  def reset(): Unit                        = setValue(defaultValue)
}

/** Small maps as flat arrays, a name followed by its value. */
private[remote] object Pairs {
  private def indexOf(pairs: Array[AnyRef], name: String): Int = {
    var index = 0
    while (index < pairs.length && pairs(index) != name) index += 2
    if (index < pairs.length) index else -1
  }

  def get(pairs: Array[AnyRef] | Null, name: String): AnyRef | Null =
    if (pairs == null) null
    else {
      val index = indexOf(pairs.nn, name)
      if (index < 0) null else pairs.nn(index + 1)
    }

  def put(pairs: Array[AnyRef] | Null, name: String, value: AnyRef): Array[AnyRef] =
    if (pairs == null) Array[AnyRef](name, value)
    else {
      val old   = pairs.nn
      val index = indexOf(old, name)
      if (index >= 0) {
        old(index + 1) = value
        old
      } else {
        val next = java.util.Arrays.copyOf(old, old.length + 2)
        next(old.length) = name
        next(old.length + 1) = value
        next
      }
    }

  def remove(pairs: Array[AnyRef] | Null, name: String): Array[AnyRef] | Null =
    if (pairs == null) null
    else {
      val old   = pairs.nn
      val index = indexOf(old, name)
      if (index < 0) old
      else if (old.length == 2) null
      else {
        val next = new Array[AnyRef](old.length - 2)
        System.arraycopy(old, 0, next, 0, index)
        System.arraycopy(old, index + 2, next, index, old.length - index - 2)
        next
      }
    }
}
