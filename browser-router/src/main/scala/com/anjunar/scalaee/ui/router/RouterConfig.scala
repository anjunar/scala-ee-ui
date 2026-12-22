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
  */
final case class RouterConfig(
    basePath: String = RouterConfig.detectBasePath(),
    onFailure: RouteFailure => Option[String] = RouterConfig.noErrorRoutes,
    fallback: RouteFailure => AbstractComponent = RouterConfig.defaultFallback,
    renderErrorsOnServer: Boolean = false
) {
  val normalizedBasePath: String =
    RouterConfig.normalizeBasePath(basePath)
}

object RouterConfig {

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
