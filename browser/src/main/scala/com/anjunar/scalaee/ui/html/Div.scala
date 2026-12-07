package com.anjunar.scalaee.ui.html
import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.dsl.DslLayer

class Div extends ElementComponent {
  val tagName = "div"
}

object Div {
  def div(body: Div ?=> Unit = {})(using AbstractComponent): Div =
    DslLayer.child(new Div()) {
      body
    }
}
