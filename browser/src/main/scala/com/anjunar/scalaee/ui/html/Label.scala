package com.anjunar.scalaee.ui.html
import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.dsl.DslLayer

final class Label extends ElementComponent {
  val tagName = "label"
}

object Label {
  def label(body: Label ?=> Unit = {})(using AbstractComponent): Label =
    DslLayer.child(new Label()) {
      body
    }
}
