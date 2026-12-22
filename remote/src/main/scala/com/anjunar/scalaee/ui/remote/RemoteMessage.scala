package com.anjunar.scalaee.ui.remote

import scala.util.control.NonFatal

/** A message of the browser's, read and checked as far as that goes without the page: whatever a stranger sends is
  * refused before the page's turn begins ([[Protocol]] has the form).
  */
private[ui] final class RemoteMessage private (
    val number: Int,
    val applied: Int,
    val fields: Vector[RemoteMessage.Field],
    val node: Int,
    val event: String | Null,
    val details: Vector[Any]
)

private[ui] object RemoteMessage {

  /** What a field holds, after `edits` edits: a text, or for a checkbox a boolean. */
  final class Field private[RemoteMessage] (val node: Int, val edits: Int, val value: String | Boolean)

  def parse(text: String): RemoteMessage = {
    val read =
      try Wire.parse(text)
      catch { case NonFatal(_) => refuse("it is not JSON") }
    val parts  = array(read)
    val length = parts.length
    if (length < 3 || length == 4) refuse("it has another length")
    val number = whole(parts(0), 1)
    val applied = whole(parts(1), 0)
    val values  = array(parts(2))
    if (values.length % 3 != 0) refuse("its fields are not complete")
    val fields = Vector.tabulate(values.length / 3) { index =>
      val value = values(index * 3 + 2) match {
        case text: String     => text
        case checked: Boolean => checked
        case _                => refuse("a field holds neither a text nor a boolean")
      }
      new Field(whole(values(index * 3), 1), whole(values(index * 3 + 1), 1), value)
    }
    if (length == 3) new RemoteMessage(number, applied, fields, 0, null, Vector.empty)
    else {
      val event = parts(4) match {
        case name: String if name.nonEmpty => name
        case _                             => refuse("its event has no name")
      }
      val details = Vector.tabulate(length - 5) { index =>
        parts(index + 5) match {
          case value @ (null | _: String | _: Boolean | _: Double) => value
          case _                                                   => refuse("a detail is not a value")
        }
      }
      new RemoteMessage(number, applied, fields, whole(parts(3), 1), event, details)
    }
  }

  private def refuse(reason: String): Nothing = throw new RemoteProtocolException(s"Not a message of a player: $reason.")

  private def array(value: Any): Wire.Values = if (Wire.isValues(value)) Wire.values(value) else refuse("an array is missing")

  private def whole(value: Any, least: Int): Int = value match {
    case number: Double if number >= least && number <= Int.MaxValue && number == Math.floor(number) => number.toInt
    case _                                                                                          => refuse("a number is missing")
  }
}
