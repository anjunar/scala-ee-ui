package com.anjunar.scalaee.ui.chart

/** The colours of a chart's series where no stylesheet says others. Each has a contrast of 3 to 1 at least against white,
  * and any two can be told apart with red-green colour blindness (docs/ui9/report.md). The ninth series has the first
  * one's again: by then it is the legend that tells them apart.
  */
object ChartPalette:

  val colors: Vector[String] =
    Vector("#0072B2", "#D55E00", "#009E73", "#683964", "#3792FD", "#8D1C11", "#4931A8", "#127A6B")

  /** Which of the colours the series at `index` has, from 0 on. */
  def slot(index: Int): Int = index % colors.length

  def color(index: Int): String = colors(slot(index))
