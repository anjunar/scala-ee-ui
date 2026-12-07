package com.anjunar.scalaee.ui.component

import com.anjunar.scalaee.property.Subscription

import scala.concurrent.duration.FiniteDuration

/** The thread rules for code in a tree (10.1). scala-jfx's `UiThread`, with the dispatcher, the error handler and the
  * batch taken from the root's environment (6.6) instead of lexical givens.
  */
object UiThread:

  def isUiThread(using owner: AbstractComponent): Boolean = owner.environment.dispatcher.isUiThread

  /** T3 for a backend's setters: throws off the UI thread when the tree's guard is on. Structural operations check it
    * themselves.
    */
  def check(operation: String)(using owner: AbstractComponent): Unit = Runtime.checkThread(owner, operation)

  /** Runs `task` later on the UI thread, in a batch; a failure reaches the root's error handler (T2, T6). Nothing runs
    * once `owner` is released.
    */
  def runLater(task: => Unit)(using owner: AbstractComponent): Unit =
    owner.checkAlive("UiThread.runLater")
    val environment = owner.environment
    environment.dispatcher.execute(() => if !owner.isDisposed then environment.run("UiThread.runLater")(task))

  /** A timer that belongs to `owner` and stops with it (T5, M1). */
  def schedule(delay: FiniteDuration)(task: => Unit)(using owner: AbstractComponent): Subscription =
    owner.checkAlive("UiThread.schedule")
    val environment = owner.environment
    owner.own(environment.dispatcher.schedule(delay) {
      if !owner.isDisposed then environment.run("UiThread.schedule")(task)
    })

  /** A repeating timer that belongs to `owner` and stops with it (T5, M1). */
  def interval(period: FiniteDuration)(task: => Unit)(using owner: AbstractComponent): Subscription =
    owner.checkAlive("UiThread.interval")
    val environment = owner.environment
    owner.own(environment.dispatcher.interval(period) {
      if !owner.isDisposed then environment.run("UiThread.interval")(task)
    })
