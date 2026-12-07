package com.anjunar.scalaee.ui.forms

import com.anjunar.scalaee.property.Property
import com.anjunar.scalaee.reflection.annotation.reflect

@reflect
final class ControlModel(
    var name: Property[String],
    var notes: Property[String],
    var kind: Property[String],
    var published: Property[Boolean]
)
