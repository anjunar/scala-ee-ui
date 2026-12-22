package com.anjunar.scalaee.ui.html

import com.anjunar.scalaee.property.Subscription
import com.anjunar.scalaee.ui.browser.{EventDetails, UiEvent}
import org.scalajs.dom

trait EventDsl {

  def onHandler(eventName: String)(handler: UiEvent => Unit): Unit

  def onClickHandler(handler: UiEvent => Unit): Unit

  def onDoubleClickHandler(handler: UiEvent => Unit): Unit

  def onWindowKeyDownHandler(handler: dom.KeyboardEvent => Unit): Unit

  /** Like [[onHandler]], but hands the subscription back to the caller instead of tying its lifecycle to this
    * component. Use this when a listener on this component's host must be released together with a *different*
    * component (e.g. the component that created it).
    */
  def onDisposable(eventName: String)(handler: UiEvent => Unit): Subscription

  /** Like [[onHandler]], for a handler in place of what the browser does itself: its default is prevented. */
  def onInstead(eventName: String)(handler: UiEvent => Unit): Unit =
    onHandler(eventName) { event =>
      event.preventDefault()
      handler(event)
    }

  /** Like [[onInstead]], for a press of one of these keys. */
  def onKeys(keys: Seq[String])(handler: UiEvent => Unit): Unit =
    onHandler("keydown") { event =>
      if (EventDetails.isOneOf(keys, event.details)) {
        event.preventDefault()
        handler(event)
      }
    }

}

object EventDsl {

  def on(eventName: String)(handler: UiEvent => Unit)(using componentDsl: EventDsl): Unit =
    componentDsl.onHandler(eventName)(handler)

  /** `on` with the browser's own action prevented: a context menu of the application's own, a drop, a key.
    *
    * A handler that calls `event.preventDefault()` does the same in the browser. Declared here, it is prevented for a
    * page that lives on a server as well, whose handler runs when the browser has long acted (16.4).
    */
  def on(eventName: String, preventDefault: Boolean)(handler: UiEvent => Unit)(using componentDsl: EventDsl): Unit =
    if (preventDefault) componentDsl.onInstead(eventName)(handler)
    else componentDsl.onHandler(eventName)(handler)

  /** Handles a press of `key`, or of one of `others`, in place of the browser; any other key is the browser's:
    *
    * {{{
    * textArea("message") { onKey("Enter") { _ => send() } }   // Shift+Enter still begins a new line
    * onKey("Ctrl+s", "Meta+s") { _ => save() }
    * }}}
    *
    * The names are those of `KeyboardEvent.key` with what is held before them (`EventDetails.chord`). A page that lives on
    * a server hears of these keys only (16.4).
    */
  def onKey(key: String, others: String*)(handler: UiEvent => Unit)(using componentDsl: EventDsl): Unit =
    componentDsl.onKeys(key +: others)(handler)

  def onClick(handler: UiEvent => Unit)(using componentDsl: EventDsl): Unit =
    componentDsl.onClickHandler(handler)

  def onDoubleClick(handler: UiEvent => Unit)(using componentDsl: EventDsl): Unit =
    componentDsl.onDoubleClickHandler(handler)

  def onWindowKeyDown(handler: dom.KeyboardEvent => Unit)(using componentDsl: EventDsl): Unit =
    componentDsl.onWindowKeyDownHandler(handler)

}
