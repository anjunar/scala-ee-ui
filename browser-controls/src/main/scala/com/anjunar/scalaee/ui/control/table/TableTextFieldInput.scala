package com.anjunar.scalaee.ui.control.table

import com.anjunar.scalaee.ui.browser.{Engine, Rendering}
import com.anjunar.scalaee.ui.html.ElementComponent
import org.scalajs.dom
import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.html.ClassDsl.addClass
import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.ui.html.EventDsl.on
import com.anjunar.scalaee.ui.html.TextComponent.text
import com.anjunar.scalaee.ui.control.DomElements
import com.anjunar.scalaee.property.Property
import com.anjunar.scalaee.ui.statement.dynamic

import scala.scalajs.js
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

    on("input") { event =>
      event.raw match {
        case raw: dom.Event =>
          raw.target match {
            case input: dom.HTMLInputElement => editor.inputChanged(input.value)
            case _                           => ()
          }
        case _ => ()
      }
    }
    on("keydown") { event =>
      event.raw match {
        case key: dom.KeyboardEvent if !key.defaultPrevented && !key.isComposing =>
          key.key match {
            case "Enter" =>
              key.preventDefault(); key.stopPropagation()
              editor.commit(nativeValue, None)
            case "Escape" =>
              key.preventDefault(); key.stopPropagation()
              editor.cancel()
            case "Tab" =>
              key.preventDefault(); key.stopPropagation()
              editor.commit(nativeValue, Some(key.shiftKey))
            case _ => ()
          }
        case _ => ()
      }
    }
    on("blur")(_ => editor.blurred(nativeValue))
  }

  override def afterCompose(): Unit =
    if (Rendering.isBrowser(using this))
      DomElements.element(this).orNull match {
        case input: dom.HTMLInputElement =>
          input.focus(js.Dynamic.literal(preventScroll = true).asInstanceOf[dom.FocusOptions])
          input.select()
        case _ => ()
      }

  private def nativeValue: String =
    host
      .property[Any]("value")
      .filter(value => value != null && !Engine.isUndefined(value))
      .fold("")(_.toString)
}
