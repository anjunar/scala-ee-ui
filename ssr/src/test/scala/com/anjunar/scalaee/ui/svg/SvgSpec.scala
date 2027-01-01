package com.anjunar.scalaee.ui.svg

import com.anjunar.scalaee.property.Property
import com.anjunar.scalaee.ui.browser.testkit.UiSuite
import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.html.Div
import com.anjunar.scalaee.ui.ssr.Ssr
import com.anjunar.scalaee.ui.statement.when
import com.anjunar.scalaee.ui.svg.Circle.circle
import com.anjunar.scalaee.ui.svg.G.g
import com.anjunar.scalaee.ui.svg.Line.line
import com.anjunar.scalaee.ui.svg.Path.path
import com.anjunar.scalaee.ui.svg.Rect.rect
import com.anjunar.scalaee.ui.svg.Svg.svg
import org.scalatest.flatspec.AnyFlatSpec
import org.scalatest.matchers.should.Matchers

/** SVG's elements as components (12.1), on the string backend: the same markup on Node.js and on the JVM. In which
  * namespace a browser makes them is `npm/browser-tests/test/svg.spec.mjs`.
  */
class SvgSpec extends AnyFlatSpec with Matchers with UiSuite {

  private def page(body: AbstractComponent ?=> Unit): AbstractComponent = new Div {
    override def compose(): Unit = body(using this)
  }

  "SVG's elements" should "be written with their attributes as they are named" in {
    Ssr.render(page {
      svg {
        summon[Svg].setAttribute("viewBox", "0 0 10 10")
        g {
          path { summon[Path].setAttribute("d", "M0 0L10 10") }
          rect { summon[Rect].setAttribute("width", "50%") }
          circle { summon[Circle].setAttribute("r", "2") }
          line { summon[Line].setAttribute("x2", "10") }
        }
      }
    }) shouldBe
      """<div><svg viewBox="0 0 10 10"><g><path d="M0 0L10 10"></path><rect width="50%"></rect>""" +
      """<circle r="2"></circle><line x2="10"></line></g></svg></div>"""
  }

  they should "take classes and styles as HTML's do" in {
    Ssr.render(page {
      svg {
        summon[Svg].addClass("drawing")
        summon[Svg].setStyle("color", "red")
      }
    }) shouldBe """<div><svg class="drawing" style="color: red"></svg></div>"""
  }

  they should "follow a statement" in {
    val shown     = Property(false)
    val (root, _) = Ssr.mount(page { svg { when(shown) { path() } } })
    root.collectHtml() should not include "<path"
    shown.set(true)
    root.collectHtml() should include("<path></path>")
  }

  "An application's own element of SVG" should "need its name only" in {
    final class Polygon extends SvgElement { val tagName = "polygon" }
    Ssr.render(new Polygon) shouldBe "<polygon></polygon>"
  }
}
