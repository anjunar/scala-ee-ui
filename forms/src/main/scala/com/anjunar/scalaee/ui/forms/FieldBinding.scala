package com.anjunar.scalaee.ui.forms

import com.anjunar.scalaee.property.path.{PathStep, PropertyPath}

/** How a control finds its model's property when its form binds it (2.0, 7.2; D4, D5). A typed selector gives a path
  * and the converter between the property's type and the control's; a control written by name gives the name and
  * binds only to a holder of its own type.
  */
sealed trait FieldBinding {

  /** The control's name: the path's last member, or the name it was given. */
  def name: String
}

object FieldBinding {

  /** A field written as a typed selector: the path the selector names and the converter the call site found. */
  final class ByPath[M, V, C] private[forms] (val path: PropertyPath[M, ?], val converter: Converter[V, C]) extends FieldBinding {
    val name: String = memberName(path)
    override def toString: String = s"ByPath(${path.render})"
  }

  /** A case-class field path, edited by replacing the form's immutable aggregate. */
  final class ByValuePath[M, V, C] private[forms] (val path: PropertyPath[M, ?], val converter: Converter[V, C]) extends FieldBinding {
    val names: Vector[String] = path.steps.map {
      case PathStep.Member(name) => name
      case _ => throw new IllegalArgumentException(s"${path.render}: an editable value path contains only members")
    }.toVector
    require(names.nonEmpty, s"${path.render}: a field requires a member")
    val name: String = names.mkString(".")
  }

  /** A field written by name (2.0, 7.2: generated forms), bound to a holder of the control's own type, or to a list
    * holder (D5). It also binds to an `Option` of its own type, where `None` is the control's empty value: no nested
    * model for a sub-form, empty text for a text field.
    */
  final class ByName private[forms] (val name: String) extends FieldBinding {
    override def toString: String = s"ByName($name)"
  }

  def path[M, V, C](path: PropertyPath[M, ?], converter: Converter[V, C]): ByPath[M, V, C] = new ByPath(path, converter)

  def valuePath[M, V, C](path: PropertyPath[M, ?], converter: Converter[V, C]): ByValuePath[M, V, C] =
    new ByValuePath(path, converter)

  def byName(name: String): ByName = new ByName(name)

  /** The last member of `path`, which is the control's name in the DOM and in the server's violation paths (2.0, 7.2). */
  def memberName(path: PropertyPath[?, ?]): String =
    path.steps.lastOption match {
      case Some(PathStep.Member(name)) => name
      case _ => throw new IllegalArgumentException(s"${path.render}: a field's path ends with a member")
    }
}
