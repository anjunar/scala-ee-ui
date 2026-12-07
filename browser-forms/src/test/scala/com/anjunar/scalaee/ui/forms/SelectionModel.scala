package com.anjunar.scalaee.ui.forms

import com.anjunar.scalaee.property.Property
import com.anjunar.scalaee.reflection.annotation.reflect

@reflect
final case class SelectionModel(var owner: Property[Member])
