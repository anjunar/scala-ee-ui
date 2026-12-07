package com.anjunar.scalaee.ui.statement

import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.ui.html.ElementComponent
import com.anjunar.scalaee.ui.html.TextComponent.text

private final class StrangerComponent extends ElementComponent {
  val tagName: String = "span"

  override def compose(): Unit =
    DslLayer.render(this) {
      text("fremd") {}
    }
}
