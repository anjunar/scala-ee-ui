package ui.core.layout

import ui.core.component.AbstractComponent
import ui.core.dsl.DslLayer

final class Legend extends AbstractComponent {
  val tagName = "legend"
}

object Legend {
  def legend(body: Legend ?=> Unit = {})(using AbstractComponent): Legend =
    DslLayer.child(new Legend()) {
      body
    }
}
