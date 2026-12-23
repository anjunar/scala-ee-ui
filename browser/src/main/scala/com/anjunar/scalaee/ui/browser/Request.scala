package com.anjunar.scalaee.ui.browser

import com.anjunar.scalaee.property.ReadOnlyProperty
import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.context.Context

// The incoming request and what is derived from it (1.1.7's `ui.core.request` and `ui.core.context`), on the core's
// `Context`. They stay in the browser module, which the server render shares: a page reads the request when the server
// renders it and the user agent when the browser hydrates it.

final case class RequestContext(headers: RequestHeaders) {

  def header(name: String): Option[String] =
    headers.get(name.toLowerCase)

  lazy val clientDevice: ClientDevice = ClientDeviceDetector.detect(this)

  def isMobile: Boolean =
    clientDevice == ClientDevice.Mobile

  def isDesktop: Boolean =
    clientDevice == ClientDevice.Desktop
}

object RequestContext {

  private val Value: Context[RequestContext] =
    Context.create[RequestContext]("RequestContext")

  val empty: RequestContext =
    RequestContext(headers = RequestHeaders.empty)

  def withUserAgent(userAgent: String): RequestContext =
    RequestContext(headers = RequestHeaders(Map("user-agent" -> Vector(Option(userAgent).getOrElse("")))))

  def provide(value: RequestContext)(using component: AbstractComponent): Unit =
    Value.provide(value)

  def current(using component: AbstractComponent): Option[RequestContext] =
    Value.inject

  def require(using component: AbstractComponent): RequestContext =
    current.getOrElse {
      throw new IllegalStateException("No RequestContext found in the current component tree.")
    }
}

final class RequestHeaders private (private val values: Map[String, Vector[String]]) {

  def get(name: String): Option[String] =
    values.get(normalize(name)).flatMap(_.headOption)

  def getAll(name: String): Vector[String] =
    values.getOrElse(normalize(name), Vector.empty)

  def contains(name: String): Boolean =
    values.contains(normalize(name))

  def asMap: Map[String, Vector[String]] =
    values

  private def normalize(name: String): String =
    name.toLowerCase
}

object RequestHeaders {

  val empty: RequestHeaders =
    new RequestHeaders(Map.empty)

  def apply(values: Map[String, Vector[String]]): RequestHeaders =
    new RequestHeaders(values.map { case (key, value) => key.toLowerCase -> value })
}

object RequestHeadersJson {

  def parse(json: String): RequestHeaders = {
    if (json == null || json.trim.isEmpty) {
      RequestHeaders.empty
    } else {
      Engine.parseJson(json) match {
        case members: Map[?, ?] =>
          RequestHeaders(members.map { case (name, value) => name.toString -> normalize(value) })
        case _ => throw new IllegalArgumentException("Request headers must be a JSON object.")
      }
    }
  }

  private def normalize(value: Any): Vector[String] = value match {
    case values: Vector[?] => values.map(_.toString)
    case null              => Vector.empty
    case one               => Vector(one.toString)
  }
}

enum ClientDevice {
  case Mobile
  case Desktop
}

object ClientDeviceDetector {

  def detect(request: RequestContext): ClientDevice =
    fromUserAgent(request.headers.get("user-agent").getOrElse(""))

  def fromUserAgent(userAgent: String): ClientDevice = {
    val ua = userAgent.toLowerCase

    val isPhone =
      ua.contains("iphone") ||
        ua.contains("ipod") ||
        ua.contains("windows phone") ||
        ua.contains("blackberry") ||
        ua.contains("bb10") ||
        ua.contains("iemobile") ||
        ua.contains("opera mini") ||
        ua.contains("opera mobi") ||
        (ua.contains("android") && ua.contains("mobile"))

    // The public model is deliberately binary: phone user agents are mobile; tablets use the desktop layout. In
    // particular, Android tablets omit the "mobile" token and iPads therefore fall through to Desktop as well.
    if (isPhone) ClientDevice.Mobile
    else ClientDevice.Desktop
  }
}

/** The path at which the currently displayed page is reachable.
  *
  * Virtualizing controls render a link to the next data page for crawlers. They need exactly one piece of information:
  * the current page's path. They do not need routing for this -- a generic table must not know that a router exists.
  * When the scope is missing, [[CrawlScope.path]] returns an empty string, and the controls render no crawl link.
  */
trait CrawlScope {

  /** Current page path without the base path, e.g. "/table". */
  def path: String
}

object CrawlScope {

  val CrawlScopeContext: Context[CrawlScope] =
    Context.create[CrawlScope]("CrawlScope")

  def current(using component: AbstractComponent): Option[CrawlScope] =
    CrawlScopeContext.inject

  def provide(scope: CrawlScope)(using component: AbstractComponent): Unit =
    CrawlScopeContext.provide(scope)

  /** Current page path, or "" when no scope is available. */
  def path(using component: AbstractComponent): String =
    current.map(_.path).filter(_.nonEmpty).getOrElse("")

  /** CrawlScope backed by a function that reads the path afresh on every call. */
  def apply(currentPath: () => String): CrawlScope =
    new CrawlScope {
      override def path: String = currentPath()
    }
}

/** The URL and navigation operation belonging to the currently rendered route. Deliberately smaller than a router API:
  * controls can keep their state in the address bar without depending on the router.
  */
trait UrlScope {
  def url: String
  def navigate(url: String, replace: Boolean): Unit

  /** Leaves the page for the one at `url` that it was opened from, as `Router.back` does. A scope that knows no history
    * replaces the address.
    */
  def back(url: String): Unit = navigate(url, replace = true)

  /** The URL as it changes, for a component that stays while it does: on a route that lasts, the router's
    * `Route.lasting`. None where a change of the address brings another component.
    */
  def changes: Option[ReadOnlyProperty[String]] = None
}

object UrlScope {
  val UrlScopeContext: Context[UrlScope] =
    Context.create[UrlScope]("UrlScope")

  def current(using component: AbstractComponent): Option[UrlScope] =
    UrlScopeContext.inject

  def provide(scope: UrlScope)(using component: AbstractComponent): Unit =
    UrlScopeContext.provide(scope)

  def apply(currentUrl: () => String)(navigateTo: (String, Boolean) => Unit): UrlScope =
    new UrlScope {
      override def url: String                                   = currentUrl()
      override def navigate(url: String, replace: Boolean): Unit = navigateTo(url, replace)
    }
}
