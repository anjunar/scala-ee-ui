package com.anjunar.scalaee.ui.control.table

import com.anjunar.scalaee.ui.browser.{HostElement, Rendering, UiEvent}
import com.anjunar.scalaee.ui.component.AbstractComponent
import org.scalajs.dom

import java.util.concurrent.atomic.AtomicLong

/** Only the table's own focus target handles navigation; editors and header/menu controls own
  * theirs.
  */
private[table] object TableRowKeyboard {
  private val sequence                                      = new AtomicLong()
  def nextRowPrefix()(using AbstractComponent): String = {
    val prefix = s"ui-focused-row-${sequence.incrementAndGet()}-"
    // A page may show what another program has rendered; a page on a server is all of this one.
    if (Rendering.isBrowser && dom.document.querySelector(s"[id^='$prefix']") != null) nextRowPrefix() else prefix
  }

  /** The presses that [[handle]] knows. */
  val keys: Seq[String] = {
    val moves = Seq("ArrowDown", "ArrowUp", "ArrowLeft", "ArrowRight", "Home", "End", "PageDown", "PageUp")
    Seq("F2", "Enter", "Space", "Ctrl+Space", "Meta+Space", "Ctrl+a", "Meta+a") ++
      Seq("", "Shift+", "Ctrl+", "Ctrl+Shift+", "Meta+", "Meta+Shift+").flatMap(held => moves.map(held + _))
  }

  def handle[S](table: TableView[S], event: UiEvent, pageRows: Int): Unit = {
    val key = event.details
    if (key.handled || key.composing || key.alt || !table.canMoveColumns) return
    val count = math.max(0, table.items.totalLength)
    if (count == 0 || table.visibleLeafColumns.get.isEmpty) return
    def take(): Unit = { event.preventDefault(); event.stopPropagation() }
    val focus          = table.focusModel
    val previous       = focus.focusedIndex
    val previousColumn = Option(focus.focusedColumn)
    val shortcut       = key.ctrl || key.meta
    if ((key.key == "F2" || key.key == "Enter") && table.startFocusedIntegratedEdit()) {
      take()
      return
    }
    if (key.key == "ArrowLeft" || key.key == "ArrowRight") {
      take()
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
      return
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
        take()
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
      case None if key.key == " " && previous >= 0 =>
        take()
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
      case None if shortcut && key.key.toLowerCase == "a" =>
        take()
        table.selectionModel.selectAll()
      case _ => ()
    }
  }

  /** Whether a click in `row` means the row, and not a control in it. */
  def isRowBackground(event: UiEvent, row: HostElement): Boolean =
    !event.details.handled && event.pathTo(row).exists(!_.exists(isControl))

  private val controls = Set("input", "textarea", "select", "button")
  private val roles    = Set("button", "checkbox", "combobox", "textbox", "slider", "spinbutton")

  private def isControl(element: HostElement): Boolean =
    controls.contains(element.tagName) ||
      element.tagName == "a" && element.attribute("href").nonEmpty ||
      element.attribute("contenteditable").exists(_ != "false") ||
      element.attribute("tabindex").nonEmpty ||
      element.attribute("role").exists(roles.contains)
}
