package com.anjunar.scalaee.ui.rest

import com.anjunar.scalaee.cdi.context.RequestScoped
import com.anjunar.scalaee.rs.client.{ClientRequestContext, ClientRequestFilter}

/** The request a server render works for, as far as the calls it makes need it (2.0, 9.6; UI5, D7): the origin a
  * relative address is resolved against, and the headers a call carries on. Request-scoped, so one per render; the
  * render's first turn fills it. In a browser it stays empty: the page's origin and cookies are the browser's.
  */
trait RenderRequest:
  def origin: Option[String]
  def headers: Seq[(String, String)]

  /** Called once, in the render's first turn: `origin` as `http://host:port`, `headers` as the request has them. */
  def begin(origin: String, headers: Seq[(String, String)]): Unit

@RequestScoped class RenderRequestState extends RenderRequest:
  private var from: Option[String]                = None
  private var carried: Seq[(String, String)]      = Nil
  def origin: Option[String]                      = from
  def headers: Seq[(String, String)]              = carried
  def begin(origin: String, headers: Seq[(String, String)]): Unit =
    from = Some(origin.stripSuffix("/"))
    carried = headers

/** The client request filter of a server render (2.0, 9.3, 9.6; UI5, D7). It runs in the caller's turn (JAX-RS 11.4),
  * where the render's request is active: a relative address becomes absolute against the request's origin, and the
  * headers in `forwarded` are copied unless the call set them, but only to the request's own origin: a call to another
  * host, port or scheme carries none of the user's session (release audit, F-AS8). With an empty request it changes
  * nothing.
  */
final class RenderRequestFilter(request: RenderRequest, forwarded: Set[String] = RenderRequestFilter.Forwarded)
    extends ClientRequestFilter:
  def filter(context: ClientRequestContext): Unit =
    request.origin.foreach { origin =>
      if context.uri.startsWith("/") then context.uri = origin + context.uri
      if RenderRequestFilter.sameOrigin(context.uri, origin) then
        request.headers.foreach { (name, value) =>
          if forwarded.contains(name.toLowerCase) && context.header(name).isEmpty then context.setHeader(name, value)
        }
    }

object RenderRequestFilter:
  /** What a call of a render carries on by default: the user's session and language. */
  val Forwarded: Set[String] = Set("cookie", "accept-language", "authorization")

  /** Whether `uri` addresses `origin` (`scheme://host:port`, without a trailing slash): the origin itself, or a path, a
    * query or a fragment on it. Scheme and host compare without case; another host, port or scheme, or user
    * information after the port (`http://host:port@elsewhere`), is a third party.
    */
  private[rest] def sameOrigin(uri: String, origin: String): Boolean =
    uri.length >= origin.length && uri.substring(0, origin.length).equalsIgnoreCase(origin) &&
      (uri.length == origin.length || "/?#".indexOf(uri.charAt(origin.length).toInt) >= 0)
