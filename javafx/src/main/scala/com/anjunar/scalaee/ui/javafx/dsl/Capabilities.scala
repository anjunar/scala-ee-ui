package com.anjunar.scalaee.ui.javafx.dsl

import javafx.geometry.{Orientation, Pos}

trait HasSpacing {
  private[ui] def getSpacingValue: Double
  private[ui] def setSpacingValue(value: Double): Unit
}

trait HasAlignment {
  private[ui] def getAlignmentValue: Pos
  private[ui] def setAlignmentValue(value: Pos): Unit
}

trait HasGaps {
  private[ui] def getHgapValue: Double
  private[ui] def setHgapValue(value: Double): Unit
  private[ui] def getVgapValue: Double
  private[ui] def setVgapValue(value: Double): Unit
}

trait HasOrientation {
  private[ui] def getOrientationValue: Orientation
  private[ui] def setOrientationValue(value: Orientation): Unit
}
