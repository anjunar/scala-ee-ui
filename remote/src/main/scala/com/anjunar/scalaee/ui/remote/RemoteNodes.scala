package com.anjunar.scalaee.ui.remote

import com.anjunar.scalaee.property.{ReadOnlyProperty, Subscription}
import com.anjunar.scalaee.ui.browser.{
  CommentNode,
  ElementSize,
  EventRule,
  HostChecks,
  HostElement,
  HostMutationGuard,
  HtmlNode,
  TextAreaContent,
  TextNode,
  UiEvent,
  Watch
}
import com.anjunar.scalaee.ui.component.HostNode
import com.anjunar.scalaee.ui.html.HeadSink

import scala.concurrent.{Future, Promise}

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

/** A listener that the tree has at an element, and the next one of the element. It is its own subscription: a table has one
  * for each cell.
  */
private[remote] final class Listener(element: RemoteElement, val event: String, var rule: EventRule, val handler: UiEvent => Unit)
    extends Subscription {
  private var isOver                         = false
  var next: Listener | Null                  = null
  private var former: Listener.Former | Null = null

  /** Takes another rule, which the browser has from the batch `batch` on. */
  def become(next: EventRule, batch: Int): Unit = {
    // Of the rules of one turn the browser has had the first only.
    if (former == null || former.nn.until < batch) former = new Listener.Former(rule, batch, former)
    rule = next
  }

  /** The rule the browser had when `applied` was the last batch it had played: a listener whose rule follows the page's
    * state hears what the user did under the old one.
    */
  def ruleAt(applied: Int): EventRule = {
    var found   = rule
    var current = former
    while (current != null && current.nn.until > applied) {
      found = current.nn.rule
      current = current.nn.before
    }
    if (former != null && former.nn.until <= applied) former = null
    found
  }

  def isClosed: Boolean   = isOver
  def skipPending(): Unit = ()
  def close(): Unit       = if (!isOver) {
    isOver = true
    element.unlisten(this)
  }
}

private object Listener {

  /** A rule the browser had until the batch `until`, and the one before it. While the browser says nothing, these add up;
    * a page that changes a rule again and again must not grow by it, and forgets the oldest.
    */
  final class Former(val rule: EventRule, val until: Int, older: Former | Null) {
    private val count: Int    = if (older == null) 1 else if (older.nn.count == 8) 1 else older.nn.count + 1
    val before: Former | Null = if (count == 1) null else older
  }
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

  def property[T](name: String): Option[T] = {
    val value = Pairs.get(properties, name)
    Option(if (value == null && isField) initially(name) else value).asInstanceOf[Option[T]]
  }

  /** What a field holds before the page or the user has said it: what the markup says. */
  private def initially(name: String): AnyRef | Null = name match {
    case "checked" if Pairs.get(attributes, "checked") != null => Boolean.box(true)
    case "value" if tagName == "input"                         => Pairs.get(attributes, "value")
    case "value" if tagName == "select"                        =>
      val open   = options.filter(_.isChoosable).toList
      val chosen = open.filter(_.isOn("selected", "selected"))
      if (chosen.nonEmpty) chosen.last.optionValue else open.headOption.map(_.optionValue).orNull
    case _ => null
  }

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
    else setAttribute("class", if (names.tail.isEmpty) names.head else names.mkString(" "))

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
  override private[ui] def usesComments: Boolean           = recorder.anchors

  // --- events --------------------------------------------------------------------------------------------------------

  override def on(eventName: String)(handler: UiEvent => Unit): Subscription = on(eventName, EventRule.any)(handler)

  override def on(eventName: String, rule: EventRule | ReadOnlyProperty[EventRule])(handler: UiEvent => Unit): Subscription = {
    val listener = new Listener(this, eventName, sentRule(eventName, EventRule.now(rule)), handler)
    val known    = listensTo(eventName, listener.rule)
    // In the order they were added, as a browser calls them.
    if (listeners == null) listeners = listener
    else {
      var last = listeners.nn
      while (last.next != null) last = last.next.nn
      last.next = listener
    }
    if (!known) recorder.listening(this, eventName, listener.rule)
    rule match {
      case _: EventRule                  => listener
      case changing: ReadOnlyProperty[?] =>
        val following = changing.asInstanceOf[ReadOnlyProperty[EventRule]].observe { next =>
          val before = listener.rule
          val now    = sentRule(eventName, next)
          if (now != before) {
            listener.become(now, recorder.lastBatch + 1)
            recorder.listening(this, eventName, before)
            recorder.listening(this, eventName, now)
          }
        }
        Subscription.onClose { following.close(); listener.close() }
    }
  }

  override def onWindow(eventName: String, rule: EventRule | ReadOnlyProperty[EventRule])(handler: UiEvent => Unit): Subscription =
    recorder.window.on(eventName, rule)(handler)

  override private[ui] def pacesEvents: Boolean = true

  /** A form that is sent would load another page in place of this one: the browser never does. And it is sent once, until
    * the page has answered.
    */
  private def sentRule(event: String, rule: EventRule): EventRule = if (event == "submit") rule.prevent.oneAtATime else rule

  private[remote] def unlisten(listener: Listener): Unit = {
    var previous: Listener | Null = null
    var current                   = listeners
    while (current != null && !(current eq listener)) { previous = current; current = current.nn.next }
    if (current != null) {
      if (previous == null) listeners = listener.next else previous.nn.next = listener.next
      if (!listensTo(listener.event, listener.rule)) recorder.listening(this, listener.event, listener.rule)
    }
  }

  private[remote] def listensTo(event: String, rule: EventRule): Boolean = {
    var current = listeners
    while (current != null && !(current.nn.event == event && current.nn.rule == rule)) current = current.nn.next
    current != null
  }

  /** The handlers that hear `event` when the browser tells it under `rules` and had played the batch `applied`; as they
    * are now, so that one that takes itself or another away does not disturb the round.
    */
  private[remote] def heard(event: String, rules: List[EventRule], applied: Int): List[RemoteElement.Heard] = {
    val found   = List.newBuilder[RemoteElement.Heard]
    var current = listeners
    while (current != null) {
      val listener = current.nn
      if (listener.event == event) {
        val rule = listener.ruleAt(applied)
        if (rules.contains(rule)) found += new RemoteElement.Heard(rule, listener.handler)
      }
      current = listener.next
    }
    found.result()
  }

  // --- what only the browser knows and can do ---------------------------------------------------------------------------

  override def onSize(handler: ElementSize => Unit): Subscription =
    watch(Watch.Size, Nil, Nil)(told => handler(RemoteElement.size(told)))

  override def onVisible(handler: Boolean => Unit): Subscription =
    watch(Watch.Visible, Nil, Nil)(told => handler(told(0) != 0))

  override def measure(): Future[ElementSize] = {
    val answer = Promise[ElementSize]()
    ask(Watch.Size, Nil)(told => { val _ = answer.trySuccess(RemoteElement.size(told)) })
    answer.future
  }

  override def focus(): Unit                                   = recorder.command(this, Protocol.Focus)
  override def selectText(): Unit                              = recorder.command(this, Protocol.SelectText)
  override def reveal(): Unit                                  = recorder.command(this, Protocol.Reveal)
  override private[ui] def scrollTopTo(top: Double): Unit      = recorder.command(this, Protocol.ScrollTop, top)
  override private[ui] def scrollLeftTo(left: Double): Unit    = recorder.command(this, Protocol.ScrollLeft, left)
  override private[ui] def scrollTopBy(distance: Double): Unit = recorder.command(this, Protocol.ScrollTopBy, distance)

  override private[ui] def watch(kind: Int, others: List[HostElement], numbers: List[Double])(
      report: Vector[Double] => Unit
  ): Subscription = {
    val nodes = this :: others.map {
      case element: RemoteElement => element
      case _                      => throw new IllegalArgumentException("A remote page watches a remote page's nodes.")
    }
    val watching = new Watching(kind, nodes, numbers, false, report)
    recorder.watch(watching)
    Subscription.onClose(recorder.unwatch(watching))
  }

  override private[ui] def ask(kind: Int, numbers: List[Double])(answer: Vector[Double] => Unit): Unit =
    recorder.watch(new Watching(kind, List(this), numbers, true, answer))

  override private[ui] def showsStyle(name: String, value: String): Unit = {
    HostMutationGuard.checkWrite(this)
    styles = Pairs.put(styles, name, value)
  }

  // --- what a user can do ----------------------------------------------------------------------------------------------

  private[remote] def isField: Boolean = Protocol.isField(tagName)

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
  private def isEditable: Boolean =
    isUsable && (tagName == "select" || isCheckable || !RemoteElement.Untouched(kind) && !isOn("readOnly", "readonly"))

  private def kind: String =
    if (tagName != "input") ""
    else property[Any]("type").getOrElse(Pairs.get(attributes, "type")) match {
      case kind: String => kind.toLowerCase
      case _            => ""
    }

  /** Whether the user checks this field and types nothing into it. */
  private def isCheckable: Boolean = { val kind = this.kind; kind == "checkbox" || kind == "radio" }

  /** Takes what the user did to the field, which the browser shows already, so that nothing goes back. Whether it can be:
    * not in a field that the user cannot change, and in a `<select>` only an option that is there to be chosen.
    */
  private[remote] def report(value: String | Boolean): Boolean = isEditable && (value match {
    case checked: Boolean =>
      isCheckable && { properties = Pairs.put(properties, "checked", Boolean.box(checked)); true }
    case text: String if tagName == "select" =>
      val index = options.indexWhere(option => option.isChoosable && option.optionValue == text)
      if (index >= 0) {
        properties = Pairs.put(properties, "value", text)
        if (Pairs.get(properties, "selectedIndex") != null)
          properties = Pairs.put(properties, "selectedIndex", Double.box(index.toDouble))
      }
      index >= 0
    case text: String =>
      !isCheckable && { properties = Pairs.put(properties, "value", text); true }
  })

  /** Tells the browser once more what the field holds: the user did something to it that the page does not take. */
  private[remote] def repeat(): Unit =
    RemoteElement.Inputs.foreach(name => if (Pairs.get(properties, name) != null) recorder.changed(this, Protocol.Property, name))

  private def elements: Iterator[RemoteElement] = children.iterator.take(count).collect { case element: RemoteElement => element }

  /** The options of a `<select>`, in its groups too. */
  private def options: Iterator[RemoteElement] =
    elements.flatMap(child => if (child.tagName == "optgroup") child.elements else Iterator.single(child)).filter(_.tagName == "option")

  private def isChoosable: Boolean =
    !isOn("disabled", "disabled") &&
      !(parentElement != null && parentElement.nn.tagName == "optgroup" && parentElement.nn.isOn("disabled", "disabled"))

  /** What a `<select>` holds while this option is chosen: without a value of its own its text, with the spaces a reader
    * sees.
    */
  private def optionValue: String =
    property[Any]("value").getOrElse(Pairs.get(attributes, "value")) match {
      case value: String => value
      case _             =>
        children.iterator.take(count).collect { case text: RemoteText => text.getText }.mkString.trim.split("[ \t\n\f\r]+").mkString(" ")
    }

  private def firstLegend: RemoteElement | Null = elements.find(_.tagName == "legend").orNull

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

/** Something that the browser looks after at these nodes, the first of them the one it belongs to (16.7).
  *
  * @param once whether it is a question, which is over with its answer and with the node
  */
private[remote] final class Watching(
    val kind: Int,
    val nodes: List[RemoteElement],
    val numbers: List[Double],
    val once: Boolean,
    val report: Vector[Double] => Unit
) {
  var number: Int = 0

  /** The numbers of the nodes it was told the browser with, or none while the browser does not look after it. */
  var sentWith: List[Int] = Nil
}

private[remote] object RemoteElement {
  private def size(told: Vector[Double]): ElementSize = new ElementSize(told(0), told(1), told(2), told(3))

  val NoChildren: Array[RemoteNode] = new Array[RemoteNode](0)

  /** A handler that hears of an event, and the rule under which it does. */
  final class Heard(val rule: EventRule, val handler: UiEvent => Unit)

  /** What a field holds, by the names of its properties. */
  private val Inputs: List[String] = List("value", "checked", "selectedIndex")

  /** The kinds of `<input>` whose value is no user's: a file goes another way. */
  private val Untouched: Set[String] = Set("hidden", "button", "submit", "reset", "image", "file")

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
