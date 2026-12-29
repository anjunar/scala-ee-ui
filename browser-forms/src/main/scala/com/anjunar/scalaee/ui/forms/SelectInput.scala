package com.anjunar.scalaee.ui.forms

import com.anjunar.scalaee.property.path.PropertyPath
import com.anjunar.scalaee.property.{Property, ReadOnlyProperty}
import com.anjunar.scalaee.reflection.TypeToken
import com.anjunar.scalaee.ui.browser.Engine
import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.ui.dsl.DslLayer.render
import com.anjunar.scalaee.ui.html.ElementComponent
import com.anjunar.scalaee.ui.html.EventDsl.on
import com.anjunar.scalaee.ui.html.OptionElement
import com.anjunar.scalaee.ui.html.TextComponent.text


/** Native single-select control participating in form binding and validation. */
final class SelectInput(
    val name: String,
    val options: Seq[SelectOption],
    val standalone: Boolean = false
) extends ElementComponent,
      FieldControl[String] {

  val tagName                       = "select"
  val value: Property[String]       = Property("")
  def valueToken: Option[TypeToken[String]] = Some(Input.stringToken)

  override def compose(): Unit =
    render(this) {
      setAttribute("name", name)
      options.foreach { choice =>
        val option = OptionElement.option(choice.value, value.get == choice.value) {
          text(choice.label) {}
        }
        option.own(value.observe(current => option.selected_=(current == choice.value)))
      }

      def read(): Unit = {
        if (editableProperty.get) {
          dirtyProperty.set(true)
          val next = property[Any]("value")
            .filter(value => value != null && !Engine.isUndefined(value))
            .map(_.toString)
            .getOrElse("")
          value.set(next)
        } else setProperty("value", value.get)
      }
      on("input")(_ => read())
      on("change")(_ => read())
      on("focus")(_ => focusedProperty.set(true))
      on("blur")(_ => focusedProperty.set(false))

      own(value.observe(current => setProperty("value", Option(current).getOrElse(""))))
      own(editableProperty.observe { editable =>
        setProperty("disabled", !editable)
        if (!editable) setProperty("value", value.get)
      })
      observeChecks()

      Fields.register(this, standalone)
    }
}

object SelectInput {
  export Editable.{editable, editable_=, editableProperty}

  /** A select bound to the member that `selector` names (D4); an option's value is the converted text. */
  inline def selectInput[M, V](using form: Formular[M])(inline selector: M => ReadOnlyProperty[V], options: Seq[SelectOption])(
      body: SelectInput ?=> Unit
  )(using parent: AbstractComponent, converter: Converter[V, String]): SelectInput =
    bound(FieldBinding.path(PropertyPath[M](selector)(using Fields.token(form)), converter), options)(body)

  inline def valueSelectInput[M, V](using form: Formular[M])(inline selector: M => V, options: Seq[SelectOption])(
      body: SelectInput ?=> Unit
  )(using parent: AbstractComponent, converter: Converter[V, String]): SelectInput =
    bound(FieldBinding.valuePath(PropertyPath[M](selector)(using Fields.token(form)), converter), options)(body)

  /** A select bound by name to a `String` holder (D5). */
  def selectInput(name: String, options: Seq[SelectOption], standalone: Boolean = false)(
      body: SelectInput ?=> Unit = {}
  )(using AbstractComponent): SelectInput = {
    val control = new SelectInput(name, options, standalone)
    control.fieldBinding = FieldBinding.byName(name)
    DslLayer.child(control)(body)
  }

  private[forms] def bound(binding: FieldBinding, options: Seq[SelectOption])(body: SelectInput ?=> Unit)(using
      AbstractComponent
  ): SelectInput = {
    val control = new SelectInput(binding.name, options)
    control.fieldBinding = binding
    DslLayer.child(control)(body)
  }
}
