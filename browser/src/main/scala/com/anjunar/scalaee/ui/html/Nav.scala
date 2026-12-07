package com.anjunar.scalaee.ui.html
import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.dsl.DslLayer

final class Nav extends ElementComponent {
  val tagName = "nav"
}

object Nav {
  def nav(body: Nav ?=> Unit = {})(using AbstractComponent): Nav =
    DslLayer.child(new Nav()) {
      body
    }
}
