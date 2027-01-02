package com.anjunar.scalaee.ui.svg

import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.dsl.DslLayer

/** A group: what it says of colours and lines holds for what is in it. */
class G extends SvgElement {
  val tagName = "g"
}

object G {
  def g(body: G ?=> Unit = {})(using AbstractComponent): G =
    DslLayer.child(new G()) {
      body
    }
}
