package com.anjunar.scalaee.ui.html
import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.dsl.DslLayer

final class Li extends ElementComponent {
  val tagName = "li"
}

object Li {
  def li(body: Li ?=> Unit = {})(using AbstractComponent): Li =
    DslLayer.child(new Li()) {
      body
    }
}
