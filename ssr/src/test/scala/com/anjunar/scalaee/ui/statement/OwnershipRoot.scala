package com.anjunar.scalaee.ui.statement

import com.anjunar.scalaee.property.ListProperty
import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.ui.html.Div.div
import com.anjunar.scalaee.ui.html.ElementComponent
import com.anjunar.scalaee.ui.html.TextComponent.text

private final class OwnershipRoot(items: ListProperty[String]) extends ElementComponent {
  val tagName: String = "ul"

  override def compose(): Unit =
    DslLayer.render(this) {
      foreach(items)(value => div { text(value) {} })
    }
}
