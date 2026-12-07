package com.anjunar.scalaee.ui.forms

import com.anjunar.scalaee.property.Property
import com.anjunar.scalaee.reflection.annotation.reflect
import com.anjunar.scalaee.validation.constraints.Email

@reflect
class ValidationContact {
  @Email val email: Property[String] = Property("invalid")
}
