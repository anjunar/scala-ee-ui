package com.anjunar.scalaee.ui.svg

import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.dsl.DslLayer

/** A rectangle. */
class Rect extends SvgElement {
  val tagName = "rect"
}

object Rect {
  def rect(body: Rect ?=> Unit = {})(using AbstractComponent): Rect =
    DslLayer.child(new Rect()) {
      body
    }
}
