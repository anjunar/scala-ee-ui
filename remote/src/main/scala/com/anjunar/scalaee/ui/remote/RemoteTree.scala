package com.anjunar.scalaee.ui.remote

import com.anjunar.scalaee.ui.browser.{AsyncRenderContext, Engine, HydrationSession, NodeParent, RenderRoot, UiEvent}
import com.anjunar.scalaee.ui.component.{AbstractComponent, HostNode, UiErrorHandler}

import scala.util.control.NonFatal

/** The place a remote page's tree goes: its handlers run, and there is no DOM (ARCHITECTURE 16.2). */
private[ui] final class RemoteRoot(recorder: Recorder, val asyncContext: Option[AsyncRenderContext])
    extends AbstractComponent
    with RenderRoot {
  private[ui] def nodeParent: NodeParent                     = recorder.container
  def isBrowser: Boolean                                     = false
  override def isLive: Boolean                               = true
  private[ui] def hydrationSession: HydrationSession | Null  = null
  override private[ui] def createHostNode(): HostNode | Null = recorder.container
}

/** What the browser told of an event: the `raw` of a handler's `UiEvent` in a remote page. */
private[ui] final class RemoteEvent(val name: String, val details: Vector[Any])

private final class RemoteUiEvent(val raw: RemoteEvent) extends UiEvent {

  /** The browser has gone on long ago. The player prevents by itself what it knows to be the page's. */
  def preventDefault(): Unit =
    if (raw.name != "submit" && raw.name != "click")
      Engine.warning(s"A remote page's handler of '${raw.name}' cannot prevent what the browser does.")

  def stopPropagation(): Unit = ()
}

/** A page's mirror and its end of the wire, without its turns: whoever holds it calls it in the page's turn, `batch` at
  * the end of each.
  *
  * @param errors
  *   takes what a handler throws, as a browser reports it: the event's other handlers still run
  */
private[ui] final class RemoteTree(
    errors: UiErrorHandler,
    anchors: Boolean = false,
    asyncContext: Option[AsyncRenderContext] = None
) {
  private val recorder = new Recorder(anchors)
  private var received = 0

  /** Where the page's component is mounted. */
  val root: RemoteRoot = new RemoteRoot(recorder, asyncContext)

  /** What the browser has not seen yet, or `null`. */
  def batch(): String | Null = recorder.batch(received)

  /** A message of the browser's: first what the user's fields hold now, then the event. One that was received before does
    * nothing; one that cannot be changes nothing and throws.
    */
  def receive(message: RemoteMessage): Unit = {
    if (message.applied > recorder.lastBatch)
      throw new RemoteProtocolException(s"The message ${message.number} names the batch ${message.applied}, the last is ${recorder.lastBatch}.")
    if (message.number > received + 1)
      throw new RemoteProtocolException(s"The message ${message.number} came after ${received}.")
    if (message.number == received + 1) {
      received = message.number
      message.fields.foreach(report)
      if (message.event != null) fire(message.node, new RemoteEvent(message.event.nn, message.details))
    }
  }

  // What is not in the tree any more, or cannot be used, is passed over: the user acted before the browser knew.

  private def report(field: RemoteMessage.Field): Unit = {
    val element = recorder.element(field.node)
    if (element != null && element.nn.isEditable && field.edits > element.nn.edits) field.value match {
      case checked: Boolean if element.nn.isCheckable =>
        element.nn.edits = field.edits
        element.nn.reported("checked", Boolean.box(checked))
      case text: String if !element.nn.isCheckable =>
        element.nn.edits = field.edits
        element.nn.reported("value", text)
      case _ => ()
    }
  }

  private def fire(id: Int, event: RemoteEvent): Unit = {
    val element = recorder.element(id)
    if (element != null && element.nn.isUsable) element.nn.handlersOf(event.name).foreach { handler =>
      try handler(new RemoteUiEvent(event))
      catch { case NonFatal(error) => errors.handle(error, s"on ${event.name}") }
    }
  }
}
