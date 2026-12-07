package u0.pages

import com.anjunar.scalaee.cdi.context.{ApplicationScoped, Dependent, RequestScoped}
import com.anjunar.scalaee.cdi.event.{Event, Observes}
import com.anjunar.scalaee.cdi.inject.{Named, Produces, Singleton}

import scala.scalajs.js

// B-U4: ten beans of the kinds scalajs-ui 2.0, 10.1 names: application services behind traits (client proxies), a
// request-scoped state, dependent helpers, a producer, an event with an observer.

trait TimeSource:
  def now(): Double

@ApplicationScoped class BrowserClock extends TimeSource:
  def now(): Double = js.Date.now()

trait SettingsService:
  def title: String

@ApplicationScoped class Settings extends SettingsService:
  def title: String = "Site"

trait UserService:
  def current: String

@ApplicationScoped class Users(clock: TimeSource) extends UserService:
  private val since = clock.now()
  def current: String = if since > 0 then "guest" else "nobody"

trait RequestState:
  def visit(): Int

@RequestScoped class RequestInfo extends RequestState:
  private var visits = 0
  def visit(): Int =
    visits += 1
    visits

@Dependent class Greeter(users: UserService, request: RequestState):
  def greet(): String = s"Hello, ${users.current} (${request.visit()})"

@Dependent class Formatter:
  def format(n: Int): String = s"#$n"

final class Message(val text: String)

trait Notifications:
  def send(text: String): Unit

@ApplicationScoped class Notifier(event: Event[Message]) extends Notifications:
  def send(text: String): Unit = event.fire(Message(text))

trait AuditLog:
  def count: Int

@ApplicationScoped class Audit extends AuditLog:
  private var seen = 0
  def onMessage(@Observes message: Message): Unit = seen += 1
  def count: Int = seen

@Singleton object Config:
  @Produces @Named("heading") val heading: String = "Scala EE CDI in the browser"

@Dependent class Header(
    greeter: Greeter,
    formatter: Formatter,
    @Named("heading") heading: String,
    settings: SettingsService,
    notifications: Notifications,
    audit: AuditLog
):
  def text(): String =
    notifications.send("rendered")
    s"$heading: ${settings.title}, ${greeter.greet()}, ${formatter.format(audit.count)}"
