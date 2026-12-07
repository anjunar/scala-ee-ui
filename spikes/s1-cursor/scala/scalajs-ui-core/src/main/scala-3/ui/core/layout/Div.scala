package ui.core.layout

import ui.core.component.AbstractComponent
import ui.core.dsl.DslLayer

class Div extends AbstractComponent {
  val tagName = "div"
}

object Div {
  def div(body: Div ?=> Unit = {})(using AbstractComponent): Div =
    DslLayer.child(new Div()) {
      body
    }
}
