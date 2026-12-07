package ui.core.layout

import ui.core.component.AbstractComponent
import ui.core.dsl.DslLayer

final class Ol extends AbstractComponent {
  val tagName = "ol"
}

object Ol {
  def ol(body: Ol ?=> Unit = {})(using AbstractComponent): Ol =
    DslLayer.child(new Ol()) {
      body
    }
}
