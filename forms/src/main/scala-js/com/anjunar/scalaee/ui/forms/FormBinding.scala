package com.anjunar.scalaee.ui.forms

import scala.scalajs.LinkingInfo
import scala.scalajs.js

/** How a failed binding is reported in the browser (2.0, 6.3).
  *
  * A form binding that fails silently is the most expensive kind of mistake in a statically typed language: a typo in
  * a field name leaves a control that looks fine and does nothing. So the failure is loud where somebody is watching
  * and recorded where nobody is. `LinkingInfo.developmentMode` is a linker constant: `fullLinkJS` folds the branch away,
  * so the throw costs a production build nothing.
  */
private[forms] object FormBinding {

  def fail(message: String): Unit =
    if (LinkingInfo.developmentMode) throw new FormBindingException(message)
    else js.Dynamic.global.console.error(message)
}
