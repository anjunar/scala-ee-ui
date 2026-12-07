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
private final class TableTextFieldError(error: Property[Option[String]], errorId: String)
    extends ElementComponent {
  override val tagName: String = "span"

  override def compose(): Unit = DslLayer.render(this) {
    addClass("ui-table-text-field-cell__error")
    setAttribute("role", "alert")
    if (errorId.nonEmpty) setAttribute("id", errorId)
    text(error.map(_.getOrElse(""))) {}
  }
}
