package com.anjunar.scalaee.ui.browser

import com.anjunar.scalaee.property.Subscription
import com.anjunar.scalaee.ui.component.UiDispatcher

import scala.concurrent.ExecutionContext
import scala.concurrent.duration.FiniteDuration
import scala.scalajs.concurrent.QueueExecutionContext
import scala.scalajs.js.timers

/** The UI thread of a JavaScript engine (10.1): the event loop of a browser or of Node.js. There is one thread, so every
  * caller is on it; tasks and the continuations of futures run as promise jobs, timers through the engine's timers.
  */
object EventLoopDispatcher extends UiDispatcher {
  private val queue: ExecutionContext = QueueExecutionContext()

  def isUiThread: Boolean = true

  def execute(task: () => Unit): Unit = queue.execute(() => task())

  def schedule(delay: FiniteDuration)(task: => Unit): Subscription = {
    val handle = timers.setTimeout(delay)(task)
    Subscription.onClose(timers.clearTimeout(handle))
  }

  def interval(period: FiniteDuration)(task: => Unit): Subscription = {
    val handle = timers.setInterval(period)(task)
    Subscription.onClose(timers.clearInterval(handle))
  }

  def executionContext: ExecutionContext = queue
}
