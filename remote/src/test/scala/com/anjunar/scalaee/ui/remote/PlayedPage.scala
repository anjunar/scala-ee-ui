package com.anjunar.scalaee.ui.remote

import com.anjunar.scalaee.property.Subscription
import com.anjunar.scalaee.ui.browser.{EventRule, HostElement, UiBrowser, Watch}
import com.anjunar.scalaee.ui.component.{AbstractComponent, Runtime, UiEnvironment, UiErrorHandler}
import com.anjunar.scalaee.ui.html.{DocumentHead, ElementComponent, HeadEntry}
import com.anjunar.scalaee.ui.i18n.I18nRuntime
import com.anjunar.scalaee.ui.ssr.SsrHostElement

import scala.collection.mutable

/** The browser of a suite: the player on the string backend's nodes, and the messages that a user's actions become. What
  * a DOM does by itself, an event's way from the inside to the outside and the choice in a group of radio buttons, it
  * does here; the Playwright suite has the real one.
  */
final class ShownPage {
  val screen       = new SsrHostElement("div")
  private lazy val senses: Player.Senses = new Player.Senses {
    def watch(number: Int, kind: Int, nodes: List[HostElement], numbers: List[Double]): Subscription = {
      watches += number -> new ShownWatch(kind, nodes, numbers)
      Subscription.onClose { val _ = watches.remove(number) }
    }
  }
  val player       = new Player(screen, (_, _, _, _) => (), frame, senses)

  /** What the page has the browser look after, by number, in the order in which it began. */
  val watches: mutable.LinkedHashMap[Int, ShownWatch] = mutable.LinkedHashMap.empty
  private var sent = 0

  /** What the page did with what is around it. */
  val journal                               = mutable.ArrayBuffer.empty[String]
  var entries: List[HeadEntry]              = Nil
  var htmlAttributes: List[(String, String)] = Nil

  private lazy val frame: PageFrame = new PageFrame {
    def navigate(address: String, replaces: Boolean): Unit = journal += s"${if (replaces) "replace" else "push"} $address"
    def back(address: String): Unit                        = journal += s"back $address"
    def scrollTo(element: HostElement | Null): Unit        =
      journal += s"scroll ${if (element == null) "top" else element.nn.attribute("id").get}"
    def describe(next: List[HeadEntry], attributes: List[(String, String)]): Unit = { entries = next; htmlAttributes = attributes }
    def download(address: String): Unit = journal += s"download $address"
    def shown(isThere: Boolean): Unit   = ()
  }

  /** The user goes to `address`, Back or Forward. */
  def went(address: String): String = {
    player.moved()
    sent += 1
    val out = new java.lang.StringBuilder
    out.append('[').append(sent).append(',').append(player.applied).append(",[],")
    Json.string(address, out)
    out.append(']').toString
  }

  /** Whether a rule prevented what the browser does by default with the last event. */
  var isPrevented: Boolean = false

  def html: String = screen.renderChildrenHtml()

  def mirrorOf(component: ElementComponent): RemoteElement = component.host.asInstanceOf[RemoteElement]
  def idOf(component: ElementComponent): Int               = mirrorOf(component).id

  /** The browser's node of `component`. */
  def shown(component: ElementComponent): HostElement = shown(idOf(component))
  private def shown(id: Int): HostElement             = player.node(id).asInstanceOf[HostElement]

  /** The user changes the field, which the page does not know yet. */
  def edited(field: ElementComponent, value: String | Boolean): Unit = {
    val mirror = mirrorOf(field)
    value match {
      case checked: Boolean =>
        if (checked && mirror.attribute("type").contains("radio"))
          radiosOf(mirror).foreach(radio => shown(radio.id).setProperty("checked", false))
        shown(mirror.id).setProperty("checked", checked)
      case text: String =>
        val content = player.textOf(mirror.id)
        if (content == null) shown(mirror.id).setProperty("value", text) else content.nn.setValue(text)
    }
    player.edit(mirror.id)
  }

  private def radiosOf(radio: RemoteElement): Seq[RemoteElement] = {
    var root = radio
    while (root.parentElement != null) root = root.parentElement.nn
    def below(element: RemoteElement): Seq[RemoteElement] =
      element +: element.children.take(element.count).toSeq.collect { case child: RemoteElement => child }.flatMap(below)
    below(root).filter(other => other.attribute("type").contains("radio") && other.attribute("name") == radio.attribute("name"))
  }

  /** The message about `event` at `target`, or `null` if the page wants none. The details are a key or a button and the
    * modifiers, as [[Protocol]] has them.
    */
  def message(target: ElementComponent, event: String, details: Any*): String | Null = {
    val told                       = new RemoteEvent(event, details.toVector.map { case number: Int => number.toDouble; case other => other })
    val path                       = mutable.ArrayBuffer.empty[(Int, Int)]
    val origin                     = mirrorOf(target)
    var node: RemoteElement | Null = origin
    isPrevented = false
    def pass(id: Int, element: RemoteElement): Unit =
      player.rulesAt(id, event).foreach { (number, rule) =>
        if (!told.isStopped || stoppedAt == id)
          if (rule.admits(new ShownEvent(told, origin, element)) && reaches(rule, origin, element)) {
            if (rule.prevents) told.isPrevented = true
            if (rule.stops) { told.isStopped = true; stoppedAt = id }
            if (!rule.isSilent) path += id -> number
          }
      }
    stoppedAt = 0
    while (node != null) { pass(node.nn.id, node.nn); node = node.nn.parentElement }
    pass(Protocol.Window, window)
    isPrevented = told.isPrevented
    if (path.isEmpty) null
    else raw(takeEdits(), event, told.details, path.flatMap((id, rule) => List(id, rule)).toSeq*)
  }
  private var stoppedAt = 0

  /** Around everything there is. */
  private lazy val window = new RemoteElement(new Recorder(false), "window")

  private def takeEdits(): List[(Int, Int, String | Boolean | Edited)] = {
    val taken = List.newBuilder[(Int, Int, String | Boolean | Edited)]
    player.takeEdits(0)((id, edits, value) => taken += ((id, edits, value)))
    taken.result()
  }

  /** The numbers of the watches of this kind at `node`. */
  def watching(kind: Int, node: ElementComponent): Seq[Int] =
    watches.collect { case (number, watch) if watch.kind == kind && (watch.nodes.head eq shown(node)) => number }.toSeq

  /** What the browser has measured, each with the number of its watch first. */
  def reports(told: Seq[Double]*): String = {
    sent += 1
    told.map(_.mkString("[", ",", "]")).mkString(s"[$sent,${player.applied},[],[", ",", "]]")
  }

  /** What the fields hold, without an event. */
  def fields(): String = raw(takeEdits(), "", Vector.empty)

  /** Any message, with the number it has to have. */
  def raw(fields: List[(Int, Int, String | Boolean | Edited)], event: String, details: Vector[Any], path: Int*): String = {
    sent += 1
    val out = new java.lang.StringBuilder
    out.append('[').append(sent).append(',').append(player.applied).append(",[")
    fields.zipWithIndex.foreach { case ((field, edits, value), index) =>
      if (index > 0) out.append(',')
      out.append(field).append(',').append(edits).append(',')
      value match {
        case checked: Boolean => Json.value(Boolean.box(checked), out)
        case text: String     => Json.string(text, out)
        case edited: Edited   =>
          out.append('[').append(edited.start).append(',').append(edited.end).append(',')
          Json.string(edited.text, out)
          out.append(']')
      }
    }
    out.append(']')
    if (event.nonEmpty) {
      out.append(',')
      Json.string(event, out)
      out.append(",[")
      details.zipWithIndex.foreach { (detail, index) =>
        if (index > 0) out.append(',')
        Json.value(detail.asInstanceOf[AnyRef], out)
      }
      out.append(']')
      path.foreach(number => out.append(',').append(number))
    }
    out.append(']').toString
  }

  private def reaches(rule: EventRule, origin: RemoteElement, listening: RemoteElement): Boolean =
    rule.reaches(new ShownEvent(new RemoteEvent("", Vector.empty), origin, listening), shown(if (listening.id == 0) origin.id else listening.id))

  /** The browser's own event, as far as a rule asks. */
  private final class ShownEvent(event: RemoteEvent, origin: RemoteElement, listening: RemoteElement)
      extends RemoteUiEvent(event, listening) {
    override private[ui] def isOnListener: Boolean = origin eq listening

    /** Only selectors of one part each, a tag's name or an attribute with its value. */
    override private[ui] def isInside(selector: String): Boolean = {
      var node: RemoteElement | Null = origin
      var found                      = false
      while (!found && node != null && !(node eq listening)) {
        found = selector.split(",").exists(part => matches(node.nn, part.trim))
        node = node.nn.parentElement
      }
      found
    }

    private def matches(element: RemoteElement, part: String): Boolean = part match {
      case s"[$name=$value]" => element.attribute(name).contains(value)
      case tag               => element.tagName == tag
    }
  }
}

/** Something that the browser looks after at these nodes. */
final class ShownWatch(val kind: Int, val nodes: List[HostElement], val numbers: List[Double])

/** A page and the browser that shows it, without a wire: every turn's batch is played at once. */
final class PlayedPage(
    anchors: Boolean = false,
    language: I18nRuntime = I18nRuntime.Identity,
    address: String = "/",
    longestText: Int = Int.MaxValue
) {
  val errors  = mutable.ArrayBuffer.empty[String]
  val batches = mutable.ArrayBuffer.empty[String]

  private val note: UiErrorHandler = (error, where) => { val _ = errors += s"$where: ${error.getMessage}" }

  val tree    = new RemoteTree(note, anchors, address = address, longestText = longestText)
  val browser = new ShownPage
  export browser.{edited, entries, html, htmlAttributes, idOf, isPrevented, journal, player, shown}

  val environment: UiEnvironment = new UiEnvironment(UiBrowser.environment().dispatcher, note, language)

  /** Runs `body` as a turn of the page and shows what it changed, also when it failed. */
  def turn[A](body: => A): A =
    environment.dispatcher.turn {
      try body
      finally show()
    }

  /** Shows what has changed until now. */
  def show(): Unit = {
    val batch = tree.batch()
    if (batch != null) {
      batches += batch.nn
      val _ = player.play(batch.nn)
    }
  }

  def open[A <: AbstractComponent](component: => A): A = turn {
    val head = new DocumentHead
    head.connect(tree.head)
    val made = component
    DocumentHead.provide(head)(using made)
    Runtime.mountRoot(made, tree.root, environment)
  }

  /** The user goes to `address`, Back or Forward. */
  def goes(address: String): Unit = receive(browser.went(address))

  def receive(message: String): Unit = turn(tree.receive(RemoteMessage.parse(message)))

  /** The user changes the field, and the browser tells it with the event `event`. */
  def edit(field: ElementComponent, value: String | Boolean, event: String = "input"): Boolean = {
    edited(field, value)
    happens(field, event)
  }

  /** The browser tells of `event` at `target`, if the page wants to know; whether it does. */
  def happens(target: ElementComponent, event: String, details: Any*): Boolean = {
    val message = browser.message(target, event, details*)
    if (message != null) receive(message.nn)
    message != null
  }

  /** The browser tells what a watch of this kind at `node` found. */
  def tells(node: ElementComponent, kind: Int, numbers: Double*): Unit = {
    val watches = browser.watching(kind, node)
    require(watches.nonEmpty, s"The page watches nothing of the kind $kind there.")
    receive(browser.reports(watches.map(_.toDouble +: numbers)*))
  }

  /** The browser shows `node` as large as this. */
  def sized(node: ElementComponent, width: Double, height: Double): Unit = tells(node, Watch.Size, width, height, width, height)

  /** The user has scrolled `node` to here. */
  def scrolls(node: ElementComponent, top: Double, left: Double = 0): Boolean = happens(node, "scroll", top, left)

  /** What the last batch wants the browser to do: node, command, and a number if the command has one. */
  def commands: Seq[Seq[Int]] = {
    val batch = Wire.values(Wire.parse(batches.last))
    (2 until batch.length).map(index => Wire.values(batch(index))).filter(op => op(0) == Protocol.Command.toDouble)
      .map(op => (1 until op.length).map(index => op(index).asInstanceOf[Double].toInt))
  }

  def click(target: ElementComponent, modifiers: Int = 0): Boolean = happens(target, "click", 0, modifiers, 1, 2)
  def press(target: ElementComponent, key: String, modifiers: Int = 0): Boolean = happens(target, "keydown", key, modifiers)
}
