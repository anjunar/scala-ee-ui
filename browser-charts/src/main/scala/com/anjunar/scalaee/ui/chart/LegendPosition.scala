package com.anjunar.scalaee.ui.chart

/** Where a chart names its series. */
enum LegendPosition:
  case Bottom, Top, Right

  /** Nowhere: for a small chart in a tile, or one with a single series that its caption names. */
  case Hidden
