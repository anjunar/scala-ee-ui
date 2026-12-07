package com.anjunar.scalaee.ui.html
import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.dsl.DslLayer

final class Ol extends ElementComponent {
  val tagName = "ol"
}

object Ol {
  def ol(body: Ol ?=> Unit = {})(using AbstractComponent): Ol =
    DslLayer.child(new Ol()) {
      body
    }
}
