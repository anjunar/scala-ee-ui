package com.anjunar.scalaee.ui.chart.scale

import com.anjunar.scalaee.ui.chart.format.{NumberFormat, Powers, TimeFormat}

/** The values an axis names, in order, and what it calls them. */
private[ui] final class Ticks(val values: Vector[Double], val label: Double => String, /** For a text that is more exact than
    * the ticks': how many digits the ticks have behind the point. */ val decimals: Int = 0)

/** Ticks at round numbers: 1, 2 or 5 times a power of ten apart. P. Heckbert, "Nice Numbers for Graph Labels", Graphics
  * Gems, 1990.
  */
private[ui] object NumberTicks:

  /** `digit` times 10 to the power of `exponent`, and the ticks as multiples of it. A tick is counted and then multiplied,
    * or divided by a power that a `Double` holds: 0.1 added up three times is not 0.3.
    */
  private final class Step(digit: Int, exponent: Int):
    def value(index: Double): Double = if index == 0 then 0 else Powers.shift(index * digit, exponent)
    def index(value: Double): Double =
      val exact   = Powers.shift(value, -exponent) / digit
      val nearest = Math.floor(exact + 0.5)
      if Math.abs(exact - nearest) < 1e-6 then nearest else exact
    def decimals: Int = Math.max(0, -exponent)

  private def step(min: Double, max: Double, count: Int, isWhole: Boolean): Step =
    val wanted = (max - min) / count
    if isWhole && wanted < 1.5 then new Step(1, 0)
    else
      val exponent = Powers.exponent(wanted)
      val digit    = Powers.shift(wanted, -exponent)
      if digit < 1.5 then new Step(1, exponent)
      else if digit < 3 then new Step(2, exponent)
      else if digit < 7 then new Step(5, exponent)
      else new Step(1, exponent + 1)

  private def ticks(step: Step, from: Double, to: Double): Ticks =
    val values = Vector.tabulate((to - from).toInt + 1)(k => step.value(from + k))
    new Ticks(values, NumberFormat.fixed(_, step.decimals), step.decimals)

  /** The round numbers from `min` to `max`, about `count` of them. */
  def between(scale: LinearScale, count: Int, isWhole: Boolean): Ticks =
    val by = step(scale.min, scale.max, count, isWhole)
    // None of what is a tick only because the step is so long that the scale hardly is anything beside it.
    val found = ticks(by, Math.ceil(by.index(scale.min)), Math.floor(by.index(scale.max)))
    new Ticks(found.values.filter(value => Math.abs(scale.at(value) - 0.5) < 0.501), found.label, found.decimals)

  /** A scale for values from `min` to `max`, longer where that makes its ends round numbers, and its ticks. An end that is
    * `fixed` stays as it is. Values that are all the same get some room around them. `isWhole` for numbers without a
    * fraction, between which no tick lies either.
    */
  def around(
      min: Double,
      max: Double,
      count: Int,
      isMinFixed: Boolean = false,
      isMaxFixed: Boolean = false,
      isWhole: Boolean = false
  ): (LinearScale, Ticks) =
    val (low, high) = spread(min, max, isMinFixed, isMaxFixed)
    val by          = step(low, high, count, isWhole)
    val first       = Math.floor(by.index(low))
    val last        = Math.ceil(by.index(high))
    val scale       = LinearScale(if isMinFixed then low else by.value(first), if isMaxFixed then high else by.value(last))
    (scale, ticks(by, if isMinFixed then Math.ceil(by.index(low)) else first, if isMaxFixed then Math.floor(by.index(high)) else last))

  /** `min` and `max`, apart: the same value twice, or two that a `Double` can hardly tell apart, have no scale. Nor have
    * numbers whose distance is more than a `Double` holds; who needs more than 10^300^ sees it at the edge.
    */
  def spread(from: Double, to: Double, isMinFixed: Boolean = false, isMaxFixed: Boolean = false): (Double, Double) =
    val min  = Math.max(-1e300, Math.min(1e300, from))
    val max  = Math.max(-1e300, Math.min(1e300, to))
    val size = Math.max(Math.abs(min), Math.abs(max))
    if max - min > size * 1e-12 && max - min > 1e-290 then (min, max)
    else
      val room = if size < 1e-280 then 1 else size * 0.1
      if isMinFixed then (min, min + room)
      else if isMaxFixed then (max - room, max)
      else if size < 1e-280 then (0, 1)
      else (min - room, max + room)

/** Ticks where the calendar and the clock have round numbers: full hours, days, Mondays, firsts of a month, years. */
private[ui] object TimeTicks:
  import TimeFormat.{Day, Hour, Minute, Second}

  private enum Part:
    case Time, Date, Week, Month, Year

  /** `count` of a part; `length` is how long it is, on average for months and years. */
  private final case class Step(part: Part, count: Int, length: Double)

  private val steps: Vector[Step] =
    Vector(1, 5, 15, 30).map(n => Step(Part.Time, n * 1000, n * Second)) ++
      Vector(1, 5, 15, 30).map(n => Step(Part.Time, n * 60000, n * Minute)) ++
      Vector(1, 3, 6, 12).map(n => Step(Part.Time, n * 3600000, n * Hour)) ++
      Vector(1, 2).map(n => Step(Part.Date, n, n * Day)) ++
      Vector(Step(Part.Week, 1, 7 * Day)) ++
      Vector(1, 3).map(n => Step(Part.Month, n, n * 30.436875 * Day))
  private val firstOfDays = steps.indexWhere(_.part == Part.Date)
  private val year        = 365.2425 * Day

  /** The ticks from `min` to `max`, about `count` of them; `isWhole` for days, between which there is nothing. */
  def between(scale: LinearScale, count: Int, isWhole: Boolean): Ticks =
    val wanted = (scale.max - scale.min) / count
    if wanted < Second && !isWhole then
      val round = NumberTicks.between(scale, count, isWhole = true)
      new Ticks(round.values, TimeFormat.clock(_, seconds = true, millis = true))
    else
      val from  = if isWhole then firstOfDays else 0
      val after = steps.indexWhere(_.length >= wanted, from)
      // Of the two around it the one that is nearer by its ratio; beyond the last, years.
      val step =
        if after < 0 then
          if wanted / steps.last.length < year / wanted then steps.last else years(wanted / year)
        else if after > from && wanted / steps(after - 1).length < steps(after).length / wanted then steps(after - 1)
        else steps(after)
      new Ticks(places(step, scale.min, scale.max), label(step))

  /** 1, 2 or 5 times a power of ten, in years. */
  private def years(wanted: Double): Step =
    val size     = Math.max(1, wanted)
    val exponent = Powers.exponent(size)
    val digit    = size / Powers.ten(exponent)
    val count    = (if digit < 1.5 then 1 else if digit < 3 then 2 else if digit < 7 then 5 else 10) * Powers.ten(exponent).toInt
    Step(Part.Year, count, count * year)

  private def places(step: Step, min: Double, max: Double): Vector[Double] =
    val from      = TimeFormat.date(Math.floor(min / Day))
    val at: Double => Double = step.part match
      case Part.Time  => index => index * step.count
      case Part.Date  => index => index * step.count * Day
      case Part.Week  => index => (index * 7 - 3) * Day // the first of January 1970 was a Thursday
      case Part.Month =>
        index =>
          val months = index * step.count
          val year   = Math.floor(months / 12)
          TimeFormat.daysTo(year.toInt, (months - year * 12).toInt + 1) * Day
      case Part.Year => index => TimeFormat.daysTo((index * step.count).toInt, 1) * Day
    // The last place that is not after `min`, and then on from there.
    var index = step.part match
      case Part.Time  => Math.floor(min / step.count)
      case Part.Date  => Math.floor(min / (step.count * Day))
      case Part.Week  => Math.floor((min / Day + 3) / 7)
      case Part.Month => Math.floor((from.year * 12.0 + from.month - 1) / step.count)
      case Part.Year  => Math.floor(from.year.toDouble / step.count)
    if at(index) < min then index += 1
    Vector.unfold(index)(next => Option.when(at(next) <= max)((at(next), next + 1)))

  private def label(step: Step): Double => String = step.part match
    case Part.Year             => TimeFormat.year
    case Part.Month            => TimeFormat.month
    case Part.Date | Part.Week => TimeFormat.day
    // At midnight the day, which the other times do not say.
    case Part.Time =>
      val seconds = step.length < Minute
      time => if time % Day == 0 then TimeFormat.day(time) else TimeFormat.clock(time, seconds, millis = false)
