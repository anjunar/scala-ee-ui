package com.anjunar.scalaee.ui.forms

import com.anjunar.scalaee.ui.html.ElementComponent
import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.context.Context
import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.ui.dsl.DslLayer.render
import com.anjunar.scalaee.ui.html.EventDsl.on
import com.anjunar.scalaee.property.Property
import com.anjunar.scalaee.ui.forms.Form.FormContext
import reflect.ClassDescriptor
import reflect.macros.ReflectMacros
import com.anjunar.scalaee.property.ListProperty

class Form[M](
    initialModel: M,
    override val modelDescriptor: Option[ClassDescriptor],
    override val name: String = "default"
) extends ElementComponent,
      Formular[M] {

  val tagName = "form"

  override val valueProperty: Property[M] = Property(initialModel)

  override val errors: ListProperty[String] = ListProperty()

  def setModel(model: M): Unit = valueProperty.set(model)

  override def compose(): Unit = {
    render(this) {
      FormContext.provide(this)
      bindEditableState()
      on("submit")(_.preventDefault())
    }
  }
}

object Form {
  export Editable.{editable, editable_=, editableProperty}

  val FormContext: Context[FormController] = Context.create[FormController]("FormController")

  inline def form[M](
      model: M
  )(body: Form[M] ?=> Unit)(using AbstractComponent): Form[M] =
    create(model, Some(ReflectMacros.reflectWithAccessors[M]))(body)

  def form(
      body: Form[Any] ?=> Unit = {}
  )(using AbstractComponent): Form[Any] =
    create(null, None)(body)

  private def create[M](
      model: M,
      descriptor: Option[ClassDescriptor]
  )(body: Form[M] ?=> Unit)(using AbstractComponent): Form[M] =
    DslLayer.child(new Form[M](model, descriptor)) {
      body
    }

  def controls[M](using form: Form[M]): ListProperty[Control[?]] = form.controls

  def modelProperty[M](using form: Form[M]): Property[M] = form.valueProperty
}
