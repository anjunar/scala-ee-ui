package com.anjunar.scalaee.ui.cdi

import com.anjunar.scalaee.cdi.se.SeContainerInitializer
import com.anjunar.scalaee.property.{ListProperty, Subscription}
import com.anjunar.scalaee.ui.component.{AbstractComponent, Runtime, UiDispatcher, UiEnvironment}
import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.ui.testkit.headless.{Box, RecordingErrors, Screen}
import org.scalatest.flatspec.AsyncFlatSpec
import org.scalatest.matchers.should.Matchers

import scala.collection.mutable
import scala.concurrent.duration.FiniteDuration
import scala.concurrent.{ExecutionContext, Future, Promise}
import scala.scalajs.concurrent.QueueExecutionContext
import scala.scalajs.js.timers

/** The event loop as a tree's UI thread, as the browser module's dispatcher is. */
object LoopDispatcher extends UiDispatcher:
  private val queue                       = QueueExecutionContext()
  def isUiThread: Boolean                 = true
  def execute(task: () => Unit): Unit     = queue.execute(() => task())
  def schedule(delay: FiniteDuration)(task: => Unit): Subscription =
    val handle = timers.setTimeout(delay)(task)
    Subscription.onClose(timers.clearTimeout(handle))
  def interval(period: FiniteDuration)(task: => Unit): Subscription =
    val handle = timers.setInterval(period)(task)
    Subscription.onClose(timers.clearInterval(handle))
  def executionContext: ExecutionContext = queue

/** U0's check of A-U4 and A-U5 (E-UI8, F18), now on the framework's render scopes: server renders interleaved on one
  * event loop, each a root with its own environment and request; one render's turn completes what another awaits.
  */
class InterleaveSpec extends AsyncFlatSpec with Matchers {

  implicit override def executionContext: ExecutionContext = QueueExecutionContext()

  private final case class Spec(user: String, start: Int, delay: Int, menu: Int, publishes: Boolean)

  "Interleaved renders" should "each see their own request in every turn, and end it once" in {
    Ledger.destroyed.clear()
    val container = SeContainerInitializer().initialize()
    val scopes    = new RenderScopes(container)
    val menus     = mutable.Map.empty[Int, Promise[String]]
    def menu(key: Int): Promise[String] = menus.getOrElseUpdate(key, Promise[String]())
    val random    = new scala.util.Random(7)
    val specs = Seq(Spec("bob", 0, 30, 1, publishes = false), Spec("alice", 10, 10, 1, publishes = true)) ++
      (1 to 40).map(i => Spec(s"user-$i", random.nextInt(20), 1 + random.nextInt(25), i % 7, random.nextInt(4) == 0))

    def render(spec: Spec): Future[(Spec, Vector[String])] = {
      val done = Promise[(Spec, Vector[String])]()
      timers.setTimeout(spec.start.toDouble) {
        val scope       = scopes.begin()
        val environment = scope.environment(new UiEnvironment(LoopDispatcher, new RecordingErrors))
        scope.run {
          container.select[Visitor].get.begin(spec.user)
          val lines = ListProperty[String]()
          val root  = new Box
          Cdi.provide(container)(using root)
          DslLayer.root(root, new Screen, environment) {
            val greeter = inject[Greeting]
            var pending = 2
            def finish(): Unit = {
              pending -= 1
              if (pending == 0) {
                Runtime.unmount(root)
                scope.close()
                done.success((spec, lines.snapshot.toVector))
              }
            }
            if (spec.publishes) menu(spec.menu).trySuccess(s"menu ${spec.menu}")
            menu(spec.menu).future.foreach { m => lines.add(greeter.greet(m)); finish() }(using environment.executionContext)
            val profile = Promise[String]()
            timers.setTimeout(spec.delay.toDouble)(profile.success("profile"))
            profile.future.foreach { p =>
              lines.add(greeter.greet(p))
              menu(spec.menu).trySuccess(s"menu ${spec.menu}")
              finish()
            }(using environment.executionContext)
          }
        }
      }
      done.future
    }

    Future.sequence(specs.map(render)).map { results =>
      container.close()
      val wrong = results.filterNot { (spec, lines) =>
        lines.sorted == Vector(s"menu ${spec.menu} for ${spec.user}", s"profile for ${spec.user}").sorted
      }
      wrong shouldBe empty
      Ledger.destroyed.sorted shouldBe specs.map(_.user).sorted
    }
  }
}
