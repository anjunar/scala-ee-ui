package com.anjunar.scalaee.ui.rest

import com.anjunar.scalaee.property.Subscription
import com.anjunar.scalaee.rs.client.{Cancellation, CancelledException, DeferredCalls}
import com.anjunar.scalaee.ui.component.{AbstractComponent, PendingWork}
import com.anjunar.scalaee.ui.context.Context

import scala.collection.mutable
import scala.concurrent.{ExecutionContext, Future, Promise}
import scala.util.control.NonFatal
import scala.util.{Failure, Success, Try}

/** Calls that belong to a component (11.4; 2.0, 9.3; UI5, D5).
  *
  * The start function gets the call's `Cancellation`: a method of a `@RestClient` trait takes it as a parameter that is
  * not sent, `request.cancellation(c)` takes it in the fluent API, and a call that has no use for it ignores it. Since
  * 1.1 a call may name a method of a service's trait instead, through JAX-RS's `DeferredCalls`: `call(tasks)(_.read(id))`.
  * Disposing the component cancels the call; its future then fails with the client's `CancelledException` and its
  * continuation does not run. The continuation runs on the tree's UI thread, in a batch: in a later turn on Scala.js, on
  * the UI thread after the client completed on a virtual thread on the JVM (11.4). A render waits for the call until its
  * continuation has run (12.3).
  */
object Calls:

  /** `start`'s result handed to `onSuccess` on the UI thread; the returned future completes with what it returns, or
    * fails with the call's failure.
    */
  def call[T, R](start: Cancellation => Future[T])(onSuccess: T => R)(using component: AbstractComponent): Future[R] =
    run(component, new Cancellation, start, {
      case Success(value) => onSuccess(value)
      case Failure(error) => throw error
    })

  /** As `call`, with the outcome as a `Try`: for a page that shows a failure. */
  def callTry[T, R](start: Cancellation => Future[T])(onResult: Try[T] => R)(using component: AbstractComponent): Future[R] =
    run(component, new Cancellation, start, onResult)

  /** A deferred call of a service's trait (since 1.1, the stack plan's A-U6; JAX-RS 11.3): the method the lambda calls,
    * sent with the call's `Cancellation`, its result handed to `onSuccess` on the UI thread, as `call` does. One trait
    * declares the service: the server's resource class implements it, written without `Future`, and a component calls it
    * here, on every platform:
    *
    * {{{
    * val tasks = inject[DeferredCalls[TaskApi]]
    * Calls.call(tasks)(_.read(id))(task => title.set(task.title))
    * }}}
    *
    * Inline, as JAX-RS's `DeferredCalls.apply` is: the lambda is taken apart where it is written.
    */
  inline def call[C, M, R](service: DeferredCalls[C])(inline method: C => M)(using flat: DeferredCalls.Flat[M])(
      onSuccess: flat.Out => R
  )(using component: AbstractComponent): Future[R] =
    call[flat.Out, R](cancellation => service(method, cancellation)(using flat))(onSuccess)

  /** As the deferred `call`, with the outcome as a `Try`. */
  inline def callTry[C, M, R](service: DeferredCalls[C])(inline method: C => M)(using flat: DeferredCalls.Flat[M])(
      onResult: Try[flat.Out] => R
  )(using component: AbstractComponent): Future[R] =
    callTry[flat.Out, R](cancellation => service(method, cancellation)(using flat))(onResult)

  /** The calls of one component that are still running; cancelled when it is disposed (one subscription per component). */
  private final class Live:
    val calls = mutable.LinkedHashMap.empty[Cancellation, Promise[?]]
    def cancelAll(where: String): Unit =
      val running = calls.toVector
      calls.clear()
      running.foreach { (cancellation, promise) =>
        cancellation.cancel()
        promise.tryFailure(new CancelledException(s"'$where' was disposed"))
      }

  private val live = Context.create[Live]("Calls")

  private def liveOf(component: AbstractComponent): Live =
    given AbstractComponent = component
    live.local.getOrElse {
      val created = new Live
      live.provide(created)
      component.own(Subscription.onClose(created.cancelAll(component.getClass.getSimpleName)))
      created
    }

  private[rest] def run[T, R](
      component: AbstractComponent,
      cancellation: Cancellation,
      start: Cancellation => Future[T],
      onResult: Try[T] => R
  ): Future[R] =
    val calls   = liveOf(component)
    val ui      = component.environment.executionContext
    val promise = Promise[R]()
    calls.calls(cancellation) = promise
    val started = try start(cancellation) catch case NonFatal(error) => Future.failed(error)
    started.onComplete { result =>
      calls.calls.remove(cancellation)
      // Disposed or superseded: the call's outcome is no one's any more.
      if cancellation.isCancelled then promise.tryFailure(new CancelledException("the call was cancelled"))
      else if !promise.isCompleted then promise.complete(Try(onResult(result)))
    }(using ui)
    PendingWork.of(component).foreach(_.await(promise.future.transform(_ => Success(()))(using ExecutionContext.parasitic)))
    promise.future

/** Calls of which only the newest counts (2.0, 9.2; UI5, D6): starting one cancels the one before, a search the user has
  * typed past, a list loaded again. A cancelled call delivers nothing, even where its start function ignored the
  * cancellation.
  */
final class Latest(using component: AbstractComponent):
  private var current: Cancellation | Null = null

  def call[T, R](start: Cancellation => Future[T])(onSuccess: T => R): Future[R] =
    callTry(start) {
      case Success(value) => onSuccess(value)
      case Failure(error) => throw error
    }

  def callTry[T, R](start: Cancellation => Future[T])(onResult: Try[T] => R): Future[R] =
    val previous = current
    if previous != null then previous.cancel()
    val next = new Cancellation
    current = next
    Calls.run(component, next, start, onResult)

  /** A deferred call of a service's trait (since 1.1, A-U6), as `Calls.call` takes one: `latest.call(search)(_.find(q))`. */
  inline def call[C, M, R](service: DeferredCalls[C])(inline method: C => M)(using flat: DeferredCalls.Flat[M])(
      onSuccess: flat.Out => R
  ): Future[R] =
    call[flat.Out, R](cancellation => service(method, cancellation)(using flat))(onSuccess)

  inline def callTry[C, M, R](service: DeferredCalls[C])(inline method: C => M)(using flat: DeferredCalls.Flat[M])(
      onResult: Try[flat.Out] => R
  ): Future[R] =
    callTry[flat.Out, R](cancellation => service(method, cancellation)(using flat))(onResult)

  /** Cancels the newest call, if it is still running. */
  def cancel(): Unit =
    val previous = current
    if previous != null then previous.cancel()
