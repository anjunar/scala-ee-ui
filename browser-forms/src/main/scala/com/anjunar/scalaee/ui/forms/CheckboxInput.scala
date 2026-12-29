package com.anjunar.scalaee.ui.forms

import com.anjunar.scalaee.property.path.PropertyPath
import com.anjunar.scalaee.property.{Property, ReadOnlyProperty}
import com.anjunar.scalaee.reflection.TypeToken
import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.ui.dsl.DslLayer.render
import com.anjunar.scalaee.ui.html.ElementComponent
import com.anjunar.scalaee.ui.html.EventDsl.on

/** Native checkbox with a Boolean value, form registration and validation state. */
final class CheckboxInput(val name: String, val standalone: Boolean = false)
    extends ElementComponent,
      FieldControl[Boolean] {

  val tagName                        = "input"
  val value: Property[Boolean]       = Property(false)
  def valueToken: Option[TypeToken[Boolean]] = Some(CheckboxInput.booleanToken)

  override def compose(): Unit =
    render(this) {
      setAttribute("type", "checkbox")
      setAttribute("name", name)
      on("change") { _ =>
        if (editableProperty.get) {
          dirtyProperty.set(true)
          value.set(property[Boolean]("checked").getOrElse(false))
        } else setProperty("checked", value.get)
      }
      on("focus")(_ => focusedProperty.set(true))
      on("blur")(_ => focusedProperty.set(false))

      own(value.observe(checked => setProperty("checked", checked)))
      own(editableProperty.observe { editable =>
        setProperty("disabled", !editable)
        if (!editable) setProperty("checked", value.get)
      })
      observeChecks()

      Fields.register(this, standalone)
    }
}

object CheckboxInput {
  export Editable.{editable, editable_=, editableProperty}

  private[forms] val booleanToken: TypeToken[Boolean] = summon[TypeToken[Boolean]]

  /** A checkbox bound to the member that `selector` names (D4). */
  inline def checkboxInput[M, V](using form: Formular[M])(inline selector: M => ReadOnlyProperty[V])(
      body: CheckboxInput ?=> Unit
  )(using parent: AbstractComponent, converter: Converter[V, Boolean]): CheckboxInput =
    bound(FieldBinding.path(PropertyPath[M](selector)(using Fields.token(form)), converter))(body)

  /** A checkbox editing an immutable case-class member through the form's aggregate property. */
  inline def valueCheckboxInput[M, V](using form: Formular[M])(inline selector: M => V)(
      body: CheckboxInput ?=> Unit
  )(using parent: AbstractComponent, converter: Converter[V, Boolean]): CheckboxInput =
    bound(FieldBinding.valuePath(PropertyPath[M](selector)(using Fields.token(form)), converter))(body)

  /** A checkbox bound by name to a `Boolean` holder (D5). */
  def checkboxInput(name: String, standalone: Boolean = false)(
      body: CheckboxInput ?=> Unit = {}
  )(using AbstractComponent): CheckboxInput = {
    val control = new CheckboxInput(name, standalone)
    control.fieldBinding = FieldBinding.byName(name)
    DslLayer.child(control)(body)
  }

  private[forms] def bound(binding: FieldBinding)(body: CheckboxInput ?=> Unit)(using AbstractComponent): CheckboxInput = {
    val control = new CheckboxInput(binding.name)
    control.fieldBinding = binding
    DslLayer.child(control)(body)
  }
}
