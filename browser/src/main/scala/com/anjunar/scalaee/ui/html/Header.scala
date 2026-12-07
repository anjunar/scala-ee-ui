package com.anjunar.scalaee.ui.html
import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.dsl.DslLayer

final class Header extends ElementComponent {
  val tagName = "header"
}

object Header {
  def header(body: Header ?=> Unit = {})(using AbstractComponent): Header =
    DslLayer.child(new Header()) {
      body
    }
}
