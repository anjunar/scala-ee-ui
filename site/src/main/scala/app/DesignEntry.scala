package app

import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.context.Context
import com.anjunar.scalaee.property.{Subscription, Property, ReadOnlyProperty}
import scala.scalajs.js
import scala.scalajs.js.annotation.JSImport

@js.native
trait DesignEntry extends js.Object {
  val id: String   = js.native
  val name: String = js.native
}
