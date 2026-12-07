package com.anjunar.scalaee.ui.forms

import com.anjunar.scalaee.property.Property
import com.anjunar.scalaee.reflection.annotation.reflect

@reflect
final class Account(
    var email: Property[String] = Property(""),
    var age: Property[Int] = Property(0)
)
