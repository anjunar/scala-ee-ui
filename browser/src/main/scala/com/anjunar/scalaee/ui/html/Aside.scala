package com.anjunar.scalaee.ui.html
import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.dsl.DslLayer

final class Aside extends ElementComponent {
  val tagName = "aside"
}

object Aside {
  def aside(body: Aside ?=> Unit = {})(using AbstractComponent): Aside =
    DslLayer.child(new Aside()) {
      body
    }
}
