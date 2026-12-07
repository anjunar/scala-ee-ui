package com.anjunar.scalaee.ui.forms

import com.anjunar.scalaee.property.{ListProperty, Property}
import com.anjunar.scalaee.reflection.annotation.reflect
import com.anjunar.scalaee.validation.constraints.NotBlank

@reflect
final class Customer {
  val links: ListProperty[CustomerLink] = ListProperty()
}

object Customer {
  def apply(): Customer = new Customer()
}

@reflect
final class CustomerLink {
  @NotBlank(message = "URL is required") val url: Property[String] = Property("")
}

object CustomerLink {
  def apply(): CustomerLink = new CustomerLink()
}
