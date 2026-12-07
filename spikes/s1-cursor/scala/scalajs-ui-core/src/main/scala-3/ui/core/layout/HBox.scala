package ui.core.layout

import ui.core.component.AbstractComponent
import ui.core.dsl.DslLayer

class HBox extends AbstractComponent {
  val tagName = "div"

  override def compose(): Unit =
    addClass("hbox")
}

object HBox {
  def hbox(body: HBox ?=> Unit = {})(using AbstractComponent): HBox =
    DslLayer.child(new HBox()) {
      body
    }
}
