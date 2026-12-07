package com.anjunar.scalaee.ui.forms

import com.anjunar.scalaee.ui.ssr.{SsrRoot, UiServer}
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

private final class Address(
    @(NotBlank @field)("Street is required")
    var street: Property[String] = Property("")
)

private object Address {
  def apply(): Address = new Address()
}
