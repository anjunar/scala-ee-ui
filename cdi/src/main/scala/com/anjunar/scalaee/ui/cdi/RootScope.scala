package com.anjunar.scalaee.ui.cdi

import com.anjunar.scalaee.cdi.context.{Contexts, RequestContextController}
import com.anjunar.scalaee.cdi.inject.Instance
import com.anjunar.scalaee.property.Subscription
import com.anjunar.scalaee.ui.component.{UiDispatcher, UiEnvironment}

import scala.concurrent.ExecutionContext
import scala.concurrent.duration.FiniteDuration

/** The container scope of a root (11.2; 2.0, 10.3; UI5, D2): the request context its beans see.
  *
  * A browser's page is one request, and so is a desktop application's UI thread: [[RootScope.page]]. A server renders
  * several requests interleaved in one process, each a scope of its own: [[RenderScopes.begin]].
  */
sealed trait RootScope:

  /** Runs `body` in this scope's request. */
  def run[T](body: => T): T

  /** Runs each task of `underlying` in this scope's request. */
  def executionContext(underlying: ExecutionContext): ExecutionContext

  /** Runs each task of `underlying` in this scope's request: what the tree of a render is given (12.3). */
  def dispatcher(underlying: UiDispatcher): UiDispatcher

  /** `base` with its dispatcher in this scope. */
  final def environment(base: UiEnvironment): UiEnvironment =
    new UiEnvironment(dispatcher(base.dispatcher), base.errors, base.i18n, base.checkThreads)

  /** Ends the request: its request-scoped beans are destroyed. Idempotent. */
  def close(): Unit

object RootScope:

  /** The request of a page: activated in the current turn, on the current thread, and left bound there, so that an event
    * handler of the page sees it as a dispatched task does. Where a request is already active, the page joins it.
    */
  def page(container: Instance[Any]): RootScope =
    val controller = container.select[RequestContextController].handle
    val activated  = controller.get.activate()
    new PageScope(controller, activated)

  /** The end of a request that `controller` began. The container holds a controller until it is destroyed, and a server
    * begins one for each page.
    */
  private[cdi] def end(controller: Instance.Handle[RequestContextController]): Unit =
    try controller.get.deactivate()
    finally controller.destroy()

  private final class PageScope(controller: Instance.Handle[RequestContextController], activated: Boolean) extends RootScope:
    private var closed                                                  = false
    def run[T](body: => T): T                                           = body
    def executionContext(underlying: ExecutionContext): ExecutionContext = underlying
    def dispatcher(underlying: UiDispatcher): UiDispatcher              = underlying
    def close(): Unit =
      if !closed then
        closed = true
        if activated then end(controller) else controller.destroy()

/** The scopes of server renders (12.3; UI5, D2). Made where no request is active, at start-up: it captures that empty
  * state, and each render's first turn runs inside it, so that a render never joins the request of the turn that started
  * it (F18). CDI 1.1's `Contexts.unbound` gives that state wherever it is called; on CDI 1.1 the condition goes (11.2).
  */
final class RenderScopes(container: Instance[Any]):
  private val empty: Contexts.Snapshot = Contexts.snapshot()

  /** A render's scope: a request context activated inside the empty state and captured with it. */
  def begin(): RootScope =
    empty.run {
      val controller = container.select[RequestContextController].handle
      if !controller.get.activate() then
        controller.destroy()
        throw new IllegalStateException(
          "A request context was active where RenderScopes was made; make it where no request is active (12.3, F18)."
        )
      new RenderScope(controller, Contexts.snapshot())
    }

/** A render's request: every task it is given runs inside the snapshot its first turn captured (2.0, 10.3; E-UI8). */
private final class RenderScope(controller: Instance.Handle[RequestContextController], snapshot: Contexts.Snapshot) extends RootScope:
  private var closed = false

  def run[T](body: => T): T = snapshot.run(body)

  def executionContext(underlying: ExecutionContext): ExecutionContext = new ExecutionContext:
    def execute(runnable: Runnable): Unit     = underlying.execute(() => snapshot.run(runnable.run()))
    def reportFailure(cause: Throwable): Unit = underlying.reportFailure(cause)

  def dispatcher(underlying: UiDispatcher): UiDispatcher = new UiDispatcher:
    private val ec                                     = RenderScope.this.executionContext(underlying.executionContext)
    def isUiThread: Boolean                            = underlying.isUiThread
    override def turn[A](body: => A): A                = underlying.turn(snapshot.run(body))
    def execute(task: () => Unit): Unit                = underlying.execute(() => snapshot.run(task()))
    def schedule(delay: FiniteDuration)(task: => Unit): Subscription = underlying.schedule(delay)(snapshot.run(task))
    def interval(period: FiniteDuration)(task: => Unit): Subscription = underlying.interval(period)(snapshot.run(task))
    def executionContext: ExecutionContext             = ec

  def close(): Unit =
    if !closed then
      closed = true
      snapshot.run(RootScope.end(controller))
