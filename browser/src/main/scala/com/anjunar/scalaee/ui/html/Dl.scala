package com.anjunar.scalaee.ui.html
import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.dsl.DslLayer

final class Dl extends ElementComponent {
  val tagName = "dl"
}

object Dl {
  def dl(body: Dl ?=> Unit = {})(using AbstractComponent): Dl =
    DslLayer.child(new Dl()) {
      body
    }
}
