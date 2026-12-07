package com.anjunar.scalaee.ui.html
import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.dsl.DslLayer

final class OptionElement extends ElementComponent {
  val tagName = "option"

  def value_=(next: String): Unit = setAttribute("value", next)

  def selected_=(next: Boolean): Unit =
    if (next) setAttribute("selected", "selected")
    else removeAttribute("selected")
}

object OptionElement {
  def option(value: String, selected: Boolean = false)(
      body: OptionElement ?=> Unit = {}
  )(using AbstractComponent): OptionElement = {
    val current = new OptionElement()
    DslLayer.child(current) {
      current.value_=(value)
      current.selected_=(selected)
      body
    }
  }
}
