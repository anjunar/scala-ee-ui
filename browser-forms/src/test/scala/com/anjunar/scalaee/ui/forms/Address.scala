package com.anjunar.scalaee.ui.forms

import com.anjunar.scalaee.property.Property
import com.anjunar.scalaee.reflection.annotation.reflect
import com.anjunar.scalaee.validation.constraints.NotBlank

@reflect
final class Address {
  @NotBlank(message = "Street is required") val street: Property[String] = Property("")
}

object Address {
  def apply(): Address = new Address()
}
