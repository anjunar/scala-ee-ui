package com.anjunar.scalaee.ui.html

import com.anjunar.scalaee.ui.component.{AbstractComponent, Runtime}
import com.anjunar.scalaee.ui.html.StyleDsl.*
import com.anjunar.scalaee.ui.ssr.{Ssr, SsrRoot}
import com.anjunar.scalaee.property.Property
import com.anjunar.scalaee.ui.browser.testkit.UiSuite
import org.scalatest.flatspec.AnyFlatSpec
import org.scalatest.matchers.should.Matchers

class StyleDslSpec extends AnyFlatSpec with UiSuite with Matchers {

  "StyleDsl" should "set a property it does not name without a change to scalajs-ui-core" in {
    val html = Ssr.render {
        new StyleRoot {
          override protected def content(using ElementComponent): Unit =
            style {
              css("aspect-ratio", "16 / 9")
              css("scroll-margin-block", "2rem")
            }
        }
    }

    html shouldBe "<main style=\"aspect-ratio: 16 / 9; scroll-margin-block: 2rem\"></main>"
  }

  it should "bind an unnamed property to a reactive value" in {
    val ratio  = Property("16 / 9")
    val cursor = new SsrRoot()

    val root = Ssr.mountRoot(
      new StyleRoot {
        override protected def content(using ElementComponent): Unit =
          style {
            css("aspect-ratio", ratio)
          }
      },
      cursor
    )

    cursor.collectHtml() shouldBe "<main style=\"aspect-ratio: 16 / 9\"></main>"

    ratio.set("4 / 3")
    cursor.collectHtml() shouldBe "<main style=\"aspect-ratio: 4 / 3\"></main>"

    Runtime.unmount(root)
    ratio.set("1 / 1")
  }

  it should "accept a reactive value for every named property, not only a chosen few" in {
    val paddingValue = Property("4px")
    val cursor       = new SsrRoot()

    Ssr.mountRoot(
      new StyleRoot {
        override protected def content(using ElementComponent): Unit =
          style {
            padding = paddingValue
          }
      },
      cursor
    )

    cursor.collectHtml() shouldBe "<main style=\"padding: 4px\"></main>"

    paddingValue.set("8px")
    cursor.collectHtml() shouldBe "<main style=\"padding: 8px\"></main>"
  }

  it should "escape the inline style like any other attribute" in {
    val html = Ssr.render {
        new StyleRoot {
          override protected def content(using ElementComponent): Unit =
            style {
              css("font-family", "\"Inter\", sans-serif")
              css("background-image", "url(/a?x=1&y=2)")
            }
        }
    }

    // Unescaped, the quote would end the attribute after `font-family: ` and the client would read
    // back a different value than the server set.
    html shouldBe "<main style=\"font-family: &quot;Inter&quot;, sans-serif; " +
      "background-image: url(/a?x=1&amp;y=2)\"></main>"
  }

  it should "remove a property by its CSS name" in {
    val html = Ssr.render {
        new StyleRoot {
          override protected def content(using ElementComponent): Unit =
            style {
              css("aspect-ratio", "16 / 9")
              width = "10px"
              clearCss("aspect-ratio")
            }
        }
    }

    html shouldBe "<main style=\"width: 10px\"></main>"
  }

  it should "read back the inline value it set, through the name and through css" in {
    var namedRead   = "unset"
    var genericRead = "unset"
    var missingRead = "unset"

    Ssr.render {
        new StyleRoot {
          override protected def content(using ElementComponent): Unit =
            style {
              width = "240px"
              css("aspect-ratio", "16 / 9")

              namedRead = width
              genericRead = css("aspect-ratio")
              missingRead = height
            }
        }
    }

    namedRead shouldBe "240px"
    genericRead shouldBe "16 / 9"
    missingRead shouldBe ""
  }
}
