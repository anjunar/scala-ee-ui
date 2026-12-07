package com.anjunar.scalaee.ui.forms

/** A control could not be bound to a model property, or a form's model could not be resolved (2.0, 6.3). */
final class FormBindingException(message: String) extends IllegalStateException(message)
