package com.anjunar.scalaee.ui.chart

import com.anjunar.scalaee.ui.chart.scale.{BandScale, LinearScale}

// What a chart shows, calculated and not yet shown: texts, and numbers as the markup writes them. The elements compare it
// with what they showed before and write what is new (12.10).

/** One of several things of the same kind. Its key says which of them it is when they change. */
private[ui] trait Part:
  def key: String

/** What belongs to every kind of chart. An empty text is none. */
private[ui] final case class FrameScene(
    caption: String,
    summary: String,
    notice: String,
    empty: String,
    position: LegendPosition,
    legend: Vector[LegendPart]
)

private[ui] final case class CartesianScene[T](
    frame: FrameScene,
    yTitle: String,
    xTitle: String,
    yAxis: AxisScene,
    xAxis: AxisScene,
    /** The lines behind the marks as one path, which is empty where there are none. */
    grid: String,
    series: Vector[SeriesPart],
    slotTracks: String,
    slots: Vector[SlotPart[T]],
    /** The values at a place, for `onPick`. */
    valuesAt: SlotPart[T] => Seq[ChartSlotValue]
)

/** The texts along an axis and the tracks that put them in their places. `room` is how wide the axis has to be for all of
  * them, in tenths of it and `em` of the texts; 0 where nobody asks.
  */
private[ui] final case class AxisScene(tracks: String, ticks: Vector[TickPart], room: Double)
private[ui] object AxisScene:
  val none: AxisScene = AxisScene("", Vector.empty, 0)

/** Where something stands that could leave the chart at its sides. */
private[ui] enum Side:
  case Start, Middle, End

private[ui] final case class TickPart(key: String, text: String, side: Side = Side.Middle) extends Part

/** `tip` is the tooltip, a line for each series; `name` says the same in one sentence. */
private[ui] final case class SlotPart[T](
    key: String,
    index: Int,
    item: T,
    label: String,
    tip: String,
    name: String,
    side: Side,
    isFirst: Boolean
) extends Part

private[ui] final case class LegendPart(key: String, text: String, look: SeriesLook, symbol: LegendSymbol) extends Part

/** What stands beside a series' name: a small mark of its kind. */
private[ui] enum LegendSymbol:
  case Bar, Line

/** The colour and the classes of a series, in the drawing and in the legend. */
private[ui] final case class SeriesLook(classes: List[String], color: String, ownColor: String, ownClass: String)

private[ui] final case class SeriesPart(key: String, series: ChartSeries[?], look: SeriesLook, shape: SeriesShape) extends Part

/** What a kind of series draws. */
private[ui] trait SeriesShape

/** Where a series draws: the rows that are shown, with their places from 0 to 1, and the scale of their values.
  *
  * @param keys
  *   the key of each row
  * @param places
  *   the place of each, `NaN` for a row that has none
  * @param bands
  *   of a band axis, else `null`
  * @param sideBySide
  *   how many series share each band, and `place` which of them this one is, from 0 on
  */
private[ui] final class Plot(
    val keys: Array[String],
    val places: Array[Double],
    val bands: BandScale | Null,
    val padding: Double,
    val scale: LinearScale,
    /** Whether a mark may lie outside, since the application fixed an end of the scale. */
    val isCut: Boolean,
    val sideBySide: Int
)
