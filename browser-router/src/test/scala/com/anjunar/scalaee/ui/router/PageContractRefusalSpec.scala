package com.anjunar.scalaee.ui.router

import com.anjunar.scalaee.ui.component.AbstractComponent
import org.scalatest.flatspec.AnyFlatSpec
import org.scalatest.matchers.should.Matchers

import scala.compiletime.testing.{Error, typeCheckErrors}
import scala.concurrent.Future

/** What does not compile: a link to no page, a value that is missing or of another type, a contract with a mistake. */
class PageContractRefusalSpec extends AnyFlatSpec with Matchers {
  import PageContractRefusalSpec.*

  private def refused(errors: List[Error])(message: String): Unit =
    withClue(errors.map(_.message).mkString("\n")) {
      errors should not be empty
      errors.map(_.message).mkString("\n") should include(message)
    }

  "A link" should "compile to a page that is there" in {
    typeCheckErrors("Pages(_.post(\"a\"))") shouldBe Nil
    typeCheckErrors("Pages(_.posts())") shouldBe Nil
    typeCheckErrors("Pages(_.posts(page = 2))") shouldBe Nil
  }

  it should "not compile to one that is not" in {
    refused(typeCheckErrors("Pages(_.article(\"a\"))"))("value article is not a member of")
  }

  it should "not compile with a value missing, too many or of another type" in {
    refused(typeCheckErrors("Pages(_.post())"))("missing argument for parameter slug")
    refused(typeCheckErrors("Pages(_.post)"))("Found")
    refused(typeCheckErrors("Pages(_.post(42))"))("Required: String")
    refused(typeCheckErrors("Pages(_.post(\"a\", \"b\"))"))("Required: String")
    refused(typeCheckErrors("Pages(_.posts(page = \"2\"))"))("Required: Int")
    refused(typeCheckErrors("Pages(_.posts(pag = 2))"))("does not have a parameter pag")
  }

  it should "not compile to something that is no page" in {
    refused(typeCheckErrors("Pages(_.title)"))("Found")
    refused(typeCheckErrors("Pages(_.unaddressed)"))("Pages.unaddressed: the method is no page, it lacks @At")
    refused(typeCheckErrors("Pages(pages => pages.post(pages.title))"))("An address is a call of one page of Pages")
    refused(typeCheckErrors("Pages(_ => other)"))("An address is a call of one page of Pages")
  }

  "An implementation" should "not compile without one of the pages" in {
    refused(typeCheckErrors("""
      Good.routes(new Good { def posts(page: Int): Page = other })
    """))("post")
    typeCheckErrors("""
      Good.routes(new Good { def posts(page: Int): Page = other; def post(slug: String): Page = other })
    """) shouldBe Nil
  }

  "A contract" should "not compile with a mistake" in {
    refused(typeCheckErrors("""
      trait T { @At("/a/:id") def a(name: String): Page }
      object T extends PageContract[T]
    """))("T.a: the path /a/:id has :id, and the method has no parameter of that name.")
    refused(typeCheckErrors("""
      trait T { @At("/a") def a: Page; def b: Page }
      object T extends PageContract[T]
    """))("The page T.b has no address")
    refused(typeCheckErrors("""
      trait T { @At("/a/:id") def a(id: Int): Page; @At("/a/:name") def b(name: String): Page }
      object T extends PageContract[T]
    """))("have the same address: /a/:id and /a/:name fit the same paths.")
    refused(typeCheckErrors("""
      trait T { @At("/a/:id") def a(id: java.net.URI): Page }
      object T extends PageContract[T]
    """))("T.a: a path cannot carry id: java.net.URI. It needs a given PathValue[java.net.URI]")
    refused(typeCheckErrors("""
      trait T { @At("/a") def a(id: java.net.URI): Page }
      object T extends PageContract[T]
    """))("T.a: a query cannot carry id: java.net.URI, and the path /a does not name it.")
    refused(typeCheckErrors("""
      trait T { @At("/a") def a: Page; @At("/b/c", inside = "a") def c: Page }
      object T extends PageContract[T]
    """))("T.c stands inside T.a, so its path has to begin with /a; it is /b/c.")
    refused(typeCheckErrors("""
      trait T { @At("/a") def a: Page; @At("/a/c", inside = "b") def c: Page }
      object T extends PageContract[T]
    """))("T.c stands inside \"b\", which is no other page of T.")
    refused(typeCheckErrors("""
      trait T { @At("/a/:id") def a(id: Int = 1): Page }
      object T extends PageContract[T]
    """))("T.a: id is part of the path /a/:id, so it has no default.")
    refused(typeCheckErrors("""
      trait T { @At("/a/:id") def a(id: Int)(page: Int): Page }
      object T extends PageContract[T]
    """))("T.a: a page has one list of parameters.")
    refused(typeCheckErrors("""
      trait T { @At("/a", status = 302) def a: Page }
      object T extends PageContract[T]
    """))("a page answers with 200, an error page with a 4xx or 5xx, not with 302.")
    refused(typeCheckErrors("""
      trait T { def title: String }
      object T extends PageContract[T]
    """))("T has no page")
  }

  it should "not compile with a path that is no plain one" in {
    refused(typeCheckErrors("""
      trait T { @At("a") def a: Page }
      object T extends PageContract[T]
    """))("the path \"a\" has to begin with /.")
    refused(typeCheckErrors("""
      trait T { @At("/a/") def a: Page }
      object T extends PageContract[T]
    """))("has an empty segment")
    refused(typeCheckErrors("""
      trait T { @At("/a%20b") def a: Page }
      object T extends PageContract[T]
    """))("is written as it reads")
    refused(typeCheckErrors("""
      trait T { @At("/*rest/a") def a(rest: String): Page }
      object T extends PageContract[T]
    """))("*rest is the rest of the path and stands last.")
    refused(typeCheckErrors("""
      trait T { @At("/:a/:a") def a(a: String): Page }
      object T extends PageContract[T]
    """))("has a twice.")
  }

  "QueryValue" should "not be derived for a class with a field that no query carries" in {
    refused(typeCheckErrors("final case class Q(at: java.net.URI) derives QueryValue"))(
      "The field at of Q cannot stand in a query"
    )
    refused(typeCheckErrors("final class Q(val at: String) derives QueryValue"))("QueryValue is derived for a case class")
  }
}

object PageContractRefusalSpec {

  trait Good {
    @At("/")
    def posts(page: Int = 1): Page

    @At("/posts/:slug")
    def post(slug: String): Page
  }

  object Good extends PageContract[Good]

  trait Pages extends Good {
    def title: String
    def unaddressed: Page = post("a")
  }

  object Pages extends PageContract[Pages]

  def other(using RouteContext): Future[AbstractComponent] =
    Future.successful(Route.component {})
}
