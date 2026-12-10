package com.anjunar.scalaee.ui.forms

import com.anjunar.scalaee.property.Property
import com.anjunar.scalaee.reflection.annotation.reflect

/** A model whose nested model may be missing, as an ORM's optional embedded value is held. */
@reflect
final class Resident {
  val address: Property[Option[Address]] = Property(None)
}
