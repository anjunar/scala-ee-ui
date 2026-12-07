package com.anjunar.scalaee.ui.forms

/** A violation the server reported, in the JSON form of Scala EE Validation's violations (2.0, 8.4; Val. 7.3; D10).
  *
  * `path` holds member names and list indexes from the form's model. A `template` that the client's catalogues know is
  * rendered in the tree's locale with `parameters`; without one, or with one the client does not know, the control
  * shows `message`, the server's own text. 1.x's `ErrorResponse(message, path)` is such a violation without a template
  * (`ServerViolation.of`), so the forms work against a backend that still sends the old shape.
  */
final case class ServerViolation(
    path: Seq[String | Int],
    message: String,
    template: Option[String] = None,
    constraint: Option[String] = None,
    parameters: Map[String, Any] = Map.empty
) {

  /** The same violation, one step further down its path. */
  def tail: ServerViolation = copy(path = path.drop(1))
}

object ServerViolation {

  /** A violation of 1.x's shape: a message and a path of names, where a list index may be written as text. */
  def of(message: String, path: String*): ServerViolation = ServerViolation(path.toVector, message)

  /** The index a path segment stands for: an `Int`, or text of digits as 1.x sent it. */
  def index(segment: String | Int): Option[Int] = segment match {
    case i: Int    => Some(i)
    case s: String => if (s.nonEmpty && s.forall(_.isDigit)) s.toIntOption else None
  }

  /** Hands `violations` to the control their path led to. An exhausted path addresses the control itself; a remaining
    * path continues into the control when it is a form controller, and otherwise still lands on the control, the
    * closest thing to its address.
    */
  private[forms] def deliver(control: Control[?], violations: Seq[ServerViolation]): Unit =
    control match {
      case nested: FormController =>
        val (own, remaining) = violations.partition(_.path.isEmpty)
        if (own.nonEmpty) control.setServerViolations(own)
        if (remaining.nonEmpty) nested.setServerViolations(remaining)
      case _ =>
        control.setServerViolations(violations.map(_.copy(path = Nil)))
    }
}

/** The server refused a form's document with `violations`. */
final class ServerViolationException(val violations: Seq[ServerViolation])
    extends RuntimeException(violations.map(_.message).filter(_.nonEmpty).mkString(", "))
