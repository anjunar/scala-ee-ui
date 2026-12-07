package app

import com.anjunar.scalaee.ui.browser.{AsyncRenderContext, RequestContext, RequestHeadersJson, UiBrowser}
import com.anjunar.scalaee.ui.html.ClientAssetsJson
import com.anjunar.scalaee.ui.i18n.I18nRuntime
import com.anjunar.scalaee.ui.router.Router
import com.anjunar.scalaee.ui.ssr.UiServer
import org.scalajs.dom

import scala.concurrent.{ExecutionContext, Future}
import scala.scalajs.js
import scala.scalajs.js.JSConverters.*
import scala.scalajs.js.annotation.JSExportTopLevel

object Main {

  /** The runtime of a tree that starts at `url`, in the URL's locale: the root's, given to its environment (6.6). In
    * 1.x the `App` made it itself and provided it in its tree.
    */
  private[app] def i18nFor(url: String): I18nRuntime =
    I18nRuntime.managed(AppI18n.config, Router.localeOf(url, App.routerConfig, AppI18n.config))

  @JSExportTopLevel("boot")
  def boot(): js.Promise[Unit] = {
    given ExecutionContext = ExecutionContext.global

    // The fragment belongs to the URL the router starts from, as it does for every later entry;
    // the server never sees it, so only attributes that carry the URL can differ after hydration.
    val location = dom.window.location
    val url      = s"${location.pathname}${location.search}${location.hash}"

    val request =
      RequestContext.withUserAgent(dom.window.navigator.userAgent)

    // The document itself is hydrated, not a container inside it: `<html>`, `<head>` and `<body>`
    // are components now. The bundle's own script and stylesheet tags are not re-registered here --
    // the browser head sink leaves server-rendered entries it never managed alone. A failed attempt
    // is unmounted by the boot before the fallback renders on the client.
    UiBrowser
      .boot(dom.document, UiBrowser.environment(i18nFor(url)))(new AppDocument(request, url))(
        renderClientSide(request, url)
      )
      .toJSPromise
  }

  private def renderClientSide(
      request: RequestContext,
      url: String
  )(using ec: ExecutionContext): Future[Unit] = {
    // `<body>` (and the `#root` div inside it) is owned by the mounted AppDocument, not by a
    // static index.html, so a failed hydration attempt can take it down with the rest of the
    // document tree. Rebuild the scaffold here instead of assuming it survived -- an existing
    // `<body>` is reused and cleared, a missing one recreated.
    val body = Option(dom.document.body).getOrElse {
      val created = dom.document.createElement("body")
      dom.document.documentElement.appendChild(created)
      created
    }
    while (body.firstChild != null) body.removeChild(body.firstChild)

    val root = dom.document.createElement("div")
    root.setAttribute("id", "root")
    body.appendChild(root)

    val async = new AsyncRenderContext()
    try {
      UiBrowser.render(root, UiBrowser.environment(i18nFor(url)), Some(async))(new App(request, url))
      async.drain()
    } catch {
      case error: Throwable =>
        async.cancel()
        Future.failed(error)
    }
  }

  /** Renders the complete document for `path`.
    *
    * `assetsJson` carries the bundler's script and stylesheet tags -- the only part of the document
    * that cannot come from Scala, because the file names carry a build-time content hash. See
    * [[ClientAssetsJson]].
    */
  @JSExportTopLevel("renderSsr")
  def render(
      path: String,
      method: String,
      headersJson: String,
      assetsJson: String
  ): js.Promise[js.Object] = {
    given ExecutionContext = ExecutionContext.global

    val request =
      RequestContext(
        RequestHeadersJson.parse(headersJson)
      )

    val document =
      new AppDocument(request, path, ClientAssetsJson.parse(assetsJson))

    UiServer
      .renderToStringAsync(UiServer.environment(i18nFor(path)))(document)
      .map { html =>
        ssrResponse(s"<!doctype html>$html", status = document.ssrStatus)
      }
      .toJSPromise
  }

  private def ssrResponse(
      html: String,
      status: Int,
      headers: Map[String, String] = Map.empty
  ): js.Object = {
    require(status >= 100 && status <= 599, s"Invalid HTTP status: $status")
    js.Dynamic.literal(
      html = html,
      status = status,
      headers = js.Dictionary(headers.toSeq*)
    )
  }
}
