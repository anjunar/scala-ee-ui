package com.anjunar.scalaee.ui.html
import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.dsl.DslLayer

final class Fieldset extends ElementComponent {
  val tagName = "fieldset"
}

object Fieldset {
  def fieldset(body: Fieldset ?=> Unit = {})(using AbstractComponent): Fieldset =
    DslLayer.child(new Fieldset()) {
      body
    }
}
