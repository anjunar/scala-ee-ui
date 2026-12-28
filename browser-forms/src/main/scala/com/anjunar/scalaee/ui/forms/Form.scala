package com.anjunar.scalaee.ui.forms

import com.anjunar.scalaee.property.{ListProperty, Property, ReadOnlyProperty, computed}
import com.anjunar.scalaee.reflection.TypeToken
import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.context.Context
import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.ui.dsl.DslLayer.render
import com.anjunar.scalaee.ui.html.ElementComponent
import com.anjunar.scalaee.ui.html.EventDsl.declare
import com.anjunar.scalaee.ui.browser.EventRule
import com.anjunar.scalaee.ui.forms.Form.FormContext
import com.anjunar.scalaee.ui.i18n.I18n

/** A `<form>` over a model of type `M` (2.0, 7): its controls bind to the model's properties, by typed selector or by
  * name, and are validated live against the model's constraints. Without a model (`form { … }`) its controls keep
  * their own values.
  */
class Form[M](
    initialModel: M,
    override val modelToken: Option[TypeToken[M]],
    override val name: String = Formular.Unnamed
) extends ElementComponent,
      Formular[M] {

  val tagName = "form"

  override val value: Property[M] = Property(initialModel)

  override protected def aggregateValue: Option[Property[M]] = Some(value)

  def valueProperty: Property[M] = value

  private val ownViolations = Property(Vector.empty[ServerViolation])

  /** The server's violations addressed to the form itself, in the tree's locale (D10). */
  val messages: ReadOnlyProperty[Vector[String]] = computed {
    val runtime = Control.runtime(this)
    val locale  = runtime.trackedLocale
    val server = ownViolations().map { violation =>
      val text = violation.template
        .flatMap(FormSupport.of(using this).render(_, violation.parameters, locale))
        .getOrElse(violation.message)
      Control.resolve(runtime, locale, I18n.literal(text))
    }
    val live = aggregateViolations().toVector.flatMap(_().snapshot).map { violation =>
      Control.resolve(runtime, locale, I18n.literal(FormSupport.of(using this).render(violation, locale)))
    }
    server ++ live
  }

  override protected def acceptOwnViolations(violations: Seq[ServerViolation]): Unit =
    ownViolations.set(violations.toVector)

  def setModel(model: M): Unit = value.set(model)

  private var remembered = Option.empty[FormEntries]

  /** What the user has entered and not saved, where the form's page keeps it for the page that follows (12.9): one that a
    * server runs. The form says by itself what came back.
    */
  def entries: Option[FormEntries] = remembered

  override def compose(): Unit = {
    render(this) {
      FormContext.provide(this)
      checkModel()
      // Before the controls are there: what comes back is in the model when they show it.
      remembered = FormEntries.of(this)
      bindEditableState()
      declare("submit", EventRule.prevent)
      remembered.foreach { entries =>
        own(entries.mark.observe(setAttribute("data-ui-entries", _)))
        FormNotice.notice(entries)
      }
    }
  }
}

object Form {
  export Editable.{editable, editable_=, editableProperty}

  /** The controller the controls of a block register with: the innermost form, sub-form, field set or array form. */
  val FormContext: Context[FormController] = Context.create[FormController]("FormController")

  /** A form over `model`, whose type Reflection describes (2.0, 6.3). */
  def form[M](model: M)(body: Form[M] ?=> Unit)(using parent: AbstractComponent, token: TypeToken[M]): Form[M] =
    DslLayer.child(new Form[M](model, Some(token)))(body)

  /** The same with a name, which tells it from another form over a model of this type in the same page: what the user has
    * entered in the one does not come back in the other (12.9).
    */
  def form[M](name: String, model: M)(body: Form[M] ?=> Unit)(using parent: AbstractComponent, token: TypeToken[M]): Form[M] =
    DslLayer.child(new Form[M](model, Some(token), name))(body)

  /** The model is saved, and the form stays open: there is nothing to keep of it any more ([[FormEntries.saved]]). */
  def saved()(using form: Form[?]): Unit = form.entries.foreach(_.saved())

  /** A form without a model: its controls keep their own values (2.0, 7.4). */
  def form(body: Form[Any] ?=> Unit = {})(using AbstractComponent): Form[Any] =
    DslLayer.child(new Form[Any](null, None))(body)

  def controls[M](using form: Form[M]): ListProperty[Control[?]] = form.controls

  def modelProperty[M](using form: Form[M]): Property[M] = form.value
}

/** What the typed selectors of the controls' DSLs share. */
private[forms] object Fields {

  /** The model type of the form a typed selector is written in. */
  def token[M](form: Formular[M]): TypeToken[M] =
    form.modelToken.getOrElse(
      throw new IllegalStateException(s"Form '${form.name}' has no model: a field written as a selector needs one")
    )

  /** Registers `control` with the innermost controller, unless it stands alone.
    *
    * Its way back is there before it registers: a controller may refuse a control after it has taken it in, as a form does
    * whose model has no such member or cannot be validated, and would keep one that is not mounted.
    */
  def register(control: Control[?], standalone: Boolean)(using component: AbstractComponent): Unit =
    if (!standalone) {
      val controller = FormContext.inject.getOrElse(
        throw new IllegalStateException(s"${control.getClass.getSimpleName} '${control.name}' requires a Form context.")
      )
      component.own(com.anjunar.scalaee.property.Subscription.onClose(controller.unregister(control)))
      controller.register(control)
    }
}
