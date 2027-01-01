package com.anjunar.scalaee.ui.chart.shape

import com.anjunar.scalaee.ui.chart.Curve
import com.anjunar.scalaee.ui.chart.format.Fraction

/** The points of a line: parts of the width from the left and of the height from the bottom, from 0 to 1. Where `breaks`
  * says so the line does not come from the point before.
  */
private[ui] final class LinePoints(val xs: Array[Double], val ys: Array[Double], val breaks: Array[Boolean]):
  def length: Int = xs.length

/** A line as SVG's path data, in a space of 1000 by 1000 with its origin at the upper left. */
private[ui] object LinePath:

  def line(points: LinePoints, curve: Curve): String =
    val out   = new java.lang.StringBuilder(points.length * 12)
    var start = 0
    while start < points.length do
      var end = start + 1
      while end < points.length && !points.breaks(end) do end += 1
      move(out, points, start)
      // A point between two gaps has no line; one of no length shows as a dot, since the line's ends are round.
      if end == start + 1 then out.append("h0")
      else
        curve match
          case Curve.Linear => straight(out, points, start, end)
          case Curve.Step   => steps(out, points, start, end)
          case Curve.Smooth => smooth(out, points, start, end)
      start = end
    out.toString

  /** A dot at each point: a line of no length with round ends. All of them are one element. */
  def dots(points: LinePoints): String =
    val out   = new java.lang.StringBuilder(points.length * 14)
    var index = 0
    while index < points.length do
      move(out, points, index)
      out.append("h0")
      index += 1
    out.toString

  /** Lines across the whole width at these heights, and down the whole height at these places. */
  def grid(heights: Vector[Double], places: Vector[Double]): String =
    val out = new java.lang.StringBuilder(heights.length * 14)
    heights.foreach { height =>
      out.append("M0 ")
      Fraction.unit(out, 1 - height)
      out.append("H1000")
    }
    places.foreach { place =>
      out.append('M')
      Fraction.unit(out, place)
      out.append(" 0V1000")
    }
    out.toString

  private def move(out: java.lang.StringBuilder, points: LinePoints, index: Int): Unit =
    out.append('M')
    pair(out, points.xs(index), points.ys(index))

  private def pair(out: java.lang.StringBuilder, x: Double, y: Double): Unit =
    Fraction.unit(out, x)
    out.append(' ')
    Fraction.unit(out, 1 - y)

  private def straight(out: java.lang.StringBuilder, points: LinePoints, start: Int, end: Int): Unit =
    var index = start + 1
    while index < end do
      out.append('L')
      pair(out, points.xs(index), points.ys(index))
      index += 1

  private def steps(out: java.lang.StringBuilder, points: LinePoints, start: Int, end: Int): Unit =
    var index = start + 1
    while index < end do
      out.append('H')
      Fraction.unit(out, points.xs(index))
      out.append('V')
      Fraction.unit(out, 1 - points.ys(index))
      index += 1

  /** A cubic between each two points with the slopes of M. Steffen, "A simple method for monotonic interpolation in one
    * dimension", Astronomy and Astrophysics 239, 1990: none is more than twice as steep as the straight lines next to it,
    * and it is flat where they turn, so the curve stays between its points. Where x does not grow there is no such curve,
    * and the line is straight.
    */
  private def smooth(out: java.lang.StringBuilder, points: LinePoints, start: Int, end: Int): Unit =
    val xs     = points.xs
    val ys     = points.ys
    val slopes = new Array[Double](end - start)
    def width(index: Int): Double    = xs(index + 1) - xs(index)
    def straight(index: Int): Double = if width(index) > 0 then (ys(index + 1) - ys(index)) / width(index) else 0
    var index = start + 1
    while index < end - 1 do
      val before = straight(index - 1)
      val after  = straight(index)
      slopes(index - start) =
        if before * after <= 0 then 0
        else
          val left  = width(index - 1)
          val right = width(index)
          val mean  = (before * right + after * left) / (left + right)
          Math.signum(before) * Math.min(Math.abs(mean), 2 * Math.min(Math.abs(before), Math.abs(after)))
      index += 1
    // At an end the curve has no turn of its own: the slope that leaves it unbent there.
    val last = end - start - 1
    slopes(0) = if last == 1 then straight(start) else (3 * straight(start) - slopes(1)) / 2
    slopes(last) = if last == 1 then straight(start) else (3 * straight(end - 2) - slopes(last - 1)) / 2
    index = start
    while index < end - 1 do
      val third = width(index) / 3
      if third > 0 then
        out.append('C')
        pair(out, xs(index) + third, ys(index) + slopes(index - start) * third)
        out.append(' ')
        pair(out, xs(index + 1) - third, ys(index + 1) - slopes(index + 1 - start) * third)
        out.append(' ')
      else out.append('L')
      pair(out, xs(index + 1), ys(index + 1))
      index += 1
