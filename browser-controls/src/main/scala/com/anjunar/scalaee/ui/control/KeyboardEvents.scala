package com.anjunar.scalaee.ui.control

import com.anjunar.scalaee.ui.browser.UiEvent

import scala.scalajs.js

/** Reads keyboard events through their details rather than through `dom.KeyboardEvent`, so a control
  * behaves the same under a DOM host, on a server for a browser that shows its page, and under a test
  * host that hands in a plain object.
  */
private[control] object KeyboardEvents {

  /** Elements that consume arrow and Home/End keys themselves. A key press that reaches a control
    * from inside one of them belongs to that element, not to the control's navigation.
    */
  private val navigationConsumers =
    "input, textarea, select, [contenteditable]:not([contenteditable=false]), [role=textbox], " +
      "[role=combobox], [role=listbox], [role=slider], [role=spinbutton], [role=menu], " +
      "[role=menubar], [role=tree], [role=grid], [role=tablist], [role=radiogroup]"

  /** The pressed key, or None when the event carries none. */
  def key(event: UiEvent): Option[String] =
    Some(event.details.key).filter(_.nonEmpty)

  /** Whether Shift was held, e.g. to move a calendar by a year instead of a month. */
  def shift(event: UiEvent): Boolean =
    event.details.shift

  /** False for a key press that belongs to someone else: already handled, part of an IME
    * composition, or carrying Ctrl, Meta or Alt.
    */
  def isPlain(event: UiEvent): Boolean = {
    val pressed = event.details
    pressed.key.nonEmpty && !pressed.handled && !pressed.composing && !pressed.ctrl && !pressed.meta && !pressed.alt
  }

  /** False when the key press comes from an element inside the listening element that handles arrow
    * and Home/End keys on its own (text entry, selects, ARIA widgets with a keyboard model). The
    * listening element itself always qualifies, as does a raw event without a target.
    */
  def targetAcceptsNavigation(event: UiEvent): Boolean =
    raw(event).forall { keyboard =>
      val target = keyboard.selectDynamic("target")
      if (js.isUndefined(target) || target == null) true
      else if (target eq keyboard.selectDynamic("currentTarget")) true
      else {
        val closest = target.selectDynamic("closest")
        js.typeOf(closest) != "function" ||
        target.applyDynamic("closest")(navigationConsumers) == null
      }
    }

  private def raw(event: UiEvent): Option[js.Dynamic] =
    event.raw match {
      case raw: js.Object => Some(raw.asInstanceOf[js.Dynamic])
      case _              => None
    }
}
