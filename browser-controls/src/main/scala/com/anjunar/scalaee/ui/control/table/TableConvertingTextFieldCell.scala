package com.anjunar.scalaee.ui.control.table

import org.scalajs.dom
import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.html.ClassDsl.addClass
import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.ui.html.EventDsl.on
import com.anjunar.scalaee.ui.html.TextComponent.text
import com.anjunar.scalaee.property.Property
import com.anjunar.scalaee.ui.browser.Engine
import com.anjunar.scalaee.ui.statement.dynamic

import scala.util.control.NonFatal

/** A typed text editor whose parser may reject conversion or domain validation. */
final class TableConvertingTextFieldCell[S, T](
    val parser: String => Either[String, T],
    val formatter: T => String = (value: T) => Option(value).fold("")(Engine.text),
    val blurPolicy: TableTextFieldCell.BlurPolicy = TableTextFieldCell.BlurPolicy.Keep
) extends TableCell[S, T] {

  override private[table] def supportsIntegratedEditor: Boolean = true

  override protected def renderContent(using AbstractComponent): Unit =
    dynamic(
      editingProperty.map(
        if (_) new TableTextFieldEditor(this, formatter, parser, blurPolicy)
        else new TableTextFieldDisplay(this, formatter)
      )
    )
}
