package ui.core.layout

import ui.core.component.AbstractComponent
import ui.core.dsl.DslLayer

class Paragraph extends AbstractComponent {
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
