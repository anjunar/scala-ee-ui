package com.anjunar.scalaee.ui.html

import com.anjunar.scalaee.ui.component.{AbstractComponent, Runtime}
import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.ui.html.StyleDsl.*
import com.anjunar.scalaee.ui.ssr.{Ssr, SsrRoot}
import com.anjunar.scalaee.property.Property
import org.scalatest.flatspec.AnyFlatSpec
import org.scalatest.matchers.should.Matchers

private abstract class StyleRoot extends ElementComponent {
  val tagName: String = "main"

  // 1.x's `style` took any component, whose host it styled; here only an element has a host, as for the attributes.
  protected def content(using ElementComponent): Unit

  override def compose(): Unit =
    DslLayer.render(this) {
      content
    }
}
