package com.anjunar.scalaee.ui.ssr

import com.anjunar.scalaee.ui.component.{AbstractCustomComponent, Runtime}
import com.anjunar.scalaee.ui.dsl.DslLayer.render
import com.anjunar.scalaee.ui.html.ElementComponent
import com.anjunar.scalaee.ui.html.Span.span
import com.anjunar.scalaee.ui.html.TextComponent.text
import org.scalatest.flatspec.AnyFlatSpec
import org.scalatest.matchers.should.Matchers

/** 1.1.7's `tagName = ""` was a component without an element of its own (`isVirtual`). Ported as an `ElementComponent`
  * it rendered `<>` on the server, and the browser's `createElement` refused it (the editor's Markdown preview in the
  * ember pilot, UI8). The name is checked where the node is made, with the way out in the message.
  */
class ElementNameSpec extends AnyFlatSpec with Matchers {

  private final class Empty extends ElementComponent {
    val tagName = ""
  }

  private final class Fragment extends AbstractCustomComponent {
    override def compose(): Unit = render(this) {
      span { text("a") {} }
      span { text("b") {} }
    }
  }

  private final class Box extends ElementComponent {
    val tagName                  = "div"
    override def compose(): Unit = render(this) { Runtime.mount(new Fragment(), this) }
  }

  "An element component with an empty tagName" should "be refused with the way out" in {
    val failure = the[IllegalStateException] thrownBy Ssr.render(new Empty())
    failure.getMessage should include("empty tagName")
    failure.getMessage should include("AbstractCustomComponent")
  }

  "A component without an element of its own" should "render its children into its parent's, between its markers" in {
    Ssr.render(new Box()) shouldBe
      "<div><!--ui:Fragment:start--><span>a</span><span>b</span><!--ui:Fragment:end--></div>"
  }
}
