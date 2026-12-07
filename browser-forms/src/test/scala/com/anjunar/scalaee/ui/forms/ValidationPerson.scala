package com.anjunar.scalaee.ui.forms

import com.anjunar.scalaee.ui.ssr.{SsrRoot, UiServer}
import org.scalatest.funsuite.AnyFunSuite
import com.anjunar.scalaee.ui.component.{AbstractComponent, Runtime}
import com.anjunar.scalaee.ui.dsl.DslLayer.render
import com.anjunar.scalaee.ui.i18n.{I18n, I18nLocale, I18nResolver, I18nRuntime, MessageCatalog, i18n}
import com.anjunar.scalaee.property.Property
import com.anjunar.scalaee.ui.forms.Form.form
import com.anjunar.scalaee.ui.forms.Input.input
import com.anjunar.scalaee.ui.forms.InputContainer.inputContainer
import com.anjunar.scalaee.ui.forms.SubForm.subForm
import com.anjunar.scalaee.ui.forms.validators.*

import scala.annotation.meta.field

class ValidationPerson {
  @(NotBlank @field)(message = "Name is required")
  val name: Property[String]               = Property("")
  val contact: Property[ValidationContact] = Property(new ValidationContact)
}
