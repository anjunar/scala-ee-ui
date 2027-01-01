package com.anjunar.scalaee.ui.chart

/** How a line goes from one point to the next. */
enum Curve:

  /** Straight. */
  case Linear

  /** Each value holds until the next point, where the line jumps to that one's. */
  case Step

  /** Rounded, and never higher or lower between two points than the two are: a curve that swings past its points shows
    * values that nobody measured.
    */
  case Smooth
