package com.anjunar.scalaee.ui.remote

import com.anjunar.scalaee.property.{Property, Subscription}
import com.anjunar.scalaee.ui.browser.{AsyncRenderContext, Engine, EventRule, HydrationSession, NodeParent, PageHistory, RenderRoot, UiEvent, Watch}
import com.anjunar.scalaee.ui.component.{AbstractComponent, HostNode, UiErrorHandler}
import com.anjunar.scalaee.ui.html.HeadSink

import scala.collection.mutable
import scala.util.control.NonFatal

/** The place a remote page's tree goes: its handlers run, and there is no DOM (ARCHITECTURE 16.2). */
private[ui] final class RemoteRoot(recorder: Recorder, frame: RemoteFrame, val asyncContext: Option[AsyncRenderContext])
    extends AbstractComponent
    with RenderRoot {
  private[ui] def nodeParent: NodeParent                     = recorder.container
  def isBrowser: Boolean                                     = false
  override def isLive: Boolean                               = true
  private[ui] def hydrationSession: HydrationSession | Null  = null
  override private[ui] def createHostNode(): HostNode | Null = recorder.container
  override def browserUrl: Option[String]                    = Some(frame.address)
  override private[ui] def history: PageHistory | Null       = frame
}

/** What the browser told of an event: the `raw` of the handlers' `UiEvent`s in a remote page. */
private[ui] final class RemoteEvent(val name: String, val details: Vector[Any]) {
  private[remote] var isPrevented = false
  private[remote] var isStopped   = false

  private[remote] def number(index: Int, default: Double): Double = details.lift(index) match {
    case Some(value: Double) => value
    case _                   => default
  }

  private[remote] def isScroll: Boolean = name == "scroll"

  private[remote] def has(modifier: Int): Boolean = !isScroll && (number(1, 0).toInt & modifier) != 0
}

/** The event for a handler at `listener`. */
private[remote] class RemoteUiEvent(val raw: RemoteEvent, listener: RemoteElement) extends UiEvent {

  /** The browser has gone on long ago: only the listener's rule prevents. */
  def preventDefault(): Unit =
    if (!raw.isPrevented) {
      raw.isPrevented = true
      Engine.warning(
        s"A handler of '${raw.name}' called preventDefault(), which comes too late in a page that runs on a server. " +
          s"""Say it with the listener: on("${raw.name}", EventRule.prevent) { ... }."""
      )
    }

  def stopPropagation(): Unit = raw.isStopped = true

  override def key: String = if (raw.details.length > 1) text else ""

  override def detail: String = if (raw.details.length == 1) text else ""

  private def text: String = raw.details.head match {
    case text: String => text
    case _            => ""
  }
  override def shift: Boolean = raw.has(Protocol.Shift)
  override def ctrl: Boolean  = raw.has(Protocol.Ctrl)
  override def alt: Boolean   = raw.has(Protocol.Alt)
  override def meta: Boolean  = raw.has(Protocol.Meta)
  override def button: Int    = if (raw.isScroll) -1 else raw.number(0, -1).toInt
  override def x: Double      = raw.number(2, 0)
  override def y: Double      = raw.number(3, 0)

  override def scrollTop: Double  = if (raw.isScroll) raw.number(0, 0) else 0
  override def scrollLeft: Double = if (raw.isScroll) raw.number(1, 0) else 0

  override def value: String = if (!listener.isField) "" else listener.property[Any]("value") match {
    case Some(text: String) => text
    case _                  => ""
  }
  override def checked: Boolean     = listener.property[Any]("checked").contains(true)
  override def isPrevented: Boolean = raw.isPrevented

  // The browser has looked at these, or it would not have told of the event.
  override private[ui] def isComposing: Boolean                = false
  override private[ui] def isRepeated: Boolean                 = false
  override private[ui] def isOnListener: Boolean               = true
  override private[ui] def isInside(selector: String): Boolean = false
}

/** A page's mirror and its end of the wire, without its turns: whoever holds it calls it in the page's turn, `flush` at
  * the end of each.
  *
  * @param errors
  *   takes what a handler throws, as a browser reports it: the event's other handlers still run
  */
private[ui] final class RemoteTree(
    errors: UiErrorHandler,
    anchors: Boolean = false,
    asyncContext: Option[AsyncRenderContext] = None,
    address: String = "/",
    longestText: Int = Int.MaxValue
) {
  private val recorder = new Recorder(anchors)
  private val frame    = new RemoteFrame(recorder.container, errors, address)
  private var received = 0

  recorder.frame = frame

  /** Where the page's component is mounted. */
  val root: RemoteRoot = new RemoteRoot(recorder, frame, asyncContext)

  /** Where the page's `DocumentHead` writes. */
  def head: HeadSink = frame

  /** Where the browser is, as far as the page knows. */
  def currentAddress: String = frame.address

  /** Lets the browser load a file, see [[PageFrame.download]]. */
  def download(address: String): Unit = frame.download(address)

  /** What the browser has not seen yet, or `null`, for whoever shows it at once and needs no connection. */
  def batch(): String | Null = {
    frame.settle()
    recorder.batch(received)
  }

  /** How many nodes the browser has. */
  def nodeCount: Int = recorder.nodeCount

  // --- the connection ---------------------------------------------------------------------------------------------------

  private var send: (String => Unit) | Null = null
  private val underWay                      = mutable.Queue.empty[RemoteTree.Sent] // what the browser has not confirmed
  private var weight                        = 0
  private var confirmed                     = 0

  /** Goes on, or begins, with a browser that has shown the batches up to `applied`: `send` gets the later ones once more
    * and from now on every new one, in place of the connection before. Closing the subscription says that the connection
    * is gone. The page goes on without one: what it changes meanwhile is one batch for the next.
    */
  def connect(applied: Int, send: String => Unit): Subscription = {
    if (applied < confirmed || applied > recorder.lastBatch)
      throw new RemoteProtocolException(s"The browser has shown the batch $applied, and it can be one of $confirmed to ${recorder.lastBatch} only.")
    confirm(applied)
    this.send = send
    underWay.foreach(sent => send(sent.batch))
    Subscription.onClose(if (this.send eq send) this.send = null)
  }

  /** Sends what has changed, if there is somebody to send it to and room on the way. */
  def flush(): Unit = {
    frame.settle()
    if (send != null && weight < Protocol.UnderWay) {
      val batch = recorder.batch(received)
      if (batch != null) {
        underWay += new RemoteTree.Sent(recorder.lastBatch, batch.nn)
        weight += Protocol.weight(batch.nn)
        send.nn(batch.nn)
      }
    }
  }

  private def confirm(applied: Int): Unit = {
    while (underWay.nonEmpty && underWay.head.number <= applied) weight -= Protocol.weight(underWay.dequeue().batch)
    if (applied > confirmed) confirmed = applied
  }

  // --- messages ---------------------------------------------------------------------------------------------------------

  /** A message of the browser's: first what the user's fields hold now, then the event. One that was received before does
    * nothing; one that cannot be changes nothing and throws.
    */
  def receive(message: RemoteMessage): Unit = {
    if (message.applied > recorder.lastBatch)
      throw new RemoteProtocolException(s"The message ${message.number} names the batch ${message.applied}, the last is ${recorder.lastBatch}.")
    if (message.number > received + 1)
      throw new RemoteProtocolException(s"The message ${message.number} came after ${received}.")
    message.reports.foreach { report =>
      val watching = recorder.watching(report.watch)
      if (watching != null && report.values.length != Watch.results(watching.nn.kind))
        throw new RemoteProtocolException(s"The message ${message.number} tells ${report.values.length} numbers of the watch ${report.watch}.")
    }
    val isNew  = message.number == received + 1
    val values = if (isNew) message.fields.map(valueOf) else Vector.empty
    if (recorder.longLength + values.indices.map(index => growth(message.fields(index), values(index))).sum > longestText)
      throw new RemoteProtocolException(s"The fields hold more than $longestText characters.", isTooLarge = true)
    confirm(message.applied)
    if (isNew) {
      received = message.number
      message.fields.indices.foreach(index => report(message.fields(index), values(index)))
      if (message.address != null) frame.moved(message.address.nn)
      if (message.reports.nonEmpty) guarded("on what the browser measured")(Property.batch(message.reports.foreach(tell)))
      if (message.event != null) fire(message, new RemoteEvent(message.event.nn, message.details))
    }
  }

  /** What the field holds, all of it. The two sides agree on what the browser said last, whatever the page made of it. */
  private def valueOf(field: RemoteMessage.Field): String | Boolean = field.value match {
    case checked: Boolean => checked
    case text: String     => text
    case edited: Edited   =>
      val before = recorder.longText(field.node)
      if (recorder.element(field.node) == null) ""
      else if (before == null || edited.start.toLong + edited.end > before.nn.length)
        throw new RemoteProtocolException(s"The field ${field.node} holds a change of a text that nobody has told.")
      else if (edited.start.toLong + edited.end + edited.text.length > longestText)
        throw new RemoteProtocolException(s"The field ${field.node} holds more than $longestText characters.", isTooLarge = true)
      else edited.of(before.nn)
  }

  /** How many characters more than before the page has to keep of what its user has entered. */
  private def growth(field: RemoteMessage.Field, value: String | Boolean): Long = value match {
    case text: String if recorder.element(field.node) != null =>
      val before = recorder.longText(field.node)
      (if (text.length < Protocol.LongText) 0L else text.length.toLong) - (if (before == null) 0 else before.nn.length)
    case _ => 0L
  }

  // What is not in the tree any more, or cannot be used, is passed over: the user acted before the browser knew.

  private def report(field: RemoteMessage.Field, value: String | Boolean): Unit = {
    val found = recorder.element(field.node)
    if (found != null && found.nn.isField && field.edits > found.nn.edits) {
      val element = found.nn
      element.edits = field.edits
      value match {
        case text: String => recorder.told(field.node, text)
        case _            => ()
      }
      if (!element.report(value)) element.repeat()
    }
  }

  private def tell(report: RemoteMessage.Report): Unit = {
    val found = recorder.watching(report.watch)
    if (found != null) {
      val watching = found.nn
      if (watching.once) recorder.unwatch(watching)
      guarded(s"on what the browser told of <${watching.nodes.head.tagName}>")(watching.report(report.values))
    }
  }

  private def guarded(where: String)(body: => Unit): Unit =
    try body
    catch { case NonFatal(error) => errors.handle(error, where) }

  // The way is the one the event found, as in a browser: an element that a handler takes out of the page keeps its number
  // until the turn ends, and hears of the event if it listens still. A control that is disabled swallows what is done to
  // it, which is asked before the first handler can change that.
  private def fire(message: RemoteMessage, event: RemoteEvent): Unit =
    if (message.path.forall(stop => { val element = recorder.element(stop.node); element == null || element.nn.isUsable }))
      pass(message, event)

  private def pass(message: RemoteMessage, event: RemoteEvent): Unit = {
    val path  = message.path
    var index = 0
    while (index < path.length && !event.isStopped) {
      val node  = path(index).node
      var rules = List.empty[EventRule]
      while (index < path.length && path(index).node == node) {
        val rule = recorder.rule(path(index).rule)
        if (rule != null) rules ::= rule.nn
        index += 1
      }
      val element = recorder.element(node)
      if (element != null) element.nn.heard(event.name, rules, message.applied).foreach(call(element.nn, event, _))
    }
  }

  private def call(element: RemoteElement, event: RemoteEvent, heard: RemoteElement.Heard): Unit = {
    val told = new RemoteUiEvent(event, element)
    // The browser has looked already; whoever sends something else is no browser.
    if (heard.rule.admits(told)) {
      if (heard.rule.prevents) event.isPrevented = true
      if (heard.rule.stops) event.isStopped = true
      guarded(s"on ${event.name}")(heard.handler(told))
    }
  }
}

private object RemoteTree {

  /** A batch that went out and that the browser has not confirmed. */
  final class Sent(val number: Int, val batch: String)
}
