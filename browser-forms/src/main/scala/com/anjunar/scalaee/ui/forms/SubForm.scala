package com.anjunar.scalaee.ui.forms

import com.anjunar.scalaee.property.path.PropertyPath
import com.anjunar.scalaee.property.{Property, ReadOnlyProperty, Subscription}
import com.anjunar.scalaee.reflection.TypeToken
import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.ui.dsl.DslLayer.render
import com.anjunar.scalaee.ui.forms.Form.FormContext
import com.anjunar.scalaee.ui.html.ElementComponent

/** A `<fieldset>` over a nested model held in a property of its form's model (2.0, 7.4): replacing the nested model
  * binds the sub-form's controls to the new one, and the sub-form validates it live itself (D7), so a nested model
  * needs no `@Valid` to be validated in a form.
  */
class SubForm[M](override val name: String, token: TypeToken[M])
    extends ElementComponent,
      Formular[M],
      FieldControl[M] {

  val tagName = "fieldset"

  override val value: Property[M] = Property(null.asInstanceOf[M])

  override protected def aggregateValue: Option[Property[M]] = Some(value)

  override def modelToken: Option[TypeToken[M]] = Some(token)

  def valueToken: Option[TypeToken[M]] = Some(token)

  private var instanceFactory: Option[() => M] = None

  def factory: Option[() => M] = instanceFactory

  def factory_=(create: () => M): Unit = instanceFactory = Some(create)

  override protected def acceptOwnViolations(violations: Seq[ServerViolation]): Unit =
    showServerViolations(violations)

  override def validate(): Boolean = {
    val own    = super[FieldControl].validate()
    val nested = super[Formular].validate()
    own && nested
  }

  override def setServerViolations(violations: Seq[ServerViolation]): Unit =
    super[Formular].setServerViolations(violations)

  override def clearErrors(): Unit = {
    super[FieldControl].clearErrors()
    super[Formular].clearErrors()
  }

  override def resetInteractionState(): Unit = {
    super[FieldControl].resetInteractionState()
    super[Formular].resetInteractionState()
  }

  override def compose(): Unit =
    render(this) {
      val parentController = FormContext.inject.getOrElse(
        throw new IllegalStateException(s"SubForm '$name' requires a Form context.")
      )
      // In this order, as every control (`Fields.register`).
      own(Subscription.onClose(parentController.unregister(this)))
      parentController.register(this)

      setProperty("disabled", !editableProperty.get)
      bindEditableState()
      own(editableProperty.observe { editable =>
        setProperty("disabled", !editable)
      })
      observeChecks()

      FormContext.provide(this)
    }

  def clearForm(): Unit = {
    value.set(null.asInstanceOf[M])
    resetInteractionState()
  }

  def newInstance(): Unit =
    instanceFactory.foreach { create =>
      value.set(create())
      resetInteractionState()
    }
}

object SubForm {
  export Editable.{editable, editable_=, editableProperty}

  /** A sub-form over the nested model that `selector` names (2.0, 7.4; D4). */
  inline def subForm[M, N](using form: Formular[M])(inline selector: M => ReadOnlyProperty[N])(
      body: SubForm[N] ?=> Unit
  )(using parent: AbstractComponent, token: TypeToken[N]): SubForm[N] =
    bound[N](FieldBinding.path(PropertyPath[M](selector)(using Fields.token(form)), Converter.identityInstance[N]))(body)

  /** A sub-form editing a nested case-class member through the enclosing form's aggregate property. */
  inline def valueSubForm[M, N](using form: Formular[M])(inline selector: M => N)(
      body: SubForm[N] ?=> Unit
  )(using parent: AbstractComponent, token: TypeToken[N]): SubForm[N] =
    bound[N](FieldBinding.valuePath(PropertyPath[M](selector)(using Fields.token(form)), Converter.identityInstance[N]))(body)

  /** A sub-form editing an optional nested case-class member (`None` clears the sub-form to `null`). */
  inline def valueOptionalSubForm[M, N](using form: Formular[M])(inline selector: M => Option[N])(
      body: SubForm[N] ?=> Unit
  )(using parent: AbstractComponent, token: TypeToken[N]): SubForm[N] =
    bound[N](
      FieldBinding.valuePath(
        PropertyPath[M](selector)(using Fields.token(form)),
        Converter.optional[N](null.asInstanceOf[N])
      )
    )(body)

  /** A sub-form bound by name to a holder of `N` (D5). */
  def subForm[N](name: String)(body: SubForm[N] ?=> Unit)(using parent: AbstractComponent, token: TypeToken[N]): SubForm[N] = {
    val control = new SubForm[N](name, token)
    control.fieldBinding = FieldBinding.byName(name)
    DslLayer.child(control)(body)
  }

  private[forms] def bound[N](binding: FieldBinding)(body: SubForm[N] ?=> Unit)(using
      parent: AbstractComponent,
      token: TypeToken[N]
  ): SubForm[N] = {
    val control = new SubForm[N](binding.name, token)
    control.fieldBinding = binding
    DslLayer.child(control)(body)
  }

  def factory[M](using form: SubForm[M]): Option[() => M] = form.factory

  def factory_=[M](value: () => M)(using form: SubForm[M]): Unit = form.factory = value

  def clearForm[M]()(using form: SubForm[M]): Unit = form.clearForm()

  def newInstance[M]()(using form: SubForm[M]): Unit = form.newInstance()
}
