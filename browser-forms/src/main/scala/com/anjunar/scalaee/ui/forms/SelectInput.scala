package com.anjunar.scalaee.ui.forms

import com.anjunar.scalaee.ui.html.ElementComponent
import scala.scalajs.js
import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.ui.dsl.DslLayer.{child, render}
import com.anjunar.scalaee.ui.html.EventDsl.on
import com.anjunar.scalaee.ui.html.TextComponent.text
import com.anjunar.scalaee.ui.html.OptionElement
import com.anjunar.scalaee.property.{Property, ReadOnlyProperty, Subscription}
import com.anjunar.scalaee.ui.text.TextValue
import com.anjunar.scalaee.ui.forms.Form.FormContext

/** Native single-select control participating in form binding and validation. */
final class SelectInput(
    val name: String,
    val options: Seq[SelectOption],
    val standalone: Boolean = false
) extends ElementComponent,
      ValueControl[String] {

  val tagName                         = "select"
  val valueProperty: Property[String] = Property("")

  override def compose(): Unit =
    render(this) {
      setAttribute("name", name)
      options.foreach { choice =>
        val option = OptionElement.option(choice.value, valueProperty.get == choice.value) {
          text(choice.label) {}
        }
        option.own(
          valueProperty.observe(value => option.selected_=(value == choice.value))
        )
      }

      def read(): Unit = {
        if (editableProperty.get) {
          dirtyProperty.set(true)
          val next = property[js.Any]("value")
            .filter(value => value != null && !js.isUndefined(value))
            .map(_.toString)
            .getOrElse("")
          valueProperty.set(next)
        } else setProperty("value", valueProperty.get)
      }
      on("input")(_ => read())
      on("change")(_ => read())
      on("focus")(_ => focusedProperty.set(true))
      on("blur") { _ =>
        focusedProperty.set(false)
        validate()
      }

      own(valueProperty.observe { value =>
        setProperty("value", Option(value).getOrElse(""))
        validate()
      })
      own(editableProperty.observe { editable =>
        setProperty("disabled", !editable)
        if (!editable) setProperty("value", valueProperty.get)
      })
      own(validators.onChange(_ => validate()))
      own(dirtyProperty.observe(_ => validate()))

      if (!standalone) {
        val controller = FormContext.inject.getOrElse(
          throw new IllegalStateException(
            s"SelectInput '$name' requires a Form or FieldSet context."
          )
        )
        controller.register(this)
        own(Subscription.onClose(controller.unregister(this)))
      }
    }
}

object SelectInput {
  export Editable.{editable, editable_=, editableProperty}

  def selectInput(name: String, options: Seq[SelectOption], standalone: Boolean = false)(
      body: SelectInput ?=> Unit = {}
  )(using AbstractComponent): SelectInput =
    DslLayer.child(new SelectInput(name, options, standalone))(body)
}
