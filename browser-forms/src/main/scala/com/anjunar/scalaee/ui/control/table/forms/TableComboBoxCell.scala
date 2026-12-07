package com.anjunar.scalaee.ui.control.table.forms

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

/** A table-managed selection editor using the Forms ComboBox and its viewport overlay. */
final class TableComboBoxCell[S, T](
    val items: ListProperty[T],
    val converter: T => String = (value: T) => Option(value).fold("")(_.toString),
    val identityBy: T => Any = (value: T) => value.asInstanceOf[Any]
) extends TableCell[S, T] {

  override private[table] def supportsIntegratedEditor: Boolean = true

  override protected def renderContent(using AbstractComponent): Unit =
    dynamic(
      editingProperty.map(
        if (_) new TableComboBoxEditor(this) else new TableComboBoxDisplay(this)
      )
    )
}

object TableComboBoxCell {
  def comboBoxCell[S, T](
      items: ListProperty[T],
      converter: T => String = (value: T) => Option(value).fold("")(_.toString),
      identityBy: T => Any = (value: T) => value.asInstanceOf[Any]
  )(using column: TableColumn[S, T]): Unit =
    column.cellFactoryProperty.set(Some(_ => new TableComboBoxCell(items, converter, identityBy)))
}
