package com.anjunar.scalaee.ui.remote

import com.anjunar.scalaee.property.{ListProperty, Property, Subscription}
import com.anjunar.scalaee.ui.component.{AbstractComponent, UiErrorHandler}
import com.anjunar.scalaee.ui.control.table.TableColumn.*
import com.anjunar.scalaee.ui.control.table.TableView
import com.anjunar.scalaee.ui.control.table.TableView.*
import com.anjunar.scalaee.ui.forms.CheckboxInput.checkboxInput
import com.anjunar.scalaee.ui.forms.Input
import com.anjunar.scalaee.ui.forms.Input.input
import com.anjunar.scalaee.ui.forms.SelectInput.selectInput
import com.anjunar.scalaee.ui.forms.SelectOption
import com.anjunar.scalaee.ui.forms.TextAreaInput.textAreaInput
import com.anjunar.scalaee.ui.html.Button
import com.anjunar.scalaee.ui.html.Button.button
import com.anjunar.scalaee.ui.html.TextComponent.text
import com.anjunar.scalaee.ui.i18n.i18n
import com.anjunar.scalaee.ui.statement.{foreach, when}
import org.scalatest.flatspec.AnyFlatSpec
import org.scalatest.matchers.should.Matchers

import java.util.concurrent.{ConcurrentLinkedQueue, CountDownLatch, CyclicBarrier, TimeUnit}
import scala.collection.mutable
import scala.jdk.CollectionConverters.*

/** Pages on a server, each with the browser that shows it, one alone and many at once (ARCHITECTURE 12.5, 16.2). */
class LivePageSpec extends AnyFlatSpec with Matchers {

  /** A page with every kind of field, a list and a table that turns its pages. */
  private final class Visitor(errors: UiErrorHandler) {
    val browser                     = new ShownPage
    val batches                     = mutable.ArrayBuffer.empty[String]
    val greeting                    = Property("")
    val open                        = Property(false)
    val rows                        = ListProperty[String]()
    var name: Input                 = null
    var add, fail: Button           = null
    var table: TableView[String]    = null

    val page = new LivePage(errors = errors)

    /** The browser goes on from what it has shown. */
    def connect(): Subscription = page.connect(browser.player.applied) { batch => batches += batch; val _ = browser.player.play(batch) }
    connect()

    page.open(new Page({
      text(i18n"Your name") {}
      name = input("name", standalone = true) {}
      textAreaInput("notes", standalone = true) {}
      selectInput("kind", Seq(SelectOption("A", Property("a")), SelectOption("B", Property("b"))), standalone = true) {}
      checkboxInput("published", standalone = true) {}
      summon[AbstractComponent].own(name.value.observe(value => greeting.set(s"Hello $value")))
      text(greeting) {}
      add = button("Add") { summon[Button].onClickHandler { _ => rows.add(s"row ${rows.size}"); open.set(!open.get) } }
      fail = button("Fail") {
        summon[Button].onClickHandler { _ => greeting.set("half"); throw new IllegalStateException("expected") }
      }
      when(open) { text("open") {} }
      foreach(rows)(row => text(row) {})
      table = tableView[String](ListProperty((0 until 60).map(i => s"Member $i.")*)) {
        paging = true
        column[String, String]("Name") { cell { item => text(item) {} } }
      }
    }))

    def click(target: Button): Unit = page.receive(browser.message(target, "click", 0, 0, 1, 2).nn)
    def fill(value: String): Unit   = {
      browser.edited(name, value)
      page.receive(browser.message(name, "input").nn)
    }
    def turnTo(index: Int): Unit = page.environment.dispatcher.turn { table.pageSizeProperty.set(10); table.pageIndexProperty.set(index) }

    /** What a visitor does, and what the browser shows after each step. */
    def visit(rounds: Int): Vector[String] = {
      val seen = Vector.newBuilder[String]
      (1 to rounds).foreach { round =>
        fill(s"Ada $round")
        click(add)
        if (round % 3 == 0) click(fail)
        turnTo(round % 6)
        seen += browser.html
      }
      seen.result()
    }
  }

  "A page" should "send one batch for each turn, and none for a turn that changed nothing" in {
    val visitor = new Visitor((_, _) => ())
    import visitor.*
    batches should have size 1
    browser.html should include("Your name")
    page.environment.dispatcher.turn(greeting.set("Hello ")) // what it is already
    batches should have size 1
    fill("Ada")
    batches should have size 2
    browser.html should include("Hello Ada")
    page.environment.dispatcher.turn { page.environment.dispatcher.turn(greeting.set("a")); greeting.set("b") }
    batches should have size 3
    a[RemoteProtocolException] should be thrownBy page.receive("[")
    a[RemoteProtocolException] should be thrownBy page.receive("[0]")
    a[RemoteProtocolException] should be thrownBy page.receive("[9]")
    a[RemoteProtocolException] should be thrownBy page.receive("[9,0,[]]")
    batches should have size 3

    page.close()
    page.close()
    page.receive("[2,3,[]]")
    page.environment.dispatcher.turn(greeting.set("c"))
    batches should have size 3
    an[IllegalArgumentException] should be thrownBy page.open(new Page({}))
  }

  it should "go on over another connection with what the browser has not shown" in {
    val page     = new LivePage()
    val browser  = new ShownPage
    val greeting = Property("one")
    var add      = null.asInstanceOf[Button]
    val lost     = mutable.ArrayBuffer.empty[String]
    page.open(new Page({
      text(greeting) {}
      add = button("Add") { summon[Button].onClickHandler(_ => greeting.set(greeting.get + "+")) }
    }))

    def connect(shown: Int = browser.player.applied): Subscription = page.connect(shown)(batch => { val _ = browser.player.play(batch) })
    def set(text: String): Unit                                    = page.environment.dispatcher.turn(greeting.set(text))
    val first = connect()
    browser.html should include("one")
    page.nodeCount shouldBe 4 // the page, two texts and the button

    // Without a connection nothing goes out, and what happens is one batch for the next.
    first.close()
    set("two")
    set("three")
    browser.html should include("one")
    val second = connect()
    browser.html should include("three")
    browser.player.applied shouldBe 2

    // What was on its way when the connection broke goes once more; so does a message, which counts once.
    second.close()
    val third   = page.connect(2)(batch => lost += batch)
    val message = browser.message(add, "click", 0, 0, 1, 2).nn
    page.receive(message)
    lost should have size 1
    set("four")
    lost should have size 2
    val fourth = connect()
    browser.html should include("four")
    page.receive(message)
    browser.html should include("four")
    browser.player.applied shouldBe 4

    // One that was replaced takes nothing with it.
    third.close()
    set("five")
    browser.html should include("five")

    // Nobody goes on from what he cannot have shown.
    a[RemoteProtocolException] should be thrownBy connect(6)
    page.receive("[5]")
    a[RemoteProtocolException] should be thrownBy connect(4)
    a[RemoteProtocolException] should be thrownBy page.receive("[6]")
    set("six")
    browser.html should include("six")
    fourth.close()
    page.close()
  }

  it should "have no more on its way than a slow browser can take" in {
    val page  = new LivePage()
    val sent  = mutable.ArrayBuffer.empty[String]
    val value = Property("")
    page.open(new Page({ text(value) {} }))
    page.connect(0)(batch => sent += batch)
    val long = "x" * 1000
    (1 to 500).foreach(index => page.environment.dispatcher.turn(value.set(s"$long$index")))
    val under = sent.size
    sent.map(_.length).sum should (be > 60_000 and be < 70_000)
    page.receive(s"[$under]")
    sent should have size (under + 1)
    sent.last should include(s"${long}500")
    page.close()
  }

  "Many pages at once" should "each show what one shows alone" in {
    val rounds = 6
    val alone  = { val visitor = new Visitor((_, _) => ()); try visitor.visit(rounds) finally visitor.page.close() }
    alone.last should include(">half<")
    alone(1) should include("Member 20.")

    val threads  = 16
    val start    = new CyclicBarrier(threads)
    val done     = new CountDownLatch(threads)
    val problems = new ConcurrentLinkedQueue[String]()
    val handled  = new java.util.concurrent.atomic.AtomicInteger()

    (1 to threads).foreach { seed =>
      Thread.ofPlatform().daemon().start { () =>
        val random = new scala.util.Random(seed)
        val open   = mutable.Queue.empty[Visitor]
        def attempt(step: => Unit): Unit =
          try step
          catch { case error: Throwable => problems.add(s"$error at ${error.getStackTrace.headOption.getOrElse("?")}") }
        start.await()
        (1 to 150).foreach { _ =>
          attempt {
            val visitor = new Visitor((_, _) => { val _ = handled.incrementAndGet() })
            open.enqueue(visitor)
            if (visitor.visit(rounds) != alone) problems.add("another page than alone")
          }
          while (open.size > random.nextInt(8)) attempt(open.dequeue().page.close())
        }
        open.foreach(visitor => attempt(visitor.page.close()))
        done.countDown()
      }
    }

    done.await(90, TimeUnit.SECONDS) shouldBe true
    problems.asScala.toSeq.groupBy(identity).map((what, times) => what -> times.size) shouldBe empty
    handled.get shouldBe threads * 150 * (rounds / 3)
  }
}
