package com.anjunar.scalaee.ui.svg

import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.dsl.DslLayer

/** A straight line between two points. */
class Line extends SvgElement {
  val tagName = "line"
}

object Line {
  def line(body: Line ?=> Unit = {})(using AbstractComponent): Line =
    DslLayer.child(new Line()) {
      body
    }
}
