package com.anjunar.scalaee.ui.forms

import com.anjunar.scalaee.property.Property
import com.anjunar.scalaee.reflection.annotation.reflect
import com.anjunar.scalaee.validation.constraints.NotBlank

@reflect
class ValidationPerson {
  @NotBlank(message = "Name is required") val name: Property[String] = Property("")
  val contact: Property[ValidationContact]                           = Property(new ValidationContact)
}
