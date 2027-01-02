package com.anjunar.scalaee.ui.svg

import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.dsl.DslLayer

/** A line or an area, described by its attribute `d`. */
class Path extends SvgElement {
  val tagName = "path"
}

object Path {
  def path(body: Path ?=> Unit = {})(using AbstractComponent): Path =
    DslLayer.child(new Path()) {
      body
    }
}
