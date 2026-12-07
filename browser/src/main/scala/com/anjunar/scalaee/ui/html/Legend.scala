package com.anjunar.scalaee.ui.html
import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.dsl.DslLayer

final class Legend extends ElementComponent {
  val tagName = "legend"
}

object Legend {
  def legend(body: Legend ?=> Unit = {})(using AbstractComponent): Legend =
    DslLayer.child(new Legend()) {
      body
    }
}
