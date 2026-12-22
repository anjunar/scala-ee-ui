package com.anjunar.scalaee.ui.control.table

import com.anjunar.scalaee.ui.browser.{EventRule, Keys, UiEvent}
import org.scalajs.dom

import java.util.concurrent.atomic.AtomicLong

/** Only the table's own focus target handles navigation; editors and header/menu controls own
  * theirs.
  */
private[table] object TableRowKeyboard {
  private val sequence        = new AtomicLong()
  def nextRowPrefix(): String = {
    val prefix = s"ui-focused-row-${sequence.incrementAndGet()}-"
    if (dom.document.querySelector(s"[id^='$prefix']") != null) nextRowPrefix() else prefix
  }

  /** For a page on a server, where no document says which ids there are. */
  def nextServedRowPrefix(): String = s"ui-focused-row-${sequence.incrementAndGet()}-"

  /** What the browser of a page on a server tells, and does not do itself with those that move or select. */
  val Moves: EventRule =
    Keys("ArrowDown", "ArrowUp", "ArrowLeft", "ArrowRight", "Home", "End", "PageDown", "PageUp", " ").withoutAlt.onlySelf.prevent.stop
  val Edits: EventRule = Keys("Enter", "F2").withoutAlt.onlySelf
  val All: EventRule   = Keys("a", "A").withoutAlt.onlySelf.withShortcut.prevent

  /** What ends the editing of a cell, in its editor. */
  private[control] val InEditor: EventRule = Keys("Enter", "Escape", "Tab").withoutAlt.prevent.stop

  /** Does what the key means, and answers whether it means something. */
  def handle[S](table: TableView[S], key: UiEvent, pageRows: Int): Boolean = {
    if (key.alt || !table.canMoveColumns) return false
    val count = math.max(0, table.items.totalLength)
    if (count == 0 || table.visibleLeafColumns.get.isEmpty) return false
    val focus          = table.focusModel
    val previous       = focus.focusedIndex
    val previousColumn = Option(focus.focusedColumn)
    val shortcut       = key.ctrl || key.meta
    if (key.key == "F2" || key.key == "Enter") return table.startFocusedIntegratedEdit()
    if (key.key == "ArrowLeft" || key.key == "ArrowRight") {
      if (key.key == "ArrowLeft") focus.focusLeftCell() else focus.focusRightCell()
      Option(focus.focusedColumn).foreach { column =>
        table.scrollToColumn(column)
        if (table.selectionModel.cellSelectionEnabled && (!shortcut || key.shift))
          table.selectionModel.clickCell(
            focus.focusedIndex,
            column,
            shortcut,
            key.shift,
            previous,
            previousColumn.orNull
          )
      }
      return true
    }
    val next = key.key match {
      case "ArrowDown" => Some(if (previous < 0) 0 else math.min(count - 1, previous + 1))
      case "ArrowUp"   => Some(math.max(0, previous - 1))
      case "Home"      => Some(0)
      case "End"       => Some(count - 1)
      case "PageDown"  =>
        Some(math.min(count.toLong - 1, math.max(0, previous).toLong + pageRows).toInt)
      case "PageUp" => Some(math.max(0, previous - pageRows))
      case _        => None
    }
    next match {
      case Some(index) =>
        Option(focus.focusedColumn) match {
          case Some(column) => focus.focus(index, column)
          case None         => focus.focus(index)
        }
        if (!shortcut || key.shift) {
          if (table.selectionModel.cellSelectionEnabled)
            Option(focus.focusedColumn).foreach(column =>
              table.selectionModel.clickCell(
                index,
                column,
                shortcut,
                key.shift,
                previous,
                previousColumn.orNull
              )
            )
          else table.selectionModel.click(index, shortcut, key.shift, previous)
        }
        table.scrollTo(index)
        true
      case None if key.key == " " && previous >= 0 =>
        if (table.selectionModel.cellSelectionEnabled)
          Option(focus.focusedColumn).foreach(column =>
            table.selectionModel.clickCell(
              previous,
              column,
              shortcut,
              key.shift,
              previous,
              column
            )
          )
        else table.selectionModel.click(previous, shortcut, key.shift, previous)
        true
      case None if shortcut && key.key.toLowerCase == "a" =>
        table.selectionModel.selectAll()
        true
      case _ => false
    }
  }

  /** What a click in a row is not meant for the row for. */
  private val Uses =
    "input,textarea,select,button,a[href],[contenteditable]:not([contenteditable=false]),[tabindex],[role=button],[role=checkbox],[role=combobox],[role=textbox],[role=slider],[role=spinbutton]"

  /** [[isRowBackground]] for the browser of a page on a server. */
  val OnBackground: EventRule = EventRule.any.ignoreInside(Uses)

  def isRowBackground(event: dom.MouseEvent, row: dom.Element): Boolean = {
    if (event.defaultPrevented) return false
    var target = event.target match {
      case element: dom.Element => element
      case _                    => return false
    }
    while (target != null && target != row) {
      if (
        target.matches(Uses)
      )
        return false
      target = target.parentNode match {
        case element: dom.Element => element
        case _                    => null
      }
    }
    target == row
  }
}
