package com.anjunar.scalaee.ui.forms

import com.anjunar.scalaee.ui.html.ElementComponent
import com.anjunar.scalaee.ui.browser.Rendering
import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.ui.dsl.DslLayer.render
import com.anjunar.scalaee.ui.html.EventDsl.on
import com.anjunar.scalaee.property.{Property, Subscription}
import com.anjunar.scalaee.ui.forms.Form.FormContext

/** Native textarea with the same form binding and validation lifecycle as [[Input]]. */
final class TextAreaInput(val name: String, val standalone: Boolean = false)
    extends ElementComponent,
      ValueControl[String],
      Placeholder {

  val tagName                         = "textarea"
  val valueProperty: Property[String] = Property("")

  override def compose(): Unit = {
    // The textarea's RCDATA is the value adapter's: while it hydrates, it takes the server's content as it is and the
    // element claims all of it.
    val content = claimTextAreaContent(valueProperty.get)
    // While the page hydrates, the textarea may already hold what the user typed before the client
    // took over. The server-rendered text is its default value, so a different live value is an
    // edit to keep. It is pushed once the control is registered -- earlier, the binding's initial
    // sync from the model would overwrite it.
    val hydratedEdit =
      Option.when(Rendering.isHydrating(using this))(content.value).filter(_ != content.defaultValue)

    render(this) {
      setAttribute("name", name)

      on("input") { _ =>
        if (editableProperty.get) {
          dirtyProperty.set(true)
          valueProperty.set(content.value)
        } else content.setValue(valueProperty.get)
      }
      on("focus")(_ => focusedProperty.set(true))
      on("blur") { _ =>
        focusedProperty.set(false)
        validate()
      }

      own(valueProperty.observe { value =>
        content.setValue(Option(value).getOrElse(""))
        validate()
      })
      own(editableProperty.observe { editable =>
        setProperty("readOnly", !editable)
        if (!editable) content.setValue(valueProperty.get)
      })
      own(validators.onChange(_ => validate()))
      own(dirtyProperty.observe(_ => validate()))

      if (!standalone) {
        val controller = FormContext.inject.getOrElse(
          throw new IllegalStateException(
            s"TextAreaInput '$name' requires a Form or FieldSet context."
          )
        )
        controller.register(this)
        own(Subscription.onClose(controller.unregister(this)))
      }

      hydratedEdit.foreach { value =>
        dirtyProperty.set(true)
        valueProperty.set(value)
      }
    }
  }

  override protected def setPlaceholder(value: String): Unit =
    setAttribute("placeholder", Option(value).getOrElse(""))
}

object TextAreaInput {
  export Editable.{editable, editable_=, editableProperty}

  def textAreaInput(name: String, standalone: Boolean = false)(
      body: TextAreaInput ?=> Unit = {}
  )(using AbstractComponent): TextAreaInput =
    DslLayer.child(new TextAreaInput(name, standalone))(body)
}
