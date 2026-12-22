package com.anjunar.scalaee.ui.control.table

import com.anjunar.scalaee.ui.browser.{Engine, Rendering}
import com.anjunar.scalaee.ui.html.ElementComponent
import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.html.ClassDsl.addClass
import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.ui.html.EventDsl.on
import com.anjunar.scalaee.ui.html.TextComponent.text
import com.anjunar.scalaee.property.Property
import com.anjunar.scalaee.ui.statement.dynamic

import scala.util.control.NonFatal
private final class TableTextFieldInput[S, T](
    editor: TableTextFieldEditor[S, T],
    initialValue: String
) extends ElementComponent {
  override val tagName: String = "input"

  override def compose(): Unit = DslLayer.render(this) {
    addClass("ui-table-text-field-cell__editor")
    setAttribute("type", "text")
    Option(editor.cell.tableColumn).foreach(column => setAttribute("aria-label", column.text))
    setProperty("value", initialValue)
    own(editor.errorProperty.observe {
      case Some(_) =>
        setAttribute("aria-invalid", "true")
        if (editor.errorId.nonEmpty) setAttribute("aria-errormessage", editor.errorId)
      case None =>
        setAttribute("aria-invalid", "false")
        removeAttribute("aria-errormessage")
    })

    on("input")(_ => editor.inputChanged(nativeValue))
    own(onKeydown(Seq("Enter", "Escape", "Tab", "Shift+Tab")) { event =>
      val key = event.details
      if (!key.handled && !key.composing)
        key.key match {
          case "Enter" =>
            event.preventDefault(); event.stopPropagation()
            editor.commit(nativeValue, None)
          case "Escape" =>
            event.preventDefault(); event.stopPropagation()
            editor.cancel()
          case "Tab" =>
            event.preventDefault(); event.stopPropagation()
            editor.commit(nativeValue, Some(key.shift))
          case _ => ()
        }
    })
    on("blur")(_ => editor.blurred(nativeValue))
  }

  override def afterCompose(): Unit =
    if (Rendering.isLive(using this)) host.focusInPlace(isChosen = true)

  private def nativeValue: String =
    host
      .property[Any]("value")
      .filter(value => value != null && !Engine.isUndefined(value))
      .fold("")(_.toString)
}
