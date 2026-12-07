package com.anjunar.scalaee.ui.html
import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.dsl.DslLayer

class HBox extends ElementComponent {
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
