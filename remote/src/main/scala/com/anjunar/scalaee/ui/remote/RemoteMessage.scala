package com.anjunar.scalaee.ui.remote

import scala.util.control.NonFatal

/** A message of the browser's, read and checked as far as that goes without the page: whatever a stranger sends is
  * refused before the page's turn begins ([[Protocol]] has the form). A message that only confirms has the number 0.
  */
private[ui] final class RemoteMessage private (
    val number: Int,
    val applied: Int,
    val fields: Vector[RemoteMessage.Field],
    val address: String | Null,
    val event: String | Null,
    val details: Vector[Any],
    val path: Vector[RemoteMessage.Stop],
    val reports: Vector[RemoteMessage.Report] = Vector.empty
)

private[ui] object RemoteMessage {

  /** What a field holds, after `edits` edits: a text, what is new in a long one, or for a checkbox a boolean. */
  final class Field private[RemoteMessage] (val node: Int, val edits: Int, val value: String | Boolean | Edited)

  /** What a watch of the page's tells. */
  final class Report private[RemoteMessage] (val watch: Int, val values: Vector[Double])

  /** A node on the event's way that listens to it under this rule. */
  final class Stop private[RemoteMessage] (val node: Int, val rule: Int)

  def parse(text: String): RemoteMessage = {
    val read =
      try Wire.parse(text)
      catch { case NonFatal(_) => refuse("it is not JSON") }
    val parts  = array(read)
    val length = parts.length
    if (length == 1) new RemoteMessage(0, whole(parts(0), 1), Vector.empty, null, null, Vector.empty, Vector.empty)
    else told(parts, length)
  }

  private def told(parts: Wire.Values, length: Int): RemoteMessage = {
    if (length != 3 && length != 4 && (length < 7 || length % 2 == 0)) refuse("it has another length")
    val number  = whole(parts(0), 1)
    val applied = whole(parts(1), 0)
    val values  = array(parts(2))
    if (values.length % 3 != 0) refuse("its fields are not complete")
    val fields = Vector.tabulate(values.length / 3) { index =>
      val value = values(index * 3 + 2) match {
        case text: String     => text
        case checked: Boolean => checked
        case told             =>
          val parts = array(told)
          if (parts.length != 3) refuse("a text's change is not complete")
          parts(2) match {
            case text: String => new Edited(whole(parts(0), 0), whole(parts(1), 0), text)
            case _            => refuse("a text's change has no text")
          }
      }
      new Field(whole(values(index * 3), 1), whole(values(index * 3 + 1), 1), value)
    }
    if (fields.length > 1 && fields.map(_.node).toSet.size < fields.length) refuse("it tells of a field twice")
    if (length == 3) new RemoteMessage(number, applied, fields, null, null, Vector.empty, Vector.empty)
    else if (length == 4 && Wire.isValues(parts(3))) {
      val told    = array(parts(3))
      val reports = Vector.tabulate(told.length) { index =>
        val report = array(told(index))
        if (report.length < 2) refuse("a report is empty")
        new Report(whole(report(0), 1), Vector.tabulate(report.length - 1)(at => report(at + 1) match {
          // JSON has numbers that are none any more when they are read.
          case value: Double if !value.isNaN && !value.isInfinite => value
          case _                                                  => refuse("a report is not of numbers")
        }))
      }
      if (reports.isEmpty) refuse("it reports nothing")
      new RemoteMessage(number, applied, fields, null, null, Vector.empty, Vector.empty, reports)
    }
    else if (length == 4) {
      val address = parts(3) match {
        case text: String if Protocol.isAddress(text) => text
        case _                                        => refuse("it has gone to what is no address")
      }
      new RemoteMessage(number, applied, fields, address, null, Vector.empty, Vector.empty)
    }
    else {
      val event = parts(3) match {
        case name: String if name.nonEmpty => name
        case _                             => refuse("its event has no name")
      }
      val said    = array(parts(4))
      val details = Vector.tabulate(said.length) { index =>
        said(index) match {
          case value @ (_: String | _: Double) => value
          case _                               => refuse("a detail is not a value")
        }
      }
      val path = Vector.tabulate((length - 5) / 2) { index =>
        new Stop(whole(parts(index * 2 + 5), 1), whole(parts(index * 2 + 6), 0))
      }
      new RemoteMessage(number, applied, fields, null, event, details, path)
    }
  }

  private def refuse(reason: String): Nothing = throw new RemoteProtocolException(s"Not a message of a player: $reason.")

  private def array(value: Any): Wire.Values = if (Wire.isValues(value)) Wire.values(value) else refuse("an array is missing")

  private def whole(value: Any, least: Int): Int = value match {
    case number: Double if number >= least && number <= Int.MaxValue && number == Math.floor(number) => number.toInt
    case _                                                                                          => refuse("a number is missing")
  }
}
