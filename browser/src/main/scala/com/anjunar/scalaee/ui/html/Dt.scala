package com.anjunar.scalaee.ui.html
import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.dsl.DslLayer

final class Dt extends ElementComponent {
  val tagName = "dt"
}

object Dt {
  def dt(body: Dt ?=> Unit = {})(using AbstractComponent): Dt =
    DslLayer.child(new Dt()) {
      body
    }
}
