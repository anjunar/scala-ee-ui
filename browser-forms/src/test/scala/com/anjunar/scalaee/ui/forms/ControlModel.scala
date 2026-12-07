package com.anjunar.scalaee.ui.forms

import com.anjunar.scalaee.ui.ssr.{SsrRoot, UiServer}
import org.scalatest.flatspec.AnyFlatSpec
import org.scalatest.matchers.should.Matchers
import com.anjunar.scalaee.ui.component.{AbstractComponent, Runtime}
import com.anjunar.scalaee.ui.dsl.DslLayer.render
import com.anjunar.scalaee.property.Property
import com.anjunar.scalaee.ui.forms.validators.NotBlankValidator

private final class ControlModel(
    var name: Property[String],
    var notes: Property[String],
    var kind: Property[String],
    var published: Property[Boolean]
)
