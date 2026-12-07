package com.anjunar.scalaee.ui.html

import com.anjunar.scalaee.property.{Property, ReadOnlyProperty}
import com.anjunar.scalaee.ui.component.{AbstractComponent, Runtime}
import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.ui.text.TextValue

class Button extends ElementComponent {
  val tagName = "button"

  private val labelProperty = Property("")

  def buttonType(value: String): Unit =
    setAttribute("type", value)

  def label(value: String): Unit =
    labelProperty.set(Option(value).getOrElse(""))

  def label(value: ReadOnlyProperty[String]): Unit =
    own(value.observe(labelProperty.set))

  def disabled: Boolean =
    attribute("disabled").isDefined

  def disabled_=(value: Boolean): Unit =
    if (value) {
      setAttribute("disabled", "")
      setAttribute("aria-disabled", "true")
    } else {
      removeAttribute("disabled")
      setAttribute("aria-disabled", "false")
    }

  def disabled_=(value: ReadOnlyProperty[Boolean]): Unit =
    own(value.observe(disabled_=))

  override def compose(): Unit =
    Runtime.mount(TextComponent.bind(labelProperty), this)
}

object Button {
  def button[T](
      label: T
  )(body: Button ?=> Unit = {})(using
      AbstractComponent,
      TextValue[T]
  ): Button = {
    DslLayer.child(new Button()) {
      label_=(label)
      body
    }
  }

  def buttonType(value: String)(using button: Button): Unit =
    button.buttonType(value)

  def label_=(value: String)(using button: Button): Unit =
    button.label(value)

  def label_=(value: ReadOnlyProperty[String])(using button: Button): Unit =
    button.label(value)

  def label_=[T](value: T)(using
      button: Button,
      textValue: TextValue[T],
      component: AbstractComponent
  ): Unit =
    TextValue.applyTo(value)(button.label)(using textValue, button)

  def disabled(using button: Button): Boolean =
    button.disabled

  def disabled_=(value: Boolean)(using button: Button): Unit =
    button.disabled = value

  def disabled_=(value: ReadOnlyProperty[Boolean])(using button: Button): Unit =
    button.disabled = value
}
