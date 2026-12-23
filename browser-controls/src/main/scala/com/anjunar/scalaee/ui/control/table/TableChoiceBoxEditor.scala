package com.anjunar.scalaee.ui.control.table

import com.anjunar.scalaee.ui.browser.Rendering
import com.anjunar.scalaee.ui.html.ElementComponent
import org.scalajs.dom
import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.html.ClassDsl.addClass
import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.ui.html.EventDsl.on
import com.anjunar.scalaee.ui.html.TextComponent.text
import com.anjunar.scalaee.ui.control.DomElements
import com.anjunar.scalaee.property.ListProperty
import com.anjunar.scalaee.ui.statement.dynamic
import com.anjunar.scalaee.ui.statement.foreachIndexed

import scala.scalajs.js
private final class TableChoiceBoxEditor[S, T](cell: TableChoiceBoxCell[S, T])
    extends ElementComponent {
  override val tagName: String = "select"

  override def compose(): Unit = DslLayer.render(this) {
    addClass("ui-table-choice-box-cell__editor")
    Option(cell.tableColumn).foreach(column => setAttribute("aria-label", column.text))

    foreachIndexed(cell.items) { (item, index) =>
      DslLayer.child(new TableChoiceBoxOption(item, index, cell.converter)) {}
    }

    own(cell.items.onChange(_ => syncSelection()))
    own(cell.itemProperty.onChange((_, _) => syncSelection()))

    on("change") { _ =>
      selectedItem.foreach { value =>
        Option(cell.tableView).foreach { table =>
          if (table.commitEdit(value)) table.focusGridAfterEditor()
        }
      }
    }
    on("keydown") { event =>
      event.raw match {
        case key: dom.KeyboardEvent if !key.defaultPrevented && !key.isComposing =>
          key.key match {
            case "Enter" =>
              selectedItem.foreach { value =>
                key.preventDefault(); key.stopPropagation()
                Option(cell.tableView).foreach { table =>
                  if (table.commitEdit(value)) table.focusGridAfterEditor()
                }
              }
            case "Escape" =>
              key.preventDefault(); key.stopPropagation()
              Option(cell.tableView).foreach { table =>
                if (table.cancelEdit()) table.focusGridAfterEditor()
              }
            case "Tab" =>
              selectedItem.foreach { value =>
                key.preventDefault(); key.stopPropagation()
                val row    = cell.indexProperty.get
                val column = cell.tableColumn
                Option(cell.tableView).foreach { table =>
                  if (table.commitEdit(value))
                    Option(column).fold(table.focusGridAfterEditor())(
                      table.moveFocusAfterEdit(row, _, key.shiftKey)
                    )
                }
              }
            case _ => ()
          }
        case _ => ()
      }
    }
  }

  override def afterCompose(): Unit = {
    syncSelection()
    if (Rendering.isBrowser(using this))
      DomElements.element(this).orNull match {
        case select: dom.HTMLSelectElement =>
          select.focus(js.Dynamic.literal(preventScroll = true).asInstanceOf[dom.FocusOptions])
        case _ => ()
      }
  }

  private def draft: T | Null =
    Option(cell.tableView)
      .flatMap(table => Option(table.editingValueProperty.get))
      .map(_.asInstanceOf[T])
      .orElse(Option(cell.itemProperty.get))
      .orNull

  private def selectedIndex: Int =
    draft match {
      case null  => -1
      case value => cell.items.asSeq.indexWhere(cell.same(_, value.asInstanceOf[T]))
    }

  private def selectedItem: Option[T] =
    cell.items.asSeq.lift(nativeSelectedIndex)

  private def nativeSelectedIndex: Int =
    host.property[Double]("selectedIndex").fold(-1)(_.toInt)

  private def syncSelection(): Unit = {
    val index = selectedIndex
    setProperty("selectedIndex", index)
    setAttribute("aria-invalid", (index < 0).toString)
  }
}
