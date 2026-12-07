package com.anjunar.scalaee.ui.html
import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.dsl.DslLayer

final class FigCaption extends ElementComponent {
  val tagName = "figcaption"
}

object FigCaption {
  def figcaption(
      body: FigCaption ?=> Unit = {}
  )(using AbstractComponent): FigCaption =
    DslLayer.child(new FigCaption()) {
      body
    }
}
