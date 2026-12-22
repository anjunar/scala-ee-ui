package com.anjunar.scalaee.ui.router

import com.anjunar.scalaee.property.{Property, Subscription}
import com.anjunar.scalaee.ui.browser.UrlScope
import com.anjunar.scalaee.ui.browser.testkit.UiSuite
import com.anjunar.scalaee.ui.component.{AbstractComponent, Runtime}
import com.anjunar.scalaee.ui.html.TextComponent.text
import com.anjunar.scalaee.ui.ssr.{SsrRoot, UiServer}
import org.scalatest.flatspec.AnyFlatSpec
import org.scalatest.matchers.should.Matchers

import scala.collection.mutable.ArrayBuffer
import scala.concurrent.{ExecutionContext, Future, Promise}

/** Routes that keep their page while the address changes below them ([[Route.lasting]]). */
class RouterLastingSpec extends AnyFlatSpec with UiSuite with Matchers {
  private given ExecutionContext = ExecutionContext.parasitic

  private final class Shop {
    val loads                = ArrayBuffer.empty[String]
    val scopes               = ArrayBuffer.empty[UrlScope]
    var closed               = 0
    val load: RouteContext => Future[AbstractComponent] = context => {
      loads += context.url
      Future.successful(Route.component {
        val component = summon[AbstractComponent]
        val scope     = UrlScope.current.get
        val shown     = Property("")
        scopes += scope
        component.own(scope.changes.get.observe(url => shown.set(s"shop at $url")))
        component.own(Subscription.onClose { closed += 1 })
        text(shown) {}
      })
    }
  }

  private def page(label: String): AbstractComponent = Route.component { text(label) {} }

  private def shown[A](routes: Seq[Route], url: String)(body: (Router, SsrRoot) => A): A = {
    val router = new Router(routes, url)
    val server = new SsrRoot()
    Runtime.mountRoot(router, server, UiServer.environment())
    try body(router, server)
    finally Runtime.unmount(router)
  }

  "A route that lasts" should "keep its page for every address below it, and tell the page" in {
    val shop     = new Shop
    val resolved = ArrayBuffer.empty[String]
    val routes   = Seq(Route.view("/")(_ => Future.successful(page("home"))), Route.lasting("/shop/*")(shop.load))
    shown(routes, "/shop/4") { (router, server) =>
      router.onPageResolved(state => resolved += state.url)
      server.collectHtml() should include("shop at /shop/4")

      router.navigate("/shop/7?sort=name")
      router.navigate("/shop")
      router.navigate("/shop#end")
      shop.scopes.head.navigate("/shop/9", replace = false)

      router.state.get.url shouldBe "/shop/9"
      router.loading.get shouldBe false
      server.collectHtml() should include("shop at /shop/9")
      shop.loads.toSeq shouldBe Seq("/shop/4")
      shop.scopes.head.url shouldBe "/shop/9"
      shop.closed shouldBe 0
      // A fragment is no page of its own, as elsewhere.
      resolved.toSeq shouldBe Seq("/shop/7?sort=name", "/shop", "/shop/9")

      router.navigate("/")
      shop.closed shouldBe 1
      server.collectHtml() should include("home")
      router.navigate("/shop/4")
      shop.loads.toSeq shouldBe Seq("/shop/4", "/shop/4")
    }
  }

  it should "be loaded anew when what is around it changes" in {
    val shop   = new Shop
    val town   = Route.view(
      "/:town",
      children = Seq(Route.lasting("shop/:id")(shop.load))
    )(context => Future.successful(Route.component { text(context.pathParams("town")) {}; Router.routerOutlet() }))
    shown(Seq(town), "/bonn/shop/1") { (router, server) =>
      router.navigate("/bonn/shop/2")
      shop.loads.toSeq shouldBe Seq("/bonn/shop/1")
      server.collectHtml() should include("shop at /bonn/shop/2")

      router.navigate("/ulm/shop/2")
      shop.loads.toSeq shouldBe Seq("/bonn/shop/1", "/ulm/shop/2")
      server.collectHtml() should (include("ulm") and include("shop at /ulm/shop/2"))
      shop.closed shouldBe 1
    }
  }

  it should "be loaded anew while it is still loading, or after it failed" in {
    val answers = Iterator.continually(Promise[AbstractComponent]()).take(4).toVector
    var asked   = 0
    val route   = Route.lasting("/shop/*") { _ => asked += 1; answers(asked - 1).future }
    shown(Seq(route), "/shop/1") { (router, server) =>
      router.navigate("/shop/2")
      asked shouldBe 2
      answers(0).success(page("first"))
      server.collectHtml() should not include "first"
      answers(1).success(page("second"))
      server.collectHtml() should include("second")
      router.navigate("/shop/3")
      asked shouldBe 2
    }
  }

  "Another route" should "offer no changes of its address" in {
    var scope: UrlScope | Null = null
    val route = Route.view("/shop/:id")(_ => Future.successful(Route.component { scope = UrlScope.current.get; text("shop") {} }))
    shown(Seq(route), "/shop/1") { (router, _) =>
      val first = scope.nn
      first.changes shouldBe None
      router.navigate("/shop/2")
      first.url shouldBe "/shop/1"
      scope.nn.url shouldBe "/shop/2"
    }
  }
}
