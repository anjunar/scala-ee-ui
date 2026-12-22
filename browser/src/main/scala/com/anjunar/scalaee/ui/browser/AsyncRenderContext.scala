package com.anjunar.scalaee.ui.browser

import scala.collection.mutable.ArrayBuffer
import scala.concurrent.{ExecutionContext, Future}

/** The futures a render waits for (12.3): a server render drains them before it serializes, a hydration before it
  * completes. 1.1.7's class; on the JVM the tree registers its futures on one thread while the drain goes on on another
  * (12.5), so its state has a lock.
  */
final class AsyncRenderContext(using ec: ExecutionContext) {
  private val tasks      = ArrayBuffer.empty[Future[Unit]]
  private var collecting = true
  private var cancelled  = false

  private val MaxDrainDepth = 100

  /** Whether async work is still allowed to complete a render. */
  def isActive: Boolean = synchronized {
    collecting && !cancelled
  }

  def add(task: Future[Unit]): Unit = {
    val late = synchronized {
      if (collecting) tasks += task
      !collecting && !cancelled
    }
    if (late) task.failed.foreach(ec.reportFailure)(using ec)
  }

  /** Stops accepting render work after an aborted render.
    *
    * The underlying futures cannot be cancelled by Scala's Future API. This closes the render context, drops its
    * bookkeeping and lets framework-owned continuations guard their mutations with [[isActive]].
    */
  def cancel(): Unit = synchronized {
    cancelled = true
    collecting = false
    tasks.clear()
  }

  def drain(): Future[Unit] = {
    if (!synchronized(collecting)) return Future.unit

    def loop(offset: Int, depth: Int = 0): Future[Unit] = {
      if (depth > MaxDrainDepth) {
        Future.failed(new IllegalStateException("AsyncRender: max depth exceeded"))
      } else {
        // Nothing new: the render takes no more work from here on, so that none comes between this look and the end.
        val batch = synchronized {
          val next = tasks.drop(offset).toVector
          if (next.isEmpty) collecting = false
          next
        }

        if (batch.isEmpty) Future.unit
        else Future.sequence(batch).flatMap(_ => loop(offset + batch.size, depth + 1))
      }
    }

    loop(0).transform { result =>
      synchronized {
        collecting = false
        tasks.clear()
      }
      result
    }(using ec)
  }
}
