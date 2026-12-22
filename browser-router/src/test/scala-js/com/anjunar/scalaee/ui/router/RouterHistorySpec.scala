package com.anjunar.scalaee.ui.router

import com.anjunar.scalaee.ui.browser.testkit.{TestRender, TestRoot, UiSuite}
import com.anjunar.scalaee.ui.component.{AbstractComponent, Runtime}
import com.anjunar.scalaee.ui.html.TextComponent.text
import org.scalatest.flatspec.AnyFlatSpec
import org.scalatest.matchers.should.Matchers

import scala.concurrent.{ExecutionContext, Future}

/** What the router writes into the session history, and what it leaves to the browser.
  *
  * A navigation creates or replaces an entry and scrolls once the page is there. Back/Forward is
  * the other direction: the browser has already moved to an entry it owns, fragment and scroll
  * position included, and the router only adopts it.
  */
class RouterHistorySpec extends AnyFlatSpec with UiSuite with Matchers {

  private given ExecutionContext = ExecutionContext.parasitic

  private def page(label: String): AbstractComponent =
    Route.component { text(label) {} }

  private val routes =
    Seq(
      Route.view("/")(_ => Future.successful(page("home"))),
      Route.view("/docs")(_ => Future.successful(page("docs")))
    )

  private def mounted(history: TestRouterHistory): Router = {
    val router = new Router(routes, history.url, RouterConfig(), history)
    TestRender.mount(router, new TestRoot(() => Some(history.url)))
    router
  }

  "A navigation" should "push an entry and scroll to its fragment" in {
    val history = new TestRouterHistory("/")
    val router  = mounted(history)

    router.navigate("/docs#usage")

    router.state.get.url shouldBe "/docs#usage"
    router.state.get.fragment shouldBe Some("usage")
    history.writes.toSeq shouldBe Seq("push /docs#usage")
    history.scrolls.toSeq shouldBe Seq(Some("usage"))

    Runtime.unmount(router)
  }

  it should "replace the entry instead of stacking a duplicate when nothing changes" in {
    val history = new TestRouterHistory("/")
    val router  = mounted(history)

    router.navigate("/docs")
    router.navigate("/docs")

    history.writes.toSeq shouldBe Seq("push /docs", "replace /docs")

    Runtime.unmount(router)
  }

  it should "keep the page's component when it goes to a fragment of the page shown" in {
    val history = new TestRouterHistory("/docs")
    var loads   = 0
    val counted =
      Seq(Route.view("/docs") { _ => loads += 1; Future.successful(page("docs")) }, Route.view("/")(_ => Future.successful(page("home"))))
    val router = new Router(counted, history.url, RouterConfig(), history)
    TestRender.mount(router, new TestRoot(() => Some(history.url)))

    loads shouldBe 1
    router.navigate("/docs#usage")

    router.state.get.url shouldBe "/docs#usage"
    history.writes.toSeq shouldBe Seq("push /docs#usage")
    history.scrolls.toSeq shouldBe Seq(Some("usage"))
    loads shouldBe 1

    // Back to the entry without the fragment is the same page as well.
    history.travel("/docs")
    router.state.get.url shouldBe "/docs"
    loads shouldBe 1

    // Another page is loaded, and so is the first page again.
    router.navigate("/")
    router.navigate("/docs#usage")
    loads shouldBe 2

    Runtime.unmount(router)
  }

  "Back or Forward" should "adopt the browser's entry with its fragment and write nothing" in {
    val history = new TestRouterHistory("/#intro")
    val router  = mounted(history)

    router.state.get.hash shouldBe "#intro"
    router.navigate("/docs#usage")
    history.writes.clear()
    history.scrolls.clear()

    history.travel("/#intro")

    router.state.get.url shouldBe "/#intro"
    router.state.get.hash shouldBe "#intro"
    router.state.get.path shouldBe "/"
    // The entry stays as the browser has it, and the browser restores its own scroll position.
    history.writes shouldBe empty
    history.scrolls shouldBe empty

    Runtime.unmount(router)
  }

  "A page that is left" should "give way to the one it was opened from, as that was" in {
    val history = new TestRouterHistory("/docs?q=ada#row")
    val router  = mounted(history)
    router.navigate("/")
    history.writes.clear()
    history.scrolls.clear()

    router.back("/docs")

    history.writes.toSeq shouldBe Seq("back")
    history.scrolls shouldBe empty
    router.state.get.url shouldBe "/docs?q=ada#row"
    Runtime.unmount(router)
  }

  it should "be replaced where it was opened from elsewhere" in {
    val history = new TestRouterHistory("/docs?q=ada")
    val router  = mounted(history)
    router.back("/")
    history.writes.toSeq shouldBe Seq("replace /")
    router.navigate("/docs?q=bob")
    history.writes.clear()
    // A query that is asked for is one that the page has to have.
    router.back("/?q=ada")
    history.writes.toSeq shouldBe Seq("replace /?q=ada")
    Runtime.unmount(router)
  }

  "Back or Forward" should "stop being answered once the router is unmounted" in {
    val history = new TestRouterHistory("/")
    val router  = mounted(history)

    history.listening shouldBe true

    Runtime.unmount(router)

    history.listening shouldBe false
  }
}
