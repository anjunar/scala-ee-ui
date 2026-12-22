package com.anjunar.scalaee.ui.router

import java.util.UUID

import scala.annotation.implicitNotFound
import scala.compiletime.{constValueTuple, summonAll}
import scala.deriving.Mirror

/** How a value stands in an address as one text: a segment of a page's path, or the value of a query parameter.
  *
  * Both directions belong together: what [[write]] makes of a value, [[read]] makes the value of again. The text is the
  * plain one; the address encodes it, and the router has decoded it. Given for `String`, `Int`, `Long`, `Boolean` and
  * `UUID`; an enum of plain cases derives it (`derives PathValue`); any other type takes one line with
  * [[PathValue.of]], in its own companion or in the contract's.
  */
@implicitNotFound(
  "An address cannot carry a ${T}: there is no given PathValue[${T}]. PathValue.of writes one; an enum `derives PathValue`."
)
trait PathValue[T] {
  def write(value: T): String

  /** `None` where the text names no value. The router then goes on as if the page had another address. */
  def read(text: String): Option[T]
}

object PathValue {

  def of[T](write: T => String)(read: String => Option[T]): PathValue[T] =
    new Written(write, read)

  given PathValue[String] = of[String](identity)(Some(_))

  given PathValue[Boolean] = of[Boolean](_.toString)(_.toBooleanOption)

  // A number has one spelling: `/products/007` is no second address of `/products/7`.
  given PathValue[Int] = of[Int](_.toString)(text => text.toIntOption.filter(_.toString == text))

  given PathValue[Long] = of[Long](_.toString)(text => text.toLongOption.filter(_.toString == text))

  // `UUID.fromString` also takes shortened groups, which `toString` writes in full.
  given PathValue[UUID] = of[UUID](_.toString)(text =>
    try Some(UUID.fromString(text)).filter(_.toString.equalsIgnoreCase(text))
    catch { case _: IllegalArgumentException => None }
  )

  /** An enum's cases, or a sealed trait's objects, by their names. */
  inline def derived[T](using mirror: Mirror.SumOf[T]): PathValue[T] =
    byName(
      constValueTuple[mirror.MirroredElemLabels].toList.map(_.toString),
      summonAll[Tuple.Map[mirror.MirroredElemTypes, ValueOf]].toList.map(_.asInstanceOf[ValueOf[T]].value)
    )

  /** What [[derived]] makes. */
  def byName[T](names: List[String], values: List[T]): PathValue[T] = {
    val valueOf = names.zip(values).toMap
    val nameOf  = values.zip(names).toMap
    of[T](nameOf)(valueOf.get)
  }

  private final class Written[T](to: T => String, from: String => Option[T]) extends PathValue[T] {
    def write(value: T): String         = to(value)
    def read(text: String): Option[T] = from(text)
  }
}
