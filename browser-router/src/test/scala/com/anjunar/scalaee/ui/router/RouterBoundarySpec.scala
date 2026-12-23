package com.anjunar.scalaee.ui.router

import com.anjunar.scalaee.ui.browser.testkit.UiSuite
import com.anjunar.scalaee.ui.ssr.UiServer
import com.anjunar.scalaee.ui.component.{AbstractComponent, Runtime, UiEnvironment, UiErrorHandler}
import com.anjunar.scalaee.ui.html.TextComponent.text
import org.scalatest.flatspec.AsyncFlatSpec
import org.scalatest.flatspec.AnyFlatSpec
import org.scalatest.matchers.should.Matchers

import scala.concurrent.{ExecutionContext, Future, Promise}

/** The router boundary in both of its shapes.
  *
  * Without configured error routes the terminal fallback answers, which is what an application gets
  * before it declares any. With them, a failure forwards to a real route -- and the property worth
  * pinning down is that the forward leaves the request alone. An error page reached by navigation
  * would answer 200 under a different URL, which is the outcome the whole mechanism exists to
  * prevent.
  */
class RouterBoundarySpec extends AnyFlatSpec with UiSuite with Matchers {

  private given ExecutionContext = ExecutionContext.parasitic

  private def notFoundRoute: Route =
    Route.error("/404", status = 404) { context =>
      Future.successful(component(s"404 page for: ${context.browserPath}"))
    }

  private def errorRoute: Route =
    Route.error("/500", status = 500) { context =>
      Future.successful(component(s"500 page for: ${context.path}"))
    }

  private val toErrorRoutes: RouteFailure => Option[String] = {
    case _: RouteFailure.NotMatched => Some("/404")
    case _: RouteFailure.LoadFailed => Some("/500")
  }

  "Without error routes the fallback" should "answer an unmatched path with 404" in {
    val router = new Router(Nil, "/missing")

    val html = UiServer.renderToString()(router)

    html should include("No route matched for: /missing")
    router.responseStatus.get shouldBe 404
  }

  it should "stay replaceable by the application" in {
    val router =
      new Router(
        Nil,
        "/missing",
        RouterConfig(fallback = failure => component(s"custom: ${failure.state.path}"))
      )

    UiServer.renderToString()(router) should
      include("custom: /missing")
  }

  "An unmatched path" should "render the configured error route without changing the request" in {
    val router =
      new Router(
        Seq(notFoundRoute),
        "/blog/typo",
        RouterConfig(onFailure = toErrorRoutes)
      )

    val html = UiServer.renderToString()(router)

    // The error page renders, but the request it describes is still the visitor's.
    html should include("404 page for: /blog/typo")
    router.state.get.path shouldBe "/blog/typo"
    router.state.get.browserPath shouldBe "/blog/typo"
    router.responseStatus.get shouldBe 404
  }

  it should "take its status from the route rather than from the router" in {
    val router =
      new Router(
        Seq(Route.error("/404", status = 410)(_ => Future.successful(component("gone")))),
        "/missing",
        RouterConfig(onFailure = toErrorRoutes)
      )

    UiServer.renderToString()(router)

    router.responseStatus.get shouldBe 410
  }

  it should "let the error route be reached directly by its own path" in {
    val router =
      new Router(Seq(notFoundRoute), "/404", RouterConfig(onFailure = toErrorRoutes))

    val html = UiServer.renderToString()(router)

    html should include("404 page for: /404")
    router.responseStatus.get shouldBe 404
  }

  "A loader failure" should "keep throwing during SSR by default" in {
    val failure = new RuntimeException("database-url-internal")
    val router  =
      new Router(
        Seq(Route.view("/broken")(_ => Future.failed(failure)), errorRoute),
        "/broken",
        RouterConfig(onFailure = toErrorRoutes)
      )

    the[RuntimeException] thrownBy {
      UiServer.renderToString()(router)
    } shouldBe failure
  }

  it should "forward to the error route when the application renders errors on the server" in {
    val router =
      new Router(
        Seq(
          Route.view("/broken")(_ => Future.failed(new RuntimeException("database-url-internal"))),
          errorRoute
        ),
        "/broken",
        RouterConfig(onFailure = toErrorRoutes, renderErrorsOnServer = true)
      )

    val html = UiServer.renderToString()(router)

    html should include("500 page for: /broken")
    html should not include "database-url-internal"
    router.responseStatus.get shouldBe 500
  }

  it should "reach the error page with the failure, not just the path" in {
    val cause = new RuntimeException("internal")
    var seen  = Option.empty[RouteFailure]

    val router =
      new Router(
        Seq(
          Route.view("/broken")(_ => Future.failed(cause)),
          Route.error("/500", status = 500) { context =>
            seen = context.failure
            Future.successful(component("failed"))
          }
        ),
        "/broken",
        RouterConfig(onFailure = toErrorRoutes, renderErrorsOnServer = true)
      )

    UiServer.renderToString()(router)

    seen match {
      case Some(RouteFailure.LoadFailed(error, context)) =>
        error shouldBe cause
        context.path shouldBe "/broken"

      case other =>
        fail(s"Expected a LoadFailed failure, got $other")
    }
  }

  "An error route that fails itself" should "end at the fallback instead of looping" in {
    var loaderCalls = 0

    val router =
      new Router(
        Seq(
          Route.error("/500", status = 500) { _ =>
            loaderCalls += 1
            Future.failed(new RuntimeException("the error page is broken too"))
          },
          Route.view("/broken")(_ => Future.failed(new RuntimeException("original")))
        ),
        "/broken",
        RouterConfig(onFailure = _ => Some("/500"), renderErrorsOnServer = true)
      )

    val html = UiServer.renderToString()(router)

    loaderCalls shouldBe 1
    html should include("Route could not be loaded")
    html should not include "the error page is broken too"
    router.responseStatus.get shouldBe 500
  }

  "The fallback" should "leave the reason of a failure to the page's error handler" in {
    def reported(routes: Seq[Route], path: String, onFailure: RouteFailure => Option[String]): Seq[(String, String)] = {
      val seen   = Vector.newBuilder[(String, String)]
      val errors = new UiErrorHandler {
        def handle(error: Throwable, where: String): Unit = seen += error.getMessage -> where
      }
      val router = new Router(routes, path, RouterConfig(onFailure = onFailure, renderErrorsOnServer = true))
      UiServer.renderToString(new UiEnvironment(UiServer.environment().dispatcher, errors))(router)
      seen.result()
    }
    val broken = Route.view("/broken")(_ => Future.failed(new RuntimeException("original")))
    val second = Route.error("/500", status = 500)(_ => Future.failed(new RuntimeException("the error page")))

    reported(Seq(broken), "/broken", _ => None) shouldBe Seq("original" -> "route /broken")
    reported(Seq(broken, second), "/broken", toErrorRoutes) shouldBe
      Seq("the error page" -> "route /broken", "original" -> "route /broken")
    reported(Seq(broken, errorRoute), "/broken", toErrorRoutes) shouldBe empty
    reported(Seq(broken), "/missing", _ => None) shouldBe empty
  }

  "A misconfigured boundary" should "report a path that matches no route" in {
    val router =
      new Router(Nil, "/missing", RouterConfig(onFailure = _ => Some("/404")))

    val thrown = the[IllegalStateException] thrownBy {
      UiServer.renderToString()(router)
    }

    thrown.getMessage should include("/404")
    thrown.getMessage should include("no route matches")
  }

  it should "report an error route that answers 200" in {
    val router =
      new Router(
        Seq(Route.view("/404")(_ => Future.successful(component("oops")))),
        "/missing",
        RouterConfig(onFailure = _ => Some("/404"))
      )

    val thrown = the[IllegalStateException] thrownBy {
      UiServer.renderToString()(router)
    }

    thrown.getMessage should include("status 200")
  }

  "Route.error" should "refuse a success status at the declaration site" in {
    an[IllegalArgumentException] should be thrownBy
      Route.error("/404", status = 200)(_ => Future.successful(component("no")))
  }

  "A pending initial route" should "leave the outlet empty without a loading page" in {
    val pending = Promise[AbstractComponent]()
    val router  =
      new Router(
        Seq(Route.view("/slow")(_ => pending.future)),
        "/slow"
      )

    val html = UiServer.renderToString()(router)

    html should not include "Loading"
    router.responseStatus.get shouldBe 200
  }

  private def component(value: String): AbstractComponent =
    Route.component {
      text(value) {}
    }
}
