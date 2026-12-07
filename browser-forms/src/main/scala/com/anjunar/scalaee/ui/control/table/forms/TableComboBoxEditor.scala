package com.anjunar.scalaee.ui.control.table.forms

import com.anjunar.scalaee.ui.browser.Rendering
import com.anjunar.scalaee.ui.html.ElementComponent
import org.scalajs.dom
import com.anjunar.scalaee.ui.control.table.{TableCell, TableColumn}
import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.html.ClassDsl.addClass
import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.ui.html.EventDsl.on
import com.anjunar.scalaee.ui.html.TextComponent.text
import com.anjunar.scalaee.ui.control.DomElements
import com.anjunar.scalaee.property.ListProperty
import com.anjunar.scalaee.ui.statement.dynamic
import com.anjunar.scalaee.ui.forms.ComboBox
import com.anjunar.scalaee.ui.forms.ComboBox.*

import scala.scalajs.js
private final class TableComboBoxEditor[S, T](cell: TableComboBoxCell[S, T])
    extends ElementComponent {
  override val tagName: String    = "div"
  private var editor: ComboBox[T] = null

  override def compose(): Unit = DslLayer.render(this) {
    addClass("ui-table-combo-box-cell__editor")
    on("keydown") { event =>
      event.raw match {
        case key: dom.KeyboardEvent if !key.defaultPrevented && !key.isComposing =>
          key.key match {
            case "Escape" =>
              key.preventDefault(); key.stopPropagation()
              Option(cell.tableView).foreach { table =>
                if (table.cancelEdit()) table.focusGridAfterEditor()
              }
            case "Tab" =>
              key.preventDefault(); key.stopPropagation()
              val row    = cell.indexProperty.get
              val column = cell.tableColumn
              Option(cell.tableView).foreach { table =>
                if (table.commitEdit(editor.valueProperty.get))
                  Option(column).fold(table.focusGridAfterEditor())(
                    table.moveFocusAfterEdit(row, _, key.shiftKey)
                  )
              }
            case _ => ()
          }
        case _ => ()
      }
    }

    editor = comboBox[T](Option(cell.tableColumn).fold("")(_.text), standalone = true) {
      ComboBox.items = cell.items.snapshot
      ComboBox.converter = cell.converter
      ComboBox.identityBy = cell.identityBy
      draft match {
        case null  => ()
        case value => ComboBox.selection.setAll(Seq(value.asInstanceOf[T]))
      }
      own(cell.items.onChange(_ => ComboBox.items.setAll(cell.items.snapshot)))
    }
  }

  override def afterCompose(): Unit =
    if (Rendering.isBrowser(using this)) {
      own(editor.dirtyProperty.onChange { (_, dirty) =>
        if (dirty)
          Option(cell.tableView).foreach { table =>
            if (table.commitEdit(editor.valueProperty.get)) table.focusGridAfterEditor()
          }
      })
      DomElements.element(editor).orNull match {
        case element: dom.HTMLElement =>
          element.focus(js.Dynamic.literal(preventScroll = true).asInstanceOf[dom.FocusOptions])
          editor.toggle()
        case _ => ()
      }
    }

  private def draft: T | Null =
    Option(cell.tableView)
      .flatMap(table => Option(table.editingValueProperty.get))
      .map(_.asInstanceOf[T])
      .orElse(Option(cell.itemProperty.get))
      .orNull
}
