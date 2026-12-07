package com.anjunar.scalaee.ui.html
import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.dsl.DslLayer

class Span extends ElementComponent {
  val tagName = "span"
}

object Span {
  def span(body: Span ?=> Unit = {})(using AbstractComponent): Span =
    DslLayer.child(new Span()) {
      body
    }
}
