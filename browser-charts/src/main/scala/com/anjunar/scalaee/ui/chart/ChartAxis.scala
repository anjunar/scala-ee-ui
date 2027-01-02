package com.anjunar.scalaee.ui.chart

import com.anjunar.scalaee.property.ReadOnlyProperty
import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.text.TextValue

/** An axis of a cartesian chart: how it is called and divided. `V` is what its values are, the type of the x axis's
  * selector or `Double` for the y axis.
  */
final class ChartAxis[V] private[ui] (
    private[ui] val chart: CartesianChart[?],
    private[ui] val values: ChartValue[V],
    private[ui] val isX: Boolean
):
  private def setting[S]: Setting[S] = new Setting[S](chart.settings)

  private[ui] val titleSetting: Setting[String]       = setting
  private[ui] val formatSetting: Setting[V => String] = setting
  private[ui] val countSetting: Setting[Int]          = setting
  private[ui] val gridSetting: Setting[Boolean]       = setting
  private[ui] val labelsSetting: Setting[Boolean]     = setting
  private[ui] val minSetting: Setting[Double]         = setting
  private[ui] val maxSetting: Setting[Double]         = setting
  private[ui] val zeroSetting: Setting[Boolean]       = setting
  private[ui] val paddingSetting: Setting[Double]     = setting

  private[ui] def onY[S](name: String, setting: Setting[S]): Setting[S] =
    if isX then throw new IllegalStateException(s"'$name' belongs to a yAxis: an x axis goes from its first value to its last.")
    setting

  private[ui] def onX[S](name: String, setting: Setting[S]): Setting[S] =
    if !isX then throw new IllegalStateException(s"'$name' belongs to an xAxis: a y axis has no bands.")
    setting

object ChartAxis:
  private[ui] val TickCount      = 5
  private[ui] val BandPadding    = 0.2

  /** The axis at the bottom: where each row stands. What `value` gives decides what it is ([[ChartValue]]): a text, an
    * enum's case or a `Boolean` has a band for each row, a number or a time a place on a line. In a chart with bars
    * everything has a band.
    */
  def xAxis[T, V](using chart: CartesianChart[T])(value: T => V)(body: ChartAxis[V] ?=> Unit)(using
      values: ChartValue[V]
  ): ChartAxis[V] =
    val axis = new ChartAxis[V](chart, values, isX = true)
    chart.addX(axis, value)
    body(using axis)
    axis

  /** The axis at the left, for a chart that wants to say something of it: it is there anyway. */
  def yAxis[T](using chart: CartesianChart[T])(body: ChartAxis[Double] ?=> Unit): ChartAxis[Double] =
    val axis = chart.changeY()
    body(using axis)
    axis

  def axisTitle(using axis: ChartAxis[?]): String = axis.titleSetting.or("")
  def axisTitle_=[N](value: N)(using TextValue[N], ChartAxis[?]): Unit =
    val axis = summon[ChartAxis[?]]
    axis.titleSetting.setText(value)(using summon[TextValue[N]], axis.chart)

  /** The text of a value on the axis, at a tick and, of an x axis, in the tooltip. `NumberFormat` writes numbers the same
    * on a server and in a browser; a text that differs between the two is written anew when the browser takes over.
    */
  def tickFormat[V](using axis: ChartAxis[V]): V => String = axis.formatSetting.or(axis.values.label)
  def tickFormat_=[V](using axis: ChartAxis[V])(value: (V => String) | ReadOnlyProperty[V => String]): Unit =
    axis.formatSetting.set(value)

  /** About how many ticks a line has; there are as many as fall on round numbers. Of bands each has a text. */
  def tickCount(using axis: ChartAxis[?]): Int = axis.countSetting.or(TickCount)
  def tickCount_=(value: Int | ReadOnlyProperty[Int])(using axis: ChartAxis[?]): Unit = axis.countSetting.set(value)

  /** Lines through the drawing at the ticks, between bands at their edges: on the y axis unless it is switched off. */
  def gridLines(using axis: ChartAxis[?]): Boolean = axis.gridSetting.or(!axis.isX)
  def gridLines_=(value: Boolean | ReadOnlyProperty[Boolean])(using axis: ChartAxis[?]): Unit = axis.gridSetting.set(value)

  /** `false` for a small chart, whose tooltips say enough. */
  def axisLabels(using axis: ChartAxis[?]): Boolean = axis.labelsSetting.or(true)
  def axisLabels_=(value: Boolean | ReadOnlyProperty[Boolean])(using axis: ChartAxis[?]): Unit = axis.labelsSetting.set(value)

  /** Where the y axis begins; `NaN` leaves it to the data. What lies lower is cut off. */
  def axisMin(using axis: ChartAxis[Double]): Double = axis.onY("axisMin", axis.minSetting).or(Double.NaN)
  def axisMin_=(value: Double | ReadOnlyProperty[Double])(using axis: ChartAxis[?]): Unit =
    axis.onY("axisMin", axis.minSetting).set(value)

  /** Where the y axis ends; `NaN` leaves it to the data. What lies higher is cut off. */
  def axisMax(using axis: ChartAxis[Double]): Double = axis.onY("axisMax", axis.maxSetting).or(Double.NaN)
  def axisMax_=(value: Double | ReadOnlyProperty[Double])(using axis: ChartAxis[?]): Unit =
    axis.onY("axisMax", axis.maxSetting).set(value)

  /** Whether the y axis has the zero on it where its ends follow from the data. With bars it has, since a bar's length is
    * its value, and lines alone use the whole height.
    */
  def includeZero(using axis: ChartAxis[?]): Boolean = axis.onY("includeZero", axis.zeroSetting).or(axis.chart.startsAtZero)
  def includeZero_=(value: Boolean | ReadOnlyProperty[Boolean])(using axis: ChartAxis[?]): Unit =
    axis.onY("includeZero", axis.zeroSetting).set(value)

  /** The part of each band that stays free beside its bars, from 0 to 0.9. */
  def bandPadding(using axis: ChartAxis[?]): Double = axis.onX("bandPadding", axis.paddingSetting).or(BandPadding)
  def bandPadding_=(value: Double | ReadOnlyProperty[Double])(using axis: ChartAxis[?]): Unit =
    axis.onX("bandPadding", axis.paddingSetting).set(value)
