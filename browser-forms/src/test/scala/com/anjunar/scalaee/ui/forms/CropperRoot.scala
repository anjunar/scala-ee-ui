package com.anjunar.scalaee.ui.forms

import com.anjunar.scalaee.ui.ssr.{SsrRoot, UiServer}
import com.anjunar.scalaee.ui.html.ElementComponent
import com.anjunar.scalaee.ui.component.{AbstractComponent, Runtime}
import com.anjunar.scalaee.ui.dsl.DslLayer.render
import com.anjunar.scalaee.property.Property
import com.anjunar.scalaee.ui.forms.ImageCropper.*
import com.anjunar.scalaee.ui.viewport.Viewport
import com.anjunar.scalaee.ui.viewport.Viewport.viewport
import org.scalatest.flatspec.AnyFlatSpec
import org.scalatest.matchers.should.Matchers

private abstract class CropperRoot extends ElementComponent {
  override val tagName: String = "main"
  protected def content(using AbstractComponent): Unit

  override def compose(): Unit =
    render(this) {
      content
    }
}
