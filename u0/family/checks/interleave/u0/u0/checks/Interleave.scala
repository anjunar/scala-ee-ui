package u0.checks

import com.anjunar.scalaee.cdi.context.{ContextNotActiveException, Contexts, RequestContextController}
import com.anjunar.scalaee.cdi.se.{SeContainer, SeContainerInitializer}
import com.anjunar.scalaee.property.internal.Context as Delivery
import com.anjunar.scalaee.property.{ListProperty, Property}
import com.anjunar.scalaee.ui.component.*
import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.ui.statement.foreach
import com.anjunar.scalaee.ui.u0.markup.*

import scala.collection.mutable.ArrayBuffer
import scala.concurrent.{ExecutionContext, Future, Promise}
import scala.scalajs.concurrent.JSExecutionContext
import scala.scalajs.js
import scala.util.control.NonFatal
import scala.util.{Failure, Random, Success}

// A-U4 and A-U5 (scalajs-ui 2.0, 5.8, 10.3; docs/ARCHITECTURE.md 12.3): server renders interleaved in one Node.js
// process, each with its own root, environment and request context, on spike S2's kernel, Scala EE Property and the CDI
// container. A render's first turn runs as Scala EE Servlet's S0 runs a request's: inside the empty snapshot, it
// activates a request context, composes and captures the snapshot. Its continuations then run through the render's
// execution context. Four ways to run them are compared; only the first is 2.0's.

enum Mode(val label: String, val emptyFirstTurn: Boolean):
  case RenderContext   extends Mode("render EC: every continuation inside the render's snapshot (2.0, 10.3)", true)
  case Propagating     extends Mode("Contexts.propagating(queue): the snapshot of the task that completes the future", true)
  case Plain           extends Mode("the plain queue EC, no snapshot", true)
  case NoEmptySnapshot extends Mode("render EC, first turn outside the empty snapshot (S0's A-S5)", false)

/** One render: its user, when it starts, how long its calls take, which cache entry it awaits, and whether its first
  * turn publishes that entry.
  */
final case class Spec(user: String, start: Int, profile: Int, orders: Int, menu: Int, publishFirst: Boolean):
  def expected: (String, Set[String]) =
    (s"profile of $user", Set(s"menu $menu for $user", s"profile of $user for $user", s"orders of $user for $user"))

/** Property's delivery state at the boundaries of every turn (A-U4). */
final class Probe:
  var boundaries = 0
  val busy       = ArrayBuffer.empty[String]
  def boundary(where: => String): Unit =
    boundaries += 1
    if !Delivery.current.isIdle then busy += where

final class Render(val spec: Spec, mode: Mode, container: SeContainer, none: Contexts.Snapshot, probe: Probe):
  private val queue                                = JSExecutionContext.queue
  private var snapshot: Contexts.Snapshot          = null
  private var controller: RequestContextController = null
  private var beans: PageBeans                     = null
  private var document: MDocument                  = null
  private var root: Page                           = null
  private var pending                              = 0
  val errors                                       = ArrayBuffer.empty[String]
  val listened                                     = ArrayBuffer.empty[String]
  val done                                         = Promise[String]()

  private def turn(body: => Unit): Unit =
    probe.boundary(s"${spec.user}: before a turn")
    try body
    catch case NonFatal(e) => errors += e.toString
    probe.boundary(s"${spec.user}: after a turn")

  private def checked(underlying: ExecutionContext): ExecutionContext = new ExecutionContext:
    def execute(runnable: Runnable): Unit       = underlying.execute(() => turn(runnable.run()))
    def reportFailure(cause: Throwable): Unit = errors += s"reported: $cause"

  /** The render's execution context, the place that knows every task of the render (2.0, 10.3). */
  val ec: ExecutionContext = mode match
    case Mode.RenderContext | Mode.NoEmptySnapshot =>
      new ExecutionContext:
        def execute(runnable: Runnable): Unit       = queue.execute(() => turn(snapshot.run(runnable.run())))
        def reportFailure(cause: Throwable): Unit = errors += s"reported: $cause"
    case Mode.Propagating => Contexts.propagating(checked(queue))
    case Mode.Plain       => checked(queue)

  private val environment = UiEnvironment(RenderDispatcher(ec), (error, where) => errors += s"$where: $error")

  private def seenUser(): String =
    try beans.request.user
    catch case _: ContextNotActiveException => "<no request>"

  /** A component's call: its continuation runs in a later turn of the render, in a batch. */
  private def await[T](call: => Future[T])(continuation: T => Unit): Unit =
    pending += 1
    val future = try call catch case NonFatal(e) => Future.failed(e)
    future.onComplete { result =>
      try
        result match
          case Success(value) => environment.dispatch(continuation(value))
          case Failure(error) => errors += error.toString
      finally
        pending -= 1
        if pending == 0 then finish()
    }(using ec)

  private def body(using AbstractComponent): Unit =
    val title = Property("loading")
    val items = ListProperty[String]()
    val _     = AbstractComponent.own(title.observe(_ => listened += seenUser()))
    element("html") {
      element("body") {
        element("h1") { text(title) }
        element("ul") { foreach(items)(item => element("li") { text(item) }) }
      }
    }
    val menu = s"menu ${spec.menu}"
    if spec.publishFirst then beans.cache.publish(spec.menu, menu)
    await(beans.cache.menu(spec.menu))(m => items.add(beans.greeter.line(m)))
    await(beans.api.fetch("profile", spec.profile)) { profile =>
      title.set(profile)
      items.add(beans.greeter.line(profile))
      beans.cache.publish(spec.menu, menu)
      await(beans.api.fetch("orders", spec.orders))(orders => items.add(beans.greeter.line(orders)))
    }

  /** The first turn, as S0's: the request is activated inside the empty snapshot and captured at the end. */
  def start(): Unit = turn {
    def first(): Unit =
      controller = container.select[RequestContextController].get
      if !controller.activate() then errors += "a request context was already active"
      beans = container.select[PageBeans].get
      beans.request.begin(spec.user)
      document = MDocument()
      root = DslLayer.root(new Page(body), document, environment) {}
      snapshot = Contexts.snapshot()
    if mode.emptyFirstTurn then none.run(first()) else first()
  }

  /** The last turn ends the request inside the render's snapshot, in every mode alike, so that the ledger compares. */
  private def finish(): Unit =
    snapshot.run {
      val markup = document.markup
      try
        Runtime.unmount(root)
        controller.deactivate()
      catch case NonFatal(e) => errors += s"finish: $e"
      val _ = done.trySuccess(markup)
    }

  def verdict(markup: String): Seq[String] =
    val (h1, lis) = spec.expected
    val shownH1   = "<h1>(.*?)</h1>".r.findFirstMatchIn(markup).map(_.group(1)).getOrElse("")
    val shownLis  = "<li>(.*?)</li>".r.findAllMatchIn(markup).map(_.group(1)).toSeq
    Seq(
      Option.when(shownH1 != h1)(s"h1 '$shownH1'"),
      Option.when(shownLis.toSet != lis || shownLis.size != lis.size)(s"items ${shownLis.mkString("[", "; ", "]")}"),
      Option.when(listened.exists(_ != spec.user))(s"title listener saw ${listened.mkString("[", ", ", "]")}"),
      Option.when(errors.nonEmpty)(s"errors ${errors.mkString("[", "; ", "]")}")
    ).flatten

object Interleave:
  given ExecutionContext = JSExecutionContext.queue

  private var holds = true

  private def run(name: String, mode: Mode, specs: Seq[Spec], expectIsolated: Boolean, verbose: Boolean): Future[Unit] =
    Ledger.reset()
    val container = SeContainerInitializer().initialize()
    val none      = Contexts.snapshot()
    val probe     = Probe()
    val renders   = specs.map(s => Render(s, mode, container, none, probe))
    for r <- renders do js.timers.setTimeout(r.spec.start.toDouble)(r.start())
    Future.sequence(renders.map(_.done.future)).map { markups =>
      println(s"RUN|$name|${mode.label}")
      val failures = renders.zip(markups).map((r, m) => (r, m, r.verdict(m)))
      for (r, m, problems) <- failures if verbose || problems.nonEmpty do
        println(s"RENDER|${r.spec.user}|${if problems.isEmpty then "ok" else "FAIL"}|$m${problems.map("|" + _).mkString}")
      val leaked = failures.count(_._3.nonEmpty)
      val destroyedOk =
        Ledger.created == specs.size && Ledger.destroyed.sorted == specs.map(_.user).sorted
      println(s"DELIVERY|turn boundaries ${probe.boundaries}|not idle ${probe.busy.size}${probe.busy.take(3).map("|" + _).mkString}")
      println(s"LEDGER|request beans created ${Ledger.created}|destroyed ${Ledger.destroyed.size}|${if destroyedOk then "each once" else Ledger.destroyed.mkString("[", ", ", "]")}")
      val isolated = leaked == 0 && destroyedOk
      println(s"VERDICT|$name|${if isolated then "isolated" else s"not isolated: $leaked of ${specs.size} renders wrong"}|delivery ${if probe.busy.isEmpty then "idle at every boundary" else "NOT IDLE"}")
      if probe.busy.nonEmpty || isolated != expectIsolated then holds = false
      container.close()
    }

  def main(args: Array[String]): Unit =
    // Bob starts first and waits long for his profile; Alice starts 10 ms later and publishes the menu Bob awaits in her
    // first turn, so that his continuation is submitted inside her turn; both calls of each are interleaved.
    val pair = Seq(
      Spec("bob", start = 0, profile = 30, orders = 5, menu = 1, publishFirst = false),
      Spec("alice", start = 10, profile = 10, orders = 5, menu = 1, publishFirst = true)
    )
    val random = Random(7)
    val many = (1 to 40).map(i =>
      Spec(s"user-$i", random.nextInt(20), 1 + random.nextInt(25), 1 + random.nextInt(10), i % 7, random.nextInt(4) == 0)
    )
    val all =
      for
        _ <- run("A-U5 two renders", Mode.RenderContext, pair, expectIsolated = true, verbose = true)
        _ <- run("A-U5 forty renders", Mode.RenderContext, many, expectIsolated = true, verbose = false)
        _ <- run("control: propagating", Mode.Propagating, pair, expectIsolated = false, verbose = true)
        _ <- run("control: plain", Mode.Plain, pair, expectIsolated = false, verbose = true)
        _ <- run("control: no empty snapshot", Mode.NoEmptySnapshot, pair, expectIsolated = false, verbose = true)
      yield ()
    all.onComplete {
      case Success(_) =>
        println(s"RESULT|${if holds then "A-U4 and A-U5 hold; the controls fail as expected" else "UNEXPECTED, see above"}")
        if !holds then js.Dynamic.global.process.exitCode = 1
      case Failure(e) =>
        println(s"RESULT|harness failed: $e")
        js.Dynamic.global.process.exitCode = 1
    }
