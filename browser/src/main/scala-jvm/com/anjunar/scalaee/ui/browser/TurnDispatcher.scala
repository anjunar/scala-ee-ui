package com.anjunar.scalaee.ui.browser

import com.anjunar.scalaee.property.Subscription
import com.anjunar.scalaee.ui.component.UiDispatcher

import java.util.concurrent.atomic.{AtomicBoolean, AtomicInteger}
import java.util.concurrent.locks.ReentrantLock
import java.util.concurrent.{ConcurrentLinkedQueue, ScheduledThreadPoolExecutor, TimeUnit}
import scala.concurrent.ExecutionContext
import scala.concurrent.duration.FiniteDuration

/** The UI thread of a tree that a server renders on the JVM (10.1, 12.5). It is not one thread but one turn at a time:
  * whoever has the turn is on the UI thread. The thread that mounts the tree takes the first turn (`turn`), the tasks and
  * the continuations of its futures take theirs one after the other, on virtual threads. Each tree has a dispatcher of its
  * own, so that a server renders as many pages at once as it has processors.
  *
  * `ended` runs at the end of every turn, as its last part: also of the turns that a list or a nested tree takes, which
  * ask for the dispatcher of the turn they are made in (`Engine.dispatcher`) and find this one. A turn inside a turn is a
  * part of it and has no end of its own.
  */
final class TurnDispatcher(ended: () => Unit = () => ()) extends UiDispatcher {
  private val lock    = new ReentrantLock()
  private val tasks   = new ConcurrentLinkedQueue[() => Unit]()
  private val waiting = new AtomicInteger()

  @volatile private var begun                 = 0L
  @volatile private var worker: Thread | Null = null

  /** Since when somebody has had the turn, by `System.nanoTime`, or 0 if nobody has. */
  def busySince: Long = begun

  /** Who has the turn. */
  def busyThread: Option[Thread] = Option(worker)

  def isUiThread: Boolean = lock.isHeldByCurrentThread

  override def turn[A](body: => A): A = {
    lock.lock()
    val before = TurnDispatcher.active.get
    TurnDispatcher.active.set(this)
    val isOutermost = lock.getHoldCount == 1
    if (isOutermost) {
      worker = Thread.currentThread
      begun = System.nanoTime() | 1L
    }
    try
      try body
      finally if (isOutermost) ended()
    finally {
      if (isOutermost) {
        begun = 0
        worker = null
      }
      if (before == null) TurnDispatcher.active.remove() else TurnDispatcher.active.set(before)
      lock.unlock()
    }
  }

  def execute(task: () => Unit): Unit = {
    tasks.add(task)
    // The first of a run of tasks starts the thread that runs them; it ends with the last.
    if (waiting.getAndIncrement() == 0) { val _ = Thread.ofVirtual().name("scala-ee-ui-render").start(() => runTasks()) }
  }

  private def runTasks(): Unit = {
    var left = 1
    while (left > 0) {
      val task = tasks.poll()
      try turn(task())
      catch {
        // A task of the kernel's sends its failure to the tree's error handler itself (T6); this one is of another kind.
        case error: Throwable =>
          val thread = Thread.currentThread()
          thread.getUncaughtExceptionHandler.uncaughtException(thread, error)
      }
      left = waiting.decrementAndGet()
    }
  }

  def schedule(delay: FiniteDuration)(task: => Unit): Subscription = {
    val closed = new AtomicBoolean()
    val timer  = TurnDispatcher.timers.schedule(
      (() => execute(() => if (!closed.get) task)): Runnable,
      delay.toNanos,
      TimeUnit.NANOSECONDS
    )
    Subscription.onClose { closed.set(true); val _ = timer.cancel(false) }
  }

  def interval(period: FiniteDuration)(task: => Unit): Subscription = {
    val closed  = new AtomicBoolean()
    val pending = new AtomicBoolean()
    // As an engine's timer: a turn that takes longer than the period leaves turns out, and none piles up.
    val timer = TurnDispatcher.timers.scheduleAtFixedRate(
      () =>
        if (pending.compareAndSet(false, true)) execute { () =>
          pending.set(false)
          if (!closed.get) task
        },
      period.toNanos,
      period.toNanos,
      TimeUnit.NANOSECONDS
    )
    Subscription.onClose { closed.set(true); val _ = timer.cancel(false) }
  }

  val executionContext: ExecutionContext = new ExecutionContext {
    def execute(runnable: Runnable): Unit     = TurnDispatcher.this.execute(() => runnable.run())
    def reportFailure(cause: Throwable): Unit = Engine.error("[Future]", cause)
  }
}

private[browser] object TurnDispatcher {

  /** The dispatcher whose turn the current thread has. */
  private val active: ThreadLocal[TurnDispatcher] = new ThreadLocal[TurnDispatcher]

  def current: Option[TurnDispatcher] = Option(active.get)

  /** One daemon thread for the timers of all trees: it only hands their tasks over. */
  private[browser] val timers: ScheduledThreadPoolExecutor = {
    val pool = new ScheduledThreadPoolExecutor(
      1,
      runnable => {
        val thread = new Thread(runnable, "scala-ee-ui-timers")
        thread.setDaemon(true)
        thread
      }
    )
    pool.setRemoveOnCancelPolicy(true)
    pool
  }
}
