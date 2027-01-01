package com.anjunar.scalaee.ui.chart

/** One place of a chart with what every series shows there: what a tooltip describes, and what `onPick` gets.
  *
  * @param index
  *   the row of the data, from 0 on
  * @param item
  *   that row
  * @param label
  *   what the chart calls the place
  * @param values
  *   one for each series that is shown, in their order
  */
final class ChartSlot[T] private[ui] (val index: Int, val item: T, val label: String, val values: Seq[ChartSlotValue]):
  override def toString: String = s"ChartSlot($index, $label: ${values.map(value => s"${value.series} ${value.text}").mkString(", ")})"

/** What one series shows at a place: its name, the value, `None` for a gap, and the value's text. */
final case class ChartSlotValue(series: String, value: Option[Double], text: String)
