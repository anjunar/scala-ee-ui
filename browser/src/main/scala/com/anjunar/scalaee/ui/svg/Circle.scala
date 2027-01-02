package com.anjunar.scalaee.ui.svg

import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.dsl.DslLayer

/** A circle. */
class Circle extends SvgElement {
  val tagName = "circle"
}

object Circle {
  def circle(body: Circle ?=> Unit = {})(using AbstractComponent): Circle =
    DslLayer.child(new Circle()) {
      body
    }
}
