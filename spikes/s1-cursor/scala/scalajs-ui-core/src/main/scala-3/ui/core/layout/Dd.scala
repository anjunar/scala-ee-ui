package ui.core.layout

import ui.core.component.AbstractComponent
import ui.core.dsl.DslLayer

final class Dd extends AbstractComponent {
  val tagName = "dd"
}

object Dd {
  def dd(body: Dd ?=> Unit = {})(using AbstractComponent): Dd =
    DslLayer.child(new Dd()) {
      body
    }
}
