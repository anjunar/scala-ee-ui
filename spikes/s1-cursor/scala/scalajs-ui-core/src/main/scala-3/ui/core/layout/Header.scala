package ui.core.layout

import ui.core.component.AbstractComponent
import ui.core.dsl.DslLayer

final class Header extends AbstractComponent {
  val tagName = "header"
}

object Header {
  def header(body: Header ?=> Unit = {})(using AbstractComponent): Header =
    DslLayer.child(new Header()) {
      body
    }
}
