package ui.core.layout

import ui.core.component.AbstractComponent
import ui.core.dsl.DslLayer

final class Figure extends AbstractComponent {
  val tagName = "figure"
}

object Figure {
  def figure(body: Figure ?=> Unit = {})(using AbstractComponent): Figure =
    DslLayer.child(new Figure()) {
      body
    }
}
