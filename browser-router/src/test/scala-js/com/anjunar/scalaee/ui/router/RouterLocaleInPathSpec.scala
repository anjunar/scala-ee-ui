package com.anjunar.scalaee.ui.router

import com.anjunar.scalaee.ui.browser.testkit.{TestElement, TestRender, TestRoot, UiSuite}
import com.anjunar.scalaee.ui.component.{AbstractComponent, Runtime}
import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.ui.html.ElementComponent
import com.anjunar.scalaee.ui.html.TextComponent.text
import com.anjunar.scalaee.ui.i18n.{I18nConfig, I18nLocale, I18nResolver, I18nRuntime, MessageCatalog}
import com.anjunar.scalaee.ui.router.RouterLink.routerLink
import org.scalatest.flatspec.AnyFlatSpec
import org.scalatest.matchers.should.Matchers

import scala.concurrent.{ExecutionContext, Future}

/** The language in the addresses that the router writes, and an application whose addresses name none
  * ([[RouterConfig.localeInPath]]).
  */
class RouterLocaleInPathSpec extends AnyFlatSpec with UiSuite with Matchers {

  private given ExecutionContext = ExecutionContext.parasitic

  private val De = I18nLocale("de")
  private val En = I18nLocale.En

  private def page(label: String): AbstractComponent = Route.component { text(label) {} }

  private def shown(label: String): Route =
    Route.view(s"/$label")(context => Future.successful(page(s"$label in ${context.locale.fold("none")(_.code)} at ${context.url}")))

  private val routes = Seq(
    shown("plants"),
    shown("rose"),
    Route.view("/old-rose") { _ => Future.successful(Route.component { Router.replace("/rose") }) },
    Route.error("/404", status = 404)(context => Future.successful(page(s"nothing at ${context.browserPath}")))
  )

  private final class Site(address: String, supported: Seq[I18nLocale], localeInPath: Boolean, start: I18nLocale) {
    val history = new TestRouterHistory(address)
    val runtime = I18nRuntime.managed(I18nConfig(I18nResolver(MessageCatalog.empty), supported, supported.head), start)
    val router  = new Router(
      routes,
      address,
      RouterConfig(basePath = "/shop", onFailure = _ => Some("/404"), localeInPath = localeInPath),
      history
    )
    private val document = new TestRoot(() => Some(history.url))
    private val root     = TestRender.mount(
      new ElementComponent {
        val tagName = "main"
        override def compose(): Unit = {
          Router.provide(router)(using this)
          DslLayer.render(this) {
            routerLink("/plants") {}
            routerLink("/rose") {}
            routerLink("/old-rose") {}
            DslLayer.child(router) {}
          }
        }
      },
      document,
      runtime
    )

    private def links: Seq[TestElement] = document.element.find("a")
    def hrefs: Seq[String]              = links.flatMap(_.attribute("href"))
    def active: Seq[String]             = links.filter(_.classNames.contains("active")).flatMap(_.attribute("href"))
    def html: String                    = document.html
    def close(): Unit                   = Runtime.unmount(root)

    def click(index: Int): Seq[String] = {
      history.writes.clear()
      links(index).fireClick(scala.scalajs.js.Dynamic.literal(button = 0)) shouldBe true
      history.writes.toSeq
    }
  }

  private def site[A](
      address: String,
      supported: Seq[I18nLocale] = Seq(De),
      localeInPath: Boolean = false,
      start: I18nLocale = De
  )(body: Site => A): A = {
    val site = new Site(address, supported, localeInPath, start)
    try body(site)
    finally site.close()
  }

  "A router" should "name the language in what it writes unless it is told not to" in {
    RouterConfig().localeInPath shouldBe true
    site("/shop/plants", localeInPath = true) { site =>
      site.hrefs shouldBe Seq("/shop/de/plants", "/shop/de/rose", "/shop/de/old-rose")
      site.click(1) shouldBe Seq("push /shop/de/rose")
      site.router.localizedPath("/rose", De) shouldBe "/shop/de/rose"
    }
  }

  "Addresses without a language" should "stay so when the page is opened and a link is clicked" in
    site("/shop/plants") { site =>
      site.html should include("plants in de at /shop/plants")
      site.history.writes shouldBe empty
      site.hrefs shouldBe Seq("/shop/plants", "/shop/rose", "/shop/old-rose")
      site.active shouldBe Seq("/shop/plants")

      site.click(1) shouldBe Seq("push /shop/rose")
      site.html should include("rose in de at /shop/rose")
      site.active shouldBe Seq("/shop/rose")
      site.router.state.get.locale shouldBe Some(De)
      site.router.hrefFor("/plants?q=red#top") shouldBe "/shop/plants?q=red#top"
      site.router.localizedPath("/plants", De) shouldBe "/shop/plants"
    }

  it should "stay so on the way back, forward and to the page it was opened from" in
    site("/shop/plants?q=red") { site =>
      site.click(1)
      site.history.writes.clear()
      site.history.travel("/shop/plants?q=red")
      site.html should include("plants in de at /shop/plants?q=red")
      site.history.travel("/shop/rose")
      site.html should include("rose in de at /shop/rose")
      site.history.writes shouldBe empty

      // The entry that the browser was opened with is found again: until now it had no language, and what was asked for had.
      site.router.back("/plants")
      site.history.writes.toSeq shouldBe Seq("back")
      site.router.state.get.url shouldBe "/shop/plants?q=red"
    }

  it should "stay so when a page leads on to another, and on an error page" in
    site("/shop/plants") { site =>
      site.click(2) shouldBe Seq("push /shop/old-rose", "replace /shop/rose")
      site.html should include("rose in de at /shop/rose")
      site.router.navigate("/nowhere")
      site.html should include("nothing at /shop/nowhere")
      site.history.url shouldBe "/shop/nowhere"
    }

  "An address that names a language all the same" should "be the page in that language, and leave its language at the next step" in
    site("/shop/de/plants") { site =>
      site.html should include("plants in de at /shop/plants")
      // As at every opening, the entry is the browser's.
      site.history.writes shouldBe empty
      site.active shouldBe Seq("/shop/plants")
      site.router.navigate("/de/rose")
      site.history.writes.toSeq shouldBe Seq("push /shop/rose")
      site.history.travel("/shop/de/plants")
      site.router.state.get.path shouldBe "/plants"
    }

  "A site in several languages whose addresses name none" should "keep the language that its runtime has" in {
    site("/shop/plants", supported = Seq(En, De)) { site =>
      site.runtime.locale.get shouldBe De
      site.html should include("plants in de at /shop/plants")
      site.click(1) shouldBe Seq("push /shop/rose")
      site.runtime.setLocale(En)
      site.router.navigate("/rose", replace = true)
      site.html should include("rose in en at /shop/rose")
      site.history.travel("/shop/plants")
      site.html should include("plants in en at /shop/plants")
    }
    // Where addresses name the language, one without it is the default language's.
    site("/shop/plants", supported = Seq(En, De), localeInPath = true)(_.runtime.locale.get shouldBe En)
  }
}
