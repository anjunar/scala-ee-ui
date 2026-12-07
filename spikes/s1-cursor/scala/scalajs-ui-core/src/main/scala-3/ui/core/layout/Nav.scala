package ui.core.layout

import ui.core.component.AbstractComponent
import ui.core.dsl.DslLayer

final class Nav extends AbstractComponent {
  val tagName = "nav"
}

object Nav {
  def nav(body: Nav ?=> Unit = {})(using AbstractComponent): Nav =
    DslLayer.child(new Nav()) {
      body
    }
}
