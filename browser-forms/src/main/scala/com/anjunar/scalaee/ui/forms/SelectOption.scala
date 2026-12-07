package com.anjunar.scalaee.ui.forms

import scala.scalajs.js
import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.ui.dsl.DslLayer.{child, render}
import com.anjunar.scalaee.ui.html.EventDsl.on
import com.anjunar.scalaee.ui.html.TextComponent.text
import com.anjunar.scalaee.ui.html.OptionElement
import com.anjunar.scalaee.property.{Property, ReadOnlyProperty}
import com.anjunar.scalaee.ui.text.TextValue
import com.anjunar.scalaee.ui.forms.Form.FormContext

/** One native select option; the label may change with the current locale. */
final case class SelectOption(value: String, label: ReadOnlyProperty[String])

object SelectOption {
  def apply[T](value: String, label: T)(using TextValue[T], AbstractComponent): SelectOption =
    new SelectOption(value, TextValue.asReadOnlyProperty(label))
}
