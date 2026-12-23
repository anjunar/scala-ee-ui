package com.anjunar.scalaee.ui.remote

import com.anjunar.scalaee.property.Property
import com.anjunar.scalaee.ui.browser.{Rendering, UrlScope}
import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.html.Button
import com.anjunar.scalaee.ui.html.Button.button
import com.anjunar.scalaee.ui.html.Div.div
import com.anjunar.scalaee.ui.html.{DocumentHead, HeadEntry}
import com.anjunar.scalaee.ui.html.TextComponent.text
import com.anjunar.scalaee.ui.html.Anchor
import com.anjunar.scalaee.ui.router.{Route, Router}
import com.anjunar.scalaee.ui.router.RouterLink.routerLink
import com.anjunar.scalaee.ui.statement.when
import org.scalatest.flatspec.AnyFlatSpec
import org.scalatest.matchers.should.Matchers

import scala.concurrent.{ExecutionContext, Future, Promise}

/** The browser's address, its scrolling and the head of its document, driven by a page on a server (ARCHITECTURE 16.5). */
class NavigationSpec extends AnyFlatSpec with Matchers {
  private given ExecutionContext = ExecutionContext.parasitic

  private final class Site(address: String = "/") {
    var router: Router              = null
    var toShop, toOld, toEnd: Anchor = null
    var loads                       = 0
    val pending                     = Promise[Unit]()

    private def title(value: String)(using component: AbstractComponent): Unit =
      DocumentHead.requireCurrent.bind(HeadEntry.title(value))

    private val routes = Seq(
      Route.view("/")(_ => Future.successful(Route.component { title("Home"); text("home") {} })),
      Route.view("/shop/:id")(context => Future.successful(Route.component {
        title(s"Shop ${context.pathParams("id")}")
        text(s"shop ${context.pathParams("id")}") {}
        div { summon[com.anjunar.scalaee.ui.html.Div].setAttribute("id", "end") }
      })),
      Route.view("/old")(_ => { router.navigate("/shop/9", replace = true); Future.successful(Route.component(text("old") {})) }),
      Route.lasting("/erp/*")(_ => {
        loads += 1
        Future.successful(Route.component {
          val url = Property("")
          summon[AbstractComponent].own(UrlScope.current.get.changes.get.observe(url.set))
          text(url) {}
        })
      }),
      Route.view("/slow")(_ => pending.future.map(_ => Route.component {
        text("slow") {}
        div { summon[com.anjunar.scalaee.ui.html.Div].setAttribute("id", "end") }
      })),
      Route.view("/broken")(_ => Future.failed(new IllegalStateException("expected")))
    )

    val page = new PlayedPage(address = address)
    page.open(new Page({
      DocumentHead.requireCurrent.bind(HeadEntry.title("Site"), HeadEntry.meta("robots", "noindex"))
      DocumentHead.requireCurrent.htmlAttribute("lang", "en")
      router = Router.router(routes, Rendering.browserUrl.get)
      Router.provide(router)
      toShop = routerLink("/shop/1") { text("shop") {} }
      toOld = routerLink("/old") { text("old") {} }
      toEnd = routerLink("/shop/1#end") { text("end") {} }
    }))

    def html: String  = page.html
    def title: String = page.entries.find(_.key == "title").flatMap(_.text).get
  }

  "A page on a server" should "begin with the browser's address" in {
    val site = new Site("/shop/7?sort=name")
    site.html should include("shop 7")
    site.title shouldBe "Shop 7"
    site.page.htmlAttributes shouldBe List("lang" -> "en")
    site.page.entries.map(_.key) shouldBe List("title", "meta:name=robots")
    site.page.journal shouldBe empty
  }

  it should "take the browser along when it goes elsewhere" in {
    val site = new Site()
    site.html should include("home")
    site.page.click(site.toShop) shouldBe true
    site.page.isPrevented shouldBe true
    site.page.journal.toSeq shouldBe Seq("push /shop/1", "scroll top")
    site.html should include("shop 1")
    site.title shouldBe "Shop 1"
    // One batch has the address, the page and its title.
    site.page.batches.last should (include("/shop/1") and include("shop 1") and include("Shop 1"))
  }

  it should "send nothing about its head while that stays the same" in {
    val site = new Site("/erp/a")
    site.page.turn(site.router.navigate("/erp/b"))
    site.html should include("/erp/b")
    site.loads shouldBe 1
    site.page.batches.last should not include "Site"
  }

  it should "leave no entry of a page that forwards at once" in {
    val site = new Site()
    site.page.click(site.toOld)
    site.html should include("shop 9")
    site.page.journal.toSeq shouldBe Seq("push /shop/9", "scroll top")
  }

  it should "scroll to a place of the page, when there is one" in {
    val site = new Site()
    site.page.click(site.toEnd)
    site.page.journal.toSeq shouldBe Seq("push /shop/1#end", "scroll end")
    site.page.journal.clear()

    site.page.turn(site.router.navigate("/slow#end"))
    site.page.journal.toSeq shouldBe Seq("push /slow#end")
    site.page.turn(site.pending.success(()))
    site.html should include("slow")
    site.page.journal.toSeq shouldBe Seq("push /slow#end", "scroll end")
  }

  it should "scroll to the place that the first address names" in {
    new Site("/shop/1#end").page.journal.toSeq shouldBe Seq("scroll end")
  }

  it should "go where the user goes, Back or Forward, and say nothing about it" in {
    val site = new Site()
    site.page.click(site.toShop)
    site.page.journal.clear()
    site.page.goes("/")
    site.html should include("home")
    site.title shouldBe "Home"
    site.page.goes("/shop/1")
    site.html should include("shop 1")
    site.page.journal shouldBe empty
    site.page.click(site.toEnd)
    site.page.journal.toSeq shouldBe Seq("push /shop/1#end", "scroll end")
  }

  it should "leave a page for the one it was opened from, which the browser knows" in {
    val site = new Site()
    site.page.click(site.toShop)
    site.page.journal.clear()
    site.page.turn { site.router.back("/"); site.router.back("/") }
    site.page.journal.toSeq shouldBe Seq("back /")
    site.html should include("shop 1") // until the browser is there
    site.page.goes("/?q=a")
    site.html should include("home")
    site.router.state.get.url shouldBe "/?q=a"
    // Who goes on instead stays.
    site.page.journal.clear()
    site.page.turn { site.router.back("/"); site.router.navigate("/shop/2") }
    site.page.journal.toSeq shouldBe Seq("push /shop/2", "scroll top")
  }

  it should "let the browser stay where the user went meanwhile" in {
    val site = new Site("/shop/3")
    // The page goes to its shop while the browser goes back, and neither knows of the other.
    val back = site.page.browser.went("/")
    site.page.turn(site.router.navigate("/shop/1"))
    site.html should include("shop 1")
    site.page.journal shouldBe empty

    site.page.receive(back)
    site.html should include("home")
    site.page.click(site.toShop)
    site.page.journal.toSeq shouldBe Seq("push /shop/1", "scroll top")
  }

  it should "forget what it wanted when the user is elsewhere before it could say so" in {
    val site = new Site("/shop/3")
    site.page.environment.dispatcher.turn {
      site.router.navigate("/erp/a")
      site.page.tree.receive(RemoteMessage.parse(site.page.browser.went("/")))
    }
    site.page.show()
    site.html should include("home")
    site.page.journal shouldBe empty
    site.page.tree.currentAddress shouldBe "/"
  }

  it should "write an address as a browser does" in {
    val site = new Site()
    site.page.turn(site.router.navigate("/shop/a b"))
    site.page.journal.head shouldBe "push /shop/a%20b"
    site.html should include("shop a b")
    site.page.turn(site.router.navigate("/shop/Käse \"€😀\""))
    site.page.journal.filter(_.startsWith("push")).last shouldBe "push /shop/K%C3%A4se%20%22%E2%82%AC%F0%9F%98%80%22"
    site.page.tree.currentAddress shouldBe "/shop/K%C3%A4se%20%22%E2%82%AC%F0%9F%98%80%22"
    site.html should include("shop Käse")
  }

  it should "let the browser load a file" in {
    val site = new Site()
    site.page.turn(site.page.tree.download("/files/1"))
    site.page.journal.toSeq shouldBe Seq("download /files/1")
    an[IllegalArgumentException] should be thrownBy site.page.tree.download("https://elsewhere.example/")
  }

  it should "show its failure page for a route that fails" in {
    val site = new Site()
    site.page.turn(site.router.navigate("/broken"))
    site.router.responseStatus.get shouldBe 500
    site.page.journal.toSeq shouldBe Seq("push /broken", "scroll top")
  }

  "The head" should "be what the components that are there want" in {
    val page = new PlayedPage
    val open = Property(false)
    page.open(new Page({
      DocumentHead.requireCurrent.bind(HeadEntry.title("Outer"))
      when(open) {
        DocumentHead.requireCurrent.bind(HeadEntry.title("Inner"), HeadEntry.link("icon", "/i.svg"))
        text("open") {}
      }
    }))
    page.entries.map(_.text) shouldBe List(Some("Outer"))
    page.turn(open.set(true))
    page.entries shouldBe List(HeadEntry.title("Inner"), HeadEntry.link("icon", "/i.svg"))
    page.turn { open.set(false); open.set(true); open.set(false) }
    page.entries shouldBe List(HeadEntry.title("Outer"))
    val batches = page.batches.length
    page.turn { open.set(true); open.set(false) }
    page.batches.length shouldBe batches
  }

  "A message with an address" should "name one of this server's" in {
    RemoteMessage.parse("""[1,0,[],"/a?b=c#d"]""").address shouldBe "/a?b=c#d"
    RemoteMessage.parse("""[1,0,[3,1,"x"],"/"]""").fields.length shouldBe 1
    Seq("", "a", "//elsewhere.example", "/\\\\elsewhere.example", "https://elsewhere.example/", "/a b", "/a\\n", "/käse", "/a\u0085", "/a\u2028", "/" + "a" * 8192).foreach { address =>
      withClue(address.take(40)) {
        a[RemoteProtocolException] should be thrownBy RemoteMessage.parse(s"""[1,0,[],"$address"]""")
      }
    }
    a[RemoteProtocolException] should be thrownBy RemoteMessage.parse("[1,0,[],7]")
  }
}
