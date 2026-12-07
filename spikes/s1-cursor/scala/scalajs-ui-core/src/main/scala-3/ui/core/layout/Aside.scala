package ui.core.layout

import ui.core.component.AbstractComponent
import ui.core.dsl.DslLayer

final class Aside extends AbstractComponent {
  val tagName = "aside"
}

object Aside {
  def aside(body: Aside ?=> Unit = {})(using AbstractComponent): Aside =
    DslLayer.child(new Aside()) {
      body
    }
}
