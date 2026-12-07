package com.anjunar.scalaee.ui.html

import com.anjunar.scalaee.ui.component.{AbstractComponent, Runtime}
import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.ui.html.Image.*
import com.anjunar.scalaee.ui.ssr.{Ssr, SsrRoot}
import com.anjunar.scalaee.property.Property
import org.scalatest.flatspec.AnyFlatSpec
import org.scalatest.matchers.should.Matchers

private abstract class ImageRoot extends ElementComponent {
  val tagName: String = "main"

  protected def content(using AbstractComponent): Unit

  override def compose(): Unit =
    DslLayer.render(this) {
      content
    }
}
