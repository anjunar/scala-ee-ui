package ui.core.layout

import ui.core.component.AbstractComponent
import ui.core.dsl.DslLayer

final class Li extends AbstractComponent {
  val tagName = "li"
}

object Li {
  def li(body: Li ?=> Unit = {})(using AbstractComponent): Li =
    DslLayer.child(new Li()) {
      body
    }
}
