package com.anjunar.scalaee.ui.html
import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.dsl.DslLayer

final class Ul extends ElementComponent {
  val tagName = "ul"
}

object Ul {
  def ul(body: Ul ?=> Unit = {})(using AbstractComponent): Ul =
    DslLayer.child(new Ul()) {
      body
    }
}
