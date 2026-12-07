package com.anjunar.scalaee.ui.control.table

import com.anjunar.scalaee.ui.html.ElementComponent
import org.scalajs.dom
import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.html.ClassDsl.addClass
import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.ui.html.EventDsl.on
import com.anjunar.scalaee.ui.html.TextComponent.text
import com.anjunar.scalaee.property.ReadOnlyProperty
import com.anjunar.scalaee.ui.statement.dynamic
import com.anjunar.scalaee.ui.statement.foreachIndexed

import scala.scalajs.js
private final class TableChoiceBoxOption[T](item: T, index: ReadOnlyProperty[Int], converter: T => String)
    extends ElementComponent {
  override val tagName: String = "option"

  override def compose(): Unit = DslLayer.render(this) {
    // The index follows the option (Property's foreachIndexed keeps it where 1.x rebuilt it).
    own(index.observe(current => setAttribute("value", current.toString)))
    text(converter(item)) {}
  }
}
