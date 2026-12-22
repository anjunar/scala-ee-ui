package com.anjunar.scalaee.ui.component

import com.anjunar.scalaee.property.{Property, Subscription}
import com.anjunar.scalaee.ui.i18n.I18nRuntime

import scala.concurrent.ExecutionContext
import scala.concurrent.duration.FiniteDuration
import scala.util.control.NonFatal

/** The UI thread of a tree (10.1): the browser's event loop, the FX application thread, Android's main looper, iOS's
  * main queue, a test's manual dispatcher. A dispatcher runs what it is given; the batch and the error handler around a
  * task are the kernel's (`UiThread`, `UiEnvironment.executionContext`), since one dispatcher may serve several trees.
  */
trait UiDispatcher:
  def isUiThread: Boolean

  /** Runs `body` now, as a turn of the UI thread: how code from outside changes a tree. A platform that has one UI thread
    * leaves the call where it is, and the guard says if that is another thread (T3). Where a tree has no thread of its
    * own, a server render on the JVM, the caller waits for its turn and has it until `body` ends (12.5). The mounting and
    * the unmounting of a root take a turn themselves.
    */
  def turn[A](body: => A): A = body

  /** On the UI thread, later. */
  def execute(task: () => Unit): Unit

  /** Once after `delay`, on the UI thread; closing the subscription cancels it. */
  def schedule(delay: FiniteDuration)(task: => Unit): Subscription

  /** Every `period`, on the UI thread, until the subscription is closed. */
  def interval(period: FiniteDuration)(task: => Unit): Subscription

  /** For the continuations of a `Future`: runs them through `execute`. */
  def executionContext: ExecutionContext

/** Failures of asynchronous callbacks (T6). */
trait UiErrorHandler:
  def handle(error: Throwable, where: String): Unit

/** What belongs to a tree and not to the process (6.6, ADR-UI09): its UI thread, its error handler, its locale and
  * catalogues, and whether structural operations and setters check the thread (T3). A component reaches it in constant
  * time (`AbstractComponent.environment`).
  */
final class UiEnvironment(
    val dispatcher: UiDispatcher,
    val errors: UiErrorHandler,
    val i18n: I18nRuntime = I18nRuntime.Identity,
    val checkThreads: Boolean = true
):
  /** Runs framework-dispatched code in a batch (9.4, ADR-UI10): native event handlers, dispatcher tasks, callbacks. */
  inline def dispatch(inline body: Unit): Unit = Property.batch(body)

  /** Runs `task` as the kernel runs every asynchronous callback: in a batch, with a failure going to this tree's error
    * handler and nowhere else (9.4, T6).
    */
  def run(where: String)(task: => Unit): Unit =
    try dispatch(task)
    catch case NonFatal(error) => errors.handle(error, where)

  /** The dispatcher's execution context for this tree: each continuation of a `Future` runs on the UI thread, in a
    * batch, and its failure reaches the error handler (T2, T6, 9.4).
    */
  val executionContext: ExecutionContext = new ExecutionContext:
    def execute(runnable: Runnable): Unit     = dispatcher.execute(() => run("Future")(runnable.run()))
    def reportFailure(cause: Throwable): Unit = errors.handle(cause, "Future")
