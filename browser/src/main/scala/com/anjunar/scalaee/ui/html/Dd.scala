package com.anjunar.scalaee.ui.html
import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.dsl.DslLayer

final class Dd extends ElementComponent {
  val tagName = "dd"
}

object Dd {
  def dd(body: Dd ?=> Unit = {})(using AbstractComponent): Dd =
    DslLayer.child(new Dd()) {
      body
    }
}
