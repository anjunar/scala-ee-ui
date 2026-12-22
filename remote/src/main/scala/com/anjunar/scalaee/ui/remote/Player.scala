package com.anjunar.scalaee.ui.remote

import com.anjunar.scalaee.property.Subscription
import com.anjunar.scalaee.ui.browser.{HostElement, HtmlNode, TextAreaContent, TextNode, UiEvent}

/** Plays batches in the browser (ARCHITECTURE 16.2): the recorder's operations on the nodes of the element that shows the
  * page. The nodes are the DOM backend's, with its rules for a move, for the focus and for the text of a `<textarea>`; on
  * the string backend's nodes the same player shows what a browser would, which is how the suites read it on the JVM.
  *
  * It holds no state of the application. A batch that names what is not there cannot be played: the two sides have lost
  * each other, `play` throws, and the page has to be loaded again.
  *
  * @param onEvent
  *   what happened at a node the page listens to: its number, the event's name and the event
  */
private[ui] final class Player(container: HostElement, onEvent: (Int, String, UiEvent) => Unit) {
  private val nodes     = new Numbered[HtmlNode]
  private val listeners = new Numbered[Player.Listening]
  private val texts     = new Numbered[TextAreaContent]
  private val edited    = new Numbered[Player.Edits]
  private var played    = 0

  nodes.put(Protocol.Root, container)

  /** The number of the last batch, which every message to the server names. */
  def applied: Int = played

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
        operation(Wire.values(parts(index)))
        index += 1
      }
      played = number
    }
    Player.int(parts(1))
  }

  /** The user changed the field `id`: what the server says about an older value is void from now on. */
  def edit(id: Int): Unit = edited.put(id, new Player.Edits(edits(id) + 1))

  def edits(id: Int): Int = {
    val count = edited.get(id)
    if (count == null) 0 else count.nn.count
  }

  def node(id: Int): HtmlNode = {
    val node = nodes.get(id)
    if (node == null) throw new IllegalStateException(s"The page has no node $id.")
    node.nn
  }

  /** What the `<textarea>` `id` holds, or `null` for any other node. */
  def textOf(id: Int): TextAreaContent | Null = texts.get(id)

  private def element(id: Any): HostElement = node(Player.int(id)).asInstanceOf[HostElement]

  private def before(id: Any): Option[HtmlNode] = {
    val number = Player.int(id)
    if (number == 0) None else Some(node(number))
  }

  private def operation(op: Wire.Values): Unit = Player.int(op(0)) match {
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
      if (op(3) == null) element(op(1)).removeAttribute(name) else element(op(1)).setAttribute(name, op(3).asInstanceOf[String])
    case Protocol.Property =>
      val id    = Player.int(op(1))
      val name  = op(2).asInstanceOf[String]
      val known = if (op.length > 4) Player.int(op(4)) else 0
      if (!Protocol.isInput(name) || edits(id) <= known) property(id, element(op(1)), name, op(3))
    case Protocol.Style =>
      val name = op(2).asInstanceOf[String]
      if (op(3) == null) element(op(1)).removeStyle(name) else element(op(1)).setStyle(name, op(3).asInstanceOf[String])
    case Protocol.Listen   => listen(Player.int(op(1)), element(op(1)), op(2).asInstanceOf[String])
    case Protocol.Unlisten =>
      val listening = listeners.get(Player.int(op(1)))
      if (listening != null) listening.nn.stop(op(2).asInstanceOf[String])
    case Protocol.Forget =>
      var index = 1
      while (index < op.length) {
        var id   = Player.int(op(index))
        val last = Player.int(op(index + 1))
        while (id <= last) { forget(id); id += 1 }
        index += 2
      }
    case other => throw new IllegalStateException(s"There is no operation $other.")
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
          if (Player.int(kind) == 0) container.newText(text) else container.newComment(text)
      }
      nodes.put(id, built)
      built
    }

  private def buildElement(id: Int, tag: String, parts: Wire.Values): HostElement = {
    val element = container.newElement(tag)
    pairs(parts, 2)((name, value) => element.setAttribute(name, value.asInstanceOf[String]))
    pairs(parts, 4)((name, value) => element.setStyle(name, value.asInstanceOf[String]))
    var index = 6
    while (index < parts.length) {
      element.insertBefore(build(parts(index)), None)
      index += 1
    }
    // After the children: a select's value names one of its options.
    pairs(parts, 3)((name, value) => property(id, element, name, value))
    if (parts.length > 5 && Wire.isValues(parts(5))) {
      val events = Wire.values(parts(5))
      index = 0
      while (index < events.length) {
        listen(id, element, events(index).asInstanceOf[String])
        index += 1
      }
    }
    element
  }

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

  private def listen(id: Int, element: HostElement, event: String): Unit = {
    var listening = listeners.get(id)
    if (listening == null) {
      listening = new Player.Listening
      listeners.put(id, listening.nn)
    }
    listening.nn.start(event)(element.on(event)(received => onEvent(id, event, received)))
  }

  private def forget(id: Int): Unit = {
    nodes.remove(id)
    texts.remove(id)
    edited.remove(id)
    val listening = listeners.get(id)
    if (listening != null) {
      listening.nn.stopAll()
      listeners.remove(id)
    }
  }
}

private object Player {
  final class Edits(val count: Int)

  /** The events of a node that the page listens to. */
  final class Listening {
    private var events = List.empty[(String, Subscription)]

    def start(event: String)(subscribe: => Subscription): Unit =
      if (!events.exists(_._1 == event)) events ::= (event -> subscribe)

    def stop(event: String): Unit = {
      events.foreach(entry => if (entry._1 == event) entry._2.close())
      events = events.filter(_._1 != event)
    }

    def stopAll(): Unit = {
      events.foreach(_._2.close())
      events = Nil
    }
  }

  def int(value: Any): Int = value.asInstanceOf[Double].toInt
}
