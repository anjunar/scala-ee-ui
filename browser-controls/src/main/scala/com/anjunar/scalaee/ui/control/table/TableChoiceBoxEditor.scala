package com.anjunar.scalaee.ui.control.table

import com.anjunar.scalaee.ui.browser.{Keys, Rendering}
import com.anjunar.scalaee.ui.html.ElementComponent
import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.html.ClassDsl.addClass
import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.ui.html.EventDsl.on
import com.anjunar.scalaee.ui.html.TextComponent.text
import com.anjunar.scalaee.property.{ListProperty, Property}
import com.anjunar.scalaee.ui.statement.dynamic
import com.anjunar.scalaee.ui.statement.foreachIndexed

private final class TableChoiceBoxEditor[S, T](cell: TableChoiceBoxCell[S, T])
    extends ElementComponent {
  override val tagName: String = "select"

  // Where nothing is chosen, Enter and Tab stay the browser's.
  private val keys = Property(TableChoiceBoxEditor.Cancels)

  override def compose(): Unit = DslLayer.render(this) {
    addClass("ui-table-choice-box-cell__editor")
    Option(cell.tableColumn).foreach(column => setAttribute("aria-label", column.text))

    foreachIndexed(cell.items) { (item, index) =>
      DslLayer.child(new TableChoiceBoxOption(item, index, cell.converter)) {}
    }

    own(cell.items.onChange(_ => syncSelection()))
    own(cell.itemProperty.onChange((_, _) => syncSelection()))

    on("change") { _ =>
      followSelection()
      selectedItem.foreach { value =>
        Option(cell.tableView).foreach { table =>
          if (table.commitEdit(value)) table.focusGridAfterEditor()
        }
      }
    }
    on("keydown", keys) { event =>
      event.key match {
        case "Enter" =>
          for (value <- selectedItem; table <- Option(cell.tableView))
            if (table.commitEdit(value)) table.focusGridAfterEditor()
        case "Escape" =>
          Option(cell.tableView).foreach { table =>
            if (table.cancelEdit()) table.focusGridAfterEditor()
          }
        case _ =>
          val row    = cell.indexProperty.get
          val column = cell.tableColumn
          for (value <- selectedItem; table <- Option(cell.tableView))
            if (table.commitEdit(value))
              Option(column).fold(table.focusGridAfterEditor())(
                table.moveFocusAfterEdit(row, _, event.shift)
              )
      }
    }
  }

  override def afterCompose(): Unit = {
    syncSelection()
    if (Rendering.isLive(using this)) host.focus()
  }

  private def followSelection(): Unit =
    keys.set(if (selectedItem.isEmpty) TableChoiceBoxEditor.Cancels else TableRowKeyboard.InEditor)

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
    host.property[Any]("selectedIndex") match {
      case Some(index: Int)    => index // as the server wrote it
      case Some(index: Double) => index.toInt
      case _                   => -1
    }

  private def syncSelection(): Unit = {
    val index = selectedIndex
    setProperty("selectedIndex", index)
    setAttribute("aria-invalid", (index < 0).toString)
    followSelection()
  }
}

private object TableChoiceBoxEditor {
  private val Cancels = Keys("Escape").withoutAlt.prevent.stop
}
