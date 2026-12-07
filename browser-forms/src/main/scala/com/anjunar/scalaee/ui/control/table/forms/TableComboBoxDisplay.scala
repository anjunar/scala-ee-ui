package com.anjunar.scalaee.ui.control.table.forms

import com.anjunar.scalaee.ui.html.ElementComponent
import org.scalajs.dom
import com.anjunar.scalaee.ui.control.table.{TableCell, TableColumn}
import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.html.ClassDsl.addClass
import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.ui.html.EventDsl.on
import com.anjunar.scalaee.ui.html.TextComponent.text
import com.anjunar.scalaee.ui.browser.DomHostElement
import com.anjunar.scalaee.property.ListProperty
import com.anjunar.scalaee.ui.statement.dynamic
import com.anjunar.scalaee.ui.forms.ComboBox
import com.anjunar.scalaee.ui.forms.ComboBox.*

import scala.scalajs.js
private final class TableComboBoxDisplay[S, T](cell: TableComboBoxCell[S, T])
    extends ElementComponent {
  override val tagName: String = "span"

  override def compose(): Unit = DslLayer.render(this) {
    addClass("ui-table-combo-box-cell__display")
    text(cell.itemProperty.map {
      case null  => ""
      case value => cell.converter(value.asInstanceOf[T])
    }) {}
  }
}
