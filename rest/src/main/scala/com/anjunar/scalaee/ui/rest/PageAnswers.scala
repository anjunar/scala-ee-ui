package com.anjunar.scalaee.ui.rest

import com.anjunar.scalaee.annotation.Priority
import com.anjunar.scalaee.json.Json
import com.anjunar.scalaee.reflection.annotation.reflect
import com.anjunar.scalaee.rs.client.{ClientRequestContext, ClientRequestFilter, ClientResponseContext, ClientResponseFilter}
import com.anjunar.scalaee.rs.core.Response

import java.io.ByteArrayInputStream
import java.nio.charset.StandardCharsets.UTF_8
import scala.collection.mutable
import scala.util.control.NonFatal

/** The answers a page was rendered from (since 1.2; 12.8). The server renders a page from what its calls answered, and
  * the browser, which builds the same page again to take it over, makes the same calls. This filter of the JAX-RS client
  * sends the answers along with the page, so that the browser has them at once and no request goes out twice:
  *
  * {{{
  * // the server
  * val answers = PageAnswers.recording("http://127.0.0.1:8080")
  * val http    = ClientBuilder.newBuilder.register(JsonMapperFeature(mapper)).register(answers).build()
  * UiServer.renderToStringAsync(environment)(new Document(url, http.target("http://127.0.0.1:8080/api"))).map(answers.embedIn)
  *
  * // the browser
  * val answers = PageAnswers.inPage()
  * val http    = ClientBuilder.newBuilder.register(JsonMapperFeature(mapper)).register(answers).build()
  * UiBrowser.boot(dom.document)(new Document(url, http.target("/api")))(fallback).onComplete(_ => answers.finish())
  * }}}
  *
  * It works on HTTP's level: the page's code calls its services as ever and does not know of it. What is kept is a GET's
  * status, a few headers ([[PageAnswers.Headers]]) and its body, where that is text; every other call goes out. An
  * answer serves one call, the first to the same address, and [[finish]] drops what is left, so that no later navigation
  * sees an old one.
  *
  * The page shows its reader every answer, also what the components leave out. They are no more than the browser would
  * get for the same calls, unless the server's calls carry a right of their own; then those belong to a client without
  * this filter.
  *
  * One instance per page. The server's is safe for the threads its calls complete on.
  */
@reflect @Priority(PageAnswers.Priority)
final class PageAnswers private (origin: Option[String], records: Boolean, before: Seq[(String, PageAnswers.Answer)])
    extends ClientRequestFilter,
      ClientResponseFilter:
  import PageAnswers.*

  private val kept = mutable.ArrayBuffer.from(before)

  /** Answers a GET the page came with. */
  def filter(context: ClientRequestContext): Unit =
    if !records && context.method == "GET" && context.aborted == null then
      val address = addressOf(context)
      val answer = synchronized {
        val index = kept.indexWhere(_._1 == address)
        if index < 0 then None else Some(kept.remove(index)._2)
      }
      answer.foreach { a =>
        val response = Response.status(a.status)
        a.headers.foreach((name, value) => response.header(name, value))
        a.body.foreach(text => response.entity(text.getBytes(UTF_8)))
        context.abortWith(response.build())
      }

  /** Keeps what a GET answered. */
  def filter(request: ClientRequestContext, response: ClientResponseContext): Unit =
    if records && request.method == "GET" && request.aborted == null && isText(response) then
      val bytes = response.entityStream.readAllBytes()
      response.entityStream = new ByteArrayInputStream(bytes)
      val text = new String(bytes, UTF_8)
      if java.util.Arrays.equals(text.getBytes(UTF_8), bytes) then
        val headers = Headers.flatMap(name => response.header(name).map(name -> _))
        val answer  = new Answer(response.status, headers, Option.when(bytes.nonEmpty)(text))
        synchronized(kept += addressOf(request) -> answer)

  /** Whether an answer waits to be sent along or used. */
  def isEmpty: Boolean = synchronized(kept.isEmpty)

  /** The answers as JSON without a `<`, which can stand in an HTML document's `script` as it is. */
  def json: String =
    val answers = synchronized(kept.toVector).map { (address, a) =>
      Json.Arr.of(
        Json.Str(address),
        Json.Num(a.status),
        Json.Obj(a.headers.map((name, value) => name -> Json.Str(value))*),
        a.body.fold(Json.Null)(Json.Str(_))
      )
    }
    // A `<` is only inside a string there, where its Unicode escape is the same character.
    Json.Arr(answers).render.replace("<", "\\u003c")

  /** The rendered document with the answers before the end of its body, where [[PageAnswers.inPage]] finds them. */
  def embedIn(html: String): String =
    if isEmpty then html
    else
      val element = s"""<script type="application/json" id="$ElementId">$json</script>"""
      val end     = html.lastIndexOf("</body>")
      if end < 0 then html + element else html.substring(0, end) + element + html.substring(end)

  /** The page is taken over: from now on every call goes out. */
  def finish(): Unit = synchronized(kept.clear())

  /** A call's address without the server's own origin, which the two sides name differently. */
  private def addressOf(context: ClientRequestContext): String =
    origin match
      case Some(own) if RenderRequestFilter.sameOrigin(context.uri, own) =>
        val rest = context.uri.substring(own.length)
        if rest.startsWith("/") then rest else "/" + rest
      case _ => context.uri

object PageAnswers:
  /** After the other request filters, which may change the address, and before the other response filters, which so see a
    * recorded answer as they see one from the network.
    */
  final val Priority = 9000

  /** The id of the element that holds a page's answers. */
  final val ElementId = "scala-ee-answers"

  /** The headers that are kept of an answer. */
  val Headers: Seq[String] = Seq("content-type", "content-language", "etag", "last-modified", "link", "location")

  private final class Answer(val status: Int, val headers: Seq[(String, String)], val body: Option[String])

  /** For one render on the server: keeps the answers. `origin` is where the page's client calls its own server,
    * `http://127.0.0.1:8080`; the browser calls the same services at its page's origin.
    */
  def recording(origin: String): PageAnswers = new PageAnswers(Some(origin.stripSuffix("/")), true, Nil)

  /** For a page that was not rendered from any: every call goes out. */
  def none: PageAnswers = new PageAnswers(None, false, Nil)

  /** The answers in `json`, for a page at `origin`. What cannot be read counts as no answer, and the call goes out. */
  def replaying(json: String, origin: String): PageAnswers =
    val answers =
      try
        Json.parse(json) match
          case Json.Arr(items) =>
            items.collect { case Json.Arr(Vector(Json.Str(address), status: Json.Num, headers: Json.Obj, body)) =>
              address -> new Answer(
                status.toBigDecimal.toIntExact,
                headers.fields.collect { case (name, Json.Str(value)) => name -> value }.toVector,
                body match
                  case Json.Str(text) => Some(text)
                  case _              => None
              )
            }
          case _ => Nil
      catch case NonFatal(_) => Nil
    new PageAnswers(Some(origin.stripSuffix("/")), false, answers)

  /** In a browser: the answers [[PageAnswers.embedIn]] put into this page, taken out of it, so that the document is the
    * rendered one again when it is hydrated; none where the server sent none. Outside a browser there are none.
    */
  def inPage(): PageAnswers = Page.take(ElementId).fold(none)((json, origin) => replaying(json, origin))

  /** An empty body needs no type; a stream of events has no end to wait for. */
  private def isText(response: ClientResponseContext): Boolean =
    response.mediaType match
      case None => !response.hasEntity
      case Some(m) =>
        val subtype = m.subtype.toLowerCase
        m.mainType.toLowerCase match
          case "text"        => subtype != "event-stream"
          case "application" => subtype == "json" || subtype.endsWith("+json")
          case _             => false
