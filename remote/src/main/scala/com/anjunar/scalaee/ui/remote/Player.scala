package com.anjunar.scalaee.ui.remote

import com.anjunar.scalaee.property.Subscription
import com.anjunar.scalaee.ui.browser.{EventRule, HostElement, HtmlNode, TextAreaContent, TextNode, UiEvent}
import com.anjunar.scalaee.ui.html.HeadEntry

/** Plays batches in the browser (ARCHITECTURE 16.2): the recorder's operations on the nodes of the element that shows the
  * page. The nodes are the DOM backend's, with its rules for a move, for the focus and for the text of a `<textarea>`; on
  * the string backend's nodes the same player shows what a browser would, which is how the suites read it on the JVM.
  *
  * It holds no state of the application. A batch that names what is not there cannot be played: the two sides have lost
  * each other, `play` throws, and the page has to be loaded again.
  *
  * @param onEvent
  *   what happened at a node the page listens to: its number, that of the rule, the event's name and the event
  */
private[ui] final class Player(
    container: HostElement,
    onEvent: (Int, Int, String, UiEvent) => Unit,
    frame: PageFrame = PageFrame.None,
    senses: Player.Senses = Player.Blind
) {
  private val nodes     = new Numbered[HtmlNode]
  private val listeners = new Numbered[Player.Listening]
  private val texts     = new Numbered[TextAreaContent]
  private val fields    = new Numbered[Player.Field]
  private val rules     = new Numbered[EventRule]
  private val watches   = new Numbered[Player.Watched]
  private var changed   = List.empty[Player.Field] // the last first
  private var played    = 0
  private var ways      = 0 // that the user has gone

  nodes.put(Protocol.Root, container)

  /** The number of the last batch, which every message to the server names. */
  def applied: Int = played

  /** Whether a batch that answers this message may move the focus. */
  private[remote] var movesFocus: Int => Boolean = _ => true

  /** How many nodes it knows, the element that shows the page included. */
  def size: Int = nodes.size

  /** Shows a batch and returns the number of the message it answers. One that was played already is passed over. */
  def play(batch: String): Int = {
    val parts  = Wire.values(Wire.parse(batch))
    val number = Player.int(parts(0))
    if (number > played + 1) throw new IllegalStateException(s"The batch $number came after $played.")
    if (number == played + 1) {
      var index = 2
      while (index < parts.length) {
        operation(Wire.values(parts(index)), Player.int(parts(1)))
        index += 1
      }
      played = number
    }
    Player.int(parts(1))
  }

  /** The user changed the field `id`: what the server says about an older value is void from now on, and the next message
    * has to tell what it holds. A radio button that was chosen takes the choice from the others of its group, of which
    * the browser says nothing.
    */
  def edit(id: Int): Unit = {
    val field = fields.get(id)
    if (field != null && !field.nn.isFile) {
      edit(field.nn)
      if (field.nn.isRadio && field.nn.group.nonEmpty)
        fields.foreach(other => if (!(other eq field) && other.isRadio && other.isGroupedWith(field.nn)) edit(other))
    }
  }

  private def edit(field: Player.Field): Unit = {
    field.edits += 1
    field.isUsers = true
    if (!field.isChanged) {
      field.isChanged = true
      changed ::= field
    }
  }

  /** The fields of `form` hold again what they held at first, and no event says so for each. */
  def resetForm(form: Any): Unit = fields.foreach(field => if (field.form == form && !field.isFile) edit(field))

  /** The user has gone to another address: what the page says about one it was at before is void from now on. */
  def moved(): Unit = ways += 1

  /** Gives `tell` the fields that the user has changed since the last call, for the message of this number: the field's
    * number, the count of the edits, and what the field holds now, or what is new in it if it is long. An island is asked
    * here and not earlier: it may take long to write down what it holds.
    */
  def takeEdits(message: Int)(tell: (Int, Int, String | Boolean | Edited) => Unit): Unit = {
    val told = changed.reverse
    changed = Nil
    told.foreach { field =>
      field.isChanged = false
      field.toldIn = message
      if (fields.get(field.id) eq field) tell(field.id, field.edits, news(field))
    }
  }

  private def news(field: Player.Field): String | Boolean | Edited = {
    val value = valueOf(field)
    field.known = value
    value match {
      case text: String =>
        val before = field.told
        field.told = text
        if (before.length < Protocol.LongText) text else Edited.between(before, text)
      case checked => checked
    }
  }

  def eachField(each: Player.Field => Unit): Unit = fields.foreach(each)

  def valueOf(field: Player.Field): String | Boolean = {
    val content = texts.get(field.id)
    if (field.isCheckable) field.element.property[Any]("checked").contains(true)
    else if (content != null) content.nn.value
    else field.element.property[Any]("value") match {
      case Some(text: String) => text
      case _                  => ""
    }
  }

  private def edits(id: Int): Int = {
    val field = fields.get(id)
    if (field == null) 0 else field.nn.edits
  }

  /** The rules under which the page listens to `event` at the node `id`, in the order in which it began to, by number. */
  private[remote] def rulesAt(id: Int, event: String): List[(Int, EventRule)] = {
    val listening = listeners.get(id)
    if (listening == null) Nil else listening.nn.rulesOf(event).map(number => number -> rule(number))
  }

  def node(id: Int): HtmlNode = {
    val node = nodes.get(id)
    if (node == null) throw new IllegalStateException(s"The page has no node $id.")
    node.nn
  }

  /** What the `<textarea>` `id` holds, or `null` for any other node. */
  def textOf(id: Int): TextAreaContent | Null = texts.get(id)

  private def element(id: Int): HostElement = node(id).asInstanceOf[HostElement]
  private def element(id: Any): HostElement = element(Player.int(id))

  private def before(id: Any): Option[HtmlNode] = {
    val number = Player.int(id)
    if (number == 0) None else Some(node(number))
  }

  private def operation(op: Wire.Values, answer: Int): Unit = Player.int(op(0)) match {
    case Protocol.Insert =>
      val parent = element(op(1))
      val next   = before(op(2))
      var index  = 3
      while (index < op.length) {
        parent.insertBefore(build(op(index)), next)
        index += 1
      }
    case Protocol.Move   => element(op(1)).insertBefore(node(Player.int(op(3))), before(op(2)))
    case Protocol.Remove =>
      val parent = element(op(1))
      var index  = 2
      while (index < op.length) {
        parent.removeChild(node(Player.int(op(index))))
        index += 1
      }
    case Protocol.Text      => node(Player.int(op(1))).asInstanceOf[TextNode].setText(op(2).asInstanceOf[String])
    case Protocol.Attribute =>
      val name = op(2).asInstanceOf[String]
      if (op(3) == null) element(op(1)).removeAttribute(name) else attribute(element(op(1)), name, op(3).asInstanceOf[String])
    case Protocol.Property =>
      val id    = Player.int(op(1))
      val name  = op(2).asInstanceOf[String]
      val known = if (op.length > 4) Player.int(op(4)) else 0
      if (!Protocol.isInput(name)) property(id, element(op(1)), name, op(3))
      else if (edits(id) <= known) {
        property(id, element(op(1)), name, op(3))
        val field = fields.get(id)
        if (field != null) {
          field.nn.isUsers = false
          if (!field.nn.isIsland) field.nn.said = valueOf(field.nn)
          else if (name == "value") field.nn.said = op(3) match { case text: String => text; case _ => "" }
          field.nn.known = field.nn.said
        }
      }
    case Protocol.Style =>
      val name = op(2).asInstanceOf[String]
      val node = element(op(1))
      if (senses.accepts(node, name, answer))
        if (op(3) == null) node.removeStyle(name) else node.setStyle(name, op(3).asInstanceOf[String])
    case Protocol.Listen   => listen(Player.int(op(1)), op(2).asInstanceOf[String], ruleOf(op))
    case Protocol.Unlisten =>
      val listening = listeners.get(Player.int(op(1)))
      if (listening != null) listening.nn.stop(op(2).asInstanceOf[String], ruleOf(op))
    case Protocol.Rule     =>
      var keys  = List.empty[String]
      var index = op.length - 1
      while (index >= 5) { keys ::= op(index).asInstanceOf[String]; index -= 1 }
      rules.put(Player.int(op(1)), new EventRule(keys, op(4).asInstanceOf[String], Player.int(op(2)), Player.int(op(3))))
    case Protocol.Forget =>
      var index = 1
      while (index < op.length) {
        var id   = Player.int(op(index))
        val last = Player.int(op(index + 1))
        while (id <= last) { forget(id); id += 1 }
        index += 2
      }
      var without = List.empty[Int]
      watches.foreach(watched => if (watched.isWithout(nodes)) without ::= watched.number)
      without.foreach(unwatch)
    case Protocol.Navigate =>
      if (Player.int(op(3)) == ways) frame.navigate(op(1).asInstanceOf[String], Player.int(op(2)) == 1)
    case Protocol.Scroll =>
      if (Player.int(op(2)) == ways) frame.scrollTo(if (Player.int(op(1)) == 0) null else element(op(1)))
    case Protocol.Head =>
      var entries = List.empty[HeadEntry]
      var index   = op.length - 1
      while (index >= 2) {
        val entry = Wire.values(op(index))
        val text  = if (entry.length > 3) Some(entry(3).asInstanceOf[String]) else None
        entries ::= new HeadEntry(entry(0).asInstanceOf[String], entry(1).asInstanceOf[String], attributes(entry(2)), text)
        index -= 1
      }
      frame.describe(entries, attributes(op(1)))
    case Protocol.Watching => watch(op)
    case Protocol.Command  => command(element(op(1)), op, answer)
    case Protocol.Download => frame.download(op(1).asInstanceOf[String])
    case Protocol.Back     => if (Player.int(op(2)) == ways) frame.back(op(1).asInstanceOf[String])
    case other             => throw new IllegalStateException(s"There is no operation $other.")
  }

  // --- what the browser looks after, and what it is to do ---------------------------------------------------------------

  private def watch(op: Wire.Values): Unit = {
    val number = Player.int(op(1))
    unwatch(number)
    if (op.length > 2) {
      val ids      = Wire.values(op(3))
      val values   = Wire.values(op(4))
      var nodes    = List.empty[HostElement]
      var numbers  = List.empty[Double]
      var index    = ids.length - 1
      while (index >= 0) { nodes ::= element(ids(index)); index -= 1 }
      index = values.length - 1
      while (index >= 0) { numbers ::= values(index).asInstanceOf[Double]; index -= 1 }
      val watched = new Player.Watched(number, ids)
      watches.put(number, watched)
      watched.subscription = senses.watch(number, Player.int(op(2)), nodes, numbers)
    }
  }

  private def unwatch(number: Int): Unit = {
    val watched = watches.get(number)
    if (watched != null) {
      watches.remove(number)
      watched.nn.subscription.close()
    }
  }

  private def command(node: HostElement, op: Wire.Values, answer: Int): Unit = {
    val number = if (op.length > 3) op(3).asInstanceOf[Double] else 0.0
    Player.int(op(2)) match {
      case Protocol.Focus       => if (movesFocus(answer)) node.focus()
      case Protocol.SelectText  => if (movesFocus(answer)) node.selectText()
      case Protocol.ScrollTop   => if (!senses.scrollTo(node, number)) node.scrollTopTo(number)
      case Protocol.ScrollLeft  => node.scrollLeftTo(number)
      case Protocol.ScrollTopBy => node.scrollTopBy(number)
      case Protocol.Reveal      => node.reveal()
      case other                => throw new IllegalStateException(s"There is no command $other.")
    }
  }

  private def attributes(list: Any): List[(String, String)] = {
    val values = Wire.values(list)
    var result = List.empty[(String, String)]
    var index  = values.length - 2
    while (index >= 0) {
      result ::= (values(index).asInstanceOf[String], values(index + 1).asInstanceOf[String])
      index -= 2
    }
    result
  }

  private def ruleOf(op: Wire.Values): Int = if (op.length > 3) Player.int(op(3)) else 0

  /** The rule of this number, 0 for the one that wants everything. */
  def rule(number: Int): EventRule = {
    val rule = if (number == 0) EventRule.any else rules.get(number)
    if (rule == null) throw new IllegalStateException(s"The page has no rule $number.")
    rule.nn
  }

  private def build(value: Any): HtmlNode =
    if (!Wire.isValues(value)) node(Player.int(value))
    else {
      val parts = Wire.values(value)
      val id    = Player.int(parts(0))
      val built = parts(1) match {
        case tag: String => buildElement(id, tag, parts)
        case kind        =>
          val text = parts(2).asInstanceOf[String]
          val node = if (Player.int(kind) == 0) container.newText(text) else container.newComment(text)
          nodes.put(id, node)
          node
      }
      built
    }

  private def buildElement(id: Int, tag: String, parts: Wire.Values): HostElement = {
    val element = container.newElement(tag)
    nodes.put(id, element)
    pairs(parts, 2)((name, value) => attribute(element, name, value.asInstanceOf[String]))
    pairs(parts, 4)((name, value) => element.setStyle(name, value.asInstanceOf[String]))
    var index = 6
    while (index < parts.length) {
      element.insertBefore(build(parts(index)), None)
      index += 1
    }
    // After the children: a select's value names one of its options.
    pairs(parts, 3)((name, value) => property(id, element, name, value))
    if (Protocol.isField(tag)) {
      val field = new Player.Field(id, element)
      fields.put(id, field)
      field.said = valueOf(field)
      field.known = field.said
      // Before the page's own listeners: these find the edit counted. `change` alone comes from what fills in forms by
      // itself, and for the rest follows an `input`.
      if (field.isIsland) {
        // What bubbles out of an island is nobody's business. One that has no `value` holds nothing that could change.
        field.watch(element.on("input")(event => if (event.isOnListener) edit(id)))
        field.watch(element.on("change")(event => if (event.isOnListener && !field.isChanged && field.known != valueOf(field)) edit(id)))
      } else {
        field.watch(element.on("input")(_ => { edit(id); field.shown = valueOf(field) }))
        field.watch(element.on("change")(_ => if (field.shown != valueOf(field)) { edit(id); field.shown = valueOf(field) }))
      }
    }
    if (parts.length > 5 && Wire.isValues(parts(5))) {
      val events = Wire.values(parts(5))
      index = 0
      while (index < events.length) {
        val event = events(index).asInstanceOf[String]
        index += 1
        val number = if (index < events.length && !events(index).isInstanceOf[String]) Player.int(events(index)) else 0
        if (number > 0) index += 1
        listen(id, event, number)
      }
    }
    element
  }

  private def attribute(element: HostElement, name: String, value: String): Unit =
    if (name == "style") element.setStyles(value) else element.setAttribute(name, value)

  private def pairs(parts: Wire.Values, at: Int)(each: (String, Any) => Unit): Unit =
    if (parts.length > at && Wire.isValues(parts(at))) {
      val list  = Wire.values(parts(at))
      var index = 0
      while (index < list.length) {
        each(list(index).asInstanceOf[String], list(index + 1))
        index += 2
      }
    }

  /** The two properties of a `<textarea>` are its text, which the backend's own adapter writes; `defaultValue` comes
    * first and says that there is one.
    */
  private def property(id: Int, element: HostElement, name: String, value: Any): Unit = {
    var content = texts.get(id)
    if (content == null && name == "defaultValue" && element.tagName == "textarea") {
      content = element.attachTextAreaContent(value.asInstanceOf[String], false)
      texts.put(id, content.nn)
    } else if (content == null) element.setProperty(name, value)
    else if (name == "defaultValue") content.nn.setDefaultValue(value.asInstanceOf[String])
    else if (name == "value") content.nn.setValue(if (value == null) "" else value.asInstanceOf[String])
    else element.setProperty(name, value)
  }

  private def listen(id: Int, event: String, number: Int): Unit = {
    var listening = listeners.get(id)
    if (listening == null) {
      listening = new Player.Listening
      listeners.put(id, listening.nn)
    }
    val rule                    = this.rule(number)
    val tell: UiEvent => Unit   = if (rule.isSilent) _ => () else received => onEvent(id, number, event, received)
    listening.nn.start(event, number)(
      if (id == Protocol.Window) container.onWindow(event, rule)(tell) else element(id).on(event, rule)(tell)
    )
  }

  /** Hears nothing more. What it shows stays. */
  def close(): Unit = {
    listeners.foreach(_.stopAll())
    fields.foreach(_.forget())
    watches.foreach(_.subscription.close())
  }

  private def forget(id: Int): Unit = {
    nodes.remove(id)
    texts.remove(id)
    val field = fields.get(id)
    if (field != null) {
      field.nn.forget()
      fields.remove(id)
    }
    val listening = listeners.get(id)
    if (listening != null) {
      listening.nn.stopAll()
      listeners.remove(id)
    }
  }
}

private[ui] object Player {

  /** What looks after the page's watches, in a browser. */
  trait Senses {

    /** Begins with the watch of this number, a kind of `Watch`, at these nodes. */
    def watch(number: Int, kind: Int, nodes: List[HostElement], numbers: List[Double]): Subscription

    /** Whether the page has a say in this style of `node` at the moment, with a batch that answers this message: not in
      * what the user is just moving.
      */
    def accepts(node: HostElement, style: String, answer: Int): Boolean = true

    /** Scrolls the rows of a viewport that is as high as all of them, by what is around it; `false` for any other node. */
    def scrollTo(node: HostElement, top: Double): Boolean = false
  }

  /** Without a browser nobody sees anything. */
  object Blind extends Senses {
    def watch(number: Int, kind: Int, nodes: List[HostElement], numbers: List[Double]): Subscription = Subscription.empty
  }

  private final class Watched(val number: Int, ids: Wire.Values) {
    var subscription: Subscription = Subscription.empty

    def isWithout(nodes: Numbered[HtmlNode]): Boolean = {
      var index = 0
      while (index < ids.length && nodes.get(int(ids(index))) != null) index += 1
      index < ids.length
    }
  }

  /** A field, and what the user did to it. */
  final class Field(val id: Int, val element: HostElement) {
    var edits: Int                      = 0
    var isChanged: Boolean              = false // since the last message
    var isUsers: Boolean                = false // it holds what the user has entered, and not what the page said
    var toldIn: Int                     = 0     // the number of the message that said what it holds
    var said: String | Boolean          = ""    // what the page said last
    var shown: String | Boolean | Null  = null
    var known: String | Boolean         = ""    // what the page knows that it holds
    var told: String                    = ""    // the text that the page was told last
    val isIsland: Boolean               = Protocol.isIsland(element.tagName)
    private var watching                = List.empty[Subscription]

    private def kind: String = if (element.tagName == "input") element.attribute("type").getOrElse("").toLowerCase else ""

    def isRadio: Boolean     = kind == "radio"
    def isCheckable: Boolean = { val kind = this.kind; kind == "radio" || kind == "checkbox" }
    def isFile: Boolean      = kind == "file" // goes another way
    def group: String        = element.attribute("name").getOrElse("")
    def form: Any            = element.property[Any]("form").orNull

    def isGroupedWith(other: Field): Boolean = group == other.group && form == other.form

    def watch(subscription: Subscription): Unit = watching ::= subscription
    def forget(): Unit                          = watching.foreach(_.close())
  }

  /** The events of a node that the page listens to, each with the number of its rule. */
  final class Listening {
    private var entries = List.empty[Entry]

    def start(event: String, rule: Int)(subscribe: => Subscription): Unit =
      if (!entries.exists(_.is(event, rule))) entries ::= new Entry(event, rule, subscribe)

    def stop(event: String, rule: Int): Unit = {
      entries.foreach(entry => if (entry.is(event, rule)) entry.subscription.close())
      entries = entries.filter(!_.is(event, rule))
    }

    def stopAll(): Unit = {
      entries.foreach(_.subscription.close())
      entries = Nil
    }

    def rulesOf(event: String): List[Int] = entries.reverse.filter(_.event == event).map(_.rule)
  }

  private final class Entry(val event: String, val rule: Int, val subscription: Subscription) {
    def is(event: String, rule: Int): Boolean = this.event == event && this.rule == rule
  }

  def int(value: Any): Int = value.asInstanceOf[Double].toInt
}
