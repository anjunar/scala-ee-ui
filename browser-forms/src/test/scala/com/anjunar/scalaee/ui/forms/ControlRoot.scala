package com.anjunar.scalaee.ui.forms

import com.anjunar.scalaee.ui.html.ElementComponent
import com.anjunar.scalaee.ui.ssr.{SsrRoot, UiServer}
import org.scalatest.flatspec.AnyFlatSpec
import org.scalatest.matchers.should.Matchers
import com.anjunar.scalaee.ui.component.{AbstractComponent, Runtime}
import com.anjunar.scalaee.ui.dsl.DslLayer.render
import com.anjunar.scalaee.property.Property
import com.anjunar.scalaee.ui.forms.validators.NotBlankValidator

private abstract class ControlRoot extends ElementComponent {
  val tagName = "div"
  protected def content(using AbstractComponent): Unit

  override def compose(): Unit =
    render(this) { content }
}
