package ui.core.layout

import ui.core.component.AbstractComponent
import ui.core.dsl.DslLayer

final class FigCaption extends AbstractComponent {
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
