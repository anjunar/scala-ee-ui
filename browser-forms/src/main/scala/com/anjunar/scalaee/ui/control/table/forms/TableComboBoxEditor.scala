package com.anjunar.scalaee.ui.control.table.forms

import com.anjunar.scalaee.ui.browser.Rendering
import com.anjunar.scalaee.ui.html.ElementComponent
import com.anjunar.scalaee.ui.control.table.{TableCell, TableColumn}
import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.html.ClassDsl.addClass
import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.ui.html.EventDsl.on
import com.anjunar.scalaee.ui.html.TextComponent.text
import com.anjunar.scalaee.property.ListProperty
import com.anjunar.scalaee.ui.statement.dynamic
import com.anjunar.scalaee.ui.forms.ComboBox
import com.anjunar.scalaee.ui.forms.ComboBox.*

private final class TableComboBoxEditor[S, T](cell: TableComboBoxCell[S, T])
    extends ElementComponent {
  override val tagName: String    = "div"
  private var editor: ComboBox[T] = null

  override def compose(): Unit = DslLayer.render(this) {
    addClass("ui-table-combo-box-cell__editor")
    own(onKeydown(Seq("Escape", "Tab", "Shift+Tab")) { event =>
      val key = event.details
      if (!key.handled && !key.composing)
        key.key match {
          case "Escape" =>
            event.preventDefault(); event.stopPropagation()
            Option(cell.tableView).foreach { table =>
              if (table.cancelEdit()) table.focusGridAfterEditor()
            }
          case "Tab" =>
            event.preventDefault(); event.stopPropagation()
            val row    = cell.indexProperty.get
            val column = cell.tableColumn
            Option(cell.tableView).foreach { table =>
              if (table.commitEdit(editor.valueProperty.get))
                Option(column).fold(table.focusGridAfterEditor())(
                  table.moveFocusAfterEdit(row, _, key.shift)
                )
            }
          case _ => ()
        }
    })

    editor = ComboBox.unbound[T](Option(cell.tableColumn).fold("")(_.text)) {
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
    if (Rendering.isLive(using this)) {
      own(editor.dirtyProperty.onChange { (_, dirty) =>
        if (dirty)
          Option(cell.tableView).foreach { table =>
            if (table.commitEdit(editor.valueProperty.get)) table.focusGridAfterEditor()
          }
      })
      editor.host.focusInPlace(isChosen = false)
      editor.toggle()
    }

  private def draft: T | Null =
    Option(cell.tableView)
      .flatMap(table => Option(table.editingValueProperty.get))
      .map(_.asInstanceOf[T])
      .orElse(Option(cell.itemProperty.get))
      .orNull
}
