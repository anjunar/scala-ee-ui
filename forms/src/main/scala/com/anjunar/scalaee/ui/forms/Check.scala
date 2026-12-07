package com.anjunar.scalaee.ui.forms

import com.anjunar.scalaee.ui.i18n.RuntimeMessage

import scala.concurrent.Future

/** A check of a control's value that is no constraint of the model (2.0, 8.5; D11): "is this nickname free?", "is the
  * image large enough?". It answers at once, or later with a `Future`; a later answer whose value has changed in the
  * meantime is dropped. Its message shows as Validation's do: while the control is dirty or forced (8.3).
  */
trait Check[-V]:
  def apply(value: V): Option[RuntimeMessage] | Future[Option[RuntimeMessage]]

object Check:
  /** A check that answers at once: `Some(message)` where `invalid` holds. */
  def apply[V](message: RuntimeMessage)(invalid: V => Boolean): Check[V] =
    (value: V) => if invalid(value) then Some(message) else None

  /** A check that answers later. */
  def async[V](check: V => Future[Option[RuntimeMessage]]): Check[V] =
    (value: V) => check(value)
