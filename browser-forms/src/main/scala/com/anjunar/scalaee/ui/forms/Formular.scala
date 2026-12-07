package com.anjunar.scalaee.ui.forms

import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.property.{Subscriptions, Subscription, ListProperty, Property, ReadOnlyProperty}
import com.anjunar.scalaee.ui.forms.validators.{Validator, ValidatorFactory}
import reflect.{ClassDescriptor, PropertyAccessor, PropertyDescriptor}

import scala.collection.mutable

trait Formular[M] extends FormController, Editable { self: AbstractComponent =>

  def name: String

  def modelDescriptor: Option[ClassDescriptor]

  val valueProperty: ReadOnlyProperty[M]

  val controls: ListProperty[Control[?]] = ListProperty()

  val fields: mutable.LinkedHashMap[String, Control[?]] = mutable.LinkedHashMap.empty

  /** Errors addressed to the form itself -- an `ErrorResponse` with an empty path -- rather than to
    * one of its controls.
    */
  def errors: ListProperty[String]

  private val bindingsByControl = mutable.Map.empty[Control[?], Subscriptions]

  /** Controls whose last binding attempt failed, by control name, with the reason. */
  private val unboundControls = mutable.LinkedHashMap.empty[String, String]

  override def prefix: String = name

  override def register(control: Control[?]): Unit = {
    fields.get(control.name) match {
      case Some(current) if current eq control => return
      case Some(current)                       =>
        // Two controls cannot share one model property; the second quietly taking over is exactly
        // the kind of mistake FormBinding exists to surface.
        FormBinding.fail(
          s"Form '$name' cannot register control '${control.name}': a control with that name is " +
            "already registered."
        )
        unregister(current)
      case None => ()
    }

    fields.put(control.name, control)
    controls.add(control)
    // A FieldSet has no model property of its own: it groups controls, which register here as
    // well and bind individually.
    if (modelDescriptor.nonEmpty && !control.isInstanceOf[FieldSet]) bind(control)
    setControlEditable(control)
  }

  override def unregister(control: Control[?]): Unit =
    fields.get(control.name).filter(_ eq control).foreach { _ =>
      fields.remove(control.name)
      unboundControls.remove(control.name)
      bindingsByControl.remove(control).foreach(_.close())
      val index = controls.snapshot.indexWhere(_ eq control)
      if (index >= 0) controls.removeAt(index)
    }

  /** Every control that did not find a model property, this form's and its nested forms'.
    *
    * Binding happens per control as it registers, so this is the check to run once the form is
    * composed: a typo in a field name shows up here as a message instead of as a control that
    * quietly does nothing.
    */
  def validateBindings(): Seq[String] =
    unboundControls.values.toSeq ++ controls.snapshot.flatMap {
      case nested: FormController => nested.validateBindings()
      case _                      => Seq.empty
    }

  def validate(): Seq[String] =
    controls.snapshot.flatMap(_.validate(forceVisible = true))

  def setErrorResponses(responses: Seq[ErrorResponse]): Unit = {
    val (own, addressed) = responses.partition(_.path.isEmpty)
    if (own.nonEmpty) errors.setAll(own.map(_.message))
    addressed
      .groupBy(_.path.head)
      .foreach { case (fieldName, fieldErrors) =>
        fields.get(fieldName).foreach(ErrorResponse.deliver(_, fieldErrors.map(_.withoutHead)))
      }
  }

  override def clearErrors(): Unit = {
    errors.clear()
    controls.snapshot.foreach { control =>
      control.setErrors(Nil)
      control match {
        case nested: FormController => nested.clearErrors()
        case _                      => ()
      }
    }
  }

  override def resetInteractionState(): Unit = {
    errors.clear()
    controls.snapshot.foreach { control =>
      control.setDirty(false)
      control.setFocused(false)
      control.setErrors(Nil)
      control match {
        case nested: FormController => nested.resetInteractionState()
        case _                      => ()
      }
    }
  }

  protected def setControlEditable(control: Control[?]): Unit =
    control.editableProperty.set(editableProperty.get)

  protected def bindEditableState(): Unit =
    own(editableProperty.observe { editable =>
      controls.snapshot.foreach(_.editableProperty.set(editable))
    })

  private def bind(control: Control[?]): Unit = {
    val binding = new Subscriptions()
    bindingsByControl.put(control, binding)

    // The value the control was built with: a form without a model puts it back (1.x's `reset`, Prop. 2.2). A control
    // registers in its `compose`, before its DSL block runs.
    val initial = control.valueProperty.get

    var activeBinding: Subscription = Subscription.empty
    binding += Subscription.onClose(activeBinding.close())
    binding += valueProperty.observe { model =>
      activeBinding.close()
      activeBinding =
        if (model == null) {
          clearControlValue(control, initial)
          Subscription.empty
        } else bindNow(control, model)
    }
  }

  private def bindNow(control: Control[?], model: M): Subscription = {
    val property = modelDescriptor.flatMap(_.getProperty(control.name))
    val accessor = property.flatMap(_.accessor)

    if (accessor.isEmpty) {
      failBinding(
        control,
        s"no readable property named '${control.name}' on ${model.getClass.getName}"
      )
      return Subscription.empty
    }

    val composite       = new Subscriptions()
    val addedValidators = addModelValidators(control, property.toSeq)
    composite += Subscription.onClose(removeValidators(control, addedValidators))

    // The control adopts the model's value, as 1.x's `subscribeBidirectional(source, target)` did (Prop. 2.2).
    val modelProperty = accessor.get.asInstanceOf[PropertyAccessor[Any, Any]].get(model)
    (modelProperty, control.valueProperty) match {
      case (source: Property[Any @unchecked], target: Property[Any @unchecked]) =>
        unboundControls.remove(control.name)
        composite += target.bindBidirectional(source)
      case (source: ListProperty[Any @unchecked], _) if control.isInstanceOf[ArrayForm[?]] =>
        unboundControls.remove(control.name)
        composite += ListBinding.bindBidirectional(control.asInstanceOf[ArrayForm[Any]].itemsProperty, source)
      case _ =>
        failBinding(
          control,
          s"model property ${describe(modelProperty)} does not pair with control property " +
            s"${describe(control.valueProperty)}"
        )
    }

    composite
  }

  private def describe(value: Any): String =
    if (value == null) "null" else value.getClass.getSimpleName

  private def addModelValidators(
      control: Control[?],
      properties: Seq[PropertyDescriptor]
  ): Vector[Validator[Any]] = {
    val validators = properties.iterator
      .flatMap(property => ValidatorFactory.createValidators(property.annotations))
      .toVector
    val raw   = control.validators.asInstanceOf[ListProperty[Validator[Any]]]
    val added = validators.filterNot(raw.contains)
    added.foreach(raw.add)
    added
  }

  private def removeValidators(control: Control[?], validators: Seq[Validator[Any]]): Unit = {
    val raw = control.validators.asInstanceOf[ListProperty[Validator[Any]]]
    validators.foreach { validator =>
      val index = raw.indexOf(validator)
      if (index >= 0) raw.removeAt(index)
    }
  }

  // Back to the value the control was built with, not null. The control property is typed, and a
  // Property[String] holding null puts the string "null" into the DOM.
  private def clearControlValue(control: Control[?], initial: Any): Unit =
    (control, control.valueProperty) match {
      case (array: ArrayForm[?], _)                    => array.itemsProperty.clear()
      case (_, property: Property[Any @unchecked]) => property.set(initial)
      case _                                           => ()
    }

  private def failBinding(control: Control[?], reason: String): Unit = {
    val message = s"Form '$name' cannot bind control '${control.name}': $reason."
    unboundControls.put(control.name, message)
    FormBinding.fail(message)
  }
}
