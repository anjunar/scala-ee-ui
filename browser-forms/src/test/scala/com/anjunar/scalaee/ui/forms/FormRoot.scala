package com.anjunar.scalaee.ui.forms

import com.anjunar.scalaee.ui.html.ElementComponent
import com.anjunar.scalaee.ui.component.{AbstractComponent, Runtime}
import com.anjunar.scalaee.ui.dsl.DslLayer.render
import com.anjunar.scalaee.ui.html.TextComponent
import com.anjunar.scalaee.property.{ListProperty, Property}
import com.anjunar.scalaee.ui.forms.ArrayForm.*
import com.anjunar.scalaee.ui.forms.Form.form
import com.anjunar.scalaee.ui.forms.Input.input
import com.anjunar.scalaee.ui.forms.InputContainer.inputContainer
import com.anjunar.scalaee.ui.forms.SubForm.subForm
import com.anjunar.scalaee.ui.forms.validators.{NotBlank, NotBlankValidator}
import org.scalatest.flatspec.AnyFlatSpec
import org.scalatest.matchers.should.Matchers

import scala.annotation.meta.field

private final class FormRoot(body: AbstractComponent ?=> Unit)
    extends ElementComponent {
  val tagName = "div"

  override def compose(): Unit =
    render(this)(body)
}
