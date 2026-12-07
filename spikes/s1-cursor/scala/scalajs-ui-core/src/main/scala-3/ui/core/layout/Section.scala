package ui.core.layout

import ui.core.component.AbstractComponent
import ui.core.dsl.DslLayer

class Section extends AbstractComponent {
  val tagName = "section"
}

object Section {
  def section(body: Section ?=> Unit = {})(using AbstractComponent): Section =
    DslLayer.child(new Section()) {
      body
    }
}
