package com.anjunar.scalaee.ui.ssr

import com.anjunar.scalaee.property.Subscription
import com.anjunar.scalaee.ui.component.{UiDispatcher, UiEnvironment}

import scala.concurrent.ExecutionContext
import scala.concurrent.duration.FiniteDuration
import scala.scalajs.js

/** Node.js's async context of the turn a server render starts in (12.3, 12.6; the Anjunar stack plan's A-U2).
  *
  * A host may keep a page's request in an `AsyncLocalStorage` and read it when the page calls a service: the Anjunar
  * stack's SSR host sets each call's cookie, language and tenant headers that way. A JavaScript promise continues in the
  * async context of the code that registered it, but a Scala future runs its callbacks through its execution context at
  * the moment it completes, so they start in the context of whoever completed it. A value that several renders wait for
  * (settings loaded once, a catalogue) therefore carries the first render's context into every other render that waited:
  * measured in Javet, seven of eight pages called the service with the first page's cookie (E-UI17). Run through
  * [[AsyncContext.within]], every task of a render enters the context its first turn had.
  */
private[ssr] object AsyncContext {

  /** Runs a function in the captured context: what `AsyncLocalStorage.snapshot()` returns. */
  type Enter = js.Function1[js.Function0[Any], Any]

  /** The current async context, where the engine offers `AsyncLocalStorage.snapshot()` through
    * `process.getBuiltinModule` (Node.js 22.3 and 20.16 on); `None` in a browser and on older engines.
    */
  def capture(): Option[Enter] =
    if (js.typeOf(js.Dynamic.global.process) == "undefined") None
    else {
      val process = js.Dynamic.global.process
      if (js.typeOf(process.getBuiltinModule) != "function") None
      else {
        val hooks = process.getBuiltinModule("node:async_hooks")
        if (js.isUndefined(hooks) || hooks == null) None
        else {
          val storage = hooks.AsyncLocalStorage
          if (js.isUndefined(storage) || js.typeOf(storage.snapshot) != "function") None
          else Some(storage.snapshot().asInstanceOf[Enter])
        }
      }
    }

  /** `environment` with every task of its dispatcher run in the async context of the current turn; `environment` itself
    * where there is no such context to keep.
    */
  def within(environment: UiEnvironment): UiEnvironment =
    capture().fold(environment) { enter =>
      new UiEnvironment(
        new InAsyncContext(environment.dispatcher, enter),
        environment.errors,
        environment.i18n,
        environment.checkThreads
      )
    }
}

/** `underlying` with each task, timer and continuation run inside `enter`. */
private[ssr] final class InAsyncContext(underlying: UiDispatcher, enter: AsyncContext.Enter) extends UiDispatcher {
  private def entered(task: => Unit): Unit = { val _ = enter(() => task) }

  private val inContext: ExecutionContext = new ExecutionContext {
    def execute(runnable: Runnable): Unit     = underlying.executionContext.execute(() => entered(runnable.run()))
    def reportFailure(cause: Throwable): Unit = underlying.executionContext.reportFailure(cause)
  }

  def isUiThread: Boolean                                              = underlying.isUiThread
  override def turn[A](body: => A): A                                  = underlying.turn(body)
  def execute(task: () => Unit): Unit                                  = underlying.execute(() => entered(task()))
  def schedule(delay: FiniteDuration)(task: => Unit): Subscription    = underlying.schedule(delay)(entered(task))
  def interval(period: FiniteDuration)(task: => Unit): Subscription   = underlying.interval(period)(entered(task))
  def executionContext: ExecutionContext                               = inContext
}
