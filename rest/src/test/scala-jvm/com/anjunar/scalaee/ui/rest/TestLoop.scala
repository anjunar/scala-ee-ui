package com.anjunar.scalaee.ui.rest

import com.anjunar.scalaee.property.Subscription
import com.anjunar.scalaee.ui.component.UiDispatcher

import java.util.concurrent.{Executors, TimeUnit}
import scala.concurrent.ExecutionContext
import scala.concurrent.duration.FiniteDuration

/** A UI thread of its own: the client completes a call elsewhere, on the JVM on another thread (11.4). */
object TestLoop:
  @volatile private var ui: Thread = null
  private val executor = Executors.newSingleThreadScheduledExecutor { r =>
    val t = new Thread(r, "ui"); t.setDaemon(true); ui = t; t
  }
  /** Where the fake server answers: not the UI thread. */
  val elsewhere: ExecutionContext = ExecutionContext.global

  val dispatcher: UiDispatcher = new UiDispatcher:
    def isUiThread: Boolean             = Thread.currentThread() eq ui
    def execute(task: () => Unit): Unit = executor.execute(() => task())
    def schedule(delay: FiniteDuration)(task: => Unit): Subscription =
      val f = executor.schedule((() => task): Runnable, delay.toNanos, TimeUnit.NANOSECONDS)
      Subscription.onClose { val _ = f.cancel(false) }
    def interval(period: FiniteDuration)(task: => Unit): Subscription =
      val f = executor.scheduleAtFixedRate((() => task): Runnable, period.toNanos, period.toNanos, TimeUnit.NANOSECONDS)
      Subscription.onClose { val _ = f.cancel(false) }
    val executionContext: ExecutionContext = ExecutionContext.fromExecutor(executor)
