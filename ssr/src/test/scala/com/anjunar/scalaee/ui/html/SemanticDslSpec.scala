package com.anjunar.scalaee.ui.html

import com.anjunar.scalaee.ui.browser.testkit.UiSuite
import org.scalatest.flatspec.AnyFlatSpec
import org.scalatest.matchers.should.Matchers
import com.anjunar.scalaee.ui.component.{AbstractComponent, Runtime}
import com.anjunar.scalaee.ui.html.AttributeDsl.{ariaLabel, ariaLabel_=, title, title_=}
import com.anjunar.scalaee.ui.dsl.DslLayer.render
import com.anjunar.scalaee.ui.html.FigCaption.figcaption
import com.anjunar.scalaee.ui.html.Figure.figure
import com.anjunar.scalaee.ui.html.Footer.footer
import com.anjunar.scalaee.ui.html.Header.header
import com.anjunar.scalaee.ui.html.Image.*
import com.anjunar.scalaee.ui.html.Iframe.{iframe, src as frameSrc, src_= as frameSrc_=, allowFullscreen, allowFullscreen_=}
import com.anjunar.scalaee.ui.html.Li.li
import com.anjunar.scalaee.ui.html.Main.main
import com.anjunar.scalaee.ui.html.Nav.nav
import com.anjunar.scalaee.ui.html.Section.section
import com.anjunar.scalaee.ui.html.Ul.ul
import com.anjunar.scalaee.ui.html.TextComponent.text
import com.anjunar.scalaee.ui.ssr.{Ssr, SsrRoot}

class SemanticDslSpec extends AnyFlatSpec with UiSuite with Matchers {
  "Semantic layout DSL" should "compose typed landmarks, lists and media in SSR" in {
    val cursor = new SsrRoot()
    val root   = Ssr.mountRoot(
      new ElementComponent {
        val tagName = "div"

        override def compose(): Unit =
          render(this) {
            header {
              nav {
                ariaLabel = "Primary"
                ul {
                  li { text("Home") {} }
                }
              }
            }
            main {
              section {
                figure {
                  image {
                    src = "/cover.jpg"
                    alt = "Cover"
                    intrinsicWidth = 354
                    intrinsicHeight = 354
                    decoding = "async"
                  }
                  figcaption { text("Cover art") {} }
                }
              }
              iframe {
                frameSrc = "https://example.com/player"
                title = "Player"
                allowFullscreen = true
              }
            }
            footer { text("End") {} }
          }
      },
      cursor
    )

    val html = cursor.collectHtml()
    html should include("<header><nav aria-label=\"Primary\"><ul><li>Home</li></ul></nav></header>")
    html should include(
      "<main><section><figure><img src=\"/cover.jpg\" alt=\"Cover\" width=\"354\" height=\"354\" decoding=\"async\">"
    )
    html should include("<figcaption>Cover art</figcaption></figure></section>")
    html should include(
      "<iframe src=\"https://example.com/player\" title=\"Player\" allowfullscreen=\"true\"></iframe>"
    )
    html should endWith("<footer>End</footer></div>")

    Runtime.unmount(root)
  }
}
