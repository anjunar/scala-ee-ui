package com.anjunar.scalaee.ui.forms

import com.anjunar.scalaee.property.resolution.LogicalProperty
import com.anjunar.scalaee.property.{ListProperty, Property, ReadOnlyProperty, Subscription, Subscriptions}
import com.anjunar.scalaee.reflection.{Type, TypeToken}
import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.validation.property.LiveValidation

import scala.collection.mutable
import scala.util.control.NonFatal

/** A level of a form over a model of type `M` (2.0, 7; D1): a form, a sub-form, a row of an array form.
  *
  * Controls register with the innermost level as they are composed; the level binds each to its model's property, by
  * the path a typed selector gave or by the control's name (D4, D5), and again whenever the model is replaced (2.0,
  * 7.4). It owns one `LiveValidation` for its current model instance (2.0, 8.2; D7), and routes the server's violations
  * along their paths (D10).
  */
trait Formular[M] extends FormController, Editable { self: AbstractComponent =>

  def name: String

  /** The model's type; `None` for a form without a model, whose controls keep their own values (2.0, 7.4). */
  def modelToken: Option[TypeToken[M]]

  /** The model; `null` while there is none. */
  def value: ReadOnlyProperty[M]

  val controls: ListProperty[Control[?]] = ListProperty()

  val fields: mutable.LinkedHashMap[String, Control[?]] = mutable.LinkedHashMap.empty

  /** Receives the server's violations addressed to this level itself, an empty sequence to remove them. */
  protected def acceptOwnViolations(violations: Seq[ServerViolation]): Unit

  private val bindingsByControl = mutable.Map.empty[Control[?], Subscriptions]

  /** Controls whose last binding attempt failed, by control name, with the reason. */
  private val unboundControls = mutable.LinkedHashMap.empty[String, String]

  private var live: Option[LiveValidation[AnyRef]] = None
  private var liveModel: AnyRef | Null             = null

  self.own(Subscription.onClose(closeLive()))

  override def prefix: String = name

  /** Live validation of the current model, created for it if no control has asked yet (D7). */
  def liveValidation: Option[LiveValidation[AnyRef]] = {
    val model = value.get
    if (model == null || modelToken.isEmpty) None else liveFor(model, FormSupport.of(using self))
  }

  override def register(control: Control[?]): Unit = {
    fields.get(control.name) match {
      case Some(current) if current eq control => return
      case Some(current) =>
        // Two controls cannot share one model property; the second quietly taking over is exactly the kind of
        // mistake FormBinding exists to surface.
        FormBinding.fail(
          s"Form '$name' cannot register control '${control.name}': a control with that name is already registered."
        )
        unregister(current)
      case None => ()
    }

    fields.put(control.name, control)
    controls.add(control)
    FormEntries.above(this).foreach(_.joins(control))
    // A group has no model property of its own: its controls register here as well and bind individually.
    if (modelToken.nonEmpty && !control.isInstanceOf[FieldGroup]) bind(control)
    setControlEditable(control)
  }

  override def unregister(control: Control[?]): Unit =
    fields.get(control.name).filter(_ eq control).foreach { _ =>
      fields.remove(control.name)
      FormEntries.above(this).foreach(_.leaves(control))
      unboundControls.remove(control.name)
      bindingsByControl.remove(control).foreach(_.close())
      val index = controls.snapshot.indexWhere(_ eq control)
      if (index >= 0) controls.removeAt(index)
    }

  /** Every control that did not find a model property, this level's and its nested levels'.
    *
    * A typed selector cannot name a member that does not exist; a control bound by name can, and this is the check to
    * run once the form is composed (2.0, 7.6).
    */
  def validateBindings(): Seq[String] =
    unboundControls.values.toSeq ++ controls.snapshot.flatMap {
      case nested: FormController => nested.validateBindings()
      case _                      => Seq.empty
    }

  /** Shows every control's own messages and answers whether the model and the controls are valid (2.0, 8.3): live
    * validation of the whole model, the controls' converters and checks.
    *
    * The model is validated again as it stands first: live validation does not notice every change, e.g. one inside an
    * element that a constraint on its collection reads (Validation 5.9), and a form submitted on such a stale result
    * would be refused for a violation that no longer holds, with no control to show it.
    */
  def validate(): Boolean = {
    var valid = true
    liveValidation.foreach(_.revalidate())
    controls.snapshot.foreach(control => if (!control.validate()) valid = false)
    liveValidation.foreach(l => if (!l.isValid.get) valid = false)
    valid
  }

  override def setServerViolations(violations: Seq[ServerViolation]): Unit = {
    val (own, addressed) = violations.partition(_.path.isEmpty)
    if (own.nonEmpty) acceptOwnViolations(own)
    addressed
      .groupBy(_.path.head)
      .foreach {
        case (field: String, routed) => fields.get(field).foreach(ServerViolation.deliver(_, routed.map(_.tail)))
        case _                       => ()
      }
  }

  override def clearErrors(): Unit = {
    acceptOwnViolations(Nil)
    controls.snapshot.foreach(_.clearErrors())
  }

  override def resetInteractionState(): Unit = {
    acceptOwnViolations(Nil)
    controls.snapshot.foreach(_.resetInteractionState())
  }

  /** Resolves the model's class when the form is composed (2.0, 6.3): an undescribed class fails here, not at its
    * first field.
    */
  protected def checkModel(): Unit =
    modelToken.foreach { token =>
      try FormSupport.of(using self).resolver.resolve(using token)
      catch {
        case NonFatal(error) =>
          FormBinding.fail(s"Form '$name' cannot resolve its model ${token.tpe.show}: ${error.getMessage}")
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
    val initial = control.value.get

    var active: Subscription = Subscription.empty
    binding += Subscription.onClose {
      active.close()
      control.hideLiveViolations()
    }
    binding += value.observe { model =>
      active.close()
      active =
        if (model == null) {
          closeLive()
          clearControlValue(control, initial)
          control.hideLiveViolations()
          Subscription.empty
        } else bindNow(control, model, initial)
    }
  }

  private def bindNow(control: Control[?], model: M, initial: Any): Subscription = {
    val support = FormSupport.of(using self)
    val pairing =
      try pair(control, model, support, initial)
      catch { case NonFatal(error) => Left(error.getMessage) }

    pairing match {
      case Left(reason) =>
        failBinding(control, reason)
        control.hideLiveViolations()
        Subscription.empty
      case Right(subscription) =>
        unboundControls.remove(control.name)
        try
          liveFor(model, support) match {
            case Some(l) => control.showLiveViolations(l.violations(control.name))
            case None    => control.hideLiveViolations()
          }
        catch {
          // Nobody else has the pairing yet: a control that is given up here would go on writing into the model.
          case error: Throwable => subscription.close(); throw error
        }
        subscription
    }
  }

  /** The control's value bound to the model's property, or why it cannot be. */
  private def pair(control: Control[?], model: M, support: FormSupport, initial: Any): Either[String, Subscription] =
    control.fieldBinding match {
      case byPath: FieldBinding.ByPath[?, ?, ?] =>
        val resolved = support.resolver.resolve(byPath.path)
        if (resolved.steps.size != 1)
          Left(s"${byPath.path.render} has ${resolved.steps.size} steps: a field names one member; nest with subForm")
        else
          resolved.steps.head.property match {
            case Some(scalar: LogicalProperty.Scalar[?]) =>
              pairScalar(control, scalar.asInstanceOf[LogicalProperty.Scalar[Any]], model, byPath.converter)
            case Some(list: LogicalProperty.ListOf[?]) =>
              pairList(control, list.asInstanceOf[LogicalProperty.ListOf[Any]], model)
            case other =>
              Left(s"${byPath.path.render}: ${other.fold("no property")(_.describe)} is no holder a control can edit")
          }
      case other =>
        val fieldName = if (other == null) control.name else other.name
        val token     = modelToken.get
        support.resolver.resolve(using token).property(fieldName) match {
          case None =>
            Left(s"no readable property named '$fieldName' on ${token.tpe.show}")
          case Some(scalar: LogicalProperty.Scalar[?]) =>
            control match {
              case field: FieldControl[?] if field.valueToken.exists(_.tpe == scalar.valueType) =>
                pairScalar(control, scalar.asInstanceOf[LogicalProperty.Scalar[Any]], model, Converter.identityInstance[Any])
              case field: FieldControl[?] if field.valueToken.exists(t => optionOf(scalar.valueType, t.tpe)) =>
                // A value the model may lack (`Option` of the control's type, as an ORM model holds a nullable column or an
                // optional nested model): `None` shows as the control's empty value, the one it was built with.
                pairScalar(control, scalar.asInstanceOf[LogicalProperty.Scalar[Any]], model, Converter.optional[Any](initial))
              case field: FieldControl[?] =>
                val controlType = field.valueToken.fold("a value of unknown type")(_.tpe.show)
                Left(
                  s"model property '$fieldName' holds ${scalar.valueType.show}, the control $controlType: " +
                    "a field bound by name pairs equal types only; a typed selector brings a converter"
                )
              case _ =>
                Left(s"model property '$fieldName' is a scalar, the control edits none")
            }
          case Some(list: LogicalProperty.ListOf[?]) =>
            pairList(control, list.asInstanceOf[LogicalProperty.ListOf[Any]], model)
          case Some(other) =>
            Left(s"model property '$fieldName' (${other.describe}) is no holder a control can edit")
        }
    }

  /** Whether `holder` is `Option[element]`. */
  private def optionOf(holder: Type, element: Type): Boolean =
    holder.classSymbol.exists(_.fullName == "scala.Option") && holder.typeArguments == Seq(element)

  private def pairScalar(
      control: Control[?],
      scalar: LogicalProperty.Scalar[Any],
      model: M,
      converter: Converter[?, ?]
  ): Either[String, Subscription] =
    (control, scalar.writable(model)) match {
      case (field: FieldControl[?], Some(holder)) =>
        Right(FormFields.pair(field.asInstanceOf[FieldControl[Any]], holder, converter.asInstanceOf[Converter[Any, Any]]))
      case (_: FieldControl[?], None) =>
        Left(s"model property '${scalar.name}' is not writable")
      case _ =>
        Left(s"model property '${scalar.name}' is a scalar, the control edits none")
    }

  private def pairList(control: Control[?], list: LogicalProperty.ListOf[Any], model: M): Either[String, Subscription] =
    (control, list.writable(model)) match {
      case (items: ListControl[?], Some(holder)) =>
        Right(ListBinding.bindBidirectional(items.itemsProperty.asInstanceOf[ListProperty[Any]], holder))
      case (_: ListControl[?], None) =>
        Left(s"model property '${list.name}' is not writable")
      case _ =>
        Left(s"model property '${list.name}' is a list, the control edits none")
    }

  private def liveFor(model: M, support: FormSupport): Option[LiveValidation[AnyRef]] = {
    val target = model.asInstanceOf[AnyRef]
    if (!(liveModel eq target)) {
      closeLive()
      liveModel = target
      live =
        try support.liveValidation(target)
        catch {
          case NonFatal(error) =>
            FormBinding.fail(s"Form '$name' cannot validate ${target.getClass.getName}: ${error.getMessage}")
            None
        }
    }
    live
  }

  private def closeLive(): Unit = {
    live.foreach(_.close())
    live = None
    liveModel = null
  }

  // Back to the value the control was built with, not null. The control property is typed, and a Property[String]
  // holding null puts the string "null" into the DOM.
  private def clearControlValue(control: Control[?], initial: Any): Unit =
    control match {
      case items: ListControl[?]  => items.itemsProperty.clear()
      case field: FieldControl[?] => field.asInstanceOf[FieldControl[Any]].value.set(initial)
      case _                      => ()
    }

  private def failBinding(control: Control[?], reason: String): Unit = {
    val message = s"Form '$name' cannot bind control '${control.name}': $reason."
    unboundControls.put(control.name, message)
    FormBinding.fail(message)
  }
}

object Formular {

  /** The name of a form that was given none. */
  private[ui] final val Unnamed = "default"
}

/** A control that groups other controls without a model property of its own: a field set (D1). */
trait FieldGroup

/** The pairing of a control's holder with a model's holder (D6). */
private[forms] object FormFields {

  /** `control`'s value bound to `holder` through `converter`: one bidirectional binding for the identity, otherwise
    * two listeners, of which each marks its own write so that the other does not echo it. A control's value that is no
    * value of the model's type leaves the model alone and shows the converter's message.
    */
  def pair[V, C](control: FieldControl[C], holder: Property[V], converter: Converter[V, C]): Subscription =
    if (Converter.isIdentity(converter)) control.value.bindBidirectional(holder.asInstanceOf[Property[C]])
    else {
      control.showConversion(None)
      control.value.set(converter.toControl(holder.get))
      var toControl: Subscription = Subscription.empty
      var toModel: Subscription   = Subscription.empty
      toControl = holder.onChange { (_, next) =>
        Property.batch {
          control.value.set(converter.toControl(next))
          control.showConversion(None)
          toModel.skipPending()
        }
      }
      toModel = control.value.onChange { (_, shown) =>
        converter.toModel(shown) match {
          case Right(next) =>
            Property.batch {
              control.showConversion(None)
              holder.set(next)
              toControl.skipPending()
            }
          case Left(message) => control.showConversion(Some(message))
        }
      }
      Subscription.onClose {
        toControl.close()
        toModel.close()
        control.showConversion(None)
      }
    }
}
