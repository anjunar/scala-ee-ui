package com.anjunar.scalaee.ui.javafx.fx

import com.anjunar.scalaee.property.Subscription
import com.anjunar.scalaee.ui.component.{UiDispatcher, UiEnvironment, UiErrorHandler}
import com.anjunar.scalaee.ui.i18n.I18nRuntime
import javafx.animation.{Animation, KeyFrame, PauseTransition, Timeline}
import javafx.application.Platform
import javafx.util.Duration as JfxDuration

import scala.concurrent.ExecutionContext
import scala.concurrent.duration.FiniteDuration

/** The FX application thread as a tree's UI thread (10.1, 13.1): scala-jfx's `FxUiScheduler`. The batch and the error
  * handler around a task are the kernel's (`UiThread`, `UiEnvironment.run`), so this only runs what it is given.
  * Timers end in `Platform.runLater`, so that their tasks never run inside an animation pulse (calling
  * `Dialog.showAndWait` inside a pulse throws `IllegalStateException`).
  */
object FxDispatcher extends UiDispatcher {

  override def isUiThread: Boolean = Platform.isFxApplicationThread()

  override def execute(task: () => Unit): Unit = Platform.runLater(() => task())

  override def schedule(delay: FiniteDuration)(task: => Unit): Subscription = {
    @volatile var cancelled                          = false
    @volatile var transition: PauseTransition | Null = null

    def startOnFx(): Unit =
      if (!cancelled) {
        val millis = math.max(0.0, delay.toNanos / 1_000_000.0)
        val pause  = new PauseTransition(JfxDuration.millis(millis))
        pause.setOnFinished { _ =>
          if (!cancelled) Platform.runLater(() => if (!cancelled) task)
        }
        transition = pause
        if (!cancelled) pause.play() else pause.stop()
      }

    if (isUiThread) startOnFx() else Platform.runLater(() => startOnFx())

    Subscription.onClose {
      cancelled = true
      val current = transition
      if (current != null) {
        if (isUiThread) current.stop() else Platform.runLater(() => current.stop())
      }
    }
  }

  override def interval(period: FiniteDuration)(task: => Unit): Subscription = {
    require(period.toNanos > 0L, "Interval period must be positive.")
    @volatile var cancelled                 = false
    @volatile var timeline: Timeline | Null = null

    def startOnFx(): Unit =
      if (!cancelled) {
        val millis = math.max(1.0, period.toNanos / 1_000_000.0)
        val frame  = new KeyFrame(
          JfxDuration.millis(millis),
          _ => if (!cancelled) Platform.runLater(() => if (!cancelled) task)
        )
        val tl = new Timeline(frame)
        tl.setCycleCount(Animation.INDEFINITE)
        timeline = tl
        if (!cancelled) tl.play() else tl.stop()
      }

    if (isUiThread) startOnFx() else Platform.runLater(() => startOnFx())

    Subscription.onClose {
      cancelled = true
      val current = timeline
      if (current != null) {
        if (isUiThread) current.stop() else Platform.runLater(() => current.stop())
      }
    }
  }

  override val executionContext: ExecutionContext = new ExecutionContext {
    override def execute(runnable: Runnable): Unit     = Platform.runLater(runnable)
    override def reportFailure(cause: Throwable): Unit = FxEnvironment.defaultErrors.handle(cause, "FxDispatcher")
  }
}

/** A JavaFX tree's environment (6.6): the FX dispatcher, scala-jfx's default error handler, the catalogues. */
object FxEnvironment {

  private val logger = System.getLogger("com.anjunar.scalaee.ui.javafx")

  /** scala-jfx's `UiErrorHandler.Default`: logs the failure and hands it to the thread's uncaught-exception handler. */
  val defaultErrors: UiErrorHandler = new UiErrorHandler {
    override def handle(error: Throwable, where: String): Unit = {
      logger.log(System.Logger.Level.ERROR, s"Unhandled asynchronous UI error in $where", error)
      val thread  = Thread.currentThread()
      val handler = Option(thread.getUncaughtExceptionHandler).orElse(Option(Thread.getDefaultUncaughtExceptionHandler))
      handler.foreach(_.uncaughtException(thread, error))
    }
  }

  def apply(
      i18n: I18nRuntime = I18nRuntime.Identity,
      errors: UiErrorHandler = defaultErrors,
      checkThreads: Boolean = true
  ): UiEnvironment =
    new UiEnvironment(FxDispatcher, errors, i18n, checkThreads)
}
