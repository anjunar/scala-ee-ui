package com.anjunar.scalaee.ui.forms

import com.anjunar.scalaee.property.Property
import com.anjunar.scalaee.reflection.annotation.reflect

/** A model with values it may lack, as an ORM model holds a nullable column or an optional embedded value. */
@reflect
final class Resident {
  val nickname: Property[Option[String]] = Property(None)
  val address: Property[Option[Address]] = Property(None)
}
