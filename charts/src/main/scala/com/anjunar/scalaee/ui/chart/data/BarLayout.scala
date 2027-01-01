package com.anjunar.scalaee.ui.chart.data

import com.anjunar.scalaee.ui.chart.scale.BandScale

/** The bars of several series next to each other in each band. `padding` is the part of a band that stays free, half of it
  * on either side; between two bars of a band there is a little, so that they can be told apart without an outline.
  */
private[ui] final class BarLayout(bands: BandScale, padding: Double, series: Int):
  private val share = bands.width * (1 - padding) / series
  private val gap   = if series > 1 then share * 0.08 else 0

  val width: Double = share - gap

  /** The left edge of the bar of a series, counted from 0, in a band. */
  def start(band: Int, of: Int): Double = bands.start(band) + bands.width * padding / 2 + share * of + gap / 2
