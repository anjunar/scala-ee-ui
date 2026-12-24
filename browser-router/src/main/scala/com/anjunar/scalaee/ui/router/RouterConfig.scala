package com.anjunar.scalaee.ui.router

import com.anjunar.scalaee.ui.browser.Engine
import com.anjunar.scalaee.ui.component.{AbstractComponent, AbstractCustomComponent}
import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.ui.html.Div.div
import com.anjunar.scalaee.ui.html.TextComponent.text
import org.scalajs.dom


/** Application-owned rendering at the router boundary.
  *
  * Error pages are routes, not lambdas: [[onFailure]] names the path the router forwards to, and
  * whatever route matches it renders -- with its own loader, its own outlets and its own
  * [[Route.status]]. A page of a [[PageContract]] is named by its address, `Some(Pages(_.notFound).path)`.
  * [[fallback]] is only the terminal case for applications that configure no error route and for an
  * error route that fails itself.
  *
  * Loader failures still fail SSR by default. Applications that can render a complete error page
  * set `renderErrorsOnServer`; the router then exposes the error route's status through
  * [[Router.responseStatus]].
  *
  * Where the router's tree has an i18n runtime, the addresses that the router writes begin with the language,
  * `/de/about`. With `localeInPath = false` they never do, for a site in one language or one that keeps the visitor's
  * language elsewhere: the address stays `/about`, in links, in the browser's history and in [[Router.localizedPath]].
  * An address that names a language is still read, as that page in that language. One that names none keeps the
  * language of the runtime, also the first one, instead of going to the default.
  */
final case class RouterConfig(
    basePath: String = RouterConfig.detectBasePath(),
    onFailure: RouteFailure => Option[String] = RouterConfig.noErrorRoutes,
    fallback: RouteFailure => AbstractComponent = RouterConfig.defaultFallback,
    renderErrorsOnServer: Boolean = false,
    localeInPath: Boolean = true
) {

  /** As up to 1.3, for what was compiled with it. */
  def this(
      basePath: String,
      onFailure: RouteFailure => Option[String],
      fallback: RouteFailure => AbstractComponent,
      renderErrorsOnServer: Boolean
  ) =
    this(basePath, onFailure, fallback, renderErrorsOnServer, true)

  /** As up to 1.3, for what was compiled with it. */
  def copy(
      basePath: String,
      onFailure: RouteFailure => Option[String],
      fallback: RouteFailure => AbstractComponent,
      renderErrorsOnServer: Boolean
  ): RouterConfig =
    new RouterConfig(basePath, onFailure, fallback, renderErrorsOnServer, localeInPath)

  val normalizedBasePath: String =
    RouterConfig.normalizeBasePath(basePath)
}

object RouterConfig {

  /** As up to 1.3, for what was compiled with it. */
  def apply(
      basePath: String,
      onFailure: RouteFailure => Option[String],
      fallback: RouteFailure => AbstractComponent,
      renderErrorsOnServer: Boolean
  ): RouterConfig =
    new RouterConfig(basePath, onFailure, fallback, renderErrorsOnServer, true)

  /** No error routes: every failure goes to [[defaultFallback]]. */
  private[router] val noErrorRoutes: RouteFailure => Option[String] =
    _ => None

  private[router] val defaultFallback: RouteFailure => AbstractComponent = {
    case RouteFailure.NotMatched(state) =>
      new AbstractCustomComponent {
        override def compose(): Unit =
          DslLayer.render(this) {
            div {
              text(s"No route matched for: ${state.browserPath}") {}
            }
          }
      }

    case _: RouteFailure.LoadFailed =>
      new AbstractCustomComponent {
        override def compose(): Unit =
          DslLayer.render(this) {
            div {
              // Loader errors can contain internal URLs or implementation details.
              text("Route could not be loaded") {}
            }
          }
      }
  }

  private[router] def detectBasePath(): String =
    if (!Engine.hasWindow) {
      ""
    } else {
      val baseElements = dom.document.getElementsByTagName("base")

      if (baseElements.length == 0) {
        ""
      } else {
        val href =
          baseElements.item(0).asInstanceOf[dom.html.Base].href

        val path =
          try {
            new dom.URL(href).pathname
          } catch {
            case _: Throwable => href
          }

        normalizeBasePath(path)
      }
    }

  private[router] def normalizeBasePath(value: String): String =
    if (value == null || value.isEmpty || value == "/") {
      ""
    } else {
      val normalized =
        if (value.startsWith("/")) value
        else s"/$value"

      if (normalized.endsWith("/")) normalized.dropRight(1)
      else normalized
    }

  // Compiled once: String.replaceFirst compiles its regex on every call, and every navigation strips the origin.
  private val OriginPattern = "^https?://[^/]+".r

  private[router] def stripOrigin(value: String): String =
    OriginPattern.replaceFirstIn(value, "")

  private[router] def decode(value: String): String =
    try Engine.decodeUriComponent(value)
    catch {
      case _: Throwable => value
    }
}
