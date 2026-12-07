package com.anjunar.scalaee.ui.forms

/** How a failed binding is reported on the JVM (2.0, 6.3): always loudly. A desktop application has no linker that
  * tells a development build from a production one, and a field bound to nothing is a programming error in either.
  */
private[forms] object FormBinding {

  def fail(message: String): Unit = throw new FormBindingException(message)
}
