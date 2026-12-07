package ui.core.layout

import ui.core.component.AbstractComponent
import ui.core.dsl.DslLayer

class Span extends AbstractComponent {
  val tagName = "span"
}

object Span {
  def span(body: Span ?=> Unit = {})(using AbstractComponent): Span =
    DslLayer.child(new Span()) {
      body
    }
}
