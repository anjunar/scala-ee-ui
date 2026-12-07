package com.anjunar.scalaee.ui.html
import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.dsl.DslLayer

final class Figure extends ElementComponent {
  val tagName = "figure"
}

object Figure {
  def figure(body: Figure ?=> Unit = {})(using AbstractComponent): Figure =
    DslLayer.child(new Figure()) {
      body
    }
}
