package com.anjunar.scalaee.ui.component

import com.anjunar.scalaee.property.Property

/** A control that edits a value (9.2, ADR-UI07): a text field, a check box, a slider, on any toolkit.
  *
  *   - Its holder adopts the source's value when the binding is made (Property's `bindBidirectional`, Q-P12).
  *   - Native to holder: the toolkit's change event writes `value`, inside the environment's batch (9.4).
  *   - Holder to native: a listener writes the widget; the control marks its own writes with `skipPending()` on that
  *     listener's subscription, so nothing echoes.
  *   - `value = …` in a DSL binds one way, `bindValue(…)` both ways; no overload decides the direction.
  */
trait ValueControl[V] extends AbstractComponent:
  /** The control's own holder. */
  def value: Property[V]

  /** Keeps `value` and `source` equal for as long as the control is mounted. */
  def bindValue(source: Property[V]): Unit =
    checkAlive("bindValue")
    own(value.bindBidirectional(source))
