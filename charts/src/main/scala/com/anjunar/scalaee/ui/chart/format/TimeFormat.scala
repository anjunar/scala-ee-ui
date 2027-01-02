package com.anjunar.scalaee.ui.chart.format

/** Days of the calendar and times of the day, from milliseconds since 1970 and as texts in the order of ISO 8601. The
  * calendar is ten lines of whole numbers and no `java.time`, which would come into every page that has a chart.
  */
private[ui] object TimeFormat:
  final val Second = 1000.0
  final val Minute = 60 * Second
  final val Hour   = 60 * Minute
  final val Day    = 24 * Hour

  /** A day of the Gregorian calendar; `month` and `day` count from 1. */
  final case class Date(year: Int, month: Int, day: Int)

  /** The day that is `days` after the first of January 1970. H. Hinnant, "chrono-Compatible Low-Level Date Algorithms": an
    * era of 400 years always has the same number of days, and a year that begins in March has its leap day at its end.
    */
  def date(days: Double): Date =
    val shifted    = days + 719468
    val era        = Math.floor(shifted / 146097)
    val dayOfEra   = (shifted - era * 146097).toInt
    val yearOfEra  = (dayOfEra - dayOfEra / 1460 + dayOfEra / 36524 - dayOfEra / 146096) / 365
    val dayOfYear  = dayOfEra - (365 * yearOfEra + yearOfEra / 4 - yearOfEra / 100)
    val fromMarch  = (5 * dayOfYear + 2) / 153
    val day        = dayOfYear - (153 * fromMarch + 2) / 5 + 1
    val month      = if fromMarch < 10 then fromMarch + 3 else fromMarch - 9
    Date((era * 400).toInt + yearOfEra + (if month <= 2 then 1 else 0), month, day)

  /** How many days the first of a month is after the first of January 1970. */
  def daysTo(year: Int, month: Int): Double =
    val fromMarch = if month <= 2 then year - 1 else year
    val era       = Math.floor(fromMarch / 400.0)
    val yearOfEra = (fromMarch - era * 400).toInt
    val dayOfYear = (153 * (if month > 2 then month - 3 else month + 9) + 2) / 5
    era * 146097 + (yearOfEra * 365 + yearOfEra / 4 - yearOfEra / 100 + dayOfYear) - 719468

  def year(time: Double): String =
    val year = date(Math.floor(time / Day)).year
    if year < 0 then "-" + digits(-year, 4) else if year > 9999 then s"+$year" else digits(year, 4)

  def month(time: Double): String = s"${year(time)}-${digits(date(Math.floor(time / Day)).month, 2)}"

  def day(time: Double): String = s"${month(time)}-${digits(date(Math.floor(time / Day)).day, 2)}"

  /** The time of the day, to the minute, the second or the millisecond. */
  def clock(time: Double, seconds: Boolean, millis: Boolean): String =
    val ofDay   = (time - Math.floor(time / Day) * Day).toInt
    val minutes = s"${digits(ofDay / 3600000, 2)}:${digits(ofDay / 60000 % 60, 2)}"
    if millis then s"$minutes:${digits(ofDay / 1000 % 60, 2)}.${digits(ofDay % 1000, 3)}"
    else if seconds then s"$minutes:${digits(ofDay / 1000 % 60, 2)}"
    else minutes

  /** The day and the time of it, as exact as it is. */
  def full(time: Double): String =
    if time.isNaN then ""
    else
      val ofMinute = time - Math.floor(time / Minute) * Minute
      s"${day(time)} ${clock(time, seconds = ofMinute != 0, millis = ofMinute % Second != 0)}"

  private def digits(number: Int, count: Int): String =
    val text = number.toString
    if text.length >= count then text else "0" * (count - text.length) + text
