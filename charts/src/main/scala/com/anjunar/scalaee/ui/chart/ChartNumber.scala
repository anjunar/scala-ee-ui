package com.anjunar.scalaee.ui.chart

/** What a series can show: every number, and one that may be missing, an `Option`. `NaN` stands for a missing one, and so
  * does an infinite one, which has no place on an axis.
  */
trait ChartNumber[V]:
  def toDouble(value: V): Double

object ChartNumber:

  given number[V](using numeric: Numeric[V]): ChartNumber[V] with
    def toDouble(value: V): Double = finite(numeric.toDouble(value))

  given option[V](using number: ChartNumber[V]): ChartNumber[Option[V]] with
    def toDouble(value: Option[V]): Double = value match
      case Some(present) => number.toDouble(present)
      case None          => Double.NaN

  private def finite(value: Double): Double = if value.isInfinite then Double.NaN else value
