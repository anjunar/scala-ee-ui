package com.anjunar.scalaee.ui.chart

import com.anjunar.scalaee.property.Tracking
import com.anjunar.scalaee.ui.chart.data.BarLayout
import com.anjunar.scalaee.ui.chart.format.Fraction
import com.anjunar.scalaee.ui.svg.{G, Rect}

/** A bar for each row, from zero to its value. */
final class BarSeries[T] private[ui] (chart: CartesianChart[T], valueOf: T => Double) extends ChartSeries[T](chart, valueOf):
  private[ui] def needsBands: Boolean                   = true
  private[ui] def startsAtZero: Boolean                 = true
  private[ui] def layer: Int                            = 0
  private[ui] def symbol: LegendSymbol                  = LegendSymbol.Bar
  private[ui] def kindClasses(index: Int): List[String] = Nil

  private[ui] def shape(plot: Plot, values: Array[Double], place: Int)(using Tracking): SeriesShape =
    val layout = BarLayout(plot.bands.nn, plot.padding, plot.sideBySide)
    val width  = Fraction.percent(layout.width)
    val zero   = plot.scale.within(0)
    val bars   = Vector.newBuilder[BarPart]
    var index  = 0
    while index < values.length do
      if !values(index).isNaN then
        val end = plot.scale.within(values(index))
        bars += BarPart(
          plot.keys(index),
          Fraction.percent(layout.start(index, place)),
          Fraction.percent(1 - Math.max(zero, end)),
          width,
          Fraction.percent(Math.abs(end - zero))
        )
      index += 1
    BarShape(bars.result())

  private[ui] def marks(part: SeriesPart): PartElement[SeriesPart] = new BarMarks(part)

private[ui] final case class BarShape(bars: Vector[BarPart]) extends SeriesShape

private[ui] final case class BarPart(key: String, x: String, y: String, width: String, height: String) extends Part

private[ui] final class BarMarks(private var shown: SeriesPart) extends G, PartElement[SeriesPart]:
  private val bars = new PartList[BarPart](this)(new BarElement(_))

  private def shape(part: SeriesPart): BarShape = part.shape.asInstanceOf[BarShape]

  override def compose(): Unit =
    LookWriter.write(this, BarMarks.Classes, shown.look, withOwnClass = true)
    setAttribute("fill", "currentColor")
    bars.show(shape(shown).bars)

  def show(part: SeriesPart): Unit =
    if part.look != shown.look then LookWriter.write(this, BarMarks.Classes, part.look, withOwnClass = true)
    bars.show(shape(part).bars)
    shown = part

private object BarMarks:
  val Classes: List[String] = List("ui-chart-series", "ui-chart-bars")

private[ui] final class BarElement(private var shown: BarPart) extends Rect, PartElement[BarPart]:
  override def compose(): Unit =
    addClass("ui-chart-bar")
    setAttribute("x", shown.x)
    setAttribute("y", shown.y)
    setAttribute("width", shown.width)
    setAttribute("height", shown.height)

  def show(part: BarPart): Unit =
    if part.x != shown.x then setAttribute("x", part.x)
    if part.y != shown.y then setAttribute("y", part.y)
    if part.width != shown.width then setAttribute("width", part.width)
    if part.height != shown.height then setAttribute("height", part.height)
    shown = part
