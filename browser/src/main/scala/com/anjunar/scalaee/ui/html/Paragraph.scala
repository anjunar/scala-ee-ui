package com.anjunar.scalaee.ui.html
import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.dsl.DslLayer

class Paragraph extends ElementComponent {
  val tagName = "p"
}

object Paragraph {
  def paragraph(
      body: Paragraph ?=> Unit = {}
  )(using AbstractComponent): Paragraph =
    DslLayer.child(new Paragraph()) {
      body
    }
}
