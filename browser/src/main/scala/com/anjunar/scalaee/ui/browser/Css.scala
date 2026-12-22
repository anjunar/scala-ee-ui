package com.anjunar.scalaee.ui.browser

/** Lengths as the browser writes them, on every engine: `100px`, which the JVM's `s"${100.0}px"` is not. */
private[ui] object Css {
  def px(value: Double): String = s"${Engine.number(value)}px"
}
