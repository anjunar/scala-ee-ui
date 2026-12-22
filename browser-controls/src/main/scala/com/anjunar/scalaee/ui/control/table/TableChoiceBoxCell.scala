package com.anjunar.scalaee.ui.control.table

import org.scalajs.dom
import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.html.ClassDsl.addClass
import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.ui.html.EventDsl.on
import com.anjunar.scalaee.ui.html.TextComponent.text
import com.anjunar.scalaee.property.ListProperty
import com.anjunar.scalaee.ui.browser.Engine
import com.anjunar.scalaee.ui.statement.dynamic
import com.anjunar.scalaee.ui.statement.foreachIndexed


/** A compact native single-selection editor backed by a live list of choices. */
final class TableChoiceBoxCell[S, T](
    val items: ListProperty[T],
    val converter: T => String = (value: T) => Option(value).fold("")(Engine.text),
    val identityBy: T => Any = (value: T) => value.asInstanceOf[Any]
) extends TableCell[S, T] {

  override private[table] def supportsIntegratedEditor: Boolean = true

  private[table] def same(left: T, right: T): Boolean =
    if (left == null || right == null) left == right
    else identityBy(left) == identityBy(right)

  override protected def renderContent(using AbstractComponent): Unit =
    dynamic(
      editingProperty.map(
        if (_) new TableChoiceBoxEditor(this) else new TableChoiceBoxDisplay(this)
      )
    )
}
