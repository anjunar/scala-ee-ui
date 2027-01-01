package com.anjunar.scalaee.ui.chart

import com.anjunar.scalaee.ui.chart.format.{NumberFormat, TimeFormat}

import java.time.{Instant, LocalDate, LocalDateTime, LocalTime}

/** What an x axis is: one band for each row, or a line of numbers or of time, on which each row has its place. */
enum AxisKind:
  case Band, Number, Time

/** What a type is on an x axis. The type of the axis's selector decides it: a text, an enum's case or a `Boolean` is a band,
  * a number has its place on a line of numbers, a date or a time on one of time.
  *
  * A type of an application's own gets its instance from [[ChartValue.band]], [[ChartValue.number]] or [[ChartValue.time]]:
  * {{{
  * given ChartValue[Celsius] = ChartValue.number(_.degrees, Celsius(_))
  * }}}
  */
final class ChartValue[V] private[ui] (
    val kind: AxisKind,
    /** Where the value is on its line: a number as it is, a time in milliseconds since 1970; `NaN` for a band. */
    private[ui] val position: V => Double,
    /** The value at a place of the line, for the text of a tick there; a band has no such places. */
    private[ui] val at: Double => V,
    /** What the value is called where nobody says otherwise. */
    private[ui] val label: V => String,
    /** Whether nothing lies between two neighbours, numbers without a fraction or days: no tick does either. */
    private[ui] val isWhole: Boolean
)

private[chart] trait LowPriorityChartValues:

  /** Any other number. */
  given numeric[V](using numeric: Numeric[V]): ChartValue[V] =
    ChartValue.number(
      numeric.toDouble,
      place => numeric.parseString(NumberFormat.plain(place, 12)).getOrElse(numeric.fromInt(place.toInt))
    )

object ChartValue extends LowPriorityChartValues:

  /** A band for each row, called what `label` says. */
  def band[V](label: V => String): ChartValue[V] =
    new ChartValue(
      AxisKind.Band,
      _ => Double.NaN,
      _ => throw new UnsupportedOperationException("A band axis has no value between its rows."),
      label,
      isWhole = false
    )

  /** A place on a line of numbers. `at` is `position`'s way back: an axis asks for the values at its ticks. */
  def number[V](position: V => Double, at: Double => V): ChartValue[V] =
    new ChartValue(AxisKind.Number, position, at, value => NumberFormat.plain(position(value), 6), isWhole = false)

  /** A place on a line of time, in milliseconds since the beginning of 1970. */
  def time[V](position: V => Double, at: Double => V): ChartValue[V] =
    new ChartValue(AxisKind.Time, position, at, value => TimeFormat.full(position(value)), isWhole = false)

  private def whole[V](position: V => Double, at: Double => V): ChartValue[V] =
    new ChartValue(AxisKind.Number, position, at, value => NumberFormat.plain(position(value), 0), isWhole = true)

  // Each in a method of its own, so that a page links java.time only if one of its axes shows a date.

  given string: ChartValue[String]                               = band(value => if value == null then "" else value)
  given boolean: ChartValue[Boolean]                             = band(_.toString)
  given enumeration[E <: scala.reflect.Enum]: ChartValue[E]      = band(_.toString)

  given int: ChartValue[Int]               = whole(_.toDouble, _.toInt)
  given long: ChartValue[Long]             = whole(_.toDouble, _.toLong)
  given double: ChartValue[Double]         = number(identity, identity)
  given float: ChartValue[Float]           = number(_.toDouble, _.toFloat)
  given bigDecimal: ChartValue[BigDecimal] = number(_.toDouble, place => BigDecimal(NumberFormat.plain(place, 12)))

  given localDate: ChartValue[LocalDate] =
    new ChartValue(
      AxisKind.Time,
      _.toEpochDay * TimeFormat.Day,
      place => LocalDate.ofEpochDay(Math.floor(place / TimeFormat.Day).toLong),
      value => TimeFormat.day(value.toEpochDay * TimeFormat.Day),
      isWhole = true
    )

  /** As the clock on the wall shows it, without a zone. */
  given localDateTime: ChartValue[LocalDateTime] = time(
    value => value.toLocalDate.toEpochDay * TimeFormat.Day + Math.floor(value.toLocalTime.toNanoOfDay / 1e6),
    place =>
      val days = Math.floor(place / TimeFormat.Day)
      LocalDateTime.of(LocalDate.ofEpochDay(days.toLong), LocalTime.ofNanoOfDay(((place - days * TimeFormat.Day) * 1e6).toLong))
  )

  /** In UTC. */
  given instant: ChartValue[Instant] = time(
    value => value.getEpochSecond * 1000.0 + Math.floor(value.getNano / 1e6),
    place => Instant.ofEpochMilli(place.toLong)
  )
