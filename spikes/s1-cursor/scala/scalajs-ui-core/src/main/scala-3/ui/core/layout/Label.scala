package ui.core.layout

import ui.core.component.AbstractComponent
import ui.core.dsl.DslLayer

final class Label extends AbstractComponent {
  val tagName = "label"
}

object Label {
  def label(body: Label ?=> Unit = {})(using AbstractComponent): Label =
    DslLayer.child(new Label()) {
      body
    }
}
