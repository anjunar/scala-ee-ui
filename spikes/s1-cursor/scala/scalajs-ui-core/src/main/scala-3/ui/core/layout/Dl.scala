package ui.core.layout

import ui.core.component.AbstractComponent
import ui.core.dsl.DslLayer

final class Dl extends AbstractComponent {
  val tagName = "dl"
}

object Dl {
  def dl(body: Dl ?=> Unit = {})(using AbstractComponent): Dl =
    DslLayer.child(new Dl()) {
      body
    }
}
