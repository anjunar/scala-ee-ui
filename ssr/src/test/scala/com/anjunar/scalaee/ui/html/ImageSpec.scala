package com.anjunar.scalaee.ui.html

import com.anjunar.scalaee.ui.component.{AbstractComponent, Runtime}
import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.ui.html.Image.*
import com.anjunar.scalaee.ui.ssr.{Ssr, SsrRoot}
import com.anjunar.scalaee.property.Property
import com.anjunar.scalaee.ui.browser.testkit.UiSuite
import org.scalatest.flatspec.AnyFlatSpec
import org.scalatest.matchers.should.Matchers

class ImageSpec extends AnyFlatSpec with UiSuite with Matchers {

  "Image" should "render its native image attributes during SSR" in {
    val html = Ssr.render {
        new ImageRoot {
          override protected def content(using AbstractComponent): Unit =
            image {
              src = "/assets/profile.png"
              alt = "Profile & portrait"
              loading = "lazy"
              srcset = "/assets/profile.png 1x, /assets/profile@2x.png 2x"
              intrinsicWidth = 640
              intrinsicHeight = 480
            }
        }
    }

    html shouldBe
      "<main><img src=\"/assets/profile.png\" alt=\"Profile &amp; portrait\" loading=\"lazy\" srcset=\"/assets/profile.png 1x, /assets/profile@2x.png 2x\" width=\"640\" height=\"480\"></main>"
  }

  it should "update reactive source and alternative text without changing its structure" in {
    val source          = Property("/assets/first.png")
    val alternative     = Property("First image")
    val cursor          = new SsrRoot()
    var rendered: Image = null

    val root = Ssr.mountRoot(
      new ImageRoot {
        override protected def content(using AbstractComponent): Unit =
          rendered = image {
            src = source
            alt = alternative
          }
      },
      cursor
    )

    cursor.collectHtml() shouldBe
      "<main><img src=\"/assets/first.png\" alt=\"First image\"></main>"

    source.set("   ")
    alternative.set("Second image")

    cursor.collectHtml() shouldBe
      "<main><img alt=\"Second image\"></main>"

    val imageHost = rendered.host
    Runtime.unmount(root)
    source.set("/assets/ignored.png")
    alternative.set("Ignored")

    imageHost.attribute("src") shouldBe None
    imageHost.attribute("alt") shouldBe Some("Second image")
  }
}
