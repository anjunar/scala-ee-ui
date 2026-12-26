package com.anjunar.scalaee.ui.ssr

import com.anjunar.scalaee.ui.browser.EventRule
import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.dsl.DslLayer.render
import com.anjunar.scalaee.ui.html.Button.button
import com.anjunar.scalaee.ui.html.Div.div
import com.anjunar.scalaee.ui.html.EventDsl.{declare, on, onClick}
import com.anjunar.scalaee.ui.html.ElementComponent
import com.anjunar.scalaee.ui.html.Island.island
import org.scalatest.flatspec.AnyFlatSpec
import org.scalatest.matchers.should.Matchers

/** What a server render says at an island's element of the events that the page listens for (ARCHITECTURE 16.8). */
class IslandMarkSpec extends AnyFlatSpec with Matchers {

  private def html(body: AbstractComponent ?=> Unit): String = Ssr.render(new ElementComponent {
    val tagName                  = "main"
    override def compose(): Unit = render(this)(body)
  })

  /** The island's opening tag, wherever it is. */
  private def tag(body: AbstractComponent ?=> Unit): String =
    "<copy-code[^>]*>".r.findFirstIn(html(body)).getOrElse("")

  "An island in a server render" should "say that the page listens to it, or to something of its own in it" in {
    tag(island("copy-code") { on("copied")(_ => ()) }) shouldBe """<copy-code data-ui-hears="*">"""
    tag(island("copy-code") { button("Copy") { onClick(_ => ()) } }) shouldBe """<copy-code data-ui-hears="*">"""
  }

  it should "name what is listened for around it, once" in {
    tag {
      div {
        on("submit")(_ => ())
        div {
          onClick(_ => ())
          on("click", EventRule.any)(_ => ())
          island("copy-code") {}
        }
      }
    } shouldBe """<copy-code data-ui-hears="click submit">"""
  }

  it should "have no mark where nobody listens, or the browser does by itself what is to be done" in {
    tag(island("copy-code") {}) shouldBe "<copy-code>"
    tag(div { declare("submit", EventRule.prevent); island("copy-code") {} }) shouldBe "<copy-code>"
  }

  "Any other element" should "have no such mark" in {
    html(div { onClick(_ => ()) }) shouldBe "<main><div></div></main>"
  }
}
