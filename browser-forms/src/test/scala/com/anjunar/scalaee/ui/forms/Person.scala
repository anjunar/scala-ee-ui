package com.anjunar.scalaee.ui.forms

import com.anjunar.scalaee.property.{ListProperty, Property}
import com.anjunar.scalaee.reflection.annotation.reflect
import com.anjunar.scalaee.validation.constraints.NotBlank

@reflect
final class Person {
  @NotBlank(message = "Name is required") val name: Property[String] = Property("")
  val address: Property[Address]                                     = Property(Address())
  val tags: ListProperty[String]                                     = ListProperty()
}

object Person {
  def apply(): Person = new Person()
}
