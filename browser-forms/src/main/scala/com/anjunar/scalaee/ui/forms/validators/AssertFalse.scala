package com.anjunar.scalaee.ui.forms.validators

import scala.annotation.StaticAnnotation

final case class AssertFalse(message: String = "") extends StaticAnnotation
