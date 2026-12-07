package com.anjunar.scalaee.ui.control.table

import com.anjunar.scalaee.ui.html.ElementComponent
import org.scalajs.dom
import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.html.ClassDsl.addClass
import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.ui.html.EventDsl.on
import com.anjunar.scalaee.ui.html.TextComponent.text
import com.anjunar.scalaee.property.Property
import com.anjunar.scalaee.ui.statement.dynamic

import scala.scalajs.js
import scala.util.control.NonFatal
private final class TableTextFieldDisplay[S, T](cell: TableCell[S, T], formatter: T => String)
    extends ElementComponent {
  override val tagName: String = "span"

  override def compose(): Unit = DslLayer.render(this) {
    addClass("ui-table-text-field-cell__display")
    text(cell.itemProperty.map {
      case null  => ""
      case value => formatter(value.asInstanceOf[T])
    }) {}
  }
}
