package com.anjunar.scalaee.ui.chart.data

/** The smallest and the largest of some values. */
private[ui] final case class Extent(min: Double, max: Double):
  def and(value: Double): Extent = Extent(Math.min(min, value), Math.max(max, value))
  def and(other: Extent): Extent = Extent(Math.min(min, other.min), Math.max(max, other.max))

private[ui] object Extent:

  /** Of those that are numbers, `None` if there is none. */
  def of(values: Array[Double]): Option[Extent] =
    var min   = Double.PositiveInfinity
    var max   = Double.NegativeInfinity
    var index = 0
    while index < values.length do
      val value = values(index)
      if value < min then min = value
      if value > max then max = value
      index += 1
    if min <= max then Some(Extent(min, max)) else None
