package com.anjunar.scalaee.ui.control.table

import com.anjunar.scalaee.property.Subscription
import com.anjunar.scalaee.ui.browser.{Rendering, UiEvent}
import com.anjunar.scalaee.ui.html.ElementComponent
import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.html.ClassDsl.addClass
import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.ui.html.EventDsl.on

private final class TableCheckBoxEditor[S](cell: TableCheckBoxCell[S]) extends ElementComponent {
  override val tagName: String = "input"

  override def compose(): Unit = DslLayer.render(this) {
    addClass("ui-table-check-box-cell__editor")
    setAttribute("type", "checkbox")
    Option(cell.tableColumn).foreach(column => setAttribute("aria-label", column.text))

    def writable: Boolean = Option(cell.tableView).exists { table =>
      table.editableProperty.get && Option(cell.tableColumn).exists(table.isColumnEditable) &&
      cell.editableProperty.get
    }
    def syncDisabled(): Unit = setProperty("disabled", !writable)

    own(
      cell.itemProperty.observe(value => setProperty("checked", Option(value).contains(true)))
    )
    own(cell.editableProperty.onChange((_, _) => syncDisabled()))
    Option(cell.tableView).foreach { table =>
      own(table.editableProperty.onChange((_, _) => syncDisabled()))
      own(
        table.columnEditabilityRevisionProperty.onChange((_, _) => syncDisabled())
      )
    }
    syncDisabled()

    on("change") { _ => commitToggle(nativeChecked) }
    own(onKeydown(Seq("Enter")) { event =>
      val key = event.details
      if (!key.handled && !key.composing && key.key == "Enter") {
        event.preventDefault(); event.stopPropagation()
        commitToggle(!nativeChecked)
      }
    })
    // Tab is the browser's until the cell is edited.
    var editingKeys = Subscription.empty
    own(cell.editingProperty.observe { editing =>
      editingKeys.close()
      editingKeys = if (editing) onKeydown(Seq("Escape", "Tab", "Shift+Tab"))(leave) else Subscription.empty
    })
    own(Subscription.onClose(editingKeys.close()))
    own(cell.editingProperty.onChange { (_, editing) =>
      if (editing && Rendering.isLive(using this)) host.focusInPlace(isChosen = false)
    })
  }

  private def leave(event: UiEvent): Unit = {
    val key = event.details
    if (cell.editing && !key.handled && !key.composing)
      key.key match {
        case "Escape" =>
          event.preventDefault(); event.stopPropagation()
          Option(cell.tableView).foreach { table =>
            if (table.cancelEdit()) {
              setProperty("checked", Option(cell.itemProperty.get).contains(true))
              table.focusGridAfterEditor()
            }
          }
        case "Tab" =>
          event.preventDefault(); event.stopPropagation()
          val row    = cell.indexProperty.get
          val column = cell.tableColumn
          Option(cell.tableView).foreach { table =>
            if (table.commitEdit(nativeChecked))
              Option(column).fold(table.focusGridAfterEditor())(
                table.moveFocusAfterEdit(row, _, key.shift)
              )
          }
        case _ => ()
      }
  }

  private def commitToggle(value: Boolean): Unit =
    Option(cell.tableView).foreach { table =>
      Option(cell.tableColumn).foreach { column =>
        table.focusModel.focus(cell.indexProperty.get, column)
        val started = cell.editing || cell.startIntegratedEdit()
        if (started) table.commitEdit(value)
        setProperty("checked", Option(cell.itemProperty.get).contains(true))
      }
    }

  private def nativeChecked: Boolean = host.property[Boolean]("checked").contains(true)
}
