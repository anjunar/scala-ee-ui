package com.anjunar.scalaee.ui.control

import com.anjunar.scalaee.ui.html.ElementComponent
import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.ui.browser.{RequestContext, RequestHeaders}

/** Root component for crawl tests of virtualizing controls.
  *
  * The root supplies the request context needed to resolve the crawl cookie without pulling a
  * router into the control tests.
  */
abstract class CrawlTestRoot(
    cookieHeader: Option[String] = None
) extends ElementComponent {

  override val tagName: String = "main"

  protected def content(using AbstractComponent): Unit

  override def compose(): Unit = {
    RequestContext.provide(
      RequestContext(
        RequestHeaders(
          cookieHeader.fold(Map.empty[String, Vector[String]]) { cookie =>
            Map("cookie" -> Vector(cookie))
          }
        )
      )
    )(using this)

    DslLayer.render(this) {
      content
    }
  }
}
