package com.anjunar.scalaee.ui.memory

import java.util.UUID

import scala.annotation.implicitNotFound
import scala.compiletime.{constValueTuple, summonAll}
import scala.deriving.Mirror

/** How a value that a page remembers is written down ([[remembered]]).
  *
  * Both directions belong together: what [[write]] makes of a value, [[read]] makes the value of again. Given for `String`,
  * the numbers, `Boolean`, `UUID`, and for an `Option`, a `Seq` and a `Set` of such values; an enum of plain cases derives
  * it (`derives Remembered`); any other type takes one line with [[Remembered.of]].
  */
@implicitNotFound(
  "A page cannot remember a ${T}: there is no given Remembered[${T}]. Remembered.of writes one; an enum `derives Remembered`. The model of a form is remembered by the form."
)
trait Remembered[T] {
  def write(value: T): String

  /** `None` where the text names no value, as after a release that no longer knows it: the value begins anew then. */
  def read(text: String): Option[T]
}

object Remembered {

  def of[T](write: T => String)(read: String => Option[T]): Remembered[T] = new Written(write, read)

  given Remembered[String]     = of[String](identity)(Some(_))
  given Remembered[Boolean]    = of[Boolean](_.toString)(_.toBooleanOption)
  given Remembered[Int]        = of[Int](_.toString)(_.toIntOption)
  given Remembered[Long]       = of[Long](_.toString)(_.toLongOption)
  given Remembered[Double]     = of[Double](_.toString)(_.toDoubleOption)
  given Remembered[BigDecimal] = of[BigDecimal](_.toString)(attempt(BigDecimal(_)))
  given Remembered[UUID]       = of[UUID](_.toString)(attempt(UUID.fromString))

  given [T](using one: Remembered[T]): Remembered[Option[T]] =
    of[Option[T]](_.fold("")(value => "=" + one.write(value)))(text =>
      if (text.isEmpty) Some(None) else one.read(text.substring(1)).map(Some(_))
    )

  given [T](using one: Remembered[T]): Remembered[Seq[T]] = of[Seq[T]](values => join(values.map(one.write)))(all(one))
  given [T](using one: Remembered[T]): Remembered[Set[T]] =
    of[Set[T]](values => join(values.toSeq.map(one.write)))(text => all(one)(text).map(_.toSet))

  /** An enum's cases, or a sealed trait's objects, by their names. */
  inline def derived[T](using mirror: Mirror.SumOf[T]): Remembered[T] =
    byName(
      constValueTuple[mirror.MirroredElemLabels].toList.map(_.toString),
      summonAll[Tuple.Map[mirror.MirroredElemTypes, ValueOf]].toList.map(_.asInstanceOf[ValueOf[T]].value)
    )

  /** What [[derived]] makes. */
  def byName[T](names: List[String], values: List[T]): Remembered[T] = {
    val valueOf = names.zip(values).toMap
    val nameOf  = values.zip(names).toMap
    of[T](nameOf)(valueOf.get)
  }

  private final class Written[T](to: T => String, from: String => Option[T]) extends Remembered[T] {
    def write(value: T): String       = to(value)
    def read(text: String): Option[T] = from(text)
  }

  private def attempt[T](read: String => T)(text: String): Option[T] =
    try Some(read(text))
    catch { case _: IllegalArgumentException => None }

  // Each part with its length before it: a part may hold any character.
  private def join(parts: Seq[String]): String = parts.map(part => s"${part.length}:$part").mkString

  /** Every part that still names a value. */
  private def all[T](one: Remembered[T])(text: String): Option[Seq[T]] = {
    val values = Vector.newBuilder[T]
    var at     = 0
    while (at < text.length) {
      val colon  = text.indexOf(':', at)
      val length = if (colon < 0) None else text.substring(at, colon).toIntOption
      length match {
        case Some(n) if n >= 0 && colon + 1 + n <= text.length =>
          one.read(text.substring(colon + 1, colon + 1 + n)).foreach(values += _)
          at = colon + 1 + n
        case _ => return None
      }
    }
    Some(values.result())
  }
}
