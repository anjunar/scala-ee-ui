package ui.core.layout

import ui.core.component.AbstractComponent
import ui.core.dsl.DslLayer

class VBox extends AbstractComponent {
  val tagName = "div"

  override def compose(): Unit =
    addClass("vbox")
}

object VBox {
  def vbox(body: VBox ?=> Unit = {})(using AbstractComponent): VBox =
    DslLayer.child(new VBox()) {
      body
    }
}
