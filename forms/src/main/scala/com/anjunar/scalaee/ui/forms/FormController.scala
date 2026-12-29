package com.anjunar.scalaee.ui.forms

import com.anjunar.scalaee.property.ReadOnlyListProperty
import com.anjunar.scalaee.validation.Violation

/** What a form, a sub-form, a field set and an array form share: controls register with the innermost one, which binds
  * them, and the server's violations are routed along it.
  */
trait FormController {

  def prefix: String

  def register(field: Control[?]): Unit

  def unregister(field: Control[?]): Unit

  /** Every control that did not find its model property, this controller's and its nested ones'. */
  def validateBindings(): Seq[String]

  /** Routes `violations` by their paths: names lead to fields, indexes to an array form's items (D10). */
  def setServerViolations(violations: Seq[ServerViolation]): Unit

  /** Removes the server's violations and the forced display, here and below. */
  def clearErrors(): Unit

  /** Back to untouched: not dirty, not focused, not forced, no server violations, here and below. */
  def resetInteractionState(): Unit

  /** Live-validation violation streams inherited from enclosing forms, paired with their segment prefix up to this
    * controller, so contextual constraints declared on an outer aggregate reach nested sub-forms and array rows.
    */
  private[forms] def setParentLiveStreams(streams: Vector[(Vector[Any], ReadOnlyListProperty[Violation])]): Unit = ()

}
