package com.anjunar.scalaee.ui.ssr

import com.anjunar.scalaee.property.Property
import com.anjunar.scalaee.ui.browser.testkit.UiSuite
import com.anjunar.scalaee.ui.dsl.DslLayer.render
import com.anjunar.scalaee.ui.html.Div.div
import com.anjunar.scalaee.ui.html.ElementComponent
import com.anjunar.scalaee.ui.html.TextComponent.text
import org.scalatest.flatspec.AnyFlatSpec
import org.scalatest.matchers.should.Matchers

private final class TextRoot(message: Property[String]) extends ElementComponent {
  val tagName = "main"

  override def compose(): Unit =
    render(this) {
      div {
        text(message) {}
      }
    }
}

/** An empty text node serializes to nothing, so a browser parses no node where the client tree has
  * one and hydration fails with "There is no further DOM node". It cost the demo's forms route its
  * hydration: `InputContainer` renders a bound text for the error message, which is empty until a
  * validator fires.
  */
class SsrTextNodeSpec extends AnyFlatSpec with UiSuite with Matchers {

  "An empty text node" should "leave an anchor in the server-rendered HTML" in {
    val html = Ssr.render(
      new TextRoot(Property(""))
    )

    html shouldBe "<main><div><!--ui:text--></div></main>"
  }

  it should "leave the anchor when a bound text becomes empty again" in {
    val message   = Property("Required")
    val (root, _) = Ssr.mount(new TextRoot(message))

    root.collectHtml() shouldBe "<main><div>Required</div></main>"

    message.set("")
    root.collectHtml() shouldBe "<main><div><!--ui:text--></div></main>"
  }

  it should "not anchor a text that carries content" in {
    val html = Ssr.render(
      new TextRoot(Property("Ada & Grace"))
    )

    html shouldBe "<main><div>Ada &amp; Grace</div></main>"
  }
}
