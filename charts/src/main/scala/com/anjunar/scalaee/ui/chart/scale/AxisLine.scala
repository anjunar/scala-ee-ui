package com.anjunar.scalaee.ui.chart.scale

import com.anjunar.scalaee.ui.chart.format.TimeFormat

/** What an axis with a place for each value goes along. The type of its values brings it, so that a chart has nothing to
  * ask for, and a page without a date links no calendar.
  */
private[ui] trait AxisLine:

  /** From the first value to the last, or some room around them where they are the same. */
  def scale(first: Double, last: Double): LinearScale

  /** About `count` ticks between the ends of the scale. */
  def ticks(scale: LinearScale, count: Int): Ticks

/** Numbers; `isWhole` for those without a fraction, between which no tick lies either. */
private[ui] final class NumberLine(isWhole: Boolean) extends AxisLine:
  def scale(first: Double, last: Double): LinearScale =
    val (min, max) = NumberTicks.spread(first, last)
    LinearScale(min, max)

  def ticks(scale: LinearScale, count: Int): Ticks = NumberTicks.between(scale, count, isWhole)

/** Milliseconds since 1970; `isWhole` for days. */
private[ui] final class TimeLine(isWhole: Boolean) extends AxisLine:
  def scale(first: Double, last: Double): LinearScale =
    if last - first >= 1 then LinearScale(first, last)
    else
      // One time alone stands in the middle of an hour, and a day in the middle of two.
      val room = if isWhole then TimeFormat.Day else TimeFormat.Hour / 2
      LinearScale(first - room, last + room)

  def ticks(scale: LinearScale, count: Int): Ticks = TimeTicks.between(scale, count, isWhole)
