package com.anjunar.scalaee.ui.browser

import com.anjunar.scalaee.property.Subscription
import com.anjunar.scalaee.ui.component.{AbstractComponent, Runtime, UiDispatcher, UiEnvironment, UiErrorHandler}
import com.anjunar.scalaee.ui.i18n.I18nRuntime
import org.scalajs.dom

import scala.concurrent.duration.FiniteDuration
import scala.concurrent.{ExecutionContext, Future}
import scala.scalajs.LinkingInfo
import scala.scalajs.concurrent.QueueExecutionContext
import scala.scalajs.js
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

/** Failures of asynchronous callbacks go to the console, as an uncaught error in a listener does. */
object ConsoleErrorHandler extends UiErrorHandler {
  def handle(error: Throwable, where: String): Unit =
    dom.console.error(s"[$where] $error")
}

/** Mounting a tree in a browser or on Node.js (12.1): a client render into an element, the hydration of server markup,
  * and the boot of a document that falls back to a client render when its hydration fails.
  */
object UiBrowser {

  /** The environment of a tree on the event loop. */
  def environment(i18n: I18nRuntime = I18nRuntime.Identity): UiEnvironment =
    new UiEnvironment(EventLoopDispatcher, ConsoleErrorHandler, i18n)

  /** Renders `component` into `container` on the client (1.x `Runtime.mount(component, DomCursor.root(container))`). */
  def render[A <: AbstractComponent](
      container: dom.Element,
      environment: UiEnvironment = UiBrowser.environment(),
      asyncContext: Option[AsyncRenderContext] = None
  )(component: A): A =
    Runtime.mountRoot(component, new DomRoot(container, asyncContext), environment)

  /** A hydration in progress: its root component, the host that holds its session, and its futures. */
  final class Hydration[A <: AbstractComponent] private[UiBrowser] (
      val component: A,
      val root: HydratingRoot,
      val asyncContext: AsyncRenderContext
  ) {

    /** Waits for the render's futures, then completes the hydration. */
    def complete()(using ExecutionContext): Future[Unit] =
      asyncContext.drain().map(_ => root.completeHydration())

    /** Gives the attempt up: no future completes it any more, and the tree is unmounted. */
    def abandon(): Unit = {
      asyncContext.cancel()
      Runtime.unmount(component)
    }
  }

  /** Hydrates what a server rendered into `target`, a document or an element (1.x `HydratingCursor.root`). The
    * hydration is complete when `complete()` has drained the render's futures and every server node was claimed.
    */
  def hydrate[A <: AbstractComponent](
      target: dom.Node,
      environment: UiEnvironment = UiBrowser.environment()
  )(component: A)(using ExecutionContext): Hydration[A] = {
    val async   = new AsyncRenderContext()
    val root    = new HydratingRoot(target, Some(async))
    val mounted =
      try Runtime.mountRoot(component, root, environment)
      catch {
        case error: Throwable =>
          async.cancel()
          throw error
      }
    new Hydration(mounted, root, async)
  }

  /** Boots a page the server rendered (12.1, 1.x demo `Main.boot`): hydrates `document` with `component` and completes
    * the hydration once its futures have completed. When that fails, the attempt is unmounted, and outside development
    * builds `fallback` renders the page on the client.
    */
  def boot(
      document: dom.Document,
      environment: UiEnvironment = UiBrowser.environment()
  )(component: => AbstractComponent)(fallback: => Future[Unit])(using ExecutionContext): Future[Unit] = {
    var attempt = Option.empty[Hydration[AbstractComponent]]
    val hydration =
      try {
        val started = hydrate(document, environment)(component)
        attempt = Some(started)
        started.complete()
      } catch {
        case error: Throwable => Future.failed(error)
      }

    hydration.recoverWith { case error =>
      // A failed attempt may have installed listeners and async continuations before the mismatch became visible.
      // Close that tree in every build mode before deciding whether to rethrow or recover.
      attempt.foreach(_.abandon())
      if (LinkingInfo.developmentMode) Future.failed(error)
      else {
        dom.console.warn(s"Hydration failed; falling back to client rendering: ${error.getMessage}")
        fallback
      }
    }
  }

  /** Whether code runs where a `window` exists. */
  def hasWindow: Boolean = js.typeOf(js.Dynamic.global.selectDynamic("window")) != "undefined"
}
