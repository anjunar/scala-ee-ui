package com.anjunar.scalaee.ui.router

import com.anjunar.scalaee.ui.browser.testkit.UiSuite
import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.html.TextComponent.text
import com.anjunar.scalaee.ui.i18n.{I18nConfig, I18nLocale, I18nResolver, I18nRuntime, MessageCatalog}
import com.anjunar.scalaee.ui.router.Router.routerOutlet
import com.anjunar.scalaee.ui.router.RouterLink.routerLink
import com.anjunar.scalaee.ui.ssr.UiServer
import org.scalatest.flatspec.AnyFlatSpec
import org.scalatest.matchers.should.Matchers

import java.util.UUID

import scala.concurrent.{ExecutionContext, Future}

/** A shop's pages as a contract, their addresses and the routes of an implementation (ARCHITECTURE 12.7). */
class PageContractSpec extends AnyFlatSpec with UiSuite with Matchers {
  import PageContractSpec.*

  private given ExecutionContext = ExecutionContext.parasitic

  private val id = UUID.fromString("0b9fbf4e-3c9c-4a8e-9d5a-1c2f3a4b5c6d")

  private def render(url: String, pages: Shop = new ShopPages): (String, Int) = {
    val router = new Router(
      Shop.routes(pages),
      url,
      RouterConfig(
        renderErrorsOnServer = true,
        onFailure = {
          case _: RouteFailure.NotMatched => Some(Shop(_.notFound).path)
          case _: RouteFailure.LoadFailed => Some(Shop(_.failed()).path)
        }
      )
    )
    UiServer.renderToString()(router) -> router.responseStatus.get
  }

  "The address of a page" should "be its path with the values the call gives" in {
    Shop(_.home).url shouldBe "/"
    Shop(_.failed()).url shouldBe "/failed"
    Shop(_.product(42)).url shouldBe "/products/42"
    Shop(_.order(id)).url shouldBe s"/orders/$id"
    Shop(_.review(42, 7L)).url shouldBe "/products/42/reviews/7"
  }

  it should "encode what the values carry and what the path says" in {
    Shop(_.tag("a b/c?d#e%")).url shouldBe "/tags/a%20b%2Fc%3Fd%23e%25"
    Shop(_.about("Zoë")).url shouldBe "/%C3%BCber-uns/Zo%C3%AB"
    Shop(_.file("2026/a b.pdf")).url shouldBe "/files/2026/a%20b.pdf"
    Shop(_.file("")).url shouldBe "/files"
  }

  it should "carry the other parameters in its query, without the ones left to their defaults" in {
    Shop(_.products()).url shouldBe "/products"
    Shop(_.products(sort = Sort.Price)).url shouldBe "/products?sort=Price"
    Shop(_.products(tags = Seq("a", "b&c"), page = 3)).url shouldBe "/products?page=3&tags=a&tags=b%26c"
    Shop(_.products(from = Some(Day(2026, 12)))).url shouldBe "/products?from=2026-12"
    Shop(_.products(1, Sort.Name, None, Nil)).url shouldBe "/products?page=1&sort=Name"
  }

  it should "carry a case class as a parameter for each of its fields that is not at its default" in {
    Shop(_.search(Search("tea"))).url shouldBe "/search?q=tea"
    val search = Search("tea", offset = 40, sort = Some(Sort.Price))
    Shop(_.search(search)).url shouldBe "/search?q=tea&offset=40&sort=Price"
    Shop(_.search(search.copy(offset = 0))).url shouldBe "/search?q=tea&sort=Price"
  }

  it should "evaluate each value once and in the order of the call" in {
    var seen                          = List.empty[Int]
    def next[A](step: Int, value: A): A = { seen = seen :+ step; value }
    Shop(_.products(sort = next(1, Sort.Price), page = next(2, 5))).url shouldBe "/products?page=5&sort=Price"
    seen shouldBe List(1, 2)
  }

  it should "take the values of its surroundings, also inside a function" in {
    Seq(1, 2).map(number => Shop(_.product(number + 1)).url) shouldBe Seq("/products/2", "/products/3")
    Seq(1, 2).map(number => Shop(_.products(tags = Seq("a").map(tag => s"$tag$number")))).map(_.url) shouldBe
      Seq("/products?tags=a1", "/products?tags=a2")
  }

  it should "have a fragment" in {
    val address = Shop(_.products(page = 2)).withFragment("top sellers")
    address.url shouldBe "/products?page=2#top%20sellers"
    address.path shouldBe "/products"
    address shouldBe Shop(_.products(page = 2)).withFragment("top sellers")
    address should not be Shop(_.products(page = 2))
  }

  it should "refuse a value that would lead to another page" in {
    Seq("", ".", "..").foreach { text =>
      val refused = the[IllegalArgumentException] thrownBy Shop(_.tag(text))
      refused.getMessage should include("'Shop.tag' has no address for name")
    }
    an[IllegalArgumentException] should be thrownBy Shop(_.file("/evil.example"))
    an[IllegalArgumentException] should be thrownBy Shop(_.file("a/../b"))
  }

  "The routes of a contract" should "give each page the values of its address" in {
    render("/products/42")._1 should include("product 42")
    render(s"/orders/${id.toString.toUpperCase}")._1 should include(s"order $id")
    render("/tags/a%20b%2Fc%3Fd%23e%25")._1 should include("tag a b/c?d#e%")
    render("/files/2026/a%20b.pdf")._1 should include("file 2026/a b.pdf")
    render("/%C3%BCber-uns/Zo%C3%AB")._1 should include("about Zoë")
    render("/")._1 should include("home at /")
  }

  it should "read the query, and take the defaults for what it lacks" in {
    render("/products")._1 should include("products[1,Name,None,]")
    render("/products?tags=a&page=3&tags=b&sort=Price&from=2026-12&utm_source=x")._1 should
      include("products[3,Price,Some(Day(2026,12)),a+b]")
    render("/products?page=&from=")._1 should include("products[1,Name,None,]")
    render("/search?q=tea&offset=40")._1 should include("search Search(tea,40,None)")
  }

  it should "come back from every address with the values that made it" in {
    val search = Search("a&b = c+d", offset = 20, sort = Some(Sort.Price))
    render(Shop(_.search(search)).url)._1 should include("search Search(a&amp;b = c+d,20,Some(Price))")
    render(Shop(_.products(tags = Seq("ü", "+"), from = Some(Day(1, 2)))).url)._1 should
      include("products[1,Name,Some(Day(1,2)),ü++]")
  }

  it should "answer an address whose values cannot be read as one that no page has" in {
    Seq(
      "/products/abc",
      "/products/007",
      "/orders/1-1-1-1-1",
      "/products?page=abc",
      "/products?sort=Weight",
      "/products?from=soon",
      "/search",
      "/search?q=tea&offset=x",
      "/nowhere"
    ).foreach { url =>
      withClue(url)(render(url) shouldBe render("/nowhere"))
      withClue(url)(render(url)._2 shouldBe 404)
    }
  }

  it should "prefer a word to a value, whatever the order of the methods" in {
    render("/products/new")._1 should include("new product")
    render("/products/new")._1 should not include "products["
  }

  it should "stand a page inside another where the contract says so" in {
    val (html, status) = render("/products/42/reviews/7")
    html should include("products[1,Name,None,]")
    html should include("review 7 of 42")
    status shouldBe 200
    // The first content of the outer page is a page of its own at the same path.
    render("/products")._1 should include("choose a product")
    render("/products/42")._1 should not include "choose a product"
  }

  it should "give a page's failure to the page for it, a reader's too" in {
    render("/tags/broken")._2 shouldBe 500
    render("/tags/broken")._1 should include("failed: no such tag")
    render("/strict?day=x")._2 shouldBe 500
    render("/strict?day=x")._1 should include("failed: a day, not x")
  }

  it should "be ordinary routes" in {
    val routes = Shop.routes(new ShopPages)
    routes.map(_.path) shouldBe Seq(
      "/failed",
      "/files/*",
      "/not-found",
      "/orders/:id",
      "/products/new",
      "/products",
      "/search",
      "/strict",
      "/tags/:name",
      "/über-uns/:name",
      "/"
    )
    routes(5).children.map(_.path) shouldBe Seq(":id/reviews/:number", ":id", "")
    routes.find(_.path == "/not-found").map(_.status) shouldBe Some(404)
  }

  it should "come from a contract that is made of others" in {
    val pages = new Whole {
      def imprint: Page          = Future.successful(page("imprint"))
      def user(name: Name): Page = Future.successful(page(s"user ${name.text}"))
      def mine(name: Name): Page = Future.successful(page(s"mine ${name.text}"))
    }
    val routes = Whole.routes(pages)
    routes.map(_.path) shouldBe Seq("/imprint", "/users/:name", "/:name")
    Whole(_.user(new Name("ada"))).url shouldBe "/users/ada"
    Part(_.user(new Name("ada"))).url shouldBe "/users/ada"
    UiServer.renderToString()(new Router(routes, "/users/ADA")) should include("user ada")
  }

  "Links and navigation" should "take a page's address" in {
    val i18n    = I18nConfig(I18nResolver(MessageCatalog.empty), Seq(I18nLocale.En, I18nLocale.De))
    val runtime = I18nRuntime.managed(i18n, I18nLocale.De)
    val config  = RouterConfig(basePath = "/shop")
    val router  = new Router(
      Shop.routes(new ShopPages {
        override def home: Page = Future.successful(Route.component {
          routerLink(Shop(_.product(42))) { text("one") {} }
          routerLink(Shop(_.search(Search("tea"))), activeClass = "here") { text("two") {} }
          routerLink(Shop(_.home), "here") { text("three") {} }
        })
      }),
      "/shop/de",
      config
    )
    val html = UiServer.renderToString(UiServer.environment(i18n = runtime))(router)
    html should include("""href="/shop/de/products/42"""")
    html should include("""href="/shop/de/search?q=tea"""")
    html should include regex """class="[^"]*here[^"]*"[^>]*>(<!--[^>]*-->)*three|href="/shop/de"[^>]*here"""
  }
}

object PageContractSpec {

  enum Sort derives PathValue, CanEqual { case Name, Price }

  final case class Day(year: Int, month: Int)

  final case class Search(q: String, offset: Int = 0, sort: Option[Sort] = None) derives QueryValue

  final class Strict(val text: String)

  trait Shop {
    @At("/")
    def home: Page

    @At("/products")
    def products(page: Int = 1, sort: Sort = Sort.Name, from: Option[Day] = None, tags: Seq[String] = Nil): Page

    @At("/products", inside = "products")
    def noProduct: Page

    @At("/products/:id", inside = "products")
    def product(id: Int): Page

    @At("/products/:id/reviews/:number", inside = "products")
    def review(id: Int, number: Long): Page

    @At("/products/new")
    def newProduct: Page

    @At("/orders/:id")
    def order(id: UUID): Page

    @At("/tags/:name")
    def tag(name: String): Page

    @At("/über-uns/:name")
    def about(name: String): Page

    @At("/files/*path")
    def file(path: String): Page

    @At("/search")
    def search(search: Search): Page

    @At("/strict")
    def strict(day: Strict): Page

    @At("/not-found", status = 404)
    def notFound: Page

    @At(status = 500, path = "/failed")
    def failed(): Page

    /** No page: a member of the application's own. */
    def title: String = "Shop"
  }

  object Shop extends PageContract[Shop] {
    // For the contract's own use of a type, wherever a link is made.
    given PathValue[Day] = PathValue.of[Day](day => s"${day.year}-${day.month}") {
      case s"$year-$month" => for { y <- year.toIntOption; m <- month.toIntOption } yield Day(y, m)
      case _               => None
    }

    given QueryValue[Strict] = QueryValue.of[Strict]("day")(strict => Seq("day" -> strict.text)) { query =>
      query.get("day").map(text => throw new IllegalArgumentException(s"a day, not $text"))
    }
  }

  def page(content: AbstractComponent ?=> String): AbstractComponent =
    Route.component { text(content) {} }

  class ShopPages extends Shop {
    def home: Page = {
      val path = summon[RouteContext].path
      Future.successful(page(s"home at $path"))
    }

    def products(number: Int, sort: Sort, from: Option[Day], tags: Seq[String]): Page =
      Future.successful(Route.component {
        text(s"products[$number,$sort,$from,${tags.mkString("+")}]: ") {}
        routerOutlet()
      })

    def noProduct: Page                       = Future.successful(page("choose a product"))
    def product(id: Int): Page                = Future.successful(page(s"product $id"))
    def review(id: Int, number: Long): Page   = Future.successful(page(s"review $number of $id"))
    def newProduct: Page                      = Future.successful(page("new product"))
    def order(id: UUID): Page                 = Future.successful(page(s"order $id"))
    def about(name: String): Page             = Future.successful(page(s"about $name"))
    def file(path: String): Page              = Future.successful(page(s"file $path"))
    def search(search: Search): Page          = Future.successful(page(s"search $search"))
    def strict(day: Strict): Page             = Future.successful(page(s"strict ${day.text}"))
    def tag(name: String): Page               =
      if (name == "broken") throw new NoSuchElementException("no such tag")
      else Future.successful(page(s"tag $name"))

    def notFound: Page = Future.successful(page("not found"))

    def failed(): Page = {
      val failure = summon[RouteContext].failure.collect { case RouteFailure.LoadFailed(error, _) => error.getMessage }
      Future.successful(page(s"failed: ${failure.getOrElse("nothing")}"))
    }
  }

  final class Name(val text: String)

  trait Part {
    @At("/users/:name")
    def user(name: Name): Page
  }

  object Part extends PageContract[Part] {
    given PathValue[Name] = PathValue.of[Name](_.text)(text => Some(new Name(text.toLowerCase)))
  }

  trait Rest {
    @At("/imprint")
    def imprint: Page
  }

  trait Whole extends Part, Rest {
    @At("/:name")
    def mine(name: Name): Page
  }

  object Whole extends PageContract[Whole] {
    given name: PathValue[Name] = Part.given_PathValue_Name
  }
}
