package com.anjunar.scalaee.ui.forms

import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.i18n.{I18n, I18nLocale, I18nResolver, I18nRuntime, MessageCatalog, RuntimeMessage}
import com.anjunar.scalaee.property.{ListProperty, Property, ReadOnlyProperty, Subscription, computed}
import com.anjunar.scalaee.ui.forms.validators.Validator

trait Control[V] extends Editable { self: AbstractComponent =>

  val name: String

  val valueProperty: ReadOnlyProperty[V]

  val focusedProperty: Property[Boolean]         = Property(false)
  val dirtyProperty: Property[Boolean]           = Property(false)
  val validators: ListProperty[Validator[V]]     = ListProperty()
  val errors: ListProperty[String]               = ListProperty()
  val invalidProperty: ReadOnlyProperty[Boolean] = computed { !errors().isEmpty }

  // Two sources feed `errors`: the control's own validation, and messages handed in from outside
  // through `setErrors` -- typically a server response. They are kept apart so that validating an
  // untouched control can hide validator messages without discarding what the server said.
  private var validatorMessages                       = Vector.empty[RuntimeMessage]
  private var externalMessages                        = Vector.empty[RuntimeMessage]
  private var externalMessagesUntilEdit: Subscription = Subscription.empty
  private var observingLocale                         = false
  private val fallbackResolver                        = I18nResolver(MessageCatalog.empty)

  // Keep the public string property compatible with direct writes and clear/reset calls. The control's own writes
  // are skipped by this listener (`renderErrors`): 1.x hid them with a flag, which Property's queued delivery would
  // outlive inside a batch or a listener (Prop. 10.4, E-P39).
  private val externalWrites: Subscription = self.own(errors.onChange { _ =>
    setErrors(errors.snapshot)
  })

  def value: ReadOnlyProperty[V] = valueProperty

  def invalid: ReadOnlyProperty[Boolean] = invalidProperty

  def setDirty(value: Boolean): Unit = dirtyProperty.set(value)

  def setFocused(value: Boolean): Unit = focusedProperty.set(value)

  /** Replaces every displayed error with `values`. They stay until the control is cleared or its
    * value changes; validating the control in between leaves them in place.
    */
  def setErrors(values: IterableOnce[String]): Unit = {
    validatorMessages = Vector.empty
    externalMessages = values.iterator.filter(_.nonEmpty).map(I18n.literal).toVector
    externalMessagesUntilEdit.close()
    externalMessagesUntilEdit =
      if (externalMessages.isEmpty) Subscription.empty
      else
        valueProperty.onChange { (_, _) =>
          externalMessagesUntilEdit.close()
          externalMessagesUntilEdit = Subscription.empty
          externalMessages = Vector.empty
          renderErrors()
        }
    renderErrors()
  }

  /** The messages the control's validation produces for its current value. A control with checks
    * beyond its `validators` extends this, so that every message takes the same translatable route.
    */
  protected def validationMessages(): Vector[RuntimeMessage] =
    validators.iterator.flatMap(_.validateMessage(valueProperty.get)).toVector

  private def resolve(message: RuntimeMessage): String =
    I18nRuntime
      .current(using self)
      .map(_.resolveNow(message))
      .getOrElse(fallbackResolver.resolve(message, I18nLocale.En))

  private def renderErrors(): Unit = {
    if (!observingLocale) I18nRuntime.current(using self).foreach { runtime =>
      observingLocale = true
      self.own(runtime.locale.onChange((_, _) => renderErrors()))
    }
    Property.batch {
      errors.setAll((externalMessages ++ validatorMessages).map(resolve))
      externalWrites.skipPending()
    }
  }

  def validate(forceVisible: Boolean = false): Seq[String] = {
    val validationErrors = if (editableProperty.get) validationMessages() else Vector.empty

    if (forceVisible || dirtyProperty.get) {
      if (forceVisible) dirtyProperty.set(true)
      validatorMessages = validationErrors
    } else {
      // Not touched yet: validator messages stay out of sight, external ones stay where they are.
      validatorMessages = Vector.empty
    }
    renderErrors()

    validationErrors.map(resolve)
  }
}
