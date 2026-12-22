package com.anjunar.scalaee.ui.browser

import com.anjunar.scalaee.property.Subscription
import com.anjunar.scalaee.ui.component.AbstractComponent

import scala.concurrent.duration.*

/** Tells a listener some of a run of events only, as its rule says ([[EventRule.debounce]], [[EventRule.throttle]]), in a
  * page that runs where its events happen. For one that runs on a server the browser does it (ARCHITECTURE 16.4).
  */
private[ui] final class PacedListener(owner: AbstractComponent, eventName: String, tell: UiEvent => Unit) {
  private var waiting: UiEvent | Null    = null
  private var timer: Subscription | Null = null

  def take(rule: EventRule, event: UiEvent): Unit =
    if (!rule.isPaced) {
      // The rule was another one before: what still waits comes first.
      release()
      tell(event)
    } else if (rule.isDebounced) {
      waiting = new TakenEvent(event)
      start(rule)
    } else if (timer == null) {
      start(rule)
      tell(event)
    } else waiting = new TakenEvent(event)

  private def start(rule: EventRule): Unit = {
    stop()
    timer = owner.environment.dispatcher.schedule(rule.pace.millis) {
      timer = null
      if (waiting != null && !owner.isDisposed) {
        if (rule.isThrottled) start(rule)
        owner.environment.run(s"on $eventName")(release())
      }
    }
  }

  private def stop(): Unit = {
    if (timer != null) timer.nn.close()
    timer = null
  }

  private def release(): Unit = if (waiting != null) {
    val event = waiting.nn
    waiting = null
    tell(event)
  }

  def close(): Unit = {
    waiting = null
    stop()
  }
}

/** What an event said when it happened: afterwards the browser takes its listening element from it, and the field holds
  * something else.
  */
private final class TakenEvent(event: UiEvent) extends UiEvent {
  val raw: Any                                                 = event.raw
  override val key: String                                     = event.key
  override val shift: Boolean                                  = event.shift
  override val ctrl: Boolean                                   = event.ctrl
  override val alt: Boolean                                    = event.alt
  override val meta: Boolean                                   = event.meta
  override val button: Int                                     = event.button
  override val x: Double                                       = event.x
  override val y: Double                                       = event.y
  override val checked: Boolean                                = event.checked
  override val isPrevented: Boolean                            = event.isPrevented
  def preventDefault(): Unit                                   = event.preventDefault()
  def stopPropagation(): Unit                                  = event.stopPropagation()

  // An island may take long to write down what it holds: it does so once somebody asks, and says what it holds then.
  private val island            = NativeEvent.island(event.raw)
  private val taken             = if (island == null) event.value else ""
  override def value: String    = if (island == null) taken else NativeEvent.text(island, "value")
  override val detail: String   = event.detail
}
