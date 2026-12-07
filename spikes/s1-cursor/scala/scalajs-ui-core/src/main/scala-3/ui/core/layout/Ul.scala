package ui.core.layout

import ui.core.component.AbstractComponent
import ui.core.dsl.DslLayer

final class Ul extends AbstractComponent {
  val tagName = "ul"
}

object Ul {
  def ul(body: Ul ?=> Unit = {})(using AbstractComponent): Ul =
    DslLayer.child(new Ul()) {
      body
    }
}
