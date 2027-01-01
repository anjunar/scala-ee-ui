package com.anjunar.scalaee.ui.svg

import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.dsl.DslLayer

/** The element that holds a drawing, in HTML or, with a coordinate system of its own, in another `svg`. */
class Svg extends SvgElement {
  val tagName = "svg"
}

object Svg {
  def svg(body: Svg ?=> Unit = {})(using AbstractComponent): Svg =
    DslLayer.child(new Svg()) {
      body
    }
}
