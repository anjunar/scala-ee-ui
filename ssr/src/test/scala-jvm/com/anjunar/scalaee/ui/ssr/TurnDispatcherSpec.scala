package com.anjunar.scalaee.ui.ssr

import com.anjunar.scalaee.ui.browser.TurnDispatcher
import org.scalatest.flatspec.AnyFlatSpec
import org.scalatest.matchers.should.Matchers

import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.{ConcurrentLinkedQueue, CountDownLatch, TimeUnit}
import scala.concurrent.duration.DurationInt
import scala.jdk.CollectionConverters.*

/** The UI thread of a tree on the JVM (10.1, 12.5): one turn at a time, whoever has it. */
class TurnDispatcherSpec extends AnyFlatSpec with Matchers {

  "A turn" should "be the UI thread for the thread that has it, and for no other" in {
    val dispatcher = new TurnDispatcher
    dispatcher.isUiThread shouldBe false
    dispatcher.turn {
      dispatcher.isUiThread shouldBe true
      dispatcher.turn(dispatcher.isUiThread) shouldBe true
      new TurnDispatcher().isUiThread shouldBe false

      @volatile var other = true
      val thread          = Thread.ofPlatform().start(() => other = dispatcher.isUiThread)
      thread.join()
      other shouldBe false
    }
    dispatcher.isUiThread shouldBe false
  }

  "The end of a turn" should "be told in the turn, once for the outermost, also when it failed" in {
    var ends                       = 0
    var inTurn                     = true
    lazy val pages: TurnDispatcher = new TurnDispatcher(() => { ends += 1; inTurn &= pages.isUiThread })

    pages.turn { pages.turn(()); pages.turn(()); ends shouldBe 0 }
    ends shouldBe 1
    an[IllegalStateException] should be thrownBy pages.turn(throw new IllegalStateException("expected by the test"))
    ends shouldBe 2
    inTurn shouldBe true
    pages.isUiThread shouldBe false
  }

  it should "be told for a task, a timer, and what found the dispatcher in one of its turns" in {
    val ends  = new java.util.concurrent.LinkedBlockingQueue[String]()
    var what  = ""
    val pages = new TurnDispatcher(() => if (what.nonEmpty) { ends.add(what); what = "" })
    def told(name: String) = ends.poll(20, TimeUnit.SECONDS) shouldBe name

    pages.execute(() => what = "task")
    told("task")
    pages.schedule(5.millis) { what = "timer" }
    told("timer")
    // A list or a nested tree takes its later turns on the dispatcher it was made with.
    val nested = pages.turn(UiServer.environment().dispatcher)
    nested.execute(() => what = "nested")
    told("nested")
    val answer = scala.concurrent.Promise[Unit]()
    answer.future.foreach(_ => what = "future")(using pages.executionContext)
    answer.success(())
    told("future")
  }

  "Tasks" should "run one after the other in the order they were given, each in a turn" in {
    val dispatcher = new TurnDispatcher
    val order      = new ConcurrentLinkedQueue[Int]()
    val running    = new AtomicInteger()
    val problems   = new AtomicInteger()
    val done       = new CountDownLatch(2000)

    (1 to 2000).foreach { index =>
      dispatcher.execute { () =>
        if (running.incrementAndGet() != 1 || !dispatcher.isUiThread) problems.incrementAndGet()
        order.add(index)
        running.decrementAndGet()
        done.countDown()
      }
    }

    done.await(20, TimeUnit.SECONDS) shouldBe true
    problems.get shouldBe 0
    order.asScala.toSeq shouldBe (1 to 2000)
  }

  it should "wait for the turn another thread has" in {
    val dispatcher = new TurnDispatcher
    val done       = new CountDownLatch(1)
    dispatcher.turn {
      dispatcher.execute(() => done.countDown())
      done.await(100, TimeUnit.MILLISECONDS) shouldBe false
    }
    done.await(20, TimeUnit.SECONDS) shouldBe true
  }

  it should "go on after one that failed" in {
    val dispatcher = new TurnDispatcher
    val done       = new CountDownLatch(1)
    dispatcher.execute { () =>
      Thread.currentThread().setUncaughtExceptionHandler((_, _) => ())
      throw new IllegalStateException("expected by the test")
    }
    dispatcher.execute(() => done.countDown())
    done.await(20, TimeUnit.SECONDS) shouldBe true
  }

  "A timer" should "run its task in a turn, and not once it is closed" in {
    val dispatcher = new TurnDispatcher
    val ran        = new CountDownLatch(1)
    val cancelled  = new AtomicInteger()
    val closed     = dispatcher.schedule(20.millis) { val _ = cancelled.incrementAndGet() }
    closed.close()
    dispatcher.schedule(60.millis)(if (dispatcher.isUiThread) ran.countDown())

    ran.await(20, TimeUnit.SECONDS) shouldBe true
    cancelled.get shouldBe 0
  }

  "An interval" should "repeat until it is closed" in {
    val dispatcher = new TurnDispatcher
    val runs       = new AtomicInteger()
    val three      = new CountDownLatch(3)
    val interval   = dispatcher.interval(10.millis) {
      runs.incrementAndGet()
      three.countDown()
    }
    three.await(20, TimeUnit.SECONDS) shouldBe true
    dispatcher.turn(interval.close())
    val after = runs.get
    Thread.sleep(60)
    runs.get shouldBe after
  }

  "A dispatcher" should "know since when somebody has the turn, and who" in {
    val pages = new TurnDispatcher
    pages.busySince shouldBe 0
    pages.busyThread shouldBe None
    val seen = new java.util.concurrent.LinkedBlockingQueue[(Long, Option[Thread], Thread)]()
    pages.schedule(1.milli) { pages.turn(()); seen.add((pages.busySince, pages.busyThread, Thread.currentThread)) }
    val (since, thread, mine) = seen.poll(20, TimeUnit.SECONDS)
    since should not be 0
    (System.nanoTime() - since) should be >= 0L
    thread shouldBe Some(mine)
    pages.turn(()) // after the timer's
    pages.busySince shouldBe 0
    pages.busyThread shouldBe None
  }
}
