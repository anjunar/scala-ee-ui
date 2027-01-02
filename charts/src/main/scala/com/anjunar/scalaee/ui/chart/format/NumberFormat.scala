package com.anjunar.scalaee.ui.chart.format

/** Numbers as texts, the same on the JVM and in JavaScript: a page that a server renders is compared with what the browser
  * makes of it, and the two write a `Double` differently if they are left to themselves (`1.0` and `1`).
  *
  * For an axis and a tooltip in the notation of a country:
  * {{{
  * yAxis { tickFormat = NumberFormat.fixed(_, 2, grouping = ".", point = ",") }   // 1.234,50
  * }}}
  */
object NumberFormat:

  /** From here on a `Double` has no digits behind the point, and none for each of those before it. */
  private val Exact = 1e15

  /** With exactly this many digits behind the point, rounded; from 10^15^ on as `1.5e18`. What is no number has an empty
    * text.
    */
  def fixed(value: Double, decimals: Int, grouping: String = "", point: String = "."): String =
    write(value, decimals, grouping, point, trimmed = false)

  /** With as many digits behind the point as the number has, and this many at most. */
  def plain(value: Double, decimals: Int = 6, grouping: String = "", point: String = "."): String =
    write(value, decimals, grouping, point, trimmed = true)

  private def write(value: Double, decimals: Int, grouping: String, point: String, trimmed: Boolean): String =
    require(decimals >= 0, s"A number cannot have $decimals decimals.")
    if value.isNaN || value.isInfinite then ""
    else
      val size = Math.abs(value)
      if size >= Exact then (if value < 0 then "-" else "") + scientific(size, point)
      else
        // No more digits than a Double has; the rest are zeros.
        var known  = Math.min(decimals, 15)
        while size * Powers.ten(known) >= Exact do known -= 1
        val number = Math.round(size * Powers.ten(known))
        val digits = number.toString
        val padded = if digits.length > known then digits else "0" * (known + 1 - digits.length) + digits
        val whole  = padded.substring(0, padded.length - known)
        var behind = padded.substring(padded.length - known)
        if trimmed then
          var end = behind.length
          while end > 0 && behind.charAt(end - 1) == '0' do end -= 1
          behind = behind.substring(0, end)
        else if known < decimals then behind += "0" * (decimals - known)
        val sign = if value < 0 && number != 0 then "-" else ""
        sign + grouped(whole, grouping) + (if behind.isEmpty then "" else point + behind)

  private def grouped(whole: String, grouping: String): String =
    if grouping.isEmpty || whole.length <= 3 then whole
    else
      val first = whole.length % 3
      val parts = (if first == 0 then Nil else List(whole.substring(0, first))) ++ whole.substring(first).grouped(3)
      parts.mkString(grouping)

  private def scientific(size: Double, point: String): String =
    val exponent = Powers.exponent(size)
    val mantissa = plain(size / Powers.ten(exponent), 5, "", point)
    // 9.999999 is rounded to 10, which is the next power's 1.
    if mantissa == "10" then s"1e${exponent + 1}" else s"${mantissa}e$exponent"

/** Powers of ten without `pow` and `log10`, whose last digit may differ between two platforms. */
private[ui] object Powers:

  // What a Double holds exactly.
  private val exact = Array(1e0, 1e1, 1e2, 1e3, 1e4, 1e5, 1e6, 1e7, 1e8, 1e9, 1e10, 1e11, 1e12, 1e13, 1e14, 1e15, 1e16, 1e17,
    1e18, 1e19, 1e20, 1e21, 1e22)

  /** 10 to the power of `exponent`, which is not negative. */
  def ten(exponent: Int): Double =
    if exponent < exact.length then exact(exponent) else exact(22) * ten(exponent - 22)

  /** `value` times 10 to the power of `exponent`. Divided by the power, which is exact, where it is less than one. */
  def shift(value: Double, exponent: Int): Double =
    if exponent >= 0 then value * ten(exponent) else value / ten(-exponent)

  /** The largest exponent whose power of ten is not greater than `size`, a positive number. */
  def exponent(size: Double): Int =
    var found = 0
    while found < 308 && ten(found + 1) <= size do found += 1
    while found > -300 && shift(1, found) > size do found -= 1
    found

/** The numbers of a chart's geometry, which are parts of its width and its height from 0 to 1, as the markup writes them. A
  * chart has many: no more digits than a screen shows.
  */
private[ui] object Fraction:

  /** As a percentage with two decimals at most: `8.33%`. */
  def percent(part: Double): String =
    val out = new java.lang.StringBuilder(8)
    write(out, Math.floor(within(part) * 10000 + 0.5).toInt, 100, 2)
    out.append('%').toString

  /** As a length of a path in a space of 1000 by 1000, with one decimal at most: `541.7`. */
  def unit(out: java.lang.StringBuilder, part: Double): Unit = write(out, tenths(part))

  /** The same as a whole number of its tenths, and that as it is written. */
  def tenths(part: Double): Int                          = Math.floor(within(part) * 10000 + 0.5).toInt
  def write(out: java.lang.StringBuilder, tenths: Int): Unit = write(out, tenths, 10, 1)

  /** Far outside is as invisible as further outside, and has a shorter number. */
  private def within(part: Double): Double = if part < -10 then -10 else if part > 11 then 11 else part

  private def write(out: java.lang.StringBuilder, number: Int, divisor: Int, decimals: Int): Unit =
    val size = Math.abs(number)
    if number < 0 then out.append('-')
    out.append(size / divisor)
    var rest = size % divisor
    if rest != 0 then
      out.append('.')
      var place = divisor / 10
      while rest != 0 do
        out.append(rest / place)
        rest %= place
        place /= 10
