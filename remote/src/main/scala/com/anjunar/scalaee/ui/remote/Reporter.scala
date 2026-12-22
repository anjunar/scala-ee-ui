package com.anjunar.scalaee.ui.remote

import com.anjunar.scalaee.ui.browser.{DomHostElement, UiEvent}
import org.scalajs.dom

import scala.scalajs.js

/** The browser's end of the wire without what carries it (ARCHITECTURE 16.3): shows the page's batches in `container`,
  * and makes the messages that `send` takes to the server.
  *
  * An event becomes one message, with its whole way through the page ([[Protocol]]). The browser goes that way listener by
  * listener and does not say when it is done, so that the message goes out right after it, with the next event at the
  * latest, or when `flush` asks for it.
  */
private[ui] final class Reporter(container: dom.Element, send: String => Unit) {
  private var sent                                  = 0
  private var current: dom.Event | Null             = null
  private var event: js.Array[js.Any]               = js.Array()
  private val flushing: js.Function0[Any]           = () => flush()

  val player: Player = new Player(new DomHostElement(container), happened)

  // An event does not know what the user typed after it, so it goes before the player counts the edit.
  private val beforeEdit: js.Function1[dom.Event, Unit] = _ => flush()
  container.addEventListener("input", beforeEdit, useCapture = true)
  container.addEventListener("change", beforeEdit, useCapture = true)

  container.addEventListener("reset", (event: dom.Event) => {
    // The browser resets the fields after the event, if nobody prevents it.
    val _ = dom.window.setTimeout(() => if (!event.defaultPrevented) player.resetForm(event.target), 0)
  })

  /** Shows a batch, and returns the number of the message it answers. What the user has done before comes before it. */
  def receive(batch: String): Int = {
    flush()
    player.play(batch)
  }

  /** Sends the event that is on its way, if there is one. */
  def flush(): Unit = if (current != null) {
    val told = event
    current = null
    post(told)
  }

  /** Sends what the user's fields hold, if the server does not know it yet, without an event. */
  def flushFields(): Unit = {
    flush()
    if (player.hasEdits) post(js.Array(player.applied))
  }

  private def happened(id: Int, rule: Int, name: String, received: UiEvent): Unit = {
    val raw = received.raw.asInstanceOf[dom.Event]
    if (raw ne current) {
      flush()
      current = raw
      event = js.Array(player.applied, name, details(received))
      val _ = dom.window.setTimeout(flushing, 0)
    }
    val _ = event.push(id, rule)
  }

  /** What the event says of itself; its kind is what it has, not how it is called. */
  private def details(event: UiEvent): js.Array[js.Any] =
    if (event.key.nonEmpty) js.Array(event.key, modifiers(event))
    else if (event.button >= 0) js.Array(event.button, modifiers(event), event.x, event.y)
    else js.Array()

  private def modifiers(event: UiEvent): Int =
    (if (event.shift) Protocol.Shift else 0) + (if (event.ctrl) Protocol.Ctrl else 0) +
      (if (event.alt) Protocol.Alt else 0) + (if (event.meta) Protocol.Meta else 0)

  /** `[applied, event...]`, with its number and the fields. */
  private def post(told: js.Array[js.Any]): Unit = {
    val fields = js.Array[js.Any]()
    player.takeEdits { (id, edits, value) =>
      val _ = fields.push(id, edits, value.asInstanceOf[js.Any])
    }
    sent += 1
    val message = js.Array[js.Any](sent, told(0), fields)
    var index   = 1
    while (index < told.length) { message.push(told(index)); index += 1 }
    send(js.JSON.stringify(message))
  }
}
