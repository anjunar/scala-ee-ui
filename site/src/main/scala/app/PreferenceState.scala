package app

import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.context.Context
import com.anjunar.scalaee.property.{Subscription, Property, ReadOnlyProperty}
import scala.scalajs.js
import scala.scalajs.js.annotation.JSImport
@js.native
trait PreferenceState extends js.Object {
  val design: String            = js.native
  val colorScheme: String       = js.native
  val storageAvailable: Boolean = js.native
}
