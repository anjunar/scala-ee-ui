package com.anjunar.scalaee.ui.chart.scale

/** A line from `min` to `max`, which is greater. */
private[ui] final class LinearScale(val min: Double, val max: Double):
  require(min < max, s"A scale from $min to $max has no length.")

  private val span = max - min

  /** The place of a value: 0 is `min`, 1 is `max`, and what lies outside is less or more. */
  def at(value: Double): Double = (value - min) / span

  /** The same, and the nearer end for what lies outside. */
  def within(value: Double): Double = Math.min(1, Math.max(0, at(value)))

  override def equals(other: Any): Boolean = other match
    case scale: LinearScale => scale.min == min && scale.max == max
    case _                  => false
  override def hashCode: Int = min.hashCode * 31 + max.hashCode
  override def toString: String = s"LinearScale($min, $max)"

/** One band of the same width for each of `count` rows. */
private[ui] final case class BandScale(count: Int):
  def start(index: Int): Double  = index.toDouble / count
  def center(index: Int): Double = (index + 0.5) / count
  def width: Double              = 1.0 / count
