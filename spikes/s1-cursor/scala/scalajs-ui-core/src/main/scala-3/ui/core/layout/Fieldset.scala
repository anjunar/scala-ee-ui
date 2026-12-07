package ui.core.layout

import ui.core.component.AbstractComponent
import ui.core.dsl.DslLayer

final class Fieldset extends AbstractComponent {
  val tagName = "fieldset"
}

object Fieldset {
  def fieldset(body: Fieldset ?=> Unit = {})(using AbstractComponent): Fieldset =
    DslLayer.child(new Fieldset()) {
      body
    }
}
