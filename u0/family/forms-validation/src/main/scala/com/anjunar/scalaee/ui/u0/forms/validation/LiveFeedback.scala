package com.anjunar.scalaee.ui.u0.forms.validation

import com.anjunar.scalaee.property.{ReadOnlyListProperty, Subscription}
import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.u0.forms.FieldFeedback
import com.anjunar.scalaee.validation.ValidatorFactory
import com.anjunar.scalaee.validation.property.{LiveValidation, PropertyValueAccess}

/** A form's field messages from Scala EE Validation's live validation (scalajs-ui 2.0, 8): one `LiveValidation` per
  * form object, closed with the form.
  */
final class LiveFeedback(factory: ValidatorFactory) extends FieldFeedback:
  def attach(model: AnyRef, owner: AbstractComponent): String => Option[ReadOnlyListProperty[String]] =
    val live = LiveValidation(model, factory.validator)
    owner.own(Subscription.onClose(live.close()))
    name => Some(live.messages(name))

object LiveFeedback:
  /** The factory live validation needs: values read through Property's logical model. */
  def apply(): LiveFeedback = new LiveFeedback(ValidatorFactory.builder.valueAccess(PropertyValueAccess.default).build())
