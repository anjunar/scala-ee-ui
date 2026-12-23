package com.anjunar.scalaee.ui.control.table

import com.anjunar.scalaee.property.Property
import com.anjunar.scalaee.ui.html.ElementComponent

/** What a row or a cell is at the moment, a property for each. A table has hundreds of cells, and a page on a server is
  * held with all of them: the table tells its rows and cells what has changed, and none of them listens for itself, not
  * even to its own states.
  */
private[table] trait TableState {
  self: ElementComponent =>

  private[table] def tableStateProperty(state: Int): Property[Boolean]

  private[table] final def tableState(state: Int): Boolean = tableStateProperty(state).get

  private[table] final def tableStateBecomes(state: Int, value: Boolean): Unit = {
    val property = tableStateProperty(state)
    if (property.get != value) {
      property.set(value)
      if (isBound && !isDisposed) tableStateChanged(state)
    }
  }

  /** Shows a state that the table has changed since the element was composed. */
  private[table] def tableStateChanged(state: Int): Unit

  private[table] final def showClass(name: String, isShown: Boolean): Unit =
    if (isShown) addClass(name) else removeClass(name)
}

private[table] object TableState {
  final val Empty    = 1
  final val Editable = 2
  final val Focused  = 3
  final val Selected = 4
  final val Disabled = 5
  final val Editing  = 6
}
