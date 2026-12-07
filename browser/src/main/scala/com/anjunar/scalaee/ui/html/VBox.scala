package com.anjunar.scalaee.ui.html
import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.dsl.DslLayer

class VBox extends ElementComponent {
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
