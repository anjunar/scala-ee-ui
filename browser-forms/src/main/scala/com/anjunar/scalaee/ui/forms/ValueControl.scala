package com.anjunar.scalaee.ui.forms

import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.property.Property

/** A form control whose value can be bound directly to an external property. */
trait ValueControl[V] extends Control[V] { self: AbstractComponent =>
  override val valueProperty: Property[V]

  def bindValue(source: Property[V]): Unit =
    own(valueProperty.bindBidirectional(source))
}
