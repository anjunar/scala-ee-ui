package com.anjunar.scalaee.ui.forms

import com.anjunar.scalaee.property.path.PropertyPath
import com.anjunar.scalaee.property.{Property, ReadOnlyProperty}
import com.anjunar.scalaee.reflection.TypeToken
import com.anjunar.scalaee.ui.browser.Rendering
import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.ui.dsl.DslLayer.render
import com.anjunar.scalaee.ui.html.ElementComponent
import com.anjunar.scalaee.ui.html.EventDsl.on

/** Native textarea with the same form binding and validation lifecycle as [[Input]]. */
final class TextAreaInput(val name: String, val standalone: Boolean = false)
    extends ElementComponent,
      FieldControl[String],
      Placeholder {

  val tagName                       = "textarea"
  val value: Property[String]       = Property("")
  def valueToken: Option[TypeToken[String]] = Some(Input.stringToken)

  override def compose(): Unit = {
    // The textarea's RCDATA is the value adapter's: while it hydrates, it takes the server's content as it is and the
    // element claims all of it.
    val content = claimTextAreaContent(value.get)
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
          value.set(content.value)
        } else content.setValue(value.get)
      }
      on("focus")(_ => focusedProperty.set(true))
      on("blur")(_ => focusedProperty.set(false))

      own(value.observe(text => content.setValue(Option(text).getOrElse(""))))
      own(editableProperty.observe { editable =>
        setProperty("readOnly", !editable)
        if (!editable) content.setValue(value.get)
      })
      observeChecks()

      Fields.register(this, standalone)

      hydratedEdit.foreach { edit =>
        dirtyProperty.set(true)
        value.set(edit)
      }
    }
  }

  override protected def setPlaceholder(text: String): Unit =
    setAttribute("placeholder", Option(text).getOrElse(""))
}

object TextAreaInput {
  export Editable.{editable, editable_=, editableProperty}

  /** A text area bound to the member that `selector` names (D4). */
  inline def textAreaInput[M, V](using form: Formular[M])(inline selector: M => ReadOnlyProperty[V])(
      body: TextAreaInput ?=> Unit
  )(using parent: AbstractComponent, converter: Converter[V, String]): TextAreaInput =
    bound(FieldBinding.path(PropertyPath[M](selector)(using Fields.token(form)), converter))(body)

  inline def valueTextAreaInput[M, V](using form: Formular[M])(inline selector: M => V)(
      body: TextAreaInput ?=> Unit
  )(using parent: AbstractComponent, converter: Converter[V, String]): TextAreaInput =
    bound(FieldBinding.valuePath(PropertyPath[M](selector)(using Fields.token(form)), converter))(body)

  /** A text area bound by name to a `String` holder (D5). */
  def textAreaInput(name: String, standalone: Boolean = false)(
      body: TextAreaInput ?=> Unit = {}
  )(using AbstractComponent): TextAreaInput = {
    val control = new TextAreaInput(name, standalone)
    control.fieldBinding = FieldBinding.byName(name)
    DslLayer.child(control)(body)
  }

  private[forms] def bound(binding: FieldBinding)(body: TextAreaInput ?=> Unit)(using AbstractComponent): TextAreaInput = {
    val control = new TextAreaInput(binding.name)
    control.fieldBinding = binding
    DslLayer.child(control)(body)
  }
}
