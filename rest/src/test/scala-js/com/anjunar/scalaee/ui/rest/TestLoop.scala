package com.anjunar.scalaee.ui.rest

import com.anjunar.scalaee.property.Subscription
import com.anjunar.scalaee.ui.component.UiDispatcher

import scala.concurrent.ExecutionContext
import scala.concurrent.duration.FiniteDuration
import scala.scalajs.concurrent.QueueExecutionContext
import scala.scalajs.js.timers

/** The event loop as the UI thread; the client completes a call in a later turn of it (11.4). */
object TestLoop:
  private val queue                 = QueueExecutionContext()
  val elsewhere: ExecutionContext   = queue

  val dispatcher: UiDispatcher = new UiDispatcher:
    def isUiThread: Boolean             = true
    def execute(task: () => Unit): Unit = queue.execute(() => task())
    def schedule(delay: FiniteDuration)(task: => Unit): Subscription =
      val handle = timers.setTimeout(delay)(task)
      Subscription.onClose(timers.clearTimeout(handle))
    def interval(period: FiniteDuration)(task: => Unit): Subscription =
      val handle = timers.setInterval(period)(task)
      Subscription.onClose(timers.clearInterval(handle))
    def executionContext: ExecutionContext = queue
