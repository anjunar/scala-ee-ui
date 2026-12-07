package com.anjunar.scalaee.ui.html
import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.dsl.DslLayer

class Heading(level: Int) extends ElementComponent {
  require(level >= 1 && level <= 6, s"Heading level must be between 1 and 6, was: $level")
  val tagName = s"h$level"
}

object Heading {
  def heading(
      level: Int
  )(body: Heading ?=> Unit = {})(using AbstractComponent): Heading =
    DslLayer.child(new Heading(level)) {
      body
    }
}
