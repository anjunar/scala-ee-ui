package com.anjunar.scalaee.ui.javafx.testsupport

import java.lang.ref.WeakReference
import java.util.concurrent.{CompletableFuture, ConcurrentLinkedQueue, ExecutionException, TimeUnit, TimeoutException}
import java.util.concurrent.atomic.AtomicBoolean
import javafx.application.Platform
import javafx.scene.Parent
import org.scalatest.Assertions.fail

object FxTestRuntime {

  private val startupRequested = new AtomicBoolean(false)
  private val ready            = new CompletableFuture[Unit]()
  private val uncaught         = new ConcurrentLinkedQueue[Throwable]()

  private def initializeOnFxThread(): Unit = {
    if (!ready.isDone) {
      try {
        Platform.setImplicitExit(false)
        Thread.currentThread().setUncaughtExceptionHandler((_, error) => uncaught.add(error))
        ready.complete(())
      } catch {
        case error: Throwable => ready.completeExceptionally(error)
      }
    }
  }

  def ensureStarted(): Unit = {
    if (Platform.isFxApplicationThread()) {
      startupRequested.set(true)
      initializeOnFxThread()
    } else if (startupRequested.compareAndSet(false, true)) {
      try {
        Platform.startup(() => initializeOnFxThread())
      } catch {
        case alreadyStarted: IllegalStateException =>
          try Platform.runLater(() => initializeOnFxThread())
          catch {
            case error: Throwable =>
              if (error ne alreadyStarted) error.addSuppressed(alreadyStarted)
              ready.completeExceptionally(error)
          }
        case error: Throwable => ready.completeExceptionally(error)
      }
    }
    await(ready, 15L, "JavaFX Platform.startup")
  }

  def runOnFxAndWait[A](timeoutSeconds: Long = 15L)(body: => A): A = {
    ensureStarted()
    if (Platform.isFxApplicationThread()) body
    else {
      val completion = new CompletableFuture[A]()
      Platform.runLater { () =>
        val result =
          try Right(body)
          catch { case error: Throwable => Left(error) }

        Platform.runLater { () =>
          // Report all errors up to this checkpoint. The handler also records work between calls.
          val failure = Iterator
            .continually(uncaught.poll())
            .takeWhile(_ != null)
            .foldLeft(result.left.toOption) {
              case (Some(primary), error) =>
                if (primary ne error) primary.addSuppressed(error)
                Some(primary)
              case (None, error) => Some(error)
            }
          failure match {
            case Some(error) => completion.completeExceptionally(error)
            case None        => completion.complete(result.toOption.get)
          }
        }
      }
      await(completion, timeoutSeconds, "FX thread execution")
    }
  }

  private def await[A](future: CompletableFuture[A], timeoutSeconds: Long, operation: String): A =
    try future.get(timeoutSeconds, TimeUnit.SECONDS)
    catch {
      case error: ExecutionException => throw error.getCause
      case _: TimeoutException       =>
        fail(s"Timed out after ${timeoutSeconds}s waiting for $operation.")
    }

  def forceCssAndLayout(parent: Parent): Unit = {
    parent.applyCss()
    parent.layout()
  }

  def assertCollectable(refs: WeakReference[?]*): Unit = {
    var attempt = 0
    while (refs.exists(_.get() != null) && attempt < 50) {
      val _ = new Array[Byte](256 * 1024)
      System.gc()
      // Give JavaFX cleaner/disposer a turn on the FX thread as well.
      if (ready.isDone && !Platform.isFxApplicationThread()) {
        runOnFxAndWait(timeoutSeconds = 2L) { () }
      }
      Thread.sleep(15)
      attempt += 1
    }
    refs.zipWithIndex.foreach { case (ref, idx) =>
      val leaked = ref.get()
      if (leaked != null) {
        fail(
          s"Leak check failed for reference #$idx (${leaked.getClass.getName}): still strongly reachable after GC."
        )
      }
    }
  }
}
