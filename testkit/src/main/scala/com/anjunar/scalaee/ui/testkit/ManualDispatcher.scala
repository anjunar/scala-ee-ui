package com.anjunar.scalaee.ui.testkit

import com.anjunar.scalaee.property.Subscription
import com.anjunar.scalaee.ui.component.UiDispatcher

import scala.collection.mutable
import scala.concurrent.ExecutionContext
import scala.concurrent.duration.FiniteDuration
import scala.util.control.NonFatal

/** The UI thread of a test (10.1): deterministic, with virtual time. scala-jfx's `ManualUiScheduler` behind the core's
  * `UiDispatcher`. Nothing runs until the test calls `runPending` or `advance`. Whether code runs "on the UI thread" is
  * a flag, so that the guard of T3 can be tested on every platform, Scala.js included.
  *
  * The kernel puts every task it hands over into a batch and sends its failure to the root's error handler (`UiThread`,
  * `UiEnvironment.executionContext`). A task given to the dispatcher directly that fails is kept in `uncaught`.
  */
final class ManualDispatcher extends UiDispatcher:

  private final class Entry(var due: Long, val seq: Long, val period: Long, val task: () => Unit):
    var cancelled = false

  private given Ordering[Entry] = Ordering.by[Entry, (Long, Long)](e => (e.due, e.seq)).reverse

  private var clock      = 0L
  private var nextSeq    = 0L
  private val immediate  = mutable.Queue.empty[() => Unit]
  private val timers     = mutable.PriorityQueue.empty[Entry]

  /** False simulates code on another thread. */
  var uiThread = true

  /** Failures of tasks that the kernel did not wrap. */
  val uncaught = mutable.ArrayBuffer.empty[Throwable]

  def isUiThread: Boolean = uiThread

  /** Virtual nanoseconds since the dispatcher was created. */
  def now: Long = clock

  def execute(task: () => Unit): Unit = immediate.enqueue(task)

  def schedule(delay: FiniteDuration)(task: => Unit): Subscription = enqueue(math.max(0L, delay.toNanos), 0L, () => task)

  def interval(period: FiniteDuration)(task: => Unit): Subscription =
    require(period.toNanos > 0L, "An interval's period must be positive.")
    enqueue(period.toNanos, period.toNanos, () => task)

  val executionContext: ExecutionContext = new ExecutionContext:
    def execute(runnable: Runnable): Unit     = ManualDispatcher.this.execute(() => runnable.run())
    def reportFailure(cause: Throwable): Unit = uncaught += cause

  /** Tasks waiting to run now, and timers. */
  def pending: Int = immediate.size + timers.count(!_.cancelled)

  /** Runs every task queued for now, and every timer due by now, in order; returns how many ran. */
  def runPending(): Int =
    var executed = 0
    var progress = true
    while progress do
      progress = false
      while immediate.nonEmpty do
        val task = immediate.dequeue()
        try task()
        catch case NonFatal(error) => uncaught += error
        executed += 1
        progress = true
      dropCancelled()
      if timers.headOption.exists(_.due <= clock) then
        val entry = timers.dequeue()
        if entry.period > 0 then
          entry.due += entry.period
          timers.enqueue(entry)
        // As on a toolkit, a timer's callback runs as a task of the UI thread.
        immediate.enqueue(() => if !entry.cancelled then entry.task())
        progress = true
    executed

  /** Moves virtual time forward by `duration`, running what falls due in the order it falls due. */
  def advance(duration: FiniteDuration): Int =
    require(duration.toNanos >= 0L, "Time does not go back.")
    val target   = clock + duration.toNanos
    var executed = runPending()
    var done     = false
    while !done do
      dropCancelled()
      timers.headOption match
        case Some(next) if next.due <= target =>
          clock = next.due
          executed += runPending()
        case _ => done = true
    clock = target
    executed + runPending()

  private def enqueue(delay: Long, period: Long, task: () => Unit): Subscription =
    nextSeq += 1
    val entry = new Entry(clock + delay, nextSeq, period, task)
    timers.enqueue(entry)
    new Subscription:
      def close(): Unit       = entry.cancelled = true
      def isClosed: Boolean   = entry.cancelled
      def skipPending(): Unit = ()

  private def dropCancelled(): Unit =
    while timers.headOption.exists(_.cancelled) do timers.dequeue()
