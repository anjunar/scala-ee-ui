package u0.checks

import com.anjunar.scalaee.annotation.{PostConstruct, PreDestroy}
import com.anjunar.scalaee.cdi.context.{ApplicationScoped, Dependent, RequestScoped}

import scala.collection.mutable
import scala.concurrent.{Future, Promise}
import scala.scalajs.js

// The beans of the check of A-U4 and A-U5: what a server render of 2.0 has (10.3). The request is request-scoped and
// filled by the render's first turn, as a request filter fills it; the calls carry its user, as the client's calls carry
// the render's cookies (2.0, 9.4); a cache is shared by all renders, and one render's turn may complete what another
// awaits.

/** What a check reads of the container's work. */
object Ledger:
  var created                        = 0
  val destroyed: mutable.ArrayBuffer[String] = mutable.ArrayBuffer.empty
  def reset(): Unit =
    created = 0
    destroyed.clear()

trait RequestState:
  def begin(user: String): Unit
  def user: String

@RequestScoped class RequestData extends RequestState:
  private var current = "<not begun>"
  @PostConstruct def created(): Unit = Ledger.created += 1
  def begin(user: String): Unit      = current = user
  def user: String                   = current
  @PreDestroy def destroyed(): Unit  = Ledger.destroyed += current

/** A remote service: the call carries the request's user, read when the call is made; the answer comes in a later task. */
trait Backend:
  def fetch(key: String, delayMs: Int): Future[String]

@ApplicationScoped class Api(request: RequestState) extends Backend:
  def fetch(key: String, delayMs: Int): Future[String] =
    val user    = request.user
    val promise = Promise[String]()
    val _       = js.timers.setTimeout(delayMs.toDouble)(promise.success(s"$key of $user"))
    promise.future

/** Shared by all renders: whoever publishes an entry first completes it for every render that awaits it. */
trait SharedCache:
  def menu(key: Int): Future[String]
  def publish(key: Int, value: String): Unit

@ApplicationScoped class Cache extends SharedCache:
  private val entries                        = mutable.Map.empty[Int, Promise[String]]
  private def entry(key: Int): Promise[String] = entries.getOrElseUpdate(key, Promise[String]())
  def menu(key: Int): Future[String]         = entry(key).future
  def publish(key: Int, value: String): Unit = { val _ = entry(key).trySuccess(value) }

@Dependent class Greeter(request: RequestState):
  def line(what: String): String = s"$what for ${request.user}"

/** What a render's components inject. */
@Dependent class PageBeans(val request: RequestState, val api: Backend, val cache: SharedCache, val greeter: Greeter)
