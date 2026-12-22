package com.anjunar.scalaee.ui.html

import com.anjunar.scalaee.property.{ReadOnlyProperty, Subscription}
import com.anjunar.scalaee.ui.browser.{ElementSize, EventRule, UiEvent}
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

  /** [[onHandler]] under a rule, or under one that changes with the page's state. */
  def onHandler(eventName: String, rule: EventRule | ReadOnlyProperty[EventRule])(handler: UiEvent => Unit): Unit =
    onHandler(eventName)(event => if (EventRule.now(rule).admits(event)) handler(event))

  /** [[onDisposable]] under a rule. */
  def onDisposable(eventName: String, rule: EventRule | ReadOnlyProperty[EventRule])(handler: UiEvent => Unit): Subscription =
    onDisposable(eventName)(event => if (EventRule.now(rule).admits(event)) handler(event))

  /** Listens at the window, as long as this component lives. */
  def onWindowHandler(eventName: String, rule: EventRule | ReadOnlyProperty[EventRule])(handler: UiEvent => Unit): Unit = ()

  /** Hears how large this component's element is, as long as the component lives. */
  def onSizeHandler(handler: ElementSize => Unit): Unit = ()

  /** Hears whether this component's element is in sight, as long as the component lives. */
  def onVisibleHandler(handler: Boolean => Unit): Unit = ()

}

object EventDsl {

  def on(eventName: String)(handler: UiEvent => Unit)(using componentDsl: EventDsl): Unit =
    componentDsl.onHandler(eventName)(handler)

  /** Listens to what the rule lets through; the browser does what it says as the event happens (ARCHITECTURE 16.3).
    *
    * A property makes the rule follow the page's state, as a list that takes `Escape` only while it is open. The handler
    * of a page on a server looks at that state once more: the browser may have acted on the rule before.
    */
  def on(eventName: String, rule: EventRule | ReadOnlyProperty[EventRule])(handler: UiEvent => Unit)(using
      componentDsl: EventDsl
  ): Unit =
    componentDsl.onHandler(eventName, rule)(handler)

  /** Tells the browser what to do with an event that no handler needs: `declare("submit", EventRule.prevent)`. */
  def declare(eventName: String, rule: EventRule)(using componentDsl: EventDsl): Unit =
    componentDsl.onHandler(eventName, rule.silent)(_ => ())

  /** Listens at the window, as long as this component lives. */
  def onWindow(eventName: String, rule: EventRule | ReadOnlyProperty[EventRule])(handler: UiEvent => Unit)(using
      componentDsl: EventDsl
  ): Unit =
    componentDsl.onWindowHandler(eventName, rule)(handler)

  /** Hears how large the browser shows the element, soon after it is there and then whenever that changes. In a page that
    * runs on a server too (ARCHITECTURE 16.7).
    */
  def onSize(handler: ElementSize => Unit)(using componentDsl: EventDsl): Unit =
    componentDsl.onSizeHandler(handler)

  /** Hears whether any of the element is in sight, soon after it is there and then whenever that changes. */
  def onVisible(handler: Boolean => Unit)(using componentDsl: EventDsl): Unit =
    componentDsl.onVisibleHandler(handler)

  def onClick(handler: UiEvent => Unit)(using componentDsl: EventDsl): Unit =
    componentDsl.onClickHandler(handler)

  def onDoubleClick(handler: UiEvent => Unit)(using componentDsl: EventDsl): Unit =
    componentDsl.onDoubleClickHandler(handler)

  /** With the browser's own event, and in a browser only; [[onWindow]] works everywhere. */
  def onWindowKeyDown(handler: dom.KeyboardEvent => Unit)(using componentDsl: EventDsl): Unit =
    componentDsl.onWindowKeyDownHandler(handler)

}
