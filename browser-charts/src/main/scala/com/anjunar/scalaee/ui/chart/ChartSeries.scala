package com.anjunar.scalaee.ui.chart

import com.anjunar.scalaee.property.{ReadOnlyProperty, Tracking}
import com.anjunar.scalaee.ui.text.TextValue

/** A row of values of a chart and how it is drawn: a [[LineSeries]] or a [[BarSeries]]. What a kind has to say is the
  * library's own matter until there are more of them.
  */
abstract class ChartSeries[T] private[ui] (
    private[ui] val chart: CartesianChart[T],
    private[ui] val valueOf: T => Double
):
  private[ui] def setting[S]: Setting[S] = new Setting[S](chart.settings)

  private[ui] val nameSetting: Setting[String]             = setting
  private[ui] val colorSetting: Setting[String]            = setting
  private[ui] val classSetting: Setting[String]            = setting
  private[ui] val visibleSetting: Setting[Boolean]         = setting
  private[ui] val formatSetting: Setting[Double => String] = setting

  /** Whether the series draws in the band of each row, beside the others that do. */
  private[ui] def needsBands: Boolean

  /** Whether its marks begin at zero, so that the axis has to have it. */
  private[ui] def startsAtZero: Boolean

  /** Later ones are drawn over earlier ones. */
  private[ui] def layer: Int

  private[ui] def symbol: LegendSymbol

  /** The classes of its kind for its marks and its swatch; `index` counts the series of its kind, from 0 on. */
  private[ui] def kindClasses(index: Int): List[String]

  /** What it draws for its values, one of each row, in `plot`; `place` counts the series that share a band. */
  private[ui] def shape(plot: Plot, values: Array[Double], place: Int)(using Tracking): SeriesShape

  /** The element that shows its shapes. */
  private[ui] def marks(part: SeriesPart): PartElement[SeriesPart]

object ChartSeries:

  /** A line from value to value, over the bars of a chart that has both. */
  def lineSeries[T, V, N](using chart: CartesianChart[T])(name: N, value: T => V)(body: LineSeries[T] ?=> Unit)(using
      text: TextValue[N],
      number: ChartNumber[V]
  ): LineSeries[T] =
    add(new LineSeries[T](chart, row => number.toDouble(value(row))), name)(series => body(using series))

  /** A bar for each row; those of several series stand side by side. */
  def barSeries[T, V, N](using chart: CartesianChart[T])(name: N, value: T => V)(body: BarSeries[T] ?=> Unit)(using
      text: TextValue[N],
      number: ChartNumber[V]
  ): BarSeries[T] =
    add(new BarSeries[T](chart, row => number.toDouble(value(row))), name)(series => body(using series))

  private def add[S <: ChartSeries[?], N](series: S, name: N)(configure: S => Unit)(using text: TextValue[N]): S =
    series.chart.addSeries(series)
    series.nameSetting.setText(name)(using text, series.chart)
    configure(series)
    series

  /** A colour of CSS for the series alone, over the one that the stylesheet or the palette gives it. */
  def seriesColor(using series: ChartSeries[?]): String = series.colorSetting.or("")
  def seriesColor_=(value: String | ReadOnlyProperty[String])(using series: ChartSeries[?]): Unit = series.colorSetting.set(value)

  /** A class for the series' marks and its entry in the legend. */
  def seriesClass(using series: ChartSeries[?]): String = series.classSetting.or("")
  def seriesClass_=(value: String | ReadOnlyProperty[String])(using series: ChartSeries[?]): Unit = series.classSetting.set(value)

  /** Whether the series is shown. The others keep their colours. */
  def seriesVisible(using series: ChartSeries[?]): Boolean = series.visibleSetting.or(true)
  def seriesVisible_=(value: Boolean | ReadOnlyProperty[Boolean])(using series: ChartSeries[?]): Unit =
    series.visibleSetting.set(value)

  /** The text of a value in the tooltip, where it is not to be the y axis's. */
  def valueFormat(using series: ChartSeries[?]): Double => String =
    series.formatSetting.or(series.chart.yFormat.or(value => format.NumberFormat.plain(value)))
  def valueFormat_=(value: (Double => String) | ReadOnlyProperty[Double => String])(using series: ChartSeries[?]): Unit =
    series.formatSetting.set(value)

  // What only a line has.

  /** How the line goes from value to value. */
  def curve(using series: LineSeries[?]): Curve = series.curveSetting.or(Curve.Linear)
  def curve_=(value: Curve | ReadOnlyProperty[Curve])(using series: LineSeries[?]): Unit = series.curveSetting.set(value)

  /** Whether each value has a dot; if nobody says so, up to thirty of them have. */
  def markers(using series: LineSeries[?]): Boolean = series.markersSetting.or(series.chart.rowCount() <= LineSeries.MaxMarkers)
  def markers_=(value: Boolean | ReadOnlyProperty[Boolean])(using series: LineSeries[?]): Unit = series.markersSetting.set(value)

  /** Whether the line goes on over rows without a value. It breaks there if not, so that nobody takes the line for values
    * that are missing.
    */
  def connectGaps(using series: LineSeries[?]): Boolean = series.gapsSetting.or(false)
  def connectGaps_=(value: Boolean | ReadOnlyProperty[Boolean])(using series: LineSeries[?]): Unit = series.gapsSetting.set(value)

  /** From here on the line is drawn through fewer points, chosen so that it looks the same. */
  def maxPoints(using series: LineSeries[?]): Int = series.maxPointsSetting.or(LineSeries.MaxPoints)
  def maxPoints_=(value: Int | ReadOnlyProperty[Int])(using series: LineSeries[?]): Unit = series.maxPointsSetting.set(value)
