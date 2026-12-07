package com.anjunar.scalaee.ui.forms

import com.anjunar.scalaee.ui.html.ElementComponent
import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.ui.dsl.DslLayer.render
import com.anjunar.scalaee.ui.html.EventDsl.on
import com.anjunar.scalaee.property.{Property, Subscription}
import com.anjunar.scalaee.ui.forms.Form.FormContext

/** Native checkbox with a Boolean value, form registration and validation state. */
final class CheckboxInput(val name: String, val standalone: Boolean = false)
    extends ElementComponent,
      ValueControl[Boolean] {

  val tagName                          = "input"
  val valueProperty: Property[Boolean] = Property(false)

  override def compose(): Unit =
    render(this) {
      setAttribute("type", "checkbox")
      setAttribute("name", name)
      on("change") { _ =>
        if (editableProperty.get) {
          dirtyProperty.set(true)
          valueProperty.set(property[Boolean]("checked").getOrElse(false))
        } else setProperty("checked", valueProperty.get)
      }
      on("focus")(_ => focusedProperty.set(true))
      on("blur") { _ =>
        focusedProperty.set(false)
        validate()
      }

      own(valueProperty.observe { value =>
        setProperty("checked", value)
        validate()
      })
      own(editableProperty.observe { editable =>
        setProperty("disabled", !editable)
        if (!editable) setProperty("checked", valueProperty.get)
      })
      own(validators.onChange(_ => validate()))
      own(dirtyProperty.observe(_ => validate()))

      if (!standalone) {
        val controller = FormContext.inject.getOrElse(
          throw new IllegalStateException(
            s"CheckboxInput '$name' requires a Form or FieldSet context."
          )
        )
        controller.register(this)
        own(Subscription.onClose(controller.unregister(this)))
      }
    }
}

object CheckboxInput {
  export Editable.{editable, editable_=, editableProperty}

  def checkboxInput(name: String, standalone: Boolean = false)(
      body: CheckboxInput ?=> Unit = {}
  )(using AbstractComponent): CheckboxInput =
    DslLayer.child(new CheckboxInput(name, standalone))(body)
}
