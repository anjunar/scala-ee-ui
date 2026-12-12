package com.anjunar.scalaee.ui.ssr

import org.scalatest.flatspec.AnyFlatSpec
import org.scalatest.matchers.should.Matchers

/** The server writes what the browser's DOM would take, and nothing else (the security review's UI-2). */
class ChecksSpec extends AnyFlatSpec with Matchers {

  private def styled(declarations: (String, String)*): String = {
    val element = new SsrHostElement("p")
    declarations.foreach((name, value) => element.setStyle(name, value))
    element.renderHtml()
  }

  "An element's name" should "be refused where markup could not carry it" in {
    for (name <- Seq("a b", "a>", "p onclick=x", "a/b", "1a", " ", "-x", "<b", "a\"", "a\u0000", "a\n"))
      withClue(name) { an[IllegalArgumentException] should be thrownBy new SsrHostElement(name) }
    for (name <- Seq("p", "H1", "my-element", "svg:rect", "x-ä", "foreignObject"))
      new SsrHostElement(name).renderHtml() should startWith(s"<$name>")
  }

  "An attribute's name" should "be refused where the DOM throws" in {
    val element = new SsrHostElement("p")
    for (name <- Seq("", "a b", "x onclick", "a=b", "a>", "a/", "a\"", "a'", "a<", "a\t", "a\u0000"))
      withClue(name) { an[IllegalArgumentException] should be thrownBy element.setAttribute(name, "v") }
    for (name <- Seq("id", "data-a.b", "xlink:href", "aria-label", "viewBox")) element.setAttribute(name, "v")
    element.renderHtml() shouldBe """<p id="v" data-a.b="v" xlink:href="v" aria-label="v" viewBox="v"></p>"""
  }

  "A style value" should "be ignored where it is more than one declaration's value" in {
    for (
      value <- Seq(
        "red; background: url(https://evil.example)",
        "red;",
        "red}",
        "url(a",
        "url(a;b",
        "calc(1px",
        "\"a",
        "'a\nb'",
        "red /* open",
        "a\\",
        "(]",
        "blurl(a;b) ; c"
      )
    )
      withClue(value) { styled("color" -> value) shouldBe "<p></p>" }
  }

  it should "go out where it is one" in {
    for (
      value <- Seq(
        "red",
        "calc((1px + 2%) * 3)",
        "url(data:image/png;base64,iVBORw0KGgo=)",
        "URL( data:image/svg+xml;utf8,x )",
        "no-repeat url('a;b.png') 50% / cover",
        "\"a;b\\\"c\", serif",
        "1px/2px /* a; b */ solid",
        "[full-start] 1fr [full-end]",
        "{a: b; c: d}",
        "var(--x, a)"
      )
    )
      withClue(value) { styled("--a" -> value) should include(value.replace("\"", "&quot;")) }
  }

  it should "leave what was set before, as the browser does" in {
    styled("color" -> "red", "color" -> "blue; x: y", "x: y; color" -> "green", "margin" -> "0") shouldBe
      """<p style="color: red; margin: 0"></p>"""
  }

  "A comment" should "not end before its end" in {
    def comment(text: String): String = new SsrCommentNode(text).renderHtml()
    comment("a") shouldBe "<!--a-->"
    comment("a-b") shouldBe "<!--a-b-->"
    for (text <- Seq("-->x", "--->x", "---->x", ">x", "->x", "--!>x", "a--b", "-", "--")) withClue(text) {
      val html = comment(text)
      // What the parser takes as the end: the first of `-->`, `--!>`, and at once `>` or `->`.
      val inside = html.stripPrefix("<!--")
      inside should not startWith ">"
      inside should not startWith "->"
      inside.indexOf("-->") shouldBe inside.length - 3
      inside should not include "--!>"
    }
  }
}
