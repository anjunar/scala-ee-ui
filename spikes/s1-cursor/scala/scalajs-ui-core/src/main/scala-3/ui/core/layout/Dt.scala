package ui.core.layout

import ui.core.component.AbstractComponent
import ui.core.dsl.DslLayer

final class Dt extends AbstractComponent {
  val tagName = "dt"
}

object Dt {
  def dt(body: Dt ?=> Unit = {})(using AbstractComponent): Dt =
    DslLayer.child(new Dt()) {
      body
    }
}
